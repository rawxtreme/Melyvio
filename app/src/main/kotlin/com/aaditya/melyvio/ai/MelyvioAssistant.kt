/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ai

import java.text.Normalizer
import java.util.Locale

/** A short summary of the user's own listening, worked out on the phone. */
data class HabitSummary(
    val topArtist: String? = null,
    val topSong: String? = null,
    val minutesThisWeek: Int = 0,
    val streakDays: Int = 0,
    val totalPlays: Int = 0,
)

data class AiReply(
    val text: String,
    val action: AiAction? = null,
    val actionLabel: String? = null,
    val hindi: Boolean = false,
    val onTopic: Boolean = true,
)

/**
 * Melyvio's small local assistant. It runs fully on the phone (no internet, no server).
 *
 *  - It only talks about Melyvio and the user's own listening. Everything else is politely declined.
 *  - It understands English and Hinglish, small typos and different spellings.
 *  - It answers from [MelyvioKnowledge] and, for questions about the user's habits, from [HabitSummary].
 */
object MelyvioAssistant {
    const val MAX_WORDS = 100

    fun wordCount(text: String): Int = text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

    fun footer(hindi: Boolean): String =
        if (hindi) {
            "Galti mile toh developer ko Telegram (t.me/rawxtremestudios) par report karo, wo theek kar dega."
        } else {
            "Spotted a mistake? Report it to the developer on Telegram (t.me/rawxtremestudios) and he will fix it."
        }

    fun actionLabel(
        action: AiAction,
        hindi: Boolean,
    ): String =
        when (action) {
            AiAction.PLAY_SMART_MIX -> if (hindi) "Smart Mix chalao" else "Play Smart Mix"
            AiAction.OPEN_EQUALIZER -> if (hindi) "Equalizer kholo" else "Open Equalizer"
            AiAction.OPEN_PLAYER_SETTINGS -> if (hindi) "Player settings kholo" else "Open player settings"
            AiAction.OPEN_APPEARANCE -> if (hindi) "Appearance kholo" else "Open Appearance"
            AiAction.OPEN_PRIVACY -> if (hindi) "Privacy kholo" else "Open Privacy"
            AiAction.OPEN_STORAGE -> if (hindi) "Storage kholo" else "Open Storage"
            AiAction.OPEN_MUSIC_DNA -> if (hindi) "Music DNA kholo" else "Open Music DNA"
            AiAction.OPEN_WRAPPED -> if (hindi) "Wrapped kholo" else "Open Wrapped"
            AiAction.OPEN_STATS -> if (hindi) "Stats kholo" else "Open Stats"
            AiAction.OPEN_HISTORY -> if (hindi) "History kholo" else "Open History"
            AiAction.OPEN_RECOGNITION -> if (hindi) "Gaana pehchano" else "Recognize a song"
            AiAction.OPEN_DONATE -> if (hindi) "Support kholo" else "Open Support"
            AiAction.OPEN_CONNECT -> if (hindi) "Developer se judo" else "Connect with developer"
            AiAction.OPEN_UPDATER -> if (hindi) "Updates kholo" else "Open Updates"
            AiAction.OPEN_ANDROID_AUTO -> if (hindi) "Android Auto kholo" else "Open Android Auto"
        }

    fun welcome(hindi: Boolean): String =
        if (hindi) {
            "Namaste! Main Melyvio AI hoon. Mujhse Melyvio ke features, settings, problems ya apni listening habits ke baare mein pucho. Main sirf Melyvio ki baat karta hoon."
        } else {
            "Hi! I'm Melyvio AI. Ask me about Melyvio's features, settings, problems or your own listening habits. I only talk about Melyvio."
        }

    fun suggestions(hindi: Boolean): List<String> =
        if (hindi) {
            listOf(
                "Bluetooth speaker par awaz kam kyun hai?",
                "Playlist ko pin kaise karu?",
                "Audio booster kaise use karu?",
                "Mera top artist kaun hai?",
            )
        } else {
            listOf(
                "Why is Bluetooth speaker volume low?",
                "How do I pin a playlist?",
                "How does the audio booster work?",
                "Who is my top artist?",
            )
        }

    // ---------------------------------------------------------------------------------------------

    fun reply(
        question: String,
        habits: HabitSummary?,
    ): AiReply {
        val hindi = looksHinglish(question)
        if (wordCount(question) > MAX_WORDS) {
            return AiReply(
                text = if (hindi) "Sawal $MAX_WORDS shabdon se chhota rakho, please." else "Please keep your question under $MAX_WORDS words.",
                hindi = hindi,
            )
        }

        val normalized = normalize(question)
        val tokens = normalized.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return AiReply(welcome(hindi), hindi = hindi)
        val tokenSet = tokens.toSet()

        // Small talk
        if (tokenSet.any { it in GREETINGS } && tokens.size <= 3) return AiReply(welcome(hindi), hindi = hindi)
        if (tokenSet.any { it in THANKS } && tokens.size <= 4) {
            return AiReply(
                if (hindi) "Koi baat nahi! Aur kuch Melyvio ke baare mein puchna ho toh bolo." else "You're welcome! Ask me anything else about Melyvio.",
                hindi = hindi,
            )
        }
        if (containsPhrase(normalized, "who are you") || containsPhrase(normalized, "tum kaun") ||
            containsPhrase(normalized, "tu kaun") || containsPhrase(normalized, "aap kaun") || containsPhrase(normalized, "what can you do") ||
            containsPhrase(normalized, "kya kar sakte") || containsPhrase(normalized, "kya kar sakta")
        ) {
            return AiReply(
                if (hindi) {
                    "Main Melyvio AI hoon, app ke andar chalne wala local assistant. Features aur settings samjhata hoon, problems mein madad karta hoon, aur aapki listening ke hisaab se Smart Mix banata hoon. Sab kuch phone par hi hota hai."
                } else {
                    "I'm Melyvio AI, a local assistant that lives inside the app. I explain features and settings, help with problems, and build a Smart Mix from your listening. Everything happens on your phone."
                },
                action = AiAction.PLAY_SMART_MIX,
                actionLabel = actionLabel(AiAction.PLAY_SMART_MIX, hindi),
                hindi = hindi,
            )
        }

        // Questions about the user's own habits
        habitReply(tokenSet, normalized, hindi, habits)?.let { return it }

        // Topic matching
        val scored = score(tokens, normalized)
        val best = scored.firstOrNull()
        val offTopicAsk = tokenSet.any { it in OFF_TOPIC_WORDS }
        val hasDomain = tokens.any { stem(it) in domainStems }

        if (best != null && best.second >= MIN_SCORE && !(offTopicAsk && best.second < STRONG_SCORE)) {
            val entry = best.first
            var text = if (hindi) entry.hi else entry.en
            if (entry.id == "smart_mix" && habits != null && habits.topArtist != null) {
                text +=
                    if (hindi) " Abhi aap sabse zyada ${habits.topArtist} sun rahe ho." else " Lately you listen to ${habits.topArtist} the most."
            }
            return AiReply(
                text = text,
                action = entry.action,
                actionLabel = entry.action?.let { actionLabel(it, hindi) },
                hindi = hindi,
            )
        }

        if (!hasDomain || offTopicAsk) {
            return AiReply(
                text =
                    if (hindi) {
                        "Main sirf Melyvio ke baare mein madad kar sakta hoon: features, settings, problems aur aapki listening. Isi bare mein kuch pucho."
                    } else {
                        "I can only help with Melyvio: its features, settings, problems and your listening. Ask me something about that."
                    },
                hindi = hindi,
                onTopic = false,
            )
        }

        // About Melyvio, but we do not know that answer yet
        val hints = scored.take(3).filter { it.second > 0.5 }.map { it.first.title }
        val text =
            if (hindi) {
                "Iska pakka jawab mere paas abhi nahi hai." +
                    (if (hints.isNotEmpty()) " Shayad ye madad kare: ${hints.joinToString(", ")}." else "") +
                    " Developer ko Telegram par bata do, wo ise jodd dega."
            } else {
                "I don't have a sure answer for that yet." +
                    (if (hints.isNotEmpty()) " These topics may help: ${hints.joinToString(", ")}." else "") +
                    " Tell the developer on Telegram and he will add it."
            }
        return AiReply(
            text = text,
            action = AiAction.OPEN_CONNECT,
            actionLabel = actionLabel(AiAction.OPEN_CONNECT, hindi),
            hindi = hindi,
        )
    }

    // ---------------------------------------------------------------------------------------------

    private fun habitReply(
        tokens: Set<String>,
        normalized: String,
        hindi: Boolean,
        habits: HabitSummary?,
    ): AiReply? {
        val asksMine =
            tokens.any { it in MINE_WORDS } || containsPhrase(normalized, "my") || containsPhrase(normalized, "most played")
        val artistWord = tokens.any { it in setOf("artist", "artists", "singer", "gayak", "kalakar") }
        val songWord = tokens.any { it in setOf("song", "songs", "gana", "gaana", "gane", "gaane", "track") }
        val topWord =
            tokens.any { it in setOf("top", "favourite", "favorite", "fav", "most", "zyada", "jyada", "sabse", "best", "pasandida") }
        val streakWord = tokens.any { it in setOf("streak", "consecutive") } || containsPhrase(normalized, "lagatar") || containsPhrase(normalized, "in a row")
        val timeWord =
            tokens.any { it in setOf("minutes", "minute", "hours", "hour", "ghante", "ghanta", "time", "kitna", "how", "long") } &&
                tokens.any { it in setOf("listened", "listen", "listening", "suna", "sune", "sunna", "week", "hafte") }
        val summaryWord = containsPhrase(normalized, "my habits") || containsPhrase(normalized, "my stats") || containsPhrase(normalized, "meri habit") || containsPhrase(normalized, "meri listening")

        fun needMore(): AiReply =
            AiReply(
                if (hindi) "Abhi mere paas itna data nahi hai. Thode gaane sunke dobara pucho." else "I don't have enough listening data yet. Play a few songs and ask again.",
                hindi = hindi,
            )

        if (streakWord) {
            val days = habits?.streakDays ?: 0
            if (habits == null || habits.totalPlays == 0) return needMore()
            return AiReply(
                if (hindi) "Aap lagatar $days din se gaane sun rahe ho." else "You've listened $days day${if (days == 1) "" else "s"} in a row.",
                action = AiAction.OPEN_STATS,
                actionLabel = actionLabel(AiAction.OPEN_STATS, hindi),
                hindi = hindi,
            )
        }
        if (artistWord && topWord && !tokens.contains("how")) {
            val name = habits?.topArtist ?: return needMore()
            return AiReply(
                if (hindi) "Aapka sabse zyada suna gaya artist $name hai." else "Your most played artist is $name.",
                action = AiAction.OPEN_MUSIC_DNA,
                actionLabel = actionLabel(AiAction.OPEN_MUSIC_DNA, hindi),
                hindi = hindi,
            )
        }
        if (songWord && topWord && asksMine) {
            val name = habits?.topSong ?: return needMore()
            return AiReply(
                if (hindi) "Aapka sabse zyada suna gaya gaana \"$name\" hai." else "Your most played song is \"$name\".",
                action = AiAction.OPEN_STATS,
                actionLabel = actionLabel(AiAction.OPEN_STATS, hindi),
                hindi = hindi,
            )
        }
        if (timeWord) {
            if (habits == null || habits.totalPlays == 0) return needMore()
            val m = habits.minutesThisWeek
            val h = m / 60
            val rest = m % 60
            val pretty = if (h > 0) "$h h $rest min" else "$m min"
            return AiReply(
                if (hindi) "Is hafte aapne lagbhag $pretty gaane sune." else "This week you listened for about $pretty.",
                action = AiAction.OPEN_MUSIC_DNA,
                actionLabel = actionLabel(AiAction.OPEN_MUSIC_DNA, hindi),
                hindi = hindi,
            )
        }
        if (summaryWord) {
            if (habits == null || habits.totalPlays == 0) return needMore()
            val parts = mutableListOf<String>()
            habits.topArtist?.let { parts += if (hindi) "top artist $it" else "top artist $it" }
            habits.topSong?.let { parts += if (hindi) "top gaana \"$it\"" else "top song \"$it\"" }
            parts += if (hindi) "${habits.minutesThisWeek} min is hafte" else "${habits.minutesThisWeek} min this week"
            parts += if (hindi) "${habits.streakDays} din ki streak" else "${habits.streakDays}-day streak"
            return AiReply(
                (if (hindi) "Aapki listening: " else "Your listening: ") + parts.joinToString(", ") + ".",
                action = AiAction.OPEN_MUSIC_DNA,
                actionLabel = actionLabel(AiAction.OPEN_MUSIC_DNA, hindi),
                hindi = hindi,
            )
        }
        return null
    }

    private fun score(
        tokens: List<String>,
        normalized: String,
    ): List<Pair<KbEntry, Double>> {
        val tokenStems = tokens.map { stem(it) }
        return MelyvioKnowledge.entries
            .map { entry ->
                var total = 0.0
                for (keyword in entry.keywords) {
                    val k = normalize(keyword)
                    if (k.isEmpty()) continue
                    if (k.contains(' ')) {
                        if (containsPhrase(normalized, k)) total += 3.0 * k.split(' ').size
                    } else {
                        val ks = stem(k)
                        var best = 0.0
                        for ((i, t) in tokens.withIndex()) {
                            val v =
                                when {
                                    t == k -> 2.0
                                    tokenStems[i] == ks -> 1.8
                                    k.length >= 5 && t.length >= 5 && editDistance(t, k) <= (if (k.length >= 8) 2 else 1) -> 1.2
                                    else -> 0.0
                                }
                            if (v > best) best = v
                        }
                        total += best
                    }
                }
                entry to total
            }.filter { it.second > 0 }
            .sortedByDescending { it.second }
    }

    // --- text helpers -----------------------------------------------------------------------------

    private val domainStems: Set<String> by lazy { MelyvioKnowledge.domainWords.map { stem(it) }.toSet() }

    private fun looksHinglish(text: String): Boolean {
        val tokens = normalize(text).split(' ').filter { it.isNotEmpty() }
        if (text.any { it in '\u0900'..'\u097F' }) return true
        return tokens.count { it in HINGLISH_MARKERS } >= 1
    }

    private fun normalize(text: String): String {
        val lower = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val cleaned = lower.replace(Regex("[^a-z0-9\\u0900-\\u097F ]"), " ").replace(Regex("\\s+"), " ").trim()
        return cleaned.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { canon(it) }
    }

    /** Different spellings of the same word become one (very common in Hinglish). */
    private fun canon(token: String): String =
        when (token) {
            "awaaz", "aawaz", "avaz", "awaj", "avaaz" -> "awaz"
            "nhi", "nai", "nahin", "nahii" -> "nahi"
            "kr", "kre", "kro" -> "kar"
            "kese", "kaisay", "kaisey" -> "kaise"
            "ky", "kyaa" -> "kya"
            "gaana" -> "gana"
            "gaane" -> "gane"
            "bluetoth", "blutooth", "bluetooh" -> "bluetooth"
            "notifications" -> "notification"
            "plylist", "playlst" -> "playlist"
            else -> token
        }

    private fun stem(word: String): String {
        var w = word
        for (suffix in listOf("ing", "ed", "es", "s")) {
            if (w.length > suffix.length + 3 && w.endsWith(suffix)) {
                w = w.removeSuffix(suffix)
                break
            }
        }
        return w
    }

    private fun containsPhrase(
        normalized: String,
        phrase: String,
    ): Boolean = " $normalized ".contains(" ${normalize(phrase)} ")

    private fun editDistance(
        a: String,
        b: String,
    ): Int {
        if (kotlin.math.abs(a.length - b.length) > 2) return 3
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = temp
            }
        }
        return dp[b.length]
    }

    private const val MIN_SCORE = 2.0
    private const val STRONG_SCORE = 5.0

    private val GREETINGS = setOf("hi", "hello", "hey", "hii", "hiii", "namaste", "namaskar", "hola", "yo", "sup")
    private val THANKS = setOf("thanks", "thank", "thx", "shukriya", "dhanyavad", "dhanyawad")
    private val MINE_WORDS = setOf("my", "mera", "meri", "mere", "mujhe", "mine", "me")

    private val OFF_TOPIC_WORDS =
        setOf(
            "weather", "mausam", "joke", "poem", "poetry", "essay", "story", "kahani", "recipe", "homework", "math", "maths",
            "politics", "election", "cricket", "football", "movie", "movies", "stock", "stocks", "bitcoin", "crypto",
            "president", "minister", "capital", "translate", "translation", "python", "java", "kotlin", "javascript", "code",
            "coding", "program", "hack", "hacking", "password", "girlfriend", "boyfriend", "love", "dating", "medicine",
            "doctor", "lawyer", "exam", "news", "chatgpt", "gemini", "openai",
        )

    private val HINGLISH_MARKERS =
        setOf(
            "kya", "kaise", "kyu", "kyun", "nahi", "hai", "hain", "kar", "karo", "karna", "karu", "mujhe", "mera", "meri",
            "mere", "aap", "tum", "gana", "gane", "awaz", "chalao", "batao", "bata", "raha", "rahi", "rha", "rhi", "mein",
            "kaun", "kitna", "kab", "kahan", "ko", "se", "bhi", "aur", "toh", "tu", "ap", "hota", "hoti", "sakta", "sakte",
            "zyada", "jyada", "sabse", "kam", "dheere", "tez", "band", "chalu", "wala", "wali", "liye", "pe", "par",
        )
}
