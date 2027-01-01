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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.data.DayVerseStore
import com.raceanime.dayverse.core.model.AppSettings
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
import com.raceanime.dayverse.extensions.ExtensionInstaller
import com.raceanime.dayverse.extensions.RepoFetcher
import com.raceanime.dayverse.extensions.RepoUrlNormalizer
import com.raceanime.dayverse.ui.components.GlassCard
import com.raceanime.dayverse.ui.components.GlassPill
import com.raceanime.dayverse.ui.components.SupportBadge
import com.raceanime.dayverse.ui.theme.DayVerseTheme
import com.raceanime.dayverse.ui.theme.LocalDayVerseTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DvTab(val label: String, val icon: ImageVector) {
    DISCOVER("Discover", Icons.Rounded.AutoAwesome),
    LIBRARY("Library", Icons.Rounded.CollectionsBookmark),
    BROWSE("Sources", Icons.Rounded.Explore),
    EXTENSIONS("Extensions", Icons.Rounded.Extension),
    DOWNLOADS("Queue", Icons.Rounded.Download),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

private enum class ExtSubTab(val label: String) {
    MANAGE("Manage"),
    REPOS("Repos"),
    AVAILABLE("Available"),
    INSTALLED("Installed"),
    CLONE("Clone")
}

@Composable
fun DayVerseApp(
    isDesktop: Boolean,
    store: DayVerseStore,
    storageDir: File = File(".").absoluteFile,
    sourceBridge: PlatformSourceBridge = object : PlatformSourceBridge {},
    onOpenInAppWebView: ((url: String, title: String) -> Unit)? = null,
    onPlayVideo: ((url: String, title: String, headers: Map<String, String>) -> Unit)? = null,
    onPickLocalJar: ((onStatus: (String) -> Unit) -> Unit)? = null,
    onExportText: ((fileName: String, content: String) -> Unit)? = null,
    onOpenExternal: ((String) -> Unit)? = null
) {
    var state by remember { mutableStateOf(store.load()) }
    var tab by remember { mutableStateOf(DvTab.EXTENSIONS) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var bannerIsError by remember { mutableStateOf(false) }
    var novelChapterIdx by remember { mutableIntStateOf(0) }
    var showNovelReader by remember { mutableStateOf(false) }
    var realNovelTitle by remember { mutableStateOf<String?>(null) }
    var realChapterTitle by remember { mutableStateOf<String?>(null) }
    var realChapterText by remember { mutableStateOf<String?>(null) }
    var activeExplorerSource by remember { mutableStateOf<ExtensionItem?>(null) }
    val installingProgress = remember { mutableStateMapOf<String, String>() }

    val scope = rememberCoroutineScope()
    val http = remember { HttpGateway() }
    val repoFetcher = remember { RepoFetcher(http) }
    val jsRuntime = remember { EmbeddedJsRuntime(http) }
    val installer = remember(storageDir) { ExtensionInstaller(http, storageDir) }

    fun showInfo(msg: String) { bannerIsError = false; statusBanner = msg }
    fun showErr(msg: String) { bannerIsError = true; statusBanner = msg }

    fun updateState(fn: (DayVerseState) -> DayVerseState) {
        val next = fn(state)
        state = next
        scope.launch(Dispatchers.IO) { runCatching { store.save(next) } }
    }

    DayVerseTheme(palette = state.settings.palette, glassMode = state.settings.glassMode) {
        val t = LocalDayVerseTokens.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(t.bgElevated, t.bg)))
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val wide = maxWidth >= 760.dp

            // Full-screen overlays (reader / in-app Source Explorer)
            if (showNovelReader) {
                NovelReaderPreview(
                    chapterIdx = novelChapterIdx,
                    customTitle = realNovelTitle,
                    customChapterTitle = realChapterTitle,
                    customBody = realChapterText,
                    theme = state.settings.novelTheme,
                    fontSize = state.settings.novelFontSize,
                    onChangeTheme = { nt -> updateState { it.copy(settings = it.settings.copy(novelTheme = nt)) } },
                    onPrev = { if (novelChapterIdx > 0) novelChapterIdx-- },
                    onNext = { novelChapterIdx++ },
                    onClose = {
                        showNovelReader = false
                        realNovelTitle = null; realChapterTitle = null; realChapterText = null
                    }
                )
                return@BoxWithConstraints
            }

            activeExplorerSource?.let { src ->
                SourceExplorerScreen(
                    source = src,
                    http = http,
                    jsRuntime = jsRuntime,
                    sourceBridge = sourceBridge,
                    onBack = { activeExplorerSource = null },
                    onOpenInAppWebView = onOpenInAppWebView,
                    onPlayVideo = onPlayVideo,
                    onOpenNovelContent = { novelT, chT, body ->
                        realNovelTitle = novelT
                        realChapterTitle = chT
                        realChapterText = body
                        showNovelReader = true
                    },
                    onOpenExternal = onOpenExternal
                )
                return@BoxWithConstraints
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (wide) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(92.dp)
                            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(t.glassFill)
                            .border(1.dp, t.glassBorder, RoundedCornerShape(24.dp))
                            .padding(vertical = 14.dp)
                    ) {
                        Text("DV", fontWeight = FontWeight.Black, fontSize = 18.sp, color = t.accent)
                        Spacer(Modifier.height(6.dp))
                        DvTab.entries.forEach { item ->
                            val sel = tab == item
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) t.accentSoft else Color.Transparent)
                                    .clickable { tab = item }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(item.icon, item.label, tint = if (sel) t.accent else t.textMuted, modifier = Modifier.size(22.dp))
                                Text(item.label, fontSize = 10.sp, color = if (sel) t.accent else t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Edge-to-edge safe top banner (below status bar!)
                    statusBanner?.let { msg ->
                        val bgCol = if (bannerIsError) t.danger.copy(alpha = 0.16f) else t.accentSoft
                        val fgCol = if (bannerIsError) t.danger else t.accent
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bgCol)
                                .border(1.dp, fgCol.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(msg, fontSize = 12.sp, color = fgCol, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { statusBanner = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, "Dismiss", tint = fgCol, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Clean non-overlapping tab container with clipToBounds
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier.fillMaxSize().background(Color.Transparent)
                        ) { active ->
                            when (active) {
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
                                    onOpenSource = { src -> activeExplorerSource = src },
                                    onTogglePin = { id -> updateState { store.togglePin(it, id) } },
                                    onOpenExternal = onOpenExternal
                                )
                                DvTab.EXTENSIONS -> ExtensionsHubScreen(
                                    state = state,
                                    isDesktop = isDesktop,
                                    installingProgress = installingProgress,
                                    onAddRepo = { rawInput, name, engine ->
                                        val norm = RepoUrlNormalizer.normalize(rawInput, engine, state.settings.shortCodeResolverUrl)
                                        val repo = ExtensionRepo(
                                            id = "repo_${System.currentTimeMillis()}",
                                            name = name.ifBlank {
                                                if (norm.usedShortCode) "Code: $rawInput"
                                                else norm.candidateUrl.substringAfter("://").substringBefore('/').ifBlank { engine.displayName }
                                            },
                                            url = norm.candidateUrl,
                                            originalInput = rawInput.trim(),
                                            resolvedUrl = norm.candidateUrl,
                                            engine = engine
                                        )
                                        updateState { it.copy(repos = it.repos + repo) }
                                        scope.launch {
                                            showInfo("Fetching ${repo.name}…")
                                            val res = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    repoFetcher.fetchRepo(repo, state.settings.shortCodeResolverUrl)
                                                }
                                            }.getOrElse { err ->
                                                com.raceanime.dayverse.extensions.RepoFetchResult(
                                                    emptyList(),
                                                    error = "Unexpected fetch error: ${err.message}",
                                                    debugLog = err.stackTraceToString().take(800)
                                                )
                                            }
                                            updateState { cur ->
                                                val updatedRepos = cur.repos.map {
                                                    if (it.id == repo.id) it.copy(
                                                        url = res.resolvedUrl.ifBlank { it.url },
                                                        resolvedUrl = res.resolvedUrl.ifBlank { it.resolvedUrl },
                                                        extensionCount = res.extensions.size,
                                                        rawParsedCount = res.rawParsedCount,
                                                        lastHttpStatus = res.httpStatus,
                                                        lastContentType = res.contentType,
                                                        lastRefreshedAt = System.currentTimeMillis(),
                                                        lastError = res.error,
                                                        debugLog = res.debugLog
                                                    ) else it
                                                }
                                                val byId = cur.extensions.associateBy { it.id }.toMutableMap()
                                                res.extensions.forEach { fresh ->
                                                    val prev = byId[fresh.id]
                                                    if (prev == null || !prev.installed) byId[fresh.id] = fresh
                                                    else byId[fresh.id] = prev.copy(availableVersion = if (prev.version != fresh.version) fresh.version else null)
                                                }
                                                cur.copy(repos = updatedRepos, extensions = byId.values.toList())
                                            }
                                            if (res.error != null) showErr("${repo.name}: ${res.error}")
                                            else showInfo("Fetched ${res.extensions.size} available extension(s) from ${repo.name}")
                                        }
                                    },
                                    onRefreshRepo = { repo ->
                                        scope.launch {
                                            showInfo("Refreshing ${repo.name}…")
                                            val res = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    repoFetcher.fetchRepo(repo, state.settings.shortCodeResolverUrl)
                                                }
                                            }.getOrElse { err ->
                                                com.raceanime.dayverse.extensions.RepoFetchResult(
                                                    emptyList(),
                                                    error = "Unexpected refresh error: ${err.message}",
                                                    debugLog = err.stackTraceToString().take(800)
                                                )
                                            }
                                            updateState { cur ->
                                                val updatedRepos = cur.repos.map {
                                                    if (it.id == repo.id) it.copy(
                                                        url = res.resolvedUrl.ifBlank { it.url },
                                                        resolvedUrl = res.resolvedUrl.ifBlank { it.resolvedUrl },
                                                        extensionCount = res.extensions.size,
                                                        rawParsedCount = res.rawParsedCount,
                                                        lastHttpStatus = res.httpStatus,
                                                        lastContentType = res.contentType,
                                                        lastRefreshedAt = System.currentTimeMillis(),
                                                        lastError = res.error,
                                                        debugLog = res.debugLog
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
                                            if (res.error != null) showErr("${repo.name}: ${res.error}")
                                            else showInfo("Refreshed ${repo.name}: ${res.extensions.size} extension(s)")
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
                                    onInstallExtension = { ext ->
                                        if (installingProgress.containsKey(ext.id)) return@ExtensionsHubScreen
                                        installingProgress[ext.id] = "Starting…"
                                        scope.launch {
                                            val res = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    installer.install(ext) { done, total ->
                                                        val label = if (total > 0) "${(done * 100 / total)}%" else ExtensionInstaller.formatBytes(done)
                                                        installingProgress[ext.id] = label
                                                    }
                                                }
                                            }.getOrElse { err ->
                                                com.raceanime.dayverse.extensions.ExtensionInstallResult(
                                                    ok = false,
                                                    error = err.message ?: err::class.simpleName ?: "Install crash prevented"
                                                )
                                            }
                                            installingProgress.remove(ext.id)
                                            val installedItem = res.item
                                            if (res.ok && installedItem != null) {
                                                updateState { cur ->
                                                    cur.copy(extensions = cur.extensions.map { if (it.id == ext.id) installedItem else it })
                                                }
                                                showInfo("Installed ${ext.name} (${ExtensionInstaller.formatBytes(res.bytes)})")
                                            } else {
                                                showErr("Install failed (${ext.name}): ${res.error}")
                                            }
                                        }
                                    },
                                    onUninstallExtension = { ext ->
                                        val cleaned = installer.uninstall(ext)
                                        updateState { cur ->
                                            if (ext.repoId == null) cur.copy(extensions = cur.extensions.filterNot { it.id == ext.id })
                                            else cur.copy(extensions = cur.extensions.map { if (it.id == ext.id) cleaned else it })
                                        }
                                        showInfo("Uninstalled ${ext.name}")
                                    },
                                    onToggleEnable = { extId ->
                                        updateState { cur ->
                                            cur.copy(extensions = cur.extensions.map { if (it.id == extId) it.copy(enabled = !it.enabled) else it })
                                        }
                                    },
                                    onImportLocalJar = {
                                        if (onPickLocalJar != null) {
                                            runCatching {
                                                onPickLocalJar { msg ->
                                                    state = store.load()
                                                    showInfo(msg)
                                                }
                                            }.onFailure { showErr("JAR picker error: ${it.message}") }
                                        } else {
                                            showErr("File picker unavailable on this target.")
                                        }
                                    },
                                    onTestJsRuntime = {
                                        scope.launch {
                                            val res = runCatching {
                                                withContext(Dispatchers.Default) { jsRuntime.verifyExportUnwrap() }
                                            }.getOrElse { com.raceanime.dayverse.extensions.JsRunResult(false, error = it.message) }
                                            if (res.ok) showInfo("LNReader JS Runtime OK: ${res.value}")
                                            else showErr("JS Runtime error: ${res.error}")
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
                                            trusted = true,
                                            notes = "Direct website source"
                                        )
                                        updateState { store.upsertExtension(it, item) }
                                        showInfo("Added website source: $name")
                                    },
                                    onExportRepoPack = {
                                        val json = store.exportRepoPack(state.repos)
                                        onExportText?.invoke("dayverse-repos.json", json)
                                        showInfo("Exported ${state.repos.size} repo(s) pack")
                                    },
                                    onImportRepoPack = { raw ->
                                        store.importRepoPack(state.repos, raw).onSuccess { merged ->
                                            updateState { it.copy(repos = merged) }
                                            showInfo("Cloned repos! Total: ${merged.size}")
                                        }.onFailure { showErr("Invalid repo pack JSON: ${it.message}") }
                                    }
                                )
                                DvTab.DOWNLOADS -> DownloadsAndHistoryScreen(state)
                                DvTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onUpdateSettings = { fn -> updateState { it.copy(settings = fn(it.settings)) } },
                                    onExportBackup = { includeJars ->
                                        val payload = store.exportBackup(state, includeLocalJars = includeJars)
                                        onExportText?.invoke("dayverse-backup.dvbackup", payload)
                                        showInfo("Backup exported (*.dvbackup)")
                                    },
                                    onImportBackup = { raw ->
                                        store.importBackup(raw).onSuccess { restored ->
                                            updateState { restored }
                                            showInfo("Backup restored cleanly!")
                                        }.onFailure { showErr("Backup import failed: ${it.message}") }
                                    }
                                )
                            }
                        }
                    }

                    if (!wide) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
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
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Text("Day Verse", fontSize = 24.sp, fontWeight = FontWeight.Black, color = t.textPrimary, maxLines = 1)
        Text("Unified Manga · Anime · Novels · Addons · Local JAR", fontSize = 12.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            GlassPill("Extensions (${state.extensions.count { it.installed }})", false, onClick = onGoExtensions)
            GlassPill("Sources (${pinned.size} pinned)", false, onClick = onGoSources)
            GlassPill("Reader Demo", true, onClick = onOpenReader)
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Real Repo Parsing & Honest Status", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Text(
                    "Verified parsers: CloudStream (repo.json → pluginLists), SkyStream (mega_repo → repos → pluginLists), Tachiyomi/Mihon & Aniyomi (index.min.json), LNReader (plugins.json), and Stremio (manifest.json). Unimplemented adapters are clearly marked Parser Pending.",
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
    val items = state.library.filter { filter == null || it.mediaType == filter }.distinctBy { it.id }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Library (${items.size})", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            GlassPill("All", filter == null) { filter = null }
            MediaType.entries.forEach { mt -> GlassPill(mt.label, filter == mt) { filter = mt } }
        }
        if (items.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenReader) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Your library is empty", fontWeight = FontWeight.Bold, color = t.textPrimary)
                    Text("Install extensions from Extensions → Available, or tap here to test the flicker-free Novel Reader.", fontSize = 12.sp, color = t.textMuted)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { m ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${m.mediaType.label} · ${m.sourceName}", fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    onOpenSource: (ExtensionItem) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenExternal: ((String) -> Unit)?
) {
    val t = LocalDayVerseTokens.current
    var query by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf<MediaType?>(null) }
    val installed = state.extensions
        .filter { it.installed && it.enabled }
        .filter { scopeFilter == null || it.engine.mediaType == scopeFilter }
        .filter { query.isBlank() || it.name.contains(query, true) || it.engine.displayName.contains(query, true) }
        .distinctBy { it.id }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Browse Sources", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search installed sources…") },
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
                Text("No installed sources yet. Download an extension in Extensions → Available (0 Installed until verified on disk).", fontSize = 12.sp, color = t.textMuted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(installed.sortedByDescending { it.pinned }, key = { it.id }) { ext ->
                    val sup = if (isDesktop) ext.engine.desktopSupport else ext.engine.androidSupport
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenSource(ext) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ext.name, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${ext.engine.displayName} · ${ext.lang.uppercase()} · v${ext.version}", fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            SupportBadge(sup.badge, t.accent)
                            if (ext.baseUrl.startsWith("http") && onOpenExternal != null) {
                                IconButton(onClick = { onOpenExternal(ext.baseUrl) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.OpenInBrowser, "Open external", tint = t.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { onTogglePin(ext.id) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.PushPin, "Pin", tint = if (ext.pinned) t.accent else t.textMuted, modifier = Modifier.size(18.dp))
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
    installingProgress: Map<String, String>,
    onAddRepo: (rawInput: String, name: String, engine: EngineKind) -> Unit,
    onRefreshRepo: (ExtensionRepo) -> Unit,
    onDeleteRepo: (String) -> Unit,
    onInstallExtension: (ExtensionItem) -> Unit,
    onUninstallExtension: (ExtensionItem) -> Unit,
    onToggleEnable: (String) -> Unit,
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
    var preselectEngine by remember { mutableStateOf(EngineKind.CLOUDSTREAM) }
    var showJarWarn by remember { mutableStateOf(false) }
    var showAddWeb by remember { mutableStateOf(false) }
    var showAddServer by remember { mutableStateOf(false) }
    var debugRepoDialog by remember { mutableStateOf<ExtensionRepo?>(null) }
    var cloneJson by remember { mutableStateOf("") }

    val installedCount = state.extensions.count { it.installed }
    val enabledCount = state.extensions.count { it.installed && it.enabled }
    val availableCount = state.extensions.count { !it.installed }
    val repoCount = state.repos.size

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + compact wrap-safe counters
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Extensions Hub", fontSize = 22.sp, fontWeight = FontWeight.Black, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (isDesktop) "Desktop x64 Runtime" else "Android Multi-ABI Runtime", fontSize = 11.sp, color = t.textMuted, maxLines = 1)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SupportBadge("$installedCount Installed", t.accent)
                SupportBadge("$enabledCount Enabled", t.success)
                SupportBadge("$repoCount Repos", t.warning)
            }
        }

        // Sub-tabs: Manage / Repos / Available / Installed / Clone
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            ExtSubTab.entries.forEach { st ->
                val lbl = when (st) {
                    ExtSubTab.AVAILABLE -> "Available ($availableCount)"
                    ExtSubTab.INSTALLED -> "Installed ($installedCount)"
                    ExtSubTab.REPOS -> "Repos ($repoCount)"
                    else -> st.label
                }
                GlassPill(lbl, subTab == st) { subTab = st }
            }
            GlassPill("Import .jar", false) { showJarWarn = true }
            GlassPill("Test JS", false, onClick = onTestJsRuntime)
        }

        // Live filter + lang selector
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = filterText,
                onValueChange = { filterText = it },
                placeholder = { Text("Filter engines, repos & extensions…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            GlassPill("Lang: ${selectedLang.uppercase()}", false) {
                selectedLang = when (selectedLang) {
                    "all" -> "en"
                    "en" -> "hi"
                    "hi" -> "ja"
                    else -> "all"
                }
            }
        }

        when (subTab) {
            ExtSubTab.MANAGE -> {
                val engines = EngineKind.entries.filter {
                    it.id !in setOf("local_jar", "scraper", "iptv", "media_server", "website") &&
                        (filterText.isBlank() || it.displayName.contains(filterText, true) || it.repoFormat.contains(filterText, true))
                }.distinctBy { it.id }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp), modifier = Modifier.weight(1f)) {
                    item {
                        Text("SUPPORTED ENGINES (${engines.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.textMuted)
                    }
                    items(engines, key = { it.id }) { eng ->
                        val sup = if (isDesktop) eng.desktopSupport else eng.androidSupport
                        val count = state.repos.count { it.engine == eng }
                        val badgeColor = when {
                            !eng.hasRealParser -> t.warning
                            sup.badge.contains("only") -> t.warning
                            else -> t.accent
                        }
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { preselectEngine = eng; showAddRepo = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(eng.displayName, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${eng.mediaType.label} · ${eng.repoFormat} · $count repo(s)", fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SupportBadge(if (eng.hasRealParser) sup.badge else "Parser Pending", badgeColor)
                                Icon(Icons.Rounded.Add, "Add repo", tint = t.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("UTILITY TOOLS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = t.textMuted)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPill("Import Local .jar", false) { showJarWarn = true }
                            GlassPill("Refresh All Repos", false) { state.repos.filter { it.enabled }.forEach(onRefreshRepo) }
                            GlassPill("Media Servers (${state.mediaServers.size})", false) { showAddServer = true }
                            GlassPill("Add Website", false) { showAddWeb = true }
                        }
                    }
                }
            }

            ExtSubTab.REPOS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showAddRepo = true }) { Text("Add Repo URL / Short Code") }
                }
                val repos = state.repos
                    .filter { filterText.isBlank() || it.name.contains(filterText, true) || it.url.contains(filterText, true) || it.originalInput.contains(filterText, true) }
                    .distinctBy { it.id }

                if (repos.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No repositories added yet. Tap 'Add Repo URL / Short Code' to add a CloudStream, SkyStream, Mihon, Aniyomi, LNReader, or Stremio repo.", fontSize = 12.sp, color = t.textMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(repos, key = { it.id }) { repo ->
                            val statusColor = when {
                                repo.lastError != null && repo.extensionCount == 0 -> t.danger
                                repo.lastHttpStatus in 200..299 && repo.extensionCount > 0 -> t.success
                                else -> t.warning
                            }
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${repo.name} · ${repo.engine.displayName}", fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val inputLine = if (repo.originalInput.isNotBlank() && repo.originalInput != repo.resolvedUrl) {
                                                "Input: ${repo.originalInput} → ${repo.resolvedUrl.ifBlank { repo.url }}"
                                            } else repo.resolvedUrl.ifBlank { repo.url }
                                            Text(inputLine, fontSize = 10.sp, color = t.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        SupportBadge("${repo.extensionCount} ext", statusColor)
                                        IconButton(onClick = { debugRepoDialog = repo }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.BugReport, "View Debug Log", tint = t.textMuted, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onRefreshRepo(repo) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.Refresh, "Refresh", tint = t.accent, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteRepo(repo.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.Delete, "Delete", tint = t.danger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val httpLabel = if (repo.lastHttpStatus > 0) "HTTP ${repo.lastHttpStatus}" else "Pending"
                                        SupportBadge(httpLabel, statusColor)
                                        Text("Parsed: ${repo.rawParsedCount} · Saved: ${repo.extensionCount}", fontSize = 10.sp, color = t.textMuted)
                                        Spacer(Modifier.weight(1f))
                                        Text("View Debug Log", fontSize = 10.sp, color = t.accent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { debugRepoDialog = repo })
                                    }
                                    repo.lastError?.let {
                                        Text(it, fontSize = 11.sp, color = t.danger, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ExtSubTab.AVAILABLE -> {
                val list = state.extensions
                    .filter { !it.installed }
                    .filter { selectedLang == "all" || it.lang.equals(selectedLang, true) || it.lang == "all" }
                    .filter { filterText.isBlank() || it.name.contains(filterText, true) || it.engine.displayName.contains(filterText, true) }
                    .distinctBy { it.id }

                if (list.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No uninstalled extensions available yet. Add and refresh a supported repo in the Repos tab.", fontSize = 12.sp, color = t.textMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(list, key = { it.id }) { ext ->
                            val prog = installingProgress[ext.id]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ext.name, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${ext.engine.displayName} · v${ext.version} · ${ext.lang.uppercase()}", fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (ext.notes.isNotBlank()) {
                                            Text(ext.notes, fontSize = 10.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (prog != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = t.accent)
                                            Text(prog, fontSize = 10.sp, color = t.accent)
                                        }
                                    } else {
                                        GlassPill("Install", selected = true) { onInstallExtension(ext) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ExtSubTab.INSTALLED -> {
                val list = state.extensions
                    .filter { it.installed }
                    .filter { selectedLang == "all" || it.lang.equals(selectedLang, true) || it.lang == "all" }
                    .filter { filterText.isBlank() || it.name.contains(filterText, true) || it.engine.displayName.contains(filterText, true) }
                    .distinctBy { it.id }

                if (list.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("0 Installed. Download an extension from the Available tab (or import a local .jar / add a website) — only verified local packages appear here.", fontSize = 12.sp, color = t.textMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(list, key = { it.id }) { ext ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ext.name, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${ext.engine.displayName} · v${ext.version} · ${ext.lang.uppercase()}", fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (ext.notes.isNotBlank()) Text(ext.notes, fontSize = 10.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Switch(checked = ext.enabled, onCheckedChange = { onToggleEnable(ext.id) })
                                    GlassPill("Remove", selected = false) { onUninstallExtension(ext) }
                                }
                            }
                        }
                    }
                }
            }

            ExtSubTab.CLONE -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Clone / Migrate Repo Pack", fontWeight = FontWeight.Bold, color = t.textPrimary)
                            Text("Export or paste a shareable JSON repo pack to clone your extension setup across Android & Desktop.", fontSize = 12.sp, color = t.textMuted)
                            Button(onClick = onExportRepoPack) { Text("Export Repo Pack") }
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

    debugRepoDialog?.let { repo ->
        AlertDialog(
            onDismissRequest = { debugRepoDialog = null },
            title = { Text("Debug Log: ${repo.name}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        repo.debugLog.ifBlank { "No fetch log recorded yet. Tap Refresh to inspect HTTP status & response body." },
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = t.textPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { onRefreshRepo(repo); debugRepoDialog = null }) { Text("Refresh Now") }
            },
            dismissButton = { TextButton(onClick = { debugRepoDialog = null }) { Text("Close") } }
        )
    }

    if (showJarWarn) {
        AlertDialog(
            onDismissRequest = { showJarWarn = false },
            title = { Text("Import Local .jar Extension") },
            text = { Text("Third-party .jar parsers execute untrusted code. Only import files you trust.\n\nDesktop uses isolated URLClassLoader. Android loads DEX-packaged JARs from read-only app-private storage.") },
            confirmButton = { TextButton(onClick = { showJarWarn = false; onImportLocalJar() }) { Text("I Trust — Pick .jar") } },
            dismissButton = { TextButton(onClick = { showJarWarn = false }) { Text("Cancel") } }
        )
    }

    if (showAddRepo) {
        var rName by remember { mutableStateOf("") }
        var rInput by remember { mutableStateOf("") }
        var rEng by remember(preselectEngine) { mutableStateOf(preselectEngine) }
        AlertDialog(
            onDismissRequest = { showAddRepo = false },
            title = { Text("Add Repo URL or Short Code") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Repo Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = rInput,
                        onValueChange = { rInput = it },
                        label = { Text("URL, cloudstreamrepo://, or short code") },
                        placeholder = { Text("e.g. hex or https://…/repo.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Short codes resolve via Settings → Short-Code Resolver (${state.settings.shortCodeResolverUrl}). GitHub blob URLs & stremio:// normalize automatically.",
                        fontSize = 10.sp,
                        color = t.textMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        EngineKind.entries.filter { it.id !in setOf("local_jar", "website") }.forEach { e ->
                            val lbl = if (e.hasRealParser) e.displayName else "${e.displayName} *"
                            GlassPill(lbl, rEng == e) { rEng = e }
                        }
                    }
                    if (!rEng.hasRealParser) {
                        Text("* Parser Pending: ${rEng.displayName} does not yet have a dedicated manifest parser.", fontSize = 10.sp, color = t.warning)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (rInput.isNotBlank()) {
                        onAddRepo(rInput.trim(), rName.trim(), rEng)
                        showAddRepo = false
                        subTab = ExtSubTab.REPOS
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
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Downloads & History", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.downloads.isEmpty()) "No active offline downloads."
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
    customTitle: String? = null,
    customChapterTitle: String? = null,
    customBody: String? = null,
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
            Column(modifier = Modifier.weight(1f)) {
                Text(customChapterTitle ?: "Chapter ${chapterIdx + 1}", fontWeight = FontWeight.Bold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!customTitle.isNullOrBlank()) Text(customTitle, fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
            }
            TextButton(onClick = onClose) { Text("Close") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            NovelTheme.entries.forEach { nt -> GlassPill(nt.label, theme == nt) { onChangeTheme(nt) } }
        }
        AnimatedContent(
            targetState = customBody ?: chapterIdx.toString(),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f)
        ) { _ ->
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Text(
                    customBody ?: "Day Verse flicker-free reader — Chapter ${chapterIdx + 1}.\n\nTheme-matched crossfade eliminates white flashes across OLED Black, Dark, Sepia, and Light modes. Load any LNReader JS plugin to read real chapters here.",
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.65f).sp,
                    color = fg
                )
            }
        }
        if (customBody == null) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onPrev, enabled = chapterIdx > 0) { Text("← Previous") }
                Button(onClick = onNext) { Text("Next →") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    state: DayVerseState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onExportBackup: (Boolean) -> Unit,
    onImportBackup: (String) -> Unit
) {
    val t = LocalDayVerseTokens.current
    var includeJars by remember { mutableStateOf(true) }
    var pasteBackup by remember { mutableStateOf("") }
    var resolverText by remember(state.settings.shortCodeResolverUrl) { mutableStateOf(state.settings.shortCodeResolverUrl) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Short-Code Resolver Base URL", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Text("Used when you enter a plain short code (e.g. 'megarepo') in Extensions → Repos → Add Repo.", fontSize = 11.sp, color = t.textMuted)
                OutlinedTextField(
                    value = resolverText,
                    onValueChange = { resolverText = it },
                    label = { Text("Resolver URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = {
                    val trimmed = resolverText.trim().let { if (it.endsWith("/")) it else "$it/" }
                    onUpdateSettings { it.copy(shortCodeResolverUrl = trimmed) }
                }) { Text("Save Resolver URL") }
            }
        }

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
    }
}
