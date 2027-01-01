@file:JvmName("MainAPIKt")
package com.lagradost.cloudstream3

import android.content.Context
import com.google.gson.Gson
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Binary-compatible CloudStream v3 host API surface backed by real OkHttp + Jsoup + Gson.
 * Enables Day Verse's `CloudStreamHostLoader` to load & run real `.cs3` plugins in-process
 * via read-only `DexClassLoader` on Android.
 */
enum class TvType {
    Movie, AnimeMovie, TvSeries, Cartoon, Anime, OVA, Torrent, Documentary, AsianDrama, Live, NSFW, Others, Music, AudioBook, Podcast
}

enum class DubStatus(val id: Int) {
    Subbed(0), Dubbed(1), None(-1)
}

enum class SearchQuality {
    Cam, CamRip, HD, UHD, FourK, WebRip, BluRay, HDR, HQ, SD, BlueRay, WebDL, DVD, HQCam
}

enum class ShowStatus {
    Completed, Ongoing
}

enum class VPNStatus {
    None, MightBeNeeded, Torrent
}

enum class ProviderType {
    DirectProvider, MetaProvider
}

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CloudstreamPlugin

class ErrorLoadingException(message: String? = null) : Exception(message)

object APIHolder {
    val apis: MutableList<MainAPI> = mutableListOf()
    val allProviders: MutableList<MainAPI> = mutableListOf()
    val unixTime: Long get() = System.currentTimeMillis() / 1000L
    val unixTimeMS: Long get() = System.currentTimeMillis()
}

abstract class Plugin {
    val registeredApis = mutableListOf<MainAPI>()
    open fun load() {}
    open fun load(context: Context) { load() }
    open fun beforeUnload() {}
    fun registerMainAPI(element: MainAPI) {
        registeredApis.add(element)
    }
    fun registerExtractorAPI(element: Any) {}
}

open class NiceResponse(val okhttpResponse: Response) {
    val code: Int get() = okhttpResponse.code
    val url: String get() = okhttpResponse.request.url.toString()
    val text: String by lazy { runCatching { okhttpResponse.body?.string().orEmpty() }.getOrDefault("") }
    val document: Document by lazy { Jsoup.parse(text, url) }
    val headers: Headers get() = okhttpResponse.headers
    val cookies: Map<String, String>
        get() = okhttpResponse.headers("Set-Cookie").mapNotNull {
            val pair = it.substringBefore(';').split('=', limit = 2)
            if (pair.size == 2) pair[0].trim() to pair[1].trim() else null
        }.toMap()
    val isSuccessful: Boolean get() = okhttpResponse.isSuccessful

    inline fun <reified T> parsed(): T = Gson().fromJson(text, T::class.java)
    inline fun <reified T> parsedSafe(): T? = runCatching { Gson().fromJson(text, T::class.java) }.getOrNull()
}

object NiceHttpHost {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val baseClient: OkHttpClient get() = client

    private fun defaultUa() =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private fun appendParams(url: String, params: Map<String, String>): String {
        if (params.isEmpty()) return url
        val sep = if (url.contains('?')) "&" else "?"
        return url + sep + params.entries.joinToString("&") {
            "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}"
        }
    }

    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        allowRedirects: Boolean = true,
        cacheTime: Int = 60,
        cacheUnit: TimeUnit = TimeUnit.MINUTES,
        timeout: Long = 25,
        verify: Boolean = true
    ): NiceResponse {
        val fullUrl = appendParams(url, params)
        val rb = Request.Builder().url(fullUrl)
            .header("User-Agent", headers["User-Agent"] ?: defaultUa())
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        if (cookies.isNotEmpty()) {
            rb.header("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
        }
        headers.forEach { (k, v) -> rb.header(k, v) }
        return NiceResponse(client.newCall(rb.build()).execute())
    }

    suspend fun post(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap(),
        cookies: Map<String, String> = emptyMap(),
        data: Map<String, String> = emptyMap(),
        json: Any? = null,
        requestBody: RequestBody? = null,
        allowRedirects: Boolean = true,
        timeout: Long = 25,
        verify: Boolean = true
    ): NiceResponse {
        val fullUrl = appendParams(url, params)
        val body: RequestBody = when {
            requestBody != null -> requestBody
            json != null -> {
                val jsonStr = if (json is String) json else Gson().toJson(json)
                jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())
            }
            else -> FormBody.Builder().apply {
                data.forEach { (k, v) -> add(k, v) }
            }.build()
        }
        val rb = Request.Builder().url(fullUrl).post(body)
            .header("User-Agent", headers["User-Agent"] ?: defaultUa())
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        if (cookies.isNotEmpty()) {
            rb.header("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
        }
        headers.forEach { (k, v) -> rb.header(k, v) }
        return NiceResponse(client.newCall(rb.build()).execute())
    }

    suspend fun head(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null
    ): NiceResponse {
        val rb = Request.Builder().url(url).head()
            .header("User-Agent", headers["User-Agent"] ?: defaultUa())
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        headers.forEach { (k, v) -> rb.header(k, v) }
        return NiceResponse(client.newCall(rb.build()).execute())
    }
}

val app: NiceHttpHost get() = NiceHttpHost

open class MainPageData(
    val name: String,
    val data: String,
    val horizontalImages: Boolean = false
)

open class MainPageRequest(
    val name: String,
    val data: String,
    val horizontalImages: Boolean = false
)

interface SearchResponse {
    var name: String
    var url: String
    var apiName: String
    var type: TvType?
    var posterUrl: String?
    var year: Int?
    var id: Int?
    var quality: SearchQuality?
    var posterHeaders: Map<String, String>?
}

data class MovieSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Movie,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null
) : SearchResponse

data class TvSeriesSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.TvSeries,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    var episodes: Int? = null
) : SearchResponse

data class AnimeSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Anime,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var id: Int? = null,
    override var quality: SearchQuality? = null,
    override var posterHeaders: Map<String, String>? = null,
    var dubStatus: MutableSet<DubStatus>? = null,
    var otherName: String? = null
) : SearchResponse

data class HomePageList(
    val name: String,
    val list: List<SearchResponse>,
    val isHorizontalImages: Boolean = false
)

data class HomePageResponse(
    val items: List<HomePageList>,
    val hasNext: Boolean = false
)

data class Episode(
    val data: String,
    var name: String? = null,
    var season: Int? = null,
    var episode: Int? = null,
    var posterUrl: String? = null,
    var description: String? = null,
    var rating: Int? = null,
    var date: Long? = null
)

interface LoadResponse {
    var name: String
    var url: String
    var apiName: String
    var type: TvType
    var posterUrl: String?
    var year: Int?
    var plot: String?
    var tags: List<String>?
    var rating: Int?
    var recommendations: List<SearchResponse>?
    var backgroundPosterUrl: String?
    var duration: Int?
    var comingSoon: Boolean
    var posterHeaders: Map<String, String>?
}

data class MovieLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.Movie,
    var dataUrl: String = url,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    override var tags: List<String>? = null,
    override var rating: Int? = null,
    override var recommendations: List<SearchResponse>? = null,
    override var backgroundPosterUrl: String? = null,
    override var duration: Int? = null,
    override var comingSoon: Boolean = false,
    override var posterHeaders: Map<String, String>? = null
) : LoadResponse

data class TvSeriesLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.TvSeries,
    var episodes: List<Episode> = emptyList(),
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null,
    override var tags: List<String>? = null,
    override var rating: Int? = null,
    override var recommendations: List<SearchResponse>? = null,
    override var backgroundPosterUrl: String? = null,
    override var duration: Int? = null,
    override var comingSoon: Boolean = false,
    override var posterHeaders: Map<String, String>? = null,
    var showStatus: ShowStatus? = null
) : LoadResponse

data class AnimeLoadResponse(
    var engName: String? = null,
    var japName: String? = null,
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.Anime,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    var episodes: MutableMap<DubStatus, List<Episode>> = mutableMapOf(),
    var showStatus: ShowStatus? = null,
    override var plot: String? = null,
    override var tags: List<String>? = null,
    override var rating: Int? = null,
    override var recommendations: List<SearchResponse>? = null,
    override var backgroundPosterUrl: String? = null,
    override var duration: Int? = null,
    override var comingSoon: Boolean = false,
    override var posterHeaders: Map<String, String>? = null
) : LoadResponse

data class SubtitleFile(
    val lang: String,
    val url: String
)

data class ExtractorLink(
    val source: String,
    val name: String,
    val url: String,
    val referer: String = "",
    val quality: Int = 0,
    val isM3u8: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
    val extractorData: String? = null
)

open class MainAPI {
    open var mainUrl: String = ""
    open var name: String = "NONE"
    open val hasMainPage: Boolean = false
    open var lang: String = "en"
    open val hasQuickSearch: Boolean = false
    open val hasChromecastSupport: Boolean = true
    open val hasDownloadSupport: Boolean = true
    open val usesWebView: Boolean = false
    open val sequentialMainPage: Boolean = false
    open val sequentialMainPageDelay: Long = 0L
    open val instantLinkLoading: Boolean = false
    open val vpnStatus: VPNStatus = VPNStatus.None
    open val providerType: ProviderType = ProviderType.DirectProvider
    open val supportedTypes: Set<TvType> = setOf(TvType.Movie, TvType.TvSeries)
    open val mainPage: List<MainPageData> = emptyList()
    open var sourcePlugin: String? = null

    open suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? = null
    open suspend fun search(query: String): List<SearchResponse>? = emptyList()
    open suspend fun quickSearch(query: String): List<SearchResponse>? = search(query)
    open suspend fun load(url: String): LoadResponse? = null
    open suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean = false
}

fun MainAPI.fixUrlNull(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return fixUrl(url)
}

fun MainAPI.fixUrl(url: String): String {
    if (url.startsWith("http://") || url.startsWith("https://")) return url
    if (url.startsWith("//")) return "https:$url"
    val base = mainUrl.trimEnd('/')
    return if (url.startsWith("/")) "$base$url" else "$base/$url"
}

fun mainPageOf(vararg items: Pair<String, String>): List<MainPageData> =
    items.map { (data, name) -> MainPageData(name = name, data = data) }

fun newHomePageResponse(name: String, list: List<SearchResponse>, hasNext: Boolean = false): HomePageResponse =
    HomePageResponse(listOf(HomePageList(name, list)), hasNext)

fun newHomePageResponse(list: HomePageList, hasNext: Boolean = false): HomePageResponse =
    HomePageResponse(listOf(list), hasNext)

fun newHomePageResponse(list: List<HomePageList>, hasNext: Boolean = false): HomePageResponse =
    HomePageResponse(list, hasNext)

fun MainAPI.newMovieSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Movie,
    initializer: MovieSearchResponse.() -> Unit = {}
): MovieSearchResponse = MovieSearchResponse(name, fixUrl(url), this.name, type).apply(initializer)

fun MainAPI.newTvSeriesSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.TvSeries,
    initializer: TvSeriesSearchResponse.() -> Unit = {}
): TvSeriesSearchResponse = TvSeriesSearchResponse(name, fixUrl(url), this.name, type).apply(initializer)

fun MainAPI.newAnimeSearchResponse(
    name: String,
    url: String,
    type: TvType = TvType.Anime,
    initializer: AnimeSearchResponse.() -> Unit = {}
): AnimeSearchResponse = AnimeSearchResponse(name, fixUrl(url), this.name, type).apply(initializer)

fun MainAPI.newMovieLoadResponse(
    name: String,
    url: String,
    type: TvType,
    dataUrl: String,
    initializer: MovieLoadResponse.() -> Unit = {}
): MovieLoadResponse = MovieLoadResponse(name, fixUrl(url), this.name, type, dataUrl).apply(initializer)

fun MainAPI.newTvSeriesLoadResponse(
    name: String,
    url: String,
    type: TvType,
    episodes: List<Episode>,
    initializer: TvSeriesLoadResponse.() -> Unit = {}
): TvSeriesLoadResponse = TvSeriesLoadResponse(name, fixUrl(url), this.name, type, episodes).apply(initializer)

fun MainAPI.newAnimeLoadResponse(
    name: String,
    url: String,
    type: TvType,
    comingSoonIfNone: Boolean = true,
    initializer: AnimeLoadResponse.() -> Unit = {}
): AnimeLoadResponse = AnimeLoadResponse(
    engName = name,
    name = name,
    url = fixUrl(url),
    apiName = this.name,
    type = type
).apply(initializer)

fun AnimeLoadResponse.addEpisodes(status: DubStatus, episodes: List<Episode>) {
    this.episodes[status] = episodes
}

fun MainAPI.newEpisode(url: String, initializer: Episode.() -> Unit = {}): Episode =
    Episode(url).apply(initializer)

fun LoadResponse.addDuration(input: String?) {
    if (input.isNullOrBlank()) return
    duration = Regex("\\d+").find(input)?.value?.toIntOrNull()
}

fun AnimeSearchResponse.addDubStatus(status: DubStatus, episodes: Int? = null) {
    if (dubStatus == null) dubStatus = mutableSetOf()
    dubStatus?.add(status)
}
