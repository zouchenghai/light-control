package com.lightcontrol.viewmodel

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lightcontrol.ble.BleConnectionState
import com.lightcontrol.ble.BleDevice
import com.lightcontrol.ble.BleManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ScanViewModel(application: Application) : AndroidViewModel(application) {

    val bleManager = BleManager(application)

    val connectionState: StateFlow<BleConnectionState> = bleManager.connectionState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BleConnectionState.Disconnected)

    val discoveredDevices: StateFlow<List<BleDevice>> = bleManager.discoveredDevices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun startScan() {
        if (!bleManager.isBluetoothEnabled()) {
            // 提示用户开启蓝牙
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBtIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            getApplication<Application>().startActivity(enableBtIntent)
            return
        }
        bleManager.startScan(viewModelScope)
    }

    fun connect(deviceAddress: String) {
        bleManager.connect(deviceAddress, viewModelScope)
    }

    fun disconnect() {
        bleManager.disconnect()
    }

    override fun onCleared() {
        super.onCleared()
        bleManager.disconnect()
    }
}
