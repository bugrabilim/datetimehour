package tr.bumba.time

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brightness3
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.EmojiNature
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Tümü" sayfası (Seçenek B, 2. analiz #195–#197; iOS AllView ile aynı kimlikler ve kayıtlar):
 * üstte genel arama (araç, ayar, içerik), 4 karelik sık kullanılanlar (uzun basınca ekle/çıkar; boşsa son kullanılanlar),
 * sonra kategoriler (Süre ve alarm, Gün ve plan, Gök ve dünya, İbadet), sonda Rozetler. Ayarlar sağ üstteki dişliden.
 * Yalnız açık özelliklerin girişleri görünür. Kayıt: `all.favs`, `all.recent` (virgülle kimlik).
 */
enum class AllCat(val key: String) {
    TIME("all.cat.time"), PLAN("all.cat.plan"), SKY("all.cat.sky"), FAITH("worship.title"), MORE("tab.more"), SETTINGS("settings.title");

    /** Kategori rengi (doğal tasarım madde 4): zaman kiremit, plan adaçayı, gök mavi, ibadet altın, diğer akşam moru */
    @Composable
    fun color(): Color = when (this) {
        TIME -> Theme.c.terra; PLAN -> Theme.c.sage; SKY -> Theme.c.sky; FAITH -> Theme.c.gold; MORE -> Theme.c.dusk; SETTINGS -> Theme.c.sage
    }
}

/**
 * Bir giriş: [tab] doluysa o özellik sekmesi açılır (çubukta değilse geri düğmeli sayfa), değilse Araçlar yolu [route].
 * [feature] kapalıysa giriş gösterilmez.
 */
data class AllEntry(
    val id: String, val titleKey: String, val icon: ImageVector, val cat: AllCat,
    val feature: Tab?, val tab: Tab? = null, val route: String? = null, val words: String = "",
    /** false: Tümü'nün ızgarasında yok, yalnız aramada (28 Aralık 2026, patronun isteği) */
    val grid: Boolean = true,
) {
    val title: String get() = L(titleKey)
}

object AllPrefs {
    const val FAVS = "all.favs"
    const val RECENT = "all.recent"
    const val MAX = 4

    /**
     * Sadeleştirme (25 Aralık 2026, patronun onayı): 50 kare 21'e indi. Ay, gece gökyüzü, güneş yolu ve fotoğraf ışığı
     * Mevsimler'in içinde; takvim yaprağı ve dini günler Takvim'de; dualar, Esma ve hadis tek sayfa; halkalar Gruplar'da;
     * geri sayımlar Zamanlayıcı'da. Ayarlar sağ üstteki dişliden, Rozetler Ayarlar'da.
     */
    val entries: List<AllEntry> = listOf(
        // 28 Aralık 2026 (patronun isteği): alarm, geri sayım, kronometre ve uyku saat ekranında; zamanlayıcı, toplantı
        // planlayıcı ve Mevsimler kalktı; Hava, Dünya, Takvim alt çubukta, tebrik kartları Vakitler › Daha fazla'da
        AllEntry("alarm", "tools.hub.cards.alarm.name", Icons.Filled.Alarm, AllCat.TIME, Tab.TOOLS, route = "alarm", grid = false),
        AllEntry("countdowns", "tools.hub.cards.countdown.name", Icons.Filled.HourglassBottom, AllCat.TIME, Tab.TOOLS, route = "countdowns", words = "countdowns.heading", grid = false),
        AllEntry("stopwatch", "tools.hub.cards.stopwatch.name", Icons.Filled.Timer, AllCat.TIME, Tab.TOOLS, route = "stopwatch", grid = false),
        AllEntry("sleep", "sleep.title", Icons.Filled.Bedtime, AllCat.TIME, Tab.TOOLS, route = "sleep", grid = false),
        AllEntry("chess", "chess.h1", Icons.Filled.Games, AllCat.TIME, Tab.TOOLS, route = "chess", grid = false),
        AllEntry("calendar", "tab.calendar", Icons.Filled.CalendarMonth, AllCat.PLAN, Tab.CALENDAR, tab = Tab.CALENDAR,
            words = "leaf.title relday.title", grid = false),
        // Gruplar Ayarlar grubunda (28 Aralık 2026, patronun isteği)
        AllEntry("groups", "group.title", Icons.Filled.Groups, AllCat.SETTINGS, Tab.TOOLS, route = "groups",
            words = "circle.title circle.kindZikir circle.kindHatim group.k.geri-sayim group.k.dunya group.k.oylama group.k.alarm group.k.gozlem"),
        AllEntry("greet", "greet.title", Icons.Filled.Celebration, AllCat.PLAN, Tab.TOOLS, route = "greet",
            words = "greet.titleN greet.birthday greet.newyear greet.anniversary greet.graduation greet.newjob", grid = false),
        AllEntry("weather", "tab.weather", Icons.Filled.WbSunny, AllCat.SKY, Tab.WEATHER, tab = Tab.WEATHER, grid = false),
        AllEntry("world", "tab.world", Icons.Filled.Public, AllCat.SKY, Tab.WORLD, tab = Tab.WORLD, grid = false),
        // Ramazan sözcükleri (26 Aralık 2026): imsakiye, iftar, sahur, hatim, son on gece Vakitler'deki Ramazan kartında
        AllEntry("prayer", "tab.prayer", Icons.Filled.DarkMode, AllCat.FAITH, Tab.PRAYER, tab = Tab.PRAYER,
            words = "ramadan.imsakiye live.iftar live.sahur ramadan.sahurAlarm ramadan.lastTen ramadan.hatim ramadan.tarawih prayer.adjust.title prayer.method.app"),
        AllEntry("qibla", "qibla.title", Icons.Filled.Explore, AllCat.FAITH, Tab.PRAYER, route = "qibla"),
        AllEntry("quran", "quran.title", Icons.AutoMirrored.Filled.MenuBook, AllCat.FAITH, Tab.PRAYER, route = "quran"),
        AllEntry("zikir", "zikir.title", Icons.Filled.TouchApp, AllCat.FAITH, Tab.PRAYER, route = "zikir"),
        AllEntry("track", "track.title", Icons.Filled.TaskAlt, AllCat.FAITH, Tab.PRAYER, route = "track"),
        AllEntry("duas", "readings.title", Icons.Filled.VolunteerActivism, AllCat.FAITH, Tab.PRAYER, route = "duas",
            words = "dua.title esma.title hadith.title"),
        AllEntry("guide", "guide.title", Icons.Filled.SelfImprovement, AllCat.FAITH, Tab.PRAYER, route = "guide"),
        AllEntry("kaaba", "kaaba.h1", Icons.Filled.LiveTv, AllCat.FAITH, Tab.PRAYER, route = "kaaba", words = "kaaba.fridayHeading kaaba.liveHeading kaaba.medina kaaba.liveHeadingMedina"),
        AllEntry("zakat", "zakat.title", Icons.Filled.Calculate, AllCat.FAITH, Tab.PRAYER, route = "zakat"),
        // Ayarlar grubu (28 Aralık 2026, patronun isteği: "başlıkları buton yap, ayarlar menüsü çok karışık")
        AllEntry("set:account", "account.title", Icons.Filled.Settings, AllCat.SETTINGS, null, route = "account"),
        AllEntry("set:general", "settings.color.general", Icons.Filled.Settings, AllCat.SETTINGS, null, route = "settings:general"),
        AllEntry("set:look", "settings.group.look", Icons.Filled.Settings, AllCat.SETTINGS, null, route = "settings:look"),
        AllEntry("set:support", "support.title", Icons.Filled.Settings, AllCat.SETTINGS, null, route = "settings:support"),
        // Rozetler kendi karesiyle (28 Aralık 2026, patron: "Rozetler butonu nerede göremiyorum")
        AllEntry("set:badges", "badges.h1", Icons.Filled.MilitaryTech, AllCat.SETTINGS, null, route = "badges"),
    )

    /**
     * Girişin simgesi (her giriş ayrı nesne, aynı Material simgesini paylaşanlar da ayrışır); 8 Kasım 2026'dan beri iki
     * tonlu (DuoIcons). Ayar arama girdileri `s:` öneksiz aynı tabloda.
     */
    fun line(id: String): String? = mapOf(
        "alarm" to "alarm", "timer" to "hourglass", "stopwatch" to "stopwatch", "pomodoro" to "tomato",
        "study" to "books", "sleep" to "bed", "wakeGame" to "chick", "breath" to "wind", "chess" to "knight",
        "metronome" to "metronome", "talking" to "speaker", "exam" to "paper", "classroom" to "school",
        "timecalc" to "calc", "calendar" to "calendar", "leaf" to "leafcal", "datecalc" to "date",
        "planner" to "people", "journal" to "notebook", "bridge" to "bridge", "retire" to "beach",
        "weather" to "sun_cloud", "world" to "globe", "seasons" to "leaf", "moon" to "moon", "sky" to "telescope",
        "sunpath" to "sunset", "photo" to "aperture", "panchang" to "sunrise", "zodiac" to "milkyway", "prayer" to "mosque", "qibla" to "compass", "quran" to "book",
        "zikir" to "beads", "track" to "checklist", "circles" to "people", "groups" to "people", "duas" to "hands", "esma" to "sparkles", "kaaba" to "kaaba", "hadith" to "scroll",
        "guide" to "guide", "reldays" to "star_crescent", "greet" to "love_letter", "greetN" to "party", "zakat" to "coin",
        "settings" to "gear", "badges" to "medal", "location" to "pin",
        "appearance" to "clock", "color" to "palette", "dials" to "dial", "widgets" to "widgets", "homeItems" to "homeitems",
        "features" to "features", "notifications" to "bell", "language" to "language", "about" to "info", "shareQr" to "qr",
        "account" to "account", "reportProblem" to "mail", "countdowns" to "hourglass",
        "set:account" to "account", "set:general" to "gear", "set:look" to "palette", "set:support" to "info", "set:badges" to "medal",
    )[id.removePrefix("s:")]?.takeIf { DuoIcons.has(it) || Meteocons.has(it) || LineIcons.get(it).isNotEmpty() }

    /** Aramada ayar sayfaları da çıkar (Ayarlar'ın alt sayfaları) */
    val settings: List<AllEntry> = listOf(
        AllEntry("s:settings", "settings.title", Icons.Filled.Settings, AllCat.MORE, null, route = "settings"),
        AllEntry("s:appearance", "look.title", Icons.Filled.Watch, AllCat.MORE, null, route = "appearance",
            words = "clock.type client.formatLabel client.format24 client.format12 look.seconds"),
        // Konum ayarlardan kalktı (28 Aralık 2026, soru 20): aramada Hava sayfasını açar, konum sağ üstte
        AllEntry("s:location", "settings.location", Icons.Filled.Place, AllCat.MORE, null, tab = Tab.WEATHER),
        AllEntry("s:color", "settings.color", Icons.Filled.Palette, AllCat.MORE, null, route = "color"),
        AllEntry("s:dials", "dial.title", Icons.Filled.ColorLens, AllCat.MORE, null, route = "dials"),
        AllEntry("s:widgets", "widgets.gallery", Icons.Filled.Widgets, AllCat.MORE, null, route = "widgets"),
        AllEntry("s:badges", "badges.h1", Icons.Filled.MilitaryTech, AllCat.MORE, null, route = "badges"),
        AllEntry("s:homeItems", "home.customize", Icons.Filled.Apps, AllCat.MORE, null, route = "homeItems", words = "home.editScreen home.edit"),
        AllEntry("s:notifications", "settings.notifications", Icons.Filled.Notifications, AllCat.MORE, null, route = "notifications"),
        AllEntry("s:language", "lang.title", Icons.Filled.Language, AllCat.MORE, null, route = "language"),
        AllEntry("s:account", "account.title", Icons.Filled.AccountCircle, AllCat.MORE, null, route = "account", words = "account.signIn"),
        AllEntry("s:about", "settings.about", Icons.Filled.Info, AllCat.MORE, null, route = "about"),
        AllEntry("s:shareQr", "support.qr", Icons.Filled.QrCode2, AllCat.MORE, null, route = "shareQr"),
        AllEntry("s:reportProblem", "account.fbTitle", Icons.Filled.Email, AllCat.MORE, null, route = "reportProblem"),
    )

    /** Tebrik kartları: Vakitler gösterilmeyen dillerde "Kutlama kartları" (yalnız nötr vesileler) */
    fun visible(e: AllEntry) = e.feature == null || Features.isOn(e.feature)
    fun title(e: AllEntry) = if (e.id == "greet" && !Onboarding.prayerShown) L("greet.titleN") else e.title
    fun route(e: AllEntry) = if (e.id == "greet" && !Onboarding.prayerShown) "greetN" else e.route

    fun byId(id: String) = (entries + settings).firstOrNull { it.id == id }

    private fun list(key: String) = Prefs.store.getString(key, "")!!.split(",").filter { it.isNotEmpty() }

    var favs by mutableStateOf(list(FAVS))
        private set
    var recent by mutableStateOf(list(RECENT))
        private set

    fun reload() { favs = list(FAVS); recent = list(RECENT) }

    /** Kapalı başlıklar (varsayılan hepsi açık) */
    var closed by mutableStateOf(list("all.closed").toSet())
    fun toggleClosed(key: String) {
        closed = if (key in closed) closed - key else closed + key
        Prefs.store.edit().putString("all.closed", closed.joinToString(",")).apply()
    }

    /** Ekler ya da çıkarır; 4 doluysa null döner */
    fun toggleFav(id: String): Boolean? {
        val v = if (id in favs) favs - id else if (favs.size >= MAX) return null else favs + id
        favs = v
        Prefs.store.edit().putString(FAVS, v.joinToString(",")).apply()
        return id in v
    }

    fun used(id: String) {
        val v = (listOf(id) + recent.filter { it != id }).take(MAX)
        recent = v
        Prefs.store.edit().putString(RECENT, v.joinToString(",")).apply()
    }

    /** Arama: ad, kategori ve ek sözcükler; Türkçe ve diğer dillerde aksan/büyük harf duyarsız (District.fold) */
    fun search(q: String, extra: List<Pair<AllEntry, String>> = emptyList()): List<Pair<AllEntry, String>> {
        val f = District.fold(q.trim())
        if (f.isEmpty()) return emptyList()
        val words = f.split(" ").filter { it.isNotEmpty() }
        fun hit(text: String) = District.fold(text).let { t -> words.all { it in t } }
        val out = mutableListOf<Pair<AllEntry, String>>()
        // Vakitler kapalıyken de ibadet araçları aramada çıkar (26 Aralık 2026, Ramazan rakip analizi #20); açınca Vakitler açılır
        for (e in entries + settings) {
            val hay = e.title + " " + L(e.cat.key) + " " + e.words.split(" ").filter { it.isNotEmpty() }.joinToString(" ") { L(it) }
            if (hit(hay)) out += e to L(e.cat.key)
        }
        for ((e, label) in extra) if (hit(label)) out += e to label
        return out
    }

    /** Bir girişi açar: özellik sekmesi ya da Araçlar yolu; son kullanılanlara yazılır */
    fun open(e: AllEntry, onRoute: (String?) -> Unit, route: String? = null) {
        if (!e.id.startsWith("s:")) used(e.id)
        if (e.feature != null && !Features.isOn(e.feature)) Features.set(e.feature, true)
        when {
            e.tab != null -> Nav.tab = e.tab
            else -> onRoute(route ?: route(e))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllScreen(onRoute: (String?) -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(toast) { if (toast != null) { kotlinx.coroutines.delay(2200); toast = null } }
    fun longPress(e: AllEntry) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        toast = when (AllPrefs.toggleFav(e.id)) { true -> L("all.favAdded"); false -> L("all.favRemoved"); null -> L("all.favFull") }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            // Ayarlar 28 Aralık 2026'dan beri Tümü'nün sonundaki "Ayarlar" grubunda (dişli kalktı)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true,
                placeholder = { Text(L("all.search"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Theme.c.muted) },
                trailingIcon = if (query.isNotEmpty()) { { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, L("all.clear"), tint = Theme.c.muted) } } } else null,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Theme.c.accent, unfocusedBorderColor = Theme.c.border),
            )
            if (query.isNotBlank()) {
                // İçerik: sure adları (Kur'an açılınca o sure)
                val extra = remember(query) {
                    if (!Features.isOn(Tab.PRAYER)) emptyList() else runCatching {
                        Quran.load(context)
                        val q = AllPrefs.byId("quran")!!
                        Quran.suras.mapIndexed { i, s -> q.copy(id = "quran", route = "quran:${i + 1}") to "${i + 1}. ${s.title}" }
                    }.getOrDefault(emptyList())
                }
                val results = AllPrefs.search(query, extra)
                if (results.isEmpty()) EmptyState(Icons.Filled.Search, L("settings.noResult"), null)
                AppCard(padding = 4) {
                    for ((i, r) in results.take(40).withIndex()) {
                        val (e, sub) = r
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(onClick = { AllPrefs.open(e, onRoute, e.route) }, onLongClick = null)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBox(e.icon, tint = e.cat.color(), line = AllPrefs.line(e.id))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (e.route?.startsWith("quran:") == true) sub else e.title, color = Theme.c.text, fontSize = 16.sp)
                                Text(if (e.route?.startsWith("quran:") == true) e.title else sub, color = Theme.c.muted, fontSize = 12.sp)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
                        }
                        if (i < results.size - 1) androidx.compose.material3.HorizontalDivider(Modifier.padding(start = 58.dp), color = Theme.c.border.copy(alpha = 0.5f))
                    }
                }
                return@Column
            }
            for (cat in AllCat.entries) {
                // İbadet kareleri Vakitler › Daha fazla'da (28 Aralık 2026, patronun isteği); Vakitler alt çubukta değilse
                // yalnız Vakitler karesi kalır. Aramada hepsi çıkar.
                val list = AllPrefs.entries.filter { it.cat == cat && it.grid && AllPrefs.visible(it) }
                    // 28 Aralık 2026: bu sayfa artık "Ayarlar"; ibadet kareleri Vakitler › Daha fazla'da
                    .filter { cat != AllCat.FAITH }
                if (list.isEmpty()) continue
                Spacer(Modifier.height(10.dp))
                // Sayfanın kendisi Ayarlar: o grubun başlığı yok
                if (cat == AllCat.SETTINGS || SectionTitle(L(cat.key), cat.name)) {
                    TileGrid(list, columns = 4, fav = false, onOpen = { AllPrefs.open(it, onRoute) }, onLong = {})
                }
            }
            // Vakitler kapalıyken görünür giriş (26 Aralık 2026, Ramazan rakip analizi #20): tanıtımda sorulmayan dillerde de
            // namaz vakitleri ve ibadet araçları tek dokunuşla açılır; kimsenin inancı tahmin edilmez, yalnız kapı görünür.
            if (!Features.isOn(Tab.PRAYER)) {
                Spacer(Modifier.height(10.dp))
                if (SectionTitle(L(AllCat.FAITH.key), AllCat.FAITH.name)) AppCard {
                    Text(L("all.faithOff"), color = Theme.c.muted, fontSize = 14.sp)
                    RoundButton(L("all.faithOn"), prominent = true, modifier = Modifier.fillMaxWidth()) { Features.set(Tab.PRAYER, true) }
                }
            }
        }
        toast?.let {
            Text(
                it, color = Theme.c.bg, fontSize = 14.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).background(Theme.c.text.copy(alpha = 0.9f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

/** Açılır kapanır başlık; açıksa true döner. Kapalı başlıklar `all.closed`ta (virgülle) kalır */
@Composable
private fun SectionTitle(text: String, key: String): Boolean {
    val open = key !in AllPrefs.closed
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { AllPrefs.toggleClosed(key) }.padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
        Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = Theme.c.muted)
    }
    return open
}

/** Kategorideki kareler: simge kutusu + ad; uzun basınca sık kullanılanlara eklenir/çıkar */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TileGrid(list: List<AllEntry>, columns: Int, fav: Boolean, onOpen: (AllEntry) -> Unit, onLong: (AllEntry) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Tablette daha çok sütun
        val cols = if (maxWidth >= 560.dp) columns + 2 else columns
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in list.chunked(cols)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (e in row) {
                        val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Column(
                            Modifier.weight(1f).heightIn(min = 92.dp).pressScale(press).paper(radius = 16)
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(press, androidx.compose.material3.ripple(), onClickLabel = AllPrefs.title(e), onClick = { onOpen(e) }, onLongClick = { onLong(e) })
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box {
                                IconBox(e.icon, tint = e.cat.color(), line = AllPrefs.line(e.id), box = 42.dp, glyph = 25.dp)
                                if (fav) Icon(Icons.Filled.Star, null, tint = Theme.c.accent, modifier = Modifier.size(12.dp).align(Alignment.TopEnd))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(AllPrefs.title(e), color = Theme.c.text, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2,
                                overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
