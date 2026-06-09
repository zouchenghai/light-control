package com.lightcontrol.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightcontrol.ble.BleConnectionState
import com.lightcontrol.ui.components.DeviceItem
import com.lightcontrol.ui.theme.*
import com.lightcontrol.viewmodel.ScanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    viewModel: ScanViewModel,
    onDeviceConnected: () -> Unit
) {
    val connectionState by viewModel.connectionState.collectAsState()
    val devices by viewModel.discoveredDevices.collectAsState()
    var connectingDevice by remember { mutableStateOf<String?>(null) }

    // 监听连接状态变化，连接成功后导航
    LaunchedEffect(connectionState) {
        if (connectionState is BleConnectionState.Connected) {
            onDeviceConnected()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "灯光控制",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            // 蓝牙状态指示
            ConnectionStatusBar(connectionState = connectionState)

            Spacer(modifier = Modifier.height(12.dp))

            // 扫描按钮
            Button(
                onClick = {
                    if (connectionState is BleConnectionState.Scanning) {
                        viewModel.disconnect()
                    } else {
                        viewModel.startScan()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (connectionState is BleConnectionState.Scanning) {
                        DisconnectedRed
                    } else {
                        ScanningBlue
                    }
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = if (connectionState is BleConnectionState.Scanning) {
                        Icons.Default.BluetoothSearching
                    } else {
                        Icons.Default.Refresh
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (connectionState is BleConnectionState.Scanning) "停止扫描" else "扫描设备",
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 设备列表
            if (devices.isEmpty() && connectionState !is BleConnectionState.Scanning) {
                // 空状态
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Bluetooth,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = DarkSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "点击「扫描设备」\n搜索附近的 micro:bit",
                            color = androidx.compose.ui.graphics.Color.Gray,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                }
            } else {
                Text(
                    text = if (connectionState is BleConnectionState.Scanning) {
                        "正在扫描..."
                    } else {
                        "发现 ${devices.size} 台设备"
                    },
                    color = androidx.compose.ui.graphics.Color.Gray,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(devices, key = { it.address }) { device ->
                        DeviceItem(
                            device = device,
                            isConnecting = connectingDevice == device.address,
                            onClick = {
                                connectingDevice = device.address
                                viewModel.connect(device.address)
                            }
                        )
                    }
                }
            }

            // 错误提示
            if (connectionState is BleConnectionState.Error) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = DisconnectedRed.copy(alpha = 0.15f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = (connectionState as BleConnectionState.Error).message,
                        color = DisconnectedRed,
                        modifier = Modifier.padding(12.dp),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusBar(connectionState: BleConnectionState) {
    val (text, color) = when (connectionState) {
        is BleConnectionState.Disconnected -> "蓝牙就绪" to ConnectedGreen
        is BleConnectionState.Scanning -> "扫描中..." to ScanningBlue
        is BleConnectionState.Connecting -> "正在连接..." to WarmAmber
        is BleConnectionState.Connected -> "已连接: ${connectionState.deviceName}" to ConnectedGreen
        is BleConnectionState.Error -> "错误" to DisconnectedRed
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.1f)
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
