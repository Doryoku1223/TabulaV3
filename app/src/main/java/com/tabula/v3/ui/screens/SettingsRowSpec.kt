package com.tabula.v3.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key

/**
 * r596：设置页**逐行搜索**的基础件。
 *
 * r595 的第一版搜索是「按分组筛选」——命中分组标题/关键词就整组显示。实际手感很差：
 * 搜「NAS」会把「提醒设置 / 通知权限 / 整理进度提醒」一起端上来，因为它们在同一个分组里。
 * 用户 2026-11-17 要求「把逐行搜索补上」。
 *
 * 为什么不是逐行加一个 `if (match)`：分组卡片里的行与行之间是**显式的 [Divider]**，
 * 中间某行被筛掉就会出现「上面一条线、下面一条线」的悬空分隔线。所以这里把「行」变成
 * 数据（[SettingsRowSpec]），先筛再按可见顺序渲染，分隔线由 [SettingsRows] 按
 * **可见行的相对位置**生成 —— 首行不加线、末行不留线，筛完也永远是干净的一张卡。
 *
 * 状态保持：每行用 `key(row.title)` 包一层，筛掉再筛回来时行内 `remember` 的状态
 * 不会串到别的行上（不用 key 的话，筛掉一行会让后面所有行的组合位置整体前移）。
 */
class SettingsRowSpec(
    /** 行的主标题，同时是搜索命中的第一目标，也是 `key()` 的唯一标识（组内不可重名）。 */
    val title: String,
    /** 别名 / 同义词 / 相关词：用户可能敲「深色」「顶栏」「缩略图」而不是行标题本身。 */
    val keys: List<String>,
    /** 行本体 + 它自己的说明文字（说明必须跟着行走，不能留在原地变孤儿）。 */
    val content: @Composable () -> Unit
)

/**
 * 按查询词筛行。三个口径：
 * 1. 空查询 → 全部（不进搜索态）；
 * 2. 命中**分组标题** → 整组返回（搜「数据与存储」仍能一次看完该组，兼容 r595 的老手感）；
 * 3. 否则逐行匹配：行标题或任一别名包含查询词即命中。
 */
fun List<SettingsRowSpec>.matching(query: String, vararg sectionKeys: String): List<SettingsRowSpec> {
    val q = query.trim()
    if (q.isEmpty()) return this
    if (settingsSectionMatches(q, sectionKeys)) return this
    return filter { settingsTitleMatches(it.title, it.keys, q) }
}

/** 单行是否命中（大小写不敏感的子串匹配；中文不需要分词）。纯函数，便于 JVM 单测。 */
fun settingsTitleMatches(title: String, keys: List<String>, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (title.contains(q, ignoreCase = true)) return true
    return keys.any { it.contains(q, ignoreCase = true) }
}

/** 查询词是否命中分组标题/别名（命中则整组显示）。 */
fun settingsSectionMatches(query: String, sectionKeys: Array<out String>): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return sectionKeys.any { it.contains(q, ignoreCase = true) }
}

/**
 * 渲染一个分组里的可见行，并在行间补分隔线（r596）。
 *
 * 分隔线的位置由此处「可见行的相对位置」决定，调用方**不要再手写 [Divider]**，
 * 否则筛掉一行就会留下悬空线。
 */
// 行列表渲染器，由 SettingsGroup 包住，调用方无处传 modifier。
// 两个 suppress 都要：detekt（compose-rules）报 `ModifierMissing`，lint（slack compose-lints）报 `ComposeModifierMissing`。
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
fun SettingsRows(rows: List<SettingsRowSpec>, isDarkTheme: Boolean) {
    rows.forEachIndexed { index, row ->
        key(row.title) {
            if (index > 0) Divider(isDarkTheme)
            row.content()
        }
    }
}
