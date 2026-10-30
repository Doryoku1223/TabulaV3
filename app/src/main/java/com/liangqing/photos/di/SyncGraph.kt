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

    fun deletePipeline(context: Context): DeletePipeline {
        val index = repository(context)
        return DeletePipeline(index, index)
    }

    private const val INDEX_FILE_NAME = "liangqing-index.db"
}
