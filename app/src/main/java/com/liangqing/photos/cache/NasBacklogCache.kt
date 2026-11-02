package com.liangqing.photos.cache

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
import androidx.room.withTransaction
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

@Dao
interface NasBacklogCacheDao {

    @Query("SELECT * FROM nas_backlog_item ORDER BY kind, displayName")
    suspend fun items(): List<CachedBacklogRow>

    @Query("SELECT * FROM nas_backlog_meta WHERE scopeKey = :scopeKey LIMIT 1")
    suspend fun meta(scopeKey: String): CachedBacklogMeta?

    @Query("DELETE FROM nas_backlog_item")
    suspend fun clearItems()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(rows: List<CachedBacklogRow>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMeta(meta: CachedBacklogMeta)
}

@Database(
    entities = [
        CachedBacklogRow::class,
        CachedBacklogMeta::class,
        DirSnapshotRow::class,
        DirSnapshotFileRow::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NasBacklogCacheDatabase : RoomDatabase() {

    abstract fun dao(): NasBacklogCacheDao

    abstract fun snapshotDao(): NasScanSnapshotDao

    companion object {
        fun create(context: Context): NasBacklogCacheDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                NasBacklogCacheDatabase::class.java,
                "liangqing-nas-cache.db"
            )
                // 缓存是可丢弃数据：结构升级直接重建，绝不因为缓存问题让 App 打不开。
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
                    complete = report.block != com.liangqing.photos.sync.BacklogBlock.SCAN_INCOMPLETE
                )
            )
        }
    }

    suspend fun clear() {
        db.withTransaction {
            db.dao().clearItems()
        }
    }

    companion object {
        /** 6 小时：太短会反复扫全库，太长则用户删完东西再打开看到的还是旧的。 */
        const val DEFAULT_MAX_AGE_MILLIS: Long = 6L * 60 * 60 * 1000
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
