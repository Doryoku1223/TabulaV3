# 牌堆页手势核心区（真机回归按表打勾）

> 用途：改 `DeckScreen.kt` / `CardStack.kt` 之后，**真机滑一轮**时按这张表逐条核对。
> 机器门禁测不出手感 —— 合成手势与真手指差很远，而这里坏掉用户第一眼就看得见。
>
> 数据来源：r922 的 `DeckScreen.kt` 结构测绘（2463 行）。行号是**当时**的，改动后会漂，
> 以「锚点符号」为准、行号只作参考。

## 0. 先纠正一个直觉

**`DeckScreen.kt` 里 `pointerInput` / `detectDragGestures` / `Animatable` / `awaitEachGesture` 出现次数是 0。**

拖拽本体不在这个文件里 —— 在 `ui/components/CardStack.kt` 的 `SwipeableCardStackContent`（约 1441 行）。
`DeckScreen.kt` 是 **宿主 + 回调接线 + 结果落地**。

所以：
- 改 `CardStack.kt` ⇒ 验**手感**（跟手度、回弹、甩卡判据）
- 改 `DeckScreen.kt` ⇒ 验**结果**（滑完 index 动不动、删了撤销回不回来、分类后卡片还在不在）

两者坏掉的表现完全不同，别混淆。

## 1. 真机回归表（`DeckScreen.kt`）

| # | 锚点 | 是什么 | 坏了的表现 |
|---|---|---|---|
| 1 | `AnimatedContent(` 状态机（六分支：nas / loading / empty / scope_empty / completed / browsing） | 两个牌堆挂载点：`NasDeckScreen(` 与 `DeckContent(`。`DeckContent` 收 30+ 个回调（`onIndexChange` / `onRemove` / `onSwipeClassifyToAlbum` / `onClassifyModeChange` / `onShowAlbumSelectionSheet`）。附近的 `graphicsLayer` 做"卡片被推开"（translationX −30%、scale 0.95、渐隐），耦合 `slideProgress` | **滑完 index 不动** / 归了类卡片还在 / 卡片↔图库切换时错位闪烁 |
| 2 | `slideProgress by animateFloatAsState` + 两个 `rememberGraphicsLayer` | 280ms 推入推出；卡片区/图集区各录一张 backdrop 给液态玻璃折射 | 切换卡顿 / **底部胶囊折射错背景** |
| 3 | `fun removeFromViewer(` | 上滑删除的**延迟提交**：`isDeletePending` → 撤销条 3s → 才 `onRemove`；批空 → 完成页 | **删了撤销不回来** / 最后一张删完停在黑屏或空态 |
| 4 | `SwipeableViewerOverlay(` | 大图左右翻页 / 上滑删除 / 下滑归类 | **大图翻页不同步牌堆** / 删完照片还在 |
| 5 | `UndoSnackbarBottom(` 的 `onUndo` / `onDismiss` | 删除撤销、归档撤销、超时确认 | **撤销把照片插错位置** / 归档撤销丢图 |

## 2. 已验证与未验证

- **r922（纯搬移 3 处纯函数，落点 L389–394 / L510–525 / L1999–2004）**：
  diff 可证**全部落在上表 5 段之外**，故未做真机回归，判定零风险。
- **r927（侧位卡合并 + 引擎拆文件，出货 739）：模拟器 `tdashcam_phone` 上五段锚点逐条走过**
  （左滑 15→14 / 上滑删除+1.4s 点 Undo 回到原位 / 点卡进大图 2→3 / Cards↔Albums 切页），
  并与 master 738 包做过同序列 A/B（结果一致）。证据 `.shots/r927_*.png`。
  **仍差真手指手感（跟手度/回弹）** —— 拿到真机值得再滑一轮。
- **r928（模拟器补充）：720dp 档 + 大字号 1.5 档均已跑过**
  - 720dp（`wm density 240`）：左滑换卡（60.15 → 63.06 KB、侧位卡换色）、点卡进大图 `2 / 15`，顶栏与页码条不压状态栏。
  - 大字号 1.5：左滑换卡、上滑删除 + 回执完整。**发现缺陷（未修）**：底部 `Cards / Albums` 的 `Albums` 折行、指示胶囊压字。
  - 手机独有牌堆下滑归类：图集条弹出、松手落在 Camera 上出「Added to Camera ＋ Undo」，系统随后确认 2 张已复制进图集。
  - 证据 `.shots/r928_*.png`；配置 mock NAS 的步骤与踩坑在 `docs/HANDOFF.md` 的 `## r928` §三。
- **r935（拖拽状态持有者第一刀，出货 747）—— 模拟器可驱动的四段重走了一遍**：
  左滑换卡（`15 → 14 → 13 → 12 → 11`）、点卡进大图（`1 / 15` → 右滑 `2 / 15`）、大图上滑删除、`Cards ↔ Albums` 切页。
  这一刀只换了「拖拽状态放在哪个类里」，`pointerInput` 的三个 `detectDragGestures` 与所有写入时机没动 ⇒ 手感预期不变。
- **r935 没验到的一段**：图集页瓦片的**长按拖拽排序**手势。四种注入都试过：`input draganddrop` 进 `onDragStart`
  后 50ms 自 cancel；分次 `input motionevent` 每次都是新手势；`sendevent` 能触发长按但每个事件 ~0.1s 进程开销，
  第一个 MOVE 落地已过 `onDragStart + 600ms`，于是撞上「长按 1 秒进多选」的定时器 → `pointerInput` 重启 → cancel；
  直接写 `/dev/input/event2` 一串事件被内核拒（`xwrite: Invalid argument`）。**合成不出「按住→拖→松」是真手指粒度差异，不是应用缺陷。**
  落点行为改用临时调试入口（走 `onDragEnd` 同一段代码）验过：顺序当场变、`external caught up` 后交还外部、
  下拉刷新 / 回前台 / 冷启动都不回弹；探针已删（`git diff` 为空）。**真手指排序与手感仍待真机。**
- **r936 回归（归类状态收成持有者，行为零变化）**：下滑归类在模拟器上用 `input swipe` 实测 ——
  默认选中归 `Camera`（34→35）、斜拖改选归 `SummerVacationHawaii2026`（1→2），`15 → 13 left to sort`；
  6s 慢 swipe 中途截屏拍到标签条与高亮（说明选中态在拖动中同步到页面）。**没验到**：拖下去再拖回来的
  「中途退出归类」（`input swipe` 只能单向），以及真手指手感。
- **下一刀若要动上表任一段，必须先真机滑一轮（真机没有就用模拟器，但要在交接文档写清是模拟器）。**

## 3. 为什么这个文件"拆不动"（结构定案，别再试按行数对半切）

- **只有 4 个顶层声明**：import 区 / `DeckScreenParams`（38 参，73 行）/ `DeckScreen`（134 行，纯装配）/ `DeckScreenContent`。
- `DeckScreenContent` 一个 `@Composable` 占 **2135 行 = 87.7%**，剩下的每块都在写 `DeckLocalState` 的 **42 个字段**。
- 与 `MainActivity` 同型（那边 `TabulaApp` 占 79%），结论也同型：**不存在「中等大小 + 低耦合」的块**。
- `config/detekt.yml` 开头已有定案：「`LongMethod`/`LargeClass` = DeckScreen 等巨函数是**已知结构债，定案不做拆分**」。
  r922 那一刀没有推翻这个定案，只是把刀口收在纯函数上。

## 4. 下一刀的候选（都需要设备）

| 候选 | 规模 | 前置条件 |
|---|---|---|
| 把「撤销/归档/删除」的状态迁移收成一个 `DeckActionResult` | ~180 行 | **必须先在真机验过整条撤销链**（上表 #3 #5） |
| 去重两处「撤销插回索引」+ 两处 `cleanupPool`/`deckPool` | 少 | 属**去重重构**（要改调用点），与"纯搬移"冲突，单独一轮 |
