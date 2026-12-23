package com.cheseri.streamsound.server

import java.io.File

data class ServerConfig(
    val serverName: String = "StreamSound",
    val musicDir: File,
    val cacheDir: File,
    val token: String = "",
    val host: String = "0.0.0.0",
    val port: Int = 8080
) {
    companion object {
        fun fromEnv(): ServerConfig {
            val musicDir = File(
                System.getenv("STREAMSOUND_MUSIC_DIR")
                    ?: System.getProperty("user.home") + File.separator + "Music"
            )
            val cacheDir = File(
                System.getenv("STREAMSOUND_CACHE_DIR")
                    ?: System.getProperty("user.home") + File.separator + ".streamsound" + File.separator + "cache"
            )
            return ServerConfig(
                serverName = System.getenv("STREAMSOUND_NAME") ?: "StreamSound",
                musicDir = musicDir,
                cacheDir = cacheDir,
                token = System.getenv("STREAMSOUND_TOKEN").orEmpty(),
                host = System.getenv("STREAMSOUND_HOST") ?: "0.0.0.0",
                port = System.getenv("STREAMSOUND_PORT")?.toIntOrNull() ?: 8080
            )
        }
    }
}

const val STREAMSOUND_VERSION = "1.0.0"
