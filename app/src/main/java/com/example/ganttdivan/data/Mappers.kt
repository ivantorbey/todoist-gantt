package com.example.ganttdivan.data

import com.example.ganttdivan.data.api.ProjectDto
import com.example.ganttdivan.data.api.SectionDto
import com.example.ganttdivan.data.api.TaskDto
import com.example.ganttdivan.data.db.ProjectEntity
import com.example.ganttdivan.data.db.SectionEntity
import com.example.ganttdivan.data.db.TaskEntity
import com.example.ganttdivan.domain.Project
import com.example.ganttdivan.domain.Section
import com.example.ganttdivan.domain.Task
import java.time.LocalDate

/** Garde uniquement la partie date (une due peut contenir une heure : 2026-12-20T10:00:00). */
internal fun String?.datePart(): String? = this?.takeIf { it.length >= 10 }?.substring(0, 10)

internal fun String?.toLocalDateOrNull(): LocalDate? =
    this?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

fun ProjectDto.toEntity() = ProjectEntity(id, name, color, childOrder)
fun SectionDto.toEntity() = SectionEntity(id, projectId, name, sectionOrder)
fun TaskDto.toEntity() = TaskEntity(
    id, projectId, sectionId, parentId, content, description, childOrder,
    due?.date.datePart(), due?.isRecurring == true, deadline?.date.datePart(),
)

fun ProjectEntity.toDomain() = Project(id, name, color, childOrder)
fun SectionEntity.toDomain() = Section(id, projectId, name, sectionOrder)
fun TaskEntity.toDomain() = Task(
    id, projectId, sectionId, parentId, content, description, childOrder,
    dueDate.toLocalDateOrNull(), dueRecurring, deadlineDate.toLocalDateOrNull(),
)
