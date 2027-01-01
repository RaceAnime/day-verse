package com.raceanime.dayverse.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image

actual fun decodePlatformImageBitmap(bytes: ByteArray): ImageBitmap? {
    return Image.makeFromEncoded(bytes).toComposeImageBitmap()
}
