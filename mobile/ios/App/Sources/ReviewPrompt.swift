import SwiftUI
import StoreKit

/// Uygulamanın ikinci açılışında App Store'un yıldız ve yorum penceresi (28 Aralık 2026, patronun isteği; Android'de
/// Google Play penceresi, `ReviewPrompt.kt`). Bir kez denenir (`review.asked`); pencereyi gösterip göstermemek Apple'ın
/// kararıdır (yılda en çok üç kez, TestFlight'ta görünmez). Kurulum sürerken sorulmaz; bildirim izni açıklaması
/// (`PrayerNotifier.askOnce`) önce beklendiği için üst üste binmez. CI ekran görüntülerinde kapalı (`-perm.gate.off`).
@MainActor
enum ReviewPrompt {
    private static var counted = false

    static func askOnce() async {
        let d = UserDefaults.standard
        if !counted {
            counted = true
            d.set(d.integer(forKey: "review.launches") + 1, forKey: "review.launches")
        }
        guard !d.bool(forKey: "review.asked"), !d.bool(forKey: "perm.gate.off"), !Onboarding.pending,
              d.integer(forKey: "review.launches") >= 2 else { return }
        try? await Task.sleep(for: .seconds(3))
        guard let scene = UIApplication.shared.connectedScenes
            .compactMap({ $0 as? UIWindowScene })
            .first(where: { $0.activationState == .foregroundActive }) else { return }
        d.set(true, forKey: "review.asked")
        AppStore.requestReview(in: scene)
    }
}
