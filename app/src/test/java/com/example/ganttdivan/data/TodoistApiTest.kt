package com.example.ganttdivan.data

import com.example.ganttdivan.data.api.TaskUpdate
import com.example.ganttdivan.data.api.TodoistApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoistApiTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    @Test fun follows_next_cursor_and_sends_bearer() = runTest {
        val cursors = mutableListOf<String?>()
        val engine = MockEngine { req ->
            assertEquals("Bearer tok", req.headers[HttpHeaders.Authorization])
            val c = req.url.parameters["cursor"]
            cursors += c
            val body = if (c == null)
                """{"results":[{"id":"1","project_id":"p","content":"a","due":{"date":"2026-12-20T10:00:00","is_recurring":true}}],"next_cursor":"abc"}"""
            else
                """{"results":[{"id":"2","project_id":"p","content":"b","deadline":{"date":"2026-12-31"},"extra":1}],"next_cursor":null}"""
            respond(body, headers = jsonHeaders)
        }
        val tasks = TodoistApi(engine).tasks("tok")
        assertEquals(listOf(null, "abc"), cursors)
        assertEquals(listOf("1", "2"), tasks.map { it.id })
        val e = tasks[0].toEntity()
        assertEquals("2026-12-20", e.dueDate)
        assertTrue(e.dueRecurring)
        assertEquals("2026-12-31", tasks[1].toEntity().deadlineDate)
    }

    @Test fun update_posts_description_and_deadline() = runTest {
        val engine = MockEngine { req ->
            assertEquals(HttpMethod.Post, req.method)
            assertEquals("/api/v1/tasks/42", req.url.encodedPath)
            val body = req.body.toByteArray().decodeToString()
            assertTrue(body, body.contains("\"deadline_date\":\"2026-12-24\""))
            assertTrue(body, body.contains("[start=2026-12-20]"))
            respond("""{"id":"42","project_id":"p"}""", headers = jsonHeaders)
        }
        TodoistApi(engine).updateTask("tok", "42", TaskUpdate("x\n[start=2026-12-20]", "2026-12-24"))
    }
}
