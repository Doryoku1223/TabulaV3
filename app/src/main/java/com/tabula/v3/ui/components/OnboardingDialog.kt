package com.tabula.v3.ui.components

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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqRadius

/**
 * 引导弹窗 - 首次使用时展示
 * 
 * 包含三个页面：
 * 1. 欢迎页 - 应用标记 + 欢迎语
 * 2. 手势演示页 - 四方向手势说明
 * 3. 结束页 - 期待表情 + 开始按钮
 */

@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
fun OnboardingDialog(
    onDismiss: () -> Unit,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    
    // 主题颜色
    val backgroundColor = LqColor.cardElevated(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText(isDarkTheme)
    val accentColor = TabulaColors.EyeGold
    
    // Pager 状态
    val pagerState = rememberPagerState(pageCount = { 3 })
    
    Dialog(
        onDismissRequest = { /* 禁止点击外部关闭 */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            shape = RoundedCornerShape(LqRadius.Dialog),
            color = backgroundColor,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(vertical = 24.dp)
            ) {
                // 内容区域
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    userScrollEnabled = true
                ) { page ->
                    when (page) {
                        0 -> WelcomePage(
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor
                        )
                        1 -> GesturePage(
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = accentColor,
                            isDarkTheme = isDarkTheme
                        )
                        2 -> ReadyPage(
                            textColor = textColor,
                            secondaryTextColor = secondaryTextColor,
                            accentColor = accentColor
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
                    repeat(3) { index ->
                        val isSelected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (isSelected) 10.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) accentColor
                                    else secondaryTextColor.copy(alpha = 0.3f)
                                )
                        )
                    }
                }
                
                // 底部按钮区域 - 只在最后一页显示开始按钮
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (pagerState.currentPage == 2) {
                        // r691：裸 Button → LqButton Primary（金实心黑字语义不变，高度 50→44 随构件）。
                        com.tabula.v3.ui.components.LqButton(
                            text = stringResource(R.string.ob_start_button),
                            onClick = {
                                HapticFeedback.heavyTap(context)
                                onComplete()
                            },
                            tone = com.tabula.v3.ui.components.LqButtonTone.Primary,
                            accentColor = accentColor,
                            fillWidth = true
                        )
                    }
                }
            }
        }
    }
}

/**
 * 第一页：欢迎页
 */
@Composable
private fun WelcomePage(
    textColor: Color,
    secondaryTextColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 应用标记
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = stringResource(R.string.ob_logo_content_desc),
            modifier = Modifier.size(160.dp),
            contentScale = ContentScale.Fit
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 标题
        Text(
            text = stringResource(R.string.ob_welcome_title),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = LqFont.Headline
            ),
            color = textColor,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(12.dp))
        
        // 副标题
        Text(
            text = stringResource(R.string.ob_welcome_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 第二页：手势演示页
 */
@Composable
private fun GesturePage(
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    isDarkTheme: Boolean
) {
    // 动画状态
    val infiniteTransition = rememberInfiniteTransition(label = "gesture")
    
    val upArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "upArrow"
    )
    
    val downArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "downArrow"
    )
    
    val leftArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "leftArrow"
    )
    
    val rightArrowOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rightArrow"
    )
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 标题
        Text(
            text = stringResource(R.string.ob_gesture_title),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = LqFont.Title
            ),
            color = textColor,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 手势演示区域
        Box(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center
        ) {
            // 中心卡片示意
            Box(
                modifier = Modifier
                    .size(70.dp, 90.dp)
                    .clip(RoundedCornerShape(LqRadius.Tile))
                    .background(
                        Brush.linearGradient(
                            // r972：这四色是卡片占位渐变（假照片），没有同值令牌，也无页面角色，
                            // 保留字面量；将来若要收，和 ImageCard 的占位底一起定。
                            colors = if (isDarkTheme) {
                                listOf(Color(0xFF4D4D4D), Color(0xFF3D3D3D))
                            } else {
                                listOf(Color(0xFFF0F0F0), Color(0xFFE0E0E0))
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(36.dp)
                        .alpha(0.5f)
                )
            }
            
            // 上方：标记
            GestureIndicator(
                icon = Icons.Rounded.KeyboardArrowUp,
                label = stringResource(R.string.ob_gesture_up),
                color = TabulaColors.DangerRed,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = upArrowOffset.dp)
            )
            
            // 下方：整理
            GestureIndicator(
                icon = Icons.Rounded.KeyboardArrowDown,
                label = stringResource(R.string.ob_gesture_down),
                color = TabulaColors.SuccessGreen,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = downArrowOffset.dp)
            )
            
            // 左侧：下一张
            GestureIndicator(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                label = stringResource(R.string.ob_gesture_left),
                color = accentColor,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = leftArrowOffset.dp),
                isHorizontal = true
            )
            
            // 右侧：上一张
            GestureIndicator(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                label = stringResource(R.string.ob_gesture_right),
                color = accentColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = rightArrowOffset.dp),
                isHorizontal = true
            )
        }
        
        Spacer(modifier = Modifier.height(20.dp))
        
        // 提示文字
        Text(
            text = stringResource(R.string.ob_gesture_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 手势方向指示器
 */
@Composable
private fun GestureIndicator(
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
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(26.dp)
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
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Text(
                    text = label,
                    color = color,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

/**
 * 第三页：准备好了页
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun ReadyPage(
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 应用标记
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = stringResource(R.string.ob_logo_content_desc),
            modifier = Modifier.size(150.dp),
            contentScale = ContentScale.Fit
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // 标题
        Text(
            text = stringResource(R.string.ob_ready_title),
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = LqFont.Headline
            ),
            color = textColor,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // 副标题
        Text(
            text = stringResource(R.string.ob_ready_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = LqFont.Body
            ),
            color = secondaryTextColor,
            textAlign = TextAlign.Center
        )
    }
}

