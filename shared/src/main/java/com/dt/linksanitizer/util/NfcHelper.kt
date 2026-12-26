package com.dt.linksanitizer.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.os.Build
import java.nio.charset.Charset
import java.util.Locale

object NfcHelper {

    // NFC Forum URI Record Type Definition prefix table (0x00..0x23)
    private val uriPrefixes = arrayOf(
        "",
        "http://www.",
        "https://www.",
        "http://",
        "https://",
        "tel:",
        "mailto:",
        "ftp://anonymous:anonymous@",
        "ftp://ftp.",
        "ftps://",
        "sftp://",
        "smb://",
        "nfs://",
        "ftp://",
        "dav://",
        "news:",
        "telnet://",
        "imap:",
        "rtsp://",
        "urn:",
        "pop:",
        "sip:",
        "sips:",
        "tftp:",
        "btspp://",
        "btl2cap://",
        "btgoep://",
        "tcpobex://",
        "irdaobex://",
        "file://",
        "urn:epc:id:",
        "urn:epc:tag:",
        "urn:epc:pat:",
        "urn:epc:raw:",
        "urn:epc:",
        "urn:nfc:"
    )

    fun isSupported(context: Context): Boolean {
        return NfcAdapter.getDefaultAdapter(context) != null
    }

    fun isEnabled(context: Context): Boolean {
        return NfcAdapter.getDefaultAdapter(context)?.isEnabled == true
    }

    fun enableReaderMode(activity: Activity, onTagTextRead: (String) -> Unit): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return false
        if (!adapter.isEnabled) return false

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V

        return try {
            adapter.enableReaderMode(activity, { tag ->
                val text = extractTextFromTag(tag)
                if (!text.isNullOrBlank()) {
                    activity.runOnUiThread {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            onTagTextRead(text)
                        }
                    }
                }
            }, flags, null)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun disableReaderMode(activity: Activity) {
        try {
            NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
        } catch (_: Exception) {
            // Ignore when NFC is unavailable or activity not registered
        }
    }

    fun extractUrlFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val action = intent.action
        if (action != NfcAdapter.ACTION_NDEF_DISCOVERED &&
            action != NfcAdapter.ACTION_TECH_DISCOVERED &&
            action != NfcAdapter.ACTION_TAG_DISCOVERED
        ) {
            return null
        }

        val rawMessages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        }

        if (rawMessages != null) {
            for (item in rawMessages) {
                val msg = item as? NdefMessage ?: continue
                val decoded = extractTextFromMessage(msg)
                if (!decoded.isNullOrBlank()) return decoded
            }
        }

        val dataUri = intent.dataString
        if (!dataUri.isNullOrBlank()) return dataUri

        return null
    }

    fun extractTextFromTag(tag: Tag): String? {
        val ndef = Ndef.get(tag) ?: return null
        val message = ndef.cachedNdefMessage ?: try {
            ndef.connect()
            ndef.ndefMessage
        } catch (_: Exception) {
            null
        } finally {
            try {
                if (ndef.isConnected) ndef.close()
            } catch (_: Exception) {
                // Ignore close errors
            }
        }
        return message?.let { extractTextFromMessage(it) }
    }

    private fun extractTextFromMessage(message: NdefMessage): String? {
        var firstFallback: String? = null
        for (record in message.records) {
            val decoded = decodeRecord(record) ?: continue
            if (decoded.startsWith("http://", ignoreCase = true) ||
                decoded.startsWith("https://", ignoreCase = true)
            ) {
                return decoded
            }
            if (firstFallback == null) {
                firstFallback = decoded
            }
        }
        return firstFallback
    }

    private fun decodeRecord(record: NdefRecord): String? {
        return try {
            when (record.tnf) {
                NdefRecord.TNF_WELL_KNOWN -> when {
                    record.type.contentEquals(NdefRecord.RTD_URI) -> decodeUriRecord(record.payload)
                    record.type.contentEquals(NdefRecord.RTD_TEXT) -> decodeTextRecord(record.payload)
                    else -> null
                }

                NdefRecord.TNF_ABSOLUTE_URI -> {
                    val uriFromPayload = String(record.payload, Charset.forName("UTF-8")).trim()
                    val uriFromType = String(record.type, Charset.forName("UTF-8")).trim()
                    when {
                        uriFromPayload.startsWith("http://", true) ||
                            uriFromPayload.startsWith("https://", true) -> uriFromPayload

                        uriFromType.isNotEmpty() -> uriFromType
                        uriFromPayload.isNotEmpty() -> uriFromPayload
                        else -> null
                    }
                }

                NdefRecord.TNF_MIME_MEDIA -> {
                    val mime = String(record.type, Charset.forName("US-ASCII")).lowercase(Locale.ROOT)
                    if (mime.startsWith("text/")) {
                        String(record.payload, Charset.forName("UTF-8")).trim().takeIf { it.isNotEmpty() }
                    } else {
                        null
                    }
                }

                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeUriRecord(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val prefixCode = payload[0].toInt() and 0xFF
        val prefix = uriPrefixes.getOrNull(prefixCode) ?: ""
        val rest = String(payload, 1, payload.size - 1, Charset.forName("UTF-8"))
        return (prefix + rest).trim().takeIf { it.isNotEmpty() }
    }

    private fun decodeTextRecord(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val status = payload[0].toInt() and 0xFF
        val isUtf16 = (status and 0x80) != 0
        val langLength = status and 0x3F
        val textOffset = 1 + langLength
        if (textOffset >= payload.size) return null
        val charset = Charset.forName(if (isUtf16) "UTF-16" else "UTF-8")
        return String(payload, textOffset, payload.size - textOffset, charset)
            .trim()
            .takeIf { it.isNotEmpty() }
    }
}
