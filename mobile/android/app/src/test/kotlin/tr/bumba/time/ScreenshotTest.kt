package tr.bumba.time

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Sekmelerin ekran görüntüleri (emülatörsüz): her sekme Türkçe açık, birkaç tanesi koyu, İngilizce ve Arapça.
 * Çıktı: app/build/screens/<ad>.png. Görsel karşılaştırma yapılmaz; görüntüler CI'da incelemek için saklanır.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ScreenshotTest {
    private val dir = System.getProperty("screens.dir") ?: "build/screens"

    private fun shot(
        name: String, tab: Tab, qualifiers: String = "tr", dark: Boolean = false, accent: String = "amber",
        model: Int = 0, items: String = HomeItem.DEFAULT_RAW, weather: Boolean = false, features: Set<Tab> = Features.OPTIONAL.toSet(),
    ) {
        RuntimeEnvironment.setQualifiers("+$qualifiers")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        // Kurulum sihirbazı (yeni kurulumda açılır) bu görüntülerde geçilmiş sayılır
        Onboarding.finish()
        // Hareketli arka planlar durağan tek kare (hava canlandırması sonsuz kare döngüsüyle beklemesin)
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        // Sekme görüntüleri bütün özellikler açıkken (yeni kurulumda yalnız Saat açıktır; firstLaunch görüntüsü)
        Features.save(features)
        Prefs.saveAppearance(if (dark) "dark" else "light")
        Prefs.saveAccent(accent)
        Prefs.saveClockModel(model)
        Prefs.saveUnits("metric")
        HomeItems.raw = items
        weatherOverride = if (weather) sampleWeather() else null
        captureRoboImage("$dir/$name.png") {
            AppTheme { Root(tab.ordinal) }
        }
        weatherOverride = null
        HomeItems.raw = HomeItem.DEFAULT_RAW
    }

    /** Ağ olmadığı için örnek hava verisi (İstanbul, parçalı bulutlu) */
    private fun sampleWeather(): WeatherData {
        val zone = java.time.ZoneId.of("Europe/Istanbul")
        val now = java.time.Instant.now()
        val today = java.time.LocalDate.now(zone)
        return WeatherData(
            zone,
            WeatherData.Current(19.4, 18.0, 64.0, 14.0, 40.0, 1016.0, 3.0, 2, true, 0.0),
            (0 until 48).map { WeatherData.Hour(now.plusSeconds(it * 3600L), 18.0 + it % 5, listOf(1, 2, 3, 61)[it % 4], it % 4 * 10, true) },
            (0 until 7).map { WeatherData.Day(today.plusDays(it.toLong()), listOf(2, 0, 61, 3, 1, 80, 0)[it], 22.0 + it % 3, 13.0 + it % 2, 20, null, null, 4.0) },
        )
    }

    private fun capture(name: String, qualifiers: String = "tr", content: @androidx.compose.runtime.Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers("+$qualifiers")
        Prefs.store.edit().putBoolean("notify.asked", true).commit()
        Prefs.saveAppearance("light")
        Prefs.saveAccent("amber")
        captureRoboImage("$dir/$name.png") {
            AppTheme { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(Theme.c.bg)) { content() } }
        }
    }

    @Test fun clock() = shot("tr-saat", Tab.CLOCK)
    @Test fun clockDark() = shot("tr-saat-koyu", Tab.CLOCK, dark = true)
    @Test fun calendar() = shot("tr-takvim", Tab.CALENDAR)
    // 2. analiz #117, #119, #123: hicri günler ve etkinlik adları açık (hafta no, Ay evreleri, saat değişimi varsayılan açık)
    @Test fun calendarView() {
        CalView.load(); CalView.week = true
        shot("tr-takvim-gorunum", Tab.CALENDAR)
    }
    // 2. analiz #116, #119, #122, #126, #127: hafta, gün, ajanda, yıl (yoğunluk), hicri ay, Almanya tatilleri, bayram kartı
    @Test fun calendarModes() {
        CalView.load()
        try {
            for ((m, n) in listOf("week" to "tr-takvim-hafta", "day" to "tr-takvim-gun", "agenda" to "tr-takvim-ajanda", "year" to "tr-takvim-yil")) {
                CalView.mode = m; CalView.save(); shot(n, Tab.CALENDAR)
            }
            CalView.mode = "month"; CalView.hijri = true; CalView.save(); shot("tr-takvim-hicri", Tab.CALENDAR)
            CalView.hijri = false; CalView.country = "DE"; CalView.save(); shot("de-takvim-almanya", Tab.CALENDAR, "de")
        } finally {
            CalView.mode = "month"; CalView.hijri = false; CalView.country = "TR"; CalView.save()
        }
        capture("tr-bayram-karti") { BayramCard("Ramazan Bayramı 1. gün") }
    }
    @Test fun world() = shot("tr-dunya", Tab.WORLD)
    @Test fun worldDark() = shot("tr-dunya-koyu", Tab.WORLD, dark = true)
    @Test fun seasons() = shot("tr-mevsimler", Tab.SEASONS)
    @Test fun prayer() = shot("tr-vakitler", Tab.PRAYER)
    // Yaklaşan özel gün satırı görünürken (Miraç Kandili 3 gün sonra)
    @Test fun prayerUpcoming() {
        nowOverride = java.time.Instant.parse("2027-01-01T08:00:00Z")
        try { shot("tr-vakitler-yaklasan", Tab.PRAYER) } finally { nowOverride = null }
    }
    @Test fun tools() = shot("tr-araclar", Tab.TOOLS)
    // Seçenek B (2. analiz #195, #197): Tümü sayfasında sık kullanılanlar
    @Test fun allFavorites() {
        Prefs.store.edit().putString(AllPrefs.FAVS, "alarm,quran,weather,pomodoro").commit(); AllPrefs.reload()
        try { shot("tr-tumu-sik", Tab.TOOLS, dark = true) } finally { Prefs.store.edit().remove(AllPrefs.FAVS).commit(); AllPrefs.reload() }
    }
    @Test fun english() = shot("en-saat", Tab.CLOCK, "en")
    @Test fun arabic() = shot("ar-vakitler", Tab.PRAYER, "ar")
    // İlk dalga yeni diller (31 Ekim 2026): Endonezce (Android kaynak kodu "in"), Urduca ve Farsça (sağdan sola), Fransızca, Rusça
    @Test fun indonesian() = shot("id-vakitler", Tab.PRAYER, "in")
    @Test fun urdu() = shot("ur-saat", Tab.CLOCK, "ur")
    @Test fun urduPrayerDark() = shot("ur-vakitler-koyu", Tab.PRAYER, "ur", dark = true)
    @Test fun persian() = shot("fa-vakitler", Tab.PRAYER, "fa")
    @Test fun french() = shot("fr-araclar", Tab.TOOLS, "fr")
    @Test fun russian() = shot("ru-takvim", Tab.CALENDAR, "ru")
    @Test fun japanese() = shot("ja-vakitler", Tab.PRAYER, "ja")
    @Test fun korean() = shot("ko-saat", Tab.CLOCK, "ko")
    @Test fun chinese() = shot("zh-takvim", Tab.CALENDAR, "zh")
    @Test fun filipino() = shot("fil-araclar", Tab.TOOLS, "b+fil")
    @Test fun thai() = shot("th-takvim", Tab.CALENDAR, "th")
    // Üçüncü dalga yeni diller (4 Kasım 2026): İspanyolca, Portekizce (Brezilya), Hintçe
    @Test fun spanish() = shot("es-vakitler", Tab.PRAYER, "es")
    @Test fun portuguese() = shot("pt-saat", Tab.CLOCK, "pt")
    @Test fun hindi() = shot("hi-takvim", Tab.CALENDAR, "hi")
    // Dördüncü dalga (10 Kasım 2026): Bengalce
    @Test fun bengali() = shot("bn-vakitler", Tab.PRAYER, "bn")
    @Test fun malay() = shot("ms-vakitler", Tab.PRAYER, "ms")
    // Özbekçe ve Kazakça (26 Aralık 2026)
    @Test fun uzbek() = shot("uz-vakitler", Tab.PRAYER, "uz")
    @Test fun kazakh() = shot("kk-vakitler", Tab.PRAYER, "kk")
    // Araçlar alt sayfaları
    private fun tool(name: String, route: String) {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.saveAppearance("light")
        Prefs.saveAccent("amber")
        captureRoboImage("$dir/$name.png") {
            AppTheme {
                Box(Modifier.background(Theme.c.bg)) { ToolsScreen(route) {} }
            }
        }
    }

    @Test fun alarm() {
        // Görevli ve güneşe bağlı alarm: listedeki iki tonlu görev ve güneş simgeleri (8 Kasım 2026)
        AlarmItem.save(listOf(AlarmItem(id = "a", hour = 7, minute = 0, days = AlarmItem.WEEKDAYS, snooze = 10, task = "math", preAlarm = 10),
            AlarmItem(id = "b", hour = 9, minute = 30, label = "Spor", enabled = false, task = "squat"),
            AlarmItem(id = "c", hour = 6, minute = 0, label = "Sabah yürüyüşü", days = AlarmItem.WEEKDAYS, sun = "rise", task = "steps")))
        tool("tr-alarm", "alarm")
        AlarmItem.save(emptyList())
        tool("tr-alarm-bos", "alarm")
        // Düzenleme sayfası (29 Aralık 2026 düzeni): bölümler kapalı ve Uyanma açık
        val item = AlarmItem(id = "a", hour = 7, minute = 0, days = AlarmItem.WEEKDAYS, snooze = 10, task = "math", preAlarm = 10, rise = true,
            link = "https://open.spotify.com/playlist/x")
        for ((name, sec) in listOf("tr-alarm-duzenle" to "", "tr-alarm-duzenle-uyanma" to "wake", "tr-alarm-duzenle-ses" to "sound")) {
            captureRoboImage("$dir/$name.png") {
                AppTheme { AlarmEditor(item, isNew = false, onDismiss = {}, onDelete = {}, inDialog = false, openSection = sec) {} }
            }
        }
    }
    @Test fun stopwatches() {
        // Ana kronometre durmuş, iki ek kronometre: biri sayıyor (Fırın), biri durmuş
        val now = System.currentTimeMillis()
        Prefs.store.edit().putLong("sw.start", 0).putLong("sw.acc", 95_400).putString("sw.laps", "41000,95400").commit()
        StopwatchItem.save(listOf(StopwatchItem(id = "a", name = "Fırın", start = now - 754_000), StopwatchItem(id = "b", acc = 62_250)))
        tool("tr-kronometreler", "stopwatch")
        StopwatchItem.save(emptyList())
        Prefs.store.edit().remove("sw.acc").remove("sw.laps").commit()
    }
    @Test fun timer() {
        TimerHistory.clear()
        TimerHistory.record("", 600_000)
        TimerHistory.record("Çay", 300_000)
        // İki zamanlayıcı: biri çalışıyor (Çay), biri duraklatılmış
        val now = System.currentTimeMillis()
        TimerItem.save(listOf(TimerItem(id = "a", name = "Çay", total = 300_000, end = now + 185_000),
            TimerItem(id = "b", name = "", total = 900_000, left = 420_000)))
        tool("tr-zamanlayici", "timer")
    }
    @Test fun hiit() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.saveAppearance("dark")
        Prefs.saveAccent("amber")
        // 50. saniyede: ısınma 10 sn + çalışma 30 sn bitti, ilk dinlenmenin 10. saniyesi
        Prefs.store.edit().putString("hiit.cfg", "10,30,15,8").putLong("hiit.start", System.currentTimeMillis() - 50_000)
            .putLong("hiit.paused", System.currentTimeMillis()).commit()
        captureRoboImage("$dir/tr-hiit.png") { AppTheme { Box(Modifier.background(Theme.c.bg)) { HiitScreen() } } }
        Prefs.store.edit().remove("hiit.start").remove("hiit.paused").commit()
        Prefs.saveAppearance("light")
    }
    /** Aralık antrenmanı bitti: özet, yarın hatırlat; ardından geçmiş kartı (2. analiz #135) */
    @Test fun hiitDone() {
        RuntimeEnvironment.setQualifiers("+tr")
        HiitLog.clear()
        val cfg = HiitConfig(10, 30, 15, 8)
        Prefs.store.edit().putString("hiit.cfg", cfg.toString()).remove("hiit.routine")
            .putLong("hiit.start", System.currentTimeMillis() - (cfg.totalSeconds + 5) * 1000L).putLong("hiit.paused", 0L).commit()
        captureRoboImage("$dir/tr-hiit-bitti.png") { AppTheme { Box(Modifier.background(Theme.c.bg)) { HiitScreen() } } }
        HiitLog.add(cfg, System.currentTimeMillis() - 86_400_000L)
        Prefs.store.edit().remove("hiit.start").remove("hiit.paused").commit()
        captureRoboImage("$dir/tr-hiit-gecmis.png") { AppTheme { Box(Modifier.background(Theme.c.bg)) { HiitScreen() } } }
        HiitLog.clear()
    }
    /** Görsel zamanlayıcı: pasta ve kum saati (2. analiz #140) */
    @Test fun visualTimer() = capture("tr-gorsel-zamanlayici") {
        androidx.compose.foundation.layout.Row(Modifier.padding(16.dp)) {
            VisualTimerContent(20 * 60_000L, 60 * 60_000L, "pie", Modifier.weight(1f))
            VisualTimerContent(20 * 60_000L, 60 * 60_000L, "sand", Modifier.weight(1f))
        }
    }
    @Test fun routine() {
        RuntimeEnvironment.setQualifiers("+tr")
        // 7 dakika antrenmanı, 75. saniye: üçüncü hareket (şınav)
        Routines.select(Routines.templates().first { it.first == "seven" }.second)
        Prefs.store.edit().putLong("hiit.start", System.currentTimeMillis() - 85_000).putLong("hiit.paused", System.currentTimeMillis()).commit()
        captureRoboImage("$dir/tr-rutin.png") { AppTheme { Box(Modifier.background(Theme.c.bg)) { HiitScreen() } } }
        Prefs.store.edit().remove("hiit.start").remove("hiit.paused").commit()
        Routines.select(null)
        captureRoboImage("$dir/tr-rutinler.png") { AppTheme { Box(Modifier.background(Theme.c.bg)) { RoutinePicker(onPick = {}) } } }
    }
    /** Vakit bildirimleri ayarı (açık hâlde: vakitler, zaman, ses) */
    @Test fun notifySettings() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.saveAppearance("light")
        Prefs.saveAccent("amber")
        NotifyPrefs.saveEnabled(true)
        Features.set(Tab.PRAYER, true)
        captureRoboImage("$dir/tr-bildirim-ayarlari.png") { AppTheme { NotificationsScreen {} } }
        RuntimeEnvironment.setQualifiers("+h2600dp")
        captureRoboImage("$dir/tr-bildirim-ayarlari-tam.png") { AppTheme { NotificationsScreen {} } }
        // Hepsi açık (2 Ocak 2027, patronun isteği)
        for (f in listOf(NotifyFeature.FRIDAY, NotifyFeature.QIBLA, NotifyFeature.FASTING, NotifyFeature.KAMET, NotifyFeature.PRAYED)) FeaturePrefs.set(f, true)
        val oldPrayers = NotifyPrefs.prayers
        NotifyPrefs.savePrayers(tr.bumba.time.core.Prayer.entries.toSet())
        captureRoboImage("$dir/tr-bildirim-ayarlari-hepsi.png") { AppTheme { NotificationsScreen {} } }
        for (f in listOf(NotifyFeature.QIBLA, NotifyFeature.FASTING, NotifyFeature.KAMET)) FeaturePrefs.set(f, false)
        NotifyPrefs.savePrayers(oldPrayers)
        NotifyPrefs.saveEnabled(false)
        // Namaz vakitleri ana anahtarı kapalı: vakitler görünmez (2 Ocak 2027)
        captureRoboImage("$dir/tr-bildirim-vakitler-kapali.png") { AppTheme { NotificationsScreen {} } }
        // Satırın adına dokununca açılan pencereler (1 Ocak 2027)
        RuntimeEnvironment.setQualifiers("+h800dp")
        seedTestWeather()
        captureRoboImage("$dir/tr-aksam-ozeti.png") { AppTheme { NotifyInfoDialog("evening") {} } }
    }

    /** Sıradaki Ramazan'ın imsakiyesi (İstanbul): sayfa ve paylaşılan görselin kendisi */
    @Test fun imsakiye() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.saveAppearance("light")
        Prefs.saveProvince("istanbul")
        val place = AppPlace.current()
        val ramadan = Imsakiye.nextRamadan(java.time.LocalDate.of(2026, 10, 18)) ?: return
        captureRoboImage("$dir/tr-imsakiye.png") { AppTheme { ImsakiyeScreen(place, ramadan) {} } }
        java.io.File("$dir/tr-imsakiye-gorsel.png").outputStream().use {
            Imsakiye.draw(place, ramadan).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun kidsColor() = shot("tr-saat-renk", Tab.CLOCK, accent = "kid-purple")
    @Test fun clockWeather() = shot("tr-saat-hava", Tab.CLOCK, weather = true)

    /** Hava neyse ekran öyle (2. analiz #193): saat ekranının zemini seçili yerin havası (örnek: rüzgârlı yağmur) */
    @Test fun clockLiveWeather() {
        val place = AppPlace.current()
        val base = sampleWeather()
        WeatherCache.seed(place.lat, place.lon, base.copy(current = base.current.copy(code = 63, wind = 45.0, precipitation = 5.0, cloud = 90.0)))
        Prefs.store.edit().putBoolean(WeatherScene.CLOCK_KEY, true).commit()
        shot("tr-saat-canli-hava", Tab.CLOCK)
        Prefs.store.edit().remove(WeatherScene.CLOCK_KEY).commit()
    }
    // Üç saat tipi (28 Aralık 2026, soru 19)
    @Test fun clockDigital() = shot("tr-saat-dijital", Tab.CLOCK, model = ClockModel.DIGITAL.ordinal)
    @Test fun clockFlip() = shot("tr-saat-cevirmeli", Tab.CLOCK, model = ClockModel.FLIP.ordinal, dark = true)
    @Test fun clockAllItems() = shot("tr-saat-alanlar", Tab.CLOCK, model = ClockModel.DIGITAL.ordinal, weather = true,
        items = "date,next,week-wx,month,prayers,upcoming,world,weather")
    @Test fun clockArabic() = shot("ar-saat", Tab.CLOCK, "ar", weather = true)
    // Yan çevrilmiş: saat sekmesi tam ekran açılır; diğer sekmelerde alt bar ve sistem çubukları gizli
    @Test fun landscapeClock() = shot("tr-yatay-saat", Tab.CLOCK, "tr-land")
    @Test fun landscapeWeather() = shot("tr-yatay-hava", Tab.WEATHER, "tr-land", weather = true)
    @Test fun landscapePrayer() = shot("tr-yatay-vakitler", Tab.PRAYER, "tr-land", dark = true)
    // İlk açılış: yalnız Saat (alt bar yok; dişli ve özellikleri açma satırı); bir özellik açıkken iki sekmeli bar
    @Test fun firstLaunch() = shot("tr-ilk-acilis", Tab.CLOCK, features = emptySet())

    /** Kurulumu geçen yeni kullanıcı: Saat, ortada "Kuruluma devam et", sağda Tümü */
    /** Yeni kurulumdaki alt çubuk: Saat, Hava, Takvim, "Ekle", Tümü (24 Aralık 2026, patronun isteği) */
    @Test fun barAdd() = shot("tr-alt-cubuk-ekle", Tab.CLOCK, features = setOf(Tab.WEATHER, Tab.CALENDAR, Tab.TOOLS))
    @Test fun twoFeatures() = shot("tr-iki-ozellik", Tab.PRAYER, features = setOf(Tab.PRAYER, Tab.WEATHER))
    @Test fun homeItemsEditor() = capture("tr-saat-duzenle") { HomeItemsEditor() }
    @Test fun fullscreen() = capture("tr-saat-tam-ekran") { FullscreenClock {} }
    // 2. analiz #169: yatayda saatin yanında takvim
    @Test fun fullscreenDuo() {
        FsDuo.save("calendar")
        try { capture("tr-yatay-duo", "tr-land") { FullscreenClock {} } } finally { FsDuo.save("off") }
    }
    // 2. analiz #12, #21, #22: ikili saat dilimi, küçük saniye, tabela
    @Test fun clockSmallSeconds() {
        ClockLook.saveSecSmall(true)
        try { shot("tr-saat-kucuk-saniye", Tab.CLOCK, model = ClockModel.DIGITAL.ordinal) } finally { ClockLook.saveSecSmall(false) }
    }
    @Test fun fullscreenBanner() {
        FsLook.saveText("İYİ Kİ DOĞDUN")
        ClockLook.saveBanner(true)
        try { capture("tr-tam-ekran-tabela") { FullscreenClock {} } } finally { ClockLook.saveBanner(false); FsLook.saveText("") }
    }
}
