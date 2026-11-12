package com.tabula.v3.ui.components.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LqFont

/**
 * 液态玻璃验证卡（r444）。背景是**彩色渐变 + 高对比条纹**——
 * 只有这种背景才能看出「模糊是否实时」「色散是否克制」「菲涅尔是否柔和」。
 * 纯灰底上什么都看不出来。
 */
@Composable
fun IosLiquidGlassDemo(modifier: Modifier = Modifier) {
    val stripes = rememberStripes()

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            text = "iOS Liquid Glass（实时模糊 + 色散 + 菲涅尔）",
            color = Color(0xFF1C1C1E),
            fontSize = LqFont.Caption,
            fontWeight = FontWeight.SemiBold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(22.dp))
        ) {
            IosLiquidGlass(
                background = { StripedBackdrop(stripes) },
                modifier = Modifier.fillMaxSize(),
                spec = LiquidGlassSpec(
                    cornerRadius = 22.dp,
                    blurRadius = 18.dp,
                    tintAlpha = 0.06f,
                    dispersionPx = 1.8f,
                    highlightAlpha = 0.20f
                )
            ) {
                Text(
                    text = "Liquid Glass",
                    color = Color.White,
                    fontSize = LqFont.Callout,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
        Text(
            text = "看三处：条纹在玻璃里变糊（实时模糊）· 边缘有极轻红蓝分离（色散）· 左上柔光（菲涅尔）",
            color = Color(0xFF6B6B70),
            fontSize = LqFont.Micro,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun StripedBackdrop(stripes: List<Float>) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFF6B73C),
                        Color(0xFF68A6E8),
                        Color(0xFF9C6BD6)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center
        ) {
            stripes.forEach { frac ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .width(280.dp * frac)
                            .height(14.dp)
                            .padding(vertical = 4.dp)
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberStripes(): List<Float> =
    androidx.compose.runtime.remember {
        listOf(1f, 0.72f, 0.9f, 0.6f, 0.82f, 0.68f)
    }
