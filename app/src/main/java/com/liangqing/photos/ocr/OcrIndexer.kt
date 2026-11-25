package com.liangqing.photos.ocr

import android.content.Context
import android.net.Uri
import android.util.Log
import com.liangqing.photos.index.IndexFreshness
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
 * r544 建立、r555 扩范围：照片文字索引器。
 *
 * **r555：判定范围从「只截图」扩到「全部手机照片」**（用户拍板）。原设计只索引截图，
 * 是怕一万多张全量 OCR 费电；但真机索引能跑完之后，瓶颈已不在耗时，而是「搜不到实拍里的
 * 合同/票据/门牌」。现在除视频外全部参与，**按拍摄时间倒序** —— 最近的照片先建，
 * 中途停下来也已经覆盖了最可能被搜的内容。
 *
 * 增量：每次只处理「还没索引过」的图片，每个进程最多 [DEFAULT_BUDGET] 张
 * （冷启动后顺手补一点，不阻塞任何界面）。已索引过的靠一次 key 查询跳过，
 * 所以重复调用很便宜；全量入口在设置页（[indexAll]，可中断、带进度）。
 */
object OcrIndexer {

    private const val TAG = "LqOcr"

    /**
     * 每个进程最多补多少张：一张约 80–200ms。
     *
     * r551 从 40 提到 300（≈30–60 秒，跑在 IO 线程不阻塞界面）。40 张的旧值意味着一万张
     * 截图要开几百次 App 才可能索引完，等于这个功能永远只有个零头可用。
     * r555 范围扩到全部照片后，冷启动这 300 张只算「顺手补」，全量仍走设置页入口。
     */
    const val DEFAULT_BUDGET = 300

    /**
     * 这批里有多少张「待索引」（不含视频；已索引且文件没变过的才算已索引）。
     *
     * r557：判定从「key 在不在库里」升级为「key 在库里 **且** 文件大小没变」——
     * 照片被编辑/替换后 size 会变，旧索引里的文字已经不是这张图上的字了，必须重跑。
     */
    fun pendingCount(images: List<ImageFile>, indexedSizes: Map<String, Long>): Int =
        // r850（P1-05）：判定收口到 IndexFreshness —— 与场景标签索引共用同一条规则。
        images.count { !it.isVideo && IndexFreshness.needsIndex(indexedSizes[it.key], it.size) }

    /**
     * 清理的准入线（r557）：少于这么多张可索引照片时，一律不做清理。
     *
     * 为什么要有这条：清理的语义是「图库里没有的都算删了」，一旦调用方给的是**子集**
     * （相册页只传当前相册）或列表还没加载完，就会把整库索引删空。调用方本来就要显式传
     * `pruneMissing = true` 才清，这条阈值是第二道保险（真机冷启动实测 allImages 是整体
     * 赋值、一次到位，但没有代码保证将来不会改成逐条追加）。
     */
    const val PRUNE_MIN_TOTAL = 100

    /**
     * r592（实测 ANR 后新增）：每处理这么多张就主动让一次 CPU。
     *
     * 病根：ML Kit 推理把 4 核全吃满（实测 232% CPU），主线程拿不到调度 ⇒
     * `Input dispatching timed out` ANR ⇒ 系统杀进程。索引是后台尽力而为的事，
     * 不该把前台操作卡死。20 张 ≈ 0.5 秒，让出 12ms 对总耗时几乎无感
     * （全量 2.7 万张多花约 16 秒），但足够主线程处理输入事件。
     */
    private const val YIELD_EVERY = 20

    private const val YIELD_PAUSE_MS = 12L

    /** 这批里一共有多少张可索引的图片（分母，不含视频）。 */
    fun indexableCount(images: List<ImageFile>): Int = images.count { !it.isVideo }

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
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        /**
         * 是否顺便清理「图库已经没有的照片」的索引行。
         * **只有传完整图库的调用方才可以置 true**（MainActivity 冷启动那份）；
         * 相册页传的是当前相册的子集，必须保持 false，否则会把别的相册索引删光。
         */
        pruneMissing: Boolean = false
    ): Int = run(context, images, budget, repository, onProgress, pruneMissing)

    /**
     * 一次性把所有待索引图片跑完（设置页「建立文字索引」用）。
     *
     * 与 [indexPending] 同一条实现，只是预算放到无边。协程取消即中断（离开页面就停，
     * 已写库的行保留，下次接着跑）。
     */
    suspend fun indexAll(
        context: Context,
        images: List<ImageFile>,
        repository: OcrIndexRepository = OcrIndexRepository.of(context),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Int = run(context, images, Int.MAX_VALUE, repository, onProgress, pruneMissing = true)

    private suspend fun run(
        context: Context,
        images: List<ImageFile>,
        budget: Int,
        repository: OcrIndexRepository,
        onProgress: (done: Int, total: Int) -> Unit,
        pruneMissing: Boolean
    ): Int = withContext(Dispatchers.IO) {
        if (budget <= 0) return@withContext 0
        // r555：除视频外全部参与，**最近的先建**（拍摄时间倒序，读不到拍摄时间退回修改时间）。
        // 这样即使全量跑到一半被中断，留下的是用户最可能搜的那批照片。
        val candidates = images
            .filter { !it.isVideo }
            .sortedByDescending { it.dateTaken ?: it.dateModified }
        if (candidates.isEmpty()) return@withContext 0

        // r557：删掉已不在图库里的索引行（第二道保险：少于 PRUNE_MIN_TOTAL 张时不动手，
        // 防止「列表还没加载完」被当成「用户把照片删光了」）。
        if (pruneMissing && candidates.size >= PRUNE_MIN_TOTAL) {
            val present = candidates.mapTo(HashSet(candidates.size)) { it.key }
            runCatching { repository.pruneMissing(present) }
                .onSuccess { removed -> if (removed > 0) Log.i(TAG, "清理已删照片的索引 $removed 条") }
                .onFailure { Log.w(TAG, "清理索引失败：${it.message}") }
        }

        // r557：文件大小变了（照片被编辑/替换/重新保存）也要重跑，否则搜到的是旧文字。
        // r676：索引口径升级（拼音/置信度列）后，旧行 indexVersion 落后也要按预算慢慢重扫 —— 不清库。
        val indexedSizes = repository.indexedSizes()
        val stale = repository.staleKeys()
        val pending = // r850（P1-05）：与 pendingCount 同一条规则（此前这里是第二份拷贝，护栏抓出来的）。
        candidates.filter { IndexFreshness.needsIndex(indexedSizes[it.key], it.size) || it.key in stale }.take(budget)
        if (pending.isEmpty()) return@withContext 0

        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        var done = 0
        onProgress(0, pending.size)
        try {
            for ((i, image) in pending.withIndex()) {
                // 离开页面 / 用户点停止 ⇒ 协程取消，这里立刻退出，已完成的行留在库里。
                coroutineContext.ensureActive()
                val read = runCatching { recognize(context, recognizer, image.uri) }
                    .onFailure { Log.w(TAG, "OCR 失败 ${image.displayName}: ${it.message}") }
                    .getOrNull()
                // 识别不出文字也写一行空串：否则每轮都会重试同一张，白烧电。
                repository.save(image.key, read?.text.orEmpty(), image.size, read?.confidence ?: 0.0)
                done++
                onProgress(done, pending.size)
                // r592（实测教训）：ML Kit 推理会把 4 核全吃满（真机/模拟器都实测到
                // 200%+ CPU），主线程被饿死 ⇒ `Input dispatching timed out` ANR ⇒
                // 系统直接杀进程，索引反而断得更彻底。
                // 每处理一批就主动让出一次，给主线程（滚动、点击、输入）留出调度窗口。
                if (i % YIELD_EVERY == YIELD_EVERY - 1) {
                    kotlinx.coroutines.yield()
                    kotlinx.coroutines.delay(YIELD_PAUSE_MS)
                }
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
    ): OcrRead {
        val input = InputImage.fromFilePath(context, uri)
        val result = awaitTask(recognizer.process(input))
        // r676：置信度取所有行的均值（Block 没有 confidence；Line 有）。排序用，缺省 0 不参与加权。
        val confidences = result.textBlocks.flatMap { it.lines }.map { it.confidence }.filter { it > 0f }
        val confidence = if (confidences.isEmpty()) 0.0 else confidences.average()
        return OcrRead(result.text, confidence)
    }

    private data class OcrRead(val text: String, val confidence: Double)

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
