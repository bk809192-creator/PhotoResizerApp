package com.photoresizer.app

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.canhub.cropper.CropImageView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var cropImageView: CropImageView
    private lateinit var layoutPlaceholder: LinearLayout
    private lateinit var layoutCustomSize: LinearLayout
    private lateinit var progressOverlay: FrameLayout
    private lateinit var etWidth: EditText
    private lateinit var etHeight: EditText
    private lateinit var etTargetKb: EditText

    private var hasImage = false
    private var isCustomSize = false
    private var cameraImageUri: Uri? = null
    private var pendingSaveFormat: String? = null

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                loadUriIntoCropper(uri)
            }
        }

    private val takePictureLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val uri = cameraImageUri
            if (success && uri != null) {
                loadUriIntoCropper(uri)
            }
        }

    private val requestStoragePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val fmt = pendingSaveFormat
            pendingSaveFormat = null
            if (granted && fmt != null) {
                startResizeAndSave(fmt)
            } else if (!granted) {
                Toast.makeText(this, "Save karne ke liye Storage permission chahiye", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val rootView = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        cropImageView = findViewById(R.id.cropImageView)
        layoutPlaceholder = findViewById(R.id.layoutPlaceholder)
        layoutCustomSize = findViewById(R.id.layoutCustomSize)
        progressOverlay = findViewById(R.id.progressOverlay)
        etWidth = findViewById(R.id.etWidth)
        etHeight = findViewById(R.id.etHeight)
        etTargetKb = findViewById(R.id.etTargetKb)

        val toggleCropMode = findViewById<MaterialButtonToggleGroup>(R.id.toggleCropMode)

        findViewById<MaterialButton>(R.id.btnGallery).setOnClickListener { openGallery() }
        findViewById<MaterialButton>(R.id.btnPickGalleryEmpty).setOnClickListener { openGallery() }
        findViewById<MaterialButton>(R.id.btnCamera).setOnClickListener { openCamera() }
        findViewById<MaterialButton>(R.id.btnCaptureCameraEmpty).setOnClickListener { openCamera() }

        findViewById<MaterialButton>(R.id.btnRotate).setOnClickListener {
            if (hasImage) {
                cropImageView.rotateImage(90)
            } else {
                Toast.makeText(this, "Pehle photo select karein", Toast.LENGTH_SHORT).show()
            }
        }

        toggleCropMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            if (checkedId == R.id.btnModeCustom) {
                isCustomSize = true
                layoutCustomSize.visibility = View.VISIBLE
                applyCustomAspectRatio()
            } else {
                isCustomSize = false
                layoutCustomSize.visibility = View.GONE
                cropImageView.setFixedAspectRatio(false)
            }
        }

        val sizeWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isCustomSize) applyCustomAspectRatio()
            }
        }
        etWidth.addTextChangedListener(sizeWatcher)
        etHeight.addTextChangedListener(sizeWatcher)

        findViewById<Chip>(R.id.chip20kb).setOnClickListener { etTargetKb.setText("20") }
        findViewById<Chip>(R.id.chip50kb).setOnClickListener { etTargetKb.setText("50") }
        findViewById<Chip>(R.id.chip100kb).setOnClickListener { etTargetKb.setText("100") }
        findViewById<Chip>(R.id.chip200kb).setOnClickListener { etTargetKb.setText("200") }

        findViewById<MaterialButton>(R.id.btnSaveJpg).setOnClickListener { checkAndSave("JPG") }
        findViewById<MaterialButton>(R.id.btnSavePdf).setOnClickListener { checkAndSave("PDF") }
    }

    private fun openGallery() {
        pickMediaLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    private fun openCamera() {
        try {
            val photoFile = File(cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
            cameraImageUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(this, "Camera open karne mein error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadUriIntoCropper(uri: Uri) {
        hasImage = true
        layoutPlaceholder.visibility = View.GONE
        cropImageView.visibility = View.VISIBLE
        cropImageView.setImageUriAsync(uri)
        if (isCustomSize) {
            applyCustomAspectRatio()
        } else {
            cropImageView.setFixedAspectRatio(false)
        }
    }

    private fun applyCustomAspectRatio() {
        val w = etWidth.text.toString().toIntOrNull() ?: 0
        val h = etHeight.text.toString().toIntOrNull() ?: 0
        if (w > 0 && h > 0) {
            cropImageView.setAspectRatio(w.coerceAtMost(10000), h.coerceAtMost(10000))
        }
    }

    private fun checkAndSave(format: String) {
        if (!hasImage) {
            Toast.makeText(this, "Pehle Gallery ya Camera se photo chunein", Toast.LENGTH_SHORT).show()
            return
        }
        val targetKb = etTargetKb.text.toString().toIntOrNull() ?: 0
        if (targetKb < 5) {
            Toast.makeText(this, "Target KB kam se kam 5 KB likhein", Toast.LENGTH_SHORT).show()
            return
        }
        if (isCustomSize) {
            val w = etWidth.text.toString().toIntOrNull() ?: 0
            val h = etHeight.text.toString().toIntOrNull() ?: 0
            if (w <= 0 || h <= 0) {
                Toast.makeText(this, "Sahi Width aur Height likhein", Toast.LENGTH_SHORT).show()
                return
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val perm = Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                pendingSaveFormat = format
                requestStoragePermissionLauncher.launch(perm)
                return
            }
        }
        startResizeAndSave(format)
    }

    private fun startResizeAndSave(format: String) {
        val cropped = cropImageView.getCroppedImage()
        if (cropped == null) {
            Toast.makeText(this, "Photo load hone ka intezaar karein", Toast.LENGTH_SHORT).show()
            return
        }
        val targetKb = etTargetKb.text.toString().toIntOrNull() ?: 50
        val targetBytes = targetKb * 1024L
        val customW = if (isCustomSize) (etWidth.text.toString().toIntOrNull() ?: cropped.width) else 0
        val customH = if (isCustomSize) (etHeight.text.toString().toIntOrNull() ?: cropped.height) else 0

        progressOverlay.visibility = View.VISIBLE

        Thread {
            try {
                val baseBitmap = if (isCustomSize && customW > 0 && customH > 0) {
                    Bitmap.createScaledBitmap(cropped, customW, customH, true)
                } else {
                    cropped
                }

                val outBytes: ByteArray
                val mimeType: String
                val savedUri: Uri?
                val fileName: String

                if (format == "JPG") {
                    outBytes = compressToJpgBytes(baseBitmap, targetBytes, allowDownscale = !isCustomSize)
                    mimeType = "image/jpeg"
                    fileName = "Photo_${System.currentTimeMillis()}.jpg"
                    savedUri = saveBytesToPictures(fileName, mimeType, outBytes)
                } else {
                    outBytes = compressToPdfBytes(baseBitmap, targetBytes)
                    mimeType = "application/pdf"
                    fileName = "Photo_${System.currentTimeMillis()}.pdf"
                    savedUri = saveBytesToDownloads(fileName, mimeType, outBytes)
                }

                val finalKb = (outBytes.size / 1024.0)
                val infoMsg = "$format save ho gaya!\n\nFile: $fileName\nSize: ${String.format("%.1f", finalKb)} KB\nResolution: ${baseBitmap.width} × ${baseBitmap.height} px"

                runOnUiThread {
                    progressOverlay.visibility = View.GONE
                    showSavedDialog(infoMsg, savedUri, mimeType)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progressOverlay.visibility = View.GONE
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun compressToJpgBytes(bitmap: Bitmap, maxBytes: Long, allowDownscale: Boolean): ByteArray {
        var currentBmp = bitmap
        var bestBytes = ByteArray(0)

        for (step in 0..8) {
            var low = 10
            var high = 100
            var stepBest: ByteArray? = null

            while (low <= high) {
                val mid = (low + high) / 2
                val baos = ByteArrayOutputStream()
                currentBmp.compress(Bitmap.CompressFormat.JPEG, mid, baos)
                val data = baos.toByteArray()
                if (data.size <= maxBytes) {
                    stepBest = data
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }

            if (stepBest != null) {
                return stepBest
            }

            val fallbackBaos = ByteArrayOutputStream()
            currentBmp.compress(Bitmap.CompressFormat.JPEG, 5, fallbackBaos)
            bestBytes = fallbackBaos.toByteArray()
            if (bestBytes.size <= maxBytes) return bestBytes

            if (!allowDownscale && step >= 2) break
            val newW = (currentBmp.width * 0.8f).toInt().coerceAtLeast(60)
            val newH = (currentBmp.height * 0.8f).toInt().coerceAtLeast(60)
            if (newW == currentBmp.width && newH == currentBmp.height) break
            currentBmp = Bitmap.createScaledBitmap(currentBmp, newW, newH, true)
        }
        return bestBytes
    }

    private fun compressToPdfBytes(bitmap: Bitmap, maxBytes: Long): ByteArray {
        var currentBmp = if (bitmap.width > 1600 || bitmap.height > 1600) {
            val scale = 1600f / maxOf(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }

        val pageW = 595
        val pageH = ((pageW.toFloat() * bitmap.height) / bitmap.width).toInt().coerceAtLeast(100)
        var lastBytes = ByteArray(0)

        for (step in 0..12) {
            val pdfDoc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            page.canvas.drawBitmap(currentBmp, null, Rect(0, 0, pageW, pageH), paint)
            pdfDoc.finishPage(page)

            val baos = ByteArrayOutputStream()
            pdfDoc.writeTo(baos)
            pdfDoc.close()

            lastBytes = baos.toByteArray()
            if (lastBytes.size <= maxBytes) {
                return lastBytes
            }

            val newW = (currentBmp.width * 0.78f).toInt().coerceAtLeast(60)
            val newH = (currentBmp.height * 0.78f).toInt().coerceAtLeast(60)
            if (newW == currentBmp.width && newH == currentBmp.height) break
            currentBmp = Bitmap.createScaledBitmap(currentBmp, newW, newH, true)
        }
        return lastBytes
    }

    private fun saveBytesToPictures(fileName: String, mimeType: String, bytes: ByteArray): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PhotoResizer")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            uri
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "PhotoResizer")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { it.write(bytes) }
            MediaScannerConnection.scanFile(this, arrayOf(file.absolutePath), arrayOf(mimeType), null)
            Uri.fromFile(file)
        }
    }

    private fun saveBytesToDownloads(fileName: String, mimeType: String, bytes: ByteArray): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PhotoResizer")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            uri
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "PhotoResizer")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { it.write(bytes) }
            MediaScannerConnection.scanFile(this, arrayOf(file.absolutePath), arrayOf(mimeType), null)
            Uri.fromFile(file)
        }
    }

    private fun showSavedDialog(message: String, uri: Uri?, mimeType: String) {
        val builder = AlertDialog.Builder(this)
            .setTitle("Successfully Saved!")
            .setMessage(message)
            .setPositiveButton("OK", null)

        if (uri != null && uri.scheme == "content") {
            builder.setNeutralButton("Open / View") { _, _ ->
                try {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(this, "File kholne ke liye koi app nahi mili", Toast.LENGTH_SHORT).show()
                }
            }
            builder.setNegativeButton("Share") { _, _ ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(shareIntent, "Share File"))
            }
        }
        builder.show()
    }
}
