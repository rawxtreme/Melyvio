/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.playback.video

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Songs and their official music videos are two different YouTube videos, and the video often starts
 * with an intro. A position map translates a time in one of them into the matching time in the other.
 */
internal class PositionMap(
    segments: List<Segment>,
) {
    class Segment(
        val fromMs: Long,
        val toMs: Long,
        val lengthMs: Long,
    )

    private val segments = segments.sortedBy { it.fromMs }

    fun map(positionMs: Long): Long {
        val position = positionMs.coerceAtLeast(0L)
        for (segment in segments) {
            if (position < segment.fromMs) return segment.toMs
            val offset = position - segment.fromMs
            if (offset < segment.lengthMs) return segment.toMs + offset
        }
        return segments.lastOrNull()?.let { it.toMs + it.lengthMs } ?: position
    }

    fun reversed(): PositionMap = PositionMap(segments.map { Segment(it.toMs, it.fromMs, it.lengthMs) })
}

internal class VideoCounterpart(
    val videoId: String,
    val positionMap: PositionMap?,
)

/**
 * Looks through a "next" response for the song [sourceId] and returns the video that belongs to it,
 * together with the position map between the two.
 */
internal fun findVideoCounterpart(
    response: JsonObject,
    sourceId: String,
): VideoCounterpart? {
    for (wrapper in response.collectObjects("playlistPanelVideoWrapperRenderer")) {
        val primaryId = wrapper.panelVideoId("primaryRenderer") ?: continue
        val counterparts = wrapper["counterpart"] as? JsonArray ?: continue
        for (entry in counterparts) {
            val counterpart = entry as? JsonObject ?: continue
            val counterpartId = counterpart.panelVideoId("counterpartRenderer") ?: continue
            val forward = sourceId == primaryId
            if (!forward && sourceId != counterpartId) continue
            val targetId = if (forward) counterpartId else primaryId
            if (targetId == sourceId) continue
            val segments = counterpart.readSegments(forward)
            return VideoCounterpart(targetId, segments.takeIf { it.isNotEmpty() }?.let(::PositionMap))
        }
    }
    return null
}

private fun JsonObject.panelVideoId(key: String): String? =
    (this[key] as? JsonObject)
        ?.get("playlistPanelVideoRenderer")
        ?.jsonObject
        ?.get("videoId")
        ?.jsonPrimitive
        ?.contentOrNull
        ?.takeIf { it.isNotBlank() }

private fun JsonObject.readSegments(forward: Boolean): List<PositionMap.Segment> {
    val list = (this["segmentMap"] as? JsonObject)?.get("segment") as? JsonArray ?: return emptyList()
    return list.mapNotNull { element ->
        val segment = element as? JsonObject ?: return@mapNotNull null
        val primary = segment["primaryVideoStartTimeMilliseconds"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
        val other = segment["counterpartVideoStartTimeMilliseconds"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
        val length = segment["durationMilliseconds"]?.jsonPrimitive?.longOrNull?.takeIf { it >= 0L } ?: return@mapNotNull null
        if (forward) PositionMap.Segment(primary, other, length) else PositionMap.Segment(other, primary, length)
    }
}

private fun JsonElement.collectObjects(key: String): Sequence<JsonObject> =
    sequence {
        when (val node = this@collectObjects) {
            is JsonObject -> {
                (node[key] as? JsonObject)?.let { yield(it) }
                for (child in node.values) yieldAll(child.collectObjects(key))
            }
            is JsonArray -> for (child in node) yieldAll(child.collectObjects(key))
            else -> Unit
        }
    }
