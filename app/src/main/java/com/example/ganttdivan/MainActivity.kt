package com.example.ganttdivan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ganttdivan.ui.AppViewModel
import com.example.ganttdivan.ui.GanttScreen
import com.example.ganttdivan.ui.HelpScreen
import com.example.ganttdivan.ui.SettingsScreen
import com.example.ganttdivan.ui.theme.GanttdIvanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GanttdIvanTheme {
                val vm: AppViewModel = viewModel(factory = AppViewModel.Factory)
                val state by vm.state.collectAsStateWithLifecycle()
                val snackbar = remember { SnackbarHostState() }
                var settingsOpen by rememberSaveable { mutableStateOf(false) }
                var helpOpen by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(vm) { vm.events.collect { snackbar.showSnackbar(it) } }

                val needsToken = state.loaded && !state.settings.hasToken
                if (helpOpen) {
                    HelpScreen(onBack = { helpOpen = false })
                } else if (settingsOpen || needsToken) {
                    BackHandler(enabled = settingsOpen && !needsToken) { settingsOpen = false }
                    SettingsScreen(
                        state, vm, snackbar,
                        onBack = if (needsToken) null else ({ settingsOpen = false }),
                        onOpenHelp = { helpOpen = true },
                    )
                } else {
                    GanttScreen(state, vm, snackbar, onOpenSettings = { settingsOpen = true }, onOpenHelp = { helpOpen = true })
                }
            }
        }
    }
}
