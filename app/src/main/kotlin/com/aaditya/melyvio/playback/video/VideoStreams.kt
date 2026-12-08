/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.playback.video

import android.net.ConnectivityManager
import androidx.media3.common.MediaItem
import com.aaditya.melyvio.constants.AudioQuality
import com.aaditya.melyvio.extensions.metadata
import com.aaditya.melyvio.innertube.YouTube
import com.aaditya.melyvio.playback.CachedStreamUrl
import com.aaditya.melyvio.utils.InnerTubeXPlayer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/** Media items that play with video use these uri schemes. Normal items use the plain song id. */
internal const val VIDEO_AUDIO_SCHEME = "mvaudio"
internal const val VIDEO_SCHEME = "mvvideo"

internal fun MediaItem.isVideoSource(): Boolean = localConfiguration?.uri?.scheme == VIDEO_AUDIO_SCHEME

/** Only online songs can switch to video. Local files and podcast episodes cannot. */
internal fun MediaItem.canPlayVideo(): Boolean {
    val scheme = localConfiguration?.uri?.scheme
    return mediaId.isNotEmpty() && (scheme == null || scheme == VIDEO_AUDIO_SCHEME) && metadata?.isEpisode != true
}

internal class VideoUnavailableException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

internal class VideoStreamInfo(
    val videoId: String,
    val audio: CachedStreamUrl,
    val video: CachedStreamUrl,
    val width: Int?,
    val height: Int?,
    val toVideo: PositionMap?,
    val toAudio: PositionMap?,
    val expiresAtMs: Long,
)

/**
 * Finds the video that belongs to a song and the stream addresses to play it.
 * Audio and video come from the same YouTube video, so they always stay in sync.
 */
internal class VideoStreamResolver(
    private val connectivityManager: ConnectivityManager,
    private val audioQuality: () -> AudioQuality,
    private val isVideoSong: suspend (String) -> Boolean,
) {
    private val lock = Mutex()
    private val streams =
        object : LinkedHashMap<String, VideoStreamInfo>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, VideoStreamInfo>) = size > MAX_ENTRIES
        }
    private val unavailable = HashSet<String>()

    fun peek(mediaId: String): VideoStreamInfo? =
        synchronized(streams) {
            streams[mediaId]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }
        }

    fun isUnavailable(mediaId: String): Boolean = synchronized(unavailable) { mediaId in unavailable }

    fun markUnavailable(mediaId: String) {
        synchronized(unavailable) { unavailable += mediaId }
        synchronized(streams) { streams.remove(mediaId) }
    }

    fun clearUnavailable(mediaId: String) {
        synchronized(unavailable) { unavailable -= mediaId }
    }

    suspend fun resolve(mediaId: String): VideoStreamInfo =
        lock.withLock {
            peek(mediaId)?.let { return@withLock it }

            val ownVideo = isVideoSong(mediaId)
            var counterpart: VideoCounterpart? = null
            if (!ownVideo) {
                val next =
                    YouTube.watchNextJson(mediaId).getOrElse {
                        throw VideoUnavailableException("Could not look up the video for $mediaId", it)
                    }
                counterpart = findVideoCounterpart(next, mediaId)
            }
            val targetId =
                when {
                    ownVideo -> mediaId
                    counterpart != null -> counterpart.videoId
                    else -> {
                        markUnavailable(mediaId)
                        throw VideoUnavailableException("No music video found for $mediaId")
                    }
                }

            val data =
                InnerTubeXPlayer
                    .videoStreamForPlayback(targetId, audioQuality(), connectivityManager)
                    .getOrElse { throw VideoUnavailableException("No video stream for $targetId", it) }

            val ttlSeconds = (data.streamExpiresInSeconds - EXPIRY_MARGIN_SECONDS).coerceAtLeast(MIN_TTL_SECONDS)
            fun stream(url: String) =
                CachedStreamUrl(
                    url = url,
                    requestHeaders = data.streamHeaders,
                    clientName = data.streamClient,
                    requireBoundedRange = data.requireBoundedRange,
                    rangeChunkSizeBytes = data.rangeChunkSizeBytes,
                    useRangeChunks = data.useRangeChunks,
                )

            VideoStreamInfo(
                videoId = targetId,
                audio = stream(data.audioUrl),
                video = stream(data.videoUrl),
                width = data.width,
                height = data.height,
                toVideo = counterpart?.positionMap,
                toAudio = counterpart?.positionMap?.reversed(),
                expiresAtMs = System.currentTimeMillis() + ttlSeconds * 1000L,
            ).also { info -> synchronized(streams) { streams[mediaId] = info } }
        }

    private companion object {
        const val MAX_ENTRIES = 40
        const val EXPIRY_MARGIN_SECONDS = 120
        const val MIN_TTL_SECONDS = 30
    }
}
