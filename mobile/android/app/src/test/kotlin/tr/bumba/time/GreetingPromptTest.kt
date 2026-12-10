package tr.bumba.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Özel günde tebrik kartı (10 Aralık 2026, patronun isteği): bildirim kartı açar, ilk açılışta bir kez sorulur */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GreetingPromptTest {
    @Test fun occasionAndNotificationRoute() {
        RuntimeEnvironment.setQualifiers("+tr")
        Features.save(Features.OPTIONAL.toSet())
        // 10 Aralık 2026 Regaib Kandili; 20 Mart 2026 Ramazan Bayramı 1. günü; 11 Aralık sıradan gün
        assertEquals("kandil", Greetings.occasionOn(LocalDate.of(2026, 12, 10))?.first)
        assertEquals("rb", Greetings.occasionOn(LocalDate.of(2026, 3, 20))?.first)
        assertNull(Greetings.occasionOn(LocalDate.of(2026, 12, 11)))
        assertEquals("greet", FeatureNotifier.toolRoute("cal-2026-12-10"))
        assertNull(FeatureNotifier.toolRoute("cal-2026-12-11"))
        // Özel gün bildirimi sabah 07.00'de, sıradan günün 09.00'da
        val plan = kotlinx.coroutines.runBlocking { FeatureNotifier.plan(RuntimeEnvironment.getApplication(), java.time.Instant.parse("2026-12-09T20:00:00Z")) }
            .filter { it.id.startsWith("cal-") }
        val kandil = plan.first { it.id == "cal-2026-12-10" }
        assertEquals(7, kandil.at.atZone(java.time.ZoneId.systemDefault()).hour)
        // Vakitler kapalıyken dini gün sorulmaz, bildirim takvimi açar
        Features.save(Features.OPTIONAL.toSet() - Tab.PRAYER)
        assertNull(Greetings.occasionOn(LocalDate.of(2026, 12, 10)))
        assertNull(FeatureNotifier.toolRoute("cal-2026-12-10"))
    }
}
