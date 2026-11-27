package com.liangqing.photos.ui

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r663 源码守卫（与 r487 幽灵条目护栏同一写法）：
 *
 * 用户报障「上滑了照片，照片还在」+「整理范围的分组没起作用，所有照片都进牌堆」。
 * 这两条的正确形态都是**结构**，单测渲染整套 NAS 牌堆成本过高，这里钉住接线：
 * 1. 进 NAS 牌堆必须套整理范围（NasDeckScope）并按批次切分；
 * 2. NAS 条目上滑必须乐观移除 + 失败回滚（不许再"只发请求不动列表"）；
 * 3. 重复页必须进页自动校验、多选态可改保留集、内容不同组走二次确认。
 */
class NasDeckAlignmentTest {

    private fun source(path: String): String = SourceScan.sourceOf(path)

    @Test
    fun `nas deck applies cleanup scope and batches the queue`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue(
            "进 NAS 牌堆必须先套整理范围（时间/类型），否则整份清单一次性进牌堆",
            deck.contains("com.liangqing.photos.deck.NasDeckScope.apply(")
        )
        assertTrue(
            "必须按手机同款每批 N 张切分（当前批 + 剩余队列）",
            deck.contains("allItems.take(batch)") && deck.contains("local.nasDeckQueue = allItems.drop(batch)")
        )
        assertTrue(
            "批完继续时必须从队列取下一批",
            deck.contains("local.nasDeckItems = local.nasDeckQueue.take(batch)")
        )
    }

    @Test
    fun `nas swipe removes optimistically and rolls back on failure`() {
        val nas = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        assertTrue("NAS 上滑必须乐观移除", nas.contains("onRemoveNasItem(media)"))
        assertTrue(
            // r748：失败回滚改成 `if (ok) ... else onRestoreNasItem(...)`，语义仍是「失败按原位插回」
            "处置失败必须按原位置插回（否则就是『上滑了照片还在』）",
            nas.contains("onRestoreNasItem(media, restoreIndex)") &&
                Regex("if \\(outcome\\.ok\\)[\\s\\S]{0,140}?else onRestoreNasItem\\(media, restoreIndex\\)")
                    .containsMatchIn(nas)
        )
        assertTrue(
            "本批处理完必须进完成页（与手机牌堆同一个组件）",
            nas.contains("com.tabula.v3.ui.components.BatchCompletionScreen(")
        )
        assertTrue(
            "r664/r676：滑过最后一张/下滑最后一张必须自动进完成页（黄色按钮已删）",
            nas.contains("if (next > items.lastIndex) onBatchCompletionChange(true)") &&
                !nas.contains("完成本批")
        )
        assertTrue(
            "r664：回滚必须幂等（重复回滚不能把牌堆变多）",
            source("com/tabula/v3/ui/screens/DeckScreen.kt")
                .contains("if (local.nasDeckItems.none { it.key == media.key })")
        )
    }

    @Test
    fun `r665 deck only contains the selected lists and maps per-source disposal`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        org.junit.Assert.assertFalse(
            "r665：牌堆不能再混入手机待整理批（只放所选清单）",
            deck.contains("local.currentBatch.map { com.liangqing.photos.deck.DeckItem.Local(it) }")
        )
        assertTrue(
            "r665：右上角图标必须按当前卡片来源切换 + 带来源徽标",
            deck.contains("trashBadge = if (nasCurrentIsPhone)")
        )
        val disposal = source("com/liangqing/photos/deck/DeckMedia.kt")
        assertTrue("r665：隔离区上滑 = 彻底删除", disposal.contains("DELETE_QUARANTINE"))
        assertTrue(
            "r665：彻底删除必须先二次确认（LqConfirmDialog）",
            source("com/liangqing/photos/ui/NasDeckScreen.kt").contains("pendingQuarantineDelete")
        )
    }

    @Test
    fun `r666 keep excludes next time and quarantine down swipe restores`() {
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue(
            "r666：前进（保留）必须记 seen，下次牌堆不再出现",
            deck.contains("p.onKeep(prev.key)")
        )
        assertTrue(
            "r666：构建 NAS 牌堆时必须过滤 seen（隔离区除外，点击时取最新集合）",
            deck.contains("val seenNow = p.featureArgs.seenKeysProvider()") && deck.contains("media.key in seenNow")
        )
        assertTrue(
            "r666：NAS 清单改单选",
            deck.contains("if (kind in local.selectedNasKinds) emptySet() else setOf(kind)")
        )
        assertTrue(
            "r666：0 字节 NAS 文件不进牌堆（黑卡根因）",
            deck.contains("(media.sizeBytes ?: 0L) <= 0L")
        )
        assertTrue(
            "r666：隔离区下滑 = 放回原位",
            source("com/liangqing/photos/ui/NasDeckScreen.kt")
                .contains("vm.restoreFromDeckQuarantine(media)")
        )
        assertTrue(
            "r666：加载失败的卡片必须写明「无法预览」",
            source("com/liangqing/photos/ui/NasDeckCard.kt").contains("无法预览")
        )
        assertTrue(
            "r667：手机独有的查看器「位置/路径」必须用手机相对目录，不能拿 content:// URI 冒充",
            source("com/liangqing/photos/ui/NasDeckScreen.kt").contains("media.phoneRelativePaths.firstOrNull()")
        )
    }

    @Test
    fun `r668 keep-all takes effect and group actions are framed`() {
        val page = source("com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt")
        assertTrue(
            "r668：整组保留必须真正生效（记录并移出清单）",
            page.contains("vm.keepDuplicateGroups(")
        )
        assertTrue(
            "r668：组卡三个动作要有边框按钮（走 LqButton Secondary，遵守按钮统一护栏）",
            page.contains("com.tabula.v3.ui.components.LqButtonTone.Secondary")
        )
        val store = source("com/tabula/v3/data/repository/DupVerdictStore.kt")
        assertTrue(
            "r668：整组保留需持久化（重启后不再出现）",
            store.contains("fun putKeptGroup(") && store.contains("fun loadKeptGroups(")
        )
        assertTrue(
            "r668：保留可撤销",
            page.contains("vm.clearKeptDuplicateGroups()")
        )
    }

    @Test
    fun `r669 header keeps stats full and reuses settings detail collapsible`() {
        val page = source("com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt")
        assertTrue(
            // r893：整句进资源（中文字面量不再在页面里），语义仍是「组数/副本/可释放同段」——
            // 钉「一次 stringResource 就吃下三段」这个结构，而不是钉字面量。
            "r669/r674：统计行是单个 Text（组数/副本/可释放同段），并进标题下小字",
            Regex("val statsLine = stringResource\\([\\s\\S]{0,160}?R\\.string\\.nas_dup_stats_line")
                .containsMatchIn(page) &&
                Regex("R\\.string\\.nas_dup_stats_line,[\\s\\S]{0,160}?copies,[\\s\\S]{0,80}?releasableText")
                    .containsMatchIn(page) &&
                page.contains("statsLine,")
        )
        assertTrue(
            "r669/r673：详情正文必须复用设置页同款（入口 r673 起改为顶栏 ⓘ 图标）",
            page.contains("com.tabula.v3.ui.components.InfoDetailBody(") &&
                !page.contains("com.tabula.v3.ui.components.InfoDetailTrigger(")
        )

        val button = source("com/tabula/v3/ui/components/LqButton.kt")
        assertTrue(
            "r669：LqButton 必须支持单行硬约束",
            button.contains("singleLine: Boolean") && button.contains("maxLines = if (singleLine) 1")
        )
        assertTrue(
            "r669：组卡三枚按钮必须单行（「整组都不要」不许折成两行）",
            page.contains("singleLine = true") && page.contains("horizontalPadding = 8.dp")
        )
    }

    @Test
    fun `r673 nas duplicate top bar uses icons and long press selection`() {
        val page = source("com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt")
        assertTrue(
            "r673：顶栏刷新按钮删除，刷新改走共享下拉刷新",
            page.contains("com.tabula.v3.ui.components.PullRefreshGrid(") &&
                !page.contains("Icons.Outlined.Refresh")
        )
        assertTrue(
            "r673：顶栏「选择」文字按钮删除，改长按组卡进多选",
            !page.contains("\"选择\"") && !page.contains("\"完成\"") &&
                page.contains("onLongClick = { onLongPressSelect() }") &&
                page.contains("val enterSelectionFor: (Long) -> Unit")
        )
        assertTrue(
            // r893：contentDescription 也进了资源，改钉资源键（语义仍是「点对勾圈 = 查看校验结论并重新校验」）。
            "r673：详情 / 校验结论做成图标（ⓘ + 圆圈对勾，22dp），位于右上角",
            page.contains("Icons.Rounded.Info,") &&
                page.contains("Icons.Rounded.CheckCircle,") &&
                page.contains("R.string.nas_dup_verify_show")
        )
        assertTrue(
            "r674（用户）：「已校验」只在点对勾圈后显示，不再常显",
            page.contains("var showVerifyInfo by remember") &&
                page.contains("if (showVerifyInfo) {") &&
                page.contains("showVerifyInfo = !showVerifyInfo")
        )
        assertTrue(
            // r893：文案已进资源，改钉「走四清单同款 LqSelectionTopBar + 单位是组 + 全选/取消全选成对」。
            "r673：选择态顶栏与四清单一致（已选 N 组 / 全选）",
            page.contains("LqSelectionTopBar(") &&
                page.contains("R.string.nas_dup_unit_group") &&
                page.contains("R.string.nas_dup_select_all") &&
                page.contains("R.string.nas_dup_deselect_all")
        )
    }

    @Test
    fun `r675 nas only maintenance is automatic`() {
        // 「进页自动补扫」是行为：VM 正在拆类，autoScanForBacklogIfNeeded 随时可能搬家 ⇒ 扫全 app。
        val all = SourceScan.allAppSources()
        val page = source("com/liangqing/photos/ui/CollectionPages.kt")
        assertTrue(
            "r675：进页自动补扫（15 分钟 + 仅 Wi-Fi）",
            all.contains("fun autoScanForBacklogIfNeeded(): Boolean") &&
                all.contains("shouldAutoScan(15, lastScanAtMillis")
        )
        assertTrue(
            "r675：扫描收尾后自动核对失效条目",
            page.contains("autoScanStarted = vm.autoScanForBacklogIfNeeded()") &&
                page.contains("vm.pruneMissingNasEntries()")
        )
        assertTrue(
            "r675：两个按钮换成自动维护状态卡",
            page.contains("NasAutoMaintenanceNotice(vm, backlog != null)")
        )
        assertFalse(
            "r675：NAS 独有不再使用缓存态的手动重扫入口",
            page.contains("CacheOnlyNotice(vm, backlog != null)")
        )
    }

    @Test
    fun `r675 video controls clear the recycle action row`() {
        val sheet = source("com/tabula/v3/ui/components/MediaInfoSheet.kt")
        val overlay = source("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        // task: viewer-split —— 查看器拆文件后，「高度实测」留在主体（底部动作行的 onGloballyPositioned），
        // 「传进播放器」随两页进 SwipeableImagePage.kt / RemoteViewerPage.kt ⇒ 两条锚点分别落在原处。
        val pages = source("com/tabula/v3/ui/components/SwipeableImagePage.kt") +
            source("com/tabula/v3/ui/components/RemoteViewerPage.kt")
        assertTrue(
            "r675：控制栏浮在画面上并让开底部操作行，画面不再被控制栏高度压小",
            sheet.contains("controlsBottomInset") &&
                sheet.contains("padding(bottom = controlsBottomInset)") &&
                !sheet.contains("maxHeight - controlsHeight")
        )
        assertTrue(
            "r675：操作行高度实测后传进播放器",
            overlay.contains("bottomActionsHeight = with(density) { it.size.height.toDp() }") &&
                pages.contains("controlsBottomInset = videoActionsInset")
        )
    }

    @Test
    fun `r676 deck completion chrome, receipt contrast and seen`() {
        val nas = source("com/liangqing/photos/ui/NasDeckScreen.kt")
        val deck = source("com/tabula/v3/ui/screens/DeckScreen.kt")
        assertTrue(
            "r676（用户）：完成页不再显示日期顶栏与四个按钮",
            nas.contains("if (!batchDone) topBar()")
        )
        assertTrue(
            "r676（用户）：「完成本批」按钮已删除",
            !nas.contains("完成本批")
        )
        assertTrue(
            "r676（用户）：完成页底部胶囊与手机一致收起",
            deck.contains("!(local.isNasCleanupMode && local.nasBatchDone)")
        )
        // r700（用户报障 5）：手搓回执胶囊废弃，改共享 UndoSnackbar（反色胶囊+内嵌撤销+弹簧动画，
        // 覆盖式浮在「XX 张待整理」上方不跳动）——反色观感由 UndoSnackbar 构件承担。
        assertTrue(
            // r742：入口从 UndoSnackbar 换成 UndoSnackbarBottom（统一底部锚点），
            // 守的语义不变：走共享构件、撤销内嵌、不再手搓胶囊。
            "r700/r742：NAS 回执必须走共享撤销胶囊（撤销功能内嵌，不再手搓胶囊）",
            nas.contains("import com.tabula.v3.ui.components.UndoSnackbarBottom") &&
                nas.contains("UndoSnackbarBottom(") &&
                !nas.contains("TabulaColors.EyeGold, fontSize = LqFont.Caption")
        )
        assertTrue(
            // r748：成功分支里多了「记住撤销位置」，seen 调用仍在同一个分支（语义断言，不钉字面量）
            "r676（用户）：处置成功后补记 seen，下次不再出现",
            Regex("if \\(outcome\\.ok\\) \\{[\\s\\S]{0,160}?onNasDispose\\(item\\)")
                .containsMatchIn(nas) &&
                deck.contains("onNasDispose = { item ->")
        )
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue(
            "r676：大小不同组上滑也必须可隔离（以前被清单校验拒绝）",
            vm.contains("backlogNow?.sizeMismatch?.any { it.nasIdentity.key == item.key }")
        )
    }

    @Test
    fun `r676 notifications open the app`() {
        assertTrue(
            "r676：NAS 两类通知挂 contentIntent",
            source("com/liangqing/photos/nas/NasNotifier.kt")
                .split("setContentIntent(com.tabula.v3.notify.NotificationLauncher.openApp(context))").size >= 3
        )
        assertTrue(
            "r676：补算完成通知挂 contentIntent",
            source("com/liangqing/photos/hash/HashBackfillNotifier.kt")
                .contains("NotificationLauncher.openApp(context)")
        )
        assertTrue(
            "r676：周提醒挂 contentIntent",
            source("com/tabula/v3/notify/WeeklyReminderWorker.kt")
                .contains("NotificationLauncher.openApp(context)")
        )
    }

    @Test
    fun `r676 search index upgraded without wiping`() {
        val ocr = source("com/liangqing/photos/ocr/OcrIndex.kt")
        val vision = source("com/liangqing/photos/vision/VisionIndex.kt")
        assertTrue("置信度列", ocr.contains("val confidence: Double") && vision.contains("val confidence: Double"))
        assertTrue("拼音列", ocr.contains("val pinyin: String") && ocr.contains("val initials: String"))
        assertTrue("增量迁移不清库", ocr.contains("MIGRATION_1_2") && vision.contains("MIGRATION_1_2"))
        assertTrue(
            "旧行按版本后台重扫",
            ocr.contains("fun staleKeys(") && vision.contains("fun staleKeys(") &&
                source("com/liangqing/photos/ocr/OcrIndexer.kt").contains("repository.staleKeys()")
        )
        assertTrue(
            "全库/相册搜索统一走多词 AND + 置信度排序",
            source("com/tabula/v3/ui/screens/PhotoSearchScreen.kt").contains("rankScored(") &&
                source("com/tabula/v3/ui/screens/AlbumViewScreen.kt").contains("SearchQueryText.terms(")
        )
    }

    @Test
    fun `r675 search exposes source filter and safer matching`() {
        val screen = source("com/tabula/v3/ui/screens/PhotoSearchScreen.kt")
        assertTrue(
            "r675：搜索结果底部接共享筛选胶囊，含图片文字/场景两类",
            screen.contains("FilterDock(") &&
                screen.contains("SearchSource.TEXT") && screen.contains("SearchSource.SCENE")
        )
        assertTrue(
            "r675：查询归一化 + 纯 ASCII 单字符不搜",
            screen.contains("normalizeSearchQuery(") && screen.contains("searchQueryLongEnough(")
        )
        assertTrue(
            "r675：OCR LIKE 通配符转义（ESCAPE）",
            source("com/liangqing/photos/ocr/OcrIndex.kt").contains("ESCAPE")
        )
        assertTrue(
            "r675：场景标签按 | 边界命中",
            source("com/liangqing/photos/vision/VisionIndex.kt").contains("('|' || labels || '|')")
        )
    }

    @Test
    fun `cached backlog disposal moves the single file directly`() {
        val vm = source("com/liangqing/photos/app/NasSyncViewModel.kt")
        assertTrue(
            "r664：没有本轮扫描结论时必须走单份直搬（否则缓存态每次上滑都被拒）",
            vm.contains("private suspend fun quarantineNasDirect(")
        )
        assertTrue(
            // task: tri-write —— 摘除收敛成 pruneNasCarriers(keys)（三份载体的唯一写口），
            // 断言仍钉「直搬成功后必须摘清单」这件事；三份都写回由 NasQuarantineCarrierSyncTest 逐份钉。
            "直搬成功必须同步清单/快照/隔离计数（口径与批量隔离一致）",
            vm.contains("pruneNasCarriers(keys)")
        )
    }

    @Test
    fun `duplicate page auto verifies and supports multi keep with differs confirm`() {
        val page = source("com/liangqing/photos/ui/NasDuplicateGroupsScreen.kt")
        assertTrue("进页必须自动校验未校验组", page.contains("vm.autoVerifyUnchecked(groups)"))
        assertTrue(
            "保留集必须可切换（多选态也能改）",
            page.contains("com.liangqing.photos.deck.NasDuplicateKeepPlan.toggle(")
        )
        assertTrue("内容不同的组必须走二次确认", page.contains("differsGroupTarget"))
        assertTrue(
            "校验结论必须由 VM 持久化（进页命中缓存不重跑）",
            // task: step1-dup —— 盘点/校验整块已搬进 NasDuplicateActions，持久化调用跟着搬，
            // 断言改钉新类里的同一个落点（不是放宽，是换文件）。
            // 现在改扫全 app：这个类还会继续拆，钉文件名字只会再红一次。
            SourceScan.allAppSources()
                .contains("verdicts.put(DupVerdictSignature.of(group), verdict)")
        )
    }
}