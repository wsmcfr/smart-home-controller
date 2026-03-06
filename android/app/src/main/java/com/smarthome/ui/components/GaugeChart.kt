package com.smarthome.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smarthome.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GaugeChart(
    value: Float,
    minValue: Float,
    maxValue: Float,
    unit: String,
    label: String,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    activeColor: Color = Primary,
    warningThreshold: Float? = null
) {
    val animatedValue by animateFloatAsState(
        targetValue = value,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "gauge"
    )

    val progress = ((animatedValue - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
    val sweepAngle = 240f * progress
    val startAngle = 150f

    val gaugeColor = when {
        warningThreshold != null && animatedValue >= warningThreshold -> Warning
        progress > 0.7f -> Warning
        else -> activeColor
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasSize = this.size
                val strokeWidth = 12.dp.toPx()
                val radius = (canvasSize.minDimension - strokeWidth) / 2f
                val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f)
                val arcSize = Size(radius * 2f, radius * 2f)
                val topLeft = Offset(center.x - radius, center.y - radius)

                // 背景弧
                drawArc(
                    color = SurfaceVariant,
                    startAngle = startAngle,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokeWidth, cap = StrokeCap.Round)
                )

                // 进度弧
                if (sweepAngle > 0f) {
                    drawArc(
                        color = gaugeColor,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round)
                    )

                    // 发光末端点
                    val endAngleRad = Math.toRadians((startAngle + sweepAngle).toDouble())
                    val endX = center.x + radius * cos(endAngleRad).toFloat()
                    val endY = center.y + radius * sin(endAngleRad).toFloat()
                    drawCircle(
                        color = gaugeColor,
                        radius = strokeWidth / 2f,
                        center = Offset(endX, endY)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (value == 0f) "--" else "%.1f".format(animatedValue),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = gaugeColor
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
    }
}
