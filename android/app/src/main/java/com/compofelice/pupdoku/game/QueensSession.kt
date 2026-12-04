package com.compofelice.pupdoku.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.compofelice.pupdoku.model.Difficulty
import com.compofelice.pupdoku.model.Puzzle
import com.compofelice.pupdoku.model.SavedProgress
import kotlin.math.abs

/** Cell states, same raw values as iOS: tap cycles empty -> ruled out -> puppy -> empty. */
object Cell { const val EMPTY = 0; const val MARKED = 1; const val PUPPY = 2 }

/** One live game: cell states, undo, conflicts, clock, hint/mistake counters. Port of iOS QueensSession. */
class QueensSession(val puzzle: Puzzle, resume: SavedProgress? = null) {
    val n = puzzle.n
    val difficulty: Difficulty get() = puzzle.level

    var states by mutableStateOf(
        resume?.states?.takeIf { it.size == n * n } ?: List(n * n) { Cell.EMPTY }
    ); private set
    var conflicts by mutableStateOf(emptySet<Int>()); private set
    var won by mutableStateOf(false); private set
    var elapsed by mutableStateOf(if (resume?.states?.size == n * n) resume.elapsed else 0.0); private set
    var mistakes by mutableIntStateOf(if (resume?.states?.size == n * n) resume.mistakes else 0); private set
    var hintsUsed by mutableIntStateOf(if (resume?.states?.size == n * n) resume.hintsUsed else 0); private set
    /** Last cell that just got a puppy (drives the pop + sparkle). */
    var lastPlaced by mutableStateOf<Int?>(null)
    /** Bumps on every placement so the same cell can re-trigger effects. */
    var placeTick by mutableIntStateOf(0); private set

    private val history = ArrayDeque<List<Int>>()
    private val solution = puzzle.solutionIndices
    var canUndo by mutableStateOf(false); private set

    val puppyCount get() = states.count { it == Cell.PUPPY }

    init { recompute() }

    fun cycle(flat: Int) {
        if (won) return
        pushHistory()
        val s = states.toMutableList()
        when (s[flat]) {
            Cell.EMPTY -> s[flat] = Cell.MARKED
            Cell.MARKED -> {
                s[flat] = Cell.PUPPY
                if (flat !in solution) mistakes += 1
                lastPlaced = flat; placeTick++
            }
            else -> s[flat] = Cell.EMPTY
        }
        states = s
        afterChange()
    }

    /** Places one correct puppy the player has not placed yet (top row first). */
    fun useHint(): Boolean {
        if (won) return false
        val flat = (0 until n).map { it * n + puzzle.solutionCols[it] }.firstOrNull { states[it] != Cell.PUPPY } ?: return false
        pushHistory()
        states = states.toMutableList().also { it[flat] = Cell.PUPPY }
        hintsUsed += 1
        lastPlaced = flat; placeTick++
        afterChange()
        return true
    }

    fun undo() {
        val prev = history.removeLastOrNull() ?: return
        states = prev
        canUndo = history.isNotEmpty()
        recompute()
    }

    fun clearBoard() {
        if (won || states.none { it != Cell.EMPTY }) return
        pushHistory()
        states = List(n * n) { Cell.EMPTY }
        recompute()
    }

    fun tick(seconds: Double = 1.0) { if (!won) elapsed += seconds }

    fun snapshot() = SavedProgress(puzzle, states, elapsed, mistakes, hintsUsed)

    private fun afterChange() {
        recompute()
        if (puppyCount == n && conflicts.isEmpty()) won = true
    }

    private fun recompute() { conflicts = computeConflicts() }

    /** Two puppies clash if they share a row, column or region, or touch (8-way). */
    private fun computeConflicts(): Set<Int> {
        val pups = states.indices.filter { states[it] == Cell.PUPPY }
        val bad = HashSet<Int>()
        for (a in pups.indices) for (b in a + 1 until pups.size) {
            val p = pups[a]; val q = pups[b]
            val pr = p / n; val pc = p % n; val qr = q / n; val qc = q % n
            val sameLine = pr == qr || pc == qc
            val sameRegion = puzzle.regionOf[p] == puzzle.regionOf[q]
            val touching = abs(pr - qr) <= 1 && abs(pc - qc) <= 1
            if (sameLine || sameRegion || touching) { bad.add(p); bad.add(q) }
        }
        return bad
    }

    private fun pushHistory() {
        history.addLast(states)
        while (history.size > 100) history.removeFirst()
        canUndo = true
    }
}
