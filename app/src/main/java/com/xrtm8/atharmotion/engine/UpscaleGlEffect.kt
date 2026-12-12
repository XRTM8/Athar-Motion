package com.xrtm8.atharmotion.engine

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import com.xrtm8.atharmotion.engine.gl.OverlayBitmapGenerator
import com.xrtm8.atharmotion.engine.gl.UpscaleShaders
import com.xrtm8.atharmotion.model.CinemaMaskMode
import com.xrtm8.atharmotion.model.ExportOptions
import com.xrtm8.atharmotion.model.ExportPlan
import com.xrtm8.atharmotion.model.FramingMode
import com.xrtm8.atharmotion.model.NormalizedCropRect
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.roundToInt

data class LiveShaderParams(
    val deblock: Float = 0.12f,
    val denoise: Float = 0.18f,
    val detail: Float = 0.68f,
    val clarity: Float = 0.34f,
    val vibrance: Float = 0.16f,
    val exposure: Float = 0f,
    val warmth: Float = 0f,
    val contrast: Float = 0.10f,
    val shadows: Float = 0f,
    val filmGrain: Float = 0f,
    val opticalGlow: Float = 0f,
    val vignette: Float = 0f,
    val glitch: Float = 0f,
    val flutedGlass: Float = 0f,
    val splitTone: Float = 0f,
    val shadowWarmth: Float = 0f,
    val midtoneTint: Float = 0f,
    val highlightWarmth: Float = 0f,
    val gradientScrim: Float = 0f,
    val cinemaMaskMode: Int = 0,
    val monochrome: Boolean = false,
    val antiBanding: Boolean = true,
    val simulateCompression: Boolean = false,
    /**
     * -1f = apply enhancement across the entire frame (export or full enhanced preview).
     * 0f..1f = live split-screen divider X (left of divider = original, right = enhanced).
     */
    val splitX: Float = -1f,
    val showOriginalOnly: Boolean = false,
    val fastPreview: Boolean = false,
)

@UnstableApi
class CleanupGlEffect(
    private val paramsProvider: () -> LiveShaderParams,
    private val isLivePreview: Boolean,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return CleanupShaderProgram(useHdr, paramsProvider)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        if (isLivePreview) return false
        val params = paramsProvider()
        return params.showOriginalOnly || (params.deblock <= 0.001f && params.denoise <= 0.001f)
    }
}

@UnstableApi
class BicubicScaleGlEffect(
    private val maxTargetWidth: Int,
    private val maxTargetHeight: Int,
    private val paramsProvider: () -> LiveShaderParams,
    private val isLivePreview: Boolean,
    private val coverTarget: Boolean = false,
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return BicubicScaleShaderProgram(useHdr, maxTargetWidth, maxTargetHeight, coverTarget, paramsProvider)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        if (isLivePreview) return false
        val (outW, outH) = computeFittedSize(inputWidth, inputHeight, maxTargetWidth, maxTargetHeight, coverTarget)
        return abs(outW - inputWidth) <= 1 && abs(outH - inputHeight) <= 1 ||
            outW < (inputWidth * 0.75f) || outH < (inputHeight * 0.75f)
    }

    companion object {
        fun computeFittedSize(
            inputWidth: Int,
            inputHeight: Int,
            boxWidth: Int,
            boxHeight: Int,
            coverTarget: Boolean = false,
        ): Pair<Int, Int> {
            if (inputWidth <= 0 || inputHeight <= 0 || boxWidth <= 0 || boxHeight <= 0) {
                return inputWidth.coerceAtLeast(2) to inputHeight.coerceAtLeast(2)
            }
            val srcAspect = inputWidth.toDouble() / inputHeight.toDouble()
            val boxAspect = boxWidth.toDouble() / boxHeight.toDouble()
            val fitByWidth = if (coverTarget) srcAspect <= boxAspect else srcAspect >= boxAspect
            return if (fitByWidth) {
                val w = (boxWidth and -2).coerceAtLeast(2)
                val h = ((w / srcAspect).roundToInt() and -2).coerceAtLeast(2)
                w to h
            } else {
                val h = (boxHeight and -2).coerceAtLeast(2)
                val w = ((h * srcAspect).roundToInt() and -2).coerceAtLeast(2)
                w to h
            }
        }
    }
}

@UnstableApi
class UpscaleGlEffect(
    private val paramsProvider: () -> LiveShaderParams,
    private val isLivePreview: Boolean,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return DetailAndToneShaderProgram(useHdr, paramsProvider)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        if (isLivePreview) return false
        val params = paramsProvider()
        return params.showOriginalOnly || (
            params.detail <= 0.001f &&
                params.clarity <= 0.001f &&
                params.vibrance <= 0.001f &&
                params.filmGrain <= 0.001f &&
                params.opticalGlow <= 0.001f &&
                params.vignette <= 0.001f &&
                params.glitch <= 0.001f &&
                params.flutedGlass <= 0.001f &&
                abs(params.splitTone) <= 0.001f &&
                abs(params.shadowWarmth) <= 0.001f &&
                abs(params.midtoneTint) <= 0.001f &&
                abs(params.highlightWarmth) <= 0.001f &&
                params.gradientScrim <= 0.001f &&
                params.cinemaMaskMode == 0 &&
                !params.monochrome &&
                !params.antiBanding &&
                !params.simulateCompression &&
                abs(params.exposure) <= 0.001f &&
                abs(params.warmth) <= 0.001f &&
                abs(params.contrast) <= 0.001f &&
                abs(params.shadows) <= 0.001f
            )
    }
}

@UnstableApi
private class CleanupShaderProgram(
    useHdr: Boolean,
    private val paramsProvider: () -> LiveShaderParams,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram
    private var texelWidth = 1f / 1080f
    private var texelHeight = 1f / 1920f
    private val texelUniform = FloatArray(2)

    init {
        var program: GlProgram? = null
        try {
            program = GlProgram(UpscaleShaders.SHARED_VERTEX_SHADER, UpscaleShaders.CLEANUP_FRAGMENT_SHADER)
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
            glProgram = program
        } catch (error: Exception) {
            runCatching { program?.delete() }
            throw VideoFrameProcessingException(error)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelWidth = 1f / inputWidth.coerceAtLeast(1).toFloat()
        texelHeight = 1f / inputHeight.coerceAtLeast(1).toFloat()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val params = paramsProvider()
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            texelUniform[0] = texelWidth
            texelUniform[1] = texelHeight
            glProgram.setFloatsUniform("uTexelSize", texelUniform)
            glProgram.setFloatUniform("uDeblock", if (params.showOriginalOnly) 0f else params.deblock)
            glProgram.setFloatUniform("uDenoise", if (params.showOriginalOnly) 0f else params.denoise)
            glProgram.setFloatUniform("uSplitX", if (params.showOriginalOnly) 2f else params.splitX)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }

    override fun release() {
        super.release()
        glProgram.delete()
    }
}

@UnstableApi
private class BicubicScaleShaderProgram(
    useHdr: Boolean,
    private val maxTargetWidth: Int,
    private val maxTargetHeight: Int,
    private val coverTarget: Boolean,
    private val paramsProvider: () -> LiveShaderParams,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram
    private var srcWidth = 1080f
    private var srcHeight = 1920f
    private var bypassScaling = false
    private val srcSizeUniform = FloatArray(2)
    private val invSrcSizeUniform = FloatArray(2)

    init {
        var program: GlProgram? = null
        try {
            program = GlProgram(UpscaleShaders.SHARED_VERTEX_SHADER, UpscaleShaders.BICUBIC_FRAGMENT_SHADER)
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
            glProgram = program
        } catch (error: Exception) {
            runCatching { program?.delete() }
            throw VideoFrameProcessingException(error)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        srcWidth = inputWidth.coerceAtLeast(1).toFloat()
        srcHeight = inputHeight.coerceAtLeast(1).toFloat()
        val (outW, outH) = BicubicScaleGlEffect.computeFittedSize(
            inputWidth = inputWidth,
            inputHeight = inputHeight,
            boxWidth = maxTargetWidth,
            boxHeight = maxTargetHeight,
            coverTarget = coverTarget,
        )
        // Use 16-tap Catmull-Rom for upscaling or mild scaling; bypass for heavy >1.33x downscale.
        val shouldBicubic = outW >= (inputWidth * 0.75f) && outH >= (inputHeight * 0.75f) &&
            (abs(outW - inputWidth) > 1 || abs(outH - inputHeight) > 1)
        bypassScaling = !shouldBicubic
        return if (shouldBicubic) Size(outW, outH) else Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val params = paramsProvider()
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            srcSizeUniform[0] = srcWidth
            srcSizeUniform[1] = srcHeight
            invSrcSizeUniform[0] = 1f / srcWidth
            invSrcSizeUniform[1] = 1f / srcHeight
            glProgram.setFloatsUniform("uSrcSize", srcSizeUniform)
            glProgram.setFloatsUniform("uInvSrcSize", invSrcSizeUniform)
            glProgram.setFloatUniform("uBypass", if (bypassScaling || params.showOriginalOnly || params.fastPreview) 1f else 0f)
            glProgram.setFloatUniform("uSplitX", if (params.showOriginalOnly) 2f else params.splitX)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }

    override fun release() {
        super.release()
        glProgram.delete()
    }
}

@UnstableApi
private class DetailAndToneShaderProgram(
    private val useHdr: Boolean,
    private val paramsProvider: () -> LiveShaderParams,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram
    private var texelWidth = 1f / 1080f
    private var texelHeight = 1f / 1920f
    private val texelUniform = FloatArray(2)

    init {
        var program: GlProgram? = null
        try {
            program = GlProgram(UpscaleShaders.SHARED_VERTEX_SHADER, UpscaleShaders.DETAIL_TONE_FRAGMENT_SHADER)
            program.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
            glProgram = program
        } catch (error: Exception) {
            runCatching { program?.delete() }
            throw VideoFrameProcessingException(error)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelWidth = 1f / inputWidth.coerceAtLeast(1).toFloat()
        texelHeight = 1f / inputHeight.coerceAtLeast(1).toFloat()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val params = paramsProvider()
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            texelUniform[0] = texelWidth
            texelUniform[1] = texelHeight
            glProgram.setFloatsUniform("uTexelSize", texelUniform)
            glProgram.setFloatUniform("uTime", ((presentationTimeUs % 60_000_000L) / 1_000_000.0f))
            glProgram.setFloatUniform("uDetail", if (params.showOriginalOnly) 0f else params.detail)
            glProgram.setFloatUniform("uClarity", if (params.showOriginalOnly) 0f else params.clarity)
            glProgram.setFloatUniform("uVibrance", if (params.showOriginalOnly) 0f else params.vibrance)
            glProgram.setFloatUniform("uExposure", if (params.showOriginalOnly) 0f else params.exposure)
            glProgram.setFloatUniform("uWarmth", if (params.showOriginalOnly) 0f else params.warmth)
            glProgram.setFloatUniform("uContrast", if (params.showOriginalOnly) 0f else params.contrast)
            glProgram.setFloatUniform("uShadows", if (params.showOriginalOnly) 0f else params.shadows)
            glProgram.setFloatUniform("uFilmGrain", if (params.showOriginalOnly) 0f else params.filmGrain)
            glProgram.setFloatUniform("uOpticalGlow", if (params.showOriginalOnly) 0f else params.opticalGlow)
            glProgram.setFloatUniform("uVignette", if (params.showOriginalOnly) 0f else params.vignette)
            glProgram.setFloatUniform("uGlitch", if (params.showOriginalOnly) 0f else params.glitch)
            glProgram.setFloatUniform("uFlutedGlass", if (params.showOriginalOnly) 0f else params.flutedGlass)
            glProgram.setFloatUniform("uSplitTone", if (params.showOriginalOnly) 0f else params.splitTone)
            glProgram.setFloatUniform("uShadowWarmth", if (params.showOriginalOnly) 0f else params.shadowWarmth)
            glProgram.setFloatUniform("uMidtoneTint", if (params.showOriginalOnly) 0f else params.midtoneTint)
            glProgram.setFloatUniform("uHighlightWarmth", if (params.showOriginalOnly) 0f else params.highlightWarmth)
            glProgram.setFloatUniform("uGradientScrim", if (params.showOriginalOnly) 0f else params.gradientScrim)
            glProgram.setFloatUniform("uCinemaMask", if (params.showOriginalOnly) 0f else params.cinemaMaskMode.toFloat())
            glProgram.setFloatUniform("uMonochrome", if (!params.showOriginalOnly && params.monochrome) 1f else 0f)
            glProgram.setFloatUniform("uAntiBanding", if (!params.showOriginalOnly && params.antiBanding) 1f else 0f)
            glProgram.setFloatUniform("uSimulateCompression", if (!params.showOriginalOnly && params.simulateCompression) 1f else 0f)
            glProgram.setFloatUniform("uSplitX", if (params.showOriginalOnly) 2f else params.splitX)
            glProgram.setFloatUniform("uHdrMode", if (useHdr) 1f else 0f)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (error: Exception) {
            throw VideoFrameProcessingException(error)
        }
    }

    override fun release() {
        super.release()
        glProgram.delete()
    }
}


@UnstableApi
object VideoEffectsFactory {

    fun buildExportEffects(context: Context, plan: ExportPlan, options: ExportOptions): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (plan.rotationDegrees != 0 || plan.flipHorizontal) {
            effects += ScaleAndRotateTransformation.Builder()
                .apply {
                    if (plan.rotationDegrees != 0) setRotationDegrees(plan.rotationDegrees.toFloat())
                    if (plan.flipHorizontal) setScale(-1f, 1f)
                }
                .build()
        }
        plan.targetFps?.let { fps ->
            effects += FrameDropEffect.createDefaultFrameDropEffect(fps.toFloat())
        }
        plan.cropRect?.let { rect ->
            effects += Crop(rect.left, rect.right, rect.bottom, rect.top)
        }

        val exportParams = LiveShaderParams(
            deblock = options.deblockStrength,
            denoise = options.denoiseStrength,
            detail = options.detailStrength,
            clarity = options.clarityStrength,
            vibrance = options.vibranceStrength,
            exposure = options.exposureStrength,
            warmth = options.warmthStrength,
            contrast = options.contrastStrength,
            shadows = options.shadowsStrength,
            filmGrain = options.filmGrainStrength,
            opticalGlow = options.opticalGlowStrength,
            vignette = options.vignetteStrength,
            glitch = options.glitchStrength,
            flutedGlass = options.flutedGlassStrength,
            splitTone = options.splitToneWarmth,
            shadowWarmth = options.shadowWarmth,
            midtoneTint = options.midtoneTint,
            highlightWarmth = options.highlightWarmth,
            gradientScrim = options.gradientScrimStrength,
            cinemaMaskMode = options.cinemaMaskMode.ordinal,
            monochrome = options.preset == com.xrtm8.atharmotion.model.EnhancementPreset.BW_NOIR,
            antiBanding = options.antiBanding,
            splitX = -1f,
            showOriginalOnly = false,
        )

        // Pass 1: Deblock + edge-aware denoise at source resolution before any scaling.
        if (options.deblockStrength > 0.001f || options.denoiseStrength > 0.001f) {
            effects += CleanupGlEffect(paramsProvider = { exportParams }, isLivePreview = false)
        }

        // Pass 2: Scale to target resolution BEFORE CAS so sharpening works on the final pixel grid
        // (even when downscaling 4K -> 1080p).
        effects += BicubicScaleGlEffect(
            maxTargetWidth = plan.targetWidth,
            maxTargetHeight = plan.targetHeight,
            paramsProvider = { exportParams },
            isLivePreview = false,
            coverTarget = options.framing == FramingMode.COVER,
        )
        // Pass 3: CAS Detail + Tone + Vibrance + Anti-banding dither BEFORE Presentation
        // so letterbox bars added by CONTAIN framing stay pure black (#000000) and match preview.
        effects += UpscaleGlEffect(paramsProvider = { exportParams }, isLivePreview = false)

        val layout = if (options.framing == FramingMode.COVER) {
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        } else {
            Presentation.LAYOUT_SCALE_TO_FIT
        }
        effects += Presentation.createForWidthAndHeight(plan.targetWidth, plan.targetHeight, layout)

        if (plan.kenBurnsMode != com.xrtm8.atharmotion.model.KenBurnsMode.NONE) {
            effects += OverlayBitmapGenerator.buildKenBurnsTransformation(plan.kenBurnsMode, plan.effectiveDurationMs)
        }

        // Optional transparent .athar design overlay, atmosphere mask, and/or VideoTextLayer overlay.
        val overlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
        OverlayBitmapGenerator.loadAtmosphereMaskBitmap(context, plan.atmosphereMask)?.let { maskBmp ->
            val settings = androidx.media3.effect.StaticOverlaySettings.Builder()
                .setAlphaScale(plan.atmosphereMaskOpacity.coerceIn(0.1f, 1.0f))
                .build()
            overlays += BitmapOverlay.createStaticBitmapOverlay(maskBmp, settings)
        }
        OverlayBitmapGenerator.renderPatternBitmap(plan.targetWidth, plan.targetHeight, plan.proceduralPattern)?.let { patBmp ->
            val settings = androidx.media3.effect.StaticOverlaySettings.Builder()
                .setAlphaScale(plan.proceduralPatternAlpha.coerceIn(0.05f, 1.0f))
                .build()
            overlays += BitmapOverlay.createStaticBitmapOverlay(patBmp, settings)
        }
        AtharProjectBridge.loadOverlayBitmap(plan.atharOverlayPath)?.let { overlayBmp ->
            overlays += BitmapOverlay.createStaticBitmapOverlay(overlayBmp)
        }
        if (plan.textLayers.isNotEmpty()) {
            overlays += TextOverlayRenderer.createTimedOverlay(
                context = context,
                layers = plan.textLayers,
                width = plan.targetWidth,
                height = plan.targetHeight,
            )
        }
        if (overlays.isNotEmpty()) {
            effects += OverlayEffect(overlays)
        }
        return effects
    }


    fun buildPreviewEffects(
        context: Context,
        paramsRef: AtomicReference<LiveShaderParams>,
        cropRect: NormalizedCropRect?,
        rotationDegrees: Int,
        flipHorizontal: Boolean = false,
        targetWidth: Int,
        targetHeight: Int,
        previewTargetFps: Int?,
        atharOverlayPath: String? = null,
        kenBurnsMode: com.xrtm8.atharmotion.model.KenBurnsMode = com.xrtm8.atharmotion.model.KenBurnsMode.NONE,
        durationMs: Long = 5_000L,
        atmosphereMask: com.xrtm8.atharmotion.model.AtmosphereMask = com.xrtm8.atharmotion.model.AtmosphereMask.NONE,
        atmosphereMaskOpacity: Float = 0.70f,
        proceduralPattern: com.xrtm8.atharmotion.model.ProceduralPattern = com.xrtm8.atharmotion.model.ProceduralPattern.NONE,
        proceduralPatternAlpha: Float = 0.25f,
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (rotationDegrees != 0 || flipHorizontal) {
            effects += ScaleAndRotateTransformation.Builder()
                .apply {
                    if (rotationDegrees != 0) setRotationDegrees(rotationDegrees.toFloat())
                    if (flipHorizontal) setScale(-1f, 1f)
                }
                .build()
        }
        previewTargetFps?.let { fps ->
            effects += FrameDropEffect.createDefaultFrameDropEffect(fps.toFloat())
        }
        cropRect?.let { rect ->
            effects += Crop(rect.left, rect.right, rect.bottom, rect.top)
        }
        // Cap live preview upscaling canvas at 1080p short-edge to keep 60fps smooth while matching export math.
        val (previewMaxW, previewMaxH) = capPreviewBounds(targetWidth, targetHeight)
        effects += CleanupGlEffect(paramsProvider = { paramsRef.get() }, isLivePreview = true)
        effects += BicubicScaleGlEffect(
            maxTargetWidth = previewMaxW,
            maxTargetHeight = previewMaxH,
            paramsProvider = { paramsRef.get() },
            isLivePreview = true,
        )
        effects += UpscaleGlEffect(paramsProvider = { paramsRef.get() }, isLivePreview = true)
        if (kenBurnsMode != com.xrtm8.atharmotion.model.KenBurnsMode.NONE) {
            effects += OverlayBitmapGenerator.buildKenBurnsTransformation(kenBurnsMode, durationMs)
        }
        val previewOverlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
        OverlayBitmapGenerator.loadAtmosphereMaskBitmap(context, atmosphereMask)?.let { maskBmp ->
            val settings = androidx.media3.effect.StaticOverlaySettings.Builder()
                .setAlphaScale(atmosphereMaskOpacity.coerceIn(0.1f, 1.0f))
                .build()
            previewOverlays += BitmapOverlay.createStaticBitmapOverlay(maskBmp, settings)
        }
        OverlayBitmapGenerator.renderPatternBitmap(previewMaxW, previewMaxH, proceduralPattern)?.let { patBmp ->
            val settings = androidx.media3.effect.StaticOverlaySettings.Builder()
                .setAlphaScale(proceduralPatternAlpha.coerceIn(0.05f, 1.0f))
                .build()
            previewOverlays += BitmapOverlay.createStaticBitmapOverlay(patBmp, settings)
        }
        AtharProjectBridge.loadOverlayBitmap(atharOverlayPath)?.let { overlayBmp ->
            previewOverlays += BitmapOverlay.createStaticBitmapOverlay(overlayBmp)
        }
        if (previewOverlays.isNotEmpty()) {
            effects += OverlayEffect(previewOverlays)
        }
        return effects
    }

    private fun capPreviewBounds(targetW: Int, targetH: Int): Pair<Int, Int> {
        val shortEdge = minOf(targetW, targetH)
        if (shortEdge <= 1080 || targetW <= 0 || targetH <= 0) {
            return targetW.coerceAtLeast(2) to targetH.coerceAtLeast(2)
        }
        val scale = 1080.0 / shortEdge.toDouble()
        val w = ((targetW * scale).roundToInt() and -2).coerceAtLeast(2)
        val h = ((targetH * scale).roundToInt() and -2).coerceAtLeast(2)
        return w to h
    }
}
