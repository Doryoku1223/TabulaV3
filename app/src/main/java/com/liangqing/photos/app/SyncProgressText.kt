package com.liangqing.photos.app

/** 忙态文案按阶段分开，别再让「执行删除」和「扫描」长得一模一样。 */
fun SyncUiState.progressText(): String = when (this) {
    is SyncUiState.Scanning -> when (phase) {
        SyncPhase.SCAN -> "扫描中…"
        SyncPhase.EXECUTE -> "正在执行本轮同步…"
        SyncPhase.REBASE -> "正在重建基线（不删任何东西）…"
        SyncPhase.CLEANUP -> "正在清理历史积压…"
        SyncPhase.RELEASE -> "正在执行逐项放行…"
    }
    else -> ""
}
