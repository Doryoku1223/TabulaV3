package com.liangqing.photos.index

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.liangqing.photos.sync.MediaType

/**
 * 一行 = 一个 (身份, 路径) 对。复合主键是有意的：身份对应多路径是多副本规则的基础，
 * 用自增主键会让同一重复插入并被重复计数。
 */
@Entity(
    tableName = "nas_entry",
    primaryKeys = ["identityKey", "path"],
    indices = [Index("identityKey"), Index("scanId")]
)
data class NasEntryRow(
    val identityKey: String,
    val path: String,
    val scanId: Long
)

/**
 * 一行 = 手机上的一条媒体。主键含 uri 而非只有 identityKey，
 * 因为同一身份在手机上可能有多份副本（如 DCIM/Camera 与 Pictures/Backup 各一张），
 * 引擎需要把**全部** URI 送进系统回收站。
 */
@Entity(
    tableName = "phone_entry",
    primaryKeys = ["identityKey", "uri"],
    indices = [Index("identityKey")]
)
data class PhoneEntryRow(
    val identityKey: String,
    val uri: String,
    val relativePath: String,
    val mediaType: MediaType,
    val isLocalEntity: Boolean,
    val isTrashed: Boolean,
    val scanId: Long
)

@Entity(tableName = "pending_delete")
data class PendingDeleteRow(
    @PrimaryKey val identityKey: String,
    val source: String,
    val confirmed: Boolean,
    val enqueuedAt: Long
)

@Entity(tableName = "scan_run")
data class ScanRunRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val finishedAt: Long?,
    val complete: Boolean,
    val failedPaths: String
)

class IndexConverters {

    @TypeConverter
    fun mediaTypeToString(value: MediaType): String = value.name

    @TypeConverter
    fun stringToMediaType(value: String): MediaType = MediaType.valueOf(value)
}
