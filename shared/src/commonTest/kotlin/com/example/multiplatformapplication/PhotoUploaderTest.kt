package com.example.multiplatformapplication

import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.model.MAX_PHOTO_BYTES
import com.example.multiplatformapplication.state.PhotoUploader
import com.example.multiplatformapplication.state.PickedPhoto
import com.example.multiplatformapplication.ui.screens.orderPhotos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoUploaderTest {
    @Test
    fun aFinishedUploadHandsBackItsLinkAndLeavesTheList() =
        runTest {
            val links = mutableListOf<String>()
            val uploader = PhotoUploader(this, upload = { _, name -> "https://photos.test/$name" }, onUploaded = { links += it })
            uploader.add(PickedPhoto("desk.jpg") { ByteArray(10) })
            assertTrue(uploader.uploading)
            advanceUntilIdle()
            assertEquals(listOf("https://photos.test/desk.jpg"), links)
            assertTrue(uploader.pending.isEmpty())
        }

    @Test
    fun refusedAndOversizePhotosStayAsErrorsUntilDismissed() =
        runTest {
            var calls = 0
            val uploader =
                PhotoUploader(
                    this,
                    upload = { _, _ ->
                        calls++
                        throw ApiException("Use a JPEG or PNG photo.")
                    },
                    onUploaded = {},
                )
            uploader.add(PickedPhoto("a.heic") { ByteArray(10) })
            uploader.add(PickedPhoto("huge.jpg") { ByteArray(MAX_PHOTO_BYTES + 1) })
            advanceUntilIdle()
            assertEquals(listOf("Use a JPEG or PNG photo.", "Over 10 MB."), uploader.pending.map { it.error })
            assertEquals(1, calls)
            assertFalse(uploader.uploading)
            uploader.dismiss(uploader.pending.first().id)
            assertEquals(1, uploader.pending.size)
        }

    @Test
    fun theCoverIsPostedFirst() {
        assertEquals(listOf("b", "a", "c"), orderPhotos(listOf("a", "b", "c"), "b"))
        assertEquals(listOf("a", "b"), orderPhotos(listOf("a", "b"), null))
        assertEquals(listOf("a", "b"), orderPhotos(listOf("a", "b"), "gone"))
    }
}
