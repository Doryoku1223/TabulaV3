// task: split-albumview-2
package com.tabula.v3.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.MediaViewMode
import com.liangqing.photos.ui.ViewModeToggle
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.ui.components.MonthTimelinePolicy
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.util.AlbumCountLabel
import com.tabula.v3.ui.util.HapticFeedback
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.launch

// r573：顶部栏（多选/普通双态）+ 搜索输入行——从 AlbumContentView 抽顶层（寄存器降压）。
// 原内联块；状态写入全部改为回调，块内不持有任何状态。
@Composable
internal fun AlbumTopBarArea(
    isSelectionMode: Boolean,
    // r812：顶栏三份集合（已选 / 月份轴 / 地点缓存）同改不可变。
    selectedImageIds: ImmutableSet<String>,
    exitSelectionMode: () -> Unit,
    toggleSelectAll: () -> Unit,
    onNavigateBack: () -> Unit,
    album: Album,
    filter: CollectionFilter,
    timelineMonth: java.time.YearMonth?,
    onFilterReset: () -> Unit,
    viewMode: MediaViewMode,
    onViewModeChange: (MediaViewMode) -> Unit,
    searchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    onHideMenuConfirm: () -> Unit,
    onEditClick: () -> Unit,
    isExcludedFromRecommend: Boolean,
    onExcludeFromRecommend: ((Boolean) -> Unit)?,
    onUnhideClick: (() -> Unit)?,
    imagesCount: Int,
    sortedImagesCount: Int,
    photoCount: Int,
    videoCount: Int,
    scrollInfoVisible2: Boolean,
    currentMonthIndex: Int,
    timelineMonths: ImmutableList<Int>,
    monthPlaceCache: ImmutableMap<Int, String>,
    firstVisibleMillis: Long?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    pageScope: kotlinx.coroutines.CoroutineScope,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(modifier) {
// 顶部栏 - 根据多选模式切换显示内容
AnimatedContent(
    targetState = isSelectionMode,
    transitionSpec = {
        fadeIn(animationSpec = tween(200)) togetherWith
        fadeOut(animationSpec = tween(200))
    },
    label = "topBarTransition"
) { selectionMode ->
    if (selectionMode) {
        // r750：统一选择态顶栏（本页原本字号更大、Close 无偏移，参数保留原观感）。
        com.tabula.v3.ui.components.LqSelectionTopBar(
            selectedCount = selectedImageIds.size,
            onCancel = { exitSelectionMode() },
            textColor = textColor,
            titleFontSize = LqFont.Title,
            closeIconOffset = 0.dp,
            selectAllLabel = if (selectedImageIds.size == imagesCount) {
                stringResource(R.string.gallery_action_deselect_all)
            } else {
                stringResource(R.string.gallery_action_select_all)
            },
            onToggleSelectAll = { toggleSelectAll() }
        )
    } else {
        // 普通模式顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // r856（P2-05 余量）：死高 56dp 在字体 2.0 下把「Camera / 6 张照片 · 6 个视频」
                // 两行压扁（实测副标题 bounds 只剩 39px = 15dp，与宫格贴在一起）。改高度下限。
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.gallery_action_back),
                    tint = textColor
                )
            }

            Column(modifier = Modifier.weight(1f).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // r287：点顶部固定区（标题/统计）同样回最新照片，与右侧切换行一致。
                if ((if (viewMode == MediaViewMode.LIST) listState.firstVisibleItemIndex else gridState.firstVisibleItemIndex) > 0) {
                    pageScope.launch { if (viewMode == MediaViewMode.LIST) listState.animateScrollToItem(0) else gridState.animateScrollToItem(0) }
                }
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (album.emoji != null) {
                        Text(text = album.emoji, fontSize = LqFont.Title)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = album.name,
                        color = textColor,
                        fontSize = LqFont.Title,
                        fontWeight = FontWeight.Bold,
                        // r859：320dp + 字体 2.0 实测标题被折成「Camer / a」——中文按字断行会留孤字。
                        // 与共享顶栏 `LqTopBar.TitleText` 同一口径：单行 + 省略号。
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
// r278：有筛选（含时间轴只看这月）时头部如实给结果数，点一下全清。
                val filterActive = filter.isActive || timelineMonth != null
                // r282：滚动/拖时间轴时统计行**原位**显示「时间 · 地点」（高度零变化，蓝字无底色）。
                val scrollInfoActive = scrollInfoVisible2 && !filterActive
                val scrollInfoText = if (scrollInfoActive && currentMonthIndex >= 0) {
                    val mk = timelineMonths[currentMonthIndex]
                    val place = monthPlaceCache[mk]?.takeIf { it.isNotBlank() }
                    // r292：优先用「年·月·日」（滚动时逐日变化）；取不到时间戳退回月份。
                    val stampDate = firstVisibleMillis?.let { millis ->
                        java.time.Instant.ofEpochMilli(millis)
                            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    }
                    val stamp = if (stampDate != null) {
                        stringResource(
                            R.string.gallery_date_ymd,
                            stampDate.year,
                            stampDate.monthValue,
                            stampDate.dayOfMonth
                        )
                    } else {
                        MonthTimelinePolicy.label(mk, java.time.YearMonth.now().year)
                    }
                    stamp + (place?.let { " · $it" } ?: "")
                } else null
                Text(
                    text = when {
                        scrollInfoActive -> scrollInfoText ?: ""
                        filterActive ->
                            AlbumCountLabel.filtered(sortedImagesCount, imagesCount, videoCount).resolve() +
                                stringResource(R.string.gallery_count_tap_to_clear)
                        else -> AlbumCountLabel.summary(photoCount, videoCount)
                            .map { it.resolve() }
                            .joinToString(" · ")
                    },
                    color = if (scrollInfoActive || filterActive) LqColor.AccentBlue else secondaryTextColor,
                    fontWeight = if (scrollInfoActive) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = LqFont.Caption,
                    // r859：320dp + 字体 2.0 实测这行折成「11 张照片 / · 6 个视频」并顶到宫格；
                    // 411dp + 2.0 则把「频」挤成孤字一行。与共享顶栏 `LqTopBar.SubtitleText` 同口径：
                    // 单行 + 省略号，宁可少显示一个词，也不留孤字、不撑高顶栏。
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (filterActive && !scrollInfoActive) Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onFilterReset()
                    } else Modifier
                )
            }

            // r771：组合期只读一个布尔（derivedStateOf），避免每次跨项滚动都重组本行。
            val canBackToTop by remember(viewMode) {
                derivedStateOf {
                    (if (viewMode == MediaViewMode.LIST) listState.firstVisibleItemIndex
                    else gridState.firstVisibleItemIndex) > 0
                }
            }
            // r282：点顶部空白区回最新照片（已滚动过才响应，防误触）。
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (canBackToTop) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    pageScope.launch { if (viewMode == MediaViewMode.LIST) listState.animateScrollToItem(0) else gridState.animateScrollToItem(0) }
                } else Modifier
            ) {
                // 宫格/列表切换：与四清单页同一枚构件
                // r303：与同一行最右「⋯」的**字形**同口径（20dp 盒 × 83% 光学内缩）。
                // r525（⑨）：搜索开关——与四清单页同一形态。
                IconButton(onClick = {
                    onSearchActiveChange(!searchActive)
                    if (!searchActive) onSearchTextChange("")
                }) {
                    Icon(
                        if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (searchActive) {
                            stringResource(R.string.gallery_action_close_search)
                        } else {
                            stringResource(R.string.gallery_action_search)
                        },
                        tint = textColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                ViewModeToggle(viewMode, textColor) { onViewModeChange(it) }
                Spacer(modifier = Modifier.width(4.dp))
                Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                    IconButton(onClick = { onShowMenuChange(true) }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.gallery_action_more),
                            tint = textColor
                        )
                    }

                // r621：菜单装配块（6 个 lambda）抽顶层降寄存器。
                AlbumTopBarMenu(
                    expanded = showMenu,
                    onShowMenuChange = onShowMenuChange,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isExcludedFromRecommend = isExcludedFromRecommend,
                    onEditClick = onEditClick,
                    onExcludeFromRecommend = onExcludeFromRecommend,
                    onHideMenuConfirm = onHideMenuConfirm,
                    onUnhideClick = onUnhideClick
                )
                }
            }
        }
    }
}

// r525（⑨）：搜索输入框——只在 searchActive 时渲染（与四清单页同一形态）。
// r621：整行抽顶层降寄存器。
if (searchActive) {
    AlbumSearchRow(
        searchText = searchText,
        onSearchTextChange = onSearchTextChange,
        textColor = textColor,
        secondaryTextColor = secondaryTextColor
    )
}
    }
}

/**
 * r621：相册页顶栏「⋯」菜单装配块（6 个 lambda）从 [AlbumTopBarArea] 抽出降寄存器。
 * 行为一字未改；菜单开关状态仍由调用方持有（onShowMenuChange）。
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun AlbumTopBarMenu(
    expanded: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isExcludedFromRecommend: Boolean,
    onEditClick: () -> Unit,
    onExcludeFromRecommend: ((Boolean) -> Unit)?,
    onHideMenuConfirm: () -> Unit,
    onUnhideClick: (() -> Unit)?
) {
    val context = LocalContext.current
    AlbumViewDropdownMenu(
        expanded = expanded,
        onDismiss = { onShowMenuChange(false) },
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        isExcludedFromRecommend = isExcludedFromRecommend,
        onEditClick = {
            onShowMenuChange(false)
            onEditClick()
        },
        onExcludeRecommend = onExcludeFromRecommend?.let { cb ->
            {
                onShowMenuChange(false)
                HapticFeedback.lightTap(context)
                cb(!isExcludedFromRecommend)
            }
        },
        onHideConfirm = {
            onShowMenuChange(false)
            onHideMenuConfirm()
        },
        onUnhideClick = onUnhideClick?.let { cb ->
            {
                onShowMenuChange(false)
                cb()
                HapticFeedback.lightTap(context)
            }
        }
    )
}

/**
 * r621：相册页搜索输入行（r525 形态）从 [AlbumTopBarArea] 抽出降寄存器。
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun AlbumSearchRow(
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    textColor: Color,
    secondaryTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = secondaryTextColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.OutlinedTextField(
            value = searchText,
            onValueChange = { onSearchTextChange(it) },
            placeholder = {
                Text(
                    stringResource(R.string.gallery_search_hint),
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption
                )
            },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = textColor, fontSize = LqFont.Body),
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * r428：相册浏览页「⋯」下拉菜单——从 AlbumContentView 抽出（dex 红线：原函数寄存器 256 超 255）。
 * 菜单项：编辑 / 屏蔽推荐 / 隐藏（走确认框）/ 取消隐藏（可选回调 null 时对应项不显示）。
 */
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
internal fun AlbumViewDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isExcludedFromRecommend: Boolean,
    onEditClick: () -> Unit,
    onExcludeRecommend: (() -> Unit)?,
    onHideConfirm: (() -> Unit)?,
    onUnhideClick: (() -> Unit)?
) {
    val context = LocalContext.current
    // r759（用户报障「卡片切了圆角，但底下还有一层没切圆角」）：圆角改成交给 M3 的 shape 参数，
    // 不再用 modifier.background 叠一层（那层会被内部 Surface 的四角盖住）。与回收站共用 LqDropdownMenu。
    com.tabula.v3.ui.components.LqDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        width = 180.dp
    ) {
        // 编辑相册
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.gallery_action_edit),
                    color = textColor,
                    fontWeight = FontWeight.Medium
                )
            },
            onClick = {
                onDismiss()
                onEditClick()
            },
            leadingIcon = {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = secondaryTextColor,
                    modifier = Modifier.size(20.dp)
                )
            },
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // 屏蔽/取消屏蔽推荐（如果回调存在）
        if (onExcludeRecommend != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (isExcludedFromRecommend) stringResource(R.string.gallery_action_unexclude)
                        else stringResource(R.string.gallery_action_exclude),
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    )
                },
                onClick = {
                    onDismiss()
                    HapticFeedback.lightTap(context)
                    onExcludeRecommend()
                },
                leadingIcon = {
                    Icon(
                        if (isExcludedFromRecommend) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                        contentDescription = null,
                        tint = if (isExcludedFromRecommend) Color(0xFF34C759) else secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                },
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 隐藏相册（如果确认回调存在）
        if (onHideConfirm != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.gallery_action_hide),
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    )
                },
                onClick = {
                    onDismiss()
                    onHideConfirm()
                },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                },
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 取消隐藏相册（如果相册已隐藏）
        if (onUnhideClick != null) {
            // 分隔线
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(0.5.dp)
                    .background(secondaryTextColor.copy(alpha = 0.2f))
            )

            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.gallery_action_unhide),
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    )
                },
                onClick = {
                    onDismiss()
                    onUnhideClick()
                    HapticFeedback.lightTap(context)
                },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Visibility,
                        contentDescription = null,
                        tint = Color(0xFF34C759),
                        modifier = Modifier.size(20.dp)
                    )
                },
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
