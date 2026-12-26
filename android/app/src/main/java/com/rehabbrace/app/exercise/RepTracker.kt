package com.rehabbrace.app.exercise

import com.rehabbrace.app.model.BraceTelemetry
import com.rehabbrace.app.model.FormQuality
import com.rehabbrace.app.model.PainMarker
import kotlin.math.abs

data class RepSnapshot(
    val reps: Int = 0,
    val currentMinDeg: Float = 180f,
    val currentMaxDeg: Float = 0f,
    val lastForm: FormQuality = FormQuality.GOOD,
    val smoothnessPct: Int = 94,
    val avgTempoSec: Float = 3.4f,
    val painAlerts: Int = 0,
    val nearPainZone: Boolean = false,
)

/**
 * Sensor-only exercise analyzer (zero camera required).
 * Tracks flexion–extension cycles, tempo, smoothness, safe ROM bounds,
 * and proximity warnings against user-mapped 3D pain angles.
 */
class RepTracker {
    private var inFlexion = false
    private var repStartMs = System.currentTimeMillis()
    private var repMin = 180f
    private var repMax = 0f
    private var peakVel = 0f
    private var reps = 0
    private var painAlerts = 0
    private var totalTempo = 0f
    private var lastForm = FormQuality.GOOD
    private var smoothnessPct = 95

    fun reset() {
        inFlexion = false
        repStartMs = System.currentTimeMillis()
        repMin = 180f
        repMax = 0f
        peakVel = 0f
        reps = 0
        painAlerts = 0
        totalTempo = 0f
        lastForm = FormQuality.GOOD
        smoothnessPct = 95
    }

    fun update(
        t: BraceTelemetry,
        safeMinDeg: Float,
        safeMaxDeg: Float,
        painMarkers: List<PainMarker>,
    ): RepSnapshot {
        val angle = t.elbowAngleDeg
        repMin = minOf(repMin, angle)
        repMax = maxOf(repMax, angle)
        peakVel = maxOf(peakVel, abs(t.angularVelDps))

        val nearPain = painMarkers.any { abs(it.elbowAngleDeg - angle) <= 8f }
        if (nearPain && t.alertFlag > 0) {
            painAlerts++
        }

        // Hysteresis rep detection: arm bends past 85°, then returns below 32°
        if (!inFlexion && angle >= 85f) {
            inFlexion = true
        } else if (inFlexion && angle <= 32f) {
            inFlexion = false
            reps++
            val durSec = ((t.timestampMs - repStartMs) / 1000f).coerceAtLeast(0.6f)
            totalTempo += durSec
            val rom = repMax - repMin

            lastForm = when {
                repMax > safeMaxDeg || repMin < safeMinDeg -> FormQuality.OVEREXTENSION
                durSec < 1.9f || peakVel > 130f -> FormQuality.TOO_FAST
                rom < 65f -> FormQuality.INCOMPLETE_ROM
                peakVel > 110f && t.accelMagG > 1.45f -> FormQuality.JERKY_PAIN
                else -> FormQuality.GOOD
            }

            smoothnessPct = (100 - ((peakVel - 65f).coerceAtLeast(0f) * 0.45f).toInt())
                .coerceIn(52, 99)

            repStartMs = t.timestampMs
            repMin = angle
            repMax = angle
            peakVel = 0f
        }

        val avgTempo = if (reps > 0) totalTempo / reps else 3.4f
        return RepSnapshot(
            reps = reps,
            currentMinDeg = if (repMin > 170f) angle else repMin,
            currentMaxDeg = repMax,
            lastForm = lastForm,
            smoothnessPct = smoothnessPct,
            avgTempoSec = avgTempo,
            painAlerts = painAlerts,
            nearPainZone = nearPain,
        )
    }
}
