package tr.bumba.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** İlk kurulum tanıtımı (24 Aralık 2026, patronun isteği): dört ekran, tek düğme; bitince yeni kurulumda standart düzen */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnboardingTest {
    @Test fun finishOpensStandardLayout() {
        RuntimeEnvironment.setQualifiers("+tr")
        Prefs.store.edit().clear().commit()
        Features.save(emptySet())
        Onboarding.load(fresh = true)
        assertTrue(Onboarding.pending)
        Onboarding.finish()
        assertFalse(Onboarding.pending)
        assertEquals(Onboarding.VERSION, Prefs.store.getInt(Onboarding.SEEN_KEY, 0))
        // Çubukta Hava ve Takvim, üçüncü yer "Ekle" düğmesine kalır; Vakitler açık (bildirimleri için) ama çubukta değil
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.TOOLS), Features.barTabs())
        assertTrue(Features.isOn(Tab.PRAYER))
        // "Ekle"den Vakitler seçilince çubuğa girer
        assertTrue(Features.toggleBar(Tab.PRAYER))
        assertEquals(listOf(Tab.CLOCK, Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.TOOLS), Features.barTabs())
        // Standart düzenin dışındakiler kapalı ve bildirimi kapalı; Vakitler açık: saatin altında sıradaki vakit
        assertFalse(Tab.SEASONS in Features.enabled) // kayıtta kapalı; Özellikler ekranı kalktığı için ekranda yine görünür
        assertFalse(Prefs.store.getBoolean("notify.moon", true))
        assertTrue(Prefs.store.getBoolean(NotifyPrefs.ENABLED, true))
        assertTrue(HomeItem.NEXT in HomeItems.layout.enabled)
        assertTrue(Features.isOn(Tab.TOOLS))
    }

    @Test fun upgradeShowsTourOnceAndKeepsChoice() {
        Prefs.store.edit().clear().putString("province", "ankara").commit()
        Features.save(setOf(Tab.PRAYER, Tab.SEASONS))
        // 1.1 öncesi kullanıcı: tanıtımın bu sürümünü görmedi
        Onboarding.load(fresh = false)
        assertTrue(Onboarding.pending)
        Onboarding.finish()
        // Eski kullanıcının seçimine ve saat ekranına dokunulmaz
        assertTrue(Features.isOn(Tab.SEASONS))
        assertFalse(Tab.WEATHER in Features.enabled)
        assertFalse(Prefs.store.contains("homeItems"))
        Onboarding.load(fresh = false)
        assertFalse(Onboarding.pending)
        // Ayarlar › Destek › Tanıtımı yeniden göster
        Onboarding.replay()
        assertTrue(Onboarding.pending)
        Onboarding.finish()
    }

    /** Vakitler ekranı dil grubuna göre (9 Kasım 2026, sahibin kararı): diğer dillerde tanıtım hava ekranında biter */
    @Test fun pagesByLanguage() {
        for (l in listOf("tr", "ar", "in", "ur", "fa", "bn")) {
            RuntimeEnvironment.setQualifiers("+$l")
            assertEquals(l, listOf("promise", "info", "weather", "prayer"), Onboarding.PAGES)
        }
        for (l in listOf("en", "de", "ja", "hi", "es", "ru")) {
            RuntimeEnvironment.setQualifiers("+$l")
            assertEquals(l, listOf("promise", "info", "weather"), Onboarding.PAGES)
        }
        RuntimeEnvironment.setQualifiers("+tr")
    }

    /** Vakitler gösterilmeyen dilde yeni kurulum: Vakitler ve vakit bildirimleri kapalı başlar */
    @Test fun noPrayerLanguageTurnsPrayerNotificationsOff() {
        RuntimeEnvironment.setQualifiers("+en")
        Prefs.store.edit().clear().commit()
        Features.save(emptySet())
        Onboarding.load(fresh = true)
        Onboarding.finish()
        assertFalse(Features.isOn(Tab.PRAYER))
        assertFalse(Prefs.store.getBoolean(NotifyPrefs.ENABLED, true))
        assertFalse(Prefs.store.getBoolean("notify.friday", true))
        assertFalse(Onboarding.prayerShown)
        RuntimeEnvironment.setQualifiers("+tr")
    }

    /** Desteklenmeyen telefon dilinde (Malayca) uygulama İngilizce açılır (9 Kasım 2026, sahibin kararı) */
    @Test fun unsupportedLanguageFallsBackToEnglish() {
        RuntimeEnvironment.setQualifiers("+ms")
        assertEquals("en", Strings.lang)
        assertEquals("Next", L("onboard.next"))
        assertFalse(Onboarding.prayerFirst)
        RuntimeEnvironment.setQualifiers("+tr")
        assertEquals("tr", Strings.lang)
        assertEquals("Sonraki", L("onboard.next"))
    }
}
