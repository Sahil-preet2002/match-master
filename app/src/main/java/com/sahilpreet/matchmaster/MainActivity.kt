package com.sahilpreet.matchmaster

import android.app.Activity
import android.os.Bundle
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(248, 249, 252)
        window.navigationBarColor = android.graphics.Color.rgb(248, 249, 252)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContentView(GameView(this))
    }
}

private class GameView(context: android.content.Context) : View(context) {
    private val digits = intArrayOf(0b1001111, 0b1111101, 0b1101111)
    private val initial = digits.copyOf()
    private val selected = BooleanArray(3 * 7)
    private var selectedIndex = -1
    private var moves = 0
    private var message = "Tap a matchstick, then an empty slot."
    private val bg = android.graphics.Color.rgb(248, 249, 252)
    private val ink = android.graphics.Color.rgb(23, 37, 84)
    private val blue = android.graphics.Color.rgb(37, 99, 235)
    private val wood = android.graphics.Color.rgb(190, 126, 65)
    private val red = android.graphics.Color.rgb(194, 54, 65)
    private val muted = android.graphics.Color.rgb(103, 112, 132)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    private val segments = arrayOf(
        floatArrayOf(.18f, 0f, .82f, 0f), floatArrayOf(.88f, .08f, .88f, .46f),
        floatArrayOf(.88f, .54f, .88f, .92f), floatArrayOf(.18f, 1f, .82f, 1f),
        floatArrayOf(.12f, .54f, .12f, .92f), floatArrayOf(.12f, .08f, .12f, .46f),
        floatArrayOf(.18f, .5f, .82f, .5f)
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(bg)
        val w = width.toFloat()
        val h = height.toFloat()
        text(canvas, "MATCH MASTER", 26f, 58f, 27f, ink, true)
        text(canvas, "MATCHSTICK PUZZLE", 26f, 88f, 12f, muted, true)

        val dw = min(w * .205f, 105f)
        val dh = dw * 1.48f
        val gap = dw * .20f
        val total = dw * 3 + gap * 2
        val sx = (w - total) / 2f
        val sy = h * .31f
        for (d in 0..2) {
            val ox = sx + d * (dw + gap)
            for (s in 0..6) if (digits[d] and (1 shl s) != 0) {
                drawStick(canvas, ox, sy, dw, dh, s, selectedIndex == d * 7 + s)
            }
            p.color = muted
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.5f
            canvas.drawRoundRect(RectF(ox - 5, sy - 12, ox + dw + 5, sy + dh + 12), 12f, 12f, p)
            p.style = Paint.Style.FILL
        }

        val panelTop = sy + dh + 54f
        p.color = android.graphics.Color.WHITE
        canvas.drawRoundRect(RectF(20f, panelTop, w - 20f, panelTop + 112f), 20f, 20f, p)
        text(canvas, "MOVES", 40f, panelTop + 38f, 13f, muted, true)
        text(canvas, moves.toString(), 40f, panelTop + 78f, 29f, ink, true)
        text(canvas, message, 40f, panelTop + 100f, 12f, muted, false)

        val button = resetRect()
        p.color = blue
        canvas.drawRoundRect(button, 16f, 16f, p)
        text(canvas, "RESET PUZZLE", w / 2f, button.centerY() + 6f, 16f, android.graphics.Color.WHITE, true, true)
        text(canvas, "Select one stick, then choose an empty segment.", w / 2f, h - 28f, 12f, muted, false, true)
    }

    private fun drawStick(c: Canvas, ox: Float, oy: Float, dw: Float, dh: Float, s: Int, isSelected: Boolean) {
        val a = segments[s]
        val x1 = ox + a[0] * dw; val y1 = oy + a[1] * dh
        val x2 = ox + a[2] * dw; val y2 = oy + a[3] * dh
        p.color = if (isSelected) blue else wood
        p.strokeWidth = dw * .085f
        p.strokeCap = Paint.Cap.ROUND
        c.drawLine(x1, y1, x2, y2, p)
        p.color = red
        c.drawCircle(x1, y1, dw * .045f, p)
        c.drawCircle(x2, y2, dw * .045f, p)
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean, center: Boolean = false) {
        p.color = color; p.textSize = size; p.typeface = if (bold) android.graphics.Typeface.create("sans-serif",  android.graphics.Typeface.BOLD) else android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        p.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        c.drawText(value, x, y, p)
    }

    private fun resetRect(): RectF = RectF(width * .20f, height * .82f, width * .80f, height * .82f + 58f)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        val x = event.x; val y = event.y
        if (resetRect().contains(x, y)) {
            digits.indices.forEach { digits[it] = initial[it] }
            selectedIndex = -1; moves = 0; message = "Puzzle reset. Try another move."
            invalidate(); return true
        }
        val dw = min(width * .205f, 105f); val dh = dw * 1.48f; val gap = dw * .20f
        val sx = (width - (dw * 3 + gap * 2)) / 2f; val sy = height * .31f
        var hit = -1
        for (d in 0..2) for (s in 0..6) {
            val a = segments[s]; val cx = sx + d * (dw + gap) + (a[0] + a[2]) * dw / 2f
            val cy = sy + (a[1] + a[3]) * dh / 2f
            if (kotlin.math.abs(x - cx) < dw * .23f && kotlin.math.abs(y - cy) < dh * .10f) hit = d * 7 + s
        }
        if (hit >= 0) {
            val d = hit / 7; val s = hit % 7; val occupied = digits[d] and (1 shl s) != 0
            if (selectedIndex == -1 && occupied) {
                selectedIndex = hit; message = "Now tap an empty segment."
            } else if (selectedIndex >= 0 && !occupied) {
                val fromD = selectedIndex / 7; val fromS = selectedIndex % 7
                digits[fromD] = digits[fromD] and (1 shl fromS).inv()
                digits[d] = digits[d] or (1 shl s)
                selectedIndex = -1; moves++; message = "Match moved. Keep experimenting!"
            } else if (occupied) {
                selectedIndex = hit; message = "Selected. Choose an empty segment."
            }
        }
        invalidate()
        return true
    }
}
