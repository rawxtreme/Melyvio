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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aaditya.melyvio.LocalPlayerConnection
import com.aaditya.melyvio.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Full screen video. The app turns horizontal, the system bars go away and only the video and a
 * small close button stay. Closing it returns the app to how it was.
 */
object VideoFullscreen {
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    /** Set when this screen changed the orientation or the system bars, so leaving can undo it. */
    internal var needsRestore = false

    fun enter() {
        _enabled.value = true
    }

    fun exit() {
        _enabled.value = false
    }
}

private fun Context.findHostActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** Put this once near the root of the app. It draws nothing until full screen video is opened. */
@Composable
fun VideoFullscreenHost() {
    val enabled by VideoFullscreen.enabled.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findHostActivity()
    val view = LocalView.current

    LaunchedEffect(enabled) {
        val host = activity ?: return@LaunchedEffect
        val window = host.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            VideoFullscreen.needsRestore = true
            host.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val params = window.attributes
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = params
            }
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            delay(500)
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else if (VideoFullscreen.needsRestore) {
            VideoFullscreen.needsRestore = false
            host.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val params = window.attributes
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                window.attributes = params
            }
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(enabled, view) {
        val listener =
            ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                val window = activity?.window
                if (enabled && hasFocus && window != null) {
                    WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        if (enabled) view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        onDispose {
            if (enabled) view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
        }
    }

    BackHandler(enabled = enabled) { VideoFullscreen.exit() }

    AnimatedVisibility(visible = enabled, enter = fadeIn(), exit = fadeOut()) {
        FullscreenVideoContent(onExit = VideoFullscreen::exit)
    }
}

@Composable
private fun FullscreenVideoContent(onExit: () -> Unit) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val videoPlaying by playerConnection.service.videoPlaying.collectAsStateWithLifecycle()

    // If the song changes to one without video, leave after a moment instead of showing a black screen.
    LaunchedEffect(videoPlaying) {
        if (!videoPlaying) {
            delay(3000)
            if (!playerConnection.service.videoPlaying.value) onExit()
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures {
                        val player = playerConnection.player
                        player.playWhenReady = !player.playWhenReady
                    }
                },
    ) {
        VideoSurface(player = playerConnection.player, fitParent = true)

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
                contentDescription = stringResource(R.string.video_exit_fullscreen),
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
