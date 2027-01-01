package com.raceanime.dayverse.android.host

import android.content.Context
import com.lagradost.cloudstream3.ExtractorLink
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.Plugin
import com.lagradost.cloudstream3.TvSeriesLoadResponse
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
 * Reads `manifest.json` inside the `.cs3` ZIP archive, copies to read-only app-private storage
 * (Android 14+ safe), instantiates the `Plugin` class, invokes `load(context)`, and exposes
 * real `getMainPage()`, `search()`, `load()`, and `loadLinks()` execution.
 *
 * Any missing CloudStream API class/method (`LinkageError` / `NoClassDefFoundError`) is caught
 * and surfaced honestly so the user sees the exact missing symbol rather than a crash.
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
        val safeJar = File(hostDir, "${ext.id.replace(Regex("[^A-Za-z0-9._-]"), "_")}.cs3")
        if (!safeJar.exists() || safeJar.length() != src.length()) {
            src.copyTo(safeJar, overwrite = true)
        }
        safeJar.setReadOnly()

        val pluginClassName = ZipFile(safeJar).use { zf ->
            val mf = zf.getEntry("manifest.json") ?: error("Invalid .cs3: missing manifest.json")
            val txt = zf.getInputStream(mf).bufferedReader().use { it.readText() }
            val obj = json.parseToJsonElement(txt).jsonObject
            obj["pluginClassName"]?.jsonPrimitive?.contentOrNull
                ?: error(".cs3 manifest.json missing 'pluginClassName'")
        }

        val optDir = File(context.codeCacheDir, "cs3_opt").apply { mkdirs() }
        val loader = DexClassLoader(
            safeJar.absolutePath,
            optDir.absolutePath,
            null,
            CloudStreamHostLoader::class.java.classLoader
        )
        val cls = loader.loadClass(pluginClassName)
        val instance = cls.getDeclaredConstructor().newInstance()
        val api: MainAPI = when (instance) {
            is com.lagradost.cloudstream3.plugins.BasePlugin -> {
                instance.load(context)
                instance.registeredApis.firstOrNull()
                    ?: error("Plugin '$pluginClassName' loaded but registered 0 MainAPI providers")
            }
            is Plugin -> {
                instance.load(context)
                instance.registeredApis.firstOrNull()
                    ?: error("Plugin '$pluginClassName' loaded but registered 0 MainAPI providers")
            }
            is MainAPI -> instance
            else -> error("Unsupported .cs3 entry class: ${cls.name}")
        }
        cache[ext.id] = api
        api
    }

    suspend fun explore(ext: ExtensionItem, mode: String, query: String, page: Int): Result<NativeExploreResult> {
        return try {
            val api = loadMainApi(ext).getOrElse { return Result.failure(it) }
            val items: List<ExplorerItemData> = if (mode == "search" && query.isNotBlank()) {
                api.search(query).orEmpty().mapIndexed { i, r ->
                    ExplorerItemData("cs_${i}_${r.url}", r.name, r.year?.toString() ?: r.type?.name.orEmpty(), r.url, r.posterUrl)
                }
            } else {
                val mp = api.mainPage.firstOrNull()
                if (mp != null) {
                    val req = MainPageRequest(mp.name, mp.data, mp.horizontalImages)
                    val resp = api.getMainPage(page, req)
                    resp?.items?.flatMap { list ->
                        list.list.mapIndexed { i, r ->
                            ExplorerItemData("cs_${list.name}_${i}_${r.url}", r.name, list.name, r.url, r.posterUrl)
                        }
                    }.orEmpty()
                } else {
                    emptyList()
                }
            }
            val note = if (items.isEmpty()) "Executed ${api.name} (${api.mainUrl}) cleanly, returned 0 items." else "Loaded ${items.size} item(s) via CloudStream .cs3 host (${api.name})"
            Result.success(NativeExploreResult(items.distinctBy { it.id }, note))
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("CloudStream .cs3 host error (${t::class.simpleName}): ${t.message}"))
        }
    }

    suspend fun loadDetail(ext: ExtensionItem, itemUrl: String): Result<MediaDetailData> {
        return try {
            val api = loadMainApi(ext).getOrElse { return Result.failure(it) }
            val res = api.load(itemUrl) ?: return Result.failure(IllegalStateException("${api.name}.load() returned null for $itemUrl"))
            val detail = when (res) {
                is TvSeriesLoadResponse -> MediaDetailData(
                    title = res.name,
                    summary = res.plot.orEmpty(),
                    units = res.episodes.mapIndexed { i, ep ->
                        MediaDetailUnit("ep_${i}_${ep.data}", ep.name ?: "Episode ${ep.episode ?: (i + 1)}", ep.data, (ep.episode ?: (i + 1)).toFloat())
                    }
                )
                is MovieLoadResponse -> MediaDetailData(
                    title = res.name,
                    summary = res.plot.orEmpty(),
                    units = listOf(MediaDetailUnit("mov_${res.dataUrl}", "Play Movie", res.dataUrl, 1f))
                )
                else -> MediaDetailData(title = res.name, summary = res.plot.orEmpty())
            }
            Result.success(detail)
        } catch (t: Throwable) {
            Result.failure(IllegalStateException("CloudStream load() error (${t::class.simpleName}): ${t.message}"))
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
            Result.failure(IllegalStateException("CloudStream loadLinks() error (${t::class.simpleName}): ${t.message}"))
        }
    }
}
