package com.tabula.v3.ui.screens

import java.io.File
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
        assertTrue(
            "必须有品牌判据（认实时胶囊的系统才走媒体通道），不能一律 MediaStyle",
            s.contains("supportsLiveCapsule")
        )
        assertTrue(
            "通用路径必须用 specialUse 前台类型，mediaPlayback 只在媒体通道用",
            s.contains("FOREGROUND_SERVICE_TYPE_SPECIAL_USE")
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
