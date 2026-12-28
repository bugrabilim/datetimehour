#!/usr/bin/env node
/* Kâbe ve Medine canlı yayınlarının güncel video kimliklerini kanalların /live sayfasından alır ve src/data/kaaba.json'a yazar
   (elle; derleme ağa çıkmaz). YouTube kanal adresiyle gömmeyi oynatmadığı için (28 Kasım 2026) site ve uygulamalar video
   kimliğiyle gömer. Medine (26 Aralık 2026): Saudi Sunnah TV. */
import fs from "node:fs";
const file = new URL("../src/data/kaaba.json", import.meta.url);
const data = JSON.parse(fs.readFileSync(file, "utf8"));
const today = new Date().toISOString().slice(0, 10);
let failed = 0;
async function refresh(rec, author, label) {
  const res = await fetch(`https://www.youtube.com/channel/${rec.channel}/live`, { headers: { "user-agent": "Mozilla/5.0", "accept-language": "en" } });
  const html = await res.text();
  // Sayfadaki ana videonun kimliği beğen düğmesinin hedefinde durur; yayında olduğu "isLive":true ile anlaşılır
  const m = html.match(/"likeEndpoint":\{"status":"LIKE","target":\{"videoId":"([\w-]{11})"/);
  if (!m || !/"isLive":true/.test(html)) { console.error(`${label}: canlı yayın bulunamadı (kanal yayında değil ya da sayfa biçimi değişti); değişmedi.`); failed++; return; }
  // Video bu kanalın mı ve başka sitelere gömülebiliyor mu (oEmbed 200)?
  const oe = await fetch(`https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=${m[1]}`);
  const meta = oe.ok ? await oe.json() : null;
  if (!meta || !(meta.author_url || "").toLowerCase().endsWith("/" + author.toLowerCase())) { console.error(`${label}: video ${m[1]} gömülemiyor ya da kanalın değil; değişmedi.`); failed++; return; }
  console.log(m[1] !== rec.video ? `${label}: yeni video kimliği ${m[1]}` : `${label}: değişmedi (${m[1]})`);
  rec.video = m[1];
  rec.checked = today;
}
await refresh(data, "@SaudiQuranTv", "Mekke");
if (data.medina) await refresh(data.medina, data.medina.author, "Medine");
fs.writeFileSync(file, JSON.stringify(data, null, 2) + "\n");
process.exit(failed ? 1 : 0);
