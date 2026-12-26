package com.dt.linksanitizer.core

data class PathSegment(
    val index: Int,
    val rawValue: String,
    val displayValue: String,
    val enabled: Boolean = true
)

data class QueryParam(
    val index: Int,
    val rawKey: String,
    val rawValue: String,
    val displayKey: String,
    val displayValue: String,
    val hasEquals: Boolean = true,
    val isTracking: Boolean = false,
    val enabled: Boolean = true
) {
    fun displayText(): String {
        return if (hasEquals) "$displayKey=$displayValue" else displayKey
    }
}

data class UrlFragment(
    val rawValue: String,
    val displayValue: String,
    val enabled: Boolean = true
)

data class ParsedUrl(
    val originalUrl: String,
    val scheme: String,
    val authority: String,
    val host: String,
    val pathSegments: List<PathSegment>,
    val queryParams: List<QueryParam>,
    val fragment: UrlFragment?,
    val hadQueryParams: Boolean = queryParams.isNotEmpty()
) {
    fun buildUrl(): String = buildString {
        append(scheme)
        append("://")
        append(authority)

        val activePaths = pathSegments.filter { it.enabled }
        val activeParams = queryParams.filter { it.enabled }

        if (activePaths.isNotEmpty()) {
            for (segment in activePaths) {
                append('/')
                append(segment.rawValue)
            }
        } else if (activeParams.isNotEmpty()) {
            append('/')
        }

        if (activeParams.isNotEmpty()) {
            append('?')
            activeParams.forEachIndexed { idx, param ->
                if (idx > 0) append('&')
                append(param.rawKey)
                if (param.hasEquals) {
                    append('=')
                    append(param.rawValue)
                }
            }
        }

        val activeFragment = fragment
        if (activeFragment != null && activeFragment.enabled && activeFragment.rawValue.isNotEmpty()) {
            append('#')
            append(activeFragment.rawValue)
        }
    }

    fun togglePath(index: Int): ParsedUrl = copy(
        pathSegments = pathSegments.map {
            if (it.index == index) it.copy(enabled = !it.enabled) else it
        }
    )

    fun toggleParam(index: Int): ParsedUrl = copy(
        queryParams = queryParams.map {
            if (it.index == index) it.copy(enabled = !it.enabled) else it
        }
    )

    fun toggleFragment(): ParsedUrl = copy(
        fragment = fragment?.copy(enabled = !fragment.enabled)
    )

    fun disableTrackingParams(): ParsedUrl = copy(
        queryParams = queryParams.map {
            if (it.isTracking) it.copy(enabled = false) else it
        }
    )

    fun enableAll(): ParsedUrl = copy(
        pathSegments = pathSegments.map { it.copy(enabled = true) },
        queryParams = queryParams.map { it.copy(enabled = true) },
        fragment = fragment?.copy(enabled = true)
    )

    fun trackingCount(): Int = queryParams.count { it.isTracking }

    fun activeTrackingCount(): Int = queryParams.count { it.isTracking && it.enabled }
}

enum class YouTubeKind {
    VIDEO,
    SHORTS,
    LIVE,
    EMBED,
    PLAYLIST
}

enum class UrlFormatMode {
    SHORT,
    LONG
}

data class YouTubeInfo(
    val kind: YouTubeKind,
    val videoId: String?,
    val playlistId: String?,
    val longHost: String = "www.youtube.com"
) {
    val canToggleShortLong: Boolean
        get() = videoId != null
}

data class ExpandResult(
    val originalUrl: String,
    val resolvedUrl: String,
    val wasExpanded: Boolean,
    val hops: Int,
    val errorMessage: String? = null
)

data class SanitizeResult(
    val originalInput: String,
    val extractedUrl: String?,
    val expandedUrl: String?,
    val cleanUrl: String,
    val wasExpanded: Boolean = false
)
