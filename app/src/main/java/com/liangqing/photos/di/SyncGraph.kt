package com.liangqing.photos.di

import android.content.Context
import com.liangqing.photos.index.LiangQingDatabase
import com.liangqing.photos.index.MediaIndexRepository
import com.liangqing.photos.sync.DeletePipeline

object SyncGraph {

    @Volatile
    private var repository: MediaIndexRepository? = null

    fun repository(context: Context): MediaIndexRepository =
        repository ?: synchronized(this) {
            repository ?: MediaIndexRepository(
                LiangQingDatabase.create(context.applicationContext, INDEX_FILE_NAME)
            ).also { repository = it }
        }

    @Volatile
    private var backlogCacheDb: com.liangqing.photos.cache.NasBacklogCacheDatabase? = null

    /** 四个 NAS 清单的本地缓存。独立库：缓存坏了就重建，绝不影响基线。 */
    fun backlogCache(context: Context): com.liangqing.photos.cache.NasBacklogCacheDatabase =
        backlogCacheDb ?: synchronized(this) {
            backlogCacheDb ?: com.liangqing.photos.cache.NasBacklogCacheDatabase
                .create(context.applicationContext)
                .also { backlogCacheDb = it }
        }

    fun deletePipeline(context: Context): DeletePipeline {
        val index = repository(context)
        return DeletePipeline(index, index)
    }

    private const val INDEX_FILE_NAME = "liangqing-index.db"
}
