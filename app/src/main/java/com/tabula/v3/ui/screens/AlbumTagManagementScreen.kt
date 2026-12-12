package com.tabula.v3.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.EmptyStateView
import com.tabula.v3.ui.components.lqScreenBackground
import com.tabula.v3.ui.components.lqGlassSwitchColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.tabula.v3.R
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.ui.components.LqButton
import com.tabula.v3.ui.components.LqButtonTone
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LqIconTint
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
import androidx.compose.ui.draw.scale
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import com.tabula.v3.ui.components.rememberReduceMotion
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.theme.LqRadius
import com.tabula.v3.ui.components.LqSwitch

/**
 * 图集标签管理页面
 *
 * 统一管理图集标签的排序、可见性、推荐屏蔽和智能排序设置。
 *
 * 功能：
 * 1. 标签排序与显示：长按行拖动调整图集标签的显示顺序，控制下滑归档时的可见性
 * 2. 推荐屏蔽：控制图集是否参与推荐流
 * 3. 拖动排序保持：拖动后的顺序在设定天数内保持不变，到期恢复按图集张数倒序
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumTagManagementScreen(
    // r814（性能审计 §五）：标签管理页两个集合参数改不可变（拖动排序会整页重组）。
    albums: ImmutableList<Album>,
    excludedAlbumIds: ImmutableSet<String>,
    preferences: AppPreferences,
    onReorderAlbums: (List<String>) -> Unit,
    onToggleAlbumHidden: (String, Boolean) -> Unit,
    onToggleAlbumExcluded: (String, Boolean) -> Unit,
    onResetTagSorting: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current

    val backgroundColor = LqColor.background(isDarkTheme)
    // r390：液态玻璃开启时，卡片改成半透明白，否则整页自卡白底在渐变上很突内。
    val cardColor = if (com.tabula.v3.ui.components.LocalLiquidGlassEnabled.current) {
        Color.White.copy(alpha = if (isDarkTheme) 0.08f else 0.16f)
    } else {
        LqColor.card(isDarkTheme)
    }
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()
    val accentBlue = LqColor.AccentBlue
    val accentOrange = LqIconTint.Amber
    val accentRed = LqIconTint.RedAlt
    val dividerColor = LqColor.divider(isDarkTheme)

    // ========== 本地排序状态 ==========
    // 使用 remember(albums) 在外部列表变化时同步
    var orderedAlbums by remember(albums) { mutableStateOf(albums) }

    // ========== 拖动排序保持设置 ==========
    var lockDays by remember { mutableIntStateOf(preferences.manualOrderLockDays) }
    var showLockDaysSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    // ========== 长按拖动排序状态 ==========
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val dragState = remember(listState, density) {
        TagOrderDragState(with(density) { 8.dp.toPx() })
    }

    // 手指停在列表上下边缘时自动滚动，滚多少补多少位移，被拖的行才能跟住手指。
    LaunchedEffect(dragState.draggingId) {
        if (dragState.draggingId != null) {
            val edge = with(density) { 56.dp.toPx() }
            val minSpeed = with(density) { 4.dp.toPx() }
            val maxSpeed = with(density) { 18.dp.toPx() }
            while (dragState.draggingId != null) {
                val touchYInList = dragState.fingerScreenY - dragState.listTopScreenY
                val viewportHeight = dragState.listHeightPx
                if (viewportHeight > edge * 2f) {
                    val scrollsUp = touchYInList < edge
                    val intensity = when {
                        scrollsUp -> ((edge - touchYInList) / edge).coerceIn(0f, 1f)
                        touchYInList > viewportHeight - edge ->
                            ((touchYInList - (viewportHeight - edge)) / edge).coerceIn(0f, 1f)
                        else -> 0f
                    }
                    if (intensity > 0f) {
                        val speed = minSpeed + (maxSpeed - minSpeed) * intensity
                        val scrolled = listState.scrollBy(if (scrollsUp) -speed else speed)
                        if (scrolled != 0f) {
                            dragState.onListScrolled(scrolled, orderedAlbums.size)
                        }
                    }
                }
                delay(16L)
            }
        }
    }
    
    // ========== 区域折叠状态 ==========
    var isTagOrderExpanded by remember { mutableStateOf(true) }
    var isExcludeExpanded by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
            .statusBarsPadding()
    ) {
        // ========== 顶部栏（r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中） ==========
        LqTopBar(
            title = stringResource(R.string.tag_mgmt_title),
            textColor = textColor,
            onBack = {
                HapticFeedback.lightTap(context)
                onNavigateBack()
            }
        )

        // ========== 内容区域（使用 LazyColumn 实现懒加载，大幅提升首屏性能）==========
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                // r792（宽屏收尾）：720dp 上限宽 640 居中，与设置/统计页对齐。
                .padding(
                    horizontal = 20.dp + com.tabula.v3.ui.components.LqResponsive.wideSideGutter()
                )
                .onGloballyPositioned { coordinates ->
                    dragState.listTopScreenY = coordinates.positionInRoot().y
                }
                .onSizeChanged { size ->
                    dragState.listHeightPx = size.height.toFloat()
                }
        ) {
            item(key = "spacer_top") {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // =============================================
            // Section 1: 标签排序与显示
            // =============================================
            item(key = "header_tag_order") {
                CollapsibleTagSectionHeader(
                    title = stringResource(R.string.tag_mgmt_section_order_title),
                    description = stringResource(R.string.tag_mgmt_section_order_desc),
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isExpanded = isTagOrderExpanded,
                    onToggleExpand = { isTagOrderExpanded = !isTagOrderExpanded }
                )
            }

            if (isTagOrderExpanded) {
                item(key = "tag_order_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (orderedAlbums.isEmpty()) {
                    item(key = "tag_order_empty") {
                        TagEmptyCard(
                            cardColor = cardColor,
                            textColor = secondaryTextColor,
                            message = stringResource(R.string.tag_mgmt_empty_title),
                            description = stringResource(R.string.tag_mgmt_empty_order_desc)
                        )
                    }
                } else {
                    tagOrderDraggableItems(
                        albums = orderedAlbums,
                        dragState = dragState,
                        cardColor = cardColor,
                        dividerColor = dividerColor,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        accentBlue = accentBlue,
                        onDrop = { from, to ->
                            val newList = orderedAlbums.toMutableList()
                            val moved = newList.removeAt(from)
                            newList.add(to, moved)
                            // r814：本地状态跟着参数变成 ImmutableList，赋值处转一次。
                            orderedAlbums = newList.toImmutableList()
                            onReorderAlbums(newList.map { it.id })
                        },
                        onToggleVisibility = { album ->
                            val newHidden = !album.isHidden
                            onToggleAlbumHidden(album.id, newHidden)
                            orderedAlbums = orderedAlbums.map {
                                if (it.id == album.id) it.copy(isHidden = newHidden) else it
                            }.toImmutableList()
                        }
                    )
                }
            }

            item(key = "spacer_section1_2") {
                Spacer(modifier = Modifier.height(28.dp))
            }

            // =============================================
            // Section 2: 推荐屏蔽
            // =============================================
            item(key = "header_exclude") {
                CollapsibleTagSectionHeader(
                    title = stringResource(R.string.tag_mgmt_section_exclude_title),
                    description = stringResource(R.string.tag_mgmt_section_exclude_desc),
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isExpanded = isExcludeExpanded,
                    onToggleExpand = { isExcludeExpanded = !isExcludeExpanded }
                )
            }

            if (isExcludeExpanded) {
                item(key = "exclude_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (orderedAlbums.isEmpty()) {
                    item(key = "exclude_empty") {
                        TagEmptyCard(
                            cardColor = cardColor,
                            textColor = secondaryTextColor,
                            message = stringResource(R.string.tag_mgmt_empty_title),
                            description = stringResource(R.string.tag_mgmt_empty_exclude_desc)
                        )
                    }
                } else {
                    // 推荐屏蔽列表 - 使用 itemsIndexed 实现懒加载
                    itemsIndexed(
                        items = orderedAlbums,
                        key = { _, album -> "exclude_${album.id}" }
                    ) { index, album ->
                        val isExcluded = album.id in excludedAlbumIds
                        val topShape = if (index == 0) 16.dp else 0.dp
                        val bottomShape = if (index == orderedAlbums.lastIndex) 16.dp else 0.dp

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(
                                    topStart = topShape, topEnd = topShape,
                                    bottomStart = bottomShape, bottomEnd = bottomShape
                                ))
                                .background(cardColor)
                        ) {
                            ExcludeAlbumItem(
                                album = album,
                                isExcluded = isExcluded,
                                textColor = textColor,
                                secondaryTextColor = secondaryTextColor,
                                accentOrange = accentOrange,
                                onToggleExcluded = {
                                    HapticFeedback.lightTap(context)
                                    onToggleAlbumExcluded(album.id, !isExcluded)
                                }
                            )
                            if (index < orderedAlbums.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 56.dp)
                                        .height(0.5.dp)
                                        .background(dividerColor)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "spacer_section2_3") {
                Spacer(modifier = Modifier.height(28.dp))
            }

            // =============================================
            // Section 3: 拖动排序保持
            // =============================================
            item(key = "manual_lock_days_section") {
                TagSectionHeader(
                    title = stringResource(R.string.tag_mgmt_section_lock_title),
                    description = stringResource(R.string.tag_mgmt_section_lock_desc),
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LqRadius.Card))
                        .background(cardColor)
                ) {
                    ManualLockDaysItem(
                        lockDays = lockDays,
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onClick = {
                            HapticFeedback.lightTap(context)
                            showLockDaysSheet = true
                        }
                    )
                }
            }

            item(key = "spacer_section3_4") {
                Spacer(modifier = Modifier.height(28.dp))
            }

            // =============================================
            // Section 4: 重置排序
            // =============================================
            item(key = "reset_section") {
                TagSectionHeader(
                    title = stringResource(R.string.tag_mgmt_section_reset_title),
                    description = stringResource(R.string.tag_mgmt_section_reset_desc),
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor
                )

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LqRadius.Card))
                        .background(cardColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            HapticFeedback.lightTap(context)
                            showResetConfirm = true
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.tag_mgmt_reset_action),
                        color = accentRed,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }

    // ========== 手动排序有效期选择器 ==========
    if (showLockDaysSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLockDaysSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = cardColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = stringResource(R.string.tag_mgmt_lock_sheet_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = textColor,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    text = stringResource(R.string.tag_mgmt_lock_sheet_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                AppPreferences.MANUAL_ORDER_LOCK_DAYS_OPTIONS.forEach { days ->
                    val isSelected = days == lockDays
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LqRadius.Tile))
                            .background(
                                if (isSelected) accentBlue.copy(alpha = 0.12f) else Color.Transparent
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                HapticFeedback.lightTap(context)
                                lockDays = days
                                preferences.manualOrderLockDays = days
                                showLockDaysSheet = false
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            // task: plurals
                            text = pluralStringResource(R.plurals.tag_mgmt_days, days, days),
                            color = if (isSelected) accentBlue else textColor,
                            fontSize = LqFont.Callout,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // ========== 重置确认对话框 ==========
    if (showResetConfirm) {
        ModalBottomSheet(
            onDismissRequest = { showResetConfirm = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = cardColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = accentRed,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.tag_mgmt_reset_action),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = textColor
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.tag_mgmt_reset_confirm_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryTextColor,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // r650：按钮统一 LqButton（文字档 = 无底无边 + 强调色字）。
                    LqButton(
                        text = stringResource(R.string.tag_mgmt_cancel),
                        onClick = { showResetConfirm = false },
                        tone = LqButtonTone.Text,
                        accentColor = accentBlue,
                        modifier = Modifier.weight(1f)
                    )
                    LqButton(
                        text = stringResource(R.string.tag_mgmt_confirm_reset),
                        onClick = {
                            HapticFeedback.lightTap(context)
                            showResetConfirm = false
                            onResetTagSorting()
                        },
                        tone = LqButtonTone.Text,
                        accentColor = accentRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}


// ========================================================================
// 子组件
// ========================================================================

/**
 * 区域标题 + 描述（不带折叠功能）
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun TagSectionHeader(
    title: String,
    description: String,
    textColor: Color,
    secondaryTextColor: Color
) {
    // r549：标题 + 描述是一段话的两行，显式包 Column —— 不依赖「调用方正好是 Column」。
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = LqFont.Caption,
                letterSpacing = 0.5.sp
            ),
            color = secondaryTextColor,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = LqFont.Caption,
                lineHeight = 16.sp
            ),
            color = secondaryTextColor.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )
    }
}

/**
 * 可折叠的区域标题 + 描述
 */
@Composable
@Suppress("UnusedParameter") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
private fun CollapsibleTagSectionHeader(
    title: String,
    description: String,
    textColor: Color,
    secondaryTextColor: Color,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val context = LocalContext.current
    val rotationAngle by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = androidx.compose.animation.core.tween(200),
        label = "chevronRotation"
    )
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                HapticFeedback.lightTap(context)
                onToggleExpand()
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = LqFont.Caption,
                    letterSpacing = 0.5.sp
                ),
                color = secondaryTextColor,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = LqFont.Caption,
                    lineHeight = 16.sp
                ),
                color = secondaryTextColor.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
        }
        
        // 展开/折叠按钮
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = if (isExpanded) {
                stringResource(R.string.tag_mgmt_collapse)
            } else {
                stringResource(R.string.tag_mgmt_expand)
            },
            tint = secondaryTextColor.copy(alpha = 0.6f),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .graphicsLayer { rotationZ = rotationAngle }
        )
    }
}

/**
 * 空状态卡片
 */
@Composable
private fun TagEmptyCard(
    cardColor: Color,
    textColor: Color,
    message: String,
    description: String
) {
    // task: empty-state-unify —— 标题/描述字号与间距统一到 EmptyStateView；
    // 40dp 拖动图标有意义（提示可长按排序），走 header 槽原样保留，不套 100dp 灰圆底。
    EmptyStateView(
        icon = Icons.Outlined.DragHandle,
        title = message,
        description = description,
        descriptionCentered = true,
        header = {
            Icon(
                imageVector = Icons.Outlined.DragHandle,
                contentDescription = null,
                tint = textColor.copy(alpha = 0.3f),
                modifier = Modifier.size(40.dp)
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.Card))
            .background(cardColor)
            .padding(vertical = 28.dp, horizontal = 20.dp)
    )
}

/**
 * 标签排序行：拖动把手 + 图集信息 + 可见性开关
 */
@Composable
private fun TagOrderItem(
    album: Album,
    isVisible: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    accentBlue: Color,
    onToggleVisibility: () -> Unit
) {
    val itemAlpha = if (isVisible) 1f else 0.45f
    val visibilityIconColor by animateColorAsState(
        targetValue = if (isVisible) accentBlue else secondaryTextColor.copy(alpha = 0.4f),
        animationSpec = tween(200),
        label = "visibilityColor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 拖动把手：整行长按都能拖，这里只作视觉提示
        Box(
            modifier = Modifier.width(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.DragHandle,
                contentDescription = stringResource(R.string.tag_mgmt_drag_handle_desc),
                tint = secondaryTextColor.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        // 图集封面图或颜色指示器
        val context = LocalContext.current
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    album.color?.let { Color(it) }
                        ?: secondaryTextColor.copy(alpha = 0.15f)
                )
                .alpha(itemAlpha),
            contentAlignment = Alignment.Center
        ) {
            if (album.coverImageId != null) {
                // 显示封面图 — 性能优化：指定小尺寸 + 启用硬件位图 + 缓存
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("content://media/external/images/media/${album.coverImageId}")
                        .size(120, 120)
                        .crossfade(100)
                        .memoryCacheKey("tag_cover_${album.coverImageId}")
                        .allowHardware(true)
                        .build(),
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (album.emoji != null) {
                Text(
                    text = album.emoji,
                    fontSize = LqFont.Callout
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // 图集信息
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(itemAlpha)
        ) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = LqFont.Body
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pluralStringResource(R.plurals.tag_mgmt_photo_count, album.imageCount, album.imageCount),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = LqFont.Caption),
                color = secondaryTextColor
            )
        }

        // 可见性开关
        IconButton(
            onClick = onToggleVisibility,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = if (isVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                contentDescription = if (isVisible) {
                    stringResource(R.string.tag_mgmt_hide)
                } else {
                    stringResource(R.string.tag_mgmt_show)
                },
                tint = visibilityIconColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * 推荐屏蔽项：图集信息 + 屏蔽开关
 */
@Composable
private fun ExcludeAlbumItem(
    album: Album,
    isExcluded: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    accentOrange: Color,
    onToggleExcluded: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onToggleExcluded() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 图集封面图或颜色指示器
        val context = LocalContext.current
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    album.color?.let { Color(it) }
                        ?: secondaryTextColor.copy(alpha = 0.15f)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (album.coverImageId != null) {
                // 显示封面图 — 性能优化：指定小尺寸 + 启用硬件位图 + 缓存
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data("content://media/external/images/media/${album.coverImageId}")
                        .size(120, 120)
                        .crossfade(100)
                        .memoryCacheKey("exclude_cover_${album.coverImageId}")
                        .allowHardware(true)
                        .build(),
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (album.emoji != null) {
                Text(text = album.emoji, fontSize = LqFont.Callout)
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // 图集信息
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = LqFont.Body
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isExcluded) {
                    pluralStringResource(R.plurals.tag_mgmt_excluded_photo_count, album.imageCount, album.imageCount)
                } else {
                    pluralStringResource(R.plurals.tag_mgmt_photo_count, album.imageCount, album.imageCount)
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = LqFont.Caption),
                color = if (isExcluded) accentOrange else secondaryTextColor
            )
        }

        // 屏蔽开关
        // r956：原来这里 height(20.dp) + 40dp 容器 ⇒ 触摸区只有 20dp（低于 Material 的 48dp 下限）。
        // 统一走 LqSwitch 后触摸区恢复 48dp，视觉大小由组件内缩放控制。
        LqSwitch(
            checked = isExcluded,
            onCheckedChange = { onToggleExcluded() },
            accent = TabulaColors.EyeGold
        )
    }
}

/**
 * 拖动排序保持天数设置项
 */
@Composable
private fun ManualLockDaysItem(
    lockDays: Int,
    textColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.tag_mgmt_lock_item_title),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = LqFont.Body
                ),
                color = textColor
            )
            Text(
                text = stringResource(R.string.tag_mgmt_lock_item_desc),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = LqFont.Micro),
                color = secondaryTextColor
            )
        }
        Text(
            text = pluralStringResource(R.plurals.tag_mgmt_days, lockDays, lockDays),
            color = secondaryTextColor,
            fontSize = LqFont.Body
        )
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = secondaryTextColor.copy(alpha = 0.5f),
            modifier = Modifier
                .size(18.dp)
                .padding(start = 2.dp)
        )
    }
}

// ========================================================================
// 长按拖动排序
// ========================================================================

/**
 * 标签排序列表的拖动状态。
 *
 * 行高一致，所以目标位次 = 起始位次 + (纵向位移 / 行高)。边缘自动滚动时必须把
 * 实际滚动量补进 offsetY（scrollBy 在触底/触顶时会少滚），否则被拖的行会从手指底下跑掉。
 */
@Stable
private class TagOrderDragState(private val dragSlopPx: Float) {
    var draggingId by mutableStateOf<String?>(null)
        private set
    var startIndex by mutableIntStateOf(-1)
        private set
    var targetIndex by mutableIntStateOf(-1)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set

    /** 行高（首次布局时由行自己上报），0 表示还没量到 */
    var rowStridePx = 0f

    /** 手指当前的屏幕纵坐标，边缘自动滚动要用它判断 */
    var fingerScreenY = 0f
        private set

    /** 列表在屏幕中的位置与可视高度，用于判断手指是否落在边缘自动滚动区 */
    var listTopScreenY = 0f
    var listHeightPx = 0f

    private var hasDragged = false

    fun beginDrag(albumId: String, index: Int, fingerScreenY: Float) {
        draggingId = albumId
        startIndex = index
        targetIndex = index
        offsetY = 0f
        this.fingerScreenY = fingerScreenY
        hasDragged = false
    }

    /** @return 目标位次发生了变化（调用方据此打一次轻震） */
    fun drag(dragAmountY: Float, itemCount: Int): Boolean {
        fingerScreenY += dragAmountY
        offsetY += dragAmountY
        if (!hasDragged && abs(offsetY) > dragSlopPx) {
            hasDragged = true
        }
        val previous = targetIndex
        refreshTarget(itemCount)
        return targetIndex != previous
    }

    /** 边缘自动滚动生效后补位移 */
    fun onListScrolled(scrolledPx: Float, itemCount: Int) {
        offsetY += scrolledPx
        refreshTarget(itemCount)
    }

    /** @return 需要提交的 (起始位次, 目标位次)；没真的拖动或没换位次时返回 null */
    fun finishDrag(): Pair<Int, Int>? {
        val from = startIndex
        val to = targetIndex
        val committed = hasDragged && from >= 0 && to >= 0 && from != to
        reset()
        return if (committed) Pair(from, to) else null
    }

    fun cancelDrag() {
        reset()
    }

    /** 其它行让位所需的位移：被拖行穿过的那些行整体平移一行 */
    fun shiftForIndex(index: Int): Float = when {
        draggingId == null || index == startIndex -> 0f
        targetIndex > startIndex && index in (startIndex + 1)..targetIndex -> -rowStridePx
        targetIndex < startIndex && index in targetIndex until startIndex -> rowStridePx
        else -> 0f
    }

    /**
     * 该行在「当前视觉顺序」里占的位次。
     * 圆角和分隔线按它算，让位过程中卡片块的边缘不会跳变。
     */
    fun effectiveIndexOf(index: Int): Int = when {
        draggingId == null || startIndex < 0 -> index
        index == startIndex -> targetIndex
        targetIndex > startIndex && index in (startIndex + 1)..targetIndex -> index - 1
        targetIndex < startIndex && index in targetIndex until startIndex -> index + 1
        else -> index
    }

    private fun refreshTarget(itemCount: Int) {
        if (startIndex < 0 || itemCount == 0 || rowStridePx <= 0f) return
        targetIndex = (startIndex + (offsetY / rowStridePx).roundToInt()).coerceIn(0, itemCount - 1)
    }

    private fun reset() {
        draggingId = null
        startIndex = -1
        targetIndex = -1
        offsetY = 0f
        hasDragged = false
    }
}

private fun LazyListScope.tagOrderDraggableItems(
    albums: List<Album>,
    dragState: TagOrderDragState,
    cardColor: Color,
    dividerColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentBlue: Color,
    onDrop: (Int, Int) -> Unit,
    onToggleVisibility: (Album) -> Unit
) {
    itemsIndexed(
        items = albums,
        key = { _, album -> "tag_order_${album.id}" }
    ) { index, album ->
        TagOrderDraggableRow(
            album = album,
            index = index,
            lastIndex = albums.lastIndex,
            dragState = dragState,
            cardColor = cardColor,
            dividerColor = dividerColor,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            accentBlue = accentBlue,
            onDrop = onDrop,
            onToggleVisibility = { onToggleVisibility(album) }
        )
    }
}

@Composable
private fun TagOrderDraggableRow(
    album: Album,
    index: Int,
    lastIndex: Int,
    dragState: TagOrderDragState,
    cardColor: Color,
    dividerColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentBlue: Color,
    onDrop: (Int, Int) -> Unit,
    onToggleVisibility: () -> Unit
) {
    val context = LocalContext.current
    val isDragging = dragState.draggingId == album.id
    val shift by animateFloatAsState(
        targetValue = if (isDragging) 0f else dragState.shiftForIndex(index),
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tag_order_shift"
    )
    val slot = dragState.effectiveIndexOf(index)
    // 只切**整组的外沿**：首行切上两角、尾行切下两角。四个角一起切会在首行与第二行之间
    // 留出一道内凹，看起来像一行被咬了一口（r169 报障），而中间行本来就是直角。
    val rowShape = when {
        slot == 0 && slot == lastIndex -> RoundedCornerShape(LqRadius.Card)          // 只有一行
        slot == 0 -> RoundedCornerShape(topStart = LqRadius.Card, topEnd = LqRadius.Card)
        slot == lastIndex -> RoundedCornerShape(bottomStart = LqRadius.Card, bottomEnd = LqRadius.Card)
        else -> RectangleShape
    }
    // 阴影轮廓必须和这一行**实际画出来的圆角**一致，否则中间行（直角）会拖出一圈圆角阴影
    var rowTopScreenY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 6f else 0f)
            .graphicsLayer {
                shape = rowShape
                translationY = if (isDragging) dragState.offsetY else shift
                if (isDragging) {
                    scaleX = 1.02f
                    scaleY = 1.02f
                    shadowElevation = 12f
                }
            }
            .onGloballyPositioned { coordinates ->
                if (dragState.rowStridePx <= 0f) {
                    dragState.rowStridePx = coordinates.size.height.toFloat()
                }
                rowTopScreenY = coordinates.positionInRoot().y
            }
            .clip(rowShape)
            .background(cardColor)
            .pointerInput(album.id, index, lastIndex) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        HapticFeedback.heavyTap(context)
                        dragState.beginDrag(album.id, index, rowTopScreenY + startOffset.y)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (dragState.drag(dragAmount.y, lastIndex + 1)) {
                            HapticFeedback.lightTap(context)
                        }
                    },
                    onDragEnd = {
                        val dropped = dragState.finishDrag()
                        if (dropped != null) {
                            HapticFeedback.lightTap(context)
                            onDrop(dropped.first, dropped.second)
                        }
                    },
                    onDragCancel = { dragState.cancelDrag() }
                )
            }
    ) {
        TagOrderItem(
            album = album,
            isVisible = !album.isHidden,
            textColor = textColor,
            secondaryTextColor = secondaryTextColor,
            accentBlue = accentBlue,
            onToggleVisibility = onToggleVisibility
        )
        if (slot < lastIndex) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 56.dp)
                    .height(0.5.dp)
                    .background(dividerColor)
            )
        }
    }
}
