@file:JvmName("MainAPIKt")
package com.lagradost.cloudstream3

import android.content.Context
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.util.concurrent.TimeUnit

/**
 * Minimal binary-compatible CloudStream v3 host API surface backed by real OkHttp + Jsoup.
 * Enables Day Verse's `CloudStreamHostLoader` to load & run real `.cs3` plugins in-process
 * via read-only `DexClassLoader` on Android.
 */
enum class TvType {
    Movie, AnimeMovie, TvSeries, Cartoon, Anime, OVA, Torrent, Documentary, AsianDrama, Live, NSFW, Others, Music, AudioBook, Podcast
}

enum class SearchQuality {
    Cam, CamRip, HD, UHD, FourK, WebRip, BluRay, HDR, HQ, SD
}

enum class ShowStatus {
    Completed, Ongoing
}

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CloudstreamPlugin

abstract class Plugin {
    val registeredApis = mutableListOf<MainAPI>()
    open fun load(context: Context) {}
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
    val isSuccessful: Boolean get() = okhttpResponse.isSuccessful
}

object NiceHttpHost {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        params: Map<String, String> = emptyMap()
    ): NiceResponse {
        val fullUrl = if (params.isEmpty()) url else {
            val sep = if (url.contains('?')) "&" else "?"
            url + sep + params.entries.joinToString("&") {
                "${java.net.URLEncoder.encode(it.key, "UTF-8")}=${java.net.URLEncoder.encode(it.value, "UTF-8")}"
            }
        }
        val rb = Request.Builder().url(fullUrl)
            .header("User-Agent", headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
        if (!referer.isNullOrBlank()) rb.header("Referer", referer)
        headers.forEach { (k, v) -> rb.header(k, v) }
        return NiceResponse(client.newCall(rb.build()).execute())
    }

    suspend fun post(
        url: String,
        headers: Map<String, String> = emptyMap(),
        referer: String? = null,
        data: Map<String, String> = emptyMap()
    ): NiceResponse {
        val form = FormBody.Builder().apply {
            data.forEach { (k, v) -> add(k, v) }
        }.build()
        val rb = Request.Builder().url(url).post(form)
            .header("User-Agent", headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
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
}

data class MovieSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Movie,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    var quality: SearchQuality? = null
) : SearchResponse

data class TvSeriesSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.TvSeries,
    override var posterUrl: String? = null,
    override var year: Int? = null
) : SearchResponse

data class AnimeSearchResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType? = TvType.Anime,
    override var posterUrl: String? = null,
    override var year: Int? = null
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
    var description: String? = null
)

interface LoadResponse {
    var name: String
    var url: String
    var apiName: String
    var type: TvType
    var posterUrl: String?
    var year: Int?
    var plot: String?
}

data class MovieLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.Movie,
    var dataUrl: String = url,
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null
) : LoadResponse

data class TvSeriesLoadResponse(
    override var name: String,
    override var url: String,
    override var apiName: String,
    override var type: TvType = TvType.TvSeries,
    var episodes: List<Episode> = emptyList(),
    override var posterUrl: String? = null,
    override var year: Int? = null,
    override var plot: String? = null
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
    val headers: Map<String, String> = emptyMap()
)

open class MainAPI {
    open var mainUrl: String = ""
    open var name: String = "NONE"
    open val hasMainPage: Boolean = false
    open var lang: String = "en"
    open val hasQuickSearch: Boolean = false
    open val supportedTypes: Set<TvType> = setOf(TvType.Movie, TvType.TvSeries)
    open val mainPage: List<MainPageData> = emptyList()

    open suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? = null
    open suspend fun search(query: String): List<SearchResponse>? = emptyList()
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

fun MainAPI.newHomePageResponse(name: String, list: List<SearchResponse>, hasNext: Boolean = false): HomePageResponse =
    HomePageResponse(listOf(HomePageList(name, list)), hasNext)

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

fun MainAPI.newEpisode(url: String, initializer: Episode.() -> Unit = {}): Episode =
    Episode(url).apply(initializer)
