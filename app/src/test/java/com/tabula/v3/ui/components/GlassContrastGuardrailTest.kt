package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r654 护栏：浅色液态玻璃「白上白」三连踩（r614⑧ outline / r640 Switch+ModeToggle /
 * r641 OutlinedButton 边框）+ r653 LqButton 描边加强的**实色值钉死**。
 *
 * 规律（用户三次实锤）：白系半透明组件（白轨道 / 白描边 / 灰字）会融进白玻璃卡隐形。
 * 这条测试把每一处修好的对比度值钉在源码上——下一手 agent「好心重构」把它们改回
 * 白色/半透明/默认色时，闸直接红，附带头三次事故的坐标。
 *
 * 新增浅色玻璃控件时的自查口径（不变）：关闭态 / 未选中态 / 描边，三处都要实色分离。
 */
class GlassContrastGuardrailTest {

    /**
     * task: guardrail —— [expectedCount] 用于「同一字面量必须在**多个分支**都成立」的钉子。
     *
     * 为什么需要：`uncheckedTrackColor = Color(0xFFE9E9EB)` 在 GlassControls.kt 的两个浅色分支
     * （关玻璃 / 浅色液态玻璃）各写一次。原来的文件级 `contains` 只要有一处还在就绿 ——
     * 把默认走的「浅色液态玻璃」分支改回白 55%，开关照旧白上白（r640 原报障），护栏却看不出来。
     */
    private data class Pin(
        val file: String,
        val needle: String,
        val why: String,
        val expectedCount: Int? = null
    )

    private val pins = listOf(
        // r640（报障⑩）：浅色玻璃 Switch 关闭态——实色浅灰轨道 + 加深边框。
        Pin(
            "com/tabula/v3/ui/components/GlassControls.kt",
            // r975：取值从字面量收进 LqSurfaceTone.SwitchTrackOff（逐位同值 #E9E9EB），
            // 钉子改成守「两个分支都走这档令牌」；值本身由 LqSurfaceToneTest 钉住。
            "uncheckedTrackColor = LqSurfaceTone.SwitchTrackOff",
            "r640：浅色关闭态轨道必须实色浅灰（白 55% 轨道在白玻璃卡上白上白）",
            // 关玻璃分支 + 浅色液态玻璃分支，两处都必须走这一档。
            expectedCount = 2
        ),
        Pin(
            "com/tabula/v3/ui/components/GlassControls.kt",
            // r975：同上，灰蓝收进 LqSurfaceTone.Stroke。
            "uncheckedBorderColor = LqSurfaceTone.Stroke.copy(alpha = 0.55f)",
            "r640：浅色关闭态边框 35%→55% 灰蓝"
        ),
        // r640 同族：ModeToggle 浅色未选中文字——Gray 改更深一档。
        Pin(
            "com/tabula/v3/ui/components/ModeToggle.kt",
            // r976：取值从字面量收进 LqSurfaceTone.MutedLabel（逐位同值 #6C6C70），
            // 钉子改成守「浅色分支走这档令牌」；值本身由 LqSurfaceToneTest 钉住。
            "else LqSurfaceTone.MutedLabel",
            "r640：卡片/图库分段器浅色未选中字必须走 MutedLabel（#6C6C70；Gray 在白 0.72 玻璃上对比不足）"
        ),
        // r653：LqButton 次按钮描边——浅色实色 / 夜间 45% 白。
        Pin(
            "com/tabula/v3/ui/components/LqButton.kt",
            // r976：取值收进 LqSurfaceTone.Stroke（逐位同值 #7C8698）。
            "if (isDark) Color.White.copy(alpha = 0.45f) else LqSurfaceTone.Stroke",
            "r653：次按钮描边浅色必须实色灰蓝（75% 半透明压悬浮玻璃条仍偏淡，用户实锤浅色/夜间都看不清）"
        ),
        // r683：LqButton 次按钮浅色底——白 55% 叠纯白卡隐形（白上白第四次），改实色次级填充。
        Pin(
            "com/tabula/v3/ui/components/LqButton.kt",
            "if (isDark) Color.White.copy(alpha = 0.06f) else LqColor.fillOnCard(false)",
            "r683：次按钮浅色底必须实色 fillOnCard（白 55% 叠纯白卡完全隐形，用户问「清空索引为什么没底色」）"
        ),
        // r757（用户报障）：图库·NAS 独有浏览器「详情」里的自动维护卡两行小字看不清。
        // 原来用 MaterialTheme.colorScheme.onBackground —— 玻璃主题把这一位设成白色，
        // 而这两行画在浅色页面底上（白上白）。改用 LqColor.primaryText 主题 token。
        // task: i18n-18 —— 文案已迁资源，钉子锚点从中文字面量换成 stringResource；
        // 守的仍是同一件事：这两行必须 color = labelColor（r757 的白上白回归会红）。
        Pin(
            "com/liangqing/photos/ui/CollectionPages.kt",
            "Text(stringResource(R.string.i18n_collection_scan_preview), fontSize = LqFont.Caption, color = labelColor",
            "r757：扫描与预览必须用 LqColor.primaryText（onBackground 在玻璃主题下是白色，浅底白上白）"
        ),
        Pin(
            "com/liangqing/photos/ui/CollectionPages.kt",
            "Text(stringResource(R.string.i18n_collection_prune_check), fontSize = LqFont.Caption, color = labelColor",
            "r757：失效条目核对同上"
        ),
        // r825（用户报障）：浅色 + **关玻璃**时，整理范围页顶部四段与「筛选」条的框完全看不见。
        // 根因：这些面直接铺在**页面底**上，而 fillOnCard(浅)=#F2F2F7 与 background(浅)=#F2F2F7 同色。
        // 开玻璃时页面底是渐变（lqScreenBackground）才看得见 ⇒ 只在关玻璃时暴露。
        // 修法：内嵌控件改用 fillStrong（浅 #E5E5EA / 深 #2C2C2E —— 深色与 fillOnCard 同值，观感零变化）。
        Pin(
            "com/tabula/v3/ui/components/AlbumCleanupScopePage.kt",
            "val containerColor = LqColor.fillStrong(isDarkTheme)",
            "r825：模式分段器容器必须 fillStrong（fillOnCard 与浅色页面底同色 ⇒ 关玻璃时框隐形）"
        ),
        Pin(
            // task: split-cleanup-scope ——「筛选」折叠条与其内 chip 已整段拆到同包 CleanupScopeSection.kt。
            // Pin 仍是「一条钉子钉一个文件里的一处字面量」，指到新文件才和拆之前一样严格（拼接会放宽成「任一处有即可」）。
            "com/tabula/v3/ui/components/CleanupScopeSection.kt",
            "val chipBackground = LqColor.fillStrong(isDarkTheme)",
            "r825：「筛选」折叠条与其内 chip 必须 fillStrong（同上）"
        ),
        // r641（报障⑩续）：NasActionStyle SECONDARY 显式描边。
        Pin(
            "com/liangqing/photos/ui/NasActionStyle.kt",
            // r970：取值从字面量收进 LqSurfaceTone.Stroke（逐位同值 #7C8698），
            // 钉子改成守「显式 borderColor + 用那档灰蓝令牌」；值本身由 LqSurfaceToneTest 钉住。
            "borderColor = if (dark) Color.White.copy(alpha = 0.30f) else LqSurfaceTone.Stroke.copy(alpha = 0.75f)",
            "r641：NAS 动作条次按钮必须显式 borderColor（默认 outlineVariant=19% 透明白，浅色玻璃隐形）"
        )
    )

    @Test
    fun `light glass contrast fixes stay pinned`() {
        val problems = mutableListOf<String>()
        pins.forEach { pin ->
            val s = source(pin.file)
            val actual = Regex(Regex.escape(pin.needle)).findAll(s).count()
            val ok = pin.expectedCount?.let { actual == it } ?: (actual > 0)
            if (!ok) {
                val countNote = pin.expectedCount
                    ?.let { "（期望 $it 处，实际 $actual 处）" }
                    ?: ""
                problems.add("${pin.file}\n  缺：${pin.needle}$countNote\n  事故坐标：${pin.why}")
            }
        }
        assertTrue(
            "浅色玻璃对比度护栏触发——别把三连踩修好的实色值改回去：\n" + problems.joinToString("\n"),
            problems.isEmpty()
        )
    }

    private fun source(path: String): String {
        val f = listOf(File("src/main/java/$path"), File("app/src/main/java/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }
}
