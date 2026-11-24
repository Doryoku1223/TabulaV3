package com.tabula.v3.ui.components

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * r797（性能审计 §五 持续收口）：**叶子/页面级签名**吃 `ImmutableList`，调用点 `.toImmutableList()`。
 *
 * 为什么只在这一层做（r794 实测的代价）：这些集合参数是「穿透式」的 —— 往上追一层就会牵动
 * `ImageCard` / `RecycleBinScreen` / 各类 LocalState，改一个签名要连带 3~6 个文件。
 * 只改最内层签名 + 调用点转换，上层类型一个不用动，收益（Compose 判稳定后父层重组可跳过）照样拿到。
 *
 * 本护栏只钉**已经做过的**签名，防止合并/重构时被悄悄改回 `List`。
 */
class ImmutableCollectionParamsTest {

    private fun source(path: String): String = File("src/main/java/$path").readText()

    @Test
    fun `leaf signatures take immutable collections`() {
        val badges = source("com/tabula/v3/ui/components/MediaBadges.kt")
        assertTrue(
            "MediaBadgeInfo.textBadges 要用 ImmutableList",
            badges.contains("kotlinx.collections.immutable.ImmutableList<String>")
        )

        val nas = source("com/liangqing/photos/ui/NasSyncScreen.kt")
        assertTrue(
            "FolderPickerDialog.folders 要用 ImmutableList",
            nas.contains("ImmutableList<PhoneFolder>")
        )
        assertTrue(
            "PrunedDirectoriesNote.paths 要用 ImmutableList",
            nas.contains("ImmutableList<String>")
        )
        assertTrue(
            "「备份范围」弹层的 selected 故意保持 Set（内部当 draft 可变集合用），别顺手改成 ImmutableSet",
            nas.contains("selected: Set<String>,")
        )

        val other = source("com/tabula/v3/ui/screens/OtherAlbumsScreen.kt")
        assertTrue("OtherAlbumsScreen.albums 要用 ImmutableList", other.contains("ImmutableList<Album>"))
        assertTrue("OtherAlbumsScreen.allImages 要用 ImmutableList", other.contains("ImmutableList<ImageFile>"))
    }

    @Test
    fun `call sites convert instead of threading the type upward`() {
        // 关键手法：调用点转换，**不要**把 ImageCard/RecycleBin 的参数一起改成 ImmutableList ——
        // 那会把改动扩散到它们的全部调用方（十几个宫格）。这里钉住调用点确实做了转换。
        val imageCard = source("com/tabula/v3/ui/components/ImageCard.kt")
        assertTrue("ImageCard 调 MediaBadgeRow 时要转换", imageCard.contains("badges.toImmutableList()"))

        val recycle = source("com/tabula/v3/ui/screens/RecycleBinScreen.kt")
        assertTrue("回收站调 MediaBadgeRow 时要转换", recycle.contains("badges.toImmutableList()"))

        val main = source("com/tabula/v3/MainActivity.kt")
        assertTrue("OtherAlbumsScreen 的 albums 要在调用点转换",
            main.contains("otherAlbumsForNavigation.toImmutableList()"))
        assertTrue("mediaForAlbums 要 remember 后转一次（别每帧复制）",
            main.contains("remember(visibleImages) { visibleImages.toImmutableList() }"))
    }
}
