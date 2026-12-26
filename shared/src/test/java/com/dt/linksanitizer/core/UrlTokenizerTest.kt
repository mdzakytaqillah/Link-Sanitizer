package com.dt.linksanitizer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlTokenizerTest {

    @Test
    fun extractsUrlFromSharedTextAndStripsTrailingPunctuation() {
        val text = "Cek ini dulu: https://example.com/page?a=1&b=2, keren banget!"
        assertEquals("https://example.com/page?a=1&b=2", UrlTokenizer.extractUrl(text))
    }

    @Test
    fun preservesBalancedParenthesesInUrl() {
        val text = "Lihat (https://en.wikipedia.org/wiki/Kotlin_(programming_language))"
        assertEquals(
            "https://en.wikipedia.org/wiki/Kotlin_(programming_language)",
            UrlTokenizer.extractUrl(text)
        )
    }

    @Test
    fun returnsNullWhenNoUrlPresent() {
        assertNull(UrlTokenizer.extractUrl("Halo, tidak ada tautan di sini."))
    }

    @Test
    fun togglesPathSegmentsWithoutDoubleSlash() {
        val parsed = UrlTokenizer.parse("https://example.com/reel/abc123/share/xyz987")!!
        assertEquals(4, parsed.pathSegments.size)

        val removed = parsed.togglePath(2).togglePath(3)
        assertEquals("https://example.com/reel/abc123", removed.buildUrl())

        val removedMiddle = parsed.togglePath(1)
        assertEquals("https://example.com/reel/share/xyz987", removedMiddle.buildUrl())
    }

    @Test
    fun togglesQueryParamsAndAdjustsDelimiters() {
        val parsed = UrlTokenizer.parse("https://example.com/search?utm_source=ig&q=kotlin&fbclid=123#top")!!
        assertTrue(parsed.queryParams[0].isTracking)
        assertFalse(parsed.queryParams[1].isTracking)
        assertTrue(parsed.queryParams[2].isTracking)

        // Disable first tracking param -> second param automatically gets '?'
        val step1 = parsed.toggleParam(0)
        assertEquals("https://example.com/search?q=kotlin&fbclid=123#top", step1.buildUrl())

        // Disable all trackers -> no trailing '&' or '?'
        val step2 = parsed.disableTrackingParams()
        assertEquals("https://example.com/search?q=kotlin#top", step2.buildUrl())

        // Disable remaining query param and fragment
        val step3 = step2.toggleParam(1).toggleFragment()
        assertEquals("https://example.com/search", step3.buildUrl())
    }

    @Test
    fun removesAllPathsWhileKeepingQueryParamValid() {
        val parsed = UrlTokenizer.parse("https://example.com/share?id=42")!!
        val rebuilt = parsed.togglePath(0).buildUrl()
        assertEquals("https://example.com/?id=42", rebuilt)
    }

    @Test
    fun preservesEqualsInsideParamValue() {
        val parsed = UrlTokenizer.parse("https://example.com/auth?token=abc==&ok")!!
        assertEquals("abc==", parsed.queryParams[0].rawValue)
        assertFalse(parsed.queryParams[1].hasEquals)
        assertEquals("https://example.com/auth?token=abc==&ok", parsed.buildUrl())
    }
}
