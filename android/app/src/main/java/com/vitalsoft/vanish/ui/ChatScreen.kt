@file:OptIn(ExperimentalMaterial3Api::class)

package com.vitalsoft.vanish.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitalsoft.vanish.core.Span
import com.vitalsoft.vanish.core.fmtLeft
import com.vitalsoft.vanish.core.fmtTime
import com.vitalsoft.vanish.core.parseHexColor
import com.vitalsoft.vanish.core.parseRich
import com.vitalsoft.vanish.data.Api
import com.vitalsoft.vanish.data.Chat
import com.vitalsoft.vanish.data.Member
import com.vitalsoft.vanish.data.Msg
import com.vitalsoft.vanish.data.Repo
import com.vitalsoft.vanish.data.parseMembers
import kotlinx.coroutines.launch

private const val MAX_TEXT = 500

@Composable
fun ChatScreen(id: String, nav: Nav, toast: (String) -> Unit) {
    val v = LocalVanish.current
    val scope = rememberCoroutineScope()
    val rev by Repo.rev.collectAsState()
    val now by rememberNow()

    var chat by remember { mutableStateOf<Chat?>(null) }
    var msgs by remember { mutableStateOf<List<Msg>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var showInvite by remember { mutableStateOf(false) }
    var showMembers by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var readersFor by remember { mutableStateOf<Msg?>(null) }

    LaunchedEffect(id) { Repo.openChat(id) }
    DisposableEffect(id) { onDispose { Repo.closeChatAsync(id) } }

    LaunchedEffect(id, rev) {
        val c = Repo.chat(id)
        if (c == null) { if (nav.top == Screen.Chat(id)) nav.pop(); return@LaunchedEffect }
        chat = c
        msgs = Repo.messages(id)
        loaded = true
    }

    val c = chat
    val members: List<Member> = remember(c?.members) { parseMembers(c?.members) }
    val byUid = remember(members) { members.associateBy { it.uid } }
    val names = remember(members) { members.filter { !it.l }.map { it.n } }
    val ended = c != null && Repo.isExpired(c, now)

    fun readers(seq: Long, author: String) = members.filter { it.uid != author && !it.l && it.r >= seq }

    // @mention suggestions: the text after the last "@" is a prefix of a current member's name.
    val at = text.lastIndexOf('@')
    val mentionQ = if (at >= 0 && (at == 0 || text[at - 1].isWhitespace())) text.substring(at + 1) else null
    val candidates = if (c != null && mentionQ != null && mentionQ.length <= 20 && !mentionQ.contains('\n'))
        members.filter { !it.l && it.uid != c.myUid && it.n.startsWith(mentionQ, ignoreCase = true) }.take(6) else emptyList()

    fun send() {
        val t = text.trim()
        if (t.isEmpty() || sending) return
        sending = true
        scope.launch {
            val r = Repo.sendMessage(id, t.take(MAX_TEXT))
            sending = false
            if (r.ok) text = "" else toast(Api.friendly(r.err))
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = v.bg,
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = {
                    Column {
                        Text(c?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        if (c != null) Text(
                            c.memberCount.toString() + (if (c.memberCount == 1) " member" else " members") + " • " +
                                (if (ended) "read-only" else fmtLeft(c.expiresAt, now)),
                            fontSize = 12.sp, maxLines = 1
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Palette.Primary, titleContentColor = Color.White,
                    navigationIconContentColor = Color.White, actionIconContentColor = Color.White
                ),
                actions = {
                    if (c != null && !ended) IconButton(onClick = { showInvite = true }) { Icon(Icons.Default.Share, "Invite") }
                    IconButton(onClick = { showMembers = true }) { Icon(Icons.Default.Person, "Members") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(if (c?.muted == true) "Unmute" else "Mute") },
                                onClick = { menu = false; scope.launch { Repo.setMuted(id, c?.muted != true) } })
                            DropdownMenuItem(text = { Text(if (c?.pinned == true) "Unpin" else "Pin") },
                                onClick = { menu = false; scope.launch { Repo.setPinned(id, c?.pinned != true) } })
                            DropdownMenuItem(text = { Text(if (ended) "Delete from device" else "Leave chat", color = Palette.Danger) },
                                onClick = { menu = false; confirmLeave = true })
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(Modifier.background(v.surface).navigationBarsPadding()) {
                if (ended) {
                    Text("This chat is read-only", color = v.subtext, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(16.dp))
                } else {
                    if (candidates.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            candidates.forEach { m ->
                                Text("@" + m.n, color = v.text,
                                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(v.chip)
                                        .clickable { text = text.substring(0, at) + "@" + m.n + " " }
                                        .padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = text, onValueChange = { text = it.take(MAX_TEXT) },
                            placeholder = { Text("Message (type @ to mention)") },
                            maxLines = 5, shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { send() }, enabled = text.isNotBlank() && !sending) {
                            Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = if (text.isNotBlank() && !sending) Palette.Primary else v.subtext)
                        }
                    }
                }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (c != null && (ended || c.expiresAt > 0)) {
                Row(Modifier.fillMaxWidth().background(v.chip).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (ended) (if (c.kept) "Ended • kept on this device, read-only" else "Ended • removed when you leave unless kept")
                        else if (c.kept) "Disappears ${fmtLeft(c.expiresAt, now)} • will be kept on this device"
                        else "Disappears for everyone: ${fmtLeft(c.expiresAt, now)}",
                        color = v.text, fontSize = 13.sp, maxLines = 2, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (c.kept) "★ Kept" else "☆ Keep chat", color = Palette.Primary, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.clickable { scope.launch { Repo.setKept(id, !c.kept) } }.padding(6.dp)
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (loaded && msgs.isEmpty()) {
                    Text("No messages yet.\nSay hi 👋", color = v.subtext, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center))
                }
                LazyColumn(
                    Modifier.fillMaxSize(), reverseLayout = true,                    // index 0 (newest) sits at the bottom
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)
                ) {
                    items(msgs, key = { it.seq }) { m ->
                        MessageBubble(
                            m = m, mine = c != null && m.uid == c.myUid, author = byUid[m.uid], names = names,
                            readCount = readers(m.seq, m.uid).size, now = now,
                            onReaders = { readersFor = m }
                        )
                    }
                }
            }
        }
    }

    if (showInvite && c != null) InviteDialog(c.code, c.name, onClose = { showInvite = false }, onToast = toast)

    if (showMembers) {
        val entries = members.filter { !it.l }.map {
            PersonEntry(if (c != null && it.uid == c.myUid) it.n + " (you)" else it.n, Color(parseHexColor(it.c, 0xFF888888.toInt())))
        }
        PeopleDialog("Members (${entries.size})", entries, "No members", onClose = { showMembers = false })
    }

    readersFor?.let { m ->
        val entries = readers(m.seq, m.uid).map { PersonEntry(it.n, Color(parseHexColor(it.c, 0xFF888888.toInt()))) }
        PeopleDialog("Read by ${entries.size}", entries, "Nobody has read this yet.", onClose = { readersFor = null })
    }

    if (confirmLeave) {
        ConfirmDialog(
            title = if (ended) "Delete from this device?" else "Leave this chat?",
            text = if (ended) "The local copy will be removed." else "You will stop getting its messages. Others stay in the chat.",
            confirm = if (ended) "Delete" else "Leave",
            onConfirm = {
                confirmLeave = false
                scope.launch {
                    val r = Repo.leaveChat(id)
                    if (r.ok) { if (nav.top == Screen.Chat(id)) nav.pop() } else toast(Api.friendly(r.err))
                }
            },
            onCancel = { confirmLeave = false }
        )
    }
}

@Composable
private fun MessageBubble(m: Msg, mine: Boolean, author: Member?, names: List<String>, readCount: Int, now: Long, onReaders: () -> Unit) {
    val v = LocalVanish.current
    val ctx = LocalContext.current

    if (m.kind != "msg") {
        Text(
            (if (m.kind == "admin") "📢 " else "") + m.text,
            color = v.subtext, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        )
        return
    }

    val bodyColor = if (mine) Color.White else v.text
    val linkColor = if (mine) Color.White else v.link
    val mentionColor = if (mine) Color.White else v.mention
    val annotated = remember(m.text, names, mine, v.dark) {
        buildAnnotatedString {
            for (s in parseRich(m.text, names)) when (s) {
                is Span.Text -> append(s.text)
                is Span.Mention -> withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.Bold)) { append(s.text) }
                is Span.Link -> {
                    pushStringAnnotation("URL", s.href)
                    withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) { append(s.label) }
                    pop()
                }
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp))
                .background(if (mine) Palette.Primary else v.bubbleOther).padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (!mine) Text(
                author?.n ?: "?", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = Color(parseHexColor(author?.c, 0xFF888888.toInt()))
            )
            ClickableText(
                text = annotated, style = TextStyle(color = bodyColor, fontSize = 16.sp),
                onClick = { off -> annotated.getStringAnnotations("URL", off, off).firstOrNull()?.let { openUrl(ctx, it.item) } }
            )
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val sub = if (mine) Color(0xFFDDEEFF) else v.subtext
                Text(fmtTime(m.ts, now), color = sub, fontSize = 11.sp)
                Text("✓ Read by $readCount", color = sub, fontSize = 11.sp, textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onReaders))
            }
        }
    }
}
