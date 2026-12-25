package com.neww.tunebridge.ui.screens

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.neww.tunebridge.ui.components.rememberHeroImageRequest
import com.neww.tunebridge.ui.components.rememberThumbImageRequest
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private fun formatTrackDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(safeMs) % 60
    return String.format("%d:%02d", minutes, seconds)
}

private fun formatPlaylistRuntime(tracks: List<TrackModel>): String? {
    val totalMs = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    if (totalMs <= 0L) return null
    val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(totalMs)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}H ${minutes}M" else "${totalMinutes} MIN"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onNavigateBack: () -> Unit,
    playerController: PlayerController = koinInject(),
    repository: LocalLibraryRepository = koinInject(),
    downloadRepository: DownloadRepository = koinInject()
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val tokens = AudioraTheme.tokens
    val primaryColor = MaterialTheme.colorScheme.primary

    var isDownloading by remember { mutableStateOf(false) }
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var showDeletePlaylistDialog by remember { mutableStateOf(false) }
    var selectedTrackIndex by remember { mutableIntStateOf(-1) }
    var selectedTrackForSheet by remember { mutableStateOf<TrackModel?>(null) }

    val playlists by repository.getPlaylists().collectAsState()
    val playlist = remember(playlists, playlistId) { playlists.find { it.id == playlistId } }

    val currentTrack by playerController.currentTrack.collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()
    val shuffleModeEnabled by playerController.shuffleModeEnabled.collectAsState()
    val downloads by downloadRepository.downloadedTracks.collectAsState()
    val likedSongs by repository.getLikedSongs().collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        // Cached lower-half ambient glow matching PlayerScreen without seam against hero arch
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val glowCenter = Offset(size.width * 0.5f, size.height * 0.78f)
                    val glowRadius = size.width * 0.68f
                    val brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.14f),
                            tokens.ambientGlowPrimary.copy(alpha = 0.16f),
                            tokens.ambientGlowSoft.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = glowCenter,
                        radius = glowRadius
                    )
                    onDrawBehind {
                        drawCircle(brush = brush, radius = glowRadius, center = glowCenter)
                    }
                }
        )

        val loadedPlaylist = playlist
        if (loadedPlaylist == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = primaryColor)
            }
        } else {
            val tracks = loadedPlaylist.tracks
            val listState = rememberLazyListState()
            LaunchedEffect(loadedPlaylist.id, tracks.size) {
                prefetchTrackThumbnails(context, tracks, startIndex = 0, limit = 24)
            }
            LaunchedEffect(listState, tracks) {
                snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                    .distinctUntilChanged()
                    .collect { lastVisible ->
                        prefetchTrackThumbnails(
                            context,
                            tracks,
                            startIndex = (lastVisible - 1).coerceAtLeast(0),
                            limit = 18
                        )
                    }
            }
            val downloadedIds = remember(downloads) { downloads.mapTo(HashSet()) { it.id } }
            val allDownloaded = remember(tracks, downloadedIds) {
                tracks.isNotEmpty() && tracks.all { it.id in downloadedIds }
            }
            val isPlaylistPlaying = remember(isPlaying, currentTrack, tracks) {
                isPlaying && currentTrack != null && tracks.any { it.id == currentTrack?.id }
            }
            val runtimeLabel = remember(tracks) { formatPlaylistRuntime(tracks) }

            val triggerDownloadAll = {
                if (tracks.isNotEmpty() && !allDownloaded && !isDownloading) {
                    isDownloading = true
                    coroutineScope.launch {
                        tracks.forEach { track ->
                            if (downloadRepository.getDownloadedFilePath(track.id) == null) {
                                downloadRepository.downloadTrack(track)
                            }
                        }
                        isDownloading = false
                        Toast.makeText(context, "Playlist saved for offline playback", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
                item(key = "playlistHeader", contentType = "header") {
                    PlaylistHeroHeader(
                        playlist = loadedPlaylist,
                        tracks = tracks,
                        runtimeLabel = runtimeLabel,
                        isPlaylistPlaying = isPlaylistPlaying,
                        shuffleEnabled = shuffleModeEnabled,
                        allDownloaded = allDownloaded,
                        isDownloading = isDownloading,
                        primaryColor = primaryColor,
                        onPlayAll = {
                            if (tracks.isEmpty()) {
                                Toast.makeText(context, "Add tracks to play this playlist", Toast.LENGTH_SHORT).show()
                            } else if (isPlaylistPlaying) {
                                playerController.togglePlayPause()
                            } else {
                                playerController.playQueue(tracks, 0)
                            }
                        },
                        onShufflePlay = {
                            if (tracks.isNotEmpty()) {
                                playerController.playQueue(tracks.shuffled(), 0)
                            }
                        },
                        onDownloadAll = triggerDownloadAll
                    )
                }

                if (tracks.isEmpty()) {
                    item(key = "emptyPlaylist", contentType = "empty") {
                        val cardShape = remember { RoundedCornerShape(22.dp) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .background(tokens.glassSurface, cardShape)
                                .border(1.dp, tokens.glassBorder, cardShape)
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No tracks in this playlist yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Search for tracks and use the 3-dots menu to add them here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = tracks,
                        key = { index, song -> "${song.id}_$index" },
                        contentType = { _, _ -> "track" }
                    ) { index, song ->
                        PlaylistTrackRow(
                            index = index,
                            track = song,
                            isCurrentTrack = currentTrack?.id == song.id,
                            primaryColor = primaryColor,
                            onClick = { playerController.playQueue(tracks, index) },
                            onMoreClick = {
                                selectedTrackIndex = index
                                selectedTrackForSheet = song
                            }
                        )
                    }
                }
            }
        }

        // Fixed Floating Top Navigation & Options Bar matching PlayerScreen
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .topSafeBarPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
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

            if (playlist != null) {
                GlassCircleButton(
                    onClick = { showPlaylistMenu = true },
                    size = 44.dp,
                    containerColor = tokens.playerTopButtonSurface
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Playlist Options",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    val loadedPlaylist = playlist
    if (showPlaylistMenu && loadedPlaylist != null) {
        val tracks = loadedPlaylist.tracks
        val downloadedIds = remember(downloads) { downloads.mapTo(HashSet()) { it.id } }
        val allDownloaded = tracks.isNotEmpty() && tracks.all { it.id in downloadedIds }

        ModalBottomSheet(
            onDismissRequest = { showPlaylistMenu = false },
            containerColor = tokens.surface,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = loadedPlaylist.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${loadedPlaylist.ownerName} • ${tracks.size} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
                HorizontalDivider(color = tokens.glassBorder, modifier = Modifier.padding(vertical = 4.dp))

                PlaylistSheetOptionRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Play All",
                    subtitle = if (tracks.isEmpty()) "No tracks available" else "Start from track 01",
                    iconTint = primaryColor,
                    onClick = {
                        showPlaylistMenu = false
                        if (tracks.isNotEmpty()) playerController.playQueue(tracks, 0)
                    }
                )
                PlaylistSheetOptionRow(
                    icon = Icons.Rounded.Shuffle,
                    title = "Shuffle Play",
                    subtitle = "Mix up the queue order",
                    iconTint = primaryColor,
                    onClick = {
                        showPlaylistMenu = false
                        if (tracks.isNotEmpty()) playerController.playQueue(tracks.shuffled(), 0)
                    }
                )
                PlaylistSheetOptionRow(
                    icon = if (allDownloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                    title = if (allDownloaded) "All Tracks Saved" else "Download Playlist",
                    subtitle = if (allDownloaded) "Ready for offline listening" else "Save all tracks on device",
                    iconTint = primaryColor,
                    onClick = {
                        showPlaylistMenu = false
                        if (tracks.isNotEmpty() && !allDownloaded && !isDownloading) {
                            isDownloading = true
                            coroutineScope.launch {
                                tracks.forEach { track ->
                                    if (downloadRepository.getDownloadedFilePath(track.id) == null) {
                                        downloadRepository.downloadTrack(track)
                                    }
                                }
                                isDownloading = false
                                Toast.makeText(context, "Playlist saved for offline playback", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
                PlaylistSheetOptionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Delete Playlist",
                    subtitle = "Remove this playlist from your library",
                    iconTint = MaterialTheme.colorScheme.error,
                    onClick = {
                        showPlaylistMenu = false
                        showDeletePlaylistDialog = true
                    }
                )
            }
        }
    }

    if (showDeletePlaylistDialog && loadedPlaylist != null) {
        AlertDialog(
            onDismissRequest = { showDeletePlaylistDialog = false },
            containerColor = tokens.surface,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Delete Playlist", fontWeight = FontWeight.Bold) },
            text = { Text("Remove '${loadedPlaylist.name}' from your library?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeletePlaylistDialog = false
                        coroutineScope.launch {
                            repository.removePlaylist(loadedPlaylist.id)
                            onNavigateBack()
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlaylistDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.72f))
                }
            }
        )
    }

    val sheetTrack = selectedTrackForSheet
    if (sheetTrack != null && loadedPlaylist != null) {
        val isLiked = likedSongs.any { it.id == sheetTrack.id }
        val isDownloaded = downloads.any { it.id == sheetTrack.id }
        val thumbRequest = rememberThumbImageRequest(sheetTrack.albumArtUrl)

        ModalBottomSheet(
            onDismissRequest = { selectedTrackForSheet = null },
            containerColor = tokens.surface,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = sheetTrack.title,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sheetTrack.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = sheetTrack.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = tokens.glassBorder, modifier = Modifier.padding(vertical = 4.dp))

                PlaylistSheetOptionRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Play Now",
                    subtitle = "Start playlist from this track",
                    iconTint = primaryColor,
                    onClick = {
                        val playIdx = selectedTrackIndex.takeIf { it in loadedPlaylist.tracks.indices } ?: 0
                        selectedTrackForSheet = null
                        playerController.playQueue(loadedPlaylist.tracks, playIdx)
                    }
                )
                PlaylistSheetOptionRow(
                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    title = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                    subtitle = if (isLiked) "Saved in your Liked Songs" else "Save to Liked Songs",
                    iconTint = primaryColor,
                    onClick = {
                        coroutineScope.launch {
                            if (isLiked) {
                                repository.removeLikedSong(sheetTrack.id)
                                Toast.makeText(context, "Removed from Liked Songs", Toast.LENGTH_SHORT).show()
                            } else {
                                repository.saveLikedSong(sheetTrack)
                                Toast.makeText(context, "Added to Liked Songs", Toast.LENGTH_SHORT).show()
                            }
                        }
                        selectedTrackForSheet = null
                    }
                )
                PlaylistSheetOptionRow(
                    icon = if (isDownloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                    title = if (isDownloaded) "Saved Offline" else "Download Track",
                    subtitle = if (isDownloaded) "Available offline" else "Save track for offline listening",
                    iconTint = primaryColor,
                    onClick = {
                        selectedTrackForSheet = null
                        if (!isDownloaded) {
                            coroutineScope.launch {
                                val ok = downloadRepository.downloadTrack(sheetTrack)
                                Toast.makeText(
                                    context,
                                    if (ok) "Downloaded" else "Download failed",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                )
                PlaylistSheetOptionRow(
                    icon = Icons.Rounded.Delete,
                    title = "Remove from Playlist",
                    subtitle = "Take off '${loadedPlaylist.name}'",
                    iconTint = MaterialTheme.colorScheme.error,
                    onClick = {
                        val removeIdx = selectedTrackIndex
                        selectedTrackForSheet = null
                        coroutineScope.launch {
                            val updatedTracks = if (removeIdx in loadedPlaylist.tracks.indices) {
                                loadedPlaylist.tracks.filterIndexed { i, _ -> i != removeIdx }
                            } else {
                                loadedPlaylist.tracks.filterNot { it.id == sheetTrack.id }
                            }
                            repository.savePlaylist(
                                loadedPlaylist.copy(
                                    tracks = updatedTracks,
                                    trackCount = updatedTracks.size
                                )
                            )
                            Toast.makeText(context, "Removed from playlist", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PlaylistHeroHeader(
    playlist: PlaylistModel,
    tracks: List<TrackModel>,
    runtimeLabel: String?,
    isPlaylistPlaying: Boolean,
    shuffleEnabled: Boolean,
    allDownloaded: Boolean,
    isDownloading: Boolean,
    primaryColor: Color,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onDownloadAll: () -> Unit
) {
    val tokens = AudioraTheme.tokens
    val density = LocalDensity.current

    val effectiveCoverUrl = remember(playlist.imageUrl, tracks) {
        playlist.imageUrl?.takeIf { !it.contains("via.placeholder.com", ignoreCase = true) && it.isNotBlank() }
            ?: tracks.firstOrNull()?.albumArtUrl
    }
    val coverRequest = rememberHeroImageRequest(effectiveCoverUrl, sizePx = 720)

    val heroHeight = 330.dp
    val archRadiusRatio = 0.84f

    val paintFlags = Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG or Paint.SUBPIXEL_TEXT_FLAG
    val archTagPaint = remember(density, primaryColor) {
        TextPaint(paintFlags).apply {
            textSize = with(density) { 9.8.sp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.22f
            color = primaryColor.toArgb()
            textAlign = Paint.Align.CENTER
        }
    }
    val archMetaPaint = remember(density) {
        TextPaint(paintFlags).apply {
            textSize = with(density) { 10.8.sp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.10f
            color = android.graphics.Color.argb(218, 255, 255, 255)
            textAlign = Paint.Align.CENTER
        }
    }
    val arcPath = remember { android.graphics.Path() }
    val arcOval = remember { RectF() }

    val metaArcRaw = remember(playlist.ownerName, tracks.size) {
        val countStr = String.format("%02d", tracks.size)
        "BY ${playlist.ownerName.uppercase()}  •  $countStr TRACKS"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val rArtDp = maxWidth * archRadiusRatio
            val halfW = maxWidth / 2f
            val dyDp = sqrt((rArtDp.value * rArtDp.value - halfW.value * halfW.value).coerceAtLeast(0f)).dp
            val archRiseDp = rArtDp - dyDp
            val domeBadgeTopPadding = (heroHeight - archRiseDp + 12.dp).coerceAtLeast(242.dp)

            // 1. Edge-to-edge Hero Artwork + Cached Concave Arch Cutout + Curved Metadata Arc
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .clipToBounds()
                    .background(tokens.surface)
            ) {
                if (effectiveCoverUrl != null) {
                    AsyncImage(
                        model = coverRequest,
                        contentDescription = "${playlist.name} Cover",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    // Atmospheric geometric monogram hero for empty playlists without artwork
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val glowCenter = Offset(size.width * 0.5f, size.height * 0.42f)
                                val glowRadius = size.width * 0.65f
                                val glow = Brush.radialGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.24f),
                                        tokens.ambientGlowPrimary.copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    center = glowCenter,
                                    radius = glowRadius
                                )
                                val ringRadius = size.width * 0.22f
                                val ringStroke = Stroke(width = 1.5.dp.toPx())
                                onDrawBehind {
                                    drawRect(brush = glow)
                                    drawCircle(
                                        color = primaryColor.copy(alpha = 0.20f),
                                        radius = ringRadius,
                                        center = glowCenter,
                                        style = ringStroke
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = playlist.name.firstOrNull()?.uppercase() ?: "P",
                            fontSize = 84.sp,
                            fontWeight = FontWeight.Black,
                            color = primaryColor.copy(alpha = 0.36f),
                            modifier = Modifier.padding(bottom = 52.dp)
                        )
                    }
                }

                // Cached vignette scrim + concave arch cutout + double hairline rings + radial dial ticks
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val vignette = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.36f),
                                    0.38f to Color.Transparent,
                                    0.76f to tokens.background.copy(alpha = 0.78f),
                                    1.0f to tokens.background.copy(alpha = 0.98f)
                                )
                            )
                            val w = size.width
                            val h = size.height
                            val rArt = w * archRadiusRatio
                            val hw = w / 2f
                            val dy = sqrt((rArt * rArt - hw * hw).coerceAtLeast(0f))
                            val cy = h + dy
                            val startDeg = Math.toDegrees(atan2(h - cy, -hw).toDouble()).toFloat()
                            val endDeg = Math.toDegrees(atan2(h - cy, w - hw).toDouble()).toFloat()
                            val archBounds = Rect(hw - rArt, cy - rArt, hw + rArt, cy + rArt)
                            val archCutout = Path().apply {
                                moveTo(0f, h)
                                arcTo(
                                    rect = archBounds,
                                    startAngleDegrees = startDeg,
                                    sweepAngleDegrees = endDeg - startDeg,
                                    forceMoveTo = false
                                )
                                lineTo(0f, h)
                                close()
                            }
                            val innerRingRadius = rArt + 50.dp.toPx()
                            val archTopLeft = Offset(hw - rArt, cy - rArt)
                            val archSize = Size(rArt * 2f, rArt * 2f)
                            val innerTopLeft = Offset(hw - innerRingRadius, cy - innerRingRadius)
                            val innerSize = Size(innerRingRadius * 2f, innerRingRadius * 2f)
                            val outerStroke = Stroke(width = 1.5.dp.toPx())
                            val innerStroke = Stroke(width = 1.dp.toPx())

                            val spotlightCenter = Offset(hw, cy - (rArt + 22.dp.toPx()))
                            val spotlightRadius = 82.dp.toPx()
                            val spotlightBrush = Brush.radialGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = 0.12f),
                                    Color.Transparent
                                ),
                                center = spotlightCenter,
                                radius = spotlightRadius
                            )

                            val tickInner = rArt + 3.dp.toPx()
                            val tickOuter = rArt + 8.dp.toPx()
                            val tickStroke = 1.2.dp.toPx()
                            val centerTickStroke = 2.4.dp.toPx()
                            val centerTickStart = Offset(hw, cy - (rArt + 2.dp.toPx()))
                            val centerTickEnd = Offset(hw, cy - (rArt + 11.dp.toPx()))

                            onDrawBehind {
                                drawRect(brush = vignette)
                                drawPath(path = archCutout, color = tokens.background)
                                drawCircle(
                                    brush = spotlightBrush,
                                    radius = spotlightRadius,
                                    center = spotlightCenter
                                )
                                drawArc(
                                    color = Color.White.copy(alpha = 0.18f),
                                    startAngle = startDeg,
                                    sweepAngle = endDeg - startDeg,
                                    useCenter = false,
                                    topLeft = archTopLeft,
                                    size = archSize,
                                    style = outerStroke
                                )
                                drawArc(
                                    color = Color.White.copy(alpha = 0.08f),
                                    startAngle = startDeg,
                                    sweepAngle = endDeg - startDeg,
                                    useCenter = false,
                                    topLeft = innerTopLeft,
                                    size = innerSize,
                                    style = innerStroke
                                )

                                var deg = 232f
                                while (deg <= 308f) {
                                    val edgeDist = abs(deg - 270f) / 38f
                                    val tickAlpha = (1f - edgeDist).coerceIn(0f, 1f) * 0.26f
                                    if (tickAlpha > 0.02f && abs(deg - 270f) > 2.5f) {
                                        val rad = deg * PI / 180.0
                                        val cosA = cos(rad).toFloat()
                                        val sinA = sin(rad).toFloat()
                                        drawLine(
                                            color = Color.White.copy(alpha = tickAlpha),
                                            start = Offset(hw + tickInner * cosA, cy + tickInner * sinA),
                                            end = Offset(hw + tickOuter * cosA, cy + tickOuter * sinA),
                                            strokeWidth = tickStroke,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    deg += 6.5f
                                }

                                drawLine(
                                    color = primaryColor,
                                    start = centerTickStart,
                                    end = centerTickEnd,
                                    strokeWidth = centerTickStroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                )

                // Curved typography hugging the arch rim (PLAYLIST tag + owner / count)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val rArt = w * archRadiusRatio
                    val hw = w / 2f
                    val dy = sqrt((rArt * rArt - hw * hw).coerceAtLeast(0f))
                    val cy = h + dy

                    val rTag = rArt + 32.dp.toPx()
                    val rMeta = rArt + 16.dp.toPx()

                    val metaSweep = 54f
                    val metaArcLen = (rMeta * Math.toRadians(metaSweep.toDouble())).toFloat()
                    val ellipsizedMeta = TextUtils.ellipsize(
                        metaArcRaw,
                        archMetaPaint,
                        metaArcLen * 0.92f,
                        TextUtils.TruncateAt.END
                    ).toString()

                    drawIntoCanvas { canvas ->
                        arcOval.set(hw - rTag, cy - rTag, hw + rTag, cy + rTag)
                        arcPath.reset()
                        arcPath.addArc(arcOval, 270f - 18f, 36f)
                        canvas.nativeCanvas.drawTextOnPath("PLAYLIST", arcPath, 0f, 0f, archTagPaint)

                        arcOval.set(hw - rMeta, cy - rMeta, hw + rMeta, cy + rMeta)
                        arcPath.reset()
                        arcPath.addArc(arcOval, 270f - metaSweep / 2f, metaSweep)
                        canvas.nativeCanvas.drawTextOnPath(ellipsizedMeta, arcPath, 0f, 0f, archMetaPaint)
                    }
                }
            }

            // 2. Dome status eyebrow + Title + Description + Glowing Action Hub
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = domeBadgeTopPadding, start = 28.dp, end = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val statusLine = buildList {
                    if (runtimeLabel != null) add(runtimeLabel)
                    add(if (allDownloaded) "OFFLINE READY" else "${tracks.size} SONGS")
                }.joinToString("  •  ")

                Text(
                    text = statusLine,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp,
                    color = Color.White.copy(alpha = 0.58f),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    letterSpacing = (-0.5).sp
                )

                val customDescription = playlist.description
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && !it.equals("Created by you", ignoreCase = true) }

                if (customDescription != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = customDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.66f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 3. Signature Glowing Trio Hub (Shuffle - Play All - Save All)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlaylistSideHubAction(
                        icon = Icons.Rounded.Shuffle,
                        label = "SHUFFLE",
                        active = shuffleEnabled,
                        enabled = tracks.isNotEmpty(),
                        accentColor = primaryColor,
                        onClick = onShufflePlay
                    )

                    PlaylistPlayHubButton(
                        isPlayingThisPlaylist = isPlaylistPlaying,
                        enabled = tracks.isNotEmpty(),
                        accentColor = primaryColor,
                        onClick = onPlayAll
                    )

                    PlaylistSideHubAction(
                        icon = if (allDownloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                        label = if (isDownloading) "SAVING" else if (allDownloaded) "SAVED" else "SAVE ALL",
                        active = allDownloaded,
                        enabled = tracks.isNotEmpty() && !allDownloaded && !isDownloading,
                        isLoading = isDownloading,
                        accentColor = primaryColor,
                        onClick = onDownloadAll
                    )
                }
            }
        }

        // 4. Tracklist Architectural Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TRACKLIST",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                color = primaryColor
            )
            Text(
                text = "${String.format("%02d", tracks.size)} TRACKS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.2.sp,
                color = Color.White.copy(alpha = 0.50f)
            )
        }
    }
}

@Composable
private fun PlaylistPlayHubButton(
    isPlayingThisPlaylist: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(96.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isPlayingThisPlaylist) {
                PlaylistHubPlayingGlow(accentColor = accentColor)
            } else {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .drawWithCache {
                            val brush = Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = if (enabled) 0.22f else 0.08f),
                                    accentColor.copy(alpha = if (enabled) 0.06f else 0.02f),
                                    Color.Transparent
                                )
                            )
                            onDrawBehind { drawCircle(brush = brush) }
                        }
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val ringAlpha = if (enabled) 1f else 0.35f
                drawCircle(
                    color = accentColor.copy(alpha = 0.14f * ringAlpha),
                    radius = 44.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.3.dp.toPx())
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.26f * ringAlpha),
                    radius = 36.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.3.dp.toPx())
                )
            }

            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Color.White else Color.White.copy(alpha = 0.24f), CircleShape)
                    .clickable(
                        enabled = enabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlayingThisPlaylist) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlayingThisPlaylist) "Pause" else "Play All",
                    tint = Color(0xFF0A0A0A),
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (isPlayingThisPlaylist) "PLAYING" else "PLAY ALL",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            color = if (isPlayingThisPlaylist) accentColor else Color.White.copy(alpha = if (enabled) 0.88f else 0.36f)
        )
    }
}

@Composable
private fun PlaylistHubPlayingGlow(accentColor: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "playlistHubGlow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.26f,
        targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "playlistGlowAlpha"
    )
    Box(
        modifier = Modifier
            .size(96.dp)
            .graphicsLayer { alpha = glowAlpha }
            .drawWithCache {
                val brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor,
                        accentColor.copy(alpha = 0.40f),
                        accentColor.copy(alpha = 0.10f),
                        Color.Transparent
                    )
                )
                onDrawBehind { drawCircle(brush = brush) }
            }
    )
}

@Composable
private fun PlaylistSideHubAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    isLoading: Boolean = false,
    accentColor: Color,
    onClick: () -> Unit
) {
    val tokens = AudioraTheme.tokens
    val iconTint = when {
        active -> accentColor
        enabled -> Color.White.copy(alpha = 0.90f)
        else -> Color.White.copy(alpha = 0.34f)
    }
    val borderColor = if (active) accentColor.copy(alpha = 0.72f) else tokens.glassBorder

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(tokens.playerControlSurface, CircleShape)
                .border(1.dp, borderColor, CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = accentColor,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.0.sp,
            color = if (active) accentColor else Color.White.copy(alpha = if (enabled) 0.68f else 0.34f)
        )
    }
}

@Composable
private fun PlaylistTrackRow(
    index: Int,
    track: TrackModel,
    isCurrentTrack: Boolean,
    primaryColor: Color,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val tokens = AudioraTheme.tokens
    val rowShape = remember { RoundedCornerShape(18.dp) }
    val thumbShape = remember { RoundedCornerShape(12.dp) }
    val numberText = remember(index) { String.format("%02d", index + 1) }

    val rowBg = if (isCurrentTrack) primaryColor.copy(alpha = 0.11f) else tokens.glassSurface
    val rowBorder = if (isCurrentTrack) primaryColor.copy(alpha = 0.55f) else tokens.glassBorder

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .background(rowBg, rowShape)
            .border(1.dp, rowBorder, rowShape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = numberText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isCurrentTrack) primaryColor else Color.White.copy(alpha = 0.44f),
            modifier = Modifier.width(26.dp),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.width(8.dp))

        FastCachedThumbImage(
            url = track.albumArtUrl,
            contentDescription = track.title,
            modifier = Modifier
                .size(48.dp)
                .clip(thumbShape)
                .background(MaterialTheme.colorScheme.surfaceVariant, thumbShape),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrentTrack) primaryColor else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (track.durationMs > 0L) {
            Text(
                text = formatTrackDuration(track.durationMs),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isCurrentTrack) primaryColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.50f),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Track Options",
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PlaylistSheetOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    onClick: () -> Unit
) {
    val tokens = AudioraTheme.tokens
    val rowShape = remember { RoundedCornerShape(16.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.glassSurface, rowShape)
            .border(1.dp, tokens.glassBorder, rowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.60f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
