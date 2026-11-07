package com.liangqing.photos.hash

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tabula.v3.data.cache.HashBackfillPolicy
import com.tabula.v3.data.cache.HashBackfillProgress
import com.tabula.v3.data.cache.ImageHashCache
import com.tabula.v3.data.repository.PerceptualHash
import com.tabula.v3.data.repository.RecommendationEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * r243：后台补算 dHash 的一次性 Worker（用户 2026-11-06 拍板「不加约束、尽快算完」）。
 *
 * 与 r242 的区别：重算不再挡在聚类前的同步路径里。页面只读已有指纹、立刻出结果，
 * 这里把存量（真机实测 20592 张）分批算完写回缓存，算完发一条通知并让相似组缓存作废。
 *
 * 红线：全程只读 MediaStore 与图片字节，绝不删除/隔离/整理任何文件。
 * 失败不写「完成」，只解除 running，已写回的批次不会重算，下次排队接着算。
 */
class HashBackfillWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val progress = HashBackfillProgress(context)
        val cache = ImageHashCache.getInstance(context)
        return try {
            val keys = withContext(Dispatchers.IO) { queryAllImageKeys(context) }
            // 空库通常是权限被撤，不是「识别完成」：安静收尾，绝不发误导性通知。
            if (keys.isEmpty()) {
                progress.idle()
                return Result.success()
            }

            val cached = withContext(Dispatchers.IO) { cache.getHashesBatch(keys) }
            val pending = HashBackfillPolicy.pendingKeys(
                keys,
                cached.mapValues { it.value.status },
                cache.cacheVersion
            )
            if (pending.isEmpty()) {
                // 没有待算项也要留痕：上一轮「整库失败」的记录不能被这次清空，
                // 否则页面又会回到「看起来算完了、其实一条指纹都没有」。
                progress.idle()
                return Result.success()
            }
            progress.start(pending.size)

            var done = 0
            var written = 0
            val failures = mutableMapOf<String, Int>()
            pending.chunked(HashBackfillPolicy.BATCH_SIZE).forEach { batch ->
                val results = coroutineScope {
                    batch.map { key ->
                        async(Dispatchers.IO) {
                            key to PerceptualHash.computeDHash(context, Uri.parse(key))
                        }
                    }.awaitAll()
                }
                withContext(Dispatchers.IO) { cache.saveHashesBatch(results.toMap()) }
                written += countSuccess(results)
                HashBackfillPolicy.mergeFailureCounts(
                    failures,
                    results.mapNotNull { (it.second as? PerceptualHash.HashResult.Failed)?.reason }
                )
                done += batch.size
                progress.update(done, pending.size)
                android.util.Log.d(
                    "HashBackfillWorker",
                    "backfill $done / ${pending.size}, written=$written, failures=${failures.values.sum()}"
                )
            }

            progress.finish(written, done - written, HashBackfillPolicy.topFailureReason(failures))
            RecommendationEngine.getInstance(context).invalidateSimilarGroupCache()
            // 只有真的补算过、且这一轮把待算项清空了才通知，避免每次冷启动刷屏。
            HashBackfillNotifier.notifyDone(context, done)
            Result.success()
        } catch (e: CancellationException) {
            progress.idle()
            throw e
        } catch (e: Exception) {
            android.util.Log.w("HashBackfillWorker", "backfill failed: ${e.message}")
            progress.idle()
            Result.retry()
        }
    }

    private fun countSuccess(results: List<Pair<String, PerceptualHash.HashResult>>): Int =
        results.count { it.second is PerceptualHash.HashResult.Success }

    /** 与 LocalImageRepository 同一套 URI 构造，保证与 ImageFile.key 完全对齐。 */
    private fun queryAllImageKeys(context: Context): List<String> {
        val out = mutableListOf<String>()
        val projection = arrayOf(MediaStore.Images.Media._ID)
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                out += ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    cursor.getLong(idColumn)
                ).toString()
            }
        }
        return out
    }
}
