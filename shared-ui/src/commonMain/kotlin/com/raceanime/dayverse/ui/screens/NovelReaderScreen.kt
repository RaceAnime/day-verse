package com.raceanime.dayverse.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raceanime.dayverse.core.model.NovelTheme
import com.raceanime.dayverse.ui.components.GlassPill

@Composable
fun NovelReaderScreen(
    chapterIdx: Int,
    customTitle: String? = null,
    customChapterTitle: String? = null,
    customBody: String? = null,
    theme: NovelTheme,
    fontSize: Int,
    lineHeight: Float = 1.65f,
    marginDp: Int = 20,
    onChangeTheme: (NovelTheme) -> Unit,
    onChangeFontSize: (Int) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val bg = when (theme) {
        NovelTheme.OLED -> Color.Black
        NovelTheme.DARK -> Color(0xFF19110F)
        NovelTheme.SEPIA -> Color(0xFFF5ECD7)
        NovelTheme.LIGHT -> Color(0xFFFAFAFA)
    }
    val fg = if (theme == NovelTheme.SEPIA || theme == NovelTheme.LIGHT) Color(0xFF1E293B) else Color(0xFFF2E8E5)
    val muted = fg.copy(alpha = 0.65f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close", tint = fg)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    customChapterTitle ?: "Chapter ${chapterIdx + 1}",
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!customTitle.isNullOrBlank()) {
                    Text(customTitle, fontSize = 11.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = { onChangeFontSize((fontSize - 1).coerceAtLeast(12)) }) {
                Icon(Icons.Rounded.Remove, "Smaller", tint = fg)
            }
            Text("${fontSize}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fg)
            IconButton(onClick = { onChangeFontSize((fontSize + 1).coerceAtMost(28)) }) {
                Icon(Icons.Rounded.Add, "Larger", tint = fg)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            NovelTheme.entries.forEach { nt -> GlassPill(nt.label, theme == nt) { onChangeTheme(nt) } }
        }

        AnimatedContent(
            targetState = customBody ?: chapterIdx.toString(),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f)
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = marginDp.dp, vertical = 8.dp)
            ) {
                Text(
                    customBody ?: "Day Verse flicker-free reader — Chapter ${chapterIdx + 1}.\n\nTheme-matched crossfade eliminates white flashes across OLED Black, Warm Dark, Sepia, and Light modes. Adjust font size using - / + above.\n\nInstall any LNReader JS plugin from Extensions to fetch and read real novel chapters right here.",
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * lineHeight).sp,
                    color = fg
                )
            }
        }

        if (customBody == null) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            ) {
                Button(onClick = onPrev, enabled = chapterIdx > 0) { Text("← Previous") }
                Button(onClick = onNext) { Text("Next →") }
            }
        }
    }
}
