import SwiftUI

/*
 * Ortak görünüm parçaları (2. analiz #96, #99; 3 Kasım 2026). Android'deki Components.kt ile aynı ölçüler.
 */

/// Boş durum (#96): 64 pt çizgi simge (ana renk %60), 17 pt başlık, soluk açıklama ve hap biçimli eylem düğmesi.
/// Başlık ya da eylem verilmezse o satır çizilmez.
struct EmptyState: View {
    let icon: String
    var title: String?
    var text: String?
    var action: String?
    var onAction: (() -> Void)?

    var body: some View {
        VStack(spacing: 8) {
            // Küçük resim (doğal tasarım madde 18): çakıl taşı zemin, çizgi simge, köşede küçük güneş
            ZStack {
                PebbleShape().fill(Theme.accentSoft).frame(width: 88, height: 88)
                Circle().fill(Theme.gold.opacity(0.55)).frame(width: 18, height: 18).offset(x: 40, y: -40)
                if let line = LineIconMap.of(icon) {
                    LineIcon(name: line, size: 48, c1: Theme.accent, c2: Theme.sage)
                } else {
                    Image(systemName: icon).font(.system(size: 40, weight: .light)).foregroundStyle(Theme.accent)
                }
            }
            .frame(width: 104, height: 104)
            .accessibilityHidden(true)
            if let title, !title.isEmpty {
                Text(title).font(AppFonts.cardTitle).foregroundStyle(Theme.text)
            }
            if let text, !text.isEmpty {
                Text(text).font(.subheadline).foregroundStyle(Theme.muted)
            }
            if let action, let onAction {
                Button(action: onAction) {
                    Text(action)
                        .font(.subheadline.weight(.medium))
                        .padding(.horizontal, 20)
                        .padding(.vertical, 10)
                        .background(Capsule().fill(Theme.accent))
                        .foregroundStyle(Theme.onAccent)
                }
                .buttonStyle(.plain)
                .padding(.top, 4)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 24)
        .padding(.vertical, 28)
    }
}

/// Liste satırlarındaki renkli simge kutusu (#99; iki tonlu simgeler 8 Kasım 2026, DUOTONE.md): daire (DuoChip), zemin
/// simge renginin açık tonu, içinde iki tonlu simge. Ad `line` ile açıkça verilir; verilmezse SF Symbol adından eşlenir
/// (LineIconMap.of), karşılığı yoksa SF Symbol çizilir. Ölçü: satır 32/19, kare 42/25.
struct IconBox: View {
    let icon: String
    var tint: Color = Theme.accent
    var line: String?
    var box: CGFloat = 32
    var glyph: CGFloat = 19
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        if let name = line ?? LineIconMap.of(icon) {
            DuoChip(name: name, color: tint, box: box, glyph: glyph)
        } else {
            Image(systemName: icon)
                .font(.system(size: glyph * 0.85, weight: .medium))
                .foregroundStyle(tint)
                .frame(width: box, height: box)
                .background {
                    ZStack {
                        Circle().fill(Theme.surface)
                        Circle().fill(tint.opacity(scheme == .dark ? 0.22 : 0.14))
                    }
                }
                .accessibilityHidden(true)
        }
    }
}

/// Çakıl taşı biçimi (doğal tasarım bölüm 3.3)
struct PebbleShape: Shape {
    func path(in r: CGRect) -> Path {
        let w = r.width
        return UnevenRoundedRectangle(topLeadingRadius: w * 0.44, bottomLeadingRadius: w * 0.48,
                                      bottomTrailingRadius: w * 0.46, topTrailingRadius: w * 0.5, style: .continuous).path(in: r)
    }
}

/// Simge kutulu satır etiketi: `Label` yerine (Form/List satırlarında aynı hizada). `duo:` ile iki tonlu simgenin adı ve
/// konu rengi açıkça verilir (DUOTONE.md); `icon:` SF Symbol adıdır (eşleme LineIconMap.of).
struct BoxLabel: View {
    let title: String
    let icon: String
    var tint: Color = Theme.accent
    var line: String?

    init(_ title: String, icon: String, tint: Color = Theme.accent) {
        self.title = title
        self.icon = icon
        self.tint = tint
        self.line = nil
    }

    init(_ title: String, duo: String, tint: Color) {
        self.title = title
        self.icon = "circle"
        self.tint = tint
        self.line = duo
    }

    var body: some View {
        Label { Text(title).foregroundStyle(Theme.text) } icon: { IconBox(icon: icon, tint: tint, line: line) }
    }
}

/// Araç ekranı kalıbı (2. analiz #200): altta başparmak bölgesinde tam genişlikte tek ana düğme (isteğe bağlı solda
/// ikincil, soluk düğme); ikincil işler sağ üstte "…" menüsünde (MoreMenu)
struct ToolPrimaryBar: View {
    let primary: String
    var secondary: String?
    var onSecondary: () -> Void = {}
    /// "Daha fazla" altta, ana düğmenin yanında (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md madde 5);
    /// ikincil düğme varsa yalnız simge
    var more: [MoreItem] = []
    let onPrimary: () -> Void
    @State private var moreOpen = false

    var body: some View {
        HStack(spacing: 10) {
            if !more.isEmpty {
                // Her sayfadaki gibi alttan açılan "Daha fazla" penceresi (1 Ocak 2027)
                Button { moreOpen = true } label: {
                    if secondary != nil {
                        Image(systemName: "square.grid.2x2.fill").foregroundStyle(Theme.accent)
                            .frame(width: 56, height: 52)
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Theme.accent, lineWidth: 1))
                            .accessibilityLabel(L("common.more"))
                    } else {
                        PageButtonLabel(title: L("common.more"), icon: "square.grid.2x2.fill")
                    }
                }
                .buttonStyle(.plain)
                .moreSheet(isPresented: $moreOpen) { ForEach(more) { MoreSheetRow(item: $0) } }
            }
            if let secondary {
                RoundButton(title: secondary, action: onSecondary)
            }
            RoundButton(title: primary, prominent: true, action: onPrimary)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(.bar)
    }
}

/// "…" menüsündeki bir iş
struct MoreItem: Identifiable {
    let id = UUID()
    let title: String
    let icon: String
    var destructive = false
    let action: @MainActor () -> Void
}

/// "…" menüsü: paylaş, dışa aktar, sıfırla, ayarlar gibi ikincil işler
struct MoreMenu: View {
    let items: [MoreItem]
    @State private var open = false

    var body: some View {
        // "⋯" yerine yazıyla "Daha fazla" (25 Aralık 2026); alttan açılan "Daha fazla" penceresi (1 Ocak 2027)
        Button(L("common.more")) { open = true }
            .moreSheet(isPresented: $open) { ForEach(items) { MoreSheetRow(item: $0) } }
    }
}

/// "Daha fazla" penceresi (1 Ocak 2027, patronun isteği: saat, vakitler, hava, takvim, alarm ve öbür sayfalarda hep aynı biçim):
/// alttan açılan pencere, başında "Daha fazla" başlığı, altında satırlar ya da anahtarlar. Saat ve Vakitler'de kareler (MoreTilesSheet).
/// Android'deki MoreSheet ile aynı.
struct MoreSheetTitle: View {
    var body: some View {
        HStack { Text(L("common.more")).font(AppFonts.section).foregroundStyle(Theme.text); Spacer() }
            .padding(.horizontal, 20).padding(.top, 24).padding(.bottom, 4)
    }
}

extension View {
    func moreSheet<C: View>(isPresented: Binding<Bool>, editing: Bool = false, @ViewBuilder content: @escaping () -> C) -> some View {
        sheet(isPresented: isPresented) {
            List { content() }
                .environment(\.editMode, .constant(editing ? .active : .inactive))
                .safeAreaInset(edge: .top, spacing: 0) { MoreSheetTitle().background(Theme.surface) }
                .scrollContentBackground(.hidden)
                .background(Theme.surface.ignoresSafeArea())
                .tint(Theme.accent)
                // En üste kadar açılır (1 Ocak 2027, patronun isteği)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
        }
    }
}

/// "Daha fazla" penceresindeki satır: dokununca pencere kapanır, sonra iş yapılır (iki pencere üst üste açılamaz)
struct MoreSheetRow: View {
    let item: MoreItem
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        Button(role: item.destructive ? .destructive : nil) {
            dismiss()
            let action = item.action
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { action() }
        } label: {
            if item.icon.isEmpty { Text(item.title) } else { Label(item.title, systemImage: item.icon) }
        }
        .foregroundStyle(item.destructive ? Theme.err : Theme.text)
    }
}

/// Hareket belirteçleri (doğal tasarım madde 12, 4 Kasım 2026): kısa 0,15, orta 0,25, uzun 0,4, sahne 1,2 sn; yumuşak eğri
/// (0.2, 0.8, 0.2, 1). Hareketi azalt açıksa yalnız soluklaşma kullanılır.
enum Motion {
    static let short = Animation.timingCurve(0.2, 0.8, 0.2, 1, duration: 0.15)
    static let medium = Animation.timingCurve(0.2, 0.8, 0.2, 1, duration: 0.25)
    static let long = Animation.timingCurve(0.2, 0.8, 0.2, 1, duration: 0.4)
}

/// Basınca hafif küçülme (0,97): kartlar ve kareler için
struct PressScaleStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.97 : 1)
            .opacity(configuration.isPressed && reduceMotion ? 0.8 : 1)
            .animation(Motion.short, value: configuration.isPressed)
    }
}

/// "Nasıl çalışır?" (doğal tasarım madde 13 ve ilke 4, 4 Kasım 2026): ekranda en çok iki satırlık not kalır; daha uzun
/// açıklamalar bu bağlantının açtığı alt sayfadadır. Bölüm başlığı (isteğe bağlı) ve metin. Android'deki HowItWorks ile aynı.
struct HowItWorks: View {
    let sections: [(String?, String)]
    @State private var open = false

    var body: some View {
        Button { open = true } label: {
            HStack(spacing: 6) {
                DuoIcon(name: "info", size: 18, color: Theme.accent)
                Text(L("common.how")).font(.subheadline.weight(.medium)).foregroundStyle(Theme.accent)
            }
            .padding(.vertical, 4)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(L("common.how"))
        .sheet(isPresented: $open) {
            HowItWorksSheet(sections: sections)
                .presentationDetents([.medium, .large])
        }
    }
}

/// "Nasıl çalışır?" alt sayfası: sola hizalı, okunaklı satır aralığı
struct HowItWorksSheet: View {
    let sections: [(String?, String)]
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(Array(sections.enumerated()), id: \.offset) { _, section in
                        if let title = section.0 {
                            Text(title).font(.headline).foregroundStyle(Theme.text).padding(.top, 8)
                        }
                        Text(section.1)
                            .font(.body)
                            .foregroundStyle(Theme.text)
                            .lineSpacing(4)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 24)
                .padding(.bottom, 32)
            }
            .background(Theme.surface)
            .navigationTitle(L("common.how"))
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button(L("common.done")) { dismiss() } }
            }
        }
    }
}

/// Sayfa sonundaki "Daha fazla" bölümünün satırı (25 Aralık 2026 sadeleştirmesi; Android MoreRow)
struct MoreLinkRow: View {
    let icon: String
    let title: String
    let action: @MainActor () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: icon).foregroundStyle(Theme.accent).frame(width: 28)
                Text(title).foregroundStyle(Theme.text)
                Spacer(minLength: 8)
                Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(Theme.muted)
            }
            .frame(minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}


// MARK: - Sayfanın altındaki düğmeler (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md madde 5)

/// Çerçeveli, yarım genişlikte düğme (Vakitler'deki gibi; 52 pt)
struct PageButton: View {
    let title: String
    var icon: String? = nil
    let action: @MainActor () -> Void

    var body: some View {
        Button(action: action) { PageButtonLabel(title: title, icon: icon) }
            .buttonStyle(.plain)
    }
}

struct PageButtonLabel: View {
    let title: String
    var icon: String? = nil
    @Environment(\.onScene) private var onScene

    var body: some View {
        let tint = onScene ? Color.white : Theme.accent
        HStack(spacing: 8) {
            if let icon { Image(systemName: icon) }
            // Büyük yazı tipinde iki satıra iner, düğme uzar (31 Aralık 2026)
            Text(title).font(.callout.weight(.semibold)).multilineTextAlignment(.center).lineLimit(2)
                .minimumScaleFactor(0.85).fixedSize(horizontal: false, vertical: true)
        }
        .padding(.horizontal, 8).padding(.vertical, 10)
        .foregroundStyle(tint)
        .frame(maxWidth: .infinity, minHeight: 52)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(tint, lineWidth: 1))
        .contentShape(Rectangle())
    }
}

/// "Daha fazla" düğmesi: dokununca seçenek listesi
/// "Daha fazla" penceresindeki kare (iki tonlu simge adı, başlık, eylem)
struct MoreTile {
    let icon: String
    let title: String
    let action: @MainActor () -> Void
}

/// "Daha fazla" düğmesi; dokununca kare düğmeli alt pencere açılır (28 Aralık 2026, patronun isteği: saat ekranı)
struct MoreTilesButton: View {
    let tiles: [MoreTile]
    var extra: AnyView? = nil
    @State private var open = false

    var body: some View {
        Button { open = true } label: { PageButtonLabel(title: L("common.more"), icon: "square.grid.2x2.fill") }
            .buttonStyle(.plain)
            .sheet(isPresented: $open) {
                MoreTilesSheet(tiles: tiles, extra: extra) { open = false }
                    .moreTilesDetents(count: tiles.count, extra: extra != nil)
            }
    }
}

/// Kareli "Daha fazla" penceresi içeriğin tamamını gösterecek yükseklikte açılır, ekrandan uzunsa en üste kadar
/// (1 Ocak 2027, patronun isteği: "yukarı kadar çıksın"). Büyük yazı tipinde kareler ve pencere de büyür.
struct MoreTilesDetents: ViewModifier {
    let count: Int
    var extra = false
    var top = false
    @ScaledMetric(relativeTo: .footnote) private var rowHeight: CGFloat = 102
    @ScaledMetric(relativeTo: .title3) private var headHeight: CGFloat = 110
    @ScaledMetric(relativeTo: .body) private var topHeight: CGFloat = 72
    @Environment(\.dynamicTypeSize) private var typeSize

    private var height: CGFloat {
        let cols: Int = typeSize >= .xxLarge ? 2 : 3
        let rows: CGFloat = CGFloat((count + cols - 1) / cols)
        let extraHeight: CGFloat = extra ? 64 : 0
        let topH: CGFloat = top ? topHeight : 0
        return headHeight + topH + rows * rowHeight + extraHeight
    }

    func body(content: Content) -> some View {
        content
            .presentationDetents([.height(height)])
            .presentationDragIndicator(.visible)
    }
}

extension View {
    func moreTilesDetents(count: Int, extra: Bool = false, top: Bool = false) -> some View {
        modifier(MoreTilesDetents(count: count, extra: extra, top: top))
    }
}

struct MoreTilesSheet: View {
    let tiles: [MoreTile]
    var extra: AnyView? = nil
    /// Karelerin üstünde tek satır (Vakitler'de Bildirimler; 1 Ocak 2027, patronun isteği)
    var top: MoreTile? = nil
    let close: () -> Void
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        // Yazı büyükse iki sütun: uzun kelimeler bölünmesin
        let cols: Int = typeSize >= .xxLarge ? 2 : 3
        ScrollView {
        VStack(alignment: .leading, spacing: 14) {
            Text(L("common.more")).font(AppFonts.section).foregroundStyle(Theme.text).padding(.leading, 4)
                .padding(.top, 8)
            if let top {
                Button {
                    close()
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { top.action() }
                } label: {
                    HStack(spacing: 12) {
                        DuoIcon(name: top.icon, size: 24, color: Theme.accent)
                        Text(top.title).foregroundStyle(Theme.text)
                        Spacer()
                        Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(Theme.muted)
                    }
                    .padding(.horizontal, 14)
                    .frame(maxWidth: .infinity, minHeight: 56)
                    .background(Theme.surface2, in: RoundedRectangle(cornerRadius: 16))
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: cols), spacing: 10) {
                ForEach(Array(tiles.enumerated()), id: \.offset) { _, t in
                    Button {
                        close()
                        // Pencere kapanınca açılsın (iki pencere üst üste açılamaz)
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { t.action() }
                    } label: {
                        // Kutunun içinde ayrıca daire yok (patron: "buton içinde buton olmasın")
                        VStack(spacing: 6) {
                            DuoIcon(name: t.icon, size: 26, color: Theme.accent)
                            // Uzun ad iki satıra iner, büyük yazı tipinde kare uzar
                            Text(t.title).font(.footnote).foregroundStyle(Theme.text)
                                .multilineTextAlignment(.center).lineLimit(3)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(.horizontal, 6).padding(.vertical, 12)
                        .frame(maxWidth: .infinity, minHeight: 88)
                        .background(Theme.surface2, in: RoundedRectangle(cornerRadius: 16))
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
            // Karelerin altında anahtar satırı (saat ekranında kilit ekranındaki hava)
            if let extra { extra }
        }
        .padding(16)
        .padding(.top, 8)
        }
        .background(Theme.surface.ignoresSafeArea())
    }
}

struct MoreButton: View {
    let items: [(String, () -> Void)]
    @State private var open = false

    var body: some View {
        Button { open = true } label: { PageButtonLabel(title: L("common.more"), icon: "square.grid.2x2.fill") }
            .buttonStyle(.plain)
            .moreSheet(isPresented: $open) {
                ForEach(Array(items.enumerated()), id: \.offset) { _, it in
                    MoreSheetRow(item: MoreItem(title: it.0, icon: "") { it.1() })
                }
            }
    }
}

extension View {
    /// Araç sayfasında başlık yok, yalnız geri düğmesi (27 Aralık 2026, docs/tasarim-ilkeleri-2026-12.md madde 1);
    /// ad geri düğmesi ve ekran okuyucu için durur
    func hiddenPageTitle() -> some View {
        self.navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .principal) { Color.clear.frame(width: 1, height: 1).accessibilityHidden(true) } }
    }
}

/// Hava ve Vakitler'in üst satırı (1 Ocak 2027, patronun isteği): solda konum, sağda konumla aynı boyda yazıyla
/// "Daha fazla"; ikisi de köşeden içeride (Android'de TopPlaceRow)
struct TopPlaceRow<Place: View>: View {
    var onMore: (() -> Void)?
    @ViewBuilder var place: () -> Place

    var body: some View {
        HStack {
            place()
            Spacer(minLength: 12)
            if let onMore {
                Button(action: onMore) {
                    Text(L("common.more")).font(.headline).foregroundStyle(Theme.accent).lineLimit(1)
                        .frame(minHeight: 44).padding(.horizontal, 4).contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 6)
    }
}
