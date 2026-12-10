package com.tabula.v3.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.VisualTransformation
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqColor

/**
 * r958：**带浮动标签的单行表单输入框**（`label` + `singleLine` + 全宽 + 统一配色）。
 *
 * ## 改造前是什么样
 *
 * `NasSyncScreen.ConnectionFields` 里 6 个字段（地址 / 用户名 / 口令 / 共享名 / 照片目录 / 隔离区区目录）
 * 各写一遍 `OutlinedTextField`，每处都要手写 `label` / `singleLine` / `colors` / `fillMaxWidth` 四件套；
 * 口令那一处再多 `visualTransformation` 与 `trailingIcon`（r614 的显隐开关）。
 * 漏写任何一件都会和同排其他字段长得不一样，而且**没人会发现**（没有对照）。
 *
 * ## 为什么只收"标签式表单字段"这一类
 *
 * 全 App 的输入框分四种语义，只有 NAS 这 6 个是"表单里的字段"（上方浮动标签、单行、占满宽度）：
 *
 * - 清单页搜索行 → `LqSearchRow`（r958）；
 * - 搜索页顶栏胶囊、设置页灰底搜索框、相册命名弹窗的居中输入 → **各自的设计决定**，见 `LqSearchRow` 的说明。
 *
 * 所以这里不提供"万能输入框"：只有 `label` 语义的字段进来，占位符式 / 居中式 / 胶囊式都不进。
 *
 * ## 配色默认值
 *
 * [LqFormFieldDefaults.colors] 用 token 取色（不用视觉字面量），新页面直接不传 `colors` 即可。
 * NAS 连接设置页**显式传自己的 `fieldColors`**：那套是 r614 为「浅色液态玻璃卡片上输入框看不清」
 * 单独定的（深色用透明白描边、浅色用实灰），值与本默认值不同，不能在这里被悄悄换掉。
 */
@Composable
fun LqFormField(
    /** 浮动标签文案资源 id。 */
    labelRes: Int,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    colors: TextFieldColors = LqFormFieldDefaults.colors(),
    /** 口令显隐键一类的尾部图标；不需要就留空。 */
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        colors = colors,
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        modifier = modifier
    )
}

/** [LqFormField] 的默认配色（纯 token，无视觉字面量）。 */
object LqFormFieldDefaults {

    @Composable
    fun colors(): TextFieldColors {
        val dark = LocalIsDarkTheme.current
        return OutlinedTextFieldDefaults.colors(
            focusedTextColor = LqColor.primaryText(dark),
            unfocusedTextColor = LqColor.primaryText(dark),
            focusedBorderColor = LqColor.AccentBlue,
            unfocusedBorderColor = LqColor.fieldBorder(dark),
            focusedLabelColor = LqColor.AccentBlue,
            unfocusedLabelColor = LqColor.secondaryText(),
            cursorColor = LqColor.AccentBlue
        )
    }
}
