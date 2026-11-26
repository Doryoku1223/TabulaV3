# `CardStack.kt` 再分勘察（r860 前置，纯只读）

> 起因：AUDIT §3.5 第 2 行（P1-02）留了一句「`CardStack.kt` 现在只剩洗牌手势引擎 `SwipeableCardStackContent`（约 1430 行），
> 下一刀要么按 P1-01 抽只读子树、要么按「手势/几何/动画」再分」。本文是这一刀的**开工前勘察**，只读，未改任何代码。
>
> 一句话结论：**「按 手势/几何/动画 再分文件」这条不成立**，理由是状态布局，不是行数。下面给证据与两条可行路线。

## 1. 文件现状（r858 之后）

`app/src/main/java/com/tabula/v3/ui/components/CardStack.kt` = **1710 行**，仅 5 个顶层声明：

| 行 | 声明 | 作用 |
|---|---|---|
| 73 | `internal fun debugCardStackLog` | 日志（r858 从 private 放宽，与 `DrawModeParams.kt` 共用） |
| 82 | `internal enum class SwipeDirection` | 方向枚举（同上，跨文件共用） |
| 102 | `internal class SwipeableParams` | 28 个参数的收容器 |
| 164 | `fun SwipeableCardStack(p: SwipeableParams)` | 公开入口，薄壳 |
| 273 | `private fun SwipeableCardStackContent(p: SwipeableParams)` | **273–1710，1438 行，唯一巨块** |

`DeckCardView.kt`（r857）、`DrawModeParams.kt`（r858）已是独立文件，卡面绘制与摸牌动画都不在这里了。

## 2. 为什么「手势/几何/动画」切不动

`SwipeableCardStackContent` 的内部布局是这样分的：

| 区段 | 行 | 内容 |
|---|---|---|
| A. DRAW 分派 | 277–316 | `DrawModeCardStack(DrawModeParams(...))`，纯转参，40 行 |
| B. 几何与阈值常量 | 318–349 | `screenWidthPx` / `swipeThresholdPx` / `deleteThresholdPx` / `classifyThresholdPx` / `tagSwitchDistance*` … |
| C. **状态集中区** | 350–470 | **43 个 `remember` / `by remember`**（拖拽 Animatable×5、手势锁、三个 haptic 标志、归类模式 6 个、2D 选择节流 4 个、Genie/删除两套 Bitmap 预加载 8 个、breathScale、过渡、两处 bounds …） |
| D. 预加载与查看器联动 | 426–480 | `PreloadingManager` + `LaunchedEffect(p.currentIndex, …)` + `LaunchedEffect(p.viewerOpen)` |
| E. **手势/动画逻辑** | 480–1122 | 归类模式进出、2D 标签选择、haptic 触发、各种 `scope.launch { animateTo }`、genie 预加载 —— **约 640 行，读写 C 里的 43 个状态** |
| F. 渲染 Box | 1123–1710 | 见下 |

渲染区（F）内部：

| 子块 | 行 | 行数 | 可抽性 |
|---|---|---|---|
| 底层卡 Prev | 1134–1172 | 39 | 只读 `prevItem` + `dragOffset*` 值 ⇒ 可抽 |
| 中层卡 Next | 1175–1213 | 39 | 同上 ⇒ 可抽 |
| 顶层卡 Current | 1215–1687 | 473 | `key(currentItem.key){ DeckCardView(... pointerInput{ detectTapGestures } ... pointerInput{ detectDragGestures } }` —— **`detectDragGestures` 1298–1680 约 380 行手势体写的就是 C 里的状态** |
| 固定标签 Genie 触发 | 1688–1707 | 20 | `LaunchedEffect(p.fixedTagTriggerIndex)` |
| Genie 覆盖层 | 1708–1710+ | — | 读 genie 相关状态 |

**关键事实**：函数体里「几何」（B）是 30 行常量、「动画」（E 的 `animateTo`）与「手势」（顶层卡的 `detectDragGestures`）**分散在函数两端，
且都直接写同一批 43 个状态**。按这三个词切文件 ⇒ 任何一部分搬出去都要么重写这些状态，要么把它们作为参数一个个穿透（43 个参数），
两者都不是"纯搬移"。这就是 r851/r852 反复强调的那件事的另一面：**先建依赖表**，而这张表在这里是"全员依赖全员"。

## 3. 两条可行路线（都不建议现在做）

### 路线 A：抽 `SwipeSessionState` holder（属重构，非搬移）

把 C 的 43 个状态收进 `class SwipeSessionState`（`remember { SwipeSessionState(...) }`），
E/F 改为读写 holder。之后才可能按区段切文件。
- 收益：行数与 dex 都能真降（可能是 188 → 200+ 那种级别，方向对）。
- 风险：**高**。r735 / r736 两次在手势区炸过；`by remember` 改 holder 字段会改变重组语义（`mutableStateOf` 委托 vs 普通字段）。
- 前提：必须有一套手势回归（快速 flick / 慢拖回弹 / 归类模式 2D 选择 / 上滑删除 / Genie 动画），
  逐像素比对**只在静止态有效**，动效必须靠录屏或人工看。
- 判定：**当前不值得**。最高 dex 204 / 红线 255，余量 51；AUDIT 原话就是"别为压数牺牲可读性"。

### 路线 B：只抽 Prev/Next 两层卡（真只读，收益极小）

抽 `private fun DeckCardBackLayers(prevItem, nextItem, hasPrev, hasNext, dragOffsetX, dragOffsetY, cardScale, …)`。
- 行数：-78 行。
- dex：按 r858 空态（36 行、11 参数，降 3）的比例，预计 **降 0–3**。
- 判定：**不建议为行数做**；若哪天顺手，可做，但别单独开一轮。

## 4. 如果仍要搬：必查的 4 处测试锚点

| 测试 | 行 | 锚的字符串 / 路径 |
|---|---|---|
| `DeckAccessibilityTest.kt` | 18 | `private val card = "com/tabula/v3/ui/components/CardStack.kt"`，断言 `semantics(mergeDescendants)` + 5 个 `CustomAccessibilityAction`（r831，位于手势区内，约 1396） |
| `ImmutableCollectionParamsTest.kt` | 262 | `CardStack.kt` 里 `items: ImmutableList<DeckItem>`（在 `SwipeableParams`，不搬） |
| `VideoPlaybackMigrationTest.kt` | 101 | `CardStack.kt` 里 `LaunchedEffect(p.viewerOpen)`（477 行） |
| `MediaBadgeUnificationTest.kt` | 35 | 注释指向搬移历史，r857 后断言的已是 `DeckCardView.kt` |

搬移时按 r851 的先例改走 `mergedSource("CardStack.kt", "<新文件>.kt")`，**不要逐个改读取路径**——否则下一刀又得再改一次。

## 5. 顺带核实的两件事

1. `LqResponsiveTest` 的 `every screen file is classified` **只枚举 `*Screen.kt`**（`CardStack.kt` / `DeckCardView.kt` / `DrawModeParams.kt` 都不在范围）
   ⇒ 拆出的新文件只要不叫 `*Screen.kt`，不需要登记宽屏分类。**这点和设置页拆分（r851/r852）不同**，别照搬那套工序。
2. detekt 两条文件名规则的差别（r858 踩过）：`Filename` = 与**其中一个**顶层声明同名；`MatchingDeclarationName` = 与**唯一的类/对象**同名。
   拆出的新文件若只含一个类，按类名起；若只含函数，则函数名即可。

## 6. 给下一轮的建议

- **不要**把这一刀当"下一轮起点"。AUDIT §3.5 真正的剩余只有 P0-03（要真实 NAS + 用户在场）和 P1-04（高风险，需样本集）。
- 若要找低风险实事，优先 **P2-02 的 flick 统计**（纯验证，模拟器可做 20 次自动 flick + logcat 计数）或
  P2-05 残留（NAS 牌堆 2.0 字号 / 320dp+2.0 组合未扫）。
- 若一定要动 `CardStack.kt`，先只做**路线 B**（Prev/Next 两层卡），当作练手并验证「逐像素零差异」的流程，别一次上 holder。
