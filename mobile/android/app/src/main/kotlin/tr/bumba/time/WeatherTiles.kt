package tr.bumba.time

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import java.time.Instant
import tr.bumba.time.core.WeatherWords as W

/**
 * Hava sayfasının tek konulu kartları (27 Aralık 2026, patronun isteği; hepsi varsayılan kapalı, "Daha fazla"dan açılır):
 * UV indeksi, rüzgâr pusulası, nem ve çiy noktası, hissedilen, 24 saatlik yağış, basınç ve eğilimi, görüş. iOS'ta aynı
 * kartlar aynı kimliklerle (WeatherTiles.swift).
 */
object WeatherTiles {
    val IDS = listOf("uv", "wind", "humid", "feels", "rain24", "pressure", "visibility")

    /** Önümüzdeki 24 saat (şimdiki saat dahil) */
    fun next24(d: WeatherData, now: Instant = Instant.now()): List<WeatherData.Hour> =
        d.hourly.filter { it.at.isAfter(now.minusSeconds(3600)) }.take(24)

    /** Basınç eğilimi: şimdiki saatle 3 saat sonrası arasındaki fark ±1 hPa'yı geçerse yükseliyor/düşüyor */
    fun pressureTrend(d: WeatherData, now: Instant = Instant.now()): String? {
        val h = next24(d, now).filter { !it.pressure.isNaN() }
        if (h.size < 4) return null
        val diff = h[3].pressure - h[0].pressure
        return when { diff > 1.0 -> "wxc.pRising"; diff < -1.0 -> "wxc.pFalling"; else -> "wxc.pSteady" }
    }

    fun title(id: String): String = when (id) {
        "uv" -> L("weather.uv")
        "wind" -> L("weather.wind")
        "humid" -> L("weather.humidity")
        "feels" -> L("weather.feelsLike")
        "rain24" -> L("weather.precipitation")
        "pressure" -> L("weather.pressure")
        else -> L("weather.visibility")
    }
}

@Composable
fun WeatherTile(id: String, d: WeatherData) {
    val c = d.current
    val now = Instant.now()
    when (id) {
        "uv" -> {
            val today = d.hourly.filter { it.at.atZone(d.zone).toLocalDate() == now.atZone(d.zone).toLocalDate() }
            val peak = today.maxByOrNull { it.uv }
            TileCard(WeatherTiles.title(id), Math.round(c.uv).toString(), L(W.uv(c.uv))) {
                UvBar(c.uv)
                if (peak != null && peak.uv > 0)
                    Text(T("wxc.uvPeak", Math.round(peak.uv), Fmt.hm(peak.at, d.zone)), color = Theme.c.muted, fontSize = 13.sp)
            }
        }
        "wind" -> {
            val compass = (0..7).map { L("weather.compass.$it") }
            AppCard {
                SectionTitle(WeatherTiles.title(id))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WindCompass(c.windDir)
                    Spacer(Modifier.width(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Ltr { Text(Units.wind(c.wind), color = Theme.c.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold) }
                        Text(L(W.wind(c.wind)), color = Theme.c.muted, fontSize = 13.sp)
                        Text(T("weather.windFrom", compass[W.compass8(c.windDir)]), color = Theme.c.muted, fontSize = 13.sp)
                        if (c.gust >= 0) Text(L("weather.gusts") + ": " + Units.wind(c.gust), color = Theme.c.text, fontSize = 13.sp)
                    }
                }
            }
        }
        "humid" -> TileCard(WeatherTiles.title(id), Fmt.percent(Math.round(c.humidity).toInt()), L(W.humidity(c.humidity))) {
            if (!c.dew.isNaN()) Text(L("weather.dewPoint") + ": " + Units.temp(c.dew) + " · " + L(W.dew(c.dew)), color = Theme.c.text, fontSize = 13.sp)
        }
        "feels" -> TileCard(WeatherTiles.title(id), Units.temp(c.feels), L(W.feels(c.temp, c.feels) ?: "wxc.feelsSame")) {}
        "rain24" -> {
            val h = WeatherTiles.next24(d, now)
            val total = h.sumOf { it.mm }
            val top = h.maxByOrNull { it.rain }
            TileCard(WeatherTiles.title(id), Units.precip(total), L("wxc.next24")) {
                Text(if (top == null || top.rain < 20) L("wxc.rainNone") else T("wxc.rainPeak", Fmt.percent(top.rain), Fmt.hm(top.at, d.zone)),
                    color = Theme.c.text, fontSize = 13.sp)
            }
        }
        "pressure" -> TileCard(WeatherTiles.title(id), Units.pressure(c.pressure), WeatherTiles.pressureTrend(d, now)?.let { L(it) }) {}
        "visibility" -> if (c.visibility >= 0) TileCard(WeatherTiles.title(id), Units.distance(c.visibility), L(W.visibility(c.visibility))) {}
    }
}

@Composable
private fun TileCard(title: String, value: String, note: String?, extra: @Composable () -> Unit) {
    // Tek satır (29 Aralık 2026, patronun isteği: sağı boş kalıyordu): solda ad ve açıklama, sağda değer; ek satır altta
    AppCard(spacing = 6) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (note != null) Text(note, color = Theme.c.muted, fontSize = 14.sp)
            }
            Spacer(Modifier.width(12.dp))
            Ltr { Text(value, color = Theme.c.text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold) }
        }
        extra()
    }
}

/** UV ölçeği 0–11+: yeşilden mora renk geçişi, şu anki değerde nokta */
@Composable
private fun UvBar(uv: Double) {
    val dot = Theme.c.text
    val ring = Theme.c.surface
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val y = size.height / 2
        val h = 6.dp.toPx()
        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF3FAE49), Color(0xFFF2C12E), Color(0xFFF08A24), Color(0xFFE5402A), Color(0xFF8E3FA8))),
            Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
        val x = (uv.coerceIn(0.0, 11.0) / 11.0 * size.width).toFloat().coerceIn(7.dp.toPx(), size.width - 7.dp.toPx())
        drawCircle(ring, 7.dp.toPx(), Offset(x, y))
        drawCircle(dot, 5.dp.toPx(), Offset(x, y))
    }
}

/** Pusula: K, D, G, B harfleri ve rüzgârın gittiği yönü gösteren ok (gelen yön + 180°) */
@Composable
private fun WindCompass(fromDeg: Double) {
    val line = Theme.c.line
    val accent = Theme.c.accent
    val letters = listOf(0, 2, 4, 6).map { L("weather.compass.$it").take(1) }
    val muted = Theme.c.muted
    androidx.compose.foundation.layout.Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(110.dp)) {
            val r = size.minDimension / 2 - 2.dp.toPx()
            drawCircle(line, r, center, style = Stroke(2.dp.toPx()))
            for (i in 0 until 36) rotate(i * 10f) {
                val len = if (i % 9 == 0) 8.dp.toPx() else 4.dp.toPx()
                drawLine(line, Offset(center.x, center.y - r), Offset(center.x, center.y - r + len), 1.5f.dp.toPx())
            }
            rotate((fromDeg + 180).toFloat()) {
                val tip = Offset(center.x, center.y - r + 14.dp.toPx())
                val tail = Offset(center.x, center.y + r - 14.dp.toPx())
                drawLine(accent, tail, tip, 3.dp.toPx())
                val p = Path().apply {
                    moveTo(tip.x, tip.y - 4.dp.toPx())
                    lineTo(tip.x - 7.dp.toPx(), tip.y + 8.dp.toPx())
                    lineTo(tip.x + 7.dp.toPx(), tip.y + 8.dp.toPx())
                    close()
                }
                drawPath(p, accent)
            }
        }
        Text(letters[0], Modifier.align(Alignment.TopCenter), color = muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(letters[1], Modifier.align(Alignment.CenterEnd), color = muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(letters[2], Modifier.align(Alignment.BottomCenter), color = muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(letters[3], Modifier.align(Alignment.CenterStart), color = muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
