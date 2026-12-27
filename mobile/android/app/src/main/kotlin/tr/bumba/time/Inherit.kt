package tr.bumba.time

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tr.bumba.time.core.Inheritance

/**
 * Miras hesaplayıcı (27 Aralık 2026, namaz rakip analizi A): vefat edenin cinsiyeti, eş, çocuklar, anne-baba ve öz
 * kardeşler; klasik farz paylar ve asabe (core/Inheritance). Girdiler kaydedilmez, hiçbir yere gönderilmez.
 * iOS'taki InheritView ile aynı düzen.
 */
@Composable
fun InheritScreen(onBack: () -> Unit) {
    var estate by remember { mutableStateOf("") }
    var male by remember { mutableStateOf(true) }
    var husband by remember { mutableStateOf(false) }
    var wives by remember { mutableIntStateOf(0) }
    var sons by remember { mutableIntStateOf(0) }
    var daughters by remember { mutableIntStateOf(0) }
    var father by remember { mutableStateOf(false) }
    var mother by remember { mutableStateOf(false) }
    var brothers by remember { mutableIntStateOf(0) }
    var sisters by remember { mutableIntStateOf(0) }
    val input = Inheritance.Input(husband = !male && husband, wives = if (male) wives else 0, sons = sons, daughters = daughters,
        father = father, mother = mother, brothers = brothers, sisters = sisters)
    val result = Inheritance.compute(input)
    val amount = estate.trim().replace(" ", "").let { t ->
        // "1.234,5" ve "1234.5" ikisi de: son ayırıcı ondalık sayılır
        val last = maxOf(t.lastIndexOf(','), t.lastIndexOf('.'))
        if (last < 0) t.toDoubleOrNull() else (t.substring(0, last).replace(",", "").replace(".", "") + "." + t.substring(last + 1)).toDoubleOrNull()
    }
    Column(Modifier.fillMaxSize()) {
        SubBar(L("inherit.title"), onBack, showTitle = false)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(L("inherit.note"), color = Theme.c.muted, fontSize = 13.sp)
            OutlinedTextField(estate, { estate = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(16) }, Modifier.fillMaxWidth(),
                singleLine = true, label = { Text(L("inherit.estate")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            AppCard {
                Text(L("inherit.deceased"), color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                SoftSegmentedRow(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    SoftSegment(male, { male = true }) { Text(L("inherit.male")) }
                    SoftSegment(!male, { male = false }) { Text(L("inherit.female")) }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Theme.c.border.copy(alpha = 0.5f))
                if (male) CountRow(L("inherit.h.wives"), wives, 4) { wives = it }
                else ToggleLine(L("inherit.h.husband"), husband) { husband = it }
                CountRow(L("inherit.h.sons"), sons) { sons = it }
                CountRow(L("inherit.h.daughters"), daughters) { daughters = it }
                ToggleLine(L("inherit.h.father"), father) { father = it }
                ToggleLine(L("inherit.h.mother"), mother) { mother = it }
                CountRow(L("inherit.h.brothers"), brothers) { brothers = it }
                CountRow(L("inherit.h.sisters"), sisters) { sisters = it }
            }
            Text(L("inherit.result"), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
            AppCard {
                if (result.shares.isEmpty()) Text(L("inherit.empty"), color = Theme.c.muted, fontSize = 14.sp)
                result.shares.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(L("inherit.h.${s.heir.name.lowercase()}") + if (s.count > 1) " (${s.count})" else "", color = Theme.c.text, fontSize = 15.sp)
                            if (amount != null && s.count > 1 && s.heir != Inheritance.Heir.REST) {
                                Text(T("inherit.perPerson", money(amount * s.share.value / s.count)), color = Theme.c.muted, fontSize = 12.sp)
                            }
                        }
                        Ltr {
                            Text(s.share.toString(), Modifier.width(56.dp), color = Theme.c.muted, fontSize = 14.sp, textAlign = TextAlign.End, style = Tnum)
                        }
                        Text(pct(s.share.value), Modifier.width(64.dp), color = Theme.c.text, fontSize = 14.sp, textAlign = TextAlign.End, style = Tnum)
                        if (amount != null) Text(money(amount * s.share.value), Modifier.padding(start = 8.dp), color = Theme.c.text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold, style = Tnum)
                    }
                }
                if (result.awl) Text(L("inherit.awl"), color = Theme.c.muted, fontSize = 12.sp)
                if (result.radd) Text(L("inherit.radd"), color = Theme.c.muted, fontSize = 12.sp)
                if (result.siblingsBlocked) Text(L("inherit.blocked"), color = Theme.c.muted, fontSize = 12.sp)
            }
            HowItWorks(listOf(null to L("inherit.how1"), null to L("inherit.how2"), null to L("inherit.how3")))
        }
    }
}

/** Yüzde, bir ondalık; dilin yüzde yazımıyla (Fmt.percent tam sayı alır, "%" yerini korur) */
private fun pct(v: Double): String {
    val n = java.text.NumberFormat.getNumberInstance(Strings.numberLocale).apply { maximumFractionDigits = 1; minimumFractionDigits = 0 }.format(v * 100)
    return Fmt.percent(0).replace("0", n)
}

private fun money(x: Double): String =
    java.text.NumberFormat.getNumberInstance(Strings.numberLocale).apply { maximumFractionDigits = 2; minimumFractionDigits = 2 }.format(x)

@Composable
private fun CountRow(title: String, value: Int, max: Int = 20, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        StepButton("−", value > 0) { onChange(value - 1) }
        Text("$value", Modifier.width(36.dp), color = Theme.c.text, fontSize = 16.sp, textAlign = TextAlign.Center, style = Tnum)
        StepButton("+", value < max) { onChange(value + 1) }
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Text(label, Modifier.size(36.dp).clip(CircleShape).background(Theme.c.surface2).clickable(enabled = enabled, onClick = onClick)
        .padding(top = 4.dp), color = if (enabled) Theme.c.accent else Theme.c.muted, fontSize = 20.sp, textAlign = TextAlign.Center,
        fontWeight = FontWeight.SemiBold)
}

@Composable
private fun ToggleLine(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        SoftSwitch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
    }
}
