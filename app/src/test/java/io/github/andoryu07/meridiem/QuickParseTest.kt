package io.github.andoryu07.meridiem

import io.github.andoryu07.meridiem.core.ParsedField
import io.github.andoryu07.meridiem.core.QuickParse
import io.github.andoryu07.meridiem.core.Repeat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class QuickParseTest {
    private val now = LocalDateTime.of(2026, 12, 25, 12, 0) // a Friday
    private val today = now.toLocalDate()
    private fun parse(text: String, ignore: Set<ParsedField> = emptySet()) = QuickParse.parse(text, now, ignore)

    @Test fun plainTitleIsUntouched() {
        val p = parse("Buy 5 apples and a sun hat")
        assertEquals("Buy 5 apples and a sun hat", p.title)
        assertNull(p.date)
        assertNull(p.minute)
    }

    @Test fun dateAndTime() {
        val p = parse("Call the dentist tomorrow 14:30")
        assertEquals("Call the dentist", p.title)
        assertEquals(today.plusDays(1), p.date)
        assertEquals(14 * 60 + 30, p.minute)
    }

    @Test fun amPm() {
        assertEquals(17 * 60, parse("Gym at 5pm").minute)
        assertEquals(0, parse("Launch 12 am").minute)
        assertEquals(12 * 60 + 15, parse("Lunch 12:15 pm").minute)
    }

    @Test fun bareTimeInThePastMeansTomorrow() {
        assertEquals(today.plusDays(1), parse("Run at 7").date)
        assertEquals(today, parse("Run at 19").date)
    }

    @Test fun repeats() {
        val p = parse("Water plants every monday and thursday at 18:00")
        assertEquals("Water plants", p.title)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), p.repeat?.days)
        assertEquals(LocalDate.of(2026, 12, 28), p.date)
        assertEquals(Repeat(Repeat.Unit.DAY, 2), parse("Vitamins every other day").repeat)
        assertEquals("Rent", parse("Rent monthly").title)
    }

    @Test fun listsAndStars() {
        val p = parse("Send invoice #Work !")
        assertEquals("Send invoice", p.title)
        assertEquals("Work", p.listName)
        assertTrue(p.starred)
    }

    @Test fun writtenDates() {
        assertEquals(LocalDate.of(2027, 1, 15), parse("Exam 15 jan").date)
        assertEquals(LocalDate.of(2027, 1, 15), parse("Exam January 15th").date)
        assertEquals(LocalDate.of(2027, 1, 15), parse("Exam 15.1.").date)
        assertEquals(LocalDate.of(2028, 2, 29), parse("Leap 29. 2. 2028").date)
        assertEquals(today.plusWeeks(2), parse("Review in 2 weeks").date)
        assertEquals("Release 1.2.3", parse("Release 1.2.3").title)
    }

    @Test fun relativeTimeCrossesMidnight() {
        val late = QuickParse.parse("Check oven in 30 minutes", LocalDateTime.of(2026, 12, 25, 23, 45))
        assertEquals(LocalDate.of(2026, 12, 26), late.date)
        assertEquals(15, late.minute)
        assertEquals("Check oven", late.title)
    }

    @Test fun nextWeekdayIsNeverToday() {
        assertEquals(today.plusDays(7), parse("Pub friday").date)
        assertEquals(today, parse("Pub this friday").date)
    }

    @Test fun ignoredFieldStaysInTheTitle() {
        val p = parse("Watch Tomorrow Never Dies", setOf(ParsedField.DATE))
        assertEquals("Watch Tomorrow Never Dies", p.title)
        assertNull(p.date)
    }
}
