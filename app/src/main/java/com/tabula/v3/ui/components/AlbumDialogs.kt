package com.tabula.v3.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
// task: filter-dialogs-largefiles-i18n
import androidx.compose.ui.res.stringResource
import com.tabula.v3.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tabula.v3.data.model.Album
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqIconTint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import com.tabula.v3.ui.theme.LqRadius

/**
 * 图集名称验证规则
 * 不允许的特殊字符（与系统相册命名规则一致）
 */
private val INVALID_ALBUM_NAME_CHARS = Regex("[\\\\/:*?\"<>|]")

/**
 * 验证图集名称
 * @return 错误文案资源 id，如果有效则返回 null
 */
@StringRes
private fun validateAlbumName(
    name: String,
    existingNames: List<String>,
    isEdit: Boolean,
    initialName: String
): Int? {
    val trimmedName = name.trim()
    
    // 检查空名称
    if (trimmedName.isBlank()) {
        return R.string.ad_name_empty
    }
    
    // 检查特殊字符
    if (INVALID_ALBUM_NAME_CHARS.containsMatchIn(trimmedName)) {
        return R.string.ad_name_invalid_chars
    }
    
    // 检查重复名称（编辑模式下允许保持原名称）
    val isDuplicate = existingNames.any { existing ->
        existing.equals(trimmedName, ignoreCase = true) &&
            !(isEdit && existing.equals(initialName, ignoreCase = true))
    }
    if (isDuplicate) {
        return R.string.ad_duplicate_name
    }
    
    return null
}

/**
 * 图集创建/编辑对话框
 *
 * 支持：
 * - 输入图集名称
 * - 实时预览标签样式（使用内置 Glassmorphism 效果）
 * - 名称验证（不允许重复、不允许特殊字符）
 *
 * 设计风格：iOS 风格的圆角卡片对话框
 */

@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
// r799：两个无默认值的回调提到前面 —— lint `ComposableParamOrder` 要求「无默认值的参数在前」。
// 原来它们排在 6 个带默认值参数之后，一直靠 baseline 压着；本轮加了两行注释把行号挪了，
// 就翻出来报错了。按规则真排序（三个调用点全用命名参数，编译不受影响），不重建 baseline 吸收。
fun AlbumEditDialog(
    onConfirm: (name: String, color: Long?, emoji: String?) -> Unit,
    onDismiss: () -> Unit,
    isEdit: Boolean = false,
    initialName: String = "",
    initialColor: Long? = null,
    initialTextColor: Long? = null,
    initialEmoji: String? = null,
    // r799：改吃 `ImmutableList`（性能审计 §五）——调用点 `remember(albums)` 转一次，
    // 否则每次重组都会新建一个 List，Compose 判它是 unstable，弹层白重组。
    existingAlbumNames: ImmutableList<String> = persistentListOf()
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val context = LocalContext.current

    // 状态
    var name by remember { mutableStateOf(initialName) }
    
    // 名称验证
    // r799：key 补上 existingAlbumNames —— 原来只认 name，弹层开着时别处改了图集名，
    // 「重名」判定还是旧快照。ImmutableList 由调用点 remember(albums) 转一次，身份稳定，不会每帧重算。
    val validationError = remember(name, existingAlbumNames) {
        validateAlbumName(name, existingAlbumNames, isEdit, initialName)
    }
    val isNameValid = validationError == null && name.isNotBlank()

    // 颜色
    val backgroundColor = LqColor.cardElevated(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryColor = LqColor.secondaryText()
    val inputBgColor = LqColor.inputFill(isDarkTheme)
    val accentColor = LqColor.AccentBlue // iOS 蓝
    val errorColor = LqIconTint.RedAlt // iOS 红

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
    // 液态玻璃模式下使用更不透明的背景确保可读性
    val effectiveBgColor = if (isLiquidGlassEnabled) {
        backgroundColor.copy(alpha = 0.98f)
    } else {
        backgroundColor
    }
    
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    // r800：720dp 上这张卡片原来是 pure `fillMaxWidth()` ⇒ 720 − 24×2 = **672dp**，
                    // 一个「图集名称」输入框横跨平板（用户口径：被拉满）。宽屏收到 360dp，
                    // 窄屏/常规屏 `dialogCardMaxWidth()` 返回 Infinity ⇒ 观感一字不变。
                    // 顺序要紧：先 widthIn 收最大约束，再 fillMaxWidth 填到上限（r784 反着写过一次，等于没生效）。
                    .widthIn(max = LqResponsive.dialogCardMaxWidth())
                    .fillMaxWidth()
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(LqRadius.Sheet)
                    )
                    .clip(RoundedCornerShape(LqRadius.Sheet))
                    .background(effectiveBgColor)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 标题栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.ad_cd_cancel),
                            tint = secondaryColor
                        )
                    }

                    Text(
                        text = if (isEdit) stringResource(R.string.ad_title_edit) else stringResource(R.string.ad_title_new),
                        color = textColor,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.SemiBold
                    )

                    IconButton(
                        onClick = {
                            if (isNameValid) {
                                HapticFeedback.mediumTap(context)
                                onConfirm(name.trim(), null, null)
                            }
                        },
                        modifier = Modifier.size(40.dp),
                        enabled = isNameValid
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.ad_cd_confirm),
                            tint = if (isNameValid) accentColor else secondaryColor.copy(alpha = 0.5f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 标签样式预览 - 使用 Glassmorphism 效果
                Text(
                    text = stringResource(R.string.ad_preview_label),
                    color = secondaryColor,
                    fontSize = LqFont.Caption,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
                
                // 模拟卡片底部的标签效果 - Glassmorphism 风格
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LqRadius.Card))
                        .background(
                            Brush.linearGradient(
                                colors = if (isDarkTheme) {
                                    // 抬升面 → 卡片面（深色 #2C2C2E → #1C1C1E）
                                    listOf(LqColor.cardElevated(true), LqColor.card(true))
                                } else {
                                    // 轨道档 → 卡片内次级填充（浅色 #E5E5EA → #F2F2F7）
                                    listOf(LqColor.fillStrong(false), LqColor.fillOnCard(false))
                                }
                            )
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // 玻璃效果标签预览（自动适配液态玻璃/毛玻璃）
                    AdaptiveGlass(
                        shape = RoundedCornerShape(LqRadius.InnerBox),
                        blurRadius = 24.dp,
                        tint = if (isDarkTheme) {
                            Color.Black.copy(alpha = 0.55f)
                        } else {
                            Color.White.copy(alpha = 0.65f)
                        },
                        borderBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                if (isDarkTheme) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.6f),
                                if (isDarkTheme) Color.White.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.3f)
                            )
                        ),
                        borderWidth = 0.5.dp,
                        highlightBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDarkTheme) 0.08f else 0.2f),
                                Color.White.copy(alpha = 0.02f)
                            )
                        ),
                        noiseAlpha = 0f,
                        backdropConfig = BackdropLiquidGlassConfig.Default.copy(cornerRadius = LqRadius.InnerBox),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (name.isBlank()) stringResource(R.string.ad_name_placeholder) else name,
                            color = LqColor.primaryText(isDarkTheme),
                            fontSize = LqFont.Caption,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // 名称输入
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LqRadius.InnerBox))
                        .background(inputBgColor)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .focusRequester(focusRequester),
                    textStyle = TextStyle(
                        color = textColor,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(accentColor),
                    singleLine = true,
                    decorationBox = { innerTextField ->
                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            if (name.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.ad_name_input_hint),
                                    color = secondaryColor,
                                    fontSize = LqFont.Callout,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // 错误提示 或 普通提示
                if (validationError != null && name.isNotBlank()) {
                    Text(
                        text = stringResource(validationError),
                        color = errorColor,
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.ad_hint_glass_style),
                        color = secondaryColor.copy(alpha = 0.7f),
                        fontSize = LqFont.Caption,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
