import SwiftUI
import AVFoundation

/// Elifba (27 Aralık 2026, namaz rakip analizi A): 28 harf, harfin dört biçimi (tek, başta, ortada, sonda), adı ve
/// telefonun Arapça sesiyle okunuşu; harekeler. Android'deki Elifba.kt ile aynı veri ve düzen.
enum Elifba {
    struct Letter: Identifiable {
        let ch: String, ar: String, latin: String, tr: String
        var joins = true
        var id: String { ch }
    }

    static let letters: [Letter] = [
        Letter(ch: "ا", ar: "أَلِف", latin: "Alif", tr: "Elif", joins: false), Letter(ch: "ب", ar: "بَاء", latin: "Ba", tr: "Be"),
        Letter(ch: "ت", ar: "تَاء", latin: "Ta", tr: "Te"), Letter(ch: "ث", ar: "ثَاء", latin: "Tha", tr: "Se"),
        Letter(ch: "ج", ar: "جِيم", latin: "Jim", tr: "Cim"), Letter(ch: "ح", ar: "حَاء", latin: "Ḥa", tr: "Ha"),
        Letter(ch: "خ", ar: "خَاء", latin: "Kha", tr: "Hı"), Letter(ch: "د", ar: "دَال", latin: "Dal", tr: "Dal", joins: false),
        Letter(ch: "ذ", ar: "ذَال", latin: "Dhal", tr: "Zel", joins: false), Letter(ch: "ر", ar: "رَاء", latin: "Ra", tr: "Ra", joins: false),
        Letter(ch: "ز", ar: "زَاي", latin: "Zay", tr: "Ze", joins: false), Letter(ch: "س", ar: "سِين", latin: "Sin", tr: "Sin"),
        Letter(ch: "ش", ar: "شِين", latin: "Shin", tr: "Şın"), Letter(ch: "ص", ar: "صَاد", latin: "Ṣad", tr: "Sad"),
        Letter(ch: "ض", ar: "ضَاد", latin: "Ḍad", tr: "Dad"), Letter(ch: "ط", ar: "طَاء", latin: "Ṭa", tr: "Tı"),
        Letter(ch: "ظ", ar: "ظَاء", latin: "Ẓa", tr: "Zı"), Letter(ch: "ع", ar: "عَيْن", latin: "ʿAyn", tr: "Ayn"),
        Letter(ch: "غ", ar: "غَيْن", latin: "Ghayn", tr: "Gayn"), Letter(ch: "ف", ar: "فَاء", latin: "Fa", tr: "Fe"),
        Letter(ch: "ق", ar: "قَاف", latin: "Qaf", tr: "Kaf"), Letter(ch: "ك", ar: "كَاف", latin: "Kaf", tr: "Kef"),
        Letter(ch: "ل", ar: "لَام", latin: "Lam", tr: "Lam"), Letter(ch: "م", ar: "مِيم", latin: "Mim", tr: "Mim"),
        Letter(ch: "ن", ar: "نُون", latin: "Nun", tr: "Nun"), Letter(ch: "و", ar: "وَاو", latin: "Waw", tr: "Vav", joins: false),
        Letter(ch: "ه", ar: "هَاء", latin: "Ha", tr: "He"), Letter(ch: "ي", ar: "يَاء", latin: "Ya", tr: "Ye"),
    ]

    static let harakat: [(String, String)] = [("بَ", "fatha"), ("بِ", "kasra"), ("بُ", "damma"), ("بْ", "sukun"), ("بّ", "shadda"), ("بً بٍ بٌ", "tanwin")]

    private static let zwj = "\u{200D}"

    /// Tek, başta, ortada, sonda; sonrakine bitişmeyen harfin başta ve ortada biçimi tek/sonda biçimiyle aynı
    static func forms(_ l: Letter) -> [String] {
        [l.ch, l.joins ? l.ch + zwj : l.ch, l.joins ? zwj + l.ch + zwj : zwj + l.ch, zwj + l.ch]
    }

    /// Türkçe ve Azericede Türkçe elifba adları, Arap harfli dillerde yalnız Arapça ad
    static func name(_ l: Letter) -> String? {
        switch AppLocale.code {
        case "tr", "az": l.tr
        case "ar", "ur", "fa": nil
        default: l.latin
        }
    }
}

struct ElifbaView: View {
    @State private var sel = 0
    private let synth = AVSpeechSynthesizer()

    private func say(_ text: String) {
        synth.stopSpeaking(at: .immediate)
        let u = AVSpeechUtterance(string: text)
        u.voice = DuaSpeaker.arabicVoice
        u.rate = AVSpeechUtteranceDefaultSpeechRate * 0.7
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio, options: [.duckOthers])
        synth.speak(u)
    }

    var body: some View {
        let l = Elifba.letters[sel]
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                VStack(alignment: .leading, spacing: 10) {
                    HStack(spacing: 16) {
                        Text(l.ch).font(AppFonts.arabic(72)).foregroundStyle(Theme.ink)
                        VStack(alignment: .leading) {
                            if let n = Elifba.name(l) { Text(n).font(AppFonts.page).foregroundStyle(Theme.text) }
                            Text(l.ar).font(AppFonts.arabic(22)).foregroundStyle(Theme.muted)
                        }
                        Spacer()
                        Button { say(l.ar) } label: { Image(systemName: "speaker.wave.2.fill").font(.title2) }
                            .tint(Theme.accent).accessibilityLabel(L("dua.listenAr"))
                            .disabled(DuaSpeaker.arabicVoice == nil)
                    }
                    HStack(spacing: 8) {
                        ForEach(Array(zip(Elifba.forms(l), ["elifba.isolated", "elifba.initial", "elifba.medial", "elifba.final"])), id: \.1) { f, k in
                            VStack(spacing: 2) {
                                Text(f).font(AppFonts.arabic(34)).foregroundStyle(Theme.ink)
                                Text(L(k)).font(.caption).foregroundStyle(Theme.muted).lineLimit(1)
                            }
                            .frame(maxWidth: .infinity).padding(.vertical, 8)
                            .background(Theme.surface2, in: RoundedRectangle(cornerRadius: 12))
                        }
                    }
                    if !l.joins { Text(L("elifba.noJoin")).font(.footnote).foregroundStyle(Theme.muted) }
                }
                .card()
                Text(L("elifba.note")).font(.footnote).foregroundStyle(Theme.muted)
                // Harf ızgarası: Arapça okuma sırasıyla sağdan sola
                VStack(spacing: 6) {
                    ForEach(0..<4, id: \.self) { r in
                        HStack(spacing: 6) {
                            ForEach((r * 7..<r * 7 + 7).reversed(), id: \.self) { i in
                                let on = i == sel
                                Button { sel = i; say(Elifba.letters[i].ar) } label: {
                                    Text(Elifba.letters[i].ch).font(AppFonts.arabic(28))
                                        .foregroundStyle(on ? Theme.onAccent : Theme.ink)
                                        .frame(maxWidth: .infinity, minHeight: 52)
                                        .background(on ? Theme.accent : Theme.surface2, in: RoundedRectangle(cornerRadius: 10))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .card()
                Text(L("elifba.harakat")).font(AppFonts.section).foregroundStyle(Theme.text)
                VStack(spacing: 4) {
                    ForEach(Elifba.harakat, id: \.1) { ex, key in
                        Button { say(String(ex.split(separator: " ").first ?? "")) } label: {
                            HStack {
                                Text(L("elifba.h.\(key)")).foregroundStyle(Theme.text)
                                Spacer()
                                Text(ex).font(AppFonts.arabic(30)).foregroundStyle(Theme.ink)
                            }
                            .padding(.vertical, 6)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .card()
            }
            .padding(.horizontal, 16).padding(.bottom, 16)
            .frame(maxWidth: 560).frame(maxWidth: .infinity)
        }
        .background(AppBackdrop().ignoresSafeArea())
        .navigationTitle(L("elifba.title"))
        .hiddenPageTitle()
    }
}
