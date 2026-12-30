package com.vitalsoft.vanish.data

import android.content.ContentValues
import android.content.Context
import com.vitalsoft.vanish.BuildConfig
import com.vitalsoft.vanish.Notifier
import com.vitalsoft.vanish.PollJobService
import com.vitalsoft.vanish.core.normalizeCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Single source of truth: settings, the local chat cache (SQLite) and the sync loop against the Apps Script
 * backend. Every chat has its own member uuid (myUid) so nothing links your chats together except this device's
 * local database. Same behaviour as lib/Store.qml.
 */
object Repo {
    private lateinit var app: Context
    private lateinit var db: Db
    private var started = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dbLock = Mutex()          // read-modify-write sections on the local database

    // ---- settings
    var deviceId: String = ""
        private set
    private val _displayName = MutableStateFlow("")
    private val _theme = MutableStateFlow("system")      // system | light | dark
    private val _apiUrl = MutableStateFlow("")
    private val _alerts = MutableStateFlow(true)
    val displayName: StateFlow<String> = _displayName.asStateFlow()
    val theme: StateFlow<String> = _theme.asStateFlow()
    val apiUrl: StateFlow<String> = _apiUrl.asStateFlow()
    val alerts: StateFlow<Boolean> = _alerts.asStateFlow()

    // ---- state
    private val _chats = MutableStateFlow<List<ChatItem>>(emptyList())
    val chats: StateFlow<List<ChatItem>> = _chats.asStateFlow()

    /** Bumps whenever some chat's data (messages, members, read marks, flags) changed. */
    private val _rev = MutableStateFlow(0)
    val rev: StateFlow<Int> = _rev.asStateFlow()

    /** Whether the app is on screen. Messages that arrive while it is not become notifications. */
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    @Volatile var openChatId: String = ""
        private set

    /** Short texts for a snackbar. */
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<String> = _events.asSharedFlow()

    @Volatile private var slowBusy = false
    @Volatile private var fastBusy = false

    fun newId(): String = UUID.randomUUID().toString()

    // ------------------------------------------------------------------ setup

    /** Cheap and idempotent: safe from an Activity, a Service or a JobService. */
    @Synchronized
    fun init(context: Context) {
        if (started) return
        app = context.applicationContext
        db = Db(app)
        deviceId = db.getSetting("deviceId", "")
        if (deviceId.isEmpty()) { deviceId = newId(); db.setSetting("deviceId", deviceId) }
        _displayName.value = db.getSetting("displayName", "")
        _theme.value = db.getSetting("theme", "system")
        _apiUrl.value = db.getSetting("apiUrl", BuildConfig.API_URL)
        _alerts.value = db.getSetting("alerts", "1") == "1"

        // Drop expired chats that were not kept (e.g. they expired while the app was closed).
        for (c in db.allChats()) if (c.status != "active" && !c.kept) db.deleteChat(c.chatId)
        _chats.value = db.chatItems()
        started = true

        scope.launch {
            request(JSONObject().put("action", "register").put("deviceId", deviceId)
                .put("platform", "android").put("version", BuildConfig.VERSION_NAME))
            syncAll()
        }
    }

    fun setTheme(v: String) { _theme.value = v; scope.launch { db.setSetting("theme", v) } }
    fun setDisplayName(v: String) { val t = v.trim(); _displayName.value = t; scope.launch { db.setSetting("displayName", t) } }
    fun setApiUrl(v: String) { val t = v.trim(); _apiUrl.value = t; scope.launch { db.setSetting("apiUrl", t) } }
    fun setAlerts(v: Boolean) {
        _alerts.value = v
        scope.launch { db.setSetting("alerts", if (v) "1" else "0") }
        if (v) PollJobService.schedule(app) else PollJobService.cancel(app)
    }

    fun setVisible(v: Boolean) { _visible.value = v }

    // ------------------------------------------------------------------ network

    private suspend fun request(body: JSONObject): ApiReply = withContext(Dispatchers.IO) { Api.call(_apiUrl.value, body) }

    // ------------------------------------------------------------------ local model

    private suspend fun refreshChats() {
        val items = withContext(Dispatchers.IO) { db.chatItems() }
        _chats.value = items
    }

    private fun bump() { _rev.value = _rev.value + 1 }

    suspend fun chat(id: String): Chat? = withContext(Dispatchers.IO) { db.chat(id) }

    /** Newest first. */
    suspend fun messages(chatId: String, limit: Int = 300): List<Msg> = withContext(Dispatchers.IO) { db.messages(chatId, limit) }

    fun isExpired(c: Chat, now: Long = System.currentTimeMillis()): Boolean =
        c.status != "active" || (c.expiresAt in 1..now)

    private suspend fun patch(id: String, build: ContentValues.() -> Unit) {
        withContext(Dispatchers.IO) { db.updateChat(id, ContentValues().apply(build)) }
    }

    suspend fun setKept(id: String, v: Boolean) { patch(id) { put("kept", if (v) 1 else 0) }; refreshChats(); bump() }
    suspend fun setMuted(id: String, v: Boolean) { patch(id) { put("muted", if (v) 1 else 0) }; refreshChats(); bump() }
    suspend fun setPinned(id: String, v: Boolean) { patch(id) { put("pinned", if (v) 1 else 0) }; refreshChats(); bump() }

    suspend fun deleteLocal(id: String) {
        withContext(Dispatchers.IO) { db.deleteChat(id) }
        refreshChats(); bump()
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) { db.wipe() }
        openChatId = ""
        refreshChats(); bump()
    }

    // ------------------------------------------------------------------ open / close

    private fun isOpen(id: String) = _visible.value && openChatId == id

    suspend fun openChat(id: String) {
        openChatId = id
        withContext(Dispatchers.IO) {
            dbLock.withLock {
                val c = db.chat(id)
                if (c != null) db.updateChat(id, ContentValues().apply { put("readSeq", c.lastSeq); put("unread", 0) })
            }
        }
        Notifier.clear(app, id)
        refreshChats()
        syncOpen()
    }

    /** Only acts if [id] is still the open chat, so a late close of chat A cannot close chat B. */
    suspend fun closeChat(id: String) {
        if (openChatId == id) openChatId = ""
        withContext(Dispatchers.IO) {
            dbLock.withLock {
                val c = db.chat(id)
                if (c != null && c.status != "active" && !c.kept) db.deleteChat(id)
            }
        }
        refreshChats(); bump()
    }

    /** For screens that are being disposed (their own coroutine scope is already cancelled). */
    fun closeChatAsync(id: String) { scope.launch { closeChat(id) } }

    // ------------------------------------------------------------------ server actions

    private fun saveFromView(v: JSONObject, uid: String, display: String) {
        val chatId = v.getString("chatId")
        val members = v.optJSONObject("members") ?: JSONObject()
        val mine = members.optJSONObject(uid)?.optString("n", display) ?: display
        val existing = db.chat(chatId)
        if (existing != null) {
            db.updateChat(chatId, ContentValues().apply {
                put("name", v.optString("name")); put("code", v.optString("code")); put("expiresAt", v.optLong("expiresAt"))
                put("memberCount", v.optInt("memberCount")); put("members", members.toString())
                put("isPublic", if (v.optBoolean("isPublic")) 1 else 0); put("status", "active")
            })
            return
        }
        db.insertChat(Chat(
            chatId = chatId, code = v.optString("code"), name = v.optString("name"), myUid = uid, myName = mine,
            createdAt = v.optLong("createdAt"), expiresAt = v.optLong("expiresAt"), status = "active",
            kept = false, pinned = false, muted = false, lastSeq = 0, readSeq = 0, unread = 0,
            memberCount = v.optInt("memberCount"), members = members.toString(), isPublic = v.optBoolean("isPublic")
        ))
    }

    /** Creates a chat on the server, stores it locally and pulls its first messages. Result value = chatId. */
    suspend fun createChat(name: String, display: String, isPublic: Boolean): Res<String> {
        val uid = newId()
        val r = request(JSONObject().put("action", "createChat").put("deviceId", deviceId).put("uid", uid)
            .put("display", display).put("name", name).put("isPublic", isPublic))
        val v = r.data as? JSONObject
        if (r.err != null || v == null) return Res(r.err ?: "network", null)
        withContext(Dispatchers.IO) { dbLock.withLock { saveFromView(v, uid, display) } }
        refreshChats()
        val id = v.getString("chatId")
        syncItems(listOf(item(id, uid, 0, 0)))
        return Res(null, id)
    }

    suspend fun joinChat(code: String, display: String): Res<String> {
        val have = withContext(Dispatchers.IO) { db.findActiveByCode(normalizeCode(code)) }
        if (have != null) return Res(null, have)
        val uid = newId()
        val r = request(JSONObject().put("action", "joinChat").put("deviceId", deviceId).put("uid", uid)
            .put("display", display).put("code", code))
        val v = r.data as? JSONObject
        if (r.err != null || v == null) return Res(r.err ?: "network", null)
        withContext(Dispatchers.IO) { dbLock.withLock { saveFromView(v, uid, display) } }
        refreshChats()
        val id = v.getString("chatId")
        syncItems(listOf(item(id, uid, 0, 0)))
        return Res(null, id)
    }

    /** Local chat id for an invite code, or null (used by the Public tab's "Joined" state). */
    suspend fun localChatIdForCode(code: String): String? = withContext(Dispatchers.IO) { db.findActiveByCode(normalizeCode(code)) }

    suspend fun sendMessage(chatId: String, text: String): Res<Unit> {
        val c = chat(chatId) ?: return Res("not_found", null)
        val r = request(JSONObject().put("action", "send").put("uid", c.myUid).put("chatId", chatId).put("text", text))
        val m = r.data as? JSONObject
        if (r.err != null || m == null) return Res(r.err ?: "network", null)
        // Stored without touching lastSeq so the next sync still fetches anything older from others.
        withContext(Dispatchers.IO) {
            dbLock.withLock { db.insertMessages(chatId, listOf(parseMsg(m))) }
        }
        refreshChats(); bump()
        return Res(null, Unit)
    }

    suspend fun leaveChat(id: String): Res<Unit> {
        val c = chat(id) ?: return Res(null, Unit)
        if (!isExpired(c)) {
            val r = request(JSONObject().put("action", "leave").put("uid", c.myUid).put("chatId", id))
            if (r.err != null && r.err != "not_found") return Res(r.err, null)
        }
        withContext(Dispatchers.IO) {
            dbLock.withLock {
                if (c.kept) db.updateChat(id, ContentValues().apply { put("status", "left"); put("unread", 0) })
                else db.deleteChat(id)
            }
        }
        if (openChatId == id) openChatId = ""
        refreshChats(); bump()
        return Res(null, Unit)
    }

    suspend fun publicList(q: String): Res<List<PublicChat>> {
        val r = request(JSONObject().put("action", "publicList").put("q", q))
        val arr = r.data as? JSONArray
        if (r.err != null || arr == null) return Res(r.err ?: "network", null)
        val out = ArrayList<PublicChat>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += PublicChat(o.optString("chatId"), o.optString("code"), o.optString("name"),
                o.optInt("memberCount"), o.optInt("msgCount"), o.optLong("expiresAt"))
        }
        return Res(null, out)
    }

    // ------------------------------------------------------------------ sync

    private fun item(chatId: String, uid: String, after: Long, read: Long) =
        JSONObject().put("chatId", chatId).put("uid", uid).put("after", after).put("read", read)

    private fun itemFor(c: Chat) = item(c.chatId, c.myUid, c.lastSeq, if (isOpen(c.chatId)) c.lastSeq else c.readSeq)

    suspend fun syncOpen() {
        val id = openChatId
        if (id.isEmpty() || fastBusy) return
        val c = chat(id) ?: return
        if (c.status != "active") return
        fastBusy = true
        try { syncItems(listOf(itemFor(c))) } finally { fastBusy = false }
    }

    suspend fun syncAll() {
        if (slowBusy) return
        val items = withContext(Dispatchers.IO) {
            db.allChats().filter { it.status == "active" && (!_visible.value || it.chatId != openChatId) }
        }.map { itemFor(it) }
        if (items.isEmpty()) return
        slowBusy = true
        try { items.chunked(12).forEach { syncItems(it) } } finally { slowBusy = false }
    }

    private suspend fun syncItems(items: List<JSONObject>): String? {
        if (items.isEmpty()) return null
        val r = request(JSONObject().put("action", "sync").put("items", JSONArray(items)))
        val arr = r.data as? JSONArray
        if (r.err != null || arr == null) return r.err ?: "network"
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { apply(it) }
        return null
    }

    private fun parseMsg(o: JSONObject) = Msg(o.optLong("s"), o.optLong("t"), o.optString("u"), o.optString("k", "msg"), o.optString("x"))

    private suspend fun markEnded(c: Chat, status: String) {
        withContext(Dispatchers.IO) {
            dbLock.withLock {
                if (c.kept || isOpen(c.chatId)) {
                    db.updateChat(c.chatId, ContentValues().apply { put("status", status); put("unread", 0) })
                } else {
                    db.deleteChat(c.chatId)
                    if (_alerts.value) _events.tryEmit("“${c.name}” expired and was removed")
                }
            }
        }
        refreshChats(); bump()
    }

    private data class Alert(val chat: Chat, val who: String, val text: String)

    private suspend fun apply(r: JSONObject) {
        val chatId = r.optString("chatId")
        if (chatId.isEmpty()) return
        val status = r.optString("status")
        val c0 = chat(chatId) ?: return
        if (status == "expired" || status == "gone") { markEnded(c0, "expired"); return }
        if (status == "left") { markEnded(c0, "left"); return }
        if (status != "active") return

        var alert: Alert? = null
        var changed = false
        withContext(Dispatchers.IO) {
            dbLock.withLock {
                val c = db.chat(chatId) ?: return@withLock
                val open = isOpen(chatId)
                val arr = r.optJSONArray("messages") ?: JSONArray()
                val msgs = ArrayList<Msg>()
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { msgs += parseMsg(it) }
                db.insertMessages(chatId, msgs)

                val membersObj = r.optJSONObject("members") ?: JSONObject()
                val membersJson = membersObj.toString()
                val newName = r.optString("name", c.name)
                var lastSeq = c.lastSeq
                var add = 0
                var last: Msg? = null
                for (m in msgs) {
                    if (m.seq > lastSeq) lastSeq = m.seq
                    if (m.kind == "msg") { last = m; if (m.uid != c.myUid) add++ }
                }
                val unread = when {
                    open -> 0
                    add > 0 -> c.unread + add
                    else -> c.unread
                }
                db.updateChat(chatId, ContentValues().apply {
                    put("name", newName); put("expiresAt", r.optLong("expiresAt", c.expiresAt))
                    put("memberCount", r.optInt("memberCount", c.memberCount)); put("members", membersJson)
                    put("isPublic", if (r.optBoolean("isPublic")) 1 else 0)
                    put("lastSeq", lastSeq); put("unread", unread)
                    if (open) put("readSeq", lastSeq)
                })
                if (add > 0 && !open && !c.muted && _alerts.value && last != null) {
                    val who = membersObj.optJSONObject(last.uid)?.optString("n") ?: "?"
                    alert = Alert(c.copy(name = newName), who, last.text)
                }
                changed = msgs.isNotEmpty() || membersJson != c.members || newName != c.name || r.optInt("memberCount", c.memberCount) != c.memberCount
            }
        }
        if (changed) { refreshChats(); bump() }
        alert?.let {
            val line = it.who + ": " + it.text.take(120)
            if (_visible.value) _events.tryEmit(it.chat.name + " • " + line.take(80))
            else Notifier.message(app, it.chat.chatId, it.chat.name, line)
        }
    }
}
