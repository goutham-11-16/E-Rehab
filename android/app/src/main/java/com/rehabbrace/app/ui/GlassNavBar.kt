package com.rehabbrace.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rehabbrace.app.model.BraceTelemetry
import com.rehabbrace.app.model.ConnectionMode
import com.rehabbrace.app.theme.*

enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    PAIN_MAP("Pain Map", Icons.Rounded.TouchApp),
    EXERCISE("Exercise", Icons.Rounded.FitnessCenter),
    HISTORY("History", Icons.Rounded.Insights),
}

/**
 * Exact BitChord iOS-26 Liquid Glass Navigation Bar structure:
 * 1. Floating Live Brace Mini-Pill (mirrors BitChord's GlassNowPlaying)
 * 2. Floating Pill Tab Bar + separate circular Quick-Pair / Calibrate action button
 */
@Composable
fun GlassNavBar(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    telemetry: BraceTelemetry,
    connectionMode: ConnectionMode,
    deviceName: String,
    isFrozen: Boolean,
    onToggleFreeze: () -> Unit,
    onQuickPair: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = glassContentColor()
    val indicatorColor = glassIndicatorColor()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Live Brace Mini-Pill (mirrors BitChord GlassNowPlaying)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .liquidGlassSurface(shape = GlassTokens.PillShape, opacity = 0.66f)
                .clickable { onTabSelected(AppTab.PAIN_MAP) }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val dotColor = when {
                isFrozen -> AccentAmber
                telemetry.alertFlag >= 2 -> AccentRed
                connectionMode == ConnectionMode.CONNECTED_BLE -> AccentGreen
                connectionMode == ConnectionMode.SIMULATED -> AccentBlue
                else -> Color(0xFF8E8E93)
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFrozen) "Angle Frozen • Ready to Pin" else deviceName,
                    color = contentColor,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${telemetry.elbowAngleDeg.toInt()}° elbow  •  ${telemetry.batteryPct}% battery",
                    color = contentColor.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable { onToggleFreeze() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isFrozen) "Resume" else "Freeze",
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // 2. Floating Tab Pill + Standalone Circular Action Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .liquidGlassSurface(shape = GlassTokens.PillShape, opacity = 0.62f)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val pillScale by animateFloatAsState(
                        targetValue = if (selected) 1f else 0.94f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "tabScale",
                    )
                    val bg by animateColorAsState(
                        targetValue = if (selected) indicatorColor else Color.Transparent,
                        label = "tabBg",
                    )
                    val tint = if (selected) contentColor else contentColor.copy(alpha = 0.60f)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .scale(pillScale)
                            .clip(GlassTokens.PillShape)
                            .background(bg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onTabSelected(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.W700 else FontWeight.W500,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Separate Circular Floating Action Button (mirrors BitChord Search circle)
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .liquidGlassSurface(shape = CircleShape, opacity = 0.68f)
                    .clickable { onQuickPair() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (connectionMode) {
                        ConnectionMode.CONNECTED_BLE -> Icons.Rounded.BluetoothConnected
                        ConnectionMode.SCANNING -> Icons.Rounded.BluetoothSearching
                        else -> Icons.Rounded.Bluetooth
                    },
                    contentDescription = "Pair Brace",
                    tint = when (connectionMode) {
                        ConnectionMode.CONNECTED_BLE -> AccentGreen
                        ConnectionMode.SCANNING -> AccentBlue
                        else -> contentColor
                    },
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}
