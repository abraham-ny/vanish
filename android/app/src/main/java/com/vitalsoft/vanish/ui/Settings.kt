@file:OptIn(ExperimentalMaterial3Api::class)

package com.vitalsoft.vanish.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitalsoft.vanish.data.Repo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(nav: Nav) {
    val v = LocalVanish.current
    val scope = rememberCoroutineScope()
    val theme by Repo.theme.collectAsState()
    val alerts by Repo.alerts.collectAsState()

    var name by remember { mutableStateOf(Repo.displayName.value) }
    var url by remember { mutableStateOf(Repo.apiUrl.value) }
    var confirmWipe by remember { mutableStateOf(false) }

    // Hidden developer mode: tap the "Dark" row 5 times. Not stored, so it is gone when you leave this screen.
    var devMode by remember { mutableStateOf(false) }
    var taps by remember { mutableIntStateOf(0) }
    LaunchedEffect(taps) {
        if (taps in 1..4) { delay(3000); taps = 0 }
        if (taps >= 5) { devMode = true; taps = 0 }
    }

    // Save text fields when focus leaves them or the screen closes (not per keystroke: names may end in a space).
    val nameNow by rememberUpdatedState(name)
    val urlNow by rememberUpdatedState(url)
    DisposableEffect(Unit) {
        onDispose {
            Repo.setDisplayName(nameNow)
            if (devMode) Repo.setApiUrl(urlNow)
        }
    }

    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(containerColor = v.bg, topBar = { SimpleTopBar("Settings") { nav.pop() } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(40) }, label = { Text("Default name") },
                    placeholder = { Text("Random guest name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) Repo.setDisplayName(name) }
                )
                Spacer(Modifier.height(6.dp))
                Text("Pre-filled when you create or join a chat. You can still pick a different name every time.", color = v.subtext, fontSize = 13.sp)
            }

            SectionLabel("Theme")
            listOf("system" to "Follow system", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
                Column(Modifier.fillMaxWidth().clickable {
                    Repo.setTheme(key)
                    if (key == "dark") taps++
                }) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = v.text, modifier = Modifier.weight(1f))
                        if (theme == key) Text("✓", color = Palette.Primary, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = v.divider)
                }
            }

            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Message alerts", color = v.text)
                    Text("Notifications for new messages, checked about every 15 minutes while the app is closed. Muted chats are always silent.",
                        color = v.subtext, fontSize = 13.sp)
                }
                Switch(checked = alerts, onCheckedChange = {
                    Repo.setAlerts(it)
                    if (it && Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }

            if (devMode) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = url, onValueChange = { url = it }, label = { Text("Developer: backend URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) Repo.setApiUrl(url) }
                    )
                }
            }

            Column(Modifier.padding(16.dp)) {
                Button(
                    onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Danger, contentColor = Color.White)
                ) { Text("Delete all local chats") }
            }
        }
    }

    if (confirmWipe) ConfirmDialog(
        title = "Delete all local chats?",
        text = "Kept chats on this device are removed for good. Chats stay open for others until they expire.",
        confirm = "Delete everything",
        onConfirm = { confirmWipe = false; scope.launch { Repo.clearAll() } },
        onCancel = { confirmWipe = false }
    )
}
