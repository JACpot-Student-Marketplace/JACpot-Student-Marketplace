package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.AuthResponse
import com.example.multiplatformapplication.model.Listing
import com.example.multiplatformapplication.model.ListingStatus
import io.ktor.client.request.HttpRequestBuilder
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListingRouteTest {
    @Test
    fun ownerCreatesEditsMarksSoldAndDeletes() =
        listingTest {
            val ada = student("ada")
            // The ownerId in the body is ignored; the session decides.
            val created = call(ListingCall.Post, "/listings", ada.token, TEXTBOOK.replace("{", """{"ownerId":"someone-else","""))
            assertEquals(HttpStatusCode.Created, created.status)
            val listing = Json.decodeFromString<Listing>(created.bodyAsText())
            assertEquals(ada.user.id, listing.ownerId)
            assertEquals("Stewart", listing.author)
            assertEquals(listOf("https://a.test/1.jpg", "https://a.test/2.jpg"), listing.photoUrls)

            val edited = call(ListingCall.Put, "/listings/${listing.id}", ada.token, TEXTBOOK.replace("Calc 8e", "Calc 9e"))
            assertEquals("Calc 9e", Json.decodeFromString<Listing>(edited.bodyAsText()).title)

            val sold = call(ListingCall.Put, "/listings/${listing.id}/status", ada.token, """{"status":"SOLD"}""")
            assertEquals(ListingStatus.SOLD, Json.decodeFromString<Listing>(sold.bodyAsText()).status)

            assertEquals(HttpStatusCode.NoContent, call(ListingCall.Delete, "/listings/${listing.id}", ada.token).status)
            assertFalse(call(ListingCall.Get, "/listings", ada.token).bodyAsText().contains(listing.id))
            assertEquals(HttpStatusCode.NotFound, call(ListingCall.Get, "/listings/${listing.id}", ada.token).status)
        }

    @Test
    fun otherStudentsCanBrowseButNotChange() =
        listingTest {
            val ada = student("ada")
            val bob = student("bob")
            val id = Json.decodeFromString<Listing>(call(ListingCall.Post, "/listings", ada.token, TEXTBOOK).bodyAsText()).id
            assertTrue(call(ListingCall.Get, "/listings", bob.token).bodyAsText().contains(id))
            assertEquals(HttpStatusCode.Forbidden, call(ListingCall.Put, "/listings/$id", bob.token, TEXTBOOK).status)
            assertEquals(HttpStatusCode.Forbidden, call(ListingCall.Put, "/listings/$id/status", bob.token, """{"status":"SOLD"}""").status)
            assertEquals(HttpStatusCode.Forbidden, call(ListingCall.Delete, "/listings/$id", bob.token).status)
        }

    @Test
    fun rejectsBadFieldsUnknownIdAndAnonymous() =
        listingTest {
            val ada = student("ada").token
            val bad =
                listOf(
                    TEXTBOOK.replace("Calc 8e", " "),
                    TEXTBOOK.replace("4500", "0"),
                    // Book fields on a non-textbook.
                    TEXTBOOK.replace("TEXTBOOKS", "CLOTHING"),
                    TEXTBOOK.replace("https://a.test/1.jpg", "not-a-link"),
                    TEXTBOOK.replace("2020-01-01", "2020-13-01"),
                    CLOTHING.replace("[]", (1..6).joinToString(",", "[", "]") { "\"https://a.test/$it.jpg\"" }),
                )
            bad.forEach { assertEquals(HttpStatusCode.BadRequest, call(ListingCall.Post, "/listings", ada, it).status, it) }
            assertEquals(HttpStatusCode.Created, call(ListingCall.Post, "/listings", ada, CLOTHING).status)
            assertEquals(HttpStatusCode.NotFound, call(ListingCall.Delete, "/listings/nope", ada).status)
            assertEquals(HttpStatusCode.Unauthorized, client.get("/listings").status)
        }

    @Test
    fun statusCannotDeleteAndSoldCannotBeEdited() =
        listingTest {
            val ada = student("ada").token
            val id = Json.decodeFromString<Listing>(call(ListingCall.Post, "/listings", ada, CLOTHING).bodyAsText()).id
            assertEquals(HttpStatusCode.BadRequest, call(ListingCall.Put, "/listings/$id/status", ada, """{"status":"DELETED"}""").status)
            call(ListingCall.Put, "/listings/$id/status", ada, """{"status":"SOLD"}""")
            assertEquals(HttpStatusCode.Conflict, call(ListingCall.Put, "/listings/$id", ada, CLOTHING).status)
        }
}

private enum class ListingCall { Get, Post, Put, Delete }

private const val TEXTBOOK =
    """{"title":"Calc 8e","description":"Some notes inside","category":"TEXTBOOKS","condition":"GOOD","priceCents":4500,""" +
            """"author":"Stewart","releaseDate":"2020-01-01","accessCodeUsed":true,"photoUrls":["https://a.test/1.jpg","https://a.test/2.jpg"]}"""

private const val CLOTHING =
    """{"title":"JAC hoodie","description":"Size M","category":"CLOTHING","condition":"LIKE_NEW","priceCents":2000,"photoUrls":[]}"""

private fun listingTest(block: suspend ApplicationTestBuilder.() -> Unit) {
    testApplication {
        application { module(InMemoryStudentStore(), PasswordHasher(cost = 4)) }
        block()
    }
}

private suspend fun ApplicationTestBuilder.student(name: String): AuthResponse {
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
    return Json.decodeFromString(login.bodyAsText())
}

private suspend fun ApplicationTestBuilder.call(
    method: ListingCall,
    path: String,
    token: String,
    json: String? = null,
): HttpResponse {
    val config: HttpRequestBuilder.() -> Unit = {
        header(HttpHeaders.Authorization, "Bearer $token")
        if (json != null) {
            contentType(ContentType.Application.Json)
            setBody(json)
        }
    }
    return when (method) {
        ListingCall.Get -> client.get(path, config)
        ListingCall.Post -> client.post(path, config)
        ListingCall.Put -> client.put(path, config)
        ListingCall.Delete -> client.delete(path, config)
    }
}