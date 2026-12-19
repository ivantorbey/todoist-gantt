package com.example.ganttdivan.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: String,
    val childOrder: Int,
)

@Entity(tableName = "sections")
data class SectionEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val sectionOrder: Int,
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val sectionId: String?,
    val parentId: String?,
    val content: String,
    val description: String,
    val childOrder: Int,
    /** YYYY-MM-DD */
    val dueDate: String?,
    val dueRecurring: Boolean,
    val deadlineDate: String?,
)
