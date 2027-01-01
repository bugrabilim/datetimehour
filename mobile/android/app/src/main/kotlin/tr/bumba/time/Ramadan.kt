package tr.bumba.time

import kotlinx.coroutines.launch

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import tr.bumba.time.core.Prayer
import java.time.Instant
import java.time.LocalDate
import kotlin.math.ceil

/*
 * Ramazan (26 Aralık 2026, Ramazan rakip analizi; docs/ramazan-rakip-analizi-2026-12.md ilk 10 iş): yeni kare ya da sekme
 * açılmaz; Vakitler'in üstünde yalnız mevsiminde görünen tek bir kart. Şaban'ın son haftasında (hazırlık), Ramazan boyunca
 * ve bayramın ilk günü görünür, sonra kaybolur. İçinde: iftar/sahur sayacı, Ramazan başlangıç günü (hicri ±1), imsakiye,
 * bugünün orucu ve mazeret, sahur alarmı, Android'de alarm hazırlığı, hatim planı, son on gece (teheccüd/seher saatleri,
 * seher alarmı, teravih işareti). Hüküm verilmez; tarih ve rekât tartışmalarında "yerel caminize göre" denir.
 * iOS'taki Ramadan.swift ile aynı anahtarlar.
 */
object Ramadan {
    enum class Phase { NONE, SOON, DURING, EID }

    /** Hazırlık kaç gün önce başlar (Şaban'ın son haftası) */
    const val SOON_DAYS = 7

    data class State(val phase: Phase, val day: Int = 0, val daysLeft: Int = 0, val length: Int = 30, val start: LocalDate? = null)

    /** Uygulamanın hicri takvimine göre (seçili takvim ve ±1 düzeltmesi dahil) */
    fun state(today: LocalDate): State {
        val h = Hijri.date(today) ?: return State(Phase.NONE)
        if (h.month == 9) {
            val (start, len) = Hijri.month(h.year, 9) ?: (today.minusDays(h.day - 1L) to 30)
            return State(Phase.DURING, h.day, len - h.day, len, start)
        }
        // Bayram: Şevval'in ilk üç günü (bayram namazı ilk gün, Ramazan özeti üç gün görünür)
        if (h.month == 10 && h.day <= 3) return State(Phase.EID, day = h.day)
        if (h.month == 8) {
            val start = Hijri.month(h.year, 9)?.first ?: return State(Phase.NONE)
            val left = (start.toEpochDay() - today.toEpochDay()).toInt()
            if (left in 1..SOON_DAYS) return State(Phase.SOON, daysLeft = left, start = start)
        }
        return State(Phase.NONE)
    }

    // Mazeretli günler: tarih → sebep (TrackX.FAST_REASONS); işaretlenince o sebebin kaza orucu bir artar
    private const val EXCUSED = "ramadan.excused"
    private fun excusedObj() = runCatching { JSONObject(Prefs.store.getString(EXCUSED, "{}") ?: "{}") }.getOrDefault(JSONObject())
    fun excused(d: LocalDate): String? = excusedObj().optString(d.toString()).ifEmpty { null }
    fun setExcused(d: LocalDate, reason: String?) {
        val o = excusedObj()
        val old = o.optString(d.toString()).ifEmpty { null }
        if (old != null) Tracker.setKaza("fast.$old", Tracker.kaza("fast.$old") - 1)
        if (reason == null) o.remove(d.toString()) else {
            o.put(d.toString(), reason)
            Tracker.setKaza("fast.$reason", Tracker.kaza("fast.$reason") + 1)
            Tracker.setFasted(d, false)
        }
        Prefs.store.edit().putString(EXCUSED, o.toString()).apply()
    }

    // Teravih işareti: tarih → rekât (8 ya da 20; 0 = kılınmadı)
    private const val TARAWIH = "ramadan.tarawih"
    private fun tarObj() = runCatching { JSONObject(Prefs.store.getString(TARAWIH, "{}") ?: "{}") }.getOrDefault(JSONObject())
    fun tarawih(d: LocalDate): Int = tarObj().optInt(d.toString(), 0)
    fun setTarawih(d: LocalDate, rakat: Int) {
        val o = tarObj()
        if (rakat == 0) o.remove(d.toString()) else o.put(d.toString(), rakat)
        Prefs.store.edit().putString(TARAWIH, o.toString()).apply()
    }
    fun tarawihCount(): Int = tarObj().length()

    /** Ramazan sonu özeti (yalnız cihazdaki işaretlerden): biten Ramazan'ın oruç, mazeret, teravih ve hatim sayısı */
    data class Summary(val fasted: Int, val excused: Int, val tarawih: Int, val hatim: Int?)
    fun summary(hijriYear: Int): Summary? {
        val (start, len) = Hijri.month(hijriYear, 9) ?: return null
        val days = (0 until len).map { start.plusDays(it.toLong()) }
        val ex = excusedObj(); val tr = tarObj()
        return Summary(days.count { Tracker.fasted(it) }, days.count { ex.has(it.toString()) },
            days.count { tr.has(it.toString()) }, hatim(hijriYear)?.done)
    }

    /** Telefon markasına özel pil rehberi (Samsung, Xiaomi, Huawei…); bilinmeyen markada yok */
    fun brand(): String? {
        val m = android.os.Build.MANUFACTURER.lowercase()
        return listOf("samsung" to "Samsung", "xiaomi" to "Xiaomi", "redmi" to "Xiaomi", "poco" to "Xiaomi", "huawei" to "Huawei",
            "honor" to "Honor", "oppo" to "OPPO", "vivo" to "vivo", "realme" to "realme", "oneplus" to "OnePlus", "tecno" to "Tecno",
            "infinix" to "Infinix").firstOrNull { m.contains(it.first) }?.second
    }

    /**
     * Hatim planı: `ramadan.hatim` = {"y": hicri yıl, "done": okunan cüz}. Bugünkü pay kalan cüzlerin kalan günlere
     * bölünmesiyle (geride kalınca kendiliğinden artar).
     */
    private const val HATIM = "ramadan.hatim"
    data class Hatim(val year: Int, val done: Int)
    fun hatim(year: Int): Hatim? = runCatching {
        val o = JSONObject(Prefs.store.getString(HATIM, "") ?: "")
        if (o.optInt("y") == year) Hatim(year, o.optInt("done").coerceIn(0, 30)) else null
    }.getOrNull()
    fun setHatim(year: Int, done: Int?) {
        if (done == null) Prefs.store.edit().remove(HATIM).apply()
        else Prefs.store.edit().putString(HATIM, JSONObject().put("y", year).put("done", done.coerceIn(0, 30)).toString()).apply()
    }
    /** Bugün okunması gereken cüz sayısı (kalan / kalan gün, yukarı yuvarlanır) */
    fun hatimToday(done: Int, daysLeftIncludingToday: Int): Int =
        if (done >= 30) 0 else ceil((30 - done).toDouble() / maxOf(1, daysLeftIncludingToday)).toInt()

    /** Gecenin üçte biri ve altıda biri: akşamdan imsaka gece (Türkiye Takvimi'ndeki teheccüd ve seher tanımı) */
    data class Night(val tahajjud: Instant, val seher: Instant, val imsak: Instant)
    fun night(place: AppPlace, eveningOf: LocalDate): Night? {
        val mg = place.entries(eveningOf).firstOrNull { it.prayer == Prayer.MAGHRIB }?.at ?: return null
        val fj = place.entries(eveningOf.plusDays(1)).firstOrNull { it.prayer == Prayer.FAJR }?.at ?: return null
        val len = fj.epochSecond - mg.epochSecond
        if (len <= 0) return null
        return Night(mg.plusSeconds(len * 2 / 3), mg.plusSeconds(len * 5 / 6), fj)
    }
}

/**
 * Ramazan alarmları (AlarmManager.setAlarmClock; sessizde de çalar): sahur alarmı Ramazan boyunca her gün imsaktan
 * `ramadan.sahur` dakika önce (0 = kapalı; varsayılan kapalı), seher alarmı son on gecede seher vaktinde (`ramadan.seher`).
 */
object RamadanAlarms {
    const val KIND = "ramadan"
    const val SAHUR = "ramadan.sahur"
    const val SEHER = "ramadan.seher"
    val SAHUR_CHOICES = listOf(0, 30, 45, 60, 90)
    val sahurLead: Int get() = if (Prefs.ready) Prefs.store.getInt(SAHUR, 0) else 0
    val seher: Boolean get() = Prefs.ready && Prefs.store.getBoolean(SEHER, false)

    /** Sıradaki sahur ve seher alarmı anları (Ramazan dışında boş) */
    fun plan(now: Instant, place: AppPlace = AppPlace.current()): List<Pair<String, Instant>> {
        val out = ArrayList<Pair<String, Instant>>()
        val today = place.today(now)
        if (sahurLead > 0) {
            (0..2L).asSequence().map { today.plusDays(it) }.filter { Hijri.date(it)?.month == 9 }
                .mapNotNull { d -> place.entries(d).firstOrNull { it.prayer == Prayer.FAJR }?.at?.minusSeconds(sahurLead * 60L) }
                .firstOrNull { it.isAfter(now) }?.let { out += "ramadan-sahur" to it }
        }
        if (seher) {
            (-1..2L).asSequence().map { today.plusDays(it) }
                .filter { d -> Hijri.date(d)?.let { it.month == 9 && it.day >= 20 } == true }
                .mapNotNull { d -> Ramadan.night(place, d)?.seher }
                .firstOrNull { it.isAfter(now) }?.let { out += "ramadan-seher" to it }
        }
        return out
    }

    fun sync(c: Context, now: Instant = Instant.now()) {
        AlarmScheduler.cancel(c, "ramadan-sahur")
        AlarmScheduler.cancel(c, "ramadan-seher")
        if (!NotifyAll.on) return
        for ((id, at) in plan(now)) {
            val title = L(if (id == "ramadan-sahur") "ramadan.sahurAlarm" else "ramadan.seherAlarmTitle")
            AlarmScheduler.schedule(c, id, at.toEpochMilli(), title, KIND)
        }
    }

    /** Android'de pil tasarrufu alarmı geciktirebilir: uygulama kısıttan muaf mı */
    fun batteryOk(c: Context): Boolean = runCatching {
        c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
    }.getOrDefault(true)

    /** Pil ayarları listesi (izin gerektirmeyen ekran; kişi Saat Tarih'i "kısıtlama yok" yapar) */
    fun batteryIntent(): Intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    fun exactIntent(c: Context): Intent? = if (Build.VERSION.SDK_INT >= 31)
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + c.packageName)) else null
}

/** Vakitler'in üstündeki Ramazan kartı; mevsimi değilse hiçbir şey çizmez */
@Composable
fun RamadanCard(place: AppPlace, now: Instant, open: (String) -> Unit) {
    val today = place.today(now)
    var v by remember { mutableIntStateOf(0) }
    val st = remember(today, v, Hijri.key) { Ramadan.state(today) }
    if (st.phase == Ramadan.Phase.NONE) return
    val context = LocalContext.current
    AppCard {
        // Başlık
        val head = when (st.phase) {
            Ramadan.Phase.SOON -> T("ramadan.soon", st.daysLeft)
            Ramadan.Phase.DURING -> T("ramadan.day", st.day)
            else -> L("ramadan.eid")
        }
        Text(head, color = Theme.c.text, fontSize = 19.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
        when (st.phase) {
            Ramadan.Phase.DURING -> {
                // Sıradaki iftar ya da sahur
                val next = (place.entries(today) + place.entries(today.plusDays(1)))
                    .firstOrNull { (it.prayer == Prayer.MAGHRIB || it.prayer == Prayer.FAJR) && it.at.isAfter(now) }
                if (next != null && Hijri.date(next.at.atZone(place.zone).toLocalDate())?.month == 9) {
                    Text(T("prayer.ramadanLeft", next.prayer.ramadanTitle(next.at, place.zone), Fmt.countdown(java.time.Duration.between(now, next.at).seconds)),
                        color = Theme.c.text, fontSize = 22.sp, fontWeight = FontWeight.Light, style = Tnum)
                }
                FastRow(today) { v++ }
                if (st.day >= 1) TarawihRow(today) { v++ }
                HatimRow(Hijri.date(today)?.year ?: 0, st.length - st.day + 1) { v++ }
                if (st.day >= 19) LastTenRow(place, today, st.day) { v++ }
            }
            Ramadan.Phase.SOON -> {
                Text(L("ramadan.soonNote"), color = Theme.c.muted, fontSize = 13.sp)
                if (!RamadanAlarms.batteryOk(context) || !AlarmScheduler.canExact(context)) ReadyRow(context)
            }
            else -> {
                if (st.day == 1 && PrayerMethod.isDiyanet(place)) BayramRow(today, now, place)
                RamadanSummary(Hijri.date(today)?.year ?: 0)
                RowLink("love_letter", L("greet.title")) { open("greet") }
            }
        }
        if (st.phase != Ramadan.Phase.EID) {
            StartRow(today, st) { v++ }
            SahurAlarmRow { v++ }
            if (st.phase == Ramadan.Phase.DURING && (!RamadanAlarms.batteryOk(context) || !AlarmScheduler.canExact(context))) ReadyRow(context)
            RowLink("night", L("ramadan.imsakiye")) { open("imsakiye") }
            if (st.phase == Ramadan.Phase.DURING) TravelRow()
        }
    }
}

/**
 * Yolculukta (26 Aralık 2026, Ramazan rakip analizi: uçakta ve yolda oruç): iftar ve sahur bulunulan yerin vaktine göre;
 * tek dokunuşla yer telefonun konumuna çevrilir (izin yoksa istenir). Uçaktaki hüküm için kuruma danışılması söylenir.
 */
@Composable
private fun TravelRow() {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun locate() {
        busy = true; failed = false
        scope.launch {
            val loc = AppPlace.locate(context)
            busy = false
            if (loc != null) AppPlace.save(loc.latitude, loc.longitude) else failed = true
        }
    }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) locate() else failed = true
    }
    Text(L("ramadan.travelNote"), color = Theme.c.muted, fontSize = 13.sp)
    RowLink("pin", if (busy) "…" else L("ramadan.travelUse")) {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) locate() else permission.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    if (failed) Text(L("ramadan.travelFail"), color = Theme.c.err, fontSize = 13.sp)
}

@Composable
private fun RowLink(icon: String, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        DuoChip(icon, Theme.c.gold, box = 30.dp, glyph = 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
    }
}

/** Bugünün orucu: "Oruçluyum" ya da mazeret (kaza orucuna eklenir) */
@Composable
private fun FastRow(today: LocalDate, onChange: () -> Unit) {
    val fasted = Tracker.fasted(today)
    val ex = Ramadan.excused(today)
    var pick by remember { mutableStateOf(false) }
    SoftSegmentedRow(Modifier.fillMaxWidth()) {
        SoftSegment(fasted, { Tracker.setFasted(today, !fasted); if (!fasted && ex != null) Ramadan.setExcused(today, null); onChange() }) {
            Text(L("ramadan.fasting"))
        }
        SoftSegment(ex != null || pick, { if (ex != null) { Ramadan.setExcused(today, null); onChange() } else pick = !pick }) {
            Text(if (ex != null) L("ramadan.excused") + " · " + L("track.reason.$ex") else L("ramadan.excused"))
        }
    }
    if (pick && ex == null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (r in TrackX.FAST_REASONS) TextButton(onClick = { Ramadan.setExcused(today, r); pick = false; onChange() }) {
            Text(L("track.reason.$r"), color = Theme.c.accent, fontSize = 13.sp)
        }
    }
    if (ex != null) Text(L("ramadan.excusedNote"), color = Theme.c.muted, fontSize = 12.sp)
}

/** Teravih: kılınmadı / 8 / 20 rekât (hüküm verilmez; ikisi de yaygın) */
@Composable
private fun TarawihRow(today: LocalDate, onChange: () -> Unit) {
    // Teravih yatsıdan sonra kılınır: yatsıdan önceyse dünün işareti gösterilmez, bugünün kaydı tutulur
    val r = Ramadan.tarawih(today)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(L("ramadan.tarawih"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        for (n in listOf(8, 20)) TextButton(onClick = { Ramadan.setTarawih(today, if (r == n) 0 else n); onChange() }) {
            Text((if (r == n) "✓ " else "") + T("ramadan.rakat", n), color = if (r == n) Theme.c.accent else Theme.c.muted, fontSize = 14.sp)
        }
    }
}

/** Hatim planı: bugün kaç cüz, okundukça +1 */
@Composable
private fun HatimRow(year: Int, daysLeft: Int, onChange: () -> Unit) {
    val h = Ramadan.hatim(year)
    if (h == null) {
        RowLink("book", L("ramadan.hatimStart")) { Ramadan.setHatim(year, 0); onChange() }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(L("ramadan.hatim"), color = Theme.c.text, fontSize = 15.sp)
            val today = Ramadan.hatimToday(h.done, daysLeft)
            Text(if (h.done >= 30) L("ramadan.hatimFinished") else T("ramadan.hatimToday", today) + " · " + T("ramadan.hatimDone", h.done),
                color = Theme.c.muted, fontSize = 13.sp, style = Tnum)
        }
        IconButton(onClick = { Ramadan.setHatim(year, h.done - 1); onChange() }, enabled = h.done > 0) { Icon(Icons.Filled.Remove, "−", tint = Theme.c.accent) }
        IconButton(onClick = { Ramadan.setHatim(year, h.done + 1); onChange() }, enabled = h.done < 30) { Icon(Icons.Filled.Add, L("ramadan.hatimRead"), tint = Theme.c.accent) }
    }
}

/** Son on gece: bu gecenin teheccüd ve seher saati, seher alarmı; Kadir gecesi notu */
@Composable
private fun LastTenRow(place: AppPlace, today: LocalDate, day: Int, onChange: () -> Unit) {
    val context = LocalContext.current
    val night = remember(today) { Ramadan.night(place, today) }
    Column(Modifier.fillMaxWidth().background(Theme.c.accentSoft, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Bu akşam başlayan gece Ramazan'ın (gün + 1). gecesidir
        val n = day + 1
        Text(L("ramadan.lastTen") + (if (n in 21..30) " · " + T("ramadan.night", n) else ""), color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (night != null) {
            Text(L("prayer.extraNames.tahajjud") + " " + Fmt.hm(night.tahajjud, place.zone) + " · " + L("prayer.extraNames.seher") + " " + Fmt.hm(night.seher, place.zone),
                color = Theme.c.text, fontSize = 14.sp, style = Tnum)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("ramadan.seherAlarm"), Modifier.weight(1f), color = Theme.c.text, fontSize = 14.sp)
            SoftSwitch(RamadanAlarms.seher, { Prefs.store.edit().putBoolean(RamadanAlarms.SEHER, it).apply(); RamadanAlarms.sync(context); onChange() })
        }
        Text(L("ramadan.lastTenNote"), color = Theme.c.muted, fontSize = 12.sp)
    }
}

/** Ramazan başlangıcı: takvimdeki gün, bir gün önce ya da sonra (hicri ±1 düzeltmesini yazar) */
@Composable
private fun StartRow(today: LocalDate, st: Ramadan.State, onChange: () -> Unit) {
    val context = LocalContext.current
    val off = Hijri.offset
    val base = st.start?.minusDays(off.toLong()) ?: return
    ChoiceRow(L("ramadan.start"), Fmt.shortDate(base.plusDays(off.toLong())),
        listOf(-1, 0, 1).map { it to Fmt.shortDate(base.plusDays(it.toLong())) }) { o ->
        Prefs.store.edit().putInt(Hijri.OFFSET, o).apply()
        WidgetUpdater.updateAll(context)
        PrayerNotifier.reschedule(context)
        onChange()
    }
}

/** Sahur alarmı: imsaktan 30/45/60/90 dk önce ya da kapalı */
@Composable
internal fun SahurAlarmRow(onChange: () -> Unit) {
    val context = LocalContext.current
    val lead = RamadanAlarms.sahurLead
    ChoiceRow(L("ramadan.sahurAlarm"), if (lead == 0) L("alarm.snoozeOff") else T("ramadan.sahurLead", lead),
        RamadanAlarms.SAHUR_CHOICES.map { it to (if (it == 0) L("alarm.snoozeOff") else T("ramadan.sahurLead", it)) }) {
        Prefs.store.edit().putInt(RamadanAlarms.SAHUR, it).apply()
        RamadanAlarms.sync(context)
        onChange()
    }
}

/** Android'de alarmın kaçmaması: pil kısıtı ve tam zamanlı alarm izni */
@Composable
private fun ReadyRow(context: Context) {
    Column(Modifier.fillMaxWidth().background(Theme.c.surface2, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(L("ramadan.ready"), color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(L("ramadan.readyNote"), color = Theme.c.muted, fontSize = 12.sp)
        if (!AlarmScheduler.canExact(context)) TextButton(onClick = { RamadanAlarms.exactIntent(context)?.let { runCatching { context.startActivity(it) } } }) {
            Text(L("ramadan.exact"), color = Theme.c.accent)
        }
        if (!RamadanAlarms.batteryOk(context)) TextButton(onClick = { runCatching { context.startActivity(RamadanAlarms.batteryIntent()) } }) {
            Text(L("ramadan.battery"), color = Theme.c.accent)
        }
        Ramadan.brand()?.let { Text(T("ramadan.brandHint", it), color = Theme.c.muted, fontSize = 12.sp) }
    }
}

/** Bayram günlerinde biten Ramazan'ın özeti; hiç işaret yoksa görünmez */
@Composable
private fun RamadanSummary(hijriYear: Int) {
    val s = remember(hijriYear) { Ramadan.summary(hijriYear) } ?: return
    if (s.fasted + s.excused + s.tarawih == 0 && s.hatim == null) return
    Column(Modifier.fillMaxWidth().background(Theme.c.accentSoft, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(L("ramadan.summaryTitle"), color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (s.fasted > 0) Text(T("ramadan.summaryFast", s.fasted), color = Theme.c.text, fontSize = 14.sp)
        if (s.tarawih > 0) Text(T("ramadan.summaryTarawih", s.tarawih), color = Theme.c.text, fontSize = 14.sp)
        s.hatim?.let { Text(if (it >= 30) L("ramadan.hatimFinished") else T("ramadan.hatimDone", it), color = Theme.c.text, fontSize = 14.sp) }
        if (s.excused > 0) Text(T("ramadan.summaryExcused", s.excused), color = Theme.c.muted, fontSize = 13.sp)
        Text(L("ramadan.summaryNote"), color = Theme.c.muted, fontSize = 12.sp)
    }
}
