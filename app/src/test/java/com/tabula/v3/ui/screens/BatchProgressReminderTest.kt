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
 * 这条测试防四件事：① 名字改回「模拟流体云」；② 说明文案再写厂商专有名词；
 * ③ 通知退回「一律 MediaStyle」；④ 又把它做成前台服务（5 秒窗口会崩，见 docs/TODO.md P2）。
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
    fun `reminder splits by vendor and never uses a foreground service`() {
        val s = source("service/FluidCloudService.kt")
        // task: guardrail3 / notify-not-fgs
        // 不变量一：supportsLiveCapsule() 是全文件**唯一**的品牌闸门 —— 1 处定义 + 2 处条件分支。
        // 旧判据只问"文件里有没有这个标识符"，拦不住 r613 原始 bug 的复发形态：
        // 某个分支被改回裸调用（= 所有机型一律走媒体通道，小米上变音乐播放器）。
        // 现在逐行钉形态：含 supportsLiveCapsule() 的行，要么是定义，要么写在 if 条件里。
        val definition = Regex("""private fun supportsLiveCapsule\(\)\s*:\s*Boolean""")
        val gate = Regex("""if \(supportsLiveCapsule\(\)\)\s*\{""")
        val sites = s.lines().filter { it.contains("supportsLiveCapsule()") }
        assertEquals(
            "supportsLiveCapsule() 应恰好 3 处（1 定义 + 2 分流），实际 ${sites.size} 处。" +
                "少一处＝有分支不再按品牌分流；多一处＝又开了新闸门，需要同步这条护栏",
            3,
            sites.size
        )
        assertEquals(
            "supportsLiveCapsule 必须只有一处定义",
            1,
            sites.count { definition.containsMatchIn(it) }
        )
        assertEquals(
            "除定义外都必须写成 if (supportsLiveCapsule()) { —— 裸调用等于不分品牌",
            2,
            sites.count { gate.containsMatchIn(it) }
        )
        val bare = sites.filterNot { definition.containsMatchIn(it) || gate.containsMatchIn(it) }
        assertTrue(
            "这些 supportsLiveCapsule() 不是条件分流（裸调用 / 存成变量 / 提前求值，" +
                "都会让非胶囊机型吃到媒体通道）:\n" + bare.joinToString("\n") { "  " + it.trim() },
            bare.isEmpty()
        )

        // 不变量二：**不许退回前台服务**（docs/TODO.md P2）。前台身份唯一带来的是
        // 「startForeground 必须在 5 秒内调用」—— 进程被强杀后重建时必撞
        // ForegroundServiceDidNotStartInTimeException 直接崩；普通退后台从没崩过。
        assertTrue("必须是普通通知工具", s.contains("object FluidCloudService"))
        assertFalse("不许再继承 Service", s.contains(": Service()"))
        assertFalse("不许再调 startForeground", s.contains("startForeground("))
        assertFalse("不许再起服务", s.contains("startService("))
        assertFalse("不许再要前台服务类型", s.contains("FOREGROUND_SERVICE"))
        assertTrue("必须真的用 notify() 发通知", s.contains("NotificationManagerCompat.from"))
        assertTrue("必须真的 cancel() 掉提醒", s.contains(".cancel(NOTIFICATION_ID)"))

        // 不变量三：MediaStyle 只允许出现在「认实时胶囊」的那一个分支里；多一处就说明有人又在
        // 通用路径上挂了媒体样式（小米会因此把通知渲染成音乐播放器）。
        val mediaStyleUses = Regex("MediaStyle\\(\\)").findAll(s).count()
        assertTrue(
            "MediaStyle() 只应出现在媒体通道分支（当前 $mediaStyleUses 处）",
            mediaStyleUses == 1
        )
    }

    @Test
    fun `manifest no longer registers a foreground service`() {
        val manifest = listOf(File("src/main/AndroidManifest.xml"),
                              File("app/src/main/AndroidManifest.xml"))
            .firstOrNull { it.isFile }
            ?: throw AssertionError("找不到 AndroidManifest.xml")
        val s = manifest.readText()
        // task: notify-not-fgs —— 前台服务已整个删掉；加回去就会把 5 秒窗口的崩溃带回来。
        assertFalse("不许再把 FluidCloudService 注册成服务", s.contains(".service.FluidCloudService"))
        assertFalse("不该再有 <service> 声明", s.contains("<service"))
        assertFalse(
            "不该再申请 FOREGROUND_SERVICE 权限",
            s.contains("android.permission.FOREGROUND_SERVICE")
        )
        assertFalse(
            "不该再有 specialUse 前台类型说明",
            s.contains("PROPERTY_SPECIAL_USE_FGS_SUBTYPE")
        )
        assertTrue(
            "普通通知仍然要 POST_NOTIFICATIONS",
            s.contains("android.permission.POST_NOTIFICATIONS")
        )
    }
}
