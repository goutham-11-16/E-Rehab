package com.rehabbrace.app.model

enum class ArmSide(val label: String, val modelFile: String) {
    RIGHT("Right Arm", "right_arm.glb"),
    LEFT("Left Arm", "left_arm.glb"),
}

enum class ConnectionMode {
    DISCONNECTED,
    SCANNING,
    CONNECTED_BLE,
    SIMULATED,
}

enum class FormQuality(val displayName: String, val tip: String) {
    GOOD("Good Form", "Smooth tempo & safe ROM"),
    INCOMPLETE_ROM("Short ROM", "Try bending slightly further safely"),
    TOO_FAST("Too Fast", "Slow down to ~3.5s per rep"),
    OVEREXTENSION("Unsafe Limit", "Exceeded safe angle — brace alerted"),
    JERKY_PAIN("Jerky / Pain", "Sudden spike detected — ease off"),
}

data class BraceTelemetry(
    val upperPitchDeg: Float = 8f,
    val upperRollDeg: Float = 0f,
    val forearmPitchDeg: Float = 38f,
    val forearmRollDeg: Float = 6f,
    val elbowAngleDeg: Float = 30f,
    val twistAngleDeg: Float = 6f,
    val angularVelDps: Float = 0f,
    val accelMagG: Float = 1.0f,
    val painButtonPressed: Boolean = false,
    val alertFlag: Int = 0, // 0=ok, 1=pain-zone near, 2=unsafe limit, 3=too fast
    val batteryPct: Int = 88,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class PainMarker(
    val id: String,
    val side: ArmSide,
    val region: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val elbowAngleDeg: Float,
    val twistAngleDeg: Float,
    val intensity: Int, // 1..10
    val timestampMs: Long = System.currentTimeMillis(),
)

data class ExerciseSessionSummary(
    val id: String,
    val side: ArmSide,
    val reps: Int,
    val maxRomDeg: Float,
    val minAngleDeg: Float,
    val avgTempoSec: Float,
    val smoothnessPct: Int,
    val painAlerts: Int,
    val dominantForm: FormQuality,
    val timestampMs: Long = System.currentTimeMillis(),
)
