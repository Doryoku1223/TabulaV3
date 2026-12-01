package com.tabula.v3.data.model

import androidx.annotation.StringRes
import com.tabula.v3.R
import java.util.Calendar

/**
 * 整理范围的时间预设。
 *
 * 「往年今日」是**同月同日、跨所有年份**，不是只看去年那一天 —— 名字里带"往年"就是这个意思，
 * 实现上如果按"去年今天"算，库里三年前的同一天照片就永远出不来。
 */
enum class TimePreset { ALL, TODAY, ANNIVERSARY, RANDOM_DAY, RANGE }

/**
 * 一次整理范围选择。三段是**与**关系。
 *
 * [randomSeed] 与 [rangeStartMillis]/[rangeEndMillis] 由界面在需要时填；
 * 时钟 ([nowMillis]/[timezone]) 一律从外面注入，否则"今天"这种条件在单测里根本没法断言。
 */
data class CleanupScope(
    val time: TimePreset = TimePreset.ALL,
    val bucketName: String? = null,
    val filter: MediaFilter = MediaFilter.ALL,
    val randomSeed: Long = 0L,
    val rangeStartMillis: Long = 0L,
    val rangeEndMillis: Long = 0L,
    /**
     * r222：月份 Tab 三级下钻的多段时间（整月段 + 月内日段的并集）。
     * 非空时 RANGE 的过滤按它走（[CleanupScopeFilter]），旧的单区间 rangeStart/End 退居兼容位；
     * 约定 periods 非空则 time == RANGE。
     */
    val periods: List<TimePeriod> = emptyList()
) {
    val isDefault: Boolean
        get() = time == TimePreset.ALL && bucketName == null && filter == MediaFilter.ALL && periods.isEmpty()
}

object CleanupScopeFilter {

    /**
     * 时间预设的显示名，界面与统计页共用一份，避免两处写法漂移。
     *
     * task: i18n-batch —— 本对象是纯函数、拿不到 Context，所以只回资源键；
     * 由调用点（Composable 的 `stringResource`）解析，单测也就只断言键。
     */
    @StringRes
    fun labelRes(preset: TimePreset): Int = when (preset) {
        TimePreset.ALL -> R.string.scope_preset_all
        TimePreset.TODAY -> R.string.scope_preset_today
        TimePreset.ANNIVERSARY -> R.string.scope_preset_anniversary
        TimePreset.RANDOM_DAY -> R.string.scope_preset_random_day
        TimePreset.RANGE -> R.string.scope_preset_range
    }

    fun apply(
        images: List<ImageFile>,
        scope: CleanupScope,
        nowMillis: Long = System.currentTimeMillis(),
        calendar: Calendar = Calendar.getInstance(),
        features: MediaFeatureLookup = MediaFeatureLookup.NONE
    ): List<ImageFile> {
        val byBucket = scope.bucketName?.let { bucket ->
            images.filter { it.bucketDisplayName == bucket }
        } ?: images

        val byType = if (scope.filter == MediaFilter.ALL) byBucket else byBucket.filter {
            MediaClassification.matches(it.toMediaSignals(features), scope.filter)
        }

        return when (scope.time) {
            TimePreset.ALL -> byType
            TimePreset.TODAY -> byType.filter { isSameDay(it.dateModified, nowMillis, calendar) }
            TimePreset.ANNIVERSARY -> byType.filter { isAnniversary(it.dateModified, nowMillis, calendar) }
            TimePreset.RANDOM_DAY -> {
                val dayStart = randomPastDayStart(scope.randomSeed, nowMillis, calendar)
                    ?: return emptyList()
                byType.filter { isSameDay(it.dateModified, dayStart, calendar) }
            }
            TimePreset.RANGE -> {
                // r222：多段（时间 Tab 三级下钻的月多选/日拖选）优先；为空退回 r204 月历的单区间。
                // r226 性能：段的起止毫秒**每次 apply 只算一次**。以前 `periods.any { it.contains(...) }`
                // 是每条目 × 每段各 new 两个 Calendar（2.9 万项 × 几段 × 一轮 4 次筛选），
                // 多选/取消月份就卡在这里。语义完全等价，只是把常数挪出内层循环。
                val spans = if (scope.periods.isNotEmpty()) {
                    scope.periods.map { it.toStartMillis() to it.toEndMillis() }
                } else emptyList()
                byType.filter { image ->
                    if (spans.isNotEmpty()) {
                        spans.any { (lo, hi) -> image.dateModified in lo..hi }
                    } else {
                        image.dateModified in scope.rangeStartMillis..scope.rangeEndMillis
                    }
                }
            }
        }
    }

    /**
     * r947（用户报「整理范围-时间里点筛选的时间/类型，年份条不联动」）：
     * 时间下钻（年横条 / 月柱 / 日热历）的**输入池**。
     *
     * 套「类型」与绝对时间预设（今天 / 往年今日 / 随机一天），让年份条跟着筛选走；
     * 但**绝不套已选段（RANGE / periods）** —— 已选段是这一页的"选择结果"：
     * 若参与过滤，用户选完一个月，其它年/月会整片消失，第二段永远加不上。
     *
     * 与 [apply] 的差别只有这一条；图集维度（bucketName）照旧保留（图集页另有自己的过滤，重复套是幂等的）。
     */
    fun applyForPicker(
        images: List<ImageFile>,
        scope: CleanupScope,
        nowMillis: Long = System.currentTimeMillis(),
        calendar: Calendar = Calendar.getInstance(),
        features: MediaFeatureLookup = MediaFeatureLookup.NONE
    ): List<ImageFile> {
        // 默认范围零拷贝（三万条不复制），与 apply 的同款短路。
        if (scope.isDefault) return images
        val presetOnly = if (scope.time == TimePreset.RANGE) {
            scope.copy(
                time = TimePreset.ALL,
                periods = emptyList(),
                rangeStartMillis = 0L,
                rangeEndMillis = 0L
            )
        } else {
            scope
        }
        return apply(images, presetOnly, nowMillis, calendar, features)
    }

    /** 只数数量，界面每选一次都要显示交集张数；不复用 apply 是为了少建中间 List。 */
    fun count(
        images: List<ImageFile>,
        scope: CleanupScope,
        nowMillis: Long = System.currentTimeMillis(),
        calendar: Calendar = Calendar.getInstance(),
        features: MediaFeatureLookup = MediaFeatureLookup.NONE
    ): Int = apply(images, scope, nowMillis, calendar, features).size

    private fun isSameDay(a: Long, b: Long, calendar: Calendar): Boolean {
        val da = fieldsOf(a, calendar)
        val db = fieldsOf(b, calendar)
        return da[0] == db[0] && da[1] == db[1] && da[2] == db[2]
    }

    /** 同月同日、且必须是以前的年份 —— 今天那张不算"往年今日"。 */
    private fun isAnniversary(millis: Long, nowMillis: Long, calendar: Calendar): Boolean {
        val then = fieldsOf(millis, calendar)
        val now = fieldsOf(nowMillis, calendar)
        return then[1] == now[1] && then[2] == now[2] && then[0] < now[0]
    }

    /**
     * 随机挑一个**过去**的日子（不含今天）。没有照片的日子也可能被选中，
     * 那正是"随机一天"该有的行为 —— 空结果由界面提示换一个，而不是偷偷替他挑。
     */
    private fun randomPastDayStart(seed: Long, nowMillis: Long, calendar: Calendar): Long? {
        val todayStart = fieldsOf(nowMillis, calendar)
        val millisPerDay = 24L * 60 * 60 * 1000
        val dayIndex = (Math.floorMod(seed, 3650L).toInt() + 1).coerceAtMost(3650)
        calendar.set(todayStart[0], todayStart[1], todayStart[2], 0, 0, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis - dayIndex * millisPerDay
    }

    /** 返回 year/month(0-based)/day/hour —— 调用方只比较前三项。 */
    private fun fieldsOf(millis: Long, calendar: Calendar): IntArray {
        calendar.timeInMillis = millis
        return intArrayOf(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.HOUR_OF_DAY)
        )
    }
}

/** 用查询真实带回的 MIME 与路径判定，绝不用 `DCIM/$bucket` 这种拼出来的假路径 —— 那会让截图筛选把一切判成非截图。 */
fun ImageFile.toMediaSignals(features: MediaFeatureLookup = MediaFeatureLookup.NONE): MediaSignals {
    val feature = features.lookup(key)
    return MediaSignals(
        isVideo = isVideo,
        mimeType = mimeType,
        relativePath = relativePath,
        displayName = displayName,
        isLive = feature?.isLive,
        isScreenRecording = feature?.isScreenRecording
    )
}
