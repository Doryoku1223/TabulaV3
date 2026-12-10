package com.tabula.v3.ui.state

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tabula.v3.R
import com.tabula.v3.data.media.FeatureScanUiState
import com.tabula.v3.data.media.MediaFeatureRepository
import com.tabula.v3.data.model.ImageFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * r955：**索引 / 深扫功能域的状态持有者** —— 本仓第一个「积木」样板。
 *
 * ## 为什么要有这一层
 *
 * 改造前 `MainActivity` 里躺着 65 个 `remember` 状态和 12 个局部业务函数（约 500–700 行），
 * 它们是「加一个功能只能往 MainActivity 塞」的根源。而这个 App 的**页面层其实已经合格**
 * ——`VibrationSoundScreen` 之类的页面早就是「收参数、发回调、内部零状态」的纯 UI。
 *
 * 缺的正是中间这层：状态 + 业务逻辑的家。
 *
 * ```
 * 页面（纯 UI，已达标）
 *    ↑ 读 state / 发回调
 * 【本类】状态持有者   ← r955 补上的是这一层
 *    ↓
 * Repository / 系统服务
 * ```
 *
 * ## 这个样板覆盖什么
 *
 * 从 `MainActivity` 原样搬入（**逻辑逐字未改**）：
 * - `featureScan` / `featureVersion` 两个状态
 * - `scanMediaFeatures(auto)` 的全过程（含进度回调、日志、空池提示）
 * - 冷启动读缓存 meta 的那段
 *
 * 留在 `MainActivity` 的是「池子何时就绪」（`featurePoolVersion` / `featureMetaReady`）——
 * 那是**跨域的触发条件**（照片与视频两段都落地才扫描），不属于索引域自己。
 *
 * ## 为什么业务逻辑要放在这里而不是继续当局部函数
 *
 * 局部函数无法单测（依赖 Composable 作用域）、无法复用（只有 MainActivity 能调）、
 * 也不能被别的入口（设置页手动触发）直接复用。搬出来后这三条都解了，
 * 且 `scan` 的并发保护（`isScanning` 提前返回）从"靠调用点自觉"变成"由类保证"。
 */
@Stable
class FeatureScanController(
    /** 只用 applicationContext：类会活过 Activity，持有 Activity context 会泄漏。 */
    private val appContext: Context,
    private val features: MediaFeatureRepository,
    private val scope: CoroutineScope
) {

    /** 界面所需的全部索引状态（一次 `copy` 换整块，避免多字段重组）。 */
    var ui by mutableStateOf(FeatureScanUiState())
        private set

    /**
     * 缓存版本号：扫描完成后 +1，让「整理范围」的筛选结果重算。
     *
     * 为什么不用 `ui.scanVersion`：那个字段是给界面显示用的（也会 +1），
     * 而这里是给 `produceState` 的 key 用的，两者的消费方不同，合在一起会让界面文案跟着抖。
     */
    var version by mutableIntStateOf(0)
        private set

    /**
     * 冷启动读一次缓存 meta，把「上轮扫过多少」填进界面。
     *
     * 原实现写在 `LaunchedEffect(Unit)` 里，与 `featureMetaReady` 的置位耦合；
     * 现在只负责读数据，置位留给调用方（那是池子就绪的判断，不归本类）。
     */
    suspend fun loadCachedMeta() {
        val meta = withContext(Dispatchers.IO) {
            features.warmUp()
            features.meta()
        } ?: return
        ui = ui.copy(
            scannedItems = meta.scannedItems,
            hits = meta.hits,
            scanVersion = ui.scanVersion + 1
        )
    }

    /**
     * 手动按钮与冷启动自动扫描共用的主体；[auto] 只影响日志与提示文案。
     *
     * 池子为空时**不静默返回**：给一句话，否则用户分不清「没扫」还是「扫不了」。
     */
    fun scan(pool: List<ImageFile>, auto: Boolean = false) {
        if (ui.isScanning) return
        if (pool.isEmpty()) {
            ui = ui.copy(note = appContext.getString(R.string.shell_feature_scan_not_ready))
            return
        }
        android.util.Log.i(
            "FeatureAutoScan",
            "start auto=$auto items=${pool.size} cached=${ui.scannedItems}"
        )
        ui = ui.copy(
            isScanning = true,
            done = 0,
            total = pool.size,
            note = if (auto) appContext.getString(R.string.shell_feature_scan_auto_note) else null
        )
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                features.scan(pool) { progress ->
                    ui = ui.copy(done = progress.done, total = progress.total)
                }
            }
            ui = ui.copy(
                isScanning = false,
                done = outcome.scanned,
                total = outcome.total,
                scannedItems = outcome.scanned,
                hits = outcome.hits,
                scanVersion = ui.scanVersion + 1,
                note = null
            )
            // 缓存变了，池子的筛选结果要重算
            version++
            android.util.Log.i(
                "FeatureAutoScan",
                "done auto=$auto items=${outcome.scanned} hits=${outcome.hits}"
            )
        }
    }
}
