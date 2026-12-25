package com.neww.tunebridge.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.neww.tunebridge.core.services.YouTubeScraper
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.FastCachedCardImage
import com.neww.tunebridge.ui.components.FastCachedThumbImage
import com.neww.tunebridge.ui.components.prefetchTrackThumbnails
import com.neww.tunebridge.ui.components.rememberThumbImageRequest
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.UUID
import java.util.concurrent.TimeUnit

private data class QuickVibePrompt(
    val title: String,
    val subtitle: String,
    val query: String
)

private fun formatSearchDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(safeMs) % 60
    return String.format("%d:%02d", minutes, seconds)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    initialQuery: String = "",
    externalQuery: Pair<Int, String>? = null,
    youtubeScraper: YouTubeScraper = koinInject(),
    playerController: PlayerController = koinInject(),
    libraryRepository: LocalLibraryRepository = koinInject(),
    downloadRepository: DownloadRepository = koinInject()
) {
    var query by remember { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<List<TrackModel>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var skipNextDebounce by remember { mutableStateOf(initialQuery.isNotBlank()) }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedTrackForOptions by remember { mutableStateOf<TrackModel?>(null) }

    LaunchedEffect(externalQuery?.first) {
        val incoming = externalQuery ?: return@LaunchedEffect
        skipNextDebounce = incoming.second.isNotBlank()
        query = incoming.second
    }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }
    val tokens = AudioraTheme.tokens
    val primaryColor = MaterialTheme.colorScheme.primary

    val searchHistory by libraryRepository.getSearchHistory().collectAsState()
    val currentTrack by playerController.currentTrack.collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()

    val quickVibes = remember {
        listOf(
            QuickVibePrompt("Trending Hits", "Popular tracks right now", "trending hits"),
            QuickVibePrompt("Late Night Lo-Fi", "Soft beats & chill study", "lofi chill"),
            QuickVibePrompt("Workout Energy", "High tempo motivation", "workout mix"),
            QuickVibePrompt("Feel Good Mix", "Uplifting acoustic & pop", "feel good songs"),
            QuickVibePrompt("Deep Focus", "Ambient & instrumental flow", "instrumental focus")
        )
    }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            results = emptyList()
            isLoading = false
            skipNextDebounce = false
            return@LaunchedEffect
        }
        if (skipNextDebounce) {
            skipNextDebounce = false
        } else {
            delay(360)
        }
        isLoading = true
        val fetched = youtubeScraper.search(trimmed)
        results = fetched
        isLoading = false
        prefetchTrackThumbnails(context, fetched, limit = 24)
    }

    fun submitImmediateQuery(targetQuery: String) {
        skipNextDebounce = true
        query = targetQuery
        focusManager.clearFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .topSafeBarPadding()
    ) {
        // Editorial Top Header matching Playlist & Player Screens
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "DISCOVER  •  STREAM",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                    color = primaryColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = (-0.5).sp
                )
            }

            if (query.isNotBlank() && !isLoading) {
                Text(
                    text = "${String.format("%02d", results.size)} RESULTS",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp,
                    color = Color.White.copy(alpha = 0.50f),
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }

        // Sleek Glass Search Pill + subtle concave arch divider below
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(54.dp)
                .background(tokens.glassSurface, CircleShape)
                .border(
                    width = 1.dp,
                    color = if (isSearchFocused || query.isNotBlank()) primaryColor.copy(alpha = 0.65f) else tokens.glassBorder,
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { searchFocusRequester.requestFocus() }
                .padding(start = 10.dp, end = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            color = if (isSearchFocused || query.isNotBlank()) primaryColor.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = if (isSearchFocused || query.isNotBlank()) primaryColor else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search songs, artists, moods...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        cursorBrush = SolidColor(primaryColor),
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .onFocusChanged { isSearchFocused = it.isFocused }
                    )
                }

                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (query.isBlank()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 120.dp)
            ) {
                if (searchHistory.isNotEmpty()) {
                    item(key = "recent_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RECENT SEARCHES",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                color = primaryColor
                            )
                            TextButton(
                                onClick = {
                                    coroutineScope.launch { libraryRepository.clearSearchHistory() }
                                }
                            ) {
                                Text(
                                    text = "Clear All",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }

                    // Flowing capsule tags instead of repetitive full-width rectangular boxes
                    item(key = "recent_chips") {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            searchHistory.forEach { historyItem ->
                                Row(
                                    modifier = Modifier
                                        .background(tokens.glassSurface, CircleShape)
                                        .border(1.dp, tokens.glassBorder, CircleShape)
                                        .clip(CircleShape)
                                        .clickable { submitImmediateQuery(historyItem) }
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = primaryColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = historyItem,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item(key = "recent_divider") {
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.07f),
                            thickness = 0.7.dp,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }
                }

                item(key = "vibes_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "QUICK VIBES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = primaryColor
                        )
                        Text(
                            text = "TAP TO EXPLORE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.2.sp,
                            color = Color.White.copy(alpha = 0.48f)
                        )
                    }
                }

                itemsIndexed(
                    items = quickVibes,
                    key = { index, vibe -> "vibe_${index}_${vibe.query}" },
                    contentType = { _, _ -> "vibeRow" }
                ) { index, vibe ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { submitImmediateQuery(vibe.query) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format("%02d", index + 1),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryColor.copy(alpha = 0.85f),
                                modifier = Modifier.width(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vibe.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = vibe.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.56f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.NorthWest,
                                contentDescription = "Explore",
                                tint = Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (index < quickVibes.lastIndex) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.06f),
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 50.dp, end = 20.dp)
                            )
                        }
                    }
                }
            }
        } else if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = primaryColor)
            }
        } else if (results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = primaryColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No results for \"${query.trim()}\"",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Try another song title, artist name, or mood.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.56f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val topTrack = results.first()
            val remainingTracks = remember(results) { results.drop(1) }
            val resultsListState = rememberLazyListState()

            LaunchedEffect(resultsListState, results) {
                snapshotFlow { resultsListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                    .distinctUntilChanged()
                    .collect { lastVisible ->
                        prefetchTrackThumbnails(
                            context,
                            results,
                            startIndex = (lastVisible - 1).coerceAtLeast(0),
                            limit = 18
                        )
                    }
            }

            LazyColumn(
                state = resultsListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 120.dp)
            ) {
                item(key = "top_result_${topTrack.id}", contentType = "topResult") {
                    TopResultShowcase(
                        track = topTrack,
                        isCurrentTrack = currentTrack?.id == topTrack.id,
                        isPlaying = isPlaying,
                        primaryColor = primaryColor,
                        onPlayClick = {
                            coroutineScope.launch { libraryRepository.saveSearchQuery(query) }
                            if (currentTrack?.id == topTrack.id) {
                                if (!isPlaying) playerController.togglePlayPause()
                                playerController.openPlayer()
                            } else {
                                playerController.playQueue(results, 0)
                            }
                        },
                        onMoreClick = { selectedTrackForOptions = topTrack }
                    )
                }

                if (remainingTracks.isNotEmpty()) {
                    item(key = "matches_header", contentType = "sectionHeader") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ALL MATCHES",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                color = primaryColor
                            )
                            Text(
                                text = "${String.format("%02d", results.size)} TRACKS",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.2.sp,
                                color = Color.White.copy(alpha = 0.48f)
                            )
                        }
                    }

                    itemsIndexed(
                        items = remainingTracks,
                        key = { index, track -> "match_${index + 1}_${track.id}" },
                        contentType = { _, _ -> "searchTrack" }
                    ) { index, track ->
                        val actualIndex = index + 1
                        SearchTrackStreamRow(
                            index = actualIndex,
                            track = track,
                            isCurrentTrack = currentTrack?.id == track.id,
                            showDivider = index < remainingTracks.lastIndex,
                            primaryColor = primaryColor,
                            onClick = {
                                coroutineScope.launch { libraryRepository.saveSearchQuery(query) }
                                playerController.playQueue(results, actualIndex)
                            },
                            onMoreClick = { selectedTrackForOptions = track }
                        )
                    }
                }
            }
        }
    }

    val activeTrack = selectedTrackForOptions
    if (activeTrack != null) {
        SearchTrackOptionsSheet(
            activeTrack = activeTrack,
            query = query,
            results = results,
            playerController = playerController,
            libraryRepository = libraryRepository,
            downloadRepository = downloadRepository,
            onDismiss = { selectedTrackForOptions = null }
        )
    }
}

@Composable
private fun TopResultShowcase(
    track: TrackModel,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    primaryColor: Color,
    onPlayClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val tokens = AudioraTheme.tokens
    val cardShape = remember { RoundedCornerShape(26.dp) }
    val artShape = remember { RoundedCornerShape(16.dp) }
    val activePlaying = isCurrentTrack && isPlaying

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(cardShape)
            .background(tokens.glassSurface)
            .drawWithCache {
                val glowCenter = Offset(size.width * 0.85f, size.height * 0.60f)
                val glowRadius = size.width * 0.56f
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = if (isCurrentTrack) 0.22f else 0.14f),
                        tokens.ambientGlowPrimary.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                )
                val arcRadius = size.width * 0.42f
                val arcCenter = Offset(size.width * 0.86f, size.height * 1.05f)
                val arcTopLeft = Offset(arcCenter.x - arcRadius, arcCenter.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val arcStroke = Stroke(width = 1.dp.toPx())
                onDrawBehind {
                    drawRect(brush = glowBrush)
                    drawArc(
                        color = primaryColor.copy(alpha = 0.16f),
                        startAngle = 195f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = arcStroke
                    )
                }
            }
            .border(
                width = 1.dp,
                color = if (isCurrentTrack) primaryColor.copy(alpha = 0.55f) else tokens.glassBorder,
                shape = cardShape
            )
            .clickable(onClick = onPlayClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (activePlaying) "TOP RESULT  •  01  •  PLAYING" else "TOP RESULT  •  01",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = primaryColor
                )

                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track Options",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FastCachedCardImage(
                    url = track.albumArtUrl,
                    sizePx = 240,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(artShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant, artShape),
                    contentScale = ContentScale.Crop
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isCurrentTrack) primaryColor else Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = buildString {
                            append(track.artist)
                            if (track.durationMs > 0L) {
                                append("  •  ")
                                append(formatSearchDuration(track.durationMs))
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Miniature luminous play hub echoing Player & Playlist screens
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
                            .clickable(onClick = onPlayClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (activePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (activePlaying) "Pause" else "Play",
                            tint = Color(0xFF0A0A0A),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTrackStreamRow(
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
                text = formatSearchDuration(track.durationMs),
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
private fun SearchTrackOptionsSheet(
    activeTrack: TrackModel,
    query: String,
    results: List<TrackModel>,
    playerController: PlayerController,
    libraryRepository: LocalLibraryRepository,
    downloadRepository: DownloadRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val likedSongs by libraryRepository.getLikedSongs().collectAsState()
    val playlists by libraryRepository.getPlaylists().collectAsState()
    val downloadedTracks by downloadRepository.downloadedTracks.collectAsState()

    var showPlaylistSelection by remember { mutableStateOf(false) }
    var showNewPlaylistInput by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var isDownloadingThis by remember { mutableStateOf(false) }

    val isTrackLiked = likedSongs.any { it.id == activeTrack.id }
    val isTrackDownloaded = downloadedTracks.any { it.id == activeTrack.id }
    val primaryColor = MaterialTheme.colorScheme.primary

    val thumbRequest = rememberThumbImageRequest(activeTrack.albumArtUrl)

    val tokens = AudioraTheme.tokens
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
                                    libraryRepository.savePlaylist(created)
                                    Toast.makeText(context, "Added to $name", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                            }
                        ) {
                            Text("Create & Add", color = primaryColor, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    SearchOptionRow(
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
                                key = { index, playlist -> "pl_${index}_${playlist.id}" }
                            ) { _, playlist ->
                                val alreadyInPlaylist = playlist.tracks.any { it.id == activeTrack.id }
                                SearchOptionRow(
                                    icon = if (alreadyInPlaylist) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.QueueMusic,
                                    title = playlist.name,
                                    subtitle = if (alreadyInPlaylist) "Already in playlist" else "${playlist.trackCount} tracks",
                                    iconTint = primaryColor,
                                    onClick = {
                                        coroutineScope.launch {
                                            if (!alreadyInPlaylist) {
                                                val updatedTracks = playlist.tracks + activeTrack
                                                libraryRepository.savePlaylist(
                                                    playlist.copy(
                                                        tracks = updatedTracks,
                                                        trackCount = updatedTracks.size
                                                    )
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
                    SearchOptionRow(
                        icon = Icons.Rounded.PlayArrow,
                        title = "Play Now",
                        subtitle = "Start playing this track",
                        iconTint = primaryColor,
                        onClick = {
                            val trackIdx = results.indexOfFirst { it.id == activeTrack.id }
                            coroutineScope.launch { libraryRepository.saveSearchQuery(query) }
                            if (trackIdx >= 0) {
                                playerController.playQueue(results, trackIdx)
                            } else {
                                playerController.playTrack(activeTrack)
                            }
                            onDismiss()
                        }
                    )

                    SearchOptionRow(
                        icon = if (isTrackLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        title = if (isTrackLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                        subtitle = if (isTrackLiked) "Saved in your Liked Songs" else "Save to your Liked Songs library",
                        iconTint = primaryColor,
                        onClick = {
                            coroutineScope.launch {
                                if (isTrackLiked) {
                                    libraryRepository.removeLikedSong(activeTrack.id)
                                    Toast.makeText(context, "Removed from Liked Songs", Toast.LENGTH_SHORT).show()
                                } else {
                                    libraryRepository.saveLikedSong(activeTrack)
                                    Toast.makeText(context, "Added to Liked Songs", Toast.LENGTH_SHORT).show()
                                }
                                onDismiss()
                            }
                        }
                    )

                    SearchOptionRow(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        title = "Add to Playlist",
                        subtitle = "Choose or create a playlist",
                        iconTint = primaryColor,
                        onClick = { showPlaylistSelection = true }
                    )

                    SearchOptionRow(
                        icon = if (isTrackDownloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                        title = when {
                            isDownloadingThis -> "Downloading..."
                            isTrackDownloaded -> "Downloaded"
                            else -> "Download for Offline"
                        },
                        subtitle = when {
                            isDownloadingThis -> "Saving audio file"
                            isTrackDownloaded -> "Available offline in Downloads"
                            else -> "Save track to your device"
                        },
                        iconTint = primaryColor,
                        isLoading = isDownloadingThis,
                        onClick = {
                            if (!isTrackDownloaded && !isDownloadingThis) {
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
                            } else if (isTrackDownloaded) {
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
private fun SearchOptionRow(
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
