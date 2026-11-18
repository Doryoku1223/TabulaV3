# 两清项目长期约定（工作区级）

## 协作口径（硬性）
- **拍板一律选择题**：每项含「做什么 / 影响面 / 代价 / 风险 / 为什么」+ 标「（推荐）」，一次问完，答完才动代码；不许开放式提问、不许代选。方向不明先出方案。
- **任何修改前需用户确认**；UI 改动浅色 + 深色各跑一遍，纯逻辑 / 数据 / 文案不跑双主题。**没实测不许写「已修复」**；数字是快照，引用前当场重量。
- **跨页一致性**：浏览页 / 详情页 / 宫格 / 列表（尤其回收站、手机图集、NAS 清单）能力必须对齐；改一页要盘点同类页。数据模型 / 业务语义 / 安全红线导致做不到时**先问用户**，spec 写清「哪些对齐 / 哪些做不到 / 为什么」。牌堆、重复清理、图库瓦片只统一底层构件。
- 对话里新立的规则即时同步到 `liangqing-dev/SKILL.md` 与本文件。
- **交接文档**：出货轮订正文首所有过时数字（版本 / GATE / 设备 / 单测 / dex / APK / 队列），补当轮动态 + 切换 agent 快照；**历史轮「来路」里的旧数字不要改**。未完成事项唯一队列 = `docs/HANDOFF.md` 文首 P0/P1/P2/P3（§8 待办池是已销账历史，别从那取）。
- **改文首禁止跨段正则**（`## …· [^·]*·` 这类会吃到后文，r594 实测删掉过整块）：一律**按行索引只在前 40 行内替换**；`| 版本 |` 这类前缀在历史段也出现，全文件 `startswith` 会改坏历史。改完 `git diff --numstat` 核删除行数。

## dex 235 待砍（r602 交接，下一手第一优先级）
- **235 是 `SettingsScreenKt.SettingsScreen` 这**一个方法**的寄存器数**（不是文件级）。根因＝**54 个参数 + 973 行函数体**。`lq_ship.py` 只报类名不报方法名，定位要靠 dexdump 顺序扫 `name:` 后的 `registers:`。
- **拆主函数不调用的组件不会降这个数**：r601 把 `SectionHeader` 拆出去，235 一点没降。有效路径只有两条 —— ①减少主函数参数（方案 A：收进 3 个 `@Immutable` 状态对象，预计 →150–170）；②把主函数体切成**被它调用**的子函数（方案 C：六个分组各抽一个，注意搜索框 `query` 状态必须留在主函数）。
- **死代码 ≠ 降 dex**：`SettingsSliderItem`（76 行）确认无调用可删，但不降 235，别当成果汇报。
- 验收：dex ≤210（最低 ≤220）+ GATE 全绿 + 浅深双主题过设置主页与 4 个二级页，重点手测主题切换 / 玻璃强度滑块 / 已看过重置 / 搜索框输入。

## 顶栏与卡片几何（r601，硬性）
- **二级页顶栏只走 `LqTopBar`**（`ui/components/LqTopBar.kt`）：**56dp 高 / 左右 12dp / 标题居中 20sp 粗体**，返回 44dp 触摸区 + 24dp 图标，可选 `subtitle`（双行居中）与 `trailing` 槽。**禁止再手写 IconButton + Text**（护栏 `LqTopBarConsistencyTest` 断言 11 个二级页不许出现手写 `ArrowBack`、设置页必须有 5 处调用）。
- 唯一允许 `LqTopBarTitleAlignment.START`（左对齐）的场合：右侧常驻控件合计 >120dp（现为回收站：宫格切换 + ⋮ + 清空 ≈142dp，居中会撞副标题）。用 START 必须显式写 + 注明原因。
- **圆角口径**：分组卡 20dp、内嵌小卡 16dp、列表行卡 16dp；按钮 14/16dp、图标底块 8/10/12dp、进度条 2/4dp、胶囊 999dp **不参与统一**。`SectionHeader(title, textColor, trailingText)` 已拆到 `SettingsSectionHeader.kt`（`trailingText` 与标题同基线，右侧弱化说明用）。
- ⚠️ `SettingsScreenKt` dex 已到 **235**（余量 20）：再往该文件加行前先拆文件，别把红线顶穿。

## 通知与前台服务（r613，硬性）
- **前台服务类型决定通知长什么样**：`mediaPlayback` 会让系统（含小米 HyperOS）把通知按**音乐播放器**渲染（大卡片 + `00:00` 进度条 + 投屏图标）。纯展示型进度/状态通知一律用 **`specialUse`**（Android 14+ 要 `FOREGROUND_SERVICE_SPECIAL_USE` 权限 + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` 用途说明）。
- **`MediaSession + MediaStyle` 不是通用灵动胶囊**：只有 OPPO/一加/realme 会渲染成流体云，其它系统当音乐播放器。要通用就按 `Build.MANUFACTURER` 分流（`FluidCloudService.supportsLiveCapsule()`）。
- **小米「焦点通知/灵动通知」第三方调不了**（白名单能力）。能给小米用户的最好效果是「干净、点了回 App 的常驻通知」，不要承诺胶囊。
- 这个功能对外名字是 **「整理进度提醒」**，不许再写「模拟流体云」「ColorOS 上呈现为流体云」（护栏 `BatchProgressReminderTest` 钉死）。
- 改通知后必须**真机下拉通知栏截图**验证样式；`dumpsys notification` 只证明发了、不证明长什么样。点通知验证前先截图确认 y 坐标（第一条常是闹钟，容易点错 App）。

## 文档页与教程页（r602，硬性）
- **文档类三页（关于 / 支持 / 隐私政策）只走 `LqDocPage` + `lqDocBodyStyle()` / `lqDocHeadingStyle()`**：左右 20dp、正文 15sp·行高 24sp、小标题 17sp SemiBold、章节 20dp、段落 14dp。护栏 `LqDocPageConsistencyTest` 断言三页不许再直接写 `bodyMedium` / `titleMedium`。**容器传 `Color.Transparent`**（否则盖掉 `lqScreenBackground` 渐变）。
- 教程页有 **页码 N/4 + 底部「下一步」/末页「开始使用」**，与手势滑动共用 `pagerState`；别再退回「只有四个点 + 一行小字」。
- 统计页密度已对齐设置页（板块 20dp、相册行 ≈56dp）；`OpportunityRow` 带 hint 副行，竖 padding 保持 8dp 不要压。

## 设置页（r595 IA / r596 逐行搜索，硬性）
- **分组口径＝「你在改什么」，不按模块切**。现行 6 组：外观与显示 / 整理与手势 / 搜索与索引 / 备份与提醒 / 数据与存储 / 关于与帮助，单组 ≤7 行。
- **「实验室」已解散**（`LabScreen` + `AppScreen.LAB` 都删）：液态玻璃 → 外观与显示（行内 `badge="实验"`）；标签收纳 → `TagOrganizeScreen`（`AppScreen.TAG_ORGANIZE`）；模拟流体云 → 备份与提醒；桌面小组件 → 外观与显示。**别把「实验功能可能不稳定」整页免责话装回去**。快捷操作属「整理与手势」，不属显示设置。
- 组件层 iOS 26/27 口径：分区标题 **13sp / 常规字重 / 次要色 0.55 / 左缩 4dp**；分组卡圆角 **20dp**（r447 的 12dp 已作废）；行竖向 padding **11dp**（行高≈54dp）。
- **取底色一律 `lqCardColor(isDarkTheme)`**（或 `fillStrong`），别用玻璃态 `GlassSurface` —— 深色下几乎全透等于不存在（r595 搜索框踩过）。
- **搜索是逐行匹配**（r596，`ui/screens/SettingsRowSpec.kt`）：行是数据 `SettingsRowSpec(title, keys, content)`，`matching(query, vararg sectionKeys)` 三口径＝空查询全显 / 命中组标题整组 / 否则标题∪别名；分隔线由 `SettingsRows` 按**可见行相对位置**生成，**调用方禁止再手写 `Divider`**（筛掉一行就留悬空线）；行用 `key(title)` 保状态；说明文字必须挂在行 content 内，否则变孤儿。护栏 `SettingsRowSearchTest`。
- **搜索框外观**：填充 `fillStrong` + 1dp `fieldBorder` 描边（浅 `#E5E5EA`/`#D1D1D6`，深 `#2C2C2E`/`#3A3A3C`）。纯白填空在 `#F2F2F7` 页面底上只有 1.07:1 —— 没有系统阴影就必须自己画真能分界的描边。搜索框与首个标题间距 **28dp**（与其他板块同口径）。
- 设置页说明文字只有 **0.7（正文）/ 0.5（页脚）** 两档；0.25/0.3/0.4 只给禁用态与图标。

## 操作类按钮（r486，硬性）
- 界面 `onClick` **禁止**写 vm 已会判断的条件（`canCleanUp` / `canIsolateHere`）：复制后 vm 的拒绝回执发不出去，用户只看到「点了没反应」。
- 闸门只在 ViewModel；`cleanBacklog` 每条分支都给 `NasActionOutcome`（Done/Rejected），界面只 Toast + 按 `Done.keys` 摘项。**失败绝不提前摘项**。
- 清单页查看器必须按 `shown`（筛选+排序后）顺序构造：`CollectionScreen.onOpen` 第三参传显示顺序，四页用 `viewingOrder`。错位表现＝点第一格打开第 1865 张。
- 缓存态（`proposed == null`，冷启动后是常态）不可隔离：用 `CacheOnlyNotice` 写明原因 + 一键重扫。r594：点隔离＝**记意图 + 立即补扫**，扫完 `AutoIsolateResume.plan(pending, present)` 分续做/跳过，**跳过的必须进 Done 回执**。顺序先落 `Failed` 再起扫描（反过来会盖掉 `Scanning`）。

## 排查方法论
- 「数据不更新」先 logcat 证明数据层变没变；「点了没反应」先查 `onClick` 有无第二道判门，再查 vm 有无静默 `return`。
- **先查有没有系统浮层压在上面**（r550 连错三次）：MIUI「已连接无线调试」横幅占 y≈150–400，压住顶栏按钮，`input tap` 落到横幅会跳到系统设置；dump 只抓 App 层（按钮照样 `clickable=true`）、MotionEvent 也确实进了 App 窗口 ⇒ **证据齐≠结论对**。铁律：真机操作前先截图看浮层；长期调试 `heads_up_notifications_enabled 0`，**验完还原 1**。
- **判「此刻可见什么」优先 `screencap`**（dump 会抓到过渡/缓存节点）；但 **`screencap` 也会滞后**（r551/r596 都出现旧帧甚至旧版本画面）⇒ 判「在哪一页」用 `dumpsys activity | grep topResumedActivity` + **间隔 1 秒以上的两次 dump** 交叉验证，截图只用于看观感。**别把 dump + 截图塞进一条命令**（r509/r511 两次超时误触）。
- 判布局重叠要**等动画稳定（≥1.2s）**再截图（r511 抓到 `slideInVertically` 中间态误判）；组件上移后**所有点击坐标同步平移**。
- 判浮层遮挡要**量浮层可见外框 + 盘点底部所有固定元素并列 y 坐标表**（r511 只量按钮漏了 padding/shadow，条体实际低 81px；r512 又半盖计数文字）。空隙小于浮层高度时「调数值塞缝」不可能，只能拍板「完整盖住」或「隐藏其一」。
- 判「模糊生效」用 **A/B 关 `liquid_glass_lab_enabled` + 同主题同坐标平均相邻像素梯度**（r514：开 9.92 < 关 12.2 ＝生效）；**且必须排除前景文字**（r515 前景白大字主导高频，改量「只含背后文字带的灰度标准差」才见 17.96→11.53）。校验场景要选**背后有高对比文字/照片**的地方（首页胶囊背后纯色，验不出）。
- 死符号普查用**全仓 + 词边界正则**，别用单文件子串 count（`smoothstep`/`smoothstepFast` 包含关系会虚增命中）。`AboutScreen` 的 `isNewerVersion`/`fetchLatestRelease` 是 r508 挂账的更新链路，**不许当死符号清**。
- 真机导航先 dump 取实时坐标，别套历史常量（r515 旧坐标打偏进查看器）。真机测试搬走的文件必须 WebDAV MOVE 搬回并核对两处目录列表；测试加的忽略/回收记录要清掉。

## 本地索引与搜索（r544–r558）
- **两套独立可重建缓存库**：`ocr_index.db`（中文 OCR）、`vision_index.db`（图像标签 400+ 类），与 NAS 索引/特征缓存分库，清空不影响照片。设置入口同一页「**本地索引**」。
- **文字索引范围 = 除视频外全部手机照片**（r555 拍板，旧「只截图」作废；`isScreenshot` 已删，护栏禁止源码再出现），候选按 `dateTaken ?: dateModified` **倒序**（最近优先）。
- **两种搜索入口语义不同**：图库顶栏放大镜 → `PhotoSearchScreen` 全库搜（按相册分组）；相册内搜索框只过滤当前相册。
- **命中＝文件名 ∪ OCR key ∪ 场景标签 key**；视频三条都不参与。**排序三档**：文字(2) > 场景(1) > 仅文件名(0)，档内时间倒序；全库走 `PhotoSearchRanking`、相册内走 `buildAlbumPipeline.ordered`，**改一处必须同步另一处**。搜索态强制平铺（`groupPeriod = NONE`、Dock 隐藏「分组」），否则同月被切成两段冒重复组头。
- **中文搜场景必须过 `VisionQueryMap`**（模型只产英文，映射 60+ 词）；映射不到就不命中。召回只到 400 类粗粒度。
- **预算**：`DEFAULT_BUDGET` = **300**（原 40 跑不完）；场景 **200**；两个 ML Kit **串行跑**（并发发热）。
- **r557 自维护 + 防误删**：照片 `size` 变自动重跑；删照片清索引行（分批 500，SQLite 上限 999）。只有拿完整图库的 `MainActivity` 可传 `pruneMissing = true`（相册页传子集，护栏断言源码不许出现）；`PRUNE_MIN_TOTAL = 100` 兜底。
- **NAS 两套识别都没有**（只吃 MediaStore `allImages`，NAS 条目只有 URL）；NAS 清单搜索框文案是「按文件名搜索…」。
- 速度：OCR 约 40 张/秒（截图类小图）；真机 2.7 万张相机原图**文字独占 ≈2.8 张/秒、场景独占 ≈7.5 张/秒**，两路同跑 ≈4 张/秒。**只在 App 前台跑**（`MainActivity.onStop` 挂起防 ANR）。

## 视觉与文案口径
- **LqColor token**：一律 `LqColor.xxx(isDark)`，不写深浅三元式；新角色先定义并同步 `LqColorTokenTest`。基准：浅底 `#F2F2F7` / 深底纯黑 / 卡片白与 `#1C1C1E`。⚠️ 批量替换脚本**必须跳过 `LqColor.kt`**（否则自递归）。
- **PageInsets**：顶栏下方 `CONTENT_HORIZONTAL 20dp`；顶栏 `TOP_BAR_HORIZONTAL 8dp`；NAS 四清单 + 隔离区顶栏 `start=8 / end=11.3` + 箭头 `−4dp`（**不对称是光学补偿**）；改 `subtitle` 要同时改 7 处 `notice`。
- **`TextAlign.Justify` 对中文无效** ⇒ 说明段落一律 `JustifiedNoteText`（逐行 measure + 非末行叠加 letterSpacing；`bodySmall` 自带 0.4sp 要**叠加**不覆盖；末行/短文案不拉伸）。
- **确认框**只用 `LqConfirmDialog`（禁 Material `AlertDialog`、禁复活 `TabulaDialog`），护栏 `LqConfirmDialogOnlyTest`；弹层不接七层玻璃。
- **ViewModeToggle** 是唯一共享实现（`MediaBrowser.kt`），与首页 `ModeToggle` 不同层级不许合并；别把玻璃加回顶栏次要切换。
- 卡片内无图标分组的横线用 `GlassCardDivider`（左右 16dp）；**52dp 那版只给「图标+标题」设置项**。牌堆 LIVE 圆点必须在底部元数据渐变**之后**声明，三处 `BottomEnd`。
- **弹层底色只走 `lqSheetColor(isDark)`**（纯函数 `sheetSurfaceColor(isDark, glass)` 可单测）：深色 `#1C1C1E` 0.90、浅色白 0.84。原实现对深色也返白 0.72 + 白字 ⇒ 1.09:1。判「深色看不清」先量像素对比度（AA 小字 4.5:1），别凭目视。护栏 `SheetSurfaceColorTest`。

## 液态玻璃（r483–r487）
- 模糊 **14→18dp 随强度**（26dp 糊成色块）；白色只在边缘：上缘柔光 ≤0.16、亮边 ≤0.55；拇指白 0.62 + 0.6dp 亮边。
- **lensing**：`GlassRefraction.kt` AGSL，外 30% 带 UV 内移 7dp，`return content.eval(uv)` 保 alpha，API33 门禁 + `runCatching`。
- **blur 与 refraction 必须 `createChainEffect(blur, refraction)` 串一条，挂在与 `drawLayer` 同一 graphicsLayer 节点**；三层嵌套在真机根本没糊（子 layer 单独合成，外层采不到）。护栏 `GlassRefractionTest` / `GlassDockConsistencyTest`。
- 两枚底部胶囊共享 `GlassDockTokens`（`ModeToggle` + 7 页 `FilterDock`）；`legibilityColor` 磨砂可读底（浅 0.52..0.82 / 深 0.44..0.74，默认 0.67/0.59）垫在模糊之上、染色之下（0.48 挡不住背后图标）。
- **采样偏移禁用 `positionInRoot()`**（被 `PredictiveBackContainer` 绘制期 translationX 污染）：用 `layerCoordinates.localPositionOf(selfCoords, Offset.Zero)` 在**绘制期**求值，`translate(-rel.x,-rel.y){ drawLayer(layer) }`。新接玻璃的页面必须传 `onCoordinates`。护栏 `BackdropSampleOriginTest`。

## NAS 数据口径
- **四清单计数**：`computeNasBacklogCounts` 不套整理范围/类型，取 `currentBacklog` 各列表 size（范围只管牌堆）。护栏 `NasBacklogCountsCalcTest`。
- **四瓦片封面** = 清单**最新**一条（nasOnly `lastModifiedMillis` / phoneOnly `takenAtMillis` 跳视频 / sizeMismatch `timeMillis`），不是 `firstOrNull()`；`coverNasPaths` 4 条候选，全失败退图标。
- **图片 URL 一律 `NasEncoding.encode`**（`Uri.encode` 不编码 `( ) ! * '`）；404 别落 `loadVideoFrame`（卡 20s+），只视频扩展名抽帧，整条 `withTimeoutOrNull(12s)`。
- **已浏览永久排除**：独立 `tabula_seen_keys.xml`，`RecommendationEngine` 入口 `SeenKeysFilter.withoutSeen`（所有模式），**绝不与 7/12/24 天冷却池混存**。
- **幽灵条目（r487 硬性）**：文件已隔离/被删，但 `nas_dir_snapshot_file` 旧行没删 ⇒ 清单仍列 NAS 独有 ⇒ 缩略图 404 + MOVE 404 ⇒「不显示也删不掉」。隔离成功后必须 `scanSnapshots.invalidatePaths()`（删快照行 + 目录 mtime 置 0）+ `cache.removeNasOnly()`（只删 key 行，别整份重写刷新 savedAt）。清理判定只在 `NasStaleEntries`：所有副本确认缺失且目录都成功 `listDirectory`，探测失败/空目录记 unknown 保留整条，只删本地**NAS 零改动**。入口只挂 NAS 独有页；缓存态 `activeRoot == null` 是常态，核对用 `preferences.configuredPhotosRoot()`。

## 牌堆（r452/r454）
- 左滑 = 下一张（`CardStack.kt`），不是删除；上滑才涉删除。
- 随机漫步批次**生成时**整批打冷却戳；可用为空 → 清冷却全库重抽；不足 → 从冷却补且**补回也重打戳**。改前看 `RandomWalkPickTest`。
- `DeckScreen` 寄存器 208；**每次动这文件仍须装机实测**（r449 VerifyError，dexdump<255 不能当判据）。

## 账本与统计（r594）
- `CleanupStatsStore` 两个口径：**总数**（含升级前历史，`cleanup_stats` 两个 long）与**日档**（`CleanupLedger`，`yyyyMMdd:count:bytes;`，留 400 天）。**总数 ≥ 日档合计是正常**，禁止用差值反推某天。
- 「本周」从**周一**起算；区间比较靠 yyyyMMdd 单调性（跨年也成立）。只增不减（还原/彻底删除不回退）。
- NAS 隔离也记账；**字节只在零失败时记**（有失败不知搬走几项，宁少记不虚报）。

## 其他硬口径
- **软删（r482）**：`softDeleteToRecycleBin` 是**纯记账**（文件不动、MediaStore 不改）。查 MediaStore 得「手机侧有什么」的地方必须摘掉 `RecycleBinManager.loadRecycleBin()` 的 URI（`SyncCoordinator.excludedPhoneUris` + `PhoneMediaSource`，按 **URI** 摘，不按 Identity）。
- **筛选（r361）**：新维度必须同时挂 `CollectionScreen` 与 `AlbumViewScreen` 两处 `FilterDock`（共享段放 `FilterDockSheet.kt`）；选项由**未筛选**条目生成并 `remember`；数据没该维度返回 null 不显示该段。时间读不到的条目不参与任何时间档，各维度 AND 叠加。

## 环境与工具
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`（唯一稳定组合）；⚠️ **进程必须由当前会话持有**——直接后台跑 `emulator`，**别用 `python tools/lq_emu.py start` / `&` / Popen 包装**（r596 实测脚本退出即带走模拟器）；工具已跑完就 `adb devices` + `getprop sys.boot_completed` + `service check package` 三连确认（`package: not found` ＝ system_server 挂了，重启模拟器）。
- **本机 adb server 会在两条工具命令之间被回收**（每条命令都打印 `daemon not running`）⇒ 一条命令内自带 `adb start-server` 再操作；串名带 `(2)`/`(3)` 后缀 + 空格，**禁止 `awk $1`**，用 `grep _adb-tls-connect | sed 's/[[:space:]]*device[[:space:]]*$//'`。
- 真机无线调试两条通道：① `adb connect <ip>:<port>` 通就用固定端口；② 端口变（37129/38369…）且 `adb connect` 被 **10061 积极拒绝**（TLS 需配对）时，只能用 `adb mdns services` 的已配对 mDNS 名。r596 起经常只留 `offline` 条目 ⇒ **先探活再谈装机**。
- `MSYS_NO_PATHCONV=1` 用于**任何含 `/sdcard/...` 或 `/data/local/tmp/...` 的 adb 命令**（`uiautomator dump` / `exec-out cat` / `push` / `pm install`），否则 Git Bash 转成 Windows 路径直接失败。push 落盘可用仓库内 `.shots/`。
- 截图坐标：先读 PNG 头（`struct.unpack('>II', d[16:24])`）确认尺寸，`tap` 1:1 无需换算（真机 1200×2670、模拟器 1080×2400）。
- 改主题：`shared_prefs/tabula_prefs.xml` 写 `<string name="theme_mode">DARK</string>`（无该 key 时 sed 无效，需先让 App 写过一次），验完**必须改回 LIGHT**；debug 包用 `run-as com.liangqing.photos sed -i` 改。
- 出货 `python tools/lq_ship.py --name "…apk"`（含 dex 红线 + 文件名版本硬校验）；`lq_probe.py` / `lq_env.py` 走固定动作；`tools/lq_crop.py --px x0,y0,x1,y1 --scale N` 裁图，`decode()` 逐像素量测。
