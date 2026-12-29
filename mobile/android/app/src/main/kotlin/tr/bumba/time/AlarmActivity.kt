package tr.bumba.time

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Çalan alarm ekranı: kilit ekranının üstünde açılır, ekranı yakar. Kapat (bildirim ve ses kapanır) ya da
 * alarmın erteleme süresi kadar ertele (yalnız alarmlarda, süre 0 değilse). Ses bildirim kanalından gelir.
 * Alarm kapatılınca "günaydın" kartı (iOS'taki MorningCard): selam, tarih, bugünün havası, sıradaki vakit, özel günler.
 */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ID) ?: run { finish(); return }
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: L("tools.alarm.defaultLabel")
        val kind = intent.getStringExtra(AlarmScheduler.EXTRA_KIND) ?: "alarm"
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // 27 Aralık 2026 (iOS ile eşitleme; iPhone'da alarm Apple'ın sistem ekranında çalar): kaydırarak durdurma, duvar
        // kâğıdı, sallayınca erteleme, el feneri, ses/güç tuşu ve geri tuşunun kapatılması kalktı. Ekranda yalnız Durdur
        // (ya da kapatma görevi) ve Ertele.
        setContent {
            AppTheme {
                var morning by remember { mutableStateOf(false) }
                val alarm = remember { if (kind == "alarm") AlarmItem.find(id) else null }
                if (morning) {
                    MorningCard(alarm?.link.orEmpty()) { finish() }
                    return@AppTheme
                }
                val now = rememberNow()
                // Kapatınca: uyku düzeni kaydı (2. analiz #47) ve günaydın kartı
                fun dismissed() {
                    SoundService.stop(this@AlarmActivity, "prealarm")
                    if (kind != "alarm") { finish(); return }
                    SleepLog.recordWake()
                    morning = true
                }
                val snoozeMin = AlarmScheduler.snoozeMinutes(id, kind)
                fun doSnooze() {
                    AlarmScheduler.snooze(this@AlarmActivity, id, title)
                    finish()
                }
                Column(
                    Modifier.fillMaxSize().background(Theme.c.bg).verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Alarm, null, tint = Theme.c.accent, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(16.dp))
                    Ltr {
                        Text(Fmt.bare(now.atZone(ZoneId.systemDefault())), color = Theme.c.ink, fontSize = 72.sp,
                            fontWeight = FontWeight.Bold, style = Tnum)
                    }
                    Text(title, color = Theme.c.text, fontSize = 24.sp, textAlign = TextAlign.Center)
                    Text(L("tools.alarm.ringing"), color = Theme.c.muted, fontSize = 15.sp)
                    Spacer(Modifier.height(40.dp))
                    // Kapatma görevi (rakip analizi #13): görev yapılınca alarm susar
                    val item = alarm
                    if (item != null && item.effectiveTask != "none") {
                        WakeTaskPanel(item) {
                            BadgeStore.hit(Badge.UYANIK)
                            AlarmScheduler.stop(this@AlarmActivity, id)
                            dismissed()
                        }
                    } else {
                        RoundButton(L("tools.alarm.stop"), true, Modifier.fillMaxWidth()) {
                            AlarmScheduler.stop(this@AlarmActivity, id)
                            dismissed()
                        }
                    }
                    // Erteleme kapalıysa ya da sınır dolduysa düğme yok
                    if (snoozeMin > 0) {
                        Spacer(Modifier.height(12.dp))
                        RoundButton(T("alarm.snoozeFor", snoozeMin), false, Modifier.fillMaxWidth()) { doSnooze() }
                    }
                }
            }
        }
    }
}

/** Selam (saate göre) */
fun greeting(hour: Int): String = L(
    when (hour) {
        in 5..10 -> "morning.good"
        in 11..16 -> "morning.day"
        in 17..21 -> "morning.evening"
        else -> "morning.night"
    },
)

/** Günaydın kartı: hava Open-Meteo'dan (atıf altta), vakit ve özel günler telefonda hesaplanır */
@Composable
fun MorningCard(link: String = "", onDone: () -> Unit) {
    val place = AppPlace.current()
    val now = remember { Instant.now() }
    val today = place.today(now)
    var weather by remember { mutableStateOf(WeatherCache.cached(place.lat, place.lon)) }
    LaunchedEffect(place.id) { weather = runCatching { WeatherCache.weather(place.lat, place.lon) }.getOrNull() ?: weather }
    // Takvimin ülke ve tür seçimiyle (9 Kasım 2026: dini günler yalnız Vakitler açıkken varsayılan)
    val events = calEvents(LocalDate.now()).map { it.name }.distinct()
    Column(
        Modifier.fillMaxSize().background(Theme.c.bg).verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(greeting(now.atZone(ZoneId.systemDefault()).hour), color = Theme.c.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text(Fmt.longDate(LocalDate.now()), color = Theme.c.muted, fontSize = 16.sp)
        // Müziği aç (soru 27): alarmın bağlantısı Spotify, YouTube ya da radyo uygulamasında açılır
        if (link.isNotEmpty()) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            RoundButton(L("alarm.link.open"), true, "music", Modifier.fillMaxWidth()) { MusicLink.open(ctx, link) }
        }
        weather?.daily?.firstOrNull { it.date == today }?.let { day ->
            val code = WeatherCode.of(day.code)
            AppCard {
                Text(L("weather.h1"), color = Theme.c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherIcon(code, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(code.label, color = Theme.c.text, fontSize = 17.sp)
                        Text("${Units.temp(day.max)} / ${Units.temp(day.min)}", color = Theme.c.muted, fontSize = 15.sp)
                    }
                }
                WeatherAttribution(Modifier.fillMaxWidth().padding(top = 6.dp))
            }
        }
        // Sıradaki vakit yalnız Vakitler açıkken (9 Kasım 2026, Müslüman olmayanlar raporu A5)
        if (Features.isOn(Tab.PRAYER)) place.next(now)?.let { next ->
            AppCard {
                Text(L("home.item.next"), color = Theme.c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("${next.prayer.title} ${Fmt.hm(next.at, place.zone)}", color = Theme.c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        // Bugünün özel günleri ve telefondaki takvimlerin etkinlikleri (2. analiz #144)
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val mine = remember { DeviceCalendar.reload(ctx); DeviceCalendar.events(ctx, java.time.YearMonth.now())[LocalDate.now()].orEmpty() }
        if (events.isNotEmpty() || mine.isNotEmpty()) {
            AppCard {
                Text(L("morning.today"), color = Theme.c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                for (e in events) Text(e, color = Theme.c.text, fontSize = 16.sp)
                for (e in mine) Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(e.color, CircleShape))
                    Text("  " + e.title, Modifier.weight(1f), color = Theme.c.text, fontSize = 16.sp)
                    Text(if (e.allDay) L("calendar.allDay") else Fmt.hm(e.begin, java.time.ZoneId.systemDefault()), color = Theme.c.muted, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        RoundButton(L("common.done"), true, Modifier.fillMaxWidth(), onDone)
    }
}
