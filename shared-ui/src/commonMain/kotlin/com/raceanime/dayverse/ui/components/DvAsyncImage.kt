package com.raceanime.dayverse.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.ui.theme.LocalDayVerseTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

expect fun decodePlatformImageBitmap(bytes: ByteArray): ImageBitmap?

private object ImageMemoryCache {
    private const val MAX_ENTRIES = 120
    private val map = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
                size > MAX_ENTRIES
        }
    )

    fun get(url: String): ImageBitmap? = map[url]
    fun put(url: String, bmp: ImageBitmap) {
        map[url] = bmp
    }
}

@Composable
fun DvAsyncImage(
    url: String?,
    http: HttpGateway,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    headers: Map<String, String> = emptyMap(),
    showLoading: Boolean = false,
    placeholderColor: Color? = null,
    fallback: @Composable (() -> Unit)? = null
) {
    val t = LocalDayVerseTokens.current
    val cleanUrl = url?.trim().orEmpty()
    val valid = cleanUrl.startsWith("http://", true) || cleanUrl.startsWith("https://", true)
    var bitmap by remember(cleanUrl) { mutableStateOf(if (valid) ImageMemoryCache.get(cleanUrl) else null) }
    var loading by remember(cleanUrl) { mutableStateOf(valid && bitmap == null) }
    var failed by remember(cleanUrl) { mutableStateOf(!valid) }

    LaunchedEffect(cleanUrl) {
        if (!valid) {
            failed = true; loading = false; return@LaunchedEffect
        }
        ImageMemoryCache.get(cleanUrl)?.let {
            bitmap = it; loading = false; failed = false; return@LaunchedEffect
        }
        loading = true
        failed = false
        val decoded = withContext(Dispatchers.IO) {
            val bytes = http.getBytes(cleanUrl, headers)
            if (bytes != null && bytes.isNotEmpty()) {
                runCatching { decodePlatformImageBitmap(bytes) }.getOrNull()
            } else null
        }
        if (decoded != null) {
            ImageMemoryCache.put(cleanUrl, decoded)
            bitmap = decoded
            failed = false
        } else {
            failed = true
        }
        loading = false
    }

    Box(
        modifier = modifier.background(placeholderColor ?: t.bgElevated),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        when {
            bmp != null -> {
                Image(
                    bitmap = bmp,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            loading && showLoading -> {
                CircularProgressIndicator(strokeWidth = 2.dp, color = t.accent)
            }
            failed && fallback != null -> {
                fallback()
            }
        }
    }
}
