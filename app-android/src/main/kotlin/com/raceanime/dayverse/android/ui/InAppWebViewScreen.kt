package com.raceanime.dayverse.android.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private const val MOBILE_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
private const val DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

/**
 * Full in-app WebView browser with:
 *  - Cookie sync back to Day Verse HTTP client (`onCookiesCaptured`)
 *  - Multi-stream `.m3u8` / `.mp4` / `.webm` / `.mpd` detector with expandable drawer + 1-tap ExoPlayer launch
 *  - Mobile / Desktop User-Agent toggle
 *  - Hardware back button navigation
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppWebViewScreen(
    title: String,
    initialUrl: String,
    onCookiesCaptured: (host: String, cookieHeader: String) -> Unit = { _, _ -> },
    onPlayCapturedStream: (streamUrl: String, headers: Map<String, String>) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var desktopMode by remember { mutableStateOf(false) }
    var showStreamsDrawer by remember { mutableStateOf(false) }
    val capturedStreams = remember { mutableStateListOf<String>() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun navigateBack() {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) wv.goBack() else onBack()
    }

    BackHandler { navigateBack() }

    fun launchStream(streamUrl: String) {
        val referer = currentUrl
        val cookies = runCatching { CookieManager.getInstance().getCookie(streamUrl) }.getOrNull().orEmpty()
        val hdrs = buildMap {
            if (referer.startsWith("http")) put("Referer", referer)
            if (cookies.isNotBlank()) put("Cookie", cookies)
            put("User-Agent", if (desktopMode) DESKTOP_UA else MOBILE_UA)
        }
        onPlayCapturedStream(streamUrl, hdrs)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A110F))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF241916))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            IconButton(onClick = { navigateBack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color(0xFFF5ECE9))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color(0xFFF5ECE9), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(currentUrl, color = Color(0xFFB8A39C), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = {
                desktopMode = !desktopMode
                webViewRef?.let { wv ->
                    wv.settings.userAgentString = if (desktopMode) DESKTOP_UA else MOBILE_UA
                    wv.reload()
                }
            }) {
                Icon(
                    if (desktopMode) Icons.Rounded.Computer else Icons.Rounded.PhoneAndroid,
                    "Toggle User-Agent",
                    tint = Color(0xFFD4A59A)
                )
            }
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Rounded.Refresh, "Reload", tint = Color(0xFFD4A59A))
            }
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.Close, "Close", tint = Color(0xFFB8A39C))
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                color = Color(0xFFD4A59A),
                trackColor = Color(0xFF2B1E1A),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (capturedStreams.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF33231E))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().clickable { showStreamsDrawer = !showStreamsDrawer }
                ) {
                    Icon(Icons.Rounded.VideoLibrary, null, tint = Color(0xFFE6B8AD), modifier = Modifier.size(18.dp))
                    Text(
                        "${capturedStreams.size} stream(s) detected",
                        color = Color(0xFFFBEAE6),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { launchStream(capturedStreams.first()) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6B4C45), contentColor = Color(0xFFFBEAE6))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Text("Play", fontSize = 12.sp)
                    }
                    Text(
                        if (showStreamsDrawer) "Hide" else "All",
                        color = Color(0xFFD4A59A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                if (showStreamsDrawer) {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(capturedStreams.toList()) { u ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF241916))
                                    .clickable { launchStream(u) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(u, color = Color(0xFFF5ECE9), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.PlayArrow, "Play", tint = Color(0xFFE6B8AD), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        builtInZoomControls = true
                        displayZoomControls = false
                        userAgentString = MOBILE_UA
                    }
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (!url.isNullOrBlank()) currentUrl = url
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (!url.isNullOrBlank()) {
                                currentUrl = url
                                val host = url.substringAfter("://", "").substringBefore('/').lowercase()
                                val ck = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()
                                if (host.isNotBlank() && ck.isNotBlank()) onCookiesCaptured(host, ck)
                            }
                        }
                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                            val u = request?.url?.toString().orEmpty()
                            val lower = u.lowercase().substringBefore('?')
                            if (lower.endsWith(".m3u8") || lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mpd")) {
                                view?.post {
                                    if (u !in capturedStreams) {
                                        capturedStreams.add(0, u)
                                    }
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }
                    }
                    loadUrl(initialUrl)
                    webViewRef = this
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}
