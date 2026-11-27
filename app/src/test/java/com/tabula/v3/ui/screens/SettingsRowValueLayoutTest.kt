package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r649 护栏：设置行（[SettingsItem]）的**右值必须自适应宽度、恒定一行**。
 *
 * 用户 2026-11-19 报障原话：「设置页面，很多标题后面的文字被弄成两行了，请恢复，
 * 其实有空间，一行能搞定的。」
 *
 * 根因是 r643 为了防「长值把标题挤成两行」，给右值上了 `fillMaxWidth(0.42f)` ——
 * **强制**占 42% 宽、最多两行。副作用：短值也吃满 42%，稍长一点的值明明整行还有空间
 * 却被折行（实测：设置页 `v0.56.32-liangqing` 折两行、NAS 页 `NAS 多 46 · 手机多 5`
 * 折两行、「抽查 10 组」被挤断）。
 *
 * 修法：宽度随文字走（r783 起上限走 `LqResponsive.rowValueMax()`：窄屏 128 / 常规 200 / 宽屏 240），`maxLines = 1`；标题仍
 * `weight(1f)` + 单行省略，所以值再长也压不垮标题。防回退两件事：
 * ① 右值不许再出现 42% 硬限宽 / 多行；② 「对齐抽查」必须走标准设置行。
 */
class SettingsRowValueLayoutTest {

    private fun source(path: String): String {
        val f = listOf(File("src/main/java/$path"), File("app/src/main/java/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }

    /**
     * r851（P1-02 大文件拆分）：设置页的共享构件搬到了同包的 `SettingsComponents.kt`。
     * 断言口径改成「同目录多文件拼接」——语义仍是「这段内容必须存在」，只是不再绑定具体文件，
     * 以后再搬一块也不用回来改测试。文件还没拆出来时（不存在）自动跳过，不算失败。
     */
    private fun mergedSource(vararg paths: String): String {
        val parts = paths.mapNotNull { path ->
            listOf(File("src/main/java/$path"), File("app/src/main/java/$path"))
                .firstOrNull { it.isFile }?.readText()
        }
        if (parts.isEmpty()) throw AssertionError("找不到 ${paths.joinToString()}，测试需在 app 模块目录下运行")
        return parts.joinToString("\n")
    }

    @Test
    fun `settings item value adapts to content and stays one line`() {
        val s = mergedSource(
            "com/tabula/v3/ui/screens/SettingsScreen.kt",
            "com/tabula/v3/ui/screens/SettingsComponents.kt",
            "com/tabula/v3/ui/screens/VibrationSoundScreen.kt",
            "com/tabula/v3/ui/screens/DisplaySettingsScreen.kt",
            "com/tabula/v3/ui/screens/TagOrganizeScreen.kt", // r854：标签收纳独立成文件
            "com/tabula/v3/ui/screens/ReminderSettingsScreen.kt"
        )
        // 只查代码、不查注释：本轮修复的注释里会复述旧写法 `fillMaxWidth(0.42f)` 作历史说明。
        assertFalse(
            "右值不许再强制占 42% 宽（那会把有空间的值折成两行）",
            s.contains("Modifier.fillMaxWidth(0.42f)")
        )
        assertTrue(
            "右值必须按内容自适应（widthIn 上限兜底）",
            s.contains("Modifier.widthIn(max = com.tabula.v3.ui.components.LqResponsive.rowValueMax())")
        )
        assertFalse(
            "右值不许再允许两行（用户拍板「一行能搞定」）",
            s.contains("maxLines = 2,\n            overflow = TextOverflow.Ellipsis,\n            textAlign = TextAlign.End")
        )
    }

    @Test
    fun `alignment audit row uses the standard settings item`() {
        val s = source("com/liangqing/photos/ui/NasSyncScreen.kt")
        // r649：原来是裸 Row + bodySmall（左边距 84px，其它行 210px，字号也小一号）。
        // r900：「对齐抽查」已迁进资源（nss_audit_title），断言改为钉资源键 ——
        // 语义不变（这一行必须走 SettingsItem 的 title 参数），只是不再依赖中文字面量。
        assertTrue(
            "「对齐抽查」必须走 SettingsItem",
            s.contains("title = stringResource(R.string.nss_audit_title)")
        )
        assertFalse(
            "不许退回裸 Row：Detail(\"对齐抽查\") 是旧实现",
            s.contains("Detail(\"对齐抽查\"")
        )
        // 说明与回执缩进到标题列，和图标块右侧对齐。
        assertTrue(
            "抽查说明必须缩进到标题列（64dp）",
            s.contains("Modifier.padding(start = 64.dp, end = 16.dp, bottom = 12.dp)")
        )
    }
}
