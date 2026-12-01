/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ai

import com.aaditya.melyvio.db.entities.EventLite
import com.aaditya.melyvio.db.entities.Song
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.ln
import kotlin.random.Random

/**
 * Learns from the user's own listening (all on the phone, nothing is sent anywhere) and picks songs
 * they are likely to enjoy right now.
 *
 * What it looks at:
 *  - how often and how recently you played a song (recent plays count more)
 *  - whether you finished it or skipped it
 *  - how much you listen to that artist
 *  - whether you usually play it at this time of day
 *  - whether you liked it
 *  - and it avoids what you just heard
 */
object SmartMixEngine {
    private const val DECAY_DAYS = 21.0
    private const val SKIP_COMPLETION = 0.25

    fun build(
        now: LocalDateTime,
        events: List<EventLite>,
        library: List<Song>,
        limit: Int = 30,
        random: Random = Random.Default,
    ): List<Song> {
        val candidates = library.filter { !it.song.isEpisode }
        if (candidates.isEmpty()) return emptyList()
        val byId = candidates.associateBy { it.song.id }
        val bucketNow = bucketOf(now.hour)

        class Stat {
            var weighted = 0.0
            var bucketWeighted = 0.0
            var plays = 0
            var skips = 0
            var lastPlayed: LocalDateTime? = null
        }

        val stats = HashMap<String, Stat>()
        for (e in events) {
            val song = byId[e.songId] ?: continue
            val stat = stats.getOrPut(e.songId) { Stat() }
            val ageDays = ChronoUnit.MINUTES.between(e.timestamp, now).coerceAtLeast(0) / 1440.0
            val recency = exp(-ageDays / DECAY_DAYS)
            val durationMs = song.song.duration * 1000.0
            val completion = if (durationMs > 0) (e.playTime / durationMs).coerceIn(0.0, 1.0) else 0.7
            val skipped = completion < SKIP_COMPLETION
            stat.plays++
            if (skipped) stat.skips++
            val w = recency * (0.35 + 0.65 * completion)
            stat.weighted += w
            if (bucketOf(e.timestamp.hour) == bucketNow) stat.bucketWeighted += w
            val last = stat.lastPlayed
            if (last == null || e.timestamp.isAfter(last)) stat.lastPlayed = e.timestamp
        }

        // artist affinity
        val artistWeight = HashMap<String, Double>()
        for ((songId, stat) in stats) {
            val song = byId[songId] ?: continue
            song.artists.forEach { artist ->
                artistWeight[artist.id] = (artistWeight[artist.id] ?: 0.0) + stat.weighted
            }
        }
        val maxArtist = artistWeight.values.maxOrNull()?.takeIf { it > 0 } ?: 1.0

        data class Scored(val song: Song, val score: Double)

        val scored =
            candidates
                .mapNotNull { song ->
                    val stat = stats[song.song.id]
                    val liked = song.song.liked
                    if (stat == null && !liked) return@mapNotNull null // never played, not liked: no signal
                    val weighted = stat?.weighted ?: 0.0
                    val artistAffinity = (song.artists.maxOfOrNull { artistWeight[it.id] ?: 0.0 } ?: 0.0) / maxArtist
                    val timeMatch =
                        if (stat != null && stat.weighted > 0) {
                            (stat.bucketWeighted / stat.weighted) * minOf(1.0, ln(1.0 + stat.bucketWeighted) + 0.2)
                        } else {
                            0.0
                        }
                    val skipRate = if (stat != null && stat.plays > 0) stat.skips.toDouble() / stat.plays else 0.0
                    val hoursAgo = stat?.lastPlayed?.let { ChronoUnit.HOURS.between(it, now) } ?: Long.MAX_VALUE
                    val repeatPenalty =
                        when {
                            hoursAgo < 3 -> 1.6
                            hoursAgo < 24 -> 0.5
                            else -> 0.0
                        }
                    val score =
                        1.6 * ln(1.0 + weighted) +
                            1.2 * artistAffinity +
                            1.0 * timeMatch +
                            (if (liked) 1.2 else 0.0) -
                            1.4 * skipRate -
                            repeatPenalty +
                            random.nextDouble() * 0.6
                    Scored(song, score)
                }.sortedByDescending { it.score }

        if (scored.isEmpty()) return emptyList()

        // Variety: at most 3 songs per artist first, then fill up, and no same artist back to back.
        val picked = ArrayList<Song>()
        val perArtist = HashMap<String, Int>()
        fun artistKey(song: Song) = song.artists.firstOrNull()?.id ?: song.song.id
        for (item in scored) {
            if (picked.size >= limit) break
            val key = artistKey(item.song)
            if ((perArtist[key] ?: 0) >= 3) continue
            perArtist[key] = (perArtist[key] ?: 0) + 1
            picked += item.song
        }
        if (picked.size < limit) {
            for (item in scored) {
                if (picked.size >= limit) break
                if (item.song !in picked) picked += item.song
            }
        }

        val remaining = picked.toMutableList()
        val ordered = ArrayList<Song>()
        while (remaining.isNotEmpty()) {
            val lastKey = ordered.lastOrNull()?.let(::artistKey)
            val next = remaining.firstOrNull { artistKey(it) != lastKey } ?: remaining.first()
            ordered += next
            remaining.remove(next)
        }
        return ordered
    }

    /** Short numbers about the user's listening, used by the AI chat and the AI screen. */
    fun summarize(
        now: LocalDateTime,
        events: List<EventLite>,
        library: List<Song>,
    ): HabitSummary {
        if (events.isEmpty()) return HabitSummary()
        val byId = library.associateBy { it.song.id }
        val songTime = HashMap<String, Long>()
        val artistTime = HashMap<String, Long>()
        val artistName = HashMap<String, String>()
        val weekStart = now.minusDays(7)
        var weekMs = 0L
        for (e in events) {
            songTime[e.songId] = (songTime[e.songId] ?: 0L) + e.playTime
            byId[e.songId]?.artists?.forEach { a ->
                artistTime[a.id] = (artistTime[a.id] ?: 0L) + e.playTime
                artistName[a.id] = a.name
            }
            if (e.timestamp.isAfter(weekStart)) weekMs += e.playTime
        }
        val topSongId = songTime.maxByOrNull { it.value }?.key
        val topArtistId = artistTime.maxByOrNull { it.value }?.key
        return HabitSummary(
            topArtist = topArtistId?.let { artistName[it] },
            topSong = topSongId?.let { byId[it]?.song?.title },
            minutesThisWeek = (weekMs / 60_000L).toInt(),
            streakDays = streak(now.toLocalDate(), events),
            totalPlays = events.size,
        )
    }

    /** Days in a row (up to today, or up to yesterday if nothing was played yet today) with at least one play. */
    fun streak(
        today: LocalDate,
        events: List<EventLite>,
    ): Int {
        val days = events.map { it.timestamp.toLocalDate() }.toHashSet()
        var cursor = if (today in days) today else today.minusDays(1)
        var count = 0
        while (cursor in days) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    private fun bucketOf(hour: Int): Int =
        when (hour) {
            in 0..5 -> 0 // night
            in 6..11 -> 1 // morning
            in 12..17 -> 2 // afternoon
            else -> 3 // evening
        }
}
