package com.example.ganttdivan.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RollUpTest {
    private fun d(day: Int) = LocalDate.of(2026, 12, day)
    private val p = Project("p", "Projet", "blue")
    private val s1 = Section("s1", "p", "A", 1)
    private val s2 = Section("s2", "p", "B", 2)
    private fun t(id: String, section: String?, due: LocalDate?, deadline: LocalDate? = null, parent: String? = null, order: Int = 0) =
        Task(id, "p", section, parent, id, "", order, dueDate = due, deadlineDate = deadline)

    @Test fun section_and_project_envelopes() {
        val tree = RollUp.build(
            listOf(p), listOf(s1, s2),
            listOf(
                t("a", "s1", d(5), d(8)),
                t("b", "s1", d(2)),
                t("c", "s2", null),
                t("loose", null, d(20), d(25)),
            ),
        )
        val pn = tree.projects.single()
        assertEquals(DateRange(d(2), d(8)), pn.sections[0].range)
        assertNull(pn.sections[1].range)
        assertEquals(DateRange(d(2), d(25)), pn.range)
        assertEquals(listOf("c"), tree.unscheduled.map { it.id })
    }

    @Test fun overrides_recompute_rollup() {
        val tree = RollUp.build(listOf(p), listOf(s1), listOf(t("a", "s1", d(5))), mapOf("a" to DateRange(d(10), d(12))))
        assertEquals(DateRange(d(10), d(12)), tree.projects[0].sections[0].range)
        assertEquals(DateRange(d(10), d(12)), tree.projects[0].range)
    }

    @Test fun unknown_section_goes_loose() {
        val tree = RollUp.build(listOf(p), emptyList(), listOf(t("a", "ghost", d(5))))
        assertEquals(listOf("a"), tree.projects[0].looseTasks.map { it.task.id })
    }

    @Test fun subtasks_follow_parent_with_depth() {
        val tree = RollUp.build(
            listOf(p), emptyList(),
            listOf(t("child", null, d(3), parent = "parent"), t("parent", null, d(1), order = 1), t("other", null, d(2), order = 0)),
        )
        val loose = tree.projects[0].looseTasks
        assertEquals(listOf("other", "parent", "child"), loose.map { it.task.id })
        assertEquals(listOf(0, 0, 1), loose.map { it.depth })
    }

    @Test fun empty_project_has_no_range() {
        assertNull(RollUp.build(listOf(p), emptyList(), emptyList()).projects[0].range)
    }
}
