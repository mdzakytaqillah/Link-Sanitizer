package com.dt.linksanitizer.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter

object ShareActions {

    /**
     * Extracts text/URL from supported incoming Intents:
     * - ACTION_SEND (all text MIME types): EXTRA_TEXT, EXTRA_HTML_TEXT, or clipData
     * - ACTION_PROCESS_TEXT: EXTRA_PROCESS_TEXT (selected text menu)
     * - NFC NDEF_DISCOVERED / TECH_DISCOVERED / TAG_DISCOVERED
     */
    fun extractIncomingText(context: Context, intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }
                    ?: intent.getStringExtra(Intent.EXTRA_HTML_TEXT)?.takeIf { it.isNotBlank() }
                    ?: intent.clipData?.let { clip ->
                        if (clip.itemCount > 0) {
                            clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
                        } else {
                            null
                        }
                    }
            }

            Intent.ACTION_PROCESS_TEXT -> {
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.takeIf { it.isNotBlank() }
            }

            NfcAdapter.ACTION_NDEF_DISCOVERED,
            NfcAdapter.ACTION_TECH_DISCOVERED,
            NfcAdapter.ACTION_TAG_DISCOVERED -> {
                NfcHelper.extractUrlFromIntent(intent)
            }

            else -> null
        }
    }

    /**
     * Opens the system share sheet with the cleaned URL.
     * Intentionally does NOT exclude Link Sanitizer from the target list.
     */
    fun shareText(context: Context, text: String, chooserTitle: String = "Bagikan link bersih ke...") {
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle)
        context.startActivity(chooser)
    }

    fun copyToClipboard(context: Context, text: String, label: String = "Link Bersih") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readFromClipboard(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }
}
