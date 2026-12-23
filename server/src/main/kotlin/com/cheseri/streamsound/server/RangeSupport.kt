package com.cheseri.streamsound.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondOutputStream
import java.io.File
import java.io.RandomAccessFile

sealed interface RangeResult {
    data object Full : RangeResult
    data object Unsatisfiable : RangeResult
    data class Partial(val start: Long, val endInclusive: Long) : RangeResult
}

fun parseRange(header: String?, size: Long): RangeResult {
    if (header == null) return RangeResult.Full
    val trimmed = header.trim()
    if (!trimmed.startsWith("bytes=")) return RangeResult.Full
    val spec = trimmed.removePrefix("bytes=").substringBefore(',').trim()
    val dashIndex = spec.indexOf('-')
    if (dashIndex < 0) return RangeResult.Full
    val startStr = spec.substring(0, dashIndex).trim()
    val endStr = spec.substring(dashIndex + 1).trim()
    if (size <= 0) return RangeResult.Unsatisfiable
    if (startStr.isEmpty()) {
        val suffixLength = endStr.toLongOrNull() ?: return RangeResult.Unsatisfiable
        if (suffixLength <= 0) return RangeResult.Unsatisfiable
        val start = (size - suffixLength).coerceAtLeast(0)
        return RangeResult.Partial(start, size - 1)
    }
    val start = startStr.toLongOrNull() ?: return RangeResult.Unsatisfiable
    if (start < 0 || start >= size) return RangeResult.Unsatisfiable
    val requestedEnd = if (endStr.isEmpty()) size - 1 else endStr.toLongOrNull() ?: return RangeResult.Unsatisfiable
    val end = requestedEnd.coerceAtMost(size - 1)
    if (end < start) return RangeResult.Unsatisfiable
    return RangeResult.Partial(start, end)
}

fun contentTypeForFormat(format: String): String = when (format.lowercase()) {
    "mp3" -> "audio/mpeg"
    "flac" -> "audio/flac"
    "m4a", "mp4" -> "audio/mp4"
    "aac" -> "audio/aac"
    "ogg" -> "audio/ogg"
    "opus" -> "audio/opus"
    "wav" -> "audio/wav"
    "wma" -> "audio/x-ms-wma"
    "ape" -> "audio/ape"
    "aiff", "aif" -> "audio/aiff"
    else -> "application/octet-stream"
}

fun imageContentType(file: File): String = when (file.extension.lowercase()) {
    "png" -> "image/png"
    "webp" -> "image/webp"
    "jpg", "jpeg" -> "image/jpeg"
    else -> "application/octet-stream"
}

suspend fun ApplicationCall.serveFileWithRange(file: File, contentType: String) {
    if (!file.isFile) {
        respond(HttpStatusCode.NotFound)
        return
    }
    val size = file.length()
    val rangeHeader = request.headers[HttpHeaders.Range]
    when (val result = parseRange(rangeHeader, size)) {
        RangeResult.Full -> {
            response.header(HttpHeaders.AcceptRanges, "bytes")
            respondFile(file)
        }

        RangeResult.Unsatisfiable -> {
            response.header(HttpHeaders.ContentRange, "bytes */$size")
            respond(HttpStatusCode.RequestedRangeNotSatisfiable)
        }

        is RangeResult.Partial -> {
            val length = result.endInclusive - result.start + 1
            response.header(HttpHeaders.AcceptRanges, "bytes")
            response.header(HttpHeaders.ContentRange, "bytes ${result.start}-${result.endInclusive}/$size")
            response.header(HttpHeaders.ContentLength, length.toString())
            respondOutputStream(contentType = io.ktor.http.ContentType.parse(contentType), status = HttpStatusCode.PartialContent) {
                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(result.start)
                    val buffer = ByteArray(64 * 1024)
                    var remaining = length
                    while (remaining > 0) {
                        val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = raf.read(buffer, 0, toRead)
                        if (read <= 0) break
                        write(buffer, 0, read)
                        remaining -= read
                    }
                }
            }
        }
    }
}
