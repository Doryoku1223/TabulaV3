package com.liangqing.photos.index

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction

/**
 * 只存**命中**的条目（实况 / 屏幕录制），不存"扫过但不是"。
 *
 * 一开始是每条媒体写一行，实测 2.8 万项的库光落库就要 **13.9 秒**（整轮 15.6 秒），
 * 而这台机器上命中的是 0 条 —— 那 13.9 秒全花在写"什么都没有"上。
 * 主键用 URI 而不是 MediaStore id：照片表与视频表的 `_ID` 各自自增，同号是常态。
 *
 * 代价：uri 不在表里 = "不是 / 还没扫"，两者不再区分。因为**每轮都全量重探**
 * （探针 1.4 秒，比增量记账更便宜也更不容易错），所以"还没扫"不会长期存在。
 */
@Entity(
    tableName = "media_feature",
    indices = [Index("isLive"), Index("isScreenRecording")]
)
data class MediaFeatureRow(
    @PrimaryKey val uri: String,
    val isLive: Boolean,
    val isScreenRecording: Boolean,
    val scannedAt: Long
)

/** 上一轮扫描的概况，给面板显示"扫了多少、命中多少"用。 */
@Entity(tableName = "scan_meta")
data class ScanMetaRow(
    @PrimaryKey val id: Int = 1,
    val scannedAt: Long,
    val scannedItems: Int,
    val hits: Int
)

/**
 * NAS 侧「内容探针」的结论。
 *
 * 与上面那张 `media_feature` 分开是有意的：
 * - 那张**只存命中**、每轮全量替换，因为本机探针 1.4 秒就能重扫一遍；
 * - 这张存的是**远端测过**的结论（含"测过但不是"），因为一次探测 = 一次 Range 下载，
 *   不记"不是"就会每次浏览都重拉同一批尾部字节。
 * 主键是合成键 `webdav|<scope>|<path>`，不是 MediaStore URI —— NAS 独有项在手机上根本没有副本。
 */
@Entity(tableName = "nas_content_feature")
data class NasContentFeatureRow(
    @PrimaryKey val key: String,
    val isLive: Boolean,
    val probedAt: Long
)

@Dao
interface MediaFeatureDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<MediaFeatureRow>)

    @Query("SELECT * FROM media_feature")
    suspend fun all(): List<MediaFeatureRow>

    @Query("SELECT COUNT(*) FROM media_feature")
    suspend fun count(): Int

    @Query("DELETE FROM media_feature")
    suspend fun clear()

    /** 全量替换：一轮扫描的命中集合就是这一轮的全部真相，旧行必须一起走。 */
    @Transaction
    suspend fun replaceAll(rows: List<MediaFeatureRow>) {
        clear()
        if (rows.isNotEmpty()) upsertAll(rows)
    }

    @Query("SELECT * FROM scan_meta WHERE id = 1")
    suspend fun meta(): ScanMetaRow?

    // ===== NAS 内容探针结论（见 NasContentFeatureRow 的注释：这张要存"测过但不是"）=====

    @Query("SELECT * FROM nas_content_feature")
    suspend fun nasContentAll(): List<NasContentFeatureRow>

    @Query("SELECT * FROM nas_content_feature WHERE `key` = :key LIMIT 1")
    suspend fun nasContent(key: String): NasContentFeatureRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNasContent(rows: List<NasContentFeatureRow>)

    /** 写后读回用：探针的"已入库 N 条"回执，以及排查"报了命中但库里没东西"。 */
    @Query("SELECT COUNT(*) FROM nas_content_feature")
    suspend fun nasContentCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(row: ScanMetaRow)
}

/**
 * 特征缓存单独一个库文件。
 *
 * 不跟 NAS 索引同库是有意的：这张表是**可重建的缓存**，加字段时可以直接删库重扫
 * （[MediaFeatureDatabase] 就是这么做的：版本 2 起走破坏性迁移，版本 3 加了 NAS 内容探针表）；
 * 而 NAS 索引是同步基线，误删一次就要重建基线并触发熔断。
 */
@Database(
    entities = [MediaFeatureRow::class, ScanMetaRow::class, NasContentFeatureRow::class],
    version = 3,
    exportSchema = false
)
abstract class MediaFeatureDatabase : RoomDatabase() {

    abstract fun features(): MediaFeatureDao

    companion object {
        const val FILE_NAME = "media_features.db"

        fun create(context: android.content.Context): MediaFeatureDatabase =
            Room.databaseBuilder(context.applicationContext, MediaFeatureDatabase::class.java, FILE_NAME)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        fun inMemory(context: android.content.Context): MediaFeatureDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, MediaFeatureDatabase::class.java).build()
    }
}
