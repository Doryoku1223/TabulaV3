package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.tabula.v3.ui.components.lqGlassSwitchColors
import com.tabula.v3.ui.components.LqButton
import com.tabula.v3.ui.components.LqButtonTone
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqWidthClass
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.preferences.CardStyleMode
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.util.LqDateFormat
import kotlinx.coroutines.launch
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.theme.LqPreviewStack
import com.tabula.v3.ui.components.LqSwitch

// iOS 18 风格颜色
private val iOS18Blue = LqColor.AccentBlue
// r271 / #81：四个角色整页跟随系统主题。用 @Composable getter 让本页所有引用点一个都不用改，
// 也保证「背景 / 卡片 / 主文字 / 次要文字」在深色下一起换，不会出现白底白字。
private val iOS18TextPrimary: Color
    @Composable get() = LqColor.onboardingTextPrimary(LocalIsDarkTheme.current)
private val iOS18TextSecondary: Color
    @Composable get() = LqColor.onboardingTextSecondary(LocalIsDarkTheme.current)
private val iOS18Background: Color
    @Composable get() = LqColor.onboardingBackground(LocalIsDarkTheme.current)
private val iOS18SheetBackground: Color
    @Composable get() = LqColor.onboardingSheet(LocalIsDarkTheme.current)

// r963（P1-16 设置族）：描边两档并入令牌。浅色**逐位相同**（#E5E5EA / #D1D1D6），
// 深色随之变暗（hairline #38383A / border #3A3A3C），不再是白板上的亮线。
private val iOS18Hairline: Color
    @Composable get() = LqColor.divider(LocalIsDarkTheme.current)
private val iOS18Outline: Color
    @Composable get() = LqColor.fieldBorder(LocalIsDarkTheme.current)

// r964：预览小卡（浮在 sheet 卡上、里面还压着主文字的那一层）。
// 原先写死 `Color.White`，深色下卡片底仍是白的、文字走 [iOS18TextPrimary] 也变白 —— 白底白字。
// 角色就是「抬升一层的卡片」[LqColor.cardElevated]：浅色纯白（逐像素不变）、深色 #2C2C2E。
private val iOS18PreviewCard: Color
    @Composable get() = LqColor.cardElevated(LocalIsDarkTheme.current)

/**
 * 个性化设置流程 - iOS 18 风格（全屏）
 * 
 * 5页设置：
 * 1. 顶部显示设置（索引 vs 日期）
 * 2. 卡片样式设置（固定 vs 自适应）
 * 3. 切换样式设置（流转 vs 轻掠）
 * 4. 推荐模式设置
 * 5. 标识显示与快捷操作
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun PersonalizationScreen(
    preferences: AppPreferences,
    onComplete: () -> Unit,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    // 设置状态
    var topBarMode by remember { mutableStateOf(preferences.topBarDisplayMode) }
    var cardStyleMode by remember { mutableStateOf(preferences.cardStyleMode) }
    var swipeStyle by remember { mutableStateOf(preferences.swipeStyle) }
    var recommendMode by remember { mutableStateOf(preferences.recommendMode) }
    var showHdrBadges by remember { mutableStateOf(preferences.showHdrBadges) }
    var showMotionBadges by remember { mutableStateOf(preferences.showMotionBadges) }
    var quickActionEnabled by remember { mutableStateOf(preferences.quickActionButtonEnabled) }
    
    // Pager 状态
    val pagerState = rememberPagerState(pageCount = { 5 })
    
    // 监听页面变化，自动保存设置（解决滑动切换页面时设置不生效的问题）
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .collect { _ ->
                // 每次页面切换时保存当前所有设置
                saveAllSettings(
                    preferences, topBarMode, cardStyleMode, swipeStyle,
                    recommendMode, showHdrBadges, showMotionBadges, quickActionEnabled
                )
            }
    }
    
    // task: a11y-rest —— 底部主按钮是骨架最后一行，手机档底部内边距**恒 16dp**（逐像素不变）；
    // 宽屏档（≥600dp）a11y 根节点少算一条状态栏，贴底 16dp 的按钮整块落到可见区外（实测 [0,0][0,0]），
    // 抬到与已验收的底部 Dock 同一几何（navigationBarsPadding + 状态栏高 + 8dp）。
    // 代价：HorizontalPager 可视高减少 Δ（各页均可滚，不截断）。
    val isWideLayout = LqResponsive.widthClass() == LqWidthClass.EXPANDED
    val ctaBottomPadding = if (isWideLayout) LqResponsive.bottomDockBottomPadding() else 16.dp

    // 全屏白色背景
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(iOS18Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 顶部区域：跳过按钮（最后一页不显示）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp)
            ) {
                if (pagerState.currentPage < 4) {
                    // r679（用户：「整个设置页面都排查一下」）：裸 TextButton 迁 LqButton Text 档
                    //（弱动作语义一致），引导页强调色 iOS18Blue 继续作 accent。
                    LqButton(
                        text = stringResource(R.string.personalization_skip),
                        onClick = {
                            HapticFeedback.lightTap(context)
                            saveAllSettings(preferences, topBarMode, cardStyleMode, swipeStyle,
                                recommendMode, showHdrBadges, showMotionBadges, quickActionEnabled)
                            onSkip()
                        },
                        tone = LqButtonTone.Text,
                        accentColor = iOS18Blue,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
            
            // 内容区域
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                userScrollEnabled = true
            ) { page ->
                when (page) {
                    0 -> TopBarDisplayPage(
                        selected = topBarMode,
                        onSelect = { 
                            topBarMode = it
                            preferences.topBarDisplayMode = it
                        }
                    )
                    1 -> CardStylePage(
                        selected = cardStyleMode,
                        onSelect = {
                            cardStyleMode = it
                            preferences.cardStyleMode = it
                        }
                    )
                    2 -> SwipeStylePage(
                        selected = swipeStyle,
                        onSelect = {
                            swipeStyle = it
                            preferences.swipeStyle = it
                        }
                    )
                    3 -> RecommendModePage(
                        selected = recommendMode,
                        onSelect = {
                            recommendMode = it
                            preferences.recommendMode = it
                        }
                    )
                    4 -> BadgesAndQuickActionPage(
                        showHdrBadges = showHdrBadges,
                        showMotionBadges = showMotionBadges,
                        quickActionEnabled = quickActionEnabled,
                        onHdrBadgesChange = {
                            showHdrBadges = it
                            preferences.showHdrBadges = it
                        },
                        onMotionBadgesChange = {
                            showMotionBadges = it
                            preferences.showMotionBadges = it
                        },
                        onQuickActionChange = {
                            quickActionEnabled = it
                            preferences.quickActionButtonEnabled = it
                        }
                    )
                }
            }
            
            // 页面指示器
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(5) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) iOS18Blue
                                else iOS18Outline
                            )
                    )
                }
            }
            
            // 底部按钮 - iOS 风格
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp)
                    .padding(bottom = ctaBottomPadding)
            ) {
                val isLastPage = pagerState.currentPage == 4

                // r679（用户：「整个设置页面都排查一下」）：裸 Button（50dp 高）迁 LqButton
                // Primary——44dp/14dp 圆角/强调色实心黑字，与全 App 主按钮一致。
                LqButton(
                    text = if (isLastPage) {
                        stringResource(R.string.personalization_start)
                    } else {
                        stringResource(R.string.personalization_continue)
                    },
                    onClick = {
                        HapticFeedback.heavyTap(context)
                        if (isLastPage) {
                            saveAllSettings(preferences, topBarMode, cardStyleMode, swipeStyle,
                                recommendMode, showHdrBadges, showMotionBadges, quickActionEnabled)
                            onComplete()
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    tone = LqButtonTone.Primary,
                    accentColor = iOS18Blue,
                    fillWidth = true
                )
            }
        }
    }
}

private fun saveAllSettings(
    preferences: AppPreferences,
    topBarMode: TopBarDisplayMode,
    cardStyleMode: CardStyleMode,
    swipeStyle: SwipeStyle,
    recommendMode: RecommendMode,
    showHdrBadges: Boolean,
    showMotionBadges: Boolean,
    quickActionEnabled: Boolean
) {
    preferences.topBarDisplayMode = topBarMode
    preferences.cardStyleMode = cardStyleMode
    preferences.swipeStyle = swipeStyle
    preferences.recommendMode = recommendMode
    preferences.showHdrBadges = showHdrBadges
    preferences.showMotionBadges = showMotionBadges
    preferences.quickActionButtonEnabled = quickActionEnabled
}

// ==================== 第1页：顶部显示设置 ====================

@Composable
private fun TopBarDisplayPage(
    selected: TopBarDisplayMode,
    onSelect: (TopBarDisplayMode) -> Unit
) {
    val context = LocalContext.current
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        
        // 标题
        Text(
            text = stringResource(R.string.personalization_top_bar_title),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.personalization_top_bar_subtitle),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.weight(1f))
        
        // 对比展示区域 - iOS 18 风格（分离式设计）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 索引模式
            iOS18ComparisonItem(
                modifier = Modifier.weight(1f),
                isSelected = selected == TopBarDisplayMode.INDEX,
                onClick = {
                    HapticFeedback.lightTap(context)
                    onSelect(TopBarDisplayMode.INDEX)
                },
                preview = {
                    // task: i18n-preview —— 索引示例与 TopBar INDEX 分支同口径：`当前序号/总数`。
                    TopBarPreviewBox(displayText = "3/15")
                },
                label = stringResource(R.string.personalization_top_bar_index)
            )
            
            // 日期模式
            iOS18ComparisonItem(
                modifier = Modifier.weight(1f),
                isSelected = selected == TopBarDisplayMode.DATE,
                onClick = {
                    HapticFeedback.lightTap(context)
                    onSelect(TopBarDisplayMode.DATE)
                },
                preview = {
                    // task: i18n-preview —— 必须由牌堆顶栏同一个格式化函数生成（词序 `2026 Jan`），
                    // 不能硬编码 `Jan 2026`，否则预览与真实显示相反。
                    TopBarPreviewBox(
                        displayText = LqDateFormat.monthYear(LqDateFormat.PREVIEW_MILLIS)
                    )
                },
                label = stringResource(R.string.personalization_top_bar_date)
            )
        }
        
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TopBarPreviewBox(displayText: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(LqRadius.Frame))
            .background(iOS18SheetBackground)
            .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Frame)),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(LqRadius.Chip))
                .background(iOS18PreviewCard),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = displayText,
                fontWeight = FontWeight.SemiBold,
                fontSize = LqFont.Body,
                color = iOS18TextPrimary,
                modifier = Modifier.padding(vertical = 10.dp)
            )
        }
    }
}

// ==================== 第2页：卡片样式设置 ====================

@Composable
private fun CardStylePage(
    selected: CardStyleMode,
    onSelect: (CardStyleMode) -> Unit
) {
    val context = LocalContext.current
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        
        Text(
            text = stringResource(R.string.personalization_card_style_title),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.personalization_card_style_subtitle),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.weight(1f))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 固定样式
            iOS18ComparisonItem(
                modifier = Modifier.weight(1f),
                isSelected = selected == CardStyleMode.FIXED,
                onClick = {
                    HapticFeedback.lightTap(context)
                    onSelect(CardStyleMode.FIXED)
                },
                preview = {
                    CardStylePreviewBox(isFixed = true)
                },
                label = stringResource(R.string.personalization_card_style_fixed)
            )
            
            // 自适应样式
            iOS18ComparisonItem(
                modifier = Modifier.weight(1f),
                isSelected = selected == CardStyleMode.ADAPTIVE,
                onClick = {
                    HapticFeedback.lightTap(context)
                    onSelect(CardStyleMode.ADAPTIVE)
                },
                preview = {
                    CardStylePreviewBox(isFixed = false)
                },
                label = stringResource(R.string.personalization_card_style_adaptive)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = if (selected == CardStyleMode.FIXED) 
                stringResource(R.string.personalization_card_style_fixed_hint) 
            else 
                stringResource(R.string.personalization_card_style_adaptive_hint),
            fontSize = LqFont.Body,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CardStylePreviewBox(isFixed: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(LqRadius.Frame))
            .background(iOS18SheetBackground)
            .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Frame)),
        contentAlignment = Alignment.Center
    ) {
        if (isFixed) {
            // 固定 3:4 比例卡片
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .height(67.dp)
                    .clip(RoundedCornerShape(LqRadius.Inset))
                    .background(Color.White)
                    .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Inset))
            )
        } else {
            // 自适应卡片（显示不同比例）
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(30.dp)
                        .height(55.dp)
                        .clip(RoundedCornerShape(LqRadius.Badge))
                        .background(Color.White)
                        .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Badge))
                )
                Box(
                    modifier = Modifier
                        .width(45.dp)
                        .height(35.dp)
                        .clip(RoundedCornerShape(LqRadius.Badge))
                        .background(Color.White)
                        .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Badge))
                )
            }
        }
    }
}

// ==================== 第3页：切换样式设置 ====================

@Composable
private fun SwipeStylePage(
    selected: SwipeStyle,
    onSelect: (SwipeStyle) -> Unit
) {
    val context = LocalContext.current
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        
        Text(
            text = stringResource(R.string.personalization_swipe_style_title),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.personalization_swipe_style_subtitle),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.weight(1f))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 流转模式
            iOS18ComparisonItem(
                modifier = Modifier.weight(1f),
                isSelected = selected == SwipeStyle.SHUFFLE,
                onClick = {
                    HapticFeedback.lightTap(context)
                    onSelect(SwipeStyle.SHUFFLE)
                },
                preview = {
                    SwipeStylePreviewBox(isShuffle = true)
                },
                label = stringResource(R.string.personalization_swipe_style_shuffle)
            )
            
            // 轻掠模式
            iOS18ComparisonItem(
                modifier = Modifier.weight(1f),
                isSelected = selected == SwipeStyle.DRAW,
                onClick = {
                    HapticFeedback.lightTap(context)
                    onSelect(SwipeStyle.DRAW)
                },
                preview = {
                    SwipeStylePreviewBox(isShuffle = false)
                },
                label = stringResource(R.string.personalization_swipe_style_draw)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = if (selected == SwipeStyle.SHUFFLE) 
                stringResource(R.string.personalization_swipe_style_shuffle_hint) 
            else 
                stringResource(R.string.personalization_swipe_style_draw_hint),
            fontSize = LqFont.Body,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SwipeStylePreviewBox(isShuffle: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(LqRadius.Frame))
            .background(iOS18SheetBackground)
            .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Frame)),
        contentAlignment = Alignment.Center
    ) {
        if (isShuffle) {
            // 流转模式：堆叠卡片
            Box {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(55.dp)
                        .offset(x = 6.dp, y = 4.dp)
                        .clip(RoundedCornerShape(LqRadius.Badge))
                        .background(LqPreviewStack.Back1)
                )
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(55.dp)
                        .offset(x = 3.dp, y = 2.dp)
                        .clip(RoundedCornerShape(LqRadius.Badge))
                        .background(LqPreviewStack.Back2)
                )
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(55.dp)
                        .clip(RoundedCornerShape(LqRadius.Badge))
                        .background(Color.White)
                        .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Badge))
                )
                Icon(
                    imageVector = Icons.Rounded.Autorenew,
                    contentDescription = null,
                    tint = iOS18Blue,
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.BottomEnd)
                        .offset(x = 10.dp, y = 10.dp)
                )
            }
        } else {
            // 轻掠模式
            Box {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(55.dp)
                        .clip(RoundedCornerShape(LqRadius.Badge))
                        .background(Color.White)
                        .border(1.dp, iOS18Hairline, RoundedCornerShape(LqRadius.Badge))
                )
                Icon(
                    imageVector = Icons.Rounded.SwipeRight,
                    contentDescription = null,
                    tint = iOS18Blue,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.CenterEnd)
                        .offset(x = 18.dp)
                )
            }
        }
    }
}

// ==================== 第4页：推荐模式设置 ====================

@Composable
private fun RecommendModePage(
    selected: RecommendMode,
    onSelect: (RecommendMode) -> Unit
) {
    val context = LocalContext.current
    
    // r700 续（用户：标题和小字固定，只有六张卡滚动）——外层 Column 不滚（标题+副标题
    // 固定在顶部），卡片区单独 weight(1f)+verticalScroll。
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        
        Text(
            text = stringResource(R.string.settings_row_recommend_mode),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.personalization_recommend_subtitle),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(28.dp))
        
        // 卡片区：独立滚动（标题/副标题固定在上方）。
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        iOS18OptionCard(
            icon = Icons.Outlined.Shuffle,
            title = stringResource(R.string.personalization_recommend_random_walk),
            description = stringResource(R.string.personalization_recommend_random_walk_desc),
            isSelected = selected == RecommendMode.RANDOM_WALK,
            onClick = {
                HapticFeedback.lightTap(context)
                onSelect(RecommendMode.RANDOM_WALK)
            }
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        iOS18OptionCard(
            icon = Icons.Outlined.PhotoLibrary,
            title = stringResource(R.string.personalization_recommend_similar),
            description = stringResource(R.string.personalization_recommend_similar_desc),
            isSelected = selected == RecommendMode.SIMILAR,
            onClick = {
                HapticFeedback.lightTap(context)
                onSelect(RecommendMode.SIMILAR)
            }
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        iOS18OptionCard(
            icon = Icons.Outlined.Schedule,
            title = stringResource(R.string.personalization_recommend_newest_first),
            description = stringResource(R.string.personalization_recommend_newest_first_desc),
            isSelected = selected == RecommendMode.DATE_DESC,
            onClick = {
                HapticFeedback.lightTap(context)
                onSelect(RecommendMode.DATE_DESC)
            }
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        iOS18OptionCard(
            icon = Icons.Outlined.History,
            title = stringResource(R.string.personalization_recommend_oldest_first),
            description = stringResource(R.string.personalization_recommend_oldest_first_desc),
            isSelected = selected == RecommendMode.DATE_ASC,
            onClick = {
                HapticFeedback.lightTap(context)
                onSelect(RecommendMode.DATE_ASC)
            }
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        iOS18OptionCard(
            icon = Icons.AutoMirrored.Outlined.TrendingDown,
            title = stringResource(R.string.personalization_recommend_largest_first),
            description = stringResource(R.string.personalization_recommend_largest_first_desc),
            isSelected = selected == RecommendMode.SIZE_DESC,
            onClick = {
                HapticFeedback.lightTap(context)
                onSelect(RecommendMode.SIZE_DESC)
            }
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        iOS18OptionCard(
            icon = Icons.AutoMirrored.Outlined.TrendingUp,
            title = stringResource(R.string.personalization_recommend_smallest_first),
            description = stringResource(R.string.personalization_recommend_smallest_first_desc),
            isSelected = selected == RecommendMode.SIZE_ASC,
            onClick = {
                HapticFeedback.lightTap(context)
                onSelect(RecommendMode.SIZE_ASC)
            }
        )
        }
    }
}

@Composable
@Suppress("ComposeNamingUppercase") // r529：iOS 18 风格演示组件，命名沿用其设计语言
private fun iOS18OptionCard(
    icon: ImageVector,
    title: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Tile))
            .background(iOS18SheetBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 图标
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(LqRadius.Chip))
                    .background(iOS18Blue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iOS18Blue,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = LqFont.Callout,
                    color = iOS18TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    fontSize = LqFont.Caption,
                    color = iOS18TextSecondary,
                    lineHeight = 16.sp
                )
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            // iOS 风格选中圆环
            iOS18RadioButton(isSelected = isSelected)
        }
    }
}

// ==================== 第5页：标识显示与快捷操作 ====================

@Composable
private fun BadgesAndQuickActionPage(
    showHdrBadges: Boolean,
    showMotionBadges: Boolean,
    quickActionEnabled: Boolean,
    onHdrBadgesChange: (Boolean) -> Unit,
    onMotionBadgesChange: (Boolean) -> Unit,
    onQuickActionChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        
        Text(
            text = stringResource(R.string.personalization_badges_title),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = stringResource(R.string.personalization_badges_subtitle),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.weight(1f))
        
        // 设置卡片 - iOS 风格
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LqRadius.Tile))
                .background(iOS18SheetBackground)
        ) {
            iOS18ToggleItem(
                title = stringResource(R.string.personalization_badges_hdr),
                description = stringResource(R.string.personalization_badges_hdr_desc),
                checked = showHdrBadges,
                onCheckedChange = {
                    HapticFeedback.lightTap(context)
                    onHdrBadgesChange(it)
                }
            )
            
            iOS18Divider()
            
            iOS18ToggleItem(
                title = stringResource(R.string.personalization_badges_live),
                description = stringResource(R.string.personalization_badges_live_desc),
                checked = showMotionBadges,
                onCheckedChange = {
                    HapticFeedback.lightTap(context)
                    onMotionBadgesChange(it)
                }
            )
            
            iOS18Divider()
            
            iOS18ToggleItem(
                title = stringResource(R.string.settings_row_quick_action),
                description = stringResource(R.string.personalization_quick_action_desc),
                checked = quickActionEnabled,
                onCheckedChange = {
                    HapticFeedback.lightTap(context)
                    onQuickActionChange(it)
                }
            )
        }
        
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
@Suppress("ComposeNamingUppercase") // r529：iOS 18 风格演示组件，命名沿用其设计语言
private fun iOS18ToggleItem(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Medium,
                fontSize = LqFont.Callout,
                color = iOS18TextPrimary
            )
            Text(
                text = description,
                fontSize = LqFont.Caption,
                color = iOS18TextSecondary
            )
        }
        
        Spacer(modifier = Modifier.width(12.dp))
        
        // r956：统一走 LqSwitch；颜色差异是有意保留的（本页演示 iOS 18 蓝）。
        LqSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accent = iOS18Blue
        )
    }
}

@Composable
@Suppress("ComposeNamingUppercase") // r529：iOS 18 风格演示组件，命名沿用其设计语言
private fun iOS18Divider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(0.5.dp)
            .background(iOS18Outline)
    )
}

// ==================== 通用组件 ====================

/**
 * iOS 18 风格对比项 - 分离式设计（无 ripple 效果）
 * 预览区域、名称、选中按钮三者分开
 */
@Composable
@Suppress("ComposeNamingUppercase") // r529：iOS 18 风格演示组件，命名沿用其设计语言
private fun iOS18ComparisonItem(
    modifier: Modifier = Modifier,
    isSelected: Boolean,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
    label: String
) {
    Column(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 预览区域
        preview()
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // 名称
        Text(
            text = label,
            fontSize = LqFont.Body,
            fontWeight = FontWeight.Medium,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // 选中按钮 - iOS 风格圆环
        iOS18RadioButton(isSelected = isSelected)
    }
}

/**
 * iOS 18 风格单选按钮
 */
@Composable
@Suppress("ComposeNamingUppercase") // r529：iOS 18 风格演示组件，命名沿用其设计语言
private fun iOS18RadioButton(isSelected: Boolean) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .then(
                if (isSelected) {
                    Modifier.background(iOS18Blue)
                } else {
                    Modifier.border(2.dp, iOS18Outline, CircleShape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            // 内部白色圆点
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}
