package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本轮「零决策可达性修复」护栏：撤销条必须能点中、连续操作必须各自重新计时。
 *
 * 明确钉住**没改**的语义：duration 仍是 3000L、超时仍走 onDismiss（= 确认），
 * 避免后来人把「改可达性」误读成「改成不会自动提交」而动到牌堆延迟提交状态机。
 */
class UndoSnackbarFeedbackTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    private fun snackbar() = source("com/tabula/v3/ui/components/UndoSnackbar.kt")
    private fun deck() = source("com/tabula/v3/ui/screens/DeckScreen.kt")

    @Test
    fun `undo target is at least 48dp with button semantics`() {
        val s = snackbar()
        assertTrue("撤销按钮要 ≥48dp 触控目标（原来只有约 28dp 纯文字）",
            s.contains("sizeIn(minWidth = 48.dp, minHeight = 48.dp)"))
        assertTrue("撤销按钮要声明 Role.Button，TalkBack 才知道它是按钮",
            s.contains("role = Role.Button"))
        assertFalse("撤销按钮不该再关掉按压反馈",
            s.contains("indication = null"))
    }

    @Test
    fun `consecutive operations each restart the undo timer`() {
        val s = snackbar()
        assertTrue("UndoSnackbar 要提供 undoToken 参数",
            s.contains("undoToken: Int = 0"))
        assertTrue("计时 LaunchedEffect 的 key 必须含 undoToken，否则连续两次操作第二条窗口≈0",
            s.contains("LaunchedEffect(visible, undoToken)"))

        val d = deck()
        // r605：这两个状态收进 DeckLocalState 后写作 local.undoSequence；带不带前缀都认。
        assertTrue("DeckScreen 必须把令牌传进去",
            Regex("undoToken = (local\\.)?undoSequence").containsMatchIn(d))
        val shows = Regex("(local\\.)?showUndoSnackbar = true").findAll(d).count()
        val bumps = Regex("(local\\.)?undoSequence\\+\\+").findAll(d).count()
        assertEquals("每个显示撤销条的分支都要递增令牌（当前 $shows 处显示 / $bumps 处递增）",
            shows, bumps)
        assertTrue("至少要有一个触发点", shows > 0)
    }

    @Test
    fun `timeout still confirms and duration is untouched`() {
        val s = snackbar()
        assertTrue("本轮不改 3 秒时长", s.contains("duration: Long = 3000L"))
        // r548：组件内改成了 latestDismiss()（rememberUpdatedState 取最新回调），
        // 断言从「字面量 onDismiss()」放宽为「delay(duration) 之后必须调 dismiss」——
        // 守的仍是语义（超时即确认），不是某个局部变量名。
        assertTrue(
            "本轮不改「超时即确认」语义",
            Regex("delay\\(duration\\)[\\s\\S]{0,120}?ismiss\\(\\)").containsMatchIn(s)
        )
        val d = deck()
        assertTrue("牌堆 onDismiss 仍执行确认删除/确认归档",
            d.contains("Snackbar 超时消失 = 用户确认删除") &&
                d.contains("Snackbar 超时消失 = 用户确认归档"))
    }

    @Test
    fun `r513 deck undo bar clears dock and fully covers the counter`() {
        val d = deck()
        assertTrue("撤销条用 74dp：完整盖住「X 张待整理」不露半截，阴影仍在胶囊之上（用户拍板 A）",
            d.contains("Modifier.align(Alignment.BottomCenter).padding(bottom = 74.dp)"))
        assertFalse("别退回 90dp（半盖计数文字）或 50dp（压住胶囊）",
            d.contains("padding(bottom = 90.dp)") || d.contains("padding(bottom = 50.dp)"))
        assertTrue("注释要留下「量条体可见外框而非按钮」的判据，防止再犯",
            d.contains("条体可见外框"))

        val s = snackbar()
        assertFalse("上移量不许写进共享组件 UndoSnackbar.kt，否则会误伤 MainActivity 三页",
            s.contains("padding(bottom = 74.dp)"))

        val main = source("com/tabula/v3/MainActivity.kt")
        val mainCall = main.substringAfter("com.tabula.v3.ui.components.UndoSnackbar(")
            .substringBefore("\n        }")
        assertTrue("MainActivity 的撤销条仍贴底（那三页没有底部胶囊）",
            mainCall.contains("Modifier.align(Alignment.BottomCenter)"))
        assertFalse("MainActivity 的撤销条不许跟着加 bottom padding",
            mainCall.contains("padding(bottom"))
    }
}
