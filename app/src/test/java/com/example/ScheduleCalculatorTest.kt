package com.example

import com.example.data.local.*
import com.example.domain.ScheduleCalculator
import com.example.util.PersianCalendar
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ScheduleCalculatorTest {
    private val tz: TimeZone = TimeZone.getTimeZone("Asia/Tehran")

    private fun startOfDay(year: Int, month: Int, day: Int): Long {
        return Calendar.getInstance(tz).apply {
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun makeMed(
        id: Long = 1L,
        scheduleType: String = ScheduleTypes.DAILY_FIXED,
        startDate: Long,
        endDate: Long? = null,
        durationType: String = DurationTypes.UNLIMITED,
        durationDays: Int? = null,
        intervalHours: Int = 8,
        intervalDays: Int = 1,
        weeklyDaysMask: Int = ScheduleCalculator.ALL_WEEKDAYS_MASK,
        monthlyDays: String = "",
        specificDates: String = "",
        cycleOnDays: Int = 21,
        cycleOffDays: Int = 7,
        times: List<Pair<Int, Int>> = listOf(8 to 0)
    ): MedicineWithTimes {
        return MedicineWithTimes(
            medicine = MedicineEntity(
                id = id,
                profileId = 1L,
                name = "TestMed",
                startDate = startDate,
                endDate = endDate,
                durationType = durationType,
                durationDays = durationDays,
                scheduleType = scheduleType,
                intervalHours = intervalHours,
                intervalDays = intervalDays,
                weeklyDaysMask = weeklyDaysMask,
                monthlyDays = monthlyDays,
                specificDates = specificDates,
                cycleOnDays = cycleOnDays,
                cycleOffDays = cycleOffDays
            ),
            times = times.map { MedicineTimeEntity(medicineId = id, hour = it.first, minute = it.second) }
        )
    }

    @Test
    fun `multiple daily schedule deduplicates same-minute times`() {
        val day0 = startOfDay(2026, 5, 1)
        val med = makeMed(
            scheduleType = ScheduleTypes.MULTIPLE_DAILY,
            startDate = day0,
            times = listOf(8 to 0, 14 to 30, 8 to 0, 22 to 0)
        )
        val occ = ScheduleCalculator.occurrencesForDay(med, day0, tz)
        assertEquals(3, occ.size)
        assertTrue(occ[0] < occ[1] && occ[1] < occ[2])
    }

    @Test
    fun `every N hours generates accurate custom interval doses`() {
        val day0 = startOfDay(2026, 5, 1)
        val med = makeMed(
            scheduleType = ScheduleTypes.EVERY_N_HOURS,
            startDate = day0,
            intervalHours = 6,
            times = listOf(2 to 0)
        )
        val occ = ScheduleCalculator.occurrencesForDay(med, day0, tz)
        assertEquals(4, occ.size) // 02:00, 08:00, 14:00, 20:00
        assertEquals(6 * 3_600_000L, occ[1] - occ[0])
        assertEquals(6 * 3_600_000L, occ[2] - occ[1])
    }

    @Test
    fun `alternate days alternates properly from start date`() {
        val day0 = startOfDay(2026, 5, 1)
        val day1 = startOfDay(2026, 5, 2)
        val day2 = startOfDay(2026, 5, 3)
        val med = makeMed(scheduleType = ScheduleTypes.ALTERNATE_DAYS, startDate = day0)
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day0, tz))
        assertFalse(ScheduleCalculator.isScheduledOnDay(med.medicine, day1, tz))
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day2, tz))
    }

    @Test
    fun `every N days matches exact interval`() {
        val day0 = startOfDay(2026, 5, 1)
        val med = makeMed(scheduleType = ScheduleTypes.EVERY_N_DAYS, startDate = day0, intervalDays = 3)
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day0, tz))
        assertFalse(ScheduleCalculator.isScheduledOnDay(med.medicine, day0 + 86_400_000L, tz))
        assertFalse(ScheduleCalculator.isScheduledOnDay(med.medicine, day0 + 2 * 86_400_000L, tz))
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day0 + 3 * 86_400_000L, tz))
    }

    @Test
    fun `weekly bitmask selects only chosen weekdays`() {
        val day0 = startOfDay(2026, 5, 2) // Saturday (index 0)
        val satAndTueMask = (1 shl 0) or (1 shl 3)
        val med = makeMed(scheduleType = ScheduleTypes.WEEKLY, startDate = day0, weeklyDaysMask = satAndTueMask)
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day0, tz)) // Sat
        assertFalse(ScheduleCalculator.isScheduledOnDay(med.medicine, startOfDay(2026, 5, 3), tz)) // Sun
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, startOfDay(2026, 5, 5), tz)) // Tue
    }

    @Test
    fun `monthly Jalali schedule matches exact Persian day of month`() {
        val (gy, gm, gd) = PersianCalendar.jalaliToGregorian(1405, 2, 15)
        val target = startOfDay(gy, gm, gd)
        val start = target - 30 * 86_400_000L
        val med = makeMed(scheduleType = ScheduleTypes.MONTHLY, startDate = start, monthlyDays = "1,15")
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, target, tz))
        assertFalse(ScheduleCalculator.isScheduledOnDay(med.medicine, target + 86_400_000L, tz))
    }

    @Test
    fun `cyclic schedule enforces on and off rest days`() {
        val day0 = startOfDay(2026, 5, 1)
        val med = makeMed(scheduleType = ScheduleTypes.CYCLIC, startDate = day0, cycleOnDays = 3, cycleOffDays = 2)
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day0, tz))
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day0 + 2 * 86_400_000L, tz))
        assertFalse(ScheduleCalculator.isScheduledOnDay(med.medicine, day0 + 3 * 86_400_000L, tz))
        assertFalse(ScheduleCalculator.isScheduledOnDay(med.medicine, day0 + 4 * 86_400_000L, tz))
        assertTrue(ScheduleCalculator.isScheduledOnDay(med.medicine, day0 + 5 * 86_400_000L, tz))
    }

    @Test
    fun `completed course stops generating future occurrences`() {
        val day0 = startOfDay(2026, 5, 1)
        val med = makeMed(
            startDate = day0,
            durationType = DurationTypes.DAYS,
            durationDays = 3,
            times = listOf(8 to 0)
        )
        assertTrue(ScheduleCalculator.isCourseCompleted(med.medicine, day0 + 5 * 86_400_000L))
        assertNull(ScheduleCalculator.computeNextOccurrence(med, day0 + 5 * 86_400_000L, tz))
    }

    @Test
    fun `multiple medicines at same hour get distinct alarm request codes`() {
        val ts = startOfDay(2026, 5, 1) + 8 * 3_600_000L
        val code1 = ScheduleCalculator.alarmRequestCode(1L, ts)
        val code2 = ScheduleCalculator.alarmRequestCode(2L, ts)
        assertNotEquals(code1, code2)
        assertEquals(code1, ScheduleCalculator.alarmRequestCode(1L, ts)) // Deterministic
    }

    @Test
    fun `jalali conversion round trip stays accurate`() {
        val j = PersianCalendar.gregorianToJalali(2026, 12, 21)
        val (gy, gm, gd) = PersianCalendar.jalaliToGregorian(j.year, j.month, j.day)
        assertEquals(2026, gy)
        assertEquals(12, gm)
        assertEquals(21, gd)
    }

    @Test
    fun `lists accept persian digits and legacy dot separators`() {
        assertEquals(listOf(1, 15), ScheduleCalculator.parseIntList("۱،۱۵"))
        assertEquals(listOf(1, 15), ScheduleCalculator.parseIntList("1.15"))
        assertEquals(setOf("1405-01-05", "1405-10-12"), ScheduleCalculator.parseDateList("1405-1-5.1405/10/12"))
        assertEquals(0.5, ScheduleCalculator.parseDose("1/2"), 0.0)
    }
}
