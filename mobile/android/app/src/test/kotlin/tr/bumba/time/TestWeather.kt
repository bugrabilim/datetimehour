package tr.bumba.time

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import org.json.JSONObject

/** Seçili yer için örnek hava durumu (Open-Meteo yanıtı biçiminde); dayOffset günlük tahmini ileri kaydırır */
internal fun seedTestWeather(current: Int = 2, wind: Double = 14.0, precip: Double = 0.0, cloud: Int = 60, dayOffset: Long = 0) {
    val now = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS)
    val hours = (0 until 48).map { now.plusHours(it.toLong()) }
    val days = (0 until 7).map { LocalDate.now().plusDays(it + dayOffset) }
    val codes = listOf(0, 1, 2, 3, 61, 80, 95)
    val o = JSONObject()
        .put("timezone", "Europe/Istanbul")
        .put("current", JSONObject().put("temperature_2m", 18.4).put("apparent_temperature", 17.2)
            .put("relative_humidity_2m", 64).put("wind_speed_10m", wind).put("wind_direction_10m", 40).put("cloud_cover", cloud)
            .put("pressure_msl", 1016.0).put("uv_index", 3.1).put("weather_code", current).put("is_day", 1).put("precipitation", precip)
            .put("wind_gusts_10m", wind * 1.8).put("visibility", 24000).put("dew_point_2m", 11.2))
        .put("hourly", JSONObject()
            .put("time", hours.map { it.toString() }.let { org.json.JSONArray(it) })
            .put("temperature_2m", org.json.JSONArray(hours.indices.map { 14 + 5 * kotlin.math.sin(it / 4.0) }))
            .put("weather_code", org.json.JSONArray(hours.indices.map { codes[it % codes.size] }))
            .put("precipitation_probability", org.json.JSONArray(hours.indices.map { (it * 7) % 60 }))
            .put("is_day", org.json.JSONArray(hours.map { if (it.hour in 7..18) 1 else 0 }))
            .put("wind_speed_10m", org.json.JSONArray(hours.indices.map { wind + (it % 5) * 2 }))
            .put("apparent_temperature", org.json.JSONArray(hours.indices.map { 13 + 5 * kotlin.math.sin(it / 4.0) }))
            .put("precipitation", org.json.JSONArray(hours.indices.map { if (it % 7 == 4) 1.4 else 0.0 }))
            .put("wind_gusts_10m", org.json.JSONArray(hours.indices.map { wind * 1.8 + it % 4 }))
            .put("wind_direction_10m", org.json.JSONArray(hours.indices.map { (it * 25) % 360 }))
            .put("relative_humidity_2m", org.json.JSONArray(hours.indices.map { 55 + (it % 6) * 5 }))
            .put("uv_index", org.json.JSONArray(hours.map { if (it.hour in 10..15) 5 else 0 }))
            .put("pressure_msl", org.json.JSONArray(hours.indices.map { 1016.0 - it * 0.6 })))
        .put("daily", JSONObject()
            .put("time", org.json.JSONArray(days.map { it.toString() }))
            .put("weather_code", org.json.JSONArray(codes))
            .put("temperature_2m_max", org.json.JSONArray(listOf(20, 21, 19, 17, 15, 18, 22)))
            .put("temperature_2m_min", org.json.JSONArray(listOf(12, 13, 12, 10, 9, 11, 13)))
            .put("precipitation_probability_max", org.json.JSONArray(listOf(5, 10, 20, 40, 80, 60, 10)))
            .put("precipitation_sum", org.json.JSONArray(listOf(0, 0.4, 1.2, 3.5, 12.0, 6.1, 0))))
    val place = AppPlace.current()
    WeatherCache.seed(place.lat, place.lon, WeatherCache.parse(o))
}
