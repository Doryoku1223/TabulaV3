package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.theme.LqViewerTone

/**
 * r277（方案 B，用户拍板）：实况照片的 Apple 式标识，全 App 唯一出处。
 *
 * 旧设计是宫格瓦片右上角一枚黑底小方签写「Live」文字 —— 与 iOS 相册的标注方式不一致。
 * 新设计两件套：
 * - [LivePhotoMiniBadge]：宫格瓦片右下角一枚白描边同心圆小徽标（无文字，半透明黑底更淡），
 *   远看不抢戏；HDR 文字方签保持原样不动。
 *   r396：左上角留给 24dp 选择勾选圈，三处调用点（牌堆 / 相册宫格 / 回收站）统一回右下角，
 *   选择模式不再隐藏（r388 曾挪到左上角并与圆勾重叠，已撤回）。
 * - [LivePhotoPill]：查看器左上角 Apple 同款「⊙ LIVE」半透明胶囊 —— 激活（播放中）黄色、
 *   待机白色半透明；点按播放一次实况（与长按同一链路）。
 *
 * 徽标与胶囊的圆环用两层 CircleShape 叠加（外环 border + 内芯），不引图标资源。
 */

/** iOS 系统黄（激活态）；待机用白 55%。 */
private val LiveActiveColor = LqIconTint.LiveYellow

/**
 * 宫格瓦片右下角的实况小徽标：14dp 同心圆，白描边 + 白内芯，底衬一层很淡的半透明黑
 * （浅色照片上白描边也能读）。纯展示，不可点。
 */
@Composable
fun LivePhotoMiniBadge(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .size(14.dp)
            .background(Color.Black.copy(alpha = 0.28f), CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.92f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(5.dp)
                .background(Color.White.copy(alpha = 0.92f), CircleShape)
        )
    }
}

/**
 * 查看器左上角的「⊙ LIVE」胶囊。激活（实况播放中）转 iOS 黄，待机白 55%。
 *
 * @param onClick 点按播放一次实况；与长按播放同一条链路（组件只上报，动作归调用方）。
 */
@Composable
fun LivePhotoPill(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** r354（B13）：点按后解码器还没 ready 时先显示「准备中」，别先变黄假装已播。 */
    preparing: Boolean = false
) {
    val tint = if (playing && !preparing) LiveActiveColor else Color.White.copy(alpha = 0.55f)
    Row(
        modifier = modifier
            .background(LqViewerTone.Sheet.copy(alpha = 0.62f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(11.dp)
                .border(1.6.dp, tint, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(4.dp)
                    .background(tint, CircleShape)
            )
        }
        Spacer(Modifier.width(5.dp))
        androidx.compose.material3.Text(
            // task: ui-tail-i18n
            text = if (preparing) stringResource(R.string.lpb_preparing) else "LIVE",
            color = tint,
            fontSize = LqFont.Micro,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}
