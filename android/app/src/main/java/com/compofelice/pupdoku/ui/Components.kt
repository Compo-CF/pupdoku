package com.compofelice.pupdoku.ui

import android.annotation.SuppressLint
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.compofelice.pupdoku.model.Breed

/** Drawable id by name (painted pups, mascot poses, costumes). */
@SuppressLint("DiscouragedApi")
@Composable
fun drawableId(name: String): Int {
    val ctx = LocalContext.current
    return remember(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
}

/** Chunky toy button (iOS PupPressStyle): the face drops onto a darker base when pressed. */
@Composable
fun PupButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    face: Brush = SolidColor(Palette.card),
    base: Color = Palette.line,
    radius: Dp = 16.dp,
    depth: Dp = 4.dp,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val drop by animateDpAsState(if (pressed && enabled) depth else 0.dp, spring(dampingRatio = 0.6f, stiffness = 900f), label = "press")
    val shape = RoundedCornerShape(radius)
    Box(modifier.padding(bottom = depth)) {
        Box(Modifier.matchParentSize().offset(y = depth).clip(shape).background(base))
        Box(
            Modifier.offset(y = drop).fillMaxSize() // fills a fixed-height button; wraps content otherwise
                .shadow(if (pressed) 1.dp else 4.dp, shape, clip = false)
                .clip(shape).background(face)
                .clickable(source, null, enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/** White rounded card with a soft shadow (iOS pupCard). */
@Composable
fun PupCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, radius: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.shadow(6.dp, RoundedCornerShape(radius), ambientColor = Color.Black.copy(alpha = 0.15f), spotColor = Color.Black.copy(alpha = 0.15f))
            .clip(RoundedCornerShape(radius)).background(Palette.card).padding(padding),
        content = content,
    )
}

enum class MascotPose { WAVE, CHEER, THINK }

/** The corgi host, gently bobbing. */
@Composable
fun Mascot(pose: MascotPose, modifier: Modifier = Modifier, reduceMotion: Boolean = false) {
    val bob = if (reduceMotion) 0f else rememberInfiniteTransition(label = "bob")
        .animateFloat(-3f, 2f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "bobY").value
    Image(
        painterResource(drawableId("mascot_" + pose.name.lowercase())), contentDescription = null,
        modifier = modifier.offset(y = bob.dp),
    )
}

/** Speech bubble with a tail pointing left at the mascot. */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier) {
    Box(modifier.drawBehind {
        val h = 14.dp.toPx()
        val path = Path().apply {
            moveTo(0f, size.height / 2 - h / 2); lineTo(-8.dp.toPx(), size.height / 2); lineTo(0f, size.height / 2 + h / 2); close()
        }
        drawPath(path, Color.White)
    }) {
        Text(text, style = pup(14, FontWeight.SemiBold),
            modifier = Modifier.shadow(3.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Palette.card)
                .padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

/** A painted pup head with optional costume and colorblind code (iOS BreedTokenView). */
@Composable
fun BreedToken(breed: Breed, modifier: Modifier = Modifier, costume: String? = null, showCode: Boolean = false, greyscale: Boolean = false) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val side = minOf(maxWidth, maxHeight)
        val filter = if (greyscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
        if (costume == null) {
            Image(painterResource(drawableId(breed.asset)), null, Modifier.size(side).align(Alignment.Center), colorFilter = filter)
        } else {
            Image(painterResource(drawableId(breed.asset)), null, Modifier.padding(top = side * 0.17f).size(side * 0.8f), colorFilter = filter)
            Image(painterResource(drawableId("costume_$costume")), null, Modifier.size(side))
        }
        if (showCode) {
            Text(breed.code, style = pup(maxOf(9, (side.value * 0.24f).toInt()), FontWeight.Bold, Color.White),
                modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp).clip(CircleShape)
                    .background(Palette.ink.copy(alpha = 0.75f)).padding(horizontal = 4.dp))
        }
    }
}

/** The meadow backdrop: warm sky, sun glow, faint bones and paws, rolling hills (iOS PupBackground). */
@Composable
fun PupBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Palette.bgTop, Palette.bgBottom))).drawBehind {
        val w = size.width
        val h = size.height
        val sun = Offset(w * 0.78f, h * 0.10f)
        val r = maxOf(w, h) * 0.75f
        drawCircle(Brush.radialGradient(listOf(Palette.accentBright.copy(alpha = 0.22f), Color.Transparent), center = sun, radius = r), radius = r, center = sun)
        val paws = listOf(0.12f to 0.16f, 0.82f to 0.11f, 0.68f to 0.30f, 0.22f to 0.42f, 0.90f to 0.52f, 0.08f to 0.63f, 0.46f to 0.20f)
        val pawTint = Palette.lineBold.copy(alpha = 0.055f)
        for ((x, y) in paws) {
            val c = Offset(w * x, h * y)
            val s = 14.dp.toPx()
            drawOval(pawTint, Offset(c.x - 0.9f * s, c.y + 0.1f * s), Size(1.8f * s, 1.5f * s))
            for ((tx, ty, tr) in listOf(Triple(-0.85f, -0.9f, 0.42f), Triple(-0.3f, -1.25f, 0.46f), Triple(0.3f, -1.25f, 0.46f), Triple(0.85f, -0.9f, 0.42f)))
                drawCircle(pawTint, tr * s, Offset(c.x + tx * s, c.y + ty * s))
        }
        val boneTint = Palette.accentDeep.copy(alpha = 0.10f)
        for ((x, y) in listOf(0.78f to 0.22f, 0.17f to 0.30f, 0.58f to 0.46f, 0.30f to 0.56f)) {
            val c = Offset(w * x, h * y)
            val s = 18.dp.toPx()
            drawRoundRect(boneTint, Offset(c.x - 1.1f * s, c.y - 0.25f * s), Size(2.2f * s, 0.5f * s), CornerRadius(0.25f * s))
            for (sx in listOf(-1f, 1f)) for (sy in listOf(-0.35f, 0.35f)) drawCircle(boneTint, 0.4f * s, Offset(c.x + sx * 1.1f * s, c.y + sy * s))
        }
        fun hill(base: Float, amp: Float, color: Color) {
            val p = Path()
            val by = h * base
            val a = h * amp
            val step = w / 6
            p.moveTo(0f, by)
            var x = 0f
            var up = true
            while (x < w) { p.quadraticTo(x + step / 2, by + if (up) -a else a, x + step, by); x += step; up = !up }
            p.lineTo(w, h); p.lineTo(0f, h); p.close()
            drawPath(p, color)
        }
        hill(0.86f, 0.055f, Palette.accent.copy(alpha = 0.12f))
        hill(0.92f, 0.045f, Palette.accentDeep.copy(alpha = 0.14f))
        hill(0.97f, 0.03f, Palette.brandShadow.copy(alpha = 0.10f))
    }, content = content)
}

/** Rounded capsule chip (bones pill, owned badges). */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier, bg: Color = Palette.card, fg: Color = Palette.ink, border: Color? = null, onClick: (() -> Unit)? = null) {
    var m = modifier.clip(CircleShape).background(bg)
    if (border != null) m = m.border(1.dp, border, CircleShape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Text(text, style = pup(14, FontWeight.Bold, fg), modifier = m.padding(horizontal = 13.dp, vertical = 6.dp))
}

fun Modifier.dim(on: Boolean) = if (on) this.alpha(0.45f) else this
