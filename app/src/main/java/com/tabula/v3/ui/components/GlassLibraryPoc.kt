package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LocalIsDarkTheme

/**
 * r427 POC：Kyant0/Backdrop 库（io.github.kyant0:backdrop:1.0.4）效果对比卡。
 *
 * 目的：手写 Canvas 版 FallbackGlassBox 无法真采样背后内容（ColorOS 无真模糊限制），
 * 该库用 layerBackdrop + drawBackdrop（AGSL）实现**真背景折射/模糊**——玻璃面板
 * 能把背后内容按透镜规律扭曲，与 iOS 26 液态玻璃同原理。
 *
 * 结构：彩色渐变条（背景内容）→ 三块玻璃面板（真折射采样）→ 与手写版对比。
 * 挂载点：LabScreen 顶部（实验室页，玻璃开时可见）。
 * 定位：临时实验组件，玻璃库全面替换拍板后本文件可删。
 */
@Composable
fun GlassLibraryPocDemo(modifier: Modifier = Modifier) {
    val isDarkTheme = LocalIsDarkTheme.current
    val backdrop = rememberLayerBackdrop()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = "玻璃库对比实验（Kyant0/Backdrop）",
            color = LqColor.primaryText(isDarkTheme),
            style = androidx.compose.material3.MaterialTheme.typography.titleSmall
        )
        Spacer(Modifier.height(8.dp))

        // 背景+玻璃都在同一个 layerBackdrop 作用域内
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFF6B73C),
                            Color(0xFF68A6E8),
                            Color(0xFF9C6BD6)
                        )
                    )
                )
                .layerBackdrop(backdrop)
        ) {
            // 背景内容：条纹（折射扭曲在条纹上最肉眼可见）
            Column(modifier = Modifier.align(Alignment.CenterStart)) {
                repeat(5) { i ->
                    Box(
                        Modifier
                            .padding(start = 24.dp, top = 6.dp)
                            .width(if (i % 2 == 0) 180.dp else 120.dp)
                            .height(18.dp)
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }

            // 玻璃面板（真折射+模糊采样上面条纹）
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(200.dp)
                    .height(120.dp)
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RoundedCornerShape(20.dp) },
                        effects = {
                            this.blur(8f)
                            lens(12f, 28f)
                        },
                        highlight = { Highlight() },
                        shadow = { Shadow(radius = 12.dp) }
                    )
            ) {
                Text(
                    text = "库版折射玻璃",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // 对照组：手写 Canvas 版（FallbackGlassBox 同参数形态）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFF6B73C),
                            Color(0xFF68A6E8),
                            Color(0xFF9C6BD6)
                        )
                    )
                )
        ) {
            Column(modifier = Modifier.align(Alignment.CenterStart)) {
                repeat(5) { i ->
                    Box(
                        Modifier
                            .padding(start = 24.dp, top = 6.dp)
                            .width(if (i % 2 == 0) 180.dp else 120.dp)
                            .height(18.dp)
                            .background(Color.White.copy(alpha = 0.85f))
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(200.dp)
                    .height(120.dp)
                    .physicalGlassPanel(shape = RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = "手写 Canvas 版",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

/** 手写版对照：FallbackGlassBox 的最小等价形态（只铺 tint+边框，无折射）。 */
private fun Modifier.physicalGlassPanel(shape: RoundedCornerShape): Modifier =
    this
        .background(Color.White.copy(alpha = 0.18f), shape)
        .border(1.dp, Color.White.copy(alpha = 0.5f), shape)
