package com.carui.tesla13

import android.content.Context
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

    private val lanePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2A3444")
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bodyStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6E7A8E")
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
    }
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0E131B")
        style = Paint.Style.FILL
    }
    private val tirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111318")
        style = Paint.Style.FILL
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9AA5B8")
        strokeWidth = 2.2f
        style = Paint.Style.STROKE
    }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val brakeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val amberGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val amberCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFAA00")
        style = Paint.Style.FILL
    }
    private val headlightCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F8FAFC")
        style = Paint.Style.FILL
    }
    private val taillightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val doorArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.5f
        style = Paint.Style.STROKE
    }
    private val doorPanelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B4252")
        style = Paint.Style.FILL
    }
    private val doorStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3E6AE1")
        strokeWidth = 2f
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
            x, y, 24f,
            Color.parseColor("#BBF59E0B"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, 24f, amberGlowPaint)
        canvas.drawCircle(x, y, 5.5f, amberCorePaint)
    }

    private fun drawParkedFrontFacingCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val scale = (minOf(w / 240f, h / 270f)).coerceAtLeast(0.6f)
        canvas.save()
        canvas.translate(w / 2f, h / 2f)
        canvas.scale(scale, scale)

        if (headlightsOn) {
            beamPaint.shader = LinearGradient(
                0f, -85f, 0f, -155f,
                Color.parseColor("#77E2E8F0"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            val leftBeam = Path().apply {
                moveTo(-36f, -85f); lineTo(-66f, -155f); lineTo(-12f, -155f); lineTo(-22f, -85f); close()
            }
            val rightBeam = Path().apply {
                moveTo(36f, -85f); lineTo(66f, -155f); lineTo(12f, -155f); lineTo(22f, -85f); close()
            }
            canvas.drawPath(leftBeam, beamPaint)
            canvas.drawPath(rightBeam, beamPaint)
        }

        drawParkedSideDoor(canvas, -42f, -34f, -1, animFl, 40f)
        drawParkedSideDoor(canvas, 42f, -34f, 1, animFr, 40f)
        drawParkedSideDoor(canvas, -42f, 16f, -1, animRl, 36f)
        drawParkedSideDoor(canvas, 42f, 16f, 1, animRr, 36f)

        if (animTrunk > 0.01f) {
            doorArcPaint.color = Color.argb((150 * animTrunk).toInt(), 62, 106, 225)
            val arcRect = RectF(-44f, 46f, 44f, 126f)
            canvas.drawArc(arcRect, 0f, 180f, false, doorArcPaint)
            canvas.drawRoundRect(-34f, 84f, 34f, 84f + 26f * animTrunk, 8f, 8f, doorPanelPaint)
            canvas.drawRoundRect(-34f, 84f, 34f, 84f + 26f * animTrunk, 8f, 8f, doorStrokePaint)
        }

        bodyPaint.shader = LinearGradient(
            -42f, -88f, 42f, 88f,
            Color.parseColor("#4B5565"),
            Color.parseColor("#232934"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(-42f, -88f, 42f, 88f, 24f, 24f, bodyPaint)
        canvas.drawRoundRect(-42f, -88f, 42f, 88f, 24f, 24f, bodyStrokePaint)

        canvas.drawRoundRect(-31f, -46f, 31f, -18f, 8f, 8f, glassPaint)
        canvas.drawRoundRect(-25f, -10f, 25f, 36f, 6f, 6f, glassPaint)
        canvas.drawRoundRect(-29f, 44f, 29f, 68f, 6f, 6f, glassPaint)

        if (headlightsOn) {
            canvas.drawRoundRect(-35f, -87f, -19f, -82f, 2f, 2f, headlightCorePaint)
            canvas.drawRoundRect(19f, -87f, 35f, -82f, 2f, 2f, headlightCorePaint)
        }
        taillightPaint.color = if (brakeLightsOn) Color.parseColor("#FF2E2E") else Color.parseColor("#7F1D1D")
        canvas.drawRoundRect(-35f, 82f, -18f, 87f, 2f, 2f, taillightPaint)
        canvas.drawRoundRect(18f, 82f, 35f, 87f, 2f, 2f, taillightPaint)

        // Left / Right / Hazard Turn Signals
        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberCorner(canvas, -39f, -80f)
            drawAmberCorner(canvas, -39f, 80f)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberCorner(canvas, 39f, -80f)
            drawAmberCorner(canvas, 39f, 80f)
        }

        canvas.restore()
    }

    private fun drawParkedSideDoor(
        canvas: Canvas,
        hx: Float,
        hy: Float,
        side: Int,
        openAmt: Float,
        doorLen: Float
    ) {
        if (openAmt <= 0.01f) return
        canvas.save()
        canvas.translate(hx, hy)

        doorArcPaint.color = Color.argb((150 * openAmt).toInt(), 62, 106, 225)
        val arcRect = RectF(-36f, -36f, 36f, 36f)
        if (side < 0) {
            canvas.drawArc(arcRect, 90f, 90f, false, doorArcPaint)
        } else {
            canvas.drawArc(arcRect, 0f, 90f, false, doorArcPaint)
        }

        canvas.rotate(side * -openAmt * 55f)
        val left = if (side < 0) -7f else 0f
        val right = if (side < 0) 0f else 7f
        canvas.drawRoundRect(left, 0f, right, doorLen, 3f, 3f, doorPanelPaint)
        canvas.drawRoundRect(left, 0f, right, doorLen, 3f, 3f, doorStrokePaint)
        canvas.restore()
    }

    private fun drawDriving3QuarterCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        drawPerspectiveLanes(canvas, w, h)
        if (mrccActive) {
            drawMrccOverlay(canvas, w, h)
        }

        val cx = w * 0.48f
        val cy = h * 0.56f
        val scale = (minOf(w, h) / 300f).coerceAtLeast(0.6f)

        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)

        if (headlightsOn) {
            val beamPath = Path().apply {
                moveTo(92f, -12f); lineTo(245f, -75f); lineTo(255f, 12f); lineTo(86f, 8f); close()
            }
            beamPaint.shader = LinearGradient(
                90f, -6f, 245f, -35f,
                Color.parseColor("#99E2E8F0"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(beamPath, beamPaint)
        }

        val bodyPath = Path().apply {
            moveTo(-102f, 18f)
            quadTo(-108f, -18f, -72f, -38f)
            lineTo(-22f, -52f)
            quadTo(28f, -54f, 68f, -32f)
            lineTo(98f, -14f)
            quadTo(106f, 4f, 94f, 22f)
            lineTo(-86f, 44f)
            quadTo(-100f, 38f, -102f, 18f)
            close()
        }
        bodyPaint.shader = LinearGradient(
            -90f, -50f, 90f, 40f,
            Color.parseColor("#475163"),
            Color.parseColor("#232934"),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(bodyPath, bodyPaint)
        canvas.drawPath(bodyPath, bodyStrokePaint)

        val sideGlass = Path().apply {
            moveTo(-58f, -22f); lineTo(-14f, -40f); lineTo(40f, -36f); lineTo(62f, -18f); lineTo(-48f, -4f); close()
        }
        canvas.drawPath(sideGlass, glassPaint)

        if (headlightsOn) {
            canvas.drawCircle(92f, -6f, 5.5f, headlightCorePaint)
        }

        drawWheel(canvas, -58f, 44f, 22f)
        drawWheel(canvas, 62f, 28f, 20f)

        if (brakeLightsOn) {
            brakeGlowPaint.shader = RadialGradient(
                -94f, 12f, 42f,
                Color.parseColor("#CCEF4444"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(-94f, 12f, 42f, brakeGlowPaint)
            taillightPaint.color = Color.parseColor("#FF2E2E")
        } else {
            taillightPaint.color = Color.parseColor("#7F1D1D")
        }
        canvas.drawRoundRect(-100f, 4f, -84f, 16f, 4f, 4f, taillightPaint)

        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberCorner(canvas, -96f, -4f)
            drawAmberCorner(canvas, 82f, -20f)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberCorner(canvas, -84f, 24f)
            drawAmberCorner(canvas, 92f, 8f)
        }

        canvas.restore()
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
            textSize = 26f
            isFakeBoldText = true
        }

        // Blue MRCC lane guides
        canvas.drawLine(w * 0.25f, h * 0.80f, w * 0.84f, h * 0.22f, mrccBlue)
        canvas.drawLine(w * 0.42f, h * 0.90f, w * 0.95f, h * 0.32f, mrccBlue)

        // Lead car silhouette ahead
        val lx = w * 0.74f
        val ly = h * 0.30f
        canvas.drawRoundRect(lx - 26f, ly - 16f, lx + 26f, ly + 14f, 10f, 10f, leadFill)
        canvas.drawRoundRect(lx - 26f, ly - 16f, lx + 26f, ly + 14f, 10f, 10f, mrccBlue)

        // Distance gap bars (1..4)
        for (i in 1..mrccGapLevel) {
            val t = i * 0.16f
            val bx = w * 0.54f + (lx - w * 0.54f) * t
            val by = h * 0.48f + (ly - h * 0.48f) * t
            canvas.drawLine(bx - 12f, by + 6f, bx + 12f, by - 6f, mrccBlue)
        }

        // MRCC Set Speed badge
        canvas.drawRoundRect(w * 0.62f, 14f, w * 0.96f, 54f, 14f, 14f, leadFill)
        canvas.drawText("MRCC ${mrccSetSpeed}", w * 0.65f, 43f, badgeText)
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

    private fun drawWheel(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        canvas.drawCircle(cx, cy, r, tirePaint)
        canvas.drawCircle(cx, cy, r * 0.68f, rimPaint)
        for (i in 0 until 5) {
            val rad = Math.toRadians((wheelAngleDeg + i * 72f).toDouble())
            val sx = cx + (r * 0.65f * cos(rad)).toFloat()
            val sy = cy + (r * 0.65f * sin(rad)).toFloat()
            canvas.drawLine(cx, cy, sx, sy, rimPaint)
        }
        canvas.drawCircle(cx, cy, 4f, rimPaint)
    }
}
