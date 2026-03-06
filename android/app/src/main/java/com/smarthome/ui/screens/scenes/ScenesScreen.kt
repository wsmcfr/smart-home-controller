package com.smarthome.ui.screens.scenes

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smarthome.data.model.SceneMode
import com.smarthome.ui.theme.*
import com.smarthome.viewmodel.ScenesViewModel

data class SceneInfo(
    val mode: SceneMode,
    val color: Color,
    val details: List<String>
)

val sceneInfoList = listOf(
    SceneInfo(
        SceneMode.HOME, SceneHome,
        listOf("开启客厅灯(日常暖白)", "开启空调制冷", "解锁入户门", "展开窗帘")
    ),
    SceneInfo(
        SceneMode.AWAY, SceneAway,
        listOf("关闭所有灯光", "关闭空调", "锁定入户门", "收起窗帘并关窗")
    ),
    SceneInfo(
        SceneMode.SLEEP, SceneSleep,
        listOf("夜间微光蓝色·亮度10%", "关闭入户门", "其余设备保持当前状态")
    ),
    SceneInfo(
        SceneMode.MOVIE, SceneMovie,
        listOf("切换观影灯效(深红色)", "开启 LED 灯带", "其余设备保持当前状态")
    ),
    SceneInfo(
        SceneMode.PARTY, SceneParty,
        listOf("开启彩色律动灯效", "全亮度 LED 灯带", "其余设备保持当前状态")
    )
)

@Composable
fun ScenesScreen(viewModel: ScenesViewModel = viewModel()) {
    val state by viewModel.deviceState.collectAsStateWithLifecycle()
    var expandedScene by remember { mutableStateOf<SceneMode?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(24.dp))
            Text("场景模式", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        }

        state.currentScene?.let { current ->
            val info = sceneInfoList.find { it.mode == current }
            info?.let {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(it.color.copy(alpha = 0.1f))
                        .border(1.dp, it.color.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(it.mode.emoji, fontSize = 20.sp)
                    Text("当前场景: ${it.mode.displayName}", style = MaterialTheme.typography.labelMedium, color = it.color, fontWeight = FontWeight.Bold)
                }
            }
        }

        sceneInfoList.forEach { info ->
            SceneCard(
                info = info,
                isActive = state.currentScene == info.mode,
                isExpanded = expandedScene == info.mode,
                onToggleExpand = { expandedScene = if (expandedScene == info.mode) null else info.mode },
                onActivate = {
                    viewModel.activateScene(info.mode)
                    expandedScene = null
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun SceneCard(
    info: SceneInfo,
    isActive: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onActivate: () -> Unit
) {
    val borderColor = if (isActive) info.color.copy(alpha = 0.7f) else CardBorder
    val bgColor = if (isActive) info.color.copy(alpha = 0.08f) else CardBackground

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(info.mode.emoji, fontSize = 28.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.mode.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isActive) info.color else TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(text = info.mode.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            if (isActive) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = info.color, modifier = Modifier.size(20.dp))
            }
            Icon(
                if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null, tint = TextTertiary, modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(animationSpec = tween(200)),
            exit = shrinkVertically() + fadeOut(animationSpec = tween(200))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = CardBorder)
                Spacer(modifier = Modifier.height(4.dp))
                Text("场景配置:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                info.details.forEach { detail ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(info.color.copy(alpha = 0.7f)))
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onActivate,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = info.color.copy(alpha = 0.2f), contentColor = info.color),
                    border = androidx.compose.foundation.BorderStroke(1.dp, info.color.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isActive) "当前场景" else "启动场景", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
