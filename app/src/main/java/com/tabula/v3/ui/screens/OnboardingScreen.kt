package com.tabula.v3.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqWidthClass
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LocalIsDarkTheme

// iOS 18 风格颜色
private val iOS18Blue = LqColor.AccentBlue
// r271 / #81：四个角色整页跟随系统主题。用 @Composable getter 让三页几十处引用点一个都不用改，
// 也保证「背景 / 卡片 / 主文字 / 次要文字」在深色下一起换，不会出现白底白字。
private val iOS18TextPrimary: Color
    @Composable get() = LqColor.onboardingTextPrimary(LocalIsDarkTheme.current)
private val iOS18TextSecondary: Color
    @Composable get() = LqColor.onboardingTextSecondary(LocalIsDarkTheme.current)
private val iOS18Background: Color
    @Composable get() = LqColor.onboardingBackground(LocalIsDarkTheme.current)
private val iOS18SheetBackground: Color
    @Composable get() = LqColor.onboardingSheet(LocalIsDarkTheme.current)

/**
 * 全屏引导页 - iOS 18 风格（全屏白色背景）
 * 
 * 包含三个页面：
 * 1. 欢迎页 - 应用标记 + 欢迎语
 * 2. 手势演示页 - 四方向手势说明
 * 3. 结束页 - 期待表情 + 两个选择按钮
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun OnboardingScreen(
    onSkipToMain: () -> Unit,
    onPersonalize: () -> Unit
) {
    val context = LocalContext.current
    
    // Pager 状态
    val pagerState = rememberPagerState(pageCount = { 3 })
    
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
            // 内容区域
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                userScrollEnabled = true
            ) { page ->
                when (page) {
                    0 -> OnboardingWelcomePage()
                    1 -> OnboardingGesturePage()
                    2 -> OnboardingReadyPage(
                        onPersonalize = {
                            HapticFeedback.heavyTap(context)
                            onPersonalize()
                        },
                        onSkip = {
                            HapticFeedback.lightTap(context)
                            onSkipToMain()
                        }
                    )
                }
            }
            
            // 页面指示器
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(3) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            // r977：未选中圆点借 LqColor.fieldBorder(false)（逐位同值 #D1D1D6）。
                            // 借用理由（与 r972 留字面量的判断相反，是用户本轮拍板）：
                            // 值只有这一档、圆点又只有一个消费者，为它单开一支令牌反而多一个「同值别名」。
                            .background(
                                if (isSelected) iOS18Blue
                                else LqColor.fieldBorder(dark = false)
                            )
                    )
                }
            }
        }
    }
}

/**
 * 第一页：欢迎页 - iOS 18 风格
 */
@Composable
private fun OnboardingWelcomePage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 应用标记
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(160.dp),
            contentScale = ContentScale.Fit
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // 标题 - iOS 风格大标题
        Text(
            text = stringResource(R.string.onboarding_welcome_title),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // 副标题
        Text(
            text = stringResource(R.string.onboarding_welcome_subtitle),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 第二页：手势演示页 - iOS 18 风格
 */
@Composable
private fun OnboardingGesturePage() {
    // 动画状态
    val infiniteTransition = rememberInfiniteTransition(label = "gesture")
    
    val upArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "upArrow"
    )
    
    val downArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "downArrow"
    )
    
    val leftArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "leftArrow"
    )
    
    val rightArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rightArrow"
    )
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 标题
        Text(
            text = stringResource(R.string.onboarding_gesture_title),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(48.dp))
        
        // 手势演示区域
        Box(
            modifier = Modifier.size(260.dp),
            contentAlignment = Alignment.Center
        ) {
            // 中心卡片示意
            Box(
                modifier = Modifier
                    .size(90.dp, 120.dp)
                    .clip(RoundedCornerShape(LqRadius.Card))
                    .background(iOS18SheetBackground),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(0.5f)
                )
            }
            
            // 上方：标记
            OnboardingGestureIndicator(
                icon = Icons.Rounded.KeyboardArrowUp,
                label = stringResource(R.string.onboarding_gesture_mark),
                color = LqIconTint.RedAlt,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = upArrowOffset.dp)
            )
            
            // 下方：整理
            OnboardingGestureIndicator(
                icon = Icons.Rounded.KeyboardArrowDown,
                label = stringResource(R.string.onboarding_gesture_sort),
                color = LqIconTint.GreenAlt,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = downArrowOffset.dp)
            )
            
            // 左侧：下一张
            OnboardingGestureIndicator(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                label = stringResource(R.string.onboarding_gesture_next),
                color = iOS18Blue,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = leftArrowOffset.dp),
                isHorizontal = true
            )
            
            // 右侧：上一张
            OnboardingGestureIndicator(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                label = stringResource(R.string.onboarding_gesture_prev),
                color = iOS18Blue,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = rightArrowOffset.dp),
                isHorizontal = true
            )
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // 提示文字
        Text(
            text = stringResource(R.string.onboarding_gesture_hint),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 手势方向指示器
 */
@Composable
private fun OnboardingGestureIndicator(
    icon: ImageVector,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    isHorizontal: Boolean = false
) {
    if (isHorizontal) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon == Icons.AutoMirrored.Rounded.KeyboardArrowLeft) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    } else {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (icon == Icons.Rounded.KeyboardArrowUp) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

/**
 * 第三页：准备好了页 - iOS 18 风格
 */
@Composable
private fun OnboardingReadyPage(
    onPersonalize: () -> Unit,
    onSkip: () -> Unit
) {
    // task: a11y-rest —— 两颗 CTA 是骨架最后一行，手机档底部内边距**恒 16dp**（逐像素不变）；
    // 宽屏档（≥600dp）a11y 根节点少算一条状态栏，贴底 16dp 的按钮整块落到可见区外（实测 [0,0][0,0]），
    // 抬到与已验收的底部 Dock 同一几何（navigationBarsPadding + 状态栏高 + 8dp）。
    val isWideLayout = LqResponsive.widthClass() == LqWidthClass.EXPANDED
    val ctaBottomPadding = if (isWideLayout) LqResponsive.bottomDockBottomPadding() else 16.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))
        
        // 应用标记
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(150.dp),
            contentScale = ContentScale.Fit
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // 标题
        Text(
            text = stringResource(R.string.onboarding_ready_title),
            fontSize = LqFont.Display,
            fontWeight = FontWeight.Bold,
            color = iOS18TextPrimary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // 副标题
        Text(
            text = stringResource(R.string.onboarding_ready_subtitle),
            fontSize = LqFont.Callout,
            color = iOS18TextSecondary,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.weight(1f))
        
        // 底部按钮区域 - iOS 18 风格
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = ctaBottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 个性化设置按钮（主按钮）- iOS 蓝色
            // r691：裸 Button → LqButton Primary。
            com.tabula.v3.ui.components.LqButton(
                text = stringResource(R.string.onboarding_cta_personalize),
                onClick = onPersonalize,
                tone = com.tabula.v3.ui.components.LqButtonTone.Primary,
                accentColor = iOS18Blue,
                fillWidth = true
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // 直接使用按钮（次要按钮）
            // r691：裸 TextButton → LqButton Text 档（弱动作语义一致）。
            com.tabula.v3.ui.components.LqButton(
                text = stringResource(R.string.onboarding_cta_skip),
                onClick = onSkip,
                tone = com.tabula.v3.ui.components.LqButtonTone.Text,
                accentColor = iOS18Blue,
                fillWidth = true
            )
        }
    }
}
