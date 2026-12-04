package com.compofelice.pupdoku.engine

import kotlin.math.abs

/**
 * Port of the iOS QueensGenerator, step for step and draw for draw, so the same (size, seed) yields
 * the same board on iOS and Android:
 *   1. backtrack a random valid placement (one per row/column, consecutive rows differ by >= 2);
 *   2. seed one region per puppy and grow regions until the board is partitioned;
 *   3. accept only a unique solution; past 200 placements, repair a layout instead.
 * Do not reorder RNG calls or collection iteration here: that would change every Daily Puzzle.
 */
class QueensGenerator(private val n: Int) {

    class Result(val n: Int, val regionOf: IntArray, val solutionCols: IntArray, val seed: ULong)

    fun generate(seed: ULong): Result {
        val rng = SeededRng(seed)
        var attempts = 0
        while (true) {
            attempts += 1
            val placement = makePlacement(rng)
            repeat(12) {
                val regions = growRegions(placement, rng)
                if (QueensSolver.countSolutions(n, regions, 2) == 1) return Result(n, regions, placement, seed)
            }
            if (attempts > 200) {
                val regions = growRegions(placement, rng)
                if (repairToUnique(regions, placement, rng) || attempts > 400) return Result(n, regions, placement, seed)
            }
        }
    }

    // region 3. Repair a layout until the intended solution is the only answer

    private fun repairToUnique(regionOf: IntArray, solution: IntArray, rng: SeededRng): Boolean {
        repeat(n * n) {
            val other = QueensSolver.solution(n, regionOf, solution) ?: return true
            val cells = (0 until n).filter { other[it] != solution[it] }.map { it * n + other[it] }.toMutableList()
            rng.shuffle(cells)
            var moved = false
            search@ for (cell in cells) {
                val from = regionOf[cell]
                val targets = mutableListOf<Int>()
                for (nb in neighbours(cell)) {
                    if (regionOf[nb] != from && !targets.contains(regionOf[nb])) targets.add(regionOf[nb])
                }
                rng.shuffle(targets)
                for (to in targets) {
                    regionOf[cell] = to
                    if (isContiguous(from, regionOf)) { moved = true; break@search }
                    regionOf[cell] = from
                }
            }
            if (moved) return@repeat

            // No clean move: cut, then regrow the orphaned piece into other regions.
            val cell = cells[0]
            val from = regionOf[cell]
            val targets = neighbours(cell).map { regionOf[it] }.filter { it != from }
            if (targets.isEmpty()) return@repeat
            regionOf[cell] = targets[(rng.next() % targets.size.toULong()).toInt()]
            val keep = component(from * n + solution[from], regionOf)
            val orphans = (0 until n * n).filter { regionOf[it] == from && it !in keep }.toMutableList()
            for (x in orphans) regionOf[x] = -1
            while (orphans.isNotEmpty()) {
                val frontier = mutableListOf<Pair<Int, Int>>()
                for (x in orphans) {
                    for (nb in neighbours(x)) {
                        if (regionOf[nb] != -1 && regionOf[nb] != from) frontier.add(x to regionOf[nb])
                    }
                }
                if (frontier.isEmpty()) return false
                val pick = frontier[(rng.next() % frontier.size.toULong()).toInt()]
                regionOf[pick.first] = pick.second
                orphans.removeAll { it == pick.first }
            }
        }
        return QueensSolver.solution(n, regionOf, solution) == null
    }

    private fun component(start: Int, regionOf: IntArray): Set<Int> {
        val region = regionOf[start]
        val seen = hashSetOf(start)
        val stack = ArrayDeque(listOf(start))
        while (stack.isNotEmpty()) {
            val cell = stack.removeLast()
            for (nb in neighbours(cell)) if (regionOf[nb] == region && seen.add(nb)) stack.addLast(nb)
        }
        return seen
    }

    private fun neighbours(cell: Int): List<Int> {
        val r = cell / n
        val c = cell % n
        val out = ArrayList<Int>(4)
        if (r > 0) out.add(cell - n)
        if (r < n - 1) out.add(cell + n)
        if (c > 0) out.add(cell - 1)
        if (c < n - 1) out.add(cell + 1)
        return out
    }

    private fun isContiguous(region: Int, regionOf: IntArray): Boolean {
        val members = (0 until n * n).filter { regionOf[it] == region }
        val start = members.firstOrNull() ?: return false
        return component(start, regionOf).size == members.size
    }

    // endregion

    // region 1. Valid placement

    private fun makePlacement(rng: SeededRng): IntArray {
        val cols = IntArray(n) { -1 }
        val used = BooleanArray(n)
        fun recurse(row: Int): Boolean {
            if (row == n) return true
            var candidates = (0 until n).filter { !used[it] }
            if (row > 0) candidates = candidates.filter { abs(it - cols[row - 1]) >= 2 }
            val shuffled = candidates.toMutableList()
            rng.shuffle(shuffled)
            for (c in shuffled) {
                cols[row] = c; used[c] = true
                if (recurse(row + 1)) return true
                used[c] = false; cols[row] = -1
            }
            return false
        }
        recurse(0)
        return cols
    }

    // endregion

    // region 2. Grow contiguous regions

    private fun growRegions(solution: IntArray, rng: SeededRng): IntArray {
        val regionOf = IntArray(n * n) { -1 }
        for (row in 0 until n) regionOf[row * n + solution[row]] = row
        var unassigned = n * n - n
        val dr = intArrayOf(-1, 1, 0, 0)
        val dc = intArrayOf(0, 0, -1, 1)
        val frontierCell = IntArray(n * n * 4)
        val frontierRegion = IntArray(n * n * 4)
        while (unassigned > 0) {
            var count = 0
            for (cell in 0 until n * n) {
                if (regionOf[cell] != -1) continue
                val r = cell / n
                val c = cell % n
                for (k in 0 until 4) {
                    val nr = r + dr[k]
                    val nc = c + dc[k]
                    if (nr < 0 || nr >= n || nc < 0 || nc >= n) continue
                    val region = regionOf[nr * n + nc]
                    if (region != -1) { frontierCell[count] = cell; frontierRegion[count] = region; count++ }
                }
            }
            if (count == 0) break
            val pick = (rng.next() % count.toULong()).toInt()
            regionOf[frontierCell[pick]] = frontierRegion[pick]
            unassigned -= 1
        }
        return regionOf
    }

    // endregion
}
