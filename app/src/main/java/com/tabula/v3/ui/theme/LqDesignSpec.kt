package com.tabula.v3.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * r953：**设计契约层** —— 让「换一套界面」变成「换一个 spec 对象」，而不是改几十个文件。
 *
 * ## 为什么需要它
 *
 * 2026-12-10 那轮 UI 重构铺了 19 个文件才被否（详见 `docs/HANDOFF.md` `## r952`）。
 * 根因不是审美，是**架构**：`LqColor.xxx(dark: Boolean)` 是 `object` 里的静态函数，
 * 想换视觉只能改函数体；同时页面里还散着约 820 处 `Color(0x…)` / `RoundedCornerShape(数字)` /
 * `Color.White`，token 改了它们也不动。于是「换肤」等于「人工扫全仓」。
 *
 * ## 现在的形状
 *
 * ```
 * 页面 / 构件      只读 LqTheme.color.surface / LqTheme.shape.panel / LqTheme.type.body
 *      ↓
 * LocalDesignSpec（CompositionLocal 注入，随明暗切 Light / Dark 实例）
 *      ↓
 * LqDesignSpec  ←── ClassicDesign（现行视觉，逐值搬入，零观感变化）
 *               ←── 未来任意 Spec（新增一个 object + 一个枚举值，页面一行不改）
 * ```
 *
 * ## 加一套新风格要做什么（只有三步）
 *
 * 1. 写一个 `object XxxDesign { val Light = LqDesignSpec(...); val Dark = ... }`；
 * 2. 在 [LqDesignVariant] 里加一个枚举值，并在 [specFor] 里接上；
 * 3. 设置页的「外观风格」自动多一个选项（它读枚举全量）。
 *
 * **不许**为了换风格去改页面 —— 页面只认语义角色，不认具体值。
 *
 * ## 与 LqColor / LqRadius / LqFont 的关系
 *
 * 那三个对象保留为**兼容门面**（全仓上千处引用），取值全部转发到这里，
 * 所以它们永远不会跟 spec 打架。新代码请直接用 `LqTheme.xxx`；
 * 老代码由 `StaticVisualLiteralTest` 的护栏逐步迁走（见 `docs/TODO.md`）。
 */

/** 一个明暗档下的**具体**颜色（不含 Boolean 分支，取用时不再判明暗）。 */
@Immutable
@Suppress("LongParameterList") // 字段数 = 语义角色数，是数据载体不是参数列表
data class LqPalette(
    // ── 面 ──────────────────────────────────────────────
    /** 页面 / 整屏底色。浅 #F2F2F7、深纯黑。 */
    val canvas: Color,
    /** 卡片 / 列表行 / 面板。浅纯白、深 #1C1C1E。 */
    val surface: Color,
    /** 抬升一层的卡片（弹窗、浮层）。浅纯白、深 #2C2C2E。 */
    val surfaceRaised: Color,
    /** 卡片**内部**的次级填充（输入框底、小图标底）。浅 #F2F2F7、深 #2C2C2E。 */
    val well: Color,
    /** 比 [well] 再深一档（胶囊轨道、占位块）。浅 #E5E5EA、深 #2C2C2E。 */
    val wellStrong: Color,
    /** 输入框 / 搜索框描边。浅 #D1D1D6、深 #3A3A3C。 */
    val border: Color,
    /** 分隔线 / 描边。浅 #E5E5EA、深 #38383A。 */
    val hairline: Color,
    // ── 字 ──────────────────────────────────────────────
    /** 主文字 / 图标。浅纯黑、深纯白。 */
    val ink: Color,
    /** 次要文字。浅 #666666（对底 5.15:1）、深 #B0B0B0（7.85:1）。 */
    val ink2: Color,
    // ── 控制 ────────────────────────────────────────────
    /** 开关 / 滑块未激活轨道。浅 #E5E5EA、深 #3A3A3C。 */
    val track: Color,
    /** 输入框填充。浅 #F2F2F7、深 #3A3A3C。 */
    val input: Color,
    /** 分段控件选中滑块的底：浅纯白、深 #48484A（比 [surfaceRaised] 再亮一档才显出来）。 */
    val selectionThumb: Color,
    /** 反色按钮底（浅色页上的"白按钮"）。浅纯白、深 #2D2D2D。 */
    val controlSurface: Color,
    /** [controlSurface] 上的字。浅 #1A1A1A、深纯白。 */
    val onControl: Color,
    // ── 主动作 ──────────────────────────────────────────
    /** 主动作面（金黄按钮 / 金黄开关）。浅 #1A1A1A、深 #FFD54F。 */
    val action: Color,
    /** [action] 上的字。浅纯白、深 #1A1A1A。 */
    val onAction: Color,
    // ── 强调 / 语义 ─────────────────────────────────────
    /** 生效 / 选中态。全 App 唯一一档。#007AFF（真机实测 rgb(0,122,255)）。 */
    val accent: Color,
    /** 危险 / 删除。#E53935。 */
    val danger: Color,
    /** 成功。#4CAF50。 */
    val success: Color,
    /** 选中蒙层（图集封面那层 20% 蓝）：明暗同值 #33007AFF。 */
    val selectionVeil: Color,
    // ── 反色浮层 ────────────────────────────────────────
    /** 深色 toast / snackbar（浅色主题下是深底）。浅 #1C1C1E、深 #2C2C2E。 */
    val inverse: Color,
    /** [inverse] 上的字。 */
    val onInverse: Color
)

/** 圆角档位（按角色命名，不按数值 —— 数值是 spec 的自由）。 */
@Immutable
data class LqShapes(
    /** 行内标签 / chip。 */
    val chip: Dp = 10.dp,
    /**
     * 行内徽标（「实验」），以及预览小卡里的**小尺寸缩略图**
     * （个性化页 40×55 堆叠卡、30×55 / 45×35 自适应示意卡）。
     */
    val badge: Dp = 6.dp,
    /**
     * 宫格瓦片里的小图 / 角标（r970）：比 [badge] 再小一档。
     *
     * 四清单宫格封面与隔离区「已暂存」角标都是 4dp；3dp 的「录屏」方签**不并进来** ——
     * 那处并档会改像素（见 MediaBrowser 的现场注释）。
     */
    val thumbnail: Dp = 4.dp,
    /**
     * 照片上最小的一档方签（r977）：宫格角标、NAS 方签的 3dp 圆角。
     *
     * 比 [thumbnail] 再小一档，**不能并进去**：方签只有 3dp 高、约 20dp 宽，
     * 4dp 圆角会把两端画圆一圈（r970 在 `MediaBrowser` 现场注释里量过）。
     */
    val microTag: Dp = 3.dp,
    /** 宫格瓦片封面。 */
    val tile: Dp = 12.dp,
    /**
     * 卡片里的小块：32dp 图标底、数值气泡，以及预览里的**照片卡**
     * （个性化页 50×67 固定比例卡）。
     */
    val inset: Dp = 8.dp,
    /** 页面里的预览小卡（个性化页那三块 120dp 预览）。 */
    val frame: Dp = 16.dp,
    /** 设置分组卡外壳。 */
    val group: Dp = 20.dp,
    /** 浮在画面上的胶囊外壳。 */
    val pill: Dp = 22.dp,
    /** 弹层：对话框、底部抽屉。 */
    val sheet: Dp = 24.dp,
    /**
     * 大对话框外壳（r972）：首次引导弹窗、通用确认框都是 28dp，比 [sheet] 再圆一档。
     */
    val dialog: Dp = 28.dp,
    /** 输入框 / 小卡片。 */
    val field: Dp = 12.dp,
    /** 卡片 / 分组行 / 弹窗内预览块 / 图集封面方块。 */
    val card: Dp = 16.dp,
    /**
     * 内嵌小块：弹窗里的玻璃标签预览、输入框、往年今天横幅，
     * 以及月份下钻的已选段标签（r974）。
     */
    val innerBox: Dp = 14.dp,
    /**
     * 小胶囊 / 描边小按钮（整理范围页的「重置」「扫描」），
     * 以及月份下钻的 ✕ 圆点、月格 ✓ 角标（r974）。
     */
    val microChip: Dp = 9.dp,
    /**
     * 细条：拖拽手柄、进度条轨道。
     *
     * 4dp 高的条（查看器抽屉把手、视频进度条）也用它：圆角到半高会被钳成 2dp，
     * 写 3dp 与写 2dp 画出的是同一个圆角。
     */
    val bar: Dp = 2.dp
)

/** 字号档位（八档，与 [LqFont] 一一对应）。 */
@Immutable
data class LqTypeScale(
    val micro: TextUnit = 11.sp,
    val caption: TextUnit = 13.sp,
    val body: TextUnit = 15.sp,
    val callout: TextUnit = 17.sp,
    val title: TextUnit = 20.sp,
    val headline: TextUnit = 24.sp,
    val display: TextUnit = 28.sp,
    val hero: TextUnit = 40.sp
)

/**
 * 材质参数。
 *
 * 现阶段只有一处消费（玻璃渲染），且**取值就是现有实现的默认值** —— 搬进来是为了
 * 以后能整套换材质，不是现在就换观感。
 */
@Immutable
data class LqMaterial(
    /** 玻璃背板模糊半径。 */
    val blurRadius: Dp = 20.dp,
    /** 环带中心折射强度。 */
    val refractionCenter: Float = 0.018f,
    /** 环带边缘峰值折射。 */
    val refractionEdgePeak: Float = 0.044f,
    /** 折射环带宽度。 */
    val edgeRingWidth: Dp = 2.5.dp,
    /** 环带衰减指数（越大越集中）。 */
    val ringFalloff: Float = 2.8f,
    /** 玻璃面填充不透明度。 */
    val surfaceAlpha: Float = 0.20f
)

/** 一套完整设计规范：色 + 形 + 字 + 材质。 */
@Immutable
data class LqDesignSpec(
    /** 调试显示用（ASCII，避免进 i18n 基线）；接设置页时改走 stringResource。 */
    val name: String,
    val palette: LqPalette,
    val shapes: LqShapes = LqShapes(),
    val type: LqTypeScale = LqTypeScale(),
    val material: LqMaterial = LqMaterial()
)

/**
 * 现行视觉 —— **逐值搬入**，与 r952 之前的 `LqColor` / `LqRadius` / `LqFont` 完全等价。
 *
 * 改这里的值等于改全 App；但**请先确认这是有意的**，因为 `LqColorTokenTest` 等护栏
 * 钉的是具体值，改完必须同步（它们的作用就是逼你想一遍）。
 */
object ClassicDesign {

    val Light = LqDesignSpec(
        name = "Classic Light",
        palette = LqPalette(
            canvas = Color(0xFFF2F2F7),
            surface = Color.White,
            surfaceRaised = Color.White,
            well = Color(0xFFF2F2F7),
            wellStrong = Color(0xFFE5E5EA),
            border = Color(0xFFD1D1D6),
            hairline = Color(0xFFE5E5EA),
            ink = Color.Black,
            ink2 = Color(0xFF666666),
            track = Color(0xFFE5E5EA),
            input = Color(0xFFF2F2F7),
            selectionThumb = Color.White,
            controlSurface = Color.White,
            onControl = Color(0xFF1A1A1A),
            action = Color(0xFF1A1A1A),
            onAction = Color.White,
            accent = Color(0xFF007AFF),
            danger = Color(0xFFE53935),
            success = Color(0xFF4CAF50),
            selectionVeil = Color(0x33007AFF),
            inverse = Color(0xFF1C1C1E),
            onInverse = Color.White
        )
    )

    val Dark = LqDesignSpec(
        name = "Classic Dark",
        palette = LqPalette(
            canvas = Color.Black,
            surface = Color(0xFF1C1C1E),
            surfaceRaised = Color(0xFF2C2C2E),
            well = Color(0xFF2C2C2E),
            wellStrong = Color(0xFF2C2C2E),
            border = Color(0xFF3A3A3C),
            hairline = Color(0xFF38383A),
            ink = Color.White,
            ink2 = Color(0xFFB0B0B0),
            track = Color(0xFF3A3A3C),
            input = Color(0xFF3A3A3C),
            selectionThumb = Color(0xFF48484A),
            controlSurface = Color(0xFF2D2D2D),
            onControl = Color.White,
            action = Color(0xFFFFD54F),
            onAction = Color(0xFF1A1A1A),
            accent = Color(0xFF007AFF),
            danger = Color(0xFFE53935),
            success = Color(0xFF4CAF50),
            selectionVeil = Color(0x33007AFF),
            inverse = Color(0xFF2C2C2E),
            onInverse = Color.White
        )
    )
}

/**
 * 可选风格。**加一套风格 = 加一个枚举值 + 一个 spec object**，页面零改动。
 *
 * 现在只有 [CLASSIC]（用户 2026-12-10 明确否掉了 Native 那版，见 `## r952`）；
 * 保留枚举是为了让「切换」这条链路从第一天就是通的、可测的 ——
 * 而不是等第二套风格写好了才发现接口不对。
 */
enum class LqDesignVariant(val label: String) {
    CLASSIC("Classic")
}

/** 变体 + 明暗 → 具体 spec。新增变体时**只需改这里**。 */
fun specFor(variant: LqDesignVariant, dark: Boolean): LqDesignSpec = when (variant) {
    LqDesignVariant.CLASSIC -> if (dark) ClassicDesign.Dark else ClassicDesign.Light
}

/**
 * 当前生效的 spec。默认浅色经典，`TabulaTheme` 会覆盖。
 *
 * detekt 的 `CompositionLocalAllowlist` 规则在这里走 baseline 白名单（与 `LocalIsDarkTheme`、
 * `LocalLiquidGlassEnabled` 同性质 —— **主题层的注入点**）。换成参数逐层传会让 62 个页面
 * 全部多一个 theme 形参，那才是真正的耦合。
 */
@Suppress("ComposeCompositionLocalUsage") // 同 Compose-lints 的说法：主题层注入点是正当用法，见上方 KDoc
val LocalDesignSpec = staticCompositionLocalOf { ClassicDesign.Light }

/**
 * 页面 / 构件的统一取用入口。
 *
 * ```kotlin
 * Text(color = LqTheme.color.ink2)
 * Box(Modifier.clip(RoundedCornerShape(LqTheme.shape.panel)))
 * ```
 *
 * 全部是 `@ReadOnlyComposable` —— 只读 CompositionLocal，不产生额外重组。
 */
object LqTheme {
    val spec: LqDesignSpec
        @Composable @ReadOnlyComposable get() = LocalDesignSpec.current

    val color: LqPalette
        @Composable @ReadOnlyComposable get() = LocalDesignSpec.current.palette

    val shape: LqShapes
        @Composable @ReadOnlyComposable get() = LocalDesignSpec.current.shapes

    val type: LqTypeScale
        @Composable @ReadOnlyComposable get() = LocalDesignSpec.current.type

    val material: LqMaterial
        @Composable @ReadOnlyComposable get() = LocalDesignSpec.current.material
}
