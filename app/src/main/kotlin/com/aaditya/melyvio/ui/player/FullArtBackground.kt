/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware

/**
 * The current song's cover drawn edge to edge behind the whole player.
 *
 *  - normal mode: the picture stays sharp at the top. From the middle down (where the seek bar and the
 *    play / next buttons are) a blurred copy fades in, with a light frosted tint and a soft dark layer,
 *    so the controls stay readable but it is not a flat full blur.
 *  - [lyricsMode] (lyrics or Cinema look): the whole picture is blurred and darkened so lyrics are easy to read.
 *
 * On Android 11 and older the system cannot blur, so only the soft dark layer is used there.
 */
@Composable
fun FullArtBackground(
    thumbnailUrl: String?,
    lyricsMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        Crossfade(
            targetState = thumbnailUrl,
            animationSpec = tween(600),
            label = "fullArtBackground",
        ) { url ->
            if (url != null) {
                val request =
                    remember(url) {
                        ImageRequest
                            .Builder(context)
                            .data(url)
                            .allowHardware(false)
                            .build()
                    }
                Box(Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .then(if (lyricsMode) Modifier.blur(28.dp) else Modifier),
                    )
                    if (!lyricsMode) {
                        // Frosted glass behind the controls: a blurred copy that fades in from the middle down.
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush =
                                                Brush.verticalGradient(
                                                    colorStops =
                                                        arrayOf(
                                                            0f to Color.Transparent,
                                                            1f to Color.Black,
                                                        ),
                                                    startY = size.height * 0.40f,
                                                    endY = size.height * 0.64f,
                                                ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    },
                        ) {
                            AsyncImage(
                                model = request,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().blur(26.dp),
                            )
                            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.06f)))
                        }
                    }
                }
            }
        }

        if (lyricsMode) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
        } else {
            // soft dark layers: top for the status bar and title, bottom for the controls
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.22f)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))),
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)))),
            )
        }
    }
}
