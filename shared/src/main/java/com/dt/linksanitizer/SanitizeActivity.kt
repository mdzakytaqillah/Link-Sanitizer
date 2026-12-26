package com.dt.linksanitizer

import android.content.Intent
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
 * Receives shared text, expands shortlinks / cleans tracking params automatically,
 * and opens the Android share sheet immediately.
 */
class SanitizeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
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
        } else {
            finish()
        }
    }
}
