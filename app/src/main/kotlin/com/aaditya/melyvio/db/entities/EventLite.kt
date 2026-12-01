/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.db.entities

import androidx.compose.runtime.Immutable
import java.time.LocalDateTime

/** Light version of [Event] (no song join). Used by Melyvio AI to learn listening habits fast. */
@Immutable
data class EventLite(
    val songId: String,
    val timestamp: LocalDateTime,
    val playTime: Long,
)
