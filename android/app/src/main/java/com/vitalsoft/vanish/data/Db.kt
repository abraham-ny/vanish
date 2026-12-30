package com.vitalsoft.vanish.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.vitalsoft.vanish.core.previewLine

/** Local storage. Same schema as the Ubuntu Touch app (settings, chats, messages). All calls are blocking. */
class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "vanish.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS settings(k TEXT PRIMARY KEY, v TEXT)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS chats(" +
                "chatId TEXT PRIMARY KEY, code TEXT, name TEXT, myUid TEXT, myName TEXT, " +
                "createdAt INTEGER, expiresAt INTEGER, status TEXT, " +
                "kept INTEGER DEFAULT 0, pinned INTEGER DEFAULT 0, muted INTEGER DEFAULT 0, " +
                "lastSeq INTEGER DEFAULT 0, readSeq INTEGER DEFAULT 0, unread INTEGER DEFAULT 0, " +
                "memberCount INTEGER DEFAULT 0, members TEXT DEFAULT '{}', isPublic INTEGER DEFAULT 0)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS messages(" +
                "chatId TEXT, seq INTEGER, ts INTEGER, uid TEXT, kind TEXT, text TEXT, " +
                "PRIMARY KEY(chatId, seq))"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    // ---- settings

    fun getSetting(key: String, def: String): String =
        readableDatabase.rawQuery("SELECT v FROM settings WHERE k=?", arrayOf(key)).use {
            if (it.moveToFirst()) it.getString(0) ?: def else def
        }

    fun setSetting(key: String, value: String) {
        val cv = ContentValues().apply { put("k", key); put("v", value) }
        writableDatabase.insertWithOnConflict("settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ---- chats

    private fun Cursor.chat(): Chat = Chat(
        chatId = getString(getColumnIndexOrThrow("chatId")),
        code = getString(getColumnIndexOrThrow("code")) ?: "",
        name = getString(getColumnIndexOrThrow("name")) ?: "",
        myUid = getString(getColumnIndexOrThrow("myUid")) ?: "",
        myName = getString(getColumnIndexOrThrow("myName")) ?: "",
        createdAt = getLong(getColumnIndexOrThrow("createdAt")),
        expiresAt = getLong(getColumnIndexOrThrow("expiresAt")),
        status = getString(getColumnIndexOrThrow("status")) ?: "active",
        kept = getInt(getColumnIndexOrThrow("kept")) != 0,
        pinned = getInt(getColumnIndexOrThrow("pinned")) != 0,
        muted = getInt(getColumnIndexOrThrow("muted")) != 0,
        lastSeq = getLong(getColumnIndexOrThrow("lastSeq")),
        readSeq = getLong(getColumnIndexOrThrow("readSeq")),
        unread = getInt(getColumnIndexOrThrow("unread")),
        memberCount = getInt(getColumnIndexOrThrow("memberCount")),
        members = getString(getColumnIndexOrThrow("members")) ?: "{}",
        isPublic = getInt(getColumnIndexOrThrow("isPublic")) != 0
    )

    /** Home list: pinned first, then by newest activity. The preview is read from the newest stored message. */
    fun chatItems(): List<ChatItem> {
        val sql = "SELECT c.*, " +
            "(SELECT text FROM messages m WHERE m.chatId = c.chatId ORDER BY m.seq DESC LIMIT 1) AS pvText, " +
            "(SELECT kind FROM messages m WHERE m.chatId = c.chatId ORDER BY m.seq DESC LIMIT 1) AS pvKind, " +
            "(SELECT uid  FROM messages m WHERE m.chatId = c.chatId ORDER BY m.seq DESC LIMIT 1) AS pvUid, " +
            "(SELECT ts   FROM messages m WHERE m.chatId = c.chatId ORDER BY m.seq DESC LIMIT 1) AS pvTs " +
            "FROM chats c ORDER BY c.pinned DESC, " +
            "CASE WHEN COALESCE(pvTs, 0) > c.createdAt THEN pvTs ELSE c.createdAt END DESC"
        val out = ArrayList<ChatItem>()
        readableDatabase.rawQuery(sql, null).use { cur ->
            val iText = cur.getColumnIndexOrThrow("pvText")
            val iKind = cur.getColumnIndexOrThrow("pvKind")
            val iUid = cur.getColumnIndexOrThrow("pvUid")
            val iTs = cur.getColumnIndexOrThrow("pvTs")
            while (cur.moveToNext()) {
                val c = cur.chat()
                val text = if (cur.isNull(iText)) null else cur.getString(iText)
                val kind = if (cur.isNull(iKind)) null else cur.getString(iKind)
                val uid = if (cur.isNull(iUid)) null else cur.getString(iUid)
                val author = if (kind == "msg" && uid != null && uid != c.myUid)
                    parseMembers(c.members).firstOrNull { it.uid == uid }?.n else null
                out += ChatItem(c, previewLine(text, kind, uid, c.myUid, c.myName, author), if (cur.isNull(iTs)) 0L else cur.getLong(iTs))
            }
        }
        return out
    }

    fun chat(id: String): Chat? =
        readableDatabase.rawQuery("SELECT * FROM chats WHERE chatId=?", arrayOf(id)).use {
            if (it.moveToFirst()) it.chat() else null
        }

    fun allChats(): List<Chat> =
        readableDatabase.rawQuery("SELECT * FROM chats", null).use { cur ->
            val out = ArrayList<Chat>()
            while (cur.moveToNext()) out += cur.chat()
            out
        }

    fun findActiveByCode(normalizedCode: String): String? =
        readableDatabase.rawQuery("SELECT chatId FROM chats WHERE code=? AND status='active'", arrayOf(normalizedCode)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    fun insertChat(c: Chat) {
        val cv = ContentValues().apply {
            put("chatId", c.chatId); put("code", c.code); put("name", c.name)
            put("myUid", c.myUid); put("myName", c.myName)
            put("createdAt", c.createdAt); put("expiresAt", c.expiresAt); put("status", c.status)
            put("kept", if (c.kept) 1 else 0); put("pinned", if (c.pinned) 1 else 0); put("muted", if (c.muted) 1 else 0)
            put("lastSeq", c.lastSeq); put("readSeq", c.readSeq); put("unread", c.unread)
            put("memberCount", c.memberCount); put("members", c.members); put("isPublic", if (c.isPublic) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("chats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Column names come from code, never from user input. */
    fun updateChat(id: String, cv: ContentValues) {
        if (cv.size() == 0) return
        writableDatabase.update("chats", cv, "chatId=?", arrayOf(id))
    }

    fun deleteChat(id: String) {
        val w = writableDatabase
        w.beginTransaction()
        try {
            w.delete("messages", "chatId=?", arrayOf(id))
            w.delete("chats", "chatId=?", arrayOf(id))
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    fun wipe() {
        val w = writableDatabase
        w.beginTransaction()
        try {
            w.delete("messages", null, null)
            w.delete("chats", null, null)
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    // ---- messages

    fun insertMessages(chatId: String, list: List<Msg>) {
        if (list.isEmpty()) return
        val w = writableDatabase
        w.beginTransaction()
        try {
            for (m in list) {
                val cv = ContentValues().apply {
                    put("chatId", chatId); put("seq", m.seq); put("ts", m.ts)
                    put("uid", m.uid); put("kind", m.kind); put("text", m.text)
                }
                w.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
            }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
    }

    /** Newest first. */
    fun messages(chatId: String, limit: Int = 300): List<Msg> =
        readableDatabase.rawQuery(
            "SELECT seq, ts, uid, kind, text FROM messages WHERE chatId=? ORDER BY seq DESC LIMIT ?",
            arrayOf(chatId, limit.toString())
        ).use { cur ->
            val out = ArrayList<Msg>()
            while (cur.moveToNext()) out += Msg(cur.getLong(0), cur.getLong(1), cur.getString(2) ?: "", cur.getString(3) ?: "msg", cur.getString(4) ?: "")
            out
        }
}
