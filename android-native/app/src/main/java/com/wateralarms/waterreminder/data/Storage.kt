package com.wateralarms.waterreminder.data

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import kotlinx.serialization.json.Json

object StorageKeys {
    const val USER = "hydro:user"
    const val RECORDS = "hydro:records"
    const val STREAK = "hydro:streak"
    const val XP = "hydro:xp"
    const val BADGES = "hydro:badges"
    const val SETTINGS = "hydro:settings"
    const val RATING = "hydro:rating"

    /** Cleared by "Log Out". Rating is deliberately kept so we never re-ask. */
    val APP_DATA = listOf(USER, RECORDS, STREAK, XP, BADGES, SETTINGS)
}

/** JSON blobs in SharedPreferences, one per key — the native stand-in for AsyncStorage. */
class Storage(context: Context) {
    @PublishedApi
    internal val prefs: SharedPreferences =
        context.getSharedPreferences("hydro_store", Context.MODE_PRIVATE)

    @PublishedApi
    internal val json = Json {
        ignoreUnknownKeys = true // old settings blobs carry a `darkMode` key
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    init {
        migrateFromExpo(context)
    }

    inline fun <reified T> load(key: String, fallback: T): T {
        val raw = prefs.getString(key, null) ?: return fallback
        return try {
            json.decodeFromString<T>(raw) ?: fallback
        } catch (e: Exception) {
            Log.w("Storage", "failed to decode $key", e)
            fallback
        }
    }

    inline fun <reified T> save(key: String, value: T) {
        prefs.edit().putString(key, json.encodeToString(value)).apply()
    }

    fun clearAppData() {
        prefs.edit().apply { StorageKeys.APP_DATA.forEach { remove(it) } }.apply()
    }

    /**
     * One-time copy of the Expo build's data. AsyncStorage on Android keeps
     * everything in the `RKStorage` SQLite database, table `catalystLocalStorage`.
     * The values are the same JSON these models read, so they are copied as-is.
     * Without this, users updating from the Expo version would lose their
     * profile, history, streak and badges.
     */
    private fun migrateFromExpo(context: Context) {
        if (prefs.getBoolean(MIGRATED_FLAG, false)) return
        val dbFile = context.getDatabasePath("RKStorage")
        if (dbFile.exists()) {
            try {
                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery(
                        "SELECT key, value FROM catalystLocalStorage WHERE key LIKE 'hydro:%'",
                        null,
                    ).use { c ->
                        val editor = prefs.edit()
                        while (c.moveToNext()) {
                            val key = c.getString(0)
                            if (!prefs.contains(key)) editor.putString(key, c.getString(1))
                        }
                        editor.apply()
                    }
                }
            } catch (e: Exception) {
                Log.w("Storage", "Expo data migration failed", e)
            }
        }
        prefs.edit().putBoolean(MIGRATED_FLAG, true).apply()
    }

    private companion object {
        const val MIGRATED_FLAG = "native:migratedFromExpo"
    }
}
