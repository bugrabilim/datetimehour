package tr.bumba.time

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.LocalDate
import java.time.ZoneId

/**
 * Ayarlar › Bildirimler (iOS'taki NotificationsView): her özelliğin bildirimi (varsayılan açık) tek sayfada;
 * vakit bildirimleri (vakitler, zaman, ses, diğer hatırlatmalar) 1 Ocak 2027'den beri aynı sayfada, Vakitler açıkken.
 */
@Composable
private fun NotifyHeading(text: String) {
    Text(text, Modifier.padding(top = 6.dp), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading,
        fontWeight = FontWeight.Medium)
}

@Composable
fun NotificationsScreen(onRoute: (String) -> Unit) {
    val context = LocalContext.current
    NotifyPrefs.load()
    var allowed by remember { mutableStateOf(PrayerNotifier.notificationsAllowed(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = PrayerNotifier.notificationsAllowed(context)
        onPauseOrDispose {}
    }
    fun changed() = PrayerNotifier.reschedule(context)

    // Bildirim izni (2 Ocak 2027, patronun isteği): "Tüm bildirimler"in üstünde; izin verilmişse satır görünmez
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        allowed = ok || PrayerNotifier.notificationsAllowed(context)
        if (allowed) changed()
    }
    fun askPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !Prefs.store.getBoolean("notify.permAsked", false)) {
            Prefs.store.edit().putBoolean("notify.permAsked", true).apply()
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!allowed) PermLine(L("notify.permOff"), L("notify.permAllow")) { askPermission() }
        // "Tüm bildirimler" 2 Ocak 2027'de kalktı (patronun isteği): namaz ve genel bildirimler ayrı kutularda, her birinin başında
        // kendi anahtarı. Genel kutu: sabah ve akşam özeti (anahtar kapalıyken satırlar görünmez, genel bildirimler kurulmaz).
        var generalOn by remember { mutableStateOf(FeaturePrefs.generalOn) }
        AppCard(padding = 4, spacing = 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { SectionTitle(L("notify.general")) }
                SoftSwitch(generalOn, { generalOn = it; FeaturePrefs.generalOn = it; changed() },
                    colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
            }
            if (!generalOn) return@AppCard
            RowDivider()
            // Günde iki genel bildirim (29 Aralık 2026, patronun kararı): sabah özeti ve akşam günün sözü
            // Saat seçimi anahtarla aynı satırda (1 Ocak 2027, patronun isteği); sabah 05.00–11.00, akşam 17.00–23.00
            // Satırın adına dokununca şu anki özet (1 Ocak 2027, patronun isteği); anahtar ayrıca açar kapatır
            var info by remember { mutableStateOf<String?>(null) }
            FeatureTimeToggle(NotifyFeature.MORNING, "sunrise", Theme.c.sky, FeaturePrefs.morningMinutes, (10..22).map { it * 30 }, ::changed, onInfo = { info = "morning" }) {
                FeaturePrefs.morningMinutes = it
            }
            RowDivider()
            FeatureTimeToggle(NotifyFeature.EVENING, "scroll", Theme.c.gold, FeaturePrefs.eveningMinutes, (34..46).map { it * 30 }, ::changed, onInfo = { info = "evening" }) {
                FeaturePrefs.eveningMinutes = it
            }
            info?.let { NotifyInfoDialog(it) { info = null } }
            // Cuma, "Kıldınız mı?", Güneş Kâbe'nin üstünde, sünnet oruçlar, kamet (ve Ramazan'da sahur alarmı) sabah ve akşam
            // özetiyle aynı kutuda, genel anahtara bağlı (2 Ocak 2027, patronun isteği); Vakitler kapalıyken görünmez
            if (Features.isOn(Tab.PRAYER)) {
                RowDivider()
                PrayerReminderRows(::changed)
            }
            // Yatma saati, saat başı (2 Ocak 2027), uyku alışkanlıkları ve yaz saati değişimi (1 Ocak 2027) kalktı
        }
        // Vakit bildirimleri özetlerin altında (2 Ocak 2027, patronun isteği; Vakitler › Daha fazla › Bildirimler bu sayfayı
        // açar). Vakitler kapalıyken görünmez.
        if (Features.isOn(Tab.PRAYER)) {
            // "Namaz vakitleri" ayrı başlık değil, vakitler kutusunun başlığı (2 Ocak 2027, patronun isteği)
            PrayerNotifySection()
        }
        // Gök ve dünya bildirimleri kalktı (28 Aralık 2026, patronun isteği: Mevsimler sayfasıyla birlikte)
        // İzinler sayfası kalktı (28 Aralık 2026, patronun isteği: iOS ve Android zorunlu kılmıyor)
    }
}

/** Özellik satırı; açık mı döner (alttaki ayarlar için) */
@Composable
internal fun FeatureToggle(f: NotifyFeature, icon: String, tint: Color, changed: () -> Unit, onInfo: (() -> Unit)? = null): Boolean {
    var on by remember { mutableStateOf(FeaturePrefs.isOn(f)) }
    ToggleRow(icon, tint, f.title, f.note, on, onInfo) {
        on = it
        FeaturePrefs.set(f, it)
        changed()
    }
    return on
}

/** Anahtar ve saat tek satırda: "Sabah özeti   07:30  [anahtar]"; saat yalnız açıkken seçilir */
@Composable
private fun FeatureTimeToggle(f: NotifyFeature, icon: String, tint: Color, minutes: Int, options: List<Int>, changed: () -> Unit,
    onInfo: (() -> Unit)? = null, onPick: (Int) -> Unit) {
    var on by remember { mutableStateOf(FeaturePrefs.isOn(f)) }
    var current by remember { mutableIntStateOf(minutes) }
    var open by remember { mutableStateOf(false) }
    val toggle = { on = !on; FeaturePrefs.set(f, on); changed() }
    Row(
        Modifier.fillMaxWidth().clickable { if (onInfo != null) onInfo() else toggle() }.padding(horizontal = 12.dp, vertical = 4.dp).heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        InfoTitle(f.title, onInfo, Modifier.weight(1f))
        if (on) Box {
            Text(minutesLabel(current), Modifier.clip(RoundedCornerShape(50)).background(Theme.c.surface2).clickable { open = true }
                .padding(horizontal = 12.dp, vertical = 5.dp), color = Theme.c.text, fontSize = 15.sp)
            DropdownMenu(open, { open = false }) {
                for (o in options) DropdownMenuItem(text = { Text(minutesLabel(o)) }, onClick = {
                    open = false; current = o; onPick(o); changed()
                })
            }
        }
        Spacer(Modifier.width(8.dp))
        RowSwitch(on, if (onInfo != null) ({ toggle() }) else null)
    }
}

/** Satır anahtarı; onToggle verilirse anahtarın kendisi dokunulur (satırın geri kalanı bilgi açar) */
@Composable
private fun RowSwitch(on: Boolean, onToggle: (() -> Unit)?) {
    // Anahtarın 48 dp en küçük dokunma alanı satırı uzatmasın (28 Aralık 2026, patronun isteği)
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 0.dp) {
        Box(Modifier.height(28.dp).then(if (onToggle != null) Modifier.clickable { onToggle() }.padding(horizontal = 4.dp) else Modifier),
            contentAlignment = Alignment.Center) {
            SoftSwitch(on, null, Modifier.wrapContentHeight(unbounded = true).scale(0.8f), colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
        }
    }
}

/** Satır adı; bilgi açılıyorsa yanında küçük "i" işareti */
@Composable
private fun InfoTitle(title: String, onInfo: (() -> Unit)?, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f, fill = false), color = Theme.c.text, fontSize = 16.sp)
        if (onInfo != null) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.Info, null, Modifier.size(16.dp), tint = Theme.c.muted)
        }
    }
}

@Composable
internal fun ToggleRow(icon: String, tint: Color, title: String, note: String, on: Boolean, onInfo: (() -> Unit)? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { if (onInfo != null) onInfo() else onChange(!on) }.padding(horizontal = 12.dp, vertical = 4.dp).heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        InfoTitle(title, onInfo, Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        RowSwitch(on, if (onInfo != null) ({ onChange(!on) }) else null)
    }
}

/** Sabah/akşam özetinin şu anki hâli (1 Ocak 2027, patronun isteği) */
@Composable
internal fun NotifyInfoDialog(kind: String, onClose: () -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(L("notify.cat.$kind")) }
    var body by remember { mutableStateOf(L("notify.preview.loading")) }
    LaunchedEffect(kind) {
        val p = Digest.preview(context, kind == "evening")
        if (p != null) { title = p.title; body = p.body } else body = L("notify.cat.$kind.note")
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { Text(body, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onClose) { Text(L("common.close"), color = Theme.c.accent) } },
        containerColor = Theme.c.surface,
    )
}

/** Değer seçimi (açılır liste); seçenekler gece yarısından dakika ya da saat */
@Composable
private fun TimeChoice(title: String, value: Int, options: List<Int>, label: (Int) -> String, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var current by remember { mutableIntStateOf(value) }
    Row(
        Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        Box {
            Text(label(current), color = Theme.c.accent, fontSize = 15.sp)
            DropdownMenu(open, { open = false }) {
                for (o in options) {
                    DropdownMenuItem(text = { Text(label(o)) }, onClick = {
                        open = false
                        current = o
                        onPick(o)
                    })
                }
            }
        }
    }
}

@Composable
internal fun RowDivider() = HorizontalDivider(Modifier.padding(start = 50.dp), color = Theme.c.border.copy(alpha = 0.5f))

/** Gece yarısından dakika → "07:30" ya da 12 saatte "7:30 AM" */
private fun minutesLabel(m: Int): String {
    val at = LocalDate.now().atTime(m / 60, m % 60).atZone(ZoneId.systemDefault())
    return listOf(Fmt.bare(at), Fmt.ampm(at)).filter { it.isNotEmpty() }.joinToString(" ")
}

/** Bu süreçte açılış sayıldı mı (etkinlik yeniden kurulunca, ör. döndürmede, yeniden sayılmaz) */
private var launchCounted = false

/**
 * Bildirim izni bir kez sorulur (Android 13+; bildirimler varsayılan açık), sonra yalnız Ayarlar'dan. Kurulumda Vakitler'e
 * "Evet" denince orada hemen sorulur; denmediyse uygulamanın ikinci açılışında (sahibin isteği, 15 Kasım 2026).
 */
@Composable
fun AskNotificationsOnce() {
    if (Build.VERSION.SDK_INT < 33 || LocalActivityResultRegistryOwner.current == null) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { PrayerNotifier.reschedule(context) }
    // Önce kısa açıklama (2. analiz #80); "Şimdi değil"de sistem penceresi açılmaz, Ayarlar › Bildirimler'den istenir
    var primer by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val sp = Prefs.store
        if (!launchCounted) {
            launchCounted = true
            sp.edit().putInt("notify.launches", sp.getInt("notify.launches", 0) + 1).apply()
        }
        if (sp.getBoolean("notify.asked", false) || Onboarding.pending || sp.getInt("notify.launches", 0) < 2) return@LaunchedEffect
        sp.edit().putBoolean("notify.asked", true).apply()
        if (!PrayerNotifier.notificationsAllowed(context)) { primer = true; ReviewPrompt.primerOpen = true }
    }
    if (primer) PermissionPrimer(PermissionKind.NOTIFY, onAllow = {
        primer = false; ReviewPrompt.primerOpen = false
        runCatching { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }, onNotNow = { primer = false; ReviewPrompt.primerOpen = false })
}

/** Güneş/Ay bildirimi ayrıntısı (2. analiz #152): olaylar, önceden haber verme, (Güneş için) günler */
@Composable
private fun SunMoonOptions(moon: Boolean, changed: () -> Unit) {
    var events by remember { mutableStateOf(if (moon) SunMoonPrefs.moonEvents else SunMoonPrefs.sunEvents) }
    var lead by remember { mutableIntStateOf(if (moon) SunMoonPrefs.moonLead else SunMoonPrefs.sunLead) }
    var days by remember { mutableStateOf(SunMoonPrefs.sunDays) }
    val all = if (moon) SunMoonPrefs.MOON_EVENTS else SunMoonPrefs.SUN_EVENTS
    fun label(e: String) = when (e) {
        "new", "full" -> L("nature.phases.$e"); "quarter" -> L("moon.ev.quarters"); "super" -> L("moon.ev.super"); "eclipse" -> L("moon.ev.eclipse")
        "sunrise" -> L("nature.sunrise"); "sunset" -> L("nature.sunset"); "goldenAm" -> L("nature.goldenAm"); else -> L("nature.goldenPm")
    }
    @Composable
    fun chip(text: String, on: Boolean, onClick: () -> Unit) {
        Text(text, Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(if (on) Theme.c.accent else Theme.c.surface2).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp), color = if (on) Color.White else Theme.c.text, fontSize = 13.sp)
    }
    Column(Modifier.fillMaxWidth().padding(start = 50.dp, end = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (e in all) chip(label(e), e in events) {
                events = if (e in events) events - e else events + e
                if (moon) SunMoonPrefs.moonEvents = events else SunMoonPrefs.sunEvents = events
                changed()
            }
        }
        Text(L("notify.lead"), color = Theme.c.muted, fontSize = 12.sp)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (m in if (moon) SunMoonPrefs.MOON_LEADS else SunMoonPrefs.SUN_LEADS) chip(SunMoonPrefs.leadLabel(m), m == lead) {
                lead = m
                if (moon) SunMoonPrefs.moonLead = m else SunMoonPrefs.sunLead = m
                changed()
            }
        }
        if (!moon) {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (d in 1..7) chip(L("tools.alarm.dayNames.${d - 1}"), d in days) {
                    days = if (d in days) days - d else days + d
                    SunMoonPrefs.sunDays = days
                    changed()
                }
            }
        }
    }
}

/** Fotoğraf ışığı bildirimi ayrıntısı (9 Kasım 2026; iOS'taki PhotoOptionsView ile aynı): ışık seçimi, kaç dakika önce */
@Composable
private fun PhotoOptions(changed: () -> Unit) {
    var events by remember { mutableStateOf(PhotoPrefs.events) }
    var lead by remember { mutableIntStateOf(PhotoPrefs.lead) }
    @Composable
    fun chip(text: String, on: Boolean, onClick: () -> Unit) {
        Text(text, Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(if (on) Theme.c.accent else Theme.c.surface2).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp), color = if (on) Theme.c.onAccent else Theme.c.text, fontSize = 13.sp)
    }
    Column(Modifier.fillMaxWidth().padding(start = 50.dp, end = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (e in PhotoPrefs.EVENT_IDS) chip(PhotoPrefs.label(e), e in events) {
                events = if (e in events) events - e else events + e
                PhotoPrefs.events = events
                changed()
            }
        }
        Text(L("notify.lead"), color = Theme.c.muted, fontSize = 12.sp)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (m in PhotoPrefs.LEADS) chip(SunMoonPrefs.leadLabel(m), m == lead) {
                lead = m
                PhotoPrefs.lead = m
                changed()
            }
        }
    }
}

/** Sünnet oruç bildirimi ayrıntısı (10 Kasım 2026; iOS'taki FastingOptionsView ile aynı): hangi oruçlar */
@Composable
internal fun FastingOptions(changed: () -> Unit) {
    var kinds by remember { mutableStateOf(SunnahFasts.kinds()) }
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(start = 50.dp, end = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (k in SunnahFasts.KINDS) {
            val on = k in kinds
            Text(L("fast.$k"), Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                .background(if (on) Theme.c.accent else Theme.c.surface2)
                .clickable { kinds = if (on) kinds - k else kinds + k; SunnahFasts.setKinds(kinds); changed() }
                .padding(horizontal = 12.dp, vertical = 6.dp), color = if (on) Theme.c.onAccent else Theme.c.text, fontSize = 13.sp)
        }
    }
}
