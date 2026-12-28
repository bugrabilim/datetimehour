import Foundation

/// Miras paylaşımı (27 Aralık 2026, namaz rakip analizi A): klasik Sünni (Hanefî ile uyumlu) farz paylar ve asabe; yalnız eş,
/// oğul, kız, baba, anne, öz erkek ve kız kardeşler. Avl, red ve kimsenin almadığı kalan. Android'deki core/Inheritance.kt ile aynı.
public enum Inheritance {
    public struct Frac: Equatable, Comparable, CustomStringConvertible, Sendable {
        public let n: Int64, d: Int64
        public init(_ n: Int64, _ d: Int64) {
            let s: Int64 = d < 0 ? -1 : 1
            let g = max(Frac.gcd(abs(n), abs(d)), 1)
            self.n = s * n / g; self.d = s * d / g
        }
        private static func gcd(_ a: Int64, _ b: Int64) -> Int64 { b == 0 ? a : gcd(b, a % b) }
        public static let zero = Frac(0, 1), one = Frac(1, 1)
        public static func + (a: Frac, b: Frac) -> Frac { Frac(a.n * b.d + b.n * a.d, a.d * b.d) }
        public static func - (a: Frac, b: Frac) -> Frac { Frac(a.n * b.d - b.n * a.d, a.d * b.d) }
        public static func * (a: Frac, b: Frac) -> Frac { Frac(a.n * b.n, a.d * b.d) }
        public static func / (a: Frac, b: Frac) -> Frac { Frac(a.n * b.d, a.d * b.n) }
        public static func < (a: Frac, b: Frac) -> Bool { a.n * b.d < b.n * a.d }
        public var value: Double { Double(n) / Double(d) }
        public var description: String { "\(n)/\(d)" }
    }

    public enum Heir: Int, CaseIterable, Sendable { case husband, wives, sons, daughters, father, mother, brothers, sisters, rest }

    public struct Input: Sendable {
        public var husband = false, wives = 0, sons = 0, daughters = 0, father = false, mother = false, brothers = 0, sisters = 0
        public init(husband: Bool = false, wives: Int = 0, sons: Int = 0, daughters: Int = 0, father: Bool = false, mother: Bool = false, brothers: Int = 0, sisters: Int = 0) {
            self.husband = husband; self.wives = wives; self.sons = sons; self.daughters = daughters
            self.father = father; self.mother = mother; self.brothers = brothers; self.sisters = sisters
        }
    }

    public struct Share: Sendable { public let heir: Heir; public let count: Int; public let share: Frac }
    public struct Result: Sendable { public let shares: [Share]; public let awl: Bool; public let radd: Bool; public let siblingsBlocked: Bool }

    public static func compute(_ i: Input) -> Result {
        if !i.husband && i.wives + i.sons + i.daughters + i.brothers + i.sisters == 0 && !i.father && !i.mother {
            return Result(shares: [], awl: false, radd: false, siblingsBlocked: false)
        }
        let children = i.sons + i.daughters > 0
        let siblings = i.brothers + i.sisters
        let sibBlocked = siblings > 0 && (i.sons > 0 || i.father)
        var fard: [Heir: Frac] = [:]
        var spouse: Heir?
        if i.husband { fard[.husband] = children ? Frac(1, 4) : Frac(1, 2); spouse = .husband }
        else if i.wives > 0 { fard[.wives] = children ? Frac(1, 8) : Frac(1, 4); spouse = .wives }
        if i.father && children { fard[.father] = Frac(1, 6) }
        if i.mother {
            if children || siblings >= 2 { fard[.mother] = Frac(1, 6) }
            else if let sp = spouse, i.father { fard[.mother] = (Frac.one - fard[sp]!) * Frac(1, 3) } // Ömeriyyetân
            else { fard[.mother] = Frac(1, 3) }
        }
        if i.sons == 0 && i.daughters > 0 { fard[.daughters] = i.daughters == 1 ? Frac(1, 2) : Frac(2, 3) }
        let sistersWithDaughters = !sibBlocked && i.brothers == 0 && i.sisters > 0 && i.daughters > 0
        if !sibBlocked && i.brothers == 0 && i.sisters > 0 && i.daughters == 0 { fard[.sisters] = i.sisters == 1 ? Frac(1, 2) : Frac(2, 3) }

        var asaba: [(Heir, Int)] = []
        if i.sons > 0 { asaba = [(.sons, 2 * i.sons)] + (i.daughters > 0 ? [(.daughters, i.daughters)] : []) }
        else if i.father { asaba = [(.father, 1)] }
        else if i.brothers > 0 { asaba = [(.brothers, 2 * i.brothers)] + (i.sisters > 0 ? [(.sisters, i.sisters)] : []) }
        else if sistersWithDaughters { asaba = [(.sisters, 1)] }

        let total = fard.values.reduce(Frac.zero, +)
        var out = fard
        var awl = false, radd = false
        if Frac.one < total {
            awl = true
            for k in out.keys { out[k] = out[k]! / total }
        } else {
            let rest = Frac.one - total
            if Frac.zero < rest {
                if !asaba.isEmpty {
                    let parts = Int64(asaba.reduce(0) { $0 + $1.1 })
                    for (h, p) in asaba { out[h] = (out[h] ?? .zero) + rest * Frac(Int64(p), parts) }
                } else {
                    let others = fard.filter { $0.key != spouse }
                    let sum = others.values.reduce(Frac.zero, +)
                    if Frac.zero < sum {
                        radd = true
                        for (h, f) in others { out[h] = f + rest * (f / sum) }
                    } else { out[.rest] = rest }
                }
            }
        }
        func count(_ h: Heir) -> Int {
            switch h { case .wives: i.wives; case .sons: i.sons; case .daughters: i.daughters; case .brothers: i.brothers; case .sisters: i.sisters; default: 1 }
        }
        let shares = out.sorted { $0.key.rawValue < $1.key.rawValue }.map { Share(heir: $0.key, count: count($0.key), share: $0.value) }
        return Result(shares: shares, awl: awl, radd: radd, siblingsBlocked: sibBlocked)
    }
}
