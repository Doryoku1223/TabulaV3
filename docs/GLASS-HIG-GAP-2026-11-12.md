# Liquid Glass 规范对照与差距清单（2026-11-12 · r445 后）

> 依据：Apple HIG《Materials · Liquid Glass》原文 + 已装技能 `apple-ui-design`（`references/materials.md`）。
> 用途：给「继续优化玻璃」定方向。**本文只做规范对照，不含代码改动**。
> 现场核对（2026-11-12 18:2x）：HEAD `e2a0a11`、338 / 0.54.90、GATE 1018、dex 235、工作区干净；真机不在线（上次装 324），`emulator-5554` offline。

---

## 1. 规范原文（只留会影响决策的六条）

| # | 规则 | 原文要点 |
|---|---|---|
| R1 | **玻璃是「功能层」，不是背景** | Liquid Glass forms a distinct functional layer for controls and navigation elements that floats above the content layer |
| R2 | **不要用在内容层** | **Don't use Liquid Glass in the content layer** … use standard materials for elements in the content layer, such as app backgrounds |
| R3 | **内容层的例外只有瞬态控件** | 例外：滑块 / 开关等瞬态交互控件被激活时可短暂呈现玻璃外观 |
| R4 | **克制使用** | 只给最重要的功能元素；自定义控件上滥用会分散对内容的注意 |
| R5 | **两个变体** | `regular`＝模糊+调亮度，保文字可读（文字多的弹窗/侧栏用它）；`clear`＝高透，用在照片/视频等富媒体之上 |
| R6 | **clear 需暗化层** | 背景亮时加 **35%** 黑色暗化层；背景够暗可省 |

补充（同源，非 HIG 原文但在 WWDC/官方描述里明确）：核心视觉行为是 **lensing（透镜折射：背景在玻璃边缘被弯折/放大）**＋**随运动变化的高光（specular highlights）**＋**颜色由背后内容决定并自适应明暗**。

---

## 2. App 现状：玻璃挂在哪

| 位置 | 层次判定 | 现状 | 与规范 |
|---|---|---|---|
| 顶栏 4 个圆图标（`ActionIconButton`） | 控件层 | `PhysicalLiquidGlassBox` 手写玻璃 | ✅ 合规（控件层） |
| 底部胶囊（`FilterDock` / `ModeToggle`） | 控件层 | 同一套手写玻璃 | ✅ 合规 |
| 确认框 / 弹层 | 浮层 | `Surface` + `lqSheetColor`（r400 拍板**不接**七层玻璃） | ✅ 合规（属 regular 语义，不追折射） |
| **设置页分组卡**（`GlassGroupCard`，1 处） | **内容层容器** | 纯 Canvas 分层：白填充 0.46 + 1dp 白边 0.85 + 左上高光 0.32 + 顶亮线 0.62 + 1.5dp 折射环 0.30 | ❌ 撞 R2 |
| **统计页 4 张卡**（`glassCardSurface`，4 处） | **内容层容器** | 同上参数族 | ❌ 撞 R2 |
| `IosLiquidGlass`（真模糊+色散+菲涅尔） | — | **0 处调用**（r444 交付、r445 删了 demo，组件还在） | 未启用 |

**一句话结论**：我们现在把「玻璃」全铺在内容层（设置页 1 + 统计页 4），而 Apple 恰恰说这里不该用；真正该用玻璃的控件层（顶栏、底部胶囊）反而是顺带做的。

---

## 3. 差距清单（按「观感收益 ÷ 风险」排序）

| # | 差距 | 说明 | 收益 | 风险 / 成本 |
|---|---|---|---|---|
| G1 | **没有 lensing** | 手写版不采样背景 ⇒ 边缘不弯折、背景不放大。这是 Liquid Glass 与「半透明白卡」的分界线 | ★★★★★ | 需 `RenderEffect`/AGSL 真采样；**r448 已真机验证可用**（小米 14 / HyperOS 3.0 / A16），见 `GLASS-VERIFY-2026-11-12.md` |
| G2 | **高光不随运动变化** | 现高光是静态常量（0.32 / 0.62）。iOS 随滚动/倾斜变化 | ★★★★ | 需读滚动偏移驱动高光位置，成本低但要做才有 |
| G3 | **没有自适应染色/亮度** | 现填充是固定 alpha（0.46），背景明暗变化时不自适应 | ★★★ | 需要采样背景平均亮度（可用 `Brush` 近似或每帧读缩略图，成本中） |
| G4 | **内容层滥用玻璃** | 设置页每类一个框 + 统计页 4 卡（撞 R2） | ★★★★（更像 iOS，且能治「割裂感」） | 与用户 r436「去框」→ r437「还要有底框」的反复口径冲突，**必须拍板** |
| G5 | **圆角未与硬件同心** | HIG 要求控件与设备圆角 concentric；现各页圆角 20/24/28dp 混用 | ★★ | 纯数值统一，成本低 |
| G6 | **无滚动边缘效果** | iOS 内容滚到玻璃下方时有模糊+渐隐（scroll edge effect） | ★★ | Canvas 可近似，成本中 |
| G7 | **无 morphing** | iOS 控件在状态间流体变形（如 tab bar 滚动收缩） | ★ | 结构性改动，不建议现在做 |

---

## 4. 不建议再做（已被证伪或与规范相抵）

- **继续加厚手写玻璃**（r439→r441→r442→r443 已经来回四轮）：参数到顶了，再加只会更「塑料」；G1/G2 不解决，加厚没有出路。
- **引入 `Kyant0/AndroidLiquidGlass`**：r427 首渲染 SIGSEGV（官方 FAQ 的自引用循环），r431 已彻底移除；要重启必须按 `docs/LIQUID-GLASS-UPSTREAM.md` §4 的强制流程。
- **弹层接七层玻璃**：r400 已拍板不接（背后 70% 黑遮罩无内容可采）。
- **给内容层玻璃加折射**：HIG 明确不该在内容层用玻璃，加折射只会把错误放大。

---

## 5. 三条可选路线（待拍板）

| 路线 | 做什么 | 代价 | 风险 |
|---|---|---|---|
| **A. 先对齐规范骨架** | 玻璃撤回控件层：设置页/统计页改标准材质（分组底 + 细分隔线，无高光折射）；顶栏与底部胶囊保留并补 G2/G5 | 改 5 处 + 门禁 + 真机浅深 | 与 r437「要底框」口径冲突，可能被判「又改回去」 |
| **B. 先补真折射** | 把 `IosLiquidGlass` 接到设置页一处做小样（解决背景偏移；降级仅在未验证机型启用），真机对照 | 1 处试点 + 真机验证 | ColorOS 黑块未验；dex 会涨 |
| **C. 只做便宜的确定性项** | G2 运动高光 + G5 同心圆角，不动结构、不碰内容层 | 小改动 | 治标不治本 |

> 无论哪条路线，**前置都是真机装 338 并留浅/深截图**——263–338 从没上过手机，现在所有观感结论都只有模拟器证据。

---

## 6. 落地状态（2026-11-12 18:5x 更新）

- ✅ **内容层已按 C 落地**（r447 / 339 / 0.54.91）：`GlassGroupCard` 与 `glassCardSurface` 统一到 `Modifier.lqContentCardSurface()`，近实色白 0.92 + 12dp 圆角 + 极淡描边，删掉高光/亮线/折射环；统计页圆角 28/24/24/20 → 16/12/12/12。护栏 `ContentCardMaterialTest`。
- ⏳ **G1（lensing）/ G2（运动高光）/ G3（自适应染色）未做** —— 它们属于**控件层**，下一步把 `IosLiquidGlass` 接到顶栏图标与底部胶囊时一并解决。
- ⏳ **G5 同心圆角**：内容层已统一 12dp；控件层（胶囊 34dp 高）待定。
- ✅ 真机已于 **r450 装 340**、**r451 装 341** 并双主题验收；控件层真折射由 r448 探针打通、r450 落地、r451 补齐 iOS 27 材质。

---

## 7. iOS 27 对标排查（r451 · 2026-11-12 21:0x）

> 依据（一手）：WWDC26《Discover what's next: The biggest updates from WWDC26》49:0x、Apple Newsroom 2026-09《Major updates…》、HIG《Materials》原文、`What's new in design` 2026-06-08 与 2026-09-09 更新、design-studio iOS 27 资料（reviewed 2026-11-01）。**HIG Materials 的 change log 最后停在 2025-09-09** ⇒ iOS 27 改的是系统渲染实现，规则文字未变。

### 7.1 iOS 27 新增/变更条目

| # | 条目 | 原文 / 要点 |
|---|---|---|
| N3 | **更强的内容扩散** | 「Liquid Glass now diffuses content behind it much more effectively」 |
| N4 | **暗化边缘 + 更亮高光** | 「creates a more distinct separation by using a darkened edge with brighter specular highlights」 |
| N5 | **透明度滑块** | 设置 → 外观 → Liquid Glass；ultra clear ↔ fully tinted，**中间为系统默认** |
| N6 | **无 opt-out** | Xcode 27 编译后忽略 `UIDesignRequiresCompatibility`；已采用玻璃的 App **无需重编译**即获 N3/N4 |
| N7 | 无障碍自动适配 | 降低透明度→更霜化；增强对比度→黑白+对比描边；减弱动态效果→降效果关弹性；滑块改 tint |
| N8 | 滚动边缘效果 | 2026-06-08 Scroll views 指引更新；`.automatic` 有自己的形态，不再 soft/hard 切换 |
| N9 | 其它 | 侧边栏延伸边缘/折射延续/图标保色；Tab bars 术语与图更新；App 图标多层玻璃；一个 prominent tab |
| N10 | **Apple 不发布玻璃数值** | 无 blur/tint/refraction 官方值；唯一数字是 clear 变体亮底 **35% 黑暗化层** |
| N11 | 沿用规则 | 玻璃只在功能层、内容层用标准材质；克制使用；禁 glass-on-glass；小玻璃随底下内容翻明暗；一栏仅一个着色控件 |

**订正 r446 的简略说法**：此前把 iOS 27 概括为「同层次结构 + 玻璃强度旋钮」**不完整**，漏了 N3/N4。这也解释了用户「C 方案像 iOS 却没有玻璃感」——C 版删掉了高光与亮边，而 iOS 27 恰恰**加强**了高光与边缘分离。

### 7.2 排查矩阵（r451 当场核对 340 / 0.54.92 源码）

| 位置 | 层次 | 现状 | 判定 |
|---|---|---|---|
| 设置页分组 / 统计页 4 卡 | 内容层 | `lqContentCardSurface` 近实色白 0.92 + 12dp + 极淡描边 | ✅ 合 N1/N2 |
| 确认框 / 弹层 | 浮层 | `lqSheetColor`，不接七层折射（r400 拍板） | ✅ 合 regular 语义 |
| 首页底部 `ModeToggle` | 控件层 | r450 真 backdrop 采样 | ✅ 唯一真玻璃 |
| 顶栏 `ActionIconButton` / `FilterDock`(3) / `FixedTagBar` / `AlbumDropTarget` / `AlbumDialogs` / `GlassBottomSheet` | 控件层 | 手写 Canvas / `AdaptiveGlass`，无背景采样 | ❌ 待铺开 |
| `ViewModeToggle`（3 处调用） | 控件层 | r295/r298 拍板的裸图标 | ✅ 刻意不用玻璃（见 7.3） |
| `IosLiquidGlass`（色散+菲涅尔） | — | **0 调用** | ❌ 闲置 |
| `BatchActionBar` | 控件层 | 0.95 实色渐变底（r409 拍板刻意实底） | ❌ 撞 N8，但与既有拍板冲突，动前先问 |
| 查看器浮层 | 浮层 | 纯黑渐变遮罩，非 clear + 35% 暗化 | ❌ 撞 N2 |
| 无障碍 / 滚动边缘 / lensing / 自适应明暗 | — | 全仓无适配代码 | ❌ 未做 |

### 7.3 Q3 撤销决定（硬性，护栏钉死）

`ViewModeToggle` 全仓仅 **3 处调用**（`CollectionScreen:587`、`AlbumViewScreen:979`、`RecycleBinScreen:1114`），共用 `MediaBrowser.kt` 同一实现；`CollectionScreen` 又被 NAS 三清单与隔离区共用 ⇒ **各浏览页彼此本来就一致，不存在跨页不一致**。它与首页底部 `ModeToggle`（「卡片/图库」主模式大胶囊）是**两个不同层级、不同功能的控件**。按 N11「玻璃克制使用、只给最重要的功能元素」，主模式胶囊用玻璃 + 顶栏次要切换用裸图标**恰好合规**。
⇒ 用户 2026-11-12 21:0x 复核后**撤销**原选的「7 页接真 backdrop 玻璃」。`Ios27GlassMaterialTest` 第 4 条断言禁止把 `BackdropGlassSurface` / `recordBackdrop` 加回 `MediaBrowser.kt`。

### 7.4 r451 落地 / 未做

- ✅ **N3**：`BackdropGlassSurface` 模糊 20→**26dp**（>28dp 会读成磨砂塑料）。
- ✅ **N4**：新增 `darkEdgeColor` / `darkEdgeWidth` 暗化边缘（画在较宽外圈），内侧再压一道更亮 specular 亮边；`highlightBrush` 上缘亮度随强度走。
- ✅ **N5**：新增 `AppPreferences.liquidGlassIntensity`(0..100，默认 50) + `LocalLiquidGlassIntensity` / `LocalGlassIntensityChange` + `TabulaTheme` provide + 实验室页复用 `StyledSlider`。分段映射保证默认档 tint 仍是 r450 验收过的 0.08/0.10，右端 0.34 = fully tinted。
- ✅ **功能 bug**：`ModeToggle` 真玻璃此前**不读** `LocalLiquidGlassEnabled`，关掉总闸仍是真玻璃 ⇒ 已接进 `useRealBackdrop`。
- ✅ **真机**：浅/深各一轮，滑块 UI、暗色轮廓边、磨砂透出照片、文字清晰度、FATAL/ANR 0、夜色还原均通过（详 HANDOFF 文首 r451）。
- ⏳ **未做**：N6 无 opt-out（保留总闸是有意取舍，Android 复刻不必照搬系统强制策略）、N7 无障碍三项、N8 滚动边缘效果、N2 clear+35% 暗化、lensing 边缘折射、小玻璃随内容翻明暗、真玻璃铺到其它控件层、`IosLiquidGlass` 启用、滑块 0/100 极值观感与滚动帧率。
