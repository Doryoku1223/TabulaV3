# 两清长期约定（工作区级）

> 索引，非全集。判据在 `.workbuddy/skills/liangqing-dev/SKILL.md`，现状/队列见 `docs/HANDOFF.md` 文首。冲突以文档为准并回头改文档。

## 协作（硬性）
- 拍板一律**选择题**（做什么/影响面/代价/风险/原因 + 标「（推荐）」），一轮 ≤4 问，答完才动代码；不许开放式提问或代选。
- 改代码前需用户确认；UI 改动浅色+深色各跑（纯逻辑/数据/文案不跑）。**没实测不许写「已修复」**；数字是快照，引用前重量。
- 跨页一致性：浏览/详情/宫格/列表（回收站、手机图集、NAS 清单）能力对齐，改一页盘点同类页，做不到先问。牌堆/重复清理/图库瓦片只统一底层构件。
- HANDOFF 文首是唯一未完成队列（§8 是历史）；改文首禁跨段正则，只在前 40 行按行替换，改完 `git diff --numstat` 核删除行数。
- 已否决别再提：牌堆「下拖到底必须落在图集上才提交」。

## 响应式（r783–r796）
- 唯一来源 `LqResponsive.kt`，三档 COMPACT(<400)/REGULAR(400–599)/EXPANDED(≥600)：contentHorizontal 16/20/24、actionSize 40/44/44、actionGap 6/8/10、topBarSideGutter 40/52/52、rowValueMax 128/200/240、dialogWidth 280/320/360；contentMaxWidth 仅 EXPANDED=640。
- 宽屏补白**加在左右 padding 上**（天然对称，别套限宽 Box）：`wideSideGutter()=(屏宽−640)/2` 给文案页/卡片列表页；`deckSideGutter()=(屏宽−520)/2` 给牌堆顶栏（跟 `deckCardMaxWidth()` 走，**别用 640**）。
- `widthIn(max).fillMaxWidth()` 顺序不能反（反了 fillMaxWidth 把宽度钉成父约束，v609 白做）；`Modifier.lqContentWidth()` 必须是**顶层扩展**。
- 网格靠列数令牌铺满、不算漏页：`albumGridColumns()` EXPANDED 3 列；`photoGridColumns(user)` 宽屏只 +1 列、上限 8（相册内/回收站/搜索/四清单/隔离区同一口径）。
- 整页归类护栏 `LqResponsiveTest.every screen file is classified`：磁盘上每个 `*Screen.kt` 必须登记进 GUTTER/列数令牌/牌堆/居中页之一，新增未登记即红。
- 复查口径（r798，已完成、别重查）：网格页的 notice 条**与铺满的宫格同宽**，别单独按 640 收窄（会与宫格错位）；全源码没有 ≥300dp 写死宽度。
- 备用机 S10e 密度被覆盖成 540（物理 480）⇒ 1080/3.375=**320dp**，`<400` 覆盖 320/360/375/393。测完 `wm density 540`（`reset` 掉 480）。

## dex
- 数字是**单方法寄存器数**（`tools/lq_dex_audit.py --min 150`）；`lq_ship.py` 报的是**类**最高（该类只有一个巨型 @Composable）。加参数/加分支都抬。
- 降数只有两条有效：少参数（收进 `@Immutable` 状态对象）／把函数体切成**被主函数调用**的子函数。拆不被调用的组件、删死代码都不降数。
- 实测（r777 232→204）：抽一整块只读子树成私有 @Composable，参数全为值+回调、零状态写回；带状态写回先收进 `remember` holder。
- 抽子树参数含 `MutableMap`：lint `ComposeMutableParameters` 与 detekt `MutableParams` **两个 ID 都要写**。

## 归类（下滑整理，r776）
- 下滑归类=**复制**（`queueImageToAlbum`→`commitPendingArchive`→`addImageToSystemAlbum`），不需系统授权所以静默；移动链改 `RELATIVE_PATH` 要系统框逐张弹 ⇒ 不动。复制 ⇒ 必须有**清理原图**入口（`navArgs.onCleanupSourceImages`，计数 `MainActivity.pendingCleanupCount`）。
- `enableDownSwipeClassify` 只是内部布尔，**图集标签条必须由页面画**（`DeckTagModeArea`）。
- 归类回执 dwell **必须长于** `UndoSnackbar.duration`(3s)（靠 onDismiss 超时提交）；新回执 `receiptSeq += 1` 兼作 undoToken 与 dwell key；回执被顶掉时先把归档落地（`pendingClassify`）。
- 手势类功能别用「事后 dump」判定：归类态在同一次手势内进入（松手落 `albums[1]`，索引 0 是「新建」），看 `CardStackDebug` 日志 + MediaStore 增量。

## 隔离区 / 四清单
- `phoneCopyCount` 查 MediaStore **故意含 `IS_TRASHED`**；查不到 ⇒ 不弹空框但**必须给回执**（`restoreReceipt` 浮在查看器之上）。
- `viewerRemovedKeys` 须与清单对账（`viewerHidden = removed − 清单已有键`）；只对账回执摘除，**不对账 `nasPendingRemoval`**。
- **清单以磁盘为准**：任何「文件搬回原位」收尾都调 `repairBacklogFromDisk()`，早退分支也要先重扫。
- 要「立即」就按路径问磁盘：`mergeRestoredPaths` 逐文件 `stat()`（**Depth:0**）；**绝不用 `listDirectory` 确认单张**（Depth:1，Camera/ 单响应 13.9MB）。
- 「不立即呈现、过会儿又出现在正确位置」= 数据层最终对、缺通知/立即性，别往「算错了」查。
- 隔离区「待删」条被查看器整块盖住 ⇒ 队列非空自动退回宫格（`LaunchedEffect(vm.staged.size)`）；**按返回 `leaveWithCommit` 静默提交删除**（r358 拍板不改），退出只能 `am force-stop`。
- 还原也并回「大小不同」：对新增条目跑 `SizeMismatchDetector`，按 NAS 侧字节数当身份、**增量**补（整体重算会复活已隐藏配对）。
- `NasBacklogCache.complete` 装不下「哪种熔断」⇒ `complete = block == null`。

## 牌堆 / 整理范围
- `NasDeckScreen.onRestartBatch` 曾默认空实现（按钮能点没反应）；改完成页先确认参数真传了。
- 没货统一出口：清 seen 重开 → 仍没货放大到全局（`fallbackToGlobal()`）→ 才停完成页；**用户手点「开始整理」时不许替他放大**（`widenIfEmpty=false`）。
- 图库顶栏图标一律 `buttonBgColor`/`buttonIconColor`，不许硬编码色值。
- 左滑=下一张（不是删除），上滑才涉删除。随机漫步批次**生成时**整批打冷却戳。**每次动 `DeckScreen.kt` 仍须装机实测**（r449 VerifyError）。
- NAS 牌堆与手机牌堆同源四条：卡片外观/`SwipeableViewerOverlay`（含 EXIF）/手势（含 `BackHandler`）/元数据「日期·地点」（`NasDeckPlace.kt` 拉头 256KB→`ExifGps`，只开关打开时跑，视频不给）。
- detekt：@Composable 不许转发 VM（传 `urlFor`/`authHeader`）；回调进 `LaunchedEffect` 前 `rememberUpdatedState`。

## UI 几何（硬性）
- 二级页顶栏只走 `LqTopBar`（56dp 高/左右 12dp/标题居中 20sp 粗体/返回 44dp 触摸区+24dp 图标），禁手写 IconButton+Text（`LqTopBarConsistencyTest`）。唯一 START 左对齐＝回收站（右侧三件套 ≈142dp），须注明原因。
- 圆角：分组卡 20、内嵌小卡 16、列表行 16；按钮 14/16；图标底块 8/10/12；进度条 2/4；胶囊 999。
- 右值 `widthIn(max)`+`maxLines=1`+省略（`SettingsRowValueLayoutTest`）；`fillMaxWidth(fraction)` 是强制占百分比；标题 `weight(1f)`；「图标+标题+右值」一律 `SettingsItem`；行下说明缩进 `start=64.dp`。
- 判折行别目视：dump 文本 bounds 高，单行 47–64px、两行≈100px（1080/2.625），`>90` 即折。

## 设置页 / 文档页 / 按钮
- 分组＝外观与显示/整理与手势/搜索与索引/备份与提醒/数据与存储/关于与帮助，单组 ≤7 行（「实验室」已解散）。
- iOS 26/27 口径：分区标题 13sp/0.55/左缩 4dp；分组卡 20dp；行竖 padding 11dp（≈54dp）；说明只 0.7 正文/0.5 页脚两档。
- 取底色一律 `lqCardColor(isDark)`（或 fillStrong），别用 `GlassSurface`（深色几乎全透）。
- 逐行搜索 `SettingsRowSpec.matching(query, vararg sectionKeys)`；分隔线由 `SettingsRows` 生成（调用方禁手写）；行 `key(title)`；说明挂行 content 内（`SettingsRowSearchTest`）。搜索框 `fillStrong`+1dp fieldBorder（浅 #E5E5EA/#D1D1D6，深 #2C2C2E/#3A3A3C），与首标题间距 28dp。
- 文档三页只走 `LqDocPage`+`lqDocBodyStyle()`：左右 20dp、正文 15sp·24sp、小标题 17sp SemiBold、章节 20dp、段落 14dp；容器 `Color.Transparent`（`LqDocPageConsistencyTest`）。
- 按钮只走 `LqButton`：44dp 高/14 圆角/15sp SemiBold/左右 20dp，三档 Primary/Secondary/Text。NAS 页 `NasActionStyle` 高也 44。

## 统计页 / NAS 清单
- 密度对齐设置页（板块 20dp、相册行≈56dp）；`OpportunityRow` 带 hint 副行、竖 padding 8dp。板块间距只留 LazyColumn `spacedBy(24)`（item 内别叠 Spacer），分区标题与卡片同一 item。
- 可释放空间四行各自配色（橙/蓝/紫/青/绿）。相册行封面走 `AlbumStorageInfo.coverImageId`+`refreshAlbumCovers()` 每次进页重算，旧缓存退回图标。点相册行→图库同名相册：先 `Album.name` 再 `systemAlbumPath` 末段兜底，找不到 Toast。
- NAS 空清单不显示（`nasRows.any { count > 0 }`）。重复页筛选走 `FilterDock`；批量=「选择」+组头勾选+底部批量条；「整组都不要」二次确认+回执「一份未留」。大图「先出半张」根因 `prefixOnly=true`，别加回来。

## 通知 / 前台服务（r613）
- 前台服务类型决定通知长相：`mediaPlayback` 会被渲染成播放器；纯展示一律 `specialUse`（+`FOREGROUND_SERVICE_SPECIAL_USE`+`PROPERTY_SPECIAL_USE_FGS_SUBTYPE`）。
- `MediaSession+MediaStyle` 不是通用胶囊：只 OPPO/一加/realme 渲染流体云（`supportsLiveCapsule()`）；小米焦点通知第三方调不了。
- 对外名**「整理进度提醒」**，不许写「模拟流体云」（`BatchProgressReminderTest`）。改通知必须真机下拉截图，点通知前先截图确认 y。

## 操作类按钮 / 排查方法论
- 界面 `onClick` 禁写 vm 已判的条件（`canCleanUp`/`canIsolateHere`）——拒绝回执发不出去；闸门只在 VM，每条分支给 `NasActionOutcome`，失败绝不提前摘项。
- 清单页查看器按 `shown` 顺序构造（四页用 `viewingOrder`）。
- 缓存态（`proposed==null` 是常态）不可隔离：`CacheOnlyNotice` 写原因+一键重扫；点隔离=记意图+立即补扫，`AutoIsolateResume.plan` 分续做/跳过，先落 Failed 再起扫描。
- 「数据不更新」先 logcat 证明数据层；「点了没反应」先查 onClick 第二道判门再查 vm 静默 return。
- 先查系统浮层（MIUI 横幅 y≈150–400 吃 tap；三星「助手浮动菜单」固定右侧 y≈1334px 吃「隔离区」瓦片）：dump 只抓 App 层，`clickable=true` ≠ 结论对。操作前先截图；`heads_up_notifications_enabled 0` 验完还原 1。
- `screencap` 会滞后 ⇒ 判页面用 `topResumedActivity`+间隔 1s 两次 dump；别把 dump+截图塞一条命令；判重叠等 ≥1.2s。
- 判模糊 A/B 关 `liquid_glass_lab_enabled`+同坐标像素梯度，排除前景文字。
- 死符号普查用词边界正则（`smoothstep`/`smoothstepFast` 虚增）；`AboutScreen` 的 `isNewerVersion`/`fetchLatestRelease` 是更新链路，不许清。
- 真机导航先 dump 取实时坐标；搬走的文件 WebDAV MOVE 搬回并核对两处目录；测试加的忽略/回收记录清掉。

## 本地索引与搜索（r544–r558）
- 两库独立可重建：`ocr_index.db`（中文 OCR）、`vision_index.db`（400+ 类标签），与 NAS 索引分库。
- 范围=除视频外全部手机照片（`isScreenshot` 已删，护栏禁止再现），按 `dateTaken ?: dateModified` 倒序。
- 命中=文件名∪OCR∪场景标签；排序三档 文字(2)>场景(1)>仅文件名(0)，档内时间倒序；全库走 `PhotoSearchRanking`、相册内走 `buildAlbumPipeline.ordered`，**改一处同步另一处**。搜索态强制平铺。
- 中文场景过 `VisionQueryMap`（模型只产英文），映射不到不命中，召回只到 400 类粗粒度。
- 预算 `DEFAULT_BUDGET=300`/场景 200；两 ML Kit 串行；只在前台跑（`onStop` 挂起防 ANR）。
- 自动重跑：size 变；删照片清索引行（分批 500）；只有 MainActivity 传 `pruneMissing=true`（`PRUNE_MIN_TOTAL=100`）。NAS 两套都没有。
- 速度参考：2.7 万张，文字 ≈2.8 张/秒、场景 ≈7.5 张/秒、同跑 ≈4 张/秒。

## 视觉与文案
- `LqColor.xxx(isDark)`；新角色先定义并同步 `LqColorTokenTest`。浅底 #F2F2F7/深底纯黑/卡片白与 #1C1C1E。⚠️ 批量替换脚本**跳过 `LqColor.kt`**。
- PageInsets：顶栏下内容 20dp；顶栏 8dp；NAS 四清单+隔离区 `start=8/end=11.3`+箭头 `−4dp`；改 subtitle 同时改 7 处 notice。
- `TextAlign.Justify` 对中文无效 ⇒ 一律 `JustifiedNoteText`（末行不拉伸；`bodySmall` 自带 0.4sp 要叠加）。**外层不要 `fillMaxWidth`**（放进 Row 会把兄弟压成竖排）。
- 确认框只 `LqConfirmDialog`（`LqConfirmDialogOnlyTest`）；弹层底色只走 `lqSheetColor(isDark)`（`SheetSurfaceColorTest`），判深色先量对比度（AA 4.5:1）。
- `ViewModeToggle` 唯一实现在 `MediaBrowser.kt`（与首页 `ModeToggle` 不许合并）。无图标分组横线 `GlassCardDivider`；带图标设置项 `Divider(startPadding=52.dp)`。透明度只 0.7/0.5 两档，0.25/0.3/0.4 只用于禁用态与图标。
- 液态玻璃：模糊 14→18dp（26 糊成色块）；白只出现在边缘（上缘 ≤0.16、亮边 ≤0.55、拇指白 0.62+0.6dp）；lensing AGSL 外 30% 带 UV 内移 7dp + API33 门禁；blur 与 refraction **必须 `createChainEffect` 串一条**挂同一 graphicsLayer；两枚底部胶囊共享 `GlassDockTokens`；采样禁 `positionInRoot()`（被 `PredictiveBackContainer` 污染），用 `layerCoordinates.localPositionOf`；浅色玻璃陷阱：白系半透明会隐形，查「关闭态/未选中态/描边」。盘点见 `docs/GLASS-EDGE-CHECKLIST.md`。

## NAS 数据口径
- 四清单计数 `computeNasBacklogCounts` 不套范围/类型，取各列表 size；四瓦片封面=清单最新一条（非 firstOrNull）。
- 图片 URL 一律 `NasEncoding.encode`（`Uri.encode` 不编 `( ) ! * '`）；404 别落 `loadVideoFrame`（卡 20s+），只视频扩展名抽帧，整条 `withTimeoutOrNull(12s)`。
- 已浏览永久排除：独立 `tabula_seen_keys.xml`（`SeenKeysFilter.withoutSeen`），**绝不与 7/12/24 天冷却池混存**。
- 幽灵条目：隔离成功必须 `scanSnapshots.invalidatePaths()`+`cache.removeNasOnly()`。清理判定只在 `NasStaleEntries`（探测失败/空目录记 unknown 保留，只删 NAS 零改动）。
- 软删（r482）`softDeleteToRecycleBin` 纯记账；查 MediaStore 处必须按 **URI** 摘掉回收站条目（`excludedPhoneUris`+`PhoneMediaSource`）。
- 对齐抽查（r647/r649）：只提示不动作，必须「扫描并预览」后可用，拉不到记「未知」。`PhoneContentProbe` 恒失败（HANDOFF 0.0e④）。
- 无上传能力：`NasClient` 没有 PUT ⇒ 「把手机照片备份到 NAS」这个功能**不存在**，熔断只能靠用户手动备份，**绝不调低 80% 匹配率阈值**。

## 账本（r594）
- `CleanupStatsStore` 两口径：总数（含历史）与日档（`CleanupLedger`，400 天）。**总数 ≥ 日档合计正常**，禁差值反推某天。本周从周一起算；只增不减；NAS 隔离也记账，字节只在零失败时记。

## 环境与工具
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`；进程须当前会话持有（别 `&`/Popen）。起来后三连（`adb devices`+`sys.boot_completed`+`service check package`），冷启动等 ≥15s。**绝不 `-wipe-data`**。
- adb server 会被回收 ⇒ 一条命令内自带 `adb start-server`；串名带 `(2)`+空格，禁 `awk $1`；含 `/sdcard/...` 加 `MSYS_NO_PATHCONV=1`。真机无线 `adb connect ip:port`，10061 拒绝用 `adb mdns services` 现取端口。
- **截图铁律**：`adb exec-out screencap -p` 才是真分辨率；`adb shell screencap -p /sdcard/x.png`+pull 会缩到 1080×2400。点击坐标取 dump 的 `bounds` 中心；`uiautomator dump` 偶发留旧 `ui.xml` ⇒ 先 screencap 判态再信 dump。
- **别连按 `input keyevent 4`**：会退出 App 到系统页/别的应用。回上页用 `am start` 拉回或先 dump 确认。
- 改主题：`shared_prefs/tabula_prefs.xml` 的 `theme_mode`（无 key 时 sed 无效），验完改回；debug 包 `run-as com.liangqing.photos sed -i`。
- 出货 `python tools/lq_ship.py --name "…apk"`（dex 红线+文件名版本校验）；GATE 用 `cmd //c ".\gradlew.bat :app:testDebugUnitTest :app:detekt :app:lintDebug :app:assembleDebug"`（>5 分钟，后台+日志）。Gradle 只能 `cmd //c ".\gradlew.bat ..."`。
- 模拟器 NAS 真数据：`python tools/lq_mock_align.py prepare` → `node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`（lqtest/lqtest，`http://10.0.2.2:8645`）。
- detekt：无 modifier 的 @Composable 要 `@Suppress("ModifierMissing","ComposeModifierMissing")`；多顶层声明时文件名须与其中之一同名。
- 回执胶囊 3 秒（r781 起撤销窗口 6s），测「点撤销」写同一条命令。
- 常驻工具：`tools/lq_probe.py`/`lq_env.py`/`lq_ship.py`/`lq_u2.py`（U2 卡顿）/`gate.sh`。
- 备用机锁屏有凭据（r796/r798 两次）⇒ `wm dismiss-keyguard` 无效、`locksettings set-disabled` 需口令、锁屏上**没有 PIN 键盘**（只有「未检测到面部」）。**判据**=`dumpsys window|grep mDreamingLockscreen` 恒 true + `dumpsys trust` 里 `deviceLocked=1`；**`screencap` 0 字节不算证据**（熄屏也是 0 字节）。判「设备不可用」转代码/文档，别反复重试。
