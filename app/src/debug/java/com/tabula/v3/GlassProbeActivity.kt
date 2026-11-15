package com.tabula.v3

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.tabula.v3.ui.components.liquidglass.IosLiquidGlass
import com.tabula.v3.ui.components.liquidglass.LiquidGlassCapability
import com.tabula.v3.ui.components.liquidglass.LiquidGlassSpec

/**
 * r448 液态玻璃探针（debug-only，不进 release 包）。
 *
 * 目的：验证 HyperOS 3.0 / Android 16 上 `RenderEffect` 模糊与 AGSL 色散是否可用。
 * `docs/LIQUID-GLASS-UPSTREAM.md` §3 写着「ColorOS/HyperOS 上 AGSL / RenderEffect 会出黑块」，
 * 但 r444 交付的 `IosLiquidGlass` 一直 0 调用、从未真机跑过，这条结论**未被验证**。
 *
 * 判据：
 * - 彩色条纹被糊成柔和渐变 ⇒ 真实模糊生效
 * - 条纹边缘出现极细红蓝分离 ⇒ 色散生效
 * - 整块变纯黑 / 纯白 / 花屏 ⇒ 命中「黑块」，真玻璃路线不可用
 * - 直接闪退 ⇒ RenderThread 崩（看 logcat 的 Fatal signal 11）
 */
class GlassProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var page by remember { mutableIntStateOf(1) }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1C1C1E))
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        TabPill("① 玻璃卡", page == 0) { page = 0 }
                        TabPill("② Backdrop 采样", page == 1) { page = 1 }
                    }
                    if (page == 0) ProbeScreen() else BackdropProbeScreen()
                }
            }
        }
    }
}

@Composable
private fun TabPill(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (active) Color(0xFF111111) else Color(0xFFAEAEB2),
        fontSize = 13.sp,
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(100))
            .background(if (active) Color.White else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

/** 5 色竖条：模糊后应糊成渐变，色散在边界处会露出红蓝分离。 */
@Composable
private fun Stripes() {
    Row(modifier = Modifier.fillMaxSize()) {
        listOf(
            Color(0xFFE8453C),
            Color(0xFFF5A623),
            Color(0xFF34C759),
            Color(0xFF007AFF),
            Color(0xFF9B51E0)
        ).forEach { c ->
            Box(modifier = Modifier.weight(1f).fillMaxHeight().background(c))
        }
    }
}

@Composable
private fun ProbeSection(
    title: String,
    note: String,
    spec: LiquidGlassSpec,
    height: Dp = 130.dp
) {
    Column(modifier = Modifier.padding(bottom = 18.dp)) {
        Text(
            text = title,
            color = Color(0xFF111111),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Text(text = note, color = Color(0xFF777777), fontSize = 12.sp)
        Box(modifier = Modifier.height(8.dp))
        IosLiquidGlass(
            background = { Stripes() },
            modifier = Modifier.fillMaxWidth().height(height),
            spec = spec
        ) {
            Text(
                text = title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/**
 * ② Backdrop 采样验证（r448）。
 *
 * 关键技术问题：浮层控件（底部胶囊 / 顶栏）背后是**滚动内容**，
 * `IosLiquidGlass` 的 `background` 插槽拿不到那份内容，所以做不出真玻璃。
 *
 * 本页验证 Compose 1.7 的 `rememberGraphicsLayer` + `drawLayer` 方案：
 * 1. 背景内容（滚动彩色块）录进一个 `GraphicsLayer`；
 * 2. 玻璃胶囊是它的**兄弟节点**（不在录制子树里 ⇒ 不会自引用，r427 就是死在自引用）；
 * 3. 胶囊把自己的 `renderEffect` 设为高斯模糊，内部用 `drawLayer` 按位置采样那一块背景。
 *
 * 判据：胶囊里应看到**被模糊的彩色块**（而不是纯白），且不崩、不黑。
 */
@Composable
private fun BackdropProbeScreen() {
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val blurPx = with(density) { 20.dp.toPx() }
    var boxOrigin by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) {

        // ── 背景内容：录进 layer，同时正常绘制 ──────────────
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    boxOrigin = it.positionInRoot()
                    boxSize = it.size
                }
                .drawWithContent {
                    layer.record(
                        density = this,
                        layoutDirection = layoutDirection,
                        size = IntSize(size.width.roundToInt(), size.height.roundToInt())
                    ) {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(layer)
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = "← 往上滚，看底部胶囊里的颜色是否跟着变、并被模糊",
                    fontSize = 12.sp,
                    color = Color(0xFF666666),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                repeat(16) { row ->
                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        repeat(3) { col ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp)
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ProbePalette[(row * 3 + col) % ProbePalette.size])
                            )
                        }
                    }
                }
            }
        }

        // ── 浮动对照：上=现状实心白，下=真 backdrop 采样 ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
        ) {
            // 现状对照：实心白、不采样
            Box(
                modifier = Modifier
                    .size(300.dp, 58.dp)
                    .clip(RoundedCornerShape(29.dp))
                    .background(Color.White.copy(alpha = 0.96f)),
                contentAlignment = Alignment.Center
            ) {
                Text("现状：实心白（看不到背景）", fontSize = 13.sp, color = Color(0xFF666666))
            }

            Box(modifier = Modifier.height(12.dp))

            // 真 backdrop 采样
            BackdropChip(
                layer = layer,
                boxOrigin = boxOrigin,
                boxSize = boxSize,
                blurPx = blurPx,
                tintAlpha = 0.10f,
                label = "真玻璃：采样+模糊 20dp"
            )
        }
    }
}

private val ProbePalette = listOf(
    Color(0xFFE8453C), Color(0xFFF5A623), Color(0xFF34C759),
    Color(0xFF007AFF), Color(0xFF9B51E0), Color(0xFF00C7BE),
    Color(0xFFFF2D55), Color(0xFFFFCC00), Color(0xFF5856D6)
)

@Composable
private fun BackdropChip(
    layer: androidx.compose.ui.graphics.layer.GraphicsLayer,
    boxOrigin: Offset,
    boxSize: IntSize,
    blurPx: Float,
    tintAlpha: Float,
    label: String
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current

    // r529：内容未使用 constraints，BoxWithConstraints 纯属多余（lint UnusedBoxWithConstraintsScope）。
    Box(
        modifier = Modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .size(300.dp, 58.dp)
            .clip(RoundedCornerShape(29.dp))
            .graphicsLayer {
                renderEffect = runCatching {
                    RenderEffect.createBlurEffect(
                        blurPx, blurPx, Shader.TileMode.CLAMP
                    ).asComposeRenderEffect()
                }.getOrNull()
            }
    ) {
        // 把整屏 layer 按「胶囊相对背景左上角的负偏移」画进来，
        // 外层 clip 只露出胶囊那一块 ⇒ 等价于采样该位置的背景。
        val dx = with(density) { (origin.x - boxOrigin.x).toDp() }
        val dy = with(density) { (origin.y - boxOrigin.y).toDp() }
        val bw = with(density) { boxSize.width.toDp() }
        val bh = with(density) { boxSize.height.toDp() }

        Box(
            modifier = Modifier
                .size(width = bw, height = bh)
                .offset(x = -dx, y = -dy)
                .drawWithContent { drawLayer(layer) }
        )
    }

    // 染色 + 上缘高光（玻璃的"面"），叠在裁剪结果之上
    Box(
        modifier = Modifier
            .size(300.dp, 58.dp)
            .clip(RoundedCornerShape(29.dp))
            .background(Color.White.copy(alpha = tintAlpha))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.32f), Color.Transparent)
                )
            )
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.55f),
                shape = RoundedCornerShape(29.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1C1C1E)
        )
    }
}

@Composable
private fun ProbeScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF2F2F7))
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text(
            text = "液态玻璃探针 r448",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF111111)
        )
        Text(
            text = "SDK ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                "canBlur=${LiquidGlassCapability.canBlur} · canShader=${LiquidGlassCapability.canShader}" +
                " · ${Build.VERSION.RELEASE}",
            fontSize = 12.sp,
            color = Color(0xFF666666)
        )
        Box(modifier = Modifier.height(16.dp))

        // 参照：不加玻璃的原始条纹，用来对比模糊是否真的发生
        Column(modifier = Modifier.padding(bottom = 18.dp)) {
            Text(
                text = "参照：原始条纹（无玻璃）",
                color = Color(0xFF111111),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Text(text = "下面三张玻璃卡应与这张对比", color = Color(0xFF777777), fontSize = 12.sp)
            Box(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().height(130.dp)) { Stripes() }
        }

        ProbeSection(
            title = "① 完整：模糊 14dp + 色散 1.4px",
            note = "应看到条纹被糊成渐变，交界处极细红蓝分离",
            spec = LiquidGlassSpec(
                cornerRadius = 20.dp,
                blurRadius = 14.dp,
                tintAlpha = 0.06f,
                dispersionPx = 1.4f,
                highlightAlpha = 0.18f
            )
        )

        ProbeSection(
            title = "② 只模糊：blur 24dp，无色散",
            note = "应明显更糊；若有黑块则此卡变黑",
            spec = LiquidGlassSpec(
                cornerRadius = 20.dp,
                blurRadius = 24.dp,
                tintAlpha = 0.06f,
                dispersionPx = 0f,
                highlightAlpha = 0.18f
            )
        )

        ProbeSection(
            title = "③ 强制降级：forceFallback",
            note = "不采样背景，应为柔和半透明白（对照组）",
            spec = LiquidGlassSpec(
                cornerRadius = 20.dp,
                forceFallback = true
            )
        )

        ProbeSection(
            title = "④ 低染色：tint 0.02 更通透",
            note = "看背景透出多少；过高会像白色塑料",
            spec = LiquidGlassSpec(
                cornerRadius = 20.dp,
                blurRadius = 18.dp,
                tintAlpha = 0.02f,
                dispersionPx = 2.0f,
                highlightAlpha = 0.22f
            )
        )
    }
}
