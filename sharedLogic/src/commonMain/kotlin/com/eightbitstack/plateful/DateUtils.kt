@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package com.eightbitstack.plateful

expect object DateUtils {
    fun getTodayPlusDays(days: Int): String
    fun daysUntil(expiry: String): Int
    fun getTodayFormatted(): String
    fun getCurrentHour(): Int
    fun epochMillis(): Long
    /** Returns today's day-of-week as Mon=1 … Sun=7 (ISO). */
    fun todayDayOfWeek(): Int
    /** Returns today's day-of-month (1–31). */
    fun todayDayOfMonth(): Int
}
