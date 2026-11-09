package com.tabula.v3.ui.components

import androidx.compose.ui.unit.dp

/**
 * 页面级横向几何的唯一来源（r306，用户 2026-11-09 拍板「全 APP 统一」）。
 *
 * **为什么顶栏下方的内容是 20dp，不是 16dp：**
 * 顶栏自身的内边距是 [TOP_BAR_HORIZONTAL] = 8dp，返回按钮是 48dp 触控盒里居中一枚 24dp 图标
 * ⇒ 箭头**字形的左缘**落在 `8 + (48 - 24) / 2 = 20dp`。
 * 顶栏下方的说明文字（四份 NAS 清单 + 隔离区共用的 `subtitle` 与 `notice`）如果还按 16dp，
 * 在同一屏里就会比箭头多探出去 4dp —— 这正是 r306 之前的状态，用户一眼看出来的
 * 「顶部小字和其他组件的边距没有统一」。
 *
 * 右侧同理：宫格/列表切换是 34dp 盒里 20dp 图标，字形右缘距右 `8 + (34 - 20) / 2 = 15dp`。
 * 说明文字取 20dp 对称值，比图标多缩 5dp；用户看过效果图后选了「左右都 20」这一版
 * （对称、好维护），所以**不要**为了「精确贴图标」把 end 单独改成 15dp。
 *
 * ⚠️ 19dp / 21dp 都不算「差不多」：[PageInsetsTest] 把这个值钉住了，改它要同时改测试。
 */
object PageInsets {

    /** 顶栏自身的横向内边距。8dp 是让 48dp 按钮里的 24dp 图标字形落在 20dp。 */
    val TOP_BAR_HORIZONTAL = 8.dp

    /** 顶栏下方内容的横向内边距 = 返回箭头字形左缘。四清单 / 隔离区的 subtitle 与 notice 一律用它。 */
    val CONTENT_HORIZONTAL = 20.dp
}
