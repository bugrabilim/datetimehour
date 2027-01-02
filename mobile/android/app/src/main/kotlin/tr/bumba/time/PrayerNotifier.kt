package tr.bumba.time

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tr.bumba.time.core.Prayer
import java.time.Instant

/**
 * Vakit bildirimlerini telefonda kurar (iOS'taki PrayerNotifier'ın karşılığı; sunucu yok). Plan PrayerAlerts'ten;
 * AlarmManager'a sıradaki birkaç vakit tam zamanlı kurulur, her bildirim geldiğinde plan şimdiden yeniden kurulur.
 * Uygulama açılınca, il ya da tercih değişince, telefon yeniden başlayınca, saat/saat dilimi değişince ve uygulama
 * güncellenince de baştan kurulur. Tam zamanlı alarm izni yoksa (Android 12+) yaklaşık zamanlı kurulur ve ayar
 * sayfasında izin satırı gösterilir.
 */
object PrayerNotifier {
    /** Sessiz kanal: zil/duyuru alıcıdan çalınır (NotificationSounds); "Telefonun sesi" seçiliyse sesli kanal */
    const val CHANNEL_QUIET = "prayer"
    const val CHANNEL_SOUND = "prayer-sound"
    /** Ezan çalarken bildirimin sessiz kanalı (ses AdhanService'te) */
    const val CHANNEL_ADHAN = "prayer-adhan-play"
    /** AlarmManager'da aynı anda kurulu bildirim sayısı (istek kodları 0…SLOTS-1) */
    private const val SLOTS = 8
    private const val ACTION_FIRE = "tr.bumba.time.PRAYER_ALERT"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    /** Uygulama başlarken: kanallar, ilk kurulum ve konum/tercih değişikliklerini izleme */
    fun start(context: Context) {
        val app = context.applicationContext
        createChannels(app)
        FeatureNotifier.createChannel(app)
        // Konum (il ya da otomatik konum) değişince plan yeniden kurulur; Prefs.kt'ye dokunmadan izlenir
        val keys = setOf("province", "auto.lat", "auto.lon", "auto.ref")
        prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in keys) reschedule(app)
        }.also { Prefs.store.registerOnSharedPreferenceChangeListener(it) }
        reschedule(app)
    }

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val name = L("notify.heading")
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_QUIET, name, NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(true)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SOUND, name + " · " + L("notify.sound.system"), NotificationManager.IMPORTANCE_HIGH),
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ADHAN, name + " · " + L("notify.sound.adhan"), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(true)
            },
        )
    }

    /**
     * Ezan sesi bildirim kanalının kendi sesidir (#92): sistem kaydı sonuna kadar çalar (alıcının 9 sn sınırına
     * takılmaz), sessiz modda ve Rahatsız Etmeyin'de çalmaz. Ses başına bir kanal (kanal sesi sonradan değişmez).
     */
    fun adhanChannel(context: Context, voice: String): String {
        val id = "prayer-adhan-$voice"
        val nm = context.getSystemService(NotificationManager::class.java) ?: return id
        if (nm.getNotificationChannel(id) == null) {
            val res = NotificationSounds.adhanRes(voice)
            val uri = android.net.Uri.parse("android.resource://${context.packageName}/$res")
            val attrs = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            nm.createNotificationChannel(
                NotificationChannel(id, L("notify.heading") + " · " + L("notify.adhan.$voice"), NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(uri, attrs)
                    enableVibration(true)
                },
            )
        }
        return id
    }

    fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun exactAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false
    }

    /**
     * Bekleyen vakit alarmlarını siler, plana göre yeniden kurar; sesli duyuru dosyalarını arka planda hazırlar.
     * Özellik bildirimleri (FeatureNotifier) de aynı anlarda yeniden kurulur.
     */
    /** Ekrandan çağrılır (2 Ocak 2027, patronun bildirimi: anahtar gecikmeli değişiyordu): kurulum ana iş parçacığını
     *  bekletmesin diye arka planda, tek sırada; art arda dokunuşlar tek kuruluma iner. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val serial = Dispatchers.Default.limitedParallelism(1)
    private var soon: Job? = null
    fun rescheduleSoon(context: Context) {
        val app = context.applicationContext
        synchronized(this) {
            soon?.cancel()
            soon = scope.launch(serial) { delay(120); reschedule(app) }
        }
    }

    fun reschedule(context: Context) {
        val app = context.applicationContext
        FeatureNotifier.reschedule(app)
        PrayerAlarms.sync(app)
        RamadanAlarms.sync(app)
        PrayerSilent.sync(app)
        // Süren sayaçlar ve "sıradaki vakit" bildirimi (yer değişmiş olabilir)
        LiveNotifications.sync(app)
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        for (i in 0 until SLOTS) {
            PendingIntent.getBroadcast(app, i, fireIntent(app), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let { am.cancel(it); it.cancel() }
        }
        val settings = NotifyPrefs.current
        if (!settings.enabled || !NotifyAll.on) return
        val place = AppPlace.current()
        val alerts = PrayerAlerts.plan(place, settings, Instant.now(), limit = SLOTS)
        val exact = exactAllowed(app)
        alerts.forEachIndexed { i, a ->
            val pi = PendingIntent.getBroadcast(
                app, i,
                fireIntent(app).putExtra("prayer", a.prayer.key).putExtra("at", a.prayerAt.toEpochMilli())
                    .putExtra("lead", settings.lead(a.prayer)),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val t = a.fireAt.toEpochMilli()
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        }
        // Ezan seçiliyken de vakitten önceki bildirimler ve Güneş sesli duyuruyla çalar
        // Vakte özel süre ve ses (2. analiz #54): sesler süreye göre gruplanıp hazırlanır
        val voiced = alerts.map { it.prayer }.toSet().filter { NotifyPrefs.soundFor(it) == "voice" || NotifyPrefs.soundFor(it) == "adhan" }
        for ((lead, group) in voiced.groupBy { settings.lead(it) }) {
            scope.launch { runCatching { NotificationSounds.prepare(app, group.toSet(), lead) } }
        }
    }

    private fun fireIntent(context: Context) = Intent(context, PrayerAlarmReceiver::class.java).setAction(ACTION_FIRE)

    /** Vakit bildirimi; ezan çalarken "Ezanı durdur" düğmesiyle (AdhanService) */
    fun build(context: Context, channel: String, prayer: Prayer, prayerAt: Instant, lead: Int, stopAction: Boolean = false): android.app.Notification {
        val place = AppPlace.current()
        // Ramazan'da akşam "İftar", imsak "Sahur (imsak)" (26 Aralık 2026, Ramazan rakip analizi #4)
        val name = prayer.ramadanTitle(prayerAt, place.zone)
        val title = if (lead > 0) T("notify.title.before", name, lead) else T("notify.title.now", name)
        val open = PendingIntent.getActivity(
            context, 100,
            Intent(context, MainActivity::class.java).putExtra("startTab", Tab.PRAYER.ordinal)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(title)
            .setContentText("${place.name} · ${Fmt.hm(prayerAt, place.zone)}")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setGroup("prayer")
        if (stopAction) {
            val stop = PendingIntent.getService(context, 7401, AdhanService.stopIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(0, L("notify.adhanStop"), stop).setDeleteIntent(stop).setOnlyAlertOnce(true)
        }
        // "5 dk sonra hatırlat" (2. analiz #164)
        b.addAction(0, L("notify.snooze"), PendingIntent.getBroadcast(
            context, (prayerAt.epochSecond / 60).toInt(),
            Intent(context, PrayerSnoozeReceiver::class.java).putExtra("prayer", prayer.key).putExtra("at", prayerAt.toEpochMilli())
                .putExtra("lead", lead).putExtra("id", (prayerAt.epochSecond / 60).toInt()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ))
        return b.build()
    }

    /** Bildirimi gösterir; ses ayarına göre zil/duyuru çalar (bitince PendingResult kapanır) */
    fun deliver(context: Context, prayer: Prayer, prayerAt: Instant, lead: Int, done: () -> Unit) {
        val mode = NotifyPrefs.soundFor(prayer)
        if (notificationsAllowed(context)) {
            val adhan = NotificationSounds.effective(mode, prayer, lead) == "adhan"
            // Ezan bildirimden bağımsız hizmette çalar ki bildirim kalkınca yarıda kesilmesin
            if (adhan && NotificationSounds.canPlayNow(context) &&
                AdhanService.start(context, prayer.key, prayerAt.toEpochMilli(), lead, NotifyPrefs.adhanVoice)
            ) {
                done()
                return
            }
            val channel = when {
                adhan -> adhanChannel(context, NotifyPrefs.adhanVoice)
                mode == "system" -> CHANNEL_SOUND
                else -> CHANNEL_QUIET
            }
            runCatching { NotificationManagerCompat.from(context).notify("prayer", (prayerAt.epochSecond / 60).toInt(), build(context, channel, prayer, prayerAt, lead)) }
            if (mode != "system" && !adhan && NotificationSounds.canPlayNow(context)) {
                // Alıcının süresi sınırlı: en geç 9 sn'de kapanır
                val main = Handler(Looper.getMainLooper())
                var finished = false
                val finish = { if (!finished) { finished = true; done() } }
                main.postDelayed({ finish() }, 9000)
                NotificationSounds.play(context, NotificationSounds.filesFor(context, prayer, lead, mode)) { main.post { finish() } }
                return
            }
        }
        done()
    }
}

/** Vakit alarmı geldi: bildirim + ses, sonra plan yeniden kurulur */
class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = Prayer.entries.firstOrNull { it.key == intent.getStringExtra("prayer") }
        val at = intent.getLongExtra("at", 0)
        val pending = goAsync()
        PrayerNotifier.reschedule(context)
        if (prayer == null || at == 0L || !NotifyPrefs.current.enabled) {
            pending.finish()
            return
        }
        PrayerNotifier.deliver(context, prayer, Instant.ofEpochMilli(at), intent.getIntExtra("lead", 0)) { pending.finish() }
    }
}

/**
 * Telefon açılınca, saat ya da saat dilimi değişince, uygulama güncellenince ve tam zamanlı alarm izni değişince
 * plan yeniden kurulur (alarmlar yeniden başlatmada silinir). Uygulama sınıfı (SaatTarihApp) önce çalıştığı için
 * metinler ve tercihler hazırdır.
 */
class PrayerRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PrayerNotifier.reschedule(context)
    }
}

/** Vakit bildirimindeki "5 dk sonra hatırlat" (2. analiz #164): bildirim kalkar, 5 dakika sonra aynı bildirim gelir */
class PrayerSnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching { NotificationManagerCompat.from(context).cancel("prayer", intent.getIntExtra("id", 0)) }
        // Ezan çalıyorsa susar, bildirimi kalkar
        runCatching { context.startService(AdhanService.stopIntent(context)) }
        runCatching { NotificationManagerCompat.from(context).cancel(AdhanService.NOTE_ID) }
        val am = context.getSystemService(android.app.AlarmManager::class.java) ?: return
        val again = Intent(context, PrayerAlarmReceiver::class.java).putExtra("prayer", intent.getStringExtra("prayer"))
            .putExtra("at", intent.getLongExtra("at", 0)).putExtra("lead", intent.getIntExtra("lead", 0))
        val pi = PendingIntent.getBroadcast(context, 9300 + intent.getIntExtra("id", 0) % 1000, again,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = System.currentTimeMillis() + 5 * 60_000L
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi)
        else am.setWindow(android.app.AlarmManager.RTC_WAKEUP, at, 60_000L, pi)
    }
}
