package com.wateralarms.waterreminder

import android.app.Application
import android.content.Context
import com.wateralarms.waterreminder.data.HydrationStore
import com.wateralarms.waterreminder.data.Storage
import com.wateralarms.waterreminder.notifications.Reminders

class HydroApplication : Application() {
    val store: HydrationStore by lazy { HydrationStore(Storage(this)) }

    override fun onCreate() {
        super.onCreate()
        Reminders.ensureChannel(this)
        // Re-arm on every start. Covers the first launch after updating from the
        // Expo build, whose scheduled alarms pointed at classes that no longer exist.
        Reminders.schedule(this, store.state.value.settings.notifications)
    }

    companion object {
        fun store(context: Context): HydrationStore =
            (context.applicationContext as HydroApplication).store
    }
}
