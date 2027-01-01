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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateMapOf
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
import com.raceanime.dayverse.core.model.DebridConfig
import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.core.model.ExtensionRepo
import com.raceanime.dayverse.core.model.GlassMode
import com.raceanime.dayverse.core.model.IptvPlaylist
import com.raceanime.dayverse.core.model.MangaReadMode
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
import com.raceanime.dayverse.ui.components.MenuRowItem
import com.raceanime.dayverse.ui.components.ScallopedIconBadge
import com.raceanime.dayverse.ui.components.SegmentedPillBar
import com.raceanime.dayverse.ui.components.StatCounterBox
import com.raceanime.dayverse.ui.components.SupportBadge
import com.raceanime.dayverse.ui.screens.GlobalSearchScreen
import com.raceanime.dayverse.ui.screens.HomeScreen
import com.raceanime.dayverse.ui.screens.IptvPlayerScreen
import com.raceanime.dayverse.ui.screens.MangaAndNovelsHubScreen
import com.raceanime.dayverse.ui.screens.MangaReaderScreen
import com.raceanime.dayverse.ui.screens.MyStuffScreen
import com.raceanime.dayverse.ui.screens.NovelReaderScreen
import com.raceanime.dayverse.ui.screens.ScheduleScreen
import com.raceanime.dayverse.ui.theme.DayVerseTheme
import com.raceanime.dayverse.ui.theme.LocalDayVerseTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DvTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    SCHEDULE("Schedule", Icons.Rounded.CalendarMonth),
    SEARCH("Search", Icons.Rounded.Search),
    MY_STUFF("My Stuff", Icons.Rounded.VideoLibrary),
    MANGA("Manga", Icons.Rounded.AutoStories),
    EXTENSIONS("Extensions", Icons.Rounded.Extension),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

private enum class ExtSubTab(val label: String) {
    MANAGE("Manage"),
    REPOS("Repos"),
    AVAILABLE("Avail"),
    INSTALLED("Installed"),
    CLONE("Clone")
}

private data class ActiveMangaState(
    val mangaTitle: String,
    val chapterTitle: String,
    val pages: List<String>
)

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
    var tab by remember { mutableStateOf(DvTab.HOME) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var bannerIsError by remember { mutableStateOf(false) }

    // Fullscreen overlays
    var novelChapterIdx by remember { mutableIntStateOf(0) }
    var showNovelReader by remember { mutableStateOf(false) }
    var realNovelTitle by remember { mutableStateOf<String?>(null) }
    var realChapterTitle by remember { mutableStateOf<String?>(null) }
    var realChapterText by remember { mutableStateOf<String?>(null) }
    var activeManga by remember { mutableStateOf<ActiveMangaState?>(null) }
    var activeExplorerSource by remember { mutableStateOf<ExtensionItem?>(null) }
    var activeScraperRule by remember { mutableStateOf<ScraperRule?>(null) }
    var activeIptvPlaylist by remember { mutableStateOf<IptvPlaylist?>(null) }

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

            // --- Fullscreen overlays ---
            activeManga?.let { mg ->
                MangaReaderScreen(
                    mangaTitle = mg.mangaTitle,
                    chapterTitle = mg.chapterTitle,
                    pages = mg.pages,
                    readMode = state.settings.mangaReadMode,
                    http = http,
                    onChangeReadMode = { mode -> updateState { it.copy(settings = it.settings.copy(mangaReadMode = mode)) } },
                    onClose = { activeManga = null }
                )
                return@BoxWithConstraints
            }

            if (showNovelReader) {
                NovelReaderScreen(
                    chapterIdx = novelChapterIdx,
                    customTitle = realNovelTitle,
                    customChapterTitle = realChapterTitle,
                    customBody = realChapterText,
                    theme = state.settings.novelTheme,
                    fontSize = state.settings.novelFontSize,
                    lineHeight = state.settings.novelLineHeight,
                    marginDp = state.settings.novelMarginDp,
                    onChangeTheme = { nt -> updateState { it.copy(settings = it.settings.copy(novelTheme = nt)) } },
                    onChangeFontSize = { fs -> updateState { it.copy(settings = it.settings.copy(novelFontSize = fs)) } },
                    onPrev = { if (novelChapterIdx > 0) novelChapterIdx-- },
                    onNext = { novelChapterIdx++ },
                    onClose = {
                        showNovelReader = false
                        realNovelTitle = null; realChapterTitle = null; realChapterText = null
                    }
                )
                return@BoxWithConstraints
            }

            activeIptvPlaylist?.let { pl ->
                IptvPlayerScreen(
                    playlist = pl,
                    http = http,
                    onPlayStream = { url, title, hdrs -> onPlayVideo?.invoke(url, title, hdrs) },
                    onChannelCountUpdated = { count ->
                        updateState { cur ->
                            cur.copy(iptvPlaylists = cur.iptvPlaylists.map { if (it.id == pl.id) it.copy(channelCount = count) else it })
                        }
                    },
                    onBack = { activeIptvPlaylist = null }
                )
                return@BoxWithConstraints
            }

            activeExplorerSource?.let { src ->
                SourceExplorerScreen(
                    source = src,
                    scraperRule = activeScraperRule,
                    http = http,
                    jsRuntime = jsRuntime,
                    sourceBridge = sourceBridge,
                    isInLibrary = { id -> state.library.any { it.id == id } },
                    onToggleLibrary = { item ->
                        updateState { cur ->
                            val exists = cur.library.any { it.id == item.id }
                            if (exists) {
                                showInfo("Removed '${item.title}' from Library")
                                cur.copy(library = cur.library.filterNot { it.id == item.id })
                            } else {
                                showInfo("Saved '${item.title}' to Library")
                                cur.copy(library = listOf(item.copy(inLibrary = true)) + cur.library)
                            }
                        }
                    },
                    onRecordHistory = { entry ->
                        updateState { cur ->
                            val filtered = cur.history.filterNot { it.mediaId == entry.mediaId }
                            cur.copy(history = (listOf(entry) + filtered).take(60))
                        }
                    },
                    onQueueDownload = { task ->
                        updateState { cur -> cur.copy(downloads = listOf(task) + cur.downloads) }
                        showInfo("Queued '${task.unitTitle}' for download")
                    },
                    onBack = { activeExplorerSource = null; activeScraperRule = null },
                    onOpenInAppWebView = onOpenInAppWebView,
                    onPlayVideo = onPlayVideo,
                    onOpenNovelContent = { novelT, chT, body ->
                        realNovelTitle = novelT
                        realChapterTitle = chT
                        realChapterText = body
                        showNovelReader = true
                    },
                    onOpenMangaPages = { mt, ct, pages ->
                        activeManga = ActiveMangaState(mt, ct, pages)
                    },
                    onOpenExternal = onOpenExternal
                )
                return@BoxWithConstraints
            }

            // --- Main Shell ---
            Row(modifier = Modifier.fillMaxSize()) {
                if (wide) {
                    // Tablet / Desktop expressive navigation rail
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(88.dp)
                            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(t.cardBg)
                            .border(1.dp, t.glassBorder, RoundedCornerShape(26.dp))
                            .padding(vertical = 14.dp)
                    ) {
                        ScallopedIconBadge(Icons.Rounded.AutoAwesome, size = 40.dp, iconSize = 18.dp)
                        Spacer(Modifier.height(6.dp))
                        DvTab.entries.forEach { item ->
                            val sel = tab == item
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (sel) t.pillActiveBg else Color.Transparent)
                                    .clickable { tab = item }
                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                            ) {
                                Icon(item.icon, item.label, tint = if (sel) t.pillActiveFg else t.textMuted, modifier = Modifier.size(20.dp))
                                Text(item.label, fontSize = 9.sp, color = if (sel) t.pillActiveFg else t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Safe top status banner
                    statusBanner?.let { msg ->
                        val bgCol = if (bannerIsError) t.danger.copy(alpha = 0.16f) else t.pillActiveBg.copy(alpha = 0.85f)
                        val fgCol = if (bannerIsError) t.danger else t.pillActiveFg
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bgCol)
                                .border(1.dp, fgCol.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(msg, fontSize = 12.sp, color = fgCol, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { statusBanner = null }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Rounded.Close, "Dismiss", tint = fgCol, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Active tab content
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier.fillMaxSize()
                        ) { active ->
                            when (active) {
                                DvTab.HOME -> HomeScreen(
                                    state = state,
                                    http = http,
                                    jsRuntime = jsRuntime,
                                    sourceBridge = sourceBridge,
                                    onOpenSource = { src -> activeScraperRule = null; activeExplorerSource = src },
                                    onOpenReaderDemo = { showNovelReader = true },
                                    onGoExtensions = { tab = DvTab.EXTENSIONS },
                                    onGoSearch = { tab = DvTab.SEARCH },
                                    onGoManga = { tab = DvTab.MANGA },
                                    onDismissHistory = { id -> updateState { it.copy(history = it.history.filterNot { h -> h.id == id }) } },
                                    onOpenHistory = { h ->
                                        val src = state.extensions.firstOrNull { it.id == h.sourceId }
                                        if (src != null) { activeScraperRule = null; activeExplorerSource = src }
                                        else tab = DvTab.MY_STUFF
                                    },
                                    onOpenLibraryItem = { m ->
                                        val src = state.extensions.firstOrNull { it.id == m.sourceId }
                                        if (src != null) { activeScraperRule = null; activeExplorerSource = src }
                                        else tab = DvTab.MY_STUFF
                                    }
                                )

                                DvTab.SCHEDULE -> ScheduleScreen(
                                    state = state,
                                    http = http,
                                    onOpenLibraryItem = { m ->
                                        state.extensions.firstOrNull { it.id == m.sourceId }?.let { activeExplorerSource = it }
                                    },
                                    onGoExtensions = { tab = DvTab.EXTENSIONS }
                                )

                                DvTab.SEARCH -> GlobalSearchScreen(
                                    state = state,
                                    http = http,
                                    jsRuntime = jsRuntime,
                                    sourceBridge = sourceBridge,
                                    onAddRecentSearch = { q ->
                                        updateState { cur -> cur.copy(recentSearches = (listOf(q) + cur.recentSearches.filterNot { it.equals(q, true) }).take(15)) }
                                    },
                                    onClearRecentSearches = { updateState { it.copy(recentSearches = emptyList()) } },
                                    onOpenSource = { src -> activeScraperRule = null; activeExplorerSource = src },
                                    onOpenLibraryItem = { m ->
                                        state.extensions.firstOrNull { it.id == m.sourceId }?.let { activeExplorerSource = it }
                                    }
                                )

                                DvTab.MY_STUFF -> MyStuffScreen(
                                    state = state,
                                    http = http,
                                    onGoBrowse = { tab = DvTab.HOME },
                                    onGoManga = { tab = DvTab.MANGA },
                                    onOpenLibraryItem = { m ->
                                        val src = state.extensions.firstOrNull { it.id == m.sourceId }
                                        if (src != null) { activeScraperRule = null; activeExplorerSource = src }
                                        else showInfo("Install '${m.sourceName}' to open live updates")
                                    },
                                    onRemoveLibraryItem = { id -> updateState { it.copy(library = it.library.filterNot { m -> m.id == id }) } },
                                    onOpenHistory = { h ->
                                        val src = state.extensions.firstOrNull { it.id == h.sourceId }
                                        if (src != null) { activeScraperRule = null; activeExplorerSource = src }
                                    },
                                    onDeleteHistory = { id -> updateState { it.copy(history = it.history.filterNot { h -> h.id == id }) } },
                                    onClearHistory = { updateState { it.copy(history = emptyList()) } },
                                    onDeleteDownload = { id -> updateState { it.copy(downloads = it.downloads.filterNot { d -> d.id == id }) } },
                                    onUpdateTracker = { updated ->
                                        updateState { cur ->
                                            cur.copy(trackers = cur.trackers.map { if (it.service == updated.service) updated else it })
                                        }
                                        showInfo("Updated ${updated.service} tracker")
                                    }
                                )

                                DvTab.MANGA -> MangaAndNovelsHubScreen(
                                    state = state,
                                    http = http,
                                    onOpenSource = { src -> activeScraperRule = null; activeExplorerSource = src },
                                    onOpenNovelDemo = { showNovelReader = true },
                                    onGoExtensions = { tab = DvTab.EXTENSIONS }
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
                                                    error = "Fetch error: ${err.message}",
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
                                            else showInfo("Fetched ${res.extensions.size} extension(s) from ${repo.name}")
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
                                                com.raceanime.dayverse.extensions.RepoFetchResult(emptyList(), error = err.message)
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
                                        installingProgress[ext.id] = "0%"
                                        scope.launch {
                                            val res = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    installer.install(ext) { done, total ->
                                                        installingProgress[ext.id] = if (total > 0) "${(done * 100 / total)}%" else ExtensionInstaller.formatBytes(done)
                                                    }
                                                }
                                            }.getOrElse { err ->
                                                com.raceanime.dayverse.extensions.ExtensionInstallResult(ok = false, error = err.message)
                                            }
                                            installingProgress.remove(ext.id)
                                            val item = res.item
                                            if (res.ok && item != null) {
                                                updateState { cur -> cur.copy(extensions = cur.extensions.map { if (it.id == ext.id) item else it }) }
                                                showInfo("Installed ${ext.name} (${ExtensionInstaller.formatBytes(res.bytes)})")
                                            } else showErr("Install failed (${ext.name}): ${res.error}")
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
                                    onToggleEnable = { id ->
                                        updateState { cur -> cur.copy(extensions = cur.extensions.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }) }
                                    },
                                    onOpenSource = { src -> activeScraperRule = null; activeExplorerSource = src },
                                    onImportLocalJar = {
                                        if (onPickLocalJar != null) {
                                            onPickLocalJar { msg -> state = store.load(); showInfo(msg) }
                                        } else showErr("File picker unavailable on this target.")
                                    },
                                    onTestJsRuntime = {
                                        scope.launch {
                                            val res = withContext(Dispatchers.Default) { jsRuntime.verifyExportUnwrap() }
                                            if (res.ok) showInfo("LNReader JS Runtime OK: ${res.value}")
                                            else showErr("JS Runtime error: ${res.error}")
                                        }
                                    },
                                    onUpdateSettings = { fn -> updateState { it.copy(settings = fn(it.settings)) } },
                                    onAddServer = { srv -> updateState { it.copy(mediaServers = it.mediaServers + srv) }; showInfo("Added server ${srv.name}") },
                                    onDeleteServer = { id -> updateState { it.copy(mediaServers = it.mediaServers.filterNot { s -> s.id == id }) } },
                                    onUpdateDebrid = { cfg ->
                                        updateState { cur -> cur.copy(debridServices = cur.debridServices.map { if (it.id == cfg.id) cfg else it }) }
                                        showInfo("Saved ${cfg.provider}")
                                    },
                                    onAddIptv = { pl -> updateState { it.copy(iptvPlaylists = it.iptvPlaylists + pl) }; showInfo("Added IPTV playlist ${pl.name}") },
                                    onDeleteIptv = { id -> updateState { it.copy(iptvPlaylists = it.iptvPlaylists.filterNot { p -> p.id == id }) } },
                                    onOpenIptv = { pl -> activeIptvPlaylist = pl },
                                    onAddScraper = { sc ->
                                        updateState { it.copy(scrapers = it.scrapers + sc) }
                                        showInfo("Added universal scraper: ${sc.name}")
                                    },
                                    onDeleteScraper = { id -> updateState { it.copy(scrapers = it.scrapers.filterNot { s -> s.id == id }) } },
                                    onOpenScraper = { sc ->
                                        activeScraperRule = sc
                                        activeExplorerSource = ExtensionItem(
                                            id = "scraper_${sc.id}",
                                            name = sc.name,
                                            version = "1.0",
                                            lang = "all",
                                            engine = EngineKind.SCRAPER,
                                            baseUrl = sc.baseUrl,
                                            installed = true,
                                            enabled = true
                                        )
                                    },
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
                                            notes = "WebView site source"
                                        )
                                        updateState { store.upsertExtension(it, item) }
                                        showInfo("Added WebView site: $name")
                                    },
                                    onOpenWebView = { url, title -> onOpenInAppWebView?.invoke(url, title) },
                                    onExportRepoPack = {
                                        onExportText?.invoke("dayverse-repos.json", store.exportRepoPack(state.repos))
                                        showInfo("Exported ${state.repos.size} repo(s)")
                                    },
                                    onImportRepoPack = { raw ->
                                        store.importRepoPack(state.repos, raw).onSuccess { merged ->
                                            updateState { it.copy(repos = merged) }
                                            showInfo("Cloned repos! Total: ${merged.size}")
                                        }.onFailure { showErr("Invalid repo pack JSON: ${it.message}") }
                                    }
                                )

                                DvTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onUpdateSettings = { fn -> updateState { it.copy(settings = fn(it.settings)) } },
                                    onExportBackup = { includeJars ->
                                        onExportText?.invoke("dayverse-backup.dvbackup", store.exportBackup(state, includeJars))
                                        showInfo("Backup exported (*.dvbackup)")
                                    },
                                    onImportBackup = { raw ->
                                        store.importBackup(raw).onSuccess { restored ->
                                            updateState { restored }
                                            showInfo("Backup restored cleanly!")
                                        }.onFailure { showErr("Backup import failed: ${it.message}") }
                                    },
                                    onClearHistory = {
                                        updateState { it.copy(history = emptyList()) }
                                        showInfo("Cleared watch & read history")
                                    }
                                )
                            }
                        }
                    }

                    // --- Floating Expressive Pill Bottom Navigation Bar (matching screenshots 1-5!) ---
                    if (!wide) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(t.cardBg.copy(alpha = 0.96f))
                                    .border(1.dp, t.glassBorder, RoundedCornerShape(32.dp))
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                DvTab.entries.forEach { item ->
                                    val sel = tab == item
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (sel) t.pillActiveBg else Color.Transparent)
                                            .clickable { tab = item }
                                            .padding(horizontal = if (sel) 13.dp else 9.dp, vertical = 9.dp)
                                    ) {
                                        Icon(
                                            item.icon,
                                            item.label,
                                            tint = if (sel) t.pillActiveFg else t.textMuted,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        if (sel) {
                                            Text(
                                                item.label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = t.pillActiveFg,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun engineIcon(kind: EngineKind): ImageVector = when (kind) {
    EngineKind.CLOUDSTREAM -> Icons.Rounded.Cloud
    EngineKind.HIKARI -> Icons.Rounded.Spa
    EngineKind.NUVIO -> Icons.Rounded.PlayArrow
    EngineKind.SKYSTREAM -> Icons.Rounded.CloudQueue
    EngineKind.ANIYOMI -> Icons.Rounded.Tv
    EngineKind.VEGA -> Icons.Rounded.LiveTv
    EngineKind.ZANGETSU -> Icons.Rounded.Movie
    EngineKind.STREMIO -> Icons.Rounded.Videocam
    EngineKind.ANYMEX -> Icons.Rounded.AutoAwesome
    EngineKind.KOTATSU -> Icons.Rounded.AutoStories
    EngineKind.SEANIME -> Icons.Rounded.Extension
    EngineKind.LNREADER -> Icons.Rounded.AutoStories
    else -> Icons.Rounded.Extension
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
    onOpenSource: (ExtensionItem) -> Unit,
    onImportLocalJar: () -> Unit,
    onTestJsRuntime: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onAddServer: (MediaServerConfig) -> Unit,
    onDeleteServer: (String) -> Unit,
    onUpdateDebrid: (DebridConfig) -> Unit,
    onAddIptv: (IptvPlaylist) -> Unit,
    onDeleteIptv: (String) -> Unit,
    onOpenIptv: (IptvPlaylist) -> Unit,
    onAddScraper: (ScraperRule) -> Unit,
    onDeleteScraper: (String) -> Unit,
    onOpenScraper: (ScraperRule) -> Unit,
    onAddWebsite: (String, String) -> Unit,
    onOpenWebView: (String, String) -> Unit,
    onExportRepoPack: () -> Unit,
    onImportRepoPack: (String) -> Unit
) {
    val t = LocalDayVerseTokens.current
    var subTabIdx by remember { mutableIntStateOf(0) }
    var filterText by remember { mutableStateOf("") }
    var showAddRepo by remember { mutableStateOf(false) }
    var preselectEngine by remember { mutableStateOf(EngineKind.CLOUDSTREAM) }
    var showJarWarn by remember { mutableStateOf(false) }
    var showAddWeb by remember { mutableStateOf(false) }
    var showServersDialog by remember { mutableStateOf(false) }
    var showDebridDialog by remember { mutableStateOf(false) }
    var showIptvDialog by remember { mutableStateOf(false) }
    var showScraperDialog by remember { mutableStateOf(false) }
    var showLangDialog by remember { mutableStateOf(false) }
    var showWebSitesDialog by remember { mutableStateOf(false) }
    var debugRepoDialog by remember { mutableStateOf<ExtensionRepo?>(null) }
    var cloneJson by remember { mutableStateOf("") }

    val installedCount = state.extensions.count { it.installed }
    val enabledCount = state.extensions.count { it.installed && it.enabled }
    val repoCount = state.repos.size
    val webSites = state.extensions.filter { it.engine == EngineKind.WEBSITE }
    val activeLangs = state.settings.activeLanguages

    val engineGridOrder = listOf(
        EngineKind.CLOUDSTREAM, EngineKind.HIKARI,
        EngineKind.NUVIO, EngineKind.SKYSTREAM,
        EngineKind.ANIYOMI, EngineKind.VEGA,
        EngineKind.ZANGETSU, EngineKind.STREMIO,
        EngineKind.ANYMEX, EngineKind.KOTATSU,
        EngineKind.SEANIME, EngineKind.LNREADER
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header matching screenshots 1 & 2!
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Extensions", fontSize = 26.sp, fontWeight = FontWeight.Black, color = t.textPrimary, modifier = Modifier.weight(1f), maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatCounterBox(installedCount.toString(), "INST", t.accent)
                StatCounterBox(enabledCount.toString(), "ON", t.accent)
                StatCounterBox(repoCount.toString(), "REPO", t.accent)
            }
        }

        // Rounded pill search bar
        OutlinedTextField(
            value = filterText,
            onValueChange = { filterText = it },
            placeholder = { Text("Filter engines & repos...") },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = t.textMuted) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        )

        // Segmented Pill Bar matching screenshots 1 & 2!
        SegmentedPillBar(
            labels = listOf("Manage", "Repos", "Avail", "Installed", "Clone"),
            selectedIndex = subTabIdx,
            onSelect = { subTabIdx = it }
        )

        when (subTabIdx) {
            // MANAGE — 2-col scalloped engine grid + utility menu card + Webview sites card!
            0 -> {
                val filteredEngines = engineGridOrder.filter {
                    filterText.isBlank() || it.displayName.contains(filterText, true)
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val pairs = filteredEngines.chunked(2)
                    items(pairs) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { eng ->
                                val count = state.repos.count { it.engine == eng }
                                val label = when {
                                    eng == EngineKind.STREMIO -> "$count addon${if (count == 1) "" else "s"}"
                                    else -> "$count repo${if (count == 1) "" else "s"}"
                                }
                                GlassCard(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(18.dp),
                                    padding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                    onClick = { preselectEngine = eng; showAddRepo = true }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        ScallopedIconBadge(engineIcon(eng), size = 38.dp, iconSize = 18.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                if (eng == EngineKind.STREMIO) "Stremio" else eng.displayName.replace(" / Kototoro", ""),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = t.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(label, fontSize = 11.sp, color = t.textMuted, maxLines = 1)
                                        }
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }

                    // Source Language full-width pill row
                    item {
                        Spacer(Modifier.height(4.dp))
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50),
                            padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { showLangDialog = true }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Language, null, tint = t.accent, modifier = Modifier.size(20.dp))
                                Text("Source language", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = t.textPrimary, modifier = Modifier.weight(1f))
                                Text("${activeLangs.size}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = t.accent)
                            }
                        }
                    }

                    // Grouped utility card matching screenshots 1 & 2!
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(t.cardBg)
                                .border(1.dp, t.glassBorder, RoundedCornerShape(20.dp))
                        ) {
                            MenuRowItem(
                                Icons.Rounded.AutoAwesome, Color(0xFFFBBF24),
                                "Auto extensions",
                                if (state.settings.autoExtensionsEnabled) "ON" else "OFF"
                            ) {
                                onUpdateSettings { it.copy(autoExtensionsEnabled = !it.autoExtensionsEnabled) }
                            }
                            HorizontalDivider(color = t.glassBorder, thickness = 0.5.dp)
                            MenuRowItem(Icons.Rounded.Dns, Color(0xFF38BDF8), "Media Servers", "${state.mediaServers.size}") { showServersDialog = true }
                            HorizontalDivider(color = t.glassBorder, thickness = 0.5.dp)
                            MenuRowItem(Icons.Rounded.Bolt, Color(0xFFFB923C), "Debrid Services", "${state.debridServices.count { it.enabled }}") { showDebridDialog = true }
                            HorizontalDivider(color = t.glassBorder, thickness = 0.5.dp)
                            MenuRowItem(Icons.Rounded.LiveTv, Color(0xFF38BDF8), "IPTV playlists", "${state.iptvPlaylists.size}") { showIptvDialog = true }
                            HorizontalDivider(color = t.glassBorder, thickness = 0.5.dp)
                            MenuRowItem(Icons.Rounded.Build, Color(0xFF34D399), "Add universal scraper", "${state.scrapers.size}") { showScraperDialog = true }
                            HorizontalDivider(color = t.glassBorder, thickness = 0.5.dp)
                            MenuRowItem(Icons.Rounded.Public, Color(0xFFA78BFA), "Add website") { showAddWeb = true }
                            HorizontalDivider(color = t.glassBorder, thickness = 0.5.dp)
                            MenuRowItem(Icons.Rounded.Extension, t.accent, "Import local .jar") { showJarWarn = true }
                            HorizontalDivider(color = t.glassBorder, thickness = 0.5.dp)
                            MenuRowItem(Icons.Rounded.Refresh, t.success, "Test LNReader JS Runtime") { onTestJsRuntime() }
                        }
                    }

                    // Webview sites card matching screenshots 1 & 2!
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            onClick = { showWebSitesDialog = true }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ScallopedIconBadge(Icons.Rounded.Public, size = 44.dp, iconSize = 20.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Webview sites", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = t.textPrimary)
                                    Text(
                                        if (webSites.isEmpty()) "No sites added yet — tap to open"
                                        else "${webSites.size} site(s) saved — tap to open",
                                        fontSize = 11.sp,
                                        color = t.textMuted
                                    )
                                }
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = t.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // REPOS
            1 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showAddRepo = true }) { Text("Add Repo / Code") }
                    if (state.repos.isNotEmpty()) {
                        GlassPill("Refresh All", false) { state.repos.filter { it.enabled }.forEach(onRefreshRepo) }
                    }
                }
                val repos = state.repos.filter {
                    filterText.isBlank() || it.name.contains(filterText, true) || it.url.contains(filterText, true)
                }.distinctBy { it.id }
                if (repos.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No repositories added yet. Tap 'Add Repo / Code' or pick any engine in Manage.", fontSize = 12.sp, color = t.textMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(repos, key = { it.id }) { repo ->
                            val col = when {
                                repo.lastError != null && repo.extensionCount == 0 -> t.danger
                                repo.lastHttpStatus in 200..299 && repo.extensionCount > 0 -> t.success
                                else -> t.warning
                            }
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text("${repo.name} · ${repo.engine.displayName}", fontWeight = FontWeight.Bold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(repo.resolvedUrl.ifBlank { repo.url }, fontSize = 10.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        SupportBadge("${repo.extensionCount} ext", col)
                                        IconButton(onClick = { debugRepoDialog = repo }, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Rounded.BugReport, "Log", tint = t.textMuted, modifier = Modifier.size(17.dp))
                                        }
                                        IconButton(onClick = { onRefreshRepo(repo) }, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Rounded.Refresh, "Refresh", tint = t.accent, modifier = Modifier.size(17.dp))
                                        }
                                        IconButton(onClick = { onDeleteRepo(repo.id) }, modifier = Modifier.size(30.dp)) {
                                            Icon(Icons.Rounded.Delete, "Delete", tint = t.danger, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                    repo.lastError?.let { Text(it, fontSize = 11.sp, color = t.danger, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    }
                }
            }

            // AVAILABLE
            2 -> {
                val list = state.extensions
                    .filter { !it.installed }
                    .filter { state.settings.showNsfwSources || !it.nsfw }
                    .filter { "all" in activeLangs || it.lang.lowercase() in activeLangs || it.lang == "all" }
                    .filter { filterText.isBlank() || it.name.contains(filterText, true) || it.engine.displayName.contains(filterText, true) }
                    .distinctBy { it.id }

                if (list.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No available extensions match your filters. Add & refresh a repo first.", fontSize = 12.sp, color = t.textMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(list, key = { it.id }) { ext ->
                            val prog = installingProgress[ext.id]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ScallopedIconBadge(engineIcon(ext.engine), size = 38.dp, iconSize = 18.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(ext.name, fontWeight = FontWeight.Bold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${ext.engine.displayName} · v${ext.version} · ${ext.lang.uppercase()}", fontSize = 11.sp, color = t.textMuted)
                                    }
                                    if (prog != null) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = t.accent)
                                        Text(prog, fontSize = 10.sp, color = t.accent)
                                    } else {
                                        GlassPill("Install", selected = true) { onInstallExtension(ext) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // INSTALLED
            3 -> {
                val list = state.extensions
                    .filter { it.installed }
                    .filter { filterText.isBlank() || it.name.contains(filterText, true) || it.engine.displayName.contains(filterText, true) }
                    .distinctBy { it.id }

                if (list.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("0 Installed. Download an extension from Avail, import a .jar, or add a website.", fontSize = 12.sp, color = t.textMuted)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(list, key = { it.id }) { ext ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenSource(ext) }) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ScallopedIconBadge(engineIcon(ext.engine), size = 38.dp, iconSize = 18.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(ext.name, fontWeight = FontWeight.Bold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${ext.engine.displayName} · v${ext.version} · ${ext.lang.uppercase()}", fontSize = 11.sp, color = t.textMuted)
                                    }
                                    if (ext.availableVersion != null) {
                                        GlassPill("Update", selected = true) { onInstallExtension(ext) }
                                    }
                                    Switch(checked = ext.enabled, onCheckedChange = { onToggleEnable(ext.id) })
                                    IconButton(onClick = { onUninstallExtension(ext) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Delete, "Remove", tint = t.danger, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CLONE
            4 -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Clone / Migrate Repo Pack", fontWeight = FontWeight.Bold, color = t.textPrimary)
                            Text("Export or paste a shareable JSON repo pack across Android & Desktop.", fontSize = 12.sp, color = t.textMuted)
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

    // --- Dialogs ---
    debugRepoDialog?.let { repo ->
        AlertDialog(
            onDismissRequest = { debugRepoDialog = null },
            title = { Text("Debug Log: ${repo.name}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(repo.debugLog.ifBlank { "No fetch log recorded yet." }, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = { TextButton(onClick = { onRefreshRepo(repo); debugRepoDialog = null }) { Text("Refresh") } },
            dismissButton = { TextButton(onClick = { debugRepoDialog = null }) { Text("Close") } }
        )
    }

    if (showJarWarn) {
        AlertDialog(
            onDismissRequest = { showJarWarn = false },
            title = { Text("Import Local .jar Extension") },
            text = { Text("Only import trusted .jar files. Android loads DEX JARs from read-only app-private storage.") },
            confirmButton = { TextButton(onClick = { showJarWarn = false; onImportLocalJar() }) { Text("Pick .jar") } },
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
                    OutlinedTextField(value = rInput, onValueChange = { rInput = it }, label = { Text("URL, cloudstreamrepo://, or code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        engineGridOrder.forEach { e -> GlassPill(e.displayName, rEng == e) { rEng = e } }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (rInput.isNotBlank()) { onAddRepo(rInput.trim(), rName.trim(), rEng); showAddRepo = false; subTabIdx = 1 }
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
                TextButton(onClick = { if (wUrl.startsWith("http")) { onAddWebsite(wName.ifBlank { "Website" }, wUrl.trim()); showAddWeb = false } }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddWeb = false }) { Text("Cancel") } }
        )
    }

    if (showWebSitesDialog) {
        AlertDialog(
            onDismissRequest = { showWebSitesDialog = false },
            title = { Text("WebView Sites") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (webSites.isEmpty()) Text("No sites added yet.", fontSize = 12.sp, color = t.textMuted)
                    webSites.forEach { ws ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { showWebSitesDialog = false; onOpenWebView(ws.baseUrl, ws.name) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(ws.name, fontWeight = FontWeight.Bold, color = t.textPrimary)
                                    Text(ws.baseUrl, fontSize = 10.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onUninstallExtension(ws) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = t.danger, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showWebSitesDialog = false; showAddWeb = true }) { Text("Add Site") } },
            dismissButton = { TextButton(onClick = { showWebSitesDialog = false }) { Text("Close") } }
        )
    }

    if (showLangDialog) {
        val langs = listOf("all", "en", "hi", "ja", "es", "fr", "de", "pt", "ru", "ko", "zh", "id", "ar", "tr", "it", "vi", "th", "pl")
        AlertDialog(
            onDismissRequest = { showLangDialog = false },
            title = { Text("Source Languages") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    langs.forEach { code ->
                        val sel = code in activeLangs
                        GlassPill(code.uppercase(), sel) {
                            onUpdateSettings { s ->
                                val next = if (sel && s.activeLanguages.size > 1) s.activeLanguages - code else (s.activeLanguages + code).distinct()
                                s.copy(activeLanguages = next)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLangDialog = false }) { Text("Done") } }
        )
    }

    if (showServersDialog) {
        var sName by remember { mutableStateOf("") }
        var sType by remember { mutableStateOf("Jellyfin") }
        var sUrl by remember { mutableStateOf("http://") }
        var sKey by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showServersDialog = false },
            title = { Text("Media Servers") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    state.mediaServers.forEach { srv ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${srv.name} (${srv.type})", fontWeight = FontWeight.Bold, color = t.textPrimary)
                                    Text(srv.url, fontSize = 10.sp, color = t.textMuted, maxLines = 1)
                                }
                                IconButton(onClick = { onDeleteServer(srv.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = t.danger, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Jellyfin", "Emby", "Plex", "Kavita", "Komga", "OPDS").forEach { tp ->
                            GlassPill(tp, sType == tp) { sType = tp }
                        }
                    }
                    OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sUrl, onValueChange = { sUrl = it }, label = { Text("Server URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = sKey, onValueChange = { sKey = it }, label = { Text("API Key (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (sUrl.startsWith("http")) {
                        onAddServer(MediaServerConfig("srv_${System.currentTimeMillis()}", sName.ifBlank { sType }, sType, sUrl.trim(), sKey.trim()))
                        sName = ""; sUrl = "http://"; sKey = ""
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showServersDialog = false }) { Text("Close") } }
        )
    }

    if (showDebridDialog) {
        var editing by remember { mutableStateOf<DebridConfig?>(null) }
        AlertDialog(
            onDismissRequest = { showDebridDialog = false },
            title = { Text("Debrid Services") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.debridServices.forEach { d ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { editing = d }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(d.provider, fontWeight = FontWeight.Bold, color = t.textPrimary, modifier = Modifier.weight(1f))
                                SupportBadge(if (d.enabled) "ON" else "OFF", if (d.enabled) t.success else t.textMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDebridDialog = false }) { Text("Done") } }
        )
        editing?.let { d ->
            var key by remember(d.id) { mutableStateOf(d.apiKey) }
            var enabled by remember(d.id) { mutableStateOf(d.enabled) }
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text(d.provider) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("API Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Enabled", modifier = Modifier.weight(1f))
                            Switch(checked = enabled, onCheckedChange = { enabled = it })
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { onUpdateDebrid(d.copy(apiKey = key.trim(), enabled = enabled)); editing = null }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
            )
        }
    }

    if (showIptvDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showIptvDialog = false },
            title = { Text("IPTV Playlists (M3U / M3U8)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    state.iptvPlaylists.forEach { pl ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { showIptvDialog = false; onOpenIptv(pl) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(pl.name, fontWeight = FontWeight.Bold, color = t.textPrimary)
                                    Text("${pl.channelCount} ch · ${pl.url}", fontSize = 10.sp, color = t.textMuted, maxLines = 1)
                                }
                                IconButton(onClick = { onDeleteIptv(pl.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = t.danger, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Playlist Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("M3U / M3U8 URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.startsWith("http")) { onAddIptv(IptvPlaylist("iptv_${System.currentTimeMillis()}", name.ifBlank { "IPTV" }, url.trim())); name = ""; url = "https://" }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showIptvDialog = false }) { Text("Close") } }
        )
    }

    if (showScraperDialog) {
        var name by remember { mutableStateOf("") }
        var base by remember { mutableStateOf("https://") }
        var itemSel by remember { mutableStateOf("article") }
        var titleSel by remember { mutableStateOf("h2, .title") }
        var linkSel by remember { mutableStateOf("a") }
        var coverSel by remember { mutableStateOf("img") }
        var chSel by remember { mutableStateOf(".chapter a") }
        var contentSel by remember { mutableStateOf(".content, article") }
        AlertDialog(
            onDismissRequest = { showScraperDialog = false },
            title = { Text("Universal CSS Scraper") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    state.scrapers.forEach { sc ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { showScraperDialog = false; onOpenScraper(sc) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(sc.name, fontWeight = FontWeight.Bold, color = t.textPrimary)
                                    Text(sc.baseUrl, fontSize = 10.sp, color = t.textMuted, maxLines = 1)
                                }
                                IconButton(onClick = { onDeleteScraper(sc.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = t.danger, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Scraper Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = base, onValueChange = { base = it }, label = { Text("Base / List URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = itemSel, onValueChange = { itemSel = it }, label = { Text("Item Selector") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = titleSel, onValueChange = { titleSel = it }, label = { Text("Title Selector") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = linkSel, onValueChange = { linkSel = it }, label = { Text("Link Selector") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = coverSel, onValueChange = { coverSel = it }, label = { Text("Cover img Selector") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = chSel, onValueChange = { chSel = it }, label = { Text("Chapter Selector") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = contentSel, onValueChange = { contentSel = it }, label = { Text("Content Selector") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (base.startsWith("http")) {
                        onAddScraper(ScraperRule("sc_${System.currentTimeMillis()}", name.ifBlank { "Scraper" }, base.trim(), MediaType.NOVEL, itemSel, titleSel, linkSel, coverSel, chSel, contentSel))
                        showScraperDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showScraperDialog = false }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    state: DayVerseState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onExportBackup: (Boolean) -> Unit,
    onImportBackup: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val t = LocalDayVerseTokens.current
    var includeJars by remember { mutableStateOf(true) }
    var pasteBackup by remember { mutableStateOf("") }
    var resolverText by remember(state.settings.shortCodeResolverUrl) { mutableStateOf(state.settings.shortCodeResolverUrl) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", fontSize = 26.sp, fontWeight = FontWeight.Black, color = t.textPrimary)

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                Text("Reader & Player", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Text("Manga Reading Mode", fontSize = 12.sp, color = t.textMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MangaReadMode.entries.forEach { m ->
                        GlassPill(m.label, state.settings.mangaReadMode == m) { onUpdateSettings { it.copy(mangaReadMode = m) } }
                    }
                }
                Text("Preferred Stream Quality", fontSize = 12.sp, color = t.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("2160p", "1080p", "720p", "480p", "Auto").forEach { q ->
                        GlassPill(q, state.settings.preferredQuality == q) { onUpdateSettings { it.copy(preferredQuality = q) } }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Show NSFW extensions", fontSize = 13.sp, color = t.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = state.settings.showNsfwSources, onCheckedChange = { v -> onUpdateSettings { it.copy(showNsfwSources = v) } })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Auto-check extension updates", fontSize = 13.sp, color = t.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = state.settings.autoCheckUpdates, onCheckedChange = { v -> onUpdateSettings { it.copy(autoCheckUpdates = v) } })
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Short-Code Resolver Base URL", fontWeight = FontWeight.Bold, color = t.textPrimary)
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
                Text("Backup & Restore (*.dvbackup)", fontWeight = FontWeight.Bold, color = t.textPrimary)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Include local .jar extension metadata", fontSize = 12.sp, color = t.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = includeJars, onCheckedChange = { includeJars = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onExportBackup(includeJars) }) { Text("Export Backup") }
                    GlassPill("Clear History", false, onClick = onClearHistory)
                }
                OutlinedTextField(value = pasteBackup, onValueChange = { pasteBackup = it }, label = { Text("Paste *.dvbackup JSON") }, modifier = Modifier.fillMaxWidth().height(90.dp))
                Button(onClick = { onImportBackup(pasteBackup) }, enabled = pasteBackup.isNotBlank()) { Text("Restore Backup") }
            }
        }
    }
}
