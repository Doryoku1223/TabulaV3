package com.tabula.v3.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

/**
 * 图片文件领域模型
 *
 * @param id MediaStore 唯一标识符
 * @param uri 内容提供者 URI
 * @param displayName 显示名称
 * @param dateModified 修改时间戳（毫秒）
 * @param size 文件大小（字节）
 * @param width 图片宽度（像素）- MediaStore 原始值，未考虑旋转
 * @param height 图片高度（像素）- MediaStore 原始值，未考虑旋转
 * @param bucketDisplayName 所属相册名称
 * @param orientation EXIF 旋转角度（0, 90, 180, 270）
 * @param deletedAt 移入回收站的时间戳（毫秒），0 表示未删除
 */
@Immutable // r599n：全 val data class 本质不可变（编译器因 Uri 是 Android 类推断 unstable）。
// 承诺兑现 ⇒ 传 List<ImageFile> 的页面在池重读（同内容新实例）时瓦片级可跳过重组。
data class ImageFile(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val dateModified: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val bucketDisplayName: String?,
    val orientation: Int = 0,
    val deletedAt: Long = 0L,
    /**
     * 真实拍摄时间（毫秒）。MediaStore `DATE_TAKEN` 由系统解析 EXIF 得出，所以取它不需要逐文件读 EXIF。
     * 截图与部分下载/转存的文件该列为 NULL，此时卡片退回用 [dateModified]。
     */
    val dateTaken: Long? = null,
    /**
     * 这条是否来自 `MediaStore.Video`。
     *
     * 之所以要单独带这个标记：照片与视频在 MediaStore 里是两张表，`_ID` 各自自增、**必然重号**，
     * 而全应用的冷却期、已删过滤、图集标签都以裸 `id` 为键。两种媒体混在同一个池子里时，
     * "刚删掉视频 id=42" 会连带把照片 id=42 也过滤掉。所以整理对象按照片/视频二选一，
     * 同一轮池子里只可能是一种，[isVideo] 只用来决定卡片怎么渲染。
     */
    val isVideo: Boolean = false,
    /**
     * MediaStore `MIME_TYPE`。类型筛选（GIF / RAW）只能靠它，
     * 缺了就会把"查不到"演成"库里没有"，那比不给这个筛选更糟。
     */
    val mimeType: String? = null,
    /**
     * MediaStore `RELATIVE_PATH`，形如 `DCIM/Camera/`。截图/全景这类只能按它与前缀猜，
     * 图集清理也按它认人 —— 只比 [bucketDisplayName] 的话，`TeslaCam/SavedClips` 与
     * `TeslaCamBig/SavedClips` 会被算成同一个相册（模拟器实测"两个各 1 张"合起来分析出 62 张）。
     */
    val relativePath: String = "",
    /**
     * r234：视频时长（毫秒），来自 MediaStore `VIDEO_DURATION`（本身就是毫秒，不用换算）。
     *
     * `null` = 不知道或不适用（照片、NAS 侧条目、手机独有条目都是 null），
     * 与"0 毫秒"严格区分 —— 按时长筛选时 null 的条目在任何档位都不出现，不靠猜
     * （与 size 未知时不参与大小档筛选是同一条规矩）。
     */
    val durationMillis: Long? = null
) {
    /**
     * 跨照片/视频都唯一的身份键。
     *
     * 用 URI 而不是 `(isVideo, id)`：URI 本身就把两张表区分开了，凡是以它为键的地方
     * 天然不会串号；而到处传 `(类型, id)` 需要改的地方更多、也更容易漏一处。
     */
    val key: String
        get() = uri.toString()

    /**
     * 是否需要交换宽高（90度或270度旋转）
     */
    private val needSwapDimensions: Boolean
        get() = orientation == 90 || orientation == 270
    
    /**
     * 考虑旋转后的实际宽度
     */
    val actualWidth: Int
        get() = if (needSwapDimensions) height else width
    
    /**
     * 考虑旋转后的实际高度
     */
    val actualHeight: Int
        get() = if (needSwapDimensions) width else height

    /**
     * 判断是否为纵向图片（考虑旋转）
     */
    val isPortrait: Boolean
        get() = actualHeight > actualWidth

    /**
     * 宽高比（考虑旋转）
     * 当 width 或 height 无效时返回默认值 0.75 (3:4)
     */
    val aspectRatio: Float
        get() = if (actualWidth > 0 && actualHeight > 0) actualWidth.toFloat() / actualHeight else 0.75f
    
    /**
     * 检查尺寸信息是否有效
     */
    val hasDimensionInfo: Boolean
        get() = width > 0 && height > 0

    companion object {
        /**
         * 从 MediaStore cursor 创建 ImageFile
         */
        fun fromCursor(
            id: Long,
            displayName: String,
            dateModified: Long,
            size: Long,
            width: Int,
            height: Int,
            bucketDisplayName: String?,
            orientation: Int = 0
        ): ImageFile {
            return ImageFile(
                id = id,
                uri = Uri.parse("content://media/external/images/media/$id"),
                displayName = displayName,
                dateModified = dateModified,
                size = size,
                width = width,
                height = height,
                bucketDisplayName = bucketDisplayName,
                orientation = orientation
            )
        }
    }
}
