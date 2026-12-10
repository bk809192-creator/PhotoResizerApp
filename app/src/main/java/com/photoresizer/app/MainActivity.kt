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
import android.graphics.RectF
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
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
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
import com.canhub.cropper.CropImageView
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

class MainActivity : AppCompatActivity() {

    companion object {
        private const val MIN_FILE_KB = 11
        private const val MIN_FILE_BYTES = 11 * 1024L + 256L
        private const val MIN_ZOOM_PCT = 1
        private const val MAX_ZOOM_PCT = 500
    }

    private lateinit var cropImageView: CropImageView
    private lateinit var ivLiveRotate: ImageView
    private lateinit var layoutPlaceholder: LinearLayout
    private lateinit var scrollControls: ScrollView
    private lateinit var progressOverlay: FrameLayout

    private lateinit var tvTitle: TextView
    private lateinit var tvBtnGallery: TextView
    private lateinit var tvBtnCamera: TextView
    private lateinit var tvBtnBgStudio: TextView
    private lateinit var tvUploadHint: TextView
    private lateinit var tvZoomVal: TextView
    private lateinit var tvAngleVal: TextView
    private lateinit var tvTimes: TextView
    private lateinit var tvAppliedBadge: TextView
    private lateinit var tvDpiLabel: TextView
    private lateinit var tvTargetKbLabel: TextView
    private lateinit var tvProgressMsg: TextView
    private lateinit var seekRotate: SeekBar

    private lateinit var btnLangPick: MaterialButton
    private lateinit var btnPickGalleryEmpty: MaterialButton
    private lateinit var btnCaptureCameraEmpty: MaterialButton
    private lateinit var btnApplySize: TextView
    private lateinit var btnSaveJpg: TextView
    private lateinit var btnSavePdf: TextView

    private lateinit var chipFree: Chip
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
    private var rawSourceBitmap: Bitmap? = null
    private var rotatedBitmap: Bitmap? = null
    private var zoomedDisplayBitmap: Bitmap? = null
    private var fgRemovedBitmap: Bitmap? = null
    private var bgPreviewImageView: ImageView? = null
    private var bgEditedBitmap: Bitmap? = null

    private var currentAngle = 0f
    private var currentZoomPct = 100
    private var pinchZoomFloat = 100f
    private var isZoomRendering = false
    private var pendingZoomRender = false
    private var pinchCancelledChild = false

    private var sizeUnit = "free"
    private var suppressDimWatch = false
    private var appliedLockedW = 0
    private var appliedLockedH = 0

    private var lang1Code = "en"
    private var lang2Code = "hi"

    private var cameraImageUri: Uri? = null
    private var pendingSaveFormat: String? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var zoomStepDir = 0
    private val zoomRepeatRunnable = object : Runnable {
        override fun run() {
            if (zoomStepDir != 0) {
                stepZoom(zoomStepDir)
                mainHandler.postDelayed(this, 35)
            }
        }
    }

    private lateinit var scaleDetector: ScaleGestureDetector

    private val prefs by lazy { getSharedPreferences("resizer_prefs", MODE_PRIVATE) }

    private val pickMediaLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) loadSelectedPhoto(uri)
        }

    private val pickBgPhotoLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) applyCustomPhotoBackground(uri)
        }

    private val takePictureLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val uri = cameraImageUri
            if (success && uri != null) loadSelectedPhoto(uri)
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

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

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
        setupPinchZoom()
        setupListeners()
        setupKeyboardScrollHelper()
        updateUnitChipColors()
        applyDualLanguage()
    }

    private fun bindViews() {
        cropImageView = findViewById(R.id.cropImageView)
        ivLiveRotate = findViewById(R.id.ivLiveRotate)

        layoutPlaceholder = findViewById(R.id.layoutPlaceholder)
        scrollControls = findViewById(R.id.scrollControls)
        progressOverlay = findViewById(R.id.progressOverlay)

        tvTitle = findViewById(R.id.tvTitle)
        tvBtnGallery = findViewById(R.id.tvBtnGallery)
        tvBtnCamera = findViewById(R.id.tvBtnCamera)
        tvBtnBgStudio = findViewById(R.id.tvBtnBgStudio)
        tvUploadHint = findViewById(R.id.tvUploadHint)
        tvZoomVal = findViewById(R.id.tvZoomVal)
        tvAngleVal = findViewById(R.id.tvAngleVal)
        tvTimes = findViewById(R.id.tvTimes)
        tvAppliedBadge = findViewById(R.id.tvAppliedBadge)
        tvDpiLabel = findViewById(R.id.tvDpiLabel)
        tvTargetKbLabel = findViewById(R.id.tvTargetKbLabel)
        tvProgressMsg = findViewById(R.id.tvProgressMsg)
        seekRotate = findViewById(R.id.seekRotate)

        btnLangPick = findViewById(R.id.btnLangPick)
        btnPickGalleryEmpty = findViewById(R.id.btnPickGalleryEmpty)
        btnCaptureCameraEmpty = findViewById(R.id.btnCaptureCameraEmpty)
        btnApplySize = findViewById(R.id.btnApplySize)
        btnSaveJpg = findViewById(R.id.btnSaveJpg)
        btnSavePdf = findViewById(R.id.btnSavePdf)

        chipFree = findViewById(R.id.chipFree)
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

    @SuppressLint("ClickableViewAccessibility")
    private fun setupPinchZoom() {
        scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                pinchZoomFloat = currentZoomPct.toFloat()
                return rawSourceBitmap != null
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (rawSourceBitmap == null) return false
                pinchZoomFloat = (pinchZoomFloat * detector.scaleFactor)
                    .coerceIn(MIN_ZOOM_PCT.toFloat(), MAX_ZOOM_PCT.toFloat())
                val nextPct = pinchZoomFloat.toInt().coerceIn(MIN_ZOOM_PCT, MAX_ZOOM_PCT)
                if (nextPct != currentZoomPct) {
                    currentZoomPct = nextPct
                    tvZoomVal.text = "${currentZoomPct}%"
                    applyZoomToPhotoOnly()
                }
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                applyZoomToPhotoOnly()
            }
        })

        cropImageView.setOnTouchListener { v, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                pinchCancelledChild = false
            }
            scaleDetector.onTouchEvent(event)
            if (event.pointerCount >= 2 || scaleDetector.isInProgress) {
                if (!pinchCancelledChild) {
                    pinchCancelledChild = true
                    val cancel = MotionEvent.obtain(event).apply {
                        action = MotionEvent.ACTION_CANCEL
                    }
                    v.onTouchEvent(cancel)
                    cancel.recycle()
                }
                true
            } else {
                false
            }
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

        setupHoldZoomButton(findViewById(R.id.btnZoomIn), +1)
        setupHoldZoomButton(findViewById(R.id.btnZoomOut), -1)

        tvZoomVal.setOnClickListener { showCustomZoomDialog() }

        seekRotate.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val angle = progress - 180
                tvAngleVal.text = "${angle}°"
                if (fromUser && rawSourceBitmap != null) {
                    val delta = angle - currentAngle
                    cropImageView.visibility = View.INVISIBLE
                    ivLiveRotate.visibility = View.VISIBLE
                    ivLiveRotate.setImageBitmap(zoomedDisplayBitmap ?: rotatedBitmap ?: rawSourceBitmap)
                    ivLiveRotate.rotation = delta
                }
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}

            override fun onStopTrackingTouch(sb: SeekBar?) {
                val targetAngle = (sb?.progress ?: 180) - 180
                applyRotationAngle(targetAngle.toFloat())
            }
        })

        findViewById<View>(R.id.btnRotate90).setOnClickListener {
            if (rawSourceBitmap == null) {
                Toast.makeText(this, dualSlash(AppLangs.get(lang1Code).pickPhotoFirst, AppLangs.get(lang2Code).pickPhotoFirst), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            var next = currentAngle + 90f
            if (next > 180f) next -= 360f
            seekRotate.progress = (next + 180).toInt().coerceIn(0, 360)
            applyRotationAngle(next)
        }

        chipFree.setOnClickListener { switchSizeUnit("free") }
        chipPx.setOnClickListener { switchSizeUnit("px") }
        chipCm.setOnClickListener { switchSizeUnit("cm") }
        chipMm.setOnClickListener { switchSizeUnit("mm") }
        chipInch.setOnClickListener { switchSizeUnit("inch") }

        btnApplySize.setOnClickListener { applyCropAndSize() }

        val dimWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!suppressDimWatch && sizeUnit != "free") {
                    applyCropperAspectRatio()
                }
            }
        }
        etWidth.addTextChangedListener(dimWatcher)
        etHeight.addTextChangedListener(dimWatcher)

        findViewById<Chip>(R.id.chip20kb).setOnClickListener { etTargetKb.setText("20") }
        findViewById<Chip>(R.id.chip50kb).setOnClickListener { etTargetKb.setText("50") }
        findViewById<Chip>(R.id.chip100kb).setOnClickListener { etTargetKb.setText("100") }
        findViewById<Chip>(R.id.chip200kb).setOnClickListener { etTargetKb.setText("200") }

        btnSaveJpg.setOnClickListener { checkAndSave("JPG") }
        btnSavePdf.setOnClickListener { checkAndSave("PDF") }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldZoomButton(btn: View, stepDir: Int) {
        btn.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (rawSourceBitmap != null) {
                        stepZoom(stepDir)
                        zoomStepDir = stepDir
                        mainHandler.removeCallbacks(zoomRepeatRunnable)
                        mainHandler.postDelayed(zoomRepeatRunnable, 220)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    zoomStepDir = 0
                    mainHandler.removeCallbacks(zoomRepeatRunnable)
                }
            }
            true
        }
    }

    private fun stepZoom(stepDir: Int) {
        currentZoomPct = (currentZoomPct + stepDir).coerceIn(MIN_ZOOM_PCT, MAX_ZOOM_PCT)
        tvZoomVal.text = "${currentZoomPct}%"
        applyZoomToPhotoOnly()
    }

    private fun applyZoomToPhotoOnly() {
        val base = rotatedBitmap ?: rawSourceBitmap ?: return
        tvZoomVal.text = "${currentZoomPct}%"
        cropImageView.scaleX = 1f
        cropImageView.scaleY = 1f

        if (currentZoomPct == 100) {
            zoomedDisplayBitmap = base
            setBitmapPreservingCropBox(base)
            return
        }

        if (isZoomRendering) {
            pendingZoomRender = true
            return
        }

        isZoomRendering = true
        val targetPct = currentZoomPct
        Thread {
            val transformed = renderZoomedBitmap(base, targetPct)
            runOnUiThread {
                isZoomRendering = false
                if (targetPct == currentZoomPct) {
                    zoomedDisplayBitmap = transformed
                    setBitmapPreservingCropBox(transformed)
                }
                if (pendingZoomRender) {
                    pendingZoomRender = false
                    applyZoomToPhotoOnly()
                }
            }
        }.start()
    }

    private fun renderZoomedBitmap(src: Bitmap, zoomPct: Int): Bitmap {
        val w = src.width
        val h = src.height
        val s = zoomPct / 100f
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)

        if (zoomPct < 100) {
            canvas.drawColor(Color.WHITE)
            val dw = (w * s).coerceAtLeast(2f)
            val dh = (h * s).coerceAtLeast(2f)
            val left = (w - dw) / 2f
            val top = (h - dh) / 2f
            canvas.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), paint)
        } else {
            val cw = (w / s).toInt().coerceIn(4, w)
            val ch = (h / s).toInt().coerceIn(4, h)
            val cx = ((w - cw) / 2).coerceIn(0, w - cw)
            val cy = ((h - ch) / 2).coerceIn(0, h - ch)
            canvas.drawBitmap(src, Rect(cx, cy, cx + cw, cy + ch), Rect(0, 0, w, h), paint)
        }
        return out
    }

    private fun setBitmapPreservingCropBox(bmp: Bitmap) {
        val prevRect = try { cropImageView.cropRect } catch (_: Exception) { null }
        cropImageView.setImageBitmap(bmp)
        if (prevRect != null && prevRect.width() > 10 && prevRect.height() > 10) {
            cropImageView.post {
                try {
                    cropImageView.cropRect = prevRect
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun showCustomZoomDialog() {
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(currentZoomPct.toString())
            hint = "1 - 500 (%)"
        }
        AlertDialog.Builder(this)
            .setTitle(toBoldSerif("Zoom % (1 - 500)"))
            .setView(input)
            .setPositiveButton(dualSlash(s1.apply, s2.apply)) { _, _ ->
                currentZoomPct = (input.text.toString().toIntOrNull() ?: 100).coerceIn(MIN_ZOOM_PCT, MAX_ZOOM_PCT)
                applyZoomToPhotoOnly()
            }
            .setNeutralButton(toBoldSerif("100%")) { _, _ ->
                currentZoomPct = 100
                applyZoomToPhotoOnly()
            }
            .setNegativeButton(dualSlash(s1.cancel, s2.cancel), null)
            .show()
    }

    private fun switchSizeUnit(newUnit: String) {
        val (curPxW, curPxH) = if (sizeUnit == "free") {
            val b = rotatedBitmap ?: rawSourceBitmap
            Pair(b?.width ?: 413, b?.height ?: 531)
        } else {
            getTargetPixels()
        }
        val dpi = (etDpi.text.toString().toIntOrNull() ?: 300).coerceIn(72, 1200).toDouble()
        sizeUnit = newUnit
        updateUnitChipColors()

        val showDims = (newUnit != "free")
        etWidth.visibility = if (showDims) View.VISIBLE else View.GONE
        tvTimes.visibility = if (showDims) View.VISIBLE else View.GONE
        etHeight.visibility = if (showDims) View.VISIBLE else View.GONE

        val applyParams = btnApplySize.layoutParams as LinearLayout.LayoutParams
        applyParams.width = if (showDims) LinearLayout.LayoutParams.WRAP_CONTENT else 0
        applyParams.weight = if (showDims) 0f else 1f
        btnApplySize.layoutParams = applyParams

        if (showDims) {
            suppressDimWatch = true
            val pxW = if (curPxW > 0) curPxW.toDouble() else 413.0
            val pxH = if (curPxH > 0) curPxH.toDouble() else 531.0
            when (newUnit) {
                "px" -> {
                    etWidth.setText(pxW.toInt().toString())
                    etHeight.setText(pxH.toInt().toString())
                }
                "cm" -> {
                    etWidth.setText(String.format(Locale.US, "%.2f", (pxW / dpi) * 2.54))
                    etHeight.setText(String.format(Locale.US, "%.2f", (pxH / dpi) * 2.54))
                }
                "mm" -> {
                    etWidth.setText(String.format(Locale.US, "%.1f", (pxW / dpi) * 25.4))
                    etHeight.setText(String.format(Locale.US, "%.1f", (pxH / dpi) * 25.4))
                }
                "inch" -> {
                    etWidth.setText(String.format(Locale.US, "%.2f", pxW / dpi))
                    etHeight.setText(String.format(Locale.US, "%.2f", pxH / dpi))
                }
            }
            suppressDimWatch = false
            applyCropperAspectRatio()
        } else {
            cropImageView.setFixedAspectRatio(false)
        }
        applyDualLanguage()
    }

    private fun updateUnitChipColors() {
        val activeBg = ColorStateList.valueOf(Color.parseColor("#2563EB"))
        val inactiveBg = ColorStateList.valueOf(Color.parseColor("#F1F5F9"))
        val pairs = listOf(chipFree to "free", chipPx to "px", chipCm to "cm", chipMm to "mm", chipInch to "inch")
        for ((chip, u) in pairs) {
            val active = (sizeUnit == u)
            chip.chipBackgroundColor = if (active) activeBg else inactiveBg
            chip.setTextColor(if (active) Color.WHITE else Color.parseColor("#0F172A"))
        }
    }

    private fun getTargetPixels(): Pair<Int, Int> {
        val wVal = etWidth.text.toString().toDoubleOrNull() ?: 0.0
        val hVal = etHeight.text.toString().toDoubleOrNull() ?: 0.0
        val dpi = (etDpi.text.toString().toIntOrNull() ?: 300).coerceIn(72, 1200).toDouble()
        val pxW = when (sizeUnit) {
            "cm" -> ((wVal / 2.54) * dpi).toInt()
            "mm" -> ((wVal / 25.4) * dpi).toInt()
            "inch" -> (wVal * dpi).toInt()
            else -> wVal.toInt()
        }
        val pxH = when (sizeUnit) {
            "cm" -> ((hVal / 2.54) * dpi).toInt()
            "mm" -> ((hVal / 25.4) * dpi).toInt()
            "inch" -> (hVal * dpi).toInt()
            else -> hVal.toInt()
        }
        return Pair(pxW, pxH)
    }

    private fun applyCropAndSize() {
        if (rawSourceBitmap == null) {
            val s1 = AppLangs.get(lang1Code)
            val s2 = AppLangs.get(lang2Code)
            Toast.makeText(this, dualSlash(s1.pickPhotoFirst, s2.pickPhotoFirst), Toast.LENGTH_SHORT).show()
            return
        }
        val cropped = cropImageView.getCroppedImage()
        if (cropped == null) {
            Toast.makeText(this, "Please wait", Toast.LENGTH_SHORT).show()
            return
        }

        var reqW = 0
        var reqH = 0
        if (sizeUnit != "free") {
            val pair = getTargetPixels()
            reqW = pair.first
            reqH = pair.second
            if (reqW <= 0 || reqH <= 0) {
                Toast.makeText(this, "Enter valid Width & Height", Toast.LENGTH_SHORT).show()
                return
            }
        }

        val finalBmp = if (sizeUnit != "free" && reqW > 0 && reqH > 0) {
            Bitmap.createScaledBitmap(cropped, reqW.coerceIn(20, 4096), reqH.coerceIn(20, 4096), true)
        } else {
            cropped
        }

        originalUprightBitmap = finalBmp
        rawSourceBitmap = finalBmp
        rotatedBitmap = finalBmp
        zoomedDisplayBitmap = finalBmp
        currentAngle = 0f
        currentZoomPct = 100
        tvZoomVal.text = "100%"
        seekRotate.progress = 180
        tvAngleVal.text = "0°"
        appliedLockedW = finalBmp.width
        appliedLockedH = finalBmp.height

        refreshImageViews(finalBmp)
        tvAppliedBadge.visibility = View.VISIBLE
        tvAppliedBadge.text = "✓ ${finalBmp.width} × ${finalBmp.height} px (${toBoldSerif("Ready for KB Resize")})"
    }

    private fun setupKeyboardScrollHelper() {
        val inputs = listOf(etWidth, etHeight, etDpi, etTargetKb)
        for (et in inputs) {
            et.setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus) {
                    scrollControls.postDelayed({
                        scrollControls.smoothScrollTo(0, v.bottom)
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

        chipFree.text = dualSlash(s1.free, s2.free)
        etWidth.hint = dualSlash(s1.width, s2.width) + " ($sizeUnit)"
        etHeight.hint = dualSlash(s1.height, s2.height) + " ($sizeUnit)"
        btnApplySize.text = "✓ " + dualSlash(s1.apply, s2.apply)

        tvDpiLabel.text = dualLine(s1.dpi, s2.dpi)
        tvTargetKbLabel.text = dualLine(s1.kb, s2.kb)

        btnSaveJpg.text = dualLine(s1.saveJpg, s2.saveJpg)
        btnSavePdf.text = dualLine(s1.savePdf, s2.savePdf)
    }

    // Choose Language Dialog with Left/Right Tabs + Instant Search Box + 36 Languages!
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

    private fun applyCropperAspectRatio() {
        val (w, h) = getTargetPixels()
        if (w > 0 && h > 0) {
            cropImageView.setAspectRatio(w.coerceAtMost(10000), h.coerceAtMost(10000))
        }
    }

    private fun openGallery() {
        pickMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun openCamera() {
        try {
            val photoFile = File(cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
            cameraImageUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(this, "Camera error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSelectedPhoto(uri: Uri) {
        tvProgressMsg.text = dualLine(AppLangs.get(lang1Code).processing, AppLangs.get(lang2Code).processing)
        progressOverlay.visibility = View.VISIBLE
        Thread {
            val bmp = decodeScaledBitmapFromUri(uri, 2000)
            runOnUiThread {
                progressOverlay.visibility = View.GONE
                if (bmp == null) {
                    Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                originalUprightBitmap = bmp
                rawSourceBitmap = bmp
                rotatedBitmap = bmp
                zoomedDisplayBitmap = bmp
                appliedLockedW = 0
                appliedLockedH = 0
                tvAppliedBadge.visibility = View.GONE
                currentAngle = 0f
                currentZoomPct = 100
                tvZoomVal.text = "100%"
                seekRotate.progress = 180
                tvAngleVal.text = "0°"
                if (sizeUnit == "px") {
                    suppressDimWatch = true
                    etWidth.setText(bmp.width.toString())
                    etHeight.setText(bmp.height.toString())
                    suppressDimWatch = false
                }
                layoutPlaceholder.visibility = View.GONE
                refreshImageViews(bmp)
                if (sizeUnit == "free") {
                    cropImageView.setFixedAspectRatio(false)
                } else {
                    applyCropperAspectRatio()
                }
            }
        }.start()
    }

    private fun refreshImageViews(bmp: Bitmap) {
        ivLiveRotate.visibility = View.GONE
        ivLiveRotate.rotation = 0f
        cropImageView.rotation = 0f
        cropImageView.scaleX = 1f
        cropImageView.scaleY = 1f
        cropImageView.setImageBitmap(bmp)
        cropImageView.visibility = View.VISIBLE
    }

    private fun applyRotationAngle(angle: Float) {
        val src = rawSourceBitmap ?: return
        currentAngle = angle
        tvAngleVal.text = "${angle.toInt()}°"
        if (angle == 0f) {
            rotatedBitmap = src
            applyZoomToPhotoOnly()
            return
        }
        Thread {
            val matrix = Matrix().apply { postRotate(angle) }
            val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            runOnUiThread {
                rotatedBitmap = rotated
                if (currentZoomPct == 100) {
                    zoomedDisplayBitmap = rotated
                    refreshImageViews(rotated)
                } else {
                    refreshImageViews(rotated)
                    applyZoomToPhotoOnly()
                }
            }
        }.start()
    }

    private fun runBackgroundRemover() {
        val src = originalUprightBitmap ?: rawSourceBitmap
        if (src == null) {
            Toast.makeText(this, dualSlash(AppLangs.get(lang1Code).pickPhotoFirst, AppLangs.get(lang2Code).pickPhotoFirst), Toast.LENGTH_SHORT).show()
            return
        }
        tvProgressMsg.text = dualLine(AppLangs.get(lang1Code).removingBg, AppLangs.get(lang2Code).removingBg)
        progressOverlay.visibility = View.VISIBLE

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
                    val refinedFg = buildRefinedForeground(inputBmp, result.foregroundConfidenceMask)
                        ?: result.foregroundBitmap
                    runOnUiThread {
                        progressOverlay.visibility = View.GONE
                        if (refinedFg == null) {
                            Toast.makeText(this, "Subject not found", Toast.LENGTH_SHORT).show()
                            return@runOnUiThread
                        }
                        fgRemovedBitmap = refinedFg
                        bgEditedBitmap = refinedFg
                        showVisualColorBgDialog(refinedFg)
                    }
                }.start()
            }
            .addOnFailureListener { e ->
                progressOverlay.visibility = View.GONE
                Toast.makeText(this, "Background Remove error: ${e.message}", Toast.LENGTH_LONG).show()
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
            setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
        }

        val previewFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (220 * dp).toInt())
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
            setPadding(0, (12 * dp).toInt(), 0, (6 * dp).toInt())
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
            setPadding(0, (4 * dp).toInt(), 0, (10 * dp).toInt())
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

        val galleryBtn = MaterialButton(this).apply {
            text = dualSlash(s1.galleryBg, s2.galleryBg)
            setOnClickListener {
                pickBgPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        root.addView(galleryBtn)

        AlertDialog.Builder(this)
            .setTitle(dualSlash(s1.bgRemove, s2.bgRemove))
            .setView(root)
            .setPositiveButton(dualSlash(s1.apply, s2.apply)) { _, _ ->
                bgEditedBitmap?.let { applyNewBgToEditor(it) }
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
        val size = (44 * dp).toInt()
        val margin = (4 * dp).toInt()
        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 10 * dp
            setStroke((2 * dp).toInt(), Color.parseColor("#94A3B8"))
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
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                setMargins(margin, 0, margin, 0)
            }
            background = drawable
            gravity = Gravity.CENTER
            if (isTransparent) {
                text = "✕"
                textSize = 16f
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
                    bgEditedBitmap = out
                    bgPreviewImageView?.setImageBitmap(out)
                }
            }
        }.start()
    }

    private fun applyNewBgToEditor(bmp: Bitmap) {
        originalUprightBitmap = bmp
        rawSourceBitmap = bmp
        if (currentAngle == 0f) {
            rotatedBitmap = bmp
            applyZoomToPhotoOnly()
        } else {
            applyRotationAngle(currentAngle)
        }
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
        if (rawSourceBitmap == null) {
            Toast.makeText(this, dualSlash(AppLangs.get(lang1Code).pickPhotoFirst, AppLangs.get(lang2Code).pickPhotoFirst), Toast.LENGTH_SHORT).show()
            return
        }
        val enteredKb = etTargetKb.text.toString().toIntOrNull() ?: 0
        if (enteredKb < MIN_FILE_KB) {
            etTargetKb.setText(MIN_FILE_KB.toString())
            Toast.makeText(this, "Min $MIN_FILE_KB KB", Toast.LENGTH_SHORT).show()
        }
        if (sizeUnit != "free") {
            val (w, h) = getTargetPixels()
            if (w <= 0 || h <= 0) {
                Toast.makeText(this, "Enter valid Width & Height", Toast.LENGTH_SHORT).show()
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
        val workBitmap = cropImageView.getCroppedImage()
        if (workBitmap == null) {
            Toast.makeText(this, "Please wait", Toast.LENGTH_SHORT).show()
            return
        }

        val targetKb = (etTargetKb.text.toString().toIntOrNull() ?: 50).coerceAtLeast(MIN_FILE_KB)
        val targetBytes = maxOf(targetKb * 1024L, MIN_FILE_BYTES)
        val dpi = (etDpi.text.toString().toIntOrNull() ?: 300).coerceIn(72, 1200)

        val (reqW, reqH) = when {
            sizeUnit != "free" -> getTargetPixels()
            appliedLockedW > 0 && appliedLockedH > 0 -> Pair(appliedLockedW, appliedLockedH)
            else -> Pair(0, 0)
        }
        val lockExactSize = reqW > 0 && reqH > 0

        tvProgressMsg.text = dualLine(AppLangs.get(lang1Code).processing, AppLangs.get(lang2Code).processing)
        progressOverlay.visibility = View.VISIBLE

        Thread {
            try {
                val sizedBitmap = if (lockExactSize) {
                    Bitmap.createScaledBitmap(workBitmap, reqW.coerceIn(20, 4096), reqH.coerceIn(20, 4096), true)
                } else {
                    workBitmap
                }

                val outBytes: ByteArray
                val mimeType: String
                val savedUri: Uri?
                val fileName: String

                if (format == "JPG") {
                    val opaque = ensureOpaqueWhite(sizedBitmap)
                    val rawJpg = compressToJpgBytes(opaque, targetBytes, allowDownscale = !lockExactSize)
                    val withDpi = applyDpiToJpg(rawJpg, dpi, targetBytes)
                    outBytes = ensureMinJpgBytes(withDpi, MIN_FILE_BYTES)
                    mimeType = "image/jpeg"
                    fileName = "Photo_${System.currentTimeMillis()}.jpg"
                    savedUri = saveBytesToPictures(fileName, mimeType, outBytes)
                } else {
                    val opaque = ensureOpaqueWhite(sizedBitmap)
                    outBytes = compressToPdfBytes(opaque, targetBytes, dpi)
                    mimeType = "application/pdf"
                    fileName = "Photo_${System.currentTimeMillis()}.pdf"
                    savedUri = saveBytesToDownloads(fileName, mimeType, outBytes)
                }

                val finalKb = outBytes.size / 1024.0
                val msg = "$format Saved!\n\nFile: $fileName\nSize: ${String.format("%.1f", finalKb)} KB\nResolution: ${sizedBitmap.width} × ${sizedBitmap.height} px\nDPI: $dpi"

                runOnUiThread {
                    progressOverlay.visibility = View.GONE
                    showSavedDialog(msg, savedUri, mimeType)
                }
            } catch (e: Exception) {
                runOnUiThread {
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
            var low = 10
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
            current.compress(Bitmap.CompressFormat.JPEG, 5, fallback)
            best = fallback.toByteArray()
            if (best.size <= safeMax) return best
            if (!allowDownscale && step >= 2) break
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

    private fun compressToPdfBytes(bitmap: Bitmap, maxBytes: Long, dpi: Int): ByteArray {
        val safeMax = maxOf(maxBytes, MIN_FILE_BYTES)
        var current = scaleDownIfNeeded(bitmap, 1600)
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
        mainHandler.removeCallbacks(zoomRepeatRunnable)
        adView?.destroy()
        super.onDestroy()
    }
}
