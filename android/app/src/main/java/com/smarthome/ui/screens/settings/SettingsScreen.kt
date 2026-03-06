package com.smarthome.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smarthome.data.mqtt.MqttConfig
import com.smarthome.data.mqtt.MqttConnectionState
import com.smarthome.data.repository.HomeRepository
import com.smarthome.ui.components.GlowCard
import com.smarthome.ui.components.StatusDot
import com.smarthome.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val repository = remember { HomeRepository.getInstance(context) }
    val scope = rememberCoroutineScope()

    val mqttConfig by repository.mqttConfigFlow.collectAsStateWithLifecycle(MqttConfig())
    val connState by repository.connectionState.collectAsStateWithLifecycle(MqttConnectionState.Disconnected)
    val isConnected = connState is MqttConnectionState.Connected

    var serverUri by remember(mqttConfig.serverUri) { mutableStateOf(mqttConfig.serverUri) }
    var deviceId by remember(mqttConfig.deviceId) { mutableStateOf(mqttConfig.deviceId) }
    var productId by remember(mqttConfig.productId) { mutableStateOf(mqttConfig.productId) }
    var deviceSecret by remember(mqttConfig.deviceSecret) { mutableStateOf(mqttConfig.deviceSecret) }
    var ak by remember(mqttConfig.ak) { mutableStateOf(mqttConfig.ak) }
    var sk by remember(mqttConfig.sk) { mutableStateOf(mqttConfig.sk) }
    var iamDomain by remember(mqttConfig.iamDomain) { mutableStateOf(mqttConfig.iamDomain) }
    var projectId by remember(mqttConfig.projectId) { mutableStateOf(mqttConfig.projectId) }
    var showSecret by remember { mutableStateOf(false) }
    var showSk by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MQTT 配置", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                StatusDot(isOnline = isConnected)
            }

            // 连接状态卡片
            GlowCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = if (isConnected) Secondary else TextTertiary,
                isActive = isConnected
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        Icons.Default.Cloud, contentDescription = null,
                        tint = if (isConnected) Secondary else TextTertiary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (connState) {
                                is MqttConnectionState.Connected -> "已连接华为云IoT"
                                is MqttConnectionState.Connecting -> "连接中..."
                                is MqttConnectionState.Disconnected -> "未连接"
                                is MqttConnectionState.Error -> "连接错误"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isConnected) Secondary else TextSecondary
                        )
                        if (connState is MqttConnectionState.Error) {
                            Text(
                                text = (connState as MqttConnectionState.Error).message,
                                style = MaterialTheme.typography.bodySmall, color = Danger
                            )
                        }
                    }
                }
            }

            Text("华为云应用接入配置", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)

            SmartTextField(
                value = serverUri, onValueChange = { serverUri = it },
                label = "服务器地址", placeholder = "ssl://xxxx.iotda-app.cn-north-4.myhuaweicloud.com:8883",
                leadingIcon = Icons.Default.Cloud
            )
            SmartTextField(
                value = deviceId, onValueChange = { deviceId = it },
                label = "设备 ID", placeholder = "输入华为云设备ID",
                leadingIcon = Icons.Default.DevicesOther
            )
            SmartTextField(
                value = iamDomain, onValueChange = { iamDomain = it },
                label = "IAM 账户名", placeholder = "华为云主账号名（如：wsmcfr）",
                leadingIcon = Icons.Default.AccountCircle
            )
            SmartTextField(
                value = ak, onValueChange = { ak = it },
                label = "IAM 用户名", placeholder = "IAM子用户名（如：iot-api）",
                leadingIcon = Icons.Default.VpnKey
            )
            SmartTextField(
                value = sk, onValueChange = { sk = it },
                label = "IAM 密码", placeholder = "华为云控制台登录密码",
                leadingIcon = Icons.Default.Key,
                isPassword = true, showPassword = showSk,
                onTogglePassword = { showSk = !showSk }
            )
            SmartTextField(
                value = projectId, onValueChange = { projectId = it },
                label = "项目 ID", placeholder = "华为云IAM → 我的凭证 → 项目 → cn-north-4",
                leadingIcon = Icons.Default.FolderOpen
            )

            Text("（选填）设备端配置", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            SmartTextField(
                value = productId, onValueChange = { productId = it },
                label = "产品 ID", placeholder = "输入产品ID",
                leadingIcon = Icons.Default.Category
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                val config = MqttConfig(serverUri, deviceId, productId, deviceSecret, ak, sk, iamDomain, projectId)
                                repository.saveMqttConfig(config)
                                repository.connectMqtt(config)
                                snackbarHostState.showSnackbar("配置已保存，正在连接...")
                            } catch (e: Exception) {
                                snackbarHostState.showSnackbar("连接失败: ${e.message}")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Primary.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("保存并连接")
                }
                if (isConnected) {
                    OutlinedButton(
                        onClick = { repository.disconnectMqtt() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Danger.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("断开连接")
                    }
                }
            }

            GlowCard(modifier = Modifier.fillMaxWidth(), glowColor = TextTertiary) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = Primary, modifier = Modifier.size(16.dp))
                        Text("华为云IoT配置说明", style = MaterialTheme.typography.labelMedium, color = Primary)
                    }
                    Text("• IAM账户名：华为云主账号名（我的凭证页查看）", style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                    Text("• IAM用户名：IAM子用户名（在IAM→用户里创建）", style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                    Text("• IAM密码：子用户的登录密码", style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                    Text("• 项目ID：IAM → 我的凭证 → 项目 → cn-north-4", style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                    Text("• 服务器地址保持默认即可（ssl://...cn-north-4...）", style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    onTogglePassword: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = TextSecondary) },
        placeholder = { Text(placeholder, color = TextTertiary) },
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = Primary,
            unfocusedBorderColor = CardBorder,
            cursorColor = Primary,
            focusedContainerColor = CardBackground,
            unfocusedContainerColor = CardBackground
        ),
        shape = RoundedCornerShape(12.dp),
        leadingIcon = leadingIcon?.let { icon ->
            { Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp)) }
        },
        trailingIcon = if (isPassword && onTogglePassword != null) {
            {
                IconButton(onClick = onTogglePassword) {
                    Icon(
                        if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null, tint = TextSecondary
                    )
                }
            }
        } else null,
        visualTransformation = if (isPassword && !showPassword) PasswordVisualTransformation() else VisualTransformation.None,
        singleLine = true
    )
}
