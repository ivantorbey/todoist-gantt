package com.example.ganttdivan

import android.app.Application
import android.content.Context
import com.example.ganttdivan.data.RefreshWorker
import com.example.ganttdivan.data.SettingsStore
import com.example.ganttdivan.data.TodoistRepository
import com.example.ganttdivan.data.api.TodoistApi
import com.example.ganttdivan.data.db.GanttDatabase

/** Conteneur de dépendances manuel (pas de Hilt). */
class AppContainer(context: Context) {
    val settings = SettingsStore(context)
    val repository = TodoistRepository(TodoistApi(), GanttDatabase.create(context).dao(), settings)
}

class GanttApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RefreshWorker.schedule(this)
    }
}
