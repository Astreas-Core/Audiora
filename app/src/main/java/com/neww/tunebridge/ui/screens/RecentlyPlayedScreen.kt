package com.neww.tunebridge.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.neww.tunebridge.core.db.LocalLibraryRepository
import com.neww.tunebridge.core.models.PlaylistModel
import com.neww.tunebridge.core.models.TrackModel
import com.neww.tunebridge.core.player.PlayerController
import com.neww.tunebridge.core.services.DownloadRepository
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.FastCachedThumbImage
import com.neww.tunebridge.ui.components.GlassCircleButton
import com.neww.tunebridge.ui.components.prefetchTrackThumbnails
import com.neww.tunebridge.ui.components.rememberThumbImageRequest
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.UUID
import java.util.concurrent.TimeUnit

private fun formatRecentTrackDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(safeMs) % 60
    return String.format("%d:%02d", minutes, seconds)
}

private fun formatRecentRuntime(tracks: List<TrackModel>): String? {
    val totalMs = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    if (totalMs <= 0L) return null
    val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(totalMs)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}H ${minutes}M" else "${totalMinutes} MIN"
}

@Composable
fun RecentlyPlayedScreen(
    onNavigateBack: () -> Unit,
    playerController: PlayerController = koinInject(),
    repository: LocalLibraryRepository = koinInject(),
    downloadRepository: DownloadRepository = koinInject()
) {
    val recentTracks by repository.getRecentTracks().collectAsState()
    val currentTrack by playerController.currentTrack.collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()
    val context = LocalContext.current
    val tokens = AudioraTheme.tokens
    val primaryColor = MaterialTheme.colorScheme.primary

    var sheetTrack by remember { mutableStateOf<TrackModel?>(null) }
    var sheetTrackIndex by remember { mutableIntStateOf(-1) }

    val listState = rememberLazyListState()
    LaunchedEffect(recentTracks) {
        prefetchTrackThumbnails(context, recentTracks, startIndex = 0, limit = 24)
    }
    LaunchedEffect(listState, recentTracks) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                prefetchTrackThumbnails(
                    context,
                    recentTracks,
                    startIndex = (lastVisible - 2).coerceAtLeast(0),
                    limit = 18
                )
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .topSafeBarPadding()
    ) {
        // Top Header matching Library/Search/Player styling
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassCircleButton(
                onClick = onNavigateBack,
                size = 44.dp,
                containerColor = tokens.playerTopButtonSurface
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "HISTORY  •  PLAYBACK",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                    color = primaryColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Recently Played",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp
                )
            }
        }

        if (recentTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .padding(bottom = 100.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(tokens.glassSurface, CircleShape)
                            .border(1.dp, tokens.glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No listening history yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tracks you play will show up here for quick replay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val isHistoryPlaying = remember(isPlaying, currentTrack, recentTracks) {
                isPlaying && currentTrack != null && recentTracks.any { it.id == currentTrack?.id }
            }
            val runtimeLabel = remember(recentTracks) { formatRecentRuntime(recentTracks) }
            val cardShape = remember { RoundedCornerShape(26.dp) }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 120.dp)
            ) {
                item(key = "recent_hero", contentType = "hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(cardShape)
                            .background(tokens.glassSurface)
                            .drawWithCache {
                                val glowCenter = Offset(size.width * 0.85f, size.height * 0.50f)
                                val glowRadius = size.width * 0.55f
                                val glowBrush = Brush.radialGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = if (isHistoryPlaying) 0.22f else 0.14f),
                                        tokens.ambientGlowPrimary.copy(alpha = 0.10f),
                                        Color.Transparent
                                    ),
                                    center = glowCenter,
                                    radius = glowRadius
                                )
                                onDrawBehind { drawRect(brush = glowBrush) }
                            }
                            .border(
                                width = 1.dp,
                                color = if (isHistoryPlaying) primaryColor.copy(alpha = 0.55f) else tokens.glassBorder,
                                shape = cardShape
                            )
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "HISTORY  •  ${String.format("%02d", recentTracks.size)} TRACKS",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    color = primaryColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Recent Rotation",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = buildList {
                                        if (runtimeLabel != null) add(runtimeLabel)
                                        add(if (isHistoryPlaying) "NOW PLAYING" else "REPLAY ANYTIME")
                                    }.joinToString("  •  "),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 1.2.sp,
                                    color = Color.White.copy(alpha = 0.58f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(tokens.playerControlSurface, CircleShape)
                                        .border(1.dp, tokens.glassBorder, CircleShape)
                                        .clickable { playerController.playQueue(recentTracks.shuffled(), 0) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle Recent",
                                        tint = Color.White.copy(alpha = 0.90f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier.size(56.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .border(1.2.dp, primaryColor.copy(alpha = 0.30f), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.White, CircleShape)
                                            .clickable {
                                                if (isHistoryPlaying) {
                                                    playerController.togglePlayPause()
                                                } else {
                                                    playerController.playQueue(recentTracks, 0)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isHistoryPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isHistoryPlaying) "Pause" else "Play All",
                                            tint = Color(0xFF0A0A0A),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "recent_section_header", contentType = "sectionHeader") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECENT STREAM",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = primaryColor
                        )
                        Text(
                            text = "${String.format("%02d", recentTracks.size)} SONGS",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.2.sp,
                            color = Color.White.copy(alpha = 0.48f)
                        )
                    }
                }

                itemsIndexed(
                    items = recentTracks,
                    key = { index, track -> "recent_${index}_${track.id}" },
                    contentType = { _, _ -> "recentRow" }
                ) { index, track ->
                    RecentTrackStreamRow(
                        index = index,
                        track = track,
                        isCurrentTrack = currentTrack?.id == track.id,
                        showDivider = index < recentTracks.lastIndex,
                        primaryColor = primaryColor,
                        onClick = { playerController.playQueue(recentTracks, index) },
                        onMoreClick = {
                            sheetTrackIndex = index
                            sheetTrack = track
                        }
                    )
                }
            }
        }
    }

    val activeTrack = sheetTrack
    if (activeTrack != null) {
        RecentTrackOptionsSheet(
            activeTrack = activeTrack,
            trackIndex = sheetTrackIndex,
            recentTracks = recentTracks,
            playerController = playerController,
            repository = repository,
            downloadRepository = downloadRepository,
            onDismiss = { sheetTrack = null }
        )
    }
}

@Composable
private fun RecentTrackStreamRow(
    index: Int,
    track: TrackModel,
    isCurrentTrack: Boolean,
    showDivider: Boolean,
    primaryColor: Color,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val thumbShape = remember { RoundedCornerShape(12.dp) }
    val numberText = remember(index) { String.format("%02d", index + 1) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isCurrentTrack) primaryColor.copy(alpha = 0.08f) else Color.Transparent)
            .drawBehind {
                if (showDivider) {
                    val strokePx = 0.6.dp.toPx()
                    val y = size.height - strokePx / 2f
                    drawLine(
                        color = Color.White.copy(alpha = 0.06f),
                        start = Offset(56.dp.toPx(), y),
                        end = Offset(size.width - 20.dp.toPx(), y),
                        strokeWidth = strokePx
                    )
                }
            }
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = numberText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isCurrentTrack) primaryColor else Color.White.copy(alpha = 0.40f),
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.width(8.dp))

        FastCachedThumbImage(
            url = track.albumArtUrl,
            contentDescription = track.title,
            modifier = Modifier
                .size(50.dp)
                .clip(thumbShape)
                .background(MaterialTheme.colorScheme.surfaceVariant, thumbShape)
                .then(
                    if (isCurrentTrack) Modifier.border(1.5.dp, primaryColor, thumbShape)
                    else Modifier
                ),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(13.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrentTrack) primaryColor else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.60f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (track.durationMs > 0L) {
            Text(
                text = formatRecentTrackDuration(track.durationMs),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isCurrentTrack) primaryColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Track Options",
                tint = Color.White.copy(alpha = 0.62f),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentTrackOptionsSheet(
    activeTrack: TrackModel,
    trackIndex: Int,
    recentTracks: List<TrackModel>,
    playerController: PlayerController,
    repository: LocalLibraryRepository,
    downloadRepository: DownloadRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val tokens = AudioraTheme.tokens
    val primaryColor = MaterialTheme.colorScheme.primary

    val likedSongs by repository.getLikedSongs().collectAsState()
    val playlists by repository.getPlaylists().collectAsState()
    val downloads by downloadRepository.downloadedTracks.collectAsState()

    var showPlaylistSelection by remember { mutableStateOf(false) }
    var showNewPlaylistInput by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var isDownloadingThis by remember { mutableStateOf(false) }

    val isLiked = likedSongs.any { it.id == activeTrack.id }
    val isDownloaded = downloads.any { it.id == activeTrack.id }
    val thumbRequest = rememberThumbImageRequest(activeTrack.albumArtUrl)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showPlaylistSelection) {
                    IconButton(
                        onClick = {
                            if (showNewPlaylistInput) showNewPlaylistInput = false
                            else showPlaylistSelection = false
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                AsyncImage(
                    model = thumbRequest,
                    contentDescription = activeTrack.title,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showPlaylistSelection) "Add to Playlist" else activeTrack.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showPlaylistSelection) activeTrack.title else activeTrack.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = tokens.glassBorder)
            Spacer(modifier = Modifier.height(6.dp))

            if (showPlaylistSelection) {
                if (showNewPlaylistInput) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        placeholder = { Text("Playlist Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = primaryColor,
                            unfocusedBorderColor = tokens.glassBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showNewPlaylistInput = false }) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            enabled = newPlaylistName.isNotBlank(),
                            onClick = {
                                val name = newPlaylistName.trim()
                                coroutineScope.launch {
                                    val created = PlaylistModel(
                                        id = UUID.randomUUID().toString(),
                                        name = name,
                                        description = "Created by you",
                                        imageUrl = activeTrack.albumArtUrl ?: "https://via.placeholder.com/300?text=Playlist",
                                        ownerName = "You",
                                        trackCount = 1,
                                        tracks = listOf(activeTrack)
                                    )
                                    repository.savePlaylist(created)
                                    Toast.makeText(context, "Added to $name", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                            }
                        ) {
                            Text("Create & Add", color = primaryColor, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    RecentSheetOptionRow(
                        icon = Icons.Rounded.Add,
                        title = "Create New Playlist",
                        subtitle = "Save this track in a new playlist",
                        iconTint = primaryColor,
                        onClick = { showNewPlaylistInput = true }
                    )

                    if (playlists.isEmpty()) {
                        Text(
                            text = "No existing playlists yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                        ) {
                            itemsIndexed(
                                items = playlists,
                                key = { index, playlist -> "rec_pl_${index}_${playlist.id}" }
                            ) { _, playlist ->
                                val alreadyIn = playlist.tracks.any { it.id == activeTrack.id }
                                RecentSheetOptionRow(
                                    icon = if (alreadyIn) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.QueueMusic,
                                    title = playlist.name,
                                    subtitle = if (alreadyIn) "Already in playlist" else "${playlist.trackCount} tracks",
                                    iconTint = primaryColor,
                                    onClick = {
                                        coroutineScope.launch {
                                            if (!alreadyIn) {
                                                val updated = playlist.tracks + activeTrack
                                                repository.savePlaylist(
                                                    playlist.copy(tracks = updated, trackCount = updated.size)
                                                )
                                                Toast.makeText(context, "Added to ${playlist.name}", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "Already in ${playlist.name}", Toast.LENGTH_SHORT).show()
                                            }
                                            onDismiss()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                Column {
                    RecentSheetOptionRow(
                        icon = Icons.Rounded.PlayArrow,
                        title = "Play Now",
                        subtitle = "Start playing this track",
                        iconTint = primaryColor,
                        onClick = {
                            val idx = trackIndex.takeIf { it in recentTracks.indices } ?: 0
                            playerController.playQueue(recentTracks, idx)
                            onDismiss()
                        }
                    )
                    RecentSheetOptionRow(
                        icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        title = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                        subtitle = if (isLiked) "Saved in your Liked Songs" else "Save to Liked Songs",
                        iconTint = primaryColor,
                        onClick = {
                            coroutineScope.launch {
                                if (isLiked) {
                                    repository.removeLikedSong(activeTrack.id)
                                    Toast.makeText(context, "Removed from Liked Songs", Toast.LENGTH_SHORT).show()
                                } else {
                                    repository.saveLikedSong(activeTrack)
                                    Toast.makeText(context, "Added to Liked Songs", Toast.LENGTH_SHORT).show()
                                }
                                onDismiss()
                            }
                        }
                    )
                    RecentSheetOptionRow(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        title = "Add to Playlist",
                        subtitle = "Choose or create a playlist",
                        iconTint = primaryColor,
                        onClick = { showPlaylistSelection = true }
                    )
                    RecentSheetOptionRow(
                        icon = if (isDownloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                        title = when {
                            isDownloadingThis -> "Downloading..."
                            isDownloaded -> "Downloaded"
                            else -> "Download for Offline"
                        },
                        subtitle = when {
                            isDownloadingThis -> "Saving audio file"
                            isDownloaded -> "Available offline in Downloads"
                            else -> "Save track to your device"
                        },
                        iconTint = primaryColor,
                        isLoading = isDownloadingThis,
                        onClick = {
                            if (!isDownloaded && !isDownloadingThis) {
                                isDownloadingThis = true
                                coroutineScope.launch {
                                    val success = downloadRepository.downloadTrack(activeTrack)
                                    isDownloadingThis = false
                                    Toast.makeText(
                                        context,
                                        if (success) "Downloaded successfully" else "Download failed",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                onDismiss()
                            } else if (isDownloaded) {
                                Toast.makeText(context, "Already downloaded", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSheetOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = iconTint,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
