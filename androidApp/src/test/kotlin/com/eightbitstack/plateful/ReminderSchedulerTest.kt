package com.eightbitstack.plateful

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class ReminderSchedulerTest {
    private fun next(repeat: String, now: String, anchorDay: Int = -1): String {
        val zone = ZoneId.systemDefault()
        val nowMillis = LocalDateTime.parse(now).atZone(zone).toInstant().toEpochMilli()
        val at = ReminderScheduler.nextTriggerMillis("08:00", repeat, nowMillis, anchorDay)!!
        return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), zone).toString()
    }

    // 2027-02-01 is a Monday.

    @Test
    fun weeklyFiresOnAnchorDayNotOnTheDayItWasSynced() {
        assertEquals("2027-02-03T08:00", next("weekly", "2027-02-01T07:00", anchorDay = 3))
    }

    @Test
    fun weeklyMovesToNextWeekOnceTodaysTimeHasPassed() {
        assertEquals("2027-02-08T08:00", next("weekly", "2027-02-01T08:00", anchorDay = 1))
    }

    @Test
    fun weeklySundayAnchorIsReachedFromMonday() {
        assertEquals("2027-02-07T08:00", next("weekly", "2027-02-01T09:00", anchorDay = 7))
    }

    @Test
    fun monthlyFiresOnAnchorDay() {
        assertEquals("2027-02-15T08:00", next("monthly", "2027-02-01T09:00", anchorDay = 15))
    }

    @Test
    fun monthlyAnchorAlreadyPassedMovesToNextMonth() {
        assertEquals("2027-03-05T08:00", next("monthly", "2027-02-10T09:00", anchorDay = 5))
    }

    @Test
    fun monthlyUsesLastDayOfShortMonth() {
        assertEquals("2027-02-28T08:00", next("monthly", "2027-02-01T09:00", anchorDay = 31))
    }

    @Test
    fun monthlyReturnsToAnchorDayAfterShortMonth() {
        assertEquals("2027-03-31T08:00", next("monthly", "2027-02-28T08:00", anchorDay = 31))
    }

    @Test
    fun remindersWithoutAnchorKeepCountingFromToday() {
        assertEquals("2027-02-08T08:00", next("weekly", "2027-02-01T09:00"))
        assertEquals("2027-03-01T08:00", next("monthly", "2027-02-01T09:00"))
    }
}
