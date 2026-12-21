package com.example.domain

import com.example.data.local.DurationTypes
import com.example.data.local.MedicineEntity
import com.example.data.local.MedicineWithTimes
import com.example.data.local.ScheduleTypes
import com.example.util.PersianCalendar
import com.example.util.toEnglishDigitsOnly
import com.example.util.toPersianDigits
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure, deterministic, timezone-safe medication schedule calculator.
 * Shared across Today UI, Upcoming Dose indicator, AlarmManager scheduler, and Adherence reports.
 */
object ScheduleCalculator {
    private const val ONE_HOUR_MS = 3_600_000L
    private const val ONE_DAY_MS = 86_400_000L

    /**
     * Bitmask mapping matching PersianCalendar.weekdayIndexFromMillis:
     * 0 = شنبه (bit 0), 1 = یکشنبه (bit 1), ..., 6 = جمعه (bit 6).
     */
    const val ALL_WEEKDAYS_MASK = 0b1111111

    fun isDayBitSelected(mask: Int, weekdayIndex: Int): Boolean {
        if (weekdayIndex !in 0..6) return false
        return (mask and (1 shl weekdayIndex)) != 0
    }

    fun toggleDayBit(mask: Int, weekdayIndex: Int): Int {
        if (weekdayIndex !in 0..6) return mask
        return mask xor (1 shl weekdayIndex)
    }

    // '.' is accepted as a separator to repair values saved by earlier builds ("1,15" -> "1.15").
    private val LIST_SEPARATORS = Regex("[,،;؛.\\s]+")

    fun parseIntList(csv: String): List<Int> =
        csv.toEnglishDigitsOnly().split(LIST_SEPARATORS)
            .mapNotNull { it.toIntOrNull() }
            .filter { it in 1..31 }
            .distinct()
            .sorted()

    /** Returns normalized "yyyy-MM-dd" Jalali keys; invalid entries are dropped. */
    fun parseDateList(csv: String): Set<String> =
        csv.toEnglishDigitsOnly().split(LIST_SEPARATORS).mapNotNull { token ->
            val p = token.split('-', '/').mapNotNull { it.toIntOrNull() }
            if (p.size != 3 || p[0] !in 1300..1600 || p[1] !in 1..12 || p[2] !in 1..31) null
            else "${p[0]}-${p[1].toString().padStart(2, '0')}-${p[2].toString().padStart(2, '0')}"
        }.toSet()

    /** Dose used for stock accounting; understands "0.5", "1/2" and "½". Defaults to 1. */
    fun parseDose(raw: String): Double {
        val t = raw.toEnglishDigitsOnly().trim().replace('٫', '.').replace("½", "0.5").replace("¼", "0.25")
        val parts = t.split('/')
        val value = if (parts.size == 2) {
            val n = parts[0].trim().toDoubleOrNull()
            val d = parts[1].trim().toDoubleOrNull()
            if (n != null && d != null && d != 0.0) n / d else null
        } else t.toDoubleOrNull()
        return value?.takeIf { it > 0.0 && it.isFinite() } ?: 1.0
    }

    fun formatJalaliKey(dayStartMillis: Long): String {
        val j = PersianCalendar.fromMillis(dayStartMillis)
        return "${j.year}-${j.month.toString().padStart(2, '0')}-${j.day.toString().padStart(2, '0')}"
    }

    fun isCourseCompleted(med: MedicineEntity, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val endBound = effectiveEndMillis(med) ?: return false
        return PersianCalendar.startOfDayMillis(nowMillis) > PersianCalendar.startOfDayMillis(endBound)
    }

    fun effectiveStartMillis(med: MedicineEntity): Long {
        return med.startDate ?: med.createdAt
    }

    fun effectiveEndMillis(med: MedicineEntity): Long? {
        if (med.endDate != null) return med.endDate
        if (med.durationType == DurationTypes.DAYS && med.durationDays != null && med.durationDays > 0) {
            val startDay = PersianCalendar.startOfDayMillis(effectiveStartMillis(med))
            return startDay + ((med.durationDays - 1) * ONE_DAY_MS) + (23 * ONE_HOUR_MS + 59 * 60_000L)
        }
        return null
    }

    /**
     * Returns true if the given day (identified by dayStartMillis in the supplied timezone)
     * is an active dosing day according to the medicine's schedule rule and course window.
     */
    fun isScheduledOnDay(
        med: MedicineEntity,
        dayStartMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val startDay = startOfDayInZone(effectiveStartMillis(med), timeZone)
        val targetDay = startOfDayInZone(dayStartMillis, timeZone)
        if (targetDay < startDay) return false

        val endBound = effectiveEndMillis(med)
        if (endBound != null) {
            val endDay = startOfDayInZone(endBound, timeZone)
            if (targetDay > endDay) return false
        }

        val dayDiff = daysBetween(startDay, targetDay)

        return when (med.scheduleType) {
            ScheduleTypes.DAILY_FIXED,
            ScheduleTypes.MULTIPLE_DAILY,
            ScheduleTypes.EVERY_N_HOURS -> true

            ScheduleTypes.EVERY_N_DAYS -> {
                val interval = med.intervalDays.coerceAtLeast(1)
                dayDiff % interval == 0L
            }

            ScheduleTypes.ALTERNATE_DAYS -> dayDiff % 2L == 0L

            ScheduleTypes.WEEKLY -> {
                val weekday = weekdayIndexInZone(targetDay, timeZone)
                val mask = if (med.weeklyDaysMask == 0) ALL_WEEKDAYS_MASK else med.weeklyDaysMask
                isDayBitSelected(mask, weekday)
            }

            ScheduleTypes.MONTHLY -> {
                val days = parseIntList(med.monthlyDays)
                if (days.isEmpty()) {
                    true
                } else {
                    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = targetDay }
                    val j = PersianCalendar.gregorianToJalali(
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                    j.day in days
                }
            }

            ScheduleTypes.SPECIFIC_DATES -> {
                val dates = parseDateList(med.specificDates)
                if (dates.isEmpty()) false else formatJalaliKeyInZone(targetDay, timeZone) in dates
            }

            ScheduleTypes.CYCLIC -> {
                val onDays = med.cycleOnDays.coerceAtLeast(1)
                val offDays = med.cycleOffDays.coerceAtLeast(0)
                val cycleLen = (onDays + offDays).toLong()
                (dayDiff % cycleLen) < onDays
            }

            else -> true
        }
    }

    /**
     * Computes all exact scheduled dose timestamps (epoch millis) for a single calendar day.
     * Deduplicates timestamps within the same minute and respects start/end boundaries.
     */
    fun occurrencesForDay(
        medWithTimes: MedicineWithTimes,
        dayStartMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Long> {
        val med = medWithTimes.medicine
        if (!isScheduledOnDay(med, dayStartMillis, timeZone)) return emptyList()

        val targetDay = startOfDayInZone(dayStartMillis, timeZone)
        val dayEnd = targetDay + ONE_DAY_MS
        val startBound = effectiveStartMillis(med)
        val endBound = effectiveEndMillis(med)

        val rawTimestamps = mutableListOf<Long>()

        if (med.scheduleType == ScheduleTypes.EVERY_N_HOURS) {
            val intervalHrs = med.intervalHours.coerceIn(1, 72)
            val intervalMs = intervalHrs * ONE_HOUR_MS
            val anchor = computeHourlyAnchor(medWithTimes, timeZone)
            val firstIdx = if (targetDay <= anchor) {
                0L
            } else {
                val delta = targetDay - anchor
                ((delta + intervalMs - 1) / intervalMs)
            }
            var ts = anchor + (firstIdx * intervalMs)
            while (ts < dayEnd) {
                if (ts >= targetDay) {
                    rawTimestamps.add(ts)
                }
                ts += intervalMs
            }
        } else {
            for (t in medWithTimes.times) {
                rawTimestamps.add(scheduledMillisInZone(targetDay, t.hour, t.minute, timeZone))
            }
        }

        return rawTimestamps
            .filter { ts ->
                val afterStart = if (med.scheduleType == ScheduleTypes.EVERY_N_HOURS) {
                    ts >= startBound - 60_000L
                } else {
                    ts >= startOfDayInZone(startBound, timeZone)
                }
                val beforeEnd = endBound == null || ts <= endBound
                afterStart && beforeEnd
            }
            .distinctBy { it / 60_000L }
            .sorted()
    }

    /**
     * Computes the next upcoming scheduled timestamp strictly after [afterMillis].
     * Scans up to 400 days ahead to safely handle monthly/specific/cyclic schedules.
     */
    fun computeNextOccurrence(
        medWithTimes: MedicineWithTimes,
        afterMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val med = medWithTimes.medicine
        if (!med.isActive) return null
        if (medWithTimes.times.isEmpty() && med.scheduleType != ScheduleTypes.EVERY_N_HOURS) return null

        val startScanDay = startOfDayInZone(afterMillis, timeZone)
        val endBound = effectiveEndMillis(med)

        for (dayOffset in 0..400) {
            val dayStart = addDaysInZone(startScanDay, dayOffset, timeZone)
            if (endBound != null && dayStart > endBound) return null

            val occurrences = occurrencesForDay(medWithTimes, dayStart, timeZone)
            val next = occurrences.firstOrNull { it > afterMillis + 1_000L }
            if (next != null) return next
        }
        return null
    }

    /**
     * Deterministic unique AlarmManager requestCode per (medicineId, scheduledMinute)
     * preventing accidental overwriting or duplicate firing when multiple medicines share a time.
     */
    fun alarmRequestCode(medicineId: Long, scheduledAtMillis: Long): Int {
        val minuteBucket = scheduledAtMillis / 60_000L
        val hash = (medicineId * 1_000_003L) xor (minuteBucket * 31_337L)
        val positive = (hash and 0x7FFFFFFFL).toInt()
        return if (positive == 0) 101 else positive
    }

    fun scheduleSummaryText(medWithTimes: MedicineWithTimes): String {
        val med = medWithTimes.medicine
        val sortedTimes = medWithTimes.times
            .sortedWith(compareBy({ it.hour }, { it.minute }))
            .joinToString("، ") { PersianCalendar.formatTime(it.hour, it.minute) }

        return when (med.scheduleType) {
            ScheduleTypes.EVERY_N_HOURS -> "هر ${med.intervalHours.toPersianDigits()} ساعت یک‌بار"
            ScheduleTypes.EVERY_N_DAYS -> "هر ${med.intervalDays.toPersianDigits()} روز یک‌بار" +
                if (sortedTimes.isNotEmpty()) " ($sortedTimes)" else ""
            ScheduleTypes.ALTERNATE_DAYS -> "یک‌روزدرمیان" +
                if (sortedTimes.isNotEmpty()) " ($sortedTimes)" else ""
            ScheduleTypes.WEEKLY -> {
                val names = (0..6)
                    .filter { isDayBitSelected(med.weeklyDaysMask, it) }
                    .joinToString("، ") { PersianCalendar.WEEKDAY_SHORT[it] }
                "هفتگی ($names)" + if (sortedTimes.isNotEmpty()) " • $sortedTimes" else ""
            }
            ScheduleTypes.MONTHLY -> {
                val days = parseIntList(med.monthlyDays).joinToString("، ") { it.toPersianDigits() }
                "ماهانه (روزهای $days)" + if (sortedTimes.isNotEmpty()) " • $sortedTimes" else ""
            }
            ScheduleTypes.SPECIFIC_DATES -> {
                val count = parseDateList(med.specificDates).size
                "${count.toPersianDigits()} تاریخ مشخص"
            }
            ScheduleTypes.CYCLIC ->
                "دوره‌ای (${med.cycleOnDays.toPersianDigits()} روز مصرف، ${med.cycleOffDays.toPersianDigits()} روز استراحت)"
            ScheduleTypes.MULTIPLE_DAILY ->
                "${medWithTimes.times.size.coerceAtLeast(1).toPersianDigits()} بار در روز ($sortedTimes)"
            else -> if (sortedTimes.isNotEmpty()) "هر روز ($sortedTimes)" else "روزانه"
        }
    }

    private fun computeHourlyAnchor(medWithTimes: MedicineWithTimes, timeZone: TimeZone): Long {
        val med = medWithTimes.medicine
        val firstTime = medWithTimes.times.minByOrNull { it.hour * 60 + it.minute }
        val startDay = startOfDayInZone(effectiveStartMillis(med), timeZone)
        return if (firstTime != null) {
            scheduledMillisInZone(startDay, firstTime.hour, firstTime.minute, timeZone)
        } else {
            effectiveStartMillis(med)
        }
    }

    private fun daysBetween(startDayMillis: Long, endDayMillis: Long): Long {
        // Round to nearest whole day to remain safe across DST transitions
        return Math.round((endDayMillis - startDayMillis).toDouble() / ONE_DAY_MS.toDouble())
    }

    private fun startOfDayInZone(millis: Long, timeZone: TimeZone): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun addDaysInZone(dayStartMillis: Long, days: Int, timeZone: TimeZone): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = dayStartMillis
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun scheduledMillisInZone(dayStartMillis: Long, hour: Int, minute: Int, timeZone: TimeZone): Long {
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = dayStartMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun weekdayIndexInZone(millis: Long, timeZone: TimeZone): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    private fun formatJalaliKeyInZone(millis: Long, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
        val j = PersianCalendar.gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        return "${j.year}-${j.month.toString().padStart(2, '0')}-${j.day.toString().padStart(2, '0')}"
    }
}
