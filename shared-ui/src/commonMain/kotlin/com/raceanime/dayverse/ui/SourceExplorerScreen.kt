package com.raceanime.dayverse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.OpenInBrowser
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.extensions.EmbeddedJsRuntime
import com.raceanime.dayverse.extensions.ExtensionInstaller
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

private data class ExplorerEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String = ""
)

/**
 * In-app Source Explorer opened whenever the user taps any source in Browse Sources.
 * NEVER launches an external browser intent automatically; the user must explicitly tap
 * "Open in WebView / Browser" in the top bar.
 */
@Composable
fun SourceExplorerScreen(
    source: ExtensionItem,
    http: HttpGateway,
    jsRuntime: EmbeddedJsRuntime,
    onBack: () -> Unit,
    onOpenExternal: ((String) -> Unit)?
) {
    val t = LocalDayVerseTokens.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(ExplorerTab.POPULAR) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("all") }
    var loading by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<ExplorerEntry>>(emptyList()) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

    fun loadFromAdapter(tab: ExplorerTab, query: String) {
        scope.launch {
            loading = true
            errorText = null
            statusText = null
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
                                ExplorerEntry(id = id, title = title, subtitle = "$cType ${if (year.isNotBlank()) "· $year" else ""}")
                            }
                            list to "Loaded ${list.size} item(s) from Stremio catalog '$cId'"
                        }

                        EngineKind.LNREADER -> {
                            val localFile = source.localPath?.let { File(it) }
                            if (localFile == null || !localFile.exists()) {
                                error("Plugin JS file is not downloaded locally yet. Install it from Extensions → Available.")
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
                                ExplorerEntry(id = "ln_${i}_$name", title = name, subtitle = path.ifBlank { source.baseUrl }, url = path)
                            }.orEmpty()
                            list to "Executed LNReader JS (${if (tab == ExplorerTab.SEARCH) "searchNovels" else "popularNovels"}) -> ${list.size} item(s)"
                        }

                        EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM, EngineKind.MIHON, EngineKind.ANIYOMI -> {
                            val sizeLabel = if (source.downloadedBytes > 0) ExtensionInstaller.formatBytes(source.downloadedBytes) else "unknown size"
                            val pkgPath = source.localPath ?: "(not downloaded)"
                            val extLabel = if (source.engine in setOf(EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM)) ".cs3" else ".apk"
                            emptyList<ExplorerEntry>() to
                                "Package saved locally ($sizeLabel) at $pkgPath.\n" +
                                "Native $extLabel bytecode execution host is not yet embedded in Day Verse v1.1 — package metadata & file download are real and ready."
                        }

                        EngineKind.WEBSITE -> {
                            emptyList<ExplorerEntry>() to
                                "Direct Website Source: ${source.baseUrl}\nTap the browser icon above only if you explicitly want to open this URL externally."
                        }

                        else -> {
                            emptyList<ExplorerEntry>() to "Adapter '${source.engine.displayName}' is marked Parser Pending."
                        }
                    }
                }
            }
            loading = false
            res.onSuccess { (list, note) ->
                entries = list.distinctBy { it.id }
                statusText = note
            }.onFailure { err ->
                entries = emptyList()
                errorText = err.message ?: err::class.simpleName ?: "Explorer error"
            }
        }
    }

    LaunchedEffect(source.id, activeTab) {
        if (activeTab != ExplorerTab.SEARCH && activeTab != ExplorerTab.FILTER) {
            loadFromAdapter(activeTab, searchQuery)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header bar
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(source.name, fontWeight = FontWeight.Black, fontSize = 18.sp, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${source.engine.displayName} · v${source.version} · ${source.lang.uppercase()}", fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { loadFromAdapter(activeTab, searchQuery) }) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = t.accent)
            }
            if (source.baseUrl.startsWith("http") && onOpenExternal != null) {
                IconButton(onClick = { onOpenExternal(source.baseUrl) }) {
                    Icon(Icons.Rounded.OpenInBrowser, "Open in WebView / Browser", tint = t.textMuted)
                }
            }
        }

        // Tabs: Popular / Latest / Search / Filter
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            ExplorerTab.entries.forEach { et ->
                GlassPill(et.label, activeTab == et) { activeTab = et }
            }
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
                Button(onClick = { loadFromAdapter(ExplorerTab.SEARCH, searchQuery) }) {
                    Text("Go")
                }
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

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(12.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = t.accent)
                Text("Querying ${source.name} adapter…", fontSize = 12.sp, color = t.textMuted)
            }
        }

        errorText?.let { err ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Adapter error: $err", fontSize = 12.sp, color = t.danger)
            }
        }

        statusText?.let { note ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(note, fontSize = 12.sp, color = t.textMuted)
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(entries, key = { it.id }) { item ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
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

        Spacer(Modifier.height(4.dp))
    }
}
