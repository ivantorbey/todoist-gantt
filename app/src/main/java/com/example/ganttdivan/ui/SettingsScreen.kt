package com.example.ganttdivan.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ganttdivan.domain.ZoomLevel
import com.example.ganttdivan.ui.gantt.projectColor
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: GanttUiState,
    vm: AppViewModel,
    snackbar: SnackbarHostState,
    onBack: (() -> Unit)?,
    onOpenHelp: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var token by rememberSaveable { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    val settings = state.settings
    val focus = LocalFocusManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Réglages") },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenHelp) { Icon(Icons.Outlined.Info, "Guide d'utilisation") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Token API Todoist", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (settings.hasToken) "Un token est enregistré (chiffré sur l'appareil). Saisissez-en un nouveau pour le remplacer."
                    else "Todoist › Paramètres › Intégrations › Développeur › Token API.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it; testResult = null },
                    label = { Text("Token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { showToken = !showToken }) { Text(if (showToken) "Masquer" else "Voir") }
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        enabled = !testing && (token.isNotBlank() || settings.hasToken),
                        onClick = {
                            testing = true
                            scope.launch {
                                testResult = vm.testToken(token)
                                testing = false
                            }
                        },
                    ) { Text(if (testing) "Test…" else "Tester") }
                    Button(
                        enabled = token.isNotBlank(),
                        onClick = {
                            focus.clearFocus()
                            vm.saveToken(token)
                            token = ""
                            testResult = "Token enregistré, synchronisation…"
                        },
                    ) { Text("Enregistrer") }
                }
                testResult?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

                HorizontalDivider()
                Text("Vue par défaut", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow {
                    ZoomLevel.entries.forEachIndexed { i, level ->
                        SegmentedButton(
                            selected = settings.defaultView == level,
                            onClick = { vm.setDefaultView(level) },
                            shape = SegmentedButtonDefaults.itemShape(i, ZoomLevel.entries.size),
                            label = { Text(level.label()) },
                        )
                    }
                }

                HorizontalDivider()
                Text("Projets affichés", style = MaterialTheme.typography.titleMedium)
                if (state.allProjects.isEmpty()) {
                    Text(
                        "Aucun projet en cache : enregistrez un token puis actualisez.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val selected = settings.selectedProjects
                    CheckRow("Tous les projets", selected == null, null) {
                        vm.setSelectedProjects(if (selected == null) emptySet() else null)
                    }
                    state.allProjects.forEach { p ->
                        val checked = selected == null || p.id in selected
                        CheckRow(p.name, checked, p.color) {
                            val base = selected ?: state.allProjects.map { it.id }.toSet()
                            val next = if (checked) base - p.id else base + p.id
                            vm.setSelectedProjects(if (next.size == state.allProjects.size) null else next)
                        }
                    }
                }

                HorizontalDivider()
                Text("Synchronisation", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (settings.lastSync == 0L) "Jamais synchronisé."
                    else "Dernière synchronisation : ${DateFormat.getDateTimeInstance().format(Date(settings.lastSync))}. " +
                        "Rafraîchissement automatique toutes les 30 min.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(enabled = settings.hasToken && !state.refreshing, onClick = { vm.refresh() }) {
                    Text(if (state.refreshing) "Synchronisation…" else "Actualiser maintenant")
                }
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, color: String?, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        if (color != null) Text("● ", color = projectColor(color))
        Text(label)
    }
}
