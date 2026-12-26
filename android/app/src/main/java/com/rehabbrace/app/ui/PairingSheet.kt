package com.rehabbrace.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rehabbrace.app.model.ConnectionMode
import com.rehabbrace.app.theme.*

/**
 * Smart, friendly Liquid Glass Pairing Sheet (zero technical jargon).
 * Walks the user through 3 simple steps with a pulsing BLE radar animation.
 */
@Composable
fun PairingSheetOverlay(
    connectionMode: ConnectionMode,
    deviceName: String,
    statusMessage: String?,
    onScanAndPair: () -> Unit,
    onTryDemo: () -> Unit,
    onDisconnect: () -> Unit,
    onClose: () -> Unit,
) {
    val pulse = rememberInfiniteTransition(label = "blePulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringScale",
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ringAlpha",
    )

    val accent = when (connectionMode) {
        ConnectionMode.CONNECTED_BLE -> AccentGreen
        ConnectionMode.SCANNING -> AccentBlue
        ConnectionMode.SIMULATED -> AccentBlue
        ConnectionMode.DISCONNECTED -> Color.White
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable { onClose() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp)
                .liquidGlassCard(RoundedCornerShape(28.dp), accentBorder = accent.copy(alpha = 0.45f))
                .clickable(enabled = false) {}
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Pair E-Rahab Brace", style = MaterialTheme.typography.titleLarge, color = Color.White)
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                }
            }

            // Animated BLE radar emblem
            Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                if (connectionMode == ConnectionMode.SCANNING) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(AccentBlue.copy(alpha = ringAlpha))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when (connectionMode) {
                            ConnectionMode.CONNECTED_BLE -> Icons.Rounded.BluetoothConnected
                            ConnectionMode.SCANNING -> Icons.Rounded.BluetoothSearching
                            else -> Icons.Rounded.Bluetooth
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Text(
                text = when (connectionMode) {
                    ConnectionMode.CONNECTED_BLE -> "Connected to $deviceName"
                    ConnectionMode.SCANNING -> "Looking for your brace nearby…"
                    ConnectionMode.SIMULATED -> "Preview Mode Active"
                    ConnectionMode.DISCONNECTED -> "Ready to Connect"
                },
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.W700,
                textAlign = TextAlign.Center,
            )

            statusMessage?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }

            // 3-step friendly mini guide
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StepLine("1", "Slide the power switch ON your forearm pod")
                StepLine("2", "Keep your phone within 1–2 meters of the brace")
                StepLine("3", "Tap Connect — next time it reconnects automatically")
            }

            if (connectionMode == ConnectionMode.CONNECTED_BLE || connectionMode == ConnectionMode.SIMULATED) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(GlassTokens.PillShape)
                        .background(AccentRed.copy(alpha = 0.22f))
                        .springClickable { onDisconnect() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Disconnect", color = AccentRed, fontWeight = FontWeight.W700)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(GlassTokens.PillShape)
                        .background(AccentBlue)
                        .springClickable { onScanAndPair() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (connectionMode == ConnectionMode.SCANNING) "Scanning…" else "Connect My Brace",
                        color = Color.White,
                        fontWeight = FontWeight.W800,
                        fontSize = 15.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(GlassTokens.PillShape)
                        .background(Color.White.copy(alpha = 0.09f))
                        .springClickable {
                            onTryDemo()
                            onClose()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No hardware yet? Try Demo Preview", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.W600)
                }
            }
        }
    }
}

@Composable
private fun StepLine(num: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(AccentBlue.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(num, color = AccentBlue, fontSize = 11.sp, fontWeight = FontWeight.W800)
        }
        Text(text, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
    }
}
