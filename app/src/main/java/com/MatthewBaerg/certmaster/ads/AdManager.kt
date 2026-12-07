package com.MatthewBaerg.certmaster.ads

import android.app.Activity
import android.app.Application
import android.os.SystemClock
import com.MatthewBaerg.certmaster.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Interstitial ads for free users. Asks for ad consent first where the law
 * requires it (Google's User Messaging Platform, configured in AdMob under
 * Privacy & messaging), and never shows two ads within [MIN_GAP_MS].
 */
class AdManager(private val app: Application, private val scope: CoroutineScope) {
    private val started = AtomicBoolean(false)
    private var interstitial: InterstitialAd? = null
    private var loading = false
    private var lastShownAt = 0L

    private val _privacyOptionsRequired = MutableStateFlow(false)
    /** True when the user must be offered a way to change their ad consent (shown in Settings). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    fun gatherConsentAndStart(activity: Activity, isPro: () -> Boolean) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    _privacyOptionsRequired.value =
                        info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    if (info.canRequestAds()) startAds(isPro)
                }
            },
            { if (info.canRequestAds()) startAds(isPro) },
        )
        // Consent from a previous session lets ads start straight away.
        if (info.canRequestAds()) startAds(isPro)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { }
    }

    private fun startAds(isPro: () -> Boolean) {
        if (!started.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            MobileAds.initialize(app) { }
            withContext(Dispatchers.Main) { if (!isPro()) preload() }
        }
    }

    fun preload() {
        if (!started.get() || interstitial != null || loading) return
        loading = true
        InterstitialAd.load(app, BuildConfig.ADMOB_INTERSTITIAL_ID, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                interstitial = ad
                loading = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                interstitial = null
                loading = false
            }
        })
    }

    /** Shows an ad if one is ready and it's been long enough, then runs [then]. */
    fun showIfReady(activity: Activity, isPro: Boolean, then: () -> Unit) {
        val ad = interstitial
        val now = SystemClock.elapsedRealtime()
        if (isPro || ad == null || (lastShownAt != 0L && now - lastShownAt < MIN_GAP_MS)) {
            if (!isPro) preload()
            then()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                preload()
                then()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitial = null
                preload()
                then()
            }
        }
        lastShownAt = now
        ad.show(activity)
    }

    private companion object {
        const val MIN_GAP_MS = 90_000L
    }
}
