package com.liangqing.photos.ocr

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * r544：截图文字索引（OCR）。
 *
 * 为什么单独一个库文件：这是**可重建的缓存**（删了重扫就行），
 * 跟 NAS 索引（同步基线，误删会触发熔断）以及特征缓存（另一份可重建缓存）都分开，
 * 谁坏了都不牵连别人。
 */
@Entity(tableName = "ocr_text")
data class OcrTextRow(
    /** [com.tabula.v3.data.model.ImageFile.key]（uri 基，照片/视频不会撞号）。 */
    @PrimaryKey val key: String,
    /** 识别出的整段文字（换行保留；搜索按 contains 匹配）。 */
    val text: String,
    val indexedAt: Long,
    /** 索引时的文件字节数——文件被替换后大小变化即可判定需要重建。 */
    val sizeBytes: Long
)

@Dao
interface OcrTextDao {

    @Query("SELECT key FROM ocr_text")
    suspend fun indexedKeys(): List<String>

    @Query("SELECT COUNT(*) FROM ocr_text")
    suspend fun count(): Int

    /**
     * 搜索：SQL 侧先过滤，只把命中的 key 捞回来。
     * 不把整张表读进内存——截图几千张、每张几百字，全量 map 没必要。
     */
    @Query("SELECT key FROM ocr_text WHERE text LIKE '%' || :query || '%'")
    suspend fun keysMatching(query: String): List<String>

    @Query("SELECT text FROM ocr_text WHERE key = :key")
    suspend fun textOf(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: OcrTextRow)

    @Query("DELETE FROM ocr_text WHERE key = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM ocr_text")
    suspend fun clear()
}

@Database(entities = [OcrTextRow::class], version = 1, exportSchema = false)
abstract class OcrDatabase : RoomDatabase() {

    abstract fun texts(): OcrTextDao

    companion object {
        const val FILE_NAME = "ocr_index.db"

        fun create(context: Context): OcrDatabase =
            Room.databaseBuilder(context.applicationContext, OcrDatabase::class.java, FILE_NAME)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        fun inMemory(context: Context): OcrDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, OcrDatabase::class.java).build()
    }
}

/**
 * 索引仓库：UI 只跟它打交道（读命中 key / 写一行 / 清空）。
 * 单例按进程缓存，避免每次搜索都重新建库。
 */
class OcrIndexRepository private constructor(private val dao: OcrTextDao) {

    suspend fun indexedCount(): Int = dao.count()

    suspend fun keysMatching(query: String): Set<String> {
        val q = query.trim()
        if (q.isEmpty()) return emptySet()
        return dao.keysMatching(q).toHashSet()
    }

    suspend fun textOf(key: String): String? = dao.textOf(key)

    suspend fun save(key: String, text: String, sizeBytes: Long) {
        dao.upsert(OcrTextRow(key, text, System.currentTimeMillis(), sizeBytes))
    }

    suspend fun drop(key: String) = dao.delete(key)

    suspend fun clear() = dao.clear()

    suspend fun indexedKeys(): Set<String> = dao.indexedKeys().toHashSet()

    companion object {
        @Volatile
        private var instance: OcrIndexRepository? = null

        fun of(context: Context): OcrIndexRepository =
            instance ?: synchronized(this) {
                instance ?: OcrIndexRepository(OcrDatabase.create(context).texts()).also { instance = it }
            }

        /** 只给单测用：不落盘。 */
        fun forTest(context: Context): OcrIndexRepository =
            OcrIndexRepository(OcrDatabase.inMemory(context).texts())
    }
}
