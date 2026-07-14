package dev.neiro.desktop.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import dev.neiro.desktop.AppState
import dev.neiro.desktop.connect.NeiroConnectServer
import dev.neiro.desktop.data.api.AlbumDto
import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.data.prefs.DesktopPreferences
import dev.neiro.desktop.ui.theme.LocalNeiroDarkMode
import dev.neiro.desktop.ui.theme.LocalNeiroPalette
import dev.neiro.desktop.ui.theme.NeiroDivider
import dev.neiro.desktop.ui.theme.NeiroDividerLight
import dev.neiro.desktop.ui.theme.NeiroSurfaceHigh

@Composable
fun QueuePanel(visible: Boolean, onToggle: () -> Unit) {
    val palette         = LocalNeiroPalette.current
    val isDark          = LocalNeiroDarkMode.current
    val client          by AppState.client.collectAsState()
    val playerState     by AppState.player.state.collectAsState()
    val mobileClients   by NeiroConnectServer.connectedClients.collectAsState()
    val prefs           by DesktopPreferences.prefs.collectAsState()

    val song         = playerState.currentSong
    val queue        = playerState.queue
    val queueIndex   = playerState.queueIndex

    val dividerColor = if (isDark) NeiroDivider else NeiroDividerLight
    val panelBg      = if (isDark) palette.surface.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.9f)

    // Fetch full album info when song changes (for genre etc.)
    var albumInfo by remember { mutableStateOf<AlbumDto?>(null) }
    LaunchedEffect(song?.albumId) {
        albumInfo = song?.albumId?.let { client?.getAlbum(it) }
    }

    // Auto-scroll queue list to current track
    val listState = rememberLazyListState()
    LaunchedEffect(queueIndex) {
        if (queue.isNotEmpty()) listState.animateScrollToItem(queueIndex.coerceIn(0, queue.lastIndex))
    }

    val panelWidth by animateDpAsState(
        targetValue = if (visible) 270.dp else 36.dp,
        animationSpec = tween(220),
        label = "queuePanelWidth"
    )

    Row(modifier = Modifier.width(panelWidth).fillMaxHeight()) {

        // ── Collapse/expand strip ─────────────────────────────────────────
        VerticalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp)
        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight()
                .background(panelBg)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (visible) Icons.Default.ChevronRight else Icons.Default.QueueMusic,
                contentDescription = if (visible) "Einklappen" else "Warteschlange",
                tint = palette.textSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }

        // ── Panel content ─────────────────────────────────────────────────
        if (visible) {
            Column(
                modifier = Modifier
                    .width(234.dp)
                    .fillMaxHeight()
                    .background(Brush.verticalGradient(listOf(panelBg, panelBg)))
            ) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Wiedergabe",
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { DesktopPreferences.save(prefs.copy(autoDjEnabled = !prefs.autoDjEnabled)) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoMode,
                                contentDescription = "AutoDJ",
                                tint = if (prefs.autoDjEnabled) palette.accent else palette.textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (mobileClients > 0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.accent.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.PhoneAndroid,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (mobileClients == 1) "Verbunden" else "$mobileClients verbunden",
                                    color = palette.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp)

                if (queue.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Keine Wiedergabe", color = palette.textSecondary, fontSize = 13.sp)
                    }
                } else {
                    // ── Queue list (drag a row via its handle to reorder) ──
                    val density = LocalDensity.current
                    val rowHeightPx = with(density) { 54.dp.toPx() }
                    var draggedIndex by remember { mutableStateOf<Int?>(null) }
                    var dragOffsetY by remember { mutableStateOf(0f) }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(queue, key = { i, s -> "${i}_${s.id}" }) { index, track ->
                            val isDragged = index == draggedIndex
                            QueueTrackRow(
                                song      = track,
                                isCurrent = index == queueIndex,
                                client    = client?.let { c -> { id: String -> c.coverArtUrl(id) } },
                                palette   = palette,
                                onClick   = { AppState.player.playQueue(queue, index) },
                                modifier = Modifier
                                    .zIndex(if (isDragged) 1f else 0f)
                                    .graphicsLayer { translationY = if (isDragged) dragOffsetY else 0f },
                                onDragHandlePointer = Modifier.pointerInput(index, queue.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { draggedIndex = index; dragOffsetY = 0f },
                                        onDragEnd = { draggedIndex = null; dragOffsetY = 0f },
                                        onDragCancel = { draggedIndex = null; dragOffsetY = 0f },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val current = draggedIndex ?: return@detectDragGesturesAfterLongPress
                                            dragOffsetY += dragAmount.y
                                            val moveBy = (dragOffsetY / rowHeightPx).toInt()
                                            if (moveBy != 0) {
                                                val target = (current + moveBy).coerceIn(0, queue.lastIndex)
                                                if (target != current) {
                                                    AppState.player.reorderQueue(current, target)
                                                    draggedIndex = target
                                                    dragOffsetY -= moveBy * rowHeightPx
                                                }
                                            }
                                        }
                                    )
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp)

                    // ── Track / Album info ────────────────────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (song != null) {
                            Text(song.title, color = palette.textPrimary, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            InfoRow("Artist",  song.albumArtist ?: song.artist, palette)
                            InfoRow("Album",   song.album, palette)
                            InfoRow("Jahr",    song.year?.toString(), palette)
                            InfoRow("Format",  buildFormatString(song), palette)
                            albumInfo?.allGenres()?.takeIf { it.isNotEmpty() }?.let {
                                InfoRow("Genre", it.joinToString(", "), palette)
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor.copy(alpha = 0.5f), thickness = 0.5.dp)

                    // ── Album artwork ─────────────────────────────────────
                    song?.coverArt?.let { coverArtId ->
                        AsyncImage(
                            model = client?.coverArtUrl(coverArtId, size = 400),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .background(NeiroSurfaceHigh)
                        )
                    } ?: Box(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(NeiroSurfaceHigh)
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueTrackRow(
    song: SongDto,
    isCurrent: Boolean,
    client: ((String) -> String)?,
    palette: dev.neiro.desktop.ui.theme.NeiroPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDragHandlePointer: Modifier = Modifier
) {
    val bg = if (isCurrent) palette.accent.copy(alpha = 0.12f) else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.DragHandle,
            contentDescription = "Ziehen zum Sortieren",
            tint = palette.textSecondary.copy(alpha = 0.35f),
            modifier = Modifier.size(14.dp).then(onDragHandlePointer)
        )
        Spacer(Modifier.width(6.dp))
        AsyncImage(
            model = song.coverArt?.let { client?.invoke(it) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(4.dp)).background(NeiroSurfaceHigh)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                color = if (isCurrent) palette.accent else palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                song.artist ?: "",
                color = palette.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "%d:%02d".format(song.duration / 60, song.duration % 60),
            color = palette.textSecondary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String?, palette: dev.neiro.desktop.ui.theme.NeiroPalette) {
    if (value.isNullOrBlank()) return
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(label, color = palette.textSecondary, fontSize = 11.sp,
            modifier = Modifier.width(50.dp))
        Text(value, color = palette.textPrimary, fontSize = 11.sp,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun buildFormatString(song: SongDto): String {
    val parts = mutableListOf<String>()
    if (song.suffix.isNotBlank()) parts.add(song.suffix.uppercase())
    if ((song.bitRate ?: 0) > 0) parts.add("${song.bitRate} kbps")
    return parts.joinToString(" · ")
}
