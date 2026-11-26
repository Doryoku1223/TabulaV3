package com.tabula.v3.data.repository

import com.tabula.v3.ui.util.LqSizeFormat

/**
 * P3-06（r868）：按日账本 → CSV 文本（纯函数，可单测，不碰 IO/UI）。
 *
 * 为什么 CSV 不 JSON：账本是「一天一行、给用户看进度」的量级（≤400 行），用户拿到它的用途是
 * 丢进 Excel 看一眼或贴到别处；JSON 对非技术用户没有出口。
 *
 * 三条约定（写在这里防以后改坏）：
 * 1. **带 UTF-8 BOM**：没有 BOM 时 Excel 会把中文表头读成乱码 —— 这是导出功能最常见的投诉。
 * 2. **行分隔固定 `\r\n`、末尾不带换行**：Excel 最稳，且便于 diff 与测试。
 * 3. **不做字段转义**：当前四列全是数字与固定格式日期，不含逗号/引号/换行。
 *    ⚠️ 将来要加「备注」这类自由文本列，**必须**先补 RFC 4180 转义（引号包裹 + 内部引号翻倍）。
 */
object CleanupLedgerCsv {

    /** UTF-8 BOM。Excel 靠它判断编码，缺了中文表头就是乱码。 */
    const val BOM = "\uFEFF"

    val HEADER = listOf("日期", "张数", "字节", "可读大小")

    /**
     * 渲染成 CSV 文本。
     *
     * - 按 `dayKey` 升序（输入顺序不可信：账本存的是 `;` 拼接，读写顺序可能被打乱）。
     * - 空账本返回**只有表头**的字符串（不返回 null、不抛异常）—— 导出空文件也比崩溃好，
     *   而且用户取消时根本不会调到导出，能到这里说明确实有账。
     */
    fun render(days: List<CleanupLedger.Day>): String {
        val rows = ArrayList<List<String>>(days.size + 1)
        rows.add(HEADER)
        days.sortedBy { it.dayKey }.forEach { day ->
            rows.add(
                listOf(
                    formatDay(day.dayKey),
                    day.count.toString(),
                    day.bytes.toString(),
                    // 「可读大小」必须与界面同一实现，别在这里再写一份除法。
                    LqSizeFormat.of(day.bytes)
                )
            )
        }
        return BOM + rows.joinToString("\r\n") { it.joinToString(",") }
    }

    /**
     * `20261126` → `2026-11-26`。
     *
     * 不抛异常：`CleanupLedger.parse` 已把 `key < 19000101` 的坏行整行丢弃，能到这里的都合法；
     * 但纯函数不依赖调用方「应该」保证什么 —— 畸形值按原样拆，拆不出来就原样输出数字。
     */
    private fun formatDay(dayKey: Int): String {
        if (dayKey < 10000101) return dayKey.toString()
        val year = dayKey / 10000
        val month = (dayKey / 100) % 100
        val day = dayKey % 100
        if (month !in 1..12 || day !in 1..31) return dayKey.toString()
        return "%04d-%02d-%02d".format(year, month, day)
    }
}
