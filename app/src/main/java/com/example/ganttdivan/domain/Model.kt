package com.example.ganttdivan.domain

import java.time.LocalDate

/** Plage de dates inclusive [start, end]. */
data class DateRange(val start: LocalDate, val end: LocalDate) {
    init {
        require(!start.isAfter(end)) { "start ($start) > end ($end)" }
    }

    /** Nombre de jours couverts (bornes incluses). */
    val days: Long get() = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1

    fun union(other: DateRange) = DateRange(minOf(start, other.start), maxOf(end, other.end))
}

data class Project(
    val id: String,
    val name: String,
    val color: String,
    val order: Int = 0,
)

data class Section(
    val id: String,
    val projectId: String,
    val name: String,
    val order: Int = 0,
)

data class Task(
    val id: String,
    val projectId: String,
    val sectionId: String?,
    val parentId: String?,
    val content: String,
    val description: String,
    val order: Int = 0,
    val dueDate: LocalDate? = null,
    val isRecurring: Boolean = false,
    val deadlineDate: LocalDate? = null,
) {
    val url: String get() = "https://app.todoist.com/app/task/$id"
}

enum class ZoomLevel { DAY, WEEK, MONTH }
