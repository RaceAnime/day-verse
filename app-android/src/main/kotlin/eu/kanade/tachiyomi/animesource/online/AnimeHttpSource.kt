package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.util.asJsoup
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import uy.kohesive.injekt.Injekt
import java.security.MessageDigest

abstract class AnimeHttpSource : AnimeCatalogueSource {
    protected open val network: NetworkHelper by lazy {
        Injekt.getInstance(NetworkHelper::class.java) as NetworkHelper
    }
    abstract val baseUrl: String
    open val versionId: Int = 1
    override val lang: String = "en"
    override val id: Long by lazy {
        val key = "${name.lowercase()}/$lang/$versionId"
        val bytes = MessageDigest.getInstance("MD5").digest(key.toByteArray())
        (0..7).map { bytes[it].toLong() and 0xFFL shl (8 * (7 - it)) }.reduce(Long::or) and Long.MAX_VALUE
    }
    open val client: OkHttpClient get() = network.cloudflareClient
    open val headers: Headers by lazy { headersBuilder().build() }

    protected open fun headersBuilder(): Headers.Builder = Headers.Builder().apply {
        add("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
    }

    protected open fun popularAnimeRequest(page: Int): Request = Request.Builder().url(baseUrl).headers(headers).build()
    protected open fun popularAnimeParse(response: Response): AnimesPage = AnimesPage(emptyList(), false)
    protected open fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request = popularAnimeRequest(page)
    protected open fun searchAnimeParse(response: Response): AnimesPage = AnimesPage(emptyList(), false)
    protected open fun latestUpdatesRequest(page: Int): Request = popularAnimeRequest(page)
    protected open fun latestUpdatesParse(response: Response): AnimesPage = AnimesPage(emptyList(), false)
    protected open fun animeDetailsRequest(anime: SAnime): Request = Request.Builder().url(absUrl(anime.url)).headers(headers).build()
    protected open fun animeDetailsParse(response: Response): SAnime = SAnime.create()
    protected open fun episodeListRequest(anime: SAnime): Request = animeDetailsRequest(anime)
    protected open fun episodeListParse(response: Response): List<SEpisode> = emptyList()
    protected open fun videoListRequest(episode: SEpisode): Request = Request.Builder().url(absUrl(episode.url)).headers(headers).build()
    protected open fun videoListParse(response: Response): List<Video> = emptyList()
    protected open fun hosterListRequest(episode: SEpisode): Request = videoListRequest(episode)
    protected open fun hosterListParse(response: Response): List<Hoster> = emptyList()
    protected open fun videoFromElement(element: Element): Video = throw UnsupportedOperationException("Not implemented")

    open suspend fun getAnimeDetails(anime: SAnime): SAnime = animeDetailsParse(client.newCall(animeDetailsRequest(anime)).execute())
    open suspend fun getVideoList(episode: SEpisode): List<Video> = videoListParse(client.newCall(videoListRequest(episode)).execute())
    open suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = episodeListParse(client.newCall(episodeListRequest(anime)).execute())
    open suspend fun getHosterList(episode: SEpisode): List<Hoster> = hosterListParse(client.newCall(hosterListRequest(episode)).execute())
    open suspend fun getVideoList(hoster: Hoster): List<Video> = hoster.videoList.orEmpty()
    open suspend fun getVideoUrl(video: Video): String = video.videoUrl ?: video.url
    open suspend fun getVideoList(episode: SEpisode, hosters: List<Hoster>): List<Video> = hosters.flatMap { getVideoList(it) }

    override suspend fun getPopularAnime(page: Int): AnimesPage =
        popularAnimeParse(client.newCall(popularAnimeRequest(page)).execute())

    override suspend fun getLatestUpdates(page: Int): AnimesPage =
        latestUpdatesParse(client.newCall(latestUpdatesRequest(page)).execute())

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage =
        searchAnimeParse(client.newCall(searchAnimeRequest(page, query, filters)).execute())

    open fun getAnimeUrl(anime: SAnime): String = absUrl(anime.url)
    open fun getEpisodeUrl(episode: SEpisode): String = absUrl(episode.url)

    private fun absUrl(u: String): String =
        if (u.startsWith("http")) u else "${baseUrl.trimEnd('/')}/${u.trimStart('/')}"
}

abstract class ParsedAnimeHttpSource : AnimeHttpSource() {
    protected abstract fun popularAnimeSelector(): String
    protected abstract fun popularAnimeFromElement(element: Element): SAnime
    protected abstract fun popularAnimeNextPageSelector(): String?

    override fun popularAnimeParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(popularAnimeSelector()).map { popularAnimeFromElement(it) }
        val hasNextPage = popularAnimeNextPageSelector()?.let { document.select(it).first() != null } ?: false
        return AnimesPage(animes, hasNextPage)
    }

    protected abstract fun searchAnimeSelector(): String
    protected abstract fun searchAnimeFromElement(element: Element): SAnime
    protected abstract fun searchAnimeNextPageSelector(): String?

    override fun searchAnimeParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(searchAnimeSelector()).map { searchAnimeFromElement(it) }
        val hasNextPage = searchAnimeNextPageSelector()?.let { document.select(it).first() != null } ?: false
        return AnimesPage(animes, hasNextPage)
    }

    protected abstract fun latestUpdatesSelector(): String
    protected abstract fun latestUpdatesFromElement(element: Element): SAnime
    protected abstract fun latestUpdatesNextPageSelector(): String?

    override fun latestUpdatesParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(latestUpdatesSelector()).map { latestUpdatesFromElement(it) }
        val hasNextPage = latestUpdatesNextPageSelector()?.let { document.select(it).first() != null } ?: false
        return AnimesPage(animes, hasNextPage)
    }

    protected abstract fun animeDetailsParse(document: Document): SAnime
    override fun animeDetailsParse(response: Response): SAnime = animeDetailsParse(response.asJsoup())

    protected abstract fun episodeListSelector(): String
    protected abstract fun episodeFromElement(element: Element): SEpisode
    override fun episodeListParse(response: Response): List<SEpisode> =
        response.asJsoup().select(episodeListSelector()).map { episodeFromElement(it) }

    protected abstract fun videoListSelector(): String
    override fun videoListParse(response: Response): List<Video> =
        response.asJsoup().select(videoListSelector()).map { videoFromElement(it) }
    protected abstract fun videoUrlParse(document: Document): String
}
