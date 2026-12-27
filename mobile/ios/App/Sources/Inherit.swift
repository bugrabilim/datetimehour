import SwiftUI
import SaatCore

/// Miras hesaplayıcı (27 Aralık 2026, namaz rakip analizi A): vefat edenin cinsiyeti, eş, çocuklar, anne-baba ve öz
/// kardeşler; klasik farz paylar ve asabe (SaatCore Inheritance). Girdiler kaydedilmez, gönderilmez. Android'deki InheritScreen ile aynı.
struct InheritView: View {
    @State private var estate = ""
    @State private var male = true
    @State private var husband = false
    @State private var wives = 0
    @State private var sons = 0
    @State private var daughters = 0
    @State private var father = false
    @State private var mother = false
    @State private var brothers = 0
    @State private var sisters = 0

    private var amount: Double? {
        let t = estate.replacingOccurrences(of: " ", with: "")
        guard let last = t.lastIndex(where: { $0 == "," || $0 == "." }) else { return Double(t) }
        let whole = t[..<last].filter { $0 != "," && $0 != "." }
        return Double(whole + "." + t[t.index(after: last)...])
    }

    var body: some View {
        let input = Inheritance.Input(husband: !male && husband, wives: male ? wives : 0, sons: sons, daughters: daughters,
                                      father: father, mother: mother, brothers: brothers, sisters: sisters)
        let result = Inheritance.compute(input)
        Form {
            Section {
                Text(L("inherit.note")).font(.footnote).foregroundStyle(Theme.muted)
                TextField(L("inherit.estate"), text: $estate).keyboardType(.decimalPad)
            }
            Section(L("inherit.deceased")) {
                Picker(L("inherit.deceased"), selection: $male) {
                    Text(L("inherit.male")).tag(true)
                    Text(L("inherit.female")).tag(false)
                }
                .pickerStyle(.segmented)
                if male { Stepper(value: $wives, in: 0...4) { count(L("inherit.h.wives"), wives) } }
                else { Toggle(L("inherit.h.husband"), isOn: $husband).tint(Theme.accent) }
                Stepper(value: $sons, in: 0...20) { count(L("inherit.h.sons"), sons) }
                Stepper(value: $daughters, in: 0...20) { count(L("inherit.h.daughters"), daughters) }
                Toggle(L("inherit.h.father"), isOn: $father).tint(Theme.accent)
                Toggle(L("inherit.h.mother"), isOn: $mother).tint(Theme.accent)
                Stepper(value: $brothers, in: 0...20) { count(L("inherit.h.brothers"), brothers) }
                Stepper(value: $sisters, in: 0...20) { count(L("inherit.h.sisters"), sisters) }
            }
            Section(L("inherit.result")) {
                if result.shares.isEmpty { Text(L("inherit.empty")).foregroundStyle(Theme.muted) }
                ForEach(result.shares, id: \.heir.rawValue) { s in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(L("inherit.h.\(Self.key(s.heir))") + (s.count > 1 ? " (\(s.count))" : ""))
                            if let a = amount, s.count > 1, s.heir != .rest {
                                Text(T("inherit.perPerson", Self.money(a * s.share.value / Double(s.count)))).font(.caption).foregroundStyle(Theme.muted)
                            }
                        }
                        Spacer()
                        Text(s.share.description).font(.subheadline.monospacedDigit()).foregroundStyle(Theme.muted)
                            .environment(\.layoutDirection, .leftToRight)
                        Text(Self.pct(s.share.value)).font(.subheadline.monospacedDigit()).frame(minWidth: 56, alignment: .trailing)
                        if let a = amount { Text(Self.money(a * s.share.value)).font(.subheadline.weight(.semibold).monospacedDigit()) }
                    }
                }
                if result.awl { Text(L("inherit.awl")).font(.caption).foregroundStyle(Theme.muted) }
                if result.radd { Text(L("inherit.radd")).font(.caption).foregroundStyle(Theme.muted) }
                if result.siblingsBlocked { Text(L("inherit.blocked")).font(.caption).foregroundStyle(Theme.muted) }
            }
            Section { HowItWorks(sections: [(nil, L("inherit.how1")), (nil, L("inherit.how2")), (nil, L("inherit.how3"))]) }
        }
        .themedBackground()
        .navigationTitle(L("inherit.title"))
        .hiddenPageTitle()
    }

    private func count(_ title: String, _ n: Int) -> some View {
        HStack { Text(title); Spacer(); Text("\(n)").monospacedDigit().foregroundStyle(Theme.text) }
    }

    static func key(_ h: Inheritance.Heir) -> String {
        switch h {
        case .husband: "husband"; case .wives: "wives"; case .sons: "sons"; case .daughters: "daughters"; case .father: "father"
        case .mother: "mother"; case .brothers: "brothers"; case .sisters: "sisters"; case .rest: "rest"
        }
    }

    static func money(_ x: Double) -> String { Zakat.format(x) }

    /// Yüzde, bir ondalık; dilin yüzde yazımıyla
    static func pct(_ v: Double) -> String {
        let f = NumberFormatter()
        f.locale = AppLocale.numberLocale
        f.maximumFractionDigits = 1
        f.minimumFractionDigits = 0
        let n = f.string(from: NSNumber(value: v * 100)) ?? ""
        return Fmt.percent(0).replacingOccurrences(of: "0", with: n)
    }
}
