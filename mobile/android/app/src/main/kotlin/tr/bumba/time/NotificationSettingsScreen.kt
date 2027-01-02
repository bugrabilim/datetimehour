package tr.bumba.time

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch
import tr.bumba.time.core.Prayer

/**
 * Vakit bildirimleri bölümü (iOS'taki PrayerNotifySection), Ayarlar › Bildirimler'in içinde: aç/kapat, hangi vakitler, kaç dakika önce, ses
 * (sesli duyuru, kısa zil, telefonun sesi) ve "Dinle". Bildirim izni yalnız açarken istenir (Android 13+);
 * tam zamanlı alarm izni yoksa (Android 12+) izin satırı gösterilir.
 */
@Composable
fun PrayerNotifySection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    NotifyPrefs.load()
    val enabled = NotifyPrefs.enabled
    var denied by remember { mutableStateOf(false) }
    var exact by remember { mutableStateOf(PrayerNotifier.exactAllowed(context)) }
    var voice by remember { mutableStateOf<NotificationSounds.VoiceStatus?>(null) }
    // Ayarlardan dönünce izinler yeniden okunur
    var resumed by remember { mutableIntStateOf(0) }
    var masterVer by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumed++
        onPauseOrDispose {}
    }
    LaunchedEffect(resumed) {
        exact = PrayerNotifier.exactAllowed(context)
        denied = enabled && !PrayerNotifier.notificationsAllowed(context)
        if (enabled) PrayerNotifier.rescheduleSoon(context)
    }
    LaunchedEffect(NotifyPrefs.sound, enabled) {
        if (enabled && NotifyPrefs.sound == "voice" && voice == null) voice = runCatching { NotificationSounds.voiceStatus(context) }.getOrNull()
    }
    fun changed() { PrayerNotifier.rescheduleSoon(context); masterVer++ }

    // Ana anahtar yok (27 Aralık 2026, patronun isteği): vakitler tek tek açılır. Kapalıyken (ilk kurulumda "Hayır"
    // ya da eski sürümde kapatılmış) bir vakit açılırsa yalnız o vakit seçilir ve bildirimler açılır.
    var pending by remember { mutableStateOf<Prayer?>(null) }
    fun turnOn(p: Prayer) {
        NotifyPrefs.savePrayers(if (NotifyPrefs.enabled) NotifyPrefs.prayers + p else setOf(p))
        NotifyPrefs.saveEnabled(true)
        denied = !PrayerNotifier.notificationsAllowed(context)
        changed()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        pending?.let { turnOn(it) }
        pending = null
        denied = !ok
        changed()
    }
    fun toggle(p: Prayer, on: Boolean) {
        if (!on) {
            NotifyPrefs.savePrayers(NotifyPrefs.prayers - p)
            changed()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.notificationsAllowed(context)) {
            pending = p
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        turnOn(p)
    }
    // Başlıktaki ana anahtar (2 Ocak 2027, patronun isteği): açıkken vakitler görünür; hiç vakit seçili değilse beş vakit gelir
    var pendingMaster by remember { mutableStateOf(false) }
    fun masterOn() {
        if (NotifyPrefs.prayers.isEmpty()) NotifyPrefs.savePrayers(PrayerAlerts.DEFAULT_PRAYERS)
        NotifyPrefs.saveEnabled(true)
        denied = !PrayerNotifier.notificationsAllowed(context)
        changed()
    }
    val masterPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (pendingMaster) masterOn()
        pendingMaster = false
        denied = !ok
    }
    fun master(on: Boolean) {
        if (!on) { NotifyPrefs.saveEnabled(false); changed(); return }
        if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.notificationsAllowed(context)) {
            pendingMaster = true
            masterPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        masterOn()
    }
    fun openNotifySettings() = context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    // 1 Ocak 2027 (patronun isteği): ayrı sayfa değil, Ayarlar › Bildirimler'in içinde; Vakitler › Daha fazla › Bildirimler oraya gider
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Düzen: izin satırı (yalnız izin yoksa),
        // vakitler (sık satırlar, vaktin adına dokununca o vaktin süre, ses, günleri), genel bildirim zamanı ve ses,
        // en altta kilit ekranında sıradaki vakit ve (Android) sessize alma. iOS'taki NotificationSettingsView ile aynı.
        // Tek izin satırı (27 Aralık 2026, patronun isteği): önce bildirim izni, o varsa Android 12+'da
        // "Alarmlar ve hatırlatıcılar" (bildirim tam dakikasında gelsin diye); ikisi de varsa satır yok
        val exactMissing = enabled && NotifyPrefs.prayers.isNotEmpty() && !exact && Build.VERSION.SDK_INT >= 31
        // Bildirim izni satırı 2 Ocak 2027'den beri sayfanın en üstünde (NotificationsScreen); burada yalnız "Alarmlar ve hatırlatıcılar"
        if (!denied && exactMissing) PermLine(L("notify.permOff"), L("notify.permAllow")) {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)))
        }
        // Vakit bölümündeki "Tüm bildirimler" 1 Ocak 2027'de sayfanın en üstüne taşındı (alarmlar dahil hepsini kapatır)
        PrayersCard(changed = { changed() }, toggle = ::toggle, master = ::master)
        // Zaman ve ses; Cuma ve öbür hatırlatmalar 2 Ocak 2027'den beri sabah özetinin kutusunda (patronun isteği)
        if (enabled && NotifyPrefs.prayers.isNotEmpty()) {
            AppCard {
              run {
                ChoiceRow(L("notify.timing"), leadLabel(NotifyPrefs.lead), PrayerAlerts.LEAD_CHOICES.mapIndexed { i, m -> i to leadLabel(m) }) { i ->
                    NotifyPrefs.saveLead(PrayerAlerts.LEAD_CHOICES[i]); changed()
                }
                // Ses seçimi (2 Ocak 2027, patronun isteği): "Dinle" yerine basılabilir satırlar; seçilen ses hemen çalar.
                // 1–3 sesli duyuru, kısa zil, telefonun sesi; 4 ezan; 5 diğer sesler (içi araştırmadan sonra dolacak).
                // Ezan seçiliyken altında ezan sesleri.
                Text(L("notify.sound"), color = Theme.c.muted, fontSize = 13.sp)
                for (x in SOUND_BUTTONS) {
                    SoundOption(L("notify.sound.$x"), NotifyPrefs.sound == x) {
                        NotifyPrefs.saveSound(x); changed()
                        scope.launch { NotificationSounds.preview(context, x, if (x == "adhan") 0 else NotifyPrefs.lead) }
                    }
                }
                SoundOption(L("notify.sound.more"), false, enabled = false) {}
                if (NotifyPrefs.sound == "adhan") {
                    Text(L("notify.adhanVoice"), color = Theme.c.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    for (v in NotifyPrefs.ADHAN_VOICES) {
                        SoundOption(L("notify.adhan.$v"), NotifyPrefs.adhanVoice == v) {
                            NotifyPrefs.saveAdhanVoice(v); changed()
                            scope.launch { NotificationSounds.preview(context, "adhan", 0) }
                        }
                    }
                }
                if (NotifyPrefs.sound == "voice" && voice != null && voice != NotificationSounds.VoiceStatus.GOOD) {
                    Text(L("notify.sound.betterAndroid"), color = Theme.c.muted, fontSize = 13.sp)
                }
              }
            }
        }
        // Sessize alma ve vakitte alarm kalktı (27 Aralık 2026, patronun isteği)
        // Diğer hatırlatmalar (Cuma, "Kıldınız mı?"…) namaz kutusunun altında, namaz anahtarı açıkken (2 Ocak 2027, patronun
        // isteği: namaz ve genel bildirimler ayrı)

    }
}

/** Vakitlere bağlı diğer hatırlatmalar (2 Ocak 2027, patronun isteği): Ayarlar › Bildirimler'de sabah ve akşam özetinin
 *  altında, aynı kutuda. Ramazan'da ve önceki hafta sahur alarmı; Cuma ve "Kıldınız mı?" varsayılan açık, Güneş Kâbe'nin
 *  üstünde, sünnet oruçlar kapalı. Kilit ekranında sıradaki vakit ve kamet kalktı (kilit ekranında yalnız hava). */
@Composable
internal fun PrayerReminderRows(changed: () -> Unit) {
    val rState = remember { Ramadan.state(AppPlace.current().today(java.time.Instant.now())) }
    if (rState.phase == Ramadan.Phase.SOON || rState.phase == Ramadan.Phase.DURING) {
        SahurAlarmRow { changed() }
        RowDivider()
    }
    FeatureToggle(NotifyFeature.FRIDAY, "mosque", Theme.c.gold, changed)
    RowDivider()
    FeatureToggle(NotifyFeature.PRAYED, "checklist", Theme.c.gold, changed)
    RowDivider()
    FeatureToggle(NotifyFeature.QIBLA, "kaaba", Theme.c.gold, changed)
    RowDivider()
    val fastOn = FeatureToggle(NotifyFeature.FASTING, "star_crescent", Theme.c.gold, changed)
    if (fastOn) FastingOptions(changed)
}

/** Tek satırlık izin uyarısı ve düğmesi */
@Composable
internal fun PermLine(text: String, action: String, onClick: () -> Unit) {
    AppCard(padding = 12, background = Theme.c.accentSoft) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f).padding(start = 8.dp), color = Theme.c.text, fontSize = 14.sp)
            TextButton(onClick = onClick) { Text(action, color = Theme.c.accent, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Vakitler (2. analiz #54 ile birleşik): her vakit tek satır, anahtar; satıra dokununca o vaktin süre, ses ve günleri
    (boşsa genel ayar) */
@Composable
private fun PrayersCard(changed: () -> Unit, toggle: (Prayer, Boolean) -> Unit, master: (Boolean) -> Unit) {
    @Suppress("UNUSED_VARIABLE") val v = NotifyPrefs.perVersion
    var open by remember { mutableStateOf<Prayer?>(null) }
    val selected = if (NotifyPrefs.enabled) NotifyPrefs.prayers else emptySet()
    AppCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { SectionTitle(L("notify.cat.prayer")) }
            SoftSwitch(NotifyPrefs.enabled, { master(it) }, main = true)
        }
        if (NotifyPrefs.enabled) for (p in Prayer.entries) {
            val on = p in selected
            val lead = NotifyPrefs.leadFor(p)
            val snd = NotifyPrefs.rawSoundFor(p)
            val days = NotifyPrefs.days(p)
            val custom = lead >= 0 || snd.isNotEmpty() || days.isNotEmpty()
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(enabled = on) { open = if (open == p) null else p },
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.title, color = Theme.c.text, fontSize = 16.sp)
                    if (on && custom) Text(leadLabel(if (lead >= 0) lead else NotifyPrefs.lead) + " · " + L("notify.perPrayer.custom"),
                        color = Theme.c.muted, fontSize = 12.sp)
                }
                // Sık liste: anahtarın en küçük dokunma alanı 36 dp (satırın tamamı 40 dp)
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 36.dp,
                ) {
                    SoftSwitch(on, { x ->
                        toggle(p, x)
                        if (!x && open == p) open = null
                    }, modifier = Modifier.scale(0.85f), colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
                }
            }
            if (on && open == p) {
                val leads = listOf(-1) + PrayerAlerts.LEAD_CHOICES
                ChoiceRow(L("notify.timing"), leadLabel(lead), leads.mapIndexed { i, m -> i to leadLabel(m) }) { i ->
                    NotifyPrefs.saveLeadFor(p, leads[i]); changed()
                }
                val sounds = listOf("") + NotifyPrefs.SOUNDS
                ChoiceRow(L("notify.sound"), soundLabel(snd), sounds.mapIndexed { i, s -> i to soundLabel(s) }) { i ->
                    NotifyPrefs.saveSoundFor(p, sounds[i]); changed()
                }
                Text(L("notify.perPrayer.days"), color = Theme.c.muted, fontSize = 13.sp)
                Ltr {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (d in 1..7) {
                            val dOn = d in days
                            androidx.compose.foundation.layout.Box(
                                Modifier.weight(1f).heightIn(min = 34.dp)
                                    .then(Modifier.clickable { NotifyPrefs.saveDays(p, if (dOn) days - d else days + d); changed() })
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(L("tools.alarm.dayNames.${d - 1}"), color = if (dOn) Theme.c.accent else Theme.c.muted,
                                    fontSize = 12.sp, fontWeight = if (dOn) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        if (selected.isNotEmpty()) Text(L("notify.perPrayer.tap"), color = Theme.c.muted, fontSize = 13.sp)
    }
}

/** Ses düğmelerinin sırası: üç basit ses, sonra ezan */
private val SOUND_BUTTONS = listOf("voice", "chime", "system", "adhan")

/** Basılabilir ses satırı: seçili olan vurgu zeminli ve işaretli */
@Composable
private fun SoundOption(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Theme.c
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(if (selected) c.accentSoft else c.surface2)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = if (!enabled) c.faint else if (selected) c.accent else c.text,
            fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        if (selected) Icon(Icons.Filled.Check, null, tint = c.accent)
    }
}

private fun leadLabel(m: Int): String = when {
    m < 0 -> L("notify.perPrayer.general")
    m == 0 -> L("notify.lead.zero")
    else -> T("notify.lead.minutes", m)
}

private fun soundLabel(s: String): String = if (s.isEmpty()) L("notify.perPrayer.general") else L("notify.sound.$s")
