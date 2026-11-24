package com.liangqing.photos.nas

data class NasCapabilities(
    val supportsMove: Boolean,
    val supportsDelete: Boolean,
    val serverAgent: String?
)

interface NasClient {

    suspend fun listDirectory(path: NasPath): DirListing

    /**
     * r779（用户实测「撤销/还原后不立即呈现，过一会儿才出现」）：只问**单个路径**的元数据。
     *
     * 为什么要它：`listDirectory` 是 Depth:1，Camera/ 这种大目录单次响应实测 **13.9MB**
     * （见 WebDavNasClient.listDirectory 的注释），拿它来「确认一张照片回来了」等于又扫一遍目录，
     * 用户感知就是「过一会儿才出现」。单文件 PROPFIND Depth:0 只有几百字节，才配叫立即。
     *
     * 默认实现退回父目录列表 —— 测试里的假客户端不用逐个改；真机实现（[WebDavNasClient]）覆写。
     */
    suspend fun stat(path: NasPath): NasItem? {
        val listing = listDirectory(path.parent())
        if (listing !is DirListing.Found) return null
        return listing.entries.firstOrNull { it.path == path }
    }

    suspend fun move(source: NasPath, destination: NasPath): NasOutcome

    /** 删除（隔离区里的"彻底删掉"）。不可恢复，调用方必须先二次确认。 */
    suspend fun delete(path: NasPath): NasOutcome

    /** 逐级创建：父集合不存在时 WebDAV 返回 409，已存在的目录返回 405 视为成功。 */
    suspend fun createCollection(path: NasPath): NasOutcome

    /** 把 path 的每一级都建出来（隔离区的 `YYYY-MM/子路径` 需要）。 */
    suspend fun ensureCollection(path: NasPath): NasOutcome

    /** 能力探测必须打真实共享路径 —— 极空间根路径 `/` 的 Allow 里不含 MOVE/DELETE。 */
    suspend fun capabilities(probePath: NasPath): NasCapabilities

    fun close()
}
