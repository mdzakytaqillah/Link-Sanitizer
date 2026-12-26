package com.dt.linksanitizer.core

import java.util.Locale

object YouTubeHandler {

    private val videoIdRegex = Regex("^[A-Za-z0-9_-]{11}$")
    private val youTubeHosts = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com",
        "youtu.be"
    )

    fun isYouTubeHost(host: String): Boolean {
        val h = TrackingRules.normalizeHost(host)
        return h in youTubeHosts || h.endsWith(".youtube.com")
    }

    fun parse(parsed: ParsedUrl): YouTubeInfo? {
        if (!isYouTubeHost(parsed.host)) return null

        val host = TrackingRules.normalizeHost(parsed.host)
        val segments = parsed.pathSegments.map { it.rawValue }
        val queryMap = parsed.queryParams.associateBy { it.rawKey.lowercase(Locale.ROOT) }
        val playlistId = queryMap["list"]?.rawValue?.takeIf { it.isNotBlank() }

        val longHost = if (host == "music.youtube.com") "music.youtube.com" else "www.youtube.com"

        // Case 1: youtu.be/<VIDEO_ID>
        if (host == "youtu.be") {
            val candidate = segments.firstOrNull()
            if (candidate != null && videoIdRegex.matches(candidate)) {
                return YouTubeInfo(
                    kind = YouTubeKind.VIDEO,
                    videoId = candidate,
                    playlistId = playlistId,
                    longHost = longHost
                )
            }
            return null
        }

        val first = segments.firstOrNull()?.lowercase(Locale.ROOT)
        val second = segments.getOrNull(1)

        return when {
            // Case 2: /playlist?list=PL...
            first == "playlist" && playlistId != null -> YouTubeInfo(
                kind = YouTubeKind.PLAYLIST,
                videoId = null,
                playlistId = playlistId,
                longHost = longHost
            )

            // Case 3: /watch?v=ID(&list=...)
            first == "watch" -> {
                val vid = queryMap["v"]?.rawValue?.takeIf { videoIdRegex.matches(it) }
                when {
                    vid != null -> YouTubeInfo(YouTubeKind.VIDEO, vid, playlistId, longHost)
                    playlistId != null -> YouTubeInfo(YouTubeKind.PLAYLIST, null, playlistId, longHost)
                    else -> null
                }
            }

            // Case 4: /shorts/<VIDEO_ID>
            first == "shorts" && second != null && videoIdRegex.matches(second) ->
                YouTubeInfo(YouTubeKind.SHORTS, second, playlistId, longHost)

            // Case 5: /live/<VIDEO_ID>
            first == "live" && second != null && videoIdRegex.matches(second) ->
                YouTubeInfo(YouTubeKind.LIVE, second, playlistId, longHost)

            // Case 6: /embed/<VIDEO_ID> or /v/<VIDEO_ID> or /e/<VIDEO_ID>
            (first == "embed" || first == "v" || first == "e") && second != null && videoIdRegex.matches(second) ->
                YouTubeInfo(YouTubeKind.EMBED, second, playlistId, longHost)

            else -> null
        }
    }

    /**
     * Converts a parsed YouTube URL between SHORT (youtu.be/ID) and LONG (www.youtube.com/watch?v=ID,
     * shorts/ID, live/ID) while preserving active non-structural query params (like list, index, t).
     */
    fun switchFormat(parsed: ParsedUrl, targetMode: UrlFormatMode): ParsedUrl {
        val info = parse(parsed) ?: return parsed
        val videoId = info.videoId ?: return parsed

        val extraParams = parsed.queryParams.filter {
            val k = it.rawKey.lowercase(Locale.ROOT)
            k != "v"
        }.map { param ->
            // Convert embed's `start` parameter to `t` when normalizing
            if (param.rawKey.equals("start", ignoreCase = true) && info.kind == YouTubeKind.EMBED) {
                param.copy(rawKey = "t", displayKey = "t")
            } else {
                param
            }
        }

        val targetUrl = buildString {
            when (targetMode) {
                UrlFormatMode.SHORT -> {
                    append("https://youtu.be/")
                    append(videoId)
                }

                UrlFormatMode.LONG -> {
                    append("https://")
                    append(info.longHost)
                    when (info.kind) {
                        YouTubeKind.SHORTS -> {
                            append("/shorts/")
                            append(videoId)
                        }

                        YouTubeKind.LIVE -> {
                            append("/live/")
                            append(videoId)
                        }

                        YouTubeKind.VIDEO, YouTubeKind.EMBED -> {
                            append("/watch?v=")
                            append(videoId)
                        }

                        YouTubeKind.PLAYLIST -> {
                            append("/playlist")
                        }
                    }
                }
            }
        }

        val base = UrlTokenizer.parse(targetUrl) ?: return parsed
        val combinedParams = mutableListOf<QueryParam>()
        for (p in base.queryParams) {
            combinedParams.add(p)
        }
        for (p in extraParams) {
            combinedParams.add(p.copy(index = combinedParams.size))
        }
        val reindexed = combinedParams.mapIndexed { idx, param -> param.copy(index = idx) }
        return base.copy(
            queryParams = reindexed,
            fragment = parsed.fragment,
            hadQueryParams = reindexed.isNotEmpty()
        )
    }

    /**
     * Auto-sanitizes a YouTube URL:
     * - Strips tracking parameters (si, pp, feature, ab_channel, utm_*, etc.).
     * - Preserves playlist ID (`list`), `index`, and timestamp (`t` / `start`).
     * - Converts pure single videos (not music.youtube.com) to short `youtu.be/<ID>`.
     */
    fun autoSanitize(parsed: ParsedUrl): String {
        val info = parse(parsed)
        if (info == null) {
            return parsed.disableTrackingParams().buildUrl()
        }

        val cleaned = parsed.disableTrackingParams()
        if (info.kind == YouTubeKind.PLAYLIST || info.videoId == null) {
            return cleaned.buildUrl()
        }

        val keepParams = cleaned.queryParams.filter { param ->
            if (!param.enabled) return@filter false
            val k = param.rawKey.lowercase(Locale.ROOT)
            k in setOf("v", "list", "index", "t", "start", "clip", "clipt")
        }

        val targetMode = if (info.longHost == "music.youtube.com") {
            UrlFormatMode.LONG
        } else {
            UrlFormatMode.SHORT
        }

        val formatted = switchFormat(
            parsed.copy(queryParams = keepParams, fragment = null),
            targetMode
        )
        return formatted.buildUrl()
    }
}
