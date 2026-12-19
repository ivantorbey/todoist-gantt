package com.example.ganttdivan.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ganttdivan.GanttApp
import com.example.ganttdivan.data.NoTokenException
import com.example.ganttdivan.data.Settings
import com.example.ganttdivan.data.SettingsStore
import com.example.ganttdivan.data.TodoistRepository
import com.example.ganttdivan.domain.DateRange
import com.example.ganttdivan.domain.GanttLayout
import com.example.ganttdivan.domain.GanttRow
import com.example.ganttdivan.domain.GanttTree
import com.example.ganttdivan.domain.Project
import com.example.ganttdivan.domain.RollUp
import com.example.ganttdivan.domain.Task
import com.example.ganttdivan.domain.ZoomLevel
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GanttUiState(
    val loaded: Boolean = false,
    val settings: Settings = Settings(),
    val allProjects: List<Project> = emptyList(),
    val tree: GanttTree = GanttTree(emptyList(), emptyList()),
    val rows: List<GanttRow> = emptyList(),
    val refreshing: Boolean = false,
) {
    val unscheduled: List<Task> get() = tree.unscheduled
}

class AppViewModel(
    private val repo: TodoistRepository,
    private val store: SettingsStore,
) : ViewModel() {
    private val collapsed = MutableStateFlow<Set<String>>(emptySet())
    /** Plage provisoire pendant un geste (recalcul immédiat des sections/projets). */
    private val preview = MutableStateFlow<Pair<String, DateRange>?>(null)
    /** Modifications envoyées mais pas encore confirmées/annulées par l'API. */
    private val pending = MutableStateFlow<Map<String, DateRange>>(emptyMap())
    private val overrides = combine(preview, pending) { prev, pend -> prev?.let { pend + it } ?: pend }
    private val refreshing = MutableStateFlow(false)
    private val messages = Channel<String>(Channel.BUFFERED)
    val events = messages.receiveAsFlow()

    val state: StateFlow<GanttUiState> = combine(
        repo.data, store.settings, collapsed, overrides, refreshing,
    ) { data, settings, coll, over, refr ->
        val sel = settings.selectedProjects
        val projects = if (sel == null) data.projects else data.projects.filter { it.id in sel }
        val ids = projects.map { it.id }.toSet()
        val tree = RollUp.build(
            projects,
            data.sections.filter { it.projectId in ids },
            data.tasks.filter { it.projectId in ids },
            over,
        )
        GanttUiState(true, settings, data.projects, tree, GanttLayout.rows(tree, coll), refr)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GanttUiState())

    init {
        refresh(silent = true)
    }

    fun refresh(silent: Boolean = false) {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            try {
                repo.refresh()
            } catch (_: NoTokenException) {
                if (!silent) messages.send("Configurez d'abord votre token Todoist")
            } catch (e: Exception) {
                messages.send("Actualisation impossible : ${e.friendly()}")
            } finally {
                refreshing.value = false
            }
        }
    }

    fun toggle(key: String) = collapsed.update { if (key in it) it - key else it + key }

    fun setPreview(taskId: String, range: DateRange?) {
        preview.value = range?.let { taskId to it }
    }

    fun commitDates(taskId: String, range: DateRange) {
        pending.update { it + (taskId to range) }
        preview.value = null
        viewModelScope.launch {
            try {
                repo.updateTaskDates(taskId, range)
            } catch (e: Exception) {
                messages.send("Échec de la mise à jour, modification annulée : ${e.friendly()}")
            } finally {
                pending.update { it - taskId }
            }
        }
    }

    suspend fun testToken(token: String): String {
        val t = token.ifBlank { store.token().orEmpty() }
        if (t.isBlank()) return "Saisissez un token"
        return repo.testToken(t).fold({ "Connexion réussie ✔" }, { "Échec : ${it.friendly()}" })
    }

    fun saveToken(token: String) = viewModelScope.launch {
        store.setToken(token)
        refresh()
    }

    fun setSelectedProjects(ids: Set<String>?) = viewModelScope.launch { store.setSelectedProjects(ids) }
    fun setDefaultView(view: ZoomLevel) = viewModelScope.launch { store.setDefaultView(view) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as GanttApp
                AppViewModel(app.container.repository, app.container.settings)
            }
        }
    }
}

private fun Throwable.friendly(): String = when (this) {
    is ResponseException -> when (response.status.value) {
        401, 403 -> "token refusé (HTTP ${response.status.value})"
        else -> "HTTP ${response.status.value}"
    }
    is java.net.UnknownHostException -> "pas de connexion réseau"
    else -> message ?: javaClass.simpleName
}
