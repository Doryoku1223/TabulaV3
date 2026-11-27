package com.tabula.v3.ui.util

import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import com.tabula.v3.R

/**
 * 图集页副标题的唯一写法。
 *
 * 混排之后数字里含视频，名词不能再只说「照片」；纯照片时保持改前的写法不变，
 * 免得每一页都自己拼一遍、每一页拼得不太一样。
 *
 * task: i18n-batch —— 文案迁 `strings_i18n_tail4.xml`。本对象是纯函数、拿不到 Context，
 * 所以只产出「资源键 + 数量 + 参数」，由调用点（Composable）解析；单测直接断言键与参数。
 * 计数走 plurals：中文没有单复数（只有 other），英文才有 one/other，
 * 否则英文环境会出现「1 photos」。
 */
internal object AlbumCountLabel {

    /** 一段待解析的计数文案。[quantity] 是 plurals 取单/复数的依据，[args] 是格式化参数。 */
    data class CountText(
        @PluralsRes val resId: Int,
        val quantity: Int,
        val args: List<Int>
    ) {
        /** 在 Composable 里解析成最终字符串。 */
        @Composable
        fun resolve(): String = when (args.size) {
            // 显式分档而不是 *args：这家的 args 最多 2 个（照片/视频各一），
            // 展开运算符会为每个调用点复制一次数组，detekt 的 SpreadOperator 正是拦这个。
            0 -> pluralStringResource(resId, quantity)
            1 -> pluralStringResource(resId, quantity, args[0])
            else -> pluralStringResource(resId, quantity, args[0], args[1])
        }
    }

    /** 照片段 + 视频段；两段都有时调用点用「 · 」拼起来。 */
    fun summary(photos: Int, videos: Int): List<CountText> = when {
        videos == 0 -> listOf(photosText(photos))
        photos == 0 -> listOf(videosText(videos))
        else -> listOf(photosText(photos), videosText(videos))
    }

    /**
     * 量词：整批都是照片才说「张」，混进视频就说「项」。
     *
     * r522（detekt UnusedParameter）：photos 从未参与判定（只看 videos），删参。
     * task: i18n-batch2 —— 数量并进资源串（`%1$d 张` / `%1$d photos`），调用点不再自己拼
     * `"${count} " + 量词`：中英之间「数字与量词要不要空格」不同，拼在外面必然有一侧是错的。
     */
    fun unit(count: Int, videos: Int): CountText =
        if (videos == 0) CountText(R.plurals.acnt_unit_photo, count, listOf(count))
        else CountText(R.plurals.acnt_unit_item, count, listOf(count))

    // r532：photos 参数在 unit 改单参后成为连锁死参（量词只看 videos），删。
    // task: i18n-batch —— 「张 / 项」两条独立成 key，避免英文出现「4 photo」（量词跟的是总条数）。
    fun filtered(shown: Int, total: Int, videos: Int): CountText =
        if (videos == 0) {
            CountText(R.plurals.acnt_filtered_photo, total, listOf(shown, total))
        } else {
            CountText(R.plurals.acnt_filtered_item, total, listOf(shown, total))
        }

    private fun photosText(photos: Int) = CountText(R.plurals.acnt_photos, photos, listOf(photos))

    private fun videosText(videos: Int) = CountText(R.plurals.acnt_videos, videos, listOf(videos))
}
