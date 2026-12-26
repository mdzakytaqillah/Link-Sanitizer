package com.dt.linksanitizer.core

object UrlSanitizer {

    /**
     * Full automatic pipeline used by the headless Quick flow.
     * Must be called from a background thread (e.g., Dispatchers.IO).
     */
    fun sanitizeAuto(inputText: String): SanitizeResult {
        val extracted = UrlTokenizer.extractUrl(inputText)
            ?: return SanitizeResult(
                originalInput = inputText,
                extractedUrl = null,
                expandedUrl = null,
                cleanUrl = inputText,
                wasExpanded = false
            )

        val expandResult = UrlExpander.expand(extracted, force = false)
        val workingUrl = expandResult.resolvedUrl
        val cleanUrl = sanitizeSync(workingUrl)

        return SanitizeResult(
            originalInput = inputText,
            extractedUrl = extracted,
            expandedUrl = if (expandResult.wasExpanded) workingUrl else null,
            cleanUrl = cleanUrl,
            wasExpanded = expandResult.wasExpanded
        )
    }

    /**
     * Synchronous domain-aware sanitization without network calls.
     */
    fun sanitizeSync(url: String): String {
        val unwrapped = TrackingRules.unwrapRedirect(url) ?: url
        val parsed = UrlTokenizer.parse(unwrapped) ?: return unwrapped

        if (YouTubeHandler.isYouTubeHost(parsed.host)) {
            return YouTubeHandler.autoSanitize(parsed)
        }

        return parsed.disableTrackingParams().buildUrl()
    }
}
