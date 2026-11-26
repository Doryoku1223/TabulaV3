package com.tabula.v3.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.ui.components.LqResponsive
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.components.settingsScreenBackground
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.HapticFeedback
import kotlin.math.roundToInt

/**
 * r854（P1-02 第四块）：从 `SettingsScreen.kt` 原样搬出（纯搬移，未改逻辑）。
 * 唯一改动：内容列左右内边距叠加 `LqResponsive.wideSideGutter()`（宽屏补白，与设置主页同口径）。
 * 页内构件（`SectionHeader` / `SettingsGroup` / `CardStyleOptionItem` / `Divider` /
 * `TagSettingSliderItem`）都在同包，故零 import 新增。
 */
/**
 * r595：标签收纳独立成页（原「实验室 → 标签收纳」）。
 *
 * 它决定的是**牌堆里怎么归类**——核心交互，不是实验功能。原先把三种收纳方式
 * 塞在「实验室」页里、头上压一句「可能不稳定」，等于让用户以为这是不成熟的东西。
 * 现在挂在「设置 → 整理与手势」，页内只留这一件事。
 */
// r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报
@Suppress("ComposeModifierMissing", "ModifierMissing")
@Composable
fun TagOrganizeScreen(
    backgroundColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier,
    tagSelectionMode: TagSelectionMode = TagSelectionMode.SWIPE_AUTO,
    tagSwitchSpeed: Float = 1.0f,
    tagsPerRow: Int = AppPreferences.DEFAULT_TAGS_PER_ROW,
    onTagSelectionModeChange: (TagSelectionMode) -> Unit = {},
    onTagSwitchSpeedChange: (Float) -> Unit = {},
    onTagsPerRowChange: (Int) -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .settingsScreenBackground(isDarkTheme, backgroundColor)
            .statusBarsPadding()
    ) {
        // r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中
        LqTopBar(
            title = stringResource(R.string.tag_org_title),
            textColor = textColor,
            onBack = {
                HapticFeedback.lightTap(context)
                onNavigateBack()
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp + LqResponsive.wideSideGutter())
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            SectionHeader(stringResource(R.string.tag_org_section_mode), textColor)
            SettingsGroup(cardColor) {
                CardStyleOptionItem(
                    title = stringResource(R.string.tag_org_mode_swipe_title),
                    description = stringResource(R.string.tag_org_mode_swipe_desc),
                    isSelected = tagSelectionMode == TagSelectionMode.SWIPE_AUTO,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onTagSelectionModeChange(TagSelectionMode.SWIPE_AUTO)
                    }
                )

                Divider(isDarkTheme)

                CardStyleOptionItem(
                    title = stringResource(R.string.tag_org_mode_fixed_title),
                    description = stringResource(R.string.tag_org_mode_fixed_desc),
                    isSelected = tagSelectionMode == TagSelectionMode.FIXED_TAP,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onTagSelectionModeChange(TagSelectionMode.FIXED_TAP)
                    }
                )

                Divider(isDarkTheme)

                CardStyleOptionItem(
                    title = stringResource(R.string.tag_org_mode_popup_title),
                    description = stringResource(R.string.tag_org_mode_popup_desc),
                    isSelected = tagSelectionMode == TagSelectionMode.LIST_POPUP,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        HapticFeedback.lightTap(context)
                        onTagSelectionModeChange(TagSelectionMode.LIST_POPUP)
                    }
                )
            }

            // 只有「下滑自动选择」才用得到这两个滑块 —— 另外两种方式下它们无处生效，
            // 摆在那儿只会让人以为调了没反应。
            if (tagSelectionMode == TagSelectionMode.SWIPE_AUTO) {
                Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))

                SectionHeader(stringResource(R.string.tag_org_section_feel), textColor)
                SettingsGroup(cardColor) {
                    TagSettingSliderItem(
                        title = stringResource(R.string.tag_org_speed_title),
                        description = stringResource(R.string.tag_org_speed_desc),
                        value = tagSwitchSpeed,
                        valueRange = 0.5f..2.0f,
                        steps = 5,
                        valueText = String.format(java.util.Locale.US, "%.1fx", tagSwitchSpeed),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onValueChange = onTagSwitchSpeedChange
                    )

                    Divider(isDarkTheme)

                    TagSettingSliderItem(
                        title = stringResource(R.string.tag_org_per_row_title),
                        description = stringResource(R.string.tag_org_per_row_desc),
                        value = tagsPerRow.toFloat(),
                        valueRange = 4f..10f,
                        steps = 5,
                        valueText = stringResource(R.string.tag_org_per_row_value, tagsPerRow),
                        textColor = textColor,
                        secondaryTextColor = secondaryTextColor,
                        onValueChange = { onTagsPerRowChange(it.roundToInt()) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp).navigationBarsPadding())
        }
    }
}
