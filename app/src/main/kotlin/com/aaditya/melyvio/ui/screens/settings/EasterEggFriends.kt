/**
 * Melyvio Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.aaditya.melyvio.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import java.util.Locale

/** One friend of the developer who can open the Easter egg. */
data class EasterEggFriend(
    val id: String,
    val name: String,
    /** Any of these opens the Easter egg for this friend (upper / lower case does not matter). */
    val passwords: List<String>,
    val instagramUrl: String,
    val instagramHandle: String,
    /** The main thank-you message. */
    val message: String,
    /** Friendship lines that appear one after another. */
    val lines: List<String>,
)

/**
 * ---------------------------------------------------------------------------------------------
 *  EASTER EGG PASSWORDS
 *
 *  Change a password by editing the constants below. Give each friend only their own password:
 *  a password opens ONLY that friend's screen, and the "Best friends of developer" item in
 *  Settings then shows ONLY that friend's Instagram.
 *
 *  Note: Melyvio is open source, so anyone can read this file. If you want a really secret
 *  password, replace the values below with something only you and your friend know.
 * ---------------------------------------------------------------------------------------------
 */
object EasterEggFriends {
    private const val YAMAN_PASSWORD = "YAMAN"
    private const val ARYAN_PASSWORD = "ARYAN"
    private const val ARYAN_PASSWORD_ALTERNATE = "AARYAN"

    val yaman =
        EasterEggFriend(
            id = "yaman",
            name = "Yaman",
            passwords = listOf(YAMAN_PASSWORD),
            instagramUrl = "https://www.instagram.com/ammuuwiinss",
            instagramHandle = "@ammuuwiinss",
            message = "Thank you Yaman bhai, tu mera acha dost hai, toh tujhe app mein credit dena banta hai.",
            lines =
                listOf(
                    "Dosti woh rishta hai jo khoon ka nahi, dil ka hota hai.",
                    "Sachche dost zindagi ki sabse badi kamai hote hain.",
                    "Tere jaise dost ke saath har gaana aur bhi accha lagta hai.",
                    "Dost woh jo bina bole sab samajh jaye. Tu wahi hai.",
                    "Zindagi ki playlist mein tu hamesha favourite rahega.",
                ),
        )

    val aryan =
        EasterEggFriend(
            id = "aryan",
            name = "Aryan",
            passwords = listOf(ARYAN_PASSWORD, ARYAN_PASSWORD_ALTERNATE),
            instagramUrl = "https://www.instagram.com/ashhh.aryan",
            instagramHandle = "@ashhh.aryan",
            message = "Thank you Aryan bhai, tu mera acha dost hai, toh tujhe app mein credit dena banta hai.",
            lines =
                listOf(
                    "Achhe dost milna kismat ki baat hoti hai, aur meri kismat achhi hai.",
                    "Mushkil waqt mein jo saath khada rahe, wahi asli dost hota hai.",
                    "Teri dosti mere liye kisi bhi trophy se badi hai.",
                    "Door ho ya paas, dost hamesha dil ke paas rehta hai.",
                    "Tere bina meri story ka koi chapter poora nahi hota.",
                ),
        )

    val all: List<EasterEggFriend> = listOf(yaman, aryan)

    /** Returns the friend whose password matches, or null. */
    fun byPassword(input: String): EasterEggFriend? {
        val typed = input.trim().uppercase(Locale.ROOT)
        if (typed.isEmpty()) return null
        return all.firstOrNull { friend -> friend.passwords.any { it.uppercase(Locale.ROOT) == typed } }
    }

    fun byId(id: String?): EasterEggFriend? = all.firstOrNull { it.id == id }

    fun openInstagram(
        context: Context,
        friend: EasterEggFriend,
    ) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, friend.instagramUrl.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: ActivityNotFoundException) {
        }
    }
}
