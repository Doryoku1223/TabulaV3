package com.tabula.v3.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import com.tabula.v3.data.model.ImageFeatures
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.ImageFeatureDetector
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.withPermit

/**
 * 图片特征缓存 - 避免重复检测导致闪烁
 */
private object ImageFeatureCache {
    // 缓存：imageId -> (enableHdr, enableMotion) -> features
    private val cache = ConcurrentHashMap<Long, ConcurrentHashMap<Pair<Boolean, Boolean>, ImageFeatures>>()
    
    fun get(imageId: Long, enableHdr: Boolean, enableMotion: Boolean): ImageFeatures? {
        return cache[imageId]?.get(Pair(enableHdr, enableMotion))
    }
    
    fun put(imageId: Long, enableHdr: Boolean, enableMotion: Boolean, features: ImageFeatures) {
        cache.getOrPut(imageId) { ConcurrentHashMap() }[Pair(enableHdr, enableMotion)] = features
    }
    
    fun clear() {
        cache.clear()
    }
}

@Composable
fun rememberImageFeatures(
    image: ImageFile,
    enableHdr: Boolean,
    enableMotion: Boolean
): ImageFeatures? {
    val context = LocalContext.current
    
    // 先从缓存获取，避免初始值为 null 导致闪烁
    val cachedFeatures = remember(image.id, enableHdr, enableMotion) {
        ImageFeatureCache.get(image.id, enableHdr, enableMotion)
    }
    
    var features by remember(image.id, enableHdr, enableMotion) {
        mutableStateOf(cachedFeatures)
    }

    LaunchedEffect(image.id, enableHdr, enableMotion) {
        if (!enableHdr && !enableMotion) {
            features = null
            return@LaunchedEffect
        }
        
        // 如果已有缓存，直接使用
        val cached = ImageFeatureCache.get(image.id, enableHdr, enableMotion)
        if (cached != null) {
            features = cached
            return@LaunchedEffect
        }

        val detected = ImageFeatureDetector.detect(
            context = context,
            uri = image.uri,
            checkHdr = enableHdr,
            checkMotion = enableMotion
        )
        
        ImageFeatureCache.put(image.id, enableHdr, enableMotion, detected)
        features = detected
    }

    return features
}

/**
 * r764：宫格 HDR 角标的并发闸门。
 *
 * 一屏宫格二三十个格子，各自 `LaunchedEffect` 同时 `openInputStream` 会把 IO 线程和
 * 文件句柄一次打满（手机图集同款写法，只是那边的清单没有四清单长）。这里限到 3 个并发：
 * 排队的格子先不画角标，轮到了再出现 —— 用户看到的是「角标陆续补上」，不是滚动掉帧。
 */
private const val GRID_PROBE_SLOTS = 3

private val gridProbeSlots = kotlinx.coroutines.sync.Semaphore(GRID_PROBE_SLOTS)

/**
 * 已算过的 HDR 结论。
 *
 * 两个缓存键都查：HDR 判定与「实况标注」开关无关，同一张图在手机图集用 (true,true) 算过，
 * 手机独有的宫格就能直接复用 —— 不必为了一个角标再解一次图。
 */
private fun cachedHdr(imageId: Long): Boolean? =
    ImageFeatureCache.get(imageId, true, false)?.isHdr
        ?: ImageFeatureCache.get(imageId, true, true)?.isHdr

/**
 * r764：宫格角标的 HDR 判定（手机独有清单 / 四清单共用宫格）。
 *
 * **与 [rememberImageFeatures] 同一份缓存、同一套检测**，否则同一张照片会在手机图集显示
 * HDR、在手机独有里不显示 —— 那正是这一轮要消灭的不一致。两条差别：
 *
 * ① 并发上限 [GRID_PROBE_SLOTS]（见 [gridProbeSlots]）；
 * ② **只问 HDR**（`checkMotion = false`）：手机独有的实况结论来自深扫缓存，不需要为了
 *    一个角标再读一遍文件末尾那 512KB（实况探测要做的事）。
 *
 * 单张未命中缓存的代价（Android 14，一次）：两次 `openInputStream` + ExifInterface 解析
 * （XMP 一次、EXIF 提示一次）、两次 MediaStore 列探测（猜的列名不存在即返回）、
 * 一次 1/8 采样 `decodeDrawable` + 一次 1/4 采样 `decodeBitmap`（≈3MB 瞬时）。
 * 并发 3 ⇒ 峰值瞬时位图 ≈9MB、同时在读的文件 3 个。
 */
@Composable
fun rememberHdrBadge(
    imageId: Long?,
    uri: String?,
    showHdr: Boolean
): Boolean {
    if (!showHdr) return false
    val id = imageId ?: return false
    val parsedUri = uri?.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: return false
    val context = LocalContext.current

    var hdr by remember(id, showHdr) { mutableStateOf(cachedHdr(id) == true) }

    LaunchedEffect(id, showHdr) {
        cachedHdr(id)?.let { value ->
            hdr = value
            return@LaunchedEffect
        }
        hdr = gridProbeSlots.withPermit {
            cachedHdr(id)?.let { value -> return@withPermit value }
            val detected = ImageFeatureDetector.detect(
                context = context,
                uri = parsedUri,
                checkHdr = true,
                checkMotion = false
            )
            ImageFeatureCache.put(id, true, false, detected)
            detected.isHdr
        }
    }

    return hdr
}

/**
 * 预加载图片特征（用于提前检测即将显示的图片）
 */
suspend fun preloadImageFeatures(
    context: android.content.Context,
    image: ImageFile,
    enableHdr: Boolean,
    enableMotion: Boolean
) {
    if (!enableHdr && !enableMotion) return
    
    // 已缓存则跳过
    if (ImageFeatureCache.get(image.id, enableHdr, enableMotion) != null) return
    
    val detected = ImageFeatureDetector.detect(
        context = context,
        uri = image.uri,
        checkHdr = enableHdr,
        checkMotion = enableMotion
    )
    
    ImageFeatureCache.put(image.id, enableHdr, enableMotion, detected)
}
