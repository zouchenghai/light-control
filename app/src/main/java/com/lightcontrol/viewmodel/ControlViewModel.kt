package com.lightcontrol.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lightcontrol.ble.BleConnectionState
import com.lightcontrol.ble.BleManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 预设灯光图案
 */
enum class LightPattern(val label: String) {
    ALL_ON("全亮"),
    ALL_OFF("全灭"),
    HEART("爱心"),
    X_SHAPE("X 形"),
    DIAMOND("菱形"),
    BORDER("边框"),
    CROSS("十字"),
    SMILE("笑脸")
}

class ControlViewModel(application: Application) : AndroidViewModel(application) {

    private var _bleManager: BleManager? = null
    val bleManager: BleManager? get() = _bleManager

    private val _ledMatrix = MutableStateFlow(List(5) { MutableList(5) { false } })
    val ledMatrix: StateFlow<List<List<Boolean>>> = _ledMatrix.asStateFlow()

    private val _brightness = MutableStateFlow(255)
    val brightness: StateFlow<Int> = _brightness.asStateFlow()

    private val _scrollText = MutableStateFlow("")
    val scrollText: StateFlow<String> = _scrollText.asStateFlow()

    fun setBleManager(manager: BleManager) {
        _bleManager = manager

        // 监听 BLE 返回的矩阵状态
        viewModelScope.launch {
            manager.ledMatrixState.collect { bytes ->
                if (bytes.size >= 5) {
                    val matrix = List(5) { row ->
                        MutableList(5) { col ->
                            val bit = 4 - col  // bit4 = 最左
                            (bytes[row].toInt() and (1 shl bit)) != 0
                        }
                    }
                    _ledMatrix.value = matrix
                }
            }
        }
    }

    val connectionState: StateFlow<BleConnectionState>?
        get() = _bleManager?.connectionState?.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), BleConnectionState.Disconnected
        )

    /**
     * 切换单个 LED
     */
    fun toggleLed(row: Int, col: Int) {
        val matrix = _ledMatrix.value.map { it.toMutableList() }
        matrix[row][col] = !matrix[row][col]
        _ledMatrix.value = matrix
        syncMatrixToDevice(matrix)
    }

    /**
     * 应用预设图案
     */
    fun applyPattern(pattern: LightPattern) {
        val matrix = List(5) { MutableList(5) { false } }
        when (pattern) {
            LightPattern.ALL_ON -> {
                for (r in 0..4) for (c in 0..4) matrix[r][c] = true
            }
            LightPattern.HEART -> {
                matrix[0][1] = true; matrix[0][3] = true
                matrix[1][0] = true; matrix[1][1] = true; matrix[1][2] = true
                matrix[1][3] = true; matrix[1][4] = true
                matrix[2][0] = true; matrix[2][1] = true; matrix[2][2] = true
                matrix[2][3] = true; matrix[2][4] = true
                matrix[3][1] = true; matrix[3][2] = true; matrix[3][3] = true
                matrix[4][2] = true
            }
            LightPattern.X_SHAPE -> {
                for (i in 0..4) { matrix[i][i] = true; matrix[i][4 - i] = true }
            }
            LightPattern.DIAMOND -> {
                matrix[0][2] = true
                matrix[1][1] = true; matrix[1][3] = true
                matrix[2][0] = true; matrix[2][4] = true
                matrix[3][1] = true; matrix[3][3] = true
                matrix[4][2] = true
            }
            LightPattern.BORDER -> {
                for (i in 0..4) {
                    matrix[0][i] = true; matrix[4][i] = true
                    matrix[i][0] = true; matrix[i][4] = true
                }
            }
            LightPattern.CROSS -> {
                for (i in 0..4) { matrix[2][i] = true; matrix[i][2] = true }
            }
            LightPattern.SMILE -> {
                matrix[1][0] = true; matrix[1][4] = true
                matrix[2][1] = true; matrix[2][3] = true
                matrix[3][0] = true; matrix[3][2] = true; matrix[3][4] = true
            }
            LightPattern.ALL_OFF -> { /* 默认全 false */ }
        }
        _ledMatrix.value = matrix
        syncMatrixToDevice(matrix)
    }

    fun setBrightness(value: Int) {
        _brightness.value = value
    }

    fun sendScrollText(text: String) {
        _scrollText.value = text
        _bleManager?.writeScrollDelay(120)
        _bleManager?.writeLedText(text)
    }

    fun disconnect() {
        _bleManager?.disconnect()
    }

    private fun syncMatrixToDevice(matrix: List<List<Boolean>>) {
        val bytes = ByteArray(5) { row ->
            var byte = 0
            for (col in 0..4) {
                if (matrix[row][col]) {
                    byte = byte or (1 shl (4 - col))  // bit4 = 最左 LED
                }
            }
            byte.toByte()
        }
        _bleManager?.writeLedMatrix(bytes)
    }

    override fun onCleared() {
        super.onCleared()
        _bleManager?.disconnect()
    }
}
