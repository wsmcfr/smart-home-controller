package com.smarthome.ui.screens.living

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smarthome.data.model.LedMode
import com.smarthome.ui.components.*
import com.smarthome.ui.theme.*
import com.smarthome.viewmodel.LivingRoomViewModel

data class LedModeInfo(val mode: LedMode, val color: Color)

val ledModes = listOf(
    LedModeInfo(LedMode.DAILY, LedDaily),
    LedModeInfo(LedMode.MOVIE, LedMovie),
    LedModeInfo(LedMode.GUEST, LedGuest),
    LedModeInfo(LedMode.NIGHT, LedNight),
    LedModeInfo(LedMode.PARTY, LedParty),
    LedModeInfo(LedMode.FESTIVAL, LedFestival)
)

@Composable
fun LivingRoomScreen(viewModel: LivingRoomViewModel = viewModel()) {
    val state by viewModel.deviceState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 标题 + 总开关
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LightMode, contentDescription = null, tint = LedDaily, modifier = Modifier.size(24.dp))
                Text("客厅控制", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
            }
            AnimatedToggle(checked = state.ledOn, onCheckedChange = { viewModel.setLedSwitch(it) }, activeColor = LedDaily)
        }

        // LED 模式网格
        Text("灯光模式", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.height(200.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            userScrollEnabled = false
        ) {
            items(ledModes) { info ->
                LedModeChip(
                    mode = info.mode,
                    isSelected = state.ledMode == info.mode && state.ledOn,
                    modeColor = info.color,
                    onClick = {
                        viewModel.setLedMode(info.mode)
                        if (!state.ledOn) viewModel.setLedSwitch(true)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 亮度控制
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = LedDaily, isActive = state.ledOn) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                var sliderBrightness by remember(state.ledBrightness) { mutableStateOf(state.ledBrightness.toFloat()) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.BrightnessHigh, contentDescription = null, tint = LedDaily, modifier = Modifier.size(20.dp))
                        Text("亮度", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Text("${sliderBrightness.toInt()}%", style = MaterialTheme.typography.titleSmall, color = LedDaily, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = sliderBrightness,
                    onValueChange = { sliderBrightness = it },
                    onValueChangeFinished = { viewModel.setLedBrightness(sliderBrightness.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = LedDaily,
                        activeTrackColor = LedDaily,
                        inactiveTrackColor = SurfaceVariant
                    )
                )
            }
        }

        // 油烟机控制
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Secondary, isActive = state.fanOn) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Air, contentDescription = null, tint = Secondary, modifier = Modifier.size(20.dp))
                        Text("油烟机", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Text(
                        text = if (state.fanSpeed == 0) "已关闭" else "${state.fanSpeed}档",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.fanOn) Secondary else TextTertiary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "关", 1 to "1档", 2 to "2档", 3 to "3档").forEach { (speed, label) ->
                        FanSpeedButton(
                            label = label,
                            isSelected = state.fanSpeed == speed,
                            onClick = { viewModel.setFanSpeed(speed) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 窗帘控制
        val curtainColor = androidx.compose.ui.graphics.Color(0xFF9B7EDE)
        GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = curtainColor, isActive = state.curtainOpen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (state.curtainOpen) curtainColor.copy(alpha = 0.2f) else SurfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.ViewDay,
                            contentDescription = null,
                            tint = if (state.curtainOpen) curtainColor else TextTertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text("窗帘", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(
                            text = if (state.curtainOpen) "已展开" else "已收起",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.curtainOpen) curtainColor else TextTertiary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FanSpeedButton(
                        label = "展开",
                        isSelected = state.curtainOpen,
                        onClick = { viewModel.setCurtain(true) },
                        modifier = Modifier.width(64.dp)
                    )
                    FanSpeedButton(
                        label = "收起",
                        isSelected = !state.curtainOpen,
                        onClick = { viewModel.setCurtain(false) },
                        modifier = Modifier.width(64.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun FanSpeedButton(label: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) Secondary.copy(alpha = 0.2f) else SurfaceVariant,
        animationSpec = tween(300), label = "fan_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) Secondary else CardBorder,
        animationSpec = tween(300), label = "fan_border"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isSelected) Secondary else TextSecondary,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
