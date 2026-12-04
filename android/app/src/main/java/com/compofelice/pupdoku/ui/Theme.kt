package com.compofelice.pupdoku.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.compofelice.pupdoku.R

/** The iOS 4.0 palette (UI/Theme.swift). Light mode only, like iOS. */
object Palette {
    val accent = Color(0xFFF2A65A)
    val accentDeep = Color(0xFFE8933F)
    val accentBright = Color(0xFFF6A542)
    val brandShadow = Color(0xFFCF7A22)
    val bgTop = Color(0xFFFFF8EF)
    val bgBottom = Color(0xFFFBE9D2)
    val card = Color.White
    val ink = Color(0xFF37302A)
    val inkSoft = Color(0xFF9A8C7B)
    val line = Color(0xFFD9C7AE)
    val lineBold = Color(0xFF6E5B44)
    val danger = Color(0xFFE5604D)
    val success = Color(0xFF5FA463)
    val parade1 = Color(0xFF7C5CE0)
    val parade2 = Color(0xFFB56BE0)
    val paradeInk = Color(0xFF6B46C1)
    val daily1 = Color(0xFF5AA9E6)
    val daily2 = Color(0xFF4F86D6)
    val lavender = Color(0xFFB79CF2)
}

object Gradients {
    val brand = Brush.verticalGradient(listOf(Palette.accentBright, Palette.brandShadow))
    val parade = Brush.linearGradient(listOf(Palette.parade1, Palette.parade2))
    val daily = Brush.linearGradient(listOf(Palette.daily1, Palette.daily2))
    val wood = Brush.verticalGradient(listOf(Color(0xFFE7B77A), Color(0xFFC98A4B), Color(0xFFA86B35)))
}

/** Fredoka, bundled from the iOS app (OFL). */
val Fredoka = FontFamily(
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

/** iOS Font.pup(size, weight): heavy/black/bold map to Bold, semibold to SemiBold, the rest Medium. */
fun pup(size: Int, weight: FontWeight = FontWeight.Medium, color: Color = Palette.ink): TextStyle {
    val w = when {
        weight >= FontWeight.Bold -> FontWeight.Bold
        weight == FontWeight.SemiBold -> FontWeight.SemiBold
        else -> FontWeight.Medium
    }
    return TextStyle(fontFamily = Fredoka, fontWeight = w, fontSize = size.sp, color = color)
}

fun themeColor(hex: Long) = Color(0xFF000000 or hex)

fun formatClock(seconds: Double): String {
    val total = seconds.toInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
