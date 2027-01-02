import SwiftUI
import AppIntents

// MARK: Ayarlar

struct SettingsView: View {
    /// Tümü'deki Ayarlar grubunun düğmesinden açılınca yalnız o grup (28 Aralık 2026): general, look, support
    var group: String? = nil
    @AppStorage(AppLanguage.key) private var language = ""
    @State private var languageChanged = false
    @AppStorage("appearance") private var appearance = "system"
    @AppStorage("units") private var units = Units.systemDefault
    @AppStorage("units.pressure") private var pressureUnit = "auto"
    /// Renk değişince bu sayfa da yeni renkle çizilir
    @AppStorage("accent") private var accent = AccentPalette.defaultID
    @AppStorage(Features.key) private var features = ""
    @State private var syncOn = CloudSync.enabled

    /// Ayarlarda arama (2. analiz #198): satır başlıklarında geçen sözcükler
    @State private var query = ""

    private func inGroup(_ g: String) -> Bool { group == nil || group == g }

    /// Grupların adları (Tümü'deki düğmeler ve sayfa başlıkları; Android SETTINGS_GROUP_TITLES ile aynı)
    static let groupTitles = ["general": "settings.color.general"]

    private func shows(_ keys: String...) -> Bool {
        let q = query.trimmingCharacters(in: .whitespaces)
        return q.isEmpty || keys.contains { L($0).localizedStandardContains(q) }
    }

    var body: some View {
        // Üç başlık (28 Aralık 2026, soru 20): Genel, Renk ve görünüm, Destek; satırda şimdiki değer,
        // uzun açıklamalar alt sayfada, en üstte arama
        // Başka sayfada da duranlar ayarlardan kalktı (28 Aralık 2026, patronun kararı, soru 20): konum (Vakitler ve Hava'nın
        // sağ üstü), 24/12 (Saat görünümü), Saat grubu (saat ekranı › Daha fazla); arama onları yine bulur (AllPrefs.settings)
        let general = ["features.barTitle", "bar.add", "settings.notifications", "widgets.gallery", "lang.title", "settings.units",
                       "settings.pressureUnit", "sync.title", "siri.title"]
        let look = ["settings.color", "settings.appearance", "fontScale.title"]
        let support = ["support.title", "support.rate", "support.share", "settings.about"]
        Form {
            // Hesap (üyelik aşama 1, 10 Kasım 2026): isteğe bağlı; satırda e-posta ya da "Giriş yapılmadı"
            // Hesap satırı kalktı: hesap alt çubuğun Profil sekmesinde (28 Aralık 2026)
            if inGroup("general"), shows("settings.notifications") {
                Section(L("settings.color.general")) {
                    // Alt çubuk sayfası kalktı (28 Aralık 2026, patronun isteği): çubuk basılı tutup sürükleyerek ve "Ekle"den düzenlenir
                    if shows("settings.notifications") {
                        NavigationLink { NotificationsView() } label: { BoxLabel(L("settings.notifications"), duo: "bell", tint: Theme.sage) }
                    }
                }
            }
            // Görünüm, dil, birimler, basınç birimi tek kutuda, açılır seçimle (28 Aralık 2026, patronun isteği)
            if inGroup("general"), shows("settings.appearance", "lang.title", "settings.units", "settings.pressureUnit") {
                Section {
                    if shows("settings.appearance") {
                        Picker(selection: $appearance) {
                            Text(L("settings.system")).tag("system")
                            Text(L("settings.light")).tag("light")
                            Text(L("settings.dark")).tag("dark")
                        } label: { BoxLabel(L("settings.appearance"), duo: "halfmoon", tint: Theme.sage) }
                        .pickerStyle(.menu)
                    }
                    if shows("lang.title") {
                        Picker(selection: Binding(get: { language }, set: { c in
                            guard c != language else { return }
                            AppLanguage.set(c); languageChanged = true
                        })) {
                            Text(L("lang.system")).tag("")
                            ForEach(AppLanguage.all) { Text($0.native).tag($0.code) }
                        } label: { BoxLabel(L("lang.title"), duo: "language", tint: Theme.sage) }
                        .pickerStyle(.menu)
                    }
                    if shows("settings.units") {
                        Picker(selection: $units) {
                            Text(L("settings.units.metric")).tag("metric")
                            Text(L("settings.units.imperial")).tag("imperial")
                        } label: { BoxLabel(L("settings.units"), duo: "ruler", tint: Theme.sage) }
                        .pickerStyle(.menu)
                    }
                    // Basınç birimi (2. analiz #106)
                    if shows("settings.pressureUnit") {
                        Picker(selection: $pressureUnit) {
                            Text(L("countdowns.unit.auto")).tag("auto")
                            ForEach(["hPa", "mmHg", "inHg"], id: \.self) { Text($0).tag($0) }
                        } label: { BoxLabel(L("settings.pressureUnit"), duo: "gauge", tint: Theme.sage) }
                        .pickerStyle(.menu)
                    }
                }
            }
            // Uygulama rengi (yalnız atmosfer) ve yazı boyutu; ayrı "Renk ve görünüm" kutusu kalktı (28 Aralık 2026)
            if inGroup("general"), shows("settings.color", "fontScale.title") {
                Section {
                    if shows("settings.color") {
                        NavigationLink { AccentPickerView() } label: { BoxLabel(L("settings.color"), duo: "palette", tint: Theme.dusk) }
                    }
                    // Yazı boyutu (2. analiz #77): uygulamanın bütün yazıları, %100 telefonun ayarı
                    if shows("fontScale.title") { FontScaleRow() }
                }
            }
            // Yedek ve kısayollar (28 Aralık 2026: ayrı kutu kalktı, Genel'in sonunda)
            if inGroup("general"), shows("sync.title", "siri.title", "widgets.gallery") {
                Section {
                    // Sunucusuz eşitleme (CloudSync.swift): aynı Apple hesabındaki cihazlar arasında, iCloud anahtar-değer deposu
                    if shows("sync.title") {
                        Toggle(isOn: Binding(get: { syncOn }, set: { syncOn = $0; CloudSync.setEnabled($0) })) {
                            BoxLabel(L("sync.title"), duo: "backup", tint: Theme.sky)
                        }
                    }
                    // Siri ve Kısayollar (AppIntents.swift): Kısayollar uygulamasındaki eylemlere bağlantı ve şarj otomasyonu notu
                    if shows("siri.title") {
                        NavigationLink {
                            SettingsNoteView(title: L("siri.title"), text: L("siri.note")) {
                                ShortcutsLink().shortcutsLinkStyle(.automaticOutline)
                            }
                        } label: { BoxLabel(L("siri.title"), duo: "wand", tint: Theme.sky) }
                    }
                    // Widget'lar Siri'nin altında (29 Aralık 2026, patronun isteği)
                    if shows("widgets.gallery") {
                        NavigationLink { WidgetGalleryView() } label: { BoxLabel(L("widgets.gallery"), duo: "widgets", tint: Theme.sky) }
                    }
                }
            }
            // Puanla ve paylaş (28 Aralık 2026: QR kod, hata bildir, diğer ürünler, sürüm ve tanıtım satırları kalktı)
            // Destek ve paylaşım ayrı kutu değil, Genel'in sonunda (28 Aralık 2026, patronun isteği)
            if inGroup("general"), support.contains(where: { shows($0) }) {
                SupportSection()
                // Hakkında Ayarlar'dadır (Seçenek B); rozetler Tümü'nde, Tümü yokken (hiçbir özellik açık değil) burada
                Section {
                    // Rozetler yalnız ayarlar ızgarasındaki kendi karesinde (28 Aralık 2026, soru 20)
                    NavigationLink { AboutView() } label: { BoxLabel(L("settings.about"), duo: "info", tint: Theme.gold) }
                    // "Tanıtımı yeniden göster" kalktı (28 Aralık 2026, patronun isteği)
                }
            }
            // Aramada araçlar ve sayfalar da çıkar (önceki Tümü araması; 28 Aralık 2026)
            let more = group == nil ? AllPrefs.search(query).filter { !$0.0.id.hasPrefix("s:") } : []
            if !more.isEmpty {
                Section {
                    ForEach(Array(more.prefix(40).enumerated()), id: \.offset) { _, pair in
                        Button { AllPrefs.open(pair.0) } label: {
                            HStack {
                                BoxLabel(AllPrefs.title(pair.0), icon: pair.0.icon, tint: pair.0.cat.color)
                                Spacer()
                                Text(pair.1).font(.caption).foregroundStyle(Theme.muted)
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            if group == nil, more.isEmpty, ![general, look, support].joined().contains(where: { shows($0) }) {
                ContentUnavailableView.search(text: query)
            }
            // Vakitler kapalıyken görünür giriş (26 Aralık 2026, Ramazan rakip analizi #20); kimsenin inancı tahmin edilmez
            if group == nil, query.trimmingCharacters(in: .whitespaces).isEmpty, !Features.isOn(.prayer) {
                Section {
                    Text(L("all.faithOff")).font(.subheadline).foregroundStyle(Theme.muted)
                    Button(L("all.faithOn")) { Features.set(.prayer, on: true) }
                }
            }
        }
        .modifier(SettingsSearch(on: group == nil, query: $query))
        // Dil değişince uygulama yeniden açılınca geçer (iOS)
        .alert(L("lang.restart"), isPresented: $languageChanged) { Button(L("common.done")) {} }
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(group.map { L(SettingsView.groupTitles[$0] ?? "settings.title") } ?? L("settings.title"))
        .navigationBarTitleDisplayMode(.large)
    }
}

/// Arama yalnız bütün ayarlar sayfasında (grup sayfasında yok)
private struct SettingsSearch: ViewModifier {
    let on: Bool
    @Binding var query: String
    func body(content: Content) -> some View {
        if on {
            content.searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always), prompt: L("settings.search"))
        } else {
            content
        }
    }
}

/// Uygulama rengi: dört grupta 24 renk (genel, çocuklar, zarif, iş); seçim `accent` anahtarında
/// Ayarlardaki uzun açıklamalar için alt sayfa (2. analiz #198)
struct SettingsNoteView<Extra: View>: View {
    let title: String
    let text: String
    @ViewBuilder var extra: () -> Extra

    var body: some View {
        Form {
            Section { extra() } footer: { Text(text) }
        }
        .themedBackground()
        .navigationTitle(title)
    }
}

extension SettingsNoteView where Extra == EmptyView {
    init(title: String, text: String) {
        self.init(title: title, text: text) { EmptyView() }
    }
}

struct AccentPickerView: View {
    @AppStorage("accent") private var accent = AccentPalette.defaultID
    @AppStorage(Atmosphere.key) private var atmo = ""

    var body: some View {
        List {
            // Adlı atmosferler (2. analiz #78): üç sütunlu ızgara; seçili kart ışır, köşesinde onay
            // (28 Aralık 2026, patronun isteği: yana kaydırma ve açıklama kalktı)
            Section {
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 12), count: 3), spacing: 12) {
                    atmoCard(nil)
                    atmoCard(Atmosphere.daylight())
                    ForEach(Atmosphere.all) { atmoCard($0) }
                }
                .padding(.vertical, 10)
                .listRowInsets(EdgeInsets(top: 0, leading: 12, bottom: 0, trailing: 12))
            }
            // Renk seçenekleri, örnek ve sıfırlama kalktı; yalnız atmosfer (28 Aralık 2026, patronun isteği)
        }
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(L("settings.color"))
        .navigationBarTitleDisplayMode(.large)
    }

    private func atmoCard(_ a: Atmosphere?) -> some View {
        let on = (a?.id ?? "") == atmo
        let name = a.map { L("atmo.\($0.id)") } ?? L("atmo.none")
        return Button { atmo = a?.id ?? "" } label: {
            ZStack(alignment: .bottomLeading) {
                RoundedRectangle(cornerRadius: 16)
                    .fill(a.map { LinearGradient(colors: [$0.top, $0.bottom], startPoint: .top, endPoint: .bottom) }
                          ?? LinearGradient(colors: [Theme.bg, Theme.bg], startPoint: .top, endPoint: .bottom))
                // Örnek kart ve vurgu rengi: zeminin üstünde nasıl görüneceği
                VStack(alignment: .leading, spacing: 6) {
                    RoundedRectangle(cornerRadius: 6).fill(Theme.surface).frame(maxWidth: .infinity).frame(height: 26).padding(.trailing, 14)
                    Capsule().fill(Theme.accent).frame(width: 40, height: 8)
                    Spacer()
                    Text(name).font(.footnote.weight(on ? .bold : .semibold)).foregroundStyle(Theme.text).lineLimit(2)
                }
                .padding(10)
                if on {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.title3)
                        .foregroundStyle(.white, Theme.accent)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
                        .padding(8)
                }
            }
            .aspectRatio(0.75, contentMode: .fit)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(on ? Theme.accent : Theme.border, lineWidth: on ? 2 : 1))
            .shadow(color: on ? Theme.accent.opacity(0.45) : .clear, radius: 10)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(name)
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func swatch(_ p: AccentPalette, label: String) -> some View {
        let on = p.id == accent
        return Button {
            if accent != p.id { BadgeStore.shared.hit(.renk) }
            accent = p.id
        } label: {
            // Üç renk: ana renk, ikinci renk ve kadran/zemin tonu
            HStack(spacing: 0) {
                Rectangle().fill(p.color)
                VStack(spacing: 0) {
                    Rectangle().fill(p.secondColor)
                    Rectangle().fill(p.faceColor)
                }
            }
            .frame(width: 40, height: 40)
            .clipShape(Circle())
            .overlay {
                if on {
                    Image(systemName: "checkmark")
                        .font(.headline.weight(.bold))
                        .foregroundStyle(.white)
                        .shadow(radius: 2)
                }
            }
            .overlay(Circle().stroke(Theme.text.opacity(on ? 0.6 : 0), lineWidth: 2).padding(-4))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
        .accessibilityAddTraits(on ? .isSelected : [])
    }
}

// MARK: Gizlilik

struct PrivacyView: View {
    var body: some View {
        Form {
            Section {
                Text(L("settings.privacyNote"))
            }
            Section {
                Link(L("privacy.full"), destination: SiteLinks.privacy)
                    .tint(Theme.accent)
            }
        }
        .themedBackground()
        .navigationTitle(L("settings.privacy"))
        .navigationBarTitleDisplayMode(.large)
    }
}

// MARK: Hakkında

/// Uygulama adı, sürüm, web sitesi ve iletişim; iletişimin altında sağda sitedeki Bumba Life rozeti (açık/koyu)
struct AboutView: View {
    var body: some View {
        Form {
            Section {
                VStack(spacing: 8) {
                    Image(systemName: "clock")
                        .font(.system(size: 44, weight: .light))
                        .foregroundStyle(Theme.accent)
                    Text(L("app.displayName")).font(.title2.weight(.bold))
                    Text(Self.version).font(.footnote).foregroundStyle(Theme.muted)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
            }
            Section {
                Link(destination: URL(string: "https://time.bumba.tr")!) {
                    LabeledContent(L("settings.website"), value: "time.bumba.tr")
                }
                Link(destination: URL(string: "mailto:bilgi@bumbagroup.com")!) {
                    LabeledContent(L("about.contact"), value: "bilgi@bumbagroup.com")
                }
            } footer: {
                // Sitedeki Bumba Life rozeti, iletişimin hemen altında sağda (18 Ekim 2026, sahibin isteği)
                HStack {
                    Spacer()
                    Link(destination: URL(string: "https://bumbagroup.com/life")!) {
                        Image("BumbaLife")
                            .resizable()
                            .scaledToFit()
                            .frame(width: 164, height: 28)
                    }
                    .accessibilityLabel(L("brand.product"))
                }
                .padding(.top, 12)
            }
            .tint(Theme.text)
            // E-posta listesi, gizlilik bağlantısı ve lisanslar Hakkında'dan kalktı (28 Aralık 2026, patronun isteği):
            // gizlilik ve lisanslar üye ol ekranında (LegalLinksSection); liste yalnız sitede
        }
        .themedBackground()
        .navigationTitle(L("settings.about"))
        .navigationBarTitleDisplayMode(.large)
    }

    private static var version: String {
        let v = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? ""
        let b = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? ""
        return "\(v) (\(b))"
    }
}

/// Gizlilik bağlantısı ve açık lisanslı parçalar (Meteocons, Phosphor MIT; yazı tipleri OFL; ezan kayıtları): üye ol
/// ekranında (28 Aralık 2026, patronun isteği; önceden Hakkında'daydı)
struct LegalLinksSection: View {
    var body: some View {
        Section {
            Link(L("settings.privacy"), destination: SiteLinks.privacy)
                .tint(Theme.accent)
            Text(L("about.credits")).font(.footnote).foregroundStyle(Theme.muted)
            ForEach(AdhanVoice.allCases.filter { $0 != .full }, id: \.rawValue) { Text($0.credit).font(.footnote).foregroundStyle(Theme.muted) }
            Link(L("about.license"), destination: URL(string: "https://github.com/basmilius/meteocons/blob/main/LICENSE")!)
                .font(.footnote)
                .tint(Theme.accent)
            Link(L("about.licensePhosphor"), destination: URL(string: "https://github.com/phosphor-icons/core/blob/main/LICENSE")!)
                .font(.footnote)
                .tint(Theme.accent)
            Link(L("about.licenseFonts"), destination: URL(string: "https://openfontlicense.org/open-font-license-official-text/")!)
                .font(.footnote)
                .tint(Theme.accent)
        }
    }
}

/// Sitedeki sayfalar, uygulamanın dilinde
enum SiteLinks {
    static var privacy: URL {
        let lang = AppLocale.code
        let path = lang == "tr" ? "/gizlilik/" : "/\(lang)/privacy/"
        return URL(string: "https://time.bumba.tr" + path)!
    }
}
