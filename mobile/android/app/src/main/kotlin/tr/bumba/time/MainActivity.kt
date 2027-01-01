package tr.bumba.time

import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    /** Android 13 öncesinde uygulama içi dil (AppLanguage); sonrasında sistemin uygulama dili */
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Ekran görüntüsü için: adb shell am start … --ei startTab 4
        val start = intent.getIntExtra("startTab", -1)
        intent.getStringExtra("tool")?.let { Nav.toolsRoute = it }
        Nav.handleShortcut(intent)
        setContent {
            AppTheme { Root(start) }
        }
    }

    /** Widget'tan ya da bildirimden açılınca istenen sekme */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        Tab.entries.getOrNull(intent.getIntExtra("startTab", -1))?.let { Nav.tab = it; Nav.toolsRoute = intent.getStringExtra("tool") }
        Nav.handleShortcut(intent)
    }

    /** Uygulama öne gelince rozetlerin gün serisi (yalnız son gün ve gün sayısı) */
    override fun onResume() {
        super.onResume()
        BadgeStore.appOpened()
        Digest.markOpened() // sabah/akşam özetlerinin seyrekleşmesi
        WearSync.push() // saat komplikasyonları (sıradaki alarm, geri sayım)
        // Girişliyse kayıtlar ve rozetler hesapla eşitlenir (madde 7 ve 13; sahibin kararı S1)
        if (Account.signedIn) lifecycleScopeLaunchSync()
        AccentPalette.initDynamic(this) // duvar kâğıdı değişmiş olabilir (Material You)
        // Aralık antrenmanı sürüyorsa sesli duyuru hizmeti çalışsın (uygulama zorla kapatılmış olabilir)
        HiitService.sync(this)
        // Biten antrenman Health Connect'e (açıksa ve daha önce yazılmadıysa)
        HealthLog.recordHiitIfDone(this)
        // Bildirim alanındaki hava: uygulama açılınca 8 saatlik süre yeniden başlar; eskidiyse yenilenir
        LiveNotifications.weatherTouch()
        if (LiveNotifications.weatherLive() && !LiveNotifications.weatherDue()) LiveNotifications.sync(this)
        if (LiveNotifications.weatherDue()) {
            val app = applicationContext
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
                LiveNotifications.refreshWeather(app)
                LiveNotifications.sync(app)
            }
        }
    }

    /** Uygulamadan çıkarken widget'lar güncel konum ve dille yeniden çizilir */
    override fun onStart() {
        super.onStart()
        SmartSleep.appVisible = true
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) SmartSleep.onAppHidden(this)
        WidgetUpdater.updateAll(this)
    }
}

/**
 * Sekmeler (iOS'taki sırayla): Saat, Hava, Takvim, Dünya, Mevsimler, Vakitler, Araçlar.
 * Seçili sekmeye yeniden dokununca Araçlar'da açık sayfadan listeye dönülür.
 */
enum class Tab(val key: String, val on: ImageVector, val off: ImageVector) {
    CLOCK("tab.clock", Icons.Filled.Schedule, Icons.Outlined.Schedule),
    WEATHER("tab.weather", Icons.Filled.WbSunny, Icons.Outlined.WbSunny),
    CALENDAR("tab.calendar", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    // Çizgi hâlleri dolu göründüğü için seçili değilken farklı çizgi simgeler (2. analiz #95)
    WORLD("tab.world", Icons.Filled.Public, Icons.Outlined.Language),
    SEASONS("tab.seasons", Icons.Filled.Eco, Icons.Outlined.Eco),
    PRAYER("tab.prayer", Icons.Filled.DarkMode, Icons.Outlined.DarkMode),
    TOOLS("tab.tools", Icons.Filled.Apps, Icons.Outlined.Apps),
}

/**
 * Sekme ve Araçlar gezintisi (iOS'taki Router): saat ekranındaki alanlar dokununca ilgili sayfayı açar.
 * Araçlar yolları: alarm, timer, stopwatch, sleep, settings, color, homeItems, about.
 */
object Nav {
    var tab by mutableStateOf(Tab.CLOCK)
    var toolsRoute by mutableStateOf<String?>(null)
    /** Takvim sekmesi bu günü açar (saat ekranından) */
    var calendarDay by mutableStateOf<LocalDate?>(null)
    /** Saat ekranındaki dişliden açılan ayarlar (alt bar ve Araçlar'dan bağımsız; "settings", "features"…) */
    var overlay by mutableStateOf<String?>(null)
    /** Ayar alt sayfasının geri döneceği grup sayfası ("settings:general"…; 28 Aralık 2026) */
    var settingsBack by mutableStateOf<String?>("settings")
    /** Simge kısayolu "Tam ekran saat": saat sekmesi tam ekran açılır */
    var openFullscreen by mutableStateOf(false)
    /** Seçili sekmeye yeniden dokunulunca artar: sekmenin içeriği baştan kurulur, alt sayfadan ana sayfaya dönülür (1 Ocak 2027) */
    var home by androidx.compose.runtime.mutableIntStateOf(0)

    /**
     * Simge kısayolları (res/xml/shortcuts.xml, "shortcut" ekstrası): fullscreen, timer, alarm, prayer.
     */
    fun handleShortcut(intent: android.content.Intent?) {
        // Paylaşılan geri sayım bağlantısı (2. analiz #138): listeye eklenir, geri sayımlar açılır
        if (CountdownImport.handle(intent)) { overlay = null; tool("timer"); return }
        // Halka daveti (üyelik aşama 2c): Halkalar › Kodla katıl kodla açılır
        if (Circles.handle(intent)) { overlay = null; tool(if (Groups.pendingCode != null) "groups" else "circles"); return }
        when (intent?.getStringExtra("shortcut")) {
            "fullscreen" -> { overlay = null; tab = Tab.CLOCK; openFullscreen = true }
            "timer" -> { overlay = null; tool("timer") }
            "alarm" -> { overlay = null; tool("alarm") }
            "stopwatch" -> { overlay = null; tool("stopwatch") }
            "prayer" -> { overlay = null; tab = Tab.PRAYER }
        }
    }

    fun tool(route: String) {
        toolsRoute = route
        tab = Tab.TOOLS
    }
}

@Composable
fun Root(start: Int) {
    // Ekran görüntüsü ya da bildirimden: istenen sekmede açılır
    // (Araçlar'da bildirimden gelen sayfa, ör. aralık antrenmanı, onCreate'te Nav.toolsRoute'a yazılmıştır)
    remember(start) { Tab.entries.getOrNull(start)?.let { Nav.tab = it; if (it != Tab.TOOLS) Nav.toolsRoute = null } }
    val tab = Nav.tab
    val toolsRoute = Nav.toolsRoute
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    // Yan çevirince (30 Ekim 2026, sahibin isteği): saat sekmesinde tam ekran açılır, dikeye dönünce kapanır;
    // diğer sekmelerde alt bar ve sistem çubukları gizlenir ki içerik sıkışmasın
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var autoFull by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(landscape, tab) {
        if (landscape && tab == Tab.CLOCK && !fullscreen) {
            fullscreen = true
            autoFull = true
        } else if (!landscape && autoFull) {
            fullscreen = false
            autoFull = false
        }
    }
    // Yeni kurulumda ilk açılış sihirbazı (2. analiz #4); bitince ana ekran
    // Geri tuşu soruları atlamaz: ilk sayfada uygulamadan çıkılır, tanıtım sonraki açılışta sürer
    if (Onboarding.pending) {
        OnboardingScreen { Onboarding.finish() }
        return
    }
    RefreshAutoPlace()
    AskNotificationsOnce()
    AskReviewOnce()
    GreetingPromptOnce()
    // Simge kısayolundan "Tam ekran saat"
    LaunchedEffect(Nav.openFullscreen) {
        if (Nav.openFullscreen) {
            Nav.openFullscreen = false
            fullscreen = true
        }
    }

    // Saat ekranında ekran kapanmaz (Ayarlar'dan kapatılabilir); tam ekranda her zaman açık
    // Tam ekran saatte ekran kapanmaz; ayrı "ekranı açık tut" ayarı kalktı (28 Aralık 2026, patronun isteği)
    LocalView.current.keepScreenOn = fullscreen

    if (fullscreen) {
        BackHandler { fullscreen = false; autoFull = false }
        Box(Modifier.fillMaxSize()) {
            FullscreenClock { fullscreen = false; autoFull = false }
            BadgeToast(Modifier.align(Alignment.TopCenter).statusBarsPadding()) { fullscreen = false; autoFull = false }
        }
        return
    }
    // Ayarlar katmanı: geri gelince alt sayfadan ayarlara, ayarlardan saat ekranına dönülür
    Nav.overlay?.let { route ->
        val back: (String?) -> Unit = { r -> Nav.overlay = r ?: if (route in setOf("settings", "features", "appearance", "dials", "float", "homeItems", "widgets", "duo")) null else "settings" }
        BackHandler { back(null) }
        Box(Modifier.fillMaxSize().appBackdrop(Theme.c).statusBarsPadding().navigationBarsPadding().windowInsetsPadding(WindowInsets.displayCutout)) {
            ToolsScreen(route, back)
            BadgeToast(Modifier.align(Alignment.TopCenter))
        }
        return
    }
    // Alt barda yalnız açık özellikler; kapalı bir özellik açılırsa bar değişmez, sayfa geri düğmesiyle açılır (2. analiz #203)
    val tabs = Features.barTabs()
    val offBar = tab !in tabs
    var backTab by remember { mutableStateOf(Tab.CLOCK) }
    LaunchedEffect(tab) { if (!offBar) backTab = tab }
    // Alt çubuktaki araç kısayolu (uyku, tebrik) bir sekme gibi: geri tuşu Saat'e döner
    val barTool = tab == Tab.TOOLS && toolsRoute != null && (toolsRoute in Features.barTools || toolsRoute in CLOCK_TOOLS)
    // Mevsimler sayfası kalktı (28 Aralık 2026, patronun isteği): eski widget bağlantıları Saat'i açar
    LaunchedEffect(tab) { if (tab == Tab.SEASONS) Nav.tab = Tab.CLOCK }
    BackHandler(enabled = tab == Tab.TOOLS && toolsRoute != null && !barTool) { Nav.toolsRoute = null }
    BackHandler(enabled = tab != Tab.CLOCK && !(tab == Tab.TOOLS && toolsRoute != null && !barTool)) {
        Nav.tab = if (offBar) backTab else Tab.CLOCK
        if (barTool) Nav.toolsRoute = null
    }

    if (landscape) HideSystemBars()
    // Hava sekmesinde yağmur, kar, bulut bütün sayfada (4 Kasım 2026); saat ekranının hava zemini 29 Aralık 2026'da kalktı
    val clockWx = tab == Tab.WEATHER
    Box(Modifier.fillMaxSize()) {
    if (clockWx) {
        // Atıf sayfanın akışında (saat ekranında saatin altında, hava sekmesinde verinin altında); hafif karartma okunurluk için
        AnimatedBackground(FullscreenBackground.WEATHER, Modifier.fillMaxSize(), attribution = false, at = WeatherPlaces.viewed)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
    }
    CompositionLocalProvider(LocalColors provides if (clockWx) AccentPalette.find(Prefs.accent).colors(true) else Theme.c) {
    Column(Modifier.fillMaxSize().then(if (clockWx) Modifier else Modifier.appBackdrop(Theme.c))) {
        Column(Modifier.weight(1f).fillMaxWidth().statusBarsPadding().windowInsetsPadding(WindowInsets.displayCutout)) {
        if (offBar && !(tab == Tab.TOOLS && toolsRoute != null)) BackRow(backTab) { Nav.tab = backTab }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.runtime.key(tab, Nav.home) {
            when (tab) {
                Tab.CLOCK -> ClockScreen(
                    onFullscreen = { fullscreen = true; BadgeStore.hit(Badge.TAM_EKRAN) }, onOpen = { Nav.tab = it },
                    onSettings = { Nav.overlay = it },
                )
                Tab.WEATHER -> WeatherScreen()
                Tab.CALENDAR -> CalendarScreen()
                Tab.WORLD -> WorldScreen()
                Tab.SEASONS -> {}
                Tab.PRAYER -> PrayerScreen()
                Tab.TOOLS -> ToolsScreen(toolsRoute) { r ->
                    // Saat ekranından açılan araçta geri Saat'e döner
                    if (r == null && toolsRoute in CLOCK_TOOLS) Nav.tab = Tab.CLOCK
                    Nav.toolsRoute = r
                }
            }
            }
        }
        }
        // Yalnız Saat açıksa bar yok
        if (!landscape && tabs.size > 1) {
            TabBar(tabs, tab, toolsRoute, onTool = { r -> Nav.tab = Tab.TOOLS; Nav.toolsRoute = r }) { t ->
                // Seçili sekmeye yeniden dokununca o sekmenin ana sayfası (ör. Takvim › dini günlerden takvime; 1 Ocak 2027, patronun isteği)
                if (t == tab) { if (t == Tab.TOOLS) Nav.toolsRoute = null; Nav.home++ }
                Nav.tab = t
            }
        }
    }
    }
    BadgeToast(Modifier.align(Alignment.TopCenter).statusBarsPadding())
    }
}

/** Çubuktaki araç kısayolunun adı ve simgesi */
private fun barToolLabel(r: String) = L(when (r) { "sleep" -> "sleep.title"; "greet" -> "greet.title"; else -> "greet.titleN" })
private fun barToolIcon(r: String) = when (r) { "sleep" -> "bed"; "greet" -> "love_letter"; else -> "party" }

@Composable
private fun TabBar(tabs: List<Tab>, selected: Tab, route: String?, onTool: (String) -> Unit, onSelect: (Tab) -> Unit) {
    // Saat ekranından açılan araçlar (alarm, geri sayım, kronometre, uyku) Saat sekmesinde sayılır (28 Aralık 2026)
    val clockTool = selected == Tab.TOOLS && route in CLOCK_TOOLS
    // Basılı tutup sağa sola sürükleyerek sıralama (28 Aralık 2026, patronun isteği): yalnız Saat ile Tümü arasındakiler
    var slotW by remember { mutableStateOf(0f) }
    var dragging by remember { mutableStateOf<Tab?>(null) }
    var dx by remember { mutableStateOf(0f) }
    Column(Modifier.fillMaxWidth().background(Theme.c.surface).navigationBarsPadding()) {
        HorizontalDivider(color = Theme.c.border.copy(alpha = 0.6f))
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            for (t in tabs) {
                if (t == Tab.TOOLS && Features.barRoom > 0) BarAddSlot(onSelect, onTool)
                androidx.compose.runtime.key(t) {
                    val on = if (t == Tab.CLOCK) selected == Tab.CLOCK || clockTool else t == selected && !clockTool
                    val movable = t != Tab.CLOCK && t != Tab.TOOLS
                    val removable = movable
                    BarItem(
                        LineIconMap.tab(t), Features.label(t), on,
                        onRemove = if (removable) ({ Features.toggleBar(t) }) else null,
                        modifier = Modifier
                            .onGloballyPositioned { slotW = it.size.width.toFloat() }
                            .zIndex(if (dragging == t) 1f else 0f)
                            .graphicsLayer { if (dragging == t) { translationX = dx; scaleX = 1.1f; scaleY = 1.1f } },
                        drag = if (!movable) null else BarDrag(
                            onStart = { dragging = t; dx = 0f },
                            onDrag = { d ->
                                dx += d
                                val i = Features.bar.indexOf(t)
                                if (slotW > 0 && dx > slotW / 2 && i < Features.bar.size - 1) { Features.moveBar(t, 1); dx -= slotW }
                                else if (slotW > 0 && dx < -slotW / 2 && i > 0) { Features.moveBar(t, -1); dx += slotW }
                            },
                            onEnd = { dragging = null; dx = 0f },
                        ),
                    ) { onSelect(t) }
                }
            }
        }
    }
}

/** Saat ekranındaki dört düğmenin açtığı araçlar (28 Aralık 2026, patronun isteği; Tümü'den çıktılar) */
val CLOCK_TOOLS = setOf("alarm", "countdowns", "stopwatch", "sleep", "chess")

/** Çubuk öğesinin sürükleme olayları */
private class BarDrag(val onStart: () -> Unit, val onDrag: (Float) -> Unit, val onEnd: () -> Unit)

/** Çubuktaki tek öğe; basılı tutup sürükleyince yer değişir, sürüklemeden bırakınca (Saat ve Tümü dışında)
 *  "Alt çubuktan kaldır" */
@Composable
private fun RowScope.BarItem(icon: String, label: String, on: Boolean, onRemove: (() -> Unit)?, modifier: Modifier = Modifier,
                             drag: BarDrag? = null, onClick: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val color = if (on) Theme.c.accent else Theme.c.muted
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(modifier.weight(1f)) {
        var moved by remember { mutableStateOf(0f) }
        Column(
            Modifier.fillMaxWidth()
                .then(if (drag == null) Modifier else Modifier.pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { moved = 0f; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); drag.onStart() },
                        onDrag = { change, amount -> change.consume(); moved += kotlin.math.abs(amount.x); drag.onDrag(amount.x) },
                        onDragEnd = { drag.onEnd(); if (moved < 12f && onRemove != null) menu = true },
                        onDragCancel = { drag.onEnd() },
                    )
                })
                .clickable(onClick = onClick)
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Seçili sekmede simgenin arkasında ana rengin açık tonunda hap (sitedeki .nav gibi; 2. analiz #95)
            Box(
                Modifier.size(width = 56.dp, height = 30.dp).clip(RoundedCornerShape(15.dp))
                    .background(if (on) Theme.c.accentSoft else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(icon, 24.dp, color)
            }
            Text(
                label, color = color, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
            )
        }
        if (onRemove != null) DropdownMenu(menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(L("bar.remove"), color = Theme.c.text) }, onClick = { menu = false; onRemove() })
        }
    }
}

/**
 * Alt çubuktaki "Ekle" (24 Aralık 2026, patronun isteği): çubukta olmayan seçenekleri listeler: Hava, Takvim (çubuktan
 * çıkarıldıysa), Vakitler, Dünya saatleri, Uyku, Tebrik kartları (Vakitler gösterilmeyen dillerde kutlama kartları).
 * Seçilen açılır, çubuğa girer ve hemen gösterilir.
 */
@Composable
private fun RowScope.BarAddSlot(onSelect: (Tab) -> Unit, onTool: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = L("bar.addTitle")) { open = true }.padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(width = 56.dp, height = 30.dp).clip(RoundedCornerShape(15.dp))
                .border(1.5.dp, Theme.c.accent.copy(alpha = 0.6f), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                DuoIcon("plus", 22.dp, Theme.c.accent)
            }
            Text(L("bar.add"), color = Theme.c.accent, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            Text(L("bar.addTitle"), color = Theme.c.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            val tabs = listOf(Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.WORLD).filter { it !in Features.bar }
            for (t in tabs) DropdownMenuItem(
                // Dünya menüde "Dünya saatleri" (anlaşılsın diye; patronun isteği)
                text = { Text(L(if (t == Tab.WORLD) "world.h1" else t.key), color = Theme.c.text, fontSize = 16.sp) },
                leadingIcon = { DuoChip(LineIconMap.tab(t), LineIconMap.tabColor(t)) },
                onClick = {
                    open = false
                    if (Features.isOn(t)) Features.toggleBar(t) else Features.set(t, true)
                    onSelect(t)
                },
            )
        }
    }
}

/** Alt barda olmayan bir sayfa açıldığında üstte geri düğmesi: döneceği sekmenin adıyla (2. analiz #203) */
@Composable
private fun BackRow(to: Tab, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = Features.label(to)) { onBack() }.padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Theme.c.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text(Features.label(to), color = Theme.c.accent, fontSize = 16.sp)
    }
}

/** Uygulama öne gelince hesapla eşitleme (ağ işi arka planda) */
private fun ComponentActivity.lifecycleScopeLaunchSync() {
    lifecycleScope.launch { AccountSync.sync() }
}
