package com.wateralarms.waterreminder

import com.wateralarms.waterreminder.ads.AppOpenAds
import android.os.SystemClock
import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.wateralarms.waterreminder.ads.Ads
import com.wateralarms.waterreminder.notifications.Reminders
import com.wateralarms.waterreminder.rating.Rating
import com.wateralarms.waterreminder.ui.HydroNavHost
import com.wateralarms.waterreminder.ui.components.TourPrefs
import com.wateralarms.waterreminder.ui.theme.HydroTheme
import com.wateralarms.waterreminder.update.AppUpdater
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.util.Calendar

class MainActivity : ComponentActivity() {

    private val store by lazy { HydroApplication.store(this) }
    private val openHome = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val handler = Handler(Looper.getMainLooper())
    private var pendingPermissionResult: ((Boolean) -> Unit)? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            pendingPermissionResult?.invoke(granted && Reminders.notificationsAllowed(this))
            pendingPermissionResult = null
        }

    private val updateLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            AppUpdater.onFlowResult(result.resultCode)
        }

    /** If a newer version is on Play, open Play's update screen instead of ads or prompts. */
    private fun checkForUpdate(coldStart: Boolean) {
        AppUpdater.check(this, updateLauncher, coldStart) {
            releaseSplash() // also cancels a pending splash app-open ad
            AppOpenAds.skipNextResume = true // no ad when coming back from Play
        }
    }

    /** Resolve whether reminders may be posted, asking on Android 13+ if needed. */
    private fun requestNotifications(onResult: (Boolean) -> Unit) {
        if (Reminders.notificationsAllowed(this)) return onResult(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingPermissionResult = onResult
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onResult(false)
        }
    }

    // "Today" only advances when the store re-evaluates it — on resume and just
    // after midnight — so an app left open overnight doesn't show yesterday.
    private val midnightTick = object : Runnable {
        override fun run() {
            store.rollOverDay()
            scheduleMidnight()
        }
    }

    private fun scheduleMidnight() {
        handler.removeCallbacks(midnightTick)
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }
        handler.postDelayed(midnightTick, next.timeInMillis - now.timeInMillis)
    }

    // ── App open ads ──
    // Cold start: the splash stays up (max SPLASH_AD_TIMEOUT_MS) while consent
    // resolves and an ad loads, then the ad is shown over the app.
    // Warm start: an ad is shown when returning after MIN_AWAY_MS in the background.
    private var keepSplash = true
    private var waitingForSplashAd = false
    private var openedFromReminder = false
    private var backgroundedAt = 0L
    private var isColdStart = true

    /** No ads for someone still onboarding, on the first-run tour, or opening a reminder to log water. */
    private fun appOpenAllowed() =
        AppOpenAds.enabled && store.state.value.user?.onboardingComplete == true && !openedFromReminder &&
            !TourPrefs.isPending(this) // never cover the first-run tour

    private fun releaseSplash() {
        keepSplash = false
        waitingForSplashAd = false
    }

    private fun startAdsOnColdStart() {
        val showOnLaunch = appOpenAllowed()
        if (showOnLaunch) {
            waitingForSplashAd = true
            handler.postDelayed(::releaseSplash, SPLASH_AD_TIMEOUT_MS)
        } else {
            releaseSplash()
        }
        Ads.initializeWithConsent(this) {
            AppOpenAds.load(this) {
                if (waitingForSplashAd && !isFinishing && !AppUpdater.inProgress) {
                    releaseSplash()
                    AppOpenAds.show(this)
                }
            }
        }
    }

    private fun maybeShowAppOpenOnResume() {
        val away = backgroundedAt > 0 && SystemClock.elapsedRealtime() - backgroundedAt >= MIN_AWAY_MS
        backgroundedAt = 0
        if (AppOpenAds.skipNextResume) {
            AppOpenAds.skipNextResume = false
            return
        }
        if (away && appOpenAllowed() && !AppOpenAds.isShowing && !AppUpdater.inProgress) AppOpenAds.show(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { keepSplash }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )

        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            HydroTheme {
                HydroNavHost(store, ::requestNotifications, openHome)
            }
        }

        if (savedInstanceState == null) {
            startAdsOnColdStart()
            // Track usage and, once used on 3+ days, gently ask for a rating —
            // but never stacked on top of an ad.
            Rating.recordAppUsage(this)
            handler.postDelayed({
                if (!AppOpenAds.isShowing && !AppUpdater.inProgress) Rating.maybeAskForRating(this)
            }, 4000)
        } else {
            releaseSplash()
            Ads.initializeWithConsent(this)
        }

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                store.rollOverDay()
                // Re-arm in case "Alarms & reminders" was just granted in Settings.
                Reminders.schedule(this@MainActivity, store.state.value.settings.notifications)
                scheduleMidnight()
                maybeShowAppOpenOnResume()
                openedFromReminder = false
                // Cold start offers any new version; later resumes only finish an
                // update already accepted (or offer one the user hasn't declined).
                checkForUpdate(coldStart = isColdStart)
                isColdStart = false
            }

            override fun onStop(owner: LifecycleOwner) {
                handler.removeCallbacks(midnightTick)
                // The ad's own activity stops ours too; that isn't "leaving the app".
                if (!AppOpenAds.isShowing) backgroundedAt = SystemClock.elapsedRealtime()
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(Reminders.EXTRA_OPEN_HOME, false) == true) {
            intent.removeExtra(Reminders.EXTRA_OPEN_HOME)
            openedFromReminder = true
            openHome.tryEmit(Unit)
        }
    }

    private companion object {
        const val SPLASH_AD_TIMEOUT_MS = 3500L
        const val MIN_AWAY_MS = 30_000L
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
