# 浏览页一致性对齐 · 方案（2026-11-08 · 方案轮，代码零改动）

> **用户原话（2026-11-08 21:25，逐字）**：
> 「请继续做浏览器对齐。请记一下，这个app的各处的浏览页、详情页、宫格图、列表图等各处，一定要统一，特别是回收站、手机图集、NAS清单里面的。如果做不到统一的地方，要询问我。」
> 「浏览器对齐」按上一轮已拍板的口径理解为**浏览页对齐**（宫格 / 列表那一层），不是全屏看图页。

> **本轮状态**：按 §10 第 8 条 + 用户新规矩，**先出方案 + 效果图 + 提问，代码 / 版本 / APK / 设备零改动**。原因是量出多处「做不到统一」的点，用户明确要求这类必须先问他。
> **基线（当场重量）**：HEAD `0d48e80`、`264 / 0.54.16-liangqing`、GATE **897/0/0/8**、模拟器装 264；**真机不在线（仍 262）**。
> **新规矩已同步四处**：`.workbuddy/skills/liangqing-dev/SKILL.md` 硬规矩、`.workbuddy/memory/MEMORY.md`（新建）、`docs/HANDOFF.md` §10 第 7 条（**覆盖旧口径「真不同就不强统」**）、`.workbuddy/memory/2026-11-08.md`。

---

## 1. 页面清单（用户点名的三个已加粗）

| 页面 | 文件 | 形态 |
|---|---|---|
| **手机图集详情页（基准）** | `app/src/main/java/com/tabula/v3/ui/screens/AlbumViewScreen.kt` | 宫格 + 列表双模式 |
| 系统相册页 | `SystemAlbumViewScreen.kt` | 只有宫格 |
| **回收站** | `RecycleBinScreen.kt` | `LazyVerticalStaggeredGrid` 3 列瀑布流，**只有一种形态** |
| **NAS 四清单 + 隔离区** | `com/liangqing/photos/ui/CollectionScreen.kt` + `CollectionPages.kt` + `MediaBrowser.kt` + `QuarantineScreen.kt` | 宫格 + 列表双模式（共用一份 `CollectionScreen`） |
| 图库主页（相册瓦片） | `CategorizedAlbumsView.kt`、`DeckGalleryGrid.kt` | `LazyColumn` 瓦片，含拖动排序 |
| 重复照片清理 | `DuplicateListScreen.kt` | 两两对比专属 `LazyColumn` |
| 牌堆 | `DeckScreen.kt` / `NasDeckScreen.kt` | 卡片堆叠，本质不是浏览页 |

## 2. 能力矩阵（**2026-11-08 独立审计校正后**，代码事实带行号）

> ⚠️ 初版有 3 处结论性错误（系统相册页误写成有多选/拖选/批量条），已按只读审计逐行核对更正；行号也按 §10 第 16 条当场重量。校正清单见文末 §7。
> 「四清单 + 隔离区」＝ NAS 独有 / 手机独有 / 大小不同 / 隔离区 **共 4 页**，共用一份 `CollectionScreen` + `MediaBrowser`，改一处全覆盖（`MediaBrowser.kt:225-226` 自证）。

| 能力 | 手机图集（基准） | 系统相册 | 回收站 | NAS 四清单 / 隔离区 |
|---|---|---|---|---|
| 宫格 ↔ 列表切换 | ✅ `AlbumViewScreen.kt:840` `ViewModeToggle`（GRID `:1232` / LIST `:1085`） | ❌ 只有 `:296` `LazyVerticalGrid` | ❌ `:341` `LazyVerticalStaggeredGrid` 3 列瀑布流（全库唯一） | ✅ `CollectionScreen.kt:418`（构件定义在 `MediaBrowser.kt:556`） |
| 筛选 Dock | ✅ `:1378` | ✅ `:357` | ❌ 未找到 | ✅ `CollectionScreen.kt:480` |
| 下拉刷新 | ✅ `:1227 PullRefreshGrid` | ✅ `:291` | ❌ 全文件无 `PullRefresh`/`onRefresh` | ✅ `MediaBrowser.kt:227` |
| 多选模式（顶栏计数/全选/批量条） | ✅ `:717-749` + `:1413 BatchActionBar` | ❌ **整条多选链缺失**（无 `isSelectionMode`/`selected`/`BatchActionBar`） | ⚠️ `:886-918` 顶栏**只有取消+计数、无全选**；`:480-489` 批量条 | ✅ `:357-389` + `:535 BatchActionBar` |
| 拖选 | ✅ `StringDragSelectState` `:647-654` + `:1091`/`:1245` | ❌ 未找到 | ✅ `:227-228` + `:346 gridDragHandlerString` | ✅ `MediaBrowser.detectSelectionDrag` `:478-513` + `DragSelectPathState` `:157` |
| 选中圈仅多选出现（r290） | ✅ | ❌ 不适用（无多选态） | ✅ `:717-727` | ✅ `MediaBrowser.kt:461-462` |
| 月度时间轴 `MonthTimelineRail` | ✅ `:1344` | ✅ `:330` | ❌ | ❌（`com.liangqing.photos.ui` 全包无命中） |
| 顶部逐日信息 | ✅ `:561 firstVisibleMillis` + `:801-807`「YYYY年M月D日 · 地点」 | ⚠️ **部分**：`:245-289` 只有月度 + 地点（`:276-285` EXIF GPS），**无逐日** | ❌ | ❌（全包无 `firstVisibleMillis`/`scrollInfoVisible`） |
| 地点 | ✅ `:611-621` `MediaInfoReader.placeNameIfEnabled` | ✅ `:276-285` | ➖ 不适用 | ❌ **无数据来源**（`CollectionEntry` / `BrowserItem` 均无经纬度） |
| 点顶部回最新 / 统计列可点 | ✅ `:773-781`、`:829-838`、`:836` | ⚠️ `:185` 仅「筛选变化回顶」 | ❌ | ❌（`animateScrollToItem(0)` 全包无命中） |
| 多选态 `BackHandler` | ✅ `:691` | ❌ `:135` 仅查看器态 | ✅ `:245` | ❌ 全包无命中 |
| 查看器入口 + opt-in | ✅ `:379-402` 全 opt-in | ✅ `:420-439` 全 opt-in | ✅ `:449-478` + `actions` 槽 `:461` | ⚠️ 四页参差，见 §4.4 |
| 上滑/下滑处置手势 + 提示条 | ✅ | ✅ | ➖ `actions` 槽代替 | 手机独有 ✅，其余 3 页 ❌ |
| 底部 `actions` 槽 | ❌ | ❌ | ✅ `:461` | ❌ |
| 时间分组 | ✅ 天/月/年 | ❌ 未找到 `groupPeriod`/`GalleryGrouping` | ⚠️ `RecycleGrouping.kt:22-48` 按**相册名 + `deletedAt` 删除时间**（语义不同） | ✅ `CollectionScreen.kt:298-335` r189 按 `timeMillis` |
| 深浅主题 token | ⚠️ 各页都是 `if (isDarkTheme)` 硬编码三元式；`LqColor.kt:8-84` **没有背景/卡片/主文字 token** ⇒ 事实一致但未 token 化 | ⚠️ 同 | ⚠️ 同 | ⚠️ 同（`CollectionScreen.kt:290-293`、`MediaBrowser.kt:574`） |

**已统一、别重复做**：查看器组件本身（8 处全 `SwipeableViewerOverlay`）、`BatchActionBar` 外壳（r152）、两套拖选的 r293 回退语义 / 点选 toggle / 点空不退出、选中圈 r290、下拉刷新（4 页）、宫格↔列表（手机图集 + 4 页）、筛选 Dock（手机图集 + 系统相册 + 4 页）。

## 3. 能直接统一的（按改动代价从低到高）

| # | 项 | 改动面 | 代价 / 影响面 |
|---|---|---|---|
| 1 | 多选态 `BackHandler`（退出多选） | `CollectionScreen.kt` 加 `BackHandler(enabled = selectionMode)` | 低；一处改动覆盖 NAS 四清单 + 隔离区，纯 UI |
| 2 | 点顶部回最新 + 顶部统计列可点 | `CollectionScreen.kt` 顶栏 + `MediaBrowser` 暴露 `gridState/listState` 的 `scrollToItem(0)` | 中；宫格/列表都要 mode-aware |
| 3 | 顶部逐日信息（**日期部分**） | `CollectionScreen.kt` + `MediaBrowser` 上报 `firstVisibleItemIndex` → 映射到 `displayItems` 的 `timeMillis` | 中高；地点部分做不到（§4.1） |
| 4 | 月度时间轴 `MonthTimelineRail` | 复用既有构件，但要给它 `timelineMonths` / `tileMonthsByIndex` / 滚动状态；`CollectionScreen.kt` + `MediaBrowser.kt` | 高；与 r279–r289 的 `onSizeChanged` 尺寸坑同源，需全量守卫 |
| 5 | 回收站宫格/列表双模式 + 筛选 Dock + 下拉刷新 | `RecycleBinScreen.kt` 换成 `MediaBrowser` 或自加 `ViewModeToggle` + 列表分支 | **最高**；回收站是瀑布流 + 还原/彻底删除专属动作，见 §4.2 |
| 6 | 系统相册页补宫格/列表切换 | `SystemAlbumViewScreen.kt` 加列表分支 | 中；但它本来只有宫格，是否纳入本轮见 §5 第 4 问 |

⚠️ **复用既有构件、不新造轮子**（§10 第 4 条）：时间轴直接挂 `MonthTimelineRail`，不要复制 `AlbumViewScreen` 的状态机；顶部信息沿用同一套文案与颜色 token。

## 4. 做不到统一的地方（**按新规矩必须先问用户**，不许自行判定）

### 4.1 地点：NAS 清单没有 EXIF GPS 数据
- 手机图集页的地点来自 `AlbumViewScreen.kt:611-621`：`MediaInfoReader.placeNameIfEnabled(context, exif.latitude, exif.longitude)`，需要本地文件的 EXIF。
- `CollectionEntry`（`CollectionScreen.kt:70-84`）字段只有 `id / title / subtitle / isVideo / sizeBytes / timeMillis / relativePath / mimeType …`，**没有经纬度**；`BrowserItem`（`MediaBrowser.kt:82-91`）也没有。
- ⇒ NAS 远端条目（WebDAV 三级加载）**拿不到地点**。顶部信息若照搬「日期 + 地点」，要么永远缺地点，要么得新做「远端 EXIF 拉取」，后者要额外网络请求与缓存，属新功能。

### 4.2 时间语义：同一个 `timeMillis` 在四份清单里含义不同
- `CollectionEntry.timeMillis` 注释（`CollectionScreen.kt:76-77`）自己写「拍摄/修改时间；拿不到为 null」。
- 实际赋值：`CollectionPages.kt:121` NAS 独有 = `item.lastModifiedMillis`（**NAS 文件修改时间**）；`:294` 手机独有 = `item.takenAtMillis`（**拍摄时间**）；`:515` 大小不同 = `item.timeMillis`；`QuarantineScreen.kt:116` 隔离区 = `item.lastModifiedMillis`。
- ⇒ 若在 NAS 独有 / 隔离区照搬「YYYY年M月D日」，显示的其实是**文件修改日期**，容易被误读成拍摄日期。要么统一文案（如「文件日期」），要么只在这些页显示月份，要么不补顶部信息。

### 4.3 回收站：瀑布流 + 专属动作，结构本质不同
- `RecycleBinScreen.kt:341` 是 `LazyVerticalStaggeredGrid(3 列固定)`，不是等高宫格；`:480` `BatchActionBar` 的动作是**还原 / 彻底删除**，与其它页的「归类 / 复制 / 移动 / 隔离」语义不同。
- ⇒ 统一到「宫格 + 列表双模式 + 筛选 Dock」要重写内容区，且把「还原 / 彻底删除」的动作条保持原样还是换形态，需要你定。**历史 r254 教训**：用户报「回收站查看器边距不统一」，实测前提不成立（本来就是全 App 同一条 95% 规则，`HANDOFF.md:572`）——所以这次也必须先量再改，别凭印象动它。

### 4.4 查看器手势与批量动作：历史有意不做，且触碰 NAS 删除红线
- 手机独有页 `CollectionPages.kt:419-459` 有 `onDeleteEntry / onClassifyEntry / onShareEntry`；**NAS 独有 `:187`、大小不同 `:563`、隔离区 `QuarantineScreen.kt:206-229` 只传 `viewerState + onDismiss`**。
- 历史拍板：`HANDOFF.md:82`「手机独有等三清单不做查看器手势（远端管线）」、`:772` / `:1280`「**NAS 独有 / 大小不同不接（镜像删除危险区）**」、`:416` / `:1854` 远端页有意不加 ⊙LIVE、`SwipeableViewerOverlay.kt:179-180` 远端分享要先落本地缓存。
- ⇒ 要不要推翻这些红线、以及「在查看器里删 NAS 侧文件」到底做什么，必须你明确；模拟器连真 NAS，按 §11 红线**连设备验证都做不了**。

### 4.5 结构本质不同的页面要不要纳入「统一」
`CategorizedAlbumsView.kt`（图库主页瓦片 + 拖动排序）、`DuplicateListScreen.kt`（重复照片两两对比）、`DeckGalleryGrid.kt` / `NasDeckScreen.kt`（牌堆）不是「浏览页 / 详情页」的同类结构。按新规矩不自行判定「不强统」，需要你圈定范围。

## 5. 待你拍板（对应选项控件，四问）

1. **顶部逐日信息 / 时间轴的数据口径**：只显示日期（不显示地点）/ 显示「文件日期」并标注语义 / 只补时间轴不补顶部信息 / 干脆都不补。
2. **回收站形态**：改成与 NAS 清单一致的双模式 / 只加列表切换保留瀑布流 / 保持现状不动。
3. **查看器手势与批量动作**：保持历史红线 / 只补只读能力（分享、信息）/ 完全对齐含处置手势（需同时定义 NAS 侧删除语义）。
4. **统一范围**：只做用户点名的三类（手机图集 / 回收站 / NAS 清单）/ 加上系统相册页 / 连图库主页、牌堆、重复照片清理页一起盘。

> 你答复后，我按七件套一次开工出货 **265**；**能统一的逐项对齐，做不到的按你的选择处理并写进 spec**，不擅自跳过。

## 6. 验收口径（开工轮必须守住）

1. **每改一处，必须按新规矩盘点其它同类页面**：改 `CollectionScreen` 会同时影响 NAS 四清单 + 隔离区，4+1 页都要验宫格与列表两种模式。
2. **4 类页面 × 2 种视图 = 8 个组合**各验：多选、拖选回退、点选取消/增加、点空不退出、返回键、顶部信息、时间轴比例拖动。
3. **涉及 UI 改动 ⇒ 浅色 + 深色各测一遍**（`cmd uimode night no|yes`），截图 + `uiautomator dump` 留证。
4. 单测：新增逻辑抽纯函数并补用例；`gate.sh` 全量、APK、`aapt2`、dexdump 按七件套。
5. **红线**：模拟器连真 NAS，只做只读查看 / 选择手势；不点执行 / 隔离 / 清空 / 删除；不 `cat shared_prefs/liangqing-nas.xml`；真机照片不碰。真机本轮不在线，补装 263/264/265 与真人手感仍挂 B1。
6. 数字是快照，引用前按 §10 第 16 条当场重量。
---

## 7. 独立只读审计校正（2026-11-08 · `consistency-audit`，方案初版 6 处错）

1. **结论性错误 ×3**：初版把系统相册页写成「有拖选 `StringDragSelectState` / 选中圈 r290 / 顶栏多选态+全选+批量条」。实测 `SystemAlbumViewScreen.kt` 全文 grep `isSelectionMode|StringDragSelectState|gridDragHandler|BatchActionBar|全选|selected|combinedClickable` 只命中 `:370,375,380,387,402` 的 `selectedLabel`（**FilterDock 的选项标签**，与多选无关）⇒ 该页**没有整条多选链**，`:135` 的 `BackHandler` 也只针对查看器。这是本轮新发现的**最大不一致**，已并入 §2 与后续轮次。
2. **行号漂移**：`ViewModeToggle :848→:840`、`FilterDock :1386→:1378`、`MonthTimelineRail :1352→:1344`、`BackHandler :699→:691`、`animateScrollToItem(0) :787/:844/:781→:773-781/:836/:829-838`（初版沿用了上一轮方案的旧快照，按 §10 第 16 条已当场重量）。
3. **时间分组**：系统相册「有」→ 未找到 `groupPeriod`；回收站「有（天/月/年）」→ 实为 `RecycleGrouping` 按**相册名 + `deletedAt` 删除时间**分组，语义不同。
4. **顶部逐日信息 / 地点**：系统相册「✅ `scrollInfoVisible`」→ 只有月度+地点、无逐日；「地点待核」→ ✅ `:276-285` 有 EXIF GPS。
5. **§4.4 历史引用行号**：`HANDOFF.md:81→:82`、`:1270→:772/:1280`、`:1827→:416/:1854`。
6. **范围补漏**：含 `LazyColumn`/`LazyVerticalGrid` 但非照片浏览页的还有 `OtherAlbumsScreen.kt:131`、`AlbumTagManagementScreen.kt:212`、`AlbumCleanupScopePage.kt:763,835`、`NasSyncScreen.kt:671`、`NasHistoryScreen.kt:109`、`StatisticsScreen.kt:216`；另 `spec` 里的 B1-2/B1-3/B1-4 是 r95/r96/r97「查看器统一四步」，与 HANDOFF 的 **B1 真机挂账不是同一套编号**，引用别混。

### 审计新增的两个待拍板点（按新硬规矩必须先问，不自行判定）
- **A. 结构本质不同的页面统一到哪一层**：牌堆（`DeckScreen.kt:1932` 卡片堆叠 + 旧 `ViewerOverlay`）、重复照片清理（`DuplicateListScreen.kt:965` 两两对比）、图库主页瓦片（`CategorizedAlbumsView.kt:213`）不适用「宫格↔列表 + 月度时间轴 + 拖选照片」；审计建议统一到「共用查看器 / `BatchActionBar` / `LqColor` token / 信息面板」这一层。用户第 4 问选了「连结构不同页面一起盘」，但「盘到哪一层」仍需明确。
- **B. 主题 token 化要不要做**：`LqColor.kt` 无背景/卡片/主文字 token，各页硬编码三元式但**事实一致**（不算「不统一」，属代码整洁）。改动面广、纯视觉零语义，用户未拍板 ⇒ 本轮不擅自做，列为挂账。
- **C. 历史与现状不符（如实说明，不需拍板）**：`HANDOFF.md:413`（r278）记「回收站/隔离区不进这套（无筛选行不硬造）」，但**当前隔离区经 `CollectionScreen.kt:480` 已有 `FilterDock`**（`HANDOFF.md:1207` 也记「隔离区：按类型/大小/时间筛选」）；未找到明确推翻该条的轮次，按 §10 第 16 条以当前代码为准。

### 审计对改动面的补充
- 系统相册页补整条多选链（多选态 / 拖选 / 批量条 / 选中圈 / 全选 / BackHandler）是**单文件但大改**，加上「宫格/列表切换」后工作量接近重写浏览体 ⇒ 与回收站双模式一起排到 r295 之后，不塞进 r294。
- `MediaBrowser.kt` 改一处覆盖 4 页；`SwipeableViewerOverlay.kt` 改一处影响全库 8 个调用点 ⇒ 本轮只动 `CollectionScreen.kt` + `MediaBrowser.kt` + 新纯函数，不碰共用查看器。

---

## 8. r294 落地回执（2026-11-08 · 265 / 0.54.17-liangqing）

- **四项拍板**：① 顶部标「文件日期」；② 回收站改双模式；③ 保持 NAS 删除红线；④ 连结构不同页面一起盘。**按改动风险拆轮**：本轮 r294 先做 NAS 四清单/隔离区（§3 第 1–4 项），回收站双模式 + 系统相册页整条多选链/列表切换排 r295，不把三种大改塞进一轮。
- **已落地**：`CollectionViewInfo`（5 单测）；`MediaBrowser` 注入 `gridState`/`listState`；`CollectionScreen` 补**多选 BackHandler、点顶部回最新、滚动时顶部「文件日期」、右缘 MonthTimelineRail**（月份 ≥3 且非多选态）。远端无 EXIF GPS ⇒ 不显示地点；`timeMillis` 语义混杂 ⇒ 统一标「文件日期」，不冒充拍摄日期。
- **门禁**：GATE **902/0/0/8**、`aapt2` **265 / 0.54.17**、dex 28,789 类 / `DeckScreenKt` 239；出货包 `两清-r294-浏览页一致性-文件日期与时间轴-0.54.17.apk`。
- ⚠️ **设备留白**：模拟器四清单全 **0 项**（前三个「已熔断」），入口点不进去 ⇒ 新增顶部信息与时间轴**本轮无目视证据**（只有 5 条纯函数单测 + 构件复用）；深浅主题切换与冷启动 FATAL 0。真机（r269 有 1927 项）回来必须补目视。
- **仍按新硬规矩待用户拍板**：§7 的 A（结构本质不同页面统一到哪一层）与 B（`LqColor` token 化要不要做）。本轮没有自行判定、没有默默跳过。

---

## 9. 21:5x 两项拍板 + token 化的新发现（2026-11-08）

### 9.1 用户拍板（已即时同步到规矩文档）
- **结构本质不同的页面只统一底层构件**（牌堆 / 重复照片清理 / 图库主页瓦片）：共用查看器、`BatchActionBar`、`LqColor` token、信息面板；**保留各自的卡片堆叠 / 两两对比 / 瓦片分组形态**，不硬套「宫格↔列表 + 时间轴 + 拖选照片」。
- **`LqColor` 主题 token 化：做，全页一次替换**（抽 Background / Card / PrimaryText 等 token，全页替换并跑深浅双主题回归）。

### 9.2 ⚠️ 量出来的新事实：各页颜色取值并不一致（按新硬规矩必须先问）
`isDarkTheme` 三元式分布在 **38 个 Kotlin 文件**，逐项核对 `Theme.kt:200-205` 后确认至少 4 组取值不同：

| 维度 | 多数页 | 少数页 | 证据 |
|---|---|---|---|
| 浅色背景 | `Color(0xFFF2F2F7)` | `TabulaColors.WarmWhite = 0xFFFAF9F7` | `CollectionScreen.kt:300` vs `MainActivity.kt:2306`；值见 `Theme.kt:205` |
| 深色背景 | `Color.Black`（#000000） | `TabulaColors.CatBlack = 0xFF1A1A1A` | `CollectionScreen.kt:300` vs `MainActivity.kt:2306`；值见 `Theme.kt:201` |
| 浅色主文字 | `Color.Black` | `TabulaColors.CatBlack` | `CollectionScreen.kt:302` vs `MainActivity.kt:2307` |
| 卡片底色 | `Color.White` / `0xFF1C1C1E`（深色） | `0xFF2C2C2E`（弹窗/对话框） | `AlbumDialogs.kt:138`、`AlbumSelectionSheet.kt:89` |

⇒ 审计先前「各页硬编码三元式但事实一致」的结论**不成立**；「全页一次替换」必然让部分页面变色，或保留多套 token（那就不算统一）。**按用户 21:25 新规矩，做不到零变化统一的地方必须先问，不许自行选基准**。待拍板点见本轮提问。

### 9.3 拆轮计划（按风险，不把三种大改塞进一轮）
- **r295**：回收站改宫格/列表双模式（用户拍板）+ 系统相册页补整条多选链 / 列表切换（审计新发现）⇒ 出货 266。
- **r296**：`LqColor` 全页 token 化（基准待拍板）+ 结构本质不同页的底层构件核对 ⇒ 出货 267。
- 两轮都按新规矩：改一处要盘点其它同类页面；深浅双主题回归；做不到统一的写进 spec 并先问。

### 9.4 ✅ 取色基准已拍板（2026-11-08 22:0x）
用户选 **「以多数页为准」**：浅背景 `#F2F2F7`、深背景纯黑 `#000000`、主文字纯黑/纯白、卡片 `Color.White` / 深色 `0xFF1C1C1E`。
⇒ r296 把 `MainActivity.kt:2306-2307`（`WarmWhite #FAF9F7` / `CatBlack #1A1A1A`）与弹窗类 `0xFF2C2C2E` 等少数派**改成多数派取值**，全 App 视觉变化最小；`LqColor` 新增 `Background(dark)` / `Card(dark)` / `PrimaryText(dark)` 等 token，38 个文件逐处替换（Kotlin 一律用 Edit 工具，不用脚本打补丁），并**逐页跑浅色 + 深色回归截图**确认没有漏改或误改。这是「做不到零变化统一」按新规矩问清后的结论，不是自行选的。

---

## 10. 宫格/列表切换改图标（用户 22:1x 追加，全 App 统一）

> **用户原话**：「宫格/列表 要改为图标，免得占地方，先把这个效果出了，整个app统一改到。其他请继续」

### 10.1 盘点（代码事实）
- 构件只有一份：`MediaBrowser.kt:563` `ViewModeToggle(current, textColor, onChange)`，内部两个 `ModeChip` 文字标签「宫格 / 列表」，约 **108dp** 宽。
- 调用点 **2 处**：`AlbumViewScreen.kt:840`（手机图集页）、`CollectionScreen.kt:496`（**一处覆盖 NAS 四清单 + 隔离区 4 页**）⇒ 现有共 5 页。
- 系统相册页、回收站**当前没有**切换；r295b 给它们加双模式时复用同一枚构件 ⇒ 全 App **7 页同款**。
- 项目只依赖 `libs.androidx.material3`（核心图标集），**没有** `material-icons-extended` ⇒ `GridView` / `ViewList` 不可用；但项目已有 `Canvas + drawRoundRect` 自绘惯例（`SettingsScreen.kt:2594` 等）与 `Toast.makeText` 短暂提示惯例（`CollectionPages.kt:324`），照此复用，不引新依赖。

### 10.2 可交互效果图与拍板
`docs/view-mode-icon-prototype.html`（可切现状 / A 双图标 / B 单图标、4 类页面、宫格↔列表、深浅主题；直接点顶栏控件即可试切换；JS `node --check` 通过）。宽度对比：现状 108dp / A 双图标 64dp（省 41%）/ **B 单图标 34dp（省 68%）**。
用户拍板：**B 单图标切换 + 白底黑图标**（沿用现状 `ModeChip` 激活白底与 `0xFF1C1C1E` 图标色，深浅主题都保持白底；深色下偏亮的缺点已在选项里如实提示，用户仍选它）。

### 10.3 落地口径（r295a，出货 266）
- `ViewModeToggle` 改为一枚 **34dp 白底圆角按钮**：图标表示**当前模式**，点一下切到另一种；保留函数签名，两处既有调用点一行不改 ⇒ 5 页自动统一。
- 图标用 `Canvas` 自绘：宫格 = 2×2 方块，列表 = 两行方块+横线（项目没引 extended icons）。
- 点击后 `Toast` 短暂提示「已切到宫格 / 已切到列表」（弥补单图标不易看出可切）；`contentDescription` 写「当前宫格，点按切换到列表」供无障碍。
- 纯函数 `ViewModeTogglePolicy`（`next` / `switchMessage` / `contentDescription`）+ 3 条单测，语义可测。
- r295b（回收站双模式 + 系统相册页整条多选链/列表切换）新增的切换控件**必须复用这枚构件**，一处不落；按新硬规矩改一处要盘点其它同类页面并一并对齐，深浅主题各验一遍。

### 10.4 ✅ r295a 落地回执（266 / 0.54.18-liangqing）
- 共享构件 `ViewModeToggle` 改单图标（约 108dp → 34dp，省 68%），**两处既有调用点零改动** ⇒ 手机图集页 + NAS 四清单/隔离区共 5 页自动统一；r295b 新增系统相册页、回收站复用 ⇒ 7 页一处不落。
- GATE **905/0/0/8**（902→+3）、`aapt2` 266/0.54.18、dexdump 28,790 类 / `DeckScreenKt` 239；出货包 `两清-r295-宫格列表切换改图标-0.54.18.apk`。
- 设备实测：文字 chip 消失、`content-desc` 随模式变化、宫格→列表→宫格来回可逆；浅色宫格 / 浅色列表 / 深色宫格截图齐备，FATAL 0。⚠️ Toast 文本未被 UI dump 捕获（系统窗口）；深色下白底偏亮按用户拍板保留，未擅自改。
- **其它项按用户「其他请继续」排定**：r295b 回收站双模式 + 系统相册页整条多选链/列表切换（出货 267），r296 `LqColor` 全页 token 化 + 结构不同页底层构件核对（出货 268）。
