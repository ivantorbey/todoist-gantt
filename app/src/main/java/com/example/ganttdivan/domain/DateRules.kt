package com.example.ganttdivan.domain

import java.time.LocalDate

object DateRules {
    /**
     * Début = balise [start=…] sinon due.date ; fin = deadline sinon due.date.
     * Si une seule borne est connue, la tâche dure un jour. Si début > fin, début = fin.
     * Retourne null pour une tâche non planifiée.
     */
    fun taskRange(task: Task): DateRange? =
        taskRange(StartTag.parse(task.description), task.dueDate, task.deadlineDate)

    fun taskRange(tagStart: LocalDate?, due: LocalDate?, deadline: LocalDate?): DateRange? {
        val start = tagStart ?: due
        val end = deadline ?: due
        if (start == null && end == null) return null
        val s = start ?: end!!
        val e = end ?: s
        return if (s.isAfter(e)) DateRange(e, e) else DateRange(s, e)
    }

    /** Une tâche récurrente (prochaine occurrence) n'est pas éditable. */
    fun isEditable(task: Task): Boolean = !task.isRecurring

    /** Enveloppe min/max d'un ensemble de plages ; null si vide. */
    fun envelope(ranges: Iterable<DateRange?>): DateRange? =
        ranges.filterNotNull().reduceOrNull { acc, r -> acc.union(r) }
}
