package tr.bumba.time

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Demo vitrini (23 Aralık 2026, patronun isteği; Soylus'taki "Demoyu gez" gibi): hesabı olmayan ziyaretçi ve mağaza
 * incelemesi halkaları ve grupları örnek verilerle gezer. Oturum açılmaz, sunucuya istek gitmez: [Account.call] demo
 * açıkken GET isteklerine `assets/demo.json`'daki yanıtı verir, yazma isteği "demo" hatası döner (`demo.readOnly`).
 * Demo yalnız bellekte durur; uygulama kapanınca biter. Şablon `mobile/shared/demo/demo.json` (gen-strings kopyalar).
 */
object Demo {
    var on by mutableStateOf(false)
        private set
    private var template: JSONObject? = null

    fun start(c: Context) {
        if (template == null) template = runCatching { JSONObject(c.assets.open("demo.json").bufferedReader().use { it.readText() }) }.getOrNull()
        on = template != null
    }

    fun stop() { on = false }

    /** Demo yanıtı: GET için şablondaki kayıt (yoksa 404), öbür yöntemler 403 "demo" */
    fun respond(method: String, path: String): Account.Resp {
        if (method != "GET") return Account.Resp(403, """{"hata":"demo"}""", null)
        val key = "GET " + path.substringBefore('?')
        val v = template?.opt(key) ?: return Account.Resp(404, """{"hata":"yok-demo"}""", null)
        return Account.Resp(200, fill(v, System.currentTimeMillis()).toString(), null)
    }

    /** Yer tutucular: "$L:anahtar", "$ms+24d" / "$ms-10m", "$min+26h" (sonraki tam saatten Unix dakika), "$iso-2h" */
    internal fun fill(v: Any?, now: Long): Any? = when (v) {
        is JSONObject -> JSONObject().also { o -> v.keys().forEach { k -> o.put(k, fill(v.get(k), now)) } }
        is JSONArray -> JSONArray().also { a -> for (i in 0 until v.length()) a.put(fill(v.get(i), now)) }
        is String -> token(v, now)
        else -> v
    }

    private fun offset(s: String): Long {
        val m = Regex("^([+-])(\\d+)([dhm])$").find(s) ?: return 0
        val n = m.groupValues[2].toLong() * when (m.groupValues[3]) { "d" -> 86_400_000L; "h" -> 3_600_000L; else -> 60_000L }
        return if (m.groupValues[1] == "-") -n else n
    }

    private fun token(s: String, now: Long): Any = when {
        s.startsWith("\$L:") -> L(s.removePrefix("\$L:"))
        s.startsWith("\$ms") -> now + offset(s.removePrefix("\$ms"))
        s.startsWith("\$min") -> (now / 3_600_000L + 1) * 60 + offset(s.removePrefix("\$min")) / 60_000L
        s.startsWith("\$iso") -> Instant.ofEpochMilli(now + offset(s.removePrefix("\$iso"))).toString()
        else -> s
    }
}

/** Giriş ekranında ve halka/grup ekranlarında "Demoyu gez" düğmesi ve notu */
@Composable
fun DemoButton(onStarted: () -> Unit = {}) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RoundButton(L("demo.button"), false, Modifier.fillMaxWidth()) { Demo.start(context); onStarted() }
        Text(L("demo.note"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** Demo açıkken halka/grup listesinin üstünde: "Demodasınız" ve çıkış */
@Composable
fun DemoBanner() {
    if (!Demo.on) return
    AppCard {
        Text(L("demo.on"), color = Theme.c.text, fontSize = 16.sp)
        Text(L("demo.note"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp)
        TextButton(onClick = { Demo.stop() }) { Text(L("demo.exit"), color = Theme.c.accent) }
    }
}
