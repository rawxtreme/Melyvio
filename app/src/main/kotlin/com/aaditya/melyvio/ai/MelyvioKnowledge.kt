/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ai

/** Something the AI can offer to do after answering (shown as a button under the reply). */
enum class AiAction(
    val route: String?,
) {
    PLAY_SMART_MIX(null),
    OPEN_EQUALIZER("equalizer"),
    OPEN_PLAYER_SETTINGS("settings/player"),
    OPEN_APPEARANCE("settings/appearance"),
    OPEN_PRIVACY("settings/privacy"),
    OPEN_STORAGE("settings/storage"),
    OPEN_MUSIC_DNA("music_dna"),
    OPEN_WRAPPED("wrapped"),
    OPEN_STATS("stats"),
    OPEN_HISTORY("history"),
    OPEN_RECOGNITION("recognition"),
    OPEN_DONATE("settings/donate"),
    OPEN_CONNECT("settings/connect"),
    OPEN_UPDATER("settings/updater"),
    OPEN_ANDROID_AUTO("settings/android_auto"),
}

/** One topic the assistant knows about. [en] and [hi] (Hinglish) are short, ready-to-show answers. */
data class KbEntry(
    val id: String,
    val title: String,
    /** Single words and short phrases (English + Hinglish + common typos) that point to this topic. */
    val keywords: List<String>,
    val en: String,
    val hi: String,
    val action: AiAction? = null,
)

/**
 * Everything Melyvio AI knows about the app. It all lives inside the app: no internet, no server, no
 * account. Add a new [KbEntry] here and the assistant learns it.
 */
object MelyvioKnowledge {
    const val TELEGRAM_URL = "https://t.me/rawxtremestudios"
    const val GITHUB_URL = "https://github.com/rawxtreme/Melyvio"
    const val GITHUB_ISSUES_URL = "https://github.com/rawxtreme/Melyvio/issues"

    /** Words that prove a question is about the app / music, even when no topic matches. */
    val domainWords: Set<String> =
        setOf(
            "melyvio", "app", "song", "songs", "gana", "gaana", "gane", "music", "playlist", "playlists", "album",
            "artist", "singer", "queue", "player", "play", "pause", "skip", "shuffle", "repeat", "volume", "sound",
            "awaz", "awaaz", "aawaz", "bass", "lyrics", "download", "downloads", "offline", "notification",
            "settings", "setting", "theme", "dark", "widget", "equalizer", "booster", "bluetooth", "speaker",
            "headphone", "headphones", "earphone", "search", "library", "history", "liked", "like", "recommend",
            "suggest", "mix", "recognize", "recognition", "shazam", "sleep", "timer", "alarm", "crossfade", "update",
            "version", "bug", "crash", "error", "install", "apk", "github", "telegram", "developer", "dev",
            "donate", "support", "wrapped", "dna", "stats", "streak", "listening", "audio", "banner", "pin",
            "photo", "cover", "mic", "home", "ai", "assistant", "feature", "features", "login", "account", "privacy",
        )

    val entries: List<KbEntry> =
        listOf(
            KbEntry(
                id = "about",
                title = "What is Melyvio",
                keywords = listOf("what is melyvio", "melyvio kya", "about melyvio", "about app", "kya hai", "who made", "kisne banaya", "developer", "aaditya", "rawxtreme", "open source", "license", "free"),
                en = "Melyvio is a free, open-source music app for Android that plays music from YouTube. No ads, no tracking and no login. It was built by Aaditya Shukla (@rawxtreme).",
                hi = "Melyvio ek free, open-source Android music app hai jo YouTube se gaane chalata hai. Na ads, na tracking, na login. Isse Aaditya Shukla (@rawxtreme) ne banaya hai.",
            ),
            KbEntry(
                id = "login",
                title = "Login and account",
                keywords = listOf("login", "log in", "sign in", "signin", "account", "register", "password", "email"),
                en = "Melyvio never asks you to log in. Your library, playlists and history stay on your phone.",
                hi = "Melyvio kabhi login nahi maangta. Aapki library, playlists aur history phone mein hi rehti hai.",
            ),
            KbEntry(
                id = "music_dna",
                title = "Music DNA",
                keywords = listOf("music dna", "dna", "personality", "top artists", "listening time", "weekly chart", "genre", "genres"),
                en = "Music DNA shows your top artists, most played songs, favourite genres, weekly listening time and a music personality. It is worked out on your phone and you can share it as an image.",
                hi = "Music DNA mein aapke top artists, sabse zyada sune gaane, favourite genres, weekly listening time aur music personality dikhti hai. Sab kuch phone par hi banta hai, aur image ki tarah share kar sakte ho.",
                action = AiAction.OPEN_MUSIC_DNA,
            ),
            KbEntry(
                id = "wrapped",
                title = "Wrapped",
                keywords = listOf("wrapped", "year review", "yearly", "year in music", "saal"),
                en = "Wrapped is your yearly listening recap: top songs, top artists, total minutes and more, made from your own history.",
                hi = "Wrapped aapka yearly listening recap hai: top songs, top artists, total minutes waghera, aapki apni history se.",
                action = AiAction.OPEN_WRAPPED,
            ),
            KbEntry(
                id = "stats_history",
                title = "History and stats",
                keywords = listOf("history", "stats", "statistics", "recently played", "played before", "pehle suna", "listening history", "clear history", "pause history"),
                en = "Open History to see what you played, and Stats for your most played songs and artists. You can pause or clear listening history from the Music DNA screen or Privacy settings.",
                hi = "History mein dekho aapne kya suna, Stats mein sabse zyada sune gaane aur artists. Listening history ko Music DNA screen ya Privacy settings se pause ya clear kar sakte ho.",
                action = AiAction.OPEN_HISTORY,
            ),
            KbEntry(
                id = "audio_booster",
                title = "Audio booster",
                keywords = listOf("booster", "audio booster", "boost", "louder", "loud", "extra volume", "volume badhao", "awaz badhao", "bass boost", "distort", "distortion", "crack", "crackle", "fat", "fatna", "phat", "phatna", "clipping"),
                en = "Audio booster adds up to +9 dB of clean extra loudness. Open the player menu (three dots), then Audio booster. A smooth limiter keeps the sound clear instead of cracking. If it still sounds harsh, lower the slider a little.",
                hi = "Audio booster 9 dB tak clean extra loudness deta hai. Player menu (teen dots) mein Audio booster kholo. Ek smooth limiter sound ko clear rakhta hai, fatne nahi deta. Phir bhi harsh lage toh slider thoda kam karo.",
            ),
            KbEntry(
                id = "bluetooth_volume",
                title = "Low volume on Bluetooth or DJ speaker",
                keywords = listOf("bluetooth", "dj", "dj box", "speaker", "external speaker", "low volume", "volume low", "slow", "slow awaz", "awaz kam", "awaaz kam", "sound low", "quiet", "soft", "wireless", "box"),
                en = "Some Bluetooth or DJ speakers stay quiet even at full phone volume. Melyvio now lifts the sound cleanly only when you are on such a speaker and the phone volume is at max. You can switch it in Settings, Player and audio. Also raise the speaker's own volume.",
                hi = "Kuch Bluetooth ya DJ speakers phone full volume par bhi dheere bajte hain. Ab Melyvio sirf tab sound ko clean tarike se badhata hai jab aap aise speaker par ho aur phone volume max ho. Isse Settings, Player and audio mein on/off kar sakte ho. Speaker ka apna volume bhi badhao.",
                action = AiAction.OPEN_PLAYER_SETTINGS,
            ),
            KbEntry(
                id = "equalizer",
                title = "Equalizer",
                keywords = listOf("equalizer", "equaliser", "eq", "bass", "treble", "autoeq", "headphone profile", "sound profile", "preset"),
                en = "The Equalizer lives in the player menu and under Equalizer. You can use headphone profiles (AutoEQ) and a setup wizard to tune the sound.",
                hi = "Equalizer player menu mein aur Equalizer screen par milta hai. Headphone profiles (AutoEQ) aur setup wizard se sound tune kar sakte ho.",
                action = AiAction.OPEN_EQUALIZER,
            ),
            KbEntry(
                id = "crossfade",
                title = "Crossfade",
                keywords = listOf("crossfade", "cross fade", "fade", "fading", "gapless", "transition"),
                en = "Crossfade fades the next song in while the current one fades out. Turn it on from the player menu and pick 3, 5 or 8 seconds.",
                hi = "Crossfade mein agla gaana fade-in hota hai jab tak purana fade-out hota hai. Player menu se on karo aur 3, 5 ya 8 second chuno.",
            ),
            KbEntry(
                id = "normalization",
                title = "Volume normalization",
                keywords = listOf("normalization", "normalisation", "normalize", "same volume", "loudness", "different volume", "balance volume"),
                en = "Volume normalization makes songs play at a similar loudness. You can switch it and choose a level in Settings, Player and audio.",
                hi = "Volume normalization se saare gaane lagbhag same loudness par bajte hain. Settings, Player and audio mein on/off aur level chun sakte ho.",
                action = AiAction.OPEN_PLAYER_SETTINGS,
            ),
            KbEntry(
                id = "notification",
                title = "Notification stuck",
                keywords = listOf("notification", "notif", "stuck", "swipe", "remove notification", "not going", "wont go", "nahi ja raha", "nahi hat raha", "bar bar", "player notification", "media notification"),
                en = "If the music notification stays after you close the app, update to this version: it now clears properly. There is also a setting to stop the notification and fully close the app when you clear it from recents (Settings, Player and audio, Misc).",
                hi = "Agar app band karne ke baad bhi music notification rehta tha, toh is version mein wo theek se hat jata hai. Recents se clear karne par notification hatane aur app poori band karne ki setting bhi hai (Settings, Player and audio, Misc).",
                action = AiAction.OPEN_PLAYER_SETTINGS,
            ),
            KbEntry(
                id = "pin_playlist",
                title = "Pin a playlist",
                keywords = listOf("pin", "pinned", "pin playlist", "playlist pin", "top par", "upar", "first", "sabse upar", "unpin"),
                en = "Long-press a playlist (or open its menu) and choose Pin. Pinned playlists now always stay at the very top of your library.",
                hi = "Playlist ko long-press karo (ya uska menu kholo) aur Pin chuno. Pinned playlists ab hamesha library mein sabse upar rehti hain.",
            ),
            KbEntry(
                id = "playlist_photo",
                title = "Playlist photo and banner",
                keywords = listOf("playlist photo", "playlist cover", "cover", "custom photo", "custom image", "banner", "playlist image", "photo hat", "photo gayab", "image hat", "thumbnail"),
                en = "Open your playlist and tap the edit button on its cover to choose your own photo. It is now saved safely in the app, so it stays until you remove it.",
                hi = "Playlist kholo aur cover par edit button dabake apni photo chuno. Ab wo app ke andar surakshit save hoti hai, isliye jab tak aap na hatao tab tak rehti hai.",
            ),
            KbEntry(
                id = "backup_playlist",
                title = "Playlist backup",
                keywords = listOf("backup", "export", "import", "restore", "transfer", "new phone", "naya phone", "reinstall", "csv"),
                en = "Open a playlist menu and choose Export playlist to save it as a file. On a new phone, create a new playlist and choose Import playlist.",
                hi = "Playlist menu mein Export playlist chuno, file save ho jayegi. Naye phone par nayi playlist banao aur Import playlist chuno.",
            ),
            KbEntry(
                id = "download",
                title = "Offline downloads",
                keywords = listOf("download", "downloads", "downloaded", "offline", "save song", "without internet", "no internet", "internet nahi"),
                en = "Use the download option in a song's menu to listen offline. Downloaded songs also appear in the Offline playlist in your library.",
                hi = "Gaane ke menu mein download option se offline sun sakte ho. Downloaded gaane library ki Offline playlist mein dikhte hain.",
                action = AiAction.OPEN_STORAGE,
            ),
            KbEntry(
                id = "lyrics",
                title = "Lyrics",
                keywords = listOf("lyrics", "lyric", "synced", "karaoke", "romanization", "romanize", "transliterate", "words", "bol", "share lyrics", "offset"),
                en = "Melyvio shows synced lyrics from several sources, can romanize other scripts, lets you fix timing with an offset, and can share lyrics as a picture.",
                hi = "Melyvio kai sources se synced lyrics dikhata hai, doosri scripts ko romanize kar sakta hai, offset se timing theek kar sakte ho, aur lyrics ko picture ki tarah share kar sakte ho.",
            ),
            KbEntry(
                id = "recognition",
                title = "Music recognition",
                keywords = listOf("recognize", "recognition", "recognise", "identify", "shazam", "mic", "microphone", "which song", "kaun sa gana", "song name"),
                en = "Tap the mic button on the home screen and play the song near your phone. Melyvio listens and tells you which song it is.",
                hi = "Home screen par mic button dabao aur gaana phone ke paas bajao. Melyvio sunke bata dega ki kaun sa gaana hai.",
                action = AiAction.OPEN_RECOGNITION,
            ),
            KbEntry(
                id = "smart_mix",
                title = "Smart Mix",
                keywords = listOf("smart mix", "recommend", "recommendation", "suggest", "for you", "personal", "habits", "mere liye", "kuch bhi chalao", "mood", "play something", "surprise"),
                en = "Smart Mix learns from what you play, like and skip, and the time of day, then builds a queue just for you. Tap Play Smart Mix on the AI screen.",
                hi = "Smart Mix aap kya sunte, like aur skip karte ho aur din ka time dekhkar aapke liye queue banata hai. AI screen par Play Smart Mix dabao.",
                action = AiAction.PLAY_SMART_MIX,
            ),
            KbEntry(
                id = "sleep_timer",
                title = "Sleep timer",
                keywords = listOf("sleep timer", "sleep", "timer", "stop after", "band ho jaye", "so jao"),
                en = "Use the sleep timer in the player to stop the music after a set time. Music fades out gently at the end.",
                hi = "Player mein sleep timer se set time baad music band ho jata hai. Ant mein music dheere se fade ho jata hai.",
            ),
            KbEntry(
                id = "alarm",
                title = "Music alarm",
                keywords = listOf("alarm", "wake up", "wake", "jagao", "subah"),
                en = "Melyvio has a music alarm that wakes you up with a playlist or a random song. You can set it in the settings.",
                hi = "Melyvio mein music alarm hai jo playlist ya random gaane se jagata hai. Settings mein set kar sakte ho.",
                action = AiAction.OPEN_PLAYER_SETTINGS,
            ),
            KbEntry(
                id = "widgets",
                title = "Widgets",
                keywords = listOf("widget", "widgets", "home screen widget", "turntable"),
                en = "Melyvio has widgets for the player, a turntable look, your playlists and music recognition. Long-press your home screen and add them from the Widgets list.",
                hi = "Melyvio mein player, turntable, playlists aur music recognition ke widgets hain. Home screen par long-press karke Widgets list se add karo.",
            ),
            KbEntry(
                id = "android_auto",
                title = "Android Auto",
                keywords = listOf("android auto", "car", "gaadi", "auto"),
                en = "Melyvio works with Android Auto. Settings for it are under Android Auto in the settings.",
                hi = "Melyvio Android Auto ke saath chalta hai. Uski settings Settings mein Android Auto ke andar hain.",
                action = AiAction.OPEN_ANDROID_AUTO,
            ),
            KbEntry(
                id = "theme",
                title = "Theme and looks",
                keywords = listOf("theme", "dark", "dark mode", "black", "amoled", "dynamic color", "colour", "color", "glass", "appearance", "look", "design"),
                en = "In Settings, Appearance you can pick light, dark or pure black, dynamic colours, and the glass level of the bottom bar and floating buttons.",
                hi = "Settings, Appearance mein light, dark ya pure black, dynamic colours aur bottom bar tathaa floating buttons ka glass level chun sakte ho.",
                action = AiAction.OPEN_APPEARANCE,
            ),
            KbEntry(
                id = "update",
                title = "Updates",
                keywords = listOf("update", "updates", "new version", "version", "latest", "upgrade", "naya version", "release"),
                en = "Melyvio checks GitHub releases and tells you when a new version is out. First news is posted on the Telegram channel.",
                hi = "Melyvio GitHub releases check karta hai aur naya version aane par batata hai. Pehli khabar Telegram channel par aati hai.",
                action = AiAction.OPEN_UPDATER,
            ),
            KbEntry(
                id = "privacy",
                title = "Privacy",
                keywords = listOf("privacy", "private", "safe", "tracking", "data", "ads", "ad", "secure", "security"),
                en = "No login, no ads, no analytics. Your history stays on your phone and Android cloud backup is off. Only music requests and the update check use the internet.",
                hi = "Na login, na ads, na analytics. History phone mein hi rehti hai aur Android cloud backup band hai. Sirf music requests aur update check internet use karte hain.",
                action = AiAction.OPEN_PRIVACY,
            ),
            KbEntry(
                id = "playback_issue",
                title = "Song not playing",
                keywords = listOf("not playing", "wont play", "won't play", "not working", "error", "buffering", "loading", "stuck", "skip automatically", "nahi chal", "nahi bajta", "problem", "issue", "bug", "crash", "kaam nahi"),
                en = "If a song will not play, check your internet and try again. If it keeps failing, update the app. Still broken? Report it to the developer with what you did and your phone model.",
                hi = "Gaana nahi chal raha toh internet check karke dobara try karo. Phir bhi na chale toh app update karo. Tab bhi dikkat ho toh developer ko batao, kya kiya tha aur phone ka model sath mein likho.",
                action = AiAction.OPEN_CONNECT,
            ),
            KbEntry(
                id = "support",
                title = "Support the developer",
                keywords = listOf("support", "donate", "donation", "coffee", "buy me a coffee", "qr", "star", "github star", "help developer", "paise", "contribute", "contribution"),
                en = "If you like Melyvio, you can star the GitHub repo or open Settings, Buy me a coffee to support the developer. Pull requests are closed because it is a solo project.",
                hi = "Agar Melyvio pasand hai toh GitHub repo par star do ya Settings, Buy me a coffee se developer ko support karo. Ye solo project hai, isliye pull requests band hain.",
                action = AiAction.OPEN_DONATE,
            ),
            KbEntry(
                id = "contact",
                title = "Contact the developer",
                keywords = listOf("contact", "report", "report bug", "reach", "telegram", "channel", "suggestion", "feedback", "request", "complaint", "developer se", "dev se", "baat"),
                en = "Report bugs and share ideas on the Telegram channel t.me/rawxtremestudios. That is also where new versions are announced first.",
                hi = "Bugs aur ideas Telegram channel t.me/rawxtremestudios par bhejo. Naye versions ki pehli khabar bhi wahin milti hai.",
                action = AiAction.OPEN_CONNECT,
            ),
            KbEntry(
                id = "queue",
                title = "Queue and playback",
                keywords = listOf("queue", "next", "previous", "shuffle", "repeat", "autoplay", "radio", "start radio", "background"),
                en = "Open the queue from the player to reorder or remove songs. Start radio from a song's menu to keep similar songs coming. Playback continues in the background.",
                hi = "Player se queue kholke gaane aage-peeche ya hata sakte ho. Gaane ke menu se Start radio karo, milte-julte gaane chalte rahenge. Playback background mein bhi chalta hai.",
            ),
        )
}
