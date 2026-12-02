package com.pixelbeat.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Custom 24x24 LED Matrix View rendering fine, small rounded LED-style squares.
 * Supports per-sprite background colors (e.g., bright white background behind Miles Morales).
 */
class LedMatrixView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentRows: Array<String> = PixelArtSprites.ALL.first().frames.first()
    private var currentBgColor: Int = PixelArtSprites.DEFAULT_UNLIT_COLOR

    private val bgPixelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = PixelArtSprites.DEFAULT_UNLIT_COLOR
        style = Paint.Style.FILL
    }

    private val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(48, 255, 255, 255)
        style = Paint.Style.FILL
    }

    private val cellRect = RectF()
    private val glowRect = RectF()
    private val highlightRect = RectF()

    fun setFrame(rows: Array<String>, backgroundColor: Int = PixelArtSprites.DEFAULT_UNLIT_COLOR) {
        currentRows = rows
        currentBgColor = backgroundColor
        bgPixelPaint.color = backgroundColor
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wMode = MeasureSpec.getMode(widthMeasureSpec)
        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val wSize = if (wMode == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE else MeasureSpec.getSize(widthMeasureSpec)
        val hSize = if (hMode == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE else MeasureSpec.getSize(heightMeasureSpec)
        val size = min(wSize, hSize).let { if (it == Int.MAX_VALUE) 600 else it }
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val gridSize = PixelArtSprites.GRID_SIZE
        val availableSize = min(
            width - paddingLeft - paddingRight,
            height - paddingTop - paddingBottom
        ).toFloat()

        if (availableSize <= 0f) return

        val startX = paddingLeft + ((width - paddingLeft - paddingRight) - availableSize) / 2f
        val startY = paddingTop + ((height - paddingTop - paddingBottom) - availableSize) / 2f

        val totalSlot = availableSize / gridSize
        val gap = totalSlot * 0.16f
        val ledSize = totalSlot - gap
        val cornerRadius = ledSize * 0.25f

        for (row in 0 until gridSize) {
            val rowPattern = currentRows.getOrNull(row) ?: ""
            for (col in 0 until gridSize) {
                val left = startX + col * totalSlot + gap / 2f
                val top = startY + row * totalSlot + gap / 2f
                val right = left + ledSize
                val bottom = top + ledSize

                val symbol = rowPattern.getOrNull(col) ?: '.'
                val pixelColor = PixelArtSprites.colorForSymbol(symbol)
                cellRect.set(left, top, right, bottom)

                if (pixelColor != null) {
                    litPaint.color = pixelColor

                    val hasBrightGlow = symbol != 'K' && symbol != 'B' && symbol != 'N'
                    if (hasBrightGlow) {
                        glowPaint.color = Color.argb(
                            36,
                            Color.red(pixelColor),
                            Color.green(pixelColor),
                            Color.blue(pixelColor)
                        )
                        val glowPad = gap * 0.4f
                        glowRect.set(left - glowPad, top - glowPad, right + glowPad, bottom + glowPad)
                        canvas.drawRoundRect(
                            glowRect,
                            cornerRadius + glowPad,
                            cornerRadius + glowPad,
                            glowPaint
                        )
                    }

                    canvas.drawRoundRect(cellRect, cornerRadius, cornerRadius, litPaint)

                    if (hasBrightGlow) {
                        val inset = ledSize * 0.18f
                        highlightRect.set(
                            left + inset,
                            top + inset,
                            right - inset,
                            top + ledSize * 0.42f
                        )
                        canvas.drawRoundRect(
                            highlightRect,
                            cornerRadius * 0.5f,
                            cornerRadius * 0.5f,
                            highlightPaint
                        )
                    }
                } else {
                    canvas.drawRoundRect(cellRect, cornerRadius, cornerRadius, bgPixelPaint)
                }
            }
        }
    }
}
