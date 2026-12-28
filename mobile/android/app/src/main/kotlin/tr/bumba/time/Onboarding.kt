package tr.bumba.time

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * İlk kurulum tanıtımı. 24 Aralık 2026'dan beri (patronun isteği) dört ekran ve tek düğme ("Sonraki", sonda "Başla"; içinde sağda
 * sayfa sayısı): söz → bilgi (bildirim ve konum ne işe yarar; çıkarken bildirim izni) → hava (çıkarken konum izni) → vakitler
 * (yalnız Vakitler'i başta soran dillerde; diğerlerinde tanıtım hava ekranında biter). Soru, "Geç" ve "Tanıtımı geç" yok; bitince
 * yeni kurulumda standart düzen ([QUICK]). Yeni kurulumda ve tanıtımın bu sürümünü görmemiş eski kullanıcıda bir kez açılır
 * (`onboard.seen` < [VERSION]). Ayarlar › Destek'ten yeniden gösterilir. iOS'taki Onboarding.swift ile aynı akış ve anahtarlar.
 */
object Onboarding {
    const val KEY = "onboard.pending"
    /** Görülen tanıtım sürümü; [VERSION]'dan küçükse (eski kullanıcı) bir kez daha açılır */
    const val SEEN_KEY = "onboard.seen"
    /** 2: 1.1 tanıtımı (5 Kasım 2026). 24 Aralık 2026'daki sade tanıtımda artırılmadı: eski kullanıcıya yeniden gösterilmez. */
    const val VERSION = 2
    /** Yeni kurulum işareti (bitince yok) */
    private const val FRESH_KEY = "onboard.fresh"
    /** Vakitler dil grubuna göre (9 Kasım 2026, sahibin kararları; Müslüman olmayanlar raporu A3): bu dillerde tanıtımın son
     *  ekranı Vakitler; diğer dillerde tanıtımda vakit/namaz hiç geçmez. Kişinin inancı tahmin edilmez: Vakitler Ayarlar ›
     *  Özellikler'den her dilde açılır. iOS ile aynı. */
    val PRAYER_FIRST_LANGS = setOf("tr", "ar", "id", "ur", "fa", "bn", "ms", "uz", "kk")
    val prayerFirst: Boolean get() = Strings.lang in PRAYER_FIRST_LANGS
    /** Namaz geçen metinler gösterilsin mi: bu dillerde ya da kişi Vakitler'i açmışsa */
    val prayerShown: Boolean get() = prayerFirst || Features.isOn(Tab.PRAYER)
    /** Nötr eşi olan metin (`<anahtar>N`): namaz geçmeyen hâli, Vakitler gösterilmiyorsa */
    fun neutral(key: String): String = L(if (prayerShown) key else key + "N")
    /** İzin açıklaması (`perms.<izin>.why`); konum ve bildirimde nötr eşi var */
    fun permWhy(id: String): String = if (id == "location" || id == "notify") neutral("perms.$id.why") else L("perms.$id.why")
    /** Alt çubuğa girebilen özellikler (yeni kurulumda standart düzenin dışındakiler kapalı başlar) */
    private val ASKABLE = listOf(Tab.PRAYER, Tab.WEATHER, Tab.CALENDAR, Tab.WORLD, Tab.SEASONS)
    /** Sayfa kimlikleri (testler ve CI başlangıç sayfasını sayıyla verir): 0 söz, 1 bilgi, 2 hava, 3 vakitler */
    val PAGES: List<String> get() = listOf("promise", "info", "weather") + (if (prayerFirst) listOf("prayer") else emptyList())

    var pending by mutableStateOf(false)
        private set
    /** Sihirbazın açılacağı sayfa */
    var startPage = 0
        private set
    /** Yeni kurulum mu */
    var fresh = false
        private set

    /** Features.load'dan: yeni kurulumsa ya da tanıtımın bu sürümü görülmediyse işaretler */
    fun load(fresh: Boolean) {
        val sp = Prefs.store
        // Yeni kurulumda her şey yeni: "Yeni kadranlar" kartı çıkmaz (sahibin bildirimi, 16 Kasım 2026)
        // Yeni kurulumda Vakitler'deki "kıldım" işaretleri kapalı başlar (26 Aralık 2026, Ramazan rakip analizi: yalnız vakit
        // görmek isteyene kalabalık); eski kullanıcının seçimi değişmez, Takip ekranından açılır
        if (fresh) sp.edit().putBoolean(FRESH_KEY, true).putBoolean(DialFace.SEEN_KEY, true).putBoolean("track.inline", false).apply()
        this.fresh = sp.getBoolean(FRESH_KEY, false)
        if (fresh || sp.getInt(SEEN_KEY, 0) < VERSION) sp.edit().putBoolean(KEY, true).apply()
        pending = sp.getBoolean(KEY, false)
        // Eski sürümün "Kuruluma devam et" kayıtları
        sp.edit().remove("onboard.resume").remove("onboard.resume.sig").apply()
    }

    /** Ayarlar › Destek › Tanıtımı yeniden göster */
    fun replay() {
        startPage = 0
        pending = true
        Prefs.store.edit().putBoolean(KEY, true).apply()
    }

    /** Bölümün bildirimleri (kapalı başlayan bölümde kapanır; iOS'takiyle aynı anahtarlar) */
    fun notifyKeys(t: Tab): List<String> = when (t) {
        Tab.PRAYER -> listOf(NotifyPrefs.ENABLED, "notify.friday", "notify.qibla", "notify.fasting")
        Tab.WEATHER -> listOf("notify.weather")
        Tab.CALENDAR -> listOf("notify.calendar")
        Tab.SEASONS -> listOf("notify.seasons", "notify.moon", "notify.sun", "notify.sky")
        else -> emptyList()
    }

    /** Yeni kurulumda açılan bölümler; Vakitler'i başta soran dillerde Vakitler de (bildirimleri için; çubukta değil, Tümü'nde) */
    /** 28 Aralık 2026: Dünya da çubukta (patronun isteği) */
    val QUICK: List<Tab> get() = if (prayerFirst) listOf(Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.WORLD) else listOf(Tab.WEATHER, Tab.CALENDAR, Tab.WORLD)

    /**
     * Bitince: yeni kurulumda standart düzen açılır, öbür bölümler ve bildirimleri kapalı başlar; Vakitler açıksa saatin altında
     * sıradaki vakit görünür; Araçlar (Tümü'ndeki araçlar) her zaman açık. Eski kullanıcıda (yeniden gösterilen tanıtım) seçim değişmez.
     */
    fun finish() {
        if (fresh) {
            val e = Prefs.store.edit()
            for (t in ASKABLE) if (t !in QUICK) { Features.set(t, false); for (k in notifyKeys(t)) e.putBoolean(k, false) }
            e.apply()
            for (t in QUICK) Features.set(t, true)
            // Alt çubukta Hava, Takvim ve (soran dillerde) Vakitler; kalan yer "Ekle" düğmesiyle (25 Aralık 2026, patronun isteği)
            Features.saveBar(QUICK)
            if (Features.isOn(Tab.PRAYER) && !Prefs.store.contains("homeItems")) {
                val layout = HomeLayout(HomeItem.DEFAULT_RAW)
                layout.enabled += HomeItem.NEXT
                HomeItems.raw = layout.raw
            }
            if (!Features.isOn(Tab.TOOLS)) Features.set(Tab.TOOLS, true)
        }
        Prefs.store.edit().putBoolean(KEY, false).putInt(SEEN_KEY, VERSION).remove(FRESH_KEY).apply()
        fresh = false
        pending = false
    }
}

@Composable
fun OnboardingScreen(startPage: Int = Onboarding.startPage, onDone: () -> Unit) {
    val pages = Onboarding.PAGES
    val last = pages.size - 1
    val pager = rememberPagerState(initialPage = startPage.coerceIn(0, last)) { last + 1 }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val id = pages[page]
    fun go(to: Int) { scope.launch { pager.animateScrollToPage(to.coerceIn(0, last)) } }
    BackHandler(enabled = page > 0) { go(page - 1) }
    val context = LocalContext.current
    // Bilgi sayfasından çıkarken bildirim izni (standart: önce tek cümlelik açıklama; açıklama bilgi sayfasında)
    val notifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { PrayerNotifier.reschedule(context) }
    fun askNotify() {
        Prefs.store.edit().putBoolean("notify.asked", true).apply()
        if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.notificationsAllowed(context)) {
            runCatching { notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    // Hava sayfasından çıkarken konum izni; verilirse yer telefonun konumuna göre (Konumumu kullan gibi)
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) scope.launch { AppPlace.locate(context)?.let { AppPlace.save(it.latitude, it.longitude) } }
    }
    fun askLocation() {
        val has = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!has) runCatching { locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
        else if (!Prefs.provinceChosen) scope.launch { AppPlace.locate(context)?.let { AppPlace.save(it.latitude, it.longitude) } }
    }
    Column(Modifier.fillMaxSize().appBackdrop(Theme.c).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) IconButton(onClick = { go(page - 1) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, L("onboard.back"), tint = Theme.c.muted)
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), userScrollEnabled = false) { p ->
            when (pages[p]) {
                "promise" -> PromisePage()
                "info" -> InfoPage()
                "weather" -> ArtPage("onboard.tour.weather") { WeatherArt() }
                else -> ArtPage("onboard.tour.prayer") { PrayerArt() }
            }
        }
        // Sayfa noktaları: seçili olan uzun çizgi
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(last + 1) { i ->
                val on = i == page
                Box(Modifier.padding(horizontal = 2.dp).size(if (on) 16.dp else 5.dp, 5.dp)
                    .background(if (on) Theme.c.accent else Theme.c.border, RoundedCornerShape(50)))
            }
        }
        // Tek düğme (24 Aralık 2026, patronun isteği): "Sonraki", sonda "Başla"; içinde sağda sayfa sayısı (1/4)
        val label = L(if (page == last) "onboard.start" else "onboard.next")
        Button(
            onClick = {
                when (id) {
                    "info" -> askNotify()
                    "weather" -> askLocation()
                }
                if (page < last) go(page + 1) else { Onboarding.finish(); onDone() }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Theme.c.accent, contentColor = Theme.c.onAccent),
        ) {
            Box(Modifier.fillMaxWidth()) {
                Text(label, Modifier.align(Alignment.Center), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text("${page + 1}/${last + 1}", Modifier.align(Alignment.CenterEnd), fontSize = 14.sp, style = Tnum,
                    color = Theme.c.onAccent.copy(alpha = 0.75f))
            }
        }
    }
}

/** Bilgi sayfası: bildirim ve konum izninin ne işe yaradığı (izin bu sayfadan çıkarken istenir; standart: önce tek cümle) */
@Composable
private fun InfoPage() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.semantics { invisibleToUser() }) { Ltr { NotifyArt() } }
        Text(L("onboard.info.title"), color = Theme.c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(Onboarding.neutral("onboard.info.text"), color = Theme.c.muted, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
        Text(L("onboard.trust.later"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
    }
}

/**
 * Söz sayfası (4 Aralık 2026, patronun isteği; mağaza görsellerindeki ilk sayfayla aynı söz, "Üyelik şart değil"): saat ve
 * ad, beş madde kâğıt satırlarda, altta "Tamamen ücretsiz" ve "Halka hizmet". Tanıtımın ilk sayfası.
 */
@Composable
private fun PromisePage() = BoxWithConstraints(Modifier.fillMaxSize()) {
    val c = maxHeight < 600.dp
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (c) 8.dp else 12.dp, Alignment.CenterVertically),
    ) {
        val now = rememberNow().atZone(java.time.ZoneId.systemDefault())
        AnalogClock(now, Modifier.size(if (c) 48.dp else 72.dp))
        Text(L("app.displayName"), color = Theme.c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        // Saat ve ad maddelerden biraz ayrık (yukarıda) dursun
        Column(Modifier.fillMaxWidth().padding(top = if (c) 10.dp else 24.dp), verticalArrangement = Arrangement.spacedBy(if (c) 6.dp else 8.dp)) {
            for (i in 1..4) Row(
                Modifier.fillMaxWidth().paper(Theme.c.surface, 16).padding(horizontal = 16.dp, vertical = if (c) 9.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(26.dp).background(Theme.c.accent, CircleShape), contentAlignment = Alignment.Center) {
                    Text("✓", color = Theme.c.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text(L("onboard.promise.$i"), color = Theme.c.text, fontSize = if (c) 15.sp else 17.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(L("onboard.promise.free"), color = Theme.c.accent, fontSize = if (c) 20.sp else 23.sp, lineHeight = 28.sp,
            fontFamily = AppFonts.heading, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = if (c) 10.dp else 22.dp).semantics { heading() })
        Text(L("onboard.promise.public"), color = Theme.c.muted, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

/** Güven kartı: hesap/reklam/takip yok, verileriniz bize gelmez (kurulum sayfası ve Ayarlar › İzinler) */
@Composable
fun TrustCard(compact: Boolean = false) {
    AppCard(padding = if (compact) 14 else 18) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DuoChip("privacy", Theme.c.sage)
            Spacer(Modifier.width(10.dp))
            Text(L("onboard.trust.title"), color = Theme.c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Text(L("onboard.trust.text"), color = Theme.c.text, fontSize = 15.sp, lineHeight = 21.sp)
        if (!compact) Text(Onboarding.neutral("onboard.trust.services"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** Telefon çerçevesi: yuvarlak köşeli ekran, üstte çentik */
@Composable
private fun PhoneFrame(modifier: Modifier = Modifier, screen: Color = Theme.c.surface, w: androidx.compose.ui.unit.Dp = 150.dp,
    h: androidx.compose.ui.unit.Dp = 280.dp, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier.size(w, h).background(screen, shape).border(5.dp, Theme.c.text.copy(alpha = 0.82f), shape)
            .padding(5.dp).clip(RoundedCornerShape(23.dp)),
    ) {
        content()
        Box(Modifier.align(Alignment.TopCenter).padding(top = 7.dp).size(38.dp, 9.dp)
            .background(Theme.c.text.copy(alpha = 0.82f), RoundedCornerShape(50)))
    }
}

/** 0 → 1 → 0 döngüsü: bekle, yumuşak geç, bekle (hareketi azalt açıksa ilk karede durur) */
@Composable
private fun loopPhase(period: Int = 3200): Float {
    val t = rememberInfiniteTransition(label = "tip")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Reverse), label = "p")
    val x = ((p - 0.3f) / 0.4f).coerceIn(0f, 1f)
    return x * x * (3 - 2 * x)
}

/* ---- Tanıtım çizimleri (24 Aralık 2026, patronun isteği: emoji simgeler yerine telefon ekranı çizimleri). Yazı yerine soluk
 * çizgiler, yalnız saat ve dereceler rakamla: her dilde aynı görünür. ---- */

/** Çizim + başlık + açıklama (anahtarlar `<key>.title`, `<key>.text`) */
@Composable
private fun ArtPage(key: String, art: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.semantics { invisibleToUser() }) { Ltr { art() } }
        Text(L("$key.title"), color = Theme.c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(L("$key.text"), color = Theme.c.muted, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
    }
}

/** Soluk yazı çizgisi */
@Composable
private fun Skel(width: androidx.compose.ui.unit.Dp, alpha: Float = 0.16f, h: androidx.compose.ui.unit.Dp = 6.dp, color: Color = Theme.c.text) {
    Box(Modifier.size(width, h).background(color.copy(alpha = alpha), RoundedCornerShape(50)))
}


/** Kilit ekranı: saat, iki bildirim (hava ve vakit/alarm) ve konum işareti; bildirimler sırayla belirir */
@Composable
private fun NotifyArt() {
    val k = loopPhase(3600)
    val night = Brush.verticalGradient(listOf(rgb(0xFF2A3350), rgb(0xFF4A3E62), rgb(0xFF8A5A5E)))
    PhoneFrame(w = 196.dp, h = 300.dp, screen = rgb(0xFF2A3350)) {
        Box(Modifier.fillMaxSize().background(night))
        Column(Modifier.fillMaxSize().padding(top = 30.dp, start = 12.dp, end = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Skel(54.dp, 0.45f, 5.dp, Color.White)
            Text("07:30", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Light, style = Tnum, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(14.dp))
            NotifCard("sun_cloud", Theme.c.sky, "18°", Modifier.graphicsLayer { alpha = 1f })
            Spacer(Modifier.height(8.dp))
            val prayer = Onboarding.prayerShown
            NotifCard(if (prayer) "mosque" else "alarm", if (prayer) Theme.c.gold else Theme.c.terra, if (prayer) "12:58" else "07:30",
                Modifier.graphicsLayer { alpha = 0.25f + 0.75f * k; translationY = (1 - k) * 24f })
        }
        // Konum işareti: sağ altta, halkası nabız gibi
        Box(Modifier.align(Alignment.BottomEnd).padding(14.dp).size(46.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size((30 + 16 * k).dp).background(Theme.c.accent.copy(alpha = 0.35f * (1 - k)), CircleShape))
            Box(Modifier.size(32.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                DuoIcon("pin", 20.dp, Theme.c.accent)
            }
        }
    }
}

@Composable
private fun NotifCard(icon: String, color: Color, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(14.dp)).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(30.dp).background(color.copy(alpha = 0.18f), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            DuoIcon(icon, 19.dp, color)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Skel(52.dp, 0.55f, 5.dp, rgb(0xFF2B2520))
            Skel(80.dp, 0.22f, 5.dp, rgb(0xFF2B2520))
        }
        Text(value, color = rgb(0xFF2B2520), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = Tnum)
    }
}

/** Hava ekranı: gökyüzü zeminli üst kart (simge, derece), saatlik şerit, günlük aralık çubukları */
@Composable
private fun WeatherArt() {
    val k = loopPhase(4000)
    val sky = Brush.verticalGradient(listOf(rgb(0xFF6FA8DC), rgb(0xFFA9CBEA)))
    PhoneFrame(w = 196.dp, h = 300.dp) {
        Column(Modifier.fillMaxSize().padding(top = 26.dp, start = 10.dp, end = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(96.dp).background(sky, RoundedCornerShape(16.dp)).padding(10.dp)) {
                Column {
                    Skel(46.dp, 0.6f, 5.dp, Color.White)
                    Text("18°", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Light, style = Tnum)
                    Skel(64.dp, 0.5f, 5.dp, Color.White)
                }
                Box(Modifier.align(Alignment.TopEnd).offset(x = (-4 + 6 * k).dp, y = 6.dp)) { DuoIcon("sun_cloud", 46.dp, Color.White) }
            }
            Row(Modifier.fillMaxWidth().paper(Theme.c.surface2, 14).padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("sun" to "19°", "sun_cloud" to "20°", "cloud" to "18°", "sun_rain" to "16°", "moon" to "14°").forEach { (ic, t) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        DuoIcon(ic, 16.dp, if (ic == "moon") Theme.c.dusk else Theme.c.sky)
                        Text(t, color = Theme.c.text, fontSize = 10.sp, style = Tnum)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().paper(Theme.c.surface2, 14).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(0.15f to 0.75f, 0.3f to 0.9f, 0.05f to 0.6f, 0.2f to 0.8f).forEachIndexed { i, (a, b) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Skel(18.dp, 0.3f, 5.dp)
                        DuoIcon(listOf("sun", "sun_cloud", "rain", "sun_small_cloud")[i], 13.dp, Theme.c.sky)
                        BoxWithConstraints(Modifier.weight(1f).height(5.dp).background(Theme.c.text.copy(alpha = 0.08f), RoundedCornerShape(50))) {
                            Box(Modifier.offset(x = maxWidth * a).size(maxWidth * (b - a), 5.dp)
                                .background(Brush.horizontalGradient(listOf(Theme.c.sky, Theme.c.terra)), RoundedCornerShape(50)))
                        }
                    }
                }
            }
        }
    }
}

/** Vakitler ekranı: akşam gökyüzü zeminli geri sayım kartı ve altı vakit satırı (sıradaki vurgulu) */
@Composable
private fun PrayerArt() {
    val k = loopPhase(3000)
    val dusk = Brush.verticalGradient(listOf(rgb(0xFFE9A86B), rgb(0xFFC9707A), rgb(0xFF6E5A8E)))
    val rows = listOf("dawn" to "05:42", "sunrise" to "07:10", "noon" to "12:58", "afternoon" to "15:46", "sunset" to "18:12", "night" to "19:36")
    PhoneFrame(w = 196.dp, h = 300.dp) {
        Column(Modifier.fillMaxSize().padding(top = 26.dp, start = 10.dp, end = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.fillMaxWidth().height(78.dp).background(dusk, RoundedCornerShape(16.dp)).padding(10.dp)) {
                Column {
                    Skel(70.dp, 0.65f, 5.dp, Color.White)
                    Text("01:24:" + String.format(java.util.Locale.ROOT, "%02d", (10 - (k * 3).toInt()).coerceAtLeast(0)),
                        color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light, style = Tnum)
                }
                Box(Modifier.align(Alignment.BottomEnd)) { DuoIcon("mosque", 30.dp, Color.White) }
            }
            Column(Modifier.fillMaxWidth().paper(Theme.c.surface2, 14).padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                rows.forEachIndexed { i, (ic, t) ->
                    val next = i == 4
                    Row(
                        Modifier.fillMaxWidth().background(if (next) Theme.c.accent.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        DuoIcon(ic, 15.dp, if (next) Theme.c.accent else Theme.c.gold)
                        Box(Modifier.weight(1f)) { Skel(if (i % 2 == 0) 44.dp else 36.dp, if (next) 0.45f else 0.22f, 5.dp) }
                        Text(t, color = if (next) Theme.c.accent else Theme.c.text, fontSize = 11.sp,
                            fontWeight = if (next) FontWeight.Bold else FontWeight.Normal, style = Tnum)
                    }
                }
            }
        }
    }
}
