package com.wateralarms.waterreminder.update

import android.app.Activity
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Google Play "immediate" in-app updates: when a newer version is live on Play,
 * opening the app shows Play's full-screen update page; one tap downloads and
 * installs it, and the app restarts on the new version.
 *
 * Only works for installs that came from Google Play (debug builds simply find
 * no update). A user who declines is asked again on the next cold start, not on
 * every resume, so they are never trapped in a loop of update prompts.
 */
object AppUpdater {
    private const val TAG = "update"

    /** True while Play's update screen is (about to be) on top of the app. */
    var inProgress = false
        private set

    private var declinedThisSession = false

    /**
     * Check Play for an update and start the immediate flow if there is one.
     * [onStarting] runs just before Play's screen opens, so the caller can
     * hold back ads and other prompts.
     */
    fun check(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        coldStart: Boolean,
        onStarting: () -> Unit,
    ) {
        if (coldStart) declinedThisSession = false
        if (inProgress) return
        val manager = AppUpdateManagerFactory.create(activity)
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener
                val availability = info.updateAvailability()
                // An update the user already accepted must be finished, even after a resume.
                val resume = availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                val fresh = availability == UpdateAvailability.UPDATE_AVAILABLE &&
                    info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) &&
                    !declinedThisSession
                if (!resume && !fresh) return@addOnSuccessListener
                inProgress = true
                onStarting()
                val started = runCatching {
                    manager.startUpdateFlowForResult(
                        info,
                        launcher,
                        AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(),
                    )
                }.getOrElse { Log.w(TAG, "start failed: ${it.message}"); false }
                if (!started) inProgress = false
            }
            .addOnFailureListener { Log.w(TAG, "update check failed: ${it.message}") }
    }

    /** Result of Play's update screen. Success restarts the app, so we only see cancel/failure here. */
    fun onFlowResult(resultCode: Int) {
        inProgress = false
        if (resultCode != Activity.RESULT_OK) {
            Log.i(TAG, "update not taken (result $resultCode)")
            declinedThisSession = true
        }
    }
}
