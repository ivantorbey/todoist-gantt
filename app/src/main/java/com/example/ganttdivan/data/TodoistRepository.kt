package com.example.ganttdivan.data

import com.example.ganttdivan.data.api.TaskUpdate
import com.example.ganttdivan.data.api.TodoistApi
import com.example.ganttdivan.data.db.GanttDao
import com.example.ganttdivan.domain.DateRange
import com.example.ganttdivan.domain.Project
import com.example.ganttdivan.domain.Section
import com.example.ganttdivan.domain.StartTag
import com.example.ganttdivan.domain.Task
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class CachedData(val projects: List<Project>, val sections: List<Section>, val tasks: List<Task>)

class NoTokenException : IllegalStateException("Aucun token Todoist configuré")

class TodoistRepository(
    private val api: TodoistApi,
    private val dao: GanttDao,
    private val settings: SettingsStore,
) {
    val data: Flow<CachedData> = combine(dao.projects(), dao.sections(), dao.tasks()) { p, s, t ->
        CachedData(p.map { it.toDomain() }, s.map { it.toDomain() }, t.map { it.toDomain() })
    }

    suspend fun testToken(token: String): Result<Unit> = runCatching { api.check(token.trim()) }

    /** Télécharge projets, sections et tâches (toutes pages) et remplace le cache. */
    suspend fun refresh() = coroutineScope {
        val token = settings.token() ?: throw NoTokenException()
        val p = async { api.projects(token) }
        val s = async { api.sections(token) }
        val t = async { api.tasks(token) }
        dao.replaceAll(
            p.await().filter { !it.isArchived && !it.isDeleted }.map { it.toEntity() },
            s.await().filter { !it.isArchived && !it.isDeleted }.map { it.toEntity() },
            t.await().filter { !it.checked && !it.isDeleted }.map { it.toEntity() },
        )
        settings.setLastSync(System.currentTimeMillis())
    }

    /**
     * Mise à jour optimiste des dates d'une tâche : balise [start=…] dans la description et
     * deadline_date. En cas d'échec, l'état précédent est restauré et l'erreur propagée.
     */
    suspend fun updateTaskDates(taskId: String, range: DateRange) {
        val token = settings.token() ?: throw NoTokenException()
        val before = dao.task(taskId) ?: error("Tâche introuvable")
        require(!before.dueRecurring) { "Tâche récurrente non éditable" }
        val update = TaskUpdate(StartTag.upsert(before.description, range.start), range.end.toString())
        dao.upsertTask(before.copy(description = update.description, deadlineDate = update.deadlineDate))
        try {
            val updated = api.updateTask(token, taskId, update)
            dao.upsertTask(updated.toEntity())
        } catch (e: Throwable) {
            dao.upsertTask(before)
            throw e
        }
    }
}
