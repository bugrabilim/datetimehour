package tr.bumba.time

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Yüzen saat (rakip analizi listesi #80; iOS'ta resim içinde resim): başka uygulamaların üstünde küçük, sürüklenebilir
 * saat penceresi (TYPE_APPLICATION_OVERLAY, "Diğer uygulamaların üzerinde göster" izniyle). Saat sistemin TextClock'uyla
 * kendi işler; pencere ön plan hizmetinde durur (bildirimde "Kapat"). Konum `float.x`/`float.y`.
 */
class FloatingClockService : Service() {
    private var view: android.view.View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureChannel(this)
        val n = notification()
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(ID, n)
        if (view == null) show()
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun show() {
        val wm = getSystemService(WindowManager::class.java) ?: return
        val dp = resources.displayMetrics.density
        // Görünüm seçimi (29 Aralık 2026, patronun isteği): analog, dijital, çevirmeli
        val clock = FloatClockView(this, FloatStyle.current).apply { contentDescription = L("float.title") }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Prefs.store.getInt("float.x", (16 * dp).toInt())
            y = Prefs.store.getInt("float.y", (120 * dp).toInt())
        }
        // Sürükleyerek taşınır; bırakınca konum saklanır
        var sx = 0f; var sy = 0f; var px = 0; var py = 0
        clock.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; px = params.x; py = params.y }
                MotionEvent.ACTION_MOVE -> {
                    params.x = px + (e.rawX - sx).toInt(); params.y = py + (e.rawY - sy).toInt()
                    runCatching { wm.updateViewLayout(clock, params) }
                }
                MotionEvent.ACTION_UP -> Prefs.store.edit().putInt("float.x", params.x).putInt("float.y", params.y).apply()
            }
            true
        }
        runCatching { wm.addView(clock, params); view = clock }
    }

    override fun onDestroy() {
        view?.let { v -> runCatching { getSystemService(WindowManager::class.java)?.removeView(v) } }
        view = null
        Prefs.store.edit().putBoolean(KEY, false).apply()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val stop = PendingIntent.getService(this, 7201, Intent(this, FloatingClockService::class.java).setAction(STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_clock)
            .setContentTitle(L("float.title"))
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, L("float.stop"), stop)
            .setContentIntent(stop)
            .build()
    }

    companion object {
        const val KEY = "float.on"
        private const val ID = 7202
        private const val CHANNEL = "float"
        private const val STOP = "tr.bumba.time.FLOAT_STOP"

        fun start(c: Context) {
            Prefs.store.edit().putBoolean(KEY, true).apply()
            runCatching { ContextCompat.startForegroundService(c, Intent(c, FloatingClockService::class.java)) }
        }

        fun stop(c: Context) {
            Prefs.store.edit().putBoolean(KEY, false).apply()
            c.stopService(Intent(c, FloatingClockService::class.java))
        }

        private fun ensureChannel(c: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = c.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) != null) return
            nm.createNotificationChannel(NotificationChannel(CHANNEL, L("float.channel"), NotificationManager.IMPORTANCE_LOW))
        }
    }
}

/** Yüzen saatin görünümü (`float.style`): analog, dijital (varsayılan), çevirmeli */
object FloatStyle {
    const val KEY = "float.style"
    val ALL = listOf("analog", "digital", "flip")
    val current: String get() = Prefs.store.getString(KEY, "digital")!!.takeIf { it in ALL } ?: "digital"
}

/** Yüzen saatin kendi çizimi (Compose servis penceresinde yaşam döngüsü istediği için düz View); saniyede bir yenilenir */
class FloatClockView(c: Context, private val style: String) : android.view.View(c) {
    private val dp = resources.displayMetrics.density
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val bg = 0xCC1B1F27.toInt()
    private val tick = object : Runnable {
        override fun run() { invalidate(); postDelayed(this, 1000 - System.currentTimeMillis() % 1000) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(tick) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

    private val h24: Boolean get() = !Prefs.h12

    override fun onMeasure(w: Int, h: Int) {
        val (ww, hh) = when (style) {
            "analog" -> 96 to 96
            "flip" -> (if (h24) 156 else 176) to 64
            else -> (if (h24) 132 else 168) to 44
        }
        setMeasuredDimension((ww * dp).toInt(), (hh * dp).toInt())
    }

    override fun onDraw(cv: android.graphics.Canvas) {
        val t = java.time.LocalTime.now()
        val w = width.toFloat(); val h = height.toFloat()
        paint.style = android.graphics.Paint.Style.FILL
        when (style) {
            "analog" -> {
                val cx = w / 2; val cy = h / 2; val r = minOf(w, h) / 2 - 2 * dp
                paint.color = bg; cv.drawCircle(cx, cy, r, paint)
                paint.color = 0xFFFFFFFF.toInt()
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0)
                    val o = r * 0.88f; val inner = r * (if (i % 3 == 0) 0.72f else 0.78f)
                    paint.strokeWidth = (if (i % 3 == 0) 2.5f else 1.5f) * dp
                    cv.drawLine(cx + (inner * Math.sin(a)).toFloat(), cy - (inner * Math.cos(a)).toFloat(),
                        cx + (o * Math.sin(a)).toFloat(), cy - (o * Math.cos(a)).toFloat(), paint)
                }
                paint.strokeCap = android.graphics.Paint.Cap.ROUND
                fun hand(deg: Double, len: Float, width: Float, color: Int) {
                    val a = Math.toRadians(deg)
                    paint.color = color; paint.strokeWidth = width * dp
                    cv.drawLine(cx, cy, cx + (len * Math.sin(a)).toFloat(), cy - (len * Math.cos(a)).toFloat(), paint)
                }
                hand((t.hour % 12 + t.minute / 60.0) * 30, r * 0.5f, 4f, 0xFFFFFFFF.toInt())
                hand((t.minute + t.second / 60.0) * 6, r * 0.74f, 3f, 0xFFFFFFFF.toInt())
                hand(t.second * 6.0, r * 0.8f, 1.5f, 0xFFF08C3A.toInt())
                paint.color = 0xFFF08C3A.toInt(); cv.drawCircle(cx, cy, 3 * dp, paint)
            }
            "flip" -> {
                val hh = if (h24) t.hour else (t.hour % 12).let { if (it == 0) 12 else it }
                val parts = listOf("%02d".format(hh), "%02d".format(t.minute))
                val gap = 6 * dp
                val cw = (w - gap) / 2
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textAlign = android.graphics.Paint.Align.CENTER
                parts.forEachIndexed { i, p ->
                    val l = i * (cw + gap)
                    paint.color = 0xF01B1F27.toInt()
                    cv.drawRoundRect(l, 0f, l + cw, h, 10 * dp, 10 * dp, paint)
                    paint.color = 0xFFFFFFFF.toInt(); paint.textSize = h * 0.62f
                    cv.drawText(p, l + cw / 2, h / 2 - (paint.descent() + paint.ascent()) / 2, paint)
                    paint.color = 0x66000000; paint.strokeWidth = 1.5f * dp
                    cv.drawLine(l, h / 2, l + cw, h / 2, paint)
                }
            }
            else -> {
                paint.color = bg
                cv.drawRoundRect(0f, 0f, w, h, 18 * dp, 18 * dp, paint)
                val txt = if (h24) "%02d:%02d:%02d".format(t.hour, t.minute, t.second)
                    else "%d:%02d:%02d %s".format((t.hour % 12).let { if (it == 0) 12 else it }, t.minute, t.second, if (t.hour < 12) "AM" else "PM")
                paint.color = 0xFFFFFFFF.toInt(); paint.textSize = 22 * dp
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textAlign = android.graphics.Paint.Align.CENTER
                cv.drawText(txt, w / 2, h / 2 - (paint.descent() + paint.ascent()) / 2, paint)
            }
        }
    }
}

/** Saat görünümü sayfasında: görünüm seçimi ve aç/kapat; izin yoksa sistemin izin ekranı açılır */
@Composable
fun FloatingClockCard() {
    val context = LocalContext.current
    var on by remember { mutableStateOf(Prefs.store.getBoolean(FloatingClockService.KEY, false)) }
    AppCard {
        SectionTitle(L("float.title"))
        var style by remember { mutableStateOf(FloatStyle.current) }
        SoftSegmentedRow(Modifier.fillMaxWidth()) {
            for (id in FloatStyle.ALL) SoftSegment(id == style, {
                style = id
                Prefs.store.edit().putString(FloatStyle.KEY, id).apply()
                // Açıksa yeni görünümle yeniden açılır
                if (on) { FloatingClockService.stop(context); FloatingClockService.start(context) }
            }) { Text(L("clock.type.$id"), maxLines = 1) }
        }
        Column(Modifier.fillMaxWidth()) {
            TextButton(onClick = {
                if (on) { FloatingClockService.stop(context); on = false }
                else if (!Settings.canDrawOverlays(context)) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                } else { FloatingClockService.start(context); on = true }
            }) { Text(L(if (on) "float.stop" else "float.start"), color = Theme.c.accent) }
        }
    }
}
