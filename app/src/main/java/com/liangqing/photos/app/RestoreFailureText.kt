package com.liangqing.photos.app

import androidx.annotation.StringRes
import com.tabula.v3.R

/**
 * 放回失败的原因要能自助处理，不能只把 "HTTP 412" 原样甩给用户。
 *
 * `WebDavNasClient.move` 带 `Overwrite: F`：目标位置已有同名文件时服务器回 412，
 * 重试多少次都一样。文案必须说清"为什么"和"下一步"，否则用户只能反复点「还原」。
 *
 * task: i18n-tail-3：纯函数拿不到 Context，这里只给资源键；认不出的错误返回 null，
 * 由调用点原样透出服务器原文（那不是可翻译的文案）。
 */
@StringRes
fun restoreFailureRes(error: String): Int? = when {
    error.contains("412") -> R.string.restore_fail_412
    error.contains("409") -> R.string.restore_fail_409
    error.contains("403") -> R.string.restore_fail_403
    error.contains("404") -> R.string.restore_fail_404
    else -> null
}
