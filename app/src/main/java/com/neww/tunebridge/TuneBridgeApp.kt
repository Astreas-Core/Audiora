package com.neww.tunebridge

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ExifOrientationPolicy
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import okhttp3.OkHttpClient
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class TuneBridgeApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@TuneBridgeApp)
            modules(com.neww.tunebridge.core.di.appModule)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun newImageLoader(): ImageLoader {
        // Bound network & decode parallelism so background image loading never starves 120Hz UI/RenderThread frames
        val fetchDispatcher = Dispatchers.IO.limitedParallelism(4)
        val decodeDispatcher = Dispatchers.Default.limitedParallelism(2)

        return ImageLoader.Builder(this)
            .okHttpClient { get<OkHttpClient>() }
            .fetcherDispatcher(fetchDispatcher)
            .decoderDispatcher(decodeDispatcher)
            .interceptorDispatcher(decodeDispatcher)
            .bitmapFactoryMaxParallelism(2)
            .bitmapFactoryExifOrientationPolicy(ExifOrientationPolicy.IGNORE)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.28)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .allowHardware(true)
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }
}
