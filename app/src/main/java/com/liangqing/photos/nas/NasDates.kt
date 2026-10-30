package com.liangqing.photos.nas

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * WebDAV 的时间字段。极空间返回的是 RFC 1123（`Wed, 09 Oct 2024 10:13:38 GMT`），
 * 但协议允许 ISO-8601，别的服务端见过 `2024-10-09T10:13:38Z` 这种。
 *
 * 抽成纯函数是因为它只影响"按新旧筛选"，而筛选结果直接决定用户勾选谁去隔离/删除 ——
 * 解析错的代价是"以为选了最新的那批，其实选的是最旧的"。拿不到就返回 null，
 * 界面把它归进"时间未知"，绝不猜。
 */
object NasDates {

    fun parseMillis(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        return runCatching { ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }
            .getOrNull()
            ?.toEpochMilli()
            ?: runCatching { Instant.parse(text).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
    }
}
