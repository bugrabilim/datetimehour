import Foundation

/// Ortak test verisi: mobile/shared/testdata (sitedeki JS hesaplarından üretilir: node mobile/shared/gen-vectors.mjs).
enum Vectors {
    static let directory: URL = {
        var url = URL(fileURLWithPath: #filePath) // …/mobile/ios/SaatCore/Tests/SaatCoreTests/Vectors.swift
        for _ in 0..<5 { url.deleteLastPathComponent() } // → …/mobile
        return url.appendingPathComponent("shared/testdata")
    }()

    static func load<T: Decodable>(_ name: String, as type: T.Type) throws -> T {
        let data = try Data(contentsOf: directory.appendingPathComponent(name))
        return try JSONDecoder().decode(T.self, from: data)
    }
}

struct PrayerVectors: Decodable {
    struct Case: Decodable {
        let id: String
        let y: Int, m: Int, d: Int
        let lat: Double, lon: Double, tz: Double
        let t: [Double?]
    }
    let keys: [String]
    let cases: [Case]
}

struct NatureVectors: Decodable {
    struct Season: Decodable { let y: Int; let march: Int64; let june: Int64; let sept: Int64; let dec: Int64 }
    struct Phase: Decodable { let k: Int; let new: Int64; let full: Int64 }
    struct MoonSample: Decodable {
        let ms: Int64
        let age: Double, frac: Double, illum: Double
        let idx: Int
        let nextNew: Int64, nextFull: Int64
    }
    struct MoonPos: Decodable { let ms: Double; let ra: Double; let dec: Double; let par: Double }
    struct MoonRise: Decodable { let lat: Double; let lon: Double; let start: Int64; let rise: Int64?; let set: Int64? }
    struct Crescent: Decodable { let conj: Int64; let lat: Double; let lon: Double; let sunset: Int64; let moonset: Int64?; let q: Double?; let cat: String }
    let seasons: [Season]
    let phases: [Phase]
    let moon: [MoonSample]
    let moonPos: [MoonPos]
    let moonRise: [MoonRise]
    let crescent: [Crescent]
}

struct MethodVectors: Decodable {
    struct Case: Decodable {
        let id: String
        let method: String
        let hanafi: Bool
        let y: Int, m: Int, d: Int
        let lat: Double, lon: Double, tz: Double
        let t: [Double?]
    }
    let cases: [Case]
}

struct QiblaVectors: Decodable {
    struct Case: Decodable {
        let id: String
        let lat: Double, lon: Double
        let bearing: Double, km: Double
        let tz: [Double]
        let time: [Double?]
    }
    let dates: [[Int]]
    let cases: [Case]
    let rashdul: [[Double]]
}

struct SunAltitudeVectors: Decodable {
    struct Case: Decodable {
        let id: String
        let y: Int, m: Int, d: Int
        let lat: Double, lon: Double, tz: Double
        let t: [Double?]
    }
    let altitudes: [Double]
    let cases: [Case]
}

/// Kemenag yuvarlaması, ek satırları ve bölgeye göre varsayılan yöntem (kemenag.json)
struct KemenagVectors: Decodable {
    struct Case: Decodable {
        let id: String
        let method: String
        let y: Int, m: Int, d: Int
        let lat: Double, lon: Double, tz: Double
        let min: [Int?]
    }
    struct Region: Decodable {
        let tz: String
        let lat: Double, lon: Double
        let lang: String
        let method: String
        let hanafi: Bool
    }
    struct DayParam: Decodable {
        let method: String
        let ramadan: Bool
        let user: [Double]
        let lat: Double, lon: Double, tz: Double
        let times: [Double]
    }
    let keys: [String]
    let cases: [Case]
    struct HighLat: Decodable {
        let method: String
        let rule: String
        let lat: Double, lon: Double, tz: Double
        let date: [Int]
        let times: [Double?]
    }
    let region: [Region]
    let dayParams: [DayParam]
    let highLat: [HighLat]
}

struct KaalVectors: Decodable {
    struct Case: Decodable {
        let id: String
        let y: Int, m: Int, d: Int
        let lat: Double, lon: Double, tz: Double
        let t: [Double]?
    }
    let cases: [Case]
}
