package com.raceanime.dayverse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.model.MangaReadMode
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.ui.components.DvAsyncImage
import com.raceanime.dayverse.ui.components.GlassPill
import com.raceanime.dayverse.ui.theme.LocalDayVerseTokens

/**
 * Full-screen Manga image reader supporting Webtoon vertical scroll, LTR paged, and RTL paged modes.
 */
@Composable
fun MangaReaderScreen(
    mangaTitle: String,
    chapterTitle: String,
    pages: List<String>,
    readMode: MangaReadMode,
    http: HttpGateway,
    onChangeReadMode: (MangaReadMode) -> Unit,
    onPrevChapter: (() -> Unit)? = null,
    onNextChapter: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val t = LocalDayVerseTokens.current
    var showChrome by remember { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (pages.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.align(Alignment.Center).padding(24.dp)
            ) {
                Text("No page images returned for this chapter.", color = Color.White, fontWeight = FontWeight.SemiBold)
                GlassPill("Close Reader", selected = true, onClick = onClose)
            }
        } else if (readMode == MangaReadMode.WEBTOON) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { showChrome = !showChrome }
            ) {
                itemsIndexed(pages) { i, pageUrl ->
                    DvAsyncImage(
                        url = pageUrl,
                        http = http,
                        contentDescription = "Page ${i + 1}",
                        contentScale = ContentScale.FillWidth,
                        showLoading = true,
                        placeholderColor = Color(0xFF0A0A0A),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
                        fallback = {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("Failed to load page ${i + 1}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            }
                        }
                    )
                }
            }
        } else {
            val ordered = if (readMode == MangaReadMode.RTL) pages.reversed() else pages
            val pagerState = rememberPagerState(pageCount = { ordered.size })
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().clickable { showChrome = !showChrome }
                ) { idx ->
                    DvAsyncImage(
                        url = ordered[idx],
                        http = http,
                        contentDescription = "Page ${idx + 1}",
                        contentScale = ContentScale.Fit,
                        showLoading = true,
                        placeholderColor = Color.Black,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    "${if (readMode == MangaReadMode.RTL) ordered.size - pagerState.currentPage else pagerState.currentPage + 1} / ${ordered.size}",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .background(Color(0xAA000000))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xDD1A110F))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color(0xFFF5ECE9))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(chapterTitle, color = Color(0xFFF5ECE9), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$mangaTitle · ${pages.size} page(s)", color = Color(0xFFB59F98), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                    listOf(MangaReadMode.WEBTOON, MangaReadMode.LTR, MangaReadMode.RTL).forEach { m ->
                        GlassPill(m.label, readMode == m) { onChangeReadMode(m) }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showChrome && (onPrevChapter != null || onNextChapter != null),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xDD1A110F))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                IconButton(onClick = { onPrevChapter?.invoke() }, enabled = onPrevChapter != null) {
                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, "Previous", tint = if (onPrevChapter != null) t.accent else t.textMuted, modifier = Modifier.size(28.dp))
                }
                Text("Tap page to hide controls", fontSize = 11.sp, color = t.textMuted)
                IconButton(onClick = { onNextChapter?.invoke() }, enabled = onNextChapter != null) {
                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, "Next", tint = if (onNextChapter != null) t.accent else t.textMuted, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}
