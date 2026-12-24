package store.taleemerp.core

import org.junit.Assert.assertEquals
import org.junit.Test
import store.taleemerp.core.util.Formats

class FormatsTest {
    @Test
    fun datesAndMonths() {
        assertEquals("10 Dec 2026", Formats.date("2026-12-10"))
        assertEquals("Thu, 10 Dec", Formats.dayShort("2026-12-10"))
        assertEquals("10 Dec", Formats.dayMonth("2026-12-10"))
        assertEquals("December 2026", Formats.month("2026-12"))
        assertEquals("2027-01", Formats.shiftMonth("2026-12", 1))
        assertEquals("2026-11", Formats.shiftMonth("2026-12", -1))
    }

    @Test
    fun moneyAndPercent() {
        // \u00A0 is a space that never breaks: an amount stays on one line.
        assertEquals("Rs\u00A03,750", Formats.money(3750.0))
        assertEquals("Rs\u00A01,250.5", Formats.money(1250.5))
        assertEquals("Rs 3,750", Formats.plain(Formats.money(3750.0)))
        assertEquals("80.6%", Formats.percent(80.6))
        assertEquals("75%", Formats.percent(75.0))
        assertEquals("—", Formats.percent(null))
    }

    @Test
    fun places() = assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "102nd", "111th"), listOf(1, 2, 3, 4, 11, 12, 13, 21, 102, 111).map { Formats.nth(it) })

    @Test
    fun monthGridStartsOnMonday() {
        // 1 December 2026 is a Tuesday → one blank cell.
        val g = Formats.monthGrid("2026-12")
        assertEquals(null, g[0])
        assertEquals(1, g[1])
        assertEquals(32, g.size)
    }

    @Test
    fun serverTimesAreReadWithTheirOffset() {
        val utc = Formats.isoMillis("2026-12-10T10:00:00+00:00")!!
        assertEquals(utc, Formats.isoMillis("2026-12-10T15:00:00+05:00"))
        assertEquals(utc, Formats.isoMillis("2026-12-10T10:00:00Z"))
        assertEquals(utc, Formats.isoMillis("2026-12-10T10:00:00.000000Z"))
        assertEquals(null, Formats.isoMillis("bad"))
    }

    @Test
    fun addsDaysAcrossMonthsAndYears() {
        assertEquals("2026-12-11", Formats.addDays("2026-12-10", 1))
        assertEquals("2027-01-02", Formats.addDays("2026-12-31", 2))
        assertEquals("2026-11-30", Formats.addDays("2026-12-01", -1))
    }

    @Test
    fun readsClockTimes() {
        org.junit.Assert.assertEquals(555, Formats.minutesOf("09:15"))
        org.junit.Assert.assertEquals(555, Formats.minutesOf("9:15:00"))
        org.junit.Assert.assertNull(Formats.minutesOf("later"))
        org.junit.Assert.assertNull(Formats.minutesOf(null))
    }
}
