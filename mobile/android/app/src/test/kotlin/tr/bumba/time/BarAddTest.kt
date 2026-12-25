package tr.bumba.time

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Alt çubuktaki "Ekle" (24 Aralık 2026, patronun isteği): menü açılır, seçilen bölüm çubuğa girer */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class BarAddTest {
    @get:Rule val rule = createComposeRule()
    private val dir = System.getProperty("screens.dir") ?: "build/screens"

    @Test fun addMenu() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        Onboarding.finish()
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        Features.save(setOf(Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.TOOLS))
        Features.saveBar(listOf(Tab.WEATHER, Tab.CALENDAR))
        Prefs.saveAppearance("light")
        Prefs.saveAccent("amber")
        Prefs.saveUnits("metric")
        rule.setContent { AppTheme { Root(Tab.CLOCK.ordinal) } }
        rule.onNodeWithText(L("bar.add")).performClick()
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-alt-cubuk-ekle-menu.png")
        rule.onNodeWithText(L("tab.prayer")).performClick()
        rule.waitForIdle()
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.TOOLS), Features.barTabs())
        // Vakitler çubuktan çıkar, yerine Uyku (araç kısayolu) eklenir
        Features.toggleBar(Tab.PRAYER)
        rule.waitForIdle()
        rule.onNodeWithText(L("bar.add")).performClick()
        rule.onNodeWithText(L("sleep.title")).performClick()
        rule.waitForIdle()
        assertEquals(listOf("sleep"), Features.barTools)
        assertEquals(Tab.TOOLS, Nav.tab)
        assertEquals("sleep", Nav.toolsRoute)
        captureScreenRoboImage("$dir/tr-alt-cubuk-uyku.png")
        Features.saveBarTools(emptyList())
    }

    /** 25 Aralık 2026 (patronun TestFlight 36 bildirimi): varsayılan Saat · Hava · Takvim · Vakitler · Ekle · Tümü; "Ekle"den
     *  Dünya saatleri çubuğa sabitlenir (geri düğmesi yok), çubuk dolunca "Ekle" kalkar; Ayarlar › Alt çubuk */
    @Test fun worldPinsAndSettings() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        Onboarding.finish()
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        Features.save(setOf(Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.TOOLS))
        Features.saveBarTools(emptyList())
        Features.saveBar(Onboarding.QUICK)
        Prefs.saveAppearance("light"); Prefs.saveAccent("amber"); Prefs.saveUnits("metric")
        Nav.tab = Tab.CALENDAR; Nav.toolsRoute = null
        rule.setContent { AppTheme { Root(Tab.CALENDAR.ordinal) } }
        rule.waitForIdle()
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.TOOLS), Features.barTabs())
        captureScreenRoboImage("$dir/tr-alt-cubuk-varsayilan.png")
        rule.onNodeWithText(L("bar.add")).performClick()
        rule.onNodeWithText(L("world.h1")).performClick()
        rule.waitForIdle()
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.WORLD, Tab.TOOLS), Features.barTabs())
        assertEquals(Tab.WORLD, Nav.tab)
        assertEquals(0, Features.barRoom)
        rule.onAllNodesWithText(L("bar.add")).assertCountEquals(0)
        captureScreenRoboImage("$dir/tr-alt-cubuk-dunya.png")
        Nav.tab = Tab.TOOLS; Nav.toolsRoute = "features"
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-ayarlar-alt-cubuk.png")
        Features.saveBar(listOf(Tab.WEATHER, Tab.CALENDAR))
    }
}
