package com.compofelice.pupdoku.ads

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.compofelice.pupdoku.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/** AdMob units: debug builds always use Google test units; release falls back to them for any unit not set yet. */
object AdConfig {
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    private fun pick(live: String, test: String) = if (BuildConfig.DEBUG || live.isBlank()) test else live
    val bannerUnit = pick(BuildConfig.ADMOB_BANNER, TEST_BANNER)
    val interstitialUnit = pick(BuildConfig.ADMOB_INTERSTITIAL, TEST_INTERSTITIAL)
    val rewardedUnit = pick(BuildConfig.ADMOB_REWARDED, TEST_REWARDED)

    /** The iOS "humane ads" pacing: never during a puzzle, 5-win grace, then at most 1 per 3 wins and 3 minutes. */
    const val GRACE_WINS = 5
    const val EVERY_N_WINS = 3
    const val MIN_INTERVAL_MS = 180_000L
}

/** Consent (UMP) then Mobile Ads; rewarded hints, sparse interstitials between puzzles. Port of iOS AdManager. */
class AdManager(context: Context, private val scope: CoroutineScope) {
    private val app = context.applicationContext
    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(app)
    private val sdkStarted = AtomicBoolean(false)

    var isStarted by mutableStateOf(false); private set
    var rewarded: RewardedAd? by mutableStateOf(null); private set
    private var interstitial: InterstitialAd? = null
    private var loadingRewarded = false
    private var loadingInterstitial = false
    private var lastInterstitialAt = 0L
    private var lastInterstitialWin = 0

    val rewardedReady get() = rewarded != null

    /** Call after onboarding, from the foreground activity. */
    fun start(activity: Activity) {
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder().setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G).build(),
        )
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { startSdkIfAllowed() } },
            { startSdkIfAllowed() })
        startSdkIfAllowed()
    }

    private fun startSdkIfAllowed() {
        if (!consent.canRequestAds() || !sdkStarted.compareAndSet(false, true)) return
        MobileAds.initialize(app) {
            isStarted = true
            loadRewarded()
            loadInterstitial()
        }
    }

    /** EU/UK users get a Privacy choices entry in Settings. */
    val privacyOptionsRequired get() = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    fun showPrivacyOptions(activity: Activity) = UserMessagingPlatform.showPrivacyOptionsForm(activity) {}

    private fun retry(block: () -> Unit) { scope.launch { delay(30_000); block() } }

    private fun loadRewarded() {
        if (!isStarted || rewarded != null || loadingRewarded) return
        loadingRewarded = true
        RewardedAd.load(app, AdConfig.rewardedUnit, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { loadingRewarded = false; rewarded = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { loadingRewarded = false; retry(::loadRewarded) }
        })
    }

    /** [onDone] gets true only if the player watched to the end. */
    fun showRewarded(activity: Activity, onDone: (Boolean) -> Unit) {
        val ad = rewarded ?: run { loadRewarded(); onDone(false); return }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { rewarded = null; onDone(earned); loadRewarded() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { rewarded = null; onDone(false); loadRewarded() }
        }
        ad.show(activity) { earned = true }
    }

    private fun loadInterstitial() {
        if (!isStarted || interstitial != null || loadingInterstitial) return
        loadingInterstitial = true
        InterstitialAd.load(app, AdConfig.interstitialUnit, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { loadingInterstitial = false; interstitial = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { loadingInterstitial = false; retry(::loadInterstitial) }
        })
    }

    /** Between puzzles only. Applies grace/frequency/rate gates and the ad-free entitlements. */
    fun maybeShowInterstitial(activity: Activity, totalWins: Int, adFree: Boolean) {
        if (adFree || totalWins < AdConfig.GRACE_WINS) return
        if (totalWins - lastInterstitialWin < AdConfig.EVERY_N_WINS) return
        if (lastInterstitialAt > 0 && System.currentTimeMillis() - lastInterstitialAt < AdConfig.MIN_INTERVAL_MS) return
        val ad = interstitial ?: run { loadInterstitial(); return }
        lastInterstitialAt = System.currentTimeMillis()
        lastInterstitialWin = totalWins
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { interstitial = null; loadInterstitial() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { interstitial = null; loadInterstitial() }
        }
        ad.show(activity)
    }
}

/** Null in previews; screens hide ad buttons without it. */
val LocalAds = staticCompositionLocalOf<AdManager?> { null }

/**
 * Anchored adaptive banner (Home only, never on the board). Hides itself after a failed load and retries
 * with backoff (30s, 1m, 2m, 5m), per the portfolio banner rules, so no empty band is left behind.
 */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    val ads = LocalAds.current ?: return
    if (!ads.isStarted) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth.value.toInt()
        AndroidView(
            factory = { ctx ->
                AdView(ctx).apply {
                    adUnitId = AdConfig.bannerUnit
                    setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, width))
                    val view = this
                    var attempt = 0
                    adListener = object : AdListener() {
                        override fun onAdLoaded() { attempt = 0; view.visibility = View.VISIBLE }
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            view.visibility = View.GONE
                            val waits = longArrayOf(30_000, 60_000, 120_000, 300_000)
                            if (attempt < waits.size) {
                                val wait = waits[attempt++]
                                view.postDelayed({ view.loadAd(AdRequest.Builder().build()) }, wait)
                            }
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            },
            onRelease = { it.destroy() },
        )
    }
}
