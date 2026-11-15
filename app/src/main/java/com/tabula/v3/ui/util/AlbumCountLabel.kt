package com.tabula.v3.ui.util

/**
 * 图集页副标题的唯一写法。
 *
 * 混排之后数字里含视频，名词不能再只说「照片」；纯照片时保持改前的写法不变，
 * 免得每一页都自己拼一遍、每一页拼得不太一样。
 */
internal object AlbumCountLabel {

    fun summary(photos: Int, videos: Int): String = when {
        videos == 0 -> "$photos 张照片"
        photos == 0 -> "$videos 个视频"
        else -> "$photos 张照片 · $videos 个视频"
    }

    /** 量词：整批都是照片才说「张」，混进视频就说「项」。 */
    // r522（detekt UnusedParameter）：photos 从未参与判定（只看 videos），删参；
    // 调用点同步（filtered + AlbumViewScreen）。
    fun unit(videos: Int): String = if (videos == 0) "张" else "项"

    // r532：photos 参数在 unit 改单参后成为连锁死参（量词只看 videos），删。
    fun filtered(shown: Int, total: Int, videos: Int): String =
        "筛出 $shown / 共 $total ${unit(videos)}"
}
