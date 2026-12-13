import Foundation
import WatchConnectivity

/// Apple Watch'a seçili yeri, sıradaki alarmları ve geri sayımları gönderir (WatchConnectivity uygulama bağlamı); saat
/// uygulamasında "iPhone'daki yer" seçiliyken vakitler bu yerle hesaplanır. Saat eşlenmemişse ya da saat uygulaması
/// kurulu değilse hiçbir şey gönderilmez; veri yalnız telefon ile saat arasında gider.
final class WatchSync: NSObject, WCSessionDelegate {
    static let shared = WatchSync()

    func start() {
        guard WCSession.isSupported() else { return }
        WCSession.default.delegate = self
        WCSession.default.activate()
    }

    func send(_ place: AppPlace) {
        guard WCSession.isSupported() else { return }
        let s = WCSession.default
        guard s.activationState == .activated, s.isPaired, s.isWatchAppInstalled else { return }
        // Dünya saatleri listesinin ilk 8 yeri ("ad|saat dilimi"; 2. analiz #137, saatteki dünya saati)
        let world = WorldEntry.list(UserDefaults.standard.string(forKey: "world") ?? City.defaultKeys)
            .prefix(8).map { "\($0.displayName)|\($0.zone.identifier)" }
        // Vakit yöntemi (seçilmediyse yere göre varsayılan): saat aynı vakitleri göstersin
        let state = Self.phoneState()
        try? s.updateApplicationContext(["name": place.name, "lat": place.lat, "lon": place.lon, "tz": place.zone.identifier,
                                         "world": Array(world), "method": PrayerMethod.id(for: place),
                                         "hanafi": PrayerMethod.hanafi(for: place),
                                         "alarms": state.alarms, "cds": state.cds])
        // Komplikasyon saat yüzündeyse alarm/geri sayım değişikliği öncelikli gider (günlük sınırlı; yalnız değişince)
        let sig = "\(state.alarms)|\(state.cds)"
        if sig != lastState, s.isComplicationEnabled, s.remainingComplicationUserInfoTransfers > 0 {
            s.transferCurrentComplicationUserInfo(["alarms": state.alarms, "cds": state.cds])
        }
        lastState = sig
    }

    private var lastState = ""

    /// Alarm ya da geri sayım kaydedilince (saat komplikasyonları)
    func refresh() {
        DispatchQueue.main.async { WatchSync.shared.send(AppPlace.stored()) }
    }

    /// Saate bakınca görünenler (4 Aralık 2026): sıradaki 4 alarm çalması ve en yakın 5 geri sayım; her satır
    /// [ad, Unix saniye]. Tekrarlayan alarmın sonraki çalması da gider ki saat telefon yanında olmasa da ilerlesin.
    static func phoneState(now: Date = Date()) -> (alarms: [[Any]], cds: [[Any]]) {
        let alarms = AlarmItem.load().filter(\.enabled).flatMap { a -> [(String, Date)] in
            guard let first = a.next(after: now) else { return [] }
            var out = [(a.title, first)]
            if !a.days.isEmpty, let second = a.next(after: first.addingTimeInterval(1)) { out.append((a.title, second)) }
            return out
        }.sorted { $0.1 < $1.1 }.prefix(4)
        let cds = CountdownItem.load().filter { $0.archived != true }
            .map { ($0.label, $0.effective(now: now)) }.filter { $0.1 >= now }.sorted { $0.1 < $1.1 }.prefix(5)
        return (alarms.map { [$0.0, $0.1.timeIntervalSince1970] }, cds.map { [$0.0, $0.1.timeIntervalSince1970] })
    }

    func session(_ session: WCSession, activationDidCompleteWith activationState: WCSessionActivationState, error: Error?) {
        DispatchQueue.main.async { WatchSync.shared.send(AppPlace.stored()) }
    }

    func sessionDidBecomeInactive(_ session: WCSession) {}

    func sessionDidDeactivate(_ session: WCSession) { session.activate() }
}
