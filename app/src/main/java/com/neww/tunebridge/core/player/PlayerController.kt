package com.neww.tunebridge.core.player

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.neww.tunebridge.core.db.LocalLibraryRepository
import com.neww.tunebridge.core.db.SettingsRepository
import com.neww.tunebridge.core.models.TrackModel
import com.neww.tunebridge.core.services.DownloadRepository
import com.neww.tunebridge.core.services.YouTubeScraper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PlayerController(
    private val context: Context,
    private val youtubeScraper: YouTubeScraper,
    private val libraryRepository: LocalLibraryRepository,
    private val downloadRepository: DownloadRepository,
    private val settingsRepository: SettingsRepository
) {
    private var mediaControllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main)
    private var progressJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentTrack = MutableStateFlow<TrackModel?>(null)
    val currentTrack: StateFlow<TrackModel?> = _currentTrack.asStateFlow()

    private var _currentQueue = emptyList<TrackModel>()
    private var _currentIndex = -1
    private val _currentQueueFlow = MutableStateFlow<List<TrackModel>>(emptyList())
    val currentQueue: StateFlow<List<TrackModel>> = _currentQueueFlow.asStateFlow()
    private val _currentIndexFlow = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndexFlow.asStateFlow()
    private var failedAttempts = 0

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _shuffleModeEnabled = MutableStateFlow(false)
    val shuffleModeEnabled: StateFlow<Boolean> = _shuffleModeEnabled.asStateFlow()

    private val _isLiked = MutableStateFlow(false)
    val isLiked: StateFlow<Boolean> = _isLiked.asStateFlow()

    private val _openPlayerEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openPlayerEvent: SharedFlow<Unit> = _openPlayerEvent.asSharedFlow()

    private val _sleepTimerRemaining = MutableStateFlow<Long?>(null)
    val sleepTimerRemaining: StateFlow<Long?> = _sleepTimerRemaining.asStateFlow()

    private val _sleepTimerEndOfTrack = MutableStateFlow(false)
    val sleepTimerEndOfTrack: StateFlow<Boolean> = _sleepTimerEndOfTrack.asStateFlow()

    private var sleepTimerJob: Job? = null
    private var sleepDeadlineElapsedMs: Long = 0L

    @Volatile private var cachedFadeInSecs: Int = 0
    @Volatile private var cachedFadeOutSecs: Int = 0
    @Volatile private var lastSeekAtMs: Long = 0L

    init {
        coroutineScope.launch(Dispatchers.IO) {
            settingsRepository.fadeInFlow.collect { cachedFadeInSecs = it }
        }
        coroutineScope.launch(Dispatchers.IO) {
            settingsRepository.fadeOutFlow.collect { cachedFadeOutSecs = it }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    "com.neww.tunebridge.ACTION_SKIP_NEXT" -> skipToNext()
                    "com.neww.tunebridge.ACTION_SKIP_PREVIOUS" -> skipToPrevious()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction("com.neww.tunebridge.ACTION_SKIP_NEXT")
            addAction("com.neww.tunebridge.ACTION_SKIP_PREVIOUS")
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }

        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        mediaControllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        mediaControllerFuture?.addListener({
            mediaController = mediaControllerFuture?.get()

            mediaController?.let { controller ->
                if (_repeatMode.value != Player.REPEAT_MODE_OFF) {
                    controller.repeatMode = _repeatMode.value
                } else {
                    _repeatMode.value = controller.repeatMode
                }
                _shuffleModeEnabled.value = controller.shuffleModeEnabled
            }

            mediaController?.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                    if (isPlaying) {
                        startProgressPolling()
                    } else {
                        stopProgressPolling()
                        if (_sleepTimerRemaining.value == null) {
                            mediaController?.volume = 1f
                        }
                    }
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady && _sleepTimerEndOfTrack.value &&
                        reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
                    ) {
                        _sleepTimerEndOfTrack.value = false
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        failedAttempts = 0
                        _duration.value = mediaController?.duration?.coerceAtLeast(0L) ?: 0L
                    } else if (playbackState == Player.STATE_ENDED &&
                        _repeatMode.value == Player.REPEAT_MODE_OFF &&
                        !_sleepTimerEndOfTrack.value
                    ) {
                        appendAndPlayRecommendation()
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val trackId = mediaItem?.mediaId
                    val track = _currentQueue.find { it.id == trackId }
                    if (track != null) {
                        _currentTrack.value = track
                        _currentIndex = _currentQueue.indexOf(track)
                        _currentIndexFlow.value = _currentIndex
                        _currentPosition.value = 0L
                        _duration.value = track.durationMs.coerceAtLeast(0L)
                        checkIfLiked(track.id)

                        coroutineScope.launch {
                            libraryRepository.saveToHistory(track)
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    failedAttempts++
                    if (failedAttempts < 3) {
                        if (mediaController?.hasNextMediaItem() == true) {
                            mediaController?.seekToNextMediaItem()
                            mediaController?.prepare()
                            mediaController?.play()
                        }
                    } else {
                        _isPlaying.value = false
                        failedAttempts = 0
                        mediaController?.pause()
                    }
                }

                override fun onRepeatModeChanged(repeatMode: Int) {
                    _repeatMode.value = repeatMode
                }

                override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                    _shuffleModeEnabled.value = shuffleModeEnabled
                }
            })
        }, MoreExecutors.directExecutor())
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = coroutineScope.launch {
            while (true) {
                mediaController?.let { player ->
                    if (player.isPlaying) {
                        val pos = player.currentPosition
                        val dur = player.duration
                        if (System.currentTimeMillis() - lastSeekAtMs > 400L) {
                            _currentPosition.value = pos.coerceAtLeast(0L)
                        }
                        if (dur > 0) {
                            _duration.value = dur

                            val sleepRemaining = _sleepTimerRemaining.value
                            val inSleepFade = sleepRemaining != null && sleepRemaining <= 2500L
                            if (!inSleepFade) {
                                val fadeInSecs = cachedFadeInSecs
                                val fadeOutSecs = cachedFadeOutSecs

                                var targetVol = 1.0f
                                if (fadeInSecs > 0 && pos < fadeInSecs * 1000) {
                                    targetVol = pos.toFloat() / (fadeInSecs * 1000)
                                } else if (fadeOutSecs > 0 && dur - pos < fadeOutSecs * 1000) {
                                    targetVol = (dur - pos).toFloat() / (fadeOutSecs * 1000)
                                }

                                targetVol = targetVol.coerceIn(0f, 1f)
                                if (kotlin.math.abs(player.volume - targetVol) > 0.02f) {
                                    player.volume = targetVol
                                }
                            }
                        }
                    }
                }
                delay(200)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
    }

    private fun trackToMediaItem(track: TrackModel): MediaItem {
        val downloadedPath = downloadRepository.getDownloadedFilePath(track.id)
        val uri = if (downloadedPath != null) {
            downloadedPath
        } else {
            val encodedTitle = Uri.encode(track.title)
            val encodedArtist = Uri.encode(track.artist)
            val videoIdParam = track.youtubeVideoId?.let { "&videoId=${Uri.encode(it)}" } ?: ""
            "tunebridge://stream?id=${track.id}&title=$encodedTitle&artist=$encodedArtist$videoIdParam"
        }

        return MediaItem.Builder()
            .setUri(uri)
            .setMediaId(track.id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setArtworkUri(Uri.parse(track.albumArtUrl ?: ""))
                    .build()
            )
            .build()
    }

    fun openPlayer() {
        _openPlayerEvent.tryEmit(Unit)
    }

    fun playQueue(queue: List<TrackModel>, startIndex: Int = 0) {
        if (queue.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, queue.lastIndex)
        _currentQueue = queue
        _currentIndex = safeIndex
        _currentQueueFlow.value = queue
        _currentIndexFlow.value = safeIndex

        val mediaItems = queue.map { trackToMediaItem(it) }
        mediaController?.let { controller ->
            controller.repeatMode = _repeatMode.value
            controller.setMediaItems(mediaItems, safeIndex, 0L)
            controller.prepare()
            controller.play()
        }
        _openPlayerEvent.tryEmit(Unit)
    }

    fun playTrack(track: TrackModel) {
        playQueue(listOf(track), 0)
    }

    private fun appendAndPlayRecommendation() {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val likedSongs = libraryRepository.getLikedSongs().first()
                val history = libraryRepository.getRecentTracks().first()
                val combined = (likedSongs + history).distinctBy { it.id }.filter { it.id != _currentTrack.value?.id }

                if (combined.isNotEmpty()) {
                    val recommended = combined.random()
                    launch(Dispatchers.Main) {
                        if (_repeatMode.value != Player.REPEAT_MODE_OFF) return@launch
                        val nextIdx = _currentQueue.size
                        _currentQueue = _currentQueue + recommended
                        _currentQueueFlow.value = _currentQueue
                        mediaController?.addMediaItem(trackToMediaItem(recommended))
                        mediaController?.seekTo(nextIdx, 0L)
                        mediaController?.prepare()
                        mediaController?.play()
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun togglePlayPause() {
        if (mediaController?.isPlaying == true) {
            mediaController?.pause()
        } else {
            mediaController?.volume = 1f
            mediaController?.play()
        }
    }

    fun seekTo(positionMs: Long) {
        lastSeekAtMs = System.currentTimeMillis()
        mediaController?.seekTo(positionMs)
        _currentPosition.value = positionMs
    }

    fun skipToNext() {
        if (mediaController?.hasNextMediaItem() == true) {
            mediaController?.seekToNextMediaItem()
        } else {
            seekTo(0)
        }
    }

    fun skipToPrevious() {
        if (mediaController?.hasPreviousMediaItem() == true) {
            mediaController?.seekToPreviousMediaItem()
        } else {
            seekTo(0)
        }
    }

    fun skipToIndex(index: Int) {
        if (index in _currentQueue.indices) {
            mediaController?.seekTo(index, 0L)
            mediaController?.play()
        }
    }

    fun toggleRepeatMode(): Int {
        val nextMode = when (_repeatMode.value) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> if (_currentQueue.size > 1) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_OFF
        }
        _repeatMode.value = nextMode
        mediaController?.repeatMode = nextMode
        return nextMode
    }

    fun toggleShuffleMode() {
        val enabled = !_shuffleModeEnabled.value
        _shuffleModeEnabled.value = enabled
        mediaController?.shuffleModeEnabled = enabled
    }

    private fun checkIfLiked(trackId: String) {
        coroutineScope.launch(Dispatchers.IO) {
            val songs = libraryRepository.getLikedSongs().first()
            _isLiked.value = songs.any { it.id == trackId }
        }
    }

    fun toggleLike() {
        val track = _currentTrack.value ?: return

        val wasLiked = _isLiked.value
        _isLiked.value = !wasLiked

        coroutineScope.launch(Dispatchers.IO) {
            try {
                if (wasLiked) {
                    libraryRepository.removeLikedSong(track.id)
                } else {
                    libraryRepository.saveLikedSong(track)
                }
            } catch (_: Exception) {
                _isLiked.value = wasLiked
            }
        }
    }

    fun startSleepTimer(minutes: Long) {
        val durationMs = (minutes * 60_000L).coerceAtLeast(1_000L)
        sleepTimerJob?.cancel()
        _sleepTimerEndOfTrack.value = false

        val args = Bundle().apply {
            putLong(PlaybackService.EXTRA_DURATION_MS, durationMs)
            putBoolean(PlaybackService.EXTRA_END_OF_TRACK, false)
        }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.ACTION_START_SLEEP_TIMER, Bundle.EMPTY),
            args
        )

        sleepDeadlineElapsedMs = SystemClock.elapsedRealtime() + durationMs
        sleepTimerJob = coroutineScope.launch {
            while (true) {
                val remaining = sleepDeadlineElapsedMs - SystemClock.elapsedRealtime()
                if (remaining <= 0L) break
                _sleepTimerRemaining.value = remaining
                delay(500L)
            }
            _sleepTimerRemaining.value = null
            mediaController?.pause()
            mediaController?.volume = 1f
        }
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        _sleepTimerRemaining.value = null
        _sleepTimerEndOfTrack.value = true

        val args = Bundle().apply {
            putBoolean(PlaybackService.EXTRA_END_OF_TRACK, true)
        }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.ACTION_START_SLEEP_TIMER, Bundle.EMPTY),
            args
        )
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerRemaining.value = null
        _sleepTimerEndOfTrack.value = false
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.ACTION_CANCEL_SLEEP_TIMER, Bundle.EMPTY),
            Bundle.EMPTY
        )
        mediaController?.volume = 1f
    }

    fun release() {
        stopProgressPolling()
        cancelSleepTimer()
        mediaControllerFuture?.let { MediaController.releaseFuture(it) }
    }
}
