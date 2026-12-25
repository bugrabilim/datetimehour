import Foundation

/// Bir konumun vakitleri gerçek anlar olarak: o yerin saat dilimiyle, sitedeki gibi dakikaya yuvarlanmış.
public struct PrayerSchedule: Sendable {
    public struct Entry: Identifiable, Equatable, Sendable {
        public let prayer: Prayer
        public let at: Date
        public var id: String { prayer.rawValue }
    }

    public let latitude: Double
    public let longitude: Double
    public let timeZone: TimeZone
    /// Hesap yöntemi ve ikindi (varsayılan Diyanet)
    public let parameters: PrayerTimes.Parameters
    /// Gün Ramazan mı (yıl, ay, gün; uygulamanın hicri takvimine göre). Ümmü'l-Kura'da Ramazan'da yatsı 120 dk
    /// (`Parameters.forDay`; 26 Aralık 2026). nil ise hiçbir gün Ramazan sayılmaz.
    public let isRamadan: (@Sendable (Int, Int, Int) -> Bool)?

    public init(latitude: Double, longitude: Double, timeZone: TimeZone, parameters: PrayerTimes.Parameters = .diyanet,
                isRamadan: (@Sendable (Int, Int, Int) -> Bool)? = nil) {
        self.latitude = latitude
        self.longitude = longitude
        self.timeZone = timeZone
        self.parameters = parameters
        self.isRamadan = isRamadan
    }

    var calendar: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        return cal
    }

    /// Verilen günün vakitleri, sırayla (oluşmayan vakit listede yer almaz).
    public func entries(on date: Date) -> [Entry] {
        let cal = calendar
        let c = cal.dateComponents([.year, .month, .day], from: date)
        let p = parameters.ramadanIshaMinutes != 0 && (isRamadan?(c.year!, c.month!, c.day!) ?? false)
            ? parameters.forDay(ramadan: true) : parameters
        let day = PrayerTimes.times(year: c.year!, month: c.month!, day: c.day!,
                                    latitude: latitude, longitude: longitude, timeZone: timeZone, parameters: p)
        let start = cal.startOfDay(for: date)
        return Prayer.allCases.compactMap { p in
            day.minutes(p).map { Entry(prayer: p, at: start.addingTimeInterval(TimeInterval($0 * 60))) }
        }
    }

    /// Şu andan sonraki ilk vakit (bugün kalmadıysa yarının ilk vakti).
    public func next(after now: Date) -> Entry? {
        for add in 0...1 {
            guard let day = calendar.date(byAdding: .day, value: add, to: now) else { continue }
            if let e = entries(on: day).first(where: { $0.at > now }) { return e }
        }
        return nil
    }
}
