package tr.bumba.time

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Hava sayfası, varsayılan kartlarla: "Daha fazla" penceresi (27 Aralık 2026, patronun isteği) */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class WeatherMoreTest {
    @get:Rule val rule = createComposeRule()
    private val dir = System.getProperty("screens.dir") ?: "build/screens"

    @Test fun moreDialog() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        Onboarding.finish()
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        Prefs.saveAppearance("light"); Prefs.saveAccent("amber"); Prefs.saveUnits("metric")
        Prefs.saveProvince("istanbul")
        seedTestWeather()
        rule.setContent { AppTheme { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.appBackdrop(Theme.c)) { WeatherScreen() } } }
        rule.onNodeWithText(L("common.more")).performScrollTo().performClick()
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-hava-daha-fazla.png")
    }
}
