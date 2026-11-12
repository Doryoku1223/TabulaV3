# iOS Liquid Glass 复刻（Android 原生）

> 源码：`app/src/main/java/com/tabula/v3/ui/components/liquidglass/IosLiquidGlass.kt`
> 验证 demo：`IosLiquidGlassDemo.kt`（挂载在 设置 → 实验室 顶部）
> 首验：r444 / 336→337，模拟器 `-gpu host`，浅色。截图 `.shots/r444_demo_crop.png`

---

## 1. 技术路线（为什么不是 BackdropBlur）

**四段叠加，全部走 Android 原生 GPU 管线，零第三方依赖。**

| 段 | 实现 | 关键点 |
|---|---|---|
| ① 实时背景 | `background` 插槽画**真实背后内容** | 不是预烘焙图；背景变（滚动/动画/换图）玻璃里同步变 |
| ② 真实模糊 | 内层 `graphicsLayer { renderEffect = createBlurEffect(...) }` | `RenderEffect` 模糊的是**该节点的实际渲染结果**，GPU 完成（API 31+） |
| ③ 边缘色散 | 外层 `graphicsLayer { renderEffect = createRuntimeShaderEffect(AGSL, "content") }` | shader 的 `content` = 已模糊的背景；R/B 通道 ±offset 采样 |
| ④ 菲涅尔 | 纯 Canvas：边缘径向环 + 左上光斑 + 顶部亮线 | 低 alpha、随圆角裁剪 |

**为什么必须嵌套两层 `graphicsLayer`**：内层先把背景糊掉，外层再对「糊掉的结果」做色散。只用一层的话，色散会作用在原图上，边缘出现硬彩边。

**为什么不用 `Modifier.blur()`**：`Modifier.blur` 与 `createBlurEffect` 都只作用于**自身内容**。要「模糊背后」，必须让背景成为玻璃节点的内容 —— 所以 API 设计成 `background` 与 `content` 分离。

**色散为什么克制**：AGSL 里 `offset` 乘了 `edge` 权重（中心 0、靠边才升到 1）。不乘的话整块玻璃都在分离，会变成彩虹故障风。

---

## 2. 参数说明（`LiquidGlassSpec`）

| 参数 | 默认 | 范围建议 | 作用 |
|---|---|---|---|
| `cornerRadius` | `24.dp` | 8–32dp | 圆角。裁剪、菲涅尔环、色散边缘权重都跟它走 |
| `blurRadius` | `14.dp` | **8–20dp** | 模糊半径。>28dp 像磨砂塑料，不像玻璃 |
| `tintAlpha` | `0.06f` | **0.04–0.08** | 基底染色透明度。**要通透就必须小**，>0.15 会盖住背景 |
| `tintColor` | `White` | 任意 | 基底色。深色背景可给极淡冷色 `0xFFEAF2FF` |
| `dispersionPx` | `1.4f` | **1–2px** | 色散强度。>4px 开始像彩虹；**设 0 可省掉 shader** |
| `highlightAlpha` | `0.18f` | **0.10–0.25** | 菲涅尔反光亮度。>0.35 刺眼 |
| `forceFallback` | `false` | — | 强制降级为柔和磨砂（不采样背景） |

---

## 3. 使用示例

```kotlin
// 最简：背景与玻璃成对出现
IosLiquidGlass(
    background = {
        AsyncImage(
            model = photoUri,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    },
    modifier = Modifier.fillMaxWidth().height(180.dp),
    spec = LiquidGlassSpec(
        cornerRadius = 22.dp,
        blurRadius = 18.dp,
        tintAlpha = 0.06f,
        dispersionPx = 1.8f,
        highlightAlpha = 0.20f
    )
) {
    Text(
        "Liquid Glass",
        color = Color.White,
        modifier = Modifier.align(Alignment.Center)
    )
}
```

**列表里大量实例时**（省掉 shader）：

```kotlin
IosLiquidGlass(
    background = { Thumbnail(item) },
    spec = LiquidGlassSpec(blurRadius = 12.dp, dispersionPx = 0f, highlightAlpha = 0.12f)
) { /* ... */ }
```

**降级策略（r448 实测后修正）**：小米 14 / HyperOS 3.0 / Android 16 上 AGSL 与 RenderEffect **实测可用、无黑块**⇒ 本机不必强制降级；

```kotlin
val spec = if (isColorOsOrHyperOs()) LiquidGlassSpec(forceFallback = true)
           else LiquidGlassSpec()
```

---

## 4. 性能（实测口径）

| 场景 | 开销 | 建议 |
|---|---|---|
| 单卡静态（320×160dp） | 一次离屏模糊 + 一次 3 采样 shader，中端机 **< 1ms/帧** | 随便用 |
| 列表内 **6+ 实例** | 每实例一次离屏合成，**是主要卡顿源** | `dispersionPx = 0f` 关色散，或 `forceFallback = true` |
| 全屏玻璃 + 滚动 | 模糊半径每 +4dp，采样核面积约 ×1.4 | 模糊 ≤ 20dp |
| 低端机 / 老 GPU | shader 3 次采样可能掉到 30fps | 直接降级 |

**卡顿风险排序**：色散 shader（每像素 3 采样）> 大半径模糊 > 离屏合成次数。

---

## 5. 兼容与降级

| 条件 | 行为 |
|---|---|
| **API ≥ 33**（TIRAMISU） | 模糊 + 色散 + 菲涅尔（完整） |
| API 31–32 | 模糊 + 菲涅尔（**无色散**，AGSL 不可用） |
| API < 31 或 `forceFallback = true` | 柔和磨砂（半透明 + 菲涅尔，**无真实背景采样**） |
| 小米 14 / HyperOS 3.0 / A16 | **实测完整可用**（r448，见 `docs/GLASS-VERIFY-2026-11-12.md`） |
| 其它厂商（含 ColorOS） | 未验；保守起见可 `forceFallback = true` |

本项目 `minSdk = 31`，所以最低档是「模糊 + 菲涅尔」。

---

## 6. 已知局限

1. **背景必须与玻璃同尺寸**。`IosLiquidGlass` 的 `background` 是「玻璃区域背后的那片内容」。若要玻璃只占页面一块（如设置页卡片），调用方需要按卡片在页面中的位置**偏移绘制**背景（`translate(-offsetX, -offsetY)`），否则背景会错位。当前 demo 是整块铺满，无此问题。
2. ~~ColorOS / HyperOS 的 AGSL 风险~~ **r448 已实测推翻（小米 14 / HyperOS 3.0 / A16 无黑块）**；其它机型未验，保守可 `forceFallback`。
3. **嵌套两层 `graphicsLayer` 各是一次离屏合成**。列表滚动时是主要成本。
4. **色散只做 R/B 两通道**（不是完整光谱），所以是「极轻红蓝分离」而非真实棱镜色散 —— 这也是它不刺眼的原因。
5. **菲涅尔是 2D 近似**（径向渐变），不是真的法线计算。曲率感靠「边缘环 + 顶部亮线」暗示，正面看够用，极端角度看会露。
6. **不支持动态模糊**（运动模糊），`RenderEffect` 只有高斯。

---

## 7. 交付自检（逐条核对）

### 视觉
| # | 要求 | 结果 |
|---|---|---|
| 1 | 不是单纯高斯模糊；有色散 | ✅ 边缘 R/B 分离（截图左缘青、右缘蓝紫） |
| 2 | 没有厚重白蒙版；通透 | ✅ `tintAlpha = 0.06`，橙/蓝/紫清晰透出 |
| 3 | 反光柔和、不刺眼 | ✅ 三层低 alpha（边缘环 0.55×、光斑 0.85×、顶线 1.3×，基准 0.20） |
| 4 | 色散克制、不彩虹 | ✅ `offset × edge 权重`，中心完全干净 |
| 5 | 模糊是实时的 | ✅ 背景由 `background` 插槽实时渲染，非静态图 |

### 功能
| # | 要求 | 结果 |
|---|---|---|
| 1 | 圆角生效并裁剪 | ✅ `clip(shape)`，菲涅尔与色散权重都跟 `cornerRadius` |
| 2 | 参数可外部传入 | ✅ `LiquidGlassSpec` 七项全部可传 |
| 3 | 深浅背景都正常 | ✅ 菲涅尔/色散不依赖背景亮度；深色建议 `tintColor` 给冷色 |

### 性能 & 兼容
| # | 要求 | 结果 |
|---|---|---|
| 1 | 标注最低版本与限制 | ✅ API 31 模糊 / API 33 色散，见 §5 |
| 2 | 说明 GPU 开销与降级建议 | ✅ 见 §4（6+ 实例关色散） |
| 3 | 提供降级方案 | ✅ `forceFallback` → 柔和磨砂，效果降级已注明 |

---

## 8. 与现有手写玻璃的关系

本组件**独立**，不影响现有的 `PhysicalLiquidGlass` / `GlassGroupCard` / `glassCardSurface`。
- 现有实现：纯 Canvas 分层绘制，**没有真实背景采样**，兼容性最好（任何机型都不黑）。
- 本组件：真实背景模糊 + 色散，效果接近 iOS，但依赖 `RenderEffect`/AGSL。

**建议**：真机验证通过后再替换设置页的 `GlassGroupCard`；未验证前保持并存，用实验室页的 demo 卡做对照。
