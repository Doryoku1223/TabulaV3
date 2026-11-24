# 两清 · 子系统细则（从 MEMORY.md 拆出，动对应模块前必读）

> 分两类：①通知/索引/账本 ②**页面与数据口径**（r800 从 MEMORY.md 迁入，因注入被截断）。
> MEMORY.md 只留跨模块硬规则；这里放"动这个文件前必须知道"的细节。

## 通知 / 前台服务（r613）
- 前台服务类型决定通知长相：`mediaPlayback` 会渲染成播放器；纯展示一律 `specialUse`（+`FOREGROUND_SERVICE_SPECIAL_USE`+`PROPERTY_SPECIAL_USE_FGS_SUBTYPE`）。
- `MediaSession+MediaStyle` 不是通用胶囊：只 OPPO/一加/realme 渲染流体云（`supportsLiveCapsule()`）；小米焦点通知第三方调不了。
- 对外名**「整理进度提醒」**，不许写「模拟流体云」（`BatchProgressReminderTest`）。改通知必须真机下拉截图，点通知前先截图确认 y。

## 本地索引与搜索（r544–r558）
- 两库独立可重建：`ocr_index.db`（中文 OCR）、`vision_index.db`（400+ 类标签），与 NAS 索引分库。
- 范围=除视频外全部手机照片（`isScreenshot` 已删，护栏禁止再现），按 `dateTaken ?: dateModified` 倒序。
- 命中=文件名∪OCR∪场景标签；排序三档 文字(2)>场景(1)>仅文件名(0)，档内时间倒序；全库走 `PhotoSearchRanking`、相册内走 `buildAlbumPipeline.ordered`，**改一处同步另一处**。搜索态强制平铺。
- 中文场景过 `VisionQueryMap`（模型只产英文），映射不到不命中，召回只到 400 类粗粒度。
- 预算 `DEFAULT_BUDGET=300`/场景 200；两 ML Kit 串行；只在前台跑（`onStop` 挂起防 ANR）。
- 自动重跑：size 变；删照片清索引行（分批 500）；只有 MainActivity 传 `pruneMissing=true`（`PRUNE_MIN_TOTAL=100`）。NAS 两套都没有。
- 速度参考：2.7 万张，文字 ≈2.8 张/秒、场景 ≈7.5 张/秒、同跑 ≈4 张/秒。

## 账本（r594）
- `CleanupStatsStore` 两口径：总数（含历史）与日档（`CleanupLedger`，400 天）。**总数 ≥ 日档合计正常**，禁差值反推某天。本周从周一起算；只增不减；NAS 隔离也记账，字节只在零失败时记。

## UI 几何（硬性，r800 迁入）
- 二级页顶栏只走 `LqTopBar`（56dp 高/左右 12dp/标题居中 20sp 粗体/返回 44dp 触摸区+24dp 图标），禁手写 IconButton+Text（`LqTopBarConsistencyTest`）。唯一 START 左对齐＝回收站（右侧三件套 ≈142dp），须注明原因。
- 圆角：分组卡 20、内嵌小卡 16、列表行 16；按钮 14/16；图标底块 8/10/12；进度条 2/4；胶囊 999。
- 右值 `widthIn(max)`+`maxLines=1`+省略（`SettingsRowValueLayoutTest`）；`fillMaxWidth(fraction)` 是强制占百分比；标题 `weight(1f)`；「图标+标题+右值」一律 `SettingsItem`；行下说明缩进 `start=64.dp`。
- 判折行别目视：dump 文本 bounds 高，单行 47–64px、两行≈100px（1080/2.625），`>90` 即折。
- PageInsets：顶栏下内容 20dp；顶栏 8dp；NAS 四清单+隔离区 `start=8/end=11.3`+箭头 `−4dp`；改 subtitle 同时改 7 处 notice。

## 设置页 / 文档页 / 按钮 / 统计页
- 分组＝外观与显示/整理与手势/搜索与索引/备份与提醒/数据与存储/关于与帮助，单组 ≤7 行（「实验室」已解散）。
- iOS 26/27 口径：分区标题 13sp/0.55/左缩 4dp；分组卡 20dp；行竖 padding 11dp（≈54dp）；说明只 0.7 正文/0.5 页脚两档。取底色一律 `lqCardColor(isDark)`，别用 `GlassSurface`（深色几乎全透）。
- 逐行搜索 `SettingsRowSpec.matching(query, vararg sectionKeys)`；分隔线由 `SettingsRows` 生成（调用方禁手写）；行 `key(title)`；说明挂行 content 内（`SettingsRowSearchTest`）。搜索框 `fillStrong`+1dp fieldBorder（浅 #E5E5EA/#D1D1D6，深 #2C2C2E/#3A3A3C），与首标题间距 28dp。
- 文档三页只走 `LqDocPage`+`lqDocBodyStyle()`：左右 20dp、正文 15sp·24sp、小标题 17sp SemiBold、章节 20dp、段落 14dp；容器 `Color.Transparent`（`LqDocPageConsistencyTest`）。
- 按钮只走 `LqButton`：44dp 高/14 圆角/15sp SemiBold/左右 20dp，三档 Primary/Secondary/Text。NAS 页 `NasActionStyle` 高也 44。
- 统计页密度对齐设置页（板块 20dp、相册行≈56dp）；`OpportunityRow` 带 hint 副行、竖 padding 8dp。板块间距只留 LazyColumn `spacedBy(24)`，分区标题与卡片同一 item。
- 可释放空间四行各自配色（橙/蓝/紫/青/绿）。相册行封面走 `AlbumStorageInfo.coverImageId`+`refreshAlbumCovers()` 每次进页重算，旧缓存退回图标。点相册行→图库同名相册：先 `Album.name` 再 `systemAlbumPath` 末段兜底，找不到 Toast。
- NAS 空清单不显示（`nasRows.any { count > 0 }`）。重复页筛选走 `FilterDock`；批量=「选择」+组头勾选+底部批量条；「整组都不要」二次确认+回执「一份未留」。大图「先出半张」根因 `prefixOnly=true`，别加回来。

## 隔离区 / 四清单（r765–r776）
- `phoneCopyCount` 查 MediaStore **故意含 `IS_TRASHED`**；查不到 ⇒ 不弹空框但**必须给回执**（`restoreReceipt` 浮在查看器之上）。
- `viewerRemovedKeys` 须与清单对账（`viewerHidden = removed − 清单已有键`）；只对账回执摘除，**不对账 `nasPendingRemoval`**。
- **清单以磁盘为准**：任何「文件搬回原位」收尾都调 `repairBacklogFromDisk()`，早退分支也要先重扫。
- 要「立即」就按路径问磁盘：`mergeRestoredPaths` 逐文件 `stat()`（**Depth:0**）；**绝不用 `listDirectory` 确认单张**（Depth:1，Camera/ 单响应 13.9MB）。
- 「不立即呈现、过会儿又出现在正确位置」= 数据层最终对、缺通知/立即性，别往「算错了」查。
- 隔离区「待删」条被查看器盖住 ⇒ 队列非空自动退回宫格（`LaunchedEffect(vm.staged.size)`）；**按返回 `leaveWithCommit` 静默提交删除**（r358 拍板不改），退出只能 `am force-stop`。
- 还原也并回「大小不同」：新增条目跑 `SizeMismatchDetector`，按 NAS 侧字节数当身份、**增量**补（整体重算会复活已隐藏配对）。
- `NasBacklogCache.complete` 装不下「哪种熔断」⇒ `complete = block == null`。

## 归类（下滑整理，r776）
- 下滑归类=**复制**（`queueImageToAlbum`→`commitPendingArchive`→`addImageToSystemAlbum`），无需系统授权故静默；移动链改 `RELATIVE_PATH` 要逐张弹框 ⇒ 不动。复制 ⇒ 必须有**清理原图**入口（`navArgs.onCleanupSourceImages`，计数 `MainActivity.pendingCleanupCount`）。
- `enableDownSwipeClassify` 只是内部布尔，**图集标签条必须由页面画**（`DeckTagModeArea`）。
- 回执 dwell **必须长于** `UndoSnackbar.duration`(3s)（靠 onDismiss 超时提交）；`receiptSeq += 1` 兼作 undoToken 与 dwell key；回执被顶掉先把归档落地（`pendingClassify`）。
- 手势功能别用「事后 dump」判定：归类态在同一次手势内进入（松手落 `albums[1]`，索引 0 是「新建」），看 `CardStackDebug` 日志 + MediaStore 增量。

## NAS 数据口径
- 四清单计数 `computeNasBacklogCounts` 不套范围/类型，取各列表 size；四瓦片封面=清单最新一条（非 firstOrNull）。
- 图片 URL 一律 `NasEncoding.encode`（`Uri.encode` 不编 `( ) ! * '`）；404 别落 `loadVideoFrame`（卡 20s+），只视频扩展名抽帧，整条 `withTimeoutOrNull(12s)`。
- 已浏览永久排除：独立 `tabula_seen_keys.xml`（`SeenKeysFilter.withoutSeen`），**绝不与 7/12/24 天冷却池混存**。
- 幽灵条目：隔离成功必须 `scanSnapshots.invalidatePaths()`+`cache.removeNasOnly()`。清理判定只在 `NasStaleEntries`（探测失败/空目录记 unknown 保留，只删 NAS 零改动）。
- 软删（r482）`softDeleteToRecycleBin` 纯记账；查 MediaStore 处必须按 **URI** 摘掉回收站条目（`excludedPhoneUris`+`PhoneMediaSource`）。
- 对齐抽查（r647/r649）：只提示不动作，必须「扫描并预览」后可用，拉不到记「未知」。`PhoneContentProbe` 恒失败（HANDOFF 0.0e④）。
- 无上传能力：`NasClient` 无 PUT ⇒ 「把手机照片备份到 NAS」**不存在**，熔断只能靠用户手动备份，**绝不调低 80% 匹配率阈值**。

## 牌堆 / 整理范围
- `NasDeckScreen.onRestartBatch` 曾默认空实现（按钮能点没反应）；改完成页先确认参数真传了。
- 没货统一出口：清 seen 重开 → 仍没货放大到全局（`fallbackToGlobal()`）→ 才停完成页；**用户手点「开始整理」时不许替他放大**（`widenIfEmpty=false`）。
- 图库顶栏图标一律 `buttonBgColor`/`buttonIconColor`，不许硬编码色值。
- 左滑=下一张（不是删除），上滑才涉删除。随机漫步批次**生成时**整批打冷却戳。**每次动 `DeckScreen.kt` 仍须装机实测**（r449 VerifyError）。
- NAS 牌堆与手机牌堆同源四条：卡片外观/`SwipeableViewerOverlay`（含 EXIF）/手势（含 `BackHandler`）/元数据「日期·地点」（`NasDeckPlace.kt` 拉头 256KB→`ExifGps`，只开关打开时跑，视频不给）。
- 操作类按钮：界面 `onClick` 禁写 vm 已判的条件（`canCleanUp`/`canIsolateHere`）——拒绝回执发不出去；闸门只在 VM，每条分支给 `NasActionOutcome`，失败绝不提前摘项。清单页查看器按 `shown` 顺序构造（四页用 `viewingOrder`）。
- 缓存态（`proposed==null` 是常态）不可隔离：`CacheOnlyNotice` 写原因+一键重扫；点隔离=记意图+立即补扫，`AutoIsolateResume.plan` 分续做/跳过，先落 Failed 再起扫描。
