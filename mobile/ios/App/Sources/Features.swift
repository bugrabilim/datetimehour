import SwiftUI

/// Alt bar yerine özellik aç/kapa (30 Ekim 2026, sahibin kararı): ilk açılışta yalnız Saat; Ayarlar › Özellikler'den
/// Hava, Takvim, Dünya, Mevsimler, Vakitler ve Araçlar tek tek açılır. 3 Kasım 2026'dan beri (Seçenek B) alt çubukta
/// Saat, kullanıcının seçtiği en çok 3 özellik ve "Tümü" durur; yalnız Saat açıksa çubuk yok (Ayarlar dişliden açılır).
/// Kayıt `features` (virgülle, Android ile aynı). Kayıt yoksa: önceki sürümü kullananlarda hepsi açık (göç), yeni kurulumda boş.
enum Features {
    static let key = "features"
    /// Alt çubuktaki özellikler (en çok 3, sırayla; Seçenek B, 2. analiz #194; Android ile aynı)
    static let barKey = "features.bar"
    /// 25 Aralık 2026'dan beri 4 (patronun isteği: Saat · Hava · Takvim · Vakitler · Ekle · Tümü)
    static let barMax = 4
    static let optional: [AppTab] = [.weather, .calendar, .world, .seasons, .prayer, .tools]
    /// Alt çubuğa girebilenler (Araçlar her zaman "Tümü"nde)
    /// 28 Aralık 2026 (patronun isteği): Mevsimler kalktı; Dünya çubuğa sabit (`pin`)
    static let barOptions: [AppTab] = [.weather, .calendar, .world, .prayer]
    /// Birden çok özellik aynı anda açılınca (ilk kurulum, göç) çubuğa giriş sırası
    static let barDefault: [AppTab] = [.prayer, .weather, .calendar, .world]

    static func parse(_ raw: String) -> Set<AppTab> {
        Set(raw.split(separator: ",").compactMap { k in optional.first { $0.key == k } })
    }

    static func raw(_ tabs: Set<AppTab>) -> String {
        optional.filter(tabs.contains).map(\.key).joined(separator: ",")
    }

    static func parseBar(_ raw: String) -> [AppTab] {
        var out: [AppTab] = []
        for k in raw.split(separator: ",") {
            if let t = barOptions.first(where: { $0.key == k }), !out.contains(t) { out.append(t) }
        }
        return Array(out.prefix(barMax))
    }

    /// Alt çubuk (Seçenek B): Saat her zaman ilk, "Tümü" (.tools) her zaman son, aradakiler kullanıcının seçtiği en çok 3
    /// özellik. Hiçbir özellik açık değilse çubuk yok. Çubukta olmayan bir özellik bildirimden, widget'tan ya da Tümü'nden
    /// açılırsa çubuk değişmez; sayfa üstte geri düğmesiyle açılır (2. analiz #203)
    static func barTabs(raw: String, bar: String) -> [AppTab] {
        // Tümü her zaman çubukta. Özellikler ekranı kalktığı için (soru 124) süzgeç `isOn`: yalnız Vakitler açılmayı bekler;
        // önceden `features` kaydına bakılıyordu ve "Ekle"den eklenen Dünya saatleri çubukta görünmüyordu (25 Aralık 2026)
        _ = raw
        return [.clock] + parseBar(bar).filter(isOn) + [.tools]
    }

    /// Özellikler ekranı 25 Aralık 2026'da kalktı (patronun kararı, soru 124): Vakitler dışındaki özellikler hep açık;
    /// Vakitler ilk kurulumda ya da alt çubuktaki "Ekle" menüsünden açılır
    static func isOn(_ tab: AppTab) -> Bool {
        tab != .prayer || parse(UserDefaults.standard.string(forKey: key) ?? "").contains(tab)
    }

    /// Açık özellikleri yazar; yeni açılan özellik çubukta yer varsa kendiliğinden girer, kapanan çıkar
    static func save(_ set: Set<AppTab>) {
        let d = UserDefaults.standard
        let old = parse(d.string(forKey: key) ?? "")
        d.set(raw(set), forKey: key)
        // Yalnız Vakitler kapanabilir (öbürleri hep açık); Dünya'nın yeri korunur (28 Aralık 2026)
        var bar = parseBar(d.string(forKey: barKey) ?? "").filter { $0 != .prayer || set.contains(.prayer) }
        let room = barMax - barTools.count
        for t in barDefault where set.contains(t) && !old.contains(t) && !bar.contains(t) && bar.count < room { bar.append(t) }
        saveBar(bar)
    }

    static func set(_ tab: AppTab, on: Bool) {
        var s = parse(UserDefaults.standard.string(forKey: key) ?? "")
        if on { s.insert(tab) } else { s.remove(tab) }
        save(s)
    }

    /// Dünya çubukta sabit (28 Aralık 2026, patronun isteği): yoksa eklenir, çubuk doluysa sondaki çıkar
    static func pin(_ list: [AppTab]) -> [AppTab] {
        var l: [AppTab] = []
        for t in list where barOptions.contains(t) && !l.contains(t) { l.append(t) }
        l = Array(l.prefix(barMax))
        return l.contains(.world) ? l : Array(l.prefix(barMax - 1)) + [.world]
    }

    static func saveBar(_ list: [AppTab]) {
        UserDefaults.standard.set(pin(list).map(\.key).joined(separator: ","), forKey: barKey)
    }

    /// Sürükleyerek sıralama (28 Aralık 2026): `tab` bir yer sağa (+1) ya da sola (−1)
    static func moveBar(_ tab: AppTab, _ delta: Int) {
        var b = parseBar(UserDefaults.standard.string(forKey: barKey) ?? "")
        guard let i = b.firstIndex(of: tab), b.indices.contains(i + delta) else { return }
        b.swapAt(i, i + delta)
        saveBar(b)
    }

    /// Alt çubuğa eklenen araçlar (24 Aralık 2026, patronun isteği: "Ekle" menüsünden Uyku ve Tebrik/Kutlama kartları); çubukta
    /// özelliklerden sonra, "Ekle" ve Tümü'nden önce. Özelliklerle birlikte en çok `barMax`. Android ile aynı anahtar ve adlar.
    static let toolsKey = "features.barTools"
    /// 28 Aralık 2026 (patronun isteği): uyku ve tebrik kartları çubuktan kalktı; eski kayıt okunmaz
    static let toolOptions: [String] = []
    static var barTools: [String] { parseTools(UserDefaults.standard.string(forKey: toolsKey) ?? "") }
    static func parseTools(_ raw: String) -> [String] {
        var out: [String] = []
        for k in raw.split(separator: ",").map(String.init) where toolOptions.contains(k) && !out.contains(k) { out.append(k) }
        return Array(out.prefix(barMax))
    }
    /// Çubukta boş yer (varsa "Ekle" düğmesi görünür)
    static func barRoom(bar: String, tools: String) -> Int { max(0, barMax - parseBar(bar).count - parseTools(tools).count) }
    static func addBarTool(_ id: String) {
        var t = barTools
        guard toolOptions.contains(id), !t.contains(id), t.count + parseBar(UserDefaults.standard.string(forKey: barKey) ?? "").count < barMax else { return }
        t.append(id)
        UserDefaults.standard.set(t.joined(separator: ","), forKey: toolsKey)
    }
    static func removeBarTool(_ id: String) {
        UserDefaults.standard.set(barTools.filter { $0 != id }.joined(separator: ","), forKey: toolsKey)
    }
    static func toolRoute(_ id: String) -> ToolRoute {
        switch id {
        case "sleep": .sleep
        case "alarm": .alarm
        case "countdowns": .countdowns
        case "stopwatch": .stopwatch
        case "greetN": .greetN
        default: .greet
        }
    }
    /// Saat ekranındaki dört düğmenin açtığı araçlar (28 Aralık 2026, patronun isteği; Tümü'den çıktılar)
    static let clockTools = ["alarm", "countdowns", "stopwatch", "sleep"]
    static func toolTitle(_ id: String) -> String { id == "sleep" ? L("sleep.title") : id == "greetN" ? L("greet.titleN") : L("greet.title") }
    static func toolIcon(_ id: String) -> String { id == "sleep" ? "bed" : id == "greetN" ? "party" : "love_letter" }

    /// "Alt çubukta" işareti; çubuk doluysa false
    @discardableResult static func toggleBar(_ tab: AppTab) -> Bool {
        var bar = parseBar(UserDefaults.standard.string(forKey: barKey) ?? "")
        if tab == .world { return false }
        if let i = bar.firstIndex(of: tab) { bar.remove(at: i); saveBar(bar); return true }
        guard bar.count + barTools.count < barMax, barOptions.contains(tab), isOn(tab) else { return false }
        bar.append(tab)
        saveBar(bar)
        return true
    }

    /// Uygulama açılırken ilk iş (başka bir şey yazılmadan): uygulamanın kendi kayıtlarında anahtar varsa önceki
    /// sürüm kullanılmıştır. Sistemin uygulamaya özgü yazdığı anahtarlar (dil seçimi vb.) sayılmaz.
    static func migrate() {
        let defaults = UserDefaults.standard
        if defaults.object(forKey: key) == nil {
            let own = defaults.persistentDomain(forName: Bundle.main.bundleIdentifier ?? "") ?? [:]
            let system = ["Apple", "NS", "com.apple", "UI", "WebKit", "AK", "PK"]
            let existing = own.keys.contains { k in !system.contains { k.hasPrefix($0) } }
            defaults.set(existing ? raw(Set(optional)) : "", forKey: key)
            // Yeni kurulum: ilk açılışta kurulum sihirbazı (Onboarding; 2. analiz #4); sorular boş başlar
            if !existing {
                defaults.set(true, forKey: Onboarding.key); defaults.set(true, forKey: Onboarding.freshKey)
                // Yeni kurulumda "kıldım" işaretleri kapalı başlar (26 Aralık 2026; Android'le aynı)
                defaults.set(false, forKey: TrackX.inlineKey)
                // Yeni kurulumda her şey yeni: "Yeni kadranlar" kartı çıkmaz (sahibin bildirimi, 16 Kasım 2026)
                defaults.set(true, forKey: DialFace.seenKey)
            }
            // Yeni kurulumda "Gün ışığı" atmosferi (doğal tasarım madde 7; önceki kullanıcının seçimi korunur)
            if !existing, defaults.object(forKey: Atmosphere.key) == nil { defaults.set(Atmosphere.daylightID, forKey: Atmosphere.key) }
        }
        // Seçenek B göçü: çubuk kaydı yoksa açık özelliklerden varsayılan sırayla en çok 3
        if defaults.object(forKey: barKey) == nil {
            let on = parse(defaults.string(forKey: key) ?? "")
            defaults.set(barDefault.filter(on.contains).prefix(barMax).map(\.key).joined(separator: ","), forKey: barKey)
        }
        // Çubuk 4 yere çıkınca (25 Aralık 2026) Vakitler açıksa ve çubukta değilse bir kez eklenir
        if !defaults.bool(forKey: "features.bar.v2") {
            defaults.set(true, forKey: "features.bar.v2")
            var b = parseBar(defaults.string(forKey: barKey) ?? "")
            if isOn(.prayer), !b.contains(.prayer), b.count + barTools.count < barMax { b.append(.prayer); saveBar(b) }
        }
        // Dünya çubukta sabit, Mevsimler ve çubuktaki araçlar kalktı (28 Aralık 2026)
        saveBar(parseBar(defaults.string(forKey: barKey) ?? "").filter(isOn))
        defaults.removeObject(forKey: toolsKey)
        // Tanıtımın yeni sürümü (sorulu akış, 1.1) önceki kullanıcıya da bir kez açılır
        Onboarding.checkVersion()
    }
}

/// Ayarlar › Alt çubuk (25 Aralık 2026, patronun isteği: "ayarlardan bu butonu değiştirebileceğim yeri kolayca bulamadım"):
/// önizleme, çubuktakiler (sıra ve Kaldır), eklenebilecekler (alt çubuktaki "Ekle" menüsüyle aynı seçenekler)
struct FeaturesView: View {
    @AppStorage(Features.key) private var raw = ""
    @AppStorage(Features.barKey) private var bar = ""
    @AppStorage(Features.toolsKey) private var barTools = ""

    var body: some View {
        let list = Features.parseBar(bar)
        let tools = Features.parseTools(barTools)
        let room = Features.barRoom(bar: bar, tools: barTools)
        let tabChoices = [AppTab.weather, .calendar, .prayer].filter { !list.contains($0) }
        let toolChoices: [String] = []
        Form {
            Section {
                BarPreview()
                ForEach(list, id: \.self) { tab in barRow(tab, list) }
                ForEach(tools, id: \.self) { id in
                    HStack {
                        Label { Text(Features.toolTitle(id)) } icon: { DuoChip(name: Features.toolIcon(id), color: id == "sleep" ? Theme.dusk : Theme.terra) }
                        Spacer()
                        removeButton { Features.removeBarTool(id) }
                    }
                }
            } header: {
                Text(L("features.barTitle"))
            } footer: {
                Text(L("bar.hint"))
            }
            Section {
                ForEach(tabChoices, id: \.self) { tab in
                    addRow(title: tab == .world ? L("world.h1") : tab.title, icon: LineIconMap.tab(tab), color: LineIconMap.tabColor(tab), enabled: room > 0) {
                        if !Features.isOn(tab) { Features.set(tab, on: true) }
                        if !Features.parseBar(UserDefaults.standard.string(forKey: Features.barKey) ?? "").contains(tab) { Features.toggleBar(tab) }
                    }
                }
                ForEach(toolChoices, id: \.self) { id in
                    addRow(title: Features.toolTitle(id), icon: Features.toolIcon(id), color: id == "sleep" ? Theme.dusk : Theme.terra, enabled: room > 0) {
                        Features.addBarTool(id)
                    }
                }
            } header: {
                Text(L("bar.addTitle"))
            } footer: {
                if room == 0 { Text(L("features.barFull")).foregroundStyle(Theme.err) }
            }
        }
        .themedBackground()
        .tint(Theme.accent)
        .navigationTitle(L("features.barTitle"))
        .navigationBarTitleDisplayMode(.large)
    }

    private func removeButton(_ action: @escaping () -> Void) -> some View {
        Button(role: .destructive, action: action) { Image(systemName: "minus.circle.fill").font(.title3) }
            .buttonStyle(.borderless)
            .foregroundStyle(Theme.err)
            .accessibilityLabel(L("bar.remove"))
    }

    private func addRow(title: String, icon: String, color: Color, enabled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack {
                Label { Text(title).foregroundStyle(Theme.text) } icon: { DuoChip(name: icon, color: color) }
                Spacer()
                Image(systemName: "plus.circle.fill").font(.title3).foregroundStyle(enabled ? Theme.accent : Theme.muted)
            }
        }
        .disabled(!enabled)
        .accessibilityLabel(L("bar.addTitle") + ": " + title)
    }

    /// Çubuktaki sıra: yukarı/aşağı düğmeleri (Android ile aynı)
    private func barRow(_ tab: AppTab, _ list: [AppTab]) -> some View {
        let i = list.firstIndex(of: tab) ?? 0
        return HStack {
            Label { Text(tab.title) } icon: { DuoChip(name: LineIconMap.tab(tab), color: LineIconMap.tabColor(tab)) }
            Spacer()
            Button { move(list, i, -1) } label: { Image(systemName: "chevron.up") }
                .disabled(i == 0)
                .accessibilityLabel(L("features.moveUp"))
            Button { move(list, i, 1) } label: { Image(systemName: "chevron.down") }
                .disabled(i == list.count - 1)
                .accessibilityLabel(L("features.moveDown"))
            // Dünya çubuğa sabit (28 Aralık 2026)
            if tab != .world { removeButton { Features.toggleBar(tab) } }
        }
        .buttonStyle(.borderless)
    }

    private func move(_ list: [AppTab], _ i: Int, _ d: Int) {
        let j = i + d
        guard list.indices.contains(j) else { return }
        var m = list
        m.swapAt(i, j)
        Features.saveBar(m)
    }
}

/// Canlı alt çubuk önizlemesi (Özellikler ve ilk kurulum)
struct BarPreview: View {
    @AppStorage(Features.key) private var raw = ""
    @AppStorage(Features.barKey) private var bar = ""

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Features.barTabs(raw: raw, bar: bar), id: \.self) { tab in
                VStack(spacing: 3) {
                    DuoIcon(name: LineIconMap.tab(tab), size: 24, color: tab == .clock ? Theme.accent : Theme.muted)
                    Text(tab.barTitle).font(.system(size: 11)).lineLimit(1).minimumScaleFactor(0.7)
                }
                .foregroundStyle(tab == .clock ? Theme.accent : Theme.muted)
                .frame(maxWidth: .infinity)
            }
        }
        .padding(.vertical, 6)
        .accessibilityElement(children: .combine)
    }
}

/// Saat ekranındaki dişliden açılan sayfa (alt bar ve Araçlar'dan bağımsız)
enum SettingsSheet: String, Identifiable {
    case settings, features
    // Saat ekranının "Daha fazla" düğmesi (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md)
    case appearance, dials, homeItems, widgets
    var id: String { rawValue }

    @MainActor @ViewBuilder var view: some View {
        switch self {
        case .settings: SettingsView()
        case .features: FeaturesView()
        case .appearance: AppearanceView()
        case .dials: DialGalleryView()
        case .homeItems: HomeItemsView()
        case .widgets: WidgetGalleryView()
        }
    }
}
