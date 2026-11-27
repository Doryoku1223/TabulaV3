package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont

/**
 * r750：全 App 统一的**多选态顶栏**（取消 + 已选 N + 可选全选）。
 *
 * 收口前四处各写一遍：四清单页 / NAS 重复组 / 相册详情 / 回收站。
 * r307/r374 已把四清单与 NAS 重复组的观感拍板一致（56dp、8dp 左右、Rounded.Close +
 * CLOSE_OFFSET、Callout SemiBold、AccentBlue 全选）；相册与回收站还留着字号/居中的历史差异。
 *
 * 这一轮**只合实现、不改观感**：默认值就是四清单口径，另两处通过参数显式保留原样。
 * 将来要统一观感时，只需删掉调用点的覆盖参数，不必再翻四份代码。
 *
 * @param countUnit 计数单位（四清单/相册/回收站「项」，NAS 重复组「组」）
 * @param selectAllLabel 非空则渲染全选按钮（回收站没有）
 * @param centerCount 回收站刻意让计数居中（左右各留 48dp 占位）
 */
@Composable
fun LqSelectionTopBar(
    selectedCount: Int,
    onCancel: () -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier,
    // task: i18n-tail-2：默认单位走资源；调用点（NAS 重复组）本来就传资源键。
    countUnit: String = stringResource(R.string.stb_unit),
    selectAllLabel: String? = null,
    onToggleSelectAll: (() -> Unit)? = null,
    titleFontSize: TextUnit = LqFont.Callout,
    closeIcon: ImageVector = Icons.Rounded.Close,
    closeIconOffset: Dp = PageInsets.CLOSE_OFFSET,
    centerCount: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = PageInsets.TOP_BAR_HORIZONTAL),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onCancel) {
            Icon(
                imageVector = closeIcon,
                contentDescription = stringResource(R.string.common_cancel),
                tint = textColor,
                modifier = Modifier
                    .size(24.dp)
                    .offset(x = closeIconOffset)
            )
        }
        Text(
            text = stringResource(R.string.stb_selected, selectedCount, countUnit),
            color = textColor,
            fontSize = titleFontSize,
            fontWeight = FontWeight.SemiBold,
            textAlign = if (centerCount) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.weight(1f)
        )
        if (selectAllLabel != null && onToggleSelectAll != null) {
            TextButton(onClick = onToggleSelectAll) {
                Text(
                    text = selectAllLabel,
                    color = LqColor.AccentBlue,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.Medium
                )
            }
        } else if (centerCount) {
            // 与左图标等宽占位，让计数真正居中（回收站原来的做法）
            Spacer(Modifier.width(48.dp))
        }
    }
}
