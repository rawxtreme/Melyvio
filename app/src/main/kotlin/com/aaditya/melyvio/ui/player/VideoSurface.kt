/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.player

import android.graphics.Outline
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer

private const val DEFAULT_ASPECT = 16f / 9f

private fun VideoSize.aspect(): Float =
    if (width > 0 && height > 0) width * pixelWidthHeightRatio / height else DEFAULT_ASPECT

private fun ExoPlayer.setVideoLoading(enabled: Boolean) {
    trackSelectionParameters =
        trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
            .build()
}

/**
 * Draws the video of the current song. Video is only downloaded while this is on screen and the app
 * is visible, so leaving the app keeps playing the sound without using data for the picture.
 *
 * With [fitParent] the video is scaled to fit inside the space it is given (used for full screen).
 * Otherwise it fills the width it gets and takes its own height from the video shape.
 */
@Composable
fun VideoSurface(
    player: ExoPlayer,
    modifier: Modifier = Modifier,
    fitParent: Boolean = false,
    cornerRadius: Dp = 0.dp,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    var aspect by remember(player) { mutableFloatStateOf(player.videoSize.aspect()) }

    DisposableEffect(player, lifecycleOwner) {
        player.setVideoLoading(true)
        val listener =
            object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    aspect = videoSize.aspect()
                }
            }
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> player.setVideoLoading(true)
                    Lifecycle.Event.ON_STOP -> player.setVideoLoading(false)
                    else -> Unit
                }
            }
        player.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            player.removeListener(listener)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val view: @Composable (Modifier) -> Unit = { viewModifier ->
        AndroidView(
            factory = { context ->
                TextureView(context).also { texture ->
                    if (radiusPx > 0f) {
                        texture.clipToOutline = true
                        texture.outlineProvider =
                            object : ViewOutlineProvider() {
                                override fun getOutline(
                                    view: View,
                                    outline: Outline,
                                ) {
                                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                                }
                            }
                    }
                    player.setVideoTextureView(texture)
                }
            },
            onRelease = { texture -> player.clearVideoTextureView(texture) },
            modifier = viewModifier,
        )
    }

    if (fitParent) {
        BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val parentRatio = maxWidth / maxHeight
            view(
                if (parentRatio > aspect) {
                    Modifier.fillMaxHeight().aspectRatio(aspect)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(aspect)
                },
            )
        }
    } else {
        view(modifier.aspectRatio(aspect))
    }
}
