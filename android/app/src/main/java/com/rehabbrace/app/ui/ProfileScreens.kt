package com.rehabbrace.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rehabbrace.app.model.ArmSide
import com.rehabbrace.app.model.InjuryCondition
import com.rehabbrace.app.model.UserProfile
import com.rehabbrace.app.theme.*
import kotlin.math.roundToInt

/**
 * First-launch Sign-Up & Hospital Health Intake screen — AND reusable Editable Profile screen.
 * Captures Name, Age, Weight, Blood Pressure, Condition, Affected Arm, Baseline Pain,
 * and basic medical precautions to compute personalized safe ROM & exercise tips.
 */
@Composable
fun ProfileFormScreen(
    initialProfile: UserProfile,
    isOnboarding: Boolean,
    onSave: (UserProfile) -> Unit,
    onDismiss: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(initialProfile.name) }
    var ageText by remember { mutableStateOf(if (initialProfile.age > 0) initialProfile.age.toString() else "") }
    var weightText by remember { mutableStateOf(if (initialProfile.weightKg > 0f) initialProfile.weightKg.toInt().toString() else "") }
    var sysText by remember { mutableStateOf(initialProfile.bpSystolic.toString()) }
    var diaText by remember { mutableStateOf(initialProfile.bpDiastolic.toString()) }
    var condition by remember { mutableStateOf(initialProfile.condition) }
    var armSide by remember { mutableStateOf(initialProfile.affectedArm) }
    var painBase by remember { mutableStateOf(initialProfile.painBaseline.toFloat()) }
    var diabetes by remember { mutableStateOf(initialProfile.hasDiabetes) }
    var heart by remember { mutableStateOf(initialProfile.hasHeartCondition) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.HealthAndSafety, null, tint = AccentGreen, modifier = Modifier.size(26.dp))
                    Text(
                        if (isOnboarding) "Welcome to E-Rahab" else "Edit Profile",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                }
                Text(
                    if (isOnboarding) {
                        "Quick health check so we personalize safe elbow limits & exercise tips."
                    } else {
                        "Update anytime — your safe angle range & tips adjust automatically."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onDismiss != null && !isOnboarding) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }

        // Personal Details Card
        Column(
            modifier = Modifier.fillMaxWidth().liquidGlassCard().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Personal Details", style = MaterialTheme.typography.titleMedium, color = Color.White)
            GlassTextField(value = name, onValueChange = { name = it }, label = "Full Name", keyboard = KeyboardType.Text)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassTextField(ageText, { ageText = it.filter(Char::isDigit).take(3) }, "Age (yrs)", KeyboardType.Number, Modifier.weight(1f))
                GlassTextField(weightText, { weightText = it.filter(Char::isDigit).take(3) }, "Weight (kg)", KeyboardType.Number, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassTextField(sysText, { sysText = it.filter(Char::isDigit).take(3) }, "BP Top (Sys)", KeyboardType.Number, Modifier.weight(1f))
                GlassTextField(diaText, { diaText = it.filter(Char::isDigit).take(3) }, "BP Bottom (Dia)", KeyboardType.Number, Modifier.weight(1f))
            }
        }

        // Rehab & Injury Card
        Column(
            modifier = Modifier.fillMaxWidth().liquidGlassCard().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Affected Arm", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ArmSide.entries.forEach { side ->
                    val active = armSide == side
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(GlassTokens.PillShape)
                            .background(if (active) AccentBlue.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
                            .clickable { armSide = side },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            side.label,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.65f),
                            fontWeight = if (active) FontWeight.W700 else FontWeight.W500,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            Text("Reason for Rehab", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InjuryCondition.entries.forEach { cond ->
                    val selected = condition == cond
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) AccentGreen.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                            .clickable { condition = cond }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(cond.label, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.W700 else FontWeight.W400)
                        if (selected) Icon(Icons.Rounded.Check, null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Current Pain Baseline", color = Color.White, fontSize = 13.sp)
                Text(
                    "${painBase.roundToInt()} / 10",
                    color = if (painBase >= 7f) AccentRed else AccentAmber,
                    fontWeight = FontWeight.W800,
                )
            }
            Slider(
                value = painBase,
                onValueChange = { painBase = it },
                valueRange = 0f..10f,
                steps = 9,
                colors = SliderDefaults.colors(thumbColor = AccentRed, activeTrackColor = AccentRed),
            )
        }

        // Medical Precautions Card
        Column(
            modifier = Modifier.fillMaxWidth().liquidGlassCard().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Medical Precautions", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Diabetes (nerve / skin check)", color = Color.White, fontSize = 13.sp)
                Switch(checked = diabetes, onCheckedChange = { diabetes = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Cardiac / Heart Condition", color = Color.White, fontSize = 13.sp)
                Switch(checked = heart, onCheckedChange = { heart = it })
            }
        }

        errorMsg?.let {
            Text(it, color = AccentRed, fontSize = 13.sp, fontWeight = FontWeight.W600)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(GlassTokens.PillShape)
                .background(AccentGreen)
                .springClickable {
                    val trimmed = name.trim()
                    val age = ageText.toIntOrNull() ?: 0
                    val weight = weightText.toFloatOrNull() ?: 0f
                    val sys = sysText.toIntOrNull() ?: 120
                    val dia = diaText.toIntOrNull() ?: 80
                    if (trimmed.isEmpty()) {
                        errorMsg = "Please enter your name."
                    } else if (age !in 5..120) {
                        errorMsg = "Please enter a valid age (5–120)."
                    } else if (weight !in 15f..250f) {
                        errorMsg = "Please enter a valid weight in kg."
                    } else {
                        errorMsg = null
                        onSave(
                            UserProfile(
                                name = trimmed,
                                age = age,
                                weightKg = weight,
                                bpSystolic = sys.coerceIn(60, 240),
                                bpDiastolic = dia.coerceIn(40, 150),
                                condition = condition,
                                affectedArm = armSide,
                                painBaseline = painBase.roundToInt(),
                                hasDiabetes = diabetes,
                                hasHeartCondition = heart,
                                isSignedUp = true,
                            )
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (isOnboarding) "Save & Enter E-Rahab" else "Save Changes",
                color = Color.Black,
                fontWeight = FontWeight.W800,
                fontSize = 15.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = AccentBlue,
            unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
            cursorColor = AccentBlue,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth(),
    )
}
