package com.tabula.v3.data.repository

import com.liangqing.photos.testutil.SourceScan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r925（P1-9）：回到前台时按「媒体代数」判断要不要重载图库。
 *
 * 病根：`allImages` 只在「权限变化 / 显式刷新 / ON_RESUME 且列表为空」重载，
 * 拍完照回来池子非空 ⇒ 不重载 ⇒ 新照片在图库和搜索里都看不到，要杀进程重开。
 */
class MediaLibraryRefreshTest {

    @Test
    fun `首次没有基准，不触发重载`() {
        assertFalse(MediaLibraryRefresh.shouldReload(null, MediaLibraryStamp(42)))
    }

    @Test
    fun `代数没变就不重载`() {
        assertFalse(MediaLibraryRefresh.shouldReload(MediaLibraryStamp(42), MediaLibraryStamp(42)))
    }

    @Test
    fun `新增照片（max id 变大）要重载`() {
        assertTrue(MediaLibraryRefresh.shouldReload(MediaLibraryStamp(42), MediaLibraryStamp(43)))
    }

    @Test
    fun `读失败（null）保持旧值，不触发重载`() {
        assertFalse(MediaLibraryRefresh.shouldReload(MediaLibraryStamp(42), null))
    }

    @Test
    fun `MainActivity 的 resume 分支用代数判断，并在加载成功后落账`() {
        val src = SourceScan.sourceOf("com/tabula/v3/MainActivity.kt")
        assertTrue(
            "回到前台时必须对比媒体代数（否则新照片要重启才出现）",
            src.contains("MediaLibraryRefresh.shouldReload(lastMediaStamp")
        )
        assertTrue(
            "加载成功后要把这次的代数记下来，否则每次 resume 都会重载一次",
            src.contains("stampBeforeLoad?.let { lastMediaStamp = it }")
        )
    }
}
