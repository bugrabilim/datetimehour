import Foundation
import UIKit
import UserNotifications
import SaatCore

/// Bildirim tercihleri (UserDefaults; ekranlar @AppStorage ile aynı anahtarları kullanır).
enum NotificationPrefs {
    static let enabledKey = "notify.enabled"
    static let prayersKey = "notify.prayers"
    static let leadKey = "notify.lead"
    static let defaultPrayers = encode(PrayerAlerts.Settings.defaultPrayers)
    /// Duraklatma (27 Aralık 2026, patronun isteği): vakit, Cuma, Rashdul Qiblat ve sünnet oruç bildirimleri bu ana kadar
    /// gelmez (Unix saniye; yerel gece yarısı). Ayarlar bozulmaz, süre bitince kendiliğinden açılır. Android'deki NotifyPrefs ile aynı.
    static let pausedKey = "notify.pausedUntil"
    static let pauseDays = [0, 1, 3, 7, 14]

    static func pausedUntil(_ now: Date = Date()) -> Date? {
        let t = UserDefaults.standard.double(forKey: pausedKey)
        return t > now.timeIntervalSince1970 ? Date(timeIntervalSince1970: t) : nil
    }

    /// `days` gün sonraki yerel gece yarısına kadar duraklatır; 0 kaldırır
    static func pause(days: Int) {
        let cal = Calendar.current
        if days > 0, let end = cal.date(byAdding: .day, value: days, to: cal.startOfDay(for: Date())) {
            UserDefaults.standard.set(end.timeIntervalSince1970, forKey: pausedKey)
        } else {
            UserDefaults.standard.removeObject(forKey: pausedKey)
        }
    }

    static func decode(_ raw: String) -> Set<Prayer> {
        Set(raw.split(separator: ",").compactMap { Prayer(rawValue: String($0)) })
    }

    static func encode(_ set: Set<Prayer>) -> String {
        Prayer.allCases.filter(set.contains).map(\.rawValue).joined(separator: ",")
    }

    static var current: PrayerAlerts.Settings {
        let d = UserDefaults.standard
        // Varsayılan açık (30 Ekim 2026, sahibin isteği: her özelliğin bildirimi açık gelir, kullanıcı kapatır)
        var perLead: [Prayer: Int] = [:]
        var days: [Prayer: Set<Int>] = [:]
        for p in Prayer.allCases {
            if let v = d.object(forKey: perLeadKey(p)) as? Int, v >= 0 { perLead[p] = v }
            let set = daysOf(p)
            if !set.isEmpty { days[p] = set }
        }
        return .init(enabled: d.object(forKey: enabledKey) as? Bool ?? true,
                     prayers: decode(d.string(forKey: prayersKey) ?? defaultPrayers),
                     leadMinutes: d.integer(forKey: leadKey), perLead: perLead, days: days)
    }

    // Vakte göre ayar (2. analiz #54): notify.p.<vakit>.lead (-1/yok = genel), .sound ("" = genel), .days (ISO gün, virgülle)
    static func perLeadKey(_ p: Prayer) -> String { "notify.p.\(p.rawValue).lead" }
    static func perSoundKey(_ p: Prayer) -> String { "notify.p.\(p.rawValue).sound" }
    static func perDaysKey(_ p: Prayer) -> String { "notify.p.\(p.rawValue).days" }

    static func daysOf(_ p: Prayer) -> Set<Int> {
        let raw = UserDefaults.standard.string(forKey: perDaysKey(p)) ?? ""
        return Set(raw.split(separator: ",").compactMap { Int($0) }.filter { (1...7).contains($0) })
    }

    static func soundMode(_ p: Prayer) -> SoundMode {
        SoundMode(rawValue: UserDefaults.standard.string(forKey: perSoundKey(p)) ?? "") ?? .current
    }
}

/// Vakit ve özellik bildirimlerini (FeatureNotifier) telefonda kurar. iOS en çok 64 bekleyen yerel bildirim tutar:
/// saat başı bildirimleri saat başına bir yinelenen kayıt, geri kalan yer zamana göre sıralı tek seferlik bildirimlere
/// verilir; vakitler açıksa sonunda "uygulamayı açın" hatırlatması. Uygulama her açıldığında, arka plan yenilemesinde,
/// il ya da tercih değişince liste baştan kurulur.
@MainActor
enum PrayerNotifier {
    private static var generation = 0

    static func authorizationStatus() async -> UNAuthorizationStatus {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
    }

    static func isAllowed(_ status: UNAuthorizationStatus) -> Bool {
        status == .authorized || status == .provisional || status == .ephemeral
    }

    static func requestAuthorization() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    /// Bu süreçte açılış sayıldı mı (uygulama her ön plana gelişinde değil, süreç başına bir kez)
    private static var launchCounted = false

    /// Kurulumda Vakitler'e "Evet" denince: izin hemen (sistem penceresi; açıklamayı kurulum zaten yaptı)
    static func askNow() async {
        UserDefaults.standard.set(true, forKey: "notify.asked")
        if await authorizationStatus() == .notDetermined { _ = await requestAuthorization() }
        await reschedule()
    }

    /// Bildirim izni bir kez sorulur (bildirimler varsayılan açık), sonra yalnız Ayarlar'dan. Kurulumda Vakitler'e "Evet"
    /// denmediyse uygulamanın ikinci açılışında (sahibin isteği, 15 Kasım 2026)
    static func askOnce() async {
        let d = UserDefaults.standard
        if !launchCounted {
            launchCounted = true
            d.set(d.integer(forKey: "notify.launches") + 1, forKey: "notify.launches")
        }
        // Kurulum sihirbazı sürerken ve ilk açılışta sorulmaz
        guard !d.bool(forKey: "notify.asked"), !Onboarding.pending, d.integer(forKey: "notify.launches") >= 2 else { return }
        d.set(true, forKey: "notify.asked")
        // Önce kısa açıklama (2. analiz #80); "Şimdi değil"de sistem penceresi açılmaz, Ayarlar › Bildirimler'den istenir
        if await authorizationStatus() == .notDetermined, await PermissionPrimer.ask(.notify) { _ = await requestAuthorization() }
    }

    /// Bu planın kurduğu bildirimler (alarm ve zamanlayıcı bildirimleri ayrı, onlara dokunulmaz)
    private static func isPlanned(_ id: String) -> Bool {
        id.hasPrefix("prayer-") || id == "reopen" || id.hasPrefix(FeatureNotifier.featurePrefix)
            || id.hasPrefix(FeatureNotifier.hourlyPrefix)
    }

    static func reschedule() async {
        generation += 1
        let mine = generation
        let center = UNUserNotificationCenter.current()
        let old = await center.pendingNotificationRequests().map(\.identifier).filter(isPlanned)
        center.removePendingNotificationRequests(withIdentifiers: old)
        guard mine == generation else { return }
        let status = await authorizationStatus()
        guard isAllowed(status), mine == generation else { return }

        let settings = NotificationPrefs.current
        let place = AppPlace.stored()
        let now = Date()
        var planned: [PlannedNotification] = []
        if settings.enabled {
            // Duraklatılmışsa plan duraklatmanın bittiği andan başlar
            let alerts = PrayerAlerts.plan(schedule: place.schedule, settings: settings, now: NotificationPrefs.pausedUntil(now) ?? now)
            // Her vakit için ses bir kez üretilir (sesli duyuru vakit adını söyler)
            var sounds: [Prayer: UNNotificationSound] = [:]
            NotificationSounds.removeStale(keeping: Set(Prayer.allCases.map { NotificationSounds.fileName($0, lead: settings.lead($0)) }))
            for prayer in Set(alerts.map(\.prayer)) {
                sounds[prayer] = await NotificationSounds.sound(for: prayer, lead: settings.lead(prayer),
                                                                mode: NotificationPrefs.soundMode(prayer))
                guard mine == generation else { return }
            }
            planned += alerts.map { a in
                let name = a.prayer.ramadanName(at: a.prayerAt, zone: place.zone)
                let lead = settings.lead(a.prayer)
                return PlannedNotification(
                    id: "prayer-\(Int(a.prayerAt.timeIntervalSince1970))-\(a.prayer.rawValue)", fireAt: a.fireAt,
                    title: lead > 0
                        ? String(format: L("notify.title.before"), name, String(lead))
                        : String(format: L("notify.title.now"), name),
                    body: "\(place.name) · \(place.hm(a.prayerAt))", thread: "prayer", sound: sounds[a.prayer] ?? .default,
                    category: PrayerSnooze.category,
                    // Uzun basınca açılan içerik (NotifyContent uzantısı): vakte kalan süre ve kıble yönü
                    info: ["prayerAt": String(Int(a.prayerAt.timeIntervalSince1970)), "prayer": name,
                           "lat": String(place.lat), "lon": String(place.lon), "place": place.name]
                        .merging(NotificationSounds.effective(NotificationPrefs.soundMode(a.prayer), prayer: a.prayer, lead: lead) == .adhan
                                 ? ["adhan": AdhanVoice.current.resource] : [:]) { a, _ in a })
            }
        }
        planned += await FeatureNotifier.planned(place: place, now: now)
        guard mine == generation else { return }

        let hourly = await FeatureNotifier.hourlyRequests()
        guard mine == generation else { return }
        let room = max(0, 63 - hourly.count - GeoAlarms.activeCount)
        let kept = Array(planned.sorted { $0.fireAt < $1.fireAt }.prefix(room))
        var requests = hourly + kept.map { p -> UNNotificationRequest in
            let content = UNMutableNotificationContent()
            content.title = p.title
            content.body = p.body
            content.sound = p.sound
            content.threadIdentifier = p.thread
            if let c = p.category { content.categoryIdentifier = c }
            if p.passive { content.interruptionLevel = .passive }
            if !p.info.isEmpty { content.userInfo = p.info }
            return UNNotificationRequest(identifier: p.id, content: content, trigger: trigger(at: p.fireAt))
        }
        if settings.enabled, let last = kept.last {
            let content = UNMutableNotificationContent()
            content.title = L("notify.heading")
            content.body = L("notify.reopen")
            requests.append(UNNotificationRequest(identifier: "reopen", content: content,
                                                  trigger: trigger(at: last.fireAt.addingTimeInterval(30 * 60))))
        }
        for r in requests {
            guard mine == generation else { return } // daha yeni bir kurulum başladı
            try? await center.add(r)
        }
    }

    /// Anı Türkiye saatiyle tam tarih olarak verir: cihazın saat dilimi değişse de vakit kaymaz.
    private static func trigger(at date: Date) -> UNCalendarNotificationTrigger {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = PrayerSchedule.zone
        var c = cal.dateComponents([.year, .month, .day, .hour, .minute, .second], from: date)
        c.calendar = cal
        c.timeZone = PrayerSchedule.zone
        return UNCalendarNotificationTrigger(dateMatching: c, repeats: false)
    }
}

/// Uygulama açıkken gelen bildirim de afiş ve sesle gösterilir.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        MainActor.assumeIsolated { UNUserNotificationCenter.current().setNotificationCategories(AlarmPreNotify.categories.union(PrayerSnooze.categories)) }
        return true
    }

    /// Yaklaşan alarm bildirimindeki "Bu alarmı atla"
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        let info = response.notification.request.content.userInfo
        // Vakit bildiriminde "5 dk sonra hatırlat" (2. analiz #164)
        if response.actionIdentifier == PrayerSnooze.action {
            PrayerSnooze.snooze(response.notification.request.content)
            completionHandler()
            return
        }
        if response.actionIdentifier == AlarmPreNotify.skipAction, let id = info["alarm"] as? String,
           let at = (info["at"] as? String).flatMap(TimeInterval.init) {
            Task { @MainActor in
                await AlarmPreNotify.skip(alarmID: id, at: at)
                completionHandler()
            }
            return
        }
        // Bildirime dokununca geldiği ekran açılır (hava → Hava, takvim → Takvim, uyku → Uyku …; Android'deki gibi)
        if response.actionIdentifier == UNNotificationDefaultActionIdentifier,
           let path = NotificationRoute.path(for: response.notification.request.identifier) {
            Task { @MainActor in
                Router.shared.handle(URL(string: "saattarih://\(path)")!)
                completionHandler()
            }
            return
        }
        completionHandler()
    }

    /// Tam ekranda yön kilidi (OrientationLock)
    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        MainActor.assumeIsolated { OrientationLock.mask }
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        // Uygulama açıkken ezan uygulamanın içinde çalar: bildirim afişi kalkınca sistem sesi yarıda kesiliyordu
        // (25 Aralık 2026, patronun bildirimi). Uygulama kapalıyken ses sistemin elindedir.
        if let res = notification.request.content.userInfo["adhan"] as? String {
            MainActor.assumeIsolated { NotificationSounds.playAdhan(resource: res) }
            completionHandler([.banner, .list])
            return
        }
        completionHandler([.banner, .list, .sound])
    }
}

/// Bildirim kimliğinden açılacak ekran (saattarih://<yol>; `Router.handle`). Bilinmeyen kimlikte uygulama yalnız açılır.
enum NotificationRoute {
    static func path(for identifier: String) -> String? {
        var id = identifier
        if id.hasPrefix("snooze-") { id.removeFirst("snooze-".count) }
        if id.hasPrefix(FeatureNotifier.featurePrefix) { id.removeFirst(FeatureNotifier.featurePrefix.count) }
        if id == "reopen" { return "prayer" }
        let head = id.split(separator: "-").first.map(String.init) ?? id
        switch head {
        case "prayer", "fast", "fri": return "prayer"
        case "rashdul": return "qibla"
        case "weather": return "weather"
        // Tebrik kartı olan özel gün (kandil, bayram…): bildirim tebrik kartını açar (10 Aralık 2026, patronun isteği)
        case "cal":
            if let day = CalendarDay(iso: String(id.dropFirst(4))), Greetings.occasionOn(day) != nil { return "greet" }
            return "calendar"
        case "isbat": return "calendar"
        case "season", "sunrise", "sunset", "goldenam", "goldenpm", "noon", "dawn", "dusk": return "seasons"
        case "moon": return "moon"
        case "sky": return "sky"
        case "photo": return "photo"
        case "dst", "wdst": return "world"
        case "hourly": return "clock"
        case "bed", "habits": return "sleep"
        case "cd", "timer": return "timer"
        case "alarm", "alarmpre", "prealarm": return "alarm"
        default: return nil
        }
    }
}

/// Vakit bildiriminde "5 dk sonra hatırlat" (2. analiz #164): aynı bildirim 5 dakika sonra yeniden gelir
enum PrayerSnooze {
    static let category = "prayer"
    static let action = "prayer-snooze"

    static var categories: Set<UNNotificationCategory> {
        [UNNotificationCategory(identifier: category,
                                actions: [UNNotificationAction(identifier: action, title: L("notify.snooze"), options: [])],
                                intentIdentifiers: [])]
    }

    static func snooze(_ content: UNNotificationContent) {
        guard let copy = content.mutableCopy() as? UNMutableNotificationContent else { return }
        let request = UNNotificationRequest(identifier: "snooze-prayer-\(Int(Date().timeIntervalSince1970))", content: copy,
                                            trigger: UNTimeIntervalNotificationTrigger(timeInterval: 300, repeats: false))
        UNUserNotificationCenter.current().add(request)
    }
}
