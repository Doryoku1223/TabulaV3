package com.tabula.v3.ui.screens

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
 * r591（用户报障「按地理位置筛选，退出宫格再进去就要重新解析」）：
 * 照片坐标的持久缓存。
 *
 * 原来只有「桶 → 地名」有缓存（`lq-place-buckets`），**每张照片的 GPS 坐标没有**，
 * 于是每次进图集都要把整本相册的 EXIF 头重读一遍（2.7 万张 × 64KB 头），
 * 地名反查倒是没重跑 —— 用户体感就是「每次进来都在转」。
 *
 * 存 key + 坐标 + 当时的文件字节数：照片被编辑/替换（size 变了）时这条缓存自动失效，
 * 与文字索引 r557 的判定同一条规矩。
 *
 * 为什么不放进 SharedPreferences：2.7 万条 ≈ 1.5MB XML，每次 apply 都要整份序列化，
 * 冷启动解析也慢；SQLite 按 key 查是索引命中，且与两个索引库同一套「可重建缓存」模型。
 */
@Entity(tableName = "place_coord")
data class PlaceCoordRow(
    /** [com.tabula.v3.data.model.ImageFile.key]。 */
    @PrimaryKey val key: String,
    val latitude: Double,
    val longitude: Double,
    /** 缓存时的文件字节数；照片被替换后 size 变化即判定失效。 */
    val sizeBytes: Long,
    /**
     * r592（用户报障「重新进入浏览器，地点解析还是会重新解析」）：
     * **没有 GPS 的照片也要落一行**。
     *
     * r591 只给「读到了坐标」的照片写缓存，于是绝大多数没有 GPS 的照片（截图、微信图、
     * 后期导出的图）每次进图集都要重新读一遍 64KB 的 EXIF 头才能确认「确实没有」——
     * 2.7 万张里九成是这种，等于缓存几乎没起作用，用户看到的就是「每次进来都在解析」。
     * 现在「确认无坐标」也是一条结论，size 没变就直接跳过 EXIF。
     */
    val hasCoord: Boolean = true
)

@Dao
interface PlaceCoordDao {

    @Query("SELECT * FROM place_coord")
    suspend fun all(): List<PlaceCoordRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<PlaceCoordRow>)

    @Query("SELECT COUNT(*) FROM place_coord")
    suspend fun count(): Int

    @Query("DELETE FROM place_coord WHERE key = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM place_coord")
    suspend fun clear()
}

@Database(entities = [PlaceCoordRow::class], version = 2, exportSchema = false)
abstract class PlaceCoordDatabase : RoomDatabase() {

    abstract fun coords(): PlaceCoordDao

    companion object {
        const val FILE_NAME = "place_index.db"

        fun create(context: Context): PlaceCoordDatabase =
            Room.databaseBuilder(context.applicationContext, PlaceCoordDatabase::class.java, FILE_NAME)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        fun inMemory(context: Context): PlaceCoordDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, PlaceCoordDatabase::class.java).build()
    }
}

/**
 * 坐标缓存的命中判定（纯函数，JVM 可单测）。
 *
 * r592（用户报障「重新进入浏览器，地点解析还是会重新解析」）把这条规则钉成断言：
 * **「确认没有坐标」也是一条有效结论**。只缓存「读到了坐标」的照片时，九成没有 GPS 的
 * 照片（截图/微信图/导出图）每次进图集都要重读 64KB EXIF 头，缓存等于白做。
 */
object PlaceCoordPolicy {

    /** 这条缓存能不能直接采信（key 相同且文件字节数没变）。 */
    fun isCacheHit(row: PlaceCoordRow?, sizeBytes: Long): Boolean =
        row != null && row.sizeBytes == sizeBytes

    /** 采信的缓存里取坐标；hasCoord=false 返回 null（= 确认无坐标，不是「没查过」）。 */
    fun coordOf(row: PlaceCoordRow?): Pair<Double, Double>? =
        row?.takeIf { it.hasCoord }?.let { it.latitude to it.longitude }
}

/**
 * 坐标缓存的读写入口（单例按进程缓存，避免每进一次图集都重建库）。
 *
 * 刻意**不做**「删掉已不在图库的 key」的清理：`PlaceIndexBuilder.build` 的调用方
 * 传的是**当前图集**（子集），按子集判缺失会把别的图集的坐标缓存全删掉 ——
 * 与 r557 文字索引 `PRUNE_MIN_TOTAL` 防的是同一类事故。多出来的行只是几十 KB 的缓存，
 * 留着比误删安全；真要清就整库清（[clear]）。
 */
class PlaceCoordStore private constructor(private val dao: PlaceCoordDao) {

    /** key → (纬度, 经度, 当时字节数)。整表读进内存：2.7 万行，一次几万次哈希查找。 */
    suspend fun all(): Map<String, PlaceCoordRow> = dao.all().associateBy { it.key }

    suspend fun saveAll(rows: List<PlaceCoordRow>) {
        if (rows.isEmpty()) return
        // Room 单条 INSERT 的绑定变量也有上限（每行 4 个变量），分块 500 行写入。
        rows.chunked(500).forEach { dao.upsertAll(it) }
    }

    suspend fun count(): Int = dao.count()

    suspend fun clear() = dao.clear()

    companion object {
        @Volatile
        private var instance: PlaceCoordStore? = null

        fun of(context: Context): PlaceCoordStore =
            instance ?: synchronized(this) {
                instance ?: PlaceCoordStore(
                    PlaceCoordDatabase.create(context).coords()
                ).also { instance = it }
            }

        /** 单测用内存库（不落盘、不串味）。 */
        fun forTest(context: Context): PlaceCoordStore =
            PlaceCoordStore(PlaceCoordDatabase.inMemory(context).coords())
    }
}
