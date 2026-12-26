package com.rehabbrace.app.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import android.util.Log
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

private const val TAG = "E-RahabBLE"

/**
 * Crash-safe BLE 5.0 GATT Client for E-Rahab ESP32-C3 SuperMini.
 * - Starts DISCONNECTED (zero fake data!).
 * - Safe try/catch around every Android Bluetooth call so missing permissions or BT OFF never crash.
 * - Explicit toggleSimulator() only when user wants to preview live movement without hardware.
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
    private val adapter: BluetoothAdapter? get() = try { btManager?.adapter } catch (_: Throwable) { null }

    private val _connectionMode = MutableStateFlow(ConnectionMode.DISCONNECTED)
    val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

    private val _deviceName = MutableStateFlow("No brace paired")
    val deviceName: StateFlow<String> = _deviceName.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _telemetry = MutableStateFlow(
        BraceTelemetry(
            upperPitchDeg = 0f,
            upperRollDeg = 0f,
            forearmPitchDeg = 0f,
            forearmRollDeg = 0f,
            elbowAngleDeg = 0f,
            twistAngleDeg = 0f,
            angularVelDps = 0f,
            accelMagG = 1.0f,
            batteryPct = 0,
        )
    )
    val telemetry: StateFlow<BraceTelemetry> = _telemetry.asStateFlow()

    private val _isFrozen = MutableStateFlow(false)
    val isFrozen: StateFlow<Boolean> = _isFrozen.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var commandChar: BluetoothGattCharacteristic? = null
    private var simJob: Job? = null
    private var activeScanCallback: ScanCallback? = null

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun startSimulator() {
        stopScanSafe()
        stopBleInternal()
        simJob?.cancel()
        _connectionMode.value = ConnectionMode.SIMULATED
        _deviceName.value = "Preview Mode (No Hardware)"
        _statusMessage.value = "Demo motion active — pair E-Rahab brace for real readings"
        simJob = scope.launch {
            var t = 0.0
            var prevAngle = 30f
            while (isActive) {
                if (!_isFrozen.value) {
                    val wave = sin(t * 1.4) * 0.5 + 0.5
                    val elbow = (10f + wave * 112f).toFloat()
                    val upperPitch = (6f + sin(t * 0.45) * 5f).toFloat()
                    val twist = (sin(t * 0.85) * 20f).toFloat()
                    val vel = (elbow - prevAngle) / 0.02f
                    prevAngle = elbow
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
                        alertFlag = if (elbow > 128f) 2 else if (abs(vel) > 135f) 3 else 0,
                        batteryPct = 100,
                        timestampMs = System.currentTimeMillis(),
                    )
                    t += 0.02
                }
                delay(20L)
            }
        }
    }

    fun disconnect() {
        simJob?.cancel()
        stopScanSafe()
        stopBleInternal()
        _connectionMode.value = ConnectionMode.DISCONNECTED
        _deviceName.value = "No brace paired"
        _telemetry.value = BraceTelemetry(batteryPct = 0, elbowAngleDeg = 0f, forearmPitchDeg = 0f, upperPitchDeg = 0f, twistAngleDeg = 0f)
    }

    fun toggleFreeze() {
        _isFrozen.value = !_isFrozen.value
    }

    fun calibrateZero() {
        if (_connectionMode.value == ConnectionMode.CONNECTED_BLE) {
            sendCommand("CALIBRATE")
            _statusMessage.value = "Calibration command sent to E-Rahab brace"
        } else {
            _statusMessage.value = "Connect your E-Rahab brace first to calibrate"
        }
    }

    @SuppressLint("MissingPermission")
    fun startBleScanAndPair() {
        simJob?.cancel()
        stopScanSafe()

        val bt = adapter
        if (bt == null) {
            _connectionMode.value = ConnectionMode.DISCONNECTED
            _deviceName.value = "Bluetooth unavailable"
            _statusMessage.value = "This device has no Bluetooth adapter."
            return
        }
        val enabled = try { bt.isEnabled } catch (_: Throwable) { false }
        if (!enabled) {
            _connectionMode.value = ConnectionMode.DISCONNECTED
            _deviceName.value = "Bluetooth is OFF"
            _statusMessage.value = "Please turn ON Bluetooth and tap Pair again."
            return
        }
        val scanner = try { bt.bluetoothLeScanner } catch (_: Throwable) { null }
        if (scanner == null) {
            _connectionMode.value = ConnectionMode.DISCONNECTED
            _deviceName.value = "BLE scanner unavailable"
            _statusMessage.value = "Could not access Bluetooth LE scanner."
            return
        }

        _connectionMode.value = ConnectionMode.SCANNING
        _deviceName.value = "Searching E-Rahab…"
        _statusMessage.value = "Turn your E-Rahab brace switch ON to pair…"

        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                try {
                    stopScanSafe()
                    val name = try { result.device.name } catch (_: Throwable) { null } ?: "E-Rahab Brace"
                    _deviceName.value = name
                    _statusMessage.value = "Connecting to $name…"
                    connectGatt(result.device)
                } catch (t: Throwable) {
                    Log.e(TAG, "onScanResult error", t)
                    _connectionMode.value = ConnectionMode.DISCONNECTED
                    _statusMessage.value = "Connection failed. Please retry."
                }
            }

            override fun onScanFailed(errorCode: Int) {
                _connectionMode.value = ConnectionMode.DISCONNECTED
                _deviceName.value = "Scan failed"
                _statusMessage.value = "Bluetooth scan error ($errorCode). Check permissions."
            }
        }
        activeScanCallback = callback

        try {
            scanner.startScan(listOf(filter), settings, callback)
            scope.launch {
                delay(10_000L)
                if (_connectionMode.value == ConnectionMode.SCANNING) {
                    stopScanSafe()
                    _connectionMode.value = ConnectionMode.DISCONNECTED
                    _deviceName.value = "No brace found"
                    _statusMessage.value = "No E-Rahab brace detected nearby. Switch it ON and retry."
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "startScan threw", t)
            activeScanCallback = null
            _connectionMode.value = ConnectionMode.DISCONNECTED
            _deviceName.value = "Permission needed"
            _statusMessage.value = "Allow Bluetooth permissions in Settings to pair."
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScanSafe() {
        val cb = activeScanCallback ?: return
        activeScanCallback = null
        try {
            adapter?.bluetoothLeScanner?.stopScan(cb)
        } catch (_: Throwable) {}
    }

    @SuppressLint("MissingPermission")
    private fun connectGatt(device: BluetoothDevice) {
        try {
            gatt = device.connectGatt(context, true, object : BluetoothGattCallback() {
                override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                    try {
                        if (newState == BluetoothProfile.STATE_CONNECTED) {
                            g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                            g.discoverServices()
                            _connectionMode.value = ConnectionMode.CONNECTED_BLE
                            _statusMessage.value = "Connected to ${_deviceName.value}"
                        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                            _connectionMode.value = ConnectionMode.DISCONNECTED
                            _statusMessage.value = "Brace disconnected"
                        }
                    } catch (t: Throwable) {
                        Log.e(TAG, "onConnectionStateChange error", t)
                    }
                }

                override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                    try {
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
                    } catch (t: Throwable) {
                        Log.e(TAG, "onServicesDiscovered error", t)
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
        } catch (t: Throwable) {
            Log.e(TAG, "connectGatt error", t)
            _connectionMode.value = ConnectionMode.DISCONNECTED
            _statusMessage.value = "Could not connect to brace."
        }
    }

    private fun parseTelemetryBytes(bytes: ByteArray?): BraceTelemetry? {
        if (bytes == null || bytes.size < 20) return null
        return try {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            BraceTelemetry(
                upperPitchDeg = buf.short / 10f,
                upperRollDeg = buf.short / 10f,
                forearmPitchDeg = buf.short / 10f,
                forearmRollDeg = buf.short / 10f,
                elbowAngleDeg = buf.short / 10f,
                twistAngleDeg = buf.short / 10f,
                angularVelDps = buf.short / 10f,
                accelMagG = buf.short / 100f,
                painButtonPressed = (buf.get().toInt() and 0x01) != 0,
                alertFlag = (bytes[18].toInt() shr 1) and 0x03,
                batteryPct = (buf.get().toInt() and 0xFF).coerceIn(0, 100),
                timestampMs = System.currentTimeMillis(),
            )
        } catch (_: Throwable) {
            null
        }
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
        } catch (_: Throwable) {}
    }

    @SuppressLint("MissingPermission")
    private fun stopBleInternal() {
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Throwable) {}
        gatt = null
        commandChar = null
    }

    fun release() {
        simJob?.cancel()
        stopScanSafe()
        stopBleInternal()
        scope.cancel()
    }
}
