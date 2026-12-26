package com.dt.linksanitizer

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.dt.linksanitizer.core.UrlSanitizer
import com.dt.linksanitizer.util.ShareActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Headless transparent Activity for the Quick/Auto flow.
 * Handles ACTION_SEND (all text MIME types) and ACTION_PROCESS_TEXT (selected text menu),
 * expands shortlinks / cleans tracking params automatically, and opens the share sheet.
 */
class SanitizeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = ShareActions.extractIncomingText(this, intent)
        if (!sharedText.isNullOrBlank()) {
            lifecycleScope.launch(Dispatchers.IO) {
                val result = UrlSanitizer.sanitizeAuto(sharedText)
                withContext(Dispatchers.Main) {
                    ShareActions.shareText(this@SanitizeActivity, result.cleanUrl)
                    finish()
                }
            }
        } else {
            finish()
        }
    }
}
