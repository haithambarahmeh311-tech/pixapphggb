package com.pixelbeat.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.roundToInt

/**
 * Renders the top-right status HUD:
 * - Pixel clock (HH:mm)
 * - Pixel battery icon + percentage
 * - A pixel web thread hanging down from the battery icon ending in a 13x13 pixel-art spider web
 */
class PixelStatusHudView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var timeText: String = "00:00"
    private var batteryPercent: Int = 100
    private var isCharging: Boolean = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val rect = RectF()

    private val clockColor = Color.parseColor("#FFFFFF")
    private val batteryShellColor = Color.parseColor("#FFFFFF")
    private val batteryEmptyColor = Color.parseColor("#5C0A14")
    private val batteryGreen = Color.parseColor("#39E58C")
    private val batteryAmber = Color.parseColor("#FFB020")
    private val batteryRed = Color.parseColor("#FFE066")
    private val webBrightColor = Color.parseColor("#FFFFFF")
    private val webSoftColor = Color.parseColor("#FFD6DC")

    fun setStatus(time: String, batteryPct: Int, charging: Boolean) {
        val clamped = batteryPct.coerceIn(0, 100)
        if (timeText != time || batteryPercent != clamped || isCharging != charging) {
            timeText = time
            batteryPercent = clamped
            isCharging = charging
            invalidate()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        val desiredW = (210 * density).roundToInt()
        val desiredH = (76 * density).roundToInt()
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val totalRows = 25 // 5 (HUD) + 7 (hanging thread) + 13 (spider web)
        val availH = (height - paddingTop - paddingBottom).toFloat()
        val pixelSlot = availH / totalRows
        if (pixelSlot <= 0f) return

        val gap = pixelSlot * 0.2f
        val led = pixelSlot - gap
        val radius = led * 0.25f

        val batteryCols = 9
        val pctString = "$batteryPercent%"
        val totalPixelCols =
            measureTextCols(timeText) + 3 + batteryCols + 2 + measureTextCols(pctString)

        val totalWidth = totalPixelCols * pixelSlot
        var cursorCol = ((width - paddingRight - totalWidth) / pixelSlot).coerceAtLeast(0f)
        val topY = paddingTop.toFloat()

        // 1. Pixel Clock (HH:mm)
        cursorCol = drawPixelText(canvas, timeText, cursorCol, topY, pixelSlot, led, gap, radius, clockColor)
        cursorCol += 3f

        // 2. Pixel Battery Icon (9 cols x 5 rows)
        val batteryStartCol = cursorCol
        drawPixelBattery(canvas, batteryStartCol, topY, pixelSlot, led, gap, radius)
        cursorCol += batteryCols + 2f

        // 3. Pixel Battery Percentage (e.g. 84%)
        val pctColor = batteryColor()
        drawPixelText(canvas, pctString, cursorCol, topY, pixelSlot, led, gap, radius, pctColor)

        // 4. Web thread hanging straight down from the center of the battery icon
        val threadCol = batteryStartCol + 4f
        for (r in 5 until 12) {
            paint.color = if (r % 2 == 0) webBrightColor else webSoftColor
            drawDot(canvas, threadCol, r.toFloat(), topY, pixelSlot, led, gap, radius)
        }

        // 5. 13x13 Pixel Spider Web at the bottom end of the thread
        val webStartCol = threadCol - 6f
        val webStartRow = 12f
        for (r in SPIDER_WEB_13X13.indices) {
            val rowStr = SPIDER_WEB_13X13[r]
            for (c in rowStr.indices) {
                val ch = rowStr[c]
                if (ch == '.') continue
                paint.color = if (ch == 'W') webBrightColor else webSoftColor
                drawDot(canvas, webStartCol + c, webStartRow + r, topY, pixelSlot, led, gap, radius)
            }
        }
    }

    private fun batteryColor(): Int = when {
        isCharging -> batteryGreen
        batteryPercent <= 20 -> batteryRed
        batteryPercent <= 50 -> batteryAmber
        else -> batteryGreen
    }

    private fun drawPixelBattery(
        canvas: Canvas,
        startCol: Float,
        topY: Float,
        slot: Float,
        led: Float,
        gap: Float,
        radius: Float
    ) {
        val fillCols = ((batteryPercent / 100f) * 6f).roundToInt().coerceIn(0, 6)
        val activeColor = batteryColor()

        for (r in 0 until 5) {
            for (c in 0 until 9) {
                val color: Int? = when {
                    c == 8 -> if (r in 1..3) batteryShellColor else null
                    r == 0 || r == 4 || c == 0 || c == 7 -> batteryShellColor
                    else -> {
                        val barIndex = c - 1
                        if (barIndex < fillCols) activeColor else batteryEmptyColor
                    }
                }
                if (color != null) {
                    paint.color = color
                    drawDot(canvas, startCol + c, r.toFloat(), topY, slot, led, gap, radius)
                }
            }
        }
    }

    private fun measureTextCols(text: String): Int {
        var cols = 0
        for (i in text.indices) {
            val glyph = GLYPHS[text[i]] ?: continue
            cols += glyph[0].length
            if (i < text.lastIndex) cols += 1
        }
        return cols
    }

    private fun drawPixelText(
        canvas: Canvas,
        text: String,
        startCol: Float,
        topY: Float,
        slot: Float,
        led: Float,
        gap: Float,
        radius: Float,
        color: Int
    ): Float {
        paint.color = color
        var col = startCol
        for (i in text.indices) {
            val glyph = GLYPHS[text[i]] ?: continue
            for (r in glyph.indices) {
                val rowStr = glyph[r]
                for (c in rowStr.indices) {
                    if (rowStr[c] == '1') {
                        drawDot(canvas, col + c, r.toFloat(), topY, slot, led, gap, radius)
                    }
                }
            }
            col += glyph[0].length + 1
        }
        return col - 1f
    }

    private fun drawDot(
        canvas: Canvas,
        col: Float,
        row: Float,
        topY: Float,
        slot: Float,
        led: Float,
        gap: Float,
        radius: Float
    ) {
        val left = col * slot + gap / 2f
        val top = topY + row * slot + gap / 2f
        rect.set(left, top, left + led, top + led)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    companion object {
        private val SPIDER_WEB_13X13 = arrayOf(
            "W.....W.....W",
            ".W.SS.W.SS.W.",
            "..WS..W..SW..",
            ".S.W.SWS.W.S.",
            ".S..WSWSW..S.",
            "..S..WWW..S..",
            "WWWWWWWWWWWWW",
            "..S..WWW..S..",
            ".S..WSWSW..S.",
            ".S.W.SWS.W.S.",
            "..WS..W..SW..",
            ".W.SS.W.SS.W.",
            "W.....W.....W"
        )

        private val GLYPHS: Map<Char, Array<String>> = mapOf(
            '0' to arrayOf("111", "101", "101", "101", "111"),
            '1' to arrayOf("010", "110", "010", "010", "111"),
            '2' to arrayOf("111", "001", "111", "100", "111"),
            '3' to arrayOf("111", "001", "111", "001", "111"),
            '4' to arrayOf("101", "101", "111", "001", "001"),
            '5' to arrayOf("111", "100", "111", "001", "111"),
            '6' to arrayOf("111", "100", "111", "101", "111"),
            '7' to arrayOf("111", "001", "001", "010", "010"),
            '8' to arrayOf("111", "101", "111", "101", "111"),
            '9' to arrayOf("111", "101", "111", "001", "111"),
            ':' to arrayOf("0", "1", "0", "1", "0"),
            '%' to arrayOf("1001", "0010", "0100", "1001", "0000")
        )
    }
}
