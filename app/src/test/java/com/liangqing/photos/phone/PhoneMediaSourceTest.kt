package com.liangqing.photos.phone

import com.liangqing.photos.sync.Identities
import com.liangqing.photos.sync.MediaType
import com.liangqing.photos.sync.PhoneEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneMediaSourceTest {

    private class FakeRowSource(
        private val images: List<MediaRow> = emptyList(),
        private val videos: List<MediaRow> = emptyList()
    ) : MediaRowSource {
        override fun query(table: MediaTable) = when (table) {
            MediaTable.IMAGES -> images
            MediaTable.VIDEOS -> videos
        }
    }

    private fun row(
        name: String,
        size: Long?,
        uri: String,
        table: MediaTable = MediaTable.IMAGES,
        path: String = "DCIM/Camera/",
        trashed: Boolean = false,
        cloud: Boolean = false
    ) = MediaRow(
        uri = uri,
        displayName = name,
        sizeBytes = size,
        relativePath = path,
        mediaType = if (table == MediaTable.VIDEOS) MediaType.VIDEO else MediaType.IMAGE,
        isTrashed = trashed,
        isCloudPlaceholder = cloud
    )

    @Test
    fun mergesImagesAndVideosIntoOneSnapshot() {
        val source = PhoneMediaSource(
            FakeRowSource(
                images = listOf(row("IMG_1.jpg", 10L, "content://img/1")),
                videos = listOf(row("VID_1.mp4", 900L, "content://vid/1", MediaTable.VIDEOS))
            )
        )

        val snapshot = source.snapshot()

        assertEquals(2, snapshot.entriesByIdentity.size)
        assertEquals(2, snapshot.totalEntries)
        assertEquals(MediaType.VIDEO, snapshot.entriesByIdentity[Identities.of("VID_1.mp4", 900L)]!!.single().mediaType)
    }

    @Test
    fun trashedRowsStayInTheSnapshotSoTheyAreNotMistakenForDeletions() {
        val source = PhoneMediaSource(
            FakeRowSource(images = listOf(row("IMG_1.jpg", 10L, "content://img/1", trashed = true)))
        )

        val entry = source.snapshot().entriesByIdentity.getValue(Identities.of("IMG_1.jpg", 10L)).single()

        assertTrue("系统回收站里的条目仍算存在", entry.isTrashed)
    }

    @Test
    fun cloudPlaceholderBecomesANonLocalEntity() {
        val source = PhoneMediaSource(
            FakeRowSource(images = listOf(row("IMG_2.jpg", 20L, "content://img/2", cloud = true)))
        )

        val entry = source.snapshot().entriesByIdentity.getValue(Identities.of("IMG_2.jpg", 20L)).single()

        assertFalse(entry.isLocalEntity)
    }

    @Test
    fun rowWithoutSizeMakesTheSnapshotIncompleteRatherThanBeingDropped() {
        val source = PhoneMediaSource(
            FakeRowSource(
                images = listOf(
                    row("IMG_1.jpg", 10L, "content://img/1"),
                    row("IMG_odd.jpg", null, "content://img/2")
                )
            )
        )

        val snapshot = source.snapshot()

        assertFalse(snapshot.isComplete)
        assertEquals(listOf("content://img/2"), snapshot.unreadableRows)
        assertEquals("能读的行仍然要收录", 1, snapshot.totalEntries)
    }

    @Test
    fun severalCopiesOfOneIdentityAreSortedSoPlansStayDeterministic() {
        val source = PhoneMediaSource(
            FakeRowSource(
                images = listOf(
                    row("IMG_1.jpg", 10L, "content://img/z", path = "Pictures/"),
                    row("IMG_1.jpg", 10L, "content://img/a", path = "DCIM/Camera/")
                )
            )
        )

        val copies = source.snapshot().entriesByIdentity.getValue(Identities.of("IMG_1.jpg", 10L))

        assertEquals(listOf("content://img/a", "content://img/z"), copies.map { it.uri })
    }

    @Test
    fun displayNameCaseIsPreservedInTheIdentity() {
        val source = PhoneMediaSource(
            FakeRowSource(
                images = listOf(
                    row("IMG_1.JPG", 10L, "content://img/1"),
                    row("IMG_1.jpg", 10L, "content://img/2")
                )
            )
        )

        assertEquals(2, source.snapshot().entriesByIdentity.size)
    }

    @Test
    fun relativePathIsCarriedThroughForDirectoryMapping() {
        val source = PhoneMediaSource(
            FakeRowSource(images = listOf(row("IMG_1.jpg", 10L, "content://img/1", path = "DCIM/Camera/")))
        )

        val entry: PhoneEntry = source.snapshot().entriesByIdentity.values.single().single()

        assertEquals("DCIM/Camera/", entry.relativePath)
    }

    @Test
    fun emptyLibraryYieldsACompleteEmptySnapshot() {
        val snapshot = PhoneMediaSource(FakeRowSource()).snapshot()

        assertTrue(snapshot.isComplete)
        assertEquals(0, snapshot.totalEntries)
        assertEquals(0, snapshot.rowsRead)
    }
}
