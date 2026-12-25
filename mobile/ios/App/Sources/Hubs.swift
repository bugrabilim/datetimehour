import SwiftUI

/// Birleşik sayfalar (25 Aralık 2026 sadeleştirmesi, patronun kararı; Android Hubs.kt ile aynı):
/// "Okumalar" = Dualar, Esmaü'l-Hüsna, Hadis; "Gruplar" = Gruplar ve (Vakitler gösteriliyorsa) Halkalar.
/// Üstte bölmeli seçici, altında seçili sayfa.
struct ReadingsView: View {
    @State private var tab: String

    init(start: String) { _tab = State(initialValue: ["duas", "esma", "hadith"].contains(start) ? start : "duas") }

    var body: some View {
        VStack(spacing: 0) {
            Picker("", selection: $tab) {
                Text(L("dua.title")).tag("duas")
                Text(L("esma.title")).tag("esma")
                Text(L("hadith.title")).tag("hadith")
            }
            .pickerStyle(.segmented)
            .padding(.horizontal, 16).padding(.vertical, 8)
            switch tab {
            case "esma": EsmaView()
            case "hadith": HadithView()
            default: DuasView()
            }
        }
        .themedBackground()
    }
}

struct GroupsHub: View {
    @State private var tab: String

    init(start: String) { _tab = State(initialValue: start == "circles" ? "circles" : "groups") }

    private var circlesShown: Bool { Onboarding.prayerShown }

    var body: some View {
        VStack(spacing: 0) {
            if circlesShown {
                Picker("", selection: $tab) {
                    Text(L("group.title")).tag("groups")
                    Text(L("circle.title")).tag("circles")
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16).padding(.vertical, 8)
            }
            if circlesShown && tab == "circles" { CirclesView() } else { GroupsView() }
        }
        .themedBackground()
    }
}
