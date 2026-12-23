package com.cheseri.streamsound.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import org.slf4j.LoggerFactory

fun main() {
    val logger = LoggerFactory.getLogger("StreamSound")
    val config = ServerConfig.fromEnv()
    if (!config.musicDir.isDirectory) {
        logger.warn("Music directory {} does not exist or is not a directory", config.musicDir)
    }
    val index = LibraryIndex()
    val scanner = LibraryScanner(config.musicDir, config.cacheDir)
    logger.info("Scanning music library at {} ...", config.musicDir)
    val tracks = scanner.scan()
    index.replace(tracks)
    logger.info("Indexed {} tracks", tracks.size)

    embeddedServer(CIO, port = config.port, host = config.host) {
        streamSoundModule(config, index, scanner)
    }.start(wait = true)
}
