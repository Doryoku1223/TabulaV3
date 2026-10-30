package com.liangqing.photos.nas

data class NasCapabilities(
    val supportsMove: Boolean,
    val supportsDelete: Boolean,
    val serverAgent: String?
)

interface NasClient {

    suspend fun listDirectory(path: NasPath): DirListing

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
