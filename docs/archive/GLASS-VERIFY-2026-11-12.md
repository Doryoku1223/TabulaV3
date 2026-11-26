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

---

## 7. 产品接入受阻：`DeckScreen` 已到 ART 寄存器硬限（r449 实测）

**结论：真玻璃能跑通，但接不进 `DeckScreen` 里的底部胶囊——除非先做参数重构。**

### 7.1 现象

把 `ModeToggle` 接上真 backdrop 后，装到真机点图标**闪一下就回桌面**，且：
- `logcat` 里**没有** Java 栈（`FATAL EXCEPTION` 之外无 info）
- `Fatal signal` 也是 0
- 必须看 `logcat -b crash` 才看得到：

```
java.lang.VerifyError: Verifier rejected class com.tabula.v3.ui.screens.DeckScreenKt:
  ... DeckScreen(...41 个参数..., Composer, int×6) failed to verify:
  [0x13E2] register v259 has type Reference: kotlin.jvm.functions.Function1
  but expected Float
```

**`register v259`** —— 方法需要的寄存器超过 255，ART 直接拒绝加载整个类。

### 7.2 关键坑：dexdump 的数字不能当判据

| 状态 | dexdump 报的 registers | 真机结果 |
|---|---|---|
| r448 基线（无真玻璃） | 235 | ✅ 正常 |
| 抽出底部胶囊 | 262 | ❌ VerifyError |
| 再抽图集区 + 查看器 | 257 | ❌ VerifyError |
| 只用「已有容器挂录制」最小改法 | **248** | ❌ 仍 VerifyError |

⇒ **248 就已经崩**，说明 ART 验证器的实际需求比 dexdump 的 `registers` 更高（v259 出现在报 248 的包上）。
**能跑的临界就是原基线的 235。** 以后往 `DeckScreen` 加任何东西，dexdump < 255 **不代表安全**，必须装机实测。

### 7.3 已试过、不够的手段

- ✅ 抽 `DeckModeToggleBar`（底部胶囊整段）→ 272→262
- ✅ 抽 `DeckAlbumsPane`（图集区 45 行 / 22 参）→ 262→257
- ✅ 抽 `DeckViewerHost`（查看器覆盖层）→ 257→254
- ❌ 把复合条件收成局部 `val`：**反而升到 274**（多一个存活变量）
- ✅ 不新增包裹层、直接复用卡片区/图集区已有 Box 挂 `recordBackdrop` → 248（最小增量）

### 7.4 真正的解法（下一轮）

`DeckScreen` 有 **41 个参数**（+Composer+6 int = 48 ins）。项目历史注释已写明这就是根因
（r140 起就在做「把成组参数收进 data class」）。要继续加功能，只有两条路：

1. **继续打包参数**：把剩余 35 个散参数按组收进 `DeckCoreArgs` 等 data class，把 ins 压到 20 以内；
2. **抽卡片区**：把 `AnimatedContent` 那 230 行整块抽成 `DeckCardStage`（参数多但有 setter 回调，改动最大）。

两条都需要独立一轮，且必须**每次改完装机实测**（不能只看 dexdump）。

### 7.5 本轮产品代码已回退

`DeckScreen.kt` / `ModeToggle.kt` 已 `git checkout` 回基线，手机上装的是可正常启动的 339。
`BackdropGlassSurface.kt` 与 `BackdropRecorder.kt` 保留（**尚未接入**），是上面两条路打通后的现成构件。

---

## 8. 突破寄存器墙：删「取回原名」中间变量 → 真玻璃接入成功（r450）

§7 说「接入必须先腾寄存器」。r450 找到了**代价最小**的腾法：

### 8.1 真正的元凶

`DeckScreen` 开头有一整段「把打包对象取回原名」的 `val`（30 条）：

```kotlin
val albums = albumArgs.albums
val showHdrBadges = displayArgs.showHdrBadges
...
```

这些中间变量**本身全部是同时存活的局部寄存器** —— 打包 data class 省下的参数位，又被它们占了回去。

### 8.2 改法

删掉这 30 条 `val`，把函数体里对它们的引用改为**字段直接访问**（`albumArgs.albums` / `displayArgs.showHdrBadges`）。

- 参数签名**一个字没改**，`MainActivity` 调用点零改动
- 共替换 56 处引用；注意命名参数左侧不能被误改（`albums = ...` 里左边的 `albums` 是形参名，脚本要只改右侧引用）
- 有一个特殊项 `recommendMode` 带默认值，改成 `(featureArgs.recommendMode ?: RecommendMode.RANDOM_WALK)`

### 8.3 效果

| 阶段 | DeckScreen registers | 真机 |
|---|---|---|
| 重构前 | 235 | ✅ 正常 |
| 删中间变量后 | **207**（省 28） | ✅ 正常（装机验证） |
| 再接真玻璃（2 layer + recordBackdrop + 传参） | **208**（只涨 1） | ✅ **正常** |

⇒ 之前接真玻璃要 +13 就崩，现在 +1 就能跑，余量 47。

### 8.4 接入方式

- `DeckScreen` 里声明 `deckCardBackdrop` / `deckAlbumBackdrop` 两张 layer
- 卡片区 `AnimatedContent` 的 `modifier` 挂 `.recordBackdrop(deckCardBackdrop)`
- 图集区 `Box` 的 `modifier` 挂 `.recordBackdrop(deckAlbumBackdrop)`
- 胶囊 `ModeToggle(backdropLayer = if (isAlbumMode) deckAlbumBackdrop else deckCardBackdrop)`
- **都不新增包裹层**（新增层会再把寄存器顶上去）

### 8.5 真机效果

- **浅色图库页**（背后是彩色缩略图）：胶囊透出**模糊的彩色块**（左侧蓝来自下面的 QQ 缩略图）
- **深色图库页**：深色磨砂玻璃，透出背后人像的模糊明暗，文字清晰、边框不刺眼
- 卡片页背景本身是近白/近黑，所以胶囊看着仍是「白/黑玻璃」—— **属正常**，不是没生效
- 浅/深各一轮：无黑块、无崩溃、夜色已还原 `no`
