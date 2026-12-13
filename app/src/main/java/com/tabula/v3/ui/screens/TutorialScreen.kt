package com.tabula.v3.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqCardColor
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.components.LqButton
import com.tabula.v3.ui.components.LqButtonTone
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqWidthClass
import kotlinx.coroutines.launch
import com.tabula.v3.ui.theme.LqRadius

/**
 * 使用教程屏幕 - 包含各个界面和功能的使用教程
 * 
 * 功能特性：
 * 1. 分页展示不同功能的教程
 * 2. 动画演示手势操作
 * 3. 清晰的图文说明
 * 
 * @author Ti
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun TutorialScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    
    // 主题色配置
    // r972：三档都是已有按明暗取值的令牌（canvas / card / primaryText）—— 逐位同值，不再写三分支。
    val backgroundColor = LqColor.background(isDarkTheme)
    // r973：内容层卡片一律实色纸面（r495）—— 玻璃态由卡片/弹层自己换底，这个传不到像素上。
    val cardColor = lqCardColor(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    // r276/#85：深色不再自留 8E8E93 档（对黑背景 4.6:1 不达小字 AA），并入 LqColor.secondaryText —— 浅色零变化。
    val secondaryTextColor = if (isLiquidGlass) {
        if (isDarkTheme) TabulaColors.LiquidGlass.TextSecondaryDark else TabulaColors.LiquidGlass.TextSecondary
    } else {
        LqColor.secondaryText()
    }
    // r681（用户拍板）：设置家族主按钮统一 AccentBlue（原金 EyeGold，金只留品牌时刻）。
    val accentColor = LqColor.AccentBlue
    
    // Pager 状态
    val pagerState = rememberPagerState(pageCount = { 4 })
    // r602：底部「下一步」需要主动翻页，与手势滑动共用同一个 pagerState。
    val scope = rememberCoroutineScope()
    val pageCount = 4
    val isLastPage = pagerState.currentPage >= pageCount - 1

    // task: a11y-rest —— 底部「下一步/开始使用」是 Column 骨架的最后一行（不是浮层），
    // 手机档底部内边距**恒 12dp**（与改造前逐像素一致，COMPACT/REGULAR 分支根本读不到 token）。
    // 宽屏档（≥600dp）a11y 根节点少算一条状态栏：这颗按钮原本贴屏底 12dp，整块落到可见区外
    // （实测 [0,0][0,0]，读屏与自动化都点不到），改用与底部 Dock 同一个令牌抬到「状态栏高 + 8dp」。
    // 代价：HorizontalPager 可视高减少 Δ（页内均为 verticalScroll，正文可滚，不截断）。
    val isWideLayout = LqResponsive.widthClass() == LqWidthClass.EXPANDED
    val ctaBottomPadding = if (isWideLayout) LqResponsive.bottomDockBottomPadding() else 12.dp
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
            .statusBarsPadding()
    ) {
        // ========== 顶部标题栏（r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中） ==========
        LqTopBar(
            title = stringResource(R.string.tutorial_title),
            textColor = textColor,
            onBack = {
                HapticFeedback.lightTap(context)
                onNavigateBack()
            }
        )
        
        // ========== 页面指示器（居中的点 + 右端页码） ==========
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pageCount) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (isSelected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) accentColor
                                else secondaryTextColor.copy(alpha = 0.3f)
                            )
                    )
                }
            }
            // r602：页码给确定性——只靠四个点看不出「还剩几页」。
            Text(
                text = "${pagerState.currentPage + 1}/$pageCount",
                color = secondaryTextColor,
                fontSize = LqFont.Caption,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
        
        // ========== 教程内容分页 ==========
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            userScrollEnabled = true
        ) { page ->
            when (page) {
                0 -> SwipeGestureTutorialPage(
                    cardColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor,
                    isDarkTheme = isDarkTheme
                )
                1 -> AlbumManagementTutorialPage(
                    cardColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor,
                    isDarkTheme = isDarkTheme
                )
                2 -> RecycleBinTutorialPage(
                    cardColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor,
                    isDarkTheme = isDarkTheme
                )
                3 -> SettingsTutorialPage(
                    cardColor = cardColor,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    accentColor = accentColor,
                    isDarkTheme = isDarkTheme
                )
            }
        }

        // ========== 底部翻页按钮（r602） ==========
        // 只靠手势滑动，用户不知道还有三页；末页改成「开始使用」，点完直接回设置。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = ctaBottomPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(1f))
            // r650：与设置里其它按钮同一套（LqButton），高度与圆角不再单独定义。
            LqButton(
                text = if (isLastPage) stringResource(R.string.tutorial_cta_start) else stringResource(R.string.tutorial_cta_next),
                onClick = {
                    HapticFeedback.lightTap(context)
                    if (isLastPage) {
                        onNavigateBack()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                tone = LqButtonTone.Primary,
                accentColor = accentColor
            )
        }
    }
}

/**
 * 手势操作教程页面 - 核心手势演示
 */
@Composable
private fun SwipeGestureTutorialPage(
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        
        // 页面标题
        Icon(
            imageVector = Icons.Outlined.Gesture,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(48.dp)
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.tutorial_gesture_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = textColor
        )
        
        Text(
            text = stringResource(R.string.tutorial_gesture_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor,
            modifier = Modifier.padding(top = 4.dp)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 手势动画演示区域
        SwipeGestureAnimationDemo(
            cardColor = cardColor,
            accentColor = accentColor,
            isDarkTheme = isDarkTheme
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 手势说明列表 - 按照实际功能修正
        GestureExplanationItem(
            icon = Icons.Rounded.KeyboardArrowUp,
            iconColor = LqIconTint.RedAlt,
            title = stringResource(R.string.tutorial_gesture_up_title),
            description = stringResource(R.string.tutorial_gesture_up_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        GestureExplanationItem(
            icon = Icons.Rounded.KeyboardArrowDown,
            iconColor = LqIconTint.GreenAlt,
            title = stringResource(R.string.tutorial_gesture_down_title),
            description = stringResource(R.string.tutorial_gesture_down_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        GestureExplanationItem(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            iconColor = LqColor.AccentBlue, // Blue
            title = stringResource(R.string.tutorial_gesture_left_title),
            description = stringResource(R.string.tutorial_gesture_left_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        GestureExplanationItem(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            iconColor = LqColor.AccentBlue, // Blue
            title = stringResource(R.string.tutorial_gesture_right_title),
            description = stringResource(R.string.tutorial_gesture_right_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        BottomSwipeHint(secondaryTextColor = secondaryTextColor)
    }
}

/**
 * 底部滑动提示 - 放在滚动内容最后，沉浸式设计
 */
@Composable
private fun BottomSwipeHint(
    secondaryTextColor: Color
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = secondaryTextColor.copy(alpha = 0.3f),
                modifier = Modifier.size(14.dp)
            )
            
            Spacer(modifier = Modifier.width(4.dp))
            
            Text(
                text = stringResource(R.string.tutorial_swipe_pages_hint),
                style = MaterialTheme.typography.labelSmall,
                color = secondaryTextColor.copy(alpha = 0.4f)
            )
            
            Spacer(modifier = Modifier.width(4.dp))
            
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = secondaryTextColor.copy(alpha = 0.3f),
                modifier = Modifier.size(14.dp)
            )
        }
        
        // 沉浸式底部间距
        Spacer(modifier = Modifier
            .height(16.dp)
            .navigationBarsPadding()
        )
    }
}

/**
 * 手势动画演示组件 - 使用 Reverse 模式实现平滑来回动画
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun SwipeGestureAnimationDemo(
    cardColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "gesture_demo")
    
    // 上箭头动画
    val upArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -12f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "upArrow"
    )
    
    // 下箭头动画
    val downArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "downArrow"
    )
    
    // 左箭头动画
    val leftArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -12f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "leftArrow"
    )
    
    // 右箭头动画
    val rightArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rightArrow"
    )
    
    val cardBgColor = LqColor.cardElevated(isDarkTheme)
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(LqRadius.Group))
            .background(cardColor),
        contentAlignment = Alignment.Center
    ) {
        // 中心卡片示意
        Box(
            modifier = Modifier
                .size(80.dp, 100.dp)
                .clip(RoundedCornerShape(LqRadius.Tile))
                .background(cardBgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = LqColor.secondaryText().copy(alpha = 0.4f),
                modifier = Modifier.size(32.dp)
            )
        }
        
        // 上方：标记
        GestureIndicator(
            icon = Icons.Rounded.KeyboardArrowUp,
            label = stringResource(R.string.tutorial_indicator_mark),
            color = LqIconTint.RedAlt,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
                .offset(y = upArrowOffset.dp)
        )
        
        // 下方：整理
        GestureIndicator(
            icon = Icons.Rounded.KeyboardArrowDown,
            label = stringResource(R.string.tutorial_indicator_sort),
            color = LqIconTint.GreenAlt,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .offset(y = downArrowOffset.dp)
        )
        
        // 左侧：下一张
        GestureIndicator(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            label = stringResource(R.string.tutorial_indicator_next),
            color = LqColor.AccentBlue,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
                .offset(x = leftArrowOffset.dp)
        )
        
        // 右侧：上一张
        GestureIndicator(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            label = stringResource(R.string.tutorial_indicator_prev),
            color = LqColor.AccentBlue,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 24.dp)
                .offset(x = rightArrowOffset.dp)
        )
    }
}

/**
 * 手势指示器
 */
@Composable
private fun GestureIndicator(
    icon: ImageVector,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Medium
        )
    }
}


/**
 * 手势说明项
 */
@Composable
private fun GestureExplanationItem(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    description: String,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Card))
            .background(cardColor)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图标
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(LqRadius.Tile))
                .background(iconColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        // 文字
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = textColor
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
        }
    }
}

/**
 * 教程功能项
 */
@Composable
private fun TutorialFeatureItem(
    title: String,
    description: String,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Card))
            .background(cardColor)
            .padding(16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = textColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor
        )
    }
}

/**
 * 图集管理教程页面
 */
@Composable
private fun AlbumManagementTutorialPage(
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        
        Icon(
            imageVector = Icons.Outlined.Collections,
            contentDescription = null,
            tint = LqIconTint.GreenAlt,
            modifier = Modifier.size(48.dp)
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.tutorial_album_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = textColor
        )
        
        Text(
            text = stringResource(R.string.tutorial_album_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor,
            modifier = Modifier.padding(top = 4.dp)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 图集网格演示
        AlbumGridDemo(
            cardColor = cardColor,
            accentColor = accentColor,
            isDarkTheme = isDarkTheme
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_album_down_title),
            description = stringResource(R.string.tutorial_album_down_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_album_create_title),
            description = stringResource(R.string.tutorial_album_create_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_album_edit_title),
            description = stringResource(R.string.tutorial_album_edit_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_album_view_title),
            description = stringResource(R.string.tutorial_album_view_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        BottomSwipeHint(secondaryTextColor = secondaryTextColor)
    }
}

/**
 * 图集网格演示
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun AlbumGridDemo(
    cardColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "album_grid")
    
    // 使用 Reverse 避免跳跃
    val highlightAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "highlight"
    )
    
    // r972：#AF52DE 没有同值令牌（LqIconTint.Purple 是另一档 #BF5AF2），保留字面量：
    // 它只是演示图集卡片上的一个装饰色块，不参与任何页面角色，后续要收再说。
    val albumColors = listOf(
        LqIconTint.RedAlt,
        LqIconTint.GreenAlt,
        LqColor.AccentBlue,
        Color(0xFFAF52DE)
    )
    
    val emojis = listOf("📸", "🏖️", "🎉", "❤️")
    val names = listOf(
        stringResource(R.string.tutorial_album_name_featured),
        stringResource(R.string.tutorial_album_name_travel),
        stringResource(R.string.tutorial_album_name_party),
        stringResource(R.string.tutorial_album_name_favorites)
    )
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(LqRadius.Group))
            .background(cardColor)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(4) { index ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(60.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(LqRadius.Tile))
                            .background(
                                albumColors[index].copy(
                                    alpha = if (index == 1) highlightAlpha else 0.2f
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = emojis[index],
                            fontSize = LqFont.Title
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = names[index],
                        style = MaterialTheme.typography.labelSmall,
                        color = LqColor.primaryText(isDarkTheme),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * 回收站教程页面
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun RecycleBinTutorialPage(
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = null,
            tint = LqIconTint.Orange,
            modifier = Modifier.size(48.dp)
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.tutorial_recycle_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = textColor
        )
        
        Text(
            text = stringResource(R.string.tutorial_recycle_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor,
            modifier = Modifier.padding(top = 4.dp)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 回收站动画演示
        RecycleBinDemo(
            cardColor = cardColor,
            isDarkTheme = isDarkTheme
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_recycle_enter_title),
            description = stringResource(R.string.tutorial_recycle_enter_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_recycle_restore_title),
            description = stringResource(R.string.tutorial_recycle_restore_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_recycle_delete_title),
            description = stringResource(R.string.tutorial_recycle_delete_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        BottomSwipeHint(secondaryTextColor = secondaryTextColor)
    }
}

/**
 * 回收站动画演示 - 使用 Reverse 避免跳跃
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun RecycleBinDemo(
    cardColor: Color,
    isDarkTheme: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "recycle_bin")
    
    // 照片落入动画 - 使用 Reverse 来回运动
    val photoOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "photo_fall"
    )
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(LqRadius.Group))
            .background(cardColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(140.dp)) {
            val centerX = size.width / 2
            val centerY = size.height / 2
            
            // 回收站桶
            val binWidth = 50.dp.toPx()
            val binHeight = 60.dp.toPx()
            val binX = centerX - binWidth / 2
            val binY = centerY - binHeight / 2 + 15.dp.toPx()
            
            // 桶身
            drawRoundRect(
                color = LqIconTint.Orange.copy(alpha = 0.3f),
                topLeft = Offset(binX, binY + 8.dp.toPx()),
                size = Size(binWidth, binHeight - 8.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx())
            )
            
            // 桶盖
            drawRoundRect(
                color = LqIconTint.Orange.copy(alpha = 0.5f),
                topLeft = Offset(binX - 3.dp.toPx(), binY),
                size = Size(binWidth + 6.dp.toPx(), 10.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
            
            // 照片来回移动动画
            val photoY = -30.dp.toPx() + 50.dp.toPx() * photoOffset
            val photoAlpha = 0.4f + 0.4f * (1f - photoOffset)
            val photoSize = 25.dp.toPx()
            
            drawRoundRect(
                color = LqColor.AccentBlue.copy(alpha = photoAlpha),
                topLeft = Offset(centerX - photoSize / 2, photoY),
                size = Size(photoSize, photoSize),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
        }
        
        Text(
            text = stringResource(R.string.tutorial_recycle_demo_hint),
            style = MaterialTheme.typography.labelMedium,
            color = LqIconTint.Orange,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}

/**
 * 设置教程页面
 */
@Composable
private fun SettingsTutorialPage(
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        
        Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = null,
            tint = LqColor.secondaryText(),
            modifier = Modifier.size(48.dp)
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.tutorial_settings_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold
            ),
            color = textColor
        )
        
        Text(
            text = stringResource(R.string.tutorial_settings_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor,
            modifier = Modifier.padding(top = 4.dp)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 设置项演示
        SettingsDemo(
            cardColor = cardColor,
            accentColor = accentColor,
            isDarkTheme = isDarkTheme
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_settings_enter_title),
            description = stringResource(R.string.tutorial_settings_enter_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_settings_display_title),
            description = stringResource(R.string.tutorial_settings_display_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_settings_recommend_title),
            description = stringResource(R.string.tutorial_settings_recommend_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        TutorialFeatureItem(
            title = stringResource(R.string.tutorial_settings_haptic_title),
            description = stringResource(R.string.tutorial_settings_haptic_desc),
            cardColor = cardColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        BottomSwipeHint(secondaryTextColor = secondaryTextColor)
    }
}

/**
 * 设置页面演示
 */
@Composable
private fun SettingsDemo(
    cardColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "settings")
    
    // 使用 Reverse 平滑切换
    val toggleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "toggle"
    )
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(LqRadius.Group))
            .background(cardColor)
            .padding(16.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 模拟设置项
            SettingsDemoItem(
                title = stringResource(R.string.tutorial_settings_demo_haptic),
                isToggled = toggleProgress > 0.5f,
                toggleColor = LqIconTint.GreenAlt,
                isDarkTheme = isDarkTheme
            )
            
            SettingsDemoItem(
                title = stringResource(R.string.tutorial_settings_demo_live_sound),
                isToggled = true,
                toggleColor = LqColor.AccentBlue,
                isDarkTheme = isDarkTheme
            )
            
            SettingsDemoItem(
                title = stringResource(R.string.tutorial_settings_demo_hdr),
                isToggled = toggleProgress > 0.5f,
                toggleColor = accentColor,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

/**
 * 设置演示项
 */
@Composable
private fun SettingsDemoItem(
    title: String,
    isToggled: Boolean,
    toggleColor: Color,
    isDarkTheme: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Chip))
            .background(LqColor.fillOnCard(isDarkTheme))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = LqColor.primaryText(isDarkTheme)
        )
        
        // 模拟开关
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(LqRadius.Tile))
                // r972：#787880 是 iOS 开关的未激活灰，没有同值令牌（controlTrack 是 #E5E5EA/#3A3A3C，
                // 不是这一档）——它是演示开关的静态灰，保留字面量。
                .background(if (isToggled) toggleColor else Color(0xFF787880).copy(alpha = 0.3f))
        ) {
            val offset by animateFloatAsState(
                targetValue = if (isToggled) 18f else 2f,
                animationSpec = tween(200),
                label = "toggle_offset"
            )
            
            Box(
                modifier = Modifier
                    .offset(x = offset.dp, y = 2.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}
