package com.wateralarms.waterreminder.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

/** App state + persistence. A direct port of the Expo build's zustand store. */
class HydrationStore(private val storage: Storage) {

    private val _state = MutableStateFlow(HydroState())
    val state: StateFlow<HydroState> = _state.asStateFlow()

    private val current get() = _state.value

    init {
        load()
    }

    private fun load() {
        val user = storage.load<UserProfile?>(StorageKeys.USER, null)
        val records = storage.load<Map<String, DailyRecord>>(StorageKeys.RECORDS, emptyMap()).toMutableMap()
        val streak = storage.load(StorageKeys.STREAK, StreakData())
        val xp = storage.load(StorageKeys.XP, XPData())
        val badges = storage.load<List<Badge>>(StorageKeys.BADGES, emptyList())
        val settings = storage.load(StorageKeys.SETTINGS, AppSettings())

        val today = Dates.todayKey()
        if (records[today] == null) {
            records[today] = DailyRecord(dateKey = today, goalMl = user?.dailyGoalMl ?: FALLBACK_GOAL_ML)
            storage.save(StorageKeys.RECORDS, records.toMap())
        }

        val updatedStreak = computeStreak(streak, records)
        // A streak broken by a missed day has to be written back, otherwise it is
        // recomputed from the stale stored value on every launch.
        if (updatedStreak != streak) storage.save(StorageKeys.STREAK, updatedStreak)

        _state.value = HydroState(
            user = user,
            dailyRecords = records,
            streak = updatedStreak,
            xp = xp,
            unlockedBadges = badges,
            settings = settings,
        )
    }

    /**
     * Update the profile. Pass [goalChanged] when the daily goal was set, so
     * today's record is re-evaluated against it — lowering the goal can complete
     * the day, raising it can un-complete it.
     */
    fun saveUser(goalChanged: Boolean = false, update: (UserProfile) -> UserProfile) {
        val base = current.user ?: UserProfile(createdAt = Dates.isoNow())
        val updated = update(base)
        _state.value = current.copy(user = updated)
        storage.save(StorageKeys.USER, updated)

        if (!goalChanged) return
        val today = Dates.todayKey()
        val existing = current.dailyRecords[today] ?: return
        val withNewGoal = existing.copy(
            goalMl = updated.dailyGoalMl,
            goalMet = existing.totalMl >= updated.dailyGoalMl,
        )
        val records = current.dailyRecords + (today to withNewGoal)
        val previousStreak = current.streak
        val updatedStreak = computeStreak(previousStreak, records)
        _state.value = current.copy(dailyRecords = records, streak = updatedStreak)
        storage.save(StorageKeys.RECORDS, records)
        if (updatedStreak != previousStreak) storage.save(StorageKeys.STREAK, updatedStreak)
    }

    fun addWater(amountMl: Int) {
        val state = current
        val today = Dates.todayKey()
        val existing = state.dailyRecords[today] ?: DailyRecord(dateKey = today, goalMl = state.goalMl)

        val entry = HydrationEntry(
            id = "${System.currentTimeMillis()}-${Random.nextDouble()}",
            amountMl = amountMl,
            timestamp = Dates.isoNow(),
            dateKey = today,
        )
        val newTotal = existing.totalMl + amountMl
        val updatedRecord = existing.copy(
            entries = existing.entries + entry,
            totalMl = newTotal,
            goalMet = newTotal >= existing.goalMl,
        )
        val records = state.dailyRecords + (today to updatedRecord)

        // Water earns XP, the first completion of the day earns a bonus, and any
        // badge unlocked by this drink pays out on top.
        var xpEarned = calculateXPForWater(amountMl)
        if (!existing.goalMet && updatedRecord.goalMet) xpEarned += 50

        val updatedStreak = computeStreak(state.streak, records)

        val newBadges = checkBadgeConditions(
            streak = updatedStreak,
            todayRecord = updatedRecord,
            allRecords = records,
            unlockedBadgeIds = state.unlockedBadges.map { it.id }.toSet(),
        )
        val totalXP = state.xp.totalXP + xpEarned + newBadges.sumOf { it.xpReward }
        val finalXP = XPData(totalXP = totalXP, level = calculateLevel(totalXP))
        val allUnlocked = state.unlockedBadges + newBadges

        _state.value = state.copy(
            dailyRecords = records,
            xp = finalXP,
            streak = updatedStreak,
            unlockedBadges = allUnlocked,
        )
        storage.save(StorageKeys.RECORDS, records)
        storage.save(StorageKeys.XP, finalXP)
        storage.save(StorageKeys.STREAK, updatedStreak)
        storage.save(StorageKeys.BADGES, allUnlocked)
    }

    /**
     * Undo a drink logged today by mistake. Takes back the water XP (and the
     * goal bonus if the day drops below goal) and un-counts today from the
     * streak, so add-then-delete can't be used to farm either. Badges stay.
     */
    fun removeEntry(entryId: String) {
        val state = current
        val today = Dates.todayKey()
        val record = state.dailyRecords[today] ?: return
        val entry = record.entries.firstOrNull { it.id == entryId } ?: return

        val newTotal = record.totalMl - entry.amountMl
        val updated = record.copy(
            entries = record.entries - entry,
            totalMl = maxOf(0, newTotal),
            goalMet = newTotal >= record.goalMl,
        )
        val records = state.dailyRecords + (today to updated)

        var xpLost = calculateXPForWater(entry.amountMl)
        if (record.goalMet && !updated.goalMet) xpLost += 50
        val totalXP = maxOf(0, state.xp.totalXP - xpLost)
        val xp = XPData(totalXP, calculateLevel(totalXP))

        var streak = state.streak
        if (!updated.goalMet && streak.lastCompletedDateKey == today) {
            val count = maxOf(0, streak.currentStreak - 1)
            streak = streak.copy(
                currentStreak = count,
                lastCompletedDateKey = if (count > 0) Dates.yesterdayKey() else "",
            )
        }

        _state.value = state.copy(dailyRecords = records, xp = xp, streak = streak)
        storage.save(StorageKeys.RECORDS, records)
        storage.save(StorageKeys.XP, xp)
        storage.save(StorageKeys.STREAK, streak)
    }

    /**
     * Re-evaluate "today" and the streak — called on resume and just after
     * midnight, so an app left open overnight doesn't keep showing yesterday.
     */
    fun rollOverDay() {
        val state = current
        val today = Dates.todayKey()
        val needsRecord = state.dailyRecords[today] == null
        val records = if (needsRecord) {
            state.dailyRecords + (today to DailyRecord(dateKey = today, goalMl = state.goalMl))
        } else {
            state.dailyRecords
        }
        val updatedStreak = computeStreak(state.streak, records)
        val streakChanged = updatedStreak != state.streak
        if (!needsRecord && !streakChanged) return

        _state.value = state.copy(dailyRecords = records, streak = updatedStreak)
        if (needsRecord) storage.save(StorageKeys.RECORDS, records)
        if (streakChanged) storage.save(StorageKeys.STREAK, updatedStreak)
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(current.settings)
        _state.value = current.copy(settings = updated)
        storage.save(StorageKeys.SETTINGS, updated)
    }

    fun resetSettings() {
        val defaults = AppSettings()
        _state.value = current.copy(settings = defaults)
        storage.save(StorageKeys.SETTINGS, defaults)
    }

    fun resetApp() {
        storage.clearAppData()
        _state.value = HydroState()
    }

    companion object {
        fun computeStreak(streak: StreakData, records: Map<String, DailyRecord>): StreakData {
            val today = Dates.todayKey()
            val yesterday = Dates.yesterdayKey()
            val todayMet = records[today]?.goalMet ?: false

            if (streak.lastCompletedDateKey == today) return streak

            if (streak.lastCompletedDateKey == yesterday || streak.lastCompletedDateKey.isEmpty()) {
                if (todayMet) {
                    val newStreak = streak.currentStreak + 1
                    return StreakData(
                        currentStreak = newStreak,
                        longestStreak = maxOf(streak.longestStreak, newStreak),
                        lastCompletedDateKey = today,
                    )
                }
                return streak
            }

            // Gap of 1+ days — reset
            return StreakData(
                currentStreak = if (todayMet) 1 else 0,
                longestStreak = streak.longestStreak,
                lastCompletedDateKey = if (todayMet) today else streak.lastCompletedDateKey,
            )
        }
    }
}
