import SwiftUI

/*
 * Kâbe ve tavaf (27 Aralık 2026; 28 Aralık 2026 gerçekçi çizim, patronun isteği): Vakitler'de geri sayımın altında.
 * Kodla çizilir. Doğu tarafından eğik kuşbakışı: önde Hacerü'l-Esved köşesi, solda kapı yüzü, sağda güneydoğu yüzü;
 * arkada Hicr-i İsmail, kapı yüzünün önünde Makam-ı İbrahim, çevrede revaklar ve kubbeler, en arkada yeni bina.
 * 1500 kişi Kâbe'yi solunda tutarak döner. Hesap Android'deki Tawaf.kt ile birebir; hareketi azalt açıkken durağan.
 */
enum TawafScene {
    static let tilt = 0.42, vert = 0.91, persp = 0.024
    static let kw = 1.17, kd = 1.02, kh = 2.62
    static let phi = 0.62
    static let count = 1500
    static let ra = 9.6, ah = 1.5, rb = 10.8, bh = 4.0

    struct Walker { let r: Double; let a0: Double; let w: Double; let kind: Int; let tone: Double }

    static let walkers: [Walker] = {
        var s: Int64 = 1234567
        func rnd() -> Double { s = (s &* 1103515245 &+ 12345) % 2147483648; return Double(s) / 2147483647.0 }
        return (0..<count).map { _ in
            let r = 1.75 + 7.4 * pow(rnd(), 1.9)
            let lap = 34.0 + 7.0 * r + 8.0 * rnd()
            let v = rnd()
            let k = v < 0.70 ? 0 : (v < 0.90 ? 1 : (v < 0.96 ? 2 : 3))
            return Walker(r: r, a0: rnd() * 2 * .pi, w: 2 * .pi / lap, kind: k, tone: rnd())
        }
    }()

    // Köşeler (x sağa, z kameradan uzağa): E Hacerü'l-Esved (yakın), N, W, S
    static let d1 = (-cos(phi) * 2 * kw, sin(phi) * 2 * kw)   // E -> N (kapı yüzü)
    static let d2 = (sin(phi) * 2 * kd, cos(phi) * 2 * kd)    // E -> S
    static let E = (-(d1.0 + d2.0) / 2, -(d1.1 + d2.1) / 2)
    static let N = (E.0 + d1.0, E.1 + d1.1)
    static let S = (E.0 + d2.0, E.1 + d2.1)
    static let W = (N.0 + d2.0, N.1 + d2.1)
    static let hijrAng = atan2(d1.1, d1.0)

    static func f(_ z: Double) -> Double { 1 - persp * z }

    /// Bu açıda yürüyenin gerçek yarıçapı (Hicr-i İsmail'in dışından)
    static func radius(_ r: Double, _ a: Double) -> Double {
        let da = atan2(sin(a - hijrAng), cos(a - hijrAng))
        let win = max(0, cos(da * 1.6))
        return r + max(0, 3.0 - r) * win
    }

    /// Kişi Kâbe'nin görünen yüzlerinin (N–E–S) önünde mi
    static func inFront(_ x: Double, _ z: Double) -> Bool {
        let ze: Double
        if x <= N.0 { ze = N.1 } else if x >= S.0 { ze = S.1 }
        else if x <= E.0 { ze = N.1 + (E.1 - N.1) * (x - N.0) / (E.0 - N.0) }
        else { ze = E.1 + (S.1 - E.1) * (x - E.0) / (S.0 - E.0) }
        return z < ze
    }
}

struct TawafView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.colorScheme) private var scheme
    @State private var start = Date()

    var body: some View {
        TimelineView(.animation(paused: reduceMotion)) { tl in
            let t = 5 + (reduceMotion ? 0 : tl.date.timeIntervalSince(start))
            Canvas { ctx, size in TawafDrawing(ctx: ctx, size: size, dark: scheme == .dark).draw(t) }
        }
        .frame(height: 200)
        .frame(maxWidth: .infinity)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .accessibilityElement()
        .accessibilityLabel(L("prayer.tawafAlt"))
    }
}

private struct TawafDrawing {
    var ctx: GraphicsContext
    let size: CGSize
    let dark: Bool
    var sc: Double { size.width / 15.5 }
    var cx: Double { size.width * 0.5 }
    var cy: Double { size.height * 0.72 }
    var u: Double { size.width / 390 }

    // Renkler (Android'deki TawafColors ile aynı)
    var sky: Color { Color(hex: dark ? 0x1A2233 : 0xCFDCEB) }
    var floorA: Color { Color(hex: dark ? 0xD9D6CF : 0xF7F5F0) }
    var floorB: Color { Color(hex: dark ? 0x9D9A93 : 0xDCD7CD) }
    var stone: UInt32 { dark ? 0xB59A72 : 0xDCCDB0 }
    var stoneDark: UInt32 { dark ? 0x5E4C35 : 0xA8967A }
    var arch: Color { Color(hex: dark ? 0x2B2418 : 0x7D6C55) }
    var dome: UInt32 { dark ? 0x6B7078 : 0x9AA0A8 }
    var bld: UInt32 { dark ? 0xC7B48F : 0xECE4D3 }
    var win: Color { Color(hex: dark ? 0xF3D9A0 : 0xB9AB92) }
    let clothes: [Color] = [Color(hex: 0xFBFAF6), Color(hex: 0x1D1D22), Color(hex: 0x8A8A92), Color(hex: 0xB8A07C)]
    var shadow: Color { dark ? Color.black.opacity(0.22) : Color(red: 60 / 255, green: 50 / 255, blue: 30 / 255).opacity(0.20) }
    var marble: Color { Color(hex: dark ? 0xB8B3A8 : 0xD9D3C6) }
    var marbleTop: Color { Color(hex: dark ? 0xE2DDD2 : 0xF6F3EC) }
    var base: Color { Color(hex: dark ? 0xA9A49A : 0xD8D2C6) }

    func p(_ x: Double, _ z: Double, _ y: Double = 0) -> CGPoint {
        let k = TawafScene.f(z)
        return CGPoint(x: cx + x * sc * k, y: cy - z * sc * TawafScene.tilt * k - y * sc * TawafScene.vert * k)
    }

    func poly(_ pts: [CGPoint], _ color: Color) {
        var path = Path()
        for (i, o) in pts.enumerated() { if i == 0 { path.move(to: o) } else { path.addLine(to: o) } }
        path.closeSubpath()
        ctx.fill(path, with: .color(color))
    }

    func oval(_ x: Double, _ y: Double, _ w: Double, _ h: Double, _ color: Color) {
        ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: w, height: h)), with: .color(color))
    }

    /// İki rengi karıştırır (0…1)
    func mix(_ a: UInt32, _ b: UInt32, _ t: Double) -> Color {
        func ch(_ v: UInt32, _ s: UInt32) -> Double { Double((v >> s) & 0xFF) / 255 }
        return Color(red: ch(a, 16) + (ch(b, 16) - ch(a, 16)) * t, green: ch(a, 8) + (ch(b, 8) - ch(a, 8)) * t,
                     blue: ch(a, 0) + (ch(b, 0) - ch(a, 0)) * t)
    }

    func draw(_ t: Double) {
        ctx.fill(Path(CGRect(origin: .zero, size: size)), with: .color(sky))
        ring(TawafScene.rb, TawafScene.bh, arcade: false)
        let top = p(0, TawafScene.rb).y
        ctx.fill(Path(CGRect(x: 0, y: top, width: size.width, height: size.height - top)),
                 with: .radialGradient(Gradient(colors: [floorA, floorB]), center: CGPoint(x: cx, y: cy), startRadius: 0, endRadius: size.width * 0.6))
        ring(TawafScene.ra, TawafScene.ah, arcade: true)
        struct Pp { let x: Double; let z: Double; let k: Int; let tone: Double }
        let people: [Pp] = TawafScene.walkers.map { wk in
            let a = wk.a0 + wk.w * t
            let r = TawafScene.radius(wk.r, a)
            return Pp(x: r * cos(a), z: r * sin(a), k: wk.kind, tone: wk.tone)
        }
        kaabaShadow()
        func person(_ q: Pp) {
            let k = TawafScene.f(q.z) * sc
            let o = p(q.x, q.z)
            let bw = 0.10 * k, bh = 0.27 * k * TawafScene.vert, hr = 0.042 * k
            oval(o.x + 0.10 * k - 0.09 * k, o.y + 0.01 * k - 0.03 * k, 0.18 * k, 0.06 * k, shadow)
            oval(o.x - bw / 2, o.y - bh, bw, bh, clothes[q.k])
            if q.k == 0 { oval(o.x + bw * 0.18 - bw / 4, o.y - bh / 2 - bh / 2.2, bw / 2, bh / 1.1, Color.black.opacity(0.10)) }
            let head = q.k == 1 ? clothes[1] : (q.tone < 0.5 ? Color(hex: 0xB88A66) : Color(hex: 0x8D6346))
            oval(o.x - hr, o.y - bh - hr * 0.6 - hr, hr * 2, hr * 2, head)
        }
        let front = people.filter { TawafScene.inFront($0.x, $0.z) }.sorted { $0.z > $1.z }
        let behind = people.filter { !TawafScene.inFront($0.x, $0.z) }.sorted { $0.z > $1.z }
        behind.forEach(person)
        hijr()
        maqam()
        kaaba()
        front.forEach(person)
    }

    func ring(_ r: Double, _ hgt: Double, arcade: Bool) {
        let n = arcade ? 64 : 40
        for i in 0..<n {
            let a0 = Double.pi * Double(i) / Double(n), a1 = Double.pi * Double(i + 1) / Double(n)
            let x0 = r * cos(a0), z0 = r * sin(a0), x1 = r * cos(a1), z1 = r * sin(a1)
            let b0 = p(x0, z0), b1 = p(x1, z1), t0 = p(x0, z0, hgt), t1 = p(x1, z1, hgt)
            let light = 0.5 + 0.5 * cos((a0 + a1) / 2 - 2.3)
            func q(_ uu: Double, _ v: Double) -> CGPoint {
                let x = b0.x + (b1.x - b0.x) * uu, y = b0.y + (b1.y - b0.y) * uu, yt = t0.y + (t1.y - t0.y) * uu
                return CGPoint(x: x, y: y + (yt - y) * v)
            }
            if arcade {
                poly([b0, b1, t1, t0], mix(stoneDark, stone, 0.55 + 0.45 * light))
                // Kemer açıklığı
                let l = q(0.18, 0), rr = q(0.82, 0), lt = q(0.18, 0.62), rt = q(0.82, 0.62), tp = q(0.5, 0.80)
                var path = Path()
                path.move(to: l); path.addLine(to: lt)
                path.addQuadCurve(to: tp, control: CGPoint(x: q(0.2, 0.8).x, y: tp.y))
                path.addQuadCurve(to: rt, control: CGPoint(x: q(0.8, 0.8).x, y: tp.y))
                path.addLine(to: rr); path.closeSubpath()
                ctx.fill(path, with: .color(arch))
                // Kurşun kubbe
                let dc = q(0.5, 1), dw = abs(b1.x - b0.x) * 0.42 + 0.8
                var d = Path()
                d.addArc(center: .zero, radius: 1, startAngle: .degrees(180), endAngle: .degrees(360), clockwise: false)
                d.closeSubpath()
                ctx.fill(d.applying(CGAffineTransform(a: dw, b: 0, c: 0, d: dw * 0.9, tx: dc.x, ty: dc.y)),
                         with: .color(mix(dome, 0xFFFFFF, 0.15 * light)))
            } else {
                poly([b0, b1, t1, t0], mix(stoneDark, bld, 0.6 + 0.4 * light))
                // Pencere sıraları
                for row in 0..<4 {
                    for uu in [0.25, 0.62] {
                        let o = q(uu, 0.2 + Double(row) * 0.2)
                        let ww = abs(b1.x - b0.x) * 0.2 + 0.5
                        ctx.fill(Path(CGRect(x: o.x - ww / 2, y: o.y - 2.2, width: ww, height: 2.4)), with: .color(win))
                    }
                }
            }
        }
    }

    func kaabaShadow() {
        let ox = 0.9, oz = 0.55
        let e = TawafScene.E, n = TawafScene.N, s = TawafScene.S, w = TawafScene.W
        poly([p(e.0, e.1), p(s.0, s.1), p(s.0 + ox, s.1 + oz), p(w.0 + ox, w.1 + oz), p(n.0 + ox, n.1 + oz), p(n.0, n.1)], shadow)
    }

    func face(_ a: (Double, Double), _ b: (Double, Double), _ u0: Double, _ u1: Double, _ v0: Double, _ v1: Double, _ color: Color) {
        func at(_ uu: Double, _ v: Double) -> CGPoint { p(a.0 + (b.0 - a.0) * uu, a.1 + (b.1 - a.1) * uu, v * TawafScene.kh) }
        poly([at(u0, v0), at(u1, v0), at(u1, v1), at(u0, v1)], color)
    }

    func kaaba() {
        let e = TawafScene.E, n = TawafScene.N, s = TawafScene.S, w = TawafScene.W
        // Kapı yüzü N->E (solda, ışıkta), güneydoğu yüzü E->S (sağda, gölgede)
        for (a, b, lit) in [(n, e, true), (e, s, false)] {
            face(a, b, 0, 1, 0, 1, Color(hex: lit ? 0x2B2B31 : 0x141418))
            // Örtünün (kisve) dokusu
            var v = 0.08
            while v < 0.62 { face(a, b, 0, 1, v, v + 0.008, Color.white.opacity(0.035)); v += 0.075 }
            // Şazervan (mermer kaide)
            face(a, b, -0.01, 1.01, -0.02, 0.035, base)
            // Kuşak (hizam) ve altındaki kandil işlemeleri
            let gold = Color(hex: lit ? 0xD4AB55 : 0xA8843C)
            face(a, b, 0, 1, 0.665, 0.72, gold)
            var uu = 0.1
            while uu < 0.95 { face(a, b, uu, uu + 0.07, 0.55, 0.635, gold.opacity(0.85)); uu += 0.2 }
        }
        // Kapı ve perdesi: Hacerü'l-Esved köşesine yakın
        face(n, e, 0.60, 0.84, 0.17, 0.48, Color(hex: 0xC79B45))
        face(n, e, 0.63, 0.81, 0.20, 0.44, Color(hex: 0xA57C32))
        // Hacerü'l-Esved: doğu köşesinde gümüş çerçeve
        let bs = p(e.0, e.1, 0.12 * TawafScene.kh)
        let k = 2.2 * u
        oval(bs.x - k, bs.y - k * 1.18, k * 2, k * 2.36, Color(hex: 0xC9C9CF))
        oval(bs.x - k / 2, bs.y - k * 0.64, k, k * 1.27, Color(hex: 0x222222))
        // Çatı
        poly([n, e, s, w].map { p($0.0, $0.1, TawafScene.kh) }, Color(hex: dark ? 0x3A3A42 : 0x3B3B42))
    }

    func hijr() {
        // Kuzeybatı yüzünün dışında yarım daire duvar (beyaz mermer, 1,3 m)
        let n = TawafScene.N, w = TawafScene.W, d1 = TawafScene.d1, d2 = TawafScene.d2
        let mid = ((n.0 + w.0) / 2, (n.1 + w.1) / 2)
        let ux = (d2.0 / (2 * TawafScene.kd), d2.1 / (2 * TawafScene.kd))
        let out = (d1.0 / (2 * TawafScene.kw), d1.1 / (2 * TawafScene.kw))
        var baseP: [CGPoint] = [], topP: [CGPoint] = []
        for i in 0...30 {
            let a = Double.pi * Double(i) / 30
            let x = mid.0 + ux.0 * cos(a) * 0.86 * TawafScene.kd + out.0 * sin(a) * 1.55
            let z = mid.1 + ux.1 * cos(a) * 0.86 * TawafScene.kd + out.1 * sin(a) * 1.55
            baseP.append(p(x, z)); topP.append(p(x, z, 0.27))
        }
        poly(baseP + topP.reversed(), marble)
        var path = Path()
        for (i, o) in topP.enumerated() { if i == 0 { path.move(to: o) } else { path.addLine(to: o) } }
        ctx.stroke(path, with: .color(marbleTop), lineWidth: 1.6 * u)
    }

    func maqam() {
        // Makam-ı İbrahim: kapı yüzünün önünde, altın kafes ve kubbe
        let n = TawafScene.N, e = TawafScene.E, d2 = TawafScene.d2
        let dx = n.0 + (e.0 - n.0) * 0.72, dz = n.1 + (e.1 - n.1) * 0.72
        let mx = dx - d2.0 / (2 * TawafScene.kd) * 2.3, mz = dz - d2.1 / (2 * TawafScene.kd) * 2.3
        let b = p(mx, mz), t = p(mx, mz, 0.5), k = TawafScene.f(mz) * sc
        oval(b.x + 3 * u - 0.22 * k, b.y + u - 0.08 * k, 0.44 * k, 0.16 * k, shadow)
        ctx.fill(Path(CGRect(x: b.x - 0.13 * k, y: t.y, width: 0.26 * k, height: b.y - t.y)), with: .color(Color(hex: 0xC9A24F)))
        ctx.fill(Path(CGRect(x: b.x - 0.08 * k, y: t.y + 2 * u, width: 0.16 * k, height: b.y - t.y - 4 * u)),
                 with: .color(Color(red: 230 / 255, green: 240 / 255, blue: 245 / 255).opacity(0.55)))
        var d = Path()
        d.addArc(center: .zero, radius: 1, startAngle: .degrees(180), endAngle: .degrees(360), clockwise: false)
        d.closeSubpath()
        ctx.fill(d.applying(CGAffineTransform(a: 0.15 * k, b: 0, c: 0, d: 0.14 * k, tx: t.x, ty: t.y)), with: .color(Color(hex: 0xD4AB55)))
    }
}
