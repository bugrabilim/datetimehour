package tr.bumba.time

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Özellik aç/kapa: yeni kurulumda yalnız Saat, önceki kullanıcıda hepsi açık (göç), barda geçici sekme */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeaturesTest {
    private fun prefs(name: String) = RuntimeEnvironment.getApplication().getSharedPreferences(name, Context.MODE_PRIVATE)

    @Test fun newInstallOnlyClock() {
        val sp = prefs("t-new")
        Features.load(sp)
        assertTrue(Features.enabled.isEmpty())
        assertEquals("", sp.getString(Features.KEY, null))
        assertEquals(listOf(Tab.CLOCK, Tab.TOOLS), Features.barTabs())
        // Kapalı bir sekme açılırsa (widget, bildirim, saat ekranındaki alan) bar değişmez, geri düğmeli sayfa açılır (#203)
        assertEquals(false, Features.isOn(Tab.PRAYER))
    }

    @Test fun existingUserKeepsAll() {
        val sp = prefs("t-old")
        sp.edit().putString("province", "ankara").commit()
        Features.load(sp)
        assertEquals(Features.OPTIONAL.toSet(), Features.enabled)
        assertEquals("weather,calendar,world,seasons,prayer,tools", sp.getString(Features.KEY, null))
        // Seçenek B göçü: çubukta Saat, açık özellikler varsayılan sırayla (en çok 4) ve Tümü
        assertEquals("prayer,weather,calendar,world", sp.getString(Features.BAR_KEY, null))
        assertEquals(listOf(Tab.CLOCK, Tab.PRAYER, Tab.WEATHER, Tab.CALENDAR, Tab.WORLD, Tab.TOOLS), Features.barTabs())
    }

    @Test fun saveKeepsOrder() {
        Features.saveBar(emptyList())
        Features.save(setOf(Tab.TOOLS, Tab.WEATHER))
        assertEquals("weather,tools", Prefs.store.getString(Features.KEY, null))
        assertEquals(setOf(Tab.WEATHER, Tab.TOOLS), Features.parse("tools,weather,nope"))
        // Dünya çubuğa sabit (28 Aralık 2026)
        assertEquals(listOf(Tab.CLOCK, Tab.WORLD, Tab.WEATHER, Tab.TOOLS), Features.barTabs())
        Features.set(Tab.WEATHER, false)
        assertEquals("tools", Prefs.store.getString(Features.KEY, null))
        // Hava hep açık (yalnız Vakitler kapanır), çubukta kalır
        assertEquals(listOf(Tab.CLOCK, Tab.WORLD, Tab.WEATHER, Tab.TOOLS), Features.barTabs())
    }

    @Test fun barChoice() {
        Features.save(emptySet())
        Features.saveBar(emptyList())
        for (t in listOf(Tab.PRAYER, Tab.CALENDAR, Tab.WEATHER)) Features.set(t, true)
        // 28 Aralık 2026: Dünya sabit, Mevsimler çubuğa giremez; çubuk dolunca ekleme olmaz
        assertEquals(listOf(Tab.WORLD, Tab.PRAYER, Tab.CALENDAR, Tab.WEATHER), Features.bar)
        assertEquals(0, Features.barRoom)
        assertEquals(false, Features.toggleBar(Tab.WORLD))
        assertEquals(false, Features.toggleBar(Tab.SEASONS))
        assertEquals(true, Features.toggleBar(Tab.CALENDAR))
        assertEquals(1, Features.barRoom)
        assertEquals(true, Features.toggleBar(Tab.CALENDAR))
        Features.moveBar(Tab.WORLD, 1)
        assertEquals(listOf(Tab.PRAYER, Tab.WORLD, Tab.WEATHER, Tab.CALENDAR), Features.bar)
        assertEquals("prayer,world,weather,calendar", Prefs.store.getString(Features.BAR_KEY, null))
        // Kapanan özellik çubuktan çıkar, Dünya kalır
        Features.set(Tab.PRAYER, false)
        assertEquals(listOf(Tab.CLOCK, Tab.WORLD, Tab.WEATHER, Tab.CALENDAR, Tab.TOOLS), Features.barTabs())
        // Araçlar çubuğa giremez (her zaman Tümü)
        Features.set(Tab.TOOLS, true)
        assertEquals(false, Features.toggleBar(Tab.TOOLS))
    }

    @Test fun allSearchAndFavorites() {
        Features.save(Features.OPTIONAL.toSet())
        Prefs.store.edit().remove(AllPrefs.FAVS).remove(AllPrefs.RECENT).commit()
        AllPrefs.reload()
        assertEquals(true, AllPrefs.toggleFav("alarm"))
        AllPrefs.toggleFav("quran"); AllPrefs.toggleFav("moon"); AllPrefs.toggleFav("timer")
        assertEquals(null, AllPrefs.toggleFav("zikir"))
        assertEquals(false, AllPrefs.toggleFav("moon"))
        assertEquals("alarm,quran,timer", Prefs.store.getString(AllPrefs.FAVS, null))
        AllPrefs.used("zikir"); AllPrefs.used("alarm"); AllPrefs.used("zikir")
        assertEquals(listOf("zikir", "alarm"), AllPrefs.recent)
        // Arama: araç ve ayar sayfası bulunur; Vakitler kapalıyken de ibadet araçları çıkar (26 Aralık 2026, açılınca Vakitler açılır)
        assertTrue(AllPrefs.search(L("tools.hub.cards.stopwatch.name").uppercase()).any { it.first.id == "stopwatch" })
        assertTrue(AllPrefs.search(L("settings.notifications")).any { it.first.id == "s:notifications" })
        Features.set(Tab.PRAYER, false)
        assertTrue(AllPrefs.search(L("qibla.title")).any { it.first.id == "qibla" })
    }
}
