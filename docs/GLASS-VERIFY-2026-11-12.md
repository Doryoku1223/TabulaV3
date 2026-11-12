# 液态玻璃 · 真机技术验证报告（r448 / 2026-11-12）

> 一句话结论：**HyperOS 3.0（小米 14 / Android 16）上 `RenderEffect` 模糊与 AGSL 色散完全可用，无黑块、无崩溃；浮层控件用 `GraphicsLayer` 兄弟节点采样背景也跑通了。**
> 过去「ColorOS/HyperOS 会出黑块 ⇒ 一律走纯 Canvas」这条结论，对**本机本系统**是错的，已被实测推翻。

## 1. 验证环境（当场 `getprop` 重量）

| 项 | 值 |
|---|---|
| 机型 | Xiaomi 14（`23127PN0CC` / `houji`） |
| 系统 | **HyperOS 3.0**（`ro.mi.os.version.name = OS3.0`，`OS3.0.307.0.WNCCNXM`） |
| Android | 16（SDK 36） |
| 屏幕 | 1200×2670 / density 480 |
| 能力判定 | `canBlur=true` · `canShader=true` |

> ⚠️ **品牌纠错**：小米 14 的系统是 **HyperOS（澎湃 OS）**，不是 ColorOS（那是 OPPO/一加）。此前多份文档把两者混写，已在 r448 一并订正。ColorOS 是否有黑块本项目**没有设备可验**，不再替它下结论。

## 2. 验证方式

`app/src/debug/` 下的 **debug-only 探针**（不进 release sourceSet，用户界面无入口）：

- `GlassProbeActivity.kt` — 两个 Tab
- `AndroidManifest.xml` — 只在 debug 变体注册

启动：`adb shell am start -n com.liangqing.photos/com.tabula.v3.GlassProbeActivity`

## 3. 结论一：`IosLiquidGlass` 四段全部生效

Tab ① 用 5 色竖条作背景，四张卡不同参数：

| 卡 | 参数 | 实测 |
|---|---|---|
| 参照 | 无玻璃 | 5 条锐利色带 |
| ① | blur 14dp + dispersion 1.4px | **真实高斯模糊**，色带糊成渐变 |
| ② | blur 24dp，无色散 | 更糊，无黑块 |
| ③ | `forceFallback` | 柔和半透明白，可见淡色带轮廓（降级对照） |
| ④ | tint 0.02 + blur 18dp | **最通透**，背景彩色透出最明显 |

- `Fatal signal 0 / SIGSEGV 0 / FATAL EXCEPTION 0`
- logcat 里的 `RenderEngine: makePassBlurBetterDownShader` 是系统 SurfaceFlinger 的正常 debug 输出，不是错误
- ≥6× 放大对比色散开/关：1.4px 在视觉上非常克制（符合设计意图），肉眼几乎不可辨 ⇒ 想更明显需调大 `dispersionPx` 或改权重曲线

## 4. 结论二：浮层控件可以做真 backdrop（关键突破）

**问题**：底部胶囊/顶栏浮在滚动内容之上，`IosLiquidGlass` 的 `background` 插槽拿不到背后那份内容 ⇒ 只能白卡。

**方案**（Tab ② 验证通过）：

1. 背景内容（滚动彩色块）录进 `rememberGraphicsLayer()`；
2. 玻璃胶囊是它的**兄弟节点**——不在录制子树里 ⇒ **不会自引用**（r427 用第三方库崩在自引用，见 `LIQUID-GLASS-UPSTREAM.md` §2）；
3. 胶囊自身 `graphicsLayer { renderEffect = createBlurEffect(...) }`，内部把整屏 layer 按「胶囊相对背景左上角的负偏移」画进来，外层 `clip` 只露出胶囊那一块。

**实测**：

- 「现状：实心白」胶囊 —— 纯白，看不到背景
- 「真玻璃 20dp」胶囊 —— **透出背后被模糊的彩色块**；滚动背景后颜色 **从红绿变成蓝紫**，实时跟随

⇒ 这是 iOS 液态玻璃最核心的行为（内容从玻璃下滚过、玻璃呈现其模糊色），本项目首次在真机上做到。

## 5. 代价与限制（如实记）

- **多一次离屏录制**：整屏背景每帧录进 GraphicsLayer，滚动时是主要开销。需实测帧率（本轮未测 `gfxinfo`）。
- **胶囊区域 = 从整屏 layer 裁剪**：面积越大越贵；胶囊小，代价可控。
- **`drawLayer` 不支持按参数裁源区**（本机 Compose 1.7 的 `drawLayer` 无 `srcOffset/srcSize` 形参）⇒ 用「负偏移 + 外层 clip」绕开。
- **dex**：探针引入后最高 registers 仍 **235（`DeckScreenKt`）**，PASS <255。
- **未验**：滚动帧率、深色下真玻璃观感、低端机表现。

## 6. 下一步（待拍板）

把 Tab ② 的方案搬到产品控件层。候选：
1. **底部「卡片/图库」胶囊**（最典型：现在 tint 0.72 近实心白，浮在照片上）
2. **顶栏图标**（现在是无底板裸图标）
3. 查看器浮层

接入前必须解决：产品页的「背景 layer」要录在哪一层（不能把胶囊录进去）、滚动性能、深色参数。
