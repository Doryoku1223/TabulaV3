package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.components.LqButton
import com.tabula.v3.ui.components.LqButtonTone
import com.tabula.v3.ui.theme.TabulaColors

/**
 * 全 App 唯一的确认框（r400）。
 *
 * 之前同一件事有**两套视觉体系**：回收站「清空 / 彻底删除」用 `TabulaDialog`（居中标题 + 两个等宽
 * 胶囊按钮），相册「删除图片」用 Material `AlertDialog`（左对齐 + 右上角文字按钮）。r399 真机
 * 浅深目视把这两种摆在一起，按钮位置、尺寸、字重全不一样 ⇒ 违反「全 App 各处必须统一」。
 *
 * 现在统一到这里：居中标题 + 正文 + 底部两个等宽胶囊按钮（取消在左、确认在右）。
 * 底色走 `lqSheetColor`（玻璃主题下）与 `LqColor.card`（非玻璃），**不接** `PhysicalLiquidGlass`
 * 的七层高光 —— 弹层背后是 70% 黑遮罩，能采到的背景本就极暗，加高光/折射只会让 320dp 的小卡片
 * 显脏并吃掉文字对比度（r400 拍板结论）。
 *
 * ⚠️ 新增确认框一律调本组件，不要再 new `AlertDialog` / 自己写 `Dialog`，
 * `LqConfirmDialogOnlyTest` 会扫描源码把这条钉死。
 *
 * @param isDestructive 危险动作（删除 / 清空）用红色确认按钮；普通动作用金色。
 * @param cancelText 传空串则只显示一个满宽确认按钮。
 * @param icon r758：标题左侧图标（警示型确认框用）。
 * @param content r758：正文之后的任意内容（警示块 / 可勾选列表）—— 以前这种「带内容」的
 *   确认框只能自己 new `AlertDialog`，于是又多出两套视觉；扩一个槽比留两份实现便宜。
 * @param confirmEnabled r758：「先勾选才能按」的确认（NAS 逐项放行）。
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun LqConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    // 以下全是带默认值的槽位，必须排在「无默认值参数」之后（ComposeParameterOrder，r758 踩坑）。
    // 调用点一律用具名实参，所以 r758 把两个回调从「isDestructive 之后」提到前面不影响任何一处。
    isDestructive: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconTint: Color = TabulaColors.DangerRed,
    confirmEnabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismiss) {
        val isDarkTheme = LocalIsDarkTheme.current
        val isLiquidGlassEnabled = LocalLiquidGlassEnabled.current
        // r390：玻璃下不再把 alpha 顶回 0.98（那等于一块不透明白板），走统一弹层色。
        val effectiveBgColor = if (isLiquidGlassEnabled) {
            lqSheetColor(isDarkTheme)
        } else {
            LqColor.card(isDarkTheme)
        }
        val textColor = LqColor.primaryText(isDarkTheme)

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = effectiveBgColor,
            tonalElevation = 6.dp,
            modifier = Modifier
                .width(LqResponsive.dialogWidth())
                .shadow(elevation = 12.dp, shape = RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // r758：带图标时标题与图标同一行居中（原 MainActivity 那个警示框的标题形态）。
                if (icon != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = LqFont.Title
                            ),
                            color = textColor
                        )
                    }
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = LqFont.Title
                        ),
                        textAlign = TextAlign.Center,
                        color = textColor
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (text.isNotEmpty()) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = LqFont.Body,
                            lineHeight = 22.sp
                        ),
                        textAlign = TextAlign.Center,
                        color = textColor.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // r758：内容槽（警示块 / 可勾选列表）。靠左排列，交给调用方自己控制。
                if (content != null) {
                    Column(modifier = Modifier.fillMaxWidth()) { content() }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (cancelText.isNotEmpty()) {
                        Arrangement.SpaceBetween
                    } else {
                        Arrangement.Center
                    }
                ) {
                    if (cancelText.isNotEmpty()) {
                        // r691（用户拍板 r681「主按钮统一蓝」的弹窗域收编）：裸 Button → LqButton——
                        // 取消 = Secondary（浅灰底描边中性字），确认 = Primary 蓝底白字
                        // （破坏性 = DangerRed 红底白字，语义保留）；高度随构件 44dp。
                        LqButton(
                            text = cancelText,
                            onClick = onDismiss,
                            tone = LqButtonTone.Secondary,
                            // r763（用户报障「去手机恢复」被挤成两行）：两个等宽胶囊各占
                            // (320-48-12)/2 = 130dp，20dp 内边距下 6 个汉字放不下。并排时
                            // 统一单行 + 收窄内边距（LqButton 早就支持这两个参数）。
                            singleLine = true,
                            horizontalPadding = 12.dp,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    LqButton(
                        text = confirmText,
                        onClick = onConfirm,
                        enabled = confirmEnabled,
                        tone = LqButtonTone.Primary,
                        accentColor = if (isDestructive) TabulaColors.DangerRed else LqColor.AccentBlue,
                        // r763：并排时一律单行（确认文案也可以很长，如「去手机端恢复」）。
                        singleLine = true,
                        horizontalPadding = if (cancelText.isNotEmpty()) 12.dp else 20.dp,
                        modifier = Modifier
                            .then(
                                if (cancelText.isNotEmpty()) Modifier.weight(1f)
                                else Modifier.fillMaxWidth()
                            )
                    )
                }
            }
        }
    }
}
