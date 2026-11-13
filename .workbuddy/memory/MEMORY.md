# 两清项目长期约定（工作区级）

## 协作口径（硬性）
- **拍板一律选择题**：每项含「做什么 / 影响面 / 代价 / 风险 / 为什么」+ 标「（推荐）」，一次问完，答完才动代码；不许开放式提问、不许代选。
- **跨页一致性**（用户 2026-11-08 立）：「各处浏览页 / 详情页 / 宫格图 / 列表图一定要统一，特别是回收站、手机图集、NAS 清单」。改任一页能力必须盘点同类页并一并对齐；因数据模型 / 业务语义 / 安全红线做不到统一时**先问用户**，spec 写清「哪些已对齐 / 哪些做不到 / 为什么」。结构本质不同页（牌堆、重复清理、图库瓦片）**只统一底层构件**，保留各自形态。
- **没实测不许写「已修复」**；数字是快照，引用前当场重量；准确性绝对优先。
- UI 改动跑浅色 + 深色各一遍；纯逻辑 / 数据 / 文案不跑双主题。
- 对话里新立的规则，即时同步到 `liangqing-dev` 的 `SKILL.md` 与本文件。
- 交接文档纪律：出货轮订正文首**所有**过时数字（版本 / GATE / 设备 / 单测 / dex / APK），补当轮动态；历史轮「来路」里的旧数字不要改。

## 操作类按钮不许复制 vm 的闸门（r486，硬性）
- 界面 `onClick` **禁止**再写 vm 已会判断的条件：一旦复制，vm 的拒绝回执永远发不出去，用户只看到「点了没反应」（r486 真机报障的直接原因：`if (… backlog?.canCleanUp == true)`、`onDeleteEntry = if (canIsolateHere) … else null`）。
- 闸门只在 ViewModel；`cleanBacklog` 每条分支都给 `NasActionOutcome`（`Done`/`Rejected`），界面只 Toast + 按 `Done.keys` 摘项。**失败绝不提前摘项**（MOVE 失败时照片会从清单消失、文件还在 NAS）。
- 清单页查看器必须按 `shown`（筛选+排序后）顺序构造：`CollectionScreen.onOpen` 第三参传显示顺序，四页（NAS 独有 / 手机独有 / 大小不同 / 隔离区）用 `viewingOrder`。真机错位表现：点第一格打开第 1865 张。
- 缓存态（`proposed == null`，冷启动 `restoreCachedBacklog` 后是**常态**）不可隔离：页面用 `CacheOnlyNotice` 写明原因 + 一键重扫，不许静默。

## 排查方法论（硬性）
- 「数据不更新」类：**先 logcat 打数据层日志，证明数据变没变，再决定修哪层**。用户说「刷新都不行」= 指向数据层。
- 「点了没反应」类：先查 `onClick` 里有没有第二道判空 / 判门，再查 vm 有没有静默 `return`。
- 真机数据复原：测试搬走的文件必须用 WebDAV MOVE 搬回并核对两处目录列表；测试加的忽略 / 回收记录要清掉。

## 软删与扫描（r482，硬性）
- `softDeleteToRecycleBin` 是**纯记账**（文件不动、MediaStore 不改）。任何查 MediaStore 得出「手机侧有什么」的地方必须摘掉 `RecycleBinManager.loadRecycleBin()` 的 URI（`SyncCoordinator.excludedPhoneUris` + `PhoneMediaSource`，按 **URI** 摘副本，不按 Identity）。新增同类查询点同口径。

## 筛选 / 排序一致性（r361，硬性）
- 新增筛选维度必须同时挂两处 `FilterDock`（`CollectionScreen` 与 `AlbumViewScreen`），共享段放 `FilterDockSheet.kt`；选项由**未筛选**条目生成并 `remember`（不许组合期 O(N)）；数据没有该维度就返回 null 不显示该段。
- 时间读不到的条目**不参与任何时间档**（TimeBucket / month / year 同口径），各维度 AND 叠加。

## 视觉口径
- **LqColor token**：新页面一律 `LqColor.xxx(isDarkTheme)`，不再写深浅三元式；新角色要先在 `LqColor` 定义并同步 `LqColorTokenTest`。基准：浅背景 `#F2F2F7` / 深背景纯黑 / 主文字纯黑白 / 卡片白与 `#1C1C1E`。遗留 A9：引导/须知/个性化三页深背景仍是 `#1A1A1A`（r271 有意为之，动前问）。⚠️ 批量替换脚本**必须跳过 `LqColor.kt`**（否则 token 体变自递归）。
- **PageInsets**：顶栏下方内容用 `CONTENT_HORIZONTAL 20dp`；顶栏 `TOP_BAR_HORIZONTAL 8dp`；NAS 四清单 + 隔离区顶栏 `start=8 / end=11.3` + 返回箭头 `−4dp`（**不对称是光学补偿，别改回 8**）。改 `subtitle` 要同时改 7 处 `notice`，否则同页出现 20/16 两条线。
- **两端对齐**：`TextAlign.Justify` 对中文无效。用 `JustifySpacing` + `JustifiedNoteText`（每行单独 measure + 非末行叠加 letterSpacing；`bodySmall` 自带 0.4sp 要叠加而非覆盖）。末行 / 短文案不拉伸。
- **确认框**：全 App 只用 `LqConfirmDialog`（禁用 Material `AlertDialog`、禁复活 `TabulaDialog`），护栏 `LqConfirmDialogOnlyTest`。弹层不接七层玻璃质感。
- **ViewModeToggle** 是唯一共享实现（`MediaBrowser.kt`），全 App 同款；与首页 `ModeToggle` 是不同层级，别合并。
- **牌堆 LIVE 圆点**必须在底部元数据渐变**之后**声明（否则被渐变盖住），三处调用保持 `BottomEnd`。

## 液态玻璃（r483–r485）
- 模糊 **14dp**（26dp 会被拌成均匀色块）；白色只在边缘：上缘柔光 ≤0.16、亮边 ≤0.55；选中拇指半透明（白 0.62 + 0.6dp 亮边）。
- **lensing** 是定义性特征：`liquidglass/GlassRefraction.kt` AGSL，外 30% 带 UV 内移 7dp，`return content.eval(uv)` 保 alpha，API33 门禁 + `runCatching`。
- **renderEffect 顺序：内层折射、外层模糊**（反了会绕过模糊 ⇒ 变成没糊的透明片）。
- **采样偏移禁止用 `positionInRoot()`**（会被 `PredictiveBackContainer` 的绘制期 `translationX` 污染，动画后不回调）：用 `layerCoordinates.localPositionOf(selfCoords, Offset.Zero)`，且在**绘制期**求值，绘制用 `translate(-rel.x,-rel.y){ drawLayer(layer) }`。新增接玻璃的页面必须传 `onCoordinates`。护栏 `BackdropSampleOriginTest` 4 条。
- 判据：同位置相邻像素亮度差均值 `|dx|` 玻璃内应明显低于外部。

## NAS 数据口径
- **四清单计数**：`computeNasBacklogCounts` 不套整理范围/类型筛选，四格直接取 `currentBacklog` 各列表 size（整理范围只管牌堆）。护栏 `NasBacklogCountsCalcTest`。
- **四瓦片封面** = 清单里最新一条（nasOnly `lastModifiedMillis` / phoneOnly `takenAtMillis` 跳视频 / sizeMismatch `timeMillis` 跳视频），不是 `firstOrNull()`（报告按 key 排序，头部恒定 ⇒ 永远同一张）。`coverNasPaths` 4 条候选，全失败退图标，不留空白格。
- **图片 URL 一律 `NasEncoding.encode`**（`Uri.encode` 不编码 `( ) ! * '`，WebDAV 400）；404 时别落到 `loadVideoFrame`（MediaMetadataRetriever 卡 20s+），只有视频扩展名才抽帧，整条包 `withTimeoutOrNull(12s)`。
- **已浏览永久排除**：独立 `tabula_seen_keys.xml`，`RecommendationEngine` 入口用 `SeenKeysFilter.withoutSeen`（所有模式）；**绝不与 7/12/24 天冷却池混存**（r452 的「抽干清冷却重开」会把看过的放回来）。设置页入口在「浏览体验 → 推荐模式」下面，不单开分组。

## 牌堆（r452/r454）
- 左滑 = 「下一张」（`CardStack.kt`），不是删除；上滑才涉及删除。
- 随机漫步批次在**生成时**整批打冷却戳；可用为空 → 清冷却全库重抽；可用不足 → 从冷却补且**补回的也重新打戳**。改这块先看 `RandomWalkPickTest`。
- `DeckScreen` 寄存器 208；**每次动这个文件仍须装机实测**（r449 VerifyError，dexdump<255 不能当判据）。

## 环境与工具
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`（唯一稳定组合；其余取值 20s~6min 崩）。用 `python tools/lq_emu.py start/check`。⚠️ **进程必须由当前会话持有**（用后台任务直接跑 emulator，别用 `&` 或 python Popen 包装，否则脚本退出后被杀）。
- 真机无线调试：mDNS 名在每次命令间会掉线，**用固定 IP 端口**（`adb connect 192.168.6.189:45297`）并在每条命令开头重连 + 等 `device`。
- 位置参数要 `MSYS_NO_PATHCONV=1`；`adb push` 落盘用仓库内相对路径（`.shots/`），别写 `/tmp/`。
- 改主题：`run-as … sed -i s/LIGHT/DARK/ shared_prefs/tabula_prefs.xml`（sed 里别写 `<`/`>`），验完改回并核对。
- 出货：`python tools/lq_ship.py --name "…apk"` 出三件套 + dex 红线；固定动作走 `lq_probe.py` / `lq_env.py` / `lq_emu.py`。
