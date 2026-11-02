package com.liangqing.photos.trash

import android.content.ContentResolver
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import com.liangqing.photos.trash.SystemTrashCheck.Verdict

/**
 * 系统「最近删除」自检。
 *
 * 为什么需要它：用户从 App 回收站点「经系统最近删除」后，条目从 App 里消失了，
 * 但小米相册的「最近删除」里看不到。有两种完全不同的解释 ——
 * ① 文件其实进了系统回收站（`is_trashed=1`），只是厂商相册不列它；
 * ② trash 请求根本没生效，文件被直接删了或原地没动。
 * 光看界面分不出来，必须直接查 MediaStore。
 *
 * 注意：Android 11+ 的 MediaStore 查询**默认排除已进回收站的条目**，
 * 必须显式声明 `QUERY_ARG_MATCH_TRASHED = MATCH_ONLY`，否则这里永远查到 0，
 * 会把"其实成功了"误报成"没生效" —— 那比不查更糟。
 */
object SystemTrashCheck {

    enum class Verdict { NOT_RUN, FAILED, FOUND, EMPTY }

    data class Report(
        val verdict: Verdict,
        val trashedCount: Int = 0,
        /** 照片/视频分开计：厂商相册的「最近删除」常常只列照片，混在一起数会对不上账。 */
        val imageCount: Int = 0,
        val videoCount: Int = 0,
        val samples: List<String> = emptyList(),
        val error: String? = null
    ) {
        /** 界面行内只看这一句；完整清单走 `summary()`（展开区与诊断信息用）。 */
        fun headline(): String = when (verdict) {
            Verdict.NOT_RUN -> "尚未自检"
            Verdict.FAILED -> "查询失败：$error"
            Verdict.EMPTY -> "系统最近删除 0 项 —— 「经系统最近删除」没有生效"
            Verdict.FOUND -> "系统最近删除 $trashedCount 项（照片 $imageCount · 视频 $videoCount）"
        }

        /** 界面与诊断共用这一句话，避免两处各写一套说法。 */
        fun summary(): String = when (verdict) {
            Verdict.NOT_RUN -> "尚未自检"
            Verdict.FAILED -> "查询失败：$error"
            Verdict.EMPTY -> "系统最近删除里 0 项 —— App 的「经系统最近删除」没有生效"
            Verdict.FOUND -> buildString {
                append("系统最近删除 $trashedCount 项（照片 $imageCount · 视频 $videoCount）")
                if (samples.isNotEmpty()) {
                    append("\n")
                    append(samples.joinToString("、"))
                    if (trashedCount > samples.size) append(" …共 $trashedCount 项")
                }
                append("\nMediaStore 层面成功，是相册 App 没列出来")
            }
        }
    }

    /** 上一次结果：诊断信息里要带，没跑过就写"没跑"，不拿空字符串糊过去。 */
    @Volatile
    var lastOutcome: Report? = null

    /**
     * 最近一次「彻底删除」的去向实验记录。
     *
     * 为什么要记：真机上出现过"选了移入系统最近删除，结果系统最近删除里没有；
     * 选了直接删除，反而进了最近删除"。代码里两个按钮的映射是对的，
     * 所以要么是厂商把两个 API 的实现换过了，要么是某条路径没走对 ——
     * 光看界面分不出来，只能把"这次用的哪个 API + 删前删后系统回收站各有几项"记下来。
     */
    data class TrashAttempt(
        val viaLabel: String,
        val items: Int,
        val before: Int?,
        val after: Int?,
        val apiOk: Boolean
    ) {
        fun summary(): String = buildString {
            append("刚删 $items 项（$viaLabel）：系统最近删除 ")
            append(before?.toString() ?: "?")
            append(" → ")
            append(after?.toString() ?: "?")
            append(
                when {
                    !apiOk -> "；接口调用失败"
                    before == null || after == null -> "；数量没查到，无法判断"
                    after > before -> "；★ 确实进了系统最近删除"
                    else -> "；★ 没有进系统最近删除"
                }
            )
        }
    }

    @Volatile
    var lastAttempt: TrashAttempt? = null

    /** 只查数量（删前/删后对比用），不写 lastOutcome —— 别让一次内部探测覆盖用户看到的结论。 */
    suspend fun count(resolver: ContentResolver): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching {
            var total = 0
            for (collection in listOf(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )) {
                val args = Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                }
                resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID), args, null)
                    ?.use { total += it.count }
            }
            total
        }.getOrNull()
    }

    /**
     * 判定纯函数：把"查到几条"翻译成结论。
     *
     * 单独抽出来是因为这条判断正是报障的关键 —— 0 条和查询失败在界面上长得一样，
     * 但含义相反：一个说明没生效，一个说明我们压根没查到证据。
     */
    fun verdictOf(count: Int?, error: String?): Report = when {
        error != null -> Report(Verdict.FAILED, error = error)
        count == null -> Report(Verdict.FAILED, error = "系统未返回计数")
        count <= 0 -> Report(Verdict.EMPTY)
        else -> Report(Verdict.FOUND, trashedCount = count)
    }

    suspend fun run(resolver: ContentResolver): Report {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return Report(Verdict.FAILED, error = "系统低于 Android 11，不支持媒体回收站")
        }
        val names = mutableListOf<String>()
        var total = 0
        var images = 0
        var videos = 0
        val error = runCatching {
            for ((collection, kind) in listOf(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "照片",
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "视频"
            )) {
                // 只要已回收的条目：默认查询会把它们整个排除掉。
                val args = Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                }
                // 参数顺序是 (uri, projection, queryArgs, cancellationSignal)：
                // ContentResolver 有好几个 query 重载，写反会被选到另一个签名上。
                resolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                    args,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        total++
                        if (kind == "照片") images++ else videos++
                        if (names.size < MAX_SAMPLES) {
                            names += (cursor.getString(0) ?: "(无名)") + "·$kind"
                        }
                    }
                }
            }
        }.exceptionOrNull()?.message

        val report = verdictOf(if (error == null) total else null, error)
            .copy(trashedCount = if (error == null) total else 0, imageCount = images, videoCount = videos, samples = names)
        lastOutcome = report
        return report
    }

    private const val MAX_SAMPLES = 20
}
