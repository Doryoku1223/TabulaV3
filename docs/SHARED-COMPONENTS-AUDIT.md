# 共享组件盘点（r742 / 0.59.2）

> 用户诉求：「同样一个功能，在一个地方改了，另外一个地方又要再改一遍，不能同步，这个要完善，尽可能统一。」
>
> 这份文档是**盘点结论**，不是施工计划。每条都带证据（文件:行）与风险评级，
> 施工前先看第四节「明确不建议统一」，别把设计选择当重复实现。

---

## 一、本轮已收口：撤销 / 回执胶囊（六处一个锚点）

**病**：同一个胶囊六处各写各的落点，改一处不影响另一处。

| 挂载点 | r742 前的落点 | 现象 |
|---|---|---|
| 手机牌堆 `DeckScreen.kt:1768` | `align(BottomCenter).padding(bottom=74.dp)` | ✅ 正确（r511 真机定稿） |
| NAS 牌堆 `NasDeckScreen.kt:436` | 同上 74dp | ✅ 正确（r703 抄对参照） |
| 手机图集查看器 `MainActivity.kt:2394` | 只有 `align(BottomCenter)`，**无让位** | ❌ 压住查看器「详情/收藏/分享」那行 |
| 四清单 ×3 `CollectionPages.kt:328/622/826` | **写在根 Box 外面**，直接 `invoke()` | ❌ 按父容器默认位置渲染 → 跑到屏幕顶部 |

**修法**（一处定义，六处复用）：

```kotlin
object UndoSnackbarAnchor { val BottomInset: Dp = 74.dp }

@Composable
fun BoxScope.UndoSnackbarBottom(...)   // 内部 align(BottomCenter) + padding(BottomInset)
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

## 二、待统一（按性价比排序）

### ① 尺寸格式化：4 份实现、两种进制、三种精度 ★ 最值得做

| 实现 | 进制 | 精度 | 用在哪 |
|---|---|---|---|
| `CollectionPages.kt:916 formatBytes` | **1000** | KB 取整、MB/GB 一位 | NAS 四清单 / 隔离区 / 重复组 |
| `CardMetadata.kt:60 formatSize` | **1000** | 同上（与上一份逐字重复） | 牌堆卡片副标题 |
| `MediaInfo.kt:266 formatBytes` | **1024** | 去尾零（`5` 而非 `5.0`） | 大图查看器信息胶囊 |
| `StorageStatsManager.kt:45/57` | **1024** | 一位 / 取整两版 | 统计页、回收站体积 |

**用户可见后果（实测证据）**：同一张 `r542_hdr.jpg`（5620 B）
- 相册列表：`5 KB · 2026-11-16`
- 大图详情：`640 × 480 · 5.49 KB · JPEG`

5.2 MB 的照片在三处会显示 `5.2 MB` / `5.0 MB` / `5 MB`。

**建议**：抽 `LqSizeFormat`（单一进制 + 单一精度），四处改为调用。
**需先拍板**：1000 进制（Google 文件管理器口径，项目里 3 处已在用）还是 1024 进制（查看器口径）。
KB 建议保留 1 位小数，避免 5620 B 被压成 `5 KB`。

### ② 大图查看器装配：11 处调用、每处 35~60 行 ★ 风险最高

`SwipeableViewerState(` 12 处、`FileFacts(` 10 处、`remoteItems = viewerItems.map` 3 处。

调用点：`CollectionPages×3`、`NasDeckScreen`、`NasDuplicateGroupsScreen`、`QuarantineScreen`、
`AlbumViewScreen`、`DeckScreen`、`DuplicateListScreen`、`PhotoSearchScreen`、`RecycleBinScreen`。

**为什么风险高**：r735 只接了渲染路径、漏了手势管线，r736 手势全失效。
每次给查看器加参数，都要在 11 处同步。

**建议分两步**：先抽「远端条目 → `RemoteViewerEntry`」的纯数据映射（无 UI、可单测），
再抽壳。**必须配设备回归**（翻页 / 上滑 / 下滑 / 视频）。

### ③ 日期时间格式化：15 处 `SimpleDateFormat` + 4 个私有 formatter

`MediaInfo`（`yyyy-MM-dd HH:mm:ss`）、`formatStamp`（ISO 日期）、
`TopBar.formatDateForTopBar`、`StatisticsScreen.formatTimestamp`、`NasDates`…

**建议**：抽 `LqDateFormat`，只暴露三种相册语义：`date` / `dateTime` / `relative`。

### ④ 空态：3 份实现

- `EmptyStateView.kt:36`（组件）
- `DeckScreenStates.kt:42`（牌堆专用）
- `DuplicateListScreen.kt:1007`（重复页私有）

**建议**：合并到 `EmptyStateView`，加 `action` / 插画槽；另两处改为调用。

### ⑤ 顶栏：17 处用 `LqTopBar`，6 处手搓返回箭头

手搓文件：`NasHistoryScreen`、`NasSyncScreen`（2 处）、`PhotoSearchScreen`、
`AlbumViewScreen`、`AlbumCleanupScopePage`。

**建议**：手搓的收进 `LqTopBar`；选择态顶栏（`已选 N 项`）抽 `SelectionTopBar`
（现在 5 处各写各的：`CollectionScreen:1141`、`NasDuplicateGroupsScreen:243`、
`AlbumViewScreen:2628`、`RecycleBinScreen:1023`、`DeckGalleryGrid:446/806`）。

### ⑥ Toast：55 处（MainActivity 30 / SettingsScreen 12 / 其余 13）

**不建议清零**。删除 / 隔离这类「可撤销」回执已统一成胶囊（r734b/r738/r742）；
`已复制`、`保存失败`、`权限被拒` 这类一次性提示留 Toast 更轻。

**建议**：只挑「语义上可撤销却用了 Toast」的补齐，别为了数字好看全换。

### ⑦ 确认对话框：3 处直接 `AlertDialog`

`NasSyncScreen`、`MainActivity`、`DuplicateListScreen`；`LqConfirmDialog` 已有 14 处在用。

**建议**：收进 `LqConfirmDialog`（低风险、量小）。

---

## 三、已经统一好的（别重复造）

| 构件 | 用量 | 备注 |
|---|---|---|
| `SwipeableViewerOverlay` | 11 处 | 查看器本体已统一，重复的是**装配**不是组件 |
| `BatchActionBar` | 4 处 | 全部 `align(BottomCenter)`，一致 |
| `FilterDock` | 4 处 | 相册页 / 系统相册 / 四清单 / 重复页 |
| `LqConfirmDialog` | 14 处 | — |
| `UndoSnackbar` + `UndoSnackbarAnchor` | 6 处 | r742 |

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

1. **尺寸格式化**（机械、可单测、用户可见收益最大）—— 需先定 1000/1024
2. **日期格式化**（同上）
3. **空态合并**（纯 UI，风险低）
4. **选择态顶栏 / 手搓顶栏**（中风险，要逐页目视）
5. **查看器装配**（高风险，单独一轮 + 设备回归）

每批都遵循本轮的做法：**先建唯一入口 → 改调用点 → 加源码守卫测试 → GATE 全绿再出货**。
