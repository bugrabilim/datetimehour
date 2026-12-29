#!/usr/bin/env node
// Kur'an ve dua verisini uygulamalara yazar (iOS App/Resources, Android assets). Kaynaklar mobile/shared/religion/:
//   source/quran-simple.txt  Tanzil Projesi Arapça metni (Simple 1.1, CC BY 3.0: değiştirmeden, atıfla ve tanzil.net
//                            bağlantısıyla; telif bloğu türetilen dosyada aynen korunur)
//   source/en.pickthall.txt  M. M. Pickthall'ın İngilizce meali (1930; çevirmen 1936'da vefat etti, kamu malı)
//   source/quran-data.js     Tanzil sure ve cüz bilgisi (CC BY 3.0)
//   source/quran-uthmani.txt Tanzil Osmanlı (Uthmani 1.1) metni, tecvit görünümü için (aynı şartlarla, değiştirilmeden)
//   source/tajweed-hafs.json cpfair/quran-tajweed tecvit işaretleri (CC BY 4.0); 2017 Tanzil metnine göre karakter
//                            konumları alignTajweed ile güncel metne taşınır (oturmayan ayet renksiz kalır)
//   surahs-tr.json           Türkçe sure adları
//   duas.json                dualar (Kur'an'dan olanların Arapçası Tanzil metninden birebir alınır)
//   esma.json                Esmaü'l-Hüsna (99 isim, anlamlar dört dilde)
//   hadith.json              günün hadisi: çeviriler; Arapçası source/ara-nawawi.json'dan (Nevevî, Kırk Hadis;
//                            fawazahmed0/hadith-api, Unlicense) birebir; <br> boşluğa çevrilir ve kaynaktaki üç
//                            yazım kusuru (boş "[رقم:]", yinelenen köşeli kaynak, eşsiz tırnak) atılır (cleanHadithAr)
//   guide.json               namaz rehberi (Hanefî; beş dil)
//   sayings.json             günün sözü (her dilin atasözleri)
//   quotes.json              günün sözü bildirimi (düşünür sözleri, 22 dil)
// Türkçe meal yok: özgün ve kamu malı bir dijital meal bulunamadı (Tanzil'deki Elmalılı metni sonradan sadeleştirilmiş
// bir baskıdır); uygulamalar Türkçe için Diyanet'in meal sitesine bağlanır. Kullanım: node gen-religion.mjs [--check]
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const HERE = path.dirname(fileURLToPath(import.meta.url));
const SRC = path.join(HERE, "religion");
const ROOT = path.resolve(HERE, "../..");
const OUT = [
  path.join(ROOT, "mobile/ios/App/Resources"),
  path.join(ROOT, "mobile/android/app/src/main/assets"),
];
const check = process.argv.includes("--check");

/** "sure|ayet|metin" satırları ve sondaki # telif bloğu */
function readTanzil(file) {
  const raw = fs.readFileSync(path.join(SRC, "source", file), "utf8");
  const verses = [];
  const notice = [];
  for (const line of raw.split("\n")) {
    const m = line.match(/^(\d+)\|(\d+)\|(.*)$/);
    if (m) verses.push({ s: +m[1], a: +m[2], t: m[3].trim() });
    else if (line.startsWith("#")) notice.push(line);
  }
  return { verses, notice };
}

const ar = readTanzil("quran-simple.txt");
const en = readTanzil("en.pickthall.txt");
// Latin okunuş (27 Aralık 2026, namaz rakip analizi A): Tanzil "en.transliteration" (ticari olmayan kullanım, atıfla).
// Dosya sözlük sırasıyla gelir; sure/ayet sırasına dizilir. İşaretler sade yazıya çevrilir: altı çizili harf uzun ünlü ya da
// kalın ünsüz (ā ī ū ḥ ṣ ṭ ḍ ẓ), kalın yazı (son ek, okunmayan harf) düz, "AA" ayn (ʿ).
const tl = readTanzil("en.transliteration.txt");
tl.verses.sort((x, y) => x.s - y.s || x.a - y.a);
// Kaynaktaki tek yazım hatası: Nâs 6'nın sonu "al-nnāsi"
tl.verses[6235].t = tl.verses[6235].t.replace(/<b>m<\/b>$/, "<b>i</b>");
const LONG = { a: "ā", i: "ī", u: "ū", h: "ḥ", s: "ṣ", t: "ṭ", d: "ḍ", z: "ẓ", A: "Ā", I: "Ī", U: "Ū", H: "Ḥ", S: "Ṣ", T: "Ṭ", D: "Ḍ", Z: "Ẓ" };
function translit(t) {
  return t
    .replace(/<u>([\s\S]*?)<\/u>/gi, (_, x) => /^(th|dh|sh|kh|gh)$/i.test(x) ? x : x.length <= 2 ? [...x].map((c, i) => (i === 0 ? LONG[c] ?? c : c === x[0] ? "" : c)).join("") : x)
    .replace(/<\/?b>/gi, "")
    .replace(/<[^>]+>/g, "")
    .replace(/AA/g, "ʿ")
    .replace(/\s+/g, " ")
    .trim();
}
if (ar.verses.length !== 6236 || en.verses.length !== 6236 || tl.verses.length !== 6236) throw new Error("ayet sayısı 6236 olmalı");
tl.verses.forEach((v, i) => { if (v.s !== ar.verses[i].s || v.a !== ar.verses[i].a) throw new Error(`okunuş sıra farkı ${v.s}:${v.a}`); });
ar.verses.forEach((v, i) => {
  if (v.s !== en.verses[i].s || v.a !== en.verses[i].a) throw new Error(`sıra farkı ${v.s}:${v.a}`);
});

// Sure bilgisi (quran-data.js): [start, ayas, order, rukus, name, tname, ename, type]
const js = fs.readFileSync(path.join(SRC, "source/quran-data.js"), "utf8");
const suraBlock = js.slice(js.indexOf("QuranData.Sura"), js.indexOf("QuranData.Sura") + js.slice(js.indexOf("QuranData.Sura")).indexOf("];"));
const suraRows = [...suraBlock.matchAll(/\[(\d+), (\d+), (\d+), (\d+), '([^']+)', "([^"]+)", '([^']+)', '(\w+)'\]/g)];
if (suraRows.length !== 114) throw new Error(`sure sayısı ${suraRows.length}`);
const trNames = JSON.parse(fs.readFileSync(path.join(SRC, "surahs-tr.json"), "utf8"));
const suras = suraRows.map((m, i) => [m[5], m[6], m[7], trNames[i], m[8] === "Meccan" ? "M" : "D", +m[2], +m[1]]);
const juzBlock = js.slice(js.indexOf("QuranData.Juz"));
const juz = [...juzBlock.slice(0, juzBlock.indexOf("];")).matchAll(/\[(\d+), (\d+)\]/g)].slice(0, 30).map((m) => [+m[1], +m[2]]);
if (juz.length !== 30) throw new Error("cüz sayısı 30 olmalı");
for (const [i, s] of suras.entries()) {
  const first = ar.verses[s[6]];
  if (first.s !== i + 1 || first.a !== 1) throw new Error(`sure başı ${i + 1}`);
}

const verse = (ref) => {
  const [s, a] = ref.split(":").map(Number);
  const i = suras[s - 1][6] + a - 1;
  return { ar: ar.verses[i].t, en: en.verses[i].t };
};

// Dualar: Kur'an'dan olanların Arapçası verilen sıradaki sözcükten ayet sonuna kadar (Tanzil metni değiştirilmeden)
/* Uygulamanın dilleri (gen-strings.mjs ile aynı) */
const LANGS = ["tr", "en", "de", "az", "ar", "id", "ur", "fa", "fr", "ru", "ja", "ko", "zh", "fil", "th", "es", "pt", "hi", "bn", "ms", "uz", "kk"];
const duaSrc = JSON.parse(fs.readFileSync(path.join(SRC, "duas.json"), "utf8"));
const duas = duaSrc.items.map((d) => {
  const out = { id: d.id, title: d.title, when: d.when, okunus: d.okunus, cat: d.cat || [] };
  if (d.quran) {
    const parts = d.quran.map(([ref, word]) => {
      const v = verse(ref);
      const words = v.ar.split(" ");
      if (word >= words.length) throw new Error(`${d.id}: ${ref} ${word}. sözcük yok`);
      return { ar: words.slice(word).join(" "), en: v.en, ref };
    });
    out.ar = parts.map((p) => p.ar).join(" ۝ ");
    out.mean = { en: parts.map((p) => p.en).join(" ") };
    out.refs = parts.map((p) => p.ref);
  } else {
    out.ar = d.ar;
    out.mean = d.mean;
  }
  for (const k of ["title", "when"]) for (const l of LANGS) if (!out[k][l]) throw new Error(`${d.id}.${k}.${l} yok`);
  return out;
});

// Esmaü'l-Hüsna, hadis, namaz rehberi, günün sözü (30 Ekim 2026)
const esma = JSON.parse(fs.readFileSync(path.join(SRC, "esma.json"), "utf8")).items;
/* Satır: [Arapça, Türkçe okunuş, Latin okunuş, anlam tr, en, de, az, id, ur, fa, fr, ru, ja, ko, zh, fil, th, es, pt, hi, bn, ms, uz, kk] (ar arayüzünde yalnız Arapça ad) */
if (esma.length !== 99 || esma.some((r) => r.length !== 24 || r.some((x) => !x))) throw new Error("esma.json: 99 satır, 24 alan olmalı");
/* Kaynak metindeki üç yazım kusuru gösterimde temizlenir (3 Kasım 2026, dil denetimi): numarası boş kaynak
   gösterimi "[رقم:]" atılır; tam kaynak gösteriminden sonra satır sonunda yinelenen köşeli "[رواه …] ، […]" atılır;
   eşi olmayan tek tırnak işareti atılır. Hadis metninin kendisine dokunulmaz. */
function cleanHadithAr(t) {
  t = t.replace(/\s*\[رقم:\s*\]/g, "");
  t = t.replace(/(\[رقم:\s*\d+\][^<]*)<br>\s*(\[[^\]]+\]\s*،?\s*)+$/, "$1");
  if ((t.match(/"/g) || []).length % 2) { const i = t.lastIndexOf('"'); t = t.slice(0, i) + t.slice(i + 1); }
  return t.replace(/<br>/g, " ").replace(/\s+/g, " ").trim();
}
const nawawi = JSON.parse(fs.readFileSync(path.join(SRC, "source/ara-nawawi.json"), "utf8")).hadiths;
const hadith = JSON.parse(fs.readFileSync(path.join(SRC, "hadith.json"), "utf8")).items.map((h) => {
  const src = nawawi.find((x) => x.hadithnumber === h.n);
  if (!src) throw new Error(`Kırk Hadis ${h.n} yok`);
  for (const l of LANGS.filter((x) => x !== "ar")) if (!h.t[l]) throw new Error(`hadis ${h.n}: ${l} anlamı yok`);
  return { n: h.n, ar: cleanHadithAr(src.text), r: h.r, s: h.s, t: h.t };
});
const guideSrc = JSON.parse(fs.readFileSync(path.join(SRC, "guide.json"), "utf8"));
const guide = { sections: guideSrc.sections, note: guideSrc.note };
const sayings = JSON.parse(fs.readFileSync(path.join(SRC, "sayings.json"), "utf8")).items;
for (const l of LANGS) if (!(sayings[l] || []).length) throw new Error(`sayings.json: ${l} yok`);
// Günün sözü (akşam bildirimi, 29 Aralık 2026): düşünür sözleri; uygulamalara dil başına [[söz, yazar], …]
const quoteSrc = JSON.parse(fs.readFileSync(path.join(SRC, "quotes.json"), "utf8"));
const quotes = {};
for (const l of LANGS) quotes[l] = quoteSrc.items.map((q, i) => {
  const t = q.t[l], a = quoteSrc.authors[q.a]?.[l];
  if (!t || !a) throw new Error(`quotes.json ${i + 1}: ${l} yok`);
  return [t, a];
});

/* Tecvit (27 Aralık 2026, namaz rakip analizi B4). Veri 2017 Tanzil Osmanlı metnine göre: o metinde vakf işaretleri
   (önündeki boşlukla), rub el-hizb işareti (۞ ve boşluğu) ve tatvillerin bir kısmı yoktu. Konumlar bu farklar çıkarılmış
   metne göre aranır, bulunamayan tatviller sırayla denenir (bilinen karakterli kurallar çapa: hemze-i vasl ٱ, şemsî lam ل,
   kalkale قطبجد, gunne نم); sonuç asıl metnin konumlarına çevrilir. Çapası tutmayan ayet boş kalır. */
const TJ_RULES = ["hamzat_wasl", "lam_shamsiyyah", "silent", "madd_2", "madd_246", "madd_munfasil", "madd_muttasil", "madd_6",
  "ghunnah", "ikhfa", "ikhfa_shafawi", "iqlab", "idghaam_ghunnah", "idghaam_shafawi", "idghaam_no_ghunnah",
  "idghaam_mutajanisayn", "idghaam_mutaqaribayn", "qalqalah"];
const uth = readTanzil("quran-uthmani.txt");
if (uth.verses.length !== 6236) throw new Error("Osmanlı metni 6236 ayet değil");
function tjOk(rule, ch) {
  switch (rule) {
    case "hamzat_wasl": return ch === "\u0671";
    case "lam_shamsiyyah": return ch === "\u0644";
    case "qalqalah": return "\u0642\u0637\u0628\u062C\u062F".includes(ch);
    case "ghunnah": return ch === "\u0646" || ch === "\u0645";
    default: return null;
  }
}
function combos(arr, m, from = 0, acc = [], out = []) {
  if (acc.length === m) { out.push(acc.slice()); return out; }
  for (let i = from; i < arr.length; i++) { acc.push(arr[i]); combos(arr, m, i + 1, acc, out); acc.pop(); }
  return out;
}
function alignTajweed() {
  const raw = JSON.parse(fs.readFileSync(path.join(SRC, "source/tajweed-hafs.json"), "utf8"));
  const by = new Map(raw.map((e) => [`${e.surah}:${e.ayah}`, e.annotations]));
  let dropped = 0;
  const rows = uth.verses.map((v) => {
    const orig = [...v.t];
    const keep = []; const t = [];
    for (let i = 0; i < orig.length; i++) {
      const c = orig[i];
      if (c === " " && orig[i + 1] >= "\u06D6" && orig[i + 1] <= "\u06DC") { i++; continue; }
      if (c === "\u06DE") { if (orig[i + 1] === " ") i++; continue; }
      t.push(c); keep.push(i);
    }
    const tat = t.flatMap((c, i) => (c === "\u0640" ? [i] : []));
    const anns = (by.get(`${v.s}:${v.a}`) || []).slice().sort((x, y) => x.start - y.start);
    const deleted = new Set(); const decided = new Set();
    const o2n = (o) => { let cnt = 0; for (let i = 0; ; i++) { if (deleted.has(i)) continue; if (cnt === o) return i; cnt++; } };
    for (const a of anns) {
      if (tjOk(a.rule, "x") === null) continue;
      const n = o2n(a.start);
      if (n < t.length && tjOk(a.rule, t[n])) { tat.filter((x) => x < n).forEach((x) => decided.add(x)); continue; }
      const cand = tat.filter((x) => !deleted.has(x) && !decided.has(x) && x < n + 4);
      let fixed = false;
      for (let m = 1; m <= Math.min(cand.length, 4) && !fixed; m++) {
        for (const comb of combos(cand, m)) {
          comb.forEach((x) => deleted.add(x));
          const n2 = o2n(a.start);
          if (n2 < t.length && tjOk(a.rule, t[n2])) { fixed = true; tat.filter((x) => x < n2).forEach((x) => decided.add(x)); break; }
          comb.forEach((x) => deleted.delete(x));
        }
      }
    }
    const out = [];
    let bad = false;
    for (const a of anns) {
      const st = o2n(a.start); const en = o2n(a.end - 1) + 1;
      if (en > t.length) { bad = true; break; }
      const os = keep[st]; const oe = keep[en - 1] + 1;
      if (tjOk(a.rule, orig[os]) === false) { bad = true; break; }
      const r = TJ_RULES.indexOf(a.rule);
      if (r < 0) throw new Error("bilinmeyen tecvit kuralı " + a.rule);
      out.push(r, os, oe);
    }
    if (bad) { dropped++; return []; }
    return out;
  });
  if (dropped > 40) throw new Error(`tecvit: ${dropped} ayet oturmadı`);
  return { rules: TJ_RULES, ayat: rows, dropped };
}
const tajweed = alignTajweed();

const files = {
  "quran-ar.txt": ar.verses.map((v) => v.t).join("\n") + "\n\n" + ar.notice.join("\n") + "\n",
  "quran-en.txt": en.verses.map((v) => v.t).join("\n") + "\n\n" + en.notice.join("\n") + "\n",
  "quran-uth.txt": uth.verses.map((v) => v.t).join("\n") + "\n\n" + uth.notice.join("\n") + "\n",
  "tajweed.json": JSON.stringify(tajweed.ayat) + "\n",
  "quran-tl.txt": tl.verses.map((v) => translit(v.t)).join("\n") + "\n\n" + tl.notice.join("\n") + "\n",
  "quran-meta.json": JSON.stringify({ suras, juz }) + "\n",
  "duas.json": JSON.stringify(duas) + "\n",
  "esma.json": JSON.stringify(esma) + "\n",
  "hadith.json": JSON.stringify(hadith) + "\n",
  "guide.json": JSON.stringify(guide) + "\n",
  "sayings.json": JSON.stringify(sayings) + "\n",
  "quotes.json": JSON.stringify(quotes) + "\n",
};

let stale = 0;
for (const dir of OUT) {
  for (const [name, body] of Object.entries(files)) {
    const p = path.join(dir, name);
    if (check) {
      if (!fs.existsSync(p) || fs.readFileSync(p, "utf8") !== body) { console.error(`Eski: ${path.relative(ROOT, p)}`); stale++; }
    } else {
      fs.writeFileSync(p, body);
    }
  }
}
if (check) {
  if (stale) { console.error("node mobile/shared/gen-religion.mjs ile yeniden üretin"); process.exit(1); }
  console.log("Kur'an ve dua verisi güncel.");
} else {
  console.log(`Yazıldı: ${Object.keys(files).join(", ")} (${OUT.length} hedef)`);
}
