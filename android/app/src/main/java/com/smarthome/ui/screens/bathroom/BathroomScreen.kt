package com.smarthome.ui.screens.bathroom

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.shape.CircleShape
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
import com.smarthome.viewmodel.BathroomViewModel

@Composable
fun BathroomScreen(viewModel: BathroomViewModel = viewModel()) {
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
            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = Warning, modifier = Modifier.size(24.dp))
            Text("浴室控制", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        }

        // 热水器卡片
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Warning, isActive = state.heaterOn) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("热水器", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            if (state.heaterOn) "加热中..." else "待机",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.heaterOn) Warning else TextTertiary
                        )
                    }
                    HeaterPowerButton(isOn = state.heaterOn, onClick = { viewModel.setHeater(!state.heaterOn) })
                }

                GaugeChart(
                    value = state.heaterCurrentTemp,
                    minValue = 0f,
                    maxValue = 75f,
                    unit = "°C",
                    label = "当前水温",
                    size = 160.dp,
                    activeColor = Warning,
                    warningThreshold = 65f
                )

                if (state.heaterOn && state.heaterTargetTemp > 0) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("加热进度", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                "${state.heaterCurrentTemp.toInt()}°C / ${state.heaterTargetTemp.toInt()}°C",
                                style = MaterialTheme.typography.labelSmall,
                                color = Warning
                            )
                        }
                        val progress = (state.heaterCurrentTemp / state.heaterTargetTemp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = Warning,
                            trackColor = SurfaceVariant
                        )
                    }
                }
            }
        }

        // 目标温度
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Warning) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                var sliderTemp by remember(state.heaterTargetTemp) { mutableStateOf(state.heaterTargetTemp) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Thermostat, contentDescription = null, tint = Warning, modifier = Modifier.size(20.dp))
                        Text("目标水温", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Text("${sliderTemp.toInt()}°C", style = MaterialTheme.typography.titleMedium, color = Warning, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = sliderTemp,
                    onValueChange = { sliderTemp = it },
                    onValueChangeFinished = { viewModel.setHeaterTargetTemp(sliderTemp) },
                    valueRange = 30f..75f,
                    steps = 44,
                    colors = SliderDefaults.colors(thumbColor = Warning, activeTrackColor = Warning, inactiveTrackColor = SurfaceVariant)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("30°C", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    Text("75°C", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            }
        }

        // 窗户控制
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Primary, isActive = state.windowOpen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        Icons.Default.Window,
                        contentDescription = null,
                        tint = if (state.windowOpen) Primary else TextTertiary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text("浴室窗户", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            if (state.windowOpen) "已开启" else "已关闭",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.windowOpen) Primary else TextTertiary
                        )
                        if (state.rainDetected && !state.windowOpen) {
                            Text(
                                "⚠ 雨水已自动关窗",
                                style = MaterialTheme.typography.labelSmall,
                                color = Warning
                            )
                        }
                    }
                }
                AnimatedToggle(checked = state.windowOpen, onCheckedChange = { viewModel.setWindow(it) }, activeColor = Primary)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun HeaterPowerButton(isOn: Boolean, onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "rotate")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(3000, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "rotation"
    )
    val buttonColor by animateColorAsState(
        targetValue = if (isOn) Warning else SurfaceVariant,
        animationSpec = tween(300), label = "btn_color"
    )
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(buttonColor.copy(alpha = 0.2f))
            .border(2.dp, if (isOn) Warning else CardBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.PowerSettingsNew,
            contentDescription = null,
            tint = if (isOn) Warning else TextTertiary,
            modifier = Modifier.size(28.dp).then(if (isOn) Modifier.rotate(rotation) else Modifier)
        )
    }
}
