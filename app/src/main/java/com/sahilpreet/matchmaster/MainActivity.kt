package com.sahilpreet.matchmaster

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(247, 248, 252)
        window.navigationBarColor = android.graphics.Color.rgb(247, 248, 252)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContentView(GameView(this))
    }
}

private data class PuzzleLevel(
    val start: Int,
    val target: Int,
    val title: String,
    val instruction: String
)

private class GameView(context: Context) : View(context) {
    private val levels = listOf(
        PuzzleLevel(2, 3, "A small change", "Move 1 match to turn 2 into 3."),
        PuzzleLevel(3, 2, "Reverse it", "Move 1 match to turn 3 into 2."),
        PuzzleLevel(6, 0, "Close the loop", "Move 1 match to turn 6 into 0."),
        PuzzleLevel(0, 6, "Open the loop", "Move 1 match to turn 0 into 6."),
        PuzzleLevel(9, 0, "Make it round", "Move 1 match to turn 9 into 0."),
        PuzzleLevel(0, 9, "Raise the bar", "Move 1 match to turn 0 into 9."),
        PuzzleLevel(6, 9, "One step up", "Move 1 match to turn 6 into 9."),
        PuzzleLevel(9, 6, "One step down", "Move 1 match to turn 9 into 6."),
        PuzzleLevel(5, 3, "Switch sides", "Move 1 match to turn 5 into 3."),
        PuzzleLevel(3, 5, "Switch it back", "Move 1 match to turn 3 into 5.")
    )

    // Segment order: top, upper-right, lower-right, bottom, lower-left, upper-left, middle.
    private val masks = intArrayOf(
        0b0111111, // 0
        0b0000110, // 1
        0b1011011, // 2
        0b1001111, // 3
        0b1100110, // 4
        0b1101101, // 5
        0b1111101, // 6
        0b0000111, // 7
        0b1111111, // 8
        0b1101111  // 9
    )
    private val segmentLines = arrayOf(
        floatArrayOf(.18f, 0f, .82f, 0f),
        floatArrayOf(.88f, .08f, .88f, .46f),
        floatArrayOf(.88f, .54f, .88f, .92f),
        floatArrayOf(.18f, 1f, .82f, 1f),
        floatArrayOf(.12f, .54f, .12f, .92f),
        floatArrayOf(.12f, .08f, .12f, .46f),
        floatArrayOf(.18f, .5f, .82f, .5f)
    )

    private val prefs = context.getSharedPreferences("match_master_progress", Context.MODE_PRIVATE)
    private var levelIndex = (prefs.getInt("unlocked", 1) - 1).coerceIn(0, levels.lastIndex)
    private var currentMask = masks[levels[levelIndex].start]
    private var selectedSegment = -1
    private var moves = 0
    private var won = false
    private var hintShown = false
    private var message = "Tap a match, then tap an empty spot."

    private val bg = android.graphics.Color.rgb(247, 248, 252)
    private val ink = android.graphics.Color.rgb(24, 35, 67)
    private val blue = android.graphics.Color.rgb(45, 98, 232)
    private val paleBlue = android.graphics.Color.rgb(231, 238, 255)
    private val wood = android.graphics.Color.rgb(188, 125, 62)
    private val red = android.graphics.Color.rgb(187, 54, 61)
    private val muted = android.graphics.Color.rgb(112, 121, 143)
    private val green = android.graphics.Color.rgb(30, 145, 93)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var digitRect = RectF()
    private var hintRect = RectF()
    private var resetRect = RectF()
    private var nextRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(bg)
        val w = width.toFloat()
        val h = height.toFloat()

        text(canvas, "MATCH MASTER", 24f, 48f, 24f, ink, true)
        text(canvas, "MATCHSTICK BRAIN PUZZLES", 24f, 72f, 10f, muted, true)

        val pill = RectF(w - 126f, 25f, w - 24f, 61f)
        fillRound(canvas, pill, paleBlue, 18f)
        text(canvas, "LEVEL ${levelIndex + 1}", pill.centerX(), 48f, 13f, blue, true, true)

        val progress = RectF(24f, 91f, w - 24f, 98f)
        fillRound(canvas, progress, android.graphics.Color.rgb(225, 229, 239), 5f)
        val progressDone = RectF(24f, 91f, 24f + (w - 48f) * ((levelIndex + 1f) / levels.size), 98f)
        fillRound(canvas, progressDone, blue, 5f)
        text(canvas, "${levelIndex + 1} OF ${levels.size} LEVELS", 24f, 122f, 11f, muted, true)

        val cardTop = h * .20f
        val card = RectF(20f, cardTop, w - 20f, cardTop + h * .43f)
        fillRound(canvas, card, android.graphics.Color.WHITE, 24f)
        text(canvas, levels[levelIndex].title, w / 2f, cardTop + 42f, 20f, ink, true, true)
        text(canvas, levels[levelIndex].instruction, w / 2f, cardTop + 68f, 13f, muted, false, true)

        val dw = min(w * .43f, 178f)
        val dh = dw * 1.52f
        val dx = (w - dw) / 2f
        val dy = cardTop + 102f
        digitRect = RectF(dx - 22f, dy - 18f, dx + dw + 22f, dy + dh + 18f)
        drawDigit(canvas, dx, dy, dw, dh, currentMask)

        val objectiveY = card.bottom - 27f
        text(canvas, "TARGET", w / 2f - 40f, objectiveY, 10f, muted, true, true)
        text(canvas, levels[levelIndex].target.toString(), w / 2f + 28f, objectiveY + 4f, 20f, green, true, true)

        val infoTop = card.bottom + 20f
        val info = RectF(20f, infoTop, w - 20f, infoTop + 84f)
        fillRound(canvas, info, android.graphics.Color.WHITE, 18f)
        text(canvas, "MOVES", 40f, infoTop + 30f, 11f, muted, true)
        text(canvas, moves.toString(), 40f, infoTop + 62f, 25f, ink, true)
        val status = if (won) "Level complete! Great job." else message
        text(canvas, status, 105f, infoTop + 48f, 12f, if (won) green else muted, won)

        val buttonsY = min(h - 100f, info.bottom + 28f)
        hintRect = RectF(24f, buttonsY, w * .48f - 8f, buttonsY + 54f)
        resetRect = RectF(w * .52f + 8f, buttonsY, w - 24f, buttonsY + 54f)
        fillRound(canvas, hintRect, paleBlue, 15f)
        fillRound(canvas, resetRect, blue, 15f)
        text(canvas, "HINT", hintRect.centerX(), hintRect.centerY() + 5f, 14f, blue, true, true)
        text(canvas, "RESET", resetRect.centerX(), resetRect.centerY() + 5f, 14f, android.graphics.Color.WHITE, true, true)

        if (won) {
            nextRect = RectF(24f, buttonsY + 68f, w - 24f, buttonsY + 124f)
            fillRound(canvas, nextRect, green, 16f)
            text(canvas, if (levelIndex == levels.lastIndex) "PLAY AGAIN" else "NEXT LEVEL  →",
                nextRect.centerX(), nextRect.centerY() + 5f, 15f, android.graphics.Color.WHITE, true, true)
        } else {
            nextRect.setEmpty()
        }

        if (hintShown && !won) {
            text(canvas, "Hint: move the highlighted match to the empty target position.", w / 2f,
                h - 22f, 10f, blue, false, true)
        }
    }

    private fun drawDigit(c: Canvas, x: Float, y: Float, dw: Float, dh: Float, mask: Int) {
        for (s in 0..6) {
            val a = segmentLines[s]
            val x1 = x + a[0] * dw
            val y1 = y + a[1] * dh
            val x2 = x + a[2] * dw
            val y2 = y + a[3] * dh
            if (mask and (1 shl s) != 0) {
                paint.color = if (selectedSegment == s) blue else wood
                paint.strokeWidth = dw * .075f
                paint.strokeCap = Paint.Cap.ROUND
                c.drawLine(x1, y1, x2, y2, paint)
                paint.color = red
                c.drawCircle(x1, y1, dw * .035f, paint)
                c.drawCircle(x2, y2, dw * .035f, paint)
            } else if (selectedSegment >= 0 && s == targetAddedSegment()) {
                paint.color = android.graphics.Color.rgb(190, 207, 245)
                paint.strokeWidth = dw * .045f
                paint.strokeCap = Paint.Cap.ROUND
                c.drawLine(x1, y1, x2, y2, paint)
            }
        }
    }

    private fun targetAddedSegment(): Int {
        val diff = masks[levels[levelIndex].target] and currentMask.inv()
        return if (diff != 0) Integer.numberOfTrailingZeros(diff) else -1
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, size: Float,
                     color: Int, bold: Boolean, center: Boolean = false) {
        paint.color = color
        paint.textSize = size
        paint.typeface = if (bold) android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
            else android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        c.drawText(value, x, y, paint)
    }

    private fun fillRound(c: Canvas, rect: RectF, color: Int, radius: Float) {
        paint.color = color
        paint.style = Paint.Style.FILL
        c.drawRoundRect(rect, radius, radius, paint)
    }

    private fun resetLevel() {
        currentMask = masks[levels[levelIndex].start]
        selectedSegment = -1
        moves = 0
        won = false
        hintShown = false
        message = "Tap a match, then tap an empty spot."
        invalidate()
    }

    private fun completeMove(from: Int, to: Int) {
        currentMask = currentMask and (1 shl from).inv()
        currentMask = currentMask or (1 shl to)
        selectedSegment = -1
        moves++
        if (currentMask == masks[levels[levelIndex].target] && moves == 1) {
            won = true
            val unlocked = maxOf(prefs.getInt("unlocked", 1), min(levelIndex + 2, levels.size))
            prefs.edit().putInt("unlocked", unlocked).apply()
            message = "Level complete!"
        } else {
            message = "Not quite. Try another move or reset."
        }
        invalidate()
    }

    private fun handleSegmentTap(x: Float, y: Float) {
        val dw = min(width * .43f, 178f)
        val dh = dw * 1.52f
        val dx = (width - dw) / 2f
        val dy = height * .20f + 102f
        var hit = -1
        for (s in 0..6) {
            val a = segmentLines[s]
            val x1 = dx + a[0] * dw
            val y1 = dy + a[1] * dh
            val x2 = dx + a[2] * dw
            val y2 = dy + a[3] * dh
            val cx = (x1 + x2) / 2f
            val cy = (y1 + y2) / 2f
            if (abs(x - cx) < dw * .22f && abs(y - cy) < dh * .10f) hit = s
        }
        if (hit < 0) return
        val occupied = currentMask and (1 shl hit) != 0
        if (selectedSegment == -1 && occupied) {
            selectedSegment = hit
            message = "Now choose an empty position."
        } else if (selectedSegment >= 0 && !occupied) {
            completeMove(selectedSegment, hit)
            return
        } else if (occupied) {
            selectedSegment = hit
            message = "Match selected. Choose an empty position."
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        val x = event.x
        val y = event.y
        if (won && nextRect.contains(x, y)) {
            levelIndex = if (levelIndex == levels.lastIndex) 0 else levelIndex + 1
            resetLevel()
            return true
        }
        if (hintRect.contains(x, y)) {
            hintShown = true
            message = "One match must move to the missing segment."
            invalidate()
            return true
        }
        if (resetRect.contains(x, y)) {
            resetLevel()
            return true
        }
        if (!won) handleSegmentTap(x, y)
        return true
    }
}
