package com.tabula.v3.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.graphics.scale
import coil.imageLoader
import coil.memory.MemoryCache
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * 牌堆两张 Genie 动画位图（r937，P1-7「预加载状态」这一刀，牌堆状态机拆分的第三块）。
 *
 * 原来这两份状态各 4 个字段（bitmap / 是否在加载 / Job / 正在加载的图片 id）以上滑删除、下滑归类两组
 * 完全重复的形式铺在 `SwipeableCardStackContent` 里，加两段几乎逐行相同的加载函数、两段等 100ms 的
 * 等待循环，以及三处回收（`resetDragState` / 退出归类阈值 / `DisposableEffect`）。
 *
 * 现在两份状态各是一个 [Slot]，加载、等待、回收都在这里，**「谁在什么时候写」与原来逐项一致**：
 * - 方向确认早于松手就开始加载（上滑锁 `UP` → 删除位图，下滑锁 `DOWN` → 归类位图），
 *   落地时仍做「方向 + 图片 id + 协程存活」三重校验，不满足就当场回收（原逻辑原样照搬）；
 * - 松手时最多等 100ms，超时才退回现场 `createGenieBitmapFast`（尺寸由调用方按卡片高度算，留在原地）；
 * - 命中 Coil 内存缓存时缩到 ≤250px（`filter=false`），未命中走 `createGenieBitmapFast(250, 250)`。
 *
 * 刻意没搬的：`createGenieBitmapFast` 本体在 `GenieEffect.kt`（无状态工具函数）；
 * 目标坐标计算与 `genieController.startAnimation` 留在调用方 —— 它们要读 `topCardBounds`、
 * 容器坐标与回调，搬进这里只是把几何参数换个地方传，不降耦合。
 */
@Stable
internal class DeckGeniePreload(
    private val context: Context,
    private val scope: CoroutineScope,
    private val currentDirection: () -> SwipeDirection,
) {
    /** 一份预加载位图的全套状态：位图本体 + 是否在加载 + 任务 + 发起时的图片 id（用于落地校验）。 */
    private class Slot {
        var bitmap by mutableStateOf<Bitmap?>(null)
        var isLoading by mutableStateOf(false)
        var job by mutableStateOf<Job?>(null)
        var imageId by mutableStateOf<Long?>(null)
    }

    /** 下滑归类要用的位图（方向锁为 `DOWN` 时才收）。 */
    private val genie = Slot()

    /** 上滑删除要用的位图（方向锁为 `UP` 时才收）。 */
    private val delete = Slot()

    /** 方向锁定为下滑时尽早开始加载归类位图；已在加载或已有位图就直接返回（原函数自带同款判据）。 */
    fun preloadGenie(image: ImageFile?) = start(genie, image, SwipeDirection.DOWN)

    /** 方向锁定为上滑时尽早开始加载删除位图。 */
    fun preloadDelete(image: ImageFile?) = start(delete, image, SwipeDirection.UP)

    /**
     * 取得归类位图：最多等 100ms 让在飞的预加载落地，超时返回 null 交给调用方现场加载。
     *
     * 不清状态 —— 调用方用完后还要 [clearGenie]（位图已作为局部变量交给动画，原代码同样在
     * 启动动画前把字段清空）。
     */
    suspend fun awaitGenieBitmap(): Bitmap? = await(genie)

    /** 取得删除位图，语义同 [awaitGenieBitmap]。 */
    suspend fun awaitDeleteBitmap(): Bitmap? = await(delete)

    /** 位图已交给动画：清掉字段与加载标记（原代码松手分支里的那两行）。 */
    fun clearGenie() {
        genie.bitmap = null
        genie.isLoading = false
    }

    fun clearDelete() {
        delete.bitmap = null
        delete.isLoading = false
    }

    /**
     * 手指退回归类第一阈值以内：回收归类位图并清标记。
     *
     * 与 [resetAll] 的区别：这里**不动** Job 与图片 id（原代码就没动，别顺手统一）。
     */
    fun releaseGenieBitmap() {
        genie.bitmap?.let { if (!it.isRecycled) it.recycle() }
        genie.bitmap = null
        genie.isLoading = false
    }

    /** `resetDragState()` 的复位：取消在飞任务、回收两份位图、连图片 id 一起清。 */
    fun resetAll() {
        cancelAndRecycle(genie)
        cancelAndRecycle(delete)
    }

    /** 组件销毁：取消任务并回收位图（不动加载标记，原 `onDispose` 就是这样）。 */
    fun dispose() {
        genie.job?.cancel()
        delete.job?.cancel()
        genie.bitmap?.let { if (!it.isRecycled) it.recycle() }
        genie.bitmap = null
        delete.bitmap?.let { if (!it.isRecycled) it.recycle() }
        delete.bitmap = null
    }

    /**
     * 固定标签点击路径：没有位图就先发起加载，并最多等 100ms。
     *
     * 与外部的「取位图」分开，是因为这条路径（`fixedTagTriggerIndex`）等完后由
     * `executeGenieAnimation` 再走一次 [awaitGenieBitmap]（那时已经落地，不会重复等）。
     */
    suspend fun prepareGenieBitmap(image: ImageFile?) {
        if (genie.bitmap == null) {
            preloadGenie(image)
            var waitTime = 0
            while (genie.isLoading && waitTime < 100) {
                delay(10)
                waitTime += 10
            }
        }
    }

    /** 预加载失败 / 超时后的现场加载（尺寸由调用方按卡片高度算好再传）。 */
    suspend fun createFastBitmap(image: ImageFile, width: Int, height: Int): Bitmap? =
        withContext(Dispatchers.IO) { createGenieBitmapFast(context, image.uri, width, height) }

    private fun start(slot: Slot, image: ImageFile?, requiredDirection: SwipeDirection) {
        if (slot.isLoading || slot.bitmap != null) return
        val targetImage = image ?: return

        // 记录开始预加载时的图片 ID，落地时用来确认「还是同一张」
        val targetImageId = targetImage.id
        slot.imageId = targetImageId
        slot.isLoading = true

        // 取消之前的预加载任务（如果有）
        slot.job?.cancel()

        // 使用 DEFAULT 启动模式，避免在 drag 事件里同步启动协程的开销
        slot.job = scope.launch(Dispatchers.IO, start = CoroutineStart.DEFAULT) {
            try {
                val bitmap = loadBitmap(targetImage)

                withContext(Dispatchers.Main.immediate) {
                    // 三重检查：方向、图片 ID、协程是否被取消
                    if (currentDirection() == requiredDirection &&
                        slot.imageId == targetImageId &&
                        coroutineContext.isActive
                    ) {
                        slot.bitmap = bitmap
                    } else {
                        // 条件不满足，释放 bitmap
                        bitmap?.recycle()
                    }
                    slot.isLoading = false
                    slot.job = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main.immediate) {
                    slot.isLoading = false
                    slot.job = null
                }
            }
        }
    }

    /** 缓存命中就缩到 Genie 需要的尺寸（CPU 密集，仍在 IO 线程）；未命中走快速文件解码。 */
    private fun loadBitmap(image: ImageFile): Bitmap? {
        val cachedBitmap = context.imageLoader.memoryCache?.get(
            MemoryCache.Key("card_${image.id}")
        )?.bitmap

        if (cachedBitmap != null && !cachedBitmap.isRecycled) {
            // 创建缩放副本（不修改缓存中的原图）；filter=false 加速，Genie 动画不需要高质量缩放
            val maxSize = 250
            val scale = minOf(
                maxSize.toFloat() / cachedBitmap.width,
                maxSize.toFloat() / cachedBitmap.height,
                1f
            )
            val targetWidth = (cachedBitmap.width * scale).toInt().coerceAtLeast(50)
            val targetHeight = (cachedBitmap.height * scale).toInt().coerceAtLeast(50)
            return cachedBitmap.scale(targetWidth, targetHeight, filter = false)
        }

        return createGenieBitmapFast(context, image.uri, 250, 250)
    }

    private suspend fun await(slot: Slot): Bitmap? {
        var bitmap = slot.bitmap
        if (bitmap == null && slot.isLoading) {
            // 等待预加载完成（最多 100ms）
            val startWait = SystemClock.uptimeMillis()
            while (bitmap == null && slot.isLoading && SystemClock.uptimeMillis() - startWait < 100) {
                delay(10)
                bitmap = slot.bitmap
            }
        }
        return bitmap
    }

    private fun cancelAndRecycle(slot: Slot) {
        slot.job?.cancel()
        slot.job = null
        slot.bitmap?.let { if (!it.isRecycled) it.recycle() }
        slot.bitmap = null
        slot.isLoading = false
        slot.imageId = null
    }
}

/**
 * 持有者只建一次（拖动中重建会把在飞的预加载任务丢掉）。
 *
 * `scope` 与方向来源由调用方传入：预加载落地时要读方向锁，任务要挂在牌堆自己的组合作用域上。
 * 方向用 lambda 而不是直接收 `DeckDragState`，是因为摸牌样式（DRAW）有自己的方向锁字段。
 *
 * ⚠️ 方向来源**刻意不进 `remember` 的 key**（lambda 每次重组都是新实例，进了就会每帧重建持有者）。
 * 代价是：调用方如果把方向状态本身做成「可被 key 重建」的对象，这里会读到旧对象的快照 ——
 * 现状两个调用方的方向字段都是 `remember { mutableStateOf(...) }`，恒稳定，安全。
 */
@Composable
internal fun rememberDeckGeniePreload(
    context: Context,
    scope: CoroutineScope,
    currentDirection: () -> SwipeDirection,
): DeckGeniePreload = remember(context, scope) {
    DeckGeniePreload(context = context, scope = scope, currentDirection = currentDirection)
}
