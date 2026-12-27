package tr.bumba.time

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Elifba (27 Aralık 2026, namaz rakip analizi A): 28 harf, harfin dört biçimi (tek, başta, ortada, sonda), adı ve
 * telefonun Arapça sesiyle okunuşu; harekeler. Biçimler yazı tipinin kendi bitişme kurallarıyla çizilir (sıfır genişlikli
 * birleştirici). iOS'taki ElifbaView ile aynı veri ve düzen.
 */
object Elifba {
    /** Harf, Arapça adı, uluslararası Latin adı, Türkçe adı, sonrakine bitişir mi */
    data class Letter(val ch: String, val ar: String, val latin: String, val tr: String, val joins: Boolean = true)

    val LETTERS = listOf(
        Letter("ا", "أَلِف", "Alif", "Elif", false), Letter("ب", "بَاء", "Ba", "Be"), Letter("ت", "تَاء", "Ta", "Te"),
        Letter("ث", "ثَاء", "Tha", "Se"), Letter("ج", "جِيم", "Jim", "Cim"), Letter("ح", "حَاء", "Ḥa", "Ha"),
        Letter("خ", "خَاء", "Kha", "Hı"), Letter("د", "دَال", "Dal", "Dal", false), Letter("ذ", "ذَال", "Dhal", "Zel", false),
        Letter("ر", "رَاء", "Ra", "Ra", false), Letter("ز", "زَاي", "Zay", "Ze", false), Letter("س", "سِين", "Sin", "Sin"),
        Letter("ش", "شِين", "Shin", "Şın"), Letter("ص", "صَاد", "Ṣad", "Sad"), Letter("ض", "ضَاد", "Ḍad", "Dad"),
        Letter("ط", "طَاء", "Ṭa", "Tı"), Letter("ظ", "ظَاء", "Ẓa", "Zı"), Letter("ع", "عَيْن", "ʿAyn", "Ayn"),
        Letter("غ", "غَيْن", "Ghayn", "Gayn"), Letter("ف", "فَاء", "Fa", "Fe"), Letter("ق", "قَاف", "Qaf", "Kaf"),
        Letter("ك", "كَاف", "Kaf", "Kef"), Letter("ل", "لَام", "Lam", "Lam"), Letter("م", "مِيم", "Mim", "Mim"),
        Letter("ن", "نُون", "Nun", "Nun"), Letter("و", "وَاو", "Waw", "Vav", false), Letter("ه", "هَاء", "Ha", "He"),
        Letter("ي", "يَاء", "Ya", "Ye"),
    )

    /** Harekeler: örnek (be harfiyle) ve adının anahtarı */
    val HARAKAT = listOf("بَ" to "fatha", "بِ" to "kasra", "بُ" to "damma", "بْ" to "sukun", "بّ" to "shadda", "بً بٍ بٌ" to "tanwin")

    private const val ZWJ = "\u200D"

    /** Tek, başta, ortada, sonda; sonrakine bitişmeyen harfin başta ve ortada biçimi tek/sonda biçimiyle aynı */
    fun forms(l: Letter): List<String> = listOf(l.ch, if (l.joins) l.ch + ZWJ else l.ch, if (l.joins) ZWJ + l.ch + ZWJ else ZWJ + l.ch, ZWJ + l.ch)

    /** Arayüzde gösterilen ad: Türkçe ve Azericede Türkçe elifba adları, Arap harfli dillerde yalnız Arapça ad */
    fun name(l: Letter): String? = when (Strings.lang) {
        "tr", "az" -> l.tr
        "ar", "ur", "fa" -> null
        else -> l.latin
    }
}

@Composable
fun ElifbaScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var tts by remember { mutableStateOf<android.speech.tts.TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: android.speech.tts.TextToSpeech? = null
        engine = android.speech.tts.TextToSpeech(context) { ok -> if (ok == android.speech.tts.TextToSpeech.SUCCESS) tts = engine }
        onDispose { engine?.stop(); engine?.shutdown() }
    }
    fun say(text: String) {
        val t = tts ?: return
        t.stop(); t.setLanguage(java.util.Locale("ar")); t.setSpeechRate(0.7f)
        t.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "elifba")
    }
    var sel by remember { mutableIntStateOf(0) }
    val l = Elifba.LETTERS[sel]
    Column(Modifier.fillMaxSize()) {
        SubBar(L("elifba.title"), onBack, showTitle = false)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Seçili harf: büyük harf, adı, dört biçimi, dinle
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.ch, color = Theme.c.ink, fontSize = 72.sp, fontFamily = AppFonts.arabic, modifier = Modifier.padding(end = 16.dp))
                    Column(Modifier.weight(1f)) {
                        Elifba.name(l)?.let { Text(it, color = Theme.c.text, fontSize = 26.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium) }
                        Text(l.ar, color = Theme.c.muted, fontSize = 22.sp, fontFamily = AppFonts.arabic)
                    }
                    Row(Modifier.clip(RoundedCornerShape(50)).clickable(enabled = tts != null) { say(l.ar) }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, L("dua.listenAr"), tint = Theme.c.accent, modifier = Modifier.size(26.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val labels = listOf("elifba.isolated", "elifba.initial", "elifba.medial", "elifba.final")
                    Elifba.forms(l).zip(labels).forEach { (f, k) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Theme.c.surface2).padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(f, color = Theme.c.ink, fontSize = 34.sp, fontFamily = AppFonts.arabic)
                            Text(L(k), color = Theme.c.muted, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
                        }
                    }
                }
                if (!l.joins) Text(L("elifba.noJoin"), Modifier.padding(top = 8.dp), color = Theme.c.muted, fontSize = 13.sp)
            }
            Text(L("elifba.note"), color = Theme.c.muted, fontSize = 13.sp)
            // Harf ızgarası: Arapça okuma sırasıyla sağdan sola
            AppCard {
                Elifba.LETTERS.indices.chunked(7).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.reversed().forEach { i ->
                            val on = i == sel
                            Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (on) Theme.c.accent else Theme.c.surface2)
                                .clickable { sel = i; say(Elifba.LETTERS[i].ar) }, contentAlignment = Alignment.Center) {
                                Text(Elifba.LETTERS[i].ch, color = if (on) Theme.c.onAccent else Theme.c.ink, fontSize = 28.sp, fontFamily = AppFonts.arabic)
                            }
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                }
            }
            // Harekeler
            Text(L("elifba.harakat"), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
            AppCard {
                Elifba.HARAKAT.forEach { (ex, key) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = tts != null) { say(ex.substringBefore(' ')) }
                        .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(L("elifba.h.$key"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                        Text(ex, color = Theme.c.ink, fontSize = 30.sp, fontFamily = AppFonts.arabic)
                    }
                }
            }
        }
    }
}
