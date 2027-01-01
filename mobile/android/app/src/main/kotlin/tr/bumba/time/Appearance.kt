package tr.bumba.time

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.time.ZonedDateTime

/** Saat yazı tipi (30 Ekim 2026, rakip analizi #26; iOS'taki ClockFont): dijital ve çevirmeli saat rakamları, `clockFont` */
enum class ClockFont(val id: String, val family: FontFamily, val weight: FontWeight) {
    ROUNDED("rounded", FontFamily.Default, FontWeight.Bold),
    STANDARD("standard", FontFamily.SansSerif, FontWeight.Medium),
    SERIF("serif", FontFamily.Serif, FontWeight.Bold),
    MONO("mono", FontFamily.Monospace, FontWeight.Bold),
    LIGHT("light", FontFamily.SansSerif, FontWeight.Thin);

    val title: String get() = L("look.font.$id")

    companion object {
        val current: ClockFont get() = entries.firstOrNull { it.id == Prefs.clockFont } ?: ROUNDED
    }
}

/** Tam ekran arka plan fotoğrafı: yalnız telefonda (uygulama dosyaları), en uzun kenar 1600 px JPEG */
object FullscreenPhoto {
    private const val NAME = "fs-photo.jpg"

    fun image(c: Context): ImageBitmap? = PhotoFile.image(c, NAME, Prefs.fsPhoto)

    fun save(c: Context, uri: Uri): Boolean =
        PhotoFile.save(c, uri, NAME, 1600).also { if (it) Prefs.saveFsPhoto(System.currentTimeMillis()) }

    fun remove(c: Context) {
        PhotoFile.remove(c, NAME)
        Prefs.saveFsPhoto(0)
    }
}

/**
 * Tam ekran saat ekleri (rakip analizi #22, #24, #25; iOS'takiyle aynı anahtarlar): saatin altındaki kişisel metin
 * (`fs.text`), saat boyutu (`fs.scale`, iki parmakla da), karartma (`fs.dim`, ekranın kenarında yukarı-aşağı kaydırma),
 * yön kilidi (`fs.lock`) ve fotoğraf slaytı (ana fotoğrafa ek en çok 10 fotoğraf `fs-slide-<i>.jpg`, `fsSlideEvery` sn).
 */
object FsLook {
    const val MAX_SLIDES = 10
    val INTERVALS = listOf(10, 30, 60, 300)
    var text by mutableStateOf(""); private set
    var scale by mutableFloatStateOf(1f); private set
    var dim by mutableFloatStateOf(0f); private set
    var lock by mutableStateOf(false); private set
    var slides by mutableIntStateOf(0); private set
    var slideVersion by mutableLongStateOf(0L); private set
    var slideEvery by mutableIntStateOf(30); private set
    /** Fotoğraf slaytı açık mı (29 Aralık 2026, patronun isteği: Düzenle'de anahtar; açılınca fotoğraf seçimi görünür) */
    var slidesOn by mutableStateOf(false); private set

    fun load() {
        val s = Prefs.store
        // Saatin altındaki metin 29 Aralık 2026'da kalktı (patronun isteği)
        text = ""
        // Saat boyutu 29 Aralık 2026'da kalktı (patronun isteği): hep %100
        scale = 1f
        dim = s.getFloat("fs.dim", 0f)
        lock = s.getBoolean("fs.lock", false)
        slides = s.getInt("fsSlides", 0)
        slideVersion = s.getLong("fsSlideV", 0L)
        slideEvery = s.getInt("fsSlideEvery", 30)
        slidesOn = s.getBoolean("fs.slides.on", false)
    }

    fun saveSlidesOn(v: Boolean) { slidesOn = v; Prefs.store.edit().putBoolean("fs.slides.on", v).apply() }

    fun saveText(v: String) { text = v.take(60); Prefs.store.edit().putString("fs.text", text).apply() }
    fun saveScale(v: Float) { scale = v.coerceIn(0.5f, 1.3f); Prefs.store.edit().putFloat("fs.scale", scale).apply() }
    fun saveDim(v: Float) { dim = v.coerceIn(0f, 1f); Prefs.store.edit().putFloat("fs.dim", dim).apply() }
    fun saveLock(v: Boolean) { lock = v; Prefs.store.edit().putBoolean("fs.lock", v).apply() }
    fun saveEvery(v: Int) { slideEvery = v; Prefs.store.edit().putInt("fsSlideEvery", v).apply() }

    private fun slideName(i: Int) = "fs-slide-$i.jpg"

    fun addSlides(c: Context, uris: List<Uri>): Int {
        var n = slides
        var added = 0
        for (u in uris) {
            if (n + (if (Prefs.fsPhoto > 0) 1 else 0) >= MAX_SLIDES) break
            if (PhotoFile.save(c, u, slideName(n), 1600)) { n++; added++ }
        }
        slides = n
        slideVersion = System.currentTimeMillis()
        Prefs.store.edit().putInt("fsSlides", n).putLong("fsSlideV", slideVersion).apply()
        return added
    }

    fun clearSlides(c: Context) {
        for (i in 0 until MAX_SLIDES) PhotoFile.remove(c, slideName(i))
        slides = 0
        slideVersion = System.currentTimeMillis()
        Prefs.store.edit().putInt("fsSlides", 0).putLong("fsSlideV", slideVersion).apply()
    }

    val hasAny: Boolean get() = Prefs.fsPhoto > 0 || slides > 0
    /** Saatin altında fotoğraf gösterilir mi (anahtar açık ve en az bir fotoğraf var) */
    val showing: Boolean get() = hasAny
    val count: Int get() = (if (Prefs.fsPhoto > 0) 1 else 0) + slides

    private fun list(): List<Pair<String, Long>> = buildList {
        if (Prefs.fsPhoto > 0) add("fs-photo.jpg" to Prefs.fsPhoto)
        for (i in 0 until slides) add(slideName(i) to slideVersion)
    }

    /** Bütün fotoğraflar sırayla (sayfadaki küçük görüntüler) */
    fun images(c: Context): List<ImageBitmap> = list().mapNotNull { (n, v) -> PhotoFile.image(c, n, v) }

    /** Sıradaki fotoğrafı kaldırır (ana fotoğraf ya da slayt; sonrakiler bir öne kayar) */
    fun removeAt(c: Context, index: Int) {
        var i = index
        if (Prefs.fsPhoto > 0) {
            if (i == 0) { FullscreenPhoto.remove(c); return }
            i--
        }
        if (i !in 0 until slides) return
        val dir = c.filesDir
        File(dir, slideName(i)).delete()
        for (k in i + 1 until slides) File(dir, slideName(k)).renameTo(File(dir, slideName(k - 1)))
        slides--
        slideVersion = System.currentTimeMillis()
        Prefs.store.edit().putInt("fsSlides", slides).putLong("fsSlideV", slideVersion).apply()
    }

    /** O anda gösterilecek fotoğraf (ana fotoğraf + slaytlar sırayla) */
    fun image(c: Context, nowMs: Long): ImageBitmap? {
        val list = list()
        if (list.isEmpty()) return null
        val i = ((nowMs / 1000 / maxOf(5, slideEvery)) % list.size).toInt()
        return PhotoFile.image(c, list[i].first, list[i].second)
    }
}

/**
 * Telefonda saklanan küçültülmüş fotoğraflar (tam ekran saat, geri sayımlar): uygulama dosyalarında JPEG. Okunan görüntü
 * sürüm numarasıyla bellekte tutulur (her saniye yenilenen ekranlar dosyayı yeniden okumasın).
 */
object PhotoFile {
    private val cache = HashMap<String, Pair<Long, ImageBitmap>>()

    private fun file(c: Context, name: String) = File(c.filesDir, name)

    fun image(c: Context, name: String, version: Long): ImageBitmap? {
        if (version == 0L) return null
        cache[name]?.let { if (it.first == version) return it.second }
        val bmp = BitmapFactory.decodeFile(file(c, name).path) ?: return null
        return bmp.asImageBitmap().also { cache[name] = version to it }
    }

    /** En uzun kenarı `maxSide` piksele küçültüp JPEG olarak yazar */
    fun save(c: Context, uri: Uri, name: String, maxSide: Int): Boolean = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp = c.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        file(c, name).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        cache.remove(name)
        true
    }.getOrDefault(false)

    fun remove(c: Context, name: String) {
        file(c, name).delete()
        cache.remove(name)
    }
}

/** Fotoğraf arka planı (koyulaştırılmış) */
@Composable
fun PhotoBackground(img: ImageBitmap, modifier: Modifier = Modifier) {
    Box(modifier) {
        Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
    }
}

/** Ayarlar › Saat görünümü (29 Aralık 2026, patronun isteği): tip ve 24/12, tipine göre ayarlar, yatayda saatin yanı, arka plan, fotoğraf slaytı, yüzen saat */
@Composable
fun AppearanceScreen(onRoute: (String) -> Unit = {}) {
    // İzinler sayfaya ilk girişte (24 Aralık 2026, patronun kararı, soru 114)
    PageGate("look", listOf("overlay"))
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Saat tipi (28 Aralık 2026, patronun kararı, soru 19): üç tip ve 24/12
        AppCard {
            SectionTitle(L("clock.type"))
            val style = ClockModel.style
            ClockModelView(style, now, AppPlace.current(), Modifier.fillMaxWidth().height(200.dp))
            SoftSegmentedRow(Modifier.fillMaxWidth()) {
                for (m in ClockModel.STYLES) SoftSegment(m == style, { Prefs.saveClockModel(m.ordinal) }) { Text(m.title, maxLines = 1) }
            }
            // 12/24 analog saatte anlamsız (31 Aralık 2026, patronun uyarısı)
            if (style != ClockModel.CLASSIC) SoftSegmentedRow(Modifier.fillMaxWidth()) {
                SoftSegment(!Prefs.h12, { Prefs.saveH12(false) }) { Text(L("client.format24")) }
                SoftSegment(Prefs.h12, { Prefs.saveH12(true) }) { Text(L("client.format12")) }
            }
            // Saniye aç/kapa (her üç tipte; analog ve dijital birlikte)
            val sec = if (style == ClockModel.CLASSIC) Prefs.secA else Prefs.secD
            val setSec = { v: Boolean -> Prefs.saveSecA(v); Prefs.saveSecD(v) }
            Row(Modifier.fillMaxWidth().clickable { setSec(!sec) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(L("look.seconds"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                SoftSwitch(sec, { setSec(it) }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
            }
        }
        // Tipine göre ayarlar (29 Aralık 2026, patronun isteği): analogda kadranlar, dijitalde yazı tipi, çevirmelide kart
        // ayarları; widget galerisi ve kilit ekranındaki hava saat ekranının "Daha fazla" penceresinde
        // Kadranlar doğrudan sayfada (31 Aralık 2026, patronun isteği: düğme arkasına saklanmasın)
        if (ClockModel.style == ClockModel.CLASSIC) AppCard {
            SectionTitle(L("dial.title"))
            DialInlineGrid(now)
        }
        if (ClockModel.style == ClockModel.DIGITAL) AppCard {
            SectionTitle(L("look.font"))
            val f = ClockFont.current
            Ltr {
                Text(Fmt.bare(now.atZone(java.time.ZoneId.systemDefault()), true), Modifier.fillMaxWidth(), color = Theme.c.ink,
                    fontSize = 52.sp, fontFamily = f.family, fontWeight = f.weight, style = Tnum, maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            for (c in ClockFont.entries) {
                Row(Modifier.fillMaxWidth().clickable { Prefs.saveClockFont(c.id) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(c == f, { Prefs.saveClockFont(c.id) }, colors = RadioButtonDefaults.colors(selectedColor = Theme.c.accent))
                    Text(c.title, color = Theme.c.text, fontSize = 16.sp, fontFamily = c.family, fontWeight = c.weight)
                }
            }
        }
        // Çevirmeli saat (2. analiz #20): iki rakam tek kart, köşede küçük saniye, kart çizgisi, kart rengi
        if (ClockModel.style == ClockModel.FLIP) AppCard {
            SectionTitle(L("stage.models.flip"))
            var pair by remember { mutableStateOf(FlipLook.pair) }
            var small by remember { mutableStateOf(FlipLook.smallSec) }
            var hinge by remember { mutableStateOf(FlipLook.hinge) }
            var card by remember { mutableStateOf(FlipLook.card) }
            LookSwitch(L("flip.pair"), pair) { pair = it; Prefs.store.edit().putBoolean(FlipLook.PAIR_KEY, it).apply() }
            LookSwitch(L("flip.smallSec"), small) { small = it; Prefs.store.edit().putBoolean(FlipLook.SMALL_SEC_KEY, it).apply() }
            LookSwitch(L("flip.hinge"), hinge) { hinge = it; Prefs.store.edit().putBoolean(FlipLook.HINGE_KEY, it).apply() }
            Text(L("flip.card"), color = Theme.c.muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (id in FlipLook.CARDS.keys) {
                    val (bgc, _) = FlipLook.colors(id, Theme.c)
                    Swatch(card == id, bgc, if (id == "theme") L("wall.none") else L("color.$id")) {
                        card = id; Prefs.store.edit().putString(FlipLook.CARD_KEY, id).apply()
                    }
                }
            }
        }
    }
}

/** Yatayda saatin yanında (2. analiz #169); 29 Aralık 2026'dan beri Düzenle sayfasında, açıklamasız */
@Composable
fun FsDuoCard() {
        AppCard {
            val duo = FsDuo.current
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (id in FsDuo.ALL) {
                    val on = id == duo
                    Text(L("fs.duo.$id"),
                        Modifier.background(if (on) Theme.c.accent else Theme.c.surface2, RoundedCornerShape(50)).clickable { FsDuo.save(id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (on) androidx.compose.ui.graphics.Color.White else Theme.c.text, fontSize = 14.sp)
                }
            }
        }
}

/** Fotoğraf slaytı (29 Aralık 2026, patronun isteği): Düzenle'deki anahtar açılınca görünür; en çok 10 fotoğraf, tek tek
 *  kaldırılır, dönme süresini kişi seçer */
@Composable
fun PhotoSlidesContent() {
    val context = LocalContext.current
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(FsLook.MAX_SLIDES)) { uris ->
        if (uris.isNotEmpty()) FsLook.addSlides(context, uris)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppCard {
            val all = FsLook.images(context)
            for (row in all.withIndex().chunked(3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((i, img) in row) Box(Modifier.weight(1f).height(110.dp).clip(RoundedCornerShape(10.dp))) {
                        Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(30.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClickLabel = L("look.photo.remove")) { FsLook.removeAt(context, i) }, contentAlignment = Alignment.Center) {
                            Text("×", color = Color.White, fontSize = 18.sp)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (FsLook.count < FsLook.MAX_SLIDES) TextButton(onClick = {
                pickMany.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(L("look.slideAdd"), color = Theme.c.accent, fontSize = 16.sp) }
        }
        if (FsLook.count > 1) AppCard {
            SectionTitle(L("look.slideEvery"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in FsLook.INTERVALS) {
                    val on = s == FsLook.slideEvery
                    Box(Modifier.background(if (on) Theme.c.accent else Theme.c.surface2, RoundedCornerShape(50))
                        .clickable { FsLook.saveEvery(s) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(if (s < 60) "$s ${L("common.secondsShort")}" else "${s / 60} ${L("client.minuteShort")}",
                            color = if (on) Theme.c.onAccent else Theme.c.text, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/** Renk seçimi dairesi (seçiliyse kalın kenar) */
@Composable
private fun Swatch(selected: Boolean, color: androidx.compose.ui.graphics.Color, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).border(if (selected) 3.dp else 1.dp, if (selected) Theme.c.text else Theme.c.border, CircleShape).padding(5.dp)
            .background(color, CircleShape).clickable(onClickLabel = label, onClick = onClick),
    )
}

@Composable
private fun LookSwitch(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        SoftSwitch(on, onChange, colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Theme.c.accent))
    }
}

/** Bildirim alanında ve kilit ekranında hava (4 Kasım 2026; iOS'taki Dynamic Island karşılığı). 27 Aralık 2026'dan beri
 *  varsayılan açık (hava sayfasına ilk girişte açılır); 29 Aralık 2026'dan beri anahtarı Hava sayfasının "Daha fazla"
 *  penceresinde, açıklamasız (patronun isteği) */
@Composable
fun LiveWeatherSwitch() {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        var on by remember { mutableStateOf(Prefs.store.getBoolean(LiveNotifications.WEATHER_KEY, false)) }
        var ask by remember { mutableStateOf(false) }
        LiveSwitchRow("cloud", L("live.weather.control"), on) {
            // Kilit ekranında tek gösterim: sıradaki vakit açıksa önce sorulur (1 Ocak 2027, patronun isteği)
            if (it && Prefs.store.getBoolean(LiveNotifications.PRAYER_KEY, false)) ask = true
            else { on = it; LiveNotifications.setWeather(ctx, it) }
        }
        if (ask) LiveOneDialog(toPrayer = false, onCancel = { ask = false }) {
            ask = false; on = true; LiveNotifications.setWeather(ctx, true)
        }
        // Durum çubuğu (iPhone'da Dinamik Ada; 29 Aralık 2026, patronun isteği)
        LiveSwitchRow("cloud", L("live.weather.bar"), LiveNotifications.bar(LiveNotifications.WEATHER_BAR, LiveNotifications.WEATHER_KEY)) {
            LiveNotifications.setWeather(ctx, it, LiveNotifications.WEATHER_BAR)
        }
    }
}

/** Bildirim alanında ve kilit ekranında canlı saat (29 Aralık 2026, patronun isteği; saat ekranının "Daha fazla" penceresinde) */
@Composable
fun LiveClockSwitch() {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LiveSwitchRow("clock", L("live.clock.control"), Prefs.store.getBoolean(LiveNotifications.CLOCK_KEY, false)) {
            LiveNotifications.setClock(ctx, it)
        }
        LiveSwitchRow("clock", L("live.clock.bar"), LiveNotifications.bar(LiveNotifications.CLOCK_BAR, LiveNotifications.CLOCK_KEY)) {
            LiveNotifications.setClock(ctx, it, LiveNotifications.CLOCK_BAR)
        }
    }
}

@Composable
private fun LiveSwitchRow(icon: String, title: String, initial: Boolean, onChange: (Boolean) -> Unit) {
    var on by remember { mutableStateOf(initial) }
    // Kutu kenarlıklı (anahtarın kapalı izi zeminle karışmasın)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, Theme.c.border, RoundedCornerShape(16.dp))
        .clickable { on = !on; onChange(on) }
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        DuoIcon(icon, 24.dp, Theme.c.accent)
        Spacer(Modifier.width(12.dp))
        Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
        SoftSwitch(on, { on = it; onChange(it) })
    }
}

/** Kilit ekranında aynı anda yalnız biri (hava ya da sıradaki vakit): öbürü açıkken sorulur, "Değiştir" öbürünü kapatır
 *  (1 Ocak 2027, patronun isteği; iOS'ta liveOneAlert) */
@Composable
fun LiveOneDialog(toPrayer: Boolean, onCancel: () -> Unit, onSwitch: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(L("live.one.title")) },
        text = { Text(L(if (toPrayer) "live.one.toPrayer" else "live.one.toWeather")) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onSwitch) { Text(L("live.one.switch"), color = Theme.c.accent) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onCancel) { Text(L("common.cancel"), color = Theme.c.accent) } },
        containerColor = Theme.c.surface,
    )
}
