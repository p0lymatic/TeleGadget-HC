package ru.plmtc.telegadget.hc

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncScheduleTest {
    private val minute = 60_000L
    private val schedule = SyncSchedule(0)

    @Test fun changingScreenRetainsElapsedTime() {
        assertEquals(SyncSchedule.Decision(false, 19 * minute),
            schedule.update(minute, 20 * minute, true))
        assertEquals(SyncSchedule.Decision(true, 2 * minute),
            schedule.update(5 * minute, 2 * minute, false))
    }

    @Test fun watchdogAndWorkerDoNotDuplicateTimer() {
        for (minutes in listOf(10, 20, 30)) {
            val timer = SyncSchedule(0)
            val interval = minutes * minute
            assertEquals(true, timer.update(interval, interval, true).sync)
            assertEquals(false, timer.update(interval, interval, true).sync)
            assertEquals(false, timer.update(interval + 1, interval, true).sync)
        }
    }

    @Test fun manualSyncBypassesScreenOffThrottle() {
        assertEquals(true, schedule.update(1, 30 * minute, true, onConnect = true).sync)
        assertEquals(false, schedule.update(2, 30 * minute, true, onConnect = true).sync)
        assertEquals(true, schedule.update(3, 30 * minute, true, force = true).sync)
    }
}
