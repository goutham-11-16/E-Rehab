package com.rehabbrace.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.filament.utils.Utils
import com.rehabbrace.app.ble.BraceBleManager
import com.rehabbrace.app.exercise.RepSnapshot
import com.rehabbrace.app.exercise.RepTracker
import com.rehabbrace.app.exercise.VoiceCoach
import com.rehabbrace.app.model.*
import com.rehabbrace.app.theme.AccentBlue
import com.rehabbrace.app.theme.RehabBraceTheme
import com.rehabbrace.app.theme.liquidGlassCard
import com.rehabbrace.app.ui.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private lateinit var bleManager: BraceBleManager
    private lateinit var voiceCoach: VoiceCoach

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try { Utils.init() } catch (t: Throwable) {
            Log.e("E-Rahab", "Filament Utils.init() failed", t)
        }
        enableEdgeToEdge()
        bleManager = BraceBleManager(applicationContext)
        voiceCoach = VoiceCoach(applicationContext)

        setContent {
            RehabBraceTheme(darkTheme = true) {
                RehabBraceApp(bleManager, voiceCoach)
            }
        }
    }

    override fun onDestroy() {
        voiceCoach.release()
        bleManager.release()
        super.onDestroy()
    }
}

@Composable
private fun RehabBraceApp(bleManager: BraceBleManager, voiceCoach: VoiceCoach) {
    val context = LocalContext.current
    var userProfile by remember { mutableStateOf(ProfileStore.load(context)) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showPairingSheet by remember { mutableStateOf(false) }

    if (!userProfile.isSignedUp) {
        ProfileFormScreen(
            initialProfile = userProfile,
            isOnboarding = true,
            onSave = { saved ->
                ProfileStore.save(context, saved)
                userProfile = saved
            },
        )
        return
    }

    if (showEditProfile) {
        ProfileFormScreen(
            initialProfile = userProfile,
            isOnboarding = false,
            onSave = { saved ->
                ProfileStore.save(context, saved)
                userProfile = saved
                showEditProfile = false
            },
            onDismiss = { showEditProfile = false },
        )
        return
    }

    val telemetry by bleManager.telemetry.collectAsState()
    val connectionMode by bleManager.connectionMode.collectAsState()
    val deviceName by bleManager.deviceName.collectAsState()
    val statusMessage by bleManager.statusMessage.collectAsState()
    val isFrozen by bleManager.isFrozen.collectAsState()

    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var armSide by remember(userProfile.affectedArm) { mutableStateOf(userProfile.affectedArm) }
    var exerciseActive by remember { mutableStateOf(false) }
    var voiceMuted by remember { mutableStateOf(false) }

    var coachPhase by remember { mutableStateOf("READY") }
    var coachInstruction by remember { mutableStateOf("Tap Start to begin guided reps") }

    val safeMinDeg = userProfile.safeMinDeg
    val safeMaxDeg = userProfile.safeMaxDeg
    val personalizedTips = remember(userProfile) { ExerciseTipEngine.generateTips(userProfile) }

    val painMarkers = remember {
        mutableStateListOf<PainMarker>().apply { addAll(PainMarkerStore.load(context)) }
    }
    val sessions = remember { mutableStateListOf<ExerciseSessionSummary>() }

    val repTracker = remember { RepTracker() }
    var repSnapshot by remember { mutableStateOf(RepSnapshot()) }

    LaunchedEffect(voiceMuted) {
        voiceCoach.muted = voiceMuted
        if (voiceMuted) voiceCoach.stop()
    }

    // Auto-dismiss top notification pill after 3 seconds
    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(3000L)
            bleManager.clearStatusMessage()
        }
    }

    // Guided Voice + On-Screen Gesture Coaching Loop while Exercise is active
    LaunchedEffect(exerciseActive, safeMinDeg, safeMaxDeg) {
        if (!exerciseActive) {
            coachPhase = "READY"
            coachInstruction = "Tap Start to begin guided reps"
            voiceCoach.stop()
            return@LaunchedEffect
        }
        val targetDeg = (safeMaxDeg - 10f).toInt()
        voiceCoach.speak("Starting guided elbow exercise. Keep your breathing steady.")
        delay(2200L)
        while (exerciseActive) {
            coachPhase = "UP"
            coachInstruction = "Slowly bend your elbow up to $targetDeg°"
            voiceCoach.speak("Slowly bend your elbow up to $targetDeg degrees.")
            delay(3200L)

            coachPhase = "HOLD"
            coachInstruction = "Hold steady and breathe out calmly"
            voiceCoach.speak("Hold steady.")
            delay(2000L)

            coachPhase = "DOWN"
            coachInstruction = "Lower gently back toward ${safeMinDeg.toInt()}°"
            voiceCoach.speak("Now slowly lower your arm back down.")
            delay(3200L)
        }
    }

    LaunchedEffect(telemetry, exerciseActive, safeMinDeg, safeMaxDeg) {
        if (exerciseActive) {
            repSnapshot = repTracker.update(telemetry, safeMinDeg, safeMaxDeg, painMarkers)
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            bleManager.startBleScanAndPair()
        }
    }

    val startScanWithPerms: () -> Unit = {
        try {
            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            btPermissionLauncher.launch(perms)
        } catch (t: Throwable) {
            Log.e("E-Rahab", "Permission launcher failed", t)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
            label = "tabTransition",
        ) { tab ->
            when (tab) {
                AppTab.HOME -> HomeScreen(
                    userProfile = userProfile,
                    tips = personalizedTips,
                    telemetry = telemetry,
                    connectionMode = connectionMode,
                    deviceName = deviceName,
                    armSide = armSide,
                    onArmSideChange = { armSide = it },
                    painMarkers = painMarkers,
                    sessions = sessions,
                    onStartPainMap = { selectedTab = AppTab.PAIN_MAP },
                    onStartExercise = { selectedTab = AppTab.EXERCISE },
                    onPairClick = { showPairingSheet = true },
                    onCalibrateClick = { bleManager.calibrateZero() },
                    onToggleDemo = {
                        if (connectionMode == ConnectionMode.SIMULATED) {
                            bleManager.disconnect()
                        } else {
                            bleManager.startSimulator()
                        }
                    },
                    onOpenProfile = { showEditProfile = true },
                )

                AppTab.PAIN_MAP -> PainMapScreen(
                    telemetry = telemetry,
                    armSide = armSide,
                    onArmSideChange = { armSide = it },
                    isFrozen = isFrozen,
                    onToggleFreeze = { bleManager.toggleFreeze() },
                    painMarkers = painMarkers,
                    onAddPainMarker = {
                        painMarkers.add(0, it)
                        PainMarkerStore.saveAll(context, painMarkers)
                    },
                    onClearMarkers = {
                        painMarkers.clear()
                        PainMarkerStore.saveAll(context, painMarkers)
                    },
                )

                AppTab.EXERCISE -> ExerciseScreen(
                    telemetry = telemetry,
                    connectionMode = connectionMode,
                    armSide = armSide,
                    painMarkers = painMarkers,
                    repSnapshot = repSnapshot,
                    safeMinDeg = safeMinDeg,
                    safeMaxDeg = safeMaxDeg,
                    isActive = exerciseActive,
                    voiceMuted = voiceMuted,
                    coachPhase = coachPhase,
                    coachInstruction = coachInstruction,
                    onToggleVoiceMute = { voiceMuted = !voiceMuted },
                    onOpenPair = { showPairingSheet = true },
                    onToggleActive = { exerciseActive = !exerciseActive },
                    onFinishSession = {
                        exerciseActive = false
                        if (repSnapshot.reps > 0) {
                            sessions.add(
                                0,
                                ExerciseSessionSummary(
                                    id = System.currentTimeMillis().toString(),
                                    side = armSide,
                                    reps = repSnapshot.reps,
                                    maxRomDeg = repSnapshot.currentMaxDeg,
                                    minAngleDeg = repSnapshot.currentMinDeg,
                                    avgTempoSec = repSnapshot.avgTempoSec,
                                    smoothnessPct = repSnapshot.smoothnessPct,
                                    painAlerts = repSnapshot.painAlerts,
                                    dominantForm = repSnapshot.lastForm,
                                )
                            )
                        }
                        repTracker.reset()
                        repSnapshot = RepSnapshot()
                        selectedTab = AppTab.HISTORY
                    },
                )

                AppTab.HISTORY -> HistoryScreen(
                    painMarkers = painMarkers,
                    sessions = sessions,
                    onUpdateMarkerIntensity = { id, newIntensity ->
                        val idx = painMarkers.indexOfFirst { it.id == id }
                        if (idx >= 0) {
                            painMarkers[idx] = painMarkers[idx].copy(intensity = newIntensity)
                            PainMarkerStore.saveAll(context, painMarkers)
                        }
                    },
                    onDeleteMarker = { id ->
                        painMarkers.removeAll { it.id == id }
                        PainMarkerStore.saveAll(context, painMarkers)
                    },
                )
            }
        }

        statusMessage?.let { msg ->
            if (!showPairingSheet) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .liquidGlassCard(RoundedCornerShape(16.dp), accentBorder = AccentBlue)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.W600, modifier = Modifier.weight(1f, fill = false))
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp).clickable { bleManager.clearStatusMessage() },
                    )
                }
            }
        }

        GlassNavBar(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            telemetry = telemetry,
            connectionMode = connectionMode,
            deviceName = deviceName,
            isFrozen = isFrozen,
            onToggleFreeze = { bleManager.toggleFreeze() },
            onQuickPair = { showPairingSheet = true },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        if (showPairingSheet) {
            PairingSheetOverlay(
                connectionMode = connectionMode,
                deviceName = deviceName,
                statusMessage = statusMessage,
                onScanAndPair = startScanWithPerms,
                onTryDemo = { bleManager.startSimulator() },
                onDisconnect = {
                    exerciseActive = false
                    bleManager.disconnect()
                },
                onClose = { showPairingSheet = false },
            )
        }
    }
}
