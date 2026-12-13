package com.carui.tesla13

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class Cx5VehicleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var isParked: Boolean = true
        set(value) { field = value; invalidate() }

    var speedKmh: Float = 0f
    var headlightsOn: Boolean = true
        set(value) { field = value; invalidate() }
    var brakeLightsOn: Boolean = false
        set(value) { field = value; invalidate() }

    var turnLeftOn: Boolean = false
        set(value) { field = value; invalidate() }
    var turnRightOn: Boolean = false
        set(value) { field = value; invalidate() }
    var hazardOn: Boolean = false
        set(value) { field = value; invalidate() }

    var mrccActive: Boolean = false
        set(value) { field = value; invalidate() }
    var mrccSetSpeed: Int = 100
        set(value) { field = value; invalidate() }
    var mrccGapLevel: Int = 3
        set(value) { field = value.coerceIn(1, 4); invalidate() }

    var doorFlOpen: Boolean = false
        set(value) { field = value; invalidate() }
    var doorFrOpen: Boolean = false
        set(value) { field = value; invalidate() }
    var doorRlOpen: Boolean = false
        set(value) { field = value; invalidate() }
    var doorRrOpen: Boolean = false
        set(value) { field = value; invalidate() }
    var doorTrunkOpen: Boolean = false
        set(value) { field = value; invalidate() }

    private var animFl = 0f
    private var animFr = 0f
    private var animRl = 0f
    private var animRr = 0f
    private var animTrunk = 0f

    private var wheelAngleDeg = 0f
    private var laneOffset = 0f
    private var lastFrameMs = System.currentTimeMillis()

    private val parkedBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_parked)
    }
    private val drivingBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_driving)
    }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val lanePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2A3444")
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B0BAC9")
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
    }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val brakeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val amberGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val amberCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFAA00")
        style = Paint.Style.FILL
    }
    private val doorArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 3f
        style = Paint.Style.STROKE
    }
    private val doorPanelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475163")
        style = Paint.Style.FILL
    }
    private val doorStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3E6AE1")
        strokeWidth = 2.2f
        style = Paint.Style.STROKE
    }

    fun setAllDoorsOpen(open: Boolean) {
        doorFlOpen = open
        doorFrOpen = open
        doorRlOpen = open
        doorRrOpen = open
        doorTrunkOpen = open
        invalidate()
    }

    fun areAnyDoorsOpen(): Boolean =
        doorFlOpen || doorFrOpen || doorRlOpen || doorRrOpen || doorTrunkOpen

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = System.currentTimeMillis()
        val dt = ((now - lastFrameMs).coerceIn(1L, 100L)) / 1000f
        lastFrameMs = now

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val anySignal = turnLeftOn || turnRightOn || hazardOn
        val blinkPhaseOn = anySignal && ((now / 450L) % 2L == 0L)

        var needsMoreFrames = anySignal

        if (isParked) {
            animFl = stepAnim(animFl, if (doorFlOpen) 1f else 0f)
            animFr = stepAnim(animFr, if (doorFrOpen) 1f else 0f)
            animRl = stepAnim(animRl, if (doorRlOpen) 1f else 0f)
            animRr = stepAnim(animRr, if (doorRrOpen) 1f else 0f)
            animTrunk = stepAnim(animTrunk, if (doorTrunkOpen) 1f else 0f)

            if (isDoorAnimating()) needsMoreFrames = true
            drawParkedFrontFacingCx5(canvas, w, h, blinkPhaseOn)
        } else {
            if (speedKmh > 0.5f) {
                wheelAngleDeg = (wheelAngleDeg + speedKmh * 12f * dt) % 360f
                laneOffset = (laneOffset + speedKmh * 3.2f * dt) % 80f
                needsMoreFrames = true
            }
            drawDriving3QuarterCx5(canvas, w, h, blinkPhaseOn)
        }

        if (needsMoreFrames) {
            postInvalidateOnAnimation()
        }
    }

    private fun stepAnim(current: Float, target: Float): Float {
        val next = current + (target - current) * 0.18f
        return if (kotlin.math.abs(target - next) < 0.01f) target else next
    }

    private fun isDoorAnimating(): Boolean {
        return (animFl != (if (doorFlOpen) 1f else 0f)) ||
            (animFr != (if (doorFrOpen) 1f else 0f)) ||
            (animRl != (if (doorRlOpen) 1f else 0f)) ||
            (animRr != (if (doorRrOpen) 1f else 0f)) ||
            (animTrunk != (if (doorTrunkOpen) 1f else 0f))
    }

    private fun drawAmberCorner(canvas: Canvas, x: Float, y: Float) {
        amberGlowPaint.shader = RadialGradient(
            x, y, 28f,
            Color.parseColor("#CCF59E0B"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, 28f, amberGlowPaint)
        canvas.drawCircle(x, y, 6f, amberCorePaint)
    }

    private fun drawParkedFrontFacingCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val size = minOf(w, h) * 0.96f
        val left = (w - size) / 2f
        val top = (h - size) / 2f
        val cx = w / 2f
        val cy = h / 2f
        val s = size / 300f

        // Headlight beams upward
        if (headlightsOn) {
            beamPaint.shader = LinearGradient(
                cx, cy - 95f * s, cx, cy - 165f * s,
                Color.parseColor("#88E2E8F0"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            val lBeam = Path().apply {
                moveTo(cx - 38f * s, cy - 98f * s)
                lineTo(cx - 72f * s, cy - 165f * s)
                lineTo(cx - 12f * s, cy - 165f * s)
                lineTo(cx - 22f * s, cy - 98f * s)
                close()
            }
            val rBeam = Path().apply {
                moveTo(cx + 38f * s, cy - 98f * s)
                lineTo(cx + 72f * s, cy - 165f * s)
                lineTo(cx + 12f * s, cy - 165f * s)
                lineTo(cx + 22f * s, cy - 98f * s)
                close()
            }
            canvas.drawPath(lBeam, beamPaint)
            canvas.drawPath(rBeam, beamPaint)
        }

        // 4 Side Doors + Rear Tailgate behind/around the 3D car
        drawParkedSideDoor(canvas, cx - 44f * s, cy - 34f * s, -1, animFl, 42f * s, s)
        drawParkedSideDoor(canvas, cx + 44f * s, cy - 34f * s, 1, animFr, 42f * s, s)
        drawParkedSideDoor(canvas, cx - 44f * s, cy + 16f * s, -1, animRl, 38f * s, s)
        drawParkedSideDoor(canvas, cx + 44f * s, cy + 16f * s, 1, animRr, 38f * s, s)

        if (animTrunk > 0.01f) {
            doorArcPaint.color = Color.argb((180 * animTrunk).toInt(), 62, 106, 225)
            val arcRect = RectF(cx - 46f * s, cy + 68f * s, cx + 46f * s, cy + 136f * s)
            canvas.drawArc(arcRect, 0f, 180f, false, doorArcPaint)
            canvas.drawRoundRect(
                cx - 34f * s, cy + 100f * s,
                cx + 34f * s, cy + (100f + 26f * animTrunk) * s,
                8f * s, 8f * s, doorPanelPaint
            )
            canvas.drawRoundRect(
                cx - 34f * s, cy + 100f * s,
                cx + 34f * s, cy + (100f + 26f * animTrunk) * s,
                8f * s, 8f * s, doorStrokePaint
            )
        }

        // Draw 3D CX-5 Parked Bitmap
        canvas.drawBitmap(parkedBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

        // Brake taillight glow
        if (brakeLightsOn) {
            brakeGlowPaint.shader = RadialGradient(
                cx - 32f * s, cy + 96f * s, 26f * s,
                Color.parseColor("#CCEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx - 32f * s, cy + 96f * s, 26f * s, brakeGlowPaint)
            brakeGlowPaint.shader = RadialGradient(
                cx + 32f * s, cy + 96f * s, 26f * s,
                Color.parseColor("#CCEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx + 32f * s, cy + 96f * s, 26f * s, brakeGlowPaint)
        }

        // 4-Corner Amber Turn Signals / Hazard
        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 40f * s, cy - 92f * s)
            drawAmberCorner(canvas, cx - 40f * s, cy + 92f * s)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberCorner(canvas, cx + 40f * s, cy - 92f * s)
            drawAmberCorner(canvas, cx + 40f * s, cy + 92f * s)
        }
    }

    private fun drawParkedSideDoor(
        canvas: Canvas,
        hx: Float,
        hy: Float,
        side: Int,
        openAmt: Float,
        doorLen: Float,
        s: Float
    ) {
        if (openAmt <= 0.01f) return
        canvas.save()
        canvas.translate(hx, hy)

        doorArcPaint.color = Color.argb((170 * openAmt).toInt(), 62, 106, 225)
        val arcRect = RectF(-36f * s, -36f * s, 36f * s, 36f * s)
        if (side < 0) {
            canvas.drawArc(arcRect, 90f, 90f, false, doorArcPaint)
        } else {
            canvas.drawArc(arcRect, 0f, 90f, false, doorArcPaint)
        }

        canvas.rotate(side * -openAmt * 55f)
        val l = if (side < 0) -7f * s else 0f
        val r = if (side < 0) 0f else 7f * s
        canvas.drawRoundRect(l, 0f, r, doorLen, 3f * s, 3f * s, doorPanelPaint)
        canvas.drawRoundRect(l, 0f, r, doorLen, 3f * s, 3f * s, doorStrokePaint)
        canvas.restore()
    }

    private fun drawDriving3QuarterCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        drawPerspectiveLanes(canvas, w, h)
        if (mrccActive) {
            drawMrccOverlay(canvas, w, h)
        }

        val size = minOf(w, h) * 0.92f
        val left = (w - size) * 0.45f
        val top = (h - size) * 0.56f
        val cx = left + size / 2f
        val cy = top + size / 2f
        val s = size / 300f

        // Headlight beam projecting forward-right
        if (headlightsOn) {
            val beamPath = Path().apply {
                moveTo(cx + 104f * s, cy + 6f * s)
                lineTo(cx + 225f * s, cy - 36f * s)
                lineTo(cx + 235f * s, cy + 32f * s)
                lineTo(cx + 98f * s, cy + 24f * s)
                close()
            }
            beamPaint.shader = LinearGradient(
                cx + 100f * s, cy + 12f * s, cx + 225f * s, cy,
                Color.parseColor("#99E2E8F0"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawPath(beamPath, beamPaint)
        }

        // Draw 3D CX-5 Driving Bitmap
        canvas.drawBitmap(drivingBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

        // Subtle rotating spoke overlay on side wheels when moving
        if (speedKmh > 0.5f) {
            drawWheelSpinOverlay(canvas, cx + 14f * s, cy + 44f * s, 21f * s)
            drawWheelSpinOverlay(canvas, cx + 102f * s, cy + 28f * s, 16f * s)
        }

        // Brake light glow
        if (brakeLightsOn) {
            brakeGlowPaint.shader = RadialGradient(
                cx - 28f * s, cy - 6f * s, 32f * s,
                Color.parseColor("#CCEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx - 28f * s, cy - 6f * s, 32f * s, brakeGlowPaint)
        }

        // Turn signals / hazard
        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 108f * s, cy - 8f * s)
            drawAmberCorner(canvas, cx + 88f * s, cy - 12f * s)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 18f * s, cy - 8f * s)
            drawAmberCorner(canvas, cx + 108f * s, cy + 8f * s)
        }
    }

    private fun drawWheelSpinOverlay(canvas: Canvas, wx: Float, wy: Float, r: Float) {
        for (i in 0 until 5) {
            val rad = Math.toRadians((wheelAngleDeg + i * 72f).toDouble())
            val sx = wx + (r * 0.85f * cos(rad)).toFloat()
            val sy = wy + (r * 0.85f * sin(rad)).toFloat()
            canvas.drawLine(wx, wy, sx, sy, rimPaint)
        }
    }

    private fun drawMrccOverlay(canvas: Canvas, w: Float, h: Float) {
        val mrccBlue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3E6AE1")
            strokeWidth = 5f
            style = Paint.Style.STROKE
        }
        val leadFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#603E6AE1")
            style = Paint.Style.FILL
        }
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            isFakeBoldText = true
        }

        canvas.drawLine(w * 0.25f, h * 0.80f, w * 0.84f, h * 0.22f, mrccBlue)
        canvas.drawLine(w * 0.42f, h * 0.90f, w * 0.95f, h * 0.32f, mrccBlue)

        val lx = w * 0.74f
        val ly = h * 0.28f
        canvas.drawRoundRect(lx - 24f, ly - 14f, lx + 24f, ly + 12f, 8f, 8f, leadFill)
        canvas.drawRoundRect(lx - 24f, ly - 14f, lx + 24f, ly + 12f, 8f, 8f, mrccBlue)

        for (i in 1..mrccGapLevel) {
            val t = i * 0.16f
            val bx = w * 0.54f + (lx - w * 0.54f) * t
            val by = h * 0.48f + (ly - h * 0.48f) * t
            canvas.drawLine(bx - 12f, by + 6f, bx + 12f, by - 6f, mrccBlue)
        }

        canvas.drawRoundRect(w * 0.62f, 10f, w * 0.96f, 46f, 12f, 12f, leadFill)
        canvas.drawText("MRCC ${mrccSetSpeed}", w * 0.65f, 36f, badgeText)
    }

    private fun drawPerspectiveLanes(canvas: Canvas, w: Float, h: Float) {
        val startX = w * 0.15f
        val endX = w * 0.92f
        val startY = h * 0.85f
        val endY = h * 0.25f

        for (i in -1..5) {
            val t0 = ((i * 80f - laneOffset) / 400f).coerceIn(0f, 1f)
            val t1 = (((i * 80f + 36f) - laneOffset) / 400f).coerceIn(0f, 1f)
            if (t1 > t0) {
                val x0 = startX + (endX - startX) * t0
                val y0 = startY + (endY - startY) * t0
                val x1 = startX + (endX - startX) * t1
                val y1 = startY + (endY - startY) * t1
                canvas.drawLine(x0 - 40f, y0 + 25f, x1 - 40f, y1 + 25f, lanePaint)
                canvas.drawLine(x0 + 55f, y0 - 20f, x1 + 55f, y1 - 20f, lanePaint)
            }
        }
    }
}
