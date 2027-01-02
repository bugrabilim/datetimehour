package tr.bumba.time

import android.content.Context
import org.json.JSONObject
import tr.bumba.time.core.Nature
import tr.bumba.time.core.PrayerTimes
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate

/**
 * Günde iki genel bildirim (29 Aralık 2026, patronun kararı: "günde 2 bildirim yeterli, biri sabah biri akşam"; iOS'taki
 * Digest ile aynı kural). Vakit, alarm, geri sayım, Cuma gibi kişinin kurduğu bildirimler bunun dışındadır.
 *  - Sabah (varsayılan 07.30): bugünün havası, bugünün özel günleri, gün doğumu ve batımı. Eski sabah hava özeti ve 09.00
 *    takvim bildirimi buna katıldı.
 *  - Akşam (varsayılan 20.00): günün sözü (düşünür sözleri, quotes.json), yarının havası ve özel günü, o gecenin Ay olayı.
 * Kişi uygulamayı 5 günden uzun açmazsa bildirimler iki günde bire, 10 günden uzun açmazsa haftada bire iner; uygulama bir kez
 * açılınca eski sıklığa döner (`app.lastOpen`, MainActivity.onResume yazar).
 */
object Digest {
    const val LAST_OPEN = "app.lastOpen"

    fun markOpened(day: LocalDate = LocalDate.now()) = Prefs.store.edit().putLong(LAST_OPEN, day.toEpochDay()).apply()

    /** Uygulama uzun süredir açılmadıysa o gün bildirim gönderilmez (5 gün: iki günde bir, 10 gün: haftada bir) */
    fun allowed(day: LocalDate): Boolean {
        val last = Prefs.store.getLong(LAST_OPEN, Long.MIN_VALUE)
        if (last == Long.MIN_VALUE) return true
        val idle = day.toEpochDay() - last
        return when {
            idle > 10 -> Math.floorMod(day.toEpochDay(), 7L) == 0L
            idle > 5 -> Math.floorMod(day.toEpochDay(), 2L) == 0L
            else -> true
        }
    }

    /** Günün sözü: (gün × 29) mod uzunluk, iOS ile aynı sıra; [söz, yazar] */
    fun quote(context: Context, day: LocalDate): Pair<String, String>? = Quotes.on(context, day)

    private fun sunLine(place: AppPlace, day: LocalDate): String? {
        val p = PrayerTimes.Parameters(adjustments = PrayerTimes.Adjustments(sunrise = 0.0, dhuhr = 0.0, maghrib = 0.0))
        val t = PrayerTimes.times(day, place.lat, place.lon, place.zone, p)
        val start = day.atStartOfDay(place.zone).toInstant()
        val rise = t.sunrise?.let { start.plusSeconds((it * 3600).toLong()) } ?: return null
        val set = t.maghrib?.let { start.plusSeconds((it * 3600).toLong()) } ?: return null
        return T("digest.sun", Fmt.hm(rise, place.zone), Fmt.hm(set, place.zone))
    }

    private fun names(day: LocalDate): List<String> =
        calEvents(day).filter { !it.type.startsWith("cal:") || it.date == day }.map { it.name }.distinct()

    private fun weatherLine(context: Context, d: WeatherData.Day): String {
        val percent = NumberFormat.getPercentInstance(context.resources.configuration.locales[0])
        return T("notify.n.weatherBody", L("weather.codes.${WeatherCode.of(d.code).key}"), Units.temp(d.max), Units.temp(d.min),
            percent.format(d.rain / 100.0))
    }

    /** Sabah: başlık özel gün varsa onun adı, yoksa "Günaydın · yer"; gövdede hava, gün doğumu-batımı, tarih */
    fun morning(context: Context, place: AppPlace, now: Instant, days: Int, w: WeatherData?): List<FeatureNotifier.Planned> {
        val minutes = FeaturePrefs.morningMinutes.toLong()
        val today = place.today(now)
        return (0 until days).mapNotNull { i ->
            val day = today.plusDays(i.toLong())
            if (!allowed(day)) return@mapNotNull null
            val at = day.atStartOfDay(place.zone).plusMinutes(minutes).toInstant()
            if (!at.isAfter(now)) return@mapNotNull null
            morningOn(context, place, day, at, w)
        }
    }

    fun morningOn(context: Context, place: AppPlace, day: LocalDate, at: Instant, w: WeatherData?): FeatureNotifier.Planned {
        val special = names(day)
        val wd = w?.daily?.firstOrNull { it.date == day }
        val lines = listOfNotNull(
            if (special.isNotEmpty()) T("digest.morning", place.name) else null,
            wd?.let { weatherLine(context, it) },
            sunLine(place, day),
            Fmt.longDate(day),
            if (wd != null) "Open-Meteo.com" else null,
        )
        val title = if (special.isNotEmpty()) special.joinToString(" · ") else T("digest.morning", place.name)
        return FeatureNotifier.Planned("morning-$day", at, title, lines.joinToString("\n"), Tab.CLOCK)
    }

    /** Akşam: başlık "Akşam özeti"; gövdede günün sözü ve yazarı, yarının havası, yarının özel günü, o gecenin Ay olayı */
    fun evening(context: Context, place: AppPlace, now: Instant, days: Int, w: WeatherData?): List<FeatureNotifier.Planned> {
        val minutes = FeaturePrefs.eveningMinutes.toLong()
        val today = place.today(now)
        return (0 until days).mapNotNull { i ->
            val day = today.plusDays(i.toLong())
            if (!allowed(day)) return@mapNotNull null
            val at = day.atStartOfDay(place.zone).plusMinutes(minutes).toInstant()
            if (!at.isAfter(now)) return@mapNotNull null
            eveningOn(context, place, day, at, w)
        }
    }

    fun eveningOn(context: Context, place: AppPlace, day: LocalDate, at: Instant, w: WeatherData?): FeatureNotifier.Planned? {
        val tomorrow = day.plusDays(1)
        val q = quote(context, day)
        val wd = w?.daily?.firstOrNull { it.date == tomorrow }
        val alert = w?.daily?.let { list ->
            val a = list.firstOrNull { it.date == day }
            if (a != null && wd != null) tr.bumba.time.core.WeatherWords.tomorrowAlert(a.max, wd.max)?.let { s -> T(s.key, Units.delta(s.n)) } else null
        }
        val special = names(tomorrow)
        // Bu gece (akşamdan ertesi akşama kadar) dolunay ya da yeni ay
        val m = Nature.moon(at.toEpochMilli())
        val end = at.toEpochMilli() + 86_400_000L
        val moon = listOf(m.nextFullMoon to "full", m.nextNewMoon to "new").firstOrNull { it.first < end }?.let { (ms, k) ->
            T("digest.tonight", "${L("nature.phases.$k")} · ${Fmt.hm(Instant.ofEpochMilli(ms), place.zone)}")
        }
        val lines = listOfNotNull(
            q?.let { "“${it.first}”\n— ${it.second}" },
            wd?.let { T("digest.tomorrow", weatherLine(context, it)) },
            alert,
            if (special.isNotEmpty()) T("digest.tomorrow", special.joinToString(" · ")) else null,
            moon,
            if (wd != null) "Open-Meteo.com" else null,
        )
        if (lines.isEmpty()) return null
        return FeatureNotifier.Planned("evening-$day", at, T("digest.evening", place.name), lines.joinToString("\n"), Tab.CLOCK)
    }

    /** Bildirimler sayfasında satıra dokununca şu anki özet (1 Ocak 2027, patronun isteği); hava önbellekte yoksa 8 sn beklenir */
    suspend fun preview(context: Context, evening: Boolean): FeatureNotifier.Planned? {
        val place = AppPlace.current()
        val now = Instant.now()
        val w = kotlinx.coroutines.withTimeoutOrNull(8000) { WeatherCache.weather(place.lat, place.lon) } ?: WeatherCache.cached(place.lat, place.lon)
        val day = place.today(now)
        return if (evening) eveningOn(context, place, day, now, w) else morningOn(context, place, day, now, w)
    }
}

/** Düşünür sözleri (assets/quotes.json: dil → [[söz, yazar], …]; mobile/shared/religion/quotes.json'dan gen-religion.mjs) */
object Quotes {
    private var cache: JSONObject? = null

    fun on(context: Context, day: LocalDate): Pair<String, String>? {
        val all = cache ?: runCatching { JSONObject(context.assets.open("quotes.json").bufferedReader().use { it.readText() }) }
            .getOrNull()?.also { cache = it } ?: return null
        val list = all.optJSONArray(Strings.lang) ?: all.optJSONArray("en") ?: return null
        if (list.length() == 0) return null
        val row = list.getJSONArray(Math.floorMod(day.toEpochDay() * 29, list.length().toLong()).toInt())
        return row.getString(0) to row.getString(1)
    }
}
