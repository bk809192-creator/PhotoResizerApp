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
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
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
import com.google.android.material.button.MaterialButtonToggleGroup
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
    private lateinit var flNoCropContainer: FrameLayout
    private lateinit var ivFullPreview: ImageView
    private lateinit var layoutPlaceholder: LinearLayout
    private lateinit var layoutSizePanel: LinearLayout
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
    private lateinit var btnModeCrop: MaterialButton
    private lateinit var btnModeSize: MaterialButton
    private lateinit var btnPickGalleryEmpty: MaterialButton
    private lateinit var btnCaptureCameraEmpty: MaterialButton
    private lateinit var btnSaveJpg: TextView
    private lateinit var btnSavePdf: TextView

    private lateinit var chipPx: Chip
    private lateinit var chipCm: Chip
    private lateinit var chipMm: Chip
    private lateinit var chipInch: Chip
    private lateinit var chipCropInSize: Chip

    private lateinit var etWidth: EditText
    private lateinit var etHeight: EditText
    private lateinit var etDpi: EditText
    private lateinit var etTargetKb: EditText

    private var adView: AdView? = null

    private var originalUprightBitmap: Bitmap? = null
    private var rawSourceBitmap: Bitmap? = null
    private var rotatedBitmap: Bitmap? = null
    private var fgRemovedBitmap: Bitmap? = null
    private var bgPreviewImageView: ImageView? = null
    private var bgEditedBitmap: Bitmap? = null

    private var currentAngle = 0f
    private var currentZoomPct = 100
    private var panX = 0f
    private var panY = 0f

    private var isSizeMode = false
    private var cropEnabledInSizeMode = true
    private var sizeUnit = "px" // "px", "cm", "mm", "inch"
    private var suppressDimWatch = false

    private var lang1Code = "en"
    private var lang2Code = "hi"

    private var cameraImageUri: Uri? = null
    private var pendingSaveFormat: String? = null

    private val zoomHandler = Handler(Looper.getMainLooper())
    private var zoomStepDir = 0
    private val zoomRepeatRunnable = object : Runnable {
        override fun run() {
            if (zoomStepDir != 0) {
                stepZoom(zoomStepDir)
                zoomHandler.postDelayed(this, 40)
            }
        }
    }

    private val prefs by lazy { getSharedPreferences("resizer_prefs", MODE_PRIVATE) }
    private val allLangs = listOf(LangItem("en", "English")) + AppLangs.secondaryList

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
                Toast.makeText(this, dualSlash(textFor(lang1Code, "permNeed"), textFor(lang2Code, "permNeed")), Toast.LENGTH_SHORT).show()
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
        setupListeners()
        setupKeyboardScrollHelper()
        updateUnitChipColors()
        applyDualLanguage()
    }

    private fun bindViews() {
        cropImageView = findViewById(R.id.cropImageView)
        ivLiveRotate = findViewById(R.id.ivLiveRotate)

        flNoCropContainer = findViewById(R.id.flNoCropContainer)
        ivFullPreview = findViewById(R.id.ivFullPreview)
        layoutPlaceholder = findViewById(R.id.layoutPlaceholder)
        layoutSizePanel = findViewById(R.id.layoutSizePanel)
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

        btnLangPick = findViewById(R.id.btnLangPick)
        btnModeCrop = findViewById(R.id.btnModeCrop)
        btnModeSize = findViewById(R.id.btnModeSize)
        btnPickGalleryEmpty = findViewById(R.id.btnPickGalleryEmpty)
        btnCaptureCameraEmpty = findViewById(R.id.btnCaptureCameraEmpty)
        btnSaveJpg = findViewById(R.id.btnSaveJpg)
        btnSavePdf = findViewById(R.id.btnSavePdf)

        chipPx = findViewById(R.id.chipPx)
        chipCm = findViewById(R.id.chipCm)
        chipMm = findViewById(R.id.chipMm)
        chipInch = findViewById(R.id.chipInch)
        chipCropInSize = findViewById(R.id.chipCropInSize)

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
    private fun setupListeners() {
        findViewById<View>(R.id.btnGallery).setOnClickListener { openGallery() }
        btnPickGalleryEmpty.setOnClickListener { openGallery() }
        findViewById<View>(R.id.btnCamera).setOnClickListener { openCamera() }
        btnCaptureCameraEmpty.setOnClickListener { openCamera() }
        findViewById<View>(R.id.btnBgStudio).setOnClickListener { runBackgroundRemover() }

        btnLangPick.setOnClickListener { showDualLanguageDialog() }

        setupHoldZoomButton(findViewById(R.id.btnZoomIn), +1)
        setupHoldZoomButton(findViewById(R.id.btnZoomOut), -1)

        tvZoomVal.setOnClickListener { showCustomZoomDialog() }

        var lastTouchX = 0f
        var lastTouchY = 0f
        ivFullPreview.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    panX += event.rawX - lastTouchX
                    panY += event.rawY - lastTouchY
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                    ivFullPreview.translationX = panX
                    ivFullPreview.translationY = panY
                }
            }
            true
        }

        seekRotate.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val angle = progress - 180
                tvAngleVal.text = "${angle}°"
                if (fromUser && rawSourceBitmap != null) {
                    val delta = angle - currentAngle
                    if (isNoCropPreviewActive()) {
                        ivFullPreview.rotation = delta
                    } else {
                        cropImageView.visibility = View.INVISIBLE
                        ivLiveRotate.visibility = View.VISIBLE
                        ivLiveRotate.setImageBitmap(rotatedBitmap ?: rawSourceBitmap)
                        ivLiveRotate.rotation = delta
                        val scale = currentZoomPct / 100f
                        ivLiveRotate.scaleX = scale
                        ivLiveRotate.scaleY = scale
                    }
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

        findViewById<MaterialButtonToggleGroup>(R.id.toggleCropMode)
            .addOnButtonCheckedListener { _, checkedId, isChecked ->
                if (!isChecked) return@addOnButtonCheckedListener
                isSizeMode = (checkedId == R.id.btnModeSize)
                updateModeVisibility()
            }

        chipPx.setOnClickListener { switchSizeUnit("px") }
        chipCm.setOnClickListener { switchSizeUnit("cm") }
        chipMm.setOnClickListener { switchSizeUnit("mm") }
        chipInch.setOnClickListener { switchSizeUnit("inch") }

        chipCropInSize.setOnClickListener {
            cropEnabledInSizeMode = !cropEnabledInSizeMode
            updateUnitChipColors()
            updateModeVisibility()
        }

        val dimWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!suppressDimWatch && isSizeMode && cropEnabledInSizeMode) {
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

    private fun isNoCropPreviewActive(): Boolean = isSizeMode && !cropEnabledInSizeMode

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldZoomButton(btn: View, stepDir: Int) {
        btn.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (rawSourceBitmap != null) {
                        stepZoom(stepDir)
                        zoomStepDir = stepDir
                        zoomHandler.removeCallbacks(zoomRepeatRunnable)
                        zoomHandler.postDelayed(zoomRepeatRunnable, 320)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    zoomStepDir = 0
                    zoomHandler.removeCallbacks(zoomRepeatRunnable)
                }
            }
            true
        }
    }

    private fun stepZoom(stepDir: Int) {
        currentZoomPct = (currentZoomPct + stepDir).coerceIn(MIN_ZOOM_PCT, MAX_ZOOM_PCT)
        applyPreviewZoom()
    }

    private fun showCustomZoomDialog() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(currentZoomPct.toString())
            hint = "1 - 500 (%)"
        }
        AlertDialog.Builder(this)
            .setTitle(dualSlash(toBoldSerif("Zoom %"), "ज़ूम % (1-500)"))
            .setView(input)
            .setPositiveButton(dualSlash(textFor(lang1Code, "apply"), textFor(lang2Code, "apply"))) { _, _ ->
                currentZoomPct = (input.text.toString().toIntOrNull() ?: 100).coerceIn(MIN_ZOOM_PCT, MAX_ZOOM_PCT)
                applyPreviewZoom()
            }
            .setNeutralButton(toBoldSerif("100%")) { _, _ ->
                currentZoomPct = 100
                panX = 0f
                panY = 0f
                applyPreviewZoom()
            }
            .setNegativeButton(dualSlash(textFor(lang1Code, "cancel"), textFor(lang2Code, "cancel")), null)
            .show()
    }

    private fun switchSizeUnit(newUnit: String) {
        val (curPxW, curPxH) = getTargetPixels()
        val dpi = (etDpi.text.toString().toIntOrNull() ?: 300).coerceIn(72, 1200).toDouble()
        sizeUnit = newUnit
        updateUnitChipColors()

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
        applyDualLanguage()
        if (isSizeMode && cropEnabledInSizeMode) applyCropperAspectRatio()
    }

    private fun updateUnitChipColors() {
        val activeBg = ColorStateList.valueOf(Color.parseColor("#2563EB"))
        val inactiveBg = ColorStateList.valueOf(Color.parseColor("#F1F5F9"))
        val pairs = listOf(chipPx to "px", chipCm to "cm", chipMm to "mm", chipInch to "inch")
        for ((chip, u) in pairs) {
            val active = (sizeUnit == u)
            chip.chipBackgroundColor = if (active) activeBg else inactiveBg
            chip.setTextColor(if (active) Color.WHITE else Color.parseColor("#0F172A"))
        }
        chipCropInSize.chipBackgroundColor = ColorStateList.valueOf(
            Color.parseColor(if (cropEnabledInSizeMode) "#0D9488" else "#E2E8F0")
        )
        chipCropInSize.setTextColor(if (cropEnabledInSizeMode) Color.WHITE else Color.parseColor("#0F172A"))
        chipCropInSize.text = if (cropEnabledInSizeMode) {
            dualSlash(toBoldSerif("Crop: ON"), "क्रॉप चालू")
        } else {
            dualSlash(toBoldSerif("Crop: OFF"), "बिना क्रॉप")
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

    private fun textFor(code: String, key: String): String {
        return when (key) {
            "photoUpload" -> when (code) {
                "hi" -> "फोटो अपलोड"
                "bn" -> "ফটো আপলোড"
                "mr" -> "फोटो अपलोड"
                "te" -> "ఫోటో అప్‌లోడ్"
                "ta" -> "புகைப்படம் பதிவேற்று"
                "gu" -> "ફોટો અપલોડ"
                "kn" -> "ಫೋಟೋ ಅಪ್‌ಲೋಡ್"
                "ml" -> "ഫോട്ടോ അപ്‌ലോഡ്"
                "pa" -> "ਫੋਟੋ ਅੱਪਲੋਡ"
                "or" -> "ଫଟୋ ଅପଲୋଡ୍"
                "ur" -> "فوٹو اپ لوڈ"
                "es" -> "Subir Foto"
                "ar" -> "رفع صورة"
                "fr" -> "Photo Upload"
                else -> "Photo Upload"
            }
            "bgRemove" -> when (code) {
                "hi" -> "बैकग्राउंड रिमूव"
                "bn" -> "ব্যাকগ্রাউন্ড রিমুভ"
                "mr" -> "बॅकग्राउंड रिमूव्ह"
                "te" -> "బ్యాక్‌గ్రౌండ్ తొలగించు"
                "ta" -> "பின்னணி நீக்கு"
                "gu" -> "બેકગ્રાઉન્ડ રિમૂવ"
                "kn" -> "ಹಿನ್ನೆಲೆ ತೆಗೆ"
                "ml" -> "പശ്ചാത്തലം നീക്കുക"
                "pa" -> "ਬੈਕਗ੍ਰਾਊਂਡ ਹਟਾਓ"
                "or" -> "ବ୍ୟାକଗ୍ରାଉଣ୍ଡ ହଟାନ୍ତୁ"
                "ur" -> "بیک گراؤنڈ ہٹائیں"
                "es" -> "Quitar Fondo"
                "ar" -> "إزالة الخلفية"
                "fr" -> "Supprimer Fond"
                else -> "Background Remove"
            }
            "crop" -> when (code) {
                "hi", "mr" -> "क्रॉप"
                "bn" -> "ক্রপ"
                "gu" -> "ક્રોપ"
                "pa" -> "ਕ੍ਰੌਪ"
                "es" -> "Recortar"
                else -> "Crop"
            }
            "size" -> when (code) {
                "hi" -> "साइज़"
                "mr" -> "साईझ"
                "bn" -> "সাইজ"
                "gu" -> "સાઈઝ"
                "pa" -> "ਸਾਈਜ਼"
                "es" -> "Tamaño"
                else -> "Size"
            }
            "width" -> when (code) {
                "hi", "mr" -> "चौड़ाई"
                "bn" -> "প্রস্থ"
                "gu" -> "પહોળાઈ"
                "pa" -> "ਚੌੜਾਈ"
                "es" -> "Ancho"
                else -> "Width"
            }
            "height" -> when (code) {
                "hi", "mr" -> "लंबाई"
                "bn" -> "উচ্চতা"
                "gu" -> "ઊંચાઈ"
                "pa" -> "ਲੰਬਾਈ"
                "es" -> "Alto"
                else -> "Height"
            }
            "dpi" -> when (code) {
                "hi", "mr" -> "डीपीआई"
                else -> "DPI"
            }
            "kb" -> when (code) {
                "hi" -> "साइज़ KB"
                "mr" -> "साईझ KB"
                "bn" -> "সাইজ KB"
                "gu" -> "સાઈઝ KB"
                "pa" -> "ਸਾਈਜ਼ KB"
                else -> "Target KB"
            }
            "apply" -> when (code) {
                "hi" -> "लागू करें"
                "mr" -> "लागू करा"
                "bn" -> "প্রয়োগ করুন"
                "gu" -> "લાગુ કરો"
                "pa" -> "ਲਾਗੂ ਕਰੋ"
                "es" -> "Aplicar"
                else -> "Apply"
            }
            "cancel" -> when (code) {
                "hi" -> "रद्द करें"
                "mr" -> "रद्द करा"
                "bn" -> "বাতিল"
                "gu" -> "રદ કરો"
                "pa" -> "ਰੱਦ ਕਰੋ"
                "es" -> "Cancelar"
                else -> "Cancel"
            }
            "galleryBg" -> when (code) {
                "hi" -> "गैलरी से बैकग्राउंड चुनें"
                "mr" -> "गॅलरीतून बॅकग्राउंड निवडा"
                "es" -> "Fondo de Galería"
                else -> "Gallery Background"
            }
            "permNeed" -> when (code) {
                "hi" -> "सेव करने के लिए स्टोरेज अनुमति दें"
                else -> "Storage permission needed"
            }
            else -> ""
        }
    }

    private fun applyDualLanguage() {
        val s1 = AppLangs.get(lang1Code)
        val s2 = AppLangs.get(lang2Code)

        btnLangPick.text = "🌐 ${toBoldSerif("Language")} ▾\n${toBoldSerif(lang1Code.uppercase())} + ${toBoldSerif(lang2Code.uppercase())}"

        tvTitle.text = dualSlash(s1.appTitle, s2.appTitle)
        tvBtnGallery.text = dualLine(s1.gallery, s2.gallery)
        tvBtnCamera.text = dualLine(s1.camera, s2.camera)
        tvBtnBgStudio.text = dualLine(textFor(lang1Code, "bgRemove"), textFor(lang2Code, "bgRemove"))

        tvUploadHint.text = dualLine(textFor(lang1Code, "photoUpload"), textFor(lang2Code, "photoUpload"))
        btnPickGalleryEmpty.text = dualLine(s1.gallery, s2.gallery)
        btnCaptureCameraEmpty.text = dualLine(s1.camera, s2.camera)

        btnModeCrop.text = dualSlash(textFor(lang1Code, "crop"), textFor(lang2Code, "crop"))
        btnModeSize.text = dualSlash(textFor(lang1Code, "size"), textFor(lang2Code, "size")) + " (${toBoldSerif(sizeUnit)})"

        etWidth.hint = dualSlash(textFor(lang1Code, "width"), textFor(lang2Code, "width")) + " ($sizeUnit)"
        etHeight.hint = dualSlash(textFor(lang1Code, "height"), textFor(lang2Code, "height")) + " ($sizeUnit)"
        tvDpiLabel.text = dualLine(textFor(lang1Code, "dpi"), textFor(lang2Code, "dpi"))
        tvTargetKbLabel.text = dualLine(textFor(lang1Code, "kb"), textFor(lang2Code, "kb"))

        btnSaveJpg.text = dualLine(s1.saveJpg, s2.saveJpg)
        btnSavePdf.text = dualLine(s1.savePdf, s2.savePdf)
        updateUnitChipColors()
    }

    private fun showDualLanguageDialog() {
        val lang1Name = allLangs.firstOrNull { it.code == lang1Code }?.name ?: "English"
        val lang2Name = allLangs.firstOrNull { it.code == lang2Code }?.name ?: "हिन्दी (Hindi)"

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 28, 48, 12)
        }
        val b1 = MaterialButton(this).apply {
            text = "1st Language: $lang1Name"
            setOnClickListener {
                pickSingleLanguage(isFirst = true) { dialog ->
                    dialog.dismiss()
                    showDualLanguageDialog()
                }
            }
        }
        val b2 = MaterialButton(this).apply {
            text = "2nd Language: $lang2Name"
            setOnClickListener {
                pickSingleLanguage(isFirst = false) { dialog ->
                    dialog.dismiss()
                    showDualLanguageDialog()
                }
            }
        }
        layout.addView(b1)
        layout.addView(b2)

        AlertDialog.Builder(this)
            .setTitle(dualSlash(toBoldSerif("Choose 2 Languages"), "2 भाषाएं चुनें"))
            .setView(layout)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun pickSingleLanguage(isFirst: Boolean, onDone: (AlertDialog) -> Unit) {
        val names = allLangs.map { it.name }.toTypedArray()
        val currentCode = if (isFirst) lang1Code else lang2Code
        val idx = allLangs.indexOfFirst { it.code == currentCode }.coerceAtLeast(0)
        var dialogRef: AlertDialog? = null
        dialogRef = AlertDialog.Builder(this)
            .setTitle(if (isFirst) "Select 1st Language" else "Select 2nd Language")
            .setSingleChoiceItems(names, idx) { _, which ->
                val chosen = allLangs[which].code
                if (isFirst) {
                    lang1Code = chosen
                    prefs.edit().putString("lang1", chosen).apply()
                } else {
                    lang2Code = chosen
                    prefs.edit().putString("lang2", chosen).apply()
                }
                applyDualLanguage()
                dialogRef?.let { onDone(it) }
            }
            .setNegativeButton("Cancel", null)
            .create()
        dialogRef.show()
    }

    private fun updateModeVisibility() {
        val hasPhoto = rawSourceBitmap != null
        layoutSizePanel.visibility = if (isSizeMode) View.VISIBLE else View.GONE
        ivLiveRotate.visibility = View.GONE

        if (!hasPhoto) {
            layoutPlaceholder.visibility = View.VISIBLE
            cropImageView.visibility = View.GONE
            flNoCropContainer.visibility = View.GONE
            return
        }

        layoutPlaceholder.visibility = View.GONE
        if (isNoCropPreviewActive()) {
            cropImageView.visibility = View.GONE
            flNoCropContainer.visibility = View.VISIBLE
        } else {
            flNoCropContainer.visibility = View.GONE
            cropImageView.visibility = View.VISIBLE
            if (!isSizeMode) {
                cropImageView.setFixedAspectRatio(false)
            } else {
                applyCropperAspectRatio()
            }
        }
        applyPreviewZoom()
    }

    private fun applyPreviewZoom() {
        tvZoomVal.text = "${currentZoomPct}%"
        val scale = currentZoomPct / 100f
        if (isNoCropPreviewActive()) {
            ivFullPreview.scaleX = scale
            ivFullPreview.scaleY = scale
            ivFullPreview.translationX = panX
            ivFullPreview.translationY = panY
        } else {
            cropImageView.scaleX = scale
            cropImageView.scaleY = scale
        }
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
            val bmp = decodeScaledBitmapFromUri(uri, 2200)
            runOnUiThread {
                progressOverlay.visibility = View.GONE
                if (bmp == null) {
                    Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                originalUprightBitmap = bmp
                rawSourceBitmap = bmp
                rotatedBitmap = bmp
                currentAngle = 0f
                currentZoomPct = 100
                panX = 0f
                panY = 0f
                seekRotate.progress = 180
                tvAngleVal.text = "0°"
                if (sizeUnit == "px") {
                    suppressDimWatch = true
                    etWidth.setText(bmp.width.toString())
                    etHeight.setText(bmp.height.toString())
                    suppressDimWatch = false
                }
                refreshImageViews(bmp)
                updateModeVisibility()
            }
        }.start()
    }

    private fun refreshImageViews(bmp: Bitmap) {
        ivLiveRotate.visibility = View.GONE
        ivLiveRotate.rotation = 0f
        ivFullPreview.rotation = 0f
        cropImageView.rotation = 0f
        ivFullPreview.setImageBitmap(bmp)
        cropImageView.setImageBitmap(bmp)
        if (!isNoCropPreviewActive()) cropImageView.visibility = View.VISIBLE
    }

    private fun applyRotationAngle(angle: Float) {
        val src = rawSourceBitmap ?: return
        currentAngle = angle
        tvAngleVal.text = "${angle.toInt()}°"
        if (angle == 0f) {
            rotatedBitmap = src
            refreshImageViews(src)
            return
        }
        Thread {
            val matrix = Matrix().apply { postRotate(angle) }
            val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            runOnUiThread {
                rotatedBitmap = rotated
                refreshImageViews(rotated)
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
            text = dualSlash(textFor(lang1Code, "galleryBg"), textFor(lang2Code, "galleryBg"))
            setOnClickListener {
                pickBgPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        root.addView(galleryBtn)

        AlertDialog.Builder(this)
            .setTitle(dualSlash(textFor(lang1Code, "bgRemove"), textFor(lang2Code, "bgRemove")))
            .setView(root)
            .setPositiveButton(dualSlash(textFor(lang1Code, "apply"), textFor(lang2Code, "apply"))) { _, _ ->
                bgEditedBitmap?.let { applyNewBgToEditor(it) }
            }
            .setNegativeButton(dualSlash(textFor(lang1Code, "cancel"), textFor(lang2Code, "cancel")), null)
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
            refreshImageViews(bmp)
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
        if (isSizeMode) {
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

    private fun renderNoCropZoomBitmap(src: Bitmap, outW: Int, outH: Int): Bitmap {
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)

        val zoomScale = currentZoomPct / 100f
        val fitScale = minOf(outW.toFloat() / src.width, outH.toFloat() / src.height)
        val finalScale = fitScale * zoomScale
        val drawW = src.width * finalScale
        val drawH = src.height * finalScale

        val containerW = flNoCropContainer.width.coerceAtLeast(1).toFloat()
        val containerH = flNoCropContainer.height.coerceAtLeast(1).toFloat()
        val shiftX = (panX / containerW) * outW
        val shiftY = (panY / containerH) * outH

        val left = (outW - drawW) / 2f + shiftX
        val top = (outH - drawH) / 2f + shiftY
        val dst = Rect(left.toInt(), top.toInt(), (left + drawW).toInt(), (top + drawH).toInt())
        canvas.drawBitmap(src, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun startResizeAndSave(format: String) {
        val workBitmap: Bitmap? = if (isNoCropPreviewActive()) {
            rotatedBitmap ?: rawSourceBitmap
        } else {
            cropImageView.getCroppedImage()
        }
        if (workBitmap == null) {
            Toast.makeText(this, "Please wait", Toast.LENGTH_SHORT).show()
            return
        }

        val targetKb = (etTargetKb.text.toString().toIntOrNull() ?: 50).coerceAtLeast(MIN_FILE_KB)
        val targetBytes = maxOf(targetKb * 1024L, MIN_FILE_BYTES)
        val dpi = (etDpi.text.toString().toIntOrNull() ?: 300).coerceIn(72, 1200)
        val (reqW, reqH) = getTargetPixels()
        val lockExactSize = isSizeMode && reqW > 0 && reqH > 0

        tvProgressMsg.text = dualLine(AppLangs.get(lang1Code).processing, AppLangs.get(lang2Code).processing)
        progressOverlay.visibility = View.VISIBLE

        Thread {
            try {
                val sizedBitmap = when {
                    isNoCropPreviewActive() -> {
                        val outW = (if (reqW > 0) reqW else workBitmap.width).coerceIn(60, 4096)
                        val outH = (if (reqH > 0) reqH else workBitmap.height).coerceIn(60, 4096)
                        if (currentZoomPct != 100 || panX != 0f || panY != 0f) {
                            renderNoCropZoomBitmap(workBitmap, outW, outH)
                        } else {
                            Bitmap.createScaledBitmap(workBitmap, outW, outH, true)
                        }
                    }
                    lockExactSize -> Bitmap.createScaledBitmap(workBitmap, reqW.coerceIn(20, 4096), reqH.coerceIn(20, 4096), true)
                    else -> workBitmap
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
        zoomHandler.removeCallbacks(zoomRepeatRunnable)
        adView?.destroy()
        super.onDestroy()
    }
}
