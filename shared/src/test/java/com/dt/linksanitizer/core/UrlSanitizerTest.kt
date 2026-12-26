package com.dt.linksanitizer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSanitizerTest {

    @Test
    fun cleansXAndInstagramAndSpotifyTrackers() {
        assertEquals(
            "https://x.com/user/status/1234567890",
            UrlSanitizer.sanitizeSync("https://x.com/user/status/1234567890?s=20&t=abcdef")
        )
        assertEquals(
            "https://www.instagram.com/reel/Cxyz123",
            UrlSanitizer.sanitizeSync("https://www.instagram.com/reel/Cxyz123/?igsh=TRACKING")
        )
        assertEquals(
            "https://open.spotify.com/track/123abc",
            UrlSanitizer.sanitizeSync("https://open.spotify.com/track/123abc?si=TRACKING")
        )
    }

    @Test
    fun unwrapsFacebookAndGoogleRedirectWrappers() {
        val fbWrap = "https://l.facebook.com/l.php?u=https%3A%2F%2Fexample.com%2Farticle%3Futm_source%3Dfb%26id%3D9&h=SECRET"
        assertEquals("https://example.com/article?id=9", UrlSanitizer.sanitizeSync(fbWrap))

        val googleWrap = "https://www.google.com/url?q=https%3A%2F%2Fyoutu.be%2FdQw4w9WgXcQ%3Fsi%3Dabc&sa=D"
        assertEquals("https://youtu.be/dQw4w9WgXcQ", UrlSanitizer.sanitizeSync(googleWrap))
    }

    @Test
    fun detectsShortlinksAndShareRedirectsForExpansion() {
        assertTrue(TrackingRules.shouldExpand("https://vt.tiktok.com/ZS2abc123/"))
        assertTrue(TrackingRules.shouldExpand("https://fb.watch/abc123/"))
        assertTrue(TrackingRules.shouldExpand("https://www.facebook.com/share/p/123456/"))
        assertTrue(TrackingRules.shouldExpand("https://www.facebook.com/share/r/abcdef/"))
        assertTrue(TrackingRules.shouldExpand("https://www.instagram.com/share/reel/xyz/"))
        assertTrue(TrackingRules.shouldExpand("https://www.reddit.com/r/android/s/abc123"))
        assertTrue(TrackingRules.shouldExpand("https://s.shopee.co.id/12345"))
        assertTrue(TrackingRules.shouldExpand("https://tokopedia.link/abcde"))
        assertTrue(TrackingRules.shouldExpand("https://bit.ly/3xyz"))

        assertFalse(TrackingRules.shouldExpand("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertFalse(TrackingRules.shouldExpand("https://youtu.be/dQw4w9WgXcQ"))
        assertFalse(TrackingRules.shouldExpand("https://example.com/normal/page"))
    }
}
