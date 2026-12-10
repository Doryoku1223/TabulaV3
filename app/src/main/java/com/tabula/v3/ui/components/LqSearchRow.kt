package com.tabula.v3.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tabula.v3.ui.theme.LqFont

/**
 * r958：**相册清单页的「搜索输入行」**（放大镜 + 单行输入框）。
 *
 * ## 改造前是什么样
 *
 * 同一行在两处各写了一遍，字都被逐字抄过：
 *
 * | 位置 | 形态 |
 * |---|---|
 * | `AlbumTopBarArea.AlbumSearchRow`（r621 抽出降寄存器） | 放大镜 18dp + 8dp 间距 + `OutlinedTextField` |
 * | `CollectionScreen` 搜索行（r525 内联在布局里） | 同上，连 `textStyle` / `placeholder` 字号都一致 |
 *
 * 两处唯一的差别是**占位文案的资源 id** 与左右内边距的写法（`20.dp` 与
 * `PageInsets.CONTENT_HORIZONTAL`，同值）。改一次样式要改两处，且漏改不会有任何提示。
 *
 * ## 为什么只合这两处
 *
 * 全 App 一共有 4 种「输入」语义，只有这两处是同一个角色（清单页顶部的筛选输入行）：
 *
 * - `PhotoSearchScreen` 顶栏搜索：38dp 高胶囊 + `ImeAction.Search` + 右侧清除键，是**独立页面的主导航控件**；
 * - `SettingsScreen.SettingsSearchField`：灰底（`fillStrong`）+ 1dp 描边，r596 专门为解决
 *   「浅色下搜索框看不见」做的填充式外观，和这里"浮在页面底上的一条线"不是一回事；
 * - 相册命名弹窗（`AlbumDialogs`）的居中输入：字号居中、垫在玻璃标签预览下方，是那一处的设计决定。
 *
 * 按台账口诀问「这个控件在别处是不是同一个角色」——只有清单页这两处是。硬合会把
 * 三种不同外观塞进一个函数，就得给它开一堆"这次不用"的参数（`LqLoading` 那条同理）。
 *
 * ## 参数为什么不带颜色默认值
 *
 * 行内的放大镜与输入框文字都必须跟随所在页面的 `textColor` / `secondaryTextColor`
 * （浅色纯黑、深色纯白；有的页面还会按选中态微调），写死默认色会在某页面上看不清。
 */
@Composable
fun LqSearchRow(
    value: String,
    onValueChange: (String) -> Unit,
    /** 占位文案资源 id —— 两个调用点的唯一实质差异。 */
    placeholderRes: Int,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
    /** 左右内边距：默认取页面内容带（20dp），两处调用点本来就同值。 */
    horizontalPadding: Dp = PageInsets.CONTENT_HORIZONTAL
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = secondaryTextColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    stringResource(placeholderRes),
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption
                )
            },
            singleLine = true,
            textStyle = TextStyle(color = textColor, fontSize = LqFont.Body),
            modifier = Modifier.weight(1f)
        )
    }
}
