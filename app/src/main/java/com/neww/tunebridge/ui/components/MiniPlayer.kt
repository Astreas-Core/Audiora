package com.neww.tunebridge.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.neww.tunebridge.core.player.PlayerController
import com.neww.tunebridge.theme.AudioraTheme
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.math.abs

@Composable
fun MiniPlayer(
    playerController: PlayerController = koinInject(),
    onExpand: () -> Unit
) {
    val currentTrack by playerController.currentTrack.collectAsState()
    val currentIndex by playerController.currentIndex.collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()

    val track = currentTrack ?: return

    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val primaryColor = MaterialTheme.colorScheme.primary
    val tokens = AudioraTheme.tokens
    val pillShape = remember { RoundedCornerShape(36.dp) }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "miniPlayerPressScale"
    )

    val swipeOffset = remember { Animatable(0f) }
    val velocityTracker = remember { VelocityTracker() }
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var swipeDirection by remember { mutableIntStateOf(1) }
    var lastObservedIndex by remember { mutableIntStateOf(currentIndex) }
    var lastManualSwipeAtMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(currentIndex) {
        if (System.currentTimeMillis() - lastManualSwipeAtMs > 600L && currentIndex != lastObservedIndex) {
            swipeDirection = if (currentIndex < lastObservedIndex) -1 else 1
        }
        lastObservedIndex = currentIndex
    }

    val maxDragPx = with(density) { 28.dp.toPx() }
    val triggerDragPx = with(density) { 15.dp.toPx() }

    val dragFraction = (abs(swipeOffset.value) / maxDragPx).coerceIn(0f, 1f)
    val isThresholdMet = abs(swipeOffset.value) >= triggerDragPx

    Box(
        modifier = Modifier
            .width(122.dp)
            .height(66.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        rawDragX = 0f
                        velocityTracker.resetTracking()
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            swipeOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.52f, stiffness = 420f)
                            )
                        }
                    },
                    onDragEnd = {
                        val currentX = swipeOffset.value
                        val velX = velocityTracker.calculateVelocity().x
                        when {
                            currentX <= -triggerDragPx || velX <= -380f -> {
                                swipeDirection = 1
                                lastManualSwipeAtMs = System.currentTimeMillis()
                                playerController.skipToNext()
                            }
                            currentX >= triggerDragPx || velX >= 380f -> {
                                swipeDirection = -1
                                lastManualSwipeAtMs = System.currentTimeMillis()
                                playerController.skipToPrevious()
                            }
                        }
                        coroutineScope.launch {
                            swipeOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.48f, stiffness = 420f)
                            )
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        rawDragX += dragAmount
                        val damped = (rawDragX * 0.52f).coerceIn(-maxDragPx, maxDragPx)
                        coroutineScope.launch {
                            swipeOffset.snapTo(damped)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            MiniPlayerAmbientPulse(color = primaryColor)
        }

        // Peeking directional badge (Previous on left edge when swiping right, Next on right edge when swiping left)
        if (swipeOffset.value > 2f) {
            MiniPlayerPeekCue(
                icon = Icons.Rounded.SkipPrevious,
                progress = dragFraction,
                ready = isThresholdMet,
                accentColor = primaryColor,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp)
            )
        } else if (swipeOffset.value < -2f) {
            MiniPlayerPeekCue(
                icon = Icons.Rounded.SkipNext,
                progress = dragFraction,
                ready = isThresholdMet,
                accentColor = primaryColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
            )
        }

        Row(
            modifier = Modifier
                .width(118.dp)
                .height(62.dp)
                .graphicsLayer {
                    val scaleDown = 1f - 0.04f * dragFraction
                    translationX = swipeOffset.value
                    scaleX = pressScale * scaleDown
                    scaleY = pressScale * scaleDown
                }
                .background(tokens.miniPlayerSurface, pillShape)
                .border(
                    width = 1.dp,
                    color = if (isThresholdMet) primaryColor.copy(alpha = 0.72f) else tokens.glassBorder,
                    shape = pillShape
                )
                .clip(pillShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onExpand
                )
                .padding(horizontal = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Circle: Vinyl-roll + directional animated cover art + live progress ring
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                MiniPlayerProgressRing(
                    playerController = playerController,
                    color = primaryColor
                )

                AnimatedContent(
                    targetState = track,
                    contentKey = { it.id },
                    transitionSpec = {
                        val forward = swipeDirection >= 0
                        (slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { width ->
                            if (forward) width else -width
                        } + scaleIn(initialScale = 0.72f, animationSpec = tween(220)) + fadeIn(tween(180)))
                            .togetherWith(
                                slideOutHorizontally(tween(170, easing = FastOutSlowInEasing)) { width ->
                                    if (forward) -width else width
                                } + scaleOut(targetScale = 0.68f, animationSpec = tween(170)) + fadeOut(tween(140))
                            )
                    },
                    modifier = Modifier
                        .size(39.dp)
                        .clip(CircleShape),
                    label = "miniPlayerArtSwap"
                ) { targetTrack ->
                    FastCachedThumbImage(
                        url = targetTrack.albumArtUrl,
                        contentDescription = targetTrack.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = (swipeOffset.value / maxDragPx) * 28f
                            }
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            // Right Circle: Luminous Play/Pause hub matching Player & Collection hubs
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .border(
                            width = 1.2.dp,
                            color = primaryColor.copy(alpha = if (isPlaying) 0.45f else 0.18f),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White, CircleShape)
                        .clickable { playerController.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color(0xFF0A0A0A),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerPeekCue(
    icon: ImageVector,
    progress: Float,
    ready: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val scale = 0.65f + 0.40f * progress
    Box(
        modifier = modifier
            .size(24.dp)
            .graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                scaleX = scale
                scaleY = scale
            }
            .background(
                color = if (ready) accentColor else Color.White.copy(alpha = 0.16f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (ready) Color(0xFF0A0A0A) else Color.White,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun MiniPlayerAmbientPulse(color: Color) {
    val pulseTransition = rememberInfiniteTransition(label = "miniGlow")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "miniGlowAlpha"
    )
    Box(
        modifier = Modifier
            .width(122.dp)
            .height(66.dp)
            .graphicsLayer { alpha = glowAlpha }
            .drawWithCache {
                val glowCenter = Offset(size.width * 0.72f, size.height * 0.50f)
                val glowRadius = size.width * 0.56f
                val brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.75f),
                        color.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                )
                onDrawBehind {
                    drawRoundRect(
                        brush = brush,
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
    )
}

@Composable
private fun MiniPlayerProgressRing(
    playerController: PlayerController,
    color: Color
) {
    val currentPosition by playerController.currentPosition.collectAsState()
    val duration by playerController.duration.collectAsState()
    val progress = if (duration > 0) (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    Canvas(modifier = Modifier.fillMaxSize()) {
        val inset = 2.dp.toPx()
        val strokePx = 2.2.dp.toPx()
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = size.minDimension / 2f - inset,
            style = Stroke(width = strokePx)
        )
        if (progress > 0f) {
            val diameter = size.minDimension - inset * 2f
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(diameter, diameter),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}
