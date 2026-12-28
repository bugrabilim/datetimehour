package tr.bumba.time

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/**
 * Alt bar yerine özellik aç/kapa (30 Ekim 2026, sahibin kararı): ilk açılışta yalnız Saat; Ayarlar › Özellikler'den
 * Hava, Takvim, Dünya, Mevsimler, Vakitler ve Araçlar tek tek açılır. 3 Kasım 2026'dan beri (Seçenek B) alt çubukta
 * Saat, kullanıcının seçtiği en çok 3 özellik ve "Tümü" durur; yalnız Saat açıksa çubuk yok (Ayarlar dişliden açılır).
 * Kayıt `features` (virgülle, iOS ile aynı). Kayıt yoksa: önceki sürümü kullananlarda hepsi açık (göç), yeni kurulumda boş.
 */
object Features {
    const val KEY = "features"
    /** Alt çubuktaki özellikler (en çok 3, sırayla; 2. analiz #194; iOS ile aynı) */
    const val BAR_KEY = "features.bar"
    /** 25 Aralık 2026'dan beri 4 (patronun isteği: Saat · Hava · Takvim · Vakitler · Ekle · Tümü) */
    const val BAR_MAX = 4
    val OPTIONAL = listOf(Tab.WEATHER, Tab.CALENDAR, Tab.WORLD, Tab.SEASONS, Tab.PRAYER, Tab.TOOLS)
    /** Alt çubuğa girebilen özellikler (Araçlar her zaman "Tümü"nde) */
    /** 28 Aralık 2026 (patronun isteği): Mevsimler kalktı; Dünya Hava ve Takvim gibi seçmeli */
    val BAR_OPTIONS = listOf(Tab.WEATHER, Tab.CALENDAR, Tab.WORLD, Tab.PRAYER)
    /** Birden çok özellik aynı anda açılınca (ilk kurulum, göç) çubuğa giriş sırası */
    private val BAR_DEFAULT = listOf(Tab.PRAYER, Tab.WEATHER, Tab.CALENDAR, Tab.WORLD)

    var enabled by mutableStateOf(emptySet<Tab>())
        private set
    var bar by mutableStateOf(emptyList<Tab>())
        private set
    /** Alt çubuktaki araç kısayolları (24 Aralık 2026, patronun isteği; "Ekle" menüsünden): Tümü'deki aracın yolu, sekmelerden
     *  sonra durur; sekmelerle birlikte en çok [BAR_MAX]. Kayıt `features.barTools` (virgülle, iOS ile aynı) */
    const val TOOLS_KEY = "features.barTools"
    /** Çubuğa eklenebilen araçlar: uyku ve tebrik/kutlama kartları (Vakitler gösterilmeyen dillerde dini olmayan kutlama kartları) */
    /** 28 Aralık 2026 (patronun isteği): uyku ve tebrik kartları çubuktan kalktı; eski kayıt okunmaz */
    val TOOL_OPTIONS = emptyList<String>()
    var barTools by mutableStateOf(emptyList<String>())
        private set
    /** Çubukta boş yer */
    val barRoom: Int get() = BAR_MAX - bar.size - barTools.size

    /** "weather", "calendar"… (iOS'taki AppTab.key) */
    fun id(t: Tab) = t.key.removePrefix("tab.")

    fun parse(raw: String): Set<Tab> = raw.split(",").mapNotNull { k -> OPTIONAL.firstOrNull { id(it) == k } }.toSet()

    fun parseBar(raw: String): List<Tab> = raw.split(",").mapNotNull { k -> BAR_OPTIONS.firstOrNull { id(it) == k } }.distinct().take(BAR_MAX)

    /** Prefs.init'in başında, başka bir şey yazılmadan: dosyada anahtar varsa uygulama daha önce kullanılmıştır */
    fun load(sp: SharedPreferences) {
        var fresh = false
        if (!sp.contains(KEY)) {
            val existing = sp.all.isNotEmpty()
            fresh = !existing
            sp.edit().putString(KEY, if (existing) OPTIONAL.joinToString(",") { id(it) } else "").apply()
        }
        enabled = parse(sp.getString(KEY, "")!!)
        // Göç (Seçenek B): çubuk kaydı yoksa açık özelliklerden varsayılan sırayla en çok 3
        if (!sp.contains(BAR_KEY)) {
            val b = BAR_DEFAULT.filter { it in enabled }.take(BAR_MAX)
            sp.edit().putString(BAR_KEY, b.joinToString(",") { id(it) }).apply()
        }
        bar = parseBar(sp.getString(BAR_KEY, "")!!).filter { isOn(it) }
        sp.edit().putString(BAR_KEY, bar.joinToString(",") { id(it) }).remove(TOOLS_KEY).apply()
        barTools = emptyList()
        // 28 Aralık 2026 (patronun isteği): Dünya çubukta yer varsa bir kez eklenir; sonra öbürleri gibi çıkarılabilir
        if (!sp.getBoolean("features.bar.v3", false)) {
            sp.edit().putBoolean("features.bar.v3", true).apply()
            if (Tab.WORLD !in bar && bar.size < BAR_MAX) {
                bar = bar + Tab.WORLD
                sp.edit().putString(BAR_KEY, bar.joinToString(",") { id(it) }).apply()
            }
        }
        // Çubuk 4 yere çıkınca (25 Aralık 2026) Vakitler açıksa ve çubukta değilse bir kez eklenir
        if (!sp.getBoolean("features.bar.v2", false)) {
            sp.edit().putBoolean("features.bar.v2", true).apply()
            if (!fresh && Tab.PRAYER in enabled && Tab.PRAYER !in bar && bar.size + barTools.size < BAR_MAX) {
                bar = bar + Tab.PRAYER
                sp.edit().putString(BAR_KEY, bar.joinToString(",") { id(it) }).apply()
            }
        }
        // Yeni kurulum: ilk açılışta kurulum sihirbazı (Onboarding; 2. analiz #4) ve "Gün ışığı" atmosferi (doğal tasarım
        // madde 7; önceki kullanıcının seçimi korunur)
        if (fresh && !sp.contains(Atmosphere.KEY)) sp.edit().putString(Atmosphere.KEY, Atmosphere.DAYLIGHT).apply()
        Onboarding.load(fresh)
    }

    /** Özellikler ekranı 25 Aralık 2026'da kalktı (patronun kararı, soru 124): Vakitler dışındaki özellikler hep açık;
     *  Vakitler ilk kurulumda ya da alt çubuktaki "Ekle" menüsünden açılır */
    fun isOn(t: Tab) = t != Tab.PRAYER || t in enabled

    fun set(t: Tab, on: Boolean) = save(if (on) enabled + t else enabled - t)

    /** Açık özellikleri yazar; yeni açılan özellik çubukta yer varsa kendiliğinden girer, kapanan çıkar */
    fun save(v: Set<Tab>) {
        val added = v - enabled
        enabled = v
        Prefs.store.edit().putString(KEY, OPTIONAL.filter { it in v }.joinToString(",") { id(it) }).apply()
        // Yalnız Vakitler kapanabilir (öbürleri hep açık)
        var b = bar.filter { it != Tab.PRAYER || Tab.PRAYER in v }
        for (t in BAR_DEFAULT) if (t in added && t !in b && b.size + barTools.size < BAR_MAX) b = b + t
        saveBar(b)
    }

    fun saveBar(list: List<Tab>) {
        bar = list.filter { it in BAR_OPTIONS }.distinct().take(BAR_MAX - barTools.size)
        Prefs.store.edit().putString(BAR_KEY, bar.joinToString(",") { id(it) }).apply()
    }

    /** "Alt çubukta" işareti; çubuk doluysa false döner */
    fun toggleBar(t: Tab): Boolean {
        if (t in bar) { saveBar(bar - t); return true }
        if (barRoom <= 0 || t !in BAR_OPTIONS || !isOn(t)) return false
        saveBar(bar + t)
        return true
    }

    /** Araç kısayolunu çubuğa ekler ya da çıkarır */
    fun saveBarTools(list: List<String>) {
        barTools = list.filter { it in TOOL_OPTIONS }.distinct().take(BAR_MAX - bar.size)
        Prefs.store.edit().putString(TOOLS_KEY, barTools.joinToString(",")).apply()
    }
    fun addBarTool(route: String): Boolean {
        if (route in barTools || barRoom <= 0) return false
        saveBarTools(barTools + route)
        return true
    }
    fun removeBarTool(route: String) = saveBarTools(barTools - route)

    fun moveBar(t: Tab, delta: Int) {
        val i = bar.indexOf(t)
        val j = i + delta
        if (i < 0 || j !in bar.indices) return
        val m = bar.toMutableList()
        m[i] = m[j].also { m[j] = m[i] }
        saveBar(m)
    }

    /**
     * Alt çubuk (Seçenek B, 2. analiz #194): Saat her zaman ilk, "Tümü" (Tab.TOOLS) her zaman son, aradakiler kullanıcının
     * seçtiği en çok 3 özellik. Hiçbir özellik açık değilse çubuk yok. Çubukta olmayan bir özellik bildirimden, widget'tan ya da
     * Tümü'nden açılırsa çubuk değişmez; sayfa üstte geri düğmesiyle açılır (2. analiz #203).
     */
    fun barTabs(): List<Tab> =
        // Tümü her zaman çubukta (4 Kasım 2026: Ayarlar saat ekranındaki dişliden Tümü'ye taşındı)
        if (enabled.isEmpty()) listOf(Tab.CLOCK, Tab.TOOLS)
        else listOf(Tab.CLOCK) + bar.filter { isOn(it) }.take(BAR_MAX) + Tab.TOOLS

    /** Çubuktaki ad: Araçlar sekmesi "Tümü" olarak görünür */
    /** 28 Aralık 2026 (patronun isteği): "Tümü" sekmesinin adı "Ayarlar" (içinde yalnız ayarlar kaldı) */
    fun label(t: Tab) = if (t == Tab.TOOLS) L("settings.title") else L(t.key)
}

/** Ayarlar › Alt çubuk (25 Aralık 2026, patronun isteği: "ayarlardan bu butonu değiştirebileceğim yeri kolayca bulamadım"):
 *  önizleme, çubuktakiler (sıra ve Kaldır), eklenebilecekler (alt çubuktaki "Ekle" menüsüyle aynı seçenekler). iOS ile aynı. */
@Composable
fun FeaturesScreen() {
    val room = Features.barRoom
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppCard {
            BarPreview()
            for ((i, t) in Features.bar.withIndex()) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = Theme.c.border.copy(alpha = 0.5f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DuoChip(LineIconMap.tab(t), LineIconMap.tabColor(t))
                    Spacer(Modifier.width(12.dp))
                    Text(L(if (t == Tab.WORLD) "world.h1" else t.key), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                    IconButton(onClick = { Features.moveBar(t, -1) }, enabled = i > 0) {
                        Icon(Icons.Filled.KeyboardArrowUp, L("features.moveUp"), tint = if (i > 0) Theme.c.accent else Theme.c.border)
                    }
                    IconButton(onClick = { Features.moveBar(t, 1) }, enabled = i < Features.bar.size - 1) {
                        Icon(Icons.Filled.KeyboardArrowDown, L("features.moveDown"), tint = if (i < Features.bar.size - 1) Theme.c.accent else Theme.c.border)
                    }
                    BarRemoveButton { Features.toggleBar(t) }
                }
            }
            for (r in Features.barTools) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = Theme.c.border.copy(alpha = 0.5f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DuoChip(barToolIconOf(r), if (r == "sleep") Theme.c.dusk else Theme.c.terra)
                    Spacer(Modifier.width(12.dp))
                    Text(barToolLabelOf(r), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
                    BarRemoveButton { Features.removeBarTool(r) }
                }
            }
        }
        Text(L("bar.hint"), color = Theme.c.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
        Text(L("bar.addTitle"), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 4.dp))
        val tabs = listOf(Tab.WEATHER, Tab.CALENDAR, Tab.PRAYER, Tab.WORLD).filter { it !in Features.bar }
        val tools = emptyList<String>()
        AppCard(padding = 4) {
            for ((i, t) in tabs.withIndex()) {
                if (i > 0) HorizontalDivider(Modifier.padding(start = 58.dp), color = Theme.c.border.copy(alpha = 0.5f))
                BarAddRow(LineIconMap.tab(t), LineIconMap.tabColor(t), L(if (t == Tab.WORLD) "world.h1" else t.key), room > 0) {
                    if (Features.isOn(t)) Features.toggleBar(t) else Features.set(t, true)
                }
            }
            for (r in tools) {
                if (tabs.isNotEmpty() || r != tools.first()) HorizontalDivider(Modifier.padding(start = 58.dp), color = Theme.c.border.copy(alpha = 0.5f))
                BarAddRow(barToolIconOf(r), if (r == "sleep") Theme.c.dusk else Theme.c.terra, barToolLabelOf(r), room > 0) { Features.addBarTool(r) }
            }
        }
        if (room <= 0) Text(L("features.barFull"), color = Theme.c.err, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

fun barToolLabelOf(r: String) = L(when (r) { "sleep" -> "sleep.title"; "greet" -> "greet.title"; else -> "greet.titleN" })
fun barToolIconOf(r: String) = when (r) { "sleep" -> "bed"; "greet" -> "love_letter"; else -> "party" }

@Composable
private fun BarRemoveButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.Filled.RemoveCircle, L("bar.remove"), tint = Theme.c.err) }
}

@Composable
private fun BarAddRow(icon: String, color: Color, title: String, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClickLabel = L("bar.addTitle")) { onClick() }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        DuoChip(icon, color)
        Spacer(Modifier.width(14.dp))
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
        Icon(Icons.Filled.AddCircle, null, tint = if (enabled) Theme.c.accent else Theme.c.border)
    }
}

/** Canlı alt çubuk önizlemesi (Özellikler ve ilk kurulum; yalnız Saat açıksa tek simge) */
@Composable
fun BarPreview(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for ((i, t) in Features.barTabs().withIndex()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                // İki tonlu simge (alt çubuktaki gibi; ilk sekme seçili görünür)
                DuoIcon(LineIconMap.tab(t), 24.dp, if (i == 0) Theme.c.accent else Theme.c.muted)
                Text(Features.label(t), color = Theme.c.text, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}
