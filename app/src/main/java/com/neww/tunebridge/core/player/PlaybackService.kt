package com.neww.tunebridge.core.player

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.neww.tunebridge.core.services.EqualizerRepository
import com.neww.tunebridge.core.services.YouTubeScraper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.android.inject
import java.io.IOException

class PlaybackService : MediaLibraryService() {
    companion object {
        const val ACTION_START_SLEEP_TIMER = "com.neww.tunebridge.START_SLEEP_TIMER"
        const val ACTION_CANCEL_SLEEP_TIMER = "com.neww.tunebridge.CANCEL_SLEEP_TIMER"
        const val EXTRA_DURATION_MS = "duration_ms"
        const val EXTRA_END_OF_TRACK = "end_of_track"
    }

    private var mediaSession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null
    private val equalizerRepository: EqualizerRepository by inject()
    private val youtubeScraper: YouTubeScraper by inject()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var sleepRunnable: Runnable? = null
    private var fadeRunnable: Runnable? = null
    private var pauseAfterCurrentTrack = false

    override fun onCreate() {
        super.onCreate()

        val resolver = object : ResolvingDataSource.Resolver {
            override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
                val uri = dataSpec.uri
                if (uri.scheme == "tunebridge") {
                    uri.getQueryParameter("id") ?: return dataSpec
                    val title = uri.getQueryParameter("title") ?: ""
                    val artist = uri.getQueryParameter("artist") ?: ""
                    val videoId = uri.getQueryParameter("videoId")

                    val streamUrl = runBlocking(Dispatchers.IO) {
                        val vid = videoId ?: youtubeScraper.searchVideoId(title, artist)
                        if (vid != null) {
                            youtubeScraper.getStreamUrl(vid)
                        } else null
                    }

                    if (streamUrl != null) {
                        return dataSpec.withUri(Uri.parse(streamUrl))
                    } else {
                        throw IOException("Failed to resolve stream URL for tunebridge uri")
                    }
                }
                return dataSpec
            }
        }

        val dataSourceFactory = ResolvingDataSource.Factory(
            DefaultDataSource.Factory(this),
            resolver
        )

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player?.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                equalizerRepository.initEqualizer(audioSessionId)
            }
        })

        player?.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val sessionId = player?.audioSessionId ?: 0
                    if (sessionId != 0 && !equalizerRepository.isInitialized.value) {
                        equalizerRepository.initEqualizer(sessionId)
                    }
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && pauseAfterCurrentTrack &&
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
                ) {
                    pauseAfterCurrentTrack = false
                    player?.pauseAtEndOfMediaItems = false
                }
            }
        })

        mediaSession = MediaLibrarySession.Builder(this, player!!, Callback())
            .build()
    }

    private fun scheduleServiceSleepTimer(durationMs: Long, endOfTrack: Boolean) {
        cancelServiceSleepTimer()
        val exo = player ?: return

        if (endOfTrack) {
            pauseAfterCurrentTrack = true
            exo.pauseAtEndOfMediaItems = true
            return
        }

        if (durationMs <= 0L) return
        val fadeDurationMs = 2500L.coerceAtMost(durationMs / 2L)
        val fadeStartDelay = (durationMs - fadeDurationMs).coerceAtLeast(0L)
        val deadlineRealtime = SystemClock.elapsedRealtime() + durationMs

        val finishRunnable = Runnable {
            val activePlayer = player ?: return@Runnable
            activePlayer.pause()
            activePlayer.volume = 1f
            fadeRunnable?.let { mainHandler.removeCallbacks(it) }
            fadeRunnable = null
            sleepRunnable = null
        }
        sleepRunnable = finishRunnable
        mainHandler.postDelayed(finishRunnable, durationMs)

        if (fadeDurationMs > 200L) {
            val stepRunnable = object : Runnable {
                override fun run() {
                    val activePlayer = player ?: return
                    if (sleepRunnable == null) return
                    val remaining = deadlineRealtime - SystemClock.elapsedRealtime()
                    if (remaining <= 0L) return
                    val vol = (remaining.toFloat() / fadeDurationMs.toFloat()).coerceIn(0f, 1f)
                    activePlayer.volume = vol
                    mainHandler.postDelayed(this, 120L)
                }
            }
            fadeRunnable = stepRunnable
            mainHandler.postDelayed(stepRunnable, fadeStartDelay)
        }
    }

    private fun cancelServiceSleepTimer() {
        sleepRunnable?.let { mainHandler.removeCallbacks(it) }
        sleepRunnable = null
        fadeRunnable?.let { mainHandler.removeCallbacks(it) }
        fadeRunnable = null
        pauseAfterCurrentTrack = false
        player?.pauseAtEndOfMediaItems = false
        player?.volume = 1f
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaSession
    }

    override fun onDestroy() {
        cancelServiceSleepTimer()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        cancelServiceSleepTimer()
        player?.pause()
        player?.stop()
        player?.release()
        stopSelf()
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    private inner class Callback : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val connectionResult = super.onConnect(session, controller)
            val availableSessionCommands = connectionResult.availableSessionCommands.buildUpon()
                .add(SessionCommand(ACTION_START_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(ACTION_CANCEL_SLEEP_TIMER, Bundle.EMPTY))
                .build()
            val availablePlayerCommands = connectionResult.availablePlayerCommands.buildUpon()
                .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_BACK)
                .add(Player.COMMAND_SEEK_FORWARD)
                .add(Player.COMMAND_SET_REPEAT_MODE)
                .add(Player.COMMAND_SET_SHUFFLE_MODE)
                .build()
            return MediaSession.ConnectionResult.accept(availableSessionCommands, availablePlayerCommands)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_START_SLEEP_TIMER -> {
                    val durationMs = args.getLong(EXTRA_DURATION_MS, 0L)
                    val endOfTrack = args.getBoolean(EXTRA_END_OF_TRACK, false)
                    scheduleServiceSleepTimer(durationMs, endOfTrack)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                ACTION_CANCEL_SLEEP_TIMER -> {
                    cancelServiceSleepTimer()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }
}
