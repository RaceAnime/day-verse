package eu.kanade.tachiyomi.source.online

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.util.asJsoup
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import rx.Observable
import uy.kohesive.injekt.Injekt
import java.security.MessageDigest

interface CatalogueSource : Source {
    val supportsLatest: Boolean
    fun getFilterList(): FilterList = FilterList()
    suspend fun getPopularManga(page: Int): MangasPage = MangasPage(emptyList(), false)
    suspend fun getLatestUpdates(page: Int): MangasPage = MangasPage(emptyList(), false)
    suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage = MangasPage(emptyList(), false)
    fun fetchPopularManga(page: Int): Observable<MangasPage> = Observable.empty()
    fun fetchLatestUpdates(page: Int): Observable<MangasPage> = Observable.empty()
    fun fetchSearchManga(page: Int, query: String, filters: FilterList): Observable<MangasPage> = Observable.empty()
}

abstract class HttpSource : CatalogueSource {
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
        add("User-Agent", network.defaultUserAgentProvider())
    }

    protected open fun popularMangaRequest(page: Int): Request = Request.Builder().url(baseUrl).headers(headers).build()
    protected open fun popularMangaParse(response: Response): MangasPage = MangasPage(emptyList(), false)
    protected open fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request = popularMangaRequest(page)
    protected open fun searchMangaParse(response: Response): MangasPage = MangasPage(emptyList(), false)
    protected open fun latestUpdatesRequest(page: Int): Request = popularMangaRequest(page)
    protected open fun latestUpdatesParse(response: Response): MangasPage = MangasPage(emptyList(), false)
    protected open fun mangaDetailsRequest(manga: SManga): Request = Request.Builder().url(absUrl(manga.url)).headers(headers).build()
    protected open fun mangaDetailsParse(response: Response): SManga = SManga.create()
    protected open fun chapterListRequest(manga: SManga): Request = mangaDetailsRequest(manga)
    protected open fun chapterListParse(response: Response): List<SChapter> = emptyList()
    protected open fun pageListRequest(chapter: SChapter): Request = Request.Builder().url(absUrl(chapter.url)).headers(headers).build()
    protected open fun pageListParse(response: Response): List<Page> = emptyList()
    protected open fun imageUrlRequest(page: Page): Request = Request.Builder().url(absUrl(page.url)).headers(headers).build()
    protected open fun imageUrlParse(response: Response): String = ""

    override suspend fun getPopularManga(page: Int): MangasPage =
        popularMangaParse(client.newCall(popularMangaRequest(page)).execute())
    override suspend fun getLatestUpdates(page: Int): MangasPage =
        latestUpdatesParse(client.newCall(latestUpdatesRequest(page)).execute())
    override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
        searchMangaParse(client.newCall(searchMangaRequest(page, query, filters)).execute())
    open suspend fun getMangaDetails(manga: SManga): SManga =
        mangaDetailsParse(client.newCall(mangaDetailsRequest(manga)).execute())
    open suspend fun getChapterList(manga: SManga): List<SChapter> =
        chapterListParse(client.newCall(chapterListRequest(manga)).execute())
    open suspend fun getPageList(chapter: SChapter): List<Page> =
        pageListParse(client.newCall(pageListRequest(chapter)).execute())
    open suspend fun getImageUrl(page: Page): String =
        page.imageUrl ?: imageUrlParse(client.newCall(imageUrlRequest(page)).execute())

    override fun fetchPopularManga(page: Int): Observable<MangasPage> =
        Observable.fromCallable { popularMangaParse(client.newCall(popularMangaRequest(page)).execute()) }
    override fun fetchLatestUpdates(page: Int): Observable<MangasPage> =
        Observable.fromCallable { latestUpdatesParse(client.newCall(latestUpdatesRequest(page)).execute()) }
    override fun fetchSearchManga(page: Int, query: String, filters: FilterList): Observable<MangasPage> =
        Observable.fromCallable { searchMangaParse(client.newCall(searchMangaRequest(page, query, filters)).execute()) }

    open fun getMangaUrl(manga: SManga): String = absUrl(manga.url)
    open fun getChapterUrl(chapter: SChapter): String = absUrl(chapter.url)

    private fun absUrl(u: String): String =
        if (u.startsWith("http")) u else "${baseUrl.trimEnd('/')}/${u.trimStart('/')}"
}

abstract class ParsedHttpSource : HttpSource() {
    protected abstract fun popularMangaSelector(): String
    protected abstract fun popularMangaFromElement(element: Element): SManga
    protected abstract fun popularMangaNextPageSelector(): String?

    override fun popularMangaParse(response: Response): MangasPage {
        val doc = response.asJsoup()
        val list = doc.select(popularMangaSelector()).map { popularMangaFromElement(it) }
        val next = popularMangaNextPageSelector()?.let { doc.select(it).first() != null } ?: false
        return MangasPage(list, next)
    }

    protected abstract fun searchMangaSelector(): String
    protected abstract fun searchMangaFromElement(element: Element): SManga
    protected abstract fun searchMangaNextPageSelector(): String?

    override fun searchMangaParse(response: Response): MangasPage {
        val doc = response.asJsoup()
        val list = doc.select(searchMangaSelector()).map { searchMangaFromElement(it) }
        val next = searchMangaNextPageSelector()?.let { doc.select(it).first() != null } ?: false
        return MangasPage(list, next)
    }

    protected abstract fun latestUpdatesSelector(): String
    protected abstract fun latestUpdatesFromElement(element: Element): SManga
    protected abstract fun latestUpdatesNextPageSelector(): String?

    override fun latestUpdatesParse(response: Response): MangasPage {
        val doc = response.asJsoup()
        val list = doc.select(latestUpdatesSelector()).map { latestUpdatesFromElement(it) }
        val next = latestUpdatesNextPageSelector()?.let { doc.select(it).first() != null } ?: false
        return MangasPage(list, next)
    }

    protected abstract fun mangaDetailsParse(document: Document): SManga
    override fun mangaDetailsParse(response: Response): SManga = mangaDetailsParse(response.asJsoup())

    protected abstract fun chapterListSelector(): String
    protected abstract fun chapterFromElement(element: Element): SChapter
    override fun chapterListParse(response: Response): List<SChapter> =
        response.asJsoup().select(chapterListSelector()).map { chapterFromElement(it) }

    override fun pageListParse(response: Response): List<Page> = pageListParse(response.asJsoup())
    protected abstract fun pageListParse(document: Document): List<Page>

    override fun imageUrlParse(response: Response): String = imageUrlParse(response.asJsoup())
    protected abstract fun imageUrlParse(document: Document): String
}
