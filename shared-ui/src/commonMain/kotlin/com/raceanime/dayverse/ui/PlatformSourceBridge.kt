package com.raceanime.dayverse.ui

import com.raceanime.dayverse.core.model.ExtensionItem

data class ExplorerItemData(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val url: String = "",
    val posterUrl: String? = null,
    val mediaTypeHint: String = "",
    val rating: Float? = null,
    val description: String = ""
)

data class MediaDetailUnit(
    val id: String,
    val title: String,
    val url: String,
    val number: Float = 0f
)

data class MediaDetailData(
    val title: String,
    val summary: String = "",
    val author: String = "",
    val status: String = "",
    val posterUrl: String? = null,
    val genres: List<String> = emptyList(),
    val rating: Float? = null,
    val units: List<MediaDetailUnit> = emptyList(),
    val note: String? = null
)

data class PlayableStream(
    val name: String,
    val url: String,
    val quality: String = "Auto",
    val isHls: Boolean = false,
    val headers: Map<String, String> = emptyMap()
)

data class NativeExploreResult(
    val items: List<ExplorerItemData> = emptyList(),
    val note: String? = null
)

/**
 * Platform bridge allowing Android to plug in:
 *  - Media3 / ExoPlayer in-app Video Player
 *  - In-app WebView browser with cookie bridge
 *  - Real `DexClassLoader` CloudStream / SkyStream `.cs3` compat host
 *  - Real `DexClassLoader` Tachiyomi / Mihon / Aniyomi `.apk` compat host
 */
interface PlatformSourceBridge {
    val supportsInAppPlayer: Boolean get() = false
    val supportsInAppWebView: Boolean get() = false
    val supportsCs3Host: Boolean get() = false
    val supportsApkHost: Boolean get() = false

    suspend fun exploreNative(ext: ExtensionItem, mode: String, query: String, page: Int): Result<NativeExploreResult> =
        Result.failure(UnsupportedOperationException("Native host unavailable on this target"))

    suspend fun loadNativeDetail(ext: ExtensionItem, itemUrl: String): Result<MediaDetailData> =
        Result.failure(UnsupportedOperationException("Native detail unavailable on this target"))

    suspend fun loadNativeStreams(ext: ExtensionItem, unitUrl: String): Result<List<PlayableStream>> =
        Result.failure(UnsupportedOperationException("Native stream loader unavailable on this target"))

    suspend fun loadMangaPages(ext: ExtensionItem, chapterUrl: String): Result<List<String>> =
        Result.failure(UnsupportedOperationException("Native manga page loader unavailable on this target"))
}
