package com.photoresizer.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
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

class MainActivity : AppCompatActivity() {

    private lateinit var cropImageView: CropImageView
    private lateinit var flNoCropContainer: FrameLayout
    private lateinit var ivFullPreview: ImageView
    private lateinit var layoutPlaceholder: LinearLayout
    private lateinit var layoutAllSizesBar: HorizontalScrollView
    private lateinit var layoutDimensions: LinearLayout
    private lateinit var scrollControls: ScrollView
    private lateinit var progressOverlay: FrameLayout

    private lateinit var tvTitle: TextView
    private lateinit var tvBtnGallery: TextView
    private lateinit var tvBtnCamera: TextView
    private lateinit var tvBtnBgStudio: TextView
    private lateinit var tvUploadHint: TextView
    private lateinit var tvUploadSub: TextView
    private lateinit var tvZoomVal: TextView
    private lateinit var tvAngleVal: TextView
    private lateinit var tvSizeInfo: TextView
    private lateinit var tvDpiLabel: TextView
    private lateinit var tvTargetKbLabel: TextView
    private lateinit var tvProgressMsg: TextView
    private lateinit var seekRotate: SeekBar

    private lateinit var btnLangToggle: MaterialButton
    private lateinit var btnModeNoCrop: MaterialButton
    private lateinit var btnModeFree: MaterialButton
    private lateinit var btnModeAllSizes: MaterialButton
    private lateinit var btnPickGalleryEmpty: MaterialButton
    private lateinit var btnCaptureCameraEmpty: MaterialButton
    private lateinit var btnSaveJpg: TextView
    private lateinit var btnSavePng: TextView
    private lateinit var btnSavePdf: TextView

    private lateinit var chipCustom: Chip
    private lateinit var chipMobile: Chip
    private lateinit var chipTablet: Chip
    private lateinit var chipDesktop: Chip
    private lateinit var chipPassport: Chip
    private lateinit var chipSignature: Chip

    private lateinit var etWidth: EditText
    private lateinit var etHeight: EditText
    private lateinit var etDpi: EditText
    private lateinit var etTargetKb: EditText

    private var adView: AdView? = null

    private var rawSourceBitmap: Bitmap? = null
    private var rotatedBitmap: Bitmap? = null
    private var fgRemovedBitmap: Bitmap? = null
    private var bgPreviewImageView: ImageView? = null
    private var bgEditedBitmap: Bitmap? = null

    private var currentAngle = 0f
    private var currentZoom = 1.0f
    private var panX = 0f
    private var panY = 0f
    private var cropMode = 1 // 0 = No Crop, 1 = Free Crop, 2 = All Sizes
    private var selectedPreset = "mobile"

    private var useSecondaryLang = false
    private var secondaryLangCode = "hi"

    private var cameraImageUri: Uri? = null
    private var pendingSaveFormat: String? = null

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
                Toast.makeText(this, "Storage permission needed to save", Toast.LENGTH_SHORT).show()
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

        secondaryLangCode = prefs.getString("sec_lang", "hi") ?: "hi"
        useSecondaryLang = prefs.getBoolean("use_sec", false)

        bindViews()
        setupBannerAd()
        setupListeners()
        setupKeyboardScrollHelper()
        applyLanguage()
    }

    private fun bindViews() {
        cropImageView = findViewById(R.id.cropImageView)
        cropImageView.guidelines = CropImageView.Guidelines.ON

        flNoCropContainer = findViewById(R.id.flNoCropContainer)
        ivFullPreview = findViewById(R.id.ivFullPreview)
        layoutPlaceholder = findViewById(R.id.layoutPlaceholder)
        layoutAllSizesBar = findViewById(R.id.layoutAllSizesBar)
        layoutDimensions = findViewById(R.id.layoutDimensions)
        scrollControls = findViewById(R.id.scrollControls)
        progressOverlay = findViewById(R.id.progressOverlay)

        tvTitle = findViewById(R.id.tvTitle)
        tvBtnGallery = findViewById(R.id.tvBtnGallery)
        tvBtnCamera = findViewById(R.id.tvBtnCamera)
        tvBtnBgStudio = findViewById(R.id.tvBtnBgStudio)
        tvUploadHint = findViewById(R.id.tvUploadHint)
        tvUploadSub = findViewById(R.id.tvUploadSub)
        tvZoomVal = findViewById(R.id.tvZoomVal)
        tvAngleVal = findViewById(R.id.tvAngleVal)
        tvSizeInfo = findViewById(R.id.tvSizeInfo)
        tvDpiLabel = findViewById(R.id.tvDpiLabel)
        tvTargetKbLabel = findViewById(R.id.tvTargetKbLabel)
        tvProgressMsg = findViewById(R.id.tvProgressMsg)
        seekRotate = findViewById(R.id.seekRotate)

        btnLangToggle = findViewById(R.id.btnLangToggle)
        btnModeNoCrop = findViewById(R.id.btnModeNoCrop)
        btnModeFree = findViewById(R.id.btnModeFree)
        btnModeAllSizes = findViewById(R.id.btnModeAllSizes)
        btnPickGalleryEmpty = findViewById(R.id.btnPickGalleryEmpty)
        btnCaptureCameraEmpty = findViewById(R.id.btnCaptureCameraEmpty)
        btnSaveJpg = findViewById(R.id.btnSaveJpg)
        btnSavePng = findViewById(R.id.btnSavePng)
        btnSavePdf = findViewById(R.id.btnSavePdf)

        chipCustom = findViewById(R.id.chipCustom)
        chipMobile = findViewById(R.id.chipMobile)
        chipTablet = findViewById(R.id.chipTablet)
        chipDesktop = findViewById(R.id.chipDesktop)
        chipPassport = findViewById(R.id.chipPassport)
        chipSignature = findViewById(R.id.chipSignature)

        etWidth = findViewById(R.id.etWidth)
        etHeight = findViewById(R.id.etHeight)
        etDpi = findViewById(R.id.etDpi)
        etTargetKb = findViewById(R.id.etTargetKb)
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

        btnLangToggle.setOnClickListener {
            useSecondaryLang = !useSecondaryLang
            prefs.edit().putBoolean("use_sec", useSecondaryLang).apply()
            applyLanguage()
        }

        findViewById<View>(R.id.btnLangPick).setOnClickListener { showLanguagePickerDialog() }

        findViewById<View>(R.id.btnZoomIn).setOnClickListener {
            if (rawSourceBitmap == null) return@setOnClickListener
            currentZoom = (currentZoom + 0.25f).coerceAtMost(3.0f)
            applyPreviewZoom()
        }

        findViewById<View>(R.id.btnZoomOut).setOnClickListener {
            if (rawSourceBitmap == null) return@setOnClickListener
            currentZoom = (currentZoom - 0.25f).coerceAtLeast(0.5f)
            applyPreviewZoom()
        }

        tvZoomVal.setOnClickListener {
            currentZoom = 1.0f
            panX = 0f
            panY = 0f
            applyPreviewZoom()
        }

        // Drag to pan in No-Crop Zoom mode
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
                    ivFullPreview.rotation = delta
                    cropImageView.rotation = delta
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
                Toast.makeText(this, currentStrings().pickPhotoFirst, Toast.LENGTH_SHORT).show()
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
                cropMode = when (checkedId) {
                    R.id.btnModeNoCrop -> 0
                    R.id.btnModeAllSizes -> 2
                    else -> 1
                }
                updateModeVisibility()
            }

        chipCustom.setOnClickListener { selectPreset("custom", 0, 0) }
        chipMobile.setOnClickListener { selectPreset("mobile", 1080, 1920) }
        chipTablet.setOnClickListener { selectPreset("tablet", 1536, 2048) }
        chipDesktop.setOnClickListener { selectPreset("desktop", 1920, 1080) }
        chipPassport.setOnClickListener {
            etDpi.setText("300")
            selectPreset("passport", 413, 531)
        }
        chipSignature.setOnClickListener { selectPreset("signature", 300, 100) }

        val dimWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (cropMode == 2) applyCropperAspectRatio()
            }
        }
        etWidth.addTextChangedListener(dimWatcher)
        etHeight.addTextChangedListener(dimWatcher)

        findViewById<Chip>(R.id.chip20kb).setOnClickListener { etTargetKb.setText("20") }
        findViewById<Chip>(R.id.chip50kb).setOnClickListener { etTargetKb.setText("50") }
        findViewById<Chip>(R.id.chip100kb).setOnClickListener { etTargetKb.setText("100") }
        findViewById<Chip>(R.id.chip200kb).setOnClickListener { etTargetKb.setText("200") }

        btnSaveJpg.setOnClickListener { checkAndSave("JPG") }
        btnSavePng.setOnClickListener { checkAndSave("PNG") }
        btnSavePdf.setOnClickListener { checkAndSave("PDF") }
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

    private fun activeLangCode(): String = if (useSecondaryLang) secondaryLangCode else "en"
    private fun currentStrings(): AppStrings = AppLangs.get(activeLangCode())

    private fun applyLanguage() {
        val s = currentStrings()
        val code = activeLangCode()
        btnLangToggle.text = "EN ⇄ ${secondaryLangCode.uppercase()}"

        tvTitle.text = s.appTitle
        tvBtnGallery.text = s.gallery
        tvBtnCamera.text = s.camera
        tvBtnBgStudio.text = s.bgStudio
        tvUploadHint.text = s.uploadHint
        tvUploadSub.text = s.uploadSub
        btnPickGalleryEmpty.text = s.gallery
        btnCaptureCameraEmpty.text = s.camera

        btnModeNoCrop.text = s.noCrop
        btnModeFree.text = s.freeCrop
        btnModeAllSizes.text = s.allSizes

        chipCustom.text = s.presetCustom
        chipMobile.text = s.presetMobile
        chipTablet.text = s.presetTablet
        chipDesktop.text = s.presetDesktop
        chipPassport.text = s.presetPassport
        chipSignature.text = s.presetSignature

        etWidth.hint = s.widthHint
        etHeight.hint = s.heightHint
        tvDpiLabel.text = "${s.dpiLabel}:"
        tvTargetKbLabel.text = "${s.targetKb}:"
        btnSaveJpg.text = s.saveJpg
        btnSavePng.text = when (code) {
            "hi" -> "PNG सेव"
            "bn" -> "PNG সেভ"
            "mr" -> "PNG सेव्ह"
            "te" -> "PNG సేవ్"
            "ta" -> "PNG சேமி"
            "gu" -> "PNG સેવ"
            "pa" -> "PNG ਸੇਵ"
            "es" -> "Guardar PNG"
            "fr" -> "Enreg. PNG"
            else -> "Save PNG"
        }
        btnSavePdf.text = s.savePdf
        updateSizeInfoText()
    }

    private fun showLanguagePickerDialog() {
        val names = AppLangs.secondaryList.map { it.name }.toTypedArray()
        val currentIndex = AppLangs.secondaryList.indexOfFirst { it.code == secondaryLangCode }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(currentStrings().pickLangTitle)
            .setSingleChoiceItems(names, currentIndex) { dialog, which ->
                secondaryLangCode = AppLangs.secondaryList[which].code
                useSecondaryLang = true
                prefs.edit()
                    .putString("sec_lang", secondaryLangCode)
                    .putBoolean("use_sec", true)
                    .apply()
                applyLanguage()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun selectPreset(key: String, w: Int, h: Int) {
        selectedPreset = key
        if (w > 0 && h > 0) {
            etWidth.setText(w.toString())
            etHeight.setText(h.toString())
        }
        updateSizeInfoText()
        applyCropperAspectRatio()
    }

    private fun updateSizeInfoText() {
        val s = currentStrings()
        tvSizeInfo.text = when (selectedPreset) {
            "mobile" -> s.infoMobile
            "tablet" -> s.infoTablet
            "desktop" -> s.infoDesktop
            "passport" -> s.infoPassport
            "signature" -> s.infoSignature
            else -> s.infoCustom
        }
    }

    private fun updateModeVisibility() {
        val hasPhoto = rawSourceBitmap != null
        layoutAllSizesBar.visibility = if (cropMode == 2) View.VISIBLE else View.GONE
        tvSizeInfo.visibility = if (cropMode == 2) View.VISIBLE else View.GONE
        layoutDimensions.visibility = if (cropMode == 2 || cropMode == 0) View.VISIBLE else View.GONE

        if (cropMode == 2) updateSizeInfoText()

        if (!hasPhoto) {
            layoutPlaceholder.visibility = View.VISIBLE
            cropImageView.visibility = View.GONE
            flNoCropContainer.visibility = View.GONE
            return
        }

        layoutPlaceholder.visibility = View.GONE
        if (cropMode == 0) {
            cropImageView.visibility = View.GONE
            flNoCropContainer.visibility = View.VISIBLE
        } else {
            flNoCropContainer.visibility = View.GONE
            cropImageView.visibility = View.VISIBLE
            if (cropMode == 1) {
                cropImageView.setFixedAspectRatio(false)
            } else {
                applyCropperAspectRatio()
            }
        }
        applyPreviewZoom()
    }

    private fun applyPreviewZoom() {
        tvZoomVal.text = "${(currentZoom * 100).toInt()}%"
        if (cropMode == 0) {
            ivFullPreview.scaleX = currentZoom
            ivFullPreview.scaleY = currentZoom
            ivFullPreview.translationX = panX
            ivFullPreview.translationY = panY
        } else {
            cropImageView.scaleX = currentZoom
            cropImageView.scaleY = currentZoom
        }
    }

    private fun applyCropperAspectRatio() {
        val w = etWidth.text.toString().toIntOrNull() ?: 0
        val h = etHeight.text.toString().toIntOrNull() ?: 0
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
        tvProgressMsg.text = currentStrings().processing
        progressOverlay.visibility = View.VISIBLE
        Thread {
            val bmp = decodeScaledBitmapFromUri(uri, 2200)
            runOnUiThread {
                progressOverlay.visibility = View.GONE
                if (bmp == null) {
                    Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                rawSourceBitmap = bmp
                rotatedBitmap = bmp
                currentAngle = 0f
                currentZoom = 1.0f
                panX = 0f
                panY = 0f
                seekRotate.progress = 180
                tvAngleVal.text = "0°"
                if (cropMode == 0) {
                    etWidth.setText(bmp.width.toString())
                    etHeight.setText(bmp.height.toString())
                }
                refreshImageViews(bmp)
                updateModeVisibility()
            }
        }.start()
    }

    private fun refreshImageViews(bmp: Bitmap) {
        ivFullPreview.rotation = 0f
        cropImageView.rotation = 0f
        ivFullPreview.setImageBitmap(bmp)
        cropImageView.setImageBitmap(bmp)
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
        val src = rotatedBitmap ?: rawSourceBitmap
        if (src == null) {
            Toast.makeText(this, currentStrings().pickPhotoFirst, Toast.LENGTH_SHORT).show()
            return
        }
        tvProgressMsg.text = currentStrings().removingBg
        progressOverlay.visibility = View.VISIBLE

        val inputBmp = scaleDownIfNeeded(src, 1400)
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        val inputImage = InputImage.fromBitmap(inputBmp, 0)

        segmenter.process(inputImage)
            .addOnSuccessListener { result ->
                progressOverlay.visibility = View.GONE
                val fg = result.foregroundBitmap
                if (fg == null) {
                    Toast.makeText(this, "Subject not found clearly", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }
                fgRemovedBitmap = fg
                bgEditedBitmap = fg
                showBackgroundStudioDialog(fg)
            }
            .addOnFailureListener { e ->
                progressOverlay.visibility = View.GONE
                Toast.makeText(this, "BG Remove error (check internet 1st time): ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun showBackgroundStudioDialog(fg: Bitmap) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 24, 36, 12)
        }
        val preview = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 460)
            setBackgroundColor(Color.parseColor("#E2E8F0"))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(fg)
        }
        bgPreviewImageView = preview
        container.addView(preview)

        val optionsLabel = arrayOf(
            "Transparent (Best for PNG)",
            "White Background",
            "Passport Blue",
            "Sky Blue",
            "Studio Red",
            "Black Background",
            "Gradient: Sunset",
            "Gradient: Ocean",
            "Gradient: Royal Purple",
            "Pick Photo from Gallery"
        )

        AlertDialog.Builder(this)
            .setTitle("Background Studio (AI)")
            .setView(container)
            .setItems(optionsLabel) { _, which ->
                when (which) {
                    0 -> bgEditedBitmap = fg
                    1 -> bgEditedBitmap = compositeSolid(fg, Color.WHITE)
                    2 -> bgEditedBitmap = compositeSolid(fg, Color.parseColor("#1D4ED8"))
                    3 -> bgEditedBitmap = compositeSolid(fg, Color.parseColor("#38BDF8"))
                    4 -> bgEditedBitmap = compositeSolid(fg, Color.parseColor("#DC2626"))
                    5 -> bgEditedBitmap = compositeSolid(fg, Color.parseColor("#111827"))
                    6 -> bgEditedBitmap = compositeGradient(fg, Color.parseColor("#FF7E5F"), Color.parseColor("#FEB47B"))
                    7 -> bgEditedBitmap = compositeGradient(fg, Color.parseColor("#2193B0"), Color.parseColor("#6DD5ED"))
                    8 -> bgEditedBitmap = compositeGradient(fg, Color.parseColor("#6A11CB"), Color.parseColor("#2575FC"))
                    9 -> {
                        pickBgPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        return@setItems
                    }
                }
                bgEditedBitmap?.let { applyNewBgToEditor(it) }
            }
            .setPositiveButton("Use This") { _, _ ->
                bgEditedBitmap?.let { applyNewBgToEditor(it) }
            }
            .setNegativeButton("Cancel", null)
            .show()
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
                runOnUiThread { applyNewBgToEditor(out) }
            }
        }.start()
    }

    private fun applyNewBgToEditor(bmp: Bitmap) {
        rawSourceBitmap = bmp
        rotatedBitmap = bmp
        currentAngle = 0f
        seekRotate.progress = 180
        tvAngleVal.text = "0°"
        refreshImageViews(bmp)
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
            Toast.makeText(this, currentStrings().pickPhotoFirst, Toast.LENGTH_SHORT).show()
            return
        }
        val targetKb = etTargetKb.text.toString().toIntOrNull() ?: 0
        if (targetKb < 5) {
            Toast.makeText(this, "Enter Target KB (min 5)", Toast.LENGTH_SHORT).show()
            return
        }
        if (cropMode == 2) {
            val w = etWidth.text.toString().toIntOrNull() ?: 0
            val h = etHeight.text.toString().toIntOrNull() ?: 0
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
        val workBitmap: Bitmap? = if (cropMode == 0) {
            rotatedBitmap ?: rawSourceBitmap
        } else {
            cropImageView.getCroppedImage()
        }
        if (workBitmap == null) {
            Toast.makeText(this, "Please wait for image to load", Toast.LENGTH_SHORT).show()
            return
        }

        val targetKb = etTargetKb.text.toString().toIntOrNull() ?: 50
        val targetBytes = targetKb * 1024L
        val dpi = (etDpi.text.toString().toIntOrNull() ?: 300).coerceIn(72, 1200)
        val reqW = etWidth.text.toString().toIntOrNull() ?: 0
        val reqH = etHeight.text.toString().toIntOrNull() ?: 0
        val lockExactSize = (cropMode == 2 && reqW > 0 && reqH > 0) || (cropMode == 0 && reqW > 0 && reqH > 0)

        tvProgressMsg.text = currentStrings().processing
        progressOverlay.visibility = View.VISIBLE

        Thread {
            try {
                val sizedBitmap = if (lockExactSize) {
                    Bitmap.createScaledBitmap(workBitmap, reqW.coerceAtMost(4096), reqH.coerceAtMost(4096), true)
                } else {
                    workBitmap
                }

                val outBytes: ByteArray
                val mimeType: String
                val savedUri: Uri?
                val fileName: String

                when (format) {
                    "JPG" -> {
                        val opaque = ensureOpaqueWhite(sizedBitmap)
                        val rawJpg = compressToJpgBytes(opaque, targetBytes, allowDownscale = !lockExactSize)
                        outBytes = applyDpiToJpg(rawJpg, dpi, targetBytes)
                        mimeType = "image/jpeg"
                        fileName = "Photo_${System.currentTimeMillis()}.jpg"
                        savedUri = saveBytesToPictures(fileName, mimeType, outBytes)
                    }
                    "PNG" -> {
                        outBytes = compressToPngBytes(sizedBitmap, targetBytes, allowDownscale = !lockExactSize)
                        mimeType = "image/png"
                        fileName = "Photo_${System.currentTimeMillis()}.png"
                        savedUri = saveBytesToPictures(fileName, mimeType, outBytes)
                    }
                    else -> {
                        val opaque = ensureOpaqueWhite(sizedBitmap)
                        outBytes = compressToPdfBytes(opaque, targetBytes, dpi)
                        mimeType = "application/pdf"
                        fileName = "Photo_${System.currentTimeMillis()}.pdf"
                        savedUri = saveBytesToDownloads(fileName, mimeType, outBytes)
                    }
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
                if (data.size <= maxBytes) {
                    stepBest = data
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }
            if (stepBest != null) return stepBest
            val fallback = ByteArrayOutputStream()
            current.compress(Bitmap.CompressFormat.JPEG, 5, fallback)
            best = fallback.toByteArray()
            if (best.size <= maxBytes) return best
            if (!allowDownscale && step >= 2) break
            val nw = (current.width * 0.8f).toInt().coerceAtLeast(60)
            val nh = (current.height * 0.8f).toInt().coerceAtLeast(60)
            if (nw == current.width && nh == current.height) break
            current = Bitmap.createScaledBitmap(current, nw, nh, true)
        }
        return best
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
            if (withExif.size <= maxBytes) withExif else patched
        } catch (_: Exception) {
            patched
        }
    }

    private fun compressToPngBytes(bitmap: Bitmap, maxBytes: Long, allowDownscale: Boolean): ByteArray {
        var current = bitmap
        var lastBytes = ByteArray(0)
        for (step in 0..8) {
            val baos = ByteArrayOutputStream()
            current.compress(Bitmap.CompressFormat.PNG, 100, baos)
            lastBytes = baos.toByteArray()
            if (lastBytes.size <= maxBytes || !allowDownscale) return lastBytes
            val nw = (current.width * 0.8f).toInt().coerceAtLeast(60)
            val nh = (current.height * 0.8f).toInt().coerceAtLeast(60)
            if (nw == current.width && nh == current.height) break
            current = Bitmap.createScaledBitmap(current, nw, nh, true)
        }
        return lastBytes
    }

    private fun compressToPdfBytes(bitmap: Bitmap, maxBytes: Long, dpi: Int): ByteArray {
        var current = scaleDownIfNeeded(bitmap, 1600)
        val pageW = ((bitmap.width * 72f) / dpi).toInt().coerceIn(200, 1200)
        val pageH = ((pageW.toFloat() * bitmap.height) / bitmap.width).toInt().coerceAtLeast(100)
        var lastBytes = ByteArray(0)

        for (step in 0..12) {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = doc.startPage(pageInfo)
            page.canvas.drawBitmap(current, null, Rect(0, 0, pageW, pageH), Paint(Paint.FILTER_BITMAP_FLAG))
            doc.finishPage(page)
            val baos = ByteArrayOutputStream()
            doc.writeTo(baos)
            doc.close()
            lastBytes = baos.toByteArray()
            if (lastBytes.size <= maxBytes) return lastBytes
            val nw = (current.width * 0.78f).toInt().coerceAtLeast(60)
            val nh = (current.height * 0.78f).toInt().coerceAtLeast(60)
            if (nw == current.width && nh == current.height) break
            current = Bitmap.createScaledBitmap(current, nw, nh, true)
        }
        return lastBytes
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
        adView?.destroy()
        super.onDestroy()
    }
}
