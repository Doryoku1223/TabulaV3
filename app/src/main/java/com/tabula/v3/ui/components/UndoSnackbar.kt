package com.tabula.v3.ui.components

import com.tabula.v3.R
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.theme.LqRadius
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
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    undoText: String = stringResource(R.string.common_undo),
    duration: Long = 3000L,
    undoToken: Int = 0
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
                        shape = LqRadius.shape(LqRadius.Card),
                        ambientColor = Color.Black.copy(alpha = 0.15f),
                        spotColor = Color.Black.copy(alpha = 0.15f)
                    )
                    .clip(LqRadius.shape(LqRadius.Card))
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
                        .clip(LqRadius.shape(LqRadius.Inset))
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
                        color = LqIconTint.Sky, // iOS 风格的亮蓝色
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
 * 撤销 / 回执胶囊的**唯一底部锚点**（r742）。
 *
 * 背景（用户报障）：同一个胶囊在六处各写各的落点 ——
 * 手机牌堆 `74dp`、NAS 牌堆 `74dp`、手机图集查看器贴底（`0dp`，正好压在查看器
 * 「详情 / 收藏 / 分享」那一行上）、四清单覆盖槽**压根没写对齐**（挂在根 Box 默认 TopStart，
 * 胶囊跑到屏幕顶部）。
 *
 * 现在位移量只在这里定义一次，所有挂载点走 [UndoSnackbarBottom]。
 *
 * 74dp 的来历（r511 真机定稿）：条体完整盖住牌堆「X 张待整理」计数、阴影不压底部胶囊顶。
 * 对查看器底部动作行（`navigationBarsPadding` + 16dp + 约 36dp 胶囊）与四清单筛选 Dock
 * （`navigationBarsPadding` + 24dp + 约 36dp）同样留得出间隙 —— 各挂载点的容器都不吃导航栏
 * inset，所以「距容器底」等价于「距屏幕底」。
 *
 * ⚠️ 74dp 里其实藏着两根尺子（task: bottom-bar）：它量的是**离屏幕物理底**，而 74 这个数
 * 是「24dp 牌堆切换器底留白 + 44dp 切换器 + 6dp 间隙」拼出来的。它的容错全靠「状态栏 px 不随密度变」：
 * a11y 可见区下沿 = 屏高 −（状态栏 + 导航栏），实测 S10e 状态栏 116px、导航栏 51px（手势）/162px（三键）：
 * · 320dp/手势：被裁 167px ≈ 49dp，胶囊底 90dp ⇒ 富余 40dp（r511 定稿就是这一档）；
 * · 320dp/三键：被裁 278px ≈ 82dp，胶囊底 90dp ⇒ **只剩 8dp**，字号/inset 一变就压线；
 * · 720dp/手势：同一 116px 折成 77dp，被裁 139px ≈ 93dp ⇒ 整条落到可见区外；
 * · 720dp/三键：被裁 188px ≈ 125dp ⇒ 差得更多。
 * 也就是说「74 够用」是三档里一档的巧合，不是设计。改成 nav 感知后三档都成立：
 * 落点 = 真实导航栏 inset + [PaddingAboveNavigationBar]（见 [UndoSnackbarBottom]），
 * 不再写死一个「离屏幕底」的总数。
 *
 * ⚠️ 改这个数会同时影响六处（手机牌堆 / NAS 牌堆 / 手机图集查看器 / 四清单 ×3）。
 * **不要在调用点再写一份位移**，[UndoSnackbarFeedbackTest] 会拦。
 */
object UndoSnackbarAnchor {
    /** 撤销胶囊与下方浮层（牌堆切换器 / 批量条）之间的视觉间隙。 */
    private const val LOWER_LAYER_CLEARANCE_DP = 6

    /** [UndoSnackbar] 内部 Box 的上下呼吸（`vertical = 16.dp`）：落点算的是**可见胶囊底边**，要扣掉。 */
    private const val INNER_VERTICAL_BREATHING_DP = 16

    /**
     * 撤销胶囊**可见底边**距导航栏顶的距离（= 牌堆切换器底留白 24 + 切换器高 44 + 间隙 6 = **74dp**）。
     *
     * 这就是 r511 那个 74 的真实语义 —— 它一直是「离切换器顶 6dp」，只是写成了「离屏幕底 74」。
     * 三个加数全部取 [LqResponsive] 的公开常量，不再有裸数字。
     */
    val CapsuleBottomAboveNavigationBar: Dp = (
        LqResponsive.DECK_TOGGLE_BOTTOM_PADDING_DP +
            LqResponsive.DECK_TOGGLE_HEIGHT_DP +
            LOWER_LAYER_CLEARANCE_DP
        ).dp

    /**
     * 真正套到 `Modifier.padding(bottom = …)` 上的值 = [CapsuleBottomAboveNavigationBar] − 16dp。
     *
     * 为什么不是一个 74：`UndoSnackbar` 自己还套了 16dp 上下呼吸，直接写 74 会让胶囊比所有历史
     * 版本再高 16dp（肉眼可见地「飘起来」）。所以 74 只用来描述**可见结果**，落点用 58。
     */
    val PaddingAboveNavigationBar: Dp =
        CapsuleBottomAboveNavigationBar - INNER_VERTICAL_BREATHING_DP.dp
}

/**
 * 按统一锚点把撤销 / 回执胶囊浮在底部（r742）。
 *
 * 六处挂载点一律调这个，不要直接调 [UndoSnackbar] 再自己写 `align` / `padding`：
 * 历史上就是因为各写各的，才出现「一处贴底压住详情胶囊、一处跑到顶部」。
 *
 * 必须在 `BoxScope` 里调用（内部用 `align(Alignment.BottomCenter)`）。
 */
// r742：这个包装器的**唯一职责就是固定落点**，所以刻意不给 modifier 参数 ——
// 一旦允许调用方覆盖，就又会回到「六处各写各的位移」。要改落点请改 UndoSnackbarAnchor。
// ⚠️ 同一条规则两个工具两个 ID：detekt = ModifierMissing，lint = ComposeModifierMissing（r549 教训）。
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
fun BoxScope.UndoSnackbarBottom(
    visible: Boolean,
    message: String,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    undoText: String = stringResource(R.string.common_undo),
    duration: Long = 3000L,
    undoToken: Int = 0
) {
    // task: bottom-bar —— 落点 = 真实导航栏 inset + 58dp（= 可见胶囊底边离导航栏顶 74dp 减去
    // 组件自身的 16dp 呼吸），而不是写死「离屏幕底 74dp」。旧写法在**三键导航**（nav≈48dp）
    // 上是 74dp 落在 48dp 的系统栏带里：胶囊被压住 ⇒ 误删后点不到「撤销」。
    // 宽屏档再叠一份底部 Dock 的公共内边距（= 状态栏 + 8dp），与 BatchActionBar 同步上移，
    // 两条底栏的相对关系保持不变。
    val wideDockExtra = if (LqResponsive.widthClass() == LqWidthClass.EXPANDED) {
        LqResponsive.bottomDockBottomPadding()
    } else {
        0.dp
    }
    UndoSnackbar(
        visible = visible,
        message = message,
        undoText = undoText,
        duration = duration,
        undoToken = undoToken,
        onUndo = onUndo,
        onDismiss = onDismiss,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = wideDockExtra + UndoSnackbarAnchor.PaddingAboveNavigationBar)
    )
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
