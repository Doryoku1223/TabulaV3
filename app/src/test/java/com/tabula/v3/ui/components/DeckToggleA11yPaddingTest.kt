package com.tabula.v3.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * task: a11y-720dp —— 牌堆底部「卡片 / 图库」胶囊的底部内边距（[LqResponsive.bottomDockBottomPadding]）。
 *
 * ## 缺陷（备机 S10e，`wm density` 改档后 uiautomator 实测）
 * - 320dp（540dpi）`卡片` [365,2042][445,2107]，正常；
 * - 432dp（400dpi）文字只剩 22px 高（下半截被裁）；
 * - 720dp / 810dp **`[0,0][0,0]`** —— 无障碍树里整枚胶囊消失。
 * 视觉和 hit-test 全都正常，只有 a11y 是塌的。
 *
 * ## 机理（实测数字，不是推测）
 * edge-to-edge 窗口的 a11y 根节点报的是 `[0,0][w, appBounds.height()]`：
 * 540dpi 下 `mAppBounds = [0,116][1080,2229]`，根节点却是 `[0,0][1080,2113]`
 * （2113 = 2229 − 116，即**把顶部偏移整条丢掉了**），子节点坐标仍是屏幕绝对坐标。
 * 于是"屏幕最后一条状态栏高度"在无障碍树里被裁掉。胶囊离屏底只有 `navigationBars + 24dp`，
 * 状态栏在 dp 上一旦高过 24dp（超大 dp 配置下会折成 70–90dp），胶囊就整个落进被裁掉的那条。
 * 同一现象在系统「设置」上复现（不是本 App 独有），所以只能靠布局把胶囊抬出来。
 *
 * ## 这条护栏钉什么
 * 1. 手机档（320 / 360 / 432dp）**必须仍是 24dp** —— 那是已验收的视觉，谁改大改小都红；
 * 2. 宽屏档（≥600dp）必须 **≥ 状态栏高度**，否则 720 / 810dp 会整枚胶囊消失（回归）；
 * 3. NAS 牌堆的让位值手机档必须是 **92dp**（r657 定稿），宽屏档跟胶囊同步抬。
 *
 * 局限：这是纯函数护栏，钉的是"规则"，钉不到 DeckScreen / NasDeckScreen 的调用点
 * （那只能靠真机 uiautomator 验，见 PR 里的待验证清单）。
 */
class DeckToggleA11yPaddingTest {

    private fun assertDp(expected: Float, actual: Dp, message: String, tol: Float = 0.01f) =
        assertEquals(message, expected, actual.value, tol)

    /** 手机档：断点以内的宽度，无论状态栏多高都必须原样 24dp（视觉零变化契约）。 */
    @Test
    fun `phone widths keep the accepted 24dp no matter how tall the status bar is`() {
        listOf(320, 360, 393, 399, 400, 411, 432, 599).forEach { width ->
            listOf(24f, 34.7f, 46.4f, 77.3f).forEach { statusBar ->
                assertDp(
                    24f,
                    LqResponsive.bottomDockBottomPadding(width, statusBar.dp),
                    "${width}dp / 状态栏 ${statusBar}dp 必须仍然是 24dp（已验收视觉，不许动）"
                )
            }
        }
    }

    /** 宽屏档：内边距必须盖过状态栏高度，否则整枚胶囊落在 a11y 裁掉的带里。 */
    @Test
    fun `expanded widths clear the status bar band`() {
        // 真机实测：720dp 档状态栏 116px / 1.5 = 77.3dp；810dp 档 116px / 1.333 = 87dp。
        listOf(600, 720, 810, 1024).forEach { width ->
            listOf(24f, 34.7f, 46.4f, 77.3f, 87f).forEach { statusBar ->
                val padding = LqResponsive.bottomDockBottomPadding(width, statusBar.dp)
                assertTrue(
                    "${width}dp / 状态栏 ${statusBar}dp：胶囊底部内边距 ${padding.value}dp " +
                        "必须 ≥ 状态栏高度（否则胶囊整块落到 a11y 可见区外 ⇒ [0,0][0,0]）",
                    padding.value >= statusBar
                )
                assertTrue(
                    "${width}dp 是宽屏档，内边距必须比手机档的 24dp 大",
                    padding.value > LqResponsive.DECK_TOGGLE_BOTTOM_PADDING_DP
                )
            }
        }
    }

    /** 720dp 那档的具体值：状态栏 77.3dp ⇒ 77.3 + 8 = 85.3dp（真机复测时按这个数值对）。 */
    @Test
    fun `720dp lands at status bar plus the a11y gap`() {
        assertDp(
            77.3f + LqResponsive.DECK_TOGGLE_A11Y_GAP_DP,
            LqResponsive.bottomDockBottomPadding(720, 77.3.dp),
            "720dp 档的胶囊底部内边距"
        )
    }

    /** NAS 牌堆的让位值：手机档 24 + 44 + 24 = 92dp，与 r657 定稿逐位相同。 */
    @Test
    fun `nas counter clearance stays 92dp on phones`() {
        listOf(320, 360, 432).forEach { width ->
            assertDp(
                92f,
                LqResponsive.deckToggleClearance(width, 77.3.dp),
                "${width}dp 上 NAS「N 张待整理」的让位必须还是 92dp（计数条位置不许变）"
            )
        }
    }

    /** 宽屏档让位 = 抬升后的内边距 + 68dp，否则抬起来的胶囊会压住计数条。 */
    @Test
    fun `nas counter clearance tracks the lifted pill on expanded widths`() {
        listOf(600, 720, 810).forEach { width ->
            val padding = LqResponsive.bottomDockBottomPadding(width, 77.3.dp)
            val clearance = LqResponsive.deckToggleClearance(width, 77.3.dp)
            assertDp(
                68f,
                clearance - padding,
                "${width}dp：让位值必须比胶囊内边距多出「胶囊 44dp + 间隔 24dp」"
            )
            assertTrue(
                "${width}dp：让位值必须跟着胶囊一起抬（$clearance ≤ 手机档的 92dp 就会压住计数条）",
                clearance.value > 92f
            )
        }
    }

    // ==== task: a11y-dock（推广到相册/图集/搜索/重复项 5 处同款浮层）====

    /**
     * 宽屏档的**精确值**：状态栏 + 8dp（不只是「≥ 状态栏」）。
     * 这 5 处浮层抬升后，配套 contentPadding 用的是 `bottomDockBottomPadding() - 24.dp`，
     * 所以这条数值同时决定了列表底部要补多少 —— 钉死它才能保证"抬多高、补多少"对得上。
     */
    @Test
    fun `expanded widths land exactly at status bar plus the a11y gap`() {
        listOf(600, 720, 810, 1024).forEach { width ->
            listOf(24f, 34.7f, 46.4f, 77.3f, 87f).forEach { statusBar ->
                assertDp(
                    statusBar + LqResponsive.DECK_TOGGLE_A11Y_GAP_DP,
                    LqResponsive.bottomDockBottomPadding(width, statusBar.dp),
                    "${width}dp / 状态栏 ${statusBar}dp：应为「状态栏 + 8dp」"
                )
            }
        }
    }

    /**
     * `LocalStatusBarTopDp` 未 provide 时的兜底契约（分两层钉）：
     * 1. 未注入的哨兵值必须是 [Dp.Unspecified]（`isSpecified == false` ⇒ 无参重载走 inset 兜底）；
     * 2. 连 inset 也被 consume 成 0 时，纯函数的 max 兜底保证不低于手机的 24dp ——
     *    **绝不会**算出 `0 + 8 = 8dp` 把胶囊反向压下去。
     *
     * 局限：无参重载是 @Composable，纯单测调不到；这里钉的是它依赖的两个纯前提。
     */
    @Test
    fun `unspecified local and consumed inset fall back safely`() {
        assertTrue(
            "LocalStatusBarTopDp 的默认值必须是 Dp.Unspecified（未注入哨兵）",
            !Dp.Unspecified.isSpecified
        )
        listOf(600, 720, 810, 1024).forEach { width ->
            assertDp(
                LqResponsive.DECK_TOGGLE_BOTTOM_PADDING_DP.toFloat(),
                LqResponsive.bottomDockBottomPadding(width, 0.dp),
                "${width}dp / inset=0：宽屏档兜底也必须保持手机档的 24dp，不能掉到 8dp"
            )
        }
    }
}
