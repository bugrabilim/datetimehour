package tr.bumba.time

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tr.bumba.time.core.Prayer
import java.time.LocalDate
import java.time.YearMonth

/**
 * Vakitler (iOS'taki PrayerTab): üstte zil (vakit bildirimleri), konum, sıradaki vakte kalan süre, bugünün
 * vakitleri, aylık çizelge, kıble ve yakındaki camiler, sıradaki Ramazan'ın imsakiyesi.
 */
@Composable
fun PrayerScreen() {
    // İzinler sayfaya ilk girişte (24 Aralık 2026, patronun kararı, soru 114)
    PageGate("prayer", listOf("dnd"))
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    val place = AppPlace.current()
    val ramadan = Imsakiye.nextRamadan(place.today())
    when (page) {
        "monthly" -> { BackHandler { page = null }; MonthlyPrayers { page = null }; return }
        // Ayarlar › Bildirimler'in aynısı (1 Ocak 2027, patronun isteği); geri "Daha fazla"ya döner
        "notify" -> {
            BackHandler { page = "more" }
            Column(Modifier.fillMaxSize()) {
                SubBar(L("settings.notifications"), { page = "more" })
                Box(Modifier.weight(1f)) { NotificationsScreen {} }
            }
            return
        }
        "qibla" -> { BackHandler { page = null }; QiblaScreen { page = null }; return }
        "method" -> { BackHandler { page = null }; PrayerMethodScreen { page = null }; return }
        // İbadet bölümü (Religion.kt)
        "quran" -> { BackHandler { page = null }; QuranScreen { page = null }; return }
        "duas", "esma", "hadith" -> { val start = page!!; ReadingsScreen(start) { page = null }; return }
        "zikir" -> { BackHandler { page = null }; ZikirScreen { page = null }; return }
        // Halkalar (üyelik aşama 2b): ortak zikir ve hatim
        "circles" -> { BackHandler { page = null }; GroupsHub("circles") { page = null }; return }
        "track" -> { BackHandler { page = null }; TrackerScreen { page = null }; return }
        "zakat" -> { BackHandler { page = null }; ZakatScreen { page = null }; return }
        "reldays" -> { BackHandler { page = null }; ReligiousDaysScreen { page = null }; return }
        "greet" -> { BackHandler { page = null }; GreetingScreen { page = null }; return }
        "kaaba" -> { BackHandler { page = null }; KaabaScreen { page = null }; return }
        "guide" -> { BackHandler { page = null }; PrayerGuideScreen({ page = null }) { page = "duas" }; return }
        "more" -> { BackHandler { page = null }; PrayerMore(place, ramadan, { page = null }) { page = it }; return }
        "imsakiye" -> if (ramadan != null) {
            BackHandler { page = null }
            ImsakiyeScreen(place, ramadan) { page = null }
            return
        }
    }
    // Kayıtlı yerler arasında sağa sola kaydırma (1 Ocak 2027, patronun isteği; hava sayfasıyla aynı kural ve varsayılan:
    // kayıtlı yer yoksa İstanbul, seçili yer İstanbul'sa Antalya). İlk sayfa seçili yer; öbürleri seçili yeri değiştirmez.
    val places = WeatherPlaces.list(place)
    val pager = androidx.compose.foundation.pager.rememberPagerState { places.size }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(place.id) { pager.scrollToPage(0) }
    androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize(), key = { places.getOrNull(it)?.id ?: "$it" }) { i ->
        val p = places.getOrNull(i) ?: place
        PrayerPage(p, i, places.size, { page = it }) { scope.launch { pager.animateScrollToPage(0) } }
    }
}

@Composable
private fun PrayerPage(place: AppPlace, index: Int, count: Int, setPage: (String) -> Unit, onHome: () -> Unit) {
    val now = rememberNow()
    val today = place.today(now)
    val entries = place.entries(today)
    val next = place.next(now)
    NotifyPrefs.load()
    Column(Modifier.fillMaxSize()) {
        val shareCtx = androidx.compose.ui.platform.LocalContext.current
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Başlık ve sağ üstteki zil yok; konum hava sayfasındaki gibi sağ üstte, köşeden içeride
            // (27 Aralık 2026, patronun isteği). iOS'ta da aynı.
            // Konum hava sayfasındaki gibi sağ üstte, köşeden içeride, solu boş (27–29 Aralık 2026, patronun isteği). iOS'ta da aynı.
            Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 6.dp), horizontalArrangement = Arrangement.End) {
                if (index == 0) PlacePicker(Modifier.heightIn(min = 48.dp))
                else Row(Modifier.heightIn(min = 48.dp).clickable(onClick = onHome).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DuoIcon("pin", 18.dp, Theme.c.accent)
                    Text(place.name, color = Theme.c.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            // Sayfa noktaları (kayıtlı yerlerin hızlı geçiş düğmeleri kalktı: sağ üstteki yerle karışıyordu)
            if (count > 1) Row(Modifier.fillMaxWidth().offset(y = (-10).dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                repeat(count) { i ->
                    Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(if (i == index) Theme.c.text else Theme.c.text.copy(alpha = 0.35f)))
                }
            }
            // Bugünün miladi ve hicri tarihi büyük (Diyanet takvimi)
            Column {
                Text(Fmt.longDate(today), color = Theme.c.text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = AppFonts.heading)
                Hijri.date(today)?.let { Text(it.text, color = Theme.c.text, fontSize = 19.sp) }
            }
            UpcomingReligiousLine(today, big = true) { setPage("reldays") }
            if (next != null) SkyCountdown(entries, next, now)
            // Kâbe ve tavaf (27 Aralık 2026, patronun isteği); iOS'ta da aynı
            // Üstünde ve altında biraz boşluk (29 Aralık 2026, patronun isteği)
            TawafView(Modifier.padding(vertical = 6.dp))
            // Ramazan kartı (26 Aralık 2026): yalnız Şaban'ın son haftası, Ramazan ve bayramın ilk günü
            if (index == 0) RamadanCard(place, now) { setPage(it) }
            var trackV by remember { androidx.compose.runtime.mutableIntStateOf(0) }
            // "Kıldım" işaretleri yalnız seçili yerin sayfasında
            val inline = TrackX.inline && index == 0
            // Başlıksız ve sık satırlı: sayfa kaydırmadan sığar (29 Aralık 2026)
            AppCard(padding = 12, spacing = 0) {
                // Kemenag'ın ek satırları: ihtiyat imsakı sabahtan önce, duha güneşten sonra (yalnız o yöntemde)
                val extraRows = remember(today, place) { place.extraRows(today) }
                val altAsr = remember(today, place) { place.altAsr(today) }
                @Composable fun SubRow(label: String, at: java.time.Instant?) {
                    if (at == null) return
                    Row(Modifier.fillMaxWidth().padding(start = 42.dp, end = 10.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), color = Theme.c.muted, fontSize = 15.sp)
                        Text(Fmt.hm(at, place.zone), color = Theme.c.muted, fontSize = 15.sp, style = Tnum)
                    }
                }
                for (e in entries) {
                    if (e.prayer == Prayer.FAJR) SubRow(L("prayer.method.rowImsak"), extraRows?.first)
                    val on = next?.prayer == e.prayer && next.at == e.at
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (on) Theme.c.accentSoft else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(10.dp))
                            .padding(start = 10.dp, end = if (inline) 0.dp else 10.dp, top = 3.dp, bottom = 3.dp)
                            .heightIn(min = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.padding(end = 10.dp)) {
                            val ic = if (on) Theme.c.accent else Theme.c.muted
                            LineIcon(LineIconMap.prayer(e.prayer), 22.dp, c1 = ic, c2 = ic)
                        }
                        Text(e.prayer.title, Modifier.weight(1f), color = Theme.c.text, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, fontSize = 17.sp)
                        Text(Fmt.hm(e.at, place.zone), color = Theme.c.text, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, fontSize = 17.sp, style = Tnum)
                        if (inline) PrayedMark(today, e, now, trackV) { trackV++ }
                    }
                    if (e.prayer == Prayer.SUNRISE) SubRow(L("prayer.method.rowDuha"), extraRows?.second)
                    if (e.prayer == Prayer.ASR && altAsr != null) SubRow(L(if (altAsr.first) "prayer.asrHanafiAlt" else "prayer.asrShafi"), altAsr.second)
                }
                if (inline) PrayedSummary(today, entries, now, trackV) { trackV++ }
            }
            // Bayram namazı (Diyanet: güneş + 38 dk) yalnız bayram ve arefe günü görünür
            if (PrayerMethod.isDiyanet(place)) BayramRow(today, now, place)
            // Günün hadisi takvim yaprağından buraya (1 Ocak 2027, patronun isteği)
            if (index == 0) Hadiths.today(shareCtx, today)?.let { h ->
                SectionTitle(L("hadith.today"))
                HadithCard(h)
            }
            // En altta tek düğme: Daha fazla (1 Ocak 2027, patronun isteği: Bildirimler "Daha fazla"nın en üstünde)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                PrayerButton(Icons.Filled.GridView, L("common.more"), Modifier.weight(1f)) { setPage("more") }
            }
        }
    }
}

/** Vakitler'in altındaki iki düğmeden biri (çerçeveli, yarım genişlik) */
@Composable
private fun PrayerButton(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Theme.c.accent)) {
        Icon(icon, null, tint = Theme.c.accent)
        Spacer(Modifier.width(8.dp))
        Text(title, color = Theme.c.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** Vakitler › Daha fazla: ibadet bölümleri ve vakit araçları (27 Aralık 2026, patronun isteği: ayrı sayfa) */
@Composable
internal fun PrayerMore(place: AppPlace, ramadan: ClosedRange<java.time.LocalDate>?, onBack: () -> Unit, open: (String) -> Unit) {
    val shareCtx = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxSize()) {
        SubBar(L("common.more"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppCard {
                // Bildirimler en üstte; Ayarlar › Bildirimler'i açar (1 Ocak 2027, patronun isteği)
                ToolRow("bell", L("settings.notifications")) { open("notify") }
                ToolRow("compass", L("qibla.title")) { open("qibla") }
                ToolRow("book", L("quran.title")) { open("quran") }
                ToolRow("beads", L("zikir.title")) { open("zikir") }
                ToolRow("checklist", L("track.title")) { open("track") }
                ToolRow("hands", L("readings.title")) { open("duas") }
                ToolRow("guide", L("guide.title")) { open("guide") }
                ToolRow("kaaba", L("kaaba.h1")) { open("kaaba") }
                ToolRow("coin", L("zakat.title")) { open("zakat") }
                // Dini günler Takvim'den buraya (1 Ocak 2027, patronun isteği)
                ToolRow("star_crescent", L("relday.title")) { open("reldays") }
                // Tebrik kartları Tümü'den buraya (28 Aralık 2026, patronun isteği)
                ToolRow("love_letter", L("greet.title")) { open("greet") }
                // Ayrıntılar, Vakitleri paylaş ve Diğer ibadet bölümleri (Miras, Elifba) kalktı (28 Aralık 2026, patronun kararı, soru 16)
                ToolRow("calendar", L("prayer.monthly")) { open("monthly") }
                // "Vakit hesaplama: Diyanet" (28 Aralık 2026, patronun kararı, soru 14: "Hesap yöntemi" anlaşılmıyordu)
                ToolRow("sliders", L("prayer.method.app"), PrayerMethod.name(PrayerMethod.id(place))) { open("method") }
                if (ramadan != null) ToolRow("night", T("imsakiye.title", ramadan.start.year)) { open("imsakiye") }
            }
        }
    }
}

/** İbadet bölümünün altındaki satır: küçük simge, ad, (varsa) değer ve ok */
@Composable
private fun ToolRow(icon: String, title: String, value: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically) {
        DuoChip(icon, Theme.c.gold, box = 32.dp, glyph = 19.dp)
        Spacer(Modifier.width(12.dp))
        // Değer başlığın altında (uzun kurum adı başlığı bölmesin)
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(title, color = Theme.c.text, fontSize = 15.sp)
            if (value != null) Text(value, color = Theme.c.muted, fontSize = 13.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
    }
}

/** Ezani (alaturka) saat (2. analiz #121): son akşam vakti 12.00 sayılır (sitedeki namaz sayfasıyla aynı) */
internal fun ezaniText(today: java.time.LocalDate, now: java.time.Instant, place: AppPlace): String? {
    fun maghrib(d: java.time.LocalDate): java.time.Instant? =
        tr.bumba.time.core.PrayerTimes.times(d, place.lat, place.lon, place.zone).maghrib?.let { d.atStartOfDay(place.zone).toInstant().plusSeconds(Math.round(it * 60) * 60) }
    var ref = maghrib(today)
    if (ref != null && now.isBefore(ref)) ref = maghrib(today.minusDays(1))
    ref ?: return null
    val m = maxOf(0L, java.time.Duration.between(ref, now).toMinutes())
    val h = (m / 60) % 12
    return T("prayer.ezani", "%02d:%02d".format(java.util.Locale.ROOT, if (h == 0L) 12L else h, m % 60))
}

/** Ramazan'da ikinci sayaç (2. analiz #55): iftara ya da sahura (imsak) kalan süre */
@Composable
private fun RamadanCountdown(now: java.time.Instant, place: AppPlace) {
    val today = place.today(now)
    val next = (place.entries(today) + place.entries(today.plusDays(1)))
        .firstOrNull { (it.prayer == Prayer.MAGHRIB || it.prayer == Prayer.FAJR) && it.at.isAfter(now) } ?: return
    if (Hijri.date(next.at.atZone(place.zone).toLocalDate())?.month != 9) return
    AppCard {
        Text(T("prayer.ramadanLeft", next.prayer.ramadanTitle(next.at, place.zone), Fmt.countdown(java.time.Duration.between(now, next.at).seconds)),
            color = Theme.c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, style = Tnum)
    }
}

@Composable
private fun EzaniRow(today: java.time.LocalDate, now: java.time.Instant, place: AppPlace) {
    val text = ezaniText(today, now, place) ?: return
    Text(text, color = Theme.c.muted, fontSize = 13.sp)
}

/** Bayram namazı (2. analiz #56): bayramın ilk günü öğleye kadar, arefe günü "yarın"; Diyanet kuralı güneş + 38 dk */
@Composable
internal fun BayramRow(today: java.time.LocalDate, now: java.time.Instant, place: AppPlace) {
    fun isBayram(d: java.time.LocalDate) = AppData.events[d].orEmpty().any { (it.key == "rb1" || it.key == "kb1") && it.date == d }
    fun at(d: java.time.LocalDate): java.time.Instant? {
        val day = tr.bumba.time.core.PrayerTimes.times(d, place.lat, place.lon, place.zone)
        val h = tr.bumba.time.core.PrayerTimes.bayram(day) ?: return null
        return d.atStartOfDay(place.zone).toInstant().plusSeconds((h * 3600).toLong())
    }
    val text = when {
        isBayram(today) -> {
            val dh = tr.bumba.time.core.PrayerTimes.times(today, place.lat, place.lon, place.zone).dhuhr
            val noon = dh?.let { today.atStartOfDay(place.zone).toInstant().plusSeconds((it * 3600).toLong()) }
            if (noon != null && now.isBefore(noon)) at(today)?.let { L("prayer.bayram") + ": " + Fmt.hm(it, place.zone) } else null
        }
        isBayram(today.plusDays(1)) -> at(today.plusDays(1))?.let { T("prayer.bayramTomorrow", Fmt.hm(it, place.zone)) }
        else -> null
    } ?: return
    AppCard {
        Text(text, color = Theme.c.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        HowItWorks(listOf(L("prayer.bayram") to L("prayer.bayramNote")))
    }
}

/** Ek vakitler (2. analiz #59; Türkiye Takvimi tanımlarıyla yaklaşık, sitedeki namaz sayfasıyla aynı): açılır kart */
@Composable
private fun ExtraTimesCard(today: java.time.LocalDate, place: AppPlace) {
    var open by remember { mutableStateOf(false) }
    AppCard(Modifier.clickable { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("prayer.extraHeading"), Modifier.weight(1f), color = Theme.c.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = Theme.c.muted)
        }
        if (open) {
            val pt = tr.bumba.time.core.PrayerTimes
            val noon = today.atTime(java.time.LocalTime.NOON).toInstant(java.time.ZoneOffset.UTC)
            val off = place.zone.rules.getOffset(noon).totalSeconds / 3600.0
            val day = pt.times(today.year, today.monthValue, today.dayOfMonth, place.lat, place.lon, off)
            val e = pt.extraTimes(today.year, today.monthValue, today.dayOfMonth, place.lat, place.lon, off, day)
            val asr2 = pt.times(today.year, today.monthValue, today.dayOfMonth, place.lat, place.lon, off, tr.bumba.time.core.PrayerTimes.Parameters.method("diyanet", true)).asr
            val rows = listOf(
                "israk" to e.israk, "duha" to e.duha, "asrSani" to asr2, "isfirar" to e.isfirar, "istibak" to e.istibak,
                "isaSani" to e.isaSani, "midnight" to e.midnight, "tahajjud" to e.tahajjud, "seher" to e.seher,
            )
            val start = today.atStartOfDay(place.zone).toInstant()
            for ((key, h) in rows) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(L("prayer.extraNames.$key"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                    Text(h?.let { Fmt.hm(start.plusSeconds(Math.round(it * 60) * 60), place.zone) } ?: "–", color = Theme.c.text, fontSize = 15.sp, style = Tnum)
                }
            }
            HowItWorks(listOf(L("prayer.extraHeading") to L("prayer.extraNote")))
        }
    }
}

@Composable
private fun LinkCard(icon: String, title: String, onClick: () -> Unit) {
    AppCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DuoChip(icon, Theme.c.gold)
            Spacer(Modifier.width(14.dp))
            Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
        }
    }
}

/** Aylık vakit çizelgesi: gün gün altı vakit; bugün vurgulu */
@Composable
fun MonthlyPrayers(onBack: () -> Unit) {
    val place = AppPlace.current()
    val today = place.today()
    var ym by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val month = YearMonth.parse(ym)
    Column(Modifier.fillMaxSize()) {
        SubBar(L("prayer.monthly"), onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ym = month.minusMonths(1).toString() }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, L("prayer.prevMonth"), tint = Theme.c.accent)
            }
            Text("${Fmt.month(month.monthValue)} ${month.year} · ${place.name}", Modifier.weight(1f), color = Theme.c.text,
                fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { ym = month.plusMonths(1).toString() }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, L("prayer.nextMonth"), tint = Theme.c.accent)
            }
        }
        // Kemenag'da ihtiyat imsakı ve duha sütunları da var
        val sub = place.extraRows(today) != null
        val cols = listOf(L("prayer.colDay")) + Prayer.entries.flatMap {
            when {
                sub && it == Prayer.FAJR -> listOf(L("prayer.method.rowImsak"), it.title)
                sub && it == Prayer.SUNRISE -> listOf(it.title, L("prayer.method.rowDuha"))
                else -> listOf(it.title)
            }
        }
        val scroll = rememberScrollState()
        LazyColumn(Modifier.fillMaxSize().horizontalScroll(scroll).padding(horizontal = 12.dp)) {
            item { TableRow(cols, header = true, highlight = false) }
            items((1..month.lengthOfMonth()).toList()) { d ->
                val day = LocalDate.of(month.year, month.monthValue, d)
                val e = place.entries(day).associate { it.prayer to Fmt.hm(it.at, place.zone) }
                val x = if (sub) place.extraRows(day) else null
                fun hm(at: java.time.Instant?) = at?.let { Fmt.hm(it, place.zone) } ?: "–"
                TableRow(
                    listOf("$d ${Fmt.weekdayShort(day)}") + Prayer.entries.flatMap {
                        when {
                            sub && it == Prayer.FAJR -> listOf(hm(x?.first), e[it] ?: "–")
                            sub && it == Prayer.SUNRISE -> listOf(e[it] ?: "–", hm(x?.second))
                            else -> listOf(e[it] ?: "–")
                        }
                    },
                    header = false, highlight = day == today,
                )
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean, highlight: Boolean) {
    Row(
        Modifier.background(if (highlight) Theme.c.accentSoft else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(8.dp))
            .padding(vertical = 7.dp),
    ) {
        cells.forEachIndexed { i, s ->
            Text(
                s, Modifier.width(if (i == 0) 74.dp else 56.dp), fontSize = if (header) 12.sp else 14.sp,
                color = if (header) Theme.c.muted else Theme.c.text,
                fontWeight = if (header || highlight) FontWeight.SemiBold else FontWeight.Normal,
                style = if (i > 0 && !header) Tnum else TextStyle.Default,
            )
        }
    }
}
