package com.lightcontrol.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightcontrol.ble.BleConnectionState
import com.lightcontrol.ui.components.BrightnessSlider
import com.lightcontrol.ui.components.LedMatrix
import com.lightcontrol.ui.theme.*
import com.lightcontrol.viewmodel.ControlViewModel
import com.lightcontrol.viewmodel.LightPattern

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlScreen(
    viewModel: ControlViewModel,
    onDisconnected: () -> Unit
) {
    val connectionState by (viewModel.connectionState?.collectAsState() ?: remember {
        mutableStateOf(BleConnectionState.Disconnected)
    })
    val ledMatrix by viewModel.ledMatrix.collectAsState()
    val brightness by viewModel.brightness.collectAsState()
    val scrollText by viewModel.scrollText.collectAsState()

    var showScrollDialog by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }

    // 断线时返回扫描页面
    LaunchedEffect(connectionState) {
        if (connectionState is BleConnectionState.Disconnected ||
            connectionState is BleConnectionState.Error
        ) {
            onDisconnected()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("灯光控制", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        if (connectionState is BleConnectionState.Connected) {
                            Text(
                                text = (connectionState as BleConnectionState.Connected).deviceName,
                                fontSize = 12.sp,
                                color = ConnectedGreen
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.disconnect() }) {
                        Icon(
                            Icons.Default.BluetoothConnected,
                            contentDescription = "断开连接",
                            tint = ConnectedGreen
                        )
                    }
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // LED 矩阵
            LedMatrix(
                matrix = ledMatrix,
                brightness = brightness,
                onLedClick = { row, col -> viewModel.toggleLed(row, col) }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 预设图案
            Text(
                text = "预设图案",
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(LightPattern.entries) { pattern ->
                    PatternChip(
                        label = pattern.label,
                        icon = getPatternIcon(pattern),
                        onClick = { viewModel.applyPattern(pattern) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 亮度控制
            BrightnessSlider(
                brightness = brightness,
                onBrightnessChange = { viewModel.setBrightness(it) }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 滚动文字
            Button(
                onClick = {
                    inputText = scrollText
                    showScrollDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DarkSurfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    Icons.Default.TextFields,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("发送滚动文字")
            }

            if (scrollText.isNotEmpty()) {
                Text(
                    text = "上次发送: \"$scrollText\"",
                    color = androidx.compose.ui.graphics.Color.Gray,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // 滚动文字输入对话框
    if (showScrollDialog) {
        AlertDialog(
            onDismissRequest = { showScrollDialog = false },
            title = { Text("发送滚动文字", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { if (it.length <= 20) inputText = it },
                    label = { Text("文字内容（最多20字）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = WarmAmber,
                        focusedLabelColor = WarmAmber,
                        cursorColor = WarmAmber
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.sendScrollText(inputText)
                    showScrollDialog = false
                }) {
                    Text("发送", color = WarmAmber)
                }
            },
            dismissButton = {
                TextButton(onClick = { showScrollDialog = false }) {
                    Text("取消", color = androidx.compose.ui.graphics.Color.Gray)
                }
            },
            containerColor = DarkSurface
        )
    }
}

@Composable
private fun PatternChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = DarkSurfaceVariant,
        modifier = Modifier.height(36.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = WarmAmber
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 13.sp
            )
        }
    }
}

private fun getPatternIcon(pattern: LightPattern): ImageVector {
    return when (pattern) {
        LightPattern.ALL_ON -> Icons.Default.LightMode
        LightPattern.ALL_OFF -> Icons.Default.DarkMode
        LightPattern.HEART -> Icons.Default.Favorite
        LightPattern.X_SHAPE -> Icons.Default.Close
        LightPattern.DIAMOND -> Icons.Default.Diamond
        LightPattern.BORDER -> Icons.Default.CropSquare
        LightPattern.CROSS -> Icons.Default.Add
        LightPattern.SMILE -> Icons.Default.TagFaces
    }
}
