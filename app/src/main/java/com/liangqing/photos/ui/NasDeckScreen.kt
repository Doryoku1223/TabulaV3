package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.deck.DeckDisposal
import com.liangqing.photos.deck.DeckMedia
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * NAS 清单的牌堆整理页。
 *
 * 刻意**不复用** `SwipeableCardStack`：那套组件与本机 `ImageFile`、图集归类、Genie 动画绑得太深，
 * 硬把远端条目塞进去，每一处 `uri`/`id` 的用法都要重新审视。这里只保留整理真正需要的三件事：
 * 看清这一张、左右翻、上下处置 —— 且处置语义按来源分派（隔离区只放回）。
 */
@Composable
fun NasDeckScreen(
    items: List<DeckMedia>,
    index: Int,
    vm: NasSyncViewModel,
    onIndexChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    topBarDisplayMode: com.tabula.v3.data.preferences.TopBarDisplayMode =
        com.tabula.v3.data.preferences.TopBarDisplayMode.INDEX
) {
    val isDarkTheme = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    val textColor = if (isDarkTheme) Color.White else com.tabula.v3.ui.theme.TabulaColors.CatBlack
    val backgroundColor = if (isDarkTheme) Color.Black else Color(0xFFF2F2F7)
    val secondary = Color(0xFF8E8E93)

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize().background(backgroundColor), contentAlignment = Alignment.Center) {
            Text("没有要整理的 NAS 条目。", color = secondary, fontSize = 15.sp)
        }
        return
    }

    val current = items.getOrNull(index) ?: items.last()
    var message by remember(current.key) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // 顶部：与本机同样的"索引/时间 + 待整理数量"版式。
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = when (topBarDisplayMode) {
                        com.tabula.v3.data.preferences.TopBarDisplayMode.DATE ->
                            com.tabula.v3.ui.components.MediaInfoBuilders.formatStamp(current.timeMillis) ?: "时间未知"
                        else -> "${index + 1} / ${items.size}"
                    },
                    color = textColor,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "NAS · " + kindLabel(current),
                    color = secondary,
                    fontSize = 12.sp
                )
            }
            Text(
                "退出",
                color = secondary,
                fontSize = 13.sp,
                modifier = Modifier.clickable { onDismiss() }
            )
        }

        // 卡片
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(current.key) {
                    var dx = 0f
                    var dy = 0f
                    detectDragGestures(
                        onDragStart = { dx = 0f; dy = 0f },
                        onDragEnd = {
                            if (abs(dx) > abs(dy) && abs(dx) > 90f) {
                                val next = if (dx < 0) index + 1 else index - 1
                                if (next in items.indices) onIndexChange(next)
                            } else if (dy < -90f) {
                                // 上滑：按来源处置。
                                val target = current
                                busy = true
                                message = null
                                // 交给 ViewModel 按来源分派（隔离区只放回，不会永久删除）。
                                kotlinx.coroutines.MainScope().launch {
                                    val result = vm.disposeFromDeck(target)
                                    busy = false
                                    message = result
                                }
                                onIndexChange((index + 1).coerceAtMost(items.lastIndex))
                            } else if (dy > 90f) {
                                // 下滑：保留，前进。
                                onIndexChange((index + 1).coerceAtMost(items.lastIndex))
                            }
                        }
                    ) { change, amount ->
                        dx += amount.x
                        dy += amount.y
                        change.consume()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            NasDeckCard(
                item = current,
                vm = vm,
                modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(3f / 4f),
                metadataLines = com.liangqing.photos.deck.DeckMetaText.linesFor(current)
            )
        }

        // 底部：处置提示与结果
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "剩余 ${(items.size - index - 1).coerceAtLeast(0)} 张待整理",
                color = secondary,
                fontSize = 13.sp
            )
            Text(
                "上滑：${DeckDisposal.labelFor(current.source)}　下滑：${DeckDisposal.keepLabelFor(current.source)}",
                color = secondary,
                fontSize = 12.sp
            )
            message?.let {
                Text(it, color = com.tabula.v3.ui.theme.TabulaColors.EyeGold, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
            if (busy) {
                Text("正在处理…", color = secondary, fontSize = 12.sp)
            }
            if (index >= items.lastIndex) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.tabula.v3.ui.theme.TabulaColors.EyeGold,
                        contentColor = com.tabula.v3.ui.theme.TabulaColors.CatBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text("完成", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

/** 卡片上方那行来源名，只写"是哪一类清单"。 */
private fun kindLabel(item: DeckMedia): String = when (item.source) {
    com.liangqing.photos.deck.DeckSource.NAS_ONLY -> "NAS 独有"
    com.liangqing.photos.deck.DeckSource.PHONE_ONLY -> "手机独有"
    com.liangqing.photos.deck.DeckSource.SIZE_MISMATCH -> "大小不同"
    com.liangqing.photos.deck.DeckSource.QUARANTINE -> "隔离区"
    com.liangqing.photos.deck.DeckSource.LOCAL -> "本机"
}
