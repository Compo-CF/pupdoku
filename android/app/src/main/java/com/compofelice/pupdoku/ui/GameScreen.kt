package com.compofelice.pupdoku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.compofelice.pupdoku.game.Cell
import com.compofelice.pupdoku.game.QueensSession
import com.compofelice.pupdoku.model.GameState
import com.compofelice.pupdoku.model.Themes
import kotlinx.coroutines.delay

@Composable
fun GameScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val session = store.session ?: run { LaunchedEffect(Unit) { nav.home() }; return }
    val st = store.state
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var showHintOptions by remember { mutableStateOf(false) }
    var line by remember(session) { mutableStateOf(openingLine(session)) }

    // The clock runs only while the board is on screen and the app is in front.
    LaunchedEffect(session) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (!session.won) { delay(1000); session.tick() }
        }
    }
    LaunchedEffect(session.won) {
        if (!session.won) return@LaunchedEffect
        app.sound.play("win"); app.haptics.win()
        store.recordWin()
        line = "You did it! Every pup has a home!"
        delay(900)
        nav.replace(Screen.WIN)
    }

    val theme = Themes.theme(st.selectedTheme)
    val appearance = BoardAppearance(st.highlightConflicts, st.colorblindLabels, theme.hexes.map { themeColor(it) }, Themes.costumeFor(theme.id))
    val title = if (store.isDaily) "Daily Puzzle" else "${session.difficulty.sizeLabel} · ${session.difficulty.displayName}"

    PupBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                TextButton(onClick = { store.stashCurrentGame(); nav.pop() }, modifier = Modifier.align(Alignment.CenterStart)) {
                    Text("‹ Home", style = pup(16, FontWeight.SemiBold, Palette.accentDeep))
                }
                Text(title, style = pup(17, FontWeight.Bold), modifier = Modifier.align(Alignment.Center))
                Chip("🦴 ${st.bones}", modifier = Modifier.align(Alignment.CenterEnd))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                if (st.showTimer) Chip("⏱ ${formatClock(session.elapsed)}") else Spacer(Modifier.size(1.dp))
                Chip("🐶 ${session.puppyCount}/${session.n}")
                if (st.showMistakeCounter) Chip("✖ ${session.mistakes}", fg = if (session.mistakes > 0) Palette.danger else Palette.ink)
                else Spacer(Modifier.size(1.dp))
            }
            Spacer(Modifier.height(8.dp))
            BoardView(session, appearance, app.reduceMotion, Modifier.fillMaxWidth()) { flat ->
                if (session.won) return@BoardView
                val before = session.mistakes
                val was = session.states[flat]
                session.cycle(flat)
                val now = session.states[flat]
                when {
                    session.mistakes > before -> { app.sound.play("mistake"); app.haptics.assist(); line = mistakeLine() }
                    now == Cell.PUPPY -> { app.sound.play("place"); app.haptics.select(); line = progressLine(session) }
                    now == Cell.MARKED -> { app.sound.play("note", 0.5f); app.haptics.select() }
                    was != Cell.EMPTY -> app.sound.play("erase", 0.5f)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Mascot(if (session.won) MascotPose.CHEER else MascotPose.THINK, Modifier.size(84.dp), app.reduceMotion)
                HSpace(8.dp)
                SpeechBubble(line, Modifier.weight(1f))
            }
            Spacer(Modifier.weight(1f))
            GameControls(session, onNeedHintOptions = { showHintOptions = true }, onLine = { line = it })
        }
    }

    if (showHintOptions) HintOptionsDialog(onClose = { showHintOptions = false })
}

@Composable
private fun GameControls(session: QueensSession, onNeedHintOptions: () -> Unit, onLine: (String) -> Unit) {
    val app = LocalApp.current
    val store = app.store
    val st = store.state
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ControlButton("↶", "Undo", Modifier.weight(1f), enabled = session.canUndo && !session.won) {
            session.undo(); app.sound.play("erase", 0.5f)
        }
        val badge = if (st.hasParadePass) "∞" else "${st.hintBalance}"
        ControlButton("💡", "Hint ($badge)", Modifier.weight(1f), enabled = !session.won) {
            if (store.canRevealHintFree) {
                if (store.useHintFromBalance()) { app.sound.play("hint"); app.haptics.assist(); onLine("Try that spot!") }
            } else onNeedHintOptions()
        }
        ControlButton("🧹", "Clear", Modifier.weight(1f), enabled = !session.won && session.states.any { it != Cell.EMPTY }) {
            session.clearBoard(); app.sound.play("erase", 0.5f)
        }
    }
}

@Composable
private fun HintOptionsDialog(onClose: () -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val ads = app.ads
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Need a hint?", style = pup(20, FontWeight.Bold)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("You’re out of free hints. Pick one:", style = pup(15))
                if (ads != null && ads.rewardedReady) {
                    BigButton("Watch a short ad", "Free hint", Gradients.daily, Palette.daily2) {
                        onClose()
                        ads.showRewarded(app.activity) { earned -> if (earned && store.revealWithRewardedHint()) app.sound.play("hint") }
                    }
                }
                val canBones = st.bones >= GameState.HINT_BONES_COST
                BigButton("Use ${GameState.HINT_BONES_COST} Bones", "You have ${st.bones}", Gradients.brand, Palette.brandShadow, enabled = canBones) {
                    onClose()
                    if (store.useHintWithBones()) app.sound.play("hint")
                }
                BigButton("Get more hints", "Shop", Gradients.parade, Palette.paradeInk) {
                    onClose(); store.stashCurrentGame(); nav.push(Screen.SHOP)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Not now", style = pup(15, FontWeight.SemiBold)) } },
        containerColor = Palette.bgTop,
    )
}

@Composable
private fun ControlButton(icon: String, label: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    PupButton(onClick, modifier.height(64.dp).dim(!enabled), radius = 18.dp, enabled = enabled) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, style = pup(22))
            Text(label, style = pup(12, FontWeight.SemiBold, if (enabled) Palette.ink else Color.Gray))
        }
    }
}

private fun openingLine(s: QueensSession) = listOf(
    "Tap once to rule a square out, twice for a pup!",
    "One pup in every row, column and colour.",
    "Pups don’t like touching, not even corners!",
    "Let’s find every pup a home!",
)[(s.puzzle.seed and 3L).toInt()]

private fun mistakeLine() = listOf("Oops, those two pups can’t share!", "Hmm, somebody’s too close!", "Ruff! That one clashes.").random()

private fun progressLine(s: QueensSession): String {
    val left = s.n - s.puppyCount
    return when {
        left <= 0 -> "Every spot filled!"
        left == 1 -> "Just one pup to go!"
        left <= 3 -> "$left more pups to place!"
        else -> listOf("Good boy!", "Nice spot!", "Pawsome!", "Woof, nice!").random()
    }
}
