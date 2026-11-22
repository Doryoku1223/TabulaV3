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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    val sizeBytes: Long,
    /** r676：行级置信度均值（ML Kit Line.confidence，0 = 旧索引尚未回填）。参与排序。 */
    val confidence: Double = 0.0,
    /** r676：全拼（Han-Latin → 无音调小写、去分隔），支持「nihao」式搜索。 */
    val pinyin: String = "",
    /** r676：每音节首字母串，支持「nh」式搜索。 */
    val initials: String = "",
    /** r676：索引口径版本；低于 [INDEX_VERSION] 的行由后台逐步重扫（不清库）。 */
    val indexVersion: Int = 0
) {
    companion object {
        /** 改拼音/置信度口径时 +1，后台会把旧行按预算慢慢重扫。 */
        const val INDEX_VERSION = 2
    }
}

@Dao
interface OcrTextDao {

    @Query("SELECT key FROM ocr_text")
    suspend fun indexedKeys(): List<String>

    /** r557：key + 当时文件大小。文件被编辑/替换后大小变了，就该重跑 OCR。 */
    @Query("SELECT key, sizeBytes, indexVersion FROM ocr_text")
    suspend fun indexedSizes(): List<OcrIndexEntry>

    @Query("SELECT COUNT(*) FROM ocr_text")
    suspend fun count(): Int

    /**
     * 搜索：SQL 侧先过滤，只把命中的 key 捞回来。
     * 不把整张表读进内存——截图几千张、每张几百字，全量 map 没必要。
     */
    /**
     * r676：一个词面的命中（原文 / 全拼 / 首字母三条 OR），带回置信度供排序。
     * @param pattern 已转义并包好 % 的 LIKE 模式。
     */
    @Query(
        "SELECT key, confidence FROM ocr_text " +
            "WHERE text LIKE :pattern ESCAPE '!' " +
            "OR pinyin LIKE :pattern ESCAPE '!' " +
            "OR initials LIKE :pattern ESCAPE '!' LIMIT 2000"
    )
    suspend fun find(pattern: String): List<OcrHitRow>

    @Query("SELECT text FROM ocr_text WHERE key = :key")
    suspend fun textOf(key: String): String?

    /** r690（搜索片段高亮）：按 key 批量取全文（IN 上限对齐 search 的 LIMIT 2000）。 */
    @Query("SELECT key, text FROM ocr_text WHERE key IN (:keys)")
    suspend fun textsFor(keys: Set<String>): List<KeyText>

    data class KeyText(val key: String, val text: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: OcrTextRow)

    @Query("DELETE FROM ocr_text WHERE key = :key")
    suspend fun delete(key: String)

    /** r557：批量删（调用方必须自己分块，SQLite 绑定变量上限 999）。 */
    @Query("DELETE FROM ocr_text WHERE key IN (:keys)")
    suspend fun deleteKeys(keys: List<String>)

    @Query("DELETE FROM ocr_text")
    suspend fun clear()
}

/** r557：索引行的 key 与当时文件大小（清理 / 失效判定用）。 */
data class OcrIndexEntry(
    val key: String,
    val sizeBytes: Long,
    val indexVersion: Int = 0
)

/** r676：搜索命中行（key + 置信度）。 */
data class OcrHitRow(
    val key: String,
    val confidence: Double
)

@Database(entities = [OcrTextRow::class], version = 2, exportSchema = false)
abstract class OcrDatabase : RoomDatabase() {

    abstract fun texts(): OcrTextDao

    companion object {
        const val FILE_NAME = "ocr_index.db"

        fun create(context: Context): OcrDatabase =
            Room.databaseBuilder(context.applicationContext, OcrDatabase::class.java, FILE_NAME)
                // r676：只加列，不清库 —— 旧行 indexVersion=0，会在后台按预算重扫。
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        /** r676：增量迁移（ALTER TABLE ADD COLUMN 是 O(1)，不丢用户已建的索引）。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ocr_text ADD COLUMN confidence REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ocr_text ADD COLUMN pinyin TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ocr_text ADD COLUMN initials TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ocr_text ADD COLUMN indexVersion INTEGER NOT NULL DEFAULT 0")
            }
        }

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

    /** r676：多词 AND —— 每个词都要在原文/拼音/首字母里命中；返回 key → 置信度。 */
    suspend fun search(terms: List<String>): Map<String, Float> {
        val cleaned = terms.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return emptyMap()
        var acc: Map<String, Float>? = null
        for (term in cleaned) {
            val hits = dao.find("%" + escapeLike(term) + "%").associate { it.key to it.confidence.toFloat() }
            acc = if (acc == null) hits else acc.filterKeys { it in hits }
                .mapValues { (k, v) -> maxOf(v, hits[k] ?: 0f) }
            if (acc.isEmpty()) break
        }
        return acc ?: emptyMap()
    }

    suspend fun keysMatching(query: String): Set<String> = search(listOf(query)).keys

    /** r675/r676：LIKE 通配符转义（SQLite 的 ESCAPE 只接受单字符，这里用 '!'）。 */
    private fun escapeLike(q: String): String =
        q.replace("!", "!!").replace("%", "!%").replace("_", "!_")

    suspend fun textOf(key: String): String? = dao.textOf(key)

    /** r690：批量取全文（搜索片段高亮用）。 */
    suspend fun textsFor(keys: Set<String>): Map<String, String> =
        runCatching { dao.textsFor(keys).associate { it.key to it.text } }.getOrDefault(emptyMap())

    suspend fun save(key: String, text: String, sizeBytes: Long, confidence: Double = 0.0) {
        val (pinyin, initials) = PinyinText.of(text)
        dao.upsert(
            OcrTextRow(
                key = key,
                text = text,
                indexedAt = System.currentTimeMillis(),
                sizeBytes = sizeBytes,
                confidence = confidence,
                pinyin = pinyin,
                initials = initials,
                indexVersion = OcrTextRow.INDEX_VERSION
            )
        )
    }

    /** r676：旧口径的行号（大小没变但版本落后）—— 后台重扫用。 */
    suspend fun staleKeys(): Set<String> =
        dao.indexedSizes().filter { it.indexVersion < OcrTextRow.INDEX_VERSION }.mapTo(HashSet()) { it.key }

    suspend fun drop(key: String) = dao.delete(key)

    suspend fun clear() = dao.clear()

    suspend fun indexedKeys(): Set<String> = dao.indexedKeys().toHashSet()

    /** r557：key → 索引时的文件字节数。比对 size 就知道照片有没有被编辑/替换过。 */
    suspend fun indexedSizes(): Map<String, Long> =
        dao.indexedSizes().associate { it.key to it.sizeBytes }

    /**
     * r557：删掉「库里还有、但图库已经没了」的索引行（删照片 / 清理后留下的废弃行）。
     *
     * 分批删：SQLite 一条语句的绑定变量上限是 999，全量一次性 IN 会直接抛异常。
     * 调用方必须先确认 [presentKeys] 是**完整图库**，否则会把没加载出来的相册当成删光。
     *
     * @return 实际删除的条数
     */
    suspend fun pruneMissing(presentKeys: Set<String>): Int {
        val stale = dao.indexedKeys().filterNot { it in presentKeys }
        if (stale.isEmpty()) return 0
        stale.chunked(PRUNE_CHUNK).forEach { dao.deleteKeys(it) }
        return stale.size
    }

    companion object {
        /** SQLite 绑定变量上限 999，留余量取 500。 */
        private const val PRUNE_CHUNK = 500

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
