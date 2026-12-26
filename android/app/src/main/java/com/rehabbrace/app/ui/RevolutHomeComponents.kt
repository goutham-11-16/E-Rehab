package com.rehabbrace.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rehabbrace.app.model.ExerciseSessionSummary
import com.rehabbrace.app.model.UserProfile
import com.rehabbrace.app.theme.*
import kotlin.math.roundToInt

/**
 * Revolut-inspired UI Components (OpenUI ref: 2061880496):
 *  1. 3D Flip Hero Card with diagonal metallic sheen (front: live brace/ROM; back: health profile)
 *  2. Scrub-draggable Glowing Progress Line Graph (Shots 1667894422)
 *  3. Pulsing Coachmark Highlight Border guiding next action (Shots 1966373018)
 */

@Composable
fun Modifier.revolutPulseBorder(
    active: Boolean,
    color: Color = AccentBlue,
    cornerRadius: Int = 22,
): Modifier {
    if (!active) return this
    val inf = rememberInfiniteTransition(label = "coachPulse")
    val alpha by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseBorderAlpha",
    )
    return this.border(
        width = 1.4.dp,
        color = color.copy(alpha = alpha),
        shape = RoundedCornerShape(cornerRadius.dp),
    )
}

@Composable
fun RevolutFlipHeroCard(
    profile: UserProfile,
    deviceName: String,
    angleDeg: Float,
    batteryPct: Int,
    onEditProfile: () -> Unit,
    frontActions: @Composable ColumnScope.() -> Unit,
) {
    var flipped by remember { mutableStateOf(false) }
    val rotY by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "cardFlip",
    )

    // Subtle animated diagonal sheen sweep across metallic dark card
    val sheen = rememberInfiniteTransition(label = "sheen")
    val sheenShift by sheen.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sheenShift",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotY
                cameraDistance = 14f * density
            }
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF19171A), Color(0xFF0D0E12), Color(0xFF1C1E26)),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 500f),
                )
            )
            .border(
                width = 0.8.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.06f),
                        AccentBlue.copy(alpha = 0.24f),
                    ),
                    start = Offset(sheenShift * 600f, 0f),
                    end = Offset(sheenShift * 600f + 400f, 400f),
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .clickable { flipped = !flipped }
            .padding(18.dp),
    ) {
        if (rotY <= 90f) {
            // FRONT FACE: Live Brace & Radial ROM Gauge
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(deviceName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "${profile.affectedArm.label}  •  Battery $batteryPct%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Flip, null, tint = AccentBlue, modifier = Modifier.size(12.dp))
                            Text("Tap card to flip for health summary", fontSize = 10.sp, color = AccentBlue)
                        }
                    }
                    ElbowRadialGauge(
                        angleDeg = angleDeg,
                        safeMinDeg = profile.safeMinDeg,
                        safeMaxDeg = profile.safeMaxDeg,
                        size = 102.dp,
                    )
                }
                ElbowRomRuleBar(angleDeg = angleDeg, safeMinDeg = profile.safeMinDeg, safeMaxDeg = profile.safeMaxDeg)
                frontActions()
            }
        } else {
            // BACK FACE: Hospital Health Summary (un-mirrored!)
            Column(
                modifier = Modifier.graphicsLayer { rotationY = 180f },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(profile.name.ifBlank { "Patient Profile" }, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Row(
                        modifier = Modifier
                            .clip(GlassTokens.PillShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { onEditProfile() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Edit, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("Edit", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.W700)
                    }
                }
                Text(profile.condition.label, color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.W600)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ProfileMiniStat("Age", "${profile.age} yrs", Modifier.weight(1f))
                    ProfileMiniStat("Weight", "${profile.weightKg.toInt()} kg", Modifier.weight(1f))
                    ProfileMiniStat("BP", "${profile.bpSystolic}/${profile.bpDiastolic}", Modifier.weight(1.2f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ProfileMiniStat("Safe ROM", "${profile.safeMinDeg.toInt()}°–${profile.safeMaxDeg.toInt()}°", Modifier.weight(1f))
                    ProfileMiniStat("Pain Base", "${profile.painBaseline}/10", Modifier.weight(1f))
                }
                Text(
                    "Precautions: ${buildString {
                        if (profile.hasDiabetes) append("Diabetes  ")
                        if (profile.hasHeartCondition) append("Cardiac  ")
                        if (!profile.hasDiabetes && !profile.hasHeartCondition) append("None listed")
                    }}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun ProfileMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.W700, color = Color.White)
    }
}

/**
 * Revolut Graph Glow Drag Interaction (Shots 1667894422):
 * Real ROM session points only. Drag horizontally across the graph to glide
 * a vertical indicator line + glowing dot; shifts green on improvement, red on dip.
 */
@Composable
fun RevolutGlowProgressGraph(
    sessions: List<ExerciseSessionSummary>,
    modifier: Modifier = Modifier,
) {
    val chronological = remember(sessions.size) { sessions.reversed() }
    val values = remember(chronological) { chronological.map { it.maxRomDeg } }
    var selectedIdx by remember(values.size) { mutableStateOf((values.size - 1).coerceAtLeast(0)) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassCard(RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (values.isEmpty()) {
            Text("Recovery ROM Graph", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(
                "Complete your first exercise session to unlock your interactive progress curve.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
            return@Column
        }

        val currentVal = values.getOrElse(selectedIdx) { values.last() }
        val delta = if (selectedIdx > 0) currentVal - values[selectedIdx - 1] else 0f
        val accent = if (delta < -2f) AccentRed else AccentGreen

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                Text("Max ROM Progress", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SpringCounterText("${currentVal.roundToInt()}°", color = accent, fontSize = 28)
            }
            Text(
                if (delta >= 0f) "+${delta.roundToInt()}° vs prev" else "${delta.roundToInt()}° vs prev",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.W700,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .pointerInput(values.size) {
                    detectHorizontalDragGestures { change, _ ->
                        if (values.size > 1) {
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            selectedIdx = (frac * (values.size - 1)).roundToInt()
                        }
                    }
                }
                .pointerInput(values.size) {
                    detectTapGestures { offset ->
                        if (values.size > 1) {
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            selectedIdx = (frac * (values.size - 1)).roundToInt()
                        }
                    }
                },
        ) {
            val minV = (values.minOrNull() ?: 0f) - 10f
            val maxV = (values.maxOrNull() ?: 130f) + 10f
            val span = (maxV - minV).coerceAtLeast(10f)
            val padY = 14.dp.toPx()
            val h = size.height - padY * 2

            val pts = values.mapIndexed { i, v ->
                val x = if (values.size == 1) size.width / 2f else (i.toFloat() / (values.size - 1)) * size.width
                val y = padY + h * (1f - (v - minV) / span)
                Offset(x, y)
            }

            if (pts.size > 1) {
                val path = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) {
                        val cx = (pts[i - 1].x + pts[i].x) / 2f
                        cubicTo(cx, pts[i - 1].y, cx, pts[i].y, pts[i].x, pts[i].y)
                    }
                }
                drawPath(path, color = accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }

            val active = pts.getOrElse(selectedIdx) { pts.last() }
            // Vertical tracking indicator line
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(active.x, 0f),
                end = Offset(active.x, size.height),
                strokeWidth = 1.dp.toPx(),
            )
            // Soft radial glow + crisp dot
            drawCircle(color = accent.copy(alpha = 0.32f), radius = 14.dp.toPx(), center = active)
            drawCircle(color = accent, radius = 5.5.dp.toPx(), center = active)
            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = active)
        }

        Text(
            "Session ${selectedIdx + 1} of ${values.size}  •  Drag across graph to inspect",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
