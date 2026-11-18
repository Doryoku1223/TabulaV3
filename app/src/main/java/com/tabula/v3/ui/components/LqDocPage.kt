package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LqFont

/**
 * r602：文档类页面的统一版式（关于 / 支持开发者 / 隐私政策）。
 *
 * 改前三页各写一套：左右边距 20 / 24 / 24dp，正文 bodyMedium 与 lineHeight 22/24sp 混用，
 * 小标题 titleMedium（16sp）与 titleMedium+Bold 混用。翻页时会觉得「不是同一个 App 的说明文档」。
 *
 * 统一口径：
 * - 左右 **20dp**（与设置页内容区同一条竖线）；
 * - 正文 **15sp（LqFont.Body）+ 行高 24sp（1.6 倍）**；
 * - 章节小标题 **17sp（LqFont.Callout）+ SemiBold**；
 * - 章节之间 **20dp**、段落之间 **14dp**；
 * - 末尾留 24dp + 导航栏安全区（滚动内容自带，底部不贴边）。
 */
/** 文档正文样式（15sp / 行高 24sp）。 */
@Composable
fun lqDocBodyStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(
    fontSize = LqFont.Body,
    lineHeight = LqDocTokens.BodyLineHeight
)

/** 文档小标题样式（17sp / SemiBold）。 */
@Composable
fun lqDocHeadingStyle(): TextStyle = MaterialTheme.typography.titleMedium.copy(
    fontSize = LqFont.Callout,
    fontWeight = FontWeight.SemiBold
)

@Composable
fun LqDocPage(
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .verticalScroll(scrollState)
            .padding(horizontal = LqDocTokens.Horizontal),
        horizontalAlignment = horizontalAlignment
    ) {
        content()
        Spacer(
            modifier = Modifier
                .height(LqDocTokens.BottomGap)
                .navigationBarsPadding()
        )
    }
}
