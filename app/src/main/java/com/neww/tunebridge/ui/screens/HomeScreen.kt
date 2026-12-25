package com.neww.tunebridge.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neww.tunebridge.R
import com.neww.tunebridge.core.db.LocalLibraryRepository
import com.neww.tunebridge.core.models.TrackModel
import com.neww.tunebridge.core.player.PlayerController
import com.neww.tunebridge.theme.AudioraTheme
import com.neww.tunebridge.ui.components.FastCachedCardImage
import com.neww.tunebridge.ui.components.FastCachedDrawableImage
import com.neww.tunebridge.ui.components.GlassCircleButton
import com.neww.tunebridge.ui.components.prefetchTrackThumbnails
import com.neww.tunebridge.ui.components.topSafeBarPadding
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

private data class MoodItem(
    val label: String,
    val query: String,
    val subtitle: String,
    val drawableResId: Int
)

@Composable
fun HomeScreen(
    repository: LocalLibraryRepository = koinInject(),
    playerController: PlayerController = koinInject(),
    onNavigateToSettings: () -> Unit = {},
    onNavigateToSearch: (String) -> Unit = {},
    onNavigateToRecent: () -> Unit = {},
    onNavigateToLibrary: () -> Unit = {}
) {
    val recentTracks by repository.getRecentTracks().collectAsState()
    val likedSongs by repository.getLikedSongs().collectAsState()
    val isPlaying by playerController.isPlaying.collectAsState()
    val context = LocalContext.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tokens = AudioraTheme.tokens

    var greeting by remember { mutableStateOf("Good Morning!") }
    LaunchedEffect(Unit) {
        while (true) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            greeting = when (hour) {
                in 5..11 -> "Good Morning!"
                in 12..17 -> "Good Afternoon!"
                in 18..21 -> "Good Evening!"
                else -> "Good Night!"
            }
            delay(60000)
        }
    }

    val moods = remember {
        listOf(
            MoodItem("Top Hits", "top hits", "Trending soundtracks", R.drawable.mood_top_hits),
            MoodItem("Workout", "workout mix", "High energy beats", R.drawable.mood_workout),
            MoodItem("Commute", "lofi commute", "Smooth chill rides", R.drawable.mood_commute),
            MoodItem("Feel Good", "feel good songs", "Uplifting vibes", R.drawable.mood_feel_good),
            MoodItem("Relax", "relaxing music", "Unwind & focus", R.drawable.mood_relax)
        )
    }

    val quickTracks = remember(recentTracks, likedSongs) {
        (recentTracks + likedSongs).distinctBy { it.id }.take(12)
    }

    LaunchedEffect(quickTracks) {
        prefetchTrackThumbnails(context, quickTracks, limit = 12)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .topSafeBarPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
    ) {
        item(key = "header", contentType = "header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        FastCachedDrawableImage(
                            resId = R.drawable.custom_logo,
                            sizePx = 140,
                            contentDescription = "Audiora",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, primaryColor.copy(alpha = 0.7f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = greeting,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Audiora",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                if (isPlaying) {
                                    AudioVisualizer(isPlaying = true)
                                }
                            }
                        }
                    }

                    GlassCircleButton(
                        onClick = onNavigateToSettings,
                        size = 46.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Subtle concave arch horizon line connecting Home to Player, Playlist & Search
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val radius = w * 1.15f
                            val hw = w / 2f
                            val dy = sqrt((radius * radius - hw * hw).coerceAtLeast(0f))
                            val cy = h + dy
                            val startDeg = Math.toDegrees(atan2((h - cy).toDouble(), (-hw).toDouble())).toFloat()
                            val endDeg = Math.toDegrees(atan2((h - cy).toDouble(), (w - hw).toDouble())).toFloat()
                            val arcTopLeft = Offset(hw - radius, cy - radius)
                            val arcSize = Size(radius * 2f, radius * 2f)
                            val arcStroke = Stroke(width = 1.dp.toPx())
                            val pipRadius = 2.5.dp.toPx()
                            val pipCenter = Offset(hw, cy - radius)

                            onDrawBehind {
                                drawArc(
                                    color = Color.White.copy(alpha = 0.11f),
                                    startAngle = startDeg,
                                    sweepAngle = endDeg - startDeg,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = arcStroke
                                )
                                drawCircle(
                                    color = primaryColor.copy(alpha = 0.72f),
                                    radius = pipRadius,
                                    center = pipCenter
                                )
                            }
                        }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        if (quickTracks.isNotEmpty()) {
            item(key = "quickTracks", contentType = "quickTracks") {
                val hasRecent = recentTracks.isNotEmpty()
                SectionHeaderRow(
                    title = if (hasRecent) "Recently Played" else "Liked Tracks",
                    actionText = "See all",
                    onActionClick = if (hasRecent) onNavigateToRecent else onNavigateToLibrary
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(quickTracks, key = { _, t -> t.id }) { index, track ->
                        SquareTrackCard(
                            track = track,
                            onClick = { playerController.playQueue(quickTracks, index) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(28.dp))
            }
        } else {
            item(key = "emptyPrompt", contentType = "emptyPrompt") {
                val shape = remember { RoundedCornerShape(22.dp) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .background(tokens.glassSurface, shape)
                        .border(1.dp, tokens.glassBorder, shape)
                        .clickable { onNavigateToSearch("") }
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .background(primaryColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Find your first track",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Search any song or explore the curated moods below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(26.dp))
            }
        }

        item(key = "moodsHeader", contentType = "sectionHeader") {
            SectionHeaderRow(
                title = "Discover Moods",
                actionText = "Search",
                onActionClick = { onNavigateToSearch(moods.first().query) }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Featured Mood Banner + balanced 2x2 grid fill Home cleanly without Categories/Playlists/Jump Back In
        item(key = "moodsFeatured", contentType = "featuredMood") {
            val featured = moods.first()
            MoodBannerCard(
                title = featured.label,
                subtitle = featured.subtitle,
                drawableResId = featured.drawableResId,
                height = 154.dp,
                badge = "FEATURED MIX",
                decodeSize = 480,
                onClick = { onNavigateToSearch(featured.query) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        val gridRows = moods.drop(1).chunked(2)
        itemsIndexed(
            items = gridRows,
            key = { index, _ -> "mood_grid_row_$index" },
            contentType = { _, _ -> "moodGridRow" }
        ) { _, pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { mood ->
                    MoodBannerCard(
                        title = mood.label,
                        subtitle = mood.subtitle,
                        drawableResId = mood.drawableResId,
                        height = 124.dp,
                        badge = null,
                        decodeSize = 340,
                        onClick = { onNavigateToSearch(mood.query) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionText: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onActionClick)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SquareTrackCard(track: TrackModel, onClick: () -> Unit) {
    val cardShape = remember { RoundedCornerShape(20.dp) }
    val barShape = remember { RoundedCornerShape(2.dp) }

    Column(
        modifier = Modifier
            .width(150.dp)
            .clickable(onClick = onClick)
    ) {
        FastCachedCardImage(
            url = track.albumArtUrl,
            sizePx = 300,
            contentDescription = track.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(cardShape)
                .background(MaterialTheme.colorScheme.surfaceVariant, cardShape)
                .border(1.dp, AudioraTheme.tokens.glassBorder, cardShape),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(15.dp)
                    .background(MaterialTheme.colorScheme.primary, barShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 9.dp, top = 2.dp)
        )
    }
}

@Composable
private fun MoodBannerCard(
    title: String,
    subtitle: String,
    drawableResId: Int,
    height: Dp,
    badge: String?,
    decodeSize: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AudioraTheme.tokens
    val primaryColor = MaterialTheme.colorScheme.primary
    val shape = remember { RoundedCornerShape(24.dp) }

    val overlayBrush = remember(tokens.background, tokens.surface) {
        Brush.horizontalGradient(
            colors = listOf(
                tokens.background.copy(alpha = 0.90f),
                tokens.surface.copy(alpha = 0.72f),
                tokens.background.copy(alpha = 0.24f)
            )
        )
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape)
            .border(1.dp, tokens.glassBorder, shape)
            .clickable(onClick = onClick)
    ) {
        FastCachedDrawableImage(
            resId = drawableResId,
            sizePx = decodeSize,
            contentDescription = title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(overlayBrush)
        )

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                if (badge != null) {
                    Text(
                        text = badge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = primaryColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = title,
                    style = if (badge != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Explore $title",
                tint = primaryColor,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun AudioVisualizer(isPlaying: Boolean) {
    val barColor = MaterialTheme.colorScheme.primary
    if (!isPlaying) return

    val infiniteTransition = rememberInfiniteTransition(label = "visualizer")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "visPhase"
    )

    Canvas(
        modifier = Modifier
            .padding(start = 8.dp)
            .width(22.dp)
            .height(18.dp)
            .graphicsLayer { }
    ) {
        val barCount = 4
        val gap = 2.5.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until barCount) {
            val wave = 0.35f + 0.65f * ((sin(phase + i * 1.3f) + 1f) * 0.5f)
            val barHeight = size.height * wave
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = corner
            )
        }
    }
}
