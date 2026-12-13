import Foundation

/// Telefondan gelen sıradaki alarmlar ve geri sayımlar (4 Aralık 2026, patronun isteği: "saate bakınca görsün").
/// Saat uygulaması WatchConnectivity ile alır ve App Group'a yazar; komplikasyonlar (WatchWidget) buradan okur.
/// Her satır [ad, Unix saniye]. App Group yoksa (yetki eksik) komplikasyon "Alarm yok" gösterir.
enum PhoneShared {
    static let group = "group.tr.bumba.time"
    static var defaults: UserDefaults { UserDefaults(suiteName: group) ?? .standard }

    struct Item {
        let label: String
        let at: Date
    }

    static func save(alarms: Any?, cds: Any?) {
        let d = defaults
        if let a = alarms as? [[Any]] { d.set(a, forKey: "phone.alarms") }
        if let c = cds as? [[Any]] { d.set(c, forKey: "phone.cds") }
    }

    static func items(_ key: String) -> [Item] {
        ((defaults.array(forKey: key) as? [[Any]]) ?? []).compactMap { r in
            guard r.count == 2, let l = r[0] as? String, let t = (r[1] as? Double) ?? (r[1] as? Int).map(Double.init) else { return nil }
            return Item(label: l, at: Date(timeIntervalSince1970: t))
        }.sorted { $0.at < $1.at }
    }

    static func alarms(after now: Date = Date()) -> [Item] { items("phone.alarms").filter { $0.at > now } }

    /// Geri sayım hedef gününün sonuna kadar gösterilir ("bugün")
    static func countdowns(now: Date = Date()) -> [Item] {
        let today = Calendar.current.startOfDay(for: now)
        return items("phone.cds").filter { $0.at >= today }
    }
}
