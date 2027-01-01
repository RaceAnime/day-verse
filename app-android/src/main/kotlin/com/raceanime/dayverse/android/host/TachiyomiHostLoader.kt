package com.raceanime.dayverse.android.host

import android.content.Context
import android.content.pm.PackageManager
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.ui.ExplorerItemData
import com.raceanime.dayverse.ui.MediaDetailData
import com.raceanime.dayverse.ui.MediaDetailUnit
import com.raceanime.dayverse.ui.NativeExploreResult
import com.raceanime.dayverse.ui.PlayableStream
import dalvik.system.DexClassLoader
import eu.kanade.tachiyomi.animesource.AnimeSourceFactory
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.SAnime as RealSAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode as RealSEpisode
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource as RealAnimeHttpSource
import eu.kanade.tachiyomi.source.AnimeHttpSource
import eu.kanade.tachiyomi.source.FilterList
import eu.kanade.tachiyomi.source.HttpSource
import eu.kanade.tachiyomi.source.SAnime
import eu.kanade.tachiyomi.source.SChapter
import eu.kanade.tachiyomi.source.SEpisode
import eu.kanade.tachiyomi.source.SManga
import eu.kanade.tachiyomi.source.SourceFactory
import eu.kanade.tachiyomi.source.model.FilterList as RealFilterList
import eu.kanade.tachiyomi.source.model.SChapter as RealSChapter
import eu.kanade.tachiyomi.source.model.SManga as RealSManga
import eu.kanade.tachiyomi.source.online.HttpSource as RealHttpSource
import uy.kohesive.injekt.InjektAppHolder
import java.io.File

/**
 * Sandboxed Android `DexClassLoader` host for Tachiyomi / Mihon / Aniyomi `.apk` extensions.
 *
 * Supports:
 *  - Modern Aniyomi v16 (`eu.kanade.tachiyomi.animesource.online.AnimeHttpSource` / `ParsedAnimeHttpSource`)
 *  - Modern Mihon / Tachiyomi (`eu.kanade.tachiyomi.source.online.HttpSource` / `ParsedHttpSource`)
 *  - Legacy compat base classes (`eu.kanade.tachiyomi.source.HttpSource` / `AnimeHttpSource`)
 */
class TachiyomiHostLoader(private val context: Context) {

    private val loadedObjects = mutableMapOf<String, Any>()

    init {
        InjektAppHolder.appContext = context.applicationContext
    }

    @Synchronized
    private fun loadSourceInstance(ext: ExtensionItem): Result<Any> = runCatching {
        loadedObjects[ext.id]?.let { return Result.success(it) }
        val rawPath = ext.localPath ?: error("Package not downloaded locally yet")
        val src = File(rawPath)
        if (!src.exists() || src.length() <= 0L) error("Missing .apk file at $rawPath")

        val hostDir = File(context.filesDir, "apk_host").apply { mkdirs() }
        val safeApk = File(hostDir, "${ext.id.replace(Regex("[^A-Za-z0-9._-]"), "_")}.apk")
        if (!safeApk.exists() || safeApk.length() != src.length()) {
            if (safeApk.exists()) safeApk.setWritable(true)
            src.copyTo(safeApk, overwrite = true)
        }
        safeApk.setReadOnly()

        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageArchiveInfo(
            safeApk.absolutePath,
            PackageManager.GET_META_DATA or PackageManager.GET_ACTIVITIES
        ) ?: error("Could not read APK manifest metadata from ${safeApk.name}")

        val meta = pkgInfo.applicationInfo?.metaData
        val rawClass = meta?.getString("tachiyomi.extension.class")
            ?: meta?.getString("tachiyomi.animeextension.class")
            ?: error("APK manifest missing tachiyomi.extension.class / tachiyomi.animeextension.class")

        val pkgName = pkgInfo.packageName.orEmpty()
        val candidates = rawClass.split(';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { if (it.startsWith(".")) pkgName + it else it }

        val optDir = File(context.codeCacheDir, "apk_opt").apply { mkdirs() }
        val loader = DexClassLoader(
            safeApk.absolutePath,
            optDir.absolutePath,
            context.applicationInfo?.nativeLibraryDir,
            TachiyomiHostLoader::class.java.classLoader
        )

        var lastErr: Throwable? = null
        var inst: Any? = null
        for (fullClassName in candidates) {
            try {
                val cls = loader.loadClass(fullClassName)
                inst = cls.getDeclaredConstructor().newInstance()
                break
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        val created = inst ?: throw (lastErr ?: ClassNotFoundException("No extension class loadable from $candidates"))
        val resolved = when (created) {
            is SourceFactory -> created.createSources().firstOrNull() ?: error("SourceFactory returned 0 sources")
            is AnimeSourceFactory -> created.createSources().firstOrNull() ?: error("AnimeSourceFactory returned 0 sources")
            is eu.kanade.tachiyomi.source.AnimeSourceFactory -> created.createSources().firstOrNull() ?: error("AnimeSourceFactory returned 0 sources")
            else -> created
        }
        loadedObjects[ext.id] = resolved
        resolved
    }

    suspend fun explore(ext: ExtensionItem, mode: String, query: String, page: Int): Result<NativeExploreResult> {
        return try {
            val src = loadSourceInstance(ext).getOrElse { return Result.failure(it) }
            when (src) {
                is RealAnimeHttpSource -> {
                    val res = when {
                        mode == "search" && query.isNotBlank() -> src.getSearchAnime(page, query, AnimeFilterList())
                        mode == "latest" -> src.getLatestUpdates(page)
                        else -> src.getPopularAnime(page)
                    }
                    val items = res.animes.mapIndexed { i, a ->
                        ExplorerItemData("an_${i}_${a.url}", a.title, src.name, a.url, a.thumbnail_url, "Anime")
                    }
                    Result.success(NativeExploreResult(items.distinctBy { it.id }, "Loaded ${items.size} item(s) via Aniyomi v16 host (${src.name})"))
                }
                is RealHttpSource -> {
                    val res = when {
                        mode == "search" && query.isNotBlank() -> src.getSearchManga(page, query, RealFilterList())
                        mode == "latest" -> src.getLatestUpdates(page)
                        else -> src.getPopularManga(page)
                    }
                    val items = res.mangas.mapIndexed { i, m ->
                        ExplorerItemData("mg_${i}_${m.url}", m.title, src.name, m.url, m.thumbnail_url, "Manga")
                    }
                    Result.success(NativeExploreResult(items.distinctBy { it.id }, "Loaded ${items.size} item(s) via Mihon host (${src.name})"))
                }
                is AnimeHttpSource -> {
                    val res = when {
                        mode == "search" && query.isNotBlank() -> src.fetchSearchSync(page, query)
                        mode == "latest" -> src.fetchLatestSync(page)
                        else -> src.fetchPopularSync(page)
                    }
                    val items = res.animes.mapIndexed { i, a ->
                        ExplorerItemData("an_${i}_${a.url}", a.title, src.name, a.url, a.thumbnail_url, "Anime")
                    }
                    Result.success(NativeExploreResult(items.distinctBy { it.id }, "Loaded ${items.size} item(s) via Aniyomi host (${src.name})"))
                }
                is HttpSource -> {
                    val obs = when {
                        mode == "search" && query.isNotBlank() -> src.fetchSearchManga(page, query, FilterList())
                        mode == "latest" -> src.fetchLatestUpdates(page)
                        else -> src.fetchPopularManga(page)
                    }
                    val res = obs.toBlocking().first()
                    val items = res.mangas.mapIndexed { i, m ->
                        ExplorerItemData("mg_${i}_${m.url}", m.title, src.name, m.url, m.thumbnail_url, "Manga")
                    }
                    Result.success(NativeExploreResult(items.distinctBy { it.id }, "Loaded ${items.size} item(s) via Mihon host (${src.name})"))
                }
                else -> Result.failure(
                    IllegalStateException("Loaded '${src::class.java.name}' (super: ${src::class.java.superclass?.name}) — unsupported base class.")
                )
            }
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(
                    "APK host (${t::class.simpleName}): ${t.message} — tap In-App WebView above to browse & play detected streams directly."
                )
            )
        }
    }

    suspend fun loadDetail(ext: ExtensionItem, itemUrl: String): Result<MediaDetailData> {
        return try {
            val src = loadSourceInstance(ext).getOrElse { return Result.failure(it) }
            when (src) {
                is RealAnimeHttpSource -> {
                    val anime = RealSAnime.create().apply { url = itemUrl }
                    val details = runCatching { src.getAnimeDetails(anime) }.getOrNull()
                    val eps = src.getEpisodeList(anime)
                    Result.success(
                        MediaDetailData(
                            title = details?.title?.ifBlank { src.name } ?: src.name,
                            summary = details?.description.orEmpty(),
                            author = details?.author.orEmpty(),
                            posterUrl = details?.thumbnail_url,
                            genres = details?.getGenres().orEmpty(),
                            units = eps.mapIndexed { i, e ->
                                MediaDetailUnit("ep_${i}_${e.url}", e.name.ifBlank { "Episode ${i + 1}" }, e.url, e.episode_number)
                            }
                        )
                    )
                }
                is RealHttpSource -> {
                    val manga = RealSManga.create().apply { url = itemUrl }
                    val details = runCatching { src.getMangaDetails(manga) }.getOrNull()
                    val chs = src.getChapterList(manga)
                    Result.success(
                        MediaDetailData(
                            title = details?.title?.ifBlank { src.name } ?: src.name,
                            summary = details?.description.orEmpty(),
                            author = details?.author.orEmpty(),
                            posterUrl = details?.thumbnail_url,
                            genres = details?.getGenres().orEmpty(),
                            units = chs.mapIndexed { i, c ->
                                MediaDetailUnit("ch_${i}_${c.url}", c.name.ifBlank { "Chapter ${i + 1}" }, c.url, c.chapter_number)
                            }
                        )
                    )
                }
                is AnimeHttpSource -> {
                    val eps = src.fetchEpisodesSync(SAnime(url = itemUrl))
                    Result.success(
                        MediaDetailData(
                            title = src.name,
                            units = eps.mapIndexed { i, e -> MediaDetailUnit("ep_${i}_${e.url}", e.name.ifBlank { "Episode ${i + 1}" }, e.url, e.episode_number) }
                        )
                    )
                }
                is HttpSource -> {
                    val chs = src.fetchChapterListSync(SManga(url = itemUrl))
                    Result.success(
                        MediaDetailData(
                            title = src.name,
                            units = chs.mapIndexed { i, c -> MediaDetailUnit("ch_${i}_${c.url}", c.name.ifBlank { "Chapter ${i + 1}" }, c.url, c.chapter_number) }
                        )
                    )
                }
                else -> Result.failure(IllegalStateException("Unsupported source type"))
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("APK detail error (${t::class.simpleName}): ${t.message}"))
        }
    }

    suspend fun loadStreams(ext: ExtensionItem, unitUrl: String): Result<List<PlayableStream>> {
        return try {
            val src = loadSourceInstance(ext).getOrElse { return Result.failure(it) }
            when (src) {
                is RealAnimeHttpSource -> {
                    val ep = RealSEpisode.create().apply { url = unitUrl }
                    val vids = src.getVideoList(ep)
                    Result.success(
                        vids.map { v ->
                            val hdrs = buildMap {
                                v.headers?.names()?.forEach { n -> v.headers?.get(n)?.let { put(n, it) } }
                            }
                            val u = v.videoUrl ?: v.url
                            PlayableStream(v.quality.ifBlank { "Stream" }, u, v.quality, u.contains(".m3u8", true), hdrs)
                        }
                    )
                }
                is AnimeHttpSource -> {
                    val vids = src.fetchVideosSync(SEpisode(url = unitUrl))
                    Result.success(
                        vids.map { v ->
                            val hdrs = buildMap {
                                v.headers?.names()?.forEach { n -> v.headers.get(n)?.let { put(n, it) } }
                            }
                            val u = v.videoUrl ?: v.url
                            PlayableStream(v.quality.ifBlank { "Stream" }, u, v.quality, u.contains(".m3u8", true), hdrs)
                        }
                    )
                }
                else -> Result.success(emptyList())
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("APK video error (${t::class.simpleName}): ${t.message}"))
        }
    }

    suspend fun loadMangaPages(ext: ExtensionItem, chapterUrl: String): Result<List<String>> {
        return try {
            val src = loadSourceInstance(ext).getOrElse { return Result.failure(it) }
            when (src) {
                is RealHttpSource -> {
                    val pages = src.getPageList(RealSChapter.create().apply { url = chapterUrl })
                    Result.success(pages.mapNotNull { p ->
                        p.imageUrl?.takeIf { it.startsWith("http") }
                            ?: runCatching { src.getImageUrl(p) }.getOrNull()?.takeIf { it.startsWith("http") }
                            ?: p.url.takeIf { it.startsWith("http") }
                    })
                }
                is HttpSource -> {
                    val pages = src.fetchPageListSync(SChapter(url = chapterUrl))
                    Result.success(pages.mapNotNull { it.imageUrl ?: it.url.takeIf { s -> s.startsWith("http") } })
                }
                else -> Result.success(emptyList())
            }
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("APK page error (${t::class.simpleName}): ${t.message}"))
        }
    }
}
