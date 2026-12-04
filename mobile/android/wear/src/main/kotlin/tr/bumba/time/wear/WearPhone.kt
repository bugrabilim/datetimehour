package tr.bumba.time.wear

import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.text.format.DateFormat
import androidx.concurrent.futures.ResolvableFuture
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.TypeBuilders
import androidx.wear.protolayout.expression.DynamicBuilders.DynamicInstant
import androidx.wear.protolayout.expression.DynamicBuilders.DynamicString
import androidx.wear.protolayout.expression.DynamicBuilders.DynamicInt32
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.data.TimeFormatComplicationText
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Saate bakınca görünenler (4 Aralık 2026, patronun isteği: "saatlerde widget olsun, uygulamayı açmadan saate bakınca
 * görsün"; seçim: saat + tarih + hava, sıradaki alarm, tarih ve gün, geri sayım). Sıradaki alarmlar ve geri sayımlar
 * telefondaki uygulamadan Google'ın Wearable veri katmanıyla gelir (telefon: WearSync.kt; sunucumuzdan geçmez);
 * telefon yoksa alarm komplikasyonu saatin kendi sıradaki alarmını gösterir.
 */

/** Telefondan gelen son veri ("wear" tercihlerinde "phone.json") */
object PhoneData {
    const val PATH = "/saattarih/state"
    private const val KEY = "phone.json"

    data class Item(val label: String, val at: Long)

    fun store(c: Context, json: String) {
        Wear.prefs.edit().putString(KEY, json).apply()
        // Komplikasyonlar hemen yenilensin
        for (cls in listOf(NextAlarmComplicationService::class.java, CountdownComplicationService::class.java)) {
            runCatching { ComplicationDataSourceUpdateRequester.create(c, ComponentName(c, cls)).requestUpdateAll() }
        }
    }

    /** Saat açılınca telefonun son verisi bir kez alınır (dinleyici kaçırdıysa) */
    fun fetch(c: Context) {
        runCatching {
            Wearable.getDataClient(c).dataItems.addOnSuccessListener { buf ->
                buf.firstOrNull { it.uri.path == PATH }?.let { DataMapItem.fromDataItem(it).dataMap.getString("json") }?.let { store(c, it) }
                buf.release()
            }
        }
    }

    private fun list(name: String): List<Item> = runCatching {
        val a = JSONObject(Wear.prefs.getString(KEY, "{}")!!).optJSONArray(name) ?: return emptyList()
        (0 until a.length()).map { a.getJSONArray(it).let { r -> Item(r.getString(0), r.getLong(1)) } }
    }.getOrDefault(emptyList())

    /** Sıradaki alarm: telefondan gelen; yoksa saatin kendi alarmı (başka uygulamanın da olabilir) */
    fun nextAlarm(c: Context, now: Long = System.currentTimeMillis()): Item? =
        list("alarms").firstOrNull { it.at > now }
            ?: c.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime?.let { Item("", it) }

    /** En yakın geri sayım (hedef gününün sonuna kadar gösterilir: "Bugün") */
    fun nextCountdown(now: Long = System.currentTimeMillis()): Item? =
        list("cds").firstOrNull { it.at > now - 86_400_000L }
}

/** Telefondaki uygulama veri gönderince (alarm, geri sayım değişti) */
class PhoneDataService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        for (e in events) {
            if (e.dataItem.uri.path != PhoneData.PATH) continue
            DataMapItem.fromDataItem(e.dataItem).dataMap.getString("json")?.let { PhoneData.store(this, it) }
        }
    }
}

private fun plain(s: String) = PlainComplicationText.Builder(s).build()

private fun tap(c: android.app.Service) = android.app.PendingIntent.getActivity(
    c, 0, android.content.Intent(c, WearActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
)

/** Saatin kendi biçimi (12/24) */
private fun hourPattern(c: Context) = if (DateFormat.is24HourFormat(c)) "HH:mm" else "h:mm a"

/** Biçim kalıbında düz metin (tırnaklı) */
private fun literal(s: String) = "'" + s.replace("'", "''") + "'"

/** Komplikasyon: saat, tarih ve hava (uzun metin; saat ve tarih saat yüzünde canlı akar, hava 30 dk'da bir) */
class ClockWeatherComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type, 18, 2)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val place = Wear.place()
        val w = WearWeather.current(place.lat, place.lon)
        return data(request.complicationType, w?.first, w?.second ?: 2)
    }

    private fun data(type: ComplicationType, temp: Int?, code: Int): ComplicationData? {
        if (type != ComplicationType.LONG_TEXT) return null
        val wx = if (temp != null) "  ${WearWeather.icon(code)} $temp°" else ""
        val text = TimeFormatComplicationText.Builder(hourPattern(this) + literal(wx)).build()
        val title = TimeFormatComplicationText.Builder("EEE d MMM").build()
        return LongTextComplicationData.Builder(text, plain(Wear.text("watch.clockWeather.name")))
            .setTitle(title).setTapAction(tap(this)).build()
    }
}

/** Komplikasyon: tarih ve gün (kısa metinde gün sayısı ve haftanın günü, uzun metinde tam tarih ve hicri tarih) */
class DateComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type)
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = data(request.complicationType)

    private fun data(type: ComplicationType): ComplicationData? {
        val desc = plain(Wear.text("watch.date.name"))
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(TimeFormatComplicationText.Builder("d").build(), desc)
                .setTitle(TimeFormatComplicationText.Builder("EEE").build()).setTapAction(tap(this)).build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(TimeFormatComplicationText.Builder("EEEE d MMMM").build(), desc)
                .apply { Wear.hijriText(java.time.LocalDate.now())?.let { setTitle(plain(it)) } }
                .setTapAction(tap(this)).build()
            else -> null
        }
    }
}

/** Komplikasyon: sıradaki alarm (telefondan); kısa metinde saat, uzun metinde saat, ad ve kalan süre */
class NextAlarmComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type, PhoneData.Item("", System.currentTimeMillis() + 8 * 3_600_000L))
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = data(request.complicationType, PhoneData.nextAlarm(this))

    private fun data(type: ComplicationType, a: PhoneData.Item?): ComplicationData? {
        val name = Wear.text("watch.alarm.name")
        val hm = a?.let { DateTimeFormatter.ofPattern(hourPattern(this), Locale.forLanguageTag(Wear.lang)).format(Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault())) }
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(plain(hm ?: "–"), plain(hm?.let { "$name $it" } ?: Wear.text("watch.alarm.none")))
                .setTitle(plain("⏰")).setTapAction(tap(this)).build()
            ComplicationType.LONG_TEXT -> if (a == null || hm == null) {
                LongTextComplicationData.Builder(plain(Wear.text("watch.alarm.none")), plain(name)).setTitle(plain("⏰")).setTapAction(tap(this)).build()
            } else {
                LongTextComplicationData.Builder(
                    TimeDifferenceComplicationText.Builder(TimeDifferenceStyle.SHORT_DUAL_UNIT, CountDownTimeReference(Instant.ofEpochMilli(a.at))).build(),
                    plain("$name $hm"),
                ).setTitle(plain("⏰ $hm" + if (a.label.isNotEmpty()) " · ${a.label}" else "")).setTapAction(tap(this)).build()
            }
            else -> null
        }
    }
}

/** Komplikasyon: en yakın geri sayım (telefondan); kalan süre saat yüzünde kendiliğinden azalır */
class CountdownComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? = data(type, PhoneData.Item("🎂 " + Wear.text("watch.countdown.name"), System.currentTimeMillis() + 12 * 86_400_000L))
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? = data(request.complicationType, PhoneData.nextCountdown())

    private fun data(type: ComplicationType, cd: PhoneData.Item?): ComplicationData? {
        if (cd == null) {
            val none = plain(Wear.text("watch.countdown.none"))
            return when (type) {
                ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(plain("–"), none).setTitle(plain("⏳")).setTapAction(tap(this)).build()
                ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(none, none).setTapAction(tap(this)).build()
                else -> null
            }
        }
        val icon = cd.label.substringBefore(' ').ifEmpty { "⏳" }
        val left = { style: TimeDifferenceStyle -> TimeDifferenceComplicationText.Builder(style, CountDownTimeReference(Instant.ofEpochMilli(cd.at))).build() }
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(left(TimeDifferenceStyle.SHORT_SINGLE_UNIT), plain(cd.label))
                .setTitle(plain(icon)).setTapAction(tap(this)).build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(left(TimeDifferenceStyle.SHORT_DUAL_UNIT), plain(cd.label))
                .setTitle(plain(cd.label)).setTapAction(tap(this)).build()
            else -> null
        }
    }
}

/**
 * Kutucuk: saat (saatte canlı akar), tarih ve hava. Saat ve dakika ProtoLayout'un platform saatinden; tarih gece yarısı,
 * hava 30 dk'da bir yenilenir (Open-Meteo, hava komplikasyonuyla aynı önbellek).
 */
class ClockTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val future = ResolvableFuture.create<TileBuilders.Tile>()
        scope.launch {
            val place = Wear.place()
            val w = runCatching { WearWeather.current(place.lat, place.lon) }.getOrNull()
            future.set(tile(place, w))
        }
        return future
    }

    private fun tile(place: WPlace, w: Pair<Int, Int>?): TileBuilders.Tile {
        val zone = ZoneId.systemDefault()
        val now = java.time.ZonedDateTime.now(zone)
        val h24 = DateFormat.is24HourFormat(this)
        val t = DynamicInstant.platformTimeWithSecondsPrecision().atZone(zone)
        val two = DynamicInt32.IntFormatter.Builder().setMinIntegerDigits(2).build()
        val hour: DynamicString = if (h24) t.hour.format(two) else t.hour.plus(11).rem(12).plus(1).format()
        val clock = hour.concat(DynamicString.constant(":")).concat(t.minute.format(two))
        val shown = DateTimeFormatter.ofPattern(if (h24) "HH:mm" else "h:mm", Locale.ROOT).format(now)
        val time = LayoutElementBuilders.Text.Builder()
            .setText(TypeBuilders.StringProp.Builder(shown).setDynamicValue(clock).build())
            .setLayoutConstraintsForDynamicText(TypeBuilders.StringLayoutConstraint.Builder("00:00").build())
            .setFontStyle(font(40f, 0xFFF5F1E8.toInt(), bold = true))
            .build()
        val col = LayoutElementBuilders.Column.Builder().setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(time)
            .addContent(text(Wear.dayText(now), 14f, 0xFFF59E0B.toInt(), bold = true))
        if (w != null) {
            col.addContent(text("${WearWeather.icon(w.second)} ${w.first}°  ${Wear.text("weather.codes.${WearWeather.key(w.second)}")}", 13f, 0xFFF5F1E8.toInt()))
            col.addContent(text(place.name, 11f, 0xFFA8A29E.toInt()))
        }
        val root = LayoutElementBuilders.Box.Builder()
            .setModifiers(ModifiersBuilders.Modifiers.Builder()
                .setClickable(ModifiersBuilders.Clickable.Builder().setId("open")
                    .setOnClick(androidx.wear.protolayout.ActionBuilders.LaunchAction.Builder()
                        .setAndroidActivity(androidx.wear.protolayout.ActionBuilders.AndroidActivity.Builder()
                            .setPackageName(packageName).setClassName(WearActivity::class.java.name).build())
                        .build()).build())
                .build())
            .addContent(col.build()).build()
        // Gece yarısında (tarih) ya da en geç 30 dk sonra (hava)
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - System.currentTimeMillis() + 1000
        return TileBuilders.Tile.Builder().setResourcesVersion("1")
            .setFreshnessIntervalMillis(minOf(30 * 60_000L, maxOf(60_000L, midnight)))
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(root)).build()
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        ResolvableFuture.create<ResourceBuilders.Resources>().also { it.set(ResourceBuilders.Resources.Builder().setVersion("1").build()) }

    private fun font(size: Float, color: Int, bold: Boolean = false) = LayoutElementBuilders.FontStyle.Builder()
        .setSize(sp(size)).setColor(argb(color))
        .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL).build()

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = LayoutElementBuilders.Text.Builder()
        .setText(s).setMaxLines(1).setFontStyle(font(size, color, bold))
        .setModifiers(ModifiersBuilders.Modifiers.Builder().setPadding(ModifiersBuilders.Padding.Builder().setTop(dp(2f)).build()).build())
        .build()
}
