package com.xrtm8.atharmotion.engine

import kotlin.math.abs

/**
 * Clarity & De-Harshing Processor ported from XRTM8/Audio:
 * 1) 6.2 kHz peaking notch (-3.2 dB max) tames piercing sibilance.
 * 2) 12 kHz air-presence lift (+2.4 dB max) adds vocal & spatial clarity.
 * 3) Analog soft-knee saturation smooths brittle digital transients.
 */
class ClarityEnhancer(initialStrength: Int = 60) {

    var strength: Int = initialStrength.coerceIn(0, 100)
        set(value) {
            field = value.coerceIn(0, 100)
        }

    private var sampleRateHz: Int = 44_100
    private var deHarshFilters = Array(2) { Biquad() }
    private var airFilters = Array(2) { Biquad() }
    private var appliedStrength = -1

    fun configure(sampleRate: Int, channelCount: Int = 2) {
        val targetChannels = channelCount.coerceAtLeast(2)
        if (targetChannels > deHarshFilters.size) {
            val oldDeHarsh = deHarshFilters
            val oldAir = airFilters
            deHarshFilters = Array(targetChannels) { idx -> if (idx < oldDeHarsh.size) oldDeHarsh[idx] else Biquad() }
            airFilters = Array(targetChannels) { idx -> if (idx < oldAir.size) oldAir[idx] else Biquad() }
        }
        if (sampleRate > 0) {
            sampleRateHz = sampleRate
            appliedStrength = -1
            recomputeFilters()
        }
    }

    fun reset() {
        deHarshFilters.forEach { it.reset() }
        airFilters.forEach { it.reset() }
    }

    private fun recomputeFilters() {
        val fraction = (strength / 100f).coerceIn(0f, 1f)
        if (strength == appliedStrength) return
        appliedStrength = strength

        if (strength <= 0) {
            for (ch in deHarshFilters.indices) {
                deHarshFilters[ch].configureGain(0f)
                airFilters[ch].configureGain(0f)
            }
            return
        }

        val deHarshGainDb = -3.2f * fraction
        val airGainDb = 2.4f * fraction

        for (ch in deHarshFilters.indices) {
            deHarshFilters[ch].configurePeaking(
                sampleRateHz = sampleRateHz,
                centreHz = 6200f,
                gainDb = deHarshGainDb,
                q = 1.8f,
            )
            airFilters[ch].configurePeaking(
                sampleRateHz = sampleRateHz,
                centreHz = 12000f,
                gainDb = airGainDb,
                q = 1.2f,
            )
        }
    }

    fun process(sample: Float, channel: Int): Float {
        if (strength <= 0) return sample
        if (channel >= deHarshFilters.size) {
            configure(sampleRateHz, channel + 1)
        }
        if (strength != appliedStrength) {
            recomputeFilters()
        }

        val ch = channel.coerceAtLeast(0)
        var out = deHarshFilters[ch].process(sample)
        out = airFilters[ch].process(out)

        val absVal = abs(out)
        if (absVal > 0.82f) {
            val delta = absVal - 0.82f
            val compressed = 0.82f + delta / (1f + delta * 1.5f)
            out = if (out > 0f) compressed else -compressed
        }
        return out
    }
}
