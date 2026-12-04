package com.compofelice.pupdoku.engine

import kotlin.math.abs

/**
 * Port of the iOS QueensSolver: one puppy per row, column and region, none touching (diagonals too).
 * One puppy per row with distinct columns means only consecutive rows can touch, so checking
 * abs(col - prevCol) >= 2 against the previous row is enough. Search order matches iOS exactly.
 */
object QueensSolver {

    /** Counts solutions, stopping at [limit]. Unique = 1 with limit 2. */
    fun countSolutions(n: Int, regionOf: IntArray, limit: Int = 2): Int {
        val usedCols = BooleanArray(n)
        val usedRegions = BooleanArray(n)
        var count = 0
        fun recurse(row: Int, prevCol: Int): Boolean {
            if (row == n) { count += 1; return count >= limit }
            for (col in 0 until n) {
                if (usedCols[col]) continue
                if (row > 0 && abs(col - prevCol) < 2) continue
                val region = regionOf[row * n + col]
                if (usedRegions[region]) continue
                usedCols[col] = true; usedRegions[region] = true
                if (recurse(row + 1, col)) { usedCols[col] = false; usedRegions[region] = false; return true }
                usedCols[col] = false; usedRegions[region] = false
            }
            return false
        }
        recurse(0, -5)
        return count
    }

    /** Any solution whose columns differ from [otherThan], or null if it is the only one. */
    fun solution(n: Int, regionOf: IntArray, otherThan: IntArray): IntArray? {
        val usedCols = BooleanArray(n)
        val usedRegions = BooleanArray(n)
        val cols = IntArray(n)
        fun recurse(row: Int, prevCol: Int): Boolean {
            if (row == n) return !cols.contentEquals(otherThan)
            for (col in 0 until n) {
                if (usedCols[col]) continue
                if (row > 0 && abs(col - prevCol) < 2) continue
                val region = regionOf[row * n + col]
                if (usedRegions[region]) continue
                usedCols[col] = true; usedRegions[region] = true; cols[row] = col
                if (recurse(row + 1, col)) return true
                usedCols[col] = false; usedRegions[region] = false
            }
            return false
        }
        return if (recurse(0, -5)) cols else null
    }

    /** Per-row solution columns, or null if unsolvable. */
    fun solve(n: Int, regionOf: IntArray): IntArray? {
        val usedCols = BooleanArray(n)
        val usedRegions = BooleanArray(n)
        val cols = IntArray(n)
        fun recurse(row: Int, prevCol: Int): Boolean {
            if (row == n) return true
            for (col in 0 until n) {
                if (usedCols[col]) continue
                if (row > 0 && abs(col - prevCol) < 2) continue
                val region = regionOf[row * n + col]
                if (usedRegions[region]) continue
                usedCols[col] = true; usedRegions[region] = true; cols[row] = col
                if (recurse(row + 1, col)) return true
                usedCols[col] = false; usedRegions[region] = false
            }
            return false
        }
        return if (recurse(0, -5)) cols else null
    }
}
