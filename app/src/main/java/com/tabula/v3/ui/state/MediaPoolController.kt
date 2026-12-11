package com.tabula.v3.ui.state

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.AlbumManager
import com.tabula.v3.data.repository.BucketMedia
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.data.repository.MediaLibraryRefresh
import com.tabula.v3.data.repository.MediaLibraryStamp
import com.tabula.v3.data.repository.RecycleBinManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * r960：**媒体池域的状态持有者** —— 第三块「积木」，形态照 `FeatureScanController` / `AlbumSessionController`。
 *
 * ## 这一层装什么
 *
 * 「这台手机上现在有哪些照片和视频、回收站里记了哪些、加载到哪一步」这一组状态，
 * 改造前全是 `TabulaApp` 里裸露的 `var`：**20 多处直接赋值**（图片池、待整理池、回收站记账
 * 分别被删除 / 还原 / 刷新 / 补视频 / 清原图等六七条路径各写一遍）。
 *
 * | 原来（`TabulaApp` 局部） | 现在 |
 * |---|---|
 * | `var allImages` + 8 处赋值 | `allImages` + `addVideosOf` / `removeImage` / `dropKeys` / `dropUris` / `replacePool` |
 * | `var imagesForSorting` + 6 处赋值 | `imagesForSorting`（与方法同上，两份列表始终同进同退） |
 * | `var deletedImages` + 8 处赋值 | `deletedImages` + `addToRecycleBin` / `removeFromRecycleBin` / `restoreToPool` |
 * | `var systemBuckets` | `systemBuckets`（只在加载 / 视频补入 / 相册同步三处变） |
 * | `var isLoading` / `var videosLoading` / `var albumReloadInFlight` | 三个同名状态 + `markLoading` / `markAlbumReloadStarted` |
 * | `var lastMediaStamp` / `var poolLoadedOnce` | 私有字段，外部只能问 `shouldReload(now)` |
 * | 75 行加载 `LaunchedEffect` 主体 | `suspend fun load(...)` |
 *
 * ## 刻意没搬的
 *
 * - **触发键**：`canReadVideos` / `permissionGrantTick` / `resumeReloadTick` / `featurePoolVersion` /
 *   `recommendModeRefreshKey` 都留在 `TabulaApp`。它们是「什么时候该重载」「重载完了要通知谁」，
 *   属于跨域接线，不是池子自己的状态（与 `FeatureScanController` 留下 `featurePoolVersion` 同理）。
 *   所以 `load()` 用两个回调把「池子换了」「照片+视频都到齐了」报回去。
 * - `albumManager` / `recycleBinManager`：数据层的家已经在它们身上。本类只持 `applicationContext`
 *   （活过 Activity 不能拿 Activity 的引用），这两个由 `load()` 每次传进来。
 *
 * ## 行为
 *
 * 逐字照搬原实现：照片先到先整理、视频后台补入且刻意不催刷新、`finally` 里收两个标志位、
 * 视频落地时用 `BucketMedia.withVideoCounts` 把张数一起对齐。一处都没改顺序。
 */
@Stable
class MediaPoolController(
    /** 只持 applicationContext：本类随 `remember` 活过一次 composition，可能活过 Activity。 */
    private val appContext: Context
) {

    /** 整理用的媒体列表（照片 + 视频混排；照片排除已归类到 Tabula 图集的那些）。 */
    var allImages by mutableStateOf<List<ImageFile>>(emptyList())
        private set

    /** 牌堆入口的池子（同样排除已归类的照片，视频全量）。 */
    var imagesForSorting by mutableStateOf<List<ImageFile>>(emptyList())
        private set

    /** App 回收站的记账列表（文件还在原处，只是被这层过滤掉）。 */
    var deletedImages by mutableStateOf<List<ImageFile>>(emptyList())
        private set

    /** 系统相册桶（带照片 + 视频张数）。 */
    var systemBuckets by mutableStateOf<List<LocalImageRepository.SystemBucket>>(emptyList())
        private set

    /** 整屏加载态（照片就绪即落 false，不等视频）。 */
    var isLoading by mutableStateOf(true)
        private set

    /** 视频还在后台补入 —— 牌堆底部那句轻提示用它。 */
    var videosLoading by mutableStateOf(false)
        private set

    /**
     * 「这一轮相册重读还在跑」—— 专给下拉刷新收尾用（r167）。
     * 不复用 [isLoading]：那个会驱动整屏加载态，图库主页刷新时不该闪一下。
     */
    var albumReloadInFlight by mutableStateOf(false)
        private set

    /** r925：上一次加载时媒体库的「代数」（MAX(_id)）。 */
    private var lastMediaStamp: MediaLibraryStamp? = null

    /** 首次加载不催批次刷新，避免开局闪一下。 */
    private var poolLoadedOnce = false

    /**
     * 记下「这一次加载时的代数」。读失败（null）时保留旧值 ——
     * 宁可少刷一次，也不要把一次 IO 失败变成每次 resume 都全量重载。
     */
    internal fun noteLoadedStamp(stamp: MediaLibraryStamp?) {
        if (stamp != null) lastMediaStamp = stamp
    }

    /**
     * r925：回到前台时判一次「相册有没有变过」，变了就把新代数记下来并返回 true。
     *
     * 顺序不可换：先判后记 —— 记完再判永远相等，新照片就永远看不见了。
     * 上一次为 null（还没加载过）时一律不报：启动本来就会加载一次。
     */
    fun shouldReload(current: MediaLibraryStamp?): Boolean {
        if (!MediaLibraryRefresh.shouldReload(lastMediaStamp, current)) return false
        lastMediaStamp = current
        return true
    }

    /** 下拉刷新发起前抢着置位（见 `onReloadAlbums` 的注释：LaunchedEffect 下一帧才跑）。 */
    fun markAlbumReloadStarted() {
        albumReloadInFlight = true
    }

    /** 相册页下拉刷新发起前抢着置位（同上）。 */
    fun markLoading() {
        isLoading = true
    }

    /** 软删记账：文件不动，只记进 App 回收站（调用方负责 `recycleBinManager` 落盘）。 */
    fun addToRecycleBin(images: List<ImageFile>, now: Long = System.currentTimeMillis()) {
        if (images.isEmpty()) return
        deletedImages = deletedImages + images.map { it.copy(deletedAt = now) }
    }

    /** 还原：先从回收站记账里摘掉这几条。 */
    fun removeFromRecycleBin(keys: Set<String>) {
        deletedImages = deletedImages.filterNot { it.key in keys }
    }

    /**
     * 还原时补回池子：软删期间它一直留在 [allImages] 里（只是被过滤掉），所以这里只补缺、不重复加。
     * [includeInSorting] = 该图是否不属于 Tabula 图集（图集里的照片不进待整理池）。
     */
    fun restoreToPool(image: ImageFile, includeInSorting: Boolean) {
        val back = image.copy(deletedAt = 0L)
        if (allImages.none { it.key == back.key }) allImages = allImages + back
        if (includeInSorting && imagesForSorting.none { it.key == back.key }) {
            imagesForSorting = imagesForSorting + back
        }
    }

    /** 牌堆上滑删除：从两份列表摘掉这一张，同时记进回收站。 */
    fun removeImage(image: ImageFile, now: Long = System.currentTimeMillis()) {
        allImages = allImages.filterNot { it == image }
        imagesForSorting = imagesForSorting.filterNot { it == image }
        deletedImages = deletedImages + image.copy(deletedAt = now)
    }

    /** 真删成功 / 遗留条目：三份列表一起摘掉这些 key（回收站 + 池子 + 待整理池）。 */
    fun dropKeys(keys: Set<String>) {
        deletedImages = deletedImages.filterNot { it.key in keys }
        allImages = allImages.filterNot { it.key in keys }
        imagesForSorting = imagesForSorting.filterNot { it.key in keys }
    }

    /** 按 URI 摘掉（「删除原图」路径按 uri 记账，不按 key）。 */
    fun dropUris(uris: Set<String>) {
        allImages = allImages.filterNot { it.uri.toString() in uris }
        imagesForSorting = imagesForSorting.filterNot { it.uri.toString() in uris }
    }

    /** 图集页「同步」：整池换成重读结果（含相册桶）。 */
    fun replacePool(
        all: List<ImageFile>,
        sorting: List<ImageFile>,
        buckets: List<LocalImageRepository.SystemBucket>
    ) {
        allImages = all
        imagesForSorting = sorting
        systemBuckets = buckets
    }

    /**
     * 重读一次媒体库（照片先到先整理，视频后台补入）。
     *
     * 原样搬自 `TabulaApp` 里那条 75 行的 `LaunchedEffect`：**不置 `isLoading = true`**
     * （这条路径也会被权限变更触发，置了会让本来能用的界面闪一下加载态；要加载态由发起刷新的地方自己置），
     * `finally` 里一定收掉两个标志位 —— 否则下拉刷新的圈会一直转。
     *
     * @param onPoolSwapped 换了池子（首次加载不触发）—— 调用方借此催一次牌堆批次刷新。
     * @param onPoolReady 照片 + 视频都落地了 —— 调用方借此推进跨域的「池子就绪代数」。
     */
    suspend fun load(
        canReadVideos: Boolean,
        albumManager: AlbumManager,
        recycleBinManager: RecycleBinManager,
        onPoolSwapped: () -> Unit = {},
        onPoolReady: () -> Unit = {}
    ) = coroutineScope {
        try {
            // r925：先记下"加载开始那一刻"的代数。加载期间如果又新增了照片，这条会落后于现实
            // ⇒ 下一次 resume 还能再触发一次重载（幂等），不会漏。
            val stampBeforeLoad = MediaLibraryRefresh.read(appContext)
            val repository = LocalImageRepository(appContext)
            videosLoading = canReadVideos
            val videosDeferred = async { if (canReadVideos) repository.loadVideos() else emptyList() }
            val loadResult = withContext(Dispatchers.IO) { repository.loadAllData() }
            // 回收站加载（与图集初始化无依赖，可并行）
            val deleted = withContext(Dispatchers.IO) { recycleBinManager.loadRecycleBin() }
            // 传入预加载的 bucket 数据，避免 AlbumManager 重复查询 MediaStore
            albumManager.initialize(preloadedBuckets = loadResult.systemBuckets)

            // 照片就绪：立即可以整理，不等视频
            allImages = loadResult.allImages
            // 读失败（null）时保留旧值：宁可少刷一次，也不要把一次 IO 失败变成每次 resume 都全量重载。
            noteLoadedStamp(stampBeforeLoad)
            imagesForSorting = loadResult.imagesExcludingTabula
            systemBuckets = loadResult.systemBuckets
            deletedImages = deleted
            isLoading = false

            // 换池子时 DeckScreen 只在当前批次空了以后才 refill，光靠 allImages 变化
            // 不会重取，所以催一次批次刷新 —— 和换推荐模式走同一条路。首次加载不催，避免开局闪一下。
            if (poolLoadedOnce) onPoolSwapped() else poolLoadedOnce = true

            // 视频后台补入。刻意不动 refreshKey：批次空了 DeckScreen 自己 refill，
            // 不打断用户正在整理的位置。
            val videos = videosDeferred.await()
            videosLoading = false
            if (videos.isNotEmpty()) {
                allImages = allImages + videos
                imagesForSorting = imagesForSorting + videos
                // 瓦片上的「N 张」必须和点进去的条目数同源：视频补进池子的同时把张数一起补上，
                // 否则外面写 2 张、点进去 4 个。首屏不等这一段（照片先到先整理），
                // 张数在视频落地那一刻对齐一次。
                val bucketsWithVideos = BucketMedia.withVideoCounts(
                    loadResult.systemBuckets,
                    BucketMedia.bucketNamesOf(videos)
                )
                systemBuckets = bucketsWithVideos
                albumManager.refreshAlbumsFromSystem(bucketsWithVideos)
            }
            // r201：照片 + 视频都在池子里了，才允许冷启动自动深扫评估一次。
            // 放在 try 末尾而不是 finally：加载中途失败时不该拿半截池子去扫。
            onPoolReady()
        } finally {
            // 出异常也必须收掉标志位 —— 否则下拉刷新的圈会一直转下去。
            isLoading = false
            // 相册重读收尾：等这个位的是图库主页的刷新圈（r167），异常路径也必须收到。
            albumReloadInFlight = false
        }
    }
}
