package tr.bumba.time

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Uygulamanın ikinci açılışında Google Play'in yıldız ve yorum penceresi (28 Aralık 2026, patronun isteği; iPhone'da
 * App Store penceresi, `ReviewPrompt.swift`). Bir kez denenir (`review.asked`); pencereyi gösterip göstermemek Play'in
 * kararıdır (kota). Kurulum sürerken ve bildirim izni açıklaması açıkken beklenir.
 */
object ReviewPrompt {
    private var counted = false
    /** Açılışta başka bir izin açıklaması açıkken puanlama penceresi üstüne binmesin */
    var primerOpen by mutableStateOf(false)

    fun due(): Boolean {
        val sp = Prefs.store
        if (!counted) {
            counted = true
            sp.edit().putInt("review.launches", sp.getInt("review.launches", 0) + 1).apply()
        }
        return !sp.getBoolean("review.asked", false) && !Onboarding.pending && sp.getInt("review.launches", 0) >= 2
    }
}

@Composable
fun AskReviewOnce() {
    // Robolectric ekran görüntülerinde Play hizmeti yok
    if (Build.FINGERPRINT == "robolectric") return
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (!ReviewPrompt.due()) return@LaunchedEffect
        delay(3000)
        snapshotFlow { ReviewPrompt.primerOpen }.first { !it }
        val activity = context.findActivity() ?: return@LaunchedEffect
        Prefs.store.edit().putBoolean("review.asked", true).apply()
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { task ->
                if (task.isSuccessful) runCatching { manager.launchReviewFlow(activity, task.result) }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
