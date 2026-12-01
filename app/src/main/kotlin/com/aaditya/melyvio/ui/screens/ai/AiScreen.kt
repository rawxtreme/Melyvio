/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.screens.ai

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import com.aaditya.melyvio.LocalPlayerAwareWindowInsets
import com.aaditya.melyvio.LocalPlayerConnection
import com.aaditya.melyvio.R
import com.aaditya.melyvio.ai.AiAction
import com.aaditya.melyvio.ai.MelyvioAssistant
import com.aaditya.melyvio.ai.MelyvioKnowledge
import com.aaditya.melyvio.db.entities.Song
import com.aaditya.melyvio.extensions.toMediaItem
import com.aaditya.melyvio.playback.queues.ListQueue
import com.aaditya.melyvio.ui.component.IconButton
import com.aaditya.melyvio.ui.utils.backToMain
import com.aaditya.melyvio.viewmodels.AiChatMessage
import com.aaditya.melyvio.viewmodels.AiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScreen(
    navController: NavController,
    viewModel: AiViewModel = hiltViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current
    var tab by remember { mutableIntStateOf(0) }
    val mixTitle = stringResource(R.string.ai_smart_mix)

    fun playMix() {
        val songs = viewModel.smartMix
        if (songs.isNotEmpty()) {
            playerConnection?.playQueue(
                ListQueue(
                    title = mixTitle,
                    items = songs.map { it.toMediaItem() },
                ),
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    ),
        ) {
            Spacer(Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)))
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.ai_tab_for_you)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.ai_tab_ask)) })
            }
            if (tab == 0) {
                ForYouTab(viewModel = viewModel, onPlayMix = ::playMix, onPlaySong = { song ->
                    playerConnection?.playQueue(
                        ListQueue(
                            title = mixTitle,
                            items = viewModel.smartMix.map { it.toMediaItem() },
                            startIndex = viewModel.smartMix.indexOf(song).coerceAtLeast(0),
                        ),
                    )
                })
            } else {
                ChatTab(
                    viewModel = viewModel,
                    onAction = { action ->
                        if (action == AiAction.PLAY_SMART_MIX) {
                            playMix()
                        } else {
                            action.route?.let { navController.navigate(it) }
                        }
                    },
                )
            }
        }

        TopAppBar(
            title = { Text(stringResource(R.string.ai_title)) },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
                }
            },
            actions = {
                if (tab == 1) {
                    IconButton(onClick = viewModel::clearChat, onLongClick = viewModel::clearChat) {
                        Icon(painterResource(R.drawable.delete), contentDescription = stringResource(R.string.ai_chat_clear))
                    }
                } else {
                    IconButton(onClick = viewModel::refresh, onLongClick = viewModel::refresh) {
                        Icon(painterResource(R.drawable.refresh), contentDescription = stringResource(R.string.ai_refresh_mix))
                    }
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------------
// For you
// ---------------------------------------------------------------------------------------------------

@Composable
private fun ForYouTab(
    viewModel: AiViewModel,
    onPlayMix: () -> Unit,
    onPlaySong: (Song) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val songs = viewModel.smartMix
    val habits = viewModel.habits

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = colors.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_ai_sparkle),
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = stringResource(R.string.ai_smart_mix),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.ai_smart_mix_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onPlayMix, enabled = songs.isNotEmpty(), shape = RoundedCornerShape(16.dp)) {
                        Icon(painterResource(R.drawable.play), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.ai_play_mix))
                    }
                }
            }
        }

        if (habits.totalPlays > 0) {
            item {
                Surface(shape = RoundedCornerShape(20.dp), color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.ai_streak_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                stringResource(R.string.ai_streak_days, habits.streakDays),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            stringResource(R.string.ai_week_minutes, habits.minutesThisWeek),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (viewModel.loading && songs.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.ai_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        } else if (songs.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.ai_mix_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        } else {
            items(songs, key = { it.song.id }) { song ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlaySong(song) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = song.song.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(colors.surfaceVariant),
                    )
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(song.song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            song.artists.joinToString(", ") { it.name },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Text(
                stringResource(R.string.ai_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Chat
// ---------------------------------------------------------------------------------------------------

@Composable
private fun ChatTab(
    viewModel: AiViewModel,
    onAction: (AiAction) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val messages = viewModel.messages
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    val words = MelyvioAssistant.wordCount(input)
    val tooLong = words > MelyvioAssistant.MAX_WORDS
    val hindiSuggestions = false

    LaunchedEffect(messages.size, viewModel.thinking) {
        delay(60)
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    fun send() {
        if (input.isBlank() || tooLong || viewModel.thinking) return
        viewModel.ask(input)
        input = ""
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                AiBubble(
                    message = AiChatMessage(0, false, MelyvioAssistant.welcome(hindiSuggestions)),
                    showFooter = false,
                    onAction = onAction,
                )
            }
            if (messages.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.ai_chat_try_asking),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                items(MelyvioAssistant.suggestions(hindiSuggestions)) { suggestion ->
                    FilledTonalButton(
                        onClick = { viewModel.ask(suggestion) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(suggestion, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            items(messages, key = { it.id }) { message ->
                if (message.fromUser) UserBubble(message.text) else AiBubble(message, showFooter = true, onAction = onAction)
            }
            if (viewModel.thinking) {
                item {
                    Text(
                        stringResource(R.string.ai_chat_thinking) + "...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(stringResource(R.string.ai_chat_hint)) },
                    isError = tooLong,
                    shape = RoundedCornerShape(22.dp),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (input.isBlank() || tooLong) colors.surfaceContainerHigh else colors.primary)
                            .clickable(enabled = input.isNotBlank() && !tooLong) { send() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_send),
                        contentDescription = stringResource(R.string.ai_chat_send),
                        tint = if (input.isBlank() || tooLong) colors.onSurfaceVariant else colors.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Text(
                stringResource(R.string.ai_chat_words, words, MelyvioAssistant.MAX_WORDS),
                style = MaterialTheme.typography.labelSmall,
                color = if (tooLong) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp),
            )
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun AiBubble(
    message: AiChatMessage,
    showFooter: Boolean,
    onAction: (AiAction) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val errorText = stringResource(R.string.ai_report_error)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
            color = colors.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
                val action = message.action
                if (action != null && message.actionLabel != null) {
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = { onAction(action) }, shape = RoundedCornerShape(12.dp)) {
                        Text(message.actionLabel)
                    }
                }
                if (showFooter) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = MelyvioAssistant.footer(message.hindi),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier =
                            Modifier.clickable {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, MelyvioKnowledge.TELEGRAM_URL.toUri())
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, errorText, Toast.LENGTH_SHORT).show()
                                }
                            },
                    )
                }
            }
        }
    }
}
