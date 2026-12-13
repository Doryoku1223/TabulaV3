package com.tabula.v3.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqBrandTint
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.LqDocPage
import com.tabula.v3.ui.components.lqDocBodyStyle
import com.tabula.v3.ui.components.lqDocHeadingStyle
import com.tabula.v3.ui.theme.LqRadius

/**
 * 支持开发者页面
 * 展示作者寄语和打赏二维码
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

// task: i18n-support 文案迁入 res/values(-en)/strings_support.xml
@Composable
fun SupportScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val cardColor = if (isDarkTheme) TabulaColors.CatBlackLight.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.9f)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText(isDarkTheme)
    val accentColor = TabulaColors.EyeGold

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // 背景图片（复用关于页面背景）
        Image(
            painter = painterResource(id = R.drawable.about_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        
        // 半透明遮罩
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isDarkTheme) Color.Black.copy(alpha = 0.5f)
                    else Color.White.copy(alpha = 0.3f)
                )
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                // navigationBarsPadding 移到滚动内容底部，实现沉浸式效果
        ) {
            // 顶部导航栏
            // ========== 顶部导航栏（r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中） ==========
            LqTopBar(
                title = stringResource(R.string.support_title),
                textColor = textColor,
                onBack = {
                    HapticFeedback.lightTap(context)
                    onNavigateBack()
                }
            )
            
            // 内容
            // 使用 rememberSaveable 保存滚动位置
            val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
            // r602：统一文档版式（左右 20dp / 正文 15sp·行高 24sp / 小标题 17sp 半粗 / 底部安全区）
            LqDocPage(
                backgroundColor = Color.Transparent,
                scrollState = scrollState,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                
                // 感谢语卡片
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = LqRadius.shape(LqRadius.Group),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // 小猫图片
                        Image(
                            painter = painterResource(id = R.drawable.logo),
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            contentScale = ContentScale.Fit
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = stringResource(R.string.support_thanks_title),
                            style = lqDocHeadingStyle(),
                            color = textColor
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = stringResource(R.string.support_thanks_body),
                            style = lqDocBodyStyle(),
                            color = secondaryTextColor,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // 作者寄语卡片
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = LqRadius.shape(LqRadius.Group),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.support_letter_title),
                            style = lqDocHeadingStyle(),
                            color = textColor
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = stringResource(R.string.support_letter_p1),
                            style = lqDocBodyStyle(),
                            color = secondaryTextColor,
                            lineHeight = 24.sp
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = stringResource(R.string.support_letter_p2),
                            style = lqDocBodyStyle(),
                            color = secondaryTextColor,
                            lineHeight = 24.sp
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = stringResource(R.string.support_letter_p3),
                            style = lqDocBodyStyle(),
                            color = secondaryTextColor,
                            lineHeight = 24.sp
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = stringResource(R.string.support_letter_p4),
                            style = lqDocBodyStyle(),
                            color = secondaryTextColor,
                            lineHeight = 24.sp
                        )
                        
                    }
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // 打赏二维码卡片
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = LqRadius.shape(LqRadius.Group),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.support_donate_title),
                            style = lqDocHeadingStyle(),
                            color = textColor
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = stringResource(R.string.support_donate_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor
                        )
                        
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        // 二维码区域
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // 微信支付
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(RoundedCornerShape(LqRadius.Tile))
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // 微信二维码图片
                                    Image(
                                        painter = painterResource(id = R.drawable.qr_wechat),
                                        contentDescription = stringResource(R.string.support_wechat_qr_desc),
                                        modifier = Modifier
                                            .size(110.dp)
                                            .clip(LqRadius.shape(LqRadius.Inset)),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.support_wechat_label),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = LqBrandTint.WeChatGreen
                                )
                            }
                            
                            // 支付宝
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(RoundedCornerShape(LqRadius.Tile))
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // 支付宝二维码图片
                                    Image(
                                        painter = painterResource(id = R.drawable.qr_alipay),
                                        contentDescription = stringResource(R.string.support_alipay_qr_desc),
                                        modifier = Modifier
                                            .size(110.dp)
                                            .clip(LqRadius.shape(LqRadius.Inset)),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.support_alipay_label),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = LqBrandTint.AlipayBlue
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = stringResource(R.string.support_donate_footer),
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // 感谢名单卡片
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    shape = LqRadius.shape(LqRadius.Group),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.support_credits_title),
                            style = lqDocHeadingStyle(),
                            color = textColor
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = stringResource(R.string.support_credits_intro),
                            style = lqDocBodyStyle(),
                            color = secondaryTextColor,
                            lineHeight = 22.sp
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = stringResource(R.string.support_credits_names),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = accentColor,
                            lineHeight = 24.sp
                        )
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Text(
                            text = stringResource(R.string.support_credits_footer),
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryTextColor.copy(alpha = 0.8f),
                            lineHeight = 20.sp
                        )
                    }
                }
                
            }
        }
    }
}
