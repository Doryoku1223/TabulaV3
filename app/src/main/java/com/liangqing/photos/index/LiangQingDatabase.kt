package com.liangqing.photos.index

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [NasEntryRow::class, PhoneEntryRow::class, PendingDeleteRow::class, ScanRunRow::class],
    version = 1,
    exportSchema = true
)
abstract class LiangQingDatabase : RoomDatabase() {

    abstract fun nasEntries(): NasEntryDao
    abstract fun phoneEntries(): PhoneEntryDao
    abstract fun pendingDeletes(): PendingDeleteDao
    abstract fun scanRuns(): ScanRunDao

    companion object {
        fun create(context: Context, fileName: String): LiangQingDatabase =
            Room.databaseBuilder(context.applicationContext, LiangQingDatabase::class.java, fileName).build()

        fun inMemory(context: Context): LiangQingDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, LiangQingDatabase::class.java).build()
    }
}
