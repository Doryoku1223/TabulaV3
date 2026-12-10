package com.tabula.v3.ui.screens

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tabula.v3.R
import com.tabula.v3.ui.components.AlbumDropTarget
import com.tabula.v3.ui.components.FixedTagBar
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.ui.components.TagPosition
import com.tabula.v3.ui.theme.LqFont

/**
 * 牌堆卡片下方按标签选择模式展开的三种底部区域（SWIPE_AUTO / FIXED_TAP / LIST_POPUP），
 * 从 DeckContent 抽出（夜间主题 3，r133）——那里寄存器 253 贴 ART 255 上限（r120 闪退同因），
 * 这 200 行 UI 块是它最大的一块。行为一字未改。
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
internal fun DeckTagModeArea(
    tagSelectionMode: TagSelectionMode,
    isClassifyMode: Boolean,
    isAlbumCleanupMode: Boolean,
    remaining: Int,
    videosLoading: Boolean,
    textColor: Color,
    albums: List<Album>,
    selectedAlbumIndex: Int,
    currentImage: ImageFile?,
    // r529：detekt/lint 报 Compose 参数应为不可变类型——但函数体确实**原地回写**
    // （onTagPositionChanged 里 tagPositions[index] = …，调用方的 mutableStateMapOf
    // 依赖该 key 触发重组），改回调签名让调用方写属结构重构，本轮保留+抑制。
    @Suppress("ComposeMutableParameters")
    tagPositions: MutableMap<Int, TagPosition>,
    tagsPerRow: Int,
    onPickFixedTagAlbum: (Album, Int) -> Unit,
    onSwipeClassifyToAlbum: (ImageFile, Album) -> Unit,
    onAddAlbumClick: (ImageFile?) -> Unit,
    /** r493（P2-3 用户拍板 A）：真 backdrop 玻璃采样层（牌堆卡片录制层），转发给 FixedTagBar。 */
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
) {
    // U6：当前照片已属图集集合——系统相册目录名 ↔ 图集路径末段的既有判断（MainActivity 恢复流程同款）。
    // 标签上打勾，防止把已经在某图集目录里的照片再归类一次。
    val alreadyInAlbumIds = remember(currentImage?.bucketDisplayName, albums) {
        val bucket = currentImage?.bucketDisplayName
        if (bucket.isNullOrEmpty()) {
            emptySet()
        } else {
            albums.filter { it.systemAlbumPath?.trimEnd('/')?.substringAfterLast('/') == bucket }
                .map { it.id }
                .toSet()
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        // ========== 模式一：下滑自动选择 ==========
        if (tagSelectionMode == TagSelectionMode.SWIPE_AUTO) {
            // 正常模式：显示剩余提示
            androidx.compose.animation.AnimatedVisibility(
                visible = !isClassifyMode,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 卡片下方统一显示当前批次剩余张数
                    // 图集清理模式的组数信息已在左上角TopBar显示
                    // r951（Native）：这里原本是一行 13sp、字距 2、50% 透明的灰字 —— 三样都不合风格。
                    // 上游要求「每屏最响的是一个 figure」：数字 36sp/500 ink + 单位 17sp ink-2 压基线。
                    // 图集清理模式仍是"组"语义，保留 plurals 文案。
                    if (isAlbumCleanupMode) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.deck_tag_remaining_group, remaining, remaining
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = textColor.copy(alpha = 0.7f),
                            fontSize = LqFont.Caption
                        )
                    } else {
                        com.tabula.v3.ui.theme.NativeDesign.NativeFigure(
                            value = remaining.toString(),
                            unit = stringResource(R.string.deck_remaining_unit),
                            dark = com.tabula.v3.ui.theme.LocalIsDarkTheme.current,
                            figureSize = com.tabula.v3.ui.theme.NativeDesign.Type.TileFigure,
                            unitSize = com.tabula.v3.ui.theme.NativeDesign.Type.TileUnit
                        )
                    }
                    // 视频在照片之后后台装载：给一句轻提示，让"怎么视频还没出现"有答案。
                    if (videosLoading) {
                        Text(
                            text = stringResource(R.string.deck_tag_videos_loading),
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor.copy(alpha = 0.4f),
                            fontSize = LqFont.Micro
                        )
                    }
                    // 底部留白，为切换按钮预留空间
                    Spacer(modifier = Modifier.height(96.dp))
                }
            }

            // 归类模式：显示标签选择器
            // 使用 AnimatedVisibility 控制整个显示/隐藏，确保退出动画能正常执行
            androidx.compose.animation.AnimatedVisibility(
                visible = isClassifyMode,
                enter = fadeIn(
                    animationSpec = tween(
                        durationMillis = 250,
                        easing = FastOutSlowInEasing
                    )
                ) + slideInVertically(
                    animationSpec = tween(
                        durationMillis = 300,
                        easing = FastOutSlowInEasing
                    ),
                    initialOffsetY = { it / 2 }  // 从下方滑入
                ) + scaleIn(
                    animationSpec = tween(
                        durationMillis = 250,
                        easing = FastOutSlowInEasing
                    ),
                    initialScale = 0.92f
                ),
                exit = fadeOut(
                    animationSpec = tween(
                        durationMillis = 200,
                        easing = FastOutLinearInEasing
                    )
                ) + slideOutVertically(
                    animationSpec = tween(
                        durationMillis = 250,
                        easing = FastOutLinearInEasing
                    ),
                    targetOffsetY = { it / 3 }  // 向下滑出
                ) + scaleOut(
                    animationSpec = tween(
                        durationMillis = 200,
                        easing = FastOutLinearInEasing
                    ),
                    targetScale = 0.95f
                )
            ) {
                AlbumDropTarget(
                    // r806：转换在此处（remember 住，别每次拖动都复制一遍）
                    albums = remember(albums) { albums.toImmutableList() },
                    selectedIndex = selectedAlbumIndex,
                    alreadyInAlbumIds = alreadyInAlbumIds.toImmutableSet(),
                    onTagPositionChanged = { index, tagPosition ->
                        // 直接更新 Map，mutableStateMapOf 只会触发依赖该 key 的重组
                        tagPositions[index] = tagPosition
                    },
                    modifier = Modifier.fillMaxWidth(),
                    tagsPerRow = tagsPerRow,
                    backdropLayer = backdropLayer
                )
            }
        }

        // ========== 模式二：固定标签点击 ==========
        if (tagSelectionMode == TagSelectionMode.FIXED_TAP) {
            // r620：FIXED_TAP 分支整块抽出降寄存器（albums/tagPositions/currentImage 等
            // 10 个值不再全程存活于 DeckTagModeArea 作用域）。
            DeckFixedTapArea(
                remaining = remaining,
                isAlbumCleanupMode = isAlbumCleanupMode,
                textColor = textColor,
                albums = albums,
                alreadyInAlbumIds = alreadyInAlbumIds,
                currentImage = currentImage,
                tagPositions = tagPositions,
                backdropLayer = backdropLayer,
                onPickFixedTagAlbum = onPickFixedTagAlbum,
                onAddAlbumClick = onAddAlbumClick
            )
        }

        // ========== 模式三：弹层列表选择 ==========
        if (tagSelectionMode == TagSelectionMode.LIST_POPUP) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 剩余提示 + 下滑归类提示
                val statusText = if (isAlbumCleanupMode) {
                    pluralStringResource(R.plurals.deck_tag_remaining_group, remaining, remaining)
                } else {
                    stringResource(R.string.deck_tag_remaining_pending, remaining)
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = textColor.copy(alpha = 0.5f),
                    fontSize = LqFont.Caption
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.deck_tag_swipe_down_pick),
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.35f),
                    fontSize = LqFont.Micro
                )
                // 底部留白，为切换按钮预留空间
                Spacer(modifier = Modifier.height(96.dp))
            }
        }
    }
}

/**
 * r620：FIXED_TAP 分支（剩余提示 + FixedTagBar + 底部留白）从 [DeckTagModeArea] 整块抽出
 * 降寄存器——albums/tagPositions/currentImage 等 10 个值不再全程存活于父作用域。
 * 行为一字未改；tagPositions 原地回写语义与父函数同一口径（r529 抑制的理由仍成立）。
 */
@Composable
@Suppress("ComposeMutableParameters")
private fun DeckFixedTapArea(
    remaining: Int,
    isAlbumCleanupMode: Boolean,
    textColor: Color,
    albums: List<Album>,
    alreadyInAlbumIds: Set<String>,
    currentImage: ImageFile?,
    tagPositions: MutableMap<Int, TagPosition>,
    backdropLayer: androidx.compose.ui.graphics.layer.GraphicsLayer?,
    onPickFixedTagAlbum: (Album, Int) -> Unit,
    onAddAlbumClick: (ImageFile?) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // 剩余提示（减少间距让标签往上）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            // 卡片下方统一显示当前批次剩余张数
            val statusText = if (isAlbumCleanupMode) {
                pluralStringResource(R.plurals.deck_tag_remaining_group, remaining, remaining)
            } else {
                stringResource(R.string.deck_tag_remaining_pending, remaining)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = textColor.copy(alpha = 0.5f),
                fontSize = LqFont.Caption
            )
        }

        // 固定标签栏（过滤掉隐藏的图集）
        // r803：FixedTagBar 的集合参数改吃不可变类型；这里 remember 一次，别每帧复制。
        val visibleAlbums = remember(albums) { albums.filter { !it.isHidden }.toImmutableList() }
        FixedTagBar(
            albums = visibleAlbums,
            alreadyInAlbumIds = alreadyInAlbumIds.toImmutableSet(),
            backdropLayer = backdropLayer,
            onAlbumClick = { album ->
                currentImage?.let { image ->
                    // 找到相册在可见列表中的索引（+1 因为索引0是新建按钮）
                    val albumIndex = visibleAlbums.indexOf(album) + 1
                    // 设置待归类的相册和触发索引
                    onPickFixedTagAlbum(album, albumIndex)
                }
            },
            onCreateNewAlbumClick = {
                onAddAlbumClick(currentImage)
            },
            onTagPositionChanged = { index, tagPosition ->
                // 直接更新 Map，mutableStateMapOf 只会触发依赖该 key 的重组
                tagPositions[index] = tagPosition
            },
            modifier = Modifier.fillMaxWidth()
        )

        // 底部留白，为模式切换按钮预留空间
        Spacer(modifier = Modifier.weight(1f))
    }
}
