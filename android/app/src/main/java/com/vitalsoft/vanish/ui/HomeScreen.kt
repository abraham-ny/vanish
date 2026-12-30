@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.vitalsoft.vanish.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitalsoft.vanish.AppInfo
import com.vitalsoft.vanish.core.fmtLeft
import com.vitalsoft.vanish.core.fmtTime
import com.vitalsoft.vanish.core.hashHue
import com.vitalsoft.vanish.core.normalizeCode
import com.vitalsoft.vanish.data.Api
import com.vitalsoft.vanish.data.ChatItem
import com.vitalsoft.vanish.data.PublicChat
import com.vitalsoft.vanish.data.Repo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(nav: Nav, toast: (String) -> Unit) {
    val v = LocalVanish.current
    val chats by Repo.chats.collectAsState()
    val now by rememberNow()
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var topMenu by remember { mutableStateOf(false) }
    var fabMenu by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf<ChatItem?>(null) }

    var publicItems by remember { mutableStateOf<List<PublicChat>?>(null) }
    var publicError by remember { mutableStateOf<String?>(null) }
    var publicLoading by remember { mutableStateOf(false) }
    var publicReload by remember { mutableIntStateOf(0) }

    // Public tab: (re)load when it is shown, when the search changes (debounced) or on refresh.
    LaunchedEffect(tab, query, publicReload) {
        if (tab != 1) return@LaunchedEffect
        delay(if (publicReload == 0 && query.isEmpty()) 0 else 350)
        publicLoading = true
        val r = Repo.publicList(query.trim())
        publicLoading = false
        if (r.ok) { publicItems = r.value; publicError = null } else {
            publicError = Api.friendly(r.err)
            if (publicItems != null) toast(Api.friendly(r.err))
        }
    }

    val unreadTotal = chats.sumOf { it.chat.unread }
    val q = query.trim().lowercase()
    val qCode = normalizeCode(query)
    val filtered = if (q.isEmpty()) chats else chats.filter {
        it.chat.name.lowercase().contains(q) || it.preview.lowercase().contains(q) ||
            (qCode.length >= 2 && it.chat.code.contains(qCode))
    }
    val joinedCodes = chats.filter { it.chat.status == "active" }.map { it.chat.code }.toSet()

    Scaffold(
        containerColor = v.bg,
        topBar = {
            TopAppBar(
                title = { Text("Vanish", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Palette.Primary, titleContentColor = Color.White, actionIconContentColor = Color.White
                ),
                actions = {
                    if (tab == 1) IconButton(onClick = { publicReload++ }) { Icon(Icons.Default.Refresh, "Refresh") }
                    Box {
                        IconButton(onClick = { topMenu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                            DropdownMenuItem(text = { Text("Settings") }, onClick = { topMenu = false; nav.push(Screen.Settings) })
                            DropdownMenuItem(text = { Text("About") }, onClick = { topMenu = false; nav.push(Screen.About) })
                            DropdownMenuItem(text = { Text("Feedback chat") }, onClick = {
                                topMenu = false; nav.push(Screen.Join(AppInfo.FEEDBACK_CODE, "Feedback"))
                            })
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { fabMenu = true }, containerColor = Palette.Primary, contentColor = Color.White) {
                    Icon(Icons.Default.Add, "New chat or join")
                }
                DropdownMenu(expanded = fabMenu, onDismissRequest = { fabMenu = false }) {
                    DropdownMenuItem(text = { Text("New chat") }, onClick = { fabMenu = false; nav.push(Screen.NewChat) })
                    DropdownMenuItem(text = { Text("Join with code") }, onClick = { fabMenu = false; nav.push(Screen.Join()) })
                }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = tab, containerColor = v.surface, contentColor = Palette.Primary) {
                Tab(selected = tab == 0, onClick = { tab = 0; query = "" },
                    text = { Text(if (unreadTotal > 0) "Chats ($unreadTotal)" else "Chats") })
                Tab(selected = tab == 1, onClick = { tab = 1; query = "" }, text = { Text("Public") })
            }

            OutlinedTextField(
                value = query, onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(if (tab == 1) "Search public chats" else "Search chats by name, code or text") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear") } },
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).onFocusChanged { searchFocused = it.isFocused }
            )

            // Dropdown suggestions while typing: tap one to jump straight into that chat.
            if (tab == 0 && searchFocused && q.isNotEmpty() && filtered.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = CardDefaults.cardColors(containerColor = v.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    filtered.take(5).forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(onClick = { nav.openChat(item.chat.chatId) }).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(item.chat.name, hueColor(hashHue(item.chat.chatId)), 28.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(item.chat.name, color = v.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (tab == 0) {
                if (chats.isEmpty()) {
                    EmptyState("💨", "No chats yet", "Tap + to start a temporary chat or join one with a code. No account, no trace after 24 hours.")
                } else if (filtered.isEmpty()) {
                    EmptyState("🔍", "No matching chats", "")
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                        items(filtered, key = { it.chat.chatId }) { item ->
                            ChatRowView(item, now, onOpen = { nav.openChat(item.chat.chatId) },
                                onPin = { scope.launch { Repo.setPinned(item.chat.chatId, !item.chat.pinned) } },
                                onMute = { scope.launch { Repo.setMuted(item.chat.chatId, !item.chat.muted) } },
                                onLeave = { leaving = item })
                        }
                    }
                }
            } else {
                val list = publicItems
                when {
                    list == null && publicError != null -> EmptyState("📡", publicError ?: "", "")
                    list == null -> EmptyState("⏳", "Loading…", "")
                    list.isEmpty() -> EmptyState("🔎", publicError ?: "No public chats right now.",
                        "Create one and switch on “List in Public chats”.")
                    else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                        items(list, key = { it.chatId.ifEmpty { it.code } }) { p ->
                            val mine = chats.firstOrNull { it.chat.status == "active" && it.chat.code == p.code }
                            PublicRow(p, now, joined = p.code in joinedCodes) {
                                if (mine != null) nav.openChat(mine.chat.chatId) else nav.push(Screen.Join(p.code, p.name))
                            }
                        }
                    }
                }
            }
        }
    }

    leaving?.let { item ->
        val ended = Repo.isExpired(item.chat)
        ConfirmDialog(
            title = if (ended) "Delete “${item.chat.name}”?" else "Leave “${item.chat.name}”?",
            text = if (ended) "The local copy will be removed from this device." else "You will stop getting its messages. Others stay in the chat.",
            confirm = if (ended) "Delete" else "Leave",
            onConfirm = {
                leaving = null
                scope.launch { val r = Repo.leaveChat(item.chat.chatId); if (!r.ok) toast(Api.friendly(r.err)) }
            },
            onCancel = { leaving = null }
        )
    }
}

@Composable
private fun EmptyState(emoji: String, title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(emoji, fontSize = 48.sp)
        Spacer(Modifier.size(12.dp))
        Text(title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = LocalVanish.current.text)
        if (body.isNotEmpty()) {
            Spacer(Modifier.size(6.dp))
            Text(body, textAlign = TextAlign.Center, color = LocalVanish.current.subtext)
        }
    }
}

@Composable
private fun ChatRowView(item: ChatItem, now: Long, onOpen: () -> Unit, onPin: () -> Unit, onMute: () -> Unit, onLeave: () -> Unit) {
    val v = LocalVanish.current
    val c = item.chat
    val ended = Repo.isExpired(c, now)
    var menu by remember { mutableStateOf(false) }
    Box {
        Column {
            Row(
                Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClick = { menu = true })
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(c.name, hueColor(hashHue(c.chatId)), 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, fontWeight = FontWeight.Bold, color = v.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (c.pinned) Text(" 📌", fontSize = 12.sp)
                        if (c.muted) Text(" 🔕", fontSize = 12.sp)
                    }
                    Text(item.preview, color = v.subtext, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            ended -> if (c.kept) "Kept • read-only" else "Ended"
                            c.kept -> "Kept • " + fmtLeft(c.expiresAt, now)
                            else -> fmtLeft(c.expiresAt, now)
                        },
                        color = if (ended) v.subtext else Palette.Primary, fontSize = 12.sp, maxLines = 1
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(fmtTime(if (item.lastTs > 0) item.lastTs else c.createdAt, now), color = v.subtext, fontSize = 12.sp)
                    if (c.unread > 0) {
                        Spacer(Modifier.size(4.dp))
                        Box(
                            Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 22.dp).clip(CircleShape).background(Palette.Primary).padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(if (c.unread > 99) "99+" else c.unread.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            HorizontalDivider(color = v.divider)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(if (c.pinned) "Unpin" else "Pin") }, onClick = { menu = false; onPin() })
            DropdownMenuItem(text = { Text(if (c.muted) "Unmute" else "Mute") }, onClick = { menu = false; onMute() })
            DropdownMenuItem(text = { Text(if (ended) "Delete" else "Leave", color = Palette.Danger) }, onClick = { menu = false; onLeave() })
        }
    }
}

@Composable
private fun PublicRow(p: PublicChat, now: Long, joined: Boolean, onClick: () -> Unit) {
    val v = LocalVanish.current
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name, hueColor(hashHue(p.chatId.ifEmpty { p.code })), 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, fontWeight = FontWeight.Bold, color = v.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${p.memberCount} members • ${p.msgCount} messages • ${fmtLeft(p.expiresAt, now)}", color = v.subtext, fontSize = 12.sp, maxLines = 2)
            }
            Spacer(Modifier.width(8.dp))
            if (joined) TextButton(onClick = onClick) { Text("✓ Joined") }
            else Button(onClick = onClick) { Text("Join") }
        }
        HorizontalDivider(color = v.divider)
    }
}
