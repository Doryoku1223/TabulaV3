package com.tabula.v3.data.preferences

// task: P1-2 snooze 落盘

/**
 * 「稍后处理」过的一条原图记录：源图 URI + 用户点「稍后处理」时的时间（millis）。
 *
 * 刻意用普通 data class + String，**不持有 android.net.Uri**：
 * 编解码与过期清理都是纯 Kotlin，单测可以在纯 JVM 上直接跑（不需要 Robolectric）。
 */
data class SnoozeEntry(
    val uri: String,
    val snoozedAt: Long
)

/**
 * 「稍后处理」的持久化编解码 + 清理策略。
 *
 * 为什么要把这件事从内存搬到盘上：原实现只把它放在 `remember` 里，
 * 而弹窗旁边就是**不可回头的「删除原图」**——用户推迟一次，杀进程重进图库又弹一次，
 * 手一抖就可能点到删除。所以「推迟过」这件事必须活得比进程长。
 *
 * 落盘格式：每条一行 `<uri 字符串>\t<时间戳 millis>`，整体存成 `Set<String>`。
 * 用 `\t` 而不是 `|` / `,`：content URI 里会大量出现 `%` 编码的冒号斜杠，
 * 但 Tab 在合法 URI 里几乎不可能出现；解码仍以**最后一个** Tab 为界，
 * 万一 URI 里真有 Tab 也不会把时间戳读错。
 */
object SnoozeStore {

    /** 一条 snooze 记录的最长寿命：满 7 天即视为过期（elapsed >= 此值就丢）。 */
    const val SNOOZE_TTL_MILLIS = 7 * 24 * 3600 * 1000L

    /**
     * 纯函数：按两条规则清掉不该再记着的记录。
     *
     * 1. 源文件已不在 [aliveUris] 里（被删了 / 不再属于待清理集合）→ 丢；
     * 2. 从记下那一刻起已经满 7 天 → 丢。
     *
     * 边界口径：elapsed == [SNOOZE_TTL_MILLIS]（恰好 7×24h）**算过期**，
     * 即「满 7 天整就丢」；差 1 毫秒没满则仍保留。
     *
     * 钟往回拨（now < snoozedAt，elapsed 为负）时按「未超期」保留——
     * 这里宁可多记一天，也不要在时间跳变后把用户的「稍后处理」抹掉、让弹窗重新弹。
     */
    fun pruneSnooze(
        entries: List<SnoozeEntry>,
        nowMillis: Long,
        aliveUris: Set<String>
    ): List<SnoozeEntry> = entries.filter { entry ->
        entry.uri in aliveUris && nowMillis - entry.snoozedAt < SNOOZE_TTL_MILLIS
    }

    /** 编码成可写入 `getStringSet` 的行集合。 */
    fun encode(entries: List<SnoozeEntry>): Set<String> =
        entries.mapTo(LinkedHashSet(entries.size)) { "${it.uri}\t${it.snoozedAt}" }

    /**
     * 解码。坏行（没有 Tab、时间戳不是数字）直接跳过——这是从盘上读回来的外部数据，
     * 一条坏行不该让整个 snooze 记忆报废，更不该崩在启动路径上。
     * 同一个 URI 出现多次时取**较新**的时间戳（避免重复行让记录永远清不掉）。
     */
    fun decode(raw: Set<String>): List<SnoozeEntry> {
        val byUri = LinkedHashMap<String, SnoozeEntry>(raw.size)
        for (line in raw) {
            val entry = parseLine(line) ?: continue
            val existing = byUri[entry.uri]
            if (existing == null || entry.snoozedAt > existing.snoozedAt) {
                byUri[entry.uri] = entry
            }
        }
        return byUri.values.toList()
    }

    /** 单行解析：以最后一个 Tab 为界（URI 里万一有 Tab 也不会读错时间戳）。 */
    private fun parseLine(line: String): SnoozeEntry? {
        val tab = line.lastIndexOf('\t')
        if (tab <= 0 || tab == line.length - 1) return null
        val uri = line.substring(0, tab)
        val millis = line.substring(tab + 1).toLongOrNull() ?: return null
        return SnoozeEntry(uri, millis)
    }
}
