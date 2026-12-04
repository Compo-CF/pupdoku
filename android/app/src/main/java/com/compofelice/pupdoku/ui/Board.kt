package com.compofelice.pupdoku.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.game.Cell
import com.compofelice.pupdoku.game.QueensSession
import com.compofelice.pupdoku.model.Breeds
import kotlin.math.sin

data class BoardAppearance(val highlightConflicts: Boolean, val colorblindLabels: Boolean, val colors: List<Color>, val costume: String?) {
    fun color(i: Int) = colors[i % colors.size]
}

/** The N x N board, 4.0 look: quilted tiles, thick region outlines, a wooden frame and a sparkle sweep. */
@Composable
fun BoardView(session: QueensSession, appearance: BoardAppearance, reduceMotion: Boolean, modifier: Modifier = Modifier, onTap: (Int) -> Unit) {
    val n = session.n
    val sparkle = remember(session) { Animatable(0f) }
    val sparkleCells = remember(session) { mutableSetOf<Int>() }
    LaunchedEffect(session.placeTick) {
        val flat = session.lastPlaced ?: return@LaunchedEffect
        if (reduceMotion || session.states[flat] != Cell.PUPPY || flat in session.conflicts) return@LaunchedEffect
        sparkleCells.clear()
        val r = flat / n
        val c = flat % n
        val region = session.puzzle.regionOf[flat]
        for (i in 0 until n) { sparkleCells.add(r * n + i); sparkleCells.add(i * n + c) }
        session.puzzle.regionOf.forEachIndexed { i, reg -> if (reg == region) sparkleCells.add(i) }
        sparkle.snapTo(0f); sparkle.animateTo(1f, tween(180)); sparkle.animateTo(0f, tween(400))
    }
    Box(
        modifier.aspectRatio(1f).shadow(14.dp, RoundedCornerShape(22.dp), spotColor = Palette.lineBold.copy(alpha = 0.5f))
            .clip(RoundedCornerShape(22.dp)).background(Gradients.wood).border(2.5.dp, Palette.lineBold, RoundedCornerShape(22.dp))
            .padding(10.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))) {
            val cell = maxWidth / n
            Column {
                for (row in 0 until n) Row {
                    for (col in 0 until n) {
                        val flat = row * n + col
                        CellView(session, flat, appearance, reduceMotion, Modifier.size(cell)) { onTap(flat) }
                    }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val cw = size.width / n
                val a = sparkle.value
                if (a > 0f) for (f in sparkleCells) {
                    drawRect(Color.White.copy(alpha = 0.32f * a), Offset((f % n) * cw + 1, (f / n) * cw + 1), Size(cw - 2, cw - 2))
                }
                val thin = Palette.lineBold.copy(alpha = 0.18f)
                for (i in 1 until n) {
                    drawLine(thin, Offset(i * cw, 0f), Offset(i * cw, size.height), 1f)
                    drawLine(thin, Offset(0f, i * cw), Offset(size.width, i * cw), 1f)
                }
                val reg = session.puzzle.regionOf
                val sw = maxOf(3.dp.toPx(), cw * 0.075f)
                for (r in 0 until n) for (c in 0 until n) {
                    val region = reg[r * n + c]
                    if (c + 1 < n && reg[r * n + c + 1] != region) drawLine(Palette.lineBold, Offset((c + 1) * cw, r * cw), Offset((c + 1) * cw, (r + 1) * cw), sw, StrokeCap.Round)
                    if (r + 1 < n && reg[(r + 1) * n + c] != region) drawLine(Palette.lineBold, Offset(c * cw, (r + 1) * cw), Offset((c + 1) * cw, (r + 1) * cw), sw, StrokeCap.Round)
                }
            }
        }
        Box(Modifier.fillMaxSize().border(3.dp, Palette.lineBold, RoundedCornerShape(14.dp)))
    }
}

@Composable
private fun CellView(session: QueensSession, flat: Int, appearance: BoardAppearance, reduceMotion: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val state = session.states[flat]
    val region = session.puzzle.regionOf[flat]
    val conflict = appearance.highlightConflicts && flat in session.conflicts
    val row = flat / session.n + 1
    val col = flat % session.n + 1
    val what = when (state) { Cell.MARKED -> "ruled out"; Cell.PUPPY -> if (conflict) "puppy, clashing" else "puppy"; else -> "empty" }
    Box(
        modifier.semantics { contentDescription = "Row $row, column $col, $what" }
            .clickable(remember { MutableInteractionSource() }, null, onClick = onTap)
            .drawBehind {
                val s = size.minDimension
                drawRect(appearance.color(region))
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.08f))))
                val inset = s * 0.09f
                drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(inset, inset), Size(s - 2 * inset, s - 2 * inset), CornerRadius(s * 0.16f),
                    style = Stroke(maxOf(0.8f, s * 0.025f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.07f, s * 0.06f))))
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.10f))), style = Stroke(maxOf(1f, s * 0.04f)))
            },
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            Cell.MARKED -> MarkX(reduceMotion)
            Cell.PUPPY -> Pup(region, appearance, conflict, reduceMotion)
            else -> Unit
        }
    }
}

@Composable
private fun MarkX(reduceMotion: Boolean) {
    val p = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(180)) }
    Canvas(Modifier.fillMaxSize(0.32f)) {
        val w = maxOf(2.dp.toPx(), size.width * 0.22f)
        val col = Palette.ink.copy(alpha = 0.45f)
        val t = p.value
        val first = minOf(1f, t * 2)
        drawLine(col, Offset.Zero, Offset(size.width * first, size.height * first), w, StrokeCap.Round)
        if (t > 0.5f) {
            val second = (t - 0.5f) * 2
            drawLine(col, Offset(size.width, 0f), Offset(size.width * (1 - second), size.height * second), w, StrokeCap.Round)
        }
    }
}

@Composable
private fun Pup(region: Int, appearance: BoardAppearance, conflict: Boolean, reduceMotion: Boolean) {
    val land = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(Unit) { land.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
    LaunchedEffect(conflict) { if (conflict && !reduceMotion) { shake.snapTo(0f); shake.animateTo(1f, tween(350)) } }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val s = maxWidth.value
        val ring = if (conflict) Modifier.border(maxOf(2f, s * 0.06f).dp, Palette.danger, RoundedCornerShape((s * 0.18f).dp)) else Modifier
        Box(
            Modifier.fillMaxSize().padding((s * 0.05f).dp).graphicsLayer {
                val t = land.value
                val k = s * density
                transformOrigin = TransformOrigin(0.5f, 1f)
                translationY = (1 - t) * -0.25f * k
                scaleX = 0.7f + 0.3f * t
                scaleY = 1.25f - 0.25f * t
                alpha = t.coerceIn(0f, 1f)
                val sh = shake.value
                translationX = if (sh > 0.001f && sh < 0.999f) sin(sh * Math.PI.toFloat() * 6) * 0.07f * k else 0f
            }.then(ring),
        ) {
            BreedToken(Breeds.forRegion(region), Modifier.fillMaxWidth().aspectRatio(1f), appearance.costume, appearance.colorblindLabels)
        }
    }
}
