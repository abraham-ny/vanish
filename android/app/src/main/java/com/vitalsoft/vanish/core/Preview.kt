package com.vitalsoft.vanish.core

/**
 * The grey line under a chat name in the home list. It always comes from the newest stored message, of any kind,
 * so "Sam joined" / "You joined" / "Sam: hello" match what the chat screen shows.
 *  kind: "msg" for text, anything else (join, leave, admin) for system lines.
 */
fun previewLine(text: String?, kind: String?, uid: String?, myUid: String, myName: String, authorName: String?): String {
    if (text == null) return "No messages yet"
    if (kind == "msg") {
        val who = if (uid == myUid) "You" else (authorName ?: "")
        return if (who.isEmpty()) text else "$who: $text"
    }
    // System line: "<myName> joined" is shown from my point of view.
    return if (myName.isNotEmpty() && text.startsWith("$myName ")) "You" + text.substring(myName.length) else text
}
