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
                Column {
                    Text(
                        "E-Rahab",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        "Camera-free smart elbow recovery",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(connectionMode = connectionMode)
            }
        }

        // Arm Side Toggle (Right / Left)
        item {
            ArmSideSegmentedToggle(selected = armSide, onSelect = onArmSideChange)
        }

        // Live Hero Brace Card (BitChord album-card style)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassCard(accentBorder = if (telemetry.alertFlag >= 2) AccentRed else null)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(deviceName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "${armSide.label}  •  Battery ${telemetry.batteryPct}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "${telemetry.elbowAngleDeg.roundToInt()}°",
                        fontSize = 38.sp,
                        fontWeight = FontWeight.W800,
                        color = if (telemetry.alertFlag >= 2) AccentRed else Color.White,
                    )
                }

                // Quick action pills
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PillButton(
                        text = if (connectionMode == ConnectionMode.CONNECTED_BLE) "Paired" else "Pair Brace",
                        icon = Icons.Rounded.Bluetooth,
                        filled = connectionMode != ConnectionMode.CONNECTED_BLE,
                        onClick = onPairClick,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        text = "Calibrate",
                        icon = Icons.Rounded.CenterFocusStrong,
                        filled = false,
                        onClick = onCalibrateClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Primary Workflow Shortcuts
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                ActionCard(
                    title = "Pain Mapping",
                    subtitle = "${painMarkers.size} spots mapped",
                    icon = Icons.Rounded.TouchApp,
                    accent = AccentRed,
                    onClick = onStartPainMap,
                    modifier = Modifier.weight(1f),
                )
                ActionCard(
                    title = "Start Exercise",
                    subtitle = "Sensor-only • 0 camera",
                    icon = Icons.Rounded.FitnessCenter,
                    accent = AccentGreen,
                    onClick = onStartExercise,
                    modifier = Modifier.weight(1f),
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

        // Recent Session Preview
        item {
            Text(
                "Recent Sessions",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        items(sessions.take(3)) { s ->
            SessionRow(s)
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
    var intensity by remember { mutableStateOf(6f) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Full-bleed Live 3D Left / Right Arm
        Arm3DWebView(
            telemetry = telemetry,
            armSide = armSide,
            painMarkers = painMarkers,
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
    armSide: ArmSide,
    painMarkers: List<PainMarker>,
    repSnapshot: RepSnapshot,
    safeMinDeg: Float,
    safeMaxDeg: Float,
    isActive: Boolean,
    onToggleActive: () -> Unit,
    onFinishSession: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Live Sensor-Only 3D Arm (zero camera!)
        Arm3DWebView(
            telemetry = telemetry,
            armSide = armSide,
            painMarkers = painMarkers,
            isFrozen = !isActive,
            painModeEnabled = false,
            onPainSpotPicked = { _, _, _, _, _, _ -> },
            modifier = Modifier.fillMaxSize().padding(bottom = 175.dp),
        )

        // Top Live Exercise HUD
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
                Text("Sensor Exercise", style = MaterialTheme.typography.headlineMedium, color = Color.White)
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
                MetricTile("Reps", "${repSnapshot.reps}", Modifier.weight(1f))
                MetricTile("Smooth", "${repSnapshot.smoothnessPct}%", Modifier.weight(1f))
                MetricTile("Form", repSnapshot.lastForm.displayName, Modifier.weight(1.3f))
            }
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
            Text("Insights & ML", style = MaterialTheme.typography.displayLarge, color = Color.White)
            Text(
                "Trained model: HistGradientBoosting (99.4% val acc)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Text("Mapped Pain Hotspots (${painMarkers.size})", style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        if (painMarkers.isEmpty()) {
            item {
                Text(
                    "No pain spots pinned yet. Open Pain Map, move your arm, and tap the sore spot.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            items(painMarkers) { m ->
                Row(
                    modifier = Modifier.fillMaxWidth().liquidGlassCard().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("${m.region} (${m.side.label})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Angle ${m.elbowAngleDeg.roundToInt()}° • Twist ${m.twistAngleDeg.roundToInt()}°",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "${m.intensity}/10",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.W800,
                        color = if (m.intensity >= 7) AccentRed else AccentAmber,
                    )
                }
            }
        }

        item {
            Text("Workout Log", style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(top = 8.dp))
        }
        items(sessions) { s -> SessionRow(s) }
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
            .clickable { onClick() }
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
