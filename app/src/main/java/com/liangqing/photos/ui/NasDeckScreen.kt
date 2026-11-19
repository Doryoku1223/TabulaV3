package com.liangqing.photos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liangqing.photos.app.NasSyncViewModel
import com.liangqing.photos.deck.DeckMedia
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.RemoteViewerEntry
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.ViewerSwipeHints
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
 * r651（用户报障「没有和整理手机相册共用一个牌堆」）—— 这一轮把**体验层**补齐成与手机牌堆一致：
 * 1. **点卡片看大图 + EXIF**：走与相册页 / 重复页同一个 `SwipeableViewerOverlay`，
 *    远端条目的信息面板由 `MediaInfoReader.readRemoteImage` 现读 EXIF（尺寸 / 相机 / 坐标都全）。
 * 2. **系统返回手势退出**：`BackHandler`，不用再去点右上角的 ✕。
 * 3. **卡片显示地点**：与手机牌堆同一个开关；NAS 侧从文件头读 EXIF GPS 再反查地名，
 *    写在同一行「日期 · 地点」上。视频如实不给（GPS 在 moov 里，不为一行地点拉整段）。
 * 4. **拖动反馈**：位移 / 旋转与手机牌堆同量级，松手回弹。
 *
 * 数据层仍是两个适配器：手机侧是 MediaStore 的 `ImageFile`（content:// + 本地解码），
 * 这里是把 WebDAV 字节按需拉取。卡片外观、手势、查看器、元数据四条都已经同源。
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
    onOpenSettings: () -> Unit = {},
    /** r651：与手机牌堆共用的「卡片显示地点」开关（设置里那一枚）。 */
    showCardLocation: Boolean = false
) {
    val isDarkTheme = com.tabula.v3.ui.theme.LocalIsDarkTheme.current
    val textColor = LqColor.primaryText(isDarkTheme)
    val backgroundColor = LqColor.background(isDarkTheme)
    val secondary = LqColor.secondaryText()
    val scope = rememberCoroutineScope()

    // r651：系统返回 = 退出整理（与手机牌堆同一个习惯），不再只能点右上角的 ✕。
    // 放在提前 return 之前，保证组合结构稳定。
    BackHandler { onDismiss() }

    if (items.isEmpty()) {
        Box(modifier.fillMaxSize().background(backgroundColor), contentAlignment = Alignment.Center) {
            Text("没有要整理的 NAS 条目。", color = secondary, fontSize = LqFont.Body)
        }
        return
    }

    val current = items.getOrNull(index) ?: items.last()
    // 回执不跟着 current.key 重置：在查看器里上滑处置后卡片已经翻到下一张，回执还得留着让人看见。
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // 查看器：非 null = 打开，值为点击时的卡片位置（入场动画从缩略图放大）。
    var viewing by remember { mutableStateOf<SourceRect?>(null) }
    var cardRect by remember { mutableStateOf(SourceRect()) }
    // 拖动反馈：与手机牌堆同量级的位移与旋转，松手回弹。
    var dragX by remember(current.key) { mutableFloatStateOf(0f) }
    var dragY by remember(current.key) { mutableFloatStateOf(0f) }

    // 叠在后面的两张占位：与本机 ImageCardPlaceholder 同一个浅灰，
    // 深色底上这张浅灰露出来，就是"后面还压着几张"的视觉信号。
    val placeholderColor = Color(0xFFE8E8E8)
    val iconButtonBg = LqColor.elevatedControl(isDarkTheme)
    val iconButtonFg = LqColor.onElevatedControl(isDarkTheme)

    // 传两个取数回调而不是 VM 本体：否则就成了「VM 从页面转发到另一个 Composable」，
    // detekt 的 ViewModelForwarding 会拦住（也确实不该让地点解析绑死在这个 ViewModel 上）。
    val place = rememberNasPlace(
        item = current,
        enabled = showCardLocation,
        urlFor = { path -> vm.urlFor(path) },
        authProvider = { vm.authHeader() }
    )
    val metadataLines = com.liangqing.photos.deck.DeckMetaText.linesFor(current).let { (first, second) ->
        val withPlace = if (place.isNullOrBlank()) {
            first
        } else {
            com.tabula.v3.ui.util.CardMetadata.line1(first.orEmpty(), place)
        }
        withPlace to second
    }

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
                                scope.launch {
                                    val result = vm.disposeFromDeck(target)
                                    busy = false
                                    message = result
                                }
                                onIndexChange((index + 1).coerceAtMost(items.lastIndex))
                            } else if (dy > 90f) {
                                // 下滑：保留，前进。
                                onIndexChange((index + 1).coerceAtMost(items.lastIndex))
                            }
                            dragX = 0f
                            dragY = 0f
                        },
                        onDragCancel = { dragX = 0f; dragY = 0f }
                    ) { change, amount ->
                        dx += amount.x
                        dy += amount.y
                        dragX += amount.x
                        dragY += amount.y
                        change.consume()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // 三层叠放，几何与本机 SwipeableCardStack 一致：后一张 +8°/右偏、前一张 -8°/左偏，各自略缩。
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
                urlFor = { path -> vm.urlFor(path) },
                authHeader = { vm.authHeader() },
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .aspectRatio(3f / 4f)
                    // 拖动反馈：手机牌堆是跟手位移 + 小幅旋转，这里同量级。
                    .graphicsLayer {
                        translationX = dragX
                        translationY = dragY
                        rotationZ = if (size.width > 0) (dragX / size.width) * 10f else 0f
                    }
                    .onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInRoot()
                        cardRect = SourceRect(
                            x = bounds.left,
                            y = bounds.top,
                            width = bounds.width,
                            height = bounds.height
                        )
                    }
                    // r651：点卡片看大图（查看器里带 EXIF、可左右翻、可上滑隔离）——
                    // 与手机牌堆的「点卡片 → 查看器」同一条路。
                    .pointerInput(current.key) {
                        detectTapGestures(onTap = { viewing = cardRect })
                    },
                metadataLines = metadataLines
            )
        }

        // 底部：处置提示与结果。
        // r641b（用户报障③）：查看器背景是 95% 黑（baseAlpha=progress*0.95，入场动画用）——
        // 底部亮色提示（金色回执/白字）会透过 5% 与查看器自己的详情胶囊视觉重叠（用户实锤）。
        // 查看器打开时整块隐藏；其他页面底部是图片网格没有这个问题，全局查看器背景不动。
        if (viewing == null) Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = BOTTOM_TOGGLE_CLEARANCE),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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

    // r641b（用户报障③）：查看器从带 padding 的 Column 里移出到函数顶层——
    // 原来困在 Column（horizontal 20dp + navigationBarsPadding）内，fillMaxSize 只占
    // 卡片区的剩余高度，牌堆顶栏与底部胶囊提示不被盖住，与查看器自己的详情胶囊
    // 重叠（用户实锤）。移出后 overlay 撑满整个屏幕，正常全屏遮盖。
    viewing?.let { rect ->
        val targetPx = with(LocalDensity.current) { THUMB_TARGET_DP.dp.toPx().toInt() }
        SwipeableViewerOverlay(
            viewerState = SwipeableViewerState(
                images = emptyList(),
                initialIndex = index,
                sourceRect = rect,
                remoteItems = items.map { item ->
                    val path = item.primaryNasPath
                    val url = path?.let { runCatching { vm.urlFor(it) }.getOrNull() }.orEmpty()
                    // 手机独有清单里的条目没有 NAS 路径：带 localUri，查看器走本地 EXIF 管线。
                    val localUri = item.phoneUris.firstOrNull()?.let { android.net.Uri.parse(it) }
                    RemoteViewerEntry(
                        key = item.key,
                        displayName = item.displayName,
                        url = url,
                        authHeader = if (url.isNotEmpty()) vm.authHeader() else null,
                        facts = FileFacts(
                            name = item.displayName,
                            sizeBytes = item.sizeBytes,
                            modifiedMillis = item.timeMillis,
                            folder = path?.let { folderTail(it, isFilePath = true) },
                            path = path ?: item.phoneUris.firstOrNull()
                        ),
                        preview = if (url.isNotEmpty()) cachedThumbnail(url, targetPx) else null,
                        localUri = localUri
                    )
                }
            ),
            onDismiss = { viewing = null },
            swipeHints = ViewerSwipeHints.NasQuarantine,
            onDeleteEntry = { entry ->
                val target = items.firstOrNull { it.key == entry.key }
                if (target != null && !busy) {
                    busy = true
                    message = null
                    scope.launch {
                        val result = vm.disposeFromDeck(target)
                        busy = false
                        message = result
                        viewing = null
                        onIndexChange((index + 1).coerceAtMost(items.lastIndex))
                    }
                }
            }
        )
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
