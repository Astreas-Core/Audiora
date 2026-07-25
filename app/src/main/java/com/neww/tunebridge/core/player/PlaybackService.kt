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

class PlaybackService : MediaLibraryService() {
    private var mediaSession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null
    private val equalizerRepository: EqualizerRepository by inject()

    override fun onCreate() {
        super.onCreate()
        
        player = ExoPlayer.Builder(this)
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

        val forwardingPlayer = object : ForwardingPlayer(player!!) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun hasNextMediaItem(): Boolean = true
            override fun hasPreviousMediaItem(): Boolean = true

            override fun seekToNext() {
                sendBroadcast(Intent("com.neww.tunebridge.ACTION_SKIP_NEXT").apply { setPackage(packageName) })
            }

            override fun seekToPrevious() {
                sendBroadcast(Intent("com.neww.tunebridge.ACTION_SKIP_PREVIOUS").apply { setPackage(packageName) })
            }
            
            override fun seekToNextMediaItem() {
                sendBroadcast(Intent("com.neww.tunebridge.ACTION_SKIP_NEXT").apply { setPackage(packageName) })
            }
            
            override fun seekToPreviousMediaItem() {
                sendBroadcast(Intent("com.neww.tunebridge.ACTION_SKIP_PREVIOUS").apply { setPackage(packageName) })
            }
        }

        mediaSession = MediaLibrarySession.Builder(this, forwardingPlayer, Callback())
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
