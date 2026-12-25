package tr.bumba.time

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Ezan sesi (25 Aralık 2026, patronun bildirimi: bildirim yukarı kalkınca ezan yarıda kesiliyordu). Bildirim kanalının
 * sesi sistemin elindedir; bildirim üstten inip geri kalkınca ya da bildirim alanı açılınca Android sesi keser. Ezan bu
 * yüzden bildirimden bağımsız, ön plan hizmetinde (tür mediaPlayback) sonuna kadar çalar; bildirim sessiz kanaldan gelir
 * ve "Ezanı durdur" düğmesi taşır. Telefon sessiz ya da Rahatsız Etmeyin'deyse hizmet başlatılmaz (NotificationSounds.
 * canPlayNow). Bitince hizmet kapanır, bildirim kalır. Başlatılamazsa PrayerNotifier eski yola (kanal sesi) döner.
 */
class AdhanService : Service() {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var note: (() -> android.app.Notification)? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish()
            return START_NOT_STICKY
        }
        val prayer = tr.bumba.time.core.Prayer.entries.firstOrNull { it.key == intent?.getStringExtra("prayer") }
        val at = intent?.getLongExtra("at", 0L) ?: 0L
        if (prayer == null || at == 0L) {
            stopSelf()
            return START_NOT_STICKY
        }
        release()
        val lead = intent!!.getIntExtra("lead", 0)
        val instant = java.time.Instant.ofEpochMilli(at)
        val n = PrayerNotifier.build(this, PrayerNotifier.CHANNEL_ADHAN, prayer, instant, lead, stopAction = true)
        note = { PrayerNotifier.build(this, PrayerNotifier.CHANNEL_ADHAN, prayer, instant, lead, stopAction = false) }
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            else startForeground(NOTE_ID, n)
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        val voice = intent.getStringExtra("voice") ?: "azeez"
        val res = if (voice == "medina") R.raw.ezan_medina else R.raw.ezan
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val am = getSystemService(AudioManager::class.java)
        if (am != null && Build.VERSION.SDK_INT >= 26) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { change ->
                    // Telefon görüşmesi gibi kalıcı kayıpta ezan susar
                    if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) finish()
                }.build()
            focus = req
            am.requestAudioFocus(req)
        }
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(this@AdhanService, Uri.parse("android.resource://$packageName/$res"))
                setOnCompletionListener { finish() }
                setOnErrorListener { _, _, _ -> finish(); true }
                prepare()
                start()
            }
        }.getOrNull()
        if (player == null) finish()
        return START_NOT_STICKY
    }

    /** Ses durur; bildirim bildirim alanında kalır (hizmetten ayrılır) */
    private fun finish() {
        release()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_DETACH) else @Suppress("DEPRECATION") stopForeground(false)
        // Durdur düğmesi olmayan aynı bildirim, sessiz kanalda yerini alır
        runCatching {
            val n = note?.invoke()
            if (n != null) NotificationManagerCompat.from(this).notify(NOTE_ID, n)
        }
        stopSelf()
    }

    private fun release() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        focus?.let { f -> runCatching { getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(f) } }
        focus = null
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "tr.bumba.time.ADHAN_STOP"
        /** Hizmetin bildirimi: vakit bildirimi bu kimlikle görünür (aynı anda tek ezan) */
        const val NOTE_ID = 7_400

        /** Ezanı hizmette başlatır; başaramazsa false (PrayerNotifier kanal sesine döner) */
        fun start(context: Context, prayer: String, at: Long, lead: Int, voice: String): Boolean = runCatching {
            ContextCompat.startForegroundService(context, Intent(context, AdhanService::class.java)
                .putExtra("prayer", prayer).putExtra("at", at).putExtra("lead", lead).putExtra("voice", voice))
            true
        }.getOrDefault(false)

        fun stopIntent(context: Context): Intent = Intent(context, AdhanService::class.java).setAction(ACTION_STOP)
    }
}
