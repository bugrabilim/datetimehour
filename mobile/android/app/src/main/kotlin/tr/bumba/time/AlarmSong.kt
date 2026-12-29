package tr.bumba.time

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.util.UUID

/**
 * Telefondaki şarkıyla alarm (27 Aralık 2026, iOS ile eşitleme; iOS'taki AlarmMusic'in karşılığı, Spotify/YouTube
 * bağlantısının yerine). Kişi Dosyalar'dan bir ses dosyası seçer (sistem seçicisi; izin istemez), dosya uygulamanın kendi
 * klasörüne kopyalanır (files/alarm-music/<anahtar>), kaydırıcıyla 30 saniyelik bölümün başı seçilir ve dinlenir. Alarm
 * çalınca AlarmRingService bu bölümü döngüde çalar (iPhone'da da bölüm 30 sn). Şarkı telefonda kalır, hiçbir yere gitmez.
 */
object AlarmSong {
    const val LENGTH_MS = 30_000

    fun dir(c: Context): File = File(c.filesDir, "alarm-music").apply { mkdirs() }
    fun file(c: Context, key: String): File? = if (key.isEmpty()) null else File(dir(c), key).takeIf { it.exists() }

    /** Seçilen dosyayı uygulamanın klasörüne kopyalar; anahtar ve görünen ad */
    fun copy(c: Context, uri: Uri): Pair<String, String>? = runCatching {
        val name = c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur ->
            if (cur.moveToFirst()) cur.getString(0) else null
        } ?: L("alarm.music")
        val key = UUID.randomUUID().toString().take(8)
        c.contentResolver.openInputStream(uri)!!.use { input -> File(dir(c), key).outputStream().use { input.copyTo(it) } }
        key to name.substringBeforeLast('.')
    }.getOrNull()

    /** Süre (ms); okunamazsa null (dosya ses değil) */
    fun duration(c: Context, key: String): Long? = runCatching {
        val f = file(c, key) ?: return null
        MediaMetadataRetriever().use { r ->
            r.setDataSource(f.path)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
        }
    }.getOrNull()?.takeIf { it > 0 }

    /** Hiçbir alarmın kullanmadığı kopyaları siler (son 30 dakikadakiler kalır: düzenleyici henüz kaydetmemiş olabilir) */
    fun cleanup(c: Context, items: List<AlarmItem>) {
        val used = items.map { it.music }.toSet()
        val cutoff = System.currentTimeMillis() - 30 * 60_000L
        dir(c).listFiles()?.forEach { if (it.name !in used && it.lastModified() < cutoff) it.delete() }
    }

    fun mmss(ms: Long): String { val s = (ms / 1000).toInt(); return "%d:%02d".format(s / 60, s % 60) }
}

/** Alarm düzenleyicisindeki "Müzik" satırı: seçili şarkı, Dosyalardan seç, kaldır (iOS'taki AlarmMusicSection) */
@Composable
fun AlarmSongRow(key: String, name: String, showNote: Boolean = true, onChange: (String, String, Int) -> Unit) {
    val context = LocalContext.current
    var trim by remember { mutableStateOf<Pair<String, String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val copied = AlarmSong.copy(context, uri)
        if (copied == null || AlarmSong.duration(context, copied.first) == null) {
            copied?.let { AlarmSong.file(context, it.first)?.delete() }
            error = L("alarm.music.unreadable")
        } else { error = null; trim = copied }
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(L("alarm.music"), Modifier.weight(1f), color = Theme.c.text, fontSize = 15.sp)
            Text(if (key.isEmpty()) L("alarm.music.none") else name, color = Theme.c.text, fontSize = 15.sp, maxLines = 1)
        }
        Text(L("alarm.music.files"), Modifier.fillMaxWidth().clickable { pick.launch(arrayOf("audio/*")) }.padding(vertical = 8.dp),
            color = Theme.c.accent, fontSize = 15.sp)
        if (key.isNotEmpty()) Text(L("alarm.music.clear"), Modifier.fillMaxWidth().clickable { onChange("", "", 0) }.padding(vertical = 8.dp),
            color = Theme.c.err, fontSize = 15.sp)
        error?.let { Text(it, color = Theme.c.err, fontSize = 12.sp) }
        if (showNote) Text(L("alarm.music.noteAll"), color = Theme.c.muted, fontSize = 12.sp)
    }
    trim?.let { (k, n) ->
        AlarmSongTrimDialog(k, n, onSave = { start -> trim = null; onChange(k, n, start) },
            onCancel = { trim = null; AlarmSong.file(context, k)?.delete() })
    }
}

/** Bölümün başını seçme ve dinleme */
@Composable
private fun AlarmSongTrimDialog(key: String, name: String, onSave: (Int) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val total = remember(key) { AlarmSong.duration(context, key) ?: 0L }
    val maxStart = (total - AlarmSong.LENGTH_MS).coerceAtLeast(0L)
    var start by remember { mutableStateOf(0f) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun stop() { runCatching { player?.release() }; player = null }
    fun play() {
        stop()
        val f = AlarmSong.file(context, key) ?: return
        player = runCatching { MediaPlayer().apply { setDataSource(f.path); prepare(); seekTo((start * 1000).toInt()); start() } }.getOrNull()
    }
    DisposableEffect(Unit) { onDispose { stop() } }
    AlertDialog(
        onDismissRequest = { stop(); onCancel() },
        title = { Text(L("alarm.music")) },
        text = {
            Column {
                Text(name, color = Theme.c.text, fontSize = 16.sp)
                if (maxStart > 0) {
                    val from = (start * 1000).toLong()
                    Ltr { Text(T("alarm.music.start", AlarmSong.mmss(from), AlarmSong.mmss(minOf(total, from + AlarmSong.LENGTH_MS))), color = Theme.c.text, fontSize = 14.sp, style = Tnum) }
                    Ltr { Slider(start, { start = it.toInt().toFloat(); if (player != null) play() }, valueRange = 0f..(maxStart / 1000f)) }
                }
                TextButton(onClick = { if (player == null) play() else stop() }) {
                    Text(L(if (player == null) "alarm.music.listen" else "alarm.music.stop"), color = Theme.c.accent)
                }
                Text(L("alarm.music.trimNote"), color = Theme.c.muted, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { stop(); onSave(start.toInt()) }) { Text(L("alarm.music.save"), color = Theme.c.accent) } },
        dismissButton = { TextButton(onClick = { stop(); onCancel() }) { Text(L("alarm.cancel"), color = Theme.c.muted) } },
    )
}
