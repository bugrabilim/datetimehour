import SwiftUI

/*
 * Kâbe ve tavaf eden insanlar (27 Aralık 2026, patronun isteği): Vakitler'de geri sayımın altında. Kodla çizilir.
 * Kuşbakışı eğik görünüm: kuzey uzakta, insanlar yukarıdan bakınca saatin tersine döner. Hesap Android'deki
 * Tawaf.kt ile birebir; hareketi azalt açıkken durağan.
 */
enum TawafScene {
    static let R = 10.0
    static let tilt = 0.36
    static let kw = 1.25, kd = 1.05, kh = 2.5
    static let rot = 0.35
    static let count = 140

    struct Walker { let r: Double; let a0: Double; let w: Double; let kind: Int; let wob: Double }

    static let walkers: [Walker] = {
        var s: Int64 = 1234567
        func rnd() -> Double { s = (s &* 1103515245 &+ 12345) & 0x7fffffff; return Double(s) / 2147483647.0 }
        return (0..<count).map { _ in
            let r = 2.9 + 6.4 * rnd().squareRoot()
            let lap = 55.0 + 4.0 * r + 10.0 * rnd()
            let v = rnd()
            let k = v < 0.62 ? 0 : (v < 0.82 ? 1 : (v < 0.92 ? 2 : 3))
            return Walker(r: r, a0: rnd() * 2 * .pi, w: 2 * .pi / lap, kind: k, wob: rnd() * 2 * .pi)
        }
    }()

    static func project(_ x: Double, _ z: Double, _ cx: Double, _ cy: Double, _ s: Double) -> CGPoint {
        CGPoint(x: cx + x * s, y: cy - z * s * tilt)
    }

    /// Kâbe'nin dört köşesi (yer düzleminde): (x, z)
    static var corners: [(Double, Double)] {
        let c = cos(rot), sn = sin(rot)
        return [(-kw, -kd), (kw, -kd), (kw, kd), (-kw, kd)].map { ($0.0 * c - $0.1 * sn, $0.0 * sn + $0.1 * c) }
    }
}

struct TawafView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.colorScheme) private var scheme
    @State private var start = Date()

    var body: some View {
        TimelineView(.animation(paused: reduceMotion)) { tl in
            let t = reduceMotion ? 0 : tl.date.timeIntervalSince(start)
            Canvas { ctx, size in draw(&ctx, size, t, scheme == .dark) }
        }
        .frame(height: 150)
        .frame(maxWidth: .infinity)
        .accessibilityElement()
        .accessibilityLabel(L("prayer.tawafAlt"))
    }

    private func draw(_ ctx: inout GraphicsContext, _ size: CGSize, _ t: Double, _ dark: Bool) {
        let w = size.width, h = size.height
        let a = min(w * 0.47, h * 0.44 / TawafScene.tilt)
        let s = a / TawafScene.R
        let cx = w / 2, cy = h * 0.56
        let tilt = TawafScene.tilt
        // Zemin: mermer avlu
        let outer = dark ? Color(hex: 0x2A2C37) : Color(hex: 0xE4DDCE)
        let inner = dark ? Color(hex: 0x383A47) : Color(hex: 0xF6F2EA)
        let floor = Path(ellipseIn: CGRect(x: cx - a, y: cy - a * tilt, width: a * 2, height: a * 2 * tilt))
        ctx.fill(floor, with: .radialGradient(Gradient(colors: [inner, outer]), center: CGPoint(x: cx, y: cy), startRadius: 0, endRadius: a * 1.05))
        let ring = dark ? Color.white.opacity(0.06) : Color.black.opacity(0.05)
        for rr in [4.0, 6.5, 9.0] {
            ctx.stroke(Path(ellipseIn: CGRect(x: cx - rr * s, y: cy - rr * s * tilt, width: rr * s * 2, height: rr * s * 2 * tilt)), with: .color(ring), lineWidth: 1)
        }
        struct P { let p: CGPoint; let z: Double; let k: Int; let step: Double }
        let people: [P] = TawafScene.walkers.map { wk in
            let ang = wk.a0 + wk.w * t
            let r = wk.r + 0.12 * sin(t * 0.5 + wk.wob)
            let z = r * sin(ang)
            return P(p: TawafScene.project(r * cos(ang), z, cx, cy, s), z: z, k: wk.kind, step: t * 3.2 + wk.wob)
        }
        let far = people.filter { $0.z > 0 }.sorted { $0.z > $1.z }
        let near = people.filter { $0.z <= 0 }.sorted { $0.z > $1.z }
        hijr(&ctx, cx, cy, s, dark)
        for p in far { person(&ctx, p.p, p.z, p.k, p.step, s) }
        kaaba(&ctx, cx, cy, s)
        for p in near { person(&ctx, p.p, p.z, p.k, p.step, s) }
    }

    private func hijr(_ ctx: inout GraphicsContext, _ cx: Double, _ cy: Double, _ s: Double, _ dark: Bool) {
        let c = cos(TawafScene.rot), sn = sin(TawafScene.rot)
        let zc = TawafScene.kd + 0.1
        var path = Path()
        for i in 0...24 {
            let ang = Double.pi * Double(i) / 24
            let x0 = 1.45 * cos(ang), z0 = zc + 1.3 * sin(ang)
            let pt = TawafScene.project(x0 * c - z0 * sn, x0 * sn + z0 * c, cx, cy, s)
            if i == 0 { path.move(to: pt) } else { path.addLine(to: pt) }
        }
        ctx.stroke(path, with: .color(dark ? Color(hex: 0xB9B4A8) : Color(hex: 0xD2CBBB)), lineWidth: 0.28 * s)
    }

    private func kaaba(_ ctx: inout GraphicsContext, _ cx: Double, _ cy: Double, _ s: Double) {
        let cs = TawafScene.corners
        let pts = cs.map { TawafScene.project($0.0, $0.1, cx, cy, s) }
        let hh = TawafScene.kh * s * 0.92
        let gold = Color(hex: 0xCBA24C)
        let tilt = TawafScene.tilt
        ctx.fill(Path(ellipseIn: CGRect(x: cx - 2.0 * s, y: cy - 1.4 * s * tilt, width: 4.0 * s, height: 3.4 * s * tilt)), with: .color(.black.opacity(0.18)))
        // Görünen yüzler: kameraya (güneye) bakanlar, uzaktan yakına
        let faces = (0..<4).compactMap { i -> (Int, Int, Double)? in
            let j = (i + 1) % 4
            let mz = (cs[i].1 + cs[j].1) / 2
            return mz >= 0 ? nil : (i, j, mz)
        }.sorted { $0.2 > $1.2 }
        for (i, j, _) in faces {
            let p1 = pts[i], p2 = pts[j]
            func at(_ u: Double, _ v: Double) -> CGPoint { CGPoint(x: p1.x + (p2.x - p1.x) * u, y: p1.y + (p2.y - p1.y) * u - hh * v) }
            func quad(_ a: CGPoint, _ b: CGPoint, _ c: CGPoint, _ d: CGPoint) -> Path {
                var p = Path(); p.move(to: a); p.addLine(to: b); p.addLine(to: c); p.addLine(to: d); p.closeSubpath(); return p
            }
            ctx.fill(quad(at(0, 0), at(1, 0), at(1, 1), at(0, 1)), with: .color(i == 0 ? Color(hex: 0x1F1F26) : Color(hex: 0x121217)))
            // Altın kuşak (hizam)
            ctx.fill(quad(at(0, 0.78), at(1, 0.78), at(1, 0.70), at(0, 0.70)), with: .color(gold))
            // Kapı: ön yüzde, sağa yakın, yerden yüksekte
            if i == 0 { ctx.fill(quad(at(0.58, 0.16), at(0.78, 0.16), at(0.78, 0.58), at(0.58, 0.58)), with: .color(gold)) }
        }
        var top = Path()
        for (k, p) in pts.enumerated() {
            let q = CGPoint(x: p.x, y: p.y - hh)
            if k == 0 { top.move(to: q) } else { top.addLine(to: q) }
        }
        top.closeSubpath()
        ctx.fill(top, with: .color(Color(hex: 0x2A2A33)))
    }

    private func person(_ ctx: inout GraphicsContext, _ p: CGPoint, _ z: Double, _ kind: Int, _ step: Double, _ s: Double) {
        let k = s * 0.115 * (0.85 - 0.3 * z / TawafScene.R)
        let bob = sin(step) * 0.25 * k
        let x = p.x, y = p.y
        let body: Color = [Color(hex: 0xFBFAF6), Color(hex: 0x2B2A30), Color(hex: 0x8A8A92), Color(hex: 0x7A5A43)][kind]
        ctx.fill(Path(ellipseIn: CGRect(x: x - 1.3 * k, y: y - 0.35 * k, width: 2.6 * k, height: 0.8 * k)), with: .color(.black.opacity(0.16)))
        let torso = Path(ellipseIn: CGRect(x: x - 1.05 * k, y: y - 3.4 * k + bob, width: 2.1 * k, height: 3.4 * k))
        ctx.fill(torso, with: .color(body))
        if kind == 0 { ctx.stroke(torso, with: .color(.black.opacity(0.14)), lineWidth: 0.35 * k) }
        let head = kind == 1 ? Color(hex: 0x2B2A30) : Color(hex: 0xB98A68)
        ctx.fill(Path(ellipseIn: CGRect(x: x - 0.85 * k, y: y - 4.1 * k + bob - 0.85 * k, width: 1.7 * k, height: 1.7 * k)), with: .color(head))
    }
}
