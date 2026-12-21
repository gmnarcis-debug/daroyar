package com.example.util

import java.util.Calendar
import java.util.TimeZone

/**
 * Accurate Gregorian <-> Solar Hijri (Jalali / Shamsi) calendar utilities
 * with Persian numerals and friendly localized formatting.
 */
data class JalaliDate(val year: Int, val month: Int, val day: Int) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun formatLong(weekdayIndex: Int? = null): String {
        val monthName = PersianCalendar.MONTH_NAMES.getOrElse(month - 1) { "" }
        val base = "${day.toPersianDigits()} $monthName ${year.toPersianDigits()}"
        return if (weekdayIndex != null) {
            "${PersianCalendar.WEEKDAY_NAMES[weekdayIndex]}، $base"
        } else {
            base
        }
    }

    fun formatShort(): String {
        val m = month.toString().padStart(2, '0')
        val d = day.toString().padStart(2, '0')
        return "$year/$m/$d".toPersianDigits()
    }
}

object PersianCalendar {
    val MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    // Indexed starting from Saturday (شنبه = 0)
    val WEEKDAY_NAMES = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه"
    )

    val WEEKDAY_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    fun today(): JalaliDate = fromMillis(System.currentTimeMillis())

    fun fromMillis(millis: Long): JalaliDate {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.timeInMillis = millis
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun weekdayIndexFromMillis(millis: Long): Int {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.timeInMillis = millis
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

    fun formatFullDateWithWeekday(millis: Long = System.currentTimeMillis()): String {
        return fromMillis(millis).formatLong(weekdayIndexFromMillis(millis))
    }

    fun formatTime(hour: Int, minute: Int): String {
        return "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}".toPersianDigits()
    }

    fun formatTimeFromMillis(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        return formatTime(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    fun formatDateTime(millis: Long): String {
        return "${fromMillis(millis).formatShort()} - ${formatTimeFromMillis(millis)}"
    }

    fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun scheduledMillisForDay(dayStartMillis: Long, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = dayStartMillis
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun isLeapJalaliYear(jy: Int): Boolean {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            jp = jm
        }
        var n = jy - jp
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
        val leap = (((n + 1) % 33) - 1) % 4
        return if (leap == -1) 4 == 0 else leap == 0
    }

    fun daysInJalaliMonth(jy: Int, jm: Int): Int = when {
        jm in 1..6 -> 31
        jm in 7..11 -> 30
        jm == 12 -> if (isLeapJalaliYear(jy)) 30 else 29
        else -> 30
    }

    fun firstDayOfMonthWeekdayIndex(jy: Int, jm: Int): Int {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, 1)
        val cal = Calendar.getInstance()
        cal.set(gy, gm - 1, gd, 12, 0, 0)
        return weekdayIndexFromMillis(cal.timeInMillis)
    }

    fun jalaliDayStartMillis(jy: Int, jm: Int, jd: Int): Long {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        val cal = Calendar.getInstance()
        cal.set(gy, gm - 1, gd, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jyAdj = jy + 1595
        var days = -355668 + (365 * jyAdj) + ((jyAdj / 33) * 8) +
            (((jyAdj % 33) + 3) / 4) + jd + if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "صبح بخیر"
        in 12..16 -> "ظهر بخیر"
        in 17..20 -> "عصر بخیر"
        else -> "شب بخیر"
    }

    fun evaluateHealthWarning(type: String, value1: Double, value2: Double): String? {
        return when (type) {
            "BP" -> when {
                value1 >= 140 || value2 >= 90 -> "فشار خون شما از محدوده‌ی معمول بالاتر است. آرامش خود را حفظ کنید و با پزشک مشورت کنید."
                value1 in 1.0..89.9 || value2 in 1.0..59.9 -> "فشار خون شما از محدوده‌ی معمول پایین‌تر است. در صورت سرگیجه با پزشک تماس بگیرید."
                else -> null
            }
            "SUGAR" -> when {
                value1 >= 180 -> "قند خون شما از محدوده‌ی معمول بالاتر است. به پزشک مراجعه کنید."
                value1 in 1.0..69.9 -> "قند خون شما پایین‌تر از حد معمول است. با نظر پزشک پیگیری نمایید."
                else -> null
            }
            "PULSE" -> when {
                value1 >= 105 -> "ضربان قلب ثبت‌شده بالاتر از محدوده استراحت معمول است. در صورت تداوم با پزشک مشورت کنید."
                value1 in 1.0..49.9 -> "ضربان قلب پایین‌تر از محدوده‌ی معمول است. با پزشک مشورت کنید."
                else -> null
            }
            else -> null
        }
    }
}

fun String.toPersianDigits(): String {
    val sb = StringBuilder(length)
    for (c in this) {
        when (c) {
            in '0'..'9' -> sb.append(('۰'.code + (c - '0')).toChar())
            '.' -> sb.append('٫')
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

fun Int.toPersianDigits(): String = toString().toPersianDigits()

fun Long.toPersianDigits(): String = toString().toPersianDigits()

fun Double.toPersianCleanString(): String {
    return if (this % 1.0 == 0.0) {
        this.toInt().toPersianDigits()
    } else {
        String.format(java.util.Locale.US, "%.1f", this).toPersianDigits()
    }
}

fun String.toEnglishDigits(): String {
    val sb = StringBuilder(length)
    for (c in this) {
        when (c) {
            in '۰'..'۹' -> sb.append(('0'.code + (c - '۰')).toChar())
            in '٠'..'٩' -> sb.append(('0'.code + (c - '٠')).toChar())
            '٫', '،', ',' -> sb.append('.')
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

/** Converts Persian/Arabic digits only, leaving list separators untouched. */
fun String.toEnglishDigitsOnly(): String = map { c ->
    when (c) {
        in '۰'..'۹' -> '0' + (c - '۰')
        in '٠'..'٩' -> '0' + (c - '٠')
        else -> c
    }
}.joinToString("")
