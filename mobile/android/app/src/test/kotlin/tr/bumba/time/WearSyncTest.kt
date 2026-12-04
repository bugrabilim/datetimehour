package tr.bumba.time

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

/** Saate giden veri (4 Aralık 2026): sıradaki alarm çalmaları sıralı, arşivli ve geçmiş geri sayımlar yok */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WearSyncTest {
    private val zone = ZoneId.systemDefault()
    private fun ms(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()

    @Test fun payload() {
        val now = ms("2026-12-04T12:00")
        AlarmItem.save(listOf(
            AlarmItem(hour = 7, minute = 0, label = "İş", days = listOf(1, 2, 3, 4, 5, 6, 7)),
            AlarmItem(hour = 6, minute = 30, label = "Kapalı", enabled = false),
            AlarmItem(hour = 13, minute = 15, label = "Öğle"),
        ))
        CountdownItem.save(listOf(
            CountdownItem(title = "Tatil", emoji = "🏖️", target = ms("2026-12-20T00:00")),
            CountdownItem(title = "Geçti", target = ms("2026-11-01T00:00")),
            CountdownItem(title = "Arşiv", target = ms("2026-12-10T00:00"), archived = true),
            CountdownItem(title = "Doğum günü", emoji = "🎂", target = ms("2001-12-08T00:00"), yearly = true),
        ))
        val o = JSONObject(WearSync.payload(now))
        val alarms = o.getJSONArray("alarms")
        assertEquals("Öğle", alarms.getJSONArray(0).getString(0))
        assertEquals(ms("2026-12-04T13:15"), alarms.getJSONArray(0).getLong(1))
        assertEquals("İş", alarms.getJSONArray(1).getString(0))
        assertEquals(ms("2026-12-05T07:00"), alarms.getJSONArray(1).getLong(1))
        // Bir kezlik "Öğle" ikinci kez gelmez; her gün çalan "İş" ertesi gün de
        assertEquals(3, alarms.length())
        assertEquals(ms("2026-12-06T07:00"), alarms.getJSONArray(2).getLong(1))
        val cds = o.getJSONArray("cds")
        assertEquals(2, cds.length())
        assertEquals("🎂 Doğum günü", cds.getJSONArray(0).getString(0))
        assertEquals(ms("2026-12-08T00:00"), cds.getJSONArray(0).getLong(1))
        assertEquals("🏖️ Tatil", cds.getJSONArray(1).getString(0))
    }
}
