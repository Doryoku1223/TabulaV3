package com.liangqing.photos.sync

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r773/r774 护栏：三条「还原/撤销后刷新就没了」的根因修复不许回潮。
 *
 * 根因：还原/撤销把文件 MOVE 回 originPath 后，只失效隔离目录的扫描快照、没失效原目录 ⇒
 * 下轮扫描按旧 mtime 跳过原目录、文件看不见（但没丢）。修复=还原/撤销后失效**原目录**。
 *
 * 另外钉住：牌堆下滑还原后把条目转交隔离区页问「手机上也要恢复吗」；查看器上滑后不关、
 * 靠列表收缩翻下一张（dismissOnTap 闸门）；手机独有匹配补 MediaStore id 兜底。
 */
class NasRestoreInvalidationTest {

    @Test
    fun `undo and restore invalidate the ORIGIN directory snapshot`() {
        // 钉行为：撤销/还原必须同时失效**原目录**。全 app 扫（SourceScan.allAppSources），
        // 逻辑搬到哪个文件都成立；删掉这句话就红。
        val all = SourceScan.allAppSources()
        assertTrue(
            "牌堆撤销必须同时失效 originPath（只失效 quarantinePath = 刷新又消失）",
            all.contains("setOf(move.quarantinePath, move.originPath)")
        )
        assertTrue(
            "隔离区下滑还原必须失效 restorePath 原目录",
            all.contains("setOf(item.primaryNasPath ?: \"\", restorePath)")
        )
        assertTrue(
            "隔离区批量还原必须失效各 originalPath 原目录",
            all.contains("items.map { it.originalPath.value }")
        )
    }

    @Test
    fun `deck restore hands the item to the quarantine page for phone prompt`() {
        // 「牌堆放回后要把条目转交出去问手机恢复」是行为：三条各自只在全 app 出现 1 次，
        // 用全 app 扫既能钉住，又不会因为宿主搬家误报。
        val all = SourceScan.allAppSources()
        assertTrue("下滑还原成功后必须 set pendingDeckRestored", all.contains("pendingDeckRestored = listOf(quarantined)"))
        assertTrue("隔离区页必须消费 pendingDeckRestored 去问手机恢复",
            all.contains("restoreScope.launch { vm.offerPhoneRestore(items) }"))
        assertTrue("QuarantineViewModel 必须有 offerPhoneRestore", all.contains("suspend fun offerPhoneRestore("))
    }

    @Test
    fun `nas viewer keeps open on isolate and gates tap-to-dismiss while undo shows`() {
        // 这里钉的是「这个页面怎么接查看器」+「组件本身的 API」，属于文件级结构，保持钉单文件。
        val pages = SourceScan.sourceOf("com/liangqing/photos/ui/CollectionPages.kt")
        assertTrue("NAS 查看器必须传 dismissOnTap = !receiptUndoable",
            pages.contains("dismissOnTap = !receiptUndoable"))
        val viewer = SourceScan.sourceOf("com/tabula/v3/ui/components/SwipeableViewerOverlay.kt")
        assertTrue("查看器必须有 dismissOnTap 参数", viewer.contains("dismissOnTap: Boolean = true"))
        assertTrue("点按关闭必须受 dismissOnTap 闸门", viewer.contains("&& dismissOnTap"))
    }

    @Test
    fun `phone-only deck matches by MediaStore id as fallback`() {
        // 行为：PHONE_ONLY 匹配必须带 MediaStore id 兜底。全 app 唯一，钉行为不钉文件。
        assertTrue("PHONE_ONLY 匹配必须有 MediaStore id 兜底（否则退化成 DeckItem.Nas、下滑归类被关）",
            SourceScan.allAppSources().contains("mediaStoreIdOf(it) == img.id.toString()"))
    }
}
