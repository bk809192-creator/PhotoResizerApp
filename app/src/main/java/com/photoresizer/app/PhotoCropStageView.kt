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
    private var initBoxW = 1f
    private var initBoxH = 1f
    private var zoomPct = 100
    private var pinchZoomFloat = 100f
    private var angleDeg = 0f
    private var panX = 0f
    private var panY = 0f

    private var showResizeBox = false
    private var lockOriginalAspect = true
    private val resizeRect = RectF()
    private var hasInitialized = false

    private val photoMatrix = Matrix()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // Clean solid Blue Border ONLY (No white middle lines!)
    private val blueBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2563EB")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * resources.displayMetrics.density
    }

    private val dp = resources.displayMetrics.density
    private val pad = 16f * dp
    private val touchSlop = 30f * dp
    private val minBoxSize = 48f * dp

    private var activeHandle = -1 // 0=TL,1=TR,2=BL,3=BR,4=T,5=B,6=L,7=R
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

    fun setShowResizeBox(show: Boolean) {
        if (showResizeBox != show) {
            showResizeBox = show
            if (show && bitmap != null && width > 0 && height > 0 && !hasInitialized) {
                initLayout(bitmap!!)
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
        if (zoomPct <= 100) {
            panX = 0f
            panY = 0f
        } else {
            clampPan()
        }
        invalidate()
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
        val ratio = (reqW.toDouble() / reqH.toDouble()).coerceIn(0.05, 20.0).toFloat()

        var newW = initBoxW.coerceIn(minBoxSize, maxW)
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
        invalidate()
    }

    fun getCurrentCropPixelSize(): Pair<Int, Int> {
        val bmp = bitmap ?: return Pair(0, 0)
        if (!hasInitialized || resizeRect.isEmpty || initBoxW <= 0f || initBoxH <= 0f) {
            return Pair(bmp.width, bmp.height)
        }
        val scaleRatio = minOf(resizeRect.width() / initBoxW, resizeRect.height() / initBoxH)
        val pxW = (bmp.width * scaleRatio).roundToInt().coerceAtLeast(1)
        val pxH = (bmp.height * scaleRatio).roundToInt().coerceAtLeast(1)
        return Pair(pxW, pxH)
    }

    fun exportCroppedBitmap(exactOutW: Int = 0, exactOutH: Int = 0): Bitmap? {
        val bmp = bitmap ?: return null
        if (!hasInitialized) return bmp

        val (naturalW, naturalH) = getCurrentCropPixelSize()
        val outW = if (exactOutW > 0) exactOutW.coerceIn(20, 4096) else naturalW.coerceIn(20, 4096)
        val outH = if (exactOutH > 0) exactOutH.coerceIn(20, 4096) else naturalH.coerceIn(20, 4096)

        val activeRect = if (!resizeRect.isEmpty) resizeRect else RectF(0f, 0f, width.toFloat(), height.toFloat())
        updatePhotoMatrix(activeRect)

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
        initBoxW = bmp.width * baseScale
        initBoxH = bmp.height * baseScale
        val left = (width - initBoxW) / 2f
        val top = (height - initBoxH) / 2f
        resizeRect.set(left, top, left + initBoxW, top + initBoxH)
        panX = 0f
        panY = 0f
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

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val bmp = bitmap ?: return
        if (w <= 0 || h <= 0) return
        if (!hasInitialized) {
            initLayout(bmp)
            notifyBoxSize()
        } else if (oldh > 0 && h != oldh) {
            resizeRect.offset(0f, (h - oldh) / 2f)
            val maxW = (w - pad * 2f).coerceAtLeast(minBoxSize)
            val maxH = (h - pad * 2f).coerceAtLeast(minBoxSize)
            val cw = resizeRect.width().coerceIn(minBoxSize, maxW)
            val ch = resizeRect.height().coerceIn(minBoxSize, maxH)
            val cx = safeClamp(resizeRect.centerX(), pad + cw / 2f, w - pad - cw / 2f)
            val cy = safeClamp(resizeRect.centerY(), pad + ch / 2f, h - pad - ch / 2f)
            resizeRect.set(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f)
        }
    }

    private fun updatePhotoMatrix(targetRect: RectF) {
        val bmp = bitmap ?: return
        val rad = angleDeg * PI / 180.0
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        val rotW = (bmp.width * cosA + bmp.height * sinA).coerceAtLeast(1f)
        val rotH = (bmp.width * sinA + bmp.height * cosA).coerceAtLeast(1f)

        // Auto-Fit inside targetRect so rotating 90° never cuts off edges!
        val fitScale = minOf(targetRect.width() / rotW, targetRect.height() / rotH)
        val s = fitScale * (zoomPct / 100f)

        photoMatrix.reset()
        photoMatrix.postTranslate(-bmp.width / 2f, -bmp.height / 2f)
        photoMatrix.postRotate(angleDeg)
        photoMatrix.postScale(s, s)
        photoMatrix.postTranslate(targetRect.centerX() + panX, targetRect.centerY() + panY)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)
        val bmp = bitmap ?: return
        if (!hasInitialized) initLayout(bmp)

        updatePhotoMatrix(resizeRect)

        // Clip cleanly to resizeRect if zoom > 100 or draw full photo inside resizeRect
        canvas.save()
        canvas.clipRect(resizeRect)
        canvas.drawBitmap(bmp, photoMatrix, bitmapPaint)
        canvas.restore()

        if (showResizeBox) {
            // ONLY crisp Blue Border around photo — NO white grid lines in middle!
            canvas.drawRect(resizeRect, blueBorderPaint)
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
                activeHandle = if (showResizeBox) findHitHandle(event.x, event.y) else -1
                isPanning = (activeHandle == -1 && zoomPct > 100)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                lastTouchX = event.x
                lastTouchY = event.y

                if (activeHandle != -1 && showResizeBox) {
                    resizePhotoBox(activeHandle, dx, dy)
                    invalidate()
                    notifyBoxSize()
                } else if (isPanning && zoomPct > 100) {
                    panX += dx
                    panY += dy
                    clampPan()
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

    private fun resizePhotoBox(handle: Int, dx: Float, dy: Float) {
        val bmp = bitmap ?: return
        val minL = pad
        val minT = pad
        val maxR = (width - pad).coerceAtLeast(pad + minBoxSize)
        val maxB = (height - pad).coerceAtLeast(pad + minBoxSize)

        // Keep uniform Original aspect ratio when dragging corners, or adjust smoothly from edges
        val rad = angleDeg * PI / 180.0
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        val ratio = (bmp.width * cosA + bmp.height * sinA) /
            (bmp.width * sinA + bmp.height * cosA).coerceAtLeast(1f)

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
            if (handle == 6) {
                resizeRect.left = safeClamp(resizeRect.left + dx, minL, (resizeRect.right - minBoxSize).coerceAtLeast(minL))
            } else if (handle == 7) {
                resizeRect.right = safeClamp(resizeRect.right + dx, (resizeRect.left + minBoxSize).coerceAtMost(maxR), maxR)
            } else if (handle == 4) {
                resizeRect.top = safeClamp(resizeRect.top + dy, minT, (resizeRect.bottom - minBoxSize).coerceAtLeast(minT))
            } else if (handle == 5) {
                resizeRect.bottom = safeClamp(resizeRect.bottom + dy, (resizeRect.top + minBoxSize).coerceAtMost(maxB), maxB)
            }
        }
    }

    private fun notifyBoxSize() {
        val (w, h) = getCurrentCropPixelSize()
        if (w > 0 && h > 0) onCropBoxChanged?.invoke(w, h)
    }
}
