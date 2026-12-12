package com.example.multiplatformapplication.server

import com.example.multiplatformapplication.model.AuthResponse
import com.example.multiplatformapplication.model.MAX_PHOTO_BYTES
import com.example.multiplatformapplication.model.UploadedPhoto
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UploadRouteTest {
    @Test
    fun aPhotoIsShrunkSavedAndLinked() =
        uploadTest { store ->
            val token = uploader("ada")
            val response = upload(token, png(3200, 800))
            assertEquals(HttpStatusCode.Created, response.status)
            val url = Json.decodeFromString<UploadedPhoto>(response.bodyAsText()).url
            val (path, saved) = store.savedPhotos.entries.single()
            assertEquals("https://photos.test/$path", url)
            assertTrue(path.startsWith("listings/"))
            val stored = ImageIO.read(ByteArrayInputStream(saved))
            assertEquals(1600, stored.width)
            assertEquals(400, stored.height)
        }

    @Test
    fun rejectsNonImagesHugeFilesUnknownFoldersAndAnonymous() =
        uploadTest { store ->
            val token = uploader("ada")
            assertEquals(HttpStatusCode.BadRequest, upload(token, "not a photo".encodeToByteArray()).status)
            assertEquals(HttpStatusCode.PayloadTooLarge, upload(token, ByteArray(MAX_PHOTO_BYTES + 1)).status)
            assertEquals(HttpStatusCode.NotFound, upload(token, png(10, 10), folder = "secrets").status)
            assertEquals(HttpStatusCode.Unauthorized, upload(null, png(10, 10)).status)
            assertTrue(store.savedPhotos.isEmpty())
        }
}

private fun uploadTest(block: suspend ApplicationTestBuilder.(InMemoryStudentStore) -> Unit) {
    val store = InMemoryStudentStore()
    testApplication {
        application { module(store, PasswordHasher(cost = 4)) }
        block(store)
    }
}

private fun png(
    width: Int,
    height: Int,
): ByteArray =
    ByteArrayOutputStream().use { out ->
        ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out)
        out.toByteArray()
    }

private suspend fun ApplicationTestBuilder.upload(
    token: String?,
    bytes: ByteArray,
    folder: String = "listings",
): HttpResponse =
    client.submitFormWithBinaryData(
        url = "/uploads/$folder",
        formData =
            formData {
                append("photo", bytes, Headers.build { append(HttpHeaders.ContentDisposition, "filename=\"photo.png\"") })
            },
    ) { token?.let { header(HttpHeaders.Authorization, "Bearer $it") } }

private suspend fun ApplicationTestBuilder.uploader(name: String): String {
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
