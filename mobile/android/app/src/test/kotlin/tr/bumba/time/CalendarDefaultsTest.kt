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
        // Takvim ekranında dini günler 1 Ocak 2027'den beri yalnız hicri günler açıkken; burada hicri açık
        CalView.hijri = true
        val d = religiousDay()
        Features.save(emptySet())
        CalView.hijri = false
        assertFalse(CalView.religious)
        assertTrue(calEvents(d).none { it.type == "religious" })
        Features.save(setOf(Tab.PRAYER))
        assertFalse(CalView.religious)
        CalView.hijri = true
        assertTrue(CalView.religious)
        assertTrue(calEvents(d).any { it.type == "religious" })
        // Kullanıcı türleri seçince seçim kalıcıdır, Vakitler'e bağlı değildir
        CalView.hidden = emptySet(); CalView.save()
        Features.save(emptySet())
        assertTrue(CalView.religious)
        assertEquals("", Prefs.store.getString("cal.hidden", null))
        CalView.clearChoices(); CalView.hijri = false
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

    /** Takvim seçenekleri bir kez: hicri kapalı, hafta numarası açık, eski anahtarlar silinir; sonra kişinin seçimi kalır */
    @Test fun calendarOptionsMigratedOnce() {
        Prefs.store.edit().putBoolean("cal.hijri", true).putBoolean("cal.weekNo", false).putBoolean("cal.moon", true)
            .putBoolean("cal.hijriNav", true).remove("cal.v3").apply()
        Retired.cleanup(org.robolectric.RuntimeEnvironment.getApplication())
        assertFalse(Prefs.store.getBoolean("cal.hijri", true))
        assertTrue(Prefs.store.getBoolean("cal.weekNo", false))
        assertFalse(Prefs.store.contains("cal.moon") || Prefs.store.contains("cal.hijriNav"))
        Prefs.store.edit().putBoolean("cal.hijri", true).apply()
        Retired.cleanup(org.robolectric.RuntimeEnvironment.getApplication())
        assertTrue(Prefs.store.getBoolean("cal.hijri", false))
        Prefs.store.edit().putBoolean("cal.hijri", false).apply(); CalView.hijri = false
    }

    /** Dini günler takvimde yalnız hicri günler açıkken (1 Ocak 2027) */
    @Test fun religiousDaysOnlyWithHijri() {
        CalView.load(); CalView.clearChoices()
        val d = AppData.events.entries.first { (_, l) -> l.any { it.type == "religious" } }.key
        CalView.hijri = false
        assertTrue(calGridEvents(d).none { it.type == "religious" })
        CalView.hijri = true
        assertTrue(calGridEvents(d).any { it.type == "religious" })
        CalView.hijri = false
    }
}
