package com.liangqing.photos.ui

import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.deck.DeckMedia
import com.tabula.v3.ui.theme.LqFont
import kotlin.math.abs
import kotlinx.coroutines.launch
import com.tabula.v3.ui.theme.LqColor

/**
 * 悬浮「卡片/图库」切换器占掉的高度。
 *
 * 本机卡片页的"N 张待整理"与切换器是上下两段、互不相压（实测：计数在上，切换器在下）。
 * NAS 整理页原来没有让位，于是"剩余 N 张待整理"正好被切换器盖住 —— 两张截图叠在一起。
 * 数值 = 切换器外层 24dp 底部内边距 + 切换器本体约 44dp + 与计数之间的 24dp 间隔。
 */
private val BOTTOM_TOGGLE_CLEARANCE = 92.dp

/**
 * NAS 清单的牌堆整理页。
 *
 * 刻意**不复用** `SwipeableCardStack`：那套组件与本机 `ImageFile`、图集归类、Genie 动画绑得太深，
 * 硬把远端条目塞进去，每一处 `uri`/`id` 的用法都要重新审视。这里只保留整理真正需要的三件事：
 * 看清这一张、左右翻、上下处置 —— 且处置语义按来源分派（隔离区只放回）。
 */
@Composable
// r519（ComposeModifierReused 审查）：modifier 挂在两个**互斥分支**——空态 Box（return
// 提前退出）与主体 Column，同帧只挂一个节点，非 r479「同帧双挂」崩溃模式。
// 静态分析看不出 return 互斥，显式抑制并留证。
@Suppress("ComposeModifierReused")
fun NasDeckScreen(
    items: List<DeckMedia>,
    index: Int,
    vm: NasSyncViewModel,
    onIndexChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    topBarDisplayMode: com.tabula.v3.data.preferences.TopBarDisplayMode =
        com.tabula.v3.data.preferences.TopBarDisplayMode.INDEX,
    /** 右上角「隔离区」：牌堆里上滑就是把 NAS 那份搬进隔离区，这个入口与回收站同义。 */
    onOpenQuarantine: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val isDarkTheme = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    val textColor = LqColor.primaryText(isDarkTheme)
    val backgroundColor = LqColor.background(isDarkTheme)
    val secondary = LqColor.secondaryText()

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize().background(backgroundColor), contentAlignment = Alignment.Center) {
            Text("没有要整理的 NAS 条目。", color = secondary, fontSize = LqFont.Body)
        }
        return
    }

    val current = items.getOrNull(index) ?: items.last()
    var message by remember(current.key) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // 叠在后面的两张占位：与本机 ImageCardPlaceholder 同一个浅灰，
    // 深色底上这张浅灰露出来，就是"后面还压着几张"的视觉信号。
    val placeholderColor = Color(0xFFE8E8E8)
    val iconButtonBg = LqColor.elevatedControl(isDarkTheme)
    val iconButtonFg = LqColor.onElevatedControl(isDarkTheme)

    Column(
        modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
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
                // 字号与格式逐条对齐本机卡片页的 TopBar：
                // 索引模式 36sp 显示 "N/M"，日期模式 32sp 显示 "yyyy MMM"（如 "2026 Oct"）。
                // 不再在标题下面写「NAS · 隔离区」：卡片左上角已经有来源角标，
                // 两处同时写同一件事，还会让顶栏比本机页高出一行（用户逐页对照挑的就是这种）。
                Text(
                    text = when (topBarDisplayMode) {
                        com.tabula.v3.data.preferences.TopBarDisplayMode.DATE ->
                            topBarDateText(current.timeMillis)
                        else -> "${index + 1}/${items.size}"
                    },
                    color = textColor,
                    fontSize = if (topBarDisplayMode == com.tabula.v3.data.preferences.TopBarDisplayMode.DATE) LqFont.Display else LqFont.Hero,
                    fontWeight = FontWeight.Bold
                )
            }
            // 本机卡片页右上角是一组 44dp 圆角图标按钮（图集/回收站/设置）。这里给出
            // 功能上真正对应的三个：隔离区（上滑的目的地）、设置、退出。
            // 只放一个 ✕ 会让同一位置的控件在两页之间长得不一样。
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.tabula.v3.ui.components.ActionIconButton(
                    icon = Icons.Outlined.Delete,
                    contentDescription = "隔离区",
                    onClick = onOpenQuarantine,
                    backgroundColor = iconButtonBg,
                    iconColor = iconButtonFg
                )
                com.tabula.v3.ui.components.ActionIconButton(
                    icon = Icons.Outlined.Settings,
                    contentDescription = "设置",
                    onClick = onOpenSettings,
                    backgroundColor = iconButtonBg,
                    iconColor = iconButtonFg
                )
                com.tabula.v3.ui.components.ActionIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "退出整理",
                    onClick = onDismiss,
                    backgroundColor = iconButtonBg,
                    iconColor = iconButtonFg
                )
            }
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
            // 三层叠放，几何与本机 SwipeableCardStack 一致：后一张 +8°/右偏、前一张 -8°/左偏，各自略缩。
            // 侧位用浅灰占位卡（本机侧位放的是真缩略图，这里为了不额外拉两张远端图，
            // 只在**该有侧位**时露一张占位）—— "有侧位"的判据照抄本机：
            // 有前/后一张，或者清单 >= 3 项时本机也会补一张占位。
            val showPrevSlot = index > 0 || items.size >= 3
            val showNextSlot = index < items.lastIndex || items.size >= 3
            if (showPrevSlot) {
                Box(
                    Modifier
                        .fillMaxWidth(0.85f)
                        .aspectRatio(3f / 4f)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin.Center
                            scaleX = 0.90f
                            scaleY = 0.90f
                            translationX = -24.dp.toPx()
                            rotationZ = -8f
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(placeholderColor)
                )
            }
            if (showNextSlot) {
                Box(
                    Modifier
                        .fillMaxWidth(0.85f)
                        .aspectRatio(3f / 4f)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin.Center
                            scaleX = 0.95f
                            scaleY = 0.95f
                            translationX = 24.dp.toPx()
                            rotationZ = 8f
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(placeholderColor)
                )
            }
            NasDeckCard(
                item = current,
                vm = vm,
                modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(3f / 4f),
                metadataLines = com.liangqing.photos.deck.DeckMetaText.linesFor(current)
            )
        }

        // 底部：处置提示与结果。整块上移到悬浮切换器上方 —— 本机卡片页里
        // "N 张待整理"和"卡片/图库"是上下两段，这里原来两者叠在同一个高度。
        //
        // 也不再写「上滑：…　下滑：…」那一行：本机卡片页没有这一行，加上去整页就多一段。
        // 上滑各自动哪一侧，在「整理范围 → NAS」选清单时已经逐条写明；卡片左上角的来源角标
        // 也一直标着"这一张来自哪份清单"。动作结果在下面 message 里当场回显。
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = BOTTOM_TOGGLE_CLEARANCE),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 与本机卡片页同一句文案、同一套字距/透明度。
            Text(
                "${(items.size - index - 1).coerceAtLeast(0)} 张待整理",
                color = textColor.copy(alpha = 0.5f),
                fontSize = LqFont.Caption,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.sp
            )
            message?.let {
                Text(it, color = com.tabula.v3.ui.theme.TabulaColors.EyeGold, fontSize = LqFont.Caption, fontWeight = FontWeight.Medium)
            }
            if (busy) {
                Text("正在处理…", color = secondary, fontSize = LqFont.Caption)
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
                    Text("完成", fontWeight = FontWeight.Bold, fontSize = LqFont.Caption)
                }
            }
        }
    }
}

/**
 * 顶栏的日期写法，与 `TopBar.formatDateForTopBar` 一致（`yyyy MMM`，英文月份）。
 * 本机卡片页在「顶部显示 = 日期」时就是 `2026 Oct`，NAS 页原来打完整时间戳，
 * 同一位置两种写法。拿不到时间就退回索引，绝不空着。
 */
private fun topBarDateText(millis: Long?): String {
    if (millis == null || millis <= 0L) return "时间未知"
    return java.text.SimpleDateFormat("yyyy MMM", java.util.Locale.ENGLISH).format(java.util.Date(millis))
}
