package com.compofelice.pupdoku.model

import kotlinx.serialization.Serializable

/** In-progress board, for Continue. states: 0 empty, 1 ruled out, 2 puppy. */
@Serializable
data class SavedProgress(val puzzle: Puzzle, val states: List<Int>, val elapsed: Double, val mistakes: Int, val hintsUsed: Int)

/**
 * Everything the player has earned, one JSON file (Android Auto Backup carries it to a new phone).
 * Port of the iOS GameState with the same rules and numbers. Fields are vars on purpose: the store
 * copies the object, mutates the copy and publishes it, so Compose sees a new value every change.
 * kotlinx decoding fills missing keys from these defaults, so new fields never break old saves.
 */
@Serializable
data class GameState(
    var winsByDifficulty: Map<String, Int> = emptyMap(),
    var bestTimes: Map<String, Double> = emptyMap(),
    var totalWins: Int = 0,
    var totalHintsUsed: Int = 0,
    var totalMistakes: Int = 0,
    var perfectWins: Int = 0,
    var totalPlaySeconds: Double = 0.0,
    var dailyStreak: Int = 0,
    var longestDailyStreak: Int = 0,
    var lastDailyEpochDay: Int = 0,
    var removeAdsOwned: Boolean = false,
    var hasParadePass: Boolean = false,
    var hintBalance: Int = 3,
    var bones: Int = 0,
    var ownedThemes: Set<String> = setOf("classic"),
    var selectedTheme: String = "classic",
    var ownedEventPasses: Set<String> = emptySet(),
    var lastWinBones: Int = 0,
    var challengeDays: Map<String, List<Int>> = emptyMap(),
    var completedChallenges: Set<String> = emptySet(),
    var lastChallengeNote: String? = null,
    var unlockedAchievements: Set<String> = emptySet(),
    var soundOn: Boolean = true,
    var musicOn: Boolean = true,
    var hapticsOn: Boolean = true,
    var highlightConflicts: Boolean = true,
    var showTimer: Boolean = true,
    var showMistakeCounter: Boolean = true,
    var colorblindLabels: Boolean = false,
    var hasSeenOnboarding: Boolean = false,
    var savedGame: SavedProgress? = null,
    var starterPackApplied: Boolean = false,
) {
    fun wins(d: Difficulty) = winsByDifficulty[d.key] ?: 0
    fun isUnlocked(d: Difficulty): Boolean = d.previous?.let { wins(it) >= WINS_TO_UNLOCK_NEXT } ?: true
    fun winsUntilUnlock(d: Difficulty): Int = d.previous?.let { maxOf(0, WINS_TO_UNLOCK_NEXT - wins(it)) } ?: 0
    fun bestTime(d: Difficulty): Double? = bestTimes[d.key]

    /** Parade Pass or Remove Ads (incl. Starter Pack): no banners or interstitials. */
    val adFree get() = removeAdsOwned || hasParadePass

    fun challengeProgress(c: EventChallenge) = minOf(c.goal, (challengeDays[c.id] ?: emptyList()).toSet().size)
    fun isChallengeComplete(c: EventChallenge) = c.id in completedChallenges
    fun completedDaily(today: Int) = today == lastDailyEpochDay

    /** Records a solve; returns newly unlocked achievement ids. */
    fun recordWin(d: Difficulty, elapsed: Double, mistakes: Int, hintsUsed: Int, isDaily: Boolean, today: Int): List<String> {
        winsByDifficulty = winsByDifficulty + (d.key to wins(d) + 1)
        totalWins += 1
        totalMistakes += mistakes
        totalHintsUsed += hintsUsed
        totalPlaySeconds += elapsed
        if (mistakes == 0 && hintsUsed == 0) perfectWins += 1
        val prev = bestTimes[d.key]
        if (prev == null || elapsed < prev) bestTimes = bestTimes + (d.key to elapsed)

        val earned = bonesForWin(d, mistakes, hintsUsed, isDaily)
        bones += earned
        lastWinBones = earned
        lastChallengeNote = null
        if (isDaily) {
            recordDailyCompletion(today)
            recordChallengeDaily(today)
        }
        savedGame = null
        return evaluateAchievements()
    }

    private fun recordDailyCompletion(today: Int) {
        if (today == lastDailyEpochDay) return
        dailyStreak = if (today == lastDailyEpochDay + 1) dailyStreak + 1 else 1
        lastDailyEpochDay = today
        longestDailyStreak = maxOf(longestDailyStreak, dailyStreak)
    }

    private fun recordChallengeDaily(today: Int) {
        for (c in Challenges.all) {
            if (!c.isActive(today)) continue
            val days = (challengeDays[c.id] ?: emptyList()).toMutableSet()
            if (!days.add(today)) continue
            challengeDays = challengeDays + (c.id to days.sorted())
            val progress = minOf(c.goal, days.size)
            if (progress >= c.goal && !isChallengeComplete(c)) {
                completedChallenges = completedChallenges + c.id
                ownedThemes = ownedThemes + c.rewardThemeId
                bones += c.rewardBones
                lastWinBones += c.rewardBones
                lastChallengeNote = "${c.emoji} ${c.name} complete! ${Themes.theme(c.rewardThemeId).name} theme unlocked"
            } else if (!isChallengeComplete(c)) {
                lastChallengeNote = "${c.emoji} ${c.name}: $progress/${c.goal} Dailies"
            }
        }
    }

    fun expireDailyStreakIfStale(today: Int) {
        if (dailyStreak > 0 && today > lastDailyEpochDay + 1) dailyStreak = 0
    }

    fun evaluateAchievements(): List<String> {
        val newly = Achievements.all.filter { it.id !in unlockedAchievements && it.isEarned(this) }.map { it.id }
        unlockedAchievements = unlockedAchievements + newly
        return newly
    }

    companion object {
        const val WINS_TO_UNLOCK_NEXT = 3
        const val HINT_BONES_COST = 15

        /** Base 10..30 by size, +10 perfect, +15 Daily (same as iOS). */
        fun bonesForWin(d: Difficulty, mistakes: Int, hintsUsed: Int, isDaily: Boolean): Int {
            var b = 10 + d.raw * 5
            if (mistakes == 0 && hintsUsed == 0) b += 10
            if (isDaily) b += 15
            return b
        }
    }
}
