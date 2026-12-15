/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import androidx.core.graphics.createBitmap
import kotlin.math.min

/** An image that moves and zooms under a crop window, which is round for a square crop. */
class IosCropView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val imagePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val shadePaint = Paint().apply { color = SHADE }
    private val rimPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
            color = RIM
        }
    private val window = RectF()
    private val shade = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val drawMatrix = Matrix()

    private var bitmap: Bitmap? = null
    private var ratio = 1f
    private var frame: IosCropFrame? = null
    private var placement: IosCropFrame.Placement? = null

    private val scaleDetector =
        ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector) =
                    true.also { zoom(detector.scaleFactor, detector.focusX, detector.focusY) }
            },
        )
    private val gestureDetector =
        GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent) = true

                override fun onScroll(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    distanceX: Float,
                    distanceY: Float,
                ) = true.also { update { f, p -> f.move(p, -distanceX, -distanceY) } }

                override fun onDoubleTap(e: MotionEvent) =
                    true.also {
                        val zoomed = placement?.scale != frame?.minScale
                        zoom(if (zoomed) 0f else DOUBLE_TAP_ZOOM, e.x, e.y)
                    }
            },
        )

    /** Shows [bitmap] under a window of [ratio], width divided by height. */
    fun setImage(bitmap: Bitmap, ratio: Float) {
        this.bitmap = bitmap
        this.ratio = ratio
        layoutWindow()
    }

    /** The part of the image inside the window, scaled to [width] by [height]. */
    fun crop(width: Int, height: Int): Bitmap? {
        val source = bitmap ?: return null
        val area = placement?.let { frame?.area(it) } ?: return null
        val result = createBitmap(width, height)
        val matrix = Matrix()
        matrix.setRectToRect(
            RectF(area.left, area.top, area.right, area.bottom),
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            Matrix.ScaleToFit.FILL,
        )
        Canvas(result).drawBitmap(source, matrix, imagePaint)
        return result
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = layoutWindow()

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val image = bitmap ?: return
        val p = placement ?: return
        drawMatrix.setScale(p.scale, p.scale)
        drawMatrix.postTranslate(window.left + p.left, window.top + p.top)
        canvas.drawBitmap(image, drawMatrix, imagePaint)
        canvas.drawPath(shade, shadePaint)
        if (ratio == 1f) canvas.drawOval(window, rimPaint) else canvas.drawRect(window, rimPaint)
    }

    private fun zoom(factor: Float, x: Float, y: Float) = update { f, p ->
        f.zoom(p, factor, x - window.left, y - window.top)
    }

    private fun update(change: (IosCropFrame, IosCropFrame.Placement) -> IosCropFrame.Placement) {
        placement = change(frame ?: return, placement ?: return)
        invalidate()
    }

    private fun layoutWindow() {
        val image = bitmap ?: return
        if (width == 0 || height == 0) return
        val margin = MARGIN_DP * density
        val cropWidth = min(width - 2 * margin, (height - 2 * margin) * ratio)
        val cropHeight = cropWidth / ratio
        window.set(0f, 0f, cropWidth, cropHeight)
        window.offset((width - cropWidth) / 2, (height - cropHeight) / 2)
        shade.reset() // Unlike rewind(), this keeps the fill type that leaves the window clear.
        shade.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        if (ratio == 1f) shade.addOval(window, Path.Direction.CW)
        else shade.addRect(window, Path.Direction.CW)
        val next =
            IosCropFrame(image.width.toFloat(), image.height.toFloat(), cropWidth, cropHeight)
        frame = next
        placement = next.initial()
        invalidate()
    }

    private companion object {
        const val MARGIN_DP = 16
        const val DOUBLE_TAP_ZOOM = 2.5f
        val SHADE = Color.argb(153, 0, 0, 0)
        val RIM = Color.argb(128, 255, 255, 255)
    }
}
