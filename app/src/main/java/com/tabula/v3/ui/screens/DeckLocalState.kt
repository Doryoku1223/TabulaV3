package com.tabula.v3.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.repository.AlbumCleanupBatch
import com.tabula.v3.ui.components.ViewerState
import kotlinx.coroutines.Job

/**
 * r605：DeckScreen 的本地 UI 状态。
 *
 * 为什么打包：每写一个 `var x by remember { mutableStateOf(...) }`，函数里就多一个
 * `MutableState` 局部值 + 一个 setter，约合两个 dex 寄存器。DeckScreen 原来有 48 个，
 * 把寄存器顶到 226（ART 上限 255，超了直接 VerifyError）。收进一个 `@Stable` 容器后，
 * 函数作用域里只剩 `local` 一个引用。
 *
 * 依赖外部初值的几个（favoriteIds / cleanupScope / albumCleanupDisplayMode /
 * lastRecommendModeRefreshKey / hasEverEnteredAlbumMode / lastScope）仍留在函数里，
 * 它们的初始值来自 preferences 与参数，塞进无参构造反而绕。
 */
@Stable
internal class DeckLocalState {
    var currentBatch by mutableStateOf<List<ImageFile>>(emptyList())
    var currentIndex by mutableIntStateOf(0)
    var markedCount by mutableIntStateOf(0)
    /** r839（P2-04）：本轮移出内容的总字节数，给完成页显示「移入回收站 XX MB」。 */
    var markedBytes by mutableLongStateOf(0L)
    /**
     * r943：本会话确实删过、且仍算在 `markedCount` / `markedBytes` 里的照片 key。
     * 回收站「还原」时只减这个集合里的那些（上一次会话删的不在此列，减了就是假账）；
     * 开新批时随两个计数一起清空。
     */
    var recycledKeys by mutableStateOf(setOf<String>())
    var deckState by mutableStateOf(DeckState.BROWSING)
    var viewerState by mutableStateOf<ViewerState?>(null)
    var showCreateAlbumDialog by mutableStateOf(false)
    var showUndoSnackbar by mutableStateOf(false)
    var undoMessage by mutableStateOf("")
    var undoSequence by mutableIntStateOf(0)
    var lastClassifiedImage by mutableStateOf<ImageFile?>(null)
    var lastClassifiedIndex by mutableIntStateOf(-1)
    var lastClassifyWasSwipe by mutableStateOf(false)
    var lastDeletedImage by mutableStateOf<ImageFile?>(null)
    var lastDeletedIndex by mutableIntStateOf(-1)
    var isDeletePending by mutableStateOf(false)
    var isClassifyMode by mutableStateOf(false)
    var pendingClassifyImage by mutableStateOf<ImageFile?>(null)
    var showAlbumSelectionSheet by mutableStateOf(false)
    var needsInitialBatch by mutableStateOf(true)
    var isLoadingNextBatch by mutableStateOf(false)
    var showAlbumCleanupSheet by mutableStateOf(false)
    var selectedCleanupAlbumIds by mutableStateOf(setOf<String>())
    var analyzingAlbumId by mutableStateOf<String?>(null)
    var analysisProgress by mutableFloatStateOf(0f)
    var currentCleanupBatch by mutableStateOf<AlbumCleanupBatch?>(null)
    var albumCleanupTotalGroups by mutableIntStateOf(0)
    var albumCleanupRemainingGroups by mutableIntStateOf(0)
    var albumCleanupTotalImages by mutableIntStateOf(0)
    var albumCleanupRemainingImages by mutableIntStateOf(0)
    var isNasCleanupMode by mutableStateOf(false)
    var selectedNasKinds by mutableStateOf(setOf<com.liangqing.photos.deck.DeckListKind>())
    /** r659：统一牌堆会话 —— 手机那张（`DeckItem.Local`）在前，NAS 清单（`DeckItem.Nas`）在后。 */
    var nasDeckItems by mutableStateOf<List<com.liangqing.photos.deck.DeckItem>>(emptyList())
    var nasDeckIndex by mutableIntStateOf(0)
    /** r663：统一牌堆按手机同款「每批 N 张」切批 —— 本批之后剩下的条排在这里。 */
    var nasDeckQueue by mutableStateOf<List<com.liangqing.photos.deck.DeckItem>>(emptyList())
    /** r663：本批已处置的条数（完成页计数）；批次切换时清零。 */
    var nasBatchReviewed by mutableIntStateOf(0)
    /** r663：本批起始张数（完成页「本次看了 N 张」用；含下滑保留的条）。 */
    var nasBatchTotal by mutableIntStateOf(0)
    /** r676：NAS 牌堆完成态 —— 外层据此收起顶栏（页内）与底部「卡片/图库」胶囊（页外）。 */
    var nasBatchDone by mutableStateOf(false)
    /** r658：NAS 查看器是否打开。开着时底部的「卡片/图库」切换器要汿下去 —— 否则它绘在
     *  NAS 查看器之上，把查看器自己的详情胶囊盖住（用户报障）。 */
    var nasViewerOpen by mutableStateOf(false)
    var currentAnalysisJob by mutableStateOf<Job?>(null)
    var preloadedNextBatch by mutableStateOf<AlbumCleanupBatch?>(null)
    var isPreloadingNextBatch by mutableStateOf(false)
    var lastSavedIndex by mutableIntStateOf(-1)
}
