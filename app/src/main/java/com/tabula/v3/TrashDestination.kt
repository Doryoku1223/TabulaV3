// task: main-split —— 从 MainActivity.kt 原样搬出（纯搬移，语义与注释一字未改）。
package com.tabula.v3

/** 回收站「彻底删除」的去向。 */
enum class TrashDestination {
    /** 直接删掉，不留后路。 */
    DIRECT,

    /** 进系统「最近删除」，30 天内还能从系统相册捞回。 */
    SYSTEM
}
