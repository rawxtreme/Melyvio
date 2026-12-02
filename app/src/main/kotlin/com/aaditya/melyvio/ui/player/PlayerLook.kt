/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.player

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import com.aaditya.melyvio.constants.PlayerBackgroundStyle
import com.aaditya.melyvio.constants.PlayerBackgroundStyleKey
import com.aaditya.melyvio.utils.rememberEnumPreference

/** Set to true by screens that always draw on a dark picture (Cinema look), so text turns light. */
val LocalForceDarkPlayerLook = compositionLocalOf { false }

/**
 * The full screen thumbnail is always on (new installs and updates alike). It only applies in
 * portrait: in landscape the player keeps its normal side-by-side layout.
 */
@Composable
fun rememberIsFullArtThumbnail(): Boolean = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE

/**
 * The background style the player UI should use for choosing text, button and slider colours.
 * Full screen art and Cinema look sit on a dark picture, so they behave like the BLUR style.
 */
@Composable
fun rememberEffectivePlayerBackground(): PlayerBackgroundStyle {
    val preferred by rememberEnumPreference(PlayerBackgroundStyleKey, PlayerBackgroundStyle.DEFAULT)
    val fullArt = rememberIsFullArtThumbnail()
    val forceDark = LocalForceDarkPlayerLook.current
    return if (forceDark || fullArt) PlayerBackgroundStyle.BLUR else preferred
}
