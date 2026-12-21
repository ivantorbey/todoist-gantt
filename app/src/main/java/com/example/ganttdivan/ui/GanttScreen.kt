package com.example.ganttdivan.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.ganttdivan.domain.DateRange
import com.example.ganttdivan.domain.DateRules
import com.example.ganttdivan.domain.GanttLayout
import com.example.ganttdivan.domain.RowKind
import com.example.ganttdivan.domain.Task
import com.example.ganttdivan.domain.ZoomLevel
import com.example.ganttdivan.ui.gantt.GanttChart
import com.example.ganttdivan.ui.gantt.projectColor
import com.example.ganttdivan.ui.gantt.rememberGanttState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LONG_FMT = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GanttScreen(
    state: GanttUiState,
    vm: AppViewModel,
    snackbar: SnackbarHostState,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit = {},
    editingEnabled: Boolean = true,
) {
    val gantt = rememberGanttState(state.settings.defaultView)
    val today = remember { LocalDate.now() }
    var selectedTask by rememberSaveable { mutableStateOf<String?>(null) }
    var showUnscheduled by rememberSaveable { mutableStateOf(false) }

    // Applique la vue par défaut dès qu'elle est connue (lecture DataStore asynchrone).
    LaunchedEffect(state.loaded, state.settings.defaultView) {
        if (state.loaded) {
            gantt.setZoom(state.settings.defaultView)
            gantt.center(today)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Todoist Gantt") },
                actions = {
                    IconButton(onClick = { vm.refresh() }) { Icon(Icons.Default.Refresh, "Actualiser") }
                    IconButton(onClick = onOpenHelp) { Icon(Icons.Outlined.Info, "Guide d'utilisation") }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, "Réglages") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = { gantt.center(today) }) { Text("Aujourd'hui") }
                val zoom = gantt.zoom
                SingleChoiceSegmentedButtonRow {
                    ZoomLevel.entries.forEachIndexed { i, level ->
                        SegmentedButton(
                            selected = zoom == level,
                            onClick = { gantt.setZoom(level) },
                            shape = SegmentedButtonDefaults.itemShape(i, ZoomLevel.entries.size),
                            label = { Text(level.label(), maxLines = 1) },
                            icon = {},
                        )
                    }
                }
            }
            HorizontalDivider()

            if (state.loaded && state.rows.isEmpty() && state.unscheduled.isEmpty()) {
                EmptyState(state.settings.hasToken, onOpenSettings, Modifier.weight(1f))
            } else {
                GanttChart(
                    rows = state.rows,
                    state = gantt,
                    today = today,
                    onToggle = { row ->
                        vm.toggle(if (row.kind == RowKind.PROJECT) GanttLayout.projectKey(row.id) else GanttLayout.sectionKey(row.id))
                    },
                    onTaskTap = { selectedTask = it },
                    onPreview = vm::setPreview,
                    onDragEnd = if (editingEnabled) vm::commitDates else null,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }

            UnscheduledPanel(state.unscheduled, showUnscheduled, { showUnscheduled = !showUnscheduled }) { selectedTask = it }
        }
    }

    val task = selectedTask?.let { id ->
        state.tree.findTask(id)?.let { it.task to it.range } ?: state.unscheduled.firstOrNull { it.id == id }?.let { it to null }
    }
    if (task != null) {
        val (t, range) = task
        val project = state.allProjects.firstOrNull { it.id == t.projectId }
        val section = state.tree.projects.flatMap { it.sections }.firstOrNull { it.section.id == t.sectionId }?.section
        TaskSheet(t, range, project?.name, project?.color, section?.name) { selectedTask = null }
    }
}

fun ZoomLevel.label() = when (this) {
    ZoomLevel.DAY -> "Jour"
    ZoomLevel.WEEK -> "Semaine"
    ZoomLevel.MONTH -> "Mois"
}

@Composable
private fun EmptyState(hasToken: Boolean, onOpenSettings: () -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            if (hasToken) "Aucune tâche à afficher. Vérifiez les projets choisis dans les réglages."
            else "Ajoutez votre token Todoist pour afficher vos projets.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.padding(8.dp))
        Button(onClick = onOpenSettings) { Text("Ouvrir les réglages") }
    }
}

@Composable
private fun UnscheduledPanel(tasks: List<Task>, expanded: Boolean, onToggle: () -> Unit, onTap: (String) -> Unit) {
    if (tasks.isEmpty()) return
    Surface(tonalElevation = 2.dp) {
        Column {
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Non planifié (${tasks.size})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(if (expanded) "▾" else "▴")
            }
            if (expanded) {
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(tasks, key = { it.id }) { t ->
                        Text(
                            t.content,
                            Modifier.fillMaxWidth().clickable { onTap(t.id) }.padding(horizontal = 24.dp, vertical = 10.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskSheet(
    task: Task,
    range: DateRange?,
    projectName: String?,
    projectColorName: String?,
    sectionName: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
            Text(task.content, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.padding(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (projectColorName != null) {
                    Text("●", color = projectColor(projectColorName))
                    Spacer(Modifier.width(6.dp))
                }
                Text(listOfNotNull(projectName, sectionName).joinToString(" › "), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.padding(8.dp))
            if (range == null) {
                Text("Non planifiée", style = MaterialTheme.typography.bodyLarge)
            } else {
                Text("Début : ${LONG_FMT.format(range.start)}", style = MaterialTheme.typography.bodyLarge)
                Text("Fin : ${LONG_FMT.format(range.end)}", style = MaterialTheme.typography.bodyLarge)
                Text("Durée : ${range.days} jour(s)", style = MaterialTheme.typography.bodyMedium)
            }
            if (!DateRules.isEditable(task)) {
                Spacer(Modifier.padding(4.dp))
                Text(
                    "↻ Tâche récurrente : prochaine occurrence affichée, non éditable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.padding(12.dp))
            Button(
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, task.url.toUri())) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Ouvrir dans Todoist") }
        }
    }
}
