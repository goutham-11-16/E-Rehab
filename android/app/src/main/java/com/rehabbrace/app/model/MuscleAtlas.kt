package com.rehabbrace.app.model

/**
 * Exact muscle metadata + painted RGB cluster color from the HD anatomy diffuse texture
 * (sampled directly from right_upper.glb & right_forearm.glb UV coordinates).
 * Used to highlight the EXACT painted muscle patch right on the 3D arm texture — zero floating dots!
 */
data class MuscleLabel(
    val code: String,
    val fullName: String,
    val region: String,
    val tip: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val tolerance: Int = 34,
    val onForearm: Boolean,
)

object MuscleAtlas {
    val ALL: List<MuscleLabel> = listOf(
        // Upper Arm
        MuscleLabel("BB",   "Biceps Brachii",                 "Front Upper Arm",      "Primary elbow flexor — bends forearm upward.",              216, 152, 184, 34, false),
        MuscleLabel("B",    "Brachialis",                     "Deep Front Upper Arm", "Deep pure elbow bender; key for smooth flexion.",           152, 168, 216, 26, false),
        MuscleLabel("D",    "Deltoid",                        "Shoulder / Upper Arm", "Controls arm lifting; keep relaxed during curls.",          152, 200, 216, 28, false),
        MuscleLabel("TB",   "Triceps Brachii",                "Back Upper Arm",       "Straightens elbow — control lowering gently.",              200, 152, 216, 30, false),

        // Forearm — Radial / Lateral (clearly labeled on model)
        MuscleLabel("BR",   "Brachioradialis",                "Outer Forearm",        "Assists elbow flexion with neutral wrist.",                 152, 216, 168, 30, true),
        MuscleLabel("ECRL", "Extensor Carpi Radialis Longus", "Outer Forearm",        "Lateral elbow strain zone; avoid over-gripping.",           152, 152, 216, 28, true),
        MuscleLabel("ECRB", "Extensor Carpi Radialis Brevis", "Outer Forearm",        "Primary Tennis Elbow tendon — keep wrist neutral.",         216, 174, 162, 32, true),
        MuscleLabel("ED",   "Extensor Digitorum",             "Back/Outer Forearm",   "Extends fingers; avoid clenching tight during reps.",       184, 152, 216, 28, true),

        // Forearm — Anterior / Medial
        MuscleLabel("PT",   "Pronator Teres",                 "Inner Upper Forearm",  "Twists forearm inward; limit twist if painful.",            152, 216, 200, 28, true),
        MuscleLabel("FCR",  "Flexor Carpi Radialis",          "Inner Forearm",        "Flexes wrist inward; gentle stretch after session.",        216, 200, 152, 30, true),
        MuscleLabel("FCU",  "Flexor Carpi Ulnaris",           "Inner/Back Forearm",   "Golfer's elbow side — keep pace slow & controlled.",        216, 200, 184, 24, true),

        // Wrist / Hand
        MuscleLabel("APL",  "Abductor Pollicis Longus",       "Lower Forearm / Wrist","Thumb stabilizer near wrist.",                              216, 200, 200, 22, true),
        MuscleLabel("THEN", "Thenar / Thumb Base",            "Palm / Hand",          "Thumb base pad; release grip tension between sets.",        200, 200, 200, 20, true),
    )

    fun findByCode(code: String): MuscleLabel? =
        ALL.find { it.code.equals(code.trim(), ignoreCase = true) }

    fun codeFromRegion(region: String): String =
        region.substringBefore("·").substringBefore(" ").trim().uppercase()

    /** Closest anatomical muscle for a normalized screen tap position. */
    fun closestForTap(ny: Float, nx: Float): MuscleLabel {
        val code = when {
            ny < 0.22f -> "D"
            ny < 0.34f -> if (nx < 0.45f) "B" else "BB"
            ny < 0.43f -> "B"
            ny < 0.52f -> if (nx < 0.42f) "BR" else "PT"
            ny < 0.62f -> if (nx < 0.45f) "ECRL" else "FCR"
            ny < 0.72f -> if (nx < 0.32f) "ED" else "ECRB"
            ny < 0.84f -> "APL"
            else -> "THEN"
        }
        return findByCode(code) ?: ALL.first()
    }
}
