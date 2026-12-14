package dev.caraalink.obd

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import dev.caraalink.diagnostics.DiagnosticLogger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.coroutines.coroutineContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

// ── Data models ───────────────────────────────────────────────────────────────

data class ObdAdapterInfo(
    val name: String,
    val address: String,
    val isSupportedTarget: Boolean = false,
)

enum class ObdConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR, PERMISSION_REQUIRED }

data class VehicleTelemetry(
    val speedKmh: Int? = null,
    val rpmInt: Int? = null,
    val coolantTempC: Int? = null,
    val intakeTempC: Int? = null,
    val throttlePct: Int? = null,
    val engineLoadPct: Int? = null,
    val batteryVoltage: Float? = null,
    val fuelLevelPct: Int? = null,
    val isMockData: Boolean = false,
    val lastUpdatedMs: Long? = null,
)

// ── Manager ───────────────────────────────────────────────────────────────────

/**
 * Bluetooth OBD-II connection manager.
 *
 * Ported from APK ObdConnectionManager — same state flows, same polling loop,
 * same ELM327 AT-command init sequence. Supports Classic Bluetooth (SPP) only;
 * BLE OBD adapters are rare and require a different GATT profile.
 *
 * Usage:
 *   ObdConnectionManager.init(context)
 *   ObdConnectionManager.refreshPairedAdapters(context)
 *   ObdConnectionManager.connect(context, adapter)
 *   ObdConnectionManager.rawTelemetry.collect { ... }
 */
object ObdConnectionManager {

    private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(ObdConnectionStatus.DISCONNECTED)
    val status: StateFlow<ObdConnectionStatus> = _status.asStateFlow()

    private val _discoveredAdapters = MutableStateFlow<List<ObdAdapterInfo>>(emptyList())
    val discoveredAdapters: StateFlow<List<ObdAdapterInfo>> = _discoveredAdapters.asStateFlow()

    private val _connectedAdapter = MutableStateFlow<ObdAdapterInfo?>(null)
    val connectedAdapter: StateFlow<ObdAdapterInfo?> = _connectedAdapter.asStateFlow()

    private val _rawTelemetry = MutableStateFlow(VehicleTelemetry())
    val rawTelemetry: StateFlow<VehicleTelemetry> = _rawTelemetry.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _diagnosticsLog = MutableStateFlow<List<String>>(emptyList())
    val diagnosticsLog: StateFlow<List<String>> = _diagnosticsLog.asStateFlow()

    private var pollingJob: Job? = null
    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private var logger: DiagnosticLogger? = null
    private var appContext: Context? = null

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        logger = DiagnosticLogger(context.applicationContext, "obd")
    }

    fun hasBluetoothPermissions(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31)
            context.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == 0 &&
            context.checkSelfPermission("android.permission.BLUETOOTH_SCAN") == 0
        else
            context.checkSelfPermission("android.permission.BLUETOOTH") == 0

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 31)
            arrayOf("android.permission.BLUETOOTH_CONNECT", "android.permission.BLUETOOTH_SCAN")
        else
            arrayOf("android.permission.BLUETOOTH", "android.permission.BLUETOOTH_ADMIN")

    fun refreshPairedAdapters(context: Context) {
        init(context)
        if (!hasBluetoothPermissions(context)) {
            _status.value = ObdConnectionStatus.PERMISSION_REQUIRED
            _lastError.value = "Bluetooth permission diperlukan"
            return
        }
        val adapter = bluetoothAdapter(context) ?: run {
            _lastError.value = "Bluetooth tidak tersedia"
            return
        }
        if (!adapter.isEnabled) {
            _discoveredAdapters.value = emptyList()
            _lastError.value = "Bluetooth tidak aktif"
            return
        }
        _lastError.value = null
        val bonded = runCatching { adapter.bondedDevices ?: emptySet() }.getOrElse { emptySet() }
        val list = bonded.map { dev ->
            val name = dev.name ?: dev.address
            ObdAdapterInfo(name, dev.address, isPreferredName(name))
        }.sortedByDescending { it.isSupportedTarget }
        _discoveredAdapters.value = list
        log("Ditemukan ${list.size} perangkat Bluetooth berpasangan")
    }

    fun connect(context: Context, adapterInfo: ObdAdapterInfo) {
        init(context)
        if (_status.value == ObdConnectionStatus.CONNECTING) return
        if (!hasBluetoothPermissions(context)) {
            _status.value = ObdConnectionStatus.PERMISSION_REQUIRED
            _lastError.value = "Izin Bluetooth diperlukan"
            return
        }
        val btAdapter = bluetoothAdapter(context) ?: run {
            _status.value = ObdConnectionStatus.ERROR
            _lastError.value = "Bluetooth tidak tersedia"
            return
        }
        if (!btAdapter.isEnabled) {
            _status.value = ObdConnectionStatus.ERROR
            _lastError.value = "Bluetooth tidak aktif"
            return
        }
        val device = runCatching { btAdapter.getRemoteDevice(adapterInfo.address) }.getOrNull() ?: run {
            _status.value = ObdConnectionStatus.ERROR
            _lastError.value = "Adapter ${adapterInfo.address} tidak ditemukan"
            return
        }
        disconnectInternal()
        _lastError.value = null
        _status.value = ObdConnectionStatus.CONNECTING
        log("Menghubungkan ke ${adapterInfo.name}...")
        pollingJob = scope.launch { connectAndPoll(device, adapterInfo) }
    }

    fun disconnect() {
        disconnectInternal()
        _status.value = ObdConnectionStatus.DISCONNECTED
        _connectedAdapter.value = null
        _rawTelemetry.value = VehicleTelemetry()
        log("OBD terputus")
    }

    // ── Internal ──────────────────────────────────────────────────────────────

    private suspend fun connectAndPoll(device: BluetoothDevice, info: ObdAdapterInfo) {
        try {
            val sock = device.createRfcommSocketToServiceRecord(SPP_UUID)
            withContext(Dispatchers.IO) { sock.connect() }
            socket = sock
            input = sock.inputStream
            output = sock.outputStream
            _connectedAdapter.value = info
            _status.value = ObdConnectionStatus.CONNECTED
            log("Terhubung ke ${info.name}")
            initElm327()
            pollLoop()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("Koneksi gagal: ${e.message}")
            _lastError.value = e.message
            _status.value = ObdConnectionStatus.ERROR
            _connectedAdapter.value = null
        } finally {
            runCatching { socket?.close() }
            socket = null; input = null; output = null
        }
    }

    private suspend fun initElm327() {
        for (cmd in listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")) {
            sendRaw("$cmd\r")
            delay(300)
            readResponse(500)
        }
        log("ELM327 init selesai")
    }

    private suspend fun pollLoop() {
        while (coroutineContext.isActive) {
            val speed    = queryIntPid("010D") { parseIntPid(it) }
            val rpm      = queryIntPid("010C") { parseRpmPid(it) }
            val cool     = queryIntPid("0105") { parseIntPid(it, offset = -40) }
            val intake   = queryIntPid("010F") { parseIntPid(it, offset = -40) }
            val throttle = queryIntPid("0111") { parsePercentPid(it) }
            val load     = queryIntPid("0104") { parsePercentPid(it) }
            val fuel     = queryIntPid("012F") { parsePercentPid(it) }
            val volt     = queryFloatPid("ATRV") { parseVoltage(it) }
            _rawTelemetry.value = VehicleTelemetry(
                speedKmh = speed,
                rpmInt = rpm,
                coolantTempC = cool,
                intakeTempC = intake,
                throttlePct = throttle,
                engineLoadPct = load,
                batteryVoltage = volt,
                fuelLevelPct = fuel,
                lastUpdatedMs = System.currentTimeMillis(),
            )
            delay(1000)
        }
    }

    private suspend fun queryIntPid(pid: String, parse: (String) -> Int?): Int? {
        return try {
            sendRaw("$pid\r")
            val resp = readResponse(1500) ?: return null
            parse(resp)
        } catch (_: Exception) { null }
    }

    private suspend fun queryFloatPid(pid: String, parse: (String) -> Float?): Float? {
        return try {
            sendRaw("$pid\r")
            val resp = readResponse(1500) ?: return null
            parse(resp)
        } catch (_: Exception) { null }
    }

    private suspend fun sendRaw(cmd: String) = withContext(Dispatchers.IO) {
        output?.write(cmd.toByteArray())
    }

    private suspend fun readResponse(timeoutMs: Long): String? = withContext(Dispatchers.IO) {
        val buf = StringBuilder()
        val deadline = System.currentTimeMillis() + timeoutMs
        try {
            while (System.currentTimeMillis() < deadline) {
                val avail = input?.available() ?: 0
                if (avail > 0) {
                    val b = input?.read() ?: break
                    if (b == '>'.code) break
                    buf.append(b.toChar())
                } else {
                    Thread.sleep(20)
                }
            }
        } catch (_: Exception) {}
        buf.toString().trim().ifEmpty { null }
    }

    private fun disconnectInternal() {
        pollingJob?.cancel()
        pollingJob = null
        runCatching { socket?.close() }
        socket = null; input = null; output = null
    }

    private fun bluetoothAdapter(context: Context): BluetoothAdapter? =
        (context.getSystemService(BluetoothManager::class.java))?.adapter

    private fun isPreferredName(name: String): Boolean {
        val l = name.lowercase()
        return l.contains("vlinker") || l.contains("obdlink") || l.contains("vgate") || l.contains("obd")
    }

    private fun log(msg: String) {
        logger?.log(msg)
        _diagnosticsLog.value = (_diagnosticsLog.value + msg).takeLast(40)
    }

    // ── PID parsers ───────────────────────────────────────────────────────────

    private fun parseIntPid(raw: String, offset: Int = 0): Int? {
        val hex = raw.replace(Regex("[^0-9A-Fa-f]"), "").takeLast(2)
        return hex.toIntOrNull(16)?.plus(offset)
    }

    private fun parseRpmPid(raw: String): Int? {
        val hex = raw.replace(Regex("[^0-9A-Fa-f]"), "").takeLast(4)
        if (hex.length < 4) return null
        val a = hex.substring(0, 2).toIntOrNull(16) ?: return null
        val b = hex.substring(2, 4).toIntOrNull(16) ?: return null
        return (a * 256 + b) / 4
    }

    private fun parsePercentPid(raw: String): Int? {
        val hex = raw.replace(Regex("[^0-9A-Fa-f]"), "").takeLast(2)
        return hex.toIntOrNull(16)?.let { (it * 100 / 255) }
    }

    private fun parseVoltage(raw: String): Float? =
        Regex("([0-9]+\\.?[0-9]*)V").find(raw)?.groupValues?.get(1)?.toFloatOrNull()
}
