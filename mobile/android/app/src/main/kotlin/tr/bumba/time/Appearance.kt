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
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.Icons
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

    fun load() {
        val s = Prefs.store
        text = s.getString("fs.text", "")!!
        scale = s.getFloat("fs.scale", 1f)
        dim = s.getFloat("fs.dim", 0f)
        lock = s.getBoolean("fs.lock", false)
        slides = s.getInt("fsSlides", 0)
        slideVersion = s.getLong("fsSlideV", 0L)
        slideEvery = s.getInt("fsSlideEvery", 30)
    }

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
            if (n >= MAX_SLIDES) break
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

    /** O anda gösterilecek fotoğraf (ana fotoğraf + slaytlar sırayla) */
    fun image(c: Context, nowMs: Long): ImageBitmap? {
        val list = buildList {
            if (Prefs.fsPhoto > 0) add("fs-photo.jpg" to Prefs.fsPhoto)
            for (i in 0 until slides) add(slideName(i) to slideVersion)
        }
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

/** Ayarlar › Saat görünümü: yazı tipi (canlı örnek) ve tam ekran fotoğrafı */
@Composable
fun AppearanceScreen(onRoute: (String) -> Unit = {}) {
    // İzinler sayfaya ilk girişte (24 Aralık 2026, patronun kararı, soru 114)
    PageGate("look", listOf("overlay"))
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && FullscreenPhoto.save(context, uri)) Prefs.saveFsBg(FullscreenBackground.PHOTO.id)
    }
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(FsLook.MAX_SLIDES)) { uris ->
        if (uris.isNotEmpty() && FsLook.addSlides(context, uris) > 0) Prefs.saveFsBg(FullscreenBackground.PHOTO.id)
    }
    val now = rememberNow()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Kadran koleksiyonu (2. analiz #1)
        AppCard(padding = 4) {
            Row(Modifier.fillMaxWidth().clickable { onRoute("dials") }.padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, tint = Theme.c.accent)
                Spacer(Modifier.width(14.dp))
                Text(L("dial.title"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                Text(DialFace.current.title, color = Theme.c.muted, fontSize = 14.sp)
            }
            // Widget galerisi (2. analiz #166)
            Row(Modifier.fillMaxWidth().clickable { onRoute("widgets") }.padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Widgets, null, tint = Theme.c.accent)
                Spacer(Modifier.width(14.dp))
                Text(L("widgets.gallery"), Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                Text("›", color = Theme.c.muted, fontSize = 18.sp)
            }
        }
        AppCard {
            SectionTitle(L("look.font"))
            val f = ClockFont.current
            Ltr {
                Text(Fmt.time(now.atZone(java.time.ZoneId.systemDefault()), true), Modifier.fillMaxWidth(), color = Theme.c.ink,
                    fontSize = 52.sp, fontFamily = f.family, fontWeight = f.weight, style = Tnum, maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            for (c in ClockFont.entries) {
                Row(Modifier.fillMaxWidth().clickable { Prefs.saveClockFont(c.id) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(c == f, { Prefs.saveClockFont(c.id) }, colors = RadioButtonDefaults.colors(selectedColor = Theme.c.accent))
                    Text(c.title, color = Theme.c.text, fontSize = 16.sp, fontFamily = c.family, fontWeight = c.weight)
                }
            }
            // Rakam rengi ve dış hatlı rakamlar (2. analiz #24): dijital saatlerde
            Text(L("look.digitColor"), color = Theme.c.muted, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Swatch(ClockLook.digitColor == "theme", Theme.c.ink, L("wall.none")) { ClockLook.saveDigitColor("theme") }
                for ((id, rgb) in ClockLook.DIGIT_COLORS) Swatch(ClockLook.digitColor == id, androidx.compose.ui.graphics.Color(0xFF000000 or rgb), L("color.$id")) {
                    ClockLook.saveDigitColor(id)
                }
            }
            LookSwitch(L("look.outline"), ClockLook.outline) { ClockLook.saveOutline(it) }
        }
        // Dijital rakam görünümü (2. analiz #9): LED, LCD, nokta matris, silindir, dikey
        AppCard {
            SectionTitle(L("digital.style"))
            var style by remember { mutableStateOf(DigitalStyle.current) }
            val t = now.atZone(java.time.ZoneId.systemDefault())
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Ltr {
                    if (style == "vertical") VerticalDigits(Fmt.time(t).substringBefore(':'), "%02d".format(t.minute), "%02d".format(t.second), 150.dp, ClockLook.digitInk(Theme.c), ClockFont.current.family)
                    else if (style == "plain") Text(Fmt.time(t, true), color = ClockLook.digitInk(Theme.c), fontSize = 48.sp, style = Tnum)
                    else StyledDigits(Fmt.time(t, true).filter { it.isDigit() || it == ':' }, style, 64.dp, 320.dp, ClockLook.digitInk(Theme.c))
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (id in DigitalStyle.ALL) {
                    val on = id == style
                    Text(L("digital.style.$id"),
                        Modifier.background(if (on) Theme.c.accent else Theme.c.surface2, RoundedCornerShape(50)).clickable { style = id; DigitalStyle.save(id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (on) androidx.compose.ui.graphics.Color.White else Theme.c.text, fontSize = 14.sp)
                }
            }
            Text(L("digital.styleNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // Yatayda saatin yanında (2. analiz #169)
        AppCard {
            SectionTitle(L("fs.duo"))
            var duo by remember { mutableStateOf(FsDuo.current) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (id in FsDuo.ALL) {
                    val on = id == duo
                    Text(L("fs.duo.$id"),
                        Modifier.background(if (on) Theme.c.accent else Theme.c.surface2, RoundedCornerShape(50)).clickable { duo = id; FsDuo.save(id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        color = if (on) androidx.compose.ui.graphics.Color.White else Theme.c.text, fontSize = 14.sp)
                }
            }
            Text(L("fs.duoNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // Çevirmeli saat (2. analiz #20): iki rakam tek kart, köşede küçük saniye, kart çizgisi, kart rengi
        AppCard {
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
        AppCard {
            SectionTitle(L("look.photo"))
            // Canlı örnek: seçili arka plan ve saat
            val bg = FullscreenBackground.current
            val photo = if (bg == FullscreenBackground.PHOTO) FullscreenPhoto.image(context) else null
            val colors = if (photo != null || bg.animated) AccentPalette.find(Prefs.accent).colors(true) else Theme.c
            androidx.compose.runtime.CompositionLocalProvider(LocalColors provides colors) {
                Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).background(Theme.c.bg), contentAlignment = Alignment.Center) {
                    if (photo != null) PhotoBackground(photo, Modifier.fillMaxSize())
                    else if (bg.animated) AnimatedBackground(bg, Modifier.fillMaxSize())
                    Ltr {
                        Text(Fmt.time(now.atZone(java.time.ZoneId.systemDefault())), color = Theme.c.ink, fontSize = 44.sp,
                            fontFamily = ClockFont.current.family, fontWeight = ClockFont.current.weight, style = Tnum)
                    }
                }
            }
            for (b in FullscreenBackground.entries) {
                Row(Modifier.fillMaxWidth().clickable { Prefs.saveFsBg(b.id) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(b == bg, { Prefs.saveFsBg(b.id) }, colors = RadioButtonDefaults.colors(selectedColor = Theme.c.accent))
                    Text(b.title, color = Theme.c.text, fontSize = 15.sp)
                }
            }
            Row {
                TextButton(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(L("look.photo.pick"), color = Theme.c.accent)
                }
                if (Prefs.fsPhoto > 0) TextButton(onClick = {
                    FullscreenPhoto.remove(context)
                    if (bg == FullscreenBackground.PHOTO && FsLook.slides == 0) Prefs.saveFsBg(FullscreenBackground.PLAIN.id)
                }) {
                    Text(L("look.photo.remove"), color = Theme.c.err)
                }
            }
            Text(L("look.photo.note") + " " + L("look.bg.note") + " " + L("look.bg.weatherNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        FloatingClockCard()
        // Saniye: ibrenin hareketi, dijitalde küçük saniye, tık sesi (2. analiz #10, #21)
        AppCard {
            SectionTitle(L("look.seconds"))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnalogClock(now.atZone(java.time.ZoneId.systemDefault()), Modifier.height(120.dp))
            }
            for (m in ClockLook.MOTIONS) {
                Row(Modifier.fillMaxWidth().clickable { ClockLook.saveMotion(m) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(ClockLook.motion == m, { ClockLook.saveMotion(m) }, colors = RadioButtonDefaults.colors(selectedColor = Theme.c.accent))
                    Text(L("look.motion.$m"), color = Theme.c.text, fontSize = 15.sp)
                }
            }
            LookSwitch(L("look.secSmall"), ClockLook.secSmall) { ClockLook.saveSecSmall(it) }
            LookSwitch(L("look.tickSound"), ClockLook.tickSound) { ClockLook.saveTickSound(it) }
            Text(L("look.secondsNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // İkili saat dilimi (21. model) için ikinci şehir (2. analiz #12)
        AppCard {
            SectionTitle(L("dual.model"))
            var open by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { open = true }) {
                    Text(L("dual.city") + ": " + (ClockLook.dual()?.displayName ?: ""), color = Theme.c.accent)
                }
                androidx.compose.material3.DropdownMenu(open, { open = false }) {
                    for (c in City.all) androidx.compose.material3.DropdownMenuItem(text = { Text(c.displayName) }, onClick = {
                        ClockLook.saveDualCity(c.key); open = false
                    })
                }
            }
            Text(L("dual.note"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // Fotoğraf slaytı: ana fotoğrafa ek en çok 10 fotoğraf sırayla
        AppCard {
            SectionTitle(L("look.slideshow"))
            if (FsLook.slides < FsLook.MAX_SLIDES) TextButton(onClick = {
                pickMany.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(L("look.slideAdd"), color = Theme.c.accent) }
            if (FsLook.slides > 0) {
                Text(T("look.slideCount", FsLook.slides), color = Theme.c.muted, fontSize = 14.sp)
                Text(L("look.slideEvery"), color = Theme.c.text, fontSize = 14.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in FsLook.INTERVALS) {
                        val on = s == FsLook.slideEvery
                        Box(
                            Modifier.background(if (on) Theme.c.accent else Theme.c.surface2, RoundedCornerShape(50))
                                .clickable { FsLook.saveEvery(s) }.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) { Text(if (s < 60) "$s ${L("common.secondsShort")}" else "${s / 60} ${L("client.minuteShort")}", color = if (on) Theme.c.bg else Theme.c.text, fontSize = 14.sp) }
                    }
                }
                TextButton(onClick = {
                    FsLook.clearSlides(context)
                    if (FullscreenBackground.current == FullscreenBackground.PHOTO && Prefs.fsPhoto == 0L) Prefs.saveFsBg(FullscreenBackground.PLAIN.id)
                }) { Text(L("look.slideClear"), color = Theme.c.err) }
            }
            Text(L("look.slideNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // Saatin altındaki kişisel metin ve tam ekranda saat boyutu
        AppCard {
            SectionTitle(L("look.text"))
            androidx.compose.material3.OutlinedTextField(FsLook.text, { FsLook.saveText(it) }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text(L("look.textPlaceholder")) })
            LookSwitch(L("look.banner"), ClockLook.banner) { ClockLook.saveBanner(it) }
            Text(L("look.textNote") + " " + L("look.bannerNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        AppCard {
            SectionTitle(L("look.size"))
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Slider(FsLook.scale, { FsLook.saveScale(it) }, Modifier.weight(1f), valueRange = 0.5f..1.3f, steps = 15,
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Theme.c.accent, activeTrackColor = Theme.c.accent))
                Text(" " + Fmt.percent(Math.round(FsLook.scale * 100)), color = Theme.c.muted, style = Tnum)
            }
            Text(L("look.fsNote") + " " + L("fs.toolsNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // Hava neyse ekran öyle (2. analiz #193): saat ekranının zemini ve hava sekmesinin üst kartı
        AppCard {
            SectionTitle(L("look.weatherAnim"))
            var clockWx by remember { mutableStateOf(Prefs.store.getBoolean(WeatherScene.CLOCK_KEY, false)) }
            var tabWx by remember { mutableStateOf(Prefs.store.getBoolean(WeatherScene.TAB_KEY, true)) }
            LookSwitch(L("look.weatherClock"), clockWx) { clockWx = it; Prefs.store.edit().putBoolean(WeatherScene.CLOCK_KEY, it).apply() }
            LookSwitch(L("look.weatherTab"), tabWx) { tabWx = it; Prefs.store.edit().putBoolean(WeatherScene.TAB_KEY, it).apply() }
            Text(L("look.weatherAnimNote"), color = Theme.c.muted, fontSize = 12.sp)
        }
        // Gece / yatak başı modu (tam ekran saat)
        AppCard {
            SectionTitle(L("night.title"))
            val ctx = androidx.compose.ui.platform.LocalContext.current
            for (m in NightMode.choices(remember { hasLightSensor(ctx) })) {
                Row(Modifier.fillMaxWidth().clickable { Prefs.saveNightMode(m) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(Prefs.nightMode == m, { Prefs.saveNightMode(m) }, colors = RadioButtonDefaults.colors(selectedColor = Theme.c.accent))
                    Text(L("night.$m"), color = Theme.c.text, fontSize = 15.sp)
                }
            }
            // Belirli saatler (2. analiz #11): başlangıç ve bitiş, yarım saatlik adımlarla
            if (Prefs.nightMode == "schedule") {
                var from by remember { mutableStateOf(NightMode.from) }
                var to by remember { mutableStateOf(NightMode.to) }
                val halfHours = (0 until 48).map { it * 30 }
                fun hm(m: Int) = Fmt.time(java.time.LocalDate.now().atTime(m / 60, m % 60).atZone(java.time.ZoneId.systemDefault()))
                ChoiceRow(L("night.from"), hm(from), halfHours.map { it to hm(it) }) { from = it; Prefs.store.edit().putInt(NightMode.FROM_KEY, it).apply() }
                ChoiceRow(L("night.to"), hm(to), halfHours.map { it to hm(it) }) { to = it; Prefs.store.edit().putInt(NightMode.TO_KEY, it).apply() }
            }
            // Gece yazı rengi (2. analiz #189): 7 renk, siyah zemin üstünde kısık
            Text(L("night.color"), color = Theme.c.muted, fontSize = 13.sp)
            var nc by remember { mutableStateOf(NightMode.colorId) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((id, rgb) in NightMode.COLORS) Box(
                    Modifier.size(34.dp).border(if (id == nc) 3.dp else 0.dp, Theme.c.text, CircleShape).padding(4.dp)
                        .background(androidx.compose.ui.graphics.Color.Black, CircleShape).padding(5.dp)
                        .background(androidx.compose.ui.graphics.Color(0xFF000000 or rgb), CircleShape)
                        .clickable(onClickLabel = L("color.$id")) { nc = id; Prefs.store.edit().putString(NightMode.COLOR_KEY, id).apply() },
                )
            }
            Text(L("night.note"), color = Theme.c.muted, fontSize = 12.sp)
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
