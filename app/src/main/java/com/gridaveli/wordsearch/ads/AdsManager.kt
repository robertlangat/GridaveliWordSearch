package com.gridaveli.wordsearch.ads

import android.app.Activity
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.gridaveli.wordsearch.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean

/** Ad unit IDs: Google test units in debug builds, gradle.properties values in release. */
object AdIds {
    val banner: String = BuildConfig.ADMOB_BANNER_ID
    val interstitial: String = BuildConfig.ADMOB_INTERSTITIAL_ID
    val rewarded: String = BuildConfig.ADMOB_REWARDED_ID
}

/**
 * AdMob + Google UMP consent.
 *  - Consent is gathered first (GDPR/EEA, UK, Swiss and US state rules); no ad is
 *    requested until UMP says [ConsentInformation.canRequestAds].
 *  - Banner: bottom of Home and Play screens.
 *  - Interstitial: only between levels, never before level 3 is completed, at most
 *    once every 3 completed levels and 3 minutes.
 *  - Rewarded (optional): watch an ad to earn one Letter Trail hint when you have none.
 * If ads can't load (offline, no fill, no consent) the game simply continues.
 */
class AdsManager(private val activity: Activity) {
    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(activity)
    private val started = AtomicBoolean(false)

    var canShowAds by mutableStateOf(false)
        private set
    var privacyOptionsRequired by mutableStateOf(false)
        private set
    var rewardedReady by mutableStateOf(false)
        private set
    val rewardedEnabled get() = AdIds.rewarded.isNotBlank()

    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var levelsSinceInterstitial = 0
    private var lastInterstitialAt = 0L

    /** Call once from Activity.onCreate. Shows the consent form when the player's region requires it. */
    fun gatherConsentAndInit() {
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            activity, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    initIfAllowed()
                }
            },
            { error ->
                Log.w(TAG, "Consent info update failed: ${error.message}")
                initIfAllowed()
            },
        )
        // Consent from a previous session may already allow ads.
        initIfAllowed()
    }

    private fun initIfAllowed() {
        privacyOptionsRequired =
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consent.canRequestAds() || !started.compareAndSet(false, true)) return
        Thread {
            MobileAds.initialize(activity.applicationContext) {}
            activity.runOnUiThread {
                canShowAds = true
                loadInterstitial()
                loadRewarded()
            }
        }.start()
    }

    /** "Privacy & ad choices" in Settings (shown only where UMP requires it). */
    fun showPrivacyOptions() {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
            initIfAllowed()
        }
    }

    private fun loadInterstitial() {
        if (!canShowAds || AdIds.interstitial.isBlank() || interstitial != null) return
        InterstitialAd.load(activity, AdIds.interstitial, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
            override fun onAdFailedToLoad(error: LoadAdError) {
                interstitial = null
                Log.i(TAG, "Interstitial not loaded: ${error.message}")
            }
        })
    }

    /** Called when the player moves to the next level. Runs [then] after the ad (or immediately). */
    fun onLevelAdvance(completedLevel: Int, then: () -> Unit) {
        levelsSinceInterstitial++
        val ad = interstitial
        val now = SystemClock.elapsedRealtime()
        val eligible = canShowAds && ad != null && completedLevel >= 3 &&
            levelsSinceInterstitial >= 3 && (lastInterstitialAt == 0L || now - lastInterstitialAt >= 180_000L)
        if (!eligible || ad == null) {
            then()
            loadInterstitial()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                loadInterstitial()
                then()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitial = null
                loadInterstitial()
                then()
            }
        }
        levelsSinceInterstitial = 0
        lastInterstitialAt = now
        ad.show(activity)
    }

    private fun loadRewarded() {
        if (!canShowAds || !rewardedEnabled || rewarded != null) return
        RewardedAd.load(activity, AdIds.rewarded, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { rewarded = ad; rewardedReady = true }
            override fun onAdFailedToLoad(error: LoadAdError) {
                rewarded = null; rewardedReady = false
                Log.i(TAG, "Rewarded not loaded: ${error.message}")
            }
        })
    }

    /** Shows a rewarded ad; [onReward] runs only if the player watched it to the end. */
    fun showRewarded(onReward: () -> Unit, onUnavailable: () -> Unit) {
        val ad = rewarded
        if (ad == null) {
            onUnavailable()
            loadRewarded()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewarded = null; rewardedReady = false
                loadRewarded()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewarded = null; rewardedReady = false
                loadRewarded()
                onUnavailable()
            }
        }
        ad.show(activity) { _ -> onReward() }
    }

    private companion object { const val TAG = "Ads" }
}

/** Anchored adaptive banner. Takes no space when ads are unavailable. */
@Composable
fun AdBanner(ads: AdsManager, modifier: Modifier = Modifier) {
    if (!ads.canShowAds || AdIds.banner.isBlank()) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value.toInt()
        key(widthDp) {
            val adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(
                androidx.compose.ui.platform.LocalContext.current, widthDp,
            )
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(adSize.height.dp),
                factory = { ctx ->
                    AdView(ctx).apply {
                        setAdSize(adSize)
                        adUnitId = AdIds.banner
                        loadAd(AdRequest.Builder().build())
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}
