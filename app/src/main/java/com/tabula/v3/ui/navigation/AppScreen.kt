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
    SYSTEM_ALBUM_VIEW, // 系统相册视图
    VIBRATION_SOUND,     // 振动与声音
    DISPLAY_SETTINGS,    // 显示设置
    LAB,                 // 实验室
    REMINDER_SETTINGS,   // 提醒设置
    HIDDEN_ALBUMS,       // 隐藏与屏蔽图集管理
    NAS_SYNC,            // NAS 双向删除同步（连接、方向开关、预览闸门）
    QUARANTINE,          // NAS 隔离区浏览与逐项还原
    NAS_ONLY,            // 只存在于 NAS 的清单（全屏整理页）
    PHONE_ONLY,          // 只存在于手机的清单（全屏整理页）
    SIZE_MISMATCH,       // 同名不同大小的两组版本（全屏整理页）
    OTHER_ALBUMS,        // 其他图集（收纳的小图集）
    PRIVACY_POLICY,      // 隐私政策
    TUTORIAL             // 使用教程
}
