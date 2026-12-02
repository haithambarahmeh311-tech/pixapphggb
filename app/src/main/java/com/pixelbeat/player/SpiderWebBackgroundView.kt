package com.pixelbeat.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws a rich Spider-Man red app background overlaid with pixel-art white spider-web threads.
 * Rasterized once per view size into an offscreen bitmap for smooth 60fps performance on Android 6.
 */
class SpiderWebBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val bgColor = Color.parseColor("#A31426")
    private val spokePixelPaint = Paint().apply {
        color = Color.argb(122, 255, 255, 255)
        style = Paint.Style.FILL
    }
    private val arcPixelPaint = Paint().apply {
        color = Color.argb(96, 255, 255, 255)
        style = Paint.Style.FILL
    }

    private var cachedBitmap: Bitmap? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildWebBitmap(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = cachedBitmap
        if (bmp != null && !bmp.isRecycled) {
            canvas.drawBitmap(bmp, 0f, 0f, null)
        } else {
            canvas.drawColor(bgColor)
        }
    }

    override fun onDetachedFromWindow() {
        cachedBitmap?.recycle()
        cachedBitmap = null
        super.onDetachedFromWindow()
    }

    private fun rebuildWebBitmap(w: Int, h: Int) {
        cachedBitmap?.recycle()
        cachedBitmap = null
        if (w <= 0 || h <= 0) return

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bgColor)

        val density = resources.displayMetrics.density
        val cell = (4.5f * density).roundToInt().coerceAtLeast(4)
        val cols = (w / cell) + 1
        val rows = (h / cell) + 1

        val spokeCells = HashSet<Long>()
        val arcCells = HashSet<Long>()

        val originX = cols * 0.48f
        val originY = rows * 0.42f
        val maxRadius = hypot(cols.toFloat(), rows.toFloat()) * 0.85f

        val spokeCount = 14
        val ringCount = 7
        val ringStep = maxRadius / ringCount

        // 1. Rasterize radial spokes onto the pixel grid
        val angles = DoubleArray(spokeCount)
        for (i in 0 until spokeCount) {
            val angle = (2.0 * Math.PI * i) / spokeCount - 0.18
            angles[i] = angle
            val endX = (originX + cos(angle) * maxRadius).roundToInt()
            val endY = (originY + sin(angle) * maxRadius).roundToInt()
            plotPixelLine(
                originX.roundToInt(),
                originY.roundToInt(),
                endX,
                endY,
                cols,
                rows,
                spokeCells
            )
        }

        // 2. Rasterize curved spider-web silk arcs onto the pixel grid
        for (ring in 1..ringCount) {
            val r = ring * ringStep
            val sagFactor = 0.86f
            for (i in 0 until spokeCount) {
                val a1 = angles[i]
                val a2 = angles[(i + 1) % spokeCount]

                val x0 = originX + (cos(a1) * r).toFloat()
                val y0 = originY + (sin(a1) * r).toFloat()
                val x2 = originX + (cos(a2) * r).toFloat()
                val y2 = originY + (sin(a2) * r).toFloat()

                val midAngle = if (i == spokeCount - 1) {
                    (a1 + (a2 + 2.0 * Math.PI)) / 2.0
                } else {
                    (a1 + a2) / 2.0
                }
                val ctrlX = originX + (cos(midAngle) * (r * sagFactor)).toFloat()
                val ctrlY = originY + (sin(midAngle) * (r * sagFactor)).toFloat()

                val subSegments = 8
                var prevX = x0.roundToInt()
                var prevY = y0.roundToInt()
                for (s in 1..subSegments) {
                    val t = s.toFloat() / subSegments
                    val inv = 1f - t
                    val px = (inv * inv * x0 + 2f * inv * t * ctrlX + t * t * x2).roundToInt()
                    val py = (inv * inv * y0 + 2f * inv * t * ctrlY + t * t * y2).roundToInt()
                    plotPixelLine(prevX, prevY, px, py, cols, rows, arcCells)
                    prevX = px
                    prevY = py
                }
            }
        }

        val gap = (cell * 0.18f).coerceAtLeast(1f)
        val dotSize = cell - gap
        val radius = dotSize * 0.16f
        val rect = RectF()

        for (key in arcCells) {
            if (spokeCells.contains(key)) continue
            val gx = (key shr 16).toInt()
            val gy = (key and 0xFFFFL).toInt()
            val left = gx * cell + gap * 0.5f
            val top = gy * cell + gap * 0.5f
            rect.set(left, top, left + dotSize, top + dotSize)
            canvas.drawRoundRect(rect, radius, radius, arcPixelPaint)
        }

        for (key in spokeCells) {
            val gx = (key shr 16).toInt()
            val gy = (key and 0xFFFFL).toInt()
            val left = gx * cell + gap * 0.5f
            val top = gy * cell + gap * 0.5f
            rect.set(left, top, left + dotSize, top + dotSize)
            canvas.drawRoundRect(rect, radius, radius, spokePixelPaint)
        }

        cachedBitmap = bitmap
    }

    private fun plotPixelLine(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        maxCols: Int,
        maxRows: Int,
        out: HashSet<Long>
    ) {
        var cx = x0
        var cy = y0
        val dx = abs(x1 - x0)
        val dy = abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx - dy

        while (true) {
            if (cx in 0 until maxCols && cy in 0 until maxRows) {
                out.add((cx.toLong() shl 16) or (cy.toLong() and 0xFFFFL))
            }
            if (cx == x1 && cy == y1) break
            val e2 = 2 * err
            if (e2 > -dy) {
                err -= dy
                cx += sx
            }
            if (e2 < dx) {
                err += dx
                cy += sy
            }
        }
    }
}
