package com.lightcontrol.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightcontrol.ui.theme.*

@Composable
fun LedMatrix(
    matrix: List<List<Boolean>>,
    brightness: Int,
    onLedClick: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cellSize = 52.dp
    val gap = 6.dp
    val cornerRadius = 10.dp

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(LedGridBg)
            .border(1.dp, DarkSurfaceVariant, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "LED 矩阵",
            color = androidx.compose.ui.graphics.Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        for (row in 0..4) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(gap),
                modifier = Modifier.padding(vertical = gap / 2)
            ) {
                for (col in 0..4) {
                    val isOn = matrix.getOrNull(row)?.getOrNull(col) ?: false
                    val color by animateColorAsState(
                        targetValue = if (isOn) {
                            // 根据亮度调整颜色
                            val alpha = (brightness / 255f)
                            WarmAmber.copy(alpha = 0.4f + alpha * 0.6f)
                        } else {
                            LedOff
                        },
                        animationSpec = tween(200),
                        label = "ledColor"
                    )

                    Box(
                        modifier = Modifier
                            .size(cellSize)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isOn) 2.dp else 1.dp,
                                color = if (isOn) WarmAmber.copy(alpha = 0.6f) else DarkSurfaceVariant,
                                shape = CircleShape
                            )
                            .clickable { onLedClick(row, col) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isOn) {
                            // 发光效果内圈
                            Box(
                                modifier = Modifier
                                    .size(cellSize / 3)
                                    .clip(CircleShape)
                                    .background(WarmYellow.copy(alpha = 0.3f))
                            )
                        }
                    }
                }
            }
        }
    }
}
