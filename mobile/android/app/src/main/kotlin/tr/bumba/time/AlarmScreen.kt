package tr.bumba.time

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.outlined.Alarm
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.media.RingtoneManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.TimeInput
import androidx.compose.ui.semantics.semantics
import java.time.LocalTime

/** Alarmlar (iOS'taki AlarmsView): liste, aç/kapat, dokununca düzenle, + ile yeni; uygulama kapalıyken de çalar */
@Composable
fun AlarmScreen(onGeo: () -> Unit = {}) {
    // İzinler sayfaya ilk girişte (24 Aralık 2026, patronun kararı, soru 114)
    PageGate("alarm", listOf("exactAlarm", "fullScreen", "mic"))
    val context = LocalContext.current
    var items by remember { mutableStateOf(AlarmItem.load()) }
    var editing by remember { mutableStateOf<AlarmItem?>(null) }
    // İzinler sayfaya her dönüşte yeniden okunur (Ayarlar'dan izin verilip dönülebilir)
    var exact by remember { mutableStateOf(AlarmScheduler.canExact(context)) }
    var notify by remember { mutableStateOf(AlarmScheduler.canNotify(context)) }
    LifecycleResumeEffect(Unit) {
        exact = AlarmScheduler.canExact(context)
        notify = AlarmScheduler.canNotify(context)
        items = AlarmItem.load()
        onPauseOrDispose { }
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notify = it }
    // İzin öncesi kısa açıklama (2. analiz #80): bu ekranda bir kez
    var primer by remember { mutableStateOf(false) }
    var primed by remember { mutableStateOf(false) }

    fun update(list: List<AlarmItem>) {
        items = list.sortedWith(compareBy({ it.hour }, { it.minute }))
        AlarmItem.save(items)
        AlarmScheduler.sync(context, items)
        AlarmSong.cleanup(context, items)
        // Bildirim izni ilk alarm eklenirken istenir (Android 13+)
        if (!notify && !primed && Build.VERSION.SDK_INT >= 33 && items.any { it.enabled }) { primed = true; primer = true }
    }
    if (primer) PermissionPrimer(PermissionKind.ALARM, onAllow = {
        primer = false
        askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }, onNotNow = { primer = false })

    var quickMsg by remember { mutableStateOf("") }
    val nowMs = rememberNow().toEpochMilli()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Sıradaki alarm listenin üstünde tek satır (25 Aralık 2026 sadeleştirmesi)
        NextAlarmLine(items, nowMs)
        // Uyku planının kalkış alarmı ayrı başlıkta (2. analiz #52)
        val sleepItems = items.filter { it.sleepPlan }
        val list = items.filter { !it.sleepPlan }
        for ((heading, group) in listOf(L("alarm.sleepSection") to sleepItems, "" to list)) {
        if (heading.isNotEmpty() && group.isEmpty()) continue
        if (heading.isNotEmpty()) Text(heading, color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
        AppCard(padding = 4) {
            // Boş durum (2. analiz #96)
            // Düğme yok: "Alarm ekle" yalnız sayfanın altında (29 Aralık 2026, patronun isteği)
            if (group.isEmpty()) EmptyState(Icons.Outlined.Alarm, L("tools.alarm.none").trimEnd('.', '。', '۔'), L("empty.alarm.text"))
            // Tablet ve katlanırda iki sütun (2. analiz #145)
            val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
            val rows = if (wide) group.chunked(2) else group.map { listOf(it) }
            rows.forEachIndexed { i, pair ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    for (item in pair) Box(Modifier.weight(1f)) {
                        Row(
                            Modifier.fillMaxWidth().clickable { editing = item }.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Ltr {
                                    Text(item.timeText, color = if (item.enabled) Theme.c.text else Theme.c.muted, fontSize = 40.sp,
                                        fontWeight = FontWeight.Light, style = Tnum)
                                }
                                // Şehir saatine ya da güneşe bağlı alarm (2. analiz #132, #153)
                                item.anchorText?.let {
                                    IconText(if (item.sun.isNotEmpty()) "sun" else "globe", it, Theme.c.muted, fontSize = 13.sp,
                                        iconColor = if (item.sun.isNotEmpty()) Theme.c.gold else Theme.c.sky)
                                }
                                // Görev simgesi (2. analiz #51): 8 Kasım 2026'dan beri emoji yerine iki tonlu simge
                                val taskIcon = AlarmTaskIcon.of(item.effectiveTask)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (taskIcon != null) {
                                        DuoIcon(taskIcon, 16.dp, Theme.c.terra, label = L("alarm.task.${item.effectiveTask}"))
                                        Spacer(Modifier.width(5.dp))
                                    }
                                    Text((if (item.chain.isNotEmpty()) "+${item.chain.size} " else "") + item.title + " · " + item.repeatText +
                                        (if (item.music.isNotEmpty()) " · ♪ " + item.musicName else "") +
                                        (if (item.smart > 0) " · " + L("alarm.smart") else "") + (if (item.preAlarm > 0) " · " + L("alarm.preAlarm") else ""),
                                        color = Theme.c.muted, fontSize = 14.sp)
                                }
                                if (item.sleepPlan) Text(L("alarm.sleepLinked"), color = Theme.c.muted, fontSize = 12.sp)
                                // Sonraki alarm atlanacaksa hangi gün; dokununca geri alınır, değilse "atla"
                                if (item.enabled) {
                                    val skipped = item.skipping
                                    val now = System.currentTimeMillis()
                                    fun day(ms: Long) = Fmt.longDate(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
                                    // Atlanacak çalma: tatiller hesaba katılmış, elle atlama hariç sıradaki
                                    val base = item.copy(skipUntil = 0).nextAt(now)
                                    if (item.holidaySkipped(now)) Text(T("alarm.holidayNext", day(item.nextAt(now))), color = Theme.c.muted, fontSize = 13.sp)
                                    Text(
                                        if (skipped) T("alarm.skipped", day(base)) + " · " + L("alarm.unskip")
                                        else L("alarm.skip"),
                                        Modifier.clickable {
                                            val skip = if (skipped) 0L else base + 60_000L
                                            update(items.map { if (it.id == item.id) it.copy(skipUntil = skip) else it })
                                        }.padding(vertical = 4.dp),
                                        color = if (skipped) Theme.c.muted else Theme.c.accent, fontSize = 13.sp,
                                    )
                                }
                            }
                            SoftSwitch(item.enabled, { on -> update(items.map { if (it.id == item.id) it.copy(enabled = on) else it }) },
                                colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
                        }
                    }
                    if (wide && pair.size == 1) Spacer(Modifier.weight(1f))
                }
                if (i < rows.lastIndex) HorizontalDivider(color = Theme.c.border.copy(alpha = 0.5f))
            }
        }
        }
        // Hızlı alarm (rakip analizi #17): şu andan X dakika sonrasına bir kezlik alarm
        Text(L("alarm.quick"), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
        // Kişinin seçtiği hızlı alarmlar (29 Aralık 2026, patronun isteği; varsayılan 15, 30, 60 dk ve 2 sa)
        var quick by remember { mutableStateOf(QuickAlarms.load()) }
        var quickEdit by remember { mutableStateOf(false) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in quick) {
                Box(
                    Modifier.background(Theme.c.surface2, RoundedCornerShape(50)).clickable {
                        val at = java.time.ZonedDateTime.now().plusMinutes(m.toLong())
                        update(items + AlarmItem(hour = at.hour, minute = at.minute, label = QuickAlarms.label(m), preNotify = 0))
                        quickMsg = T("alarm.quickSet", Fmt.time(at))
                        BadgeStore.hit(Badge.ALARM)
                    }.padding(horizontal = 14.dp, vertical = 8.dp),
                ) { Text(QuickAlarms.label(m), color = Theme.c.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
            Box(
                Modifier.clip(RoundedCornerShape(50)).border(1.dp, Theme.c.border, RoundedCornerShape(50)).clickable { quickEdit = true }
                    .semantics { contentDescription = L("alarm.quickEdit") }.padding(horizontal = 12.dp, vertical = 8.dp),
            ) { DuoIcon("sliders", 18.dp, Theme.c.muted) }
        }
        if (quickEdit) androidx.compose.material3.AlertDialog(
            onDismissRequest = { quickEdit = false },
            confirmButton = { TextButton({ quickEdit = false }) { Text(L("common.done"), color = Theme.c.accent) } },
            title = { Text(L("alarm.quickEdit")) },
            containerColor = Theme.c.bg,
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (m in QuickAlarms.CHOICES) {
                        val on = m in quick
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(if (on) Theme.c.accent else Theme.c.surface2).clickable {
                                quick = if (on) quick - m else (quick + m).sorted()
                                QuickAlarms.save(quick)
                            }.semantics { selected = on }.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) { Text(QuickAlarms.label(m), color = if (on) Theme.c.onAccent else Theme.c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            },
        )
        if (quickMsg.isNotEmpty()) Text(quickMsg, color = Theme.c.text, fontSize = 13.sp)
        // İzin eksikse: dokununca ilgili ayar açılır
        if (items.any { it.enabled } && (!exact || !notify)) {
            Text(
                L("alarm.denied"),
                Modifier.clickable {
                    val intent = if (!exact && Build.VERSION.SDK_INT >= 31)
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                    else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    runCatching { context.startActivity(intent) }
                }.padding(4.dp),
                color = Theme.c.err, fontSize = 14.sp,
            )
        }
        // Takvimdeki etkinliğe alarm ve konuma bağlı hatırlatıcı (rakip analizi listesi #93)
        var calLead by remember { mutableStateOf(Prefs.store.getInt(CalendarAlarm.LEAD_KEY, 15)) }
        var pickingEvent by remember { mutableStateOf(false) }
        // En altta iki düğme: Alarm ekle ve Daha fazla (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md madde 5).
        // Daha fazla: tatil modu, takvimdeki etkinliğe alarm, nasıl çalışır
        var moreOpen by remember { mutableStateOf(false) }
        PageButtons {
            PageButton(L("tools.alarm.add"), Modifier.weight(1f), Icons.Filled.Add) {
                val now = LocalTime.now()
                editing = AlarmItem(hour = now.hour, minute = now.minute)
            }
            PageButton(L("common.more"), Modifier.weight(1f), Icons.Filled.GridView) { moreOpen = true }
        }
        if (moreOpen) androidx.compose.material3.AlertDialog(
            onDismissRequest = { moreOpen = false },
            confirmButton = { androidx.compose.material3.TextButton({ moreOpen = false }) { Text(L("common.done")) } },
            title = { Text(L("common.more")) },
            containerColor = Theme.c.bg,
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Tatil modu (2. analiz #44)
                    VacationCard()
                    AppCard(padding = 12) {
                        ChoiceRow(L("alarm.calLead"), if (calLead == 0) L("alarm.calLead.zero") else T("alarm.preMin", calLead),
                            CalendarAlarm.LEADS.map { it to if (it == 0) L("alarm.calLead.zero") else T("alarm.preMin", it) }) {
                            calLead = it
                            Prefs.store.edit().putInt(CalendarAlarm.LEAD_KEY, it).apply()
                        }
                        Row(Modifier.fillMaxWidth().clickable {
                            DeviceCalendar.reload(context)
                            pickingEvent = true; moreOpen = false
                        }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            DuoIcon("calendar", 20.dp, Theme.c.accent)
                            Text("  " + L("alarm.fromCalendar"), color = Theme.c.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                        // Konuma bağlı hatırlatıcılar ilk Play sürümünde kapalı (GeoAlarms.ENABLED; arka planda konum izni istenmez)
                        if (GeoAlarms.ENABLED) Row(Modifier.fillMaxWidth().clickable { moreOpen = false; onGeo() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            DuoIcon("pin", 20.dp, Theme.c.accent)
                            Text("  " + L("geo.title"), color = Theme.c.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Text(L("alarm.realNote"), color = Theme.c.muted, fontSize = 13.sp)
                }
            },
        )
        if (pickingEvent) {
            CalendarEventDialog(onDismiss = { pickingEvent = false }) { title, start ->
                pickingEvent = false
                val item = CalendarAlarm.item(title, start, calLead)
                if (item == null) quickMsg = L("alarm.fromCalendarPast")
                else {
                    update(items + item)
                    quickMsg = T("alarm.quickSet", Fmt.longDate(start.toLocalDate()) + " " + item.timeText)
                    BadgeStore.hit(Badge.ALARM)
                }
            }
        }
    }

    editing?.let { item ->
        AlarmEditor(
            item,
            isNew = items.none { it.id == item.id },
            onDismiss = { editing = null },
            onDelete = { update(items.filter { it.id != item.id }); editing = null },
        ) { saved ->
            update(items.filter { it.id != saved.id } + saved)
            BadgeStore.hit(Badge.ALARM)
            editing = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlarmEditor(item: AlarmItem, isNew: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit, inDialog: Boolean = true, openSection: String = "", onSave: (AlarmItem) -> Unit) {
    val time = rememberTimePickerState(item.hour, item.minute, is24Hour = !Prefs.h12)
    var label by remember { mutableStateOf(item.label) }
    val context = LocalContext.current
    var days by remember { mutableStateOf(item.days.sorted()) }
    // Esnek tekrar: belirli tarih, iki haftada bir, bitiş tarihi
    var onDate by remember { mutableStateOf(item.date) }
    var every by remember { mutableStateOf(item.every) }
    var anchor by remember { mutableStateOf(item.anchor) }
    var until by remember { mutableStateOf(item.until) }
    var pickDate by remember { mutableStateOf(0) }
    var snooze by remember { mutableStateOf(item.snooze) }
    var sound by remember { mutableStateOf(item.sound) }
    var snoozeMax by remember { mutableStateOf(item.snoozeMax) }
    var rise by remember { mutableStateOf(item.rise) }
    var skipHolidays by remember { mutableStateOf(item.skipHolidays) }
    var sunrise by remember { mutableStateOf(item.sunrise) }
    var task by remember { mutableStateOf(item.task) }
    var taskLevel by remember { mutableStateOf(item.taskLevel) }
    var code by remember { mutableStateOf(item.code) }
    // Fotoğraf görevi: kayıtlı yerin özeti (fotoğraf saklanmaz)
    var wakeCheck by remember { mutableStateOf(item.wakeCheck) }
    var preNotify by remember { mutableStateOf(item.preNotify) }
    var speak by remember { mutableStateOf(item.speak) }
    // Telefondaki şarkı (27 Aralık 2026, iOS'taki gibi) ve akıllı alarm penceresi
    var music by remember { mutableStateOf(Triple(item.music, item.musicName, item.musicStart)) }
    var link by remember { mutableStateOf(item.link) }
    var smart by remember { mutableStateOf(item.smart) }
    var preAlarm by remember { mutableStateOf(item.preAlarm) }
    // 2. analiz #40, #132, #153, #34, #39
    var snoozeShrink by remember { mutableStateOf(item.snoozeShrink) }
    var snoozeEnd by remember { mutableStateOf(item.snoozeEnd) }
    var tz by remember { mutableStateOf(item.tz) }
    var sun by remember { mutableStateOf(item.sun) }
    var sunOffset by remember { mutableStateOf(item.sunOffset) }
    var chain by remember { mutableStateOf(item.chain) }
    var tryTask by remember { mutableStateOf(false) }
    // Zil sesi seçici (sistem penceresi); "Sessiz" seçilirse varsayılana dönülür
    val pickSound = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = r.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            sound = uri?.takeIf { it != RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) }?.toString() ?: ""
        }
    }
    // Düzen (29 Aralık 2026, patronun isteği "çok karışık, düzene sok"): tam ekran sayfa; üstte saat, ad ve günler,
    // altında açılır bölümler (Ses, Erteleme, Uyanma, Alarmdan önce, Saat neye göre); her bölüm kapalıyken seçilenleri
    // tek satırda yazar. Uzun açıklamalar sonda "Nasıl çalışır?"ta.
    var open by remember { mutableStateOf(openSection) }
    fun sw(on: Boolean, set: (Boolean) -> Unit) = @Composable { SoftSwitch(on, set, colors = SwitchDefaults.colors(checkedTrackColor = Theme.c.accent)) }
    @Composable fun ToggleLine(title: String, on: Boolean, set: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
            sw(on, set)()
        }
    }
    @Composable fun Section(id: String, title: String, summary: String, content: @Composable () -> Unit) {
        val isOpen = open == id
        AppCard(padding = 14, spacing = 4) {
            Row(Modifier.fillMaxWidth().clickable { open = if (isOpen) "" else id }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    if (!isOpen) Text(summary, color = Theme.c.muted, fontSize = 13.sp, maxLines = 2)
                }
                Icon(if (isOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = Theme.c.muted)
            }
            if (isOpen) content()
        }
    }
    fun offOr(v: Int, f: (Int) -> String) = if (v == 0) L("alarm.snoozeOff") else f(v)
    fun preText(m: Int) = if (m == 0) L("alarm.preOff") else T("alarm.preMin", m)
    val soundName = when {
        music.first.isNotEmpty() -> music.second
        AlarmTones.id(sound) != null -> L("tone.${AlarmTones.id(sound)}")
        else -> AlarmScheduler.soundTitle(context, sound)
    }
    val soundSummary = (listOf(soundName) + listOfNotNull(
        if (MusicLink.normalize(link).isNullOrEmpty()) null else L("alarm.link"),
        if (rise) L("alarm.rise") else null, if (speak) L("alarm.speak") else null,
    )).joinToString(" · ")
    val snoozeSummary = if (snooze == 0) L("alarm.snoozeOff") else (listOf(T("alarm.snoozeMin", snooze)) + listOfNotNull(
        if (snoozeMax > 0) T("alarm.snoozeMax.n", snoozeMax) else null, if (snoozeShrink) L("alarm.snoozeShrink") else null,
        snoozeEnd.takeIf { it.isNotEmpty() }?.let { L("alarm.snoozeEnd") + " " + it },
    )).joinToString(" · ")
    val wakeSummary = listOfNotNull(
        if (task != "none") L("alarm.task.$task") else null, if (wakeCheck) L("alarm.wakeCheck") else null,
        if (smart > 0) L("alarm.smart") else null, if (sunrise > 0) L("alarm.sunrise") else null,
    ).joinToString(" · ").ifEmpty { L("alarm.sec.default") }
    val beforeSummary = listOfNotNull(
        if (preNotify > 0) L("alarm.pre") + " · " + T("alarm.preMin", preNotify) else null,
        if (preAlarm > 0) L("alarm.preAlarm") + " · " + T("alarm.preMin", preAlarm) else null,
    ).joinToString(" · ").ifEmpty { L("alarm.preOff") }
    val baseNames = listOf("phone", "city", "rise", "set")
    val base = when { sun == "rise" -> 2; sun == "set" -> 3; tz.isNotEmpty() -> 1; else -> 0 }

    fun save() {
        onSave(item.copy(hour = time.hour, minute = time.minute, label = label.trim(), days = days, enabled = true,
            music = music.first, musicName = music.second, musicStart = music.third, link = MusicLink.normalize(link) ?: "", smart = smart, preAlarm = preAlarm,
            snooze = snooze, skipUntil = 0, sound = sound, snoozeMax = snoozeMax, rise = rise,
            skipHolidays = skipHolidays && days.isNotEmpty(), sunrise = sunrise, task = task, taskLevel = taskLevel,
            code = code, wakeCheck = wakeCheck, preNotify = preNotify, speak = speak,
            date = if (days.isEmpty()) onDate else "", every = if (days.isEmpty()) 1 else every, anchor = anchor,
            until = if (days.isEmpty()) "" else until,
            snoozeShrink = snoozeShrink, snoozeEnd = snoozeEnd, tz = if (sun.isEmpty()) tz else "", sun = sun,
            sunOffset = sunOffset, chain = if (task == "none") emptyList() else chain.filter { it != "none" }))
    }

    val page = @Composable {
        Column(Modifier.fillMaxSize().background(Theme.c.bg).systemBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text(L("alarm.cancel"), color = Theme.c.muted, fontSize = 16.sp) }
                Text(L(if (isNew) "alarm.new" else "tools.alarm.timeLabel"), Modifier.weight(1f), color = Theme.c.text, fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                TextButton(onClick = { save() }) { Text(L("alarm.save"), color = Theme.c.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sun.isEmpty()) Ltr {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TimeInput(time, colors = TimePickerDefaults.colors(
                            timeSelectorSelectedContainerColor = Theme.c.accentSoft,
                            timeSelectorSelectedContentColor = Theme.c.accent,
                            periodSelectorSelectedContainerColor = Theme.c.accentSoft,
                            periodSelectorSelectedContentColor = Theme.c.accent,
                            periodSelectorBorderColor = Theme.c.border,
                        ))
                    }
                }
                OutlinedTextField(label, { label = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(L("tools.alarm.labelLabel")) }, placeholder = { Text(L("tools.alarm.labelPlaceholder")) })
                // Günler ve tekrar: hep açık
                AppCard(padding = 14, spacing = 8) {
                    Text(L("alarm.days"), color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Ltr {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (d in 1..7) {
                                val on = d in days
                                Box(
                                    Modifier.weight(1f).height(36.dp).clip(CircleShape)
                                        .background(if (on) Theme.c.accent else Theme.c.surface2)
                                        .clickable { days = if (on) days - d else (days + d).sorted() }
                                        .semantics { selected = on },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(L("tools.alarm.dayNames.${d - 1}"), color = if (on) Theme.c.onAccent else Theme.c.text,
                                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                    Text(item.copy(days = days, date = onDate, every = every, anchor = anchor, until = until).repeatText, color = Theme.c.muted, fontSize = 13.sp)
                    if (days.isEmpty()) {
                        FlexRow(L("alarm.onDate"), onDate.isNotEmpty(), AlarmItem.parse(onDate)?.let { Fmt.dayMonth(it) }, { pickDate = 1 }) { on ->
                            onDate = if (on) java.time.LocalDate.now().plusDays(1).toString() else ""
                        }
                    } else {
                        FlexRow(L("alarm.biweekly"), every > 1, null, null) { on ->
                            every = if (on) 2 else 1
                            if (on && anchor.isEmpty()) anchor = java.time.LocalDate.now().let { it.minusDays(it.dayOfWeek.value - 1L) }.toString()
                        }
                        FlexRow(L("alarm.untilToggle"), until.isNotEmpty(), AlarmItem.parse(until)?.let { Fmt.dayMonth(it) }, { pickDate = 2 }) { on ->
                            until = if (on) java.time.LocalDate.now().plusDays(30).toString() else ""
                        }
                        ToggleLine(L("alarm.skipHolidays"), skipHolidays) { skipHolidays = it }
                    }
                }
                Section("sound", L("alarm.sound"), soundSummary) {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            val current = sound.takeIf { it.isNotEmpty() }?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                            runCatching {
                                pickSound.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, current))
                            }
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(L("alarm.sound"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                        Text(AlarmScheduler.soundTitle(context, sound), color = Theme.c.muted, fontSize = 15.sp, maxLines = 1)
                    }
                    var toneLibrary by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().clickable { toneLibrary = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(L("tone.library"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                        Text(AlarmTones.id(sound)?.let { L("tone.$it") } ?: "›", color = Theme.c.muted, fontSize = 15.sp, maxLines = 1)
                    }
                    if (toneLibrary) AlarmToneDialog(sound, { sound = it; toneLibrary = false }, { toneLibrary = false })
                    AlarmSongRow(music.first, music.second, showNote = false) { key, name, start -> music = Triple(key, name, start) }
                    val norm = MusicLink.normalize(link)
                    OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(L("alarm.link")) }, placeholder = { Text(L("alarm.link.placeholder")) }, isError = norm == null,
                        supportingText = if (norm == null) { { Text(L("alarm.link.invalid")) } } else null,
                        trailingIcon = { if (!norm.isNullOrEmpty()) TextButton(onClick = { MusicLink.open(context, norm) }) { Text(L("alarm.link.try"), color = Theme.c.accent) } },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri))
                    ToggleLine(L("alarm.rise"), rise) { rise = it }
                    ToggleLine(L("alarm.speak"), speak) { speak = it }
                }
                Section("snooze", L("alarm.snooze"), snoozeSummary) {
                    ChoiceRow(L("alarm.snooze"), if (snooze == 0) L("alarm.snoozeOff") else T("alarm.snoozeMin", snooze),
                        AlarmItem.SNOOZE_CHOICES.map { it to (if (it == 0) L("alarm.snoozeOff") else T("alarm.snoozeMin", it)) }) { snooze = it }
                    if (snooze > 0) {
                        fun maxText(n: Int) = if (n == 0) L("alarm.snoozeMax.none") else T("alarm.snoozeMax.n", n)
                        ChoiceRow(L("alarm.snoozeMax"), maxText(snoozeMax), AlarmItem.SNOOZE_MAX_CHOICES.map { it to maxText(it) }) { snoozeMax = it }
                        ToggleLine(L("alarm.snoozeShrink"), snoozeShrink) { snoozeShrink = it }
                        val ends = remember(time.hour, time.minute) {
                            listOf("") + listOf(15, 30, 45, 60, 90, 120).map {
                                java.time.LocalTime.of(time.hour, time.minute).plusMinutes(it.toLong()).toString()
                            }
                        }
                        val endChoices = (if (snoozeEnd !in ends) ends + snoozeEnd else ends)
                        fun endText(e: String) = if (e.isEmpty()) L("alarm.snoozeEnd.none") else e
                        ChoiceRow(L("alarm.snoozeEnd"), endText(snoozeEnd), endChoices.indices.map { it to endText(endChoices[it]) }) { snoozeEnd = endChoices[it] }
                    }
                }
                Section("wake", L("alarm.sec.wake"), wakeSummary) {
                    val kinds = AlarmItem.TASK_KINDS + "random"
                    ChoiceRow(L("alarm.task"), L("alarm.task.$task"), kinds.indices.map { it to L("alarm.task.${kinds[it]}") }) { task = kinds[it] }
                    if (task == "math" || task == "memory") {
                        ChoiceRow(L("alarm.task.level"), L("alarm.task.level.$taskLevel"), (1..3).map { it to L("alarm.task.level.$it") }) { taskLevel = it }
                    }
                    if (task != "none") {
                        for (i in 0..1) {
                            if (i > 0 && chain.getOrNull(0).let { it == null || it == "none" }) break
                            val cur = chain.getOrNull(i) ?: "none"
                            ChoiceRow(L("alarm.chain"), L("alarm.task.$cur"), kinds.indices.map { it to L("alarm.task.${kinds[it]}") }) { k ->
                                val list = chain.toMutableList()
                                while (list.size <= i) list += "none"
                                list[i] = kinds[k]
                                chain = list.take(if (list[0] == "none") 0 else 2).filterIndexed { j, t -> j == 0 || t != "none" }
                            }
                        }
                        TextButton(onClick = { tryTask = true }) { Text(L("alarm.taskTry"), color = Theme.c.accent) }
                    }
                    ToggleLine(L("alarm.wakeCheck"), wakeCheck) { wakeCheck = it }
                    ChoiceRow(L("alarm.smart"), offOr(smart) { T("alarm.smartMin", it) }, AlarmItem.SMART_CHOICES.map { it to offOr(it) { m -> T("alarm.smartMin", m) } }) { smart = it }
                    ChoiceRow(L("alarm.sunrise"), offOr(sunrise) { T("alarm.sunriseMin", it) }, AlarmItem.SUNRISE_CHOICES.map { it to offOr(it) { m -> T("alarm.sunriseMin", m) } }) { sunrise = it }
                }
                Section("before", L("alarm.sec.before"), beforeSummary) {
                    ChoiceRow(L("alarm.pre"), preText(preNotify), AlarmItem.PRE_NOTIFY_CHOICES.map { it to preText(it) }) { preNotify = it }
                    ChoiceRow(L("alarm.preAlarm"), preText(preAlarm), AlarmItem.PRE_ALARM_CHOICES.map { it to preText(it) }) { preAlarm = it }
                }
                Section("base", L("alarm.base"), L("alarm.base.${baseNames[base]}")) {
                    ChoiceRow(L("alarm.base"), L("alarm.base.${baseNames[base]}"), baseNames.indices.map { it to L("alarm.base.${baseNames[it]}") }) { b ->
                        sun = when (b) { 2 -> "rise"; 3 -> "set"; else -> "" }
                        tz = if (b == 1) tz.ifEmpty { AlarmItem.TZ_CHOICES.firstOrNull { it != java.time.ZoneId.systemDefault().id } ?: "Europe/London" } else ""
                    }
                    if (base == 1) {
                        val cities = remember { City.all.distinctBy { it.zone.id }.sortedBy { it.displayName } }
                        val cur = cities.indexOfFirst { it.zone.id == tz }
                        ChoiceRow(L("alarm.city"), cities.getOrNull(cur)?.displayName ?: tz, cities.indices.map { it to cities[it].displayName }) { tz = cities[it].zone.id }
                    }
                    if (base >= 2) {
                        ChoiceRow(L("alarm.sunOffset"), AlarmItem.sunOffsetText(sunOffset), AlarmItem.SUN_OFFSETS.map { it to AlarmItem.sunOffsetText(it) }) { sunOffset = it }
                        val probe = item.copy(days = days, date = onDate, every = every, anchor = anchor, until = until, sun = sun, sunOffset = sunOffset, tz = "", skipUntil = 0)
                        val next = probe.nextAt()
                        Text(T("alarm.sunNote", AppPlace.current().name,
                            if (next == AlarmItem.NEVER) "—" else Fmt.dayMonth(java.time.Instant.ofEpochMilli(next).atZone(java.time.ZoneId.systemDefault()).toLocalDate()) + " " +
                                Fmt.time(java.time.Instant.ofEpochMilli(next).atZone(java.time.ZoneId.systemDefault()))),
                            color = Theme.c.muted, fontSize = 12.sp)
                    }
                }
                HowItWorks(listOf(
                    L("alarm.skipHolidays") to L("alarm.skipHolidaysNote"),
                    L("alarm.music") to L("alarm.music.noteAll"),
                    L("alarm.link") to L("alarm.link.note"),
                    L("alarm.rise") to L("alarm.riseNote"),
                    L("alarm.speak") to L("alarm.speakNote"),
                    L("alarm.snoozeShrink") to L("alarm.snoozeShrinkNote"),
                    L("alarm.task.heading") to (L("alarm.task.note") + " " + L("alarm.chainNote")),
                    L("alarm.wakeCheck") to L("alarm.wakeCheck.note"),
                    L("alarm.smart") to L("alarm.smart.note"),
                    L("alarm.sunrise") to L("alarm.sunriseNote"),
                    L("alarm.pre") to L("alarm.preNote"),
                    L("alarm.preAlarm") to L("alarm.preAlarmNote"),
                    L("alarm.base") to L("alarm.tzNote"),
                ))
                if (!isNew) TextButton(onClick = onDelete, Modifier.fillMaxWidth()) { Text(L("tools.alarm.delete"), color = Theme.c.err, fontSize = 16.sp) }
            }
        }
    }
    if (inDialog) androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { page() }
    else page()
    if (pickDate > 0) {
        val current = AlarmItem.parse(if (pickDate == 1) onDate else until) ?: java.time.LocalDate.now()
        val state = androidx.compose.material3.rememberDatePickerState(current.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { pickDate = 0 },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val d = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
                        if (pickDate == 1) onDate = d else until = d
                    }
                    pickDate = 0
                }) { Text(L("common.done"), color = Theme.c.accent) }
            },
        ) { androidx.compose.material3.DatePicker(state) }
    }
    // Görev önizlemesi (2. analiz #35): alarm çalmadan, ses olmadan
    if (tryTask) {
        var done by remember { mutableStateOf(false) }
        val probe = item.copy(task = task, taskLevel = taskLevel, code = code, chain = chain.filter { it != "none" })
        AlertDialog(
            onDismissRequest = { tryTask = false },
            title = { Text(L("alarm.taskTry")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (done) Text(L("alarm.taskTryDone"), color = Theme.c.text, fontSize = 16.sp)
                    else WakeTaskPanel(probe) { done = true }
                }
            },
            confirmButton = { TextButton(onClick = { tryTask = false }) { Text(L(if (done) "common.done" else "alarm.cancel"), color = Theme.c.accent) } },
        )
    }
}

/** Başlık + seçili değer; dokununca açılır liste */
@Composable
internal fun ChoiceRow(title: String, value: String, options: List<Pair<Int, String>>, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(value, color = Theme.c.text, fontSize = 15.sp)
                Icon(Icons.Filled.UnfoldMore, null, Modifier.size(16.dp), tint = Theme.c.muted)
            }
            DropdownMenu(open, { open = false }) {
                for ((v, label) in options) DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onPick(v) })
            }
        }
    }
}

/** Esnek tekrar satırı: anahtar ve (açıksa) dokununca tarih seçilen değer */
@Composable
private fun FlexRow(title: String, on: Boolean, value: String?, onPick: (() -> Unit)?, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        if (on && value != null && onPick != null) TextButton(onClick = onPick) { Text(value, color = Theme.c.text, fontSize = 15.sp) }
        SoftSwitch(on, onToggle, colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
    }
}


/** Hızlı alarmlar (29 Aralık 2026, patronun isteği): kişinin seçtiği süreler, `alarm.quickList` (dakika, virgülle; iOS ile aynı) */
object QuickAlarms {
    val CHOICES = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 480)
    val DEFAULT = listOf(15, 30, 60, 120)
    fun load(): List<Int> = Prefs.store.getString("alarm.quickList", null)?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.filter { it > 0 } ?: DEFAULT
    fun save(list: List<Int>) = Prefs.store.edit().putString("alarm.quickList", list.sorted().joinToString(",")).apply()
    fun label(m: Int): String = if (m >= 60 && m % 60 == 0) T("alarm.quickInH", m / 60) else T("alarm.quickIn", m)
}
