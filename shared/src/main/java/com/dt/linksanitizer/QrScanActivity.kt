package com.dt.linksanitizer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dt.linksanitizer.shared.R
import com.dt.linksanitizer.util.QrCodeDecoder
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class QrScanActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_QR_RESULT = "extra_qr_result"
    }

    private lateinit var previewView: PreviewView
    private lateinit var tvScanHint: TextView
    private lateinit var btnGallery: Button
    private lateinit var btnTorch: Button
    private lateinit var btnClose: Button

    private lateinit var analysisExecutor: ExecutorService
    private val hasDeliveredResult = AtomicBoolean(false)
    private var activeCamera: Camera? = null
    private var torchEnabled = false

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCamera()
        } else {
            tvScanHint.text = "Izin kamera ditolak. Anda tetap bisa memilih gambar QR dari galeri."
        }
    }

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        tvScanHint.text = "Membaca QR code dari gambar..."
        lifecycleScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                QrCodeDecoder.decodeFromUri(this@QrScanActivity, uri)
            }
            if (decoded != null) {
                deliverResult(decoded)
            } else {
                tvScanHint.text = "Arahkan kamera ke QR code atau pilih gambar dari galeri"
                Toast.makeText(
                    this@QrScanActivity,
                    "QR code tidak ditemukan di gambar tersebut",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_qr_scan)

        previewView = findViewById(R.id.previewView)
        tvScanHint = findViewById(R.id.tvScanHint)
        btnGallery = findViewById(R.id.btnScanGallery)
        btnTorch = findViewById(R.id.btnScanTorch)
        btnClose = findViewById(R.id.btnScanClose)

        analysisExecutor = Executors.newSingleThreadExecutor()

        btnGallery.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnTorch.setOnClickListener {
            val camera = activeCamera ?: return@setOnClickListener
            torchEnabled = !torchEnabled
            camera.cameraControl.enableTorch(torchEnabled)
            btnTorch.text = if (torchEnabled) "Matikan" else "Flash"
        }

        btnClose.setOnClickListener {
            finish()
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val cameraProvider = try {
                providerFuture.get()
            } catch (_: Exception) {
                tvScanHint.text = "Kamera tidak tersedia. Gunakan tombol Galeri."
                return@addListener
            }

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val reader = QRCodeReader()
            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analysis ->
                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        try {
                            if (!hasDeliveredResult.get()) {
                                val text = QrCodeDecoder.decodeFromImageProxy(imageProxy, reader)
                                if (text != null) {
                                    runOnUiThread { deliverResult(text) }
                                }
                            }
                        } finally {
                            imageProxy.close()
                        }
                    }
                }

            try {
                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
                activeCamera = camera
                btnTorch.visibility = if (camera.cameraInfo.hasFlashUnit()) {
                    View.VISIBLE
                } else {
                    View.GONE
                }
            } catch (_: Exception) {
                tvScanHint.text = "Gagal memulai kamera. Gunakan tombol Galeri."
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun deliverResult(text: String) {
        if (!hasDeliveredResult.compareAndSet(false, true)) return
        setResult(RESULT_OK, Intent().putExtra(EXTRA_QR_RESULT, text))
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::analysisExecutor.isInitialized) {
            analysisExecutor.shutdown()
        }
    }
}
