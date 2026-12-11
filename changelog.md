# Changelog

Big changes to Melyvio are listed here. The first news about each version is posted on the Telegram channel before the release goes up: https://t.me/rawxtremestudios

## 2.0.1

**New**

- Video: a Music | Video switch under "Now playing". Music stays the default. Video plays the official music video (up to 720p) inside the player and keeps your place in the song. The maximise button opens a horizontal full screen video, without lyrics, with a small close button on top. Songs that have no music video keep playing as music

**Changed**

- Updated the stream extraction library to a newer version, which also adds video streams
- Version is now 2.0.1

## 2.0.0

**New**

- Melyvio AI. A new button above the mic on the home screen opens it. It slides away and back together with the mic
  - Smart Mix: a queue made for you from what you play, like and skip, the time of day, and the artists you listen to. Learned on the phone only
  - Listening streak and weekly minutes
  - Ask Melyvio: a local chat assistant. Questions up to 100 words, about Melyvio only (features, settings, problems, your own listening). English and Hinglish. Every answer ends with how to report a mistake to the developer
- Full screen thumbnail is now the default look in portrait, for new installs and updates alike. The cover fills the player and a frosted blur sits behind the seek bar and the play / next buttons (the blur needs Android 12 or newer, older phones get a soft dark layer instead)
- Cinema look: new item in the player's 3-dots menu. The app turns horizontal and goes truly full screen, with the cover on the left and the synced lyrics on the right. Swipe from the top or bottom edge to show the status bar and navigation buttons for a moment; they hide again on their own. A small button at the top, or the back button, returns everything to normal
- Bluetooth and DJ speaker volume boost: when the output is an external speaker and the phone volume is at max, the sound is lifted cleanly. New switch in Settings, Player and audio
- Support reminder: a rare popup that asks you to support the developer, with the in-app QR and a GitHub star button. It never appears in the first days, never while music is playing, and can be turned off from the popup or from Settings, Support reminder

**Fixed**

- The music notification no longer stays after you swipe it away, even when the app is not open. Swiping it used to restart the service and post a notification that could not be removed
- A playlist's custom photo no longer disappears. It is now saved in the app's own storage instead of a temporary folder, and a sync can no longer replace it
- Pinned playlists now always show at the very top of the library, above Liked, Offline and Top
- Audio booster no longer makes the sound crack or "fat". It now uses a smooth limiter after the equalizer, and the range is a clean +9 dB at 100%
- Volume normalization no longer hard-clips loud songs

**Changed**

- Version is now 2.0.0

## 1.0.1

- New option in Settings, Player and audio, Misc: stop the notification and completely close the app when it is cleared from recent apps (on by default)
- The update notification now shows every time you open the app while a newer version exists, and opens the GitHub release page

## 1.0.0

First public release.

- Music DNA: top artists, songs, genres, listening time, weekly chart, liked tracks, newly found artists, and a music personality. Worked out on the phone. Shareable as an image
- Audio booster: up to 100% extra loudness, with the phone volume shown first and a safe range marked
- Quick crossfade control in the player menu (3, 5 or 8 seconds)
- Playlist backup: export a playlist and import it into a new playlist later, with a loading screen and a list of any songs that could not be added
- Custom playlist banners and pinned playlists
- New home screen: greeting with your own name and photo, banner slides with Play Now, mood chips, Speed dial pages
- Glass bottom bar that shrinks while scrolling, with the playing song docked into it
- New glass player controls
- No login. Your library and history stay on the phone
- Update check from GitHub releases, with notifications
