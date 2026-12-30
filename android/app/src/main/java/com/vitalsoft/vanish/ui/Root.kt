package com.vitalsoft.vanish.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vitalsoft.vanish.data.Repo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [pendingChat] is set by MainActivity when a notification is tapped. */
@Composable
fun VanishRoot(pendingChat: MutableState<String?>) {
    val theme by Repo.theme.collectAsState()
    VanishTheme(theme) {
        val v = LocalVanish.current
        val nav = remember { Nav() }
        val snack = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val toast: (String) -> Unit = remember { { msg -> scope.launch { snack.showSnackbar(msg) } } }

        LaunchedEffect(Unit) { Repo.events.collect { toast(it) } }

        val pending = pendingChat.value
        LaunchedEffect(pending) {
            if (pending != null) { nav.openChat(pending); pendingChat.value = null }
        }

        // Sync loops run only while the app is on screen: 2.5 s for the open chat, 15 s for the rest.
        val visible by Repo.visible.collectAsState()
        LaunchedEffect(visible) {
            if (!visible) return@LaunchedEffect
            launch { while (true) { Repo.syncOpen(); delay(2_500) } }
            launch { while (true) { Repo.syncAll(); delay(15_000) } }
        }

        BackHandler(enabled = nav.stack.size > 1) { nav.pop() }

        Box(Modifier.fillMaxSize().background(v.bg)) {
            val s = nav.top
            key(s) {
                when (s) {
                    Screen.Home -> HomeScreen(nav, toast)
                    Screen.NewChat -> NewChatScreen(nav)
                    is Screen.Join -> JoinScreen(nav, s.code, s.chatName)
                    is Screen.Chat -> ChatScreen(s.id, nav, toast)
                    Screen.Settings -> SettingsScreen(nav)
                    Screen.About -> AboutScreen(nav)
                    Screen.Donate -> DonateScreen(nav)
                }
            }
            SnackbarHost(
                snack,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 80.dp)
            )
        }
    }
}
