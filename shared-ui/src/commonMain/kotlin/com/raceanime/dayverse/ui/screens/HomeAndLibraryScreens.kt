package com.raceanime.dayverse.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.model.DayVerseState
import com.raceanime.dayverse.core.model.DownloadStatus
import com.raceanime.dayverse.core.model.DownloadTask
import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.model.HistoryEntry
import com.raceanime.dayverse.core.model.MediaItem
import com.raceanime.dayverse.core.model.MediaType
import com.raceanime.dayverse.core.model.TrackerConfig
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.extensions.EmbeddedJsRuntime
import com.raceanime.dayverse.ui.ExplorerItemData
import com.raceanime.dayverse.ui.PlatformSourceBridge
import com.raceanime.dayverse.ui.components.DvAsyncImage
import com.raceanime.dayverse.ui.components.GlassCard
import com.raceanime.dayverse.ui.components.GlassPill
import com.raceanime.dayverse.ui.components.PosterCard
import com.raceanime.dayverse.ui.components.RatingBadge
import com.raceanime.dayverse.ui.components.ScallopedIconBadge
import com.raceanime.dayverse.ui.components.SectionHeader
import com.raceanime.dayverse.ui.components.SegmentedPillBar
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: DayVerseState,
    http: HttpGateway,
    jsRuntime: EmbeddedJsRuntime,
    sourceBridge: PlatformSourceBridge,
    onOpenSource: (ExtensionItem) -> Unit,
    onOpenReaderDemo: () -> Unit,
    onGoExtensions: () -> Unit,
    onGoSearch: () -> Unit,
    onGoManga: () -> Unit,
    onDismissHistory: (String) -> Unit,
    onOpenHistory: (HistoryEntry) -> Unit,
    onOpenLibraryItem: (MediaItem) -> Unit
) {
    val t = LocalDayVerseTokens.current
    val installedSources = remember(state.extensions) {
        state.extensions.filter { it.installed && it.enabled }
    }
    var selectedSourceId by remember(installedSources) {
        mutableStateOf(
            installedSources.firstOrNull { it.pinned }?.id
                ?: installedSources.firstOrNull { it.engine == EngineKind.STREMIO }?.id
                ?: installedSources.firstOrNull()?.id
        )
    }
    val activeSource = installedSources.firstOrNull { it.id == selectedSourceId } ?: installedSources.firstOrNull()
    var showSourceMenu by remember { mutableStateOf(false) }

    var heroItems by remember { mutableStateOf<List<ExplorerItemData>>(emptyList()) }
    var shelfLoading by remember { mutableStateOf(false) }
    val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

    LaunchedEffect(activeSource?.id) {
        val src = activeSource ?: run { heroItems = emptyList(); return@LaunchedEffect }
        shelfLoading = true
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                when (src.engine) {
                    EngineKind.STREMIO -> {
                        val base = src.baseUrl.trimEnd('/')
                        val mResp = http.getText("$base/manifest.json")
                        if (!mResp.ok) return@runCatching emptyList()
                        val mObj = json.parseToJsonElement(mResp.body) as? JsonObject ?: return@runCatching emptyList()
                        val cat = (mObj["catalogs"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return@runCatching emptyList()
                        val cType = cat["type"]?.jsonPrimitive?.contentOrNull ?: "movie"
                        val cId = cat["id"]?.jsonPrimitive?.contentOrNull ?: "top"
                        val cResp = http.getText("$base/catalog/$cType/$cId.json")
                        if (!cResp.ok) return@runCatching emptyList()
                        val metas = ((json.parseToJsonElement(cResp.body) as? JsonObject)?.get("metas") as? JsonArray).orEmpty()
                        metas.take(18).mapIndexedNotNull { i, el ->
                            val o = el as? JsonObject ?: return@mapIndexedNotNull null
                            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                            ExplorerItemData(
                                id = o["id"]?.jsonPrimitive?.contentOrNull ?: "h_$i",
                                title = name,
                                subtitle = cType.replaceFirstChar { it.uppercase() },
                                url = "$cType|${o["id"]?.jsonPrimitive?.contentOrNull.orEmpty()}",
                                posterUrl = o["poster"]?.jsonPrimitive?.contentOrNull,
                                mediaTypeHint = cType.replaceFirstChar { it.uppercase() },
                                rating = o["imdbRating"]?.jsonPrimitive?.contentOrNull?.toFloatOrNull()
                            )
                        }
                    }
                    EngineKind.LNREADER -> {
                        val f = src.localPath?.let { File(it) } ?: return@runCatching emptyList()
                        if (!f.exists()) return@runCatching emptyList()
                        val r = jsRuntime.invokePluginMethod(f.readText(Charsets.UTF_8), "popularNovels", listOf("1"))
                        if (!r.ok) return@runCatching emptyList()
                        val arr = (json.parseToJsonElement(r.value) as? JsonArray).orEmpty()
                        arr.take(18).mapIndexedNotNull { i, el ->
                            val o = el as? JsonObject ?: return@mapIndexedNotNull null
                            val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                            ExplorerItemData(
                                id = "hl_$i",
                                title = name,
                                subtitle = "Novel",
                                url = o["path"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                posterUrl = o["cover"]?.jsonPrimitive?.contentOrNull,
                                mediaTypeHint = "Novel"
                            )
                        }
                    }
                    EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM, EngineKind.ANIYOMI, EngineKind.MIHON -> {
                        sourceBridge.exploreNative(src, "popular", "", 1).getOrNull()?.items?.take(18).orEmpty()
                    }
                    else -> emptyList()
                }
            }.getOrDefault(emptyList())
        }
        heroItems = loaded
        shelfLoading = false
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Source selector pill bar at top
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(t.cardBg)
                            .border(1.dp, t.glassBorder, RoundedCornerShape(50))
                            .clickable { showSourceMenu = true }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFD97757)))
                        Text(
                            activeSource?.name ?: "Day Verse",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = t.textPrimary,
                            maxLines = 1
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = t.textMuted, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = showSourceMenu, onDismissRequest = { showSourceMenu = false }) {
                        if (installedSources.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No sources installed — Add Extensions") },
                                onClick = { showSourceMenu = false; onGoExtensions() }
                            )
                        } else {
                            installedSources.forEach { src ->
                                DropdownMenuItem(
                                    text = { Text("${src.name} (${src.engine.displayName})") },
                                    onClick = { selectedSourceId = src.id; showSourceMenu = false }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (shelfLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = t.accent)
                }
            }
        }

        // Hero Banner Carousel (live items OR expressive welcome hero)
        item {
            if (heroItems.isNotEmpty()) {
                val slides = heroItems.take(6)
                val pager = rememberPagerState(pageCount = { slides.size })
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(22.dp))
                    ) { idx ->
                        val item = slides[idx]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(t.cardBg)
                                .clickable { activeSource?.let(onOpenSource) }
                        ) {
                            DvAsyncImage(
                                url = item.posterUrl,
                                http = http,
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color(0x5519110F), Color(0xEE140C0A)),
                                            startY = 80f
                                        )
                                    )
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(18.dp)
                            ) {
                                Text(
                                    item.title,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    item.rating?.let { RatingBadge(it) }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.White)
                                            .clickable { activeSource?.let(onOpenSource) }
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFF19110F), modifier = Modifier.size(16.dp))
                                        Text("View Details", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF19110F))
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        repeat(slides.size) { i ->
                            Box(
                                modifier = Modifier
                                    .height(5.dp)
                                    .width(if (pager.currentPage == i) 18.dp else 5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (pager.currentPage == i) t.accent else t.textMuted.copy(alpha = 0.35f))
                            )
                        }
                    }
                }
            } else {
                // Clean expressive hero card (no hardcoded pirate repos)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF422A23), Color(0xFF231714))))
                        .border(1.dp, t.glassBorder, RoundedCornerShape(24.dp))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ScallopedIconBadge(Icons.Rounded.AutoAwesome, size = 46.dp, iconSize = 22.dp)
                        Text("Day Verse", fontSize = 26.sp, fontWeight = FontWeight.Black, color = t.textPrimary)
                        Text(
                            "Unified hub for Anime, Movies, Series, Manga, Novels & IPTV. Zero telemetry, zero bundled pirate sources — add your own repos in Extensions.",
                            fontSize = 12.sp,
                            color = t.textMuted,
                            lineHeight = 17.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White)
                                    .clickable(onClick = onGoExtensions)
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Icon(Icons.Rounded.Extension, null, tint = Color(0xFF19110F), modifier = Modifier.size(16.dp))
                                Text("Add Extensions", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF19110F))
                            }
                            GlassPill("Reader Demo", selected = true, onClick = onOpenReaderDemo)
                        }
                    }
                }
            }
        }

        // Continue Watching / Reading shelf
        if (state.history.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Continue Watching")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.history.take(12), key = { it.id }) { h ->
                            Box(
                                modifier = Modifier
                                    .width(180.dp)
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(t.cardBg)
                                    .border(1.dp, t.glassBorder, RoundedCornerShape(14.dp))
                                    .clickable { onOpenHistory(h) }
                            ) {
                                DvAsyncImage(url = h.coverUrl, http = http, modifier = Modifier.fillMaxSize())
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD140C0A))))
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xAA000000))
                                        .clickable { onDismissHistory(h.id) }
                                ) {
                                    Icon(Icons.Rounded.Close, "Dismiss", tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                                Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                                    Text(h.mediaTitle, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(h.unitTitle, fontSize = 10.sp, color = Color(0xFFD9C8C3), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Content Hubs strip (matching reference horizontal pills aesthetic)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Media Hubs")
                val hubs = listOf(
                    Triple("Anime", Icons.Rounded.Tv) { onGoSearch() },
                    Triple("Movies", Icons.Rounded.Movie) { onGoSearch() },
                    Triple("Manga", Icons.Rounded.AutoStories) { onGoManga() },
                    Triple("Novels", Icons.Rounded.AutoStories) { onOpenReaderDemo() },
                    Triple("Live TV", Icons.Rounded.LiveTv) { onGoExtensions() },
                    Triple("Extensions", Icons.Rounded.Extension) { onGoExtensions() }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(hubs) { (label, icon, action) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.clickable(onClick = action)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(t.cardHigh)
                                    .border(1.dp, t.glassBorder, RoundedCornerShape(14.dp))
                            ) {
                                Icon(icon, label, tint = t.accent, modifier = Modifier.size(22.dp))
                            }
                            Text(label, fontSize = 11.sp, color = t.textMuted, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // Popular shelf from active source
        if (heroItems.isNotEmpty() && activeSource != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Popular",
                        subtitle = activeSource.name,
                        actionLabel = "Show All",
                        onAction = { onOpenSource(activeSource) }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(heroItems, key = { it.id }) { item ->
                            PosterCard(
                                title = item.title,
                                posterUrl = item.posterUrl,
                                http = http,
                                badgeLabel = item.mediaTypeHint.ifBlank { activeSource.engine.mediaType.label },
                                rating = item.rating,
                                onClick = { onOpenSource(activeSource) }
                            )
                        }
                    }
                }
            }
        }

        // Library shelf shortcut
        if (state.library.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("From Your Library", "${state.library.size} saved")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.library.take(15), key = { it.id }) { m ->
                            PosterCard(
                                title = m.title,
                                posterUrl = m.coverUrl,
                                http = http,
                                badgeLabel = m.mediaType.label,
                                rating = m.rating,
                                onClick = { onOpenLibraryItem(m) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScheduleScreen(
    state: DayVerseState,
    http: HttpGateway,
    onOpenLibraryItem: (MediaItem) -> Unit,
    onGoExtensions: () -> Unit
) {
    val t = LocalDayVerseTokens.current
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    var selectedDay by remember { mutableIntStateOf(0) }
    val ongoing = state.library.filter { it.status.contains("Ongoing", true) || it.status.contains("Airing", true) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text("Schedule", fontSize = 26.sp, fontWeight = FontWeight.Black, color = t.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            days.forEachIndexed { idx, d ->
                GlassPill(d, selectedDay == idx) { selectedDay = idx }
            }
        }
        if (ongoing.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScallopedIconBadge(Icons.Rounded.CalendarMonth, size = 64.dp, iconSize = 28.dp)
                    Text("No airing titles tracked", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
                    Text(
                        "Save ongoing anime, series, or manga to your Library to track upcoming releases here.",
                        fontSize = 12.sp,
                        color = t.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    GlassPill("Browse Extensions", selected = true, onClick = onGoExtensions)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(ongoing, key = { it.id }) { m ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenLibraryItem(m) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.width(44.dp).height(62.dp).clip(RoundedCornerShape(8.dp))) {
                                DvAsyncImage(url = m.coverUrl, http = http, modifier = Modifier.fillMaxSize())
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, fontWeight = FontWeight.Bold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${m.sourceName} · ${m.status}", fontSize = 11.sp, color = t.textMuted)
                            }
                            SupportBadge(m.mediaType.label, t.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalSearchScreen(
    state: DayVerseState,
    http: HttpGateway,
    jsRuntime: EmbeddedJsRuntime,
    sourceBridge: PlatformSourceBridge,
    onAddRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onOpenSource: (ExtensionItem) -> Unit,
    onOpenLibraryItem: (MediaItem) -> Unit
) {
    val t = LocalDayVerseTokens.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Pair<ExtensionItem, List<ExplorerItemData>>>>(emptyList()) }
    val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

    fun runSearch(q: String) {
        val clean = q.trim()
        if (clean.isEmpty()) return
        onAddRecentSearch(clean)
        scope.launch {
            searching = true
            val sources = state.extensions.filter { it.installed && it.enabled }
            val out = withContext(Dispatchers.IO) {
                sources.mapNotNull { src ->
                    val items = runCatching {
                        when (src.engine) {
                            EngineKind.STREMIO -> {
                                val base = src.baseUrl.trimEnd('/')
                                val mResp = http.getText("$base/manifest.json")
                                if (!mResp.ok) return@runCatching emptyList()
                                val mObj = json.parseToJsonElement(mResp.body) as? JsonObject ?: return@runCatching emptyList()
                                val cat = (mObj["catalogs"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return@runCatching emptyList()
                                val cType = cat["type"]?.jsonPrimitive?.contentOrNull ?: "movie"
                                val cId = cat["id"]?.jsonPrimitive?.contentOrNull ?: "top"
                                val enc = java.net.URLEncoder.encode(clean, "UTF-8")
                                val cResp = http.getText("$base/catalog/$cType/$cId/search=$enc.json")
                                if (!cResp.ok) return@runCatching emptyList()
                                val metas = ((json.parseToJsonElement(cResp.body) as? JsonObject)?.get("metas") as? JsonArray).orEmpty()
                                metas.take(10).mapIndexedNotNull { i, el ->
                                    val o = el as? JsonObject ?: return@mapIndexedNotNull null
                                    val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                    ExplorerItemData("gs_${src.id}_$i", name, cType, "$cType|${o["id"]?.jsonPrimitive?.contentOrNull.orEmpty()}", o["poster"]?.jsonPrimitive?.contentOrNull, cType)
                                }
                            }
                            EngineKind.LNREADER -> {
                                val f = src.localPath?.let { File(it) } ?: return@runCatching emptyList()
                                if (!f.exists()) return@runCatching emptyList()
                                val r = jsRuntime.invokePluginMethod(f.readText(Charsets.UTF_8), "searchNovels", listOf(clean, "1"))
                                if (!r.ok) return@runCatching emptyList()
                                (json.parseToJsonElement(r.value) as? JsonArray).orEmpty().take(10).mapIndexedNotNull { i, el ->
                                    val o = el as? JsonObject ?: return@mapIndexedNotNull null
                                    val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null
                                    ExplorerItemData("gl_${src.id}_$i", name, "Novel", o["path"]?.jsonPrimitive?.contentOrNull.orEmpty(), o["cover"]?.jsonPrimitive?.contentOrNull, "Novel")
                                }
                            }
                            EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM, EngineKind.ANIYOMI, EngineKind.MIHON -> {
                                sourceBridge.exploreNative(src, "search", clean, 1).getOrNull()?.items?.take(10).orEmpty()
                            }
                            else -> emptyList()
                        }
                    }.getOrDefault(emptyList())
                    if (items.isEmpty()) null else src to items
                }
            }
            results = out
            searching = false
        }
    }

    val libMatches = remember(query, state.library) {
        if (query.isBlank()) emptyList() else state.library.filter { it.title.contains(query, true) }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text("Search", fontSize = 26.sp, fontWeight = FontWeight.Black, color = t.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search across all installed sources…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { runSearch(query) },
                colors = ButtonDefaults.buttonColors(containerColor = t.pillActiveBg, contentColor = t.pillActiveFg)
            ) { Text("Go") }
        }

        if (state.recentSearches.isNotEmpty() && results.isEmpty() && !searching) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.textMuted, modifier = Modifier.weight(1f))
                    Text("Clear", fontSize = 11.sp, color = t.accent, modifier = Modifier.clickable(onClick = onClearRecentSearches))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    state.recentSearches.take(10).forEach { rs ->
                        GlassPill(rs, false) { query = rs; runSearch(rs) }
                    }
                }
            }
        }

        if (searching) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = t.accent)
                Text("Searching ${state.extensions.count { it.installed && it.enabled }} installed source(s)…", fontSize = 12.sp, color = t.textMuted)
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.weight(1f)) {
            if (libMatches.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("In Library", "${libMatches.size}")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(libMatches, key = { it.id }) { m ->
                                PosterCard(m.title, m.coverUrl, http, m.mediaType.label, m.rating, onClick = { onOpenLibraryItem(m) })
                            }
                        }
                    }
                }
            }
            items(results, key = { it.first.id }) { (src, list) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(src.name, src.engine.displayName, "Open", onAction = { onOpenSource(src) })
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.id }) { item ->
                            PosterCard(item.title, item.posterUrl, http, item.mediaTypeHint, item.rating, onClick = { onOpenSource(src) })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyStuffScreen(
    state: DayVerseState,
    http: HttpGateway,
    onGoBrowse: () -> Unit,
    onGoManga: () -> Unit,
    onOpenLibraryItem: (MediaItem) -> Unit,
    onRemoveLibraryItem: (String) -> Unit,
    onOpenHistory: (HistoryEntry) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDeleteDownload: (String) -> Unit,
    onUpdateTracker: (TrackerConfig) -> Unit
) {
    val t = LocalDayVerseTokens.current
    var segIdx by remember { mutableIntStateOf(0) } // 0 = Library, 1 = History, 2 = Downloads
    var typeFilter by remember { mutableStateOf<MediaType?>(null) }
    var showTrackers by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var sortBy by remember { mutableStateOf("Recent") }

    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // 3-segment pill bar matching screenshot 5!
        SegmentedPillBar(
            labels = listOf("Library", "History", "Downloads"),
            selectedIndex = segIdx,
            onSelect = { segIdx = it }
        )

        when (segIdx) {
            0 -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (state.library.isEmpty()) "Titles you save from the player or explorer show up here."
                        else "${state.library.size} saved title(s) · Sorted by $sortBy",
                        fontSize = 12.sp,
                        color = t.textMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(t.cardBg)
                                .border(1.dp, t.glassBorder, CircleShape)
                                .clickable { showSortMenu = true }
                        ) {
                            Icon(Icons.Rounded.FilterList, "Filter", tint = t.accent, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            listOf("Recent", "Title A-Z", "Rating").forEach { s ->
                                DropdownMenuItem(text = { Text(s) }, onClick = { sortBy = s; showSortMenu = false })
                            }
                        }
                    }
                }

                // Chips row matching screenshot 5 ("Day Verse" / media types / "Trackers")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    GlassPill("All", typeFilter == null) { typeFilter = null }
                    MediaType.entries.filter { it != MediaType.LOCAL }.forEach { mt ->
                        GlassPill(mt.label, typeFilter == mt) { typeFilter = mt }
                    }
                    GlassPill("Trackers", false) { showTrackers = true }
                }

                val items = state.library
                    .filter { typeFilter == null || it.mediaType == typeFilter }
                    .let { list ->
                        when (sortBy) {
                            "Title A-Z" -> list.sortedBy { it.title.lowercase() }
                            "Rating" -> list.sortedByDescending { it.rating ?: 0f }
                            else -> list.sortedByDescending { it.updatedAt }
                        }
                    }
                    .distinctBy { it.id }

                if (items.isEmpty()) {
                    // Exact expressive empty state matching screenshot 5!
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            ScallopedIconBadge(Icons.Rounded.VideoLibrary, size = 68.dp, iconSize = 30.dp)
                            Text("Your library is empty", fontSize = 19.sp, fontWeight = FontWeight.Black, color = t.textPrimary)
                            Text(
                                "Tap the heart in any source detail page while browsing anime, movies, manga, or novels to save it here.",
                                fontSize = 12.sp,
                                color = t.textMuted,
                                textAlign = TextAlign.Center,
                                lineHeight = 17.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            GlassPill("Browse", selected = true, onClick = onGoBrowse)
                            GlassPill("Open manga", selected = false, onClick = onGoManga)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 108.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(items, key = { it.id }) { m ->
                            Box {
                                PosterCard(
                                    title = m.title,
                                    posterUrl = m.coverUrl,
                                    http = http,
                                    badgeLabel = m.mediaType.label,
                                    rating = m.rating,
                                    subtitle = m.sourceName,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onOpenLibraryItem(m) }
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xAA000000))
                                        .clickable { onRemoveLibraryItem(m.id) }
                                ) {
                                    Icon(Icons.Rounded.Close, "Remove", tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("${state.history.size} history item(s)", fontSize = 12.sp, color = t.textMuted, modifier = Modifier.weight(1f))
                    if (state.history.isNotEmpty()) {
                        Text("Clear All", fontSize = 12.sp, color = t.danger, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClearHistory))
                    }
                }
                if (state.history.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No watch or read history yet.", color = t.textMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(state.history.sortedByDescending { it.visitedAt }, key = { it.id }) { h ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenHistory(h) }) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.width(46.dp).height(64.dp).clip(RoundedCornerShape(8.dp))) {
                                        DvAsyncImage(url = h.coverUrl, http = http, modifier = Modifier.fillMaxSize())
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.mediaTitle, fontWeight = FontWeight.Bold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(h.unitTitle, fontSize = 11.sp, color = t.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${h.sourceName} · ${fmt.format(Date(h.visitedAt))}", fontSize = 10.sp, color = t.textMuted)
                                    }
                                    IconButton(onClick = { onDeleteHistory(h.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Delete, "Delete", tint = t.textMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (state.downloads.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScallopedIconBadge(Icons.Rounded.Download, size = 60.dp, iconSize = 26.dp)
                            Text("No offline downloads", fontWeight = FontWeight.Bold, color = t.textPrimary)
                            Text("Tap the download icon next to any episode, stream, or chapter to queue it.", fontSize = 12.sp, color = t.textMuted, textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(state.downloads.sortedByDescending { it.createdAt }, key = { it.id }) { dl ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(dl.mediaTitle, fontWeight = FontWeight.Bold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(dl.unitTitle, fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        SupportBadge(
                                            dl.status.label,
                                            when (dl.status) {
                                                DownloadStatus.DONE -> t.success
                                                DownloadStatus.FAILED -> t.danger
                                                else -> t.accent
                                            }
                                        )
                                        IconButton(onClick = { onDeleteDownload(dl.id) }, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Rounded.Delete, "Remove", tint = t.danger, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (dl.status == DownloadStatus.DOWNLOADING || dl.progress > 0f) {
                                        LinearProgressIndicator(progress = { dl.progress }, color = t.accent, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTrackers) {
        var editing by remember { mutableStateOf<TrackerConfig?>(null) }
        AlertDialog(
            onDismissRequest = { showTrackers = false },
            title = { Text("Trackers Sync") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    state.trackers.forEach { tr ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { editing = tr }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr.service, fontWeight = FontWeight.Bold, color = t.textPrimary)
                                    Text(if (tr.connected) "Connected as ${tr.username.ifBlank { "User" }}" else "Tap to connect token", fontSize = 11.sp, color = t.textMuted)
                                }
                                SupportBadge(if (tr.connected) "ON" else "OFF", if (tr.connected) t.success else t.textMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTrackers = false }) { Text("Done") } }
        )

        editing?.let { tr ->
            var user by remember(tr.service) { mutableStateOf(tr.username) }
            var tok by remember(tr.service) { mutableStateOf(tr.token) }
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text("Connect ${tr.service}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tok, onValueChange = { tok = it }, label = { Text("API / OAuth Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        onUpdateTracker(tr.copy(username = user.trim(), token = tok.trim(), connected = tok.isNotBlank()))
                        editing = null
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
fun MangaAndNovelsHubScreen(
    state: DayVerseState,
    http: HttpGateway,
    onOpenSource: (ExtensionItem) -> Unit,
    onOpenNovelDemo: () -> Unit,
    onGoExtensions: () -> Unit
) {
    val t = LocalDayVerseTokens.current
    val readingSources = state.extensions.filter {
        it.installed && it.enabled && it.engine.mediaType in setOf(MediaType.MANGA, MediaType.NOVEL)
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Manga & Novels", fontSize = 26.sp, fontWeight = FontWeight.Black, color = t.textPrimary)
            Text("Mihon/Tachiyomi · Kotatsu · LNReader JS · IReader · Universal Scrapers", fontSize = 11.sp, color = t.textMuted)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPill("Open Novel Reader Demo", selected = true, onClick = onOpenNovelDemo)
                GlassPill("Add Reading Repo", selected = false, onClick = onGoExtensions)
            }
        }
        if (readingSources.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        ScallopedIconBadge(Icons.Rounded.AutoStories, size = 58.dp, iconSize = 26.dp)
                        Text("No manga or novel sources installed", fontWeight = FontWeight.Bold, color = t.textPrimary)
                        Text("Add a Mihon, Kotatsu, or LNReader repository in Extensions to browse and read here.", fontSize = 12.sp, color = t.textMuted, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            items(readingSources, key = { it.id }) { src ->
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenSource(src) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ScallopedIconBadge(Icons.Rounded.AutoStories, size = 40.dp, iconSize = 19.dp)
                        Column(Modifier.weight(1f)) {
                            Text(src.name, fontWeight = FontWeight.Bold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${src.engine.displayName} · v${src.version} · ${src.lang.uppercase()}", fontSize = 11.sp, color = t.textMuted)
                        }
                        SupportBadge(src.engine.mediaType.label, t.accent)
                    }
                }
            }
        }
        val readingLib = state.library.filter { it.mediaType in setOf(MediaType.MANGA, MediaType.NOVEL) }
        if (readingLib.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Saved Reading List", "${readingLib.size}")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(readingLib, key = { it.id }) { m ->
                            PosterCard(m.title, m.coverUrl, http, m.mediaType.label, m.rating, onClick = {
                                readingSources.firstOrNull { it.id == m.sourceId }?.let(onOpenSource)
                            })
                        }
                    }
                }
            }
        }
    }
}
