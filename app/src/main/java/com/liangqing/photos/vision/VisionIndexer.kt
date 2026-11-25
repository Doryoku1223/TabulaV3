package com.liangqing.photos.vision

import android.content.Context
import android.net.Uri
import android.util.Log
import com.liangqing.photos.index.IndexFreshness
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * r558：照片场景/物品标签索引器（本地 ML Kit，400+ 类，不联网）。
 *
 * 与文字索引（[com.liangqing.photos.ocr.OcrIndexer]）同一套结构，但两件事不同：
 * 1. **标签只能是英文**（模型固定英文标签集），中文查询靠 [VisionQueryMap] 展开；
 * 2. 单张更快（约 50–80ms）但信息更粗（只有 400 类，认不出细粒度）。
 *
 * 同样的三件维护：按拍摄时间倒序建（最近优先）、文件大小变了重跑、删照片清行。
 */
object VisionIndexer {

    private const val TAG = "LqVision"

    /** 每个进程顺手补多少张。比文字索引的 300 小：标签识别更耗电，冷启动别跑太久。 */
    const val DEFAULT_BUDGET = 200

    /** 每张最多留几个标签：太多会把「water」这种泛标签塞满，搜索噪音大。 */
    const val MAX_LABELS = 5

    /** 置信度门槛：低于 0.5 的标签基本是噪音（真机上调过，0.55 命中率与噪音平衡最好）。 */
    const val CONFIDENCE = 0.55f

    /**
     * 解码长边上限（像素）。
     *
     * r558 实测**推翻了我自己的假设**：原图 `InputImage.fromFilePath` 解码约 6.7 张/秒，
     * 降采样到 640 长边后 7.5 张/秒 —— 只快了 12%，**瓶颈是 ML Kit 推理本身、不是解码**。
     * 保留降采样只为压内存峰值（原图解码更容易 OOM），别指望它大幅提速。
     * 全量 2.5 万张 ≈ 55 分钟，所以文案写的是「建议插电时跑」。
     */
    private const val TARGET_EDGE = 640

    /** 清理准入线，同文字索引：少于这么多张时认为列表没加载完，不动手。 */
    const val PRUNE_MIN_TOTAL = 100

    /** r592：与文字索引同一条让路节奏（见 OcrIndexer 的同名常量注释）。 */
    private const val YIELD_EVERY = 10

    private const val YIELD_PAUSE_MS = 15L

    fun indexableCount(images: List<ImageFile>): Int = images.count { !it.isVideo }

    /** 待识别张数（不含视频；已识别且文件没变过的算已完成）。r850：判定与文字索引同一处（IndexFreshness）。 */
    fun pendingCount(images: List<ImageFile>, indexedSizes: Map<String, Long>): Int =
        images.count { !it.isVideo && IndexFreshness.needsIndex(indexedSizes[it.key], it.size) }

    suspend fun indexPending(
        context: Context,
        images: List<ImageFile>,
        budget: Int = DEFAULT_BUDGET,
        repository: VisionIndexRepository = VisionIndexRepository.of(context),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        /** 只有传**完整图库**的调用方可以置 true（相册页传的是子集，会误删）。 */
        pruneMissing: Boolean = false
    ): Int = run(context, images, budget, repository, onProgress, pruneMissing)

    suspend fun indexAll(
        context: Context,
        images: List<ImageFile>,
        repository: VisionIndexRepository = VisionIndexRepository.of(context),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Int = run(context, images, Int.MAX_VALUE, repository, onProgress, pruneMissing = true)

    private suspend fun run(
        context: Context,
        images: List<ImageFile>,
        budget: Int,
        repository: VisionIndexRepository,
        onProgress: (done: Int, total: Int) -> Unit,
        pruneMissing: Boolean
    ): Int = withContext(Dispatchers.IO) {
        if (budget <= 0) return@withContext 0
        val candidates = images
            .filter { !it.isVideo }
            .sortedByDescending { it.dateTaken ?: it.dateModified }
        if (candidates.isEmpty()) return@withContext 0

        if (pruneMissing && candidates.size >= PRUNE_MIN_TOTAL) {
            val present = candidates.mapTo(HashSet(candidates.size)) { it.key }
            runCatching { repository.pruneMissing(present) }
                .onSuccess { removed -> if (removed > 0) Log.i(TAG, "清理已删照片的标签 $removed 条") }
                .onFailure { Log.w(TAG, "清理标签失败：${it.message}") }
        }

        val indexedSizes = repository.indexedSizes()
        // r676：口径升级后旧行按预算重扫（不清库）。
        val stale = runCatching { repository.staleKeys() }.getOrDefault(emptySet())
        val pending = // r850（P1-05）：与 pendingCount 同一条规则（此前这里是第二份拷贝，护栏抓出来的）。
        candidates.filter { IndexFreshness.needsIndex(indexedSizes[it.key], it.size) || it.key in stale }.take(budget)
        if (pending.isEmpty()) return@withContext 0

        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(CONFIDENCE).build()
        )
        var done = 0
        onProgress(0, pending.size)
        try {
            for ((i, image) in pending.withIndex()) {
                coroutineContext.ensureActive()
                val read = runCatching { label(context, labeler, image.uri) }
                    .onFailure { Log.w(TAG, "标签失败 ${image.displayName}: ${it.message}") }
                    .getOrNull()
                // 认不出东西也写一行空标签：否则每轮都重试同一张，白烧电（与文字索引同一条规矩）。
                repository.save(image.key, read?.labels.orEmpty(), image.size, read?.confidence ?: 0.0)
                done++
                onProgress(done, pending.size)
                // r592：与文字索引同一条让路机制 —— 图像推理同样会吃满 4 核，
                // 主线程被饿死就是 ANR 杀进程（实测）。
                if (i % YIELD_EVERY == YIELD_EVERY - 1) {
                    kotlinx.coroutines.yield()
                    kotlinx.coroutines.delay(YIELD_PAUSE_MS)
                }
            }
        } finally {
            runCatching { labeler.close() }
        }
        done
    }

    private suspend fun label(context: Context, labeler: ImageLabeler, uri: Uri): LabelRead {
        // 先降采样再推理；解不出来（HEIF 等）才退回按文件路径解码，不因为一张怪格式就整批失败。
        val bitmap = runCatching { smallBitmap(context, uri) }.getOrNull()
        val input = if (bitmap != null) {
            InputImage.fromBitmap(bitmap, 0)
        } else {
            InputImage.fromFilePath(context, uri)
        }
        val results = awaitTask(labeler.process(input)).take(MAX_LABELS)
        // r676：保留标签里的最高置信度，给「场景」结果的排序用。
        return LabelRead(
            labels = results.map { it.text },
            confidence = results.maxOfOrNull { it.confidence.toDouble() } ?: 0.0
        )
    }

    private data class LabelRead(val labels: List<String>, val confidence: Double)

    /** 按 [TARGET_EDGE] 长边降采样解码（inSampleSize 只读一次 bounds，不整图解码）。 */
    private fun smallBitmap(context: Context, uri: Uri): android.graphics.Bitmap? {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= TARGET_EDGE) sample *= 2
        val opts = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        return context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, opts)
        }
    }

    /** ML Kit 的 GMS `Task` 桥接（不引 play-services 协程库，与 OcrIndexer 同一写法）。 */
    private suspend fun <T> awaitTask(task: com.google.android.gms.tasks.Task<T>): T =
        suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
}
