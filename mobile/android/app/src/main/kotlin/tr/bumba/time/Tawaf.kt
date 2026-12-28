package tr.bumba.time

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Kâbe ve tavaf eden insanlar (27 Aralık 2026, patronun isteği): Vakitler'de geri sayımın altında.
 * Kodla çizilir (görsel dosyası yok). Kuşbakışı eğik görünüm: kuzey uzakta, insanlar yukarıdan bakınca
 * saatin tersine döner. Hesap iOS'taki `TawafView` ile birebir (`TawafScene`); animasyonlar kapalıysa durağan.
 */
object TawafScene {
    const val R = 10.0          // zeminin yarıçapı (birim)
    const val TILT = 0.36       // eğik görünüm: derinlik çarpanı
    const val KW = 1.25         // Kâbe'nin yarı genişliği
    const val KD = 1.05         // yarı derinliği
    const val KH = 2.5          // yüksekliği
    const val ROT = 0.35        // Kâbe'nin dönüşü (radyan); iki yüzü görünsün
    const val COUNT = 140

    /** Bir insan: halka yarıçapı, başlangıç açısı, açısal hız, giysi rengi türü (0 beyaz ihram, 1 koyu, 2 gri, 3 kahve) */
    class Walker(val r: Double, val a0: Double, val w: Double, val kind: Int, val wob: Double)

    val walkers: List<Walker> by lazy {
        var s = 1234567L
        fun rnd(): Double { s = (s * 1103515245L + 12345L) and 0x7fffffffL; return s / 2147483647.0 }
        List(COUNT) {
            val r = 2.9 + 6.4 * sqrt(rnd())
            val lap = 55.0 + 4.0 * r + 10.0 * rnd()          // bir tur saniye (içeride daha kısa)
            val k = rnd().let { if (it < 0.62) 0 else if (it < 0.82) 1 else if (it < 0.92) 2 else 3 }
            Walker(r, rnd() * 2 * PI, 2 * PI / lap, k, rnd() * 2 * PI)
        }
    }

    /** Yer düzleminden ekrana: x doğu, z kuzey; dönen (sx, sy, derinlik) */
    fun project(x: Double, z: Double, cx: Double, cy: Double, s: Double) = Triple(cx + x * s, cy - z * s * TILT, z)

    /** Kâbe'nin dört köşesi (yer düzleminde) */
    fun corners(): List<Pair<Double, Double>> {
        val c = cos(ROT); val sn = sin(ROT)
        return listOf(-KW to -KD, KW to -KD, KW to KD, -KW to KD).map { (x, z) -> (x * c - z * sn) to (x * sn + z * c) }
    }
}

@Composable
fun TawafView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val still = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    var t by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { t = (it - start) / 1000.0 }
    }
    val dark = Theme.c.dark
    val alt = L("prayer.tawafAlt")
    Canvas(modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = alt }) { drawTawaf(t, dark) }
}

private fun DrawScope.drawTawaf(t: Double, dark: Boolean) {
    val w = size.width.toDouble(); val h = size.height.toDouble()
    val a = min(w * 0.47, h * 0.44 / TawafScene.TILT)
    val s = a / TawafScene.R
    val cx = w / 2; val cy = h * 0.56
    // Zemin: mermer avlu
    val floorOuter = if (dark) Color(0xFF2A2C37) else Color(0xFFE4DDCE)
    val floorInner = if (dark) Color(0xFF383A47) else Color(0xFFF6F2EA)
    val ew = (a * 2).toFloat(); val eh = (a * 2 * TawafScene.TILT).toFloat()
    drawOval(
        Brush.radialGradient(listOf(floorInner, floorOuter), Offset(cx.toFloat(), cy.toFloat()), (a * 1.05).toFloat()),
        Offset((cx - a).toFloat(), (cy - a * TawafScene.TILT).toFloat()), Size(ew, eh),
    )
    val ring = if (dark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)
    for (rr in listOf(4.0, 6.5, 9.0)) {
        val rw = (rr * s * 2).toFloat(); val rh = (rr * s * 2 * TawafScene.TILT).toFloat()
        drawOval(ring, Offset((cx - rr * s).toFloat(), (cy - rr * s * TawafScene.TILT).toFloat()), Size(rw, rh), style = Stroke(1.dp.toPx()))
    }
    // İnsanların konumu
    data class P(val x: Float, val y: Float, val z: Double, val k: Int, val step: Double)
    val people = TawafScene.walkers.map { wk ->
        val ang = wk.a0 + wk.w * t
        val r = wk.r + 0.12 * sin(t * 0.5 + wk.wob)
        val (px, py, z) = TawafScene.project(r * cos(ang), r * sin(ang), cx, cy, s)
        P(px.toFloat(), py.toFloat(), z, wk.kind, t * 3.2 + wk.wob)
    }
    val far = people.filter { it.z > 0 }.sortedByDescending { it.z }
    val near = people.filter { it.z <= 0 }.sortedByDescending { it.z }
    // Hicr-i İsmail: kuzeydeki alçak yarım duvar
    hijr(cx, cy, s, dark)
    far.forEach { person(it.x, it.y, it.z, it.k, it.step, s) }
    kaaba(cx, cy, s)
    near.forEach { person(it.x, it.y, it.z, it.k, it.step, s) }
}

private fun DrawScope.hijr(cx: Double, cy: Double, s: Double, dark: Boolean) {
    val c = cos(TawafScene.ROT); val sn = sin(TawafScene.ROT)
    val path = Path()
    val zc = TawafScene.KD + 0.1
    for (i in 0..24) {
        val ang = PI * i / 24
        val x0 = 1.45 * cos(ang); val z0 = zc + 1.3 * sin(ang)
        val x = x0 * c - z0 * sn; val z = x0 * sn + z0 * c
        val (px, py) = TawafScene.project(x, z, cx, cy, s)
        if (i == 0) path.moveTo(px.toFloat(), py.toFloat()) else path.lineTo(px.toFloat(), py.toFloat())
    }
    drawPath(path, if (dark) Color(0xFFB9B4A8) else Color(0xFFD2CBBB), style = Stroke((0.28 * s).toFloat()))
}

private fun DrawScope.kaaba(cx: Double, cy: Double, s: Double) {
    val pts = TawafScene.corners().map { (x, z) -> TawafScene.project(x, z, cx, cy, s) }
    val hh = TawafScene.KH * s * 0.92
    val gold = Color(0xFFCBA24C)
    // Gölge
    drawOval(Color.Black.copy(alpha = 0.18f),
        Offset((cx - 2.0 * s).toFloat(), (cy - 1.4 * s * TawafScene.TILT).toFloat()),
        Size((4.0 * s).toFloat(), (3.4 * s * TawafScene.TILT).toFloat()))
    // Görünen yan yüzler: dış normali kameraya (güneye) bakanlar
    val faces = (0 until 4).mapNotNull { i ->
        val j = (i + 1) % 4
        val (x1, y1, z1) = pts[i]; val (x2, y2, z2) = pts[j]
        val mz = (z1 + z2) / 2
        if (mz >= 0.0) null else Triple(i, j, mz)
    }.sortedByDescending { it.third }
    faces.forEach { (i, j, _) ->
        val (x1, y1) = pts[i]; val (x2, y2) = pts[j]
        val body = if (i == 0) Color(0xFF1F1F26) else Color(0xFF121217)
        val p = Path().apply {
            moveTo(x1.toFloat(), y1.toFloat()); lineTo(x2.toFloat(), y2.toFloat())
            lineTo(x2.toFloat(), (y2 - hh).toFloat()); lineTo(x1.toFloat(), (y1 - hh).toFloat()); close()
        }
        drawPath(p, body)
        // Altın kuşak (hizam): üstten dörtte bir aşağıda
        val b1 = hh * 0.22; val b2 = hh * 0.30
        val band = Path().apply {
            moveTo(x1.toFloat(), (y1 - hh + b1).toFloat()); lineTo(x2.toFloat(), (y2 - hh + b1).toFloat())
            lineTo(x2.toFloat(), (y2 - hh + b2).toFloat()); lineTo(x1.toFloat(), (y1 - hh + b2).toFloat()); close()
        }
        drawPath(band, gold)
        // Kapı: ön yüzde (ilk yüz), sağa yakın, yerden yüksekte
        if (i == 0) {
            fun lerp(u: Double, v: Double) = Offset((x1 + (x2 - x1) * u).toFloat(), (y1 + (y2 - y1) * u - hh * v).toFloat())
            val door = Path().apply {
                val a = lerp(0.58, 0.16); val b = lerp(0.78, 0.16); val c = lerp(0.78, 0.58); val d = lerp(0.58, 0.58)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            }
            drawPath(door, gold)
        }
    }
    // Üst yüz
    val top = Path().apply {
        pts.forEachIndexed { k, (x, y) -> if (k == 0) moveTo(x.toFloat(), (y - hh).toFloat()) else lineTo(x.toFloat(), (y - hh).toFloat()) }
        close()
    }
    drawPath(top, Color(0xFF2A2A33))
}

private fun DrawScope.person(x: Float, y: Float, z: Double, kind: Int, step: Double, s: Double) {
    val k = (s * 0.115 * (0.85 - 0.3 * z / TawafScene.R)).toFloat()
    val bob = (sin(step) * 0.25 * k).toFloat()
    val body = when (kind) { 0 -> Color(0xFFFBFAF6); 1 -> Color(0xFF2B2A30); 2 -> Color(0xFF8A8A92); else -> Color(0xFF7A5A43) }
    drawOval(Color.Black.copy(alpha = 0.16f), Offset(x - 1.3f * k, y - 0.35f * k), Size(2.6f * k, 0.8f * k))
    drawOval(body, Offset(x - 1.05f * k, y - 3.4f * k + bob), Size(2.1f * k, 3.4f * k))
    if (kind == 0) drawOval(Color.Black.copy(alpha = 0.14f), Offset(x - 1.05f * k, y - 3.4f * k + bob), Size(2.1f * k, 3.4f * k), style = Stroke(0.35f * k))
    val head = if (kind == 1) Color(0xFF2B2A30) else Color(0xFFB98A68)
    drawCircle(head, 0.85f * k, Offset(x, y - 4.1f * k + bob))
}
