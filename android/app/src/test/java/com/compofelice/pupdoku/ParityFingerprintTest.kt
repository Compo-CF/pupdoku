package com.compofelice.pupdoku

import com.compofelice.pupdoku.engine.QueensSolver
import com.compofelice.pupdoku.model.DailyPuzzle
import com.compofelice.pupdoku.model.Difficulty
import com.compofelice.pupdoku.model.Puzzle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * Writes the same fingerprint lines as android/tools/parity/main.swift (the iOS engine). CI diffs the two,
 * so any drift between the Kotlin port and iOS fails the build. Also checks every board is uniquely solvable.
 */
class ParityFingerprintTest {
    private val seeds = listOf(0UL, 1UL, 2UL, 42UL, 12345UL, 0xDEADBEEFUL, 9_876_543_210UL, ULong.MAX_VALUE)

    private fun line(p: Puzzle) = "${p.regionOf.joinToString(",")} ${p.solutionCols.joinToString(",")}"

    @Test
    fun fingerprints() {
        val lines = mutableListOf<String>()
        for (d in Difficulty.entries) for (s in seeds) {
            val p = Puzzle.generate(d, s)
            assertUnique(p)
            lines += "gen ${d.raw} $s ${line(p)}"
        }
        for (day in 0L until 21L) {
            val date = LocalDate.of(2026, 12, 1).plusDays(day)
            val p = DailyPuzzle.puzzle(date)
            assertUnique(p)
            lines += "daily $date ${p.difficulty} ${p.seed.toULong()} ${line(p)}"
        }
        val out = File(System.getProperty("parity.out") ?: "build/parity-kotlin.txt")
        out.parentFile?.mkdirs()
        out.writeText(lines.joinToString("\n") + "\n")
    }

    @Test
    fun deterministic() {
        val a = Puzzle.generate(Difficulty.EXPERT, 777UL)
        val b = Puzzle.generate(Difficulty.EXPERT, 777UL)
        assertEquals(a, b)
    }

    @Test
    fun dailyWeekdayRule() {
        assertEquals(Difficulty.EASY, DailyPuzzle.difficulty(LocalDate.of(2026, 12, 5)))   // Saturday
        assertEquals(Difficulty.MEDIUM, DailyPuzzle.difficulty(LocalDate.of(2026, 12, 7))) // Monday
        assertEquals(Difficulty.HARD, DailyPuzzle.difficulty(LocalDate.of(2026, 12, 9)))   // Wednesday
    }

    private fun assertUnique(p: Puzzle) {
        val regions = p.regionOf.toIntArray()
        assertEquals(1, QueensSolver.countSolutions(p.n, regions, 2))
        val n = p.n
        val cols = p.solutionCols
        assertEquals(n, cols.toSet().size)
        assertEquals(n, cols.indices.map { regions[it * n + cols[it]] }.toSet().size)
        for (r in 1 until n) assertTrue(kotlin.math.abs(cols[r] - cols[r - 1]) >= 2)
    }
}
