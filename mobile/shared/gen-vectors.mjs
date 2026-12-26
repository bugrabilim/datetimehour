/* Mobil uygulamalar için ortak test verisi ("altın vektörler").
   Sitedeki hesap kodu doğrulanmış kaynaktır: src/js/prayer-calc.js (Diyanet ile ±1 dk) ve src/js/nature-calc.js (Meeus).
   Swift (mobile/ios/SaatCore) ve Kotlin (mobile/android/core) sürümleri buradaki sonuçları birebir vermelidir.
   Kullanım: node mobile/shared/gen-vectors.mjs          → testdata/*.json dosyalarını yazar
             node mobile/shared/gen-vectors.mjs --check  → dosyalar güncel değilse hata verir (CI) */
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, "../..");
const OUT = path.join(HERE, "testdata");

function load(rel) {
  const m = { exports: {} };
  new Function("module", "window", fs.readFileSync(path.join(ROOT, rel), "utf8"))(m, undefined);
  return m.exports;
}
const P = load("src/js/prayer-calc.js");
const N = load("src/js/nature-calc.js");
const K = load("src/js/sky-calc.js");
const provinces = JSON.parse(fs.readFileSync(path.join(ROOT, "src/data/provinces.json"), "utf8"));
const cities = JSON.parse(fs.readFileSync(path.join(ROOT, "src/data/cities.json"), "utf8"));

/* Bir saat diliminin o gün öğlen UTC'ye göre farkı (saat) */
function tzOffset(tz, y, m, d) {
  const s = new Intl.DateTimeFormat("en-US", { timeZone: tz, timeZoneName: "longOffset" })
    .formatToParts(new Date(Date.UTC(y, m - 1, d, 12)))
    .find((p) => p.type === "timeZoneName").value; // "GMT+03:00" ya da "GMT"
  const mm = s.match(/([+-])(\d\d):(\d\d)/);
  return mm ? (mm[1] === "-" ? -1 : 1) * (+mm[2] + +mm[3] / 60) : 0;
}
const num = (x) => (Number.isFinite(x) ? x : null); // NaN JSON'da yok: null

/* Namaz vakitleri: 81 il + 31 dünya şehri, 2026'nın her ayının 15'i; kutup bölgesi için ek yerler */
const KEYS = ["fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"];
const places = [
  ...provinces.map((p) => ({ id: p.slug, lat: p.lat, lon: p.lon, tz: "Europe/Istanbul" })),
  ...cities.filter((c) => c.tz !== "Europe/Istanbul").map((c) => ({ id: c.key, lat: c.lat, lon: c.lon, tz: c.tz })),
  { id: "reykjavik", lat: 64.1, lon: -21.9, tz: "Atlantic/Reykjavik" }, // imsak/yatsı açısı oluşmaz: yedide bir kuralı
  { id: "tromso", lat: 69.65, lon: 18.96, tz: "Europe/Oslo" }, // gece yarısı güneşi / kutup gecesi: vakit yok
];
const dates = Array.from({ length: 12 }, (_, i) => [2026, i + 1, 15]);
dates.push([2026, 6, 21], [2026, 12, 21], [2027, 3, 20]);
const prayerCases = [];
for (const pl of places) {
  for (const [y, m, d] of dates) {
    const tz = tzOffset(pl.tz, y, m, d);
    const r = P.times(y, m, d, pl.lat, pl.lon, tz);
    prayerCases.push({ id: pl.id, y, m, d, lat: pl.lat, lon: pl.lon, tz, t: KEYS.map((k) => num(r[k])) });
  }
}

/* Hesap yöntemleri ve Hanefî ikindisi (30 Ekim 2026): birkaç yer, dört tarih, her yöntem iki ikindi seçeneğiyle */
const methodCases = [];
for (const pl of places.filter((p) => ["istanbul", "erzurum", "london", "new-york", "tokyo", "reykjavik", "tromso"].includes(p.id))) {
  for (const [y, m, d] of [[2026, 3, 20], [2026, 6, 21], [2026, 10, 30], [2026, 12, 21]]) {
    const tz = tzOffset(pl.tz, y, m, d);
    for (const id of P.METHOD_IDS) for (const hanafi of [false, true]) {
      const r = P.times(y, m, d, pl.lat, pl.lon, tz, P.methodParams(id, hanafi));
      methodCases.push({ id: pl.id, method: id, hanafi, y, m, d, lat: pl.lat, lon: pl.lon, tz, t: KEYS.map((k) => num(r[k])) });
    }
  }
}

/* Kemenag yuvarlaması ve ek satırları (10 Kasım 2026): dakika olarak imsak uyarısı, sabah, güneş, duha, öğle, ikindi,
   akşam, yatsı; bölgeye göre varsayılan yöntem */
const KEM_KEYS = ["imsak", "fajr", "sunrise", "duha", "dhuhr", "asr", "maghrib", "isha"];
const kemenagCases = [];
for (const pl of [{ id: "jakarta", lat: -6.17, lon: 106.83, tz: 7 }, { id: "makassar", lat: -5.14, lon: 119.42, tz: 8 }, { id: "jayapura", lat: -2.53, lon: 140.72, tz: 9 }, { id: "medan", lat: 3.59, lon: 98.67, tz: 7 }, { id: "istanbul", lat: 41.01, lon: 28.98, tz: 3 }]) {
  for (const [y, m, d] of [[2026, 3, 20], [2026, 6, 21], [2026, 11, 10], [2026, 12, 21], [2027, 2, 8]]) {
    for (const id of ["kemenag", "diyanet", "karachi"]) {
      const Pm = P.methodParams(id, false), r = P.times(y, m, d, pl.lat, pl.lon, pl.tz, Pm), mn = {};
      for (const k of KEYS) mn[k] = P.toMin(r[k], Pm, k);
      Object.assign(mn, P.methodRows(y, m, d, pl.lat, pl.lon, pl.tz, Pm, mn.fajr) || { imsak: null, duha: null });
      kemenagCases.push({ id: pl.id, method: id, y, m, d, lat: pl.lat, lon: pl.lon, tz: pl.tz, min: KEM_KEYS.map((k) => mn[k]) });
    }
  }
}
const regionCases = [["Asia/Jakarta", -6.17, 106.83], ["Asia/Makassar", -5.14, 119.42], ["Asia/Jayapura", -2.53, 140.72], ["Asia/Pontianak", -0.03, 109.33],
  ["Asia/Kuala_Lumpur", 3.14, 101.69], ["Asia/Singapore", 1.29, 103.85], ["Asia/Brunei", 4.89, 114.94], ["Asia/Karachi", 24.86, 67.0],
  ["Asia/Kolkata", 28.61, 77.21], ["Asia/Calcutta", 9.93, 76.27], ["Asia/Kolkata", 10.57, 72.64], ["Asia/Kolkata", 8.08, 77.55], ["Asia/Dhaka", 23.81, 90.41],
  ["Asia/Kabul", 34.53, 69.17], ["Europe/Istanbul", 41.01, 28.98], ["Europe/Berlin", 52.52, 13.4], ["Europe/Berlin", 52.52, 13.4, "tr"],
  ["Europe/Berlin", 52.52, 13.4, "az"], ["America/New_York", 40.71, -74.0], ["America/Toronto", 43.65, -79.38, "tr"], ["Europe/London", 51.51, -0.13],
  ["Asia/Riyadh", 24.71, 46.68], ["Asia/Aden", 12.79, 45.03], ["Asia/Dubai", 25.2, 55.27], ["Asia/Kuwait", 29.38, 47.99], ["Asia/Qatar", 25.29, 51.53],
  ["Africa/Cairo", 30.04, 31.24], ["Asia/Amman", 31.95, 35.93], ["Asia/Tehran", 35.69, 51.39], ["Africa/Casablanca", 33.57, -7.59],
  ["Europe/Moscow", 55.76, 37.62], ["Asia/Baku", 40.41, 49.87, "en"], ["Asia/Tashkent", 41.3, 69.24], ["Asia/Famagusta", 35.12, 33.94],
  ["Europe/Paris", 48.86, 2.35, "fr"], ["Africa/Lagos", 6.52, 3.38]]
  .map(([tz, lat, lon, lang]) => { const d = P.defaultMethod(tz, lat, lon, lang || ""); return { tz, lat, lon, lang: lang || "", method: d.m, hanafi: !!d.h }; });
/* Ümmü'l-Kura Ramazan yatsısı ve kullanıcı düzeltmesi (P.dayParams): Mekke ve İstanbul, ham saatler */
const dayParamCases = [
  { method: "makkah", ramadan: true, user: [0, 0, 0, 0, 0, 0], lat: 21.42, lon: 39.83, tz: 3 },
  { method: "makkah", ramadan: false, user: [0, 0, 0, 0, 0, 0], lat: 21.42, lon: 39.83, tz: 3 },
  { method: "diyanet", ramadan: true, user: [-5, 0, 1, 0, 3, 2], lat: 41.01, lon: 28.98, tz: 3 },
  { method: "kemenag", ramadan: true, user: [2, -1, 0, 0, -2, 0], lat: -6.17, lon: 106.83, tz: 7 },
].map((c) => {
  const keys = ["fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"], u = {};
  keys.forEach((k, i) => { u[k] = c.user[i]; });
  const r = P.times(2027, 2, 20, c.lat, c.lon, c.tz, P.dayParams(P.methodParams(c.method, false), c.ramadan, u));
  return { ...c, times: keys.map((k) => num(r[k])) };
});

/* Yüksek enlem kuralı (P.dayParams highLat): Oslo, Reykjavik ve Londra, Haziran ve Aralık, ham saatler */
const highLatCases = [];
for (const [lat, lon, tz, m] of [[59.91, 10.75, 2, "mwl"], [64.15, -21.94, 0, "isna"], [51.51, -0.13, 1, "makkah"], [59.91, 10.75, 1, "diyanet"]]) {
  for (const [y, mo, d] of [[2027, 6, 21], [2027, 12, 21], [2027, 3, 20]]) {
    for (const rule of ["", "seventh", "midnight", "angle"]) {
      const r = P.times(y, mo, d, lat, lon, tz, P.dayParams(P.methodParams(m, false), false, null, rule));
      highLatCases.push({ method: m, rule, lat, lon, tz, date: [y, mo, d], times: KEYS.map((k) => num(r[k])) });
    }
  }
}

/* Kıble: yön (derece) ve uzaklık (km) her yer için; kıble saati (yerel ondalık saat) dört tarihte */
const qiblaCases = [];
for (const pl of places) {
  const q = P.qibla(pl.lat, pl.lon);
  const qt = [[2026, 3, 20], [2026, 6, 21], [2026, 10, 30], [2026, 12, 21]].map(([y, m, d]) => num(P.qiblaTime(y, m, d, pl.lat, pl.lon, tzOffset(pl.tz, y, m, d))));
  qiblaCases.push({ id: pl.id, lat: pl.lat, lon: pl.lon, bearing: q.bearing, km: q.km, tz: [[2026, 3, 20], [2026, 6, 21], [2026, 10, 30], [2026, 12, 21]].map(([y, m, d]) => tzOffset(pl.tz, y, m, d)), time: qt });
}

/* Güneş yükseklik anları (altın ve mavi saat, 30 Ekim 2026): +6°, −4°, −6° için sabah ve akşam, dört tarihte */
const LIGHT_DATES = [[2026, 3, 20], [2026, 6, 21], [2026, 10, 30], [2026, 12, 21]];
const lightCases = [];
for (const pl of places) {
  for (const [y, m, d] of LIGHT_DATES) {
    const tz = tzOffset(pl.tz, y, m, d);
    const t = [6, -4, -6].flatMap((alt) => { const r = P.sunAltTimes(y, m, d, pl.lat, pl.lon, tz, alt); return [num(r.rise), num(r.set)]; });
    lightCases.push({ id: pl.id, y, m, d, lat: pl.lat, lon: pl.lon, tz, t });
  }
}

/* Geleneksel Hint zaman dilimleri (10 Kasım 2026, hinduKaal): gün doğumu, batımı ve beş dilim, dört tarih + 8 Kasım 2026 */
const kaalCases = [];
for (const pl of places) {
  for (const [y, m, d] of [...LIGHT_DATES, [2026, 11, 8]]) {
    const tz = tzOffset(pl.tz, y, m, d);
    const k = P.hinduKaal(y, m, d, pl.lat, pl.lon, tz);
    kaalCases.push({ id: pl.id, y, m, d, lat: pl.lat, lon: pl.lon, tz, t: k && [k.sunrise, k.sunset, ...k.rahu, ...k.yamaganda, ...k.gulika, ...k.abhijit, ...k.brahma] });
  }
}

/* Doğa: 2000–2050 mevsim anları, 2020–2035 yeni ay/dolunay anları, 2026–2028 Ay durumu örnekleri */
const DAY = 86400000;
const kFor = (ms) => Math.floor((ms / DAY + 2440587.5 - 2451550.09766) / 29.530588861);
const seasons = [];
for (let y = 2000; y <= 2050; y++) seasons.push({ y, ...N.seasons(y) });
const phases = [];
for (let k = kFor(Date.UTC(2020, 0, 1)); k <= kFor(Date.UTC(2035, 11, 31)); k++) phases.push({ k, new: N.phaseMs(k, false), full: N.phaseMs(k, true) });
const moon = [];
for (let ms = Date.UTC(2026, 0, 1); ms < Date.UTC(2029, 0, 1); ms += Math.round(7.3 * DAY)) {
  const r = N.moon(ms);
  moon.push({ ms, age: r.age, frac: r.frac, illum: r.illum, idx: r.idx, nextNew: r.nextNew, nextFull: r.nextFull });
}
// Ay'ın konumu ve doğuş/batışı (yerel gece yarısından 24 saat): kuzey/güney, yüksek enlem (doğmayan/batmayan günler)
const moonPos = [];
for (let ms = Date.UTC(2026, 0, 1, 3); ms < Date.UTC(2028, 0, 1); ms += Math.round(11.7 * DAY)) {
  const p = N.moonPos(ms);
  moonPos.push({ ms, ra: p.ra, dec: p.dec, par: p.par });
}
const moonRise = [];
for (const [lat, lon, tz] of [[41.01, 28.98, 3], [39.93, 32.86, 3], [51.51, -0.13, 0], [-33.87, 151.21, 11], [64.15, -21.94, 0], [69.65, 18.96, 1], [24.71, 46.68, 3]]) {
  for (let d = Date.UTC(2026, 9, 30); d < Date.UTC(2027, 9, 30); d += 23 * DAY) {
    const start = d - tz * 3600000;
    const r = N.moonRiseSet(start, lat, lon);
    moonRise.push({ lat, lon, start, rise: r.rise, set: r.set });
  }
}

// Hilal görünürlüğü (Yallop): 2026–2027 kavuşumları, üç akşam, beş yer
const crescent = [];
for (let k = kFor(Date.UTC(2026, 0, 1)) + 1; k <= kFor(Date.UTC(2027, 11, 1)); k += 3) {
  const conj = N.phaseMs(k, false);
  for (const [lat, lon] of [[41.01, 28.98], [21.42, 39.83], [-33.87, 151.21], [34.05, -118.24], [64.15, -21.94]]) {
    for (const e of N.crescent(conj, lat, lon, 3)) crescent.push({ conj, lat, lon, sunset: e.sunset, moonset: e.moonset, q: num(e.q), cat: e.cat });
  }
}

// Gezegenler ve tutulma ayrıntısı (2. analiz #157, #159)
const planets = [];
for (let ms = Date.UTC(2026, 0, 1, 5); ms < Date.UTC(2031, 0, 1); ms += Math.round(37.3 * DAY)) {
  for (const name of K.PLANETS) { const p = K.planet(name, ms); planets.push({ ms, name, ra: p.ra, dec: p.dec, dist: p.dist, elong: p.elong, mag: p.mag }); }
}
const ECL = JSON.parse(fs.readFileSync(path.join(ROOT, "src/data/eclipses.json"), "utf8"));
const ut = (td) => Date.parse(td) - 69000;
const lunar = ECL.lunar.map((e) => { const c = N.lunarContacts(ut(e.td)); return { ut: ut(e.td), p1: c.p1, u1: c.u1, u2: c.u2, max: c.max, u3: c.u3, u4: c.u4, p4: c.p4, umag: c.umag, pmag: c.pmag }; });
const solar = [];
for (const e of ECL.solar) for (const [lat, lon] of [[41.01, 28.98], [25.69, 32.64], [-33.87, 151.21], [40.42, -3.7]]) {
  const r = N.solarLocal(ut(e.td), lat, lon);
  solar.push({ ut: ut(e.td), lat, lon, r: r ? { c1: r.c1, max: r.max, c4: r.c4, mag: r.mag, obsc: r.obsc, central: r.central } : null });
}

/* Her durum tek satır: farklar okunur kalır */
const lines = (arr) => "[\n" + arr.map((o) => "    " + JSON.stringify(o)).join(",\n") + "\n  ]";
const files = {
  "prayer-times.json": `{
  "source": "src/js/prayer-calc.js",
  "note": "t: yerel saat, ondalık saat (fajr, sunrise, dhuhr, asr, maghrib, isha); null = vakit oluşmuyor. tz: o gün UTC farkı (saat).",
  "keys": ${JSON.stringify(KEYS)},
  "cases": ${lines(prayerCases)}
}
`,
  "prayer-methods.json": `{
  "source": "src/js/prayer-calc.js (methodParams)",
  "note": "Hesap yöntemleri: method kimliği, hanafi = ikindi gölge katsayısı 2. t: yerel ondalık saat (fajr, sunrise, dhuhr, asr, maghrib, isha), null = oluşmuyor.",
  "methods": ${JSON.stringify(P.METHODS)},
  "cases": ${lines(methodCases)}
}
`,
  "kemenag.json": `{
  "source": "src/js/prayer-calc.js (toMin, methodRows, defaultMethod)",
  "note": "min: gece yarısından dakika, sırasıyla ${KEM_KEYS.join(", ")}; imsak ve duha yalnız Kemenag'da (diğerlerinde null). Kemenag'da başlangıçlar yukarı, güneş aşağı yuvarlanır (1e-6 dk payla), diğerlerinde en yakın dakika. tz sabit UTC farkı. region: kullanıcı seçmediyse yerin saat dilimine göre varsayılan yöntem.",
  "keys": ${JSON.stringify(KEM_KEYS)},
  "cases": ${lines(kemenagCases)},
  "region": ${lines(regionCases)},
  "dayParams": ${lines(dayParamCases)},
  "highLat": ${lines(highLatCases)}
}
`,
  "qibla.json": `{
  "source": "src/js/prayer-calc.js",
  "note": "bearing: Kâbe'ye büyük daire başlangıç yönü (kuzeyden saat yönünde, derece); km: uzaklık. time: kıble saati (Güneş'in kıble yönünde olduğu an, yerel ondalık saat; null = o gün olmuyor) sırasıyla dates günlerinde, tz o günün UTC farkı.",
  "kaaba": ${JSON.stringify(P.KAABA)},
  "dates": [[2026, 3, 20], [2026, 6, 21], [2026, 10, 30], [2026, 12, 21]],
  "cases": ${lines(qiblaCases)},
  "rashdulNote": "rashdul: [yıl, Mayıs, Temmuz] Güneş'in Kâbe'nin üstünden geçtiği an (UTC ms, rashdulQiblat)",
  "rashdul": ${lines(Array.from({ length: 12 }, (_, i) => [2024 + i, ...P.rashdulQiblat(2024 + i)]))}
}
`,
  "sun-altitude.json": `{
  "source": "src/js/prayer-calc.js (sunAltTimes)",
  "note": "t: Güneş'in +6°, −4°, −6° yüksekliğe sabah çıktığı ve akşam indiği an sırasıyla [+6 sabah, +6 akşam, −4 sabah, −4 akşam, −6 sabah, −6 akşam]; yerel ondalık saat, null = o gün oluşmuyor. tz: o gün UTC farkı.",
  "altitudes": [6, -4, -6],
  "cases": ${lines(lightCases)}
}
`,
  "kaal.json": `{
  "source": "src/js/prayer-calc.js (hinduKaal)",
  "note": "t: [gün doğumu, gün batımı, Rahu Kaal başı, sonu, Yamaganda başı, sonu, Gulika başı, sonu, Abhijit başı, sonu, Brahma muhurta başı, sonu]; yerel ondalık saat, null = Güneş doğmuyor ya da batmıyor. tz: o gün UTC farkı.",
  "cases": ${lines(kaalCases)}
}
`,
  "nature.json": `{
  "source": "src/js/nature-calc.js",
  "note": "Zamanlar UTC milisaniye. seasons: yılın 4 mevsim anı; phases: k için yeni ay ve dolunay; moon: o andaki Ay durumu; moonPos: Ay'ın sağ açıklığı, dik açıklığı, paralaksı (derece); moonRise: start'tan 24 saat içinde ilk doğuş ve batış (null = yok); crescent: conj (yeni ay) sonrası akşamlarda gün batımı, Ay batımı (null = yok), Yallop q (null = hesaplanmadı) ve sınıf.",
  "seasons": ${lines(seasons)},
  "phases": ${lines(phases)},
  "moon": ${lines(moon)},
  "moonPos": ${lines(moonPos)},
  "moonRise": ${lines(moonRise)},
  "crescent": ${lines(crescent)}
}
`,
};

files["sky.json"] = `{
  "source": "src/js/sky-calc.js (planet), src/js/nature-calc.js (lunarContacts, solarLocal)",
  "note": "planets: yer merkezli sağ açıklık, dik açıklık (derece), uzaklık (AB), Güneş'ten uzanım (derece), kadir. lunar: Ay tutulması temas anları (UTC ms; null = o evre yok), gölge ve yarı gölge büyüklüğü. solar: Güneş tutulmasının yerden görünüşü (null = görülmez).",
  "planets": ${lines(planets)},
  "lunar": ${lines(lunar)},
  "solar": ${lines(solar)}
}
`;
const check = process.argv.includes("--check");
let stale = [];
fs.mkdirSync(OUT, { recursive: true });
for (const [name, body] of Object.entries(files)) {
  const file = path.join(OUT, name);
  if (check) {
    if (!fs.existsSync(file) || fs.readFileSync(file, "utf8") !== body) stale.push(name);
  } else fs.writeFileSync(file, body);
}
if (stale.length) {
  console.error(`Güncel değil: ${stale.join(", ")}. Çalıştırın: node mobile/shared/gen-vectors.mjs`);
  process.exit(1);
}
console.log(check ? "Test verisi güncel." : `Yazıldı: ${Object.keys(files).join(", ")} (${prayerCases.length} namaz, ${methodCases.length} yöntem, ${kemenagCases.length} Kemenag, ${crescent.length} hilal, ${qiblaCases.length} kıble, ${lightCases.length} Güneş yüksekliği, ${seasons.length} yıl, ${phases.length} ay evresi, ${moon.length} Ay örneği, ${moonRise.length} Ay doğuş/batış)`);
