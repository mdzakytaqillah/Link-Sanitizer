package com.dt.linksanitizer.xml

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.Window
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dt.linksanitizer.QrScanActivity
import com.dt.linksanitizer.core.ParsedUrl
import com.dt.linksanitizer.core.TrackingRules
import com.dt.linksanitizer.core.UrlExpander
import com.dt.linksanitizer.core.UrlFormatMode
import com.dt.linksanitizer.core.UrlTokenizer
import com.dt.linksanitizer.core.YouTubeHandler
import com.dt.linksanitizer.shared.R as SharedR
import com.dt.linksanitizer.util.NfcHelper
import com.dt.linksanitizer.util.QrCodeGenerator
import com.dt.linksanitizer.util.ShareActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdvanceActivity : AppCompatActivity() {

    private lateinit var etUrlInput: EditText
    private lateinit var btnPaste: Button
    private lateinit var btnScanQr: Button
    private lateinit var btnExpand: Button
    private lateinit var btnParse: Button
    private lateinit var tvNfcHint: TextView
    private lateinit var layoutStatus: LinearLayout
    private lateinit var progressExpand: ProgressBar
    private lateinit var tvStatus: TextView

    private lateinit var cardPreview: LinearLayout
    private lateinit var tvPreviewUrl: TextView
    private lateinit var layoutFormatToggle: LinearLayout
    private lateinit var btnFormatShort: Button
    private lateinit var btnFormatLong: Button

    private lateinit var cardEditor: LinearLayout
    private lateinit var btnStripTrackers: Button
    private lateinit var btnResetAll: Button
    private lateinit var tvHostBadge: TextView
    private lateinit var tvPathLabel: TextView
    private lateinit var flowPath: FlowLayout
    private lateinit var tvQueryLabel: TextView
    private lateinit var flowQuery: FlowLayout
    private lateinit var tvFragmentLabel: TextView
    private lateinit var flowFragment: FlowLayout
    private lateinit var tvEmptyState: TextView

    private lateinit var btnShare: Button
    private lateinit var btnCopy: Button
    private lateinit var btnQr: Button

    private var parsedUrl: ParsedUrl? = null
    private var formatMode: UrlFormatMode = UrlFormatMode.LONG

    private val qrScanLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val scanned = result.data?.getStringExtra(QrScanActivity.EXTRA_QR_RESULT)
            if (!scanned.isNullOrBlank()) {
                loadFromRawText(scanned, forceExpand = false)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_advance)
        bindViews()
        setupListeners()
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val nfcActive = NfcHelper.enableReaderMode(this) { tagText ->
            Toast.makeText(this, "Tag NFC terbaca", Toast.LENGTH_SHORT).show()
            loadFromRawText(tagText, forceExpand = false)
        }
        tvNfcHint.visibility = if (nfcActive) View.VISIBLE else View.GONE
    }

    override fun onPause() {
        NfcHelper.disableReaderMode(this)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun bindViews() {
        etUrlInput = findViewById(R.id.etUrlInput)
        btnPaste = findViewById(R.id.btnPaste)
        btnScanQr = findViewById(R.id.btnScanQr)
        btnExpand = findViewById(R.id.btnExpand)
        btnParse = findViewById(R.id.btnParse)
        tvNfcHint = findViewById(R.id.tvNfcHint)
        layoutStatus = findViewById(R.id.layoutStatus)
        progressExpand = findViewById(R.id.progressExpand)
        tvStatus = findViewById(R.id.tvStatus)

        cardPreview = findViewById(R.id.cardPreview)
        tvPreviewUrl = findViewById(R.id.tvPreviewUrl)
        layoutFormatToggle = findViewById(R.id.layoutFormatToggle)
        btnFormatShort = findViewById(R.id.btnFormatShort)
        btnFormatLong = findViewById(R.id.btnFormatLong)

        cardEditor = findViewById(R.id.cardEditor)
        btnStripTrackers = findViewById(R.id.btnStripTrackers)
        btnResetAll = findViewById(R.id.btnResetAll)
        tvHostBadge = findViewById(R.id.tvHostBadge)
        tvPathLabel = findViewById(R.id.tvPathLabel)
        flowPath = findViewById(R.id.flowPath)
        tvQueryLabel = findViewById(R.id.tvQueryLabel)
        flowQuery = findViewById(R.id.flowQuery)
        tvFragmentLabel = findViewById(R.id.tvFragmentLabel)
        flowFragment = findViewById(R.id.flowFragment)
        tvEmptyState = findViewById(R.id.tvEmptyState)

        btnShare = findViewById(R.id.btnShare)
        btnCopy = findViewById(R.id.btnCopy)
        btnQr = findViewById(R.id.btnQr)
    }

    private fun setupListeners() {
        btnPaste.setOnClickListener {
            val clipText = ShareActions.readFromClipboard(this)
            if (clipText == null) {
                Toast.makeText(this, "Clipboard kosong", Toast.LENGTH_SHORT).show()
            } else {
                loadFromRawText(clipText, forceExpand = false)
            }
        }

        btnScanQr.setOnClickListener {
            qrScanLauncher.launch(Intent(this, QrScanActivity::class.java))
        }

        btnParse.setOnClickListener {
            val text = etUrlInput.text.toString()
            if (text.isBlank()) {
                Toast.makeText(this, "Masukkan link terlebih dahulu", Toast.LENGTH_SHORT).show()
            } else {
                loadFromRawText(text, forceExpand = false)
            }
        }

        btnExpand.setOnClickListener {
            val currentText = parsedUrl?.buildUrl() ?: etUrlInput.text.toString()
            if (currentText.isBlank()) {
                Toast.makeText(this, "Masukkan link terlebih dahulu", Toast.LENGTH_SHORT).show()
            } else {
                loadFromRawText(currentText, forceExpand = true)
            }
        }

        btnFormatShort.setOnClickListener {
            val current = parsedUrl ?: return@setOnClickListener
            parsedUrl = YouTubeHandler.switchFormat(current, UrlFormatMode.SHORT)
            formatMode = UrlFormatMode.SHORT
            render()
        }

        btnFormatLong.setOnClickListener {
            val current = parsedUrl ?: return@setOnClickListener
            parsedUrl = YouTubeHandler.switchFormat(current, UrlFormatMode.LONG)
            formatMode = UrlFormatMode.LONG
            render()
        }

        btnStripTrackers.setOnClickListener {
            val current = parsedUrl ?: return@setOnClickListener
            parsedUrl = current.disableTrackingParams()
            render()
        }

        btnResetAll.setOnClickListener {
            val current = parsedUrl ?: return@setOnClickListener
            parsedUrl = current.enableAll()
            render()
        }

        btnShare.setOnClickListener {
            val output = getOutputUrl() ?: return@setOnClickListener
            ShareActions.shareText(this, output)
        }

        btnCopy.setOnClickListener {
            val output = getOutputUrl() ?: return@setOnClickListener
            ShareActions.copyToClipboard(this, output)
            Toast.makeText(this, "Link disalin", Toast.LENGTH_SHORT).show()
        }

        btnQr.setOnClickListener {
            val output = getOutputUrl() ?: return@setOnClickListener
            showQrDialog(output)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val incoming = ShareActions.extractIncomingText(this, intent)
        if (!incoming.isNullOrBlank()) {
            loadFromRawText(incoming, forceExpand = false)
            return
        }
        render()
    }

    private fun loadFromRawText(rawText: String, forceExpand: Boolean) {
        val extracted = UrlTokenizer.extractUrl(rawText)
        if (extracted == null) {
            etUrlInput.setText(rawText)
            showStatus(loading = false, message = "Tidak ditemukan URL http/https pada teks.")
            parsedUrl = null
            render()
            return
        }

        etUrlInput.setText(extracted)
        val initialParsed = UrlTokenizer.parse(extracted)
        if (initialParsed != null) {
            applyParsedUrl(initialParsed)
        }

        val shouldRunExpand = forceExpand ||
            TrackingRules.shouldExpand(extracted) ||
            TrackingRules.unwrapRedirect(extracted) != null

        if (!shouldRunExpand) {
            if (initialParsed != null) {
                hideStatus()
            }
            return
        }

        showStatus(loading = true, message = "Membuka redirect / memperluas shortlink...")
        lifecycleScope.launch(Dispatchers.IO) {
            val result = UrlExpander.expand(extracted, force = forceExpand)
            withContext(Dispatchers.Main) {
                val resolvedParsed = UrlTokenizer.parse(result.resolvedUrl)
                if (result.wasExpanded && resolvedParsed != null) {
                    applyParsedUrl(resolvedParsed)
                    showStatus(
                        loading = false,
                        message = "Shortlink diperluas (${result.hops} redirect)."
                    )
                } else if (result.errorMessage != null) {
                    showStatus(
                        loading = false,
                        message = "Gagal memperluas link (${result.errorMessage}). Menampilkan URL asli."
                    )
                } else {
                    showStatus(
                        loading = false,
                        message = "Tidak ada redirect lanjutan ditemukan."
                    )
                }
            }
        }
    }

    private fun applyParsedUrl(parsed: ParsedUrl) {
        parsedUrl = parsed
        val ytInfo = YouTubeHandler.parse(parsed)
        formatMode = if (ytInfo != null && TrackingRules.normalizeHost(parsed.host) == "youtu.be") {
            UrlFormatMode.SHORT
        } else {
            UrlFormatMode.LONG
        }
        render()
    }

    private fun render() {
        val current = parsedUrl
        val hasUrl = current != null

        cardPreview.visibility = if (hasUrl) View.VISIBLE else View.GONE
        cardEditor.visibility = if (hasUrl) View.VISIBLE else View.GONE
        tvEmptyState.visibility = if (hasUrl) View.GONE else View.VISIBLE

        btnShare.isEnabled = hasUrl
        btnCopy.isEnabled = hasUrl
        btnQr.isEnabled = hasUrl
        val actionAlpha = if (hasUrl) 1f else 0.45f
        btnShare.alpha = actionAlpha
        btnCopy.alpha = actionAlpha
        btnQr.alpha = actionAlpha

        if (current == null) return

        tvPreviewUrl.text = current.buildUrl()
        tvHostBadge.text = "${current.scheme}://${current.authority}"

        // YouTube Short / Long toggle
        val ytInfo = YouTubeHandler.parse(current)
        if (ytInfo != null && ytInfo.canToggleShortLong) {
            layoutFormatToggle.visibility = View.VISIBLE
            styleToggleButton(btnFormatShort, formatMode == UrlFormatMode.SHORT)
            styleToggleButton(btnFormatLong, formatMode == UrlFormatMode.LONG)
        } else {
            layoutFormatToggle.visibility = View.GONE
        }

        // Tracker helper button label
        val activeTrackers = current.activeTrackingCount()
        btnStripTrackers.isEnabled = activeTrackers > 0
        btnStripTrackers.alpha = if (activeTrackers > 0) 1f else 0.45f
        btnStripTrackers.text = if (activeTrackers > 0) {
            "Hapus Tracker ($activeTrackers)"
        } else {
            "Tracker Bersih"
        }

        // Path chips
        flowPath.removeAllViews()
        if (current.pathSegments.isNotEmpty()) {
            tvPathLabel.visibility = View.VISIBLE
            flowPath.visibility = View.VISIBLE
            for (seg in current.pathSegments) {
                val chip = createChip(
                    text = "/${seg.displayValue}",
                    enabled = seg.enabled,
                    isTracking = false
                ) {
                    parsedUrl = parsedUrl?.togglePath(seg.index)
                    render()
                }
                flowPath.addView(chip)
            }
        } else {
            tvPathLabel.visibility = View.GONE
            flowPath.visibility = View.GONE
        }

        // Query param chips
        flowQuery.removeAllViews()
        if (current.queryParams.isNotEmpty()) {
            tvQueryLabel.visibility = View.VISIBLE
            flowQuery.visibility = View.VISIBLE
            for (param in current.queryParams) {
                val label = if (param.isTracking) {
                    "${param.displayText()} !"
                } else {
                    param.displayText()
                }
                val chip = createChip(
                    text = label,
                    enabled = param.enabled,
                    isTracking = param.isTracking
                ) {
                    parsedUrl = parsedUrl?.toggleParam(param.index)
                    render()
                }
                flowQuery.addView(chip)
            }
        } else {
            tvQueryLabel.visibility = View.GONE
            flowQuery.visibility = View.GONE
        }

        // Fragment chip
        flowFragment.removeAllViews()
        val frag = current.fragment
        if (frag != null) {
            tvFragmentLabel.visibility = View.VISIBLE
            flowFragment.visibility = View.VISIBLE
            val chip = createChip(
                text = "#${frag.displayValue}",
                enabled = frag.enabled,
                isTracking = false
            ) {
                parsedUrl = parsedUrl?.toggleFragment()
                render()
            }
            flowFragment.addView(chip)
        } else {
            tvFragmentLabel.visibility = View.GONE
            flowFragment.visibility = View.GONE
        }
    }

    private fun createChip(
        text: String,
        enabled: Boolean,
        isTracking: Boolean,
        onClick: () -> Unit
    ): TextView {
        val bgColorRes: Int
        val strokeColorRes: Int
        val textColorRes: Int

        when {
            !enabled -> {
                bgColorRes = SharedR.color.ls_chip_disabled_bg
                strokeColorRes = SharedR.color.ls_border
                textColorRes = SharedR.color.ls_chip_disabled_text
            }

            isTracking -> {
                bgColorRes = SharedR.color.ls_warning_soft
                strokeColorRes = SharedR.color.ls_warning
                textColorRes = SharedR.color.ls_warning
            }

            else -> {
                bgColorRes = SharedR.color.ls_primary_soft
                strokeColorRes = SharedR.color.ls_primary
                textColorRes = SharedR.color.ls_primary
            }
        }

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(18).toFloat()
            setColor(ContextCompat.getColor(this@AdvanceActivity, bgColorRes))
            setStroke(dpToPx(1), ContextCompat.getColor(this@AdvanceActivity, strokeColorRes))
        }

        return TextView(this).apply {
            this.text = text
            textSize = 12.5f
            maxLines = 2
            setTextColor(ContextCompat.getColor(this@AdvanceActivity, textColorRes))
            background = bg
            setPadding(dpToPx(12), dpToPx(7), dpToPx(12), dpToPx(7))
            if (!enabled) {
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    private fun styleToggleButton(button: Button, selected: Boolean) {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(8).toFloat()
            if (selected) {
                setColor(ContextCompat.getColor(this@AdvanceActivity, SharedR.color.ls_primary))
            } else {
                setColor(ContextCompat.getColor(this@AdvanceActivity, SharedR.color.ls_surface_alt))
                setStroke(dpToPx(1), ContextCompat.getColor(this@AdvanceActivity, SharedR.color.ls_border))
            }
        }
        button.background = bg
        button.setTextColor(
            ContextCompat.getColor(
                this,
                if (selected) SharedR.color.ls_on_primary else SharedR.color.ls_text_primary
            )
        )
    }

    private fun showStatus(loading: Boolean, message: String) {
        layoutStatus.visibility = View.VISIBLE
        progressExpand.visibility = if (loading) View.VISIBLE else View.GONE
        tvStatus.text = message
    }

    private fun hideStatus() {
        layoutStatus.visibility = View.GONE
        progressExpand.visibility = View.GONE
    }

    private fun getOutputUrl(): String? {
        val url = parsedUrl?.buildUrl()
        if (url.isNullOrBlank()) {
            Toast.makeText(this, "Belum ada link valid", Toast.LENGTH_SHORT).show()
            return null
        }
        return url
    }

    private fun showQrDialog(url: String) {
        val bitmap = QrCodeGenerator.generate(url, 640)
        if (bitmap == null) {
            Toast.makeText(this, "Gagal membuat QR code", Toast.LENGTH_SHORT).show()
            return
        }

        val dialog = Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.dialog_qr)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        dialog.findViewById<ImageView>(R.id.ivQrCode).setImageBitmap(bitmap)
        dialog.findViewById<TextView>(R.id.tvQrUrl).text = url
        dialog.findViewById<Button>(R.id.btnQrClose).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
