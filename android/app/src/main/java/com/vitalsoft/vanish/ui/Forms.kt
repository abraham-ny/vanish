@file:OptIn(ExperimentalMaterial3Api::class)

package com.vitalsoft.vanish.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitalsoft.vanish.core.formatCode
import com.vitalsoft.vanish.core.normalizeCode
import com.vitalsoft.vanish.core.randomGuest
import com.vitalsoft.vanish.data.Api
import com.vitalsoft.vanish.data.Repo
import kotlinx.coroutines.launch

@Composable
fun SimpleTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.Bold, maxLines = 1) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Palette.Primary, titleContentColor = Color.White,
            navigationIconContentColor = Color.White, actionIconContentColor = Color.White
        )
    )
}

@Composable
private fun Hint(text: String) = Text(text, color = LocalVanish.current.subtext, fontSize = 13.sp)

@Composable
fun NewChatScreen(nav: Nav) {
    val v = LocalVanish.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var display by remember { mutableStateOf(Repo.displayName.value.ifEmpty { randomGuest() }) }
    var isPublic by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(containerColor = v.bg, topBar = { SimpleTopBar("New chat") { nav.pop() } }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(60) }, label = { Text("Chat name") },
                placeholder = { Text("Untitled chat") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = display, onValueChange = { display = it.take(40) }, label = { Text("Your name in this chat") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Hint("Spaces and emoji are fine. Only people in this chat see it. Set a default in Settings.")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("List in Public chats", color = v.text)
                    Hint("Anyone can find and join it")
                }
                Switch(checked = isPublic, onCheckedChange = { isPublic = it })
            }
            Hint("This chat disappears for everyone 24 hours after you create it. Use ★ Keep inside the chat to save a read-only copy on your device.")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        val r = Repo.createChat(name.trim(), display.trim(), isPublic)
                        busy = false
                        val id = r.value
                        if (r.ok && id != null) nav.replaceTop(Screen.Chat(id)) else error = Api.friendly(r.err)
                    }
                },
                enabled = !busy && display.isNotBlank(), modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Creating…" else "Create chat") }
        }
    }
}

@Composable
fun JoinScreen(nav: Nav, initialCode: String, chatName: String) {
    val v = LocalVanish.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf(formatCode(initialCode)) }
    var display by remember { mutableStateOf(Repo.displayName.value.ifEmpty { randomGuest() }) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = v.bg,
        topBar = { SimpleTopBar(if (chatName.isNotEmpty()) "Join $chatName" else "Join a chat") { nav.pop() } }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = code, onValueChange = { code = formatCode(normalizeCode(it).take(8)) }, label = { Text("Invite code") },
                placeholder = { Text("ABCD-EFGH") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
            )
            OutlinedTextField(
                value = display, onValueChange = { display = it.take(40) }, label = { Text("Your name in this chat") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Hint("No account needed. Others only see this name.")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        val r = Repo.joinChat(normalizeCode(code), display.trim())
                        busy = false
                        val id = r.value
                        if (r.ok && id != null) nav.replaceTop(Screen.Chat(id)) else error = Api.friendly(r.err)
                    }
                },
                enabled = !busy && normalizeCode(code).length == 8 && display.isNotBlank(), modifier = Modifier.fillMaxWidth()
            ) { Text(if (busy) "Joining…" else "Join chat") }
        }
    }
}
