package tr.bumba.time

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.time.Instant
import java.time.ZoneId

/*
 * Paylaşım (30 Ekim 2026, rakip analizi #16, #28, #29; iOS'taki ShareCards.swift ve CSVFile): bugünün vakitleri ve
 * kişisel geri sayım görsel kart olarak, kronometre turları ve pomodoro geçmişi CSV olarak sistemin paylaşım penceresiyle
 * gönderilir. Dosyalar önbellekteki share klasöründe üretilir (FileProvider), bir yere yüklenmez.
 */
object Share {
    private fun send(context: Context, f: File, mime: String, title: String, text: String? = null) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TITLE, title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Görselin yanında gidecek yazı (ör. tebrik kartında uygulamanın bağlantısı)
        if (text != null) send.putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun dir(context: Context) = File(context.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }

    /** CSV (Excel Türkçe karakterleri doğru açsın diye UTF-8 BOM ile) */
    fun csv(context: Context, name: String, rows: List<List<String>>, title: String) {
        fun esc(v: String) = if (v.any { it in ",\"\n\r;" }) "\"" + v.replace("\"", "\"\"") + "\"" else v
        val f = File(dir(context), name)
        f.writeText("﻿" + rows.joinToString("\r\n") { r -> r.joinToString(",") { esc(it) } } + "\r\n")
        send(context, f, "text/csv", title)
    }

    /** JSON dosyası (hesabın "Verilerimi indir"i) */
    fun json(context: Context, name: String, text: String, title: String) {
        val f = File(dir(context), name)
        f.writeText(text)
        send(context, f, "application/json", title)
    }

    fun image(context: Context, bitmap: Bitmap, name: String, title: String, text: String? = null) {
        val f = File(dir(context), name)
        f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        send(context, f, "image/png", title, text)
    }
}

/** Görsel kartlar: koyu degrade zemin, açık yazı, altta Saat Tarih imzası (iOS'taki ShareCardFrame ile aynı görünüm) */
object ShareCards {
    private const val W = 1080
    private const val PAD = 72f
    private val rtl get() = Strings.isRtl
    private const val GOLD = 0xFFFFD173.toInt()

    private fun paint(size: Float, bold: Boolean = false, color: Int = 0xFFFFFFFF.toInt(), alpha: Int = 255) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            this.alpha = alpha
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    /** Sarılan metin bloğu; y'yi ilerletir */
    private class Pen(val c: Canvas) {
        var y = PAD
        fun block(text: String, p: TextPaint, gap: Float = 12f) {
            val l = StaticLayout.Builder.obtain(text, 0, text.length, p, (W - 2 * PAD).toInt())
                .setAlignment(if (Strings.isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL).build()
            c.save(); c.translate(PAD, y); l.draw(c); c.restore()
            y += l.height + gap
        }
        /** Meteocons'un durağan görseli (hava, Ay evresi; 27 Aralık 2026'dan beri emoji yerine) */
        fun pic(name: String, size: Float, gap: Float = 12f) {
            val id = Meteocons.png(name)
            if (id == 0) return
            val bmp = android.graphics.BitmapFactory.decodeResource(Strings.appContext.resources, id) ?: return
            val x = if (Strings.isRtl) W - PAD - size else PAD
            c.drawBitmap(bmp, null, RectF(x, y, x + size, y + size), Paint(Paint.FILTER_BITMAP_FLAG))
            y += size + gap
        }
        fun row(left: String, right: String, p: TextPaint, gap: Float = 18f) {
            val h = p.fontSpacing
            val a = if (Strings.isRtl) right else left
            val b = if (Strings.isRtl) left else right
            p.textAlign = Paint.Align.LEFT
            c.drawText(a, PAD, y + h * 0.8f, p)
            p.textAlign = Paint.Align.RIGHT
            c.drawText(b, W - PAD, y + h * 0.8f, p)
            p.textAlign = Paint.Align.LEFT
            y += h + gap
        }
    }

    private fun render(height: Int, draw: (Pen) -> Unit): Bitmap {
        val b = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, W.toFloat(), height.toFloat(), 0xFF1A2140.toInt(), 0xFF40214F.toInt(), Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(RectF(0f, 0f, W.toFloat(), height.toFloat()), 64f, 64f, bg)
        val pen = Pen(c)
        draw(pen)
        val sign = paint(32f, bold = true, alpha = 200).apply { textAlign = if (rtl) Paint.Align.LEFT else Paint.Align.RIGHT }
        c.drawText("Saat Tarih · time.bumba.tr", if (rtl) PAD else W - PAD, height - PAD * 0.7f, sign)
        return b
    }

    /** Bugünün vakitleri: yer, miladi ve hicri tarih, varsa o günün dini/özel günleri, altı vakit */
    fun prayer(place: AppPlace, now: Instant): Bitmap {
        val day = place.today(now)
        val events = AppData.events[day].orEmpty().map { it.name }.distinct()
        val entries = place.entries(day)
        val height = 600 + (if (events.isEmpty()) 0 else 110) + entries.size * 98
        return render(height) { p ->
            p.block(place.name, paint(64f, bold = true), 8f)
            p.block(Fmt.longDate(day), paint(40f, alpha = 220), 4f)
            Hijri.date(day)?.let { p.block(it.text, paint(40f, alpha = 220), 24f) }
            if (events.isNotEmpty()) p.block("✦ " + events.joinToString(" · "), paint(40f, bold = true, color = GOLD), 28f)
            p.y += 12f
            for (e in entries) p.row(e.prayer.title, Fmt.hm(e.at, place.zone), paint(48f, bold = false), 40f)
        }
    }

    /** Kişisel geri sayım: simge, başlık, kalan, hedef tarih */
    fun countdown(item: CountdownItem, now: Instant): Bitmap {
        val at = item.effective(now)
        return render(900) { p ->
            p.block(item.title.ifBlank { L("tools.hub.cards.countdown.name") }, paint(64f, bold = true), 20f)
            p.block(countdownText(at, now), paint(96f, bold = true, color = GOLD), 20f)
            p.block(Fmt.longDate(at.atZone(ZoneId.systemDefault()).toLocalDate()), paint(40f, alpha = 220))
        }
    }

    /** Hava (2. analiz #105): yer, simge ve sıcaklık, durum, en yüksek/en düşük, sözlü özet; Open-Meteo atfı */
    fun weather(place: AppPlace, d: WeatherData): Bitmap = render(980) { p ->
        p.block(place.name, paint(64f, bold = true), 8f)
        p.block(Fmt.longDate(java.time.LocalDate.now(d.zone)), paint(40f, alpha = 220), 24f)
        p.pic(d.condition.line(d.current.isDay), 160f, 4f)
        p.block(Units.temp(d.current.temp), paint(128f, bold = true, color = GOLD), 12f)
        p.block(d.condition.label, paint(52f, bold = true), 8f)
        d.today?.let { p.block("↑ ${Units.temp(it.max)}   ↓ ${Units.temp(it.min)}", paint(44f, alpha = 230), 20f) }
        val sum = WeatherSpeech.summary(d)
        if (sum.isNotEmpty()) p.block(sum, paint(40f), 20f)
        p.block("Open-Meteo.com", paint(28f, alpha = 170), 8f)
    }

    /** Ay (2. analiz #105): evre simgesi ve adı, aydınlık yüzde, tarih, doğuş/batış */
    fun moon(place: AppPlace, day: java.time.LocalDate): Bitmap {
        val m = tr.bumba.time.core.Nature.moon(day.atTime(21, 0).atZone(place.zone).toInstant().toEpochMilli())
        val rs = moonRiseSet(place, day)
        return render(900) { p ->
            p.pic("moon_${m.phaseIndex}", 180f)
            p.block(L("nature.phases.${MOON_PHASE_KEYS[m.phaseIndex]}"), paint(64f, bold = true, color = GOLD), 12f)
            p.block(T("nature.illumination", Math.round(m.illumination * 100)), paint(44f), 12f)
            p.block(Fmt.longDate(day) + " · " + place.name, paint(40f, alpha = 220), 12f)
            p.block("↑ ${moonTime(rs.rise, place, "nature.moonNoRise")}   ↓ ${moonTime(rs.set, place, "nature.moonNoSet")}", paint(40f, alpha = 220))
        }
    }

    /** Odak (2. analiz #105): "Bugün 3 sa 58 dk odaklandım", tur sayısı, seri, en çok çalışılan görev */
    fun focus(minutes: Int, sessions: Int, streak: Int, task: String?): Bitmap = render(860) { p ->
        p.block(T("share.focus", Fmt.hm(minutes * 60)), paint(68f, bold = true, color = GOLD), 16f)
        p.block(T("tools.pomodoro.statLine", sessions, minutes), paint(44f), 12f)
        if (streak >= 2) p.block(T("tools.pomodoro.streak", streak), paint(44f), 12f)
        if (!task.isNullOrBlank()) p.block("✦ $task", paint(40f, alpha = 220))
    }
}

