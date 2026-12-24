package tr.bumba.time

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

/** Alarm günleri, atlama ve eski kayıtların okunması */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AlarmItemTest {
    private val zone = ZoneId.systemDefault()
    private fun ms(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()

    /** Esnek tekrar (#74): belirli tarih, iki haftada bir, bitiş tarihi; JSON'da korunur */
    @Test fun flexibleRepeat() {
        // Belirli tarih: 12 Kasım 2026 07:00, öncesinde o güne, sonrasında hiç
        val onDate = AlarmItem(hour = 7, minute = 0, date = "2026-11-12")
        assertEquals(ms("2026-11-12T07:00"), onDate.nextAt(ms("2026-10-30T10:00")))
        assertEquals(AlarmItem.NEVER, onDate.nextAt(ms("2026-11-12T08:00")))
        // İki haftada bir pazartesi; başlangıç haftası 2 Kasım 2026
        val bi = AlarmItem(hour = 7, minute = 0, days = listOf(1), every = 2, anchor = "2026-11-02")
        assertEquals(ms("2026-11-02T07:00"), bi.nextAt(ms("2026-10-30T10:00")))
        assertEquals(ms("2026-11-16T07:00"), bi.nextAt(ms("2026-11-02T08:00")))
        // Bitiş tarihi: 10 Kasım dahil hafta içi; 11 Kasım'dan sonra çalmaz
        val until = AlarmItem(hour = 7, minute = 0, days = listOf(1, 2, 3, 4, 5), until = "2026-11-10")
        assertEquals(ms("2026-11-10T07:00"), until.nextAt(ms("2026-11-09T08:00")))
        assertEquals(AlarmItem.NEVER, until.nextAt(ms("2026-11-10T08:00")))
        val back = AlarmItem.fromJson(bi.toJson())
        assertEquals(2, back.every); assertEquals("2026-11-02", back.anchor)
    }

    @Test fun legacyRepeats() {
        fun legacy(r: String) = AlarmItem.fromJson(JSONObject().put("id", "x").put("hour", 7).put("minute", 0).put("repeats", r))
        assertEquals(emptyList<Int>(), legacy("once").days)
        assertEquals((1..7).toList(), legacy("every").days)
        assertEquals(listOf(1, 2, 3, 4, 5), legacy("weekdays").days)
        assertEquals(5, legacy("once").snooze)
        val round = AlarmItem.fromJson(AlarmItem(id = "y", hour = 6, minute = 30, days = listOf(2, 4), snooze = 15, vibrate = false).toJson())
        assertEquals(listOf(2, 4), round.days)
        assertEquals(15, round.snooze)
        assertEquals(false, round.vibrate)
    }

    /** Yaklaşan alarm bildirimi ve sesli saat (rakip analizi #19, #20): yeni alarmda 30 dk, eski kayıtta kapalı */
    @Test fun preNotifyAndSpeak() {
        val old = AlarmItem.fromJson(JSONObject().put("id", "x").put("hour", 7).put("minute", 0))
        assertEquals(0, old.preNotify)
        assertEquals(false, old.speak)
        assertEquals(30, AlarmItem(hour = 7, minute = 0).preNotify)
        val round = AlarmItem.fromJson(AlarmItem(id = "y", hour = 6, minute = 0, preNotify = 15, speak = true).toJson())
        assertEquals(15, round.preNotify)
        assertEquals(true, round.speak)
    }

    @Test fun skipHolidays() {
        val old = AlarmItem.isHoliday
        try {
            // 28 Ekim 2026 çarşamba 08.00; hafta içi 07.00 alarmı. 29 Ekim perşembe tatil (Cumhuriyet Bayramı)
            AlarmItem.isHoliday = { it == java.time.LocalDate.of(2026, 10, 29) }
            val now = ms("2026-10-28T08:00")
            val a = AlarmItem(hour = 7, minute = 0, days = AlarmItem.WEEKDAYS)
            assertEquals(ms("2026-10-29T07:00"), a.nextAt(now))
            val h = a.copy(skipHolidays = true)
            assertEquals(ms("2026-10-30T07:00"), h.nextAt(now))
            assertEquals(true, h.holidaySkipped(now))
            assertEquals(false, a.holidaySkipped(now))
            // Elle atlama tatilden sonraki çalmayı atlar → 2 Kasım pazartesi
            assertEquals(ms("2026-11-02T07:00"), h.copy(skipUntil = h.nextAt(now) + 60_000).nextAt(now))
            // Bir kezlik alarmda etkisiz
            assertEquals(ms("2026-10-29T07:00"), AlarmItem(hour = 7, minute = 0, skipHolidays = true).nextAt(now))
            // Bütün günler tatilse ilk çalma kalır (sonsuz döngü yok)
            AlarmItem.isHoliday = { true }
            assertEquals(ms("2026-10-29T07:00"), h.nextAt(now))
            // JSON gidiş-dönüş
            assertEquals(true, AlarmItem.fromJson(h.toJson()).skipHolidays)
            assertEquals(false, AlarmItem.fromJson(JSONObject().put("id", "x").put("hour", 7).put("minute", 0)).skipHolidays)
        } finally { AlarmItem.isHoliday = old }
    }

    @Test fun realHolidayData() {
        // Takvim verisiyle: 2027 Ramazan Bayramı (9–11 Mart 2027, arife 8 Mart yarım gün) hafta içi alarmı
        AppData.init(org.robolectric.RuntimeEnvironment.getApplication())
        val h = AlarmItem(hour = 7, minute = 0, days = AlarmItem.WEEKDAYS, skipHolidays = true)
        val now = ms("2027-03-07T12:00")
        // Arife (8 Mart pazartesi, yarım gün) çalar
        assertEquals(ms("2027-03-08T07:00"), h.nextAt(now))
        // 9–11 Mart tatil → 12 Mart cuma
        assertEquals(ms("2027-03-12T07:00"), h.nextAt(ms("2027-03-08T08:00")))
    }

    @Test fun daysAndSkip() {
        // 30 Ekim 2026 cuma 08.00; hafta içi 07.00 alarmı → 2 Kasım pazartesi
        val now = ms("2026-10-30T08:00")
        val a = AlarmItem(hour = 7, minute = 0, days = AlarmItem.WEEKDAYS)
        assertEquals(ms("2026-11-02T07:00"), a.nextAt(now))
        // Sonraki atlanır → salı
        val skipped = a.copy(skipUntil = a.occurrenceAfter(now) + 60_000)
        assertEquals(ms("2026-11-03T07:00"), skipped.nextAt(now))
        // Bir kezlik: aynı gün geçtiyse ertesi gün
        assertEquals(ms("2026-10-31T07:00"), AlarmItem(hour = 7, minute = 0).nextAt(now))
        // Son çalma (günaydın kartı)
        assertEquals(ms("2026-10-30T07:00"), a.occurrenceBefore(now))
        assertEquals(L("tools.alarm.weekdays"), a.repeatText)
        assertEquals(L("alarm.everyDay"), a.copy(days = (1..7).toList()).repeatText)
    }
}

/** Kademeli ses eğrisi ve erteleme sınırı */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class AlarmRiseSnoozeTest {
    @Test fun volumeCurve() {
        assertEquals(AlarmRingService.MIN_VOLUME, AlarmRingService.volumeAt(0), 1e-6f)
        assertEquals(1f, AlarmRingService.volumeAt(AlarmRingService.RISE_MS), 1e-6f)
        assertEquals(1f, AlarmRingService.volumeAt(120_000), 1e-6f)
        // Yarı yolda dörtte bire yakın (kare eğri), hep artan
        val half = AlarmRingService.volumeAt(15_000)
        org.junit.Assert.assertTrue(half in 0.25f..0.3f)
        org.junit.Assert.assertTrue(AlarmRingService.volumeAt(10_000) < half && half < AlarmRingService.volumeAt(20_000))
    }

    @Test fun snoozeLimit() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val a = AlarmItem(id = "x", hour = 7, minute = 0, snooze = 5, snoozeMax = 2, rise = true)
        AlarmItem.save(listOf(a))
        assertEquals(a, AlarmItem.fromJson(a.toJson()))
        assertEquals(5, AlarmScheduler.snoozeMinutes("x", "alarm"))
        AlarmScheduler.snooze(c, "x", "t")
        assertEquals(5, AlarmScheduler.snoozeMinutes(AlarmScheduler.SNOOZE + "x", "alarm"))
        AlarmScheduler.snooze(c, AlarmScheduler.SNOOZE + "x", "t")
        // İki erteleme kullanıldı: üçüncü çalmada erteleme düğmesi yok
        assertEquals(0, AlarmScheduler.snoozeMinutes(AlarmScheduler.SNOOZE + "x", "alarm"))
        // Kapatınca sayaç sıfırlanır
        AlarmScheduler.stop(c, AlarmScheduler.SNOOZE + "x")
        assertEquals(5, AlarmScheduler.snoozeMinutes("x", "alarm"))
        // Sınırsız
        AlarmItem.save(listOf(a.copy(snoozeMax = 0)))
        repeat(6) { AlarmScheduler.snooze(c, AlarmScheduler.SNOOZE + "x", "t") }
        assertEquals(5, AlarmScheduler.snoozeMinutes(AlarmScheduler.SNOOZE + "x", "alarm"))
        AlarmItem.save(emptyList())
    }

    /** Takvim etkinliğine alarm ve konum hatırlatıcısı kaydı (#93) */
    @Test fun calendarAndGeo() {
        val now = LocalDateTime.parse("2026-11-01T10:00")
        val meet = CalendarAlarm.item("Toplantı", LocalDateTime.parse("2026-11-03T14:30"), 15, now)!!
        assertEquals(14, meet.hour); assertEquals(15, meet.minute); assertEquals("2026-11-03", meet.date)
        // Tüm gün etkinlik: o gün 09.00; geçmiş etkinlik: alarm yok
        val allDay = CalendarAlarm.item("Doğum günü", LocalDateTime.parse("2026-11-05T00:00"), 30, now)!!
        assertEquals(9, allDay.hour); assertEquals(0, allDay.minute)
        assertEquals(null, CalendarAlarm.item("Geçti", LocalDateTime.parse("2026-11-01T10:10"), 15, now))
        val g = GeoAlarm(label = "Ev", lat = 41.01, lon = 28.97, r = 300, on = "leave", repeats = false)
        val back = GeoAlarm.fromJson(JSONObject(g.toJson().toString()))
        assertEquals(g, back)
    }

    /** Müzik bağlantısı (Spotify/YouTube) ve akıllı alarm penceresi (31 Ekim 2026): tanıma, JSON'da korunma, erken çalma */
    @Test fun musicLinkAndSmart() {
        val sp = "https://open.spotify.com/intl-tr/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc"
        assertEquals(sp, MusicLink.normalize("  $sp "))
        assertEquals("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M:play", MusicLink.spotifyUri(sp))
        assertEquals("spotify", MusicLink.kind(sp))
        assertEquals("spotify:track:4uLU6hMCjMI75M1A2tKUQC:play", MusicLink.spotifyUri("spotify:track:4uLU6hMCjMI75M1A2tKUQC"))
        for (yt in listOf("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "https://youtu.be/dQw4w9WgXcQ", "https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVM",
                "https://www.youtube.com/playlist?list=PL590L5WQmH8fJ54F369BLDSqIwcs-TCfs", "youtube.com/shorts/dQw4w9WgXcQ")) {
            org.junit.Assert.assertNotNull(yt, MusicLink.normalize(yt))
            assertEquals("youtube", MusicLink.kind(MusicLink.normalize(yt)!!))
        }
        assertEquals("", MusicLink.normalize("   "))
        for (bad in listOf("https://example.com/x", "https://youtu.be/kisa", "not a link", "https://open.spotify.com/user/abc")) {
            assertEquals(bad, null, MusicLink.normalize(bad))
        }
        val a = AlarmItem(hour = 7, minute = 0, days = listOf(1, 2, 3, 4, 5), link = sp, smart = 20)
        val back = AlarmItem.fromJson(JSONObject(a.toJson().toString()))
        assertEquals(sp, back.link); assertEquals(20, back.smart)
        // Eski kayıt: alanlar yok → kapalı
        val old = AlarmItem.fromJson(JSONObject().put("id", "x").put("hour", 7).put("minute", 0))
        assertEquals("", old.link); assertEquals(0, old.smart)
    }

    /** Akıllı alarmla erken çalma: tekrarlayan alarmın o çalması atlanır, bir kezlik alarm kapanır */
    @Test fun smartFireEarly() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        Prefs.init(c)
        // Sabit an (akşam): gerçek saatle 07:00–07:30 arasında 07:30'daki alarm sıradaki oluyordu (4 Kasım 2026 CI)
        val now = ms("2026-11-04T22:00")
        val rep = AlarmItem(id = "rep", hour = 7, minute = 0, days = (1..7).toList(), smart = 30)
        val once = AlarmItem(id = "once", hour = 7, minute = 30, smart = 10)
        AlarmItem.save(listOf(rep, once))
        val at = rep.nextAt(now)
        assertEquals(rep.id, SmartSleep.next(now)?.first?.id)
        SmartSleep.fireEarly(c, SmartSleep.Session(rep.id, at, 30))
        val after = AlarmItem.load().first { it.id == "rep" }
        assertEquals(at + 60_000L, after.skipUntil)
        org.junit.Assert.assertTrue(after.nextAt(now) > at)
        SmartSleep.fireEarly(c, SmartSleep.Session(once.id, once.nextAt(now), 10))
        assertEquals(false, AlarmItem.load().first { it.id == "once" }.enabled)
    }

    private fun ms(s: String) = LocalDateTime.parse(s).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** 2. analiz #132: şehrin saatine bağlı alarm o şehrin 07:00'sinde çalar (telefonun dilimi ne olursa olsun) */
    @Test fun cityTimeZone() {
        val ny = ZoneId.of("America/New_York")
        val a = AlarmItem(hour = 7, minute = 0, days = (1..7).toList(), tz = "America/New_York")
        val next = a.nextAt(ms("2026-11-03T10:00"))
        val local = java.time.Instant.ofEpochMilli(next).atZone(ny)
        assertEquals(7, local.hour); assertEquals(0, local.minute)
        // Bir kezlik belirli tarih de o şehrin saatiyle
        val once = AlarmItem(hour = 9, minute = 30, date = "2026-12-01", tz = "Asia/Tokyo")
        assertEquals(java.time.LocalDateTime.parse("2026-12-01T09:30").atZone(ZoneId.of("Asia/Tokyo")).toInstant().toEpochMilli(),
            once.nextAt(ms("2026-11-03T10:00")))
        assertEquals("America/New_York", AlarmItem.fromJson(a.toJson()).tz)
    }

    /** 2. analiz #153: güneşe bağlı alarm her gün seçili yerin doğuşu ± dakikada çalar */
    @Test fun sunAnchored() {
        Prefs.init(org.robolectric.RuntimeEnvironment.getApplication())
        Prefs.saveProvince("istanbul")
        val p = AppPlace.current()
        val a = AlarmItem(hour = 0, minute = 0, days = (1..7).toList(), sun = "rise", sunOffset = -15)
        val next = a.nextAt(java.time.LocalDateTime.parse("2026-11-03T12:00").atZone(p.zone).toInstant().toEpochMilli())
        val d = java.time.LocalDate.parse("2026-11-04")
        val rise = AlarmItem.sunMinutes(d, p.lat, p.lon, p.zone, true)!!
        val local = java.time.Instant.ofEpochMilli(next).atZone(p.zone)
        assertEquals(d, local.toLocalDate())
        assertEquals(rise - 15, local.hour * 60 + local.minute)
        // İstanbul'da Kasım başında gün doğumu 07:40 civarı (UTC+3 olduğu için geç)
        org.junit.Assert.assertTrue("rise=$rise", rise in 445..470)
        val set = a.copy(sun = "set", sunOffset = 30)
        val n2 = java.time.Instant.ofEpochMilli(set.nextAt(java.time.LocalDateTime.parse("2026-11-03T12:00").atZone(p.zone).toInstant().toEpochMilli())).atZone(p.zone)
        assertEquals(AlarmItem.sunMinutes(java.time.LocalDate.parse("2026-11-03"), p.lat, p.lon, p.zone, false)!! + 30, n2.hour * 60 + n2.minute)
        val back = AlarmItem.fromJson(a.toJson())
        assertEquals("rise", back.sun); assertEquals(-15, back.sunOffset)
    }

    /** 2. analiz #34: görev zinciri ve rastgele görev; #40: kısalan erteleme ve ses düzeyi; #39 tuşlar JSON'da */
    @Test fun chainShrinkKeys() {
        val a = AlarmItem(hour = 7, minute = 0, task = "math", chain = listOf("random", "code"), snoozeShrink = true, snooze = 10,
            volume = 50, snoozeTask = "memory", keyAction = "snooze", powerAction = "dismiss")
        val chain = a.taskChain(kotlin.random.Random(1))
        assertEquals(3, chain.size)
        assertEquals("math", chain[0])
        org.junit.Assert.assertTrue(chain[1] in AlarmItem.RANDOM_TASKS)
        assertEquals("math", chain[2]) // kamera görevi (kalktı) matematiğe döner
        val back = AlarmItem.fromJson(a.toJson())
        assertEquals(listOf("random", "code"), back.chain)
        assertEquals(true, back.snoozeShrink); assertEquals(50, back.volume)
        assertEquals("memory", back.snoozeTask); assertEquals("snooze", back.keyAction); assertEquals("dismiss", back.powerAction)
        // Kısalan erteleme: 10 → 5 → 2 → 1
        Prefs.init(org.robolectric.RuntimeEnvironment.getApplication())
        AlarmItem.save(listOf(a))
        val minutes = (0..3).map { n ->
            Prefs.store.edit().putInt("alarm.snoozed." + a.id, n).commit()
            AlarmScheduler.snoozeMinutes(a.id, "alarm")
        }
        assertEquals(listOf(10, 5, 2, 1), minutes)
        // Son erteleme saati geçtiyse erteleme yok
        AlarmItem.save(listOf(a.copy(snoozeEnd = "00:00")))
        assertEquals(0, AlarmScheduler.snoozeMinutes(a.id, "alarm"))
        // Eski kayıt: alanlar yok
        val old = AlarmItem.fromJson(JSONObject().put("id", "x").put("hour", 7).put("minute", 0))
        assertEquals(emptyList<String>(), old.chain); assertEquals("none", old.snoozeTask); assertEquals("", old.sun)
    }
}
