package com.liangqing.photos.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * 时间解析错了，按"新旧"筛选就会选错人 —— 而选中的下一步是隔离或删除。逐条钉住。
 */
class NasDatesTest {

    @Test
    fun parsesTheFormatAnyNasActuallySends() {
        // 极空间实测格式（HTTP-date / RFC 1123，GMT）。
        assertEquals(
            Instant.parse("2024-10-09T10:13:38Z").toEpochMilli(),
            NasDates.parseMillis("Wed, 09 Oct 2024 10:13:38 GMT")
        )
    }

    @Test
    fun parsesIsoWhenTheServerUsesIt() {
        assertEquals(
            Instant.parse("2024-10-09T10:13:38Z").toEpochMilli(),
            NasDates.parseMillis("2024-10-09T10:13:38Z")
        )
        assertEquals(
            Instant.parse("2024-10-09T10:13:38Z").toEpochMilli(),
            NasDates.parseMillis("2024-10-09T18:13:38+08:00")
        )
    }

    @Test
    fun missingOrGarbageGivesNullInsteadOfGuessing() {
        assertNull(NasDates.parseMillis(null))
        assertNull(NasDates.parseMillis(""))
        assertNull(NasDates.parseMillis("   "))
        assertNull(NasDates.parseMillis("not a date"))
        assertNull(NasDates.parseMillis("2024-13-40T99:99:99Z"))
    }
}
