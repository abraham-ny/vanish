package com.vitalsoft.vanish.ui

import androidx.compose.runtime.mutableStateListOf

sealed interface Screen {
    data object Home : Screen
    data object NewChat : Screen
    data class Join(val code: String = "", val chatName: String = "") : Screen
    data class Chat(val id: String) : Screen
    data object Settings : Screen
    data object About : Screen
    data object Donate : Screen
}

/** A tiny back stack; the root composable draws the top entry and wires the system back button to [pop]. */
class Nav {
    val stack = mutableStateListOf<Screen>(Screen.Home)
    val top: Screen get() = stack.last()
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.size - 1) }
    /** Replaces the top entry (e.g. New chat -> the chat that was just created). */
    fun replaceTop(s: Screen) { if (stack.size > 1) stack[stack.size - 1] = s else stack.add(s) }
    /** Opens a chat; if it is already somewhere in the stack, drops everything above it. */
    fun openChat(id: String) {
        val i = stack.indexOfFirst { it is Screen.Chat && it.id == id }
        if (i >= 0) { while (stack.size > i + 1) stack.removeAt(stack.size - 1) } else stack.add(Screen.Chat(id))
    }
}
