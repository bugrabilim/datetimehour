# Google Play Console beyanları (Android uygulaması)

Play'e ilk yüklemeden önce Play Console › Uygulama içeriği (App content) bölümünde doldurulacak beyanlar.
Yapıştırılacak metinler İngilizcedir (Play incelemesi İngilizce okur). Uygulama değişirse (yeni izin, yeni hizmet) bu
dosya da güncellenir. Hazırlanma: 30 Ekim 2026 (son ek 31 Ekim 2026).

## 1. Ön plan hizmeti izinleri (Foreground service permissions)

Uygulama `FOREGROUND_SERVICE_SPECIAL_USE` kullanır: `HiitService` (aralık antrenmanı). Manifestte alt tür
`PROPERTY_SPECIAL_USE_FGS_SUBTYPE` yazılıdır.

- **Tür (type):** Special use
- **Açıklama (description), yapıştır:**

> Interval workout timer. When the user starts an interval (HIIT) workout in Tools › Timer › Interval, a foreground
> service runs only for the duration of that workout. It speaks the phase changes ("Work", "Rest", "Last round") and
> the 3-2-1 countdown with the device's text-to-speech engine, so the user hears the cues while the screen is off or
> while another app (for example a music app) is in front. The ongoing notification shows the current phase, round
> and remaining time. The service stops as soon as the workout is paused, reset or finished. It does not collect or
> send any data.

- **Kullanıcıya etkisi (user impact if deferred or interrupted), yapıştır:**

> If the service were deferred or stopped, the user would miss the spoken phase changes in the middle of a workout
> and would have to keep the screen on and watch it, which is the exact problem the feature solves. Phase timing
> must be accurate to the second.

- **Neden başka bir tür değil (why other types don't fit):**

> There is no dedicated foreground service type for workout timers. "health" requires body sensor or activity
> recognition permissions, which the app does not use; "mediaPlayback" is for media playback, not short spoken
> cues; "shortService" is limited to about 3 minutes, while workouts typically last 10–40 minutes.

- **Video:** Play kısa bir video bağlantısı ister (YouTube'da "liste dışı" olabilir). Çekilecek akış: Araçlar ›
  Zamanlayıcı › Aralık › Başlat → ekranı kilitle → evre geçişinde sesli duyuru duyulur, bildirimde evre ve kalan süre
  görünür → kilidi aç, Duraklat → bildirim kalkar. 30–60 sn yeterli.

### 1b. Kademeli alarm sesi (mediaPlayback)

Uygulama `FOREGROUND_SERVICE_MEDIA_PLAYBACK` da kullanır: `AlarmRingService`, kullanıcının "Kademeli ses" seçtiği
alarm çalarken sesi kısıktan tam sese yükselterek çalar; "Saati sesli söylesin" seçilen alarmda da (30 Ekim 2026, 9. tur)
aynı hizmet zili çalar ve saati telefonun konuşma motoruyla 20 sn'de bir söyler.

- **Tür:** Media playback
- **Açıklama, yapıştır:**

> Gradual alarm volume. When an alarm the user set with the "Gradual volume" option goes off, a foreground service
> plays the alarm sound (the user's chosen ringtone, alarm audio stream) and raises its volume from quiet to full over
> 30 seconds, because a notification channel's sound cannot change volume. For alarms with the "Speak the time" option
> the same service also reads the current time aloud with the on-device text-to-speech engine. It runs only while that
> alarm is ringing and stops when the user taps Stop or Snooze, or after 10 minutes. No data is collected.

- **Kullanıcıya etkisi, yapıştır:**

> Without the service the alarm the user set would not ring audibly with the chosen gradual volume; an alarm clock
> must ring at the exact time even while the phone is locked.

- **Video:** Araçlar › Alarm › yeni alarm, "Kademeli ses" açık, 1 dk sonrasına kur → kilit ekranında alarm açılır, ses
  yükselir → Kapat. 30–60 sn yeterli.

### 1c. Arka plan sesi: pomodoro ve uyku sesleri (mediaPlayback; 30 Ekim 2026, sıradaki sürüm)

`SoundService` de `mediaPlayback` türündedir: kullanıcı başlatınca telefonda üretilen gürültüyü (beyaz, pembe,
kahverengi, yağmur, dalga) ekran kapalıyken de çalar; pomodoro çalışma süresi ya da uyku seslerinin kapanma süresi
bitince durur. Play Console'daki mediaPlayback beyanına bu kullanım da eklenir.

- **Açıklama, yapıştır (1b'nin altına):**

> Background sound. When the user starts a pomodoro work session with a background sound, or starts sleep sounds,
> a foreground service plays noise generated on the device (white, pink, brown, rain, waves) so it continues with the
> screen off. It stops when the work session or the chosen sleep timer ends, or when the user taps Stop in the
> notification. No data is collected.

- **Video:** Araçlar › Uyku › Uyku sesleri › Çal → ekranı kilitle, ses sürer → bildirimdeki "Sesi durdur". 30 sn yeterli.

### 1d. Yüzen saat (specialUse; 31 Ekim 2026, sıradaki sürüm)

`FloatingClockService` de `specialUse` türündedir (manifestte alt tür yazılı): kullanıcı Saat görünümü sayfasında
"Yüzen saati aç" deyince başka uygulamaların üstünde küçük bir saat penceresi tutar (`SYSTEM_ALERT_WINDOW`, aşağıda 6).

- **Açıklama, yapıştır (1'in altına, ikinci kullanım olarak):**

> Floating clock. When the user turns on the floating clock in Settings › Clock appearance, a foreground service keeps
> a small, draggable clock window above other apps (the user grants "Display over other apps" in system settings).
> The window only draws the current time; it reads nothing from the screen and collects no data. The ongoing
> notification has a Close action; the service stops when the user closes it.

- **Kullanıcıya etkisi, yapıştır:**

> If the service were stopped, the clock window the user asked for would disappear while they use another app.

- **Video:** Ayarlar › Saat görünümü › Yüzen saati aç → izin ekranında izin ver → başka bir uygulamaya geç, saat
  üstte durur, sürükle → bildirimdeki "Yüzen saati kapat". 30 sn yeterli.

### 1e. Odakta uygulama engelleme (specialUse; 31 Ekim 2026, sıradaki sürüm)

`FocusBlockService` `specialUse` türündedir (manifestte alt tür yazılı): yalnız kullanıcının başlattığı pomodoro çalışma
süresinde, kullanıcı "Odakta engelle"yi açtıysa çalışır; öne gelen uygulamayı saniyede bir kullanım istatistiklerinden
okur (`PACKAGE_USAGE_STATS`, kullanıcı Ayarlar › Kullanım erişimi'nden verir) ve seçilen bir uygulamaysa "Odaklanma
zamanı" ekranını açar (`SYSTEM_ALERT_WINDOW` ile, aşağıda 6). Süre bitince kendiliğinden durur.

- **Açıklama, yapıştır (üçüncü kullanım olarak):**

> Focus blocking. While a pomodoro work session that the user started is running, and only if the user turned on
> "Block while focusing" and chose apps, a foreground service checks once a second which app is in front (usage
> access granted by the user) and shows a "Time to focus" screen over the chosen apps. Nothing is stored or sent.
> The service stops when the work session ends.

- **Kullanıcıya etkisi, yapıştır:**

> If the service were stopped, the apps the user chose to block during their focus session would open normally.

- **Video:** Pomodoro › Odakta engelle aç → bir uygulama seç → kullanım erişimini ver → Başlat → seçilen uygulamayı aç,
  "Odaklanma zamanı" ekranı gelir → "Ana ekrana dön". 30 sn yeterli.

### 1f. Akıllı alarm (health; 31 Ekim 2026, sıradaki sürüm)

`SmartSleepService` (SmartSleep.kt): kullanıcı Araçlar › Uyku › "Akıllı alarmla uyu"ya basınca başlar; alarmın akıllı
alarm penceresinde (10–30 dk) ivmeölçeri okur, hafif uyku belirtisi (iki dakika hareket) görünce alarmı erken çalar;
alarmdan 2 dk sonra ya da bildirimdeki "Durdur" ile kapanır. Tür `health`, izin `FOREGROUND_SERVICE_HEALTH`, önkoşul
`HIGH_SAMPLING_RATE_SENSORS` (normal izin, sorulmaz; vücut sensörü ve etkinlik tanıma izni yok). Mikrofon ve kayıt yok.
27 Aralık 2026'dan beri (iOS ile eşitleme) oturum yalnız uygulama açıkken (ekran kararır) ya da uyku sesi çalarken sürer;
ikisi de yoksa kapanır ve alarm normal saatinde çalar.

- **Tür:** Health
- **Açıklama, yapıştır:**

> Smart alarm: the user starts a sleep session for an alarm that has a smart-alarm window (10–30 minutes). Only during
> that window the service reads the phone's accelerometer on the bed and, when movement suggests light sleep, rings
> the alarm a little early; otherwise the alarm rings at its set time. No microphone, no recording; motion data stays
> in memory and is never saved or sent. The ongoing notification shows the window and a Stop button.

- **Kullanıcıya etkisi, yapıştır:**

> If the service is stopped, the alarm still rings at its normal time (AlarmManager), but it cannot ring early in a
> lighter sleep phase.

- **Video:** Alarm düzenle › Akıllı alarm "30 dk" → Uyku › Akıllı alarmla uyu → bildirim görünür → telefonu sallayınca
  (emülatörde sanal sensörle) alarm erken çalar. 30–60 sn.
- **Telefondaki şarkıyla alarm** (27 Aralık 2026, `AlarmSong`; Spotify/YouTube bağlantısının yerine): yeni izin yok; şarkı
  sistemin dosya seçicisiyle seçilir, uygulamanın kendi klasörüne kopyalanır ve 30 saniyelik bölümü `AlarmRingService`'te
  çalar (1b'deki mediaPlayback kullanımı). Veri güvenliği: şarkı cihazdan çıkmaz.

## 2. Tam ekran bildirim izni (Full-screen intent)

Uygulama `USE_FULL_SCREEN_INTENT` kullanır: alarm çalınca kilit ekranında `AlarmActivity` açılır.

- **Seçenek:** "Alarm clock" (kullanıcının kurduğu alarmlar ve zamanlayıcılar)
- **Açıklama, yapıştır:**

> The app is a clock with user-set alarms and timers (Tools › Alarm, Timer). When an alarm or timer the user set
> goes off, a full-screen alarm screen is shown on the lock screen with Stop and Snooze buttons. Full-screen intents
> are used only for these user-set alarms.

## 3. Tam zamanlı alarm (exact alarm)

`SCHEDULE_EXACT_ALARM` kullanıcının açtığı izindir (Android 14'te varsayılan kapalı, uygulama kırmızı satırla ayara
götürür); `USE_EXACT_ALARM` bilerek yok. Play beyanı gerekmez. Sorulursa: alarmlar, zamanlayıcılar ve vakit
bildirimleri tam zamanında çalmalıdır.

## 4. Veri güvenliği (Data safety) özeti

Sitedeki gizlilik sayfasının "Android uygulaması" bölümüyle aynı olmalı:

- **Yaklaşık konum:** toplanır (hava durumu ve yakındaki camiler için iki ondalığa yuvarlanmış koordinat Open-Meteo'ya
  ve OpenStreetMap Overpass'a gider), amaç uygulama işlevi, paylaşılmaz, kimlikle bağlantısız, isteğe bağlı ("Konumumu kullan").
- **E-posta adresi:** yalnız Hakkında'daki listeye katılan için toplanır, amaç geliştiricinin iletişimi/pazarlama,
  isteğe bağlı.
- Kıble yönü ve pusula telefonda hesaplanır; yakındaki camiler aramasındaki koordinat yukarıdaki "yaklaşık konum"
  beyanına girer (aynı amaç).
- Takvim etkinlikleri, fotoğraflar, rozetler, pomodoro geçmişi, uyku planı ve tercihler telefondan çıkmaz: "toplanmaz".
- Kâbe canlı (28 Kasım 2026): İbadet › Kâbe canlı ekranında "Canlı yayını göster"e dokununca Suudi Yayın Kurumu'nun
  resmî YouTube yayını (Mekke; 26 Aralık 2026'dan beri seçimle Medine, aynı kurumun Sunnah TV kanalı) WebView'de sitedeki oynatıcı sayfasıyla (time.bumba.tr/kabe-canli/oynatici/ ve /oynatici-medine/, YouTube'un gelişmiş gizlilik
  oynatıcısı youtube-nocookie.com) açılır; uygulama
  YouTube SDK'sı içermez, veri bize gelmez ("toplanmaz"). Yayın içeriği YouTube'dan gelir; Play'in "Kullanıcı tarafından
  oluşturulan içerik" ya da "Medya" beyanı gerekmez (resmî yayıncının kendi kanalı, uygulama içinde arama ya da yükleme yok).
- İbadet kayıtları (Kur'an'da kaldığım yer, zikir sayıları, namaz/oruç takibi, zekât tutarları) telefondan çıkmaz:
  "toplanmaz". Dini inanç Play'in "hassas veri" türüdür ama uygulama bu veriyi toplamaz ve göndermez; beyan değişmez.
- Android yedeği (`data_extraction_rules.xml`): tercihler ve fotoğraflar telefonun Google yedeğine girer; bu Google'ın
  kullanıcı adına yaptığı yedektir, geliştiriciye gelmez (Play'in tanımında "toplama" sayılmaz).
- Kamera yok (24 Aralık 2026, patronun kararı, soru 115): kod okutma, fotoğraf ve nesne bulma görevleri kalktı; uygulama
  kamera kullanmaz, Google kod tarayıcısı ve ML Kit görüntü etiketleme kitaplıkları pakette yok.
- **Hesap (isteğe bağlı; 10 Kasım 2026, üyelik aşama 1):** Ayarlar › Hesap'tan e-posta + şifreyle açılırsa toplanır:
  **E-posta adresi** ve **Ad** (görünen ad, isteğe bağlı) ile **Kullanıcı kimlikleri** (hesap kimliği); amaç
  "Hesap yönetimi" ve "Uygulama işlevi", paylaşılmaz (Resend ve sunucu barındırma hizmet sağlayıcısıdır, Play'in
  tanımında "paylaşım" sayılmaz), isteğe bağlı, kimlikle bağlantılı. Şifre yalnız özet (hash) olarak saklanır.
  Oturum sırasında IP adresi ve cihaz bilgisi (User-Agent) güvenlik için oturum kaydında tutulur, oturum kapanınca silinir.
- **Halkalar ve gruplar (üyelik aşama 2; 16 Kasım 2026):** hesapla, sunucuda `HALKALAR`/`GRUPLAR` açılınca. Ek olarak
  toplanır: **Diğer kullanıcı içeriği** (halka/grup adı, dünya grubundaki şehir adı, alarm önerisinin etiketi; amaç
  "Uygulama işlevi", grubun öbür üyeleriyle paylaşılır ama Play'in tanımında kullanıcının kendi isteğiyle başka
  kullanıcılara gösterdiği içerik "paylaşım" sayılmaz), **Dini inançlar** (zikir ve hatim halkasına katılma; ayrı açık
  rızayla; "Uygulama işlevi"), **Yaklaşık konum** (anonim hava bildirimi: 0,25° ızgaraya yuvarlanır, 24 saatte silinir;
  "Uygulama işlevi"). Hepsi isteğe bağlı; hesap silinince gider.
- **Kullanıcı içeriği politikası (UGC):** davetle girilen en çok 30 kişilik gruplar, herkese açık liste, akış ve sohbet
  yok. Kurma/katılma ekranında topluluk kuralları bağlantısı (https://hesap.time.bumba.tr/topluluk-kurallari) ve "kurarak
  ya da katılarak kabul edersiniz" cümlesi; adlarda süzgeç (bağlantı, e-posta, telefon, yasaklı sözcükler); her adda
  Bildir, her üyede Engelle; üç bildirimde ad kendiliğinden gizlenir; her bildirim yöneticiye imzalı bağlantıyla e-posta
  gider (gizle, yazanı topluluktan uzaklaştır); bildirimler mümkün olan en kısa sürede incelenir. Play Console › Uygulama içeriği
  › İçerik derecelendirmesi anketinde "Kullanıcılar birbirleriyle etkileşebilir mi / içerik paylaşabilir mi" sorusu
  **Evet** (grup ve görünen adlar); "Kullanıcılar konum paylaşır mı" **Hayır** (hava bildirimi anonim ve kimseye
  gösterilmez, yalnız sayılar).
- Veri aktarımı şifreli (HTTPS). Silme: uygulama silinince yerel veriler silinir; e-posta listesinden çıkış
  e-postadaki bağlantıyla; hesap uygulamada Ayarlar › Hesap › Hesabı sil ile, e-postadaki bağlantıyla onaylanınca
  silinir (standart 5.21).
- **Hesap silme adresi** (Play Console › Uygulama içeriği › Veri güvenliği › "Hesap silme" alanı; hesap açılabilen
  uygulamalarda zorunlu): https://bumbagroup.com/en/hesap-silme/saat-tarih (Türkçe: https://bumbagroup.com/hesap-silme/saat-tarih; standart 5.23, merkezde).
  Sayfa uygulamayı kurmadan silme yolunu da anlatır (bilgi@bumbagroup.com'a hesabın e-postasından yazmak).
  Bu alan ve hesap beyanı, hesap ekranları olan sürümle birlikte doldurulur.
- Reklam yok, izleme yok, istatistik yok.

Gizlilik politikası adresi: https://time.bumba.tr/gizlilik/ (İngilizce: https://time.bumba.tr/en/privacy/).

## 5. Wear OS, kısayollar ve ekran koruyucu (30 Ekim 2026, sıradaki sürüm)

- **Wear OS uygulaması** (`mobile/android/wear`, paket adı telefonla aynı `tr.bumba.time`, minSdk 30): Play Console'da
  "Form faktörleri" › Wear OS eklenir, Wear OS ekran görüntüleri (`wear-saat.png` CI artifact'inde) ve ayrı sürüm
  (Wear OS kanalı) yüklenir. Bağımsız çalışır (`com.google.android.wearable.standalone` = true). İzin: yalnız yaklaşık
  konum ("Konumum" seçilirse, saatte hesap için; hiçbir yere gönderilmez). Kutucuk ve iki komplikasyon (sıradaki vakit,
  hicri tarih) internet kullanmaz.
- **Saat uygulaması istekleri** (`ClockIntentActivity`: SET_TIMER, SET_ALARM, SHOW_ALARMS, SHOW_TIMERS): çağıranın
  `com.android.alarm.permission.SET_ALARM` iznine sahip olması gerekir (AOSP saat uygulamasındaki gibi); yeni izin
  istemez, beyan gerekmez.
- **Ekran koruyucu** (`ClockDreamService`, BIND_DREAM_SERVICE) ve **süren sayaç bildirimleri** (kanal `live`):
  yeni izin yok.
- Veri güvenliği beyanı değişmez: saat tarafındaki konum cihazdan çıkmaz ("toplanmaz").
- **Saat kadranı** (`mobile/android/watchface`, Watch Face Format, kodsuz): ayrı paket `tr.bumba.time.watchface`
  (Play'de kadranlar ayrı uygulama olarak yayımlanır; "Watch face" kategorisi, Wear OS 4+). İzin yok, veri yok.
  Kadranın üst komplikasyonu varsayılan olarak saat uygulamasının "Sıradaki vakit" komplikasyonudur (saat uygulaması
  kurulu değilse gün doğumu/batımı).

## 6. Diğer izinler ve beyanlar (31 Ekim 2026, sıradaki sürüm)

- **Health Connect** (`android.permission.health.WRITE_EXERCISE`; okuma izni yok): Play Console › Uygulama içeriği ›
  Health Connect beyanı doldurulur. Yapıştır:

> The app writes one exercise session (type: high-intensity interval training, start and end time, title) to Health
> Connect when the user finishes an interval workout, only if the user turned on "Save to Health Connect". It does not
> read any health data and does not send health data anywhere.

  Gizlilik politikası Health Connect bölümünü içerir (gizlilik sayfası › Android uygulaması). İzin gerekçesi ekranı
  (`HealthRationaleActivity`) gizlilik sayfasını açar.
- **Diğer uygulamaların üzerinde göster** (`SYSTEM_ALERT_WINDOW`): yalnız yüzen saat için; kullanıcı sistem ayarlarından
  verir. Play'de ayrı beyan formu yok; inceleme sorarsa 1d'deki metin.
- **Rahatsız Etmeyin erişimi** (`ACCESS_NOTIFICATION_POLICY`): "Vakitte sessize al" (isteğe bağlı) için; kullanıcı
  sistem ayarlarından verir, beyan gerekmez.
- **Widget'lar ve Hızlı Ayarlar kutucukları** (zikirmatik, kronometre, tam ekran saat): yeni izin yok.
- Veri güvenliği: sabah günlüğü ve Health Connect'e yazılan antrenman uygulama
  sunucusuna gitmez ("toplanmaz"; Health Connect telefondaki sistem deposudur).
- **Mikrofon** (`RECORD_AUDIO`, 4 Kasım 2026): yalnız "sesli okuma" alarm görevinde; izin Alarm sayfasına ilk girişte sorulur (24 Aralık 2026); yalnız
  Android'in cihaz içi konuşma tanıması (Android 12+) kullanılır, ses kaydedilmez ve gönderilmez (cihaz içi tanıma yoksa
  yazma görevi). Beyan formu yok. Veri güvenliği: ses "toplanmaz" (yalnız cihazda, geçici işlenir).

## 7. Konum hatırlatıcıları, odak engeli ve Android TV (31 Ekim 2026, sıradaki sürüm)

- **İlk Play sürümünde YOK (5 Kasım 2026, sahibin onayı):** konuma bağlı hatırlatıcılar kapalı (`GeoAlarms.ENABLED = false`),
  manifestte `ACCESS_BACKGROUND_LOCATION` yok, bu yüzden aşağıdaki Konum izinleri beyanı ve video **gerekmez**. Özellik açılırsa
  izin manifeste geri eklenir ve beyan yapılır.
- **Arka planda konum** (`ACCESS_BACKGROUND_LOCATION`, ayrıca `ACCESS_FINE_LOCATION`): yalnız "Konuma bağlı
  hatırlatıcılar" için (Google Play hizmetleri bölge izleme; Android 10+ bölge bildirimini "Her zaman izin ver" olmadan
  vermez). İzin yalnız kullanıcı hatırlatıcı eklerken istenir. Play Console › Uygulama içeriği › **Konum izinleri**
  beyanı doldurulur ve kısa video istenir. Yapıştır:

> Location reminders: the user can add a reminder for a place they choose ("when I arrive" or "when I leave"). The
> app registers a geofence with Google Play services; Android needs "Allow all the time" location access to deliver
> geofence events while the app is closed. The location is used only on the device to trigger the reminder; it is not
> sent to any server, shared or used for ads. Without background access, the reminders do not work and the rest of
> the app is unaffected.

  **Video:** Araçlar › Alarm › Konuma bağlı hatırlatıcılar › + → "Şu anki konumumu kullan" → Kaydet → izin ekranında
  "Her zaman izin ver" → bildirimin bölgeye girişte gelmesi (emülatörde konum değiştirerek). 30–60 sn.
- **Kullanım erişimi** (`PACKAGE_USAGE_STATS`): yalnız odak engeli için; kullanıcı Ayarlar'dan verir, Play'de ayrı beyan
  formu yok. Uygulama listesi yalnız başlatıcı uygulamalarını sorgular (`<queries>` içinde LAUNCHER niyeti;
  `QUERY_ALL_PACKAGES` yok).
- **Takvim etkinliğine alarm:** mevcut takvim izinlerini kullanır (yeni izin yok).
- **Android TV:** `TvActivity` (LEANBACK_LAUNCHER, banner `res/drawable-xhdpi/tv_banner.png`), manifestte
  `android.software.leanback` ve `android.hardware.touchscreen` zorunlu değil. Play Console › Kurulum › Gelişmiş ayarlar ›
  Form faktörleri'nde **Android TV** eklenir; TV için en az bir ekran görüntüsü (1920×1080; CI `tr-tv.png` örneği) ve
  320×180 banner istenir, TV incelemesi ayrıca yapılır.
- Veri güvenliği: konum hatırlatıcısının yeri ve odak engeli için okunan uygulama adı cihazdan çıkmaz ("toplanmaz").

## 8. Yayın paketi ve ilk yükleme (29 Kasım 2026)

Hesap: Bumba'nın ortak kişisel hesabı, geliştirici adı "Bumba Group" (standart 5.48 "Mağaza hesapları"; hesap e-postası,
kimlikleri ve satıcı bilgileri depoya yazılmaz).
İmzalı paketler `.github/workflows/android-release.yml` ("Android yayın paketi") ile üretilir; yalnız elle, her
çalıştırma patrona sorulur. Play'e yükleme yapmaz, paketler artifact olarak iner (`android-play-paketleri-<N>`).

- **Yükleme anahtarı:** Play App Signing açık kalır (uygulama imza anahtarını Google üretir ve saklar); bizim
  anahtarımız yalnız yükleme anahtarıdır. Kaybolursa Play Console › Uygulama bütünlüğü'nden sıfırlanır.
  Anahtar bir kez `anahtar` işiyle üretilir (geliştirme dalından çalıştırılır, ana dala yazmaz), GitHub gizli
  değişkeni `ANDROID_UPLOAD_PASSPHRASE` (en az 32 rastgele karakter; patron Settings › Secrets and variables ›
  Actions'tan ekler, ayrıca kendi parola yöneticisinde saklar) ile AES-256 şifrelenip
  `mobile/android/upload-key.p12.enc` olarak depoya yazılır. Anahtarın şifresiz hâli hiçbir yere yazılmaz.
- **Paketler:** `paket` işi: telefon/tablet (`tr.bumba.time`, sürüm kodu çalıştırma numarası), Wear OS (aynı paket
  adı, sürüm kodu 100.000.000 + çalıştırma numarası; Play'de aynı uygulamanın Wear OS form faktörü), saat kadranı
  (`tr.bumba.time.watchface`, ayrı uygulama; kodsuz paket dex içeremediği için R8 açık).
- **İlk yükleme (elle):** Play Console › Uygulama oluştur → Test › Kapalı test › yeni sürüm → `app-release.aab`.
  Kişisel hesapta üretime geçmeden önce kapalı testte en az 12 kişi 14 gün kesintisiz kalır.

## 9. Uygulama içeriği (App content) kontrol listesi (30 Kasım 2026, standart 5.48)

Play Console › Uygulama içeriği'ndeki bölümler, ilk kapalı test sürümünden önce hepsi doldurulur:

- **Gizlilik politikası:** https://time.bumba.tr/en/privacy/ (Türkçe https://time.bumba.tr/gizlilik/; "Android
  uygulaması" bölümü).
- **Reklamlar:** uygulamada reklam yok.
- **Uygulama erişimi (App access):** uygulamanın tamamı girişsiz kullanılır; yalnız halkalar ve gruplar hesap ister.
  "Bazı işlevler kısıtlı" seçilir, deneme hesabının e-posta ve şifresi yalnız Play Console'a girilir (depoya ve sohbete
  yazılmaz; hesap gerçek sunucuda, e-postası doğrulanmış, içinde bir halka ve bir grup olur; App Store'daki deneme
  hesabıyla aynı olabilir).
- **Hedef kitle ve içerik:** uygulama çocuklara yönelik değil. Öneri: yaş grupları 13 ve üstü (davetli gruplarda
  kullanıcı adları olduğu için 13 altı seçilmez, Aileler politikasına girilmez); seçim gönderimde patrona sorulur.
- **İçerik derecelendirmesi (IARC):** şiddet, cinsellik, kumar, uyuşturucu yok; kullanıcı etkileşimi **Evet**
  (4. bölüm, UGC), konum paylaşımı **Hayır**, dijital satın alma yok.
- **Veri güvenliği:** 4. bölüm; gizlilik sayfasıyla aynı.
- **Hesap silme:** uygulama içi yol Ayarlar › Hesap › Hesabı sil; giriş istemeden açılan adres
  https://bumbagroup.com/en/hesap-silme/saat-tarih. Silinmeyip saklananlar ve nedeni: sunucu yedeklerinde en çok 30
  gün (sonra kendiliğinden silinir), öbür Bumba ürünlerindeki hesaplar ayrıdır, telefondaki veriler uygulama
  silinince gider.
- **Haber uygulaması:** değil. **Devlet uygulaması:** değil. **Finans özellikleri:** yok (zekât hesaplayıcısı yalnız
  hesap yapar, ödeme yok). **Sağlık:** Health Connect'e yalnız yazma (6. bölüm), sağlık uygulaması değil.
- **İzin beyanları ve videolar:** 1–3, 6 ve 7. bölümler; videolar patronun Android telefonunda çekilir (her biri
  30 sn civarı, YouTube'da liste dışı).
- **Mağaza sayfası:** `mobile/android/fastlane/metadata/android/` (23 dil; Play'de telif alanı yok).


## 10. Mağaza görsellerinde ilk sıra: söz sayfası (4 Aralık 2026, patronun isteği)
Her dil sürümünde telefon, 7 inç ve 10 inç tablet ekran görüntülerinin **ilki** söz sayfasıdır: "Reklam yok, ücret yok, üyelik şart
değil, çerez yok, takip yok; tamamen ücretsiz, halka hizmet" (23 Play dilinde; metinler `mobile/ios/fastlane/captions.json` "soz").
Üretmek için: `node mobile/ios/scripts/frame-screenshots.mjs --play <klasör>` → `<Play dili>/images/{phoneScreenshots,
sevenInchScreenshots,tenInchScreenshots}/00-soz.png` (1080×1920, 1200×1920, 1600×2560). Play Console › Ana mağaza girişi'nde
her dilde ilk görsel olarak yüklenir; diğer ekran görüntüleri arkasından gelir. "Üyelik yok" yazılmaz (üyelik isteğe bağlı,
halkalar ve gruplar üyelik ister; patronun onayı "Üyelik şart değil").

## 11. Mağaza ekran görüntüleri ve öne çıkan görsel (8 Aralık 2026, patronun kararı, soru 84: bütün diller)
Her Play dilinde 8 telefon görseli (1080×1920: önce söz sayfası, sonra 7 ekran; App Store'daki sırayla, Vakitler'i başta
soran dillerde Vakitler ikinci, diğerlerinde sonda; 24 Aralık 2026'dan beri, patronun onayı soru 117: saat, vakitler,
takvim, hava, dünya, araçlar, gece; alt çubuk yeni kurulumdaki gibi Saat · Hava · Takvim · Ekle · Tümü, takvimde hava satırı yok,
imsakiye ve uyku sette yok) ve öne çıkan görsel (1024×500; simge, mağaza adı, söz satırları).
Üretmek için: `./gradlew :app:testDebugUnitTest --tests '*PlayStoreScreensTest*' -Pplay.shots` (ham ekranlar
`app/build/screens/play/<Play dili>/`), sonra `node mobile/ios/scripts/frame-screenshots.mjs --play-shots
mobile/android/app/build/screens/play <çıktı>` → `<çıktı>/<Play dili>/images/{phoneScreenshots/*.png,featureGraphic.png}`.
Görseller depoya girmez; Play Console › Ana mağaza girişi'nde her dilde elle yüklenir. Az, fa, fil başlıkları makine çevirisi.

## 12. Play Console ekranları, gerçek sırasıyla (20 Aralık 2026, patronun isteği: "not al, başka uygulamada da doğru yönlendir")
Patronun ekran görüntülerinden; Play Console Türkçe arayüzündeki soru metinleri ve Saat Tarih'in cevabı. Başka Bumba
uygulamasında aynı sıra izlenir, cevap o uygulamanın özelliklerine göre verilir.

**12.1 Uygulama oluştur formu** (paket adı ve imzalama artık burada): Uygulama adı · **Paket adı** (`tr.bumba.time`;
"Müsaitlik durumunu kontrol edin" ile denetlenir, sonradan değişmez) · Varsayılan dil · Uygulama veya oyun · Ücretsiz
veya ücretli · bilgi kutusu "Otomatik korumadan yararlanırsınız" (seçim yok) · Beyanlar: Geliştirici Program
Politikaları, **Play Uygulama İmzalama Hizmet Şartları**, ABD ihracat yasaları (üçü işaretlenir).

**12.2 Kontrol paneli sırası:** Dahili test (kilitsiz, inceleme yok) · "Uygulamanızın kurulumunu tamamlayın":
Gizlilik politikası, Oturum açma bilgileri, Reklam, İçerik derecelendirme, Hedef kitle, Veri güvenliği, Resmî kurum
uygulamaları, Finans ile ilgili özellikler, Sağlık, Tüccar durumu, Kategori ve iletişim, Mağaza girişi · Kapalı test
(kurulum bitene kadar kilitli) · Üretim. Dahili test kapalı testin ön koşulu değildir; dahili teste yüklenen paket
kapalı testte "Kitaplıktan ekle" ile yeniden seçilir.

**12.3 Test kullanıcı listesi:** adres üst kutuya yazılır ve **Enter**'a basılır; alttaki "E-posta adresleri" kutusuna
geçmeden "Değişiklikleri kaydet" açılmaz.

**12.4 Oturum açma bilgileri:** sıradan bir **deneme üyesi** (yönetici hesabı bilgi@bumbagroup.com değil); adres ve
şifre yalnız bu ekrana; "Diğer bilgiler" İngilizce. Sürüm 6'dan (sonraki paket) beri giriş ekranında ve halka/grup
ekranlarında **"Demoyu gez"** de var (23 Aralık 2026, patronun isteği; hesapsız, salt okunur örnek halka ve gruplar,
`Demo.kt`); "Diğer bilgiler"e eklenebilir: `Or tap "Explore the demo" on the sign-in screen (sample data, read-only).`

**12.5 İçerik derecelendirmesi** (kategori "Diğer Tüm Uygulama Türleri"):
- İndirilen uygulama: paket derecelendirmeye konu içerik barındırıyor mu → Hayır.
- Kullanıcı içeriğinin paylaşılması: kullanıcılar sesli/metin/resim yoluyla etkileşebiliyor mu → **Evet** (halka, grup,
  görünen ad) · içeriğin asıl kaynağı kullanıcı içeriği mi → Hayır · çıplaklık paylaşımı → Hayır · sansürsüz gerçek
  şiddet → Hayır · engelleme özelliği → Evet · bildirme özelliği → Evet · sohbet denetleniyor mu → Evet (sohbet yok;
  adlar süzgeçten geçer, bildirimler incelenir) · etkileşimler yalnız davet edilenlerle sınırlanabiliyor mu → Evet.
- Online içerik: indirmenin parçası olmayan, uygulamadan erişilen içeriği öne çıkarıyor mu (Netflix filmleri, Spotify
  şarkıları, haber makaleleri örneği) → Saat Tarih'te Hayır seçildi (Kâbe ve Medine canlı yayınları resmî yayıncının iki kanalı,
  katalog değil; hava ve harita veridir).
- Yaş kısıtlamasına tabi ürünler (sigara, alkol, silah, kumar) → Hayır.
- Çeşitli: gerçek ve tam konumu diğer kullanıcılarla paylaşıyor mu → Hayır · dijital ürün satın alma → Hayır · nakit
  ödül, hediye kartı, kripto, NFT → Hayır · web tarayıcısı ya da arama motoru mu → Hayır · esas olarak haber ya da
  eğitim ürünü mü → Hayır.
- Sonra Kaydet › Sonraki › Özet › "Derecelendirmeleri uygula".
- Sonuç (20 Aralık 2026): her bölgede "tüm yaşlar" (ClassInd L, ESRB Everyone, PEGI 3, USK 0, IARC 3+, Rusya ve Güney
  Kore 3+), etkileşimli öğe "Kullanıcı Etkileşimi". Güney Kore'deki GRAC uyarısı yalnız oyunlar içindir.

**12.6 Veri güvenliği CSV'si:** Play Console › Veri güvenliği › "CSV'ye aktar" boş şablonu verir (her soru ve cevabın
`PSL_…` kimliği; seçilen satırda "Response value" `true`, metin cevaplarda metin). Saat Tarih'in doldurulmuş hâli
`mobile/android/play-data-safety.csv` (4. bölümle aynı: Ad, E-posta, Kullanıcı kimlikleri, Siyasi görüş veya dini inanç,
Yaklaşık konum, Kullanıcı tarafından oluşturulan diğer içerikler; hepsi toplanır, paylaşılmaz, kısa süreli değil,
isteğe bağlı; aktarımda şifreli; hesap e-posta + şifre; "uygulama dışında oluşturulan hesap" sorusu boş bırakılır (uygulamada hesap açılabildiği için Play bu soruya cevap kabul etmiyor: "PSL_HAS_OUTSIDE_APP_ACCOUNTS sorusuna yanıt veremezsiniz");
hesap silme ve veri silme adresleri). "CSV'den içe aktar" ile yüklenir, Önizleme'de denetlenip kaydedilir. Başka
uygulamada önce o uygulamanın kendi şablonu alınır (soru listesi değişebilir), bu dosya örnek olarak kullanılır.
Veri türü değişirse (yeni izin, yeni sunucuya giden veri) CSV ve 4. bölüm birlikte güncellenir.

**12.7 Finans ile ilgili özellikler:** liste (bankacılık ve krediler, ödemeler ve para transferi, satın alma
sözleşmeleri, alım satım ve fonlar, destek hizmetleri, diğer) ya da en alttaki "Uygulamamda finans ile ilgili özellik
sağlanmıyor". Saat Tarih: yalnız en alttaki (zekât hesaplayıcısı ödeme almaz, yalnız hesap yapar); ikinci adım
"Dokümanlar" bu seçimde istenmez.

**12.8 Sağlık uygulamaları** (iki adım: özellikler, bölgesel koşullar): Health Connect izni (`WRITE_EXERCISE`) olan
uygulamada en az bir sağlık özelliği seçilmek zorunda (yoksa izin manifestten kaldırılmalı). Gruplar: Sağlık ve fitness
(aktivite ve fitness, beslenme ve kilo, âdet takibi, uyku yönetimi, stres yönetimi/rahatlama/zihinsel netlik), Tıp
(11 madde), İnsan odaklı araştırmalar, Diğer. Saat Tarih: **Aktivite ve fitness** (aralık antrenmanı, Health
Connect'e yazma), **Uyku yönetimi** (uyku planı, yatma hatırlatması, akıllı alarm, uyku sesleri), **Stres yönetimi,
rahatlama, zihinsel netlik** (nefes egzersizi); Tıp ve araştırma maddeleri boş.

**12.9 Uygulama düzeyinde tacirlik durumu ve Hizmet Şartları:** hesaptaki satıcı (tacir) beyanı uygulamaya devralınır;
"Satıcı durumunuz bu uygulama için geçerli mi" → Saat Tarih'te **Evet** (hesap düzeyindeki karar, soru 13; "Hayır" AEA ve
BK kullanıcılarına tüketici koruma yasalarının bu uygulamada geçerli olmadığını bildirir). Hizmet Şartları URL'si
(isteğe bağlı, dünyada herkese açık, giriş istemeyen HTML sayfası): https://bumbagroup.com/en/uyelik-sozlesmesi.

**12.10 Mağaza ayarları:** kategori Araçlar; "Etiketleri yönet" (en çok 5, "Filtre ekle" ile aranır; "Saat ve alarm"
tek etiket). Saat Tarih (20 Aralık 2026): Saat ve alarm, Takvim, Hava durumu, Dini metin, Uyku. İletişim e-postası
bilgi@bumbagroup.com, web sitesi https://time.bumba.tr, telefon boş. "Harici pazarlama" (Google Play dışında tanıtım)
işaretli kalır.

**12.11 Varsayılan mağaza girişi** (Büyüt › Mağaza girişleri): dil seçici (varsayılan tr-TR; diğer diller "Yapay zeka ile
çevirileri içe aktarın" ya da elle), Yaygın metin öğeleri (ad 30, kısa açıklama 80, tam açıklama 4000), Yaygın görsel
öğeler (simge 512×512 PNG/JPEG ≤1 MB, özellik grafiği 1024×500 ≤15 MB, YouTube videosu isteğe bağlı), Telefon öğeleri
(2–8 ekran görüntüsü, 9:16; tanıtım için kenarı ≥1080 en az 4), katlanabilir cihaz, tablet, masaüstü ve Android XR
bölümleri isteğe bağlı. Kaynaklar: `fastlane/metadata/android/<dil>/`, `marka/ikon-512.png`, 11. bölümdeki görseller.

**12.12 Mağaza metinleri (22 Aralık 2026, patronun kararı, soru 92):** Play'in varsayılan dili Türkçe. Türkçe ve Müslüman
nüfusun çoğunlukta olduğu dillerde (ar, id, ur, fa, az, ms, bn) ad namaz vakitleriyle ("Saat Tarih: Namaz Vakitleri"
vb.), kısa açıklama namaz, ezan, kıble, Kur'an ve hava durumuyla başlar; tam açıklamada "Namaz vakitleri, Kur'an ve
kıble" ile "Hava durumu" bölümleri ilk sırada. Öbür dillerde nötr ad kalır. Bütün dillerde "hesap yok" yerine "üyelik
şart değil" anlamı.
Uygulama adı her dilde App Store'daki adın aynısıdır (22 Aralık 2026, patronun kararı); App Store'da olmayan dillerde
(fa, az, fil) Play'e özgü ad kalır. App Store'daki ad değişirse Play `title.txt` de değişir.

**12.13 Kapalı test sürümü ve beyanlar (22 Aralık 2026):** Kapalı test › Ülke seç (bütün ülkeler, sayfanın altındaki
Kaydet şart) › Test kullanıcıları (Google Grubu da olur; geri bildirim `bilgi@bumbagroup.com`) › Yeni sürüm (Kitaplıktan
ekle, sürüm 4). Önizlemede iki beyan istendi: **Tam ekran intent** (temel işlev "Çalar saat", ön izin "Evet") ve **Ön plan
hizmeti izinleri** (Sağlık › Diğer, Medya oynatma › Medya oynatma, Özel kullanım › Diğer; her biri video bağlantısı +
açıklama; açıklamalar 1–1f'de). Videolar emülatörde `android-videos.yml` (`scripts/play-videos.sh`, yalnız elle) ile
çekildi, Bumba Group YouTube kanalına liste dışı yüklendi. Çekimde bulunan hata: kademeli sesli alarmın bildirimi
`setSilent` yüzünden kilitli ekranda tam ekran açılmıyordu (düzeltildi; sürüm 4'te var, sonraki pakette düzelir).
Yayın özetinde ayrıca **Reklam kimliği beyanı** istendi (Android 13+ hedefleyen her uygulama; bizde "Hayır", reklam kimliği
izni ve kitaplığı yok). Video bağlantıları: Sağlık `wa17fmdyYCA`, Medya oynatma `bq3_FIZ4qJM`, Özel kullanım `s9wOYIK-Gl4`
(YouTube, liste dışı; Upload-Post'un ortak YouTube kotası dolunca yükleme ertesi gün 08:00 UTC'den sonra kendiliğinden
yapıldı). 23 Aralık 2026'da patronun onayıyla (soru 101) "17 değişikliği incelemeye gönder"e basıldı; kapalı test
sürüm 4 aynı gün onaylandı (bildirim "Uygulama güncellemesi yayınlandı" = kapalı test açıldı). Katılım bağlantısı:
Kapalı test › Alpha › Test kullanıcıları › en altta "Web'de katılın" › Bağlantıyı kopyala; gruba tek e-postayla
gönderilir (bağlantıyı açan hesap telefondaki Play hesabıyla aynı olmalı). 14 gün 12+ katılımcıyla sayılır.
