package com.tabula.v3.ui.screens

import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqWidthClass
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqRadius

// iOS 18 风格颜色（与引导页/个性化页保持一致）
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

/**
 * 使用前须知页面 - iOS 18 风格（与引导页/个性化页风格统一）
 *
 * 在个性化设置完成后、进入主界面前显示。
 * 用户必须滑动到底部看完所有内容后，才能点击"我已知晓"按钮。
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

// task: i18n-disclaimer 文案迁入 res/values(-en)/strings_disclaimer.xml
@Composable
fun DisclaimerScreen(
    onAcknowledged: () -> Unit
) {
    val context = LocalContext.current

    val scrollState = rememberScrollState()

    // 检测是否滑到底部
    var hasScrolledToBottom by remember { mutableStateOf(false) }

    // r800：720dp 实测发现**这一页在宽屏上会把用户卡死** —— 判据是 `maxScroll > 0`，
    // 而 720dp×2400 上一屏就能装下全部三张卡（maxValue 恒 0），于是 `hasScrolledToBottom`
    // 永远为假：按钮永久灰着、「我已知晓」永不出现，用户进不了 App。
    // 这里补一条「内容一屏装得下 = 无需阅读到底」的判据（量高度，不看 maxValue）。
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var contentHeightPx by remember { mutableIntStateOf(0) }
    val contentFits = noticeFitsOnOneScreen(contentHeightPx, viewportHeightPx)
    val canAccept = hasScrolledToBottom || contentFits

    LaunchedEffect(scrollState) {
        snapshotFlow {
            val maxScroll = scrollState.maxValue
            val currentScroll = scrollState.value
            // 容差 50px，认为已经到底
            maxScroll > 0 && currentScroll >= maxScroll - 50
        }.collect { atBottom ->
            if (atBottom) {
                hasScrolledToBottom = true
            }
        }
    }

    // task: a11y-rest —— 底部按钮区（注释里标着"固定在底部"那一段）是骨架最后一行，不是浮层；
    // 手机档底部内边距**恒 16dp**（逐像素不变）；宽屏档（≥600dp）a11y 根节点少算一条状态栏，
    // 贴底 16dp 的按钮整块落到可见区外（实测 [0,0][0,0]），抬到与已验收的底部 Dock 同一几何。
    // 副作用（宽屏才有）：内容视口少了 Δ ⇒ 原本"一屏装得下"的档可能变成需要滚到底；
    // `contentFits` 因此翻假时 maxScroll > 0 成立，滚到底仍会点亮按钮，不会退回 r800 那个死锁。
    val isWideLayout = LqResponsive.widthClass() == LqWidthClass.EXPANDED
    val ctaBottomPadding = if (isWideLayout) LqResponsive.bottomDockBottomPadding() else 16.dp

    // 全屏白色背景 - iOS 18 风格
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
            // r713（用户拍板）：logo/标题/备注**固定不动**（移出滚动区），滚动只动卡片；
            // logo 缩小 120→72dp。头部与卡片同边距（40dp）保持视觉对齐。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                // 应用标记
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.size(72.dp),
                    contentScale = ContentScale.Fit
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 标题 - iOS 风格大标题
                Text(
                    text = stringResource(R.string.disclaimer_title),
                    fontSize = LqFont.Display,
                    fontWeight = FontWeight.Bold,
                    color = iOS18TextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.disclaimer_subtitle),
                    fontSize = LqFont.Body,
                    color = iOS18TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(20.dp))
            }

            // 可滚动的主内容（只滚卡片）
            // 两个 onSizeChanged：链上第一个拿到的是**视口**高度，第二个（在 verticalScroll 内、
            // 已被解除高度约束）拿到的是**内容**高度 —— 两者比较就知道要不要滚（r800）。
            Column(
                modifier = Modifier
                    .weight(1f)
                    .onSizeChanged { viewportHeightPx = it.height }
                    .verticalScroll(scrollState)
                    .onSizeChanged { contentHeightPx = it.height }
                    .padding(horizontal = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ========== 第一条 ==========
                DisclaimerCard(
                    number = "1",
                    title = stringResource(R.string.disclaimer_card1_title),
                    content = stringResource(R.string.disclaimer_card1_body),
                    footer = stringResource(R.string.disclaimer_card1_footer)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // ========== 第二条 ==========
                DisclaimerCard(
                    number = "2",
                    title = stringResource(R.string.disclaimer_card2_title),
                    content = stringResource(R.string.disclaimer_card2_body),
                    footer = null
                )

                Spacer(modifier = Modifier.height(12.dp))

                // ========== 第三条 ==========
                DisclaimerCard(
                    number = "3",
                    title = stringResource(R.string.disclaimer_card3_title),
                    content = stringResource(R.string.disclaimer_card3_body),
                    footer = null
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 未滑到底的下滑提示
                if (!canAccept) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = iOS18TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.disclaimer_scroll_hint),
                            fontSize = LqFont.Caption,
                            color = iOS18TextSecondary
                        )
                    }
                }

                // 底部留白，确保能滚到底
                Spacer(modifier = Modifier.height(32.dp))
            }

            // ========== 底部按钮区域（固定在底部） ==========
            // r887（R878 P1-4）：2.0 字体下按钮文案「请先阅读完以上内容」需要两行，
            // 原来 44dp 定高把第二行整行裁掉（看着像右侧被裁、还没有省略号）。
            // 两个按钮都开 flexibleHeight（文案最多 2 行 + Ellipsis、高度随内容长），
            // 并给按钮本身上方留 12dp 呼吸位 —— 之前卡片正文直接顶在按钮上沿，读起来像「贴底」。
            // 底部仍由根 Box 的 navigationBarsPadding() 让出手势条（320dp 实测净空 ≈31dp）。
            // task: a11y-rest —— 宽屏档 bottom 走 LqResponsive（手机档仍是 16dp，逐像素不变）。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp)
                    .padding(top = 12.dp, bottom = ctaBottomPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = canAccept,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 })
                ) {
                    // r691：裸 Button → LqButton Primary（iOS 蓝实心语义不变）。
                    com.tabula.v3.ui.components.LqButton(
                        text = stringResource(R.string.disclaimer_accept),
                        onClick = {
                            HapticFeedback.heavyTap(context)
                            onAcknowledged()
                        },
                        tone = com.tabula.v3.ui.components.LqButtonTone.Primary,
                        accentColor = iOS18Blue,
                        fillWidth = true,
                        flexibleHeight = true
                    )
                }

                // 按钮未出现时显示灰色禁用按钮
                if (!canAccept) {
                    // r691：禁用态灰底 → LqButton Primary disabled（accent 45% 底+字 50%，同观感）。
                    com.tabula.v3.ui.components.LqButton(
                        text = stringResource(R.string.disclaimer_accept_disabled),
                        onClick = { /* 不可点击 */ },
                        enabled = false,
                        tone = com.tabula.v3.ui.components.LqButtonTone.Primary,
                        accentColor = iOS18Blue,
                        fillWidth = true,
                        flexibleHeight = true
                    )
                }
            }
        }
    }
}

/**
 * 须知卡片组件 - iOS 18 风格
 */
@Composable
private fun DisclaimerCard(
    number: String,
    title: String,
    content: String,
    footer: String?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Tile))
            .background(iOS18SheetBackground)
            .padding(16.dp)
    ) {
        // 编号 + 标题
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 编号圆形标记
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(LqRadius.shape(LqRadius.Inset))
                    .background(iOS18Blue.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = number,
                    color = iOS18Blue,
                    fontWeight = FontWeight.Bold,
                    fontSize = LqFont.Body
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                fontSize = LqFont.Callout,
                fontWeight = FontWeight.SemiBold,
                color = iOS18TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 正文（r713：两端对齐）
        JustifiedNoteText(
            text = content,
            color = iOS18TextSecondary,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = LqFont.Body,
                lineHeight = 22.sp
            )
        )

        // 补充说明（r713：两端对齐）
        if (footer != null) {
            Spacer(modifier = Modifier.height(8.dp))
            JustifiedNoteText(
                text = footer,
                color = iOS18Blue.copy(alpha = 0.8f),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = LqFont.Caption,
                    lineHeight = 18.sp
                )
            )
        }
    }
}

/**
 * 「使用前须知」的放行判据（r800，纯函数便于单测）。
 *
 * 背景：真机/模拟器 720dp（1080×2400）上首次启动，内容一屏装得下 ⇒ 滚动范围 `maxValue == 0`，
 * 而原判据要求 `maxScroll > 0` ⇒ 永远不满足 ⇒ 「我已知晓」按钮永不出现，**首启直接卡死**。
 * 所以要补「无需滚动」这一支：内容高度 ≤ 视口高度（且两者都已测量过）就算已读完。
 *
 * 传 0 表示还没测量（首帧）⇒ 返回 false，避免刚进页面就闪一下可点。
 */
internal fun noticeFitsOnOneScreen(contentPx: Int, viewportPx: Int): Boolean =
    contentPx > 0 && viewportPx > 0 && contentPx <= viewportPx
