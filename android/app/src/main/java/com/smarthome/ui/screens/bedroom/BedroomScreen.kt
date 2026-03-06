package com.smarthome.ui.screens.bedroom

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smarthome.ui.components.AnimatedToggle
import com.smarthome.ui.components.GaugeChart
import com.smarthome.ui.components.GlowCard
import com.smarthome.ui.theme.*
import com.smarthome.viewmodel.BedroomViewModel

@Composable
fun BedroomScreen(viewModel: BedroomViewModel = viewModel()) {
    val state by viewModel.deviceState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AcUnit, contentDescription = null, tint = Primary, modifier = Modifier.size(24.dp))
            Text("卧室控制", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        }

        // 环境传感器双仪表盘
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Primary) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                GaugeChart(
                    value = state.roomTemperature,
                    minValue = 0f, maxValue = 50f,
                    unit = "°C", label = "室温",
                    size = 140.dp, activeColor = Primary
                )
                GaugeChart(
                    value = state.roomHumidity,
                    minValue = 0f, maxValue = 100f,
                    unit = "%", label = "湿度",
                    size = 140.dp, activeColor = Secondary
                )
            }
        }

        // 空调控制
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Primary, isActive = state.acOn) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FanRotatingIcon(isSpinning = state.acOn, color = Primary)
                        Column {
                            Text("空调/风扇", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(
                                if (state.acOn) "运行中 - ${state.acSpeed}档" else "已关闭",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.acOn) Primary else TextTertiary
                            )
                            if (!state.acOn && state.roomTemperature > 25.0f) {
                                Text(
                                    "室温 ${state.roomTemperature.toInt()}°C · 将自动开启",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Warning
                                )
                            }
                        }
                    }
                    AnimatedToggle(checked = state.acOn, onCheckedChange = { viewModel.setAC(it) }, activeColor = Primary)
                }

                if (state.acOn) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "低速", 2 to "中速", 3 to "高速").forEach { (speed, label) ->
                            SpeedButton(
                                label = label,
                                isSelected = state.acSpeed == speed,
                                color = Primary,
                                onClick = { viewModel.setACSpeed(speed) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 加湿器控制
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Secondary, isActive = state.humidifierOn) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = if (state.humidifierOn) Secondary else TextTertiary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text("加湿器", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            if (state.humidifierOn) "雾化中..." else "已关闭",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.humidifierOn) Secondary else TextTertiary
                        )
                        if (!state.humidifierOn && state.roomHumidity in 1f..69.9f) {
                            Text(
                                "湿度 ${state.roomHumidity.toInt()}% · 将自动开启",
                                style = MaterialTheme.typography.labelSmall,
                                color = Secondary
                            )
                        }
                    }
                }
                AnimatedToggle(checked = state.humidifierOn, onCheckedChange = { viewModel.setHumidifier(it) }, activeColor = Secondary)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun FanRotatingIcon(isSpinning: Boolean, color: androidx.compose.ui.graphics.Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "fan")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(1500, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "fan_rotation"
    )
    Icon(
        Icons.Default.Air,
        contentDescription = null,
        tint = if (isSpinning) color else TextTertiary,
        modifier = Modifier.size(28.dp).then(if (isSpinning) Modifier.rotate(rotation) else Modifier)
    )
}

@Composable
fun SpeedButton(label: String, isSelected: Boolean, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) color.copy(alpha = 0.2f) else SurfaceVariant,
        animationSpec = tween(300), label = "speed_bg"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, if (isSelected) color else CardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isSelected) color else TextSecondary,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
