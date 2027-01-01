package com.raceanime.dayverse.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.raceanime.dayverse.android.host.CloudStreamHostLoader
import com.raceanime.dayverse.android.host.TachiyomiHostLoader
import com.raceanime.dayverse.android.ui.InAppWebViewScreen
import com.raceanime.dayverse.android.ui.VideoPlayerScreen
import com.raceanime.dayverse.core.data.DayVerseStore
import com.raceanime.dayverse.core.model.EngineKind
import com.raceanime.dayverse.core.model.ExtensionItem
import com.raceanime.dayverse.extensions.PlatformJarLoader
import com.raceanime.dayverse.ui.DayVerseApp
import com.raceanime.dayverse.ui.MediaDetailData
import com.raceanime.dayverse.ui.NativeExploreResult
import com.raceanime.dayverse.ui.PlatformSourceBridge
import com.raceanime.dayverse.ui.PlayableStream
import java.io.File
import java.io.FileOutputStream

private data class ActivePlayerState(
    val title: String,
    val url: String,
    val headers: Map<String, String> = emptyMap()
)

private data class ActiveWebViewState(
    val title: String,
    val url: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val store = DayVerseStore(File(filesDir, "dayverse_state.json"))
        val cs3Host = CloudStreamHostLoader(applicationContext)
        val apkHost = TachiyomiHostLoader(applicationContext)

        val bridge = object : PlatformSourceBridge {
            override val supportsInAppPlayer = true
            override val supportsInAppWebView = true
            override val supportsCs3Host = true
            override val supportsApkHost = true

            override suspend fun exploreNative(ext: ExtensionItem, mode: String, query: String, page: Int): Result<NativeExploreResult> =
                when (ext.engine) {
                    EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM -> cs3Host.explore(ext, mode, query, page)
                    EngineKind.MIHON, EngineKind.ANIYOMI -> apkHost.explore(ext, mode, query, page)
                    else -> Result.failure(UnsupportedOperationException("No native host for ${ext.engine.displayName}"))
                }

            override suspend fun loadNativeDetail(ext: ExtensionItem, itemUrl: String): Result<MediaDetailData> =
                when (ext.engine) {
                    EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM -> cs3Host.loadDetail(ext, itemUrl)
                    EngineKind.MIHON, EngineKind.ANIYOMI -> apkHost.loadDetail(ext, itemUrl)
                    else -> Result.failure(UnsupportedOperationException("No native detail loader for ${ext.engine.displayName}"))
                }

            override suspend fun loadNativeStreams(ext: ExtensionItem, unitUrl: String): Result<List<PlayableStream>> =
                when (ext.engine) {
                    EngineKind.CLOUDSTREAM, EngineKind.SKYSTREAM -> cs3Host.loadStreams(ext, unitUrl)
                    EngineKind.MIHON, EngineKind.ANIYOMI -> apkHost.loadStreams(ext, unitUrl)
                    else -> Result.failure(UnsupportedOperationException("No native stream loader for ${ext.engine.displayName}"))
                }

            override suspend fun loadMangaPages(ext: ExtensionItem, chapterUrl: String): Result<List<String>> =
                when (ext.engine) {
                    EngineKind.MIHON -> apkHost.loadMangaPages(ext, chapterUrl)
                    else -> Result.success(emptyList())
                }
        }

        setContent {
            var activePlayer by remember { mutableStateOf<ActivePlayerState?>(null) }
            var activeWebView by remember { mutableStateOf<ActiveWebViewState?>(null) }
            var pendingStatusCb by remember { mutableStateOf<((String) -> Unit)?>(null) }

            val jarPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenMultipleDocuments()
            ) { uris ->
                if (uris.isEmpty()) return@rememberLauncherForActivityResult
                var imported = 0
                var state = store.load()
                uris.forEach { uri ->
                    runCatching {
                        val tmp = File(cacheDir, "import_${System.currentTimeMillis()}.jar")
                        contentResolver.openInputStream(uri)?.use { inp ->
                            FileOutputStream(tmp).use { out -> inp.copyTo(out) }
                        }
                        val res = PlatformJarLoader.loadIsolated(filesDir, tmp)
                        tmp.delete()
                        val loaded = res.item
                        if (res.ok && loaded != null) {
                            state = store.upsertExtension(state, loaded)
                            imported++
                        }
                    }
                }
                store.save(state)
                pendingStatusCb?.invoke("Imported $imported of ${uris.size} local .jar extension(s)")
            }

            when {
                activePlayer != null -> {
                    val p = activePlayer!!
                    VideoPlayerScreen(
                        title = p.title,
                        streamUrl = p.url,
                        headers = p.headers,
                        onBack = { activePlayer = null }
                    )
                }
                activeWebView != null -> {
                    val w = activeWebView!!
                    InAppWebViewScreen(
                        title = w.title,
                        initialUrl = w.url,
                        onCookiesCaptured = { host, cookie ->
                            runCatching {
                                android.webkit.CookieManager.getInstance().flush()
                            }
                        },
                        onPlayCapturedStream = { streamUrl, hdrs ->
                            activePlayer = ActivePlayerState(w.title, streamUrl, hdrs)
                        },
                        onBack = { activeWebView = null }
                    )
                }
                else -> {
                    DayVerseApp(
                        isDesktop = false,
                        store = store,
                        storageDir = filesDir,
                        sourceBridge = bridge,
                        onOpenInAppWebView = { url, title -> activeWebView = ActiveWebViewState(title, url) },
                        onPlayVideo = { url, title, hdrs -> activePlayer = ActivePlayerState(title, url, hdrs) },
                        onPickLocalJar = { cb ->
                            pendingStatusCb = cb
                            jarPicker.launch(arrayOf("application/java-archive", "application/octet-stream", "*/*"))
                        },
                        onExportText = { fileName, content ->
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, fileName)
                                putExtra(Intent.EXTRA_TEXT, content)
                            }
                            startActivity(Intent.createChooser(share, "Export $fileName"))
                        },
                        onOpenExternal = { url ->
                            runCatching {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    )
                }
            }
        }
    }
}
