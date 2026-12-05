package com.xrtm8.upscale.engine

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
import com.xrtm8.upscale.model.ExportOptions
import com.xrtm8.upscale.model.ExportPlan
import com.xrtm8.upscale.model.FramingMode
import com.xrtm8.upscale.model.NormalizedCropRect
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
    val antiBanding: Boolean = true,
    val simulateCompression: Boolean = false,
    /**
     * -1f = apply enhancement across the entire frame (export or full enhanced preview).
     * 0f..1f = live split-screen divider X (left of divider = original, right = enhanced).
     */
    val splitX: Float = -1f,
    val showOriginalOnly: Boolean = false,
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
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return BicubicScaleShaderProgram(useHdr, maxTargetWidth, maxTargetHeight, paramsProvider)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        if (isLivePreview) return false
        val (outW, outH) = computeFittedSize(inputWidth, inputHeight, maxTargetWidth, maxTargetHeight)
        return abs(outW - inputWidth) <= 1 && abs(outH - inputHeight) <= 1 ||
            outW < (inputWidth * 0.75f) || outH < (inputHeight * 0.75f)
    }

    companion object {
        fun computeFittedSize(
            inputWidth: Int,
            inputHeight: Int,
            boxWidth: Int,
            boxHeight: Int,
        ): Pair<Int, Int> {
            if (inputWidth <= 0 || inputHeight <= 0 || boxWidth <= 0 || boxHeight <= 0) {
                return inputWidth.coerceAtLeast(2) to inputHeight.coerceAtLeast(2)
            }
            val srcAspect = inputWidth.toDouble() / inputHeight.toDouble()
            val boxAspect = boxWidth.toDouble() / boxHeight.toDouble()
            return if (srcAspect >= boxAspect) {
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
                !params.antiBanding &&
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

    init {
        try {
            glProgram = GlProgram(SHARED_VERTEX_SHADER, CLEANUP_FRAGMENT_SHADER)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        } catch (error: Exception) {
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
            glProgram.setFloatsUniform("uTexelSize", floatArrayOf(texelWidth, texelHeight))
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
    private val paramsProvider: () -> LiveShaderParams,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram
    private var srcWidth = 1080f
    private var srcHeight = 1920f
    private var bypassScaling = false

    init {
        try {
            glProgram = GlProgram(SHARED_VERTEX_SHADER, BICUBIC_FRAGMENT_SHADER)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        } catch (error: Exception) {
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
            glProgram.setFloatsUniform("uSrcSize", floatArrayOf(srcWidth, srcHeight))
            glProgram.setFloatsUniform("uInvSrcSize", floatArrayOf(1f / srcWidth, 1f / srcHeight))
            glProgram.setFloatUniform("uBypass", if (bypassScaling || params.showOriginalOnly) 1f else 0f)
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

    init {
        try {
            glProgram = GlProgram(SHARED_VERTEX_SHADER, DETAIL_TONE_FRAGMENT_SHADER)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        } catch (error: Exception) {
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
            glProgram.setFloatsUniform("uTexelSize", floatArrayOf(texelWidth, texelHeight))
            glProgram.setFloatUniform("uDetail", if (params.showOriginalOnly) 0f else params.detail)
            glProgram.setFloatUniform("uClarity", if (params.showOriginalOnly) 0f else params.clarity)
            glProgram.setFloatUniform("uVibrance", if (params.showOriginalOnly) 0f else params.vibrance)
            glProgram.setFloatUniform("uExposure", if (params.showOriginalOnly) 0f else params.exposure)
            glProgram.setFloatUniform("uWarmth", if (params.showOriginalOnly) 0f else params.warmth)
            glProgram.setFloatUniform("uContrast", if (params.showOriginalOnly) 0f else params.contrast)
            glProgram.setFloatUniform("uShadows", if (params.showOriginalOnly) 0f else params.shadows)
            glProgram.setFloatUniform("uFilmGrain", if (params.showOriginalOnly) 0f else params.filmGrain)
            glProgram.setFloatUniform("uOpticalGlow", if (params.showOriginalOnly) 0f else params.opticalGlow)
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
            float yCoord = (baseIdx.y + float(j - 1) + 0.5) * uInvSrcSize.y;
            float wyVal = (j == 0) ? wy.x : ((j == 1) ? wy.y : ((j == 2) ? wy.z : wy.w));
            vec3 rowSum = vec3(0.0);
            for (int i = 0; i < 4; i++) {
                float xCoord = (baseIdx.x + float(i - 1) + 0.5) * uInvSrcSize.x;
                vec2 uv = clamp(vec2(xCoord, yCoord), minUv, maxUv);
                vec3 s = texture2D(uTexSampler, uv).rgb;
                if ((i == 1 || i == 2) && (j == 1 || j == 2)) {
                    minCenter = min(minCenter, s);
                    maxCenter = max(maxCenter, s);
                }
                float wxVal = (i == 0) ? wx.x : ((i == 1) ? wx.y : ((i == 2) ? wx.z : wx.w));
                rowSum += s * wxVal;
            }
            accum += rowSum * wyVal;
        }

        // Anti-ringing clamp prevents dark/bright halos around high-contrast subtitles and edges.
        vec3 clamped = clamp(accum, minCenter, maxCenter);
        vec3 finalRgb = mix(accum, clamped, 0.72);
        gl_FragColor = vec4(max(finalRgb, 0.0), 1.0);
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
    uniform float uDetail;
    uniform float uClarity;
    uniform float uVibrance;
    uniform float uExposure;
    uniform float uWarmth;
    uniform float uContrast;
    uniform float uShadows;
    uniform float uFilmGrain;
    uniform float uOpticalGlow;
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
        vec4 centerSample = texture2D(uTexSampler, vTexSamplingCoord);
        if (uSplitX >= 0.0 && vTexSamplingCoord.x < uSplitX) {
            gl_FragColor = centerSample;
            return;
        }
        vec3 center = centerSample.rgb;

        // 1) Contrast Adaptive Luma Sharpening (CAS) at target resolution on cleaned image.
        vec3 sharpened = center;
        if (uDetail > 0.001) {
            vec2 dx = vec2(uTexelSize.x, 0.0);
            vec2 dy = vec2(0.0, uTexelSize.y);
            float lC = luma(center);
            float lN = luma(texture2D(uTexSampler, vTexSamplingCoord - dy).rgb);
            float lS = luma(texture2D(uTexSampler, vTexSamplingCoord + dy).rgb);
            float lW = luma(texture2D(uTexSampler, vTexSamplingCoord - dx).rgb);
            float lE = luma(texture2D(uTexSampler, vTexSamplingCoord + dx).rgb);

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
            vec3 target = (uHdrMode > 0.5) ? max(toned, sCurve) : sCurve;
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
        if (uOpticalGlow > 0.001) {
            vec2 gOff = uTexelSize * 2.5;
            vec3 g1 = max(texture2D(uTexSampler, vTexSamplingCoord + vec2(-gOff.x, -gOff.y)).rgb - 0.72, 0.0);
            vec3 g2 = max(texture2D(uTexSampler, vTexSamplingCoord + vec2( gOff.x, -gOff.y)).rgb - 0.72, 0.0);
            vec3 g3 = max(texture2D(uTexSampler, vTexSamplingCoord + vec2(-gOff.x,  gOff.y)).rgb - 0.72, 0.0);
            vec3 g4 = max(texture2D(uTexSampler, vTexSamplingCoord + vec2( gOff.x,  gOff.y)).rgb - 0.72, 0.0);
            vec3 glow = ((g1 + g2 + g3 + g4) * 0.25) / 0.28;
            finalRgb += glow * uOpticalGlow * 0.32;
        }
        if (uFilmGrain > 0.001 && uHdrMode < 0.5) {
            vec2 pxG = vTexSamplingCoord / max(uTexelSize, vec2(0.0001));
            float gn = (hash12(pxG) + hash12(pxG + vec2(31.7, 19.3)) - 1.0);
            float midWeight = clamp(1.0 - abs(luma(finalRgb) - 0.5) * 1.6, 0.0, 1.0);
            finalRgb += vec3(gn * uFilmGrain * 0.042 * midWeight);
        }

        // 5) Sub-LSB triangular dithering to prevent 8-bit gradient banding on social re-encoders.
        if (uAntiBanding > 0.5 && uHdrMode < 0.5) {
            vec2 px = vTexSamplingCoord / max(uTexelSize, vec2(0.0001));
            float n1 = hash12(px);
            float n2 = hash12(px + vec2(17.3, 41.9));
            float triDither = (n1 + n2 - 1.0) * (0.75 / 255.0);
            finalRgb += vec3(triDither);
        }

        // 6) Preview-only social-platform compression simulator (4:2:0 chroma softness + dark quantization).
        if (uSimulateCompression > 0.5 && uHdrMode < 0.5) {
            vec2 cStep = uTexelSize * 2.0;
            vec3 cRight = texture2D(uTexSampler, vTexSamplingCoord + vec2(cStep.x, 0.0)).rgb;
            vec3 cDown = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, cStep.y)).rgb;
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

    fun buildExportEffects(plan: ExportPlan, options: ExportOptions): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (plan.rotationDegrees != 0) {
            effects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(plan.rotationDegrees.toFloat())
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
        )
        val layout = if (options.framing == FramingMode.COVER) {
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        } else {
            Presentation.LAYOUT_SCALE_TO_FIT
        }
        effects += Presentation.createForWidthAndHeight(plan.targetWidth, plan.targetHeight, layout)

        // Pass 3: Target-resolution CAS Detail + Tone + Vibrance + Anti-banding dither.
        effects += UpscaleGlEffect(paramsProvider = { exportParams }, isLivePreview = false)

        // Optional transparent .athar design overlay composited cleanly at target resolution.
        AtharProjectBridge.loadOverlayBitmap(plan.atharOverlayPath)?.let { overlayBmp ->
            effects += OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(overlayBmp)))
        }
        return effects
    }

    fun buildPreviewEffects(
        paramsRef: AtomicReference<LiveShaderParams>,
        cropRect: NormalizedCropRect?,
        rotationDegrees: Int,
        targetWidth: Int,
        targetHeight: Int,
        previewTargetFps: Int?,
        atharOverlayPath: String? = null,
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (rotationDegrees != 0) {
            effects += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(rotationDegrees.toFloat())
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
        AtharProjectBridge.loadOverlayBitmap(atharOverlayPath)?.let { overlayBmp ->
            effects += OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(overlayBmp)))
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
