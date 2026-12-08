package com.example.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

@Serializable
enum class AspectRatioOption(val label: String, val ratio: Float, val widthWeight: Int, val heightWeight: Int) {
    RATIO_9_16("9:16", 9f / 16f, 9, 16),
    RATIO_16_9("16:9", 16f / 9f, 16, 9),
    RATIO_1_1("1:1", 1f, 1, 1),
    RATIO_4_5("4:5", 4f / 5f, 4, 5),
    ORIGINAL("Original", 9f / 16f, 9, 16)
}

@Serializable
enum class BlendModeOption(val label: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay"),
    DARKEN("Darken"),
    LIGHTEN("Lighten")
}

@Serializable
enum class TransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    ZOOM_IN("Zoom In"),
    ZOOM_OUT("Zoom Out"),
    WIPE_LEFT("Wipe Left"),
    WIPE_UP("Wipe Up"),
    FLASH("Flash")
}

@Serializable
enum class TextAnimation(val label: String) {
    NONE("None"),
    FADE("Fade"),
    SLIDE_UP("Slide Up"),
    SLIDE_LEFT("Slide Left"),
    POP("Pop"),
    TYPEWRITER("Typewriter")
}

@Serializable
enum class TextAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
enum class ShapeType(val label: String) {
    RECTANGLE("Box"),
    ROUNDED_RECT("Pill"),
    CIRCLE("Circle"),
    STAR("Star"),
    ARROW("Arrow"),
    BUBBLE("Callout"),
    HEART("Heart"),
    TRIANGLE("Triangle")
}

@Serializable
enum class OverlayType {
    PIP,
    STICKER,
    SHAPE
}

@Serializable
enum class ExportResolution(val label: String, val shortSidePx: Int) {
    HD_720("720p HD", 720),
    FHD_1080("1080p FHD", 1080)
}

@Serializable
enum class ExportQuality(val label: String, val bitrateMbps: Int) {
    STANDARD("Standard", 6),
    HIGH("High", 12),
    ULTRA("Ultra", 20)
}

@Serializable
data class ColorAdjustments(
    val presetId: String = "original",
    val brightness: Float = 0f,     // -1f..1f
    val contrast: Float = 0f,       // -1f..1f
    val saturation: Float = 0f,     // -1f..1f
    val exposure: Float = 0f,       // -1f..1f
    val temperature: Float = 0f,    // -1f..1f
    val tint: Float = 0f,           // -1f..1f
    val sharpness: Float = 0f,      // 0f..1f
    val vignette: Float = 0f,       // 0f..1f
    val blur: Float = 0f            // 0f..1f
)

data class FilterPreset(
    val id: String,
    val name: String,
    val accentHex: Long,
    val adjustments: ColorAdjustments
)

object FilterPresets {
    val all: List<FilterPreset> = listOf(
        FilterPreset("original", "Original", 0xFF687188, ColorAdjustments(presetId = "original")),
        FilterPreset("cinematic", "Cinematic", 0xFF00E5CC, ColorAdjustments("cinematic", contrast = 0.22f, saturation = -0.10f, temperature = -0.08f, vignette = 0.35f)),
        FilterPreset("teal_orange", "Teal & Orange", 0xFFFF7849, ColorAdjustments("teal_orange", contrast = 0.25f, saturation = 0.18f, temperature = 0.22f, tint = -0.15f, vignette = 0.22f)),
        FilterPreset("vivid", "Vivid Pop", 0xFFEC4899, ColorAdjustments("vivid", brightness = 0.08f, contrast = 0.20f, saturation = 0.45f, sharpness = 0.35f)),
        FilterPreset("warm_golden", "Golden Hour", 0xFFF59E0B, ColorAdjustments("warm_golden", brightness = 0.10f, exposure = 0.12f, saturation = 0.22f, temperature = 0.42f)),
        FilterPreset("nordic_cool", "Cool Nordic", 0xFF38BDF8, ColorAdjustments("nordic_cool", contrast = 0.14f, saturation = -0.15f, temperature = -0.35f, tint = 0.08f)),
        FilterPreset("noir_bw", "Noir B&W", 0xFFE2E8F0, ColorAdjustments("noir_bw", contrast = 0.45f, saturation = -1.0f, sharpness = 0.3f, vignette = 0.45f)),
        FilterPreset("vintage_film", "Vintage 90s", 0xFFD97706, ColorAdjustments("vintage_film", brightness = 0.05f, contrast = -0.12f, saturation = -0.20f, temperature = 0.28f, vignette = 0.32f)),
        FilterPreset("cyberpunk", "Cyber Neon", 0xFF8B5CF6, ColorAdjustments("cyberpunk", contrast = 0.32f, saturation = 0.40f, temperature = -0.25f, tint = 0.42f)),
        FilterPreset("pastel", "Pastel Soft", 0xFFF472B6, ColorAdjustments("pastel", brightness = 0.18f, contrast = -0.20f, saturation = -0.10f, exposure = 0.12f)),
        FilterPreset("moody", "Moody Dark", 0xFF475569, ColorAdjustments("moody", brightness = -0.16f, contrast = 0.30f, saturation = -0.25f, vignette = 0.50f)),
        FilterPreset("hdr_crisp", "Crisp HDR", 0xFF10B981, ColorAdjustments("hdr_crisp", contrast = 0.32f, saturation = 0.20f, sharpness = 0.65f)),
        FilterPreset("sepia", "Sepia Retro", 0xFFB45309, ColorAdjustments("sepia", contrast = 0.10f, saturation = -0.65f, temperature = 0.55f, vignette = 0.30f)),
        FilterPreset("sunset", "Sunset Glow", 0xFFFF4D6D, ColorAdjustments("sunset", brightness = 0.06f, saturation = 0.32f, temperature = 0.36f, tint = 0.22f)),
        FilterPreset("emerald", "Forest Emerald", 0xFF059669, ColorAdjustments("emerald", contrast = 0.15f, saturation = 0.10f, temperature = -0.15f, tint = -0.30f)),
        FilterPreset("matte_fade", "Matte Fade", 0xFF94A3B8, ColorAdjustments("matte_fade", brightness = 0.12f, contrast = -0.28f, saturation = -0.18f))
    )
}

@Serializable
data class Keyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

@Serializable
data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val targetColorHex: Long = 0xFF00FF00,
    val tolerance: Float = 0.32f,
    val feather: Float = 0.12f
)

@Serializable
data class ClipTransform(
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val scale: Float = 1f,
    val panX: Float = 0f,   // -1f..1f
    val panY: Float = 0f    // -1f..1f
)

@Serializable
data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val displayName: String,
    val isImage: Boolean = false,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val isReversed: Boolean = false,
    val reversedUriString: String? = null,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val transform: ClipTransform = ClipTransform(),
    val transitionOut: TransitionType = TransitionType.NONE,
    val transitionDurationMs: Long = 600L,
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val backgroundBlur: Float = 0f,
    val keyframes: List<Keyframe> = emptyList(),
    val thumbnailPaths: List<String> = emptyList(),
    val width: Int = 1080,
    val height: Int = 1920,
    val fileSizeBytes: Long = 0L
) {
    val activeUriString: String
        get() = if (isReversed && !reversedUriString.isNullOrBlank()) reversedUriString else uriString

    val effectiveDurationMs: Long
        get() {
            val trimmed = (trimEndMs - trimStartMs).coerceAtLeast(200L)
            return (trimmed / speed.coerceIn(0.1f, 10f)).toLong().coerceAtLeast(200L)
        }
}

@Serializable
data class OverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val type: OverlayType,
    val mediaUriString: String? = null,
    val isVideo: Boolean = false,
    val emojiOrSticker: String = "✨",
    val shapeType: ShapeType = ShapeType.ROUNDED_RECT,
    val fillColorHex: Long = 0xFF00E5CC,
    val strokeColorHex: Long = 0xFFFFFFFF,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 3000L,
    val sourceDurationMs: Long = 3000L,
    val trimStartMs: Long = 0L,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: BlendModeOption = BlendModeOption.NORMAL,
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val keyframes: List<Keyframe> = emptyList()
) {
    val endTimeMs: Long get() = startTimeMs + durationMs
}

@Serializable
data class TextItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "Tap to edit",
    val fontId: String = "bebas",
    val fontSizeSp: Float = 32f,
    val colorHex: Long = 0xFFFFFFFF,
    val outlineColorHex: Long = 0xFF000000,
    val outlineWidth: Float = 2f,
    val shadowEnabled: Boolean = true,
    val backgroundColorHex: Long = 0xFF000000,
    val backgroundAlpha: Float = 0f,
    val alignment: TextAlignment = TextAlignment.CENTER,
    val animation: TextAnimation = TextAnimation.FADE,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 3000L,
    val posX: Float = 0.5f,
    val posY: Float = 0.72f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val isCaption: Boolean = false,
    val keyframes: List<Keyframe> = emptyList()
) {
    val endTimeMs: Long get() = startTimeMs + durationMs
}

@Serializable
data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val title: String,
    val isVoiceOver: Boolean = false,
    val startTimeMs: Long = 0L,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val muted: Boolean = false,
    val waveformAmplitudes: List<Float> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(200L)
    val endTimeMs: Long get() = startTimeMs + effectiveDurationMs
}

@Serializable
data class ClipForgeProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled Project",
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_9_16,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val mainClips: List<VideoClip> = emptyList(),
    val overlayItems: List<OverlayItem> = emptyList(),
    val textItems: List<TextItem> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val masterVolume: Float = 1f,
    val exportResolution: ExportResolution = ExportResolution.FHD_1080,
    val exportFps: Int = 30,
    val exportQuality: ExportQuality = ExportQuality.HIGH
) {
    fun mainTrackDurationMs(): Long = mainClips.sumOf { it.effectiveDurationMs }

    fun totalDurationMs(): Long {
        val main = mainTrackDurationMs()
        val overlayMax = overlayItems.maxOfOrNull { it.endTimeMs } ?: 0L
        val textMax = textItems.maxOfOrNull { it.endTimeMs } ?: 0L
        val audioMax = audioClips.maxOfOrNull { it.endTimeMs } ?: 0L
        return max(main, max(overlayMax, max(textMax, audioMax)))
    }

    fun mainClipRanges(): List<Triple<VideoClip, Long, Long>> {
        var cursor = 0L
        return mainClips.map { clip ->
            val start = cursor
            val end = cursor + clip.effectiveDurationMs
            cursor = end
            Triple(clip, start, end)
        }
    }
}

data class InterpolatedTransform(
    val posX: Float,
    val posY: Float,
    val scale: Float,
    val rotationDeg: Float,
    val opacity: Float
)

fun interpolateKeyframes(
    keyframes: List<Keyframe>,
    localTimeMs: Long,
    defaultPosX: Float,
    defaultPosY: Float,
    defaultScale: Float,
    defaultRotation: Float,
    defaultOpacity: Float
): InterpolatedTransform {
    if (keyframes.isEmpty()) {
        return InterpolatedTransform(defaultPosX, defaultPosY, defaultScale, defaultRotation, defaultOpacity)
    }
    val sorted = keyframes.sortedBy { it.timeOffsetMs }
    if (localTimeMs <= sorted.first().timeOffsetMs) {
        val k = sorted.first()
        return InterpolatedTransform(k.posX, k.posY, k.scale, k.rotationDeg, k.opacity)
    }
    if (localTimeMs >= sorted.last().timeOffsetMs) {
        val k = sorted.last()
        return InterpolatedTransform(k.posX, k.posY, k.scale, k.rotationDeg, k.opacity)
    }
    for (i in 0 until sorted.lastIndex) {
        val a = sorted[i]
        val b = sorted[i + 1]
        if (localTimeMs in a.timeOffsetMs..b.timeOffsetMs) {
            val span = (b.timeOffsetMs - a.timeOffsetMs).coerceAtLeast(1L).toFloat()
            val rawT = ((localTimeMs - a.timeOffsetMs) / span).coerceIn(0f, 1f)
            // Smoothstep easing
            val t = rawT * rawT * (3f - 2f * rawT)
            return InterpolatedTransform(
                posX = a.posX + (b.posX - a.posX) * t,
                posY = a.posY + (b.posY - a.posY) * t,
                scale = a.scale + (b.scale - a.scale) * t,
                rotationDeg = a.rotationDeg + (b.rotationDeg - a.rotationDeg) * t,
                opacity = a.opacity + (b.opacity - a.opacity) * t
            )
        }
    }
    return InterpolatedTransform(defaultPosX, defaultPosY, defaultScale, defaultRotation, defaultOpacity)
}

fun formatTimecode(ms: Long, showTenths: Boolean = true): String {
    val safeMs = max(0L, ms)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (safeMs % 1000L) / 100L
    return if (showTenths) {
        "%02d:%02d.%d".format(minutes, seconds, tenths)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) "%.2f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
}

fun AudioClip.volumeAtTimelinePosition(timelineMs: Long): Float {
    if (muted) return 0f
    val localMs = timelineMs - startTimeMs
    val dur = effectiveDurationMs
    if (localMs < 0 || localMs > dur) return 0f
    val fadeInFactor = if (fadeInMs > 0L && localMs < fadeInMs) {
        (localMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
    } else 1f
    val remainingMs = dur - localMs
    val fadeOutFactor = if (fadeOutMs > 0L && remainingMs < fadeOutMs) {
        (remainingMs.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
    } else 1f
    return (volume * min(fadeInFactor, fadeOutFactor)).coerceIn(0f, 2f)
}
