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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    val sizeBytes: Long,
    /** r676：保留标签的最高置信度（0 = 旧索引待回填）。参与「场景」排序。 */
    val confidence: Double = 0.0,
    /** r676：索引口径版本；低于 [INDEX_VERSION] 的行按预算后台重扫，不清库。 */
    val indexVersion: Int = 0
) {
    companion object {
        const val INDEX_VERSION = 2
    }
}

@Dao
interface VisionLabelDao {

    @Query("SELECT key FROM vision_label")
    suspend fun indexedKeys(): List<String>

    @Query("SELECT key, sizeBytes, indexVersion FROM vision_label")
    suspend fun indexedSizes(): List<VisionIndexEntry>

    @Query("SELECT COUNT(*) FROM vision_label")
    suspend fun count(): Int

    /** 单个标签词命中（调用方把中文展开成多个英文候选词，逐个查）；带置信度供排序。 */
    @Query(
        "SELECT key, confidence FROM vision_label " +
            "WHERE ('|' || labels || '|') LIKE '%|' || :token || '|%' ESCAPE '!' LIMIT 2000"
    )
    suspend fun findToken(token: String): List<VisionHitRow>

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
    val sizeBytes: Long,
    val indexVersion: Int = 0
)

/** r676：场景命中行（key + 置信度）。 */
data class VisionHitRow(
    val key: String,
    val confidence: Double
)

@Database(entities = [VisionLabelRow::class], version = 2, exportSchema = false)
abstract class VisionDatabase : RoomDatabase() {

    abstract fun labels(): VisionLabelDao

    companion object {
        const val FILE_NAME = "vision_index.db"

        fun create(context: Context): VisionDatabase =
            Room.databaseBuilder(context.applicationContext, VisionDatabase::class.java, FILE_NAME)
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        /** r676：只加列，不清库（旧行 indexVersion=0，后台按预算重扫）。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vision_label ADD COLUMN confidence REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE vision_label ADD COLUMN indexVersion INTEGER NOT NULL DEFAULT 0")
            }
        }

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

    /**
     * r676：多词 AND —— 每个词（先展开成英文候选并集）都必须命中；返回 key → 置信度。
     * 单传一组 tokens 时等价于旧 [keysMatching]（一个词面）。
     */
    suspend fun search(terms: List<List<String>>): Map<String, Float> {
        if (terms.isEmpty()) return emptyMap()
        var acc: Map<String, Float>? = null
        for (tokens in terms) {
            val hits = HashSet<String>()
            var confidence = HashMap<String, Float>()
            for (token in tokens.filter { it.isNotBlank() }) {
                val escaped = token.lowercase()
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_")
                dao.findToken(escaped).forEach {
                    hits += it.key
                    confidence[it.key] = maxOf(confidence[it.key] ?: 0f, it.confidence.toFloat())
                }
            }
            acc = if (acc == null) hits.associateWith { confidence[it] ?: 0f }
            else acc.filterKeys { it in hits }.mapValues { (k, v) -> maxOf(v, confidence[k] ?: 0f) }
            if (acc.isEmpty()) break
        }
        return acc ?: emptyMap()
    }

    /** 用一组英文候选词查命中（中文词先经 [VisionQueryMap] 展开）。 */
    suspend fun keysMatching(tokens: List<String>): Set<String> = search(listOf(tokens)).keys

    suspend fun save(key: String, labels: List<String>, sizeBytes: Long, confidence: Double = 0.0) {
        dao.upsert(
            VisionLabelRow(
                key = key,
                labels = labels.joinToString("|") { it.lowercase() },
                indexedAt = System.currentTimeMillis(),
                sizeBytes = sizeBytes,
                confidence = confidence,
                indexVersion = VisionLabelRow.INDEX_VERSION
            )
        )
    }

    /** r676：旧口径的行（大小没变但版本落后）。 */
    suspend fun staleKeys(): Set<String> =
        dao.indexedSizes().filter { it.indexVersion < VisionLabelRow.INDEX_VERSION }.mapTo(HashSet()) { it.key }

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
