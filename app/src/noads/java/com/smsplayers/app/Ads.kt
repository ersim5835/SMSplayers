package com.smsplayers.app

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Reklamsız sürümler (full / pro): reklam kodu pakete girmez. */
object Ads {
    val ready: Boolean = false
    fun init(activity: Activity) {}
    fun privacyOptionsRequired(activity: Activity): Boolean = false
    fun showPrivacyOptions(activity: Activity) {}
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun AdBanner(show: Boolean, modifier: Modifier = Modifier) {}
