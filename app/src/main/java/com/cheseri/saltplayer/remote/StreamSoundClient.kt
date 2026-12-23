package com.cheseri.saltplayer.remote

import com.cheseri.streamsound.model.LibrarySnapshot
import com.cheseri.streamsound.model.ServerInfo
import com.cheseri.streamsound.model.StreamSoundPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class StreamSoundClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun request(url: String, token: String, method: String = "GET"): Request {
        val builder = Request.Builder().url(url)
        if (token.isNotBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        if (method == "POST") {
            builder.post(okhttp3.RequestBody.create(null, ByteArray(0)))
        }
        return builder.build()
    }

    private fun normalizeBase(baseUrl: String): String = baseUrl.trim().trimEnd('/')

    private suspend fun executeText(url: String, token: String, method: String = "GET"): String =
        withContext(Dispatchers.IO) {
            http.newCall(request(url, token, method)).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} ${response.message}")
                }
                response.body?.string() ?: ""
            }
        }

    suspend fun health(baseUrl: String, token: String): ServerInfo {
        val text = executeText(normalizeBase(baseUrl) + StreamSoundPaths.HEALTH, token)
        return json.decodeFromString(text)
    }

    suspend fun library(baseUrl: String, token: String): LibrarySnapshot {
        val text = executeText(normalizeBase(baseUrl) + StreamSoundPaths.LIBRARY, token)
        return json.decodeFromString(text)
    }

    suspend fun rescan(baseUrl: String, token: String): LibrarySnapshot {
        val text = executeText(normalizeBase(baseUrl) + StreamSoundPaths.RESCAN, token, method = "POST")
        return json.decodeFromString(text)
    }

    suspend fun fetchLyrics(baseUrl: String, token: String, remoteId: String): String? {
        return try {
            executeText(normalizeBase(baseUrl) + StreamSoundPaths.lyrics(remoteId), token)
        } catch (_: IOException) {
            null
        }
    }

    suspend fun fetchCover(baseUrl: String, token: String, remoteId: String): ByteArray? {
        return withContext(Dispatchers.IO) {
            try {
                http.newCall(request(normalizeBase(baseUrl) + StreamSoundPaths.cover(remoteId), token)).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    response.body?.bytes()
                }
            } catch (_: IOException) {
                null
            }
        }
    }
}
