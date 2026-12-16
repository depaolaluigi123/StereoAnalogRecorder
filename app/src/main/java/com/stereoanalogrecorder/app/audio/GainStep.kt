package com.stereoanalogrecorder.app.audio

import com.stereoanalogrecorder.app.settings.GainControlMode
import kotlin.math.roundToInt

/**
 * Shared ±1 step for the gain controls (notification and home screen widget).
 * In analog gain mode the step moves one raw ALSA unit; otherwise it moves 1 dB.
 * Returns null when the step would not move the value (already at a bound).
 */
object GainStep {

    fun nextAdjustedDb(
        currentDb: Int,
        delta: Int,
        gainControlMode: GainControlMode,
        analogGainReady: Boolean,
        range: AlsaGainController.ControlRange?,
        maxGainScale: Int
    ): Int? {
        if (gainControlMode == GainControlMode.ANALOG_GAIN && analogGainReady) {
            val r = range ?: return null
            if (r.stepDb <= 0f) return null
            val currentRaw = ((currentDb / r.stepDb) + r.defaultVal).roundToInt()
                .coerceIn(r.min, r.max)
            val newRaw = (currentRaw + delta).coerceIn(r.min, r.max)
            if (newRaw == currentRaw) return null
            return ((newRaw - r.defaultVal) * r.stepDb).roundToInt()
        }
        val newDb = (currentDb + delta).coerceIn(-maxGainScale, maxGainScale)
        return if (newDb == currentDb) null else newDb
    }
}
