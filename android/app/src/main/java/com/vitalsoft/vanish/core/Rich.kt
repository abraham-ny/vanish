package com.vitalsoft.vanish.core

/** A piece of a chat message: plain text, a link, or an @mention of a current member. */
sealed class Span {
    data class Text(val text: String) : Span()
    data class Link(val label: String, val href: String) : Span()
    data class Mention(val text: String) : Span()
}

private val URL_RE = Regex("(https?://[^\\s<>]+|www\\.[^\\s<>]+)", RegexOption.IGNORE_CASE)
private val TRAIL_RE = Regex("[.,;:!?)\\]}'\"]+$")

private fun isWordChar(c: Char) = c.isLetterOrDigit() && c.code < 128 || c == '_'

/** Splits plain text into text + @mention spans (only names in [names] count as mentions). */
private fun mentions(seg: String, names: List<String>, out: MutableList<Span>) {
    if (seg.isEmpty()) return
    if (names.isEmpty()) { out += Span.Text(seg); return }
    val alt = names.filter { it.isNotEmpty() }.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    if (alt.isEmpty()) { out += Span.Text(seg); return }
    val re = Regex("@($alt)(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)
    var last = 0
    for (m in re.findAll(seg)) {
        val i = m.range.first
        if (i > 0 && isWordChar(seg[i - 1])) continue          // e.g. an e-mail address
        if (i > last) out += Span.Text(seg.substring(last, i))
        out += Span.Mention(m.value)
        last = m.range.last + 1
    }
    if (last < seg.length) out += Span.Text(seg.substring(last))
}

/** Message text -> spans. Links lose trailing punctuation ("see www.x.com." keeps the dot as text). */
fun parseRich(text: String, names: List<String>): List<Span> {
    val out = ArrayList<Span>()
    var last = 0
    for (m in URL_RE.findAll(text)) {
        var url = m.value
        var trail = ""
        val t = TRAIL_RE.find(url)
        if (t != null) { trail = t.value; url = url.substring(0, url.length - trail.length) }
        if (url.isEmpty()) continue
        mentions(text.substring(last, m.range.first), names, out)
        val href = if (url.startsWith("www.", ignoreCase = true)) "http://$url" else url
        out += Span.Link(url, href)
        if (trail.isNotEmpty()) out += Span.Text(trail)
        last = m.range.last + 1
    }
    mentions(text.substring(last), names, out)
    return out
}
