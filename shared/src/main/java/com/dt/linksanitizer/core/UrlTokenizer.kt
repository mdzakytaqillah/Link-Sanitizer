package com.dt.linksanitizer.core

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

object UrlTokenizer {

    private val urlRegex = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)
    private val trailingPunctuation = charArrayOf('.', ',', ';', ':', '!', '?', '>', ']', '}', '"', '\'')

    /**
     * Extracts the first HTTP(S) URL from arbitrary shared text while stripping
     * stray trailing punctuation (and preserving balanced parentheses).
     */
    fun extractUrl(text: String): String? {
        val match = urlRegex.find(text) ?: return null
        var candidate = match.value
        while (candidate.isNotEmpty()) {
            val last = candidate.last()
            if (last in trailingPunctuation) {
                candidate = candidate.dropLast(1)
            } else if (last == ')') {
                val openCount = candidate.count { it == '(' }
                val closeCount = candidate.count { it == ')' }
                if (closeCount > openCount) {
                    candidate = candidate.dropLast(1)
                } else {
                    break
                }
            } else {
                break
            }
        }
        return candidate.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
    }

    /**
     * Parses a URL into editable path segments, query parameters, and fragment blocks.
     * Returns null if the input is not a valid HTTP(S) URL.
     */
    fun parse(rawUrl: String): ParsedUrl? {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }

        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return null

        val scheme = trimmed.substring(0, schemeEnd).lowercase(Locale.ROOT)
        val afterScheme = trimmed.substring(schemeEnd + 3)

        val authorityEnd = findFirstIndex(afterScheme, '/', '?', '#')
        val rawAuthority = if (authorityEnd == -1) afterScheme else afterScheme.substring(0, authorityEnd)
        if (rawAuthority.isEmpty()) return null

        val host = extractHost(trimmed, rawAuthority)
        val normalizedAuthority = normalizeAuthority(rawAuthority)

        val rest = if (authorityEnd == -1) "" else afterScheme.substring(authorityEnd)
        val hashIndex = rest.indexOf('#')
        val beforeHash = if (hashIndex == -1) rest else rest.substring(0, hashIndex)
        val rawFragment = if (hashIndex == -1) null else rest.substring(hashIndex + 1)

        val queryIndex = beforeHash.indexOf('?')
        val rawPath = if (queryIndex == -1) beforeHash else beforeHash.substring(0, queryIndex)
        val rawQuery = if (queryIndex == -1) null else beforeHash.substring(queryIndex + 1)

        val pathSegments = rawPath
            .split('/')
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, segment ->
                PathSegment(
                    index = idx,
                    rawValue = segment,
                    displayValue = safeDecode(segment),
                    enabled = true
                )
            }

        val queryParams = rawQuery
            ?.split('&')
            ?.filter { it.isNotEmpty() }
            ?.mapIndexed { idx, token ->
                val eqIdx = token.indexOf('=')
                val hasEquals = eqIdx != -1
                val rawKey = if (hasEquals) token.substring(0, eqIdx) else token
                val rawValue = if (hasEquals) token.substring(eqIdx + 1) else ""
                val displayKey = safeDecode(rawKey)
                val displayValue = safeDecode(rawValue)
                val isTracking = TrackingRules.isTrackingParam(host, displayKey) ||
                    TrackingRules.isTrackingParam(host, rawKey)
                QueryParam(
                    index = idx,
                    rawKey = rawKey,
                    rawValue = rawValue,
                    displayKey = displayKey,
                    displayValue = displayValue,
                    hasEquals = hasEquals,
                    isTracking = isTracking,
                    enabled = true
                )
            } ?: emptyList()

        val fragment = rawFragment?.takeIf { it.isNotEmpty() }?.let {
            UrlFragment(
                rawValue = it,
                displayValue = safeDecode(it),
                enabled = true
            )
        }

        return ParsedUrl(
            originalUrl = trimmed,
            scheme = scheme,
            authority = normalizedAuthority,
            host = host,
            pathSegments = pathSegments,
            queryParams = queryParams,
            fragment = fragment,
            hadQueryParams = queryParams.isNotEmpty()
        )
    }

    private fun extractHost(fullUrl: String, rawAuthority: String): String {
        try {
            val uriHost = URI(fullUrl).host
            if (!uriHost.isNullOrBlank()) {
                return TrackingRules.normalizeHost(uriHost)
            }
        } catch (_: Exception) {
            // Fall back to manual extraction for URLs containing unescaped chars (e.g. [0])
        }
        val withoutUserInfo = rawAuthority.substringAfterLast('@')
        val hostPart = if (withoutUserInfo.startsWith('[')) {
            withoutUserInfo.substringBefore(']') + "]"
        } else {
            withoutUserInfo.substringBefore(':')
        }
        return TrackingRules.normalizeHost(hostPart)
    }

    private fun normalizeAuthority(rawAuthority: String): String {
        val atIdx = rawAuthority.lastIndexOf('@')
        val userInfo = if (atIdx != -1) rawAuthority.substring(0, atIdx + 1) else ""
        val hostAndPort = if (atIdx != -1) rawAuthority.substring(atIdx + 1) else rawAuthority
        return if (hostAndPort.startsWith('[')) {
            val closeIdx = hostAndPort.indexOf(']')
            if (closeIdx != -1) {
                userInfo + hostAndPort.substring(0, closeIdx + 1).lowercase(Locale.ROOT) +
                    hostAndPort.substring(closeIdx + 1)
            } else {
                rawAuthority
            }
        } else {
            val colonIdx = hostAndPort.indexOf(':')
            if (colonIdx != -1) {
                userInfo + hostAndPort.substring(0, colonIdx).lowercase(Locale.ROOT) +
                    hostAndPort.substring(colonIdx)
            } else {
                userInfo + hostAndPort.lowercase(Locale.ROOT)
            }
        }
    }

    private fun findFirstIndex(value: String, vararg chars: Char): Int {
        var minIdx = -1
        for (c in chars) {
            val idx = value.indexOf(c)
            if (idx != -1 && (minIdx == -1 || idx < minIdx)) {
                minIdx = idx
            }
        }
        return minIdx
    }

    private fun safeDecode(value: String): String {
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
