package com.cheseri.streamsound.server

import com.cheseri.streamsound.model.ApiError
import com.cheseri.streamsound.model.ServerInfo
import com.cheseri.streamsound.model.StreamSoundPaths
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

fun Application.streamSoundModule(
    config: ServerConfig,
    index: LibraryIndex,
    scanner: LibraryScanner
) {
    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        })
    }
    install(CallLogging)
    install(CORS) {
        anyHost()
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.Range)
        allowHeader(HttpHeaders.ContentType)
        allowHeader("X-StreamSound-Token")
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Options)
    }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiError(cause.message ?: "Internal error")
            )
        }
    }

    routing {
        get(StreamSoundPaths.HEALTH) {
            call.respond(ServerInfo(config.serverName, STREAMSOUND_VERSION, index.size()))
        }
        get("/") {
            call.respondText("StreamSound server ${STREAMSOUND_VERSION} — see /api/health", ContentType.Text.Plain)
        }

        route("/api") {
            get("/library") {
                if (!call.authorized(config)) return@get
                call.respond(index.snapshot(config.serverName))
            }
            post("/rescan") {
                if (!call.authorized(config)) return@post
                val tracks = scanner.scan()
                index.replace(tracks)
                call.respond(index.snapshot(config.serverName))
            }
            get("/tracks/{id}/stream") {
                if (!call.authorized(config)) return@get
                val id = call.parameters["id"].orEmpty()
                val item = index.find(id)
                if (item == null) {
                    call.respond(HttpStatusCode.NotFound, ApiError("Track not found"))
                    return@get
                }
                call.serveFileWithRange(item.file, contentTypeForFormat(item.track.format))
            }
            get("/tracks/{id}/cover") {
                if (!call.authorized(config)) return@get
                val id = call.parameters["id"].orEmpty()
                val item = index.find(id)
                val cover = item?.coverFile
                if (cover == null || !cover.isFile) {
                    call.respond(HttpStatusCode.NotFound, ApiError("Cover not found"))
                    return@get
                }
                call.respondFile(cover)
            }
            get("/tracks/{id}/lyrics") {
                if (!call.authorized(config)) return@get
                val id = call.parameters["id"].orEmpty()
                val item = index.find(id)
                val lyrics = item?.lyricsFile
                if (lyrics == null || !lyrics.isFile) {
                    call.respond(HttpStatusCode.NotFound, ApiError("Lyrics not found"))
                    return@get
                }
                call.respondText(lyrics.readText(), ContentType.Text.Plain, HttpStatusCode.OK)
            }
        }
    }
}

private fun ApplicationCall.isAuthorized(config: ServerConfig): Boolean {
    if (config.token.isBlank()) return true
    val expected = config.token
    val bearer = request.headers[HttpHeaders.Authorization]
        ?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
        ?.substringAfter(' ')
        ?.trim()
    val headerToken = request.headers["X-StreamSound-Token"]
    val queryToken = request.queryParameters["token"]
    return bearer == expected || headerToken == expected || queryToken == expected
}

private suspend fun ApplicationCall.authorized(config: ServerConfig): Boolean {
    if (isAuthorized(config)) return true
    respond(HttpStatusCode.Unauthorized, ApiError("Unauthorized"))
    return false
}
