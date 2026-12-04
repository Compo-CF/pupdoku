package com.compofelice.pupdoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.model.Themes

private class Page(val pose: MascotPose, val title: String, val body: String)

private val pages = listOf(
    Page(MascotPose.WAVE, "Welcome to Pupdoku!", "Every coloured yard needs exactly one puppy. Let’s learn the rules in a few seconds."),
    Page(MascotPose.THINK, "One pup per row, column and colour", "And pups need their space: no two can touch, not even at the corners."),
    Page(MascotPose.CHEER, "Tap to play", "Tap once to rule a square out with an X. Tap again for a pup. Stuck? Grab a hint. Have fun!"),
)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val app = LocalApp.current
    var page by remember { mutableIntStateOf(0) }
    val p = pages[page]
    PupBackground {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDone) { Text("Skip", style = pup(15, FontWeight.SemiBold, Palette.inkSoft)) }
            }
            Spacer(Modifier.weight(0.5f))
            Mascot(p.pose, Modifier.size(170.dp), app.reduceMotion)
            if (page == 1) ThemeBoardPreview(Themes.all[0], Modifier.width(170.dp))
            Text(p.title, style = pup(26, FontWeight.Bold), textAlign = TextAlign.Center)
            Text(p.body, style = pup(17, FontWeight.Medium, Palette.inkSoft), textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.indices.forEach { i ->
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (i == page) Palette.accentDeep else Palette.line))
                }
            }
            BigButton(if (page < pages.lastIndex) "Next" else "Let’s play!", "${page + 1} of ${pages.size}", Gradients.brand, Palette.brandShadow) {
                app.sound.play("select")
                if (page < pages.lastIndex) page++ else onDone()
            }
        }
    }
}
