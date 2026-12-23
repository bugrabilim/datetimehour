import SwiftUI
import Observation

/// Demo vitrini (23 Aralık 2026, patronun isteği; Soylus'taki "Demoyu gez" gibi): hesabı olmayan ziyaretçi ve mağaza
/// incelemesi halkaları ve grupları örnek verilerle gezer. Oturum açılmaz, sunucuya istek gitmez: `Account.call` demo
/// açıkken GET isteklerine `demo.json`'daki yanıtı verir, yazma isteği "demo" hatası döner (`demo.readOnly`). Demo yalnız
/// bellekte durur; uygulama kapanınca biter. Şablon `mobile/shared/demo/demo.json` (gen-strings kopyalar). Android'deki
/// Demo.kt ile aynı.
@MainActor @Observable
final class Demo {
    static let shared = Demo()
    private(set) var on = false
    @ObservationIgnored private var template: [String: Any]?

    func start() {
        if template == nil, let url = Bundle.main.url(forResource: "demo", withExtension: "json"), let data = try? Data(contentsOf: url) {
            template = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
        }
        on = template != nil
    }

    func stop() { on = false }

    /// Demo yanıtı: GET için şablondaki kayıt (yoksa 404), öbür yöntemler 403 "demo"
    func respond(_ method: String, _ path: String) -> Account.Resp {
        guard method == "GET" else { return Account.Resp(code: 403, body: Data(#"{"hata":"demo"}"#.utf8), token: nil) }
        let key = "GET " + (path.split(separator: "?", maxSplits: 1).first.map(String.init) ?? path)
        guard let v = template?[key], let data = try? JSONSerialization.data(withJSONObject: Self.fill(v, now: Date())) else {
            return Account.Resp(code: 404, body: Data(#"{"hata":"yok-demo"}"#.utf8), token: nil)
        }
        return Account.Resp(code: 200, body: data, token: nil)
    }

    /// Yer tutucular: "$L:anahtar", "$ms+24d" / "$ms-10m", "$min+26h" (sonraki tam saatten Unix dakika), "$iso-2h"
    static func fill(_ v: Any, now: Date) -> Any {
        if let o = v as? [String: Any] { return o.mapValues { fill($0, now: now) } }
        if let a = v as? [Any] { return a.map { fill($0, now: now) } }
        if let s = v as? String { return token(s, now: now) }
        return v
    }

    private static func offset(_ s: Substring) -> Double {
        guard let sign = s.first, sign == "+" || sign == "-", let last = s.last, let n = Double(s.dropFirst().dropLast()) else { return 0 }
        let unit: Double = last == "d" ? 86_400 : last == "h" ? 3_600 : last == "m" ? 60 : 0
        return (sign == "-" ? -1 : 1) * n * unit
    }

    private static func token(_ s: String, now: Date) -> Any {
        let t = now.timeIntervalSince1970
        if s.hasPrefix("$L:") { return L(String(s.dropFirst(3))) }
        if s.hasPrefix("$ms") { return Int64(((t + offset(s.dropFirst(3))) * 1000).rounded()) }
        if s.hasPrefix("$min") { return Int64((floor(t / 3600) + 1) * 60 + offset(s.dropFirst(4)) / 60) }
        if s.hasPrefix("$iso") {
            let f = ISO8601DateFormatter()
            f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
            return f.string(from: Date(timeIntervalSince1970: t + offset(s.dropFirst(4))))
        }
        return s
    }
}

/// Giriş ekranında ve halka/grup ekranlarında "Demoyu gez" düğmesi ve notu
struct DemoButton: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Button { Demo.shared.start() } label: {
                Text(L("demo.button")).font(.body.weight(.medium)).frame(maxWidth: .infinity, minHeight: 50)
                    .background(Capsule().fill(Theme.surface2)).foregroundStyle(Theme.text)
            }
            .buttonStyle(.plain)
            Text(L("demo.note")).font(.footnote).foregroundStyle(Theme.muted)
        }
    }
}

/// Demo açıkken halka/grup listesinin üstünde: "Demodasınız" ve çıkış
struct DemoBanner: View {
    var body: some View {
        if Demo.shared.on {
            VStack(alignment: .leading, spacing: 8) {
                Text(L("demo.on")).foregroundStyle(Theme.text)
                Text(L("demo.note")).font(.footnote).foregroundStyle(Theme.muted)
                Button(L("demo.exit")) { Demo.shared.stop() }.foregroundStyle(Theme.accent)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .card()
        }
    }
}
