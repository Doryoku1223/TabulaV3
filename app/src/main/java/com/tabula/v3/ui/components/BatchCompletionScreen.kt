package com.tabula.v3.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import nl.dionsegijn.konfetti.core.models.Shape
import nl.dionsegijn.konfetti.core.models.Size
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit
import com.tabula.v3.ui.theme.LqColor

/**
 * 一组完成总结页面
 *
 * 显示统计信息 + 礼花庆祝效果
 *
 * @param totalReviewed 本次预览的照片数量
 * @param totalMarked 标记删除的数量
 * @param onContinue 再来一组
 * @param onViewMarked 查看标记（回收站）
 * @param isLoading 是否正在加载下一组（显示加载状态）
 */
@Composable
fun BatchCompletionScreen(
    totalReviewed: Int,
    totalMarked: Int,
    onContinue: () -> Unit,
    onViewMarked: () -> Unit,
    modifier: Modifier = Modifier,
    // r843：按 ComposeParameterOrder 真修 —— 无默认值参数 → modifier → 带默认值参数。
    //（上一版把 markedBytes 放在回调前、modifier 放最后，两次都被 lint 拦下。）
    /** r839：本轮移出的字节数（0 = 不显示这一行）。文案只说事实，不承诺「已释放」。 */
    markedBytes: Long = 0L,
    isLoading: Boolean = false,
    /**
     * r880：完成页的**明确出口**。真机实测：完成页只有「再来一组 / 查看标记」，
     * 按系统返回直接退到桌面，用户以为进度丢了。传了就在这里多一枚「回到图库」。
     */
    onOpenLibrary: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var showContent by remember { mutableStateOf(false) }
    var showConfetti by remember { mutableStateOf(false) }
    
    // 动画播放状态
    var isConfigured by remember { mutableStateOf(false) }

    val isDarkTheme = LocalIsDarkTheme.current

    // 主题色
    val backgroundColor = LqColor.background(isDarkTheme)
    // r412：批量完成页玻璃化（用户勾选）——整页底走 r389 语言，卡片走 lqCardColor 半透明
    val pageBackground = com.tabula.v3.ui.components.lqScreenBackground(isDarkTheme, backgroundColor)
    val cardColor = if (com.tabula.v3.ui.components.LocalLiquidGlassEnabled.current)
        com.tabula.v3.ui.components.lqCardColor(isDarkTheme) else LqColor.elevatedControl(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText(isDarkTheme)
    val dividerColor = LqColor.divider(isDarkTheme)
    // r691：primaryButtonTextColor/secondaryButtonColor/secondaryButtonTextColor 随迁移退役
    //（图标 tint 走 r682 构件层 LocalContentColor 自动随字色）；primaryButtonColor 保留（主按钮 accent）。
    val primaryButtonColor = LqColor.actionSurface(isDarkTheme)

    // 延迟显示内容和礼花
    LaunchedEffect(Unit) {
        delay(200)
        showContent = true
        delay(300)
        showConfetti = true
        isConfigured = true
    }
    
    // 序列帧动画循环（已移除：原来播放上游的 15 帧小猫）

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(pageBackground),
        contentAlignment = Alignment.Center
    ) {
        // 礼花效果
        if (showConfetti) {
            KonfettiView(
                modifier = Modifier.fillMaxSize(),
                parties = listOf(
                    // 从左上角
                    Party(
                        speed = 8f,
                        maxSpeed = 16f,
                        damping = 0.92f,
                        angle = 315,
                        spread = 50,
                        colors = listOf(
                            0xFFFFD54F.toInt(),
                            0xFFFF7043.toInt(),
                            0xFF66BB6A.toInt()
                        ),
                        shapes = listOf(Shape.Circle),
                        size = listOf(Size(10), Size(14)),
                        position = Position.Relative(0.0, 0.0),
                        emitter = Emitter(duration = 3, TimeUnit.SECONDS).perSecond(20)
                    ),
                    // 从右上角
                    Party(
                        speed = 8f,
                        maxSpeed = 16f,
                        damping = 0.92f,
                        angle = 225,
                        spread = 50,
                        colors = listOf(
                            0xFFFFD54F.toInt(),
                            0xFFFF8A65.toInt(),
                            0xFF81C784.toInt()
                        ),
                        shapes = listOf(Shape.Circle),
                        size = listOf(Size(10), Size(14)),
                        position = Position.Relative(1.0, 0.0),
                        emitter = Emitter(duration = 3, TimeUnit.SECONDS).perSecond(20)
                    )
                )
            )
        }

        // 主要内容
        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn(animationSpec = tween(600)) + scaleIn(
                initialScale = 0.8f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ),
            exit = fadeOut() + scaleOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // 完成标记：应用图标本身（金底照片卡 + 勾），落定后轻微呼吸
                val markPulse = rememberInfiniteTransition(label = "markPulse")
                val markScale by markPulse.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.04f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                    ),
                    label = "markScale"
                )
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = stringResource(R.string.batch_done_content_desc),
                    modifier = Modifier
                        .size(140.dp)
                        .padding(bottom = 16.dp)
                        .graphicsLayer {
                            scaleX = markScale
                            scaleY = markScale
                        }
                )

                // 完成文字
                Text(
                    text = stringResource(R.string.batch_done_title),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Display
                    ),
                    color = textColor
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 统计卡片
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardColor)
                        .padding(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.batch_done_section),
                            style = MaterialTheme.typography.bodyLarge,
                            color = secondaryTextColor
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // 预览数量
                            StatItem(
                                icon = Icons.Default.Check,
                                iconColor = TabulaColors.SuccessGreen,
                                value = totalReviewed,
                                label = stringResource(R.string.batch_done_photos_unit),
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor
                            )

                            // 分隔
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(60.dp)
                                    .background(dividerColor)
                            )

                            // 标记数量
                            StatItem(
                                icon = Icons.Default.Delete,
                                iconColor = TabulaColors.DangerRed,
                                value = totalMarked,
                                label = stringResource(R.string.batch_done_deleted_unit),
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor
                            )
                        }
                    }

                    // r839（P2-04）：本轮移出多少空间。只说「移入回收站」—— 真正释放要等用户清空回收站。
                    if (markedBytes > 0L) {
                        Text(
                            text = stringResource(
                                R.string.batch_done_recycled_bytes,
                                com.tabula.v3.ui.util.LqSizeFormat.of(markedBytes)
                            ),
                            color = secondaryTextColor,
                            fontSize = LqFont.Caption,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // 再来一组按钮
                // r691：裸 Button → LqButton Primary（accent 语义不变；禁用态随构件 45%）。
                com.tabula.v3.ui.components.LqButton(
                    // r698（Spec 审查找回）：loading 动态文案「正在分析相似照片…」随 r693 迁移丢失——恢复。
                    text = if (isLoading) {
                        stringResource(R.string.batch_done_analyzing)
                    } else {
                        stringResource(R.string.batch_done_again)
                    },
                    onClick = {
                        if (!isLoading) {
                            HapticFeedback.mediumTap(context)
                            onContinue()
                        }
                    },
                    enabled = !isLoading,
                    tone = com.tabula.v3.ui.components.LqButtonTone.Primary,
                    accentColor = primaryButtonColor,
                    fillWidth = true,
                    loading = isLoading
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 查看标记按钮
                // r691：裸 Button → LqButton Secondary + leading 图标（图标随字色，r682 构件层）。
                com.tabula.v3.ui.components.LqButton(
                    text = stringResource(R.string.batch_done_view_marked),
                    onClick = {
                        HapticFeedback.mediumTap(context)
                        onViewMarked()
                    },
                    tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
                    fillWidth = true,
                    leading = {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = null,
                            // r698：显式 tint 移除——r682 构件层 LocalContentColor 自动随字色。
                            modifier = Modifier.size(20.dp)
                        )
                    }
                )

                // r880：完成页的明确出口（真机实测：只按返回会直接退到桌面）。
                if (onOpenLibrary != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    com.tabula.v3.ui.components.LqButton(
                        text = context.getString(com.tabula.v3.R.string.deck_back_to_library),
                        onClick = {
                            HapticFeedback.mediumTap(context)
                            onOpenLibrary.invoke()
                        },
                        tone = com.tabula.v3.ui.components.LqButtonTone.Secondary,
                        fillWidth = true
                    )
                }
            }
        }
    }
}

/**
 * 统计项
 */
@Composable
private fun StatItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    value: Int,
    label: String,
    textColor: Color,
    secondaryTextColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$value",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = textColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = secondaryTextColor
        )
    }
}
