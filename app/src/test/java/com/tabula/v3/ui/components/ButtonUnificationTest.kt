package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r654 护栏（用户六项指令⑥「自查 UI 不统一处统一」的钉子）：全 App 的按钮只许走
 * [LqButton] 三档（r650 立规），裸 Material 按钮**存量钉死、只许减不许增**。
 *
 * 背景：r650 迁移只清了设置相关页，实际全库还剩 43 处裸 `Button` / `OutlinedButton` /
 * `TextButton`（弹窗、查看器、批量完成页等）。r654 又发现 5 处漏网 OutlinedButton
 * 的默认描边在浅色玻璃上=19% 透明白（r641 同坑）——这条测试就是防「下一手 agent
 * 再写一枚裸按钮」的闸：任何新文件、任何旧文件里新增一枚，数量对不上就红。
 *
 * 存量豁免要**减**很容易（把某处迁到 LqButton 后，把 ALLOWLIST 里对应计数 -1；
 * 减到 0 就把文件从表里删掉）。要**加**必须有书面理由（注释写清为什么不能用 LqButton）。
 */
class ButtonUnificationTest {

    /** 允许的裸按钮存量：文件名 → (按钮类型 → 数量)。与 2026-11-20 r654 全库扫描一致。 */
    private val allowlist: Map<String, Map<String, Int>> = mapOf(
        // —— 裸 Button（15）——
        "NasDeckScreen.kt" to mapOf("Button" to 0),               // r676：完成本批按钮已删
        "MainActivity.kt" to mapOf("Button" to 1),  // 豁免：权限按钮固定尺寸（r758：原图删除框改 LqConfirmDialog，两个 TextButton 已迁）

        "AlbumCleanupScopePage.kt" to mapOf("Button" to 1),
        "BatchCompletionScreen.kt" to mapOf("Button" to 0),  // r691：两枚迁 LqButton
        "LqConfirmDialog.kt" to mapOf("Button" to 0),             // r691：确认/取消迁 LqButton（弹窗域收编）
        "OnboardingDialog.kt" to mapOf("Button" to 0),  // r691：开始整理迁 LqButton
        "DeckScreenStates.kt" to mapOf("Button" to 0),  // r691：空态动作迁 LqButton
        "DisclaimerScreen.kt" to mapOf("Button" to 0),  // r691：两枚迁 LqButton
        "OnboardingScreen.kt" to mapOf("Button" to 0, "TextButton" to 0),  // r691：两枚迁 LqButton
        "PersonalizationScreen.kt" to mapOf("Button" to 0, "TextButton" to 0),  // r679：跳过/继续迁 LqButton
        "RecycleBinScreen.kt" to mapOf("Button" to 1),  // 豁免：危险语义玻璃 chip 特殊形态（r401）
        "StatisticsScreen.kt" to mapOf("Button" to 0),            // r679：扫描按钮迁 LqButton Primary
        // —— 裸 OutlinedButton：**0**（r793 收掉最后一个例外）——
        "NasSyncScreen.kt" to mapOf(
            // r793（用户拍板「迁到 LqButton」）：SecondaryActionButton 原是全 App 最后一个
            // 绕过 LqButton 的按钮；描边色改由 LqButton 的 `borderColorOverride` 传入，观感不变。
            "OutlinedButton" to 0,
            // 拆分后「备份范围」弹层搬进同包 FolderPicker.kt，那 1 处 TextButton 归到新文件（总数不变）。
            "TextButton" to 0
        ),
        "FolderPicker.kt" to mapOf("TextButton" to 1),  // 「备份范围」弹层右上「确定」的行内文字动作（紧凑形态，r758 口径豁免 LqButton）
        // —— 裸 TextButton 豁免类（r691 盘点）：行内文字动作 / 选择态顶栏 / 撤销条 / AlertDialog 槽位——
        // 这些是紧凑形态（44dp LqButton 会破坏布局），语义上属「文字链接」而非三档按钮。
        "CollectionPages.kt" to mapOf("TextButton" to 2),          // 错误条行内 重试/取消
        "CollectionScreen.kt" to mapOf("TextButton" to 0),        // r750：选择态顶栏迁 LqSelectionTopBar
        "NasDuplicateGroupsScreen.kt" to mapOf("TextButton" to 0),  // r668：三枚组级动作改走 LqButton（Secondary + 语义文字色）
        "QuarantineScreen.kt" to mapOf("TextButton" to 2),        // 撤销条内 撤销
        // r849：视频查看器的两个「关闭」按钮合并进统一的 VideoViewerTopBar（-2、+1）⇒ 3 → 2。
        // task: viewer-split —— 查看器拆文件，这 2 处裸 TextButton 原样跟着代码走，配额对半拆、总数不变：
        // 顶栏「关闭」→ ViewerViewChrome.kt；远端页加载失败「重试」→ RemoteViewerPage.kt。主体归 0。
        "SwipeableViewerOverlay.kt" to mapOf("TextButton" to 0),
        "ViewerViewChrome.kt" to mapOf("TextButton" to 1),   // 视频顶栏「关闭」（原条目之一）
        "RemoteViewerPage.kt" to mapOf("TextButton" to 1),   // 远端图加载失败「重试」（原条目之二）
        "AlbumViewScreen.kt" to mapOf("TextButton" to 0),         // r750：选择态顶栏迁 LqSelectionTopBar
        "DeckGalleryGrid.kt" to mapOf("TextButton" to 2),         // r691：弹层按钮对迁 LqButton；剩选择态顶栏 全选+操作
        "DuplicateListScreen.kt" to mapOf("TextButton" to 0),     // r758：「全部重置」改 LqConfirmDialog，重置/取消迁 LqButton
        "OtherAlbumsScreen.kt" to mapOf("TextButton" to 1),       // 「取出」行内动作（pin 图标+文字）
        "LqSelectionTopBar.kt" to mapOf("TextButton" to 1),       // r750：全选文字动作沿用原 TextButton 形态
    )

    private val buttonRegex = Regex("""\b(Button|OutlinedButton|TextButton|ElevatedButton|FilledTonalButton)\s*\(""")
    private val funDefRegex = Regex("""fun\s+(Button|OutlinedButton|TextButton|ElevatedButton|FilledTonalButton)\s*\(""")
    private val blockCommentRegex = Regex("""/\*[\s\S]*?\*/""")

    private fun scan(): Map<String, Map<String, Int>> {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到 main 源码目录，测试需在 app 模块目录下运行")
        val found = mutableMapOf<String, MutableMap<String, Int>>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            // 先剥掉块注释（KDoc 里的 `OutlinedButton` 举例不算用例），再逐行扫行注释后的代码。
            val body = blockCommentRegex.replace(f.readText(), "")
            body.lines().forEach { raw ->
                val line = raw.substringBefore("//")
                if (line.trimStart().startsWith("import ")) return@forEach
                if (funDefRegex.containsMatchIn(line)) return@forEach
                buttonRegex.findAll(line).forEach { m ->
                    found.getOrPut(f.name) { mutableMapOf() }
                        .merge(m.groupValues[1], 1, Int::plus)
                }
            }
        }
        return found
    }

    @Test
    fun `raw material button counts match the pinned legacy allowlist`() {
        val found = scan()
        val allFiles = (found.keys + allowlist.keys).toSortedSet()
        val problems = mutableListOf<String>()
        allFiles.forEach { file ->
            val types = (found[file].orEmpty().keys + allowlist[file].orEmpty().keys).toSortedSet()
            types.forEach { type ->
                val actual = found[file]?.get(type) ?: 0
                val allowed = allowlist[file]?.get(type) ?: 0
                when {
                    actual > allowed ->
                        problems.add("$file 新增裸 $type（现 $actual 处 / 允许 $allowed 处）—— r650 规矩：新按钮必须走 LqButton；确属例外先把理由写进本测试的 ALLOWLIST")
                    actual < allowed ->
                        problems.add("$file 的裸 $type 已减到 $actual 处（表里还记 $allowed）—— 迁移完成，请把 ALLOWLIST 计数同步减小，让闸保持精确")
                }
            }
        }
        assertTrue(
            "按钮统一护栏触发（r650/r654）:\n" + problems.joinToString("\n"),
            problems.isEmpty()
        )
    }

    @Test
    fun `lq button remains the only sanctioned component with three tones`() {
        val lqButton = source("com/tabula/v3/ui/components/LqButton.kt")
        assertTrue("LqButton 构件本体不得消失", lqButton.contains("fun LqButton("))
        val tones = source("com/tabula/v3/ui/components/LqButtonTone.kt")
        listOf("Primary", "Secondary", "Text").forEach { tone ->
            assertTrue("LqButtonTone 必须保留 $tone 档", tones.contains(tone))
        }
    }

    private fun source(path: String): String {
        val f = listOf(File("src/main/java/$path"), File("app/src/main/java/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }
}
