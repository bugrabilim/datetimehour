import SwiftUI
import WebKit

/*
 Kâbe canlı (28 Kasım 2026, patronun isteği: "Kâbe'den canlı yayın, yük bizde olmasın, Cuma hutbeleri olsun"; sitedeki
 /kabe-canli/ sayfası ve Android KaabaScreen ile aynı). Suudi Yayın Kurumu'nun resmî KSA Qur'an TV kanalı YouTube'un
 gelişmiş gizlilik oynatıcısıyla (youtube-nocookie.com); oynatıcı ancak "Canlı yayını göster"e dokununca yüklenir
 (kaaba.ok, telefonda kalır), görüntü YouTube'dan doğrudan gelir. Cuma hutbesi: Diyanet'in kendi sayfası (metin kopyalanmaz).
 */
enum Kaaba {
    static let channel = "UCos52azQNBgW63_9uDJoPDA"
    static let youtube = URL(string: "https://www.youtube.com/channel/\(channel)/live")!
    static let mecca = TimeZone(identifier: "Asia/Riyadh") ?? .current
    private static let base = "https://dinhizmetleri.diyanet.gov.tr/kategoriler/yayinlarimiz/hutbeler/"
    /// Hutbe sayfaları: dil kodu, dilin kendi adı, adres (sitedeki KHUTBA ile aynı)
    static let khutba: [(id: String, name: String, url: URL)] = [
        ("tr", "Türkçe", URL(string: base + "t%C3%BCrk%C3%A7e")!),
        ("en", "English", URL(string: base + "english-(ingilizce)")!),
        ("ar", "العربية", URL(string: base + "%D8%B9%D8%B1%D8%A8%D9%8A-(arap%C3%A7a)")!),
    ]
    static let archive = URL(string: base + "hutbe-ar%C5%9Fivi")!
    /// Arayüz diline göre ilk hutbe sayfası: tr/az Türkçe, ar/ur/fa Arapça, öbürleri İngilizce
    static func mainKhutba(_ lang: String) -> Int { ["tr", "az"].contains(lang) ? 0 : ["ar", "ur", "fa"].contains(lang) ? 2 : 1 }

    /// Oynatıcı sayfası: YouTube gömmeleri yönlendiren (Referer) ister; sayfa sitenin adresiyle yüklenir
    static func html(_ lang: String) -> String {
        """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>html,body{margin:0;height:100%;background:#000}iframe{position:fixed;inset:0;width:100%;height:100%;border:0}</style></head>
        <body><iframe src="https://www.youtube-nocookie.com/embed/live_stream?channel=\(channel)&rel=0&playsinline=1&hl=\(lang)"
        allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen referrerpolicy="strict-origin-when-cross-origin"></iframe></body></html>
        """
    }
}

struct KaabaPlayer: UIViewRepresentable {
    let lang: String
    func makeUIView(context: Context) -> WKWebView {
        let c = WKWebViewConfiguration()
        c.allowsInlineMediaPlayback = true
        c.allowsPictureInPictureMediaPlayback = true
        c.websiteDataStore = .nonPersistent()
        let w = WKWebView(frame: .zero, configuration: c)
        w.isOpaque = false
        w.backgroundColor = .black
        w.scrollView.isScrollEnabled = false
        w.loadHTMLString(Kaaba.html(lang), baseURL: URL(string: "https://time.bumba.tr/"))
        return w
    }
    func updateUIView(_ view: WKWebView, context: Context) {}
}

struct KaabaView: View {
    @AppStorage("kaaba.ok") private var ok = false
    @Environment(\.openURL) private var openURL

    var body: some View {
        let lang = AppLocale.code
        let main = Kaaba.khutba[Kaaba.mainKhutba(lang)]
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                VStack(alignment: .leading, spacing: 10) {
                    SectionTitle(text: L("kaaba.liveHeading"))
                    ZStack {
                        RoundedRectangle(cornerRadius: 14).fill(ok ? Color.black : Theme.surface2)
                        if ok {
                            KaabaPlayer(lang: lang).clipShape(RoundedRectangle(cornerRadius: 14))
                        } else {
                            VStack(spacing: 10) {
                                Text(L("kaaba.blocked")).font(.footnote).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
                                Button(L("kaaba.show")) { ok = true }.buttonStyle(.borderedProminent)
                            }
                            .padding(16)
                        }
                    }
                    .aspectRatio(16 / 9, contentMode: .fit)
                    Text(L("kaaba.source")).font(.footnote).foregroundStyle(Theme.muted)
                    Button(L("kaaba.ytLink")) { openURL(Kaaba.youtube) }.font(.subheadline.weight(.medium))
                    Text(L("kaaba.offline")).font(.footnote).foregroundStyle(Theme.muted)
                }
                .card()
                TimelineView(.everyMinute) { ctx in
                    HStack {
                        Text(L("kaaba.meccaTime")).foregroundStyle(Theme.muted)
                        Spacer()
                        Text([Fmt.time(ctx.date, tz: Kaaba.mecca), Fmt.ampm(ctx.date, tz: Kaaba.mecca)].filter { !$0.isEmpty }.joined(separator: " "))
                            .font(.title2.weight(.semibold)).monospacedDigit().foregroundStyle(Theme.text)
                    }
                    .card()
                }
                VStack(alignment: .leading, spacing: 10) {
                    SectionTitle(text: L("kaaba.fridayHeading"))
                    Text(L("kaaba.khutbaText")).font(.subheadline).foregroundStyle(Theme.text)
                    Button("\(L("kaaba.khutbaLink")) (\(main.name))") { openURL(main.url) }
                        .buttonStyle(.borderedProminent)
                    HStack(spacing: 12) {
                        ForEach(Kaaba.khutba.filter { $0.id != main.id }, id: \.id) { k in
                            Button(k.name) { openURL(k.url) }.font(.subheadline)
                        }
                        Button(L("kaaba.khutbaArchive")) { openURL(Kaaba.archive) }.font(.subheadline)
                    }
                    Text(L("kaaba.meccaKhutba")).font(.footnote).foregroundStyle(Theme.muted)
                }
                .card()
            }
            .padding(16)
        }
        .themedBackground()
        .navigationTitle(L("kaaba.h1"))
        .navigationBarTitleDisplayMode(.large)
    }
}
