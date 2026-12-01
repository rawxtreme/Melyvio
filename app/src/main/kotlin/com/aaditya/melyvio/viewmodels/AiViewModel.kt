/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aaditya.melyvio.ai.AiAction
import com.aaditya.melyvio.ai.HabitSummary
import com.aaditya.melyvio.ai.MelyvioAssistant
import com.aaditya.melyvio.ai.SmartMixEngine
import com.aaditya.melyvio.db.MusicDatabase
import com.aaditya.melyvio.db.entities.Song
import com.aaditya.melyvio.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import javax.inject.Inject

data class AiChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val action: AiAction? = null,
    val actionLabel: String? = null,
    val hindi: Boolean = false,
    val onTopic: Boolean = true,
)

@HiltViewModel
class AiViewModel
@Inject
constructor(
    private val database: MusicDatabase,
) : ViewModel() {
    val messages = mutableStateListOf<AiChatMessage>()

    var habits by mutableStateOf(HabitSummary())
        private set
    var smartMix by mutableStateOf<List<Song>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var thinking by mutableStateOf(false)
        private set

    private var nextId = 1L

    init {
        refresh()
    }

    /** Re-learn from the latest listening history and build a fresh Smart Mix. */
    fun refresh() {
        viewModelScope.launch {
            loading = true
            try {
                withContext(Dispatchers.IO) {
                    val now = LocalDateTime.now()
                    val events = database.recentEventsLite(now.minusDays(120))
                    val library = database.allSongs().first()
                    habits = SmartMixEngine.summarize(now, events, library)
                    smartMix = SmartMixEngine.build(now, events, library, limit = 30)
                }
            } catch (e: Exception) {
                reportException(e)
            } finally {
                loading = false
            }
        }
    }

    fun ask(question: String) {
        val clean = question.trim()
        if (clean.isEmpty() || thinking) return
        messages += AiChatMessage(nextId++, fromUser = true, text = clean)
        thinking = true
        viewModelScope.launch {
            val reply =
                withContext(Dispatchers.Default) {
                    runCatching { MelyvioAssistant.reply(clean, habits) }.getOrNull()
                }
            messages +=
                if (reply != null) {
                    AiChatMessage(
                        id = nextId++,
                        fromUser = false,
                        text = reply.text,
                        action = reply.action,
                        actionLabel = reply.actionLabel,
                        hindi = reply.hindi,
                        onTopic = reply.onTopic,
                    )
                } else {
                    AiChatMessage(
                        id = nextId++,
                        fromUser = false,
                        text = "Something went wrong on my side. Please try again.",
                    )
                }
            thinking = false
        }
    }

    fun clearChat() {
        messages.clear()
    }
}
