package com.compofelice.pupdoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.ads.BannerAd
import com.compofelice.pupdoku.model.Challenges
import com.compofelice.pupdoku.model.DailyPuzzle
import com.compofelice.pupdoku.model.epochDayUtc
import kotlinx.coroutines.launch

@Composable
fun HomeScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val scope = rememberCoroutineScope()
    val today = epochDayUtc()
    val dailyDone = st.completedDaily(today)
    val challenge = Challenges.featured(today)
    val saved = store.savedGameLabel

    PupBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip("🦴 ${st.bones}", onClick = { nav.push(Screen.SHOP) })
                Spacer(Modifier.weight(1f))
                if (st.hasParadePass) Chip("🎉 Parade Pass", bg = Palette.paradeInk, fg = Color.White)
                HSpace(8.dp)
                Chip("⚙️ Settings", onClick = { nav.push(Screen.SETTINGS) })
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Mascot(MascotPose.WAVE, Modifier.size(150.dp), app.reduceMotion)
                Text("Pupdoku", style = pup(44, FontWeight.Bold, Palette.accentDeep))
                Text("One puppy per row, column and colour.", style = pup(15, FontWeight.Medium, Palette.inkSoft), textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))

                if (saved != null) {
                    BigButton("Continue", saved, Gradients.brand, Palette.brandShadow) { store.resumeSavedGame(); nav.push(Screen.GAME) }
                }
                BigButton(
                    "Play", "Pick a board size",
                    if (saved == null) Gradients.brand else SolidColor(Palette.card),
                    if (saved == null) Palette.brandShadow else Palette.line,
                    dark = saved != null,
                ) { nav.push(Screen.PICKER) }
                val date = DailyPuzzle.date()
                BigButton(
                    if (dailyDone) "Daily done ✓" else "Daily Puzzle",
                    "${DailyPuzzle.difficulty(date).sizeLabel} · streak ${st.dailyStreak}",
                    Gradients.daily, Palette.daily2,
                ) { scope.launch { store.startDaily(); nav.push(Screen.GAME) } }

                challenge?.let { c ->
                    val active = c.isActive(today)
                    PupCard(Modifier.fillMaxWidth().clickable { nav.push(Screen.CHALLENGE) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.emoji, style = pup(30))
                            HSpace(12.dp)
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = pup(16, FontWeight.Bold))
                                val sub = when {
                                    st.isChallengeComplete(c) -> "Complete! ${c.costumeLabel} unlocked"
                                    active -> "${st.challengeProgress(c)}/${c.goal} Dailies · ${c.daysLeft(today)} days left"
                                    else -> "Starts ${c.startLabel}"
                                }
                                Text(sub, style = pup(13, FontWeight.Medium, Palette.inkSoft))
                            }
                            Text("›", style = pup(24, FontWeight.Bold, Palette.inkSoft))
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UtilityTile("🛍️", "Shop", Modifier.weight(1f)) { nav.push(Screen.SHOP) }
                    UtilityTile("🎨", "Themes", Modifier.weight(1f)) { nav.push(Screen.THEMES) }
                    UtilityTile("📊", "Stats", Modifier.weight(1f)) { nav.push(Screen.STATS) }
                    UtilityTile("🏅", "Awards", Modifier.weight(1f)) { nav.push(Screen.ACHIEVEMENTS) }
                }

                if (!st.hasParadePass) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Gradients.parade)
                            .clickable { nav.push(Screen.SHOP) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🎉", style = pup(24))
                        HSpace(10.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Parade Pass", style = pup(16, FontWeight.Bold, Color.White))
                            Text("Unlimited hints, no ads, bonus Bones", style = pup(13, FontWeight.Medium, Color.White.copy(alpha = 0.9f)))
                        }
                        Text("›", style = pup(24, FontWeight.Bold, Color.White))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (!st.adFree) BannerAd()
        }
    }
}

@Composable
fun BigButton(
    title: String, subtitle: String, face: Brush, base: Color,
    dark: Boolean = false, enabled: Boolean = true, onClick: () -> Unit,
) {
    val fg = if (dark) Palette.ink else Color.White
    PupButton(onClick, Modifier.fillMaxWidth().height(72.dp), face = face, base = base, radius = 22.dp, depth = 5.dp, enabled = enabled) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = pup(22, FontWeight.Bold, fg))
            Text(subtitle, style = pup(13, FontWeight.Medium, fg.copy(alpha = 0.85f)))
        }
    }
}

@Composable
private fun UtilityTile(emoji: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    PupButton(onClick, modifier.height(74.dp), radius = 18.dp) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, style = pup(24))
            Text(label, style = pup(12, FontWeight.SemiBold))
        }
    }
}
