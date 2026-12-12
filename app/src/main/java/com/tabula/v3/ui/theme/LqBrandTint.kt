package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r972：**第三方品牌色**（只有「赞助/支持」页在用）。
 *
 * ## 为什么不进 LqIconTint
 *
 * [LqIconTint] 是「分类色」——设置页每行图标一种色相，取值可以随设计改（iOS 系统色）。
 * 这两个不是我们的色：微信绿、支付宝蓝是对方品牌手册里的固定值，改了就是「长得不像」，
 * 也不能因为换风格就跟着换。所以单独一个对象，注释里写明归属。
 *
 * ## 页面怎么写
 *
 * 原来写 `color = Color(0xFF07C160) // 微信绿`，现在写 `LqBrandTint.WeChatGreen`。
 */
object LqBrandTint {

    /** 微信品牌绿（`support_wechat_label` 那个标签）。 */
    val WeChatGreen = Color(0xFF07C160)

    /** 支付宝品牌蓝（`support_alipay_label` 那个标签）。 */
    val AlipayBlue = Color(0xFF1677FF)
}
