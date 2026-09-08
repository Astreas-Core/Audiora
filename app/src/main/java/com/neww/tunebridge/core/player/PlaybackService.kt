package com.neww.tunebridge.core.player

import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.common.ForwardingPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import org.koin.android.ext.android.inject
import com.neww.tunebridge.core.services.EqualizerRepository
import com.neww.tunebridge.core.services.YouTubeScraper
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import java.io.IOException
import android.net.Uri

class PlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null
    private val equalizerRepository: EqualizerRepository by inject()
    private val youtubeScraper: YouTubeScraper by inject()

    override fun onCreate() {
        super.onCreate()
        
        val resolver = object : ResolvingDataSource.Resolver {
            override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
                val uri = dataSpec.uri
                if (uri.scheme == "tunebridge") {
                    val id = uri.getQueryParameter("id") ?: return dataSpec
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
                true // handle audio focus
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
        })

        mediaSession = MediaLibrarySession.Builder(this, player!!, Callback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaSession
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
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
            val availablePlayerCommands = connectionResult.availablePlayerCommands.buildUpon()
                .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_BACK)
                .add(Player.COMMAND_SEEK_FORWARD)
                .build()
            return MediaSession.ConnectionResult.accept(connectionResult.availableSessionCommands, availablePlayerCommands)
        }
    }
}
