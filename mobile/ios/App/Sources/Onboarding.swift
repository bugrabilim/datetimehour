import SwiftUI
import UserNotifications
import CoreLocation

/*
 * İlk kurulum tanıtımı. 24 Aralık 2026'dan beri (patronun isteği) dört ekran ve tek düğme ("Sonraki", sonda "Başla"; içinde sağda
 * sayfa sayısı): söz → bilgi (bildirim ve konum ne işe yarar; çıkarken bildirim izni) → hava (çıkarken konum izni) → vakitler
 * (yalnız Vakitler'i başta soran dillerde; diğerlerinde tanıtım hava ekranında biter). Soru ve "Geç" yok; bitince yeni kurulumda
 * standart düzen (`quick`). Yeni kurulumda ve tanıtımın bu sürümünü görmemiş eski kullanıcıda bir kez açılır
 * (`onboard.seen` < `version`). Ayarlar › Destek'ten yeniden gösterilir. Çizimler kodla (hareketi azalt açıksa durur).
 * Android'deki Onboarding.kt ile aynı akış ve anahtarlar.
 */
enum Onboarding {
    static let key = "onboard.pending"
    /// Görülen tanıtım sürümü; `version`'dan küçükse (eski kullanıcı) bir kez daha açılır
    static let seenKey = "onboard.seen"
    /// 2: 1.1 tanıtımı (5 Kasım 2026). 24 Aralık 2026'daki sade tanıtımda artırılmadı: eski kullanıcıya yeniden gösterilmez.
    static let version = 2
    /// Yeni kurulum işareti (Features.migrate yazar, bitince silinir)
    static let freshKey = "onboard.fresh"
    /// Vakitler dil grubuna göre (9 Kasım 2026, sahibin kararları; Müslüman olmayanlar raporu A3): bu dillerde tanıtımın son
    /// ekranı Vakitler; diğer dillerde tanıtımda vakit/namaz hiç geçmez. İnanç tahmin edilmez: Vakitler Ayarlar › Özellikler'den
    /// her dilde açılır. Android ile aynı.
    static let prayerFirstLangs: Set<String> = ["tr", "ar", "id", "ur", "fa", "bn", "ms", "uz", "kk"]
    static var prayerFirst: Bool { prayerFirstLangs.contains(AppLocale.code) }
    /// Namaz geçen metinler gösterilsin mi: bu dillerde ya da kişi Vakitler'i açmışsa
    static var prayerShown: Bool { prayerFirst || Features.isOn(.prayer) }
    /// Nötr eşi olan metin (`<anahtar>N`): namaz geçmeyen hâli, Vakitler gösterilmiyorsa
    static func neutral(_ key: String) -> String { L(prayerShown ? key : key + "N") }
    /// İzin açıklaması (`perms.<izin>.why`); konum ve bildirimde nötr eşi var
    static func permWhy(_ id: String) -> String {
        id == "location" || id == "notify" ? neutral("perms.\(id).why") : L("perms.\(id).why")
    }
    /// Alt çubuğa girebilen özellikler (yeni kurulumda standart düzenin dışındakiler kapalı başlar)
    private static let askable: [AppTab] = [.prayer, .weather, .calendar, .world, .seasons]
    /// Sayfa kimlikleri (CI -onboardPage N): 0 söz, 1 bilgi, 2 hava, 3 vakitler (yalnız Vakitler'i başta soran dillerde)
    static var pages: [String] { ["promise", "info", "weather"] + (prayerFirst ? ["prayer"] : []) }

    static var pending: Bool { UserDefaults.standard.bool(forKey: key) }
    static var fresh: Bool { UserDefaults.standard.bool(forKey: freshKey) }
    /// Sihirbazın açılacağı sayfa
    static var startPage = 0

    /// Ayarlar › Destek › Tanıtımı yeniden göster: kök görünüm bu bildirimle sihirbazı açar
    static let replayNote = Notification.Name("onboard.replay")
    static func replay() {
        startPage = 0
        UserDefaults.standard.set(true, forKey: key)
        NotificationCenter.default.post(name: replayNote, object: nil)
    }

    /// Yeni kurulumda açılan bölümler; Vakitler'i başta soran dillerde Vakitler de (bildirimleri için; çubukta değil, Tümü'nde).
    /// Alt çubukta Hava ve Takvim, üçüncü yer "Ekle" düğmesiyle kişinin seçimine kalır (24 Aralık 2026, patronun isteği).
    /// 28 Aralık 2026: Dünya da çubukta (patronun isteği)
    static var quick: [AppTab] { prayerFirst ? [.weather, .calendar, .prayer, .world] : [.weather, .calendar, .world] }

    /// Features.migrate'ten: tanıtımın bu sürümü görülmediyse (yeni kurulum ya da güncelleme) bir kez işaretler
    static func checkVersion() {
        let d = UserDefaults.standard
        if d.integer(forKey: seenKey) < version { d.set(true, forKey: key) }
        // Eski sürümün "Kuruluma devam et" kayıtları
        d.removeObject(forKey: "onboard.resume")
        d.removeObject(forKey: "onboard.resume.sig")
    }

    /// Bölümün bildirimleri (kapalı başlayan bölümde kapanır; Android'dekiyle aynı anahtarlar)
    static func notifyKeys(_ t: AppTab) -> [String] {
        switch t {
        case .prayer: [NotificationPrefs.enabledKey, NotifyFeature.friday.key, NotifyFeature.qibla.key, NotifyFeature.fasting.key]
        case .weather: [NotifyFeature.weather.key]
        case .calendar: [NotifyFeature.calendar.key]
        case .seasons: [NotifyFeature.seasons.key, NotifyFeature.moon.key, NotifyFeature.sun.key, NotifyFeature.sky.key]
        default: []
        }
    }

    /// Bitince: yeni kurulumda standart düzen açılır, öbür bölümler ve bildirimleri kapalı başlar; Vakitler açıksa saatin altında
    /// sıradaki vakit görünür; Araçlar her zaman açık. Eski kullanıcıda (yeniden gösterilen tanıtım) seçim değişmez.
    static func finish() {
        let d = UserDefaults.standard
        if fresh {
            for t in askable where !quick.contains(t) {
                Features.set(t, on: false)
                for k in notifyKeys(t) { d.set(false, forKey: k) }
            }
            for t in quick { Features.set(t, on: true) }
            // Alt çubukta Hava, Takvim ve (soran dillerde) Vakitler; kalan yer "Ekle" düğmesiyle (25 Aralık 2026, patronun isteği)
            Features.saveBar(quick)
            if Features.isOn(.prayer), d.object(forKey: "homeItems") == nil {
                var layout = HomeLayout(raw: HomeItem.defaultRaw)
                layout.enabled.insert(.next)
                d.set(layout.raw, forKey: "homeItems")
            }
            if !Features.isOn(.tools) { Features.set(.tools, on: true) }
        }
        d.set(false, forKey: key)
        d.set(version, forKey: seenKey)
        d.removeObject(forKey: freshKey)
    }
}

struct OnboardingView: View {
    let done: () -> Void
    /// CI ekran görüntüleri: -onboardPage N ile doğrudan bir adım; yoksa Onboarding.startPage
    @State private var page = min(Onboarding.pages.count - 1,
                                  max(0, (UserDefaults.standard.object(forKey: "onboardPage") as? Int) ?? Onboarding.startPage))
    /// Geçiş yönü (geri düğmesinde sayfa soldan gelir)
    @State private var forward = true
    private var last: Int { Onboarding.pages.count - 1 }
    private var id: String { Onboarding.pages[page] }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                if page > 0 {
                    Button { move(page - 1, forward: false) } label: {
                        Image(systemName: "chevron.backward").font(.title3.weight(.semibold))
                            .frame(width: 44, height: 44)
                    }
                    .foregroundStyle(Theme.muted)
                    .accessibilityLabel(L("onboard.back"))
                }
                Spacer()
            }
            .padding(.horizontal, 12)
            .frame(height: 48)
            ZStack {
                pageView(page)
                    .id(page)
                    .transition(.asymmetric(
                        insertion: .move(edge: forward ? .trailing : .leading).combined(with: .opacity),
                        removal: .move(edge: forward ? .leading : .trailing).combined(with: .opacity)))
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .clipped()
            // Sayfa noktaları: seçili olan uzun çizgi
            HStack(spacing: 4) {
                ForEach(0...last, id: \.self) { i in
                    Capsule().fill(i == page ? Theme.accent : Theme.border)
                        .frame(width: i == page ? 16 : 5, height: 5)
                }
            }
            .padding(.bottom, 16)
            .accessibilityHidden(true)
            // Tek düğme (24 Aralık 2026, patronun isteği): "Sonraki", sonda "Başla"; içinde sağda sayfa sayısı (1/4)
            Button(action: next) {
                ZStack {
                    Text(L(page == last ? "onboard.start" : "onboard.next")).font(.body.weight(.semibold))
                    HStack {
                        Spacer()
                        Text("\(page + 1)/\(last + 1)").font(.subheadline).monospacedDigit().opacity(0.75)
                            .environment(\.layoutDirection, .leftToRight)
                    }
                }
                .frame(maxWidth: .infinity, minHeight: 52)
                .padding(.horizontal, 6)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .tint(Theme.accent)
            .foregroundStyle(Theme.onAccent)
            .padding(.horizontal, 24)
            .padding(.bottom, 24)
        }
        .background(AppBackdrop().ignoresSafeArea())
    }

    /// Bilgi sayfasından çıkarken bildirim izni, hava sayfasından çıkarken konum izni (standart: önce tek cümlelik açıklama;
    /// açıklama bilgi sayfasında). Konum izni verilirse yer telefonun konumuna göre (Konumumu kullan gibi).
    private func next() {
        switch id {
        case "info": Task { await PrayerNotifier.askNow() }
        case "weather":
            Task {
                guard let loc = await OneShotLocation().fetch(requestPermission: true) else { return }
                AppPlace.save(loc)
                PlaceModel.shared.select(AppPlace.autoID)
            }
        default: break
        }
        if page < last {
            move(page + 1, forward: true)
        } else {
            Onboarding.finish()
            done()
        }
    }

    private func move(_ to: Int, forward f: Bool) {
        let target = min(last, max(0, to))
        // Yön önce yazılır, sayfa bir sonraki turda değişir: çıkan sayfa da yeni yönle kayar
        forward = f
        DispatchQueue.main.async { withAnimation(.easeInOut(duration: 0.3)) { page = target } }
    }

    @ViewBuilder private func pageView(_ p: Int) -> some View {
        switch Onboarding.pages[p] {
        case "promise": promise
        case "info": OnboardArtPage(title: L("onboard.info.title"), text: Onboarding.neutral("onboard.info.text"),
                                    note: L("onboard.trust.later")) { NotifyArt() }
        case "weather": OnboardArtPage(title: L("onboard.tour.weather.title"), text: L("onboard.tour.weather.text")) { WeatherArt() }
        default: OnboardArtPage(title: L("onboard.tour.prayer.title"), text: L("onboard.tour.prayer.text")) { PrayerArt() }
        }
    }

    /// Söz sayfası (4 Aralık 2026; mağaza görsellerindeki söz, "Üyelik şart değil"; 24 Aralık 2026'da "Takip yok" tanıtımdan
    /// kalktı): saat ve ad, dört madde, "Tamamen ücretsiz" ve "Halka hizmet". Sığmazsa kayar.
    private var promise: some View {
        ScrollView {
            VStack(spacing: 12) {
                TimelineView(.periodic(from: .now, by: 1)) { ctx in
                    AnalogClock(date: ctx.date, showSeconds: true).frame(width: 72, height: 72)
                }
                .accessibilityHidden(true)
                Text(L("app.displayName")).font(.title2.weight(.bold)).foregroundStyle(Theme.text).multilineTextAlignment(.center)
                    .padding(.bottom, 12)
                VStack(spacing: 8) {
                    ForEach(1...4, id: \.self) { i in
                        HStack(spacing: 12) {
                            Image(systemName: "checkmark").font(.system(size: 13, weight: .bold)).foregroundStyle(Theme.onAccent)
                                .frame(width: 26, height: 26).background(Theme.accent, in: Circle())
                                .accessibilityHidden(true)
                            Text(L("onboard.promise.\(i)")).font(.body.weight(.bold)).foregroundStyle(Theme.text)
                            Spacer(minLength: 0)
                        }
                        .card(padding: 12)
                    }
                }
                Text(L("onboard.promise.free"))
                    .font(AppFonts.serif ? .custom("Literata-SemiBold", size: 23, relativeTo: .title2) : .system(size: 22, weight: .semibold))
                    .foregroundStyle(Theme.accent).multilineTextAlignment(.center)
                    .padding(.top, 18)
                    .accessibilityAddTraits(.isHeader)
                Text(L("onboard.promise.public")).font(.body).foregroundStyle(Theme.muted)
            }
            .padding(.horizontal, 28)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity)
        }
    }
}

/// Çizim + başlık + açıklama (+ isteğe bağlı not)
private struct OnboardArtPage<Art: View>: View {
    let title: String
    let text: String
    var note: String? = nil
    @ViewBuilder var art: () -> Art

    var body: some View {
        ScrollView {
            VStack(spacing: 18) {
                art()
                    .environment(\.layoutDirection, .leftToRight)
                    .accessibilityHidden(true)
                Text(title).font(.title2.weight(.bold)).foregroundStyle(Theme.text).multilineTextAlignment(.center)
                Text(text).font(.body).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
                    .lineSpacing(3).fixedSize(horizontal: false, vertical: true)
                if let note {
                    Text(note).font(.footnote).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.horizontal, 28)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
    }
}

/// Güven kartı: hesap/reklam/takip yok, verileriniz bize gelmez (kurulum sayfası ve Ayarlar › İzinler)
struct TrustCard: View {
    var compact = false

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                DuoChip(name: "privacy", color: Theme.sage)
                Text(L("onboard.trust.title")).font(.headline).foregroundStyle(Theme.text)
            }
            Text(L("onboard.trust.text")).font(.subheadline).foregroundStyle(Theme.text)
                .fixedSize(horizontal: false, vertical: true)
            if !compact {
                Text(Onboarding.neutral("onboard.trust.services")).font(.footnote).foregroundStyle(Theme.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .card(padding: compact ? 14 : 18)
    }
}

/// Telefon çerçevesi: yuvarlak köşeli ekran, üstte çentik
private struct PhoneFrame<Content: View>: View {
    var screen: Color = Theme.surface
    var width: CGFloat = 196
    var height: CGFloat = 300
    @ViewBuilder var content: () -> Content

    var body: some View {
        ZStack(alignment: .top) {
            RoundedRectangle(cornerRadius: 23).fill(screen)
            content()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .clipShape(RoundedRectangle(cornerRadius: 23))
            Capsule().fill(Theme.text.opacity(0.82)).frame(width: 38, height: 9).padding(.top, 7)
        }
        .padding(5)
        .frame(width: width, height: height)
        .overlay(RoundedRectangle(cornerRadius: 28).strokeBorder(Theme.text.opacity(0.82), lineWidth: 5))
    }
}

/// 0 → 1 → 0 döngüsü (Android'deki loopPhase): bekle, yumuşak geç, bekle; `half` bir yönün süresi
private func loopPhase(_ date: Date, half: Double) -> CGFloat {
    let t = date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: half * 2) / half
    let p = t <= 1 ? t : 2 - t
    let x = min(1, max(0, (p - 0.3) / 0.4))
    return CGFloat(x * x * (3 - 2 * x))
}

/* ---- Tanıtım çizimleri (24 Aralık 2026, patronun isteği: emoji simgeler yerine telefon ekranı çizimleri). Yazı yerine soluk
 * çizgiler, yalnız saat ve dereceler rakamla: her dilde aynı görünür. Android'deki NotifyArt/WeatherArt/PrayerArt ile aynı. ---- */

private func rgb(_ v: UInt32) -> Color {
    Color(red: Double((v >> 16) & 0xFF) / 255, green: Double((v >> 8) & 0xFF) / 255, blue: Double(v & 0xFF) / 255)
}

/// Soluk yazı çizgisi
private struct Skel: View {
    let width: CGFloat
    var alpha: Double = 0.16
    var height: CGFloat = 5
    var color: Color = Theme.text
    var body: some View { Capsule().fill(color.opacity(alpha)).frame(width: width, height: height) }
}

/// Hareket döngüsü (hareketi azalt açıksa ilk karede durur)
private struct Looping<Content: View>: View {
    let half: Double
    @ViewBuilder var content: (CGFloat) -> Content
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var body: some View {
        if reduceMotion {
            content(1)
        } else {
            TimelineView(.animation) { ctx in content(loopPhase(ctx.date, half: half)) }
        }
    }
}

/// Kilit ekranı: saat, iki bildirim (hava ve vakit/alarm) ve konum işareti; ikinci bildirim yavaşça belirir
private struct NotifyArt: View {
    var body: some View {
        Looping(half: 1.8) { k in
            PhoneFrame(screen: rgb(0x2A3350)) {
                ZStack(alignment: .bottomTrailing) {
                    LinearGradient(colors: [rgb(0x2A3350), rgb(0x4A3E62), rgb(0x8A5A5E)], startPoint: .top, endPoint: .bottom)
                    VStack(spacing: 0) {
                        Skel(width: 54, alpha: 0.45, color: .white)
                        Text("07:30").font(.system(size: 40, weight: .light)).monospacedDigit().foregroundStyle(.white).padding(.top, 2)
                        notif("sun_cloud", Theme.sky, "18°").padding(.top, 14)
                        let prayer = Onboarding.prayerShown
                        notif(prayer ? "mosque" : "alarm", prayer ? Theme.gold : Theme.terra, prayer ? "12:58" : "07:30")
                            .opacity(0.25 + 0.75 * k).offset(y: (1 - k) * 12).padding(.top, 8)
                        Spacer(minLength: 0)
                    }
                    .padding(.top, 30).padding(.horizontal, 12)
                    ZStack {
                        Circle().fill(Theme.accent.opacity(0.35 * (1 - k))).frame(width: 30 + 16 * k, height: 30 + 16 * k)
                        Circle().fill(.white).frame(width: 32, height: 32)
                        DuoIcon(name: "pin", size: 20, color: Theme.accent)
                    }
                    .frame(width: 46, height: 46)
                    .padding(14)
                }
            }
        }
    }

    private func notif(_ icon: String, _ color: Color, _ value: String) -> some View {
        HStack(spacing: 8) {
            DuoIcon(name: icon, size: 19, color: color)
                .frame(width: 30, height: 30).background(color.opacity(0.18), in: RoundedRectangle(cornerRadius: 9))
            VStack(alignment: .leading, spacing: 5) {
                Skel(width: 52, alpha: 0.55, color: rgb(0x2B2520))
                Skel(width: 80, alpha: 0.22, color: rgb(0x2B2520))
            }
            Spacer(minLength: 0)
            Text(value).font(.system(size: 13, weight: .semibold)).monospacedDigit().foregroundStyle(rgb(0x2B2520))
        }
        .padding(8)
        .background(Color.white.opacity(0.92), in: RoundedRectangle(cornerRadius: 14))
    }
}

/// Hava ekranı: gökyüzü zeminli üst kart (simge, derece), saatlik şerit, günlük aralık çubukları
private struct WeatherArt: View {
    var body: some View {
        Looping(half: 2) { k in
            PhoneFrame {
                VStack(spacing: 8) {
                    ZStack(alignment: .topTrailing) {
                        VStack(alignment: .leading, spacing: 0) {
                            Skel(width: 46, alpha: 0.6, color: .white)
                            Text("18°").font(.system(size: 38, weight: .light)).monospacedDigit().foregroundStyle(.white)
                            Skel(width: 64, alpha: 0.5, color: .white)
                            Spacer(minLength: 0)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        DuoIcon(name: "sun_cloud", size: 46, color: .white).offset(x: -4 + 6 * k, y: 6)
                    }
                    .padding(10)
                    .frame(height: 96)
                    .background(LinearGradient(colors: [rgb(0x6FA8DC), rgb(0xA9CBEA)], startPoint: .top, endPoint: .bottom),
                                in: RoundedRectangle(cornerRadius: 16))
                    HStack {
                        ForEach(Array([("sun", "19°"), ("sun_cloud", "20°"), ("cloud", "18°"), ("sun_rain", "16°"), ("moon", "14°")].enumerated()),
                                id: \.offset) { _, h in
                            VStack(spacing: 3) {
                                DuoIcon(name: h.0, size: 16, color: h.0 == "moon" ? Theme.dusk : Theme.sky)
                                Text(h.1).font(.system(size: 10)).monospacedDigit().foregroundStyle(Theme.text)
                            }
                            .frame(maxWidth: .infinity)
                        }
                    }
                    .padding(.vertical, 8)
                    .background(Theme.surface2, in: RoundedRectangle(cornerRadius: 14))
                    VStack(spacing: 7) {
                        ForEach(Array([(0.15, 0.75, "sun"), (0.3, 0.9, "sun_cloud"), (0.05, 0.6, "rain"), (0.2, 0.8, "sun_small_cloud")].enumerated()),
                                id: \.offset) { _, r in
                            HStack(spacing: 6) {
                                Skel(width: 18, alpha: 0.3)
                                DuoIcon(name: r.2, size: 13, color: Theme.sky)
                                GeometryReader { g in
                                    ZStack(alignment: .leading) {
                                        Capsule().fill(Theme.text.opacity(0.08))
                                        Capsule().fill(LinearGradient(colors: [Theme.sky, Theme.terra], startPoint: .leading, endPoint: .trailing))
                                            .frame(width: g.size.width * CGFloat(r.1 - r.0)).offset(x: g.size.width * CGFloat(r.0))
                                    }
                                }
                                .frame(height: 5)
                            }
                        }
                    }
                    .padding(.horizontal, 10).padding(.vertical, 8)
                    .background(Theme.surface2, in: RoundedRectangle(cornerRadius: 14))
                    Spacer(minLength: 0)
                }
                .padding(.top, 26).padding(.horizontal, 10)
            }
        }
    }
}

/// Vakitler ekranı: akşam gökyüzü zeminli geri sayım kartı ve altı vakit satırı (sıradaki vurgulu)
private struct PrayerArt: View {
    private let rows = [("dawn", "05:42"), ("sunrise", "07:10"), ("noon", "12:58"), ("afternoon", "15:46"), ("sunset", "18:12"), ("night", "19:36")]

    var body: some View {
        Looping(half: 1.5) { k in
            PhoneFrame {
                VStack(spacing: 7) {
                    ZStack(alignment: .bottomTrailing) {
                        VStack(alignment: .leading, spacing: 2) {
                            Skel(width: 70, alpha: 0.65, color: .white)
                            Text(String(format: "01:24:%02d", max(0, 10 - Int(k * 3))))
                                .font(.system(size: 28, weight: .light)).monospacedDigit().foregroundStyle(.white)
                            Spacer(minLength: 0)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        DuoIcon(name: "mosque", size: 30, color: .white)
                    }
                    .padding(10)
                    .frame(height: 78)
                    .background(LinearGradient(colors: [rgb(0xE9A86B), rgb(0xC9707A), rgb(0x6E5A8E)], startPoint: .top, endPoint: .bottom),
                                in: RoundedRectangle(cornerRadius: 16))
                    VStack(spacing: 2) {
                        ForEach(Array(rows.enumerated()), id: \.offset) { i, r in
                            let next = i == 4
                            HStack(spacing: 7) {
                                DuoIcon(name: r.0, size: 15, color: next ? Theme.accent : Theme.gold)
                                Skel(width: i % 2 == 0 ? 44 : 36, alpha: next ? 0.45 : 0.22)
                                Spacer(minLength: 0)
                                Text(r.1).font(.system(size: 11, weight: next ? .bold : .regular)).monospacedDigit()
                                    .foregroundStyle(next ? Theme.accent : Theme.text)
                            }
                            .padding(.horizontal, 6).padding(.vertical, 4)
                            .background(next ? Theme.accent.opacity(0.14) : .clear, in: RoundedRectangle(cornerRadius: 8))
                        }
                    }
                    .padding(.horizontal, 8).padding(.vertical, 6)
                    .background(Theme.surface2, in: RoundedRectangle(cornerRadius: 14))
                    Spacer(minLength: 0)
                }
                .padding(.top, 26).padding(.horizontal, 10)
            }
        }
    }
}
