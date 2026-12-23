@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.cheseri.saltplayer.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.cheseri.saltplayer.data.AppSettings
import com.cheseri.saltplayer.data.SettingsStore
import com.cheseri.saltplayer.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

data class PlaybackUiState(
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val current: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerEndOfTrack: Boolean = false
)

class PlayerConnection(
    context: Context,
    private val settingsStore: SettingsStore
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var fadeJob: Job? = null
    private var sleepTimerEndAt: Long? = null
    private var endOfTrackPending = false
    private var pendingAction: (() -> Unit)? = null
    private var lastPersistAt = 0L

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    val isConnected: Boolean get() = controller != null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncState()
            persistIfNeeded()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (endOfTrackPending) {
                endOfTrackPending = false
                endSleepTimer()
                controller?.let { c ->
                    c.volume = 1f
                    c.pause()
                }
            }
            syncState()
            persistNow()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && endOfTrackPending) {
                endOfTrackPending = false
                endSleepTimer()
            }
            syncState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncState()
            persistNow()
        }
    }

    init {
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener({
            if (future.isCancelled) return@addListener
            val c = runCatching { future.get() }.getOrNull()
            if (c == null) {
                _state.update { it.copy(connected = false) }
                return@addListener
            }
            controller = c
            c.addListener(listener)
            syncState()
            startProgressLoop()
            val action = pendingAction
            pendingAction = null
            action?.invoke()
        }, ContextCompat.getMainExecutor(appContext))
    }

    private fun startProgressLoop() {
        scope.launch {
            while (isActive) {
                val c = controller
                if (c != null) {
                    val sleepEnd = sleepTimerEndAt
                    if (sleepEnd != null) {
                        val remaining = sleepEnd - SystemClock.elapsedRealtime()
                        if (remaining <= 0L) {
                            sleepTimerEndAt = null
                            endSleepTimer()
                            fadePause(c)
                        } else {
                            _state.update { it.copy(sleepTimerRemainingMs = remaining) }
                        }
                    }
                    if (c.isPlaying) {
                        val duration = resolveDuration(c)
                        _state.update { state ->
                            state.copy(
                                positionMs = c.currentPosition.coerceAtLeast(0L),
                                durationMs = duration
                            )
                        }
                        if (SystemClock.elapsedRealtime() - lastPersistAt > 5000L) {
                            persistNow()
                        }
                    }
                }
                delay(200L)
            }
        }
    }

    private fun resolveDuration(c: MediaController): Long {
        val d = c.duration
        if (d != C.TIME_UNSET && d > 0) return d
        return _state.value.current?.durationMs ?: 0L
    }

    private fun syncState() {
        val c = controller ?: return
        val current = SongMapper.fromMediaItem(c.currentMediaItem)
        val queue = (0 until c.mediaItemCount).mapNotNull { SongMapper.fromMediaItem(c.getMediaItemAt(it)) }
        val duration = if (c.duration != C.TIME_UNSET && c.duration > 0) c.duration else (current?.durationMs ?: 0L)
        val params = c.playbackParameters
        _state.update { state ->
            state.copy(
                connected = true,
                isPlaying = c.isPlaying,
                buffering = c.playbackState == Player.STATE_BUFFERING,
                current = current,
                queue = queue,
                currentIndex = if (queue.isEmpty()) -1 else c.currentMediaItemIndex.coerceIn(0, queue.lastIndex),
                positionMs = c.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffle = c.shuffleModeEnabled,
                repeatMode = c.repeatMode,
                speed = params.speed,
                pitch = params.pitch,
                sleepTimerEndOfTrack = endOfTrackPending
            )
        }
    }

    private fun withController(action: (MediaController) -> Unit) {
        val c = controller
        if (c == null) {
            pendingAction = { controller?.let(action) }
        } else {
            action(c)
        }
    }

    private fun persistNow() {
        lastPersistAt = SystemClock.elapsedRealtime()
        val c = controller ?: return
        val songs = (0 until c.mediaItemCount).mapNotNull { SongMapper.fromMediaItem(c.getMediaItemAt(it)) }
        if (songs.isEmpty()) return
        PlaybackQueueStore.save(
            appContext,
            PersistedQueue(
                songs = songs,
                index = c.currentMediaItemIndex.coerceIn(0, songs.lastIndex),
                positionMs = c.currentPosition.coerceAtLeast(0L)
            )
        )
    }

    private fun persistIfNeeded() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        val changed = _state.value.let { s ->
            s.queue.size != c.mediaItemCount || s.currentIndex != c.currentMediaItemIndex
        }
        if (changed) persistNow()
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        val index = startIndex.coerceIn(0, songs.lastIndex)
        val items = songs.map { SongMapper.toMediaItem(it) }
        withController { c ->
            c.stop()
            c.setMediaItems(items, index, 0L)
            c.prepare()
            fadePlay(c)
        }
        _state.update { it.copy(queue = songs, currentIndex = index, current = songs[index]) }
        PlaybackQueueStore.save(appContext, PersistedQueue(songs, index, 0L))
    }

    fun playNext(song: Song) {
        withController { c ->
            val insertAt = if (c.mediaItemCount == 0) 0 else (c.currentMediaItemIndex + 1).coerceIn(0, c.mediaItemCount)
            c.addMediaItem(insertAt, SongMapper.toMediaItem(song))
            syncState()
        }
    }

    fun addToQueue(song: Song) {
        withController { c ->
            c.addMediaItem(SongMapper.toMediaItem(song))
            if (c.mediaItemCount == 1) {
                c.prepare()
            }
            syncState()
        }
    }

    fun removeFromQueue(index: Int) {
        withController { c ->
            if (index in 0 until c.mediaItemCount) {
                c.removeMediaItem(index)
                if (c.mediaItemCount == 0) {
                    c.clearMediaItems()
                    c.stop()
                }
                syncState()
            }
        }
    }

    fun jumpToQueueItem(index: Int) {
        withController { c ->
            if (index in 0 until c.mediaItemCount) {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.seekTo(index, 0L)
                fadePlay(c)
            }
        }
    }

    fun togglePlayPause() {
        withController { c ->
            when {
                c.playbackState == Player.STATE_IDLE -> {
                    c.prepare()
                    fadePlay(c)
                }
                c.playbackState == Player.STATE_ENDED -> {
                    c.seekTo(0L)
                    fadePlay(c)
                }
                c.isPlaying -> fadePause(c)
                else -> fadePlay(c)
            }
        }
    }

    fun play() {
        withController { c ->
            if (c.playbackState == Player.STATE_IDLE || c.playbackState == Player.STATE_ENDED) {
                if (c.playbackState == Player.STATE_ENDED) c.seekTo(0L)
                c.prepare()
            }
            fadePlay(c)
        }
    }

    fun pause() {
        withController { c -> fadePause(c) }
    }

    private fun fadePlay(c: MediaController) {
        fadeJob?.cancel()
        val fade = settingsStore.current.fadeInOut
        if (!fade) {
            c.volume = 1f
            c.play()
            return
        }
        c.volume = 0f
        c.play()
        fadeJob = scope.launch {
            val steps = 14
            for (i in 1..steps) {
                c.volume = i / steps.toFloat()
                delay(50L)
            }
            c.volume = 1f
        }
    }

    private fun fadePause(c: MediaController) {
        fadeJob?.cancel()
        val fade = settingsStore.current.fadeInOut
        if (!fade || !c.isPlaying) {
            c.volume = 1f
            c.pause()
            return
        }
        fadeJob = scope.launch {
            val steps = 14
            for (i in steps - 1 downTo 0) {
                c.volume = i / steps.toFloat()
                delay(40L)
            }
            c.pause()
            c.volume = 1f
        }
    }

    fun next() {
        withController { c ->
            if (c.hasNextMediaItem()) {
                c.seekToNextMediaItem()
            } else if (c.mediaItemCount > 0) {
                c.seekTo(0, 0L)
            }
            fadePlay(c)
        }
    }

    fun previous() {
        withController { c ->
            if (c.currentPosition > 3000L) {
                c.seekTo(0L)
            } else if (c.hasPreviousMediaItem()) {
                c.seekToPreviousMediaItem()
            } else {
                c.seekTo(0L)
            }
            fadePlay(c)
        }
    }

    fun seekTo(positionMs: Long) {
        withController { c ->
            val duration = resolveDuration(c)
            val target = if (duration > 0) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
            c.seekTo(target)
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun setShuffle(enabled: Boolean) {
        withController { c -> c.shuffleModeEnabled = enabled }
    }

    fun cycleRepeatMode() {
        withController { c ->
            val next = when (c.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            c.repeatMode = next
        }
    }

    fun setSpeed(speed: Float) {
        val s = speed.coerceIn(0.5f, 2.0f)
        withController { c ->
            val p = c.playbackParameters
            c.playbackParameters = PlaybackParameters(s, p.pitch)
        }
    }

    fun setPitch(pitch: Float) {
        val p = pitch.coerceIn(0.5f, 2.0f)
        withController { c ->
            val params = c.playbackParameters
            c.playbackParameters = PlaybackParameters(params.speed, p)
        }
    }

    fun resetSpeedAndPitch() {
        withController { c -> c.playbackParameters = PlaybackParameters(1f, 1f) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        endOfTrackPending = false
        sleepTimerEndAt = SystemClock.elapsedRealtime() + minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L, sleepTimerEndOfTrack = false) }
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerEndAt = null
        endOfTrackPending = true
        _state.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = true) }
    }

    fun cancelSleepTimer() {
        sleepTimerEndAt = null
        endOfTrackPending = false
        _state.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false) }
    }

    private fun endSleepTimer() {
        sleepTimerEndAt = null
        endOfTrackPending = false
        _state.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false) }
    }
}
