package com.lagradost.cloudstream3.utils

import com.google.gson.Gson
import com.lagradost.cloudstream3.ExtractorLink as CoreExtractorLink
import com.lagradost.cloudstream3.SubtitleFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class Qualities(val value: Int) {
    Unknown(400),
    P144(144),
    P240(240),
    P360(360),
    P480(480),
    P720(720),
    P1080(1080),
    P1440(1440),
    P2160(2160)
}

enum class ExtractorLinkType {
    VIDEO, M3U8, DASH, TORRENT, MAGNET
}

open class ExtractorLink(
    open val source: String,
    open val name: String,
    open val url: String,
    open val referer: String = "",
    open val quality: Int = Qualities.Unknown.value,
    open val isM3u8: Boolean = false,
    open val headers: Map<String, String> = emptyMap(),
    open val extractorData: String? = null,
    open val type: ExtractorLinkType = if (isM3u8) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
)

suspend fun newExtractorLink(
    source: String,
    name: String,
    url: String,
    type: ExtractorLinkType = if (url.contains(".m3u8", true)) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO,
    initializer: suspend ExtractorLinkBuilder.() -> Unit = {}
): CoreExtractorLink {
    val b = ExtractorLinkBuilder(source, name, url, type)
    b.initializer()
    return CoreExtractorLink(
        source = b.source,
        name = b.name,
        url = b.url,
        referer = b.referer,
        quality = b.quality,
        isM3u8 = b.type == ExtractorLinkType.M3U8 || b.url.contains(".m3u8", true),
        headers = b.headers
    )
}

class ExtractorLinkBuilder(
    var source: String,
    var name: String,
    var url: String,
    var type: ExtractorLinkType
) {
    var referer: String = ""
    var quality: Int = Qualities.Unknown.value
    var headers: Map<String, String> = emptyMap()
    var extractorData: String? = null
}

abstract class ExtractorApi {
    abstract val name: String
    abstract val mainUrl: String
    abstract val requiresReferer: Boolean

    open suspend fun getUrl(
        url: String,
        referer: String? = null,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (CoreExtractorLink) -> Unit
    ) {}

    open suspend fun getUrl(url: String, referer: String? = null): List<CoreExtractorLink>? = emptyList()
}

suspend fun loadExtractor(
    url: String,
    referer: String? = null,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (CoreExtractorLink) -> Unit
): Boolean {
    val lower = url.lowercase()
    if (lower.contains(".m3u8") || lower.contains(".mp4") || lower.contains(".webm")) {
        callback(
            CoreExtractorLink(
                source = "Direct",
                name = if (lower.contains(".m3u8")) "HLS Stream" else "Video",
                url = url,
                referer = referer.orEmpty(),
                quality = getQualityFromName(url),
                isM3u8 = lower.contains(".m3u8")
            )
        )
        return true
    }
    return false
}

suspend fun loadExtractor(
    url: String,
    subtitleCallback: (SubtitleFile) -> Unit,
    callback: (CoreExtractorLink) -> Unit
): Boolean = loadExtractor(url, null, subtitleCallback, callback)

object AppUtils {
    val gson = Gson()
    inline fun <reified T> parseJson(text: String): T = gson.fromJson(text, T::class.java)
    inline fun <reified T> tryParseJson(text: String): T? = runCatching { gson.fromJson(text, T::class.java) }.getOrNull()
    fun toJson(obj: Any): String = gson.toJson(obj)
}

object StringUtils {
    fun decodeUri(s: String): String = runCatching { java.net.URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
    fun encodeUri(s: String): String = runCatching { java.net.URLEncoder.encode(s, "UTF-8") }.getOrDefault(s)
}

object Coroutines {
    fun ioSafe(work: suspend () -> Unit) {
        CoroutineScope(Dispatchers.IO).launch { runCatching { work() } }
    }
    fun main(work: suspend () -> Unit) {
        CoroutineScope(Dispatchers.Main).launch { runCatching { work() } }
    }
}

object M3u8Helper {
    fun generateM3u8(
        source: String,
        streamUrl: String,
        referer: String,
        quality: Int? = null,
        headers: Map<String, String> = mapOf(),
        name: String = source
    ): List<CoreExtractorLink> = listOf(
        CoreExtractorLink(
            source = source,
            name = name,
            url = streamUrl,
            referer = referer,
            quality = quality ?: Qualities.Unknown.value,
            isM3u8 = true,
            headers = headers
        )
    )
}

fun httpsify(url: String): String =
    if (url.startsWith("//")) "https:$url" else url

fun getQualityFromName(qualityName: String?): Int {
    val s = qualityName?.lowercase().orEmpty()
    return when {
        "2160" in s || "4k" in s -> 2160
        "1440" in s -> 1440
        "1080" in s -> 1080
        "720" in s -> 720
        "480" in s -> 480
        "360" in s -> 360
        "240" in s -> 240
        "144" in s -> 144
        else -> Qualities.Unknown.value
    }
}

fun fixUrlNull(url: String?, base: String = ""): String? {
    if (url.isNullOrBlank()) return null
    return when {
        url.startsWith("http://") || url.startsWith("https://") -> url
        url.startsWith("//") -> "https:$url"
        base.isBlank() -> url
        url.startsWith("/") -> "${base.trimEnd('/')}$url"
        else -> "${base.trimEnd('/')}/$url"
    }
}
