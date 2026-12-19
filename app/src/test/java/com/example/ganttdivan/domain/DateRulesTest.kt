package com.example.ganttdivan.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DateRulesTest {
    private fun d(day: Int) = LocalDate.of(2026, 12, day)
    private fun task(desc: String = "", due: LocalDate? = null, deadline: LocalDate? = null, rec: Boolean = false) =
        Task("1", "p", null, null, "t", desc, dueDate = due, deadlineDate = deadline, isRecurring = rec)

    @Test fun no_dates_is_unscheduled() = assertNull(DateRules.taskRange(task()))

    @Test fun due_only_is_one_day() = assertEquals(DateRange(d(10), d(10)), DateRules.taskRange(task(due = d(10))))

    @Test fun tag_and_deadline() =
        assertEquals(DateRange(d(3), d(20)), DateRules.taskRange(task("[start=2026-12-03]", due = d(10), deadline = d(20))))

    @Test fun tag_start_due_end() =
        assertEquals(DateRange(d(3), d(10)), DateRules.taskRange(task("[start=2026-12-03]", due = d(10))))

    @Test fun due_start_deadline_end() =
        assertEquals(DateRange(d(10), d(15)), DateRules.taskRange(task(due = d(10), deadline = d(15))))

    @Test fun deadline_only() = assertEquals(DateRange(d(15), d(15)), DateRules.taskRange(task(deadline = d(15))))

    @Test fun tag_only() = assertEquals(DateRange(d(4), d(4)), DateRules.taskRange(task("[start=2026-12-04]")))

    @Test fun start_after_end_collapses_to_end() {
        assertEquals(DateRange(d(5), d(5)), DateRules.taskRange(task("[start=2026-12-09]", deadline = d(5))))
        assertEquals(DateRange(d(5), d(5)), DateRules.taskRange(task(due = d(12), deadline = d(5))))
    }

    @Test fun recurring_not_editable() {
        assertFalse(DateRules.isEditable(task(due = d(1), rec = true)))
        assertTrue(DateRules.isEditable(task(due = d(1))))
    }

    @Test fun envelope() {
        assertNull(DateRules.envelope(listOf(null)))
        assertEquals(DateRange(d(1), d(9)), DateRules.envelope(listOf(DateRange(d(3), d(9)), null, DateRange(d(1), d(2)))))
    }
}
