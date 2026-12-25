package com.neww.tunebridge.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.neww.tunebridge.theme.AudioraTheme
import kotlin.math.roundToInt

/**
 * Pre-bakes the ambient radial glow into a tiny 144x288 GPU texture once per theme change
 * so per-frame rendering is a single texture blit instead of full-screen radial shader passes.
 */
@Composable
fun AudioraAmbientBackground(
    modifier: Modifier = Modifier,
    accentGlow: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = AudioraTheme.tokens
    val bgColor = tokens.background
    val glowPrimary = tokens.ambientGlowPrimary
    val glowSoft = tokens.ambientGlowSoft

    val bakedBackground: ImageBitmap = remember(bgColor, accentGlow, glowPrimary, glowSoft) {
        val w = 144
        val h = 288
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        canvas.drawColor(bgColor.toArgb())

        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.DITHER_FLAG)

        val topCx = w * 0.42f
        val topCy = h * 0.12f
        val topRadius = w * 0.96f
        paint.shader = RadialGradient(
            topCx,
            topCy,
            topRadius,
            intArrayOf(
                accentGlow.copy(alpha = 0.13f).toArgb(),
                glowPrimary.copy(alpha = 0.22f).toArgb(),
                glowSoft.copy(alpha = 0.11f).toArgb(),
                glowSoft.copy(alpha = 0.03f).toArgb(),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.28f, 0.58f, 0.82f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(topCx, topCy, topRadius, paint)

        val botCx = w * 0.85f
        val botCy = h * 0.88f
        val botRadius = w * 0.80f
        paint.shader = RadialGradient(
            botCx,
            botCy,
            botRadius,
            intArrayOf(
                glowPrimary.copy(alpha = 0.17f).toArgb(),
                glowSoft.copy(alpha = 0.07f).toArgb(),
                android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(botCx, botCy, botRadius, paint)

        bmp.asImageBitmap()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(
                image = bakedBackground,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Medium
            )
        }

        content()
    }
}

/**
 * Translucent circular glass icon button with subtle border matching the mockup controls.
 */
@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    containerColor: Color = AudioraTheme.tokens.glassSurface,
    borderColor: Color = AudioraTheme.tokens.glassBorder,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor, CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Applies top padding equal to the status bar / display cutout inset when edge-to-edge is active.
 */
@Composable
fun Modifier.topSafeBarPadding(): Modifier =
    this.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
