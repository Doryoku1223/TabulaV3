package com.liangqing.photos.vision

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
 * r558：照片场景/物品标签索引。
 *
 * 与 `ocr_index.db`（照片上的文字）分开两个库：两者是**不同的可重建缓存**，
 * 重建周期、体积、识别器都不同，谁坏了都不该牵连另一个（与 NAS 索引分库同一条思路）。
 *
 * 标签本身只能是英文（ML Kit 的默认模型固定 400+ 个英文标签，`ImageLabel.index`
 * 需要自建本地化表）；中文查询由 [VisionQueryMap] 展开成英文候选词再查这里。
 */
@Entity(tableName = "vision_label")
data class VisionLabelRow(
    /** [com.tabula.v3.data.model.ImageFile.key]（uri 基）。 */
    @PrimaryKey val key: String,
    /** 命中的标签，小写、`|` 分隔（如 `river|water|sky`）。搜索按 LIKE 匹配。 */
    val labels: String,
    val indexedAt: Long,
    /** 识别时的文件字节数——文件被替换后大小变了就重跑。 */
    val sizeBytes: Long
)

@Dao
interface VisionLabelDao {

    @Query("SELECT key FROM vision_label")
    suspend fun indexedKeys(): List<String>

    @Query("SELECT key, sizeBytes FROM vision_label")
    suspend fun indexedSizes(): List<VisionIndexEntry>

    @Query("SELECT COUNT(*) FROM vision_label")
    suspend fun count(): Int

    /** 单个标签词命中（调用方把中文展开成多个英文候选词，逐个查）。 */
    @Query("SELECT key FROM vision_label WHERE ('|' || labels || '|') LIKE '%|' || :token || '|%' ESCAPE '!' LIMIT 2000")
    suspend fun keysWithToken(token: String): List<String>

    @Query("SELECT labels FROM vision_label WHERE key = :key")
    suspend fun labelsOf(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: VisionLabelRow)

    @Query("DELETE FROM vision_label WHERE key IN (:keys)")
    suspend fun deleteKeys(keys: List<String>)

    @Query("DELETE FROM vision_label")
    suspend fun clear()
}

/** r558：索引行的 key 与当时文件大小。 */
data class VisionIndexEntry(
    val key: String,
    val sizeBytes: Long
)

@Database(entities = [VisionLabelRow::class], version = 1, exportSchema = false)
abstract class VisionDatabase : RoomDatabase() {

    abstract fun labels(): VisionLabelDao

    companion object {
        const val FILE_NAME = "vision_index.db"

        fun create(context: Context): VisionDatabase =
            Room.databaseBuilder(context.applicationContext, VisionDatabase::class.java, FILE_NAME)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        fun inMemory(context: Context): VisionDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, VisionDatabase::class.java).build()
    }
}

/**
 * 标签仓库：UI 只跟它打交道（写一行 / 查命中 key / 清空）。
 * 单例按进程缓存，避免每次搜索都重新建库。
 */
class VisionIndexRepository private constructor(private val dao: VisionLabelDao) {

    suspend fun indexedCount(): Int = dao.count()

    /**
     * r592：整库已索引的 key 列表。
     *
     * 加这个是为了让**分子与分母同源**：设置页/索引页的分母是「当前图库张数」，
     * 分子若直接取 [indexedCount]（整库行数），库里残留的已删照片行会让百分比超过 100%
     * （实测显示过「场景 109%」）。
     */
    suspend fun indexedKeys(): List<String> = dao.indexedKeys()

    suspend fun indexedSizes(): Map<String, Long> =
        dao.indexedSizes().associate { it.key to it.sizeBytes }

    suspend fun labelsOf(key: String): List<String> =
        dao.labelsOf(key)?.split('|')?.filter { it.isNotBlank() } ?: emptyList()

    /** 用一组英文候选词查命中（中文词先经 [VisionQueryMap] 展开）。 */
    suspend fun keysMatching(tokens: List<String>): Set<String> {
        if (tokens.isEmpty()) return emptySet()
        val hits = HashSet<String>()
        tokens.forEach { token ->
            if (token.isNotBlank()) {
                // r675：按 | 边界命中（以前 car 会命中 cardboard），并转义 LIKE 通配符。
                val escaped = token.lowercase()
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_")
                hits += dao.keysWithToken(escaped)
            }
        }
        return hits
    }

    suspend fun save(key: String, labels: List<String>, sizeBytes: Long) {
        dao.upsert(
            VisionLabelRow(
                key = key,
                labels = labels.joinToString("|") { it.lowercase() },
                indexedAt = System.currentTimeMillis(),
                sizeBytes = sizeBytes
            )
        )
    }

    /** 删掉「库里还有、但图库已经没了」的行；分批删（SQLite 绑定变量上限 999）。 */
    suspend fun pruneMissing(presentKeys: Set<String>): Int {
        val stale = dao.indexedKeys().filterNot { it in presentKeys }
        if (stale.isEmpty()) return 0
        stale.chunked(PRUNE_CHUNK).forEach { dao.deleteKeys(it) }
        return stale.size
    }

    suspend fun clear() = dao.clear()

    companion object {
        private const val PRUNE_CHUNK = 500

        @Volatile
        private var instance: VisionIndexRepository? = null

        fun of(context: Context): VisionIndexRepository =
            instance ?: synchronized(this) {
                instance ?: VisionIndexRepository(VisionDatabase.create(context).labels())
                    .also { instance = it }
            }

        /** 只给单测用：不落盘。 */
        fun forTest(context: Context): VisionIndexRepository =
            VisionIndexRepository(VisionDatabase.inMemory(context).labels())
    }
}
