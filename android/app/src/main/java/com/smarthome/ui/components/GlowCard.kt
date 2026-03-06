package com.smarthome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smarthome.ui.theme.*

@Composable
fun GlowCard(
    modifier: Modifier = Modifier,
    glowColor: Color = Primary,
    isActive: Boolean = false,
    cornerRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderColor = if (isActive) glowColor.copy(alpha = 0.6f) else CardBorder
    val cardBg = if (isActive) {
        Brush.linearGradient(
            colors = listOf(
                glowColor.copy(alpha = 0.08f),
                CardBackground
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(CardBackground, CardBackground)
        )
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .background(cardBg)
                .padding(16.dp),
            content = content
        )
    }
}
