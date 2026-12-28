import SwiftUI
import UIKit
#if !WIDGET_EXTENSION
import Lottie
#endif

/// Hava ve gökyüzü simgeleri (27 Aralık 2026, patronun kararı, soru 130: emoji yok, hareketli hava simgeleri). Kaynak
/// Meteocons (Bas Milius, MIT): mobile/shared/meteocons/gen-meteocons.mjs üretir; Lottie `mc-<ad>.json` (App/Resources/
/// Meteocons) ve widget/hareketsiz durum için Meteocons.xcassets `mc-<ad>`. Adlar Android'deki Meteocons ile aynı. Tür adı
/// tarihsel (4 Kasım 2026–27 Aralık 2026 arası Fluent Emoji 3D görselleriydi).
enum Icons3D {
    private static var cache: [String: Bool] = [:]

    /// Bu adla Meteocons simgesi var mı
    static func has(_ name: String) -> Bool {
        if let v = cache[name] { return v }
        let v = UIImage(named: "mc-\(name)") != nil
        cache[name] = v
        return v
    }

    /// WeatherKit'in SF Symbol adından hava simgesi (gündüz ve gece eşleri; Android'deki WeatherCode.line ile aynı aile)
    static func weather(symbol s: String) -> String {
        let sun = s.contains("sun"), moon = s.contains("moon")
        if s.contains("bolt") { return moon ? "storm_night" : (sun ? "storm_day" : "storm") }
        if s.contains("sleet") { return "sleet" }
        if s.contains("snow") || s.contains("hail") { return sun ? "sun_snow" : (moon ? "moon_snow" : "snow") }
        if s.contains("rain") || s.contains("drizzle") {
            if sun { return "sun_rain" }
            if moon { return "moon_rain" }
            return s.contains("drizzle") ? "drizzle" : "rain"
        }
        if s.contains("fog") || s.contains("haze") || s.contains("smoke") || s.contains("dust") { return "fog" }
        if s.contains("wind") || s.contains("tornado") || s.contains("hurricane") || s.contains("tropicalstorm") { return "wind" }
        if s.hasPrefix("cloud.sun") { return "sun_cloud" }
        if s.hasPrefix("cloud.moon") { return "moon_cloud" }
        if s.hasPrefix("cloud") { return "cloud" }
        if s.hasPrefix("moon") { return "moon" }
        if s.hasPrefix("sun") { return "sun" }
        if s.hasPrefix("thermometer") { return "thermometer" }
        return "sun_cloud"
    }
}

/// Simge: Meteocons adıysa hareketli hava simgesi (widget'ta durağan), değilse uygulamada iki tonlu simge.
/// `dim`: gri ve soluk (seçili olmayan sekme)
struct Icon3D: View {
    let name: String
    var size: CGFloat = 28
    var dim = false
    #if !WIDGET_EXTENSION
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    #endif

    var body: some View {
        if Icons3D.has(name) {
            meteo
                // Çizim kutunun ortasındaki ~%70'lik alanda: yer kaplamadan 1,35 kat büyütülür
                .scaleEffect(1.35)
                .frame(width: size, height: size)
                .saturation(dim ? 0 : 1)
                .opacity(dim ? 0.45 : 1)
                .accessibilityHidden(true)
        } else {
            #if WIDGET_EXTENSION
            Color.clear.frame(width: size, height: size)
            #else
            DuoIcon(name: name, size: size, color: dim ? Theme.muted : Theme.accent)
            #endif
        }
    }

    @ViewBuilder private var meteo: some View {
        #if WIDGET_EXTENSION
        still
        #else
        if reduceMotion || dim { still } else {
            LottieView(animation: .named("mc-\(name)"))
                .playing(loopMode: .loop)
                .resizable()
        }
        #endif
    }

    private var still: some View {
        Image("mc-\(name)").resizable().interpolation(.high).scaledToFit()
    }
}

/// Hava simgesi: WeatherKit sembol adından hareketli Meteocons simgesi
struct WeatherIcon3D: View {
    let symbol: String
    var size: CGFloat = 28

    var body: some View {
        Icon3D(name: Icons3D.weather(symbol: symbol), size: size)
    }
}

/// Geri sayım ve grup simgeleri (27 Aralık 2026, emoji yok): kayıtta ve sunucuda eski emoji kodu durur (Android, iCloud ve
/// sunucudaki izinli liste aynı kalsın diye), ekranda iki tonlu simge. Android'deki EventIcons ile aynı eşleme.
enum EventIcons {
    static let map: [String: String] = [
        "⏳": "hourglass", "🎂": "party", "🎉": "sparkles", "✈️": "globe", "🏖️": "beach", "🎓": "cap",
        "💍": "love_letter", "❤️": "heart", "🎄": "snowman", "🌙": "moon", "⚽": "medal", "📚": "books",
        "💼": "calendar", "🏥": "bell", "👶": "people", "🎁": "gift", "⭐": "star", "🏠": "pin",
        "🎵": "music", "🕌": "mosque",
    ]
    static func name(_ code: String) -> String { map[code] ?? "hourglass" }
}

#if !WIDGET_EXTENSION
/// Geri sayım ya da grup simgesi (kayıttaki kod → iki tonlu simge)
struct EventIcon: View {
    let code: String
    var size: CGFloat = 28
    var color: Color = Theme.accent
    var body: some View { DuoIcon(name: EventIcons.name(code), size: size, color: color) }
}
#endif

/// Ay evresinin durağan Meteocons görseli (paylaşım kartları gibi ImageRenderer'la çizilen yerler için)
func moonPhaseStill(_ index: Int, size: CGFloat) -> some View {
    Image("mc-moon_\(((index % 8) + 8) % 8)").resizable().scaledToFit().scaleEffect(1.35).frame(width: size, height: size)
}

/// Ay evresi simgesi (0 yeni ay … 4 dolunay … 7)
struct MoonPhaseIcon: View {
    let index: Int
    var size: CGFloat = 28
    var body: some View { Icon3D(name: "moon_\(((index % 8) + 8) % 8)", size: size) }
}
