@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.cheseri.saltplayer.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.cheseri.saltplayer.MainActivity
import com.cheseri.saltplayer.SaltPlayerApp
import com.moriafly.mediakit.core.WakeLockManager

class PlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var wakeLockManager: WakeLockManager? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as SaltPlayerApp).container
        val httpFactory = StreamSoundDataSourceFactory(this, container.remoteStore)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setMediaSourceFactory(mediaSourceFactory)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.setAudioSessionId(container.audioSessionId)
        player = exo

        val wakeLock = WakeLockManager(this).apply { setEnabled(true) }
        wakeLockManager = wakeLock

        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                wakeLock.setStayAwake(isPlaying)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val song = SongMapper.fromMediaItem(mediaItem) ?: return
                container.playlistRepository.addHistory(song)
                savePlaybackState()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_IDLE) {
                    wakeLock.setStayAwake(false)
                }
            }
        })

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        mediaSession = MediaSession.Builder(this, exo)
            .setSessionActivity(sessionActivity)
            .build()

        restorePlaybackState()
    }

    private fun restorePlaybackState() {
        val exo = player ?: return
        if (exo.mediaItemCount > 0) return
        val persisted = PlaybackQueueStore.load(this)
        if (persisted.songs.isEmpty()) return
        val items = persisted.songs.map { SongMapper.toMediaItem(it) }
        val index = persisted.index.coerceIn(0, items.lastIndex)
        exo.setMediaItems(items, index, persisted.positionMs.coerceAtLeast(0L))
        exo.prepare()
    }

    private fun savePlaybackState() {
        val exo = player ?: return
        val songs = (0 until exo.mediaItemCount).mapNotNull { SongMapper.fromMediaItem(exo.getMediaItemAt(it)) }
        if (songs.isEmpty()) return
        PlaybackQueueStore.save(
            this,
            PersistedQueue(
                songs = songs,
                index = exo.currentMediaItemIndex.coerceIn(0, songs.lastIndex),
                positionMs = exo.currentPosition.coerceAtLeast(0L)
            )
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = mediaSession?.player
        if (current == null || !current.playWhenReady || current.mediaItemCount == 0 ||
            current.playbackState == Player.STATE_ENDED
        ) {
            savePlaybackState()
            stopSelf()
        }
    }

    override fun onDestroy() {
        savePlaybackState()
        wakeLockManager?.setEnabled(false)
        val session = mediaSession
        mediaSession = null
        if (session != null) {
            session.player.release()
            session.release()
        } else {
            player?.release()
        }
        player = null
        super.onDestroy()
    }
}
