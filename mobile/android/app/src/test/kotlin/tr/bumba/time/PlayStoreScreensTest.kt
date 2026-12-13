package tr.bumba.time

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Google Play mağaza görselleri için ham ekranlar (8 Aralık 2026, patronun kararı, soru 84): 23 Play dilinin her biri
 * için 7 ekran, App Store'daki sırayla (mobile/ios/scripts/store-screenshots.sh). Yalnız istenince çalışır:
 *   ./gradlew :app:testDebugUnitTest --tests '*PlayStoreScreensTest*' -Pplay.shots
 * Çıktı: app/build/screens/play/<Play dili>/0N-<başlık anahtarı>.png; çerçeve ve başlık
 * `node mobile/ios/scripts/frame-screenshots.mjs --play-shots <ham> <çıktı>` ile (captions.json).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class PlayStoreScreensTest {
    private val dir = (System.getProperty("screens.dir") ?: "build/screens") + "/play"

    /** Play klasörü → (Robolectric dil niteleyicisi, vitrin: m = Vakitler önde, takvim ülkesi; "-" özel günsüz) */
    private val langs = listOf(
        Triple("tr-TR", "tr-rTR", "m:TR"), Triple("ar", "ar-rSA", "m:"), Triple("az-AZ", "az-rAZ", "m:"),
        Triple("fa", "fa-rIR", "m:"), Triple("id", "in-rID", "m:"), Triple("ms", "en-rMY", "m:"), Triple("ms-MY", "en-rMY", "m:"),
        Triple("ur", "ur-rPK", "m:"), Triple("bn-BD", "bn-rBD", "m:"),
        Triple("en-US", "en-rUS", "n:US"), Triple("en-GB", "en-rGB", "n:GB"), Triple("de-DE", "de-rDE", "n:DE"),
        Triple("fr-FR", "fr-rFR", "n:FR"), Triple("ru-RU", "ru-rRU", "n:RU"), Triple("ja-JP", "ja-rJP", "n:JP"),
        Triple("ko-KR", "ko-rKR", "n:-"), Triple("zh-CN", "zh-rCN", "n:CN"), Triple("fil", "b+fil+PH", "n:-"),
        Triple("th", "th-rTH", "n:-"), Triple("es-ES", "es-rES", "n:ES"), Triple("es-419", "es-rMX", "n:-"),
        Triple("pt-BR", "pt-rBR", "n:BR"), Triple("hi-IN", "hi-rIN", "n:-"),
    )
    private val itemsM = "-date,week,-hijri,next,prayers,-upcoming,-world,-weather,-sun,-globe,-battery,-alarm"
    private val itemsN = "-date,week,-hijri,-next,-prayers,-upcoming,world,-weather,sun,-globe,-battery,-alarm"
    private val all = Features.OPTIONAL.toSet()

    private fun prep(q: String, dark: Boolean = false) {
        RuntimeEnvironment.setQualifiers("+$q")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        Onboarding.finish()
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        Prefs.saveAppearance(if (dark) "dark" else "light")
        Prefs.saveAccent("amber")
        Prefs.saveUnits("metric")
        Prefs.saveProvince("istanbul")
        // 12 saat yalnız ABD İngilizcesi, Filipince ve Hintçede (Robolectric'in öntanımı 12 saat)
        Prefs.saveH12(q in listOf("en-rUS", "b+fil+PH", "hi-rIN"))
        Features.save(all)
    }

    private fun tab(out: String, q: String, t: Tab, bar: List<Tab>?, items: String = HomeItem.DEFAULT_RAW) {
        prep(q)
        if (bar != null) Features.saveBar(bar)
        Prefs.saveClockModel(ClockModel.STACK.ordinal)
        HomeItems.raw = items
        captureRoboImage("$out.png") { AppTheme { Root(t.ordinal) } }
        HomeItems.raw = HomeItem.DEFAULT_RAW
    }

    private fun screen(out: String, q: String, dark: Boolean = false, content: @Composable () -> Unit) {
        prep(q, dark)
        captureRoboImage("$out.png") { AppTheme { Column(Modifier.fillMaxSize().appBackdrop(Theme.c)) { content() } } }
    }

    private fun night(out: String, q: String) {
        Prefs.saveFsBg("plain"); Prefs.saveNightMode("on")
        screen(out, q, dark = true) { FullscreenClock {} }
        Prefs.saveNightMode("off")
    }

    private fun calendar(out: String, q: String, country: String, bar: List<Tab>?) {
        CalView.clearChoices()
        if (country == "-") CalView.hidden = setOf("holiday", "half", "religious", "special", "school")
        else if (country.isNotEmpty()) { CalView.country = country; if (bar != null) CalView.hidden = setOf("religious") }
        tab(out, q, Tab.CALENDAR, bar)
        CalView.clearChoices()
    }

    @Test
    fun playStoreScreens() {
        Assume.assumeTrue("yalnız -Pplay.shots ile", System.getProperty("play.shots") != null)
        val nBar = listOf(Tab.WEATHER, Tab.CALENDAR, Tab.WORLD)
        val nBarPrayer = listOf(Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER)
        for ((folder, q, v) in langs) {
            val d = "$dir/$folder"
            java.io.File(d).mkdirs()
            val (vitrin, country) = v.split(":")
            if (vitrin == "m") {
                tab("$d/01-saat", q, Tab.CLOCK, null, itemsM)
                tab("$d/02-vakitler", q, Tab.PRAYER, null)
                calendar("$d/03-takvim", q, country, null)
                tab("$d/04-dunya", q, Tab.WORLD, null)
                tab("$d/05-araclar", q, Tab.TOOLS, null)
                screen("$d/06-imsakiye", q) {
                    val ramadan = Imsakiye.nextRamadan(java.time.LocalDate.of(2026, 12, 8))
                    if (ramadan != null) ImsakiyeScreen(AppPlace.current(), ramadan) {}
                }
                night("$d/07-gece", q)
            } else {
                tab("$d/01-saat", q, Tab.CLOCK, nBar, itemsN)
                night("$d/02-gece", q)
                calendar("$d/03-takvim", q, country, nBar)
                tab("$d/04-dunya", q, Tab.WORLD, nBar)
                SleepPlan.on = true
                screen("$d/05-uyku", q) { SubBar(L("sleep.title"), onBack = {}); SleepScreen() }
                SleepPlan.on = false
                tab("$d/06-araclar", q, Tab.TOOLS, nBar)
                tab("$d/07-vakitler", q, Tab.PRAYER, nBarPrayer)
            }
        }
    }
}
