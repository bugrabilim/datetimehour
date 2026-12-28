package tr.bumba.time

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
    // Beş başlık (2. analiz #198): Genel, Renk ve görünüm, Saat, Yedek ve kısayollar, Destek; satırda şimdiki değer,
    // uzun açıklamalar alt sayfada (penceresinde), en üstte arama
    var query by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<Pair<String, String>?>(null) }
    // Tümü'deki grup düğmesinden açılınca yalnız o grup (28 Aralık 2026)
    fun inGroup(g: String) = group == null || group == g
    fun shows(vararg keys: String): Boolean {
        val q = District.fold(query.trim())
        return q.isEmpty() || keys.any { District.fold(L(it)).contains(q) }
    }
    val general = arrayOf("features.barTitle", "bar.add", "settings.location", "settings.notifications", "perms.title", "lang.title", "settings.units",
        "settings.pressureUnit", "client.formatLabel", "settings.keepAwake")
    val look = arrayOf("settings.color", "settings.appearance", "fontScale.title")
    val clock = arrayOf("look.title", "home.customize", "home.editScreen", "dial.title", "night.title")
    val backup = arrayOf("sync.androidTitle", "android.shortcuts.title")
    val support = arrayOf("support.title", "support.rate", "support.share", "support.qr", "account.fbTitle", "support.moreApps",
        "support.version", "badges.h1", "settings.about", "onboard.replay")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (group == null) OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(L("settings.search")) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Theme.c.muted) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, L("common.done"), tint = Theme.c.muted) } },
            shape = RoundedCornerShape(14.dp),
        )
        // Hesap (üyelik aşama 1, 10 Kasım 2026): isteğe bağlı; satırda e-posta ya da "Giriş yapılmadı"
        if (group == null && shows("account.title", "account.signIn", "account.signUp", "account.delete", "account.download")) AccountSettingsRow { onRoute("account") }
        // Genel
        if (inGroup("general") && shows(*general)) {
            if (group == null) SectionTitle(L("settings.color.general"), Modifier.padding(top = 6.dp))
            AppCard(padding = 4) {
                if (shows("settings.location")) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DuoChip("pin", Theme.c.sage)
                    Spacer(Modifier.width(14.dp))
                    Text(L("settings.location"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                    PlacePicker(size = 15.sp)
                }
                // Alt çubuk (25 Aralık 2026, patronun isteği: kolay bulunsun diye Genel'in başında)
                if (shows("features.barTitle", "bar.add")) SettingsRow("grid", Theme.c.sage, L("features.barTitle")) { onRoute("features") }
                if (shows("settings.notifications")) SettingsRow("bell", Theme.c.sage, L("settings.notifications")) { onRoute("notifications") }
                // İzinler (5 Kasım 2026): ne istiyoruz, ne için, durumu; kapatmak için telefonun ayarı
                if (shows("perms.title")) SettingsRow("privacy", Theme.c.sage, L("perms.title")) { onRoute("permissions") }
                if (shows("settings.keepAwake")) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DuoChip("sun", Theme.c.sage)
                    Spacer(Modifier.width(14.dp))
                    Text(L("settings.keepAwake"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                    SoftSwitch(Prefs.keepAwake, Prefs::saveKeepAwake, colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
                }
            }
            // Dil (2. analiz #5): telefonun ayarlarına gitmeden
            if (shows("lang.title")) LanguageSettingsRow { onRoute("language") }
            if (shows("settings.units", "settings.pressureUnit", "client.formatLabel")) AppCard {
                if (shows("client.formatLabel")) {
                    SectionTitle(L("client.formatLabel"))
                    SoftSegmentedRow(Modifier.fillMaxWidth()) {
                        SoftSegment(!Prefs.h12, { Prefs.saveH12(false) }) { Text(L("client.format24")) }
                        SoftSegment(Prefs.h12, { Prefs.saveH12(true) }) { Text(L("client.format12")) }
                    }
                }
                if (shows("settings.units")) {
                    SectionTitle(L("settings.units"))
                    val opts = listOf("metric", "imperial")
                    SoftSegmentedRow(Modifier.fillMaxWidth()) {
                        opts.forEachIndexed { i, o ->
                            SoftSegment(Prefs.units == o, { Prefs.saveUnits(o) }) {
                                Text(L("settings.units.$o"), fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
                // Basınç birimi (2. analiz #106)
                if (shows("settings.pressureUnit")) {
                    SectionTitle(L("settings.pressureUnit"))
                    var pu by remember { mutableStateOf(Units.pressureUnit) }
                    val popts = listOf("auto", "hPa", "mmHg", "inHg")
                    SoftSegmentedRow(Modifier.fillMaxWidth()) {
                        popts.forEachIndexed { i, o ->
                            SoftSegment(pu == o, { pu = o; Prefs.store.edit().putString("units.pressure", o).apply() }) {
                                Text(if (o == "auto") L("countdowns.unit.auto") else o, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        // Renk ve görünüm
        if (inGroup("look") && shows(*look)) {
            if (group == null) SectionTitle(L("settings.group.look"), Modifier.padding(top = 6.dp))
            if (shows("settings.color")) AppCard(padding = 4) {
                Row(
                    Modifier.fillMaxWidth().clickable { onRoute("color") }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DuoChip("palette", Theme.c.dusk)
                    Spacer(Modifier.width(14.dp))
                    Text(L("settings.color"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                    Box(Modifier.size(18.dp).background(Theme.c.accent, CircleShape))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
                }
            }
            if (shows("settings.appearance")) AppCard {
                SectionTitle(L("settings.appearance"))
                val opts = listOf("system", "light", "dark")
                SoftSegmentedRow(Modifier.fillMaxWidth()) {
                    opts.forEachIndexed { i, o ->
                        SoftSegment(Prefs.appearance == o, { Prefs.saveAppearance(o) }) {
                            Text(L("settings.$o"))
                        }
                    }
                }
            }
            // Yazı boyutu (2. analiz #77): uygulamanın bütün yazıları, %100 telefonun ayarı
            if (shows("fontScale.title")) FontScaleCard()
        }
        // Saat
        if (inGroup("clock") && shows(*clock)) {
            if (group == null) SectionTitle(L("tab.clock"), Modifier.padding(top = 6.dp))
            AppCard(padding = 4) {
                if (shows("look.title", "dial.title", "night.title")) SettingsRow("clock", Theme.c.terra, L("look.title")) { onRoute("appearance") }
                if (shows("home.customize", "home.editScreen")) SettingsRow("homeitems", Theme.c.terra, L("home.editScreen")) { onRoute("homeItems") }
            }
        }
        // Yedek ve kısayollar: açıklamalar pencerede
        if (inGroup("backup") && shows(*backup)) {
            if (group == null) SectionTitle(L("settings.group.backup"), Modifier.padding(top = 6.dp))
            AppCard(padding = 4) {
                // Sunucusuz yedek: telefonun Google yedeği (res/xml/data_extraction_rules.xml); hesap ve sunucu yok
                if (shows("sync.androidTitle")) SettingsRow("backup", Theme.c.sky, L("sync.androidTitle")) { note = L("sync.androidTitle") to L("sync.androidNote") }
                // Simge kısayolları, asistan/uygulamalardan zamanlayıcı-alarm, şarjda ekran koruyucu (rakip analizi #7)
                if (shows("android.shortcuts.title")) SettingsRow("shortcut", Theme.c.sky, L("android.shortcuts.title")) { note = L("android.shortcuts.title") to L("android.shortcuts.note") }
            }
        }
        // Destek: puanla, paylaş, QR kod, geri bildirim, Bumba'nın diğer ürünleri, sürüm (2. analiz #6, #81)
        if (inGroup("support") && shows(*support)) {
            SupportCard(onRoute)
            // Hakkında Ayarlar'dadır (Seçenek B); rozetler Tümü'nde, Tümü yokken (hiçbir özellik açık değil) burada
            AppCard(padding = 4) {
                // Rozetler 25 Aralık 2026 sadeleştirmesinden beri Ayarlar'da (Tümü'nden çıktı)
                SettingsRow("medal", Theme.c.gold, L("badges.h1")) { onRoute("badges") }
                SettingsRow("info", Theme.c.gold, L("settings.about")) { onRoute("about") }
                // İlk kurulumdaki altı adımlık tanıtım (4 Kasım 2026, sahibin isteği)
                SettingsRow("cap", Theme.c.gold, L("onboard.replay")) { Onboarding.replay() }
            }
        }
        if (group == null && !shows(*general, *look, *clock, *backup, *support)) {
            EmptyState(Icons.Filled.Search, L("settings.noResult"), null)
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
val SETTINGS_GROUP_TITLES = mapOf("general" to "settings.color.general", "look" to "settings.group.look", "clock" to "tab.clock",
    "backup" to "settings.group.backup", "support" to "support.title")

@Composable
private fun SettingsRow(icon: String, tint: Color, title: String, onClick: () -> Unit) {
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
        // Adlı atmosferler (2. analiz #78): yana kaydırmalı büyük kartlar; seçili kart ışır, köşesinde onay
        AppCard {
            SectionTitle(L("atmo.title"))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AtmosphereCard(null)
                AtmosphereCard(Atmosphere.find(Atmosphere.DAYLIGHT))
                Atmosphere.ALL.forEach { AtmosphereCard(it) }
            }
            Text(L("atmo.daylightNote"), color = Theme.c.muted, fontSize = 12.sp)
            Text(L("atmo.note"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // Duvar kâğıdı renkleri (Material You; Android 12+, 2. analiz #167)
        if (AccentPalette.hasDynamic) AppCard {
            val on = Prefs.accent == AccentPalette.DYNAMIC_ID
            Row(Modifier.fillMaxWidth().clickable { Prefs.saveAccent(AccentPalette.DYNAMIC_ID) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Swatch(AccentPalette.find(AccentPalette.DYNAMIC_ID), L("theme.dynamic"))
                Column(Modifier.weight(1f)) {
                    Text(L("theme.dynamic"), color = if (on) Theme.c.accent else Theme.c.text, fontSize = 16.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                    Text(L("theme.dynamicNote"), color = Theme.c.muted, fontSize = 12.sp)
                }
            }
        }
        for (g in AccentPalette.GROUPS) {
            AppCard {
                SectionTitle(L("settings.color.$g"))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AccentPalette.ALL.filter { it.group == g }.forEachIndexed { i, p ->
                        Swatch(p, L("settings.color.$g") + " ${i + 1}")
                    }
                }
            }
        }
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalogClock(rememberNow().atZone(java.time.ZoneId.systemDefault()), Modifier.size(64.dp))
                Text(L("app.displayName"), Modifier.weight(1f), color = Theme.c.accent, fontWeight = FontWeight.SemiBold)
                Text(
                    L("settings.color.sample"),
                    Modifier.background(Theme.c.accent, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                    color = Theme.c.bg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        TextButton(onClick = { Prefs.saveAccent(AccentPalette.DEFAULT_ID) }) { Text(L("world.reset"), color = Theme.c.accent) }
    }
}

@Composable
private fun AtmosphereCard(a: Atmosphere?) {
    val c = Theme.c
    val on = (a?.id ?: "") == Atmosphere.selected
    val name = a?.let { L("atmo.${it.id}") } ?: L("atmo.none")
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(112.dp, 150.dp)
            .shadow(if (on) 10.dp else 0.dp, shape, ambientColor = c.accent, spotColor = c.accent)
            .clip(shape)
            .then(if (a != null) Modifier.background(Brush.verticalGradient(listOf(a.top(c.dark), a.bottom(c.dark)))) else Modifier.background(AccentPalette.find(Prefs.accent).colors(c.dark).bg))
            .border(if (on) 2.dp else 1.dp, if (on) c.accent else c.border, shape)
            .clickable { Atmosphere.save(a?.id ?: "") }
            .semantics { contentDescription = name }
            .padding(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(70.dp, 26.dp).background(c.surface, RoundedCornerShape(6.dp)))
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

/** Hakkında: ad, sürüm, web sitesi, iletişim; iletişimin altında sağda Bumba Life rozeti; e-posta listesi ve gizlilik */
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
        ListSignup()
        // Gizlilik metni uygulamadan kalktı (25 Aralık 2026, patronun kararı): tek düğme sitenin gizlilik sayfasını açar
        RoundButton(L("settings.privacy"), false, Modifier.fillMaxWidth()) { open(privacyUrl()) }
        // Açık lisanslı parçalar (3D simgeler MIT, yazı tipleri OFL; 4 Kasım 2026; iki tonlu simgeler Phosphor MIT, 8 Kasım 2026)
        Text(L("about.credits"), color = Theme.c.muted, fontSize = 12.sp)
        Text(L("notify.sound.adhanCredit"), color = Theme.c.muted, fontSize = 12.sp)
        Text(L("notify.adhan.credit.medina"), color = Theme.c.muted, fontSize = 12.sp)
        Text(L("about.license"), Modifier.clickable { open("https://github.com/basmilius/meteocons/blob/main/LICENSE") },
            color = Theme.c.accent, fontSize = 12.sp)
        Text(L("about.licensePhosphor"), Modifier.clickable { open("https://github.com/phosphor-icons/core/blob/main/LICENSE") },
            color = Theme.c.accent, fontSize = 12.sp)
        // Yazı tipi lisansı bağlantısı (24 Kasım 2026, MARKA §4 başlık yazı tipi kuralı)
        Text(L("about.licenseFonts"), Modifier.clickable { open("https://openfontlicense.org/open-font-license-official-text/") },
            color = Theme.c.accent, fontSize = 12.sp)
    }
}

internal fun privacyUrl(): String {
    val l = Strings.lang
    return "https://time.bumba.tr" + if (l == "tr") "/gizlilik/" else "/$l/privacy/"
}

/** Ortak Bumba listesine katılım talebi (standart 5.43, madde 6: onay kutusu ve aydınlatma bağlantısı yok,
 *  açık rıza ilk e-postadaki onay bağlantısıyla; cevap beklenmeden "Katılım talebiniz alındı", hata gelirse adres geri yazılır) */
@Composable
private fun ListSignup() {
    var email by rememberSaveable { mutableStateOf("") }
    var received by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var shownAt by remember { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(shownAt) {
        if (shownAt == 0L) return@LaunchedEffect
        delay(10_000)
        received = false
    }
    AppCard {
        SectionTitle(L("list.label"))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                if (received) {
                    Text(L("list.received"), Modifier.fillMaxWidth().clickable { received = false }.padding(vertical = 14.dp),
                        color = Theme.c.ok, fontSize = 15.sp)
                } else {
                    OutlinedTextField(email, { email = it.trim(); error = null }, Modifier.fillMaxWidth(),
                        placeholder = { Text(L("list.placeholder")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                }
            }
            RoundButton(L("list.submit"), true, Modifier.heightIn(min = 48.dp)) {
                val address = email.trim()
                if (!ListForm.valid(address)) { received = false; error = L("list.badEmail"); return@RoundButton }
                error = null
                email = ""
                received = true
                shownAt = System.currentTimeMillis()
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ListForm.join(address) }
                    if (res != "tamam") {
                        received = false
                        email = address
                        error = L(if (res == "gecersiz-eposta") "list.badEmail" else "list.sendFail")
                    }
                }
            }
        }
        error?.let { Text(it, color = Theme.c.err, fontSize = 13.sp) }
    }
}

/** Liste servisinin isteği (sitedeki `main.js` `listForm` ile aynı alanlar; `riza` ve `donus` yok) */
internal object ListForm {
    private val pattern = Regex("^[^\\s@<>\"',;]+@[^\\s@<>\"',;]+\\.[^\\s@<>\"',;]{2,}$")

    fun valid(email: String) = email.length <= 254 && pattern.matches(email)

    fun fields(email: String): Map<String, String> {
        val lang = if (Strings.lang == "tr") "tr" else "en"
        val privacy = "https://time.bumba.tr" + if (lang == "tr") "/gizlilik/" else "/en/privacy/"
        return mapOf("site" to "saat-tarih", "eposta" to email, "dil" to lang, "gizlilik" to privacy,
            "kaynak" to "https://time.bumba.tr/android", "web_sitesi" to "")
    }

    /** Servisin `durum` cevabı ("tamam", "gecersiz-eposta", …); bağlantı yoksa "hata" */
    fun join(email: String): String = runCatching {
        val body = fields(email).entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
        val c = URL("https://bumbagroup.com/api/liste/katil").openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.requestMethod = "POST"
        c.doOutput = true
        c.connectTimeout = 15_000
        c.readTimeout = 15_000
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.setRequestProperty("Accept", "application/json")
        c.outputStream.use { it.write(body.toByteArray()) }
        val stream = if (c.responseCode < 400) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        org.json.JSONObject(text).optString("durum", "hata")
    }.getOrDefault("hata")
}
