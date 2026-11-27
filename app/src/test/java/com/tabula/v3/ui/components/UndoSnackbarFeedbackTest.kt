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
    fun `r742 all undo and receipt pills share one nav-aware bottom anchor`() {
        val s = snackbar()
        // 锚点只定义一次：落点写进共享构件，所有挂载点共用。
        assertTrue("锚点对象必须在 UndoSnackbar.kt 里",
            s.contains("object UndoSnackbarAnchor"))
        // task: bottom-bar —— 74dp 不再是一个裸数字，而是「24 切换器底留白 + 44 切换器 + 6 间隙」；
        // 三个加数全部来自 LqResponsive 的公开常量。
        assertTrue("胶囊底边必须由 LqResponsive 的切换器常量推导",
            s.contains("LqResponsive.DECK_TOGGLE_BOTTOM_PADDING_DP") &&
                s.contains("LqResponsive.DECK_TOGGLE_HEIGHT_DP"))
        assertTrue("统一入口必须是 BoxScope 包装：自己 align + 读真实导航栏 inset",
            s.contains("fun BoxScope.UndoSnackbarBottom(") &&
                s.contains(".align(Alignment.BottomCenter)") &&
                s.contains(".navigationBarsPadding()") &&
                s.contains("UndoSnackbarAnchor.PaddingAboveNavigationBar"))
        assertFalse("不许再回到「离屏幕底写死 74dp」的旧口径",
            s.contains("val BottomInset"))
        assertFalse("wrapper 不许再用写死的 BottomInset",
            s.contains(".padding(bottom = UndoSnackbarAnchor.BottomInset)"))

        // 六个挂载点都必须走统一入口，且不许再各自写位移。
        val deck = deck()
        assertTrue("手机牌堆走统一入口", deck.contains("UndoSnackbarBottom("))
        assertFalse("手机牌堆不许再自己写位移", deck.contains("padding(bottom = 74.dp)"))

        val nas = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue("NAS 牌堆走统一入口", nas.contains("UndoSnackbarBottom("))
        assertFalse("NAS 牌堆不许再自己写位移", nas.contains("padding(bottom = 74.dp)"))

        val main = source("com/tabula/v3/MainActivity.kt")
        assertTrue("手机图集查看器走统一入口（r742 前贴底，正好压住「详情/收藏/分享」那一行）",
            main.contains("import com.tabula.v3.ui.components.UndoSnackbarBottom") &&
                main.contains("UndoSnackbarBottom("))

        val coll = source("com/liangqing/photos/ui/CollectionScreen.kt")
        assertTrue("四清单覆盖槽必须自己给底部对齐（r742 前直接 invoke()，胶囊跑到屏幕顶部）",
            coll.contains(".align(Alignment.BottomCenter)"))
        assertTrue("覆盖槽拿的是裸 UndoSnackbar，必须自己补导航栏 inset（task: bottom-bar）",
            coll.contains("UndoSnackbarAnchor.PaddingAboveNavigationBar") &&
                coll.contains(".navigationBarsPadding()"))
        assertFalse("覆盖槽不许再用旧口径", coll.contains("UndoSnackbarAnchor.BottomInset"))
    }

    /**
     * task: bottom-bar 的反向护栏：旧锚点 `UndoSnackbarAnchor.BottomInset`（离屏幕底 74dp）
     * 在三键导航下会把撤销条整条压进系统栏带 —— 必须**一处消费方都不剩**，防将来有人图省事再加回来。
     */
    @Test
    fun `no legacy fixed 74dp anchor left in main sources`() {
        val offenders = sourceRoot().walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("UndoSnackbarAnchor.BottomInset") }
            .map { it.name }
            .toList()
        assertTrue(
            "旧的写死锚点必须没有消费方，现在还有：$offenders",
            offenders.isEmpty()
        )
    }
}
