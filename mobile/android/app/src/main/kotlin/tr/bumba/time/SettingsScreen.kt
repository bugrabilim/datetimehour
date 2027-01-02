package tr.bumba.time

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Ayarlar (iOS'taki SettingsView): özellikler; konum ve bildirimler; uygulama rengi ve birimler; saat biçimi, ekran açık,
 * görünüm, saat ekranı. Araçlar kapalıyken rozetler ve hakkında da buradadır (başka yoldan açılmazlar).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onRoute: (String) -> Unit, group: String? = null) {
    // Üç başlık (28 Aralık 2026, soru 20; önce beşti, 2. analiz #198): Genel, Renk ve görünüm, Destek; satırda şimdiki değer,
    // uzun açıklamalar alt sayfada (penceresinde), en üstte arama
    var query by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<Pair<String, String>?>(null) }
    // Tümü'deki grup düğmesinden açılınca yalnız o grup (28 Aralık 2026)
    fun inGroup(g: String) = group == null || group == g
    fun shows(vararg keys: String): Boolean {
        val q = District.fold(query.trim())
        return q.isEmpty() || keys.any { District.fold(L(it)).contains(q) }
    }
    // Başka sayfada da duranlar ayarlardan kalktı (28 Aralık 2026, patronun kararı, soru 20): konum (Vakitler ve Hava'nın
    // sağ üstü), 24/12 (Saat görünümü), Saat grubu (saat ekranı › Daha fazla); arama onları yine bulur (AllPrefs.settings)
    val general = arrayOf("settings.notifications", "widgets.gallery", "lang.title", "settings.units",
        "settings.pressureUnit", "sync.androidTitle", "android.shortcuts.title")
    val look = arrayOf("settings.color", "settings.appearance", "fontScale.title")
    val clock = arrayOf("look.title", "home.customize", "home.editScreen", "dial.title", "night.title")
    val backup = arrayOf("sync.androidTitle", "android.shortcuts.title")
    val support = arrayOf("support.title", "support.rate", "support.share", "settings.about")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (group == null) OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(L("settings.search")) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Theme.c.muted) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, L("common.done"), tint = Theme.c.muted) } },
            shape = RoundedCornerShape(14.dp),
        )
        // Hesap (üyelik aşama 1, 10 Kasım 2026): isteğe bağlı; satırda e-posta ya da "Giriş yapılmadı"
        // Hesap satırı kalktı: hesap alt çubuğun Profil sekmesinde (28 Aralık 2026)
        // Genel
        if (inGroup("general") && shows(*general, *look)) {
            if (group == null) SectionTitle(L("settings.color.general"), Modifier.padding(top = 6.dp))
            // Alt çubuk sayfası kalktı (28 Aralık 2026, patronun isteği): çubuk basılı tutup sürükleyerek ve "Ekle"den düzenlenir
            if (shows("settings.notifications")) AppCard(padding = 4) {
                SettingsRow("bell", Theme.c.sage, L("settings.notifications")) { onRoute("notifications") }
            }
            // Görünüm, dil, birimler, basınç birimi tek kutuda, açılır seçimle (28 Aralık 2026, patronun isteği)
            if (shows("settings.appearance", "lang.title", "settings.units", "settings.pressureUnit")) AppCard(padding = 4) {
                if (shows("settings.appearance")) DropdownSettingRow("halfmoon", L("settings.appearance"), Prefs.appearance,
                    listOf("system", "light", "dark").map { it to L("settings.$it") }) { Prefs.saveAppearance(it) }
                if (shows("lang.title")) {
                    val context = LocalContext.current
                    val code = AppLanguage.current(context)
                    DropdownSettingRow("language", L("lang.title"), code,
                        listOf("" to L("lang.system")) + AppLanguage.ALL.map { it.code to it.native }) { c ->
                        (context as? android.app.Activity)?.let { AppLanguage.set(it, c) }
                    }
                }
                if (shows("settings.units")) DropdownSettingRow("ruler", L("settings.units"), Prefs.units,
                    listOf("metric", "imperial").map { it to L("settings.units.$it") }) { Prefs.saveUnits(it) }
                // Basınç birimi (2. analiz #106)
                if (shows("settings.pressureUnit")) {
                    var pu by remember { mutableStateOf(Units.pressureUnit) }
                    DropdownSettingRow("gauge", L("settings.pressureUnit"), pu,
                        listOf("auto" to L("countdowns.unit.auto"), "hPa" to "hPa", "mmHg" to "mmHg", "inHg" to "inHg")) {
                        pu = it; Prefs.store.edit().putString("units.pressure", it).apply()
                    }
                }
            }
            // Yedek ve kısayollar (28 Aralık 2026: ayrı kutu kalktı, Genel'in sonunda); açıklamalar pencerede
            if (shows("sync.androidTitle", "android.shortcuts.title", "widgets.gallery")) AppCard(padding = 4) {
                // Sunucusuz yedek: telefonun Google yedeği (res/xml/data_extraction_rules.xml); hesap ve sunucu yok
                if (shows("sync.androidTitle")) SettingsRow("backup", Theme.c.sky, L("sync.androidTitle")) { note = L("sync.androidTitle") to L("sync.androidNote") }
                // Simge kısayolları, asistan/uygulamalardan alarm, şarjda ekran koruyucu (rakip analizi #7)
                if (shows("android.shortcuts.title")) SettingsRow("shortcut", Theme.c.sky, L("android.shortcuts.title")) { note = L("android.shortcuts.title") to L("android.shortcuts.note") }
                // Widget'lar kısayolların altında (29 Aralık 2026, patronun isteği: Siri'nin altında)
                if (shows("widgets.gallery")) SettingsRow("widgets", Theme.c.sky, L("widgets.gallery")) { onRoute("widgets") }
            }
            // Uygulama rengi (yalnız atmosfer; "Renk ve görünüm" kutusu kalktı, 28 Aralık 2026)
            if (shows("settings.color")) AppCard(padding = 4) { SettingsRow("palette", Theme.c.dusk, L("settings.color")) { onRoute("color") } }
            // Yazı boyutu (2. analiz #77): uygulamanın bütün yazıları, %100 telefonun ayarı
            if (shows("fontScale.title")) FontScaleCard()
        }
        // Destek ve paylaşım ayrı kutu değil, Genel'in sonunda (28 Aralık 2026, patronun isteği)
        if (inGroup("general") && shows(*support)) {
            SupportCard(onRoute)
            // Hakkında Ayarlar'dadır (Seçenek B); rozetler Tümü'nde, Tümü yokken (hiçbir özellik açık değil) burada
            AppCard(padding = 4) {
                // Rozetler yalnız ayarlar ızgarasındaki kendi karesinde (28 Aralık 2026, soru 20)
                SettingsRow("info", Theme.c.gold, L("settings.about")) { onRoute("about") }
                // "Tanıtımı yeniden göster" kalktı (28 Aralık 2026, patronun isteği)
            }
        }
        // Aramada araçlar ve sayfalar da çıkar (önceki Tümü araması; 28 Aralık 2026)
        val more = group == null && query.isNotBlank() && AllSearchResults(query, { r -> if (r != null) onRoute(r) })
        if (group == null && !more && !shows(*general, *look, *support)) {
            EmptyState(Icons.Filled.Search, L("settings.noResult"), null)
        }
        // Vakitler kapalıyken görünür giriş (26 Aralık 2026, Ramazan rakip analizi #20); kimsenin inancı tahmin edilmez
        if (group == null && query.isBlank() && !Features.isOn(Tab.PRAYER)) AppCard {
            Text(L("all.faithOff"), color = Theme.c.muted, fontSize = 14.sp)
            RoundButton(L("all.faithOn"), prominent = true, modifier = Modifier.fillMaxWidth()) { Features.set(Tab.PRAYER, true) }
        }
    }
    note?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = { note = null },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { note = null }) { Text(L("common.done")) } },
            containerColor = Theme.c.surface,
        )
    }
}

/** Ayarlar gruplarının adları (Tümü'deki düğmeler ve sayfa başlıkları) */
val SETTINGS_GROUP_TITLES = mapOf("general" to "settings.color.general")

@Composable
internal fun DropdownSettingRow(icon: String, title: String, value: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoChip(icon, Theme.c.sage)
        Spacer(Modifier.width(14.dp))
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(options.firstOrNull { it.first == value }?.second ?: value, color = Theme.c.muted, fontSize = 15.sp, maxLines = 1)
                Icon(Icons.Filled.ArrowDropDown, null, tint = Theme.c.muted)
            }
            DropdownMenu(open, { open = false }) {
                for ((k, label) in options) DropdownMenuItem(
                    text = { Text(label, fontWeight = if (k == value) FontWeight.SemiBold else FontWeight.Normal) },
                    trailingIcon = { if (k == value) Icon(Icons.Filled.Check, null, tint = Theme.c.accent) },
                    onClick = { open = false; onPick(k) },
                )
            }
        }
    }
}

@Composable
internal fun SettingsRow(icon: String, tint: Color, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
    }
}

/** Uygulama rengi: dört grupta 24 renk (genel, çocuklar, zarif, iş); altta canlı saat örneği */
@Composable
fun ColorScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Adlı atmosferler (2. analiz #78): üç sütunlu ızgara; seçili kart ışır, köşesinde onay
        // (28 Aralık 2026, patronun isteği: yana kaydırma ve açıklama kalktı)
        AppCard {
            val items = listOf<Atmosphere?>(null, Atmosphere.find(Atmosphere.DAYLIGHT)) + Atmosphere.ALL
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { AtmosphereCard(it, Modifier.weight(1f)) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        // Renk seçenekleri, örnek ve sıfırlama kalktı; yalnız atmosfer (28 Aralık 2026, patronun isteği)
    }
}

@Composable
private fun AtmosphereCard(a: Atmosphere?, modifier: Modifier = Modifier) {
    val c = Theme.c
    val on = (a?.id ?: "") == Atmosphere.selected
    val name = a?.let { L("atmo.${it.id}") } ?: L("atmo.none")
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.aspectRatio(0.75f)
            .shadow(if (on) 10.dp else 0.dp, shape, ambientColor = c.accent, spotColor = c.accent)
            .clip(shape)
            .then(if (a != null) Modifier.background(Brush.verticalGradient(listOf(a.top(c.dark), a.bottom(c.dark)))) else Modifier.background(AccentPalette.find(Prefs.accent).colors(c.dark).bg))
            .border(if (on) 2.dp else 1.dp, if (on) c.accent else c.border, shape)
            .clickable { Atmosphere.save(a?.id ?: "") }
            .semantics { contentDescription = name }
            .padding(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth(0.8f).height(26.dp).background(c.surface, RoundedCornerShape(6.dp)))
            Box(Modifier.size(40.dp, 8.dp).background(c.accent, RoundedCornerShape(50)))
        }
        Text(name, Modifier.align(Alignment.BottomStart), color = c.text, fontSize = 13.sp,
            fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 2)
        if (on) Icon(Icons.Filled.CheckCircle, null, tint = c.accent, modifier = Modifier.align(Alignment.TopEnd).size(22.dp))
    }
}

/** Üç renkli daire: ana renk, ikinci renk ve kadran tonu */
@Composable
private fun Swatch(p: AccentPalette, label: String) {
    val dark = Theme.c.dark
    val on = Prefs.accent == p.id
    Box(
        Modifier.size(48.dp).border(2.dp, if (on) Theme.c.text.copy(alpha = 0.6f) else Color.Transparent, CircleShape).padding(4.dp)
            .clip(CircleShape).clickable { if (Prefs.accent != p.id) BadgeStore.hit(Badge.RENK); Prefs.saveAccent(p.id) }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxSize().background(rgb(if (dark) p.dark else p.light)))
            Column(Modifier.weight(1f).fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().background(rgb(if (dark) p.secondDark else p.secondLight)))
                Box(Modifier.weight(1f).fillMaxWidth().background(p.face(dark)))
            }
        }
        if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Hakkında: ad, sürüm, web sitesi, iletişim; iletişimin altında sağda Bumba Life rozeti */
@Composable
fun AboutScreen() {
    val context = LocalContext.current
    fun open(url: String) = context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    val version = runCatching {
        val i = context.packageManager.getPackageInfo(context.packageName, 0)
        "${i.versionName} (${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(i)})"
    }.getOrDefault("")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Schedule, null, tint = Theme.c.accent, modifier = Modifier.size(48.dp))
                Text(L("app.displayName"), color = Theme.c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(version, color = Theme.c.muted, fontSize = 13.sp)
            }
        }
        AppCard {
            Row2(L("settings.website"), "time.bumba.tr", Modifier.clickable { open("https://time.bumba.tr") })
            Row2(L("about.contact"), "bilgi@bumbagroup.com", Modifier.clickable { open("mailto:bilgi@bumbagroup.com") })
        }
        // Sitedeki Bumba Life rozeti (açık/koyu), iletişimin hemen altında sağda
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            Image(
                painterResource(if (Theme.c.dark) R.drawable.bumba_life_dark else R.drawable.bumba_life),
                contentDescription = L("brand.product"),
                modifier = Modifier.size(164.dp, 28.dp).clickable { open("https://bumbagroup.com/life") },
            )
        }
        // E-posta listesi, gizlilik bağlantısı ve lisanslar Hakkında'dan kalktı (28 Aralık 2026, patronun isteği):
        // gizlilik ve lisanslar üye ol ekranında (LegalLinks), liste yalnız sitede
    }
}

/** Gizlilik bağlantısı ve açık lisanslı parçalar: üye ol ekranında (28 Aralık 2026, patronun isteği; önceden Hakkında'daydı) */
@Composable
fun LegalLinks() {
    val context = LocalContext.current
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RoundButton(L("settings.privacy"), false, Modifier.fillMaxWidth()) { open(privacyUrl()) }
        Text(L("about.credits"), color = Theme.c.muted, fontSize = 12.sp)
        Text(L("notify.sound.adhanCredit"), color = Theme.c.muted, fontSize = 12.sp)
        Text(L("notify.adhan.credit.medina"), color = Theme.c.muted, fontSize = 12.sp)
        for (v in listOf("mecca", "medina2", "malmo")) Text(L("notify.adhan.credit.$v"), color = Theme.c.muted, fontSize = 12.sp)
        Text(L("about.license"), Modifier.clickable { open("https://github.com/basmilius/meteocons/blob/main/LICENSE") },
            color = Theme.c.accent, fontSize = 12.sp)
        Text(L("about.licensePhosphor"), Modifier.clickable { open("https://github.com/phosphor-icons/core/blob/main/LICENSE") },
            color = Theme.c.accent, fontSize = 12.sp)
        Text(L("about.licenseFonts"), Modifier.clickable { open("https://openfontlicense.org/open-font-license-official-text/") },
            color = Theme.c.accent, fontSize = 12.sp)
    }
}

internal fun privacyUrl(): String {
    val l = Strings.lang
    return "https://time.bumba.tr" + if (l == "tr") "/gizlilik/" else "/$l/privacy/"
}
