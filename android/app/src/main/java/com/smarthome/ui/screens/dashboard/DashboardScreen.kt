package com.smarthome.ui.screens.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smarthome.data.mqtt.MqttConnectionState
import com.smarthome.ui.components.*
import com.smarthome.ui.theme.*
import com.smarthome.viewmodel.DashboardViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DashboardScreen(
    onNavigateToLiving: () -> Unit,
    onNavigateToSecurity: () -> Unit,
    onNavigateToBathroom: () -> Unit = {},
    onNavigateToBedroom: () -> Unit = {},
    viewModel: DashboardViewModel = viewModel()
) {
    val state by viewModel.deviceState.collectAsStateWithLifecycle()
    val connState by viewModel.connectionState.collectAsStateWithLifecycle()
    val isConnected = connState is MqttConnectionState.Connected

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 顶部状态栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "智能家居",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA).format(Date()),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
            ConnectionStatusBar(isConnected = isConnected)
        }

        // 环境数据大卡片
        GlowCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = Primary,
            isActive = isConnected
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                GaugeChart(
                    value = state.roomTemperature,
                    minValue = 0f,
                    maxValue = 50f,
                    unit = "°C",
                    label = "室温",
                    size = 110.dp,
                    activeColor = Primary
                )
                GaugeChart(
                    value = state.roomHumidity,
                    minValue = 0f,
                    maxValue = 100f,
                    unit = "%",
                    label = "湿度",
                    size = 110.dp,
                    activeColor = Secondary
                )
                GaugeChart(
                    value = state.waterTemperature,
                    minValue = 0f,
                    maxValue = 75f,
                    unit = "°C",
                    label = "水温",
                    size = 110.dp,
                    activeColor = Warning,
                    warningThreshold = 60f
                )
            }
        }

        // 当前场景横幅
        state.currentScene?.let { scene ->
            GlowCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = Primary,
                isActive = true
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = scene.emoji, fontSize = 24.sp)
                    Column {
                        Text(
                            text = "当前场景",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                        Text(
                            text = scene.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = scene.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // 雨滴传感器提示条（有雨时显示）
        if (state.rainDetected) {
            GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Warning, isActive = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, tint = Warning, modifier = Modifier.size(20.dp))
                    Column {
                        Text("⚠ 检测到雨水", style = MaterialTheme.typography.titleSmall, color = Warning, fontWeight = FontWeight.Bold)
                        Text("窗户已自动关闭以防雨水入侵", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // 快捷控制
        Text(
            text = "快捷控制",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickControlButton(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.LightMode,
                label = "客厅灯",
                isActive = state.ledOn,
                activeColor = LedDaily,
                onClick = { viewModel.toggleLed() }
            )
            QuickControlButton(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.WaterDrop,
                label = "热水器",
                isActive = state.heaterOn,
                activeColor = Warning,
                onClick = { viewModel.toggleHeater() }
            )
            QuickControlButton(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.AcUnit,
                label = "空调",
                isActive = state.acOn,
                activeColor = Primary,
                onClick = { viewModel.toggleAC() }
            )
            QuickControlButton(
                modifier = Modifier.weight(1f),
                icon = if (state.doorOpen) Icons.Default.LockOpen else Icons.Default.Lock,
                label = "门锁",
                isActive = state.doorOpen,
                activeColor = Secondary,
                onClick = { viewModel.toggleDoor() }
            )
        }

        // 各模块状态卡片
        Text(
            text = "设备状态",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusCard(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable { onNavigateToLiving() },
                title = "客厅",
                subtitle = buildString {
                    if (state.ledOn) append("灯: ${state.ledMode.displayName}") else append("灯光已关")
                    if (state.curtainOpen) append(" · 帘开") else append(" · 帘关")
                    if (state.fanSpeed > 0) append(" · 机${state.fanSpeed}档")
                },
                isActive = state.ledOn || state.fanSpeed > 0,
                icon = Icons.Default.LightMode
            )
            StatusCard(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable { onNavigateToBathroom() },
                title = "浴室",
                subtitle = buildString {
                    if (state.heaterOn) append("热水器加热中") else append("热水器待机")
                    if (state.windowOpen) append(" · 窗开") else append(" · 窗关")
                },
                isActive = state.heaterOn,
                icon = Icons.Default.WaterDrop
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatusCard(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable { onNavigateToBedroom() },
                title = "卧室",
                subtitle = buildString {
                    if (state.acOn) append("空调运行中") else append("空调已关")
                    if (state.humidifierOn) append(" · 加湿中") else append(" · 加湿关")
                },
                isActive = state.acOn || state.humidifierOn,
                icon = Icons.Default.AcUnit
            )
            StatusCard(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable { onNavigateToSecurity() },
                title = "门禁",
                subtitle = buildString {
                    if (state.doorOpen) append("门已开启") else append("门已关闭")
                    if (state.fpEnrolling) append(" · 录指纹")
                },
                isActive = state.doorOpen,
                icon = if (state.doorOpen) Icons.Default.LockOpen else Icons.Default.Lock
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun QuickControlButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) activeColor.copy(alpha = 0.15f) else SurfaceVariant,
        animationSpec = tween(300),
        label = "bg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isActive) activeColor else TextTertiary,
        animationSpec = tween(300),
        label = "icon"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = iconColor, modifier = Modifier.size(20.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) activeColor else TextTertiary
        )
    }
}

@Composable
fun StatusCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    isActive: Boolean,
    icon: ImageVector
) {
    GlowCard(
        modifier = modifier,
        glowColor = Primary,
        isActive = isActive,
        cornerRadius = 12.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                icon,
                contentDescription = title,
                tint = if (isActive) Primary else TextTertiary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(text = title, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}
