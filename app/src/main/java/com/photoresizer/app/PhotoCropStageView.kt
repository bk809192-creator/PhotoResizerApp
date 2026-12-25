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
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

class PhotoCropStageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var onZoomChanged: ((Int) -> Unit)? = null
    var onCropBoxChanged: ((Int, Int) -> Unit)? = null

    private var bitmap: Bitmap? = null
    private var baseScale = 1f
    private var currentFitScale = 1f
    private var zoomPct = 100
    private var pinchZoomFloat = 100f
    private var angleDeg = 0f
    private var panX = 0f
    private var panY = 0f

    private var showResizeBox = false
    private var hasUserDraggedBox = false
    private var targetAspectRatio = 0f
    private val resizeRect = RectF()
    private var hasInitialized = false

    private val photoMatrix = Matrix()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val maskPaint = Paint().apply { color = Color.parseColor("#440F172A") }

    private val blueBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * resources.displayMetrics.density
    }

    private val dp = resources.displayMetrics.density
    private val pad = 16f * dp
    private val touchSlop = 30f * dp
    private val dragStartSlop = 6f * dp
    private val minBoxSize = 48f * dp

    private var activeHandle = -1
    private var isMovingBox = false
    private var isPanning = false
    private var panMovedPastSlop = false
    private var downX = 0f
    private var downY = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (bitmap != null) {
                panX = 0f
                panY = 0f
                invalidate()
                return true
            }
            return false
        }
    })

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
                clampPan()
                invalidate()
                onZoomChanged?.invoke(zoomPct)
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
            showResizeBox = false
            hasUserDraggedBox = false
            targetAspectRatio = 0f
            hasInitialized = false
        }
        if (width > 0 && height > 0 && bmp != null) {
            initLayout(bmp)
        }
        invalidate()
    }

    fun setLockOriginalAspect(lock: Boolean) {}

    fun setShowResizeBox(show: Boolean) {
        if (showResizeBox != show) {
            showResizeBox = show
            if (show && bitmap != null && width > 0 && height > 0) {
                if (!hasInitialized) initLayout(bitmap!!)
                if (!hasUserDraggedBox) {
                    if (targetAspectRatio > 0f) applyTargetRatioBox() else snapBoxToPhotoOutline()
                }
            }
            invalidate()
        }
    }

    fun setShowCropBox(show: Boolean) = setShowResizeBox(show)
    fun isCropBoxVisible(): Boolean = showResizeBox
    fun hasCustomCropDragged(): Boolean = false
    fun hasPhoto(): Boolean = bitmap != null
    fun getZoomPercent(): Int = zoomPct

    fun setZoomPercent(pct: Int) {
        zoomPct = pct.coerceIn(1, 500)
        clampPan()
        invalidate()
    }

    fun setRotationAngle(deg: Float) {
        angleDeg = deg
        if (!hasUserDraggedBox) {
            if (targetAspectRatio > 0f) applyTargetRatioBox() else snapBoxToPhotoOutline()
        }
        invalidate()
        notifyBoxSize()
    }

    fun clearTargetBoxRatio() {
        targetAspectRatio = 0f
        if (!hasUserDraggedBox) {
            snapBoxToPhotoOutline()
            invalidate()
        }
    }

    fun setTargetBoxRatio(reqW: Int, reqH: Int) {
        val bmp = bitmap ?: return
        if (reqW <= 0 || reqH <= 0) {
            clearTargetBoxRatio()
            return
        }
        targetAspectRatio = (reqW.toDouble() / reqH.toDouble()).coerceIn(0.05, 20.0).toFloat()
        if (width <= 0 || height <= 0) return
        if (!hasInitialized) initLayout(bmp)
        applyTargetRatioBox()
        invalidate()
    }

    private fun applyTargetRatioBox() {
        val bmp = bitmap ?: return
        val ratio = targetAspectRatio
        if (ratio <= 0f || width <= 0 || height <= 0) return

        val maxW = (width - pad * 2f).coerceAtLeast(minBoxSize)
        val maxH = (height - pad * 2f).coerceAtLeast(minBoxSize)

        val dispW = bmp.width * baseScale
        val dispH = bmp.height * baseScale
        var newW = maxOf(dispW, dispH * ratio).coerceIn(minBoxSize, maxW)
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

        val cx = width / 2f
        val cy = height / 2f
        resizeRect.set(cx - newW / 2f, cy - newH / 2f, cx + newW / 2f, cy + newH / 2f)
    }

    fun getCurrentCropPixelSize(): Pair<Int, Int> {
        val bmp = bitmap ?: return Pair(0, 0)
        val scaleRef = if (currentFitScale > 0f) currentFitScale else baseScale
        if (!hasInitialized || resizeRect.isEmpty || scaleRef <= 0f) {
            return Pair(bmp.width, bmp.height)
        }
        val pxW = (resizeRect.width() / scaleRef).roundToInt().coerceAtLeast(1)
        val pxH = (resizeRect.height() / scaleRef).roundToInt().coerceAtLeast(1)
        return Pair(pxW, pxH)
    }

    fun exportCroppedBitmap(exactOutW: Int = 0, exactOutH: Int = 0): Bitmap? {
        val bmp = bitmap ?: return null
        if (!hasInitialized) return bmp

        val activeRect = if (!resizeRect.isEmpty) {
            resizeRect
        } else {
            val dw = bmp.width * baseScale
            val dh = bmp.height * baseScale
            RectF((width - dw) / 2f, (height - dh) / 2f, (width + dw) / 2f, (height + dh) / 2f)
        }

        val (naturalW, naturalH) = getCurrentCropPixelSize()
        val outW = if (exactOutW > 0) exactOutW.coerceIn(20, 4096) else naturalW.coerceIn(20, 4096)
        val outH = if (exactOutH > 0) exactOutH.coerceIn(20, 4096) else naturalH.coerceIn(20, 4096)

        updatePhotoMatrix()
        val exportMatrix = Matrix(photoMatrix)
        exportMatrix.postTranslate(-activeRect.left, -activeRect.top)

        val sx = outW.toFloat() / activeRect.width().coerceAtLeast(1f)
        val sy = outH.toFloat() / activeRect.height().coerceAtLeast(1f)

        if (exactOutW > 0 && exactOutH > 0) {
            val uniform = maxOf(sx, sy)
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

    private fun snapBoxToPhotoOutline() {
        val bmp = bitmap ?: return
        if (width <= 0 || height <= 0) return
        val rad = angleDeg * PI / 180.0
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        val availW = (width - pad * 2f).coerceAtLeast(40f)
        val availH = (height - pad * 2f).coerceAtLeast(40f)
        val rotW = (bmp.width * cosA + bmp.height * sinA).coerceAtLeast(1f)
        val rotH = (bmp.width * sinA + bmp.height * cosA).coerceAtLeast(1f)
        val fit = minOf(availW / rotW, availH / rotH)
        baseScale = minOf(availW / bmp.width, availH / bmp.height)
        currentFitScale = fit

        val dw = (rotW * fit).coerceAtMost(availW)
        val dh = (rotH * fit).coerceAtMost(availH)
        val cx = width / 2f
        val cy = height / 2f
        resizeRect.set(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f)
    }

    private fun initLayout(bmp: Bitmap) {
        val availW = (width - pad * 2f).coerceAtLeast(40f)
        val availH = (height - pad * 2f).coerceAtLeast(40f)
        baseScale = minOf(availW / bmp.width, availH / bmp.height)
        currentFitScale = baseScale
        panX = 0f
        panY = 0f
        snapBoxToPhotoOutline()
        hasInitialized = true
    }

    private fun clampPan() {
        val bmp = bitmap ?: return
        val scaledW = bmp.width * baseScale * (zoomPct / 100f)
        val scaledH = bmp.height * baseScale * (zoomPct / 100f)
        val maxPanX = maxOf(scaledW * 0.45f, 60f * dp)
        val maxPanY = maxOf(scaledH * 0.45f, 60f * dp)
        panX = safeClamp(panX, -maxPanX, maxPanX)
        panY = safeClamp(panY, -maxPanY, maxPanY)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val bmp = bitmap ?: return
        if (w <= 0 || h <= 0) return
        if (!hasInitialized) {
            initLayout(bmp)
            notifyBoxSize()
        } else {
            val oldAvailW = (oldw - pad * 2f).coerceAtLeast(40f)
            val oldAvailH = (oldh - pad * 2f).coerceAtLeast(40f)
            val newAvailW = (w - pad * 2f).coerceAtLeast(40f)
            val newAvailH = (h - pad * 2f).coerceAtLeast(40f)
            baseScale = minOf(newAvailW / bmp.width, newAvailH / bmp.height)

            if (!hasUserDraggedBox) {
                if (targetAspectRatio > 0f) {
                    applyTargetRatioBox()
                } else {
                    snapBoxToPhotoOutline()
                }
            } else if (oldw > 0 && oldh > 0) {
                val scaleFactor = minOf(newAvailW / oldAvailW, newAvailH / oldAvailH)
                val relCx = (resizeRect.centerX() - oldw / 2f) * scaleFactor
                val relCy = (resizeRect.centerY() - oldh / 2f) * scaleFactor
                val maxW = newAvailW.coerceAtLeast(minBoxSize)
                val maxH = newAvailH.coerceAtLeast(minBoxSize)
                val cw = (resizeRect.width() * scaleFactor).coerceIn(minBoxSize, maxW)
                val ch = (resizeRect.height() * scaleFactor).coerceIn(minBoxSize, maxH)
                val cx = safeClamp(w / 2f + relCx, pad + cw / 2f, w - pad - cw / 2f)
                val cy = safeClamp(h / 2f + relCy, pad + ch / 2f, h - pad - ch / 2f)
                resizeRect.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f)
            }
        }
    }

    private fun updatePhotoMatrix() {
        val bmp = bitmap ?: return
        val rad = angleDeg * PI / 180.0
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        val availW = (width - pad * 2f).coerceAtLeast(40f)
        val availH = (height - pad * 2f).coerceAtLeast(40f)
        val rotW = (bmp.width * cosA + bmp.height * sinA).coerceAtLeast(1f)
        val rotH = (bmp.width * sinA + bmp.height * cosA).coerceAtLeast(1f)
        val fitScale = minOf(availW / rotW, availH / rotH)
        currentFitScale = fitScale
        val s = fitScale * (zoomPct / 100f)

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

        if (!showResizeBox) return

        canvas.drawRect(0f, 0f, width.toFloat(), resizeRect.top, maskPaint)
        canvas.drawRect(0f, resizeRect.bottom, width.toFloat(), height.toFloat(), maskPaint)
        canvas.drawRect(0f, resizeRect.top, resizeRect.left, resizeRect.bottom, maskPaint)
        canvas.drawRect(resizeRect.right, resizeRect.top, width.toFloat(), resizeRect.bottom, maskPaint)

        canvas.drawRect(resizeRect, blueBorderPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (bitmap == null) return false
        gestureDetector.onTouchEvent(event)
        scaleDetector.onTouchEvent(event)

        if (event.pointerCount >= 2 || scaleDetector.isInProgress) {
            activeHandle = -1
            isMovingBox = false
            isPanning = false
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastTouchX = event.x
                lastTouchY = event.y
                panMovedPastSlop = false

                activeHandle = if (showResizeBox) findHitHandle(event.x, event.y) else -1
                val insideBox = showResizeBox && activeHandle == -1 && resizeRect.contains(event.x, event.y)
                val boxSmallerThanStage = resizeRect.width() < (width - pad * 2.5f) || resizeRect.height() < (height - pad * 2.5f)
                isMovingBox = insideBox && boxSmallerThanStage
                isPanning = (activeHandle == -1 && !isMovingBox)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y

                if (!panMovedPastSlop && hypot(event.x - downX, event.y - downY) > dragStartSlop) {
                    panMovedPastSlop = true
                }

                if (activeHandle != -1 && showResizeBox) {
                    hasUserDraggedBox = true
                    resizeBox(activeHandle, dx, dy)
                    invalidate()
                    notifyBoxSize()
                } else if (isMovingBox && showResizeBox) {
                    hasUserDraggedBox = true
                    moveResizeBox(dx, dy)
                    invalidate()
                } else if (isPanning && panMovedPastSlop) {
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

    private fun moveResizeBox(dx: Float, dy: Float) {
        val minL = pad
        val minT = pad
        val maxR = (width - pad).coerceAtLeast(pad + minBoxSize)
        val maxB = (height - pad).coerceAtLeast(pad + minBoxSize)
        val w = resizeRect.width()
        val h = resizeRect.height()
        val newLeft = safeClamp(resizeRect.left + dx, minL, (maxR - w).coerceAtLeast(minL))
        val newTop = safeClamp(resizeRect.top + dy, minT, (maxB - h).coerceAtLeast(minT))
        resizeRect.set(newLeft, newTop, (newLeft + w).coerceAtMost(maxR), (newTop + h).coerceAtMost(maxB))
    }

    private fun findHitHandle(x: Float, y: Float): Int {
        val cx = resizeRect.centerX()
        val cy = resizeRect.centerY()
        val pts = arrayOf(
            resizeRect.left to resizeRect.top,
            resizeRect.right to resizeRect.top,
            resizeRect.left to resizeRect.bottom,
            resizeRect.right to resizeRect.bottom,
            cx to resizeRect.top,
            cx to resizeRect.bottom,
            resizeRect.left to cy,
            resizeRect.right to cy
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

    private fun resizeBox(handle: Int, dx: Float, dy: Float) {
        val minL = pad
        val minT = pad
        val maxR = (width - pad).coerceAtLeast(pad + minBoxSize)
        val maxB = (height - pad).coerceAtLeast(pad + minBoxSize)

        if (targetAspectRatio > 0f) {
            val ratio = targetAspectRatio
            if (handle in 0..3) {
                val anchorX = if (handle == 0 || handle == 2) resizeRect.right else resizeRect.left
                val anchorY = if (handle == 0 || handle == 1) resizeRect.bottom else resizeRect.top
                val maxAvailW = if (handle == 0 || handle == 2) (anchorX - minL) else (maxR - anchorX)
                val maxAvailH = if (handle == 0 || handle == 1) (anchorY - minT) else (maxB - anchorY)

                val maxW = minOf(maxAvailW, maxAvailH * ratio).coerceAtLeast(minBoxSize)
                val targetX = if (handle == 0 || handle == 2) resizeRect.left + dx else resizeRect.right + dx
                var newW = abs(targetX - anchorX).coerceIn(minBoxSize, maxW)
                var newH = newW / ratio
                if (newH < minBoxSize) {
                    newH = minBoxSize
                    newW = (newH * ratio).coerceAtMost(maxW)
                }
                if (handle == 0 || handle == 2) resizeRect.left = anchorX - newW else resizeRect.right = anchorX + newW
                if (handle == 0 || handle == 1) resizeRect.top = anchorY - newH else resizeRect.bottom = anchorY + newH
            } else {
                // Edge drag keeps Width:Height ratio centered vertically/horizontally
                val cx = resizeRect.centerX()
                val cy = resizeRect.centerY()
                val maxAvailW = minOf(cx - minL, maxR - cx) * 2f
                val maxAvailH = minOf(cy - minT, maxB - cy) * 2f
                val maxW = minOf(maxAvailW, maxAvailH * ratio).coerceAtLeast(minBoxSize)

                var newW = if (handle == 6) resizeRect.width() - dx * 2f
                else if (handle == 7) resizeRect.width() + dx * 2f
                else if (handle == 4) (resizeRect.height() - dy * 2f) * ratio
                else (resizeRect.height() + dy * 2f) * ratio

                newW = newW.coerceIn(minBoxSize, maxW)
                var newH = newW / ratio
                if (newH < minBoxSize) {
                    newH = minBoxSize
                    newW = (newH * ratio).coerceAtMost(maxW)
                }
                resizeRect.set(cx - newW / 2f, cy - newH / 2f, cx + newW / 2f, cy + newH / 2f)
            }
            return
        }

        if (handle == 0 || handle == 2 || handle == 6) {
            val upper = (resizeRect.right - minBoxSize).coerceAtLeast(minL)
            resizeRect.left = safeClamp(resizeRect.left + dx, minL, upper)
        }
        if (handle == 1 || handle == 3 || handle == 7) {
            val lower = (resizeRect.left + minBoxSize).coerceAtMost(maxR)
            resizeRect.right = safeClamp(resizeRect.right + dx, lower, maxR)
        }
        if (handle == 0 || handle == 1 || handle == 4) {
            val upper = (resizeRect.bottom - minBoxSize).coerceAtLeast(minT)
            resizeRect.top = safeClamp(resizeRect.top + dy, minT, upper)
        }
        if (handle == 2 || handle == 3 || handle == 5) {
            val lower = (resizeRect.top + minBoxSize).coerceAtMost(maxB)
            resizeRect.bottom = safeClamp(resizeRect.bottom + dy, lower, maxB)
        }
    }

    private fun notifyBoxSize() {
        val (w, h) = getCurrentCropPixelSize()
        if (w > 0 && h > 0) onCropBoxChanged?.invoke(w, h)
    }
}
