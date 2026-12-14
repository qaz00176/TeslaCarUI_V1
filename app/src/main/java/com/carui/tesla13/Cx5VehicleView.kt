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
import kotlin.random.Random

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

    var christmasMode: Boolean = false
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
    private var santaProgress = 0f
    private var lastFrameMs = System.currentTimeMillis()

    private data class Snowflake(
        var xFrac: Float,
        var yFrac: Float,
        var speed: Float,
        var radius: Float,
        var alpha: Int,
        var drift: Float
    )

    private val snowflakes = List(26) {
        Snowflake(
            xFrac = Random.nextFloat(),
            yFrac = Random.nextFloat(),
            speed = 0.08f + Random.nextFloat() * 0.13f,
            radius = 2.0f + Random.nextFloat() * 3.2f,
            alpha = 95 + Random.nextInt(135),
            drift = (Random.nextFloat() - 0.5f) * 0.04f
        )
    }

    private val parkedBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_parked)
    }
    private val parkedOpenBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_parked_open)
    }
    private val drivingBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_driving)
    }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val openBmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val laneBluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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
        textSize = 20f
        isFakeBoldText = true
    }
    private val calloutSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#60A5FA")
        textSize = 20f
        isFakeBoldText = true
    }
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val xmasBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CCFACC15")
        textSize = 17f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val garlandWirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#AA15803D")
        strokeWidth = 3f
        style = Paint.Style.STROKE
    }
    private val bulbGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bulbCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val santaTrailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.5f
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }
    private val santaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 22f
        textAlign = Paint.Align.CENTER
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
        var needsMoreFrames = anySignal || christmasMode

        if (isParked) {
            val targetDoors = if (areAnyDoorsOpen()) 1f else 0f
            val next = animDoors + (targetDoors - animDoors) * 0.20f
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

        if (christmasMode) {
            drawSnowfallOverlay(canvas, w, h, dt)
        }

        if (needsMoreFrames) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawSnowfallOverlay(canvas: Canvas, w: Float, h: Float, dt: Float) {
        val now = System.currentTimeMillis()

        val loops = 5
        val segW = w / loops
        val garlandPath = Path()
        for (i in 0 until loops) {
            val x0 = i * segW
            val x1 = (i + 1) * segW
            val xm = (x0 + x1) * 0.5f
            if (i == 0) garlandPath.moveTo(x0, 6f)
            garlandPath.quadTo(xm, 24f, x1, 6f)
        }
        canvas.drawPath(garlandPath, garlandWirePaint)

        val bulbColors = intArrayOf(
            Color.parseColor("#EF4444"),
            Color.parseColor("#FACC15"),
            Color.parseColor("#22C55E"),
            Color.parseColor("#60A5FA")
        )
        val bulbCount = 12
        for (i in 0..bulbCount) {
            val frac = i.toFloat() / bulbCount
            val bx = frac * w
            val loopPhase = (frac * loops) % 1f
            val by = 6f + 4f * loopPhase * (1f - loopPhase) * 18f
            val c = bulbColors[i % bulbColors.size]
            val twinkle = ((now / 380L + i) % 3L != 0L)
            if (twinkle) {
                bulbGlowPaint.shader = RadialGradient(
                    bx, by + 4f, 14f,
                    Color.argb(140, Color.red(c), Color.green(c), Color.blue(c)),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
                canvas.drawCircle(bx, by + 4f, 14f, bulbGlowPaint)
            }
            bulbCorePaint.color = if (twinkle) c else Color.argb(110, Color.red(c), Color.green(c), Color.blue(c))
            canvas.drawCircle(bx, by + 4f, 4.2f, bulbCorePaint)
        }

        santaProgress = (santaProgress + 0.11f * dt) % 1.35f
        val sx = -60f + santaProgress * (w + 120f)
        val sy = 44f + sin(santaProgress * 12f) * 4f

        santaTrailPaint.shader = LinearGradient(
            sx - 95f, sy, sx - 10f, sy,
            Color.TRANSPARENT, Color.parseColor("#CCFACC15"), Shader.TileMode.CLAMP
        )
        canvas.drawLine(sx - 95f, sy - 4f, sx - 12f, sy - 4f, santaTrailPaint)
        canvas.drawText("🛷🎅  🦌🦌", sx, sy, santaTextPaint)

        for (flake in snowflakes) {
            flake.yFrac = (flake.yFrac + flake.speed * dt) % 1f
            flake.xFrac = (flake.xFrac + flake.drift * dt + 1f) % 1f
            snowPaint.color = Color.argb(flake.alpha, 240, 248, 255)
            canvas.drawCircle(flake.xFrac * w, flake.yFrac * h, flake.radius, snowPaint)
        }
        canvas.drawText("❄ Merry Christmas ❄", w * 0.5f, h - 8f, xmasBadgePaint)
    }

    /**
     * 純光暈黃點方向燈（無中間實心圓點）
     */
    private fun drawAmberGlowOnly(canvas: Canvas, x: Float, y: Float, radius: Float = 24f) {
        amberGlowPaint.shader = RadialGradient(
            x, y, radius,
            intArrayOf(
                Color.parseColor("#F5FACC15"),
                Color.parseColor("#88F59E0B"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.0f, 0.42f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, radius, amberGlowPaint)
    }

    /**
     * P 檔停車狀態：真實 3D 閉門／開門 CX-5 平滑切換 + 純光暈方向燈
     */
    private fun drawTeslaParked3QuarterCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val size = minOf(w, h) * 0.80f
        val left = (w - size) / 2f
        val top = (h - size) * 0.72f
        val cx = left + size / 2f
        val cy = top + size / 2f
        val s = size / 300f

        shadowPaint.shader = RadialGradient(
            cx, cy + 48f * s, 118f * s,
            Color.parseColor(if (christmasMode) "#55DC2626" else "#C8030508"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.scale(1.25f, 0.42f, cx, cy + 48f * s)
        canvas.drawCircle(cx, cy + 48f * s, 108f * s, shadowPaint)
        canvas.restore()

        if (headlightsOn) {
            val beamColor = if (christmasMode) "#66FEF08A" else "#66DCE8FF"
            val rBeam = Path().apply {
                moveTo(cx - 114f * s, cy + 12f * s)
                lineTo(cx - 196f * s, cy + 52f * s)
                lineTo(cx - 156f * s, cy + 82f * s)
                lineTo(cx - 106f * s, cy + 20f * s)
                close()
            }
            beamPaint.shader = LinearGradient(
                cx - 112f * s, cy + 16f * s, cx - 182f * s, cy + 68f * s,
                Color.parseColor(beamColor), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawPath(rBeam, beamPaint)

            val lBeam = Path().apply {
                moveTo(cx - 46f * s, cy + 31f * s)
                lineTo(cx - 148f * s, cy + 82f * s)
                lineTo(cx - 98f * s, cy + 114f * s)
                lineTo(cx - 32f * s, cy + 38f * s)
                close()
            }
            beamPaint.shader = LinearGradient(
                cx - 40f * s, cy + 35f * s, cx - 125f * s, cy + 98f * s,
                Color.parseColor(beamColor), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawPath(lBeam, beamPaint)
        }

        // Smoothly cross-fade between actual closed-door 3D CX-5 and actual 5-door-open 3D CX-5
        val dstRect = RectF(left, top, left + size, top + size)
        if (animDoors < 0.99f) {
            bmpPaint.alpha = ((1f - animDoors) * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(parkedBmp, null, dstRect, bmpPaint)
            bmpPaint.alpha = 255
        }
        if (animDoors > 0.01f) {
            openBmpPaint.alpha = (animDoors * 255f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(parkedOpenBmp, null, dstRect, openBmpPaint)
        }

        // Minimalist Tesla-style callout lines
        val doorsOpen = areAnyDoorsOpen()
        calloutLinePaint.alpha = if (doorsOpen) 255 else 175
        calloutTextPaint.alpha = if (doorsOpen) 255 else 175
        calloutSubPaint.color = Color.parseColor(if (christmasMode) "#FACC15" else "#60A5FA")

        val doorAnchorX = cx + 28f * s
        val doorAnchorY = cy - 16f * s
        val doorTopY = (top + 6f * s).coerceAtLeast(12f)
        canvas.drawLine(doorAnchorX, doorAnchorY, doorAnchorX, doorTopY + 8f, calloutLinePaint)
        calloutTextPaint.textAlign = Paint.Align.CENTER
        calloutSubPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            if (doorsOpen) "車門已開啟" else "車門已上鎖",
            doorAnchorX,
            doorTopY,
            if (doorsOpen) calloutSubPaint else calloutTextPaint
        )

        val trunkAnchorX = cx + 106f * s
        val trunkAnchorY = cy - 42f * s
        val trunkTopY = (top + 26f * s).coerceAtLeast(26f)
        canvas.drawLine(trunkAnchorX, trunkAnchorY, trunkAnchorX, trunkTopY + 8f, calloutLinePaint)
        canvas.drawText(
            if (doorTrunkOpen) "尾門開啟" else "尾門",
            trunkAnchorX,
            trunkTopY,
            if (doorTrunkOpen) calloutSubPaint else calloutTextPaint
        )

        if (brakeLightsOn) {
            brakeGlowPaint.shader = RadialGradient(
                cx + 115f * s, cy - 38f * s, 22f * s,
                Color.parseColor("#EEEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx + 115f * s, cy - 38f * s, 22f * s, brakeGlowPaint)
        }

        // Halo-only amber turn signals (no solid yellow center dot)
        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberGlowOnly(canvas, cx - 114f * s, cy + 14f * s, 22f * s)
        }
        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberGlowOnly(canvas, cx - 42f * s, cy + 34f * s, 24f * s)
            drawAmberGlowOnly(canvas, cx + 34f * s, cy - 14f * s, 14f * s)
            drawAmberGlowOnly(canvas, cx + 115f * s, cy - 38f * s, 22f * s)
        }
    }

    /**
     * 行進間狀態：Tesla 正後方高視角 + 對稱車道線 + 純光暈方向燈與盲點弧線
     */
    private fun drawTeslaDrivingRearCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val horizonY = h * 0.30f
        val bottomY = h * 0.98f
        val cx = w * 0.50f

        val topHalfWidth = w * 0.09f
        val bottomHalfWidth = w * 0.36f

        if (christmasMode) {
            laneBluePaint.shader = LinearGradient(
                cx, bottomY, cx, horizonY,
                Color.parseColor("#EEDC2626"),
                Color.parseColor("#44FACC15"),
                Shader.TileMode.CLAMP
            )
        } else {
            laneBluePaint.shader = LinearGradient(
                cx, bottomY, cx, horizonY,
                Color.parseColor("#EE3B82F6"),
                Color.parseColor("#333B82F6"),
                Shader.TileMode.CLAMP
            )
        }
        laneBluePaint.strokeWidth = 5.5f

        canvas.drawLine(cx - bottomHalfWidth, bottomY, cx - topHalfWidth, horizonY, laneBluePaint)
        canvas.drawLine(cx + bottomHalfWidth, bottomY, cx + topHalfWidth, horizonY, laneBluePaint)

        val segments = 6
        for (i in 0 until segments) {
            val rawT = ((i.toFloat() / segments) + lanePhase) % 1f
            val t0 = rawT * rawT * 0.65f + rawT * 0.35f
            val t1 = (t0 + 0.075f * (0.4f + t0 * 0.8f)).coerceAtMost(1f)
            if (t1 <= t0) continue

            val y0 = horizonY + (bottomY - horizonY) * t0
            val y1 = horizonY + (bottomY - horizonY) * t1
            val outerHalf0 = (topHalfWidth + (bottomHalfWidth - topHalfWidth) * t0) * 1.48f
            val outerHalf1 = (topHalfWidth + (bottomHalfWidth - topHalfWidth) * t1) * 1.48f

            val alpha = (t0 * 140f).toInt().coerceIn(10, 140)
            laneDashPaint.color = if (christmasMode) {
                Color.argb(alpha, 22, 163, 74)
            } else {
                Color.argb(alpha, 100, 116, 139)
            }
            laneDashPaint.strokeWidth = (1.8f + t0 * 3.2f)

            canvas.drawLine(cx - outerHalf0, y0, cx - outerHalf1, y1, laneDashPaint)
            canvas.drawLine(cx + outerHalf0, y0, cx + outerHalf1, y1, laneDashPaint)
        }

        val bounceY = if (speedKmh > 1f) sin(bouncePhase) * (1.0f + (speedKmh / 120f) * 1.3f) else 0f
        val size = minOf(w, h) * 0.64f
        val left = cx - size / 2f
        val top = h * 0.64f - size / 2f + bounceY
        val carCy = top + size / 2f
        val s = size / 300f

        shadowPaint.shader = RadialGradient(
            cx, carCy + 74f * s, 96f * s,
            Color.parseColor("#D0030508"), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.save()
        canvas.scale(1.1f, 0.36f, cx, carCy + 74f * s)
        canvas.drawCircle(cx, carCy + 74f * s, 88f * s, shadowPaint)
        canvas.restore()

        if (headlightsOn) {
            val aheadGlow = Path().apply {
                moveTo(cx - 52f * s, carCy - 66f * s)
                lineTo(cx - 98f * s, horizonY + 12f)
                lineTo(cx + 98f * s, horizonY + 12f)
                lineTo(cx + 52f * s, carCy - 66f * s)
                close()
            }
            beamPaint.shader = LinearGradient(
                cx, carCy - 66f * s, cx, horizonY + 12f,
                Color.parseColor(if (christmasMode) "#44FEF08A" else "#44DCE8FF"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(aheadGlow, beamPaint)
        }

        canvas.drawBitmap(drivingBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

        if (brakeLightsOn) {
            val tailY = carCy + 12f * s
            brakeGlowPaint.shader = RadialGradient(
                cx - 54f * s, tailY, 24f * s,
                Color.parseColor("#EEEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx - 54f * s, tailY, 24f * s, brakeGlowPaint)

            brakeGlowPaint.shader = RadialGradient(
                cx + 54f * s, tailY, 24f * s,
                Color.parseColor("#EEEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx + 54f * s, tailY, 24f * s, brakeGlowPaint)

            brakeGlowPaint.shader = RadialGradient(
                cx, carCy - 28f * s, 16f * s,
                Color.parseColor("#CCEF4444"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, carCy - 28f * s, 16f * s, brakeGlowPaint)
        }

        if (blinkOn && (turnLeftOn || hazardOn)) {
            val arcRect = RectF(cx - 122f * s, carCy - 22f * s, cx - 50f * s, carCy + 66f * s)
            canvas.drawArc(arcRect, 115f, 130f, false, blindSpotArcPaint)
            drawAmberGlowOnly(canvas, cx - 64f * s, carCy + 10f * s, 22f * s)
            drawAmberGlowOnly(canvas, cx - 68f * s, carCy - 48f * s, 14f * s)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            val arcRect = RectF(cx + 50f * s, carCy - 22f * s, cx + 122f * s, carCy + 66f * s)
            canvas.drawArc(arcRect, -65f, 130f, false, blindSpotArcPaint)
            drawAmberGlowOnly(canvas, cx + 64f * s, carCy + 10f * s, 22f * s)
            drawAmberGlowOnly(canvas, cx + 68f * s, carCy - 48f * s, 14f * s)
        }
    }
}
