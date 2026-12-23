package com.cheseri.saltplayer

import android.app.Application
import android.content.Context
import android.media.AudioManager
import com.cheseri.saltplayer.data.CoverLoader
import com.cheseri.saltplayer.data.LibraryRepository
import com.cheseri.saltplayer.data.LyricsRepository
import com.cheseri.saltplayer.data.PlaylistRepository
import com.cheseri.saltplayer.data.RemoteServerStore
import com.cheseri.saltplayer.data.SettingsStore
import com.cheseri.saltplayer.playback.EqualizerController
import com.cheseri.saltplayer.playback.PlayerConnection
import com.cheseri.saltplayer.remote.RemoteRepository
import com.cheseri.saltplayer.remote.StreamSoundClient

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val settingsStore = SettingsStore(appContext)
    val remoteStore = RemoteServerStore(appContext)
    val streamSoundClient = StreamSoundClient()
    val remoteRepository = RemoteRepository(appContext, streamSoundClient, remoteStore)
    val libraryRepository = LibraryRepository(appContext, settingsStore)
    val playlistRepository = PlaylistRepository(appContext)
    val lyricsRepository = LyricsRepository(appContext, streamSoundClient, remoteStore)
    val coverLoader = CoverLoader(appContext, settingsStore, streamSoundClient, remoteStore)

    val audioSessionId: Int = (appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
        .generateAudioSessionId()

    val equalizerController: EqualizerController by lazy { EqualizerController(appContext, audioSessionId) }
    val playerConnection: PlayerConnection by lazy { PlayerConnection(appContext, settingsStore) }

    suspend fun clearCache() {
        coverLoader.clearMemory()
        coverLoader.clearDisk()
        lyricsRepository.clearRemoteCache()
    }
}

class SaltPlayerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
