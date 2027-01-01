package com.raceanime.dayverse.core.parser

import kotlinx.serialization.Serializable

@Serializable
data class IptvChannel(
    val name: String,
    val group: String,
    val streamUrl: String,
    val logoUrl: String = ""
)

object LocalParsers {
    /**
     * Parses standard `#EXTM3U` IPTV playlists with `group-title` and `tvg-logo` attributes.
     */
    fun parseM3u(raw: String): List<IptvChannel> {
        val out = mutableListOf<IptvChannel>()
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var curName = ""
        var curGroup = "General"
        var curLogo = ""
        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                curName = line.substringAfterLast(',').trim().ifBlank { "Channel" }
                curGroup = Regex("""group-title="([^"]*)"""").find(line)?.groupValues?.getOrNull(1)?.ifBlank { "General" } ?: "General"
                curLogo = Regex("""tvg-logo="([^"]*)"""").find(line)?.groupValues?.getOrNull(1).orEmpty()
            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://") || line.startsWith("rtmp://"))) {
                out.add(IptvChannel(curName.ifBlank { line.substringAfterLast('/') }, curGroup, line, curLogo))
                curName = ""; curGroup = "General"; curLogo = ""
            }
        }
        return out
    }
}
