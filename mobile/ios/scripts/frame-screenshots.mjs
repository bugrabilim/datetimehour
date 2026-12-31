#!/usr/bin/env node
// App Store görselleri (2. analiz #33, 3 Kasım 2026): simülatör ekran görüntülerini telefon/iPad çerçevesine koyar, üstüne kısa
// ve kalın bir başlık ile bir alt satır yazar. Gündüz görselleri kâğıt zemin (#f7f4ee), "gece" görseli komodin sahnesi
// (karanlık oda, lamba ışığı, ahşap komodin, standa yaslanmış telefonda gece modu). Gerçek ortam fotoğrafı yerine çizim:
// fotoğraf çekimi gerektirmez, her dilde aynı sahne. Çıktı girdiyle aynı piksel boyutundadır (App Store ölçüsü korunur).
//
// Kullanım: node frame-screenshots.mjs <ham klasör> <çıktı klasörü>
//   Klasör yapısı: <dil>/NN-ad.png, <dil>/ipad-NN-ad.png (store-screenshots.sh çıktısı). Başlıklar fastlane/captions.json.
//   Her klasörün başına söz sayfası da yazılır (00-soz.png, iPad'de ipad-00-soz.png; 4 Aralık 2026, patronun isteği: reklam,
//   ücret, zorunlu üyelik, çerez, takip yok; tamamen ücretsiz, halka hizmet). Metinler captions.json "soz".
// Google Play: node frame-screenshots.mjs --play <çıktı klasörü>  →  <Play dili>/images/{phoneScreenshots,sevenInchScreenshots,
//   tenInchScreenshots}/00-soz.png (fastlane supply klasör yapısı; Play Console'a elle de yüklenebilir).
// Tarayıcı: yerelde "playwright" (Chromium), CI'da (macOS) "playwright-core" + sistemdeki Google Chrome (PW_DIR, CHROME_PATH).
import { readFileSync, readdirSync, mkdirSync, existsSync, statSync } from "node:fs";
import { join, dirname } from "node:path";
import { createRequire } from "node:module";

const PLAY = process.argv[2] === "--play";
// Google Play ekran görüntüleri (8 Aralık 2026, soru 84): --play-shots <ham> <çıktı>; ham klasör Android'in PlayStoreScreensTest
// çıktısı (<Play dili>/0N-<başlık>.png) → <çıktı>/<Play dili>/images/phoneScreenshots/ (söz sayfası önde) ve featureGraphic.png
const PLAY_SHOTS = process.argv[2] === "--play-shots";
const [IN, OUT] = PLAY ? [null, process.argv[3]] : PLAY_SHOTS ? process.argv.slice(3) : process.argv.slice(2);
if ((!PLAY && !IN) || !OUT) { console.error("Kullanım: frame-screenshots.mjs <ham klasör> <çıktı klasörü> | --play <çıktı klasörü> | --play-shots <ham> <çıktı>"); process.exit(2); }
const HERE = dirname(new URL(import.meta.url).pathname);
const CAPTIONS = JSON.parse(readFileSync(join(HERE, "../fastlane/captions.json"), "utf8"));
// fastlane klasörü → başlık dili (captions.json'daki dil). Bölgesel sürümler ana dilin başlığını kullanır; Malayca (ms),
// Bengalce (bn-BD) ve Geleneksel Çince (zh-Hant) görsellerinde arayüz başka dilde olsa da başlık o dilde (store-screenshots.sh)
const LANG = {
  tr: "tr", "en-US": "en", "en-GB": "en", "en-AU": "en", "en-CA": "en", "de-DE": "de", "ar-SA": "ar", "fr-FR": "fr", "fr-CA": "fr",
  ru: "ru", id: "id", ja: "ja", ko: "ko", "zh-Hans": "zh", "zh-Hant": "zh-Hant", th: "th", "es-ES": "es", "es-MX": "es",
  "pt-BR": "pt", "pt-PT": "pt", hi: "hi", ms: "ms", "ur-PK": "ur", "bn-BD": "bn",
};
// Google Play dil klasörü (mobile/android/fastlane/metadata/android) → söz metninin dili
const PLAY_LANG = {
  ar: "ar", "az-AZ": "az", "bn-BD": "bn", "de-DE": "de", "en-GB": "en", "en-US": "en", "es-419": "es", "es-ES": "es", fa: "fa",
  fil: "fil", "fr-FR": "fr", "hi-IN": "hi", id: "id", "ja-JP": "ja", "ko-KR": "ko", ms: "ms", "ms-MY": "ms", "pt-BR": "pt",
  "ru-RU": "ru", th: "th", "tr-TR": "tr", ur: "ur", "zh-CN": "zh",
};
// Play görsel ölçüleri: telefon 9:16, 7 ve 10 inç tablet
const PLAY_SIZES = { phoneScreenshots: [1080, 1920], sevenInchScreenshots: [1200, 1920], tenInchScreenshots: [1600, 2560] };
const HTML_LANG = { zh: "zh-Hans", pt: "pt-BR" };
const RTL = new Set(["ar", "ur", "fa"]);

function loadPlaywright() {
  const tries = [];
  if (process.env.PW_DIR) tries.push([createRequire(join(process.env.PW_DIR, "x.js")), "playwright-core"]);
  tries.push([createRequire(import.meta.url), "playwright"], [createRequire(import.meta.url), "playwright-core"]);
  for (const [req, name] of tries) { try { return req(name); } catch {} }
  throw new Error("playwright bulunamadı (PW_DIR ile playwright-core kurulu klasörü verin)");
}
function chromePath() {
  const list = [process.env.CHROME_PATH, "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"].filter(Boolean);
  return list.find((p) => existsSync(p));
}
function pngSize(file) {
  const b = readFileSync(file);
  if (b.toString("ascii", 1, 4) !== "PNG") throw new Error(`${file}: PNG değil`);
  return { w: b.readUInt32BE(16), h: b.readUInt32BE(20), data: b };
}
const esc = (s) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");

const FONTS = `-apple-system, "SF Pro Display", "Helvetica Neue", "Geeza Pro", "Hiragino Sans", "PingFang SC", "Apple SD Gothic Neo", "Thonburi", "Kohinoor Bangla", "Noto Sans Bengali", "Noto Sans", "DejaVu Sans", sans-serif`;
// Geleneksel Çince başlıklarda Geleneksel yazı biçimli yazı tipi önce gelsin
const fontsFor = (lang) => (lang === "zh-Hant" ? FONTS.replace('"PingFang SC"', '"PingFang TC", "PingFang HK", "PingFang SC"') : FONTS);

/** Bir görselin HTML'i. kind: "phone" | "tablet" | "night" */
// Ekran başına renk (31 Aralık 2026, patronun onayı soru 29: görseller mağazalarda öne çıkan örneklere göre yenilendi): koyu ve
// doygun düz zemin, beyaz iri başlık, büyük ve alttan taşan cihaz. Renkler sitenin "Sabah Göğü" ve doğa renklerinden; beyaz
// yazıyla hepsi ≥ 4,5:1.
const SCREEN_BG = {
  saat: "#1F4E79", vakitler: "#2F5D50", takvim: "#9A3C0B", hava: "#2B6497", dunya: "#3B3F8F", araclar: "#5B4B8A",
  imsakiye: "#2F5D50", uyku: "#2A2F5A", kadranlar: "#5B4B8A", widgetlar: "#1F4E79", planlayici: "#3B3F8F",
  panchang: "#8A3A2E", takvimler: "#9A3C0B", kopru: "#2F5D50",
};
function page({ w, h, img, lang, title, sub, kind, key = "", island = true }) {
  const base = Math.min(w, h * 0.46);
  const night = kind === "night";
  const bg = SCREEN_BG[key] || "#1F4E79";
  const tablet = kind === "tablet";
  const dir = RTL.has(lang) ? "rtl" : "ltr";
  // Cihaz ölçüleri: ekran oranı görüntüden; çerçeve kalınlığı ve köşe yarıçapı ekran genişliğine oranla (yerleşim sayfadaki betikte)
  const ratio = img.h / img.w;
  const bez = tablet ? 0.028 : 0.034; // çerçeve / ekran genişliği
  const rad = tablet ? 0.05 : 0.15;
  const css = `
  :root { --base: ${base}px; --ratio: ${ratio}; }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body { width: ${w}px; height: ${h}px; overflow: hidden; }
  body { font-family: ${fontsFor(lang)}; -webkit-font-smoothing: antialiased; display: flex; flex-direction: column; align-items: center;
    background: ${night ? "radial-gradient(60% 45% at 12% 52%, rgba(255,186,110,.30), rgba(255,186,110,0) 70%), linear-gradient(180deg, #1d2536 0%, #2a3247 55%, #363d52 100%)"
      : `radial-gradient(90% 55% at 50% 78%, rgba(255,255,255,.16), rgba(255,255,255,0) 70%), radial-gradient(70% 40% at 100% 0%, rgba(255,255,255,.10), rgba(255,255,255,0) 70%), ${bg}`}; }
  /* Başlık alanı sabit yükseklikte: tek ya da iki satırlı başlıkta cihaz her görselde aynı yükseklikte başlar (31 Aralık 2026,
     patronun isteği "görseller tek hizada olsun"); sığmayan başlık sayfadaki betikte küçültülür */
  header { width: 100%; flex: none; height: calc(var(--base) * ${tablet ? 0.42 : 0.45}); overflow: hidden;
    padding: calc(var(--base) * 0.085) calc(var(--base) * 0.07) 0; text-align: center; position: relative; z-index: 3; }
  h1 { font-size: calc(var(--base) * ${tablet ? 0.084 : 0.098}); line-height: 1.08; font-weight: 800; letter-spacing: -0.02em;
    color: ${night ? "#efece6" : "#ffffff"}; text-wrap: balance; }
  p { margin-top: calc(var(--base) * 0.03); font-size: calc(var(--base) * 0.044); line-height: 1.28; font-weight: 600;
    color: ${night ? "#a9a397" : "rgba(255,255,255,.84)"}; text-wrap: balance; }
  h1::after { content: none; }
  .stage { flex: 1; width: 100%; min-height: 0; position: relative; display: flex; justify-content: center; align-items: flex-start;
    padding-top: calc(var(--base) * 0.065); padding-bottom: 0; }
  .device { position: relative; flex: none; background: #17181b; z-index: 2;
    box-shadow: inset 0 0 0 calc(var(--base) * 0.004) #3a3c42, 0 calc(var(--base) * 0.03) calc(var(--base) * 0.09) rgba(0,0,0,${night ? ".55" : ".35"}); }
  .screen { position: absolute; overflow: hidden; background: #000; }
  .screen img { display: block; width: 100%; height: 100%; }
  .island { position: absolute; top: 1.25%; left: 50%; transform: translateX(-50%); width: 29%; border-radius: 99px; background: #000; }
  ${night ? nightCss(base) : ""}
  `;
  const device = `<div class="device"><div class="screen"><img src="data:image/png;base64,${img.data.toString("base64")}" alt="">${tablet || !island ? "" : '<div class="island"></div>'}</div></div>`;
  const scene = night ? `<div class="lamp"><div class="glow"></div><div class="shade"></div><div class="stem"></div><div class="foot"></div></div>
    <div class="books"><i></i><i></i><i></i></div><div class="table"></div><div class="stand"></div>` : "";
  const fit = `(() => {
    const hd = document.querySelector("header"), h1 = hd.querySelector("h1"), pp = hd.querySelector("p");
    for (let i = 0; i < 30 && hd.scrollHeight > hd.clientHeight + 1; i++) {
      h1.style.fontSize = parseFloat(getComputedStyle(h1).fontSize) * 0.95 + "px";
      pp.style.fontSize = parseFloat(getComputedStyle(pp).fontSize) * 0.97 + "px";
    }
    const st = document.querySelector(".stage"), cs = getComputedStyle(st);
    const availH = st.clientHeight - parseFloat(cs.paddingTop) - parseFloat(cs.paddingBottom);
    const maxW = st.clientWidth * ${tablet ? 0.88 : night ? 0.74 : 0.86};
    const bleed = ${night ? 1 : 1.16}; // cihazın alt kısmı sayfanın dışına taşar, ekran daha büyük görünür
    const r = ${ratio}, b = ${bez}, k = ${rad};
    const sw = Math.min(maxW / (1 + 2 * b), availH * bleed / (r + 2 * b)); // ekran genişliği
    const d = document.querySelector(".device"), sc = document.querySelector(".screen"), is = document.querySelector(".island");
    d.style.width = sw * (1 + 2 * b) + "px"; d.style.height = sw * (r + 2 * b) + "px"; d.style.borderRadius = sw * k + "px";
    Object.assign(sc.style, { left: sw * b + "px", top: sw * b + "px", width: sw + "px", height: sw * r + "px", borderRadius: sw * (k - b) + "px" });
    if (is) is.style.height = sw * 0.085 + "px";
  })();`;
  return `<!doctype html><html lang="${HTML_LANG[lang] || lang}" dir="${dir}"><head><meta charset="utf-8"><style>${css}</style></head>
  <body><header><h1>${esc(title)}</h1><p>${esc(sub)}</p></header><div class="stage">${scene}${device}</div><script>${fit}</script></body></html>`;
}

/** Söz sayfası: simge, beş onaylı satır, büyük ve küçük alt satır (captions.json "soz": [5 satır, büyük, küçük]) */
const ICON = readFileSync(join(HERE, "../../../src/assets/favicon.svg"), "utf8").replace(/<\?xml[^>]*>/, "");
function promisePage({ w, h, lang, t }) {
  const base = Math.min(w, h * 0.5);
  const dir = RTL.has(lang) ? "rtl" : "ltr";
  const rows = t.slice(0, 5).map((r) => `<li><span class="ok"><svg viewBox="0 0 24 24" fill="none" stroke="#4E7A3A" stroke-width="3.2"
    stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg></span><span>${esc(r)}</span></li>`).join("");
  const css = `
  :root { --b: ${base}px; }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body { width: ${w}px; height: ${h}px; overflow: hidden; }
  body { font-family: ${fontsFor(lang)}; -webkit-font-smoothing: antialiased; color: #2B2520; display: flex; flex-direction: column;
    align-items: center; justify-content: center; gap: calc(var(--b) * 0.11);
    background: radial-gradient(90% 55% at 50% 40%, rgba(255,255,255,.14), rgba(255,255,255,0) 70%), #1F4E79; }
  .icon svg { display: block; width: calc(var(--b) * 0.17); height: calc(var(--b) * 0.17); border-radius: 22%;
    box-shadow: 0 calc(var(--b) * 0.012) calc(var(--b) * 0.04) rgba(120,80,30,.18); }
  ul { list-style: none; width: min(${w}px - var(--b) * 0.16, var(--b) * 0.9); display: flex; flex-direction: column; gap: calc(var(--b) * 0.04); }
  li { display: flex; align-items: center; gap: calc(var(--b) * 0.05); background: #FFFBF4; border-radius: calc(var(--b) * 0.045);
    padding: calc(var(--b) * 0.042) calc(var(--b) * 0.05); font-size: calc(var(--b) * 0.068); line-height: 1.15; font-weight: 800;
    letter-spacing: -0.01em; box-shadow: 0 calc(var(--b) * 0.008) calc(var(--b) * 0.03) rgba(120,80,30,.08); }
  .ok { flex: none; width: calc(var(--b) * 0.085); height: calc(var(--b) * 0.085); border-radius: 50%; background: #E9F1E4;
    display: grid; place-items: center; }
  .ok svg { width: 58%; height: 58%; }
  .foot { text-align: center; padding: 0 calc(var(--b) * 0.06); }
  .foot b { display: block; font-size: calc(var(--b) * 0.086); line-height: 1.12; font-weight: 800; color: #ffffff; letter-spacing: -0.01em; }
  .foot span { display: block; margin-top: calc(var(--b) * 0.022); font-size: calc(var(--b) * 0.05); font-weight: 600; color: rgba(255,255,255,.84); }
  `;
  return `<!doctype html><html lang="${HTML_LANG[lang] || lang}" dir="${dir}"><head><meta charset="utf-8"><style>${css}</style></head>
  <body><div class="icon">${ICON}</div><ul>${rows}</ul><div class="foot"><b>${esc(t[5])}</b><span>${esc(t[6])}</span></div></body></html>`;
}
async function renderPromise(path, w, h, lang) {
  const t = CAPTIONS.soz?.[lang];
  if (!t || t.length !== 7) throw new Error(`captions.json'da "soz.${lang}" yok ya da 7 öğe değil`);
  await pg.setViewportSize({ width: w, height: h });
  await pg.setContent(promisePage({ w, h, lang, t }), { waitUntil: "load" });
  await pg.evaluate(() => document.fonts.ready);
  await pg.screenshot({ path, type: "png" });
}

// Komodin sahnesi: telefon standın üstünde, alt kısmı komodinin üst yüzeyine oturur
function nightCss(base) {
  return `
  .stage { align-items: flex-end; padding-bottom: calc(var(--base) * 0.19); }
  .table { position: absolute; left: -2%; right: -2%; bottom: 0; height: calc(var(--base) * 0.22); z-index: 1;
    background: linear-gradient(180deg, #8a5f3b 0%, #6e4a2c 7%, #4a3020 8%, #3a2618 40%, #24170e 100%);
    box-shadow: 0 calc(var(--base) * -0.01) calc(var(--base) * 0.04) rgba(255,170,90,.08); }
  .stand { position: absolute; left: 50%; transform: translateX(-50%); bottom: calc(var(--base) * 0.2); width: 30%; height: calc(var(--base) * 0.05);
    border-radius: calc(var(--base) * 0.02) calc(var(--base) * 0.02) calc(var(--base) * 0.01) calc(var(--base) * 0.01);
    background: linear-gradient(180deg, #3b3e45, #1f2125); z-index: 3; box-shadow: 0 calc(var(--base) * 0.012) calc(var(--base) * 0.02) rgba(0,0,0,.6); }
  .lamp { position: absolute; left: 2%; bottom: calc(var(--base) * 0.2); width: 17%; height: 50%; z-index: 1; }
  .lamp .glow { position: absolute; left: -60%; top: -25%; width: 220%; height: 120%;
    background: radial-gradient(closest-side, rgba(255,190,115,.45), rgba(255,170,90,.16) 55%, rgba(255,170,90,0)); }
  .lamp .shade { position: absolute; left: 0; right: 0; top: 0; height: 34%; clip-path: polygon(18% 0, 82% 0, 100% 100%, 0 100%);
    background: linear-gradient(180deg, #f3d9a8, #e2b06a); box-shadow: 0 0 calc(var(--base) * 0.08) rgba(255,190,110,.6); }
  .lamp .stem { position: absolute; left: 47%; width: 6%; top: 34%; bottom: 6%; background: linear-gradient(90deg, #6b5a44, #a48a63, #6b5a44); }
  .lamp .foot { position: absolute; left: 22%; right: 22%; bottom: 0; height: 6%; border-radius: 50% 50% 8% 8%; background: linear-gradient(180deg, #b0946a, #5d4c38); }
  .books { position: absolute; right: 3%; bottom: calc(var(--base) * 0.2); width: 15%; z-index: 1; display: flex; flex-direction: column; align-items: flex-end; }
  .books i { display: block; height: calc(var(--base) * 0.045); border-radius: calc(var(--base) * 0.006); margin-top: calc(var(--base) * 0.004); }
  .books i:nth-child(1) { width: 78%; background: linear-gradient(180deg, #3f5a74, #2b3f52); }
  .books i:nth-child(2) { width: 92%; background: linear-gradient(180deg, #7a3b34, #55261f); }
  .books i:nth-child(3) { width: 100%; background: linear-gradient(180deg, #4b5e3c, #33412a); }
  `;
}

const pw = loadPlaywright();
const browser = await pw.chromium.launch({ executablePath: chromePath() });
const ctx = await browser.newContext({ deviceScaleFactor: 1 });
const pg = await ctx.newPage();
let n = 0;
if (PLAY) {
  for (const [folder, lang] of Object.entries(PLAY_LANG)) {
    for (const [kind, [w, h]] of Object.entries(PLAY_SIZES)) {
      const d = join(OUT, folder, "images", kind);
      mkdirSync(d, { recursive: true });
      await renderPromise(join(d, "00-soz.png"), w, h, lang);
      n++;
    }
  }
}
/** Play öne çıkan görseli (1024×500): simge, mağaza adı (title.txt), söz satırları */
function featurePage({ lang, title, t }) {
  const dir = RTL.has(lang) ? "rtl" : "ltr";
  const css = `
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body { width: 1024px; height: 500px; overflow: hidden; }
  body { font-family: ${fontsFor(lang)}; -webkit-font-smoothing: antialiased; color: #2B2520; display: flex; align-items: center;
    gap: 44px; padding: 0 64px; background: radial-gradient(90% 120% at 15% 0%, #fdf3df 0%, rgba(253,243,223,0) 60%), #f7f4ee; }
  .icon svg { display: block; width: 190px; height: 190px; border-radius: 22%; box-shadow: 0 10px 30px rgba(120,80,30,.2); }
  h1 { font-size: 50px; line-height: 1.1; font-weight: 800; letter-spacing: -0.01em; }
  .rows { margin-top: 22px; display: flex; flex-wrap: wrap; gap: 10px; }
  .rows span { background: #FFFBF4; border-radius: 99px; padding: 8px 16px; font-size: 22px; font-weight: 700; box-shadow: 0 2px 10px rgba(120,80,30,.08); }
  b { display: block; margin-top: 22px; font-size: 30px; font-weight: 800; color: #9A3C0B; }
  `;
  const rows = [t[0], t[1], t[2], t[4]].map((r) => `<span>${esc(r)}</span>`).join("");
  return `<!doctype html><html lang="${HTML_LANG[lang] || lang}" dir="${dir}"><head><meta charset="utf-8"><style>${css}</style></head>
  <body><div class="icon">${ICON}</div><div><h1>${esc(title)}</h1><div class="rows">${rows}</div><b>${esc(t[5])}</b></div></body></html>`;
}
if (PLAY_SHOTS) {
  const META = join(HERE, "../../android/fastlane/metadata/android");
  for (const folder of readdirSync(IN).sort()) {
    const lang = PLAY_LANG[folder];
    if (!lang || !statSync(join(IN, folder)).isDirectory()) { console.warn(`${folder}: Play dili değil, atlandı`); continue; }
    const d = join(OUT, folder, "images", "phoneScreenshots");
    mkdirSync(d, { recursive: true });
    const [w, h] = PLAY_SIZES.phoneScreenshots;
    await renderPromise(join(d, "00-soz.png"), w, h, lang);
    n++;
    for (const file of readdirSync(join(IN, folder)).filter((f) => /^\d+-.+\.png$/.test(f)).sort()) {
      const key = file.replace(/^\d+-/, "").replace(/\.png$/, "");
      const cap = CAPTIONS[key]?.[lang];
      if (!cap) throw new Error(`${folder}/${file}: captions.json'da "${key}.${lang}" yok`);
      const img = pngSize(join(IN, folder, file));
      await pg.setViewportSize({ width: w, height: h });
      await pg.setContent(page({ w, h, img, lang, title: cap[0], sub: cap[1], kind: key === "gece" ? "night" : "phone", key, island: false }), { waitUntil: "load" });
      await pg.evaluate(() => document.fonts.ready);
      await pg.screenshot({ path: join(d, file), type: "png" });
      n++;
    }
    const title = readFileSync(join(META, folder, "title.txt"), "utf8").trim();
    await pg.setViewportSize({ width: 1024, height: 500 });
    await pg.setContent(featurePage({ lang, title, t: CAPTIONS.soz[lang] }), { waitUntil: "load" });
    await pg.evaluate(() => document.fonts.ready);
    await pg.screenshot({ path: join(OUT, folder, "images", "featureGraphic.png"), type: "png" });
    n++;
  }
}
for (const folder of PLAY || PLAY_SHOTS ? [] : readdirSync(IN).sort()) {
  const dir = join(IN, folder);
  if (!statSync(dir).isDirectory()) continue;
  const lang = LANG[folder];
  if (!lang) { console.warn(`${folder}: başlık dili tanımlı değil, atlandı`); continue; }
  mkdirSync(join(OUT, folder), { recursive: true });
  const files = readdirSync(dir).filter((f) => f.endsWith(".png") && !/(^|-)00-soz\.png$/.test(f)).sort();
  // Söz sayfası her setin ilk görseli: aynı klasördeki ilk telefon ve iPad görüntüsünün ölçüsüyle
  for (const [first, name] of [[files.find((f) => !f.startsWith("ipad-")), "00-soz.png"], [files.find((f) => f.startsWith("ipad-")), "ipad-00-soz.png"]]) {
    if (!first) continue;
    const { w, h } = pngSize(join(dir, first));
    await renderPromise(join(OUT, folder, name), w, h, lang);
    n++;
  }
  for (const file of files) {
    const key = file.replace(/^ipad-/, "").replace(/^\d+-/, "").replace(/\.png$/, "");
    const cap = CAPTIONS[key]?.[lang];
    if (!cap) throw new Error(`${folder}/${file}: captions.json'da "${key}.${lang}" yok`);
    const img = pngSize(join(dir, file));
    const kind = file.startsWith("ipad-") ? "tablet" : key === "gece" ? "night" : "phone";
    await pg.setViewportSize({ width: img.w, height: img.h });
    await pg.setContent(page({ w: img.w, h: img.h, img, lang, title: cap[0], sub: cap[1], kind, key }), { waitUntil: "load" });
    await pg.evaluate(() => document.fonts.ready);
    await pg.screenshot({ path: join(OUT, folder, file), type: "png" });
    n++;
  }
}
await browser.close();
console.log(`${n} görsel çerçevelendi → ${OUT}`);
