package com.tabula.v3.ui.util

import java.util.Locale

/**
 * 全局唯一的文件大小格式化（r743）。
 *
 * ## 为什么要收口
 * 收口前 App 里有**五份**实现、两种进制、三种精度：
 *
 * | 实现 | 进制 | 精度 |
 * |---|---|---|
 * | `CollectionPages.formatBytes` | 1000 | KB 取整、MB/GB 一位 |
 * | `CardMetadata.formatSize` | 1000 | 同上（与上一份逐字重复） |
 * | `MediaInfoBuilders.formatBytes` | 1024 | 去尾零 |
 * | `StorageStatsManager.formatBytes` | 1024 | 一/两位 |
 * | `StorageStatsManager.formatBytesShort` | 1024 | 取整 |
 *
 * 后果是同一张 5620 B 的图：相册列表 `5 KB`、大图详情 `5.49 KB`；
 * 5,242,880 B 的图在三处分别显示 `5.2 MB` / `5.0 MB` / `5 MB`。
 *
 * ## 口径（用户 r743 拍板）
 * - **1000 进制**：1 KB = 1000 B，与 Google 文件管理器一致（项目里原本 3 处已在用）。
 * - **最多两位小数、去掉末尾 0**：选图时要看得出 `5.62 KB` 与 `5.24 MB` 的差别，
 *   所以不再把 KB 取整（以前 5620 B 会被压成 `5 KB`）。
 *
 * 例：`999 B` / `5.62 KB` / `5.24 MB` / `1.61 GB` / `5 MB`（正好 5,000,000 B）。
 */
object LqSizeFormat {

    private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB")

    /** 负数按 0 处理（EXIF/文件表里负数只可能是坏数据，不该在界面上显示负的大小）。 */
    fun of(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1000L) return "$bytes B"

        var value = bytes.toDouble()
        var unit = 0
        // 阈值取 999.995：两位小数下 999.999 会被四舍五入成 "1000.00"，
        // 先在这里进位到下一个单位，避免出现「1000 KB」。
        while (unit < UNITS.lastIndex && value >= 999.995) {
            value /= 1000.0
            unit++
        }
        return "${trim(value)} ${UNITS[unit]}"
    }

    /** 空值与负数返回 null（信息面板里「没有这一行」比显示 0 B 更诚实）。 */
    fun ofOrNull(bytes: Long?): String? {
        if (bytes == null || bytes < 0L) return null
        return of(bytes)
    }

    /** 两位小数 → 去尾零（`5.20` → `5.2`、`5.00` → `5`）。 */
    private fun trim(value: Double): String {
        val text = String.format(Locale.US, "%.2f", value)
        if (!text.contains('.')) return text
        return text.trimEnd('0').trimEnd('.')
    }
}
