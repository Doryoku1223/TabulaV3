package com.tabula.v3.ui.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r613 护栏：「整理进度提醒」（原「模拟流体云」）必须保持**全安卓通用**。
 *
 * 用户 2026-11-18 20:4x 的原话：这个功能是针对 OPPO 手机的，但我是小米 14，
 * 请针对小米优化，同时改设置页内容和名字，**不要专门提 ColorOS，做成安卓手机的通用功能**。
 *
 * 改前实测（小米 13 / HyperOS 3.0 / Android 16）：旧实现固定用 MediaSession + MediaStyle，
 * 小米把它当音乐播放器渲染 —— 一张大媒体卡 + `00:00 ──── 00:00` 播放进度条 + 投屏图标。
 * 改法＝按厂商分流：只有认「实时胶囊」的系统走媒体通道，其余走普通通知。
 *
 * 这条测试防三件事：① 名字改回「模拟流体云」；② 说明文案再写厂商专有名词；
 * ③ 通知退回「一律 MediaStyle / 一律 mediaPlayback 前台类型」。
 */
class BatchProgressReminderTest {

    private fun source(path: String): String {
        val f = listOf(File("src/main/java/com/tabula/v3/$path"),
                       File("app/src/main/java/com/tabula/v3/$path"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 $path，测试需在 app 模块目录下运行")
        return f.readText()
    }

    /**
     * r851（P1-02 大文件拆分）：设置页的共享构件搬到了同包的 `SettingsComponents.kt`。
     * 拼接后再断言，语义仍是「这段内容必须存在」，不再绑定具体文件；组件文件尚未拆出时自动跳过。
     */
    private fun mergedSource(vararg paths: String): String {
        val parts = paths.mapNotNull { path ->
            listOf(File("src/main/java/com/tabula/v3/$path"),
                   File("app/src/main/java/com/tabula/v3/$path"))
                .firstOrNull { it.isFile }?.readText()
        }
        if (parts.isEmpty()) throw AssertionError("找不到 ${paths.joinToString()}，测试需在 app 模块目录下运行")
        return parts.joinToString("\n")
    }

    /** 某个字面量在源码里出现的次数（按字面量整体匹配，不受正则元字符影响）。 */
    private fun countOf(src: String, literal: String): Int =
        Regex(Regex.escape(literal)).findAll(src).count()

    /**
     * 从锚点切到**下一个空行**：相当于"取这一小段声明/函数体"。
     * 找不到锚点直接红 —— 与 `substringAfter` 的静默退化相反（见 SourceAnchorSanityTest）。
     */
    private fun blockAfter(src: String, anchor: String): String {
        val start = src.indexOf(anchor)
        assertTrue(
            "找不到锚点 '$anchor'（改名/搬走了？护栏要跟着改，别让它悄悄失效）",
            start >= 0
        )
        val rest = src.substring(start)
        val end = rest.indexOf("\n\n")
        return if (end < 0) rest.take(800) else rest.substring(0, end)
    }

    @Test
    fun `settings row uses generic name and copy`() {
        val s = mergedSource(
            "ui/screens/SettingsScreen.kt",
            "ui/screens/SettingsComponents.kt",
            "ui/screens/VibrationSoundScreen.kt", // r852：设置页拆文件后一并拼接，语义仍是「这段内容必须存在」
            "ui/screens/DisplaySettingsScreen.kt",
            "ui/screens/TagOrganizeScreen.kt", // r854：标签收纳独立成文件
            "ui/screens/ReminderSettingsScreen.kt",
            // r864：索引/备份两组（含「整理进度提醒」）搬进 SettingsRowEnv.kt，拼接后语义不变。
            "ui/screens/SettingsRowEnv.kt"
        )
        // r872：标题迁进 strings.xml 后，源码里不再有中文字面量 —— 改钉资源键 + 中文资源值。
        assertTrue("设置页必须有「整理进度提醒」这一行", s.contains("settings_row_progress_reminder"))
        assertTrue(
            "values/strings.xml 里缺少该行的中文值",
            File("src/main/res/values/strings.xml").takeIf { it.isFile }
                ?.readText()?.contains(">整理进度提醒<") == true
        )
        // 只查「用户可见的功能名」：注释里保留「原名模拟流体云」是历史信息，不算违规。
        assertFalse("行标题不许再叫「模拟流体云」", s.contains("title = \"模拟流体云\""))
        assertFalse("搜索别名不许再挂旧名", s.contains("SettingsRowSpec(\"模拟流体云\""))
        assertFalse(
            "说明文案不许再出现「ColorOS 上呈现为流体云」这类厂商专有描述",
            s.contains("ColorOS 上呈现为流体云")
        )
        assertTrue(
            // r893：说明文案随 SettingsRowEnv.kt 一并进资源（strings_settings_env.xml），
            // 语义不变 —— 仍要求"讲清退出应用后在通知栏显示本批剩余张数"。
            "说明必须讲清行为：退出应用后在通知栏显示本批剩余张数",
            listOf(
                "src/main/res/values/strings_settings_env.xml",
                "app/src/main/res/values/strings_settings_env.xml"
            ).mapNotNull { f -> File(f).takeIf { it.isFile }?.readText() }
                .any { it.contains("通知栏会显示本批还剩多少张") }
        )
    }

    @Test
    fun `service splits by vendor instead of always using media style`() {
        val s = source("service/FluidCloudService.kt")
        // task: guardrail3
        // 不变量：supportsLiveCapsule() 是全文件**唯一**的品牌闸门 —— 1 处定义 + 4 处条件分支。
        // 旧判据只问"文件里有没有这个标识符"，拦不住 r613 原始 bug 的复发形态：
        // 某个分支被改回裸调用（= 所有机型一律走媒体通道，小米上变音乐播放器）。
        // 现在逐行钉形态：含 supportsLiveCapsule() 的行，要么是定义，要么写在 if 条件里。
        val definition = Regex("""private fun supportsLiveCapsule\(\)\s*:\s*Boolean""")
        val gate = Regex("""if \(supportsLiveCapsule\(\)\)\s*\{""")
        val sites = s.lines().filter { it.contains("supportsLiveCapsule()") }
        assertEquals(
            "supportsLiveCapsule() 应恰好 5 处（1 定义 + 4 分流），实际 ${sites.size} 处。" +
                "少一处＝有分支不再按品牌分流；多一处＝又开了新闸门，需要同步这条护栏",
            5,
            sites.size
        )
        assertEquals(
            "supportsLiveCapsule 必须只有一处定义",
            1,
            sites.count { definition.containsMatchIn(it) }
        )
        assertEquals(
            "除定义外 4 处都必须写成 if (supportsLiveCapsule()) { —— 裸调用等于不分品牌",
            4,
            sites.count { gate.containsMatchIn(it) }
        )
        val bare = sites.filterNot { definition.containsMatchIn(it) || gate.containsMatchIn(it) }
        assertTrue(
            "这些 supportsLiveCapsule() 不是条件分流（裸调用 / 存成变量 / 提前求值，" +
                "都会让非胶囊机型吃到媒体通道）:\n" + bare.joinToString("\n") { "  " + it.trim() },
            bare.isEmpty()
        )

        // 前台服务类型必须走同一个闸门：mediaPlayback 只允许出现在这一个分支里。
        val foregroundType = blockAfter(s, "private val foregroundType: Int")
        assertTrue(
            "foregroundType 必须按 supportsLiveCapsule() 分流，不能只看版本号",
            foregroundType.contains("if (supportsLiveCapsule())")
        )
        assertTrue(
            "通用路径必须用 specialUse 前台类型",
            foregroundType.contains("ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE")
        )
        assertEquals(
            "mediaPlayback 前台类型全文件只允许一处（当前 ${countOf(s, "FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK")} 处）—— " +
                "多一处就说明通用路径又挂上了媒体类型",
            1,
            countOf(s, "FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK")
        )
        // MediaStyle 只允许出现在「认实时胶囊」的那一个分支里；多一处就说明有人又在
        // 通用路径上挂了媒体样式（小米会因此把通知渲染成音乐播放器）。
        val mediaStyleUses = Regex("MediaStyle\\(\\)").findAll(s).count()
        assertTrue(
            "MediaStyle() 只应出现在媒体通道分支（当前 $mediaStyleUses 处）",
            mediaStyleUses == 1
        )
    }

    @Test
    fun `manifest declares both foreground service types`() {
        val manifest = listOf(File("src/main/AndroidManifest.xml"),
                              File("app/src/main/AndroidManifest.xml"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 AndroidManifest.xml")
        val s = manifest.readText()
        assertTrue("服务必须同时声明 mediaPlayback|specialUse", s.contains("mediaPlayback|specialUse"))
        assertTrue(
            "specialUse 前台服务必须有 SPECIAL_USE 权限",
            s.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE")
        )
        assertTrue(
            "specialUse 必须写 PROPERTY_SPECIAL_USE_FGS_SUBTYPE 说明用途",
            s.contains("PROPERTY_SPECIAL_USE_FGS_SUBTYPE")
        )
    }
}
