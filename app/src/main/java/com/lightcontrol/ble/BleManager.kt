package com.lightcontrol.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/**
 * BLE 连接状态
 */
sealed class BleConnectionState {
    data object Disconnected : BleConnectionState()
    data object Scanning : BleConnectionState()
    data object Connecting : BleConnectionState()
    data class Connected(val deviceName: String) : BleConnectionState()
    data class Error(val message: String) : BleConnectionState()
}

/**
 * 扫描到的设备信息
 */
data class BleDevice(
    val name: String,
    val address: String,
    val rssi: Int
)

@SuppressLint("MissingPermission")
class BleManager(private val context: Context) {

    companion object {
        private const val TAG = "BleManager"

        // micro:bit 相关 UUID
        val LED_SERVICE_UUID = UUID.fromString("E95DD91D-251D-470A-A062-FA1922DFA9A8")
        val BUTTON_SERVICE_UUID = UUID.fromString("E95D9882-251D-470A-A062-FA1922DFA9A8")

        // LED 特征值 UUID
        private val LED_MATRIX_CHAR_UUID = UUID.fromString("E95D7B77-251D-470A-A062-FA1922DFA9A8")
        private val LED_TEXT_CHAR_UUID = UUID.fromString("E95D93EE-251D-470A-A062-FA1922DFA9A8")
        private val SCROLL_DELAY_CHAR_UUID = UUID.fromString("E95D0D2D-251D-470A-A062-FA1922DFA9A8")

        // 按钮特征值 UUID
        private val BUTTON_A_CHAR_UUID = UUID.fromString("E95DDA90-251D-470A-A062-FA1922DFA9A8")
        private val BUTTON_B_CHAR_UUID = UUID.fromString("E95DDA91-251D-470A-A062-FA1922DFA9A8")

        // 通知描述符 UUID
        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

        // micro:bit 扫描过滤 UUID
        private val MICROBIT_FILTER_UUID = UUID.fromString("0000FE59-0000-1000-8000-00805F9B34FB")
    }

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter = bluetoothManager.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    private var bluetoothGatt: BluetoothGatt? = null
    private var scanJob: Job? = null
    private var activeScanCallback: ScanCallback? = null

    // 状态流
    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Disconnected)
    val connectionState: StateFlow<BleConnectionState> = _connectionState

    private val _discoveredDevices = MutableStateFlow<List<BleDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BleDevice>> = _discoveredDevices

    private val _ledMatrixState = MutableStateFlow(byteArrayOf(0, 0, 0, 0, 0))
    val ledMatrixState: StateFlow<ByteArray> = _ledMatrixState

    private val _buttonAState = MutableStateFlow(0)
    val buttonAState: StateFlow<Int> = _buttonAState

    private val _buttonBState = MutableStateFlow(0)
    val buttonBState: StateFlow<Int> = _buttonBState

    private val _eventFlow = MutableSharedFlow<BleEvent>(extraBufferCapacity = 10)
    val eventFlow: SharedFlow<BleEvent> = _eventFlow

    // GATT 操作队列
    private val gattQueue = ArrayDeque<() -> Unit>()
    private var isProcessingQueue = false

    /**
     * 检查蓝牙是否可用
     */
    fun isBluetoothEnabled(): Boolean = bluetoothAdapter.isEnabled

    /**
     * 扫描 micro:bit 设备
     */
    fun startScan(scope: CoroutineScope) {
        if (!isBluetoothEnabled()) {
            _connectionState.value = BleConnectionState.Error("请先开启蓝牙")
            return
        }

        // 先停止之前的扫描
        stopCurrentScan()

        _connectionState.value = BleConnectionState.Scanning
        _discoveredDevices.value = emptyList()

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(MICROBIT_FILTER_UUID))
                .build()
        )

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val leScanner = bluetoothAdapter.bluetoothLeScanner ?: run {
            _connectionState.value = BleConnectionState.Error("设备不支持 BLE")
            return
        }

        val scanCallback = object : ScanCallback() {
            private val seenDevices = LinkedHashMap<String, BleDevice>()

            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                val name = device.name ?: "micro:bit"
                val address = device.address
                val rssi = result.rssi

                seenDevices[address] = BleDevice(name, address, rssi)
                _discoveredDevices.value = seenDevices.values.toList()
                    .sortedByDescending { it.rssi }
            }

            override fun onScanFailed(errorCode: Int) {
                Log.e(TAG, "扫描失败: $errorCode")
                _connectionState.value = BleConnectionState.Error("扫描失败 (错误码: $errorCode)")
            }
        }

        activeScanCallback = scanCallback
        leScanner.startScan(filters, settings, scanCallback)

        // 30 秒后自动停止
        scanJob = scope.launch {
            delay(30_000)
            stopCurrentScan()
            if (_connectionState.value is BleConnectionState.Scanning) {
                _connectionState.value = BleConnectionState.Disconnected
            }
        }
    }

    private fun stopCurrentScan() {
        activeScanCallback?.let {
            try { bluetoothAdapter.bluetoothLeScanner?.stopScan(it) } catch (_: Exception) {}
        }
        activeScanCallback = null
        scanJob?.cancel()
        scanJob = null
    }

    /**
     * 连接到指定设备
     */
    fun connect(deviceAddress: String, scope: CoroutineScope) {
        if (!isBluetoothEnabled()) {
            _connectionState.value = BleConnectionState.Error("请先开启蓝牙")
            return
        }

        // 断开旧连接
        disconnect()

        _connectionState.value = BleConnectionState.Connecting
        val device = bluetoothAdapter.getRemoteDevice(deviceAddress)
        bluetoothGatt = device.connectGatt(context, false, gattCallback)

        // 连接超时
        scope.launch {
            delay(15_000)
            if (_connectionState.value is BleConnectionState.Connecting) {
                _connectionState.value = BleConnectionState.Error("连接超时")
                bluetoothGatt?.disconnect()
            }
        }
    }

    /**
     * 断开连接
     */
    fun disconnect() {
        stopCurrentScan()
        bluetoothGatt?.let {
            it.disconnect()
            // close 在 onConnectionStateChange 回调中执行
        }
        gattQueue.clear()
        isProcessingQueue = false
        _connectionState.value = BleConnectionState.Disconnected
    }

    /**
     * 写入 LED 矩阵状态（5 字节位图）
     */
    fun writeLedMatrix(matrix: ByteArray) {
        if (matrix.size != 5) return
        enqueueGattOperation {
            val char = getCharacteristic(LED_SERVICE_UUID, LED_MATRIX_CHAR_UUID) ?: return@enqueueGattOperation
            char.value = matrix
            char.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            bluetoothGatt?.writeCharacteristic(char)
        }
    }

    /**
     * 写入 LED 滚动文字
     */
    fun writeLedText(text: String) {
        if (text.isEmpty()) return
        enqueueGattOperation {
            val char = getCharacteristic(LED_SERVICE_UUID, LED_TEXT_CHAR_UUID) ?: return@enqueueGattOperation
            val bytes = text.take(20).toByteArray(Charsets.UTF_8)
            char.value = bytes
            char.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            bluetoothGatt?.writeCharacteristic(char)
        }
    }

    /**
     * 写入滚动延迟（毫秒）
     */
    fun writeScrollDelay(delayMs: Int) {
        enqueueGattOperation {
            val char = getCharacteristic(LED_SERVICE_UUID, SCROLL_DELAY_CHAR_UUID) ?: return@enqueueGattOperation
            char.value = byteArrayOf(
                (delayMs and 0xFF).toByte(),
                ((delayMs shr 8) and 0xFF).toByte()
            )
            char.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            bluetoothGatt?.writeCharacteristic(char)
        }
    }

    /**
     * 读取 LED 矩阵当前状态
     */
    fun readLedMatrix() {
        enqueueGattOperation {
            val char = getCharacteristic(LED_SERVICE_UUID, LED_MATRIX_CHAR_UUID) ?: return@enqueueGattOperation
            bluetoothGatt?.readCharacteristic(char)
        }
    }

    // ===== 辅助方法 =====

    private fun getCharacteristic(
        serviceUuid: UUID,
        charUuid: UUID
    ): BluetoothGattCharacteristic? {
        return bluetoothGatt?.getService(serviceUuid)?.getCharacteristic(charUuid)
    }

    private fun enqueueGattOperation(operation: () -> Unit) {
        gattQueue.addLast(operation)
        if (!isProcessingQueue) {
            processNextGattOperation()
        }
    }

    private fun processNextGattOperation() {
        if (gattQueue.isEmpty()) {
            isProcessingQueue = false
            return
        }
        isProcessingQueue = true
        val operation = gattQueue.removeFirst()
        operation()
    }

    private fun enableButtonNotifications(gatt: BluetoothGatt) {
        val service = gatt.getService(BUTTON_SERVICE_UUID) ?: return
        listOf(BUTTON_A_CHAR_UUID, BUTTON_B_CHAR_UUID).forEach { uuid ->
            val char = service.getCharacteristic(uuid) ?: return@forEach
            gatt.setCharacteristicNotification(char, true)
            val descriptor = char.getDescriptor(CCCD_UUID)
            descriptor?.let {
                it.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                gatt.writeDescriptor(it)
            }
        }
    }

    // ===== GATT 回调 =====

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "GATT 已连接")
                    // 延迟 600ms 确保连接稳定后再发现服务
                    mainHandler.postDelayed({
                        gatt.discoverServices()
                    }, 600)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.d(TAG, "GATT 已断开 (status=$status)")
                    mainHandler.post {
                        gatt.close()
                        if (bluetoothGatt == gatt) bluetoothGatt = null
                        gattQueue.clear()
                        isProcessingQueue = false
                        if (_connectionState.value !is BleConnectionState.Error &&
                            _connectionState.value !is BleConnectionState.Disconnected
                        ) {
                            _connectionState.value = BleConnectionState.Disconnected
                        }
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val name = gatt.device.name ?: "micro:bit"
                _connectionState.value = BleConnectionState.Connected(name)
                Log.d(TAG, "服务发现成功，服务数量: ${gatt.services.size}")

                // 启用按钮通知 + 读取初始状态
                enableButtonNotifications(gatt)
                readLedMatrix()
            } else {
                _connectionState.value = BleConnectionState.Error("服务发现失败")
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val uuid = characteristic.uuid
                when {
                    uuid == LED_MATRIX_CHAR_UUID -> {
                        val data = characteristic.value ?: return
                        if (data.size >= 5) {
                            _ledMatrixState.value = data.copyOf(5)
                        }
                    }
                    uuid == BUTTON_A_CHAR_UUID -> {
                        _buttonAState.value = characteristic.getIntValue(
                            BluetoothGattCharacteristic.FORMAT_UINT8, 0
                        )
                    }
                    uuid == BUTTON_B_CHAR_UUID -> {
                        _buttonBState.value = characteristic.getIntValue(
                            BluetoothGattCharacteristic.FORMAT_UINT8, 0
                        )
                    }
                }
            }
            processNextGattOperation()
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            Log.d(TAG, "写入完成: ${characteristic.uuid.toString().takeLast(8)} status=$status")
            processNextGattOperation()
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            val uuid = characteristic.uuid
            when {
                uuid == BUTTON_A_CHAR_UUID -> {
                    _buttonAState.value = characteristic.getIntValue(
                        BluetoothGattCharacteristic.FORMAT_UINT8, 0
                    )
                }
                uuid == BUTTON_B_CHAR_UUID -> {
                    _buttonBState.value = characteristic.getIntValue(
                        BluetoothGattCharacteristic.FORMAT_UINT8, 0
                    )
                }
            }
        }
    }
}

/**
 * BLE 事件
 */
sealed class BleEvent {
    data class Toast(val message: String) : BleEvent()
}
