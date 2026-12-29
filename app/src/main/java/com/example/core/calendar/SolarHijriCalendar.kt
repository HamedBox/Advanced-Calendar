package com.example.core.calendar

import java.util.Calendar
import java.util.TimeZone

enum class CalendarSystem(val displayNameFa: String) {
    AFGHAN_SOLAR_HIJRI("هجری شمسی (افغانستان)"),
    IRANIAN_SOLAR_HIJRI("هجری شمسی (ایران)"),
    GREGORIAN("میلادی")
}

data class SimpleDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
)

object SolarHijriCalendar {

    val kabulTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Kabul")

    val afghanMonths = listOf(
        "حمل", "ثور", "جوزا", "سرطان", "اسد", "سنبله",
        "میزان", "عقرب", "قوس", "جدی", "دلو", "حوت"
    )

    val iranianMonths = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    val gregorianMonthsFa = listOf(
        "جنوری", "فبروری", "مارچ", "اپریل", "می", "جون",
        "جولای", "اگست", "سپتمبر", "اکتوبر", "نومبر", "دسمبر"
    )

    val weekDaysFa = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"
    )

    fun isSolarHijriLeapYear(jy: Int): Boolean {
        // 33-year cycle accurate for 1178..1633 SH (and widely used in Afghanistan/Iran)
        val mod = ((jy % 33) + 33) % 33
        return mod == 1 || mod == 5 || mod == 9 || mod == 13 ||
            mod == 17 || mod == 22 || mod == 26 || mod == 30
    }

    fun isGregorianLeapYear(gy: Int): Boolean {
        return (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
    }

    fun getMonthLength(year: Int, month: Int, system: CalendarSystem): Int {
        return when (system) {
            CalendarSystem.AFGHAN_SOLAR_HIJRI, CalendarSystem.IRANIAN_SOLAR_HIJRI -> {
                when {
                    month in 1..6 -> 31
                    month in 7..11 -> 30
                    month == 12 -> if (isSolarHijriLeapYear(year)) 30 else 29
                    else -> 30
                }
            }
            CalendarSystem.GREGORIAN -> {
                when (month) {
                    1, 3, 5, 7, 8, 10, 12 -> 31
                    4, 6, 9, 11 -> 30
                    2 -> if (isGregorianLeapYear(year)) 29 else 28
                    else -> 30
                }
            }
        }
    }

    fun gregorianToSolarHijri(gy: Int, gm: Int, gd: Int): SimpleDate {
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gDaysInMonth[gm - 1]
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
        return SimpleDate(jy, jm, jd)
    }

    fun solarHijriToGregorian(jy: Int, jm: Int, jd: Int): SimpleDate {
        val jyAdj = jy + 1595
        var days = -355668 + (365 * jyAdj) + ((jyAdj / 33) * 8) +
            (((jyAdj % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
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
        var gm = 1
        while (gm <= 12 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return SimpleDate(gy, gm, gd)
    }

    fun epochMillisToGregorian(epochMillis: Long, timeZone: TimeZone = kabulTimeZone): SimpleDate {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun epochMillisToDate(
        epochMillis: Long,
        system: CalendarSystem,
        timeZone: TimeZone = kabulTimeZone
    ): SimpleDate {
        val g = epochMillisToGregorian(epochMillis, timeZone)
        return when (system) {
            CalendarSystem.GREGORIAN -> g
            CalendarSystem.AFGHAN_SOLAR_HIJRI, CalendarSystem.IRANIAN_SOLAR_HIJRI ->
                gregorianToSolarHijri(g.year, g.month, g.day)
        }
    }

    fun dateToEpochMillis(
        date: SimpleDate,
        system: CalendarSystem,
        hour: Int = 12,
        minute: Int = 0,
        timeZone: TimeZone = kabulTimeZone
    ): Long {
        val g = when (system) {
            CalendarSystem.GREGORIAN -> date
            CalendarSystem.AFGHAN_SOLAR_HIJRI, CalendarSystem.IRANIAN_SOLAR_HIJRI ->
                solarHijriToGregorian(date.year, date.month, date.day)
        }
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, g.year)
            set(Calendar.MONTH, g.month - 1)
            set(Calendar.DAY_OF_MONTH, g.day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfDayMillis(epochMillis: Long, timeZone: TimeZone = kabulTimeZone): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfDayMillis(epochMillis: Long, timeZone: TimeZone = kabulTimeZone): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMillis(
        epochMillis: Long,
        system: CalendarSystem,
        timeZone: TimeZone = kabulTimeZone
    ): Long {
        val d = epochMillisToDate(epochMillis, system, timeZone)
        val firstDay = SimpleDate(d.year, d.month, 1)
        return startOfDayMillis(dateToEpochMillis(firstDay, system, 12, 0, timeZone), timeZone)
    }

    fun endOfMonthMillis(
        epochMillis: Long,
        system: CalendarSystem,
        timeZone: TimeZone = kabulTimeZone
    ): Long {
        val d = epochMillisToDate(epochMillis, system, timeZone)
        val len = getMonthLength(d.year, d.month, system)
        val lastDay = SimpleDate(d.year, d.month, len)
        return endOfDayMillis(dateToEpochMillis(lastDay, system, 12, 0, timeZone), timeZone)
    }

    fun epochDay(epochMillis: Long, timeZone: TimeZone = kabulTimeZone): Long {
        val start = startOfDayMillis(epochMillis, timeZone)
        val offset = timeZone.getOffset(start)
        return (start + offset) / 86_400_000L
    }

    fun getMonthName(month: Int, system: CalendarSystem): String {
        val idx = (month - 1).coerceIn(0, 11)
        return when (system) {
            CalendarSystem.AFGHAN_SOLAR_HIJRI -> afghanMonths[idx]
            CalendarSystem.IRANIAN_SOLAR_HIJRI -> iranianMonths[idx]
            CalendarSystem.GREGORIAN -> gregorianMonthsFa[idx]
        }
    }

    fun getWeekDayIndexSaturdayFirst(epochMillis: Long, timeZone: TimeZone = kabulTimeZone): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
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

    fun getWeekDayName(epochMillis: Long, timeZone: TimeZone = kabulTimeZone): String {
        return weekDaysFa[getWeekDayIndexSaturdayFirst(epochMillis, timeZone)]
    }

    fun formatFullDate(
        epochMillis: Long,
        system: CalendarSystem,
        usePersianDigits: Boolean = true,
        includeWeekDay: Boolean = true,
        timeZone: TimeZone = kabulTimeZone
    ): String {
        val d = epochMillisToDate(epochMillis, system, timeZone)
        val monthName = getMonthName(d.month, system)
        val core = "${d.day} $monthName ${d.year}"
        val full = if (includeWeekDay) "${getWeekDayName(epochMillis, timeZone)}، $core" else core
        return if (usePersianDigits) com.example.core.format.PersianFormatter.toPersianDigits(full) else full
    }

    fun formatShortDate(
        epochMillis: Long,
        system: CalendarSystem,
        usePersianDigits: Boolean = true,
        timeZone: TimeZone = kabulTimeZone
    ): String {
        val d = epochMillisToDate(epochMillis, system, timeZone)
        val raw = "%04d/%02d/%02d".format(d.year, d.month, d.day)
        return if (usePersianDigits) com.example.core.format.PersianFormatter.toPersianDigits(raw) else raw
    }

    fun formatTime(
        epochMillis: Long,
        usePersianDigits: Boolean = true,
        timeZone: TimeZone = kabulTimeZone
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        val raw = "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        return if (usePersianDigits) com.example.core.format.PersianFormatter.toPersianDigits(raw) else raw
    }

    fun addDays(epochMillis: Long, days: Int): Long {
        return epochMillis + days.toLong() * 86_400_000L
    }

    fun addMonths(
        epochMillis: Long,
        monthsToAdd: Int,
        system: CalendarSystem,
        timeZone: TimeZone = kabulTimeZone
    ): Long {
        val d = epochMillisToDate(epochMillis, system, timeZone)
        var totalMonths = (d.year * 12) + (d.month - 1) + monthsToAdd
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        val maxDay = getMonthLength(newYear, newMonth, system)
        val newDay = d.day.coerceAtMost(maxDay)
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return dateToEpochMillis(
            SimpleDate(newYear, newMonth, newDay),
            system,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            timeZone
        )
    }

    fun addYears(
        epochMillis: Long,
        yearsToAdd: Int,
        system: CalendarSystem,
        timeZone: TimeZone = kabulTimeZone
    ): Long {
        return addMonths(epochMillis, yearsToAdd * 12, system, timeZone)
    }
}
