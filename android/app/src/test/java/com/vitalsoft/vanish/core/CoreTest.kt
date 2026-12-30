package com.vitalsoft.vanish.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class CoreTest {
    private val names = listOf("Sam", "Ann Lee")

    @Test fun plainTextIsOneSpan() {
        assertEquals(listOf<Span>(Span.Text("hello")), parseRich("hello", emptyList()))
    }

    @Test fun linkTrimsTrailingPunctuation() {
        assertEquals(
            listOf(Span.Text("see "), Span.Link("https://a.com/x", "https://a.com/x"), Span.Text(".")),
            parseRich("see https://a.com/x.", names)
        )
    }

    @Test fun wwwGetsHttpScheme() {
        assertEquals(listOf<Span>(Span.Link("www.a.com", "http://www.a.com")), parseRich("www.a.com", names))
    }

    @Test fun mentionsOfMembersOnly() {
        assertEquals(
            listOf(Span.Text("hi "), Span.Mention("@sam"), Span.Text(" and @bob")),
            parseRich("hi @sam and @bob", names)
        )
    }

    @Test fun mentionWithSpaceInName() {
        assertEquals(listOf<Span>(Span.Mention("@Ann Lee")), parseRich("@Ann Lee", names))
    }

    @Test fun emailIsNotAMention() {
        // "@Sam" is preceded by a word character, so this is an address, not a mention
        assertEquals(listOf<Span>(Span.Text("x@Sam.com")), parseRich("x@Sam.com", listOf("Sam")))
    }

    @Test fun mentionPrefixOfLongerWordIsIgnored() {
        assertEquals(listOf<Span>(Span.Text("@Samuel")), parseRich("@Samuel", names))
    }

    @Test fun codes() {
        assertEquals("ABCD-EFGH", formatCode("abcdefgh"))
        assertEquals("ABCD", formatCode("ab-cd"))
        assertEquals("ABCDEFGH", normalizeCode("abcd-efgh "))
    }

    @Test fun left() {
        assertEquals("no expiry", fmtLeft(0, 10))
        assertEquals("expired", fmtLeft(5, 10))
        assertEquals("1m left", fmtLeft(10 + 1000, 10))
        assertEquals("5h 12m left", fmtLeft(10 + (5 * 60 + 12) * 60000L, 10))
        assertEquals("12m left", fmtLeft(10 + 12 * 60000L, 10))
    }

    @Test fun time() {
        val tz = TimeZone.getTimeZone("UTC")
        fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
            Calendar.getInstance(tz).apply { clear(); set(y, mo, d, h, mi) }.timeInMillis
        val now = at(2026, Calendar.DECEMBER, 30, 18, 0)
        assertEquals("14:05", fmtTime(at(2026, Calendar.DECEMBER, 30, 14, 5), now, tz))
        assertEquals("3 Nov 09:07", fmtTime(at(2026, Calendar.NOVEMBER, 3, 9, 7), now, tz))
        assertEquals("", fmtTime(0, now, tz))
    }

    @Test fun initials() {
        assertEquals("S", initial("sam"))
        assertEquals("?", initial("  "))
        assertEquals("\uD83D\uDE00", initial("\uD83D\uDE00 fun"))
    }

    @Test fun colors() {
        assertEquals(0xFF1E90FF.toInt(), parseHexColor("#1E90FF", 0))
        assertEquals(7, parseHexColor("blue", 7))
        assertEquals(7, parseHexColor("#12345Z", 7))
    }

    @Test fun preview() {
        assertEquals("No messages yet", previewLine(null, null, null, "me", "Me", null))
        assertEquals("You: yo", previewLine("yo", "msg", "me", "me", "Me", null))
        assertEquals("Sam: yo", previewLine("yo", "msg", "u2", "me", "Me", "Sam"))
        assertEquals("You joined", previewLine("Me joined", "join", "sys", "me", "Me", null))
        assertEquals("Sam joined", previewLine("Sam joined", "join", "sys", "me", "Me", null))
    }
}
