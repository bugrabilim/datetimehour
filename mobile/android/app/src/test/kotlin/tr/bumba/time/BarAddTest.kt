package tr.bumba.time

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

    /** 28 Aralık 2026 (patronun isteği): Dünya çubuğa sabit; bir yer boşalınca "Ekle" görünür; Ekle menüsünde uyku ve
     *  tebrik kartları yok */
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
        Nav.tab = Tab.CLOCK; Nav.toolsRoute = null
        rule.setContent { AppTheme { Root(Tab.CLOCK.ordinal) } }
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.TOOLS), Features.barTabs())
        rule.onNodeWithText(L("bar.add")).performClick()
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-alt-cubuk-ekle-menu.png")
        rule.onNodeWithText(L("tab.prayer")).performClick()
        rule.waitForIdle()
        Features.toggleBar(Tab.WORLD)
        rule.waitForIdle()
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.WORLD, Tab.TOOLS), Features.barTabs())
        rule.onAllNodesWithText(L("bar.add")).assertCountEquals(0)
        // Dünya da öbürleri gibi çıkarılır; bir yer boşalınca "Ekle" yeniden görünür
        assertEquals(true, Features.toggleBar(Tab.WORLD))
        rule.waitForIdle()
        rule.waitForIdle()
        rule.onAllNodesWithText(L("bar.add")).assertCountEquals(1)
        Nav.tab = Tab.CLOCK
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-alt-cubuk-bos-yer.png")
    }

    @Test fun worldPinsAndSettings() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        Onboarding.finish()
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        Features.save(setOf(Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.TOOLS))
        Features.saveBar(Onboarding.QUICK)
        Prefs.saveAppearance("light"); Prefs.saveAccent("amber"); Prefs.saveUnits("metric")
        Nav.tab = Tab.CALENDAR; Nav.toolsRoute = null
        rule.setContent { AppTheme { Root(Tab.CALENDAR.ordinal) } }
        rule.waitForIdle()
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.WORLD, Tab.TOOLS), Features.barTabs())
        assertEquals(0, Features.barRoom)
        rule.onAllNodesWithText(L("bar.add")).assertCountEquals(0)
        captureScreenRoboImage("$dir/tr-alt-cubuk-varsayilan.png")
        Nav.tab = Tab.TOOLS; Nav.toolsRoute = "features"
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-ayarlar-alt-cubuk.png")
        Nav.toolsRoute = null
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-tumu.png")
        Nav.tab = Tab.CLOCK
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-saat-araclar.png")
        rule.onNodeWithText(L("common.more")).performClick()
        rule.waitForIdle()
        captureScreenRoboImage("$dir/tr-saat-daha-fazla.png")
        androidx.test.espresso.Espresso.pressBack()
        rule.waitForIdle()
        Features.saveBar(listOf(Tab.WEATHER, Tab.CALENDAR))
    }

    /** 26 Aralık 2026 (Ramazan rakip analizi #20): Vakitler kapalıyken Tümü'nün sonunda İbadet girişi; aramada kıble çıkar,
     *  dokununca Vakitler açılır. Tanıtımda Vakitler'i sormayan İngilizcede. */
    @Test fun faithEntryWhenPrayerOff() {
        RuntimeEnvironment.setQualifiers("+en")
        Prefs.store.edit().putBoolean("notify.asked", true).putBoolean(DialFace.SEEN_KEY, true).commit()
        Onboarding.finish()
        android.provider.Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        Features.save(setOf(Tab.WEATHER, Tab.CALENDAR, Tab.TOOLS))
        Features.saveBar(listOf(Tab.WEATHER, Tab.CALENDAR))
        Prefs.saveAppearance("light"); Prefs.saveAccent("amber"); Prefs.saveUnits("metric")
        org.junit.Assert.assertTrue(AllPrefs.search(L("qibla.title")).any { it.first.id == "qibla" })
        Nav.toolsRoute = null
        rule.setContent { AppTheme { Root(Tab.TOOLS.ordinal) } }
        rule.waitForIdle()
        rule.onNodeWithText(L("all.faithOn")).performScrollTo()
        rule.waitForIdle()
        captureScreenRoboImage("$dir/en-tumu-ibadet-kapali.png")
        rule.onNodeWithText(L("all.faithOn")).performClick()
        rule.waitForIdle()
        org.junit.Assert.assertTrue(Features.isOn(Tab.PRAYER))
        Features.set(Tab.PRAYER, false)
    }
}
