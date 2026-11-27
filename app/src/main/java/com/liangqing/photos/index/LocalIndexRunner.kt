package com.liangqing.photos.index

import android.content.Context
import com.liangqing.photos.ocr.OcrIndexer
import com.liangqing.photos.ocr.OcrIndexRepository
import com.liangqing.photos.vision.VisionIndexer
import com.liangqing.photos.vision.VisionIndexRepository
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.lang.ref.WeakReference

/**
 * r592（用户报障「本地索引还是不会自己在后台索引，需要手动开启，离开『本地索引』的
 * 设置页面就暂停了」）：索引任务的**进程级**执行器。
 *
 * 病根不在索引器本身，而在归属：
 * - 手动「开始建立索引」原来跑在 `rememberCoroutineScope()` 上 —— 那个作用域绑的是
 *   **设置页这个 Composable**，一离开页面组合就被销毁、协程被取消。用户看到的就是
 *   「离开页面就暂停」，且必须每次回来手动点一次。
 * - 冷启动的后台续跑循环在 MainActivity 里另起一套，两边各自 new 一个 ML Kit 识别器，
 *   手动任务一起跑就是两个识别器同时推理（r558 实测过并发明显发热）。
 *
 * 现在全部收进这里：
 * 1. 自己的 [scope] 挂 `SupervisorJob`，**不随任何页面销毁**（进程活着就继续跑）；
 * 2. 一把 [lock] 串行化「手动全量」与「后台顺手补」，任意时刻只有一个识别器在工作；
 * 3. [state] 用 StateFlow 暴露进度，设置页订阅即可 —— 离开再回来能看到进度还在走。
 *
 * 刻意**不**做前台 Service / 通知：索引是尽力而为的缓存重建，进程被系统回收后
 * 下次冷启动会接着补（索引本来就按 key+size 幂等），不值得为它占一条常驻通知。
 */
object LocalIndexRunner {

    /** 两套索引。 */
    enum class Kind { OCR, VISION }

    /**
     * 当前任务快照。
     *
     * @param running 手动任务是否在跑（后台补跑不算 —— 那个没有「停止」按钮的意义）。
     * @param kind 手动任务当前在哪一类。
     * @param done / total 手动任务的进度。
     * @param lastResult 上一轮手动任务的结束语（完成/停止/出错）。
     * @param lastResultKind 那条回执属于哪一类 —— 页面上两段各显示各的，
     *   否则「文字索引跑完」的回执会同时出现在场景识别段里，看着像两边都完成了。
     */
    data class State(
        val running: Boolean = false,
        val kind: Kind? = null,
        val done: Int = 0,
        val total: Int = 0,
        val lastResult: String? = null,
        val lastResultKind: Kind? = null
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** 只持有 applicationContext 的弱引用：单例不该把 Activity 钉在内存里。 */
    private var appContext: WeakReference<Context>? = null

    private var manualJob: Job? = null

    private fun app(context: Context): Context {
        val cached = appContext?.get()
        if (cached != null) return cached
        val app = context.applicationContext
        appContext = WeakReference(app)
        return app
    }

    /**
     * 手动全量建索引（设置页按钮）。
     *
     * **立刻返回**，任务跑在进程级作用域里；调用方订阅 [state] 看进度。
     * 已在跑时直接忽略（防连点开两份）。
     */
    fun startManual(context: Context, images: List<ImageFile>, kind: Kind) {
        if (manualJob?.isActive == true) return
        val app = app(context)
        // 快照一份：调用方传的是 Compose 里读到的列表，任务活得比页面久，不能持它的引用语义。
        val snapshot = images.toList()
        if (snapshot.isEmpty()) return
        manualJob = scope.launch {
            val result = runCatching {
                // 先排队拿锁，拿到才把状态切成「手动在跑」——否则后台补跑那一轮
                // 会在等待期间继续往 state 里写自己的进度，设置页的进度条会跳来跳去。
                lock.withLock {
                    _state.value = State(
                        running = true,
                        kind = kind,
                        total = snapshot.count { !it.isVideo },
                        lastResult = null
                    )
                    runAll(app, snapshot, kind) { done, total ->
                        _state.value = _state.value.copy(done = done, total = total)
                    }
                }
            }
            // task: i18n-batch —— 回执是用户可见文案，就地用 applicationContext 解析
            // （这里已经拿到 app，不必改 State 的结构；lastResult 仍是 String）。
            val hint = result.fold(
                onSuccess = { n -> app.getString(R.string.lir_added_done, n) },
                onFailure = { e ->
                    if (e is kotlinx.coroutines.CancellationException) {
                        app.getString(R.string.lir_stopped)
                    } else {
                        app.getString(
                            R.string.lir_interrupted,
                            e.message ?: app.getString(R.string.lir_unknown_error)
                        )
                    }
                }
            )
            _state.value = State(running = false, lastResult = hint, lastResultKind = kind)
        }
    }

    /** 停止手动任务（已写库的行保留）。 */
    fun stopManual() {
        manualJob?.cancel()
        manualJob = null
    }

    /** 清掉上一轮的回执文字（设置页清空索引时用）。 */
    fun clearResult() {
        _state.value = _state.value.copy(lastResult = null)
    }

    /**
     * 后台补一轮（冷启动续跑 / 相册变化后补）。
     *
     * 与手动任务共用一把锁：手动任务在跑时这里会**排队等**，不会并发开第二个识别器。
     * 后台补跑**不写 [state]**（它是静默的，没有「停止」按钮的意义）。
     *
     * @return 两类各自新处理的张数，调用方据此判断**各自**有没有追平。
     *   r592 修的真 bug：原来只回一个总数，调用方拿「总数 < 两档预算之和」判追平 ——
     *   一旦文字索引先跑完（OCR 回 0、场景回 200），总数 200 < 500 就被判成「已追平」，
     *   于是挂起等 10 分钟信号，场景索引以 **200 张/10 分钟** 的速度爬（正常 200 张/32 秒），
     *   用户看到的就是「不开手动就永远不动」。现在按类分别判。
     */
    suspend fun runBackgroundRound(
        context: Context,
        images: List<ImageFile>,
        pruneMissing: Boolean = true
    ): RoundResult {
        val app = app(context)
        val snapshot = images.toList()
        if (snapshot.isEmpty()) return RoundResult(0, 0)
        return lock.withLock {
            val ocr = runCatching {
                OcrIndexer.indexPending(app, snapshot, pruneMissing = pruneMissing)
            }.getOrDefault(0)
            val vision = runCatching {
                VisionIndexer.indexPending(app, snapshot, pruneMissing = pruneMissing)
            }.getOrDefault(0)
            RoundResult(ocr, vision)
        }
    }

    /** 一轮后台补的结果（两类分开，判追平必须分开判）。 */
    data class RoundResult(val ocr: Int, val vision: Int)

    /**
     * r924：相册变了就重取一份池子。
     *
     * 用 `getAllImages()`（只查图片表）而不是 Activity 的 `loadAllData()`：
     * 两个索引器都只处理 `!isVideo`，视频本来就不进队；轻查询约 0.3–0.7 s（2.7 万张），
     * 只在观察者报脏时跑一次，不占常驻成本。
     *
     * 失败不清脏标志（下次 media 变化 / 下次启动再试）—— 静默失败比"以为刷新过"安全。
     */
    private suspend fun refreshPoolIfDirty(app: Context) {
        if (!mediaDirty) return
        val fresh = runCatching {
            com.tabula.v3.data.repository.LocalImageRepository(app).getAllImages()
        }.getOrNull() ?: return
        mediaDirty = false
        if (fresh.isEmpty()) return
        pool = fresh
        // 用 Log.w：release 的 -assumenosideeffects 会剥掉 v/d/i，P0-2 的可观测性缺口就在这里，
        // 这条是 release 里唯一能证明"池子刷新过"的证据。
        // 开发日志用 ASCII：新增中文字面量会撞 I18nBaselineTest（开发者消息本就不该进资源）。
        android.util.Log.w("LqIndex", "media changed, index pool refreshed: ${fresh.size} photos")
    }

    // ── 后台续跑循环（r592：从 MainActivity 的 LaunchedEffect 搬进来）──
    //
    // 为什么必须搬：那段循环原来写在 `TabulaApp` 的 `LaunchedEffect(Unit)` 里，绑的是
    // **Activity 的 composition**。用户按返回键退出 App、或系统回收 Activity，composition
    // 一销毁协程就被取消 —— 实测日志直接打「The coroutine scope left the composition」。
    // 用户报的「不会自己在后台索引」根子就在这：索引只在 App 前台时活着。
    // 现在循环挂在 [scope]（进程级 SupervisorJob）上，Activity 死不死都不影响。

    /** 最新一份图库（由 Activity 在 allImages 变化时推过来）。 */
    @Volatile
    private var pool: List<ImageFile> = emptyList()

    /**
     * r924（P0-2 的 OCR 复验撞出来的）：MediaStore 变了，[pool] 却可能还是旧的。
     *
     * 病根：`allImages` 只在「权限变化 / 显式刷新 / resume 时列表为空」这三条路上重载，
     * **相册里新增一张照片不会让它重载** ⇒ Activity 推给这里的 pool 也不含新图。
     * 循环里的 ContentObserver 只负责唤醒，不换池子 ⇒ 新图永远等不到索引
     * （r922 release 实测的「推图后搜索无命中、mlkit .so 计数 0」就是这条：
     * 没有待索引项时 `OcrIndexer` 在 `getClient(...)` 之前就 return 了，推理链压根不会加载）。
     *
     * 现在观察者只置这个标志，循环在开跑前自己用轻查询拉一份新池子（不依赖 Activity）。
     */
    @Volatile
    private var mediaDirty = true

    /** Activity 每次 allImages 变化调一次；循环下一轮就吃到新池子。 */
    fun updatePool(images: List<ImageFile>) {
        pool = images
    }

    private var backgroundJob: Job? = null

    /**
     * 确保后台续跑循环活着（幂等，Activity 每次启动都可以调）。
     *
     * 行为：OCR 300 张 + 场景 200 张一轮，轮间歇 5 秒让路 CPU；两类都追平后挂起，
     * 等 MediaStore 变化信号（10 分钟兜底自查一次），一有增删立刻补一轮。
     */
    fun ensureBackgroundLoop(context: Context) {
        if (backgroundJob?.isActive == true) return
        val app = app(context)
        backgroundJob = scope.launch {
            val resolver = app.contentResolver
            val observer = object : android.database.ContentObserver(
                android.os.Handler(android.os.Looper.getMainLooper())
            ) {
                override fun onChange(selfChange: Boolean, uri: android.net.Uri?) {
                    // 批量导入时 onChange 会连发几十次，这里只投一个信号，合并交给消费侧；
                    // 同时置脏 —— 下一轮开跑前会重取一份池子，否则新照片永远进不了索引队列。
                    mediaDirty = true
                    wake.tryEmit(Unit)
                }
            }
            runCatching {
                resolver.registerContentObserver(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    true,
                    observer
                )
            }
            try {
                // 首帧池子还空：先自己拉一份（不依赖 Activity 那份 allImages），拉不到再等。
                while (pool.isEmpty() && isActive) {
                    refreshPoolIfDirty(app)
                    if (pool.isNotEmpty()) break
                    kotlinx.coroutines.delay(1_000)
                }
                while (isActive) {
                    // 退到后台就让路：挂起等回前台（否则满速推理会饿死主线程，实测 ANR 被杀进程）
                    while (!appForeground && isActive) {
                        kotlinx.coroutines.withTimeoutOrNull(600_000) { wake.first() }
                    }
                    if (!isActive) break
                    // r924：相册有变化就先换池子，再跑这一轮（否则新图在这一轮里根本不存在）。
                    refreshPoolIfDirty(app)
                    val round = runBackgroundRound(app, pool, pruneMissing = true)
                    val ocrCaughtUp = round.ocr < OcrIndexer.DEFAULT_BUDGET
                    val visionCaughtUp = round.vision < VisionIndexer.DEFAULT_BUDGET
                    if (ocrCaughtUp && visionCaughtUp) {
                        // 追平：挂起等相册变化（10 分钟兜底自查，防某些 ROM 吞掉 onChange）
                        kotlinx.coroutines.withTimeoutOrNull(600_000) { wake.first() }
                        // 防抖：批量导入时 onChange 连发，等 2 秒让这一批落定
                        kotlinx.coroutines.delay(2_000)
                    } else {
                        kotlinx.coroutines.delay(5_000)
                    }
                }
            } finally {
                runCatching { resolver.unregisterContentObserver(observer) }
            }
        }
    }

    /** 相册变化的唤醒信号（extraBufferCapacity=1 保证 tryEmit 不丢首帧）。 */
    private val wake = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** 测试与调试用：主动催一轮，不必等 MediaStore 事件。 */
    fun poke() {
        wake.tryEmit(Unit)
    }

    /**
     * App 是否在前台（Activity onStart / onStop 维护）。
     *
     * r592 实测教训：把循环搬到进程级之后，**按 HOME 退到后台时索引仍在满速跑**，
     * 模拟器上直接吃到 232% CPU，主线程被饿死 ⇒ 切后台那一刻
     * `ANR in com.liangqing.photos (Input dispatching timed out, hasFocus=false)` ⇒ 进程被系统杀掉。
     * 也就是说「后台继续索引」如果不管住 CPU，反而会让索引本身被打断得更彻底。
     *
     * 现在的口径（对应用户报的「离开『本地索引』设置页就暂停」）：
     * - **离开设置页 / 换页面 / 进别的 App 界面** → 继续跑（这才是用户要的）；
     * - **整个 App 退到后台（onStop）** → 让路，挂起等回前台。索引是尽力而为的缓存重建，
     *   不值得为它把主线程卡死、被系统杀进程。
     */
    @Volatile
    private var appForeground = true

    fun setAppForeground(foreground: Boolean) {
        appForeground = foreground
        if (foreground) wake.tryEmit(Unit)
    }

    private suspend fun runAll(
        context: Context,
        images: List<ImageFile>,
        kind: Kind,
        onProgress: (done: Int, total: Int) -> Unit
    ): Int = when (kind) {
        Kind.OCR -> OcrIndexer.indexAll(
            context = context,
            images = images,
            repository = OcrIndexRepository.of(context),
            onProgress = onProgress
        )
        Kind.VISION -> VisionIndexer.indexAll(
            context = context,
            images = images,
            repository = VisionIndexRepository.of(context),
            onProgress = onProgress
        )
    }
}
