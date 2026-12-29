import ActivityKit
import AppIntents
import SwiftUI
import WidgetKit

/// Live Activity görünümü (kilit ekranı ve Dynamic Island): zamanlayıcı, pomodoro, kronometre, sıradaki vakit,
/// gün doğumu/batımı ve hava durumu. Süre sistemin sayacıyla akar (Text(timerInterval:)), uygulamanın her saniye
/// güncellemesi gerekmez. Hava durumunda süre yerine sıcaklık durur; kapatmak Hava ekranındaki anahtardan ya da Denetim Merkezi'nden (16 Kasım 2026, sahibin isteği: × kalktı).
struct SaatLiveActivity: Widget {
    var body: some WidgetConfiguration { Self.configuration() }

    static func configuration() -> some WidgetConfiguration {
        ActivityConfiguration(for: SaatActivityAttributes.self) { context in
            LiveActivityContent(context: context)
        } dynamicIsland: { context in
            dynamicIsland(context)
        }
    }
}

/// Apple Watch (watchOS 11+ akıllı yığın): iPhone'daki etkinlikler saatte de kendi küçük düzeniyle görünür
/// (29 Aralık 2026, patronun isteği: kilit ekranında saat ve havanın Apple Watch sürümü). Saatte ayrı anahtar yok:
/// iPhone'da açık olan etkinlik saate kendiliğinden gelir; kişi Watch uygulamasından kapatabilir.
@available(iOSApplicationExtension 18.0, *)
struct SaatLiveActivityWatch: Widget {
    var body: some WidgetConfiguration {
        SaatLiveActivity.configuration().supplementalActivityFamilies([.small])
    }
}

/// Kilit ekranı içeriği; iOS 18'de saatin küçük düzeni ayrı
private struct LiveActivityContent: View {
    let context: ActivityViewContext<SaatActivityAttributes>

    var body: some View {
        if #available(iOSApplicationExtension 18.0, *) {
            LiveFamilyContent(context: context)
        } else {
            LiveFullContent(context: context)
        }
    }
}

@available(iOSApplicationExtension 18.0, *)
private struct LiveFamilyContent: View {
    let context: ActivityViewContext<SaatActivityAttributes>
    @Environment(\.activityFamily) private var family

    var body: some View {
        if family == .small {
            LiveWatchSmall(attributes: context.attributes, state: context.state.current(), stale: context.isStale)
                .activityBackgroundTint(context.attributes.isWeather ? LiveWeatherStyle.sky : Color.black.opacity(0.45))
                .widgetURL(context.attributes.isWeather ? URL(string: "saattarih://weather") : nil)
        } else {
            LiveFullContent(context: context)
        }
    }
}

/// Saatin küçük düzeni: simge ve başlık üstte, süre ya da sıcaklık büyük; havada Apple işareti (WeatherKit şartı)
private struct LiveWatchSmall: View {
    let attributes: SaatActivityAttributes
    let state: SaatActivityAttributes.ContentState
    let stale: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 4) {
                if attributes.isWeather {
                    LiveWeatherStyle.glyph(state.symbol, size: 18)
                } else {
                    Image(systemName: attributes.symbol).font(.caption)
                }
                Text(state.title).font(.caption2.weight(.semibold)).lineLimit(1)
            }
            .foregroundStyle(.white.opacity(0.85))
            if attributes.isWeather {
                Text(state.value ?? "")
                    .font(.system(size: 30, weight: .medium, design: .rounded))
                    .environment(\.layoutDirection, .leftToRight)
                Text("\u{F8FF} Weather").font(.system(size: 9, weight: .semibold)).foregroundStyle(.white.opacity(0.8))
            } else {
                LiveTime(attributes: attributes, state: state)
                    .font(.system(size: 28, weight: .medium, design: .rounded).monospacedDigit())
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
            }
        }
        .foregroundStyle(.white)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(8)
        .opacity(stale ? 0.6 : 1)
    }
}

private struct LiveFullContent: View {
    let context: ActivityViewContext<SaatActivityAttributes>

    var body: some View {
        if !context.state.showLock {
            // Kilit ekranı anahtarı kapalı, Dinamik Ada açık (29 Aralık 2026): kilit ekranında boş ve saydam
            Color.clear.frame(height: 1)
                .activityBackgroundTint(.clear)
        } else {
            Group {
                if context.attributes.isWeather {
                    LiveWeatherLockScreen(state: context.state.current(), stale: context.isStale)
                        .activityBackgroundTint(LiveWeatherStyle.sky)
                        .activitySystemActionForegroundColor(.white)
                } else {
                    // Koyu yarı saydam zemin, beyaz yazı (28 Aralık 2026, patronun bildirimi: atmosfer rengi kilit ekranında sarı
                    // görünüyordu ve yazılar okunmuyordu)
                    LiveLockScreen(attributes: context.attributes, state: context.state.current(), stale: context.isStale)
                        .activityBackgroundTint(Color.black.opacity(0.45))
                        .activitySystemActionForegroundColor(.white)
                }
            }
            // Hava kartına dokununca Hava sekmesi; diğerlerinde uygulama kaldığı yerde açılır
            .widgetURL(context.attributes.isWeather ? URL(string: "saattarih://weather") : nil)
        }
    }
}

extension SaatLiveActivity {
    static func dynamicIsland(_ context: ActivityViewContext<SaatActivityAttributes>) -> DynamicIsland {
            let a = context.attributes, s = context.state.current()
            // Dinamik Ada anahtarı kapalı, kilit ekranı açık (29 Aralık 2026): adada boş
            if !s.showIsland {
                return DynamicIsland {
                    DynamicIslandExpandedRegion(.center) { EmptyView() }
                } compactLeading: { EmptyView() } compactTrailing: { EmptyView() } minimal: { EmptyView() }
            }
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label {
                        Text(s.title).lineLimit(1)
                    } icon: {
                        if a.isWeather {
                            LiveWeatherStyle.glyph(s.symbol)
                        } else {
                            Image(systemName: a.symbol).foregroundStyle(.white)
                        }
                    }
                    .font(.subheadline.weight(.semibold))
                }
                DynamicIslandExpandedRegion(.trailing) {
                    if a.isWeather {
                        Text(s.value ?? "")
                            .font(.title2.weight(.medium))
                            .foregroundStyle(.white)
                            .environment(\.layoutDirection, .leftToRight)
                    } else {
                        LiveTime(attributes: a, state: s)
                            .font(.title2.weight(.semibold).monospacedDigit())
                            .lineLimit(1)
                            .minimumScaleFactor(0.5)
                            .frame(maxWidth: 130, alignment: .trailing)
                            .foregroundStyle(.white)
                    }
                }
                DynamicIslandExpandedRegion(.bottom) {
                    if a.isWeather {
                        HStack(spacing: 10) {
                            VStack(alignment: .leading, spacing: 4) {
                                if !s.subtitle.isEmpty {
                                    Text(s.subtitle).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                                }
                                LiveWeatherStyle.mark
                            }
                            Spacer(minLength: 8)
                        }
                    } else {
                        VStack(alignment: .leading, spacing: 6) {
                            if !s.subtitle.isEmpty {
                                Text(s.subtitle).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                            }
                            if !a.countsUp, !a.isPrayer, s.start < s.date {
                                ProgressView(timerInterval: s.start...s.date, countsDown: true) { EmptyView() } currentValueLabel: { EmptyView() }
                                    .tint(.white)
                            }
                        }
                    }
                }
            } compactLeading: {
                if a.isWeather {
                    LiveWeatherStyle.glyph(s.symbol)
                } else {
                    Image(systemName: a.symbol).foregroundStyle(.white)
                }
            } compactTrailing: {
                if a.isWeather {
                    Text(s.value ?? "")
                        .foregroundStyle(.white)
                        .environment(\.layoutDirection, .leftToRight)
                } else {
                    LiveTime(attributes: a, state: s)
                        .monospacedDigit()
                        .lineLimit(1)
                        .minimumScaleFactor(0.5)
                        .frame(maxWidth: 64)
                        .foregroundStyle(.white)
                }
            } minimal: {
                if a.isWeather {
                    Text(s.value ?? "")
                        .font(.caption.weight(.semibold))
                        .minimumScaleFactor(0.6)
                        .foregroundStyle(.white)
                        .environment(\.layoutDirection, .leftToRight)
                } else {
                    Image(systemName: a.symbol).foregroundStyle(.white)
                }
            }
            .widgetURL(a.isWeather ? URL(string: "saattarih://weather") : nil)
            .keylineTint(a.isWeather ? LiveWeatherStyle.sky : .white)
    }
}

/// Hava etkinliğinin ortak parçaları
enum LiveWeatherStyle {
    /// Kilit ekranındaki kartın zemini: gündüz göğü mavisi (beyaz bulut ve yazı okunur)
    static let sky = Color(red: 0.20, green: 0.42, blue: 0.68)

    /// Gerçekçi 3D hava simgesi (WeatherKit'in sembol adından; Icons3D)
    static func glyph(_ name: String?, size: CGFloat = 24) -> some View {
        WeatherIcon3D(symbol: name ?? "cloud.sun", size: size)
    }

    /// Apple Hava Durumu işareti ve yasal bilgiler (WeatherKit şartı; bağlantı uygulamayı açar, uygulama Safari'ye verir)
    static var mark: some View {
        HStack(spacing: 8) {
            Text("\u{F8FF} Weather").font(.caption2.weight(.semibold))
            Link(L("weather.legal"), destination: URL(string: "https://weatherkit.apple.com/legal-attribution.html")!)
                .font(.caption2)
        }
        .foregroundStyle(.white.opacity(0.85))
    }
}

/// Kilit ekranında hava: simge, durum, yer ve en yüksek/en düşük, büyük sıcaklık; altta işaret
private struct LiveWeatherLockScreen: View {
    let state: SaatActivityAttributes.ContentState
    let stale: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                LiveWeatherStyle.glyph(state.symbol, size: 46)
                VStack(alignment: .leading, spacing: 2) {
                    Text(state.title).font(.headline).foregroundStyle(.white).lineLimit(1)
                    if !state.subtitle.isEmpty {
                        Text(state.subtitle).font(.subheadline).foregroundStyle(.white.opacity(0.8)).lineLimit(1)
                    }
                    if let line = state.prayerLine() {
                        Label(line, systemImage: "moon.stars").font(.subheadline.weight(.semibold))
                            .foregroundStyle(.white).lineLimit(1)
                    }
                }
                Spacer(minLength: 8)
                Text(state.value ?? "")
                    .font(.system(size: 40, weight: .medium, design: .rounded))
                    .foregroundStyle(.white)
                    .environment(\.layoutDirection, .leftToRight)
            }
            LiveWeatherStyle.mark
        }
        .padding(16)
        .opacity(stale ? 0.6 : 1)
    }
}

/// Akan süre: geri sayımda bitişe kalan, kronometrede başlangıçtan geçen
private struct LiveTime: View {
    let attributes: SaatActivityAttributes
    let state: SaatActivityAttributes.ContentState

    var body: some View {
        Group {
            if attributes.isPrayer {
                // Vakit kartında geri sayım yok, vaktin saati (29 Aralık 2026, patronun kararı soru 28)
                Text(state.value ?? "")
            } else if attributes.countsUp {
                Text(state.date, style: .timer)
            } else {
                Text(timerInterval: min(state.start, state.date)...state.date, countsDown: true)
            }
        }
        .multilineTextAlignment(.trailing)
        // Saniye değişirken rakamlar aşağı kaymasın (28 Aralık 2026, patronun bildirimi): geçiş yok, eşit genişlikli rakam
        .contentTransition(.identity)
        .monospacedDigit()
        .environment(\.layoutDirection, .leftToRight)
    }
}

private struct LiveLockScreen: View {
    let attributes: SaatActivityAttributes
    let state: SaatActivityAttributes.ContentState
    let stale: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 12) {
                Image(systemName: attributes.symbol)
                    .font(.title2)
                    .foregroundStyle(.white.opacity(0.85))
                VStack(alignment: .leading, spacing: 2) {
                    Text(state.title).font(.headline).foregroundStyle(.white).lineLimit(1)
                    if !state.subtitle.isEmpty {
                        Text(state.subtitle).font(.subheadline).foregroundStyle(.white.opacity(0.75)).lineLimit(2)
                    }
                }
                Spacer(minLength: 8)
                // Süre tek satırda kalır; sığmazsa küçülür (son rakam alt satıra düşüyordu)
                LiveTime(attributes: attributes, state: state)
                    .font(.system(size: 32, weight: .medium, design: .rounded).monospacedDigit())
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                    .frame(width: 150, alignment: .trailing)
                    .foregroundStyle(.white)
                    .opacity(stale ? 0.5 : 1)
            }
            if !attributes.countsUp, !attributes.isPrayer, state.start < state.date {
                ProgressView(timerInterval: state.start...state.date, countsDown: true) { EmptyView() } currentValueLabel: { EmptyView() }
                    .tint(.white)
            }
        }
        .padding(16)
    }
}
