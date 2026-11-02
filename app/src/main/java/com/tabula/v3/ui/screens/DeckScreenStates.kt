package com.tabula.v3.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors

/**
 * 牌堆页的「加载中 / 空态」两个独立小屏，从 DeckScreen.kt 抽出（夜间主题 3，r130）。
 * 它们自带参数、零状态依赖，抽走纯属给 DeckScreen.kt 减行数——行为一字未改。
 */

@Composable
internal fun LoadingState(
    progress: Float = 0f,
    phase: String = "正在扫描照片...",
    scanned: Int = 0,
    total: Int = 0
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val textColor = if (isDarkTheme) Color.White else TabulaColors.CatBlack
    val secondaryTextColor = if (isDarkTheme) Color(0xFF8E8E93) else Color(0xFF8E8E93)
    val progressBarColor = if (isDarkTheme) Color.White else TabulaColors.CatBlack
    val trackColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)

    // 平滑动画过渡（避免进度条跳动）
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "loading_progress"
    )

    // 构建副标题文字
    val subtitleText = if (total > 0 && progress < 0.8f) {
        val formatter = java.text.NumberFormat.getIntegerInstance()
        "${formatter.format(scanned)} / ${formatter.format(total)}"
    } else {
        null
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 48.dp)
        ) {
            // Logo
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "两清",
                modifier = Modifier.size(100.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // 进度条
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = progressBarColor,
                trackColor = trackColor
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 阶段描述
            Text(
                text = phase,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor
            )

            // 数量副标题（仅扫描阶段显示）
            if (subtitleText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryTextColor
                )
            }
        }
    }
}

/**
 * 空状态
 *
 * 这一屏会把顶栏与底栏一起盖掉，所以必须自带一条出口 —— 之前只在视频范围下给了按钮，
 * 结果完全没授权的用户进来就看不到任何导航，只能杀进程。
 */
@Composable
internal fun EmptyState(
    title: String = "没有找到可整理的媒体",
    hint: String = "多半是还没允许访问照片或视频。到系统「设置 → 应用 → 两清 → 权限」里允许后，" +
        "回到这一页会自动重查一次。",
    actionLabel: String = "打开设置",
    onAction: () -> Unit = {}
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val textColor = if (isDarkTheme) Color.White else TabulaColors.CatBlack

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp)
        ) {
            // Logo
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "两清",
                modifier = Modifier.size(120.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = textColor
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            androidx.compose.material3.Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(0.dp, 0.dp)
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}
