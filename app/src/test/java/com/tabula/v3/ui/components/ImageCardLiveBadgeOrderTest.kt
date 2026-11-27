package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r398 护栏：牌堆卡片的 LIVE 小圆点必须画在底部渐变遮罩**之上**。
 *
 * r397 真机目视发现：ImageCard 的 Box 里徽标先声明、底部元数据渐变 Column 后声明且
 * fillMaxWidth()，Compose 按声明顺序绘制 ⇒ Color.Black 0.72 的渐变把右下角圆点压成
 * 深灰环（深色下几乎看不见），而回收站 / 相册宫格没有渐变、圆点是清晰白描边同心圆。
 * 这是跨页观感不一致的真 bug，修法是「把徽标声明移到渐变 Column 之后」。
 *
 * 按锚点句而非行号匹配：行号每次改动都会漂，锚点不会。
 */
class ImageCardLiveBadgeOrderTest {

    private fun sourceRoot(): File =
        listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("找不到源码目录，测试需在 app 模块目录下运行")

    private fun source(path: String): String {
        val f = File(sourceRoot(), path)
        assertTrue("找不到源文件 $path", f.isFile)
        return f.readText()
    }

    @Test
    fun `live badge is declared after the bottom metadata gradient`() {
        val s = source("com/tabula/v3/ui/components/ImageCard.kt")
        val badge = s.indexOf("LivePhotoMiniBadge(")
        val gradient = s.indexOf("Brush.verticalGradient(")

        assertTrue("ImageCard.kt 里找不到 LivePhotoMiniBadge 调用", badge >= 0)
        assertTrue("ImageCard.kt 里找不到底部元数据渐变", gradient >= 0)
        assertTrue(
            "LIVE 圆点被底部渐变遮罩盖住了：LivePhotoMiniBadge 必须声明在 " +
                "Brush.verticalGradient 之后（Compose Box 按声明顺序绘制，后声明者在上层）。" +
                "r397 真机浅/深目视实证圆点会被压成深灰环。",
            badge > gradient
        )
    }

    @Test
    fun `all three live badge call sites stay at BottomEnd`() {
        val paths = listOf(
            "com/tabula/v3/ui/components/ImageCard.kt",
            // r903：LivePhotoMiniBadge 的锚点随实现搬到 PhotoGridItem.kt
            "com/tabula/v3/ui/screens/PhotoGridItem.kt",
        )
        paths.forEach { path ->
            val s = source(path)
            val badge = s.indexOf("LivePhotoMiniBadge(")
            assertTrue("$path 里找不到 LivePhotoMiniBadge 调用", badge >= 0)
            val window = s.substring(badge, minOf(s.length, badge + 260))
            assertTrue(
                "$path 的 LIVE 圆点不在右下角：r396 拍板三处统一 BottomEnd，" +
                    "左上角留给 24dp 选择勾选圈，不许挪回 TopStart。",
                window.contains("Alignment.BottomEnd")
            )
        }
    }
}
