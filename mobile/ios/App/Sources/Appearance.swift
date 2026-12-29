import PhotosUI
import SwiftUI
import UIKit

/// Saat yazı tipi (30 Ekim 2026, rakip analizi #26): dijital ve çevirmeli saat rakamları; seçim `clockFont`
enum ClockFont: String, CaseIterable, Identifiable {
    case rounded, standard, serif, mono, light

    var id: String { rawValue }
    var title: String { L("look.font.\(rawValue)") }
    static var current: ClockFont { ClockFont(rawValue: UserDefaults.standard.string(forKey: "clockFont") ?? "") ?? .rounded }

    func font(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        switch self {
        case .rounded: .system(size: size, weight: weight, design: .rounded)
        case .standard: .system(size: size, weight: weight, design: .default)
        case .serif: .system(size: size, weight: weight, design: .serif)
        case .mono: .system(size: size, weight: weight, design: .monospaced)
        case .light: .system(size: size, weight: .thin, design: .default)
        }
    }
}

/// Tam ekran arka plan fotoğrafı: yalnız telefonda (Application Support), en uzun kenar 1600 px JPEG
enum FullscreenPhoto {
    static let versionKey = "fsPhoto"
    private static let name = "fs-photo.jpg"
    static var url: URL { PhotoFile.url(name) }
    static var image: UIImage? { PhotoFile.image(name, version: UserDefaults.standard.double(forKey: versionKey)) }

    static func save(_ data: Data) -> Bool {
        guard PhotoFile.save(data, name: name, maxSide: 1600) else { return false }
        UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: versionKey)
        return true
    }

    static func remove() {
        PhotoFile.remove(name)
        UserDefaults.standard.set(0.0, forKey: versionKey)
    }

    // MARK: Fotoğraf slaytı (rakip analizi #24): ana fotoğrafa ek en çok 10 fotoğraf, `fsSlideEvery` saniyede bir sırayla
    static let slidesKey = "fsSlides", slideVersionKey = "fsSlideV", slideEveryKey = "fsSlideEvery"
    static let maxSlides = 10
    static let intervals = [10, 30, 60, 300]
    private static func slideName(_ i: Int) -> String { "fs-slide-\(i).jpg" }
    static var slideCount: Int { UserDefaults.standard.integer(forKey: slidesKey) }
    static var hasAny: Bool { UserDefaults.standard.double(forKey: versionKey) > 0 || slideCount > 0 }
    /// Fotoğraf slaytı açık mı (29 Aralık 2026, patronun isteği: Düzenle'de anahtar; açılınca fotoğraf seçimi görünür)
    static let onKey = "fs.slides.on"
    /// Saatin altında fotoğraf gösterilir mi (anahtar açık ve en az bir fotoğraf var)
    static var showing: Bool { UserDefaults.standard.bool(forKey: onKey) && hasAny }

    /// Seçilen fotoğrafları slayda ekler; eklenen sayıyı döner
    static func addSlides(_ items: [Data]) -> Int {
        var n = slideCount, added = 0
        let main = UserDefaults.standard.double(forKey: versionKey) > 0 ? 1 : 0
        for d in items where n + main < maxSlides {
            if PhotoFile.save(d, name: slideName(n), maxSide: 1600) { n += 1; added += 1 }
        }
        UserDefaults.standard.set(n, forKey: slidesKey)
        UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: slideVersionKey)
        return added
    }

    static func clearSlides() {
        for i in 0..<maxSlides { PhotoFile.remove(slideName(i)) }
        UserDefaults.standard.set(0, forKey: slidesKey)
        UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: slideVersionKey)
    }

    private static var list: [(String, Double)] {
        let d = UserDefaults.standard
        var list: [(String, Double)] = []
        let v = d.double(forKey: versionKey), sv = d.double(forKey: slideVersionKey)
        if v > 0 { list.append((name, v)) }
        for i in 0..<slideCount { list.append((slideName(i), sv)) }
        return list
    }
    static var count: Int { list.count }
    /// Bütün fotoğraflar sırayla (Fotoğraf slaytı sayfasındaki küçük görüntüler)
    static var images: [UIImage] { list.compactMap { PhotoFile.image($0.0, version: $0.1) } }

    /// Sıradaki fotoğrafı kaldırır (ana fotoğraf ya da slayt; sonrakiler bir öne kayar)
    static func remove(at index: Int) {
        var i = index
        if UserDefaults.standard.double(forKey: versionKey) > 0 {
            if i == 0 { remove(); return }
            i -= 1
        }
        let n = slideCount
        guard i >= 0, i < n else { return }
        PhotoFile.remove(slideName(i))
        for k in (i + 1)..<max(i + 1, n) { try? FileManager.default.moveItem(at: PhotoFile.url(slideName(k)), to: PhotoFile.url(slideName(k - 1))) }
        UserDefaults.standard.set(n - 1, forKey: slidesKey)
        UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: slideVersionKey)
    }

    /// O anda gösterilecek fotoğraf (ana fotoğraf + slaytlar sırayla)
    static func image(at date: Date) -> UIImage? {
        let d = UserDefaults.standard
        let list = Self.list
        guard !list.isEmpty else { return nil }
        let every = max(5, d.integer(forKey: slideEveryKey) == 0 ? 30 : d.integer(forKey: slideEveryKey))
        let i = Int(date.timeIntervalSince1970 / Double(every)) % list.count
        return PhotoFile.image(list[i].0, version: list[i].1)
    }
}

/// Tam ekranda yön kilidi (rakip analizi #22): AppDelegate bu maskeyi döner
@MainActor
enum OrientationLock {
    static var mask: UIInterfaceOrientationMask = UIDevice.current.userInterfaceIdiom == .pad ? .all : .allButUpsideDown

    static func set(_ m: UIInterfaceOrientationMask) {
        mask = m
        guard let scene = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }).first else { return }
        for w in scene.windows { w.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations() }
        scene.requestGeometryUpdate(.iOS(interfaceOrientations: m)) { _ in }
    }

    /// Şu anki yöne kilitle
    static func lockCurrent() {
        let o = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.interfaceOrientation }.first ?? .portrait
        switch o {
        case .landscapeLeft: set(.landscapeLeft)
        case .landscapeRight: set(.landscapeRight)
        case .portraitUpsideDown: set(.portraitUpsideDown)
        default: set(.portrait)
        }
    }

    static func unlock() { set(UIDevice.current.userInterfaceIdiom == .pad ? .all : .allButUpsideDown) }
}

/// Telefonda saklanan küçültülmüş fotoğraflar (tam ekran saat, geri sayımlar): Application Support altında JPEG.
/// Okunan görüntü sürüm numarasıyla önbellekte tutulur (saniyede yenilenen ekranlar dosyayı tekrar okumasın).
enum PhotoFile {
    private static let cache = NSCache<NSString, UIImage>()

    static func url(_ name: String) -> URL {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir.appendingPathComponent(name)
    }

    static func image(_ name: String, version: Double) -> UIImage? {
        guard version > 0 else { return nil }
        let key = "\(name)#\(version)" as NSString
        if let img = cache.object(forKey: key) { return img }
        guard let img = UIImage(contentsOfFile: url(name).path) else { return nil }
        cache.setObject(img, forKey: key)
        return img
    }

    /// En uzun kenarı `maxSide` piksele küçültüp JPEG olarak yazar
    static func save(_ data: Data, name: String, maxSide: CGFloat) -> Bool {
        guard let img = UIImage(data: data) else { return false }
        let scale = min(1, maxSide / max(img.size.width, img.size.height))
        let size = CGSize(width: img.size.width * scale, height: img.size.height * scale)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let out = UIGraphicsImageRenderer(size: size, format: format).image { _ in img.draw(in: CGRect(origin: .zero, size: size)) }
        guard let jpg = out.jpegData(compressionQuality: 0.8) else { return false }
        return (try? jpg.write(to: url(name), options: .atomic)) != nil
    }

    static func remove(_ name: String) {
        try? FileManager.default.removeItem(at: url(name))
    }
}

/// Ayarlar › Saat görünümü (29 Aralık 2026, patronun isteği): saat tipi ve 24/12; tipine göre ayarlar (analogda kadranlar,
/// dijitalde yazı tipi, çevirmelide kart ayarları); yatayda saatin yanı; tam ekran arka planı; yüzen saat. Widget galerisi
/// ve kilit ekranındaki hava saat ekranının "Daha fazla" penceresinde; saniye kartı, uygulama simgesi, saatin altındaki
/// metin, saat boyutu, hava zemini, fotoğraf ve gece modu kalktı (Android'deki AppearanceScreen ile aynı)
struct AppearanceView: View {
    @AppStorage("clockFont") private var clockFont = ClockFont.rounded.rawValue
    @AppStorage(FullscreenBackground.key) private var bgRaw = ""
    @AppStorage(FlipLook.pairKey) private var flipPair = false
    @AppStorage(FlipLook.smallSecKey) private var flipSmallSec = false
    @AppStorage(FlipLook.hingeKey) private var flipHinge = true
    @AppStorage(FlipLook.cardKey) private var flipCard = "theme"
    @AppStorage("clockModel") private var modelID = ClockModel.classic.rawValue
    @AppStorage("h12") private var h12 = false

    private func cardSwatch(_ id: String) -> some View {
        let color: Color = FlipLook.colors(id).bg
        let label: String = id == "theme" ? L("wall.none") : L("color." + id)
        let selected = flipCard == id
        return Button { flipCard = id } label: {
            Circle().fill(color).frame(width: 28, height: 28)
                .overlay(Circle().stroke(selected ? Theme.text : Theme.border, lineWidth: selected ? 3 : 1).padding(-4))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private var style: ClockModel { ClockModel.style(of: ClockModel(rawValue: modelID) ?? .classic) }
    private var background: FullscreenBackground { FullscreenBackground.of(bgRaw) }

    var body: some View {
        Form {
            Section(L("clock.type")) {
                TimelineView(.periodic(from: .now, by: 1)) { context in
                    ClockModelView(model: style, now: context.date, place: PlaceModel.shared.place)
                        .frame(height: 200)
                        .allowsHitTesting(false)
                }
                Picker(L("clock.type"), selection: Binding(get: { style.rawValue }, set: { modelID = $0 })) {
                    ForEach(ClockModel.styles) { m in Text(m.styleName).tag(m.rawValue) }
                }
                .pickerStyle(.segmented)
                .labelsHidden()
                Picker(L("client.formatLabel"), selection: $h12) {
                    Text(L("client.format24")).tag(false)
                    Text(L("client.format12")).tag(true)
                }
                .pickerStyle(.segmented)
                .labelsHidden()
            }
            if style == .classic {
                Section {
                    NavigationLink { DialGalleryView() } label: {
                        LabeledContent {
                            Text(DialFace.current.title)
                        } label: {
                            Label(L("dial.title"), systemImage: "clock")
                        }
                    }
                }
            }
            if style == .digital {
                Section(L("look.font")) {
                    TimelineView(.periodic(from: .now, by: 1)) { context in
                        Text(Fmt.bare(context.date, seconds: true))
                            .font((ClockFont(rawValue: clockFont) ?? .rounded).font(52))
                            .monospacedDigit()
                            .foregroundStyle(Theme.ink)
                            .lineLimit(1)
                            .minimumScaleFactor(0.5)
                            .frame(maxWidth: .infinity)
                            .environment(\.layoutDirection, .leftToRight)
                    }
                    Picker(L("look.font"), selection: $clockFont) {
                        ForEach(ClockFont.allCases) { f in Text(f.title).tag(f.rawValue) }
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                }
            }
            if style == .flip {
                Section(L("stage.models.flip")) {
                    Toggle(L("flip.pair"), isOn: $flipPair)
                    Toggle(L("flip.smallSec"), isOn: $flipSmallSec)
                    Toggle(L("flip.hinge"), isOn: $flipHinge)
                    VStack(alignment: .leading, spacing: 8) {
                        Text(L("flip.card")).font(.subheadline).foregroundStyle(Theme.muted)
                        HStack(spacing: 10) {
                            ForEach(FlipLook.cards.map(\.id), id: \.self) { id in cardSwatch(id) }
                        }
                        .padding(4)
                    }
                }
            }
            // Saat görünümü dışındaki ayarlar "Daha fazla"da (29 Aralık 2026, patronun isteği)
            Section {
                NavigationLink { AppearanceMoreView() } label: {
                    Label(L("common.more"), systemImage: "square.grid.2x2")
                }
            }
        }
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(L("look.title"))
        .navigationBarTitleDisplayMode(.large)
    }

}

/// Saat görünümünün "Daha fazla" sayfası (29 Aralık 2026, patronun isteği): yatayda saatin yanı, arka planda hava
/// (tek satır, başlıksız), yüzen saat
struct AppearanceMoreView: View {
    @AppStorage(FullscreenBackground.key) private var bgRaw = ""

    var body: some View {
        Form {
            // Yatayda saatin yanında (2. analiz #169)
            Section { FsDuoPicker() }
            Section {
                Toggle(L("look.bgWeather"), isOn: Binding(get: { FullscreenBackground.of(bgRaw) == .weather },
                                                          set: { bgRaw = ($0 ? FullscreenBackground.weather : .plain).rawValue }))
            }
            FloatingClockSection()
        }
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(L("common.more"))
        .navigationBarTitleDisplayMode(.large)
    }
}

/// Fotoğraf slaytı (29 Aralık 2026, patronun isteği): Düzenle'deki anahtar açılınca görünür; en çok 10 fotoğraf, tek tek
/// kaldırılır, dönme süresini kişi seçer. Form/List içinde bölüm olarak kullanılır.
struct PhotoSlidesSections: View {
    @AppStorage(FullscreenPhoto.slidesKey) private var slideCount = 0
    @AppStorage(FullscreenPhoto.versionKey) private var photoVersion = 0.0
    @AppStorage(FullscreenPhoto.slideEveryKey) private var slideEvery = 30
    @State private var items: [PhotosPickerItem] = []

    var body: some View {
        let images = FullscreenPhoto.images
        let room = FullscreenPhoto.maxSlides - FullscreenPhoto.count
        Group {
            Section {
                if !images.isEmpty {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                        ForEach(Array(images.enumerated()), id: \.offset) { i, img in
                            Image(uiImage: img).resizable().scaledToFill()
                                .frame(height: 110).frame(maxWidth: .infinity).clipped()
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                                .overlay(alignment: .topTrailing) {
                                    Button {
                                        FullscreenPhoto.remove(at: i)
                                        slideCount = FullscreenPhoto.slideCount
                                        photoVersion = UserDefaults.standard.double(forKey: FullscreenPhoto.versionKey)
                                    } label: {
                                        Image(systemName: "xmark").font(.footnote.weight(.bold)).foregroundStyle(.white)
                                            .frame(width: 30, height: 30).background(Color.black.opacity(0.55), in: Circle())
                                    }
                                    .buttonStyle(.plain)
                                    .padding(4)
                                    .accessibilityLabel(L("look.photo.remove"))
                                }
                        }
                    }
                    .padding(.vertical, 4)
                }
                if room > 0 {
                    PhotosPicker(selection: $items, maxSelectionCount: room, matching: .images) {
                        Label(L("look.slideAdd"), systemImage: "plus")
                    }
                }
            }
            if FullscreenPhoto.count > 1 {
                Section {
                    Picker(L("look.slideEvery"), selection: $slideEvery) {
                        ForEach(FullscreenPhoto.intervals, id: \.self) { s in
                            Text(s < 60 ? "\(s) " + L("common.secondsShort") : "\(s / 60) " + L("client.minuteShort")).tag(s)
                        }
                    }
                }
            }
        }
        .onChange(of: items) { _, new in
            guard !new.isEmpty else { return }
            Task {
                var datas: [Data] = []
                for it in new { if let d = try? await it.loadTransferable(type: Data.self) { datas.append(d) } }
                _ = FullscreenPhoto.addSlides(datas)
                slideCount = FullscreenPhoto.slideCount
                items = []
            }
        }
    }
}

