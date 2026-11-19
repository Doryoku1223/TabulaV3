# 两清项目长期约定（工作区级）

## 协作口径（硬性）
- **拍板一律选择题**：每项含「做什么 / 影响面 / 代价 / 风险 / 为什么」+ 标「（推荐）」，一次问完，答完才动代码。不许开放式提问、不许代选。
- **任何修改前需用户确认**；UI 改动浅色 + 深色各跑一遍，纯逻辑/数据/文案不跑双主题。**没实测不许写「已修复」**；数字是快照，引用前当场重量。
- **跨页一致性**：浏览页/详情页/宫格/列表（回收站、手机图集、NAS 清单）能力必须对齐，改一页要盘点同类页。做不到时先问用户，spec 写清「哪些对齐/哪些做不到/为什么」。牌堆、重复清理、图库瓦片只统一底层构件。
- 新规则即时同步到 `liangqing-dev/SKILL.md` 与本文件。
- **交接文档**：出货轮订正文首过时数字（版本/GATE/设备/单测/dex/APK/队列），历史轮「来路」里的旧数字不改。未完成事项唯一队列 = `docs/HANDOFF.md` 文首（§8 待办池是已销账历史）。
- **改文首禁止跨段正则**：一律**按行索引只在前 40 行内替换**（r594 跨段正则删掉过整块）；改完 `git diff --numstat` 核删除行数。

## dex 现状（r649 重量：自研最高 167 / 红线 255）
- **dex 数字是「单个方法」的寄存器数，不是文件的**。方法级量法：`python tools/lq_dex_audit.py --min 150`（`lq_ship.py` 只报最高类名）。
- **拆主函数不调用的组件不降数**（r601 拆 `SectionHeader` 白干）。有效路径只有两条：少参数（收进 `@Immutable` 状态对象）／把函数体切成**被它调用**的子函数（`query` 这类状态必须留在主函数）。死代码删了也不降数，别当成果汇报。

## UI 几何（硬性）
- **二级页顶栏只走 `LqTopBar`**：56dp 高 / 左右 12dp / 标题居中 20sp 粗体，返回 44dp 触摸区 + 24dp 图标，可选 `subtitle` 与 `trailing`。禁止手写 IconButton + Text（护栏 `LqTopBarConsistencyTest`）。唯一 `START` 左对齐＝回收站（右侧三件套 ≈142dp），必须显式写 + 注明原因。
- **圆角**：分组卡 20dp、内嵌小卡 16dp、列表行卡 16dp；按钮 14/16、图标底块 8/10/12、进度条 2/4、胶囊 999 **不参与统一**。
- **行布局（r649）**：`fillMaxWidth(fraction)` 是「强制占百分比」不是「最多占」—— r643 给设置行右值上 `fillMaxWidth(0.42f)` 导致「有空间却折两行」。右值口径＝`widthIn(max = 200.dp)` + `maxLines = 1` + 省略号，标题 `weight(1f)` + 单行省略兜底（护栏 `SettingsRowValueLayoutTest`）。
- **「图标 + 标题 + 右侧值」的行一律走 `SettingsItem`**，别手搓裸 `Row`（r649「对齐抽查」左边距 84 vs 其他 210）；行下说明/回执缩进 `start = 64.dp`（32 图标 + 16 间距 + 16 行内边距）。
- **判折行别靠目视**：`uiautomator dump` 取文本节点 bounds 高度，单行 47–64px、两行约 100px（1080 宽 / 2.625 密度），`>90` 就是折了。

## 设置页（r595 IA / r596 逐行搜索）
- **分组口径＝「你在改什么」**：外观与显示 / 整理与手势 / 搜索与索引 / 备份与提醒 / 数据与存储 / 关于与帮助，单组 ≤7 行。「实验室」已解散，别把整页免责话装回去。
- 组件层 iOS 26/27 口径：分区标题 13sp / 常规 / 次要色 0.55 / 左缩 4dp；分组卡 20dp；行竖 padding 11dp（行高≈54dp）。说明文字只有 0.7（正文）/0.5（页脚）两档。
- **取底色一律 `lqCardColor(isDarkTheme)`**（或 `fillStrong`），别用玻璃态 `GlassSurface`（深色下几乎全透）。
- **搜索是逐行匹配**（`SettingsRowSpec`）：`matching(query, vararg sectionKeys)`＝空查询全显／命中组标题整组／否则标题∪别名；分隔线由 `SettingsRows` 按可见行生成，**调用方禁止手写 `Divider`**；行用 `key(title)`；说明必须挂在行 content 内。护栏 `SettingsRowSearchTest`。
- 搜索框：`fillStrong` + 1dp `fieldBorder` 描边（浅 `#E5E5EA`/`#D1D1D6`，深 `#2C2C2E`/`#3A3A3C`），与首个标题间距 28dp。

## 文档页与教程页（r602）
- 文档三页（关于/支持/隐私政策）只走 `LqDocPage` + `lqDocBodyStyle()` / `lqDocHeadingStyle()`：左右 20dp、正文 15sp·行高 24sp、小标题 17sp SemiBold、章节 20dp、段落 14dp。**容器传 `Color.Transparent`**（否则盖掉 `lqScreenBackground` 渐变）。护栏 `LqDocPageConsistencyTest`。
- 教程页有页码 N/4 + 底部「下一步」/末页「开始使用」，与手势共用 `pagerState`。
- 统计页密度对齐设置页（板块 20dp、相册行 ≈56dp）；`OpportunityRow` 带 hint 副行，竖 padding 保持 8dp。

## 按钮与统计页（r650）
- **按钮只走 `LqButton`**（`ui/components/LqButton.kt` + `LqButtonTone.kt`）：**44dp 高 / 14dp 圆角 / 15sp SemiBold / 左右 20dp**，三档 Primary（实心，字色按底色亮度自动黑白）/ Secondary（浅底 + 实色描边）/ Text。**别再写 `Button` / `OutlinedButton` / `TextButton` 的默认样式**（r650 前设置里混着四种，高矮圆角全不一样）。NAS 页 `NasActionStyle` 高度也统一 44。
- **统计页板块间距**：LazyColumn `spacedBy(24)` **只保留这一层** —— 之前 item 内又叠 `Spacer(SectionGap≈28)`，实际 48dp 被用户报「间距有点大」。分区标题与它的卡片必须**同一个 item**，标题→卡片只留 `SectionHeader` 自带 7dp。
- **统计页图标**：可释放空间四行各自配色（橙/蓝/紫/青/绿），不许再全传 `accentColor`。相册行用 `AlbumStorageInfo.coverImageId`（扫描时取该相册最新一张）显示缩略图，**旧缓存无此字段 ⇒ 退回图标，需重扫一次**。
- **NAS 空清单不显示**：`nasRows.any { it.count > 0 }` 才渲染整段（含标题），0 项不再收成一行小字。
- **NAS 重复页筛选**：`NasDuplicateTypeFiltering.apply` 组内过滤，一组剩 <2 份整组隐藏。**大图「先出半张」根因是 `prefixOnly = true` 头部解码**（无内嵌缩略图的 JPEG 只解出上半），别再加回来。

## 通知与前台服务（r613）
- **前台服务类型决定通知长什么样**：`mediaPlayback` 会被系统（含小米 HyperOS）按**音乐播放器**渲染（大卡 + `00:00` 进度条 + 投屏）。纯展示型通知一律 `specialUse`（Android 14+ 要 `FOREGROUND_SERVICE_SPECIAL_USE` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`）。
- `MediaSession + MediaStyle` 不是通用灵动胶囊：只有 OPPO/一加/realme 渲染成流体云。按 `Build.MANUFACTURER` 分流（`FluidCloudService.supportsLiveCapsule()`）。
- 小米「焦点通知/灵动通知」第三方调不了（白名单），别承诺胶囊；能给的最好效果是「干净、点了回 App 的常驻通知」。
- 对外名字 **「整理进度提醒」**，不许再写「模拟流体云」「ColorOS 上呈现为流体云」（护栏 `BatchProgressReminderTest`）。
- 改通知必须**真机下拉通知栏截图**核对；`dumpsys notification` 只证明发了。点通知前先截图确认 y 坐标（第一条常是闹钟）。

## 操作类按钮（r486）
- 界面 `onClick` **禁止**写 vm 已会判断的条件（`canCleanUp`/`canIsolateHere`）：拒绝回执发不出去，用户只看到「点了没反应」。闸门只在 ViewModel，每条分支都给 `NasActionOutcome`（Done/Rejected），**失败绝不提前摘项**。
- 清单页查看器按 `shown`（筛选+排序后）顺序构造，四页用 `viewingOrder`（错位＝点第一格打开第 1865 张）。
- 缓存态（`proposed == null` 是常态）不可隔离：`CacheOnlyNotice` 写明原因 + 一键重扫。点隔离＝记意图 + 立即补扫，扫完 `AutoIsolateResume.plan` 分续做/跳过，**跳过的必须进 Done 回执**；顺序先落 `Failed` 再起扫描。

## 排查方法论
- 「数据不更新」先 logcat 证明数据层变没变；「点了没反应」先查 `onClick` 有无第二道判门，再查 vm 有无静默 `return`。
- **先查系统浮层**（MIUI 横幅占 y≈150–400，会吃掉 `input tap`）：dump 只抓 App 层、按钮照样 `clickable=true` ⇒ 证据齐≠结论对。真机操作前先截图；长期调试 `heads_up_notifications_enabled 0`，**验完还原 1**。
- **`screencap` 也会滞后**（抓过旧帧/旧版本画面）⇒ 判「在哪一页」用 `topResumedActivity` + 间隔 1s 的两次 dump 交叉验证，截图只看观感。**别把 dump + 截图塞进一条命令**（易超时）。判布局重叠要等动画稳定 ≥1.2s。
- 判浮层遮挡要量外框 + 盘点底部固定元素并列 y 坐标表；空隙小于浮层高度时只能拍板「完整盖住」或「隐藏其一」。
- 判「模糊生效」用 A/B 关 `liquid_glass_lab_enabled` + 同坐标平均相邻像素梯度，且**排除前景文字**；选背后有高对比内容的场景。
- 死符号普查用**全仓 + 词边界正则**（`smoothstep`/`smoothstepFast` 会虚增）。`AboutScreen` 的 `isNewerVersion`/`fetchLatestRelease` 是更新链路，不许当死符号清。
- 真机导航先 dump 取实时坐标；真机测试搬走的文件必须 WebDAV MOVE 搬回并核对两处目录；测试加的忽略/回收记录要清掉。

## 本地索引与搜索（r544–r558）
- **两套独立可重建库**：`ocr_index.db`（中文 OCR）、`vision_index.db`（图像标签 400+ 类），与 NAS 索引分库；设置入口「本地索引」。
- 文字索引范围＝**除视频外全部手机照片**（`isScreenshot` 已删，护栏禁止再出现），按 `dateTaken ?: dateModified` 倒序。
- 命中＝文件名 ∪ OCR key ∪ 场景标签 key；**排序三档**：文字(2) > 场景(1) > 仅文件名(0)，档内时间倒序；全库走 `PhotoSearchRanking`、相册内走 `buildAlbumPipeline.ordered`，**改一处必须同步另一处**。搜索态强制平铺（否则同月切两段冒重复组头）。
- 中文搜场景必须过 `VisionQueryMap`（模型只产英文）；召回只到 400 类粗粒度。
- 预算 `DEFAULT_BUDGET = 300`、场景 200；两个 ML Kit **串行**跑；**只在 App 前台跑**（`onStop` 挂起防 ANR）。
- 自维护 + 防误删：照片 size 变自动重跑；删照片清索引行（分批 500）；只有拿完整图库的 `MainActivity` 可传 `pruneMissing = true`，`PRUNE_MIN_TOTAL = 100` 兜底。NAS 两套识别都没有。
- 速度参考：真机 2.7 万张相机原图，文字约 2.8 张/秒、场景约 7.5 张/秒，同跑约 4 张/秒。

## 视觉与文案口径
- **LqColor token**：一律 `LqColor.xxx(isDark)`，新角色先定义并同步 `LqColorTokenTest`。浅底 `#F2F2F7` / 深底纯黑 / 卡片白与 `#1C1C1E`。⚠️ 批量替换脚本**必须跳过 `LqColor.kt`**。
- **PageInsets**：顶栏下内容 20dp；顶栏 8dp；NAS 四清单 + 隔离区 `start=8 / end=11.3` + 箭头 `−4dp`（**不对称是光学补偿**）；改 `subtitle` 同时改 7 处 `notice`。
- **`TextAlign.Justify` 对中文无效** ⇒ 说明段落一律 `JustifiedNoteText`（逐行 measure + 非末行叠 letterSpacing；`bodySmall` 自带 0.4sp 要**叠加**；末行不拉伸）。**它外层不要 `fillMaxWidth`**，否则放进 `Row` 会吃满宽度把兄弟节点压成竖排（r648/r649）。
- **确认框**只用 `LqConfirmDialog`（护栏 `LqConfirmDialogOnlyTest`）；弹层不接七层玻璃。**弹层底色只走 `lqSheetColor(isDark)`**（护栏 `SheetSurfaceColorTest`），判「深色看不清」先量对比度（AA 小字 4.5:1）。
- `ViewModeToggle` 是唯一共享实现（`MediaBrowser.kt`），与首页 `ModeToggle` 不同层级不许合并。卡片内无图标分组的横线用 `GlassCardDivider`。

## 液态玻璃（r483–r487）
- 模糊 14→18dp 随强度（26dp 糊成色块）；白色只在边缘：上缘 ≤0.16、亮边 ≤0.55；拇指白 0.62 + 0.6dp 亮边。
- **lensing**：`GlassRefraction.kt` AGSL，外 30% 带 UV 内移 7dp，`return content.eval(uv)` 保 alpha，API33 门禁 + `runCatching`。
- **blur 与 refraction 必须 `createChainEffect` 串一条，挂在与 `drawLayer` 同一 graphicsLayer 节点**（三层嵌套真机不糊）。护栏 `GlassRefractionTest` / `GlassDockConsistencyTest`。
- 两枚底部胶囊共享 `GlassDockTokens`；`legibilityColor` 磨砂底（浅 0.52..0.82 / 深 0.44..0.74）垫在模糊之上、染色之下。
- **采样偏移禁用 `positionInRoot()`**（被 `PredictiveBackContainer` 污染）：用 `layerCoordinates.localPositionOf(...)` 在**绘制期**求值。新接玻璃的页面必须传 `onCoordinates`。护栏 `BackdropSampleOriginTest`。
- **浅色玻璃陷阱**（踩过三次）：白系半透明（白轨道/白描边/灰字）会融进白玻璃卡而隐形，新增控件必须检查「关闭态 / 未选中态 / 描边」三处，用实色深底或深字分离。

## NAS 数据口径
- **四清单计数**：`computeNasBacklogCounts` 不套整理范围/类型，取 `currentBacklog` 各列表 size（护栏 `NasBacklogCountsCalcTest`）。四瓦片封面＝清单**最新**一条，不是 `firstOrNull()`。
- **图片 URL 一律 `NasEncoding.encode`**（`Uri.encode` 不编码 `( ) ! * '`）；404 别落 `loadVideoFrame`（卡 20s+），只视频扩展名抽帧，整条 `withTimeoutOrNull(12s)`。
- **已浏览永久排除**：独立 `tabula_seen_keys.xml`，入口 `SeenKeysFilter.withoutSeen`，**绝不与 7/12/24 天冷却池混存**。
- **幽灵条目**：隔离成功后必须 `scanSnapshots.invalidatePaths()` + `cache.removeNasOnly()`。清理判定只在 `NasStaleEntries`（探测失败/空目录记 unknown 保留整条，只删 NAS 零改动）。
- **软删（r482）**：`softDeleteToRecycleBin` 是纯记账（文件不动）。查 MediaStore 的地方必须按 **URI** 摘掉回收站条目（`excludedPhoneUris` + `PhoneMediaSource`）。
- **对齐抽查（r647/r649）**：只提示不动作；必须「扫描并预览」之后才可用；拉不到记「未知」不冒充一致。手机侧取样 `PhoneContentProbe` 目前恒失败（HANDOFF 0.0e④），改完删掉 `LqPhoneProbe`/`LqAudit` 临时日志。

## 统计页与 NAS 牌堆（r651，硬性）
- **相册封面不能只靠扫描写入**：`coverImageId` 只在扫描时写 ⇒ 旧缓存（升级前扫的）永远没有这个键、行首永远文件夹图标。现在 `StorageStatsManager.refreshAlbumCovers()` 在**每次进统计页**调用，复用图库瓦片同一个 `getAllBucketsWithInfo()`（「最新一张」）重算并回写缓存。行内加载走 `ImageRequest` + 固定缓存键 + `onError` 退回图标。
- **点统计页相册行 → 图库同名相册**：`StatisticsScreen(onOpenAlbum)` → MainActivity 先按 `Album.name` 匹配，再按 `systemAlbumPath` 末段兜底，找不到 Toast，不假装跳转。
- **NAS 牌堆与手机牌堆同源的四条**：卡片外观 / `SwipeableViewerOverlay`（含 EXIF 详情）/ 手势（左右翻、上下处置、`BackHandler` 返回退出）/ 元数据「日期 · 地点」。数据层仍是两个适配器（`ImageFile` vs WebDAV 字节），没有泛化 `DeckContent`。
- **NAS 卡片地点**：`ui/NasDeckPlace.kt` 拉文件头 256 KB → `ExifGps.read` → `CardPlaceResolver.placeNameFor`，只在「卡片显示地点」开关打开时跑；视频直言不给（GPS 在 moov）。
- **NAS 重复页筛选走 `FilterDock`**（与相册页同款胶囊+半屏面板），维度=类型+排序；批量=右上角「选择」+组头勾选+底部批量条；「整组都不要」必须二次确认且回执写「一份未留」。
- **detekt 两条硬规则**：① `@Composable` 不能把 VM 转发给子组件（改传 `urlFor`/`authHeader` 回调）；② 回调参数进 `LaunchedEffect` 前必须 `rememberUpdatedState`。

## 牌堆（r452/r454）
- 左滑＝下一张（`CardStack.kt`），不是删除；上滑才涉删除。
- 随机漫步批次**生成时**整批打冷却戳；可用为空→清冷却全库重抽；不足→从冷却补且补回也重打戳（看 `RandomWalkPickTest`）。
- **每次动 `DeckScreen.kt` 仍须装机实测**（r449 VerifyError，dexdump<255 不能当判据）。

## 账本与统计（r594）
- `CleanupStatsStore` 两口径：**总数**（含升级前历史）与**日档**（`CleanupLedger`，留 400 天）。**总数 ≥ 日档合计是正常**，禁止用差值反推某天。
- 「本周」从周一起算；只增不减；NAS 隔离也记账，**字节只在零失败时记**。

## 环境与工具
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`；⚠️ 进程必须由当前会话持有，**别用 `lq_emu.py start`/`&`/Popen**（脚本退出即带走模拟器）。起来后 `adb devices` + `getprop sys.boot_completed` + `service check package` 三连（`not found` ＝ system_server 挂了）。
- **adb server 会在两条命令之间被回收** ⇒ 一条命令内自带 `adb start-server`；串名带 `(2)` 后缀 + 空格，禁止 `awk $1`，用 `grep _adb-tls-connect | sed 's/[[:space:]]*device[[:space:]]*$//'`。
- 真机无线调试：`adb connect ip:port` 通就用；被 10061 拒绝（端口变了/需配对）时用 `adb mdns services` 现取端口。**先探活再谈装机**。
- `MSYS_NO_PATHCONV=1` 用于**任何含 `/sdcard/...` 或 `/data/local/tmp/...` 的 adb 命令**。
- 改主题：`shared_prefs/tabula_prefs.xml` 的 `theme_mode`（无 key 时 sed 无效），验完**必须改回**用户原值（真机常是 `SYSTEM`）。debug 包用 `run-as com.liangqing.photos sed -i`。
- 出货 `python tools/lq_ship.py --name "…apk"`（含 dex 红线 + 文件名版本校验）；GATE＝`./gradlew :app:testDebugUnitTest :app:detekt :app:lintDebug`，>5 分钟必须后台跑。
- 模拟器 NAS 可跑真数据：`python tools/lq_mock_align.py prepare` → `node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`（假凭据 lqtest/lqtest，App 配 `http://10.0.2.2:8645`）。
- **detekt 与 lint 是两条不同规则**：无 modifier 的 `@Composable` 要同时 `@Suppress("ModifierMissing", "ComposeModifierMissing")`；新文件多个顶层声明时文件名必须与其中之一同名（`MatchingDeclarationName`）。
