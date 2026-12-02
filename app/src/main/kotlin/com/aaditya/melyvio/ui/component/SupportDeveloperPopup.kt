/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.component

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation.NavController
import com.aaditya.melyvio.LocalPlayerConnection
import com.aaditya.melyvio.R
import com.aaditya.melyvio.ai.MelyvioKnowledge
import com.aaditya.melyvio.constants.SupportPopupEnabledKey
import com.aaditya.melyvio.constants.SupportPopupFirstSeenKey
import com.aaditya.melyvio.constants.SupportPopupLastShownKey
import com.aaditya.melyvio.constants.SupportPopupOpensKey
import com.aaditya.melyvio.utils.dataStore
import com.aaditya.melyvio.utils.safeDataStoreEdit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val DAY_MS = 24L * 60L * 60L * 1000L
private const val MIN_DAYS_SINCE_FIRST_USE = 2
private const val MIN_OPENS = 4
private const val MIN_DAYS_BETWEEN_POPUPS = 5
private const val CHANCE = 0.4f
private const val DELAY_BEFORE_SHOW_MS = 25_000L

/**
 * A gentle, rare "please support the developer" reminder. It is built NOT to be annoying:
 *  - never in the first days after install, and only after a few app opens
 *  - at most once every few days, and only by chance, so it does not appear on a fixed rhythm
 *  - shown after a short delay, only on a main screen, and never while music is playing
 *  - can be turned off with one tap ("Don't show again") or in Settings, Support reminder
 */
@Composable
fun SupportDeveloperPopupHost(navController: NavController) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    // survives rotation, so one launch is counted only once
    var decided by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (decided) return@LaunchedEffect
        decided = true

        val prefs = context.dataStore.data.first()
        if (prefs[SupportPopupEnabledKey] == false) return@LaunchedEffect

        val now = System.currentTimeMillis()
        val firstSeen = prefs[SupportPopupFirstSeenKey] ?: now
        val opens = (prefs[SupportPopupOpensKey] ?: 0) + 1
        val lastShown = prefs[SupportPopupLastShownKey] ?: 0L
        context.safeDataStoreEdit {
            if (it[SupportPopupFirstSeenKey] == null) it[SupportPopupFirstSeenKey] = now
            it[SupportPopupOpensKey] = opens
        }

        val oldEnough = now - firstSeen >= MIN_DAYS_SINCE_FIRST_USE * DAY_MS
        val rested = lastShown == 0L || now - lastShown >= MIN_DAYS_BETWEEN_POPUPS * DAY_MS
        if (!oldEnough || opens < MIN_OPENS || !rested) return@LaunchedEffect
        if (Random.nextFloat() > CHANCE) return@LaunchedEffect

        delay(DELAY_BEFORE_SHOW_MS)

        // do not interrupt music, and only show on a main screen
        if (playerConnection?.isPlaying?.value == true) return@LaunchedEffect
        val route = navController.currentBackStackEntry?.destination?.route
        if (route != "home" && route != "library" && route != "search_input") return@LaunchedEffect

        context.safeDataStoreEdit {
            it[SupportPopupLastShownKey] = System.currentTimeMillis()
            it[SupportPopupOpensKey] = 0
        }
        show = true
    }

    if (!show) return

    AlertDialog(
        onDismissRequest = { show = false },
        icon = {
            Icon(painterResource(R.drawable.favorite), contentDescription = null)
        },
        title = { Text(stringResource(R.string.support_popup_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.support_popup_body))
                Spacer(Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, MelyvioKnowledge.GITHUB_URL.toUri())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (_: ActivityNotFoundException) {
                        }
                        show = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(painterResource(R.drawable.github), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.support_popup_star))
                }
                TextButton(
                    onClick = {
                        scope.launch { context.safeDataStoreEdit { it[SupportPopupEnabledKey] = false } }
                        show = false
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(R.string.support_popup_never))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    show = false
                    navController.navigate("settings/donate")
                },
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(R.string.support_popup_support))
            }
        },
        dismissButton = {
            TextButton(onClick = { show = false }) {
                Text(stringResource(R.string.support_popup_later))
            }
        },
    )
}
