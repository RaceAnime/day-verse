package com.raceanime.dayverse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.model.DownloadTask
import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.model.HistoryEntry
import com.raceanime.dayverse.core.model.MediaItem
import com.raceanime.dayverse.core.model.MediaType
import com.raceanime.dayverse.core.model.ScraperRule
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.extensions.EmbeddedJsRuntime
import com.raceanime.dayverse.ui.components.DvAsyncImage
import com.raceanime.dayverse.ui.components.GlassCard
import com.raceanime.dayverse.ui.components.GlassPill
import com.raceanime.dayverse.ui.components.PosterCard
import com.raceanime.dayverse.ui.components.RatingBadge
import com.raceanime.dayverse.ui.components.SupportBadge
import com.raceanime.dayverse.ui.theme.LocalDayVerseTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import java.io.File
import java.net.URI

private enum class ExplorerTab(val label: String) {
    POPULAR("Popular"),
    LATEST("Latest"),
    SEARCH("Search"),
    FILTER("Filter")
}

/**
 * Full end-to-end In-App Source Explorer with:
 *  - Poster Grid / List toggle with real async image loading
 *  - Save / Favorite to Library (heart icon)
 *  - History recording when playing streams or reading chapters
 *  - Download queueing
 *  - Stremio Addons, LNReader JS, CloudStream/SkyStream .cs3, Aniyomi/Mihon .apk, Universal Scrapers, Websites
 *  - Real Manga Page Reader launch (for Mihon/Manga sources) & Novel Reader launch
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceExplorerScreen(
    source: ExtensionItem,
    scraperRule: ScraperRule? = null,
    http: HttpGateway,
    jsRuntime: EmbeddedJsRuntime,
    sourceBridge: PlatformSourceBridge,
    isInLibrary: (String) -> Boolean = { false },
    onToggleLibrary: (MediaItem) -> Unit = {},
    onRecordHistory: (HistoryEntry) -> Unit = {},
    onQueueDownload: (DownloadTask) -> Unit = {},
    onBack: () -> Unit,
    onOpenInAppWebView: ((url: String, title: String) -> Unit)? = null,
    onPlayVideo: ((url: String, title: String, headers: Map<String, String>) -> Unit)? = null,
    onOpenNovelContent: ((title: String, chapterTitle: String, content: String) -> Unit)? = null,
    onOpenMangaPages: ((mangaTitle: String, chapterTitle: String, pages: List<String>) -> Unit)? = null,
    onOpenExternal: ((String) -> Unit)? = null
) {
    val t = LocalDayVerseTokens.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(ExplorerTab.POPULAR) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("all") }
    var gridView by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<ExplorerItemData>>(emptyList()) }
    var selectedItem by remember { mutableStateOf<ExplorerItemData?>(null) }
    var detailData by remember { mutableStateOf<MediaDetailData?>(null) }
    var streamOptions by remember { mutableStateOf<List<PlayableStream>>(emptyList()) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

    fun resolveAbs(base: String, rel: String): String =
        if (rel.startsWith("http://", true) || rel.startsWith("https://", true)) rel
        else runCatching { URI(base).resolve(rel).toString() }.getOrDefault(rel)

    fun loadFromAdapter(tab: ExplorerTab, query: String, targetPage: Int = 1, append: Boolean = false) {
        scope.launch {
            loading = true
            errorText = null
            statusText = null
            if (!append) {
                selectedItem = null
                detailData = null
                streamOptions = emptyList()
            }

            val res = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        scraperRule != null -> {
                            val r = http.getText(scraperRule.baseUrl)
                            if (!r.ok) error(r.error ?: "HTTP ${r.status}")
                            val doc = Jsoup.parse(r.body, scraperRule.baseUrl)
                            val nodes = doc.select(scraperRule.itemSelector)
                            val list = nodes.mapIndexedNotNull { i, el ->
                                val title = el.selectFirst(scraperRule.titleSelector)?.text()?.trim().orEmpty()
                                val href = el.selectFirst(scraperRule.linkSelector)?.attr("href").orEmpty()
                                if (title.isBlank() || href.isBlank()) return@mapIndexedNotNull null
                                val cover = scraperRule.coverSelector.takeIf { it.isNotBlank() }?.let { sel ->
                                    el.selectFirst(sel)?.let { img ->
                                        img.attr("src").ifBlank { img.attr("data-src") }
                                    }
                                }?.takeIf { it.isNotBlank() }?.let { resolveAbs(scraperRule.baseUrl, it) }
                                ExplorerItemData(
                                    id = "sc_${i}_${href}",
                                    title = title,
                                    subtitle = scraperRule.name,
                                    url = resolveAbs(scraperRule.baseUrl, href),
                                    posterUrl = cover,
                                    mediaTypeHint = scraperRule.mediaType.label
                                )
                            }.filter { query.isBlank() || it.title.contains(query, true) }
                            NativeExploreResult(list, "Scraper '${scraperRule.name}' parsed ${list.size} item(s)")
                        }

                        source.engine == EngineKind.STREMIO -> {
                            val base = source.baseUrl.trimEnd('/')
                            val manifestResp = http.getText("$base/manifest.json")
                            if (!manifestResp.ok) error(manifestResp.error ?: "HTTP ${manifestResp.status} loading manifest")
                            val obj = json.parseToJsonElement(manifestResp.body) as JsonObject
                            val catalogs = (obj["catalogs"] as? JsonArray).orEmpty()
                            if (catalogs.isEmpty()) error("Addon manifest defines 0 browsable catalogs")
                            val firstCat = catalogs.firstOrNull {
                                val co = it as? JsonObject
                                selectedTypeFilter == "all" || co?.get("type")?.jsonPrimitive?.contentOrNull.equals(selectedTypeFilter, true)
                            } as? JsonObject ?: (catalogs.first() as JsonObject)
                            val cType = firstCat["type"]?.jsonPrimitive?.contentOrNull ?: "movie"
                            val cId = firstCat["id"]?.jsonPrimitive?.contentOrNull ?: "top"
                            val skip = if (targetPage > 1) "/skip=${(targetPage - 1) * 20}" else ""
                            val extra = if (tab == ExplorerTab.SEARCH && query.isNotBlank()) {
                                "/search=${java.net.URLEncoder.encode(query, "UTF-8")}"
                            } else skip
                            val catUrl = "$base/catalog/$cType/$cId$extra.json"
                            val catResp = http.getText(catUrl)
                            if (!catResp.ok) error(catResp.error ?: "HTTP ${catResp.status} fetching $catUrl")
                            val metas = ((json.parseToJsonElement(catResp.body) as? JsonObject)?.get("metas") as? JsonArray).orEmpty()
                            val list = metas.mapIndexedNotNull { i, el ->
                                val m = el as? JsonObject ?: return@mapIndexedNotNull null
                                val title = m["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                val id = m["id"]?.jsonPrimitive?.contentOrNull ?: "item_$i"
                                val year = m["releaseInfo"]?.jsonPrimitive?.contentOrNull ?: ""
                                val rating = m["imdbRating"]?.jsonPrimitive?.contentOrNull?.toFloatOrNull()
                                ExplorerItemData(
                                    id = id,
                                    title = title,
                                    subtitle = "$cType${if (year.isNotBlank()) " · $year" else ""}",
                                    url = "$cType|$id",
                                    posterUrl = m["poster"]?.jsonPrimitive?.contentOrNull,
                                    mediaTypeHint = cType.replaceFirstChar { it.uppercase() },
                                    rating = rating,
                                    description = m["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                )
                            }
                            NativeExploreResult(list, "Loaded ${list.size} item(s) from Stremio '$cId' (page $targetPage)")
                        }

                        source.engine == EngineKind.LNREADER -> {
                            val localFile = source.localPath?.let { File(it) }
                            if (localFile == null || !localFile.exists()) {
                                error("Plugin JS file not downloaded locally yet. Install from Extensions → Available.")
                            }
                            val jsCode = localFile.readText(Charsets.UTF_8)
                            val runRes = if (tab == ExplorerTab.SEARCH && query.isNotBlank()) {
                                jsRuntime.invokePluginMethod(jsCode, "searchNovels", listOf(query, targetPage.toString()))
                            } else {
                                jsRuntime.invokePluginMethod(jsCode, "popularNovels", listOf(targetPage.toString()))
                            }
                            if (!runRes.ok) error("Rhino JS error: ${runRes.error}")
                            val arr = runCatching { json.parseToJsonElement(runRes.value) as? JsonArray }.getOrNull()
                            val list = arr?.mapIndexedNotNull { i, el ->
                                val o = el as? JsonObject ?: return@mapIndexedNotNull null
                                val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                val path = o["path"]?.jsonPrimitive?.contentOrNull ?: o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                ExplorerItemData(
                                    id = "ln_${targetPage}_${i}_$name",
                                    title = name,
                                    subtitle = path.ifBlank { source.baseUrl },
                                    url = path,
                                    posterUrl = o["cover"]?.jsonPrimitive?.contentOrNull,
                                    mediaTypeHint = "Novel"
                                )
                            }.orEmpty()
                            NativeExploreResult(list, "LNReader JS -> ${list.size} novel(s)")
                        }

                        source.engine in setOf(EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM, EngineKind.MIHON, EngineKind.ANIYOMI) -> {
                            val mode = when (tab) {
                                ExplorerTab.SEARCH -> "search"
                                ExplorerTab.LATEST -> "latest"
                                else -> "popular"
                            }
                            sourceBridge.exploreNative(source, mode, query, targetPage).getOrThrow()
                        }

                        source.engine == EngineKind.WEBSITE -> {
                            NativeExploreResult(
                                emptyList(),
                                "Website source ready. Tap 'Open in In-App WebView' above to browse & play detected streams directly in Day Verse."
                            )
                        }

                        else -> {
                            val localNote = source.localPath?.let { "Saved locally at $it." } ?: "Metadata loaded."
                            NativeExploreResult(
                                emptyList(),
                                "$localNote In-app bytecode adapter for ${source.engine.displayName} is pending — tap 'Open in In-App WebView' above to browse & stream directly."
                            )
                        }
                    }
                }
            }
            loading = false
            res.onSuccess { out ->
                entries = if (append) (entries + out.items).distinctBy { it.id } else out.items.distinctBy { it.id }
                statusText = out.note
            }.onFailure { err ->
                if (!append) entries = emptyList()
                errorText = err.message ?: err::class.simpleName ?: "Explorer error"
            }
        }
    }

    fun openItemDetail(item: ExplorerItemData) {
        scope.launch {
            selectedItem = item
            detailData = null
            streamOptions = emptyList()
            loading = true
            errorText = null

            val res = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        scraperRule != null -> {
                            val r = http.getText(item.url)
                            if (!r.ok) error(r.error ?: "HTTP ${r.status}")
                            val doc = Jsoup.parse(r.body, item.url)
                            val chSel = scraperRule.chapterSelector
                            val units = if (chSel.isNotBlank()) {
                                doc.select(chSel).mapIndexed { i, el ->
                                    val name = el.text().trim().ifBlank { "Chapter ${i + 1}" }
                                    val href = resolveAbs(item.url, el.attr("href"))
                                    MediaDetailUnit("scu_${i}_$href", name, href, (i + 1).toFloat())
                                }
                            } else listOf(MediaDetailUnit("scu_0", "Read Page", item.url, 1f))
                            MediaDetailData(title = item.title, posterUrl = item.posterUrl, units = units)
                        }

                        source.engine == EngineKind.STREMIO -> {
                            val parts = item.url.split('|', limit = 2)
                            val cType = parts.getOrNull(0) ?: "movie"
                            val id = parts.getOrNull(1) ?: item.id
                            val base = source.baseUrl.trimEnd('/')
                            val metaResp = http.getText("$base/meta/$cType/$id.json")
                            val meta = if (metaResp.ok) {
                                (json.parseToJsonElement(metaResp.body) as? JsonObject)?.get("meta") as? JsonObject
                            } else null
                            val videos = (meta?.get("videos") as? JsonArray).orEmpty()
                            val units = if (videos.isNotEmpty()) {
                                videos.mapIndexedNotNull { i, el ->
                                    val v = el as? JsonObject ?: return@mapIndexedNotNull null
                                    val vid = v["id"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                    val season = v["season"]?.jsonPrimitive?.contentOrNull
                                    val ep = v["episode"]?.jsonPrimitive?.contentOrNull
                                    val prefix = if (!season.isNullOrBlank() && !ep.isNullOrBlank()) "S${season}E${ep} · " else ""
                                    val title = prefix + (v["title"]?.jsonPrimitive?.contentOrNull ?: v["name"]?.jsonPrimitive?.contentOrNull ?: "Episode ${i + 1}")
                                    MediaDetailUnit("st_$vid", title, "$cType|$vid", (i + 1).toFloat())
                                }
                            } else {
                                listOf(MediaDetailUnit("st_main", "Play ${cType.replaceFirstChar { it.uppercase() }}", "$cType|$id", 1f))
                            }
                            MediaDetailData(
                                title = meta?.get("name")?.jsonPrimitive?.contentOrNull ?: item.title,
                                summary = meta?.get("description")?.jsonPrimitive?.contentOrNull ?: item.description,
                                posterUrl = meta?.get("poster")?.jsonPrimitive?.contentOrNull ?: item.posterUrl,
                                status = meta?.get("releaseInfo")?.jsonPrimitive?.contentOrNull.orEmpty(),
                                genres = (meta?.get("genres") as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
                                rating = meta?.get("imdbRating")?.jsonPrimitive?.contentOrNull?.toFloatOrNull() ?: item.rating,
                                units = units
                            )
                        }

                        source.engine == EngineKind.LNREADER -> {
                            val jsCode = File(source.localPath ?: error("Plugin JS missing")).readText(Charsets.UTF_8)
                            val runRes = jsRuntime.invokePluginMethod(jsCode, "parseNovel", listOf(item.url))
                            if (!runRes.ok) error("parseNovel error: ${runRes.error}")
                            val obj = json.parseToJsonElement(runRes.value) as JsonObject
                            val chs = (obj["chapters"] as? JsonArray).orEmpty()
                            MediaDetailData(
                                title = obj["name"]?.jsonPrimitive?.contentOrNull ?: item.title,
                                summary = obj["summary"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                author = obj["author"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                status = obj["status"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                posterUrl = obj["cover"]?.jsonPrimitive?.contentOrNull ?: item.posterUrl,
                                units = chs.mapIndexedNotNull { i, el ->
                                    val c = el as? JsonObject ?: return@mapIndexedNotNull null
                                    val name = c["name"]?.jsonPrimitive?.contentOrNull ?: "Chapter ${i + 1}"
                                    val path = c["path"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                    MediaDetailUnit("ch_${i}_$path", name, path, (i + 1).toFloat())
                                }
                            )
                        }

                        else -> sourceBridge.loadNativeDetail(source, item.url).getOrThrow()
                    }
                }
            }
            loading = false
            res.onSuccess { d -> detailData = d }
                .onFailure { err -> errorText = err.message ?: "Failed to load details" }
        }
    }

    fun openUnit(unit: MediaDetailUnit) {
        val curItem = selectedItem
        if (curItem != null) {
            onRecordHistory(
                HistoryEntry(
                    id = "hist_${source.id}_${curItem.id}_${System.currentTimeMillis()}",
                    mediaId = "${source.id}_${curItem.id}",
                    mediaTitle = detailData?.title ?: curItem.title,
                    mediaType = source.engine.mediaType,
                    unitTitle = unit.title,
                    sourceName = source.name,
                    sourceId = source.id,
                    mediaUrl = curItem.url,
                    unitUrl = unit.url,
                    coverUrl = detailData?.posterUrl ?: curItem.posterUrl,
                    visitedAt = System.currentTimeMillis()
                )
            )
        }
        scope.launch {
            loading = true
            errorText = null
            streamOptions = emptyList()

            val res = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        scraperRule != null -> {
                            val r = http.getText(unit.url)
                            if (!r.ok) error(r.error ?: "HTTP ${r.status}")
                            val doc = Jsoup.parse(r.body, unit.url)
                            val cSel = scraperRule.contentSelector
                            val html = if (cSel.isNotBlank()) doc.select(cSel).html() else doc.body().html()
                            "READER" to jsRuntime.htmlToReadableText(html)
                        }

                        source.engine == EngineKind.LNREADER -> {
                            val jsCode = File(source.localPath ?: error("Plugin JS missing")).readText(Charsets.UTF_8)
                            val runRes = jsRuntime.invokePluginMethod(jsCode, "parseChapter", listOf(unit.url))
                            if (!runRes.ok) error("parseChapter error: ${runRes.error}")
                            "READER" to jsRuntime.htmlToReadableText(runRes.value)
                        }

                        source.engine == EngineKind.MIHON -> {
                            val pages = sourceBridge.loadMangaPages(source, unit.url).getOrThrow()
                            if (pages.isEmpty()) error("0 manga page images returned for '${unit.title}'")
                            "MANGA" to pages.joinToString("\n")
                        }

                        source.engine == EngineKind.STREMIO -> {
                            val parts = unit.url.split('|', limit = 2)
                            val cType = parts.getOrNull(0) ?: "movie"
                            val id = parts.getOrNull(1) ?: unit.id
                            val base = source.baseUrl.trimEnd('/')
                            val sResp = http.getText("$base/stream/$cType/$id.json")
                            if (!sResp.ok) error(sResp.error ?: "HTTP ${sResp.status} loading streams")
                            val arr = ((json.parseToJsonElement(sResp.body) as? JsonObject)?.get("streams") as? JsonArray).orEmpty()
                            val streams = arr.mapNotNull { el ->
                                val o = el as? JsonObject ?: return@mapNotNull null
                                val url = o["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                                val name = o["name"]?.jsonPrimitive?.contentOrNull ?: o["title"]?.jsonPrimitive?.contentOrNull ?: "Stream"
                                PlayableStream(name, url, isHls = url.contains(".m3u8", true))
                            }
                            streamOptions = streams
                            "STREAMS" to "Found ${streams.size} playable HTTP stream(s)"
                        }

                        else -> {
                            val streams = sourceBridge.loadNativeStreams(source, unit.url).getOrThrow()
                            streamOptions = streams
                            "STREAMS" to "Found ${streams.size} stream(s) from ${source.name}"
                        }
                    }
                }
            }
            loading = false
            res.onSuccess { (kind, payload) ->
                when (kind) {
                    "READER" -> onOpenNovelContent?.invoke(selectedItem?.title ?: source.name, unit.title, payload)
                    "MANGA" -> {
                        val pgs = payload.lines().filter { it.startsWith("http") }
                        onOpenMangaPages?.invoke(selectedItem?.title ?: source.name, unit.title, pgs)
                    }
                    else -> {
                        statusText = payload
                        if (streamOptions.size == 1 && onPlayVideo != null) {
                            val s = streamOptions.first()
                            onPlayVideo(s.url, "${selectedItem?.title ?: source.name} · ${unit.title}", s.headers)
                        }
                    }
                }
            }.onFailure { err -> errorText = err.message ?: "Failed to load media" }
        }
    }

    LaunchedEffect(source.id, activeTab) {
        if (activeTab != ExplorerTab.SEARCH && activeTab != ExplorerTab.FILTER) {
            page = 1
            loadFromAdapter(activeTab, searchQuery, targetPage = 1, append = false)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Header bar
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = {
                if (selectedItem != null) {
                    selectedItem = null; detailData = null; streamOptions = emptyList()
                } else onBack()
            }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    selectedItem?.title ?: source.name,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = t.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${source.engine.displayName} · v${source.version} · ${source.lang.uppercase()}",
                    fontSize = 11.sp,
                    color = t.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selectedItem != null) {
                val cur = selectedItem!!
                val libId = "${source.id}_${cur.id}"
                val saved = isInLibrary(libId)
                IconButton(onClick = {
                    onToggleLibrary(
                        MediaItem(
                            id = libId,
                            sourceId = source.id,
                            sourceName = source.name,
                            title = detailData?.title ?: cur.title,
                            mediaType = source.engine.mediaType,
                            coverUrl = detailData?.posterUrl ?: cur.posterUrl,
                            author = detailData?.author.orEmpty(),
                            status = detailData?.status.orEmpty().ifBlank { "Ongoing" },
                            summary = detailData?.summary ?: cur.description,
                            genres = detailData?.genres.orEmpty(),
                            rating = detailData?.rating ?: cur.rating,
                            url = cur.url,
                            inLibrary = !saved,
                            totalUnits = detailData?.units?.size ?: 0,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }) {
                    Icon(
                        if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (saved) "Remove from Library" else "Add to Library",
                        tint = if (saved) t.danger else t.accent
                    )
                }
            } else {
                IconButton(onClick = { gridView = !gridView }) {
                    Icon(
                        if (gridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        "Toggle Grid",
                        tint = t.accent
                    )
                }
            }
            if (source.baseUrl.startsWith("http") && onOpenInAppWebView != null) {
                IconButton(onClick = {
                    onOpenInAppWebView(selectedItem?.url?.takeIf { it.startsWith("http") } ?: source.baseUrl, source.name)
                }) {
                    Icon(Icons.Rounded.Public, "In-App WebView", tint = t.accent)
                }
            }
            IconButton(onClick = { loadFromAdapter(activeTab, searchQuery, targetPage = 1, append = false) }) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = t.accent)
            }
            if (source.baseUrl.startsWith("http") && onOpenExternal != null) {
                IconButton(onClick = { onOpenExternal(source.baseUrl) }) {
                    Icon(Icons.Rounded.OpenInBrowser, "Open External", tint = t.textMuted)
                }
            }
        }

        // Quick 1-tap In-App WebView banner
        if (source.baseUrl.startsWith("http") && onOpenInAppWebView != null && selectedItem == null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                onClick = { onOpenInAppWebView(source.baseUrl, source.name) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Public, null, tint = t.accent, modifier = Modifier.size(18.dp))
                    Text(
                        "Open in In-App WebView (with ExoPlayer stream detector)",
                        fontSize = 12.sp,
                        color = t.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (selectedItem == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ExplorerTab.entries.forEach { et -> GlassPill(et.label, activeTab == et) { activeTab = et } }
            }

            if (activeTab == ExplorerTab.SEARCH) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search inside ${source.name}…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { page = 1; loadFromAdapter(ExplorerTab.SEARCH, searchQuery, 1, false) }) { Text("Go") }
                }
            }

            if (activeTab == ExplorerTab.FILTER) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.FilterList, null, tint = t.accent, modifier = Modifier.size(18.dp))
                            Text("Content Type Filter", fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            val types = (listOf("all") + source.tvTypes.ifEmpty { listOf("movie", "series", "anime") }).distinct()
                            types.forEach { tp ->
                                GlassPill(tp.uppercase(), selectedTypeFilter.equals(tp, true)) {
                                    selectedTypeFilter = tp
                                    loadFromAdapter(ExplorerTab.POPULAR, searchQuery, 1, false)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(6.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = t.accent)
                Text("Loading from ${source.name}…", fontSize = 12.sp, color = t.textMuted)
            }
        }

        errorText?.let { err ->
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = t.danger.copy(alpha = 0.45f)) {
                Text(err, fontSize = 12.sp, color = t.danger)
            }
        }

        statusText?.let { note ->
            if (entries.isEmpty() || streamOptions.isNotEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(note, fontSize = 12.sp, color = t.textMuted)
                }
            }
        }

        when {
            streamOptions.isNotEmpty() -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(streamOptions.distinctBy { it.url }, key = { it.url }) { s ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = {
                            onPlayVideo?.invoke(s.url, "${selectedItem?.title ?: source.name} · ${s.name}", s.headers)
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = t.accent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.name, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(s.url, fontSize = 10.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SupportBadge(if (s.isHls) "HLS" else s.quality, t.accent)
                                IconButton(
                                    onClick = {
                                        onQueueDownload(
                                            DownloadTask(
                                                id = "dl_${System.currentTimeMillis()}_${s.url.hashCode()}",
                                                mediaTitle = selectedItem?.title ?: source.name,
                                                unitTitle = s.name,
                                                mediaType = source.engine.mediaType,
                                                url = s.url,
                                                sourceId = source.id,
                                                coverUrl = selectedItem?.posterUrl,
                                                createdAt = System.currentTimeMillis()
                                            )
                                        )
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, "Queue download", tint = t.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            detailData != null -> {
                val d = detailData!!
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(t.cardHigh)
                                    ) {
                                        DvAsyncImage(url = d.posterUrl ?: selectedItem?.posterUrl, http = http, modifier = Modifier.fillMaxSize())
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(d.title, fontSize = 17.sp, fontWeight = FontWeight.Black, color = t.textPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        if (d.author.isNotBlank()) Text("By ${d.author}", fontSize = 11.sp, color = t.textMuted)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            if (d.status.isNotBlank()) SupportBadge(d.status, t.accent)
                                            d.rating?.let { RatingBadge(it) }
                                            SupportBadge("${d.units.size} item(s)", t.success)
                                        }
                                        if (d.genres.isNotEmpty()) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                d.genres.take(6).forEach { g ->
                                                    Text(
                                                        g,
                                                        fontSize = 10.sp,
                                                        color = t.textMuted,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(t.cardHigh)
                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (d.summary.isNotBlank()) {
                                    Text(d.summary, fontSize = 12.sp, color = t.textMuted, lineHeight = 17.sp)
                                }
                            }
                        }
                    }
                    items(d.units.distinctBy { it.id }, key = { it.id }) { u ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { openUnit(u) }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    u.title,
                                    fontWeight = FontWeight.Medium,
                                    color = t.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = {
                                        onQueueDownload(
                                            DownloadTask(
                                                id = "dl_${System.currentTimeMillis()}_${u.id.hashCode()}",
                                                mediaTitle = d.title,
                                                unitTitle = u.title,
                                                mediaType = source.engine.mediaType,
                                                url = u.url,
                                                sourceId = source.id,
                                                coverUrl = d.posterUrl ?: selectedItem?.posterUrl,
                                                createdAt = System.currentTimeMillis()
                                            )
                                        )
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, "Download", tint = t.textMuted, modifier = Modifier.size(16.dp))
                                }
                                Icon(Icons.Rounded.PlayArrow, null, tint = t.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            gridView && entries.isNotEmpty() -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(entries, key = { it.id }) { item ->
                        PosterCard(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            http = http,
                            badgeLabel = item.mediaTypeHint.ifBlank { source.engine.mediaType.label },
                            rating = item.rating,
                            subtitle = item.subtitle,
                            modifier = Modifier.fillMaxWidth(),
                            width = 120.dp,
                            onClick = { openItemDetail(item) }
                        )
                    }
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            GlassPill("Load More", selected = false) {
                                page += 1
                                loadFromAdapter(activeTab, searchQuery, targetPage = page, append = true)
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(entries, key = { it.id }) { item ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { openItemDetail(item) }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(44.dp)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(t.cardHigh)
                                ) {
                                    DvAsyncImage(url = item.posterUrl, http = http, modifier = Modifier.fillMaxSize())
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (item.subtitle.isNotBlank()) {
                                        Text(item.subtitle, fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                item.rating?.let { RatingBadge(it) }
                                SupportBadge(item.mediaTypeHint.ifBlank { source.engine.mediaType.label }, t.accent)
                            }
                        }
                    }
                    if (entries.isNotEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                GlassPill("Load More (Page ${page + 1})", selected = false) {
                                    page += 1
                                    loadFromAdapter(activeTab, searchQuery, targetPage = page, append = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
