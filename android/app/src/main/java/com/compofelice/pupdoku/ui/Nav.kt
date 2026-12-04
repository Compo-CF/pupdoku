package com.compofelice.pupdoku.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf

enum class Screen { HOME, GAME, WIN, PICKER, SHOP, THEMES, CHALLENGE, STATS, ACHIEVEMENTS, SETTINGS, ONBOARDING }

/** A tiny back stack. The system back button pops it (MainActivity). */
class Nav(start: Screen) {
    val stack = mutableStateListOf(start)
    val current get() = stack.last()
    fun push(s: Screen) { if (current != s) stack.add(s) }
    fun pop(): Boolean { if (stack.size <= 1) return false; stack.removeAt(stack.lastIndex); return true }
    fun replace(s: Screen) { stack[stack.lastIndex] = s }
    fun home() { stack.clear(); stack.add(Screen.HOME) }
}

val LocalNav = staticCompositionLocalOf<Nav> { error("Nav not provided") }
