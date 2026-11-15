package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun LqConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    cancelText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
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
                .width(320.dp)
                .shadow(elevation = 12.dp, shape = RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = LqFont.Title
                    ),
                    textAlign = TextAlign.Center,
                    color = textColor
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = LqFont.Body,
                        lineHeight = 22.sp
                    ),
                    textAlign = TextAlign.Center,
                    color = textColor.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (cancelText.isNotEmpty()) {
                        Arrangement.SpaceBetween
                    } else {
                        Arrangement.Center
                    }
                ) {
                    if (cancelText.isNotEmpty()) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LqColor.fillOnCard(isDarkTheme),
                                contentColor = LqColor.primaryText(isDarkTheme)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                        ) {
                            Text(text = cancelText, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDestructive) TabulaColors.DangerRed else TabulaColors.EyeGold,
                            contentColor = if (isDestructive) Color.White else TabulaColors.CatBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .then(
                                if (cancelText.isNotEmpty()) Modifier.weight(1f)
                                else Modifier.fillMaxWidth()
                            )
                            .height(48.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                    ) {
                        Text(text = confirmText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
