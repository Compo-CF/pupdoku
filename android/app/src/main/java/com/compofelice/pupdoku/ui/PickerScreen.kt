package com.compofelice.pupdoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.model.Challenges
import com.compofelice.pupdoku.model.Difficulty
import com.compofelice.pupdoku.model.GameState
import com.compofelice.pupdoku.model.Themes
import com.compofelice.pupdoku.model.epochDayUtc
import kotlinx.coroutines.launch

/** The Kennel Path: five board sizes, each opening after 3 wins on the one before. */
@Composable
fun PickerScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf<Difficulty?>(null) }

    SheetScreen("Kennel Path", onClose = { nav.pop() }, closeLabel = "‹ Back", spacing = 12.dp) {
        Text("Win ${GameState.WINS_TO_UNLOCK_NEXT} boards to open the next size.", style = pup(15, FontWeight.Medium, Palette.inkSoft))
        Difficulty.entries.forEach { d ->
            val open = st.isUnlocked(d)
            PupButton(
                onClick = {
                    if (!open || loading != null) return@PupButton
                    app.sound.play("select"); loading = d
                    scope.launch { store.startNewGame(d); loading = null; nav.replace(Screen.GAME) }
                },
                modifier = Modifier.fillMaxWidth().height(84.dp).dim(!open),
                radius = 20.dp,
                enabled = open,
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(50.dp).clip(CircleShape).background(themeColor(Themes.all[0].hexes[d.raw])), contentAlignment = Alignment.Center) {
                        Text(if (open) d.emoji else "🔒", style = pup(24))
                    }
                    HSpace(14.dp)
                    Column(Modifier.weight(1f)) {
                        Text("${d.sizeLabel} · ${d.displayName}", style = pup(18, FontWeight.Bold))
                        val sub = when {
                            !open -> "Win ${st.winsUntilUnlock(d)} more ${d.previous?.sizeLabel} boards"
                            st.bestTime(d) != null -> "${d.subtitle} · best ${formatClock(st.bestTime(d)!!)} · ${st.wins(d)} wins"
                            else -> d.subtitle
                        }
                        Text(sub, style = pup(13, FontWeight.Medium, Palette.inkSoft))
                    }
                    if (loading == d) CircularProgressIndicator(Modifier.size(24.dp), color = Palette.accentDeep, strokeWidth = 3.dp)
                    else if (open) Text("›", style = pup(26, FontWeight.Bold, Palette.inkSoft))
                }
            }
        }
    }
}

/** Free date-gated challenge: finish 10 Dailies in the window for a theme + costume. */
@Composable
fun ChallengeScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val scope = rememberCoroutineScope()
    val today = epochDayUtc()
    val c = Challenges.featured(today) ?: Challenges.all.last()
    val progress = st.challengeProgress(c)
    val theme = Themes.theme(c.rewardThemeId)

    SheetScreen(c.name, onClose = { nav.pop() }) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text(c.emoji, style = pup(64)) }
        Text(c.blurb, style = pup(16))
        Text(c.dateLabel, style = pup(14, FontWeight.SemiBold, Palette.inkSoft))
        PupCard(Modifier.fillMaxWidth()) {
            Text("$progress / ${c.goal} Daily Puzzles", style = pup(18, FontWeight.Bold))
            LinearProgressIndicator(
                progress = { progress / c.goal.toFloat() },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(10.dp).clip(CircleShape),
                color = Palette.paradeInk, trackColor = Palette.line,
            )
            Text("Reward: ${theme.name} theme, ${c.costumeLabel} and ${c.rewardBones} Bones", style = pup(14, FontWeight.Medium, Palette.inkSoft))
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                theme.hexes.forEach { Box(Modifier.size(22.dp).clip(CircleShape).background(themeColor(it))) }
            }
        }
        when {
            st.isChallengeComplete(c) -> Text("Complete! Pick the ${theme.name} theme in Themes.", style = pup(16, FontWeight.Bold, Palette.success))
            c.isActive(today) -> BigButton(
                if (st.completedDaily(today)) "Today’s Daily is done ✓" else "Play today’s Daily",
                "${c.daysLeft(today)} days left", Gradients.daily, Palette.daily2, enabled = !st.completedDaily(today),
            ) { scope.launch { store.startDaily(); nav.replace(Screen.GAME) } }
            else -> Text("Starts ${c.startLabel}. Come back then!", style = pup(16, FontWeight.SemiBold, Palette.inkSoft))
        }
        Box(Modifier.width(1.dp).height(1.dp).background(Color.Transparent))
    }
}
