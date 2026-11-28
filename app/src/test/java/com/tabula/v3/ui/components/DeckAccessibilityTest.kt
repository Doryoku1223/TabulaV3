package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r831 护栏：牌堆的无障碍（TalkBack）动作。
 *
 * 背景：牌堆是**唯一只有手势、没有按钮替代路径**的页面 —— 开 TalkBack 的用户到牌堆完全没法操作。
 * 用户拍板要五个动作：保留 / 隔离 / 打开大图 / 归类到图集 / 撤销上一张；
 * 朗读只报位置（不报文件名，避免泄露拍摄场景）。
 */
class DeckAccessibilityTest {

    private fun source(path: String): String = File("src/main/java/$path").readText()


    /** r903：拆分后代码分散在这 3 个文件，锚点跟着代码走。 */
    private fun deckSource(): String = listOf(
        source("com/tabula/v3/ui/screens/DeckScreen.kt"),
        source("com/tabula/v3/ui/screens/DeckContent.kt"),
        source("com/tabula/v3/ui/screens/DeckArgs.kt"),
    ).joinToString("\n")


    /**
     * r927：牌堆引擎拆成两个文件 —— `CardStack.kt` 只剩入口与参数容器，
     * 手势/渲染本体（顶卡的内容描述与 customActions）在 `SwipeableCardStackContent.kt`。
     * 这里仍把这一整块引擎当一个单位读：探针落在哪个文件都算数，**漏写依旧会红**。
     */
    private fun cardSource(): String = listOf(
        source("com/tabula/v3/ui/components/CardStack.kt"),
        source("com/tabula/v3/ui/components/SwipeableCardStackContent.kt"),
    ).joinToString("\n")

    @Test
    fun `top card exposes position and custom actions`() {
        val s = cardSource()
        // r876：位置播报与 5 个自定义动作都迁进 strings.xml（TalkBack 也要英文）。
        // 断言改为钉资源键 —— 文案本体在 values/strings.xml 里受 i18n 基线管。
        assertTrue(
            "顶卡必须朗读位置（第 N 张，共 M 张）",
            s.contains("R.string.deck_card_position")
        )
        listOf(
            "保留这一张" to "deck_action_keep",
            "隔离这一张" to "deck_action_quarantine",
            "打开大图" to "deck_action_open",
            "归类到图集" to "deck_action_classify",
            "撤销上一张" to "deck_action_undo"
        ).forEach { (label, key) ->
            assertTrue("缺少自定义动作：$label", s.contains("R.string.$key"))
        }
        assertTrue("动作必须挂进 customActions", s.contains("customActions = actions"))
    }

    @Test
    fun `album grid tiles announce position`() {
        // r833：宫格瓦片原来只有图片，TalkBack 只能念「按钮」；补位置朗读，序号只数瓦片（组头不算）。
        // task: guardrail —— 原来把相册页 4 个文件拼成一个大字符串再 contains：探针写在瓦片里、
        // 序号逻辑写在图集页里，拼接后「位置播报真的挂在瓦片上」就测不出来（任一文件出现字符串即绿）。
        // 现在各回各的文件，并把「只数瓦片」绑到序号映射所在的那段代码。
        val tile = source("com/tabula/v3/ui/screens/PhotoGridItem.kt")
        // 注意：源码是 CRLF，别用含 \n 的多行串做 contains（r833 这里踩过）。
        assertTrue("瓦片要挂 semantics", tile.contains(".semantics(mergeDescendants = true)"))
        // r881：瓦片位置播报迁进 strings.xml（gallery_tile_position）⇒ 改钉资源键。
        assertTrue("要报位置", tile.contains("R.string.gallery_tile_position"))

        val view = source("com/tabula/v3/ui/screens/AlbumViewScreen.kt")
        val ordinalAt = view.indexOf("val tileOrdinalByKey = remember(gridCells)")
        assertTrue("找不到序号映射（护栏要跟着改）", ordinalAt >= 0)
        val ordinal = view.substring(ordinalAt, minOf(view.length, ordinalAt + 600))
        assertTrue("序号必须只数瓦片（组头不算）", ordinal.contains("if (cell is GalleryCell.Tile)"))
    }

    @Test
    fun `undo previous really unmarks seen`() {
        // 只回退索引不撤标记 = 那张照片被永久排除，用户以为撤销成功却再也见不到它。
        assertTrue(
            "AppPreferences 必须有 unmarkSeen",
            source("com/tabula/v3/data/preferences/AppPreferences.kt").contains("fun unmarkSeen(imageKey: String)")
        )
        assertTrue(
            "牌堆撤销必须调用 onUndoKeep（撤标记）",
            deckSource().contains("images.getOrNull(prevIndex)?.let { onUndoKeep(it.key) }")
        )
        assertTrue(
            "MainActivity 必须真的写 unmarkSeen",
            source("com/tabula/v3/MainActivity.kt").contains("preferences.unmarkSeen(key)")
        )
    }
}
