package com.tabula.v3.ui.screens

import com.tabula.v3.ui.theme.LqColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors

/**
 * 牌堆页的「空态」小屏，从 DeckScreen.kt 抽出（夜间主题 3，r130）。
 * 它自带参数、零状态依赖，抽走纯属给 DeckScreen.kt 减行数——行为一字未改。
 * （原本还有个 LoadingState 加载小屏；首屏加载后来改成一行轻提示（DeckScreen "loading" 分支），
 *   组件随之无人调用，r158 删除。）
 */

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
    val textColor = LqColor.primaryText(isDarkTheme)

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
            // r691：裸 Button → LqButton Primary（牌堆空态动作按钮，蓝底白字与全 App 统一）。
            com.tabula.v3.ui.components.LqButton(
                text = actionLabel,
                onClick = onAction,
                tone = com.tabula.v3.ui.components.LqButtonTone.Primary,
                accentColor = LqColor.AccentBlue
            )
        }
    }
}
