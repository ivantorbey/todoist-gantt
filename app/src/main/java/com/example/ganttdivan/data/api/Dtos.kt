package com.example.ganttdivan.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Page<T>(
    val results: List<T> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
data class ProjectDto(
    val id: String,
    val name: String,
    val color: String = "charcoal",
    @SerialName("child_order") val childOrder: Int = 0,
    @SerialName("is_archived") val isArchived: Boolean = false,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("inbox_project") val inboxProject: Boolean = false,
)

@Serializable
data class SectionDto(
    val id: String,
    @SerialName("project_id") val projectId: String,
    val name: String,
    @SerialName("section_order") val sectionOrder: Int = 0,
    @SerialName("is_archived") val isArchived: Boolean = false,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class DueDto(
    val date: String? = null,
    @SerialName("is_recurring") val isRecurring: Boolean = false,
    val string: String? = null,
)

@Serializable
data class DeadlineDto(val date: String? = null)

@Serializable
data class TaskDto(
    val id: String,
    @SerialName("project_id") val projectId: String,
    @SerialName("section_id") val sectionId: String? = null,
    @SerialName("parent_id") val parentId: String? = null,
    val content: String = "",
    val description: String = "",
    @SerialName("child_order") val childOrder: Int = 0,
    val due: DueDto? = null,
    val deadline: DeadlineDto? = null,
    val checked: Boolean = false,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class TaskUpdate(
    val description: String,
    @SerialName("deadline_date") val deadlineDate: String,
)
