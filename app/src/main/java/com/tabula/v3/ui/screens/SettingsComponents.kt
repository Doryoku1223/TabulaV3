package com.tabula.v3.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import com.tabula.v3.ui.theme.LqFont
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.components.GlassBottomSheet
import com.tabula.v3.ui.components.GlassDivider
import com.tabula.v3.ui.components.lqGlassChipColor
import com.tabula.v3.ui.components.LocalGroupPressSource
import com.tabula.v3.ui.components.lqGlassChip
import com.tabula.v3.ui.components.lqGlassSwitchColors
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import kotlin.math.roundToInt
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius

/**
 * r595：行内徽标（「实验」）——实验室页面取消后，真正实验性的功能靠它标注。
 * 之前整页罩一句「可能不稳定、未来会改」，等于把正式功能一起劝退。
 *
 * r8xx（真机 320dp × 字体 2.0，BUG-QUEUE P1-3）：徽标以前会把「实验」拆成上下两行
 * （一个「实」一个「验」）。徽标是**两个字的概念标签**，折开就念不通，
 * 所以钉死单行（`maxLines = 1` + `softWrap = false`）——宁可让旁边的标题让位，
 * 也不能让徽标自己变形；宽度不够时由 [settingsRowStacks] 的两行布局兜。
 */
@Composable
private fun SettingsBadge(
    text: String,
    isDarkTheme: Boolean,
    tint: Color = LqColor.AccentBlue
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = if (isDarkTheme) 0.22f else 0.12f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontSize = LqFont.Micro,
            fontWeight = FontWeight.Medium,
            color = tint,
            // 不许换行：窄屏 + 大字号下「实验」曾被挤成一字一行。
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * r8xx（真机 S10e / 320dp × 字体 2.0，BUG-QUEUE P1-3）：「图标 + 标题 + 右值」这一行
 * 在窄屏大字号下**物理上放不进一行**，只能改排布。
 *
 * 实测量级（正文 17sp、右值 15sp，各行内可用宽 = 320 − 32 内边距 − 32 图标 − 16 间距 = 240dp）：
 * - 「主题模式 / 跟随系统」= 17×2×4 + 15×2×4 + 8 + 16 = 280dp；
 * - 「桌面小组件 / 去添加」= 17×2×5 + 15×2×3 + 24 = 284dp。
 * 也就是说 2.0 下每条都短 40dp 上下，不是「有没有给 weight」的问题：
 * 让标题优先，右值就只剩「跟…」；让右值优先，标题就剩「主题…」—— 两边都残。
 * 所以这一档改成**标题在上、右值/徽标在下**的两行：信息一条不丢，行高自然变高（字本来也大了）。
 * 临界（4 字 + 4 字）约在 1.66，这里取 1.6 —— 再小的字号单行仍放得下，不必动排布。
 *
 * 只在「窄屏 + 大字号」这一个组合上生效：400dp（REGULAR/EXPANDED）任何字号、
 * 以及 320dp 常规字号**全部走原来的单行布局**，观感零变化。
 */
@Composable
private fun settingsRowStacks(): Boolean =
    com.tabula.v3.ui.components.LqResponsive.isCompact() &&
        LocalDensity.current.fontScale > 1.6f

/**
 * 设置分组容器。**结构保持「每组一块」不变**（r433 用户明确：不要连续玻璃面、不改布局）。
 *
 * r433：玻璃开/关切换加 220ms 淡入淡出 —— 此前是 if/else 硬切，开关一拨整页材质
 * 「啪」地跳一下。Crossfade 只包容器、不改任何尺寸与位置，观感过渡自然。
 */
// r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报。
// r549：`content` 出现在「玻璃 / 普通」两条互斥分支里，同一时刻只组合一个 —— 不是重复发射。
@Suppress("ModifierMissing", "ComposeModifierMissing", "ContentSlotReused")
@Composable
fun SettingsGroup(
    backgroundColor: Color,
    content: @Composable () -> Unit
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current

    Crossfade(
        targetState = isLiquidGlass,
        animationSpec = tween(durationMillis = 220),
        label = "settingsGroupGlass"
    ) { glass ->
        if (glass) {
            // r437（用户改口：分类设置还是要有底框，参考「存储统计」的形态但补足质感）：
            // 恢复圆角 20dp 底框 + 半透明底，并补齐存储统计缺的三样 ——
            // 渐变边（上亮下暗）+ 左上高光 + 3dp 柔和阴影；另加按压鼓起与高光跟随。
            // 动画参数 1:1 取自上游 Kyant0/AndroidLiquidGlass 的 LiquidButton。
            // 实现放在独立文件 GlassGroupCard.kt，避免撑大本文件的 dex 寄存器。
            com.tabula.v3.ui.components.GlassGroupCard(
                isDark = com.tabula.v3.ui.theme.LocalIsDarkTheme.current,
                modifier = Modifier.fillMaxWidth(),
                // r595：与普通态一起收到 20dp（iOS 26/27 分组卡口径；r447 的 12dp 是 iOS 17 时代）
                cornerRadius = 20.dp
            ) {
                Column {
                    content()
                }
            }
        } else {
            // 普通模式：纯色卡片 —— 与玻璃态（无框 + 渐变底）形成明确区分
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(backgroundColor)
            ) {
                content()
            }
        }
    }
}

@Suppress("ModifierMissing", "ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报；r851 补 detekt 的 ModifierMissing（拆文件后 detekt baseline 的路径条目失效）

@Composable
fun SettingsItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    textColor: Color,
    secondaryTextColor: Color,
    showArrow: Boolean = true,
    onClick: () -> Unit
) {
    // r437：把按压状态上报给外层 GlassGroupCard（共享 interactionSource）
    val sharedPress = LocalGroupPressSource.current
    val fallbackPress = remember { MutableInteractionSource() }
    val pressSource = sharedPress ?: fallbackPress
    // r8xx：窄屏 + 大字号走两行（标题在上、右值在下），其余情况一律单行 —— 见 settingsRowStacks。
    val stacked = settingsRowStacks()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = pressSource, indication = null, onClick = onClick)
            // r595：16dp → 11dp（iOS 分组行高约 52dp，原来 64dp 太松，一屏只能放 5 行）
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标背景
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(lqGlassChipColor(iconTint))
                .then(Modifier.lqGlassChip(RoundedCornerShape(8.dp))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))

        if (stacked) {
            // r8xx（320dp × 字体 2.0）：这一档单行必定二选一截断（标题 136 + 右值 120 + 24 间距
            // 已超行内 240dp），所以标题与右值各占一行，**两条都完整**。右值左对齐、
            // 收在标题列里，与标题左缘对齐；右侧只留箭头。
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // 空右值（如「显示设置」）不占第二行，免得白撑一条行高。
                if (value.isNotEmpty()) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showArrow) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = secondaryTextColor.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            // r643（用户报障「同步设置行还是两行，标题被右值挤成两行」）：
            // 标题**恒定一行**（放不下就省略号），这样右值再长也挤不动它。
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // r649（用户报障「很多标题后面的文字被弄成两行了，其实有空间，一行能搞定的」）：
            // r643 给右值上了 fillMaxWidth(0.42f) —— 强制占 42% 宽、最多两行。副作用是短值也
            // 吃满 42%，稍长一点的值（「NAS 多 46 · 手机多 5」「v0.56.32-liangqing」）明明整行
            // 还有空间却被折成两行；「抽查 10 组」这种短词也被挤断。
            // 现在按内容自适应：宽度随文字走、**恒定一行**，超过 200dp（≈15 个汉字）才省略号。
            // 标题仍是 weight(1f) 吃剩余 + 单行省略，所以值再长也压不垮标题 —— 最坏是值自己省略，
            // 不会再出现「有空间却折行」。
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = com.tabula.v3.ui.components.LqResponsive.rowValueMax())
            )
            
            if (showArrow) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = secondaryTextColor.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Suppress("ModifierMissing", "ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报；r851 补 detekt 的 ModifierMissing（拆文件后 detekt baseline 的路径条目失效）

@Composable
fun SettingsSwitchItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    textColor: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    /** r595：行内徽标（如「实验」）。实验室页面取消后，实验性功能靠它标注，不再整页劝退。 */
    badge: String? = null
) {
    // r437：共享卡片的按压源
    val sharedPress = LocalGroupPressSource.current
    val fallbackPress = remember { MutableInteractionSource() }
    val pressSource = sharedPress ?: fallbackPress
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 整行可点。之前只有开关那一点能响应，配合下面被压到 20dp 的触摸区，
            // 实测就是"很难打开也很难关闭"。点在开关上时由 Switch 自己消费，不会重复触发。
            .then(
                if (enabled) Modifier.clickable(interactionSource = pressSource, indication = null) { onCheckedChange(!checked) } else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(lqGlassChipColor(iconTint))
                .then(Modifier.lqGlassChip(RoundedCornerShape(8.dp))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))

        if (settingsRowStacks()) {
            // r8xx（320dp × 字体 2.0）：「液态玻璃」+「实验」+ 开关这一行，标题列只有 192dp
            // （320 − 32 内边距 − 32 图标 − 16 间距 − 48 开关），标题 136 + 间距 6 + 徽章 54 = 196 差 4dp。
            // 徽章不能折行 ⇒ 让标题与徽章上下排，两边都完整。
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor.copy(alpha = if (enabled) 1f else 0.4f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    SettingsBadge(text = badge, isDarkTheme = LocalIsDarkTheme.current)
                }
            }
        } else {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                // r8xx：标题吃「徽章以外的全部宽」，`fill = false` 保证它在 400dp 上仍贴着徽章
                // （fill = true 会把徽章推到开关旁边）。空间不够时先裁标题，徽章永不变形。
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor.copy(alpha = if (enabled) 1f else 0.4f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    SettingsBadge(text = badge, isDarkTheme = LocalIsDarkTheme.current)
                }
            }
        }
        
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = lqGlassSwitchColors(TabulaColors.EyeGold),
                // 只保留视觉缩放（graphicsLayer，不改布局），去掉原先的 height(20.dp) ——
                // 那个把布局高度硬压到 20dp，把 Material 的 48dp 最小触摸区顶掉了。
                modifier = Modifier.scale(0.85f)
            )
        }
    }
}

@Suppress("ModifierMissing", "ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报；r851 补 detekt 的 ModifierMissing（拆文件后 detekt baseline 的路径条目失效）

@Composable
fun SettingsSliderItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: Int,
    textColor: Color,
    secondaryTextColor: Color,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    previewHaptics: Boolean = false,
    previewStep: Int = 5,
    onPreviewHaptic: (() -> Unit)? = null
) {
    var lastHapticValue by remember { mutableIntStateOf(value.coerceIn(0, 100)) }
    val isDarkTheme = LocalIsDarkTheme.current
    val inactiveTrackColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFE0E0E0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconTint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = textColor.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.weight(1f)
            )

            Text(
                text = value.coerceIn(0, 100).toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryTextColor.copy(alpha = if (enabled) 1f else 0.4f)
            )
        }

        StyledSlider(
            value = value,
            enabled = enabled,
            activeColor = accentColor,
            inactiveColor = inactiveTrackColor,
            onValueChange = { newValue ->
                val clampedValue = newValue.coerceIn(0, 100)
                onValueChange(clampedValue)
                if (previewHaptics && enabled && onPreviewHaptic != null) {
                    if (kotlin.math.abs(clampedValue - lastHapticValue) >= previewStep) {
                        lastHapticValue = clampedValue
                        onPreviewHaptic()
                    }
                }
            }
        )
    }
}

/**
 * 标签设置滑块项 - 支持自定义值范围
 */
@Composable
internal fun TagSettingSliderItem(
    title: String,
    description: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: String,
    textColor: Color,
    secondaryTextColor: Color,
    onValueChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val accentColor = TabulaColors.EyeGold
    val inactiveTrackColor = LqColor.controlTrack(isDarkTheme)
    
    // 记录上一次的值，只有在值真正变化时才触发振动
    var lastHapticValue by remember { mutableFloatStateOf(value) }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor.copy(alpha = 0.7f)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = accentColor
            )
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // 使用自定义滑块
        RangeStyledSlider(
            value = value,
            valueRange = valueRange,
            steps = steps,
            activeColor = accentColor,
            inactiveColor = inactiveTrackColor,
            onValueChange = { newValue ->
                // 只有当值真正变化时才触发振动（避免拖动时反复触发）
                if (newValue != lastHapticValue) {
                    HapticFeedback.lightTap(context)
                    lastHapticValue = newValue
                }
                onValueChange(newValue)
            }
        )
    }
}

/**
 * 支持自定义范围的滑块
 */
@Composable
private fun RangeStyledSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    activeColor: Color,
    inactiveColor: Color,
    // r851：detekt ComposableParamOrder —— 无默认值的 onValueChange 必须排在带默认值的 thumbColor 之前
    // （全部调用点都用命名参数，重排不动语义）。
    onValueChange: (Float) -> Unit,
    thumbColor: Color = Color.White,
    trackHeight: androidx.compose.ui.unit.Dp = 10.dp,
    thumbSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    val density = LocalDensity.current
    val minValue = valueRange.start
    val maxValue = valueRange.endInclusive
    val clampedValue = value.coerceIn(minValue, maxValue)
    val fraction = if (maxValue > minValue) {
        ((clampedValue - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
    } else {
        0f
    }
    
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxOf(trackHeight, thumbSize))
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val trackStartX = thumbPx / 2f
        val trackEndX = (widthPx - thumbPx / 2f).coerceAtLeast(trackStartX)
        val trackWidth = (trackEndX - trackStartX).coerceAtLeast(0f)
        val activeEndX = trackStartX + trackWidth * fraction

        fun updateFromX(x: Float) {
            val clampedX = x.coerceIn(trackStartX, trackEndX)
            val newFraction = if (trackWidth <= 0f) 0f else (clampedX - trackStartX) / trackWidth
            
            // 计算步进值
            val stepCount = steps + 1
            val stepFraction = (newFraction * stepCount).roundToInt().toFloat() / stepCount
            val newValue = minValue + (maxValue - minValue) * stepFraction.coerceIn(0f, 1f)
            onValueChange(newValue)
        }

        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(trackStartX, trackEndX, trackWidth) {
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(trackStartX, trackEndX, trackWidth) {
                    detectDragGestures { change, _ ->
                        updateFromX(change.position.x)
                        change.consume()
                    }
                }
        ) {
            val y = size.height / 2f
            val top = y - trackHeightPx / 2f
            val radius = trackHeightPx / 2f

            // 绘制背景轨道
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(trackStartX, top),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = CornerRadius(radius, radius)
            )

            // 绘制激活轨道
            if (activeEndX > trackStartX) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(trackStartX, top),
                    size = Size(activeEndX - trackStartX, trackHeightPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            // 绘制拇指
            val thumbRadius = thumbPx / 2f
            val thumbCenter = Offset(activeEndX, y)

            // 外圈边框
            drawCircle(
                color = activeColor,
                radius = thumbRadius,
                center = thumbCenter
            )
            // 内部填充
            drawCircle(
                color = thumbColor,
                radius = thumbRadius - with(density) { 2.dp.toPx() },
                center = thumbCenter
            )
        }
    }
}

@Composable
internal fun StyledSlider(
    value: Int,
    enabled: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    // r851：detekt ComposableParamOrder —— onValueChange 无默认值，排在带默认值的 thumbColor 之前。
    onValueChange: (Int) -> Unit,
    thumbColor: Color = Color.White,
    trackHeight: androidx.compose.ui.unit.Dp = 10.dp,
    thumbSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    val density = LocalDensity.current
    val clampedValue = value.coerceIn(0, 100)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxOf(trackHeight, thumbSize))
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val trackStartX = thumbPx / 2f
        val trackEndX = (widthPx - thumbPx / 2f).coerceAtLeast(trackStartX)
        val trackWidth = (trackEndX - trackStartX).coerceAtLeast(0f)
        val fraction = (clampedValue / 100f).coerceIn(0f, 1f)
        val activeEndX = trackStartX + trackWidth * fraction
        // r520：centerY 从未读取（滑轨绘制走 drawLine 的各自 y 换算），删除。

        val effectiveActive = if (enabled) activeColor else activeColor.copy(alpha = 0.4f)
        val effectiveInactive = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.4f)

        fun updateFromX(x: Float) {
            if (!enabled) return
            val clampedX = x.coerceIn(trackStartX, trackEndX)
            val newFraction = if (trackWidth <= 0f) 0f else (clampedX - trackStartX) / trackWidth
            val newValue = (newFraction * 100f).roundToInt().coerceIn(0, 100)
            onValueChange(newValue)
        }

        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectDragGestures { change, _ ->
                        updateFromX(change.position.x)
                        change.consume()
                    }
                }
        ) {
            val y = size.height / 2f
            val top = y - trackHeightPx / 2f
            val radius = trackHeightPx / 2f

            drawRoundRect(
                color = effectiveInactive,
                topLeft = Offset(trackStartX, top),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = CornerRadius(radius, radius)
            )

            if (activeEndX > trackStartX) {
                drawRoundRect(
                    color = effectiveActive,
                    topLeft = Offset(trackStartX, top),
                    size = Size(activeEndX - trackStartX, trackHeightPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            val thumbRadius = thumbPx / 2f
            val thumbCenter = Offset(activeEndX, y)
            val borderColor = effectiveActive.copy(alpha = if (enabled) 1f else 0.6f)

            drawCircle(
                color = thumbColor.copy(alpha = if (enabled) 1f else 0.5f),
                radius = thumbRadius,
                center = thumbCenter
            )
            drawCircle(
                color = borderColor,
                radius = thumbRadius,
                center = thumbCenter,
                style = Stroke(width = with(density) { 2.dp.toPx() })
            )
        }
    }
}

/**
 * 玻璃风格分割线
 * 使用 GlassDivider 组件，带两端淡出效果
 */
@Composable
fun Divider(isDarkTheme: Boolean) {
    GlassDivider(
        isDarkTheme = isDarkTheme,
        startPadding = 52.dp  // 图标宽度 + 间距
    )
}

// r199：r161 普查出的零引用死符号 BeautifulSectionCard 已清除。

/**
 * 美化的开关项 - 带副标题和触觉反馈
 */
@Composable
internal fun BeautifulSwitchItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    textColor: Color,
    secondaryTextColor: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(LqRadius.Chip))
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.size(20.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(14.dp))
        
        // 标题和副标题
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = LqFont.Callout
                ),
                color = textColor.copy(alpha = if (enabled) 1f else 0.4f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = LqFont.Caption
                ),
                color = secondaryTextColor.copy(alpha = if (enabled) 0.7f else 0.3f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(8.dp))
        
        // 开关 - 带触觉反馈
        Switch(
            checked = checked,
            onCheckedChange = { newValue ->
                HapticFeedback.lightTap(context)
                onCheckedChange(newValue)
            },
            enabled = enabled,
            colors = lqGlassSwitchColors(TabulaColors.EyeGold),
            modifier = Modifier
                .height(24.dp)
                .scale(0.9f)
        )
    }
}

/**
 * 美化的滑块项 - 带数值气泡
 */
@Composable
internal fun BeautifulSliderItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: Int,
    textColor: Color,
    secondaryTextColor: Color,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    previewHaptics: Boolean = false,
    previewStep: Int = 5,
    onPreviewHaptic: ((Int) -> Unit)? = null  // 修改为接收当前值
) {
    // 记录上一次触发振动的值，只在首次组合时初始化
    var lastHapticValue by remember { mutableIntStateOf(value.coerceIn(0, 100)) }
    val isDarkTheme = LocalIsDarkTheme.current
    val inactiveTrackColor = LqColor.controlTrack(isDarkTheme)
    
    Column(modifier = Modifier.fillMaxWidth()) {
        // 标题行
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 图标
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(LqRadius.Chip))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint.copy(alpha = if (enabled) 1f else 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(14.dp))
            
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = LqFont.Callout
                ),
                color = textColor.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.weight(1f)
            )
            
            // 数值显示气泡
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (enabled) accentColor.copy(alpha = 0.15f)
                        else Color.Gray.copy(alpha = 0.1f)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${value.coerceIn(0, 100)}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = LqFont.Caption
                    ),
                    color = if (enabled) accentColor else secondaryTextColor.copy(alpha = 0.4f)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(14.dp))
        
        // 滑块
        BeautifulStyledSlider(
            value = value,
            enabled = enabled,
            activeColor = accentColor,
            inactiveColor = inactiveTrackColor,
            onValueChange = { newValue ->
                val clampedValue = newValue.coerceIn(0, 100)
                // 先触发振动预览（使用新值），然后再更新状态
                // 这样振动预览能正确反映用户即将设置的强度
                if (previewHaptics && enabled && onPreviewHaptic != null) {
                    if (kotlin.math.abs(clampedValue - lastHapticValue) >= previewStep) {
                        lastHapticValue = clampedValue
                        onPreviewHaptic(clampedValue)  // 传递当前值
                    }
                }
                onValueChange(clampedValue)
            }
        )
    }
}

/**
 * 美化的纯色滑块组件
 */
@Composable
private fun BeautifulStyledSlider(
    value: Int,
    enabled: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    // r851：detekt ComposableParamOrder —— onValueChange 无默认值，排在带默认值的 thumbColor 之前。
    onValueChange: (Int) -> Unit,
    thumbColor: Color = Color.White,
    trackHeight: Dp = 8.dp,
    thumbSize: Dp = 22.dp
) {
    val density = LocalDensity.current
    val clampedValue = value.coerceIn(0, 100)
    
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(maxOf(trackHeight, thumbSize))
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val trackStartX = thumbPx / 2f
        val trackEndX = (widthPx - thumbPx / 2f).coerceAtLeast(trackStartX)
        val trackWidth = (trackEndX - trackStartX).coerceAtLeast(0f)
        val fraction = (clampedValue / 100f).coerceIn(0f, 1f)
        val activeEndX = trackStartX + trackWidth * fraction

        val effectiveInactive = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.4f)
        val effectiveActive = if (enabled) activeColor else activeColor.copy(alpha = 0.4f)

        fun updateFromX(x: Float) {
            if (!enabled) return
            val clampedX = x.coerceIn(trackStartX, trackEndX)
            val newFraction = if (trackWidth <= 0f) 0f else (clampedX - trackStartX) / trackWidth
            val newValue = (newFraction * 100f).roundToInt().coerceIn(0, 100)
            onValueChange(newValue)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset -> updateFromX(offset.x) }
                }
                .pointerInput(enabled, trackStartX, trackEndX, trackWidth) {
                    if (!enabled) return@pointerInput
                    detectDragGestures { change, _ ->
                        updateFromX(change.position.x)
                        change.consume()
                    }
                }
        ) {
            val y = size.height / 2f
            val top = y - trackHeightPx / 2f
            val radius = trackHeightPx / 2f

            // 绘制非活动轨道
            drawRoundRect(
                color = effectiveInactive,
                topLeft = Offset(trackStartX, top),
                size = Size(trackWidth, trackHeightPx),
                cornerRadius = CornerRadius(radius, radius)
            )

            // 绘制活动轨道
            if (activeEndX > trackStartX) {
                drawRoundRect(
                    color = effectiveActive,
                    topLeft = Offset(trackStartX, top),
                    size = Size(activeEndX - trackStartX, trackHeightPx),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }

            // 绘制滑块 - 带阴影效果
            val thumbRadius = thumbPx / 2f
            val thumbCenter = Offset(activeEndX, y)
            
            // 滑块阴影
            drawCircle(
                color = Color.Black.copy(alpha = if (enabled) 0.15f else 0.08f),
                radius = thumbRadius + 1.dp.toPx(),
                center = thumbCenter.copy(y = thumbCenter.y + 1.dp.toPx())
            )
            
            // 滑块本体
            drawCircle(
                color = thumbColor.copy(alpha = if (enabled) 1f else 0.6f),
                radius = thumbRadius,
                center = thumbCenter
            )
            
            // 滑块边框
            drawCircle(
                color = if (enabled) effectiveActive else Color.Gray.copy(alpha = 0.3f),
                radius = thumbRadius,
                center = thumbCenter,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

/**
 * 玻璃风格 BottomSheet（适配液态玻璃主题）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    containerColor: Color,
    textColor: Color,
    content: @Composable () -> Unit
) {
    val isDarkTheme = LocalIsDarkTheme.current
    
    GlassBottomSheet(
        title = title,
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor,
        isDarkTheme = isDarkTheme,
        content = content
    )
}

@Suppress("ModifierMissing", "ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报；r851 补 detekt 的 ModifierMissing（拆文件后 detekt baseline 的路径条目失效）

@Composable
fun OptionItem(
    text: String,
    isSelected: Boolean,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 带副标题的选项项
 */
@Suppress("ModifierMissing", "ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报；r851 补 detekt 的 ModifierMissing（拆文件后 detekt baseline 的路径条目失效）

@Composable
fun OptionItem(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    accentColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    val secondaryTextColor = textColor.copy(alpha = 0.6f)
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// r199：r161 普查出的零引用死符号 newestImage 已清除。

/**
 * 卡片样式 / 切换样式的单选行。
 *
 * r852（P1-02 第二块）：原来 private 在 `SettingsScreen.kt` 里，但**显示设置页与标签收纳页都调它**
 * （`DisplaySettingsScreen` 4 处、`TagOrganizeScreen` 3 处）—— 搬文件时才发现，`private` 是文件级
 * 作用域 ⇒ 只好放宽成 `internal` 并放进共享构件文件，避免「A 页面引 B 页面的私有件」这种反依赖。
 */
@Composable
@Suppress("ModifierMissing", "ComposeModifierMissing") // 只被设置族页面调用，调用方不传 modifier
internal fun CardStyleOptionItem(
    title: String,
    description: String,
    isSelected: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = stringResource(R.string.ui_selected),
                tint = LqColor.AccentBlue,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
