package eu.kanade.tachiyomi.animesource.model

import okhttp3.Headers

open class AnimeFilter<T>(val name: String, var state: T) {
    open class CheckBox(name: String, state: Boolean = false) : AnimeFilter<Boolean>(name, state)
    open class Text(name: String, state: String = "") : AnimeFilter<String>(name, state)
    open class Select<V>(name: String, val values: Array<V>, state: Int = 0) : AnimeFilter<Int>(name, state)
    open class Group<V>(name: String, state: List<V>) : AnimeFilter<List<V>>(name, state)
    open class Header(name: String) : AnimeFilter<Any>(name, 0)
    open class Separator(name: String = "") : AnimeFilter<Any>(name, 0)
    open class TriState(name: String, state: Int = STATE_IGNORE) : AnimeFilter<Int>(name, state) {
        fun isIgnored() = state == STATE_IGNORE
        fun isIncluded() = state == STATE_INCLUDE
        fun isExcluded() = state == STATE_EXCLUDE
        companion object {
            const val STATE_IGNORE = 0
            const val STATE_INCLUDE = 1
            const val STATE_EXCLUDE = 2
        }
    }
    open class Sort(name: String, val values: Array<String>, state: Selection? = null) : AnimeFilter<Sort.Selection?>(name, state) {
        data class Selection(val index: Int, val ascending: Boolean)
    }
}

class AnimeFilterList(val list: List<AnimeFilter<*>>) : List<AnimeFilter<*>> by list {
    constructor(vararg filters: AnimeFilter<*>) : this(filters.toList())
    override fun equals(other: Any?): Boolean = false
    override fun hashCode(): Int = list.hashCode()
}

enum class FetchType { Episodes, Seasons }
enum class ChapterType { Episode, Filler, Recap, Mixed }
enum class AnimeRelation { Sequel, Prequel, SideStory, Summary, SpinOff, Other }

data class TimeStamp(val start: Double, val end: Double, val name: String, val type: String = "")
data class Track(val url: String, val lang: String)
data class HttpServer(val name: String, val url: String)
data class MPVStreamable(val url: String, val headers: Headers? = null)

data class Hoster(
    val hosterUrl: String = "",
    val hosterName: String = "",
    val videoList: List<Video>? = null,
    val internalData: String = "",
    val lazy: Boolean = false
)

interface SAnime {
    var url: String
    var title: String
    var artist: String?
    var author: String?
    var description: String?
    var genre: String?
    var status: Int
    var thumbnail_url: String?
    var background_thumbnail_url: String?
    var update_strategy: AnimeUpdateStrategy
    var initialized: Boolean
    var fetch_type: FetchType
    var memo: String?

    fun getGenres(): List<String>? = genre?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }

    fun setUrlWithoutDomain(url: String) {
        this.url = runCatching {
            val u = java.net.URI(url)
            buildString {
                if (!u.rawPath.isNullOrEmpty()) append(u.rawPath) else append("/")
                if (!u.rawQuery.isNullOrEmpty()) append("?${u.rawQuery}")
                if (!u.rawFragment.isNullOrEmpty()) append("#${u.rawFragment}")
            }
        }.getOrDefault(url)
    }

    fun copyFrom(other: SAnime) {
        author = other.author
        artist = other.artist
        description = other.description
        genre = other.genre
        thumbnail_url = other.thumbnail_url
        background_thumbnail_url = other.background_thumbnail_url
        status = other.status
        update_strategy = other.update_strategy
        fetch_type = other.fetch_type
        memo = other.memo
    }

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6

        fun create(): SAnime = SAnimeImpl()
    }
}

data class SAnimeImpl(
    override var url: String = "",
    override var title: String = "",
    override var artist: String? = null,
    override var author: String? = null,
    override var description: String? = null,
    override var genre: String? = null,
    override var status: Int = 0,
    override var thumbnail_url: String? = null,
    override var background_thumbnail_url: String? = null,
    override var update_strategy: AnimeUpdateStrategy = AnimeUpdateStrategy.ALWAYS_UPDATE,
    override var initialized: Boolean = false,
    override var fetch_type: FetchType = FetchType.Episodes,
    override var memo: String? = null
) : SAnime

interface SEpisode {
    var url: String
    var name: String
    var date_upload: Long
    var episode_number: Float
    var scanlator: String?
    var fillermark: Boolean
    var summary: String?
    var preview_url: String?
    var type: ChapterType

    fun setUrlWithoutDomain(url: String) {
        this.url = runCatching {
            val u = java.net.URI(url)
            buildString {
                if (!u.rawPath.isNullOrEmpty()) append(u.rawPath) else append("/")
                if (!u.rawQuery.isNullOrEmpty()) append("?${u.rawQuery}")
                if (!u.rawFragment.isNullOrEmpty()) append("#${u.rawFragment}")
            }
        }.getOrDefault(url)
    }

    fun copyFrom(other: SEpisode) {
        name = other.name
        url = other.url
        date_upload = other.date_upload
        episode_number = other.episode_number
        scanlator = other.scanlator
        fillermark = other.fillermark
        summary = other.summary
        preview_url = other.preview_url
        type = other.type
    }

    companion object {
        fun create(): SEpisode = SEpisodeImpl()
    }
}

data class SEpisodeImpl(
    override var url: String = "",
    override var name: String = "",
    override var date_upload: Long = 0L,
    override var episode_number: Float = -1f,
    override var scanlator: String? = null,
    override var fillermark: Boolean = false,
    override var summary: String? = null,
    override var preview_url: String? = null,
    override var type: ChapterType = ChapterType.Episode
) : SEpisode

data class SAnimeEpisodeUpdate(val anime: SAnime, val episodes: List<SEpisode> = emptyList())
data class SAnimeSeasonUpdate(val anime: SAnime, val seasons: List<SAnime> = emptyList())

data class Video(
    var url: String = "",
    var quality: String = "",
    var videoUrl: String? = url,
    var headers: Headers? = null,
    var subtitleTracks: List<Track> = emptyList(),
    var audioTracks: List<Track> = emptyList(),
    var timestamps: List<TimeStamp> = emptyList(),
    var initialized: Boolean = true,
    var preferred: Boolean = false,
    var internalData: String = ""
) {
    constructor(
        videoUrl: String,
        quality: String,
        videoTitle: String? = null,
        headers: Headers? = null,
        subtitleTracks: List<Track> = emptyList(),
        audioTracks: List<Track> = emptyList()
    ) : this(
        url = videoUrl,
        quality = videoTitle ?: quality,
        videoUrl = videoUrl,
        headers = headers,
        subtitleTracks = subtitleTracks,
        audioTracks = audioTracks
    )
}

data class AnimesPage(
    val animes: List<SAnime>,
    val hasNextPage: Boolean
)
