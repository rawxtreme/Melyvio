/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.playback.video

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream

/**
 * Reads a stream in small ranged requests, one after the other. YouTube video servers slow down or refuse
 * one long request, but they serve many short ranged ones without trouble.
 */
@UnstableApi
internal class ChunkedHttpDataSource(
    private val client: OkHttpClient,
    private val chunkSize: Long = DEFAULT_CHUNK_SIZE,
) : BaseDataSource(true) {
    @UnstableApi
    class Factory(
        private val client: OkHttpClient,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = ChunkedHttpDataSource(client)
    }

    private var dataSpec: DataSpec? = null

    @Volatile
    private var response: Response? = null

    @Volatile
    private var stream: InputStream? = null
    private var position = 0L
    private var endPosition = UNKNOWN
    private var chunkLeft = 0L
    private var chunkProgress = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        this.dataSpec = dataSpec
        position = dataSpec.position
        endPosition = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.position + dataSpec.length else UNKNOWN
        chunkLeft = 0L
        transferInitializing(dataSpec)
        if (!openChunk()) throw IOException("Nothing to read at ${dataSpec.position}")
        opened = true
        transferStarted(dataSpec)
        return if (endPosition != UNKNOWN) endPosition - position else C.LENGTH_UNSET.toLong()
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        if (length == 0) return 0
        while (true) {
            if (endPosition != UNKNOWN && position >= endPosition) return C.RESULT_END_OF_INPUT
            if (chunkLeft <= 0L && !openChunk()) return C.RESULT_END_OF_INPUT
            val wanted = minOf(length.toLong(), chunkLeft).toInt()
            val count = stream?.read(buffer, offset, wanted) ?: -1
            if (count == -1) {
                if (chunkProgress == 0L) return C.RESULT_END_OF_INPUT
                chunkLeft = 0L
                continue
            }
            position += count
            chunkLeft -= count
            chunkProgress += count
            bytesTransferred(count)
            return count
        }
    }

    override fun getUri(): Uri? = dataSpec?.uri

    override fun close() {
        try {
            closeChunk()
        } finally {
            if (opened) {
                opened = false
                transferEnded()
            }
            dataSpec = null
        }
    }

    private fun openChunk(): Boolean {
        closeChunk()
        val spec = dataSpec ?: return false
        if (endPosition != UNKNOWN && position >= endPosition) return false

        var last = position + chunkSize - 1
        if (endPosition != UNKNOWN) last = minOf(last, endPosition - 1)
        val request =
            Request
                .Builder()
                .url(spec.uri.toString())
                .apply { spec.httpRequestHeaders.forEach { (name, value) -> header(name, value) } }
                .header("Range", "bytes=$position-$last")
                .build()

        val result = client.newCall(request).execute()
        response = result
        val body = result.body ?: run {
            closeChunk()
            throw IOException("Video server sent no data")
        }
        when (result.code) {
            206 -> {
                result.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()?.let { total ->
                    endPosition = if (endPosition == UNKNOWN) total else minOf(endPosition, total)
                }
                chunkLeft = body.contentLength().takeIf { it >= 0L } ?: (last - position + 1)
                stream = body.byteStream()
            }
            200 -> {
                // The server ignored the range and sent everything from the start.
                val input = body.byteStream()
                skipFully(input, position)
                val total = body.contentLength()
                if (total >= 0L) {
                    endPosition = if (endPosition == UNKNOWN) total else minOf(endPosition, total)
                    chunkLeft = total - position
                } else {
                    chunkLeft = Long.MAX_VALUE
                }
                stream = input
            }
            416 -> {
                closeChunk()
                return false
            }
            else -> {
                val code = result.code
                closeChunk()
                throw IOException("Video server answered HTTP $code")
            }
        }
        chunkProgress = 0L
        return true
    }

    private fun skipFully(
        input: InputStream,
        count: Long,
    ) {
        var left = count
        while (left > 0L) {
            val skipped = input.skip(left)
            if (skipped <= 0L) {
                if (input.read() == -1) throw IOException("Stream ended while skipping")
                left--
            } else {
                left -= skipped
            }
        }
    }

    private fun closeChunk() {
        runCatching { stream?.close() }
        runCatching { response?.close() }
        stream = null
        response = null
    }

    private companion object {
        const val UNKNOWN = -1L
        const val DEFAULT_CHUNK_SIZE = 1_048_576L
    }
}
