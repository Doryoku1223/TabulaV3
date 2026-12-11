package com.tabula.v3.ui.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.AlbumCleanupInfo

/**
 * r959：**图集会话域的状态持有者** —— 第二个「积木」，形态照 `FeatureScanController`。
 *
 * ## 这一层装什么
 *
 * 「用户现在在图库的哪一页、在看哪个图集」这一组会话状态，改造前散在 `TabulaApp` 里：
 *
 * | 原来 | 现在 |
 * |---|---|
 * | `var selectedAlbumId`（5 处写、2 处读） | `currentAlbumId` + `openAlbum(id)` |
 * | `var isAlbumMode`（4 处写、2 处读） | `isAlbumMode` + `setAlbumMode` / `enterAlbumMode` |
 * | `var albumCleanupInfos` + 局部函数 `refreshAlbumCleanupInfos()` | `cleanupInfos` + `refreshCleanupInfos(albums)` |
 * | `var isAlbumCleanupMode` / `var selectedCleanupAlbum` | `isCleanupMode` / `cleanupAlbum` |
 *
 * 这些字段原来都是 `var`，任何一处都能直接改，改法也没约定（`= true` / `= it` 混着写）。
 * 搬进类之后，写入只剩几个具名方法，语义一眼可见。
 *
 * ## 刻意没搬的
 *
 * - `albums`：它是 `AlbumManager.albums` 这个 StateFlow 的**镜像**，数据层的家已经在 AlbumManager；
 *   搬进来要多一条 Flow 订阅，且首帧会晚一拍（`collectAsState` 同步拿 `value`）。
 *   所以 `refreshCleanupInfos(albums)` 由调用方把当前列表传进来。
 * - `showHiddenAlbums` / `otherAlbumsForNavigation`：前者是显示开关（设置性质），后者是「其他图集」页的
 *   一次性导航载荷，都不是图集会话本身。
 *
 * ## 行为
 *
 * 逐字照搬原实现：`refreshCleanupInfos` 仍是「按 albums 顺序逐个问引擎」，不排序、不去重、不清缓存。
 */
@Stable
class AlbumSessionController(
    /** 单例，内部只持 applicationContext；本类也跟着活过 Activity。 */
    private val cleanupEngine: AlbumCleanupEngine
) {

    /** 当前打开的图集 id（收藏 / 往年今天也用它，值见 `FAVORITES_ALBUM_ID` / `MEMORIES_ALBUM_ID`）。 */
    var currentAlbumId by mutableStateOf<String?>(null)
        private set

    /** 牌堆页是否处于图库（图集）态 —— 那一侧是同一个 `DeckScreen`，只切 tab。 */
    var isAlbumMode by mutableStateOf(false)
        private set

    /** 图集卡上的「剩 N 组」数据，随 albums 变化整体重算。 */
    var cleanupInfos by mutableStateOf<List<AlbumCleanupInfo>>(emptyList())
        private set

    /** 图集清理模式（提升到会话级，导航离开再回来不丢）。 */
    var isCleanupMode by mutableStateOf(false)
        private set

    /** 清理模式里选中的那个图集。 */
    var cleanupAlbum by mutableStateOf<Album?>(null)
        private set

    fun openAlbum(albumId: String) {
        currentAlbumId = albumId
    }

    /** 牌堆 ⇄ 图库两个 tab 的切换（`ModeToggle` 那条路）。命名避开属性 setter 的 JVM 签名。 */
    fun updateAlbumMode(enabled: Boolean) {
        isAlbumMode = enabled
    }

    /** 「回到图库」「设置 → 照片库」这类单向入口：只进不出，别拿 `setAlbumMode(true)` 顶替。 */
    fun enterAlbumMode() {
        isAlbumMode = true
    }

    /**
     * 重算每个图集的清理信息。
     *
     * 以前这是 `TabulaApp` 里的局部函数，读外层 `albums` ⇒ 无法单测、无法复用。
     * 现在列表从参数进来，纯函数式的一次映射。
     */
    fun refreshCleanupInfos(albums: List<Album>) {
        cleanupInfos = albums.map { album -> cleanupEngine.getAlbumCleanupInfo(album) }
    }

    fun updateCleanupMode(enabled: Boolean) {
        isCleanupMode = enabled
    }

    fun selectCleanupAlbum(album: Album?) {
        cleanupAlbum = album
    }
}
