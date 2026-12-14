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

    private var animFl = 0f
    private var animFr = 0f
    private var animRl = 0f
    private var animRr = 0f
    private var animTrunk = 0f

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

    private val snowflakes = List(28) {
        Snowflake(
            xFrac = Random.nextFloat(),
            yFrac = Random.nextFloat(),
            speed = 0.08f + Random.nextFloat() * 0.14f,
            radius = 2.0f + Random.nextFloat() * 3.5f,
            alpha = 100 + Random.nextInt(140),
            drift = (Random.nextFloat() - 0.5f) * 0.04f
        )
    }

    private val parkedBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_parked)
    }
    private val drivingBmp: Bitmap by lazy {
        BitmapFactory.decodeResource(resources, R.drawable.cx5_driving)
    }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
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
    private val doorPanelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC475569")
        style = Paint.Style.FILL
    }
    private val doorStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#60A5FA")
        strokeWidth = 2.4f
        style = Paint.Style.STROKE
    }
    private val doorArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.6f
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
        textSize = 21f
        isFakeBoldText = true
    }
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val xmasBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CCFACC15")
        textSize = 18f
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
        textSize = 24f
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
            animFl = stepAnim(animFl, if (doorFlOpen) 1f else 0f)
            animFr = stepAnim(animFr, if (doorFrOpen) 1f else 0f)
            animRl = stepAnim(animRl, if (doorRlOpen) 1f else 0f)
            animRr = stepAnim(animRr, if (doorRrOpen) 1f else 0f)
            animTrunk = stepAnim(animTrunk, if (doorTrunkOpen) 1f else 0f)
            if (isDoorAnimating()) needsMoreFrames = true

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

        // 1. Top Christmas Pine Garland & Twinkling Fairy Lights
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

        // 2. Santa & Reindeer Sleigh Flying Across the Top Sky Strip
        santaProgress = (santaProgress + 0.11f * dt) % 1.35f
        val sx = -60f + santaProgress * (w + 120f)
        val sy = 46f + sin(santaProgress * 12f) * 5f

        santaTrailPaint.shader = LinearGradient(
            sx - 95f, sy, sx - 10f, sy,
            Color.TRANSPARENT, Color.parseColor("#CCFACC15"), Shader.TileMode.CLAMP
        )
        canvas.drawLine(sx - 95f, sy - 4f, sx - 12f, sy - 4f, santaTrailPaint)
        canvas.drawText("🛷🎅  🦌🦌", sx, sy, santaTextPaint)

        // 3. Gentle Falling Snowflakes
        for (flake in snowflakes) {
            flake.yFrac = (flake.yFrac + flake.speed * dt) % 1f
            flake.xFrac = (flake.xFrac + flake.drift * dt + 1f) % 1f
            snowPaint.color = Color.argb(flake.alpha, 240, 248, 255)
            canvas.drawCircle(flake.xFrac * w, flake.yFrac * h, flake.radius, snowPaint)
        }
        canvas.drawText("❄ Merry Christmas ❄", w * 0.5f, h - 10f, xmasBadgePaint)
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

    private fun drawAmberCorner(canvas: Canvas, x: Float, y: Float, radius: Float = 20f) {
        amberGlowPaint.shader = RadialGradient(
            x, y, radius,
            Color.parseColor("#E6FACC15"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, radius, amberGlowPaint)
        canvas.drawCircle(x, y, radius * 0.22f, amberCorePaint)
    }

    private fun drawTeslaParked3QuarterCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val size = minOf(w, h) * 0.92f
        val left = (w - size) / 2f
        val top = (h - size) * 0.58f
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

        drawFarSideDoor(canvas, cx - 44f * s, cy - 44f * s, animFr, 34f * s, s)
        drawFarSideDoor(canvas, cx + 10f * s, cy - 56f * s, animRr, 32f * s, s)
        drawParkedTailgate(canvas, cx + 104f * s, cy - 54f * s, animTrunk, s)

        canvas.drawBitmap(parkedBmp, null, RectF(left, top, left + size, top + size), bmpPaint)

        drawNearSideDoor(canvas, cx + 16f * s, cy + 4f * s, animFl, 44f * s, 32f * s, s)
        drawNearSideDoor(canvas, cx + 58f * s, cy - 10f * s, animRl, 40f * s, 30f * s, s)

        val doorsOpen = areAnyDoorsOpen()
        calloutLinePaint.alpha = if (doorsOpen) 255 else 180
        calloutTextPaint.alpha = if (doorsOpen) 255 else 180
        calloutSubPaint.color = Color.parseColor(if (christmasMode) "#FACC15" else "#60A5FA")

        val doorAnchorX = cx + 32f * s
        val doorAnchorY = cy - 14f * s
        val doorTopY = (top + 18f * s).coerceAtLeast(18f)
        canvas.drawLine(doorAnchorX, doorAnchorY, doorAnchorX, doorTopY + 10f, calloutLinePaint)
        calloutTextPaint.textAlign = Paint.Align.CENTER
        calloutSubPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            if (doorsOpen) "車門已開啟" else "車門已上鎖",
            doorAnchorX,
            doorTopY,
            if (doorsOpen) calloutSubPaint else calloutTextPaint
        )

        val trunkAnchorX = cx + 108f * s
        val trunkAnchorY = cy - 42f * s
        val trunkTopY = (top + 38f * s).coerceAtLeast(38f)
        canvas.drawLine(trunkAnchorX, trunkAnchorY, trunkAnchorX, trunkTopY + 10f, calloutLinePaint)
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

        if (blinkOn && (turnRightOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 114f * s, cy + 14f * s, 18f * s)
        }
        if (blinkOn && (turnLeftOn || hazardOn)) {
            drawAmberCorner(canvas, cx - 42f * s, cy + 34f * s, 20f * s)
            drawAmberCorner(canvas, cx + 34f * s, cy - 14f * s, 11f * s)
            drawAmberCorner(canvas, cx + 115f * s, cy - 38f * s, 18f * s)
        }
    }

    private fun drawNearSideDoor(
        canvas: Canvas,
        hx: Float,
        hy: Float,
        openAmt: Float,
        doorLen: Float,
        doorH: Float,
        s: Float
    ) {
        if (openAmt <= 0.01f) return
        val swingX = -doorLen * (0.25f + 0.65f * openAmt)
        val swingY = doorLen * (0.35f * openAmt)

        doorArcPaint.color = Color.argb((170 * openAmt).toInt(), 96, 165, 250)
        val arcRect = RectF(hx - doorLen, hy - doorLen * 0.25f, hx + doorLen * 0.4f, hy + doorLen * 0.85f)
        canvas.drawArc(arcRect, 110f, 75f * openAmt, false, doorArcPaint)

        val p = Path().apply {
            moveTo(hx, hy - doorH * 0.65f)
            lineTo(hx + swingX, hy + swingY - doorH * 0.55f)
            lineTo(hx + swingX, hy + swingY + doorH * 0.35f)
            lineTo(hx, hy + doorH * 0.35f)
            close()
        }
        doorPanelPaint.alpha = (210 * openAmt).toInt()
        doorStrokePaint.alpha = (240 * openAmt).toInt()
        canvas.drawPath(p, doorPanelPaint)
        canvas.drawPath(p, doorStrokePaint)
    }

    private fun drawFarSideDoor(
        canvas: Canvas,
        hx: Float,
        hy: Float,
        openAmt: Float,
        doorLen: Float,
        s: Float
    ) {
        if (openAmt <= 0.01f) return
        val dx = -doorLen * 0.72f * openAmt
        val dy = -doorLen * 0.48f * openAmt
        val p = Path().apply {
            moveTo(hx, hy)
            lineTo(hx + dx, hy + dy)
            lineTo(hx + dx + 14f * s, hy + dy - 6f * s)
            lineTo(hx + 16f * s, hy - 4f * s)
            close()
        }
        doorPanelPaint.alpha = (180 * openAmt).toInt()
        doorStrokePaint.alpha = (220 * openAmt).toInt()
        canvas.drawPath(p, doorPanelPaint)
        canvas.drawPath(p, doorStrokePaint)
    }

    private fun drawParkedTailgate(canvas: Canvas, hx: Float, hy: Float, openAmt: Float, s: Float) {
        if (openAmt <= 0.01f) return
        doorArcPaint.color = Color.argb((170 * openAmt).toInt(), 96, 165, 250)
        val arcRect = RectF(hx - 24f * s, hy - 34f * s, hx + 34f * s, hy + 24f * s)
        canvas.drawArc(arcRect, -70f, 80f * openAmt, false, doorArcPaint)

        val liftY = -28f * s * openAmt
        val liftX = 24f * s * openAmt
        val p = Path().apply {
            moveTo(hx - 12f * s, hy)
            lineTo(hx + liftX - 6f * s, hy + liftY)
            lineTo(hx + liftX + 18f * s, hy + liftY + 8f * s)
            lineTo(hx + 10f * s, hy + 12f * s)
            close()
        }
        doorPanelPaint.alpha = (200 * openAmt).toInt()
        doorStrokePaint.alpha = (240 * openAmt).toInt()
        canvas.drawPath(p, doorPanelPaint)
        canvas.drawPath(p, doorStrokePaint)
    }

    private fun drawTeslaDrivingRearCx5(canvas: Canvas, w: Float, h: Float, blinkOn: Boolean) {
        val horizonY = h * 0.14f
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
        val size = minOf(w, h) * 0.72f
        val left = cx - size / 2f
        val top = h * 0.56f - size / 2f + bounceY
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
            drawAmberCorner(canvas, cx - 64f * s, carCy + 10f * s, 18f * s)
            drawAmberCorner(canvas, cx - 68f * s, carCy - 48f * s, 11f * s)
        }
        if (blinkOn && (turnRightOn || hazardOn)) {
            val arcRect = RectF(cx + 50f * s, carCy - 22f * s, cx + 122f * s, carCy + 66f * s)
            canvas.drawArc(arcRect, -65f, 130f, false, blindSpotArcPaint)
            drawAmberCorner(canvas, cx + 64f * s, carCy + 10f * s, 18f * s)
            drawAmberCorner(canvas, cx + 68f * s, carCy - 48f * s, 11f * s)
        }
    }
}
