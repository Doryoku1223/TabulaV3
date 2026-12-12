// task: split-albumview-3
package com.tabula.v3.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.ui.components.BatchActionBar
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.EmptyStateView
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqIconTint

// r904：AlbumContentViewBody 第三轮拆分的三块外围件——全部是「读值 + 回调」形状，
// 零业务写回（批量栏写的三个布尔只是「打开哪个弹层」，不碰数据）。
// 摆位用的 `Modifier.align(...)` 由调用点传入（BoxScope 扩展在组件内调不到）。

/** 筛选后 0 结果：给出清除筛选的出口，别让人对着空网格以为照片丢了。 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun AlbumFilteredEmptyState(
    onClearFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        EmptyStateView(
            icon = Icons.Outlined.FilterAlt,
            title = stringResource(R.string.gallery_empty_filtered_title),
            actionText = stringResource(R.string.gallery_empty_filtered_action),
            onAction = onClearFilter
        )
    }
}

/**
 * r590：PLACE 档的地点解析进度 / 缺权限说明（解析完自动消失）。
 * 外层 `if (PLACE && placeEnabled)` 仍留在调用方，这里只负责算文案与出胶囊。
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun AlbumPlaceIndexNote(
    progress: Pair<Int, Int>?,
    textColor: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val note = when {
        !com.tabula.v3.data.repository.CardPlaceResolver.hasLocationPermission(context) ->
            stringResource(R.string.gallery_place_permission_missing)
        progress != null ->
            stringResource(R.string.gallery_place_parsing, progress.first, progress.second)
        else -> null
    } ?: return
    Text(
        text = note,
        fontSize = LqFont.Caption,
        color = textColor,
        modifier = modifier
            .padding(top = 8.dp)
            .background(LqColor.background(isDarkTheme), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/**
 * r231/r278：多选底部操作栏（复制 / 移动 / 分享 / 删除）。
 * `visible` 由调用方算好（`isSelectionMode && 已选非空`）；可视性交给 [AnimatedVisibility]，
 * 所以本组件必须**无条件调用**——包一层 `if` 会把退场动画切掉。
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun AlbumBatchActionBar(
    visible: Boolean,
    canCopyToAlbum: Boolean,
    canMoveToAlbum: Boolean,
    canDeleteImages: Boolean,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(200)
        ),
        modifier = modifier
    ) {
        BatchActionBar {
            if (canCopyToAlbum) {
                BatchActionItem(
                    icon = Icons.Outlined.ContentCopy,
                    label = stringResource(R.string.gallery_action_copy_to_album),
                    tint = LqIconTint.Green,
                    onClick = onCopy
                )
            }
            if (canMoveToAlbum) {
                BatchActionItem(
                    icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                    label = stringResource(R.string.gallery_action_move_to_album),
                    tint = LqColor.AccentBlue,
                    onClick = onMove
                )
            }
            // r231：多选批量分享。删除放最后，与本页既有动作顺序一致。
            BatchActionItem(
                icon = Icons.Outlined.Share,
                label = stringResource(R.string.gallery_action_share),
                tint = LqColor.AccentBlue,
                onClick = onShare
            )
            if (canDeleteImages) {
                BatchActionItem(
                    icon = Icons.Outlined.Delete,
                    label = stringResource(R.string.gallery_action_delete),
                    tint = LqIconTint.RedAlt,
                    onClick = onDelete
                )
            }
        }
    }
}
