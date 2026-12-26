package tr.bumba.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import tr.bumba.time.core.Prayer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Ramazan rakip analizi işleri (26 Aralık 2026): Ramazan kartının evresi, hatim payı, sahur ve seher alarm planı,
 * iftar → sahur geçişi, Ümmü'l-Kura Ramazan yatsısı, dakika düzeltmesi, Ramazan başlangıcı (hicri ±1), bölgeye göre yöntem.
 * Diyanet takviminde 1448 Ramazanı 8 Şubat – 8 Mart 2027, bayram 9 Mart.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RamadanTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun d(s: String) = LocalDate.parse(s)

    private fun reset(province: String = "ankara") {
        AppData.init(context)
        Prefs.store.edit().remove(Hijri.CAL).remove(Hijri.OFFSET).remove(PrayerMethod.METHOD).remove(PrayerMethod.HANAFI)
            .remove(PrayerAdjust.KEY).remove(RamadanAlarms.SAHUR).remove(RamadanAlarms.SEHER).remove("ramadan.hatim")
            .remove("ramadan.excused").remove("track.fast").remove("track.kaza").commit()
        Prefs.saveProvince(province)
    }

    @Test fun phases() {
        reset()
        assertEquals(Ramadan.Phase.NONE, Ramadan.state(d("2027-01-20")).phase)
        Ramadan.state(d("2027-02-03")).let { assertEquals(Ramadan.Phase.SOON, it.phase); assertEquals(5, it.daysLeft) }
        Ramadan.state(d("2027-02-08")).let { assertEquals(Ramadan.Phase.DURING, it.phase); assertEquals(1, it.day) }
        Ramadan.state(d("2027-03-08")).let { assertEquals(Ramadan.Phase.DURING, it.phase); assertEquals(29, it.day); assertEquals(29, it.length) }
        assertEquals(Ramadan.Phase.EID, Ramadan.state(d("2027-03-09")).phase)
        // Bayram üç gün (Ramazan özeti), dördüncü gün kart kalkar
        assertEquals(Ramadan.Phase.EID, Ramadan.state(d("2027-03-11")).phase)
        assertEquals(Ramadan.Phase.NONE, Ramadan.state(d("2027-03-12")).phase)
        // Ramazan başlangıcı bir gün sonra (Güney Asya gibi): kart da bir gün kayar
        Prefs.store.edit().putInt(Hijri.OFFSET, 1).commit()
        assertEquals(Ramadan.Phase.SOON, Ramadan.state(d("2027-02-08")).phase)
        Ramadan.state(d("2027-02-09")).let { assertEquals(1, it.day) }
        reset()
    }

    @Test fun hatimAndExcused() {
        reset()
        assertEquals(1, Ramadan.hatimToday(0, 30))
        assertEquals(2, Ramadan.hatimToday(10, 15)) // geride kalınca pay artar
        assertEquals(0, Ramadan.hatimToday(30, 5))
        assertEquals(30, Ramadan.hatimToday(0, 0))
        assertNull(Ramadan.hatim(1448))
        Ramadan.setHatim(1448, 3)
        assertEquals(3, Ramadan.hatim(1448)!!.done)
        assertNull(Ramadan.hatim(1449))
        // Mazeret kaza orucuna eklenir, geri alınınca düşer
        val day = d("2027-02-10")
        Tracker.setFasted(day, true)
        Ramadan.setExcused(day, "travel")
        assertEquals("travel", Ramadan.excused(day))
        assertEquals(1, Tracker.kaza("fast.travel"))
        assertTrue(!Tracker.fasted(day))
        Ramadan.setExcused(day, "illness")
        assertEquals(0, Tracker.kaza("fast.travel"))
        assertEquals(1, Tracker.kaza("fast.illness"))
        Ramadan.setExcused(day, null)
        assertEquals(0, Tracker.kaza("fast.illness"))
        // Ramazan sonu özeti: oruç, mazeret, teravih, hatim
        Tracker.setFasted(d("2027-02-09"), true); Tracker.setFasted(d("2027-02-11"), true)
        Ramadan.setExcused(d("2027-02-12"), "period")
        Ramadan.setTarawih(d("2027-02-09"), 20)
        val sum = Ramadan.summary(1448)!!
        assertEquals(2, sum.fasted); assertEquals(1, sum.excused); assertEquals(1, sum.tarawih); assertEquals(3, sum.hatim)
        reset()
    }

    @Test fun ramadanEveAndIftarSlots() {
        reset()
        val place = AppPlace.current()
        val eve = d("2027-02-07").atTime(12, 0).atZone(place.zone).toInstant()
        val n = FeatureNotifier.ramadanEve(place, eve, 3)
        assertEquals(1, n.size)
        assertEquals(d("2027-02-07").atTime(18, 0).atZone(place.zone).toInstant(), n[0].at)
        Features.set(Tab.PRAYER, true)
        val slots = Groups.iftarSlots(d("2027-02-07").atTime(12, 0).atZone(place.zone).toInstant())
        assertEquals(7, slots.size)
        assertEquals(d("2027-02-08"), slots[0].withZoneSameInstant(place.zone).toLocalDate())
        reset()
    }

    @Test fun alarmsAndTransition() {
        reset()
        val place = AppPlace.current()
        val z = place.zone
        // Ramazan dışında alarm yok
        Prefs.store.edit().putInt(RamadanAlarms.SAHUR, 45).putBoolean(RamadanAlarms.SEHER, true).commit()
        assertTrue(RamadanAlarms.plan(d("2027-01-10").atStartOfDay(z).toInstant(), place).isEmpty())
        // Ramazan'ın 2. günü öğlen: sıradaki sahur alarmı ertesi sabah imsaktan 45 dk önce; seher yok (son on gece değil)
        val noon = d("2027-02-09").atTime(12, 0).atZone(z).toInstant()
        val plan = RamadanAlarms.plan(noon, place).toMap()
        val fajr = place.entries(d("2027-02-10")).first { it.prayer == Prayer.FAJR }.at
        assertEquals(fajr.minusSeconds(45 * 60), plan["ramadan-sahur"])
        assertNull(plan["ramadan-seher"])
        // 25. gün akşamı: seher alarmı bu gecenin altıda biri kala
        val eve = d("2027-03-04").atTime(22, 0).atZone(z).toInstant()
        val p2 = RamadanAlarms.plan(eve, place).toMap()
        assertEquals(Ramadan.night(place, d("2027-03-04"))!!.seher, p2["ramadan-seher"])
        // Bayram sabahı sahur alarmı yok
        assertNull(RamadanAlarms.plan(d("2027-03-08").atTime(21, 0).atZone(z).toInstant(), place).toMap()["ramadan-sahur"])
        // İftar → sahur geçişi: akşamdan sonra sıradaki ad "Sahur (imsak)", gece yarısından sonra da
        val mg = place.entries(d("2027-02-09")).first { it.prayer == Prayer.MAGHRIB }.at
        assertEquals(L("live.iftar"), Prayer.MAGHRIB.ramadanTitle(mg, z))
        assertEquals(L("live.sahur"), Prayer.FAJR.ramadanTitle(fajr, z))
        assertEquals(L("prayer.maghrib"), Prayer.MAGHRIB.ramadanTitle(d("2027-03-09").atTime(18, 0).atZone(z).toInstant(), z))
        reset()
    }

    @Test fun ummAlQuraAndAdjust() {
        reset()
        val riyadh = AppPlace("w:24.71:46.68", "Riyad", 24.71, 46.68, ZoneId.of("Asia/Riyadh"))
        assertEquals("makkah", PrayerMethod.id(riyadh))
        fun gap(day: LocalDate): Long {
            val e = riyadh.entries(day)
            return (e.first { it.prayer == Prayer.ISHA }.at.epochSecond - e.first { it.prayer == Prayer.MAGHRIB }.at.epochSecond) / 60
        }
        assertEquals(90L, gap(d("2027-01-20")))
        assertEquals(120L, gap(d("2027-02-20")))
        // Dakika düzeltmesi: akşam +3, imsak −5
        val ankara = AppPlace.current()
        val before = ankara.entries(d("2027-01-20")).associate { it.prayer to it.at }
        PrayerAdjust.set(Prayer.MAGHRIB, 3)
        PrayerAdjust.set(Prayer.FAJR, -5)
        val after = ankara.entries(d("2027-01-20")).associate { it.prayer to it.at }
        assertEquals(before[Prayer.MAGHRIB]!!.plusSeconds(180), after[Prayer.MAGHRIB])
        assertEquals(before[Prayer.FAJR]!!.minusSeconds(300), after[Prayer.FAJR])
        assertEquals(before[Prayer.DHUHR], after[Prayer.DHUHR])
        PrayerAdjust.set(Prayer.MAGHRIB, 99)
        assertEquals(PrayerAdjust.MAX, PrayerAdjust.get(Prayer.MAGHRIB))
        PrayerAdjust.reset()
        assertTrue(!PrayerAdjust.any)
        // Bölgeye göre: Londra MWL (İngilizce arayüz), Kahire Mısır
        assertEquals("mwl", PrayerMethod.id(AppPlace("w:51.51:-0.13", "London", 51.51, -0.13, ZoneId.of("Europe/London"))))
        assertEquals("egypt", PrayerMethod.id(AppPlace("w:30.04:31.24", "Cairo", 30.04, 31.24, ZoneId.of("Africa/Cairo"))))
        // Ümmü'l-Kura takvimi Suudi Arabistan'da kendiliğinden
        Prefs.saveProvince("w:24.71:46.68")
        assertNotNull(Hijri.date(d("2027-02-20")))
        assertEquals("ummalqura", Hijri.calendar)
        reset()
    }
}
