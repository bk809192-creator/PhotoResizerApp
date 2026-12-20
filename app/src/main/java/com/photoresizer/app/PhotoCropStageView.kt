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
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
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

    private var showCropBox = false
    private var lockOriginalAspect = true
    private val cropRect = RectF()
    private var hasInitialized = false

    private val photoMatrix = Matrix()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val maskPaint = Paint().apply { color = Color.parseColor("#550F172A") }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * resources.displayMetrics.density
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1f * resources.displayMetrics.density
    }
    private val cornerOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 5.5f * resources.displayMetrics.density
    }
    private val cornerInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E40AF")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.2f * resources.displayMetrics.density
    }

    private val dp = resources.displayMetrics.density
    private val pad = 16f * dp
    private val cornerArm = 20f * dp
    private val touchSlop = 32f * dp
    private val minBoxSize = 44f * dp

    private var activeHandle = -1
    private var isMovingBox = false
    private var isPanning = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            pinchZoomFloat = zoomPct.toFloat()
            activeHandle = -1
            isMovingBox = false
            isPanning = false
            return bitmap != null
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            if (bitmap == null) return false
            val amplifiedFactor = detector.scaleFactor.toDouble().pow(2.6).toFloat()
            pinchZoomFloat = (pinchZoomFloat * amplifiedFactor).coerceIn(1f, 500f)
            val next = pinchZoomFloat.roundToInt().coerceIn(1, 500)
            if (next != zoomPct) {
                zoomPct = next
                if (zoomPct <= 100) {
                    panX = 0f
                    panY = 0f
                } else {
                    clampPan()
                }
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
            showCropBox = false
            hasInitialized = false
        }
        if (width > 0 && height > 0 && bmp != null) {
            initLayout(bmp)
        }
        invalidate()
    }

    fun setLockOriginalAspect(lock: Boolean) {
        lockOriginalAspect = lock
    }

    fun setShowCropBox(show: Boolean) {
        if (showCropBox != show) {
            showCropBox = show
            if (show && bitmap != null && width > 0 && height > 0) {
                if (!hasInitialized) initLayout(bitmap!!)
                cropRect.set(getPhotoDisplayBounds())
            }
            invalidate()
            notifyCropSize()
        }
    }

    fun isCropBoxVisible(): Boolean = showCropBox
    fun hasPhoto(): Boolean = bitmap != null
    fun getZoomPercent(): Int = zoomPct

    fun setZoomPercent(pct: Int) {
        zoomPct = pct.coerceIn(1, 500)
        if (zoomPct <= 100) {
            panX = 0f
            panY = 0f
        } else {
            clampPan()
        }
        invalidate()
        notifyCropSize()
    }

    fun setRotationAngle(deg: Float) {
        angleDeg = deg
        invalidate()
    }

    fun hasCustomCropDragged(): Boolean {
        if (!showCropBox || !hasInitialized) return false
        val bounds = getPhotoDisplayBounds()
        return abs(cropRect.left - bounds.left) > 4f ||
            abs(cropRect.top - bounds.top) > 4f ||
            abs(cropRect.right - bounds.right) > 4f ||
            abs(cropRect.bottom - bounds.bottom) > 4f
    }

    fun getCurrentCropPixelSize(): Pair<Int, Int> {
        val bmp = bitmap ?: return Pair(0, 0)
        if (!showCropBox || !hasInitialized || cropRect.isEmpty) {
            return Pair(bmp.width, bmp.height)
        }
        val totalScale = (baseScale * (zoomPct / 100f)).coerceAtLeast(0.001f)
        val pxW = (cropRect.width() / totalScale).roundToInt().coerceAtLeast(1)
        val pxH = (cropRect.height() / totalScale).roundToInt().coerceAtLeast(1)
        return Pair(pxW, pxH)
    }

    fun exportCroppedBitmap(exactOutW: Int = 0, exactOutH: Int = 0): Bitmap? {
        val bmp = bitmap ?: return null
        if (!hasInitialized) return bmp

        val activeRect = if (showCropBox && !cropRect.isEmpty) {
            cropRect
        } else {
            val dw = bmp.width * baseScale
            val dh = bmp.height * baseScale
            RectF((width - dw) / 2f, (height - dh) / 2f, (width + dw) / 2f, (height + dh) / 2f)
        }

        val totalScale = (baseScale * (zoomPct / 100f)).coerceAtLeast(0.001f)
        val naturalW = (activeRect.width() / totalScale).roundToInt().coerceIn(20, 4096)
        val naturalH = (activeRect.height() / totalScale).roundToInt().coerceIn(20, 4096)

        val outW = if (exactOutW > 0) exactOutW.coerceIn(20, 4096) else naturalW
        val outH = if (exactOutH > 0) exactOutH.coerceIn(20, 4096) else naturalH

        updatePhotoMatrix()
        val exportMatrix = Matrix(photoMatrix)
        exportMatrix.postTranslate(-activeRect.left, -activeRect.top)

        val sx = outW.toFloat() / activeRect.width().coerceAtLeast(1f)
        val sy = outH.toFloat() / activeRect.height().coerceAtLeast(1f)

        if (lockOriginalAspect && exactOutW > 0 && exactOutH > 0) {
            val uniform = minOf(sx, sy)
            val drawnW = activeRect.width() * uniform
            val drawnH = activeRect.height() * uniform
            exportMatrix.postScale(uniform, uniform)
            exportMatrix.postTranslate((outW - drawnW) / 2f, (outH - drawnH) / 2f)
        } else {
            exportMatrix.postScale(sx, sy)
        }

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
        panX = 0f
        panY = 0f
        updatePhotoMatrix()
        cropRect.set(getPhotoDisplayBounds())
        hasInitialized = true
    }

    private fun clampPan() {
        val bmp = bitmap ?: return
        val extraScale = ((zoomPct / 100f) - 1f).coerceAtLeast(0f)
        val maxPanX = (bmp.width * baseScale * extraScale) / 2f + 24f * dp
        val maxPanY = (bmp.height * baseScale * extraScale) / 2f + 24f * dp
        panX = safeClamp(panX, -maxPanX, maxPanX)
        panY = safeClamp(panY, -maxPanY, maxPanY)
    }

    private fun getPhotoDisplayBounds(): RectF {
        val bmp = bitmap ?: return RectF(pad, pad, width - pad, height - pad)
        updatePhotoMatrix()
        val mapped = RectF()
        photoMatrix.mapRect(mapped, RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()))
        val stageRect = RectF(pad, pad, (width - pad).coerceAtLeast(pad + minBoxSize), (height - pad).coerceAtLeast(pad + minBoxSize))
        if (!mapped.intersect(stageRect)) {
            return stageRect
        }
        if (mapped.width() < minBoxSize) {
            val cx = mapped.centerX()
            mapped.left = safeClamp(cx - minBoxSize / 2f, stageRect.left, stageRect.right - minBoxSize)
            mapped.right = mapped.left + minBoxSize
        }
        if (mapped.height() < minBoxSize) {
            val cy = mapped.centerY()
            mapped.top = safeClamp(cy - minBoxSize / 2f, stageRect.top, stageRect.bottom - minBoxSize)
            mapped.bottom = mapped.top + minBoxSize
        }
        return mapped
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val bmp = bitmap ?: return
        if (w <= 0 || h <= 0) return
        if (!hasInitialized) {
            initLayout(bmp)
            notifyCropSize()
        } else if (oldh > 0 && h != oldh) {
            cropRect.offset(0f, (h - oldh) / 2f)
            val maxW = (w - pad * 2f).coerceAtLeast(minBoxSize)
            val maxH = (h - pad * 2f).coerceAtLeast(minBoxSize)
            val cw = cropRect.width().coerceIn(minBoxSize, maxW)
            val ch = cropRect.height().coerceIn(minBoxSize, maxH)
            val cx = safeClamp(cropRect.centerX(), pad + cw / 2f, w - pad - cw / 2f)
            val cy = safeClamp(cropRect.centerY(), pad + ch / 2f, h - pad - ch / 2f)
            cropRect.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f)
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

        if (!showCropBox) return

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

        val arm = minOf(cornerArm, cropRect.width() * 0.35f, cropRect.height() * 0.35f)
        val l = cropRect.left
        val t = cropRect.top
        val r = cropRect.right
        val b = cropRect.bottom

        for (p in arrayOf(cornerOuterPaint, cornerInnerPaint)) {
            canvas.drawLine(l, t, l + arm, t, p)
            canvas.drawLine(l, t, l, t + arm, p)
            canvas.drawLine(r - arm, t, r, t, p)
            canvas.drawLine(r, t, r, t + arm, p)
            canvas.drawLine(l, b - arm, l, b, p)
            canvas.drawLine(l, b, l + arm, b, p)
            canvas.drawLine(r - arm, b, r, b, p)
            canvas.drawLine(r, b - arm, r, b, p)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (bitmap == null) return false
        scaleDetector.onTouchEvent(event)

        if (event.pointerCount >= 2 || scaleDetector.isInProgress) {
            activeHandle = -1
            isMovingBox = false
            isPanning = false
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                activeHandle = if (showCropBox) findHitCorner(event.x, event.y) else -1
                isMovingBox = (showCropBox && activeHandle == -1 && cropRect.contains(event.x, event.y))
                isPanning = (activeHandle == -1 && !isMovingBox && zoomPct > 100)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y

                if (activeHandle != -1 && showCropBox) {
                    resizeCropRect(activeHandle, dx, dy)
                    invalidate()
                    notifyCropSize()
                } else if (isMovingBox && showCropBox) {
                    moveCropRect(dx, dy)
                    invalidate()
                } else if (isPanning && zoomPct > 100) {
                    panX += dx
                    panY += dy
                    clampPan()
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activeHandle = -1
                isMovingBox = false
                isPanning = false
            }
        }
        return true
    }

    private fun moveCropRect(dx: Float, dy: Float) {
        val photoBounds = getPhotoDisplayBounds()
        val stageBounds = RectF(pad, pad, (width - pad).coerceAtLeast(pad + minBoxSize), (height - pad).coerceAtLeast(pad + minBoxSize))
        val w = cropRect.width()
        val h = cropRect.height()
        val bounds = if (w <= photoBounds.width() + 2f && h <= photoBounds.height() + 2f) photoBounds else stageBounds

        val maxLeft = (bounds.right - w).coerceAtLeast(bounds.left)
        val maxTop = (bounds.bottom - h).coerceAtLeast(bounds.top)
        val newLeft = safeClamp(cropRect.left + dx, bounds.left, maxLeft)
        val newTop = safeClamp(cropRect.top + dy, bounds.top, maxTop)
        cropRect.set(newLeft, newTop, (newLeft + w).coerceAtMost(bounds.right), (newTop + h).coerceAtMost(bounds.bottom))
    }

    private fun findHitCorner(x: Float, y: Float): Int {
        val pts = arrayOf(
            cropRect.left to cropRect.top,
            cropRect.right to cropRect.top,
            cropRect.left to cropRect.bottom,
            cropRect.right to cropRect.bottom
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
        val b = getPhotoDisplayBounds()
        val bmp = bitmap
        if (!lockOriginalAspect || bmp == null) {
            if (handle == 0 || handle == 2) {
                val upper = (cropRect.right - minBoxSize).coerceAtLeast(b.left)
                cropRect.left = safeClamp(cropRect.left + dx, b.left, upper)
            }
            if (handle == 1 || handle == 3) {
                val lower = (cropRect.left + minBoxSize).coerceAtMost(b.right)
                cropRect.right = safeClamp(cropRect.right + dx, lower, b.right)
            }
            if (handle == 0 || handle == 1) {
                val upper = (cropRect.bottom - minBoxSize).coerceAtLeast(b.top)
                cropRect.top = safeClamp(cropRect.top + dy, b.top, upper)
            }
            if (handle == 2 || handle == 3) {
                val lower = (cropRect.top + minBoxSize).coerceAtMost(b.bottom)
                cropRect.bottom = safeClamp(cropRect.bottom + dy, lower, b.bottom)
            }
            return
        }

        val isQuarterTurn = (abs(angleDeg.roundToInt()) % 180) in 45..135
        val ratio = if (isQuarterTurn) {
            bmp.height.toFloat() / bmp.width.toFloat()
        } else {
            bmp.width.toFloat() / bmp.height.toFloat()
        }

        val anchorX = if (handle == 0 || handle == 2) cropRect.right else cropRect.left
        val anchorY = if (handle == 0 || handle == 1) cropRect.bottom else cropRect.top
        val maxAvailW = if (handle == 0 || handle == 2) (anchorX - b.left) else (b.right - anchorX)
        val maxAvailH = if (handle == 0 || handle == 1) (anchorY - b.top) else (b.bottom - anchorY)

        val maxWByRatio = minOf(maxAvailW, maxAvailH * ratio).coerceAtLeast(minBoxSize)
        val targetX = if (handle == 0 || handle == 2) cropRect.left + dx else cropRect.right + dx
        var newW = abs(targetX - anchorX).coerceIn(minBoxSize, maxWByRatio)
        var newH = newW / ratio
        if (newH < minBoxSize) {
            newH = minBoxSize
            newW = (newH * ratio).coerceAtMost(maxWByRatio)
        }

        if (handle == 0 || handle == 2) cropRect.left = anchorX - newW else cropRect.right = anchorX + newW
        if (handle == 0 || handle == 1) cropRect.top = anchorY - newH else cropRect.bottom = anchorY + newH
    }

    private fun notifyCropSize() {
        val (w, h) = getCurrentCropPixelSize()
        if (w > 0 && h > 0) onCropBoxChanged?.invoke(w, h)
    }
}
