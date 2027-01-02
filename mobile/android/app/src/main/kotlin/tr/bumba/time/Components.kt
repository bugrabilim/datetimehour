package tr.bumba.time

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/*
 * Ortak görünüm parçaları (2. analiz #96, #98, #99; 3 Kasım 2026). iOS'taki Components.swift ile aynı ölçüler.
 */

/**
 * Boş durum (#96): 64 dp çizgi simge (ana renk %60), 17 sp başlık, soluk açıklama ve hap biçimli eylem düğmesi.
 * Başlık ya da eylem verilmezse o satır çizilmez.
 */
@Composable
fun EmptyState(
    icon: ImageVector, title: String?, text: String?, modifier: Modifier = Modifier,
    action: String? = null, onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Küçük resim (doğal tasarım madde 18): çakıl taşı zemin, çizgi simge, köşede küçük güneş
        Box(Modifier.size(104.dp)) {
            Box(Modifier.align(Alignment.Center).size(88.dp).clip(PebbleShape).background(Theme.c.accentSoft))
            Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 6.dp).size(18.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(Theme.c.gold.copy(alpha = 0.55f)))
            Box(Modifier.align(Alignment.Center)) {
                // Boş durumlar 3D kalır (DUOTONE.md); 3D görseli yoksa Material simgesi
                val line = LineIconMap.of3D(icon.name)
                if (line != null) LineIcon(line, 48.dp, c1 = Theme.c.accent, c2 = Theme.c.sage)
                else Icon(icon, null, tint = Theme.c.accent, modifier = Modifier.size(44.dp))
            }
        }
        if (!title.isNullOrBlank()) Text(title, color = Theme.c.text, fontSize = 18.sp, fontFamily = AppFonts.heading,
            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        if (!text.isNullOrBlank()) Text(text, color = Theme.c.muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        if (action != null && onAction != null) {
            Spacer(Modifier.size(4.dp))
            Text(
                action,
                Modifier.clip(RoundedCornerShape(50)).background(Theme.c.accent).clickable(onClick = onAction)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                color = Theme.c.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            )
        }
    }
}

/**
 * Liste satırlarındaki renkli simge (#99): 8 Kasım 2026'dan beri iki tonlu simge dairede ([DuoChip]; satır 32/19, kare
 * 42/25). Ad [line] ile açıkça verilir; verilmezse Material simgesinden eşlenir ([LineIconMap.of]), o da yoksa Material
 * simgesi aynı dairede çizilir.
 */
@Composable
fun IconBox(
    icon: ImageVector, tint: Color = Theme.c.accent, modifier: Modifier = Modifier, line: String? = null,
    box: androidx.compose.ui.unit.Dp = 32.dp, glyph: androidx.compose.ui.unit.Dp = 19.dp,
) {
    val name = line ?: LineIconMap.of(icon.name)
    if (name != null) { DuoChip(name, tint, modifier, box, glyph); return }
    Box(
        modifier.size(box).clip(androidx.compose.foundation.shape.CircleShape)
            .background(tint.copy(alpha = if (Theme.c.dark) 0.22f else 0.14f).compositeOver(Theme.c.surface)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(glyph)) }
}

/**
 * Metin ve önünde küçük iki tonlu simge (8 Kasım 2026; metnin içindeki süs emojisinin yerine, sahibin "çok emoji"
 * şikâyeti). Simge yazının renginde (ya da [iconColor]) ve yazı boyuna yakın.
 */
@Composable
fun IconText(
    icon: String, text: String, color: Color, modifier: Modifier = Modifier, fontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
    iconColor: Color = color, fontWeight: FontWeight? = null, iconSize: androidx.compose.ui.unit.Dp = (fontSize.value + 2).dp,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        DuoIcon(icon, iconSize, iconColor)
        Spacer(Modifier.width(6.dp))
        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight)
    }
}

/** Çakıl taşı biçimi (doğal tasarım bölüm 3.3) */
val PebbleShape = RoundedCornerShape(topStartPercent = 44, topEndPercent = 50, bottomEndPercent = 46, bottomStartPercent = 48)

/**
 * Sekme sayfalarının büyük başlığı (#98; doğal tasarım 4 Kasım 2026): Literata 30/36, 600 (Latin ve Kiril dillerinde),
 * diğer dillerde sistem yazısı 28/34, 600. Büyük yazı boyutunda iki satıra kırılır.
 */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    val serif = AppFonts.serif
    Text(
        text, modifier, color = Theme.c.text, fontFamily = AppFonts.heading, fontWeight = FontWeight.SemiBold,
        fontSize = if (serif) 30.sp else 28.sp, lineHeight = if (serif) 36.sp else 34.sp,
        letterSpacing = if (serif) (-0.3).sp else 0.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Araç ekranı kalıbı (2. analiz #200): üstte isteğe bağlı başlık satırı ve sağda "…" menüsü (ikincil işler), ortada kayan
 * içerik, altta başparmak bölgesinde tam genişlikte tek ana düğme (isteğe bağlı solda ikincil, çerçeveli düğme).
 */
@Composable
fun ToolFrame(
    primary: String?, onPrimary: () -> Unit,
    secondary: String? = null, onSecondary: () -> Unit = {},
    menu: List<Pair<String, () -> Unit>> = emptyList(),
    header: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    scroll: Boolean = true,
    center: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    // Ekran düzeni (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md): başlık satırı yalnız içerik varsa; "Daha fazla"
    // üstte yazı bağlantısı değil, altta ana düğmenin yanında çerçeveli düğme
    Column(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.layout.Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { header() }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .then(if (scroll) Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier)
                .padding(horizontal = 16.dp),
            horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
        if (primary != null || menu.isNotEmpty()) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().background(Theme.c.bg.copy(alpha = 0.92f)).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Üç düğme sığmaz: ikincil düğme varsa Daha fazla yalnız simge (kare)
                if (menu.isNotEmpty()) MoreButton(menu, if (secondary != null) Modifier.width(56.dp) else Modifier.weight(1f), compact = secondary != null)
                if (secondary != null) RoundButton(secondary, false, Modifier.weight(1f), onSecondary)
                if (primary != null) RoundButton(primary, true, Modifier.weight(if (secondary != null || menu.isNotEmpty()) 1.3f else 1f), onPrimary)
            }
        }
    }
}

/** Sayfanın altındaki çerçeveli düğme (Vakitler'deki gibi; yarım genişlik, 52 dp) */
@Composable
fun PageButton(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    androidx.compose.material3.OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Theme.c.accent),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)) {
        if (icon != null) { Icon(icon, null, tint = Theme.c.accent); Spacer(Modifier.width(8.dp)) }
        // Büyük yazı tipinde iki satıra iner, düğme uzar (31 Aralık 2026)
        Text(title, color = Theme.c.accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 19.sp,
            overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Altta "Daha fazla" düğmesi: dokununca alttan açılan "Daha fazla" penceresi (1 Ocak 2027: her yerde aynı pencere) */
@Composable
fun MoreButton(items: List<Pair<String, () -> Unit>>, modifier: Modifier = Modifier, compact: Boolean = false) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Box(modifier) {
        if (compact) androidx.compose.material3.OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Theme.c.accent),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Icon(androidx.compose.material.icons.Icons.Filled.GridView, L("common.more"), tint = Theme.c.accent)
        }
        else PageButton(L("common.more"), Modifier.fillMaxWidth(), androidx.compose.material.icons.Icons.Filled.GridView) { open = true }
    }
    if (open) MoreSheet({ open = false }) { for ((label, action) in items) MoreSheetRow(label) { open = false; action() } }
}

/** Sayfanın en altındaki iki düğme (ana eylem ve Daha fazla; docs/tasarim-ilkeleri-2026-12.md madde 5) */
@Composable
fun PageButtons(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** "Daha fazla" düğmesi; açılınca kare düğmeli alt pencere (28 Aralık 2026, patronun isteği: saat ekranı).
 *  Kare: (iki tonlu simge adı, başlık, eylem) */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MoreTilesButton(tiles: List<Triple<String, String, () -> Unit>>, modifier: Modifier = Modifier, extra: (@Composable () -> Unit)? = null) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    PageButton(L("common.more"), modifier, androidx.compose.material.icons.Icons.Filled.GridView) { open = true }
    if (open) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { open = false }, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Theme.c.surface) {
            MoreTilesContent(tiles, extra = extra) { open = false }
        }
    }
}

/**
 * "Daha fazla" penceresi (1 Ocak 2027, patronun isteği: saat, vakitler, hava, takvim, alarm ve öbür sayfalarda "Daha fazla"
 * hep aynı biçimde açılsın): alttan açılan pencere, başında "Daha fazla" başlığı, altında içerik. Saat ve Vakitler'de kareler
 * (MoreTilesContent), öbürlerinde satırlar (MoreSheetRow) ya da anahtarlar. iOS'taki moreSheet ile aynı.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MoreSheet(onDismiss: () -> Unit, scroll: Boolean = true, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    // İçeriğin tamamını gösterecek yükseklikte açılır, yarım açılmaz (1 Ocak 2027, patronun isteği: "yukarı kadar çıksın")
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Theme.c.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState(), enabled = scroll)
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)) {
            MoreSheetTitle()
            content()
        }
    }
}

/** "Daha fazla" penceresinin başlığı (her pencerede aynı) */
@Composable
fun MoreSheetTitle() {
    Text(L("common.more"), color = Theme.c.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
        fontFamily = AppFonts.heading, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
}

/** "Daha fazla" penceresindeki satır: (varsa) simge, ad, (varsa) değer */
@Composable
fun MoreSheetRow(title: String, icon: String? = null, value: String? = null, color: androidx.compose.ui.graphics.Color = Theme.c.text, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { DuoIcon(icon, 22.dp, Theme.c.accent); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, color = color, fontSize = 16.sp)
            if (value != null) Text(value, color = Theme.c.muted, fontSize = 13.sp)
        }
    }
}

/** Kare düğmeler (alt pencerenin içi; ekran görüntüsü testinde doğrudan çizilir) */
@Composable
fun MoreTilesContent(tiles: List<Triple<String, String, () -> Unit>>, extra: (@Composable () -> Unit)? = null,
    top: Triple<String, String, () -> Unit>? = null, close: () -> Unit = {}) {
    // Büyük yazı tipinde de sığsın (31 Aralık 2026, patronun uyarısı): pencere kayar, kareler yazıya göre uzar, bir satırdaki
    // kareler aynı boyda
    Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)) {
        MoreSheetTitle()
        // Karelerin üstünde tek satır (Vakitler'de Bildirimler; 1 Ocak 2027, patronun isteği)
        top?.let { (icon, title, action) ->
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp)).background(Theme.c.surface2).clickable { close(); action() }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                DuoIcon(icon, 24.dp, Theme.c.accent)
                Spacer(Modifier.width(12.dp))
                Text(title, Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Theme.c.muted)
            }
        }
        // Yazı büyükse iki sütun: uzun kelimeler bölünmesin
        val cols = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) 2 else 3
        for (row in tiles.chunked(cols)) {
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((icon, title, action) in row) {
                    Column(Modifier.weight(1f).fillMaxHeight().heightIn(min = 88.dp).clip(RoundedCornerShape(16.dp)).background(Theme.c.surface2)
                        .clickable { close(); action() }.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        // Kutunun içinde ayrıca daire yok (patron: "buton içinde buton olmasın")
                        DuoIcon(icon, 26.dp, Theme.c.accent)
                        Spacer(Modifier.height(6.dp))
                        Text(title, color = Theme.c.text, fontSize = 13.sp, lineHeight = 16.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        // Karelerin altında anahtar satırı (saat ekranında kilit ekranındaki hava)
        extra?.invoke()
    }
}

/** Başlık çubuğundaki "Daha fazla": ikincil işler (paylaş, dışa aktar, sıfırla, ayarlar); aynı "Daha fazla" penceresi açılır */
@Composable
fun MoreMenu(items: List<Pair<String, () -> Unit>>) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // "⋯" yerine yazıyla "Daha fazla" (25 Aralık 2026, patronun isteği)
    androidx.compose.material3.TextButton(onClick = { open = true }) {
        Text(L("common.more"), color = Theme.c.accent, fontWeight = FontWeight.Medium)
    }
    if (open) MoreSheet({ open = false }) { for ((label, action) in items) MoreSheetRow(label) { open = false; action() } }
}

/**
 * Yumuşak bölmeli seçici (doğal tasarım madde 5, 4 Kasım 2026): onay işareti ve kenarlık yok; iz `surface2` hap, seçili
 * parça açık temada `surface` + hafif gölge, koyu temada izden biraz açık. Material SegmentedButton yerine.
 */
@Composable
fun SoftSegmentedRow(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(50)).background(Theme.c.surface2).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

@Composable
fun androidx.compose.foundation.layout.RowScope.SoftSegment(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = Theme.c
    val shape = RoundedCornerShape(50)
    val selBg = if (c.dark) Color.White.copy(alpha = 0.10f).compositeOver(c.surface2) else c.surface
    Box(
        Modifier.weight(1f).heightIn(min = 38.dp)
            .then(
                if (!selected) Modifier
                else if (c.dark) Modifier.background(selBg, shape)
                else Modifier.shadow(2.dp, shape, ambientColor = Color(0x334A341E), spotColor = Color(0x224A341E)).background(selBg, shape),
            )
            .clip(shape)
            .selectable(selected, onClick = onClick, role = androidx.compose.ui.semantics.Role.Tab)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides if (selected) c.text else c.muted,
            androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(
                fontSize = 14.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
        ) { content() }
    }
}

/**
 * Yumuşak anahtar (doğal tasarım madde 5): kenarlıksız iz; açıkken ana renk, kapalıyken `surface2` iz ve soluk düğme.
 * Eski çağrılardaki `colors` yok sayılır (her yerde aynı görünüm).
 */
@Composable
fun SoftSwitch(
    checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") colors: androidx.compose.material3.SwitchColors? = null,
    main: Boolean = false,
) {
    val c = Theme.c
    // Ana anahtar (bir bölümün hepsini açıp kapatan; 2 Ocak 2027, patronun isteği): yeşil, öbür anahtarlardan ayrı
    androidx.compose.material3.Switch(
        checked, onCheckedChange, modifier, enabled = enabled,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedTrackColor = if (main) c.ok else c.accent, checkedThumbColor = if (main) c.surface else c.onAccent, checkedBorderColor = Color.Transparent,
            uncheckedTrackColor = c.surface2, uncheckedThumbColor = c.muted, uncheckedBorderColor = Color.Transparent,
            disabledCheckedTrackColor = c.accent.copy(alpha = 0.4f), disabledUncheckedTrackColor = c.surface2.copy(alpha = 0.6f),
            disabledUncheckedBorderColor = Color.Transparent, disabledCheckedBorderColor = Color.Transparent,
        ),
    )
}

/**
 * Hareket belirteçleri (doğal tasarım madde 12, 4 Kasım 2026): kısa 150, orta 250, uzun 400 ms, sahne 1200 ms; yumuşak
 * eğri cubic-bezier(0.2, 0.8, 0.2, 1). Animasyonlar kapalıysa (sistem ayarı) Compose zaten süreyi sıfırlar.
 */
object Motion {
    const val SHORT = 150
    const val MEDIUM = 250
    const val LONG = 400
    const val SCENE = 1200
    val ease = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
}

/** Basınca hafif küçülme (0,97): kartlar ve kareler için; etkileşim kaynağı tıklamayla paylaşılır */
@Composable
fun Modifier.pressScale(interaction: androidx.compose.foundation.interaction.MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) 0.97f else 1f, androidx.compose.animation.core.tween(Motion.SHORT, easing = Motion.ease), label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * "Nasıl çalışır?" (doğal tasarım madde 13 ve ilke 4, 4 Kasım 2026): ekranda en çok iki satırlık not kalır; daha uzun
 * açıklamalar bu bağlantının açtığı alt sayfadadır. Bölüm başlığı (isteğe bağlı) ve metin; sola hizalı, okunaklı satır
 * aralığı. iOS'taki HowItWorks ile aynı.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HowItWorks(sections: List<Pair<String?, String>>, modifier: Modifier = Modifier) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Row(
        modifier.clip(RoundedCornerShape(50)).clickable { open = true }.padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoIcon("info", 18.dp, Theme.c.accent)
        Spacer(Modifier.width(6.dp))
        Text(L("common.how"), color = Theme.c.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    if (open) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { open = false }, containerColor = Theme.c.surface) {
            HowItWorksContent(sections)
        }
    }
}

/** Alt sayfanın içeriği (ekran görüntüsü testinde doğrudan çizilir) */
@Composable
fun HowItWorksContent(sections: List<Pair<String?, String>>) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 24.dp).padding(top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PageTitle(L("common.how"))
        for ((title, body) in sections) {
            if (title != null) Text(title, Modifier.padding(top = 8.dp), color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = Theme.c.text, fontSize = 15.sp, lineHeight = 23.sp)
        }
    }
}
