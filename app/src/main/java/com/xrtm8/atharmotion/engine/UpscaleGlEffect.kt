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
            program = GlProgram(SHARED_VERTEX_SHADER, CLEANUP_FRAGMENT_SHADER)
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
            program = GlProgram(SHARED_VERTEX_SHADER, BICUBIC_FRAGMENT_SHADER)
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
            program = GlProgram(SHARED_VERTEX_SHADER, DETAIL_TONE_FRAGMENT_SHADER)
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

private const val SHARED_VERTEX_SHADER = """
    attribute vec4 aFramePosition;
    varying vec2 vTexSamplingCoord;
    void main() {
        gl_Position = aFramePosition;
        vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
    }
"""

private const val CLEANUP_FRAGMENT_SHADER = """
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    uniform sampler2D uTexSampler;
    uniform vec2 uTexelSize;
    uniform float uDeblock;
    uniform float uDenoise;
    uniform float uSplitX;
    varying vec2 vTexSamplingCoord;

    float luma(vec3 c) {
        return dot(c, vec3(0.2126, 0.7152, 0.0722));
    }

    void main() {
        vec4 centerSample = texture2D(uTexSampler, vTexSamplingCoord);
        if (uSplitX >= 0.0 && vTexSamplingCoord.x < uSplitX) {
            gl_FragColor = centerSample;
            return;
        }
        vec3 center = centerSample.rgb;
        if (uDeblock <= 0.001 && uDenoise <= 0.001) {
            gl_FragColor = centerSample;
            return;
        }

        vec2 dx = vec2(uTexelSize.x, 0.0);
        vec2 dy = vec2(0.0, uTexelSize.y);

        vec3 n = texture2D(uTexSampler, vTexSamplingCoord - dy).rgb;
        vec3 s = texture2D(uTexSampler, vTexSamplingCoord + dy).rgb;
        vec3 w = texture2D(uTexSampler, vTexSamplingCoord - dx).rgb;
        vec3 e = texture2D(uTexSampler, vTexSamplingCoord + dx).rgb;

        // 1) Compression deblocking targeting flat/gradient macroblock edges.
        vec3 base = center;
        if (uDeblock > 0.001) {
            vec3 nw = texture2D(uTexSampler, vTexSamplingCoord - dx - dy).rgb;
            vec3 ne = texture2D(uTexSampler, vTexSamplingCoord + dx - dy).rgb;
            vec3 sw = texture2D(uTexSampler, vTexSamplingCoord - dx + dy).rgb;
            vec3 se = texture2D(uTexSampler, vTexSamplingCoord + dx + dy).rgb;
            vec3 ringAvg = (n + s + w + e) * 0.15 + (nw + ne + sw + se) * 0.10;
            float diff = abs(luma(ringAvg) - luma(center));
            float flatMask = smoothstep(0.085, 0.008, diff);
            base = mix(center, ringAvg, uDeblock * 0.54 * flatMask);
        }

        // 2) Edge-aware bilateral denoise preserving hair, eyes & text edges.
        vec3 denoised = base;
        if (uDenoise > 0.001) {
            float cLuma = luma(base);
            float sigma = mix(0.14, 0.032, uDenoise);
            float wN = exp(-abs(luma(n) - cLuma) / sigma);
            float wS = exp(-abs(luma(s) - cLuma) / sigma);
            float wW = exp(-abs(luma(w) - cLuma) / sigma);
            float wE = exp(-abs(luma(e) - cLuma) / sigma);
            float wSum = 1.0 + wN + wS + wW + wE;
            vec3 smoothed = (base + n * wN + s * wS + w * wW + e * wE) / wSum;
            denoised = mix(base, smoothed, uDenoise * 0.76);
        }

        gl_FragColor = vec4(denoised, centerSample.a);
    }
"""

private const val BICUBIC_FRAGMENT_SHADER = """
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    uniform sampler2D uTexSampler;
    uniform vec2 uSrcSize;
    uniform vec2 uInvSrcSize;
    uniform float uBypass;
    uniform float uSplitX;
    varying vec2 vTexSamplingCoord;

    vec4 catmullRom(float f) {
        float f2 = f * f;
        float f3 = f2 * f;
        return vec4(
            -0.5 * f + f2 - 0.5 * f3,
             1.0 - 2.5 * f2 + 1.5 * f3,
             0.5 * f + 2.0 * f2 - 1.5 * f3,
            -0.5 * f2 + 0.5 * f3
        );
    }

    void main() {
        if (uBypass > 0.5 || (uSplitX >= 0.0 && vTexSamplingCoord.x < uSplitX)) {
            gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
            return;
        }

        vec2 texPos = vTexSamplingCoord * uSrcSize - 0.5;
        vec2 baseIdx = floor(texPos);
        vec2 f = texPos - baseIdx;

        vec4 wx = catmullRom(f.x);
        vec4 wy = catmullRom(f.y);

        vec2 minUv = 0.5 * uInvSrcSize;
        vec2 maxUv = 1.0 - minUv;

        vec3 accum = vec3(0.0);
        vec3 minCenter = vec3(1e6);
        vec3 maxCenter = vec3(-1e6);

        for (int j = 0; j < 4; j++) {
            float yCoord = clamp((baseIdx.y + float(j - 1) + 0.5) * uInvSrcSize.y, minUv.y, maxUv.y);
            vec3 s0 = texture2D(uTexSampler, vec2(clamp((baseIdx.x - 1.0 + 0.5) * uInvSrcSize.x, minUv.x, maxUv.x), yCoord)).rgb;
            vec3 s1 = texture2D(uTexSampler, vec2(clamp((baseIdx.x + 0.0 + 0.5) * uInvSrcSize.x, minUv.x, maxUv.x), yCoord)).rgb;
            vec3 s2 = texture2D(uTexSampler, vec2(clamp((baseIdx.x + 1.0 + 0.5) * uInvSrcSize.x, minUv.x, maxUv.x), yCoord)).rgb;
            vec3 s3 = texture2D(uTexSampler, vec2(clamp((baseIdx.x + 2.0 + 0.5) * uInvSrcSize.x, minUv.x, maxUv.x), yCoord)).rgb;
            if (j == 1 || j == 2) {
                minCenter = min(minCenter, min(s1, s2));
                maxCenter = max(maxCenter, max(s1, s2));
            }
            vec3 rowSum = s0 * wx.x + s1 * wx.y + s2 * wx.z + s3 * wx.w;
            float wyVal = (j == 0) ? wy.x : ((j == 1) ? wy.y : ((j == 2) ? wy.z : wy.w));
            accum += rowSum * wyVal;
        }

        // Anti-ringing clamp prevents dark/bright halos around high-contrast subtitles and edges.
        vec3 clamped = clamp(accum, minCenter, maxCenter);
        vec3 finalRgb = mix(accum, clamped, 0.72);
        float alpha = texture2D(uTexSampler, vTexSamplingCoord).a;
        gl_FragColor = vec4(max(finalRgb, 0.0), alpha);
    }
"""

private const val DETAIL_TONE_FRAGMENT_SHADER = """
    #ifdef GL_FRAGMENT_PRECISION_HIGH
    precision highp float;
    #else
    precision mediump float;
    #endif
    uniform sampler2D uTexSampler;
    uniform vec2 uTexelSize;
    uniform float uTime;
    uniform float uDetail;
    uniform float uClarity;
    uniform float uVibrance;
    uniform float uExposure;
    uniform float uWarmth;
    uniform float uContrast;
    uniform float uShadows;
    uniform float uFilmGrain;
    uniform float uOpticalGlow;
    uniform float uVignette;
    uniform float uGlitch;
    uniform float uFlutedGlass;
    uniform float uSplitTone;
    uniform float uShadowWarmth;
    uniform float uMidtoneTint;
    uniform float uHighlightWarmth;
    uniform float uGradientScrim;
    uniform float uCinemaMask;
    uniform float uMonochrome;
    uniform float uAntiBanding;
    uniform float uSimulateCompression;
    uniform float uSplitX;
    uniform float uHdrMode;
    varying vec2 vTexSamplingCoord;

    float luma(vec3 c) {
        return dot(c, vec3(0.2126, 0.7152, 0.0722));
    }

    float hash12(vec2 p) {
        vec3 p3 = fract(vec3(p.xyx) * 0.1031);
        p3 += dot(p3, p3.yzx + 33.33);
        return fract((p3.x + p3.y) * p3.z);
    }

    void main() {
        // 0) Optional Athar Fluted Glass & Glitch UV distortion before detail pass.
        vec2 sampleUv = vTexSamplingCoord;
        if (uFlutedGlass > 0.001) {
            float ribs = 22.0;
            float phase = fract(sampleUv.x * ribs) - 0.5;
            sampleUv.x = clamp(sampleUv.x + sin(phase * 6.28318) * uFlutedGlass * 0.014, 0.001, 0.999);
        }
        vec4 centerSample = texture2D(uTexSampler, sampleUv);
        if (uSplitX >= 0.0 && vTexSamplingCoord.x < uSplitX) {
            gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord);
            return;
        }
        vec3 center = centerSample.rgb;
        if (uGlitch > 0.001) {
            float shift = uGlitch * 0.012;
            float scanJitter = (hash12(vec2(floor(sampleUv.y * 120.0), 3.1)) - 0.5) * uGlitch * 0.008;
            float rShift = texture2D(uTexSampler, clamp(sampleUv + vec2(shift + scanJitter, 0.0), 0.0, 1.0)).r;
            float bShift = texture2D(uTexSampler, clamp(sampleUv - vec2(shift - scanJitter, 0.0), 0.0, 1.0)).b;
            center = vec3(rShift, center.g, bShift);
        }

        // 1) Contrast Adaptive Luma Sharpening (CAS) at target resolution on cleaned image.
        vec3 sharpened = center;
        if (uDetail > 0.001) {
            vec2 dx = vec2(uTexelSize.x, 0.0);
            vec2 dy = vec2(0.0, uTexelSize.y);
            float lC = luma(center);
            float lN = luma(texture2D(uTexSampler, clamp(sampleUv - dy, 0.0, 1.0)).rgb);
            float lS = luma(texture2D(uTexSampler, clamp(sampleUv + dy, 0.0, 1.0)).rgb);
            float lW = luma(texture2D(uTexSampler, clamp(sampleUv - dx, 0.0, 1.0)).rgb);
            float lE = luma(texture2D(uTexSampler, clamp(sampleUv + dx, 0.0, 1.0)).rgb);

            float minL = min(lC, min(min(lN, lS), min(lW, lE)));
            float maxL = max(lC, max(max(lN, lS), max(lW, lE)));
            float localContrast = max(maxL - minL, 0.0001);
            float avgNeighbors = 0.25 * (lN + lS + lW + lE);
            float highPass = lC - avgNeighbors;

            float adaptiveGain = uDetail * 1.25 * clamp(1.0 - localContrast * 1.15, 0.22, 1.0);
            float deltaL = clamp(highPass * adaptiveGain, -0.15, 0.15);
            sharpened = max(center + vec3(deltaL), 0.0);
            if (uHdrMode < 0.5) {
                sharpened = min(sharpened, 1.0);
            }
        }

        // 2) Exposure, lifted shadows curve (recovers crushed blacks), contrast & warmth.
        vec3 toned = sharpened;
        if (abs(uExposure) > 0.001) {
            toned = toned * exp2(uExposure * 0.55);
        }
        if (abs(uShadows) > 0.001) {
            float lShad = clamp(luma(toned), 0.0, 1.0);
            float shadowWeight = pow(1.0 - lShad, 2.2);
            if (uShadows > 0.0) {
                // Black-anchored lift: keeps pure blacks deep (#000000) while recovering shadow detail.
                float blackAnchor = smoothstep(0.015, 0.12, lShad);
                toned = toned + (1.0 - toned) * toned * (uShadows * 0.55 * shadowWeight * blackAnchor);
            } else {
                toned = toned * (1.0 + uShadows * 0.50 * shadowWeight);
            }
        }
        if (abs(uContrast) > 0.001) {
            vec3 pivot = (toned - 0.48) * (1.0 + uContrast * 0.52) + 0.48;
            toned = mix(toned, pivot, 0.90);
        }
        if (abs(uWarmth) > 0.001) {
            float lTone = clamp(luma(toned), 0.0, 1.0);
            float weight = 0.35 + 0.65 * lTone;
            toned += vec3(uWarmth * 0.055, 0.0, -uWarmth * 0.055) * weight;
        }
        toned = max(toned, 0.0);
        if (uHdrMode < 0.5) {
            toned = min(toned, 1.0);
        }

        // 3) Mid-tone micro-clarity curve protecting bright highlights.
        vec3 clarified = toned;
        if (uClarity > 0.001) {
            vec3 unit = clamp(toned, 0.0, 1.0);
            vec3 sCurve = unit * unit * (3.0 - 2.0 * unit);
            vec3 target = (uHdrMode > 0.5) ? (sCurve + max(toned - 1.0, 0.0)) : sCurve;
            clarified = mix(toned, target, uClarity * 0.36);
        }

        // 4) Skin-protective vibrance boost.
        vec3 finalRgb = clarified;
        if (uVibrance > 0.001) {
            float l = luma(clarified);
            float maxCh = max(clarified.r, max(clarified.g, clarified.b));
            float minCh = min(clarified.r, min(clarified.g, clarified.b));
            float sat = maxCh - minCh;
            float vibFactor = uVibrance * 0.58 * (1.0 - clamp(sat * 1.4, 0.0, 1.0));
            finalRgb = mix(vec3(l), clarified, 1.0 + vibFactor);
        }

        // 4.5) Optical highlight glow (halation) & organic film grain.
        float resScale = max(1.0, (1.0 / max(min(uTexelSize.x, uTexelSize.y), 0.0001)) / 1080.0);
        if (uOpticalGlow > 0.001) {
            vec2 gOff = uTexelSize * (2.5 * resScale);
            vec3 g1 = max(texture2D(uTexSampler, clamp(sampleUv + vec2(-gOff.x, -gOff.y), 0.0, 1.0)).rgb - 0.72, 0.0);
            vec3 g2 = max(texture2D(uTexSampler, clamp(sampleUv + vec2( gOff.x, -gOff.y), 0.0, 1.0)).rgb - 0.72, 0.0);
            vec3 g3 = max(texture2D(uTexSampler, clamp(sampleUv + vec2(-gOff.x,  gOff.y), 0.0, 1.0)).rgb - 0.72, 0.0);
            vec3 g4 = max(texture2D(uTexSampler, clamp(sampleUv + vec2( gOff.x,  gOff.y), 0.0, 1.0)).rgb - 0.72, 0.0);
            vec3 glow = ((g1 + g2 + g3 + g4) * 0.25) / 0.28;
            finalRgb += glow * uOpticalGlow * 0.32;
        }
        if (uFilmGrain > 0.001 && uHdrMode < 0.5) {
            vec2 pxG = vTexSamplingCoord / max(uTexelSize, vec2(0.0001));
            vec2 tShift = vec2(uTime * 17.3, uTime * 31.7);
            float gn = (hash12(pxG + tShift) + hash12(pxG + vec2(31.7, 19.3) - tShift) - 1.0);
            float midWeight = clamp(1.0 - abs(luma(finalRgb) - 0.5) * 1.6, 0.0, 1.0);
            finalRgb += vec3(gn * uFilmGrain * 0.042 * midWeight);
        }

        // 5) Athar Monochrome, Split Toning, Vignette, Gradient Scrim & Cinema Masks.
        if (uMonochrome > 0.5) {
            float mono = luma(finalRgb);
            finalRgb = vec3(mono);
        }
        if (abs(uSplitTone) > 0.001) {
            float lSplit = clamp(luma(finalRgb), 0.0, 1.0);
            vec3 coolShadows = vec3(-0.04, 0.01, 0.06);
            vec3 warmHighlights = vec3(0.06, 0.02, -0.05);
            float shadowAmt = (1.0 - lSplit) * (1.0 - lSplit);
            float highAmt = lSplit * lSplit;
            finalRgb += (coolShadows * shadowAmt + warmHighlights * highAmt) * uSplitTone;
        }
        if (abs(uShadowWarmth) > 0.001 || abs(uMidtoneTint) > 0.001 || abs(uHighlightWarmth) > 0.001) {
            float l3 = clamp(luma(finalRgb), 0.0, 1.0);
            float wShad = (1.0 - l3) * (1.0 - l3);
            float wHigh = l3 * l3;
            float wMid = max(0.0, 1.0 - abs(l3 - 0.5) * 2.0);
            vec3 shadShift = vec3(0.08, 0.02, -0.09) * uShadowWarmth * wShad;
            vec3 midShift = vec3(0.05, -0.06, 0.05) * uMidtoneTint * wMid;
            vec3 highShift = vec3(0.08, 0.03, -0.08) * uHighlightWarmth * wHigh;
            finalRgb = clamp(finalRgb + shadShift + midShift + highShift, 0.0, 1.0);
        }
        if (uVignette > 0.001) {
            vec2 vigUv = vTexSamplingCoord - 0.5;
            float dist = dot(vigUv, vigUv) * 2.2;
            float vig = smoothstep(0.25, 1.15, dist);
            finalRgb *= (1.0 - vig * uVignette * 0.72);
        }
        if (uGradientScrim > 0.001) {
            float bottomScrim = smoothstep(0.55, 0.0, vTexSamplingCoord.y);
            float topScrim = smoothstep(0.75, 1.0, vTexSamplingCoord.y) * 0.45;
            finalRgb *= (1.0 - (bottomScrim * 0.65 + topScrim) * uGradientScrim);
        }
        if (uCinemaMask > 0.5) {
            if (uCinemaMask < 1.5) {
                // Cinema 2.39:1 letterbox bars normalized to frame aspect ratio
                float frameAspect = uTexelSize.y / max(uTexelSize.x, 0.0001);
                float bar = clamp(0.5 - 0.5 * (frameAspect / 2.39), 0.05, 0.35);
                if (vTexSamplingCoord.y < bar || vTexSamplingCoord.y > (1.0 - bar)) {
                    finalRgb = vec3(0.0);
                }
            } else if (uCinemaMask < 2.5) {
                // Soft rounded frame mask
                vec2 d = abs(vTexSamplingCoord - 0.5) - vec2(0.42, 0.44);
                float boxDist = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
                float maskAlpha = 1.0 - smoothstep(0.03, 0.055, boxDist);
                finalRgb *= maskAlpha;
            } else {
                // Oval mask
                vec2 ov = (vTexSamplingCoord - 0.5) / vec2(0.46, 0.48);
                float ovalAlpha = 1.0 - smoothstep(0.85, 1.02, length(ov));
                finalRgb *= ovalAlpha;
            }
        }

        // 5.5) Sub-LSB triangular dithering to prevent 8-bit gradient banding on social re-encoders.
        if (uAntiBanding > 0.5 && uHdrMode < 0.5) {
            vec2 px = vTexSamplingCoord / max(uTexelSize, vec2(0.0001));
            float n1 = hash12(px);
            float n2 = hash12(px + vec2(17.3, 41.9));
            float triDither = (n1 + n2 - 1.0) * (0.75 / 255.0);
            finalRgb += vec3(triDither);
        }

        // 6) Preview-only social-platform compression simulator (4:2:0 chroma softness + dark quantization).
        if (uSimulateCompression > 0.5 && uHdrMode < 0.5) {
            vec2 cStep = uTexelSize * (2.0 * resScale);
            vec3 cRight = texture2D(uTexSampler, clamp(sampleUv + vec2(cStep.x, 0.0), 0.0, 1.0)).rgb;
            vec3 cDown = texture2D(uTexSampler, clamp(sampleUv + vec2(0.0, cStep.y), 0.0, 1.0)).rgb;
            vec3 chromaBlur = (finalRgb * 2.0 + cRight + cDown) * 0.25;
            float lOrig = luma(finalRgb);
            float lBlur = luma(chromaBlur);
            finalRgb = clamp(vec3(lOrig) + (chromaBlur - vec3(lBlur)), 0.0, 1.0);
            finalRgb = floor(finalRgb * 160.0 + 0.5) / 160.0;
        }

        finalRgb = max(finalRgb, 0.0);
        if (uHdrMode < 0.5) {
            finalRgb = min(finalRgb, 1.0);
        }
        gl_FragColor = vec4(finalRgb, centerSample.a);
    }
"""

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
        val layout = if (options.framing == FramingMode.COVER) {
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        } else {
            Presentation.LAYOUT_SCALE_TO_FIT
        }
        effects += Presentation.createForWidthAndHeight(plan.targetWidth, plan.targetHeight, layout)

        // Pass 3: Target-resolution CAS Detail + Tone + Vibrance + Anti-banding dither.
        effects += UpscaleGlEffect(paramsProvider = { exportParams }, isLivePreview = false)

        if (plan.kenBurnsMode != com.xrtm8.atharmotion.model.KenBurnsMode.NONE) {
            effects += buildKenBurnsTransformation(plan.kenBurnsMode, plan.effectiveDurationMs)
        }

        // Optional transparent .athar design overlay, atmosphere mask, and/or VideoTextLayer overlay.
        val overlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
        loadAtmosphereMaskBitmap(context, plan.atmosphereMask)?.let { maskBmp ->
            val settings = androidx.media3.effect.StaticOverlaySettings.Builder()
                .setAlphaScale(plan.atmosphereMaskOpacity.coerceIn(0.1f, 1.0f))
                .build()
            overlays += BitmapOverlay.createStaticBitmapOverlay(maskBmp, settings)
        }
        renderPatternBitmap(plan.targetWidth, plan.targetHeight, plan.proceduralPattern)?.let { patBmp ->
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

    private fun buildKenBurnsTransformation(
        mode: com.xrtm8.atharmotion.model.KenBurnsMode,
        durationMs: Long,
    ): androidx.media3.effect.MatrixTransformation {
        val durUs = durationMs.coerceAtLeast(1_000L) * 1_000.0f
        return object : androidx.media3.effect.MatrixTransformation {
            private val matrix = android.graphics.Matrix()
            override fun getMatrix(presentationTimeUs: Long): android.graphics.Matrix {
                val t = (presentationTimeUs.toFloat() / durUs).coerceIn(0f, 1f)
                matrix.reset()
                when (mode) {
                    com.xrtm8.atharmotion.model.KenBurnsMode.ZOOM_IN -> {
                        val s = 1.0f + 0.14f * t
                        matrix.setScale(s, s)
                    }
                    com.xrtm8.atharmotion.model.KenBurnsMode.ZOOM_OUT -> {
                        val s = 1.14f - 0.14f * t
                        matrix.setScale(s, s)
                    }
                    com.xrtm8.atharmotion.model.KenBurnsMode.PAN_LEFT -> {
                        matrix.setScale(1.10f, 1.10f)
                        matrix.postTranslate(0.045f - 0.09f * t, 0f)
                    }
                    com.xrtm8.atharmotion.model.KenBurnsMode.NONE -> Unit
                }
                return matrix
            }
        }
    }

    private val maskCache = android.util.LruCache<String, android.graphics.Bitmap>(4)

    private fun loadAtmosphereMaskBitmap(
        context: Context,
        mask: com.xrtm8.atharmotion.model.AtmosphereMask,
    ): android.graphics.Bitmap? {
        val name = mask.assetName ?: return null
        maskCache.get(name)?.takeIf { !it.isRecycled }?.let { return it }
        return runCatching {
            context.assets.open("masks/$name").use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream)?.also { bmp ->
                    maskCache.put(name, bmp)
                }
            }
        }.getOrNull()
    }

    private fun renderPatternBitmap(
        targetWidth: Int,
        targetHeight: Int,
        pattern: com.xrtm8.atharmotion.model.ProceduralPattern,
    ): android.graphics.Bitmap? {
        if (pattern == com.xrtm8.atharmotion.model.ProceduralPattern.NONE) return null
        val w = targetWidth.coerceAtLeast(360).coerceAtMost(1080)
        val h = ((w.toFloat() / targetWidth.coerceAtLeast(1)) * targetHeight.coerceAtLeast(1))
            .roundToInt()
            .coerceIn(360, 1920)
        val key = "${pattern.name}_${w}x$h"
        maskCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }

        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = (minOf(w, h) * 0.0025f).coerceAtLeast(1.5f)
        }
        when (pattern) {
            com.xrtm8.atharmotion.model.ProceduralPattern.GRID -> {
                val step = (minOf(w, h) / 8f).coerceAtLeast(36f)
                var x = step
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h.toFloat(), paint)
                    x += step
                }
                var y = step
                while (y < h) {
                    canvas.drawLine(0f, y, w.toFloat(), y, paint)
                    y += step
                }
            }
            com.xrtm8.atharmotion.model.ProceduralPattern.DOTS -> {
                paint.style = android.graphics.Paint.Style.FILL
                val step = (minOf(w, h) / 14f).coerceAtLeast(24f)
                val radius = (minOf(w, h) * 0.0032f).coerceAtLeast(2f)
                var y = step * 0.5f
                while (y < h) {
                    var x = step * 0.5f
                    while (x < w) {
                        canvas.drawCircle(x, y, radius, paint)
                        x += step
                    }
                    y += step
                }
            }
            com.xrtm8.atharmotion.model.ProceduralPattern.FRAME_BORDER -> {
                val inset1 = minOf(w, h) * 0.042f
                val inset2 = minOf(w, h) * 0.058f
                canvas.drawRect(inset1, inset1, w - inset1, h - inset1, paint)
                paint.strokeWidth = paint.strokeWidth * 0.65f
                canvas.drawRect(inset2, inset2, w - inset2, h - inset2, paint)
            }
            com.xrtm8.atharmotion.model.ProceduralPattern.ISLAMIC_STAR -> {
                val cell = (minOf(w, h) / 4f).coerceAtLeast(96f)
                val rOuter = cell * 0.36f
                val rInner = cell * 0.16f
                var cy = cell * 0.5f
                while (cy < h + cell * 0.5f) {
                    var cx = cell * 0.5f
                    while (cx < w + cell * 0.5f) {
                        val path = android.graphics.Path()
                        for (i in 0 until 16) {
                            val angle = i * (Math.PI / 8.0)
                            val r = if (i % 2 == 0) rOuter else rInner
                            val px = cx + (r * kotlin.math.cos(angle)).toFloat()
                            val py = cy + (r * kotlin.math.sin(angle)).toFloat()
                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        canvas.drawPath(path, paint)
                        cx += cell
                    }
                    cy += cell
                }
            }
            com.xrtm8.atharmotion.model.ProceduralPattern.NONE -> Unit
        }
        maskCache.put(key, bmp)
        return bmp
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
            effects += buildKenBurnsTransformation(kenBurnsMode, durationMs)
        }
        val previewOverlays = mutableListOf<androidx.media3.effect.TextureOverlay>()
        loadAtmosphereMaskBitmap(context, atmosphereMask)?.let { maskBmp ->
            val settings = androidx.media3.effect.StaticOverlaySettings.Builder()
                .setAlphaScale(atmosphereMaskOpacity.coerceIn(0.1f, 1.0f))
                .build()
            previewOverlays += BitmapOverlay.createStaticBitmapOverlay(maskBmp, settings)
        }
        renderPatternBitmap(previewMaxW, previewMaxH, proceduralPattern)?.let { patBmp ->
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
