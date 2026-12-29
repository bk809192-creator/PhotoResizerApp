package com.photoresizer.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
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
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    companion object {
        private const val MIN_FILE_KB = 11
        private const val MIN_FILE_BYTES = 11 * 1024L + 256L
        private const val MIN_ZOOM_PCT = 1
        private const val MAX_ZOOM_PCT = 500
    }

    private lateinit var photoStage: PhotoCropStageView
    private var layoutPhotoMetaBar: LinearLayout? = null
    private var tvPhotoOrigInfo: TextView? = null
    private var tvTargetSizeInfo: TextView? = null

    private lateinit var layoutPlaceholder: LinearLayout
    private lateinit var layoutZoomRotateBar: LinearLayout
    private lateinit var layoutCropResizePanel: LinearLayout
    private lateinit var layoutSaveRow: LinearLayout
    private lateinit var layoutCancelOkRow: LinearLayout
    private lateinit var scrollControls: ScrollView
    private lateinit var progressOverlay: FrameLayout

    private lateinit var tvTitle: TextView
    private lateinit var tvBtnGallery: TextView
    private lateinit var tvBtnCamera: TextView
    private lateinit var tvBtnBgStudio: TextView
    private lateinit var tvUploadHint: TextView
    private lateinit var tvZoomVal: TextView
    private lateinit var tvAngleVal: TextView
    private lateinit var tvDpiLabel: TextView
    private lateinit var tvTargetKbLabel: TextView
    private lateinit var tvProgressMsg: TextView
    private lateinit var seekRotate: SeekBar

    private lateinit var btnLangPick: MaterialButton
    private lateinit var btnPickGalleryEmpty: MaterialButton
    private lateinit var btnCaptureCameraEmpty: MaterialButton
    private lateinit var btnSaveJpg: TextView
    private lateinit var btnSavePdf: TextView
    private lateinit var btnResizeCancel: TextView
    private lateinit var btnResizeOk: TextView

    private lateinit var chipCropToggle: Chip
    private lateinit var chipPx: Chip
    private lateinit var chipCm: Chip
    private lateinit var chipMm: Chip
    private lateinit var chipInch: Chip

    private lateinit var etWidth: EditText
    private lateinit var etHeight: EditText
    private lateinit var etDpi: EditText
    private lateinit var etTargetKb: EditText

    private var adView: AdView? = null

    private var originalUprightBitmap: Bitmap? = null
    private var originalWidthPx = 0
    private var originalHeightPx = 0
    private var originalSizeKb = 0.0

    private var fgRemovedBitmap: Bitmap? = null
    private var bgPreviewImageView: ImageView? = null
    private var bgEditedBitmap: Bitmap? = null

    private var base90Angle = 0f
    private var fineSliderAngle = 0f
    private var isResizePanelOpen = false
    private var sizeUnit = "px"
    private var suppressDimWatch = false

    private var backupWidthText = ""
    private var backupHeightText = ""
    private var backupSizeUnit = "px"

    private var lang1Code = "en"
    private var lang2Code = "hi"

    private var cameraImageUri: Uri? = null
    private var cameraPhotoFile: File? = null
    private var pendingSaveFormat: String? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var zoomStepDir = 0
    private val zoomRepeatRunnable = object : Runnable {
        override fun run() {
            if (zoomStepDir != 0 && !isFinishing && !isDestroyed) {
                stepZoom(zoomStepDir)
                mainHandler.postDelayed(this, 35)
            }
        }
    }

    private val prefs by lazy { getSharedPreferences("resizer_prefs", MODE_PRIVATE) }

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) loadSelectedPhoto(uri, isCamera = false)
        }

    private val pickBgPhotoLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) applyCustomPhotoBackground(uri)
        }

    private val takePictureLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val uri = cameraImageUri
            if (success && uri != null) loadSelectedPhoto(uri, isCamera = true)
        }

    private val requestStoragePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val fmt = pendingSaveFormat
            pendingSaveFormat = null
            if (granted && fmt != null) {
                startResizeAndSave(fmt)
            } else if (!granted) {
                Toast.makeText(this, "Storage permission needed", Toast.LENGTH_SHORT).show()
            }
        }

    private fun installCrashCatcher() {
        val appCtx = applicationContext
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(
            Thread.UncaughtExceptionHandler { thread, throwable ->
                val topFrame = throwable.stackTrace.firstOrNull()?.toString() ?: "unknown"
                val shortErr = "${throwable.javaClass.simpleName}: ${throwable.message ?: ""} @ $topFrame"
                Handler(Looper.getMainLooper()).post {
                    try {
                        Toast.makeText(appCtx, shortErr, Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                    }
                }
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                }
                defaultHandler?.uncaughtException(thread, throwable)
            }
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        installCrashCatcher()

        val rootView = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(sysBars.left, sysBars.top, sysBars.right, maxOf(sysBars.bottom, ime.bottom))
            insets
        }

        lang1Code = prefs.getString("lang1", "en") ?: "en"
        lang2Code = prefs.getString("lang2", "hi") ?: "hi"

        bindViews()
        styleHeaderAndSubBar()
        setupBannerAd()
        setupListeners()
        setupKeyboardScrollHelper()
        updateUnitChipColors()
        applyDualLanguage()
    }

    private fun <T : View> findOptionalView(idName: String): T? {
        val resId = resources.getIdentifier(idName, "id", packageName)
        if (resId == 0) return null
        @Suppress("UNCHECKED_CAST")
        return findViewById<T>(resId)
    }

    private fun bindViews() {
        photoStage = findViewById(R.id.photoStage)
        layoutPhotoMetaBar = findOptionalView("layoutPhotoMetaBar")
        tvPhotoOrigInfo = findOptionalView("tvPhotoOrigInfo")
        tvTargetSizeInfo = findOptionalView("tvTargetSizeInfo")

        layoutPlaceholder = findViewById(R.id.layoutPlaceholder)
        layoutZoomRotateBar = findViewById(R.id.layoutZoomRotateBar)
        layoutCropResizePanel = findViewById(R.id.layoutCropResizePanel)
        layoutSaveRow = findViewById(R.id.layoutSaveRow)
        layoutCancelOkRow = findViewById(R.id.layoutCancelOkRow)
        scrollControls = findViewById(R.id.scrollControls)
        progressOverlay = findViewById(R.id.progressOverlay)

        tvTitle = findViewById(R.id.tvTitle)
        tvBtnGallery = findViewById(R.id.tvBtnGallery)
        tvBtnCamera = findViewById(R.id.tvBtnCamera)
        tvBtnBgStudio = findViewById(R.id.tvBtnBgStudio)
        tvUploadHint = findViewById(R.id.tvUploadHint)
        tvZoomVal = findViewById(R.id.tvZoomVal)
        tvAngleVal = findViewById(R.id.tvAngleVal)
        tvDpiLabel = findViewById(R.id.tvDpiLabel)
        tvTargetKbLabel = findViewById(R.id.tvTargetKbLabel)
        tvProgressMsg = findViewById(R.id.tvProgressMsg)
        seekRotate = findViewById(R.id.seekRotate)
        seekRotate.max = 180
        seekRotate.progress = 90

        btnLangPick = findViewById(R.id.btnLangPick)
        btnPickGalleryEmpty = findViewById(R.id.btnPickGalleryEmpty)
        btnCaptureCameraEmpty = findViewById(R.id.btnCaptureCameraEmpty)
        btnSaveJpg = findViewById(R.id.btnSaveJpg)
        btnSavePdf = findViewById(R.id.btnSavePdf)
        btnResizeCancel = findViewById(R.id.btnResizeCancel)
        btnResizeOk = findViewById(R.id.btnResizeOk)

        chipCropToggle = findViewById(R.id.chipCropToggle)
        chipPx = findViewById(R.id.chipPx)
        chipCm = findViewById(R.id.chipCm)
        chipMm = findViewById(R.id.chipMm)
        chipInch = findViewById(R.id.chipInch)

        etWidth = findViewById(R.id.etWidth)
        etHeight = findViewById(R.id.etHeight)
        etDpi = findViewById(R.id.etDpi)
        etTargetKb = findViewById(R.id.etTargetKb)
    }

    private fun styleHeaderAndSubBar() {
        findViewById<View>(R.id.headerBar).background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#1E3A8A"), Color.parseColor("#2563EB"))
        )
        findViewById<View>(R.id.actionSubBar).background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#DBEAFE"), Color.parseColor("#EFF6FF"))
        )
    }

    private fun setupBannerAd() {
        try {
            MobileAds.initialize(this) {}
            val adContainer = findViewById<FrameLayout>(R.id.adContainer)
            val view = AdView(this)
            view.setAdSize(AdSize.BANNER)
            view.adUnitId = "ca-app-pub-3940256099942544/6300978111"
            adContainer.addView(view)
            view.loadAd(AdRequest.Builder().build())
            adView = view
        } catch (_: Exception) {
        }
    }

    private fun currentTotalAngle(): Float {
        var total = base90Angle + fineSliderAngle
        if (total > 180f) total -= 360f
        if (total < -180f) total += 360f
        return total
    }

    private fun getActivePhotoAspectRatio(): Double {
        if (originalWidthPx <= 0 || originalHeightPx <= 0) return 1.0
        val total = abs(currentTotalAngle().roundToInt()) % 180
        return if (total in 45..135) {
            originalHeightPx.toDouble() / originalWidthPx.toDouble()
        } else {
            originalWidthPx.toDouble() / originalHeightPx.toDouble()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        findViewById<View>(R.id.btnGallery).setOnClickListener { openGallery() }
        btnPickGalleryEmpty.setOnClickListener { openGallery() }
        findViewById<View>(R.id.btnCamera).setOnClickListener { openCamera() }
        btnCaptureCameraEmpty.setOnClickListener { openCamera() }
        findViewById<View>(R.id.btnBgStudio).setOnClickListener { runBackgroundRemover() }

        btnLangPick.setOnClickListener { showChooseLanguageDialog() }

        photoStage.onZoomChanged = { pct ->
            tvZoomVal.text = "${pct}%"
        }
        photoStage.onCropBoxChanged = { pxW, pxH ->
            val typed = getTargetPixels()
            if (typed.first > 0 && typed.second > 0) {
                updateLiveInfoBadge(typed.first, typed.second)
            } else {
                updateLiveInfoBadge(pxW, pxH)
            }
        }

        setupHoldZoomButton(findViewById(R.id.btnZoomIn), +1)
        setupHoldZoomButton(findViewById(R.id.btnZoomOut), -1)

        tvZoomVal.setOnClickListener { showCustomZoomDialog() }
        tvAngleVal.setOnClickListener { showCustomAngleDialog() }

        seekRotate.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    fineSliderAngle = (progress - 90) * 0.5f
                    applyCombinedRotation()
                }
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        findViewById<View>(R.id.btnRotate90).setOnClickListener {
            if (!photoStage.hasPhoto()) {
                Toast.makeText(this, dualSlash(AppLangs.get(lang1Code).pickPhotoFirst, AppLangs.get(lang2Code).pickPhotoFirst), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            base90Angle = (base90Angle + 90f) % 360f
            applyCombinedRotation()
        }

        chipCropToggle.setOnClickListener {
            if (!photoStage.hasPhoto()) {
                Toast.makeText(this, dualSlash(AppLangs.get(lang1Code).pickPhotoFirst, AppLangs.get(lang2Code).pickPhotoFirst), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!isResizePanelOpen) {
                openResizeMode()
            } else {
                cancelResizeMode()
            }
        }

        btnResizeCancel.setOnClickListener { cancelResizeMode() }
        btnResizeOk.setOnClickListener { applyAndCloseResizeMode() }

        chipPx.setOnClickListener { switchSizeUnit("px") }
        chipCm.setOnClickListener { switchSizeUnit("cm") }
        chipMm.setOnClickListener { switchSizeUnit("mm") }
        chipInch.setOnClickListener { switchSizeUnit("inch") }

        val dimWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (suppressDimWatch || !photoStage.hasPhoto()) return
                val (pxW, pxH) = getTargetPixels()
                if (pxW > 0 && pxH > 0) {
                    photoStage.setTargetBoxRatio(pxW, pxH)
                    updateLiveInfoBadge(pxW, pxH)
                } else {
                    photoStage.clearTargetBoxRatio()
                    val (curW, curH) = photoStage.getCurrentCropPixelSize()
                    updateLiveInfoBadge(curW, curH)
                }
            }
        }
        etWidth.addTextChangedListener(dimWatcher)
        etHeight.addTextChangedListener(dimWatcher)

        etDpi.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!suppressDimWatch && photoStage.hasPhoto() && sizeUnit != "px") {
                    val (pxW, pxH) = getTargetPixels()
                    if (pxW > 0 && pxH > 0) {
                        photoStage.setTargetBoxRatio(pxW, pxH)
                        updateLiveInfoBadge(pxW, pxH)
                    }
                }
            }
        })

        btnSaveJpg.setOnClickListener { checkAndSave("JPG") }
        btnSavePdf.setOnClickListener { checkAndSave("PDF") }
    }

    private fun openResizeMode() {
        backupWidthText = etWidth.text.toString()
        backupHeightText = etHeight.text.toString()
        backupSizeUnit = sizeUnit

        isResizePanelOpen = true
        layoutZoomRotateBar.visibility = View.VISIBLE
        layoutPhotoMetaBar?.visibility = View.VISIBLE
        layoutCropResizePanel.visibility = View.VISIBLE
        layoutSaveRow.visibility = View.GONE
        layoutCancelOkRow.visibility = View.VISIBLE
        photoStage.setShowResizeBox(true)
        updateUnitChipColors()
    }

    private fun cancelResizeMode() {
        isResizePanelOpen = false
        sizeUnit = backupSizeUnit
        suppressDimWatch = true
        etWidth.setText(backupWidthText)
        etHeight.setText(backupHeightText)
        suppressDimWatch = false

        base90Angle = 0f
        fineSliderAngle = 0f
        seekRotate.progress = 90
        tvAngleVal.text = "0°"
        tvZoomVal.text = "100%"

        originalUprightBitmap?.let {
            photoStage.setPhoto(it, resetTransform = true)
            updateLiveInfoBadge(it.width, it.height)
        }

        layoutZoomRotateBar.visibility = View.GONE
        layoutCropResizePanel.visibility = View.GONE
        layoutCancelOkRow.visibility = View.GONE
        layoutSaveRow.visibility = View.VISIBLE
        photoStage.setShowResizeBox(false)
        updateUnitChipColors()
        applyDualLanguage()
    }

    private fun applyAndCloseResizeMode() {
        val (reqW, reqH) = getTargetPixels()
        val hasExactSize = (reqW > 0 && reqH > 0)
        val resultBmp = photoStage.exportCroppedBitmap(
            exactOutW = if (hasExactSize) reqW else 0,
            exactOutH = if (hasExactSize) reqH else 0
        )

        if (resultBmp != null) {
            originalUprightBitmap = resultBmp
            originalWidthPx = resultBmp.width
            originalHeightPx = resultBmp.height
            base90Angle = 0f
            fineSliderAngle = 0f
            seekRotate.progress = 90
            tvAngleVal.text = "0°"
            tvZoomVal.text = "100%"
            photoStage.setPhoto(resultBmp, resetTransform = true)
            originalSizeKb = estimateJpgKb(resultBmp, hasExactSize)
            updateLiveInfoBadge(resultBmp.width, resultBmp.height)
        }

        isResizePanelOpen = false
        layoutZoomRotateBar.visibility = View.GONE
        layoutCropResizePanel.visibility = View.GONE
        layoutCancelOkRow.visibility = View.GONE
        layoutSaveRow.visibility = View.VISIBLE
        photoStage.setShowResizeBox(false)
        updateUnitChipColors()
    }

    private fun estimateJpgKb(bmp: Bitmap, hasExactSize: Boolean): Double {
        val opaque = ensureOpaqueWhite(bmp)
        val targetKb = etTargetKb.text.toString().trim().toIntOrNull()
        val bytes = if (targetKb != null) {
            val maxBytes = maxOf(targetKb * 1024L, MIN_FILE_BYTES)
            compressToJpgBytes(opaque, maxBytes, allowDownscale = !hasExactSize)
        } else {
            val baos = ByteArrayOutputStream()
            opaque.compress(Bitmap.CompressFormat.JPEG, 95, baos)
            baos.toByteArray()
        }
        return ensureMinJpgBytes(bytes, MIN_FILE_BYTES).size / 1024.0
    }

    private fun applyCombinedRotation() {
        val total = currentTotalAngle()
        tvAngleVal.text = if (total % 1f == 0f) "${total.toInt()}°" else String.format(Locale.US, "%.1f°", total)
        if (photoStage.hasPhoto()) {
            photoStage.setRotationAngle(total)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldZoomButton(btn: View, stepDir: Int) {
        btn.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (photoStage.hasPhoto()) {
                        stepZoom(stepDir)
                        zoomStepDir = stepDir
                        mainHandler.removeCallbacks(zoomRepeatRunnable)
                        mainHandler.postDelayed(zoomRepeatRunnable, 200)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    zoomStepDir = 0
                    mainHandler.removeCallbacks(zoomRepeatRunnable)
                    v.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun stepZoom(stepDir: Int) {
        val next = (photoStage.getZoomPercent() + stepDir).coerceIn(MIN_ZOOM_PCT, MAX_ZOOM_PCT)
        photoStage.setZoomPercent(next)
        tvZoomVal.text = "${next}%"
    }

    private fun showCustomZoomDialog() {
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(photoStage.getZoomPercent().toString())
            hint = "1 - 500 (%)"
        }
        AlertDialog.Builder(this)
            .setTitle(toBoldSerif("Zoom % (1 - 500)"))
            .setView(input)
            .setPositiveButton(dualSlash(s1.apply, s2.apply)) { _, _ ->
                val v = (input.text.toString().toIntOrNull() ?: 100).coerceIn(MIN_ZOOM_PCT, MAX_ZOOM_PCT)
                photoStage.setZoomPercent(v)
                tvZoomVal.text = "${v}%"
            }
            .setNeutralButton(toBoldSerif("100%")) { _, _ ->
                photoStage.setZoomPercent(100)
                tvZoomVal.text = "100%"
            }
            .setNegativeButton(dualSlash(s1.cancel, s2.cancel), null)
            .show()
    }

    private fun showCustomAngleDialog() {
        if (!photoStage.hasPhoto()) return
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)
        val current = currentTotalAngle()
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (current % 1f == 0f) current.toInt().toString() else String.format(Locale.US, "%.1f", current))
            hint = "-180 to +180 (°)"
        }
        AlertDialog.Builder(this)
            .setTitle(toBoldSerif("Rotate Angle (°)"))
            .setView(input)
            .setPositiveButton(dualSlash(s1.apply, s2.apply)) { _, _ ->
                val deg = (input.text.toString().toFloatOrNull() ?: 0f).coerceIn(-180f, 180f)
                base90Angle = 0f
                fineSliderAngle = deg
                seekRotate.progress = (deg.coerceIn(-45f, 45f) * 2f + 90f).roundToInt().coerceIn(0, 180)
                applyCombinedRotation()
            }
            .setNeutralButton("0° Reset") { _, _ ->
                base90Angle = 0f
                fineSliderAngle = 0f
                seekRotate.progress = 90
                applyCombinedRotation()
            }
            .setNegativeButton(dualSlash(s1.cancel, s2.cancel), null)
            .show()
    }

    private fun updateLiveInfoBadge(boxW: Int, boxH: Int) {
        val bar = layoutPhotoMetaBar ?: return
        if (!photoStage.hasPhoto()) {
            bar.visibility = View.GONE
            return
        }
        bar.visibility = View.VISIBLE
        val origKbStr = String.format(Locale.US, "%.0f", originalSizeKb)
        val dpi = (etDpi.text.toString().trim().toIntOrNull() ?: 300).coerceIn(72, 1200).toDouble()
        val unitText = when (sizeUnit) {
            "cm" -> String.format(Locale.US, "%.2f×%.2f cm", (boxW / dpi) * 2.54, (boxH / dpi) * 2.54)
            "mm" -> String.format(Locale.US, "%.1f×%.1f mm", (boxW / dpi) * 25.4, (boxH / dpi) * 25.4)
            "inch" -> String.format(Locale.US, "%.2f×%.2f in", boxW / dpi, boxH / dpi)
            else -> "${boxW}×${boxH} px"
        }
        tvPhotoOrigInfo?.text = "Photo: ${originalWidthPx}×${originalHeightPx} px (${origKbStr} KB)"
        tvTargetSizeInfo?.text = "Size: $unitText"
    }

    private fun switchSizeUnit(newUnit: String) {
        val rawW = etWidth.text.toString().trim().toDoubleOrNull() ?: 0.0
        val rawH = etHeight.text.toString
    private fun switchSizeUnit(newUnit: String) {
        val rawW = etWidth.text.toString().trim().toDoubleOrNull() ?: 0.0
        val rawH = etHeight.text.toString().trim().toDoubleOrNull() ?: 0.0
        val oldUnit = sizeUnit

        sizeUnit = newUnit
        updateUnitChipColors()
        applyDualLanguage()

        val dpi = (etDpi.text.toString().trim().toIntOrNull() ?: 300).coerceIn(72, 1200).toDouble()
        suppressDimWatch = true
        if (rawW > 0.0) {
            val pxW = toPixels(rawW, oldUnit, dpi)
            etWidth.setText(fromPixels(pxW, newUnit, dpi))
        }
        if (rawH > 0.0) {
            val pxH = toPixels(rawH, oldUnit, dpi)
            etHeight.setText(fromPixels(pxH, newUnit, dpi))
        }
        suppressDimWatch = false

        if (photoStage.hasPhoto()) {
            val typed = getTargetPixels()
            val (w, h) = if (typed.first > 0 && typed.second > 0) typed else photoStage.getCurrentCropPixelSize()
            updateLiveInfoBadge(w, h)
        }
    }

    private fun toPixels(value: Double, unit: String, dpi: Double): Double = when (unit) {
        "cm" -> (value / 2.54) * dpi
        "mm" -> (value / 25.4) * dpi
        "inch" -> value * dpi
        else -> value
    }

    private fun fromPixels(px: Double, unit: String, dpi: Double): String = when (unit) {
        "cm" -> String.format(Locale.US, "%.2f", (px / dpi) * 2.54)
        "mm" -> String.format(Locale.US, "%.1f", (px / dpi) * 25.4)
        "inch" -> String.format(Locale.US, "%.2f", px / dpi)
        else -> px.roundToInt().coerceAtLeast(1).toString()
    }

    private fun updateUnitChipColors() {
        chipCropToggle.chipBackgroundColor = ColorStateList.valueOf(
            Color.parseColor(if (isResizePanelOpen) "#0D9488" else "#F1F5F9")
        )
        chipCropToggle.setTextColor(if (isResizePanelOpen) Color.WHITE else Color.parseColor("#0F172A"))

        val activeBg = ColorStateList.valueOf(Color.parseColor("#2563EB"))
        val inactiveBg = ColorStateList.valueOf(Color.parseColor("#F1F5F9"))
        val pairs = listOf(chipPx to "px", chipCm to "cm", chipMm to "mm", chipInch to "inch")
        for ((chip, u) in pairs) {
            val active = (sizeUnit == u)
            chip.chipBackgroundColor = if (active) activeBg else inactiveBg
            chip.setTextColor(if (active) Color.WHITE else Color.parseColor("#0F172A"))
        }
    }

    private fun getTargetPixels(): Pair<Int, Int> {
        val wVal = etWidth.text.toString().trim().toDoubleOrNull() ?: 0.0
        val hVal = etHeight.text.toString().trim().toDoubleOrNull() ?: 0.0
        if (wVal <= 0.0 && hVal <= 0.0) return Pair(0, 0)

        val dpi = (etDpi.text.toString().trim().toIntOrNull() ?: 300).coerceIn(72, 1200).toDouble()
        val ratio = getActivePhotoAspectRatio()

        val pxW = if (wVal > 0.0) toPixels(wVal, sizeUnit, dpi).roundToInt().coerceAtLeast(1) else 0
        val pxH = if (hVal > 0.0) toPixels(hVal, sizeUnit, dpi).roundToInt().coerceAtLeast(1) else 0

        return when {
            pxW > 0 && pxH > 0 -> Pair(pxW, pxH)
            pxW > 0 -> Pair(pxW, (pxW / ratio).roundToInt().coerceAtLeast(1))
            else -> Pair((pxH * ratio).roundToInt().coerceAtLeast(1), pxH)
        }
    }

    private fun setupKeyboardScrollHelper() {
        val inputs = listOf(etWidth, etHeight, etDpi, etTargetKb)
        for (et in inputs) {
            et.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    scrollControls.postDelayed({
                        if (!isFinishing && !isDestroyed) {
                            scrollControls.smoothScrollTo(0, v.bottom)
                        }
                    }, 180)
                }
            }
        }
    }

    private fun toBoldSerif(input: String): String {
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            when (ch) {
                in 'A'..'Z' -> sb.append(Character.toChars(0x1D400 + (ch - 'A')))
                in 'a'..'z' -> sb.append(Character.toChars(0x1D41A + (ch - 'a')))
                in '0'..'9' -> sb.append(Character.toChars(0x1D7CE + (ch - '0')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun stylePart(code: String, text: String): String =
        if (code == "en") toBoldSerif(text) else text

    private fun dualLine(t1: String, t2: String): String {
        val s1 = stylePart(lang1Code, t1)
        val s2 = stylePart(lang2Code, t2)
        return if (lang1Code == lang2Code || s1 == s2) s1 else "$s1\n$s2"
    }

    private fun dualSlash(t1: String, t2: String): String {
        val s1 = stylePart(lang1Code, t1)
        val s2 = stylePart(lang2Code, t2)
        return if (lang1Code == lang2Code || s1 == s2) s1 else "$s1 / $s2"
    }

    private fun resizeLabel(code: String): String = when (code) {
        "hi" -> "रिसाइज़"
        "mr" -> "रीसाईझ"
        "bn" -> "রিসাইজ"
        "gu" -> "રિસાઈઝ"
        "pa" -> "ਰੀਸਾਈਜ਼"
        "ta" -> "ரீசைஸ்"
        "te" -> "రీసైజ్"
        "kn" -> "ರೀಸೈಜ್"
        "ml" -> "റീസൈസ്"
        "or" -> "ରିସାଇଜ୍"
        "ur" -> "ری سائز"
        "ne" -> "रिसाइज"
        "es" -> "Redimensionar"
        "fr" -> "Redimensionner"
        "de" -> "Größe ändern"
        "ar" -> "تغيير الحجم"
        else -> "Resize"
    }

    private fun okLabel(code: String): String = when (code) {
        "hi" -> "ठीक है"
        "mr" -> "ठीक आहे"
        "bn" -> "ঠিক আছে"
        "gu" -> "બરાબર"
        "pa" -> "ਠੀਕ ਹੈ"
        "es" -> "Aceptar"
        "fr" -> "Valider"
        else -> "OK"
    }

    private fun applyDualLanguage() {
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)

        btnLangPick.text = "🌐 ${toBoldSerif("Language")} ▾\n${toBoldSerif(lang1Code.uppercase())} + ${toBoldSerif(lang2Code.uppercase())}"

        tvTitle.text = dualSlash(s1.appTitle, s2.appTitle)
        tvBtnGallery.text = dualLine(s1.gallery, s2.gallery)
        tvBtnCamera.text = dualLine(s1.camera, s2.camera)
        tvBtnBgStudio.text = dualLine(s1.bgRemove, s2.bgRemove)

        tvUploadHint.text = dualLine(s1.photoUpload, s2.photoUpload)
        btnPickGalleryEmpty.text = dualLine(s1.gallery, s2.gallery)
        btnCaptureCameraEmpty.text = dualLine(s1.camera, s2.camera)

        chipCropToggle.text = "📐 " + dualSlash(resizeLabel(lang1Code), resizeLabel(lang2Code))
        etWidth.hint = dualSlash(s1.width, s2.width) + " ($sizeUnit)"
        etHeight.hint = dualSlash(s1.height, s2.height) + " ($sizeUnit)"

        tvDpiLabel.text = dualLine(s1.dpi, s2.dpi)
        tvTargetKbLabel.text = dualLine(s1.kb, s2.kb)

        btnSaveJpg.text = dualLine(s1.saveJpg, s2.saveJpg)
        btnSavePdf.text = dualLine(s1.savePdf, s2.savePdf)
        btnResizeCancel.text = "✕ " + dualLine(s1.cancel, s2.cancel)
        btnResizeOk.text = "✓ " + dualLine(okLabel(lang1Code), okLabel(lang2Code))
    }

    private fun showChooseLanguageDialog() {
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)
        val dp = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (6 * dp).toInt())
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        var editingLeft = true
        val btnLeft = MaterialButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (6 * dp).toInt()
            }
            maxLines = 2
            textSize = 11.5f
        }
        val btnRight = MaterialButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (6 * dp).toInt()
            }
            maxLines = 2
            textSize = 11.5f
        }
        topRow.addView(btnLeft)
        topRow.addView(btnRight)
        container.addView(topRow)

        val searchInput = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (42 * dp).toInt()).apply {
                topMargin = (8 * dp).toInt()
            }
            background = ContextCompat.getDrawable(this@MainActivity, android.R.drawable.edit_text)
            hint = "🔍 Search language / भाषा खोजें..."
            textSize = 13.5f
            setSingleLine(true)
            setPadding((10 * dp).toInt(), 0, (10 * dp).toInt(), 0)
        }
        container.addView(searchInput)

        val displayedLangs = AppLangs.all.toMutableList()
        val listAdapter = ArrayAdapter(
            this@MainActivity,
            android.R.layout.simple_list_item_single_choice,
            displayedLangs.map { it.name }.toMutableList()
        )
        val listView = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (260 * dp).toInt()).apply {
                topMargin = (6 * dp).toInt()
            }
            choiceMode = ListView.CHOICE_MODE_SINGLE
            adapter = listAdapter
        }
        container.addView(listView)

        fun refreshTabs() {
            val n1 = AppLangs.all.firstOrNull { it.code == lang1Code }?.name ?: "English"
            val n2 = AppLangs.all.firstOrNull { it.code == lang2Code }?.name ?: "हिन्दी (Hindi)"
            btnLeft.text = n1
            btnRight.text = n2

            val activeTint = ColorStateList.valueOf(Color.parseColor("#1E40AF"))
            val inactiveTint = ColorStateList.valueOf(Color.parseColor("#E2E8F0"))
            btnLeft.backgroundTintList = if (editingLeft) activeTint else inactiveTint
            btnLeft.setTextColor(if (editingLeft) Color.WHITE else Color.parseColor("#0F172A"))
            btnRight.backgroundTintList = if (!editingLeft) activeTint else inactiveTint
            btnRight.setTextColor(if (!editingLeft) Color.WHITE else Color.parseColor("#0F172A"))

            val selCode = if (editingLeft) lang1Code else lang2Code
            val idx = displayedLangs.indexOfFirst { it.code == selCode }
            listView.clearChoices()
            if (idx >= 0) {
                listView.setItemChecked(idx, true)
                listView.smoothScrollToPosition(idx)
            }
            listAdapter.notifyDataSetChanged()
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().trim().lowercase(Locale.ROOT)
                val filtered = if (q.isEmpty()) {
                    AppLangs.all
                } else {
                    AppLangs.all.filter {
                        it.name.lowercase(Locale.ROOT).contains(q) ||
                            it.code.lowercase(Locale.ROOT).contains(q)
                    }
                }
                displayedLangs.clear()
                displayedLangs.addAll(filtered)
                listAdapter.clear()
                listAdapter.addAll(filtered.map { it.name })
                refreshTabs()
            }
        })

        btnLeft.setOnClickListener {
            editingLeft = true
            refreshTabs()
        }
        btnRight.setOnClickListener {
            editingLeft = false
            refreshTabs()
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(dualSlash(s1.chooseLang, s2.chooseLang))
            .setView(container)
            .setPositiveButton("OK", null)
            .create()

        listView.setOnItemClickListener { _, _, position, _ ->
            if (position !in displayedLangs.indices) return@setOnItemClickListener
            val chosen = displayedLangs[position].code
            if (editingLeft) {
                lang1Code = chosen
                prefs.edit().putString("lang1", chosen).apply()
            } else {
                lang2Code = chosen
                prefs.edit().putString("lang2", chosen).apply()
            }
            refreshTabs()
            applyDualLanguage()
            dialog.setTitle(dualSlash(AppLangs.get(lang1Code).chooseLang, AppLangs.get(lang2Code).chooseLang))
        }

        refreshTabs()
        dialog.show()
    }

    private fun openGallery() {
        pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun openCamera() {
        try {
            val photoFile = File(cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            cameraPhotoFile = photoFile
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
            cameraImageUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(this, "Camera error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getFileSizeKb(uri: Uri, isCamera: Boolean): Double {
        if (isCamera) {
            val len = cameraPhotoFile?.length() ?: 0L
            if (len > 0) return len / 1024.0
        }
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) {
                        val sz = cursor.getLong(idx)
                        if (sz > 0) return sz / 1024.0
                    }
                }
            }
            contentResolver.openInputStream(uri)?.use { it.available() / 1024.0 } ?: 0.0
        } catch (_: Exception) {
            0.0
        }
    }

    private fun loadSelectedPhoto(uri: Uri, isCamera: Boolean) {
        tvProgressMsg.text = dualLine(AppLangs.get(lang1Code).processing, AppLangs.get(lang2Code).processing)
        progressOverlay.visibility = View.VISIBLE
        Thread {
            val kbSize = getFileSizeKb(uri, isCamera)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val realW = bounds.outWidth
            val realH = bounds.outHeight
            val bmp = decodeScaledBitmapFromUri(uri, 4096)

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                progressOverlay.visibility = View.GONE
                if (bmp == null) {
                    Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                originalUprightBitmap = bmp
                originalWidthPx = if (realW > 0) realW else bmp.width
                originalHeightPx = if (realH > 0) realH else bmp.height
                originalSizeKb = if (kbSize > 0) kbSize else (bmp.byteCount / 1024.0)

                base90Angle = 0f
                fineSliderAngle = 0f
                isResizePanelOpen = false
                layoutZoomRotateBar.visibility = View.GONE
                layoutCropResizePanel.visibility = View.GONE
                layoutCancelOkRow.visibility = View.GONE
                layoutSaveRow.visibility = View.VISIBLE
                seekRotate.progress = 90
                tvAngleVal.text = "0°"
                tvZoomVal.text = "100%"

                layoutPlaceholder.visibility = View.GONE
                photoStage.visibility = View.VISIBLE
                photoStage.setPhoto(bmp, resetTransform = true)

                updateUnitChipColors()
                val typed = getTargetPixels()
                if (typed.first > 0 && typed.second > 0) {
                    photoStage.setTargetBoxRatio(typed.first, typed.second)
                    updateLiveInfoBadge(typed.first, typed.second)
                } else {
                    updateLiveInfoBadge(bmp.width, bmp.height)
                }
            }
        }.start()
    }

    private fun runBackgroundRemover() {
        val src = originalUprightBitmap
        if (src == null) {
            Toast.makeText(this, dualSlash(AppLangs.get(lang1Code).pickPhotoFirst, AppLangs.get(lang2Code).pickPhotoFirst), Toast.LENGTH_SHORT).show()
            return
        }
        tvProgressMsg.text = dualLine(AppLangs.get(lang1Code).removingBg, AppLangs.get(lang2Code).removingBg)
        progressOverlay.visibility = View.VISIBLE

        val angleToApply = currentTotalAngle()
        val inputBmp = scaleDownIfNeeded(src, 1600)
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        val inputImage = InputImage.fromBitmap(inputBmp, 0)

        segmenter.process(inputImage)
            .addOnSuccessListener { result ->
                Thread {
                    val rawFg = buildRefinedForeground(inputBmp, result.foregroundConfidenceMask)
                        ?: result.foregroundBitmap
                    val displayFg = if (rawFg != null && abs(angleToApply) > 0.1f) {
                        val m = Matrix().apply { postRotate(angleToApply) }
                        Bitmap.createBitmap(rawFg, 0, 0, rawFg.width, rawFg.height, m, true)
                    } else {
                        rawFg
                    }
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        progressOverlay.visibility = View.GONE
                        if (displayFg == null) {
                            Toast.makeText(this, "Subject not found", Toast.LENGTH_SHORT).show()
                            return@runOnUiThread
                        }
                        fgRemovedBitmap = displayFg
                        bgEditedBitmap = displayFg
                        showVisualColorBgDialog(displayFg)
                    }
                }.start()
            }
            .addOnFailureListener { e ->
                if (!isFinishing && !isDestroyed) {
                    progressOverlay.visibility = View.GONE
                    Toast.makeText(this, "Background Remove error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun buildRefinedForeground(src: Bitmap, mask: java.nio.FloatBuffer?): Bitmap? {
        if (mask == null) return null
        return try {
            val w = src.width
            val h = src.height
            val total = w * h
            val pixels = IntArray(total)
            src.getPixels(pixels, 0, w, 0, 0, w, h)
            mask.rewind()
            for (i in 0 until total) {
                val conf = mask.get()
                val alpha = when {
                    conf >= 0.45f -> 255
                    conf <= 0.16f -> 0
                    else -> (((conf - 0.16f) / 0.29f) * 255f).toInt().coerceIn(0, 255)
                }
                pixels[i] = (alpha shl 24) or (pixels[i] and 0x00FFFFFF)
            }
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(pixels, 0, w, 0, 0, w, h)
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun createCheckerboardBitmap(): Bitmap {
        val tile = 24
        val bmp = Bitmap.createBitmap(tile * 2, tile * 2, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val light = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val dark = Paint().apply { color = Color.parseColor("#CBD5E1") }
        c.drawRect(0f, 0f, tile.toFloat(), tile.toFloat(), light)
        c.drawRect(tile.toFloat(), 0f, (tile * 2).toFloat(), tile.toFloat(), dark)
        c.drawRect(0f, tile.toFloat(), tile.toFloat(), (tile * 2).toFloat(), dark)
        c.drawRect(tile.toFloat(), tile.toFloat(), (tile * 2).toFloat(), (tile * 2).toFloat(), light)
        return bmp
    }

    private fun showVisualColorBgDialog(fg: Bitmap) {
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)
        val dp = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((12 * dp).toInt(), (10 * dp).toInt(), (12 * dp).toInt(), (6 * dp).toInt())
        }

        val previewFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (210 * dp).toInt())
        }
        val checkerView = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            background = object : android.graphics.drawable.Drawable() {
                val p = Paint().apply {
                    shader = BitmapShader(createCheckerboardBitmap(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                }
                override fun draw(canvas: Canvas) { canvas.drawRect(bounds, p) }
                override fun setAlpha(alpha: Int) {}
                override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
                @Deprecated("Deprecated")
                override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
            }
        }
        val preview = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(fg)
        }
        bgPreviewImageView = preview
        previewFrame.addView(checkerView)
        previewFrame.addView(preview)
        root.addView(previewFrame)

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, (10 * dp).toInt(), 0, (5 * dp).toInt())
        }
        val solids = listOf(
            null,
            Color.WHITE,
            Color.parseColor("#1D4ED8"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#DC2626"),
            Color.parseColor("#111827")
        )
        for (colorVal in solids) {
            val box = makeColorBox(dp, colorVal, null, null, isTransparent = (colorVal == null))
            box.setOnClickListener {
                val bmp = if (colorVal == null) fg else compositeSolid(fg, colorVal)
                bgEditedBitmap = bmp
                preview.setImageBitmap(bmp)
            }
            row1.addView(box)
        }
        root.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, (3 * dp).toInt(), 0, (10 * dp).toInt())
        }
        val extraSolids = listOf(
            Color.parseColor("#10B981"),
            Color.parseColor("#FACC15"),
            Color.parseColor("#E2E8F0")
        )
        for (cVal in extraSolids) {
            val box = makeColorBox(dp, cVal, null, null, false)
            box.setOnClickListener {
                val bmp = compositeSolid(fg, cVal)
                bgEditedBitmap = bmp
                preview.setImageBitmap(bmp)
            }
            row2.addView(box)
        }
        val gradients = listOf(
            Pair(Color.parseColor("#FF7E5F"), Color.parseColor("#FEB47B")),
            Pair(Color.parseColor("#2193B0"), Color.parseColor("#6DD5ED")),
            Pair(Color.parseColor("#6A11CB"), Color.parseColor("#2575FC"))
        )
        for (grad in gradients) {
            val box = makeColorBox(dp, null, grad.first, grad.second, false)
            box.setOnClickListener {
                val bmp = compositeGradient(fg, grad.first, grad.second)
                bgEditedBitmap = bmp
                preview.setImageBitmap(bmp)
            }
            row2.addView(box)
        }
        root.addView(row2)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val customColorBtn = MaterialButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (4 * dp).toInt()
            }
            text = "🎨 " + toBoldSerif("Custom Color")
            textSize = 11.5f
            maxLines = 2
            setBackgroundColor(Color.parseColor("#7C3AED"))
            setOnClickListener { showCustomColorPickerDialog(fg, preview) }
        }
        val galleryBtn = MaterialButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (4 * dp).toInt()
            }
            text = dualSlash(s1.galleryBg, s2.galleryBg)
            textSize = 11.5f
            maxLines = 2
            setOnClickListener {
                pickBgPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        btnRow.addView(customColorBtn)
        btnRow.addView(galleryBtn)
        root.addView(btnRow)

        AlertDialog.Builder(this)
            .setTitle(dualSlash(s1.bgRemove, s2.bgRemove))
            .setView(root)
            .setPositiveButton(dualSlash(s1.apply, s2.apply)) { _, _ ->
                bgEditedBitmap?.let {
                    originalUprightBitmap = it
                    originalWidthPx = it.width
                    originalHeightPx = it.height
                    base90Angle = 0f
                    fineSliderAngle = 0f
                    seekRotate.progress = 90
                    tvAngleVal.text = "0°"
                    photoStage.setRotationAngle(0f)
                    photoStage.setPhoto(it, resetTransform = false)
                }
            }
            .setNegativeButton(dualSlash(s1.cancel, s2.cancel), null)
            .show()
    }

    private fun showCustomColorPickerDialog(fg: Bitmap, mainPreview: ImageView) {
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)
        val dp = resources.displayMetrics.density
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * dp).toInt(), (14 * dp).toInt(), (18 * dp).toInt(), (6 * dp).toInt())
        }

        val swatch = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (48 * dp).toInt())
            gravity = Gravity.CENTER
            textSize = 13f
        }
        layout.addView(swatch)

        var hue = 210f
        var sat = 0.8f
        var bri = 0.9f

        fun updateSwatch(): Int {
            val c = Color.HSVToColor(floatArrayOf(hue, sat, bri))
            swatch.background = GradientDrawable().apply {
                setColor(c)
                cornerRadius = 10 * dp
                setStroke((2 * dp).toInt(), Color.parseColor("#94A3B8"))
            }
            swatch.text = String.format("#%06X", 0xFFFFFF and c)
            swatch.setTextColor(if (bri > 0.55f && sat < 0.6f) Color.BLACK else Color.WHITE)
            return c
        }

        val lblHue = TextView(this).apply {
            text = "Color (Hue)"
            setPadding(0, (10 * dp).toInt(), 0, (2 * dp).toInt())
        }
        val seekHue = SeekBar(this).apply {
            max = 360
            progress = hue.toInt()
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
                    Color.BLUE, Color.MAGENTA, Color.RED
                )
            ).apply { cornerRadius = 8 * dp }
        }
        val lblSat = TextView(this).apply {
            text = "Shade (Light ↔ Deep)"
            setPadding(0, (10 * dp).toInt(), 0, (2 * dp).toInt())
        }
        val seekSat = SeekBar(this).apply {
            max = 100
            progress = (sat * 100).toInt()
        }
        val lblBri = TextView(this).apply {
            text = "Brightness (Dark ↔ Bright)"
            setPadding(0, (10 * dp).toInt(), 0, (2 * dp).toInt())
        }
        val seekBri = SeekBar(this).apply {
            max = 100
            progress = (bri * 100).toInt()
        }

        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                hue = seekHue.progress.toFloat()
                sat = seekSat.progress / 100f
                bri = seekBri.progress / 100f
                updateSwatch()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
        seekHue.setOnSeekBarChangeListener(listener)
        seekSat.setOnSeekBarChangeListener(listener)
        seekBri.setOnSeekBarChangeListener(listener)

        layout.addView(lblHue)
        layout.addView(seekHue)
        layout.addView(lblSat)
        layout.addView(seekSat)
        layout.addView(lblBri)
        layout.addView(seekBri)
        updateSwatch()

        AlertDialog.Builder(this)
            .setTitle("🎨 " + toBoldSerif("Custom Color"))
            .setView(layout)
            .setPositiveButton(dualSlash(s1.apply, s2.apply)) { _, _ ->
                val picked = updateSwatch()
                val bmp = compositeSolid(fg, picked)
                bgEditedBitmap = bmp
                mainPreview.setImageBitmap(bmp)
            }
            .setNegativeButton(dualSlash(s1.cancel, s2.cancel), null)
            .show()
    }

    private fun makeColorBox(
        dp: Float,
        solidColor: Int?,
        gradStart: Int?,
        gradEnd: Int?,
        isTransparent: Boolean
    ): View {
        val height = (36 * dp).toInt()
        val margin = (3 * dp).toInt()
        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 8 * dp
            setStroke((1.5f * dp).toInt(), Color.parseColor("#94A3B8"))
            when {
                isTransparent -> setColor(Color.TRANSPARENT)
                solidColor != null -> setColor(solidColor)
                gradStart != null && gradEnd != null -> {
                    colors = intArrayOf(gradStart, gradEnd)
                    orientation = GradientDrawable.Orientation.TL_BR
                }
            }
        }
        return TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, height, 1f).apply {
                setMargins(margin, 0, margin, 0)
            }
            background = drawable
            gravity = Gravity.CENTER
            if (isTransparent) {
                text = "✕"
                textSize = 15f
                setTextColor(Color.parseColor("#64748B"))
            }
        }
    }

    private fun applyCustomPhotoBackground(uri: Uri) {
        val fg = fgRemovedBitmap ?: return
        Thread {
            val bgBmp = decodeScaledBitmapFromUri(uri, 1600)
            if (bgBmp != null) {
                val out = Bitmap.createBitmap(fg.width, fg.height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val srcRect = Rect(0, 0, bgBmp.width, bgBmp.height)
                val dstRect = Rect(0, 0, fg.width, fg.height)
                canvas.drawBitmap(bgBmp, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
                canvas.drawBitmap(fg, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    bgEditedBitmap = out
                    bgPreviewImageView?.setImageBitmap(out)
                }
            }
        }.start()
    }

    private fun compositeSolid(fg: Bitmap, color: Int): Bitmap {
        val out = Bitmap.createBitmap(fg.width, fg.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(color)
        canvas.drawBitmap(fg, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun compositeGradient(fg: Bitmap, startColor: Int, endColor: Int): Bitmap {
        val out = Bitmap.createBitmap(fg.width, fg.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, fg.width.toFloat(), fg.height.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, fg.width.toFloat(), fg.height.toFloat(), paint)
        canvas.drawBitmap(fg, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun checkAndSave(format: String) {
        if (!photoStage.hasPhoto()) {
            Toast.makeText(this, dualSlash(AppLangs.get(lang1Code).pickPhotoFirst, AppLangs.get(lang2Code).pickPhotoFirst), Toast.LENGTH_SHORT).show()
            return
        }
        val kbStr = etTargetKb.text.toString().trim()
        if (kbStr.isNotEmpty()) {
            val enteredKb = kbStr.toIntOrNull() ?: 0
            if (enteredKb < MIN_FILE_KB) {
                etTargetKb.setText(MIN_FILE_KB.toString())
                Toast.makeText(this, "Minimum $MIN_FILE_KB KB", Toast.LENGTH_SHORT).show()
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
        val (reqW, reqH) = getTargetPixels()
        val hasExactSize = (reqW > 0 && reqH > 0)
        val sizedBitmap = photoStage.exportCroppedBitmap(
            exactOutW = if (hasExactSize) reqW else 0,
            exactOutH = if (hasExactSize) reqH else 0
        )
        if (sizedBitmap == null) {
            Toast.makeText(this, "Please wait", Toast.LENGTH_SHORT).show()
            return
        }

        val kbStr = etTargetKb.text.toString().trim()
        val hasTargetKb = kbStr.isNotEmpty()
        val targetKb = if (hasTargetKb) (kbStr.toIntOrNull() ?: 50).coerceAtLeast(MIN_FILE_KB) else 0
        val targetBytes = if (hasTargetKb) maxOf(targetKb * 1024L, MIN_FILE_BYTES) else Long.MAX_VALUE
        val dpi = (etDpi.text.toString().trim().toIntOrNull() ?: 300).coerceIn(72, 1200)

        tvProgressMsg.text = dualLine(AppLangs.get(lang1Code).processing, AppLangs.get(lang2Code).processing)
        progressOverlay.visibility = View.VISIBLE

        Thread {
            try {
                val outBytes: ByteArray
                val mimeType: String
                val savedUri: Uri?
                val fileName: String

                if (format == "JPG") {
                    val opaque = ensureOpaqueWhite(sizedBitmap)
                    val rawJpg = if (hasTargetKb) {
                        compressToJpgBytes(opaque, targetBytes, allowDownscale = !hasExactSize)
                    } else {
                        val baos = ByteArrayOutputStream()
                        opaque.compress(Bitmap.CompressFormat.JPEG, 95, baos)
                        baos.toByteArray()
                    }
                    val withDpi = applyDpiToJpg(rawJpg, dpi, targetBytes)
                    outBytes = ensureMinJpgBytes(withDpi, MIN_FILE_BYTES)
                    mimeType = "image/jpeg"
                    fileName = "Photo_${System.currentTimeMillis()}.jpg"
                    savedUri = saveBytesToPictures(fileName, mimeType, outBytes)
                } else {
                    val opaque = ensureOpaqueWhite(sizedBitmap)
                    outBytes = compressToPdfBytes(opaque, targetBytes, dpi, allowDownscale = !hasExactSize)
                    mimeType = "application/pdf"
                    fileName = "Photo_${System.currentTimeMillis()}.pdf"
                    savedUri = saveBytesToDownloads(fileName, mimeType, outBytes)
                }

                val finalKb = outBytes.size / 1024.0
                val msg = "$format Saved!\n\nFile: $fileName\nSize: ${String.format("%.1f", finalKb)} KB\nResolution: ${sizedBitmap.width} × ${sizedBitmap.height} px\nDPI: $dpi"

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressOverlay.visibility = View.GONE
                    showSavedDialog(msg, savedUri, mimeType)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressOverlay.visibility = View.GONE
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun ensureOpaqueWhite(bmp: Bitmap): Bitmap {
        if (!bmp.hasAlpha()) return bmp
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bmp, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun compressToJpgBytes(bitmap: Bitmap, maxBytes: Long, allowDownscale: Boolean): ByteArray {
        val safeMax = maxOf(maxBytes, MIN_FILE_BYTES)
        var current = bitmap
        var best = ByteArray(0)
        for (step in 0..8) {
            var low = 15
            var high = 100
            var stepBest: ByteArray? = null
            while (low <= high) {
                val mid = (low + high) / 2
                val baos = ByteArrayOutputStream()
                current.compress(Bitmap.CompressFormat.JPEG, mid, baos)
                val data = baos.toByteArray()
                if (data.size <= safeMax) {
                    stepBest = data
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }
            if (stepBest != null) {
                return if (stepBest.size >= MIN_FILE_BYTES) stepBest else {
                    val maxQ = ByteArrayOutputStream()
                    current.compress(Bitmap.CompressFormat.JPEG, 100, maxQ)
                    val q100 = maxQ.toByteArray()
                    if (q100.size <= safeMax) q100 else stepBest
                }
            }
            val fallback = ByteArrayOutputStream()
            current.compress(Bitmap.CompressFormat.JPEG, 8, fallback)
            best = fallback.toByteArray()
            if (best.size <= safeMax || !allowDownscale) return best
            val nw = (current.width * 0.8f).toInt().coerceAtLeast(60)
            val nh = (current.height * 0.8f).toInt().coerceAtLeast(60)
            if (nw == current.width && nh == current.height) break
            current = Bitmap.createScaledBitmap(current, nw, nh, true)
        }
        return best
    }

    private fun ensureMinJpgBytes(jpgBytes: ByteArray, minBytes: Long): ByteArray {
        if (jpgBytes.size >= minBytes || jpgBytes.size < 20) return jpgBytes
        val needed = (minBytes - jpgBytes.size).toInt()
        val payloadLen = (needed - 4).coerceAtLeast(16)
        val segLen = payloadLen + 2

        var insertPos = 2
        while (insertPos + 4 < jpgBytes.size &&
            jpgBytes[insertPos] == 0xFF.toByte() &&
            (jpgBytes[insertPos + 1].toInt() and 0xF0) == 0xE0
        ) {
            val len = ((jpgBytes[insertPos + 2].toInt() and 0xFF) shl 8) or
                (jpgBytes[insertPos + 3].toInt() and 0xFF)
            insertPos += 2 + len
        }
        if (insertPos >= jpgBytes.size) insertPos = 2

        val out = ByteArrayOutputStream(jpgBytes.size + payloadLen + 4)
        out.write(jpgBytes, 0, insertPos)
        out.write(0xFF)
        out.write(0xFE)
        out.write((segLen shr 8) and 0xFF)
        out.write(segLen and 0xFF)
        val pad = ByteArray(payloadLen) { ' '.code.toByte() }
        out.write(pad)
        out.write(jpgBytes, insertPos, jpgBytes.size - insertPos)
        return out.toByteArray()
    }

    private fun applyDpiToJpg(jpgBytes: ByteArray, dpi: Int, maxBytes: Long): ByteArray {
        val patched = jpgBytes.copyOf()
        if (patched.size > 18 &&
            patched[0] == 0xFF.toByte() && patched[1] == 0xD8.toByte() &&
            patched[2] == 0xFF.toByte() && patched[3] == 0xE0.toByte() &&
            patched[6] == 'J'.code.toByte() && patched[7] == 'F'.code.toByte()
        ) {
            patched[13] = 1
            patched[14] = ((dpi shr 8) and 0xFF).toByte()
            patched[15] = (dpi and 0xFF).toByte()
            patched[16] = ((dpi shr 8) and 0xFF).toByte()
            patched[17] = (dpi and 0xFF).toByte()
        }
        return try {
            val tmp = File(cacheDir, "dpi_tmp_${System.currentTimeMillis()}.jpg")
            FileOutputStream(tmp).use { it.write(patched) }
            val exif = ExifInterface(tmp.absolutePath)
            exif.setAttribute(ExifInterface.TAG_RESOLUTION_UNIT, "2")
            exif.setAttribute(ExifInterface.TAG_X_RESOLUTION, "$dpi/1")
            exif.setAttribute(ExifInterface.TAG_Y_RESOLUTION, "$dpi/1")
            exif.saveAttributes()
            val withExif = tmp.readBytes()
            tmp.delete()
            if (withExif.size <= maxOf(maxBytes, MIN_FILE_BYTES)) withExif else patched
        } catch (_: Exception) {
            patched
        }
    }

    private fun compressToPdfBytes(bitmap: Bitmap, maxBytes: Long, dpi: Int, allowDownscale: Boolean): ByteArray {
        val safeMax = maxOf(maxBytes, MIN_FILE_BYTES)
        var current = scaleDownIfNeeded(bitmap, 2400)
        val pageW = ((bitmap.width * 72f) / dpi).toInt().coerceIn(200, 1200)
        val pageH = ((pageW.toFloat() * bitmap.height) / bitmap.width).toInt().coerceAtLeast(100)
        var lastBytes = ByteArray(0)

        for (step in 0..12) {
            val bytes = buildPdfFromBitmap(current, pageW, pageH)
            if (bytes.size < MIN_FILE_BYTES && lastBytes.size >= MIN_FILE_BYTES) {
                return lastBytes
            }
            lastBytes = bytes
            if (lastBytes.size in MIN_FILE_BYTES..safeMax) return lastBytes
            if (lastBytes.size < MIN_FILE_BYTES) {
                val upW = (current.width * 1.6f).toInt().coerceAtMost(2400)
                val upH = (current.height * 1.6f).toInt().coerceAtMost(2400)
                if (upW > current.width || upH > current.height) {
                    val larger = Bitmap.createScaledBitmap(current, upW, upH, true)
                    val upBytes = buildPdfFromBitmap(larger, pageW, pageH)
                    if (upBytes.size >= MIN_FILE_BYTES) return upBytes
                    current = larger
                }
                break
            }
            if (!allowDownscale && safeMax == Long.MAX_VALUE) break
            val nw = (current.width * 0.78f).toInt().coerceAtLeast(60)
            val nh = (current.height * 0.78f).toInt().coerceAtLeast(60)
            if (nw == current.width && nh == current.height) break
            current = Bitmap.createScaledBitmap(current, nw, nh, true)
        }
        return lastBytes
    }

    private fun buildPdfFromBitmap(bmp: Bitmap, pageW: Int, pageH: Int): ByteArray {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = doc.startPage(pageInfo)
        page.canvas.drawBitmap(bmp, null, Rect(0, 0, pageW, pageH), Paint(Paint.FILTER_BITMAP_FLAG))
        doc.finishPage(page)
        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()
        return baos.toByteArray()
    }

    private fun decodeScaledBitmapFromUri(uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val exifRot = try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    when (ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            } catch (_: Exception) { 0f }

            if (exifRot != 0f) {
                val m = Matrix().apply { postRotate(exifRot) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
            } else {
                decoded
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        if (bmp.width <= maxDim && bmp.height <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxOf(bmp.width, bmp.height)
        return Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * ratio).toInt().coerceAtLeast(1),
            (bmp.height * ratio).toInt().coerceAtLeast(1),
            true
        )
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
            .setTitle("Saved Successfully!")
            .setMessage(message)
            .setPositiveButton("OK", null)

        if (uri != null && uri.scheme == "content") {
            builder.setNeutralButton("Open") { _, _ ->
                try {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(intent)
                } catch (_: Exception) {
                    Toast.makeText(this, "No app found to open", Toast.LENGTH_SHORT).show()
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

    override fun onPause() {
        adView?.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        adView?.resume()
    }

    override fun onDestroy() {
        zoomStepDir = 0
        mainHandler.removeCallbacks(zoomRepeatRunnable)
        adView?.destroy()
        super.onDestroy()
    }
}
    override fun onDestroy() {
        zoomStepDir = 0
        mainHandler.removeCallbacks(zoomRepeatRunnable)
        adView?.destroy()
        super.onDestroy()
    }
}
