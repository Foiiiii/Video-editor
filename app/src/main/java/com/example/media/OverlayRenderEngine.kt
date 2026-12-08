package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.domain.model.BlendModeOption
import com.example.domain.model.ChromaKeyConfig
import com.example.domain.model.ClipForgeProject
import com.example.domain.model.ColorAdjustments
import com.example.domain.model.OverlayItem
import com.example.domain.model.OverlayType
import com.example.domain.model.ShapeType
import com.example.domain.model.TextAlignment
import com.example.domain.model.TextAnimation
import com.example.domain.model.TextItem
import com.example.domain.model.interpolateKeyframes
import com.example.ui.theme.VideoFontCatalog
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object OverlayRenderEngine {

    fun buildAndroidColorMatrix(adj: ColorAdjustments): ColorMatrix {
        val result = ColorMatrix()

        // Saturation
        val sat = (1f + adj.saturation).coerceIn(0f, 2f)
        val satMatrix = ColorMatrix().apply { setSaturation(sat) }
        result.postConcat(satMatrix)

        // Contrast + Brightness + Exposure
        val contrastScale = (1f + adj.contrast).coerceIn(0.2f, 2.2f)
        val exposureScale = 2f.pow(adj.exposure * 0.8f)
        val totalScale = contrastScale * exposureScale
        val brightnessOffset = (adj.brightness * 90f) + (1f - contrastScale) * 128f

        // Temperature & Tint channel multipliers
        val rMult = (1f + adj.temperature * 0.28f + adj.tint * 0.12f).coerceIn(0.5f, 1.6f)
        val gMult = (1f - adj.tint * 0.22f).coerceIn(0.5f, 1.6f)
        val bMult = (1f - adj.temperature * 0.28f + adj.tint * 0.12f).coerceIn(0.5f, 1.6f)

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                totalScale * rMult, 0f, 0f, 0f, brightnessOffset,
                0f, totalScale * gMult, 0f, 0f, brightnessOffset,
                0f, 0f, totalScale * bMult, 0f, brightnessOffset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(toneMatrix)
        return result
    }

    /**
     * Converts ColorAdjustments into a 4x4 column-major OpenGL matrix for Media3 RgbMatrix.
     */
    fun buildGlRgbMatrix4x4(adj: ColorAdjustments): FloatArray {
        val cm = buildAndroidColorMatrix(adj).array
        // Android ColorMatrix is 5x4 row-major; convert to 4x4 column-major OpenGL matrix
        val tx = cm[4] / 255f
        val ty = cm[9] / 255f
        val tz = cm[14] / 255f
        return floatArrayOf(
            cm[0], cm[5], cm[10], 0f,
            cm[1], cm[6], cm[11], 0f,
            cm[2], cm[7], cm[12], 0f,
            tx,    ty,    tz,     1f
        )
    }

    fun applyChromaKey(source: Bitmap, config: ChromaKeyConfig): Bitmap {
        if (!config.enabled) return source
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val targetR = android.graphics.Color.red(config.targetColorHex.toInt())
        val targetG = android.graphics.Color.green(config.targetColorHex.toInt())
        val targetB = android.graphics.Color.blue(config.targetColorHex.toInt())
        val maxDist = 441.67f
        val tol = config.tolerance.coerceIn(0.05f, 0.9f) * maxDist
        val feather = config.feather.coerceIn(0.01f, 0.4f) * maxDist

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a == 0) continue
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val dr = (r - targetR).toFloat()
            val dg = (g - targetG).toFloat()
            val db = (b - targetB).toFloat()
            val dist = kotlin.math.sqrt(dr * dr + dg * dg + db * db)
            if (dist < tol) {
                pixels[i] = (c and 0x00FFFFFF)
            } else if (dist < tol + feather) {
                val factor = ((dist - tol) / feather).coerceIn(0f, 1f)
                val newA = (a * factor).toInt().coerceIn(0, 255)
                pixels[i] = (newA shl 24) or (c and 0x00FFFFFF)
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    fun renderTimelineOverlayFrame(
        context: Context,
        project: ClipForgeProject,
        timelineMs: Long,
        canvasWidth: Int,
        canvasHeight: Int,
        cachedOverlayBitmaps: MutableMap<String, Bitmap>
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        // Active main clip vignette
        val activeRange = project.mainClipRanges().firstOrNull { (_, s, e) -> timelineMs in s until e }
        if (activeRange != null) {
            val vignette = activeRange.first.adjustments.vignette
            if (vignette > 0.01f) {
                val radius = max(canvasWidth, canvasHeight) * 0.75f
                val vPaint = Paint().apply {
                    shader = RadialGradient(
                        canvasWidth / 2f,
                        canvasHeight / 2f,
                        radius,
                        intArrayOf(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.argb((vignette * 195).toInt().coerceIn(0, 220), 0, 0, 0)
                        ),
                        floatArrayOf(0.42f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, canvasWidth.toFloat(), canvasHeight.toFloat(), vPaint)
            }
        }

        // Render Overlay Items (PIP, Stickers, Shapes)
        for (item in project.overlayItems) {
            if (timelineMs < item.startTimeMs || timelineMs > item.endTimeMs) continue
            val localMs = timelineMs - item.startTimeMs
            val interp = interpolateKeyframes(
                item.keyframes, localMs, item.posX, item.posY, item.scale, item.rotationDeg, item.opacity
            )
            drawOverlayItem(context, canvas, item, interp.posX, interp.posY, interp.scale, interp.rotationDeg, interp.opacity, canvasWidth, canvasHeight, cachedOverlayBitmaps)
        }

        // Render Text & Captions
        for (textItem in project.textItems) {
            if (timelineMs < textItem.startTimeMs || timelineMs > textItem.endTimeMs) continue
            val localMs = timelineMs - textItem.startTimeMs
            val interp = interpolateKeyframes(
                textItem.keyframes, localMs, textItem.posX, textItem.posY, textItem.scale, textItem.rotationDeg, textItem.opacity
            )
            drawTextItem(context, canvas, textItem, localMs, interp.posX, interp.posY, interp.scale, interp.rotationDeg, interp.opacity, canvasWidth, canvasHeight)
        }

        return bitmap
    }

    private fun drawOverlayItem(
        context: Context,
        canvas: Canvas,
        item: OverlayItem,
        posX: Float,
        posY: Float,
        scale: Float,
        rotationDeg: Float,
        opacity: Float,
        w: Int,
        h: Int,
        cache: MutableMap<String, Bitmap>
    ) {
        val cx = posX * w
        val cy = posY * h
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(rotationDeg)
        canvas.scale(scale, scale)

        val alpha = (opacity * 255).toInt().coerceIn(0, 255)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = alpha
            xfermode = when (item.blendMode) {
                BlendModeOption.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                BlendModeOption.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                BlendModeOption.OVERLAY -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                BlendModeOption.DARKEN -> PorterDuffXfermode(PorterDuff.Mode.DARKEN)
                BlendModeOption.LIGHTEN -> PorterDuffXfermode(PorterDuff.Mode.LIGHTEN)
                BlendModeOption.NORMAL -> null
            }
        }

        when (item.type) {
            OverlayType.STICKER -> {
                val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = min(w, h) * 0.14f
                    textAlign = Paint.Align.CENTER
                    this.alpha = alpha
                }
                val fm = tPaint.fontMetrics
                val baseline = -(fm.ascent + fm.descent) / 2f
                canvas.drawText(item.emojiOrSticker, 0f, baseline, tPaint)
            }
            OverlayType.SHAPE -> {
                val size = min(w, h) * 0.24f
                val half = size / 2f
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = item.fillColorHex.toInt()
                    this.alpha = alpha
                    style = Paint.Style.FILL
                    xfermode = paint.xfermode
                }
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = item.strokeColorHex.toInt()
                    this.alpha = alpha
                    style = Paint.Style.STROKE
                    strokeWidth = size * 0.04f
                }
                val path = buildShapePath(item.shapeType, half)
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }
            OverlayType.PIP -> {
                val uriStr = item.mediaUriString
                if (!uriStr.isNullOrBlank()) {
                    val key = "${item.id}_${item.chromaKey.enabled}_${item.chromaKey.tolerance}"
                    val bmp = cache.getOrPut(key) {
                        val path = Uri.parse(uriStr).path
                        val raw = if (path != null && File(path).exists()) {
                            BitmapFactory.decodeFile(path)
                        } else {
                            runCatching {
                                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                                    BitmapFactory.decodeStream(it)
                                }
                            }.getOrNull()
                        } ?: Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                        val maxSide = 480
                        val r = min(1f, maxSide.toFloat() / max(raw.width, raw.height))
                        val scaled = Bitmap.createScaledBitmap(
                            raw,
                            max(1, (raw.width * r).toInt()),
                            max(1, (raw.height * r).toInt()),
                            true
                        )
                        if (scaled !== raw) raw.recycle()
                        if (item.chromaKey.enabled) {
                            val keyed = applyChromaKey(scaled, item.chromaKey)
                            scaled.recycle()
                            keyed
                        } else scaled
                    }
                    val targetW = w * 0.36f
                    val aspect = bmp.height.toFloat() / max(1, bmp.width)
                    val targetH = targetW * aspect
                    val dst = RectF(-targetW / 2f, -targetH / 2f, targetW / 2f, targetH / 2f)
                    canvas.drawBitmap(bmp, null, dst, paint)
                }
            }
        }
        canvas.restore()
    }

    private fun buildShapePath(type: ShapeType, half: Float): Path {
        val path = Path()
        when (type) {
            ShapeType.RECTANGLE -> path.addRect(-half, -half * 0.7f, half, half * 0.7f, Path.Direction.CW)
            ShapeType.ROUNDED_RECT -> path.addRoundRect(
                RectF(-half, -half * 0.65f, half, half * 0.65f),
                half * 0.25f, half * 0.25f, Path.Direction.CW
            )
            ShapeType.CIRCLE -> path.addCircle(0f, 0f, half, Path.Direction.CW)
            ShapeType.TRIANGLE -> {
                path.moveTo(0f, -half)
                path.lineTo(half, half * 0.85f)
                path.lineTo(-half, half * 0.85f)
                path.close()
            }
            ShapeType.STAR -> {
                val points = 5
                val outerR = half
                val innerR = half * 0.44f
                for (i in 0 until points * 2) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val angle = Math.toRadians((i * 36.0) - 90.0)
                    val x = (r * cos(angle)).toFloat()
                    val y = (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            ShapeType.ARROW -> {
                path.moveTo(-half, -half * 0.28f)
                path.lineTo(half * 0.2f, -half * 0.28f)
                path.lineTo(half * 0.2f, -half * 0.7f)
                path.lineTo(half, 0f)
                path.lineTo(half * 0.2f, half * 0.7f)
                path.lineTo(half * 0.2f, half * 0.28f)
                path.lineTo(-half, half * 0.28f)
                path.close()
            }
            ShapeType.BUBBLE -> {
                path.addRoundRect(RectF(-half, -half * 0.75f, half, half * 0.45f), half * 0.22f, half * 0.22f, Path.Direction.CW)
                path.moveTo(-half * 0.35f, half * 0.45f)
                path.lineTo(-half * 0.55f, half * 0.85f)
                path.lineTo(0f, half * 0.45f)
                path.close()
            }
            ShapeType.HEART -> {
                path.moveTo(0f, half * 0.75f)
                path.cubicTo(-half * 1.25f, half * 0.05f, -half * 0.7f, -half * 0.95f, 0f, -half * 0.3f)
                path.cubicTo(half * 0.7f, -half * 0.95f, half * 1.25f, half * 0.05f, 0f, half * 0.75f)
                path.close()
            }
        }
        return path
    }

    private fun drawTextItem(
        context: Context,
        canvas: Canvas,
        item: TextItem,
        localMs: Long,
        posX: Float,
        posY: Float,
        scale: Float,
        rotationDeg: Float,
        opacity: Float,
        w: Int,
        h: Int
    ) {
        val animDuration = 400f
        val progress = (localMs / animDuration).coerceIn(0f, 1f)
        var animAlpha = 1f
        var animOffsetY = 0f
        var animOffsetX = 0f
        var animScale = 1f
        var displayText = item.text

        when (item.animation) {
            TextAnimation.NONE -> Unit
            TextAnimation.FADE -> animAlpha = progress
            TextAnimation.SLIDE_UP -> {
                animAlpha = progress
                animOffsetY = (1f - progress) * h * 0.06f
            }
            TextAnimation.SLIDE_LEFT -> {
                animAlpha = progress
                animOffsetX = (1f - progress) * w * 0.08f
            }
            TextAnimation.POP -> {
                animAlpha = progress
                animScale = if (progress < 0.7f) 0.5f + (progress / 0.7f) * 0.65f else 1.15f - ((progress - 0.7f) / 0.3f) * 0.15f
            }
            TextAnimation.TYPEWRITER -> {
                val charCount = ((localMs.toFloat() / max(300L, item.durationMs / 2)) * item.text.length)
                    .toInt().coerceIn(1, max(1, item.text.length))
                displayText = item.text.take(charCount)
            }
        }

        val finalAlpha = (opacity * animAlpha * 255).toInt().coerceIn(0, 255)
        val typeface = VideoFontCatalog.getTypeface(context, item.fontId)
        val pxSize = (item.fontSizeSp / 360f) * min(w, h)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = pxSize
            color = item.colorHex.toInt()
            alpha = finalAlpha
            if (item.shadowEnabled) {
                setShadowLayer(pxSize * 0.14f, 0f, pxSize * 0.08f, android.graphics.Color.argb((finalAlpha * 0.75f).toInt(), 0, 0, 0))
            }
        }

        val align = when (item.alignment) {
            TextAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
            TextAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            TextAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
        }

        val maxWidth = (w * 0.85f).toInt().coerceAtLeast(100)
        val layout = StaticLayout.Builder.obtain(displayText, 0, displayText.length, textPaint, maxWidth)
            .setAlignment(align)
            .setIncludePad(false)
            .build()

        var textWidth = 0f
        for (i in 0 until layout.lineCount) {
            textWidth = max(textWidth, layout.getLineWidth(i))
        }
        val textHeight = layout.height.toFloat()

        canvas.save()
        canvas.translate(posX * w + animOffsetX, posY * h + animOffsetY)
        canvas.rotate(rotationDeg)
        canvas.scale(scale * animScale, scale * animScale)

        if (item.backgroundAlpha > 0.01f) {
            val padX = pxSize * 0.45f
            val padY = pxSize * 0.25f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.backgroundColorHex.toInt()
                alpha = (item.backgroundAlpha * finalAlpha).toInt().coerceIn(0, 255)
            }
            canvas.drawRoundRect(
                RectF(-textWidth / 2f - padX, -textHeight / 2f - padY, textWidth / 2f + padX, textHeight / 2f + padY),
                pxSize * 0.25f, pxSize * 0.25f, bgPaint
            )
        }

        canvas.translate(-maxWidth / 2f, -textHeight / 2f)

        if (item.outlineWidth > 0.2f) {
            val strokePaint = TextPaint(textPaint).apply {
                style = Paint.Style.STROKE
                strokeWidth = (item.outlineWidth / 360f) * min(w, h) * 1.4f
                strokeJoin = Paint.Join.ROUND
                color = item.outlineColorHex.toInt()
                alpha = finalAlpha
                clearShadowLayer()
            }
            val strokeLayout = StaticLayout.Builder.obtain(displayText, 0, displayText.length, strokePaint, maxWidth)
                .setAlignment(align)
                .setIncludePad(false)
                .build()
            strokeLayout.draw(canvas)
        }

        layout.draw(canvas)
        canvas.restore()
    }
}
