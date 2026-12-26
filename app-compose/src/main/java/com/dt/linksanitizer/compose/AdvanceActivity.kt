package com.dt.linksanitizer.compose

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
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

class AdvanceActivity : ComponentActivity() {

    private var incomingTextState = mutableStateOf<String?>(null)
    private var incomingCounter = mutableStateOf(0)
    private var nfcActiveState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractIncoming(intent)
        setContent {
            LinkSanitizerTheme {
                AdvanceScreen(
                    incomingText = incomingTextState.value,
                    incomingVersion = incomingCounter.value,
                    nfcActive = nfcActiveState.value
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcActiveState.value = NfcHelper.enableReaderMode(this) { tagText ->
            Toast.makeText(this, "Tag NFC terbaca", Toast.LENGTH_SHORT).show()
            incomingTextState.value = tagText
            incomingCounter.value++
        }
    }

    override fun onPause() {
        NfcHelper.disableReaderMode(this)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractIncoming(intent)
    }

    private fun extractIncoming(intent: Intent?) {
        val text = ShareActions.extractIncomingText(this, intent)
        if (!text.isNullOrBlank()) {
            incomingTextState.value = text
            incomingCounter.value++
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdvanceScreen(
    incomingText: String?,
    incomingVersion: Int,
    nfcActive: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var parsedUrl by remember { mutableStateOf<ParsedUrl?>(null) }
    var formatMode by remember { mutableStateOf(UrlFormatMode.LONG) }
    var isExpanding by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrTargetUrl by remember { mutableStateOf<String?>(null) }
    var handledVersion by remember { mutableStateOf(0) }

    fun applyParsed(parsed: ParsedUrl) {
        parsedUrl = parsed
        val ytInfo = YouTubeHandler.parse(parsed)
        formatMode = if (ytInfo != null && TrackingRules.normalizeHost(parsed.host) == "youtu.be") {
            UrlFormatMode.SHORT
        } else {
            UrlFormatMode.LONG
        }
    }

    fun loadFromRawText(rawText: String, forceExpand: Boolean) {
        val extracted = UrlTokenizer.extractUrl(rawText)
        if (extracted == null) {
            inputText = rawText
            parsedUrl = null
            statusMessage = "Tidak ditemukan URL http/https pada teks."
            return
        }

        inputText = extracted
        val initialParsed = UrlTokenizer.parse(extracted)
        if (initialParsed != null) {
            applyParsed(initialParsed)
        }

        val shouldExpand = forceExpand ||
            TrackingRules.shouldExpand(extracted) ||
            TrackingRules.unwrapRedirect(extracted) != null

        if (!shouldExpand) {
            statusMessage = null
            return
        }

        isExpanding = true
        statusMessage = "Membuka redirect / memperluas shortlink..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                UrlExpander.expand(extracted, force = forceExpand)
            }
            isExpanding = false
            val resolvedParsed = UrlTokenizer.parse(result.resolvedUrl)
            statusMessage = when {
                result.wasExpanded && resolvedParsed != null -> {
                    applyParsed(resolvedParsed)
                    "Shortlink diperluas (${result.hops} redirect)."
                }

                result.errorMessage != null ->
                    "Gagal memperluas link (${result.errorMessage}). Menampilkan URL asli."

                else -> "Tidak ada redirect lanjutan ditemukan."
            }
        }
    }

    val qrScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(QrScanActivity.EXTRA_QR_RESULT)
            if (!scanned.isNullOrBlank()) {
                loadFromRawText(scanned, forceExpand = false)
            }
        }
    }

    LaunchedEffect(incomingText, incomingVersion) {
        if (incomingText != null && incomingVersion != handledVersion) {
            handledVersion = incomingVersion
            loadFromRawText(incomingText, forceExpand = false)
        }
    }

    val currentParsed = parsedUrl
    val outputUrl = currentParsed?.buildUrl()
    val hasUrl = !outputUrl.isNullOrBlank()
    val ytInfo = currentParsed?.let { YouTubeHandler.parse(it) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (outputUrl != null) {
                                ShareActions.shareText(context, outputUrl)
                            }
                        },
                        enabled = hasUrl,
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            painter = painterResource(SharedR.drawable.ic_share),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan", fontSize = 13.sp, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            if (outputUrl != null) {
                                ShareActions.copyToClipboard(context, outputUrl)
                                Toast.makeText(context, "Link disalin", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = hasUrl,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            painter = painterResource(SharedR.drawable.ic_copy),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salin", fontSize = 13.sp, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            if (outputUrl != null) {
                                val bmp = QrCodeGenerator.generate(outputUrl, 640)
                                if (bmp != null) {
                                    qrBitmap = bmp
                                    qrTargetUrl = outputUrl
                                } else {
                                    Toast.makeText(context, "Gagal membuat QR code", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = hasUrl,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            painter = painterResource(SharedR.drawable.ic_qr),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("QR", fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Column {
                Text(
                    text = "Link Sanitizer",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Mode Advance (Compose) · Pilih blok yang ingin dihapus",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Input Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tautan Asli",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Tempel atau ketik link di sini...", fontSize = 13.sp) },
                        maxLines = 3,
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clip = ShareActions.readFromClipboard(context)
                                if (clip == null) {
                                    Toast.makeText(context, "Clipboard kosong", Toast.LENGTH_SHORT).show()
                                } else {
                                    loadFromRawText(clip, forceExpand = false)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                painter = painterResource(SharedR.drawable.ic_paste),
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Tempel", fontSize = 13.sp, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                qrScanLauncher.launch(Intent(context, QrScanActivity::class.java))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                painter = painterResource(SharedR.drawable.ic_qr),
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Scan QR", fontSize = 13.sp, maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val src = outputUrl ?: inputText
                                if (src.isBlank()) {
                                    Toast.makeText(context, "Masukkan link terlebih dahulu", Toast.LENGTH_SHORT).show()
                                } else {
                                    loadFromRawText(src, forceExpand = true)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text("Expand", fontSize = 13.sp, maxLines = 1)
                        }

                        Button(
                            onClick = {
                                if (inputText.isBlank()) {
                                    Toast.makeText(context, "Masukkan link terlebih dahulu", Toast.LENGTH_SHORT).show()
                                } else {
                                    loadFromRawText(inputText, forceExpand = false)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text("Muat", fontSize = 13.sp, maxLines = 1)
                        }
                    }

                    if (nfcActive) {
                        Text(
                            text = "NFC aktif — tempelkan tag NFC berisi URL untuk langsung dimuat.",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isExpanding) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (currentParsed != null && outputUrl != null) {
                // Preview Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Pratinjau Link Hasil",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(10.dp)
                        ) {
                            SelectionContainer {
                                Text(
                                    text = outputUrl,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        if (ytInfo != null && ytInfo.canToggleShortLong) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Format YouTube",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FormatToggleButton(
                                        label = "Short",
                                        selected = formatMode == UrlFormatMode.SHORT,
                                        onClick = {
                                            parsedUrl = YouTubeHandler.switchFormat(currentParsed, UrlFormatMode.SHORT)
                                            formatMode = UrlFormatMode.SHORT
                                        }
                                    )
                                    FormatToggleButton(
                                        label = "Long",
                                        selected = formatMode == UrlFormatMode.LONG,
                                        onClick = {
                                            parsedUrl = YouTubeHandler.switchFormat(currentParsed, UrlFormatMode.LONG)
                                            formatMode = UrlFormatMode.LONG
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Editor Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Blok URL (Ketuk untuk Hapus/Aktifkan)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )

                        val activeTrackers = currentParsed.activeTrackingCount()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { parsedUrl = currentParsed.disableTrackingParams() },
                                enabled = activeTrackers > 0,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (activeTrackers > 0) "Hapus Tracker ($activeTrackers)" else "Tracker Bersih",
                                    fontSize = 12.sp,
                                    color = if (activeTrackers > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { parsedUrl = currentParsed.enableAll() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("Aktifkan Semua", fontSize = 12.sp, maxLines = 1)
                            }
                        }

                        // Host badge
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Host / Domain (tetap)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "${currentParsed.scheme}://${currentParsed.authority}",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Path segments
                        if (currentParsed.pathSegments.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Path (pemisah /)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    currentParsed.pathSegments.forEach { seg ->
                                        UrlBlockChip(
                                            text = "/${seg.displayValue}",
                                            enabled = seg.enabled,
                                            isTracking = false,
                                            onClick = { parsedUrl = currentParsed.togglePath(seg.index) }
                                        )
                                    }
                                }
                            }
                        }

                        // Query params
                        if (currentParsed.queryParams.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Query Parameters (pemisah ? dan &)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    currentParsed.queryParams.forEach { param ->
                                        UrlBlockChip(
                                            text = if (param.isTracking) "${param.displayText()} !" else param.displayText(),
                                            enabled = param.enabled,
                                            isTracking = param.isTracking,
                                            onClick = { parsedUrl = currentParsed.toggleParam(param.index) }
                                        )
                                    }
                                }
                            }
                        }

                        // Fragment
                        val frag = currentParsed.fragment
                        if (frag != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Fragment (pemisah #)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                UrlBlockChip(
                                    text = "#${frag.displayValue}",
                                    enabled = frag.enabled,
                                    isTracking = false,
                                    onClick = { parsedUrl = currentParsed.toggleFragment() }
                                )
                            }
                        }

                        Text(
                            text = "Blok berwarna kuning terdeteksi sebagai parameter pelacakan. Tanda /, ?, &, # otomatis disesuaikan saat blok dihapus.",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Bagikan link ke LS Advance atau tempel tautan di atas untuk mulai mengedit bagian-bagian URL.",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    val activeQr = qrBitmap
    val activeQrUrl = qrTargetUrl
    if (activeQr != null && activeQrUrl != null) {
        Dialog(onDismissRequest = { qrBitmap = null; qrTargetUrl = null }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "QR Code Link Bersih",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Image(
                        bitmap = activeQr.asImageBitmap(),
                        contentDescription = "QR Code",
                        modifier = Modifier
                            .size(230.dp)
                            .background(Color.White, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                    Text(
                        text = activeQrUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Button(
                        onClick = { qrBitmap = null; qrTargetUrl = null },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Tutup")
                    }
                }
            }
        }
    }
}

@Composable
private fun UrlBlockChip(
    text: String,
    enabled: Boolean,
    isTracking: Boolean,
    onClick: () -> Unit
) {
    val bgColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant
        isTracking -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outline
        isTracking -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        isTracking -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 12.5.sp,
            textDecoration = if (enabled) TextDecoration.None else TextDecoration.LineThrough,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun FormatToggleButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    if (selected) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Text(label, fontSize = 12.sp)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Text(label, fontSize = 12.sp)
        }
    }
}
