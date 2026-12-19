package com.example.ganttdivan.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GanttLayoutTest {
    private fun d(day: Int) = LocalDate.of(2026, 12, day)
    private val p = Project("p", "Projet", "blue")
    private val s = Section("s", "p", "Sec")
    private val tree = RollUp.build(
        listOf(p), listOf(s, Section("empty", "p", "Vide")),
        listOf(
            Task("loose", "p", null, null, "Loose", "", dueDate = d(1)),
            Task("t1", "p", "s", null, "T1", "", dueDate = d(4), deadlineDate = d(6)),
            Task("rec", "p", "s", null, "Rec", "", dueDate = d(7), isRecurring = true),
        ),
    )

    @Test fun rows_full_tree() {
        val rows = GanttLayout.rows(tree, emptySet())
        assertEquals(listOf("p", "loose", "s", "t1", "rec"), rows.map { it.id })
        assertEquals(listOf(0, 1, 1, 2, 2), rows.map { it.depth })
        assertEquals(DateRange(d(1), d(7)), rows[0].range)
        assertTrue(rows[3].editable)
        assertFalse(rows[4].editable)
        assertFalse(rows[0].editable)
    }

    @Test fun collapse_section_and_project() {
        assertEquals(listOf("p", "loose", "s"), GanttLayout.rows(tree, setOf("s:s")).map { it.id })
        val rows = GanttLayout.rows(tree, setOf("p:p"))
        assertEquals(listOf("p"), rows.map { it.id })
        assertFalse(rows[0].expanded)
    }

    @Test fun timeline_bounds_include_today() {
        val rows = GanttLayout.rows(tree, emptySet())
        val b = GanttLayout.timelineBounds(rows, LocalDate.of(2027, 1, 10), padBefore = 2, padAfter = 3)
        assertEquals(DateRange(LocalDate.of(2026, 11, 29), LocalDate.of(2027, 1, 13)), b)
    }

    @Test fun scale_projection() {
        val sc = TimeScale(d(1), 10f)
        assertEquals(30f, sc.x(d(4)))
        assertEquals(d(4), sc.dateAt(35f))
        assertEquals(LocalDate.of(2026, 11, 30), sc.dateAt(-0.1f))
        assertEquals(30f to 60f, sc.barSpan(DateRange(d(4), d(6))))
        assertEquals(2, sc.deltaDays(16f))
        assertEquals(-1, sc.deltaDays(-14f))
        assertEquals(0, sc.deltaDays(4f))
    }

    @Test fun ticks_per_zoom() {
        assertEquals(3, GanttLayout.ticks(d(1), d(3), ZoomLevel.DAY).size)
        val weeks = GanttLayout.ticks(d(2), d(20), ZoomLevel.WEEK)
        assertEquals(listOf(LocalDate.of(2026, 11, 30), d(7), d(14)), weeks)
        assertEquals(listOf(d(1), LocalDate.of(2027, 1, 1)), GanttLayout.ticks(d(15), LocalDate.of(2027, 1, 3), ZoomLevel.MONTH))
    }

    @Test fun zoom_thresholds() {
        assertEquals(ZoomLevel.DAY, GanttLayout.zoomFor(GanttLayout.dayWidthFor(ZoomLevel.DAY)))
        assertEquals(ZoomLevel.WEEK, GanttLayout.zoomFor(GanttLayout.dayWidthFor(ZoomLevel.WEEK)))
        assertEquals(ZoomLevel.MONTH, GanttLayout.zoomFor(GanttLayout.dayWidthFor(ZoomLevel.MONTH)))
        assertEquals(GanttLayout.MIN_DAY_WIDTH, GanttLayout.clampDayWidth(0f))
    }

    @Test fun drag_math() {
        val r = DateRange(d(4), d(6))
        assertEquals(DateRange(d(6), d(8)), DragMath.apply(r, DragMode.MOVE, 2))
        assertEquals(DateRange(d(2), d(6)), DragMath.apply(r, DragMode.RESIZE_START, -2))
        assertEquals(DateRange(d(6), d(6)), DragMath.apply(r, DragMode.RESIZE_START, 5))
        assertEquals(DateRange(d(4), d(4)), DragMath.apply(r, DragMode.RESIZE_END, -9))
    }

    @Test fun hit_zones() {
        assertNull(DragMath.hit(0f, 100f, 200f, 10f))
        assertEquals(DragMode.RESIZE_START, DragMath.hit(95f, 100f, 200f, 10f))
        assertEquals(DragMode.MOVE, DragMath.hit(150f, 100f, 200f, 10f))
        assertEquals(DragMode.RESIZE_END, DragMath.hit(205f, 100f, 200f, 10f))
        // Barre étroite : le centre reste un déplacement.
        assertEquals(DragMode.MOVE, DragMath.hit(106f, 100f, 112f, 10f))
    }
}
