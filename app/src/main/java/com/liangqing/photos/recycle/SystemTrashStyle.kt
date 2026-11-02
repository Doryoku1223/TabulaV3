package com.liangqing.photos.recycle

import android.os.Build

/**
 * 各厂商"删除"落到哪个系统回收站，是**反的** —— 实测（真机 小米 23127PN0CC / HyperOS）：
 *
 * | 调用 | 小米上的实际效果 | 小米相册「最近删除」 |
 * |---|---|---|
 * | `MediaStore.createDeleteRequest`（删） | 文件被搬进 `/sdcard/DCIM/.globalTrash/`，改名 `.原名` | **能看到** |
 * | `MediaStore.createTrashRequest`（移入回收站） | 只在原目录改名 `.trashed-<时间戳>-原名` | **看不到** |
 *
 * 证据：`.globalTrash/` 里躺着 `.Screenshot_2026-11-02-17-51-13-...jpg` 等条目，
 * 正是小米相册「最近删除」里显示的那 12 项；而两清用 `createTrashRequest` 清掉的照片
 * 在相册里一条都看不到。参考 App（Slidebox）的删除同样能在小米相册里见到，
 * 与"delete → .globalTrash"这条路径一致。
 *
 * 所以按厂商选 API：小米系用 delete 请求（才会进相册可见的回收站），
 * 其他系统用 trash 请求（AOSP 标准的 30 天回收站）。
 * 反过来做就会得到用户报的那个现象："选了移入最近删除，相册里反而找不到"。
 */
object SystemTrashStyle {

    /** 小米 / Redmi / POCO（MIUI、HyperOS）把 delete 走成"搬进 .globalTrash"。 */
    fun deleteRequestLandsInGalleryTrash(): Boolean = runCatching {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        listOf("xiaomi", "redmi", "poco").any { manufacturer.contains(it) || brand.contains(it) }
    }.getOrDefault(false)
}
