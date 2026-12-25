package com.neww.tunebridge.ui.screens

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.neww.tunebridge.core.db.LocalLibraryRepository
import com.neww.tunebridge.core.models.TrackModel
import com.neww.tunebridge.core.player.PlayerController
import com.neww.tunebridge.core.services.DownloadRepository
import com.neww.tunebridge.core.services.EqualizerRepository
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.GlassCircleButton
import com.neww.tunebridge.ui.components.rememberHeroImageRequest
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private fun formatDurationMs(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(safeMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(safeMs) % 60
    return String.format("%d:%02d", minutes, seconds)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    onNavigateBack: () -> Unit = {},
    playerController: PlayerController = koinInject(),
    downloadRepository: DownloadRepository = koinInject(),
    equalizerRepository: EqualizerRepository = koinInject(),
    libraryRepository: LocalLibraryRepository = koinInject()
) {
    val currentTrack by playerController.currentTrack.collectAsState()
    val currentQueue by playerController.currentQueue.collectAsState()
    val currentIndex by playerController.currentIndex.collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()
    val repeatMode by playerController.repeatMode.collectAsState()
    val shuffleModeEnabled by playerController.shuffleModeEnabled.collectAsState()
    val downloads by downloadRepository.downloadedTracks.collectAsState()

    var showLyrics by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val tokens = AudioraTheme.tokens

    val isTrackDownloaded = remember(currentTrack, downloads) {
        currentTrack != null && downloads.any { it.id == currentTrack?.id }
    }

    val effectiveQueue = remember(currentQueue, currentTrack) {
        if (currentQueue.isNotEmpty()) currentQueue else listOfNotNull(currentTrack)
    }
    val effectiveIndex = remember(effectiveQueue, currentIndex, currentTrack) {
        when {
            currentIndex in effectiveQueue.indices -> currentIndex
            currentTrack != null -> effectiveQueue.indexOfFirst { it.id == currentTrack?.id }.coerceAtLeast(0)
            else -> 0
        }
    }

    val artworkRequest = rememberHeroImageRequest(currentTrack?.albumArtUrl, sizePx = 640)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
    ) {
        // Cached lower-half ambient glow (zero per-frame shader allocations)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val glowCenter = Offset(size.width * 0.5f, size.height * 0.78f)
                    val glowRadius = size.width * 0.68f
                    val brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.16f),
                            tokens.ambientGlowPrimary.copy(alpha = 0.18f),
                            tokens.ambientGlowSoft.copy(alpha = 0.06f),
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Curved-Bottom Album Art + Curved Queue Arc + Floating Top Controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .background(tokens.surface)
                ) {
                    AsyncImage(
                        model = artworkRequest,
                        contentDescription = "Album Art",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val vignette = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.28f),
                                        Color.Transparent,
                                        tokens.background.copy(alpha = 0.80f),
                                        tokens.background.copy(alpha = 0.98f)
                                    )
                                )
                                val w = size.width
                                val h = size.height
                                val radius = w * 0.78f
                                val halfW = w / 2f
                                val dy = sqrt((radius * radius - halfW * halfW).coerceAtLeast(0f))
                                val centerY = h + dy
                                val startDeg = Math.toDegrees(atan2(h - centerY, -halfW).toDouble()).toFloat()
                                val endDeg = Math.toDegrees(atan2(h - centerY, w - halfW).toDouble()).toFloat()
                                val archBounds = Rect(halfW - radius, centerY - radius, halfW + radius, centerY + radius)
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
                                val innerRingRadius = radius + 64.dp.toPx()
                                val innerBounds = Offset(halfW - innerRingRadius, centerY - innerRingRadius)
                                val innerSize = Size(innerRingRadius * 2f, innerRingRadius * 2f)
                                val outerStroke = Stroke(width = 1.5.dp.toPx())
                                val innerStroke = Stroke(width = 1.dp.toPx())
                                val archTopLeft = Offset(halfW - radius, centerY - radius)
                                val archSize = Size(radius * 2f, radius * 2f)

                                onDrawBehind {
                                    drawRect(brush = vignette)
                                    // Solid arch cutout mask replaces expensive offscreen clipPath
                                    drawPath(path = archCutout, color = tokens.background)
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.16f),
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
                                        topLeft = innerBounds,
                                        size = innerSize,
                                        style = innerStroke
                                    )
                                }
                            }
                    )

                    CurvedQueueDial(
                        queue = effectiveQueue,
                        currentIndex = effectiveIndex,
                        accentColor = primaryColor,
                        onSkipToIndex = { targetIdx ->
                            if (currentQueue.isNotEmpty()) {
                                playerController.skipToIndex(targetIdx)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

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

                    GlassCircleButton(
                        onClick = { showMoreMenu = true },
                        size = 44.dp,
                        containerColor = tokens.playerTopButtonSurface
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Options",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 2. Isolated Seek Section + Playback Hub + Utility Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                PlayerSeekAndLikeSection(
                    playerController = playerController,
                    primaryColor = primaryColor
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCircleButton(
                        onClick = { playerController.toggleShuffleMode() },
                        size = 44.dp,
                        borderColor = if (shuffleModeEnabled) primaryColor else tokens.glassBorder,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 24.dp, top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleModeEnabled) primaryColor else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val repeatIcon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                    val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
                    GlassCircleButton(
                        onClick = {
                            val next = playerController.toggleRepeatMode()
                            val label = when (next) {
                                Player.REPEAT_MODE_ONE -> "Looping current song"
                                Player.REPEAT_MODE_ALL -> "Looping queue"
                                else -> "Loop off"
                            }
                            Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
                        },
                        size = 44.dp,
                        borderColor = if (repeatActive) primaryColor else tokens.glassBorder,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 24.dp, top = 4.dp)
                    ) {
                        Icon(
                            imageVector = repeatIcon,
                            contentDescription = "Repeat",
                            tint = if (repeatActive) primaryColor else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassCircleButton(
                            onClick = { playerController.skipToPrevious() },
                            size = 56.dp,
                            containerColor = tokens.playerControlSurface
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        GlowingPlayPauseHub(
                            isPlaying = isPlaying,
                            accentColor = primaryColor,
                            onToggle = { playerController.togglePlayPause() }
                        )

                        GlassCircleButton(
                            onClick = { playerController.skipToNext() },
                            size = 56.dp,
                            containerColor = tokens.playerControlSurface
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(tokens.glassSurface)
                        .border(1.dp, tokens.glassBorder, RoundedCornerShape(28.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UtilityChipButton(
                        icon = Icons.Rounded.Lyrics,
                        label = "Lyrics",
                        active = false,
                        accentColor = primaryColor,
                        onClick = { showLyrics = true }
                    )

                    UtilityChipButton(
                        icon = if (isTrackDownloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                        label = if (isDownloading) "Saving" else if (isTrackDownloaded) "Saved" else "Save",
                        active = isTrackDownloaded,
                        accentColor = primaryColor,
                        isLoading = isDownloading,
                        onClick = {
                            currentTrack?.let { track ->
                                if (!isTrackDownloaded && !isDownloading) {
                                    isDownloading = true
                                    coroutineScope.launch {
                                        val success = downloadRepository.downloadTrack(track)
                                        isDownloading = false
                                        Toast.makeText(
                                            context,
                                            if (success) "Downloaded successfully" else "Download failed",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } else if (isTrackDownloaded) {
                                    Toast.makeText(context, "Already downloaded", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )

                    UtilityChipButton(
                        icon = Icons.Rounded.GraphicEq,
                        label = "EQ",
                        active = false,
                        accentColor = primaryColor,
                        onClick = { showEqualizer = true }
                    )

                    SleepTimerUtilityChip(
                        playerController = playerController,
                        accentColor = primaryColor,
                        onClick = { showSleepTimer = true }
                    )
                }
            }
        }
    }

    if (showLyrics) {
        LyricsScreen(onClose = { showLyrics = false })
    }

    if (showSleepTimer) {
        val sleepTimerRemaining by playerController.sleepTimerRemaining.collectAsState()
        val sleepTimerEndOfTrack by playerController.sleepTimerEndOfTrack.collectAsState()
        AlertDialog(
            onDismissRequest = { showSleepTimer = false },
            containerColor = tokens.surface,
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Sleep Timer", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Fades out volume and pauses music automatically when time is up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (sleepTimerRemaining != null || sleepTimerEndOfTrack) {
                        Text(
                            text = if (sleepTimerEndOfTrack) {
                                "Active: Playback will pause after the current song finishes."
                            } else {
                                "Time remaining: ${formatDurationMs(sleepTimerRemaining ?: 0L)}"
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColor
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                playerController.cancelSleepTimer()
                                Toast.makeText(context, "Sleep timer cancelled", Toast.LENGTH_SHORT).show()
                                showSleepTimer = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryColor,
                                contentColor = onPrimaryColor
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Cancel Timer", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        listOf(1L, 5L, 15L, 30L, 60L).forEach { minutes ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .clickable {
                                        playerController.startSleepTimer(minutes)
                                        Toast.makeText(
                                            context,
                                            "Sleep timer set for $minutes min",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        showSleepTimer = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 11.dp)
                            ) {
                                Text(
                                    text = if (minutes == 1L) "1 Minute" else "$minutes Minutes",
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(primaryColor.copy(alpha = 0.14f))
                                .clickable {
                                    playerController.startSleepTimerEndOfTrack()
                                    Toast.makeText(
                                        context,
                                        "Playback will pause after this song",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    showSleepTimer = false
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = "End of Current Song",
                                fontWeight = FontWeight.SemiBold,
                                color = primaryColor
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimer = false }) {
                    Text("Close", color = primaryColor)
                }
            }
        )
    }

    if (showEqualizer) {
        ModalBottomSheet(
            onDismissRequest = { showEqualizer = false },
            containerColor = tokens.surface,
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Equalizer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))

                val isSupported by equalizerRepository.isSupported.collectAsState()
                val isInitialized by equalizerRepository.isInitialized.collectAsState()
                val lastError by equalizerRepository.lastError.collectAsState()
                val currentPreset by equalizerRepository.currentPreset.collectAsState(initial = "Custom")
                val eqTrigger by equalizerRepository.eqUpdateTrigger.collectAsState()
                val presets by equalizerRepository.presets.collectAsState()

                val bands = equalizerRepository.getBands()
                if (!isSupported) {
                    Text("Equalizer not supported on this device.\nError: $lastError")
                } else if (!isInitialized || bands.isEmpty()) {
                    Text("Play music to enable equalizer.\nStatus: ${lastError ?: "Waiting for playback..."}")
                } else {
                    var expanded by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                    ) {
                        OutlinedButton(
                            onClick = { expanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Preset: $currentPreset", color = primaryColor)
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = primaryColor)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .heightIn(max = 300.dp)
                        ) {
                            presets.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset) },
                                    onClick = {
                                        equalizerRepository.applyPreset(preset)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (band in bands) {
                            var level by remember(band, eqTrigger) { mutableStateOf(equalizerRepository.getBandLevel(band)) }
                            val range = equalizerRepository.getBandLevelRange() ?: shortArrayOf(0, 0)
                            val freq = equalizerRepository.getCenterFreq(band) / 1000

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = if (level > 0) "+${level / 100}dB" else "${level / 100}dB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = primaryColor
                                )
                                Spacer(modifier = Modifier.height(16.dp))

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .width(40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Slider(
                                        value = level.toFloat(),
                                        onValueChange = {
                                            level = it.toInt().toShort()
                                            equalizerRepository.setBandLevel(band, level)
                                        },
                                        valueRange = range[0].toFloat()..range[1].toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = primaryColor,
                                            activeTrackColor = primaryColor
                                        ),
                                        modifier = Modifier
                                            .graphicsLayer {
                                                rotationZ = -90f
                                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                            }
                                            .requiredWidth(160.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (freq >= 1000) "${freq / 1000}k" else "$freq Hz",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showMoreMenu) {
        var showPlaylistSelection by remember { mutableStateOf(false) }
        val playlists by libraryRepository.getPlaylists().collectAsState()

        ModalBottomSheet(
            onDismissRequest = { showMoreMenu = false },
            containerColor = tokens.surface,
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    if (showPlaylistSelection) "Select Playlist" else "Options",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (showPlaylistSelection) {
                    if (playlists.isEmpty()) {
                        Text("No playlists available.", color = Color.White.copy(alpha = 0.7f))
                    } else {
                        LazyColumn {
                            items(playlists, key = { it.id }) { playlist ->
                                ListItem(
                                    headlineContent = { Text(playlist.name, color = Color.White) },
                                    leadingContent = {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.QueueMusic,
                                            contentDescription = null,
                                            tint = primaryColor
                                        )
                                    },
                                    modifier = Modifier.clickable {
                                        currentTrack?.let { track ->
                                            coroutineScope.launch {
                                                val updatedTracks = playlist.tracks.toMutableList()
                                                if (updatedTracks.none { it.id == track.id }) {
                                                    updatedTracks.add(track)
                                                    val updatedPlaylist = playlist.copy(
                                                        tracks = updatedTracks,
                                                        trackCount = updatedTracks.size
                                                    )
                                                    libraryRepository.savePlaylist(updatedPlaylist)
                                                    Toast.makeText(context, "Added to ${playlist.name}", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "Already in ${playlist.name}", Toast.LENGTH_SHORT).show()
                                                }
                                                showMoreMenu = false
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    ListItem(
                        headlineContent = { Text("Add to Playlist", color = Color.White) },
                        leadingContent = {
                            Icon(
                                Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = primaryColor
                            )
                        },
                        modifier = Modifier.clickable { showPlaylistSelection = true }
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun PlayerSeekAndLikeSection(
    playerController: PlayerController,
    primaryColor: Color
) {
    val currentPosition by playerController.currentPosition.collectAsState()
    val duration by playerController.duration.collectAsState()
    val isLiked by playerController.isLiked.collectAsState()
    val latestDuration by rememberUpdatedState(duration)

    var sliderPosition by remember { mutableFloatStateOf(currentPosition.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var ignorePollUntilMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentPosition) {
        if (!isDragging && System.currentTimeMillis() >= ignorePollUntilMs) {
            sliderPosition = currentPosition.toFloat()
        }
    }

    val maxDuration = if (duration > 0) duration.toFloat() else 100f
    val progressFraction = (sliderPosition / maxDuration).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        CurvedArcSeekBar(
            progress = progressFraction,
            onSeekPreview = { fraction ->
                val dur = latestDuration
                val maxDur = if (dur > 0) dur.toFloat() else 100f
                isDragging = true
                sliderPosition = fraction * maxDur
            },
            onSeekCommit = { fraction ->
                val dur = latestDuration
                val targetMs = if (dur > 0) (fraction * dur).toLong() else 0L
                ignorePollUntilMs = System.currentTimeMillis() + 550L
                isDragging = false
                sliderPosition = targetMs.toFloat()
                playerController.seekTo(targetMs)
            },
            modifier = Modifier.fillMaxSize()
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            IconButton(
                onClick = { playerController.toggleLike() },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = primaryColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "${formatDurationMs(sliderPosition.toLong())} / ${formatDurationMs(duration)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SleepTimerUtilityChip(
    playerController: PlayerController,
    accentColor: Color,
    onClick: () -> Unit
) {
    val sleepTimerRemaining by playerController.sleepTimerRemaining.collectAsState()
    val sleepTimerEndOfTrack by playerController.sleepTimerEndOfTrack.collectAsState()
    val isActive = sleepTimerRemaining != null || sleepTimerEndOfTrack
    val label = when {
        sleepTimerEndOfTrack -> "Song End"
        sleepTimerRemaining != null -> formatDurationMs(sleepTimerRemaining!!)
        else -> "Timer"
    }
    UtilityChipButton(
        icon = Icons.Rounded.Bedtime,
        label = label,
        active = isActive,
        accentColor = accentColor,
        onClick = onClick
    )
}

@Composable
private fun CurvedQueueDial(
    queue: List<TrackModel>,
    currentIndex: Int,
    accentColor: Color,
    onSkipToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val slotStep = 28f
    val slotSweep = 25.5f
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val dialRotation = remember { Animatable(0f) }
    var dragTargetAngle by remember { mutableFloatStateOf(0f) }
    var lastRenderedIndex by remember { mutableIntStateOf(currentIndex) }
    var lastRenderedTrackId by remember { mutableStateOf(queue.getOrNull(currentIndex)?.id) }
    val latestOnSkipToIndex by rememberUpdatedState(onSkipToIndex)

    val activeTrackId = queue.getOrNull(currentIndex)?.id
    LaunchedEffect(currentIndex, activeTrackId) {
        val indexDelta = currentIndex - lastRenderedIndex
        val trackChanged = activeTrackId != null && activeTrackId != lastRenderedTrackId
        if (indexDelta != 0 || trackChanged) {
            val clampedDelta = when {
                indexDelta != 0 -> indexDelta.coerceIn(-2, 2)
                else -> 1
            }
            val startAngle = (dragTargetAngle + clampedDelta * slotStep).coerceIn(-slotStep * 2f, slotStep * 2f)
            lastRenderedIndex = currentIndex
            lastRenderedTrackId = activeTrackId
            dragTargetAngle = 0f
            dialRotation.snapTo(startAngle)
            dialRotation.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.48f, stiffness = 310f)
            )
        } else {
            lastRenderedIndex = currentIndex
            lastRenderedTrackId = activeTrackId
        }
    }

    val paintFlags = Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG or Paint.SUBPIXEL_TEXT_FLAG
    val numberPaint = remember(density) {
        TextPaint(paintFlags).apply {
            textSize = with(density) { 10.5.sp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val titlePaint = remember(density) {
        TextPaint(paintFlags).apply {
            textSize = with(density) { 15.5.sp.toPx() }
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val artistPaint = remember(density) {
        TextPaint(paintFlags).apply {
            textSize = with(density) { 9.8.sp.toPx() }
            letterSpacing = 0.08f
            textAlign = Paint.Align.CENTER
        }
    }
    val path = remember { android.graphics.Path() }
    val oval = remember { RectF() }
    val velocityTracker = remember { VelocityTracker() }
    val textCache = remember(queue) { HashMap<String, Pair<String, String>>() }
    var cachedArcWidth by remember { mutableFloatStateOf(-1f) }

    fun handleDialRelease(stepDelta: Int) {
        if (queue.isEmpty()) return
        val targetIndex = (currentIndex + stepDelta).coerceIn(0, queue.lastIndex)
        val actualStepDelta = targetIndex - currentIndex
        if (actualStepDelta != 0) {
            latestOnSkipToIndex(targetIndex)
            coroutineScope.launch {
                delay(400)
                if (lastRenderedIndex != targetIndex && dialRotation.value != 0f) {
                    dragTargetAngle = 0f
                    dialRotation.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.50f, stiffness = 380f)
                    )
                }
            }
        } else {
            dragTargetAngle = 0f
            coroutineScope.launch {
                dialRotation.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.50f, stiffness = 380f)
                )
            }
        }
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rArt = w * 0.78f
            val halfW = w / 2f
            val dy = sqrt((rArt * rArt - halfW * halfW).coerceAtLeast(0f))
            val centerY = h + dy

            val rot = dialRotation.value

            // Rotating subtle radial dial ticks along the arch rim
            val rTickInner = rArt + 3.dp.toPx()
            val rTickOuter = rArt + 8.dp.toPx()
            val tickStep = 7f
            val tickPhase = rot % tickStep
            var deg = 224f + tickPhase
            while (deg <= 316f) {
                val edgeDist = abs(deg - 270f) / 46f
                val tickAlpha = (1f - edgeDist).coerceIn(0f, 1f) * 0.28f
                if (tickAlpha > 0.02f) {
                    val rad = deg * PI / 180.0
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    drawLine(
                        color = Color.White.copy(alpha = tickAlpha),
                        start = Offset(halfW + rTickInner * cosA, centerY + rTickInner * sinA),
                        end = Offset(halfW + rTickOuter * cosA, centerY + rTickOuter * sinA),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                deg += tickStep
            }

            // Fixed center indicator tick at 270 deg
            drawLine(
                color = accentColor,
                start = Offset(halfW, centerY - (rArt + 2.dp.toPx())),
                end = Offset(halfW, centerY - (rArt + 10.dp.toPx())),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            val rNumber = rArt + 52.dp.toPx()
            val rTitle = rArt + 33.dp.toPx()
            val rArtist = rArt + 16.dp.toPx()

            // Subtle soft spotlight behind the center active track
            val spotlightCenter = Offset(halfW, centerY - rTitle)
            val spotlightRadius = 86.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = spotlightCenter,
                    radius = spotlightRadius
                ),
                radius = spotlightRadius,
                center = spotlightCenter
            )

            if (queue.isEmpty()) {
                titlePaint.color = android.graphics.Color.WHITE
                oval.set(halfW - rTitle, centerY - rTitle, halfW + rTitle, centerY + rTitle)
                path.reset()
                path.addArc(oval, 256f, 28f)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawTextOnPath("No Track Playing", path, 0f, 0f, titlePaint)
                }
                return@Canvas
            }

            val titleArcLen = (rTitle * Math.toRadians(slotSweep.toDouble())).toFloat()
            val artistArcLen = (rArtist * Math.toRadians(slotSweep.toDouble())).toFloat()
            if (cachedArcWidth != titleArcLen) {
                textCache.clear()
                cachedArcWidth = titleArcLen
            }

            val centerSlotOffset = (-rot / slotStep).roundToInt()
            val startIdx = (currentIndex + centerSlotOffset - 2).coerceAtLeast(0)
            val endIdx = (currentIndex + centerSlotOffset + 2).coerceAtMost(queue.lastIndex)

            for (idx in startIdx..endIdx) {
                val track = queue[idx]
                val trackCenterAngle = 270f + (idx - currentIndex) * slotStep + rot
                val dist = abs(trackCenterAngle - 270f) / slotStep
                if (dist >= 1.85f) continue

                val focus = (1f - dist.coerceIn(0f, 1f))
                val alpha = if (dist <= 1f) {
                    1f - 0.50f * dist
                } else {
                    ((1.85f - dist) / 0.85f).coerceIn(0f, 1f) * 0.50f
                }
                if (alpha <= 0.02f) continue

                val startAngle = trackCenterAngle - slotSweep / 2f

                val numColor = lerp(
                    Color.White.copy(alpha = 0.48f * alpha),
                    accentColor.copy(alpha = alpha),
                    focus
                )
                numberPaint.color = numColor.toArgb()
                titlePaint.color = Color.White.copy(alpha = alpha).toArgb()
                artistPaint.color = Color.White.copy(alpha = 0.72f * alpha).toArgb()

                val cacheKey = "${idx}_${track.id}"
                val (titleText, artistText) = textCache.getOrPut(cacheKey) {
                    val ellipsizedTitle = TextUtils.ellipsize(
                        track.title,
                        titlePaint,
                        titleArcLen * 0.92f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    val ellipsizedArtist = TextUtils.ellipsize(
                        track.artist.uppercase(),
                        artistPaint,
                        artistArcLen * 0.92f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    ellipsizedTitle to ellipsizedArtist
                }
                val trackNumber = String.format("%02d", idx + 1)

                drawIntoCanvas { canvas ->
                    oval.set(halfW - rNumber, centerY - rNumber, halfW + rNumber, centerY + rNumber)
                    path.reset()
                    path.addArc(oval, startAngle, slotSweep)
                    canvas.nativeCanvas.drawTextOnPath(trackNumber, path, 0f, 0f, numberPaint)

                    oval.set(halfW - rTitle, centerY - rTitle, halfW + rTitle, centerY + rTitle)
                    path.reset()
                    path.addArc(oval, startAngle, slotSweep)
                    canvas.nativeCanvas.drawTextOnPath(titleText, path, 0f, 0f, titlePaint)

                    oval.set(halfW - rArtist, centerY - rArtist, halfW + rArtist, centerY + rArtist)
                    path.reset()
                    path.addArc(oval, startAngle, slotSweep)
                    canvas.nativeCanvas.drawTextOnPath(artistText, path, 0f, 0f, artistPaint)
                }
            }
        }

        // Interactive rotary dial gesture zone over the lower curved track wheel
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.58f)
                .pointerInput(currentIndex, queue.size) {
                    detectTapGestures { offset ->
                        if (queue.size <= 1) return@detectTapGestures
                        when {
                            offset.x < size.width * 0.33f && currentIndex > 0 -> handleDialRelease(-1)
                            offset.x > size.width * 0.67f && currentIndex < queue.lastIndex -> handleDialRelease(1)
                        }
                    }
                }
                .pointerInput(currentIndex, queue.size) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragTargetAngle = dialRotation.value
                            velocityTracker.resetTracking()
                        },
                        onDragCancel = {
                            dragTargetAngle = 0f
                            handleDialRelease(0)
                        },
                        onDragEnd = {
                            if (queue.size <= 1) {
                                dragTargetAngle = 0f
                                handleDialRelease(0)
                                return@detectHorizontalDragGestures
                            }
                            val currentAngle = dragTargetAngle
                            val velX = velocityTracker.calculateVelocity().x
                            var stepDelta = (-currentAngle / slotStep).roundToInt()
                            if (stepDelta == 0) {
                                if (velX < -420f || currentAngle <= -9f) stepDelta = 1
                                else if (velX > 420f || currentAngle >= 9f) stepDelta = -1
                            }
                            handleDialRelease(stepDelta)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val degPerPx = slotStep / (size.width * 0.34f).coerceAtLeast(1f)
                            val deltaDeg = dragAmount * degPerPx

                            val maxPos = currentIndex * slotStep
                            val minNeg = -(queue.lastIndex - currentIndex).coerceAtLeast(0) * slotStep

                            val candidate = dragTargetAngle + deltaDeg
                            dragTargetAngle = when {
                                candidate > maxPos -> maxPos + ((candidate - maxPos) * 0.25f).coerceAtMost(8f)
                                candidate < minNeg -> minNeg + ((candidate - minNeg) * 0.25f).coerceAtLeast(-8f)
                                else -> candidate
                            }
                            val targetSnap = dragTargetAngle
                            coroutineScope.launch {
                                dialRotation.snapTo(targetSnap)
                            }
                        }
                    )
                }
        )
    }
}

@Composable
private fun CurvedArcSeekBar(
    progress: Float,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val startAngle = 228f
    val totalSweep = 84f
    val latestOnPreview by rememberUpdatedState(onSeekPreview)
    val latestOnCommit by rememberUpdatedState(onSeekCommit)

    fun pointToFraction(x: Float, y: Float, width: Float, marginPx: Float, topYPx: Float): Float {
        val arcWidth = (width - marginPx * 2).coerceAtLeast(10f)
        val radius = arcWidth * 0.74f
        val centerX = width / 2f
        val centerY = topYPx + radius
        val dx = x - centerX
        val dy = y - centerY
        val rawDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val normalizedDeg = if (rawDeg > 0f) {
            if (dx < 0f) -132f else -48f
        } else {
            rawDeg
        }
        return ((normalizedDeg - (-132f)) / totalSweep).coerceIn(0f, 1f)
    }

    var latestDragFraction by remember { mutableFloatStateOf(progress) }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = pointToFraction(
                        offset.x,
                        offset.y,
                        size.width.toFloat(),
                        16.dp.toPx(),
                        12.dp.toPx()
                    )
                    latestOnCommit(fraction)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val fraction = pointToFraction(
                            offset.x,
                            offset.y,
                            size.width.toFloat(),
                            16.dp.toPx(),
                            12.dp.toPx()
                        )
                        latestDragFraction = fraction
                        latestOnPreview(fraction)
                    },
                    onDragEnd = { latestOnCommit(latestDragFraction) },
                    onDragCancel = { latestOnCommit(latestDragFraction) },
                    onDrag = { change, _ ->
                        change.consume()
                        val fraction = pointToFraction(
                            change.position.x,
                            change.position.y,
                            size.width.toFloat(),
                            16.dp.toPx(),
                            12.dp.toPx()
                        )
                        latestDragFraction = fraction
                        latestOnPreview(fraction)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val arcMarginX = 16.dp.toPx()
            val arcWidth = (size.width - arcMarginX * 2).coerceAtLeast(10f)
            val radius = arcWidth * 0.74f
            val centerX = size.width / 2f
            val topY = 12.dp.toPx()
            val centerY = topY + radius

            val clampedProgress = progress.coerceIn(0f, 1f)
            val activeSweep = totalSweep * clampedProgress

            val topLeft = Offset(centerX - radius, centerY - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            if (activeSweep > 0.5f) {
                drawArc(
                    color = Color.White,
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            val thumbAngleRad = ((startAngle + activeSweep) * PI / 180.0)
            val thumbX = centerX + radius * cos(thumbAngleRad).toFloat()
            val thumbY = centerY + radius * sin(thumbAngleRad).toFloat()

            drawCircle(
                color = Color.White.copy(alpha = 0.30f),
                radius = 10.dp.toPx(),
                center = Offset(thumbX, thumbY)
            )
            drawCircle(
                color = Color.White,
                radius = 5.5.dp.toPx(),
                center = Offset(thumbX, thumbY)
            )
        }
    }
}

@Composable
private fun GlowingPlayPauseHub(
    isPlaying: Boolean,
    accentColor: Color,
    onToggle: () -> Unit
) {
    val buttonScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.03f else 1f,
        animationSpec = spring(),
        label = "playHubScale"
    )

    Box(
        modifier = Modifier.size(134.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            HubPlayingGlow(accentColor = accentColor)
        } else {
            Canvas(modifier = Modifier.size(124.dp)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.20f),
                            accentColor.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    )
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = accentColor.copy(alpha = 0.14f),
                radius = 56.dp.toPx(),
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.24f),
                radius = 45.dp.toPx(),
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .size(72.dp)
                .scale(buttonScale)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggle
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color(0xFF0A0A0A),
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

@Composable
private fun HubPlayingGlow(accentColor: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "hubGlow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.26f,
        targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )
    Box(
        modifier = Modifier
            .size(132.dp)
            .graphicsLayer { alpha = glowAlpha }
            .drawWithCache {
                val brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor,
                        accentColor.copy(alpha = 0.42f),
                        accentColor.copy(alpha = 0.12f),
                        Color.Transparent
                    )
                )
                onDrawBehind {
                    drawCircle(brush = brush)
                }
            }
    )
}

@Composable
private fun UtilityChipButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = accentColor,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accentColor else Color.White.copy(alpha = 0.80f),
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) accentColor else Color.White.copy(alpha = 0.80f)
        )
    }
}
