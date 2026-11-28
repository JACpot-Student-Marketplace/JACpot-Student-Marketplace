package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.AuthResponse
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.RequestStatus
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RequestRouteTest {
    @Test
    fun ownerCreatesEditsClosesAndDeletes() =
        requestTest {
            val ada = signUp("ada")
            val created = send(HttpMethodCall.Post, "/requests", ada, BODY)
            assertEquals(HttpStatusCode.Created, created.status)
            val request = Json.decodeFromString<Request>(created.bodyAsText())
            assertEquals(RequestStatus.ACTIVE, request.status)
            assertEquals(1, Json.decodeFromString<List<Request>>(send(HttpMethodCall.Get, "/requests", ada).bodyAsText()).size)

            val edited = send(HttpMethodCall.Put, "/requests/${request.id}", ada, """{"title":"New","description":"d"}""")
            assertEquals("New", Json.decodeFromString<Request>(edited.bodyAsText()).title)

            val closed = send(HttpMethodCall.Put, "/requests/${request.id}/status", ada, """{"status":"FULFILLED"}""")
            assertEquals(RequestStatus.FULFILLED, Json.decodeFromString<Request>(closed.bodyAsText()).status)

            assertEquals(HttpStatusCode.NoContent, send(HttpMethodCall.Delete, "/requests/${request.id}", ada).status)
            assertEquals("[]", send(HttpMethodCall.Get, "/requests", ada).bodyAsText())
        }

    @Test
    fun otherStudentsCanBrowseButNotChange() =
        requestTest {
            val ada = signUp("ada")
            val bob = signUp("bob")
            val id = Json.decodeFromString<Request>(send(HttpMethodCall.Post, "/requests", ada, BODY).bodyAsText()).id
            assertTrue(send(HttpMethodCall.Get, "/requests", bob).bodyAsText().contains(id))
            assertEquals(HttpStatusCode.Forbidden, send(HttpMethodCall.Put, "/requests/$id", bob, BODY).status)
            assertEquals(HttpStatusCode.Forbidden, send(HttpMethodCall.Put, "/requests/$id/status", bob, """{"status":"CLOSED"}""").status)
            assertEquals(HttpStatusCode.Forbidden, send(HttpMethodCall.Delete, "/requests/$id", bob).status)
        }

    @Test
    fun rejectsBlankTitleUnknownIdAndAnonymous() =
        requestTest {
            val ada = signUp("ada")
            assertEquals(
                HttpStatusCode.BadRequest,
                send(HttpMethodCall.Post, "/requests", ada, """{"title":" ","description":"d"}""").status,
            )
            assertEquals(HttpStatusCode.NotFound, send(HttpMethodCall.Delete, "/requests/nope", ada).status)
            assertEquals(HttpStatusCode.Unauthorized, client.get("/requests").status)
        }
}

private enum class HttpMethodCall { Get, Post, Put, Delete }

private const val BODY = """{"title":"Calc textbook","description":"Any edition","maxBudgetCents":4000}"""

private fun requestTest(block: suspend ApplicationTestBuilder.() -> Unit) {
    testApplication {
        application { module(InMemoryStudentStore(), PasswordHasher(cost = 4)) }
        block()
    }
}

private suspend fun ApplicationTestBuilder.signUp(name: String): String {
    val email = "$name@johnabbottcollege.net"
    client.post("/register") {
        contentType(ContentType.Application.Json)
        setBody("""{"firstName":"$name","lastName":"L","email":"$email","password":"pw-$name"}""")
    }
    val login =
        client.post("/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"$email","password":"pw-$name"}""")
        }
    return Json.decodeFromString<AuthResponse>(login.bodyAsText()).token
}

private suspend fun ApplicationTestBuilder.send(
    method: HttpMethodCall,
    path: String,
    token: String,
    json: String? = null,
): HttpResponse {
    val config: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {
        header(HttpHeaders.Authorization, "Bearer $token")
        if (json != null) {
            contentType(ContentType.Application.Json)
            setBody(json)
        }
    }
    return when (method) {
        HttpMethodCall.Get -> client.get(path, config)
        HttpMethodCall.Post -> client.post(path, config)
        HttpMethodCall.Put -> client.put(path, config)
        HttpMethodCall.Delete -> client.delete(path, config)
    }
}
