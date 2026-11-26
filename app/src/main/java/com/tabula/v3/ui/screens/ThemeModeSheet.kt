package com.tabula.v3.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.ThemeMode
import com.tabula.v3.data.preferences.TopBarDisplayMode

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
        title = "选择主题",
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        OptionItem("跟随系统", currentTheme == ThemeMode.SYSTEM, accentColor, textColor) {
            onSelect(ThemeMode.SYSTEM)
        }
        OptionItem("浅色模式", currentTheme == ThemeMode.LIGHT, accentColor, textColor) {
            onSelect(ThemeMode.LIGHT)
        }
        OptionItem("深色模式", currentTheme == ThemeMode.DARK, accentColor, textColor) {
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
        title = "顶部显示模式",
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        OptionItem("索引 (1/15)", currentTopBarMode == TopBarDisplayMode.INDEX, accentColor, textColor) {
            onSelect(TopBarDisplayMode.INDEX)
        }
        OptionItem("日期 (Jan 2026)", currentTopBarMode == TopBarDisplayMode.DATE, accentColor, textColor) {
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
        title = "推荐模式",
        onDismiss = onDismiss,
        containerColor = containerColor,
        textColor = textColor
    ) {
        OptionItem(
            title = "随机漫步",
            subtitle = "真正随机抽取，已看过的照片短期内不会再次出现",
            isSelected = currentRecommendMode == RecommendMode.RANDOM_WALK,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.RANDOM_WALK) }
        OptionItem(
            title = "相似推荐",
            subtitle = "优先推荐相似照片，帮助清理连拍和重复照片",
            isSelected = currentRecommendMode == RecommendMode.SIMILAR,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.SIMILAR) }
        OptionItem(
            title = "由新到旧",
            subtitle = "按照片时间从新往旧一批批过，适合定期清理新增照片",
            isSelected = currentRecommendMode == RecommendMode.DATE_DESC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.DATE_DESC) }
        OptionItem(
            title = "由旧到新",
            subtitle = "按照片时间从旧往新过，先把最久没动的清完",
            isSelected = currentRecommendMode == RecommendMode.DATE_ASC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.DATE_ASC) }
        OptionItem(
            title = "由大到小",
            subtitle = "按文件占用从大往小过，腾空间时先处理最贵的几张",
            isSelected = currentRecommendMode == RecommendMode.SIZE_DESC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.SIZE_DESC) }
        OptionItem(
            title = "由小到大",
            subtitle = "按文件占用从小到大过，先把零碎的清完",
            isSelected = currentRecommendMode == RecommendMode.SIZE_ASC,
            accentColor = accentColor,
            textColor = textColor
        ) { onSelect(RecommendMode.SIZE_ASC) }
    }
}
