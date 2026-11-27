package com.liangqing.photos.app

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * 忙态文案按阶段分开，别再让「执行删除」和「扫描」长得一模一样。
 *
 * task: i18n-cleanup —— 纯函数拿不到 Context，改成返回资源键（null = 不在扫描忙态），
 * 由 UI 层 `stringResource` 解析。文案在 `strings_i18n_tail3.xml`。
 */
@StringRes
fun SyncUiState.progressTextRes(): Int? = when (this) {
    is SyncUiState.Scanning -> when (phase) {
        SyncPhase.SCAN -> R.string.sync_prog_scan
        SyncPhase.EXECUTE -> R.string.sync_prog_execute
        SyncPhase.REBASE -> R.string.sync_prog_rebase
        SyncPhase.CLEANUP -> R.string.sync_prog_cleanup
        SyncPhase.RELEASE -> R.string.sync_prog_release
    }
    else -> null
}
