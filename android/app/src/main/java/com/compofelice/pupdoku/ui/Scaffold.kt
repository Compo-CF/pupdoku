package com.compofelice.pupdoku.ui

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.ads.AdManager
import com.compofelice.pupdoku.game.GameStore
import com.compofelice.pupdoku.services.Haptics
import com.compofelice.pupdoku.services.Prefs
import com.compofelice.pupdoku.services.Sound
import com.compofelice.pupdoku.store.PlayBilling

/** Everything screens need, provided once by MainActivity. billing/ads are null in demo mode. */
class AppDeps(
    val activity: Activity,
    val store: GameStore,
    val billing: PlayBilling?,
    val ads: AdManager?,
    val sound: Sound,
    val haptics: Haptics,
    val prefs: Prefs,
    val version: String,
    val reduceMotion: Boolean,
    val demo: String?,
)

val LocalApp = staticCompositionLocalOf<AppDeps> { error("AppDeps not provided") }

/** A full-screen sheet: meadow background, centred title, a Done button, scrolling content. */
@Composable
fun SheetScreen(
    title: String,
    onClose: () -> Unit,
    closeLabel: String = "Done",
    scroll: Boolean = true,
    spacing: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    PupBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart)) {
                    Text(closeLabel, style = pup(16, FontWeight.SemiBold, Palette.accentDeep))
                }
                Text(title, style = pup(17, FontWeight.Bold), modifier = Modifier.align(Alignment.Center))
            }
            val body = Modifier.fillMaxWidth().weight(1f).let { if (scroll) it.verticalScroll(rememberScrollState()) else it }
            Column(body.padding(20.dp), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
        }
    }
}

@Composable
fun SectionTitle(text: String) = Text(text, style = pup(14, FontWeight.Bold, Palette.inkSoft))

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun RowCenter(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Row(modifier, verticalAlignment = Alignment.CenterVertically) { content() }
