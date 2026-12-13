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

    private var animDoors = 0f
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
    private val laneBluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B82F6")
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val laneDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val brakeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val amberGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val amberCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FACC15")
        style = Paint.Style.FILL
    }
    private val blindSpotArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FACC15")
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val calloutLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }
    private val calloutTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        textSize = 21f
        isFakeBoldText = true
    }
    private val calloutSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#60A5FA")
        textSize = 18f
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
            val targetDoors = if (areAnyDoorsOpen()) 1f else 0f
            val next = animDoors + (targetDoors - animDoors) * 0.18f
            animDoors = if (kotlin.math.abs(targetDoors - next) < 0.01f) targetDoors else next
            if (animDoors != targetDoors) needsMoreFrames = true

            drawTeslaParked3QuarterCx5(canvas, w, h, blinkPhaseOn)
        } else {
            if (speedKmh > 0.5f) {
                lanePhase = (lanePhase + (speedKmh * 0.018f + 0.25f) * dt) % 1f
                bouncePhase = (bouncePhase + (speedKmh * 0.20f + 2.0f) * dt) % (Math.PI.toFloat() * 2f)
                needsMoreFrames = true
            }
            drawTeslaDrivingRearCx5(canvas, w, h, blinkPhaseOn)
        }

        if (needsMoreFrames) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawAmberCorner(canvas: Canvas, x: Float, y: Float, radius: Float = 24f) {
        amberGlowPaint.shader = RadialGradient(
            x, y, radius,
            Color.parseColor("#DDFACC15"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, radius, amberGlowPaint)
        canvas.drawCircle(x, y, radius * 0.22f, amberCorePaint)
    }

    /**
     * P 檔停車狀態：參考 Tesla 3/4 左前俯視風格 + 簡潔垂直標註線
     */
    private fun drawTeslaParked3QuarterCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val size = minOf(w, h) * 0.92f
        val left = (w - size) / 2f
        val top = (h - size) * 0.58f
        val cx = left + size / 2f
        val cy = top + size / 2f
        val s = size / 300f

        // Soft floor shadow
        shadowPaint.shader = RadialGradient(
            cx, cy + 48f * s, 118f * s,
            Color.parseColor("#C8030508"), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.scale(1.25f, 0.42f, cx, cy + 48f * s)
        canvas.drawCircle(cx, cy + 48f * s, 108f * s, shadowPaint)
        canvas.restore()

        // Front-left subtle headlight glow when headlights on
        if (headlightsOn) {
            val beam = Path().apply {
                moveTo(cx - 102f * s, cy + 28f * s)
                lineTo(cx - 185f * s, cy + 68f * s)
                lineTo(cx - 135f * s, cy + 102f * s)
                lineTo(cx - 72f * s, cy + 46f * s)
                close()
            }
            beamPaint.shader = LinearGradient(
                cx - 90f * s, cy + 36f * s, cx - 170f * s, cy + 84f * s,
                Color.parseColor("#55DCE8FF"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawPath(beam, beamPaint)
        }

        // Draw 3/4 Front-Left Parked CX-5
        canvas.drawBitmap(parkedBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

        // Tesla-style minimalist vertical callout lines
        val doorsOpen = areAnyDoorsOpen()
        val labelAlpha = if (doorsOpen) 255 else 185
        calloutLinePaint.alpha = labelAlpha
        calloutTextPaint.alpha = labelAlpha

        // Left callout (車門)
        val doorAnchorX = cx - 16f * s
        val doorAnchorY = cy + 6f * s
        val doorTopY = (top + 18f * s).coerceAtLeast(18f)
        canvas.drawLine(doorAnchorX, doorAnchorY, doorAnchorX, doorTopY + 10f, calloutLinePaint)
        calloutTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            if (doorsOpen) "車門已開啟" else "車門已上鎖",
            doorAnchorX,
            doorTopY,
            if (doorsOpen) calloutSubPaint else calloutTextPaint
        )

        // Right callout (尾門)
        val trunkAnchorX = cx + 104f * s
        val trunkAnchorY = cy - 22f * s
        val trunkTopY = (top + 36f * s).coerceAtLeast(36f)
        canvas.drawLine(trunkAnchorX, trunkAnchorY, trunkAnchorX, trunkTopY + 10f, calloutLinePaint)
        canvas.drawText(
            if (doorTrunkOpen) "尾門開啟" else "尾門",
            trunkAnchorX,
            trunkTopY,
            if (doorTrunkOpen) calloutSubPaint else calloutTextPaint
        )

        // Brake light glow on rear-right visible taillight
        if (brakeLightsOn) {
            brakeGlowPaint.shader = RadialGradient(
                cx + 112f * s, cy - 18f * s, 22f * s,
                Color.parseColor("#DDEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx + 112f * s, cy - 18f * s, 22f * s, brakeGlowPaint)
        }

        // Turn signals / Hazard
        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 102f * s, cy + 28f * s, 20f * s)
            drawAmberCorner(canvas, cx - 10f * s, cy + 16f * s, 16f * s)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 44f * s, cy + 44f * s, 20f * s)
            drawAmberCorner(canvas, cx + 112f * s, cy - 18f * s, 20f * s)
        }
    }

    /**
     * 行進間狀態：參考 Tesla 正後方高視角 + 對稱雙藍車道線 + 轉向黃色盲點弧線
     */
    private fun drawTeslaDrivingRearCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val horizonY = h * 0.14f
        val bottomY = h * 0.98f
        val cx = w * 0.50f

        // 1. Symmetrical Tesla blue perspective lane lines converging toward top-center
        val topHalfWidth = w * 0.09f
        val bottomHalfWidth = w * 0.36f

        laneBluePaint.shader = LinearGradient(
            cx, bottomY, cx, horizonY,
            Color.parseColor("#EE3B82F6"),
            Color.parseColor("#333B82F6"),
            Shader.TileMode.CLAMP
        )
        laneBluePaint.strokeWidth = 5.5f

        canvas.drawLine(cx - bottomHalfWidth, bottomY, cx - topHalfWidth, horizonY, laneBluePaint)
        canvas.drawLine(cx + bottomHalfWidth, bottomY, cx + topHalfWidth, horizonY, laneBluePaint)

        // Subtle scrolling outer dashed road markings for speed sensation
        val segments = 6
        for (i in 0 until segments) {
            val rawT = ((i.toFloat() / segments) + lanePhase) % 1f
            // Perspective acceleration: slower near horizon, faster near bottom
            val t0 = rawT * rawT * 0.65f + rawT * 0.35f
            val t1 = (t0 + 0.075f * (0.4f + t0 * 0.8f)).coerceAtMost(1f)
            if (t1 <= t0) continue

            val y0 = horizonY + (bottomY - horizonY) * t0
            val y1 = horizonY + (bottomY - horizonY) * t1
            val outerHalf0 = (topHalfWidth + (bottomHalfWidth - topHalfWidth) * t0) * 1.48f
            val outerHalf1 = (topHalfWidth + (bottomHalfWidth - topHalfWidth) * t1) * 1.48f

            val alpha = (t0 * 140f).toInt().coerceIn(10, 140)
            laneDashPaint.color = Color.argb(alpha, 100, 116, 139)
            laneDashPaint.strokeWidth = (1.8f + t0 * 3.2f)

            canvas.drawLine(cx - outerHalf0, y0, cx - outerHalf1, y1, laneDashPaint)
            canvas.drawLine(cx + outerHalf0, y0, cx + outerHalf1, y1, laneDashPaint)
        }

        // 2. Centered rear-chase 3D CX-5 with subtle suspension float
        val bounceY = if (speedKmh > 1f) sin(bouncePhase) * (1.0f + (speedKmh / 120f) * 1.3f) else 0f
        val size = minOf(w, h) * 0.72f
        val left = cx - size / 2f
        val top = h * 0.56f - size / 2f + bounceY
        val carCy = top + size / 2f
        val s = size / 300f

        // Soft ground shadow directly beneath tires
        shadowPaint.shader = RadialGradient(
            cx, carCy + 76f * s, 96f * s,
            Color.parseColor("#D0030508"), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.scale(1.1f, 0.36f, cx, carCy + 76f * s)
        canvas.drawCircle(cx, carCy + 76f * s, 88f * s, shadowPaint)
        canvas.restore()

        // Subtle forward headlight glow ahead of the car
        if (headlightsOn) {
            val aheadGlow = Path().apply {
                moveTo(cx - 56f * s, top + 60f * s)
                lineTo(cx - 98f * s, horizonY + 12f)
                lineTo(cx + 98f * s, horizonY + 12f)
                lineTo(cx + 56f * s, top + 60f * s)
                close()
            }
            beamPaint.shader = LinearGradient(
                cx, top + 60f * s, cx, horizonY + 12f,
                Color.parseColor("#38DCE8FF"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawPath(aheadGlow, beamPaint)
        }

        // Draw centered rear CX-5
        canvas.drawBitmap(drivingBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

        // 3. Dual symmetrical brake lights (left & right taillights + high-mount stop light)
        if (brakeLightsOn) {
            val tailY = carCy + 20f * s
            brakeGlowPaint.shader = RadialGradient(
                cx - 64f * s, tailY, 28f * s,
                Color.parseColor("#EEEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx - 64f * s, tailY, 28f * s, brakeGlowPaint)

            brakeGlowPaint.shader = RadialGradient(
                cx + 64f * s, tailY, 28f * s,
                Color.parseColor("#EEEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx + 64f * s, tailY, 28f * s, brakeGlowPaint)

            // High-mount center stop light
            brakeGlowPaint.shader = RadialGradient(
                cx, carCy - 30f * s, 18f * s,
                Color.parseColor("#CCEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, carCy - 30f * s, 18f * s, brakeGlowPaint)
        }

        // 4. Tesla-style yellow blind-spot / turn-signal arc + rear corner blinkers
        if (blinkOn && (turnLeftOn || hazardOn)) {
            val arcRect = RectF(cx - 128f * s, carCy - 18f * s, cx - 54f * s, carCy + 76f * s)
            canvas.drawArc(arcRect, 115f, 130f, false, blindSpotArcPaint)
            drawAmberCorner(canvas, cx - 72f * s, carCy + 22f * s, 20f * s)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            val arcRect = RectF(cx + 54f * s, carCy - 18f * s, cx + 128f * s, carCy + 76f * s)
            canvas.drawArc(arcRect, -65f, 130f, false, blindSpotArcPaint)
            drawAmberCorner(canvas, cx + 72f * s, carCy + 22f * s, 20f * s)
        }
    }
}
