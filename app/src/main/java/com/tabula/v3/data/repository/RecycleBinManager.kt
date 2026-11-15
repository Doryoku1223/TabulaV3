package com.tabula.v3.data.repository

import android.content.Context
import android.net.Uri
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 回收站持久化管理器
 *
 * 将标记删除的图片信息保存到本地文件，
 * 应用重启后仍然可以访问回收站内容。
 */
class RecycleBinManager(private val context: Context) {

    /**
     * 串行化所有读-改-写。此前 add/remove 都是各自 load→modify→save 且无锁，
     * 并发时（恢复一张 + 牌堆同时删一张）后保存的旧快照会把前者已移除的项**写回去**——
     * 用户看到的「恢复过的照片又回到回收站」就是这个竞态。
     */
    private val mutex = Mutex()

    companion object {
        private const val RECYCLE_BIN_FILE = "recycle_bin.json"

        @Volatile
        private var instance: RecycleBinManager? = null

        fun getInstance(context: Context): RecycleBinManager {
            return instance ?: synchronized(this) {
                instance ?: RecycleBinManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }

    private val recycleBinFile: File =
        File(context.filesDir, RECYCLE_BIN_FILE)

    /**
     * 加入回收站。按 URI 键去重：照片与视频是两张表、id 会重号，
     * 用 id 的话"视频入站被当成已存在而静默丢弃"，用户就再也找不回它了。
     */
    suspend fun addToRecycleBin(image: ImageFile) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val currentItems = loadRecycleBin().toMutableList()
            if (currentItems.none { it.key == image.key }) {
                currentItems.add(image.copy(deletedAt = System.currentTimeMillis()))
                saveRecycleBin(currentItems)
            }
        }
    }

    /**
     * 批量加入回收站（一次读-改-写；逐个调用在并发下会互相覆盖）
     */
    suspend fun addAllToRecycleBin(images: List<ImageFile>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val currentItems = loadRecycleBin().toMutableList()
            val now = System.currentTimeMillis()
            images.forEach { image ->
                if (currentItems.none { it.key == image.key }) {
                    currentItems.add(image.copy(deletedAt = now))
                }
            }
            saveRecycleBin(currentItems)
        }
    }

    /**
     * 从回收站移除（恢复或永久删除后调用）
     */
    suspend fun removeFromRecycleBin(image: ImageFile) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val currentItems = loadRecycleBin().toMutableList()
            currentItems.removeAll { it.key == image.key }
            saveRecycleBin(currentItems)
        }
    }

    /**
     * 批量从回收站移除
     */
    suspend fun removeAllFromRecycleBin(images: List<ImageFile>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val keysToRemove = images.map { it.key }.toSet()
            val currentItems = loadRecycleBin().toMutableList()
            currentItems.removeAll { it.key in keysToRemove }
            saveRecycleBin(currentItems)
        }
    }

    /**
     * 清空回收站
     */
    suspend fun clearRecycleBin() = mutex.withLock {
        withContext(Dispatchers.IO) {
            saveRecycleBin(emptyList())
        }
    }

    /**
     * 加载回收站内容
     */
    suspend fun loadRecycleBin(): List<ImageFile> = withContext(Dispatchers.IO) {
        try {
            if (!recycleBinFile.exists()) {
                return@withContext emptyList()
            }

            val jsonString = recycleBinFile.readText()
            if (jsonString.isBlank()) {
                return@withContext emptyList()
            }

            val jsonArray = JSONArray(jsonString)
            val items = mutableListOf<ImageFile>()
            var needsMigration = false

            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val bucket = obj.optString("bucketDisplayName", "")
                val bucketDisplay = bucket.ifBlank { null }
                val savedDeletedAt = obj.optLong("deletedAt", 0L)
                if (savedDeletedAt == 0L) needsMigration = true
                val imageFile = ImageFile(
                    id = obj.getLong("id"),
                    uri = Uri.parse(obj.getString("uri")),
                    displayName = obj.getString("displayName"),
                    dateModified = obj.getLong("dateModified"),
                    size = obj.getLong("size"),
                    width = obj.getInt("width"),
                    height = obj.getInt("height"),
                    bucketDisplayName = bucketDisplay,
                    deletedAt = savedDeletedAt,
                    // 老数据没这个字段，按照片语义读出 —— 与升级前的行为一致，不会凭空把照片当视频
                    isVideo = obj.optBoolean("isVideo", false)
                )
                items.add(imageFile)
            }

            // 迁移旧数据：为缺少 deletedAt 的条目按插入顺序分配时间戳
            if (needsMigration) {
                val migrated = items.mapIndexed { index, image ->
                    if (image.deletedAt == 0L) {
                        // 用递增序号保持原始插入顺序，确保小于任何真实时间戳
                        image.copy(deletedAt = (index + 1).toLong())
                    } else {
                        image
                    }
                }
                saveRecycleBin(migrated)
                return@withContext migrated
            }

            items
        } catch (e: Exception) {
            android.util.Log.w("RecycleBinManager", "回收站记账读写失败: ${e.message}")
            emptyList()
        }
    }

    /**
     * 保存回收站内容
     */
    private fun saveRecycleBin(items: List<ImageFile>) {
        try {
            val jsonArray = JSONArray()
            items.forEach { image ->
                val obj = JSONObject().apply {
                    put("id", image.id)
                    put("uri", image.uri.toString())
                    put("displayName", image.displayName)
                    put("dateModified", image.dateModified)
                    put("size", image.size)
                    put("width", image.width)
                    put("height", image.height)
                    put("bucketDisplayName", image.bucketDisplayName ?: "")
                    put("deletedAt", image.deletedAt)
                    // 不存这个字段，重启后回收站里的视频会被当成照片：还原与彻底删除都会打到错的那张表
                    put("isVideo", image.isVideo)
                }
                jsonArray.put(obj)
            }
            recycleBinFile.writeText(jsonArray.toString())
        } catch (e: Exception) {
            android.util.Log.w("RecycleBinManager", "回收站记账读写失败: ${e.message}")
        }
    }

    /**
     * 获取回收站数量
     */
    suspend fun getRecycleBinCount(): Int = withContext(Dispatchers.IO) {
        loadRecycleBin().size
    }
}
