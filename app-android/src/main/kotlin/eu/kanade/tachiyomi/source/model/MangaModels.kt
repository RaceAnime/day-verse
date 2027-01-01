package eu.kanade.tachiyomi.source.model

enum class UpdateStrategy {
    ALWAYS_UPDATE,
    ONLY_FETCH_ONCE
}

open class Filter<T>(val name: String, var state: T) {
    open class CheckBox(name: String, state: Boolean = false) : Filter<Boolean>(name, state)
    open class Text(name: String, state: String = "") : Filter<String>(name, state)
    open class Select<V>(name: String, val values: Array<V>, state: Int = 0) : Filter<Int>(name, state)
    open class Group<V>(name: String, state: List<V>) : Filter<List<V>>(name, state)
    open class Header(name: String) : Filter<Any>(name, 0)
    open class Separator(name: String = "") : Filter<Any>(name, 0)
    open class TriState(name: String, state: Int = STATE_IGNORE) : Filter<Int>(name, state) {
        fun isIgnored() = state == STATE_IGNORE
        fun isIncluded() = state == STATE_INCLUDE
        fun isExcluded() = state == STATE_EXCLUDE
        companion object {
            const val STATE_IGNORE = 0
            const val STATE_INCLUDE = 1
            const val STATE_EXCLUDE = 2
        }
    }
    open class Sort(name: String, val values: Array<String>, state: Selection? = null) : Filter<Sort.Selection?>(name, state) {
        data class Selection(val index: Int, val ascending: Boolean)
    }
}

class FilterList(val list: List<Filter<*>>) : List<Filter<*>> by list {
    constructor(vararg filters: Filter<*>) : this(filters.toList())
    override fun equals(other: Any?): Boolean = false
    override fun hashCode(): Int = list.hashCode()
}

interface SManga {
    var url: String
    var title: String
    var artist: String?
    var author: String?
    var description: String?
    var genre: String?
    var status: Int
    var thumbnail_url: String?
    var update_strategy: UpdateStrategy
    var initialized: Boolean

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

    fun copyFrom(other: SManga) {
        author = other.author
        artist = other.artist
        description = other.description
        genre = other.genre
        thumbnail_url = other.thumbnail_url
        status = other.status
        update_strategy = other.update_strategy
    }

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6
        fun create(): SManga = SMangaImpl()
    }
}

data class SMangaImpl(
    override var url: String = "",
    override var title: String = "",
    override var artist: String? = null,
    override var author: String? = null,
    override var description: String? = null,
    override var genre: String? = null,
    override var status: Int = 0,
    override var thumbnail_url: String? = null,
    override var update_strategy: UpdateStrategy = UpdateStrategy.ALWAYS_UPDATE,
    override var initialized: Boolean = false
) : SManga

interface SChapter {
    var url: String
    var name: String
    var date_upload: Long
    var chapter_number: Float
    var scanlator: String?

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

    fun copyFrom(other: SChapter) {
        name = other.name
        url = other.url
        date_upload = other.date_upload
        chapter_number = other.chapter_number
        scanlator = other.scanlator
    }

    companion object {
        fun create(): SChapter = SChapterImpl()
    }
}

data class SChapterImpl(
    override var url: String = "",
    override var name: String = "",
    override var date_upload: Long = 0L,
    override var chapter_number: Float = -1f,
    override var scanlator: String? = null
) : SChapter

data class Page(
    val index: Int,
    val url: String = "",
    var imageUrl: String? = null
)

data class MangasPage(
    val mangas: List<SManga>,
    val hasNextPage: Boolean
)
