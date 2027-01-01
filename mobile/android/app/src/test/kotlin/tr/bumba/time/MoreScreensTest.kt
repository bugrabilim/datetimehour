package tr.bumba.time

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Sekme dışı ekranlar ve widget'lar: hava durumu (ağsız örnek veriyle), ayarlar, renk, hakkında, Google Takvimi
 * rehberi ve beş widget. Çıktı: app/build/screens/<ad>.png (ScreenshotTest gibi; karşılaştırma yapılmaz).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class MoreScreensTest {
    private val dir = System.getProperty("screens.dir") ?: "build/screens"

    private fun shot(
        name: String, qualifiers: String = "tr", dark: Boolean = false, imperial: Boolean = false,
        atmo: String = "", fontScale: Int = 100, content: @Composable () -> Unit,
    ) {
        RuntimeEnvironment.setQualifiers("+$qualifiers")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        Prefs.saveAppearance(if (dark) "dark" else "light")
        Prefs.saveAccent("amber")
        Atmosphere.save(atmo)
        FontScale.save(fontScale)
        // Kurulum sihirbazı geçilmiş sayılır (yeni kurulum işareti sonraki testlere sızmasın)
        Onboarding.finish()
        // Hareketli arka planlar durağan tek kare çizer (sonsuz kare döngüsü ekran görüntüsünü bekletmesin)
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        // Robolectric'te bölge ABD: birimler açıkça metrik
        if (!imperial) Prefs.saveUnits("metric")
        captureRoboImage("$dir/$name.png") {
            AppTheme { Column(Modifier.fillMaxSize().appBackdrop(Theme.c)) { content() } }
        }
        Atmosphere.save("")
        FontScale.save(100)
    }

    private fun page(name: String, title: String, dark: Boolean = false, qualifiers: String = "tr", content: @Composable () -> Unit) =
        shot(name, qualifiers = qualifiers, dark = dark) { SubBar(title, onBack = {}); content() }

    /** Paylaşım kartları (rakip analizi #16, #29): Canvas'la çizilen görseller doğrudan PNG olarak yazılır */
    @Test
    fun shareCards() {
        RuntimeEnvironment.setQualifiers("+tr")
        val place = AppPlace.current()
        val now = java.time.Instant.parse("2027-03-09T09:00:00Z") // Ramazan Bayramı 1. günü
        java.io.File(dir).mkdirs()
        java.io.FileOutputStream("$dir/tr-paylas-vakitler.png").use { ShareCards.prayer(place, now).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val cd = CountdownItem(title = "Yaz tatili", emoji = "🏖️", target = java.time.Instant.parse("2027-06-25T09:00:00Z").toEpochMilli())
        java.io.FileOutputStream("$dir/tr-paylas-geri-sayim.png").use { ShareCards.countdown(cd, now).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun seedWeather(current: Int = 2, wind: Double = 14.0, precip: Double = 0.0, cloud: Int = 60) =
        seedTestWeather(current, wind, precip, cloud)

    @Test fun weather() {
        Prefs.saveProvince("istanbul")
        seedWeather()
        shot("tr-hava") { WeatherScreen() }
        // Bütün sayfa (27 Aralık 2026): Şimdi ve "Daha fazla" yok; Ay en altta, Ayrıntılar ile Güneş ve Ay kapalı
        org.junit.Assert.assertEquals(listOf("hourly", "daily", "air", "humid", "moon"),
            WeatherCards.order("").filter { it in WeatherCards.on() })
        shot("tr-hava-tam", qualifiers = "tr-h3400dp") { WeatherScreen() }
        // Saatlik tahmin 10 günlüğün altına alınınca boşluk değişmez, 10 günlük yukarı kayar (29 Aralık 2026)
        val saved = Prefs.store.getString(WeatherCards.KEY, "")
        Prefs.store.edit().putString(WeatherCards.KEY, "daily,hourly,air,humid,moon").commit()
        shot("tr-hava-gunluk-ustte") { WeatherScreen() }
        Prefs.store.edit().putString(WeatherCards.KEY, saved).commit()
        // Yeni tek konulu kartlar (varsayılan kapalı): hepsi açıkken
        WeatherCards.saveOn(WeatherCards.on() + WeatherTiles.IDS)
        // Sayfa açılınca önbellek ağdan yenilenebilir; örnek veriyle yeniden doldurulur
        seedWeather()
        org.junit.Assert.assertEquals("wxc.pFalling", WeatherTiles.pressureTrend(WeatherCache.cached(AppPlace.current().lat, AppPlace.current().lon)!!))
        shot("tr-hava-kartlar", qualifiers = "tr-h5200dp") { WeatherScreen() }
    }

    /** Hava sayfasında kayıtlı yerler arasında kaydırma (1 Ocak 2027): kayıtlı yer yoksa İstanbul, İstanbul'daysa Antalya */
    @Test fun weatherPlaces() {
        Prefs.saveSavedPlaces(emptyList())
        Prefs.saveProvince("istanbul")
        org.junit.Assert.assertEquals(listOf("istanbul", "antalya"), WeatherPlaces.list(AppPlace.current()).map { it.id })
        Prefs.saveProvince("d:istanbul:kadikoy")
        org.junit.Assert.assertEquals("antalya", WeatherPlaces.list(AppPlace.current())[1].id)
        Prefs.saveProvince("ankara")
        org.junit.Assert.assertEquals(listOf("ankara", "istanbul"), WeatherPlaces.list(AppPlace.current()).map { it.id })
        Prefs.saveSavedPlaces(listOf("ankara", "izmir", "bursa"))
        org.junit.Assert.assertEquals(listOf("ankara", "izmir", "bursa"), WeatherPlaces.list(AppPlace.current()).map { it.id })
        Prefs.saveSavedPlaces(emptyList())
        Prefs.saveProvince("istanbul")
        seedWeather()
        shot("tr-hava-yerler") { WeatherScreen() }
    }

    /** Vakitler de kayıtlı yerler arasında kaydırılır, hızlı geçiş düğmeleri yok (1 Ocak 2027, patronun isteği) */
    @Test fun prayerPlaces() {
        Prefs.saveProvince("istanbul")
        Prefs.saveSavedPlaces(listOf("istanbul", "d:kocaeli:kartepe"))
        shot("tr-vakitler-yerler") { PrayerScreen() }
        Prefs.saveSavedPlaces(emptyList())
    }

    /** Eski kayıtta saatlik kart kapalı ve aşağıdaysa bir kez açılıp 10 günlüğün üstüne gelir (27 Aralık 2026) */
    @Test fun weatherHourlyMigration() {
        Prefs.saveProvince("istanbul")
        Prefs.store.edit().putString(WeatherCards.KEY, "moon,daily,now,hourly").putString(WeatherCards.ON_KEY, "daily,now").remove("weather.order.v2").commit()
        WeatherCards.migrate()
        val o = WeatherCards.order(Prefs.store.getString(WeatherCards.KEY, "")!!)
        org.junit.Assert.assertEquals(listOf("hourly", "daily"), o.take(2))
        org.junit.Assert.assertEquals(listOf("sun", "moon"), o.takeLast(2))
        org.junit.Assert.assertEquals(setOf("hourly", "daily", "humid", "moon"), WeatherCards.on())
        seedWeather(precip = 1.2, cloud = 95)
        shot("tr-hava-yagmur") { WeatherScreen() }
    }

    /** 2. analiz #107, #111, #113, #114: saatlik eğri, etkinlik uygunluğu, hava kalitesi ve polen, meteogram, modeller */
    @Test fun weatherExtras() {
        Prefs.saveProvince("istanbul")
        seedWeather()
        val place = AppPlace.current()
        AirCache.seed(place.lat, place.lon, AirData(34.0, 12.4, 21.0, 61.0, 18.0, mapOf("grass" to 32.0, "olive" to 8.0, "birch" to 0.0)))
        shot("tr-hava-grafik-uygunluk") {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                val d = WeatherCache.cached(place.lat, place.lon)!!
                HourlyChart(d)
                AirCard(place)
            }
        }
    }

    /** Hava neyse ekran öyle (2. analiz #193): rüzgârlı yağmur, karlı, rüzgârlı açık hava */
    @Test fun liveWeather() {
        Prefs.saveProvince("istanbul")
        seedWeather(current = 63, wind = 48.0, precip = 6.0, cloud = 95)
        shot("tr-hava-yagmur-ruzgar") { WeatherScreen() }
        seedWeather(current = 73, wind = 12.0, precip = 2.0, cloud = 100)
        shot("tr-hava-kar", dark = true) { WeatherScreen() }
        seedWeather(current = 1, wind = 42.0, precip = 0.0, cloud = 10)
        shot("tr-hava-ruzgar") { WeatherScreen() }
    }

    @Test fun weatherDarkImperial() {
        Prefs.saveProvince("istanbul")
        seedWeather()
        Prefs.saveUnits("imperial")
        shot("en-hava-koyu", "en", dark = true, imperial = true) { WeatherScreen() }
        Prefs.saveUnits("metric")
    }

    @Test fun settings() = page("tr-ayarlar", "Ayarlar") { SettingsScreen({}) }
    @Test fun settingsGroup() = page("tr-ayarlar-genel", "Genel") { SettingsScreen({}, group = "general") }
    /** Ayarlar sekmesindeki grup sayfaları tam boy (28 Aralık 2026, patronla gözden geçirme) */
    @Test fun settingsGroupsFull() {
        val tr = mapOf("general" to "Genel")
        for (g in SETTINGS_GROUP_TITLES.keys) page("tr-ayarlar-$g-tam", tr.getValue(g), qualifiers = "tr-h2600dp") { SettingsScreen({}, group = g) }
    }
    @Test fun colors() = page("tr-renk", "Uygulama rengi") { ColorScreen() }
    @Test fun about() = page("tr-hakkinda", "Hakkında") { AboutScreen() }
    @Test fun aboutDark() = page("tr-hakkinda-koyu", "Hakkında", dark = true) { AboutScreen() }
    @Test fun google() = page("tr-google-takvim", "Google Takvimi") { GoogleCalendarGuide() }
    @Test fun notifications() = shot("tr-bildirimler") { NotificationsScreen {} }
    @Test fun notificationsFull() = page("tr-bildirimler-tam", "Bildirimler", qualifiers = "tr-h2600dp") { NotificationsScreen {} }
    @Test fun countdowns() {
        val z = java.time.ZoneId.systemDefault()
        fun at(d: LocalDate, h: Int = 0) = d.atTime(h, 0).atZone(z).toInstant().toEpochMilli()
        // Fotoğraflı kart: sentez bir gün batımı görüntüsü (dosya uygulama dosyalarında "cd-a.jpg")
        val c = RuntimeEnvironment.getApplication()
        val bmp = android.graphics.Bitmap.createBitmap(400, 240, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(bmp).drawPaint(android.graphics.Paint().apply {
            shader = android.graphics.LinearGradient(0f, 0f, 0f, 240f, 0xFFFF8A3D.toInt(), 0xFF5B2A86.toInt(), android.graphics.Shader.TileMode.CLAMP)
        })
        java.io.File(c.filesDir, "cd-a.jpg").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        CountdownItem.save(listOf(
            CountdownItem(id = "a", title = "Annemin doğum günü", emoji = "🎂", target = at(LocalDate.now().plusDays(23)), yearly = true, photo = 1),
            CountdownItem(id = "b", title = "Tatil", emoji = "🏖️", target = at(LocalDate.now().plusDays(61), 8)),
            CountdownItem(id = "c", title = "Sunum", emoji = "💼", target = System.currentTimeMillis() + 5 * 3_600_000L),
        ))
        page("tr-geri-sayimlar", "Zamanlayıcı") { CountdownsScreen() }
        CountdownItem.save(emptyList())
    }
    /** Uyku (rakip analizi #17): plan açık (kalkış 07.00, 8 saat), döngüler, uyku sesleri */
    @Test fun sleep() {
        RuntimeEnvironment.setQualifiers("+tr")
        SleepPlan.on = true
        page("tr-uyku", L("sleep.title")) { SleepScreen() }
        // "Nasıl çalışır?" alt sayfası (doğal tasarım madde 13): uzun açıklamalar burada
        shot("tr-nasil-calisir") {
            HowItWorksContent(listOf(L("sleep.plan") to L("sleep.plan.note"), L("alarm.smart") to L("smart.how"), L("settings.privacy") to L("sleep.privacy")))
        }
        SleepPlan.on = false
        // Akıllı alarm penceresi seçili alarm varken Uyku ekranındaki akıllı alarm kartı (31 Ekim 2026)
        val saved = AlarmItem.load()
        AlarmItem.save(listOf(AlarmItem(id = "smart", hour = 7, minute = 0, days = (1..7).toList(), smart = 30)))
        page("tr-akilli-alarm", L("sleep.title")) { SleepScreen() }
        AlarmItem.save(saved)
    }

    /** Alarm kapatma görevi (#13): matematik ve sallama */
    @Test fun wakeTasks() {
        RuntimeEnvironment.setQualifiers("+tr")
        shot("tr-alarm-gorevi", dark = true) {
            androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                WakeTaskPanel(AlarmItem(id = "m", hour = 7, minute = 0, task = "math", taskLevel = 2)) {}
            }
        }
        shot("tr-alarm-gorevi-sallama") {
            androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                WakeTaskPanel(AlarmItem(id = "s", hour = 7, minute = 0, task = "shake")) {}
            }
        }
        // Yeni görevler (2. analiz #37): squat, sesli okuma (nesne görevi 24 Aralık 2026'da kalktı)
        shot("tr-alarm-gorevi-yeni") {
            androidx.compose.foundation.layout.Column(Modifier.padding(24.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(28.dp)) {
                WakeTaskPanel(AlarmItem(id = "q", hour = 7, minute = 0, task = "squat")) {}
                WakeTaskPanel(AlarmItem(id = "v", hour = 7, minute = 0, task = "speak")) {}
            }
        }
    }

    /** 2. analiz #34 görev zinciri (1/2), #45 uyanma denetimi halkası */
    @Test fun wakeChainAndCheck() {
        RuntimeEnvironment.setQualifiers("+tr")
        shot("tr-alarm-gorev-zinciri") {
            androidx.compose.foundation.layout.Column(Modifier.padding(24.dp)) {
                WakeTaskPanel(AlarmItem(id = "c", hour = 7, minute = 0, task = "math", chain = listOf("typing"))) {}
            }
        }
        shot("tr-uyanma-denetimi") {
            WakeCheckScreen(System.currentTimeMillis() + 75_000L, {}, {})
        }
    }

    /** Gün doğumu ışığı: alarmdan 8 dk önce (30 dk pencere), tam ekran saat sıcak renkle aydınlanmış */
    @Test fun sunriseLight() {
        val at = java.time.LocalDateTime.now().plusMinutes(8)
        AlarmItem.save(listOf(AlarmItem(id = "s", hour = at.hour, minute = at.minute, sunrise = 30)))
        shot("tr-gun-dogumu-isigi") { FullscreenClock {} }
        AlarmItem.save(emptyList())
    }

    /** Hareketli arka planlar (testte tek kare): gece gökyüzü ve renk akışıyla tam ekran saat */
    @Test fun animatedBackgrounds() {
        // "Animasyonları kapat" açık: arka plan durağan tek kare çizer (sonsuz kare döngüsü ekran görüntüsünü bekletmesin)
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        // Seçilebilen arka planlar düz ve hava durumu (29 Aralık 2026); eski seçimler düze döner
        Prefs.saveFsBg("stars")
        org.junit.Assert.assertEquals(FullscreenBackground.PLAIN, FullscreenBackground.current)
        Prefs.saveProvince("istanbul")
        Prefs.saveFsBg("weather")
        seedWeather(61)
        shot("tr-tam-ekran-hava-yagmur") { FullscreenClock {} }
        Prefs.saveFsBg("plain")
    }
    @Test fun appearance() {
        Prefs.saveClockFont("serif")
        // Tipine göre ayarlar (29 Aralık 2026): analogda kadranlar, dijitalde yazı tipi, çevirmelide kart ayarları
        Prefs.saveClockModel(ClockModel.CLASSIC.ordinal)
        page("tr-saat-gorunumu", "Saat görünümü") { AppearanceScreen() }
        Prefs.saveClockModel(ClockModel.DIGITAL.ordinal)
        page("tr-saat-gorunumu-dijital", "Saat görünümü", qualifiers = "tr-h1200dp") { AppearanceScreen() }
        Prefs.saveClockModel(ClockModel.FLIP.ordinal)
        page("tr-saat-gorunumu-cevirmeli", "Saat görünümü") { AppearanceScreen() }
        Prefs.saveClockModel(ClockModel.CLASSIC.ordinal)
        Prefs.saveClockFont("rounded")
        // Görünümün Daha fazla sayfası: yatayda saatin yanı, arka planda hava (tek satır), yüzen saat
        page("tr-yuzen-saat", "Yüzen saat") { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { FloatingClockCard() } }
        // Saat ekranının Daha fazla penceresi: kareler ve kilit ekranındaki saat anahtarı
        shot("tr-saat-daha-fazla") { MoreTilesContent(clockMoreTiles {}) }
        // Büyük yazı tipinde kare yazıları sığar (31 Aralık 2026)
        RuntimeEnvironment.setFontScale(1.6f)
        shot("tr-saat-daha-fazla-buyuk-yazi") { MoreTilesContent(clockMoreTiles {}) }
        RuntimeEnvironment.setFontScale(1f)
        page("tr-duzenle", "Saat ekranını düzenle", qualifiers = "tr-h1300dp") { HomeItemsEditor() }
        // Yatayda saatin yanında: Fotoğraflar seçilince fotoğraf seçimi
        FsDuo.save("photo")
        page("tr-yatayda-yaninda", "Yatayda saatin yanında") {
            androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
                FsDuoCard(); PhotoSlidesContent()
            }
        }
        FsDuo.save("off")
    }
    @Test fun moon() {
        Prefs.saveProvince("istanbul")
        page("tr-ay-takvimi", "Ay takvimi ve tutulmalar") { MoonScreen() }
    }
    /** Gece gökyüzü (#155–#157), Güneş yolu (#158), çocuklar için Ay (#160) */
    /** Üretken zeminler (2. analiz #23) */
    @Test fun generativeBackgrounds() {
        RuntimeEnvironment.setQualifiers("+tr")
        for (b in listOf(FullscreenBackground.TOPO, FullscreenBackground.DOTS, FullscreenBackground.GRAIN, FullscreenBackground.LIQUID)) {
            shot("tr-zemin-${b.id}") { AnimatedBackground(b, androidx.compose.ui.Modifier.fillMaxSize()) }
        }
    }

    /** Dijital rakam görünümleri (2. analiz #9) */
    @Test fun digitalStyles() {
        RuntimeEnvironment.setQualifiers("+tr")
        shot("tr-dijital-gorunumler") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)) {
                for (st in listOf("led", "lcd", "matrix", "roll")) StyledDigits("12:34:56", st, 64.dp, 380.dp, Theme.c.ink)
                VerticalDigits("12", "34", "56", 160.dp, Theme.c.ink, null)
            }
        }
    }

    @Test fun worldExtras() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.saveProvince("istanbul")
        val now = java.time.Instant.parse("2026-11-04T09:30:00Z")
        val list = WorldEntry.list()
        WorldWeather.seed(list.associate { it.key to WorldWeather.Entry(18.0, 2, true) })
        val c = RuntimeEnvironment.getApplication()
        widget("widget-dunya-8", 340, 300, World8Widget().views(c, 21))
        widget("widget-saat-cakismasi", 360, 220, OverlapWidget().views(c, 22))
        widget("widget-dunya-haritasi", 360, 190, WorldMapWidget().views(c, 23))
        TimerItem.save(listOf(TimerItem(name = "Çay", total = 300_000L, end = System.currentTimeMillis() + 240_000L)))
        widget("widget-zamanlayicilar", 340, 170, TimersWidget().views(c, 24))
        TimerItem.save(emptyList())
    }

    @Test fun sky() {
        Prefs.saveProvince("istanbul")
        page("tr-gece-gokyuzu", "Gece gökyüzü") { SkyScreen() }
        page("tr-gunes-yolu", "Güneş yolu") { SunPathScreen() }
        shot("tr-cocuklar-ay") { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { KidsMoonCard() } }
    }
    /** İstanbul için örnek bulut tahmini (saatlik, 7 gün): günlere göre farklı sonuçlar çıksın diye değişen alçak bulut */
    private fun seedPhotoSky() {
        val place = AppPlace.current()
        val start = place.today().atStartOfDay(place.zone).toInstant().toEpochMilli()
        val lowAm = listOf(10.0, 55.0, 80.0, 5.0, 30.0, 65.0, 20.0)
        val lowPm = listOf(15.0, 5.0, 45.0, 90.0, 0.0, 25.0, 50.0)
        val samples = (0 until 7 * 24).map { h ->
            val d = h / 24
            val pm = h % 24 >= 12
            tr.bumba.time.core.PhotoLight.Sample(start + h * 3_600_000L, if (pm) lowPm[d] else lowAm[d],
                if (d == 4) 0.0 else 45.0, if (d % 2 == 0) 60.0 else 10.0, if (d == 5 && pm) 1.2 else 0.0)
        }
        PhotoSky.seed(place.lat, place.lon, samples)
    }

    /** Fotoğraf ışığı (9 Kasım 2026): örnek bulut tahminiyle bütün sayfa (uzun ekran), Arapça koyu ve "Nasıl çalışır?" */
    @Test fun photoLight() {
        Prefs.saveProvince("istanbul")
        PhotoPrefs.used = true
        seedPhotoSky()
        shot("tr-fotograf-isigi", "tr-h2000dp") { SubBar(L("photoApp.title"), onBack = {}); PhotoLightScreen() }
        shot("ar-fotograf-isigi-koyu", "ar-h2000dp", dark = true) { SubBar(L("photoApp.title"), onBack = {}); PhotoLightScreen() }
        shot("en-fotograf-isigi-nasil", "en") { HowItWorksContent(photoHowSections()) }
        // Kutup bölgesi: Tromsø 21 Aralık kutup gecesi; altın saat başlıyor ama bitmiyor ("10:29 – —")
        val p = PhotoDay(java.time.LocalDate.of(2026, 12, 21), AppPlace("tromso", "Tromsø", 69.65, 18.96, java.time.ZoneId.of("Europe/Oslo")))
        assertEquals(-1, p.day.polar)
        assertTrue(p.span(p.day.light.goldenAm).endsWith(" – —"))
        PhotoPrefs.used = false
    }

    /** Panchang ve Rahu Kaal (10 Kasım 2026, Hindistan araştırması #9): dünya yeri (Mumbai) seçili, Hintçe */
    /** Kâbe canlı (28 Kasım 2026): oynatıcı dokunmadan yüklenmez; hutbe bağlantısı dile göre */
    @Test fun kaaba() {
        Kaaba.allowed = false
        shot("tr-kabe-canli", "tr-h1400dp") { KaabaScreen {} }
        shot("ar-kabe-canli-koyu", "ar-h1400dp", dark = true) { KaabaScreen {} }
        assertEquals("tr", Kaaba.main("az").id)
        assertEquals("ar", Kaaba.main("ur").id)
        assertEquals("en", Kaaba.main("bn").id)
        assertTrue(!Kaaba.allowed)
    }

    /** Kıble (Robolectric'te pusula sensörü yok: kuzey yukarıda sabit kadran) ve örnek verili yakındaki camiler */
    /** Android TV (#95): televizyon ekranı (yatay, 1080p oranı) */
    @Test fun tv() {
        Prefs.saveProvince("istanbul")
        shot("tr-tv", "tr-w960dp-h540dp-land", dark = true) { TvClock() }
        RuntimeEnvironment.setQualifiers("w412dp-h915dp-port")
    }

    @Test fun qibla() {
        Prefs.saveProvince("istanbul")
        shot("tr-kible") { QiblaScreen {} }
        shot("ar-kible-koyu", "ar", dark = true) { QiblaScreen {} }
        val p = AppPlace.current()
        NearbyMosques.seed(p.lat, p.lon, listOf(
            Mosque("Süleymaniye Camii", 41.0162, 28.9640, 0.0),
            Mosque("Yeni Cami", 41.0171, 28.9706, 0.0),
            Mosque("Rüstem Paşa Camii", 41.0176, 28.9688, 0.0),
            Mosque("Sultanahmet Camii", 41.0054, 28.9768, 0.0),
        ))
        QiblaPrefs.toggle(Mosque("Süleymaniye Camii", 41.0162, 28.9640, 0.0))
        shot("tr-yakindaki-camiler") { NearbyMosquesScreen {} }
        QiblaPrefs.saveStyle("gold")
        QiblaPrefs.saveStyle("classic")
        // Büyük daire: İstanbul'dan Kâbe'ye çizgi başta İstanbul'da, sonda Kâbe'de; kesit 2:1
        val route = QiblaPrefs.route(41.0, 29.0)
        assertEquals(41.0, route.first().first, 1e-6)
        assertEquals(QiblaPrefs.KAABA_LON, route.last().second, 1e-6)
        val fr = QiblaPrefs.frame(route)
        assertTrue(fr.third in 30.0..90.0)
        // Samoa: yol tarih değiştirme çizgisini geçiyorsa tüm dünya gösterilir, sınır dışına çıkılmaz
        val f2 = QiblaPrefs.frame(QiblaPrefs.route(-13.8, -171.8))
        assertTrue(f2.first >= -180.0 && f2.first + f2.third <= 180.0)
    }
    /** İbadet: Kur'an (liste, Fatiha, Arapça koyu), dualar, zikirmatik, namaz/oruç takibi, zekât */
    @Test fun worship() {
        Quran.bookmark = 18 to 10
        shot("tr-kuran") { QuranScreen {} }
        shot("tr-kuran-fatiha") { SuraScreen(1, 1) {} }
        shot("en-kuran-yasin", "en") { SuraScreen(36, 1) {} }
        shot("ar-kuran-koyu", "ar", dark = true) { SuraScreen(112, 1) {} }
        Quran.bookmark = null
        shot("tr-dualar") { DuasScreen {} }
        Prefs.store.edit().putString("zikir.kind", "subhanallah").putInt("zikir.target", 33).putBoolean("zikir.tesbihat", true)
            .putInt("zikir.count", 41).putInt("zikir.total", 1250).commit()
        shot("tr-zikirmatik") { ZikirScreen {} }
        Tracker.clear()
        val today = LocalDate.now()
        Tracker.setDayMask(today, 0b00111)
        for (i in 1..6) Tracker.setDayMask(today.minusDays(i.toLong()), 0b11111)
        Tracker.setKaza("fajr", 12); Tracker.setKaza("isha", 4); Tracker.setKaza("fast", 3)
        shot("tr-namaz-takibi") { TrackerScreen {} }
        Tracker.clear()
        Zakat.save(mapOf("cash" to 400_000.0, "goldGrams" to 20.0, "goldPrice" to 4_000.0, "debt" to 30_000.0))
        shot("tr-zekat") { ZakatScreen {} }
        Zakat.save(emptyMap())
    }
    /** 2. analiz 1. dalga D: dini günler, tebrik kartı, ibadet istatistiği, tesbih görünümü, hatim, Kur'an zemini, 24 saat kadranı */
    @Test fun worshipExtras() {
        shot("tr-dini-gunler") { ReligiousDaysScreen {} }
        shot("tr-tebrik") { GreetingScreen {} }
        // Kutlama kartları (10 Kasım 2026): yalnız nötr vesileler; sözde dua ya da "dualarımla" kapanışı yok
        shot("en-kutlama-karti", "en") { GreetingScreen(neutral = true) {} }
        for (occ in Greetings.NEUTRAL) for (seed in 0L..200L) {
            val m = Greetings.message(occ, seed)
            assertTrue(m, (1..10).none { m.contains(L("greet.bless.$it")) } && !m.contains(L("greet.close.2")))
        }
        // Her vesilenin her deseni (4 Kasım 2026): kartın kendisi, söz sabit tohumla
        val day = LocalDate.of(2026, 3, 20)
        java.io.File(dir).mkdirs()
        for ((occ, pats) in Greetings.PATTERNS) for ((i, pat) in pats.withIndex()) {
            val bmp = Greetings.render(occ, Greetings.STYLES[i % 3], pat, Greetings.message(occ, 12345L + i), day, 540)
            java.io.FileOutputStream("$dir/kart-$occ-$pat.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        Tracker.clear()
        val today = LocalDate.now()
        val masks = listOf(0b11111, 0b01111, 0b10111, 0b11111, 0b00011, 0b11101, 0)
        for (i in 0..200) Tracker.setDayMask(today.minusDays(i.toLong()), masks[i % masks.size])
        for (i in 1..10) { TrackX.recordWhen(today.minusDays(i.toLong()), 0, 10 + i); TrackX.recordWhen(today.minusDays(i.toLong()), 1, 30 + i * 2) }
        for (k in Tracker.KAZA) Tracker.setKaza(k, 900)
        Tracker.setKaza("fast.illness", 2); Tracker.setKaza("fast.travel", 1)
        repeat(60) { TrackX.logKazaPrayed(today.minusDays((it % 20).toLong())) }
        shot("tr-ibadet-istatistik") { TrackerScreen {} }
        Tracker.clear()
        Prefs.store.edit().putBoolean("zikir.beads", true).putBoolean("zikir.tesbihat", false).putString("zikir.kind", "elhamdulillah")
            .putInt("zikir.target", 33).putInt("zikir.count", 21).commit()
        shot("tr-zikir-tesbih") { ZikirScreen {} }
        Prefs.store.edit().remove("zikir.beads").remove("zikir.count").commit()
        Quran.bookmark = 36 to 1
        Prefs.store.edit().putString("quran.theme", "sepia").putInt("quran.goal", 20)
            .putString("quran.hatim", org.json.JSONObject().put("s", today.minusDays(40).toString()).put("i", 0).put("n", 2).toString()).commit()
        shot("tr-kuran-hatim") { QuranScreen {} }
        Quran.bookmark = null
        Prefs.store.edit().remove("quran.theme").remove("quran.goal").remove("quran.hatim").commit()
        Prefs.store.edit().putString("prayer.visual", "dial").putBoolean("prayer.words", true).commit()
        shot("tr-vakitler-kadran") { PrayerScreen() }
        Prefs.store.edit().remove("prayer.visual").remove("prayer.words").commit()
    }
    /** İki tonlu simgeler (8 Kasım 2026): Vakitler'in altındaki dört ibadet karesi uzun ekranda */
    @Test fun worshipTiles() {
        shot("tr-vakitler-ibadet", "tr-h2400dp") { PrayerScreen() }
        shot("tr-vakitler-ibadet-koyu", "tr-h2400dp", dark = true) { PrayerScreen() }
        shot("tr-vakitler-daha-fazla") { PrayerMore(AppPlace.current(), null, {}) {} }
    }
    @Test fun prayerExtras() {
        Prefs.store.edit().putString(PrayerMethod.METHOD, "mwl").putBoolean(PrayerMethod.HANAFI, true)
            .putInt(PrayerSilent.MINUTES, 30).commit()
        shot("tr-hesap-yontemi") { PrayerMethodScreen {} }
        shot("tr-vakit-bildirimleri") { NotificationSettingsScreen({}) }
        shot("tr-vakit-bildirimleri-tam", "tr-h2600dp") { NotificationSettingsScreen({}) }
        Prefs.store.edit().remove(PrayerMethod.METHOD).remove(PrayerMethod.HANAFI).remove(PrayerSilent.MINUTES).commit()
        shot("tr-vakitler-yay") { PrayerScreen() }
    }
    @Test fun content() {
        shot("tr-esma") { EsmaScreen {} }
        shot("ar-esma", "ar") { EsmaScreen {} }
        shot("ur-esma", "ur") { EsmaScreen {} }
        // Urduca koyu temada okunurluk (26 Aralık 2026, Ramazan rakip analizi: rakiplerde koyu temada okunmayan Urduca şikâyeti)
        shot("ur-dualar-koyu", "ur", dark = true) { DuasScreen {} }
        shot("ur-esma-koyu", "ur", dark = true) { EsmaScreen {} }
        shot("id-esma", "in") { EsmaScreen {} }
        shot("ru-hadis", "ru") { HadithScreen {} }
        shot("fa-namaz-rehberi", "fa") { PrayerGuideScreen({}) {} }
        shot("ja-esma", "ja") { EsmaScreen {} }
        shot("th-esma", "th") { EsmaScreen {} }
        shot("zh-hadis", "zh") { HadithScreen {} }
        shot("ko-namaz-rehberi", "ko") { PrayerGuideScreen({}) {} }
        shot("fil-hadis", "b+fil") { HadithScreen {} }
        shot("hi-esma", "hi") { EsmaScreen {} }
        shot("bn-esma", "bn") { EsmaScreen {} }
        shot("bn-dualar", "bn") { DuasScreen {} }
        shot("ms-esma", "ms") { EsmaScreen {} }
        shot("uz-esma", "uz") { EsmaScreen {} }
        shot("kk-esma", "kk") { EsmaScreen {} }
        shot("kk-dualar", "kk") { DuasScreen {} }
        shot("es-hadis", "es") { HadithScreen {} }
        shot("pt-namaz-rehberi", "pt") { PrayerGuideScreen({}) {} }
        shot("tr-hadis") { HadithScreen {} }
        shot("en-hadis-koyu", "en", dark = true) { HadithScreen {} }
        shot("tr-namaz-rehberi") { PrayerGuideScreen({}) {} }
        shot("tr-namaz-rehberi-tam", "tr-h4200dp") { PrayerGuideScreen({}) {} }
        // Resimli rehber (2. analiz #68): bütün duruşlar, erkek ve kadın
        shot("tr-namaz-rehberi-cizimler") {
            androidx.compose.foundation.layout.Column(Modifier.padding(8.dp)) {
                for (female in listOf(false, true)) androidx.compose.foundation.layout.Row {
                    for (id in listOf("stand", "takbir", "fold", "ruku", "sajda", "sit", "salam"))
                        GuideFigure(id, female, Theme.c.ink, Theme.c.accent, Modifier.size(56.dp))
                }
            }
        }
    }
    @Test fun morning() {
        seedWeather()
        shot("tr-gunaydin") { MorningCard {} }
        // Müziği aç (soru 27): alarmın bağlantısı varsa günaydın kartının başında
        shot("tr-gunaydin-muzik") { MorningCard("https://open.spotify.com/playlist/37i9dQZF1DX0XUsuxWHRQd") {} }
        org.junit.Assert.assertEquals("https://radyo.example.org/canli", MusicLink.normalize(" radyo.example.org/canli "))
        org.junit.Assert.assertEquals("spotify:playlist:1", MusicLink.normalize("spotify:playlist:1"))
        org.junit.Assert.assertNull(MusicLink.normalize("radyo dinle"))
        org.junit.Assert.assertEquals("", MusicLink.normalize("  "))
        org.junit.Assert.assertEquals("https://youtu.be/x", AlarmItem.fromJson(AlarmItem(hour = 7, minute = 0, link = "https://youtu.be/x").toJson()).link)
    }
    @Test fun journalAndPlanner() {
        // Toplantı planlayıcı: Londra, New York, Tokyo
        Prefs.store.edit().putString("meet.cities", "london,new-york,tokyo").putBoolean("meet.exchanges", true).putString("meet.h12", "new-york").commit()
        shot("tr-toplanti-planlayici") { MeetingPlannerScreen() }
        Prefs.store.edit().remove("meet.cities").remove("meet.exchanges").remove("meet.h12").commit()
    }
    /** Sahibin ekran görüntülerinden (2. analiz #6, #77, #78, #81) */
    /** Ders çalışma sayacı (2. analiz #84): LED süre ve soru sayacı, istatistik */
    @Test fun dials() {
        Prefs.store.edit().putBoolean(DialFace.SEEN_KEY, false).commit()
        val t = java.time.ZonedDateTime.of(2026, 11, 3, 10, 9, 36, 0, java.time.ZoneId.of("Europe/Istanbul"))
        shot("tr-kadranlar", "tr-h2400dp") { DialGalleryScreen() }
        shot("tr-widget-galerisi", "tr-h2400dp") { WidgetGalleryScreen() }
        shot("tr-kadranlar-koyu", dark = true) { DialGalleryScreen() }
        listOf(DialFace.CHRONO to DialColor.AUTO, DialFace.RADAR to DialColor.AUTO, DialFace.MARBLE to DialColor.BLUE, DialFace.ROMAN to DialColor.GOLD)
            .forEach { (f, c) -> shot("kadran-${f.id}") { AnalogClock(t, Modifier.padding(24.dp), face = f, dialColor = c, tap = false) } }
        // 4 Kasım 2026'da eklenen 12 kadran, üçer üçer
        listOf(DialFace.EASTERN, DialFace.PILOT, DialFace.BAUHAUS, DialFace.SUNBURST, DialFace.VINTAGE, DialFace.DIVER,
            DialFace.RAINBOW, DialFace.NEON, DialFace.WOOD, DialFace.IZNIK, DialFace.GEOMETRIC, DialFace.SECTOR).chunked(3).forEachIndexed { i, row ->
            shot("kadranlar-yeni-${i + 1}") {
                Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (f in row) AnalogClock(t, Modifier.weight(1f), face = f, tap = false)
                }
            }
        }
    }

    /** Satranç saati (sitedeki araçlardan uygulamada kalan tek araç) */
    @Test fun siteTools() {
        RuntimeEnvironment.setQualifiers("+tr")
        page("tr-satranc", L("chess.h1")) { ChessClockScreen() }
    }

    @Test fun tawaf() {
        shot("tr-tavaf") { Column(Modifier.padding(16.dp)) { TawafView() } }
        shot("tr-tavaf-koyu", dark = true) { Column(Modifier.padding(16.dp)) { TawafView() } }
    }

    @Test fun ownerScreens() {
        shot("tr-destek") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { FontScaleCard(); SupportCard {} }
        }
        shot("tr-uye-ol-lisanslar") { Column(Modifier.padding(16.dp)) { LegalLinks() } }
        shot("tr-hata-bildir") { FeedbackScreen() }
        shot("tr-atmosfer", atmo = "lavender") { ColorScreen() }
        shot("tr-atmosfer-koyu", atmo = "ocean", dark = true) { SettingsScreen({}) }
        shot("tr-yazi-boyutu-130", fontScale = 130) { SettingsScreen({}) }
        shot("ar-atmosfer-gun-batimi", qualifiers = "ar", atmo = "sunset") { PrayerScreen() }
        page("tr-dil", "Dil") { LanguageScreen() }
        // Tanıtım (24 Aralık 2026, patronun isteği): 0 söz, 1 bilgi (bildirim + konum), 2 hava, 3 vakitler (yalnız Vakitler'i
        // başta soran dillerde); tek düğme
        shot("tr-kurulum-soz") { OnboardingScreen(0) {} }
        shot("en-kurulum-soz", qualifiers = "en") { OnboardingScreen(0) {} }
        shot("ar-kurulum-soz", qualifiers = "ar", dark = true) { OnboardingScreen(0) {} }
        val before = Features.enabled
        Features.save(setOf(Tab.TOOLS))
        shot("tr-kurulum-bilgi") { OnboardingScreen(1) {} }
        shot("tr-kurulum-hava") { OnboardingScreen(2) {} }
        shot("tr-kurulum-vakit") { OnboardingScreen(3) {} }
        shot("ar-kurulum-vakit", qualifiers = "ar") { OnboardingScreen(3) {} }
        shot("en-kurulum-bilgi", qualifiers = "en") { OnboardingScreen(1) {} }
        shot("en-kurulum-hava", qualifiers = "en") { OnboardingScreen(2) {} }
        // Ayarlar › İzinler
        // Kısa telefon (en sonda: ekran niteleyicisi sonraki görüntülere geçmesin)
        shot("tr-kurulum-soz-kisa", qualifiers = "tr-w360dp-h640dp") { OnboardingScreen(0) {} }
        Features.save(before)
        Onboarding.finish()
    }

    /** Ayarlar › Hesap (üyelik aşama 1): girişsiz ve sahte sunucuyla girişli hâl */
    @Test fun account() {
        Account.resetForTest()
        Account.init(RuntimeEnvironment.getApplication())
        kotlinx.coroutines.runBlocking { Account.signOut() }
        page("tr-hesap", "Hesap") { AccountScreen {} }
        shot("tr-profil-girissiz") { ProfileTab {} }
        page("tr-ayarlar-sayfasi", "Ayarlar") { SettingsScreen({}) }
        page("ar-hesap", "الحساب", qualifiers = "ar") { AccountScreen {} }
        // Giriş ve oturum yenileme aynı kullanıcıyı döner (ekran açılınca refresh çağrılır)
        val user = org.json.JSONObject().put("id", "u1").put("email", "ayse@example.com").put("name", "").put("lang", "tr")
        var choice = false
        val session = """[{"token":"t","client":"android","createdAt":"2026-11-12T09:00:00Z","updatedAt":"2026-11-12T10:00:00Z"},{"token":"w","client":null,"createdAt":"2026-11-10T08:00:00Z","updatedAt":"2026-11-11T19:30:00Z"}]"""
        Account.transport = { _, p, _, _ ->
            when (p) {
                "/v1/hesap" -> Account.Resp(200, """{"eposta":"ayse@example.com","uyeNo":10458,"uyelikTarihi":"2026-11-12T09:00:00Z","kutlama":true,"profil":{"ad":"Ayşe","ulke":"TR","telefon":{"ulkeKodu":"+90","numara":"5321234567"},"gorunurluk":{"acik":true,"alanlar":["ad"]},"sosyal":[{"platform":"instagram","deger":"aysee"}]}}""", null)
                "/api/auth/list-sessions" -> Account.Resp(200, session, null)
                "/v1/uyelik/urunler" -> Account.Resp(200, """{"urunler":[{"site":"saat-tarih","ad":"Saat Tarih","acik":true,"kendisi":true},{"site":"gander","ad":"Gander","acik":false,"kendisi":false}]}""", null)
                "/v1/uyelik/durum" -> Account.Resp(200, if (choice) """{"birlesti":true,"uyeNo":10005,"sifreSecimi":[{"site":"saat-tarih","ad":"Saat Tarih"},{"site":"gander","ad":"Gander"}]}""" else """{"birlesti":false,"sifreSecimi":[]}""", null)
                "/v1/kayitlar" -> Account.Resp(200, """{"kayitlar":{},"simdi":1}""", null)
                "/v1/rozetler" -> Account.Resp(200, """{"rozetler":[{"id":"renk","gun":"2026-11-01"}]}""", null)
                else -> Account.Resp(200, org.json.JSONObject().put("token", "t").put("user", user).toString(), null)
            }
        }
        kotlinx.coroutines.runBlocking { Account.signIn("ayse@example.com", "guclu-sifre-1") }
        page("tr-hesap-girisli", "Hesap ayarları") { AccountScreen {} }
        page("tr-ayarlar-hesap", "Ayarlar") { SettingsScreen({}) }
        // Profilim ve ayarlar ızgarası girişliyken (Gruplar ve Profilim kareleri yalnız girişliyken görünür)
        val hesap = kotlinx.coroutines.runBlocking { Account.load() }.data
        shot("tr-profil-girisli") { ProfileTab(hesap) {} }
        kotlinx.coroutines.runBlocking { AccountSync.sync() }
        page("tr-rozetler-girisli", "Rozetler") { BadgesScreen() }
        // Ayrı hesaplar birleşti: şifre seçimi yapılana kadar yalnız seçim ve çıkış
        choice = true
        page("tr-hesap-sifre-secimi", "Hesap") { AccountScreen {} }
        page("ar-hesap-sifre-secimi", "الحساب", qualifiers = "ar") { AccountScreen {} }
        Account.resetForTest()
    }

    /** Gruplar (üyelik aşama 2d): sahte sunucuyla liste ve altı türün ayrıntısı, kurma, hava bildirimi kartı */
    @Test fun groups() {
        val user = org.json.JSONObject().put("id", "u1").put("email", "ayse@example.com").put("name", "").put("lang", "tr")
        val now = System.currentTimeMillis()
        val base = """"kod":"K7MPQ2RT","sahip":true,"adGizli":false,"enCok":30"""
        fun ms(extra: List<String>) = "[" + listOf("Ayşe", "Üye 10459", "Mert").mapIndexed { i, n -> """{"id":${i + 1},"ad":"$n","engelli":false,"sen":${i == 0},"sahip":${i == 0}${extra.getOrElse(i) { "" }}}""" }.joinToString(",") + "]"
        val cd = """{"id":"g1abcd","tur":"geri-sayim","ad":"Ailece tatil",$base,"hedef":${now + 12 * 86_400_000L + 3_600_000},"yillik":false,"simge":"🏖️","uyeler":${ms(emptyList())}}"""
        val world = """{"id":"g2abcd","tur":"dunya","ad":"Ekibim",$base,"uyeler":${ms(listOf(""","sehir":"İstanbul","tz":"Europe/Istanbul","mesai":[9,18]""", ""","sehir":"Tokyo","tz":"Asia/Tokyo","mesai":[9,18]""", ""","sehir":"New York","tz":"America/New_York","mesai":null"""))}}"""
        val s0 = (now / 60_000 / 60 + 30) * 60
        val poll = """{"id":"g3abcd","tur":"oylama","ad":"Proje toplantısı",$base,"sure":45,"saatler":[$s0,${s0 + 60},${s0 + 1440}],"kapali":false,"sonuc":[{"uygun":2,"olabilir":1},{"uygun":1,"olabilir":0},{"uygun":0,"olabilir":2}],"enIyi":0,"uyeler":${ms(listOf(""","oy":[2,0,1]""", ""","oy":[2,2,1]""", ""","oy":[1,0,0]"""))}}"""
        val focus = """{"id":"g4abcd","tur":"odak","ad":"Ders çalışma",$base,"oturum":{"bas":${now - 600_000},"dk":25},"uyeler":${ms(listOf(""","katildi":true,"bitti":false""", ""","katildi":true,"bitti":true""", ""","katildi":false,"bitti":false"""))}}"""
        val alarm = """{"id":"g5abcd","tur":"alarm","ad":"Ev",$base,"istekler":[{"id":7,"gelen":true,"kimden":2,"kime":1,"saat":"06:30","gunler":31,"etiket":"Okul","durum":"bekliyor","zaman":"2026-11-15T08:00:00Z"},{"id":8,"gelen":false,"kimden":1,"kime":3,"saat":"07:15","gunler":0,"etiket":null,"durum":"kuruldu","zaman":"2026-11-15T08:00:00Z"}],"uyeler":${ms(emptyList())}}"""
        val watch = """{"id":"g6abcd","tur":"gozlem","ad":"Gökyüzü",$base,"sayilar":{},"benim":[],"uyeler":${ms(emptyList())}}"""
        val list = """{"gruplar":[{"id":"g1abcd","tur":"geri-sayim","ad":"Ailece tatil","sahip":true,"uyeSayisi":3,"hedef":${now + 12 * 86_400_000L},"yillik":false,"simge":"🏖️"},{"id":"g2abcd","tur":"dunya","ad":"Ekibim","sahip":false,"uyeSayisi":3},{"id":"g3abcd","tur":"oylama","ad":"Proje toplantısı","sahip":true,"uyeSayisi":3},{"id":"g4abcd","tur":"odak","ad":"Ders çalışma","sahip":false,"uyeSayisi":3,"oturum":{"bas":${now - 600_000},"dk":25}},{"id":"g5abcd","tur":"alarm","ad":"Ev","sahip":true,"uyeSayisi":3,"bekleyen":1}]}"""
        Account.transport = { _, p, _, _ ->
            when {
                p == "/v1/gruplar" -> Account.Resp(200, list, null)
                p == "/v1/grup/g1abcd" -> Account.Resp(200, cd, null)
                p == "/v1/grup/g2abcd" -> Account.Resp(200, world, null)
                p == "/v1/grup/g3abcd" -> Account.Resp(200, poll, null)
                p == "/v1/grup/g4abcd" -> Account.Resp(200, focus, null)
                p == "/v1/grup/g5abcd" -> Account.Resp(200, alarm, null)
                p == "/v1/grup/g6abcd" -> Account.Resp(200, watch, null)
                p.startsWith("/v1/hava-bildirim") -> Account.Resp(200, """{"sayilar":{"yagmur":4,"bulutlu":1},"dakika":60}""", null)
                p == "/v1/kayitlar" -> Account.Resp(200, """{"kayitlar":{},"simdi":1}""", null)
                p == "/v1/rozetler" -> Account.Resp(200, """{"rozetler":[]}""", null)
                else -> Account.Resp(200, org.json.JSONObject().put("token", "t").put("user", user).toString(), null)
            }
        }
        kotlinx.coroutines.runBlocking { Account.signIn("ayse@example.com", "guclu-sifre-1") }
        shot("tr-gruplar") { GroupsScreen({}) {} }
        shot("tr-grup-geri-sayim") { GroupDetail("g1abcd") {} }
        shot("tr-grup-dunya") { GroupDetail("g2abcd") {} }
        shot("tr-grup-oylama") { GroupDetail("g3abcd") {} }
        shot("tr-grup-odak") { GroupDetail("g4abcd") {} }
        shot("tr-grup-alarm") { GroupDetail("g5abcd") {} }
        shot("tr-grup-gozlem") { GroupDetail("g6abcd") {} }
        shot("en-grup-oylama", qualifiers = "en", dark = true) { GroupDetail("g3abcd") {} }
        shot("tr-grup-kur") { GroupCreate({}) {} }
        shot("tr-hava-bildirimi") { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { WeatherReportCard(41.0, 29.0) } }
        Account.resetForTest()
    }

    /** Halkalar (üyelik aşama 2b): sahte sunucuyla liste, zikir ve hatim ayrıntısı, kurma (açık rıza) */
    @Test fun circles() {
        val user = org.json.JSONObject().put("id", "u1").put("email", "ayse@example.com").put("name", "").put("lang", "tr")
        val uyeler = """[{"id":1,"ad":"Ayşe","engelli":false,"sen":true,"sahip":true,"sayi":340},{"id":2,"ad":"Üye 10459","engelli":false,"sen":false,"sahip":false,"sayi":125},{"id":3,"ad":null,"engelli":true,"sen":false,"sahip":false,"sayi":60}]"""
        val zikir = """{"id":"z1abc","tur":"zikir","ad":"Cuma salavatı","adGizli":false,"kod":"K7MPQ2RT","sahip":true,"bitis":null,"zikir":"salavat","hedef":1000,"toplam":525,"uyeler":$uyeler,"enCok":30}"""
        val cuz = (1..30).joinToString(",") { n -> when { n <= 9 -> """{"cuz":$n,"durum":"bitti","uye":2,"sen":false,"eski":null}"""; n == 10 -> """{"cuz":10,"durum":"alindi","uye":1,"sen":true,"eski":null}"""; n in 11..13 -> """{"cuz":$n,"durum":"alindi","uye":2,"sen":false,"eski":null}"""; else -> """{"cuz":$n,"durum":"bos"}""" } }
        val hatim = """{"id":"h1abc","tur":"hatim","ad":"Aile hatmi","adGizli":false,"kod":"P3XW9ZQA","sahip":false,"bitis":null,"hatim":{"tur":2,"biten":1},"cuzler":[$cuz],"uyeler":$uyeler,"enCok":30}"""
        val list = """{"riza":true,"halkalar":[{"id":"z1abc","tur":"zikir","ad":"Cuma salavatı","sahip":true,"uyeSayisi":3,"zikir":"salavat","hedef":1000,"toplam":525},{"id":"h1abc","tur":"hatim","ad":"Aile hatmi","sahip":false,"uyeSayisi":3,"hatim":{"tur":2,"biten":1,"bitenCuz":9}}]}"""
        Account.transport = { _, p, _, _ ->
            when (p) {
                "/v1/halkalar" -> Account.Resp(200, list, null)
                "/v1/halka/z1abc" -> Account.Resp(200, zikir, null)
                "/v1/halka/h1abc" -> Account.Resp(200, hatim, null)
                "/v1/kayitlar" -> Account.Resp(200, """{"kayitlar":{},"simdi":1}""", null)
                "/v1/rozetler" -> Account.Resp(200, """{"rozetler":[]}""", null)
                else -> Account.Resp(200, org.json.JSONObject().put("token", "t").put("user", user).toString(), null)
            }
        }
        kotlinx.coroutines.runBlocking { Account.signIn("ayse@example.com", "guclu-sifre-1") }
        shot("tr-halkalar") { CirclesScreen({}) {} }
        shot("tr-halka-zikir") { CircleDetail("z1abc") {} }
        shot("tr-halka-hatim") { CircleDetail("h1abc") {} }
        shot("ar-halka-hatim", qualifiers = "ar", dark = true) { CircleDetail("h1abc") {} }
        shot("tr-halka-kur") { CircleCreate(false, {}) {} }
        Account.resetForTest()
        shot("tr-halkalar-giris") { CirclesScreen({}) {} }
        // Demo vitrini (Demo.kt): hesapsız örnek halka ve gruplar
        shot("tr-hesap-demo") { AccountScreen {} }
        Demo.start(RuntimeEnvironment.getApplication())
        shot("tr-demo-halkalar") { CirclesScreen({}) {} }
        shot("tr-demo-halka-hatim") { CircleDetail("demo-hatim") {} }
        shot("tr-demo-gruplar") { GroupsScreen({}) {} }
        shot("en-demo-grup-dunya", qualifiers = "en") { GroupDetail("demo-g2") {} }
        shot("tr-demo-grup-oylama") { GroupDetail("demo-g3") {} }
        Demo.stop()
    }

    @Test fun badges() {
        // Örnek ilerleme: birkaç rozet kazanılmış, 2 gün seri
        BadgeStore.deleteAll()
        listOf(Badge.RENK, Badge.SANIYE, Badge.TAKVIM, Badge.KRONOMETRE).forEach { BadgeStore.hit(it) }
        BadgeStore.appOpened(LocalDate.now().minusDays(1)); BadgeStore.appOpened()
        page("tr-rozetler", "Rozetler") { BadgesScreen() }
        page("tr-rozetler-koyu", "Rozetler", dark = true) { BadgesScreen() }
        BadgeStore.deleteAll()
    }

    /** Widget'lar: RemoteViews gerçek görünüme uygulanıp çizilir (dp → px: xxhdpi = 3) */
    private fun widget(name: String, w: Int, h: Int, views: android.widget.RemoteViews) {
        val c = RuntimeEnvironment.getApplication()
        val host = FrameLayout(c)
        val v: View = views.apply(c, host)
        host.addView(v, ViewGroup.LayoutParams(w * 3, h * 3))
        host.measure(View.MeasureSpec.makeMeasureSpec(w * 3, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h * 3, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w * 3, h * 3)
        // Activity'siz görünüm: doğrudan bitmap'e çizilir (gri zemin ana ekran gibi)
        val b = android.graphics.Bitmap.createBitmap(w * 3 + 60, h * 3 + 60, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(b)
        cv.drawColor(0xFF6E7781.toInt())
        cv.translate(30f, 30f)
        host.draw(cv)
        java.io.File(dir).mkdirs()
        java.io.FileOutputStream("$dir/$name.png").use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun widgets() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.saveProvince("istanbul")
        val c = RuntimeEnvironment.getApplication()
        widget("widget-siradaki", 170, 170, NextPrayerWidget().views(c, 1))
        widget("widget-bugun", 360, 170, TodayPrayersWidget().views(c, 2))
        widget("widget-analog", 170, 170, AnalogClockWidget().views(c, 3))
        widget("widget-dijital", 170, 80, DigitalClockWidget().views(c, 4))
        widget("widget-saat-tarih", 170, 170, ClockDateWidget().views(c, 5))
        widget("widget-ay", 170, 170, MoonWidget().views(c, 6))
        widget("widget-ay-takvimi", 340, 170, MoonCalWidget().views(c, 6))
        widget("widget-hicri", 170, 170, HijriWidget().views(c, 7))
        widget("widget-saniyeli", 170, 170, SecondsClockWidget().views(c, 7))
        widget("widget-dunya", 360, 170, WorldClockWidget().views(c, 8))
        widget("widget-geri-sayim", 170, 170, CountdownWidget().views(c, 9))
        // Görünüm (2. analiz #17) ve iki saat (#12)
        Prefs.store.edit().putString("widget.style.12", "ocean").putBoolean("widget.frame.12", true)
            .putString("widget.style.13", "paper").putString("widget.city.13", "tokyo").commit()
        widget("widget-dijital-okyanus", 170, 80, DigitalClockWidget().views(c, 12))
        widget("widget-iki-saat", 260, 170, DualClockWidget().views(c, 13))
        // Şeffaf ve yarı saydam (2. analiz #76): gri zemin ana ekran duvar kâğıdı yerine
        Prefs.store.edit().putString("widget.style.14", "clear").putString("widget.style.15", "glass").putBoolean("widget.frame.15", true).commit()
        widget("widget-analog-seffaf", 170, 170, AnalogClockWidget().views(c, 14))
        widget("widget-saat-tarih-yari-saydam", 170, 170, ClockDateWidget().views(c, 15))
        // Dokunulabilen widget'lar: zikirmatik (uygulamadaki sayaç) ve kronometre (durmuş, 2:05)
        Prefs.store.edit().putInt("zikir.count", 21).putInt("zikir.target", 33).putLong("sw.start", 0L).putLong("sw.acc", 125_000L).commit()
        widget("widget-zikir", 170, 170, ZikirWidget().views(c, 10))
        widget("widget-kronometre", 170, 170, StopwatchToolWidget().views(c, 11))
        ToolActions.zikirTap(c)
        assertEquals(22, Prefs.store.getInt("zikir.count", 0))
        ToolActions.swToggle(c)
        assertTrue(ToolActions.swRunning())
        ToolActions.swReset(c)
        assertEquals(0L, ToolActions.swElapsed())
        Prefs.store.edit().remove("zikir.count").remove("zikir.target").commit()
    }

    /** 2. analiz K-4: yıl ilerlemesi, yazıyla tarih, gün doğumu, günün içeriği (dokununca tür değişir), takvim, hava,
     *  fotoğraf; Material You görünümü ve vakit widget'larındaki ilerleme çubuğu */
    @Test fun widgetsK4() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.saveProvince("istanbul")
        val c = RuntimeEnvironment.getApplication()
        widget("widget-yil", 170, 170, YearWidget().views(c, 31))
        widget("widget-yaziyla", 170, 170, WordsWidget().views(c, 32))
        widget("widget-gunes", 170, 170, SunWidget().views(c, 33))
        widget("widget-gunes-yayi", 320, 150, SunArcWidget().views(c, 41))
        widget("widget-gunun-sozu", 260, 170, DailyWidget().views(c, 34))
        Prefs.store.edit().putString(DailyWidget.key(35), "esma").putString(DailyWidget.key(36), "verse").commit()
        widget("widget-esma", 260, 170, DailyWidget().views(c, 35))
        widget("widget-ayet", 260, 170, DailyWidget().views(c, 36))
        widget("widget-takvim", 260, 170, EventsWidget().views(c, 37))
        seedWeather(current = 61)
        widget("widget-hava", 170, 170, WeatherWidget().views(c, 38))
        // Gün ışığı tonu (doğal tasarım madde 19): uygulamada seçiliyken saat widget'larının zemini Güneş'e göre
        Atmosphere.save(Atmosphere.DAYLIGHT)
        widget("widget-analog-gun-isigi", 170, 170, AnalogClockWidget().views(c, 41))
        widget("widget-saat-tarih-gun-isigi", 170, 170, ClockDateWidget().views(c, 42))
        Atmosphere.save("")
        widget("widget-fotograf", 170, 170, PhotoWidget().views(c, 39))
        Prefs.store.edit().putString("widget.style.40", "you").commit()
        widget("widget-saat-tarih-you", 170, 170, ClockDateWidget().views(c, 40))
        // Dokununca sıradaki tür
        DailyWidget().onReceive(c, android.content.Intent(c, DailyWidget::class.java).setAction(DailyWidget.ACTION_NEXT)
            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, 34))
        assertEquals("verse", DailyWidget.kind(34))
        // Yazıyla sayı (ICU)
        assertEquals("yirmi iki", WordsWidget.spell(22).lowercase())
    }
}
