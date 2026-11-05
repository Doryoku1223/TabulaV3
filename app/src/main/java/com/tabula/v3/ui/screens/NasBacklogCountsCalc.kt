package com.tabula.v3.ui.screens

import com.liangqing.photos.nas.QuarantinedItem
import com.liangqing.photos.sync.BacklogReport
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.MediaSignals
import com.tabula.v3.data.model.TimePreset
import com.tabula.v3.ui.components.NasBacklogCounts
import com.liangqing.photos.ui.isVideoName
import com.liangqing.photos.ui.mimeFromName

/**
 * 图库「NAS 清单」四格的计数与封面计算，从 DeckScreen 主函数抽出（夜间主题 3，r135）。
 * 纯函数：输入 NAS ViewModel 的各个快照值 + 整理范围筛选，输出四格数据。
 * timeOk（今天/往年今日边界）与 typeOk（动图/RAW 走分类器）都有单测钉住。
 */
internal fun computeNasBacklogCounts(
    nasEnabled: Boolean,
    report: BacklogReport?,
    quarantineItems: List<QuarantinedItem>,
    quarantineCount: Int,
    showingCachedBacklog: Boolean,
    quarantineCoverPath: String?,
    scope: CleanupScope,
    nowMillis: Long = System.currentTimeMillis()
): NasBacklogCounts? {
    if (!nasEnabled) return null

    fun timeOk(millis: Long?): Boolean {
        if (millis == null) return scope.time == TimePreset.ALL
        val itemCal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        val nowCal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (scope.time) {
            TimePreset.ALL -> true
            TimePreset.TODAY ->
                itemCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) &&
                itemCal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR)
            TimePreset.ANNIVERSARY ->
                itemCal.get(java.util.Calendar.MONTH) == nowCal.get(java.util.Calendar.MONTH) &&
                itemCal.get(java.util.Calendar.DAY_OF_MONTH) == nowCal.get(java.util.Calendar.DAY_OF_MONTH)
            // r203：选日期范围——NAS 四清单与本机整理范围同一口径（半成品交接清单第一项）
            TimePreset.RANGE ->
                scope.rangeStartMillis > 0 && scope.rangeEndMillis > 0 &&
                millis in scope.rangeStartMillis..scope.rangeEndMillis
            else -> true
        }
    }

    fun typeOk(name: String, isVid: Boolean): Boolean {
        if (scope.filter == MediaFilter.ALL) return true
        val signals = MediaSignals(
            isVideo = isVid, mimeType = mimeFromName(name),
            relativePath = "", displayName = name
        )
        return com.tabula.v3.data.model.MediaClassification.matches(signals, scope.filter)
    }

    val fNas = report?.nasOnly?.filter { item ->
        val name = item.identity.key.substringBeforeLast('@')
        timeOk(item.lastModifiedMillis) && typeOk(name, isVideoName(name))
    } ?: emptyList()
    val fPhone = report?.phoneOnly?.filter { item ->
        timeOk(item.takenAtMillis) &&
        typeOk(item.identity.key.substringBeforeLast('@'), item.mediaType == com.liangqing.photos.sync.MediaType.VIDEO)
    } ?: emptyList()
    val fMismatch = report?.sizeMismatch?.filter { item ->
        timeOk(item.timeMillis) && typeOk(item.displayName, item.isVideo)
    } ?: emptyList()
    // 隔离区：quarantineItems 进 App 后台加载，未加载时回退持久化计数（避免显示 0）
    val fQuarantine = if (quarantineItems.isEmpty()) {
        quarantineCount.coerceAtLeast(0)
    } else {
        quarantineItems.filter { item ->
            timeOk(item.lastModifiedMillis) && typeOk(item.displayName, isVideoName(item.displayName))
        }.size
    }

    return NasBacklogCounts(
        nasOnly = fNas.size,
        phoneOnly = fPhone.size,
        sizeMismatch = fMismatch.size,
        quarantine = fQuarantine,
        fromCache = showingCachedBacklog,
        fromScan = report != null,
        phoneOnlyCoverUri = report?.phoneOnly
            ?.firstOrNull { it.mediaType == com.liangqing.photos.sync.MediaType.IMAGE }
            ?.uris?.firstOrNull(),
        sizeMismatchCoverUri = report?.sizeMismatch
            ?.firstOrNull { !it.isVideo }
            ?.phoneUris?.firstOrNull(),
        nasOnlyCoverPath = report?.nasOnly?.firstOrNull()?.paths?.firstOrNull(),
        quarantineCoverPath = quarantineCoverPath
    )
}
