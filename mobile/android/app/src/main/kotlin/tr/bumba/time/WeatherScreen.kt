package tr.bumba.time

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import kotlinx.coroutines.launch

/**
 * Hava durumu sekmesi (iOS'taki WeatherView): seçili konum için güncel durum, saatlik (24 saat) ve 7 günlük tahmin.
 * Üstteki konum adı konum seçicidir. Veri Open-Meteo'dan (Weather.kt); atıf ekranın altında.
 */
@Composable
fun WeatherScreen() {
    // Bildirim alanında hava varsayılan açık (27 Aralık 2026, patronun isteği): sayfaya ilk girişte açılır, bildirim izni
    // yoksa aynı anda sorulur; kapatmak Ayarlar › Saat görünümü'nden ya da Hızlı Ayarlar'dan
    PageGate("weather", listOf("notify"))
    val liveCtx = LocalContext.current
    LaunchedEffect(Unit) { if (!PageGate.disabled) LiveNotifications.enableByDefault(liveCtx) }
    // Ay takvimi alt sayfası (Ay kartına dokununca; Mevsimler'deki gibi)
    var moonPage by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (moonPage) {
        androidx.activity.compose.BackHandler { moonPage = false }
        Column(Modifier.fillMaxSize()) {
            SubBar(L("moon.calendarLink"), onBack = { moonPage = false }, showTitle = false)
            MoonScreen()
        }
        return
    }
    // Kayıtlı yerler arasında sağa sola kaydırarak geçiş (1 Ocak 2027, patronun isteği): ilk sayfa seçili yer, sonra kayıtlı
    // yerler; kayıtlı yer yoksa İstanbul (seçili yer İstanbul'sa Antalya). Seçili yeri değiştirmez, yalnız bu sayfada.
    val current = AppPlace.current()
    val places = WeatherPlaces.list(current)
    val pager = androidx.compose.foundation.pager.rememberPagerState { places.size }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(current.id) { pager.scrollToPage(0) }
    val shownId = places.getOrNull(pager.currentPage)?.id
    LaunchedEffect(shownId, pager.currentPage) { WeatherPlaces.viewed = if (pager.currentPage == 0) null else places.getOrNull(pager.currentPage) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { WeatherPlaces.viewed = null } }
    androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize(), key = { places.getOrNull(it)?.id ?: "$it" }) { page ->
        val p = places.getOrElse(page) { current }
        WeatherPage(p, page, places.size, onMoon = { moonPage = true }, onHome = { scope.launch { pager.animateScrollToPage(0) } })
    }
}

/** Hava sayfalarının listesi: seçili yer + kayıtlı yerler (aynı yer bir kez); kayıtlı yer yoksa İstanbul ya da Antalya.
 *  [viewed] ilk sayfa dışındaki görünen yer (zemindeki hava onu izler). */
object WeatherPlaces {
    var viewed by mutableStateOf<AppPlace?>(null)

    private fun isIstanbul(p: AppPlace): Boolean {
        val ist = Province.find("istanbul")
        return p.id == "istanbul" || p.id.startsWith("d:istanbul:") || km(p.lat, p.lon, ist.lat, ist.lon) < 60
    }

    fun list(current: AppPlace): List<AppPlace> {
        val same = { p: AppPlace -> km(p.lat, p.lon, current.lat, current.lon) < 5 }
        val saved = Prefs.savedPlaces.map { AppPlace.byId(it) }.filterNot(same).distinctBy { it.id }
        if (saved.isNotEmpty()) return listOf(current) + saved
        val def = AppPlace.of(Province.find(if (isIstanbul(current)) "antalya" else "istanbul"))
        return listOf(current, def)
    }
}

@Composable
private fun WeatherPage(place: AppPlace, index: Int, count: Int, onMoon: () -> Unit, onHome: () -> Unit) {
    var data by remember(place.lat, place.lon) { mutableStateOf(WeatherCache.cached(place.lat, place.lon)) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    // Birim değişince yeniden çizilir
    Prefs.units
    LaunchedEffect(place.lat, place.lon, attempt) {
        failed = false
        val w = WeatherCache.weather(place.lat, place.lon, force = attempt > 0)
        if (w != null) data = w else failed = data == null
    }
    // Kartlar aşağıda (27 Aralık 2026, patronun isteği): kaydırmadan 10 günlük tahminin ilk üç günü ekranın altında
    // görünecek kadar boşluk; yukarısı hava sahnesine kalır. Üçüncü günün alt kenarı ölçülür, boşluk ona göre ayarlanır.
    val scroll = rememberScrollState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    var viewBottom by remember { mutableStateOf(0f) }
    var gap by remember { mutableStateOf(0f) }
    var spacerTop by remember { mutableStateOf(0f) }
    val anchor = remember { DailyAnchor() }
    // Boşluk kartların sırasından bağımsız (29 Aralık 2026, patronun bildirimi: saatlik tahmin 10 günlüğün altına alınınca
    // büyük boşluk kalıyordu): saatlik kartın yüksekliği + 10 günlüğün üç günü ekranın altına sığacak kadar
    anchor.report = report@{
        if (viewBottom <= 0f || anchor.dailyOffset <= 0f || spacerTop <= 0f) return@report
        val margin = with(density) { 6.dp.toPx() }
        val spacing = with(density) { 16.dp.toPx() }
        val hourly = if (anchor.hourlyH > 0f) anchor.hourlyH + spacing else 0f
        val want = (viewBottom - (spacerTop + scroll.value + spacing + hourly + anchor.dailyOffset) - margin).coerceIn(0f, viewBottom * 0.6f)
        if (kotlin.math.abs(want - gap) > 1f) gap = want
    }
    Column(
        Modifier.fillMaxSize().onGloballyPositioned { viewBottom = it.boundsInRoot().bottom }
            .verticalScroll(scroll).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Başlık yok; konum sağ üstte, köşeden içeride (27 Aralık 2026, patronun isteği: bazı telefonlarda en köşeye
        // dokunulamıyor). iOS'ta da aynı yerde.
        val d = data
        Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 6.dp, top = 4.dp), horizontalArrangement = Arrangement.End) {
            if (index == 0) PlacePicker(Modifier.heightIn(min = 48.dp))
            else Row(Modifier.heightIn(min = 48.dp).clickable(onClick = onHome).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DuoIcon("pin", 18.dp, Theme.c.accent)
                Text(place.name, color = Theme.c.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        // Sayfa noktaları: kaçıncı yerde olunduğu
        if (count > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.offset(y = (-10).dp)) {
            repeat(count) { i ->
                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(if (i == index) Theme.c.text else Theme.c.text.copy(alpha = 0.35f)))
            }
        }
        when {
            d != null -> {
                Current(d)
                Spacer(Modifier.height(with(density) { gap.toDp() }).onGloballyPositioned { spacerTop = it.positionInRoot().y; anchor.report?.invoke() })
                var editing by remember { mutableStateOf(false) }
                remember { WeatherCards.migrate() }
                var onSet by remember { mutableStateOf(WeatherCards.on()) }
                // Kartlar kişinin sırasıyla (16 Kasım 2026, sahibin isteği): saatlik ve 10 günlük tahmin varsayılan olarak en
                // üstte; bir kartı basılı tutup sürükleyerek ya da "Kartları sırala"dan yeri değişir
                var orderRaw by remember { mutableStateOf(Prefs.store.getString(WeatherCards.KEY, "") ?: "") }
                val shown = WeatherCards.order(orderRaw).filter { it in onSet }
                ReorderColumn(shown, onOrder = { v ->
                    val rest = WeatherCards.order(orderRaw).filter { it !in onSet }
                    orderRaw = (v + rest).joinToString(","); Prefs.store.edit().putString(WeatherCards.KEY, orderRaw).apply()
                }) { id -> CompositionLocalProvider(LocalDailyAnchor provides anchor) { WeatherCardContent(id, d, place, onMoon) } }
                if (editing) WeatherCardsDialog(WeatherCards.order(orderRaw), onSet, onOrder = { list, on ->
                    orderRaw = list.joinToString(","); Prefs.store.edit().putString(WeatherCards.KEY, orderRaw).apply()
                    onSet = on; WeatherCards.saveOn(on)
                }, onDismiss = { editing = false })
                // En altta yalnız "Kartları sırala" düğmesi (27 Aralık 2026, patronun isteği; "Daha fazla" bölümü kalktı)
                // Kartlarla aynı kâğıt zeminde (29 Aralık 2026, patronun isteği: bej düğme hava zemininde güzel durmuyordu)
                Row(Modifier.fillMaxWidth().height(52.dp).paper(radius = 26).clip(RoundedCornerShape(26.dp)).clickable { editing = true },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    DuoIcon("sliders", 18.dp, Theme.c.text)
                    Spacer(Modifier.width(8.dp))
                    Text(L("common.more"), color = Theme.c.text, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                }
            }
            failed -> {
                Text(L("weather.error"), color = Theme.c.muted, textAlign = TextAlign.Center)
                TextButton(onClick = { attempt++ }) { Text(L("weather.retry"), color = Theme.c.accent) }
            }
            else -> {
                CircularProgressIndicator(Modifier.padding(top = 40.dp), color = Theme.c.accent)
                Text(L("weather.loading"), color = Theme.c.muted)
            }
        }
        WeatherAttribution()
    }
}

/** Hava ekranındaki kartların sırası (16 Kasım 2026, sahibin isteği; iOS'ta aynı kimlikler ve anahtar, iOS'ta ek "alerts").
 *  Kayıtta olmayan yeni kart sona eklenir. */
object WeatherCards {
    const val KEY = "weather.order"
    /** 25 Aralık 2026 sadeleştirmesi: saatlik şerit ve grafik tek kart, meteogram, model karşılaştırması ve "Dışarıda ne
     *  yapılır?" kalktı; varsayılan olarak 5 kart açık ([DEFAULT_ON]), öbürleri "Kartlar"dan açılır (`weather.on`). */
    // 27 Aralık 2026 (patronun isteği): "Şimdi" kartı ve hava etkinliğinin anahtarı (artık Ayarlar › Saat görünümü'nde)
    // kalktı; Ay varsayılan açık ve en altta, Güneş ve Ay sondan bir önce; Ayrıntılar ile Güneş ve Ay varsayılan kapalı
    // Tek konulu kartlar (WeatherTiles: UV, rüzgâr, nem, hissedilen, 24 saatlik yağış, basınç, görüş) varsayılan kapalı
    val ALL = listOf("hourly", "daily", "air", "details") + WeatherTiles.IDS + listOf("report", "sun", "moon")
    val DEFAULT_ON = listOf("hourly", "daily", "air", "humid", "moon")
    const val ON_KEY = "weather.on"
    fun on(): Set<String> = Prefs.store.getString(ON_KEY, null)?.split(",")?.filter { it in ALL }?.toSet() ?: DEFAULT_ON.toSet()
    fun saveOn(v: Set<String>) { Prefs.store.edit().putString(ON_KEY, ALL.filter { it in v }.joinToString(",")).apply() }

    /** Bir kezlik (27 Aralık 2026, patronun isteği: saatlik kart 10 günlüğün üstünde olsun): eski kayıtta saatlik kart
     *  kapalıysa ya da aşağıdaysa açılır ve günlük tahminin hemen üstüne alınır */
    fun migrate() {
        val s = Prefs.store
        if (s.getBoolean("weather.order.v2", false)) return
        val e = s.edit().putBoolean("weather.order.v2", true)
        s.getString(KEY, null)?.takeIf { it.isNotEmpty() }?.let { raw ->
            val o = order(raw).filter { it != "hourly" }.toMutableList()
            o.add(o.indexOf("daily").coerceAtLeast(0), "hourly")
            e.putString(KEY, o.joinToString(","))
        }
        s.getString(ON_KEY, null)?.let { raw -> e.putString(ON_KEY, ALL.filter { it in raw.split(",") || it == "hourly" }.joinToString(",")) }
        e.apply()
        // İkinci kez (27 Aralık 2026): Ay açılır; Güneş ve Ay ile Ay en alta alınır
        if (s.getBoolean("weather.order.v3", false)) return
        val e3 = s.edit().putBoolean("weather.order.v3", true)
        s.getString(KEY, null)?.takeIf { it.isNotEmpty() }?.let { raw ->
            e3.putString(KEY, (order(raw).filter { it != "sun" && it != "moon" } + listOf("sun", "moon")).joinToString(","))
        }
        s.getString(ON_KEY, null)?.let { raw ->
            val on = raw.split(",").toSet() + "moon"
            e3.putString(ON_KEY, ALL.filter { it in on }.joinToString(","))
        }
        e3.apply()
        // Üçüncü kez (27 Aralık 2026, patronun isteği): nem kartı varsayılan açık; kayıtlı seçime bir kez eklenir
        if (s.getBoolean("weather.order.v4", false)) return
        val e4 = s.edit().putBoolean("weather.order.v4", true)
        s.getString(ON_KEY, null)?.let { raw -> e4.putString(ON_KEY, ALL.filter { it in raw.split(",").toSet() + "humid" }.joinToString(",")) }
        e4.apply()
    }

    fun order(raw: String): List<String> {
        val out = raw.split(",").filter { it in ALL }.distinct().toMutableList()
        // Kayıtta olmayan yeni kart Güneş ve Ay'ın üstüne girer (Ay en altta kalsın)
        ALL.forEach { if (it !in out) { val i = out.indexOf("sun"); if (i >= 0 && it != "sun" && it != "moon") out.add(i, it) else out += it } }
        return out
    }

    fun title(id: String): String = when (id) {
        "hourly" -> L("wxc.hourly")
        "daily" -> L("weather.dailyHeading10")
        "details" -> L("weather.details")
        in WeatherTiles.IDS -> WeatherTiles.title(id)
        "air" -> L("aqi.title")
        "sun" -> L("weather.card.sun")
        "moon" -> L("nature.moonHeading")
        else -> L("wxr.title")
    }
}

@Composable
private fun WeatherCardContent(id: String, d: WeatherData, place: AppPlace, openMoon: () -> Unit) {
    when (id) {
        // Saatlik eğri, çipler ve ayrıntı tek kartta (şerit ve grafik aynı bilgiyi iki kez gösteriyordu)
        "hourly" -> {
            val a = LocalDailyAnchor.current
            Box(Modifier.onSizeChanged { a?.hourlyH = it.height.toFloat(); a?.report?.invoke() }) { HourlyChart(d) }
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { a?.hourlyH = 0f; a?.report?.invoke() } }
        }
        "daily" -> {
            val a = LocalDailyAnchor.current
            Box(Modifier.onGloballyPositioned { a?.dailyTop = it.positionInRoot().y }) { Daily(d) }
        }
        "details" -> Details(d)
        in WeatherTiles.IDS -> WeatherTile(id, d)
        // Hava kalitesi ve polen (2. analiz #111)
        "air" -> AirCard(place)
        // Güneş yayı ve Ay (2. analiz #109)
        "sun" -> SunMoonArc(Instant.now(), place)
        "moon" -> WeatherMoonCard(place, openMoon)
        // Anonim hava bildirimi (üyelik aşama 2d; girişliyken, sunucuda açıksa)
        "report" -> WeatherReportCard(place.lat, place.lon)
    }
}

/** Kartları basılı tutup sürükleyerek sıralayan sütun. Sürüklenen kartın görünür ortası başka bir kartın üstüne gelince
 *  sıra değişir; kart parmağın altında kalsın diye kaydırma, kartın yeni yerine göre hesaplanır. */
@Composable
fun ReorderColumn(items: List<String>, onOrder: (List<String>) -> Unit, spacing: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable (String) -> Unit) {
    var list by remember(items) { mutableStateOf(items) }
    val tops = remember { androidx.compose.runtime.mutableStateMapOf<String, Float>() }
    val heights = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var startTop by remember { mutableStateOf(0f) }
    var moved by remember { mutableStateOf(0f) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        list.forEach { id ->
            androidx.compose.runtime.key(id) {
                val isDragged = dragging == id
                Box(
                    Modifier
                        .onGloballyPositioned { tops[id] = it.positionInParent().y; heights[id] = it.size.height }
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            if (isDragged) {
                                translationY = startTop + moved - (tops[id] ?: startTop)
                                scaleX = 1.02f; scaleY = 1.02f; alpha = 0.95f
                            }
                        }
                        .pointerInput(id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragging = id; startTop = tops[id] ?: 0f; moved = 0f
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    moved += amount.y
                                    val center = startTop + moved + (heights[id] ?: 0) / 2f
                                    val target = list.firstOrNull { o ->
                                        o != id && (tops[o] ?: return@firstOrNull false).let { t -> center >= t && center <= t + (heights[o] ?: 0) }
                                    }
                                    if (target != null) {
                                        val l = list.toMutableList()
                                        l.remove(id)
                                        l.add(list.indexOf(target).coerceAtMost(l.size), id)
                                        list = l
                                    }
                                },
                                onDragEnd = { dragging = null; moved = 0f; onOrder(list) },
                                onDragCancel = { dragging = null; moved = 0f; onOrder(list) },
                            )
                        },
                ) { content(id) }
            }
        }
    }
}

/** "Daha fazla" penceresi (27 Aralık 2026, patronun isteği): kart satırın sağındaki tutamaçtan tutulup sürüklenerek
 *  sıralanır (yukarı/aşağı okları kalktı); "Varsayılana dön" ve "Tamam" kaydırılan listenin dışında, hep görünür. */
@Composable
private fun WeatherCardsDialog(order: List<String>, on: Set<String>, onOrder: (List<String>, Set<String>) -> Unit, onDismiss: () -> Unit) {
    var list by remember { mutableStateOf(order) }
    var sel by remember { mutableStateOf(on) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var moved by remember { mutableStateOf(0f) }
    val rowH = 52.dp
    val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { rowH.toPx() }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val close = { onOrder(list, sel); onDismiss() }
    androidx.compose.ui.window.Dialog(onDismissRequest = close) {
        androidx.compose.material3.Surface(shape = RoundedCornerShape(28.dp), color = Theme.c.surface) {
            Column(Modifier.padding(top = 24.dp, bottom = 12.dp)) {
                Text(L("common.more"), Modifier.padding(horizontal = 24.dp), color = Theme.c.text, fontSize = 22.sp)
                // Kilit ekranında hava (29 Aralık 2026, patronun isteği: hava sayfasında)
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { LiveWeatherSwitch() }
                Text(L("weather.cardsHint"), Modifier.padding(horizontal = 24.dp, vertical = 8.dp), color = Theme.c.muted, fontSize = 13.sp)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState(), enabled = dragging == null)) {
                    list.forEach { id ->
                        androidx.compose.runtime.key(id) {
                            val isDragged = dragging == id
                            Row(
                                Modifier.fillMaxWidth().height(rowH)
                                    .zIndex(if (isDragged) 1f else 0f)
                                    .graphicsLayer { if (isDragged) { translationY = moved; shadowElevation = 8f } }
                                    .background(if (isDragged) Theme.c.surface2 else Theme.c.surface)
                                    .padding(start = 12.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                androidx.compose.material3.Checkbox(id in sel, { c -> sel = if (c) sel + id else sel - id })
                                Text(WeatherCards.title(id), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                                androidx.compose.material3.Icon(
                                    androidx.compose.material.icons.Icons.Filled.DragHandle, null,
                                    Modifier.size(48.dp).padding(12.dp).pointerInput(id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                dragging = id; moved = 0f
                                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                moved += amount.y
                                                val i = list.indexOf(id)
                                                val step = (moved / rowPx).toInt()
                                                val j = (i + step).coerceIn(0, list.size - 1)
                                                if (j != i) {
                                                    list = list.toMutableList().apply { add(j, removeAt(i)) }
                                                    moved -= (j - i) * rowPx
                                                }
                                            },
                                            onDragEnd = { dragging = null; moved = 0f },
                                            onDragCancel = { dragging = null; moved = 0f },
                                        )
                                    },
                                    tint = Theme.c.muted,
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { list = WeatherCards.order(""); sel = WeatherCards.DEFAULT_ON.toSet() }) { Text(L("world.reset"), color = Theme.c.accent) }
                    Spacer(Modifier.weight(1f))
                    TextButton(close) { Text(L("common.done"), color = Theme.c.accent) }
                }
            }
        }
    }
}

/** "Daha fazla" bölümündeki satır: iki tonlu simge, ad, ok */
@Composable
fun MoreRow(icon: String, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        DuoChip(icon, Theme.c.accent, box = 32.dp, glyph = 19.dp)
        Spacer(Modifier.width(12.dp))
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
    }
}

/** Open-Meteo atfı (CC BY 4.0; sitedeki metin), dokununca open-meteo.com */
@Composable
fun WeatherAttribution(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Text(
        L("weather.attribution"),
        modifier.clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com/"))) },
        color = Theme.c.muted, fontSize = 12.sp, textAlign = TextAlign.Center,
    )
}

/** Üst kart: canlandırma açıksa (2. analiz #193) kart yok; hava sahnesi bütün sayfanın zemininde (MainActivity; 4 Kasım
 *  2026, önceden yalnız bu kartın içinde yağıyordu), yazılar koyu temanın açık renkleri */
@Composable
private fun WeatherHero(scene: WeatherScene?, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    if (scene == null) { AppCard(content = content); return }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun Current(d: WeatherData) {
    val c = d.current
    // Apple Hava'daki düzen (27 Aralık 2026, patronun isteği): konum adı, büyük ince sıcaklık, hissedilen, en düşük ve en
    // yüksek; durum adı yazılmaz (zeminden ve simgelerden belli). Konum adına dokununca konum değişir.
    WeatherHero(WeatherScene.of(c)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Ltr { Text(Units.temp(c.temp), color = Theme.c.text, fontSize = 96.sp, fontWeight = FontWeight.Thin, lineHeight = 100.sp) }
            // Yalnız hissedilen (27 Aralık 2026, patronun isteği: en düşük/en yüksek ve alttaki özet kalktı)
            val line = L("weather.feelsLike") + ": " + Units.temp(c.feels)
            Ltr { Text(line, color = Theme.c.text, fontSize = 19.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) }
        }
    }
}

@Composable
private fun Pill(title: String, value: String, modifier: Modifier, note: String? = null) {
    Column(modifier) {
        Text(title, color = Theme.c.muted, fontSize = 12.sp)
        Ltr { Text(value, color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        if (note != null) Text(note, color = Theme.c.muted, fontSize = 12.sp, maxLines = 2)
    }
}

/** Ek ölçümler (2. analiz #106): rüzgâr yönü ve hamle, görüş, çiy noktası, bugünkü yağış, gün doğumu/batımı */
@Composable
private fun Details(d: WeatherData) {
    val c = d.current
    val W = tr.bumba.time.core.WeatherWords
    val compass = (0..7).map { L("weather.compass.$it") }
    AppCard {
        SectionTitle(L("weather.details"))
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(L("weather.wind"), color = Theme.c.muted, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Ok rüzgârın gittiği yönü gösterir (gelen yön + 180°)
                    Text("↑", Modifier.rotate((c.windDir + 180).toFloat()), color = Theme.c.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Ltr { Text(Units.wind(c.wind), color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                }
                Text(T("weather.windFrom", compass[W.compass8(c.windDir)]), color = Theme.c.muted, fontSize = 12.sp)
            }
            if (c.gust >= 0) Pill(L("weather.gusts"), Units.wind(c.gust), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            if (c.visibility >= 0) Pill(L("weather.visibility"), Units.distance(c.visibility), Modifier.weight(1f), L(W.visibility(c.visibility)))
            if (!c.dew.isNaN()) Pill(L("weather.dewPoint"), Units.temp(c.dew), Modifier.weight(1f), L(W.dew(c.dew)))
        }
        Row(Modifier.fillMaxWidth()) {
            Pill(L("weather.precipitation"), Units.precip(d.today?.precip ?: c.precipitation), Modifier.weight(1f))
            Pill(L("weather.rainChanceShort"), Fmt.percent(d.rainNow), Modifier.weight(1f))
        }
        d.today?.let { t ->
            Row(Modifier.fillMaxWidth()) {
                Pill(L("weather.sunrise"), t.sunrise?.let { Fmt.hm(it, d.zone) } ?: "–", Modifier.weight(1f))
                Pill(L("weather.sunset"), t.sunset?.let { Fmt.hm(it, d.zone) } ?: "–", Modifier.weight(1f))
            }
        }
    }
}

/** Ay kartı (2. analiz #109): evre, aydınlık yüzde, yeni aya ve dolunaya kalan gün, doğuş/batış; dokununca Ay takvimi */
@Composable
private fun WeatherMoonCard(place: AppPlace, onOpen: () -> Unit) {
    val now = Instant.now()
    val moon = tr.bumba.time.core.Nature.moon(now.toEpochMilli())
    val today = place.today(now)
    val rs = moonRiseSet(place, today)
    fun days(ms: Long) = Math.max(0, Math.round((ms - now.toEpochMilli()) / 86_400_000.0)).toInt()
    AppCard(Modifier.clickable(onClick = onOpen)) {
        SectionTitle(L("nature.moonHeading"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoonPhaseIcon(moon.phaseIndex, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(L("nature.phases.${MOON_PHASE_KEYS[moon.phaseIndex]}"), color = Theme.c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(T("nature.illumination", Math.round(moon.illumination * 100)), color = Theme.c.muted, fontSize = 13.sp)
                Text("↑ ${moonTime(rs.rise, place, "nature.moonNoRise")}   ↓ ${moonTime(rs.set, place, "nature.moonNoSet")}", color = Theme.c.text, fontSize = 13.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(L("nature.phases.new") + ": " + T("weather.moonDays", days(moon.nextNewMoon)), color = Theme.c.muted, fontSize = 13.sp)
                Text(L("nature.phases.full") + ": " + T("weather.moonDays", days(moon.nextFullMoon)), color = Theme.c.muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun Hourly(d: WeatherData) {
    val now = Instant.now().minusSeconds(3600)
    val items = d.hourly.filter { it.at.isAfter(now) }.take(24)
    AppCard {
        SectionTitle(L("weather.hourlyHeading"))
        Ltr {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for (h in items) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(Fmt.time(h.at, d.zone), color = Theme.c.muted, fontSize = 12.sp)
                        WeatherIcon(WeatherCode.of(h.code), h.isDay, 24.dp)
                        Text(Units.temp(h.temp), color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        if (h.rain >= 10) Text(Fmt.percent(h.rain), color = Color(0xFF1E88E5), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

/** 10 günlük tahminin üçüncü gününün alt kenarı (sayfa boşluğu bunu ekranın altına getirir) */
class DailyAnchor {
    var report: (() -> Unit)? = null
    /** Saatlik kartın yüksekliği (kapalıysa 0) ve 10 günlük kartın üstünden üçüncü günün altına uzaklık */
    var hourlyH = 0f
    var dailyOffset = 0f
    var dailyTop = 0f
}
val LocalDailyAnchor = androidx.compose.runtime.staticCompositionLocalOf<DailyAnchor?> { null }

@Composable
private fun Daily(d: WeatherData) {
    val anchor = LocalDailyAnchor.current
    val days = d.daily.take(10)  // iOS ile aynı: WeatherKit en çok 10 gün verir
    // Güne dokununca ayrıntı (2. analiz #107)
    var open by remember { mutableStateOf<WeatherData.Day?>(null) }
    open?.let { DayDetailDialog(d, it) { open = null } }
    val lo = days.minOfOrNull { it.min } ?: 0.0
    val hi = days.maxOfOrNull { it.max } ?: 1.0
    AppCard {
        SectionTitle(L("weather.dailyHeading10"))
        days.forEachIndexed { i, day ->
            Ltr {
                Row(Modifier.fillMaxWidth().height(48.dp).clickable { open = day }
                    .then(if (i == 2) Modifier.onGloballyPositioned { r ->
                        val b = r.positionInRoot().y + r.size.height
                        if (anchor != null && anchor.dailyTop > 0f && b > anchor.dailyTop) { anchor.dailyOffset = b - anchor.dailyTop; anchor.report?.invoke() }
                    } else Modifier),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (i == 0) L("client.today") else Fmt.weekdayShort(day.date), Modifier.width(56.dp), color = Theme.c.text, fontSize = 17.sp)
                    // Simgenin altında yağış ihtimali (%20 ve üstü; Apple Hava gibi)
                    Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        WeatherIcon(WeatherCode.of(day.code), size = 26.dp)
                        if (day.rain >= 20) Text(Fmt.percent(day.rain), color = RAIN_TEXT, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(Units.temp(day.min), Modifier.width(42.dp), color = Theme.c.muted, textAlign = TextAlign.Center)
                    BoxWithConstraints(Modifier.weight(1f).height(6.dp)) {
                        val w = maxWidth.value
                        val span = maxOf(1.0, hi - lo)
                        val x0 = ((day.min - lo) / span * w).toFloat()
                        val x1 = ((day.max - lo) / span * w).toFloat()
                        Box(Modifier.fillMaxSize().background(Theme.c.surface2, RoundedCornerShape(3.dp)))
                        Box(
                            Modifier.offset(x = x0.dp).width(maxOf(6f, x1 - x0).dp).fillMaxSize()
                                .background(Brush.horizontalGradient(listOf(Color(0xFF1E88E5), Color(0xFFFB8C00))), RoundedCornerShape(3.dp)),
                        )
                    }
                    Text(Units.temp(day.max), Modifier.width(42.dp), color = Theme.c.text, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Yağış ihtimali yazısı (açık mavi; iki temada okunur) */
val RAIN_TEXT = Color(0xFF3B9BEA)

/** Sayılar ve saatler Arapçada da soldan sağa */
@Composable
fun Ltr(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}
