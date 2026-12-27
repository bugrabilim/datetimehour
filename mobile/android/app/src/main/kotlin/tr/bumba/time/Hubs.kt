package tr.bumba.time

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/*
 * Birleşen sayfalar (25 Aralık 2026 sadeleştirmesi, patronun onayı): dualar, Esmaü'l-Hüsna ve hadis tek "Dualar ve
 * okumalar" sayfasında üç sekme; zikir/hatim halkaları ve gruplar tek "Gruplar" sayfasında iki sekme (halkalar yalnız
 * Vakitler gösterilen dillerde ya da Vakitler açıkken).
 */

@Composable
private fun Tabs(tabs: List<Pair<String, String>>, sel: String, onSel: (String) -> Unit) {
    SoftSegmentedRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        for ((id, title) in tabs) SoftSegment(sel == id, { onSel(id) }) { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** Dualar · Esma · Hadis */
@Composable
fun ReadingsScreen(start: String = "duas", onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(start) }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        SubBar(L("readings.title"), onBack = onBack, showTitle = false)
        Tabs(listOf("duas" to L("dua.title"), "esma" to L("esma.title"), "hadith" to L("hadith.title")), tab) { tab = it }
        Box(Modifier.weight(1f)) {
            when (tab) {
                "esma" -> EsmaScreen(showBar = false, onBack = onBack)
                "hadith" -> HadithScreen(showBar = false, onBack = onBack)
                else -> DuasScreen(showBar = false, onBack = onBack)
            }
        }
    }
}

/** Gruplar · Halkalar */
@Composable
fun GroupsHub(start: String = "groups", onBack: () -> Unit) {
    val circles = Onboarding.prayerShown || Features.isOn(Tab.PRAYER)
    var tab by rememberSaveable { mutableStateOf(if (circles) start else "groups") }
    Column(Modifier.fillMaxSize()) {
        SubBar(L("group.title"), onBack = onBack, showTitle = false)
        if (circles) Tabs(listOf("groups" to L("group.title"), "circles" to L("circle.title")), tab) { tab = it }
        Box(Modifier.weight(1f)) {
            if (tab == "circles") CirclesScreen({ onBack() }, showBar = false) { Nav.tool("account") }
            else GroupsScreen({ onBack() }, showBar = false) { Nav.tool("account") }
        }
    }
}
