package com.wateralarms.waterreminder.data

import kotlinx.serialization.Serializable

// Field names match the JSON the Expo build wrote to AsyncStorage, so data
// migrated from the old app decodes into these classes unchanged.

@Serializable
data class UserProfile(
    val name: String = "",
    val weightKg: Double = 70.0,
    val weightUnit: String = "kg", // "kg" | "lb"
    val dailyGoalMl: Int = goalFromWeightKg(70.0),
    val onboardingComplete: Boolean = false,
    val createdAt: String = "",
)

@Serializable
data class HydrationEntry(
    val id: String,
    val amountMl: Int,
    val timestamp: String,
    val dateKey: String,
)

@Serializable
data class DailyRecord(
    val dateKey: String,
    val totalMl: Int = 0,
    val goalMl: Int = FALLBACK_GOAL_ML,
    val entries: List<HydrationEntry> = emptyList(),
    val goalMet: Boolean = false,
)

@Serializable
data class StreakData(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastCompletedDateKey: String = "",
)

@Serializable
data class XPData(
    val totalXP: Int = 0,
    val level: Int = 1,
)

@Serializable
data class Badge(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,
    val xpReward: Int,
    val unlockedAt: String? = null,
)

@Serializable
data class NotificationSettings(
    val enabled: Boolean = true,
    val intervalHours: Int = 2,
    val startHour: Int = 8,
    val endHour: Int = 22,
)

@Serializable
data class AppSettings(
    val volumeUnit: String = "l", // "ml" | "l"
    val notifications: NotificationSettings = NotificationSettings(),
)

const val FALLBACK_GOAL_ML = 2000

data class HydroState(
    val user: UserProfile? = null,
    val dailyRecords: Map<String, DailyRecord> = emptyMap(),
    val streak: StreakData = StreakData(),
    val xp: XPData = XPData(),
    val unlockedBadges: List<Badge> = emptyList(),
    val settings: AppSettings = AppSettings(),
) {
    val goalMl: Int get() = user?.dailyGoalMl ?: FALLBACK_GOAL_ML

    fun todayRecord(): DailyRecord {
        val today = Dates.todayKey()
        return dailyRecords[today] ?: DailyRecord(dateKey = today, goalMl = goalMl)
    }

    fun weekRecords(keys: List<String>): List<DailyRecord> =
        keys.map { dailyRecords[it] ?: DailyRecord(dateKey = it, goalMl = goalMl) }
}
