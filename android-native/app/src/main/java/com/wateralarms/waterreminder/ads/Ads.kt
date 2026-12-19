package com.wateralarms.waterreminder.ads

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.wateralarms.waterreminder.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicBoolean

// ── AdMob configuration ────────────────────────────────────────────────────
// Debug builds ALWAYS use Google's test units, so local development can never
// generate invalid traffic. Set USE_REAL_ADS = false while a build is out on a
// closed-testing track (testers clicking real ads counts as invalid traffic).
private const val USE_REAL_ADS = true

private const val REAL_BANNER_AD_UNIT_ID = "ca-app-pub-7760368408975742/7161821631"
private const val REAL_NATIVE_AD_UNIT_ID = "ca-app-pub-7760368408975742/3274078635" // "native main"

// Create an "App open" ad unit in AdMob (Apps → Hydro → Ad units → Add ad unit)
// and paste its ID here. While it is blank, release builds show no app-open ads.
private const val REAL_APP_OPEN_AD_UNIT_ID = ""

private const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
private const val TEST_APP_OPEN_AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"
private const val TEST_NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
// ───────────────────────────────────────────────────────────────────────────

internal const val TAG = "ads"
private val mainHandler = Handler(Looper.getMainLooper())

/**
 * Retry delays after a failed ad load: 30s, 1m, 2m, 4m, 8m, then every 10m.
 * No fill (code 3) is normal and comes and goes, so we keep trying, but
 * slowly, as Google asks, instead of hammering the server or giving up.
 */
internal class RetryBackoff {
    private var attempt = 0
    fun nextDelayMs(): Long = minOf(30_000L shl minOf(attempt++, 5), 10 * 60_000L)
    fun reset() { attempt = 0 }
}

/** Run [block] on the main thread after [delayMs], replacing any earlier pending run of [token]. */
internal fun retryLater(token: Any, delayMs: Long, block: () -> Unit) {
    mainHandler.removeCallbacksAndMessages(token)
    mainHandler.postAtTime({ block() }, token, SystemClock.uptimeMillis() + delayMs)
}
private val useRealUnits get() = USE_REAL_ADS && !BuildConfig.DEBUG

object Ads {
    private val started = AtomicBoolean(false)
    private var consentInfo: ConsentInformation? = null

    /** True once consent is resolved, ads may be requested, and the SDK is up. */
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    /**
     * Whether ad requests must be non-personalized. Starts `true` (the safe
     * default) and is narrowed once consent tells us personalization is allowed.
     */
    private val _nonPersonalizedOnly = MutableStateFlow(true)
    val nonPersonalizedOnly: StateFlow<Boolean> = _nonPersonalizedOnly

    /** EEA/UK users must be able to revisit their ad choices from inside the app. */
    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired

    val bannerUnitId: String
        get() = if (useRealUnits) REAL_BANNER_AD_UNIT_ID else TEST_BANNER_AD_UNIT_ID

    val nativeUnitId: String
        get() = if (useRealUnits) REAL_NATIVE_AD_UNIT_ID else TEST_NATIVE_AD_UNIT_ID

    val appOpenUnitId: String
        get() = if (useRealUnits) REAL_APP_OPEN_AD_UNIT_ID else TEST_APP_OPEN_AD_UNIT_ID

    /**
     * Gather consent through Google's UMP SDK (a form is shown only to EEA/UK
     * users who need one), then initialize the Mobile Ads SDK. [onReady] runs
     * once ads may be requested; it is not called if they may not.
     */
    fun initializeWithConsent(activity: Activity, onReady: () -> Unit = {}) {
        if (!started.compareAndSet(false, true)) {
            if (_ready.value) onReady()
            return
        }
        val info = UserMessagingPlatform.getConsentInformation(activity)
        consentInfo = info

        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "consent form: ${error.message}")
                    afterConsent(activity, onReady)
                }
            },
            { error ->
                Log.w(TAG, "consent info update failed: ${error.message}")
                afterConsent(activity, onReady)
            },
        )
        // A returning user's earlier consent is enough to start right away.
        if (info.canRequestAds()) afterConsent(activity, onReady)
    }

    private val sdkStarted = AtomicBoolean(false)

    private fun afterConsent(activity: Activity, onReady: () -> Unit) {
        val info = consentInfo ?: return
        updatePersonalization(activity)
        _privacyOptionsRequired.value =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!info.canRequestAds()) return
        if (!sdkStarted.compareAndSet(false, true)) return
        val app = activity.applicationContext
        Thread {
            MobileAds.initialize(app) {
                activity.runOnUiThread {
                    _ready.value = true
                    onReady()
                }
            }
        }.start()
    }

    /** Re-open the consent form (Profile → Ad Privacy Choices). */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "privacy options: ${error.message}")
            updatePersonalization(activity)
        }
    }

    /**
     * Outside the EEA/UK there is no GDPR consent to honour, so personalization
     * is allowed. Inside it, personalized ads need TCF purposes 1, 3 and 4
     * (store info on device, create and use a personalized ads profile).
     */
    private fun updatePersonalization(context: Context) {
        // UMP writes the IAB TCF keys to the default shared preferences.
        val prefs = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
        val gdprApplies = prefs.getInt("IABTCF_gdprApplies", 0) == 1
        if (!gdprApplies) {
            _nonPersonalizedOnly.value = false
            return
        }
        val purposes = prefs.getString("IABTCF_PurposeConsents", "") ?: ""
        fun granted(purpose: Int) = purposes.length >= purpose && purposes[purpose - 1] == '1'
        _nonPersonalizedOnly.value = !(granted(1) && granted(3) && granted(4))
    }

    fun request(): AdRequest = AdRequest.Builder().apply {
        if (_nonPersonalizedOnly.value) {
            addNetworkExtrasBundle(AdMobAdapter::class.java, Bundle().apply { putString("npa", "1") })
        }
    }.build()
}

/**
 * Full-screen ad shown when the app is opened. Each ad is shown once and a
 * fresh one is requested straight after, so every open gets a new ad.
 */
object AppOpenAds {
    private const val EXPIRY_MS = 4 * 60 * 60 * 1000L // Google: discard after 4h

    private var ad: AppOpenAd? = null
    private var loadedAt = 0L
    private var loading = false
    private val backoff = RetryBackoff()
    var isShowing = false
        private set

    /**
     * Set before the app itself opens another screen (mail, dialer, Settings,
     * Play review) so coming back from it doesn't greet the user with an ad.
     */
    var skipNextResume = false

    val enabled: Boolean get() = Ads.appOpenUnitId.isNotBlank()

    fun isAvailable(): Boolean =
        ad != null && SystemClock.elapsedRealtime() - loadedAt < EXPIRY_MS

    /** Request an ad unless one is ready or on its way. [onLoaded] fires on success. */
    fun load(context: Context, onLoaded: () -> Unit = {}) {
        if (!enabled || !Ads.ready.value || loading || isAvailable()) return
        loading = true
        AppOpenAd.load(
            context.applicationContext,
            Ads.appOpenUnitId,
            Ads.request(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(loaded: AppOpenAd) {
                    ad = loaded
                    loadedAt = SystemClock.elapsedRealtime()
                    loading = false
                    backoff.reset()
                    onLoaded()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                    Log.w(TAG, "app open failed: ${error.code} ${error.message}")
                    // Try again later so the next app open still has an ad.
                    val appContext = context.applicationContext
                    retryLater(this@AppOpenAds, backoff.nextDelayMs()) { load(appContext) }
                }
            },
        )
    }

    /** Show the ready ad, if any; otherwise start loading one for next time. */
    fun show(activity: Activity): Boolean {
        if (isShowing) return false
        val current = ad
        if (current == null || !isAvailable()) {
            ad = null
            load(activity)
            return false
        }
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = finish(activity)

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "app open show failed: ${error.message}")
                finish(activity)
            }
        }
        isShowing = true
        ad = null
        current.show(activity)
        return true
    }

    private fun finish(activity: Activity) {
        isShowing = false
        load(activity) // a fresh ad for the next open
    }
}

/** Anchored adaptive banner, pinned by the caller (above the tab bar). */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    val ready by Ads.ready.collectAsState()
    if (!ready) return
    val nonPersonalizedOnly by Ads.nonPersonalizedOnly.collectAsState()
    val widthDp = LocalConfiguration.current.screenWidthDp
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val adSize = remember(widthDp) {
        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
    }

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Re-create the view when consent changes so the next ad matches it.
        key(nonPersonalizedOnly) {
            val adView = remember {
                val backoff = RetryBackoff()
                AdView(context).apply {
                    setAdSize(adSize)
                    adUnitId = Ads.bannerUnitId
                    adListener = object : AdListener() {
                        override fun onAdLoaded() = backoff.reset()

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            // Code 3 (no fill) is normal for a new unit, not a config problem.
                            Log.w(TAG, "banner failed: ${error.code} ${error.message}")
                            // Without this the slot stays empty until the screen is rebuilt.
                            retryLater(this@apply, backoff.nextDelayMs()) { loadAd(Ads.request()) }
                        }
                    }
                    loadAd(Ads.request())
                }
            }
            // Stop refreshing while the app is in the background.
            DisposableEffect(adView, lifecycle) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> adView.pause()
                        Lifecycle.Event.ON_RESUME -> adView.resume()
                        else -> Unit
                    }
                }
                lifecycle.addObserver(observer)
                onDispose {
                    lifecycle.removeObserver(observer)
                    mainHandler.removeCallbacksAndMessages(adView)
                    adView.destroy()
                }
            }
            AndroidView(factory = { adView })
        }
    }
}
