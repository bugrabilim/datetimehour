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
 * İlk kurulum sihirbazı (3 Kasım 2026, 2. analiz #4). 5 Kasım 2026'dan beri (sahibin isteği) sorulu akış:
 * hoş geldiniz → güven kartı, konum ve bildirim → beş kısa soru (Vakitler, Hava, Takvim, Dünya, Mevsimler; her biri Evet/Hayır,
 * yanıt alt çubuğu hemen değiştirir) → özet → "Başka neler var, öğrenmek ister misiniz?" (Evet: özellikler tek tek; Hayır:
 * doğrudan son sayfa) → son sayfa "Diğer her şey Tümü'nde". "Geç" baştan itibaren her sayfada: soruların sonuna kadar geçilirse
 * yeni kurulumda yalnız Saat açık kalır ve alt çubuğun ortasında "Kuruluma devam et" çıkar (Tümü sağda); kişi ayarlardan bir şey
 * değiştirirse bu düğme kalkar. Özetten sonra "Geç" son sayfaya gider. Yeni kurulumda ve tanıtımın bu sürümünü görmemiş eski
 * kullanıcıda bir kez açılır (`onboard.seen` < [VERSION]). Ayarlar › Destek'ten yeniden gösterilir. iOS'taki Onboarding.swift ile
 * aynı akış ve anahtarlar.
 */
object Onboarding {
    const val KEY = "onboard.pending"
    /** Görülen tanıtım sürümü; [VERSION]'dan küçükse (eski kullanıcı) bir kez daha açılır */
    const val SEEN_KEY = "onboard.seen"
    /** 2: sorulu akış ve güven kartı (1.1, 5 Kasım 2026) */
    const val VERSION = 2
    /** Geçilen kurulum: alt çubukta "Kuruluma devam et" (yalnız yeni kurulumda) */
    const val RESUME_KEY = "onboard.resume"
    private const val SIG_KEY = "onboard.resume.sig"
    /** Yeni kurulum işareti (bitince ya da eski kullanıcıda yok): sorular boş başlar, geçilirse yalnız Saat açık kalır */
    private const val FRESH_KEY = "onboard.fresh"
    /** Bunlardan biri değişirse (kişi ayarlardan bir şey değiştirdi) "Kuruluma devam et" kalkar */
    private val SETTING_KEYS = listOf(
        Features.KEY, Features.BAR_KEY, "province", NotifyPrefs.ENABLED, "accent", "appearance", Atmosphere.KEY, "h12", "units",
        "fontScale", "homeItems", AppLanguage.KEY,
    )
    /** Sorulan özellikler, sırayla (alt çubuğa giriş sırası da budur) */
    /** Vakitler dil grubuna göre (9 Kasım 2026, sahibin kararları; Müslüman olmayanlar raporu A3): bu dillerde Vakitler
     *  ilk soru; diğer dillerde tanıtımda vakit/namaz hiç geçmez (soru, özellik turu, ızgara ve metinler nötr). Kişinin
     *  inancı tahmin edilmez: Vakitler Ayarlar › Özellikler'den her dilde açılır. iOS ile aynı. */
    val PRAYER_FIRST_LANGS = setOf("tr", "ar", "id", "ur", "fa", "bn")
    val prayerFirst: Boolean get() = Strings.lang in PRAYER_FIRST_LANGS
    /** Namaz geçen metinler gösterilsin mi: bu dillerde ya da kişi Vakitler'i açmışsa */
    val prayerShown: Boolean get() = prayerFirst || Features.isOn(Tab.PRAYER)
    /** Nötr eşi olan metin (`<anahtar>N`): namaz geçmeyen hâli, Vakitler gösterilmiyorsa */
    fun neutral(key: String): String = L(if (prayerShown) key else key + "N")
    /** İzin açıklaması (`perms.<izin>.why`); konum ve bildirimde nötr eşi var */
    fun permWhy(id: String): String = if (id == "location" || id == "notify") neutral("perms.$id.why") else L("perms.$id.why")
    /** Sorulabilen bütün özellikler (geçilince yeni kurulumda hepsinin bildirimi kapanır) */
    private val ASKABLE = listOf(Tab.PRAYER, Tab.WEATHER, Tab.CALENDAR, Tab.WORLD, Tab.SEASONS)
    val QUESTIONS: List<Tab> get() = if (prayerFirst) ASKABLE else ASKABLE - Tab.PRAYER
    /** Özellik turu (başka neler var sorusuna Evet denince); Vakitler turu yalnız bu dillerde */
    val TOURS: List<String> get() = listOf("alarm") + (if (prayerFirst) listOf("prayer") else emptyList()) +
        listOf("weather", "tools", "look", "widgets")
    /** Sayfa kimlikleri (testler ve CI başlangıç sayfasını sayıyla verir; Vakitler'i soran dillerde: 0 söz sayfası,
     *  1 hoş geldiniz, 2 kurulum, 3–7 sorular, 8 özet, 9–10 ipuçları, 11–16 özellik turu, 17 son sayfa "Diğer her şey
     *  Tümü'nde"; diğer dillerde 4 soru ve 5 tur: 3–6 sorular, 7 özet, 8–9 ipuçları, 10–14 tur, 15 son) */
    val PAGES: List<String> get() = listOf("promise", "info", "tour:weather") + (if (prayerFirst) listOf("tour:prayer") else emptyList())
    val SUMMARY: Int get() = PAGES.indexOf("summary")

    var pending by mutableStateOf(false)
        private set
    /** Alt çubukta "Kuruluma devam et" */
    var resume by mutableStateOf(false)
        private set
    /** Sihirbazın açılacağı sayfa (kuruluma devam edilince kurulum sayfası) */
    var startPage = 0
        private set
    /** Yeni kurulum mu (sorular boş başlar; eski kullanıcıda açık özellikler işaretli gelir) */
    var fresh = false
        private set
    /** Bu tanıtımda verilen yanıtlar */
    val answers = mutableStateMapOf<Tab, Boolean>()
    /** Sihirbaz açılırken özellikler; eski kullanıcı geçerse seçimi geri gelir */
    private var before: Pair<Set<Tab>, List<Tab>>? = null
    private val watcher = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (resume && !pending && key in SETTING_KEYS) checkResume()
    }

    /** Features.load'dan: yeni kurulumsa ya da tanıtımın bu sürümü görülmediyse işaretler */
    fun load(fresh: Boolean) {
        val sp = Prefs.store
        // Yeni kurulumda her şey yeni: "Yeni kadranlar" kartı çıkmaz (sahibin bildirimi, 16 Kasım 2026)
        if (fresh) sp.edit().putBoolean(FRESH_KEY, true).putBoolean(DialFace.SEEN_KEY, true).apply()
        this.fresh = sp.getBoolean(FRESH_KEY, false)
        if (fresh || sp.getInt(SEEN_KEY, 0) < VERSION) sp.edit().putBoolean(KEY, true).apply()
        pending = sp.getBoolean(KEY, false)
        resume = sp.getBoolean(RESUME_KEY, false)
        sp.registerOnSharedPreferenceChangeListener(watcher)
        checkResume()
    }

    /** Ayarlar › Destek › Tanıtımı yeniden göster */
    fun replay() {
        answers.clear()
        startPage = 0
        before = null
        pending = true
        Prefs.store.edit().putBoolean(KEY, true).apply()
    }

    /** Alt çubuktaki "Kuruluma devam et": söz ve hoş geldiniz sayfaları atlanır, kurulum sayfasından başlar */
    fun resumeSetup() {
        answers.clear()
        startPage = PAGES.indexOf("setup")
        before = null
        pending = true
        Prefs.store.edit().putBoolean(KEY, true).apply()
    }

    /** Sihirbaz açılınca: o anki özellikler (eski kullanıcı geçerse geri yüklenir) */
    fun begin() {
        if (before == null) before = Features.enabled to Features.bar
    }

    /** Sorunun gösterilen yanıtı: verildiyse o, eski kullanıcıda açık/kapalı durumu, yeni kurulumda boş */
    fun shown(t: Tab): Boolean? = answers[t] ?: if (fresh) null else Features.isOn(t)

    /** Yanıt hemen uygulanır (özet sayfasındaki alt çubuk canlı değişir) */
    fun answer(t: Tab, yes: Boolean) {
        answers[t] = yes
        Features.set(t, yes)
    }

    /** "Hayır" denen bölümün bildirimleri (iOS'takiyle aynı anahtarlar) */
    fun notifyKeys(t: Tab): List<String> = when (t) {
        Tab.PRAYER -> listOf(NotifyPrefs.ENABLED, "notify.friday", "notify.qibla", "notify.fasting")
        Tab.WEATHER -> listOf("notify.weather")
        Tab.CALENDAR -> listOf("notify.calendar", "notify.daily")
        Tab.SEASONS -> listOf("notify.seasons", "notify.moon", "notify.sun", "notify.sky")
        else -> emptyList()
    }

    /**
     * Sorular bitmeden "Geç": yeni kurulumda yalnız Saat (ve Tümü) açık kalır, soruların bölümleri bildirim göndermez ve alt
     * çubuğun ortasında "Kuruluma devam et" çıkar; eski kullanıcının seçimi geri gelir (onda devam düğmesi yok).
     */
    fun skip() {
        val e = Prefs.store.edit()
        if (fresh) {
            Features.save(emptySet())
            for (t in ASKABLE) for (k in notifyKeys(t)) e.putBoolean(k, false)
        } else before?.let { (on, bar) -> Features.save(on); Features.saveBar(bar) }
        e.putBoolean(KEY, false).putInt(SEEN_KEY, VERSION).remove(RESUME_KEY).remove(SIG_KEY)
        e.apply()
        // Ayarların izi yukarıdaki değişikliklerden sonra alınır (yoksa kendi yazdığımız kapatır)
        if (fresh) Prefs.store.edit().putBoolean(RESUME_KEY, true).putString(SIG_KEY, signature()).apply()
        resume = fresh
        answers.clear()
        before = null
        pending = false
    }

    /**
     * Bitince: yanıtlar kalıcı olur. "Hayır" denen bölümün bildirimi kapanır; yeni kurulumda Vakitler'e "Evet" denirse
     * saatin altında sıradaki vakit görünür. Araçlar (Tümü'ndeki araçlar) her zaman açık kalır. Bildirim izni Vakitler'e
     * "Evet" denince hemen sorulur; denmediyse uygulamanın ikinci açılışında (AskNotificationsOnce).
     */
    fun finish() {
        val e = Prefs.store.edit()
        for ((t, yes) in answers) if (!yes) for (k in notifyKeys(t)) e.putBoolean(k, false)
        // Yeni kurulumda Vakitler kapalı kaldıysa (sorulmayan dillerde de) vakit bildirimleri kapalı başlar
        if (fresh && !Features.isOn(Tab.PRAYER)) for (k in notifyKeys(Tab.PRAYER)) e.putBoolean(k, false)
        e.putBoolean(KEY, false).putInt(SEEN_KEY, VERSION).remove(RESUME_KEY).remove(SIG_KEY)
            .remove(FRESH_KEY).apply()
        if (fresh && answers[Tab.PRAYER] == true && !Prefs.store.contains("homeItems")) {
            val layout = HomeLayout(HomeItem.DEFAULT_RAW)
            layout.enabled += HomeItem.NEXT
            HomeItems.raw = layout.raw
        }
        if (fresh && !Features.isOn(Tab.TOOLS)) Features.set(Tab.TOOLS, true)
        answers.clear()
        before = null
        resume = false
        fresh = false
        pending = false
    }

    /** "Hemen başla"da dile göre hazır düzen: Vakitler'i başta soran dillerde Vakitler, Hava, Takvim; diğerlerinde Hava,
     *  Takvim, Dünya (4 Aralık 2026, patronun kararı, soru 49). Alt çubuğa bu sırayla girer. */
    val QUICK: List<Tab> get() = if (prayerFirst) listOf(Tab.PRAYER, Tab.WEATHER, Tab.CALENDAR) else listOf(Tab.WEATHER, Tab.CALENDAR, Tab.WORLD)

    /**
     * Söz sayfasındaki "Hemen başla" (4 Aralık 2026): sorular sorulmadan dile göre hazır düzen; öbür sorulan özellikler kapalı
     * ve bildirimleri kapalı başlar (Bitir'deki kurallarla). Eski kullanıcıda (güncellemede açılan tanıtım) seçimi değişmez.
     */
    fun quickStart() {
        if (fresh) {
            for (t in QUESTIONS) if (t !in QUICK) answer(t, false)
            for (t in QUICK) answer(t, true)
        }
        finish()
    }

    /** Ayarların izi: geçildiği andaki ayarlarla karşılaştırılır */
    private fun signature(): String {
        val all = Prefs.store.all
        return SETTING_KEYS.joinToString("|") { "${all[it] ?: ""}" }
    }

    /** Kişi ayarlardan bir şey değiştirdiyse "Kuruluma devam et" kalkar */
    fun checkResume() {
        if (!resume) return
        val sp = Prefs.store
        if (sp.getString(SIG_KEY, null) != signature()) {
            sp.edit().remove(RESUME_KEY).remove(SIG_KEY).remove(FRESH_KEY).apply()
            resume = false
            fresh = false
        }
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
    // Geri düğmesi gelinen sayfaya döner ("başka neler var" sorusuna Hayır denip son sayfaya atlandıysa oraya)
    val history = remember { mutableStateListOf<Int>() }
    LaunchedEffect(Unit) { Onboarding.begin() }
    fun go(to: Int) { history.add(page); scope.launch { pager.animateScrollToPage(to.coerceIn(0, last)) } }
    fun back() {
        val to = history.removeLastOrNull() ?: (page - 1)
        scope.launch { pager.animateScrollToPage(to.coerceIn(0, last)) }
    }
    BackHandler(enabled = page > 0) { back() }
    // Vakitler'e "Evet": bildirim izni hemen (sahibin isteği, 15 Kasım 2026); "Hayır"da ikinci açılışta (AskNotificationsOnce)
    val context = LocalContext.current
    val notifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { PrayerNotifier.reschedule(context) }
    fun askNotifyNow() {
        Prefs.store.edit().putBoolean("notify.asked", true).apply()
        if (Build.VERSION.SDK_INT >= 33 && !PrayerNotifier.notificationsAllowed(context)) {
            runCatching { notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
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
            if (page > 0) IconButton(onClick = { back() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, L("onboard.back"), tint = Theme.c.muted)
            }
            Spacer(Modifier.weight(1f))
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), userScrollEnabled = false) { p ->
            val pid = pages[p]
            when {
                pid == "promise" -> PromisePage()
                pid == "info" -> InfoPage()
                pid == "welcome" -> WelcomePage()
                pid == "setup" -> SetupPage()
                pid.startsWith("q:") -> {
                    val i = Onboarding.QUESTIONS.indexOfFirst { "q:" + Features.id(it) == pid }
                    QuestionPage(Onboarding.QUESTIONS[i], i + 1, Onboarding.QUESTIONS.size)
                }
                pid == "summary" -> SummaryPage()
                pid == "tip:swipe" -> TipPage("onboard.swipe") { SwipeArt() }
                pid == "tip:full" -> TipPage("onboard.full") { FullscreenArt() }
                pid == "tour:weather" -> ArtPage("onboard.tour.weather") { WeatherArt() }
                pid == "tour:prayer" -> ArtPage("onboard.tour.prayer") { PrayerArt() }
                pid.startsWith("tour:") -> TourPage(pid.removePrefix("tour:"))
                else -> TipPage("onboard.all") { AllArt() }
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
        val bottom = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp)
        // Tek düğme (24 Aralık 2026, patronun isteği): "Sonraki", sonda "Başla".
        // Bilgi sayfasından çıkarken bildirim izni, hava sayfasından çıkarken konum izni istenir.
        val label = if (page == last) "onboard.start" else "onboard.next"
        RoundButton(L(label), true, bottom.heightIn(min = 52.dp)) {
            when (id) {
                "info" -> askNotifyNow()
                "tour:weather" -> askLocation()
            }
            if (page < last) go(page + 1) else { Onboarding.quickStart(); onDone() }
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

/** İlk sayfadaki özellik ızgarası (sahibin isteği, 6 Kasım 2026): metin anahtarı → iki tonlu simge, sırası sabit.
 *  Vakitler'i soran dillerin dışında namaz yerine Uyku, Kıble yerine Widget'lar (9 Kasım 2026, sahibin kararı; iOS ile aynı). */
private val WELCOME_FEATURES: List<Pair<String, String>> get() = listOf(
    "clock" to "clock", "calendar" to "calendar", "weather" to "sun_cloud",
    if (Onboarding.prayerFirst) "prayer" to "mosque" else "sleep" to "bed", "alarm" to "alarm", "world" to "globe",
    if (Onboarding.prayerFirst) "qibla" to "kaaba" else "widgets" to "widgets", "sky" to "telescope", "pomodoro" to "tomato",
)

private fun welcomeLabel(key: String) = when (key) {
    "widgets" -> L("widgets.gallery")
    "sleep" -> L("sleep.title")
    else -> L("onboard.welcome.f.$key")
}

@Composable
private fun WelcomePage() = BoxWithConstraints(Modifier.fillMaxSize()) {
    // Tek ekrana sığar (15–16 Kasım 2026, sahibin isteği; ilk düzeltme yetmedi): sayfa 660 dp'den kısaysa sıkı düzen (saat adın
    // yanında, küçük kareler ve yazı); çok büyük yazı boyunda yine kayar
    val c = maxHeight < 660.dp
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (c) 20.dp else 24.dp, vertical = if (c) 4.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (c) 8.dp else 10.dp, Alignment.CenterVertically),
    ) {
        val now = rememberNow().atZone(java.time.ZoneId.systemDefault())
        if (c) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AnalogClock(now, Modifier.size(40.dp))
                Text(L("app.displayName"), color = Theme.c.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            AnalogClock(now, Modifier.size(72.dp))
            Text(L("app.displayName"), color = Theme.c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        // Sahibin metni (6 Kasım 2026): vurgulu iki satırlık başlık, ne yaptık, özellikler, "Neden ücretsiz?"
        Text(L("onboard.welcome.title"), color = Theme.c.accent, fontSize = if (c) 20.sp else 23.sp, lineHeight = if (c) 25.sp else 29.sp,
            fontFamily = AppFonts.heading, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        val body = if (c) 14.sp else 16.sp
        val bodyLine = if (c) 19.sp else 23.sp
        Text(L("onboard.welcome.text"), color = Theme.c.muted, fontSize = body, lineHeight = bodyLine, textAlign = TextAlign.Center)
        WelcomeFeatures(c)
        Text(L("onboard.welcome.whyTitle"), color = Theme.c.text, fontSize = if (c) 17.sp else 20.sp, lineHeight = if (c) 22.sp else 26.sp,
            fontFamily = AppFonts.heading, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = if (c) 0.dp else 4.dp).semantics { heading() })
        Text(L("onboard.welcome.why"), color = Theme.c.muted, fontSize = body, lineHeight = bodyLine, textAlign = TextAlign.Center)
    }
}

/** Izgaradaki simgenin konu rengi (DUOTONE.md) */
@Composable
private fun welcomeColor(key: String): Color = when (key) {
    "clock", "alarm", "pomodoro" -> Theme.c.terra
    "calendar" -> Theme.c.sage
    "weather", "world" -> Theme.c.sky
    "prayer", "qibla" -> Theme.c.gold
    else -> Theme.c.dusk
}

/**
 * 3 × 3 kâğıt kareler: iki tonlu simge dairede ve ad (satırdaki kareler aynı boyda). Sıkı ölçüler (8 Kasım 2026) ki
 * sayfa kaydırmadan sığsın: daire 36, glif 21, karede dikey boşluk 8, simgeyle ad arası 4, kareler arası 6.
 */
@Composable
private fun WelcomeFeatures(compact: Boolean = false) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WELCOME_FEATURES.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (key, icon) ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().paper(Theme.c.surface, 16).padding(horizontal = 4.dp, vertical = if (compact) 4.dp else 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp, Alignment.CenterVertically),
                    ) {
                        DuoChip(icon, welcomeColor(key), box = if (compact) 30.dp else 36.dp, glyph = if (compact) 18.dp else 21.dp)
                        Text(welcomeLabel(key), color = Theme.c.text, fontSize = if (compact) 12.sp else 13.sp, lineHeight = if (compact) 15.sp else 16.sp,
                            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
            }
        }
    }
}

/** Tek soru: büyük 3D simge, soru, ne değişeceği; altta Hayır / Evet (OnboardingScreen) */
@Composable
private fun QuestionPage(t: Tab, n: Int, total: Int) {
    val key = Features.id(t)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(T("onboard.q.step", n, total), color = Theme.c.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Box(Modifier.size(150.dp).background(Theme.c.surface, CircleShape), contentAlignment = Alignment.Center) {
            LineIcon(LineIconMap.tab(t), 104.dp)
        }
        Text(L("onboard.q.$key.title"), color = Theme.c.text, fontSize = 25.sp, lineHeight = 31.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(L("onboard.q.$key.text"), color = Theme.c.muted, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
        Text(L("onboard.q.note"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
    }
}

/** Özet: yanıtlara göre oluşan alt çubuk ve açılan bölümler */
@Composable
private fun SummaryPage() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(L("onboard.summary.title"), color = Theme.c.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(L("onboard.summary.text"), color = Theme.c.muted, fontSize = 15.sp)
        BarPreview(Modifier.paper(Theme.c.surface).padding(vertical = 12.dp))
        val on = Onboarding.QUESTIONS.filter { Features.isOn(it) }
        if (on.isEmpty()) Text(L("onboard.summary.none"), color = Theme.c.muted, fontSize = 15.sp)
        else AppCard(padding = 16) {
            Text(L("onboard.summary.on"), color = Theme.c.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            for (t in on) Row(verticalAlignment = Alignment.CenterVertically) {
                DuoChip(LineIconMap.tab(t), LineIconMap.tabColor(t))
                Spacer(Modifier.width(12.dp))
                Text(L(t.key), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.CheckCircle, null, tint = Theme.c.accent, modifier = Modifier.size(22.dp))
            }
        }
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

@Composable
private fun SetupPage() {
    val context = LocalContext.current
    var notifyOn by remember { mutableStateOf(PrayerNotifier.notificationsAllowed(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifyOn = PrayerNotifier.notificationsAllowed(context)
        PrayerNotifier.reschedule(context)
    }
    // Tek ekrana sığsın diye (15 Kasım 2026) servis notu yalnız Ayarlar › İzinler'deki kartta
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(L("onboard.setup.title"), color = Theme.c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        TrustCard(compact = true)
        Column(Modifier.fillMaxWidth().paper(Theme.c.surface).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DuoChip("pin", Theme.c.sage)
                Spacer(Modifier.width(10.dp))
                Text(L("settings.location"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                PlacePicker(size = 16.sp)
            }
            Text(Onboarding.neutral("perms.location.why"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Column(
            Modifier.fillMaxWidth().paper(Theme.c.surface)
                .clickable(enabled = !notifyOn) {
                    Prefs.store.edit().putBoolean("notify.asked", true).apply()
                    if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else notifyOn = PrayerNotifier.notificationsAllowed(context)
                }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DuoChip("bell", Theme.c.sage)
                Spacer(Modifier.width(10.dp))
                Text(L(if (notifyOn) "onboard.notifyOn" else "onboard.notify"), Modifier.weight(1f),
                    color = if (notifyOn) Theme.c.accent else Theme.c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (notifyOn) Icon(Icons.Filled.CheckCircle, null, tint = Theme.c.accent)
            }
            Text(Onboarding.neutral("perms.notify.why"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Text(L("onboard.trust.later"), color = Theme.c.muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** Tanıtım adımı: üstte çizim, altında başlık ve kısa açıklama (anahtarlar `<key>.title`, `<key>.text`) */
@Composable
private fun TipPage(key: String, art: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(290.dp).semantics { invisibleToUser() }, contentAlignment = Alignment.Center) { Ltr { art() } }
        Text(L("$key.title"), color = Theme.c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(if (key == "onboard.all") Onboarding.neutral("$key.text") else L("$key.text"), color = Theme.c.muted, fontSize = 16.sp,
            lineHeight = 23.sp, textAlign = TextAlign.Center)
    }
}

/** Özellik turu sayfası: üç 3D simge, başlık ve kısa açıklama (`onboard.tour.<ad>.title/text`) */
@Composable
private fun TourPage(name: String) {
    val icons = when (name) {
        "alarm" -> listOf("bed", "alarm", "moon")
        "prayer" -> listOf("kaaba", "mosque", "beads")
        "weather" -> listOf("telescope", "sun_cloud", "moon")
        "tools" -> listOf("metronome", "tomato", "knight")
        "look" -> listOf("sparkles", "palette", "clock")
        else -> listOf("sun_cloud", "clock", if (Onboarding.prayerShown) "star_crescent" else "moon")
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.semantics { invisibleToUser() }) { IconCluster(icons) }
        Text(L("onboard.tour.$name.title"), color = Theme.c.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(if (name == "widgets") Onboarding.neutral("onboard.tour.widgets.text") else L("onboard.tour.$name.text"),
            color = Theme.c.muted, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
    }
}

/** Üç 3D simge: ortada büyük, iki yanda küçük; arkada yumuşak daire */
@Composable
private fun IconCluster(icons: List<String>) {
    Box(Modifier.size(260.dp, 220.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(190.dp).background(Theme.c.surface, CircleShape))
        Box(Modifier.offset(x = (-78).dp, y = 44.dp).size(84.dp).background(Theme.c.surface2, CircleShape), contentAlignment = Alignment.Center) {
            LineIcon(icons[0], 58.dp)
        }
        Box(Modifier.offset(x = 80.dp, y = (-46).dp).size(76.dp).background(Theme.c.surface2, CircleShape), contentAlignment = Alignment.Center) {
            LineIcon(icons[2], 52.dp)
        }
        LineIcon(icons[1], 118.dp)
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

/** Saati kaydırma: analog saat sola kayar, dijital saat gelir; altta kayan parmak */
@Composable
private fun SwipeArt() {
    val now = rememberNow().atZone(java.time.ZoneId.systemDefault())
    val k = loopPhase()
    PhoneFrame {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = maxWidth
            Box(Modifier.fillMaxSize().offset(x = -w * k), contentAlignment = Alignment.Center) {
                AnalogClock(now, Modifier.size(112.dp), tap = false)
            }
            Box(Modifier.fillMaxSize().offset(x = w * (1 - k)), contentAlignment = Alignment.Center) {
                Text(String.format(java.util.Locale.ROOT, "%02d:%02d", now.hour, now.minute), color = Theme.c.ink,
                    fontSize = 38.sp, fontWeight = FontWeight.Light, style = Tnum)
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp).offset(x = (28 - 56 * k).dp).size(30.dp)
            .background(Theme.c.accent.copy(alpha = 0.25f), CircleShape).border(2.dp, Theme.c.accent, CircleShape))
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(2) { i ->
                val on = if (i == 0) k < 0.5f else k >= 0.5f
                Box(Modifier.size(if (on) 14.dp else 5.dp, 5.dp).background(if (on) Theme.c.accent else Theme.c.border, RoundedCornerShape(50)))
            }
        }
    }
}

/** Tam ekran ve gece: telefon yan döner, ekran kararır, saat kısık kırmızı olur */
@Composable
private fun FullscreenArt() {
    val now = rememberNow().atZone(java.time.ZoneId.systemDefault())
    val k = loopPhase(3600)
    val screen = androidx.compose.ui.graphics.lerp(Theme.c.surface, Color.Black, k)
    val digits = androidx.compose.ui.graphics.lerp(Theme.c.ink, Color(0xFFE0402A), k)
    PhoneFrame(Modifier.graphicsLayer { rotationZ = -90f * k }, screen = screen) {
        Column(Modifier.fillMaxSize().graphicsLayer { rotationZ = 90f * k }, horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(String.format(java.util.Locale.ROOT, "%02d:%02d", now.hour, now.minute), color = digits,
                fontSize = (34 + 14 * k).sp, fontWeight = FontWeight.Light, style = Tnum, maxLines = 1)
            Icon(Icons.Filled.Bedtime, null, tint = digits.copy(alpha = k), modifier = Modifier.padding(top = 6.dp).size(18.dp))
        }
    }
}

/** Tümü: arama, renkli araç kutuları, alt çubukta vurgulanan "Tümü" ve uzun basılan kutunun halkası */
@Composable
private fun AllArt() {
    val c = Theme.c
    val k = loopPhase(2800)
    // İki tonlu simgeler dairede (8 Kasım 2026, sahibin seçimi "B Karma")
    val tiles = listOf(
        "alarm" to c.terra, "hourglass" to c.terra, "calendar" to c.sage,
        "sun_cloud" to c.sky, "compass" to c.gold, "book" to c.gold,
        "globe" to c.sky, "moon" to c.dusk, "gear" to c.dusk,
    )
    PhoneFrame {
        Column(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().height(20.dp).background(c.surface2, RoundedCornerShape(50)).padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Search, null, tint = c.muted, modifier = Modifier.size(12.dp))
            }
            for (r in 0 until 3) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until 3) {
                    val (icon, col) = tiles[r * 3 + i]
                    val pressed = r == 0 && i == 0
                    DuoChip(icon, col, box = 34.dp, glyph = 20.dp,
                        modifier = if (pressed) Modifier.border((1 + 2 * k).dp, c.accent.copy(alpha = k), CircleShape) else Modifier)
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp).background(c.surface2).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            DuoIcon("clock", 15.dp, c.muted)
            DuoIcon("mosque", 15.dp, c.muted)
            DuoIcon("sun_cloud", 15.dp, c.muted)
            Box(Modifier.background(c.accent.copy(alpha = 0.12f + 0.2f * k), RoundedCornerShape(50)).padding(horizontal = 7.dp, vertical = 3.dp)) {
                DuoIcon("grid", 15.dp, c.accent)
            }
        }
    }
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
