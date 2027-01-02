package tr.bumba.time

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/**
 * Alarm: saat, etiket, günler (ISO 1 pazartesi … 7 pazar; boş = bir kez), erteleme süresi (dk; 0 = yok) ve sınırı
 * (`snoozeMax`; 0 = sınırsız), "sonraki alarmı atla" (`skipUntil`, ms), ses (zil sesi adresi; boş = varsayılan alarm
 * sesi), titreşim, kademeli ses (`rise`) ve "resmî tatillerde çalmasın" (`skipHolidays`; yalnız tekrarlayan alarmda,
 * tam gün resmî tatiller calendar.json'dan; yarım gün arifelerde çalar). iOS'taki AlarmItem ile aynı alanlar (ses ve
 * titreşim yalnız Android'de). Eski kayıtlardaki `repeats` okunurken günlere çevrilir.
 */
data class AlarmItem(
    val id: String = UUID.randomUUID().toString(),
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val days: List<Int> = emptyList(),
    val enabled: Boolean = true,
    val snooze: Int = 5,
    val skipUntil: Long = 0,
    val sound: String = "",
    val snoozeMax: Int = 0,
    val rise: Boolean = false,
    val skipHolidays: Boolean = false,
    /** Gün doğumu ışığı: alarmdan bu kadar dakika önce tam ekran saat yavaşça aydınlanır (0 = kapalı; rakip analizi #17) */
    val sunrise: Int = 0,
    /** Kapatma görevi (rakip analizi #13): none, math, shake, steps, code; zorluk (matematik 1–3); kayıtlı kod (QR/barkod) */
    val task: String = "none",
    val taskLevel: Int = 2,
    val code: String = "",
    /** Uyanma denetimi: kapattıktan 5 dk sonra "Uyanık mısınız?"; cevap gelmezse yeniden çalar */
    val wakeCheck: Boolean = false,
    /** Çalmadan bu kadar dakika önce sessiz "yaklaşan alarm" bildirimi, içinden atlanabilir (0 = kapalı; rakip analizi #19).
     *  Yeni alarmda 30, önceki sürümden gelen alarmda kapalı (iOS'taki AlarmItem ile aynı). */
    val preNotify: Int = 30,
    /** Çalarken saati telefonun konuşma motoruyla söyler (rakip analizi #20; AlarmRingService) */
    val speak: Boolean = false,
    /** Esnek tekrar (rakip analizi listesi #74; iOS ile aynı alanlar): bir kezlikte belirli tarih (ISO), tekrarlayanda kaç
     *  haftada bir (1–2; başlangıç haftası `anchor`, ISO pazartesi) ve bitiş tarihi (ISO, o gün dahil) */
    val date: String = "",
    val every: Int = 1,
    val anchor: String = "",
    val until: String = "",
    /** Telefondaki şarkıyla alarm (27 Aralık 2026; iOS'taki AlarmMusic ile aynı): `music` uygulamanın kopyasının anahtarı
     *  (files/alarm-music/<anahtar>), `musicName` gösterilen ad, `musicStart` çalan 30 saniyelik bölümün başı (sn) */
    val music: String = "",
    val musicName: String = "",
    val musicStart: Int = 0,
    /** Müzik bağlantısı (29 Aralık 2026, patronun kararı soru 27): alarm kendi sesiyle çalar, kapatınca günaydın kartında
     *  "Müziği aç" bu bağlantıyı (Spotify, YouTube, radyo) kendi uygulamasında açar; iOS ile aynı alan */
    val link: String = "",
    /** Akıllı alarm (31 Ekim 2026; iOS ile aynı alan): alarmdan önceki bu kadar dakikada uyku oturumu hafif uyku (hareket)
     *  algılarsa erken çalar; 0 = kapalı (SmartSleep) */
    val smart: Int = 0,
    /** 2. analiz #42: sakin ön alarm (dk; 0 = kapalı); #52: uyku planının kalkış alarmı (plan değişince güncellenir).
     *  27 Aralık 2026 (iOS ile eşitleme): sallayınca erteleme, kapanınca uygulama açma, duvar kâğıdı, ses düzeyi, titreşim
     *  seçimi, ertelemek için görev ve ses/güç tuşu kalktı; eski kayıtlardaki bu alanlar okunmaz. */
    val preAlarm: Int = 0,
    val sleepPlan: Boolean = false,
    /** 2. analiz #40: her ertelemede süre yarıya iner (en az 1 dk); "HH:MM" sonrasında erteleme kapalı */
    val snoozeShrink: Boolean = false,
    val snoozeEnd: String = "",
    /** 2. analiz #132: bu şehrin saatiyle çalar (IANA; boş = telefonun saat dilimi) */
    val tz: String = "",
    /** 2. analiz #153: güneşe bağlı (rise/set) ± dakika; saat her gün seçili yerin doğuş/batışından hesaplanır */
    val sun: String = "",
    val sunOffset: Int = 0,
    /** 2. analiz #34: asıl görevden sonra yapılacak görevler (en çok 2; "random" her çalmada rastgele seçilir) */
    val chain: List<String> = emptyList(),
) {
    /** Kapatırken sırayla istenecek görevler (asıl görev + zincir; rastgele olanlar çözülmüş) */
    fun taskChain(random: kotlin.random.Random = kotlin.random.Random.Default): List<String> =
        (listOf(effectiveTask) + chain.map { fix(it) }).filter { it != "none" }.map { if (it == "random") RANDOM_TASKS.random(random) else it }

    /** Kamera kullanan görevler (kod okutma, yer ve nesne fotoğrafı) 24 Aralık 2026'da, ışık görevi 27 Aralık 2026'da
     *  (iOS'ta ışık algılayıcısı yok) kalktı: eski kayıtlarda matematik sorulur */
    private fun fix(t: String) = if (t in CAMERA_TASKS || t == "light") "math" else t

    /** Kapatırken istenecek görev; yoksa "none" */
    val effectiveTask: String get() = fix(task)

    val title: String get() = label.ifEmpty { L("tools.alarm.defaultLabel") }
    val timeText: String get() {
        if (sun.isNotEmpty()) {
            val next = nextAt()
            if (next != NEVER) return Fmt.time(java.time.Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault()))
        }
        return Fmt.time(LocalDateTime.now().withHour(hour).withMinute(minute).atZone(ZoneId.systemDefault()))
    }

    /** Listede saatin altına: "Gün doğumu − 15 dk" ya da "Londra saatiyle · burada 10:00" */
    val anchorText: String? get() = when {
        sun.isNotEmpty() -> L(if (sun == "rise") "alarm.base.rise" else "alarm.base.set") + " · " + sunOffsetText(sunOffset)
        tz.isNotEmpty() -> {
            val city = City.all.firstOrNull { it.zone.id == tz }?.displayName ?: tz.substringAfterLast('/').replace('_', ' ')
            val next = nextAt()
            val local = if (next != NEVER) " · " + T("alarm.tzHere", Fmt.time(java.time.Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault()))) else ""
            T("alarm.tzCity", city) + local
        }
        else -> null
    }

    /** "Bir kez", "Her gün", "Hafta içi" ya da gün kısaltmaları; belirli tarih, iki haftada bir ve bitiş tarihi eklenir */
    val repeatText: String get() {
        var text = when {
            days.isEmpty() -> parse(date)?.let { Fmt.dayMonth(it) } ?: L("tools.alarm.once")
            days.toSet().size == 7 -> L("alarm.everyDay")
            days.toSet() == WEEKDAYS.toSet() -> L("tools.alarm.weekdays")
            else -> days.sorted().joinToString(" ") { L("tools.alarm.dayNames.${it - 1}") }
        }
        if (days.isNotEmpty() && every > 1) text += " · " + L("alarm.biweekly")
        if (days.isNotEmpty()) parse(until)?.let { text += " · " + T("alarm.untilShort", Fmt.dayMonth(it)) }
        return text
    }

    /** Esnek tekrar kuralı: bu gün çalar mı */
    fun allows(d: LocalDate): Boolean {
        parse(until)?.let { if (d.isAfter(it)) return false }
        if (days.isEmpty()) return parse(date)?.let { it == d } ?: true
        if (d.dayOfWeek.value !in days) return false
        val a = parse(anchor)
        if (every > 1 && a != null) {
            val weeks = java.time.temporal.ChronoUnit.WEEKS.between(a.minusDays(a.dayOfWeek.value - 1L), d.minusDays(d.dayOfWeek.value - 1L))
            return Math.floorMod(weeks, every.toLong()) == 0L
        }
        return true
    }

    /** Alarmın saat dilimi: güneşe bağlıysa seçili yerin, şehre bağlıysa o şehrin (2. analiz #132), yoksa telefonun */
    val zone: ZoneId get() = when {
        sun.isNotEmpty() -> AppPlace.current().zone
        tz.isNotEmpty() -> runCatching { ZoneId.of(tz) }.getOrNull() ?: ZoneId.systemDefault()
        else -> ZoneId.systemDefault()
    }

    /** `d` günü (alarmın saat diliminde) çalma anı; güneşe bağlıysa doğuş/batış ± dakika, o gün güneş doğmuyor ya da
     *  batmıyorsa (kutup bölgesi) null */
    fun instantOn(d: LocalDate, zone: ZoneId = this.zone): Long? {
        if (sun.isEmpty()) return d.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
        val p = AppPlace.current()
        val m = sunMinutes(d, p.lat, p.lon, p.zone, sun == "rise") ?: return null
        return d.atStartOfDay().plusMinutes((m + sunOffset).toLong()).atZone(p.zone).toInstant().toEpochMilli()
    }

    /** `afterMs` sonrasındaki ilk çalma (atlama hesaba katılmaz); bir daha çalmayacaksa NEVER */
    fun occurrenceAfter(afterMs: Long): Long {
        val zone = zone
        if (days.isEmpty()) parse(date)?.let { d ->
            val ms = instantOn(d, zone) ?: return NEVER
            return if (ms > afterMs && allows(d)) ms else NEVER
        }
        // Güneşe bağlı alarmda eksi kayma önceki güne taşabilir: bir gün geriden başlanır
        var d = java.time.Instant.ofEpochMilli(afterMs).atZone(zone).toLocalDate().minusDays(1)
        repeat(17) {
            val ms = instantOn(d, zone)
            if (ms != null && ms > afterMs && allows(d)) return ms
            d = d.plusDays(1)
        }
        return NEVER
    }

    /** Bitiş tarihi geçti ya da belirli tarih geçmişte kaldı */
    fun expired(nowMs: Long = System.currentTimeMillis()): Boolean = nextAt(nowMs) == NEVER

    /** `beforeMs` öncesindeki son çalma (günaydın kartı için) */
    fun occurrenceBefore(beforeMs: Long): Long? {
        val zone = zone
        var d = java.time.Instant.ofEpochMilli(beforeMs).atZone(zone).toLocalDate().plusDays(1)
        repeat(10) {
            val ms = instantOn(d, zone)
            if (ms != null && ms <= beforeMs && ((days.isEmpty() && date.isEmpty()) || allows(d))) return ms
            d = d.minusDays(1)
        }
        return null
    }

    /** Sıradaki çalma (atlanan çalma ve istenirse resmî tatiller hariç) */
    fun nextAt(nowMs: Long = System.currentTimeMillis()): Long {
        var t = occurrenceAfter(maxOf(nowMs, skipUntil))
        val paused = days.isNotEmpty() && AlarmPause.range() != null
        if ((!skipHolidays || days.isEmpty()) && !paused) return t
        val zone = zone
        // Bayram en çok 4,5 gün sürer; tatil modu (2. analiz #44) uzun olabilir: 120 deneme (bütün günler kapalıysa ilk çalma kalır)
        repeat(120) {
            if (t == NEVER) return t
            val d = java.time.Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
            if (!(skipHolidays && days.isNotEmpty() && isHoliday(d)) && !(paused && AlarmPause.contains(d))) return t
            t = occurrenceAfter(t)
        }
        return occurrenceAfter(maxOf(nowMs, skipUntil))
    }

    /** Sıradaki çalma bir resmî tatile denk geldiği için kaydırıldı mı (listede not için) */
    fun holidaySkipped(nowMs: Long = System.currentTimeMillis()): Boolean =
        skipHolidays && days.isNotEmpty() && nextAt(nowMs) != occurrenceAfter(maxOf(nowMs, skipUntil))

    val skipping: Boolean get() = skipUntil > System.currentTimeMillis()

    fun toJson(): JSONObject = JSONObject().put("id", id).put("hour", hour).put("minute", minute).put("label", label)
        .put("days", JSONArray(days)).put("enabled", enabled).put("snooze", snooze).put("skipUntil", skipUntil)
        .put("sound", sound).put("snoozeMax", snoozeMax).put("rise", rise).put("skipHolidays", skipHolidays)
        .put("sunrise", sunrise).put("task", task).put("taskLevel", taskLevel).put("code", code).put("wakeCheck", wakeCheck)
        .put("preNotify", preNotify).put("speak", speak).put("date", date).put("every", every).put("anchor", anchor).put("until", until)
        .put("music", music).put("musicName", musicName).put("musicStart", musicStart).put("link", link).put("smart", smart).put("preAlarm", preAlarm)
        .put("sleepPlan", sleepPlan)
        .put("snoozeShrink", snoozeShrink).put("snoozeEnd", snoozeEnd).put("tz", tz).put("sun", sun).put("sunOffset", sunOffset)
        .put("chain", JSONArray(chain))

    companion object {
        private const val KEY = "alarms"
        /** Bir daha çalmayacak alarmın "sıradaki çalma"sı */
        const val NEVER = Long.MAX_VALUE
        fun parse(iso: String): LocalDate? = if (iso.isEmpty()) null else runCatching { LocalDate.parse(iso) }.getOrNull()
        val WEEKDAYS = listOf(1, 2, 3, 4, 5)
        val SNOOZE_CHOICES = listOf(0, 5, 10, 15, 20, 30)
        val SNOOZE_MAX_CHOICES = listOf(0, 1, 2, 3, 5)
        val SUNRISE_CHOICES = listOf(0, 10, 20, 30)
        val PRE_NOTIFY_CHOICES = listOf(0, 15, 30, 60)
        val SMART_CHOICES = listOf(0, 10, 20, 30)
        val PRE_ALARM_CHOICES = listOf(0, 10, 20, 30)
        fun sunOffsetText(m: Int): String = when {
            m == 0 -> L("alarm.sunExact")
            m < 0 -> T("alarm.sunBefore", -m)
            else -> T("alarm.sunAfter", m)
        }

        /** Rastgele görevde seçilenler (kayıt ya da sensör gerektirmeyenler) */
        val RANDOM_TASKS = listOf("math", "memory", "typing", "shake")
        val CAMERA_TASKS = setOf("code", "photo", "object")
        /** Seçilebilen görevler (kamera kullananlar hariç) */
        val TASK_KINDS: List<String> get() = tr.bumba.time.core.WakeTask.KINDS.filter { it !in CAMERA_TASKS }
        val SUN_OFFSETS = listOf(-60, -30, -15, 0, 15, 30, 60)
        /** Şehre bağlı alarmda seçilebilen dilimler: dünya saatleri şehirleri */
        val TZ_CHOICES: List<String> get() = City.all.map { it.zone.id }.distinct()

        /** Güneşin doğuşu ya da batışı (o yerin saatiyle, gece yarısından dakika; vakit düzeltmeleri olmadan, Mevsimler'deki
         *  gibi); kutup gününde/gecesinde null */
        fun sunMinutes(d: LocalDate, lat: Double, lon: Double, zone: ZoneId, rise: Boolean): Int? {
            val p = tr.bumba.time.core.PrayerTimes.Parameters(adjustments = tr.bumba.time.core.PrayerTimes.Adjustments(sunrise = 0.0, dhuhr = 0.0, maghrib = 0.0))
            val t = tr.bumba.time.core.PrayerTimes.times(d, lat, lon, zone, p)
            val h = (if (rise) t.sunrise else t.maghrib) ?: return null
            if (h.isNaN()) return null
            return Math.round(h * 60).toInt()
        }

        /** Gün doğumu ışığı seçili sıradaki alarm (tam ekran saat için): an ve pencere (dakika). Alarmdan 15 dk sonrasına
         *  kadar ışık yanık kaldığı için biraz geriden bakılır. */
        fun nextSunrise(nowMs: Long = System.currentTimeMillis()): Pair<Long, Int>? =
            load().filter { it.enabled && it.sunrise > 0 }
                .map { it.nextAt(nowMs - tr.bumba.time.core.SunriseLight.AFTER_MS) to it.sunrise }.filter { it.first != NEVER }
                .minByOrNull { it.first }

        /** Tam gün resmî tatil mi (takvim verisi; testte değiştirilebilir) */
        var isHoliday: (java.time.LocalDate) -> Boolean = { d ->
            runCatching { AppData.events[d]?.any { it.type == "holiday" } == true }.getOrDefault(false)
        }

        fun fromJson(o: JSONObject): AlarmItem {
            val days = o.optJSONArray("days")?.let { a -> (0 until a.length()).map { a.getInt(it) } } ?: when (o.optString("repeats", "once")) {
                "every" -> (1..7).toList()
                "weekdays" -> WEEKDAYS
                else -> emptyList()
            }
            return AlarmItem(
                o.getString("id"), o.getInt("hour"), o.getInt("minute"), o.optString("label"), days,
                o.optBoolean("enabled", true), o.optInt("snooze", 5), o.optLong("skipUntil", 0),
                o.optString("sound", ""), o.optInt("snoozeMax", 0), o.optBoolean("rise", false),
                o.optBoolean("skipHolidays", false), o.optInt("sunrise", 0),
                o.optString("task", "none"), o.optInt("taskLevel", 2), o.optString("code", ""), o.optBoolean("wakeCheck", false),
                o.optInt("preNotify", 0), o.optBoolean("speak", false),
                o.optString("date", ""), o.optInt("every", 1), o.optString("anchor", ""), o.optString("until", ""),
                music = o.optString("music", ""), musicName = o.optString("musicName", ""), musicStart = o.optInt("musicStart", 0), link = o.optString("link", ""),
                smart = o.optInt("smart", 0), preAlarm = o.optInt("preAlarm", 0),
                sleepPlan = o.optBoolean("sleepPlan", false),
                snoozeShrink = o.optBoolean("snoozeShrink", false), snoozeEnd = o.optString("snoozeEnd", ""),
                tz = o.optString("tz", ""), sun = o.optString("sun", ""), sunOffset = o.optInt("sunOffset", 0),
                chain = o.optJSONArray("chain")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            )
        }

        /** Arayüzsüz yeni alarm (asistan ve başka uygulamalar, ClockIntentActivity): kayıt + kurulum */
        fun addNew(c: android.content.Context, item: AlarmItem): List<AlarmItem> {
            val list = (load() + item).sortedWith(compareBy({ it.hour }, { it.minute }))
            save(list)
            AlarmScheduler.sync(c, list)
            return list
        }

        fun load(): List<AlarmItem> = runCatching {
            val a = JSONArray(Prefs.store.getString(KEY, "[]"))
            (0 until a.length()).map { fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())

        fun save(items: List<AlarmItem>) {
            Prefs.store.edit().putString(KEY, JSONArray(items.map { it.toJson() }).toString()).apply()
        }

        /** Ertelenmiş alarmın kimliğinden asıl alarm */
        fun find(id: String): AlarmItem? = load().firstOrNull { it.id == id.removePrefix(AlarmScheduler.SNOOZE) }
    }
}

/**
 * Alarm, zamanlayıcı ve pomodoro kurulumu (iOS'taki AlarmCenter). AlarmManager.setAlarmClock ile tam zamanında,
 * uygulama kapalıyken de çalar; telefon yeniden başlayınca ya da saat/dilim değişince yeniden kurulur
 * (RescheduleReceiver). Tam zamanlı alarm izni (Android 12+) yoksa yaklaşık zamanlı kurulur ve ekranda uyarı çıkar.
 * Çalma: alarm kanalında, alarm sesiyle ve sürekli (FLAG_INSISTENT) bildirim + kilit ekranında AlarmActivity.
 * Kademeli seste bildirim sessiz kanaldan gelir, ses AlarmRingService'te yükselerek çalar (kanal sesi yükseltilemez).
 * Erteleme sınırı: kullanılan erteleme sayısı "alarm.snoozed.<id>" kaydında; kapatınca ya da yeni çalmada sıfırlanır.
 */
object AlarmScheduler {
    const val CHANNEL_ALARM = "alarm"
    const val CHANNEL_TOOLS = "tools"
    const val ACTION_FIRE = "tr.bumba.time.ALARM_FIRE"
    const val EXTRA_ID = "id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_KIND = "kind"
    /** Ertelenen alarmın kimlik öneki */
    const val SNOOZE = "snooze-"
    const val SNOOZE_MIN = 5

    /** Tek seferlik kayıtlar: zamanlayıcı ve pomodoro bitişi */
    const val TIMER = "timer"
    const val POMODORO = "pomodoro"

    fun canExact(c: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun canNotify(c: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannels(c: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ALARM) == null) {
            val ch = NotificationChannel(CHANNEL_ALARM, L("tools.hub.cards.alarm.name"), NotificationManager.IMPORTANCE_HIGH)
            ch.setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
            ch.enableVibration(true)
            ch.vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            ch.lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            nm.createNotificationChannel(ch)
        }
        if (nm.getNotificationChannel(CHANNEL_TOOLS) == null) {
            val ch = NotificationChannel(CHANNEL_TOOLS, L("tab.tools"), NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(true)
            nm.createNotificationChannel(ch)
        }
    }

    /** Kademeli seste bildirimin sessiz kanalı (ses ve titreşim AlarmRingService'te) */
    private fun silentChannel(c: Context): String {
        val id = "alarm-silent"
        val nm = c.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(id) == null) {
            val ch = NotificationChannel(id, L("tools.hub.cards.alarm.name") + " · " + L("alarm.rise"), NotificationManager.IMPORTANCE_HIGH)
            ch.setSound(null, null)
            ch.enableVibration(false)
            ch.lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            nm.createNotificationChannel(ch)
        }
        return id
    }

    /** Alarmın kanalı: varsayılan seste "alarm"; başka ses için ayrı kanal (titreşim her zaman açık) */
    fun channelFor(c: Context, item: AlarmItem?): String {
        if (item == null || item.sound.isEmpty() || Build.VERSION.SDK_INT < 26) return CHANNEL_ALARM
        val id = "alarm-" + Integer.toHexString((item.sound + "|true").hashCode())
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(id) == null) {
            val uri = item.sound.takeIf { it.isNotEmpty() }?.let(android.net.Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val ch = NotificationChannel(id, L("tools.hub.cards.alarm.name") + " · " + soundTitle(c, item.sound), NotificationManager.IMPORTANCE_HIGH)
            ch.setSound(uri, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            ch.enableVibration(true)
            ch.vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            ch.lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            nm.createNotificationChannel(ch)
        }
        return id
    }

    /** Zil sesinin adı (boşsa "Varsayılan alarm sesi") */
    fun soundTitle(c: Context, sound: String): String =
        if (sound.isEmpty()) L("alarm.soundDefault")
        else if (AlarmTones.id(sound) != null) L("tone.${AlarmTones.id(sound)}")
        else runCatching { RingtoneManager.getRingtone(c, android.net.Uri.parse(sound))?.getTitle(c) }.getOrNull() ?: L("alarm.soundDefault")

    private fun pending(c: Context, id: String, title: String, kind: String, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            c, id.hashCode(),
            Intent(c, AlarmReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_TITLE, title).putExtra(EXTRA_KIND, kind),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun set(c: Context, atMs: Long, pi: PendingIntent, clock: Boolean) {
        val am = c.getSystemService(AlarmManager::class.java)
        if (!canExact(c)) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
            return
        }
        if (clock) {
            val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).putExtra("startTab", Tab.TOOLS.ordinal),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(atMs, show), pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }

    /** Alarm listesini kurar: kapalı ya da silinmiş olanlar iptal edilir */
    fun sync(c: Context, all: List<AlarmItem> = AlarmItem.load()) {
        // "Tüm bildirimler" kapalıyken alarmlar da kurulmaz (1 Ocak 2027, patronun isteği); alarmların kendi ayarı değişmez
        val items = if (NotifyAll.on) all else emptyList()
        val am = c.getSystemService(AlarmManager::class.java)
        val known = Prefs.store.getStringSet("alarms.scheduled", emptySet())!!
        for (id in known) pending(c, id, "", "alarm", PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it) }
        val now = System.currentTimeMillis()
        for (it in items.filter { it.enabled }) {
            val at = it.nextAt(now)
            if (at == AlarmItem.NEVER) continue
            set(c, at, pending(c, it.id, it.title, "alarm", PendingIntent.FLAG_UPDATE_CURRENT)!!, clock = true)
        }
        Prefs.store.edit().putStringSet("alarms.scheduled", items.filter { it.enabled }.map { it.id }.toSet()).apply()
        AlarmPre.sync(c, items, known)
        PreAlarm.sync(c, items, known)
        WearSync.push()
    }

    /** Tek seferlik çalma (zamanlayıcı, pomodoro, erteleme) */
    fun schedule(c: Context, id: String, atMs: Long, title: String, kind: String) {
        set(c, atMs, pending(c, id, title, kind, PendingIntent.FLAG_UPDATE_CURRENT)!!, clock = kind != POMODORO)
    }

    fun cancel(c: Context, id: String) {
        pending(c, id, "", "", PendingIntent.FLAG_NO_CREATE)?.let { c.getSystemService(AlarmManager::class.java).cancel(it) }
        NotificationManagerCompat.from(c).cancel(id.hashCode())
    }

    /** Uygulama ya da telefon yeniden başlayınca: alarmlar ve süren zamanlayıcı/pomodoro yeniden kurulur */
    fun restoreAll(c: Context) {
        Retired.cleanup(c)
        sync(c)
        GeoAlarms.sync(c)
        RamadanAlarms.sync(c)
        LiveNotifications.sync(c)
        val now = System.currentTimeMillis()
        for (t in TimerItem.load()) if (t.end > now) schedule(c, t.alarmId, t.end, t.doneTitle, TIMER)
        Prefs.store.getLong("hiit.start", 0).takeIf { it > 0 && Prefs.store.getLong("hiit.paused", 0) == 0L }?.let {
            val end = it + HiitConfig.load().totalSeconds * 1000L
            if (end > now) schedule(c, "hiit", end, L("hiit.done"), TIMER)
        }
    }

    private fun snoozeKey(id: String) = "alarm.snoozed." + id.removePrefix(SNOOZE)

    /** Bu çalmada erteleme süresi (dk); erteleme kapalıysa ya da sınır dolduysa 0 */
    fun snoozeMinutes(id: String, kind: String): Int {
        if (kind != "alarm") return 0
        val item = AlarmItem.find(id)
        val minutes = item?.snooze ?: SNOOZE_MIN
        val max = item?.snoozeMax ?: 0
        val count = Prefs.store.getInt(snoozeKey(id), 0)
        // 2. analiz #40: belli saatten sonra erteleme yok
        item?.snoozeEnd?.takeIf { it.length == 5 }?.let { end ->
            val now = java.time.LocalTime.now()
            if (!now.isBefore(java.time.LocalTime.parse(end))) return 0
        }
        if (minutes <= 0 || (max != 0 && count >= max)) return 0
        // Her ertelemede yarıya iner (10 → 5 → 2 → 1)
        return if (item?.snoozeShrink == true) maxOf(1, minutes shr count) else minutes
    }

    /** Çalan alarmın bildirimi: alarm sesi sürekli çalar; kilit ekranında AlarmActivity açılır.
     *  Kademeli seste ses hizmeti başlar (başlatılamazsa normal sesli bildirime dönülür). */
    fun ring(c: Context, id: String, title: String, kind: String) {
        ensureChannels(c)
        if (!canNotify(c)) return
        if (kind == WakeCheck.KIND) { WakeCheck.ask(c, id); return }
        val item = if (kind == "alarm") AlarmItem.find(id) else null
        // Kademeli ses, saati sesli söyleme ya da telefondaki şarkı: ses hizmette çalar
        if ((item?.rise == true || item?.speak == true || item?.music?.isNotEmpty() == true) && AlarmRingService.start(c, id, title, kind)) return
        runCatching { NotificationManagerCompat.from(c).notify(id.hashCode(), notification(c, id, title, kind, silent = false)) }
    }

    /** Çalan alarmın bildirimi (sessiz = kademeli seste, sesi hizmet çalar) */
    fun notification(c: Context, id: String, title: String, kind: String, silent: Boolean): android.app.Notification {
        val nid = id.hashCode()
        val full = PendingIntent.getActivity(
            c, nid,
            Intent(c, AlarmActivity::class.java).putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title).putExtra(EXTRA_KIND, kind)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun action(a: String) = PendingIntent.getBroadcast(
            c, nid + a.hashCode(),
            Intent(c, AlarmReceiver::class.java).setAction(a).putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title).putExtra(EXTRA_KIND, kind),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val time = Fmt.time(java.time.ZonedDateTime.now())
        val item = if (kind == "alarm") AlarmItem.find(id) else null
        val snoozeMin = snoozeMinutes(id, kind)
        return if (kind == POMODORO) {
            NotificationCompat.Builder(c, CHANNEL_TOOLS)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle(title)
                .setContentText(L("tools.hub.cards.pomodoro.name"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, nid,
                    Intent(c, MainActivity::class.java).putExtra("startTab", Tab.TOOLS.ordinal),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .build()
        } else {
            val b = NotificationCompat.Builder(c, if (silent) silentChannel(c) else channelFor(c, item))
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle(title)
                .setContentText(time)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .setOngoing(true)
            // Görevli alarm bildirimden kapatılamaz: dokununca alarm ekranı (görev) açılır
            if (item != null && item.effectiveTask != "none") b.addAction(0, L("wake.title"), full)
            else b.addAction(0, L("tools.alarm.stop"), action(ACTION_STOP))
            // Kademeli seste bildirim sessiz kanaldan gelir (ses AlarmRingService'te). setSilent kullanılmaz: grup uyarı
            // davranışını değiştirir ve Android kilitli ekranda tam ekran alarmı göstermez (22 Aralık 2026, emülatörde
            // "NO_FSI_SUPPRESSIVE_GROUP_ALERT_BEHAVIOR"; alarm sesi çalıyor ama ekran açılmıyordu)
            if (!silent) b.setSound(item?.sound?.takeIf { it.isNotEmpty() }?.let(android.net.Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                android.media.AudioManager.STREAM_ALARM)
            if (snoozeMin > 0) b.addAction(0, T("alarm.snoozeFor", snoozeMin), action(ACTION_SNOOZE))
            b.build().also { if (!silent) it.flags = it.flags or android.app.Notification.FLAG_INSISTENT }
        }
    }

    const val ACTION_STOP = "tr.bumba.time.ALARM_STOP"
    const val ACTION_SNOOZE = "tr.bumba.time.ALARM_SNOOZE"

    /** Kapat: bildirim ve kademeli ses durur, erteleme sayacı sıfırlanır */
    fun stop(c: Context, id: String) {
        silence(c, id)
        Prefs.store.edit().remove(snoozeKey(id)).apply()
        // Uyanma denetimi: 5 dk sonra soru, 2 dk içinde cevap yoksa yedek alarm
        if (AlarmItem.find(id)?.wakeCheck == true) WakeCheck.schedule(c, id.removePrefix(SNOOZE))
    }

    private fun silence(c: Context, id: String) {
        NotificationManagerCompat.from(c).cancel(id.hashCode())
        AlarmRingService.stop(c, id)
    }

    /** Ertele: sınır dolmadıysa erteleme sayacı artar ve `snooze` dk sonrasına tek seferlik alarm kurulur */
    fun snooze(c: Context, id: String, title: String) {
        val minutes = snoozeMinutes(id, "alarm")
        silence(c, id)
        if (minutes == 0) return
        val key = snoozeKey(id)
        Prefs.store.edit().putInt(key, Prefs.store.getInt(key, 0) + 1).apply()
        val sid = if (id.startsWith(SNOOZE)) id else SNOOZE + id
        schedule(c, sid, System.currentTimeMillis() + minutes * 60_000L, title, "alarm")
    }
}

/** Alarm, zamanlayıcı ve pomodoro anı geldi; bildirim düğmeleri (kapat, ertele) */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ID) ?: return
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: L("tools.alarm.defaultLabel")
        val kind = intent.getStringExtra(AlarmScheduler.EXTRA_KIND) ?: "alarm"
        when (intent.action) {
            AlarmScheduler.ACTION_STOP -> AlarmScheduler.stop(c, id)
            AlarmScheduler.ACTION_SNOOZE -> AlarmScheduler.snooze(c, id, title)
            WakeCheck.ACTION_AWAKE -> WakeCheck.awake(c, id)
            else -> {
                if (kind == "alarm" && !id.startsWith(AlarmScheduler.SNOOZE)) {
                    // Yeni çalma: erteleme sayacı sıfırlanır
                    Prefs.store.edit().remove("alarm.snoozed.$id").apply()
                    // Bir kezlik alarm kapanır; tekrarlı olanın sonraki çalması kurulur
                    val items = AlarmItem.load().map { if (it.id == id && it.days.isEmpty()) it.copy(enabled = false, skipUntil = 0) else it }
                    AlarmItem.save(items)
                    AlarmScheduler.sync(c, items)
                }
                AlarmScheduler.ring(c, id, title, kind)
                if (kind == PrayerAlarms.KIND) PrayerAlarms.sync(c, java.time.Instant.now().plusSeconds(60))
                if (kind == RamadanAlarms.KIND) RamadanAlarms.sync(c, java.time.Instant.now().plusSeconds(60))
            }
        }
    }
}

/**
 * Yaklaşan alarm bildirimi (rakip analizi #19; iOS'taki AlarmPreNotify): alarmdan `preNotify` dakika önce sessiz bildirim,
 * "Bu alarmı atla" düğmesi o çalmayı atlar (skipUntil). Her sync'te sıradaki çalma için yeniden kurulur.
 */
object AlarmPre {
    const val ACTION_PRE = "tr.bumba.time.ALARM_PRE"
    const val ACTION_SKIP = "tr.bumba.time.ALARM_PRE_SKIP"
    const val EXTRA_AT = "at"
    private const val CHANNEL = "alarm-pre"

    private fun pending(c: Context, id: String, at: Long, flags: Int): PendingIntent? = PendingIntent.getBroadcast(
        c, ("pre-$id").hashCode(),
        Intent(c, AlarmPreReceiver::class.java).setAction(ACTION_PRE).putExtra(AlarmScheduler.EXTRA_ID, id).putExtra(EXTRA_AT, at),
        flags or PendingIntent.FLAG_IMMUTABLE,
    )

    fun sync(c: Context, items: List<AlarmItem>, known: Set<String>) {
        val am = c.getSystemService(AlarmManager::class.java)
        for (id in known + items.map { it.id }) pending(c, id, 0, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it) }
        val now = System.currentTimeMillis()
        for (it in items) {
            if (!it.enabled || it.preNotify <= 0) continue
            val at = it.nextAt(now)
            if (at == AlarmItem.NEVER) continue
            val fire = at - it.preNotify * 60_000L
            if (fire <= now) continue
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fire, pending(c, it.id, at, PendingIntent.FLAG_UPDATE_CURRENT)!!)
        }
    }

    /** Sessiz bildirim: başlıkta alarmın saati, içinden atlama */
    fun show(c: Context, id: String, at: Long) {
        val item = AlarmItem.find(id) ?: return
        if (!item.enabled || !AlarmScheduler.canNotify(c)) return
        val nm = c.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, L("alarm.pre"), NotificationManager.IMPORTANCE_LOW))
        }
        val skip = PendingIntent.getBroadcast(
            c, ("preskip-$id").hashCode(),
            Intent(c, AlarmPreReceiver::class.java).setAction(ACTION_SKIP).putExtra(AlarmScheduler.EXTRA_ID, id).putExtra(EXTRA_AT, at),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val time = Fmt.time(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()))
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(T("alarm.preTitle", time))
            .setContentText(item.title + " · " + L("alarm.preBody"))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setTimeoutAfter(maxOf(60_000L, at - System.currentTimeMillis()))
            .addAction(0, L("alarm.preSkip"), skip)
            .build()
        runCatching { NotificationManagerCompat.from(c).notify(("pre-$id").hashCode(), n) }
    }

    /** O çalmayı atlar ve alarmları yeniden kurar */
    fun skip(c: Context, id: String, at: Long) {
        val items = AlarmItem.load().map { if (it.id == id) it.copy(skipUntil = at + 60_000L) else it }
        AlarmItem.save(items)
        AlarmScheduler.sync(c, items)
        NotificationManagerCompat.from(c).cancel(("pre-$id").hashCode())
    }
}

class AlarmPreReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ID) ?: return
        val at = intent.getLongExtra(AlarmPre.EXTRA_AT, 0L)
        when (intent.action) {
            AlarmPre.ACTION_PRE -> AlarmPre.show(c, id, at)
            AlarmPre.ACTION_SKIP -> AlarmPre.skip(c, id, at)
        }
    }
}

/** Telefon açılınca, uygulama güncellenince, saat ya da saat dilimi değişince alarmlar yeniden kurulur */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        AlarmScheduler.restoreAll(c)
    }
}


/** Müzik bağlantısı (soru 27): boşsa "", geçersizse null; şemasız yazılmışsa https:// eklenir (spotify: da kabul) */
object MusicLink {
    fun normalize(raw: String): String? {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        if (t.startsWith("spotify:")) return t
        val u = if ("://" in t) t else if ('.' in t && ' ' !in t) "https://$t" else return null
        val uri = runCatching { java.net.URI(u) }.getOrNull() ?: return null
        return if (uri.scheme?.lowercase() in setOf("https", "http") && !uri.host.isNullOrEmpty()) u else null
    }

    fun open(c: android.content.Context, link: String) {
        runCatching {
            c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/**
 * "Tüm bildirimler" (1 Ocak 2027, patronun isteği): kapalıyken vakit, özellik ve özet bildirimleri, alarmlar ve sahur/seher
 * alarmları kurulmaz, bekleyenler silinir; tek tek ayarlar değişmez, açınca hepsi eskisi gibi geri gelir. iOS'ta NotifyAll.
 */
object NotifyAll {
    const val KEY = "notify.all"
    private val state = androidx.compose.runtime.mutableStateOf(true)
    val on: Boolean get() = state.value
    /** "Tüm bildirimler" 2 Ocak 2027'de kalktı (patronun isteği): hep açık; eski kapalı kayıt silinir */
    fun load() {
        state.value = true
        if (Prefs.ready && Prefs.store.contains(KEY)) Prefs.store.edit().remove(KEY).apply()
    }
    fun save(c: Context, v: Boolean) {
        state.value = v
        Prefs.store.edit().putBoolean(KEY, v).apply()
        PrayerNotifier.reschedule(c)
        AlarmScheduler.sync(c)
        RamadanAlarms.sync(c)
        if (!v) NotificationManagerCompat.from(c).cancelAll()
    }
}
