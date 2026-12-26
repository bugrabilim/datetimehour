package tr.bumba.time

import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition

/**
 * Hava ve gökyüzü simgeleri (27 Aralık 2026, patronun kararı, soru 130: emoji yok, hareketli hava simgeleri). Kaynak
 * Meteocons (Bas Milius, MIT), mobile/shared/meteocons/gen-meteocons.mjs: Lottie `res/raw/mc_<ad>.json`, widget ve
 * hareketsiz durum için `res/drawable-nodpi/mc_<ad>.png`. Adlar iOS'taki Meteocons ile aynı.
 */
object Meteocons {
    private val raws = HashMap<String, Int>()
    private val pngs = HashMap<String, Int>()

    private fun id(name: String, type: String, cache: HashMap<String, Int>): Int = cache.getOrPut(name) {
        runCatching { val c = Strings.appContext; c.resources.getIdentifier("mc_$name", type, c.packageName) }.getOrDefault(0)
    }

    fun raw(name: String): Int = id(name, "raw", raws)
    fun png(name: String): Int = id(name, "drawable", pngs)
    fun has(name: String): Boolean = raw(name) != 0
}

/** Hareketli simge; telefonda animasyonlar kapalıysa (erişilebilirlik ya da geliştirici ayarı) durağan görsel */
@Composable
fun MeteoIcon(name: String, size: Dp, label: String? = null, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val still = remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    // Meteocons çizimi kutusunun ortasındaki ~%70'lik alanda; yer kaplamadan 1,35 kat büyütülür ki öbür simgelerle aynı boyda görünsün
    val m = modifier.size(size).graphicsLayer(scaleX = 1.35f, scaleY = 1.35f).semantics { if (label != null) contentDescription = label }
    if (still) {
        Image(painterResource(Meteocons.png(name)), contentDescription = label, modifier = m)
        return
    }
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(Meteocons.raw(name)))
    LottieAnimation(composition, iterations = LottieConstants.IterateForever, modifier = m)
}

/**
 * Geri sayım ve grup simgeleri (27 Aralık 2026, emoji yok): kayıtta ve sunucuda eski emoji kodu durur (iOS, iCloud ve
 * sunucudaki izinli liste aynı kalsın diye), ekranda iki tonlu simge çizilir.
 */
object EventIcons {
    private val map = linkedMapOf(
        "⏳" to "hourglass", "🎂" to "party", "🎉" to "sparkles", "✈️" to "globe", "🏖️" to "beach", "🎓" to "cap",
        "💍" to "love_letter", "❤️" to "heart", "🎄" to "snowman", "🌙" to "moon", "⚽" to "medal", "📚" to "books",
        "💼" to "calendar", "🏥" to "bell", "👶" to "people", "🎁" to "gift", "⭐" to "star", "🏠" to "pin",
        "🎵" to "music", "🕌" to "mosque",
    )
    fun name(code: String): String = map[code] ?: "hourglass"
}

/** Geri sayım ya da grup simgesi (kayıttaki kod → iki tonlu simge) */
@Composable
fun EventIcon(code: String, size: Dp, color: androidx.compose.ui.graphics.Color = Theme.c.accent) = DuoIcon(EventIcons.name(code), size, color)

/** Ay evresi simgesi (0 yeni ay … 4 dolunay … 7; Meteocons) */
@Composable
fun MoonPhaseIcon(index: Int, size: Dp) = MeteoIcon("moon_${((index % 8) + 8) % 8}", size)
