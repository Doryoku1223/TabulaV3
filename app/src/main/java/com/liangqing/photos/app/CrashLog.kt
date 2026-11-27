package com.liangqing.photos.app

import android.content.Context
import android.os.Build
import android.util.Log
import com.tabula.v3.R
import com.tabula.v3.data.preferences.AppPreferences
import com.tabula.v3.data.repository.CardPlaceResolver
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 应用内崩溃记录。
 *
 * 存在的理由：本项目反复出现"只有真机才会暴露"的缺陷（明文 HTTP、主线程网络、Geocoder 抛 Error），
 * 而设备经常不在手边、拿不到 `adb logcat`，导致只能凭症状猜成因。把最后一次未捕获异常落到应用私有
 * 目录，下次启动就能在界面上看到并复制出来。
 *
 * 只记录，不吞：写完仍然把异常交回原来的默认处理器，让系统照常弹崩溃框、照常写 logcat。
 */
object CrashLog {

    private const val TAG = "CrashLog"
    private const val FILE_NAME = "last-crash.txt"
    private const val MAX_FRAMES = 18
    private const val MAX_CAUSE_DEPTH = 10

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(appContext, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    /**
     * 启动看门狗：**只有当上次崩溃确实发生在地点解析这条链上**，才把「显示地点」关掉。
     *
     * 之前是无条件关：只要崩过一次（哪怕崩溃原因是视频封面缓存 OOM，早已在 r36 修好），
     * 之后每次启动都会把开关重新关掉 —— 用户设过的开关被静默改掉，功能看起来"永远不生效"，
     * 诊断里却是"无失败记录"，因为解析代码根本没机会跑。
     *
     * 处理后会在崩溃记录里写一行标记：同一份记录只处理一次，否则旧记录会一直生效。
     *
     * @return 是否为了恢复可启动而自动关掉了某个开关。
     */
    fun recoverUnbootableState(context: Context): Boolean {
        val appContext = context.applicationContext
        val crash = read(appContext) ?: return false
        if (crash.contains(TAG_ALREADY_HANDLED)) return false

        val prefs = AppPreferences(appContext)
        val causedByLocation = LOCATION_CRASH_MARKERS.any { crash.contains(it) }
        if (!prefs.showCardLocation || !causedByLocation) return false

        prefs.showCardLocation = false
        runCatching {
            file(appContext).appendText(
                // task: mediainfo-sheet-crashlog —— 只有 TAG_ALREADY_HANDLED 是判据，
                // 紧跟其后的说明文字是给人看的，可以随语言走资源。
                "\n\n$TAG_ALREADY_HANDLED\n" +
                    appContext.getString(R.string.crash_watchdog_location_disabled) + "\n"
            )
        }
        return true
    }

    private const val TAG_ALREADY_HANDLED = "[看门狗已处理]"

    /** 只有这些调用栈出现时，才认为崩溃与地点解析有关。 */
    private val LOCATION_CRASH_MARKERS = listOf(
        "CardPlaceResolver",
        "ExifGps",
        "ExifInterface",
        "Geocoder"
    )

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)

    /**
     * 文件管理器能翻到的位置（应用专属外部目录，无需存储权限）。
     * 私有 filesDir 不接 adb 是读不出来的，所以同一份内容必须往这里也写一份。
     */
    fun externalLogFile(context: Context): File? = runCatching {
        val dir = context.getExternalFilesDir(null) ?: return@runCatching null
        File(dir, FILE_NAME)
    }.getOrNull()

    fun externalLogPath(context: Context): String =
        externalLogFile(context)?.absolutePath ?: context.getString(R.string.crash_external_storage_unavailable)

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val stamp = com.tabula.v3.ui.util.LqDateFormat.full(System.currentTimeMillis())
        val text = buildString {
            // task: mediainfo-sheet-crashlog —— 这段会显示在「关于」页并被复制出去，字段名随语言。
            appendLine(context.getString(R.string.crash_field_time, stamp))
            appendLine(context.getString(R.string.crash_field_version, versionLabel(context)))
            appendLine(
                context.getString(
                    R.string.crash_field_device,
                    "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                )
            )
            appendLine(context.getString(R.string.crash_field_thread, thread.name))
            appendLine()
            appendLine(renderChain(error))
        }
        runCatching { file(context).writeText(text) }
        // 两处都写：私有目录给 App 内界面用，外部目录给你用文件管理器直接拷出来。
        runCatching { externalLogFile(context)?.writeText(text) }
        Log.e(TAG, "已记录未捕获异常；副本在 ${externalLogPath(context)}")
    }

    /**
     * 一路追 cause，否则只看到外层包装异常，真正的原因被埋在里面。
     *
     * 用深度上限而不是"cause === current" 判断：JDK 禁止自引用 cause（getCause 是 final，
     * initCause(this) 直接抛异常），但两个异常互相 initCause 是合法的，那会构成无限循环。
     */
    internal fun renderChain(error: Throwable): String = buildString {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < MAX_CAUSE_DEPTH) {
            if (depth > 0) appendLine("Caused by:")
            appendLine("${current.javaClass.name}: ${current.message}")
            val frames = current.stackTrace
            frames.take(MAX_FRAMES).forEach { appendLine("    at $it") }
            if (frames.size > MAX_FRAMES) appendLine("    … 另有 ${frames.size - MAX_FRAMES} 帧")
            current = current.cause
            depth++
        }
        if (current != null) appendLine("… cause 链超过 $MAX_CAUSE_DEPTH 层，已截断")
    }

    fun read(context: Context): String? = runCatching {
        file(context).takeIf { it.exists() }?.readText()
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { file(context).delete() }
        runCatching { externalLogFile(context)?.delete() }
    }

    /**
     * 可复制的诊断信息。
     *
     * 密码**绝不进剪贴板**：这段文字会被粘贴到聊天里给别人看。共享名与路径保留，
     * 因为它们本身就是排查必需、且不含凭证。
     */
    @Suppress("SpreadOperator") // getString(id, vararg) 只能展开数组，不是代码缺陷
    fun diagnostics(context: Context): String {
        val prefs = NasPreferences(context)
        return buildString {
            // task: mediainfo-sheet-crashlog —— 本函数产物会粘进聊天给人看，字段名随语言；
            // 只有「看门狗已处理」判据留在代码里（见 TAG_ALREADY_HANDLED）。
            appendLine(context.getString(R.string.crash_diag_title))
            appendLine(context.getString(R.string.crash_field_version, versionLabel(context)))
            appendLine(
                context.getString(
                    R.string.crash_field_device,
                    "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                )
            )
            appendLine()
            appendLine(context.getString(R.string.crash_diag_webdav, prefs.endpoint))
            appendLine(context.getString(R.string.crash_diag_account, prefs.username))
            appendLine(
                context.getString(
                    R.string.crash_diag_password,
                    if (prefs.password.isEmpty()) {
                        context.getString(R.string.crash_diag_password_unset)
                    } else {
                        context.getString(R.string.crash_diag_password_hidden)
                    }
                )
            )
            appendLine(context.getString(R.string.crash_diag_share_name, prefs.shareName))
            appendLine(context.getString(R.string.crash_diag_photos_backup_path, prefs.photosBackupRelativePath))
            appendLine(context.getString(R.string.crash_diag_quarantine_path, prefs.quarantineRelativePath))
            appendLine(
                context.getString(
                    R.string.crash_diag_photos_root,
                    prefs.configuredPhotosRoot()?.value ?: context.getString(R.string.crash_diag_unresolved)
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_quarantine_root,
                    prefs.configuredQuarantineRoot()?.value ?: context.getString(R.string.crash_diag_unresolved)
                )
            )
            appendLine()
            appendLine(
                context.getString(
                    R.string.crash_diag_policy,
                    prefs.policy().phoneDelete,
                    prefs.policy().nasDelete,
                    // resource 里是 %3$s（原字符串模板直接内插 Boolean 会自动 toString）
                    prefs.policy().allowBulkMirror.toString()
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_location_toggle,
                    if (com.tabula.v3.data.preferences.AppPreferences(context).showCardLocation) {
                        context.getString(R.string.crash_diag_on)
                    } else {
                        context.getString(R.string.crash_diag_off)
                    }
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_media_location,
                    if (CardPlaceResolver.hasLocationPermission(context)) {
                        context.getString(R.string.crash_diag_permission_granted)
                    } else {
                        context.getString(R.string.crash_diag_permission_denied)
                    }
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_place_failure,
                    CardPlaceResolver.lastFailure ?: context.getString(R.string.crash_diag_no_failure)
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_last_outcome,
                    CardPlaceResolver.lastOutcome ?: context.getString(R.string.crash_diag_not_parsed)
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_exif_stage,
                    com.tabula.v3.data.repository.ExifGps.lastStage
                        .ifBlank { context.getString(R.string.crash_diag_not_run) }
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_place_detail,
                    CardPlaceResolver.lastDetail?.joinToString(" / ")
                        ?: context.getString(R.string.crash_diag_not_parsed)
                )
            )
            appendLine()
            appendLine(
                context.getString(
                    R.string.crash_diag_trash_check,
                    com.liangqing.photos.trash.SystemTrashCheck.lastOutcome?.summary()
                        ?: context.getString(R.string.crash_diag_trash_check_not_run)
                )
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_last_delete,
                    com.liangqing.photos.trash.SystemTrashCheck.lastAttempt?.summary()
                        ?: context.getString(R.string.crash_diag_last_delete_none)
                )
            )
            appendLine()
            // r264 / G18：指纹整库失败过去只能靠 adb 翻 prefs 才发现，这段让他粘一次诊断就能看见。
            val backfill = com.tabula.v3.data.cache.HashBackfillProgress(context).snapshot()
            // task: i18n-tail-3：策略只给资源键 + 参数，这里解析成一行诊断原文。
            val backfillLine = com.tabula.v3.data.cache.HashBackfillPolicy.diagnosticsLine(
                backfill.running,
                backfill.computed,
                backfill.failed,
                backfill.reason
            )
            appendLine(
                context.getString(
                    R.string.crash_diag_hash_backfill,
                    context.getString(backfillLine.resId, *backfillLine.args.toTypedArray())
                )
            )
            appendLine()
            appendLine(context.getString(R.string.crash_diag_last_crash_title))
            appendLine(read(context) ?: context.getString(R.string.crash_diag_no_crash))
        }
    }

    private fun versionLabel(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (build ${info.longVersionCode})"
    }.getOrElse { context.getString(R.string.crash_diag_unknown) }
}
