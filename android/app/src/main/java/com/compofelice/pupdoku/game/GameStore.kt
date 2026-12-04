package com.compofelice.pupdoku.game

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.compofelice.pupdoku.model.BoardTheme
import com.compofelice.pupdoku.model.DailyPuzzle
import com.compofelice.pupdoku.model.Difficulty
import com.compofelice.pupdoku.model.EventPass
import com.compofelice.pupdoku.model.EventPasses
import com.compofelice.pupdoku.model.GameState
import com.compofelice.pupdoku.model.Puzzle
import com.compofelice.pupdoku.model.epochDayUtc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.random.Random

/**
 * App coordinator, port of the iOS GameStore: owns the saved GameState, the live session, the Bones
 * economy and entitlements. Every change goes through [mutate], which copies, edits, publishes, saves.
 */
class GameStore(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)

    var state by mutableStateOf(load()); private set
    var session by mutableStateOf<QueensSession?>(null); private set
    var isDaily by mutableStateOf(false); private set
    var lastUnlocked by mutableStateOf<List<String>>(emptyList()); private set

    fun mutate(block: GameState.() -> Unit) {
        val next = state.copy().apply(block)
        state = next
        save(next)
    }

    fun applyLaunch() = mutate { expireDailyStreakIfStale(epochDayUtc()) }

    val savedGameLabel get() = state.savedGame?.puzzle?.level?.let { "${it.sizeLabel} · ${it.displayName}" }

    // region Starting games

    suspend fun startNewGame(d: Difficulty) {
        isDaily = false
        mutate { savedGame = null }
        val seed = Random.nextLong().toULong().let { if (it == 0UL) 1UL else it }
        val puzzle = withContext(Dispatchers.Default) { Puzzle.generate(d, seed) }
        session = QueensSession(puzzle)
    }

    suspend fun startDaily() {
        isDaily = true
        val date = DailyPuzzle.date()
        val saved = state.savedGame
        val seed = DailyPuzzle.seed(date).toLong()
        session = if (saved != null && saved.puzzle.seed == seed && saved.puzzle.difficulty == DailyPuzzle.difficulty(date).raw) {
            QueensSession(saved.puzzle, saved)
        } else {
            QueensSession(withContext(Dispatchers.Default) { DailyPuzzle.puzzle(date) })
        }
    }

    /** Screenshot/demo mode: a fixed-seed board. */
    fun startDemoGame(d: Difficulty, seed: ULong) {
        isDaily = false
        session = QueensSession(Puzzle.generate(d, seed))
    }

    fun resumeSavedGame() {
        val saved = state.savedGame ?: return
        val today = DailyPuzzle.date()
        // A stashed Daily stays a Daily (streak + challenge credit) if it is still today's board.
        isDaily = saved.puzzle.seed == DailyPuzzle.seed(today).toLong() && saved.puzzle.difficulty == DailyPuzzle.difficulty(today).raw
        session = QueensSession(saved.puzzle, saved)
    }

    fun stashCurrentGame() {
        val s = session ?: return
        if (!s.won) mutate { savedGame = s.snapshot() }
    }

    fun abandonCurrentGame() { session = null; mutate { savedGame = null } }

    // endregion

    /** Records the session's win; returns newly unlocked achievements. */
    fun recordWin(): List<String> {
        val s = session ?: return emptyList()
        if (!s.won) return emptyList()
        var unlocked = emptyList<String>()
        mutate { unlocked = recordWin(s.difficulty, s.elapsed, s.mistakes, s.hintsUsed, isDaily, epochDayUtc()) }
        lastUnlocked = unlocked
        return unlocked
    }

    // region Hints: Parade Pass free, then hint balance, then Bones

    val canRevealHintFree get() = state.hasParadePass || state.hintBalance > 0

    fun useHintFromBalance(): Boolean {
        val s = session ?: return false
        if (state.hasParadePass) return s.useHint()
        if (state.hintBalance <= 0) return false
        if (!s.useHint()) return false
        mutate { hintBalance -= 1 }
        return true
    }

    fun useHintWithBones(): Boolean {
        val s = session ?: return false
        if (state.bones < GameState.HINT_BONES_COST) return false
        if (!s.useHint()) return false
        mutate { bones -= GameState.HINT_BONES_COST }
        return true
    }

    fun grantHints(n: Int) { if (n > 0) mutate { hintBalance += n } }
    fun revealWithRewardedHint(): Boolean { grantHints(1); return useHintFromBalance() }

    // endregion

    // region Bones, themes, passes

    fun addBones(n: Int) { if (n > 0) mutate { bones += n } }

    fun buyTheme(t: BoardTheme): Boolean {
        if (t.id in state.ownedThemes) return true
        if (t.priceBones <= 0 || state.bones < t.priceBones) return false
        mutate { bones -= t.priceBones; ownedThemes = ownedThemes + t.id }
        return true
    }

    fun selectTheme(id: String) { if (id in state.ownedThemes) mutate { selectedTheme = id } }

    fun buyEventPassWithBones(p: EventPass): Boolean {
        if (p.id in state.ownedEventPasses) return true
        if (state.bones < p.bonesPrice) return false
        mutate { bones -= p.bonesPrice; ownedEventPasses = ownedEventPasses + p.id; ownedThemes = ownedThemes + p.themeId }
        return true
    }

    /** Idempotent: safe to call on every purchase refresh. */
    fun unlockEventPass(productId: String) {
        val p = EventPasses.byProduct(productId) ?: return
        if (p.id in state.ownedEventPasses && p.themeId in state.ownedThemes) return
        mutate { ownedEventPasses = ownedEventPasses + p.id; ownedThemes = ownedThemes + p.themeId }
    }

    /** Idempotent: 600 Bones + Midnight once; Remove Ads every time it is seen. */
    fun applyStarterPack() {
        if (state.starterPackApplied && state.removeAdsOwned) return
        mutate {
            if (!starterPackApplied) { bones += 600; ownedThemes = ownedThemes + "midnight"; starterPackApplied = true }
            removeAdsOwned = true
        }
    }

    fun setRemoveAds(owned: Boolean) { if (state.removeAdsOwned != owned) mutate { removeAdsOwned = owned } }
    fun setParadePass(active: Boolean) { if (state.hasParadePass != active) mutate { hasParadePass = active } }

    // endregion

    fun resetProgress() {
        val old = state
        val fresh = GameState(
            hasSeenOnboarding = true, removeAdsOwned = old.removeAdsOwned, hasParadePass = old.hasParadePass,
            ownedEventPasses = old.ownedEventPasses,
            ownedThemes = setOf("classic") + old.ownedEventPasses.mapNotNull { EventPasses.pass(it)?.themeId } +
                (if (old.starterPackApplied) setOf("midnight") else emptySet()),
            starterPackApplied = old.starterPackApplied,
            soundOn = old.soundOn, musicOn = old.musicOn, hapticsOn = old.hapticsOn,
            highlightConflicts = old.highlightConflicts, showTimer = old.showTimer,
            showMistakeCounter = old.showMistakeCounter, colorblindLabels = old.colorblindLabels,
        )
        session = null
        state = fresh
        save(fresh)
    }

    private fun load(): GameState = runCatching { json.decodeFromString<GameState>(file.readText()) }.getOrNull() ?: GameState()

    private fun save(s: GameState) {
        runCatching {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(json.encodeToString(GameState.serializer(), s))
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    companion object {
        const val FILE_NAME = "pupdoku_state.json"
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
