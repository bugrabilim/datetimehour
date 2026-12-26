#!/usr/bin/env node
// Meteocons (MIT) hava simgelerini uygulamalara kopyalar ve widget'lar için durağan PNG üretir (meteocons.json).
// Kullanım: node mobile/shared/meteocons/gen-meteocons.mjs [--check]
// Paketler npm'den sabit sürümle indirilir (integrity denetlenir), PNG'ler Playwright Chromium + lottie-web ile çizilir.
import { readFileSync, writeFileSync, mkdirSync, existsSync, readdirSync, rmSync, mkdtempSync } from "node:fs";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";
import { execFileSync } from "node:child_process";
import { tmpdir } from "node:os";
import { createRequire } from "node:module";

const here = dirname(fileURLToPath(import.meta.url));
const mobile = join(here, "..", "..");
const cfg = JSON.parse(readFileSync(join(here, "meteocons.json"), "utf8"));
const check = process.argv.includes("--check");
const rawDir = join(mobile, "android/app/src/main/res/raw");
const pngDir = join(mobile, "android/app/src/main/res/drawable-nodpi");
const iosJson = join(mobile, "ios/App/Resources/Meteocons");
const iosAssets = join(mobile, "ios/Meteocons.xcassets");
const names = Object.keys(cfg.icons).sort();

if (check) {
  const miss = [];
  for (const n of names) {
    for (const f of [join(rawDir, `mc_${n}.json`), join(pngDir, `mc_${n}.png`), join(iosJson, `mc-${n}.json`),
                     join(iosAssets, `mc-${n}.imageset`, `mc-${n}.png`)]) if (!existsSync(f)) miss.push(f);
  }
  const extra = readdirSync(rawDir).filter(f => f.startsWith("mc_") && !names.includes(f.slice(3, -5)));
  if (miss.length || extra.length) { console.error("Meteocons eksik/fazla:", [...miss, ...extra].join("\n")); process.exit(1); }
  console.log(`Meteocons: güncel (${names.length} simge)`);
  process.exit(0);
}

const work = mkdtempSync(join(tmpdir(), "meteocons-"));
function pack(spec, integrity) {
  const out = execFileSync("npm", ["pack", spec, "--json", "-q"], { cwd: work, encoding: "utf8" });
  const info = JSON.parse(out)[0];
  if (integrity && info.integrity !== integrity) throw new Error(`integrity uyuşmuyor: ${spec}`);
  const dir = join(work, info.name.replace(/[@/]/g, "_"));
  mkdirSync(dir);
  execFileSync("tar", ["xzf", join(work, info.filename), "-C", dir]);
  return join(dir, "package");
}
const mc = pack(`${cfg.package}@${cfg.version}`, cfg.integrity);
const lw = pack(`${cfg.player.package}@${cfg.player.version}`);

for (const d of [rawDir, pngDir, iosJson, iosAssets]) mkdirSync(d, { recursive: true });
for (const f of readdirSync(rawDir)) if (f.startsWith("mc_")) rmSync(join(rawDir, f));
for (const f of readdirSync(pngDir)) if (f.startsWith("mc_")) rmSync(join(pngDir, f));
for (const f of readdirSync(iosJson)) rmSync(join(iosJson, f));
for (const f of readdirSync(iosAssets)) if (f.startsWith("mc-")) rmSync(join(iosAssets, f), { recursive: true });
writeFileSync(join(iosAssets, "Contents.json"), JSON.stringify({ info: { author: "xcode", version: 1 } }, null, 2) + "\n");

const anims = {};
for (const n of names) {
  const src = readFileSync(join(mc, "fill", `${cfg.icons[n]}.json`), "utf8");
  const min = JSON.stringify(JSON.parse(src));
  anims[n] = min;
  writeFileSync(join(rawDir, `mc_${n}.json`), min);
  writeFileSync(join(iosJson, `mc-${n}.json`), min);
}

// Playwright genel kurulumdan (require yolu; ESM import genel modülleri bulmaz)
const { chromium } = createRequire(import.meta.url)("playwright");
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: cfg.size, height: cfg.size } });
await page.setContent(`<html><body style="margin:0;background:transparent"><div id=a style="width:${cfg.size}px;height:${cfg.size}px"></div></body></html>`);
await page.addScriptTag({ content: readFileSync(join(lw, "build/player/lottie_svg.min.js"), "utf8") });
for (const n of names) {
  // En dolu kare (16 örnek kareden boyalı piksel sayısı en çok olan): damlalar, şimşek ve çizgiler görünür olsun
  const png = await page.evaluate(async (data) => {
    const box = document.getElementById("a");
    box.innerHTML = "";
    const a = window.lottie.loadAnimation({ container: box, renderer: "svg", loop: false, autoplay: false, animationData: JSON.parse(data) });
    const svg = () => new XMLSerializer().serializeToString(box.querySelector("svg"));
    const size = box.clientWidth;
    const cv = document.createElement("canvas"); cv.width = cv.height = size;
    const ctx = cv.getContext("2d");
    let best = null, bestN = -1;
    for (let i = 0; i < 16; i++) {
      a.goToAndStop(Math.floor(a.totalFrames * i / 16), true);
      const img = new Image();
      img.src = "data:image/svg+xml;charset=utf-8," + encodeURIComponent(svg());
      await img.decode();
      ctx.clearRect(0, 0, size, size); ctx.drawImage(img, 0, 0, size, size);
      const px = ctx.getImageData(0, 0, size, size).data;
      let c = 0; for (let k = 3; k < px.length; k += 4) if (px[k] > 40) c++;
      if (c > bestN) { bestN = c; best = cv.toDataURL("image/png"); }
    }
    return best;
  }, anims[n]);
  const pngBuf = Buffer.from(png.split(",")[1], "base64");
  writeFileSync(join(pngDir, `mc_${n}.png`), pngBuf);
  const set = join(iosAssets, `mc-${n}.imageset`);
  mkdirSync(set);
  writeFileSync(join(set, `mc-${n}.png`), pngBuf);
  writeFileSync(join(set, "Contents.json"), JSON.stringify({ images: [{ filename: `mc-${n}.png`, idiom: "universal" }], info: { author: "xcode", version: 1 } }, null, 2) + "\n");
}
await browser.close();
rmSync(work, { recursive: true });
console.log(`Meteocons: ${names.length} simge yazıldı`);
