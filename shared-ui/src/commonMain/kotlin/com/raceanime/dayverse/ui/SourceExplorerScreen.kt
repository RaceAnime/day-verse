package com.raceanime.dayverse.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FilterList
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.extensions.EmbeddedJsRuntime
import com.raceanime.dayverse.ui.components.GlassCard
import com.raceanime.dayverse.ui.components.GlassPill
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
import java.io.File

private enum class ExplorerTab(val label: String) {
    POPULAR("Popular"),
    LATEST("Latest"),
    SEARCH("Search"),
    FILTER("Filter")
}

/**
 * Full end-to-end In-App Source Explorer:
 *  - Stremio Addons: Catalog -> Meta/Episodes -> Streams -> ExoPlayer
 *  - LNReader JS: popularNovels/searchNovels -> parseNovel -> parseChapter -> Novel Reader
 *  - CloudStream/SkyStream `.cs3`: DexClassLoader host -> Detail/Episodes -> loadLinks -> ExoPlayer
 *  - Aniyomi/Mihon `.apk`: DexClassLoader host -> Detail/Episodes/Chapters -> Videos/Pages
 *  - Fallback for any unshimmed site: 1-tap In-App WebView (with ExoPlayer .m3u8/.mp4 stream sniffer!)
 */
@Composable
fun SourceExplorerScreen(
    source: ExtensionItem,
    http: HttpGateway,
    jsRuntime: EmbeddedJsRuntime,
    sourceBridge: PlatformSourceBridge,
    onBack: () -> Unit,
    onOpenInAppWebView: ((url: String, title: String) -> Unit)? = null,
    onPlayVideo: ((url: String, title: String, headers: Map<String, String>) -> Unit)? = null,
    onOpenNovelContent: ((title: String, chapterTitle: String, content: String) -> Unit)? = null,
    onOpenExternal: ((String) -> Unit)? = null
) {
    val t = LocalDayVerseTokens.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(ExplorerTab.POPULAR) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("all") }
    var loading by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<ExplorerItemData>>(emptyList()) }
    var selectedItem by remember { mutableStateOf<ExplorerItemData?>(null) }
    var detailData by remember { mutableStateOf<MediaDetailData?>(null) }
    var streamOptions by remember { mutableStateOf<List<PlayableStream>>(emptyList()) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

    fun loadFromAdapter(tab: ExplorerTab, query: String) {
        scope.launch {
            loading = true
            errorText = null
            statusText = null
            selectedItem = null
            detailData = null
            streamOptions = emptyList()

            val res = withContext(Dispatchers.IO) {
                runCatching {
                    when (source.engine) {
                        EngineKind.STREMIO -> {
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
                            val extra = if (tab == ExplorerTab.SEARCH && query.isNotBlank()) {
                                "/search=${java.net.URLEncoder.encode(query, "UTF-8")}"
                            } else ""
                            val catUrl = "$base/catalog/$cType/$cId$extra.json"
                            val catResp = http.getText(catUrl)
                            if (!catResp.ok) error(catResp.error ?: "HTTP ${catResp.status} fetching $catUrl")
                            val metas = ((json.parseToJsonElement(catResp.body) as? JsonObject)?.get("metas") as? JsonArray).orEmpty()
                            val list = metas.mapIndexedNotNull { i, el ->
                                val m = el as? JsonObject ?: return@mapIndexedNotNull null
                                val title = m["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                val id = m["id"]?.jsonPrimitive?.contentOrNull ?: "item_$i"
                                val year = m["releaseInfo"]?.jsonPrimitive?.contentOrNull ?: ""
                                ExplorerItemData(id = id, title = title, subtitle = "$cType ${if (year.isNotBlank()) "· $year" else ""}", url = "$cType|$id", posterUrl = m["poster"]?.jsonPrimitive?.contentOrNull, mediaTypeHint = cType)
                            }
                            NativeExploreResult(list, "Loaded ${list.size} item(s) from Stremio catalog '$cId'")
                        }

                        EngineKind.LNREADER -> {
                            val localFile = source.localPath?.let { File(it) }
                            if (localFile == null || !localFile.exists()) {
                                error("Plugin JS file not downloaded locally yet. Install from Extensions → Available.")
                            }
                            val jsCode = localFile.readText(Charsets.UTF_8)
                            val runRes = if (tab == ExplorerTab.SEARCH && query.isNotBlank()) {
                                jsRuntime.invokePluginMethod(jsCode, "searchNovels", listOf(query, "1"))
                            } else {
                                jsRuntime.invokePluginMethod(jsCode, "popularNovels", listOf("1"))
                            }
                            if (!runRes.ok) error("Rhino JS error: ${runRes.error}")
                            val arr = runCatching { json.parseToJsonElement(runRes.value) as? JsonArray }.getOrNull()
                            val list = arr?.mapIndexedNotNull { i, el ->
                                val o = el as? JsonObject ?: return@mapIndexedNotNull null
                                val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                val path = o["path"]?.jsonPrimitive?.contentOrNull ?: o["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                                ExplorerItemData(id = "ln_${i}_$name", title = name, subtitle = path.ifBlank { source.baseUrl }, url = path, posterUrl = o["cover"]?.jsonPrimitive?.contentOrNull)
                            }.orEmpty()
                            NativeExploreResult(list, "LNReader JS (${if (tab == ExplorerTab.SEARCH) "searchNovels" else "popularNovels"}) -> ${list.size} novel(s)")
                        }

                        EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM, EngineKind.MIHON, EngineKind.ANIYOMI -> {
                            val mode = when (tab) {
                                ExplorerTab.SEARCH -> "search"
                                ExplorerTab.LATEST -> "latest"
                                else -> "popular"
                            }
                            sourceBridge.exploreNative(source, mode, query, 1).getOrThrow()
                        }

                        EngineKind.WEBSITE -> {
                            NativeExploreResult(
                                emptyList(),
                                "Website source ready. Tap 'Open in In-App WebView' below to browse & play detected streams inside Day Verse."
                            )
                        }

                        else -> {
                            val localNote = source.localPath?.let { "Saved locally at $it." } ?: "Metadata loaded."
                            NativeExploreResult(
                                emptyList(),
                                "$localNote In-app bytecode adapter for ${source.engine.displayName} is not embedded yet — tap 'Open in In-App WebView' above to browse & play detected streams directly in Day Verse."
                            )
                        }
                    }
                }
            }
            loading = false
            res.onSuccess { out ->
                entries = out.items.distinctBy { it.id }
                statusText = out.note
            }.onFailure { err ->
                entries = emptyList()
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
                    when (source.engine) {
                        EngineKind.STREMIO -> {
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
                                    val title = v["title"]?.jsonPrimitive?.contentOrNull ?: v["name"]?.jsonPrimitive?.contentOrNull ?: "Episode ${i + 1}"
                                    MediaDetailUnit("st_$vid", title, "$cType|$vid", (i + 1).toFloat())
                                }
                            } else {
                                listOf(MediaDetailUnit("st_main", "Play $cType", "$cType|$id", 1f))
                            }
                            MediaDetailData(
                                title = meta?.get("name")?.jsonPrimitive?.contentOrNull ?: item.title,
                                summary = meta?.get("description")?.jsonPrimitive?.contentOrNull.orEmpty(),
                                units = units
                            )
                        }

                        EngineKind.LNREADER -> {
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
        scope.launch {
            loading = true
            errorText = null
            streamOptions = emptyList()

            val res = withContext(Dispatchers.IO) {
                runCatching {
                    when (source.engine) {
                        EngineKind.LNREADER -> {
                            val jsCode = File(source.localPath ?: error("Plugin JS missing")).readText(Charsets.UTF_8)
                            val runRes = jsRuntime.invokePluginMethod(jsCode, "parseChapter", listOf(unit.url))
                            if (!runRes.ok) error("parseChapter error: ${runRes.error}")
                            val clean = jsRuntime.htmlToReadableText(runRes.value)
                            "READER" to clean
                        }

                        EngineKind.STREMIO -> {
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
                if (kind == "READER") {
                    onOpenNovelContent?.invoke(selectedItem?.title ?: source.name, unit.title, payload)
                } else {
                    statusText = payload
                    if (streamOptions.size == 1 && onPlayVideo != null) {
                        val s = streamOptions.first()
                        onPlayVideo(s.url, "${selectedItem?.title ?: source.name} · ${unit.title}", s.headers)
                    }
                }
            }.onFailure { err -> errorText = err.message ?: "Failed to load media" }
        }
    }

    LaunchedEffect(source.id, activeTab) {
        if (activeTab != ExplorerTab.SEARCH && activeTab != ExplorerTab.FILTER) {
            loadFromAdapter(activeTab, searchQuery)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)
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
                Text(selectedItem?.title ?: source.name, fontWeight = FontWeight.Black, fontSize = 18.sp, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${source.engine.displayName} · v${source.version} · ${source.lang.uppercase()}", fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (source.baseUrl.startsWith("http") && onOpenInAppWebView != null) {
                IconButton(onClick = { onOpenInAppWebView(selectedItem?.url?.takeIf { it.startsWith("http") } ?: source.baseUrl, source.name) }) {
                    Icon(Icons.Rounded.Public, "In-App WebView", tint = t.accent)
                }
            }
            IconButton(onClick = { loadFromAdapter(activeTab, searchQuery) }) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = t.accent)
            }
            if (source.baseUrl.startsWith("http") && onOpenExternal != null) {
                IconButton(onClick = { onOpenExternal(source.baseUrl) }) {
                    Icon(Icons.Rounded.OpenInBrowser, "Open External", tint = t.textMuted)
                }
            }
        }

        // Quick 1-tap In-App WebView launch whenever source has a real baseUrl
        if (source.baseUrl.startsWith("http") && onOpenInAppWebView != null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenInAppWebView(source.baseUrl, source.name) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Public, null, tint = t.accent, modifier = Modifier.size(18.dp))
                    Text("Open in In-App WebView (with ExoPlayer stream detector)", fontSize = 12.sp, color = t.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { loadFromAdapter(ExplorerTab.SEARCH, searchQuery) }) { Text("Go") }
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
                                    loadFromAdapter(ExplorerTab.POPULAR, searchQuery)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = t.accent)
                Text("Executing ${source.name}…", fontSize = 12.sp, color = t.textMuted)
            }
        }

        errorText?.let { err ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(err, fontSize = 12.sp, color = t.danger)
            }
        }

        statusText?.let { note ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(note, fontSize = 12.sp, color = t.textMuted)
            }
        }

        if (streamOptions.isNotEmpty()) {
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
                        }
                    }
                }
            }
        } else if (detailData != null) {
            val d = detailData!!
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                if (d.summary.isNotBlank()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(d.summary, fontSize = 12.sp, color = t.textMuted)
                        }
                    }
                }
                items(d.units.distinctBy { it.id }, key = { it.id }) { u ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { openUnit(u) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(u.title, fontWeight = FontWeight.Medium, color = t.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Rounded.PlayArrow, null, tint = t.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(entries, key = { it.id }) { item ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { openItemDetail(item) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (item.subtitle.isNotBlank()) {
                                    Text(item.subtitle, fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            SupportBadge(source.engine.mediaType.label, t.accent)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}
