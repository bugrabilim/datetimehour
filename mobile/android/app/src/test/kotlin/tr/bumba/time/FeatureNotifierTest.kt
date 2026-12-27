package tr.bumba.time

import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Özellik bildirimi planı: varsayılan açık kategoriler (hava kapalı, ağ yok), sıralama ve kapatma */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeatureNotifierTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun tapOpensItsScreen() {
        // Bildirime dokununca geldiği ekran: araçtakiler Tümü'nden o sayfaya
        assertEquals("sleep", FeatureNotifier.toolRoute("habits-caf-2026-12-01"))
        assertEquals("sleep", FeatureNotifier.toolRoute("bed-3"))
        assertEquals("photo", FeatureNotifier.toolRoute("photo-pmGold-2026-12-01"))
        assertEquals("moon", FeatureNotifier.toolRoute("moon-full-1"))
        assertEquals("qibla", FeatureNotifier.toolRoute("rashdul-1"))
        assertEquals("track", FeatureNotifier.toolRoute("prayed-2026-12-27-1"))
        assertEquals(null, FeatureNotifier.toolRoute("weather-2026-12-01"))
    }

    @Test fun defaultsAndToggles() = runBlocking {
        FeaturePrefs.set(NotifyFeature.WEATHER, false)
        val now = Instant.parse("2026-10-30T10:00:00Z")
        val all = FeatureNotifier.plan(context, now)
        assertTrue(all.all { it.at.isAfter(now) })
        // 14 gün boyunca gün doğumu ve batımı, en az bir dolunay ve yeni ay; saat başı varsayılan kapalı
        assertTrue(all.count { it.id.startsWith("sunrise-") } >= 13)
        assertTrue(all.count { it.id.startsWith("sunset-") } >= 13)
        assertEquals(0, all.count { it.id.startsWith("hourly-") })
        FeaturePrefs.set(NotifyFeature.HOURLY, true)
        assertTrue(FeatureNotifier.plan(context, now).count { it.id.startsWith("hourly-") } in 13..26)
        assertTrue(all.any { it.id.startsWith("moon-full-") } && all.any { it.id.startsWith("moon-new-") })
        // Sonraki mevsim başlangıcı: 21 Aralık 2026 kış gündönümü
        assertTrue(all.any { it.id.startsWith("season-") && it.at.toString().startsWith("2026-12-21") })
        all.filter { it.id.startsWith("cal-") }.forEach { assertTrue(it.title.isNotBlank()) }

        NotifyFeature.entries.forEach { FeaturePrefs.set(it, false) }
        assertEquals(emptyList<FeatureNotifier.Planned>(), FeatureNotifier.plan(context, now))
        NotifyFeature.entries.forEach { Prefs.store.edit().remove(it.key).commit() }
    }

    /** Saat başı ve sesli saat (16 Kasım 2026): sıklık, bitiş saatinde yalnız tam saat, günler ve konuşma metni */
    @Test fun hourlyChime() = runBlocking {
        assertEquals(listOf(9 to 0, 9 to 30, 10 to 0), FeaturePrefs.hourlySlots(9, 10, 30))
        assertEquals(listOf(23 to 0, 23 to 15, 23 to 30, 23 to 45, 0 to 0), FeaturePrefs.hourlySlots(23, 0, 15))
        val now = Instant.parse("2026-11-16T05:00:00Z") // pazartesi
        val place = AppPlace.current()
        FeaturePrefs.hourlyFrom = 9; FeaturePrefs.hourlyTo = 11; FeaturePrefs.hourlyEvery = 30
        FeaturePrefs.hourlyDays = setOf(1) // yalnız pazartesi
        FeaturePrefs.hourlySound = "voice"
        val plan = FeatureNotifier.hourly(now, place)
        assertEquals(5, plan.size) // 09:00, 09:30, 10:00, 10:30, 11:00 yalnız bugün (salı seçili değil)
        assertTrue(plan.all { it.speak != null && it.body.isEmpty() })
        FeaturePrefs.hourlySound = "system"
        assertTrue(FeatureNotifier.hourly(now, place).all { it.speak == null })
        listOf("notify.hourlyFrom", "notify.hourlyTo", "notify.hourly.every", "notify.hourly.days", "notify.hourly.sound")
            .forEach { Prefs.store.edit().remove(it).commit() }
    }

    /** Hava uyarıları (2. analiz #110): yarın 5° ve fazla soğuk/sıcak akşam 19.00'da, yağmurdan 15 dk önce */
    @Test fun weatherAlerts() {
        val zone = java.time.ZoneId.of("Europe/Istanbul")
        val now = java.time.LocalDateTime.of(2026, 11, 3, 10, 0).atZone(zone).toInstant()
        val day0 = java.time.LocalDate.of(2026, 11, 3)
        val w = WeatherData(
            zone,
            WeatherData.Current(15.0, 14.0, 60.0, 10.0, 0.0, 1015.0, 2.0, 2, true, 0.0),
            (0 until 24).map { WeatherData.Hour(now.plusSeconds(it * 3600L), 15.0, if (it == 5) 61 else 2, if (it == 5) 70 else 10, true) },
            listOf(18.0, 11.0, 12.0).mapIndexed { i, mx -> WeatherData.Day(day0.plusDays(i.toLong()), 2, mx, 8.0, 10, null, null, 2.0) },
        )
        Prefs.saveUnits("metric")
        val place = AppPlace.current()
        val out = FeatureNotifier.weatherAlerts(w, place, now)
        val colder = out.first { it.id == "weather-alert-2026-11-04" }
        assertEquals(java.time.LocalDateTime.of(2026, 11, 3, 19, 0).atZone(place.zone).toInstant(), colder.at)
        assertTrue(colder.body.startsWith(T("weather.alert.colder", 7)))
        val rain = out.first { it.id.startsWith("weather-rain-") }
        assertEquals(now.plusSeconds(5 * 3600L - 900), rain.at)
        // 11 → 12: fark 5'ten az, uyarı yok
        assertTrue(out.none { it.id == "weather-alert-2026-11-05" })
    }

    /** Güneş/Ay bildirimi ayrıntısı (2. analiz #152): olay seçimi, önceden haber verme, günler */
    @Test fun sunMoonOptions() = runBlocking {
        NotifyFeature.entries.forEach { FeaturePrefs.set(it, false) }
        FeaturePrefs.set(NotifyFeature.SUN, true)
        FeaturePrefs.set(NotifyFeature.MOON, true)
        val now = Instant.parse("2026-11-03T10:00:00Z")
        SunMoonPrefs.sunEvents = setOf("goldenPm")
        SunMoonPrefs.sunLead = 15
        SunMoonPrefs.sunDays = setOf(6, 7)
        SunMoonPrefs.moonEvents = setOf("quarter", "eclipse")
        SunMoonPrefs.moonLead = 60
        val all = FeatureNotifier.plan(context, now)
        val golden = all.filter { it.id.startsWith("goldenpm-") }
        assertTrue(golden.isNotEmpty() && all.none { it.id.startsWith("sunrise-") || it.id.startsWith("sunset-") })
        // Yalnız hafta sonu
        val place = AppPlace.current()
        assertTrue(golden.all { it.at.plusSeconds(900).atZone(place.zone).dayOfWeek.value in setOf(6, 7) })
        assertTrue(all.any { it.id.startsWith("moon-fq-") } && all.any { it.id.startsWith("moon-lq-") })
        assertTrue(all.none { it.id.startsWith("moon-full-") || it.id.startsWith("moon-new-") })
        // Dördün 1 saat önce
        val fq = all.first { it.id.startsWith("moon-fq-") }
        assertEquals(fq.id.substringAfterLast('-').toLong() * 60, fq.at.epochSecond + 3600 - (fq.at.epochSecond + 3600) % 60)
        listOf("notify.sun.events", "notify.sun.lead", "notify.sun.days", "notify.moon.events", "notify.moon.lead").forEach { Prefs.store.edit().remove(it).commit() }
        NotifyFeature.entries.forEach { Prefs.store.edit().remove(it.key).commit() }
    }

    /** Fotoğraf ışığı (9 Kasım 2026): ekran açılmadan hiç yok; açılınca varsayılan akşam altın saatten 20 dk önce, en çok 7 gün */
    /** Kamet ve "Kıldınız mı?" (27 Aralık 2026): varsayılan kapalı; kamet vakitten seçilen dakika sonra; işaretlenen
     *  vaktin "Kıldınız mı?" bildirimi alıcıda gösterilmez */
    @Test fun kametAndPrayed() = runBlocking {
        NotifyFeature.entries.forEach { Prefs.store.edit().remove(it.key).commit() }
        assertFalse(FeaturePrefs.isOn(NotifyFeature.KAMET))
        assertFalse(FeaturePrefs.isOn(NotifyFeature.PRAYED))
        Features.set(Tab.PRAYER, true)
        NotifyFeature.entries.forEach { FeaturePrefs.set(it, false) }
        FeaturePrefs.set(NotifyFeature.KAMET, true)
        FeaturePrefs.set(NotifyFeature.PRAYED, true)
        FeaturePrefs.kametMinutes = 15
        val now = Instant.parse("2026-12-27T00:00:00Z")
        val place = AppPlace.current()
        val all = FeatureNotifier.plan(context, now)
        val kamet = all.filter { it.id.startsWith("kamet-") }
        val dhuhr = place.entries(place.today(now)).first { it.prayer == tr.bumba.time.core.Prayer.DHUHR }.at
        assertTrue(kamet.any { it.at == dhuhr.plusSeconds(15 * 60) && it.title == T("notify.n.kamet", L("prayer.dhuhr")) })
        val prayed = all.filter { it.id.startsWith("prayed-") }
        assertEquals(15, prayed.size) // 3 gün × 5 vakit
        val day = place.today(now)
        val asr = place.entries(day).first { it.prayer == tr.bumba.time.core.Prayer.ASR }.at
        assertEquals(asr.minusSeconds(30 * 60), prayed.first { it.id == "prayed-$day-1" }.at)
        Tracker.setDayMask(day, 1 shl 1)
        org.robolectric.Shadows.shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val mgr = context.getSystemService(android.app.NotificationManager::class.java)
        mgr.cancelAll()
        FeatureAlarmReceiver().onReceive(context, android.content.Intent().putExtra("id", "prayed-$day-1").putExtra("title", "x"))
        assertEquals(0, org.robolectric.Shadows.shadowOf(mgr).allNotifications.size)
        FeatureAlarmReceiver().onReceive(context, android.content.Intent().putExtra("id", "prayed-$day-2").putExtra("title", "x"))
        assertEquals(1, org.robolectric.Shadows.shadowOf(mgr).allNotifications.size)
        Tracker.setDayMask(day, 0)
        NotifyFeature.entries.forEach { Prefs.store.edit().remove(it.key).commit() }
    }

    @Test fun photoLight() = runBlocking {
        NotifyFeature.entries.forEach { FeaturePrefs.set(it, false) }
        FeaturePrefs.set(NotifyFeature.PHOTO, true)
        val now = Instant.parse("2026-11-09T05:00:00Z")
        PhotoPrefs.used = false
        assertTrue(FeatureNotifier.plan(context, now).none { it.id.startsWith("photo-") })
        PhotoPrefs.used = true
        val all = FeatureNotifier.plan(context, now)
        val gold = all.filter { it.id.startsWith("photo-pmGold-") }
        assertEquals(7, gold.size)
        assertTrue(all.none { it.id.startsWith("photo-") && !it.id.startsWith("photo-pmGold-") })
        val place = AppPlace.current()
        val first = PhotoDay(place.today(now), place)
        assertEquals(first.start("pmGold")!!.minusSeconds(20 * 60), gold.first().at)
        assertEquals(T("photoApp.n.pmGold", 20), gold.first().title)
        assertEquals(Tab.TOOLS, gold.first().tab)
        // Sabah mavi saat, 60 dk önce; önbellekte tahmin varsa gövdede yazar
        PhotoPrefs.events = setOf("amBlue")
        PhotoPrefs.lead = 60
        val t = PhotoDay(place.today(now).plusDays(1), place).sunrise!!.toEpochMilli()
        PhotoSky.seed(place.lat, place.lon, listOf(tr.bumba.time.core.PhotoLight.Sample(t, 10.0, 40.0, 10.0, 0.0)))
        val blue = FeatureNotifier.plan(context, now).filter { it.id.startsWith("photo-") }
        assertTrue(blue.isNotEmpty() && blue.all { it.id.startsWith("photo-amBlue-") })
        val tomorrow = PhotoDay(place.today(now).plusDays(1), place)
        val tomorrowBlue = blue.first { it.id == "photo-amBlue-${tomorrow.start("amBlue")!!.epochSecond / 60}" }
        assertTrue(tomorrowBlue.body.endsWith(T("photoApp.n.q", L("photoApp.q.good"))))
        listOf(PhotoPrefs.USED, PhotoPrefs.LEAD, PhotoPrefs.EVENTS).forEach { Prefs.store.edit().remove(it).commit() }
        NotifyFeature.entries.forEach { Prefs.store.edit().remove(it.key).commit() }
    }
}
