package com.lagradost.cloudstream3.utils

import com.google.gson.Gson
import com.lagradost.cloudstream3.ExtractorLink as CoreExtractorLink

enum class ExtractorLinkType {
    VIDEO, M3U8, DASH, TORRENT, MAGNET
}

data class ExtractorLink(
    val source: String,
    val name: String,
    val url: String,
    val referer: String = "",
    val quality: Int = 0,
    val isM3u8: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
    val type: ExtractorLinkType = if (isM3u8) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
)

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

fun getQualityFromName(qualityName: String?): Int {
    val s = qualityName?.lowercase().orEmpty()
    return when {
        "2160" in s || "4k" in s -> 2160
        "1080" in s -> 1080
        "720" in s -> 720
        "480" in s -> 480
        "360" in s -> 360
        else -> 0
    }
}
