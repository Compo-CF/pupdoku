package com.compofelice.pupdoku.ui

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.model.Achievements
import com.compofelice.pupdoku.model.Breeds
import com.compofelice.pupdoku.model.Themes
import com.compofelice.pupdoku.services.InAppReview
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun WinScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state
    val session = store.session ?: run { LaunchedEffect(Unit) { nav.home() }; return }
    val scope = rememberCoroutineScope()
    val d = session.difficulty
    val wasDaily = store.isDaily
    val bones = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        bones.animateTo(st.lastWinBones.toFloat(), tween(if (app.reduceMotion) 0 else 900))
        if (store.lastUnlocked.isNotEmpty()) { app.sound.play("unlock"); app.haptics.unlock() }
        if (app.demo == null && app.prefs.shouldRequestReview(st.totalWins, app.version)) {
            app.prefs.recordReviewRequested(app.version)
            InAppReview.request(app.activity)
        }
    }

    fun leave(next: () -> Unit) {
        app.ads?.maybeShowInterstitial(app.activity, st.totalWins, st.adFree)
        next()
    }

    PupBackground {
        if (!app.reduceMotion) Confetti()
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Puzzle solved!", style = pup(34, FontWeight.Bold, Palette.accentDeep))
            PupParade(session.n, Themes.costumeFor(st.selectedTheme), app.reduceMotion)
            Text("+${bones.value.toInt()} 🦴", style = pup(30, FontWeight.Bold))
            PupCard(Modifier.fillMaxWidth()) {
                StatRow("Board", if (wasDaily) "Daily · ${d.sizeLabel}" else "${d.sizeLabel} · ${d.displayName}")
                StatRow("Time", formatClock(session.elapsed))
                st.bestTime(d)?.let { StatRow("Best", formatClock(it)) }
                StatRow("Mistakes", "${session.mistakes}")
                StatRow("Hints", "${session.hintsUsed}")
                if (session.mistakes == 0 && session.hintsUsed == 0) StatRow("Perfect", "🎾 +10 Bones")
                if (wasDaily) StatRow("Daily streak", "🔥 ${st.dailyStreak}")
            }
            st.lastChallengeNote?.let { Text(it, style = pup(15, FontWeight.SemiBold, Palette.paradeInk)) }
            val next = d.next
            if (next != null && st.wins(d) == 3 && st.isUnlocked(next)) {
                Text("🔓 ${next.sizeLabel} ${next.displayName} boards unlocked!", style = pup(16, FontWeight.Bold, Palette.success))
            }
            store.lastUnlocked.mapNotNull { Achievements.achievement(it) }.forEach { a ->
                PupCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.emoji, style = pup(26)); HSpace(10.dp)
                        Column { Text("Award: ${a.title}", style = pup(15, FontWeight.Bold)); Text(a.detail, style = pup(13, color = Palette.inkSoft)) }
                    }
                }
            }
            if (wasDaily) {
                BigButton("Play a board", "Pick a size", Gradients.brand, Palette.brandShadow) { leave { nav.replace(Screen.PICKER) } }
            } else {
                val nextSize = if (next != null && st.isUnlocked(next) && st.wins(d) == 3) next else d
                BigButton("Play again", "${nextSize.sizeLabel} · ${nextSize.displayName}", Gradients.brand, Palette.brandShadow) {
                    leave { scope.launch { store.startNewGame(nextSize); nav.replace(Screen.GAME) } }
                }
            }
            BigButton("Home", "Back to the park", SolidColor(Palette.card), Palette.line, dark = true) { leave { nav.home() } }
            TextButton(onClick = {
                val text = "I solved a ${d.sizeLabel} Pupdoku in ${formatClock(session.elapsed)}! 🐶 https://play.google.com/store/apps/details?id=com.compofelice.pupdoku"
                app.activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share"))
            }) { Text("Share my time", style = pup(16, FontWeight.SemiBold, Palette.accentDeep)) }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = pup(15, FontWeight.Medium, Palette.inkSoft), modifier = Modifier.weight(1f))
        Text(value, style = pup(15, FontWeight.Bold))
    }
}

/** The solved pack hops across in a row (iOS PupParade). */
@Composable
private fun PupParade(count: Int, costume: String?, reduceMotion: Boolean) {
    val t = if (reduceMotion) 0f else {
        val inf = rememberInfiniteTransition(label = "parade")
        inf.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "hop").value
    }
    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(64.dp)) {
        repeat(count.coerceAtMost(9)) { i ->
            val hop = if (reduceMotion) 0f else maxOf(0f, sin(t - i * 0.6f)) * 10f
            BreedToken(Breeds.forRegion(i), Modifier.size(40.dp).offset(y = (-hop).dp), costume = costume)
        }
    }
}

private class Flake(val x: Float, val speed: Float, val drift: Float, val size: Float, val color: Long, val spin: Float)

/** Light confetti fall behind the win card. */
@Composable
private fun Confetti() {
    val flakes = remember {
        val colors = listOf(0xF7C948L, 0x7FB8F0L, 0xF49AC1L, 0x8EDB9EL, 0xB79CF2L, 0xFFB36BL)
        List(60) { Flake(Random.nextFloat(), 0.25f + Random.nextFloat() * 0.5f, Random.nextFloat() * 6.28f, 6f + Random.nextFloat() * 8f, colors.random(), Random.nextFloat() * 360f) }
    }
    val inf = rememberInfiniteTransition(label = "confetti")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "t")
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            flakes.forEach { f ->
                val y = ((t * f.speed * 2f + f.drift / 6.28f) % 1f) * (size.height + 40f) - 20f
                val x = f.x * size.width + sin(t * 12f + f.drift) * 18f
                rotate(f.spin + t * 720f, Offset(x, y)) {
                    drawRect(themeColor(f.color), Offset(x - f.size / 2, y - f.size / 4), Size(f.size, f.size / 2))
                }
            }
        }
    }
}
