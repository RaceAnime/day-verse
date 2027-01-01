package com.raceanime.dayverse.android.host

import android.content.Context
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.DubStatus
import com.lagradost.cloudstream3.ExtractorLink
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.Plugin
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.ui.ExplorerItemData
import com.raceanime.dayverse.ui.MediaDetailData
import com.raceanime.dayverse.ui.MediaDetailUnit
import com.raceanime.dayverse.ui.NativeExploreResult
import com.raceanime.dayverse.ui.PlayableStream
import dalvik.system.DexClassLoader
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.zip.ZipFile

/**
 * Sandboxed Android `DexClassLoader` host for CloudStream / SkyStream `.cs3` plugins.
 *
 * Key fixes over v2.1.0:
 *  - Copies `.cs3` to a read-only `.jar` (Android 14+ safe AND avoids ART extension rejection)
 *  - Verifies ZIP contains `classes.dex` and reports actual entries if missing
 *  - Supports `plugins.BasePlugin`, `plugins.Plugin`, legacy `Plugin`, and direct `MainAPI`
 *  - Invokes `load(context)` (which delegates to zero-arg `load()` by default)
 *  - Handles `AnimeLoadResponse` (Sub/Dub episode maps) in addition to `TvSeriesLoadResponse` & `MovieLoadResponse`
 *  - Surfaces clear diagnostic chain when a class fails verification/linking
 */
class CloudStreamHostLoader(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = mutableMapOf<String, MainAPI>()

    @Synchronized
    private fun loadMainApi(ext: ExtensionItem): Result<MainAPI> = runCatching {
        cache[ext.id]?.let { return Result.success(it) }
        val rawPath = ext.localPath ?: error("Package not downloaded locally yet")
        val src = File(rawPath)
        if (!src.exists() || src.length() <= 0L) error("Missing .cs3 file at $rawPath")

        val hostDir = File(context.filesDir, "cs3_host").apply { mkdirs() }
        // Copy with .jar extension so every Android ART / DexPathList version parses the DEX zip reliably
        val safeJar = File(hostDir, "${ext.id.replace(Regex("[^A-Za-z0-9._-]"), "_")}.jar")
        if (!safeJar.exists() || safeJar.length() != src.length()) {
            if (safeJar.exists()) safeJar.setWritable(true)
            src.copyTo(safeJar, overwrite = true)
        }
        safeJar.setReadOnly()

        val zipEntries: List<String>
        val pluginClassName: String
        ZipFile(safeJar).use { zf ->
            zipEntries = zf.entries().toList().map { it.name }
            val hasDex = zipEntries.any { it.endsWith(".dex", ignoreCase = true) }
            if (!hasDex) {
                error("Invalid .cs3 archive: no classes.dex found (entries: ${zipEntries.take(8).joinToString()})")
            }
            val mf = zf.getEntry("manifest.json")
                ?: error("Invalid .cs3: missing manifest.json (entries: ${zipEntries.take(8).joinToString()})")
            val txt = zf.getInputStream(mf).bufferedReader().use { it.readText() }
            val obj = json.parseToJsonElement(txt).jsonObject
            pluginClassName = obj["pluginClassName"]?.jsonPrimitive?.contentOrNull?.trim()
                ?: error(".cs3 manifest.json missing 'pluginClassName'")
        }

        val optDir = File(context.codeCacheDir, "cs3_opt").apply { mkdirs() }
        val loader = DexClassLoader(
            safeJar.absolutePath,
            optDir.absolutePath,
            context.applicationInfo?.nativeLibraryDir,
            CloudStreamHostLoader::class.java.classLoader
        )

        val cls = try {
            loader.loadClass(pluginClassName)
        } catch (t: Throwable) {
            val cause = t.cause?.let { " | cause: ${it::class.simpleName}: ${it.message}" }.orEmpty()
            error(
                "Could not load '$pluginClassName' from ${safeJar.name} " +
                    "(dex: ${zipEntries.filter { it.endsWith(".dex") }.joinToString()}): " +
                    "${t::class.simpleName}: ${t.message}$cause"
            )
        }

        val instance = cls.getDeclaredConstructor().newInstance()
        val api: MainAPI = when (instance) {
            is BasePlugin -> {
                instance.load(context)
                if (instance.registeredApis.isEmpty()) {
                    // Fallback: some plugins override zero-arg load() only after custom hooks
                    runCatching { instance.load() }
                }
                instance.registeredApis.firstOrNull()
                    ?: error("Plugin '$pluginClassName' loaded cleanly but registered 0 MainAPI providers")
            }
            is Plugin -> {
                instance.load(context)
                if (instance.registeredApis.isEmpty()) {
                    runCatching { instance.load() }
                }
                instance.registeredApis.firstOrNull()
                    ?: error("Plugin '$pluginClassName' loaded cleanly but registered 0 MainAPI providers")
            }
            is MainAPI -> instance
            else -> error("Unsupported .cs3 entry class: ${cls.name} (super: ${cls.superclass?.name})")
        }
        cache[ext.id] = api
        api
    }

    suspend fun explore(ext: ExtensionItem, mode: String, query: String, page: Int): Result<NativeExploreResult> {
        return try {
            val api = loadMainApi(ext).getOrElse { return Result.failure(it) }
            val items: List<ExplorerItemData> = if (mode == "search" && query.isNotBlank()) {
                api.search(query).orEmpty().mapIndexed { i, r ->
                    ExplorerItemData(
                        id = "cs_${i}_${r.url}",
                        title = r.name,
                        subtitle = r.year?.toString() ?: r.type?.name.orEmpty(),
                        url = r.url,
                        posterUrl = r.posterUrl,
                        mediaTypeHint = r.type?.name.orEmpty()
                    )
                }
            } else {
                val mp = api.mainPage.firstOrNull()
                if (mp != null) {
                    val req = MainPageRequest(mp.name, mp.data, mp.horizontalImages)
                    val resp = api.getMainPage(page, req)
                    resp?.items?.flatMap { list ->
                        list.list.mapIndexed { i, r ->
                            ExplorerItemData(
                                id = "cs_${list.name}_${i}_${r.url}",
                                title = r.name,
                                subtitle = list.name,
                                url = r.url,
                                posterUrl = r.posterUrl,
                                mediaTypeHint = r.type?.name.orEmpty()
                            )
                        }
                    }.orEmpty()
                } else {
                    emptyList()
                }
            }
            val note = if (items.isEmpty()) {
                "Executed ${api.name} (${api.mainUrl}) cleanly, returned 0 items."
            } else {
                "Loaded ${items.size} item(s) via CloudStream .cs3 host (${api.name})"
            }
            Result.success(NativeExploreResult(items.distinctBy { it.id }, note))
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("CloudStream .cs3 host (${t::class.simpleName}): ${t.message}"))
        }
    }

    suspend fun loadDetail(ext: ExtensionItem, itemUrl: String): Result<MediaDetailData> {
        return try {
            val api = loadMainApi(ext).getOrElse { return Result.failure(it) }
            val res = api.load(itemUrl)
                ?: return Result.failure(IllegalStateException("${api.name}.load() returned null for $itemUrl"))
            val detail = when (res) {
                is AnimeLoadResponse -> {
                    val allEps = buildList {
                        res.episodes[DubStatus.Subbed]?.forEach { ep -> add("SUB" to ep) }
                        res.episodes[DubStatus.Dubbed]?.forEach { ep -> add("DUB" to ep) }
                        res.episodes[DubStatus.None]?.forEach { ep -> add("" to ep) }
                    }
                    MediaDetailData(
                        title = res.name,
                        summary = res.plot.orEmpty(),
                        posterUrl = res.posterUrl,
                        status = res.showStatus?.name.orEmpty(),
                        genres = res.tags.orEmpty(),
                        rating = res.rating?.let { it / 1000f }?.takeIf { it > 0f },
                        units = allEps.mapIndexed { i, (label, ep) ->
                            val prefix = if (label.isNotBlank()) "[$label] " else ""
                            MediaDetailUnit(
                                id = "ep_${label}_${i}_${ep.data}",
                                title = "$prefix${ep.name ?: "Episode ${ep.episode ?: (i + 1)}"}",
                                url = ep.data,
                                number = (ep.episode ?: (i + 1)).toFloat()
                            )
                        }
                    )
                }
                is TvSeriesLoadResponse -> MediaDetailData(
                    title = res.name,
                    summary = res.plot.orEmpty(),
                    posterUrl = res.posterUrl,
                    status = res.showStatus?.name.orEmpty(),
                    genres = res.tags.orEmpty(),
                    rating = res.rating?.let { it / 1000f }?.takeIf { it > 0f },
                    units = res.episodes.mapIndexed { i, ep ->
                        MediaDetailUnit(
                            id = "ep_${i}_${ep.data}",
                            title = ep.name ?: "Episode ${ep.episode ?: (i + 1)}",
                            url = ep.data,
                            number = (ep.episode ?: (i + 1)).toFloat()
                        )
                    }
                )
                is MovieLoadResponse -> MediaDetailData(
                    title = res.name,
                    summary = res.plot.orEmpty(),
                    posterUrl = res.posterUrl,
                    genres = res.tags.orEmpty(),
                    rating = res.rating?.let { it / 1000f }?.takeIf { it > 0f },
                    units = listOf(MediaDetailUnit("mov_${res.dataUrl}", "Play Movie", res.dataUrl, 1f))
                )
                else -> MediaDetailData(title = res.name, summary = res.plot.orEmpty(), posterUrl = res.posterUrl)
            }
            Result.success(detail)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("CloudStream load() (${t::class.simpleName}): ${t.message}"))
        }
    }

    suspend fun loadStreams(ext: ExtensionItem, unitUrl: String): Result<List<PlayableStream>> {
        return try {
            val api = loadMainApi(ext).getOrElse { return Result.failure(it) }
            val links = mutableListOf<ExtractorLink>()
            api.loadLinks(
                data = unitUrl,
                isCasting = false,
                subtitleCallback = {},
                callback = { links.add(it) }
            )
            val streams = links.map { l ->
                val hdrs = buildMap {
                    if (l.referer.isNotBlank()) put("Referer", l.referer)
                    putAll(l.headers)
                }
                PlayableStream(
                    name = "${l.source} · ${l.name}",
                    url = l.url,
                    quality = if (l.quality > 0) "${l.quality}p" else "Auto",
                    isHls = l.isM3u8 || l.url.contains(".m3u8", ignoreCase = true),
                    headers = hdrs
                )
            }
            Result.success(streams)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("CloudStream loadLinks() (${t::class.simpleName}): ${t.message}"))
        }
    }
}
