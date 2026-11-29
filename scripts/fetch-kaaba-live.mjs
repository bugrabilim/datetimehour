#!/usr/bin/env node
/* Kâbe canlı yayınının güncel video kimliğini kanalın /live sayfasından alır ve src/data/kaaba.json'a yazar (elle; derleme ağa
   çıkmaz). YouTube kanal adresiyle gömmeyi oynatmadığı için (28 Kasım 2026) site ve uygulamalar video kimliğiyle gömer. */
import fs from "node:fs";
const file = new URL("../src/data/kaaba.json", import.meta.url);
const data = JSON.parse(fs.readFileSync(file, "utf8"));
const res = await fetch(`https://www.youtube.com/channel/${data.channel}/live`, { headers: { "user-agent": "Mozilla/5.0", "accept-language": "en" } });
const html = await res.text();
// Sayfadaki ana videonun kimliği beğen düğmesinin hedefinde durur; yayında olduğu "isLive":true ile anlaşılır
const m = html.match(/"likeEndpoint":\{"status":"LIKE","target":\{"videoId":"([\w-]{11})"/);
const live = /"isLive":true/.test(html);
if (!m || !live) { console.error("Canlı yayın bulunamadı (kanal yayında değil ya da sayfa biçimi değişti); dosya değişmedi."); process.exit(1); }
// Video bu kanalın mı ve başka sitelere gömülebiliyor mu (oEmbed 200)?
const oe = await fetch(`https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=${m[1]}`);
const meta = oe.ok ? await oe.json() : null;
if (!meta || !/\/@SaudiQuranTv$/i.test(meta.author_url || "")) { console.error(`Video ${m[1]} gömülemiyor ya da kanalın değil; dosya değişmedi.`); process.exit(1); }
const changed = m[1] !== data.video;
data.video = m[1];
data.checked = new Date().toISOString().slice(0, 10);
fs.writeFileSync(file, JSON.stringify(data, null, 2) + "\n");
console.log(changed ? `Yeni video kimliği: ${m[1]}` : `Değişmedi: ${m[1]}`);
