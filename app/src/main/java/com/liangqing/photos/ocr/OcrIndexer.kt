package com.liangqing.photos.ocr

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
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
 */
object OcrIndexer {

    private const val TAG = "LqOcr"

    /** 每个进程最多补多少张：一张约 80–200ms，40 张 ≈ 4–8 秒，摊在后台不打扰。 */
    const val DEFAULT_BUDGET = 40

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
     * @return 实际新索引的张数。
     */
    suspend fun indexPending(
        context: Context,
        images: List<ImageFile>,
        budget: Int = DEFAULT_BUDGET,
        repository: OcrIndexRepository = OcrIndexRepository.of(context)
    ): Int = withContext(Dispatchers.IO) {
        if (budget <= 0) return@withContext 0
        val candidates = images.filter { !it.isVideo && isScreenshot(it.relativePath, it.displayName) }
        if (candidates.isEmpty()) return@withContext 0

        val indexed = repository.indexedKeys()
        val pending = candidates.filter { it.key !in indexed }.take(budget)
        if (pending.isEmpty()) return@withContext 0

        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        var done = 0
        try {
            for (image in pending) {
                val text = runCatching { recognize(context, recognizer, image.uri) }
                    .onFailure { Log.w(TAG, "OCR 失败 ${image.displayName}: ${it.message}") }
                    .getOrNull()
                // 识别不出文字也写一行空串：否则每轮都会重试同一张，白烧电。
                repository.save(image.key, text.orEmpty(), image.size)
                done++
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
