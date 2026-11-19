package com.liangqing.photos.deck

/**
 * 「图库 → NAS 清单」的一行。
 *
 * 四份清单在这里只是**一个列表入口**：名字、条数、能不能动手。
 * 具体怎么看、怎么勾、怎么批量处理，全部由点进去的那个页面决定 ——
 * 那一页与浏览其它文件夹是同一套（宫格 / 筛选 / 拖选 / 批量条）。
 */
data class NasGalleryRow(
    val kind: DeckListKind,
    val count: Int,
    /** 计数来自缓存、还在后台对齐：界面要写清"数字可能变"。 */
    val fromCache: Boolean = false,
    /** 这份清单现在能不能动手。熔断生效时为 false，但**仍然可以点进去看**。 */
    val actionable: Boolean = true,
    /**
     * 封面。与「系统相册」行同一观感：有图显示图，没有退回图标占位。
     * - [coverLocalUri]：手机侧 content:// URI（手机独有 / 大小不同的手机侧第一张）；
     * - [coverNasPath]：NAS 绝对路径（NAS 独有 / 隔离区的第一条），走 WebDAV 缩略图管线。
     * 两个都为 null 时才显示图标。
     */
    val coverLocalUri: String? = null,
    val coverNasPath: String? = null,
    /**
     * r485：NAS 侧封面**候选链**（按时间从新到旧，最多 [COVER_CANDIDATES] 条）。
     * 缓存清单可能指向已在 NAS 上删/移走的文件（实测 404）——只认一条就会留空白格，
     * 这里给几条备选，组件按序试，取到为止。
     */
    val coverNasPaths: List<String> = emptyList()
) {
    /** 组件真正要试的路径序列：候选链优先，退回单条。 */
    val nasCoverCandidates: List<String>
        get() = coverNasPaths.ifEmpty { listOfNotNull(coverNasPath) }

    companion object {
        const val COVER_CANDIDATES = 4
    }
}

/**
 * 行的构造。**纯函数**，顺序固定为 NAS 独有 → 手机独有 → 大小不同 → 隔离区。
 *
 * @param enabled NAS 总开关关掉时返回 null：整段不出现，而不是四个永远为 0 的入口。
 * @param blocked 本轮积压被熔断（扫描不完整 / 手机侧为空 / 匹配率过低）。
 *
 * r642：多了一行「NAS 重复」——同步设置里的重复报告只有一个展开区（没缩略图、路径挤一行被截断），
 * 用户要求改成图库里的第五个瓦片，点进去与其余清单共用同一套浏览器。它不属于同步差异，
 * 数据源是上次扫描的快照，因此不参与熔断（恒可点）。
 */
object NasGalleryRows {

    fun build(
        enabled: Boolean,
        nasOnly: Int,
        phoneOnly: Int,
        sizeMismatch: Int,
        quarantine: Int,
        fromCache: Boolean = false,
        blocked: Boolean = false,
        /** 各行封面候选：调用方取清单第一条算好传进来，这里不做任何 IO。 */
        nasOnlyCoverPath: String? = null,
        phoneOnlyCoverUri: String? = null,
        sizeMismatchCoverUri: String? = null,
        quarantineCoverPath: String? = null,
        /** r485：封面候选链（按时间从新到旧）。给了就用它，[nasOnlyCoverPath] 退回兜底。 */
        nasOnlyCoverPaths: List<String> = emptyList(),
        quarantineCoverPaths: List<String> = emptyList(),
        /** r642：「NAS 重复」瓦片的冗余副本数与封面（每组留一份，其余才计数）。 */
        duplicateRedundant: Int = 0,
        duplicateCoverPath: String? = null
    ): List<NasGalleryRow>? {
        if (!enabled) return null
        return listOf(
            NasGalleryRow(
                DeckListKind.NAS_ONLY, nasOnly, fromCache, actionable = !blocked,
                coverNasPath = nasOnlyCoverPath,
                coverNasPaths = nasOnlyCoverPaths
            ),
            NasGalleryRow(
                DeckListKind.PHONE_ONLY, phoneOnly, fromCache, actionable = !blocked,
                coverLocalUri = phoneOnlyCoverUri
            ),
            NasGalleryRow(
                DeckListKind.SIZE_MISMATCH, sizeMismatch, fromCache, actionable = !blocked,
                coverLocalUri = sizeMismatchCoverUri
            ),
            // r642：重复副本不是同步差异，也不依赖本轮熔断结论（数据源是上次扫描的快照），
            // 所以恒为可点；有内容就一定能进浏览器逐项看。
            NasGalleryRow(
                DeckListKind.NAS_DUPLICATE, duplicateRedundant,
                coverNasPath = duplicateCoverPath
            ),
            // 隔离区不依赖本轮扫描结论：里面的文件在 NAS 上是真实存在的，随时可以放回。
            NasGalleryRow(
                DeckListKind.QUARANTINE, quarantine,
                coverNasPath = quarantineCoverPath,
                coverNasPaths = quarantineCoverPaths
            )
        )
    }
}
