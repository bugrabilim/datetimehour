package tr.bumba.time

import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Kâbe ve tavaf (27 Aralık 2026; 28 Aralık 2026 gerçekçi çizim, patronun isteği): Vakitler'de geri sayımın altında.
 * Kodla çizilir (görsel dosyası yok). Doğu tarafından eğik kuşbakışı: önde Hacerü'l-Esved köşesi, solda kapı yüzü
 * (kapı, kapı perdesi), sağda güneydoğu yüzü; arkada Hicr-i İsmail'in yarım daire duvarı, kapı yüzünün önünde Makam-ı
 * İbrahim, çevrede Osmanlı revakları ve kubbeleri, en arkada yeni bina. Ölçüler gerçeğe yakın (1 birim = 5 m: kapı
 * yüzü 11,7 m, güneydoğu yüzü 10,2 m, yükseklik 13,1 m). 1500 kişi Kâbe'yi solunda tutarak saatin tersine döner
 * (yukarıdan bakınca), en yoğun duvarın dibinde; çoğu beyaz ihramlı, bir kısmı siyah abayalı. Hesap iOS'taki
 * `TawafView` ile birebir (`TawafScene`); animasyonlar kapalıysa durağan.
 */
object TawafScene {
    const val TILT = 0.42       // eğik görünüm (bakış açısının sinüsü)
    const val VERT = 0.91       // yükseklik çarpanı (kosinüsü)
    const val PERSP = 0.024     // uzaklaştıkça küçülme
    const val KW = 1.17         // kapı yüzünün yarısı
    const val KD = 1.02         // güneydoğu yüzünün yarısı
    const val KH = 2.62         // yükseklik
    const val PHI = 0.62        // Kâbe'nin dönüşü
    const val COUNT = 1500
    const val RA = 9.6          // revakların yarıçapı
    const val AH = 1.5          // revak yüksekliği
    const val RB = 10.8         // yeni bina
    const val BH = 4.0

    /** Bir insan: halka yarıçapı, başlangıç açısı, açısal hız, giysi (0 ihram, 1 abaya, 2 gri, 3 bej), ten tonu */
    class Walker(val r: Double, val a0: Double, val w: Double, val kind: Int, val tone: Double)

    val walkers: List<Walker> by lazy {
        var s = 1234567L
        fun rnd(): Double { s = (s * 1103515245L + 12345L) % 2147483648L; return s / 2147483647.0 }
        List(COUNT) {
            val r = 1.75 + 7.4 * rnd().pow(1.9)
            val lap = 34.0 + 7.0 * r + 8.0 * rnd()
            val v = rnd()
            val k = if (v < 0.70) 0 else if (v < 0.90) 1 else if (v < 0.96) 2 else 3
            Walker(r, rnd() * 2 * PI, 2 * PI / lap, k, rnd())
        }
    }

    // Köşeler (x doğu yönünde sağa, z kameradan uzağa): E Hacerü'l-Esved (yakın), N, W, S
    private val c = cos(PHI); private val sn = sin(PHI)
    val d1 = doubleArrayOf(-c * 2 * KW, sn * 2 * KW)   // E -> N (kapı yüzü)
    val d2 = doubleArrayOf(sn * 2 * KD, c * 2 * KD)    // E -> S
    val E = doubleArrayOf(-(d1[0] + d2[0]) / 2, -(d1[1] + d2[1]) / 2)
    val N = doubleArrayOf(E[0] + d1[0], E[1] + d1[1])
    val S = doubleArrayOf(E[0] + d2[0], E[1] + d2[1])
    val W = doubleArrayOf(N[0] + d2[0], N[1] + d2[1])
    /** Hicr-i İsmail kuzeybatı yüzünün dışında: tavaf onun da dışından dolaşır */
    val hijrAng = atan2(d1[1], d1[0])

    fun f(z: Double) = 1 - PERSP * z

    /** Bu açıda yürüyenin gerçek yarıçapı (Hicr'in dışından) */
    fun radius(r: Double, a: Double): Double {
        val da = atan2(sin(a - hijrAng), cos(a - hijrAng))
        val win = max(0.0, cos(da * 1.6))
        return r + max(0.0, 3.0 - r) * win
    }

    /** Kişi Kâbe'nin görünen yüzlerinin (N–E–S) önünde mi */
    fun inFront(x: Double, z: Double): Boolean {
        val ze = when {
            x <= N[0] -> N[1]
            x >= S[0] -> S[1]
            x <= E[0] -> N[1] + (E[1] - N[1]) * (x - N[0]) / (E[0] - N[0])
            else -> E[1] + (S[1] - E[1]) * (x - E[0]) / (S[0] - E[0])
        }
        return z < ze
    }
}

@Composable
fun TawafView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val still = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    var t by remember { mutableDoubleStateOf(5.0) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis { t = 5.0 + (it - start) / 1000.0 }
    }
    val dark = Theme.c.dark
    val alt = L("prayer.tawafAlt")
    Canvas(modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(18.dp)).semantics { contentDescription = alt }) {
        drawTawaf(t, dark)
    }
}

private class TawafColors(dark: Boolean) {
    val sky = Color(if (dark) 0xFF1A2233 else 0xFFCFDCEB)
    val floorA = Color(if (dark) 0xFFD9D6CF else 0xFFF7F5F0)
    val floorB = Color(if (dark) 0xFF9D9A93 else 0xFFDCD7CD)
    val stone = Color(if (dark) 0xFFB59A72 else 0xFFDCCDB0)
    val stoneDark = Color(if (dark) 0xFF5E4C35 else 0xFFA8967A)
    val arch = Color(if (dark) 0xFF2B2418 else 0xFF7D6C55)
    val dome = Color(if (dark) 0xFF6B7078 else 0xFF9AA0A8)
    val bld = Color(if (dark) 0xFFC7B48F else 0xFFECE4D3)
    val win = Color(if (dark) 0xFFF3D9A0 else 0xFFB9AB92)
    val clothes = listOf(Color(0xFFFBFAF6), Color(0xFF1D1D22), Color(0xFF8A8A92), Color(0xFFB8A07C))
    val shadow = if (dark) Color(0x38000000) else Color(0x333C321E)
    val marble = Color(if (dark) 0xFFB8B3A8 else 0xFFD9D3C6)
    val marbleTop = Color(if (dark) 0xFFE2DDD2 else 0xFFF6F3EC)
    val base = Color(if (dark) 0xFFA9A49A else 0xFFD8D2C6)
}

private fun DrawScope.drawTawaf(t: Double, dark: Boolean) {
    val w = size.width.toDouble(); val h = size.height.toDouble()
    val sc = w / 15.5; val cx = w * 0.5; val cy = h * 0.72
    val C = TawafColors(dark)
    fun p(x: Double, z: Double, y: Double = 0.0): Offset {
        val k = TawafScene.f(z)
        return Offset((cx + x * sc * k).toFloat(), (cy - z * sc * TawafScene.TILT * k - y * sc * TawafScene.VERT * k).toFloat())
    }
    fun poly(pts: List<Offset>, color: Color) {
        val path = Path().apply { pts.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }
        drawPath(path, color)
    }
    drawRect(C.sky)
    ring(TawafScene.RB, TawafScene.BH, false, C, ::p, ::poly)
    // Zemin: beyaz mermer metaf
    val top = p(0.0, TawafScene.RB).y
    drawRect(
        Brush.radialGradient(listOf(C.floorA, C.floorB), Offset(cx.toFloat(), cy.toFloat()), (w * 0.6).toFloat()),
        Offset(0f, top), Size(w.toFloat(), (h - top).toFloat()),
    )
    ring(TawafScene.RA, TawafScene.AH, true, C, ::p, ::poly)
    // İnsanlar
    data class P(val x: Double, val z: Double, val k: Int, val tone: Double)
    val people = TawafScene.walkers.map { wk ->
        val a = wk.a0 + wk.w * t
        val r = TawafScene.radius(wk.r, a)
        P(r * cos(a), r * sin(a), wk.kind, wk.tone)
    }
    kaabaShadow(C, ::p, ::poly)
    val (front, behind) = people.partition { TawafScene.inFront(it.x, it.z) }
    fun person(q: P) {
        val k = (TawafScene.f(q.z) * sc).toFloat()
        val o = p(q.x, q.z)
        val bw = 0.10f * k; val bh = 0.27f * k * TawafScene.VERT.toFloat(); val hr = 0.042f * k
        drawOval(C.shadow, Offset(o.x + 0.10f * k - 0.09f * k, o.y + 0.01f * k - 0.03f * k), Size(0.18f * k, 0.06f * k))
        drawOval(C.clothes[q.k], Offset(o.x - bw / 2, o.y - bh), Size(bw, bh))
        if (q.k == 0) drawOval(Color(0x1A000000), Offset(o.x + bw * 0.18f - bw / 4, o.y - bh / 2 - bh / 2.2f), Size(bw / 2, bh / 1.1f))
        val head = if (q.k == 1) C.clothes[1] else if (q.tone < 0.5) Color(0xFFB88A66) else Color(0xFF8D6346)
        drawCircle(head, hr, Offset(o.x, o.y - bh - hr * 0.6f))
    }
    behind.sortedByDescending { it.z }.forEach(::person)
    hijr(C, ::p, ::poly)
    maqam(C, sc, ::p)
    kaaba(dark, C, ::p, ::poly)
    front.sortedByDescending { it.z }.forEach(::person)
}

private fun DrawScope.ring(
    r: Double, hgt: Double, arcade: Boolean, C: TawafColors,
    p: (Double, Double, Double) -> Offset, poly: (List<Offset>, Color) -> Unit,
) {
    val n = if (arcade) 64 else 40
    for (i in 0 until n) {
        val a0 = PI * i / n; val a1 = PI * (i + 1) / n
        val x0 = r * cos(a0); val z0 = r * sin(a0); val x1 = r * cos(a1); val z1 = r * sin(a1)
        val b0 = p(x0, z0, 0.0); val b1 = p(x1, z1, 0.0); val t0 = p(x0, z0, hgt); val t1 = p(x1, z1, hgt)
        val light = (0.5 + 0.5 * cos((a0 + a1) / 2 - 2.3)).toFloat()
        fun q(u: Float, v: Float): Offset {
            val x = b0.x + (b1.x - b0.x) * u; val y = b0.y + (b1.y - b0.y) * u; val yt = t0.y + (t1.y - t0.y) * u
            return Offset(x, y + (yt - y) * v)
        }
        if (arcade) {
            poly(listOf(b0, b1, t1, t0), lerp(C.stoneDark, C.stone, 0.55f + 0.45f * light))
            // Kemer açıklığı
            val l = q(0.18f, 0f); val rr = q(0.82f, 0f); val lt = q(0.18f, 0.62f); val rt = q(0.82f, 0.62f); val tp = q(0.5f, 0.80f)
            val path = Path().apply {
                moveTo(l.x, l.y); lineTo(lt.x, lt.y)
                quadraticTo(q(0.2f, 0.8f).x, tp.y, tp.x, tp.y)
                quadraticTo(q(0.8f, 0.8f).x, tp.y, rt.x, rt.y)
                lineTo(rr.x, rr.y); close()
            }
            drawPath(path, C.arch)
            // Kurşun kubbe
            val dc = q(0.5f, 1f); val dw = kotlin.math.abs(b1.x - b0.x) * 0.42f + 0.8f
            drawArc(lerp(C.dome, Color.White, 0.15f * light), 180f, 180f, true, Offset(dc.x - dw, dc.y - dw * 0.9f), Size(dw * 2, dw * 1.8f))
        } else {
            poly(listOf(b0, b1, t1, t0), lerp(C.stoneDark, C.bld, 0.6f + 0.4f * light))
            // Pencere sıraları
            for (row in 0 until 4) for (u in listOf(0.25f, 0.62f)) {
                val o = q(u, 0.2f + row * 0.2f)
                val ww = kotlin.math.abs(b1.x - b0.x) * 0.2f + 0.5f
                drawRect(C.win, Offset(o.x - ww / 2, o.y - 2.2f), Size(ww, 2.4f))
            }
        }
    }
}

private fun DrawScope.kaabaShadow(C: TawafColors, p: (Double, Double, Double) -> Offset, poly: (List<Offset>, Color) -> Unit) {
    val ox = 0.9; val oz = 0.55
    val e = TawafScene.E; val n = TawafScene.N; val s = TawafScene.S; val w = TawafScene.W
    poly(listOf(p(e[0], e[1], 0.0), p(s[0], s[1], 0.0), p(s[0] + ox, s[1] + oz, 0.0), p(w[0] + ox, w[1] + oz, 0.0),
        p(n[0] + ox, n[1] + oz, 0.0), p(n[0], n[1], 0.0)), C.shadow)
}

private fun DrawScope.kaaba(dark: Boolean, C: TawafColors, p: (Double, Double, Double) -> Offset, poly: (List<Offset>, Color) -> Unit) {
    val e = TawafScene.E; val n = TawafScene.N; val s = TawafScene.S; val w = TawafScene.W
    val lit = Color(0xFF2B2B31); val dim = Color(0xFF141418)
    fun face(a: DoubleArray, b: DoubleArray, u0: Double, u1: Double, v0: Double, v1: Double, color: Color) {
        fun at(u: Double, v: Double) = p(a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, v * TawafScene.KH)
        poly(listOf(at(u0, v0), at(u1, v0), at(u1, v1), at(u0, v1)), color)
    }
    // Kapı yüzü N->E (solda, ışıkta), güneydoğu yüzü E->S (sağda, gölgede)
    for ((pair, col) in listOf((n to e) to lit, (e to s) to dim)) {
        val (a, b) = pair
        face(a, b, 0.0, 1.0, 0.0, 1.0, col)
        // Örtünün (kisve) dokusu: ince yatay çizgiler
        var v = 0.08
        while (v < 0.62) { face(a, b, 0.0, 1.0, v, v + 0.008, Color(0x09FFFFFF)); v += 0.075 }
        // Şazervan (mermer kaide)
        face(a, b, -0.01, 1.01, -0.02, 0.035, C.base)
        // Kuşak (hizam)
        val gold = if (col == lit) Color(0xFFD4AB55) else Color(0xFFA8843C)
        face(a, b, 0.0, 1.0, 0.665, 0.72, gold)
        // Kuşağın altındaki kandil işlemeleri
        var u = 0.1
        while (u < 0.95) { face(a, b, u, u + 0.07, 0.55, 0.635, gold.copy(alpha = 0.85f)); u += 0.2 }
    }
    // Kapı ve perdesi: kapı yüzünde Hacerü'l-Esved köşesine yakın
    face(n, e, 0.60, 0.84, 0.17, 0.48, Color(0xFFC79B45))
    face(n, e, 0.63, 0.81, 0.20, 0.44, Color(0xFFA57C32))
    // Hacerü'l-Esved: doğu köşesinde gümüş çerçeve
    val bs = p(e[0], e[1], 0.12 * TawafScene.KH)
    val k = 2.2f / 390f * size.width
    drawOval(Color(0xFFC9C9CF), Offset(bs.x - k, bs.y - k * 1.18f), Size(k * 2, k * 2.36f))
    drawOval(Color(0xFF222222), Offset(bs.x - k / 2, bs.y - k * 0.64f), Size(k, k * 1.27f))
    // Çatı
    poly(listOf(n, e, s, w).map { p(it[0], it[1], TawafScene.KH) }, Color(if (dark) 0xFF3A3A42 else 0xFF3B3B42))
}

private fun DrawScope.hijr(C: TawafColors, p: (Double, Double, Double) -> Offset, poly: (List<Offset>, Color) -> Unit) {
    // Kuzeybatı yüzünün dışında yarım daire duvar (beyaz mermer, 1,3 m)
    val n = TawafScene.N; val w = TawafScene.W; val d1 = TawafScene.d1; val d2 = TawafScene.d2
    val mid = doubleArrayOf((n[0] + w[0]) / 2, (n[1] + w[1]) / 2)
    val ux = doubleArrayOf(d2[0] / (2 * TawafScene.KD), d2[1] / (2 * TawafScene.KD))
    val out = doubleArrayOf(d1[0] / (2 * TawafScene.KW), d1[1] / (2 * TawafScene.KW))
    val base = ArrayList<Offset>(); val top = ArrayList<Offset>()
    for (i in 0..30) {
        val a = PI * i / 30
        val x = mid[0] + ux[0] * cos(a) * 0.86 * TawafScene.KD + out[0] * sin(a) * 1.55
        val z = mid[1] + ux[1] * cos(a) * 0.86 * TawafScene.KD + out[1] * sin(a) * 1.55
        base.add(p(x, z, 0.0)); top.add(p(x, z, 0.27))
    }
    poly(base + top.reversed(), C.marble)
    val path = Path().apply { top.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
    drawPath(path, C.marbleTop, style = Stroke(1.6f / 390f * size.width))
}

private fun DrawScope.maqam(C: TawafColors, sc: Double, p: (Double, Double, Double) -> Offset) {
    // Makam-ı İbrahim: kapı yüzünün önünde, altın kafes ve kubbe
    val n = TawafScene.N; val e = TawafScene.E; val d2 = TawafScene.d2
    val dx = n[0] + (e[0] - n[0]) * 0.72; val dz = n[1] + (e[1] - n[1]) * 0.72
    val mx = dx - d2[0] / (2 * TawafScene.KD) * 2.3; val mz = dz - d2[1] / (2 * TawafScene.KD) * 2.3
    val b = p(mx, mz, 0.0); val t = p(mx, mz, 0.5); val k = (TawafScene.f(mz) * sc).toFloat()
    val u = size.width / 390f
    drawOval(C.shadow, Offset(b.x + 3 * u - 0.22f * k, b.y + u - 0.08f * k), Size(0.44f * k, 0.16f * k))
    drawRect(Color(0xFFC9A24F), Offset(b.x - 0.13f * k, t.y), Size(0.26f * k, b.y - t.y))
    drawRect(Color(0x8CE6F0F5), Offset(b.x - 0.08f * k, t.y + 2 * u), Size(0.16f * k, b.y - t.y - 4 * u))
    drawArc(Color(0xFFD4AB55), 180f, 180f, true, Offset(t.x - 0.15f * k, t.y - 0.14f * k), Size(0.30f * k, 0.28f * k))
}
