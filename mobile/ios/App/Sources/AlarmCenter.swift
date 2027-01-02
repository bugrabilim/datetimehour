import Foundation
import SwiftUI
import UserNotifications
import SaatCore
import AppIntents
#if canImport(AlarmKit)
import ActivityKit
import AlarmKit
#endif

/// Alarm: saat, etiket, günler, erteleme süresi ve sınırı, "sonraki alarmı atla", kademeli ses (30 Ekim 2026; eski
/// kayıtlardaki `repeats` [bir kez / her gün / hafta içi] okunurken günlere çevrilir). Günler ISO: 1 pazartesi … 7 pazar.
struct AlarmItem: Codable, Identifiable, Hashable {
    var id = UUID()
    var hour: Int
    var minute: Int
    var label: String = ""
    /// Çalacağı günler; boşsa bir kez
    var days: [Int] = []
    var enabled = true
    /// Erteleme süresi (dakika; 0 = ertelemesiz)
    var snooze: Int = 5
    /// Bu andan önceki çalmalar atlanır
    var skipUntil: Date?
    /// En çok kaç kez ertelenebilir (0 = sınırsız)
    var snoozeMax: Int = 0
    /// Kademeli ses: AlarmKit sesi yükseltemediği için uygulamayla gelen yükselen melodi (alarm-rise.caf) çalar
    var rise = false
    /// Resmî tatillerde çalmaz (rakip analizi #4; yalnız tekrarlayan alarmda; yarım gün arifelerde çalar)
    var skipHolidays = false
    /// Gün doğumu ışığı: alarmdan bu kadar dakika önce tam ekran saat yavaşça aydınlanır (0 = kapalı; rakip analizi #17)
    var sunrise = 0
    /// Kapatma görevi (rakip analizi #13): none, math, shake, steps, code; zorluk (matematik 1–3); kayıtlı kod (QR/barkod)
    var task = "none"
    var taskLevel = 2
    var code = ""
    /// Uyanma denetimi: kapattıktan 5 dk sonra "Uyanık mısınız?"; cevap gelmezse yeniden çalar
    var wakeCheck = false
    /// Çalmadan bu kadar dakika önce sessiz "yaklaşan alarm" bildirimi, içinden atlanabilir (0 = kapalı; rakip analizi #19).
    /// Yeni alarmda 30, önceki sürümden gelen alarmda kapalı.
    var preNotify = 30
    /// Çalarken saati sesli söyler (rakip analizi #20; iOS'ta saati söyleyen ses dosyası alarm sesi olur)
    var speak = false
    /// Esnek tekrar (rakip analizi listesi #74): bir kezlik alarmda belirli tarih (ISO; boşsa ilk uygun gün), tekrarlayanda
    /// kaç haftada bir (1 ya da 2; başlangıç haftası `anchor`, ISO pazartesi) ve bitiş tarihi (ISO, o gün dahil; boşsa yok)
    var date = ""
    var every = 1
    var anchor = ""
    var until = ""
    /// Müzikle alarm (rakip analizi listesi #94): seçilen şarkıdan kesit anahtarı (Library/Sounds/alarm-music-<anahtar>.caf;
    /// boşsa yok) ve şarkının adı. Yalnız iPhone'da; Android'de alarm sesi sistemin zil sesi seçicisinden seçilir.
    var music = ""
    var musicName = ""
    /// Müzik bağlantısı (29 Aralık 2026, patronun kararı soru 27): alarm kendi sesiyle çalar, kapatınca günaydın kartında
    /// "Müziği aç" bu bağlantıyı (Spotify, YouTube, radyo) kendi uygulamasında açar; Android ile aynı alan
    var link = ""
    /// Akıllı alarm (31 Ekim 2026; Android ile aynı alan): alarmdan önceki bu kadar dakikada uyku oturumu hafif uyku
    /// (hareket) algılarsa erken çalar; 0 = kapalı (SmartSleep)
    var smart = 0
    /// Sakin ön alarm (2. analiz #42): alarmdan bu kadar dakika önce kısık yağmur ve çan (bildirim sesi prealarm.caf; 0 = kapalı)
    var preAlarm = 0
    /// Uyku planının kalkış alarmı (2. analiz #52): plan değişince güncellenir, listede ayrı başlıkta
    var sleepPlan = false
    /// 2. analiz #2: duvar kâğıdı (AlarmWalls; boş = tema rengi). iPhone'da alarm Apple'ın ekranında çalar; zemin
    /// kapatma görevi ekranında ve günaydın kartında görünür
    var wall = ""
    /// 2. analiz #40: her ertelemede yarıya inen süre; "HH:MM" sonrasında erteleme yok
    var snoozeShrink = false
    var snoozeEnd = ""
    /// 2. analiz #132: bu şehrin saatiyle çalar (IANA; boş = telefonun dilimi). #153: güneşe bağlı ("rise"/"set") ± dakika,
    /// her gün seçili yerin doğuşu/batışından hesaplanır
    var tz = ""
    var sun = ""
    var sunOffset = 0
    /// 2. analiz #34: asıl görevden sonra sırayla istenecek görevler (en çok 2; "random" her çalmada seçilir)
    var chain: [String] = []

    static let sunOffsets = [-60, -30, -15, 0, 15, 30, 60]
    static let preAlarmChoices = [0, 10, 20, 30]
    static let snoozeChoices = [0, 5, 10, 15, 20, 30]
    static let snoozeMaxChoices = [0, 1, 2, 3, 5]
    static let sunriseChoices = [0, 10, 20, 30]
    static let preNotifyChoices = [0, 15, 30, 60]
    static let smartChoices = [0, 10, 20, 30]
    static let riseSound = "alarm-rise.caf"
    static let weekdays = [1, 2, 3, 4, 5]

    init(hour: Int, minute: Int) {
        self.hour = hour
        self.minute = minute
    }

    private enum CodingKeys: String, CodingKey { case id, hour, minute, label, days, enabled, snooze, skipUntil, snoozeMax, rise, skipHolidays, sunrise, task, taskLevel, code, wakeCheck, preNotify, speak, date, every, anchor, until, music, musicName, link, smart, preAlarm, sleepPlan, wall, snoozeShrink, snoozeEnd, tz, sun, sunOffset, chain }
    private enum LegacyKeys: String, CodingKey { case repeats }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        hour = try c.decode(Int.self, forKey: .hour)
        minute = try c.decode(Int.self, forKey: .minute)
        label = try c.decodeIfPresent(String.self, forKey: .label) ?? ""
        enabled = try c.decodeIfPresent(Bool.self, forKey: .enabled) ?? true
        snooze = try c.decodeIfPresent(Int.self, forKey: .snooze) ?? 5
        skipUntil = try c.decodeIfPresent(Date.self, forKey: .skipUntil)
        snoozeMax = try c.decodeIfPresent(Int.self, forKey: .snoozeMax) ?? 0
        rise = try c.decodeIfPresent(Bool.self, forKey: .rise) ?? false
        skipHolidays = try c.decodeIfPresent(Bool.self, forKey: .skipHolidays) ?? false
        sunrise = try c.decodeIfPresent(Int.self, forKey: .sunrise) ?? 0
        task = try c.decodeIfPresent(String.self, forKey: .task) ?? "none"
        taskLevel = try c.decodeIfPresent(Int.self, forKey: .taskLevel) ?? 2
        code = try c.decodeIfPresent(String.self, forKey: .code) ?? ""
        wakeCheck = try c.decodeIfPresent(Bool.self, forKey: .wakeCheck) ?? false
        preNotify = try c.decodeIfPresent(Int.self, forKey: .preNotify) ?? 0
        speak = try c.decodeIfPresent(Bool.self, forKey: .speak) ?? false
        date = try c.decodeIfPresent(String.self, forKey: .date) ?? ""
        every = try c.decodeIfPresent(Int.self, forKey: .every) ?? 1
        anchor = try c.decodeIfPresent(String.self, forKey: .anchor) ?? ""
        until = try c.decodeIfPresent(String.self, forKey: .until) ?? ""
        music = try c.decodeIfPresent(String.self, forKey: .music) ?? ""
        musicName = try c.decodeIfPresent(String.self, forKey: .musicName) ?? ""
        link = try c.decodeIfPresent(String.self, forKey: .link) ?? ""
        smart = try c.decodeIfPresent(Int.self, forKey: .smart) ?? 0
        preAlarm = try c.decodeIfPresent(Int.self, forKey: .preAlarm) ?? 0
        sleepPlan = try c.decodeIfPresent(Bool.self, forKey: .sleepPlan) ?? false
        wall = try c.decodeIfPresent(String.self, forKey: .wall) ?? ""
        snoozeShrink = try c.decodeIfPresent(Bool.self, forKey: .snoozeShrink) ?? false
        snoozeEnd = try c.decodeIfPresent(String.self, forKey: .snoozeEnd) ?? ""
        tz = try c.decodeIfPresent(String.self, forKey: .tz) ?? ""
        sun = try c.decodeIfPresent(String.self, forKey: .sun) ?? ""
        sunOffset = try c.decodeIfPresent(Int.self, forKey: .sunOffset) ?? 0
        chain = try c.decodeIfPresent([String].self, forKey: .chain) ?? []
        if let d = try c.decodeIfPresent([Int].self, forKey: .days) {
            days = d
        } else {
            let legacy = try decoder.container(keyedBy: LegacyKeys.self)
            switch try legacy.decodeIfPresent(String.self, forKey: .repeats) {
            case "every": days = Array(1...7)
            case "weekdays": days = Self.weekdays
            default: days = []
            }
        }
    }

    var title: String { label.isEmpty ? L("tools.alarm.defaultLabel") : label }

    /// Kamera isteyen görevler 24 Aralık 2026'da kalktı (patronun kararı, soru 115): kod okutma, fotoğraf ve nesne; eski kayıtta
    /// matematik. Android ile aynı.
    static let cameraTasks: Set<String> = ["code", "photo", "object"]
    static let taskKinds = WakeTask.kinds.filter { !cameraTasks.contains($0) }
    static func effectiveTask(_ task: String, code: String) -> String {
        cameraTasks.contains(task) ? "math" : task
    }

    /// Durdurulunca istenecek görev ve denetim (görev ya da denetim yoksa nil)
    var wakeTask: PendingWakeTask? {
        guard task != "none" || wakeCheck else { return nil }
        let t = Self.effectiveTask(task, code: code)
        return PendingWakeTask(task: t, level: taskLevel, code: code, wakeCheck: wakeCheck, title: title, rise: rise, rings: 0, repeatID: nil,
                               wall: wall.isEmpty ? nil : wall, chain: task == "none" || chain.isEmpty ? nil : chain)
    }
    var timeText: String {
        // Güneşe bağlı alarmda sıradaki çalmanın saati (her gün değişir)
        if !sun.isEmpty, let n = next(after: Date()) { return Fmt.time(n) }
        var c = DateComponents()
        c.hour = hour
        c.minute = minute
        return Fmt.time(Calendar.current.date(from: c) ?? Date())
    }

    static func sunOffsetText(_ m: Int) -> String {
        m == 0 ? L("alarm.sunExact") : (m < 0 ? T("alarm.sunBefore", -m) : T("alarm.sunAfter", m))
    }

    /// Listede saatin altına: "Gün doğumu · 15 dk önce" ya da "Londra saatiyle · burada 10:00"
    var anchorText: String? {
        if !sun.isEmpty { return L(sun == "rise" ? "alarm.base.rise" : "alarm.base.set") + " · " + Self.sunOffsetText(sunOffset) }
        guard !tz.isEmpty else { return nil }
        let city = City.all.first { $0.tz == tz }?.displayName ?? tz.split(separator: "/").last.map { $0.replacingOccurrences(of: "_", with: " ") } ?? tz
        var text = T("alarm.tzCity", city)
        if let n = next(after: Date()) { text += " · " + T("alarm.tzHere", Fmt.time(n)) }
        return text
    }

    /// "Bir kez", "Her gün", "Hafta içi" ya da gün kısaltmaları; belirli tarih, iki haftada bir ve bitiş tarihi eklenir
    var repeatText: String {
        let d = Set(days)
        var text: String
        if d.isEmpty { text = CalendarDay(iso: date).map { Fmt.dayMonth($0.noon(in: .current)) } ?? L("tools.alarm.once") }
        else if d.count == 7 { text = L("alarm.everyDay") }
        else if d == Set(Self.weekdays) { text = L("tools.alarm.weekdays") }
        else { text = days.sorted().map { L("tools.alarm.dayNames.\($0 - 1)") }.joined(separator: " ") }
        if !d.isEmpty && every == 2 { text += " · " + L("alarm.biweekly") }
        if !d.isEmpty, let u = CalendarDay(iso: until) { text += " · " + T("alarm.untilShort", Fmt.dayMonth(u.noon(in: .current))) }
        return text
    }

    /// Esnek tekrar kuralı: bu gün çalar mı (gün, iki haftada bir, belirli tarih, bitiş)
    func allows(_ day: CalendarDay) -> Bool {
        if let u = CalendarDay(iso: until), day > u { return false }
        if days.isEmpty { return CalendarDay(iso: date).map { $0 == day } ?? true }
        guard days.contains(day.weekday + 1) else { return false }
        if every > 1, let a = CalendarDay(iso: anchor) {
            let weeks = (day.adding(days: -day.weekday).dayNumber - a.adding(days: -a.weekday).dayNumber) / 7
            return ((weeks % every) + every) % every == 0
        }
        return true
    }
    /// Haftalık tekrar AlarmKit'in yinelemesiyle kurulamıyorsa (iki haftada bir ya da bitiş tarihi): tek tek kurulur
    var needsPlan: Bool { !days.isEmpty && (every > 1 || !until.isEmpty || anchored) }
    /// Bitiş tarihi geçti ya da belirli tarih geçmişte kaldı: bir daha çalmaz
    func expired(now: Date = Date()) -> Bool { next(after: now) == nil }

    /// ISO gün (1 pazartesi … 7 pazar)
    static func isoWeekday(_ date: Date) -> Int {
        let w = Calendar.current.component(.weekday, from: date) // pazar = 1
        return (w + 5) % 7 + 1
    }

    /// Alarmın saat dilimi: güneşe bağlıysa seçili yerin, şehre bağlıysa o şehrin (2. analiz #132), yoksa telefonun
    var zone: TimeZone {
        if !sun.isEmpty { return AppPlace.stored().zone }
        if !tz.isEmpty, let z = TimeZone(identifier: tz) { return z }
        return .current
    }

    /// Saati telefonun saatinden farklı hesaplanan alarm (AlarmKit'in haftalık tekrarı yetmez, tek tek kurulur)
    var anchored: Bool { !sun.isEmpty || (!tz.isEmpty && TimeZone(identifier: tz) != nil) }

    /// Güneşin doğuşu ya da batışı (o yerin saatiyle gece yarısından dakika; vakit düzeltmesi yok); kutup bölgesinde nil
    static func sunMinutes(_ day: CalendarDay, lat: Double, lon: Double, zone: TimeZone, rise: Bool) -> Int? {
        var p = PrayerTimes.Parameters()
        p.adjustments.sunrise = 0
        p.adjustments.dhuhr = 0
        p.adjustments.maghrib = 0
        let t = PrayerTimes.times(year: day.year, month: day.month, day: day.day, latitude: lat, longitude: lon, timeZone: zone, parameters: p)
        guard let h = rise ? t.sunrise : t.maghrib, h.isFinite else { return nil }
        return Int((h * 60).rounded())
    }

    /// Bu günün (alarmın saat diliminde) çalma anı; güneşe bağlıysa doğuş/batış ± dakika
    func instant(on day: CalendarDay, zone z: TimeZone) -> Date? {
        if sun.isEmpty {
            var cal = Calendar(identifier: .gregorian)
            cal.timeZone = z
            return cal.date(from: DateComponents(year: day.year, month: day.month, day: day.day, hour: hour, minute: minute))
        }
        let p = AppPlace.stored()
        guard let m = Self.sunMinutes(day, lat: p.lat, lon: p.lon, zone: p.zone, rise: sun == "rise") else { return nil }
        let midnight = day.noon(in: p.zone).addingTimeInterval(-12 * 3600)
        return midnight.addingTimeInterval(Double(m + sunOffset) * 60)
    }

    /// `date` sonrasındaki ilk çalma (atlama hesaba katılmaz)
    func occurrence(after date: Date) -> Date? {
        let z = zone
        // Belirli tarih uzakta olabilir: o güne doğrudan bakılır
        if days.isEmpty, let d = CalendarDay(iso: self.date) {
            guard let t = instant(on: d, zone: z), t > date, allows(d) else { return nil }
            return t
        }
        // Güneşe bağlı alarmda eksi kayma önceki güne taşabilir: bir gün geriden başlanır
        let start = CalendarDay(date, timeZone: z).adding(days: -1)
        for add in 0...16 {
            let day = start.adding(days: add)
            guard let t = instant(on: day, zone: z), t > date else { continue }
            if allows(day) { return t }
        }
        return nil
    }

    /// `date` öncesindeki son çalma (günaydın kartı için)
    func occurrence(before date: Date) -> Date? {
        let z = zone
        let start = CalendarDay(date, timeZone: z).adding(days: 1)
        for back in 0...16 {
            let day = start.adding(days: -back)
            guard let t = instant(on: day, zone: z), t <= date else { continue }
            if (days.isEmpty && self.date.isEmpty) || allows(day) { return t }
        }
        return nil
    }

    /// Türkiye resmî tatili mi (calendar.json, tam gün tatil; arife yarım gün sayılmaz)
    static var isHoliday: (Date) -> Bool = { date in
        CalendarData.shared.events(on: CalendarDay(date)).contains { $0.type == "holiday" }
    }

    /// Bu çalma atlanır mı: "sonraki alarmı atla" ya da (tekrarlayan alarmda) resmî tatil
    func blocked(_ t: Date, now: Date) -> Bool {
        if let s = skipUntil, s > now, t < s { return true }
        // Tatil modu (2. analiz #44): tekrarlayan alarmlar duraklatılan günlerde çalmaz
        if !days.isEmpty, AlarmPause.contains(t) { return true }
        return skipHolidays && !days.isEmpty && Self.isHoliday(t)
    }

    /// Sıradaki çalma (atlanan çalma ve tatiller geçilir)
    func next(after now: Date = Date()) -> Date? {
        var t = occurrence(after: now)
        for _ in 0..<120 {
            guard let c = t else { return nil }
            if !blocked(c, now: now) { return c }
            t = occurrence(after: c)
        }
        return t
    }

    /// Elle atlama olmadan (atlanacak çalmayı bulmak için)
    var unskipped: AlarmItem { var c = self; c.skipUntil = nil; return c }

    /// Sıradaki çalma bir resmî tatil yüzünden kaydırıldı mı (listede not için)
    func holidayShifted(now: Date = Date()) -> Bool {
        guard skipHolidays, !days.isEmpty else { return false }
        var plain = self; plain.skipHolidays = false
        return next(after: now) != plain.next(after: now)
    }

    /// Tekrarlayan alarmın kurulum planı: haftalık günler + tek seferlik çalmalar. Önümüzdeki 7 günde atlanan ya da
    /// tatile denk gelen çalmanın günü haftalık tekrardan çıkarılır, o günün sonraki 4 haftası tek seferlik kurulur
    /// (tatil olanlar hariç). Uygulama açılınca ya da arka plan yenilemesinde plan baştan kurulur.
    func plan(now: Date = Date()) -> (days: [Int], fixed: [Date]) {
        // İki haftada bir ya da bitiş tarihli: haftalık yineleme yok, sonraki 8 çalma tek tek
        if needsPlan {
            var fixed: [Date] = [], t = next(after: now)
            while let c = t, fixed.count < 8 { fixed.append(c); t = next(after: c) }
            return ([], fixed)
        }
        var weekly = days, fixed: [Date] = []
        var t = occurrence(after: now)
        let end = now.addingTimeInterval(7 * 86_400)
        while let c = t, c <= end {
            if blocked(c, now: now) {
                let wd = Self.isoWeekday(c)
                weekly.removeAll { $0 == wd }
                for k in 1...4 {
                    if let later = Calendar.current.date(byAdding: .day, value: 7 * k, to: c), !blocked(later, now: now) { fixed.append(later) }
                }
            }
            t = occurrence(after: c)
        }
        return (weekly, fixed)
    }

    /// Gün doğumu ışığı seçili sıradaki alarm (tam ekran saat için): an ve pencere (dakika)
    static func nextSunrise(now: Date = Date()) -> (at: Date, window: Int)? {
        // Alarm anından 15 dk sonrasına kadar ışık yanık kalır: biraz geriden bakılır
        let from = now.addingTimeInterval(-SunriseLight.after)
        return load().filter { $0.enabled && $0.sunrise > 0 }
            .compactMap { a in a.next(after: from).map { ($0, a.sunrise) } }
            .min { $0.0 < $1.0 }
    }

    /// Yaklaşan alarm bildirimleri (sessiz, "Bu alarmı atla" düğmeli): her alarmın sıradaki üç çalması için; özellik
    /// bildirimleriyle aynı listede kurulur (PrayerNotifier.reschedule)
    @MainActor static func preNotifications(now: Date) -> [PlannedNotification] {
        load().filter { $0.enabled && $0.preNotify > 0 }.flatMap { item -> [PlannedNotification] in
            var out: [PlannedNotification] = []
            var t = item.next(after: now)
            while let at = t, out.count < 3 {
                let fire = at.addingTimeInterval(-Double(item.preNotify * 60))
                if fire > now {
                    out.append(PlannedNotification(
                        id: "\(FeatureNotifier.featurePrefix)alarmpre-\(item.id.uuidString)-\(Int(at.timeIntervalSince1970) / 60)",
                        fireAt: fire, title: T("alarm.preTitle", Fmt.time(at)), body: item.title + " · " + L("alarm.preBody"),
                        thread: "alarm", sound: nil, category: AlarmPreNotify.category,
                        passive: true, info: ["alarm": item.id.uuidString, "at": String(at.timeIntervalSince1970)]))
                }
                t = item.next(after: at.addingTimeInterval(60))
            }
            return out
        }
    }

    /// Sakin ön alarmlar (2. analiz #42): her alarmın sıradaki üç çalmasından `preAlarm` dk önce, yumuşak yağmur ve çan sesli
    /// bildirim (prealarm.caf, 28 sn); özellik bildirimleriyle aynı listede kurulur
    @MainActor static func preAlarms(now: Date) -> [PlannedNotification] {
        load().filter { $0.enabled && $0.preAlarm > 0 }.flatMap { item -> [PlannedNotification] in
            var out: [PlannedNotification] = []
            var t = item.next(after: now)
            while let at = t, out.count < 3 {
                let fire = at.addingTimeInterval(-Double(item.preAlarm * 60))
                if fire > now {
                    out.append(PlannedNotification(
                        id: "\(FeatureNotifier.featurePrefix)prealarm-\(item.id.uuidString)-\(Int(at.timeIntervalSince1970) / 60)",
                        fireAt: fire, title: L("alarm.preAlarmTitle"), body: T("alarm.preAlarmBody", Fmt.time(at)),
                        thread: "alarm", sound: UNNotificationSound(named: UNNotificationSoundName("prealarm.caf"))))
                }
                t = item.next(after: at.addingTimeInterval(60))
            }
            return out
        }
    }

    static let storeKey = "alarms"
    static func load() -> [AlarmItem] {
        guard let data = UserDefaults.standard.data(forKey: storeKey) else { return [] }
        return (try? JSONDecoder().decode([AlarmItem].self, from: data)) ?? []
    }
    static func save(_ items: [AlarmItem]) {
        UserDefaults.standard.set(try? JSONEncoder().encode(items), forKey: storeKey)
        AlarmMusic.cleanup(keeping: items)
        WatchSync.shared.refresh() // saat komplikasyonu: sıradaki alarm
    }
}

/// Yaklaşan alarm bildiriminin "Bu alarmı atla" düğmesi (AppDelegate didReceive)
@MainActor
enum AlarmPreNotify {
    static let category = "alarmpre"
    static let skipAction = "skip"

    static var categories: Set<UNNotificationCategory> {
        [UNNotificationCategory(identifier: category,
                                actions: [UNNotificationAction(identifier: skipAction, title: L("alarm.preSkip"), options: [])],
                                intentIdentifiers: [])]
    }

    /// Bildirimdeki alarmın o çalmasını atlar
    static func skip(alarmID: String, at: TimeInterval) async {
        var items = AlarmItem.load()
        guard let i = items.firstIndex(where: { $0.id.uuidString == alarmID }) else { return }
        items[i].skipUntil = Date(timeIntervalSince1970: at + 60)
        AlarmItem.save(items)
        await AlarmCenter.sync(items)
        await PrayerNotifier.reschedule()
    }
}

/// Alarmda saatin sesli söylenmesi (rakip analizi #20): AlarmKit çalarken uygulama kod çalıştıramadığı için zil ve
/// "Saat 07:00" konuşması telefonda bir kez ses dosyasına yazılır (Library/Sounds) ve alarm sesi olarak verilir.
@MainActor
enum AlarmSpeech {
    static let prefix = "alarm-say-"
    static func fileName(_ item: AlarmItem) -> String {
        "\(prefix)\(AppLocale.code)-\(String(format: "%02d%02d", item.hour, item.minute)).caf"
    }
    static func sound(for item: AlarmItem) async -> String? {
        guard item.speak else { return nil }
        let name = fileName(item)
        return await NotificationSounds.make(name: name, text: T("alarm.speakText", item.timeText)) ? name : nil
    }
}

/// Alarm ve zamanlayıcı kurulumu. iOS 26+ AlarmKit: telefon sessizdeyken ve uygulama kapalıyken de gerçek alarm gibi çalar.
/// Daha eski iOS'ta yerel bildirim (sessiz modda çalmaz; ekranda yazar).
@MainActor
enum AlarmCenter {
    static var hasRealAlarms: Bool {
        if #available(iOS 26.0, *) { return true }
        return false
    }

    /// İzin: AlarmKit ya da bildirim
    static func requestAccess() async -> Bool {
        if #available(iOS 26.0, *) { return await KitAlarms.requestAccess() }
        if await PrayerNotifier.authorizationStatus() == .notDetermined, !(await PermissionPrimer.ask(.alarm)) { return false }
        return (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }

    /// Alarm listesini telefona kurar (öncekiler silinir)
    static func sync(_ all: [AlarmItem]) async {
        // "Tüm bildirimler" kapalıyken alarmlar da kurulmaz (1 Ocak 2027, patronun isteği); alarmların kendi ayarı değişmez
        let items = NotifyAll.on ? all : []
        if #available(iOS 26.0, *) {
            await KitAlarms.sync(items)
            return
        }
        let center = UNUserNotificationCenter.current()
        let old = await center.pendingNotificationRequests().map(\.identifier).filter { $0.hasPrefix("alarm-") }
        center.removePendingNotificationRequests(withIdentifiers: old)
        guard await requestAccess() else { return }
        for item in items where item.enabled {
            let content = UNMutableNotificationContent()
            content.title = item.title
            content.body = item.timeText
            if let say = await AlarmSpeech.sound(for: item) ?? AlarmMusic.sound(for: item) {
                content.sound = UNNotificationSound(named: UNNotificationSoundName(say))
            } else {
                content.sound = item.rise ? UNNotificationSound(named: UNNotificationSoundName(AlarmItem.riseSound)) : .default
            }
            if item.days.isEmpty, !item.date.isEmpty {
                guard let at = item.next() else { continue }
                let c = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: at)
                try? await center.add(UNNotificationRequest(identifier: "alarm-\(item.id)-0", content: content, trigger: UNCalendarNotificationTrigger(dateMatching: c, repeats: false)))
                continue
            }
            if item.days.isEmpty || (item.days.count == 7 && item.plan().days.count == 7) {
                var c = DateComponents()
                c.hour = item.hour
                c.minute = item.minute
                let trigger = UNCalendarNotificationTrigger(dateMatching: c, repeats: !item.days.isEmpty)
                try? await center.add(UNNotificationRequest(identifier: "alarm-\(item.id)-0", content: content, trigger: trigger))
                continue
            }
            let plan = item.plan()
            for d in plan.days {
                var c = DateComponents()
                c.hour = item.hour
                c.minute = item.minute
                c.weekday = d % 7 + 1 // Calendar: pazar = 1
                let trigger = UNCalendarNotificationTrigger(dateMatching: c, repeats: true)
                try? await center.add(UNNotificationRequest(identifier: "alarm-\(item.id)-\(d)", content: content, trigger: trigger))
            }
            for (i, date) in plan.fixed.enumerated() {
                let c = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: date)
                let trigger = UNCalendarNotificationTrigger(dateMatching: c, repeats: false)
                try? await center.add(UNNotificationRequest(identifier: "alarm-\(item.id)-f\(i)", content: content, trigger: trigger))
            }
        }
    }

    /// Süresi geçmiş "sonraki alarmı atla" işaretlerini temizler, alarmları normal düzenine döndürür; tatilde
    /// çalmayan alarm varsa planı günde bir yeniler (önümüzdeki tatiller haftalık tekrardan çıkarılır)
    static func refreshSkips(now: Date = Date()) async {
        var items = AlarmItem.load()
        let today = CalendarDay(now).iso
        let holidayPlan = items.contains { $0.enabled && (($0.skipHolidays && !$0.days.isEmpty) || $0.needsPlan || (!$0.days.isEmpty && AlarmPause.range != nil)) }
            && UserDefaults.standard.string(forKey: "alarm.planDay") != today
        guard holidayPlan || items.contains(where: { ($0.skipUntil ?? .distantFuture) <= now }) else { return }
        for i in items.indices where (items[i].skipUntil ?? .distantFuture) <= now { items[i].skipUntil = nil }
        AlarmItem.save(items)
        UserDefaults.standard.set(today, forKey: "alarm.planDay")
        await sync(items)
    }

    /// Zamanlayıcı ya da pomodoro bitişi: verilen anda çalar
    static func schedule(id: UUID, at date: Date, title: String) async {
        if #available(iOS 26.0, *) {
            if await KitAlarms.schedule(id: id, at: date, title: title) { return }
        }
        let content = UNMutableNotificationContent()
        content.title = title
        content.sound = .default
        let interval = max(1, date.timeIntervalSinceNow)
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: interval, repeats: false)
        try? await UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "timer-\(id)", content: content, trigger: trigger))
    }

    static func cancel(id: UUID) {
        if #available(iOS 26.0, *) { KitAlarms.cancel(id: id) }
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["timer-\(id)"])
    }
}

#if canImport(AlarmKit)
@available(iOS 26.0, *)
private struct SaatAlarmData: AlarmMetadata {}

@available(iOS 26.0, *)
@MainActor
enum KitAlarms {
    /// Bu uygulamanın kurduğu alarm kimlikleri (listeden silinenleri iptal etmek için)
    private static let idsKey = "alarmkit.ids"

    static func requestAccess() async -> Bool {
        let manager = AlarmManager.shared
        switch manager.authorizationState {
        case .authorized: return true
        case .denied: return false
        default:
            // Önce kısa açıklama (2. analiz #80)
            guard await PermissionPrimer.ask(.alarm) else { return false }
            return ((try? await manager.requestAuthorization()) ?? .denied) == .authorized
        }
    }

    /// Erteleme ayarı: süre (dk; 0 = yok), kalan erteleme hakkı (-1 = sınırsız) ve kademeli ses
    struct Options {
        var snooze = 0
        var remaining = -1
        var rise = false
        /// Kapatma görevi ve uyanma denetimi: Durdur uygulamayı açar (AlarmStopIntent)
        var wake: PendingWakeTask?
        /// Saati söyleyen ses dosyası (Library/Sounds; AlarmSpeech)
        var soundName: String?
        /// 2. analiz #40: her ertelemede yarıya iner; "HH:MM" sonrasında erteleme düğmesi yok
        var shrink = false
        var snoozeEnd = ""

        init(snooze: Int = 0, remaining: Int = -1, rise: Bool = false) {
            self.snooze = snooze
            self.remaining = remaining
            self.rise = rise
        }

        init(_ item: AlarmItem) {
            self.init(snooze: item.snooze, remaining: item.snoozeMax == 0 ? -1 : item.snoozeMax, rise: item.rise)
            wake = item.wakeTask
            soundName = AlarmMusic.sound(for: item)
            shrink = item.snoozeShrink
            snoozeEnd = item.snoozeEnd
            // Alarm saati son erteleme saatinden sonraysa erteleme düğmesi yok (güneşe bağlıda saat değiştiği için bakılmaz)
            if item.sun.isEmpty, let end = Self.minutes(snoozeEnd), item.hour * 60 + item.minute >= end { remaining = 0 }
        }

        /// "HH:MM" → gece yarısından dakika
        static func minutes(_ hm: String) -> Int? {
            let p = hm.split(separator: ":").compactMap { Int($0) }
            return p.count == 2 ? p[0] * 60 + p[1] : nil
        }

        /// Erteleme düğmesi gösterilir mi
        var canSnooze: Bool { snooze > 0 && remaining != 0 }
    }

    private static func attributes(title: String, options: Options) -> AlarmAttributes<SaatAlarmData> {
        let snooze = options.snooze
        let stop = AlarmButton(text: LocalizedStringResource(stringLiteral: L("tools.alarm.stop")), textColor: .white, systemImageName: "stop.circle")
        let alert: AlarmPresentation.Alert
        if options.canSnooze {
            // Ertele: alarm durur, uygulama aynı adla `snooze` dakika sonrasına tek seferlik alarm kurar (SnoozeAlarmIntent)
            let again = AlarmButton(text: LocalizedStringResource(stringLiteral: T("alarm.snoozeFor", snooze)), textColor: .white,
                                    systemImageName: "zzz")
            alert = AlarmPresentation.Alert(title: LocalizedStringResource(stringLiteral: title), stopButton: stop,
                                            secondaryButton: again, secondaryButtonBehavior: .custom)
        } else {
            alert = AlarmPresentation.Alert(title: LocalizedStringResource(stringLiteral: title), stopButton: stop)
        }
        return AlarmAttributes(presentation: AlarmPresentation(alert: alert), metadata: SaatAlarmData(), tintColor: Theme.accent)
    }

    private static func config(_ schedule: Alarm.Schedule, id: UUID, title: String, options: Options) -> AlarmManager.AlarmConfiguration<SaatAlarmData> {
        AlarmManager.AlarmConfiguration<SaatAlarmData>(
            schedule: schedule, attributes: attributes(title: title, options: options),
            stopIntent: options.wake.map { AlarmStopIntent(alarmID: id.uuidString, wake: $0) },
            secondaryIntent: options.canSnooze
                ? SnoozeAlarmIntent(minutes: options.snooze, label: title, remaining: options.remaining, rise: options.rise, wake: options.wake,
                                    sound: options.soundName, shrink: options.shrink, end: options.snoozeEnd) : nil,
            sound: options.soundName.map { .named($0) } ?? (options.rise ? .named(AlarmItem.riseSound) : .default))
    }

    private static func weekday(_ iso: Int) -> Locale.Weekday {
        [.monday, .tuesday, .wednesday, .thursday, .friday, .saturday, .sunday][max(1, min(7, iso)) - 1]
    }

    static func sync(_ items: [AlarmItem]) async {
        let manager = AlarmManager.shared
        let known = Set((UserDefaults.standard.stringArray(forKey: idsKey) ?? []).compactMap(UUID.init(uuidString:)))
        for id in known { try? manager.cancel(id: id) }
        guard await requestAccess() else { return }
        var scheduled: [String] = []
        let now = Date()
        for item in items where item.enabled {
            var options = Options(item)
            if let say = await AlarmSpeech.sound(for: item) { options.soundName = say }
            let time = Alarm.Schedule.Relative.Time(hour: item.hour, minute: item.minute)
            let skipping = (item.skipUntil ?? .distantPast) > now
            if item.days.isEmpty {
                // Bir kez: atlandıysa sonraki gün
                if !item.date.isEmpty && item.next(after: now) == nil { continue }
                let schedule: Alarm.Schedule = skipping || !item.date.isEmpty || item.anchored
                    ? .fixed(item.next(after: now) ?? now)
                    : .relative(.init(time: time, repeats: .never))
                if (try? await manager.schedule(id: item.id, configuration: config(schedule, id: item.id, title: item.title, options: options))) != nil {
                    scheduled.append(item.id.uuidString)
                }
                continue
            }
            // Haftalık; atlanan ya da tatile denk gelen çalmanın günü haftalık tekrardan çıkar, sonraki haftaları tek
            // seferlik kurulur (uygulama açılışında ya da arka plan yenilemesinde plan yeniden kurulur)
            let plan = item.plan(now: now)
            for later in plan.fixed {
                let extra = UUID()
                if (try? await manager.schedule(id: extra, configuration: config(.fixed(later), id: extra, title: item.title, options: options))) != nil {
                    scheduled.append(extra.uuidString)
                }
            }
            let days = plan.days
            guard !days.isEmpty else { continue }
            let schedule = Alarm.Schedule.relative(.init(time: time, repeats: .weekly(days.map(weekday))))
            if (try? await manager.schedule(id: item.id, configuration: config(schedule, id: item.id, title: item.title, options: options))) != nil {
                scheduled.append(item.id.uuidString)
            }
        }
        UserDefaults.standard.set(scheduled, forKey: idsKey)
    }

    static func schedule(id: UUID, at date: Date, title: String, options: Options = Options()) async -> Bool {
        guard await requestAccess() else { return false }
        return (try? await AlarmManager.shared.schedule(id: id, configuration: config(.fixed(date), id: id, title: title, options: options))) != nil
    }

    static func cancel(id: UUID) {
        try? AlarmManager.shared.cancel(id: id)
    }
}
/// Alarm ekranındaki "ertele" düğmesi: alarm durur, aynı adla `minutes` dakika sonrasına yeni alarm kurulur.
/// `remaining` kalan erteleme hakkıdır (-1 = sınırsız); hak bitince yeni alarmda erteleme düğmesi olmaz.
@available(iOS 26.0, *)
struct SnoozeAlarmIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Snooze"
    static let isDiscoverable = false

    @Parameter(title: "Minutes") var minutes: Int
    @Parameter(title: "Label") var label: String
    @Parameter(title: "Remaining") var remaining: Int
    @Parameter(title: "Rise") var rise: Bool
    /// Kapatma görevi ve uyanma denetimi ertelenen alarmda da sürer (JSON, PendingWakeTask; boşsa yok)
    @Parameter(title: "Wake") var wake: String
    /// Alarmın kendi ses dosyası (müzik kesiti ya da saati söyleyen ses; yoksa nil), ertelenen alarmda da çalar
    @Parameter(title: "Sound") var sound: String?
    /// 2. analiz #40: kısalan erteleme ve son erteleme saati ("HH:MM"; boş = yok)
    @Parameter(title: "Shrink") var shrink: Bool?
    @Parameter(title: "End") var end: String?

    init() {}

    init(minutes: Int, label: String, remaining: Int, rise: Bool, wake: PendingWakeTask?, sound: String? = nil, shrink: Bool = false, end: String = "") {
        self.minutes = minutes
        self.label = label
        self.remaining = remaining
        self.rise = rise
        self.wake = wake.flatMap { try? JSONEncoder().encode($0) }.map { String(decoding: $0, as: UTF8.self) } ?? ""
        self.sound = sound
        self.shrink = shrink
        self.end = end
    }

    func perform() async throws -> some IntentResult {
        WakeGame.noteSnooze() // uyanma oyunu (2. analiz #7): erteleme sayısı
        var left = remaining < 0 ? -1 : max(0, remaining - 1)
        let fire = Date().addingTimeInterval(Double(max(1, minutes) * 60))
        // Ertelenen alarm son erteleme saatinden sonra çalacaksa onda erteleme düğmesi yok
        if let e = KitAlarms.Options.minutes(end ?? "") {
            let c = Calendar.current.dateComponents([.hour, .minute], from: fire)
            if (c.hour ?? 0) * 60 + (c.minute ?? 0) >= e { left = 0 }
        }
        // Kısalan erteleme: sıradaki erteleme süresi yarısı (en az 1 dk)
        let nextMinutes = shrink == true ? max(1, minutes / 2) : minutes
        var options = KitAlarms.Options(snooze: nextMinutes, remaining: left, rise: rise)
        options.shrink = shrink ?? false
        options.snoozeEnd = end ?? ""
        options.wake = try? JSONDecoder().decode(PendingWakeTask.self, from: Data(wake.utf8))
        options.soundName = sound
        _ = await KitAlarms.schedule(id: UUID(), at: fire, title: label, options: options)
        return .result()
    }
}

/// Görevli ya da denetimli alarmda "Durdur": alarm susar, uygulama açılır ve görev istenir (WakeTasks). Görev yapılmazsa
/// alarm 1 dakika sonra yeniden çalar (en çok 10 kez); yalnız denetim varsa 5 dk sonra "Uyanık mısınız?" sorulur.
@available(iOS 26.0, *)
struct AlarmStopIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Stop"
    static let isDiscoverable = false
    static var openAppWhenRun: Bool = true

    @Parameter(title: "Alarm") var alarmID: String
    @Parameter(title: "Wake") var wake: String

    init() {}

    init(alarmID: String, wake: PendingWakeTask) {
        self.alarmID = alarmID
        self.wake = (try? JSONEncoder().encode(wake)).map { String(decoding: $0, as: UTF8.self) } ?? ""
    }

    func perform() async throws -> some IntentResult {
        let id = UUID(uuidString: alarmID)
        let p = try? JSONDecoder().decode(PendingWakeTask.self, from: Data(wake.utf8))
        await MainActor.run {
            if let id { try? AlarmManager.shared.stop(id: id) }
        }
        if let p { await WakeTasks.stopped(p) }
        return .result()
    }
}
#endif


/// Müzik bağlantısı (soru 27): boşsa "", geçersizse nil; şemasız yazılmışsa https:// eklenir (spotify: da kabul). Android'deki
/// MusicLink.normalize ile aynı kural
enum MusicLink {
    static func normalize(_ raw: String) -> String? {
        let t = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if t.isEmpty { return "" }
        if t.hasPrefix("spotify:") { return t }
        let u: String
        if t.contains("://") { u = t } else if t.contains("."), !t.contains(" ") { u = "https://" + t } else { return nil }
        guard let url = URL(string: u), let scheme = url.scheme?.lowercased(), ["https", "http"].contains(scheme),
              let host = url.host, !host.isEmpty else { return nil }
        return u
    }
}

/// "Tüm bildirimler" (1 Ocak 2027, patronun isteği): kapalıyken vakit, özellik ve özet bildirimleri, alarmlar ve
/// sahur/seher alarmları kurulmaz, bekleyenler silinir; tek tek ayarlar değişmez, açınca hepsi geri gelir. Android'de NotifyAll.
enum NotifyAll {
    static let key = "notify.all"
    /// "Tüm bildirimler" 2 Ocak 2027'de kalktı (patronun isteği): hep açık; eski kayıt ilk okumada silinir
    static var on: Bool {
        if UserDefaults.standard.object(forKey: key) != nil { UserDefaults.standard.removeObject(forKey: key) }
        return true
    }

    @MainActor static func apply() async {
        if !on {
            let center = UNUserNotificationCenter.current()
            center.removeAllPendingNotificationRequests()
            center.removeAllDeliveredNotifications()
        }
        await AlarmCenter.sync(AlarmItem.load())
        await RamadanAlarms.sync()
        await PrayerNotifier.reschedule()
    }
}
