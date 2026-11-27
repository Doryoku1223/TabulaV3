package com.liangqing.photos.ui

// task: a11y-720dp —— 从 NasDeckScreen.kt 挪出来的独立文件。
// detekt 的 MatchingDeclarationName 要求「文件里唯一的类/对象」与文件名同名；
// NasDeckScreen.kt 里唯一的类是 NasDeckClassifyArgs 而文件名是 NasDeckScreen，
// 这条一直被 baseline 压着，本轮改了行号就翻出来报错。按规则真修（挪文件），不重建 baseline。
// 全限定名不变（同包），两个调用点无需改动。

/**
 * r776：NAS 牌堆的「下滑归类」整套接线（见 [NasDeckScreen] 的 `classifyArgs`）。
 *
 * 为什么不拆成 8 个独立参数：本页函数已经很长，再往里塞参数会顶到 dex 寄存器红线
 * （见 `.workbuddy/memory/MEMORY.md` 的 r649 口径：自研最高 167 / 红线 255）。
 * 收成一个 `@Immutable` 状态对象，与 `DeckAlbumArgs` / `DeckDisplayArgs` 同一手法。
 */
@androidx.compose.runtime.Immutable
data class NasDeckClassifyArgs(
    /** 归类时可选的图集（与手机牌堆同一份，隐藏图集已在外层滤掉）。 */
    val albums: List<com.tabula.v3.data.model.Album> = emptyList(),
    /** 标签条每行几个（与手机牌堆同一个设置）。 */
    val tagsPerRow: Int = 4,
    /** 归类入队（= 手机牌堆 `albumArgs.onAlbumSelect`，延迟提交，撤销只是取消排队）。 */
    val onClassify: ((com.tabula.v3.data.model.ImageFile, com.tabula.v3.data.model.Album) -> Unit)? = null,
    /** 归类成功后把这张从本批摘掉（与手机牌堆 `currentBatch.remove(image)` 同义）。 */
    val onRemoveClassified: ((com.tabula.v3.data.model.ImageFile) -> Unit)? = null,
    /** 撤销归类：把这张按原位置插回本批。 */
    val onRestoreClassified: ((com.tabula.v3.data.model.ImageFile, Int) -> Unit)? = null,
    /** 撤销 = 取消待提交的归档（`albumArgs.onUndoAlbumAction`）。 */
    val onUndoQueue: (() -> Unit)? = null,
    /** 回执超时 = 确认归档、真的复制（`albumArgs.onCommitArchive`）。 */
    val onCommitQueue: (() -> Unit)? = null,
    /** 「新建图集」：交给外层与手机牌堆同一个新建对话框。 */
    val onCreateAlbum: ((com.tabula.v3.data.model.ImageFile) -> Unit)? = null,
)

