package com.liangqing.photos.index

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverters

@Dao
@TypeConverters(IndexConverters::class)
interface NasEntryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<NasEntryRow>)

    @Query("SELECT * FROM nas_entry")
    suspend fun all(): List<NasEntryRow>

    /** 基线提交是全量替换：同一轮里可能用同一个 scanId 连续提交多次，按扫描号删会漏掉本轮的旧行。 */
    @Query("DELETE FROM nas_entry")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM nas_entry")
    suspend fun count(): Int
}

@Dao
@TypeConverters(IndexConverters::class)
interface PhoneEntryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<PhoneEntryRow>)

    @Query("SELECT * FROM phone_entry")
    suspend fun all(): List<PhoneEntryRow>

    @Query("SELECT * FROM phone_entry WHERE uri IN (:uris)")
    suspend fun forUris(uris: List<String>): List<PhoneEntryRow>

    @Query("DELETE FROM phone_entry")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM phone_entry")
    suspend fun count(): Int
}

@Dao
interface PendingDeleteDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(row: PendingDeleteRow)

    @Query("SELECT * FROM pending_delete")
    suspend fun all(): List<PendingDeleteRow>

    @Query("SELECT * FROM pending_delete WHERE confirmed = 0")
    suspend fun allUnconfirmed(): List<PendingDeleteRow>

    @Query("UPDATE pending_delete SET confirmed = 1 WHERE identityKey = :identityKey")
    suspend fun markConfirmed(identityKey: String)

    @Query("DELETE FROM pending_delete WHERE identityKey = :identityKey")
    suspend fun remove(identityKey: String)
}

@Dao
interface ScanRunDao {

    @Insert
    suspend fun insert(row: ScanRunRow): Long

    @Query("UPDATE scan_run SET finishedAt = :finishedAt, complete = :complete, failedPaths = :failedPaths WHERE id = :id")
    suspend fun finish(id: Long, finishedAt: Long, complete: Boolean, failedPaths: String)

    @Query("SELECT * FROM scan_run ORDER BY id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ScanRunRow>
}
