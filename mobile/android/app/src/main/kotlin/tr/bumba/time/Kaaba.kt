package tr.bumba.time

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AColor
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.time.ZoneId

/*
 * Kâbe canlı (28 Kasım 2026, patronun isteği: "Kâbe'den canlı yayın, yük bizde olmasın, Cuma hutbeleri olsun"; sitedeki
 * /kabe-canli/ sayfası ve iOS KaabaView ile aynı). Suudi Yayın Kurumu'nun resmî KSA Qur'an TV kanalı YouTube'un gelişmiş
 * gizlilik oynatıcısıyla (youtube-nocookie.com); oynatıcı ancak "Canlı yayını göster"e dokununca yüklenir (kaaba.ok, telefonda
 * kalır), görüntü YouTube'dan doğrudan gelir. Oynatıcı sitedeki /kabe-canli/oynatici/ sayfasında (video kimliği orada güncellenir). Cuma hutbesi: Diyanet'in kendi sayfası (metin kopyalanmaz).
 */
object Kaaba {
    const val CHANNEL = "UCos52azQNBgW63_9uDJoPDA"
    const val YOUTUBE = "https://www.youtube.com/channel/$CHANNEL/live"
    /** Medine (26 Aralık 2026, Ramazan rakip analizi #17): aynı kurumun Saudi Sunnah TV kanalı (sitedeki kaaba.json medina) */
    const val CHANNEL_MEDINA = "UCROKYPep-UuODNwyipe6JMw"
    const val YOUTUBE_MEDINA = "https://www.youtube.com/channel/$CHANNEL_MEDINA/live"
    const val PLAYER_MEDINA = "https://time.bumba.tr/kabe-canli/oynatici-medine/"
    val MECCA: ZoneId = ZoneId.of("Asia/Riyadh")
    private const val BASE = "https://dinhizmetleri.diyanet.gov.tr/kategoriler/yayinlarimiz/hutbeler/"

    /** Hutbe sayfaları: dil kodu, dilin kendi adı, adres (sitedeki KHUTBA ile aynı) */
    data class Khutba(val id: String, val name: String, val url: String)
    val KHUTBA = listOf(
        Khutba("tr", "Türkçe", BASE + "t%C3%BCrk%C3%A7e"),
        Khutba("en", "English", BASE + "english-(ingilizce)"),
        Khutba("ar", "العربية", BASE + "%D8%B9%D8%B1%D8%A8%D9%8A-(arap%C3%A7a)"),
    )
    const val ARCHIVE = BASE + "hutbe-ar%C5%9Fivi"

    /** Arayüz diline göre ilk hutbe sayfası: tr/az Türkçe, ar/ur/fa Arapça, öbürleri İngilizce */
    fun main(lang: String): Khutba = KHUTBA[if (lang in setOf("tr", "az")) 0 else if (lang in setOf("ar", "ur", "fa")) 2 else 1]

    /** Oynatıcı sayfası sitede (betiksiz, dizinlenmez): YouTube kanal adresiyle gömmeyi oynatmadığı için video kimliğiyle gömer;
     *  yayın yeniden başlayıp kimlik değişince uygulama güncellemesi gerekmez (src/data/kaaba.json, site yayınıyla) */
    const val PLAYER = "https://time.bumba.tr/kabe-canli/oynatici/"

    var allowed: Boolean
        get() = Prefs.store.getBoolean("kaaba.ok", false)
        set(v) = Prefs.store.edit().putBoolean("kaaba.ok", v).apply()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun KaabaPlayer(url: String) {
    androidx.compose.runtime.key(url) { AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AColor.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = true
                webChromeClient = WebChromeClient()
                loadUrl(url)
            }
        },
        onRelease = { it.destroy() },
        modifier = Modifier.fillMaxSize(),
    ) }
}

@Composable
fun KaabaScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = Theme.c
    val lang = Strings.lang
    val main = Kaaba.main(lang)
    var ok by remember { mutableStateOf(Kaaba.allowed) }
    var medina by remember { mutableStateOf(false) }
    val now = rememberNow()
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    Column(Modifier.fillMaxSize()) {
        SubBar(L("kaaba.h1"), onBack, showTitle = false)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AppCard {
                SectionTitle(L(if (medina) "kaaba.liveHeadingMedina" else "kaaba.liveHeading"))
                SoftSegmentedRow(Modifier.fillMaxWidth()) {
                    SoftSegment(!medina, { medina = false }) { Text(L("kaaba.mecca"), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                    SoftSegment(medina, { medina = true }) { Text(L("kaaba.medina"), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(if (ok) Color.Black else c.surface2),
                    contentAlignment = Alignment.Center) {
                    if (ok) KaabaPlayer(if (medina) Kaaba.PLAYER_MEDINA else Kaaba.PLAYER)
                    else Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(L("kaaba.blocked"), color = c.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                        RoundButton(L("kaaba.show"), prominent = true) { Kaaba.allowed = true; ok = true }
                    }
                }
                Text(L(if (medina) "kaaba.sourceMedina" else "kaaba.source"), color = c.muted, fontSize = 13.sp)
                Text(L("kaaba.ytLink"), Modifier.clickable { open(if (medina) Kaaba.YOUTUBE_MEDINA else Kaaba.YOUTUBE) }, color = c.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(L("kaaba.offline"), color = c.muted, fontSize = 13.sp)
            }
            AppCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(L("kaaba.meccaTime"), Modifier.weight(1f), color = c.muted, fontSize = 15.sp)
                    val z = now.atZone(Kaaba.MECCA)
                    Text(listOf(Fmt.bare(z), Fmt.ampm(z)).filter { it.isNotEmpty() }.joinToString(" "), color = c.text, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            AppCard {
                SectionTitle(L("kaaba.fridayHeading"))
                Text(L("kaaba.khutbaText"), color = c.text, fontSize = 15.sp)
                RoundButton("${L("kaaba.khutbaLink")} (${main.name})", prominent = true, modifier = Modifier.fillMaxWidth()) { open(main.url) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Kaaba.KHUTBA.filter { it.id != main.id }.forEach { k ->
                        Text(k.name, Modifier.clickable { open(k.url) }.padding(vertical = 6.dp), color = c.accent, fontSize = 15.sp)
                    }
                    Text(L("kaaba.khutbaArchive"), Modifier.clickable { open(Kaaba.ARCHIVE) }.padding(vertical = 6.dp), color = c.accent, fontSize = 15.sp)
                }
                Text(L("kaaba.meccaKhutba"), color = c.muted, fontSize = 13.sp)
            }
        }
    }
}
