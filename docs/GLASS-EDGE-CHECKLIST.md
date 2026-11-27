# 液态玻璃「收边」清单（r765 盘点 · r766 收批次 1 · 2026-11-24）

> 性质：**盘点 + 待办编号**；r766 已按 §7 拍板做完**批次 1（G-01/G-02/G-03 数值部分）**，出货 593 / 0.61.5；r769 出了 **G-06 圆角同心策略表**（只出表、未动代码，见 §4 G-06）。其余批次（G-04 投影【已弃】/ G-07 滚动边缘 / G-08 兜底一致 / G-05 / G-09）**仍未动**。基线之外的观感项待真机验。
> ⚠️ 当时（r765 盘点）基线 `592 / 0.61.4-liangqing`、HEAD 见 `git log -1`、GATE 1410/0/0/8 —— 这些是**盘点时的快照**，现状看 `docs/HANDOFF.md` 文首。
> 用途：把「玻璃面板和背后内容/屏幕边界相接处的最后一道处理」一次性列清楚，下一轮照编号挑批次做。
> 相关文档：`docs/GLASS-TUNING-CHEATSHEET.md`（参数现值）、`docs/GLASS-HIG-GAP-2026-11-12.md`（规范差距 G1–G7）、`docs/HIG-AUDIT-2026-11-13.md`（G4 滚动边缘 / G6 玻璃残留）。

---

## 0. 「收边」的六个维度

玻璃的边界不是一条线，是六件事叠出来的，改任何一件都会被肉眼读成「边不一样」：

1. **暗化边缘（dark edge）** —— iOS 27 N4 的 `darkened edge`，画在较宽外圈，负责把玻璃和背后内容分开。
2. **specular 亮边（bright edge）** —— 压在暗边内侧的一道更亮细线。
3. **额外描边 / hairline** —— 调用方自己在玻璃外面再 `border()` 一圈（容易和上面两条叠成三重线）。
4. **圆角 / 形状** —— 12 / 14 / 22 / 100dp / Rectangle；是否与设备圆角同心（HIG G5）。
5. **阴影** —— 决定「悬浮」还是「贴在内容上」。
6. **滚动边缘（N8）与溢出裁剪** —— 内容滚到玻璃下方时怎么渐隐；玻璃自身是否 clip 干净。

---

## 1. 真玻璃（真 backdrop）8 个调用点 · 现状

token 统一来自 `glassDockTokens()`（`app/src/main/java/com/tabula/v3/ui/components/GlassIntensityMapping.kt:92`）：`brightEdgeAlpha` / `darkEdgeAlpha` / `tintAlpha` / `highlightTopAlpha` / `legibilityAlpha`，全部随实验室「玻璃强度」滑块联动。
真玻璃实现：`app/src/main/java/com/tabula/v3/ui/components/liquidglass/BackdropGlassSurface.kt:68`（暗边 `:276`、亮边同一 `Box` 内第二条 `.border`）。

| # | 位置 | 文件:行 | 圆角/形状 | 亮边 | 暗边 | 额外描边 | 阴影 |
|---|---|---|---|---|---|---|---|
| 1 | 顶栏 4 个圆图标 `ActionIconButton` | `components/TopBar.kt:406` | 12dp | 深 白70% / 0.8dp；**浅 黑6% / 0.5dp** | 深 黑22% / 1.8dp；**浅 黑5% / 1.0dp** | **有**：外层 1dp hairline（浅 黑8%，深 `Transparent`），见 `:395` | 无 |
| 2 | `ModeToggle`（卡片 / 图库） | `components/ModeToggle.kt:235` | 100dp | 白 `brightEdgeAlpha` / 0.8dp | 黑 `darkEdgeAlpha` / **1.2dp**（r689 收窄） | 无 | **有** 6/12dp（`:136`） |
| 3 | `FilterDock`（底部筛选） | `components/FilterDockSheet.kt:248` | 100dp | 白 `brightEdgeAlpha` / 0.8dp | 黑 `darkEdgeAlpha` / **1.8dp** | 无 | **有** 6/12dp（`:254`） |
| 4 | `FixedTagBar` 标签 chip | `components/FixedTagBar.kt:198` | 14dp | 白 `brightEdgeAlpha` / 0.8dp | 黑 `darkEdgeAlpha` / 1.8dp | 无 | 无 |
| 5 | `AlbumDropTarget` 拖选 chip（未选中） | `components/AlbumDropTarget.kt:280` | 14dp | 白 `brightEdgeAlpha` / 0.8dp | 黑 `darkEdgeAlpha` / 1.8dp | 无 | 无（选中态走实色反底，不玻璃） |
| 6 | 图库顶栏（牌堆图集区） | `screens/DeckGalleryGrid.kt:685` | **RectangleShape（全宽）** | 白 `brightEdgeAlpha` / 0.8dp | 黑 `darkEdgeAlpha` / 1.8dp | 无（底边没有 divider） | 无 |
| 7 | 查看器页码条 | `components/SwipeableViewerOverlay.kt:806` | RectangleShape | **Transparent** | **0dp** | 无 | 无 |
| 8 | 查看器提示胶囊 | `components/SwipeableViewerOverlay.kt:981` | 22dp | **Transparent** | **0dp** | 无 | 无 |

补充事实：
- 亮边默认 `borderWidth = 0.8dp`、暗边默认 `darkEdgeWidth = 1.8dp`（`BackdropGlassSurface.kt:104-111`），所以**只有显式传值的地方才偏离默认**。
- #7/#8 是 r473b 的 `clear` 语义：`blur 12dp + 黑 35% 暗化`（N10 的唯一官方数字），刻意不要边。
- #2 的 `adaptiveTint = true`（N11 小玻璃随内容翻明暗），#1/#3–#6 未开。

---

## 2. 手写兜底分支 = 同一控件的第二套收边

无采样层 / 总闸关 / Android < 13 时，上面前 6 处换实现，**边完全不对应**（手写分支没有「暗边」这个概念）：

| 兜底实现 | 文件 | 收边方式 |
|---|---|---|
| `PhysicalLiquidGlassBox` | `components/PhysicalLiquidGlass.kt:672` | 七层里的 **rim 白 0.5/0.2/0.08/0.24 + 色散 7%/6%** |
| `AdaptiveGlass` | `components/Glassmorphism.kt:195` | `borderBrush` + `borderWidth 1dp` + noise |
| `lqGlassChip` | `components/GlassControls.kt:37` | 1dp 白边 0.48（浅）/ 0.26（深） |
| `lqContentCardSurface`（内容层，非玻璃） | `components/GlassGroupCard.kt:58` | 实色 `lqCardColor` + 1dp 描边（浅黑 3% / 深白 6%），**明确不要阴影与高光** |

调用点（手写分支）：`TopBar.kt:434`、`ModeToggle.kt:256`、`FilterDockSheet.kt:297`、`FixedTagBar.kt:297`、`AlbumDropTarget.kt:337`、`GlassBottomSheet.kt:114/:272`、`AlbumDialogs.kt:247`、`AlbumChips.kt:147/:201`、`RecycleBinScreen.kt:1205`、`SettingsScreen.kt:2525/:2614`。

---

## 3. 已定案，别当收边问题动

- **内容层不做玻璃**（r446/r447 按 HIG R2）：设置分组、统计卡片走 `lqContentCardSurface`，阴影与亮线是**被明确删掉的**，不要加回来。
- **确认框 / 弹层不接七层玻璃**（r400 拍板），`lqSheetColor` 实底属 regular 语义。
- **`BatchActionBar` 刻意实底**（r409）。
- **`ViewModeToggle` 刻意裸图标**（r451 §7.3，`Ios27GlassMaterialTest` 第 4 条禁止把 backdrop 加回 `MediaBrowser.kt`）。

---

## 4. 缺口清单（按编号挑活）

每条格式：**现象 → 证据 → 影响 → 怎么验 → 风险**。

### G-01 暗边四档并存（0 / 1.0 / 1.2 / 1.8）
- 证据：见 §1 表格暗边列；#2 = 1.2（r689 用户实锤「明显边框」后收窄），#3 = 1.8。
- 影响：同族两枚底部胶囊（`ModeToggle` 与 `FilterDock`）在深色下暗边强度不同，并排看得出。
- 验：浅/深各一张同屏截图（首页底胶囊 vs 任一浏览页底胶囊）。
- 风险：低（数值）；护栏 `GlassDockConsistencyTest` 读 token，改调用点数值要注意它钉的字符串。

### G-02 亮边两套语言 + 两档宽度
- 证据：#1 浅色用**黑 6% / 0.5dp**，其余用**白 `brightEdgeAlpha` / 0.8dp**。
- 影响：浅色主题下顶栏图标是「暗亮边」，其它玻璃是「白亮边」，同一屏读成两种材质。
- 验：浅色下同屏截图（顶栏 + 底部胶囊）。
- 风险：低；但顶栏是 44dp 小件、白亮边在近白底上会消失（这可能就是当初改黑的原因）⇒ 动手前先拍板。

### G-03 顶栏浅色三重描边叠加
- 证据：#1 外层 hairline 1dp（浅 黑8%）+ 暗边（浅 黑5% / 1.0dp）+ 亮边（浅 黑6% / 0.5dp）。
- 影响：同一圈上三层半透明黑叠在一起，总 alpha 明显高于其它玻璃，**待核是否读成「画了一个框」**。
- 验：浅色、液态玻璃开、顶栏压在亮图上的一张截图（放大看边缘）。
- 风险：低–中（需要真机观感判定，模拟器可先看）。

### G-04 阴影只有 2/8
- 证据：#2/#3 有 6/12dp；#4/#5 chip、#8 提示胶囊无投影；#6 顶栏是贴边铺底（可豁免）。
- 影响：悬浮层级读不出来 —— chip 与提示胶囊看着像「贴在卡片上」而非「浮在上面」。
- 验：深色牌堆里标签条 / 归类 chip / 查看器提示胶囊各一张。
- 风险：中（投影会吃到性能与「脏边」风险，r437 有过阴影晕成灰框的事故）。

### G-05 查看器两处完全不收边
- 证据：#7/#8 `borderColor = Transparent`、`darkEdgeWidth = 0dp`。
- 影响：clear 语义下是有意的；但 22dp 提示胶囊在**亮图/白底内容**上没有任何边，边界靠黑 35% 暗化独自承担，**待核是否「飘」**。
- 验：在白底截图/白纸上打开查看器，看提示胶囊轮廓。
- 风险：低（加一条极淡边即可，但要先看现状是否真的有问题）。

### G-06 圆角五档、无同心策略（HIG G5 旧账）
- 证据：12dp（顶栏图标）/ 14dp（chip）/ 22dp（提示胶囊）/ 100dp（两枚底部胶囊）/ RectangleShape（顶栏、页码条）。
- 影响：与设备圆角没有 concentric 关系；大件（底胶囊）与小件（chip）圆角语义不同但没有规则。
- 验：不需要截图，先出策略表。
- 风险：中（改圆角会连带改 padding/命中区，需真机目视）。

#### G-06 策略表（r769 出，未动代码）

关键发现：**这五档里 3 档其实是同一个语义「胶囊 = 半高」的不同写法**，另有 1 档「圆角方」、1 档「全宽贴边」，语义并不冲突，缺的是把它们命名成规则而非魔法数。实测/推算尺寸与语义：

| # | 组件 | 尺寸(实/推算) | 现圆角 | 语义 | 结论 |
|---|---|---|---|---|---|
| 1 | 顶栏圆图标 `ActionIconButton` | 44dp 方形 | `12dp` | **圆角方**（r=12 有意小于半高 22，留方感） | 保留独立档 `IconButton`；内 icon 24dp 是矢量非圆角矩形 ⇒ **不适用同心** |
| 2 | 底部胶囊 `ModeToggle`/`FilterDock` | 高≈44 / ≈36dp | `100dp`（哨兵=半高） | **胶囊** | 改 `Pill`（=CircleShape，半径钳到半高，**像素不变**）；内 thumb 也是 Pill ⇒ 天然同心 |
| 3 | 查看器提示胶囊 | 高≈44dp | `22dp` | **胶囊**（22≈半高） | 改 `Pill`；**需真机量高度**确认 22 恰为半高（若 43/45dp 会有 ±1dp 差） |
| 4 | 标签 chip / 拖选 chip | 高≈31dp（Caption 13sp + 竖 7dp×2） | `14dp` | **近胶囊圆角矩形**（14 < 半高≈15.5） | **待拍板**：保留 14dp（当前观感）还是改 `Pill`（+1.5dp 更胶囊） |
| 5 | 图库顶栏 / 页码条 | 全宽 | `Rectangle` | **全宽贴边** | 保持 `FullBleed`；贴屏幕边不做圆角 |
| 6 | 查看器图片 | 动态 | `displayCornerRadius`（lerp→0） | **内容圆角** | 保持；与缩放归位联动，不参与同心 |

**同心规则（HIG G5）**：嵌套圆角矩形（内元素从外容器内缩 `inset`）时 `innerRadius = max(0, outerRadius − inset)`。
当前**唯一嵌套**是 `ModeToggle` 的 thumb-in-capsule（两者都 Pill，天然满足）。若将来 chip 内嵌圆角缩略图，应走 `concentric(chipR, inset)`。

**建议 token（落地时新增，未改）**：
```kotlin
object GlassShape {
    val Pill = CircleShape                        // 胶囊：半径钳到半高
    val IconButton = RoundedCornerShape(12.dp)    // 44dp 圆角方（有意留方感）
    val FullBleed = RectangleShape                // 全宽贴边条
    fun concentric(outer: Dp, inset: Dp): Dp = (outer - inset).coerceAtLeast(0.dp)
}
```

**待拍板（4 件，落地前定）**：① 胶囊 #2 直接改 `Pill`（像素不变，推荐）；② 提示胶囊 #3 改 `Pill`（需真机量高度确认零差）；③ chip #4 保留 14dp（推荐）还是改 Pill；④ 顶栏 #1 保留 12dp 独立档（推荐）。**风险**：改圆角会连带 padding/命中区，落地后必须真机浅/深各看一遍。

### G-07 无滚动边缘效果（N8 / HIG G4） —— **用户拍板（r817）：不做，记账**

> r817（2026-11-25 11:5x，用户：「按你推荐的来」）：**选 A —— 不做**。理由是我们已经量过的事实：
> ① 廉价近似（顶栏下加一条渐变）在本实现下**看不出效果**（r805 实测撤回）；
> ② 真做要按滚动偏移给内容层做 `graphicsLayer` alpha mask，涉及每个列表页，成本不小而收益不确定；
> ③ 现在的玻璃已经在采样并模糊穿过顶栏的内容，"边缘已被处理过"，再加渐隐属锦上添花。
> **状态：结案（不做）。** 如果以后有设计稿明确要 iOS 那种 scroll edge，再按 mask 方案重开。

### G-07 原始记录（r805 试过一版，撤回）

> r805（2026-11-25 07:5x）：在 `DeckGalleryGrid` 顶栏正下方插了一条 14dp「背景色 55% → 透明」的竖向渐变
> （不用 Canvas，只用一道 Brush）。装机后**看不出来**：
> - 该页内容静止时**既没滚到栏下**（grid 起点在栏下方 8dp），渐隐条落在空白区；
> - 滚动时若顶栏是**实底**（玻璃关/浅色），条带落在内容之上但顶栏本身不透明 ⇒ 视觉上无差别；
> - 玻璃态下内容本来就被 blur 采样，再加一道底色渐隐只是把同一段内容**压两遍**。
>
> ⇒ **撤回**（未出货）。结论：这道效果不能用"加一条渐变"近似 —— 要么做真正的
> `graphicsLayer` alpha mask（按滚动偏移把内容顶部若干像素渐隐），要么等有设计定稿再动。
> 现成实现里没有任何 scroll-edge 代码，属真·新形态，成本不在"加一条"，在"每屏都要按滚动量联动"。

### G-07 原文（r765 盘点，保留）
- 证据：全仓无 scroll edge 相关代码；玻璃顶栏下方内容直接「穿过」。
- 影响：收边停在一条线，iOS 27 的「内容滚到玻璃下方时渐隐/扩散」缺失。
- 验：滚动图库宫格到顶栏下方，录屏看过渡。
- 风险：中（Canvas 可近似，但属新形态，设计先行）。

### G-08 开关玻璃就换一套边（手写 vs 真玻璃） —— **r802 实测：底部胶囊不成问题**

> r802（2026-11-25 07:2x，真机 小米 14 / 1200×2670 / 深色）：
> 同一页（牌堆首页）先开后关 `liquid_glass_lab_enabled`，各截一张，量「卡片/图库」胶囊的**左边缘亮度剖面**：
> - 开玻璃：x=348→112、x=360-361→**127（亮边峰）**、x≥362→99（填充）
> - 关玻璃：x=348→118、x=360-361→**135（亮边峰）**、x≥362→108（填充）
>
> 结论：**亮边峰位置完全相同、结构一致**，只有填充差 ~9 级亮度（玻璃透明度带来的）。
> 也就是说 `ModeToggle` 的手写兜底与真玻璃**是同一套边语言**，不存在"换一套边"的跳变。
> **判定：ModeToggle 这一处不改。**

**r816（2026-11-25 11:4x，主手机 639 / 浅色 / 牌堆「固定标签」模式）—— chip 也对拍完了**：
临时把 `tag_selection_mode` 切成 `FIXED_TAP`（避免在真实图库上做滑动归类），只截图不点标签：
| 采样点（左缘，y=2245） | 玻璃开 | 玻璃关 |
|---|---|---|
| 「+ 新建」| 249 → **219** → 249 | 243 → **235** → 252 |
| 「Screenshots」| 249 → **219** → 229 | 243 → **237** → 252 |
两态在**同一横向位置都有暗边下陷**（差值 −8 ~ −30），只是开玻璃时整体压暗一档。
⇒ **chip 这一处同样判定不改**。`AdaptiveGlass` / `lqContentCardSurface` 未单独对拍，后者属内容层（§3 不做玻璃）。
**复原**：`tag_selection_mode=SWIPE_AUTO`、`liquid_glass_lab_enabled=true` 已写回并核对。

### G-08 原文（r765 盘点，保留）
- 证据：§2 —— 手写分支没有暗边，靠 rim/色散/1dp 白边。
- 影响：实验室关掉玻璃、或设备不支持模糊时，**同一个控件收边跳变**（这轮还没人专门看过）。
- 验：同一页开/关液态玻璃各一张截图对照。
- 风险：低（只是观感一致性），但改动面广（4 个兜底组件）。

### G-09 底部两件玻璃的间距无共享 token
- 证据：`FilterDock` 用 `navigationBarsPadding + 24dp`；回执胶囊用 `UndoSnackbarAnchor.PaddingAboveNavigationBar`（= 74 − 16 内距 = 58dp，r914 起）。**旧写法 `BottomInset = 74.dp` 已删除**——它量的是「离屏幕物理底」，而三键导航/宽屏下被裁带比 74 高，胶囊会整条落进系统栏带。见本文件第 9 节。
- 影响：两个「底部玻璃」离屏幕底的距离不同，切换页面时位置会跳。
- 验：底部胶囊出现回执时同屏截图。
- 风险：低–中（回执锚点被 `UndoSnackbarFeedbackTest` 钉死，改它要动护栏）。

#### G-09 结论（r772）：**判定不做**，不是缺陷

深入读代码后推翻原判断：`74dp` 是 **r511 真机定稿**的「回执胶囊落点」，刻意让回执**浮在筛选 Dock 之上**（Dock 顶 ≈ nav+24+36，回执底 74 ⇒ 留约 14dp 间隙），这是**有意的层次差**，不是「位置跳」。`UndoSnackbar.kt` 注释白纸黑字：「74dp 的来历（r511 真机定稿）… 不要在调用点再写一份位移」，且改它会**同时影响六处**挂载点。统一成「同一个底距 token」反而会把一枚已经调好的悬浮件挪到与 Dock 齐平、压住它。**保持现状**；若将来真要做「统一底距」，必须真机六处同屏对照，属专项。

---

## 5. 现成护栏（动收边前必看）

| 护栏 | 钉的是什么 |
|---|---|
| `GlassDockConsistencyTest` | 两枚底部胶囊都从 `glassDockTokens` 取值 |
| `GlassContrastGuardrailTest` | 浅色玻璃「白上白」三连踩的实色值（含显式 borderColor） |
| `Ios27GlassMaterialTest` | N3/N4/N5 落地 + `MediaBrowser.kt` 不许加回 backdrop |
| `GlassIntensityMappingTest` | 强度滑块 → blur/tint/亮暗边的映射端点 |
| `GlassRefractionTest` | 折射/lensing 分支的开关条件 |
| `ContentCardMaterialTest` | 内容层卡材质（不许回到玻璃语言） |
| `UndoSnackbarFeedbackTest` | 回执胶囊落点唯一来源 |

---

## 6. 建议批次（每批独立可回滚）

1. **批次 1 · 数值对齐（零结构）**：收 G-01 / G-02 / G-03。改 6 处调用点数值，一次浅/深同屏截图即验。产出：一份「暗边/亮边唯一口径」表。
2. **批次 2 · 投影**：收 G-04。先给 chip 与提示胶囊补 2–4dp 弱投影，真机看是否「脏」。
3. **批次 3 · 圆角同心**：收 G-06。先出策略表（不大改布局）。
4. **批次 4 · 滚动边缘**：收 G-07（设计先行，成本中）。
5. **批次 5 · 兜底一致**：收 G-08。把手写分支补上「暗边」概念或反向让真玻璃对齐手写观感。
6. **G-05 / G-09** 视真机观感另议。

---

## 7. 待用户拍板（三件，建议默认值只是建议）

> **r766 已拍板（2026-11-24）**：用户三件全选 **A 推荐项** —— ① 暗边 **1.2dp** ②浅色亮边 **白 brightEdgeAlpha** ③ **不加投影**。批次 1（G-01/G-02/G-03）已落地出货 593；③ 的「不加投影」意味着 **G-04 本轮不做**。下面表格保留原选项作历史。

| # | 问题 | 选项 | 影响面 |
|---|---|---|---|
| ① | 暗边宽度统一到哪档？ | A 1.2dp（r689 真机验证过「不读成框」）/ B 1.8dp（当前多数） | 6 处 |
| ② | 浅色亮边用白还是黑？ | A 白 `brightEdgeAlpha`（多数，统一）/ B 黑 6%（顶栏现状，近白底上更可见） | 1 vs 6 处 |
| ③ | chip / 提示胶囊要不要投影？ | A 不加（现状）/ B 加 2–4dp 弱投影 | 3 处 |

> 三件事都定之前不要开批次 1：它们互相耦合（例如暗边统一到 1.2 后，阴影是否还需要会被重新判断）。

---

## 8. 真机复验清单（做完任一批次都要过一遍）

- 浅色：首页（ModeToggle）、图库顶栏压亮图、任一浏览页底胶囊、牌堆标签条 + 归类 chip、查看器提示胶囊。
- 深色：同上五处。
- 开/关液态玻璃各一次（验 G-08 的跳变）。
- 强度滑块 0 / 50 / 100 各截一张（验 token 联动没有把边压没）。
- 记录：FATAL/ANR 数、滚动是否掉帧（玻璃模糊 + 新增投影叠加时的风险点）。

## 9. a11y 塌陷的判定与验收（r914 补）

### 现象
贴屏幕底缘的交互元素，在 `uiautomator dump` 里读到 `[0,0][0,0]` —— **读屏点不到、按 bounds 的自动化也点不到**，但肉眼完全看不出来。

### 根因
a11y 根节点的高度取 `appBounds`（已扣掉系统栏），但位置从 0 起算（没扣状态栏偏移）。
所以**根底边离屏幕物理底 = 状态栏 + 导航栏**，这段高度对 a11y 不可见。

### ⚠️ 验收铁律：不能用固定 dp 数反推

**被裁带不是常量**，同一台设备同一密度下会变：

| 场景（S10e / density 240） | a11y 根底 | 被裁带 |
|---|---|---|
| 查看器里 | 2141 | **139px = 92.7dp** |
| 同一包的普通页面 | 2092 | **188px = 125dp** |

差 49px。原因是 nav inset 随页面状态变（手势 / 三键 / 全屏浮层各不同）。

⇒ **判断「塌没塌」只看 a11y bounds 是否 `[0,0][0,0]`，不要用「状态栏多少 dp」去推算应该抬多少。**
r914 就栽过：按「720dp 状态栏 77dp」推出应该抬 104px，实测只抬 56px，一度以为代码错了 —— 实际 56px 是**对的**（按真实带高 92.7dp 算，刚好多留 8dp）。

### 唯一可靠的 token：`LqResponsive.bottomDockBottomPadding()`

它的本质不是"查一个已知高度"，而是**和被裁带读同一个源**：

```
token      = max(24dp, ViewCompat.getRootWindowInsets(view).statusBars().top + 8dp)
被裁带     = 同一份 insets 的 statusBars().top + navigationBars().bottom
```

所以带高怎么变它都同步，**任何 inset 组合下恒定留 8dp 余量**。这就是它比任何写死的 dp 数都可靠的原因。

`maxOf(24dp, ...)` 那层兜底还有第二个作用：**兼容不报 nav inset 的 ROM**（实测 MIUI 手势导航返回 0，公式退化成 24+44+6=74dp，与旧版一致，不会把胶囊压到底）。

### 已知还留着的塌陷点
- `BatchActionBar`：`nav + token`，宽屏抬 75dp 后渐变跟着铺到屏底（`background` 在 `padding` 之前），不会露实心带；但白字压在亮照片上对比度会降，待真机目视。
- `MediaInfoSheet`：根部**完全没有** `navigationBarsPadding`，sheet 底边压到物理屏底。加 padding 会改手机视觉（现在是延伸到导航栏后），未动。
