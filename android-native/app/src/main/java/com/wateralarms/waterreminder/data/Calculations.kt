package com.wateralarms.waterreminder.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

fun goalFromWeightKg(weightKg: Double): Int = ((weightKg * 33) / 100).roundToInt() * 100

fun lbToKg(lb: Double): Double = (lb * 0.453592 * 10).roundToInt() / 10.0

fun kgToLb(kg: Double): Double = (kg * 2.20462 * 10).roundToInt() / 10.0

/** "2.3" — one decimal, like JS `(ml / 1000).toFixed(1)`. */
fun mlToLitres(ml: Int): String = String.format(Locale.US, "%.1f", ml / 1000.0)

/** A volume in the user's chosen unit: "2.4L" or "2400ml". */
fun formatVolume(ml: Int, unit: String): String =
    if (unit == "ml") "${ml}ml" else "${mlToLitres(ml)}L"

fun percentComplete(totalMl: Int, goalMl: Int): Int {
    if (goalMl == 0) return 0
    return min((totalMl.toDouble() / goalMl * 100).roundToInt(), 100)
}

fun getGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good Morning"
        hour < 17 -> "Good Afternoon"
        else -> "Good Evening"
    }
}

/** Prints 70.0 as "70" and 70.5 as "70.5", like a JS number. */
fun formatNumber(value: Double): String =
    if (value == floor(value)) value.toLong().toString() else value.toString()

fun formatHour(h: Int): String {
    val period = if (h >= 12) "PM" else "AM"
    val hour12 = if (h % 12 == 0) 12 else h % 12
    return "$hour12:00 $period"
}

fun calculateXPForWater(amountMl: Int): Int = (amountMl / 250.0 * 10).roundToInt()

fun calculateLevel(totalXP: Int): Int = totalXP / 500 + 1

fun xpToNextLevel(totalXP: Int): Int = 500 - (totalXP % 500)
