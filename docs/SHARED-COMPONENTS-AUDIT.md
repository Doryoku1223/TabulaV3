# 共享组件盘点（r742–r758 / 0.60.7）

> 用户诉求：「同样一个功能，在一个地方改了，另外一个地方又要再改一遍，不能同步，这个要完善，尽可能统一。」
>
> 这份文档是**盘点结论**，不是施工计划。每条都带证据（文件:行）与风险评级，
> 施工前先看第四节「明确不建议统一」，别把设计选择当重复实现。

---

## 一、已收口①：撤销 / 回执胶囊（六处一个锚点，r742）

**病**：同一个胶囊六处各写各的落点，改一处不影响另一处。

| 挂载点 | r742 前的落点 | 现象 |
|---|---|---|
| 手机牌堆 `DeckScreen.kt:1768` | `align(BottomCenter).padding(bottom=74.dp)` | ✅ 正确（r511 真机定稿） |
| NAS 牌堆 `NasDeckScreen.kt:436` | 同上 74dp | ✅ 正确（r703 抄对参照） |
| 手机图集查看器 `MainActivity.kt:2394` | 只有 `align(BottomCenter)`，**无让位** | ❌ 压住查看器「详情/收藏/分享」那行 |
| 四清单 ×3 `CollectionPages.kt:328/622/826` | **写在根 Box 外面**，直接 `invoke()` | ❌ 按父容器默认位置渲染 → 跑到屏幕顶部 |

**修法**（一处定义，六处复用）：

```kotlin
object UndoSnackbarAnchor {
    // r914：可见胶囊底距导航栏顶 = 24 切换器底留白 + 44 切换器 + 6 间隙 = 74dp
    val CapsuleBottomAboveNavigationBar: Dp   // 三个加数全来自 LqResponsive 公开常量
    // 套到 Modifier.padding 上的值 = 上面那个 − 16（组件自身 vertical 呼吸）
    val PaddingAboveNavigationBar: Dp         // = 58dp
    // 旧 val BottomInset = 74.dp 已删除：它量的是「离屏幕物理底」，
    // 而三键导航 / 宽屏下被裁带（状态栏+导航栏）比 74 高 ⇒ 胶囊整条落进系统栏带。
}

@Composable
fun BoxScope.UndoSnackbarBottom(...)   // 内部 align(BottomCenter) + navigationBarsPadding() + padding(PaddingAboveNavigationBar)
```

- 位移量只在 `UndoSnackbar.kt` 定义一次；调用点不许再写 `align` / `padding`。
- 四清单的覆盖槽从「根 Box 外面」移进 Box 内并自己给对齐（`CollectionScreen.kt:888`）。
- 护栏：`UndoSnackbarFeedbackTest#r742 all undo and receipt pills share one bottom anchor`
  逐个钉住六个挂载点走统一入口、且不再各自写位移。

**几何依据**（为什么 74dp 够）：各挂载点容器都不吃 `navigationBarsPadding`，
所以「距容器底」= 「距屏幕底」。胶囊自身还有 `padding(vertical=16dp)`，
视觉底边实际在 `74+16=90dp`；查看器底部动作行顶边 ≈ `52dp + 导航栏 inset`、
四清单筛选 Dock 顶边 ≈ `60dp + inset` —— 都留得出间隙。

---

## 一之二、已收口②：尺寸格式化（五份 → 一份，r743）

**病**：五份实现、两种进制、三种精度，同一张图在不同页面显示成不同数字。

| 旧实现 | 进制 | 精度 | 用在哪 |
|---|---|---|---|
| `CollectionPages.formatBytes` | 1000 | KB 取整 | NAS 四清单 / 隔离区 / 重复组 |
| `CardMetadata.formatSize` | 1000 | 同上（逐字重复） | 牌堆卡片副标题 |
| `MediaInfoBuilders.formatBytes` | 1024 | 去尾零 | 大图信息胶囊 |
| `StorageStatsManager.formatBytes` | 1024 | 一/两位 | 统计页 |
| `StorageStatsManager.formatBytesShort` | 1024 | 取整 | 统计页 / 最占空间 |

**实测证据**：`r542_hdr.jpg`（5620 B）在相册列表显示 `5 KB`、在大图详情显示 `5.49 KB`。

**修法**：新增 `com.tabula.v3.ui.util.LqSizeFormat`，五处实现全删、调用点全改。
口径由用户 r743 拍板：**1000 进制 + 最多两位小数（去尾零）** —— 选图要看得清
`5.62 KB` / `5.24 MB`，所以不再把 KB 取整。

护栏：`LqSizeFormatTest` 5 条（B/KB/MB/GB 各档、999.99 KB 不进位成 1000 KB、负值与 null）。

---

## 一之三、已收口③：手机独有「归类到图集」弹层（r743）

**病**：两处都调同一个 `AlbumPickerDialog`，但手机独有传 `allImages = emptyList()`；
弹窗按 `album.coverImageId` 从池子里找封面 ⇒ 手机独有每行退化成「色块 + emoji」，
手机图集是真实缩略图。**同组件、同数据源、两个观感。**

**修法**：`PhoneOnlyCollectionScreen` 增 `albumCoverPool`，`MainActivity` 传 `mediaForAlbums`
（与手机图集 `allImages` 同源）。
护栏：`PhoneOnlyClassifyPickerTest` 2 条（必须用 `albumCoverPool`、禁止再出现 `allImages = emptyList()`；
Activity 两处必须同源 `mediaForAlbums`）。

**r744 已补（用户拍板）**：手机独有的大图**整页切到本地管线**（`images: List<ImageFile>`），
于是收藏心形、HDR/实况标注、信息面板全部与手机图集自动一致 ——
**没有给查看器加 `isFavoriteEntry` 之类的平行参数**（那才是造第二套轮子）。
`onDeleteImage` / `onClassifyImage` / `onShare` 也换成 `ImageFile` 版；
转不出 `ImageFile` 的项（uris 为空 / 非 MediaStore 数字 id）不再进全黑大图。
护栏：`PhoneOnlyViewerPipelineTest` 3 条（不得出现 `remoteItems =`、HDR/实况/收藏参数齐全、
Activity 传 `showHdrBadges`）。

**已补（r764）**：手机独有的**宫格**现在也有 HDR 标注了。做法不是再写一遍判定，
而是 `CollectionEntry.hdrProbe`（`Long` + `String` 两个基础类型，不破坏 `@Immutable`）
→ `BrowserItem.hdrProbe` → `MediaBrowser` 宫格调 `rememberHdrBadge`，
**与手机图集同一份 `ImageFeatureCache`、同一个 `ImageFeatureDetector`**。
成本用两条约束压住：并发上限 3（`Semaphore(GRID_PROBE_SLOTS)`）与 `checkMotion = false`
（实况由深扫缓存给，不再扫文件尾 512KB）。护栏 `PhoneOnlyGridHdrTest` 4 条。
`MediaBrowser` 的形参列表带历史 lint baseline 条目，所以 HDR 开关不进形参，
由浏览器内部读一次 `rememberAppPreferences().showHdrBadges`。详见 HANDOFF 0.34。

---

## 二、待统一（按性价比排序）

### ① ~~尺寸格式化~~ ✅ 已在 r743 收口（见第一节之二）

### ② ~~大图查看器装配~~ ✅ 接口层已在 r745 合并（渲染器仍两个）

**r745 做了什么**：`SwipeableViewerState` 从 `images` / `remoteItems` 二选一改为**一条 `items`**，
条目是 `ViewerItem.Local(ImageFile)` / `ViewerItem.Remote(RemoteViewerEntry)`；
回调从六对（`onShare`/`onShareEntry`、`onDeleteImage`/`onDeleteEntry`、
`onClassifyImage`/`onClassifyEntry`、`onKeepImage`）收成一套（`onDelete`/`onClassify`/`onShare`/`onKeep`），
入参统一为 `ViewerItem`。11 个调用点全部改完，组件内部仍按条目类型分派两个渲染器。

**收益**：r201（提示条漏远端回调）、r735/r736（换数据源漏接手势）那一类 bug 的土壤没了 ——
「能力」现在只看回调传没传，不再看页类型。
护栏：`ViewerPipelineUnificationTest` 4 条（状态只有 `items`、旧参数不许回来、调用点不许再接旧回调、
`ViewerItem` 两型 + 转换函数）。

**仍未做（原 ② 的后半段）**：两个**渲染器**（`SwipeableImagePage` 600+ 行 vs `RemoteViewerPage` 400 行）
还是分开的。合并要把 HDR 对比按压、实况播放、视频控制栏搬到统一条目上，
收益约少 400 行，风险是手势/缩放回归 —— **必须配设备回归，单独一轮**。

`SwipeableViewerState(` 12 处、`FileFacts(` 10 处、`remoteItems = viewerItems.map` 3 处。

调用点：`CollectionPages×3`、`NasDeckScreen`、`NasDuplicateGroupsScreen`、`QuarantineScreen`、
`AlbumViewScreen`、`DeckScreen`、`DuplicateListScreen`、`PhotoSearchScreen`、`RecycleBinScreen`。

**为什么风险高**：r735 只接了渲染路径、漏了手势管线，r736 手势全失效。
每次给查看器加参数，都要在 11 处同步。

**建议分两步**：先抽「远端条目 → `RemoteViewerEntry`」的纯数据映射（无 UI、可单测），
再抽壳。**必须配设备回归**（翻页 / 上滑 / 下滑 / 视频）。

### ③ ~~日期时间格式化~~ ✅ r749 已收口（`LqDateFormat`，12 处展示点输出不变）

护栏：`LqDateFormatTest` + `DateFormatUnificationTest`。（本节原来写的「15 处 `SimpleDateFormat` +
4 个私有 formatter」是 r742 的盘点；r749 后新增代码只准走 `LqDateFormat`。）

### ④ 空态：3 份实现 —— ✅ r755 已统一（保留差异槽）

**r755 做法**：`EmptyStateView` 扩 6 个槽（`fullScreen` / `header` / `extra` / `titleStyle` /
`descriptionCentered` / `horizontalPadding`），三处共用同一组件：
- 牌堆：Logo 走 `header`，仍保留导航出口（`actionText`）；
- 重复页：「已处理 N 组」+ 累计战果走 `extra`，**信息一条不少**；
- 内容区（四清单/相册/回收站）不变。
护栏：`EmptyStateUnificationTest` 3 条。
**坑**：`modifier` 必须排在所有带默认值参数之前（`ComposableParamOrder`，r542 同款）。

<details><summary>收口前的原始判断（留档）</summary>

- `EmptyStateView.kt:36`（共享件，5 处在用）：**内容区**空态，100dp 灰圆底 + 48dp 图标 +
  标题 + 描述 + 链接式动作；用在四清单 / 重复组 / 相册详情 / 回收站。
- `DeckScreenStates.kt:42`（牌堆）：**全屏**空态，120dp App Logo + headlineMedium 标题 +
  LqButton Primary；必须自带导航出口（历史原因：曾在无权限时把用户困死在空屏）。
- `DuplicateListScreen.kt:1007`（重复页私有）：**全屏 + 战果统计**，标题 + 描述 + 链接 +
  「已处理 N 组」+「累计清理 X 张 / Y」+「回收站待释放」，信息密度与另外两者完全不同。

**结论**：三者是「同一场景的三种信息层级」，不是同一实现抄三遍。硬合成一个带 10+ 参数的
万能组件会丧失各有意的差异（尤其牌堆的导航出口与重复页的战果）。
**给下一位 agent 的建议**：若确要统一，先与用户确认「是否接受视觉与信息层级变化」，
而不是直接改代码。

</details>

### ⑤ 顶栏 —— 选择态 ✅ r750 已合；非选择态 ⏸ 判定为「不该硬合」

**已合（r750）**：`LqSelectionTopBar` —— 四清单 / NAS 重复组 / 相册详情 / 回收站
原本各写一遍 `Row + Close + 计数 + 全选`，现在统一组件。默认口径沿用 r307/r374 拍板样式；
相册的字号与回收站的居中通过参数保留，**只合实现、不改观感**。
（审计里写的 `DeckGalleryGrid:446/806` 是误判——那是底部「批量操作」弹层，不是顶栏。）

**r755 已合（NAS 三页 + 整理范围页）**：`NasHistoryScreen`、`NasSyncScreen`（主顶栏 +
文件夹选择页走 `trailing`）、`AlbumCleanupScopePage`（START 对齐）收进 `LqTopBar`。

**仍未合（2 处，属内容型 header 而非重复实现）**：`PhotoSearchScreen`（返回 + 输入框同行）、
`AlbumViewScreen`（emoji + 双行统计 + 点击回顶）。逐处看下来**结构不同**：
- 搜索页是「返回 + 搜索输入框」同行，塞不进 `LqTopBar` 的居中标题槽；
- NAS 同步/历史页是 16dp 横距 + 居中标题（Material `titleLarge`），与 `LqTopBar`
  的 56dp / 12dp / 20sp 口径不同——这是 r601 记过的「设置页 vs 二级页」差异，
  当年用户拍板统一到 56dp，这几页没跟上；
- NAS 同步的文件夹选择页还有右侧确认按钮；
- `AlbumCleanupScopePage` 已经是 56dp + 8dp + 左对齐标题，接近但未完全对齐。

**给下一位 agent 的建议**：这属于**观感统一**而非组件去重，必须用户拍板口径后再动，
否则会把已稳定的页面改出视觉回归。

### ⑥ Toast：55 处（MainActivity 30 / SettingsScreen 12 / 其余 13）—— ✅ r758 核查后结案

**不建议清零**。删除 / 隔离这类「可撤销」回执已统一成胶囊（r734b/r738/r742）；
`已复制`、`保存失败`、`权限被拒` 这类一次性提示留 Toast 更轻。

**r758 核查结论**：盘点「可撤销却用 Toast」的剩余项 —— 四清单 / 回收站 / 牌堆 / 隔离区已无这类；
剩下的 `已移入系统最近删除`、`已取消，照片没有进系统最近删除` 是 **系统授权回调的结果通知**，
撤销出口在系统相册里，App 内无法给撤销胶囊。⇒ **本项结案，不再动代码**。

### ⑦ 确认对话框：3 处直接 `AlertDialog` —— ✅ r758 已全部收口

**做法**：先把「形状差异」变成组件槽，再换调用点（反过来做会逼出一份私有实现）：

| 槽 | 为解决什么 | 用在哪 |
|---|---|---|
| `icon` + `iconTint` | 标题左侧危险图标 | `MainActivity`「删除原位置的照片」 |
| `content`（ColumnScope） | 警示块 / 可勾选列表 | 同上（橙色警示块）、`NasSyncScreen`（逐项放行列表） |
| `confirmEnabled` | 「先勾选才能按」 | `NasSyncScreen`「放行选中 N 项」 |

三个调用点：`MainActivity`（原图删除警示框，红色主按钮保留）、
`NasSyncScreen`（勾选列表滚动 320dp）、`DuplicateListScreen`（全部重置，**接受**从页面私有
`infoBg/infoText` 转向全局弹窗观感 —— 用户本轮明确授权处理该项）。

**副产品**：`text` 传空串时不再留一段空隙；确认按钮可用 `confirmEnabled` 置灰。
护栏：`LqConfirmDialogOnlyTest` 例外名单清空 + 全库扫描 `AlertDialog(`（3 条新断言）。

---

## 二之二、已收口⑥：卡片角标计算（两份逐字相同 → 一份，r751）

`CardStack`（牌堆卡片）与 `RecycleBinScreen`（回收站瓦片）各自维护了一份
`rememberImageBadges`，逻辑**逐字相同**：`showHdr && features.isHdr` → 加「HDR」文字方签；
`showMotion && features.isMotionPhoto` → 独立 `isLive` 徽标（r277 方案 B）。
任何一边改口径另一边不会跟。

**修法**：收进已有的 `components/MediaBadges.kt`（同类构件，不新建文件），两处删除本地实现改调共享件。
护栏：`MediaBadgeUnificationTest`（共享件要有口径、两处不得再有本地实现且必须调用）。

---

## 二之二·续、已收口⑦⑧：视频首帧（r753）/ 缩放策略（r752）

- **r753 视频首帧**：回收站牌堆与 NAS 卡片的本地视频各自 new `MediaMetadataRetriever`
  取 `frameAtTime`，绕过了已有共享件 `VideoPoster` 的**字节计量缓存 + 4K 帧降采样**。
  两处收编到 `VideoPoster.load`（NAS 卡片函数改 suspend，去掉嵌套 `runBlocking`）。
  这是**内存安全收益**：`frameAtTime` 解 4K 原帧 ≈ 33MB，堆上限 256MB 时翻几张就打穿。
  护栏 `VideoPosterAdoptionTest`。
- **r752 缩放策略**：见执行顺序第 6 条。

---

## 二之三、扫描过但判定不动的重复（r751）

- **返回键触感样板**：8 个文件里出现 `HapticFeedback.lightTap(context)`，但语义各异
  （返回 / 选图集 / 切分段 / 关弹层），抽工具只会把 `context` 传来传去，收益低。
- **噪声画刷 / 手势指示器各 2 份**：分属不同视觉体系（Glassmorphism vs PhysicalLiquidGlass、
  Onboarding vs Tutorial），合了会耦死两套设计。

---

## 三、已经统一好的（别重复造）

| 构件 | 用量 | 备注 |
|---|---|---|
| `SwipeableViewerOverlay` | 11 处 | 查看器本体已统一，重复的是**装配**不是组件 |
| `BatchActionBar` | 4 处 | 全部 `align(BottomCenter)`，一致 |
| `FilterDock` | 4 处 | 相册页 / 系统相册 / 四清单 / 重复页 |
| `LqConfirmDialog` | 17 处（r758 最后 3 处收口，全库零 `AlertDialog`） | — |
| `LqDropdownMenu` | 3 处（r759） | 相册「⋮」/ 照片长按菜单 / 回收站「⋮」；圆角与底色走 M3 `shape`/`containerColor` |
| `UndoSnackbar` + `UndoSnackbarAnchor` | 6 处 | r742 |
| `glassIntensityNormalized` + `glassHighlightBrush` | 6 / 5 处 | r767：强度归一 + 上缘柔光画刷重复块收口，护栏 `GlassDedupGuardrailTest` |
| `glassBorderBrush` + `glassBorderFade` | 2 / 2 处 | r768：描边画刷两变体收口（补全「边缘画刷家族」），护栏同上 3 条 |

---

## 四、明确不建议统一（设计选择，不是重复实现）

1. **查看器双手势管线**：本机页看 `onDeleteImage/onKeepImage`，远端页看
   `onDeleteEntry/onClassifyEntry` —— 按页类型分派，`ViewerSwipePolicy` 就是为此存在。
2. **图库浏览器下滑 = 忽略/归类，牌堆下滑 = 保留**：同一组件、不同调用方语义
   （`onKeepImage` 传了才覆盖）。
3. **手机牌堆 / NAS 牌堆的卡片渲染**：数据源（MediaStore vs WebDAV）、缩略图管线、
   EXIF 来源都不同；共用的是查看器与角标构件，卡片层硬合并会把两条管线耦死。
4. **`LqTopBar` 的 17 处**：已经是共享件。

---

## 五、建议执行顺序

1. ✅ **尺寸格式化** —— r743 已收口（1000 进制 + 两位小数，`LqSizeFormat`）
2. ⏭ **日期格式化**（下一步；同样先定「几种语义」再动）
3. ✅ **选择态顶栏**（r750 已合，只合实现不改观感）
4. ✅ **日期格式化**（r749 已合，12 处展示点输出不变）
5. ✅ **空态**（r755）/ ✅ **确认对话框**（r758）已收口。
   ⏸ **非选择态内容型顶栏 2 处**（相册页 / 搜索页）—— 逐处排查后判定「结构不同」，
   硬合会丢功能，属新组件设计而非收口，**建议不做**。
6. ✅ **查看器缩放策略**（r752 第一步）：`ViewerZoomPolicy` 收口两页逐字相同的
   `clampOffset`/`clampRemote` 与归位动画 —— 手势漂移（r735/r736 那类）的土壤已消除。
   ✅ **r756 补收口**：双击「放大 ↔ 缩回」的目标倍率（`nextDoubleTapScale`，阈值 1.2 / 3x）
   也进同一个对象。**这一处是真实 bug 的温床**：本地页双击闭包读的是组合期快照
   `currentScale`，而它的 `pointerInput` key 不含缩放值 ⇒ 闭包永远看到 `1f` ⇒
   用户报「双击能放大、缩不回去」。教训：**`pointerInput` 里一律读 `Animatable` 的实时值，
   不许捕获组合期变量**；远端页那条 `pointerInput(Unit)` 的双指拖动同病（每帧从 0 起算）一并修了。
   护栏：`ViewerZoomPolicyTest` 的源码守卫钉死 `if (currentScale > 1.2f)` 不得回潮。
   ⏸ **渲染器本体合并**（图像加载 / 视频播放 / HDR 那 ~1000 行）仍是高风险大手术，
   扫描两页后只剩 1 处 5 行 graphicsLayer 属性重复，**没有进一步去重的收益**；
   真要合属于「架构简化」而非「消除重复」，需设备回归后单独拍板。

每批都遵循本轮的做法：**先建唯一入口 → 改调用点 → 加源码守卫测试 → GATE 全绿再出货**。
