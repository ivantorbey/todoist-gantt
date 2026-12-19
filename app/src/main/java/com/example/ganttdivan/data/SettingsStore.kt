package com.example.ganttdivan.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ganttdivan.domain.ZoomLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

data class Settings(
    val hasToken: Boolean = false,
    /** Projets affichés ; null = tous. */
    val selectedProjects: Set<String>? = null,
    val defaultView: ZoomLevel = ZoomLevel.WEEK,
    val lastSync: Long = 0L,
)

class SettingsStore(private val context: Context) {
    private val tokenKey = stringPreferencesKey("token_enc")
    private val projectsKey = stringSetPreferencesKey("projects")
    private val allProjectsKey = stringPreferencesKey("all_projects")
    private val viewKey = stringPreferencesKey("default_view")
    private val syncKey = longPreferencesKey("last_sync")

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            hasToken = p[tokenKey] != null,
            selectedProjects = if (p[allProjectsKey] == "false") p[projectsKey].orEmpty() else null,
            defaultView = p[viewKey]?.let { runCatching { ZoomLevel.valueOf(it) }.getOrNull() } ?: ZoomLevel.WEEK,
            lastSync = p[syncKey] ?: 0L,
        )
    }

    suspend fun token(): String? = context.dataStore.data.first()[tokenKey]?.let(TokenCrypto::decrypt)

    suspend fun setToken(token: String?) = context.dataStore.edit {
        if (token.isNullOrBlank()) it.remove(tokenKey) else it[tokenKey] = TokenCrypto.encrypt(token.trim())
    }

    suspend fun setSelectedProjects(ids: Set<String>?) = context.dataStore.edit {
        if (ids == null) {
            it[allProjectsKey] = "true"; it.remove(projectsKey)
        } else {
            it[allProjectsKey] = "false"; it[projectsKey] = ids
        }
    }

    suspend fun setDefaultView(view: ZoomLevel) = context.dataStore.edit { it[viewKey] = view.name }

    suspend fun setLastSync(time: Long) = context.dataStore.edit { it[syncKey] = time }
}
