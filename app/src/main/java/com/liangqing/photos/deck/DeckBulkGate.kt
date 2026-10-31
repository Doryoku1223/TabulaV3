package com.liangqing.photos.deck

/**
 * 牌堆里一次处置的批量闸门。
 *
 * 沿用现有「大批量放行」的语义：超过阈值时先停下让人确认，而不是滑多少算多少。
 * 单独成纯函数，是因为"什么时候该拦"必须能被单测钉死 —— 这类闸门写松了，
 * 一次误滑就会带走一整批文件。
 */
object DeckBulkGate {

    /** 单次处置超过这个条数就要先确认。与 `SyncPolicy.scaleCap` 同源，默认 300。 */
    const val DEFAULT_THRESHOLD: Int = 300

    data class Verdict(
        val allowed: Boolean,
        /** true 表示需要用户额外确认一次。 */
        val needsConfirmation: Boolean,
        val message: String?
    )

    /**
     * @param count 本次要处置的条数
     * @param allowBulk 用户在同步页是否已打开「大批量放行」
     * @param threshold 阈值
     * @param isRestoreOnly 本次是否只有"放回隔离区"这一类动作。
     *   放回是可逆的、而且是把东西救回来，不该被大批量闸门拦住 —— 拦住只会让人无法恢复。
     */
    fun evaluate(
        count: Int,
        allowBulk: Boolean,
        threshold: Int = DEFAULT_THRESHOLD,
        isRestoreOnly: Boolean = false
    ): Verdict {
        if (count <= 0) return Verdict(allowed = false, needsConfirmation = false, message = "没有要处理的项。")
        if (isRestoreOnly) return Verdict(allowed = true, needsConfirmation = false, message = null)
        if (count <= threshold) return Verdict(allowed = true, needsConfirmation = false, message = null)
        if (allowBulk) return Verdict(allowed = true, needsConfirmation = false, message = null)
        return Verdict(
            allowed = false,
            needsConfirmation = true,
            message = "这次要处理 $count 项，超过 $threshold 项的批量保护。确认后才会继续。"
        )
    }
}
