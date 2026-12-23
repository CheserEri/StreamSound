package com.cheseri.streamsound.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServerRoutesTest {
    private fun createWav(file: File, dataBytes: Int = 4096, sampleRate: Int = 8000) {
        val data = ByteArray(dataBytes) { 0 }
        val byteRate = sampleRate * 2
        val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray())
            .putInt(36 + dataBytes)
            .put("WAVE".toByteArray())
            .put("fmt ".toByteArray())
            .putInt(16)
            .putShort(1)
            .putShort(1)
            .putInt(sampleRate)
            .putInt(byteRate)
            .putShort(2)
            .putShort(16)
            .put("data".toByteArray())
            .putInt(dataBytes)
            .array()
        file.parentFile.mkdirs()
        file.writeBytes(header + data)
    }

    private fun setup(token: String = ""): Triple<ServerConfig, LibraryIndex, LibraryScanner> {
        val root = Files.createTempDirectory("streamsound-test").toFile()
        val musicDir = File(root, "music")
        val cacheDir = File(root, "cache")
        createWav(File(musicDir, "alpha.wav"), dataBytes = 2048)
        File(musicDir, "beta.wav").writeBytes(ByteArray(1024))
        val config = ServerConfig(
            serverName = "TestServer",
            musicDir = musicDir,
            cacheDir = cacheDir,
            token = token
        )
        val scanner = LibraryScanner(musicDir, cacheDir)
        val index = LibraryIndex()
        index.replace(scanner.scan())
        return Triple(config, index, scanner)
    }

    @Test
    fun healthReportsTrackCount() = testApplication {
        val (config, index, scanner) = setup()
        application { streamSoundModule(config, index, scanner) }
        val response = client.get("/api/health")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        assertTrue(body.contains("\"trackCount\":2"), body)
        assertTrue(body.contains("TestServer"), body)
    }

    @Test
    fun libraryListsTracks() = testApplication {
        val (config, index, scanner) = setup()
        application { streamSoundModule(config, index, scanner) }
        val response = client.get("/api/library")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        assertTrue(body.contains("alpha"), body)
        assertTrue(body.contains("beta"), body)
    }

    @Test
    fun fullStreamReturnsFile() = testApplication {
        val (config, index, scanner) = setup()
        application { streamSoundModule(config, index, scanner) }
        val track = index.snapshot().tracks.first { it.title == "alpha" }
        val response = client.get("/api/tracks/${track.id}/stream")
        assertEquals(HttpStatusCode.OK, response.status)
        val original = File(config.musicDir, "alpha.wav").readBytes()
        assertContentEquals(original, response.bodyAsBytes())
        assertEquals("bytes", response.headers[HttpHeaders.AcceptRanges])
    }

    @Test
    fun rangeStreamReturnsPartialContent() = testApplication {
        val (config, index, scanner) = setup()
        application { streamSoundModule(config, index, scanner) }
        val track = index.snapshot().tracks.first { it.title == "alpha" }
        val original = File(config.musicDir, "alpha.wav").readBytes()
        val response = client.get("/api/tracks/${track.id}/stream") {
            header(HttpHeaders.Range, "bytes=10-19")
        }
        assertEquals(HttpStatusCode.PartialContent, response.status)
        assertEquals("bytes 10-19/${original.size}", response.headers[HttpHeaders.ContentRange])
        assertContentEquals(original.copyOfRange(10, 20), response.bodyAsBytes())
    }

    @Test
    fun unsatisfiableRangeReturns416() = testApplication {
        val (config, index, scanner) = setup()
        application { streamSoundModule(config, index, scanner) }
        val track = index.snapshot().tracks.first { it.title == "alpha" }
        val response = client.get("/api/tracks/${track.id}/stream") {
            header(HttpHeaders.Range, "bytes=999999-")
        }
        assertEquals(HttpStatusCode.RequestedRangeNotSatisfiable, response.status)
    }

    @Test
    fun tokenIsRequiredWhenConfigured() = testApplication {
        val (config, index, scanner) = setup(token = "secret")
        application { streamSoundModule(config, index, scanner) }
        val unauthorized = client.get("/api/library")
        assertEquals(HttpStatusCode.Unauthorized, unauthorized.status)

        val authorized = client.get("/api/library") {
            header(HttpHeaders.Authorization, "Bearer secret")
        }
        assertEquals(HttpStatusCode.OK, authorized.status)

        val viaQuery = client.get("/api/library?token=secret")
        assertEquals(HttpStatusCode.OK, viaQuery.status)
    }

    @Test
    fun rescanRebuildsIndex() = testApplication {
        val (config, index, scanner) = setup()
        File(config.musicDir, "gamma.wav").writeBytes(ByteArray(512))
        application { streamSoundModule(config, index, scanner) }
        val response = client.post("/api/rescan")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("gamma"))
        assertEquals(3, index.size())
    }

    @Test
    fun missingCoverReturns404() = testApplication {
        val (config, index, scanner) = setup()
        application { streamSoundModule(config, index, scanner) }
        val track = index.snapshot().tracks.first()
        val response = client.get("/api/tracks/${track.id}/cover")
        assertEquals(HttpStatusCode.NotFound, response.status)
    }
}
