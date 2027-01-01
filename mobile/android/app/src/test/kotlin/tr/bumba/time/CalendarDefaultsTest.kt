package tr.bumba.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Takvim varsayılanları (9 Kasım 2026, Müslüman olmayanlar raporu A4): dini günler yalnız Vakitler açıkken, seçim yazılınca kalıcı */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CalendarDefaultsTest {
    private fun religiousDay(): LocalDate =
        AppData.events.entries.filter { e -> e.value.any { it.type == "religious" && it.date == e.key } }.minByOrNull { it.key }!!.key

    @Test fun religiousDaysFollowPrayerFeature() {
        CalView.load()
        CalView.clearChoices()
        val d = religiousDay()
        Features.save(emptySet())
        assertFalse(CalView.religious)
        assertTrue(calEvents(d).none { it.type == "religious" })
        Features.save(setOf(Tab.PRAYER))
        assertTrue(CalView.religious)
        assertTrue(calEvents(d).any { it.type == "religious" })
        // Kullanıcı türleri seçince seçim kalıcıdır, Vakitler'e bağlı değildir
        CalView.hidden = emptySet(); CalView.save()
        Features.save(emptySet())
        assertTrue(CalView.religious)
        assertEquals("", Prefs.store.getString("cal.hidden", null))
        CalView.clearChoices()
    }

    @Test fun countryOnlySavedWhenChosen() {
        CalView.load()
        CalView.clearChoices()
        CalView.mode = "week"; CalView.save()
        assertFalse(Prefs.store.contains("cal.country"))
        assertFalse(Prefs.store.contains("cal.hidden"))
        CalView.country = "DE"; CalView.save()
        assertEquals("DE", Prefs.store.getString("cal.country", null))
        CalView.clearChoices()
        CalView.mode = "month"; CalView.save()
    }

    /** Telefon takvimindeki tatil, uygulamanın aynı günkü özel günüyle aynıysa gizlenir (1 Ocak 2027, patronun kararı) */
    @Test fun phoneHolidayDuplicatesHidden() {
        CalView.load(); CalView.clearChoices(); CalView.country = "TR"
        val d = LocalDate.of(2027, 1, 1)
        val app = calEvents(d).first { it.type == "holiday" }.name
        fun ev(id: Long, t: String, allDay: Boolean) = DeviceCalendar.Event(id, t, java.time.Instant.EPOCH, java.time.Instant.EPOCH, allDay,
            androidx.compose.ui.graphics.Color.Red, "Türkiye", "", false)
        val list = listOf(ev(1, app, true), ev(2, app.uppercase(), true), ev(3, "$app (resmî tatil)", true),
            ev(4, "Annemin doğum günü", true), ev(5, app, false))
        assertEquals(listOf(4L, 5L), DeviceCalendar.dedupe(d, list).map { it.id })
        CalView.clearChoices()
    }

    @Test fun hijriNavTurnedOffOnce() {
        Prefs.store.edit().putBoolean("cal.hijriNav", true).remove("cal.hijriNav.v2").apply()
        Retired.cleanup(org.robolectric.RuntimeEnvironment.getApplication())
        assertFalse(Prefs.store.getBoolean("cal.hijriNav", true))
        Prefs.store.edit().putBoolean("cal.hijriNav", true).apply()
        Retired.cleanup(org.robolectric.RuntimeEnvironment.getApplication())
        assertTrue(Prefs.store.getBoolean("cal.hijriNav", false))
        Prefs.store.edit().putBoolean("cal.hijriNav", false).apply()
    }
}
