package eu.kanade.tachiyomi.source

import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import rx.Observable
import java.util.concurrent.TimeUnit

/**
 * Minimal binary-compatible Tachiyomi / Mihon / Aniyomi host SDK stubs backed by real OkHttp + RxJava.
 */
interface Source {
    val id: Long
    val name: String
    val lang: String
}

interface CatalogueSource : Source {
    val supportsLatest: Boolean
    fun fetchPopularManga(page: Int): Observable<MangasPage>
    fun fetchSearchManga(page: Int, query: String, filters: FilterList): Observable<MangasPage>
    fun fetchLatestUpdates(page: Int): Observable<MangasPage>
    fun getFilterList(): FilterList = FilterList()
}

interface SourceFactory {
    fun createSources(): List<Source>
}

open class FilterList(val list: List<Any> = emptyList())

data class SManga(
    var url: String = "",
    var title: String = "",
    var artist: String? = null,
    var author: String? = null,
    var description: String? = null,
    var genre: String? = null,
    var status: Int = 0,
    var thumbnail_url: String? = null
) {
    companion object {
        fun create(): SManga = SManga()
    }
}

data class SChapter(
    var url: String = "",
    var name: String = "",
    var date_upload: Long = 0L,
    var chapter_number: Float = -1f
) {
    companion object {
        fun create(): SChapter = SChapter()
    }
}

data class Page(
    val index: Int,
    val url: String = "",
    var imageUrl: String? = null
)

data class MangasPage(
    val mangas: List<SManga>,
    val hasNextPage: Boolean
)

abstract class HttpSource : CatalogueSource {
    abstract val baseUrl: String
    open val versionId: Int = 1
    override val lang: String = "en"
    override val id: Long get() = (name + lang + versionId).hashCode().toLong()

    open val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    open val headers: Headers by lazy {
        Headers.Builder()
            .add("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .build()
    }

    open fun popularMangaRequest(page: Int): Request = Request.Builder().url(baseUrl).headers(headers).build()
    open fun popularMangaParse(response: Response): MangasPage = MangasPage(emptyList(), false)
    open fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request = popularMangaRequest(page)
    open fun searchMangaParse(response: Response): MangasPage = MangasPage(emptyList(), false)
    open fun latestUpdatesRequest(page: Int): Request = popularMangaRequest(page)
    open fun latestUpdatesParse(response: Response): MangasPage = MangasPage(emptyList(), false)
    open fun mangaDetailsRequest(manga: SManga): Request = Request.Builder().url(fullUrl(manga.url)).headers(headers).build()
    open fun mangaDetailsParse(response: Response): SManga = SManga.create()
    open fun chapterListRequest(manga: SManga): Request = mangaDetailsRequest(manga)
    open fun chapterListParse(response: Response): List<SChapter> = emptyList()
    open fun pageListRequest(chapter: SChapter): Request = Request.Builder().url(fullUrl(chapter.url)).headers(headers).build()
    open fun pageListParse(response: Response): List<Page> = emptyList()

    private fun fullUrl(u: String): String =
        if (u.startsWith("http")) u else "${baseUrl.trimEnd('/')}/${u.trimStart('/')}"

    override fun fetchPopularManga(page: Int): Observable<MangasPage> =
        Observable.fromCallable { popularMangaParse(client.newCall(popularMangaRequest(page)).execute()) }

    override fun fetchSearchManga(page: Int, query: String, filters: FilterList): Observable<MangasPage> =
        Observable.fromCallable { searchMangaParse(client.newCall(searchMangaRequest(page, query, filters)).execute()) }

    override fun fetchLatestUpdates(page: Int): Observable<MangasPage> =
        Observable.fromCallable { latestUpdatesParse(client.newCall(latestUpdatesRequest(page)).execute()) }

    open fun fetchChapterListSync(manga: SManga): List<SChapter> =
        chapterListParse(client.newCall(chapterListRequest(manga)).execute())

    open fun fetchPageListSync(chapter: SChapter): List<Page> =
        pageListParse(client.newCall(pageListRequest(chapter)).execute())
}

// --- Aniyomi Anime Source Compat ---
data class SAnime(
    var url: String = "",
    var title: String = "",
    var description: String? = null,
    var thumbnail_url: String? = null,
    var status: Int = 0
) {
    companion object {
        fun create(): SAnime = SAnime()
    }
}

data class SEpisode(
    var url: String = "",
    var name: String = "",
    var episode_number: Float = -1f
) {
    companion object {
        fun create(): SEpisode = SEpisode()
    }
}

data class Video(
    val url: String,
    val quality: String,
    val videoUrl: String? = url,
    val headers: Headers? = null
)

data class AnimesPage(
    val animes: List<SAnime>,
    val hasNextPage: Boolean
)

interface AnimeSource : Source
interface AnimeSourceFactory {
    fun createSources(): List<AnimeSource>
}

abstract class AnimeHttpSource : AnimeSource {
    abstract val baseUrl: String
    open val versionId: Int = 1
    override val lang: String = "en"
    override val id: Long get() = (name + lang + versionId).hashCode().toLong()

    open val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    open val headers: Headers by lazy {
        Headers.Builder()
            .add("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .build()
    }

    open fun popularAnimeRequest(page: Int): Request = Request.Builder().url(baseUrl).headers(headers).build()
    open fun popularAnimeParse(response: Response): AnimesPage = AnimesPage(emptyList(), false)
    open fun searchAnimeRequest(page: Int, query: String): Request = popularAnimeRequest(page)
    open fun searchAnimeParse(response: Response): AnimesPage = AnimesPage(emptyList(), false)
    open fun latestUpdatesRequest(page: Int): Request = popularAnimeRequest(page)
    open fun latestUpdatesParse(response: Response): AnimesPage = AnimesPage(emptyList(), false)
    open fun episodeListRequest(anime: SAnime): Request = Request.Builder().url(fullUrl(anime.url)).headers(headers).build()
    open fun episodeListParse(response: Response): List<SEpisode> = emptyList()
    open fun videoListRequest(episode: SEpisode): Request = Request.Builder().url(fullUrl(episode.url)).headers(headers).build()
    open fun videoListParse(response: Response): List<Video> = emptyList()

    private fun fullUrl(u: String): String =
        if (u.startsWith("http")) u else "${baseUrl.trimEnd('/')}/${u.trimStart('/')}"

    fun fetchPopularSync(page: Int): AnimesPage = popularAnimeParse(client.newCall(popularAnimeRequest(page)).execute())
    fun fetchLatestSync(page: Int): AnimesPage = latestUpdatesParse(client.newCall(latestUpdatesRequest(page)).execute())
    fun fetchSearchSync(page: Int, query: String): AnimesPage = searchAnimeParse(client.newCall(searchAnimeRequest(page, query)).execute())
    fun fetchEpisodesSync(anime: SAnime): List<SEpisode> = episodeListParse(client.newCall(episodeListRequest(anime)).execute())
    fun fetchVideosSync(episode: SEpisode): List<Video> = videoListParse(client.newCall(videoListRequest(episode)).execute())
}
