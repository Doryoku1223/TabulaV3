package com.tabula.v3.ui.components

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * r483 护栏：iOS 27 液态玻璃的**定义性特征**——边缘折射（lensing）。
 *
 * 背景：r449~r482 的玻璃只有「模糊 + 染色 + 描边」，那是毛玻璃（frosted），
 * 不是 Liquid Glass。真机放大取证（胶囊内部像素）证明采样链路是通的，但
 * ① 26dp 模糊把内容拌成均匀色块 ② 65% 白顶光盖住玻璃脸 ③ 选中拇指是 90%
 * 不透明白片 ④ 边缘没有折射 ⇒ 整体读作「普通分段控件」。
 *
 * 这条测试防四件事：
 * ① 折射被删（退回纯模糊）；
 * ② shader 里把 alpha 写死成 1.0（会让胶囊外溢出一圈实心方块）；
 * ③ 折射忘了 API 33 门禁（低版本构造 RuntimeShader 直接抛）；
 * ④ 白雾回潮（顶光/亮边又被调回 0.5 以上）。
 */
class GlassRefractionTest {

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
    fun `refraction shader samples content and keeps its alpha`() {
        val s = source("com/tabula/v3/ui/components/liquidglass/GlassRefraction.kt")
        assertTrue(
            "折射 shader 必须声明 uniform shader content（否则 createRuntimeShaderEffect 拿不到输入）",
            s.contains("uniform shader content")
        )
        assertTrue(
            "折射必须返回 content.eval(uv) —— 原样带出 alpha。写死 half4(r,g,b,1.0) 会让" +
                "裁切后的透明区域变成实心方块（r483 明确踩过这个坑的预防）",
            s.contains("return content.eval(uv)")
        )
        assertTrue(
            "折射要 AGSL，必须 API 33+ 门禁（TIRAMISU）；低版本要返回 null 退回纯模糊",
            s.contains("Build.VERSION_CODES.TIRAMISU")
        )
        assertTrue(
            "RuntimeShader 构造失败必须被吞掉（r430 教训：AGSL 编译期不报错、运行时才抛）",
            s.contains("runCatching")
        )
    }

    @Test
    fun `backdrop glass applies refraction outside blur`() {
        val s = source("com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt")
        assertTrue(
            "BackdropGlassSurface 必须接入折射（refractionRenderEffect）",
            s.contains("refractionRenderEffect(")
        )
        assertTrue(
            "折射必须只在 canShader 时启用，否则 API 31/32 会崩",
            Regex("useRefraction[\\s\\S]{0,160}canShader").containsMatchIn(s)
        )
        assertTrue(
            "嵌套顺序：内层折射、外层模糊（源码里先声明 refractionEffect 再声明 blurEffect）。" +
                "反过来把 shader 放外层时，createRuntimeShaderEffect 的 content 绑的是节点原始输入，" +
                "会绕过内层模糊 ⇒ 玻璃退化成没模糊的透明片（r483 真机踩到过）",
            s.indexOf("val refractionEffect") in 0 until s.indexOf("val blurEffect")
        )
        // r487：三层嵌套（外层 blur / 内层 shader / 最内层 drawLayer）在真机上其实**没糊**——
        // 子节点里的 GraphicsLayer 会被单独合成，外层 renderEffect 采不到它，胶囊内文字依旧清晰。
        // 现在改成同一个 graphicsLayer 节点上用 createChainEffect(outer=blur, inner=refraction)：
        // 语义仍是「先边缘折射、再高斯模糊」，但 renderEffect 直接作用于 drawLayer 的输出。
        assertTrue(
            "r487：模糊与折射必须串成 createChainEffect(blur, refraction) 并挂在同一绘制节点",
            s.contains("RenderEffect.createChainEffect(blurEffect, refractionEffect)") &&
                s.contains(".graphicsLayer { renderEffect = composeEffect }")
        )
    }

    @Test
    fun `glass face stays transparent after r483 correction`() {
        val mapping = source("com/tabula/v3/ui/components/GlassIntensityMapping.kt")
        assertTrue(
            "r483：浅色上缘柔光必须 ≤ 0.16 —— 原来默认档 50 是 white 0.65，" +
                "等于往脸上刷 65% 白漆，玻璃通透被自己的高光糊掉",
            mapping.contains("glassMix(0.05f, 0.16f, intensity)")
        )
        assertTrue(
            "r483：浅色 specular 亮边必须 ≤ 0.55（原来 0.85）。iOS 的 specular 是细窄边缘线，不是整面白",
            mapping.contains("glassMix(0.30f, 0.55f, intensity)")
        )
        val toggle = source("com/tabula/v3/ui/components/ModeToggle.kt")
        assertTrue(
            "r483：选中拇指必须是半透明玻璃（白 0.62 档），不能再回到 #F2F2F7 @ 0.9 的不透明白片 —— " +
                "那枚白片会把整条胶囊读成普通分段控件",
            toggle.contains("Color.White.copy(alpha = 0.62f)")
        )
    }
}
