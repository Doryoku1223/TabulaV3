package com.tabula.v3.data.repository

/**
 * r258：从 [AlbumManager.refreshAlbumsFromSystem] 里抽出来的「哪些元数据条目要恢复成空图集」。
 *
 * MediaStore 只返回**含图片**的 bucket，所以照片删光的图集、以及刚建好还没放东西的图集，
 * 都不在 bucket 列表里 —— 这一步决定它们要不要从元数据补回来。
 */
object AlbumEmptyRecoveryPolicy {

    /**
     * 只补回**用户亲手建的**空图集。
     *
     * 系统 bucket 一旦从 MediaStore 消失（照片删光、文件夹被删），它就不该再出现在图库里：
     * 那种名字多半只是拖动排序时被顺手写进元数据的，恢复出来会顶着伪造的
     * `Pictures/Tabula/` 路径躲过 r178 的「计数 0 就隐藏」，变成删不掉的僵尸瓦片。
     */
    fun recoverable(
        metadata: Collection<AlbumManager.AlbumMetadata>,
        currentBucketNames: Set<String>
    ): List<AlbumManager.AlbumMetadata> =
        metadata.filter { it.isUserCreated && it.name !in currentBucketNames }
}
