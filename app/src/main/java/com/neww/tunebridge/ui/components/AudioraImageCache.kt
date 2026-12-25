package com.neww.tunebridge.ui.components

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.imageLoader
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.neww.tunebridge.core.models.TrackModel

private object FastImageBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(240)

    fun get(key: String?): ImageBitmap? {
        if (key == null) return null
        return cache.get(key)
    }

    fun putFromDrawable(key: String?, drawable: android.graphics.drawable.Drawable) {
        if (key == null) return
        val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return
        if (!bitmap.isRecycled) {
            cache.put(key, bitmap.asImageBitmap())
        }
    }

    fun clear() {
        cache.evictAll()
    }
}

fun clearFastImageMemoryCache() {
    FastImageBitmapCache.clear()
}

fun toThumbnailArtUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return if (url.contains("saavncdn.com", ignoreCase = true)) {
        url.replace("500x500", "150x150")
    } else {
        url
    }
}

private fun thumbCacheKeyString(thumbUrl: String?): String? =
    thumbUrl?.let { "thumb_144_$it" }

private fun cardCacheKeyString(url: String?, sizePx: Int): String? =
    url?.takeIf { it.isNotBlank() }?.let { "card_${sizePx}_$it" }

fun buildThumbImageRequest(context: Context, url: String?): ImageRequest {
    val thumbUrl = toThumbnailArtUrl(url)
    val key = thumbCacheKeyString(thumbUrl)
    return ImageRequest.Builder(context)
        .data(thumbUrl)
        .size(144)
        .precision(Precision.INEXACT)
        .scale(Scale.FILL)
        .apply {
            if (key != null) {
                memoryCacheKey(key)
                diskCacheKey(key)
                listener(onSuccess = { _, result ->
                    FastImageBitmapCache.putFromDrawable(key, result.drawable)
                })
            }
        }
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .allowHardware(true)
        .allowRgb565(true)
        .crossfade(false)
        .build()
}

fun buildCardImageRequest(context: Context, url: String?, sizePx: Int = 300): ImageRequest {
    val key = cardCacheKeyString(url, sizePx)
    val thumbKey = thumbCacheKeyString(toThumbnailArtUrl(url))?.let { MemoryCache.Key(it) }
    return ImageRequest.Builder(context)
        .data(url)
        .size(sizePx)
        .precision(Precision.INEXACT)
        .scale(Scale.FILL)
        .placeholderMemoryCacheKey(thumbKey)
        .apply {
            if (key != null) {
                memoryCacheKey(key)
                diskCacheKey(key)
                listener(onSuccess = { _, result ->
                    FastImageBitmapCache.putFromDrawable(key, result.drawable)
                })
            }
        }
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .allowHardware(true)
        .allowRgb565(true)
        .crossfade(false)
        .build()
}

@Composable
fun rememberThumbImageRequest(url: String?): ImageRequest {
    val context = LocalContext.current
    return remember(url) { buildThumbImageRequest(context, url) }
}

@Composable
fun rememberCardImageRequest(url: String?, sizePx: Int = 300): ImageRequest {
    val context = LocalContext.current
    return remember(url, sizePx) { buildCardImageRequest(context, url, sizePx) }
}

@Composable
fun rememberHeroImageRequest(url: String?, sizePx: Int = 640): ImageRequest {
    val context = LocalContext.current
    return remember(url, sizePx) {
        val thumbKey = thumbCacheKeyString(toThumbnailArtUrl(url))?.let { MemoryCache.Key(it) }
        ImageRequest.Builder(context)
            .data(url)
            .size(sizePx)
            .precision(Precision.INEXACT)
            .scale(Scale.FILL)
            .placeholderMemoryCacheKey(thumbKey)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .allowHardware(true)
            .allowRgb565(true)
            .crossfade(false)
            .build()
    }
}

@Composable
fun rememberDrawableImageRequest(@DrawableRes resId: Int, sizePx: Int): ImageRequest {
    val context = LocalContext.current
    return remember(resId, sizePx) {
        val key = "res_${resId}_$sizePx"
        ImageRequest.Builder(context)
            .data(resId)
            .size(sizePx)
            .precision(Precision.INEXACT)
            .scale(Scale.FILL)
            .memoryCacheKey(key)
            .listener(onSuccess = { _, result ->
                FastImageBitmapCache.putFromDrawable(key, result.drawable)
            })
            .memoryCachePolicy(CachePolicy.ENABLED)
            .allowHardware(true)
            .allowRgb565(true)
            .crossfade(false)
            .build()
    }
}

@Composable
private fun FastCachedImageSlot(
    cacheKey: String?,
    fallbackRequest: @Composable () -> ImageRequest,
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale
) {
    val cachedBitmap = remember(cacheKey) { FastImageBitmapCache.get(cacheKey) }
    if (cachedBitmap != null) {
        val painter = remember(cachedBitmap) { BitmapPainter(cachedBitmap) }
        Image(
            painter = painter,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        AsyncImage(
            model = fallbackRequest(),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}

/**
 * Renders an already-decoded thumbnail bitmap synchronously on frame 0 without launching
 * Coil coroutines during fast list scrolling, falling back to AsyncImage on cold miss.
 */
@Composable
fun FastCachedThumbImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val key = remember(url) { thumbCacheKeyString(toThumbnailArtUrl(url)) }
    FastCachedImageSlot(
        cacheKey = key,
        fallbackRequest = { rememberThumbImageRequest(url) },
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}

/**
 * Renders medium square/card artwork synchronously from in-memory LruCache when available,
 * eliminating blank-frame flickers across tabs and grids.
 */
@Composable
fun FastCachedCardImage(
    url: String?,
    sizePx: Int = 300,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val key = remember(url, sizePx) { cardCacheKeyString(url, sizePx) }
    FastCachedImageSlot(
        cacheKey = key,
        fallbackRequest = { rememberCardImageRequest(url, sizePx) },
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}

/**
 * Renders bundled drawable resources synchronously from memory once decoded, preventing
 * text-before-background flashes during navigation or theme refreshes.
 */
@Composable
fun FastCachedDrawableImage(
    @DrawableRes resId: Int,
    sizePx: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val key = remember(resId, sizePx) { "res_${resId}_$sizePx" }
    FastCachedImageSlot(
        cacheKey = key,
        fallbackRequest = { rememberDrawableImageRequest(resId, sizePx) },
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}

fun prefetchTrackThumbnails(
    context: Context,
    tracks: List<TrackModel>,
    startIndex: Int = 0,
    limit: Int = 20
) {
    if (tracks.isEmpty() || startIndex >= tracks.size) return
    val loader = context.imageLoader
    val safeStart = startIndex.coerceAtLeast(0)
    val safeEnd = (safeStart + limit).coerceAtMost(tracks.size)
    val seen = HashSet<String>(limit)
    for (i in safeStart until safeEnd) {
        val url = tracks[i].albumArtUrl ?: continue
        if (!seen.add(url)) continue
        val thumbKey = thumbCacheKeyString(toThumbnailArtUrl(url))
        if (FastImageBitmapCache.get(thumbKey) == null) {
            loader.enqueue(buildThumbImageRequest(context, url))
        }
    }
}

fun prefetchCardUrls(
    context: Context,
    urls: List<String?>,
    sizePx: Int = 300,
    limit: Int = 20
) {
    if (urls.isEmpty()) return
    val loader = context.imageLoader
    urls.asSequence()
        .filterNotNull()
        .filter { it.isNotBlank() && !it.contains("via.placeholder.com", ignoreCase = true) }
        .distinct()
        .take(limit)
        .forEach { url ->
            val key = cardCacheKeyString(url, sizePx)
            if (FastImageBitmapCache.get(key) == null) {
                loader.enqueue(buildCardImageRequest(context, url, sizePx))
            }
        }
}
