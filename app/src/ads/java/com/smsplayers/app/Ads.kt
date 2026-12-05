package com.smsplayers.app

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Play (reklamlı) sürümü: Google AdMob + UMP onay formu. Reklamlar yalnızca kullanıcı onayı
 * (gerekiyorsa) alındıktan sonra istenir; Android TV'de reklam gösterilmez.
 */
object Ads {
    /** AdMob başlatıldı ve reklam istenebilir. */
    var ready by mutableStateOf(false)
        private set

    fun init(activity: Activity) {
        // Reklam kurulumundaki herhangi bir sorun uygulamayı çökertmemeli
        try {
            val info = UserMessagingPlatform.getConsentInformation(activity)
            info.requestConsentInfoUpdate(
                activity,
                ConsentRequestParameters.Builder().build(),
                {
                    try {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { start(activity, info) }
                    } catch (_: Throwable) {
                    }
                },
                { runCatching { start(activity, info) } }
            )
            start(activity, info) // önceki oturumda onay alınmışsa hemen
        } catch (_: Throwable) {
        }
    }

    private fun start(ctx: Context, info: ConsentInformation) {
        if (info.canRequestAds() && !ready) {
            try {
                MobileAds.initialize(ctx)
                ready = true
            } catch (_: Throwable) {
            }
        }
    }

    /** AB kullanıcıları için "Reklam gizlilik seçenekleri" gerekli mi? */
    fun privacyOptionsRequired(activity: Activity): Boolean =
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }
}

@Composable
fun AdBanner(show: Boolean, modifier: Modifier = Modifier) {
    if (!show || !Ads.ready) return
    AndroidView(
        modifier = modifier.fillMaxWidth().heightIn(min = 50.dp),
        factory = { ctx ->
            try {
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = BuildConfig.ADMOB_BANNER_ID
                    loadAd(AdRequest.Builder().build())
                }
            } catch (_: Throwable) {
                android.view.View(ctx)
            }
        }
    )
}
