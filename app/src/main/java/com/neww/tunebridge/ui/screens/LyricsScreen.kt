package com.neww.tunebridge.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.neww.tunebridge.core.player.PlayerController
import com.neww.tunebridge.core.services.LyricLine
import com.neww.tunebridge.core.services.LyricsRepository
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.FastCachedThumbImage
import com.neww.tunebridge.ui.components.GlassCircleButton
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private fun formatLyricsTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(safeMs) % 60
    return String.format("%d:%02d", minutes, seconds)
}

@Composable
fun LyricsScreen(
    playerController: PlayerController = koinInject(),
    lyricsRepository: LyricsRepository = koinInject(),
    onClose: () -> Unit
) {
    val currentTrack by playerController.currentTrack.collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()
    var lyrics by remember { mutableStateOf<List<LyricLine>?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    val tokens = AudioraTheme.tokens
    val primaryColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(currentTrack?.id) {
        val track = currentTrack ?: return@LaunchedEffect
        isLoading = true
        lyrics = lyricsRepository.getSyncedLyrics(track.title, track.artist)
        isLoading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .pointerInput(Unit) {}
    ) {
        // Cached ambient studio glow matching PlayerScreen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val topCenter = Offset(size.width * 0.25f, size.height * 0.14f)
                    val topRadius = size.width * 0.85f
                    val topBrush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.14f),
                            tokens.ambientGlowPrimary.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = topCenter,
                        radius = topRadius
                    )
                    val botCenter = Offset(size.width * 0.78f, size.height * 0.86f)
                    val botRadius = size.width * 0.72f
                    val botBrush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.12f),
                            tokens.ambientGlowSoft.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = botCenter,
                        radius = botRadius
                    )
                    onDrawBehind {
                        drawCircle(brush = topBrush, radius = topRadius, center = topCenter)
                        drawCircle(brush = botBrush, radius = botRadius, center = botCenter)
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .topSafeBarPadding()
                .navigationBarsPadding()
        ) {
            // Top Track Header Bar matching PlayerScreen glass chrome
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleButton(
                    onClick = onClose,
                    size = 44.dp,
                    containerColor = tokens.playerTopButtonSurface
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close Lyrics",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FastCachedThumbImage(
                        url = currentTrack?.albumArtUrl,
                        contentDescription = currentTrack?.title,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                            .border(1.dp, primaryColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SYNCED LYRICS",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = primaryColor
                        )
                        Text(
                            text = currentTrack?.title ?: "No Track Playing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!currentTrack?.artist.isNullOrBlank()) {
                            Text(
                                text = currentTrack?.artist.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.60f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Center Synced Lyrics Reading Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val loadedLyrics = lyrics
                when {
                    isLoading -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = primaryColor)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "SYNCING LYRICS...",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                color = Color.White.copy(alpha = 0.56f)
                            )
                        }
                    }
                    loadedLyrics == null || loadedLyrics.isEmpty() -> {
                        Column(
                            modifier = Modifier.padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(tokens.glassSurface, CircleShape)
                                    .border(1.dp, tokens.glassBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lyrics,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Lyrics unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Synced lyrics weren't found for this track yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.58f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    else -> {
                        SyncedLyricsViewport(
                            trackId = currentTrack?.id,
                            lyrics = loadedLyrics,
                            playerController = playerController,
                            primaryColor = primaryColor,
                            backgroundColor = tokens.background
                        )
                    }
                }
            }

            // Bottom Mini-Playback Control Deck so listeners can pause, skip & scrub inside Lyrics
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LyricsProgressBar(
                    playerController = playerController,
                    accentColor = primaryColor
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassCircleButton(
                        onClick = { playerController.skipToPrevious() },
                        size = 46.dp,
                        containerColor = tokens.playerControlSurface
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Miniature Luminous White Play Hub echoing PlayerScreen
                    Box(
                        modifier = Modifier.size(68.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .border(
                                    width = 1.4.dp,
                                    color = primaryColor.copy(alpha = if (isPlaying) 0.42f else 0.20f),
                                    shape = CircleShape
                                )
                        )
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White, CircleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { playerController.togglePlayPause() }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color(0xFF0A0A0A),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    GlassCircleButton(
                        onClick = { playerController.skipToNext() },
                        size = 46.dp,
                        containerColor = tokens.playerControlSurface
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

private suspend fun scrollActiveLineIntoFocus(
    listState: LazyListState,
    index: Int,
    viewportHeightPx: Float
) {
    if (index < 0) return
    val targetCenterY = viewportHeightPx * 0.36f
    val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (visibleItem == null) {
        listState.animateScrollToItem(index = (index - 2).coerceAtLeast(0), scrollOffset = 0)
    }
    val positionedItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val currentCenterY = positionedItem.offset + positionedItem.size / 2f
    val delta = currentCenterY - targetCenterY
    val canMove = (delta > 0f && listState.canScrollForward) || (delta < 0f && listState.canScrollBackward)
    if (canMove && abs(delta) > 6f) {
        listState.animateScrollBy(
            value = delta,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
    }
}

@Composable
private fun SyncedLyricsViewport(
    trackId: String?,
    lyrics: List<LyricLine>,
    playerController: PlayerController,
    primaryColor: Color,
    backgroundColor: Color
) {
    val currentPosition by playerController.currentPosition.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tokens = AudioraTheme.tokens

    var autoFollow by remember(trackId) { mutableStateOf(true) }

    val activeIndex = remember(currentPosition, lyrics) {
        lyrics.indexOfLast { it.timeMs <= currentPosition }
    }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                autoFollow = false
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeightPx = with(density) { maxHeight.toPx() }

        LaunchedEffect(trackId, activeIndex, autoFollow) {
            if (autoFollow && activeIndex >= 0) {
                scrollActiveLineIntoFocus(listState, activeIndex, viewportHeightPx)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 84.dp, bottom = 140.dp, start = 20.dp, end = 20.dp)
        ) {
            itemsIndexed(
                items = lyrics,
                key = { index, line -> "${index}_${line.timeMs}" },
                contentType = { _, _ -> "lyricLine" }
            ) { index, line ->
                val isActive = index == activeIndex
                val isPast = activeIndex >= 0 && index < activeIndex

                val scale by animateFloatAsState(
                    targetValue = if (isActive) 1.04f else 0.98f,
                    animationSpec = tween(240),
                    label = "lyricScale"
                )

                val textColor by animateColorAsState(
                    targetValue = when {
                        isActive -> primaryColor
                        isPast -> Color.White.copy(alpha = 0.24f)
                        else -> Color.White.copy(alpha = 0.50f)
                    },
                    animationSpec = tween(240),
                    label = "lyricColor"
                )

                val lineShape = remember { RoundedCornerShape(16.dp) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(lineShape)
                        .clickable {
                            autoFollow = true
                            playerController.seekTo(line.timeMs)
                        }
                        .padding(horizontal = 8.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(if (isActive) 26.dp else 14.dp)
                            .background(
                                color = if (isActive) primaryColor else Color.Transparent,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = line.text,
                        fontSize = 23.sp,
                        lineHeight = 31.sp,
                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = textColor,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }
            }
        }

        // Top & bottom atmospheric edge masks so lyrics dissolve smoothly over the ambient glow
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(36.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(backgroundColor.copy(alpha = 0.88f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, backgroundColor.copy(alpha = 0.90f))
                    )
                )
        )

        // Floating Re-sync pill when user browses up/down manually
        AnimatedVisibility(
            visible = !autoFollow && activeIndex >= 0,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(tokens.dockSurface, CircleShape)
                    .border(1.dp, primaryColor.copy(alpha = 0.55f), CircleShape)
                    .clip(CircleShape)
                    .clickable {
                        autoFollow = true
                        coroutineScope.launch {
                            scrollActiveLineIntoFocus(listState, activeIndex, viewportHeightPx)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = "Jump to Live",
                    tint = primaryColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "SYNC LIVE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun LyricsProgressBar(
    playerController: PlayerController,
    accentColor: Color
) {
    val currentPosition by playerController.currentPosition.collectAsState()
    val duration by playerController.duration.collectAsState()
    val progress = if (duration > 0L) (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
        ) {
            val corner = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = corner
            )
            if (progress > 0f) {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width * progress, size.height),
                    cornerRadius = corner
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatLyricsTime(currentPosition),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.56f)
            )
            Text(
                text = formatLyricsTime(duration),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.56f)
            )
        }
    }
}
