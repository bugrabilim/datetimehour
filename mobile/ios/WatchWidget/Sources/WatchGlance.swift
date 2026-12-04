import AppIntents
import SaatCore
import SwiftUI
import WidgetKit

/*
 * Saate bakınca görünenler (4 Aralık 2026, patronun isteği: "saatlerde widget olsun, uygulamayı açmadan saate bakınca
 * görsün"; seçim: saat + tarih + hava, sıradaki alarm, tarih ve gün, geri sayım). Alarm ve geri sayım iPhone'daki
 * uygulamadan gelir (WatchSync → PhonePlace → App Group, PhoneShared.swift); hava Open-Meteo'dan (hava komplikasyonu gibi).
 */

// MARK: Saat, tarih ve hava

struct WatchClockWeatherEntry: TimelineEntry {
    let date: Date
    let temp: Int?
    let code: Int
}

/// Önümüzdeki 60 dakikanın her dakikası için bir kayıt (saat akar), hava saatte bir
struct WatchClockWeatherProvider: AppIntentTimelineProvider {
    func placeholder(in context: Context) -> WatchClockWeatherEntry { WatchClockWeatherEntry(date: Date(), temp: 18, code: 2) }

    func snapshot(for configuration: ProvinceIntent, in context: Context) async -> WatchClockWeatherEntry {
        let place = await configuration.resolvePlace()
        let w = await WatchWeather.fetch(lat: place.schedule.latitude, lon: place.schedule.longitude)
        return WatchClockWeatherEntry(date: Date(), temp: w?.0 ?? 18, code: w?.1 ?? 2)
    }

    func timeline(for configuration: ProvinceIntent, in context: Context) async -> Timeline<WatchClockWeatherEntry> {
        let place = await configuration.resolvePlace()
        let w = await WatchWeather.fetch(lat: place.schedule.latitude, lon: place.schedule.longitude)
        let now = Date()
        let minute = Calendar.current.dateInterval(of: .minute, for: now)?.start ?? now
        let entries = (0..<60).map { i in
            WatchClockWeatherEntry(date: i == 0 ? now : minute.addingTimeInterval(Double(i) * 60), temp: w?.0, code: w?.1 ?? 2)
        }
        return Timeline(entries: entries, policy: .atEnd)
    }

    func recommendations() -> [AppIntentRecommendation<ProvinceIntent>] {
        ProvinceEntity.all.map { e in
            var i = ProvinceIntent()
            i.province = e
            return AppIntentRecommendation(intent: i, description: e.name)
        }
    }
}

struct WatchClockWeatherWidget: Widget {
    var body: some WidgetConfiguration {
        AppIntentConfiguration(kind: "watch-clock-weather", intent: ProvinceIntent.self, provider: WatchClockWeatherProvider()) { entry in
            WatchClockWeatherView(entry: entry)
        }
        .configurationDisplayName(L("watch.clockWeather.name"))
        .description(L("watch.clockWeather.desc"))
        .supportedFamilies([.accessoryRectangular, .accessoryInline])
    }
}

struct WatchClockWeatherView: View {
    @Environment(\.widgetFamily) private var family
    let entry: WatchClockWeatherEntry

    var body: some View {
        let temp = entry.temp.map { "\($0)°" } ?? "–"
        let day = entry.date.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated))
        Group {
            if family == .accessoryInline {
                Label(day + " · " + temp, systemImage: WatchWeather.symbol(entry.code))
            } else {
                HStack(spacing: 6) {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(entry.date, format: .dateTime.hour().minute())
                            .font(.system(size: 30, weight: .semibold, design: .rounded)).monospacedDigit()
                            .minimumScaleFactor(0.6).lineLimit(1)
                            .widgetAccentable()
                        Text(day).font(.caption2).lineLimit(1).minimumScaleFactor(0.7)
                    }
                    Spacer(minLength: 2)
                    VStack(spacing: 0) {
                        Image(systemName: WatchWeather.symbol(entry.code)).font(.title3)
                        Text(temp).font(.system(size: 15, weight: .semibold, design: .rounded))
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .containerBackground(for: .widget) { Color.clear }
    }
}

// MARK: Tarih ve gün

struct WatchDateWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "watch-date", provider: WatchDayProvider()) { entry in
            WatchDateView(entry: entry)
        }
        .configurationDisplayName(L("watch.date.name"))
        .description(L("watch.date.desc"))
        .supportedFamilies([.accessoryCircular, .accessoryRectangular, .accessoryInline, .accessoryCorner])
    }
}

struct WatchDateView: View {
    @Environment(\.widgetFamily) private var family
    let entry: WatchDayEntry

    var body: some View {
        let d = entry.date
        let weekday = d.formatted(.dateTime.weekday(.abbreviated))
        Group {
            switch family {
            case .accessoryInline:
                Text(d.formatted(.dateTime.weekday(.wide).day().month(.wide)))
            case .accessoryCircular:
                VStack(spacing: -2) {
                    Text(weekday.uppercased()).font(.system(size: 11, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.6)
                        .widgetAccentable()
                    Text(d.formatted(.dateTime.day())).font(.system(size: 22, weight: .bold, design: .rounded))
                }
            case .accessoryCorner:
                Text(d.formatted(.dateTime.day())).font(.system(size: 20, weight: .bold, design: .rounded))
                    .widgetLabel { Text(d.formatted(.dateTime.weekday(.wide).month(.abbreviated))) }
            default:
                VStack(alignment: .leading, spacing: 1) {
                    Text(d.formatted(.dateTime.weekday(.wide))).font(.headline).widgetAccentable().lineLimit(1)
                    Text(d.formatted(.dateTime.day().month(.wide).year())).font(.body).lineLimit(1).minimumScaleFactor(0.7)
                    if let h = Hijri.date(d) {
                        Text(h.text).font(.caption2).foregroundStyle(.secondary).lineLimit(1).minimumScaleFactor(0.7)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .containerBackground(for: .widget) { Color.clear }
    }
}

// MARK: Sıradaki alarm

struct WatchPhoneEntry: TimelineEntry {
    let date: Date
    let item: PhoneShared.Item?
}

/// Şu an ve her alarm çalmasından hemen sonra bir kayıt (sıradaki kendiliğinden geçer)
struct WatchAlarmProvider: TimelineProvider {
    func placeholder(in context: Context) -> WatchPhoneEntry {
        WatchPhoneEntry(date: Date(), item: PhoneShared.Item(label: "", at: Date().addingTimeInterval(8 * 3600)))
    }

    func getSnapshot(in context: Context, completion: @escaping (WatchPhoneEntry) -> Void) {
        completion(context.isPreview ? placeholder(in: context) : WatchPhoneEntry(date: Date(), item: PhoneShared.alarms().first))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<WatchPhoneEntry>) -> Void) {
        let now = Date()
        let list = PhoneShared.alarms(after: now)
        var entries = [WatchPhoneEntry(date: now, item: list.first)]
        for (i, a) in list.enumerated() {
            entries.append(WatchPhoneEntry(date: a.at.addingTimeInterval(1), item: i + 1 < list.count ? list[i + 1] : nil))
        }
        completion(Timeline(entries: entries, policy: .never))
    }
}

struct WatchAlarmWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "watch-next-alarm", provider: WatchAlarmProvider()) { entry in
            WatchAlarmView(entry: entry)
        }
        .configurationDisplayName(L("watch.alarm.name"))
        .description(L("watch.alarm.desc"))
        .supportedFamilies([.accessoryCircular, .accessoryRectangular, .accessoryInline, .accessoryCorner])
    }
}

struct WatchAlarmView: View {
    @Environment(\.widgetFamily) private var family
    let entry: WatchPhoneEntry

    var body: some View {
        Group {
            if let a = entry.item {
                let time = a.at.formatted(.dateTime.hour().minute())
                switch family {
                case .accessoryInline:
                    Label(time, systemImage: "alarm.fill")
                case .accessoryCircular:
                    VStack(spacing: 0) {
                        Image(systemName: "alarm.fill").font(.system(size: 13)).widgetAccentable()
                        Text(time).font(.system(size: 14, weight: .bold, design: .rounded)).minimumScaleFactor(0.6).lineLimit(1)
                    }
                case .accessoryCorner:
                    Image(systemName: "alarm.fill").font(.system(size: 18)).widgetLabel { Text(time) }
                default:
                    VStack(alignment: .leading, spacing: 1) {
                        Label(L("watch.alarm.name"), systemImage: "alarm.fill").font(.caption2).foregroundStyle(.secondary).lineLimit(1)
                        Text(time).font(.system(size: 24, weight: .semibold, design: .rounded)).widgetAccentable()
                        HStack(spacing: 4) {
                            if !a.label.isEmpty { Text(a.label).lineLimit(1) }
                            Text(a.at, style: .relative).monospacedDigit().lineLimit(1)
                        }
                        .font(.caption2)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            } else {
                switch family {
                case .accessoryInline: Label(L("watch.alarm.none"), systemImage: "alarm")
                case .accessoryRectangular:
                    Label(L("watch.alarm.none"), systemImage: "alarm").font(.headline).frame(maxWidth: .infinity, alignment: .leading)
                default: Image(systemName: "alarm").font(.title3)
                }
            }
        }
        .containerBackground(for: .widget) { Color.clear }
    }
}

// MARK: Geri sayım

/// Şu an, sonraki 7 gece yarısı ve hedef anı (kalan gün kendiliğinden azalır)
struct WatchCountdownProvider: TimelineProvider {
    func placeholder(in context: Context) -> WatchPhoneEntry {
        WatchPhoneEntry(date: Date(), item: PhoneShared.Item(label: "🎂 " + L("watch.countdown.name"), at: Date().addingTimeInterval(12 * 86400)))
    }

    func getSnapshot(in context: Context, completion: @escaping (WatchPhoneEntry) -> Void) {
        completion(context.isPreview ? placeholder(in: context) : WatchPhoneEntry(date: Date(), item: PhoneShared.countdowns().first))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<WatchPhoneEntry>) -> Void) {
        let now = Date(), cal = Calendar.current
        let midnights = (1...7).compactMap { cal.date(byAdding: .day, value: $0, to: cal.startOfDay(for: now)) }
        var dates = [now] + midnights
        if let t = PhoneShared.countdowns(now: now).first?.at, t > now { dates.append(t) }
        let entries = dates.sorted().map { WatchPhoneEntry(date: $0, item: PhoneShared.countdowns(now: $0).first) }
        completion(Timeline(entries: entries, policy: .atEnd))
    }
}

struct WatchCountdownWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "watch-countdown", provider: WatchCountdownProvider()) { entry in
            WatchCountdownView(entry: entry)
        }
        .configurationDisplayName(L("watch.countdown.name"))
        .description(L("watch.countdown.desc"))
        .supportedFamilies([.accessoryCircular, .accessoryRectangular, .accessoryInline, .accessoryCorner])
    }
}

struct WatchCountdownView: View {
    @Environment(\.widgetFamily) private var family
    let entry: WatchPhoneEntry

    /// Kalan takvim günü (hedef günü 0)
    private func days(_ at: Date) -> Int {
        let cal = Calendar.current
        return cal.dateComponents([.day], from: cal.startOfDay(for: entry.date), to: cal.startOfDay(for: at)).day ?? 0
    }

    private static func daysText(_ n: Int, style: DateComponentsFormatter.UnitsStyle) -> String {
        let f = DateComponentsFormatter()
        f.allowedUnits = [.day]
        f.unitsStyle = style
        return f.string(from: DateComponents(day: n)) ?? "\(n)"
    }

    var body: some View {
        Group {
            if let c = entry.item {
                let icon = c.label.split(separator: " ", maxSplits: 1).first.map(String.init) ?? "⏳"
                let n = days(c.at)
                // Son gün: saat yüzünde akan süre; geçtiyse (hedef günü) 0
                let soon = n <= 0
                switch family {
                case .accessoryInline:
                    if soon && c.at > entry.date { Text(icon + " ") + Text(c.at, style: .timer) }
                    else { Text(verbatim: icon + " " + Self.daysText(max(n, 0), style: .short)) }
                case .accessoryCircular:
                    VStack(spacing: -1) {
                        Text(verbatim: icon).font(.system(size: 14))
                        if soon && c.at > entry.date {
                            Text(c.at, style: .timer).font(.system(size: 11, weight: .bold, design: .rounded)).monospacedDigit().minimumScaleFactor(0.5)
                        } else {
                            Text(verbatim: "\(max(n, 0))").font(.system(size: 18, weight: .bold, design: .rounded)).widgetAccentable()
                        }
                    }
                case .accessoryCorner:
                    Text(verbatim: icon).font(.system(size: 20))
                        .widgetLabel { Text(verbatim: Self.daysText(max(n, 0), style: .abbreviated)) }
                default:
                    VStack(alignment: .leading, spacing: 1) {
                        Text(c.label).font(.headline).lineLimit(1).minimumScaleFactor(0.7)
                        if soon && c.at > entry.date {
                            Text(c.at, style: .timer).font(.system(size: 22, weight: .semibold, design: .rounded)).monospacedDigit().widgetAccentable()
                        } else {
                            Text(verbatim: Self.daysText(max(n, 0), style: .full)).font(.system(size: 20, weight: .semibold, design: .rounded))
                                .widgetAccentable().lineLimit(1).minimumScaleFactor(0.6)
                        }
                        Text(c.at.formatted(.dateTime.day().month(.abbreviated).year())).font(.caption2).foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            } else {
                switch family {
                case .accessoryInline: Text(L("watch.countdown.none"))
                case .accessoryRectangular:
                    Label(L("watch.countdown.none"), systemImage: "hourglass").font(.headline).frame(maxWidth: .infinity, alignment: .leading)
                default: Image(systemName: "hourglass").font(.title3)
                }
            }
        }
        .containerBackground(for: .widget) { Color.clear }
    }
}
