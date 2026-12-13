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
    private var lanePhase = 0f
    private var bouncePhase = 0f
    private var lastFrameMs = System.currentTimeMillis()

    private val parkedBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_parked)
    }
    private val drivingBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_driving)
    }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val lanePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val rimSpinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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
                wheelAngleDeg = (wheelAngleDeg + speedKmh * 16f * dt) % 360f
                lanePhase = (lanePhase + (speedKmh * 0.014f + 0.15f) * dt) % 1f
                bouncePhase = (bouncePhase + (speedKmh * 0.22f + 2.5f) * dt) % (Math.PI.toFloat() * 2f)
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

    private fun drawAmberCorner(canvas: Canvas, x: Float, y: Float, radius: Float = 26f) {
        amberGlowPaint.shader = RadialGradient(
            x, y, radius,
            Color.parseColor("#DDF59E0B"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, radius, amberGlowPaint)
        canvas.drawCircle(x, y, radius * 0.22f, amberCorePaint)
    }

    private fun drawParkedFrontFacingCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val size = minOf(w, h) * 0.96f
        val left = (w - size) / 2f
        val top = (h - size) / 2f
        val cx = w / 2f
        val cy = h / 2f
        val s = size / 300f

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

        canvas.drawBitmap(parkedBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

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
        // 1. Clean perspective road lanes (positioned strictly around the car, never cutting through it)
        drawPerspectiveRoad(canvas, w, h)

        // 2. MRCC Lead vehicle & distance bars ahead in the lane
        if (mrccActive) {
            drawMrccOverlay(canvas, w, h)
        }

        // Subtle suspension bounce proportional to speed
        val bounceY = if (speedKmh > 1f) sin(bouncePhase) * (1.2f + (speedKmh / 120f) * 1.4f) else 0f

        val size = minOf(w, h) * 0.86f
        val left = (w - size) * 0.36f
        val top = (h - size) * 0.62f + bounceY
        val cx = left + size / 2f
        val cy = top + size / 2f
        val s = size / 300f

        // 3. Soft ground shadow beneath the car
        shadowPaint.shader = RadialGradient(
            cx + 4f * s, cy + 48f * s, 108f * s,
            Color.parseColor("#BB04070D"), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.scale(1.2f, 0.45f, cx + 4f * s, cy + 48f * s)
        canvas.drawCircle(cx + 4f * s, cy + 48f * s, 96f * s, shadowPaint)
        canvas.restore()

        // 4. Perspective LED headlight beams projecting forward-up-right along the lane
        if (headlightsOn) {
            val beamLeft = Path().apply {
                moveTo(cx + 96f * s, cy - 8f * s)
                lineTo(cx + 235f * s, cy - 72f * s)
                lineTo(cx + 250f * s, cy - 26f * s)
                lineTo(cx + 94f * s, cy + 4f * s)
                close()
            }
            val beamRight = Path().apply {
                moveTo(cx + 114f * s, cy + 6f * s)
                lineTo(cx + 260f * s, cy - 42f * s)
                lineTo(cx + 272f * s, cy + 10f * s)
                lineTo(cx + 110f * s, cy + 18f * s)
                close()
            }
            beamPaint.shader = LinearGradient(
                cx + 96f * s, cy, cx + 255f * s, cy - 42f * s,
                Color.parseColor("#66DCE8FF"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawPath(beamLeft, beamPaint)
            canvas.drawPath(beamRight, beamPaint)
        }

        // 5. Draw 3D CX-5 Driving Bitmap (after road lines so car sits cleanly on top)
        canvas.drawBitmap(drivingBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

        // 6. Subtle motion blur arcs inside the wheel rims (perspective-squashed, no crude X lines)
        if (speedKmh > 1f) {
            drawWheelMotionBlur(canvas, cx + 18f * s, cy + 44f * s, 18f * s)
            drawWheelMotionBlur(canvas, cx + 100f * s, cy + 24f * s, 14f * s)
        }

        // 7. Dual brake light glow on rear taillights
        if (brakeLightsOn) {
            val leftTailX = cx - 84f * s
            val leftTailY = cy - 12f * s
            val rightTailX = cx - 22f * s
            val rightTailY = cy - 4f * s

            brakeGlowPaint.shader = RadialGradient(
                leftTailX, leftTailY, 26f * s,
                Color.parseColor("#DDEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(leftTailX, leftTailY, 26f * s, brakeGlowPaint)

            brakeGlowPaint.shader = RadialGradient(
                rightTailX, rightTailY, 30f * s,
                Color.parseColor("#EEEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(rightTailX, rightTailY, 30f * s, brakeGlowPaint)
        }

        // 8. 4-corner amber turn signals / hazard
        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 92f * s, cy - 10f * s, 22f * s)
            drawAmberCorner(canvas, cx + 88f * s, cy - 12f * s, 20f * s)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 20f * s, cy - 4f * s, 24f * s)
            drawAmberCorner(canvas, cx + 114f * s, cy + 6f * s, 22f * s)
        }
    }

    private fun drawWheelMotionBlur(canvas: Canvas, wx: Float, wy: Float, r: Float) {
        val alpha = ((speedKmh / 100f).coerceIn(0.2f, 0.75f) * 140).toInt()
        rimSpinPaint.color = Color.argb(alpha, 205, 218, 238)
        rimSpinPaint.strokeWidth = 2.6f

        canvas.save()
        canvas.translate(wx, wy)
        // Match 3/4 perspective ellipse of the CX-5 wheels
        canvas.scale(0.68f, 1.0f)
        val oval = RectF(-r * 0.78f, -r * 0.78f, r * 0.78f, r * 0.78f)
        canvas.drawArc(oval, wheelAngleDeg, 75f, false, rimSpinPaint)
        canvas.drawArc(oval, wheelAngleDeg + 180f, 75f, false, rimSpinPaint)
        rimSpinPaint.alpha = alpha / 2
        val innerOval = RectF(-r * 0.48f, -r * 0.48f, r * 0.48f, r * 0.48f)
        canvas.drawArc(innerOval, -wheelAngleDeg * 1.3f, 95f, false, rimSpinPaint)
        canvas.restore()
    }

    private fun drawPerspectiveRoad(canvas: Canvas, w: Float, h: Float) {
        // Left & right lane boundaries converging toward upper-right vanishing area
        // Kept outside the car body silhouette for clean separation
        val leftStartX = w * 0.04f
        val leftStartY = h * 0.72f
        val leftEndX = w * 0.72f
        val leftEndY = h * 0.16f

        val rightStartX = w * 0.36f
        val rightStartY = h * 0.96f
        val rightEndX = w * 0.98f
        val rightEndY = h * 0.28f

        // Subtle continuous road glow under MRCC
        val baseColor = if (mrccActive) Color.parseColor("#3E6AE1") else Color.parseColor("#334155")

        val segments = 6
        for (i in 0 until segments) {
            val rawT = ((i.toFloat() / segments) - lanePhase + 1f) % 1f
            // Non-linear perspective spacing (faster/longer near camera, tighter near horizon)
            val t0 = rawT * rawT * 0.65f + rawT * 0.35f
            val t1 = (t0 + 0.085f * (1f - t0 * 0.6f)).coerceAtMost(1f)
            if (t1 <= t0) continue

            val alpha = ((1f - t0) * if (mrccActive) 210f else 150f).toInt().coerceIn(15, 220)
            lanePaint.color = Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            lanePaint.strokeWidth = (5.5f * (1f - t0 * 0.65f)).coerceAtLeast(1.8f)

            val lx0 = leftStartX + (leftEndX - leftStartX) * t0
            val ly0 = leftStartY + (leftEndY - leftStartY) * t0
            val lx1 = leftStartX + (leftEndX - leftStartX) * t1
            val ly1 = leftStartY + (leftEndY - leftStartY) * t1
            canvas.drawLine(lx0, ly0, lx1, ly1, lanePaint)

            val rx0 = rightStartX + (rightEndX - rightStartX) * t0
            val ry0 = rightStartY + (rightEndY - rightStartY) * t0
            val rx1 = rightStartX + (rightEndX - rightStartX) * t1
            val ry1 = rightStartY + (rightEndY - rightStartY) * t1
            canvas.drawLine(rx0, ry0, rx1, ry1, lanePaint)
        }
    }

    private fun drawMrccOverlay(canvas: Canvas, w: Float, h: Float) {
        val mrccLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#883E6AE1")
            strokeWidth = 3.2f
            style = Paint.Style.STROKE
        }
        val leadFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#553E6AE1")
            style = Paint.Style.FILL
        }
        val leadStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CC60A5FA")
            strokeWidth = 2.6f
            style = Paint.Style.STROKE
        }
        val tailDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEEF4444")
            style = Paint.Style.FILL
        }
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CC1E3A8A")
            style = Paint.Style.FILL
        }
        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#60A5FA")
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            isFakeBoldText = true
        }

        // Soft continuous MRCC lane guide rails
        canvas.drawLine(w * 0.04f, h * 0.72f, w * 0.72f, h * 0.16f, mrccLine)
        canvas.drawLine(w * 0.36f, h * 0.96f, w * 0.98f, h * 0.28f, mrccLine)

        // Lead vehicle centered in the lane ahead (upper-right)
        val lx = w * 0.76f
        val ly = h * 0.25f
        val leadBody = Path().apply {
            moveTo(lx - 26f, ly + 8f)
            lineTo(lx - 22f, ly - 8f)
            lineTo(lx - 10f, ly - 15f)
            lineTo(lx + 14f, ly - 15f)
            lineTo(lx + 24f, ly - 6f)
            lineTo(lx + 26f, ly + 8f)
            close()
        }
        canvas.drawPath(leadBody, leadFill)
        canvas.drawPath(leadBody, leadStroke)
        canvas.drawCircle(lx - 16f, ly + 2f, 3.2f, tailDotPaint)
        canvas.drawCircle(lx + 16f, ly + 2f, 3.2f, tailDotPaint)

        // Perspective MRCC gap bars between ego CX-5 front and lead car
        val gapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CC60A5FA")
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        for (i in 1..mrccGapLevel) {
            val t = i * 0.17f
            val bx = w * 0.56f + (lx - w * 0.56f) * t
            val by = h * 0.42f + (ly - h * 0.42f) * t
            val halfSpan = (20f * (1f - t * 0.45f))
            canvas.drawLine(bx - halfSpan, by + halfSpan * 0.35f, bx + halfSpan, by - halfSpan * 0.35f, gapPaint)
        }

        // Clean top-right MRCC speed pill
        val pillRect = RectF(w * 0.64f, 8f, w * 0.97f, 44f)
        canvas.drawRoundRect(pillRect, 18f, 18f, badgeBg)
        canvas.drawRoundRect(pillRect, 18f, 18f, badgeBorder)
        canvas.drawText("MRCC  $mrccSetSpeed", w * 0.68f, 33f, badgeText)
    }
}
