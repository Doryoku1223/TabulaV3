package com.tabula.v3.ui.screens

import android.content.Context
import com.tabula.v3.R
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * r304（用户 2026-11-09 拍板）：回收站**列表**行副标题补「删除时间」。
 *
 * 现状是「大小 · 类型」，而 NAS 四清单是「路径尾 · 大小 · 时间」，字段组合差一档。
 * 补成「大小 · 类型 · 删除时间」后更接近清单页，也能直接看出「还剩几天过期」。
 * ⚠️ 同页宫格瓦片没有任何文字，列表比宫格多一项信息是**既有事实**（不是本轮引入的分歧）。
 *
 * task: i18n-tail-3：类型名与分隔模板进资源；时间戳仍是固定 Locale.US 的数字格式。
 */
internal object RecycleRowLabel {

    /**
     * 2000-01-01 00:00:00 +08 对应的毫秒。
     *
     * 老账本迁移时会给缺 `deletedAt` 的条目按插入顺序补 `index + 1`（见
     * `RecycleBinManager` 的「迁移旧数据」分支），那是**假时间戳**，格式化出来是
     * 1970-01-01 08:00 这种一眼假的时间。低于这条线一律当「未知」，不显示。
     */
    private const val TRUSTED_AFTER_MILLIS = 946_656_000_000L

    fun subtitle(
        context: Context,
        sizeText: String,
        isVideo: Boolean,
        deletedAtMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val kind = context.getString(if (isVideo) R.string.rrl_video else R.string.rrl_photo)
        if (deletedAtMillis < TRUSTED_AFTER_MILLIS) {
            return context.getString(R.string.rrl_no_time, sizeText, kind)
        }
        val stamp = Instant.ofEpochMilli(deletedAtMillis).atZone(zone)
        // 固定 Locale.US：月/日/时/分都是数字，用系统 Locale 在某些区域会换成别的数字形状。
        val text = String.format(
            Locale.US,
            "%02d-%02d %02d:%02d",
            stamp.monthValue,
            stamp.dayOfMonth,
            stamp.hour,
            stamp.minute
        )
        return context.getString(R.string.rrl_with_time, sizeText, kind, text)
    }
}
