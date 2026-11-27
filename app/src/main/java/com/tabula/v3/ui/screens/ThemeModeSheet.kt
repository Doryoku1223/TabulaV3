package com.tabula.v3.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.tabula.v3.R
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.ThemeMode
import com.tabula.v3.data.preferences.TopBarDisplayMode
import com.tabula.v3.ui.util.LqDateFormat

/**
 * r865（P1-02 第十二块）：设置页三个「选项型底栏」从 [SettingsScreen] 搬出来。
 *
 * 抽法说明：三者形状完全一样（标题 + 若干 `OptionItem` + 选中态 + 点选即关），
 * 差别只在**选项清单**与"选中哪一项"。所以它们只接收 `current*` + `onSelect(mode)` 回调，
 * 「写 DataStore + 更新本地 state + 通知主页」那一串动作留在调用方 —— 弹层不该知道存储。
 *
 * 文件名的由来：detekt `Filename` 要求与其中一个顶层声明同名，故叫 ThemeModeSheet.kt。
 */

@Composable
internal fun ThemeModeSheet(
    currentTheme: ThemeMode,
    accentColor: Color,
    textColor: Color,
    containerColor: Color,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    CustomBottomSheet(
        title = stringResource(R.string.display_theme_sheet_title),
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        OptionItem(stringResource(R.string.display_theme_system), currentTheme == ThemeMode.SYSTEM, accentColor, textColor) {
            onSelect(ThemeMode.SYSTEM)
        }
        OptionItem(stringResource(R.string.display_theme_light), currentTheme == ThemeMode.LIGHT, accentColor, textColor) {
            onSelect(ThemeMode.LIGHT)
        }
        OptionItem(stringResource(R.string.display_theme_dark), currentTheme == ThemeMode.DARK, accentColor, textColor) {
            onSelect(ThemeMode.DARK)
        }
        // 液态玻璃已移至实验室
    }
}

@Composable
internal fun TopBarModeSheet(
    currentTopBarMode: TopBarDisplayMode,
    accentColor: Color,
    textColor: Color,
    containerColor: Color,
    onSelect: (TopBarDisplayMode) -> Unit,
    onDismiss: () -> Unit
) {
    CustomBottomSheet(
        title = stringResource(R.string.display_top_bar_sheet_title),
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        OptionItem(stringResource(R.string.display_top_bar_index_example), currentTopBarMode == TopBarDisplayMode.INDEX, accentColor, textColor) {
            onSelect(TopBarDisplayMode.INDEX)
        }
        // task: i18n-preview —— 日期示例由牌堆顶栏同一个格式化函数生成（`2026 Jan`），
        // 不再在字符串里硬编码 `Jan 2026`，否则设置页与真实显示词序相反。
        OptionItem(
            stringResource(
                R.string.display_top_bar_date_example,
                LqDateFormat.monthYear(LqDateFormat.PREVIEW_MILLIS)
            ),
            currentTopBarMode == TopBarDisplayMode.DATE,
            accentColor,
            textColor
        ) {
            onSelect(TopBarDisplayMode.DATE)
        }
    }
}

@Composable
internal fun RecommendModeSheet(
    currentRecommendMode: RecommendMode,
    accentColor: Color,
    textColor: Color,
    containerColor: Color,
    onSelect: (RecommendMode) -> Unit,
    onDismiss: () -> Unit
) {
    CustomBottomSheet(
        title = stringResource(R.string.display_recommend_sheet_title),
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        OptionItem(
            title = stringResource(R.string.display_recommend_random_walk_title),
            subtitle = stringResource(R.string.display_recommend_random_walk_desc),
            isSelected = currentRecommendMode == RecommendMode.RANDOM_WALK,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.RANDOM_WALK) }
        OptionItem(
            title = stringResource(R.string.display_recommend_similar_title),
            subtitle = stringResource(R.string.display_recommend_similar_desc),
            isSelected = currentRecommendMode == RecommendMode.SIMILAR,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.SIMILAR) }
        OptionItem(
            title = stringResource(R.string.display_recommend_date_desc_title),
            subtitle = stringResource(R.string.display_recommend_date_desc_desc),
            isSelected = currentRecommendMode == RecommendMode.DATE_DESC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.DATE_DESC) }
        OptionItem(
            title = stringResource(R.string.display_recommend_date_asc_title),
            subtitle = stringResource(R.string.display_recommend_date_asc_desc),
            isSelected = currentRecommendMode == RecommendMode.DATE_ASC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.DATE_ASC) }
        OptionItem(
            title = stringResource(R.string.display_recommend_size_desc_title),
            subtitle = stringResource(R.string.display_recommend_size_desc_desc),
            isSelected = currentRecommendMode == RecommendMode.SIZE_DESC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.SIZE_DESC) }
        OptionItem(
            title = stringResource(R.string.display_recommend_size_asc_title),
            subtitle = stringResource(R.string.display_recommend_size_asc_desc),
            isSelected = currentRecommendMode == RecommendMode.SIZE_ASC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.SIZE_ASC) }
    }
}
