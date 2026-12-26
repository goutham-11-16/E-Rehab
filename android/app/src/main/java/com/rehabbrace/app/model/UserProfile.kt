package com.rehabbrace.app.model

import android.content.Context

enum class InjuryCondition(val label: String, val safeMin: Float, val safeMax: Float) {
    POST_SURGERY("Post-Surgery Recovery", 15f, 110f),
    FRACTURE("Fracture / Cast Removal", 15f, 115f),
    TENNIS_ELBOW("Tennis / Golfer's Elbow", 5f, 125f),
    STIFFNESS("Joint Stiffness / Stroke", 10f, 120f),
    GENERAL("General Mobility", 5f, 130f),
}

data class UserProfile(
    val name: String = "",
    val age: Int = 0,
    val weightKg: Float = 0f,
    val bpSystolic: Int = 120,
    val bpDiastolic: Int = 80,
    val condition: InjuryCondition = InjuryCondition.GENERAL,
    val affectedArm: ArmSide = ArmSide.RIGHT,
    val painBaseline: Int = 3,
    val hasDiabetes: Boolean = false,
    val hasHeartCondition: Boolean = false,
    val isSignedUp: Boolean = false,
) {
    val safeMinDeg: Float
        get() = condition.safeMin

    val safeMaxDeg: Float
        get() {
            var max = condition.safeMax
            if (age >= 65) max -= 10f
            if (painBaseline >= 7) max -= 15f
            return max.coerceIn(75f, 135f)
        }
}

object ProfileStore {
    private const val PREF = "e_rahab_profile"

    fun load(context: Context): UserProfile {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val condName = sp.getString("condition", InjuryCondition.GENERAL.name) ?: InjuryCondition.GENERAL.name
        val armName = sp.getString("arm", ArmSide.RIGHT.name) ?: ArmSide.RIGHT.name
        return UserProfile(
            name = sp.getString("name", "") ?: "",
            age = sp.getInt("age", 0),
            weightKg = sp.getFloat("weight", 0f),
            bpSystolic = sp.getInt("bp_sys", 120),
            bpDiastolic = sp.getInt("bp_dia", 80),
            condition = runCatching { InjuryCondition.valueOf(condName) }.getOrDefault(InjuryCondition.GENERAL),
            affectedArm = runCatching { ArmSide.valueOf(armName) }.getOrDefault(ArmSide.RIGHT),
            painBaseline = sp.getInt("pain_base", 3),
            hasDiabetes = sp.getBoolean("diabetes", false),
            hasHeartCondition = sp.getBoolean("heart", false),
            isSignedUp = sp.getBoolean("signed_up", false),
        )
    }

    fun save(context: Context, profile: UserProfile) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("name", profile.name.trim())
            .putInt("age", profile.age)
            .putFloat("weight", profile.weightKg)
            .putInt("bp_sys", profile.bpSystolic)
            .putInt("bp_dia", profile.bpDiastolic)
            .putString("condition", profile.condition.name)
            .putString("arm", profile.affectedArm.name)
            .putInt("pain_base", profile.painBaseline)
            .putBoolean("diabetes", profile.hasDiabetes)
            .putBoolean("heart", profile.hasHeartCondition)
            .putBoolean("signed_up", true)
            .apply()
    }
}

object ExerciseTipEngine {
    /**
     * Generates personalized rehab & hospital-grade safety tips strictly from the user's real profile.
     */
    fun generateTips(profile: UserProfile): List<String> {
        val tips = mutableListOf<String>()

        // Blood Pressure guidance
        if (profile.bpSystolic >= 140 || profile.bpDiastolic >= 90) {
            tips += "High BP (${profile.bpSystolic}/${profile.bpDiastolic}): Breathe steadily on every rep — never hold your breath during elbow bends. Keep sessions short (8–10 reps)."
        } else if (profile.bpSystolic in 130..139 || profile.bpDiastolic in 85..89) {
            tips += "Elevated BP (${profile.bpSystolic}/${profile.bpDiastolic}): Maintain a calm 3–4s tempo with 60s rest between sets."
        } else if (profile.bpSystolic > 0 && profile.bpSystolic < 95) {
            tips += "Low BP (${profile.bpSystolic}/${profile.bpDiastolic}): Perform exercises seated and stop immediately if you feel dizzy."
        }

        // Age guidance
        if (profile.age >= 60) {
            tips += "Gentle warm-up: Rotate wrists & shoulders for 2 minutes before bending. Your safe ceiling is tuned to ${profile.safeMaxDeg.toInt()}°."
        } else if (profile.age in 1..25) {
            tips += "Avoid rushing reps — controlled eccentric lowering builds tendon strength faster than speed."
        }

        // Weight / joint load note
        if (profile.weightKg >= 90f) {
            tips += "Support your forearm comfortably on a pillow or armrest for the first few sets to reduce joint strain."
        }

        // Condition-specific protocol
        tips += when (profile.condition) {
            InjuryCondition.POST_SURGERY -> "Post-Surgery Rule: Stay strictly within ${profile.safeMinDeg.toInt()}°–${profile.safeMaxDeg.toInt()}° until cleared by your surgeon. Stop if sharp pain exceeds 5/10."
            InjuryCondition.FRACTURE -> "Fracture Recovery: Move smoothly to the stiffness edge, hold 3 seconds, and return slowly. Avoid forced overextension."
            InjuryCondition.TENNIS_ELBOW -> "Tendon Care: Keep wrist neutral (minimal twist) while flexing. Apply cold compress for 10 min if sore after session."
            InjuryCondition.STIFFNESS -> "Mobility Focus: Frequent short sessions (5–8 min, 2×/day) outperform one long exhausting workout."
            InjuryCondition.GENERAL -> "Target 10–12 smooth reps within ${profile.safeMinDeg.toInt()}°–${profile.safeMaxDeg.toInt()}° with ~3.5 seconds per rep."
        }

        // Baseline pain & precautions
        if (profile.painBaseline >= 7) {
            tips += "High baseline pain (${profile.painBaseline}/10): Use Pain Mapping first to lock sore angles before starting exercises."
        }
        if (profile.hasDiabetes) {
            tips += "Diabetes check: Watch for numbness, tingling, or tight brace straps around the skin after each session."
        }
        if (profile.hasHeartCondition) {
            tips += "Cardiac precaution: Stay seated, rest whenever heart rate feels elevated, and follow your doctor's clearance."
        }

        return tips
    }
}
