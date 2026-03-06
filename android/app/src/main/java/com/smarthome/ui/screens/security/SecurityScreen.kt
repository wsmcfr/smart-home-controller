package com.smarthome.ui.screens.security

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smarthome.data.model.DoorLog
import com.smarthome.ui.components.GlowCard
import com.smarthome.ui.theme.*
import com.smarthome.viewmodel.SecurityViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SecurityScreen(viewModel: SecurityViewModel = viewModel()) {
    val state by viewModel.deviceState.collectAsStateWithLifecycle()
    var enrollId by remember { mutableStateOf("0") }
    var showEnrollDialog by remember { mutableStateOf(false) }

    // 录入指纹对话框
    if (showEnrollDialog) {
        AlertDialog(
            onDismissRequest = { showEnrollDialog = false },
            containerColor = CardBackground,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
                    Text("录入指纹", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("指定存储位置 (0-199)，同一位置录入会覆盖旧指纹。", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    OutlinedTextField(
                        value = enrollId,
                        onValueChange = { v -> if (v.all { it.isDigit() } && (v.isEmpty() || v.toInt() <= 199)) enrollId = v },
                        label = { Text("指纹ID", color = TextTertiary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Primary, unfocusedBorderColor = CardBorder,
                            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                        )
                    )
                    Text("录入后请按照提示在指纹模块上按指 5 次完成采集。", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.enrollFingerprint(enrollId.toIntOrNull() ?: 0)
                    showEnrollDialog = false
                }) { Text("开始录入", color = Primary) }
            },
            dismissButton = {
                TextButton(onClick = { showEnrollDialog = false }) { Text("取消", color = TextTertiary) }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Security, contentDescription = null, tint = Primary, modifier = Modifier.size(24.dp))
            Text("门禁控制", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        }

        // 门状态大图示
        GlowCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = if (state.doorOpen) Secondary else Primary,
            isActive = true
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(if (state.doorOpen) Secondary.copy(alpha = 0.15f) else Primary.copy(alpha = 0.1f))
                        .border(2.dp, if (state.doorOpen) Secondary else Primary.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (state.doorOpen) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (state.doorOpen) Secondary else Primary,
                        modifier = Modifier.size(48.dp)
                    )
                }
                Text(
                    text = if (state.doorOpen) "门已开启" else "门已关闭",
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (state.doorOpen) Secondary else Primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (state.doorOpen) "当前入户门处于开启状态" else "当前入户门处于锁定状态",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // 门控制按钮（长按1.5秒）
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LongPressButton(
                label = "开门",
                subtitle = "长按1.5秒确认",
                color = Secondary,
                icon = Icons.Default.LockOpen,
                enabled = !state.doorOpen,
                onLongPress = { viewModel.openDoor() },
                modifier = Modifier.weight(1f)
            )
            LongPressButton(
                label = "关门",
                subtitle = "长按1.5秒确认",
                color = Primary,
                icon = Icons.Default.Lock,
                enabled = state.doorOpen,
                onLongPress = { viewModel.closeDoor() },
                modifier = Modifier.weight(1f)
            )
        }

        // 指纹模块状态卡
        GlowCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = Primary,
            isActive = state.fpEnrolling
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (state.fpEnrolling) Primary.copy(alpha = 0.2f) else SurfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = if (state.fpEnrolling) Primary else TextTertiary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (state.fpEnrolling) "录入指纹中..." else "指纹识别待机",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (state.fpEnrolling) Primary else TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.fpEnrolling) {
                            Text(
                                text = "进度：${state.fpEnrollStep}/5 次按指",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        } else {
                            Text(
                                text = "识别成功可自动开门",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary
                            )
                        }
                    }
                }
                if (state.fpEnrolling) {
                    CircularProgressIndicator(
                        progress = { state.fpEnrollStep / 5f },
                        modifier = Modifier.size(36.dp),
                        color = Primary,
                        trackColor = SurfaceVariant,
                        strokeWidth = 3.dp
                    )
                }
            }
        }

        // 录入进度条（录入中时显示）
        if (state.fpEnrolling) {
            GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = Primary, isActive = true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("录入进度", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text("${state.fpEnrollStep} / 5", style = MaterialTheme.typography.labelMedium, color = Primary, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { state.fpEnrollStep / 5f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = Primary,
                        trackColor = SurfaceVariant
                    )
                    Text(
                        text = if (state.fpEnrollStep < 5) "请将手指放到指纹模块上 (第 ${state.fpEnrollStep + 1} 次)" else "✓ 录入完成！",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.fpEnrollStep < 5) TextSecondary else Secondary
                    )
                }
            }
        }

        // 录入指纹按钮
        Button(
            onClick = { showEnrollDialog = true },
            enabled = !state.fpEnrolling,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Primary.copy(alpha = 0.15f),
                contentColor = Primary,
                disabledContainerColor = SurfaceVariant,
                disabledContentColor = TextTertiary
            ),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (!state.fpEnrolling) Primary.copy(alpha = 0.5f) else CardBorder
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (state.fpEnrolling) "录入中，请按指..." else "录入新指纹")
        }

        // 操作日志
        Text("操作日志", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)

        if (state.doorLogs.isEmpty()) {
            GlowCard(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("暂无操作记录", style = MaterialTheme.typography.bodyMedium, color = TextTertiary)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.doorLogs.forEach { log -> DoorLogItem(log = log) }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun LongPressButton(
    label: String,
    subtitle: String,
    color: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (isPressed) tween(1500) else tween(200),
        finishedListener = { value -> if (value >= 1f && enabled) onLongPress() },
        label = "press_progress"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scale"
    )

    val actualColor = if (enabled) color else TextTertiary

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(actualColor.copy(alpha = if (isPressed) 0.3f else 0.1f))
            .border(1.dp, if (isPressed) actualColor else actualColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .scale(scale)
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            try {
                                tryAwaitRelease()
                            } finally {
                                isPressed = false
                            }
                        }
                    )
                }
            }
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = actualColor, modifier = Modifier.size(32.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = actualColor, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
        if (isPressed && enabled) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = actualColor,
                trackColor = SurfaceVariant
            )
        }
    }
}

@Composable
fun DoorLogItem(log: DoorLog) {
    val methodIcon = when (log.method) {
        "fingerprint" -> Icons.Default.Fingerprint
        "app" -> Icons.Default.PhoneAndroid
        else -> Icons.Default.TouchApp
    }
    val methodColor = when (log.method) {
        "fingerprint" -> Primary
        "app" -> Secondary
        else -> TextTertiary
    }
    GlowCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(methodIcon, contentDescription = null, tint = methodColor, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(log.action, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                Text(
                    SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date(log.timestamp)),
                    style = MaterialTheme.typography.bodySmall, color = TextTertiary
                )
            }
            Text(
                when (log.method) { "fingerprint" -> "指纹"; "app" -> "APP"; else -> "手动" },
                style = MaterialTheme.typography.labelSmall, color = methodColor
            )
        }
    }
}
