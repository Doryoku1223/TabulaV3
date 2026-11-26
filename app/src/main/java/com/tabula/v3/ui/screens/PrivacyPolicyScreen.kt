package com.tabula.v3.ui.screens

import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqColor
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.LqDocPage
import com.tabula.v3.ui.components.lqDocBodyStyle
import com.tabula.v3.ui.components.lqDocHeadingStyle

/**
 * 隐私政策页面
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

// task: i18n-support 文案迁入 res/values(-en)/strings_support.xml
@Composable
fun PrivacyPolicyScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    
    val backgroundColor = LqColor.background(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = if (isDarkTheme) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.6f)
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
            .statusBarsPadding()
    ) {
        // 顶部导航栏
        // r601：统一 LqTopBar（原来只有一枚孤立返回键，标题在正文里当大标题）
        LqTopBar(
            title = stringResource(R.string.privacy_title),
            textColor = textColor,
            onBack = {
                HapticFeedback.lightTap(context)
                onNavigateBack()
            }
        )
        
        // r602：统一文档版式（左右 20dp / 正文 15sp·行高 24sp / 小标题 17sp 半粗 / 底部安全区）
        LqDocPage(backgroundColor = Color.Transparent) {
            Text(
                text = stringResource(R.string.privacy_last_updated),
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            
            // 概述
            SectionTitle(stringResource(R.string.privacy_section_overview), textColor)
            SectionContent(
                stringResource(R.string.privacy_overview_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 数据收集
            SectionTitle(stringResource(R.string.privacy_section_data_collection), textColor)
            SectionContent(
                stringResource(R.string.privacy_data_collection_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 本地数据存储
            SectionTitle(stringResource(R.string.privacy_section_local_storage), textColor)
            SectionContent(
                stringResource(R.string.privacy_local_storage_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 相册访问权限
            SectionTitle(stringResource(R.string.privacy_section_photo_access), textColor)
            SectionContent(
                stringResource(R.string.privacy_photo_access_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 网络访问
            SectionTitle(stringResource(R.string.privacy_section_network), textColor)
            SectionContent(
                stringResource(R.string.privacy_network_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 第三方服务
            SectionTitle(stringResource(R.string.privacy_section_third_party), textColor)
            SectionContent(
                stringResource(R.string.privacy_third_party_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 数据安全
            SectionTitle(stringResource(R.string.privacy_section_data_security), textColor)
            SectionContent(
                stringResource(R.string.privacy_data_security_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 儿童隐私
            SectionTitle(stringResource(R.string.privacy_section_children), textColor)
            SectionContent(
                stringResource(R.string.privacy_children_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 政策变更
            SectionTitle(stringResource(R.string.privacy_section_changes), textColor)
            SectionContent(
                stringResource(R.string.privacy_changes_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(20.dp))
            
            // 联系我们
            SectionTitle(stringResource(R.string.privacy_section_contact), textColor)
            SectionContent(
                stringResource(R.string.privacy_contact_body),
                secondaryTextColor
            )
            
            Spacer(modifier = Modifier.height(40.dp))
            
            // 底部声明
            Text(
                text = stringResource(R.string.privacy_footer),
                style = lqDocBodyStyle(),
                color = secondaryTextColor.copy(alpha = 0.8f),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
        }
    }
}

@Composable
private fun SectionTitle(title: String, textColor: Color) {
    Text(
        text = title,
        style = lqDocHeadingStyle(),
        color = textColor,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SectionContent(content: String, textColor: Color) {
    Text(
        text = content,
        style = lqDocBodyStyle(),
        color = textColor
    )
}
