package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont

/**
 * 分组组头：大标题左 + 张数右（Caption 灰）——r278（方案一）在相册页定稿的层级，
 * r322 对齐到四清单（MediaBrowser 宫格/列表），r328 收敛成这一份，三处共用防再漂移。
 *
 * @param horizontalPadding 相册页与四清单宫格为 12dp，四清单列表行为 4dp（r306 口径各自维持）。
 */
@Composable
fun GroupHeaderRow(
    label: String,
    countText: String,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 12.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = LqFont.Title,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
        if (countText.isNotBlank()) {
            Text(
                text = countText,
                fontSize = LqFont.Caption,
                color = secondaryTextColor
            )
        }
    }
}
