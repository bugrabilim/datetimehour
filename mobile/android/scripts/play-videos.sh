#!/usr/bin/env bash
# Play Console "Ön plan hizmeti izinleri" beyanı için üç kısa video (22 Aralık 2026, patronun onayı, soru 93).
# GitHub Actions'ta Android emülatöründe (android-videos.yml) çalışır: hata ayıklama APK'sını kurar, uygulamayı
# İngilizce arayüzle gerçek düğmelerine dokunarak sürer ve ekranı kaydeder. Çıktı: $OUT/{special-use,media-playback,health}.mp4
# ve her adımda ekran görüntüsü (hata ayıklama için). Uygulamaya demo kodu eklenmez; durum yalnız tercihlerden kurulur.
set -uo pipefail
APK=${APK:-mobile/android/app/build/outputs/apk/debug/app-debug.apk}
OUT=${OUT:-play-videos}
PKG=tr.bumba.time
HERE=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$OUT/shots" "$OUT/parts"
tap() { python3 "$HERE/uitap.py" tap "$@" || shot "miss-$(echo "$1" | tr -c 'A-Za-z0-9' '-')"; }
shot() { adb exec-out screencap -p > "$OUT/shots/$(date +%H%M%S)-$1.png" || true; }
now_ms() { echo $(( $(adb shell date +%s | tr -d '\r') * 1000 )); }
# Ekran kaydı: en çok 180 sn'lik parçalar halinde, durdurulana kadar
rec_start() {
  REC_NAME=$1; REC_N=0
  ( while [ ! -f "$OUT/stop-$REC_NAME" ]; do
      REC_N=$((REC_N + 1)); adb shell screenrecord --bit-rate 6000000 --time-limit 180 "/sdcard/$REC_NAME-$REC_N.mp4"; sleep 1
    done ) &
  REC_PID=$!
  sleep 1
}
rec_stop() {
  touch "$OUT/stop-$REC_NAME"
  adb shell pkill -INT screenrecord || true
  wait "$REC_PID" 2>/dev/null; sleep 2
  : > "$OUT/parts/$REC_NAME.txt"
  for f in $(adb shell ls "/sdcard/$REC_NAME-*.mp4" | tr -d '\r' | sort -V); do
    adb pull "$f" "$OUT/parts/" >/dev/null && echo "file '$(basename "$f")'" >> "$OUT/parts/$REC_NAME.txt"
    adb shell rm "$f"
  done
  ls -la "$OUT/parts"
}
# Tercihleri yazar (uygulama kapalıyken). $1: ek XML satırları
prefs() {
  adb shell am force-stop $PKG
  {
    echo "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"
    echo '<int name="onboard.seen" value="2" /><boolean name="onboard.pending" value="false" />'
    echo '<boolean name="notify.asked" value="true" /><boolean name="dial.seen2" value="true" /><boolean name="dial.seen" value="true" />'
    echo '<string name="features">weather,calendar,world,seasons,tools</string><string name="features.bar">weather,calendar,world</string>'
    echo '<string name="province">istanbul</string><string name="units">metric</string><boolean name="h12" value="false" />'
    echo "$1"
    echo "</map>"
  } > "$OUT/prefs.xml"
  adb push "$OUT/prefs.xml" /data/local/tmp/prefs.xml >/dev/null
  adb shell chmod 644 /data/local/tmp/prefs.xml
  adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/prefs.xml shared_prefs/prefs.xml'"
  # İlk kurulum işareti: yoksa uygulama notify.asked'i siler (Prefs.clearRestoredDeviceKeys)
  adb shell "run-as $PKG sh -c 'mkdir -p no_backup && touch no_backup/installed'"
}
open_tool() { adb shell am force-stop $PKG; adb shell am start -W -n $PKG/.MainActivity --ei startTab 6 --es tool "$1" >/dev/null; sleep 3; }
resume_app() { adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; }
top() { for i in 1 2 3; do adb shell input swipe 540 700 540 1900 300; sleep 0.5; done; }
# Saat:dakika, cihazın yerel saatiyle, şimdiden $1 saniye sonrasının bir sonraki tam dakikası
alarm_at() {
  local t=$(( $(adb shell date +%s | tr -d '\r') + $1 + 59 ))
  adb shell date -d "@$(( t / 60 * 60 ))" +%H:%M | tr -d '\r'
}

adb install -r -g "$APK" || exit 1
adb shell appops set $PKG SCHEDULE_EXACT_ALARM allow
adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb shell cmd uimode night no

if [ "${PARCA:-hepsi}" != "medya" ]; then
# 1) Özel kullanım: aralık antrenmanı (sesli duyurular, kilitli ekranda sürer) ve yüzen saat
prefs '<string name="hiit.cfg">5,12,6,3</string>'
rec_start su
open_tool timer; shot timer
tap "Interval"; sleep 2; shot interval
tap "Start" 4; sleep 1; top; sleep 6; shot hiit-running
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell cmd statusbar expand-notifications; sleep 14; shot hiit-notif
adb shell cmd statusbar collapse; sleep 1
resume_app; top
tap "Pause" 4; sleep 3; shot hiit-paused
open_tool appearance
tap "Show floating clock" 16; sleep 3; shot float-on
adb shell input keyevent KEYCODE_HOME; sleep 5; shot float-home
adb shell cmd statusbar expand-notifications; sleep 3
if ! python3 "$HERE/uitap.py" tap "Hide floating clock" 0; then adb shell cmd statusbar collapse; resume_app; tap "Hide floating clock" 16; fi
sleep 3; shot float-off
adb shell cmd statusbar collapse; sleep 2
rec_stop special-use
fi

# 2) Medya oynatma: uyku sesleri (ekran kapalıyken sürer) ve kademeli alarm sesi
prefs "<string name=\"sleep.noise\">rain</string><int name=\"sleep.timer\" value=\"15\" />"
rec_start mp
open_tool sleep; shot sleep
tap "Play" 10; sleep 6; shot sleep-playing
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell cmd statusbar expand-notifications; sleep 8; shot sound-notif
if ! python3 "$HERE/uitap.py" tap "Stop sound" 0; then adb shell cmd statusbar collapse; resume_app; tap "Stop" 10; fi
sleep 2; adb shell cmd statusbar collapse; sleep 1
AT=$(alarm_at 50); H=${AT%:*}; M=${AT#*:}
prefs "<string name=\"alarms\">[{&quot;id&quot;:&quot;demo-rise&quot;,&quot;hour&quot;:$((10#$H)),&quot;minute&quot;:$((10#$M)),&quot;label&quot;:&quot;Wake up&quot;,&quot;days&quot;:[],&quot;enabled&quot;:true,&quot;rise&quot;:true}]</string>"
open_tool alarm; sleep 3; shot alarm-list
# Ekranı kilitle: tam ekran alarm yalnız kilitli ekranda açılır
adb shell dumpsys alarm | grep -i -A3 "tr.bumba.time" > "$OUT/alarms-dump.txt" || true
adb shell input keyevent KEYCODE_SLEEP
for i in $(seq 1 60); do
  sleep 3
  if adb shell dumpsys activity activities | grep -q "AlarmActivity"; then break; fi
done
sleep 20; shot alarm-ringing
python3 "$HERE/uitap.py" swipe "Slide to stop" 0 || shot alarm-swipe-miss
sleep 4
rec_stop media-playback

if [ "${PARCA:-hepsi}" != "hepsi" ]; then adb logcat -d > "$OUT/logcat.txt"; ls -la "$OUT"; exit 0; fi
# 3) Sağlık: akıllı alarm (pencerede hareket algılayıcı, hafif uykuda erken çalar)
AT=$(alarm_at 690); H=${AT%:*}; M=${AT#*:}
prefs "<string name=\"alarms\">[{&quot;id&quot;:&quot;demo-smart&quot;,&quot;hour&quot;:$((10#$H)),&quot;minute&quot;:$((10#$M)),&quot;label&quot;:&quot;Wake up&quot;,&quot;days&quot;:[],&quot;enabled&quot;:true,&quot;smart&quot;:10}]</string>"
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 2
rec_start hs1
open_tool sleep
tap "Sleep with smart alarm" 10; sleep 4; shot smart-on
adb shell cmd statusbar expand-notifications; sleep 7; shot smart-notif
adb shell cmd statusbar collapse; sleep 2
rec_stop health-a
# Pencere açılana kadar bekle (kaydedilmez), sonra yatağa konmuş telefonun hareketi gibi ivme değiştir
echo "Akıllı alarm $AT (pencere 10 dk önce)"
sleep 120
open_tool sleep
rec_start hs2
( for i in $(seq 1 2000); do
    adb emu sensor set acceleration 0:9.81:0 >/dev/null; sleep 0.2
    adb emu sensor set acceleration 1.6:10.9:0.9 >/dev/null; sleep 0.2
  done ) & SHAKE=$!
sleep 75; shot smart-moving
# Kilitli ekranda erken çalma tam ekran alarmla görünür
adb shell input keyevent KEYCODE_SLEEP
for i in $(seq 1 60); do
  sleep 5
  if adb shell dumpsys activity activities | grep -q "AlarmActivity"; then break; fi
done
kill $SHAKE 2>/dev/null; adb emu sensor set acceleration 0:9.81:0 >/dev/null
sleep 12; shot smart-ringing
python3 "$HERE/uitap.py" swipe "Slide to stop" 0 || shot smart-swipe-miss
sleep 4
rec_stop health-b
ls -la "$OUT"
adb logcat -d > "$OUT/logcat.txt"
