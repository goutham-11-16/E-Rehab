package com.rehabbrace.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.rehabbrace.app.ble.BraceBleManager
import com.rehabbrace.app.exercise.RepSnapshot
import com.rehabbrace.app.exercise.RepTracker
import com.rehabbrace.app.model.*
import com.rehabbrace.app.theme.RehabBraceTheme
import com.rehabbrace.app.ui.*

class MainActivity : ComponentActivity() {
    private lateinit var bleManager: BraceBleManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        bleManager = BraceBleManager(applicationContext)

        setContent {
            RehabBraceTheme(darkTheme = true) {
                RehabBraceApp(bleManager)
            }
        }
    }

    override fun onDestroy() {
        bleManager.release()
        super.onDestroy()
    }
}

@Composable
private fun RehabBraceApp(bleManager: BraceBleManager) {
    val telemetry by bleManager.telemetry.collectAsState()
    val connectionMode by bleManager.connectionMode.collectAsState()
    val deviceName by bleManager.deviceName.collectAsState()
    val isFrozen by bleManager.isFrozen.collectAsState()

    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var armSide by remember { mutableStateOf(ArmSide.RIGHT) }
    var exerciseActive by remember { mutableStateOf(false) }
    val safeMinDeg = 5f
    val safeMaxDeg = 130f

    val painMarkers = remember { mutableStateListOf<PainMarker>() }
    val sessions = remember {
        mutableStateListOf(
            ExerciseSessionSummary(
                id = "seed-1",
                side = ArmSide.RIGHT,
                reps = 12,
                maxRomDeg = 114f,
                minAngleDeg = 11f,
                avgTempoSec = 3.5f,
                smoothnessPct = 93,
                painAlerts = 1,
                dominantForm = FormQuality.GOOD,
            )
        )
    }

    val repTracker = remember { RepTracker() }
    var repSnapshot by remember { mutableStateOf(RepSnapshot()) }

    LaunchedEffect(telemetry, exerciseActive) {
        if (exerciseActive) {
            repSnapshot = repTracker.update(telemetry, safeMinDeg, safeMaxDeg, painMarkers)
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) bleManager.startBleScanAndPair()
    }

    val triggerPair: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            )
        } else {
            bleManager.startBleScanAndPair()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when (selectedTab) {
            AppTab.HOME -> HomeScreen(
                telemetry = telemetry,
                connectionMode = connectionMode,
                deviceName = deviceName,
                armSide = armSide,
                onArmSideChange = { armSide = it },
                painMarkers = painMarkers,
                sessions = sessions,
                onStartPainMap = { selectedTab = AppTab.PAIN_MAP },
                onStartExercise = {
                    exerciseActive = true
                    selectedTab = AppTab.EXERCISE
                },
                onPairClick = triggerPair,
                onCalibrateClick = { bleManager.calibrateZero() },
            )

            AppTab.PAIN_MAP -> PainMapScreen(
                telemetry = telemetry,
                armSide = armSide,
                onArmSideChange = { armSide = it },
                isFrozen = isFrozen,
                onToggleFreeze = { bleManager.toggleFreeze() },
                painMarkers = painMarkers,
                onAddPainMarker = { painMarkers.add(0, it) },
                onClearMarkers = { painMarkers.clear() },
            )

            AppTab.EXERCISE -> ExerciseScreen(
                telemetry = telemetry,
                armSide = armSide,
                painMarkers = painMarkers,
                repSnapshot = repSnapshot,
                safeMinDeg = safeMinDeg,
                safeMaxDeg = safeMaxDeg,
                isActive = exerciseActive,
                onToggleActive = { exerciseActive = !exerciseActive },
                onFinishSession = {
                    exerciseActive = false
                    sessions.add(
                        0,
                        ExerciseSessionSummary(
                            id = System.currentTimeMillis().toString(),
                            side = armSide,
                            reps = maxOf(repSnapshot.reps, 1),
                            maxRomDeg = repSnapshot.currentMaxDeg,
                            minAngleDeg = repSnapshot.currentMinDeg,
                            avgTempoSec = repSnapshot.avgTempoSec,
                            smoothnessPct = repSnapshot.smoothnessPct,
                            painAlerts = repSnapshot.painAlerts,
                            dominantForm = repSnapshot.lastForm,
                        )
                    )
                    repTracker.reset()
                    repSnapshot = RepSnapshot()
                    selectedTab = AppTab.HISTORY
                },
            )

            AppTab.HISTORY -> HistoryScreen(
                painMarkers = painMarkers,
                sessions = sessions,
            )
        }

        // Exact BitChord Liquid Glass Floating Bottom Bar overlay
        GlassNavBar(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            telemetry = telemetry,
            connectionMode = connectionMode,
            deviceName = deviceName,
            isFrozen = isFrozen,
            onToggleFreeze = { bleManager.toggleFreeze() },
            onQuickPair = triggerPair,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
