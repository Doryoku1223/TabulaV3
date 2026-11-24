# Compose 性能静态审计（r770 · 2026-11-24）

> 方法：`compose-performance-audit` 技能的 Code-First Review。**纯源码静态审查**，未跑 Layout Inspector / Perfetto / Macrobenchmark（当前无设备）。
> 基线：594 / 0.61.7（HEAD r769）。本文只列结论与修法，**不含代码改动**。
> **r771 已按用户拍板全量落地 #1–#5**（出货 596 / 0.61.8，GATE 1415/0/8 绿）：详见各条「状态」。
> 下次有设备时按 §三 用 release 包 + Layout Inspector 复核重组次数。

## 一、结论先说

热路径整体**已经很健康**：图片管线跑 `Dispatchers.Default` + `pipelineFresh` 守卫（`AlbumViewScreen`）；所有 `LazyColumn/Grid/Row` 的 `items` 都带稳定 `key`；`ImageFile` 已于 r599n 标 `@Immutable`；月度索引走 `derivedStateOf`；UI 层没有组合期未 `remember` 的 sort/filter 重活。**不需要推翻重来**。

唯一有实际收益、且低风险的可落地项：**大清单的元素类缺 `@Immutable`**（r599n 只补了 `ImageFile`，同类没跟上），导致长清单的行/瓦片在父层任何重组时**无法跳过**。

## 二、发现（按影响排序）

| # | 级别 | 位置 | 现象 | 证据 | 修法 | 风险 |
|---|---|---|---|---|---|---|
| 1 | **中** | `sync/Backlog.kt` `NasOnlyItem` / `PhoneOnlyItem`、`sync/SizeMismatch.kt` `SizeMismatchItem` | 元素类含 `List<String>` 且**无 `@Immutable`** ⇒ 编译器判 unstable ⇒ 四清单（NAS 独有 / 手机独有 / 大小不同）每一行的 `*Row`/tile 在父层重组时**不能跳过**。清单可达 1800+ 项 | `data class NasOnlyItem(val identity: Identity, val paths: List<String>, …)` 无注解；对照 `ImageFile` 有 `@Immutable` | 给这三个全 `val` 数据类加 `@Immutable`（列表都是 `filter/map/listOf` 产生的只读快照，不被原地 mutate） | 低（`@Immutable` 是承诺；需确认 list 不被原地改——现状是 copy 风格） |
| 2 | 低 | `ui/components/SwipeableViewerOverlay.kt` `SwipeableViewerState` / `RemoteViewerEntry` | `SwipeableViewerState` 持 `List<ViewerItem>`、`RemoteViewerEntry` 持 `Bitmap?`/`Uri?`（Android 类），均判 unstable ⇒ 查看器在父层重组时难跳过 | 均无 `@Immutable` | 可给 `SwipeableViewerState` 加 `@Immutable`；`RemoteViewerEntry` 因含 `Bitmap` 谨慎（Bitmap 可变 → 不作承诺，或只在 State 层承诺） | 中（`Bitmap` 承诺需谨慎，建议只标 State 不标 Entry） |
| 3 | 低 | `ui/screens/AlbumViewScreen.kt:2699` | 「回顶」`Row` 的 `modifier = if (firstVisibleItemIndex > 0) …else Modifier` **在组合期读滚动状态** ⇒ 每次滚动跨项都重组该 header 行（2664 行 2646 是 onClick 内，不算） | 直接读 `gridState/listState.firstVisibleItemIndex` | 包 `val canBackToTop by remember(listState,gridState){ derivedStateOf { … > 0 } }`，只在布尔翻转时重组 | 低 |
| 4 | 提示 | `data/model/Album.kt` `id` 默认值 `UUID.randomUUID()` | 任何不传 id 的构造都拿到随机身份 ⇒ equality/remember 抖动风险（非热点，但属设计坑） | `val id: String = UUID.randomUUID().toString()` | 去掉随机默认值（强制调用方给 id），或确认所有调用点都显式传 id | 低（要查调用点） |
| 5 | 提示 | `CardStack.kt:1902-1912` | `LaunchedEffect` 内先建 key 集合再逐个 `indexOfFirst` ⇒ 最坏 O(n²)，仅在索引变化时触发 | `p.images.map{it.key}.toSet()` + `indexOfFirst` | 改成一次 `p.images.withIndex().associate{ it.value.key to it.index }` | 低（收益小，deck 批量有界） |

## 三、有设备时的复核方法（下次真机）

1. **release 包**（R8 开）跑 Layout Inspector，打开「重组计数」高亮。
2. 重点看：NAS 独有清单滚动、牌堆滑动、相册宫格打开时，单行的重组次数。
3. 修 #1 前后对比：若行重组次数在 `apply` 后不再随父层变化，即兑现。
4. 滚动掉帧用 Perfetto/System Trace 看 frame timeline。

## 四、建议顺序

1. **先做 #1**（元素类 `@Immutable`）：收益最大、改动最小、纯注解、可全量单测 + 编译验证；无需真机即可落地（观感零变化）。
2. #3 顺手做（`derivedStateOf` 包一层）。
3. #2 / #4 / #5 视需要，**#2 的 `Bitmap` 承诺要谨慎**，建议只标 State。

> **r771 已落地 #1–#5**（见文首）。新增护栏 `ModelImmutabilityTest`（3 条，钉死 `@Immutable` 不被删）。

## 五、遗留队列（r772 记，**未做**，需专项轮）

lint 报告里还有 **24 条 `ComposeUnstableCollections`**（「Compose Compiler cannot infer the stability of a parameter if a `Set/List/Map` is used」），分布在 13 个文件：`AlbumViewScreen`(3)、`CardStack`(1)、`CollectionPages`(1)、`CollectionScreen`(2)、`DeckTagModeArea`(3)、`MonthDrilldownPicker`(5)、`NasDeckScreen`(2)、`NasDuplicateGroupsScreen`(3)、`OcrIndexScreen`(1)、`PhotoSearchScreen`(1)、`SettingsRowSpec`(1)、`TopLargeFilesScreen`(1)。

- **性质**：这些都是**函数参数**类型为集合，Compose 判 unstable ⇒ 该 composable 在父层重组时不能跳过。与 #1 同源，但修法不同。
- **为什么不本轮做**：标准修法是引 `org.jetbrains.kotlinx:kotlinx-collections-immutable` 依赖 + 把参数换成 `ImmutableList/Set/Map` + **每个调用方改传 `.toImmutableList()`**。涉及 13 文件 24 签名 + 大量调用点；其中 `CardStack`（牌堆）属「每次动必须装机实测」的高风险区（r449 VerifyError 教训）。**不能趁用户不在盲做**。
- **建议**：作为独立专项轮，先引依赖 → 按文件分批（先非热点：Settings/Month/Utility，后热点：Deck/Collection）→ 每批编译+门禁+真机滚动验。
- 另有 **15 条依赖版本提示**（Compose BOM / lifecycle / AGP）：属升级迁移，风险另计，**不在收边/性能范围**。

## 六、r772 顺手清理（已验证）

- `UseKtx` 4 条已修（`String.toUri()` / `SharedPreferences.edit {}`），lint 警告 43 → 39，`UseKtx` 残留 0。
- 剩余 39 = 24 集合不稳定 + 15 依赖版本（均见 §五，专项处理）。
