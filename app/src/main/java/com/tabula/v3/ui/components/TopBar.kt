package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.AlbumCleanupDisplayMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.components.PhysicalLiquidGlassBox
import com.tabula.v3.ui.components.PhysicalLiquidGlassConfig
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqSurfaceTone

/**
 * 顶部栏组件
 *
 * 显示：进度指示 (2/15) 或 时间 (2023 Jul) | 图集选择 | 回收站图标 | 设置图标
 *
 * @param currentIndex 当前索引（0-based）
 * @param totalCount 总数量
 * @param currentImage 当前图片（用于获取时间）
 * @param displayMode 显示模式（索引或时间）
 * @param onTrashClick 回收站按钮点击
 * @param onSettingsClick 设置按钮点击
 * @param onTrashButtonBoundsChanged 回收站按钮位置变化回调（用于Genie动画目标点）
 * @param isAlbumCleanupMode 是否处于图集清理模式
 * @param albumCleanupName 图集清理模式下的图集名称
 * @param albumCleanupTotalGroups 图集清理模式下的总组数
 * @param albumCleanupRemainingGroups 图集清理模式下的剩余组数
 * @param albumCleanupTotalImages 图集清理模式下的总照片数
 * @param albumCleanupRemainingImages 图集清理模式下的剩余照片数
 * @param albumCleanupDisplayMode 图集清理显示模式（组/张）
 * @param onAlbumCleanupDisplayModeToggle 点击切换显示模式的回调
 * @param onAlbumCleanupClick 图集选择按钮点击回调
 * @param modifier 外部修饰符
 */
/** r619：图集清理模式一组 10 参收容器（private，签名由 wrapper 保留，调用点不动；口径同 r612 YearMonthPanelParams）。 */
private class TopBarCleanupParams(
    val isAlbumCleanupMode: Boolean = false,
    val albumCleanupName: String? = null,
    val albumCleanupTotalGroups: Int = 0,
    val albumCleanupRemainingGroups: Int = 0,
    val albumCleanupTotalImages: Int = 0,
    val albumCleanupRemainingImages: Int = 0,
    /** r703（用户拍板批次组）：「共/剩余 X 组」按批次大小换算。 */
    val batchSize: Int = 15,
    val albumCleanupDisplayMode: AlbumCleanupDisplayMode = AlbumCleanupDisplayMode.GROUPS,
    val onAlbumCleanupDisplayModeToggle: (() -> Unit)? = null,
    val onAlbumCleanupClick: (() -> Unit)? = null,
    /** r233：「重复照片清理」入口（专项清理），与「选择图集」并排。 */
    val onDuplicateCleanupClick: (() -> Unit)? = null
)

@Composable
fun TopBar(
    currentIndex: Int,
    totalCount: Int,
    // r660：两个必填回调挪到默认参数之前 —— lint 的 ComposeParameterOrder 要求无默认值的参数
    // 不能跟在有默认值的后面（两个调用点都用具名实参，顺序调整不影响它们）。
    onTrashClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentImage: ImageFile? = null,
    // r660：统一牌堆里的 NAS 卡片没有 ImageFile。顶部显示 = 时间时用它（毫秒，与
    // currentImage.dateModified 同一个含义），两种来源共用同一个格式化函数与字号。
    currentTimeMillis: Long? = null,
    /** r665：回收站按钮上的来源徽标（手机=Smartphone / NAS=Cloud）—— 用户拍板要一眼看出这一下去哪。 */
    trashBadge: ImageVector? = null,
    displayMode: TopBarDisplayMode = TopBarDisplayMode.INDEX,
    onTrashButtonBoundsChanged: ((Rect) -> Unit)? = null,
    // 图集清理模式参数
    isAlbumCleanupMode: Boolean = false,
    albumCleanupName: String? = null,
    albumCleanupTotalGroups: Int = 0,
    albumCleanupRemainingGroups: Int = 0,
    albumCleanupTotalImages: Int = 0,
    albumCleanupRemainingImages: Int = 0,
    batchSize: Int = 15,
    albumCleanupDisplayMode: AlbumCleanupDisplayMode = AlbumCleanupDisplayMode.GROUPS,
    onAlbumCleanupDisplayModeToggle: (() -> Unit)? = null,
    onAlbumCleanupClick: (() -> Unit)? = null,
    // r233：「重复照片清理」入口（专项清理），与「选择图集」并排。
    // （行注释而不是 KDoc：KDoc 夹在参数之间会让 lint 解析参数列表错位。）
    onDuplicateCleanupClick: (() -> Unit)? = null
) {
    TopBarContent(
        currentIndex = currentIndex,
        totalCount = totalCount,
        currentImage = currentImage,
        currentTimeMillis = currentTimeMillis,
        trashBadge = trashBadge,
        displayMode = displayMode,
        onTrashClick = onTrashClick,
        onSettingsClick = onSettingsClick,
        onTrashButtonBoundsChanged = onTrashButtonBoundsChanged,
        cleanup = TopBarCleanupParams(
            isAlbumCleanupMode = isAlbumCleanupMode,
            albumCleanupName = albumCleanupName,
            albumCleanupTotalGroups = albumCleanupTotalGroups,
            albumCleanupRemainingGroups = albumCleanupRemainingGroups,
            albumCleanupTotalImages = albumCleanupTotalImages,
            albumCleanupRemainingImages = albumCleanupRemainingImages,
            batchSize = batchSize,
            albumCleanupDisplayMode = albumCleanupDisplayMode,
            onAlbumCleanupDisplayModeToggle = onAlbumCleanupDisplayModeToggle,
            onAlbumCleanupClick = onAlbumCleanupClick,
            onDuplicateCleanupClick = onDuplicateCleanupClick
        ),
        modifier = modifier
    )
}

/** r619：重函数体（原 176 寄存器收窄——cleanup 组 10 参经由容器引用，不再全程存活）。 */
@Composable
private fun TopBarContent(
    currentIndex: Int,
    totalCount: Int,
    currentImage: ImageFile?,
    currentTimeMillis: Long?,
    trashBadge: ImageVector?,
    displayMode: TopBarDisplayMode,
    onTrashClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onTrashButtonBoundsChanged: ((Rect) -> Unit)?,
    cleanup: TopBarCleanupParams,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val textColor = LqColor.primaryText(isDarkTheme)
    val buttonBgColor = LqColor.elevatedControl(isDarkTheme)
    val buttonIconColor = LqColor.onElevatedControl(isDarkTheme)
    val accentColor = LqColor.AccentBlue
    // r782（用户报障「备用机小屏，界面打挤，尤其牌堆顶部」）：顶栏原来是「日期 + 4 枚 44dp 图标」
    // 无任何窄屏分支 —— 360dp 的机器上 200dp 图标 + 20dp 左边距直接把日期挤到图标上。
    // 窄屏（< 400dp）收一档：图标 44→40、间距 8→6（省 24dp），日期字号降一级。
    // r783：断点与尺寸收敛到 `LqResponsive`（全 App 唯一来源）——这里原来自己写了个 `< 400`，
    // 两套断点各写各的，迟早分叉。字号仍按 compact 降一级。
    val compactTopBar = LqResponsive.isCompact()
    val actionSize = LqResponsive.actionSize()
    val actionGap = LqResponsive.actionGap()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                // r786（用户：牌堆顶部两边对齐）：宽屏时左右各补 (屏宽−640)/2，
                // 日期与图标不再各贴屏幕两端；其余档位补白为 0dp，行为与之前完全一致。
                start = PageInsets.CONTENT_HORIZONTAL + LqResponsive.deckSideGutter(),
                top = 12.dp,
                end = PageInsets.TOP_BAR_END_ACTION + LqResponsive.deckSideGutter(),
                bottom = 12.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧：索引/时间 或 图集清理进度
        if (cleanup.isAlbumCleanupMode && cleanup.albumCleanupName != null) {
            // 图集清理模式：显示图集名称和进度（点击可切换显示模式）
            // r379 有意不加 bearing offset：左文字是任意图集名，没有固定字形内缩可抵消。
            androidx.compose.foundation.layout.Column(
                // r711（用户报障「选的图集/时间多了四个按钮被挤没」）：左块原来不限宽
                // （SpaceBetween 下名称+组数一长就把右侧四个图标挤出屏）。占满剩余宽度，
                // 名称超长省略号截断；右侧图标组不再收缩。
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,  // 禁用点击反馈效果
                    onClick = {
                        HapticFeedback.lightTap(context)
                        cleanup.onAlbumCleanupDisplayModeToggle?.invoke()
                    }
                )
            ) {
                Text(
                    text = cleanup.albumCleanupName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Headline
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                // 根据显示模式显示组数或照片数
                // 照片模式下，剩余数需要减去当前批次已滑过的数量，实现实时更新
                val displayRemainingImages = (cleanup.albumCleanupRemainingImages - currentIndex).coerceAtLeast(0)
                // r703（用户拍板「改成批次组」）：「组」不再显示相似分析组——相似组在大图集下
                // ≈ 张数（每张孤立照片单独成组，Screenshots 5602 张显示 5397 组），对用户
                // 毫无参考价值且与「每组 15 张」的直觉对不上。改按批次大小换算：
                // 共 = ceil(总张数/每组张数)、剩余 = ceil(实时剩余张数/每组张数)。
                // 引擎与持久化的相似组数据不动（SIMILAR 推荐模式的组推进语义仍在），只改显示口径。
                val batchGroupSize = cleanup.batchSize.coerceAtLeast(1)
                val totalBatchGroups = (cleanup.albumCleanupTotalImages + batchGroupSize - 1) / batchGroupSize
                val remainingBatchGroups = (displayRemainingImages + batchGroupSize - 1) / batchGroupSize
                val statsText = when (cleanup.albumCleanupDisplayMode) {
                    // task: ui-tail-i18n
                    AlbumCleanupDisplayMode.GROUPS ->
                        // task: plurals
                        pluralStringResource(R.plurals.tb_cleanup_groups, totalBatchGroups, totalBatchGroups, remainingBatchGroups)
                    AlbumCleanupDisplayMode.PHOTOS ->
                        pluralStringResource(
                            R.plurals.tb_cleanup_photos,
                            cleanup.albumCleanupTotalImages,
                            cleanup.albumCleanupTotalImages,
                            displayRemainingImages
                        )
                }
                Text(
                    text = statsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.6f),
                    fontSize = LqFont.Caption
                )
            }
        } else {
            // 普通模式：显示索引或时间
            when (displayMode) {
                TopBarDisplayMode.INDEX -> {
                    // r728：空批（退出大图后 items 清空）原样显示「1/0」很怪——占位「--」。
                    Text(
                        text = if (totalCount <= 0) "--" else "${currentIndex + 1}/$totalCount",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compactTopBar) LqFont.Display else LqFont.Hero
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        // r782：窄屏必须把这些「左块」限制成"占剩余宽度"，否则 4 枚图标会被挤出去
                        //（r711 在清理模式分支踩过同一个坑，这里补齐普通模式的两支）。
                        modifier = Modifier
                            .weight(1f)
                            .offset(x = PageInsets.DECK_INDEX_OFFSET)
                    )
                }
                TopBarDisplayMode.DATE -> {
                    // r660：本机取 `dateModified`；统一牌堆的 NAS 卡片从 `currentTimeMillis` 进来。
                    // 两个来源都只认「能当毫秒用的正数」，拿不到就退回索引（与本机原有行为一致）。
                    val dateTimestamp = (currentImage?.dateModified ?: currentTimeMillis)
                        ?.takeIf { it > 0L }
                    val dateText = dateTimestamp
                        ?.let { timestamp -> formatDateForTopBar(timestamp) }
                        // r883（真机 P1-6）：空批（选了 0 项的清单直接开始整理）原来这里没有空值保护，
                        // 渲染出「1/0」。与上方 INDEX 分支同一口径：空批显占位。
                        ?: if (totalCount <= 0) "--" else "${currentIndex + 1}/$totalCount"

                    val dateStyle = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compactTopBar) LqFont.Headline else LqFont.Display
                    )
                    val dateModifier = Modifier
                        .weight(1f)
                        .offset(x = PageInsets.DECK_DATE_OFFSET)

                    if (dateTimestamp != null) {
                        // r887（R878 P1-5）：320dp×2.0 下日期被渲染成「2023…」——月份整个丢了，
                        // 只剩年份 + 省略号，等于零信息。这里改成「按剩余宽度退让字号」的单行标题：
                        // 先按令牌字号量宽，装不下就按 10% 递减，最低到 45%，保证「2023 Feb」
                        // 整体可见（不截断、不出省略号）。1.0 字号 / 400dp 下第一档就装得下，
                        // 渲染与改动前逐像素一致。
                        FitSingleLineText(
                            text = dateText,
                            style = dateStyle,
                            color = textColor,
                            modifier = dateModifier
                        )
                    } else {
                        Text(
                            text = dateText,
                            style = dateStyle,
                            color = textColor,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = dateModifier
                        )
                    }
                }
            }
        }

        // 右侧图标按钮组（r827：从 TopBarContent 抽成子组件 —— 它寄存器 179 顶在红线前，
        // 这一块只读（值 + 回调，零状态写回），外提安全且降数有效）
        TopBarActionGroup(
            cleanup = cleanup,
            actionSize = actionSize,
            actionGap = actionGap,
            buttonBgColor = buttonBgColor,
            buttonIconColor = buttonIconColor,
            accentColor = accentColor,
            trashBadge = trashBadge,
            onTrashClick = onTrashClick,
            onSettingsClick = onSettingsClick,
            onTrashButtonBoundsChanged = onTrashButtonBoundsChanged
        )
    }
}
@Composable
private fun TopBarActionGroup(
    cleanup: TopBarCleanupParams,
    actionSize: androidx.compose.ui.unit.Dp,
    actionGap: androidx.compose.ui.unit.Dp,
    buttonBgColor: Color,
    buttonIconColor: Color,
    accentColor: Color,
    trashBadge: ImageVector?,
    onTrashClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onTrashButtonBoundsChanged: ((Rect) -> Unit)?
) {
    val context = LocalContext.current

    // 右侧图标按钮组
    Row(
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图集选择按钮（仅在有回调时显示）
        if (cleanup.onAlbumCleanupClick != null) {
            ActionIconButton(
                icon = Icons.Rounded.PhotoLibrary,
                // task: P1-3b TopBar 无障碍文案进资源
                contentDescription = stringResource(R.string.a11y_top_bar_albums),
                onClick = {
                    HapticFeedback.lightTap(context)
                    cleanup.onAlbumCleanupClick()
                },
                backgroundColor = if (cleanup.isAlbumCleanupMode) accentColor.copy(alpha = 0.15f) else buttonBgColor,
                iconColor = if (cleanup.isAlbumCleanupMode) accentColor else buttonIconColor,
                forceNormalStyle = cleanup.isAlbumCleanupMode,  // 高亮时强制使用普通样式
                size = actionSize
            )
            
            Spacer(modifier = Modifier.width(actionGap))
        }

        // r233：专项清理入口。形态与旁边「选择图集」完全一致（同一个 ActionIconButton），不新造按钮。
        if (cleanup.onDuplicateCleanupClick != null) {
            ActionIconButton(
                icon = Icons.Outlined.FilterNone,
                // task: P1-3b TopBar 无障碍文案进资源
                contentDescription = stringResource(R.string.a11y_top_bar_duplicates),
                onClick = {
                    HapticFeedback.lightTap(context)
                    cleanup.onDuplicateCleanupClick()
                },
                backgroundColor = buttonBgColor,
                iconColor = buttonIconColor,
                size = actionSize
            )

            Spacer(modifier = Modifier.width(actionGap))
        }
        
        // 回收站图标按钮
        ActionIconButton(
            icon = Icons.Outlined.Delete,
            // task: P1-3b TopBar 无障碍文案进资源
            contentDescription = stringResource(R.string.a11y_top_bar_recycle_bin),
            onClick = {
                HapticFeedback.lightTap(context)
                onTrashClick()
            },
            backgroundColor = buttonBgColor,
            iconColor = buttonIconColor,
            badge = trashBadge,
            size = actionSize,
            modifier = if (onTrashButtonBoundsChanged != null) {
                Modifier.onGloballyPositioned { coordinates ->
                    onTrashButtonBoundsChanged(coordinates.boundsInRoot())
                }
            } else {
                Modifier
            }
        )

        Spacer(modifier = Modifier.width(actionGap))

        // 设置图标按钮
        ActionIconButton(
            icon = Icons.Outlined.Settings,
            // task: P1-3b TopBar 无障碍文案进资源
            contentDescription = stringResource(R.string.a11y_top_bar_settings),
            onClick = {
                HapticFeedback.lightTap(context)
                onSettingsClick()
            },
            backgroundColor = buttonBgColor,
            iconColor = buttonIconColor,
            size = actionSize
        )
    }
}


/**
 * 格式化日期为 "2023 Jul" 格式
 * 注意：timestamp 已经是毫秒格式（在 LocalImageRepository 中已转换）
 */
private fun formatDateForTopBar(timestamp: Long): String =
    com.tabula.v3.ui.util.LqDateFormat.monthYear(timestamp)

/**
 * r887（R878 P1-5）：单行标题「按剩余宽度退让字号」。
 *
 * 起因：320dp×2.0 字体下，牌堆顶栏左侧可用宽度只剩 ~110dp，而「2023 Feb」按令牌字号
 * 需要 ~250dp ⇒ 原来 `maxLines = 1 + Ellipsis` 直接截成「2023…」：月份完全消失，
 * 只剩个年份 + 省略号，等于这条信息不存在。
 *
 * 做法：用 `TextMeasurer` 在**当前密度（含 fontScale）**下实测单行宽度，从令牌字号开始
 * 每档退 10%，取第一个装得下的档位（最低 45%）。这样：
 * - 1.0 字号 / 宽屏：第一档就装得下 ⇒ 与改动前逐像素一致；
 * - 320dp×2.0：落到 50%~45% 档（屏幕实际字号 ≈24~22sp），「2023 Feb」完整显示、不出省略号。
 *
 * 保底：真到 45% 还装不下（极端字号）才退回 Ellipsis，不再出现「只剩年份」。
 */
@Composable
private fun FitSingleLineText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    // fontScale 必须进 key：sp→px 随字体缩放变，但 dp 宽度不变 —— 只按宽度缓存会拿到旧字号。
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = modifier) {
        val availablePx = constraints.maxWidth
        val baseSize = style.fontSize
        // 降档表：100% → 45%（10% 一档，最后两档稍密，避免大字号下"少一档就差几 dp"）。
        val fittedSize = remember(text, baseSize, availablePx, style, fontScale) {
            if (availablePx <= 0 || baseSize == androidx.compose.ui.unit.TextUnit.Unspecified) {
                baseSize
            } else {
                val scales = floatArrayOf(1f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f, 0.45f)
                var chosen = scales.last()
                for (scale in scales) {
                    val measured = measurer.measure(
                        text = text,
                        style = style.copy(fontSize = baseSize * scale),
                        softWrap = false,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Clip
                    ).size.width
                    if (measured <= availablePx) {
                        chosen = scale
                        break
                    }
                }
                baseSize * chosen
            }
        }
        Text(
            text = text,
            style = style.copy(fontSize = fittedSize),
            color = color,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

/**
 * 操作图标按钮组件 - 统一的图标按钮样式
 * 
 * 用于顶部栏的操作按钮，带背景色和圆角。
 * 自动适配液态玻璃主题。
 * 
 * @param icon 图标
 * @param contentDescription 无障碍描述
 * @param onClick 点击回调
 * @param backgroundColor 背景色
 * @param iconColor 图标颜色
 * @param modifier 外部修饰符
 */
@Composable
fun ActionIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    backgroundColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
    forceNormalStyle: Boolean = false,  // 强制使用普通样式（用于高亮状态）
    /** r665：右下角来源徽标（手机 / NAS）—— 图标形状仍是回收站，来源一眼可辨。 */
    badge: ImageVector? = null,
    // r456：传入已录制的背景层时走 Kyant0 式真 backdrop 玻璃（blur 26dp + N4 暗边/specular，
    // 与牌堆底部 ModeToggle 同套参数，r450/r451 真机验收过）；null 时保持手写 Canvas 版。
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null,
    /**
     * r782（用户报障「备用机小屏，牌堆顶部打挤」）：触摸块尺寸可调。
     * 默认 44dp 不变（图库顶栏等所有既有调用点行为一致）；牌堆顶栏在窄屏传 40dp。
     */
    size: androidx.compose.ui.unit.Dp = 44.dp
) {
    val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
    val useRealBackdrop = backdropLayer != null && isLiquidGlassEnabled && !forceNormalStyle
    // r591（用户报障「首页右上角四个按钮的边框不清楚，浅色 + 液态玻璃」）：
    // 浅色下原来走的是「白 0.10 填充 + 白 0.70 描边」——白玻璃叠在近白背景（#F5F6F8）上，
    // 填充只抬 1 阶、白边与底色同色，两块一起消失，只剩一枚图标浮着。
    // 深色背景相反（白边恰是唯一能立住的信号），所以只改浅色分支：填充提到 0.62 读成
    // 一块白玻璃，描边换**黑 8%**（iOS 工具条按钮的语言），另加 1dp 黑 6% 底影当落地感。
    val isDarkGlass = LocalIsDarkTheme.current
    val hairlineColor = if (isDarkGlass) Color.Transparent else Color.Black.copy(alpha = 0.08f)
    // r766 收边批次 1：浅色亮边从「黑 6% / 0.5dp」改用共享 brightEdgeAlpha 令牌（白 0.8dp），
    // 与其余 5 处真玻璃同一套语言（用户拍板 G-02 选 A）。轮廓仍由外层 1dp 黑 8% hairline
    // （r591 修「边框不清楚」的保证）+ 1.2dp 暗边承担，白边在近白底上消失也不丢轮廓。
    val glassIntensity = glassIntensityNormalized(LocalLiquidGlassIntensity.current)

    if (useRealBackdrop) {
        Box(
            modifier = modifier
                .size(size)
                .clip(GlassShape.IconButton)
                // 先描边后 clickable（ModifierClickableOrder：形变类修饰符要在点击区之前）
                .border(1.dp, hairlineColor, GlassShape.IconButton)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        ) {
            com.tabula.v3.ui.components.liquidglass.BackdropGlassSurface(
                layer = backdropLayer,
                modifier = Modifier.matchParentSize(),
                shape = GlassShape.IconButton,
                blurRadius = 14.dp,
                tint = if (isDarkGlass) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.62f),
                borderColor = if (isDarkGlass) {
                    Color.White.copy(alpha = 0.70f)
                } else {
                    Color.White.copy(alpha = glassBrightEdgeAlpha(glassIntensity, isDarkGlass))
                },
                borderWidth = 0.8.dp,
                darkEdgeColor = if (isDarkGlass) Color.Black.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.05f),
                darkEdgeWidth = 1.2.dp
            )
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.align(Alignment.Center).size(24.dp),
                tint = iconColor
            )
            if (badge != null) {
                ButtonBadge(
                    badge = badge,
                    tint = iconColor,
                    isDark = isDarkGlass,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 3.dp)
                )
            }
        }
    } else if (isLiquidGlassEnabled && !forceNormalStyle) {
        // 液态玻璃模式：使用玻璃按钮
        PhysicalLiquidGlassBox(
            modifier = modifier
                .size(size)
                .clip(GlassShape.IconButton)
                .border(1.dp, hairlineColor, GlassShape.IconButton)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
            config = PhysicalLiquidGlassConfig.Button.copy(
                cornerRadius = 12.dp,
                surfaceAlpha = 0.18f,
                tintStrength = 0.10f,
                // r440：逐像素扫描实锤三处「边缘问题」的根因 ——
                // ① 默认 tintColor = 0xFFF0F0F2（灰白），填充叠上去把背景**压暗**
                //    （卡片内部 #F3F4F4 比背景 #F5F6F8 还暗 3 阶）⇒ 读成「灰玻璃」。
                // ② 上下缘的 #E3E3E5 / #CED0D3 暗线是 shadowAlpha / innerShadowAlpha 画的。
                // ⇒ 改纯白 tint + 关掉内外阴影，才是一块干净的白玻璃。
                tintColor = Color.White,
                highlightScaleOverride = 0.18f,
                borderAlpha = if (isDarkGlass) 0.55f else 0.12f,
                // r440：填充 0.16 → 0.40。浅色底本身已 245，0.16 白只能抬 1 阶，
                // 读不出「一块玻璃」；0.40 能抬到 249，配合白边才立得住。
                // r591：浅色再提到 0.62 —— 0.40 在 #F5F6F8 上仍只抬 1 阶（真机读作「没有底」），
                // 用户报「边框不清楚」就是这个。轮廓另由外层 1dp 黑 8% hairline 保证。
                fillAlphaOverride = if (isDarkGlass) 0.40f else 0.62f,
                // 边缘线归零（r440 第二轮）：0.25 时下缘仍有 #E1E3E5 灰线（1dp 线
                // 抗锯齿后的残留）。顶亮线/底暗线本是给大面板做厚度的，44dp 小块上
                // 只会读成「垫了一条灰边」⇒ 直接关掉，厚度交给 rim + 白边。
                edgeLineScale = 0f,
                // r440 第三轮：灰线的真身是「层 5-8」的两条硬边线 ——
                // 底部 `separatorColor`（iOS 分隔色 #3C3C43 @0.29，0.5dp）和
                // 顶部内侧暗边 `topInnerDarkAlpha`（黑 0.10，1dp）。
                // 这两条在 44dp 小块上就是「垫了一条灰边」，直接关掉。
                bottomSeparatorHeight = 0.dp,
                topInnerDarkAlpha = 0f,
                shadowAlpha = 0f,
                innerShadowAlpha = 0f
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
                tint = iconColor
            )
            if (badge != null) {
                ButtonBadge(
                    badge = badge,
                    tint = iconColor,
                    isDark = isDarkGlass,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 3.dp)
                )
            }
        }
    } else {
        // 普通模式：使用 Box 而不是 IconButton，避免圆形默认样式
        Box(
            modifier = modifier
                .size(size)
                .clip(GlassShape.IconButton)
                .background(backgroundColor)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
                tint = iconColor
            )
            if (badge != null) {
                ButtonBadge(
                    badge = badge,
                    tint = iconColor,
                    isDark = isDarkGlass,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 3.dp)
                )
            }
        }
    }
}

/** r665：操作按钮右下角的来源徽标（15dp 圆底 + 9dp 图标）。 */
@Composable
private fun ButtonBadge(
    badge: ImageVector,
    tint: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(15.dp)
            .clip(CircleShape)
            .background(LqSurfaceTone.badgeBackdrop(isDark))
            .border(0.5.dp, Color.Black.copy(alpha = 0.10f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = badge,
            contentDescription = null,
            modifier = Modifier.size(9.dp),
            tint = tint
        )
    }
}

/**
 * 底部分页指示器
 *
 * 三个点的指示器：上一个 | 当前 | 下一个
 *
 * @param hasPrev 是否有上一张
 * @param hasNext 是否有下一张
 * @param modifier 外部修饰符
 */
@Composable
fun BottomIndicator(
    hasPrev: Boolean,
    hasNext: Boolean,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val activeColor = LqColor.primaryText(isDarkTheme)
    val inactiveColor = LqSurfaceTone.indicatorDotInactive(isDarkTheme)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 上一个点
        IndicatorDot(
            isActive = false,
            isVisible = hasPrev,
            activeColor = activeColor,
            inactiveColor = inactiveColor
        )

        Spacer(modifier = Modifier.width(8.dp))

        // 当前点（深色）
        IndicatorDot(
            isActive = true,
            isVisible = true,
            activeColor = activeColor,
            inactiveColor = inactiveColor
        )

        Spacer(modifier = Modifier.width(8.dp))

        // 下一个点
        IndicatorDot(
            isActive = false,
            isVisible = hasNext,
            activeColor = activeColor,
            inactiveColor = inactiveColor
        )
    }
}

/**
 * 指示器圆点
 */
@Composable
private fun IndicatorDot(
    isActive: Boolean,
    isVisible: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    val color = when {
        !isVisible -> Color.Transparent
        isActive -> activeColor
        else -> inactiveColor
    }

    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}
