package com.liangqing.photos.app

import android.content.Context
import android.os.Build
import android.util.Log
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
                "\n\n$TAG_ALREADY_HANDLED\n[启动看门狗] 上次崩溃发生在「元数据里显示地点」的解析链路上，" +
                    "已自动关闭以便恢复启动。可在 显示设置 → 卡片元数据 里重新打开。\n"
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
        externalLogFile(context)?.absolutePath ?: "(外部存储不可用)"

    private fun write(context: Context, thread: Thread, error: Throwable) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val text = buildString {
            appendLine("时间：$stamp")
            appendLine("版本：${versionLabel(context)}")
            appendLine("机型：${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("线程：${thread.name}")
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
    fun diagnostics(context: Context): String {
        val prefs = NasPreferences(context)
        return buildString {
            appendLine("=== 两清 诊断信息 ===")
            appendLine("版本：${versionLabel(context)}")
            appendLine("机型：${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine()
            appendLine("WebDAV 地址：${prefs.endpoint}")
            appendLine("账号：${prefs.username}")
            appendLine("密码：${if (prefs.password.isEmpty()) "(未设置)" else "(已设置，出于安全不导出)"}")
            appendLine("共享名：${prefs.shareName}")
            appendLine("相册备份相对路径：${prefs.photosBackupRelativePath}")
            appendLine("隔离区相对路径：${prefs.quarantineRelativePath}")
            appendLine("解析出的备份根：${prefs.configuredPhotosRoot()?.value ?: "(无法解析)"}")
            appendLine("解析出的隔离区根：${prefs.configuredQuarantineRoot()?.value ?: "(无法解析)"}")
            appendLine()
            appendLine("方向开关：手机删→${prefs.policy().phoneDelete}　NAS删→${prefs.policy().nasDelete}　大批量放行=${prefs.policy().allowBulkMirror}")
            appendLine("地点显示开关：${if (com.tabula.v3.data.preferences.AppPreferences(context).showCardLocation) "开" else "关"}")
            appendLine(
                "照片位置权限：" + if (CardPlaceResolver.hasLocationPermission(context)) {
                    "已授予"
                } else {
                    "未授予（系统会把 EXIF 里的 GPS 抹成 0）"
                }
            )
            appendLine("卡片地点解析：${CardPlaceResolver.lastFailure ?: "(无失败记录)"}")
            appendLine("最近一次地点结论：${CardPlaceResolver.lastOutcome ?: "(尚未解析)"}")
            appendLine("EXIF 解析停点：${com.tabula.v3.data.repository.ExifGps.lastStage.ifBlank { "(未运行)" }}")
            appendLine("地点逐级明细：${CardPlaceResolver.lastDetail?.joinToString(" / ") ?: "(尚未解析)"}")
            appendLine()
            appendLine(
                "系统最近删除自检：" +
                    (com.liangqing.photos.trash.SystemTrashCheck.lastOutcome?.summary() ?: "(未运行，去「回收站」页点「自检」)")
            )
            appendLine(
                "上次彻底删除去向：" +
                    (com.liangqing.photos.trash.SystemTrashCheck.lastAttempt?.summary() ?: "(本次会话还没做过彻底删除)")
            )
            appendLine()
            // r264 / G18：指纹整库失败过去只能靠 adb 翻 prefs 才发现，这段让他粘一次诊断就能看见。
            val backfill = com.tabula.v3.data.cache.HashBackfillProgress(context).snapshot()
            appendLine(
                "照片指纹（相似照片用）：" +
                    com.tabula.v3.data.cache.HashBackfillPolicy.diagnosticsLine(
                        backfill.running,
                        backfill.lastSuccess,
                        backfill.lastFailed,
                        backfill.lastReason
                    )
            )
            appendLine()
            appendLine("=== 上次崩溃 ===")
            appendLine(read(context) ?: "(无崩溃记录)")
        }
    }

    private fun versionLabel(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName} (build ${info.longVersionCode})"
    }.getOrElse { "未知" }
}
