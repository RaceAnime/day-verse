package com.raceanime.dayverse.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.data.DayVerseStore
import com.raceanime.dayverse.core.model.DayVerseState
import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.model.ExtensionRepo
import com.raceanime.dayverse.core.model.GlassMode
import com.raceanime.dayverse.core.model.MediaServerConfig
import com.raceanime.dayverse.core.model.MediaType
import com.raceanime.dayverse.core.model.NovelTheme
import com.raceanime.dayverse.core.model.ScraperRule
import com.raceanime.dayverse.core.model.ThemePalette
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.extensions.EmbeddedJsRuntime
import com.raceanime.dayverse.extensions.RepoFetcher
import com.raceanime.dayverse.ui.components.GlassCard
import com.raceanime.dayverse.ui.components.GlassPill
import com.raceanime.dayverse.ui.components.SupportBadge
import com.raceanime.dayverse.ui.theme.DayVerseTheme
import com.raceanime.dayverse.ui.theme.LocalDayVerseTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DvTab(val label: String, val icon: ImageVector) {
    DISCOVER("Discover", Icons.Rounded.AutoAwesome),
    LIBRARY("Library", Icons.Rounded.CollectionsBookmark),
    BROWSE("Sources", Icons.Rounded.Explore),
    EXTENSIONS("Extensions", Icons.Rounded.Extension),
    DOWNLOADS("Queue", Icons.Rounded.Download),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

private enum class ExtSubTab(val label: String) {
    MANAGE("Manage"), REPOS("Repos"), INSTALLED("Installed"), CLONE("Clone")
}

@Composable
fun DayVerseApp(
    isDesktop: Boolean,
    store: DayVerseStore,
    onPickLocalJar: ((onStatus: (String) -> Unit) -> Unit)? = null,
    onExportText: ((fileName: String, content: String) -> Unit)? = null,
    onOpenExternal: ((String) -> Unit)? = null
) {
    var state by remember { mutableStateOf(store.load()) }
    var tab by remember { mutableStateOf(DvTab.EXTENSIONS) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var novelChapterIdx by remember { mutableIntStateOf(0) }
    var showNovelReader by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val http = remember { HttpGateway() }
    val repoFetcher = remember { RepoFetcher(http) }
    val jsRuntime = remember { EmbeddedJsRuntime(http) }

    fun updateState(fn: (DayVerseState) -> DayVerseState) {
        val next = fn(state)
        state = next
        scope.launch(Dispatchers.IO) { store.save(next) }
    }

    DayVerseTheme(palette = state.settings.palette, glassMode = state.settings.glassMode) {
        val t = LocalDayVerseTokens.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(t.bgElevated, t.bg)))
        ) {
            val wide = maxWidth >= 760.dp

            if (showNovelReader) {
                NovelReaderPreview(
                    chapterIdx = novelChapterIdx,
                    theme = state.settings.novelTheme,
                    fontSize = state.settings.novelFontSize,
                    onChangeTheme = { nt -> updateState { it.copy(settings = it.settings.copy(novelTheme = nt)) } },
                    onPrev = { if (novelChapterIdx > 0) novelChapterIdx-- },
                    onNext = { novelChapterIdx++ },
                    onClose = { showNovelReader = false }
                )
                return@BoxWithConstraints
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (wide) {
                    // Tablet & Desktop floating glass navigation rail
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(92.dp)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(t.glassFill)
                            .border(1.dp, t.glassBorder, RoundedCornerShape(24.dp))
                            .padding(vertical = 16.dp)
                    ) {
                        Text("DV", fontWeight = FontWeight.Black, fontSize = 18.sp, color = t.accent)
                        Spacer(Modifier.height(8.dp))
                        DvTab.entries.forEach { item ->
                            val sel = tab == item
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) t.accentSoft else Color.Transparent)
                                    .clickable { tab = item }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(item.icon, item.label, tint = if (sel) t.accent else t.textMuted, modifier = Modifier.size(22.dp))
                                Text(item.label, fontSize = 10.sp, color = if (sel) t.accent else t.textMuted, maxLines = 1)
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    statusBanner?.let { msg ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(t.accentSoft)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(msg, fontSize = 12.sp, color = t.accent, modifier = Modifier.weight(1f), maxLines = 2)
                            Text("OK", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = t.accent, modifier = Modifier.clickable { statusBanner = null })
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (tab) {
                            DvTab.DISCOVER -> DiscoverScreen(
                                state = state,
                                onOpenReader = { showNovelReader = true },
                                onGoExtensions = { tab = DvTab.EXTENSIONS },
                                onGoSources = { tab = DvTab.BROWSE }
                            )
                            DvTab.LIBRARY -> LibraryScreen(
                                state = state,
                                onOpenReader = { showNovelReader = true }
                            )
                            DvTab.BROWSE -> SourcesScreen(
                                state = state,
                                isDesktop = isDesktop,
                                onTogglePin = { id -> updateState { store.togglePin(it, id) } },
                                onOpenExternal = onOpenExternal
                            )
                            DvTab.EXTENSIONS -> ExtensionsHubScreen(
                                state = state,
                                isDesktop = isDesktop,
                                onAddRepo = { repo ->
                                    updateState { it.copy(repos = it.repos + repo) }
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) { repoFetcher.fetchRepo(repo) }
                                        updateState { cur ->
                                            val updatedRepos = cur.repos.map {
                                                if (it.id == repo.id) it.copy(
                                                    extensionCount = res.extensions.size,
                                                    lastRefreshedAt = System.currentTimeMillis(),
                                                    lastError = res.error
                                                ) else it
                                            }
                                            val existingIds = cur.extensions.map { it.id }.toSet()
                                            val merged = cur.extensions + res.extensions.filter { it.id !in existingIds }
                                            cur.copy(repos = updatedRepos, extensions = merged)
                                        }
                                        statusBanner = res.error ?: "Fetched ${res.extensions.size} extension(s) from ${repo.name}"
                                    }
                                },
                                onRefreshRepo = { repo ->
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) { repoFetcher.fetchRepo(repo) }
                                        updateState { cur ->
                                            val updatedRepos = cur.repos.map {
                                                if (it.id == repo.id) it.copy(
                                                    extensionCount = res.extensions.size,
                                                    lastRefreshedAt = System.currentTimeMillis(),
                                                    lastError = res.error
                                                ) else it
                                            }
                                            val byId = cur.extensions.associateBy { it.id }.toMutableMap()
                                            res.extensions.forEach { fresh ->
                                                val prev = byId[fresh.id]
                                                byId[fresh.id] = if (prev != null && prev.installed) {
                                                    prev.copy(availableVersion = if (prev.version != fresh.version) fresh.version else null)
                                                } else fresh
                                            }
                                            cur.copy(repos = updatedRepos, extensions = byId.values.toList())
                                        }
                                        statusBanner = res.error ?: "Refreshed ${repo.name}: ${res.extensions.size} extension(s)"
                                    }
                                },
                                onDeleteRepo = { repoId ->
                                    updateState { cur ->
                                        cur.copy(
                                            repos = cur.repos.filterNot { it.id == repoId },
                                            extensions = cur.extensions.filterNot { it.repoId == repoId && !it.installed }
                                        )
                                    }
                                },
                                onToggleInstall = { ext ->
                                    updateState { cur ->
                                        cur.copy(
                                            extensions = cur.extensions.map {
                                                if (it.id == ext.id) it.copy(
                                                    installed = !it.installed,
                                                    version = it.availableVersion ?: it.version,
                                                    availableVersion = null,
                                                    trusted = !it.installed
                                                ) else it
                                            }
                                        )
                                    }
                                },
                                onToggleEnable = { extId ->
                                    updateState { cur ->
                                        cur.copy(extensions = cur.extensions.map { if (it.id == extId) it.copy(enabled = !it.enabled) else it })
                                    }
                                },
                                onDeleteLocalExt = { extId -> updateState { store.removeLocalExtension(it, extId) } },
                                onImportLocalJar = {
                                    if (onPickLocalJar != null) {
                                        onPickLocalJar { msg ->
                                            state = store.load()
                                            statusBanner = msg
                                        }
                                    } else {
                                        statusBanner = "File picker unavailable on this target."
                                    }
                                },
                                onTestJsRuntime = {
                                    scope.launch {
                                        val res = withContext(Dispatchers.Default) { jsRuntime.verifyExportUnwrap() }
                                        statusBanner = if (res.ok) "LNReader JS Runtime OK: ${res.value}"
                                        else "JS Runtime error: ${res.error}"
                                    }
                                },
                                onAddServer = { srv -> updateState { it.copy(mediaServers = it.mediaServers + srv) } },
                                onAddScraper = { sc -> updateState { it.copy(scrapers = it.scrapers + sc) } },
                                onAddWebsite = { name, url ->
                                    val item = ExtensionItem(
                                        id = "web_${System.currentTimeMillis()}",
                                        name = name,
                                        version = "1.0",
                                        lang = "all",
                                        engine = EngineKind.WEBSITE,
                                        baseUrl = url,
                                        installed = true,
                                        enabled = true,
                                        trusted = true
                                    )
                                    updateState { store.upsertExtension(it, item) }
                                    statusBanner = "Added website source: $name"
                                },
                                onExportRepoPack = {
                                    val json = store.exportRepoPack(state.repos)
                                    onExportText?.invoke("dayverse-repos.json", json)
                                    statusBanner = "Exported ${state.repos.size} repo(s) pack"
                                },
                                onImportRepoPack = { raw ->
                                    val res = store.importRepoPack(state.repos, raw)
                                    res.onSuccess { merged ->
                                        updateState { it.copy(repos = merged) }
                                        statusBanner = "Cloned repos! Total: ${merged.size}"
                                    }.onFailure { statusBanner = "Invalid repo pack JSON: ${it.message}" }
                                }
                            )
                            DvTab.DOWNLOADS -> DownloadsAndHistoryScreen(state)
                            DvTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onUpdateSettings = { fn -> updateState { it.copy(settings = fn(it.settings)) } },
                                onExportBackup = { includeJars ->
                                    val payload = store.exportBackup(state, includeLocalJars = includeJars)
                                    onExportText?.invoke("dayverse-backup.dvbackup", payload)
                                    statusBanner = "Backup exported (*.dvbackup)"
                                },
                                onImportBackup = { raw ->
                                    store.importBackup(raw).onSuccess { restored ->
                                        updateState { restored }
                                        statusBanner = "Backup restored cleanly!"
                                    }.onFailure { statusBanner = "Backup import failed: ${it.message}" }
                                }
                            )
                        }
                    }

                    if (!wide) {
                        // Phone floating glass bottom navigation pill
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(t.glassFill)
                                .border(1.dp, t.glassBorder, RoundedCornerShape(28.dp))
                                .padding(vertical = 8.dp)
                        ) {
                            DvTab.entries.forEach { item ->
                                val sel = tab == item
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (sel) t.accentSoft else Color.Transparent)
                                        .clickable { tab = item }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(item.icon, item.label, tint = if (sel) t.accent else t.textMuted, modifier = Modifier.size(20.dp))
                                    Text(item.label, fontSize = 9.sp, color = if (sel) t.accent else t.textMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverScreen(
    state: DayVerseState,
    onOpenReader: () -> Unit,
    onGoExtensions: () -> Unit,
    onGoSources: () -> Unit
) {
    val t = LocalDayVerseTokens.current
    val pinned = state.extensions.filter { it.installed && it.enabled && it.pinned }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)
    ) {
        Text("Day Verse", fontSize = 26.sp, fontWeight = FontWeight.Black, color = t.textPrimary)
        Text("Unified Manga · Anime · Novels · EPUB · Addons · Local JAR", fontSize = 12.sp, color = t.textMuted)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            GlassPill("Extensions (${state.extensions.count { it.installed }})", false, onClick = onGoExtensions)
            GlassPill("Sources (${pinned.size} pinned)", false, onClick = onGoSources)
            GlassPill("Reader Demo", true, onClick = onOpenReader)
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Clean, Private & Repo-Free by Default", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Text(
                    "Day Verse ships with zero hardcoded pirate repos or copyrighted content. Add any Mihon, Aniyomi, LNReader, IReader, CloudStream, Stremio, Anymex/Sora, Hikari, Nuvio, SkyStream, Vega, Zangetsu, Seanime, IPTV, or Media Server URL in Extensions → Repos — or import a local Kototoro-style .jar parser.",
                    fontSize = 12.sp,
                    color = t.textMuted
                )
            }
        }
    }
}

@Composable
private fun LibraryScreen(state: DayVerseState, onOpenReader: () -> Unit) {
    val t = LocalDayVerseTokens.current
    var filter by remember { mutableStateOf<MediaType?>(null) }
    val items = state.library.filter { filter == null || it.mediaType == filter }
    Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Library (${items.size})", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            GlassPill("All", filter == null) { filter = null }
            MediaType.entries.forEach { mt -> GlassPill(mt.label, filter == mt) { filter = mt } }
        }
        if (items.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenReader) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Your library is empty", fontWeight = FontWeight.Bold, color = t.textPrimary)
                    Text("Add extensions/repos in the Extensions tab, import local EPUB/CBZ/TXT, or tap here to test the flicker-free Novel Reader.", fontSize = 12.sp, color = t.textMuted)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { m ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                                Text("${m.mediaType.label} · ${m.sourceName}", fontSize = 11.sp, color = t.textMuted)
                            }
                            SupportBadge("${m.unreadCount} unread", t.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourcesScreen(
    state: DayVerseState,
    isDesktop: Boolean,
    onTogglePin: (String) -> Unit,
    onOpenExternal: ((String) -> Unit)?
) {
    val t = LocalDayVerseTokens.current
    var query by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf<MediaType?>(null) }
    val installed = state.extensions.filter { it.installed && it.enabled }
        .filter { scopeFilter == null || it.engine.mediaType == scopeFilter }
        .filter { query.isBlank() || it.name.contains(query, true) || it.engine.displayName.contains(query, true) }

    Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Browse Sources & Global Search", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search installed sources or global title…") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            GlassPill("All", scopeFilter == null) { scopeFilter = null }
            MediaType.entries.forEach { mt -> GlassPill(mt.label, scopeFilter == mt) { scopeFilter = mt } }
        }
        if (installed.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("No enabled sources match. Install an extension or import a local .jar in the Extensions tab.", fontSize = 12.sp, color = t.textMuted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(installed.sortedByDescending { it.pinned }, key = { it.id }) { ext ->
                    val sup = if (isDesktop) ext.engine.desktopSupport else ext.engine.androidSupport
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ext.name, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                                Text("${ext.engine.displayName} · ${ext.lang.uppercase()} · v${ext.version}", fontSize = 11.sp, color = t.textMuted)
                            }
                            SupportBadge(sup.badge, t.accent)
                            if (ext.baseUrl.startsWith("http") && onOpenExternal != null) {
                                IconButton(onClick = { onOpenExternal(ext.baseUrl) }) {
                                    Icon(Icons.Rounded.Web, "Open WebView", tint = t.textMuted)
                                }
                            }
                            IconButton(onClick = { onTogglePin(ext.id) }) {
                                Icon(Icons.Rounded.PushPin, "Pin source", tint = if (ext.pinned) t.accent else t.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtensionsHubScreen(
    state: DayVerseState,
    isDesktop: Boolean,
    onAddRepo: (ExtensionRepo) -> Unit,
    onRefreshRepo: (ExtensionRepo) -> Unit,
    onDeleteRepo: (String) -> Unit,
    onToggleInstall: (ExtensionItem) -> Unit,
    onToggleEnable: (String) -> Unit,
    onDeleteLocalExt: (String) -> Unit,
    onImportLocalJar: () -> Unit,
    onTestJsRuntime: () -> Unit,
    onAddServer: (MediaServerConfig) -> Unit,
    onAddScraper: (ScraperRule) -> Unit,
    onAddWebsite: (String, String) -> Unit,
    onExportRepoPack: () -> Unit,
    onImportRepoPack: (String) -> Unit
) {
    val t = LocalDayVerseTokens.current
    var subTab by remember { mutableStateOf(ExtSubTab.MANAGE) }
    var filterText by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf("all") }
    var showAddRepo by remember { mutableStateOf(false) }
    var preselectEngine by remember { mutableStateOf(EngineKind.MIHON) }
    var showJarWarn by remember { mutableStateOf(false) }
    var showAddWeb by remember { mutableStateOf(false) }
    var showAddServer by remember { mutableStateOf(false) }
    var cloneJson by remember { mutableStateOf("") }

    val installedCount = state.extensions.count { it.installed }
    val enabledCount = state.extensions.count { it.installed && it.enabled }
    val repoCount = state.repos.size

    Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header + Top-right counters
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Extensions Hub", fontSize = 24.sp, fontWeight = FontWeight.Black, color = t.textPrimary)
                Text(if (isDesktop) "Desktop x64 / amd64 Runtime" else "Android Multi-ABI Runtime", fontSize = 11.sp, color = t.textMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SupportBadge("$installedCount Installed", t.accent)
                SupportBadge("$enabledCount Enabled", t.success)
                SupportBadge("$repoCount Repos", t.warning)
            }
        }

        // Sub-tabs: Manage / Repos / Installed / Clone
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            ExtSubTab.entries.forEach { st -> GlassPill(st.label, subTab == st) { subTab = st } }
            GlassPill("Import .jar", false, onClick = { showJarWarn = true })
            GlassPill("Test JS", false, onClick = onTestJsRuntime)
        }

        // Live filter bar + language filter
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = filterText,
                onValueChange = { filterText = it },
                placeholder = { Text("Filter engines & repos...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            GlassPill("Lang: ${selectedLang.uppercase()}", false) {
                selectedLang = when (selectedLang) {
                    "all" -> "en"
                    "en" -> "ja"
                    "ja" -> "zh"
                    else -> "all"
                }
            }
        }

        when (subTab) {
            ExtSubTab.MANAGE -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                    item {
                        Text("SUPPORTED ENGINES (14)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.textMuted)
                    }
                    val engines = EngineKind.entries.filter {
                        it.id !in setOf("local_jar", "scraper", "iptv", "media_server", "website") &&
                            (filterText.isBlank() || it.displayName.contains(filterText, true) || it.repoFormat.contains(filterText, true))
                    }
                    items(engines, key = { it.id }) { eng ->
                        val sup = if (isDesktop) eng.desktopSupport else eng.androidSupport
                        val count = state.repos.count { it.engine == eng }
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { preselectEngine = eng; showAddRepo = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(eng.displayName, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                                    Text("${eng.mediaType.label} · ${eng.repoFormat} · $count repo(s)", fontSize = 11.sp, color = t.textMuted)
                                }
                                SupportBadge(sup.badge, if (sup.badge.contains("only")) t.warning else t.accent)
                                Icon(Icons.Rounded.Add, "Add repo", tint = t.accent)
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("UNIVERSAL SOURCE & UTILITY TOOLS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.textMuted)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPill("Import Local .jar (Kototoro)", false) { showJarWarn = true }
                            GlassPill("Auto extensions", false) {
                                state.repos.filter { it.enabled }.forEach(onRefreshRepo)
                            }
                            GlassPill("Media Servers (${state.mediaServers.size})", false) { showAddServer = true }
                            GlassPill("Debrid Services (${state.debridServices.count { it.enabled }})", false) { subTab = ExtSubTab.CLONE }
                            GlassPill("IPTV playlists (${state.iptvPlaylists.size})", false) { preselectEngine = EngineKind.IPTV; showAddRepo = true }
                            GlassPill("Add universal scraper", false) { preselectEngine = EngineKind.SCRAPER; showAddRepo = true }
                            GlassPill("Add website / Webview", false) { showAddWeb = true }
                        }
                    }
                }
            }
            ExtSubTab.REPOS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showAddRepo = true }) { Text("Add Repository URL") }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.repos.filter { filterText.isBlank() || it.name.contains(filterText, true) || it.url.contains(filterText, true) }, key = { it.id }) { repo ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${repo.name} (${repo.engine.displayName})", fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                                    Text(repo.url, fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    repo.lastError?.let { Text(it, fontSize = 10.sp, color = t.danger) }
                                }
                                SupportBadge("${repo.extensionCount} ext", t.accent)
                                IconButton(onClick = { onRefreshRepo(repo) }) { Icon(Icons.Rounded.Refresh, "Refresh", tint = t.accent) }
                                IconButton(onClick = { onDeleteRepo(repo.id) }) { Icon(Icons.Rounded.Delete, "Delete", tint = t.danger) }
                            }
                        }
                    }
                }
            }
            ExtSubTab.INSTALLED -> {
                val list = state.extensions.filter {
                    (selectedLang == "all" || it.lang.equals(selectedLang, true) || it.lang == "all") &&
                        (filterText.isBlank() || it.name.contains(filterText, true) || it.engine.displayName.contains(filterText, true))
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.id }) { ext ->
                        val sup = if (isDesktop) ext.engine.desktopSupport else ext.engine.androidSupport
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ext.name, fontWeight = FontWeight.SemiBold, color = t.textPrimary)
                                    Text("${ext.engine.displayName} · v${ext.version} · ${ext.lang.uppercase()}" +
                                        (ext.availableVersion?.let { " → v$it available" } ?: ""), fontSize = 11.sp, color = t.textMuted)
                                    if (ext.notes.isNotBlank()) Text(ext.notes, fontSize = 10.sp, color = t.textMuted)
                                }
                                SupportBadge(sup.badge, if (sup.badge.contains("only")) t.warning else t.accent)
                                if (ext.installed) {
                                    Switch(checked = ext.enabled, onCheckedChange = { onToggleEnable(ext.id) })
                                }
                                GlassPill(
                                    when {
                                        ext.availableVersion != null -> "Update"
                                        ext.installed -> "Uninstall"
                                        else -> "Install"
                                    },
                                    selected = !ext.installed
                                ) {
                                    if (ext.localPath != null && ext.installed) onDeleteLocalExt(ext.id)
                                    else onToggleInstall(ext)
                                }
                            }
                        }
                    }
                }
            }
            ExtSubTab.CLONE -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Clone / Migrate Repo Pack", fontWeight = FontWeight.Bold, color = t.textPrimary)
                            Text("Export or paste a shareable JSON repo pack to clone your entire extension setup across Android & Desktop in 1 tap.", fontSize = 12.sp, color = t.textMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onExportRepoPack) { Text("Export Repo Pack") }
                            }
                            OutlinedTextField(
                                value = cloneJson,
                                onValueChange = { cloneJson = it },
                                label = { Text("Paste Repo Pack JSON") },
                                modifier = Modifier.fillMaxWidth().height(120.dp)
                            )
                            Button(onClick = { onImportRepoPack(cloneJson) }, enabled = cloneJson.isNotBlank()) { Text("Import / Clone Pack") }
                        }
                    }
                }
            }
        }
    }

    if (showJarWarn) {
        AlertDialog(
            onDismissRequest = { showJarWarn = false },
            title = { Text("Import Local .jar Extension") },
            text = { Text("Third-party .jar parsers execute untrusted code. Only import files you trust.\n\nDesktop loads .jar files via isolated URLClassLoader. Android loads DEX-packaged JARs from read-only app-private storage (Android 14+ safe).") },
            confirmButton = {
                TextButton(onClick = { showJarWarn = false; onImportLocalJar() }) { Text("I Trust — Pick .jar") }
            },
            dismissButton = { TextButton(onClick = { showJarWarn = false }) { Text("Cancel") } }
        )
    }

    if (showAddRepo) {
        var rName by remember { mutableStateOf("") }
        var rUrl by remember { mutableStateOf("") }
        var rEng by remember(preselectEngine) { mutableStateOf(preselectEngine) }
        AlertDialog(
            onDismissRequest = { showAddRepo = false },
            title = { Text("Add Extension Repository") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Repo Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rUrl, onValueChange = { rUrl = it }, label = { Text("URL (index.min.json / plugins.json / manifest.json)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        EngineKind.entries.filter { it.id !in setOf("local_jar", "website") }.forEach { e ->
                            GlassPill(e.displayName, rEng == e) { rEng = e }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (rUrl.startsWith("http")) {
                        onAddRepo(
                            ExtensionRepo(
                                id = "repo_${System.currentTimeMillis()}",
                                name = rName.ifBlank { rUrl.substringAfter("://").substringBefore('/') },
                                url = rUrl.trim(),
                                engine = rEng
                            )
                        )
                        showAddRepo = false
                    }
                }) { Text("Add & Fetch") }
            },
            dismissButton = { TextButton(onClick = { showAddRepo = false }) { Text("Cancel") } }
        )
    }

    if (showAddWeb) {
        var wName by remember { mutableStateOf("") }
        var wUrl by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showAddWeb = false },
            title = { Text("Add Website / WebView Source") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wName, onValueChange = { wName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = wUrl, onValueChange = { wUrl = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (wUrl.startsWith("http")) { onAddWebsite(wName.ifBlank { "Website" }, wUrl.trim()); showAddWeb = false }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddWeb = false }) { Text("Cancel") } }
        )
    }

    if (showAddServer) {
        var sName by remember { mutableStateOf("") }
        var sType by remember { mutableStateOf("Jellyfin") }
        var sUrl by remember { mutableStateOf("http://") }
        AlertDialog(
            onDismissRequest = { showAddServer = false },
            title = { Text("Add Self-Hosted Media Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Jellyfin", "Emby", "Plex", "Kavita", "Komga", "OPDS").forEach { tp ->
                            GlassPill(tp, sType == tp) { sType = tp }
                        }
                    }
                    OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Server Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sUrl, onValueChange = { sUrl = it }, label = { Text("Server URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (sUrl.startsWith("http")) {
                        onAddServer(MediaServerConfig("srv_${System.currentTimeMillis()}", sName.ifBlank { sType }, sType, sUrl.trim()))
                        showAddServer = false
                    }
                }) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { showAddServer = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DownloadsAndHistoryScreen(state: DayVerseState) {
    val t = LocalDayVerseTokens.current
    Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Downloads & History", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.downloads.isEmpty()) "No active offline downloads. Queue manga chapters (CBZ), anime episodes (HLS/MP4), or novel chapters (EPUB/HTML) from any source."
                else "${state.downloads.size} task(s) queued",
                fontSize = 12.sp,
                color = t.textMuted
            )
        }
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.history.isEmpty()) "No resume history yet." else "${state.history.size} history item(s)",
                fontSize = 12.sp,
                color = t.textMuted
            )
        }
    }
}

@Composable
private fun NovelReaderPreview(
    chapterIdx: Int,
    theme: NovelTheme,
    fontSize: Int,
    onChangeTheme: (NovelTheme) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val bg = when (theme) {
        NovelTheme.OLED -> Color.Black
        NovelTheme.DARK -> Color(0xFF10161D)
        NovelTheme.SEPIA -> Color(0xFFF5ECD7)
        NovelTheme.LIGHT -> Color(0xFFFAFAFA)
    }
    val fg = if (theme == NovelTheme.SEPIA || theme == NovelTheme.LIGHT) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    Column(modifier = Modifier.fillMaxSize().background(bg).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Chapter ${chapterIdx + 1}", fontWeight = FontWeight.Bold, color = fg, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NovelTheme.entries.forEach { nt -> GlassPill(nt.label, theme == nt) { onChangeTheme(nt) } }
        }
        AnimatedContent(
            targetState = chapterIdx,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f)
        ) { idx ->
            Text(
                "Day Verse flicker-free reader — Chapter ${idx + 1}.\n\nTheme-matched crossfade eliminates white flashes when switching chapters across OLED Black, Dark, Sepia, and Light modes. Load any LNReader JS plugin or local EPUB/TXT to read offline.",
                fontSize = fontSize.sp,
                lineHeight = (fontSize * 1.65f).sp,
                color = fg
            )
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onPrev, enabled = chapterIdx > 0) { Text("← Previous") }
            Button(onClick = onNext) { Text("Next →") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    state: DayVerseState,
    onUpdateSettings: ((com.raceanime.dayverse.core.model.AppSettings) -> com.raceanime.dayverse.core.model.AppSettings) -> Unit,
    onExportBackup: (Boolean) -> Unit,
    onImportBackup: (String) -> Unit
) {
    val t = LocalDayVerseTokens.current
    var includeJars by remember { mutableStateOf(true) }
    var pasteBackup by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme Palette", fontWeight = FontWeight.Bold, color = t.textPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePalette.entries.forEach { p ->
                        GlassPill(p.label, state.settings.palette == p) { onUpdateSettings { it.copy(palette = p) } }
                    }
                }
                Text("Glass Effects", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassMode.entries.forEach { gm ->
                        GlassPill(gm.label, state.settings.glassMode == gm) { onUpdateSettings { it.copy(glassMode = gm) } }
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup & Restore (*.dvbackup)", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Include local .jar extension metadata", fontSize = 12.sp, color = t.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = includeJars, onCheckedChange = { includeJars = it })
                }
                Button(onClick = { onExportBackup(includeJars) }) { Text("Export *.dvbackup") }
                OutlinedTextField(value = pasteBackup, onValueChange = { pasteBackup = it }, label = { Text("Paste *.dvbackup JSON to restore") }, modifier = Modifier.fillMaxWidth().height(96.dp))
                Button(onClick = { onImportBackup(pasteBackup) }, enabled = pasteBackup.isNotBlank()) { Text("Restore Backup") }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tracking & Sync", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Text("Ready for API tokens / OAuth: ${state.trackers.joinToString { it.service }}", fontSize = 12.sp, color = t.textMuted)
            }
        }
    }
}
