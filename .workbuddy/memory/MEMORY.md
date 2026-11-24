# 两清项目长期约定（工作区级）

> 本文件是**精简索引**；详细判据/踩坑在 `.workbuddy/skills/liangqing-dev/SKILL.md`，现状与队列在 `docs/HANDOFF.md` 文首。冲突以文档为准并回头改文档。新规则即时同步两处。

## 协作口径（硬性）
- **拍板一律选择题**：每项含「做什么/影响面/代价/风险/为什么」+ 标「（推荐）」，一次问完（≤4 问），答完才动代码。不许开放式提问、不许代选。
- **任何修改前需用户确认**；UI 改动浅色 + 深色各跑一遍，纯逻辑/数据/文案不跑双主题。**没实测不许写「已修复」**；数字是快照，引用前当场重量。
- **跨页一致性**：浏览页/详情页/宫格/列表（回收站、手机图集、NAS 清单）能力必须对齐，改一页盘点同类页。做不到先问用户，spec 写清「哪些对齐/哪些做不到/为什么」。牌堆、重复清理、图库瓦片只统一底层构件。
- **交接文档**：出货轮订正文首过时数字（版本/GATE/设备/单测/dex/APK/队列），历史轮旧数字不改。未完成事项唯一队列 = HANDOFF 文首（§8 待办池是历史）。**改文首禁止跨段正则**：按行索引只在前 40 行内替换；改完 `git diff --numstat` 核删除行数。

## dex（r649 重量：自研最高 167 / 红线 255）
- 数字是**单个方法的寄存器数**，非文件。量法 `python tools/lq_dex_audit.py --min 150`（`lq_ship.py` 只报最高类名）。
- 拆主函数不调用的组件不降数。有效路径只有：少参数（收进 `@Immutable` 状态对象）／把函数体切成**被它调用**的子函数（`query` 状态留主函数）。死代码删了也不降数。
- **两个指标别混**：`lq_ship` 报的是**类**最高（r777 起 `NasDeckScreenKt=204`）；`lq_dex_audit` 报的是**方法**寄存器（同一个数，因为那个类只有一个巨型 @Composable）。给大函数加参数/加分支会同时抬这两个数。
- 实测有效降数手法（r777 验证：232→204，一次抽 28 格）：把**一整块只读的子树**抽成被主函数调用的私有 `@Composable`（`NasDeckBottomArea`），参数全是值 + 回调，**零状态写回**。带状态写回的子树要先收进 `remember` holder 才划得来（`DeckLocalState` 那种）。

## 归类（下滑整理）语义（r776 定案）
- **下滑归类 = 复制**（`queueImageToAlbum`→`commitPendingArchive`→`addImageToSystemAlbum`）：新建自己的文件，**不需要系统授权**，所以能静默。移动链 `moveImageToBucket` 改 `RELATIVE_PATH` 须 `createWriteRequest` 系统框，逐张归类会逐张弹 ⇒ 不动。
- 复制 ⇒ 必须有**清理原图**入口，回调与图库顶栏橙色扫帚同一个（`navArgs.onCleanupSourceImages`），计数走 `MainActivity.pendingCleanupCount`（r776 前恒为默认 0，入口永不显示）。
- 牌堆归类 UI：`enableDownSwipeClassify` 只是 `SwipeableCardStack` 内部布尔，**图集标签条必须由页面画**（`DeckTagModeArea`）；只开开关不画条 = 下滑静默归 `albums[0]`。
- 归类回执 dwell **必须长于** `UndoSnackbar.duration`（3s）：它是靠 `onDismiss`（超时）才提交归档的，先清 `message` 等于把提交吞掉。新回执一律 `receiptSeq += 1` 当 `undoToken` **并当 dwell effect 的 key**，否则连续两条（尤其同一图集、文案相同）不重新计时。
- 延迟提交的回执**被别的回执顶掉时**必须先把归档落地（`pendingClassify` + 盯 message 的 effect），否则只入队不复制，等下一次归类才补上——表现是「归了、图集里没有」。
- 抽子树时若参数含 `MutableMap`：**lint 与 detekt 是两个 ID** —— lint(compose-lints)=`ComposeMutableParameters`，detekt(compose-rules)=`MutableParams`，两个都要写（r777 踩过；`DeckTagModeArea` 只挡了 lint）。

## 隔离区 / 四清单联动（r776 / r778）
- 「手机上也要恢复吗」判据 `phoneCopyCount` 查 MediaStore **故意含 `IS_TRASHED`**（`MediaRowSource.kt:27`）；查不到 ⇒ **不弹空框，但必须给回执**（`QuarantineViewModel.restoreReceipt`，在查看器之上浮胶囊 —— 查看器全屏会盖住页面 notice 槽）。
- 四清单的 `viewerRemovedKeys` 是页面级局部状态，**必须与清单对账**（`viewerHidden = viewerRemovedKeys - 清单已存在键`），否则撤销/还原后「文件回来了、列表看不见」。只对账回执摘除，**不对账 `nasPendingRemoval`**（乐观摘除期间清单未更新，一对账就抹掉）。
- **r778 定案：清单以磁盘为准，增量只是快速路径。** 任何「文件搬回原位」的收尾（撤销 / 隔离区还原 / 牌堆放回）都要调 `NasSyncViewModel.repairBacklogFromDisk()`（= `scanAndPlan(prune=false)`，前提是已 `invalidatePaths`，只重列相关目录）。原因：增量路径的料源随时可能取不到（留底被下次隔离覆盖、字节数缺失、`currentBacklog` 为 null），一旦取不到就永久缺一条、只能等 15 分钟节流。**早退分支（`restored.isEmpty()` / `base==null` / `merged===base`）也必须先重扫再 return。**
- **r779 升级：要「立即」就只能按路径问磁盘，整轮重扫只是兜底。** `mergeRestoredPaths(client, paths)` 逐文件 `NasClient.stat()`（**PROPFIND Depth:0**，几百字节）→ name/size/mtime 拼 `NasOnlyItem` → 并回清单。**绝不能用 `listDirectory` 确认单张**：它是 Depth:1，Camera/ 单响应实测 13.9MB。新接口给默认实现（退回父目录列表），测试假客户端不用改；`WebDavNasClient` 覆写 `Depth=0`。顺序：先路径合并，返回 0 才 `repairBacklogFromDisk()`。
- 用户实测句式值得记住：「不会立即呈现，但过一会儿又出现在正确的位置」= **数据层最终对、缺通知/立即性**，别再往「算错了」方向查。

## 牌堆「再来一组」与整理范围兜底（r778）
- `NasDeckScreen.onRestartBatch` 曾经是**默认空实现**（调用方没传）⇒ 完成页按钮能点但无反应。改牌堆完成页接线时先确认参数真的传了。
- 没货时的统一出口：清 seen 重开一局 → 仍没货则把**整理范围放大到全局**（手机=重置 `cleanupScope`；NAS=四类全选）→ 真没货才停完成页。图集/月份专清同款走 `fallbackToGlobal()`。**用户在整理范围页手点「开始整理」时不许替他放大**（传 `widenIfEmpty=false`）。
- 图库顶栏图标一律 `buttonBgColor` + `buttonIconColor`；不许硬编码 `0xFFFF9500` 之类（护栏断言写 `Color(0x...` 避免命中注释）。

## UI 几何（硬性）
- **二级页顶栏只走 `LqTopBar`**：56dp 高 / 左右 12dp / 标题居中 20sp 粗体，返回 44dp 触摸区 + 24dp 图标，可选 subtitle/trailing。禁手写 IconButton+Text（护栏 `LqTopBarConsistencyTest`）。唯一 START 左对齐＝回收站（右侧三件套 ≈142dp），须显式写+注明原因。
- **圆角**：分组卡 20dp、内嵌小卡 16dp、列表行卡 16dp；按钮 14/16、图标底块 8/10/12、进度条 2/4、胶囊 999 不参与统一。
- **行布局**：`fillMaxWidth(fraction)` 是强制占百分比非「最多占」。右值＝`widthIn(max=200.dp)`+`maxLines=1`+省略号，标题 `weight(1f)`+单行省略兜底（护栏 `SettingsRowValueLayoutTest`）。「图标+标题+右值」行一律走 `SettingsItem`，别手搓裸 Row；行下说明缩进 `start=64.dp`。
- **判折行别靠目视**：`uiautomator dump` 取文本 bounds 高度，单行 47–64px、两行约 100px（1080 宽/2.625 密度），`>90` 即折。

## 设置页（r595/r596）
- 分组＝「你在改什么」：外观与显示/整理与手势/搜索与索引/备份与提醒/数据与存储/关于与帮助，单组 ≤7 行。「实验室」已解散。
- iOS 26/27 口径：分区标题 13sp/常规/次要色 0.55/左缩 4dp；分组卡 20dp；行竖 padding 11dp（≈54dp）。说明只 0.7 正文 / 0.5 页脚两档。
- 取底色一律 `lqCardColor(isDark)`（或 fillStrong），别用 `GlassSurface`（深色下几乎全透）。
- 逐行搜索 `SettingsRowSpec.matching(query, vararg sectionKeys)`：空查询全显／命中组标题整组／否则标题∪别名；分隔线由 `SettingsRows` 按可见行生成，调用方禁手写 Divider；行用 `key(title)`；说明挂行 content 内（护栏 `SettingsRowSearchTest`）。搜索框 `fillStrong`+1dp fieldBorder（浅 #E5E5EA/#D1D1D6，深 #2C2C2E/#3A3A3C），与首标题间距 28dp。

## 文档页 / 教程页 / 按钮（r602/r650）
- 文档三页（关于/支持/隐私）只走 `LqDocPage`+`lqDocBodyStyle()`/`lqDocHeadingStyle()`：左右 20dp、正文 15sp·行高 24sp、小标题 17sp SemiBold、章节 20dp、段落 14dp；容器传 `Color.Transparent`。护栏 `LqDocPageConsistencyTest`。
- 教程页页码 N/4 + 底部「下一步」/末页「开始使用」，与手势共用 pagerState。
- **按钮只走 `LqButton`**（`LqButton.kt`+`LqButtonTone.kt`）：44dp 高/14dp 圆角/15sp SemiBold/左右 20dp，三档 Primary（字色按底色亮度自动黑白）/Secondary（浅底+实色描边）/Text。别写 Button/OutlinedButton/TextButton 默认样式。NAS 页 `NasActionStyle` 高也 44。

## 统计页与 NAS 清单（r650/r651）
- 密度对齐设置页（板块 20dp、相册行 ≈56dp）；`OpportunityRow` 带 hint 副行，竖 padding 8dp。
- 板块间距：LazyColumn `spacedBy(24)` **只保留这一层**（item 内别叠 Spacer）；分区标题与卡片同一 item，标题→卡片只留 `SectionHeader` 自带 7dp。
- 可释放空间四行各自配色（橙/蓝/紫/青/绿），别全传 accentColor。相册行用 `AlbumStorageInfo.coverImageId` 显示缩略图；**封面不能只靠扫描写入**：`StorageStatsManager.refreshAlbumCovers()` 每次进统计页调用，复用 `getAllBucketsWithInfo()` 重算回写；行内 `ImageRequest`+固定缓存键+`onError` 退回图标。旧缓存无此字段退回图标需重扫。
- 点统计页相册行→图库同名相册：`StatisticsScreen(onOpenAlbum)`→MainActivity 先按 `Album.name` 再按 `systemAlbumPath` 末段兜底，找不到 Toast。
- NAS 空清单不显示：`nasRows.any { it.count > 0 }` 才渲染整段（含标题）。
- NAS 重复页筛选走 `FilterDock`（同相册页），维度=类型+排序；批量=右上角「选择」+组头勾选+底部批量条；「整组都不要」二次确认且回执写「一份未留」。`NasDuplicateTypeFiltering.apply` 组内过滤，一组剩 <2 整组隐藏。大图「先出半张」根因 `prefixOnly=true` 头部解码，别加回来。

## 通知与前台服务（r613）
- 前台服务类型决定通知长相：`mediaPlayback` 会被按音乐播放器渲染（大卡+进度条+投屏）。纯展示型一律 `specialUse`（Android 14+ 要 `FOREGROUND_SERVICE_SPECIAL_USE`+`PROPERTY_SPECIAL_USE_FGS_SUBTYPE`）。
- `MediaSession+MediaStyle` 不是通用灵动胶囊：只有 OPPO/一加/realme 渲染流体云，按 `Build.MANUFACTURER` 分流（`FluidCloudService.supportsLiveCapsule()`）。小米「焦点通知」第三方调不了，别承诺胶囊。
- 对外名字**「整理进度提醒」**，不许写「模拟流体云」「ColorOS 上呈现为流体云」（护栏 `BatchProgressReminderTest`）。改通知必须真机下拉截图核对；点通知前先截图确认 y（第一条常是闹钟）。

## 操作类按钮（r486）
- 界面 `onClick` 禁写 vm 已判断的条件（`canCleanUp`/`canIsolateHere`）：拒绝回执发不出去。闸门只在 ViewModel，每条分支给 `NasActionOutcome`（Done/Rejected），失败绝不提前摘项。
- 清单页查看器按 `shown`（筛选+排序后）顺序构造，四页用 `viewingOrder`。
- 缓存态（`proposed==null` 常态）不可隔离：`CacheOnlyNotice` 写原因+一键重扫。点隔离＝记意图+立即补扫，扫完 `AutoIsolateResume.plan` 分续做/跳过，跳过的进 Done 回执；先落 Failed 再起扫描。

## 排查方法论
- 「数据不更新」先 logcat 证明数据层变没变；「点了没反应」先查 `onClick` 第二道判门，再查 vm 静默 return。
- **先查系统浮层**（MIUI 横幅 y≈150–400 吃 `input tap`）：dump 只抓 App 层、按钮 `clickable=true` ⇒ 证据齐≠结论对。真机操作前先截图；长期调 `heads_up_notifications_enabled 0`，**验完还原 1**。
- `screencap` 也会滞后 ⇒ 判「在哪一页」用 `topResumedActivity`+间隔 1s 两次 dump 交叉验证；别把 dump+截图塞一条命令；判重叠等动画稳定 ≥1.2s。
- 判浮层遮挡量外框+盘点底部固定元素列 y 表；空隙小于浮层只能拍板「完整盖住」或「隐藏其一」。
- 判模糊生效用 A/B 关 `liquid_glass_lab_enabled`+同坐标平均相邻像素梯度，排除前景文字，选高对比背景。
- 死符号普查用全仓+词边界正则（`smoothstep`/`smoothstepFast` 会虚增）。`AboutScreen` 的 `isNewerVersion`/`fetchLatestRelease` 是更新链路，不许当死符号清。
- 真机导航先 dump 取实时坐标；搬走的文件 WebDAV MOVE 搬回并核对两处目录；测试加的忽略/回收记录清掉。

## 本地索引与搜索（r544–r558）
- 两套独立可重建库：`ocr_index.db`（中文 OCR）、`vision_index.db`（图像标签 400+ 类），与 NAS 索引分库；设置入口「本地索引」。
- 文字索引范围＝**除视频外全部手机照片**（`isScreenshot` 已删，护栏禁止再出现），按 `dateTaken ?: dateModified` 倒序。
- 命中＝文件名∪OCR key∪场景标签 key；排序三档：文字(2)>场景(1)>仅文件名(0)，档内时间倒序；全库走 `PhotoSearchRanking`、相册内走 `buildAlbumPipeline.ordered`，**改一处同步另一处**。搜索态强制平铺（`groupPeriod=NONE`，Dock 隐藏分组）。
- 中文搜场景过 `VisionQueryMap`（模型只产英文）；映射不到不命中；召回只到 400 类粗粒度。
- 预算 `DEFAULT_BUDGET=300`、场景 200；两个 ML Kit 串行跑；只在 App 前台跑（`onStop` 挂起防 ANR）。
- 自维护：照片 size 变自动重跑；删照片清索引行（分批 500）；只有 MainActivity 可传 `pruneMissing=true`，`PRUNE_MIN_TOTAL=100` 兜底。NAS 两套都没有。
- 速度参考：2.7 万张相机原图，文字约 2.8 张/秒、场景约 7.5 张/秒，同跑约 4 张/秒。

## 视觉与文案口径
- LqColor token 一律 `LqColor.xxx(isDark)`，新角色先定义并同步 `LqColorTokenTest`。浅底 #F2F2F7/深底纯黑/卡片白与 #1C1C1E。⚠️ 批量替换脚本**跳过 `LqColor.kt`**。
- PageInsets：顶栏下内容 20dp；顶栏 8dp；NAS 四清单+隔离区 `start=8/end=11.3`+箭头 `−4dp`（光学补偿）；改 subtitle 同时改 7 处 notice。
- `TextAlign.Justify` 对中文无效 ⇒ 说明段落一律 `JustifiedNoteText`（逐行 measure+非末行叠 letterSpacing；`bodySmall` 自带 0.4sp 要叠加；末行不拉伸）。**外层不要 `fillMaxWidth`**（放进 Row 会吃满宽度把兄弟压成竖排）。
- 确认框只用 `LqConfirmDialog`（护栏 `LqConfirmDialogOnlyTest`）；弹层不接七层玻璃，底色只走 `lqSheetColor(isDark)`（护栏 `SheetSurfaceColorTest`），判深色看不清先量对比度（AA 小字 4.5:1）。
- `ViewModeToggle` 唯一共享实现（`MediaBrowser.kt`），与首页 `ModeToggle` 不同层级不许合并。卡片内**无图标**分组横线用 `GlassCardDivider`；**带图标**设置项用 `Divider(startPadding=52.dp)`。说明透明度只 0.7 正文/0.5 页脚，0.25/0.3/0.4 只用于禁用态与图标。多行说明一律 `JustifiedNoteText`，居中短句不做。

## 液态玻璃（r483–r487）
- 模糊 14→18dp 随强度（26dp 糊成色块）；白色只在边缘：上缘 ≤0.16、亮边 ≤0.55；拇指白 0.62+0.6dp 亮边。
- lensing：`GlassRefraction.kt` AGSL，外 30% 带 UV 内移 7dp，`return content.eval(uv)` 保 alpha，API33 门禁+`runCatching`。
- blur 与 refraction 必须 `createChainEffect` 串一条，挂与 `drawLayer` 同一 graphicsLayer 节点（三层嵌套真机不糊）。护栏 `GlassRefractionTest`/`GlassDockConsistencyTest`。
- 两枚底部胶囊共享 `GlassDockTokens`；`legibilityColor` 磨砂底（浅 0.52..0.82/深 0.44..0.74）垫在模糊之上、染色之下。
- 采样偏移禁 `positionInRoot()`（被 `PredictiveBackContainer` 污染）：用 `layerCoordinates.localPositionOf(...)` 在绘制期求值。新接玻璃页面必须传 `onCoordinates`。护栏 `BackdropSampleOriginTest`。
- **浅色玻璃陷阱**：白系半透明会融进白玻璃卡隐形，新增控件检查「关闭态/未选中态/描边」三处，用实色深底或深字分离。
- 收边盘点见 `docs/GLASS-EDGE-CHECKLIST.md`（G-01…G-09 + 待拍板三项），只盘点不改代码。

## NAS 数据口径
- 四清单计数：`computeNasBacklogCounts` 不套整理范围/类型，取 `currentBacklog` 各列表 size（护栏 `NasBacklogCountsCalcTest`）。四瓦片封面＝清单最新一条，非 `firstOrNull()`。
- 图片 URL 一律 `NasEncoding.encode`（`Uri.encode` 不编码 `( ) ! * '`）；404 别落 `loadVideoFrame`（卡 20s+），只视频扩展名抽帧，整条 `withTimeoutOrNull(12s)`。
- 已浏览永久排除：独立 `tabula_seen_keys.xml`，入口 `SeenKeysFilter.withoutSeen`，**绝不与 7/12/24 天冷却池混存**。
- 幽灵条目：隔离成功必须 `scanSnapshots.invalidatePaths()`+`cache.removeNasOnly()`。清理判定只在 `NasStaleEntries`（探测失败/空目录记 unknown 保留整条，只删 NAS 零改动）。
- 软删（r482）：`softDeleteToRecycleBin` 纯记账（文件不动）。查 MediaStore 处必须按 **URI** 摘掉回收站条目（`excludedPhoneUris`+`PhoneMediaSource`）。
- 对齐抽查（r647/r649）：只提示不动作；必须「扫描并预览」后可用；拉不到记「未知」不冒充一致。`PhoneContentProbe` 目前恒失败（HANDOFF 0.0e④），改完删掉 `LqPhoneProbe`/`LqAudit` 临时日志。

## 统计页 NAS 牌堆（r651，硬性）
- NAS 牌堆与手机牌堆**同源四条**：卡片外观/`SwipeableViewerOverlay`（含 EXIF 详情）/手势（左右翻、上下处置、`BackHandler` 返回退出）/元数据「日期 · 地点」。数据层仍两适配器（`ImageFile` vs WebDAV 字节），没有泛化 `DeckContent`。
- NAS 卡片地点：`ui/NasDeckPlace.kt` 拉文件头 256 KB→`ExifGps.read`→`CardPlaceResolver.placeNameFor`，只在「卡片显示地点」开关打开时跑；视频直言不给（GPS 在 moov）。
- detekt 两条硬规则：① `@Composable` 不能把 VM 转发给子组件（改传 `urlFor`/`authHeader` 回调）；② 回调参数进 `LaunchedEffect` 前必须 `rememberUpdatedState`。

## 牌堆（r452/r454）
- 左滑＝下一张（`CardStack.kt`），不是删除；上滑才涉删除。
- 随机漫步批次**生成时**整批打冷却戳；可用为空→清冷却全库重抽；不足→从冷却补且补回也重打戳（看 `RandomWalkPickTest`）。
- **每次动 `DeckScreen.kt` 仍须装机实测**（r449 VerifyError，dexdump<255 不能当判据）。

## 账本与统计（r594）
- `CleanupStatsStore` 两口径：总数（含升级前历史）与日档（`CleanupLedger`，留 400 天）。**总数 ≥ 日档合计正常**，禁止用差值反推某天。
- 「本周」从周一起算；只增不减；NAS 隔离也记账，字节只在零失败时记。

## 环境与工具
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`；进程必须由当前会话持有，别用 `lq_emu.py start`/`&`/Popen。起来后 `adb devices`+`getprop sys.boot_completed`+`service check package` 三连（`not found`＝system_server 挂了）；冷启动等 ≥15s 再输入。**绝不 `-wipe-data`**。
- adb server 会在两条命令间被回收 ⇒ 一条命令内自带 `adb start-server`；串名带 `(2)` 后缀+空格，禁 `awk $1`，用 `grep _adb-tls-connect | sed 's/[[:space:]]*device[[:space:]]*$//'`。含 `/sdcard/...`、`/data/local/tmp/...` 的 adb 命令加 `MSYS_NO_PATHCONV=1`。
- 真机无线：`adb connect ip:port` 通就用；10061 拒绝用 `adb mdns services` 现取端口。先探活再谈装机。
- 改主题：`shared_prefs/tabula_prefs.xml` 的 `theme_mode`（无 key 时 sed 无效），验完**改回原值**（真机常 SYSTEM）。debug 包用 `run-as com.liangqing.photos sed -i`。
- 出货 `python tools/lq_ship.py --name "…apk"`（dex 红线+文件名版本校验）；GATE 用 `cmd //c ".\gradlew.bat :app:testDebugUnitTest :app:detekt :app:lintDebug"`（>5 分钟必须后台+日志）。Gradle 只能 `cmd //c ".\gradlew.bat ..."`（`/c` 后台会卡死，不带 `.\` 报错）。
- 模拟器 NAS 真数据：`python tools/lq_mock_align.py prepare` → `node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`（假凭据 lqtest/lqtest，App 配 `http://10.0.2.2:8645`）。
- detekt 两条：无 modifier 的 `@Composable` 同时 `@Suppress("ModifierMissing","ComposeModifierMissing")`；新文件多个顶层声明时文件名须与其中之一同名（`MatchingDeclarationName`）。
- 截图 1080×2400，缩 1/3 看、坐标 ×3 tap。回执胶囊只 3 秒，测「点撤销」swipe+tap 写同一命令间隔 ≤1.5s。`uiautomator dump` 偶发留旧 `/sdcard/ui.xml` ⇒ 先 screencap 判态再信 dump。
- 常驻工具：`tools/lq_probe.py`（导航+截图+dump+量墨迹）/`tools/lq_env.py`（check/theme/mdns/ui）/`tools/lq_ship.py`（APK+aapt2+18 dex dexdump）/`tools/lq_u2.py`（U2 卡顿）/`gate.sh`（机器门禁）。
