@file:OptIn(ExperimentalMaterial3Api::class)

package com.vitalsoft.vanish.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitalsoft.vanish.AppInfo
import com.vitalsoft.vanish.BuildConfig

@Composable
fun AboutScreen(nav: Nav) {
    val v = LocalVanish.current
    Scaffold(containerColor = v.bg, topBar = { SimpleTopBar("About") { nav.pop() } }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(88.dp).clip(RoundedCornerShape(22.dp)).background(Palette.Primary), contentAlignment = Alignment.Center) {
                    Text("💨", fontSize = 44.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text(AppInfo.APP_NAME, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = v.text)
                Text("Version ${BuildConfig.VERSION_NAME}", color = v.subtext)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Temporary, anonymous, text-only group chats. No accounts, no phone numbers. Every chat vanishes 24 hours after it starts unless you keep it on your device.",
                    color = v.text, textAlign = TextAlign.Center
                )
            }
            SectionLabel("Developer")
            Text(AppInfo.DEV_NAME, fontWeight = FontWeight.Bold, color = v.text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            LinkRow("Developer website", AppInfo.DEV_WEBSITE)
            LinkRow("Source code (GitHub)", AppInfo.SOURCE_URL)
            LinkRow("Developer on GitHub", AppInfo.DEV_GITHUB)
            LinkRow("Send feedback (website)", AppInfo.FEEDBACK_URL)
            ActionRow("Feedback chat", "Talk to the developer in a public chat") { nav.push(Screen.Join(AppInfo.FEEDBACK_CODE, "Feedback")) }
            ActionRow("Support the project", "Donate or help in other ways") { nav.push(Screen.Donate) }
            Text(
                "Privacy: each chat uses a fresh random ID, so your chats can't be linked to each other. The server only counts devices for statistics and keeps chat messages until they expire.",
                color = v.subtext, fontSize = 13.sp, modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun ActionRow(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(title, color = LocalVanish.current.text)
            Text(sub, color = LocalVanish.current.subtext, fontSize = 12.sp)
        }
        HorizontalDivider(color = LocalVanish.current.divider)
    }
}

@Composable
fun DonateScreen(nav: Nav) {
    val v = LocalVanish.current
    val ctx = LocalContext.current
    Scaffold(containerColor = v.bg, topBar = { SimpleTopBar("Support Vanish") { nav.pop() } }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("❤️", fontSize = 56.sp)
            Text(
                "Vanish is free, open source and has no ads or tracking. It runs on a shoestring backend, so every coffee keeps it alive and helps me build more.",
                color = v.text, textAlign = TextAlign.Center
            )
            AppInfo.DONATE_LINKS.forEach { (label, url) ->
                Button(onClick = { openUrl(ctx, url) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
            }
            Text(
                "Not able to donate? Starring the project on GitHub, sharing the app and reporting bugs all help just as much.",
                color = v.subtext, textAlign = TextAlign.Center, fontSize = 13.sp
            )
        }
    }
}
