package com.liangqing.photos.ocr

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * r544：截图文字索引器。
 *
 * **只索引截图**，不碰全库：13k 张全量 OCR 要十几分钟且费电，而用户真正想搜的是
 * 「截图里的订单号 / 地址 / 聊天记录」。判定规则见 [isScreenshot]。
 *
 * 增量：每次只处理「还没索引过」的截图，每个进程最多 [DEFAULT_BUDGET] 张
 * （冷启动后顺手补一点，不阻塞任何界面）。已索引过的靠一次 key 查询跳过，
 * 所以重复调用很便宜。
 *
 * r551：**原预算 40 张/进程根本跑不完**（5961 张截图要 149 次冷启动，实测只索引到
 * 200 张 ≈ 3.4%），所以②预算提到 [DEFAULT_BUDGET]=300，③另给设置页一个可中断、带进度的
 * [indexAll] 全量入口。判定范围没变，仍然是「只截图」。
 */
object OcrIndexer {

    private const val TAG = "LqOcr"

    /**
     * 每个进程最多补多少张：一张约 80–200ms。
     *
     * r551 从 40 提到 300（≈30–60 秒，跑在 IO 线程不阻塞界面）。40 张的旧值意味着一万张
     * 截图要开几百次 App 才可能索引完，等于这个功能永远只有个零头可用。
     */
    const val DEFAULT_BUDGET = 300

    /** 这批里有多少张是「待索引的截图」（不含已索引、不含视频）。设置页显示总量用。 */
    fun pendingCount(images: List<ImageFile>, indexedKeys: Set<String>): Int =
        images.count { !it.isVideo && isScreenshot(it.relativePath, it.displayName) && it.key !in indexedKeys }

    /** 这批里一共有多少张截图（分母）。 */
    fun screenshotCount(images: List<ImageFile>): Int =
        images.count { !it.isVideo && isScreenshot(it.relativePath, it.displayName) }

    /**
     * 这条是不是「截图」。
     *
     * 只认两种信号（都不猜）：
     * - MediaStore 的 `RELATIVE_PATH` 里含 `screenshot`（系统截图默认落 `DCIM/Screenshots/`、
     *   部分机型落 `Pictures/Screenshots/`）；
     * - 文件名以 `Screenshot` 开头（截图被移动过、目录变了，但命名还留着）。
     */
    fun isScreenshot(relativePath: String?, displayName: String): Boolean {
        val path = relativePath.orEmpty()
        if (path.contains("screenshot", ignoreCase = true)) return true
        return displayName.startsWith("screenshot", ignoreCase = true)
    }

    /**
     * 补齐未索引的截图。
     *
     * @param budget 本次最多处理几张（默认 [DEFAULT_BUDGET]）；传 [Int.MAX_VALUE] 即全量。
     * @param onProgress 每处理完一张回调一次 `(已完成, 本批总数)`；用于设置页进度条。
     * @return 实际新索引的张数。
     */
    suspend fun indexPending(
        context: Context,
        images: List<ImageFile>,
        budget: Int = DEFAULT_BUDGET,
        repository: OcrIndexRepository = OcrIndexRepository.of(context),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Int = run(context, images, budget, repository, onProgress)

    /**
     * r551：一次性把所有待索引截图跑完（设置页「建立文字索引」用）。
     *
     * 与 [indexPending] 同一条实现，只是预算放到无边。协程取消即中断（离开页面就停，
     * 已写库的行保留，下次接着跑）。
     */
    suspend fun indexAll(
        context: Context,
        images: List<ImageFile>,
        repository: OcrIndexRepository = OcrIndexRepository.of(context),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Int = run(context, images, Int.MAX_VALUE, repository, onProgress)

    private suspend fun run(
        context: Context,
        images: List<ImageFile>,
        budget: Int,
        repository: OcrIndexRepository,
        onProgress: (done: Int, total: Int) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        if (budget <= 0) return@withContext 0
        val candidates = images.filter { !it.isVideo && isScreenshot(it.relativePath, it.displayName) }
        if (candidates.isEmpty()) return@withContext 0

        val indexed = repository.indexedKeys()
        val pending = candidates.filter { it.key !in indexed }.take(budget)
        if (pending.isEmpty()) return@withContext 0

        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        var done = 0
        onProgress(0, pending.size)
        try {
            for (image in pending) {
                // 离开页面 / 用户点停止 ⇒ 协程取消，这里立刻退出，已完成的行留在库里。
                coroutineContext.ensureActive()
                val text = runCatching { recognize(context, recognizer, image.uri) }
                    .onFailure { Log.w(TAG, "OCR 失败 ${image.displayName}: ${it.message}") }
                    .getOrNull()
                // 识别不出文字也写一行空串：否则每轮都会重试同一张，白烧电。
                repository.save(image.key, text.orEmpty(), image.size)
                done++
                onProgress(done, pending.size)
            }
        } finally {
            runCatching { recognizer.close() }
        }
        done
    }

    private suspend fun recognize(
        context: Context,
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        uri: Uri
    ): String {
        val input = InputImage.fromFilePath(context, uri)
        return awaitTask(recognizer.process(input)).text
    }

    /**
     * ML Kit 返回的是 GMS `Task`。不引 `kotlinx-coroutines-play-services`
     * （那会为了一个 await 多带一条 play-services 依赖链），这里手写一个最小桥接。
     */
    private suspend fun <T> awaitTask(task: com.google.android.gms.tasks.Task<T>): T =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
}
