package com.example

import com.example.core.calendar.CalendarSystem
import com.example.core.calendar.SimpleDate
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import org.junit.Assert.*
import org.junit.Test

class SolarHijriCalendarTest {

    @Test
    fun `leap year 1403 has 30 days in Hoot and converts accurately`() {
        assertTrue(SolarHijriCalendar.isSolarHijriLeapYear(1403))
        assertFalse(SolarHijriCalendar.isSolarHijriLeapYear(1404))
        assertEquals(30, SolarHijriCalendar.getMonthLength(1403, 12, CalendarSystem.AFGHAN_SOLAR_HIJRI))
        assertEquals(29, SolarHijriCalendar.getMonthLength(1404, 12, CalendarSystem.AFGHAN_SOLAR_HIJRI))

        // 1403-12-30 == 2025-03-20
        val g1 = SolarHijriCalendar.solarHijriToGregorian(1403, 12, 30)
        assertEquals(SimpleDate(2025, 3, 20), g1)

        // 1404-01-01 == 2025-03-21
        val g2 = SolarHijriCalendar.solarHijriToGregorian(1404, 1, 1)
        assertEquals(SimpleDate(2025, 3, 21), g2)

        // Round-trip
        val back = SolarHijriCalendar.gregorianToSolarHijri(2025, 3, 21)
        assertEquals(SimpleDate(1404, 1, 1), back)
    }

    @Test
    fun `afghan solar hijri month names match requirement`() {
        assertEquals("حمل", SolarHijriCalendar.getMonthName(1, CalendarSystem.AFGHAN_SOLAR_HIJRI))
        assertEquals("ثور", SolarHijriCalendar.getMonthName(2, CalendarSystem.AFGHAN_SOLAR_HIJRI))
        assertEquals("میزان", SolarHijriCalendar.getMonthName(7, CalendarSystem.AFGHAN_SOLAR_HIJRI))
        assertEquals("حوت", SolarHijriCalendar.getMonthName(12, CalendarSystem.AFGHAN_SOLAR_HIJRI))
    }

    @Test
    fun `persian digit formatting and arabic normalization work accurately`() {
        assertEquals(130000L, PersianFormatter.parseAmountToMinor("۱٬۳۰۰"))
        assertEquals(12550L, PersianFormatter.parseAmountToMinor("125.50"))
        assertEquals("۱٬۳۰۰ افغانی", PersianFormatter.formatMoney(130000L, "AFN", usePersianDigits = true))
        assertTrue(PersianFormatter.containsNormalized("كابل یاران", "کابل ياران"))
        assertTrue(PersianFormatter.containsNormalized("مبلغ ۵۰۰ افغانی", "500"))
    }
}
