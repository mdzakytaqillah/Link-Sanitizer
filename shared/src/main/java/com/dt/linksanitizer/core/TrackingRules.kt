package com.dt.linksanitizer.core

import java.net.URI
import java.net.URLDecoder
import java.util.Locale

object TrackingRules {

    private val globalTrackingPrefixes = listOf(
        "utm_",
        "mtm_",
        "pk_",
        "hsa_",
        "vero_",
        "oly_",
        "mkt_",
        "mc_",
        "_ga",
        "_gl",
        "_hs",
        "itx_"
    )

    private val globalTrackingParams = setOf(
        "si",
        "fbclid",
        "gclid",
        "gclsrc",
        "dclid",
        "gbraid",
        "wbraid",
        "msclkid",
        "yclid",
        "twclid",
        "ttclid",
        "igshid",
        "igsh",
        "spm",
        "scm",
        "pvid",
        "algo_exp_id",
        "algo_pvid",
        "xptdk",
        "share_id",
        "share_token",
        "share_app_id",
        "share_link_id",
        "share_item_id",
        "share_author_id",
        "social_params",
        "checksum",
        "_r",
        "_t",
        "_d",
        "u_code",
        "preview_pb",
        "sec_user_id",
        "sec_uid",
        "sender_device",
        "sender_web_id",
        "is_from_webapp",
        "is_copy_url",
        "web_id",
        "enable_native_share",
        "native_share",
        "mibextid",
        "rdid",
        "share_url",
        "sfnsn",
        "wtsid",
        "ref_src",
        "ref_url",
        "ref_type",
        "referer",
        "referrer",
        "source_ve_path",
        "ab_channel",
        "epik",
        "aff_fcid",
        "aff_fsk",
        "aff_platform",
        "aff_trace_key",
        "terminal_id",
        "is_from_login",
        "uls_trackid",
        "sp_atk"
    )

    private val domainTrackingParams: Map<String, Set<String>> = mapOf(
        "youtube.com" to setOf(
            "si", "pp", "feature", "kw", "ab_channel", "source_ve_path",
            "embeds_referring_euri", "embeds_referring_origin", "rec_src", "is"
        ),
        "youtu.be" to setOf(
            "si", "pp", "feature", "kw", "ab_channel", "source_ve_path", "is"
        ),
        "x.com" to setOf("s", "t", "ref_src", "ref_url", "mx", "src"),
        "twitter.com" to setOf("s", "t", "ref_src", "ref_url", "mx", "src"),
        "fxtwitter.com" to setOf("s", "t", "ref_src", "ref_url"),
        "vxtwitter.com" to setOf("s", "t", "ref_src", "ref_url"),
        "facebook.com" to setOf(
            "mibextid", "rdid", "share_url", "sfnsn", "ref", "refid", "fref",
            "hc_ref", "__tn__", "__cft__[0]", "__xts__[0]", "paipv", "eav",
            "notif_id", "notif_t", "acontext", "wtsid"
        ),
        "instagram.com" to setOf("igsh", "igshid", "ndid", "e", "r"),
        "tiktok.com" to setOf(
            "_r", "_t", "_d", "u_code", "preview_pb", "sec_user_id", "sec_uid",
            "share_app_id", "share_item_id", "share_link_id", "share_author_id",
            "social_params", "checksum", "sender_device", "sender_web_id",
            "is_from_webapp", "is_copy_url", "tt_from", "source", "enter_from",
            "enter_method", "enable_native_share", "referer_url",
            "referer_video_id", "refer", "lang", "user_id", "timestamp",
            "browser_language", "browser_platform", "browser_name",
            "browser_version", "browser_online", "region", "device_id",
            "tt_chain_token", "is_page_visible", "focus_state", "channel_type",
            "ug_biz_type"
        ),
        "reddit.com" to setOf("share_id", "rdt", "context", "ref", "ref_source", "chainedPosts"),
        "spotify.com" to setOf("si", "pt", "pi", "nd", "context", "dl_branch"),
        "shopee.co.id" to setOf(
            "sp_atk", "xptdk", "uls_trackid", "mmp_pid", "af_siteid", "pid",
            "c", "af_click_lookback", "af_sub_siteid", "smtt", "extraParams",
            "gads_t_sig"
        ),
        "shopee.com" to setOf(
            "sp_atk", "xptdk", "uls_trackid", "mmp_pid", "af_siteid", "pid",
            "c", "af_click_lookback", "af_sub_siteid", "smtt", "extraParams",
            "gads_t_sig"
        ),
        "tokopedia.com" to setOf(
            "extParam", "src", "aff_unique_id", "cha_id", "ob", "refined", "rf",
            "sp_atk", "xptdk", "topads"
        ),
        "linkedin.com" to setOf(
            "trackingId", "trk", "lipi", "licu", "midToken", "midSig",
            "trkEmail", "eid", "otpToken", "originalSubdomain", "rcm"
        ),
        "threads.net" to setOf("xmt", "slof", "igshid", "igsh"),
        "threads.com" to setOf("xmt", "slof", "igshid", "igsh"),
        "amazon.com" to setOf(
            "tag", "linkCode", "linkId", "ref", "ref_", "qid", "sr", "keywords",
            "psc", "crid", "sprefix", "dib", "dib_tag", "pd_rd_r", "pd_rd_w",
            "pd_rd_wg", "pf_rd_r", "pf_rd_p", "pf_rd_t", "pf_rd_s", "pf_rd_i",
            "pf_rd_m", "th"
        )
    )

    private val shortenerHosts = setOf(
        "vt.tiktok.com",
        "vm.tiktok.com",
        "t.tiktok.com",
        "fb.watch",
        "fb.me",
        "bit.ly",
        "bitly.com",
        "tinyurl.com",
        "t.co",
        "goo.gl",
        "ow.ly",
        "is.gd",
        "v.gd",
        "buff.ly",
        "rebrand.ly",
        "cutt.ly",
        "shorturl.at",
        "rb.gy",
        "tiny.cc",
        "pin.it",
        "amzn.to",
        "a.co",
        "amzn.asia",
        "s.shopee.co.id",
        "shope.ee",
        "s.lazada.co.id",
        "tokopedia.link",
        "lnkd.in",
        "spotify.link",
        "spoti.fi",
        "on.soundcloud.com",
        "redd.it",
        "x.gd",
        "s.id",
        "s.click.aliexpress.com",
        "b23.tv",
        "qr.ae"
    )

    fun normalizeHost(host: String): String {
        return host.lowercase(Locale.ROOT).trimEnd('.')
    }

    private fun hostMatches(host: String, domain: String): Boolean {
        val h = normalizeHost(host)
        val d = normalizeHost(domain)
        return h == d || h.endsWith(".$d")
    }

    fun isTrackingParam(host: String, rawKey: String): Boolean {
        val key = rawKey.lowercase(Locale.ROOT)
        if (globalTrackingPrefixes.any { key.startsWith(it) }) return true
        if (key in globalTrackingParams) return true

        val normalizedHost = normalizeHost(host)
        for ((domain, params) in domainTrackingParams) {
            if (hostMatches(normalizedHost, domain)) {
                if (params.any { it.equals(rawKey, ignoreCase = true) }) {
                    return true
                }
            }
        }
        return false
    }

    fun shouldExpand(url: String): Boolean {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.let { normalizeHost(it) } ?: return false
        val path = uri.rawPath?.lowercase(Locale.ROOT) ?: ""

        if (host in shortenerHosts) return true
        if (hostMatches(host, "tiktok.com") && path.startsWith("/t/")) return true
        if (hostMatches(host, "facebook.com") && path.startsWith("/share/")) return true
        if (hostMatches(host, "instagram.com") && path.startsWith("/share/")) return true
        if (hostMatches(host, "threads.net") && path.startsWith("/share/")) return true
        if (hostMatches(host, "threads.com") && path.startsWith("/share/")) return true
        if (hostMatches(host, "reddit.com") && Regex("/r/[^/]+/s/[^/]+").containsMatchIn(path)) return true
        return false
    }

    /**
     * Unwraps known client-side redirect wrapper URLs (e.g. l.facebook.com/l.php?u=...,
     * google.com/url?q=...) without needing any network call.
     */
    fun unwrapRedirect(url: String): String? {
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return null
        }
        val host = uri.host?.let { normalizeHost(it) } ?: return null
        val path = uri.rawPath?.lowercase(Locale.ROOT) ?: ""
        val rawQuery = uri.rawQuery ?: return null

        val targetKey = when {
            host in setOf("l.facebook.com", "lm.facebook.com", "l.instagram.com", "l.threads.net") -> "u"
            hostMatches(host, "google.com") && path == "/url" -> "q"
            host == "out.reddit.com" -> "url"
            else -> return null
        }

        val params = parseSimpleQuery(rawQuery)
        val fallbackTarget = if (hostMatches(host, "google.com") && path == "/url") params["url"] else null
        val rawTarget = params[targetKey] ?: fallbackTarget ?: return null

        val decoded = safeDecode(rawTarget)
        return if (decoded.startsWith("http://", ignoreCase = true) ||
            decoded.startsWith("https://", ignoreCase = true)
        ) {
            decoded
        } else {
            null
        }
    }

    private fun parseSimpleQuery(rawQuery: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eqIdx = pair.indexOf('=')
            if (eqIdx > 0) {
                val key = pair.substring(0, eqIdx).lowercase(Locale.ROOT)
                val value = pair.substring(eqIdx + 1)
                if (key !in map) {
                    map[key] = value
                }
            }
        }
        return map
    }

    private fun safeDecode(value: String): String {
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
