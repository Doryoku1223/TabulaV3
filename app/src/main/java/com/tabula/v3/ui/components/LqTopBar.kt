package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqFont

/**
 * r601：全 App 二级页共用的顶栏。
 *
 * 之前顶栏是**每个页面各写一遍**：设置主页 56dp 高 / 左右 8dp / 标题左对齐，
 * 其余二级页（统计、本地索引、显示设置、教程、关于、支持…）是 12+48＝72dp 高 /
 * 左右 16dp / 标题居中。实测同一台设备上标题中心线相差 22px，从设置进二级页
 * 时标题会「横着跳一下」，横向基准也从 x=169 跳到居中 x=436。
 *
 * 统一口径（用户 2026-11-18 拍板 A）：
 * - 行高 **56dp**（iOS 导航栏高度），左右 **12dp**；
 * - 返回箭头 44dp 触摸区 + 24dp 图标，**标题居中**；
 * - 标题 20sp 粗体（LqFont.Title），被挤压时省略号而不是换行；
 * - 可带一行副标题（如「6 项待处理 · 约 12 MB」「12 个图集 · 340 张照片」），
 *   副标题与标题同块居中，整块垂直居中；
 * - 右侧可挂 `trailing`（宫格切换 / 清空 / 全部重置这类动作），标题区左右各留
 *   52dp 安全边距，避免与返回键、右侧动作重叠。
 */
@Composable
fun LqTopBar(
    title: String,
    textColor: Color,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    secondaryTextColor: Color = textColor.copy(alpha = 0.6f),
    containerColor: Color = Color.Transparent,
    titleAlignment: LqTopBarTitleAlignment = LqTopBarTitleAlignment.CENTER,
    trailing: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            // r856（P2-05 余量）：死高 56dp 在字体 2.0 下把「标题 + 副标题」两行压成一条缝
            // （回收站实测副标题只剩 17px = 6.5dp）。改高度下限：常规字号仍是 56dp，放大时自然长高。
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp)
    ) {
        // 返回：44dp 触摸区（≥ 无障碍下限），图标 24dp，垂直居中。
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(44.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = textColor,
                modifier = Modifier.size(24.dp)
            )
        }

        when (titleAlignment) {
            LqTopBarTitleAlignment.CENTER -> Column(
                // r783：52dp 两侧安全边距在 320dp 屏上吃掉 104dp（返 44 + trailing 44 之外），
                // 标题只剩 ~120dp。窄屏收到 40dp，并把内容限宽居中（宽屏平板不拉满）。
                modifier = Modifier
                    .align(Alignment.Center)
                    .then(Modifier.lqContentWidth())
                    .padding(horizontal = LqResponsive.topBarSideGutter()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TitleText(title, textColor)
                if (subtitle != null) SubtitleText(subtitle, secondaryTextColor)
            }

            LqTopBarTitleAlignment.START -> Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 44.dp),
                horizontalAlignment = Alignment.Start
            ) {
                TitleText(title, textColor)
                if (subtitle != null) SubtitleText(subtitle, secondaryTextColor)
            }
        }

        if (trailing != null) {
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                trailing()
            }
        }
    }
}

@Composable
private fun TitleText(title: String, textColor: Color) {
    Text(
        text = title,
        color = textColor,
        fontSize = LqFont.Title,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun SubtitleText(subtitle: String, color: Color) {
    Text(
        text = subtitle,
        color = color,
        fontSize = LqFont.Caption,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}
