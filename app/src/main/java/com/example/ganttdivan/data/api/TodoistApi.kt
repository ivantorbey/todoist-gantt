package com.example.ganttdivan.data.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class TodoistApi(engine: HttpClientEngine = OkHttp.create()) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private val client = HttpClient(engine) {
        expectSuccess = true
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) { requestTimeoutMillis = 30_000 }
    }

    suspend fun projects(token: String): List<ProjectDto> = paged(token, "projects")
    suspend fun sections(token: String): List<SectionDto> = paged(token, "sections")
    suspend fun tasks(token: String): List<TaskDto> = paged(token, "tasks")

    /** Vérifie le token avec un appel léger. */
    suspend fun check(token: String) {
        client.get("$BASE/projects") {
            bearerAuth(token)
            parameter("limit", 1)
        }
    }

    suspend fun updateTask(token: String, id: String, update: TaskUpdate): TaskDto =
        client.post("$BASE/tasks/$id") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(update)
        }.body()

    private suspend inline fun <reified T> paged(token: String, path: String): List<T> {
        val all = mutableListOf<T>()
        var cursor: String? = null
        do {
            val page: Page<T> = client.get("$BASE/$path") {
                bearerAuth(token)
                parameter("limit", 200)
                cursor?.let { parameter("cursor", it) }
            }.body()
            all += page.results
            cursor = page.nextCursor?.takeIf { it.isNotEmpty() }
        } while (cursor != null)
        return all
    }

    companion object {
        const val BASE = "https://api.todoist.com/api/v1"
    }
}
