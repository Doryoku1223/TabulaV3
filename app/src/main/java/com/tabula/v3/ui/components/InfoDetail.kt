package com.tabula.v3.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont

/**
 * r652：长说明统一折叠件 —— 默认只占一行「ⓘ 详情」，点开才是全文（两端对齐）。
 *
 * 原 r549 在 NasSyncScreen 私有实现；r652（用户：「顶部备注文字需要折叠，参考其他
 * 浏览器顶部做法，反正要统一」）抽成共享构件，NAS 重复页判定口径等处共用，
 * 以后新增长说明一律走这里，不再各页自写。
 *
 * @param horizontalPadding 行内左右留白。NAS 同步页正文区没有外层缩进，用默认 16dp；
 *   放在已经带 contentPadding 的列表/卡片里传 0.dp，避免双重缩进。
 */
@Composable
fun InfoDetail(
    text: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp
) {
    var expanded by remember { mutableStateOf(false) }
    // r549：折叠按钮 + 展开后的正文是上下两段，显式包 Column。
    Column(modifier.fillMaxWidth()) {
        // r657（用户：「顶部备注文字的折叠按钮，目前是放到左边的，参考其他浏览器顶部的折叠按钮
        // 又是放到右边的」）：折叠入口统一靠右，并补一枚与其它浏览器同款的 ▾ / ▴ 箭头 ——
        // 光把文字靠右看不出「这是可展开的」，箭头才是各页共用的可读信号。
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { expanded = !expanded }
                .padding(horizontal = horizontalPadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            InfoDetailTriggerLabel(expanded = expanded)
        }
        if (expanded) {
            InfoDetailBody(text = text, horizontalPadding = horizontalPadding)
        }
    }
}

/**
 * r669（用户：「详情改到和之前一样，放到可释放 XXG 后面，统一成一行」）：
 * 折叠入口拆成可嵌入的触发器 —— 视觉与设置页的 InfoDetail 完全一致，
 * 但允许放在统计行的末尾，而不是独占一行靠右。
 */
@Composable
fun InfoDetailTrigger(
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InfoDetailTriggerLabel(expanded = expanded)
    }
}

/** 展开后的正文（两端对齐），InfoDetail 与行内触发器共用，保证同一套字号/配色。 */
@Composable
fun InfoDetailBody(
    text: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp
) {
    // r645：展开后的长段落同样两端对齐（以前是普通 Text，右缘参差）。
    JustifiedNoteText(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = LqFont.Caption,
            lineHeight = 16.sp
        ),
        color = LqColor.secondaryText(),
        modifier = modifier.padding(
            start = horizontalPadding,
            end = horizontalPadding,
            bottom = 12.dp
        )
    )
}

@Composable
private fun InfoDetailTriggerLabel(expanded: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            // task: ui-tail-i18n
            if (expanded) stringResource(R.string.id_collapse) else stringResource(R.string.id_expand),
            color = LqColor.AccentBlue,
            fontSize = LqFont.Caption
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = LqColor.AccentBlue,
            modifier = Modifier.size(18.dp)
        )
    }
}
