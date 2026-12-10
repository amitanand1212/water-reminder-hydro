package com.wateralarms.waterreminder.rating

import com.wateralarms.waterreminder.ads.AppOpenAds
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.android.play.core.review.ReviewManagerFactory
import com.wateralarms.waterreminder.data.Dates
import com.wateralarms.waterreminder.data.Storage
import com.wateralarms.waterreminder.data.StorageKeys
import kotlinx.serialization.Serializable

/**
 * Gentle "rate us" prompt. Stored apart from app data so it survives Log Out —
 * once a user has rated, we never ask again.
 */
object Rating {
    private const val DAYS_BEFORE_PROMPT = 3
    private const val DAYS_BETWEEN_PROMPTS = 3

    @Serializable
    data class State(
        val usageDays: List<String> = emptyList(),
        val hasRated: Boolean = false,
        val lastPromptDateKey: String? = null,
    )

    private fun storage(context: Context) = Storage(context.applicationContext)

    private fun load(context: Context) = storage(context).load(StorageKeys.RATING, State())

    private fun save(context: Context, state: State) = storage(context).save(StorageKeys.RATING, state)

    /** Record that the app was used today. Distinct days, not sessions. */
    fun recordAppUsage(context: Context) {
        val today = Dates.todayKey()
        val state = load(context)
        if (today !in state.usageDays) {
            save(context, state.copy(usageDays = (state.usageDays + today).takeLast(14)))
        }
    }

    private fun shouldPrompt(state: State): Boolean {
        if (state.hasRated) return false
        if (state.usageDays.size < DAYS_BEFORE_PROMPT) return false
        val last = state.lastPromptDateKey ?: return true
        return Dates.daysBetween(last, Dates.todayKey()) >= DAYS_BETWEEN_PROMPTS
    }

    /** Self-gated by the 3-day / cooldown / already-rated rules — safe to call often. */
    fun maybeAskForRating(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        val state = load(activity)
        if (!shouldPrompt(state)) return
        save(activity, state.copy(lastPromptDateKey = Dates.todayKey()))

        AlertDialog.Builder(activity)
            .setTitle("Enjoying Hydro? 💙")
            .setMessage("You've been staying hydrated for a few days! Would you mind leaving us a quick rating?")
            .setNegativeButton("Not now", null)
            .setPositiveButton("Rate Hydro ⭐") { _, _ ->
                save(activity, load(activity).copy(hasRated = true))
                openStoreReview(activity)
            }
            .setCancelable(true)
            .show()
    }

    private fun openStoreReview(activity: Activity) {
        AppOpenAds.skipNextResume = true
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                manager.launchReviewFlow(activity, task.result)
            } else {
                openStoreListing(activity)
            }
        }
    }

    private fun openStoreListing(activity: Activity) {
        val pkg = activity.packageName
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (_: ActivityNotFoundException) {
            try {
                activity.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")),
                )
            } catch (_: ActivityNotFoundException) {
            }
        }
    }
}
