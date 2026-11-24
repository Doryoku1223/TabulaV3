package com.liangqing.photos.cache

import android.content.Context
import androidx.room.ColumnInfo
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
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.liangqing.photos.sync.BacklogReport
import com.liangqing.photos.sync.Identity
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.NasOnlyItem
import com.liangqing.photos.sync.PhoneOnlyItem
import com.liangqing.photos.sync.SizeMismatchItem

/**
 * NAS 四个清单的本地缓存。
 *
 * 为什么要缓存：清单来自一次全库扫描（305 个月份目录 + 手机全库），冷启动时再扫一遍要几十秒，
 * 用户打开 App 只能看到空清单。缓存让上一次的结论**立刻可见**，再在后台刷新对齐。
 *
 * 为什么要独立库：索引库 (`liangqing-index.db`) 存的是基线，加表要写迁移；缓存是**可丢弃**的数据，
 * 单独一个库可以直接 `fallbackToDestructiveMigration` —— 结构变了就重建，绝不因为缓存坏了打不开 App。
 */
@Entity(tableName = "nas_backlog_item")
data class CachedBacklogRow(
    /** 身份键；同一条在四类清单里唯一。 */
    @PrimaryKey val key: String,
    /** NAS_ONLY / PHONE_ONLY / SIZE_MISMATCH / QUARANTINE */
    val kind: String,
    val displayName: String,
    /** NAS 路径，`\n` 分隔（同身份可能有多个副本）。 */
    val nasPaths: String = "",
    /** 手机 URI，`\n` 分隔。 */
    val phoneUris: String = "",
    val relativePaths: String = "",
    val sizeBytes: Long? = null,
    val otherSizeBytes: Long? = null,
    val timeMillis: Long? = null,
    val mediaType: String = "IMAGE",
    /** 隔离区项的原路径（放回时用）。 */
    val restorePath: String = ""
)

/** 一次缓存的元信息：哪个 NAS、什么时候扫的。换了 NAS 或根路径，旧缓存必须作废。 */
@Entity(tableName = "nas_backlog_meta")
data class CachedBacklogMeta(
    @PrimaryKey val scopeKey: String,
    val savedAtMillis: Long,
    val nasTotal: Int,
    val phoneTotal: Int,
    val alignedCount: Int,
    val complete: Boolean
)

/**
 * 一轮扫描的历史报告（spec 198，方案 A）。
 *
 * 为什么值得单独存一行：扫描是"这次看到的世界"，而清单缓存只保留最新一份 ——
 * 用户想知道的是「昨天那次为什么把整批判成熔断」「这周 NAS 上多了 300 项是哪天开始的」，
 * 这些在最新一份结论里全被覆盖掉了。
 *
 * 为什么放在这个库而不是索引库：这里已经有 `scopeKey` 与两侧总数，报告与它们同源。
 *
 * 本库配了 `fallbackToDestructiveMigration`，结构一变就可能连历史一起清掉 ——
 * r199 加目录名单时**显式写了 `MIGRATION_3_4`**，旧行一列不丢。以后再加字段也要照此写迁移，
 * 不能只改实体了事（Room 只在找不到匹配 Migration 时才走破坏性重建）。
 */
@Entity(tableName = "nas_scan_report")
data class NasScanReportRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scopeKey: String,
    val atMillis: Long,
    /** 取值与定性规则见 [com.liangqing.photos.nas.NasScanReport.outcomeOf]。 */
    val outcome: String,
    val nasTotal: Int = 0,
    val phoneTotal: Int = 0,
    val alignedCount: Int = 0,
    val nasOnly: Int = 0,
    val phoneOnly: Int = 0,
    val sizeMismatch: Int = 0,
    val quarantined: Int = 0,
    /** 本轮真去 PROPFIND 的目录数 / 因 mtime 未变被跳过的目录数。 */
    val dirsVisited: Int = 0,
    val dirsPruned: Int = 0,
    /** 扫描里读不出来的条目数（`scanProblems`）。> 0 时这份结论本身不完整。 */
    val problems: Int = 0,
    /** 一行原因：熔断理由、失败异常、或"本轮无需动作"。 */
    val note: String = "",
    /** r199 ⑧：被 mtime 剪掉的目录名单，换行分隔；空串 = 本轮没跳过，或旧记录没存名单。 */
    @ColumnInfo(defaultValue = "") val prunedDirs: String = "",
    /** r199 ⑧：读不出来的条目名单（`scanProblems`），换行分隔。 */
    @ColumnInfo(defaultValue = "") val problemItems: String = ""
)

@Dao
interface NasBacklogCacheDao {

    @Query("SELECT * FROM nas_backlog_item ORDER BY kind, displayName")
    suspend fun items(): List<CachedBacklogRow>

    @Query("SELECT * FROM nas_backlog_meta WHERE scopeKey = :scopeKey LIMIT 1")
    suspend fun meta(scopeKey: String): CachedBacklogMeta?

    @Query("DELETE FROM nas_backlog_item")
    suspend fun clearItems()

    /**
     * r487：只删被判定失效的身份行，不动 meta.savedAtMillis。
     * 不用 [clearItems] + 整份重写：整份重写会把缓存时间刷成"刚刚"，
     * 让 isStale() 误判为新鲜、反而不触发下一轮后台对齐。
     */
    @Query("DELETE FROM nas_backlog_item WHERE key IN (:keys)")
    suspend fun deleteItemsByKeys(keys: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(rows: List<CachedBacklogRow>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMeta(meta: CachedBacklogMeta)

    @Insert
    suspend fun insertReport(row: NasScanReportRow): Long

    @Query("SELECT * FROM nas_scan_report ORDER BY atMillis DESC LIMIT :limit")
    suspend fun reports(limit: Int): List<NasScanReportRow>

    /** 只留最近 [keep] 条：历史是给人看变化的，不是日志仓库。 */
    @Query(
        "DELETE FROM nas_scan_report WHERE id NOT IN " +
            "(SELECT id FROM nas_scan_report ORDER BY atMillis DESC LIMIT :keep)"
    )
    suspend fun trimReports(keep: Int)
}

@Database(
    entities = [
        CachedBacklogRow::class,
        CachedBacklogMeta::class,
        DirSnapshotRow::class,
        DirSnapshotFileRow::class,
        NasScanReportRow::class
    ],
    version = 4,
    exportSchema = false
)
abstract class NasBacklogCacheDatabase : RoomDatabase() {

    abstract fun dao(): NasBacklogCacheDao

    abstract fun snapshotDao(): NasScanSnapshotDao

    companion object {
        /**
         * 3→4（r199 ⑧）：给历史报告加「跳过的目录名单」与「读不出来的项名单」两列。
         *
         * 必须显式写：这个库配了 `fallbackToDestructiveMigration`，没有匹配 Migration 时
         * Room 会把整个库重建 —— 那会连已经积累的扫描历史一起清掉。两列给 NOT NULL DEFAULT ''
         * 是让旧行直接补空串（与实体 `@ColumnInfo(defaultValue = "")` 一致，Room 校验 schema 才不打架）。
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE nas_scan_report ADD COLUMN prunedDirs TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE nas_scan_report ADD COLUMN problemItems TEXT NOT NULL DEFAULT ''")
            }
        }

        fun create(context: Context): NasBacklogCacheDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                NasBacklogCacheDatabase::class.java,
                "liangqing-nas-cache.db"
            )
                // 先挂显式迁移保住历史，再留破坏性重建兜底（只在找不到匹配 Migration 时才触发）。
                .addMigrations(MIGRATION_3_4)
                .fallbackToDestructiveMigration()
                .build()
    }
}

/**
 * 缓存读写。写入是**整表替换**：一次扫描就是一份完整结论，
 * 增量合并会让"这次已经不存在了"的条目永远留在缓存里。
 */
class NasBacklogCacheRepository(
    private val db: NasBacklogCacheDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    /** 缓存有效期：超过就认为"该对齐了"，先展示旧数据、同时触发后台刷新。 */
    val maxAgeMillis: Long = DEFAULT_MAX_AGE_MILLIS

    suspend fun load(scopeKey: String): BacklogReport? {
        val meta = db.dao().meta(scopeKey) ?: return null
        val rows = db.dao().items()
        return CachedBacklogMapper.toReport(rows, meta)
    }

    suspend fun savedAt(scopeKey: String): Long? = db.dao().meta(scopeKey)?.savedAtMillis

    /** 是否该在后台重新对齐一次。没有缓存也算。 */
    suspend fun isStale(scopeKey: String, nowMillis: Long = clock()): Boolean {
        val savedAt = savedAt(scopeKey) ?: return true
        return nowMillis - savedAt > maxAgeMillis
    }

    suspend fun save(scopeKey: String, report: BacklogReport) {
        db.withTransaction {
            db.dao().clearItems()
            db.dao().insertItems(CachedBacklogMapper.toRows(report))
            db.dao().putMeta(
                CachedBacklogMeta(
                    scopeKey = scopeKey,
                    savedAtMillis = clock(),
                    nasTotal = report.nasTotal,
                    phoneTotal = report.phoneTotal,
                    alignedCount = report.alignedCount,
                    // r784（真机实测：冷启动读缓存时 NAS 独有只显示「28455 项」、没有「已熔断」，
                    // 隔离闸门被放开）——`complete` 是 Boolean，装不下"哪种熔断"，原来只把
                    // SCAN_INCOMPLETE 记成不完整，MATCH_RATE_TOO_LOW 被当成完整存下去，回读就变
                    // block=null。这里改成**任何熔断都记不完整**：回读时至少还原成 SCAN_INCOMPLETE，
                    // 闸门保持关闭（原因文字略有差别，但宁可说保守的话，也不许放开闸门）。
                    complete = report.block == null
                )
            )
        }
    }

    suspend fun clear() {
        db.withTransaction {
            db.dao().clearItems()
        }
    }

    /** r487：清理失效条目后同步删缓存行，避免重启 App 又把它们摆出来。 */
    suspend fun removeNasOnly(keys: Set<String>) {
        if (keys.isEmpty()) return
        db.withTransaction { db.dao().deleteItemsByKeys(keys.toList()) }
    }

    /**
     * 记一行扫描历史。
     *
     * 与 [save] 分开是有意的：熔断或失败的那一轮**没有可信清单**可缓存，
     * 但那一轮恰恰最需要留下记录（"为什么昨天整批被熔断"只能从历史里查）。
     */
    suspend fun recordReport(row: NasScanReportRow) {
        db.withTransaction {
            db.dao().insertReport(row)
            db.dao().trimReports(KEEP_REPORTS)
        }
    }

    suspend fun reports(limit: Int = DEFAULT_REPORT_LIMIT): List<NasScanReportRow> = db.dao().reports(limit)

    companion object {
        /** 6 小时：太短会反复扫全库，太长则用户删完东西再打开看到的还是旧的。 */
        const val DEFAULT_MAX_AGE_MILLIS: Long = 6L * 60 * 60 * 1000

        /** 历史留多少条。200 条 ≈ 每天扫两次大半年，再多就没人在看了。 */
        const val KEEP_REPORTS: Int = 200

        /** 一次读多少条上界面；更早的要靠翻页，本轮不做。 */
        const val DEFAULT_REPORT_LIMIT: Int = 120
    }
}

/**
 * 行 ↔ 报告。**纯函数**，单测直接钉：缓存读回来必须与写进去的那份一致，
 * 否则界面上会出现"清单数量对不上"这种最难查的问题。
 */
object CachedBacklogMapper {

    const val KIND_NAS_ONLY = "NAS_ONLY"
    const val KIND_PHONE_ONLY = "PHONE_ONLY"
    const val KIND_SIZE_MISMATCH = "SIZE_MISMATCH"
    const val KIND_QUARANTINE = "QUARANTINE"

    fun toRows(report: BacklogReport): List<CachedBacklogRow> = buildList {
        report.nasOnly.forEach { item ->
            add(
                CachedBacklogRow(
                    key = item.identity.key,
                    kind = KIND_NAS_ONLY,
                    displayName = item.identity.key.substringBeforeLast('@'),
                    nasPaths = item.paths.joinToString("\n"),
                    sizeBytes = item.sizeBytes,
                    timeMillis = item.lastModifiedMillis
                )
            )
        }
        report.phoneOnly.forEach { item ->
            add(
                CachedBacklogRow(
                    key = item.identity.key,
                    kind = KIND_PHONE_ONLY,
                    displayName = item.identity.key.substringBeforeLast('@'),
                    phoneUris = item.uris.joinToString("\n"),
                    relativePaths = item.relativePaths.joinToString("\n"),
                    sizeBytes = null,
                    timeMillis = item.takenAtMillis,
                    mediaType = item.mediaType.name
                )
            )
        }
        report.sizeMismatch.forEach { item ->
            add(
                CachedBacklogRow(
                    key = item.nasIdentity.key,
                    kind = KIND_SIZE_MISMATCH,
                    displayName = item.displayName,
                    nasPaths = item.nasPaths.joinToString("\n"),
                    phoneUris = item.phoneUris.joinToString("\n"),
                    relativePaths = item.phoneRelativePaths.joinToString("\n"),
                    sizeBytes = item.nasSizeBytes,
                    otherSizeBytes = item.phoneSizeBytes,
                    timeMillis = item.timeMillis,
                    mediaType = if (item.isVideo) MediaType.VIDEO.name else MediaType.IMAGE.name
                )
            )
        }
    }

    fun toReport(rows: List<CachedBacklogRow>, meta: CachedBacklogMeta): BacklogReport {
        val nasOnly = rows.filter { it.kind == KIND_NAS_ONLY }.map { row ->
            NasOnlyItem(
                identity = Identity(row.key),
                paths = row.nasPaths.split("\n").filter { it.isNotBlank() },
                sizeBytes = row.sizeBytes,
                lastModifiedMillis = row.timeMillis
            )
        }
        val phoneOnly = rows.filter { it.kind == KIND_PHONE_ONLY }.map { row ->
            PhoneOnlyItem(
                identity = Identity(row.key),
                uris = row.phoneUris.split("\n").filter { it.isNotBlank() },
                relativePaths = row.relativePaths.split("\n").filter { it.isNotBlank() },
                mediaType = runCatching { MediaType.valueOf(row.mediaType) }.getOrElse { MediaType.IMAGE },
                takenAtMillis = row.timeMillis
            )
        }
        val mismatch = rows.filter { it.kind == KIND_SIZE_MISMATCH }.map { row ->
            SizeMismatchItem(
                displayName = row.displayName,
                nasIdentity = Identity(row.key),
                nasPaths = row.nasPaths.split("\n").filter { it.isNotBlank() },
                nasSizeBytes = row.sizeBytes,
                phoneIdentity = Identity(row.key),
                phoneUris = row.phoneUris.split("\n").filter { it.isNotBlank() },
                phoneSizeBytes = row.otherSizeBytes,
                phoneRelativePaths = row.relativePaths.split("\n").filter { it.isNotBlank() },
                isVideo = row.mediaType == MediaType.VIDEO.name,
                timeMillis = row.timeMillis
            )
        }
        return BacklogReport(
            nasOnly = nasOnly,
            phoneOnlyCount = phoneOnly.size,
            phoneOnly = phoneOnly,
            sizeMismatch = mismatch,
            alignedCount = meta.alignedCount,
            phoneTotal = meta.phoneTotal,
            nasTotal = meta.nasTotal,
            block = if (meta.complete) null else com.liangqing.photos.sync.BacklogBlock.SCAN_INCOMPLETE
        )
    }
}
