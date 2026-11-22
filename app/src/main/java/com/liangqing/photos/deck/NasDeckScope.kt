package com.liangqing.photos.deck

import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.TimePreset
import java.util.Calendar

/**
 * r663（用户：「整理范围选中 nas 的文件后…整理照片的分组在这没起作用，所有照片都进牌堆了」）：
 * 把整理范围套到 NAS 清单条目上，与手机牌堆同一个「时间 + 类型」口径。
 *
 * 不能直接复用 `CleanupScopeFilter.apply`：它吃 `ImageFile`（MediaStore 行），NAS 条目只有
 * 统一模型 [DeckMedia]。时间口径逐条对齐（同一天 / 往年今日 / 随机一天 / 多段区间）；
 * 类型里 GIF/RAW 按扩展名判；实况/截图/录屏/全景需要本地特征或内容嗅探，远端判不准 ——
 * 选中这些档位时 NAS 结果为**空**，界面负责提示换档（绝不用猜的结论凑数）。
 */
object NasDeckScope {

    private val RAW_EXTENSIONS = setOf(
        "raw", "dng", "cr2", "cr3", "nef", "arw", "orf", "rw2", "raf", "pef", "srw", "3fr", "x3f"
    )

    private val CONSERVATIVE_ONLY = setOf(
        MediaFilter.LIVE, MediaFilter.SCREENSHOT, MediaFilter.SCREEN_RECORDING, MediaFilter.PANORAMA
    )

    fun apply(
        items: List<DeckMedia>,
        scope: CleanupScope,
        nowMillis: Long,
        calendar: Calendar = Calendar.getInstance()
    ): List<DeckMedia> {
        // r690（用户拍板：NAS 牌堆响应图集过滤）：整理范围选了某图集时，按 NAS 路径的
        // 父目录末段匹配手机图集名（MediaStore 的 bucket 就是目录末段，同一口径）。
        // PHONE_ONLY 条目没有可靠目录信息（content:// URI 不含目录名）——选了图集时
        // 如实排除，与「实况/截图档 NAS 判不准 = 空集」同一设计哲学。
        val byBucket = filterByBucket(items, scope.bucketName)
        val byType = filterByType(byBucket, scope.filter)
        return when (scope.time) {
            TimePreset.ALL -> byType
            TimePreset.TODAY -> byType.filter { sameDay(it.timeMillis ?: return@filter false, nowMillis, calendar) }
            TimePreset.ANNIVERSARY ->
                byType.filter { isAnniversary(it.timeMillis ?: return@filter false, nowMillis, calendar) }
            TimePreset.RANDOM_DAY -> {
                val day = randomPastDayStart(scope.randomSeed, nowMillis, calendar)
                byType.filter { sameDay(it.timeMillis ?: return@filter false, day, calendar) }
            }
            TimePreset.RANGE -> byType.filter { item ->
                val t = item.timeMillis ?: return@filter false
                when {
                    scope.periods.isNotEmpty() -> scope.periods.any { it.contains(t) }
                    scope.rangeStartMillis > 0 -> t in scope.rangeStartMillis..scope.rangeEndMillis
                    // 区间参数还没填（界面在选日期中）：不做时间裁剪，与手机侧"选日期但未选"的表现一致。
                    else -> true
                }
            }
        }
    }

    fun filterByType(items: List<DeckMedia>, filter: MediaFilter): List<DeckMedia> = when (filter) {
        MediaFilter.ALL -> items
        MediaFilter.PHOTO -> items.filter { !it.isVideo }
        MediaFilter.VIDEO -> items.filter { it.isVideo }
        MediaFilter.GIF -> items.filter { extensionOf(it.displayName) == "gif" }
        MediaFilter.RAW -> items.filter { extensionOf(it.displayName) in RAW_EXTENSIONS }
        MediaFilter.LIVE, MediaFilter.SCREENSHOT, MediaFilter.SCREEN_RECORDING, MediaFilter.PANORAMA ->
            emptyList()
    }

    /** 界面用：该类型档位在 NAS 侧无法可靠判定（需要提示用户换档）。 */
    fun unsupportedByNas(filter: MediaFilter): Boolean = filter in CONSERVATIVE_ONLY

    /**
     * r690：图集过滤——NAS 路径父目录末段命中手机图集名即保留；无 NAS 路径的条目
     * （PHONE_ONLY）判不准，选了图集时如实排除。
     */
    fun filterByBucket(items: List<DeckMedia>, bucketName: String?): List<DeckMedia> {
        if (bucketName.isNullOrBlank()) return items
        return items.filter { media ->
            media.nasPaths.any { path ->
                path.trimEnd('/').substringBeforeLast('/').substringAfterLast('/') == bucketName
            }
        }
    }

    private fun extensionOf(name: String): String = name.substringAfterLast('.', "").lowercase()

    private fun sameDay(a: Long, b: Long, calendar: Calendar): Boolean {
        val da = fieldsOf(a, calendar)
        val db = fieldsOf(b, calendar)
        return da[0] == db[0] && da[1] == db[1] && da[2] == db[2]
    }

    /** 同月同日、且必须是以前的年份 —— 今天那张不算「往年今日」。 */
    private fun isAnniversary(millis: Long, nowMillis: Long, calendar: Calendar): Boolean {
        val then = fieldsOf(millis, calendar)
        val now = fieldsOf(nowMillis, calendar)
        return then[1] == now[1] && then[2] == now[2] && then[0] < now[0]
    }

    private fun randomPastDayStart(seed: Long, nowMillis: Long, calendar: Calendar): Long {
        val today = fieldsOf(nowMillis, calendar)
        val millisPerDay = 24L * 60 * 60 * 1000
        val dayIndex = (Math.floorMod(seed, 3650L).toInt() + 1).coerceAtMost(3650)
        calendar.set(today[0], today[1], today[2], 0, 0, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis - dayIndex * millisPerDay
    }

    private fun fieldsOf(millis: Long, calendar: Calendar): IntArray {
        calendar.timeInMillis = millis
        return intArrayOf(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }
}
