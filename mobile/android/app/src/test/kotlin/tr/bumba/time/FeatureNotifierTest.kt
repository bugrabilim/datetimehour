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
        assertEquals("sleep", FeatureNotifier.toolRoute("habits-scr-2026-12-01"))
        assertEquals("sleep", FeatureNotifier.toolRoute("bed-3"))
        assertEquals("photo", FeatureNotifier.toolRoute("photo-pmGold-2026-12-01"))
        assertEquals("moon", FeatureNotifier.toolRoute("moon-full-1"))
        assertEquals("qibla", FeatureNotifier.toolRoute("rashdul-1"))
        assertEquals("track", FeatureNotifier.toolRoute("prayed-2026-12-27-1"))
        assertEquals(null, FeatureNotifier.toolRoute("morning-2026-12-01"))
    }

    @Test fun defaultsAndToggles() = runBlocking {
        val now = Instant.parse("2026-10-30T10:00:00Z")
        val all = FeatureNotifier.plan(context, now)
        assertTrue(all.all { it.at.isAfter(now) })
        // Gün doğumu/batımı, Ay ve mevsim bildirimleri kalktı (28 Aralık 2026); saat başı varsayılan kapalı
        assertEquals(0, all.count { it.id.startsWith("sunrise-") || it.id.startsWith("sunset-") || it.id.startsWith("moon-") || it.id.startsWith("season-") })
        assertEquals(0, all.count { it.id.startsWith("hourly-") })
        // Saat başı 2 Ocak 2027'de kalktı: açık kayıt olsa da kurulmaz
        FeaturePrefs.set(NotifyFeature.HOURLY, true)
        assertEquals(0, FeatureNotifier.plan(context, now).count { it.id.startsWith("hourly-") })
        // Günde iki genel bildirim: sabah ve akşam özeti, her gün birer tane (ağ yok, hava satırı yok)
        val mornings = all.filter { it.id.startsWith("morning-") }
        val evenings = all.filter { it.id.startsWith("evening-") }
        assertTrue(mornings.size in 13..14 && evenings.size in 13..14)
        assertEquals(0, all.count { it.id.startsWith("cal-") || it.id.startsWith("weather-") })
        assertTrue(evenings.all { it.title.isNotEmpty() && it.body.contains("—") })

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

    /** Sabah ve akşam özetleri (29 Aralık 2026): saatler, özel gün başlığı, günün sözü, yarının havası, seyrekleşme */
    @Test fun digests() {
        RuntimeEnvironment.setQualifiers("+tr")
        val place = AppPlace.current()
        val zone = place.zone
        val now = java.time.LocalDateTime.of(2026, 11, 3, 6, 0).atZone(zone).toInstant()
        val day0 = java.time.LocalDate.of(2026, 11, 3)
        val w = WeatherData(
            zone,
            WeatherData.Current(15.0, 14.0, 60.0, 10.0, 0.0, 1015.0, 2.0, 2, true, 0.0),
            emptyList(),
            listOf(18.0, 11.0, 12.0).mapIndexed { i, mx -> WeatherData.Day(day0.plusDays(i.toLong()), 2, mx, 8.0, 10, null, null, 2.0) },
        )
        Prefs.saveUnits("metric")
        Digest.markOpened(day0)
        val m = Digest.morning(context, place, now, 3, w)
        assertEquals(3, m.size)
        assertEquals(java.time.LocalDateTime.of(2026, 11, 3, 7, 30).atZone(zone).toInstant(), m[0].at)
        assertTrue(m[0].body.contains("Open-Meteo.com") && m[0].body.contains(Fmt.longDate(day0)))
        val e = Digest.evening(context, place, now, 3, w)
        assertEquals(java.time.LocalDateTime.of(2026, 11, 3, 20, 0).atZone(zone).toInstant(), e[0].at)
        val q = Quotes.on(context, day0)!!
        assertTrue(e[0].body.startsWith("“${q.first}”\n— ${q.second}"))
        // 18° → 11°: yarın belirgin soğuk uyarısı akşam özetinde
        assertTrue(e[0].body.contains(T("weather.alert.colder", 7)))
        // Uygulama 6 gündür açılmadıysa iki günde bir, 11 gündür açılmadıysa haftada bir
        Digest.markOpened(day0.minusDays(6))
        assertEquals(listOf(0L), (0..1).map { day0.plusDays(it.toLong()) }.filter { Digest.allowed(it) }.map { Math.floorMod(it.toEpochDay(), 2L) })
        Digest.markOpened(day0.minusDays(11))
        assertEquals(1, (0..6).count { Digest.allowed(day0.plusDays(it.toLong())) })
        Prefs.store.edit().remove(Digest.LAST_OPEN).commit()
        // Söz havuzu 22 dilde aynı uzunlukta
        val all = org.json.JSONObject(context.assets.open("quotes.json").bufferedReader().use { it.readText() })
        val n = all.getJSONArray("tr").length()
        assertTrue(n >= 70)
        all.keys().forEach { assertEquals(n, all.getJSONArray(it).length()) }
    }

    /** Fotoğraf ışığı (9 Kasım 2026): ekran açılmadan hiç yok; açılınca varsayılan akşam altın saatten 20 dk önce, en çok 7 gün */
    /** Kamet ve "Kıldınız mı?" (27 Aralık 2026): varsayılan kapalı; kamet vakitten seçilen dakika sonra; işaretlenen
     *  vaktin "Kıldınız mı?" bildirimi alıcıda gösterilmez */
    @Test fun kametAndPrayed() = runBlocking {
        NotifyFeature.entries.forEach { Prefs.store.edit().remove(it.key).commit() }
        assertFalse(FeaturePrefs.isOn(NotifyFeature.KAMET))
        assertTrue(FeaturePrefs.isOn(NotifyFeature.PRAYED))
        assertFalse(FeaturePrefs.isOn(NotifyFeature.FASTING))
        assertTrue(FeaturePrefs.isOn(NotifyFeature.FRIDAY))
        assertTrue(FeaturePrefs.isOn(NotifyFeature.MORNING))
        assertTrue(FeaturePrefs.isOn(NotifyFeature.EVENING))
        assertFalse(FeaturePrefs.isOn(NotifyFeature.QIBLA))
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

}
