package com.neww.tunebridge.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.neww.tunebridge.R
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.rememberDrawableImageRequest
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val contentAlpha = remember { Animatable(0f) }
    val dragOffset = remember { Animatable(0f) }
    var triggered by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val tokens = AudioraTheme.tokens
    val logoRequest = rememberDrawableImageRequest(R.drawable.custom_logo, sizePx = 120)

    val quoteText = remember(primaryColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White)) { append("WHERE\n") }
            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.76f))) { append("WORDS FAIL,\n") }
            withStyle(SpanStyle(color = primaryColor)) { append("MUSIC\n") }
            withStyle(SpanStyle(color = Color.White)) { append("SPEAKS.") }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (contentAlpha.value < 0.99f) Modifier.graphicsLayer { alpha = contentAlpha.value }
                else Modifier
            )
    ) {
        // Cached full-bleed acoustic vinyl orbital rings + side radial ticks filling the frame edge-to-edge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width * 0.5f, size.height * 0.40f)
                    val outerRadius = size.width * 0.62f
                    val midRadius = size.width * 0.47f
                    val innerRadius = size.width * 0.34f
                    val glowRadius = size.width * 0.64f

                    val centerGlow = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.14f),
                            tokens.ambientGlowPrimary.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    )
                    val ringStrokeThin = Stroke(width = 1.dp.toPx())
                    val ringStrokeMid = Stroke(width = 1.2.dp.toPx())
                    val tickInner = outerRadius - 8.dp.toPx()
                    val tickOuter = outerRadius + 4.dp.toPx()
                    val tickStroke = 1.4.dp.toPx()

                    onDrawBehind {
                        drawCircle(brush = centerGlow, radius = glowRadius, center = center)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = outerRadius,
                            center = center,
                            style = ringStrokeThin
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.10f),
                            radius = midRadius,
                            center = center,
                            style = ringStrokeMid
                        )
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.16f),
                            radius = innerRadius,
                            center = center,
                            style = ringStrokeThin
                        )

                        // Delicate radial acoustic ticks framing both left and right flanks
                        val bands = listOf(-32..32, 148..212)
                        for (band in bands) {
                            var deg = band.first.toFloat()
                            while (deg <= band.last) {
                                val distFromHoriz = if (deg <= 90f) abs(deg) / 32f else abs(deg - 180f) / 32f
                                val alpha = (1f - distFromHoriz).coerceIn(0f, 1f) * 0.38f
                                if (alpha > 0.03f) {
                                    val rad = deg * PI / 180.0
                                    val cosA = cos(rad).toFloat()
                                    val sinA = sin(rad).toFloat()
                                    drawLine(
                                        color = primaryColor.copy(alpha = alpha),
                                        start = Offset(center.x + tickInner * cosA, center.y + tickInner * sinA),
                                        end = Offset(center.x + tickOuter * cosA, center.y + tickOuter * sinA),
                                        strokeWidth = tickStroke,
                                        cap = StrokeCap.Round
                                    )
                                }
                                deg += 6f
                            }
                        }
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .topSafeBarPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Anchored Top Brand Strip spanning full width cleanly
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = logoRequest,
                        contentDescription = "Audiora",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.2.dp, primaryColor.copy(alpha = 0.72f), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Audiora",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp
                        )
                        Text(
                            text = "LOSSLESS STREAM",
                            color = primaryColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .background(tokens.glassSurface, CircleShape)
                        .border(1.dp, tokens.glassBorder, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "HI-RES",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            // 2. Full-Width Framed Quote Stage with balanced acoustic waveform wings
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "00  •  SONIC MANIFESTO",
                    color = primaryColor.copy(alpha = 0.90f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.0.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SplashWaveformWing(
                        accentColor = Color.White.copy(alpha = 0.56f),
                        tipColor = primaryColor,
                        mirrored = false
                    )

                    Text(
                        text = quoteText,
                        fontSize = 39.sp,
                        lineHeight = 37.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.6).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                scaleX = 0.94f
                                scaleY = 1.08f
                            }
                    )

                    SplashWaveformWing(
                        accentColor = Color.White.copy(alpha = 0.56f),
                        tipColor = primaryColor,
                        mirrored = true
                    )
                }
            }

            // 3. Bottom Editorial CTA & Overlap-Free Magnetic Swipe Capsule
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.08f),
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(bottom = 18.dp)
                )

                Text(
                    text = "STREAM  •  SYNCED LYRICS  •  OFFLINE",
                    color = primaryColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Start Your\nSonic Journey",
                    color = Color.White,
                    fontSize = 33.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.8).sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Dive into a world of music — discover tracks, import playlists, and listen offline.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(24.dp))

                SplashSwipeCapsule(
                    dragOffset = dragOffset,
                    triggered = triggered,
                    primaryColor = primaryColor,
                    onPrimaryColor = onPrimaryColor,
                    glassSurface = tokens.glassSurface,
                    glassBorder = tokens.glassBorder,
                    onComplete = {
                        if (!triggered) {
                            triggered = true
                            onTimeout()
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun SplashSwipeCapsule(
    dragOffset: Animatable<Float, *>,
    triggered: Boolean,
    primaryColor: Color,
    onPrimaryColor: Color,
    glassSurface: Color,
    glassBorder: Color,
    onComplete: () -> Unit
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val pillShape = remember { RoundedCornerShape(36.dp) }
    val velocityTracker = remember { VelocityTracker() }

    // Attach pointerInput to the STATIC pill container so drag coordinates never oscillate
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(glassSurface, pillShape)
            .border(1.dp, glassBorder, pillShape)
            .clip(pillShape)
            .clickable(onClick = onComplete)
    ) {
        val horizontalInsetPx = with(density) { 8.dp.toPx() }
        val knobSizePx = with(density) { 52.dp.toPx() }
        val maxTravelPx = with(density) { (maxWidth - 68.dp).toPx().coerceAtLeast(1f) }
        val dragProgress = (dragOffset.value / maxTravelPx).coerceIn(0f, 1f)
        var localDragX by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(maxTravelPx) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            localDragX = dragOffset.value
                            velocityTracker.resetTracking()
                        },
                        onDragCancel = {
                            coroutineScope.launch {
                                dragOffset.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))
                            }
                        },
                        onDragEnd = {
                            val velX = velocityTracker.calculateVelocity().x
                            val passedThreshold = localDragX >= maxTravelPx * 0.48f || velX >= 520f
                            if (passedThreshold && !triggered) {
                                coroutineScope.launch {
                                    dragOffset.animateTo(maxTravelPx, tween(110, easing = FastOutSlowInEasing))
                                    onComplete()
                                }
                            } else {
                                coroutineScope.launch {
                                    dragOffset.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            localDragX = (localDragX + dragAmount).coerceIn(0f, maxTravelPx)
                            coroutineScope.launch {
                                dragOffset.snapTo(localDragX)
                            }
                        }
                    )
                }
                .drawBehind {
                    val progress = (dragOffset.value / maxTravelPx).coerceIn(0f, 1f)
                    if (progress > 0.01f) {
                        val trailWidth = (horizontalInsetPx + knobSizePx + horizontalInsetPx * progress + dragOffset.value)
                            .coerceAtMost(size.width)
                        val radiusPx = size.height / 2f
                        drawRoundRect(
                            color = primaryColor.copy(alpha = 0.14f + 0.16f * progress),
                            topLeft = Offset.Zero,
                            size = Size(trailWidth, size.height),
                            cornerRadius = CornerRadius(radiusPx, radiusPx)
                        )
                    }
                }
                .padding(horizontal = 8.dp)
        ) {
            // Centered CTA label bounded cleanly between the two 52.dp end caps, fading away on drag
            Text(
                text = "Turn on your music",
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 62.dp)
                    .graphicsLayer {
                        alpha = (1f - dragProgress * 2.2f).coerceIn(0f, 1f)
                    }
            )

            // Stationary destination dock ring aligned CenterEnd, fading cleanly as the knob docks in
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(52.dp)
                    .graphicsLayer {
                        alpha = (1f - dragProgress * 1.4f).coerceIn(0f, 1f)
                    }
                    .background(Color.White.copy(alpha = 0.06f), CircleShape)
                    .border(1.dp, glassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(22.dp)
                )
            }

            // Draggable leading knob rendered on top (CenterStart + translationX), never occluded or colliding
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        translationX = dragOffset.value
                    }
                    .size(52.dp)
                    .background(primaryColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoubleArrow,
                    contentDescription = "Start listening",
                    tint = onPrimaryColor,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun SplashWaveformWing(
    accentColor: Color,
    tipColor: Color,
    mirrored: Boolean,
    modifier: Modifier = Modifier
) {
    val heights = remember(mirrored) {
        val pattern = listOf(8.dp, 16.dp, 26.dp, 14.dp, 20.dp)
        if (mirrored) pattern.asReversed() else pattern
    }
    val barShape = remember { RoundedCornerShape(2.dp) }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEachIndexed { index, barHeight ->
            val isAccentBar = if (mirrored) index == 0 || index == 2 else index == heights.lastIndex || index == 3
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(barHeight)
                    .background(if (isAccentBar) tipColor else accentColor, barShape)
            )
        }
    }
}
