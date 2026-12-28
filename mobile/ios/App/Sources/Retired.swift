import Foundation

/// Kaldırılan özelliklerin kalıntılarını temizler (28 Aralık 2026, patronun isteği: zamanlayıcı ve aralık antrenmanı,
/// güneş sayacı). Uygulama açılınca bir kez çalışır; Android `Retired` ile aynı.
enum Retired {
    @MainActor static func cleanup() {
        let d = UserDefaults.standard
        guard !d.bool(forKey: "retired.v1") else { return }
        for t in TimerItem.load() { if let id = UUID(uuidString: t.id) { AlarmCenter.cancel(id: id) } }
        TimerItem.save([])
        if let id = UUID(uuidString: d.string(forKey: "hiit.alarm") ?? "") { AlarmCenter.cancel(id: id) }
        for k in ["hiit.start", "hiit.paused", "hiit.alarm"] { d.removeObject(forKey: k) }
        d.set(false, forKey: "live.sun")
        d.set(true, forKey: "retired.v1")
    }
}
