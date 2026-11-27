package com.tabula.v3.ui.screens

import android.graphics.Bitmap
import com.tabula.v3.ui.components.imageOrNull
import com.tabula.v3.ui.components.asViewerItem
import com.tabula.v3.ui.util.LqSizeFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.clickable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tabula.v3.ui.components.FilterDock
import com.tabula.v3.ui.components.LqConfirmDialog
import com.tabula.v3.ui.components.BatchActionItem
import com.tabula.v3.ui.components.FilterSectionSpec
import com.tabula.v3.ui.components.yearFilterSection
import com.tabula.v3.ui.components.MonthTimelinePolicy
import com.tabula.v3.ui.components.MonthTimelineRail
import com.tabula.v3.ui.components.ScrollbarProgress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import com.tabula.v3.ui.theme.LqFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.tabula.v3.R
import com.liangqing.photos.ui.CollectionEntry
import com.liangqing.photos.ui.CollectionFilter
import com.liangqing.photos.ui.CollectionFilters
import com.liangqing.photos.ui.CollectionSort
import com.liangqing.photos.ui.CollectionSorts
import com.liangqing.photos.ui.GridZoom
import com.liangqing.photos.ui.MediaViewMode
import com.liangqing.photos.ui.SelectionBadge
import com.liangqing.photos.ui.DurationBucket
import com.liangqing.photos.ui.SizeBucket
import com.liangqing.photos.ui.TimeBucket
import com.liangqing.photos.ui.ViewModeToggle
import com.liangqing.photos.ui.detectPinchToZoom
import com.liangqing.photos.ui.formatStamp
import com.liangqing.photos.ui.mimeFromName
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.model.MediaClassification
import com.tabula.v3.data.model.MediaFilter
import com.tabula.v3.data.model.SyncMode
import com.tabula.v3.di.CoilSetup
import com.tabula.v3.ui.components.AlbumEditDialog
import com.tabula.v3.ui.components.ShareIntents
import com.tabula.v3.ui.components.rememberShareLauncher
import com.tabula.v3.ui.components.SourceRect
import com.tabula.v3.ui.components.SwipeableViewerOverlay
import com.tabula.v3.ui.components.SwipeableViewerState
import com.tabula.v3.ui.components.VideoTileFrame
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.util.AlbumCountLabel
import com.tabula.v3.ui.util.StringDragSelectState
import com.tabula.v3.ui.util.gridDragHandlerString
import com.tabula.v3.ui.util.gridDragHandlerLongPress
import com.tabula.v3.ui.util.HapticFeedback
import com.tabula.v3.ui.util.ItemBounds
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.tabula.v3.ui.components.liquidglass.recordBackdrop
import com.tabula.v3.ui.components.rememberReduceMotion
import com.tabula.v3.ui.theme.LqColor

/**
 * 相册视图屏幕
 *
 * 展示所有自定义相册，点击进入相册内容。
 * 支持相册管理（新建、编辑、删除、排序）。
 *
 * 设计风格：
 * - 大卡片布局，突出视觉效果
 * - 渐变封面 + Emoji 图标
 * - 流畅的交互动画
 */

/** r577：收藏虚拟相册的固定 id——图库瓦片、相册页内容装载、统计口径共用这一个值。 */
internal const val FAVORITES_ALBUM_ID = "favorites"

/** r578：往年今天虚拟相册的固定 id（图库顶入口卡与相册页共用）。 */
internal const val MEMORIES_ALBUM_ID = "memories"

/**
 * r578：往年今天——取「今天这个日子」在过往年份拍下的照片。
 * 时间口径与分组/排序一致（dateTaken 优先，缺了退 dateModified）；
 * 只认**已过去**的年份（今年的今天还没发生）。纯函数可单测。
 */
internal fun memoriesOf(images: List<ImageFile>, nowMillis: Long): List<ImageFile> {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
    val month = cal.get(java.util.Calendar.MONTH)
    val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
    val thisYear = cal.get(java.util.Calendar.YEAR)
    return images.filter {
        // r583：时间戳过 normalizeMillis 纠偏闸（r186 机制）——DATE_TAKEN 在部分机型上
        // 本来就是毫秒，repo 层 millisOrNull 再 ×1000 会爆成 5 万年后（真机实测 58846-2-13），
        // 不纠偏 = 往年今天永远 0 命中。
        val m = java.util.Calendar.getInstance().apply {
            timeInMillis = com.tabula.v3.ui.screens.GalleryGrouping.normalizeMillis(it.dateTaken ?: it.dateModified)
        }
        m.get(java.util.Calendar.MONTH) == month &&
            m.get(java.util.Calendar.DAY_OF_MONTH) == day &&
            m.get(java.util.Calendar.YEAR) < thisYear
    }.sortedByDescending {
        com.tabula.v3.ui.screens.GalleryGrouping.normalizeMillis(it.dateTaken ?: it.dateModified)
    }
}

@Composable
@Suppress("UnusedParameter", "ComposeModifierMissing") // r522：UI 对称签名/演示组件，参数未用属 API 对称性，删参收益低于调用点改动面
fun AlbumViewScreen(
    // r811（性能审计 §五）：图集页三个页面级入参改不可变 —— 这一页每次刷新/切图集都整页重组。
    albums: ImmutableList<Album>,
    allImages: ImmutableList<ImageFile>,
    getImagesForAlbum: suspend (String) -> List<Long>,
    onCreateAlbum: (name: String, color: Long?, emoji: String?) -> Unit,
    onUpdateAlbum: (Album) -> Unit,
    onDeleteAlbum: (String) -> Unit,
    // r811：按 `ComposeParameterOrder` 真修 —— 这个无默认值的参数原来排在带默认值的参数之后
    // （一直被 baseline 压着，本轮改集合类型行号失位后报 Error）。调用点全是命名参数，挪位置零影响。
    onNavigateBack: () -> Unit,
    // r811：同上 —— 这一项带默认值，排在无默认值的 onCreateAlbum 之前同样违规，挪到 onNavigateBack 之后。
    getImageMappingsForAlbum: (suspend (String) -> List<Pair<Long, String>>)? = null,
    onHideAlbum: ((String) -> Unit)? = null,
    onUnhideAlbum: ((String) -> Unit)? = null,
    onExcludeFromRecommend: ((String, Boolean) -> Unit)? = null,  // 屏蔽/取消屏蔽图集
    isAlbumExcludedFromRecommend: ((String) -> Boolean)? = null,   // 检查图集是否被屏蔽
    initialAlbumId: String? = null,
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    playMotionSound: Boolean = false,
    motionSoundVolume: Int = 100,
    onMoveToAlbum: ((List<String>, String) -> Unit)? = null,
    onCopyToAlbum: ((List<String>, String) -> Unit)? = null,
    onDeleteImages: ((List<String>) -> Unit)? = null,
    /** r311：当前回收站里所有项的 key。软删文件留在盘上，MediaStore/DB 缓存都还能查到它们，
     *  相册页每次重建 albumImages（进页 / 下拉刷新 / 图集映射重读）都必须再过一遍这层过滤，
     *  否则「删了又回来」——r309 只在删除瞬间做了本地剔除，刷新重建路径漏了这层（用户 2026-11-09 复测实锤）。 */
    recycledKeys: ImmutableSet<String> = persistentSetOf(),
    /** 深扫缓存（实况/屏幕录制），传给相册内容页的细分筛选。null = 当不知道。 */
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup? = null,
    /** 下拉刷新：真的重读 MediaStore。null = 这页不支持。 */
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    /** 复制/移动兑现后由上层 +1，强制重读当前图集内容（原来只在 album.id 变化时读）。 */
    contentRefreshKey: Int = 0
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val context = LocalContext.current
    val contentResolver = context.contentResolver

    val backgroundColor = LqColor.background(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()

    // 查找当前相册
    // r577：收藏虚拟相册——不进 albums 列表（否则「归类到图集」选择器里会多一个假目标），
    // 只在这里合成。imageCount 不填（走 0）：空态判定 images.isEmpty() && imageCount==0
    // 恰好只在真空时成立；非空时 images 非空、走宫格。
    val favoritesVirtualAlbum = Album(
        id = FAVORITES_ALBUM_ID,
        name = stringResource(R.string.gallery_virtual_favorites),
        emoji = "❤️"
    )
    // r578：往年今天虚拟相册——与收藏同一模式，内容由 memoriesOf 在装载 effect 算出。
    val memoriesVirtualAlbum = Album(
        id = MEMORIES_ALBUM_ID,
        name = stringResource(R.string.gallery_virtual_memories),
        emoji = "📅"
    )
    val currentAlbum = when (initialAlbumId) {
        FAVORITES_ALBUM_ID -> favoritesVirtualAlbum
        MEMORIES_ALBUM_ID -> memoriesVirtualAlbum
        else -> remember(initialAlbumId, albums) { albums.find { it.id == initialAlbumId } }
    }

    // 状态
    var editingAlbum by remember { mutableStateOf<Album?>(null) }
    var viewerState by remember { mutableStateOf<SwipeableViewerState?>(null) }
    // r565（收藏夹第一刀）：收藏集状态包一层 mutableStateOf——SharedPreferences 不可观察，
    // 心形胶囊要靠这个状态重组变实/变空。持久化读写都走 favPrefs。
    val favPrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    var favoriteIds by remember { mutableStateOf(favPrefs.favoriteImageIds) }
    // r577：收藏虚拟相册——不进 albums 列表（否则「归类到图集」选择器里会多一个假目标），
    // 只在这里合成：名字/图标与其他瓦片一致，imageCount 跟随收藏集实时变化。
    // 声明顺序：favoriteIds 之后（imageCount 依赖它）。
    // r231：查看器单张的系统分享（这里只到覆盖层，网格/批量那条在 AlbumContentView 里）。
    val shareViewer = rememberShareLauncher()
    var albumImages by remember { mutableStateOf<List<ImageFile>>(emptyList()) }
    // r381：图集内容要等 DB 映射 + MediaStore 直查返回才填充，之前这一段宫格是整片空白。
    // 系统图集的 id 就是 BUCKET_DISPLAY_NAME（与 getMediaByBucket 同一口径），而 allImages
    // 已在内存里 —— 首帧直接按 bucket 过滤出一份「即时图」，等权威结果回来再换掉。
    val instantAlbumImages = remember(currentAlbum?.id, allImages, recycledKeys) {
        val album = currentAlbum ?: return@remember emptyList()
        com.liangqing.photos.recycle.RecycleVisibility.hide(
            allImages.filter { it.bucketDisplayName == album.id },
            recycledKeys
        )
    }
    // 只有权威加载完成后才用 albumImages（可能真为空），避免删空后又从 allImages 复活。
    var albumImagesLoaded by remember(initialAlbumId) { mutableStateOf(false) }

    // r309（用户报障「删除后照片还在，回收站里又有，要把回收站删掉再刷新图库才消失」）：
    // 多选删除（AlbumContentView 的确认回调）与大图手势删除以前**都只调外部软删**，
    // 大图那条只更新 viewerState（查看器内部序列），谁都不碰本页 albumImages ——
    // 而宫格 images 正是 albumImages（:331），全靠下面 LaunchedEffect(allImages) 那层间接过滤。
    // 一旦 allImages 没变 / effect 没触发，已删照片就一直留在宫格。
    // 这里在删除回调里做一次**本地乐观剔除**：纯展示态，不改删除语义、不自动重扫、
    // 不碰回收站记账；复用已被 RecycleVisibilityTest 钉住的 hide()。LaunchedEffect 保留作全局兜底。
    val handleDeleteImages: (List<String>) -> Unit = { keys ->
        onDeleteImages?.invoke(keys)
        if (keys.isNotEmpty()) {
            albumImages = com.liangqing.photos.recycle.RecycleVisibility.hide(albumImages, keys.toSet())
        }
    }

    // r179：下滑归类的待归类图与选图集弹窗开关
    var pendingClassifyImage by remember { mutableStateOf<ImageFile?>(null) }
    var showClassifyPicker by remember { mutableStateOf(false) }
    
    // 渐进式加载状态
    // r520（detekt 死码清理）：isLoadingMore 是上游 0203V1.0.0 带来的状态，git log -S
    // 实锤从未接线（分页走别的方式）；hasMoreImages 在用，保留。
    var hasMoreImages by remember { mutableStateOf(true) }
    
    // r347：`allImages` 是**全池**（真机上万条），建索引原来在组合期主线程做一次；
    // 它只有下面那段 IO 重建会用到，直接挪进 withContext(Dispatchers.IO) 里算。

    // 响应 allImages 变化：当图片被删除时，自动从 albumImages 中移除
    // 这解决了在图集中删除图片后不能实时刷新的问题
    LaunchedEffect(allImages) {
        if (albumImages.isNotEmpty()) {
            // 按 URI 认人：照片与视频是两张表、`_ID` 各自自增，按 id 判存在会让
            // 「刚被删掉的视频」因为和某张照片同号而留在列表里。
            val validKeys = allImages.mapTo(HashSet()) { it.key }
            val filteredImages = albumImages.filter { it.key in validKeys }
            // 只有在确实有图片被删除时才更新状态，避免不必要的重组
            if (filteredImages.size != albumImages.size) {
                albumImages = filteredImages
            }
        }
    }
    
    // 加载图片逻辑 - 优化版：渐进式加载 + Map 查找 + 协程取消检查
    // r311：recycledKeys 进 keys——回收站变化（删除/恢复/清空）时整表重载并重过滤，
    // 否则「删除→刷新→复活」在这条重建路径上必然复现（r309 只盖了删除瞬间）。
    // r546：两个 provider 是调用方每次重组新建的 lambda（捕获 albumManager 等），
    // 直接捕获会让 effect 一直用首次组合那份；onNavigateBack 同理。
    val latestGetMappings by androidx.compose.runtime.rememberUpdatedState(getImageMappingsForAlbum)
    val latestGetImages by androidx.compose.runtime.rememberUpdatedState(getImagesForAlbum)
    val latestNavigateBack by androidx.compose.runtime.rememberUpdatedState(onNavigateBack)

    LaunchedEffect(currentAlbum?.id, contentRefreshKey, recycledKeys) {
        if (currentAlbum?.id == FAVORITES_ALBUM_ID || currentAlbum?.id == MEMORIES_ALBUM_ID) {
            // r577/r578：收藏与往年今天的装载在下面专属 effect——这里早退，
            // DB 映射路径对虚拟相册会返回空集并覆盖掉正确内容。
            return@LaunchedEffect
        }
        if (currentAlbum != null) {
            // 重置加载状态
            hasMoreImages = true
            
            if (latestGetMappings != null) {
                // r315：DB 映射后的缺失项走 queryImageFromUri 逐条直查 MediaStore ——
                // 那是 binder IPC，原来整段跑在 LaunchedEffect 的主线程上下文里，
                // 缺项多的相册进页/刷新必掉帧。计算整体挪到 Dispatchers.IO，
                // 状态回写留在主线程；取消检查语义不变（isActive 穿透 withContext）。
                val rebuilt = withContext(Dispatchers.IO) {
                    // r347：全池 key 索引挪到这里算（原来在组合期主线程 remember）。
                    val imageMap = allImages.associateBy { it.key }
                    val mappings = latestGetMappings!!(currentAlbum.id)

                    // 协程取消检查：如果在获取 mappings 后协程已被取消，直接返回
                    if (!isActive) return@withContext null

                    // 使用 Map 进行 O(1) 查找，而非 O(n) 的 find
                    // 收集需要从 MediaStore 查询的 URI（不在 imageMap 中的）
                    val foundImages = mutableListOf<ImageFile>()
                    val missingUris = mutableListOf<android.net.Uri>()

                    for ((imageId, imageUri) in mappings) {
                        // 按 URI 而不是按 id 命中：映射里本来就存了 URI，而 imageMap 的键就是 URI 字符串。
                        // 用 id 查在照片/视频混池后会命中同号的另一张表，直接把错的那张当图集内容显示出来。
                        val image = imageMap[imageUri]
                        if (image != null) {
                            foundImages.add(image)
                        } else {
                            missingUris.add(android.net.Uri.parse(imageUri))
                        }
                    }

                    // 批量查询缺失的图片（限制批量大小避免 ANR）
                    val batchSize = 50
                    val queriedImages = mutableListOf<ImageFile>()
                    for (i in missingUris.indices step batchSize) {
                        // 协程取消检查：在每个批次前检查，避免已取消的协程继续执行耗时操作
                        if (!isActive) return@withContext null

                        val batch = missingUris.subList(i, minOf(i + batchSize, missingUris.size))
                        batch.mapNotNull { uri ->
                            queryImageFromUri(contentResolver, uri)
                        }.let { queriedImages.addAll(it) }
                    }

                    // 合并结果并去重 —— 按 URI：照片与视频同号是必然，按 id 去重会把
                    // 图集里的一对同号照片+视频吞掉一条，观感就是「混排还是没生效」。
                    (foundImages + queriedImages).distinctBy { it.key }
                } ?: return@LaunchedEffect

                albumImages = rebuilt
            } else {
                // 兼容旧的加载方式 - 也使用 Set 优化
                val imageIds = latestGetImages(currentAlbum.id).toSet()
                albumImages = allImages.filter { it.id in imageIds }
            }
            // r311：重建完成后必须再过一遍回收站过滤 —— 映射走 DB 缓存、缺项走
            // queryImageFromUri 直查 MediaStore，两条路都「看得见」软删文件（文件留在盘上），
            // 不过滤就是「删除→刷新→复活」。recycledKeys 已进本 effect 的 keys。
            albumImages = com.liangqing.photos.recycle.RecycleVisibility.hide(albumImages, recycledKeys)
            albumImagesLoaded = true
        } else {
            albumImages = emptyList()
            albumImagesLoaded = true
        }
    }

    // r577：收藏相册专属装载——内容=收藏集 ∩ 全量池（同 getImagesForAlbum 的 id 通路），
    // favoriteIds 变化即重读：查看器里取消收藏，宫格立即同步（与其他相册删除照片的行为对齐）。
    LaunchedEffect(initialAlbumId, favoriteIds, allImages, recycledKeys) {
        if (initialAlbumId != FAVORITES_ALBUM_ID) return@LaunchedEffect
        val ids = favoriteIds.mapNotNull { it.toLongOrNull() }.toSet()
        albumImages = com.liangqing.photos.recycle.RecycleVisibility.hide(
            allImages.filter { it.id in ids }, recycledKeys
        )
        albumImagesLoaded = true
    }

    // r578：往年今天专属装载——memoriesOf 过滤 + 回收站过滤，进页即算（纯内存，无 IO）。
    LaunchedEffect(initialAlbumId, allImages, recycledKeys) {
        if (initialAlbumId != MEMORIES_ALBUM_ID) return@LaunchedEffect
        albumImages = com.liangqing.photos.recycle.RecycleVisibility.hide(
            memoriesOf(allImages, System.currentTimeMillis()), recycledKeys
        )
        albumImagesLoaded = true
    }
    
    // 如果没有指定相册，直接退出
    LaunchedEffect(initialAlbumId) {
        if (initialAlbumId == null) {
            latestNavigateBack()
        }
    }

    // 返回拦截
    BackHandler(enabled = viewerState != null) {
        viewerState = null
    }

    // UI
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
    ) {
        if (currentAlbum != null) {
            // 直接显示详情
             AlbumContentView(
                album = currentAlbum,
                // r812：两份来源都是图集级（几百张）⇒ remember 住，别每次重组复制。
                images = remember(albumImagesLoaded, albumImages, instantAlbumImages) {
                    (if (albumImagesLoaded) albumImages else instantAlbumImages).toImmutableList()
                },
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                isDarkTheme = isDarkTheme,
                showHdrBadges = showHdrBadges,
                showMotionBadges = showMotionBadges,
                onImageClick = { image, sourceRect, sortedList ->
                    val index = sortedList.indexOf(image).coerceAtLeast(0)
                    viewerState = SwipeableViewerState(
                        items = sortedList.map { it.asViewerItem() },
                        initialIndex = index,
                        sourceRect = sourceRect
                    )
                },
                onEditClick = { editingAlbum = currentAlbum },
                // 根据相册是否隐藏，显示隐藏或取消隐藏选项
                onHideClick = if (!currentAlbum.isHidden) onHideAlbum?.let { callback -> 
                    { callback(currentAlbum.id); onNavigateBack() }
                } else null,
                onUnhideClick = if (currentAlbum.isHidden) onUnhideAlbum?.let { callback ->
                    { callback(currentAlbum.id) }
                } else null,
                onExcludeFromRecommend = onExcludeFromRecommend?.let { callback ->
                    { excluded: Boolean -> callback(currentAlbum.id, excluded) }
                },
                isExcludedFromRecommend = isAlbumExcludedFromRecommend?.invoke(currentAlbum.id) ?: false,
                // onUpdateAlbum 是非空参数（r207 清理恒真判空警告），直接给 lambda。
                onSetCover = { imageId ->
                    val updatedAlbum = currentAlbum.copy(coverImageId = imageId)
                    onUpdateAlbum(updatedAlbum)
                },
                onNavigateBack = onNavigateBack,
                albums = albums,
                allImages = allImages,
                onMoveToAlbum = onMoveToAlbum,
                onCopyToAlbum = onCopyToAlbum,
                // r309：换成包装过的回调，删完立刻把选中项从本页 albumImages 摘掉。
                // 保持 null 语义 —— AlbumContentView 用它决定要不要显示「删除」按钮。
                onDeleteImages = if (onDeleteImages != null) handleDeleteImages else null,
                featureLookup = featureLookup,
                onRefresh = onRefresh,
                refreshing = refreshing
            )
        } else {
             // Loading state
             Box(Modifier.fillMaxSize())
        }
        
        // 查看器 - 支持左右滑动切换图片
        viewerState?.let { state ->
            SwipeableViewerOverlay(
                viewerState = state,
                onDismiss = { viewerState = null },
                showHdr = showHdrBadges,
                showMotionPhoto = showMotionBadges,
                playMotionSound = playMotionSound,
                motionSoundVolume = motionSoundVolume,
                // r231：查看器单张分享（本地张）。
                onShare = { item ->
                    item.imageOrNull?.let { image -> shareViewer(listOf(ShareIntents.targetOf(image))) }
                },
                // r565：收藏切换——写偏好+更新状态两步，心形随 favoriteIds 重组。
                isFavorite = { item -> item.imageOrNull?.id?.toString() in favoriteIds },
                onToggleFavorite = { item ->
                    item.imageOrNull?.let { image ->
                        val id = image.id.toString()
                        val next = if (id in favoriteIds) favoriteIds - id else favoriteIds + id
                        favPrefs.favoriteImageIds = next
                        favoriteIds = next
                        // r577：收藏相册内取消收藏 → 宫格即时摘除（与相册删除照片同一反馈节奏）；
                        // 摘空了就关查看器（列表空态接管）。
                        if (currentAlbum?.id == FAVORITES_ALBUM_ID) {
                            val remaining = albumImages.filterNot { it.id == image.id }
                            albumImages = remaining
                            if (remaining.isEmpty()) viewerState = null
                        }
                    }
                },
                // r179 牌堆同款手势：上滑软删（与多选删除同一链路），下滑归类（复用复制到图集）。
                onDelete = { item ->
                    item.imageOrNull?.let { image ->
                        // r309：除了下面的 viewerState，也要同步摘掉宫格 albumImages，
                        // 否则「大图里删了、退出查看器宫格还在」。
                        if (onDeleteImages != null) handleDeleteImages(listOf(image.key))
                        // 从查看器列表摘掉这张；删空了就关查看器
                        val remaining = state.items.filterNot { it.key == image.key }
                        viewerState = if (remaining.isEmpty()) null
                        else state.copy(items = remaining)
                    }
                },
                onClassify = { item ->
                    item.imageOrNull?.let { image ->
                        pendingClassifyImage = image
                        showClassifyPicker = true
                    }
                }
            )
        }
    }

    // r179：下滑归类的选图集弹窗（复用 AlbumPickerDialog + 复制到图集链路，带 Toast 反馈）
    if (showClassifyPicker && pendingClassifyImage != null) {
        AlbumPickerDialog(
            albums = albums,
            allImages = allImages,
            title = stringResource(R.string.gallery_classify_picker_title),
            onAlbumSelected = { targetAlbumId ->
                pendingClassifyImage?.let { onCopyToAlbum?.invoke(listOf(it.key), targetAlbumId) }
                pendingClassifyImage = null
                showClassifyPicker = false
            },
            onDismiss = {
                pendingClassifyImage = null
                showClassifyPicker = false
            },
            isDarkTheme = isDarkTheme
        )
    }
    
     // 编辑相册对话框
    editingAlbum?.let { album ->
        // r799：重名判定只要名字列表，`remember(albums)` 转一次（别每帧 map 出新 List）。
        val existingAlbumNames = remember(albums) { albums.map { it.name }.toImmutableList() }
        AlbumEditDialog(
            isEdit = true,
            initialName = album.name,
            initialColor = album.color,
            initialEmoji = album.emoji,
            existingAlbumNames = existingAlbumNames,
            onConfirm = { name, color, emoji ->
                onUpdateAlbum(album.copy(name = name, color = color, emoji = emoji))
                editingAlbum = null
            },
            onDismiss = { editingAlbum = null }
        )
    }

}

/**
 * r347 / U2：相册内容的派生管线快照。
 *
 * 这条管线（建 key 索引 → 逐条造 CollectionEntry → 筛选 → 排序 → 分组 cells →
 * 月份索引）成本全是 O(图集张数)，原来整条在组合期主线程跑：2000 张的图集实测
 * 冻住一帧 **4950ms**（4 张的图集 105ms），用户看到的就是「点瓦片进浏览页卡住、
 * 图片越多越明显」。现在整体挪到 [Dispatchers.Default]，组合期只读结果。
 *
 * [source] 认的是输入列表身份：同一个图集换筛选/排序时保留上一版结果（不闪空），
 * 换了图集立即失效（绝不把上一个图集的 cells 闪出来）。
 */
internal data class AlbumPipelineCache(
    val source: List<ImageFile>? = null,
    val sortedImages: List<ImageFile> = emptyList(),
    val gridCells: List<GalleryCell> = emptyList(),
    val timelineMonths: List<Int> = emptyList(),
    val tileMonthsByIndex: List<Int?> = emptyList(),
    val monthIndexMap: Map<Int, Int> = emptyMap()
)

/** 纯计算、无状态：所有输入显式传参，跑在 IO/Default 线程上（r347）。 */
internal fun buildAlbumPipeline(
    images: List<ImageFile>,
    filter: CollectionFilter,
    sort: CollectionSort,
    needsFeatureLookup: Boolean,
    timelineMonth: java.time.YearMonth?,
    groupPeriod: GalleryGrouping.Period,
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup?,
    /** r525（⑨）：文件名模糊搜索词（UI 状态，调用方传）。 */
    searchQuery: String = "",
    /**
     * r544：**截图 OCR 命中的 key**（调用方先用 SQL LIKE 查好再传进来）。
     * 管线跑在 Default 线程、拿不到 Context，所以这里只接结果、不查库。
     */
    ocrHitKeys: Set<String> = emptySet(),
    /**
     * r558：场景/物品标签命中的 key（`VisionQueryMap` 展开成英文词后查到的那批）。
     * 与 [ocrHitKeys] 同一套用法：管线跑在 Default 线程，只接结果、不查库。
     */
    visionHitKeys: Set<String> = emptySet(),
    /**
     * r590：地点索引（image.key → 城市+区县）。PLACE 档的组标签来源；
     * 管线跑在 Default 线程、不读 EXIF，索引由调用方在 IO 线程建好传进来。
     */
    placeLabels: Map<String, String> = emptyMap()
): AlbumPipelineCache {
    val byKey = images.associateBy { it.key }
    val entries = images.map { img ->
        val feature = if (needsFeatureLookup) featureLookup?.lookup(img.uri.toString()) else null
        CollectionEntry(
            id = img.key,
            title = img.displayName,
            subtitle = "",
            isVideo = img.isVideo,
            sizeBytes = img.size,
            timeMillis = img.dateModified,
            relativePath = img.relativePath,
            mimeType = img.mimeType ?: mimeFromName(img.displayName),
            isLive = feature?.isLive,
            isScreenRecording = feature?.isScreenRecording,
            durationMillis = img.durationMillis,
            // r591：按分辨率排序的数据源。用 displayWidth/displayHeight（已按 EXIF 旋转换过宽高），
            // 竖拍 4000×3000 与横拍 3000×4000 是同一个像素量，不会因为拍摄方向被排到两端。
            pixelCount = if (img.hasDimensionInfo) {
                img.actualWidth.toLong() * img.actualHeight.toLong()
            } else {
                null
            }
        )
    }
    val searched = CollectionSorts.apply(
        CollectionFilters.apply(
            entries, filter.copy(month = timelineMonth), System.currentTimeMillis()
        ).filter {
            // r525（⑨）：搜索谓词在管线内叠加（管线跑在 Default 线程，searchQuery 由调用方传入）。
            // r544：文件名 + 照片 OCR 文字，任一命中即保留（截图文件名是 Screenshot_2026...，
            // 按名字搜「订单号」永远搜不到，这正是要补的那条路）。
            // r676：多词 AND（每个词都要命中文件名 / 原文 / 拼音 / 首字母 / 场景）。
            val terms = SearchQueryText.terms(searchQuery)
            terms.isEmpty() || terms.all { term ->
                it.title.contains(term, ignoreCase = true) ||
                    it.id in ocrHitKeys ||
                    it.id in visionHitKeys
            }
        },
        sort
    )
    // r558（用户拍板）：搜索时「照片文字命中」排在「文件名命中」前面 —— 与全库搜索
    // （PhotoSearchRanking）同一口径。`sortedByDescending` 是稳定排序，命中档内保持用户选的排序。
    val ordered = if (searchQuery.isBlank()) {
        searched
    } else {
        // 三档：2 照片文字 > 1 场景标签 > 0 只有文件名（与全库搜索 PhotoSearchRanking 同口径）。
        // 稳定排序 ⇒ 同档内保持用户选的排序。
        searched.sortedByDescending {
            when {
                it.id in ocrHitKeys -> 2
                it.id in visionHitKeys -> 1
                else -> 0
            }
        }
    }
    val sorted = ordered.mapNotNull { byKey[it.id] }

    // r558：搜索态强制平铺。文字命中优先后，同一个月的照片会被拆成「命中段 + 未命中段」，
    // 按月/年分组就会冒出两个一模一样的组头（真机上一眼就是 bug）。搜索时 Dock 里也不显示分组项。
    val effectiveGroup = if (searchQuery.isBlank()) groupPeriod else GalleryGrouping.Period.NONE
    val cells = GalleryGrouping.cells(sorted, effectiveGroup) {
        placeLabels[it.key] ?: GalleryGrouping.UNKNOWN_PLACE
    }
    val months = MonthTimelinePolicy.distinctMonthsDesc(images.map { it.dateModified })
    val tileMonths = cells.map { cell ->
        (cell as? GalleryCell.Tile)?.let { MonthTimelinePolicy.monthKey(it.image.dateModified) }
    }
    return AlbumPipelineCache(
        source = images,
        sortedImages = sorted,
        gridCells = cells,
        timelineMonths = months,
        tileMonthsByIndex = tileMonths,
        monthIndexMap = MonthTimelinePolicy.firstIndexByMonth(tileMonths)
    )
}

/**
 * AlbumContentParams —— AlbumContentView 的参数收容器（同 r608/r609 口径）。
 * 参数逐项占寄存器；收成一个普通 class、不标 @Immutable，保持「身份相等＝永远重组」的原有语义。
 */
private class AlbumContentParams(
    val album: Album,
    val images: List<ImageFile>,
    val textColor: Color,
    val secondaryTextColor: Color,
    val isDarkTheme: Boolean,
    val showHdrBadges: Boolean = false,
    val showMotionBadges: Boolean = false,
    val onImageClick: (ImageFile, SourceRect, List<ImageFile>) -> Unit,
    val onEditClick: () -> Unit,
    val onHideClick: (() -> Unit)? = null,
    val onUnhideClick: (() -> Unit)? = null,
    val onExcludeFromRecommend: ((Boolean) -> Unit)? = null,
    val isExcludedFromRecommend: Boolean = false,
    val onSetCover: ((Long) -> Unit)? = null,
    val onNavigateBack: () -> Unit,
    val albums: List<Album> = emptyList(),
    val allImages: List<ImageFile> = emptyList(),
    val onMoveToAlbum: ((List<String>, String) -> Unit)? = null,
    val onCopyToAlbum: ((List<String>, String) -> Unit)? = null,
    val onDeleteImages: ((List<String>) -> Unit)? = null,
    /** 深扫缓存（实况/屏幕录制），只在选中这两类筛选时逐条查。null = 当不知道。 */
    val featureLookup: com.tabula.v3.data.model.MediaFeatureLookup? = null,
    /** 下拉刷新：真的重读 MediaStore。null = 这页不支持。 */
    val onRefresh: (() -> Unit)? = null,
    val refreshing: Boolean = false
)

/**
 * 相册内容视图
 */
@Composable
private fun AlbumContentView(
    album: Album,
    // r812（性能审计 §五）：图集内容页三个集合入参改不可变 —— 刷新/切筛选都会整页重组。
    images: ImmutableList<ImageFile>,
    textColor: Color,
    secondaryTextColor: Color,
    isDarkTheme: Boolean,
    onImageClick: (ImageFile, SourceRect, List<ImageFile>) -> Unit,
    onEditClick: () -> Unit,
    // r812：按 `ComposeParameterOrder` 真修 —— 这三项原本夹在带默认值参数中间/之后，
    // 无默认值的 onNavigateBack 排在带默认值参数之后属既有违规（被 baseline 压着）。
    onNavigateBack: () -> Unit,
    showHdrBadges: Boolean = false,
    showMotionBadges: Boolean = false,
    onHideClick: (() -> Unit)? = null,
    onUnhideClick: (() -> Unit)? = null,
    onExcludeFromRecommend: ((Boolean) -> Unit)? = null,
    isExcludedFromRecommend: Boolean = false,
    onSetCover: ((Long) -> Unit)? = null,
    albums: ImmutableList<Album> = persistentListOf(),
    allImages: ImmutableList<ImageFile> = persistentListOf(),
    onMoveToAlbum: ((List<String>, String) -> Unit)? = null,
    onCopyToAlbum: ((List<String>, String) -> Unit)? = null,
    onDeleteImages: ((List<String>) -> Unit)? = null,
    /** 深扫缓存（实况/屏幕录制），只在选中这两类筛选时逐条查。null = 当不知道。 */
    featureLookup: com.tabula.v3.data.model.MediaFeatureLookup? = null,
    /** 下拉刷新：真的重读 MediaStore。null = 这页不支持。 */
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false
) {
    AlbumContentViewBody(
        AlbumContentParams(
            album,
            images,
            textColor,
            secondaryTextColor,
            isDarkTheme,
            showHdrBadges,
            showMotionBadges,
            onImageClick,
            onEditClick,
            onHideClick,
            onUnhideClick,
            onExcludeFromRecommend,
            isExcludedFromRecommend,
            onSetCover,
            onNavigateBack,
            albums,
            allImages,
            onMoveToAlbum,
            onCopyToAlbum,
            onDeleteImages,
            featureLookup,
            onRefresh,
            refreshing,
        )
    )
}

@Composable
private fun AlbumContentViewBody(p: AlbumContentParams) {
    val context = LocalContext.current
    // 筛选与排序：与「NAS 清单」四页同一套（CollectionFilters / CollectionSorts / 同款筛选标签）。

    // r278（方案六）：时间轴「只看这月」落的状态。与 time 档位正交，
    // 计算时合并进 CollectionFilter.month；再点同月 = 取消。

    // r179 任务F：宫格按天/月/年分组（无 = 平铺）
    // r506（图库优化②，与 CollectionScreen 同步）：分组/视图/列数记忆到偏好，重进不丢。
    val browsePrefs = com.tabula.v3.data.preferences.rememberAppPreferences()
    // r539：图集页分组选项不含 FOLDER（手机图集本就按文件夹分类，语义冗余，见筛选 dock 处注释）。
    // r590（用户拍板）：PLACE 只在「元数据里显示地点」打开时出现——开关关闭全程不读 GPS、不外发坐标。
    val placeEnabled = browsePrefs.showCardLocation
    val galleryGroupingPeriods = GalleryGrouping.Period.entries.filter {
        it != GalleryGrouping.Period.FOLDER &&
            (it != GalleryGrouping.Period.PLACE || placeEnabled)
    }
    // r605：本地 UI 状态收进一个 @Stable 容器（每个 `by remember` 约两个寄存器）。
    // r628：偏好四态初值经构造参传入（r615 先例——r605 时「绕不进去」的无参构造已扩）。
    val local = remember {
        AlbumLocalState(
            initialGroupPeriod = galleryGroupingPeriods.firstOrNull { it.name == browsePrefs.browseGroupPeriod }
                ?: GalleryGrouping.Period.NONE,
            initialViewMode = MediaViewMode.entries.firstOrNull { it.name == browsePrefs.browseViewMode }
                ?: MediaViewMode.GRID,
            initialGridColumns = browsePrefs.browseColumns.coerceIn(2, 5),
            initialSort = CollectionSort.entries.firstOrNull { it.name == browsePrefs.browseSort }
                ?: CollectionSort.TIME_NEWEST
        )
    }
    // r628：local.groupPeriod/local.viewMode/local.gridColumns/local.sort 四个偏好态已收进 AlbumLocalState（构造参初值）。
    // r525（⑨全局搜索）：按文件名模糊搜本图集；与筛选/时间轴月正交叠加。

    LaunchedEffect(local.viewMode, local.gridColumns, local.groupPeriod, local.sort) {
        browsePrefs.browseViewMode = local.viewMode.name
        browsePrefs.browseColumns = local.gridColumns
        browsePrefs.browseGroupPeriod = local.groupPeriod.name
        browsePrefs.browseSort = local.sort.name
    }
    // r590：在 PLACE 档期间关掉地点开关（设置页回来）→ 退回平铺，不留一个没有数据来源的档。
    LaunchedEffect(placeEnabled) {
        if (!placeEnabled && local.groupPeriod == GalleryGrouping.Period.PLACE) {
            local.groupPeriod = GalleryGrouping.Period.NONE
        }
    }

    // r231：系统分享（本地张）。查看器单张与多选批量共用这一个出口。
    val share = rememberShareLauncher()

    // 筛选/排序/视图变化时重置 grid state，直接从顶部开始
    val gridState = remember(local.filter, local.sort, local.viewMode, local.gridColumns) { LazyGridState() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val pageScope = rememberCoroutineScope()

    // 深扫类型（实况/屏幕录制）只在选中它们时才查缓存：上万张逐条查库不值得。
    val needsFeatureLookup =
        local.filter.kind == MediaFilter.LIVE || local.filter.kind == MediaFilter.SCREEN_RECORDING

    // 筛选 + 排序 + 分组 + 月份索引：整条走 [buildAlbumPipeline]，跑在 Default 线程（r347 / U2）。
    // 组合期只读结果，主线程不再按图集张数线性开跑；计算期间沿用上一版（同图集）。

    // r528（搜索失效修复）：①**LaunchedEffect 的 key 之前漏了搜索词**——输入不触发管线
    // 重跑，搜索完全不生效（用户报障实锤）；②管线是重计算（r347 优化对象），每敲一键
    // 全库重跑会卡——加 300ms 防抖，输入停顿后才重跑。

    LaunchedEffect(local.searchText) {
        kotlinx.coroutines.delay(300)
        local.debouncedSearchText = local.searchText
    }
    // r544：截图文字索引。
    // ① 建索引：只索引截图、每进程最多 40 张，冷启动后顺手补，不阻塞任何界面；
    // ② 搜索时用 SQL LIKE 查命中 key（不把整张表读进内存），再交给管线叠加谓词。
    val ocrRepository = remember(context) { com.liangqing.photos.ocr.OcrIndexRepository.of(context) }

    // r558：场景/物品标签命中的 key，与文字命中并行查（两套库、两个识别器）。

    LaunchedEffect(p.images) {
        if (p.images.isNotEmpty()) {
            runCatching { com.liangqing.photos.ocr.OcrIndexer.indexPending(context, p.images, repository = ocrRepository) }
        }
    }
    LaunchedEffect(local.debouncedSearchText, p.images) {
        if (local.debouncedSearchText.isBlank()) {
            local.ocrHitKeys = emptySet()
            local.visionHitKeys = emptySet()
        } else {
            // r676：与全局搜索同一口径 —— NFKC 归一、空白多词 AND、ASCII 单字符不搜。
            val terms = SearchQueryText.terms(local.debouncedSearchText)
            val usable = terms.isNotEmpty() && terms.all { SearchQueryText.longEnough(it) }
            local.ocrHitKeys = if (!usable) emptySet() else withContext(Dispatchers.IO) {
                runCatching { ocrRepository.search(terms).keys }.getOrDefault(emptySet())
            }
            // r558：相册内搜索也认场景标签（「河流」→ river/water），与全库搜索同一口径。
            local.visionHitKeys = if (!usable) emptySet() else withContext(Dispatchers.IO) {
                runCatching {
                    com.liangqing.photos.vision.VisionIndexRepository.of(context)
                        .search(terms.map { com.liangqing.photos.vision.VisionQueryMap.expand(it) })
                        .keys
                }.getOrDefault(emptySet())
            }
        }
    }

    // r590：地点索引（PLACE 档）。后台 IO 建索引，进度可见；开关关闭/离开 PLACE 档即清空。


    LaunchedEffect(local.groupPeriod, p.images, placeEnabled) {
        if (local.groupPeriod != GalleryGrouping.Period.PLACE || !placeEnabled) {
            local.placeLabels = emptyMap()
            local.placeIndexProgress = null
            return@LaunchedEffect
        }
        // r592（用户报障「重新进入浏览器，地点解析还是会重新解析」）：
        // 原来这里先无条件写 `0 to p.images.size`，于是**即使坐标全部命中缓存**（真的没有
        // 任何解析工作）也会先闪一帧「正在解析地点 0/27000」再消失，用户读到的就是
        // 「又在解析」。现在不预置，只在 build 真的开始读 EXIF 时由回调填进来。
        local.placeLabels = PlaceIndexBuilder.build(context, p.images) { done, total ->
            local.placeIndexProgress = done to total
        }
        local.placeIndexProgress = null
    }

    LaunchedEffect(
        p.images, local.filter, local.sort, needsFeatureLookup, local.timelineMonth, local.groupPeriod, local.debouncedSearchText,
        local.ocrHitKeys, local.visionHitKeys, local.placeLabels
    ) {
        local.pipeline = withContext(Dispatchers.Default) {
            buildAlbumPipeline(
                p.images, local.filter, local.sort, needsFeatureLookup, local.timelineMonth, local.groupPeriod, p.featureLookup,
                local.debouncedSearchText, local.ocrHitKeys, local.visionHitKeys, local.placeLabels
            )
        }
    }
    val pipelineFresh = local.pipeline.source === p.images
    // r380：打开相册时管线还在 Default 线程算，gridCells/sortedImages 为空 ⇒ 宫格整片空白。
    // 先用原始 p.images 立即渲染（无分组/无排序），管线完成后再切到排序版，避免「空白一会儿」。
    val sortedImages = if (pipelineFresh) local.pipeline.sortedImages else p.images

    // 副标题的量词按这批条目里到底有什么来写，而不是按页面叫什么来写。
    val videoCount = remember(p.images) { p.images.count { it.isVideo } }
    val photoCount = p.images.size - videoCount
    
    // 多选模式状态


    // r282（页面级）：分组 cells + 月度轴 + 滚动信息（头部统计行原位显示时间/地点用）。
    // r347：这四份也一起由管线产出（同一次 O(N) 扫描），不再各自 remember 在组合期算。
    val gridCells = if (pipelineFresh) local.pipeline.gridCells else p.images.map { GalleryCell.Tile(it) }
    // r833（无障碍）：宫格瓦片朗读「第 N 张，共 M 张」。序号只数瓦片（组头不算），算一次复用。
    val tileOrdinalByKey = remember(gridCells) {
        var n = 0
        val map = HashMap<String, Int>(gridCells.size)
        gridCells.forEach { cell ->
            if (cell is GalleryCell.Tile) {
                n++
                map[cell.image.key] = n
            }
        }
        map
    }
    val tileTotal = remember(gridCells) { gridCells.count { it is GalleryCell.Tile } }
    val timelineMonths = if (pipelineFresh) local.pipeline.timelineMonths else emptyList()
    val tileMonthsByIndex = if (pipelineFresh) local.pipeline.tileMonthsByIndex else emptyList()
    val monthIndexMap = if (pipelineFresh) local.pipeline.monthIndexMap else emptyMap()
    val currentMonthIndex by remember(tileMonthsByIndex, timelineMonths) {
        derivedStateOf {
            // r288：列表模式走 listState（同月直查），宫格走 gridState。
            if (local.viewMode == MediaViewMode.LIST) {
                val lInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull()
                    ?: return@derivedStateOf -1
                val lImg = sortedImages.getOrNull(lInfo.index)
                    ?: return@derivedStateOf -1
                return@derivedStateOf timelineMonths.indexOf(
                    MonthTimelinePolicy.monthKey(lImg.dateModified))
            }
            val info = gridState.layoutInfo.visibleItemsInfo
                .firstOrNull { tileMonthsByIndex.getOrNull(it.index) != null }
                ?: return@derivedStateOf -1
            timelineMonths.indexOf(tileMonthsByIndex[info.index])
        }
    }
    // r292：顶部信息精确到「日」——只显示年月时，同一个月里滚几十屏文字都不变，
    // 看起来就是"顶部不更新"。取当前第一个可见项的时间戳，滚动时逐日变化。
    val firstVisibleMillis by remember(local.viewMode, gridCells) {
        derivedStateOf {
            val listMode = local.viewMode == MediaViewMode.LIST
            val idx = if (listMode) {
                listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index
            } else {
                gridState.layoutInfo.visibleItemsInfo
                    .firstOrNull { tileMonthsByIndex.getOrNull(it.index) != null }?.index
            } ?: return@derivedStateOf null
            if (listMode) {
                sortedImages.getOrNull(idx)?.dateModified
            } else {
                (gridCells.getOrNull(idx) as? GalleryCell.Tile)?.image?.dateModified
            }
        }
    }


    val monthPlaceCache = remember { androidx.compose.runtime.mutableStateMapOf<Int, String>() }
    // r285：只要宫格在滚动就持续显示「时间 · 地点」，停止 1s 后淡出（同月滚几十页也持续显示）。
    val isScrolling by remember { derivedStateOf { if (local.viewMode == MediaViewMode.LIST) listState.isScrollInProgress else gridState.isScrollInProgress } }
    // r303（用户 2026-11-09 报障）：浏览页滚动条要**跟着页面滚**，不再死停顶部；
    // 行程端点 = 第一行图片中线 / 最后一行图片中线（由 railHalfRow 内缩，不再用写死的 60/240dp）。
    // 进度条只在宫格分支渲染（r278），所以这里只算宫格；列表模式没有这条 rail。
    val railItemHeightPx by remember {
        derivedStateOf {
            // 宫里分组标题（h-*）比图片矮，行高要取图片那一行。
            gridState.layoutInfo.visibleItemsInfo
                .firstOrNull { item -> (item.key as? String)?.startsWith("t-") == true }?.let { item: androidx.compose.foundation.lazy.grid.LazyGridItemInfo -> item.size.height }
                ?: gridState.layoutInfo.visibleItemsInfo.firstOrNull()?.let { item: androidx.compose.foundation.lazy.grid.LazyGridItemInfo -> item.size.height }
                ?: 0
        }
    }
    val railProgress by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            ScrollbarProgress.fraction(
                gridState.firstVisibleItemIndex,
                gridState.firstVisibleItemScrollOffset,
                railItemHeightPx,
                info.totalItemsCount,
                info.visibleItemsInfo.size
            )
        }
    }
    val railHalfRow = with(LocalDensity.current) { (railItemHeightPx / 2f).toDp() }
    // r350（用户 2026-11-10 报障「部分瓦片进浏览页右边不显示滚动条」）：
    // 闸门原来是 `timelineMonths.size >= 3` —— 那是 r278「月度索引轴」时代的条件。
    // r303 起这条轨道已经变成**位置滚动条**（拇指跟页面走、拖动按比例跳），
    // 于是「只有一个月的相册」「pipeline 还没算完的相册」就整条不见，
    // 用户看到的就是「有些瓦片进去没有滚动条」。改成按**能不能滚**判定。
    val railAvailable by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            info.totalItemsCount > info.visibleItemsInfo.size
        }
    }
    LaunchedEffect(isScrolling) {
        if (isScrolling) {
            local.scrollInfoVisible = true
            local.scrollInfoHideJob?.cancel()
        } else {
            local.scrollInfoHideJob?.cancel()
            local.scrollInfoHideJob = launch {
                kotlinx.coroutines.delay(1000)
                local.scrollInfoVisible = false
            }
        }
    }



    LaunchedEffect(currentMonthIndex, timelineMonths, sortedImages) {
        val idx = currentMonthIndex
        if (idx < 0) return@LaunchedEffect
        val mk = timelineMonths.getOrNull(idx) ?: return@LaunchedEffect
        if (monthPlaceCache.containsKey(mk)) return@LaunchedEffect
        local.placeLookupMonth = mk
    }
    LaunchedEffect(local.placeLookupMonth, sortedImages) {
        val mk = local.placeLookupMonth ?: return@LaunchedEffect
        if (monthPlaceCache.containsKey(mk)) return@LaunchedEffect
        val img = sortedImages.firstOrNull { MonthTimelinePolicy.monthKey(it.dateModified) == mk }
        if (img == null) {
            monthPlaceCache[mk] = ""
        } else {
            val place = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val exif = com.tabula.v3.data.repository.MediaInfoReader.readImage(
                        context, img.uri, com.tabula.v3.ui.components.FileFacts(name = img.displayName)
                    ).first
                    com.tabula.v3.data.repository.MediaInfoReader.placeNameIfEnabled(
                        context, exif.latitude, exif.longitude
                    )
                }.getOrNull()
            }.let { p -> p ?: "" }
            monthPlaceCache[mk] = place
        }
    }
    val scrollInfoVisible2 = local.scrollInfoVisible && currentMonthIndex >= 0


    // 筛选收窄后，已勾选的项可能已不可见：勾选必须跟着可见结果走（与四清单页同一规则）。
    LaunchedEffect(sortedImages) {
        val visible = sortedImages.mapTo(HashSet()) { it.key }
        if (!visible.containsAll(local.selectedImageIds)) {
            local.selectedImageIds = local.selectedImageIds.filter { it in visible }.toSet()
            // r293：筛选收窄把选区清成空集也不自动退出多选，只剩顶栏「取消」/返回键能退出。
        }
    }
    
    // 图集选择弹窗状态


    
    // 隐藏确认弹窗状态

    
    // 删除图片确认弹窗状态

    
    // 滑动多选状态
    val dragSelectState = remember(sortedImages) {
        StringDragSelectState(
            items = { sortedImages },
            itemKey = { it.key },
            selectedIds = { local.selectedImageIds },
            onSelectionChange = { newSelection ->
                local.selectedImageIds = newSelection
                // r293：拖选回退把选区减到空也不退出多选（否则一撤销就"一拖全没了"）。
            },
            onEnterSelectionMode = {
                if (!local.isSelectionMode) {
                    local.isSelectionMode = true
                }
            }
        )
    }
    
    // 退出多选模式
    fun exitSelectionMode() {
        local.isSelectionMode = false
        local.selectedImageIds = emptySet()
    }
    
    // 切换选中状态
    fun toggleSelection(imageKey: String) {
        local.selectedImageIds = if (imageKey in local.selectedImageIds) {
            local.selectedImageIds - imageKey
        } else {
            local.selectedImageIds + imageKey
        }
        // r293：单选取消到空集也不退出多选，与拖选回退、四清单页统一。
    }
    
    // 全选/取消全选
    fun toggleSelectAll() {
        local.selectedImageIds = if (local.selectedImageIds.size == p.images.size) {
            emptySet()
        } else {
            p.images.map { it.key }.toSet()
        }
        // r293：「取消全选」把选区清成空集也不自动退出多选。
    }
    
    // 返回处理：多选模式下先退出多选
    BackHandler(enabled = local.isSelectionMode) {
        exitSelectionMode()
    }
    
    // 背景色（确保覆盖整个屏幕包括导航栏区域）
    val backgroundColor = LqColor.background(p.isDarkTheme)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
        // r573：顶部栏+搜索行抽顶层（寄存器降压，块内不持状态）
        AlbumTopBarArea(
            isSelectionMode = local.isSelectionMode,
            selectedImageIds = remember(local.selectedImageIds) { local.selectedImageIds.toImmutableSet() },
            exitSelectionMode = { exitSelectionMode() },
            toggleSelectAll = { toggleSelectAll() },
            onNavigateBack = p.onNavigateBack,
            album = p.album,
            filter = local.filter,
            timelineMonth = local.timelineMonth,
            onFilterReset = {
                local.filter = CollectionFilter()
                local.timelineMonth = null
            },
            viewMode = local.viewMode,
            onViewModeChange = { local.viewMode = it },
            searchActive = local.searchActive,
            onSearchActiveChange = { local.searchActive = it },
            searchText = local.searchText,
            onSearchTextChange = { local.searchText = it },
            showMenu = local.showMenu,
            onShowMenuChange = { local.showMenu = it },
            onHideMenuConfirm = { local.showHideConfirm = true },
            onEditClick = p.onEditClick,
            isExcludedFromRecommend = p.isExcludedFromRecommend,
            onExcludeFromRecommend = p.onExcludeFromRecommend,
            onUnhideClick = p.onUnhideClick,
            imagesCount = p.images.size,
            sortedImagesCount = sortedImages.size,
            photoCount = photoCount,
            videoCount = videoCount,
            scrollInfoVisible2 = scrollInfoVisible2,
            currentMonthIndex = currentMonthIndex,
            timelineMonths = remember(timelineMonths) { timelineMonths.toImmutableList() },
            monthPlaceCache = remember(monthPlaceCache) { monthPlaceCache.toImmutableMap() },
            firstVisibleMillis = firstVisibleMillis,
            listState = listState,
            gridState = gridState,
            pageScope = pageScope,
            textColor = p.textColor,
            secondaryTextColor = p.secondaryTextColor
        )

        // 只有当 imageCount 也为 0 时才显示空状态，避免加载期间闪烁
        if (p.images.isEmpty() && p.album.imageCount == 0) {
            TataEmptyAlbumState(
                textColor = p.textColor,
                secondaryTextColor = p.secondaryTextColor
            )
        } else {
            // r414：筛选 Dock 的数据源从「宫格分支」上提到主内容区 —— 列表视图（r414 用户报障：
            // 列表模式没有筛选按钮）与宫格视图共用同一份 dock 计算与构件，跨视图一致。
            // r361：年份选项与 buildAlbumPipeline 的 CollectionEntry.timeMillis 同源（img.dateModified）。
            // remember 缓存，避免 17k 图集每次重组都做一次 O(N) 的年份换算。
            val dockYears = remember(p.images) {
                CollectionFilters.availableYears(p.images.map { it.dateModified })
            }
            val monthValue = local.timelineMonth?.monthValue
            val onlyMonthLabel = if (monthValue != null) {
                stringResource(R.string.gallery_filter_only_month, monthValue)
            } else null
            val dockSections = listOfNotNull(
                FilterSectionSpec(
                    label = stringResource(R.string.gallery_filter_label_kind),
                    optionLabels = MediaFilter.entries.map { stringResource(MediaClassification.labelResOf(it)) },
                    selectedLabel = stringResource(MediaClassification.labelResOf(local.filter.kind))
                ) { i -> local.filter = local.filter.copy(kind = MediaFilter.entries[i]) },
                FilterSectionSpec(
                    label = stringResource(R.string.gallery_filter_label_size),
                    optionLabels = SizeBucket.entries.map { stringResource(it.labelRes) },
                    selectedLabel = stringResource(local.filter.size.labelRes)
                ) { i -> local.filter = local.filter.copy(size = SizeBucket.entries[i]) },
                FilterSectionSpec(
                    label = stringResource(R.string.gallery_filter_label_duration),
                    optionLabels = DurationBucket.entries.map { stringResource(it.labelRes) },
                    selectedLabel = stringResource(local.filter.duration.labelRes)
                ) { i -> local.filter = local.filter.copy(duration = DurationBucket.entries[i]) },
                FilterSectionSpec(
                    label = stringResource(R.string.gallery_filter_label_time),
                    // 时间轴「只看这月」也挂在这一维度下：选中项显示月份，点「不限」连月份一起清。
                    optionLabels = if (onlyMonthLabel != null) {
                        listOf(onlyMonthLabel) + TimeBucket.entries.map { b -> stringResource(b.labelRes) }
                    } else {
                        TimeBucket.entries.map { stringResource(it.labelRes) }
                    },
                    selectedLabel = onlyMonthLabel ?: stringResource(local.filter.time.labelRes)
                ) { i ->
                    val activeMonth = local.timelineMonth
                    if (activeMonth != null) {
                        if (i == 0) return@FilterSectionSpec
                        val picked = TimeBucket.entries[i - 1]
                        local.filter = local.filter.copy(time = picked)
                        if (picked == TimeBucket.ALL) local.timelineMonth = null
                    } else {
                        local.filter = local.filter.copy(time = TimeBucket.entries[i])
                    }
                },
                yearFilterSection(dockYears, local.filter.year) { y -> local.filter = local.filter.copy(year = y) },
                FilterSectionSpec(
                    label = stringResource(R.string.gallery_filter_label_sort),
                    optionLabels = CollectionSort.entries.map { stringResource(it.labelRes) },
                    selectedLabel = stringResource(local.sort.labelRes)
                ) { i -> local.sort = CollectionSort.entries[i] },
                // r539（用户拍板）：图集页隐藏「按文件夹」——手机图集本就按文件夹分类，
                // 该选项语义冗余；FOLDER 只保留给 NAS 四清单（相对路径才有文件夹语义）。
                // r558：搜索态下分组不生效（文字命中优先会打乱时间序），这一项直接给 null，
                // listOfNotNull 会跳过 —— 别留一个点了没反应的选项。
                if (local.searchActive) {
                    null
                } else {
                    FilterSectionSpec(
                        label = stringResource(R.string.gallery_filter_label_group),
                        optionLabels = galleryGroupingPeriods.map { stringResource(it.labelRes) },
                        selectedLabel = stringResource(local.groupPeriod.labelRes)
                    ) { i -> local.groupPeriod = galleryGroupingPeriods[i] }
                }
            ).toImmutableList()
            val dockActiveCount = listOf(
                local.filter.kind != MediaFilter.ALL,
                local.filter.size != SizeBucket.ALL,
                local.filter.duration != DurationBucket.ALL,
                local.filter.time != TimeBucket.ALL,
                local.filter.year != null,
                local.sort != CollectionSort.TIME_NEWEST,
                local.groupPeriod != GalleryGrouping.Period.NONE,
                local.timelineMonth != null
            ).count { it }

            // r458：FilterDock 真 backdrop 玻璃的内容采样层——列表/宫格各一层，
            // 挂在各自内容组件上（Dock 在其外，不自我采样）。
            val listLayer = rememberGraphicsLayer()
            val gridLayer = rememberGraphicsLayer()
            // r483：录制节点在 root 里的原点。相册页是横向分页，节点坐标不是从 (0,0) 起，
            // 不传这个值玻璃会把采样偏移算错一整个页宽 ⇒ 采到空白、退化成「透明+描边」。


            // r484：录制节点的坐标对象。前台页入场动画是绘制期 translationX，
            // positionInRoot 会量到「滑动中」的位置且动画后不再回调 ⇒ 必须用相对偏移。



            val navBarInsets = WindowInsets.navigationBars
            val navBarHeight = with(LocalDensity.current) { navBarInsets.getBottom(this).toDp() }

            if (sortedImages.isEmpty()) {
                // 这个筛选下没有内容：给出清除筛选的出口，别让人对着空网格以为照片丢了。
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    com.tabula.v3.ui.components.EmptyStateView(
                        icon = Icons.Outlined.FilterAlt,
                        title = stringResource(R.string.gallery_empty_filtered_title),
                        actionText = stringResource(R.string.gallery_empty_filtered_action),
                        onAction = { local.filter = CollectionFilter() }
                    )
                }
            } else if (local.viewMode == MediaViewMode.LIST) {
                // 列表模式：与四清单页的列表同一观感（56dp 缩略图 + 名称 + 大小/日期 + 勾选）。
                // r414：包一层 Box —— 底部筛选 Dock 是列表的悬浮层（与宫格分支同款同条件）。
                Box(Modifier.fillMaxSize()) {
                androidx.compose.foundation.lazy.LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .recordBackdrop(
                            listLayer,
                            onOrigin = { local.listOrigin = it },
                            onCoordinates = { local.listCoords = it }
                        )
                        .gridDragHandlerString(
                        dragSelectState,
                        autoScrollBy = { delta -> listState.scrollBy(delta) }
                    )
                ) {
                    items(sortedImages.size, key = { sortedImages[it].key }) { index ->
                        val image = sortedImages[index]
                        val isSelected = image.key in local.selectedImageIds
                        Row(
                            Modifier
                                .onGloballyPositioned { coordinates ->
                                    val position = coordinates.positionInWindow()
                                    val size = coordinates.size
                                    dragSelectState.registerItemBounds(
                                        image.key,
                                        ItemBounds(
                                            left = position.x,
                                            top = position.y,
                                            right = position.x + size.width,
                                            bottom = position.y + size.height
                                        )
                                    )
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(LqColor.card(p.isDarkTheme))
                                .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                                    onClick = {
                                        if (local.isSelectionMode) toggleSelection(image.key)
                                        else p.onImageClick(image, SourceRect(), sortedImages)
                                    },
                                    onLongClick = {
                                        HapticFeedback.heavyTap(context)
                                        if (!local.isSelectionMode) local.isSelectionMode = true
                                        local.selectedImageIds = local.selectedImageIds + image.key
                                    }
                                )
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))) {
                                AsyncImage(
                                    model = image.uri,
                                    contentDescription = image.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (image.isVideo) {
                                    Text(
                                        "▶",
                                        color = Color.White,
                                        fontSize = LqFont.Caption,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    image.displayName,
                                    fontSize = LqFont.Body,
                                    color = p.textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${com.tabula.v3.ui.util.LqSizeFormat.of(image.size)} · ${formatStamp(image.dateModified)}",
                                    fontSize = LqFont.Caption,
                                    color = p.secondaryTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            // r290：选中圈只在多选模式下出现（此前无条件渲染，一进列表就有圈）。
                            if (local.isSelectionMode) SelectionBadge(isSelected, Modifier)
                        }
                    }
                }

                // r414：列表视图底部筛选 Dock —— 与宫格分支同款同条件（多选让位）。
                // 之前列表分支没有挂 Dock，用户实锤「列表模式没有筛选功能」。
                if (!local.isSelectionMode) {
                    FilterDock(
                        backdropLayer = listLayer,
                        backdropOrigin = local.listOrigin,
                        backdropCoordinates = local.listCoords,
                        activeCount = dockActiveCount,
                        sections = dockSections,
                        // r614（用户报障①）：这里原来是 "${p.images}.size}" —— 少写一层 $ 花括号，
                        // ${p.images} 把整个相册 List toString（2.7 万张时 MB 级字符串），
                        // 点开面板每帧重组都重算一次 → ANR 卡死。改成 ${p.images.size}。
                        resultLine = stringResource(R.string.gallery_dock_result_line, sortedImages.size, p.images.size),
                        onReset = {
                            local.filter = CollectionFilter()
                            local.timelineMonth = null
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 24.dp)
                    )
                }
                } // r414 列表 Box 闭合
            } else {
            // r278：宫格容器包一层 Box——右侧月度时间轴与底部筛选 Dock 都是宫格的悬浮层。
            // r282：gridCells/月份/地点/滚动信息已上提到页面级（头部统计行原位显示要用）。
            val gridScope = rememberCoroutineScope()
            Box(Modifier.fillMaxSize()) {
            com.tabula.v3.ui.components.PullRefreshGrid(
                refreshing = p.refreshing,
                onRefresh = { p.onRefresh?.invoke() },
                modifier = Modifier.fillMaxSize().recordBackdrop(
                    gridLayer,
                    onOrigin = { local.gridOrigin = it },
                    onCoordinates = { local.gridCoords = it }
                )
            ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(com.tabula.v3.ui.components.LqResponsive.photoGridColumns(local.gridColumns)),
                contentPadding = PaddingValues(
                    start = 4.dp,
                    end = 4.dp,
                    top = 4.dp,
                    // 底部留出导航栏空间 + 多选模式下的操作栏空间
                    // r278：底部给筛选 Dock 留位（非多选时多让一截）。
                    bottom = navBarHeight + if (local.isSelectionMode) 80.dp else 64.dp
                ),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .gridDragHandlerString(
                        dragSelectState,
                        autoScrollBy = { delta -> gridState.scrollBy(delta) }
                    )
                    .pointerInput(Unit) {
                        // 双指捏合变列数：与四清单页同一套（GridZoom 分档防抖）。
                        detectPinchToZoom { scale ->
                            local.pendingZoom *= scale
                            if (GridZoom.crossedStep(local.pendingZoom)) {
                                local.gridColumns = GridZoom.columnsAfter(local.gridColumns, local.pendingZoom)
                                local.pendingZoom = 1f
                            }
                        }
                    }
                // 注：LazyVerticalGrid 的预取由 Compose 自动管理
                // 图片加载优化主要通过 Coil 的缓存策略实现
            ) {
                // r179 任务F：按天/月/年分组的宫格（NONE = 平铺，行为同旧版）。
                // r278：gridCells 已外提到宫格容器（时间轴的月份索引要用同一份）。
                // r349：改成按**下标**惰性声明。原来是 `gridCells.forEach { item(...) }`，
                // 每次组合都要为**每一个**格子各建一条 lazy 条目（外加 key/span 两个 lambda）——
                // 4333 张就是一万多个对象、17k 图集更多，全在组合期主线程上造；而 lazy 的意义
                // 本来就是「只为可见项跑 itemContent」。现在只声明一条 items(count)。
                items(
                    count = gridCells.size,
                    key = { index -> gridCells[index].lazyKey() },
                    span = { index ->
                        if (gridCells[index] is GalleryCell.Header) GridItemSpan(local.gridColumns) else GridItemSpan(1)
                    },
                    contentType = { index -> if (gridCells[index] is GalleryCell.Header) "header" else "tile" }
                ) { index ->
                    when (val cell = gridCells[index]) {
                        is GalleryCell.Header -> {
                            // r278（方案一）：组头升格「大标题左 + 张数右」——iOS 相册同款层级。
                            // r328：结构收敛进 GroupHeaderRow，与四清单组头共用一份实现。
                            com.tabula.v3.ui.components.GroupHeaderRow(
                                label = cell.label,
                                countText = "${cell.count} " + AlbumCountLabel.unit(videoCount),
                                textColor = p.textColor,
                                secondaryTextColor = p.secondaryTextColor
                            )
                        }
                        is GalleryCell.Tile -> {
                            val image = cell.image
                            // 使用 Box 包装并注册位置（窗口坐标系），支持滑动多选
                            Box(
                                modifier = Modifier.onGloballyPositioned { coordinates ->
                                    val position = coordinates.positionInWindow()
                                    val size = coordinates.size
                                    dragSelectState.registerItemBounds(
                                        image.key,
                                        ItemBounds(
                                            left = position.x,
                                            top = position.y,
                                            right = position.x + size.width,
                                            bottom = position.y + size.height
                                        )
                                    )
                                }
                            ) {
                                PhotoGridItem(
                                    image = image,
                                    showHdrBadge = p.showHdrBadges,
                                    showMotionBadge = p.showMotionBadges,
                                    ordinal = tileOrdinalByKey[image.key] ?: 0,
                                    total = tileTotal,
                                    onClick = { sourceRect ->
                                        p.onImageClick(image, sourceRect, sortedImages)
                                    },
                                    // r193：视频不提供「设为封面」——封面加载走照片表 id，视频 id 会串号
                                    onSetCover = p.onSetCover?.takeIf { !image.isVideo }?.let { callback ->
                                        { callback(image.id) }
                                    },
                                    isSelectionMode = local.isSelectionMode,
                                    isSelected = image.key in local.selectedImageIds,
                                    onLongPress = {
                                        // 长按进入多选模式并选中当前图片
                                        if (!local.isSelectionMode) {
                                            HapticFeedback.heavyTap(context)
                                            local.isSelectionMode = true
                                            local.selectedImageIds = setOf(image.key)
                                        }
                                    },
                                    onToggleSelect = {
                                        toggleSelection(image.key)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }

            // r278（方案三/六）：右侧月度时间轴——单击跳月，长按（可拖）松手「只看这月」。
            // r350：可见性改由「宫格能否滚动」决定，不再要求 ≥3 个月份（见 railAvailable）。
            // r590：PLACE 档隐藏月份轴（与 CollectionScreen 的 FOLDER 同口径——组序不再是时间序）。
            if (!local.isSelectionMode && railAvailable && local.groupPeriod != GalleryGrouping.Period.PLACE) {
                val railScope = gridScope
                MonthTimelineRail(
                    onScrub = { frac ->
                        val total = gridState.layoutInfo.totalItemsCount
                        if (total > 0) {
                            val target = (frac * (total - 1)).toInt().coerceIn(0, total - 1)
                            railScope.launch { gridState.scrollToItem(target) }
                            // 药丸内容：目标位置所在月 + 地点
                            val mk = tileMonthsByIndex.getOrNull(target)
                            if (mk != null) {
                                val place = monthPlaceCache[mk]?.takeIf { it.isNotBlank() }
                                local.scrubLines = listOf(
                                    MonthTimelinePolicy.label(mk, java.time.YearMonth.now().year)
                                ) + (place?.let { listOf(it) } ?: emptyList())
                            } else {
                                local.scrubLines = emptyList()
                            }
                            local.scrollInfoVisible = true
                            local.scrollInfoHideJob?.cancel()
                            local.scrollInfoHideJob = railScope.launch {
                                kotlinx.coroutines.delay(1000)
                                local.scrollInfoVisible = false
                            }
                        }
                    },
                    scrubLines = local.scrubLines.toImmutableList(),
                    progress = railProgress,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxHeight()
                        .padding(
                            // r502（B6，与 CollectionScreen 同步）：padding = 拇指中心的活动范围，
                            // 配合 MonthTimelineRail「端点=拇指中心」语义，起/终点落在
                            // 第一行/最后一行照片中线。
                            top = railHalfRow,
                            bottom = navBarHeight + 64.dp + railHalfRow
                        )
                )
            }

            // r590：地点解析进度 / 缺权限说明（只在 PLACE 档显示，解析完自动消失）。
            if (local.groupPeriod == GalleryGrouping.Period.PLACE && placeEnabled) {
                val note = when {
                    !com.tabula.v3.data.repository.CardPlaceResolver.hasLocationPermission(context) ->
                        stringResource(R.string.gallery_place_permission_missing)
                    local.placeIndexProgress != null -> {
                        val (done, total) = local.placeIndexProgress!!
                        stringResource(R.string.gallery_place_parsing, done, total)
                    }
                    else -> null
                }
                note?.let {
                    Text(
                        text = it,
                        fontSize = LqFont.Caption,
                        color = p.secondaryTextColor,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .background(LqColor.background(p.isDarkTheme), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // r278（方案五）：底部筛选 Dock——多选模式让位给批量操作栏。
            if (!local.isSelectionMode) {
                FilterDock(
                    backdropLayer = gridLayer,
                    backdropOrigin = local.gridOrigin,
                    backdropCoordinates = local.gridCoords,
                    activeCount = dockActiveCount,
                    sections = dockSections,
                    resultLine = stringResource(R.string.gallery_dock_result_line, sortedImages.size, p.images.size),
                    onReset = {
                        local.filter = CollectionFilter()
                        local.timelineMonth = null
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)  // r280：与首页「卡片/图库」胶囊同一放置（navigationBarsPadding+24）
                )
            }
            }
        }
        }
        }

        // 多选模式底部操作栏
        androidx.compose.animation.AnimatedVisibility(
            visible = local.isSelectionMode && local.selectedImageIds.isNotEmpty(),
            enter = androidx.compose.animation.slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ),
            exit = androidx.compose.animation.slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(200)
            ),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            com.tabula.v3.ui.components.BatchActionBar {
                if (p.onCopyToAlbum != null) {
                    BatchActionItem(
                        icon = Icons.Outlined.ContentCopy,
                        label = stringResource(R.string.gallery_action_copy_to_album),
                        tint = Color(0xFF30D158),
                        onClick = {
                            local.isCopyMode = true
                            local.showAlbumPicker = true
                        }
                    )
                }
                if (p.onMoveToAlbum != null) {
                    BatchActionItem(
                        icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                        label = stringResource(R.string.gallery_action_move_to_album),
                        tint = LqColor.AccentBlue,
                        onClick = {
                            local.isCopyMode = false
                            local.showAlbumPicker = true
                        }
                    )
                }
                // r231：多选批量分享。删除放最后，与本页既有动作顺序一致。
                BatchActionItem(
                    icon = Icons.Outlined.Share,
                    label = stringResource(R.string.gallery_action_share),
                    tint = LqColor.AccentBlue,
                    onClick = { share(sortedImages.filter { it.key in local.selectedImageIds }
                        .map { ShareIntents.targetOf(it) }) }
                )
                if (p.onDeleteImages != null) {
                    BatchActionItem(
                        icon = Icons.Outlined.Delete,
                        label = stringResource(R.string.gallery_action_delete),
                        tint = Color(0xFFFF3B30),
                        onClick = { local.showDeleteImagesConfirm = true }
                    )
                }
            }
        }
        
        // 删除图片确认弹窗
        // r400：改用全 App 统一的 `LqConfirmDialog` —— 此前这里是 Material `AlertDialog`
        // （左对齐 + 右上角文字按钮），与回收站「清空 / 彻底删除」的居中胶囊按钮是两套观感。
        if (local.showDeleteImagesConfirm) {
            LqConfirmDialog(
                title = stringResource(R.string.gallery_delete_dialog_title),
                // r184：r174 起这里的删除走 softDeleteToRecycleBin（可从回收站还原），
                // 旧文案「永久删除，无法恢复」是失实的——按实际行为改。
                text = stringResource(R.string.gallery_delete_dialog_message, local.selectedImageIds.size),
                confirmText = stringResource(R.string.gallery_action_delete),
                cancelText = stringResource(R.string.gallery_action_cancel),
                isDestructive = true,
                onConfirm = {
                    p.onDeleteImages?.invoke(local.selectedImageIds.toList())
                    local.showDeleteImagesConfirm = false
                    exitSelectionMode()
                    HapticFeedback.mediumTap(context)
                },
                onDismiss = { local.showDeleteImagesConfirm = false }
            )
        }
        
        // 图集选择弹窗
        if (local.showAlbumPicker) {
            AlbumPickerDialog(
                albums = p.albums.filter { it.id != p.album.id }.toImmutableList(),  // 排除当前图集
                // r813：AlbumContentParams 里存的是 List（参数对象本身没改），这里转一次。
                allImages = p.allImages.toImmutableList(),
                title = if (local.isCopyMode) {
                    stringResource(R.string.gallery_action_copy_to_album)
                } else {
                    stringResource(R.string.gallery_action_move_to_album)
                },
                onAlbumSelected = { targetAlbumId ->
                    // 根据模式执行复制或移动操作
                    if (local.isCopyMode) {
                        p.onCopyToAlbum?.invoke(local.selectedImageIds.toList(), targetAlbumId)
                    } else {
                        p.onMoveToAlbum?.invoke(local.selectedImageIds.toList(), targetAlbumId)
                    }
                    local.showAlbumPicker = false
                    exitSelectionMode()
                    HapticFeedback.mediumTap(context)
                },
                onDismiss = { local.showAlbumPicker = false },
                isDarkTheme = p.isDarkTheme
            )
        }
        
        // 隐藏相册确认对话框
        // r400：与删除确认同源，一起走 `LqConfirmDialog`（普通动作 ⇒ 金色确认按钮）。
        if (local.showHideConfirm) {
            LqConfirmDialog(
                title = stringResource(R.string.gallery_hide_dialog_title),
                // r881：原模板是「${p.album}.name}」—— 插的是 Album 对象、`.name}` 是字面量，
                // 线上显示的是「隐藏「com.tabula.v3.data.model.Album@1a2b.name}」？」这种对象地址。
                // 迁资源时顺手修掉：传 p.album.name（用户看到的是真正的图集名）。
                text = stringResource(R.string.gallery_hide_dialog_message, p.album.name),
                confirmText = stringResource(R.string.gallery_action_hide),
                cancelText = stringResource(R.string.gallery_action_cancel),
                onConfirm = {
                    p.onHideClick?.invoke()
                    local.showHideConfirm = false
                    HapticFeedback.mediumTap(context)
                },
                onDismiss = { local.showHideConfirm = false }
            )
        }
        
        // r199：r187 把「从列表移除」菜单项下线后，这条确认链再无任何入口（无人置 true），
        // 连同 onDeleteEmptyClick / onDeleteEmptyAlbum 参数与 MainActivity 回调一并清除。
    }
}

/**
 * 照片网格项
 * 
 * 支持显示 HDR/Live 标识、长按设置封面、多选模式
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGridItem(
    image: ImageFile,
    // r835：按 ComposeParameterOrder 真修 —— 两个带默认值的开关原来排在无默认值的 onClick 之前
    //（老债，r833 改这个函数时行号失位暴露）。调用点全命名参数，挪位置零影响。
    onClick: (SourceRect) -> Unit,
    showHdrBadge: Boolean = false,
    showMotionBadge: Boolean = false,
    onSetCover: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongPress: () -> Unit = {},
    onToggleSelect: () -> Unit = {},
    /** r833（无障碍）：朗读用的序号与总数（0 = 不报位置）。 */
    ordinal: Int = 0,
    total: Int = 0
) {
    val context = LocalContext.current
    val imageLoader = remember { CoilSetup.getImageLoader(context) }
    val coordinatesHolder = remember { AlbumLayoutCoordinatesHolder() }
    var showCoverMenu by remember { mutableStateOf(false) }
    
    // 选中状态的动画
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.85f else 1f,
        animationSpec = if (com.tabula.v3.ui.components.rememberReduceMotion()) {
            androidx.compose.animation.core.snap()
        } else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "selectionScale"
    )

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .scale(selectionScale)
            .clip(RoundedCornerShape(4.dp))
            .onGloballyPositioned { coordinates ->
                coordinatesHolder.value = coordinates
            }
            // r833（无障碍）：宫格原来只有图片、没有可读文案，TalkBack 只能念「按钮」。
            // 这里补位置朗读（与牌堆同口径：只报位置，不报文件名）；点击/长按语义由 combinedClickable 提供。
            .semantics(mergeDescendants = true) {
                // semantics {} 不是 @Composable 作用域，取文案走 context.getString。
                if (ordinal > 0) {
                    contentDescription = context.getString(R.string.gallery_tile_position, ordinal, total)
                }
            }
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, 
                onClick = {
                    if (isSelectionMode) {
                        // 多选模式下，点击切换选中状态
                        HapticFeedback.lightTap(context)
                        onToggleSelect()
                    } else {
                        // 普通模式下，点击查看大图
                        HapticFeedback.lightTap(context)
                        val rect = coordinatesHolder.value?.takeIf { it.isAttached }?.boundsInRoot()
                        val sourceRect = if (rect != null) {
                            SourceRect(
                                x = rect.left,
                                y = rect.top,
                                width = rect.width,
                                height = rect.height,
                                cornerRadius = 4f
                            )
                        } else {
                            SourceRect()
                        }
                        onClick(sourceRect)
                    }
                },
                onLongClick = {
                    HapticFeedback.heavyTap(context)
                    if (!isSelectionMode) {
                        // 长按进入多选模式
                        onLongPress()
                    }
                    // r339：移除「多选模式长按设封面」分支——r292 起拖选处理器在多选模式
                    // 消费 down，该分支本就不可达；r334 门控不再吃 down 后它会在拖选
                    // 起手时误弹封面菜单。多选中的长按现在只属于拖选起手。
                }
            )
    ) {
        // 使用稳定的缓存键 —— 按 URI：照片与视频两张表的 `_ID` 同号是必然，
        // 共用一个缓存键会让视频拿到同号照片的缩略图。
        val cacheKey = remember(image.key) { "album_grid_${image.key}" }

        // 占位符背景色 - 在图片加载前显示，避免空白闪烁
        val isDarkTheme = LocalIsDarkTheme.current
        val placeholderColor = LqColor.fillStrong(isDarkTheme)

        // 先绘制占位符背景
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(placeholderColor)
        )

        if (image.isVideo) {
            // r193：视频混排 —— 首帧 + 居中播放角标，与系统相册页、回收站共用同一份构件。
            VideoTileFrame(image.uri, image.displayName)
        } else AsyncImage(
            model = ImageRequest.Builder(context)
                .data(image.uri)
                .size(Size(240, 240))
                .precision(Precision.INEXACT)
                .bitmapConfig(Bitmap.Config.RGB_565)
                // 启用硬件位图加速（Android 8.0+）- 更快的渲染
                .allowHardware(true)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                // 禁用 crossfade 动画 - 直接显示，减少视觉延迟
                .crossfade(false)
                .build(),
            contentDescription = image.displayName,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        
        // 选中状态遮罩和勾选标记
        if (isSelectionMode) {
            // 半透明遮罩
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isSelected) Color.Black.copy(alpha = 0.3f)
                        else Color.Transparent
                    )
            )
            
            // 勾选图标
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(24.dp)
                    .shadow(2.dp, CircleShape)
                    .background(
                        color = if (isSelected) LqColor.AccentBlue else Color.White.copy(alpha = 0.9f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(R.string.gallery_tile_selected),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    // 空心圆
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color.Transparent, CircleShape)
                            .clip(CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(2.dp)
                                .background(Color.White, CircleShape)
                        )
                    }
                }
            }
        }
        
        // HDR 标识 + 实况小徽标（r277 方案 B：Live 文字方签退役，改右下角同心圆）
        // r798：改用共用实现，本页那份私有副本已删（同一口径只留一处，防「改一边另一边不跟」）。
        val badgeInfo = com.tabula.v3.ui.components.rememberImageBadges(
            image = image,
            showHdr = showHdrBadge,
            showMotion = showMotionBadge
        )
        val badges = badgeInfo.textBadges
        
        if (badges.isNotEmpty() && !isSelectionMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                badges.forEach { badge ->
                    Box(
                        modifier = Modifier
                            .background(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(3.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            color = Color.White,
                            fontSize = LqFont.Micro,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        
        // r396：LIVE 小圆点回到右下角，左上角留给 24dp 选择勾选圈。
        // 分处对角后不再冲突 ⇒ 撤销 r388 的 !isSelectionMode 隐藏，选择模式下照常显示。
        if (badgeInfo.isLive) {
            com.tabula.v3.ui.components.LivePhotoMiniBadge(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
            )
        }
        
        // 设置封面菜单（非多选模式）
        if (showCoverMenu && onSetCover != null && !isSelectionMode) {
            // r759：同一处「圆角叠层」毛病（照片长按菜单）。落点在照片上，所以保留深色底，
            // 只把圆角交给内部 Surface —— 四角不再露出直角那一层。
            com.tabula.v3.ui.components.LqDropdownMenu(
                expanded = showCoverMenu,
                onDismissRequest = { showCoverMenu = false },
                cornerRadius = 12.dp,
                containerColor = Color(0xFF2C2C2E)
            ) {
                DropdownMenuItem(
                    text = { 
                        Text(
                            stringResource(R.string.gallery_action_set_cover),
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        ) 
                    },
                    onClick = {
                        showCoverMenu = false
                        onSetCover()
                    },
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

private class AlbumLayoutCoordinatesHolder(var value: LayoutCoordinates? = null)

/**
 * 图集选择弹窗
 */
@Composable
internal fun AlbumPickerDialog(
    // r813（性能审计 §五）：图集选择弹窗的封面池是图集级（几百张），改不可变后父层可跳过。
    albums: ImmutableList<Album>,
    allImages: ImmutableList<ImageFile>,
    onAlbumSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    isDarkTheme: Boolean,
    // r814：按 `ComposeParameterOrder` 真修 —— 带默认值的 title 原来排在无默认值参数之前
    // （既有违规，被 baseline 压着；r813 改类型后行号失位暴露）。调用点全命名参数，挪末尾零影响。
    // i18n：默认参数值不能调 stringResource ⇒ 默认改 null，进函数后解析为「移动到图集」。
    title: String? = null
) {
    val context = LocalContext.current
    val dialogTitle = title ?: stringResource(R.string.gallery_action_move_to_album)
    val imageLoader = remember { CoilSetup.getImageLoader(context) }
    val backgroundColor = com.tabula.v3.ui.components.lqSheetColor(isDarkTheme)
    val textColor = LqColor.primaryText(isDarkTheme)
    val secondaryTextColor = LqColor.secondaryText()
    
    // 每个图集项高度约 72dp，最多显示 3.5 个（可以看到下面还有内容）
    val maxListHeight = 72.dp * 3.5f

    // r314：封面查找从逐项 find 改为一次遍历建索引。真机 500+ 图集 × 上万张图，
    // 弹窗每次重组都要跑 O(相册×图) 次比较（下滑归类时能感知的卡顿）；
    // 只需覆盖被引用到的 coverImageId，一次 filter+associateBy 搞定。
    // 封面 id 来自照片表，池子里现在混着视频，不限定就可能拿同号的视频当封面画。
    val coverImagesById = remember(albums, allImages) {
        val coverIds = albums.mapNotNull { it.coverImageId }.toSet()
        allImages.filter { !it.isVideo && it.id in coverIds }.associateBy { it.id }
    }

    // r202：下滑归类弹窗淡入 + 轻微上移，接住查看器卡片让位的那段动画。
    // 原来 Dialog 是"啪"地整块出现，与查看器的飞出过渡接不上。
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val appearProgress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "albumPickerAppear"
    )

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = appearProgress
                    translationY = (1f - appearProgress) * 48f
                }
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            // 获取导航栏高度
            val navBarInsets = WindowInsets.navigationBars
            val navBarHeight = with(LocalDensity.current) { navBarInsets.getBottom(this).toDp() }
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(backgroundColor)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { /* 阻止点击穿透 */ }
                    .padding(bottom = navBarHeight)  // 底部留出导航栏空间
            ) {
                // 顶部拖拽指示器
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp, 4.dp)
                            .background(
                                color = Color.Gray.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(2.dp)
                            )
                    )
                }
                
                // 标题
                Text(
                    text = dialogTitle,
                    color = textColor,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                
                if (albums.isEmpty()) {
                    // 空状态
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.gallery_picker_empty),
                            color = secondaryTextColor,
                            fontSize = LqFont.Body
                        )
                    }
                } else {
                    // 图集列表 - 最多显示约 3.5 个
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxListHeight)
                    ) {
                        items(albums.size, key = { albums[it].id }) { index ->
                            val album = albums[index]
                            val coverImage = album.coverImageId?.let { coverImagesById[it] }
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        onAlbumSelected(album.id)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 封面图片或 Emoji
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            color = if (album.color != null) 
                                                Color(album.color).copy(alpha = 0.2f) 
                                            else LqColor.AccentBlue.copy(alpha = 0.15f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (coverImage != null) {
                                        // 显示封面图片
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(coverImage.uri)
                                                .size(coil.size.Size(144, 144))
                                                .precision(Precision.INEXACT)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = album.name,
                                            imageLoader = imageLoader,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        // 显示 Emoji 或默认图标
                                        Text(
                                            text = album.emoji ?: "📁",
                                            fontSize = LqFont.Headline
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.width(14.dp))
                                
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = album.name,
                                        color = textColor,
                                        fontSize = LqFont.Callout,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        // 「张」而不是「张照片」：这里只有总数、没有照片/视频的拆分，
                                        // 而总数现在含视频 —— 与图库瓦片同一写法。
                                        text = stringResource(R.string.gallery_album_count, album.imageCount),
                                        color = secondaryTextColor,
                                        fontSize = LqFont.Caption
                                    )
                                }
                                
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = secondaryTextColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .scale(scaleX = -1f, scaleY = 1f)  // 翻转成向右箭头
                                )
                            }
                        }
                    }
                }
                
                // 取消按钮
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.gallery_action_cancel),
                        color = LqColor.AccentBlue,
                        fontSize = LqFont.Callout,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * 通过 URI 从 MediaStore 查条目信息
 * 用于加载已清理原图后同步到系统相册的图片
 *
 * 视频 URI 也走这里，所以三处必须一起对：`ORIENTATION` 是图片表独有的列（视频表按它取会抛异常，
 * 整个条目直接丢掉）；类型看 MIME（不认 MIME 就会把视频当照片画）；`DATE_MODIFIED` 是秒，
 * 而全应用的日期都是毫秒 —— 不换算的话这一条会排到 1970 那头，分组也归错。
 */
private fun queryImageFromUri(
    contentResolver: android.content.ContentResolver,
    uri: android.net.Uri
): ImageFile? {
    return try {
        val projection = arrayOf(
            android.provider.MediaStore.MediaColumns._ID,
            android.provider.MediaStore.MediaColumns.DISPLAY_NAME,
            android.provider.MediaStore.MediaColumns.DATE_MODIFIED,
            android.provider.MediaStore.MediaColumns.SIZE,
            android.provider.MediaStore.MediaColumns.WIDTH,
            android.provider.MediaStore.MediaColumns.HEIGHT,
            android.provider.MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            android.provider.MediaStore.MediaColumns.MIME_TYPE,
            android.provider.MediaStore.Images.Media.ORIENTATION
        )

        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns._ID))
                val displayName = cursor.getString(cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)) ?: "Unknown"
                val dateModified = cursor.getLong(cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.DATE_MODIFIED))
                val size = cursor.getLong(cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.SIZE))
                val width = cursor.getInt(cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.WIDTH))
                val height = cursor.getInt(cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.HEIGHT))
                val bucketName = cursor.getString(cursor.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.BUCKET_DISPLAY_NAME))
                val mimeColumn = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.MIME_TYPE)
                val mimeType = if (mimeColumn >= 0) cursor.getString(mimeColumn) else null
                // 视频表没有这一列，取不到就当 0
                val orientationColumn = cursor.getColumnIndex(android.provider.MediaStore.Images.Media.ORIENTATION)
                val orientation = if (orientationColumn >= 0) cursor.getInt(orientationColumn) else 0

                ImageFile(
                    id = id,
                    uri = uri,
                    displayName = displayName,
                    dateModified = dateModified * 1000,
                    size = size,
                    width = width,
                    height = height,
                    bucketDisplayName = bucketName,
                    orientation = orientation,
                    isVideo = mimeType?.startsWith("video/") == true,
                    mimeType = mimeType
                )
            } else null
        }
    } catch (e: Exception) {
        android.util.Log.w("AlbumViewScreen", "Failed to query image from URI: $uri", e)
        null
    }
}

/**
 * r428：相册浏览页「⋯」下拉菜单——从 AlbumContentView 抽出（dex 红线：原函数寄存器 256 超 255）。
 * 菜单项：编辑 / 屏蔽推荐 / 隐藏（走确认框）/ 取消隐藏（可选回调 null 时对应项不显示）。
 */
@Composable
private fun AlbumViewDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isExcludedFromRecommend: Boolean,
    onEditClick: () -> Unit,
    onExcludeRecommend: (() -> Unit)?,
    onHideConfirm: (() -> Unit)?,
    onUnhideClick: (() -> Unit)?
) {
    val context = LocalContext.current
    // r759（用户报障「卡片切了圆角，但底下还有一层没切圆角」）：圆角改成交给 M3 的 shape 参数，
    // 不再用 modifier.background 叠一层（那层会被内部 Surface 的四角盖住）。与回收站共用 LqDropdownMenu。
    com.tabula.v3.ui.components.LqDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        width = 180.dp
    ) {
        // 编辑相册
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(R.string.gallery_action_edit),
                    color = textColor,
                    fontWeight = FontWeight.Medium
                )
            },
            onClick = {
                onDismiss()
                onEditClick()
            },
            leadingIcon = {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = secondaryTextColor,
                    modifier = Modifier.size(20.dp)
                )
            },
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // 屏蔽/取消屏蔽推荐（如果回调存在）
        if (onExcludeRecommend != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (isExcludedFromRecommend) stringResource(R.string.gallery_action_unexclude)
                        else stringResource(R.string.gallery_action_exclude),
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    )
                },
                onClick = {
                    onDismiss()
                    HapticFeedback.lightTap(context)
                    onExcludeRecommend()
                },
                leadingIcon = {
                    Icon(
                        if (isExcludedFromRecommend) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
                        contentDescription = null,
                        tint = if (isExcludedFromRecommend) Color(0xFF34C759) else secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                },
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 隐藏相册（如果确认回调存在）
        if (onHideConfirm != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.gallery_action_hide),
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    )
                },
                onClick = {
                    onDismiss()
                    onHideConfirm()
                },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                },
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 取消隐藏相册（如果相册已隐藏）
        if (onUnhideClick != null) {
            // 分隔线
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(0.5.dp)
                    .background(secondaryTextColor.copy(alpha = 0.2f))
            )

            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.gallery_action_unhide),
                        color = textColor,
                        fontWeight = FontWeight.Medium
                    )
                },
                onClick = {
                    onDismiss()
                    onUnhideClick()
                    HapticFeedback.lightTap(context)
                },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Visibility,
                        contentDescription = null,
                        tint = Color(0xFF34C759),
                        modifier = Modifier.size(20.dp)
                    )
                },
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}


/**
 * r428：「TaTa 占领了你的相册」空相册状态——从 AlbumContentView 抽出（dex 红线降寄存器）。
 */
@Composable
private fun TataEmptyAlbumState(
    textColor: Color,
    secondaryTextColor: Color
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
    // 空状态 - TaTa 占领相册
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // TaTa 图片
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.logo)
                    .crossfade(true)
                    .build(),
                contentDescription = "TaTa",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(160.dp)
                    .clip(RoundedCornerShape(20.dp))
            )

            Spacer(modifier = Modifier.height(28.dp))

            // 主标题
            Text(
                text = stringResource(R.string.gallery_empty_tata_title),
                color = textColor,
                fontSize = LqFont.Headline,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 副标题 - TaTa 强调显示
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "TaTa",
                    color = LqColor.AccentBlue,
                    fontSize = LqFont.Title,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.gallery_empty_tata_suffix),
                    color = textColor.copy(alpha = 0.8f),
                    fontSize = LqFont.Callout,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 提示文字
            Text(
                text = stringResource(R.string.gallery_empty_tata_hint),
                color = secondaryTextColor,
                fontSize = LqFont.Body,
                textAlign = TextAlign.Center
            )
        }
    }
        }
    }
}

// r573：顶部栏（多选/普通双态）+ 搜索输入行——从 AlbumContentView 抽顶层（寄存器降压）。
// 原内联块；状态写入全部改为回调，块内不持有任何状态。
@Composable
private fun AlbumTopBarArea(
    isSelectionMode: Boolean,
    // r812：顶栏三份集合（已选 / 月份轴 / 地点缓存）同改不可变。
    selectedImageIds: ImmutableSet<String>,
    exitSelectionMode: () -> Unit,
    toggleSelectAll: () -> Unit,
    onNavigateBack: () -> Unit,
    album: Album,
    filter: CollectionFilter,
    timelineMonth: java.time.YearMonth?,
    onFilterReset: () -> Unit,
    viewMode: MediaViewMode,
    onViewModeChange: (MediaViewMode) -> Unit,
    searchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    onHideMenuConfirm: () -> Unit,
    onEditClick: () -> Unit,
    isExcludedFromRecommend: Boolean,
    onExcludeFromRecommend: ((Boolean) -> Unit)?,
    onUnhideClick: (() -> Unit)?,
    imagesCount: Int,
    sortedImagesCount: Int,
    photoCount: Int,
    videoCount: Int,
    scrollInfoVisible2: Boolean,
    currentMonthIndex: Int,
    timelineMonths: ImmutableList<Int>,
    monthPlaceCache: ImmutableMap<Int, String>,
    firstVisibleMillis: Long?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    pageScope: kotlinx.coroutines.CoroutineScope,
    textColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(modifier) {
// 顶部栏 - 根据多选模式切换显示内容
AnimatedContent(
    targetState = isSelectionMode,
    transitionSpec = {
        fadeIn(animationSpec = tween(200)) togetherWith
        fadeOut(animationSpec = tween(200))
    },
    label = "topBarTransition"
) { selectionMode ->
    if (selectionMode) {
        // r750：统一选择态顶栏（本页原本字号更大、Close 无偏移，参数保留原观感）。
        com.tabula.v3.ui.components.LqSelectionTopBar(
            selectedCount = selectedImageIds.size,
            onCancel = { exitSelectionMode() },
            textColor = textColor,
            titleFontSize = LqFont.Title,
            closeIconOffset = 0.dp,
            selectAllLabel = if (selectedImageIds.size == imagesCount) {
                stringResource(R.string.gallery_action_deselect_all)
            } else {
                stringResource(R.string.gallery_action_select_all)
            },
            onToggleSelectAll = { toggleSelectAll() }
        )
    } else {
        // 普通模式顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // r856（P2-05 余量）：死高 56dp 在字体 2.0 下把「Camera / 6 张照片 · 6 个视频」
                // 两行压扁（实测副标题 bounds 只剩 39px = 15dp，与宫格贴在一起）。改高度下限。
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.gallery_action_back),
                    tint = textColor
                )
            }

            Column(modifier = Modifier.weight(1f).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // r287：点顶部固定区（标题/统计）同样回最新照片，与右侧切换行一致。
                if ((if (viewMode == MediaViewMode.LIST) listState.firstVisibleItemIndex else gridState.firstVisibleItemIndex) > 0) {
                    pageScope.launch { if (viewMode == MediaViewMode.LIST) listState.animateScrollToItem(0) else gridState.animateScrollToItem(0) }
                }
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (album.emoji != null) {
                        Text(text = album.emoji, fontSize = LqFont.Title)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = album.name,
                        color = textColor,
                        fontSize = LqFont.Title,
                        fontWeight = FontWeight.Bold,
                        // r859：320dp + 字体 2.0 实测标题被折成「Camer / a」——中文按字断行会留孤字。
                        // 与共享顶栏 `LqTopBar.TitleText` 同一口径：单行 + 省略号。
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
// r278：有筛选（含时间轴只看这月）时头部如实给结果数，点一下全清。
                val filterActive = filter.isActive || timelineMonth != null
                // r282：滚动/拖时间轴时统计行**原位**显示「时间 · 地点」（高度零变化，蓝字无底色）。
                val scrollInfoActive = scrollInfoVisible2 && !filterActive
                val scrollInfoText = if (scrollInfoActive && currentMonthIndex >= 0) {
                    val mk = timelineMonths[currentMonthIndex]
                    val place = monthPlaceCache[mk]?.takeIf { it.isNotBlank() }
                    // r292：优先用「年·月·日」（滚动时逐日变化）；取不到时间戳退回月份。
                    val stampDate = firstVisibleMillis?.let { millis ->
                        java.time.Instant.ofEpochMilli(millis)
                            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    }
                    val stamp = if (stampDate != null) {
                        stringResource(
                            R.string.gallery_date_ymd,
                            stampDate.year,
                            stampDate.monthValue,
                            stampDate.dayOfMonth
                        )
                    } else {
                        MonthTimelinePolicy.label(mk, java.time.YearMonth.now().year)
                    }
                    stamp + (place?.let { " · $it" } ?: "")
                } else null
                Text(
                    text = when {
                        scrollInfoActive -> scrollInfoText ?: ""
                        filterActive ->
                            AlbumCountLabel.filtered(sortedImagesCount, imagesCount, videoCount) +
                                stringResource(R.string.gallery_count_tap_to_clear)
                        else -> AlbumCountLabel.summary(photoCount, videoCount)
                    },
                    color = if (scrollInfoActive || filterActive) LqColor.AccentBlue else secondaryTextColor,
                    fontWeight = if (scrollInfoActive) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = LqFont.Caption,
                    // r859：320dp + 字体 2.0 实测这行折成「11 张照片 / · 6 个视频」并顶到宫格；
                    // 411dp + 2.0 则把「频」挤成孤字一行。与共享顶栏 `LqTopBar.SubtitleText` 同口径：
                    // 单行 + 省略号，宁可少显示一个词，也不留孤字、不撑高顶栏。
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (filterActive && !scrollInfoActive) Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onFilterReset()
                    } else Modifier
                )
            }

            // r771：组合期只读一个布尔（derivedStateOf），避免每次跨项滚动都重组本行。
            val canBackToTop by remember(viewMode) {
                derivedStateOf {
                    (if (viewMode == MediaViewMode.LIST) listState.firstVisibleItemIndex
                    else gridState.firstVisibleItemIndex) > 0
                }
            }
            // r282：点顶部空白区回最新照片（已滚动过才响应，防误触）。
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (canBackToTop) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    pageScope.launch { if (viewMode == MediaViewMode.LIST) listState.animateScrollToItem(0) else gridState.animateScrollToItem(0) }
                } else Modifier
            ) {
                // 宫格/列表切换：与四清单页同一枚构件
                // r303：与同一行最右「⋯」的**字形**同口径（20dp 盒 × 83% 光学内缩）。
                // r525（⑨）：搜索开关——与四清单页同一形态。
                IconButton(onClick = {
                    onSearchActiveChange(!searchActive)
                    if (!searchActive) onSearchTextChange("")
                }) {
                    Icon(
                        if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (searchActive) {
                            stringResource(R.string.gallery_action_close_search)
                        } else {
                            stringResource(R.string.gallery_action_search)
                        },
                        tint = textColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                ViewModeToggle(viewMode, textColor) { onViewModeChange(it) }
                Spacer(modifier = Modifier.width(4.dp))
                Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                    IconButton(onClick = { onShowMenuChange(true) }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.gallery_action_more),
                            tint = textColor
                        )
                    }

                // r621：菜单装配块（6 个 lambda）抽顶层降寄存器。
                AlbumTopBarMenu(
                    expanded = showMenu,
                    onShowMenuChange = onShowMenuChange,
                    textColor = textColor,
                    secondaryTextColor = secondaryTextColor,
                    isExcludedFromRecommend = isExcludedFromRecommend,
                    onEditClick = onEditClick,
                    onExcludeFromRecommend = onExcludeFromRecommend,
                    onHideMenuConfirm = onHideMenuConfirm,
                    onUnhideClick = onUnhideClick
                )
                }
            }
        }
    }
}

// r525（⑨）：搜索输入框——只在 searchActive 时渲染（与四清单页同一形态）。
// r621：整行抽顶层降寄存器。
if (searchActive) {
    AlbumSearchRow(
        searchText = searchText,
        onSearchTextChange = onSearchTextChange,
        textColor = textColor,
        secondaryTextColor = secondaryTextColor
    )
}
    }
}

/**
 * r621：相册页顶栏「⋯」菜单装配块（6 个 lambda）从 [AlbumTopBarArea] 抽出降寄存器。
 * 行为一字未改；菜单开关状态仍由调用方持有（onShowMenuChange）。
 */
@Composable
private fun AlbumTopBarMenu(
    expanded: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    textColor: Color,
    secondaryTextColor: Color,
    isExcludedFromRecommend: Boolean,
    onEditClick: () -> Unit,
    onExcludeFromRecommend: ((Boolean) -> Unit)?,
    onHideMenuConfirm: () -> Unit,
    onUnhideClick: (() -> Unit)?
) {
    val context = LocalContext.current
    AlbumViewDropdownMenu(
        expanded = expanded,
        onDismiss = { onShowMenuChange(false) },
        textColor = textColor,
        secondaryTextColor = secondaryTextColor,
        isExcludedFromRecommend = isExcludedFromRecommend,
        onEditClick = {
            onShowMenuChange(false)
            onEditClick()
        },
        onExcludeRecommend = onExcludeFromRecommend?.let { cb ->
            {
                onShowMenuChange(false)
                HapticFeedback.lightTap(context)
                cb(!isExcludedFromRecommend)
            }
        },
        onHideConfirm = {
            onShowMenuChange(false)
            onHideMenuConfirm()
        },
        onUnhideClick = onUnhideClick?.let { cb ->
            {
                onShowMenuChange(false)
                cb()
                HapticFeedback.lightTap(context)
            }
        }
    )
}

/**
 * r621：相册页搜索输入行（r525 形态）从 [AlbumTopBarArea] 抽出降寄存器。
 */
@Composable
private fun AlbumSearchRow(
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    textColor: Color,
    secondaryTextColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = secondaryTextColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.OutlinedTextField(
            value = searchText,
            onValueChange = { onSearchTextChange(it) },
            placeholder = {
                Text(
                    stringResource(R.string.gallery_search_hint),
                    color = secondaryTextColor,
                    fontSize = LqFont.Caption
                )
            },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = textColor, fontSize = LqFont.Body),
            modifier = Modifier.weight(1f)
        )
    }
}
