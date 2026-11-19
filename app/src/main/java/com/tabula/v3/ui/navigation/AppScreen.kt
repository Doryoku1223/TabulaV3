package com.tabula.v3.ui.navigation

/**
 * 应用屏幕枚举
 */
enum class AppScreen {
    DISCLAIMER,       // 使用前须知
    ONBOARDING,       // 引导页
    PERSONALIZATION,  // 个性化设置
    DECK,             // 主界面（卡片堆叠）
    RECYCLE_BIN, // 回收站
    SETTINGS,    // 设置
    ABOUT,       // 关于
    SUPPORT,     // 支持
    STATISTICS,  // 综合统计
    ALBUM_VIEW,  // 相册视图
    VIBRATION_SOUND,     // 振动与声音
    DISPLAY_SETTINGS,    // 显示设置
    OCR_INDEX,           // 文字索引（截图 OCR：进度 / 全量建立 / 清空重建）
    TAG_ORGANIZE,
    TOP_LARGE_FILES,     // r598：最大 20 张照片（对标 LibrePhotos storage hotspots，纯浏览）        // 标签收纳（r595 由实验室迁出）
    REMINDER_SETTINGS,   // 提醒设置
    HIDDEN_ALBUMS,       // 隐藏与屏蔽图集管理
    NAS_SYNC,            // NAS 双向删除同步（连接、方向开关、预览闸门）
    NAS_HISTORY,         // 同步历史报告（每轮扫描的时间/总数/四类差异/熔断原因）
    QUARANTINE,          // NAS 隔离区浏览与逐项还原
    NAS_ONLY,            // 只存在于 NAS 的清单（全屏整理页）
    PHONE_ONLY,          // 只存在于手机的清单（全屏整理页）
    SIZE_MISMATCH,       // 同名不同大小的两组版本（全屏整理页）
    NAS_DUPLICATE,       // r642：NAS 上的冗余副本（同字节 ≥1MB 且 ≥2 份，每组留一份）
    DUPLICATE_LIST,      // 重复/相似照片清单（专项清理）
    SEARCH,              // 全库照片搜索（文件名 + 照片文字，结果按相册分组）
    OTHER_ALBUMS,        // 其他图集（收纳的小图集）
    PRIVACY_POLICY,      // 隐私政策
    TUTORIAL;            // 使用教程

    /**
     * 上一层页面。**返回去哪、以及"是否播放从右往左的入场动画"都由它决定。**
     *
     * 之前这两件事各写一份：返回用一个 when，动画用一张手写白名单 ——
     * 白名单已经漏过两次（NAS 同步、r47 新增的四个清单页），新页面"凭空出现"。
     * 现在只有这一处事实来源。
     *
     * null = 根页面（返回键不做事）。
     */
    val parent: AppScreen?
        get() = when (this) {
            DISCLAIMER, ONBOARDING, DECK -> null
            PERSONALIZATION -> ONBOARDING
            RECYCLE_BIN, SETTINGS, ALBUM_VIEW, OTHER_ALBUMS, SEARCH -> DECK
            ABOUT, SUPPORT, STATISTICS, VIBRATION_SOUND, DISPLAY_SETTINGS, OCR_INDEX, TAG_ORGANIZE, TOP_LARGE_FILES,
            REMINDER_SETTINGS, HIDDEN_ALBUMS, PRIVACY_POLICY, TUTORIAL -> SETTINGS
            NAS_SYNC -> SETTINGS
            // 历史报告是从同步页点进去的：背景与返回都回同步页，回设置页会让人以为跳了两级。
            NAS_HISTORY -> NAS_SYNC
            // 四份 NAS 清单与隔离区现在都在「图库」里（与浏览其它文件夹同一套页面），
            // 返回就回图库，而不是回到同步设置 —— 用户是从图库点进来的。
            QUARANTINE, NAS_ONLY, PHONE_ONLY, SIZE_MISMATCH, NAS_DUPLICATE, DUPLICATE_LIST -> DECK
        }
}
