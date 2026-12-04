package com.compofelice.pupdoku.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.model.Achievements
import com.compofelice.pupdoku.model.Difficulty
import kotlinx.coroutines.launch

@Composable
fun StatsScreen() {
    val nav = LocalNav.current
    val st = LocalApp.current.store.state
    SheetScreen("Stats", onClose = { nav.pop() }, spacing = 12.dp) {
        PupCard(Modifier.fillMaxWidth()) {
            KV("Boards solved", "${st.totalWins}")
            KV("Perfect solves", "${st.perfectWins}")
            KV("Daily streak", "${st.dailyStreak}")
            KV("Longest streak", "${st.longestDailyStreak}")
            KV("Hints used", "${st.totalHintsUsed}")
            KV("Time played", formatClock(st.totalPlaySeconds))
        }
        SectionTitle("By board size")
        PupCard(Modifier.fillMaxWidth()) {
            Difficulty.entries.forEach { d ->
                KV("${d.sizeLabel} ${d.displayName}", "${st.wins(d)} wins" + (st.bestTime(d)?.let { " · ${formatClock(it)}" } ?: ""))
            }
        }
    }
}

@Composable
fun AchievementsScreen() {
    val nav = LocalNav.current
    val st = LocalApp.current.store.state
    SheetScreen("Awards", onClose = { nav.pop() }, spacing = 10.dp) {
        Text("${st.unlockedAchievements.size} of ${Achievements.all.size} earned", style = pup(15, FontWeight.Medium, Palette.inkSoft))
        Achievements.all.forEach { a ->
            val got = a.id in st.unlockedAchievements
            PupCard(Modifier.fillMaxWidth().dim(!got), padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (got) a.emoji else "🔒", style = pup(28)); HSpace(12.dp)
                    Column { Text(a.title, style = pup(16, FontWeight.Bold)); Text(a.detail, style = pup(13, color = Palette.inkSoft)) }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }

    SheetScreen("Settings", onClose = { nav.pop() }, spacing = 12.dp) {
        PupCard(Modifier.fillMaxWidth()) {
            Toggle("Sound effects", st.soundOn) { v -> store.mutate { soundOn = v } }
            Toggle("Music", st.musicOn) { v -> store.mutate { musicOn = v } }
            Toggle("Vibration", st.hapticsOn) { v -> store.mutate { hapticsOn = v } }
        }
        PupCard(Modifier.fillMaxWidth()) {
            Toggle("Highlight clashes", st.highlightConflicts) { v -> store.mutate { highlightConflicts = v } }
            Toggle("Show timer", st.showTimer) { v -> store.mutate { showTimer = v } }
            Toggle("Show mistakes", st.showMistakeCounter) { v -> store.mutate { showMistakeCounter = v } }
            Toggle("Colourblind labels", st.colorblindLabels) { v -> store.mutate { colorblindLabels = v } }
        }
        PupCard(Modifier.fillMaxWidth()) {
            LinkRow("How to play") { store.mutate { hasSeenOnboarding = false }; nav.push(Screen.ONBOARDING) }
            LinkRow("Restore purchases") { scope.launch { app.billing?.restore() } }
            app.ads?.let { ads -> if (ads.privacyOptionsRequired) LinkRow("Ad privacy choices") { ads.showPrivacyOptions(app.activity) } }
            LinkRow("Privacy policy") { runCatching { app.activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) } }
            LinkRow("Reset progress") { confirmReset = true }
        }
        app.billing?.message?.let { Text(it, style = pup(14, FontWeight.Medium, Palette.inkSoft)) }
        Text("Pupdoku ${app.version}", style = pup(13, FontWeight.Medium, Palette.inkSoft))
    }

    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Reset progress?", style = pup(19, FontWeight.Bold)) },
        text = { Text("This clears wins, unlocks, Bones, streaks and awards. Purchases stay.", style = pup(15)) },
        confirmButton = { TextButton(onClick = { store.resetProgress(); confirmReset = false; nav.home() }) { Text("Reset", style = pup(15, FontWeight.Bold, Palette.danger)) } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel", style = pup(15, FontWeight.SemiBold)) } },
        containerColor = Palette.bgTop,
    )
}

@Composable
private fun KV(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(k, style = pup(15, FontWeight.Medium, Palette.inkSoft), modifier = Modifier.weight(1f))
        Text(v, style = pup(15, FontWeight.Bold))
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = pup(16), modifier = Modifier.weight(1f))
        Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Palette.accentDeep))
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = pup(16, FontWeight.SemiBold, Palette.ink), modifier = Modifier.weight(1f))
        Text("›", style = pup(20, FontWeight.Bold, Palette.inkSoft))
    }
}
