package com.vitalsoft.vanish.data

import org.json.JSONObject

/** One row of the local `chats` table. */
data class Chat(
    val chatId: String, val code: String, val name: String, val myUid: String, val myName: String,
    val createdAt: Long, val expiresAt: Long, val status: String,
    val kept: Boolean, val pinned: Boolean, val muted: Boolean,
    val lastSeq: Long, val readSeq: Long, val unread: Int,
    val memberCount: Int, val members: String, val isPublic: Boolean
)

/** A chat plus what the home list needs. [preview] and [lastTs] come from the newest stored message. */
data class ChatItem(val chat: Chat, val preview: String, val lastTs: Long)

/** A stored message. kind: msg | join | leave | admin. */
data class Msg(val seq: Long, val ts: Long, val uid: String, val kind: String, val text: String)

/** A chat member as the server reports it: n = name, c = "#RRGGBB", r = last read seq, l = has left. */
data class Member(val uid: String, val n: String, val c: String, val r: Long, val l: Boolean)

fun parseMembers(json: String?): List<Member> {
    if (json.isNullOrEmpty()) return emptyList()
    return try {
        val o = JSONObject(json)
        val out = ArrayList<Member>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            val m = o.optJSONObject(k) ?: continue
            out += Member(k, m.optString("n", "?"), m.optString("c", "#888888"), m.optLong("r", 0), m.optInt("l", 0) != 0)
        }
        out
    } catch (e: Exception) {
        emptyList()
    }
}

/** A row of the Public tab. */
data class PublicChat(val chatId: String, val code: String, val name: String, val memberCount: Int, val msgCount: Int, val expiresAt: Long)

/** Result of a backend / repository call: [err] is a protocol error code or null. */
class Res<out T>(val err: String?, val value: T?) {
    val ok: Boolean get() = err == null
}
