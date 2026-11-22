package com.tabula.v3.ui.components

import com.tabula.v3.ui.theme.LqColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.delay

/**
 * 撤销操作 Snackbar
 *
 * 显示在屏幕底部，支持自动消失和手动撤销。
 * 设计风格：现代毛玻璃 + 圆角 + 阴影
 *
 * @param visible 是否显示
 * @param message 提示消息
 * @param undoText 撤销按钮文字
 * @param duration 自动消失时间（毫秒）
 * @param onUndo 撤销回调
 * @param onDismiss 消失回调
 * @param undoToken 每次「新一次可撤销操作」递增的令牌：连续两次操作都保持 visible=true 时，
 *   旧的 3 秒计时不会自动重启，第二条撤销窗口会短到接近 0。把它放进 LaunchedEffect 的 key
 *   即可每次重新计时。**不改 duration，也不改「超时即确认」的既有语义。**
 */
@Composable
fun UndoSnackbar(
    visible: Boolean,
    message: String,
    undoText: String = "撤销",
    duration: Long = 3000L,
    undoToken: Int = 0,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalIsDarkTheme.current

    // 自动消失计时（key 含 undoToken：连续操作各自重新计时）
    // r548：3 秒后才调 onDismiss，期间调用方可能已经换了一份 lambda（捕获的选中项变了）。
    // 取最新一份，避免「超时把新操作当成旧操作关掉」。
    val latestDismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)
    LaunchedEffect(visible, undoToken) {
        if (visible) {
            delay(duration)
            latestDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(stiffness = Spring.StiffnessMedium)
        ) + fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            // Snackbar 内容
            Row(
                modifier = Modifier
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = Color.Black.copy(alpha = 0.15f),
                        spotColor = Color.Black.copy(alpha = 0.15f)
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        LqColor.inverseSurface(isDarkTheme)
                    )
                    // r738：纯回执模式（undoText=""）没有 48dp 撤销按钮撑高度——
                    // heightIn 补齐，各区域胶囊高度与手机牌堆撤销胶囊一致。
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 消息文字
                Text(
                    text = message,
                    color = Color.White,
                    fontSize = LqFont.Body,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (undoText.isNotEmpty()) {
                Spacer(modifier = Modifier.width(16.dp))

                // 撤销按钮：≥48dp 触控目标 + Button 语义 + 默认涟漪。
                // 修前是一枚约 28dp 高、indication=null 的纯文字，误删后想点撤销经常点空。
                // r733：undoText 为空 = 纯回执模式（无可撤销动作，如「可在隔离区放回」提示），
                // 整个按钮不渲染——各区域的回执胶囊高度/样式由此统一。
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current
                        ) {
                            onUndo()
                        }
                        .semantics { role = Role.Button },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = undoText,
                        color = Color(0xFF64D2FF), // iOS 风格的亮蓝色
                        fontSize = LqFont.Body,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp)
                    )
                }
                }
            }
        }
    }
}

/**
 * Snackbar 状态管理
 */
data class SnackbarState(
    val visible: Boolean = false,
    val message: String = "",
    val albumName: String = ""
)

/**
 * 便捷的 remember 函数
 */
@Composable
fun rememberSnackbarState(): SnackbarStateHolder {
    var state by remember { mutableStateOf(SnackbarState()) }
    
    return remember {
        SnackbarStateHolder(
            getState = { state },
            setState = { state = it }
        )
    }
}

class SnackbarStateHolder(
    private val getState: () -> SnackbarState,
    private val setState: (SnackbarState) -> Unit
) {
    val state: SnackbarState get() = getState()
    
    fun show(message: String, albumName: String = "") {
        setState(SnackbarState(visible = true, message = message, albumName = albumName))
    }
    
    fun dismiss() {
        setState(getState().copy(visible = false))
    }
}
