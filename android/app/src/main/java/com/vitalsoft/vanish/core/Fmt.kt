package com.vitalsoft.vanish.core

import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

private val MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun pad(n: Int) = if (n < 10) "0$n" else "$n"

/** "14:05" for today, "3 Nov 14:05" otherwise. */
fun fmtTime(ts: Long, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): String {
    if (ts <= 0) return ""
    val d = Calendar.getInstance(tz).apply { timeInMillis = ts }
    val n = Calendar.getInstance(tz).apply { timeInMillis = now }
    val hm = pad(d.get(Calendar.HOUR_OF_DAY)) + ":" + pad(d.get(Calendar.MINUTE))
    val same = d.get(Calendar.YEAR) == n.get(Calendar.YEAR) && d.get(Calendar.DAY_OF_YEAR) == n.get(Calendar.DAY_OF_YEAR)
    return if (same) hm else "${d.get(Calendar.DAY_OF_MONTH)} ${MONTHS[d.get(Calendar.MONTH)]} $hm"
}

/** "5h 12m left" / "12m left" / "expired". expiresAt 0 = never. */
fun fmtLeft(expiresAt: Long, now: Long = System.currentTimeMillis()): String {
    if (expiresAt <= 0) return "no expiry"
    val ms = expiresAt - now
    if (ms <= 0) return "expired"
    val m = ms / 60000
    val h = m / 60
    return (if (h > 0) "${h}h ${m % 60}m" else "${maxOf(1L, m)}m") + " left"
}

/** Keeps A-Z/0-9 only, upper-cased. */
fun normalizeCode(code: String): String = code.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

/** "ABCD-EFGH" for a full code, otherwise whatever has been typed so far (normalised). */
fun formatCode(code: String): String {
    val c = normalizeCode(code)
    return if (c.length == 8) c.substring(0, 4) + "-" + c.substring(4) else c
}

fun randomGuest(rnd: Random = Random.Default): String = "Guest " + (1000 + rnd.nextInt(9000))

/** First visible character; keeps surrogate pairs (most emoji) whole. */
fun initial(name: String): String {
    val s = name.trim()
    if (s.isEmpty()) return "?"
    val cp = s.codePointAt(0)
    val first = String(Character.toChars(cp))
    return if (cp > 0xFFFF) first else first.uppercase()
}

/** Stable hue 0..359 derived from a string (chat avatars). */
fun hashHue(s: String): Int {
    var h = 0
    for (ch in s) h = (h * 31 + ch.code) % 360
    return h
}

/** "#RRGGBB" -> ARGB int, falling back to [fallback] for anything malformed. */
fun parseHexColor(hex: String?, fallback: Int): Int {
    if (hex == null || hex.length != 7 || hex[0] != '#') return fallback
    return try { (0xFF000000L or hex.substring(1).toLong(16)).toInt() } catch (e: NumberFormatException) { fallback }
}
