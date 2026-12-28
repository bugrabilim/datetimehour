package tr.bumba.time

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import tr.bumba.time.core.Nature
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/** Satranç saati (4 Kasım 2026; 25 Aralık 2026 sadeleştirmesinde uygulamada kalan tek site aracı, patronun kararı) */

/** Kısa bip sesleri (satranç, sınav, sınıf): AudioTrack ile üretilir, dosya yok */
private object Beep {
    fun play(freq: Double, ms: Int, vol: Float = 0.35f, repeat: Int = 1, gapMs: Int = 120) {
        Thread {
            runCatching {
                val rate = 44100
                val one = rate * ms / 1000
                val gap = rate * gapMs / 1000
                val buf = ShortArray((one + gap) * repeat)
                for (r in 0 until repeat) for (i in 0 until one) {
                    val env = minOf(1.0, i / 200.0) * minOf(1.0, (one - i) / 400.0)
                    buf[r * (one + gap) + i] = (sin(2 * Math.PI * freq * i / rate) * env * vol * Short.MAX_VALUE).toInt().toShort()
                }
                val t = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(buf.size * 2).build()
                t.write(buf, 0, buf.size)
                t.play()
                Thread.sleep((buf.size * 1000L / rate) + 100)
                t.release()
            }
        }.start()
    }

    fun chime() { play(880.0, 250); Handler(Looper.getMainLooper()).postDelayed({ play(1318.5, 400, 0.3f) }, 180) }
}

@Composable
private fun KeepOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    Text(text, Modifier.clip(RoundedCornerShape(50)).background(if (on) Theme.c.accent else Theme.c.surface2).clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 8.dp), color = if (on) Theme.c.bg else Theme.c.text, fontSize = 14.sp)
}

@Composable
private fun Note(text: String) = Text(text, color = Theme.c.muted, fontSize = 12.sp)

/* ---------- Satranç saati ---------- */

@Composable
fun ChessClockScreen() {
    val presets = listOf(1 to 0, 3 to 0, 3 to 2, 5 to 0, 5 to 3, 10 to 0, 15 to 10, 30 to 0)
    var mins by remember { mutableIntStateOf(5) }
    var inc by remember { mutableIntStateOf(0) }
    var custom by remember { mutableStateOf(false) }
    val time = remember { mutableStateListOf(5 * 60_000L, 5 * 60_000L) } // 0 beyaz, 1 siyah
    val moves = remember { mutableStateListOf(0, 0) }
    var turn by remember { mutableIntStateOf(-1) }
    var running by remember { mutableStateOf(false) }
    var flag by remember { mutableIntStateOf(-1) }
    var last by remember { mutableLongStateOf(0L) }
    fun setup() {
        time[0] = mins * 60_000L; time[1] = mins * 60_000L; moves[0] = 0; moves[1] = 0
        turn = -1; running = false; flag = -1
    }
    fun step() {
        if (!running || turn < 0) return
        val now = System.nanoTime() / 1_000_000
        time[turn] -= now - last
        last = now
        if (time[turn] <= 0) { time[turn] = 0; flag = turn; running = false; Beep.play(988.0, 250, repeat = 3, gapMs = 100) }
    }
    fun press(side: Int) {
        if (flag >= 0) return
        if (turn < 0) { turn = 1 - side; running = true; last = System.nanoTime() / 1_000_000; Beep.play(1200.0, 50, 0.2f); return }
        if (!running || turn != side) return
        step(); if (flag >= 0) return
        time[side] += inc * 1000L; moves[side]++; turn = 1 - side; last = System.nanoTime() / 1_000_000
        Beep.play(1200.0, 50, 0.2f)
    }
    LaunchedEffect(running) { while (running) { step(); delay(50) } }
    KeepOn(running)
    fun fmt(ms: Long): String {
        val v = maxOf(0L, ms)
        if (v < 10_000) return String.format(Locale.US, "%.1f", floor(v / 100.0) / 10)
        val s = ceil(v / 1000.0).toLong()
        val h = s / 3600
        val m = (s % 3600) / 60
        return (if (h > 0) "$h:%02d".format(Locale.US, m) else "%02d".format(Locale.US, m)) + ":%02d".format(Locale.US, s % 60)
    }
    @Composable
    fun Side(side: Int, modifier: Modifier) {
        val active = turn == side && flag < 0
        val bg = when { flag == side -> Color(0xFFC92A2A); active -> Theme.c.accent; else -> Theme.c.surface2 }
        val fg = if (active || flag == side) Theme.c.bg else Theme.c.text
        Box(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(bg).clickable { press(side) }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(L(if (side == 0) "chess.white" else "chess.black"), color = fg, fontSize = 15.sp)
                Text(fmt(time[side]), color = fg, fontSize = 64.sp, fontWeight = FontWeight.Light)
                Text(if (moves[side] > 0) T("chess.moves", moves[side]) else " ", color = fg.copy(alpha = 0.8f), fontSize = 13.sp)
                if (flag == side) Text(T("chess.flag", L(if (side == 0) "chess.white" else "chess.black")), color = fg, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Karşıdaki oyuncu için siyahın saati ters döner
        Side(1, Modifier.weight(1f).rotate(180f))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            for ((m, i) in presets) Pill("$m + $i", !custom && mins == m && inc == i) { custom = false; mins = m; inc = i; setup() }
            Pill(L("chess.custom"), custom) { custom = true }
        }
        if (custom) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(mins.toString(), { v -> v.toIntOrNull()?.let { mins = it.coerceIn(1, 180); setup() } }, Modifier.weight(1f),
                label = { Text(L("chess.minutes")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(inc.toString(), { v -> v.toIntOrNull()?.let { inc = it.coerceIn(0, 60) } }, Modifier.weight(1f),
                label = { Text(L("chess.increment")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundButton(L(if (running) "chess.pause" else "chess.resume"), false, Modifier.weight(1f)) {
                if (turn < 0 || flag >= 0) return@RoundButton
                if (running) { step(); running = false } else { last = System.nanoTime() / 1_000_000; running = true }
            }
            RoundButton(L("chess.reset"), false, Modifier.weight(1f)) { setup() }
        }
        Side(0, Modifier.weight(1f))
        if (turn < 0) Note(L("chess.appHint"))
    }
}
