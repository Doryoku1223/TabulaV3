@file:Suppress("MatchingDeclarationName") // r532：相关组件/常量同文件是有意结构

package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.ui.theme.LqFont
import kotlinx.collections.immutable.ImmutableList

/**
 * r277（方案 B）徽标检测结果：文字方签（HDR）与实况位分开传——
 * 实况不再以「Live」文字方签出现，改由 [LivePhotoMiniBadge] 承担：牌堆 / 相册宫格 / 回收站三处统一贴**右下角**（r396），左上角留给选择勾选圈。
 */
data class MediaBadgeInfo(
    // r797（性能审计 §五）：数据类里的 List 参数同样被判不稳定 ⇒ 用它当参数传下去时上层跳不过。
    // 用 ImmutableList（仍是 List 子类型），构造处 persistentListOf()，调用点零改动。
    val textBadges: kotlinx.collections.immutable.ImmutableList<String>,
    val isLive: Boolean
)

/**
 * r751：牌堆卡片与回收站瓦片**逐字相同**的角标计算，收口到一处。
 *
 * 口径（r277 方案 B）：Live 不进文字方签，只留 HDR 文字；实况改由 [LivePhotoMiniBadge]
 * 在右下角画同心圆。两处以前各自维护一份，任何一边改了口径另一边不会跟。
 */
@Composable
fun rememberImageBadges(
    image: com.tabula.v3.data.model.ImageFile?,
    showHdr: Boolean,
    showMotion: Boolean
): MediaBadgeInfo {
    if (image == null) return MediaBadgeInfo(kotlinx.collections.immutable.persistentListOf(), false)
    val features = com.tabula.v3.ui.util.rememberImageFeatures(
        image = image,
        enableHdr = showHdr,
        enableMotion = showMotion
    )
    val badges = mutableListOf<String>()
    if (showHdr && features?.isHdr == true) {
        badges.add("HDR")
    }
    return MediaBadgeInfo(
        textBadges = badges.toImmutableList(),
        isLive = showMotion && features?.isMotionPhoto == true
    )
}

@Composable
fun MediaBadgeRow(
    // r794（性能审计 §五 试点）：集合参数用 ImmutableList，Compose 才能判这个 composable 稳定，
    // 父层重组时它才能被跳过。调用点用 `.toImmutableList()` 转换即可 —— **不必**把类型一路往上传，
    // 那样会连带改 ImageCard/RecycleBin 的参数与它们的全部调用方（本轮实测过的代价）。
    badges: ImmutableList<String>,
    modifier: Modifier = Modifier
) {
    if (badges.isEmpty()) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        badges.forEach { badge ->
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = LqFont.Micro
                ),
                color = Color.White,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
    }
}
