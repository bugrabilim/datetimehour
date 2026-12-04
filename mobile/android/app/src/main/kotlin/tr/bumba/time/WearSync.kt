package tr.bumba.time

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Wear OS saatine sıradaki alarmlar ve geri sayımlar (4 Aralık 2026, patronun isteği: "uygulamayı açmadan saate bakınca
 * görsün"). Google'ın Wearable veri katmanı (aynı paket adı, aynı imza) telefondan yalnız eşleşmiş saate gider;
 * sunucumuzdan geçmez. İçerik: önümüzdeki 4 alarm çalması (ad, Unix ms) ve en yakın 5 geri sayım (simge + başlık, hedef).
 * Alarm ya da geri sayım kaydedilince ve uygulama öne gelince gönderilir; aynı veri yeniden gönderilmez (veri katmanı
 * değişmeyeni eşitlemez). Saat yoksa ya da Google Play hizmetleri yoksa sessizce atlanır.
 */
object WearSync {
    const val PATH = "/saattarih/state"
    private var app: Context? = null

    fun init(c: Context) { app = c.applicationContext }

    /** Saate gidecek JSON (testlerde de okunur) */
    fun payload(now: Long = System.currentTimeMillis()): String {
        val alarms = AlarmItem.load().filter { it.enabled }.flatMap { a ->
            // Tekrarlayan alarmın sıradaki iki çalması (saat bir sonrakini telefon yeniden göndermeden de gösterebilsin)
            val first = a.nextAt(now)
            if (first == AlarmItem.NEVER) emptyList()
            else (if (a.days.isEmpty()) listOf(first) else listOf(first, a.nextAt(first + 1000))).filter { it != AlarmItem.NEVER }.map { a.title to it }
        }.sortedBy { it.second }.take(4)
        val nowI = Instant.ofEpochMilli(now)
        val cds = CountdownItem.load().filter { !it.archived }
            .map { it to it.effective(nowI) }.filter { !it.second.isBefore(nowI) }.sortedBy { it.second }.take(5)
        return JSONObject()
            .put("alarms", JSONArray(alarms.map { JSONArray().put(it.first).put(it.second) }))
            .put("cds", JSONArray(cds.map { (c, at) -> JSONArray().put(c.label).put(at.toEpochMilli()) }))
            .toString()
    }

    fun push() {
        val c = app ?: return
        runCatching {
            val req = PutDataMapRequest.create(PATH).apply { dataMap.putString("json", payload()) }.asPutDataRequest()
            Wearable.getDataClient(c).putDataItem(req)
        }
    }
}
