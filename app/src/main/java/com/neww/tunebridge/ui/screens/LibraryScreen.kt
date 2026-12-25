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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import com.neww.tunebridge.core.db.LocalLibraryRepository
import com.neww.tunebridge.core.models.PlaylistModel
import com.neww.tunebridge.core.models.TrackModel
import com.neww.tunebridge.core.player.PlayerController
import com.neww.tunebridge.core.services.DownloadRepository
import com.neww.tunebridge.core.services.SpotifyScraper
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.FastCachedCardImage
import com.neww.tunebridge.ui.components.FastCachedThumbImage
import com.neww.tunebridge.ui.components.prefetchCardUrls
import com.neww.tunebridge.ui.components.prefetchTrackThumbnails
import com.neww.tunebridge.ui.components.rememberThumbImageRequest
import com.neww.tunebridge.ui.components.topSafeBarPadding
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.UUID
import java.util.concurrent.TimeUnit

private data class LibraryCollectionConfig(
    val keyPrefix: String,
    val eyebrowPrefix: String,
    val title: String,
    val sectionLabel: String,
    val emptyIcon: ImageVector,
    val emptyTitle: String,
    val emptySubtitle: String,
    val removeDialogTitle: String,
    val removeDialogAction: String,
    val removeSheetTitle: String,
    val removeSheetSubtitle: String,
    val isDownloadsTab: Boolean
)

private fun formatLibraryTrackDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(safeMs) % 60
    return String.format("%d:%02d", minutes, seconds)
}

private fun formatCollectionRuntime(songs: List<TrackModel>): String? {
    val totalMs = songs.sumOf { it.durationMs.coerceAtLeast(0L) }
    if (totalMs <= 0L) return null
    val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(totalMs)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}H ${minutes}M" else "${totalMinutes} MIN"
}

@Composable
fun LibraryScreen(
    onNavigateToPlaylist: (String) -> Unit,
    playerController: PlayerController = koinInject(),
    repository: LocalLibraryRepository = koinInject(),
    downloadRepository: DownloadRepository = koinInject(),
    spotifyScraper: SpotifyScraper = koinInject()
) {
    val tabs = remember { listOf("Liked Songs", "Playlists", "Downloads") }
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val selectedTabIndex = pagerState.currentPage

    val likedSongs by repository.getLikedSongs().collectAsState()
    val playlists by repository.getPlaylists().collectAsState()
    val downloads by downloadRepository.downloadedTracks.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    var showImportDialog by remember { mutableStateOf(false) }
    var spotifyUrl by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .topSafeBarPadding()
        ) {
            Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp)) {
                Text(
                    text = "AUDIO  •  VAULT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                    color = primaryColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Your Library",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = (-0.5).sp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                tabs.forEachIndexed { index, title ->
                    val selected = selectedTabIndex == index
                    val tokens = AudioraTheme.tokens
                    val bgColor = if (selected) primaryColor else tokens.glassSurface
                    val textColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bgColor)
                            .border(
                                1.dp,
                                if (selected) primaryColor else tokens.glassBorder,
                                CircleShape
                            )
                            .clickable { coroutineScope.launch { pagerState.scrollToPage(index) } }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                when (page) {
                    0 -> LikedSongsTab(
                        songs = likedSongs,
                        playerController = playerController,
                        repository = repository,
                        downloadRepository = downloadRepository
                    )
                    1 -> PlaylistsTab(
                        playlists = playlists,
                        onNavigateToPlaylist = onNavigateToPlaylist,
                        repository = repository
                    )
                    2 -> DownloadsTab(
                        songs = downloads,
                        playerController = playerController,
                        repository = repository,
                        downloadRepository = downloadRepository
                    )
                }
            }
        }

        if (selectedTabIndex == 1) {
            var showMenu by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 22.dp, bottom = 102.dp)
            ) {
                FloatingActionButton(
                    onClick = { showMenu = true },
                    shape = CircleShape,
                    containerColor = primaryColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Playlist")
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Create Empty Playlist") },
                        onClick = {
                            showMenu = false
                            showCreateDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Import from Spotify") },
                        onClick = {
                            showMenu = false
                            showImportDialog = true
                        }
                    )
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { if (!isImporting) showImportDialog = false },
            containerColor = AudioraTheme.tokens.surface,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Import Spotify Playlist", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Paste a Spotify playlist URL below to import it into Audiora.")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = spotifyUrl,
                        onValueChange = { spotifyUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("https://open.spotify.com/playlist/...") },
                        singleLine = true,
                        enabled = !isImporting,
                        shape = RoundedCornerShape(16.dp)
                    )
                    if (isImporting) {
                        Spacer(modifier = Modifier.height(16.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            color = primaryColor
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        isImporting = true
                        coroutineScope.launch {
                            try {
                                val imported = spotifyScraper.importFromUrl(spotifyUrl)
                                repository.savePlaylist(imported.second)
                                showImportDialog = false
                                spotifyUrl = ""
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                            isImporting = false
                        }
                    },
                    enabled = !isImporting && spotifyUrl.isNotBlank()
                ) {
                    Text("Import", color = primaryColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }, enabled = !isImporting) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = AudioraTheme.tokens.surface,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Create Playlist", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Enter a name for your new playlist.")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Playlist Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            val newPlaylist = PlaylistModel(
                                id = UUID.randomUUID().toString(),
                                name = newPlaylistName,
                                description = "Created by you",
                                imageUrl = "https://via.placeholder.com/300?text=Playlist",
                                ownerName = "You",
                                trackCount = 0
                            )
                            repository.savePlaylist(newPlaylist)
                            showCreateDialog = false
                            newPlaylistName = ""
                        }
                    },
                    enabled = newPlaylistName.isNotBlank()
                ) {
                    Text("Create", color = primaryColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun DownloadsTab(
    songs: List<TrackModel>,
    playerController: PlayerController,
    repository: LocalLibraryRepository,
    downloadRepository: DownloadRepository
) {
    val config = remember {
        LibraryCollectionConfig(
            keyPrefix = "dl",
            eyebrowPrefix = "OFFLINE",
            title = "Downloads",
            sectionLabel = "OFFLINE LIBRARY",
            emptyIcon = Icons.Rounded.Download,
            emptyTitle = "No downloads yet",
            emptySubtitle = "Download tracks to listen anywhere offline.",
            removeDialogTitle = "Delete Download",
            removeDialogAction = "Delete",
            removeSheetTitle = "Delete Download",
            removeSheetSubtitle = "Remove audio file from this device",
            isDownloadsTab = true
        )
    }
    LibraryTrackCollectionTab(
        songs = songs,
        config = config,
        playerController = playerController,
        repository = repository,
        downloadRepository = downloadRepository,
        onConfirmRemove = { song -> downloadRepository.removeDownload(song.id) }
    )
}

@Composable
fun LikedSongsTab(
    songs: List<TrackModel>,
    playerController: PlayerController,
    repository: LocalLibraryRepository,
    downloadRepository: DownloadRepository
) {
    val config = remember {
        LibraryCollectionConfig(
            keyPrefix = "liked",
            eyebrowPrefix = "FAVORITES",
            title = "Liked Songs",
            sectionLabel = "SAVED FAVORITES",
            emptyIcon = Icons.Rounded.FavoriteBorder,
            emptyTitle = "No liked songs yet",
            emptySubtitle = "Tap the heart on any track to save it here.",
            removeDialogTitle = "Remove Liked Song",
            removeDialogAction = "Remove",
            removeSheetTitle = "Remove from Liked Songs",
            removeSheetSubtitle = "Take off your Liked Songs collection",
            isDownloadsTab = false
        )
    }
    LibraryTrackCollectionTab(
        songs = songs,
        config = config,
        playerController = playerController,
        repository = repository,
        downloadRepository = downloadRepository,
        onConfirmRemove = { song -> repository.removeLikedSong(song.id) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryTrackCollectionTab(
    songs: List<TrackModel>,
    config: LibraryCollectionConfig,
    playerController: PlayerController,
    repository: LocalLibraryRepository,
    downloadRepository: DownloadRepository,
    onConfirmRemove: suspend (TrackModel) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val tokens = AudioraTheme.tokens
    val primaryColor = MaterialTheme.colorScheme.primary
    val currentTrack by playerController.currentTrack.collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()

    var trackToDelete by remember { mutableStateOf<TrackModel?>(null) }
    var sheetTrack by remember { mutableStateOf<TrackModel?>(null) }
    var sheetTrackIndex by remember { mutableIntStateOf(-1) }

    if (trackToDelete != null) {
        AlertDialog(
            onDismissRequest = { trackToDelete = null },
            containerColor = tokens.surface,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text(config.removeDialogTitle, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to remove '${trackToDelete?.title}'?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = trackToDelete
                        if (target != null) coroutineScope.launch { onConfirmRemove(target) }
                        trackToDelete = null
                    }
                ) {
                    Text(config.removeDialogAction, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { trackToDelete = null }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.72f))
                }
            }
        )
    }

    if (songs.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp)
                .padding(bottom = 80.dp),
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
                        imageVector = config.emptyIcon,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = config.emptyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = config.emptySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val listState = rememberLazyListState()
    LaunchedEffect(songs) {
        prefetchTrackThumbnails(context, songs, startIndex = 0, limit = 24)
    }
    LaunchedEffect(listState, songs) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                val songStart = (lastVisible - 2).coerceAtLeast(0)
                prefetchTrackThumbnails(context, songs, startIndex = songStart, limit = 18)
            }
    }

    val isCollectionPlaying = remember(isPlaying, currentTrack, songs) {
        isPlaying && currentTrack != null && songs.any { it.id == currentTrack?.id }
    }
    val runtimeLabel = remember(songs) { formatCollectionRuntime(songs) }
    val cardShape = remember { RoundedCornerShape(26.dp) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp)
    ) {
        // Straight editorial spotlight card with concentric Play Hub (NO curves)
        item(key = "${config.keyPrefix}_hero", contentType = "collectionHero") {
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
                                primaryColor.copy(alpha = if (isCollectionPlaying) 0.22f else 0.14f),
                                tokens.ambientGlowPrimary.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = glowCenter,
                            radius = glowRadius
                        )
                        onDrawBehind {
                            drawRect(brush = glowBrush)
                        }
                    }
                    .border(
                        width = 1.dp,
                        color = if (isCollectionPlaying) primaryColor.copy(alpha = 0.55f) else tokens.glassBorder,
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
                            text = "${config.eyebrowPrefix}  •  ${String.format("%02d", songs.size)} TRACKS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            color = primaryColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = config.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = (-0.4).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = buildList {
                                if (runtimeLabel != null) add(runtimeLabel)
                                add(if (isCollectionPlaying) "NOW PLAYING" else "READY TO PLAY")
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
                                .clickable { playerController.playQueue(songs.shuffled(), 0) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle ${config.title}",
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Signature Concentric Luminous Play/Pause Hub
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
                                        if (isCollectionPlaying) {
                                            playerController.togglePlayPause()
                                        } else {
                                            playerController.playQueue(songs, 0)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCollectionPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isCollectionPlaying) "Pause" else "Play All",
                                    tint = Color(0xFF0A0A0A),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "${config.keyPrefix}_section_header", contentType = "sectionHeader") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = config.sectionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    color = primaryColor
                )
                Text(
                    text = "${String.format("%02d", songs.size)} SONGS",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.2.sp,
                    color = Color.White.copy(alpha = 0.48f)
                )
            }
        }

        itemsIndexed(
            items = songs,
            key = { index, song -> "${config.keyPrefix}_${index}_${song.id}" },
            contentType = { _, _ -> "track" }
        ) { index, song ->
            CollectionTrackStreamRow(
                index = index,
                track = song,
                isCurrentTrack = currentTrack?.id == song.id,
                showDivider = index < songs.lastIndex,
                primaryColor = primaryColor,
                onClick = { playerController.playQueue(songs, index) },
                onMoreClick = {
                    sheetTrackIndex = index
                    sheetTrack = song
                }
            )
        }
    }

    val activeSheetTrack = sheetTrack
    if (activeSheetTrack != null) {
        LibraryTrackOptionsSheet(
            activeTrack = activeSheetTrack,
            trackIndex = sheetTrackIndex,
            songs = songs,
            config = config,
            playerController = playerController,
            repository = repository,
            downloadRepository = downloadRepository,
            onRequestRemove = {
                trackToDelete = activeSheetTrack
            },
            onDismiss = { sheetTrack = null }
        )
    }
}

@Composable
private fun CollectionTrackStreamRow(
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
                text = formatLibraryTrackDuration(track.durationMs),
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
private fun LibraryTrackOptionsSheet(
    activeTrack: TrackModel,
    trackIndex: Int,
    songs: List<TrackModel>,
    config: LibraryCollectionConfig,
    playerController: PlayerController,
    repository: LocalLibraryRepository,
    downloadRepository: DownloadRepository,
    onRequestRemove: () -> Unit,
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
                    LibrarySheetOptionRow(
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
                                key = { index, playlist -> "lib_pl_${index}_${playlist.id}" }
                            ) { _, playlist ->
                                val alreadyIn = playlist.tracks.any { it.id == activeTrack.id }
                                LibrarySheetOptionRow(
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
                    LibrarySheetOptionRow(
                        icon = Icons.Rounded.PlayArrow,
                        title = "Play Now",
                        subtitle = "Start playing from this track",
                        iconTint = primaryColor,
                        onClick = {
                            val idx = trackIndex.takeIf { it in songs.indices } ?: 0
                            playerController.playQueue(songs, idx)
                            onDismiss()
                        }
                    )

                    if (!config.isDownloadsTab) {
                        LibrarySheetOptionRow(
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
                    } else {
                        LibrarySheetOptionRow(
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            title = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                            subtitle = if (isLiked) "Saved in Liked Songs" else "Save to Liked Songs",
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
                    }

                    LibrarySheetOptionRow(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        title = "Add to Playlist",
                        subtitle = "Choose or create a playlist",
                        iconTint = primaryColor,
                        onClick = { showPlaylistSelection = true }
                    )

                    LibrarySheetOptionRow(
                        icon = Icons.Rounded.DeleteOutline,
                        title = config.removeSheetTitle,
                        subtitle = config.removeSheetSubtitle,
                        iconTint = MaterialTheme.colorScheme.error,
                        onClick = {
                            onDismiss()
                            onRequestRemove()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibrarySheetOptionRow(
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

@Composable
fun PlaylistsTab(
    playlists: List<PlaylistModel>,
    onNavigateToPlaylist: (String) -> Unit,
    repository: LocalLibraryRepository
) {
    val coroutineScope = rememberCoroutineScope()
    var playlistToDelete by remember { mutableStateOf<PlaylistModel?>(null) }

    if (playlistToDelete != null) {
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            containerColor = AudioraTheme.tokens.surface,
            title = { Text("Delete Playlist") },
            text = { Text("Are you sure you want to delete '${playlistToDelete?.name}'?") },
            confirmButton = {
                TextButton(onClick = {
                    val id = playlistToDelete?.id
                    if (id != null) coroutineScope.launch { repository.removePlaylist(id) }
                    playlistToDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (playlists.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No playlists saved yet.\nTap + to create or import from Spotify.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
        }
    } else {
        val context = LocalContext.current
        val gridState = rememberLazyGridState()
        val resolvedUrls = remember(playlists) {
            playlists.map { pl ->
                pl.imageUrl?.takeIf { !it.contains("via.placeholder.com", ignoreCase = true) && it.isNotBlank() }
                    ?: pl.tracks.firstOrNull()?.albumArtUrl
            }
        }
        LaunchedEffect(resolvedUrls) {
            prefetchCardUrls(context, resolvedUrls, sizePx = 300, limit = 24)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(
                items = playlists,
                key = { index, playlist -> "tab_pl_${index}_${playlist.id}" },
                contentType = { _, _ -> "playlistCard" }
            ) { _, playlist ->
                PlaylistCard(
                    playlist = playlist,
                    onClick = { onNavigateToPlaylist(playlist.id) },
                    onDelete = { playlistToDelete = playlist }
                )
            }
        }
    }
}

@Composable
fun PlaylistCard(playlist: PlaylistModel, onClick: () -> Unit, onDelete: () -> Unit) {
    val tokens = AudioraTheme.tokens
    val shape = remember { RoundedCornerShape(20.dp) }
    val coverShape = remember { RoundedCornerShape(14.dp) }
    val resolvedCoverUrl = remember(playlist.imageUrl, playlist.tracks) {
        playlist.imageUrl?.takeIf { !it.contains("via.placeholder.com", ignoreCase = true) && it.isNotBlank() }
            ?: playlist.tracks.firstOrNull()?.albumArtUrl
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.glassSurface, shape)
            .border(1.dp, tokens.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (resolvedCoverUrl == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(coverShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = playlist.name.firstOrNull()?.uppercase() ?: "P",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                FastCachedCardImage(
                    url = resolvedCoverUrl,
                    sizePx = 300,
                    contentDescription = "Playlist Art",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(coverShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant, coverShape),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${playlist.trackCount} tracks",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .background(tokens.playerTopButtonSurface, CircleShape)
                .size(30.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Delete Playlist",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
