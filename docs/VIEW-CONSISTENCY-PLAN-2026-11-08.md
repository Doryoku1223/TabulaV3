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

## 2. 能力矩阵（代码事实，带行号；「未找到」= 全文件 grep 无命中）

| 能力 | 手机图集（基准） | 系统相册 | 回收站 | NAS 四清单 / 隔离区 |
|---|---|---|---|---|
| 宫格 ↔ 列表切换 | `AlbumViewScreen.kt:848` `ViewModeToggle` | **未找到**（只有 `LazyVerticalGrid:296`） | **未找到**（`LazyVerticalStaggeredGrid:341`） | `CollectionScreen.kt:418` `ViewModeToggle` |
| 筛选 Dock | `:1386` `FilterDock` | `:357` `FilterDock` | **未找到** | `CollectionScreen.kt:477` `FilterDock` |
| 下拉刷新 | r118 全覆盖 | `:291` `PullRefreshGrid` | **未找到** | `MediaBrowser.kt:208` `PullRefreshGrid` |
| 月度时间轴 `MonthTimelineRail` | `:1344` | `:330` | **未找到** | **未找到**（`com.liangqing.photos.ui` 全包 grep 无命中） |
| 顶部逐日信息「YYYY年M月D日 + 地点」 | `:561 firstVisibleMillis` / `:577 scrollInfoVisible` / `:805-810` | `:246 scrollInfoVisible` | **未找到** | **未找到** |
| 地点（EXIF GPS + Geocoder） | `:611-621 MediaInfoReader.placeNameIfEnabled` | 待核 | 不适用 | **无数据来源**（见 §4.1） |
| 点顶部回最新 / 统计列可点 | `:787`、`:844`、`:781` | 待核 | **未找到** | **未找到**（`animateScrollToItem(0)` 全包无命中） |
| 多选态 `BackHandler` | `:699` | `:135`（仅 `viewerState`） | `:245`（viewer + 多选） | **未找到**（`com.liangqing.photos.ui` 全包无命中） |
| 顶栏多选态 / 全选 / 批量条 | 有 | 有 | `:287-295` / `:480` | `CollectionScreen.kt:357-389` / `:527 BatchActionBar` |
| 拖选 | `StringDragSelectState` | `StringDragSelectState` | `:346 gridDragHandlerString` | `MediaBrowser.detectSelectionDrag`（r293 已接共享路径栈） |
| 选中圈仅多选出现 | r290 | r290 | r290 | `MediaBrowser.kt:443` |
| 时间分组（天/月/年） | 有 | 有 | 有 | `CollectionScreen.kt:298-335`（r189，按 `timeMillis` 分组，含「时间未知」组） |
| 查看器 | `SwipeableViewerOverlay` 全 opt-in | `:420` | `:449` + `actions` 槽 | 四页 opt-in 参差（见 §4.4） |

**r293 已统一的部分**（别重复做）：两套拖选都是「回退即取消」、点选可加可减、点掉最后一张统一不退出多选、单击 toggle 语义。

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
- 历史拍板：`HANDOFF.md:81`「手机独有等三清单不做查看器手势（远端管线）」、`:1270`「**NAS 独有 / 大小不同不接（镜像删除危险区）**」、`:1827` 远端页有意不加 ⊙LIVE、`SwipeableViewerOverlay.kt:179-180` 远端分享要先落本地缓存。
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
