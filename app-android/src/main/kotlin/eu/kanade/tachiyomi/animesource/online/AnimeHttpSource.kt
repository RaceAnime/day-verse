package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.NetworkHelper
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import uy.kohesive.injekt.Injekt

abstract class AnimeHttpSource : AnimeCatalogueSource {
    protected open val network: NetworkHelper by lazy {
        Injekt.getInstance(NetworkHelper::class.java) as NetworkHelper
    }
    abstract val baseUrl: String
    open val versionId: Int = 1
    override val lang: String = "en"
    override val id: Long get() = (name + lang + versionId).hashCode().toLong()
    open val client: OkHttpClient get() = network.cloudflareClient
    open val headers: Headers by lazy { headersBuilder().build() }

    protected open fun headersBuilder(): Headers.Builder = Headers.Builder().apply {
        add("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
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
    protected open fun hosterListParse(response: Response): List<Hoster> = emptyList()
    open suspend fun getVideoList(episode: SEpisode): List<Video> = videoListParse(client.newCall(videoListRequest(episode)).execute())
    open suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = episodeListParse(client.newCall(episodeListRequest(anime)).execute())
    open suspend fun getHosterList(episode: SEpisode): List<Hoster> = emptyList()
    open suspend fun getVideoList(hoster: Hoster): List<Video> = hoster.videoList.orEmpty()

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
