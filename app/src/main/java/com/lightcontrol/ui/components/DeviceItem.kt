package com.lightcontrol.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightcontrol.ble.BleDevice
import com.lightcontrol.ui.theme.*

@Composable
fun DeviceItem(
    device: BleDevice,
    isConnecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurfaceVariant)
            .clickable(enabled = !isConnecting) { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 信号强度指示器
        SignalStrengthIndicator(rssi = device.rssi)

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = device.address,
                color = androidx.compose.ui.graphics.Color.Gray,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isConnecting) {
            Text(
                text = "连接中...",
                color = ScanningBlue,
                fontSize = 14.sp
            )
        } else {
            Text(
                text = "${device.rssi} dBm",
                color = when {
                    device.rssi > -50 -> ConnectedGreen
                    device.rssi > -70 -> WarmAmber
                    else -> DisconnectedRed
                },
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun SignalStrengthIndicator(rssi: Int) {
    val bars = when {
        rssi > -50 -> 4
        rssi > -65 -> 3
        rssi > -80 -> 2
        else -> 1
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (i in 1..4) {
            val isActive = i <= bars
            val color by animateColorAsState(
                targetValue = when {
                    !isActive -> LedOff
                    bars >= 4 -> ConnectedGreen
                    bars >= 2 -> WarmAmber
                    else -> DisconnectedRed
                },
                animationSpec = tween(300),
                label = "signalColor"
            )
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((8 + i * 3).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
