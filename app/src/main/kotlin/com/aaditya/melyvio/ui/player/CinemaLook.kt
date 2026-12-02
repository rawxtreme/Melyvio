/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.aaditya.melyvio.LocalPlayerConnection
import com.aaditya.melyvio.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Cinema look: the app turns horizontal, the cover sits on the left and the synced lyrics run on the
 * right. A small button at the top leaves it and brings the app back exactly as it was.
 *
 * The on/off state lives here (not in a screen) so it also survives the screen rotation.
 */
object CinemaMode {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    /** Set when we changed the orientation / system bars, so leaving can put them back. */
    internal var needsRestore = false

    fun enter() {
        _enabled.value = true
    }

    fun exit() {
        _enabled.value = false
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** Put this once near the root of the app. It draws nothing until Cinema look is turned on. */
@Composable
fun CinemaLookHost() {
    val enabled by CinemaMode.enabled.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()

    val view = LocalView.current

    // Rotate + go truly full screen when turned on, and put everything back when turned off.
    // Status bar and navigation buttons stay hidden. A swipe from the top or bottom edge shows them
    // for a moment and the system hides them again by itself.
    LaunchedEffect(enabled) {
        val act = activity ?: return@LaunchedEffect
        val window = act.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            CinemaMode.needsRestore = true
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // draw behind the camera notch too, so no black strip is left
                val params = window.attributes
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = params
            }
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            // once more after the rotation has settled, in case something else touched the bars meanwhile
            delay(500)
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else if (CinemaMode.needsRestore) {
            CinemaMode.needsRestore = false
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val params = window.attributes
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                window.attributes = params
            }
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // When the window comes back into focus (after the notification shade, a dialog, ...) hide the bars again.
    DisposableEffect(enabled, view) {
        val listener =
            ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (enabled && hasFocus) {
                    val window = activity?.window
                    if (window != null) {
                        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }
        if (enabled) view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        onDispose {
            if (enabled) view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
        }
    }

    BackHandler(enabled = enabled) { CinemaMode.exit() }

    AnimatedVisibility(
        visible = enabled,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        CinemaContent(onExit = CinemaMode::exit)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CinemaContent(onExit: () -> Unit) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                // Block touches from reaching the screen underneath
                .pointerInput(Unit) { detectTapGestures { } },
    ) {
        FullArtBackground(thumbnailUrl = mediaMetadata?.thumbnailUrl, lyricsMode = true)

        CompositionLocalProvider(
            LocalForceDarkPlayerLook provides true,
            LocalContentColor provides Color.White,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: cover, title, artist and a few controls
                Column(
                    modifier = Modifier.weight(0.42f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.08f)),
                    ) {
                        AsyncImage(
                            model = mediaMetadata?.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = mediaMetadata?.title.orEmpty(),
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().basicMarquee(),
                    )
                    Text(
                        text = mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty(),
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = playerConnection::seekToPrevious) {
                            Icon(painterResource(R.drawable.skip_previous), contentDescription = null, tint = Color.White)
                        }
                        IconButton(
                            onClick = playerConnection::togglePlayPause,
                            modifier = Modifier.size(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                        ) {
                            Icon(
                                painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                                contentDescription = null,
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = playerConnection::seekToNext) {
                            Icon(painterResource(R.drawable.skip_next), contentDescription = null, tint = Color.White)
                        }
                    }
                }

                // Right: synced lyrics
                Box(
                    modifier = Modifier.weight(0.58f).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    InlineLyricsView(
                        mediaMetadata = mediaMetadata,
                        showLyrics = true,
                        positionProvider = { playerConnection.player.currentPosition },
                    )
                }
            }

            // Small exit button, top right
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(12.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(onClick = onExit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = stringResource(R.string.cinema_exit),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
