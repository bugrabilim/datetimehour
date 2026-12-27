package tr.bumba.time

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/*
 * İbadet bölümü (30 Ekim 2026, sahibin isteği: rakip analizinde "bilerek yok" denenleri yap): Kur'an (Tanzil Arapça
 * metni + İngilizce Pickthall meali, Türkçe için Diyanet meal sitesine bağlantı), dualar, zikirmatik, namaz ve oruç
 * takibi, zekât hesaplama. Vakitler › İbadet. Veriler yalnız telefonda; rozet bilerek yok (inanç ele vermemek için).
 * iOS'taki Religion.swift ile aynı anahtarlar ve biçimler.
 */

object Quran {
    class Sura(val no: Int, val ar: String, val tname: String, val en: String, val tr: String, val mecca: Boolean, val ayas: Int, val start: Int) {
        /** Arayüz dilinde ad */
        val title: String get() = when (Strings.lang) { "tr", "az" -> tr; "ar", "fa", "ur" -> ar; else -> tname }
    }

    lateinit var suras: List<Sura>
        private set
    lateinit var juz: List<Pair<Int, Int>>
        private set
    private var arabic: List<String> = emptyList()
    private var english: List<String> = emptyList()
    private var latin: List<String> = emptyList()

    fun load(c: Context) {
        if (::suras.isInitialized) return
        fun read(name: String) = c.assets.open(name).bufferedReader().use { it.readText() }
        val meta = JSONObject(read("quran-meta.json"))
        val s = meta.getJSONArray("suras")
        suras = (0 until s.length()).map { i ->
            val r = s.getJSONArray(i)
            Sura(i + 1, r.getString(0), r.getString(1), r.getString(2), r.getString(3), r.getString(4) == "M", r.getInt(5), r.getInt(6))
        }
        val j = meta.getJSONArray("juz")
        juz = (0 until j.length()).map { j.getJSONArray(it).let { r -> r.getInt(0) to r.getInt(1) } }
        arabic = read("quran-ar.txt").lineSequence().take(6236).toList()
        english = read("quran-en.txt").lineSequence().take(6236).toList()
        latin = read("quran-tl.txt").lineSequence().take(6236).toList()
    }

    fun ar(sura: Int, aya: Int) = arabic[suras[sura - 1].start + aya - 1]
    fun en(sura: Int, aya: Int) = english[suras[sura - 1].start + aya - 1]
    /** Latin okunuş (Tanzil, 27 Aralık 2026) */
    fun tl(sura: Int, aya: Int) = latin[suras[sura - 1].start + aya - 1]

    /** Tecvit görünümü (27 Aralık 2026, namaz rakip analizi B4): Tanzil Osmanlı hattı ve cpfair/quran-tajweed işaretleri
     *  (CC BY 4.0; konumlar gen-religion.mjs'de güncel metne taşınır). Ayet başına [kural, başlangıç, bitiş, …] */
    private var uthmani: List<String> = emptyList()
    private var tajweed: List<IntArray> = emptyList()
    fun loadTajweed(c: Context) {
        if (uthmani.isNotEmpty()) return
        runCatching {
            uthmani = c.assets.open("quran-uth.txt").bufferedReader().use { it.readText() }.lineSequence().take(6236).toList()
            val a = JSONArray(c.assets.open("tajweed.json").bufferedReader().use { it.readText() })
            tajweed = (0 until a.length()).map { i -> a.getJSONArray(i).let { r -> IntArray(r.length()) { r.getInt(it) } } }
        }
    }
    fun uth(sura: Int, aya: Int) = uthmani.getOrNull(suras[sura - 1].start + aya - 1) ?: ar(sura, aya)
    fun tajweedMarks(sura: Int, aya: Int): IntArray = tajweed.getOrNull(suras[sura - 1].start + aya - 1) ?: IntArray(0)

    /** Diyanet'in meal sitesinde ayet */
    fun diyanetUrl(sura: Int, aya: Int) = "https://kuran.diyanet.gov.tr/kuran?sure=$sura&ayet=$aya&mode=kuran-meal"

    /** Arayüz dilinde resmî meal sitesi (10 Kasım 2026): Türkçe ve Azerice Diyanet, Endonezce Kemenag; diğer dillerde yok */
    /** 26 Aralık 2026 (Ramazan rakip analizi #18): Urduca, Bengalce, Fransızca ve Rusçada Quran.com'un o dildeki sayfası */
    val mealSite: String? get() = when (Strings.lang) { "tr", "az" -> "diyanet"; "id" -> "kemenag"; "ur", "bn", "fr", "ru", "ms", "uz", "kk" -> "qurancom"; else -> null }

    /** Meal sitesinde ayet aralığı (Kemenag: quran.kemenag.go.id/quran/per-ayat/surah/S?from=A&to=B; Quran.com: /dil/S/A-B) */
    fun mealUrl(sura: Int, aya: Int, to: Int = aya) = when (mealSite) {
        "kemenag" -> "https://quran.kemenag.go.id/quran/per-ayat/surah/$sura?from=$aya&to=$to"
        "qurancom" -> "https://quran.com/${Strings.lang}/$sura/" + (if (to > aya) "$aya-$to" else "$aya")
        else -> diyanetUrl(sura, aya)
    }
    /** Sureyi dinle (27 Aralık 2026, namaz rakip analizi B1): ses kayıtlarının hakkı okuyanlarda olduğu için uygulamada çalınmaz,
     *  resmî/yaygın sitenin sure sayfası açılır (Türkçe ve Azerice Diyanet, diğer dillerde Quran.com) */
    fun listenUrl(sura: Int) = when (Strings.lang) {
        "tr", "az" -> "https://kuran.diyanet.gov.tr/kuran?sure=$sura&ayet=1&mode=kuran-meal"
        else -> if (mealSite == "qurancom") "https://quran.com/${Strings.lang}/$sura" else "https://quran.com/$sura"
    }
    /** Ayetin tefsiri (B3): Türkçe ve Azerice Diyanet Kur'an Yolu tefsiri, Arapçada Quran.com İbn Kesir (Arapça), diğerlerinde İngilizce İbn Kesir */
    fun tafsirUrl(sura: Int, aya: Int) = when (Strings.lang) {
        "tr", "az" -> "https://kuran.diyanet.gov.tr/tefsir/sure/$sura/ayet/$aya?kaynak=1"
        "ar" -> "https://quran.com/$sura:$aya/tafsirs/ar-tafsir-ibn-kathir"
        else -> "https://quran.com/$sura:$aya/tafsirs/en-tafisr-ibn-kathir"
    }
    /** Kelime kelime anlam (B5): açık lisanslı kelime meali yok; Quranic Arabic Corpus'un ayet sayfası (İngilizce) */
    fun wordsUrl(sura: Int, aya: Int) = "https://corpus.quran.com/wordbyword.jsp?chapter=$sura&verse=$aya"
    /** Meal bağlantısının adı ("quran.diyanet", "quran.kemenag", "quran.qurancom") ve dua kaynağı ("dua.…Ref") */
    val mealKey: String get() = when (mealSite) { "kemenag" -> "kemenag"; "qurancom" -> "qurancom"; else -> "diyanet" }

    /** Kaldığım yer "sure:ayet" */
    var bookmark: Pair<Int, Int>?
        get() = Prefs.store.getString("quran.bookmark", null)?.split(":")?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 2 }?.let { it[0] to it[1] }
        set(v) = Prefs.store.edit().putString("quran.bookmark", v?.let { "${it.first}:${it.second}" }).apply()
}

private fun openUrl(c: Context, url: String) {
    runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun RtlText(text: androidx.compose.ui.text.AnnotatedString, size: Int, modifier: Modifier = Modifier, color: Color = Theme.c.ink) {
    Text(text, modifier.fillMaxWidth(), color = color, fontSize = size.sp, lineHeight = (size * 1.9).sp, fontFamily = AppFonts.arabic,
        textAlign = TextAlign.Right, style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Rtl))
}

/** Tecvit renk grupları: kural sırası gen-religion.mjs TJ_RULES ile aynı */
object Tajweed {
    val GROUPS = listOf("madd", "ghunna", "idgham", "qalqala", "silent")
    fun group(rule: Int) = when (rule) { in 0..2 -> 4; in 3..7 -> 0; in 8..13 -> 1; in 14..16 -> 2; else -> 3 }
    fun color(g: Int, dark: Boolean): Color = when (g) {
        0 -> if (dark) Color(0xFFF08A80) else Color(0xFFC62828)
        1 -> if (dark) Color(0xFF7FCB83) else Color(0xFF2E7D32)
        2 -> if (dark) Color(0xFF7DB9F2) else Color(0xFF1565C0)
        3 -> if (dark) Color(0xFFCB8BDB) else Color(0xFF7B1FA2)
        else -> if (dark) Color(0xFF8C8C8C) else Color(0xFF9A9A9A)
    }
    fun styled(text: String, marks: IntArray, dark: Boolean) = androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        var i = 0
        while (i + 2 < marks.size) {
            val st = marks[i + 1].coerceIn(0, text.length); val en = marks[i + 2].coerceIn(st, text.length)
            addStyle(androidx.compose.ui.text.SpanStyle(color = color(group(marks[i]), dark)), st, en)
            i += 3
        }
    }
}

@Composable
private fun TajweedLegend(dark: Boolean, ink: Color) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Tajweed.GROUPS.forEachIndexed { g, k ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(Tajweed.color(g, dark), androidx.compose.foundation.shape.CircleShape))
                Text(" " + L("quran.tj.$k"), color = ink, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun RtlText(text: String, size: Int, modifier: Modifier = Modifier, color: Color = Theme.c.ink) {
    Text(text, modifier.fillMaxWidth(), color = color, fontSize = size.sp, lineHeight = (size * 1.9).sp, fontFamily = AppFonts.arabic,
        textAlign = TextAlign.Right, style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.Rtl))
}

/** Kur'an: sure listesi, cüz, kaldığım yerden devam */
@Composable
fun QuranScreen(initial: Int? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    remember { Quran.load(context) }
    // Tümü'ndeki aramadan bir sure seçildiyse doğrudan o sure açılır
    var open by remember { mutableStateOf<Pair<Int, Int>?>(initial?.takeIf { it in 1..114 }?.let { it to 1 }) }
    open?.let { (s, a) ->
        BackHandler { open = null }
        SuraScreen(s, a) { open = null }
        return
    }
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        SubBar(L("quran.title"), onBack = onBack, showTitle = false)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                // Mihrap kemeri ve hatem şeridi (doğal tasarım madde 15)
                ArchBanner(Modifier.fillMaxWidth().height(56.dp).padding(bottom = 6.dp), Theme.c.gold, 0.22f)
                HatimCard()
                Spacer(Modifier.height(6.dp))
                Quran.bookmark?.let { (s, a) ->
                    AppCard(Modifier.clickable { open = s to a }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Bookmark, null, tint = Theme.c.accent)
                            Text("  " + T("quran.continue", Quran.suras[s - 1].title, a), Modifier.weight(1f), color = Theme.c.text)
                        }
                    }
                }
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 6.dp), singleLine = true,
                    placeholder = { Text(L("quran.search")) })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((i, j) in Quran.juz.withIndex()) {
                        Text(T("quran.juz", i + 1),
                            Modifier.background(Theme.c.surface2, RoundedCornerShape(50)).clickable { open = j }.padding(horizontal = 10.dp, vertical = 6.dp),
                            color = Theme.c.text, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            val q = query.trim().lowercase()
            val list = Quran.suras.filter { q.isEmpty() || it.tr.lowercase().contains(q) || it.tname.lowercase().contains(q) || it.ar.contains(q) || it.no.toString() == q }
            itemsIndexed(list) { _, s ->
                Row(
                    Modifier.fillMaxWidth().background(Theme.c.surface, RoundedCornerShape(12.dp)).clickable { open = s.no to 1 }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ltr { Text("${s.no}", Modifier.width(34.dp), color = Theme.c.accent, fontWeight = FontWeight.SemiBold, style = Tnum) }
                    Column(Modifier.weight(1f)) {
                        Text(s.title, color = Theme.c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(T("quran.suraInfo", s.ayas, L(if (s.mecca) "quran.mecca" else "quran.medina")), color = Theme.c.muted, fontSize = 12.sp)
                    }
                    Text(s.ar, color = Theme.c.ink, fontSize = 22.sp, fontFamily = AppFonts.arabic)
                }
            }
            item { QuranCredits(); Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun QuranCredits() {
    val context = LocalContext.current
    Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(L("quran.credit"), color = Theme.c.muted, fontSize = 12.sp)
        Text("tanzil.net", Modifier.clickable { openUrl(context, "https://tanzil.net") }, color = Theme.c.accent, fontSize = 12.sp)
        Text("kuran.diyanet.gov.tr", Modifier.clickable { openUrl(context, "https://kuran.diyanet.gov.tr") }, color = Theme.c.accent, fontSize = 12.sp)
        Text(L("quran.tjCredit"), color = Theme.c.muted, fontSize = 12.sp)
        Text("github.com/cpfair/quran-tajweed", Modifier.clickable { openUrl(context, "https://github.com/cpfair/quran-tajweed") }, color = Theme.c.accent, fontSize = 12.sp)
        if (Quran.mealSite == "kemenag") {
            Text(L("quran.creditKemenag"), color = Theme.c.muted, fontSize = 12.sp)
            Text("quran.kemenag.go.id", Modifier.clickable { openUrl(context, "https://quran.kemenag.go.id") }, color = Theme.c.accent, fontSize = 12.sp)
        }
        if (Quran.mealSite == "qurancom") {
            Text(L("quran.creditQurancom"), color = Theme.c.muted, fontSize = 12.sp)
            Text("quran.com", Modifier.clickable { openUrl(context, "https://quran.com/${Strings.lang}") }, color = Theme.c.accent, fontSize = 12.sp)
        }
    }
}

/** Sure okuma: Arapça metin, isteğe bağlı İngilizce meal, Diyanet meal bağlantısı; ayete dokununca kaldığım yer */
@Composable
fun SuraScreen(sura: Int, startAya: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val s = Quran.suras[sura - 1]
    var size by remember { mutableIntStateOf(Prefs.store.getInt("quran.size", 24)) }
    var showEn by remember { mutableStateOf(Prefs.store.getBoolean("quran.en", Strings.lang == "en" || Strings.lang == "de")) }
    var showTl by remember { mutableStateOf(Prefs.store.getBoolean("quran.tl", false)) }
    var showTj by remember { mutableStateOf(Prefs.store.getBoolean("quran.tajweed", false)) }
    if (showTj) remember { Quran.loadTajweed(context) }
    var mark by remember { mutableStateOf(Quran.bookmark) }
    var themeId by remember { mutableStateOf(QuranPlan.theme) }
    val pal = QuranPlan.palette(themeId)
    val state = rememberLazyListState()
    LaunchedEffect(sura) { if (startAya > 1) state.scrollToItem(startAya) }
    Column(Modifier.fillMaxSize().background(pal.bg)) {
        SubBar("${s.no}. ${s.title}", onBack = onBack, actions = {
            IconButton(onClick = { size = (size - 2).coerceAtLeast(16); Prefs.store.edit().putInt("quran.size", size).apply() }) {
                Icon(Icons.Filled.TextDecrease, L("quran.smaller"), tint = Theme.c.accent)
            }
            IconButton(onClick = { size = (size + 2).coerceAtMost(40); Prefs.store.edit().putInt("quran.size", size).apply() }) {
                Icon(Icons.Filled.TextIncrease, L("quran.larger"), tint = Theme.c.accent)
            }
        })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state = state, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                QuranReadingOptions { themeId = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L("quran.showEn"), Modifier.weight(1f), color = pal.ink, fontSize = 14.sp)
                    SoftSwitch(showEn, { showEn = it; Prefs.store.edit().putBoolean("quran.en", it).apply() },
                        colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L("quran.showTl"), Modifier.weight(1f), color = pal.ink, fontSize = 14.sp)
                    SoftSwitch(showTl, { showTl = it; Prefs.store.edit().putBoolean("quran.tl", it).apply() },
                        colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
                }
                TextButton(onClick = { openUrl(context, Quran.listenUrl(sura)) }) {
                    Icon(Icons.Filled.PlayArrow, null, tint = Theme.c.accent, modifier = Modifier.size(18.dp))
                    Text(" " + L("quran.listen"), color = Theme.c.accent)
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Theme.c.accent, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L("quran.tajweed"), Modifier.weight(1f), color = pal.ink, fontSize = 14.sp)
                    SoftSwitch(showTj, { showTj = it; Prefs.store.edit().putBoolean("quran.tajweed", it).apply() },
                        colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
                }
                if (showTj) TajweedLegend(pal.bg.luminance() < 0.4f, pal.ink)
                if (Quran.mealSite != null) {
                    TextButton(onClick = { openUrl(context, Quran.mealUrl(sura, 1, s.ayas)) }) {
                        Text(L("quran.${Quran.mealKey}"), color = Theme.c.accent)
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Theme.c.accent, modifier = Modifier.size(16.dp))
                    }
                }
            }
            items(s.ayas) { i ->
                val a = i + 1
                val marked = mark == (sura to a)
                Column(
                    Modifier.fillMaxWidth()
                        .background(if (marked) pal.accentSoft else pal.card, RoundedCornerShape(12.dp))
                        .clickable { QuranPlan.setBookmark(sura, a); mark = sura to a }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Ltr { Text("$sura:$a", color = Theme.c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, style = Tnum) }
                        if (marked) Icon(Icons.Filled.Bookmark, L("quran.bookmark"), tint = Theme.c.accent, modifier = Modifier.padding(start = 6.dp).size(14.dp))
                        Spacer(Modifier.weight(1f))
                        Text(L("quran.words"), Modifier.clickable { openUrl(context, Quran.wordsUrl(sura, a)) }.padding(horizontal = 6.dp), color = Theme.c.accent, fontSize = 12.sp)
                        Text(L("quran.tafsir"), Modifier.clickable { openUrl(context, Quran.tafsirUrl(sura, a)) }.padding(horizontal = 6.dp), color = Theme.c.accent, fontSize = 12.sp)
                        if (Quran.mealSite != null) {
                            Text(L("quran.meal"), Modifier.clickable { openUrl(context, Quran.mealUrl(sura, a)) }.padding(start = 6.dp), color = Theme.c.accent, fontSize = 12.sp)
                        }
                    }
                    if (showTj) RtlText(Tajweed.styled(Quran.uth(sura, a), Quran.tajweedMarks(sura, a), pal.bg.luminance() < 0.4f), size, color = pal.ink)
                    else RtlText(Quran.ar(sura, a), size, color = pal.ink)
                    if (showTl) Ltr { Text(Quran.tl(sura, a), color = pal.ink, fontSize = 15.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic) }
                    if (showEn) Text(Quran.en(sura, a), color = pal.muted, fontSize = 14.sp)
                }
            }
            item { QuranCredits() }
        }
    }
}

/** Dualar (Kur'an'dan olanlar Tanzil metninden) */
object Duas {
    class Dua(val id: String, val title: String, val whenText: String, val ar: String, val okunus: String, val mean: String?, val refs: List<String>, val cats: List<String> = emptyList())
    val CATS = listOf("prayer", "faith", "quran", "family", "forgiveness", "daily", "ramadan")

    /** Favoriler (`dua.favs`, virgülle) */
    var favs: Set<String>
        get() = Prefs.store.getString("dua.favs", "")!!.split(",").filter { it.isNotBlank() }.toSet()
        set(v) = Prefs.store.edit().putString("dua.favs", v.joinToString(",")).apply()

    fun load(c: Context): List<Dua> = runCatching {
        val a = JSONArray(c.assets.open("duas.json").bufferedReader().use { it.readText() })
        val lang = Strings.lang
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val mean = o.getJSONObject("mean")
            val refs = o.optJSONArray("refs")?.let { r -> (0 until r.length()).map { r.getString(it) } } ?: emptyList()
            // Anlam: arayüz dilinde; Kur'an'dan olanlarda İngilizce meal (tr/az'da Diyanet bağlantısı), Arapça yazılı dillerde (ar, fa, ur) yok
            val m = when {
                lang == "ar" -> null
                refs.isNotEmpty() -> if (lang !in listOf("tr", "az", "ar", "fa", "ur")) mean.optString("en") else null
                else -> mean.optString(lang).ifEmpty { mean.optString("en") }
            }
            val cats = o.optJSONArray("cat")?.let { r -> (0 until r.length()).map { r.getString(it) } } ?: emptyList()
            Dua(o.getString("id"), o.getJSONObject("title").getString(lang), o.getJSONObject("when").getString(lang),
                o.getString("ar"), o.optString("okunus"), m, refs, cats)
        }
    }.getOrDefault(emptyList())
}

@Composable
fun DuasScreen(showBar: Boolean = true, onBack: () -> Unit) {
    val context = LocalContext.current
    val duas = remember { Duas.load(context) }
    // Sesle okuma (4 Kasım 2026, sahibin isteği): telefonun konuşma sesiyle Arapçası ve anlamı; insan sesi kaydı değil
    var tts by remember { mutableStateOf<android.speech.tts.TextToSpeech?>(null) }
    var playing by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        var engine: android.speech.tts.TextToSpeech? = null
        engine = android.speech.tts.TextToSpeech(context) { ok ->
            if (ok == android.speech.tts.TextToSpeech.SUCCESS) {
                engine?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { if (playing == id) playing = null }
                    @Deprecated("Deprecated in Java") override fun onError(id: String?) { if (playing == id) playing = null }
                })
                tts = engine
            }
        }
        onDispose { engine?.stop(); engine?.shutdown() }
    }
    fun speak(key: String, text: String, arabic: Boolean) {
        val t = tts ?: return
        t.stop()
        if (playing == key) { playing = null; return }
        val r = t.setLanguage(if (arabic) java.util.Locale("ar") else Strings.locale)
        if (!arabic && r < android.speech.tts.TextToSpeech.LANG_AVAILABLE && Strings.lang == "az") t.setLanguage(java.util.Locale("tr"))
        t.setSpeechRate(if (arabic) 0.8f else 0.95f)
        playing = key
        t.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, key)
    }
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("all") }
    var favs by remember { mutableStateOf(Duas.favs) }
    val today = LocalDate.now()
    // Ramazan'da günün duası: Kur'an'daki dualardan sırayla (2. analiz #69)
    val ramadanDay = AppData.ramadans.firstOrNull { today in it }?.let { java.time.temporal.ChronoUnit.DAYS.between(it.start, today).toInt() + 1 }
    val quranDuas = duas.filter { it.refs.isNotEmpty() }
    Column(Modifier.fillMaxSize()) {
        if (showBar) SubBar(L("dua.title"), onBack = onBack, showTitle = false)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Mihrap kemeri ve hatem şeridi (doğal tasarım madde 15)
            ArchBanner(Modifier.fillMaxWidth().height(50.dp), Theme.c.gold, 0.22f)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(L("dua.search")) })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in listOf("all", "fav") + Duas.CATS) {
                    val on = c == cat
                    Text(L("dua.cat.$c"), Modifier.background(if (on) Theme.c.accent else Theme.c.surface2, RoundedCornerShape(50))
                        .clickable { cat = c }.padding(horizontal = 12.dp, vertical = 7.dp), color = if (on) Color.White else Theme.c.text, fontSize = 14.sp)
                }
            }
            if (ramadanDay != null && quranDuas.isNotEmpty() && query.isBlank() && cat == "all") {
                val d = quranDuas[(ramadanDay - 1) % quranDuas.size]
                AppCard(background = Theme.c.accentSoft) {
                    SectionTitle(T("dua.ramadanDay", ramadanDay))
                    Text(d.title, color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    RtlText(d.ar, 22)
                    Text(L("dua.ramadanNote"), color = Theme.c.muted, fontSize = 12.sp)
                }
            }
            val q = query.trim().lowercase()
            val list = duas.filter { d ->
                (cat == "all" || (cat == "fav" && d.id in favs) || cat in d.cats) &&
                    (q.isEmpty() || listOf(d.title, d.whenText, d.okunus, d.mean ?: "", d.ar).any { it.lowercase().contains(q) })
            }
            if (list.isEmpty()) Text(L("dua.empty"), color = Theme.c.muted, fontSize = 14.sp)
            for (d in list) AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.title, Modifier.weight(1f), color = Theme.c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    val fav = d.id in favs
                    IconButton(onClick = { favs = if (fav) favs - d.id else favs + d.id; Duas.favs = favs }) {
                        Icon(if (fav) Icons.Filled.Star else Icons.Filled.StarBorder, L(if (fav) "dua.unfav" else "dua.fav"), tint = Theme.c.accent)
                    }
                }
                Text(d.whenText, color = Theme.c.muted, fontSize = 12.sp)
                RtlText(d.ar, 22)
                if (Strings.lang == "tr" || Strings.lang == "az") Text(d.okunus, color = Theme.c.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                d.mean?.let { Text(it, color = Theme.c.muted, fontSize = 14.sp) }
                // Sesle okuma: Arapçası ve anlamı
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    for ((key, text, arabic) in listOfNotNull(Triple("${d.id}-ar", d.ar, true), d.mean?.let { Triple("${d.id}-mean", it, false) })) {
                        val on = playing == key
                        Row(Modifier.clickable(enabled = tts != null) { speak(key, text, arabic) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (on) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp, null, tint = Theme.c.accent, modifier = Modifier.size(20.dp))
                            Text(" " + if (on) L("dua.stop") else L(if (arabic) "dua.listenAr" else "dua.listenMean"),
                                color = Theme.c.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                if (d.refs.isNotEmpty() && Quran.mealSite != null) {
                    for (r in d.refs) {
                        val (s, a) = r.split(":").map { it.toInt() }
                        Text(T("dua.${Quran.mealKey}Ref", r), Modifier.clickable { openUrl(context, Quran.mealUrl(s, a)) }, color = Theme.c.accent, fontSize = 13.sp)
                    }
                }
            }
            Text(L("dua.note"), color = Theme.c.muted, fontSize = 12.sp)
            Text(L("dua.voiceNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
    }
}

/** Zikirmatik: sayaç, hedef, namaz sonrası tesbihat (33 + 33 + 33) */
object Zikir {
    class Kind(val id: String, val ar: String)
    val KINDS = listOf(
        Kind("subhanallah", "سُبْحَانَ اللَّهِ"), Kind("elhamdulillah", "الْحَمْدُ لِلَّهِ"), Kind("allahuekber", "اللَّهُ أَكْبَرُ"),
        Kind("tevhid", "لَا إِلَهَ إِلَّا اللَّهُ"), Kind("istigfar", "أَسْتَغْفِرُ اللَّهَ"), Kind("salavat", "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ"),
        Kind("free", ""),
    )
    val TARGETS = listOf(33, 99, 100, 500, 1000, 0)
    /** Tesbihat sırası: her biri 33 */
    val TESBIHAT = listOf("subhanallah", "elhamdulillah", "allahuekber")

    fun name(id: String) = L("zikir.kind.$id")

    /** Tesbihatta sayaca göre o anki zikir ve bitip bitmediği (99'da biter) */
    fun tesbihatStep(count: Int): Pair<String, Boolean> =
        TESBIHAT[minOf(count / 33, 2)] to (count >= 99)
}

/** Kendi zikirleri (`zikir.custom`: [{id, n, a}], en çok 20; 2. analiz #70) */
object ZikirCustom {
    data class Item(val id: String, val name: String, val ar: String)
    fun load(): List<Item> = runCatching {
        val a = JSONArray(Prefs.store.getString("zikir.custom", "[]"))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> Item(o.getString("id"), o.getString("n"), o.optString("a")) } }
    }.getOrDefault(emptyList())
    fun save(l: List<Item>) = Prefs.store.edit().putString("zikir.custom",
        JSONArray(l.takeLast(20).map { JSONObject().put("id", it.id).put("n", it.name).put("a", it.ar) }).toString()).apply()
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ZikirScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val sp = Prefs.store
    var custom by remember { mutableStateOf(ZikirCustom.load()) }
    var kind by remember { mutableStateOf(sp.getString("zikir.kind", "subhanallah") ?: "subhanallah") }
    var target by remember { mutableIntStateOf(sp.getInt("zikir.target", 33)) }
    var tesbihat by remember { mutableStateOf(sp.getBoolean("zikir.tesbihat", false)) }
    var count by remember { mutableIntStateOf(sp.getInt("zikir.count", 0)) }
    var total by remember { mutableIntStateOf(sp.getInt("zikir.total", 0)) }
    var beads by remember { mutableStateOf(sp.getBoolean("zikir.beads", false)) }
    var shakeUndo by remember { mutableStateOf(sp.getBoolean("zikir.shake", false)) }
    val today = LocalDate.now().toString()
    var todayCount by remember { mutableIntStateOf(sp.getString("zikir.today", "")?.split("|")?.takeIf { it.size == 2 && it[0] == today }?.get(1)?.toIntOrNull() ?: 0) }
    var confirm by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    fun save() {
        sp.edit().putString("zikir.kind", kind).putInt("zikir.target", target).putBoolean("zikir.tesbihat", tesbihat)
            .putInt("zikir.count", count).putInt("zikir.total", total).putString("zikir.today", "$today|$todayCount")
            .putBoolean("zikir.beads", beads).putBoolean("zikir.shake", shakeUndo).apply()
    }
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    fun buzz(strong: Boolean) {
        if (Build.VERSION.SDK_INT >= 29) runCatching {
            vibrator?.vibrate(VibrationEffect.createPredefined(if (strong) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK))
        }
    }
    fun undo() { if (count > 0) { count--; total = maxOf(0, total - 1); todayCount = maxOf(0, todayCount - 1); buzz(false); save() } }
    // Sallayınca bir geri al (isteğe bağlı; ivmeölçer 2,3 g üstü, 1 sn bekleme)
    if (shakeUndo) androidx.compose.runtime.DisposableEffect(Unit) {
        val sm = context.getSystemService(android.hardware.SensorManager::class.java)
        var last = 0L
        val l = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(e: android.hardware.SensorEvent) {
                val g = kotlin.math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / 9.81f
                val t = System.currentTimeMillis()
                if (g > 2.3f && t - last > 1000) { last = t; undo() }
            }
            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
        }
        sm?.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(l, it, android.hardware.SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm?.unregisterListener(l) }
    }
    val kinds: List<Pair<String, String>> = Zikir.KINDS.map { it.id to it.ar } + custom.map { it.id to it.ar }
    fun nameOf(id: String) = custom.firstOrNull { it.id == id }?.name ?: Zikir.name(id)
    if (kinds.none { it.first == kind }) kind = "subhanallah"
    val (stepKind, done) = if (tesbihat) Zikir.tesbihatStep(count) else kind to (target > 0 && count >= target)
    val shownAr = kinds.firstOrNull { it.first == stepKind }?.second.orEmpty()
    fun switchKind(dir: Int) {
        if (tesbihat) return
        val i = kinds.indexOfFirst { it.first == kind }
        kind = kinds[(i + dir + kinds.size) % kinds.size].first; count = 0; save()
    }
    Column(Modifier.fillMaxSize()) {
        // Tesbih görünümü ve sallayınca geri al "Daha fazla" menüsünde (25 Aralık 2026 sadeleştirmesi)
        SubBar(L("zikir.title"), onBack = onBack, showTitle = false) {
            MoreMenu(listOf(
                ((if (beads) "✓ " else "") + L("zikir.beads")) to { beads = !beads; save() },
                ((if (shakeUndo) "✓ " else "") + L("zikir.shakeUndo")) to { shakeUndo = !shakeUndo; save() },
            ))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L("zikir.tesbihat"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                SoftSwitch(tesbihat, { tesbihat = it; count = 0; save() }, colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
            }
            if (!tesbihat) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((id, _) in kinds) {
                        val on = id == kind
                        Text(nameOf(id),
                            Modifier.background(if (on) Theme.c.accent.copy(alpha = 0.22f) else Theme.c.surface2, RoundedCornerShape(50))
                                .combinedClickable(onClick = { kind = id; count = 0; save() },
                                    onLongClick = { if (custom.any { it.id == id }) deleting = id })
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            color = if (on) Theme.c.accent else Theme.c.text, fontSize = 14.sp)
                    }
                    Text("+ " + L("zikir.add"), Modifier.background(Theme.c.surface2, RoundedCornerShape(50)).clickable { adding = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp), color = Theme.c.accent, fontSize = 14.sp)
                }
                ChoiceRow(L("zikir.target"), if (target == 0) L("zikir.noTarget") else "$target",
                    Zikir.TARGETS.map { it to (if (it == 0) L("zikir.noTarget") else "$it") }) { target = it; save() }
            }
            if (shownAr.isNotEmpty()) Text(shownAr, color = Theme.c.ink, fontSize = 30.sp, textAlign = TextAlign.Center)
            Text(nameOf(stepKind), color = Theme.c.muted, fontSize = 15.sp)
            // Büyük dokunma alanı: dokun = say, uzun bas = geri al, sağa/sola kaydır = zikir değiştir
            var drag by remember { mutableStateOf(0f) }
            val beadAccent = Theme.c.accent; val beadIdle = Theme.c.surface2
            Box(
                Modifier.size(260.dp)
                    .pointerInput(tesbihat, kinds.size) {
                        detectHorizontalDragGestures(onDragEnd = {
                            if (kotlin.math.abs(drag) > 80.dp.toPx()) switchKind(if (drag < 0) 1 else -1)
                            drag = 0f
                        }) { _, d -> drag += d }
                    }
                    .background(if (beads) Color.Transparent else if (done) Theme.c.accent else Theme.c.accentSoft, CircleShape)
                    .combinedClickable(onClick = {
                        count++; total++; todayCount++
                        val (_, finished) = if (tesbihat) Zikir.tesbihatStep(count) else kind to (target > 0 && count >= target)
                        val stepEnd = tesbihat && count % 33 == 0
                        buzz(finished || stepEnd)
                        save()
                    }, onLongClick = { undo() })
                    .semantics { contentDescription = L("zikir.tap") },
                contentAlignment = Alignment.Center,
            ) {
                if (beads) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    // 33 boncuklu tesbih: çekilen boncuklar dolu, sıradaki büyük
                    val n = 33; val r = size.minDimension / 2 * 0.86f
                    val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                    val k = count % n
                    for (i in 0 until n) {
                        val a = Math.toRadians(-90.0 + i * 360.0 / n)
                        val p = androidx.compose.ui.geometry.Offset(c.x + (r * kotlin.math.cos(a)).toFloat(), c.y + (r * kotlin.math.sin(a)).toFloat())
                        drawCircle(if (i < k || (done && k == 0 && count > 0)) beadAccent else beadIdle, if (i == k) 13.dp.toPx() else 9.dp.toPx(), p)
                    }
                    drawCircle(beadAccent.copy(alpha = 0.8f), 7.dp.toPx(), androidx.compose.ui.geometry.Offset(c.x, c.y - r - 16.dp.toPx()))
                }
                Ltr {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$count", color = if (done && !beads) Color.White else Theme.c.ink, fontSize = 64.sp, fontWeight = FontWeight.Light, style = Tnum)
                        val goal = if (tesbihat) 99 else target
                        if (goal > 0) Text("/ $goal", color = if (done && !beads) Color.White else Theme.c.muted, fontSize = 16.sp, style = Tnum)
                    }
                }
            }
            if (done) Text(L("zikir.done"), color = Theme.c.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(L("zikir.undo"), false, Modifier.width(130.dp)) { undo() }
                RoundButton(L("zikir.reset"), false, Modifier.width(140.dp)) { confirm = true }
            }
            Row2(L("zikir.today"), "$todayCount")
            Row2(L("zikir.total"), "$total")
            // Açıklamalar "Nasıl çalışır?"ta (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md madde 4)
            HowItWorks(listOf(null to L("zikir.undoHint"), null to L("zikir.note")))
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        text = { Text(L("zikir.resetConfirm")) },
        confirmButton = { TextButton(onClick = { count = 0; save(); confirm = false }) { Text(L("zikir.reset"), color = DangerRed) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(L("badges.deleteNo")) } },
    )
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            text = { Text(nameOf(id)) },
            confirmButton = { TextButton(onClick = {
                custom = custom.filterNot { it.id == id }; ZikirCustom.save(custom); if (kind == id) { kind = "subhanallah"; count = 0 }; save(); deleting = null
            }) { Text(L("zikir.delete"), color = DangerRed) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(L("badges.deleteNo")) } },
        )
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        var ar by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(L("zikir.add")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(60) }, label = { Text(L("zikir.name")) }, singleLine = true)
                    OutlinedTextField(ar, { ar = it.take(120) }, label = { Text(L("zikir.arabic")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val item = ZikirCustom.Item("c" + System.currentTimeMillis(), name.trim(), ar.trim())
                    custom = custom + item; ZikirCustom.save(custom); kind = item.id; count = 0; save(); adding = false
                }) { Text(L("zikir.add"), color = Theme.c.accent) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(L("badges.deleteNo")) } },
        )
    }
}

/** Namaz ve oruç takibi: kılınan vakitler (gün gün), kaza sayaçları, Ramazan orucu */
object Tracker {
    val PRAYERS = listOf("fajr", "dhuhr", "asr", "maghrib", "isha")
    val KAZA = PRAYERS + "witr"

    private fun obj(key: String) = runCatching { JSONObject(Prefs.store.getString(key, "{}")) }.getOrDefault(JSONObject())

    fun dayMask(d: LocalDate): Int = obj("track.prayer").optInt(d.toString(), 0)
    fun setDayMask(d: LocalDate, mask: Int) {
        val o = obj("track.prayer")
        if (mask == 0) o.remove(d.toString()) else o.put(d.toString(), mask)
        Prefs.store.edit().putString("track.prayer", o.toString()).apply()
    }

    fun kaza(id: String): Int = obj("track.kaza").optInt(id, 0)
    fun setKaza(id: String, n: Int) {
        val o = obj("track.kaza").put(id, maxOf(0, n))
        Prefs.store.edit().putString("track.kaza", o.toString()).apply()
    }

    fun fasted(d: LocalDate): Boolean = obj("track.fast").optBoolean(d.toString(), false)
    fun setFasted(d: LocalDate, on: Boolean) {
        val o = obj("track.fast")
        if (on) o.put(d.toString(), true) else o.remove(d.toString())
        Prefs.store.edit().putString("track.fast", o.toString()).apply()
    }

    /** Son 7 günde kılınan vakit sayısı */
    fun weekCount(today: LocalDate) = (0..6).sumOf { Integer.bitCount(dayMask(today.minusDays(it.toLong()))) }

    fun clear() { Prefs.store.edit().remove("track.prayer").remove("track.kaza").remove("track.fast").apply(); TrackX.clearExtras() }
}

@Composable
fun TrackerScreen(onBack: () -> Unit) {
    ScreenshotWarning()
    val today = LocalDate.now()
    var day by remember { mutableStateOf(today) }
    var version by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val ramadan = remember { AppData.ramadans.firstOrNull { today in it } ?: AppData.ramadans.lastOrNull { it.endInclusive < today } ?: AppData.ramadans.firstOrNull() }
    remember { TrackX.migrate(); 0 }
    Column(Modifier.fillMaxSize()) {
        SubBar(L("track.title"), onBack = onBack, showTitle = false)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            key(version) {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { day = day.minusDays(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, L("stage.prev"), tint = Theme.c.accent) }
                        Text(Fmt.longDate(day), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        IconButton(onClick = { if (day < today) day = day.plusDays(1) }, enabled = day < today) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, L("stage.next"), tint = Theme.c.accent)
                        }
                    }
                    val mask = Tracker.dayMask(day)
                    for ((i, p) in Tracker.PRAYERS.withIndex()) {
                        val on = mask and (1 shl i) != 0
                        Row(Modifier.fillMaxWidth().clickable { Tracker.setDayMask(day, mask xor (1 shl i)); version++ }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(on, { Tracker.setDayMask(day, mask xor (1 shl i)); version++ },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = Theme.c.accent))
                            Text(L("track.prayer.$p"), color = Theme.c.text, fontSize = 16.sp)
                        }
                    }
                    Text(T("track.week", Tracker.weekCount(today)), color = Theme.c.muted, fontSize = 13.sp)
                    PauseRow { version++ }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L("track.inline"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                        SoftSwitch(TrackX.inline, { TrackX.inline = it; version++ }, colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
                    }
                }
                TrackerStatsCard(today, version)
                AppCard {
                    SectionTitle(L("track.kaza"))
                    for (k in Tracker.KAZA) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L("track.prayer.$k"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                        IconButton(onClick = { if (Tracker.kaza(k) > 0) { Tracker.setKaza(k, Tracker.kaza(k) - 1); TrackX.logKazaPrayed() }; version++ }) { Icon(Icons.Filled.Remove, L("track.kazaPrayed"), tint = Theme.c.accent) }
                        Ltr { Text("${Tracker.kaza(k)}", Modifier.width(44.dp), color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, style = Tnum) }
                        IconButton(onClick = { Tracker.setKaza(k, Tracker.kaza(k) + 1); version++ }) { Icon(Icons.Filled.Add, L("track.kazaAdd"), tint = Theme.c.accent) }
                    }
                    KazaPace()
                }
                LifetimeKazaCard { version++ }
                AppCard {
                    SectionTitle(L("track.fast"))
                    if (ramadan != null) {
                        val days = generateSequence(ramadan.start) { it.plusDays(1) }.takeWhile { it <= ramadan.endInclusive && it <= today }.toList()
                        if (days.isEmpty()) Text(T("track.fastUpcoming", Fmt.longDate(ramadan.start)), color = Theme.c.muted, fontSize = 14.sp)
                        else {
                            Text(T("track.fastCount", days.count { Tracker.fasted(it) }, days.size), color = Theme.c.text, fontSize = 15.sp)
                            Ltr {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for ((i, d) in days.withIndex()) {
                                        val on = Tracker.fasted(d)
                                        Box(Modifier.size(34.dp).background(if (on) Theme.c.accent else Theme.c.surface2, CircleShape)
                                            .clickable { Tracker.setFasted(d, !on); version++ }
                                            .semantics { contentDescription = Fmt.longDate(d) },
                                            contentAlignment = Alignment.Center) {
                                            Text("${i + 1}", color = if (on) Color.White else Theme.c.text, fontSize = 12.sp, style = Tnum)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    FastKazaRows { version++ }
                }
            }
            // Açıklamalar "Nasıl çalışır?"ta (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md madde 4)
            HowItWorks(listOf(L("track.inline") to L("track.inlineNote"), L("track.kaza") to L("track.kazaNote"), L("settings.privacy") to L("track.privacy")))
            TextButton(onClick = { confirm = true }) { Text(L("track.clear"), color = DangerRed) }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        text = { Text(L("track.clearConfirm")) },
        confirmButton = { TextButton(onClick = { Tracker.clear(); version++; confirm = false }) { Text(L("track.clear"), color = DangerRed) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(L("badges.deleteNo")) } },
    )
}

/** Zekât hesaplama: nisab 80,18 g altın (Diyanet), oran 1/40; altın fiyatını kullanıcı girer (dış servis yok) */
object Zakat {
    const val NISAB_GRAMS = 80.18
    const val STD = "zakat.std"
    /** Hesap esası (10 Kasım 2026): "diyanet" (nisab 80,18 g) ya da "baznas" (Endonezya, 85 g); seçilmediyse yer Endonezya'daysa BAZNAS */
    val std: String get() = Prefs.store.getString(STD, null) ?: if (Hijri.regionIsIndonesia()) "baznas" else "diyanet"
    fun grams(std: String): Double = if (std == "baznas") (Fitre.indonesia?.nisab ?: 85).toDouble() else NISAB_GRAMS
    val FIELDS = listOf("cash", "goldGrams", "goldPrice", "silverValue", "foreign", "trade", "receivable", "debt")

    data class Result(val net: Double, val nisab: Double?, val due: Boolean, val zakat: Double)

    fun calc(v: Map<String, Double>, grams: Double = NISAB_GRAMS): Result {
        fun g(k: String) = v[k] ?: 0.0
        val goldPrice = g("goldPrice")
        val assets = g("cash") + g("goldGrams") * goldPrice + g("silverValue") + g("foreign") + g("trade") + g("receivable")
        val net = maxOf(0.0, assets - g("debt"))
        val nisab = if (goldPrice > 0) grams * goldPrice else null
        val due = nisab != null && net >= nisab
        return Result(net, nisab, due, if (due) net / 40 else 0.0)
    }

    fun load(): Map<String, Double> = runCatching {
        val o = JSONObject(Prefs.store.getString("zakat.values", "{}"))
        FIELDS.filter { o.has(it) }.associateWith { o.getDouble(it) }
    }.getOrDefault(emptyMap())

    fun save(v: Map<String, Double>) {
        val o = JSONObject()
        for ((k, x) in v) o.put(k, x)
        Prefs.store.edit().putString("zakat.values", o.toString()).apply()
    }
}

@Composable
fun ZakatScreen(onBack: () -> Unit) {
    ScreenshotWarning()
    var values by remember { mutableStateOf(Zakat.load()) }
    val texts = remember { mutableStateOf(values.mapValues { fmtNum(it.value) }) }
    var std by remember { mutableStateOf(Zakat.std) }
    val grams = Zakat.grams(std)
    val r = Zakat.calc(values, grams)
    Column(Modifier.fillMaxSize()) {
        SubBar(L("zakat.title"), onBack = onBack, showTitle = false)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Hesap esası: Diyanet ya da BAZNAS (Endonezya)
            if (Fitre.indonesia != null) AppCard {
                SectionTitle(L("zakat.stdLabel"))
                for (s in listOf("diyanet", "baznas")) Row(Modifier.fillMaxWidth().clickable { std = s; Prefs.store.edit().putString(Zakat.STD, s).apply() }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(std == s, { std = s; Prefs.store.edit().putString(Zakat.STD, s).apply() }, colors = RadioButtonDefaults.colors(selectedColor = Theme.c.accent))
                    Text(L(if (s == "baznas") "zakat.stdBaznas" else "zakat.stdDiyanet"), color = Theme.c.text, fontSize = 15.sp)
                }
            }
            Text(L("zakat.intro"), color = Theme.c.muted, fontSize = 13.sp)
            for (f in Zakat.FIELDS) {
                OutlinedTextField(texts.value[f] ?: "", { s ->
                    val clean = s.filter { it.isDigit() || it == ',' || it == '.' }.take(14)
                    texts.value = texts.value + (f to clean)
                    val num = clean.replace(",", ".").toDoubleOrNull()
                    values = if (num == null) values - f else values + (f to num)
                    Zakat.save(values)
                }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(L("zakat.f.$f")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
            AppCard {
                Row2(L("zakat.net"), fmtMoney(r.net), bold = true)
                Row2(T("zakat.nisab", fmtNum(grams)), r.nisab?.let { fmtMoney(it) } ?: "–")
                Text(
                    when {
                        r.nisab == null -> L("zakat.needGold")
                        r.due -> L("zakat.due")
                        else -> L("zakat.notDue")
                    },
                    color = if (r.due) Theme.c.accent else Theme.c.muted, fontSize = 14.sp,
                )
                if (r.due) Row2(L("zakat.amount"), fmtMoney(r.zakat), bold = true, color = Theme.c.accent)
            }
            Text(L(if (std == "baznas") "zakat.noteBaznas" else "zakat.note"), color = Theme.c.muted, fontSize = 12.sp)
            // Zekât fitrah ve fidye (BAZNAS, Endonezya; 10 Kasım 2026)
            if (std == "baznas") Fitre.indonesia?.let { i ->
                var people by remember { mutableStateOf(1) }
                AppCard {
                    SectionTitle(L("zakat.fitrahHeading"))
                    Text(T("zakat.fitrahText", i.year, Fitre.rupiah(i.fitrah.toLong())), color = Theme.c.text, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L("zakat.fitrePeople"), Modifier.weight(1f), color = Theme.c.text, fontSize = 14.sp)
                        IconButton(onClick = { people = (people - 1).coerceIn(1, 99) }) { Icon(Icons.Filled.Remove, null, tint = Theme.c.accent) }
                        Text(people.toString(), color = Theme.c.text, fontSize = 17.sp, style = Tnum)
                        IconButton(onClick = { people = (people + 1).coerceIn(1, 99) }) { Icon(Icons.Filled.Add, null, tint = Theme.c.accent) }
                    }
                    Row2(L("zakat.fitreTotal"), Fitre.rupiah(i.fitrah.toLong() * people), bold = true, color = Theme.c.accent)
                    Text(T("zakat.fidyahText", i.year, Fitre.rupiah(i.fidyah.toLong())), color = Theme.c.muted, fontSize = 12.sp)
                }
            }
            // Fitre (rakip analizi #14): Diyanet'in açıkladığı kişi başı tutar (assets/fitre.json); 26 Aralık 2026'dan beri
            // yalnız Türkçe/Azerice arayüzde ya da yer Türkiye'deyken. Başka yerde kurumun açıkladığı tutar elle yazılır.
            val tlFitre = Strings.lang == "tr" || Strings.lang == "az" ||
                runCatching { tr.bumba.time.core.PrayerTimes.region(AppPlace.current().zone.id) == "TR" }.getOrDefault(false)
            if (std == "diyanet" && !tlFitre) {
                var people by remember { mutableStateOf(1) }
                var amountText by remember { mutableStateOf(Prefs.store.getString("zakat.fitreAmount", "") ?: "") }
                val amount = amountText.replace(",", ".").toDoubleOrNull()
                AppCard {
                    SectionTitle(L("zakat.fitreHeading"))
                    OutlinedTextField(amountText, { t ->
                        amountText = t.filter { it.isDigit() || it == ',' || it == '.' }.take(10)
                        Prefs.store.edit().putString("zakat.fitreAmount", amountText).apply()
                    }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(L("zakat.fitreAmount")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L("zakat.fitrePeople"), Modifier.weight(1f), color = Theme.c.text, fontSize = 14.sp)
                        IconButton(onClick = { people = (people - 1).coerceIn(1, 99) }) { Icon(Icons.Filled.Remove, null, tint = Theme.c.accent) }
                        Text(people.toString(), color = Theme.c.text, fontSize = 17.sp, style = Tnum)
                        IconButton(onClick = { people = (people + 1).coerceIn(1, 99) }) { Icon(Icons.Filled.Add, null, tint = Theme.c.accent) }
                    }
                    if (amount != null) Row2(L("zakat.fitreTotal"), fmtMoney(amount * people), bold = true, color = Theme.c.accent)
                    Text(L("zakat.fitreCustomNote"), color = Theme.c.muted, fontSize = 12.sp)
                }
            }
            if (std == "diyanet" && tlFitre) Fitre.info?.let { f ->
                var people by remember { mutableStateOf(1) }
                AppCard {
                    SectionTitle(L("zakat.fitreHeading"))
                    Text(T("zakat.fitreText", f.year, f.amount, Fmt.longDate(f.date)), color = Theme.c.text, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L("zakat.fitrePeople"), Modifier.weight(1f), color = Theme.c.text, fontSize = 14.sp)
                        IconButton(onClick = { people = (people - 1).coerceIn(1, 99) }) { Icon(Icons.Filled.Remove, null, tint = Theme.c.accent) }
                        Text(people.toString(), color = Theme.c.text, fontSize = 17.sp, style = Tnum)
                        IconButton(onClick = { people = (people + 1).coerceIn(1, 99) }) { Icon(Icons.Filled.Add, null, tint = Theme.c.accent) }
                    }
                    Row2(L("zakat.fitreTotal"), fmtMoney((f.amount * people).toDouble()) + " TL", bold = true, color = Theme.c.accent)
                    Text(L("zakat.fitreNote"), color = Theme.c.muted, fontSize = 12.sp)
                }
            }
        }
    }
}

/** Fitre tutarı (gen-strings, src/data/fitre.json): en son açıklanan yıl */
object Fitre {
    data class Info(val year: Int, val amount: Int, val date: java.time.LocalDate)
    /** Endonezya (BAZNAS): yıl, kişi başı fitrah ve günlük fidye (rupiah), nisab gramı */
    data class Indonesia(val year: Int, val fitrah: Int, val fidyah: Int, val nisab: Int)
    var info: Info? = null
        private set
    var indonesia: Indonesia? = null
        private set

    fun load(json: String) {
        info = try {
            val o = org.json.JSONObject(json)
            Info(o.getInt("year"), o.getInt("amount"), java.time.LocalDate.parse(o.getString("date")))
        } catch (_: Exception) { null }
        indonesia = try {
            val i = org.json.JSONObject(json).getJSONObject("id")
            Indonesia(i.getInt("year"), i.getInt("fitrah"), i.getInt("fidyah"), i.getInt("nisab"))
        } catch (_: Exception) { null }
    }

    /** "Rp 50.000" (Endonezya yazımı) */
    fun rupiah(n: Long): String = "Rp " + java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("id-ID")).format(n)
}

private fun fmtNum(x: Double) = if (x == Math.floor(x)) x.toLong().toString() else x.toString().replace(".", Strings.decimalPoint)

private fun fmtMoney(x: Double): String {
    val loc = Strings.numberLocale
    return java.text.NumberFormat.getNumberInstance(loc).apply { maximumFractionDigits = 2; minimumFractionDigits = 2 }.format(x)
}
