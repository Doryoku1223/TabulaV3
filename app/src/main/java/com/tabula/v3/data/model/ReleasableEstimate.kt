package com.tabula.v3.data.model

/**
 * r360 / §0.4 #7：统计页「约可释放」的**保守估算**。
 *
 * ⚠️ 本机重复组没有现成的可释放字节数据源（统计页拿不到 DuplicateListScreen 的组），
 * 所以本轮只把「回收站待清理」计入估算；[duplicateWastedBytes] 留作后续接入重复组的扩展口，
 * 默认 0。UI 文案必须写明「估算，仅含回收站」，不许让用户以为已包含重复照片。
 * 负数（脏数据）一律归零，不把异常值演成可释放空间。
 */
object ReleasableEstimate {
    fun of(recycleBinBytes: Long, duplicateWastedBytes: Long = 0L): Long =
        recycleBinBytes.coerceAtLeast(0L) + duplicateWastedBytes.coerceAtLeast(0L)
}
