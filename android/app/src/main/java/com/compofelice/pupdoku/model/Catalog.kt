package com.compofelice.pupdoku.model

/** A painted puppy. Each region shows its own breed; code is the colorblind label. */
data class Breed(val name: String, val asset: String, val code: String)

object Breeds {
    val all = listOf(
        Breed("Corgi", "breed_corgi", "Co"), Breed("Husky", "breed_husky", "Hu"), Breed("Pug", "breed_pug", "Pu"),
        Breed("Dalmatian", "breed_dalmatian", "Da"), Breed("Golden", "breed_golden", "Go"), Breed("Shiba", "breed_shiba", "Sh"),
        Breed("Beagle", "breed_beagle", "Be"), Breed("Poodle", "breed_poodle", "Po"), Breed("Dachshund", "breed_dachshund", "Dx"),
    )
    fun forRegion(i: Int) = all[i % all.size]
}

/** A board colour theme (9 region fills). Same ids, prices and colours as iOS. */
data class BoardTheme(
    val id: String, val name: String, val priceBones: Int, val eventPassId: String?, val hexes: List<Long>,
    val challengeId: String? = null, val costumeId: String? = null,
)

object Themes {
    val all = listOf(
        BoardTheme("classic", "Classic", 0, null, listOf(0xF6C9A8, 0xA8D8EA, 0xC7E9B0, 0xF7B7C6, 0xF9E1A8, 0xC9B8E8, 0xA8E6CF, 0xFFD3B6, 0xD6C3A5)),
        BoardTheme("midnight", "Midnight", 500, null, listOf(0x5B6BA8, 0x4E8FA6, 0x5AA574, 0xB0668A, 0xC6A24E, 0x7A5FA6, 0x4FA58C, 0xC07A4E, 0x6E6152)),
        BoardTheme("pastel", "Pastel Dream", 500, null, listOf(0xFBD3D8, 0xD7E9FB, 0xE4F5D0, 0xFCE7C8, 0xE9DBF7, 0xD2F1EC, 0xFBE0EF, 0xE7EAF6, 0xF3E6D0)),
        BoardTheme("neon", "Neon Pups", 800, null, listOf(0xFF7BAC, 0x4DE1E6, 0xB5FF5A, 0xFFD23F, 0x9B6BFF, 0x4DFFB0, 0xFF9F45, 0x5AC8FF, 0xFF6B6B)),
        BoardTheme("autumn", "Autumn Walk", 500, null, listOf(0xE8A15A, 0xC97B4A, 0xD9B36B, 0xB5654A, 0xE0C067, 0x8C6D46, 0xC08552, 0xA7683F, 0xD89A5B)),
        BoardTheme("spooky", "Spooky", 0, "eventpass.spooky2026", listOf(0x6B4E9E, 0xE58A3C, 0x3E3A5C, 0x8C5AA8, 0xC0873C, 0x5A4E7A, 0xA05AC0, 0xD06A2C, 0x4A4460)),
        BoardTheme("winter", "Winter", 0, "eventpass.winter2026", listOf(0xBFE3F5, 0xE7F1FA, 0x9FC8E8, 0xD64F4F, 0xCFE8F0, 0x8FB8D8, 0xEAF4FB, 0x5FA0C8, 0xD9EAF4)),
        BoardTheme("confetti", "New Year Confetti", 0, null, listOf(0xF7C948, 0x7FB8F0, 0xF49AC1, 0x8EDB9E, 0xB79CF2, 0xFFB36B, 0x6FD3D1, 0xF27B7B, 0xE9D8A6),
            challengeId = "challenge.newyear2027", costumeId = "newyear"),
        BoardTheme("puppylove", "Puppy Love", 0, null, listOf(0xF7A8B8, 0xFBD3DC, 0xE8586E, 0xF9C6A8, 0xD98FC0, 0xFFE1E8, 0xC7466A, 0xF4B6C9, 0xFADADD),
            challengeId = "challenge.puppylove2027", costumeId = "valentine"),
    )

    fun theme(id: String) = all.firstOrNull { it.id == id } ?: all[0]
    /** Costume drawn on pups for a theme: its own, else its Event Pass costume. */
    fun costumeFor(themeId: String): String? = theme(themeId).costumeId ?: EventPasses.all.firstOrNull { it.themeId == themeId }?.costumeId
}

/** Seasonal pass: unlocks a theme + costume. Buyable on Play or with Bones. id = the iOS short id. */
data class EventPass(val id: String, val productId: String, val name: String, val emoji: String, val themeId: String, val costumeId: String, val bonesPrice: Int)

object EventPasses {
    val all = listOf(
        EventPass("eventpass.spooky2026", "eventpass_spooky2026", "Spooky Pass 2026", "🎃", "spooky", "spooky", 2000),
        EventPass("eventpass.winter2026", "eventpass_winter2026", "Winter Pass 2026", "❄️", "winter", "winter", 2000),
    )
    fun pass(id: String) = all.firstOrNull { it.id == id }
    fun byProduct(productId: String) = all.firstOrNull { it.productId == productId }
}

/** Free date-gated Daily challenge (iOS In-App Events). Windows are UTC epoch days, end exclusive. */
data class EventChallenge(
    val id: String, val name: String, val emoji: String, val startEpochDay: Int, val endEpochDay: Int, val goal: Int,
    val rewardThemeId: String, val rewardCostumeId: String, val rewardBones: Int, val deepLinkHost: String,
    val dateLabel: String, val shortLabel: String, val costumeLabel: String, val blurb: String,
) {
    fun isActive(today: Int) = today in startEpochDay until endEpochDay
    fun isUpcoming(today: Int) = today < startEpochDay
    fun daysLeft(today: Int) = maxOf(0, endEpochDay - maxOf(today, startEpochDay))
    val startLabel get() = dateLabel.substringBefore(" - ")
}

object Challenges {
    val newYear2027 = EventChallenge("challenge.newyear2027", "New Year Pup Challenge", "🎉", 20822, 20850, 10,
        "confetti", "newyear", 300, "newyear", "Jan 4 - Jan 31", "Jan Challenge", "party-hat puppies", "Ring in the new year with the pack.")
    val puppyLove2027 = EventChallenge("challenge.puppylove2027", "Puppy Love Challenge", "💕", 20850, 20878, 10,
        "puppylove", "valentine", 300, "puppylove", "Feb 1 - Feb 28", "Feb Challenge", "heart-headband puppies", "Share the love with the pack this February.")
    val all = listOf(newYear2027, puppyLove2027)
    fun challenge(id: String) = all.firstOrNull { it.id == id }
    fun featured(today: Int) = all.firstOrNull { it.isActive(today) } ?: all.firstOrNull { it.isUpcoming(today) }
}

/** Achievements: same ids and rules as iOS (Game Center ids; Play Games later). */
class Achievement(val id: String, val title: String, val detail: String, val emoji: String, val isEarned: (GameState) -> Boolean)

object Achievements {
    val all = listOf(
        Achievement("first_win", "First Best Friend", "Solve your very first board.", "🐶") { it.totalWins >= 1 },
        Achievement("unlock_six", "Growing Pack", "Unlock the 7 × 7 boards.", "🐕") { it.isUnlocked(Difficulty.MEDIUM) },
        Achievement("unlock_nine", "Full Kennel", "Unlock the 9 × 9 boards.", "🐺") { it.isUnlocked(Difficulty.EXPERT) },
        Achievement("wins_10", "Regular at the Park", "Solve 10 boards.", "🌳") { it.totalWins >= 10 },
        Achievement("perfect_5", "Flawless Fetch", "Solve 5 boards with no mistakes and no hints.", "🎾") { it.perfectWins >= 5 },
        Achievement("nine_hard", "Top Dog", "Solve a 9 × 9 (Expert) board.", "🏆") { it.wins(Difficulty.EXPERT) >= 1 },
        Achievement("zoomies", "Zoomies", "Solve a 9 × 9 in under 5 minutes.", "💨") { (it.bestTimes[Difficulty.EXPERT.key] ?: Double.MAX_VALUE) < 300 },
        Achievement("daily_7", "Week of Walkies", "Keep a 7-day Daily Puzzle streak.", "🦴") { it.longestDailyStreak >= 7 },
        Achievement("daily_30", "Loyal Companion", "Keep a 30-day Daily Puzzle streak.", "❤️") { it.longestDailyStreak >= 30 },
        Achievement("wins_50", "Pack Leader", "Solve 50 boards.", "👑") { it.totalWins >= 50 },
    )
    fun achievement(id: String) = all.firstOrNull { it.id == id }
}
