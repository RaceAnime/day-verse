package com.raceanime.dayverse.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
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
import com.raceanime.dayverse.core.model.IptvPlaylist
import com.raceanime.dayverse.core.net.HttpGateway
import com.raceanime.dayverse.core.parser.IptvChannel
import com.raceanime.dayverse.core.parser.LocalParsers
import com.raceanime.dayverse.ui.components.GlassCard
import com.raceanime.dayverse.ui.components.GlassPill
import com.raceanime.dayverse.ui.components.SupportBadge
import com.raceanime.dayverse.ui.theme.LocalDayVerseTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun IptvPlayerScreen(
    playlist: IptvPlaylist,
    http: HttpGateway,
    onPlayStream: (url: String, title: String, headers: Map<String, String>) -> Unit,
    onChannelCountUpdated: (Int) -> Unit,
    onBack: () -> Unit
) {
    val t = LocalDayVerseTokens.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var channels by remember { mutableStateOf<List<IptvChannel>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }

    fun loadPlaylist() {
        scope.launch {
            loading = true
            error = null
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val r = http.getText(playlist.url)
                    if (!r.ok) error(r.error ?: "HTTP ${r.status}")
                    LocalParsers.parseM3u(r.body)
                }
            }
            loading = false
            res.onSuccess { list ->
                channels = list
                onChannelCountUpdated(list.size)
            }.onFailure {
                error = it.message ?: "Failed to load playlist"
            }
        }
    }

    LaunchedEffect(playlist.id) {
        loadPlaylist()
    }

    val groups = remember(channels) {
        listOf("All") + channels.map { it.group }.distinct().sorted()
    }
    val filtered = channels.filter {
        (selectedGroup == "All" || it.group == selectedGroup) &&
            (query.isBlank() || it.name.contains(query, true) || it.group.contains(query, true))
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = t.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(playlist.name, fontWeight = FontWeight.Black, fontSize = 18.sp, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${channels.size} channel(s) · M3U / M3U8", fontSize = 11.sp, color = t.textMuted, maxLines = 1)
            }
            IconButton(onClick = { runCatching { loadPlaylist() } }) {
                Icon(Icons.Rounded.Refresh, "Refresh", tint = t.accent)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search channels…") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (groups.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                groups.take(20).forEach { g ->
                    GlassPill(g, selectedGroup == g) { selectedGroup = g }
                }
            }
        }

        if (loading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = t.accent)
                Text("Parsing M3U playlist…", fontSize = 12.sp, color = t.textMuted)
            }
        }

        error?.let { err ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(err, color = t.danger, fontSize = 12.sp)
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(filtered) { ch ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onPlayStream(ch.streamUrl, ch.name, emptyMap()) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = t.accent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, fontWeight = FontWeight.SemiBold, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ch.group, fontSize = 11.sp, color = t.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SupportBadge("LIVE", t.danger)
                    }
                }
            }
        }
    }
}
