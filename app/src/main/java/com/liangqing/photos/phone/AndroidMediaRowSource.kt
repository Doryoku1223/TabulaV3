package com.liangqing.photos.phone

import android.content.ContentUris
import android.content.ContentResolver
import android.os.Build
import android.provider.MediaStore
import com.liangqing.photos.sync.MediaType

class AndroidMediaRowSource(private val resolver: ContentResolver) : MediaRowSource {

    override fun query(table: MediaTable): List<MediaRow> {
        val baseUri = baseUriFor(table)
        val rows = mutableListOf<MediaRow>()

        resolver.query(
            baseUri,
            BASE_PROJECTION,
            null,
            null,
            "${MediaStore.MediaColumns._ID} ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val pathColumn = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val trashColumn = cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
            val takenColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val modifiedColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val isCloudBacked = isCloudBackedAuthority(baseUri)

            while (cursor.moveToNext()) {
                val displayName = cursor.getString(nameColumn) ?: continue

                rows += MediaRow(
                    uri = ContentUris.withAppendedId(baseUri, cursor.getLong(idColumn)).toString(),
                    displayName = displayName,
                    sizeBytes = if (cursor.isNull(sizeColumn)) null else cursor.getLong(sizeColumn),
                    relativePath = if (pathColumn >= 0) cursor.getString(pathColumn).orEmpty() else "",
                    mediaType = if (table == MediaTable.VIDEOS) MediaType.VIDEO else MediaType.IMAGE,
                    isTrashed = trashColumn >= 0 && cursor.getInt(trashColumn) != 0,
                    isCloudPlaceholder = isCloudBacked,
                    // DATE_TAKEN 是毫秒；DATE_MODIFIED 是**秒**，老机型上 DATE_TAKEN 常见为 0。
                    dateTakenMillis = takenMillis(cursor, takenColumn, modifiedColumn)
                )
            }
        }

        return rows
    }

    private fun takenMillis(cursor: android.database.Cursor, takenColumn: Int, modifiedColumn: Int): Long? {
        if (takenColumn >= 0 && !cursor.isNull(takenColumn)) {
            val taken = cursor.getLong(takenColumn)
            if (taken > 0) return taken
        }
        if (modifiedColumn >= 0 && !cursor.isNull(modifiedColumn)) {
            val modified = cursor.getLong(modifiedColumn)
            if (modified > 0) return modified * 1000L
        }
        return null
    }

    /**
     * Android 14 的云端媒体是以独立 authority 的 CloudMediaProvider 表达的，
     * MediaStore **没有行级的 is-cloud 列**（API 36 实测确认），因此只能按 collection URI 的 authority 整体判定。
     */
    private fun isCloudBackedAuthority(baseUri: android.net.Uri): Boolean =
        Build.VERSION.SDK_INT >= CLOUD_PROVIDER_SDK &&
            MediaStore.isCurrentCloudMediaProviderAuthority(resolver, baseUri.authority.orEmpty())

    private fun baseUriFor(table: MediaTable) = when (table) {
        MediaTable.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        MediaTable.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }

    companion object {
        private const val CLOUD_PROVIDER_SDK = 34

        private val BASE_PROJECTION = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.IS_TRASHED,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
    }
}
