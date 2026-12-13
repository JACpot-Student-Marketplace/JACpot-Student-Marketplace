package com.example.multiplatformapplication.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.example.multiplatformapplication.state.PickedPhoto
import js.buffer.toByteArray
import js.reflect.unsafeCast
import web.blob.arrayBuffer
import web.dom.document
import web.events.EventHandler
import web.html.HtmlTagName
import web.html.InputType

@Composable
@Suppress("UNUSED_PARAMETER")
actual fun rememberCameraCapture(
    onCaptured: (PickedPhoto) -> Unit,
    onUnavailable: (String) -> Unit,
): () -> Unit {
    val captured by rememberUpdatedState(onCaptured)
    return remember {
        {
            val input = document.createElement(HtmlTagName.input)
            input.type = unsafeCast<InputType>("file")
            input.accept = "image/*"
            input.capture = "environment"
            input.style.visibility = "hidden"
            input.onchange =
                EventHandler {
                    val file = input.files?.item(0)
                    input.remove()
                    if (file != null) {
                        captured(
                            PickedPhoto(file.name.ifBlank { "camera.jpg" }) {
                                file.arrayBuffer().toByteArray()
                            },
                        )
                    }
                }
            document.body.appendChild(input)
            input.click()
        }
    }
}
