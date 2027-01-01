package com.raceanime.dayverse.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class MediaType(val label: String) {
    MANGA("Manga"),
    ANIME("Anime"),
    NOVEL("Novels"),
    STREAMING("Streaming"),
    LOCAL("Local")
}

@Serializable
enum class EngineKind(
    val id: String,
    val displayName: String,
    val mediaType: MediaType,
    val repoFormat: String,
    val desktopSupport: RuntimeSupport,
    val androidSupport: RuntimeSupport,
    val hasRealParser: Boolean = false
) {
    MIHON("mihon", "Tachiyomi / Mihon", MediaType.MANGA, "index.min.json (APK)", RuntimeSupport.MANIFEST_ONLY, RuntimeSupport.APK_LOADER, hasRealParser = true),
    KOTATSU("kotatsu", "Kotatsu / Kototoro", MediaType.MANGA, "JAR / Parser repo JSON", RuntimeSupport.JVM_JAR, RuntimeSupport.DEX_JAR, hasRealParser = true),
    LNREADER("lnreader", "LNReader", MediaType.NOVEL, "plugins.json (JS)", RuntimeSupport.JS_RUNTIME, RuntimeSupport.JS_RUNTIME, hasRealParser = true),
    IREADER("ireader", "IReader", MediaType.NOVEL, "IReader repo JSON / EPUB", RuntimeSupport.FULL_LOCAL, RuntimeSupport.FULL_LOCAL, hasRealParser = true),
    ANIYOMI("aniyomi", "Aniyomi", MediaType.ANIME, "index.min.json (APK)", RuntimeSupport.MANIFEST_ONLY, RuntimeSupport.APK_LOADER, hasRealParser = true),
    CLOUDSTREAM("cloudstream", "CloudStream", MediaType.STREAMING, "repo.json → pluginLists (.cs3)", RuntimeSupport.MANIFEST_ONLY, RuntimeSupport.APK_LOADER, hasRealParser = true),
    HIKARI("hikari", "Hikari", MediaType.ANIME, "repo.json (.hiki plugins)", RuntimeSupport.FULL_HTTP, RuntimeSupport.APK_LOADER, hasRealParser = true),
    NUVIO("nuvio", "Nuvio", MediaType.STREAMING, "Nuvio provider JSON", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    SKYSTREAM("skystream", "SkyStream", MediaType.STREAMING, "SkyStream mega/repo JSON (.cs3)", RuntimeSupport.MANIFEST_ONLY, RuntimeSupport.APK_LOADER, hasRealParser = true),
    VEGA("vega", "Vega", MediaType.STREAMING, "Vega provider JSON", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    ZANGETSU("zangetsu", "Zangetsu", MediaType.ANIME, "Zangetsu repo JSON", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    STREMIO("stremio", "Stremio Addons", MediaType.STREAMING, "manifest.json (HTTP)", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    ANYMEX("anymex", "Anymex / Sora", MediaType.ANIME, "Sora JS module repo", RuntimeSupport.JS_RUNTIME, RuntimeSupport.JS_RUNTIME, hasRealParser = true),
    SEANIME("seanime", "Seanime", MediaType.ANIME, "Seanime repo JSON", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    LOCAL_JAR("local_jar", "Local JAR Parser", MediaType.MANGA, "Local .jar import", RuntimeSupport.JVM_JAR, RuntimeSupport.DEX_JAR, hasRealParser = true),
    SCRAPER("scraper", "Universal Scraper", MediaType.MANGA, "CSS / XPath / JSONPath", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    IPTV("iptv", "IPTV Playlist", MediaType.STREAMING, "M3U / M3U8 + EPG", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    MEDIA_SERVER("media_server", "Media Server", MediaType.STREAMING, "Jellyfin / Emby / Plex / Kavita / Komga / OPDS", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true),
    WEBSITE("website", "Web Site / WebView", MediaType.NOVEL, "Direct URL / Cookies", RuntimeSupport.FULL_HTTP, RuntimeSupport.FULL_HTTP, hasRealParser = true)
}

@Serializable
enum class RuntimeSupport(val badge: String) {
    FULL_LOCAL("Full"),
    FULL_HTTP("Full HTTP"),
    JS_RUNTIME("JS Runtime"),
    JVM_JAR("JVM JAR"),
    DEX_JAR("DEX / APK"),
    APK_LOADER("Android APK"),
    MANIFEST_HTTP("Manifest / HTTP"),
    MANIFEST_ONLY("Android-only APK"),
    PARSER_PENDING("Parser Pending")
}

@Serializable
data class ExtensionRepo(
    val id: String,
    val name: String,
    val url: String,
    val engine: EngineKind,
    val originalInput: String = "",
    val resolvedUrl: String = "",
    val enabled: Boolean = true,
    val autoUpdate: Boolean = true,
    val lastRefreshedAt: Long = 0L,
    val extensionCount: Int = 0,
    val rawParsedCount: Int = 0,
    val lastHttpStatus: Int = 0,
    val lastContentType: String = "",
    val lastError: String? = null,
    val debugLog: String = ""
)

@Serializable
data class ExtensionItem(
    val id: String,
    val name: String,
    val version: String,
    val lang: String = "en",
    val engine: EngineKind,
    val repoId: String? = null,
    val baseUrl: String = "",
    val downloadUrl: String = "",
    val localPath: String? = null,
    val downloadedBytes: Long = 0L,
    val iconUrl: String? = null,
    val packageId: String = "",
    val internalName: String = "",
    val tvTypes: List<String> = emptyList(),
    val nsfw: Boolean = false,
    val installed: Boolean = false,
    val enabled: Boolean = true,
    val pinned: Boolean = false,
    val availableVersion: String? = null,
    val trusted: Boolean = false,
    val lastUsedAt: Long = 0L,
    val notes: String = ""
)

@Serializable
data class SourceFilter(
    val id: String,
    val name: String,
    val values: List<String> = emptyList(),
    val selected: String = "",
    val excluded: List<String> = emptyList()
)

@Serializable
data class MediaItem(
    val id: String,
    val sourceId: String,
    val sourceName: String,
    val title: String,
    val mediaType: MediaType,
    val coverUrl: String? = null,
    val author: String = "",
    val status: String = "Unknown",
    val summary: String = "",
    val genres: List<String> = emptyList(),
    val rating: Float? = null,
    val url: String = "",
    val inLibrary: Boolean = false,
    val category: String = "Default",
    val unreadCount: Int = 0,
    val downloadedCount: Int = 0,
    val totalUnits: Int = 0,
    val progressUnit: Int = 0,
    val updatedAt: Long = 0L
)

@Serializable
data class ContentUnit(
    val id: String,
    val mediaId: String,
    val number: Float,
    val title: String,
    val url: String = "",
    val releasedAt: Long = 0L,
    val readOrWatched: Boolean = false,
    val bookmarked: Boolean = false,
    val downloaded: Boolean = false,
    val scrollPosition: Float = 0f,
    val contentPreview: String = ""
)

@Serializable
data class HistoryEntry(
    val id: String,
    val mediaId: String,
    val mediaTitle: String,
    val mediaType: MediaType,
    val unitTitle: String,
    val sourceName: String,
    val sourceId: String = "",
    val mediaUrl: String = "",
    val unitUrl: String = "",
    val coverUrl: String? = null,
    val progressMs: Long = 0L,
    val durationMs: Long = 0L,
    val visitedAt: Long
)

@Serializable
data class DownloadTask(
    val id: String,
    val mediaTitle: String,
    val unitTitle: String,
    val mediaType: MediaType,
    val url: String = "",
    val sourceId: String = "",
    val coverUrl: String? = null,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val outputPath: String = "",
    val error: String? = null,
    val createdAt: Long = 0L
)

@Serializable
enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    DONE("Done"),
    FAILED("Failed")
}

@Serializable
data class MediaServerConfig(
    val id: String,
    val name: String,
    val type: String, // Jellyfin, Emby, Plex, Kavita, Komga, OPDS
    val url: String,
    val apiKey: String = "",
    val enabled: Boolean = true
)

@Serializable
data class DebridConfig(
    val id: String,
    val provider: String, // Real-Debrid, AllDebrid, Premiumize, TorBox
    val apiKey: String = "",
    val enabled: Boolean = false
)

@Serializable
data class IptvPlaylist(
    val id: String,
    val name: String,
    val url: String,
    val epgUrl: String = "",
    val channelCount: Int = 0,
    val enabled: Boolean = true
)

@Serializable
data class ScraperRule(
    val id: String,
    val name: String,
    val baseUrl: String,
    val mediaType: MediaType,
    val itemSelector: String,
    val titleSelector: String,
    val linkSelector: String,
    val coverSelector: String = "",
    val chapterSelector: String = "",
    val contentSelector: String = ""
)

@Serializable
data class TrackerConfig(
    val service: String, // AniList, MyAnimeList, Kitsu, Shikimori, Bangumi
    val token: String = "",
    val username: String = "",
    val connected: Boolean = false
)

@Serializable
enum class ThemePalette(val label: String) {
    ROSE("Terracotta Rose"),
    OBSIDIAN("Obsidian Midnight"),
    OCEAN("Ocean Slate"),
    VIOLET("Deep Violet"),
    EMERALD("Emerald Dusk"),
    OLED("Pure OLED Black")
}

@Serializable
enum class GlassMode(val label: String) {
    ON("On"),
    REDUCED("Reduced"),
    OFF("Off")
}

@Serializable
enum class NovelTheme(val label: String) {
    OLED("Pure Black"),
    DARK("Dark"),
    SEPIA("Sepia"),
    LIGHT("Light")
}

@Serializable
enum class MangaReadMode(val label: String) {
    WEBTOON("Webtoon"),
    RTL("RTL Paged"),
    LTR("LTR Paged"),
    DOUBLE("Double Page")
}

@Serializable
data class AppSettings(
    val palette: ThemePalette = ThemePalette.ROSE,
    val glassMode: GlassMode = GlassMode.REDUCED,
    val novelTheme: NovelTheme = NovelTheme.DARK,
    val novelFontSize: Int = 17,
    val novelLineHeight: Float = 1.65f,
    val novelMarginDp: Int = 20,
    val mangaReadMode: MangaReadMode = MangaReadMode.WEBTOON,
    val cropBorders: Boolean = true,
    val volumeKeyPaging: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val autoExtensionsEnabled: Boolean = false,
    val showNsfwSources: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val parallelDownloads: Int = 3,
    val downloadDir: String = "",
    val preferredQuality: String = "1080p",
    val activeLanguages: List<String> = listOf("en", "all"),
    val shortCodeResolverUrl: String = "https://cutt.ly/"
)

@Serializable
data class DayVerseState(
    val repos: List<ExtensionRepo> = emptyList(),
    val extensions: List<ExtensionItem> = emptyList(),
    val library: List<MediaItem> = emptyList(),
    val categories: List<String> = listOf("Default", "Favorites", "Reading", "Watching", "Completed"),
    val history: List<HistoryEntry> = emptyList(),
    val downloads: List<DownloadTask> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val mediaServers: List<MediaServerConfig> = emptyList(),
    val debridServices: List<DebridConfig> = listOf(
        DebridConfig("rd", "Real-Debrid"),
        DebridConfig("ad", "AllDebrid"),
        DebridConfig("pm", "Premiumize"),
        DebridConfig("tb", "TorBox")
    ),
    val iptvPlaylists: List<IptvPlaylist> = emptyList(),
    val scrapers: List<ScraperRule> = emptyList(),
    val trackers: List<TrackerConfig> = listOf(
        TrackerConfig("AniList"),
        TrackerConfig("MyAnimeList"),
        TrackerConfig("Kitsu"),
        TrackerConfig("Shikimori"),
        TrackerConfig("Bangumi")
    ),
    val settings: AppSettings = AppSettings()
)

@Serializable
data class DvBackupBundle(
    val formatVersion: Int = 1,
    val exportedAt: Long,
    val includeLocalJarMetadata: Boolean = true,
    val state: DayVerseState
)
