package com.rehabbrace.app.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import com.rehabbrace.app.model.BraceTelemetry
import com.rehabbrace.app.model.ConnectionMode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * BLE 5.0 GATT Client for RehabBrace ESP32-C3 SuperMini.
 * - Filters strictly by our custom Service UUID for 1-tap pairing.
 * - Requests CONNECTION_PRIORITY_HIGH (7.5–15 ms interval) for live 3D feel.
 * - Includes a realistic dual-IMU Simulator mode so every screen works before hardware arrives.
 */
class BraceBleManager(private val context: Context) {

    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
        val TELEMETRY_UUID: UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
        val COMMAND_UUID: UUID = UUID.fromString("1c95d5e3-d8f7-413a-bf3d-7a2e5d7be87e")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = btManager?.adapter

    private val _connectionMode = MutableStateFlow(ConnectionMode.SIMULATED)
    val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

    private val _deviceName = MutableStateFlow("E-Rahab Sim")
    val deviceName: StateFlow<String> = _deviceName.asStateFlow()

    private val _telemetry = MutableStateFlow(BraceTelemetry())
    val telemetry: StateFlow<BraceTelemetry> = _telemetry.asStateFlow()

    private val _isFrozen = MutableStateFlow(false)
    val isFrozen: StateFlow<Boolean> = _isFrozen.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var commandChar: BluetoothGattCharacteristic? = null
    private var simJob: Job? = null
    private var zeroOffsetDeg: Float = 0f

    init {
        startSimulator()
    }

    fun startSimulator() {
        stopBleInternal()
        simJob?.cancel()
        _connectionMode.value = ConnectionMode.SIMULATED
        _deviceName.value = "E-Rahab Sim"
        simJob = scope.launch {
            var t = 0.0
            var prevAngle = 30f
            while (isActive) {
                if (!_isFrozen.value) {
                    // Smooth realistic rehab flexion-extension cycle (10°..122°)
                    val wave = (sin(t * 1.45) * 0.5 + 0.5)
                    val targetAngle = (10f + wave * 112f).toFloat()
                    val upperPitch = (6f + sin(t * 0.45) * 5f).toFloat()
                    val twist = (sin(t * 0.85) * 18f).toFloat()
                    val elbow = (targetAngle - zeroOffsetDeg).coerceIn(-10f, 145f)
                    val vel = (elbow - prevAngle) / 0.02f
                    prevAngle = elbow
                    val alert = when {
                        elbow > 128f || elbow < 0f -> 2
                        abs(vel) > 135f -> 3
                        else -> 0
                    }
                    _telemetry.value = BraceTelemetry(
                        upperPitchDeg = upperPitch,
                        upperRollDeg = (cos(t * 0.5) * 3f).toFloat(),
                        forearmPitchDeg = upperPitch + elbow,
                        forearmRollDeg = twist,
                        elbowAngleDeg = elbow,
                        twistAngleDeg = twist,
                        angularVelDps = vel,
                        accelMagG = 1.0f + (abs(vel) / 420f),
                        painButtonPressed = false,
                        alertFlag = alert,
                        batteryPct = 88,
                        timestampMs = System.currentTimeMillis(),
                    )
                    t += 0.02
                }
                delay(20L) // 50 Hz stream matching ESP32-C3 target rate
            }
        }
    }

    fun toggleFreeze() {
        _isFrozen.value = !_isFrozen.value
    }

    fun setFrozen(frozen: Boolean) {
        _isFrozen.value = frozen
    }

    fun calibrateZero() {
        zeroOffsetDeg = 0f
        if (_connectionMode.value == ConnectionMode.CONNECTED_BLE) {
            sendCommand("CALIBRATE")
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleScanAndPair() {
        val bt = adapter ?: run {
            startSimulator()
            return
        }
        if (!bt.isEnabled) {
            startSimulator()
            return
        }
        simJob?.cancel()
        _connectionMode.value = ConnectionMode.SCANNING
        _deviceName.value = "Searching E-Rahab…"

        val scanner = bt.bluetoothLeScanner ?: run {
            startSimulator()
            return
        }
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                scanner.stopScan(this)
                _deviceName.value = result.device.name ?: "E-Rahab"
                connectGatt(result.device)
            }

            override fun onScanFailed(errorCode: Int) {
                startSimulator()
            }
        }

        try {
            scanner.startScan(listOf(filter), settings, callback)
            scope.launch {
                delay(8000L)
                if (_connectionMode.value == ConnectionMode.SCANNING) {
                    try { scanner.stopScan(callback) } catch (_: Exception) {}
                    startSimulator()
                }
            }
        } catch (_: SecurityException) {
            startSimulator()
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectGatt(device: BluetoothDevice) {
        gatt = device.connectGatt(context, true, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                    g.discoverServices()
                    _connectionMode.value = ConnectionMode.CONNECTED_BLE
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    _connectionMode.value = ConnectionMode.DISCONNECTED
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val svc = g.getService(SERVICE_UUID) ?: return
                commandChar = svc.getCharacteristic(COMMAND_UUID)
                val tele = svc.getCharacteristic(TELEMETRY_UUID) ?: return
                g.setCharacteristicNotification(tele, true)
                tele.getDescriptor(CCCD_UUID)?.let { desc ->
                    @Suppress("DEPRECATION")
                    desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(desc)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
                if (c.uuid == TELEMETRY_UUID && !_isFrozen.value) {
                    @Suppress("DEPRECATION")
                    parseTelemetryBytes(c.value)?.let { _telemetry.value = it }
                }
            }
        }, BluetoothDevice.TRANSPORT_LE)
    }

    /** Compact 20-byte little-endian binary packet for ultra-low BLE latency. */
    private fun parseTelemetryBytes(bytes: ByteArray): BraceTelemetry? {
        if (bytes.size < 20) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val uPitch = buf.short / 10f
        val uRoll = buf.short / 10f
        val fPitch = buf.short / 10f
        val fRoll = buf.short / 10f
        val elbow = buf.short / 10f
        val twist = buf.short / 10f
        val angVel = buf.short / 10f
        val accelG = buf.short / 100f
        val flags = buf.get().toInt() and 0xFF
        val batt = buf.get().toInt() and 0xFF
        return BraceTelemetry(
            upperPitchDeg = uPitch,
            upperRollDeg = uRoll,
            forearmPitchDeg = fPitch,
            forearmRollDeg = fRoll,
            elbowAngleDeg = elbow,
            twistAngleDeg = twist,
            angularVelDps = angVel,
            accelMagG = accelG,
            painButtonPressed = (flags and 0x01) != 0,
            alertFlag = (flags shr 1) and 0x03,
            batteryPct = batt.coerceIn(0, 100),
            timestampMs = System.currentTimeMillis(),
        )
    }

    @SuppressLint("MissingPermission")
    fun sendCommand(cmd: String) {
        val c = commandChar ?: return
        val g = gatt ?: return
        try {
            @Suppress("DEPRECATION")
            c.value = cmd.toByteArray(Charsets.UTF_8)
            @Suppress("DEPRECATION")
            g.writeCharacteristic(c)
        } catch (_: Exception) {}
    }

    @SuppressLint("MissingPermission")
    private fun stopBleInternal() {
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Exception) {}
        gatt = null
        commandChar = null
    }

    fun release() {
        simJob?.cancel()
        stopBleInternal()
        scope.cancel()
    }
}
