package com.dt.linksanitizer.core

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale

object UrlExpander {

    private const val MAX_REDIRECTS = 6
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"

    /**
     * Expands shortlinks / share redirect links across multiple hops.
     * When [force] is false, only expands known shortener / redirect URLs or wrappers.
     */
    fun expand(url: String, force: Boolean = false): ExpandResult {
        var current = url.trim()
        val visited = mutableSetOf<String>()
        var hops = 0
        var lastError: String? = null

        // First unwrap any client-side redirect wrapper without touching network
        while (hops < MAX_REDIRECTS) {
            val unwrapped = TrackingRules.unwrapRedirect(current) ?: break
            if (!visited.add(current)) break
            current = unwrapped
            hops++
        }

        if (!force && !TrackingRules.shouldExpand(current)) {
            return ExpandResult(
                originalUrl = url,
                resolvedUrl = current,
                wasExpanded = current != url.trim(),
                hops = hops
            )
        }

        while (hops < MAX_REDIRECTS) {
            val unwrapped = TrackingRules.unwrapRedirect(current)
            if (unwrapped != null && unwrapped != current) {
                if (!visited.add(current)) break
                current = unwrapped
                hops++
                continue
            }

            if (!visited.add(current)) break

            val (nextLocation, error) = fetchNextLocation(current)
            if (error != null) {
                lastError = error
                break
            }
            if (nextLocation == null) break

            val resolved = resolveLocation(current, nextLocation) ?: break
            if (resolved == current) break
            current = resolved
            hops++
        }

        return ExpandResult(
            originalUrl = url,
            resolvedUrl = current,
            wasExpanded = current != url.trim(),
            hops = hops,
            errorMessage = lastError
        )
    }

    private fun fetchNextLocation(url: String): Pair<String?, String?> {
        // Try HEAD first (lightweight), fallback to GET if server blocks/rejects HEAD
        val headResult = requestRedirectLocation(url, "HEAD")
        if (headResult.location != null) {
            return headResult.location to null
        }
        val shouldRetryWithGet = headResult.statusCode in setOf(400, 403, 405, 501) ||
            (headResult.statusCode in 200..299 && headResult.error == null)
        if (shouldRetryWithGet) {
            val getResult = requestRedirectLocation(url, "GET")
            return getResult.location to getResult.error
        }
        return null to headResult.error
    }

    private data class HttpRedirectAttempt(
        val statusCode: Int,
        val location: String?,
        val error: String?
    )

    private fun requestRedirectLocation(url: String, method: String): HttpRedirectAttempt {
        var connection: HttpURLConnection? = null
        return try {
            val parsedUrl = URL(url)
            val protocol = parsedUrl.protocol.lowercase(Locale.ROOT)
            if (protocol != "http" && protocol != "https") {
                return HttpRedirectAttempt(-1, null, null)
            }

            connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
            }
            connection.connect()
            val code = connection.responseCode
            val location = if (code in 300..399) {
                connection.getHeaderField("Location")?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            HttpRedirectAttempt(code, location, null)
        } catch (e: Exception) {
            HttpRedirectAttempt(-1, null, e.message ?: e.javaClass.simpleName)
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
                // Ignore disconnect errors
            }
        }
    }

    private fun resolveLocation(baseUrl: String, location: String): String? {
        return try {
            val resolved = URI(baseUrl).resolve(location.trim()).toString()
            if (resolved.startsWith("http://", ignoreCase = true) ||
                resolved.startsWith("https://", ignoreCase = true)
            ) {
                resolved
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
