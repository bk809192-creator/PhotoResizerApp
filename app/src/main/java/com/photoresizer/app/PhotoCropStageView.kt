package com.photoresizer.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.hypot
import kotlin.math.roundToInt

class PhotoCropStageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var onZoomChanged: ((Int) -> Unit)? = null
    var onCropBoxChanged: ((Int, Int) -> Unit)? = null

    private var bitmap: Bitmap? = null
    private var baseScale = 1f
    private var zoomPct = 100
    private var pinchZoomFloat = 100f
    private var angleDeg = 0f
    private var panX = 0f
    private var panY = 0f

    private val cropRect = RectF()
    private var hasInitialized = false

    private val photoMatrix = Matrix()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val maskPaint = Paint().apply { color = Color.parseColor("#440F172A") }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * resources.displayMetrics.density
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#662563EB")
        style = Paint.Style.STROKE
        strokeWidth = 1f * resources.displayMetrics.density
    }
    private val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E40AF")
        style = Paint.Style.FILL
    }
    private val handleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2f * resources.displayMetrics.density
    }

    private val dp = resources.displayMetrics.density
    private val pad = 20f * dp
    private val handleRadius = 8f * dp
    private val touchSlop = 28f * dp
    private val minBoxSize = 48f * dp

    private var activeHandle = -1
    private var isPanning = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            pinchZoomFloat = zoomPct.toFloat()
            activeHandle = -1
            isPanning = false
            return bitmap != null
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            if (bitmap == null) return false
            pinchZoomFloat = (pinchZoomFloat * detector.scaleFactor).coerceIn(1f, 500f)
            val next = pinchZoomFloat.roundToInt().coerceIn(1, 500)
            if (next != zoomPct) {
                zoomPct = next
                invalidate()
                onZoomChanged?.invoke(zoomPct)
                notifyCropSize()
            }
            return true
        }
    })

    private fun safeClamp(v: Float, minVal: Float, maxVal: Float): Float {
        return if (maxVal <= minVal) (minVal + maxVal) * 0.5f else v.coerceIn(minVal, maxVal)
    }

    fun setPhoto(bmp: Bitmap?, resetTransform: Boolean = true) {
        bitmap = bmp
        if (resetTransform) {
            zoomPct = 100
            angleDeg = 0f
            panX = 0f
            panY = 0f
            hasInitialized = false
        }
        if (width > 0 && height > 0 && bmp != null) {
            initLayout(bmp)
        }
        invalidate()
    }

    fun hasPhoto(): Boolean = bitmap != null
    fun getZoomPercent(): Int = zoomPct

    fun setZoomPercent(pct: Int) {
        zoomPct = pct.coerceIn(1, 500)
        invalidate()
        notifyCropSize()
    }

    fun setRotationAngle(deg: Float) {
        angleDeg = deg
        invalidate()
    }

    fun setTargetBoxRatio(reqW: Int, reqH: Int) {
        val bmp = bitmap ?: return
        if (width <= 0 || height <= 0 || reqW <= 0 || reqH <= 0) return
        if (!hasInitialized) initLayout(bmp)

        val maxW = (width - pad * 2f).coerceAtLeast(minBoxSize)
        val maxH = (height - pad * 2f).coerceAtLeast(minBoxSize)
        val rawRatio = reqW.toDouble() / reqH.toDouble()
        val ratio = rawRatio.coerceIn(0.05, 20.0).toFloat()

        val dispW = bmp.width * baseScale * (zoomPct / 100f)
        val refW = safeClamp(dispW, minBoxSize, maxW)

        var newW = refW
        var newH = newW / ratio
        if (newH > maxH) {
            newH = maxH
            newW = newH * ratio
        }
        if (newW > maxW) {
            newW = maxW
            newH = newW / ratio
        }
        if (newW < minBoxSize) {
            newW = minBoxSize
            newH = safeClamp(newW / ratio, minBoxSize, maxH)
        }
        if (newH < minBoxSize) {
            newH = minBoxSize
            newW = safeClamp(newH * ratio, minBoxSize, maxW)
        }

        val cx = safeClamp(cropRect.centerX(), pad + newW / 2f, width - pad - newW / 2f)
        val cy = safeClamp(cropRect.centerY(), pad + newH / 2f, height - pad - newH / 2f)
        cropRect.set(cx - newW / 2f, cy - newH / 2f, cx + newW / 2f, cy + newH / 2f)
        invalidate()
    }

    fun getCurrentCropPixelSize(): Pair<Int, Int> {
        val bmp = bitmap ?: return Pair(0, 0)
        if (!hasInitialized || cropRect.isEmpty) return Pair(bmp.width, bmp.height)
        val totalScale = (baseScale * (zoomPct / 100f)).coerceAtLeast(0.001f)
        val pxW = (cropRect.width() / totalScale).roundToInt().coerceAtLeast(1)
        val pxH = (cropRect.height() / totalScale).roundToInt().coerceAtLeast(1)
        return Pair(pxW, pxH)
    }

    fun exportCroppedBitmap(exactOutW: Int = 0, exactOutH: Int = 0): Bitmap? {
        val bmp = bitmap ?: return null
        if (!hasInitialized || cropRect.isEmpty) return bmp

        val totalScale = (baseScale * (zoomPct / 100f)).coerceAtLeast(0.001f)
        val naturalW = (cropRect.width() / totalScale).roundToInt().coerceIn(20, 4096)
        val naturalH = (cropRect.height() / totalScale).roundToInt().coerceIn(20, 4096)

        val outW = if (exactOutW > 0) exactOutW.coerceIn(20, 4096) else naturalW
        val outH = if (exactOutH > 0) exactOutH.coerceIn(20, 4096) else naturalH

        updatePhotoMatrix()
        val exportMatrix = Matrix(photoMatrix)
        exportMatrix.postTranslate(-cropRect.left, -cropRect.top)
        exportMatrix.postScale(
            outW.toFloat() / cropRect.width().coerceAtLeast(1f),
            outH.toFloat() / cropRect.height().coerceAtLeast(1f)
        )

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bmp, exportMatrix, bitmapPaint)
        return out
    }

    private fun initLayout(bmp: Bitmap) {
        val availW = (width - pad * 2f).coerceAtLeast(40f)
        val availH = (height - pad * 2f).coerceAtLeast(40f)
        baseScale = minOf(availW / bmp.width, availH / bmp.height)
        val dw = bmp.width * baseScale
        val dh = bmp.height * baseScale
        val left = (width - dw) / 2f
        val top = (height - dh) / 2f
        cropRect.set(left, top, left + dw, top + dh)
        hasInitialized = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val bmp = bitmap
        if (w > 0 && h > 0 && bmp != null && !hasInitialized) {
            initLayout(bmp)
            notifyCropSize()
        }
    }

    private fun updatePhotoMatrix() {
        val bmp = bitmap ?: return
        val s = baseScale * (zoomPct / 100f)
        photoMatrix.reset()
        photoMatrix.postTranslate(-bmp.width / 2f, -bmp.height / 2f)
        photoMatrix.postRotate(angleDeg)
        photoMatrix.postScale(s, s)
        photoMatrix.postTranslate(width / 2f + panX, height / 2f + panY)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)
        val bmp = bitmap ?: return
        if (!hasInitialized) initLayout(bmp)

        updatePhotoMatrix()
        canvas.drawBitmap(bmp, photoMatrix, bitmapPaint)

        canvas.drawRect(0f, 0f, width.toFloat(), cropRect.top, maskPaint)
        canvas.drawRect(0f, cropRect.bottom, width.toFloat(), height.toFloat(), maskPaint)
        canvas.drawRect(0f, cropRect.top, cropRect.left, cropRect.bottom, maskPaint)
        canvas.drawRect(cropRect.right, cropRect.top, width.toFloat(), cropRect.bottom, maskPaint)

        val thirdW = cropRect.width() / 3f
        val thirdH = cropRect.height() / 3f
        for (i in 1..2) {
            canvas.drawLine(cropRect.left + thirdW * i, cropRect.top, cropRect.left + thirdW * i, cropRect.bottom, gridPaint)
            canvas.drawLine(cropRect.left, cropRect.top + thirdH * i, cropRect.right, cropRect.top + thirdH * i, gridPaint)
        }

        canvas.drawRect(cropRect, borderPaint)

        val cx = cropRect.centerX()
        val cy = cropRect.centerY()
        val pts = arrayOf(
            cropRect.left to cropRect.top,
            cropRect.right to cropRect.top,
            cropRect.left to cropRect.bottom,
            cropRect.right to cropRect.bottom,
            cx to cropRect.top,
            cx to cropRect.bottom,
            cropRect.left to cy,
            cropRect.right to cy
        )
        for ((hx, hy) in pts) {
            canvas.drawCircle(hx, hy, handleRadius, handleFillPaint)
            canvas.drawCircle(hx, hy, handleRadius, handleStrokePaint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (bitmap == null) return false
        scaleDetector.onTouchEvent(event)

        if (event.pointerCount >= 2 || scaleDetector.isInProgress) {
            activeHandle = -1
            isPanning = false
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                activeHandle = findHitHandle(event.x, event.y)
                isPanning = (activeHandle == -1)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y

                if (activeHandle != -1) {
                    resizeCropRect(activeHandle, dx, dy)
                    invalidate()
                    notifyCropSize()
                } else if (isPanning) {
                    panX += dx
                    panY += dy
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activeHandle = -1
                isPanning = false
            }
        }
        return true
    }

    private fun findHitHandle(x: Float, y: Float): Int {
        val cx = cropRect.centerX()
        val cy = cropRect.centerY()
        val pts = arrayOf(
            cropRect.left to cropRect.top,
            cropRect.right to cropRect.top,
            cropRect.left to cropRect.bottom,
            cropRect.right to cropRect.bottom,
            cx to cropRect.top,
            cx to cropRect.bottom,
            cropRect.left to cy,
            cropRect.right to cy
        )
        var bestIdx = -1
        var bestDist = touchSlop
        for (i in pts.indices) {
            val d = hypot(x - pts[i].first, y - pts[i].second)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun resizeCropRect(handle: Int, dx: Float, dy: Float) {
        val minL = pad
        val minT = pad
        val maxR = (width - pad).coerceAtLeast(pad + minBoxSize)
        val maxB = (height - pad).coerceAtLeast(pad + minBoxSize)

        if (handle == 0 || handle == 2 || handle == 6) {
            val upper = (cropRect.right - minBoxSize).coerceAtLeast(minL)
            cropRect.left = safeClamp(cropRect.left + dx, minL, upper)
        }
        if (handle == 1 || handle == 3 || handle == 7) {
            val lower = (cropRect.left + minBoxSize).coerceAtMost(maxR)
            cropRect.right = safeClamp(cropRect.right + dx, lower, maxR)
        }
        if (handle == 0 || handle == 1 || handle == 4) {
            val upper = (cropRect.bottom - minBoxSize).coerceAtLeast(minT)
            cropRect.top = safeClamp(cropRect.top + dy, minT, upper)
        }
        if (handle == 2 || handle == 3 || handle == 5) {
            val lower = (cropRect.top + minBoxSize).coerceAtMost(maxB)
            cropRect.bottom = safeClamp(cropRect.bottom + dy, lower, maxB)
        }
    }

    private fun notifyCropSize() {
        val (w, h) = getCurrentCropPixelSize()
        if (w > 0 && h > 0) onCropBoxChanged?.invoke(w, h)
    }
}
