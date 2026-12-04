package com.compofelice.pupdoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.model.BoardTheme
import com.compofelice.pupdoku.model.Breeds
import com.compofelice.pupdoku.model.Challenges
import com.compofelice.pupdoku.model.EventPasses
import com.compofelice.pupdoku.model.Themes

private val PREVIEW_REGIONS = intArrayOf(0, 0, 1, 1, 0, 0, 1, 1, 2, 2, 3, 3, 2, 2, 3, 3)
private val PREVIEW_PUPS = setOf(1, 7, 8, 14)

@Composable
fun ThemesScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val store = app.store
    val st = store.state

    SheetScreen("Themes", onClose = { nav.pop() }, spacing = 12.dp) {
        Chip("🦴 ${st.bones} Bones")
        Themes.all.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { t ->
                    val owned = t.id in st.ownedThemes
                    val selected = st.selectedTheme == t.id
                    val status = when {
                        selected -> "In use"
                        owned -> "Tap to use"
                        t.challengeId != null -> Challenges.challenge(t.challengeId)?.shortLabel ?: "Event"
                        t.eventPassId != null -> EventPasses.pass(t.eventPassId)?.name ?: "Event Pass"
                        else -> "🦴 ${t.priceBones}"
                    }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Palette.card)
                            .border(if (selected) 3.dp else 1.dp, if (selected) Palette.accentDeep else Palette.line, RoundedCornerShape(18.dp))
                            .clickable {
                                when {
                                    owned -> { store.selectTheme(t.id); app.sound.play("select") }
                                    t.challengeId != null -> nav.push(Screen.CHALLENGE)
                                    t.eventPassId != null -> nav.push(Screen.SHOP)
                                    store.buyTheme(t) -> { store.selectTheme(t.id); app.sound.play("unlock"); app.haptics.unlock() }
                                    else -> nav.push(Screen.SHOP)
                                }
                            }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ThemeBoardPreview(t, Modifier.fillMaxWidth().dim(!owned))
                        Text(t.name, style = pup(15, FontWeight.Bold), modifier = Modifier.padding(top = 6.dp))
                        Text(status, style = pup(12, FontWeight.SemiBold, if (selected) Palette.accentDeep else Palette.inkSoft))
                    }
                }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** A 4x4 sample board in the theme's colours with four pups (iOS ThemeBoardPreview). */
@Composable
fun ThemeBoardPreview(t: BoardTheme, modifier: Modifier = Modifier) {
    val costume = Themes.costumeFor(t.id)
    Column(modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(Gradients.wood).padding(4.dp)) {
        for (r in 0 until 4) {
            Row(Modifier.weight(1f)) {
                for (c in 0 until 4) {
                    val i = r * 4 + c
                    val region = PREVIEW_REGIONS[i]
                    Box(Modifier.weight(1f).fillMaxSize().padding(1.dp).clip(RoundedCornerShape(4.dp)).background(themeColor(t.hexes[region])), contentAlignment = Alignment.Center) {
                        if (i in PREVIEW_PUPS) BreedToken(Breeds.forRegion(region), Modifier.fillMaxSize().padding(2.dp), costume = costume)
                    }
                }
            }
        }
    }
}
