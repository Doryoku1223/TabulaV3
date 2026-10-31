package com.liangqing.photos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("没有要整理的 NAS 条目。", color = Color(0xFF8E8E93), fontSize = 15.sp)
        }
        return
    }

    val current = items.getOrNull(index) ?: items.last()
    var message by remember(current.key) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 16.dp)
    ) {
        // 顶部：进度与退出
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${index + 1} / ${items.size}",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                "退出",
                color = Color.White.copy(alpha = 0.8f),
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
                modifier = Modifier.fillMaxWidth(0.9f).fillMaxSize(0.8f),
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
                "上滑：${DeckDisposal.labelFor(current.source)}　下滑：${DeckDisposal.keepLabelFor(current.source)}",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp
            )
            message?.let {
                Text(it, color = Color(0xFFFFD54F), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
            if (busy) {
                Text("正在处理…", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
            if (index >= items.lastIndex) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFFD54F),
                        contentColor = Color(0xFF1A1A1A)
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
