package com.xrtm8.atharmotion.engine.gl

internal object UpscaleShaders {
    const val SHARED_VERTEX_SHADER = """
        attribute vec4 aFramePosition;
        varying vec2 vTexSamplingCoord;
        void main() {
            gl_Position = aFramePosition;
            vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
        }
    """

    const val CLEANUP_FRAGMENT_SHADER = """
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

    const val BICUBIC_FRAGMENT_SHADER = """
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

            vec3 clamped = clamp(accum, minCenter, maxCenter);
            vec3 finalRgb = mix(accum, clamped, 0.72);
            float alpha = texture2D(uTexSampler, vTexSamplingCoord).a;
            gl_FragColor = vec4(max(finalRgb, 0.0), alpha);
        }
    """

    const val DETAIL_TONE_FRAGMENT_SHADER = """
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

            vec3 toned = sharpened;
            if (abs(uExposure) > 0.001) {
                toned = toned * exp2(uExposure * 0.55);
            }
            if (abs(uShadows) > 0.001) {
                float lShad = clamp(luma(toned), 0.0, 1.0);
                float shadowWeight = pow(1.0 - lShad, 2.2);
                if (uShadows > 0.0) {
                    float blackAnchor = smoothstep(0.015, 0.12, lShad);
                    vec3 liftRoom = max(1.0 - clamp(toned, 0.0, 1.0), 0.0);
                    toned = toned + liftRoom * toned * (uShadows * 0.55 * shadowWeight * blackAnchor);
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

            vec3 clarified = toned;
            if (uClarity > 0.001) {
                vec2 cOff = uTexelSize * 2.5;
                float lC = luma(center);
                float lAvg = 0.25 * (
                    luma(texture2D(uTexSampler, clamp(sampleUv + vec2( cOff.x, 0.0), 0.0, 1.0)).rgb) +
                    luma(texture2D(uTexSampler, clamp(sampleUv + vec2(-cOff.x, 0.0), 0.0, 1.0)).rgb) +
                    luma(texture2D(uTexSampler, clamp(sampleUv + vec2(0.0,  cOff.y), 0.0, 1.0)).rgb) +
                    luma(texture2D(uTexSampler, clamp(sampleUv + vec2(0.0, -cOff.y), 0.0, 1.0)).rgb)
                );
                float localDiff = clamp(lC - lAvg, -0.35, 0.35);
                float midMask = 1.0 - abs(clamp(luma(toned), 0.0, 1.0) - 0.5) * 1.4;
                clarified = max(toned + vec3(localDiff * uClarity * 0.85 * max(midMask, 0.2)), 0.0);
            }

            vec3 finalRgb = clarified;
            if (uVibrance > 0.001) {
                float l = luma(clarified);
                float maxCh = max(clarified.r, max(clarified.g, clarified.b));
                float minCh = min(clarified.r, min(clarified.g, clarified.b));
                float sat = maxCh - minCh;
                float vibFactor = uVibrance * 0.58 * (1.0 - clamp(sat * 1.4, 0.0, 1.0));
                finalRgb = mix(vec3(l), clarified, 1.0 + vibFactor);
            }

            float resScale = max(1.0, (1.0 / max(min(uTexelSize.x, uTexelSize.y), 0.0001)) / 1080.0);
            if (uOpticalGlow > 0.001) {
                vec2 r1 = uTexelSize * (4.0 * resScale);
                vec2 r2 = uTexelSize * (9.5 * resScale);
                vec3 b1 = (
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2(-r1.x, -r1.y), 0.0, 1.0)).rgb - 0.68, 0.0) +
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2( r1.x, -r1.y), 0.0, 1.0)).rgb - 0.68, 0.0) +
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2(-r1.x,  r1.y), 0.0, 1.0)).rgb - 0.68, 0.0) +
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2( r1.x,  r1.y), 0.0, 1.0)).rgb - 0.68, 0.0)
                ) * 0.25;
                vec3 b2 = (
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2( r2.x, 0.0), 0.0, 1.0)).rgb - 0.68, 0.0) +
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2(-r2.x, 0.0), 0.0, 1.0)).rgb - 0.68, 0.0) +
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2(0.0,  r2.y), 0.0, 1.0)).rgb - 0.68, 0.0) +
                    max(texture2D(uTexSampler, clamp(sampleUv + vec2(0.0, -r2.y), 0.0, 1.0)).rgb - 0.68, 0.0)
                ) * 0.25;
                vec3 glow = ((b1 * 0.6 + b2 * 0.4)) / 0.32;
                finalRgb += glow * uOpticalGlow * 0.36;
            }
            if (uFilmGrain > 0.001 && uHdrMode < 0.5) {
                vec2 pxG = vTexSamplingCoord / max(uTexelSize, vec2(0.0001));
                vec2 tShift = vec2(uTime * 17.3, uTime * 31.7);
                float gn = (hash12(pxG + tShift) + hash12(pxG + vec2(31.7, 19.3) - tShift) - 1.0);
                float midWeight = clamp(1.0 - abs(luma(finalRgb) - 0.5) * 1.6, 0.0, 1.0);
                finalRgb += vec3(gn * uFilmGrain * 0.042 * midWeight);
            }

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
                finalRgb = max(finalRgb + shadShift + midShift + highShift, 0.0);
                if (uHdrMode < 0.5) {
                    finalRgb = min(finalRgb, 1.0);
                }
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
                    float frameAspect = uTexelSize.y / max(uTexelSize.x, 0.0001);
                    float bar = clamp(0.5 - 0.5 * (frameAspect / 2.39), 0.05, 0.35);
                    if (vTexSamplingCoord.y < bar || vTexSamplingCoord.y > (1.0 - bar)) {
                        finalRgb = vec3(0.0);
                    }
                } else if (uCinemaMask < 2.5) {
                    vec2 d = abs(vTexSamplingCoord - 0.5) - vec2(0.42, 0.44);
                    float boxDist = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0);
                    float maskAlpha = 1.0 - smoothstep(0.03, 0.055, boxDist);
                    finalRgb *= maskAlpha;
                } else {
                    vec2 ov = (vTexSamplingCoord - 0.5) / vec2(0.46, 0.48);
                    float ovalAlpha = 1.0 - smoothstep(0.85, 1.02, length(ov));
                    finalRgb *= ovalAlpha;
                }
            }

            if (uAntiBanding > 0.5 && uHdrMode < 0.5) {
                vec2 px = vTexSamplingCoord / max(uTexelSize, vec2(0.0001));
                float n1 = hash12(px);
                float n2 = hash12(px + vec2(17.3, 41.9));
                float triDither = (n1 + n2 - 1.0) * (0.75 / 255.0);
                finalRgb += vec3(triDither);
            }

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
}
