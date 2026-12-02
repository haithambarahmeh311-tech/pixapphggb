package com.pixelbeat.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders the Top-Center status HUD:
 * - Pixel clock (HH:mm)
 * - Pixel battery icon + percentage
 * - A pixel web thread hanging down from the battery icon ending in a 13x13 pixel-art spider web
 * - An animated 7x7 pixel spider that drops on a silk thread and climbs back every 4 seconds,
 *   cycling through 4 distinct drop movements.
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
    private val spiderBodyColor = Color.parseColor("#0B0C10")
    private val spiderEyeColor = Color.parseColor("#FFFFFF")

    private var isAnimating = false
    private val startElapsedMs = SystemClock.elapsedRealtime()

    private val frameTickRunnable = object : Runnable {
        override fun run() {
            if (!isAnimating) return
            invalidate()
            postDelayed(this, FRAME_INTERVAL_MS)
        }
    }

    fun setStatus(time: String, batteryPct: Int, charging: Boolean) {
        val clamped = batteryPct.coerceIn(0, 100)
        if (timeText != time || batteryPercent != clamped || isCharging != charging) {
            timeText = time
            batteryPercent = clamped
            isCharging = charging
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startSpiderAnimation()
    }

    override fun onDetachedFromWindow() {
        stopSpiderAnimation()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isAttachedToWindow) {
            startSpiderAnimation()
        } else {
            stopSpiderAnimation()
        }
    }

    private fun startSpiderAnimation() {
        if (!isAnimating) {
            isAnimating = true
            removeCallbacks(frameTickRunnable)
            post(frameTickRunnable)
        }
    }

    private fun stopSpiderAnimation() {
        isAnimating = false
        removeCallbacks(frameTickRunnable)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        val desiredW = (196 * density).roundToInt()
        val desiredH = (118 * density).roundToInt()
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val totalRows = 44 // 5 (HUD) + 4 (thread) + 13 (web) + up to ~22 (spider drop)
        val availH = (height - paddingTop - paddingBottom).toFloat()
        val pixelSlot = availH / totalRows
        if (pixelSlot <= 0f) return

        val gap = pixelSlot * 0.2f
        val led = pixelSlot - gap
        val radius = dotRadius(led)

        val batteryCols = 9
        val pctString = "$batteryPercent%"
        val totalPixelCols =
            measureTextCols(timeText) + 3 + batteryCols + 2 + measureTextCols(pctString)

        val totalWidth = totalPixelCols * pixelSlot
        var cursorCol = (((width - totalWidth) / 2f) / pixelSlot).coerceAtLeast(0f)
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
        val anchorCol = batteryStartCol + 4f
        for (r in 5 until 9) {
            paint.color = if (r % 2 == 0) webBrightColor else webSoftColor
            drawDot(canvas, anchorCol, r.toFloat(), topY, pixelSlot, led, gap, radius)
        }

        // 5. 13x13 Pixel Spider Web below the battery
        val webStartCol = anchorCol - 6f
        val webStartRow = 9f
        for (r in SPIDER_WEB_13X13.indices) {
            val rowStr = SPIDER_WEB_13X13[r]
            for (c in rowStr.indices) {
                val ch = rowStr[c]
                if (ch == '.') continue
                paint.color = if (ch == 'W') webBrightColor else webSoftColor
                drawDot(canvas, webStartCol + c, webStartRow + r, topY, pixelSlot, led, gap, radius)
            }
        }

        // 6. Animated Pixel Spider dropping from the web every 4s (4 distinct movements)
        val elapsedMs = (SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L)
        val (offsetX, dropRows) = computeSpiderOffset(elapsedMs)

        val webCenterRow = (webStartRow + 6f).roundToInt() // row 15
        val anchorGridCol = anchorCol.roundToInt()
        val spiderAttachCol = anchorGridCol + offsetX
        val spiderTopRow = webCenterRow + dropRows

        if (dropRows > 0) {
            drawSilkLine(
                canvas = canvas,
                x0 = anchorGridCol,
                y0 = webCenterRow,
                x1 = spiderAttachCol,
                y1 = spiderTopRow,
                topY = topY,
                slot = pixelSlot,
                led = led,
                gap = gap,
                radius = radius
            )
        }

        val spiderLeftCol = spiderAttachCol - 3
        for (r in SPIDER_SPRITE_7X7.indices) {
            val rowStr = SPIDER_SPRITE_7X7[r]
            for (c in rowStr.indices) {
                val ch = rowStr[c]
                if (ch == '.') continue
                paint.color = if (ch == 'W') spiderEyeColor else spiderBodyColor
                drawDot(
                    canvas,
                    (spiderLeftCol + c).toFloat(),
                    (spiderTopRow + r).toFloat(),
                    topY,
                    pixelSlot,
                    led,
                    gap,
                    radius
                )
            }
        }
    }

    private fun computeSpiderOffset(elapsedMs: Long): Pair<Int, Int> {
        val pattern = ((elapsedMs / CYCLE_DURATION_MS) % 4L).toInt()
        val u = (elapsedMs % CYCLE_DURATION_MS).toFloat() / CYCLE_DURATION_MS.toFloat()

        // Rest perched on the web briefly at start/end of every 4-second cycle
        if (u < 0.08f || u > 0.92f) {
            return 0 to 0
        }
        val p = ((u - 0.08f) / 0.84f).coerceIn(0f, 1f)

        return when (pattern) {
            // Movement 1: Fast straight drop & steady climb back up
            0 -> {
                val y = when {
                    p < 0.36f -> {
                        val t = p / 0.36f
                        val ease = 1f - (1f - t) * (1f - t)
                        (ease * 16f).roundToInt()
                    }
                    p < 0.54f -> 16
                    else -> {
                        val t = (p - 0.54f) / 0.46f
                        ((1f - t) * 16f).roundToInt()
                    }
                }
                0 to y
            }

            // Movement 2: Deep pendulum swing drop (sways left & right on silk thread)
            1 -> {
                val y = when {
                    p < 0.35f -> ((p / 0.35f) * 20f).roundToInt()
                    p < 0.68f -> 20
                    else -> (((1f - (p - 0.68f) / 0.32f)) * 20f).roundToInt()
                }
                val envelope = sin(p * PI).toFloat()
                val swing = (sin(p * PI * 3.0) * 5.0 * envelope).roundToInt()
                swing to y
            }

            // Movement 3: Elastic bungee double-bounce drop
            2 -> {
                val y = when {
                    p < 0.24f -> ((p / 0.24f) * 21f).roundToInt()
                    p < 0.42f -> (21f - ((p - 0.24f) / 0.18f) * 11f).roundToInt()
                    p < 0.60f -> (10f + ((p - 0.42f) / 0.18f) * 9f).roundToInt()
                    else -> ((1f - (p - 0.60f) / 0.40f) * 19f).roundToInt()
                }
                0 to y
            }

            // Movement 4: 3-step zig-zag descent then smooth climb up
            else -> {
                when {
                    p < 0.20f -> -2 to ((p / 0.20f) * 6f).roundToInt()
                    p < 0.30f -> -2 to 6
                    p < 0.45f -> 2 to (6f + ((p - 0.30f) / 0.15f) * 6f).roundToInt()
                    p < 0.55f -> 2 to 12
                    p < 0.70f -> -1 to (12f + ((p - 0.55f) / 0.15f) * 6f).roundToInt()
                    else -> {
                        val t = (p - 0.70f) / 0.30f
                        0 to ((1f - t) * 18f).roundToInt()
                    }
                }
            }
        }
    }

    private fun drawSilkLine(
        canvas: Canvas,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
        topY: Float,
        slot: Float,
        led: Float,
        gap: Float,
        radius: Float
    ) {
        var cx = x0
        var cy = y0
        val dx = abs(x1 - x0)
        val dy = abs(y1 - y0)
        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1
        var err = dx - dy
        var step = 0

        while (true) {
            if (cy > y0) {
                paint.color = if (step % 2 == 0) webBrightColor else webSoftColor
                drawDot(canvas, cx.toFloat(), cy.toFloat(), topY, slot, led, gap, radius)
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
            step++
        }
    }

    private fun dotRadius(led: Float): Float = led * 0.25f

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
        private const val CYCLE_DURATION_MS = 4000L
        private const val FRAME_INTERVAL_MS = 33L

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

        private val SPIDER_SPRITE_7X7 = arrayOf(
            "B..B..B",
            ".B.B.B.",
            "..BBB..",
            "BBBBBBB",
            ".BWBWB.",
            "B.BBB.B",
            ".B...B."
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
