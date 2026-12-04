package com.compofelice.pupdoku.model

import com.compofelice.pupdoku.engine.QueensGenerator
import com.compofelice.pupdoku.engine.SeededRng
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Board size is the difficulty: 5x5 "Puppy Pals" up to 9x9 "Full Kennel". Same ids as iOS. */
enum class Difficulty(val n: Int, val displayName: String, val subtitle: String, val emoji: String) {
    PUPPY(5, "Puppy", "Puppy Pals", "🐾"),
    EASY(6, "Easy", "Little Litter", "🦴"),
    MEDIUM(7, "Medium", "Growing Pack", "🎾"),
    HARD(8, "Hard", "Big Pack", "🏆"),
    EXPERT(9, "Expert", "Full Kennel", "👑");

    val raw get() = ordinal
    val sizeLabel get() = "$n × $n"
    /** The size that must be cleared first (null = always open). */
    val previous get() = if (ordinal == 0) null else entries[ordinal - 1]
    val next get() = entries.getOrNull(ordinal + 1)
    /** Best-time key, same as iOS PuzzleSpec.key. */
    val key get() = "$ordinal"

    companion object { fun of(raw: Int) = entries.getOrElse(raw) { PUPPY } }
}

/** An immutable board: N regions, unique solution. regionOf is row-major. Seed kept as raw 64-bit. */
@Serializable
data class Puzzle(val difficulty: Int, val seed: Long, val n: Int, val regionOf: List<Int>, val solutionCols: List<Int>) {
    val level get() = Difficulty.of(difficulty)
    val solutionIndices: Set<Int> get() = (0 until n).map { it * n + solutionCols[it] }.toSet()

    companion object {
        fun generate(difficulty: Difficulty, seed: ULong): Puzzle {
            val r = QueensGenerator(difficulty.n).generate(seed)
            return Puzzle(difficulty.raw, seed.toLong(), r.n, r.regionOf.toList(), r.solutionCols.toList())
        }
    }
}

/** UTC epoch day, the clock the Daily Puzzle, streaks and event challenges use (same as iOS). */
fun epochDayUtc(millis: Long = System.currentTimeMillis()): Int = Math.floorDiv(millis, 86_400_000L).toInt()

/** One board per UTC date, identical on iOS and Android. Weekends 6x6, Mon-Tue 7x7, Wed-Fri 8x8. */
object DailyPuzzle {
    fun date(millis: Long = System.currentTimeMillis()): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    fun difficulty(date: LocalDate): Difficulty = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> Difficulty.EASY
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY -> Difficulty.MEDIUM
        else -> Difficulty.HARD
    }

    fun seed(date: LocalDate): ULong = SeededRng.dailySeed(date.year, date.monthValue, date.dayOfMonth)

    fun puzzle(date: LocalDate): Puzzle = Puzzle.generate(difficulty(date), seed(date))

    fun label(date: LocalDate) = "Daily · ${difficulty(date).displayName}"
}
