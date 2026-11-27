package com.tabula.v3.ui.screens

import com.tabula.v3.ui.theme.LqColor
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.res.stringResource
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
    // task: i18n-tail-2：默认值走资源（Composable 默认参数里的 stringResource 是允许的）。
    title: String = stringResource(R.string.dss_empty_title),
    hint: String = stringResource(R.string.dss_empty_hint),
    actionLabel: String = stringResource(R.string.dss_open_settings),
    onAction: () -> Unit = {}
) {
    // r755：观感统一到共享 EmptyStateView —— App Logo 走 header 槽，保留全屏居中。
    com.tabula.v3.ui.components.EmptyStateView(
        icon = Icons.Outlined.Info,
        title = title,
        description = hint,
        actionText = actionLabel,
        onAction = onAction,
        fullScreen = true,
        horizontalPadding = 32.dp,
        titleStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        header = {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(120.dp)
            )
        }
    )
}
