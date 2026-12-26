package com.arshfaris.xflox.camera

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Extended Snapchat-style live AR face-tracking renderers used identically across:
 * 1) Live CameraX Viewfinder
 * 2) Captured JPEG Photo Baking
 * 3) Media3 Transformer MP4 Video Baking
 *
 * Includes: Golden Butterfly Crown, Anime/Cartoon Face, Neon Devil Horns,
 * 3D Flower Crown, and Pixel Thug Life Sunglasses.
 */
internal object ArFaceExtendedRenderers {

    private fun mapNormPoint(
        norm: PointF,
        frameW: Int,
        frameH: Int,
        canvasW: Float,
        canvasH: Float,
        centerCropMatch: Boolean
    ): PointF {
        if (!centerCropMatch || frameW <= 0 || frameH <= 0) {
            return PointF(norm.x * canvasW, norm.y * canvasH)
        }
        val fw = frameW.toFloat()
        val fh = frameH.toFloat()
        val frameAspect = fw / fh
        val viewAspect = canvasW / canvasH.coerceAtLeast(1f)
        val scale: Float
        val offsetX: Float
        val offsetY: Float
        if (frameAspect > viewAspect) {
            scale = canvasH / fh
            offsetX = (canvasW - fw * scale) * 0.5f
            offsetY = 0f
        } else {
            scale = canvasW / fw
            offsetX = 0f
            offsetY = (canvasH - fh * scale) * 0.5f
        }
        return PointF(offsetX + norm.x * fw * scale, offsetY + norm.y * fh * scale)
    }

    private fun eyeSpan(
        le: PointF,
        re: PointF
    ): Float = hypot(re.x - le.x, re.y - le.y).coerceAtLeast(48f)

    // -------------------------------------------------------------------------
    // 1. GOLDEN BUTTERFLY CROWN
    // -------------------------------------------------------------------------

    fun drawButterflyCrownFilter(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        face: TrackedFaceState,
        animPhase: Float,
        cropMatch: Boolean
    ) {
        val le = mapNormPoint(face.leftEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val re = mapNormPoint(face.rightEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val forehead = mapNormPoint(face.foreheadCenter, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val lc = mapNormPoint(face.leftCheek, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val rc = mapNormPoint(face.rightCheek, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val span = eyeSpan(le, re)

        // Subtle warm golden cheek shimmer highlight
        for (cheek in listOf(lc, rc)) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cheek.x, cheek.y - span * 0.06f, span * 0.34f,
                    intArrayOf(
                        Color.argb(66, 255, 224, 130),
                        Color.argb(24, 255, 193, 7),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cheek.x, cheek.y - span * 0.06f, span * 0.34f, glowPaint)
        }

        canvas.save()
        canvas.translate(forehead.x, forehead.y - span * 0.08f)
        canvas.rotate(face.rollDeg)

        // Delicate luminous gold tiara headband arc
        val bandW = span * 1.15f
        val bandPath = Path().apply {
            moveTo(-bandW, span * 0.08f)
            quadTo(0f, -span * 0.38f, bandW, span * 0.08f)
        }
        val bandGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(6f, span * 0.075f)
            color = Color.argb(120, 255, 213, 79)
            strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter(maxOf(4f, span * 0.08f), BlurMaskFilter.Blur.NORMAL)
        }
        val bandCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(2.5f, span * 0.032f)
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                -bandW, 0f, bandW, 0f,
                intArrayOf(
                    Color.rgb(217, 119, 6),
                    Color.rgb(255, 243, 176),
                    Color.rgb(255, 213, 79),
                    Color.rgb(255, 248, 225),
                    Color.rgb(180, 83, 9)
                ),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(bandPath, bandGlow)
        canvas.drawPath(bandPath, bandCore)

        // Small crown gems along the gold band
        val gemOffsets = listOf(-0.66f, -0.34f, 0f, 0.34f, 0.66f)
        val gemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 250, 224)
            maskFilter = BlurMaskFilter(maxOf(1.5f, span * 0.02f), BlurMaskFilter.Blur.SOLID)
        }
        for (gx in gemOffsets) {
            val px = gx * bandW
            val py = (gx * gx) * span * 0.23f - span * 0.14f
            canvas.drawCircle(px, py, maxOf(2.5f, span * 0.024f), gemPaint)
        }

        // 5 animated fluttering golden butterflies forming the royal crown halo
        data class ButterflySpec(
            val xFrac: Float,
            val yFrac: Float,
            val sizeFrac: Float,
            val tiltDeg: Float,
            val phaseOffset: Float
        )
        val butterflies = listOf(
            ButterflySpec(-0.98f, -0.02f, 0.34f, -28f, 0.0f),
            ButterflySpec(-0.54f, -0.34f, 0.42f, -14f, 0.8f),
            ButterflySpec(0.0f, -0.48f, 0.56f, 0f, 1.5f),
            ButterflySpec(0.54f, -0.34f, 0.42f, 14f, 2.3f),
            ButterflySpec(0.98f, -0.02f, 0.34f, 28f, 3.1f)
        )

        for (spec in butterflies) {
            val bobY = sin((animPhase * 2f * PI + spec.phaseOffset).toFloat()) * (span * 0.055f)
            val flap = 0.62f + 0.38f * cos((animPhase * 4f * PI + spec.phaseOffset * 1.4f).toFloat())
            drawGoldenButterfly(
                canvas = canvas,
                cx = spec.xFrac * span,
                cy = spec.yFrac * span + bobY,
                wingSpan = spec.sizeFrac * span,
                tiltDeg = spec.tiltDeg,
                flapScaleX = flap
            )
        }

        // Twinkling golden stardust around the butterfly crown
        val dusts = listOf(
            PointF(-0.82f, -0.42f) to 0.09f,
            PointF(-0.28f, -0.68f) to 0.11f,
            PointF(0.28f, -0.70f) to 0.10f,
            PointF(0.82f, -0.40f) to 0.09f,
            PointF(0.0f, -0.84f) to 0.12f
        )
        for ((idx, d) in dusts.withIndex()) {
            val pulse = 0.50f + 0.50f * sin((animPhase * 2f * PI + idx * 1.2).toFloat())
            drawSparkleStar(
                canvas = canvas,
                cx = d.first.x * span,
                cy = d.first.y * span,
                r = span * d.second * pulse,
                tintColor = Color.rgb(255, 226, 118)
            )
        }

        canvas.restore()
    }

    private fun drawGoldenButterfly(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        wingSpan: Float,
        tiltDeg: Float,
        flapScaleX: Float
    ) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(tiltDeg)

        val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 255, 215, 64)
            maskFilter = BlurMaskFilter(maxOf(4f, wingSpan * 0.18f), BlurMaskFilter.Blur.NORMAL)
        }
        val wingStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1.2f, wingSpan * 0.032f)
            color = Color.rgb(255, 250, 214)
        }
        val veinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(0.8f, wingSpan * 0.018f)
            color = Color.argb(150, 146, 64, 14)
        }

        // Draw left (-1) and right (+1) flapping wings
        for (side in listOf(-1f, 1f)) {
            canvas.save()
            canvas.scale(side * flapScaleX, 1f)

            val foreWing = Path().apply {
                moveTo(0f, 0f)
                cubicTo(
                    wingSpan * 0.25f, -wingSpan * 0.62f,
                    wingSpan * 0.96f, -wingSpan * 0.56f,
                    wingSpan * 0.78f, -wingSpan * 0.06f
                )
                cubicTo(
                    wingSpan * 0.68f, wingSpan * 0.14f,
                    wingSpan * 0.28f, wingSpan * 0.16f,
                    0f, 0f
                )
                close()
            }
            val hindWing = Path().apply {
                moveTo(0f, wingSpan * 0.02f)
                cubicTo(
                    wingSpan * 0.44f, wingSpan * 0.06f,
                    wingSpan * 0.62f, wingSpan * 0.42f,
                    wingSpan * 0.34f, wingSpan * 0.58f
                )
                cubicTo(
                    wingSpan * 0.16f, wingSpan * 0.66f,
                    wingSpan * 0.06f, wingSpan * 0.34f,
                    0f, wingSpan * 0.14f
                )
                close()
            }

            val foreFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, -wingSpan * 0.55f, wingSpan * 0.85f, wingSpan * 0.15f,
                    intArrayOf(
                        Color.argb(245, 255, 248, 196),
                        Color.argb(235, 255, 202, 40),
                        Color.argb(240, 198, 118, 8)
                    ),
                    null, Shader.TileMode.CLAMP
                )
            }
            val hindFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, wingSpan * 0.02f, wingSpan * 0.5f, wingSpan * 0.6f,
                    intArrayOf(
                        Color.argb(235, 255, 224, 102),
                        Color.argb(230, 217, 119, 6),
                        Color.argb(235, 146, 64, 14)
                    ),
                    null, Shader.TileMode.CLAMP
                )
            }

            canvas.drawPath(foreWing, outerGlow)
            canvas.drawPath(hindWing, hindFill)
            canvas.drawPath(hindWing, wingStroke)
            canvas.drawPath(foreWing, foreFill)
            canvas.drawPath(foreWing, wingStroke)

            // Delicate inner wing veins
            canvas.drawLine(wingSpan * 0.06f, -wingSpan * 0.02f, wingSpan * 0.62f, -wingSpan * 0.28f, veinPaint)
            canvas.drawLine(wingSpan * 0.06f, 0f, wingSpan * 0.60f, -wingSpan * 0.06f, veinPaint)
            canvas.drawLine(wingSpan * 0.05f, wingSpan * 0.08f, wingSpan * 0.34f, wingSpan * 0.38f, veinPaint)

            // Small cream rim dots near upper wing tip
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 255, 255, 240) }
            canvas.drawCircle(wingSpan * 0.66f, -wingSpan * 0.30f, maxOf(1.2f, wingSpan * 0.035f), dotPaint)
            canvas.drawCircle(wingSpan * 0.68f, -wingSpan * 0.16f, maxOf(1.0f, wingSpan * 0.026f), dotPaint)
            canvas.restore()
        }

        // Slender golden body & delicate curved antennae
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, -wingSpan * 0.22f, 0f, wingSpan * 0.26f, Color.rgb(255, 248, 220), Color.rgb(120, 53, 15), Shader.TileMode.CLAMP)
        }
        canvas.drawOval(RectF(-wingSpan * 0.045f, -wingSpan * 0.20f, wingSpan * 0.045f, wingSpan * 0.26f), bodyPaint)
        val antPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, wingSpan * 0.02f)
            color = Color.rgb(255, 236, 153)
            strokeCap = Paint.Cap.ROUND
        }
        for (side in listOf(-1f, 1f)) {
            val antPath = Path().apply {
                moveTo(0f, -wingSpan * 0.18f)
                quadTo(side * wingSpan * 0.12f, -wingSpan * 0.34f, side * wingSpan * 0.18f, -wingSpan * 0.40f)
            }
            canvas.drawPath(antPath, antPaint)
        }
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // 2. ANIME / CARTOON FACE
    // -------------------------------------------------------------------------

    fun drawAnimeFaceFilter(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        face: TrackedFaceState,
        animPhase: Float,
        cropMatch: Boolean
    ) {
        val le = mapNormPoint(face.leftEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val re = mapNormPoint(face.rightEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val nose = mapNormPoint(face.noseTip, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val fc = mapNormPoint(face.faceCenter, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val lc = mapNormPoint(face.leftCheek, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val rc = mapNormPoint(face.rightCheek, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val mc = mapNormPoint(face.mouthCenter, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val span = eyeSpan(le, re)

        // Subtle luminous porcelain cel-shaded face glow
        val faceAura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                fc.x, fc.y, span * 1.48f,
                intArrayOf(
                    Color.argb(46, 255, 240, 238),
                    Color.argb(26, 244, 114, 182),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(fc.x, fc.y, span * 1.48f, faceAura)

        // Expressive oversized glossy anime eyes over left & right eyes
        val eyeW = span * 0.56f
        val eyeH = span * 0.52f
        val pulse = 0.90f + 0.10f * sin(animPhase * 2f * PI.toFloat())
        for ((eyePt, side) in listOf(le to -1f, re to 1f)) {
            canvas.save()
            canvas.translate(eyePt.x, eyePt.y)
            canvas.rotate(face.rollDeg)

            // Crisp white anime sclera
            val scleraRect = RectF(-eyeW * 0.5f, -eyeH * 0.48f, eyeW * 0.5f, eyeH * 0.50f)
            val scleraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(242, 252, 252, 255)
            }
            canvas.drawOval(scleraRect, scleraPaint)

            // Rich violet-to-cyan anime iris
            val irisW = eyeW * 0.72f
            val irisH = eyeH * 0.84f
            val irisRect = RectF(-irisW * 0.5f, -irisH * 0.44f, irisW * 0.5f, irisH * 0.48f)
            val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, irisRect.top, 0f, irisRect.bottom,
                    intArrayOf(
                        Color.rgb(30, 27, 75),
                        Color.rgb(124, 58, 237),
                        Color.rgb(236, 72, 153),
                        Color.rgb(56, 189, 248)
                    ),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawOval(irisRect, irisPaint)

            // Deep dark pupil
            val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 12, 32) }
            canvas.drawOval(RectF(-irisW * 0.28f, -irisH * 0.24f, irisW * 0.28f, irisH * 0.24f), pupilPaint)

            // Twin anime glossy catchlights
            val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(-irisW * 0.20f, -irisH * 0.19f, irisW * 0.18f * pulse, glintPaint)
            canvas.drawCircle(irisW * 0.20f, irisH * 0.16f, irisW * 0.09f * pulse, glintPaint)

            // Bold stylized cel-shaded upper eyelid lash arc
            val lashPath = Path().apply {
                moveTo(-eyeW * 0.58f, -eyeH * 0.04f)
                quadTo(0f, -eyeH * 0.66f, eyeW * 0.58f, -eyeH * 0.02f)
            }
            val lashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(4f, span * 0.068f)
                strokeCap = Paint.Cap.ROUND
                color = Color.rgb(22, 18, 36)
            }
            canvas.drawPath(lashPath, lashPaint)

            // Outer anime lash flick wing
            val wingFlick = Path().apply {
                moveTo(side * eyeW * 0.46f, -eyeH * 0.16f)
                lineTo(side * eyeW * 0.68f, -eyeH * 0.34f)
            }
            val flickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(2.5f, span * 0.036f)
                strokeCap = Paint.Cap.ROUND
                color = Color.rgb(22, 18, 36)
            }
            canvas.drawPath(wingFlick, flickPaint)

            // Subtle lower lash accent
            val lowerLash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(1.6f, span * 0.022f)
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(180, 32, 24, 48)
            }
            canvas.drawArc(
                RectF(-eyeW * 0.38f, eyeH * 0.12f, eyeW * 0.38f, eyeH * 0.52f),
                25f, 130f, false, lowerLash
            )

            // Cute arched anime eyebrow
            val browPath = Path().apply {
                moveTo(-eyeW * 0.42f, -eyeH * 0.72f)
                quadTo(0f, -eyeH * 0.96f, eyeW * 0.44f, -eyeH * 0.70f)
            }
            val browPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(2.5f, span * 0.034f)
                strokeCap = Paint.Cap.ROUND
                color = Color.rgb(42, 28, 52)
            }
            canvas.drawPath(browPath, browPaint)

            canvas.restore()
        }

        // Kawaii oval rose cheek blush with diagonal manga hatch lines (///)
        val hatchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(165, 244, 63, 94)
            strokeWidth = maxOf(1.6f, span * 0.020f)
            strokeCap = Paint.Cap.ROUND
        }
        for (cheek in listOf(lc, rc)) {
            canvas.save()
            canvas.translate(cheek.x, cheek.y)
            canvas.rotate(face.rollDeg)
            val rx = span * 0.28f
            val ry = span * 0.16f
            val blushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, 0f, rx,
                    intArrayOf(
                        Color.argb(150, 251, 113, 133),
                        Color.argb(65, 244, 114, 182),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.6f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawOval(RectF(-rx, -ry, rx, ry), blushPaint)
            // Classic anime blush lines
            for (h in listOf(-0.45f, 0f, 0.45f)) {
                canvas.drawLine(
                    rx * h - rx * 0.10f, ry * 0.42f,
                    rx * h + rx * 0.10f, -ry * 0.42f,
                    hatchPaint
                )
            }
            canvas.restore()
        }

        // Minimalist cel-shaded anime nose dot + tiny specular highlight
        canvas.save()
        canvas.translate(nose.x, nose.y)
        canvas.rotate(face.rollDeg)
        val noseStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(2f, span * 0.026f)
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(195, 58, 34, 52)
        }
        val noseTipPath = Path().apply {
            moveTo(-span * 0.04f, -span * 0.02f)
            lineTo(0f, span * 0.045f)
            lineTo(span * 0.04f, -span * 0.01f)
        }
        canvas.drawPath(noseTipPath, noseStroke)
        canvas.restore()

        // Cute tiny anime smile accent when mouth is mostly closed / open
        canvas.save()
        canvas.translate(mc.x, mc.y)
        canvas.rotate(face.rollDeg)
        if (face.mouthOpenRatio > 0.18f) {
            val openH = (span * 0.24f * (face.mouthOpenRatio * 1.4f).coerceIn(0.6f, 1.3f))
            val openPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(225, 29, 72) }
            val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(2f, span * 0.024f)
                color = Color.rgb(42, 18, 30)
            }
            val rect = RectF(-span * 0.16f, -openH * 0.35f, span * 0.16f, openH * 0.65f)
            canvas.drawArc(rect, 0f, 180f, true, openPaint)
            canvas.drawArc(rect, 0f, 180f, true, outline)
        } else {
            val smilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(2f, span * 0.024f)
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(200, 58, 22, 42)
            }
            val smile = Path().apply {
                moveTo(-span * 0.14f, -span * 0.02f)
                quadTo(0f, span * 0.08f, span * 0.14f, -span * 0.02f)
            }
            canvas.drawPath(smile, smilePaint)
        }
        canvas.restore()

        // Animated manga 4-point sparkles beside outer eyes
        val sparkPulse = 0.65f + 0.35f * sin(animPhase * 2f * PI.toFloat())
        drawSparkleStar(canvas, le.x - span * 0.62f, le.y - span * 0.42f, span * 0.16f * sparkPulse, Color.rgb(244, 114, 182))
        drawSparkleStar(canvas, re.x + span * 0.64f, re.y - span * 0.38f, span * 0.19f * (1.25f - sparkPulse * 0.4f), Color.rgb(192, 132, 252))
    }

    // -------------------------------------------------------------------------
    // 3. NEON DEVIL HORNS
    // -------------------------------------------------------------------------

    fun drawDevilHornsFilter(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        face: TrackedFaceState,
        animPhase: Float,
        cropMatch: Boolean
    ) {
        val le = mapNormPoint(face.leftEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val re = mapNormPoint(face.rightEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val forehead = mapNormPoint(face.foreheadCenter, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val span = eyeSpan(le, re)
        val pulse = 0.85f + 0.15f * sin(animPhase * 2f * PI.toFloat())

        // Soft dramatic crimson neon glow around upper forehead
        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                forehead.x, forehead.y - span * 0.25f, span * 1.45f,
                intArrayOf(
                    Color.argb((68 * pulse).toInt(), 255, 46, 99),
                    Color.argb(26, 225, 29, 72),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(forehead.x, forehead.y - span * 0.25f, span * 1.45f, auraPaint)

        // Subtle fiery crimson neon glint on both eyes
        val eyeGlintGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                0f, 0f, span * 0.14f,
                intArrayOf(
                    Color.argb((210 * pulse).toInt(), 255, 240, 245),
                    Color.argb((175 * pulse).toInt(), 255, 36, 90),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        for (eye in listOf(le, re)) {
            canvas.save()
            canvas.translate(eye.x, eye.y)
            canvas.drawCircle(0f, 0f, span * 0.14f, eyeGlintGlow)
            canvas.restore()
        }

        // Sculpted curved 3D Neon Devil Horns rising above temples
        canvas.save()
        canvas.translate(forehead.x, forehead.y - span * 0.08f)
        canvas.rotate(face.rollDeg)

        for (side in listOf(-1f, 1f)) {
            val baseOffsetX = side * span * 0.48f
            val baseOffsetY = span * 0.04f

            canvas.save()
            canvas.translate(baseOffsetX, baseOffsetY)
            canvas.scale(side, 1f)

            val hornPath = Path().apply {
                moveTo(-span * 0.18f, span * 0.04f)
                cubicTo(
                    -span * 0.16f, -span * 0.42f,
                    span * 0.18f, -span * 0.68f,
                    span * 0.46f, -span * 0.96f
                )
                cubicTo(
                    span * 0.44f, -span * 0.56f,
                    span * 0.24f, -span * 0.24f,
                    span * 0.22f, span * 0.04f
                )
                quadTo(0f, span * 0.14f, -span * 0.18f, span * 0.04f)
                close()
            }

            // Outer diffused neon crimson glow
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((175 * pulse).toInt(), 255, 23, 68)
                maskFilter = BlurMaskFilter(maxOf(8f, span * 0.16f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawPath(hornPath, glowPaint)

            // 3D glossy gradient ruby-to-electric-pink horn body
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    -span * 0.12f, span * 0.08f, span * 0.44f, -span * 0.94f,
                    intArrayOf(
                        Color.rgb(74, 4, 32),
                        Color.rgb(190, 18, 60),
                        Color.rgb(255, 46, 99),
                        Color.rgb(255, 196, 214)
                    ),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(hornPath, fillPaint)

            // Crisp glowing neon tube outline
            val neonOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(2.5f, span * 0.032f)
                color = Color.rgb(255, 92, 138)
            }
            canvas.drawPath(hornPath, neonOutline)

            // Curved white specular highlight ridge along inner edge
            val highlightPath = Path().apply {
                moveTo(-span * 0.06f, -span * 0.04f)
                cubicTo(
                    -span * 0.02f, -span * 0.36f,
                    span * 0.18f, -span * 0.58f,
                    span * 0.36f, -span * 0.80f
                )
            }
            val ridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(1.6f, span * 0.024f)
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(215, 255, 240, 245)
            }
            canvas.drawPath(highlightPath, ridgePaint)

            // Glowing emissive ring at horn base
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(2.5f, span * 0.035f)
                color = Color.argb(230, 255, 128, 171)
                maskFilter = BlurMaskFilter(maxOf(2f, span * 0.04f), BlurMaskFilter.Blur.SOLID)
            }
            canvas.drawArc(
                RectF(-span * 0.20f, -span * 0.04f, span * 0.24f, span * 0.14f),
                0f, 180f, false, ringPaint
            )

            canvas.restore()
        }

        // Animated rising glowing neon embers drifting around the horns
        val emberSeeds = listOf(-0.88f, -0.58f, -0.22f, 0.24f, 0.62f, 0.90f)
        for ((idx, baseX) in emberSeeds.withIndex()) {
            val progress = (animPhase + idx * 0.17f) % 1f
            val ex = baseX * span + sin((progress * 2f * PI + idx).toFloat()) * span * 0.08f
            val ey = -span * 0.18f - progress * span * 0.85f
            val alpha = ((1f - progress) * 230).toInt().coerceIn(0, 230)
            val emberRadius = span * (0.032f - progress * 0.015f).coerceAtLeast(0.012f)
            val emberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, 255, if (idx % 2 == 0) 64 else 140, 112)
                maskFilter = BlurMaskFilter(maxOf(2f, emberRadius * 0.9f), BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(ex, ey, emberRadius, emberPaint)
        }

        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // 4. 3D FLOWER CROWN
    // -------------------------------------------------------------------------

    fun drawFlowerCrownFilter(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        face: TrackedFaceState,
        animPhase: Float,
        cropMatch: Boolean
    ) {
        val le = mapNormPoint(face.leftEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val re = mapNormPoint(face.rightEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val forehead = mapNormPoint(face.foreheadCenter, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val span = eyeSpan(le, re)

        canvas.save()
        canvas.translate(forehead.x, forehead.y - span * 0.04f)
        canvas.rotate(face.rollDeg)

        val archW = span * 1.18f

        // Soft cast drop shadow onto forehead for realistic 3D depth
        val shadowPath = Path().apply {
            moveTo(-archW, span * 0.18f)
            quadTo(0f, -span * 0.30f, archW, span * 0.18f)
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(10f, span * 0.22f)
            strokeCap = Paint.Cap.ROUND
            color = Color.argb(72, 18, 22, 18)
            maskFilter = BlurMaskFilter(maxOf(6f, span * 0.12f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawPath(shadowPath, shadowPaint)

        // Braided botanical emerald vine wreath
        val vinePath = Path().apply {
            moveTo(-archW, span * 0.14f)
            quadTo(0f, -span * 0.34f, archW, span * 0.14f)
        }
        val vinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = maxOf(4f, span * 0.075f)
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                -archW, 0f, archW, 0f,
                intArrayOf(
                    Color.rgb(20, 83, 45),
                    Color.rgb(22, 163, 74),
                    Color.rgb(15, 118, 110),
                    Color.rgb(20, 83, 45)
                ),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(vinePath, vinePaint)

        // Layered shaded botanical leaves tucked along the vine
        val leafAngles = listOf(-0.88f, -0.60f, -0.32f, 0.0f, 0.32f, 0.60f, 0.88f)
        for (lf in leafAngles) {
            val lx = lf * archW
            val ly = (lf * lf) * span * 0.24f - span * 0.10f
            drawBotanicalLeaf(canvas, lx - span * 0.11f, ly, span * 0.22f, -34f + lf * 24f)
            drawBotanicalLeaf(canvas, lx + span * 0.11f, ly, span * 0.22f, 34f + lf * 24f)
        }

        // Lush 3D layered blossoms: hero center rose, blush peonies, ivory daisies, lavender buttercups
        data class BlossomSpec(
            val xFrac: Float,
            val radiusFrac: Float,
            val outerColor: Int,
            val innerColor: Int,
            val centerColor: Int,
            val petals: Int
        )
        val blossoms = listOf(
            BlossomSpec(-0.92f, 0.16f, Color.rgb(192, 132, 252), Color.rgb(243, 232, 255), Color.rgb(251, 191, 36), 6),
            BlossomSpec(-0.62f, 0.21f, Color.rgb(255, 251, 235), Color.rgb(254, 243, 199), Color.rgb(245, 158, 11), 8),
            BlossomSpec(-0.32f, 0.24f, Color.rgb(251, 113, 133), Color.rgb(254, 205, 211), Color.rgb(253, 224, 71), 7),
            BlossomSpec(0.0f, 0.30f, Color.rgb(225, 29, 72), Color.rgb(253, 164, 175), Color.rgb(254, 240, 138), 9),
            BlossomSpec(0.32f, 0.24f, Color.rgb(251, 113, 133), Color.rgb(254, 205, 211), Color.rgb(253, 224, 71), 7),
            BlossomSpec(0.62f, 0.21f, Color.rgb(255, 251, 235), Color.rgb(254, 243, 199), Color.rgb(245, 158, 11), 8),
            BlossomSpec(0.92f, 0.16f, Color.rgb(192, 132, 252), Color.rgb(243, 232, 255), Color.rgb(251, 191, 36), 6)
        )
        for ((idx, b) in blossoms.withIndex()) {
            val bx = b.xFrac * archW
            val by = (b.xFrac * b.xFrac) * span * 0.25f - span * 0.10f
            val gentleBreath = 1f + 0.03f * sin((animPhase * 2f * PI + idx * 0.9).toFloat())
            draw3dBlossom(
                canvas = canvas,
                cx = bx,
                cy = by,
                radius = span * b.radiusFrac * gentleBreath,
                outerColor = b.outerColor,
                innerColor = b.innerColor,
                centerColor = b.centerColor,
                petalCount = b.petals
            )
        }

        // Gently swaying falling flower petals drifting beside the crown
        val petalColors = listOf(Color.rgb(253, 164, 175), Color.rgb(254, 205, 211), Color.rgb(255, 251, 235), Color.rgb(216, 180, 254))
        for (i in 0..3) {
            val p = (animPhase + i * 0.26f) % 1f
            val px = (if (i % 2 == 0) -1f else 1f) * (span * 0.95f + sin((p * 3f * PI + i).toFloat()) * span * 0.18f)
            val py = -span * 0.20f + p * span * 1.15f
            val alpha = ((1f - p * 0.8f) * 220).toInt().coerceIn(0, 220)
            canvas.save()
            canvas.translate(px, py)
            canvas.rotate(p * 180f + i * 45f)
            val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(alpha, Color.red(petalColors[i]), Color.green(petalColors[i]), Color.blue(petalColors[i]))
            }
            canvas.drawOval(RectF(-span * 0.06f, -span * 0.032f, span * 0.06f, span * 0.032f), petalPaint)
            canvas.restore()
        }

        canvas.restore()
    }

    private fun drawBotanicalLeaf(canvas: Canvas, cx: Float, cy: Float, length: Float, angleDeg: Float) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleDeg)
        val leafPath = Path().apply {
            moveTo(0f, 0f)
            quadTo(length * 0.48f, -length * 0.36f, length, 0f)
            quadTo(length * 0.48f, length * 0.36f, 0f, 0f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, -length * 0.25f, length, length * 0.25f,
                Color.rgb(52, 211, 153),
                Color.rgb(6, 78, 59),
                Shader.TileMode.CLAMP
            )
        }
        val vein = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 209, 250, 229)
            strokeWidth = maxOf(1f, length * 0.03f)
        }
        canvas.drawPath(leafPath, paint)
        canvas.drawLine(length * 0.08f, 0f, length * 0.85f, 0f, vein)
        canvas.restore()
    }

    private fun draw3dBlossom(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        outerColor: Int,
        innerColor: Int,
        centerColor: Int,
        petalCount: Int
    ) {
        canvas.save()
        canvas.translate(cx, cy)

        // Subtle contact shadow beneath the blossom
        val drop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 24, 16, 20)
            maskFilter = BlurMaskFilter(maxOf(2f, radius * 0.25f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(0f, radius * 0.12f, radius * 0.92f, drop)

        // Outer shaded petal ring
        for (i in 0 until petalCount) {
            val angle = (360f / petalCount) * i
            canvas.save()
            canvas.rotate(angle)
            val petalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, -radius * 0.45f, radius * 0.72f,
                    intArrayOf(innerColor, outerColor),
                    null, Shader.TileMode.CLAMP
                )
            }
            canvas.drawOval(
                RectF(-radius * 0.34f, -radius * 0.98f, radius * 0.34f, -radius * 0.12f),
                petalPaint
            )
            canvas.restore()
        }

        // Inner offset petal ring for lush 3D rose/peony volume
        for (i in 0 until petalCount) {
            val angle = (360f / petalCount) * i + (180f / petalCount)
            canvas.save()
            canvas.rotate(angle)
            val innerPetalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, -radius * 0.30f, radius * 0.48f,
                    intArrayOf(Color.WHITE, innerColor, outerColor),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawOval(
                RectF(-radius * 0.24f, -radius * 0.66f, radius * 0.24f, -radius * 0.06f),
                innerPetalPaint
            )
            canvas.restore()
        }

        // Golden shaded stamen center + tiny pollen dots
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                -radius * 0.06f, -radius * 0.06f, radius * 0.34f,
                intArrayOf(Color.rgb(255, 251, 235), centerColor, Color.rgb(180, 83, 9)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(0f, 0f, radius * 0.28f, corePaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 146, 64, 14) }
        for (d in 0 until 6) {
            val a = d * (PI / 3.0)
            canvas.drawCircle(
                (cos(a) * radius * 0.16f).toFloat(),
                (sin(a) * radius * 0.16f).toFloat(),
                maxOf(1f, radius * 0.045f),
                dotPaint
            )
        }
        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // 5. PIXEL THUG LIFE SUNGLASSES (8-bit stepped shades)
    // -------------------------------------------------------------------------

    fun drawPixelThugLifeShadesFilter(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        face: TrackedFaceState,
        animPhase: Float,
        cropMatch: Boolean
    ) {
        val le = mapNormPoint(face.leftEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val re = mapNormPoint(face.rightEye, face.frameWidth, face.frameHeight, canvasW, canvasH, cropMatch)
        val span = eyeSpan(le, re)
        val midX = (le.x + re.x) * 0.5f
        val midY = (le.y + re.y) * 0.5f

        // 24x8 classic stepped pixel grid centered over the eyes
        val cols = 24
        val rows = 8
        val px = (span * 2.28f) / cols
        val leftX = -cols * 0.5f * px
        val topY = -rows * 0.42f * px

        canvas.save()
        canvas.translate(midX, midY)
        canvas.rotate(face.rollDeg)

        val blackPaint = Paint().apply {
            color = Color.rgb(12, 12, 14)
            isAntiAlias = false
        }
        val frameEdgePaint = Paint().apply {
            color = Color.rgb(44, 46, 54)
            isAntiAlias = false
        }
        val glintWhite = Paint().apply {
            color = Color.rgb(248, 250, 252)
            isAntiAlias = false
        }

        // Exact 8-bit classic Thug Life "Deal With It" pixel mask:
        // 'B' = black frame/lens, 'W' = classic diagonal white pixel sheen
        val pattern = listOf(
            "BBBBBBBBBBBBBBBBBBBBBBBB",
            "BWWWWBBBBWWBBWWWWBBBBWWB",
            "BBWWBBBBWWBBBBWWBBBBWWBB",
            ".BBWBBBBWBBBBBBWBBBBWBB.",
            "..BBBBBBB......BBBBBBB..",
            "...BBBBB........BBBBB...",
            "....BBB..........BBB....",
            "........................"
        )

        // Draw chunky side temple bars extending slightly toward ears
        val templeTop = topY
        canvas.drawRect(leftX - px * 1.4f, templeTop, leftX + px * 0.2f, templeTop + px * 1.2f, blackPaint)
        canvas.drawRect(leftX + cols * px - px * 0.2f, templeTop, leftX + (cols + 1.4f) * px, templeTop + px * 1.2f, blackPaint)

        // Subtle crisp top rim highlight for depth
        canvas.drawRect(leftX, topY - px * 0.18f, leftX + cols * px, topY + px * 0.10f, frameEdgePaint)

        // Animated sweeping glint column shifting across the white sheen pixels
        val sweepCol = ((animPhase * 1.25f) * (cols + 6)).toInt() - 3

        for ((r, rowStr) in pattern.withIndex()) {
            for ((c, ch) in rowStr.withIndex()) {
                if (ch == '.') continue
                val rx = leftX + c * px
                val ry = topY + r * px
                // Small +0.6f bleed avoids hairline anti-alias gaps between adjacent pixel blocks
                val rect = RectF(rx, ry, rx + px + 0.6f, ry + px + 0.6f)
                val paint = when {
                    ch == 'W' -> glintWhite
                    ch == 'B' && (r in 1..4) && (c == sweepCol || c == sweepCol + 1) -> {
                        Paint().apply {
                            color = Color.argb(115, 255, 255, 255)
                            isAntiAlias = false
                        }.also { canvas.drawRect(rect, blackPaint) }
                    }
                    else -> blackPaint
                }
                canvas.drawRect(rect, paint)
            }
        }

        // Pixel-art golden boss glint star sparkling off top-right frame corner
        val glintPulse = 0.55f + 0.45f * sin(animPhase * 2f * PI.toFloat())
        val gp = maxOf(2f, px * 0.68f * glintPulse)
        val gcx = leftX + (cols - 0.5f) * px
        val gcy = topY - px * 0.5f
        val starPaint = Paint().apply {
            color = Color.rgb(250, 204, 21)
            isAntiAlias = false
        }
        val starCore = Paint().apply {
            color = Color.WHITE
            isAntiAlias = false
        }
        canvas.drawRect(gcx - gp * 0.5f, gcy - gp * 2.1f, gcx + gp * 0.5f, gcy + gp * 2.1f, starPaint)
        canvas.drawRect(gcx - gp * 2.1f, gcy - gp * 0.5f, gcx + gp * 2.1f, gcy + gp * 0.5f, starPaint)
        canvas.drawRect(gcx - gp * 0.5f, gcy - gp * 0.5f, gcx + gp * 0.5f, gcy + gp * 0.5f, starCore)

        canvas.restore()
    }

    // -------------------------------------------------------------------------
    // Shared Sparkle Star helper
    // -------------------------------------------------------------------------

    private fun drawSparkleStar(canvas: Canvas, cx: Float, cy: Float, r: Float, tintColor: Int) {
        if (r <= 1f) return
        val inner = r * 0.22f
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, Color.red(tintColor), Color.green(tintColor), Color.blue(tintColor))
            maskFilter = BlurMaskFilter(maxOf(2f, r * 0.35f), BlurMaskFilter.Blur.NORMAL)
        }
        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawPath(path, glow)
        canvas.drawPath(path, core)
    }
}
