import SaatCore
import SwiftUI
import WeatherKit

/// Hava sayfasının tek konulu kartları (27 Aralık 2026, patronun isteği; hepsi varsayılan kapalı, "Daha fazla"dan açılır):
/// UV indeksi, rüzgâr pusulası, nem ve çiy noktası, hissedilen, 24 saatlik yağış, basınç ve eğilimi, görüş. Android'de
/// aynı kartlar aynı kimliklerle (WeatherTiles.kt).
enum WeatherTiles {
    static let ids = ["uv", "wind", "humid", "feels", "rain24", "pressure", "visibility"]

    static func title(_ id: String) -> String {
        switch id {
        case "uv": return L("weather.uv")
        case "wind": return L("weather.wind")
        case "humid": return L("weather.humidity")
        case "feels": return L("weather.feelsLike")
        case "rain24": return L("weather.precipitation")
        case "pressure": return L("weather.pressure")
        default: return L("weather.visibility")
        }
    }

    /// Önümüzdeki 24 saat (şimdiki saat dahil)
    static func next24(_ d: Weather, now: Date = Date()) -> [HourWeather] {
        Array(d.hourlyForecast.filter { $0.date > now.addingTimeInterval(-3600) }.prefix(24))
    }
}

struct WeatherTile: View {
    let id: String
    let weather: Weather
    let zone: TimeZone

    var body: some View {
        let c = weather.currentWeather
        switch id {
        case "uv": uv(c)
        case "wind": wind(c)
        case "humid":
            card(Fmt.percent(Int((c.humidity * 100).rounded())), L(WeatherWords.humidity(c.humidity * 100))) {
                Text(L("weather.dewPoint") + ": " + Units.temp(c.dewPoint) + " · " + L(WeatherWords.dew(c.dewPoint.converted(to: .celsius).value)))
                    .font(.footnote)
            }
        case "feels":
            let t = c.temperature.converted(to: .celsius).value, f = c.apparentTemperature.converted(to: .celsius).value
            card(Units.temp(c.apparentTemperature), L(WeatherWords.feels(t, f) ?? "wxc.feelsSame")) { EmptyView() }
        case "rain24":
            let h = WeatherTiles.next24(weather)
            let total = h.reduce(0.0) { $0 + $1.precipitationAmount.converted(to: .millimeters).value }
            let top = h.max { $0.precipitationChance < $1.precipitationChance }
            card(Units.precip(total), L("wxc.next24")) {
                if let top, top.precipitationChance >= 0.2 {
                    Text(T("wxc.rainPeak", Fmt.percent(Int((top.precipitationChance * 100).rounded())), Fmt.time(top.date, tz: zone))).font(.footnote)
                } else {
                    Text(L("wxc.rainNone")).font(.footnote)
                }
            }
        case "pressure":
            let trend: String? = switch c.pressureTrend {
            case .rising: "wxc.pRising"
            case .falling: "wxc.pFalling"
            default: "wxc.pSteady"
            }
            card(Units.pressure(c.pressure), trend.map { L($0) }) { EmptyView() }
        default:
            card(Units.distance(c.visibility), L(WeatherWords.visibility(c.visibility.converted(to: .meters).value))) { EmptyView() }
        }
    }

    private func card<Extra: View>(_ value: String, _ note: String?, @ViewBuilder extra: () -> Extra) -> some View {
        // Tek satır (29 Aralık 2026, patronun isteği: sağı boş kalıyordu): solda ad ve açıklama, sağda değer; ek satır altta
        VStack(alignment: .leading, spacing: 6) {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(WeatherTiles.title(id)).font(.headline).foregroundStyle(Theme.text)
                    if let note { Text(note).font(.subheadline).foregroundStyle(Theme.muted) }
                }
                Spacer(minLength: 0)
                Text(value).font(.system(size: 28, weight: .semibold)).environment(\.layoutDirection, .leftToRight)
            }
            extra()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .card()
    }

    private func uv(_ c: CurrentWeather) -> some View {
        var cal = Calendar(identifier: .gregorian); cal.timeZone = zone
        let today = weather.hourlyForecast.filter { cal.isDate($0.date, inSameDayAs: Date()) }
        let peak = today.max { $0.uvIndex.value < $1.uvIndex.value }
        let value = Double(c.uvIndex.value)
        return card("\(c.uvIndex.value)", L(WeatherWords.uv(value))) {
            UvBar(uv: value).frame(height: 14)
            if let peak, peak.uvIndex.value > 0 {
                Text(T("wxc.uvPeak", "\(peak.uvIndex.value)", Fmt.time(peak.date, tz: zone))).font(.footnote).foregroundStyle(Theme.muted)
            }
        }
    }

    private func wind(_ c: CurrentWeather) -> some View {
        let dir = c.wind.direction.converted(to: .degrees).value
        let compass = (0..<8).map { L("weather.compass.\($0)") }
        let kmh = c.wind.speed.converted(to: .kilometersPerHour).value
        return VStack(alignment: .leading, spacing: 8) {
            SectionTitle(text: WeatherTiles.title(id))
            HStack(spacing: 18) {
                WindCompass(fromDeg: dir).frame(width: 110, height: 110)
                VStack(alignment: .leading, spacing: 2) {
                    Text(Units.wind(c.wind.speed)).font(.system(size: 26, weight: .semibold)).environment(\.layoutDirection, .leftToRight)
                    Text(L(WeatherWords.wind(kmh))).font(.footnote).foregroundStyle(Theme.muted)
                    Text(T("weather.windFrom", compass[WeatherWords.compass8(dir)])).font(.footnote).foregroundStyle(Theme.muted)
                    if let g = c.wind.gust { Text(L("weather.gusts") + ": " + Units.wind(g)).font(.footnote) }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .card()
    }
}

/// UV ölçeği 0–11+: yeşilden mora renk geçişi, şu anki değerde nokta
private struct UvBar: View {
    let uv: Double
    var body: some View {
        GeometryReader { g in
            let w = g.size.width
            let x = min(max(CGFloat(min(max(uv, 0), 11) / 11) * w, 7), w - 7)
            ZStack(alignment: .leading) {
                Capsule().fill(LinearGradient(colors: [Color(red: 0.25, green: 0.68, blue: 0.29), Color(red: 0.95, green: 0.76, blue: 0.18),
                                                       Color(red: 0.94, green: 0.54, blue: 0.14), Color(red: 0.90, green: 0.25, blue: 0.16),
                                                       Color(red: 0.56, green: 0.25, blue: 0.66)], startPoint: .leading, endPoint: .trailing))
                    .frame(height: 6)
                Circle().fill(Theme.surface).frame(width: 14, height: 14).position(x: x, y: g.size.height / 2)
                Circle().fill(Theme.text).frame(width: 10, height: 10).position(x: x, y: g.size.height / 2)
            }
        }
    }
}

/// Pusula: K, D, G, B harfleri ve rüzgârın gittiği yönü gösteren ok (gelen yön + 180°)
private struct WindCompass: View {
    let fromDeg: Double
    var body: some View {
        let letters = [0, 2, 4, 6].map { String(L("weather.compass.\($0)").prefix(1)) }
        ZStack {
            Circle().stroke(Theme.line, lineWidth: 2).padding(2)
            ForEach(0..<36, id: \.self) { i in
                Rectangle().fill(Theme.line).frame(width: 1.5, height: i % 9 == 0 ? 8 : 4)
                    .offset(y: -50 + (i % 9 == 0 ? 4 : 2)).rotationEffect(.degrees(Double(i) * 10))
            }
            Image(systemName: "location.north.fill").font(.system(size: 30)).foregroundStyle(Theme.accent)
                .rotationEffect(.degrees(fromDeg + 180))
            VStack { Text(letters[0]); Spacer(); Text(letters[2]) }.padding(.vertical, 10)
            HStack { Text(letters[3]); Spacer(); Text(letters[1]) }.padding(.horizontal, 12)
        }
        .font(.caption2.weight(.semibold)).foregroundStyle(Theme.muted)
        .environment(\.layoutDirection, .leftToRight)
    }
}
