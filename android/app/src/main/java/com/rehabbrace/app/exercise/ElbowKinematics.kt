package com.rehabbrace.app.exercise

import com.rehabbrace.app.model.BraceTelemetry

/**
 * Biomechanical Elbow Joint Rules & Real-Time IMU Filtering.
 * Ensures the 3D arm mirrors real human arm motion faithfully
 * without hyper-extending, twisting past anatomical limits, or jittering.
 */
object ElbowRules {
    /** Anatomical flexion–extension limits around the elbow hinge rod (degrees). */
    const val HARD_MIN_FLEX_DEG = 0f      // Full straight arm (never bends backward)
    const val HARD_MAX_FLEX_DEG = 145f    // Full anatomical bend

    /** Anatomical forearm pronation–supination twist limits (degrees). */
    const val HARD_MIN_TWIST_DEG = -85f
    const val HARD_MAX_TWIST_DEG = 85f

    /** Realistic upper-arm elevation/tilt bounds from IMU #1 (degrees). */
    const val HARD_MIN_UPPER_PITCH_DEG = -25f
    const val HARD_MAX_UPPER_PITCH_DEG = 95f

    /** Default safe rehab window (can be tightened per patient). */
    const val SAFE_MIN_DEG = 5f
    const val SAFE_MAX_DEG = 130f
}

data class ConstrainedElbowPose(
    val upperPitchDeg: Float,
    val elbowFlexDeg: Float,
    val forearmTwistDeg: Float,
    val clampedFlex: Boolean,
    val clampedTwist: Boolean,
    val zoneStatus: ZoneStatus,
)

enum class ZoneStatus(val label: String) {
    SAFE("Safe ROM"),
    WARNING("Caution"),
    LIMIT("ROM Limit"),
}

class ElbowKinematicsFilter(private val alpha: Float = 0.24f) {
    private var smoothUpper = 6f
    private var smoothFlex = 32f
    private var smoothTwist = 0f

    fun applyRules(
        raw: BraceTelemetry,
        safeMinDeg: Float = ElbowRules.SAFE_MIN_DEG,
        safeMaxDeg: Float = ElbowRules.SAFE_MAX_DEG,
    ): ConstrainedElbowPose {
        // 1. Clamp raw sensor angles strictly to anatomical human elbow rules
        val clampedUpper = raw.upperPitchDeg.coerceIn(
            ElbowRules.HARD_MIN_UPPER_PITCH_DEG,
            ElbowRules.HARD_MAX_UPPER_PITCH_DEG,
        )
        val clampedFlexVal = raw.elbowAngleDeg.coerceIn(
            ElbowRules.HARD_MIN_FLEX_DEG,
            ElbowRules.HARD_MAX_FLEX_DEG,
        )
        val clampedTwistVal = raw.twistAngleDeg.coerceIn(
            ElbowRules.HARD_MIN_TWIST_DEG,
            ElbowRules.HARD_MAX_TWIST_DEG,
        )

        val wasFlexClamped = raw.elbowAngleDeg != clampedFlexVal
        val wasTwistClamped = raw.twistAngleDeg != clampedTwistVal

        // 2. Smooth exponential low-pass filter (eliminates IMU micro-jitter at 50 Hz)
        smoothUpper += (clampedUpper - smoothUpper) * alpha
        smoothFlex += (clampedFlexVal - smoothFlex) * alpha
        smoothTwist += (clampedTwistVal - smoothTwist) * alpha

        val zone = when {
            wasFlexClamped || smoothFlex > safeMaxDeg || smoothFlex < safeMinDeg -> ZoneStatus.LIMIT
            smoothFlex > safeMaxDeg - 14f || smoothFlex < safeMinDeg + 8f -> ZoneStatus.WARNING
            else -> ZoneStatus.SAFE
        }

        return ConstrainedElbowPose(
            upperPitchDeg = smoothUpper,
            elbowFlexDeg = smoothFlex,
            forearmTwistDeg = smoothTwist,
            clampedFlex = wasFlexClamped,
            clampedTwist = wasTwistClamped,
            zoneStatus = zone,
        )
    }
}
