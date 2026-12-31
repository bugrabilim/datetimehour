package tr.bumba.time

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Süren sayaçlar bildirimi: zamanlayıcı, kronometre ve sıradaki vakit; bitenler kalkar */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class LiveNotificationsTest {
    private val c = RuntimeEnvironment.getApplication()
    private fun active() = shadowOf(c.getSystemService(NotificationManager::class.java)).allNotifications
        .filter { it.channelId == LiveNotifications.CHANNEL }

    @Test fun timersStopwatchPrayer() {
        val now = System.currentTimeMillis()
        TimerItem.save(listOf(TimerItem(id = "a", name = "Çay", total = 300_000, end = now + 200_000), TimerItem(id = "b", total = 60_000, left = 30_000)))
        // Sıradaki vakit varsayılan açık (27 Aralık 2026); önce kapalıyken sayılır
        Prefs.store.edit().putLong("sw.start", now - 5_000).putLong("sw.acc", 1_000).putBoolean(LiveNotifications.PRAYER_KEY, false).apply()
        LiveNotifications.sync(c, now)
        val n = active()
        // Zamanlayıcı kalktı (28 Aralık 2026): yalnız kronometre
        assertEquals(1, n.size)
        // Kronometre: başlangıç duraklamalar düşülerek
        assertTrue(n.any { it.`when` == now - 6_000 })
        // Sıradaki vakit açılınca eklenir
        Prefs.store.edit().putBoolean(LiveNotifications.PRAYER_KEY, true).apply()
        LiveNotifications.sync(c, now)
        assertEquals(2, active().size)
        // Kronometre durunca ve zamanlayıcı bitince kalkar
        Prefs.store.edit().putLong("sw.start", 0).putBoolean(LiveNotifications.PRAYER_KEY, false).apply()
        LiveNotifications.sync(c, now + 300_000)
        assertEquals(0, active().size)
    }

    /** Bildirim alanında hava (4 Kasım 2026): son özetten sayaçsız bildirim, düğmesiz (16 Kasım 2026: "Kapat" kalktı); kapatınca kalkar */
    @Test fun weather() {
        val now = System.currentTimeMillis()
        Prefs.saveUnits("metric")
        Prefs.store.edit().putBoolean(LiveNotifications.PRAYER_KEY, false).putBoolean(LiveNotifications.WEATHER_KEY, true).putLong(LiveNotifications.WEATHER_SINCE, now)
            .putString("live.weather.snap", """{"t":18.4,"c":2,"d":true,"p":"İstanbul","at":${now - 60_000},"hi":21,"lo":12}""").apply()
        LiveNotifications.sync(c, now)
        val n = active().single()
        assertTrue(n.extras.getString("android.title")!!.startsWith("18°"))
        assertTrue(n.extras.getString("android.text")!!.contains("Open-Meteo.com"))
        assertTrue(n.actions.isNullOrEmpty())
        // iPhone'daki gibi en çok 8 saat (uygulama açılınca yeniden başlar)
        LiveNotifications.sync(c, now + 8 * 3_600_000L + 60_000)
        assertEquals(0, active().size)
        LiveNotifications.weatherTouch(now + 13 * 3_600_000L)
        // 12 saatten eski özet gösterilmez
        LiveNotifications.sync(c, now + 13 * 3_600_000L)
        assertEquals(0, active().size)
        // Kilit ekranı kapalı, durum çubuğu açık: bildirim kalır, kilit ekranında gizli (29 Aralık 2026)
        LiveNotifications.sync(c, now)
        assertEquals(1, active().size)
        LiveNotifications.setWeather(c, false)
        assertEquals(android.app.Notification.VISIBILITY_SECRET, active().single().visibility)
        // İkisi de kapanınca kalkar
        LiveNotifications.setWeather(c, false, LiveNotifications.WEATHER_BAR)
        assertEquals(0, active().size)
    }

    /** Kilit ekranında tek gösterim (31 Aralık 2026, patronun isteği): vakit açılınca kilit ekranındaki hava kapanır,
     *  durum çubuğunda yalnız hava kalır; hava açılınca vakit kapanır */
    @Test fun lockScreenShowsOne() {
        val now = System.currentTimeMillis()
        Prefs.saveUnits("metric")
        Prefs.store.edit().putBoolean(LiveNotifications.WEATHER_KEY, true).putBoolean(LiveNotifications.WEATHER_BAR, true)
            .putLong(LiveNotifications.WEATHER_SINCE, now)
            .putString("live.weather.snap", """{"t":10,"c":2,"d":true,"p":"İstanbul","at":${now - 60_000},"hi":10,"lo":6}""").apply()
        LiveNotifications.sync(c, now)
        assertTrue(active().single().extras.getString("android.title")!!.startsWith("10°"))
        LiveNotifications.setPrayer(c, true)
        assertEquals(false, Prefs.store.getBoolean(LiveNotifications.WEATHER_KEY, true))
        assertEquals(true, Prefs.store.getBoolean(LiveNotifications.WEATHER_BAR, false))
        val ns = active()
        assertEquals(2, ns.size)
        val p = ns.single { it.extras.getString("android.title")?.startsWith("10°") != true }
        assertEquals(false, p.extras.getBoolean("android.showChronometer"))
        LiveNotifications.setWeather(c, true)
        assertEquals(false, Prefs.store.getBoolean(LiveNotifications.PRAYER_KEY, true))
        assertEquals(1, active().size)
    }
}
