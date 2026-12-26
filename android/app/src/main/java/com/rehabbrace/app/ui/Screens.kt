package com.rehabbrace.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rehabbrace.app.exercise.RepSnapshot
import com.rehabbrace.app.model.*
import com.rehabbrace.app.theme.*
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    userProfile: UserProfile,
    tips: List<String>,
    telemetry: BraceTelemetry,
    connectionMode: ConnectionMode,
    deviceName: String,
    armSide: ArmSide,
    onArmSideChange: (ArmSide) -> Unit,
    painMarkers: List<PainMarker>,
    sessions: List<ExerciseSessionSummary>,
    onStartPainMap: () -> Unit,
    onStartExercise: () -> Unit,
    onPairClick: () -> Unit,
    onCalibrateClick: () -> Unit,
    onToggleDemo: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Hi, ${userProfile.name.substringBefore(" ")}",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        "${userProfile.condition.label} • BP ${userProfile.bpSystolic}/${userProfile.bpDiastolic}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusChip(connectionMode = connectionMode)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { onOpenProfile() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = "Profile", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Arm Side Toggle (Right / Left)
        item {
            ArmSideSegmentedToggle(selected = armSide, onSelect = onArmSideChange)
        }

        // Revolut-style 3D Flip Hero Card (diagonal sheen; tap to flip to health profile)
        item {
            RevolutFlipHeroCard(
                profile = userProfile,
                deviceName = deviceName,
                angleDeg = telemetry.elbowAngleDeg,
                batteryPct = telemetry.batteryPct,
                onEditProfile = onOpenProfile,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PillButton(
                        text = if (connectionMode == ConnectionMode.CONNECTED_BLE) "Paired" else "Pair Brace",
                        icon = Icons.Rounded.Bluetooth,
                        filled = connectionMode != ConnectionMode.CONNECTED_BLE,
                        onClick = onPairClick,
                        modifier = Modifier
                            .weight(1f)
                            .revolutPulseBorder(active = connectionMode == ConnectionMode.DISCONNECTED, color = AccentBlue, cornerRadius = 50),
                    )
                    PillButton(
                        text = "Calibrate",
                        icon = Icons.Rounded.CenterFocusStrong,
                        filled = false,
                        onClick = onCalibrateClick,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (connectionMode != ConnectionMode.CONNECTED_BLE) {
                    Text(
                        text = if (connectionMode == ConnectionMode.SIMULATED) {
                            "Stop preview motion"
                        } else {
                            "No hardware yet? Tap to preview live motion"
                        },
                        color = AccentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.W600,
                        modifier = Modifier.clickable { onToggleDemo() }.padding(top = 2.dp),
                    )
                }
            }
        }

        // Personalized Exercise Tips (from real health intake profile)
        item {
            Text(
                "Personalized Safety Tips",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        items(tips.take(3)) { tip ->
            Row(
                modifier = Modifier.fillMaxWidth().liquidGlassCard(RoundedCornerShape(16.dp)).padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.HealthAndSafety, null, tint = AccentGreen, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                Text(tip, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, lineHeight = 17.sp)
            }
        }

        // Primary Workflow Shortcuts (with Revolut coachmark pulse border on next recommended step)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                ActionCard(
                    title = "Pain Mapping",
                    subtitle = "${painMarkers.size} spots mapped",
                    icon = Icons.Rounded.TouchApp,
                    accent = AccentRed,
                    onClick = onStartPainMap,
                    modifier = Modifier
                        .weight(1f)
                        .revolutPulseBorder(active = painMarkers.isEmpty(), color = AccentRed),
                )
                ActionCard(
                    title = "Start Exercise",
                    subtitle = "Sensor-only • 0 camera",
                    icon = Icons.Rounded.FitnessCenter,
                    accent = AccentGreen,
                    onClick = onStartExercise,
                    modifier = Modifier
                        .weight(1f)
                        .revolutPulseBorder(active = painMarkers.isNotEmpty(), color = AccentGreen),
                )
            }
        }

        // Live Sensor Metrics Grid
        item {
            Text(
                "Live Dual-IMU Telemetry",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("Twist", "${telemetry.twistAngleDeg.roundToInt()}°", Modifier.weight(1f))
                MetricTile("Speed", "${telemetry.angularVelDps.roundToInt()}°/s", Modifier.weight(1f))
                MetricTile("Accel", String.format("%.2fg", telemetry.accelMagG), Modifier.weight(1f))
            }
        }

        // Recent Session Preview (real sessions only — no fake data)
        item {
            Text(
                "Recent Sessions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (sessions.isEmpty()) {
            item {
                Text(
                    "No workouts recorded yet. Pair your E-Rahab brace (or start preview motion) and complete a session.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            items(sessions.take(3)) { s ->
                SessionRow(s)
            }
        }
    }
}

@Composable
fun PainMapScreen(
    telemetry: BraceTelemetry,
    armSide: ArmSide,
    onArmSideChange: (ArmSide) -> Unit,
    isFrozen: Boolean,
    onToggleFreeze: () -> Unit,
    painMarkers: List<PainMarker>,
    onAddPainMarker: (PainMarker) -> Unit,
    onClearMarkers: () -> Unit,
) {
    var pendingPick by remember { mutableStateOf<PickedPoint?>(null) }
    var intensity by remember { mutableStateOf(8f) }

    // Immediately show glowing 3D marker right where the user taps (updates color live with slider!)
    val displayMarkers = buildList {
        addAll(painMarkers)
        pendingPick?.let { pick ->
            add(
                PainMarker(
                    id = "__preview__",
                    side = armSide,
                    region = pick.region,
                    x = pick.x,
                    y = pick.y,
                    z = pick.z,
                    elbowAngleDeg = pick.elbowDeg,
                    twistAngleDeg = pick.twistDeg,
                    intensity = intensity.roundToInt(),
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Full-bleed Live Native Google Filament 3D Left / Right Arm (NO WebView!)
        Arm3DFilamentView(
            telemetry = telemetry,
            armSide = armSide,
            painMarkers = displayMarkers,
            isFrozen = isFrozen,
            painModeEnabled = true,
            onPainSpotPicked = { region, x, y, z, elbow, twist ->
                pendingPick = PickedPoint(region, x, y, z, elbow, twist)
            },
            modifier = Modifier.fillMaxSize().padding(bottom = 135.dp),
        )

        // Top floating Liquid Glass Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Live Pain Map",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .liquidGlassSurface(GlassTokens.PillShape, 0.58f)
                            .clickable { onToggleFreeze() }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            if (isFrozen) "Frozen" else "Freeze",
                            color = if (isFrozen) AccentAmber else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.W700,
                        )
                    }
                    if (painMarkers.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .liquidGlassSurface(GlassTokens.PillShape, 0.58f)
                                .clickable { onClearMarkers() }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text("Clear", color = AccentRed, fontSize = 12.sp, fontWeight = FontWeight.W700)
                        }
                    }
                }
            }
            ArmSideSegmentedToggle(selected = armSide, onSelect = onArmSideChange)
        }

        // Bottom muscle label quick-picker chips (matches painted anatomy: BB, B, ECRL, ECRB, ED, BR...)
        if (pendingPick == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 148.dp)
                    .fillMaxWidth()
                    .liquidGlassCard(RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Tap arm or choose muscle label • Drag to rotate • Pinch to zoom",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                )
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(MuscleAtlas.ALL) { m ->
                        Box(
                            modifier = Modifier
                                .clip(GlassTokens.PillShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    pendingPick = PickedPoint(
                                        region = "${m.code} · ${m.fullName}",
                                        x = 0f,
                                        y = 0f,
                                        z = 0f,
                                        elbowDeg = telemetry.elbowAngleDeg,
                                        twistDeg = telemetry.twistAngleDeg,
                                    )
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(m.code, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.W700)
                        }
                    }
                }
            }
        }

        // Bottom sheet modal when user taps a spot on the 3D arm
        pendingPick?.let { pick ->
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 152.dp)
                    .fillMaxWidth()
                    .liquidGlassCard(accentBorder = AccentRed)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(pick.region, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Captured at ${pick.elbowDeg.roundToInt()}° elbow • ${pick.twistDeg.roundToInt()}° twist",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "${intensity.roundToInt()}/10",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.W800,
                        color = if (intensity >= 7f) AccentRed else AccentAmber,
                    )
                }
                Slider(
                    value = intensity,
                    onValueChange = { intensity = it },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(thumbColor = AccentRed, activeTrackColor = AccentRed),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PillButton("Cancel", Icons.Rounded.Close, false, { pendingPick = null }, Modifier.weight(1f))
                    PillButton(
                        text = "Save Spot",
                        icon = Icons.Rounded.Check,
                        filled = true,
                        onClick = {
                            onAddPainMarker(
                                PainMarker(
                                    id = System.currentTimeMillis().toString(),
                                    side = armSide,
                                    region = pick.region,
                                    x = pick.x,
                                    y = pick.y,
                                    z = pick.z,
                                    elbowAngleDeg = pick.elbowDeg,
                                    twistAngleDeg = pick.twistDeg,
                                    intensity = intensity.roundToInt(),
                                )
                            )
                            pendingPick = null
                        },
                        modifier = Modifier.weight(1f),
                        accent = AccentRed,
                    )
                }
            }
        }
    }
}

@Composable
fun ExerciseScreen(
    telemetry: BraceTelemetry,
    connectionMode: ConnectionMode,
    armSide: ArmSide,
    painMarkers: List<PainMarker>,
    repSnapshot: RepSnapshot,
    safeMinDeg: Float,
    safeMaxDeg: Float,
    isActive: Boolean,
    voiceMuted: Boolean,
    coachPhase: String,
    coachInstruction: String,
    onToggleVoiceMute: () -> Unit,
    onOpenPair: () -> Unit,
    onToggleActive: () -> Unit,
    onFinishSession: () -> Unit,
) {
    val isConnected = connectionMode == ConnectionMode.CONNECTED_BLE || connectionMode == ConnectionMode.SIMULATED

    // Gate: Exercise Mode unlocks AFTER the E-Rahab brace is connected!
    if (!isConnected) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassCard(RoundedCornerShape(28.dp), accentBorder = AccentBlue.copy(alpha = 0.4f))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier.size(68.dp).clip(CircleShape).background(AccentBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Bluetooth, null, tint = AccentBlue, modifier = Modifier.size(34.dp))
                }
                Text("Connect Your Brace First", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    "Exercise Mode uses live motion from your E-Rahab hardware (no camera) with voice & on-screen guided coaching.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(GlassTokens.PillShape)
                        .background(AccentBlue)
                        .springClickable { onOpenPair() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Pair E-Rahab Brace", color = Color.White, fontWeight = FontWeight.W800, fontSize = 15.sp)
                }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Live Native Google Filament 3D Arm (Sensor-Only, ZERO Camera, ZERO WebView!)
        Arm3DFilamentView(
            telemetry = telemetry,
            armSide = armSide,
            painMarkers = painMarkers,
            isFrozen = false, // Always show live hardware feed once connected
            painModeEnabled = false,
            onPainSpotPicked = { _, _, _, _, _, _ -> },
            modifier = Modifier.fillMaxSize().padding(bottom = 175.dp),
        )

        // Top Live Exercise HUD + On-Screen Guided Gesture Cue
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Live Exercise", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { onToggleVoiceMute() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (voiceMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = "Voice Coach",
                            tint = if (voiceMuted) Color.White.copy(alpha = 0.5f) else AccentGreen,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .liquidGlassSurface(GlassTokens.PillShape, 0.58f)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "Safe ${safeMinDeg.roundToInt()}°–${safeMaxDeg.roundToInt()}°",
                            fontSize = 11.sp,
                            color = AccentGreen,
                            fontWeight = FontWeight.W700,
                        )
                    }
                }
            }

            // Guided on-screen gesture card while active
            if (isActive) {
                val cueIcon = when (coachPhase) {
                    "UP" -> Icons.Rounded.ArrowUpward
                    "HOLD" -> Icons.Rounded.PauseCircle
                    "DOWN" -> Icons.Rounded.ArrowDownward
                    else -> Icons.Rounded.PlayArrow
                }
                val cueColor = when (coachPhase) {
                    "UP" -> AccentBlue
                    "HOLD" -> AccentAmber
                    "DOWN" -> AccentGreen
                    else -> Color.White
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassCard(RoundedCornerShape(18.dp), accentBorder = cueColor)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(cueColor.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(cueIcon, null, tint = cueColor, modifier = Modifier.size(22.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (coachPhase) {
                                "UP" -> "BEND UP SLOWLY"
                                "HOLD" -> "HOLD STEADY"
                                "DOWN" -> "LOWER SLOWLY"
                                else -> "GET READY"
                            },
                            color = cueColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.W800,
                        )
                        Text(coachInstruction, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.W600)
                    }
                }
            }

            if (repSnapshot.nearPainZone) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassCard(RoundedCornerShape(14.dp), accentBorder = AccentRed)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Warning, null, tint = AccentRed, modifier = Modifier.size(18.dp))
                    Text("Approaching mapped pain angle — slow down", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // Floating Workout Stats Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 152.dp)
                .fillMaxWidth()
                .liquidGlassCard()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.weight(1f).liquidGlassCard(RoundedCornerShape(16.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Reps", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SpringCounterText("${repSnapshot.reps}", fontSize = 18)
                }
                MetricTile("Smooth", "${repSnapshot.smoothnessPct}%", Modifier.weight(1f))
                MetricTile("Form", repSnapshot.lastForm.displayName, Modifier.weight(1.3f))
            }
            ElbowRomRuleBar(
                angleDeg = telemetry.elbowAngleDeg,
                safeMinDeg = safeMinDeg,
                safeMaxDeg = safeMaxDeg,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PillButton(
                    text = if (isActive) "Pause" else "Start",
                    icon = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    filled = true,
                    onClick = onToggleActive,
                    modifier = Modifier.weight(1f),
                    accent = if (isActive) AccentAmber else AccentGreen,
                )
                PillButton(
                    text = "Save Session",
                    icon = Icons.Rounded.Check,
                    filled = false,
                    onClick = onFinishSession,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun HistoryScreen(
    painMarkers: List<PainMarker>,
    sessions: List<ExerciseSessionSummary>,
    onUpdateMarkerIntensity: (id: String, newIntensity: Int) -> Unit,
    onDeleteMarker: (id: String) -> Unit,
) {
    var editingMarker by remember { mutableStateOf<PainMarker?>(null) }
    var editIntensity by remember { mutableStateOf(5f) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("Insights & Pain Spots", style = MaterialTheme.typography.displayLarge, color = Color.White)
                Text(
                    "Drag the recovery graph or tap any pain spot to update.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                RevolutGlowProgressGraph(sessions = sessions)
            }

            item {
                Text("Saved Pain Hotspots (${painMarkers.size})", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            if (painMarkers.isEmpty()) {
                item {
                    Text(
                        "No pain spots pinned yet. Open Pain Map, tap the sore area, and save it.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                items(painMarkers, key = { it.id }) { m ->
                    val badgeCol = when {
                        m.intensity >= 7 -> AccentRed
                        m.intensity >= 4 -> AccentAmber
                        else -> AccentGreen
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassCard(accentBorder = badgeCol.copy(alpha = 0.4f))
                            .springClickable {
                                editingMarker = m
                                editIntensity = m.intensity.toFloat()
                            }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.region} (${m.side.label})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                "Angle ${m.elbowAngleDeg.roundToInt()}° • Twist ${m.twistAngleDeg.roundToInt()}° • Tap to edit",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "${m.intensity}/10",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.W800,
                            color = badgeCol,
                        )
                    }
                }
            }

            item {
                Text("Workout Log", style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(top = 8.dp))
            }
            if (sessions.isEmpty()) {
                item {
                    Text(
                        "No sessions saved yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                items(sessions) { s -> SessionRow(s) }
            }
        }

        // Edit / Resolve Pain Spot modal when user taps any saved spot
        editingMarker?.let { target ->
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable { editingMarker = null },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth()
                        .liquidGlassCard(RoundedCornerShape(24.dp), accentBorder = AccentBlue)
                        .clickable(enabled = false) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Update Pain Level", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        "${target.region} • ${target.elbowAngleDeg.roundToInt()}° elbow",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Current Pain", color = Color.White, fontSize = 14.sp)
                        Text(
                            "${editIntensity.roundToInt()}/10",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.W800,
                            color = when {
                                editIntensity >= 7f -> AccentRed
                                editIntensity >= 4f -> AccentAmber
                                else -> AccentGreen
                            },
                        )
                    }
                    Slider(
                        value = editIntensity,
                        onValueChange = { editIntensity = it },
                        valueRange = 1f..10f,
                        steps = 8,
                        colors = SliderDefaults.colors(thumbColor = AccentBlue, activeTrackColor = AccentBlue),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PillButton(
                            text = "Resolved / Delete",
                            icon = Icons.Rounded.Delete,
                            filled = false,
                            onClick = {
                                onDeleteMarker(target.id)
                                editingMarker = null
                            },
                            modifier = Modifier.weight(1f),
                        )
                        PillButton(
                            text = "Save Update",
                            icon = Icons.Rounded.Check,
                            filled = true,
                            onClick = {
                                onUpdateMarkerIntensity(target.id, editIntensity.roundToInt())
                                editingMarker = null
                            },
                            modifier = Modifier.weight(1f),
                            accent = AccentGreen,
                        )
                    }
                }
            }
        }
    }
}

private data class PickedPoint(
    val region: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val elbowDeg: Float,
    val twistDeg: Float,
)

@Composable
private fun ArmSideSegmentedToggle(selected: ArmSide, onSelect: (ArmSide) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .liquidGlassSurface(GlassTokens.PillShape, opacity = 0.56f, elevated = false)
            .padding(4.dp),
    ) {
        ArmSide.entries.forEach { side ->
            val active = side == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(GlassTokens.PillShape)
                    .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelect(side) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    side.label,
                    color = if (active) Color.White else Color.White.copy(alpha = 0.6f),
                    fontWeight = if (active) FontWeight.W700 else FontWeight.W500,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun StatusChip(connectionMode: ConnectionMode) {
    val (label, col) = when (connectionMode) {
        ConnectionMode.CONNECTED_BLE -> "BLE Live" to AccentGreen
        ConnectionMode.SCANNING -> "Pairing…" to AccentBlue
        ConnectionMode.SIMULATED -> "Sim Mode" to AccentBlue
        ConnectionMode.DISCONNECTED -> "Offline" to AccentRed
    }
    Row(
        modifier = Modifier
            .liquidGlassSurface(GlassTokens.PillShape, 0.55f, elevated = false)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(col))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.W700, color = Color.White)
    }
}

@Composable
private fun ActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .liquidGlassCard(accentBorder = accent)
            .springClickable { onClick() }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
        Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.liquidGlassCard(RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.W700, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun SessionRow(s: ExerciseSessionSummary) {
    Row(
        modifier = Modifier.fillMaxWidth().liquidGlassCard(RoundedCornerShape(18.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text("${s.side.label}  •  ${s.reps} reps", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                "Max ROM ${s.maxRomDeg.roundToInt()}°  •  Smooth ${s.smoothnessPct}%  •  ${s.dominantForm.displayName}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .clip(GlassTokens.PillShape)
                .background(
                    when (s.dominantForm) {
                        FormQuality.GOOD -> AccentGreen.copy(alpha = 0.18f)
                        FormQuality.OVEREXTENSION, FormQuality.JERKY_PAIN -> AccentRed.copy(alpha = 0.18f)
                        else -> AccentAmber.copy(alpha = 0.18f)
                    }
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                s.dominantForm.displayName,
                fontSize = 11.sp,
                fontWeight = FontWeight.W700,
                color = when (s.dominantForm) {
                    FormQuality.GOOD -> AccentGreen
                    FormQuality.OVEREXTENSION, FormQuality.JERKY_PAIN -> AccentRed
                    else -> AccentAmber
                },
            )
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color.White,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(GlassTokens.PillShape)
            .background(if (filled) accent else Color.White.copy(alpha = 0.10f))
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            null,
            tint = if (filled && accent == Color.White) Color.Black else Color.White,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            color = if (filled && accent == Color.White) Color.Black else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.W700,
        )
    }
}
