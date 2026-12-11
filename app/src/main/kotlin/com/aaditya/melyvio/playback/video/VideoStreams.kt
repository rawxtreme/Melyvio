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
import com.aaditya.melyvio.innertube.models.SongItem
import com.aaditya.melyvio.playback.CachedStreamUrl
import com.aaditya.melyvio.utils.InnerTubeXPlayer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import kotlin.math.abs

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

internal class SongInfo(
    val title: String,
    val artists: List<String>,
    val durationSeconds: Int,
    val isVideo: Boolean,
)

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
    private val songInfo: suspend (String) -> SongInfo?,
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

            val song = songInfo(mediaId)
            var counterpart: VideoCounterpart? = null
            var targetId: String? = mediaId.takeIf { song?.isVideo == true }

            if (targetId == null) {
                counterpart = YouTube.watchNextJson(mediaId).getOrNull()?.let { findVideoCounterpart(it, mediaId) }
                targetId = counterpart?.videoId
            }
            if (targetId == null && song != null) {
                targetId = searchMusicVideo(song, mediaId)
            }
            val videoId = targetId ?: throw VideoUnavailableException("no music video found")

            val data =
                InnerTubeXPlayer
                    .videoStreamForPlayback(videoId, audioQuality(), connectivityManager)
                    .getOrElse { error ->
                        val reason = error.message?.lineSequence()?.firstOrNull()?.take(90).orEmpty()
                        throw VideoUnavailableException("stream: $reason", error)
                    }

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
                videoId = videoId,
                audio = stream(data.audioUrl),
                video = stream(data.videoUrl),
                width = data.width,
                height = data.height,
                toVideo = counterpart?.positionMap,
                toAudio = counterpart?.positionMap?.reversed(),
                expiresAtMs = System.currentTimeMillis() + ttlSeconds * 1000L,
            ).also { info -> synchronized(streams) { streams[mediaId] = info } }
        }

    /** Last resort when YouTube does not link a video to the song: look for it by name. */
    private suspend fun searchMusicVideo(
        song: SongInfo,
        sourceId: String,
    ): String? {
        val query = "${song.title} ${song.artists.firstOrNull().orEmpty()}".trim()
        val items =
            YouTube
                .search(query, YouTube.SearchFilter.FILTER_VIDEO)
                .getOrNull()
                ?.items
                .orEmpty()
                .filterIsInstance<SongItem>()
        val wantedTitle = normalize(song.title)
        val wantedArtists = song.artists.map(::normalize).filter { it.isNotEmpty() }
        if (wantedTitle.isEmpty()) return null

        fun score(item: SongItem): Int {
            if (item.isEpisode || item.id == sourceId) return -1
            val title = normalize(item.title)
            var points =
                when {
                    title.contains(wantedTitle) -> 3
                    title.length >= 4 && wantedTitle.contains(title) -> 2
                    else -> return -1
                }
            val artistMatches =
                wantedArtists.any { artist ->
                    title.contains(artist) ||
                        item.artists.any { normalize(it.name).let { name -> name.contains(artist) || artist.contains(name) } }
                }
            if (artistMatches) points += 2
            val length = item.duration
            if (length != null && song.durationSeconds > 0) {
                val gap = abs(length - song.durationSeconds)
                points += if (gap <= 10) 2 else if (gap <= 30) 1 else -2
            }
            if (item.musicVideoType == "MUSIC_VIDEO_TYPE_OMV") points += 1
            return points
        }

        return items
            .map { it to score(it) }
            .filter { it.second >= MIN_MATCH_SCORE }
            .maxByOrNull { it.second }
            ?.first
            ?.id
    }

    private fun normalize(text: String): String =
        text
            .lowercase()
            .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    private companion object {
        const val MAX_ENTRIES = 40
        const val EXPIRY_MARGIN_SECONDS = 120
        const val MIN_TTL_SECONDS = 30
        const val MIN_MATCH_SCORE = 4
    }
}
