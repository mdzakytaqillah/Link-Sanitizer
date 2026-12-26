package com.dt.linksanitizer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeHandlerTest {

    @Test
    fun cleansStandardWatchUrlToShort() {
        val input = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&si=TRACK123&feature=share&ab_channel=Rick"
        assertEquals("https://youtu.be/dQw4w9WgXcQ", UrlSanitizer.sanitizeSync(input))
    }

    @Test
    fun preservesPlaylistIdAndDropsShareId() {
        val input = "https://www.youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf&si=SHARE_ID_XYZ"
        assertEquals(
            "https://www.youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf",
            UrlSanitizer.sanitizeSync(input)
        )
    }

    @Test
    fun preservesVideoPlaylistAndIndexWhileStrippingTracking() {
        val input = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL1234567890&index=3&si=SECRET&pp=foo"
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ?list=PL1234567890&index=3",
            UrlSanitizer.sanitizeSync(input)
        )
    }

    @Test
    fun preservesTimestampOnShortAndLong() {
        val input = "https://youtu.be/dQw4w9WgXcQ?si=TRACK&t=42"
        assertEquals("https://youtu.be/dQw4w9WgXcQ?t=42", UrlSanitizer.sanitizeSync(input))

        val parsed = UrlTokenizer.parse("https://youtu.be/dQw4w9WgXcQ?t=42")!!
        val longUrl = YouTubeHandler.switchFormat(parsed, UrlFormatMode.LONG).buildUrl()
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42", longUrl)
    }

    @Test
    fun handlesShortsLiveAndEmbed() {
        assertEquals(
            "https://youtu.be/abcDEF12345",
            UrlSanitizer.sanitizeSync("https://www.youtube.com/shorts/abcDEF12345?si=TRACK&feature=share")
        )
        assertEquals(
            "https://youtu.be/abcDEF12345",
            UrlSanitizer.sanitizeSync("https://www.youtube.com/live/abcDEF12345?si=TRACK")
        )
        assertEquals(
            "https://youtu.be/abcDEF12345?t=30",
            UrlSanitizer.sanitizeSync("https://www.youtube.com/embed/abcDEF12345?si=TRACK&start=30")
        )
    }

    @Test
    fun preservesMusicYouTubeHost() {
        val input = "https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=OLAK5uy_abc&si=TRACK"
        assertEquals(
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=OLAK5uy_abc",
            UrlSanitizer.sanitizeSync(input)
        )
    }

    @Test
    fun playlistOnlyCannotToggleShortLong() {
        val parsed = UrlTokenizer.parse("https://www.youtube.com/playlist?list=PL123&si=TRACK")!!
        val info = YouTubeHandler.parse(parsed)
        assertNotNull(info)
        assertFalse(info!!.canToggleShortLong)
    }

    @Test
    fun switchingShortsBetweenShortAndLong() {
        val parsed = UrlTokenizer.parse("https://www.youtube.com/shorts/abcDEF12345?si=TRACK")!!
        val info = YouTubeHandler.parse(parsed)
        assertTrue(info!!.canToggleShortLong)

        val shortUrl = YouTubeHandler.switchFormat(parsed, UrlFormatMode.SHORT)
        assertEquals("https://youtu.be/abcDEF12345?si=TRACK", shortUrl.buildUrl())

        val cleanedShort = shortUrl.disableTrackingParams()
        assertEquals("https://youtu.be/abcDEF12345", cleanedShort.buildUrl())

        val longUrl = YouTubeHandler.switchFormat(cleanedShort, UrlFormatMode.LONG)
        assertEquals("https://www.youtube.com/watch?v=abcDEF12345", longUrl.buildUrl())
    }
}
