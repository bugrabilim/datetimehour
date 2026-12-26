package tr.bumba.time

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tr.bumba.time.core.Outdoor
import java.time.Instant

/**
 * Hava sekmesine ekler (2. analiz #107, #111, #113, #114): saatlik eğri (sıcaklık, hissedilen, yağış, rüzgâr; dokununca
 * saat ayrıntısı), gün ayrıntısı penceresi, dışarıdaki işlere uygunluk, 3 saatlik meteogram, model karşılaştırma,
 * hava kalitesi ve polen. Veriler Open-Meteo'dan (Weather.kt); kurallar ortak çekirdekte (core/Outdoor.kt).
 */
private val RAIN_BLUE = Color(0xFF1E88E5)

/** Saatlik eğri: çiplerle ölçü seçilir, eğriye dokununca o saatin ayrıntısı */
@Composable
fun HourlyChart(d: WeatherData) {
    // Apple Hava'daki saatlik şerit (27 Aralık 2026, patronun isteği): saat, simge, yağış ihtimali ve seçilen ölçü (sıcaklık,
    // yağış, rüzgâr); gün doğumu ve batımı araya girer. Sağ üstte üç ölçü düğmesi.
    val now = Instant.now()
    val items = d.hourly.filter { it.at.isAfter(now.minusSeconds(3600)) }.take(24)
    if (items.size < 2) return
    var metric by remember { mutableIntStateOf(0) }
    val end = items.last().at
    val suns = d.daily.flatMap { listOfNotNull(it.sunrise?.let { t -> t to true }, it.sunset?.let { t -> t to false }) }
        .filter { it.first.isAfter(now) && it.first.isBefore(end) }
    // Sütunlar: saatler ve güneş olayları zamana göre
    val cols: List<Pair<Instant, Any>> = (items.map { it.at to (it as Any) } + suns.map { it.first to (it.second as Any) }).sortedBy { it.first }
    val labels = listOf(L("wx.temp"), L("weather.precipitation"), L("weather.wind"))
    val icons = listOf("cloud", "rain", "wind")
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(L("weather.hourlyHeading"), color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(labels[metric] + when (metric) { 0 -> if (Units.imperial) " (°F)" else " (°C)"; 1 -> " (%)"; else -> "" },
                    color = Theme.c.muted, fontSize = 13.sp)
            }
            Row(Modifier.background(Theme.c.surface2, RoundedCornerShape(50)).padding(3.dp)) {
                icons.forEachIndexed { i, n ->
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (i == metric) Theme.c.surface else Color.Transparent)
                        .clickable { metric = i }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        DuoIcon(n, 20.dp, if (i == metric) Theme.c.text else Theme.c.muted, label = labels[i])
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Ltr {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                cols.forEachIndexed { i, (at, v) ->
                    Column(Modifier.width(58.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val h = v as? WeatherData.Hour
                        Text(if (h != null && i == 0) L("weather.nowShort") else if (h != null && !Prefs.h12) at.atZone(d.zone).hour.toString().padStart(2, '0') else Fmt.time(at, d.zone),
                            color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                        Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (h != null) {
                                    WeatherIcon(WeatherCode.of(h.code), h.isDay, 30.dp)
                                    if (h.rain >= 20) Text(Fmt.percent(h.rain), color = RAIN_TEXT, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                } else LineIcon(if (v == true) "sunrise" else "sunset", 30.dp)
                            }
                        }
                        val bottom = when {
                            h == null -> L(if (v == true) "weather.sunrise" else "weather.sunset")
                            metric == 0 -> Units.temp(h.temp)
                            metric == 1 -> Fmt.percent(h.rain)
                            else -> Units.wind(h.wind)
                        }
                        Text(bottom, color = Theme.c.text, fontSize = if (h == null) 12.sp else 17.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Gün ayrıntısı: gündüz/gece, en yüksek/en düşük, yağış, UV, gün doğumu/batımı, rüzgâr, nem aralığı */
@Composable
fun DayDetailDialog(d: WeatherData, day: WeatherData.Day, onClose: () -> Unit) {
    val hours = d.hourly.filter { it.at.atZone(d.zone).toLocalDate() == day.date }
    val dayHours = hours.filter { it.isDay }
    val nightHours = hours.filter { !it.isDay }
    val hum = hours.mapNotNull { it.humidity.takeIf { v -> v >= 0 } }
    val compass = (0..7).map { L("weather.compass.$it") }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(L("common.done"), color = Theme.c.accent) } },
        title = { Text(Fmt.longDate(day.date), color = Theme.c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Hava verisi 3D simgeyle (8 Kasım 2026; metindeki emoji yerine)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherIcon(WeatherCode.of(day.code), true, 24.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(WeatherCode.of(day.code).label, color = Theme.c.text, fontSize = 16.sp)
                }
                Ltr { Text("↑ ${Units.temp(day.max)}   ↓ ${Units.temp(day.min)}", color = Theme.c.text, fontSize = 15.sp) }
                if (dayHours.isNotEmpty()) {
                    val c = dayHours.groupingBy { it.code }.eachCount().maxBy { it.value }.key
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L("wx.day") + ": ", color = Theme.c.muted, fontSize = 14.sp)
                        WeatherIcon(WeatherCode.of(c), true, 18.dp)
                        Text(" " + WeatherCode.of(c).label + " · " + Units.temp(dayHours.maxOf { it.temp }), color = Theme.c.muted, fontSize = 14.sp)
                    }
                }
                if (nightHours.isNotEmpty()) {
                    val c = nightHours.groupingBy { it.code }.eachCount().maxBy { it.value }.key
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L("wx.night") + ": ", color = Theme.c.muted, fontSize = 14.sp)
                        WeatherIcon(WeatherCode.of(c), false, 18.dp)
                        Text(" " + WeatherCode.of(c).label + " · " + Units.temp(nightHours.minOf { it.temp }), color = Theme.c.muted, fontSize = 14.sp)
                    }
                }
                Text(L("weather.rainChanceShort") + ": " + Fmt.percent(day.rain) + " · " + L("weather.precipitation") + ": " + Units.precip(day.precip),
                    color = Theme.c.muted, fontSize = 14.sp)
                if (day.windMax > 0) Text(L("wx.windMax") + ": " + Units.wind(day.windMax) + " · " + T("weather.windFrom", compass[tr.bumba.time.core.WeatherWords.compass8(day.windDir)]),
                    color = Theme.c.muted, fontSize = 14.sp)
                if (hum.isNotEmpty()) Text(L("weather.humidity") + ": " + Fmt.percent(Math.round(hum.min()).toInt()) + "–" + Fmt.percent(Math.round(hum.max()).toInt()),
                    color = Theme.c.muted, fontSize = 14.sp)
                Text(L("weather.uv") + ": " + Math.round(day.uv), color = Theme.c.muted, fontSize = 14.sp)
                Text(L("weather.sunrise") + " " + (day.sunrise?.let { Fmt.hm(it, d.zone) } ?: "–") + " · " +
                    L("weather.sunset") + " " + (day.sunset?.let { Fmt.hm(it, d.zone) } ?: "–"), color = Theme.c.muted, fontSize = 14.sp)
            }
        },
        containerColor = Theme.c.bg,
    )
}


/** Avrupa hava kalitesi endeksi renkleri (EEA): iyi … son derece kötü */
val AQI_COLORS = listOf(Color(0xFF50F0E6), Color(0xFF50CCAA), Color(0xFFF0E641), Color(0xFFFF5050), Color(0xFF960032), Color(0xFF7D2181))

/** Hava kalitesi ve polen kartı */
@Composable
fun AirCard(place: AppPlace) {
    val data by produceState<AirData?>(null, place.lat, place.lon) { value = AirCache.get(place.lat, place.lon) }
    val a = data ?: return
    val lv = Outdoor.aqiLevel(a.eaqi)
    AppCard {
        SectionTitle(L("aqi.title"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(AQI_COLORS[lv], CircleShape), contentAlignment = Alignment.Center) {
                Text("${Math.round(a.eaqi)}", color = if (lv >= 4) Color.White else Color(0xFF1A1A1A), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(L("aqi.lvl.$lv"), color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(L("aqi.index"), color = Theme.c.muted, fontSize = 12.sp)
            }
        }
        Ltr {
            Row(Modifier.fillMaxWidth()) {
                for ((n, v) in listOf("PM2.5" to a.pm25, "PM10" to a.pm10, "O₃" to a.ozone, "NO₂" to a.no2)) {
                    Column(Modifier.weight(1f)) {
                        Text(n, color = Theme.c.muted, fontSize = 12.sp)
                        Text(if (v.isNaN()) "–" else "${Math.round(v)}", color = Theme.c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("µg/m³", color = Theme.c.muted, fontSize = 10.sp)
                    }
                }
            }
        }
        val pol = a.pollen.filterValues { Outdoor.pollenLevel(it) > 0 }
        Text(L("aqi.pollen"), color = Theme.c.text, fontSize = if (AppFonts.serif) 19.sp else 18.sp, fontFamily = AppFonts.heading, fontWeight = FontWeight.Medium)
        if (pol.isEmpty()) Text(L("pollen.none"), color = Theme.c.muted, fontSize = 12.sp)
        else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((k, v) in pol) {
                val pl = Outdoor.pollenLevel(v)
                Text(L("pollen.$k") + " · " + L("pollen.lvl.$pl"),
                    Modifier.background(listOf(Theme.c.surface2, AQI_COLORS[1], AQI_COLORS[2], AQI_COLORS[3])[pl].copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    color = Theme.c.text, fontSize = 13.sp)
            }
        }
        Text(L("aqi.source"), color = Theme.c.muted, fontSize = 11.sp)
    }
}
