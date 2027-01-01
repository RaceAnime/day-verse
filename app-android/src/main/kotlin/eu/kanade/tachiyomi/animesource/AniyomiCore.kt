package eu.kanade.tachiyomi.animesource

import android.content.SharedPreferences
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.NetworkHelper
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import rx.Observable
import java.util.concurrent.TimeUnit

interface AnimeSource {
    val id: Long
    val name: String
    val lang: String
}

interface AnimeCatalogueSource : AnimeSource {
    val supportsLatest: Boolean
    fun getFilterList(): AnimeFilterList = AnimeFilterList()
    suspend fun getPopularAnime(page: Int): AnimesPage = AnimesPage(emptyList(), false)
    suspend fun getLatestUpdates(page: Int): AnimesPage = AnimesPage(emptyList(), false)
    suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage = AnimesPage(emptyList(), false)
    fun fetchPopularAnime(page: Int): Observable<AnimesPage> = Observable.empty()
    fun fetchLatestUpdates(page: Int): Observable<AnimesPage> = Observable.empty()
    fun fetchSearchAnime(page: Int, query: String, filters: AnimeFilterList): Observable<AnimesPage> = Observable.empty()
}

interface ConfigurableAnimeSource : AnimeSource {
    fun setupPreferenceScreen(screen: Any) {}
}

interface AnimeSourceFactory {
    fun createSources(): List<AnimeSource>
}
