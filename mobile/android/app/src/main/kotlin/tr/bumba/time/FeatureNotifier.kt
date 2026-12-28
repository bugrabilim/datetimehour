package tr.bumba.time

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tr.bumba.time.core.Nature
import tr.bumba.time.core.PrayerTimes
import tr.bumba.time.core.Qibla
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/**
 * Özellik bildirimleri (30 Ekim 2026, sahibin isteği; iOS'taki FeatureNotifier ile aynı kural): her özelliğin bildirimi
 * varsayılan açık, kullanıcı Ayarlar › Bildirimler'den istemediğini kapatır. Namaz vakitleri ayrıca (PrayerNotifier).
 * Bildirimler telefonda hazırlanır; yalnız hava özeti için Open-Meteo'ya sorulur. AlarmManager'a sıradaki birkaç bildirim
 * kurulur, her bildirim geldiğinde plan yeniden kurulur (vakit bildirimlerindeki gibi).
 */
enum class NotifyFeature(val id: String, val tab: Tab) {
    CALENDAR("calendar", Tab.CALENDAR),
    SEASONS("seasons", Tab.SEASONS),
    MOON("moon", Tab.SEASONS),
    SUN("sun", Tab.SEASONS),
    WEATHER("weather", Tab.WEATHER),
    HOURLY("hourly", Tab.CLOCK),
    DST("dst", Tab.WORLD),
    BEDTIME("bedtime", Tab.TOOLS),
    /** Uyku alışkanlıkları (2. analiz #49): kafein, ekran, akşam rutini; yalnız uyku planı açıkken */
    HABITS("habits", Tab.TOOLS),
    /** Cuma hatırlatması (2. analiz #58): Cuma öğleden 45 dk önce */
    FRIDAY("friday", Tab.PRAYER),
    /** Gökyüzü olayları (2. analiz #154): meteor yağmuru zirveleri, kavuşumlar, karşı konumlar; o gecenin akşamı 20.00 */
    SKY("sky", Tab.SEASONS),
    /** Fotoğraf ışığı (9 Kasım 2026): seçilen altın/mavi saatten önce; yalnız Fotoğraf ışığı bir kez açıldıysa (`photo.used`) */
    PHOTO("photo", Tab.TOOLS),
    /** Rashdul Qiblat (10 Kasım 2026): Güneş Kâbe'nin üstüne gelmeden 30 dk önce, yılda iki kez; yalnız Vakitler açıkken */
    QIBLA("qibla", Tab.PRAYER),
    /** Sünnet oruçlar (10 Kasım 2026; varsayılan kapalı): oruçtan önceki akşam 20.00; yalnız Vakitler açıkken */
    FASTING("fasting", Tab.PRAYER),
    /** Kamet hatırlatması (27 Aralık 2026, namaz rakip analizi A): vakitten seçilen dakika sonra; varsayılan kapalı */
    KAMET("kamet", Tab.PRAYER),
    /** "Kıldınız mı?" (27 Aralık 2026, namaz rakip analizi A): vakit çıkmadan önce, Takip'te işaretlenmediyse; varsayılan kapalı */
    PRAYED("prayed", Tab.PRAYER);

    val key: String get() = "notify.$id"
    /** Varsayılan: saat başı ve sünnet oruçlar kapalı, diğerleri açık (30 Ekim 2026, sahibin kararı) */
    val defaultOn: Boolean get() = this != HOURLY && this != FASTING && this != KAMET && this != PRAYED
    val title: String get() = when (this) { PHOTO -> L("photoApp.title"); QIBLA -> L("qibla.rashdul"); else -> L("notify.cat.$id") }
    val note: String get() = if (this == PHOTO) L("photoApp.notify.note") else L("notify.cat.$id.note")
}

/** Özellik bildirimi tercihleri ("prefs" dosyasında, iOS'takiyle aynı anahtarlar) */
object FeaturePrefs {
    private val sp get() = Prefs.store

    /** Kaldırılan ekranların bildirimleri (28 Aralık 2026, patronun isteği: Mevsimler, Ay, gece gökyüzü, fotoğraf ışığı) */
    val RETIRED = setOf(NotifyFeature.SEASONS, NotifyFeature.MOON, NotifyFeature.SUN, NotifyFeature.SKY, NotifyFeature.PHOTO)

    fun isOn(f: NotifyFeature): Boolean = f !in RETIRED && sp.getBoolean(f.key, f.defaultOn)
    fun set(f: NotifyFeature, on: Boolean) = sp.edit().putBoolean(f.key, on).apply()

    /** Kamet hatırlatmasının vakitten sonraki dakikası (varsayılan 10) */
    val KAMET_MINUTES = listOf(5, 10, 15, 20, 30)
    var kametMinutes: Int
        get() = sp.getInt("notify.kamet.min", 10)
        set(v) = sp.edit().putInt("notify.kamet.min", v).apply()

    /** Hava özetinin saati (gece yarısından dakika; varsayılan 07.30) */
    var weatherMinutes: Int
        get() = sp.getInt("notify.weatherTime", 450)
        set(v) = sp.edit().putInt("notify.weatherTime", v).apply()

    /** Saat başı bildiriminin ilk ve son saati (varsayılan 09–21) */
    var hourlyFrom: Int
        get() = sp.getInt("notify.hourlyFrom", 9)
        set(v) = sp.edit().putInt("notify.hourlyFrom", v).apply()
    var hourlyTo: Int
        get() = sp.getInt("notify.hourlyTo", 21)
        set(v) = sp.edit().putInt("notify.hourlyTo", v).apply()

    /** Saat başı ve sesli saat (16 Kasım 2026, sahibin isteği; iOS'taki HourlyChime ile aynı anahtarlar): sıklık 60/30/15 dk,
     *  günler (ISO 1 pazartesi … 7 pazar; boşsa her gün), ses: system (bildirim sesi), voice (saati söyle), weather (saati ve havayı) */
    val HOURLY_EVERY = listOf(60, 30, 15)
    val HOURLY_SOUNDS = listOf("system", "voice", "weather")
    var hourlyEvery: Int
        get() = sp.getInt("notify.hourly.every", 60).takeIf { it in HOURLY_EVERY } ?: 60
        set(v) = sp.edit().putInt("notify.hourly.every", v).apply()
    var hourlyDays: Set<Int>
        get() = (sp.getString("notify.hourly.days", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet()
            .ifEmpty { (1..7).toSet() }
        set(v) = sp.edit().putString("notify.hourly.days", if (v.size == 7 || v.isEmpty()) "" else v.sorted().joinToString(",")).apply()
    var hourlySound: String
        get() = sp.getString("notify.hourly.sound", "system")?.takeIf { it in HOURLY_SOUNDS } ?: "system"
        set(v) = sp.edit().putString("notify.hourly.sound", v).apply()

    /** Gün içindeki anlar (saat, dakika): başlangıç saatinden bitiş saatine, bitiş saatinde yalnız tam saat (iOS ile aynı) */
    fun hourlySlots(from: Int = hourlyFrom, to: Int = hourlyTo, every: Int = hourlyEvery): List<Pair<Int, Int>> {
        val hours = if (from <= to) (from..to).toList() else (from..23).toList() + (0..to).toList()
        return hours.flatMap { h -> (0 until 60 step every).filter { m -> !(h == to && m > 0) }.map { m -> h to m } }
    }
}

object FeatureNotifier {
    const val CHANNEL = "features"
    /** AlarmManager'da aynı anda kurulu bildirim sayısı (istek kodları BASE…BASE+SLOTS-1) */
    private const val SLOTS = 12
    private const val BASE = 2000
    private const val ACTION_FIRE = "tr.bumba.time.FEATURE_ALERT"

    /** `speak`: bildirim sessiz gelir, metin telefonun konuşma sesiyle söylenir (sesli saat) */
    data class Planned(val id: String, val at: Instant, val title: String, val body: String, val tab: Tab, val speak: String? = null)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val generation = AtomicInteger(0)

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, L("settings.notifications"), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    /** Bekleyen özellik alarmlarını siler, planı yeniden kurar (hava için ağ beklenir); bitince `done` */
    fun reschedule(context: Context, done: () -> Unit = {}) {
        val app = context.applicationContext
        val mine = generation.incrementAndGet()
        scope.launch {
            try {
                val items = plan(app, Instant.now())
                if (mine == generation.get()) schedule(app, items)
            } finally {
                done()
            }
        }
    }

    private fun schedule(context: Context, items: List<Planned>) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        for (i in 0 until SLOTS) {
            PendingIntent.getBroadcast(context, BASE + i, fireIntent(context), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let { am.cancel(it); it.cancel() }
        }
        val exact = PrayerNotifier.exactAllowed(context)
        items.sortedBy { it.at }.take(SLOTS).forEachIndexed { i, p ->
            val pi = PendingIntent.getBroadcast(
                context, BASE + i,
                fireIntent(context).putExtra("id", p.id).putExtra("title", p.title).putExtra("body", p.body)
                    .putExtra("tab", p.tab.ordinal).apply { p.speak?.let { putExtra("speak", it) } },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val t = p.at.toEpochMilli()
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        }
    }

    private fun fireIntent(context: Context) = Intent(context, FeatureAlarmReceiver::class.java).setAction(ACTION_FIRE)

    /** `now` sonrasındaki özellik bildirimleri (14 gün; mevsim ve Ay olayları daha ileriye bakar) */
    suspend fun plan(context: Context, now: Instant, days: Int = 14): List<Planned> {
        val place = AppPlace.current()
        val out = ArrayList<Planned>()
        if (FeaturePrefs.isOn(NotifyFeature.CALENDAR)) out += calendar(now, days)
        if (FeaturePrefs.isOn(NotifyFeature.SEASONS)) out += seasons(place, now)
        if (FeaturePrefs.isOn(NotifyFeature.MOON)) out += moon(context, place, now)
        if (FeaturePrefs.isOn(NotifyFeature.SUN)) out += sun(place, now, days)
        if (FeaturePrefs.isOn(NotifyFeature.DST)) out += dst(now) + worldDst(now)
        if (FeaturePrefs.isOn(NotifyFeature.HOURLY)) out += hourly(now, place)
        if (FeaturePrefs.isOn(NotifyFeature.WEATHER)) out += weather(context, place, now)
        out += CountdownItem.reminders(now) // kişisel geri sayımların hatırlatmaları (her biri kendi ayarıyla)
        if (FeaturePrefs.isOn(NotifyFeature.BEDTIME)) out += SleepPlan.reminders(now, days) // uyku planı kuruluysa
        if (FeaturePrefs.isOn(NotifyFeature.HABITS)) out += SleepPlan.habits(now, days)
        if (FeaturePrefs.isOn(NotifyFeature.FRIDAY)) out += friday(place, now, days)
        if (FeaturePrefs.isOn(NotifyFeature.SKY)) out += sky(context, place, now, days)
        if (FeaturePrefs.isOn(NotifyFeature.PHOTO) && PhotoPrefs.used) out += photo(place, now, minOf(days, 7))
        // Vakitler'e bağlı olanlar (10 Kasım 2026): Rashdul Qiblat, sünnet oruçlar, Kemenag takviminde isbat akşamı
        if (Features.isOn(Tab.PRAYER)) {
            if (FeaturePrefs.isOn(NotifyFeature.QIBLA)) out += rashdul(place, now)
            if (FeaturePrefs.isOn(NotifyFeature.FASTING)) out += fasting(place, now, days)
            if (FeaturePrefs.isOn(NotifyFeature.KAMET)) out += kamet(place, now, minOf(days, 3))
            if (FeaturePrefs.isOn(NotifyFeature.PRAYED)) out += prayed(place, now, minOf(days, 3))
            if (FeaturePrefs.isOn(NotifyFeature.CALENDAR)) out += isbat(place, now, days)
            if (FeaturePrefs.isOn(NotifyFeature.CALENDAR)) out += ramadanEve(place, now, days)
        }
        return out.filter { it.at.isAfter(now) }
    }

    /** Rashdul Qiblat: Güneş Kâbe'nin üstüne gelmeden 30 dk önce; yalnız Güneş o anda seçili yerde ufkun üstündeyse */
    internal fun rashdul(place: AppPlace, now: Instant): List<Planned> {
        val y = now.atZone(place.zone).year
        return (Qibla.rashdul(y) + Qibla.rashdul(y + 1)).mapNotNull { ms ->
            val at = Instant.ofEpochSecond(Math.round(ms / 60000.0) * 60)
            val u = at.atZone(java.time.ZoneOffset.UTC)
            val sun = Qibla.sun(u.year, u.monthValue, u.dayOfMonth, u.hour + u.minute / 60.0, place.lat, place.lon)
            val fire = at.minusSeconds(30 * 60)
            if (sun.alt <= 0 || !fire.isAfter(now) || fire.isAfter(now.plusSeconds(400L * 86400))) null
            else Planned("rashdul-${at.epochSecond / 60}", fire, L("qibla.rashdul"), T("notify.n.rashdul", Fmt.hm(at, place.zone)), Tab.PRAYER)
        }
    }

    /** Sünnet oruç: oruç gününden önceki akşam 20.00'de (yerin saatiyle); gövdede hicri tarih ve sahurun bittiği vakit
     *  (Kemenag'da ihtiyat imsakı) */
    internal fun fasting(place: AppPlace, now: Instant, days: Int): List<Planned> {
        val kinds = SunnahFasts.kinds(place)
        val today = place.today(now)
        return (0..days).mapNotNull { i ->
            val day = today.plusDays(i.toLong())
            val names = SunnahFasts.reasons(day, kinds)
            if (names.isEmpty()) return@mapNotNull null
            val fire = day.minusDays(1).atTime(20, 0).atZone(place.zone).toInstant()
            if (!fire.isAfter(now)) return@mapNotNull null
            val h = Hijri.date(day) ?: return@mapNotNull null
            val imsak = place.extraRows(day)?.first
            val fajr = place.entries(day).firstOrNull { it.prayer == tr.bumba.time.core.Prayer.FAJR } ?: return@mapNotNull null
            val body = if (imsak != null) T("fast.n.body", h.text, L("prayer.method.rowImsak"), Fmt.hm(imsak, place.zone))
                else T("fast.n.body", h.text, fajr.prayer.title, Fmt.hm(fajr.at, place.zone))
            Planned("fast-$day", fire, T("fast.n.title", names.joinToString(" · ") { L(it) }), body, Tab.PRAYER)
        }
    }

    /** Sidang isbat (Endonezya): Kemenag takvimi kullanılıyorsa Şaban, Ramazan ve Zilkade'nin 29'unda 16.00'da; gövdede
     *  takvime göre beklenen sonuç (sıradaki ayın 1'i). Karar farklı çıkarsa hicri tarih Hesap yöntemi'nden kaydırılır. */
    internal fun isbat(place: AppPlace, now: Instant, days: Int): List<Planned> {
        if (Hijri.calendar != "kemenag") return emptyList()
        val today = place.today(now)
        return (0..days).mapNotNull { i ->
            val day = today.plusDays(i.toLong())
            val h = Hijri.date(day) ?: return@mapNotNull null
            if (h.day != 29 || h.month !in setOf(8, 9, 11)) return@mapNotNull null
            val first = Hijri.month(h.year, h.month + 1)?.first ?: return@mapNotNull null
            val fire = day.atTime(16, 0).atZone(place.zone).toInstant()
            if (!fire.isAfter(now)) return@mapNotNull null
            Planned("isbat-$day", fire, L("notify.n.isbat"), T("notify.n.isbatBody", L("hijri.month.${h.month + 1}"), Fmt.longDate(first)), Tab.CALENDAR)
        }
    }

    /** Ramazan'dan önceki akşam (uygulamanın hicri takvimine göre, ±1 düzeltmesi dahil) 18.00'de "Ramazan yarın başlıyor";
     *  dokununca Vakitler'deki Ramazan kartı (başlangıç günü oradan değiştirilir). 26 Aralık 2026, Ramazan rakip analizi. */
    internal fun ramadanEve(place: AppPlace, now: Instant, days: Int): List<Planned> {
        val today = place.today(now)
        return (0..days).mapNotNull { i ->
            val day = today.plusDays(i.toLong())
            val h = Hijri.date(day.plusDays(1)) ?: return@mapNotNull null
            if (h.month != 9 || h.day != 1) return@mapNotNull null
            val fire = day.atTime(18, 0).atZone(place.zone).toInstant()
            if (!fire.isAfter(now)) return@mapNotNull null
            Planned("ramadan-eve-$day", fire, L("ramadan.tomorrowTitle"), L("ramadan.tomorrowBody"), Tab.PRAYER)
        }
    }

    /** Özel günler: o gün sabah 09.00'da (telefonun saatiyle), günün bütün olayları tek bildirimde */
    private fun calendar(now: Instant, days: Int): List<Planned> {
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        return (0 until days).mapNotNull { i ->
            val day = today.plusDays(i.toLong())
            // Kapsayıcı takvimlerin çok günlü olayları yalnız ilk gününde (her gün yinelenmesin)
            val names = calEvents(day).filter { !it.type.startsWith("cal:") || it.date == day }.map { it.name }.distinct()
            if (names.isEmpty()) return@mapNotNull null
            // Kandil, bayram gibi tebrik kartı olan günlerde sabah erken (07.00, hava özetinden önce; 10 Aralık 2026, patronun isteği)
            val hour = if (Greetings.occasionOn(day) != null) 7 else 9
            Planned("cal-$day", day.atTime(hour, 0).atZone(zone).toInstant(), names.joinToString(" · "),
                T("notify.n.today", Fmt.longDate(day)), NotifyFeature.CALENDAR.tab)
        }
    }

    /** Ekinoks ve gündönümü anında; güney yarımkürede mevsim adları yer değiştirir */
    private fun seasons(place: AppPlace, now: Instant): List<Planned> {
        val names = if (place.lat < 0) listOf("autumn", "winter", "spring", "summer") else listOf("spring", "summer", "autumn", "winter")
        val year = now.atZone(place.zone).year
        return listOf(year, year + 1).flatMap { y ->
            val s = Nature.seasons(y)
            listOf(s.march, s.june, s.september, s.december).mapIndexedNotNull { i, ms ->
                val at = Instant.ofEpochMilli(ms)
                if (!at.isAfter(now) || at.isAfter(now.plusSeconds(400L * 86400))) return@mapIndexedNotNull null
                Planned("season-$ms", at, T("notify.n.season", L("nature.seasons.${names[i]}")), whenText(at, place), NotifyFeature.SEASONS.tab)
            }
        }
    }

    /** Dolunay ve yeni ay anında (yaklaşık iki ay ileri) */
    /** Ay olayları (2. analiz #152; `SunMoonPrefs`): seçilen olaylar (yeni ay, dolunay, dördünler, süper Ay, tutulmalar),
     *  istenirse olaydan önce (dk) */
    /** Gökyüzü olayı o gecenin akşamı 20.00'de (yerel öğleden önceki olay bir önceki akşama düşer) */
    private fun sky(context: Context, place: AppPlace, now: Instant, days: Int): List<Planned> =
        SkyEvent.all(context).filter { it.t > now.toEpochMilli() - 86_400_000 && it.t < now.toEpochMilli() + (days + 1) * 86_400_000L }.mapNotNull { e ->
            val local = Instant.ofEpochMilli(e.t).atZone(place.zone)
            val day = if (local.hour < 12) local.toLocalDate().minusDays(1) else local.toLocalDate()
            val at = day.atTime(20, 0).atZone(place.zone).toInstant()
            if (!at.isAfter(now)) null else Planned("sky-${e.t}-${e.k}", at, e.title, e.detail ?: whenText(Instant.ofEpochMilli(e.t), place), NotifyFeature.SKY.tab)
        }

    private fun moon(context: Context, place: AppPlace, now: Instant): List<Planned> {
        val ev = SunMoonPrefs.moonEvents
        val lead = SunMoonPrefs.moonLead * 60L
        val out = ArrayList<Planned>()
        fun add(id: String, ms: Long, title: String) {
            val at = Instant.ofEpochMilli(ms).minusSeconds(lead)
            if (at.isAfter(now) && out.none { it.id == id }) out += Planned(id, at, title, whenText(Instant.ofEpochMilli(ms), place), NotifyFeature.MOON.tab)
        }
        var t = now.toEpochMilli()
        repeat(3) {
            val m = Nature.moon(t)
            for ((ms, key) in listOf(m.nextNewMoon to "new", m.nextFullMoon to "full")) {
                if (key in ev) add("moon-$key-${ms / 60000}", ms, L("nature.phases.$key"))
            }
            t = minOf(m.nextNewMoon, m.nextFullMoon) + 3_600_000
        }
        if ("quarter" in ev) {
            val (fq, lq) = MoonDetails.quarters(now.toEpochMilli())
            add("moon-fq-${fq / 60000}", fq, L("nature.phases.firstQuarter"))
            add("moon-lq-${lq / 60000}", lq, L("nature.phases.lastQuarter"))
        }
        if ("super" in ev) {
            val ms = now.toEpochMilli()
            MoonDetails.superMoon(ms, MoonDetails.perigeeApogee(ms).first)?.let { add("moon-super-${it / 60000}", it, L("moon.ev.super")) }
        }
        if ("eclipse" in ev) {
            for (e in Eclipse.all(context).filter { it.ut > now.toEpochMilli() && it.ut < now.toEpochMilli() + 60L * 86_400_000 }) {
                add("moon-ecl-${e.ut / 60000}", e.ut, e.title)
            }
        }
        return out
    }

    /**
     * Fotoğraf ışığı (9 Kasım 2026): seçilen ışık (sabah/akşam mavi ve altın saat) başlamadan [PhotoPrefs.lead] dakika önce.
     * Gövdede yer, başlangıç saati ve önbellekte varsa o günün gün doğumu/batımı tahmini (bildirim için ağa çıkılmaz).
     */
    internal fun photo(place: AppPlace, now: Instant, days: Int): List<Planned> {
        val ev = PhotoPrefs.events
        val leadMin = PhotoPrefs.lead
        val samples = PhotoSky.cached(place.lat, place.lon)
        val today = place.today(now)
        return (0 until days).flatMap { i ->
            val p = PhotoDay(today.plusDays(i.toLong()), place)
            PhotoPrefs.EVENT_IDS.filter { it in ev }.mapNotNull { e ->
                val at = p.start(e) ?: return@mapNotNull null
                val fire = at.minusSeconds(leadMin * 60L)
                if (!fire.isAfter(now)) return@mapNotNull null
                val ref = if (e.startsWith("am")) p.sunrise else p.sunset
                val q = ref?.let { t -> samples?.let { tr.bumba.time.core.PhotoLight.qualityAt(it, t.toEpochMilli()) } }
                val body = "${place.name} · ${p.clock(at)}" + (q?.let { " · " + T("photoApp.n.q", L("photoApp.q.${it.key}")) } ?: "")
                Planned("photo-$e-${at.epochSecond / 60}", fire, T("photoApp.n.$e", leadMin), body, NotifyFeature.PHOTO.tab)
            }
        }
    }

    private val FARD = listOf(tr.bumba.time.core.Prayer.FAJR, tr.bumba.time.core.Prayer.DHUHR, tr.bumba.time.core.Prayer.ASR,
        tr.bumba.time.core.Prayer.MAGHRIB, tr.bumba.time.core.Prayer.ISHA)

    /** Kamet: beş vaktin her birinden seçilen dakika sonra */
    internal fun kamet(place: AppPlace, now: Instant, days: Int): List<Planned> {
        val lead = FeaturePrefs.kametMinutes * 60L
        val today = place.today(now)
        return (0 until days).flatMap { i ->
            place.entries(today.plusDays(i.toLong())).filter { it.prayer in FARD }.map { e ->
                val name = e.prayer.ramadanTitle(e.at, place.zone)
                Planned("kamet-${e.at.epochSecond / 60}", e.at.plusSeconds(lead), T("notify.n.kamet", name), place.name, Tab.PRAYER)
            }
        }
    }

    /** "Kıldınız mı?": sabah güneşten 20 dk, öğle ve ikindi sonraki vakitten 30 dk, akşam yatsıdan 15 dk önce; yatsı
     *  vaktinden 2 saat sonra (en geç 23.30). Kimlik `prayed-<gün>-<sıra>`: alıcı o vakit Takip'te işaretlendiyse göstermez */
    internal fun prayed(place: AppPlace, now: Instant, days: Int): List<Planned> {
        val today = place.today(now)
        return (0 until days).flatMap { i ->
            val day = today.plusDays(i.toLong())
            val es = place.entries(day)
            fun at(p: tr.bumba.time.core.Prayer) = es.firstOrNull { it.prayer == p }?.at
            val late = day.atTime(23, 30).atZone(place.zone).toInstant()
            listOfNotNull(
                at(tr.bumba.time.core.Prayer.SUNRISE)?.minusSeconds(20 * 60),
                at(tr.bumba.time.core.Prayer.ASR)?.minusSeconds(30 * 60),
                at(tr.bumba.time.core.Prayer.MAGHRIB)?.minusSeconds(30 * 60),
                at(tr.bumba.time.core.Prayer.ISHA)?.minusSeconds(15 * 60),
                at(tr.bumba.time.core.Prayer.ISHA)?.let { t -> minOf(t.plusSeconds(2 * 3600), late).takeIf { it.isAfter(t.plusSeconds(15 * 60)) } },
            ).let { fires -> if (fires.size < 5) emptyList() else fires.mapIndexed { k, fire ->
                Planned("prayed-$day-$k", fire, T("notify.n.prayed", FARD[k].title), L("notify.n.prayedBody"), Tab.PRAYER)
            } }
        }
    }

    /** Cuma hatırlatması (2. analiz #58): Cuma günü öğle vaktinden 45 dakika önce */
    private fun friday(place: AppPlace, now: Instant, days: Int): List<Planned> {
        val today = place.today(now)
        return (0 until days).mapNotNull { i ->
            val day = today.plusDays(i.toLong())
            if (day.dayOfWeek != java.time.DayOfWeek.FRIDAY) return@mapNotNull null
            val dh = place.entries(day).firstOrNull { it.prayer == tr.bumba.time.core.Prayer.DHUHR } ?: return@mapNotNull null
            Planned("fri-${dh.at.epochSecond / 60}", dh.at.minusSeconds(45 * 60), L("notify.n.friday"),
                T("notify.n.fridayBody", Fmt.hm(dh.at, place.zone), place.name), NotifyFeature.FRIDAY.tab)
        }
    }

    private fun sun(place: AppPlace, now: Instant, days: Int): List<Planned> {
        val p = PrayerTimes.Parameters(adjustments = PrayerTimes.Adjustments(sunrise = 0.0, dhuhr = 0.0, maghrib = 0.0))
        val today = place.today(now)
        val ev = SunMoonPrefs.sunEvents
        val lead = SunMoonPrefs.sunLead * 60L
        val dayset = SunMoonPrefs.sunDays
        return (0 until days).flatMap { i ->
            val day = today.plusDays(i.toLong())
            if (day.dayOfWeek.value !in dayset) return@flatMap emptyList()
            val t = PrayerTimes.times(day, place.lat, place.lon, place.zone, p)
            val start = day.atStartOfDay(place.zone).toInstant()
            fun at(h: Double?) = h?.let { start.plusSeconds((it * 3600).toLong()) }
            val off = place.zone.rules.getOffset(day.atTime(12, 0).atZone(place.zone).toInstant()).totalSeconds / 3600.0
            val light = if ("goldenAm" in ev || "goldenPm" in ev) PrayerTimes.lightHours(day.year, day.monthValue, day.dayOfMonth, place.lat, place.lon, off) else null
            listOfNotNull(
                if ("sunrise" in ev) at(t.sunrise)?.let { Triple("sunrise", it, L("nature.sunrise")) } else null,
                if ("sunset" in ev) at(t.maghrib)?.let { Triple("sunset", it, L("nature.sunset")) } else null,
                // Altın saat başlangıcı: sabah Güneş −4°'den çıkarken, akşam +6°'ye inerken
                if ("goldenAm" in ev) at(light?.goldenAm?.first)?.let { Triple("goldenam", it, L("nature.goldenAm")) } else null,
                if ("goldenPm" in ev) at(light?.goldenPm?.first)?.let { Triple("goldenpm", it, L("nature.goldenPm")) } else null,
            ).mapNotNull { (key, ev0, title) ->
                val fire = ev0.minusSeconds(lead)
                if (!fire.isAfter(now)) null
                else Planned("$key-${ev0.epochSecond / 60}", fire, title, "${place.name} · ${Fmt.hm(ev0, place.zone)}", NotifyFeature.SUN.tab)
            }
        }
    }

    /** Telefonun saat diliminde saatler değişmeden önceki akşam 20.00'de (60 gün içindeyse) */
    private fun dst(now: Instant): List<Planned> {
        val zone = ZoneId.systemDefault()
        val tr = zone.rules.nextTransition(now) ?: return emptyList()
        if (tr.instant.isAfter(now.plusSeconds(60L * 86400))) return emptyList()
        val delta = tr.offsetAfter.totalSeconds - tr.offsetBefore.totalSeconds
        if (delta == 0) return emptyList()
        val fire = tr.instant.atZone(zone).toLocalDate().minusDays(1).atTime(20, 0).atZone(zone).toInstant()
        val amount = if (abs(delta) == 3600) L("notify.n.oneHour") else T("notify.n.minutes", abs(delta) / 60)
        return listOf(
            Planned("dst-${tr.instant.epochSecond}", fire, T(if (delta > 0) "notify.n.dstForward" else "notify.n.dstBack", amount),
                Fmt.longDate(tr.instant.atZone(zone).toLocalDate()), NotifyFeature.DST.tab),
        )
    }

    /** Dünya saatlerindeki şehirlerde saat değişmeden önceki akşam 20.00'de (telefonun saatiyle; rakip analizi #30).
     *  Telefonun kendi değişimiyle aynı an olan şehir atlanır (o bildirim zaten var). */
    private fun worldDst(now: Instant): List<Planned> {
        val zone = ZoneId.systemDefault()
        val mine = zone.rules.nextTransition(now)?.instant
        val keys = Prefs.world.split(",")
        return keys.mapNotNull { k -> WorldEntry.of(k) }.mapNotNull { city ->
            val (at, _) = city.nextDst(now, 30) ?: return@mapNotNull null
            if (at == mine) return@mapNotNull null
            val fire = at.atZone(zone).toLocalDate().minusDays(1).atTime(20, 0).atZone(zone).toInstant()
            Planned("wdst-${city.key}-${at.epochSecond}", fire, T("world.dstTitle", city.displayName), city.dstNote(now, 30) ?: "", Tab.WORLD)
        }
    }

    /** Saat başı ve sesli saat: seçili saatler ve günlerde, seçilen sıklıkta, önümüzdeki iki gün (her bildirimde plan ileri
     *  taşınır). Ses "voice"/"weather" ise bildirim sessiz, alıcı saati (ve o saatin havasını) telefonun sesiyle söyler. */
    internal suspend fun hourly(now: Instant, place: AppPlace): List<Planned> {
        val zone = ZoneId.systemDefault()
        val days = FeaturePrefs.hourlyDays
        val mode = FeaturePrefs.hourlySound
        val w = if (mode == "weather") withTimeoutOrNull(6000) { WeatherCache.weather(place.lat, place.lon) } else null
        val today = now.atZone(zone).toLocalDate()
        val slots = FeaturePrefs.hourlySlots()
        return (0..1).flatMap { d ->
            val day = today.plusDays(d.toLong())
            if (day.dayOfWeek.value !in days) emptyList()
            else slots.map { (h, m) ->
                val at = day.atTime(h, m).atZone(zone)
                val label = listOf(Fmt.bare(at), Fmt.ampm(at)).filter { it.isNotEmpty() }.joinToString(" ")
                val time = T("alarm.speakText", label)
                val hour = w?.hourly?.lastOrNull { !it.at.isAfter(at.toInstant().plusSeconds(1800)) }
                val line = hour?.let { T("notify.n.hourlyWeather", L("weather.codes.${WeatherCode.of(it.code).key}"), Units.temp(it.temp)) }
                Planned("hourly-${at.toEpochSecond()}", at.toInstant(), T("notify.n.hourly", label),
                    line?.let { "$it\nOpen-Meteo.com" } ?: "", NotifyFeature.HOURLY.tab,
                    speak = when (mode) {
                        "voice" -> time
                        "weather" -> line?.let { T("notify.spoken.hourlyWeather", time, it) } ?: time
                        else -> null
                    })
            }
        }
    }

    /** Her sabah günün tahmini (önümüzdeki üç gün; liste her açılışta ve her bildirimde tazelenir) */
    private suspend fun weather(context: Context, place: AppPlace, now: Instant): List<Planned> {
        val w = withTimeoutOrNull(8000) { WeatherCache.weather(place.lat, place.lon) } ?: return emptyList()
        val percent = NumberFormat.getPercentInstance(context.resources.configuration.locales[0])
        val minutes = FeaturePrefs.weatherMinutes.toLong()
        return w.daily.take(3).map { day ->
            val at = day.date.atStartOfDay(place.zone).plusMinutes(minutes).toInstant()
            val body = T("notify.n.weatherBody", L("weather.codes.${WeatherCode.of(day.code).key}"), Units.temp(day.max),
                Units.temp(day.min), percent.format(day.rain / 100.0))
            Planned("weather-${day.date}", at, T("notify.n.weather", place.name), "$body\nOpen-Meteo.com", NotifyFeature.WEATHER.tab)
        } + if (Prefs.store.getBoolean("notify.weather.alerts", true)) weatherAlerts(w, place, now) else emptyList()
    }

    /** Hava uyarıları (2. analiz #110): akşam 19.00'da "yarın belirgin şekilde soğuk/sıcak" (en yüksek 5° ve fazla fark) ve
     *  önümüzdeki 24 saatte yağış ihtimali %60'ı geçen ilk saatten 15 dk önce "yağmur yaklaşıyor" (saatlik tahminden) */
    internal fun weatherAlerts(w: WeatherData, place: AppPlace, now: Instant): List<Planned> {
        val out = ArrayList<Planned>()
        val title = T("notify.n.weather", place.name)
        for (i in 0 until minOf(2, w.daily.size - 1)) {
            val a = w.daily[i]; val b = w.daily[i + 1]
            val s = tr.bumba.time.core.WeatherWords.tomorrowAlert(a.max, b.max) ?: continue
            val at = a.date.atTime(19, 0).atZone(place.zone).toInstant()
            if (at.isAfter(now)) out += Planned("weather-alert-${b.date}", at, title, T(s.key, Units.delta(s.n)) + "\nOpen-Meteo.com", NotifyFeature.WEATHER.tab)
        }
        w.hourly.firstOrNull { it.at.isAfter(now.plusSeconds(1800)) && it.at.isBefore(now.plusSeconds(86_400)) && it.rain >= 60 }?.let { h ->
            out += Planned("weather-rain-${h.at.epochSecond}", h.at.minusSeconds(900), title,
                T("weather.alert.rainSoon", Fmt.hm(h.at, place.zone)) + "\nOpen-Meteo.com", NotifyFeature.WEATHER.tab)
        }
        return out
    }

    /** "30 Ekim 2026 Cuma · 14:25" (yerin saatiyle) */
    private fun whenText(at: Instant, place: AppPlace): String {
        val z = at.atZone(place.zone)
        return "${Fmt.longDate(z.toLocalDate())} · ${Fmt.hm(at, place.zone)}"
    }

    private val TOOL_ROUTES = listOf("photo", "sleep", "sky", "moon", "qibla", "timer", "alarm", "greet", "track")

    /** Bildirim kimliğinden Tümü'deki ekran; yoksa yalnız sekme açılır */
    fun toolRoute(id: String): String? = when (id.substringBefore('-')) {
        "photo" -> "photo"
        "bed", "habits" -> "sleep"
        "sky" -> "sky"
        "moon" -> "moon"
        "rashdul" -> "qibla"
        "prayed" -> "track"
        "cd" -> "timer"
        "alarmpre", "prealarm" -> "alarm"
        // Tebrik kartı olan özel gün (kandil, bayram…): bildirim tebrik kartını açar (10 Aralık 2026, patronun isteği)
        "cal" -> runCatching { LocalDate.parse(id.removePrefix("cal-")) }.getOrNull()?.let { if (Greetings.occasionOn(it) != null) "greet" else null }
        else -> null
    }

    /** Bildirimi gösterir; dokununca ilgili sekme ya da ekran açılır */
    fun deliver(context: Context, id: String, title: String, body: String, tab: Int, silent: Boolean = false) {
        if (!PrayerNotifier.notificationsAllowed(context)) return
        // Bildirim kendi ekranını açar (uyku → Uyku, fotoğraf → Fotoğraf ışığı …; iOS NotificationRoute ile aynı)
        val tool = toolRoute(id)
        val open = PendingIntent.getActivity(
            context, if (tool != null) 290 + TOOL_ROUTES.indexOf(tool) else 200 + tab,
            Intent(context, MainActivity::class.java).putExtra("startTab", if (tool != null) Tab.TOOLS.ordinal else tab)
                .apply { if (tool != null) putExtra("tool", tool) }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(title)
            .apply { if (body.isNotEmpty()) setContentText(body.lineSequence().first()).setStyle(NotificationCompat.BigTextStyle().bigText(body)) }
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setGroup(id.substringBefore('-'))
            .setSilent(silent)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify("feature", id.hashCode(), n) }
    }
}

/** Özellik alarmı geldi: bildirim, sonra plan yeniden kurulur (hava için kısa ağ beklemesi) */
class FeatureAlarmReceiver : BroadcastReceiver() {
    /** "Kıldınız mı?" bildirimi: o vakit Takip'te işaretlendiyse gösterilmez (`prayed-<gün>-<sıra>`) */
    private fun alreadyPrayed(id: String?): Boolean {
        if (id == null || !id.startsWith("prayed-")) return false
        val k = id.substringAfterLast('-').toIntOrNull() ?: return false
        val day = runCatching { java.time.LocalDate.parse(id.removePrefix("prayed-").substringBeforeLast('-')) }.getOrNull() ?: return false
        return Tracker.dayMask(day) and (1 shl k) != 0
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id")
        val title = intent.getStringExtra("title")
        val kind = id?.substringBefore('-')
        val feature = NotifyFeature.entries.firstOrNull { it.id == kind } ?: when (kind) {
            "cal" -> NotifyFeature.CALENDAR
            "season" -> NotifyFeature.SEASONS
            "sunrise", "sunset" -> NotifyFeature.SUN
            else -> null
        }
        val speak = intent.getStringExtra("speak")
        val show = id != null && title != null && (feature == null || FeaturePrefs.isOn(feature)) && !alreadyPrayed(id)
        if (show) {
            FeatureNotifier.deliver(context, id!!, title!!, intent.getStringExtra("body").orEmpty(), intent.getIntExtra("tab", 0),
                silent = speak != null)
        }
        // Alıcının süresi sınırlı: plan ve konuşma bitmese de en geç 9 sn'de kapanır (sonraki açılışta yeniden kurulur)
        val pending = goAsync()
        val left = java.util.concurrent.atomic.AtomicInteger(if (show && speak != null) 2 else 1)
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        val finish = { if (finished.compareAndSet(false, true)) pending.finish() }
        val oneDone = { if (left.decrementAndGet() <= 0) finish() }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ finish() }, 9000)
        if (show && speak != null) HourlySpeech.say(context, speak) { oneDone() }
        FeatureNotifier.reschedule(context) { oneDone() }
    }
}

/** Sesli saat: metni telefonun konuşma sesiyle bildirim ses düzeyinde söyler; telefon sessiz ya da titreşimdeyken söylemez */
object HourlySpeech {
    fun say(context: Context, text: String, done: () -> Unit) {
        val app = context.applicationContext
        val audio = app.getSystemService(android.media.AudioManager::class.java)
        if (audio == null || audio.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL) { done(); return }
        val tts = arrayOfNulls<android.speech.tts.TextToSpeech>(1)
        val ended = java.util.concurrent.atomic.AtomicBoolean(false)
        val end = { if (ended.compareAndSet(false, true)) { tts[0]?.shutdown(); done() } }
        tts[0] = android.speech.tts.TextToSpeech(app) { status ->
            val t = tts[0]
            if (status != android.speech.tts.TextToSpeech.SUCCESS || t == null) { end(); return@TextToSpeech }
            t.language = Strings.locale
            t.setAudioAttributes(android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { end() }
                @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) { end() }
            })
            if (t.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "hourly") != android.speech.tts.TextToSpeech.SUCCESS) end()
        }
    }
}

/** Güneş ve Ay bildirimlerinin ayrıntısı (2. analiz #152; iOS'taki SunMoonPrefs ile aynı anahtarlar) */
object SunMoonPrefs {
    val MOON_EVENTS = listOf("new", "full", "quarter", "super", "eclipse")
    val SUN_EVENTS = listOf("sunrise", "sunset", "goldenAm", "goldenPm")
    val MOON_LEADS = listOf(0, 60, 180, 1440)
    val SUN_LEADS = listOf(0, 5, 10, 15, 30, 60)

    private fun set(key: String, def: String) = (Prefs.store.getString(key, def) ?: def).split(",").filter { it.isNotEmpty() }.toSet()

    var moonEvents: Set<String>
        get() = set("notify.moon.events", "new,full")
        set(v) = Prefs.store.edit().putString("notify.moon.events", MOON_EVENTS.filter { it in v }.joinToString(",")).apply()
    var sunEvents: Set<String>
        get() = set("notify.sun.events", "sunrise,sunset")
        set(v) = Prefs.store.edit().putString("notify.sun.events", SUN_EVENTS.filter { it in v }.joinToString(",")).apply()
    var moonLead: Int
        get() = Prefs.store.getInt("notify.moon.lead", 0)
        set(v) = Prefs.store.edit().putInt("notify.moon.lead", v).apply()
    var sunLead: Int
        get() = Prefs.store.getInt("notify.sun.lead", 0)
        set(v) = Prefs.store.edit().putInt("notify.sun.lead", v).apply()
    /** ISO hafta günleri (1 pazartesi … 7 pazar) */
    var sunDays: Set<Int>
        get() = set("notify.sun.days", "1,2,3,4,5,6,7").mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = Prefs.store.edit().putString("notify.sun.days", (1..7).filter { it in v }.joinToString(",")).apply()

    fun leadLabel(min: Int): String = when {
        min == 0 -> L("notify.lead.now")
        min % 1440 == 0 -> T("notify.lead.days", min / 1440)
        min % 60 == 0 -> T("notify.lead.hours", min / 60)
        else -> T("notify.lead.minutes", min)
    }
}

/**
 * Sünnet oruçlar (10 Kasım 2026, Endonezya araştırması #8): pazartesi-perşembe, eyyâm-ı bîd (13–15), arefe (9 Zilhicce),
 * Tasua ve Aşure (9–10 Muharrem), Şevval'in altı günü (bayramın ertesi günü bir kez hatırlatılır). Hicri günler uygulamanın
 * hicri takvimiyle (Diyanet ya da Kemenag, ±1 düzeltmeyle). Ramazan, Ramazan Bayramı, Kurban Bayramı ve teşrik günleri
 * (10–13 Zilhicce) atlanır. Hangi oruçların hatırlatılacağı `notify.fasting.kinds` (virgülle; iOS'takiyle aynı);
 * kayıt yoksa hepsi, Caferî ve Tahran yönteminde Aşure hariç (Şii fıkhında Aşure orucu sünnet sayılmaz).
 */
object SunnahFasts {
    const val KINDS_KEY = "notify.fasting.kinds"
    val KINDS = listOf("monthu", "bidh", "arafah", "ashura", "shawwal")

    fun kinds(place: AppPlace? = null): Set<String> {
        Prefs.store.getString(KINDS_KEY, null)?.let { s -> return s.split(",").filter { it in KINDS }.toSet() }
        val shia = PrayerMethod.id(place ?: AppPlace.current()) in setOf("jafari", "tehran")
        return KINDS.filter { !(shia && it == "ashura") }.toSet()
    }

    fun setKinds(k: Set<String>) = Prefs.store.edit().putString(KINDS_KEY, KINDS.filter { it in k }.joinToString(",")).apply()

    /** O günün sünnet oruç adları (metin anahtarı); yasak günde ve Ramazan'da boş */
    fun reasons(day: LocalDate, kinds: Set<String>): List<String> {
        val h = Hijri.date(day) ?: return emptyList()
        val m = h.month
        val d = h.day
        if (m == 9 || (m == 10 && d == 1) || (m == 12 && d in 10..13)) return emptyList()
        val out = ArrayList<String>()
        if ("arafah" in kinds && m == 12 && d == 9) out += "fast.name.arafah"
        if ("ashura" in kinds && m == 1 && d == 9) out += "fast.name.tasua"
        if ("ashura" in kinds && m == 1 && d == 10) out += "fast.name.ashura"
        if ("shawwal" in kinds && m == 10 && d == 2) out += "fast.name.shawwal"
        if ("bidh" in kinds && d in 13..15) out += "fast.name.bidh"
        if ("monthu" in kinds) when (day.dayOfWeek) {
            java.time.DayOfWeek.MONDAY -> out += "fast.name.monday"
            java.time.DayOfWeek.THURSDAY -> out += "fast.name.thursday"
            else -> {}
        }
        return out
    }
}
