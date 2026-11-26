package com.liangqing.photos.ui

/**
 * r877：NAS 牌堆**回执**的类型与停留时长策略（纯函数 + 枚举，可单测）。
 *
 * ## 为什么要有这个文件
 * 改之前，回执类型是靠**文案前缀**推出来的：
 * `text.startsWith("已撤销") -> "undone"`、`text.contains("移入隔离区") -> "quarantined"`……
 * 这套写法有两个致命问题：
 * 1. **措辞一改就静默失效**：多语言把文案换成 `Undone` 之后，判定全部落空、窗口时长集体退化成
 *    默认 2.5s，而**没有任何测试会红**；
 * 2. 连中文内部改文案（r775 就改过一次）也会踩，属于潜伏的定时炸弹。
 *
 * 现在类型随消息一起显式传递（[NasReceipt.kind]），文案只用于**显示**。
 * 旧的字符串判定保留为 [fromLegacyText]，仅作兜底（例如调用方只给了文本）。
 *
 * ## 时长口径（r690 / r694 / r776 的历史结论，别改着玩）
 * - `QUARANTINED` 6s：隔离成功带「撤销」，给足反应时间；
 * - `CLASSIFIED` **4s**：比 `UndoSnackbar` 自己的 3s 长 —— 归档是**靠超时提交**的，
 *   先清掉回执就等于把"确认归档"这一步吞掉（只入队、文件不复制）；
 * - `UNDONE` 3s：撤销后的确认帧，够看清"文件已放回原位"；
 * - 其余 2.5s：纯提示。
 */
enum class NasReceiptKind {
    /** 没有回执。 */
    NONE,
    /** 撤销成功（"已撤销"）。 */
    UNDONE,
    /** 归类到图集（"已添加到「X」"）—— 超时才提交归档。 */
    CLASSIFIED,
    /** 手机那一张上滑进了回收站（r724 的延迟提交）。 */
    RECYCLED,
    /** NAS 项移入隔离区。 */
    QUARANTINED,
    /** 纯提示（范围已放大等），不带撤销。 */
    OTHER
}

/** 回执的显示文本 + 类型。文本只用于渲染，**逻辑一律看 [kind]**。 */
data class NasReceipt(val kind: NasReceiptKind, val text: String)

object NasReceiptPolicy {

    /** 这条回执能不能撤销。 */
    fun undoable(kind: NasReceiptKind): Boolean =
        kind == NasReceiptKind.CLASSIFIED ||
            kind == NasReceiptKind.RECYCLED ||
            kind == NasReceiptKind.QUARANTINED

    /** 回执停留时长（毫秒）。 */
    fun dwellMs(kind: NasReceiptKind): Long = when (kind) {
        NasReceiptKind.QUARANTINED -> 6_000L
        NasReceiptKind.CLASSIFIED -> 4_000L
        NasReceiptKind.UNDONE -> 3_000L
        else -> 2_500L
    }

    /**
     * 兜底：调用方只给了文本时按关键字猜类型。
     *
     * ⚠️ 新代码**不要**再走这里 —— 显式传 [NasReceiptKind]。它存在只是为了兼容
     * 尚未改造的调用点，以及保证"文案改成英文后"至少不会崩（会退化成 OTHER）。
     */
    fun fromLegacyText(text: String?): NasReceiptKind = when {
        text.isNullOrBlank() -> NasReceiptKind.NONE
        text.startsWith("已撤销") -> NasReceiptKind.UNDONE
        text.startsWith("已添加到") -> NasReceiptKind.CLASSIFIED
        text.startsWith("已移入回收站") -> NasReceiptKind.RECYCLED
        text.contains("移入隔离区") -> NasReceiptKind.QUARANTINED
        else -> NasReceiptKind.OTHER
    }
}
