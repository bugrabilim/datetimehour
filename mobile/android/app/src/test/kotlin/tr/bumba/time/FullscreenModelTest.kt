package tr.bumba.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Saat modelleri üç tipe indi (28 Aralık 2026, soru 19): eski model tipe çevrilir, eklentileri Düzenle'de açılır */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FullscreenModelTest {
    @Test fun migratesOldModels() {
        val app = RuntimeEnvironment.getApplication()
        Prefs.init(app)
        val sp = Prefs.store
        fun run(old: ClockModel): Pair<ClockModel, HomeLayout> {
            sp.edit().remove("clock.simple").putInt("clockModel", old.ordinal).putString("homeItems", HomeItem.DEFAULT_RAW).commit()
            ClockModel.migrate(sp)
            return ClockModel.at(sp.getInt("clockModel", -1)) to HomeLayout(sp.getString("homeItems", "")!!)
        }
        run(ClockModel.WX_DIGITAL_CAL_WEEK).let { (m, l) ->
            assertEquals(ClockModel.DIGITAL, m)
            assertEquals(setOf(HomeItem.DATE, HomeItem.WEEK, HomeItem.MONTH), l.enabled)
        }
        run(ClockModel.WX_ANALOG).let { (m, l) -> assertEquals(ClockModel.CLASSIC, m); assertEquals(setOf(HomeItem.WEATHER), l.enabled) }
        run(ClockModel.H_ANALOG_DATE).let { (m, l) -> assertEquals(ClockModel.CLASSIC, m); assertEquals(setOf(HomeItem.DATE), l.enabled) }
        run(ClockModel.FLIP).let { (m, l) -> assertEquals(ClockModel.FLIP, m); assertEquals(setOf(HomeItem.DATE), l.enabled) }
        run(ClockModel.DUAL).let { (m, l) -> assertEquals(ClockModel.DIGITAL, m); assertTrue(HomeItem.WORLD in l.enabled) }
        run(ClockModel.CLASSIC).let { (m, l) -> assertEquals(ClockModel.CLASSIC, m); assertTrue(l.enabled.isEmpty()) }
        // İkinci kez çalışmaz
        sp.edit().putInt("clockModel", ClockModel.WX_FULL.ordinal).commit()
        ClockModel.migrate(sp)
        assertEquals(ClockModel.WX_FULL.ordinal, sp.getInt("clockModel", -1))
        assertEquals(ClockModel.CLASSIC, ClockModel.styleOf(ClockModel.WX_FULL))
        sp.edit().putInt("clockModel", ClockModel.CLASSIC.ordinal).putString("homeItems", HomeItem.DEFAULT_RAW).commit()
        Prefs.saveClockModel(ClockModel.CLASSIC.ordinal)
    }
}
