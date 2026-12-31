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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayCircle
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
 * Vakit bildirimleri ayarı (iOS'taki NotificationSettingsView): aç/kapat, hangi vakitler, kaç dakika önce, ses
 * (sesli duyuru, kısa zil, telefonun sesi) ve "Dinle". Bildirim izni yalnız açarken istenir (Android 13+);
 * tam zamanlı alarm izni yoksa (Android 12+) izin satırı gösterilir.
 */
@Composable
fun NotificationSettingsScreen(onBack: () -> Unit) {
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
        if (enabled) PrayerNotifier.reschedule(context)
    }
    LaunchedEffect(NotifyPrefs.sound, enabled) {
        if (enabled && NotifyPrefs.sound == "voice" && voice == null) voice = runCatching { NotificationSounds.voiceStatus(context) }.getOrNull()
    }
    fun changed() { PrayerNotifier.reschedule(context); masterVer++ }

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
    fun openNotifySettings() = context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
    )

    Column(Modifier.fillMaxSize()) {
    // Vakitler'in alt sayfalarında başlık görünür (28 Aralık 2026, patronun kararı, soru 13)
    SubBar(L("settings.notifications"), onBack)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Düzen: izin satırı (yalnız izin yoksa),
        // vakitler (sık satırlar, vaktin adına dokununca o vaktin süre, ses, günleri), genel bildirim zamanı ve ses,
        // en altta kilit ekranında sıradaki vakit ve (Android) sessize alma. iOS'taki NotificationSettingsView ile aynı.
        // Tek izin satırı (27 Aralık 2026, patronun isteği): önce bildirim izni, o varsa Android 12+'da
        // "Alarmlar ve hatırlatıcılar" (bildirim tam dakikasında gelsin diye); ikisi de varsa satır yok
        val exactMissing = enabled && NotifyPrefs.prayers.isNotEmpty() && !exact && Build.VERSION.SDK_INT >= 31
        if (denied || exactMissing) PermLine(L("notify.permOff"), L("notify.permAllow")) {
            if (denied) {
                if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.notificationsAllowed(context) && pending == null) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else openNotifySettings()
            } else context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName)))
        }
        // Tek dokunuşla hepsi (31 Aralık 2026, patronun isteği): vakitler ve diğer hatırlatmalar. Açınca beş vakit ve
        // varsayılan hatırlatmalar (Cuma, sünnet oruçlar, "Kıldınız mı?") gelir. iOS'taki NotificationSettingsView ile aynı.
        val others = listOf(NotifyFeature.FRIDAY, NotifyFeature.QIBLA, NotifyFeature.FASTING, NotifyFeature.KAMET, NotifyFeature.PRAYED)
        val anyOn = (enabled && NotifyPrefs.prayers.isNotEmpty()) || others.any { FeaturePrefs.isOn(it) }
        AppCard(padding = 4) {
            ToggleRow("bell", Theme.c.accent, L("notify.master"), "", anyOn) { on ->
                listOf(NotifyFeature.FRIDAY, NotifyFeature.FASTING, NotifyFeature.PRAYED).forEach { FeaturePrefs.set(it, on) }
                if (!on) {
                    FeaturePrefs.set(NotifyFeature.QIBLA, false); FeaturePrefs.set(NotifyFeature.KAMET, false)
                    NotifyPrefs.saveEnabled(false)
                    changed()
                } else {
                    if ((NotifyPrefs.prayers - Prayer.SUNRISE).isEmpty()) NotifyPrefs.savePrayers(PrayerAlerts.DEFAULT_PRAYERS)
                    toggle(Prayer.FAJR, true)
                }
                masterVer++
            }
        }
        PrayersCard(changed = { changed() }, toggle = ::toggle)
        if (enabled && NotifyPrefs.prayers.isNotEmpty()) {
            AppCard {
                ChoiceRow(L("notify.timing"), leadLabel(NotifyPrefs.lead), PrayerAlerts.LEAD_CHOICES.mapIndexed { i, m -> i to leadLabel(m) }) { i ->
                    NotifyPrefs.saveLead(PrayerAlerts.LEAD_CHOICES[i]); changed()
                }
                ChoiceRow(L("notify.sound"), L("notify.sound.${NotifyPrefs.sound}"), NotifyPrefs.SOUNDS.mapIndexed { i, x -> i to L("notify.sound.$x") }) { i ->
                    NotifyPrefs.saveSound(NotifyPrefs.SOUNDS[i]); changed()
                }
                if (NotifyPrefs.sound == "adhan") {
                    ChoiceRow(L("notify.adhanVoice"), L("notify.adhan.${NotifyPrefs.adhanVoice}"), NotifyPrefs.ADHAN_VOICES.mapIndexed { i, v -> i to L("notify.adhan.$v") }) { i ->
                        NotifyPrefs.saveAdhanVoice(NotifyPrefs.ADHAN_VOICES[i]); changed()
                    }
                }
                // Dinle: küçük düğme (ezan kaydının atfı Hakkında'da)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { scope.launch { NotificationSounds.preview(context, NotifyPrefs.sound, NotifyPrefs.lead) } },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Theme.c.accent),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) {
                        Icon(Icons.Filled.PlayCircle, null, tint = Theme.c.accent)
                        Text("  " + L("notify.sound.preview"), color = Theme.c.accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
                if (NotifyPrefs.sound == "voice" && voice != null && voice != NotificationSounds.VoiceStatus.GOOD) {
                    Text(L("notify.sound.betterAndroid"), color = Theme.c.muted, fontSize = 13.sp)
                }
            }
        }
        // Sessize alma ve vakitte alarm kalktı (27 Aralık 2026, patronun isteği)
        // Diğer hatırlatmalar (27 Aralık 2026, patronun isteği; Ayarlar › Bildirimler'den taşındı): Ramazan'da ve
        // Ramazan'dan önceki hafta sahur alarmı, Cuma, Rashdul Qiblat, sünnet oruçlar
        Text(L("notify.otherTitle"), Modifier.padding(top = 6.dp), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp,
            fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
        val rState = remember { Ramadan.state(AppPlace.current().today(java.time.Instant.now())) }
        if (rState.phase == Ramadan.Phase.SOON || rState.phase == Ramadan.Phase.DURING) {
            AppCard { SahurAlarmRow { resumed++ } }
        }
        androidx.compose.runtime.key(masterVer) {
        AppCard(padding = 4) {
            // Kilit ekranında sıradaki vakit (31 Aralık 2026, patronun isteği): varsayılan kapalı; açılınca kilit ekranındaki
            // hava kapanır, kilit ekranında aynı anda tek gösterim
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var livePrayer by remember { mutableStateOf(Prefs.store.getBoolean(LiveNotifications.PRAYER_KEY, false)) }
            ToggleRow("mosque", Theme.c.gold, L("live.prayer.toggle"), "", livePrayer) {
                livePrayer = it
                LiveNotifications.setPrayer(ctx, it)
            }
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Theme.c.border.copy(alpha = 0.5f))
            FeatureToggle(NotifyFeature.FRIDAY, "mosque", Theme.c.gold, ::changed)
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Theme.c.border.copy(alpha = 0.5f))
            FeatureToggle(NotifyFeature.QIBLA, "kaaba", Theme.c.gold, ::changed)
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Theme.c.border.copy(alpha = 0.5f))
            val fastOn = FeatureToggle(NotifyFeature.FASTING, "star_crescent", Theme.c.gold, ::changed)
            if (fastOn) FastingOptions(::changed)
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Theme.c.border.copy(alpha = 0.5f))
            val kametOn = FeatureToggle(NotifyFeature.KAMET, "bell", Theme.c.gold, ::changed)
            if (kametOn) KametOptions(::changed)
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Theme.c.border.copy(alpha = 0.5f))
            FeatureToggle(NotifyFeature.PRAYED, "checklist", Theme.c.gold, ::changed)
        }
        }
    }
    }
}

/** Kamet hatırlatmasının vakitten sonraki dakikası */
@Composable
private fun KametOptions(changed: () -> Unit) {
    var min by remember { mutableStateOf(FeaturePrefs.kametMinutes) }
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(start = 50.dp, end = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (m in FeaturePrefs.KAMET_MINUTES) {
            val on = m == min
            Text(T("notify.kamet.after", m), Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                .background(if (on) Theme.c.accent else Theme.c.surface2)
                .clickable { min = m; FeaturePrefs.kametMinutes = m; changed() }
                .padding(horizontal = 12.dp, vertical = 6.dp), color = if (on) Theme.c.onAccent else Theme.c.text, fontSize = 13.sp)
        }
    }
}

/** Tek satırlık izin uyarısı ve düğmesi */
@Composable
private fun PermLine(text: String, action: String, onClick: () -> Unit) {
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
private fun PrayersCard(changed: () -> Unit, toggle: (Prayer, Boolean) -> Unit) {
    @Suppress("UNUSED_VARIABLE") val v = NotifyPrefs.perVersion
    var open by remember { mutableStateOf<Prayer?>(null) }
    val selected = if (NotifyPrefs.enabled) NotifyPrefs.prayers else emptySet()
    AppCard {
        SectionTitle(L("notify.toggleTitle"))
        for (p in Prayer.entries) {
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

private fun leadLabel(m: Int): String = when {
    m < 0 -> L("notify.perPrayer.general")
    m == 0 -> L("notify.lead.zero")
    else -> T("notify.lead.minutes", m)
}

private fun soundLabel(s: String): String = if (s.isEmpty()) L("notify.perPrayer.general") else L("notify.sound.$s")
