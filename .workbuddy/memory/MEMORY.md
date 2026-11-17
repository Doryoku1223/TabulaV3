# 两清项目长期约定（工作区级）

## 协作口径（硬性）
- **拍板一律选择题**：每项含「做什么 / 影响面 / 代价 / 风险 / 为什么」+ 标「（推荐）」，一次问完，答完才动代码；不许开放式提问、不许代选。方向不明先出方案 + 效果图。
- **跨页一致性**：各处浏览页 / 详情页 / 宫格图 / 列表图一定要统一，特别是回收站、手机图集、NAS 清单。改任一页能力必须盘点同类页并对齐；因数据模型 / 业务语义 / 安全红线做不到统一时**先问用户**，spec 写清「哪些已对齐 / 哪些做不到 / 为什么」。结构本质不同页（牌堆、重复清理、图库瓦片）只统一底层构件。
- **没实测不许写「已修复」**；数字是快照，引用前当场重量；准确性绝对优先。
- 任何修改前需用户明确确认；UI 改动跑浅色 + 深色各一遍，纯逻辑 / 数据 / 文案不跑双主题。
- 对话里新立的规则，即时同步到 `liangqing-dev` 的 `SKILL.md` 与本文件。
- 交接文档：出货轮订正文首**所有**过时数字（版本 / GATE / 设备 / 单测 / dex / APK / spec 号 / 队列），补当轮动态 +「切换 agent 快照」（含未完成事项总表）；历史轮「来路」里的旧数字不要改。**未完成事项唯一队列 = `docs/HANDOFF.md` 文首快照的 P0/P1/P2/P3**（§8 待办池全是已销账历史，别从那里取队列）。

## 操作类按钮（r486，硬性）
- 界面 `onClick` **禁止**再写 vm 已会判断的条件（`canCleanUp` / `canIsolateHere` 之类）：一旦复制，vm 的拒绝回执发不出去，用户只看到「点了没反应」。
- 闸门只在 ViewModel；`cleanBacklog` 每条分支都给 `NasActionOutcome`（`Done`/`Rejected`），界面只 Toast + 按 `Done.keys` 摘项。**失败绝不提前摘项**。
- 清单页查看器必须按 `shown`（筛选+排序后）顺序构造：`CollectionScreen.onOpen` 第三参传显示顺序，四页（NAS 独有 / 手机独有 / 大小不同 / 隔离区）用 `viewingOrder`。错位表现：点第一格打开第 1865 张。
- 缓存态（`proposed == null`，冷启动后是**常态**）不可隔离：页面用 `CacheOnlyNotice` 写明原因 + 一键重扫，不许静默。

## 排查方法论
- 「数据不更新」类**先 logcat 打数据层日志证明数据变没变**；「点了没反应」类先查 `onClick` 有没有第二道判门，再查 vm 有没有静默 `return`。
- 判「模糊有没有生效」看**背后文字还读不读得出来**，别只看锐度数字（r484 的 2:1 是染色/边缘假象）。
- **「点了没反应」先查有没有系统浮层压在上面，别急着怀疑代码**（r550 连错三次）：MIUI 的「已连接到无线调试」横幅占 y≈150–400，正好压住顶栏按钮/搜索框；`input tap` 落在横幅上会**跳到系统设置页**，看着像 App 自杀。`uiautomator dump` 只抓 App 层节点（顶栏按钮照样 `clickable=true`）、logcat 里 MotionEvent 也确实进了 App 窗口 —— **证据齐≠结论对**，因为 dump 看不见系统浮层窗口。铁律：真机操作前先 `screencap` 看一眼有没有浮层；长期调试先 `settings put global heads_up_notifications_enabled 0`，**验完还原为 1**。
- **判「此刻某物是否可见」一律用 `screencap` 截图，不用 `uiautomator dump`**（r510 实测 dump 会抓到「完成页」缓存/过渡节点，同刻截图却是牌堆）；做时序判据前先单次触发建立基线。验撤销条 3 秒窗口要 1 秒内直点已知坐标，别把 dump+截图塞进同一条命令（r509/r511 两次超时误触）。**反过来也成立：`screencap` 自己也会滞后**（r551 点开索引页后连续两张截图还是设置页，同刻 dump 已是索引页）⇒ 判「现在在哪一页」用 `dumpsys activity | grep topResumedActivity` + **两次间隔 1 秒以上的 dump** 交叉验证，截图只用于看观感。
- **判「布局是否重叠」要等滑入动画稳定（约 1.2s）再截图**：r511 深色 0.5s 帧抓到 `slideInVertically` 中间态，条正经过胶囊，看着像又叠在一起；1.2s 稳定态才是真相。组件上移后**所有点击坐标要同步平移**（50dp→(764,2358)、90dp→(764,2238)、74dp→(764,2286)），否则撤销点空会留软删。
- **判「浮层是否遮挡」必须量浮层可见外框、并盘点底部所有固定元素**：r511 只量 144×144 撤销按钮就宣布达标，漏了 `Row.padding(14dp)` + 外层 `Box.padding(16dp)` + `shadow(12dp)`，条体实际底边比按钮低 81px ⇒ 用户报「还是遮挡」。r512 修好胶囊后又半盖「X 张待整理」——因为没把**卡片元数据 / 计数文字 / 胶囊**三者一起列 y 坐标。**先把所有元素 y 范围列成表，再决定浮层落点**；当两个元素之间空隙小于浮层高度时，「调数值塞进空隙」不可能，只能拍板「完整盖住」或「隐藏其一」（r513 用户选完整盖住，74dp 定稿）。
- **死符号普查要用「全仓 + 词边界正则」计数，别用单文件子串 `count`**：`smoothstep`/`smoothstepFast`、`smootherstep`/`smootherstepFast` 的包含关系会虚增命中，把真死符号判成活跃（r514 自纠）。`AboutScreen` 的 `isNewerVersion`/`fetchLatestRelease` 是 r508 挂账保留的更新检查链路，**不许当死符号清**。
- **验玻璃模糊必须找「背后有高对比文字/照片」的场景**：首页 ModeToggle 背后是纯色，糊没糊都看不出来，r487 在这里验收通过 ≠ 全 app 通过（r514 实锤）。 checklist = 清单页 FilterDock（背后照片网格）+ 筛选抽屉展开态 + 浅深双主题 + 等 1.5s 动画稳定。r514 在深色清单页仍读出背后缩略图文字、抽屉两态透出网格 ⇒ 登记 D11。强度链路是否活着用像素差分判（i0→i100 平均通道差 6.29 / 49.3% 变化）。**判「模糊有没有生效」用 A/B 关 `liquid_glass_lab_enabled` + 同主题同坐标的「平均相邻像素梯度」**（r514：胶囊开 9.92 < 关 12.2 ⇒ 模糊生效；别凭目视就下「没糊」结论）。r514 根因：胶囊是磨砂底深色 0.59 不足；抽屉是 `PhysicalLiquidGlassBox` 层 0 背景模糊在 r410 被清成空 Box，**弹层从未接过 backdrop 模糊**（r487 只修了两枚胶囊）。
- **真机导航一律先 `uiautomator dump` 取实时坐标，别套历史常量**：r515 沿用旧 NAS 瓦片坐标 (220,1700) 打偏进单张图片查看器，用户持续整理后瓦片文字已移到 **(217,1914)**。**量「背后内容透出」必须排除前景文字**：r515 用胶囊区平均相邻像素梯度 4.39→4.42 险些误判「没修好」，实为前景白色「筛选」大字主导高频；改量「只含背后文字带的灰度标准差」才看到 17.96→11.53 / 16.29→9.83（−36~40%）。
- 真机测试搬走的文件必须 WebDAV MOVE 搬回并核对两处目录列表；测试加的忽略 / 回收记录要清掉。

## 本地索引与搜索（r544 / r551 / r555 / r557 / r558）
- **两套独立缓存库**：`ocr_index.db`（ML Kit 中文 OCR）、`vision_index.db`（ML Kit 图像标签 400+ 类）。都是可重建缓存，与 NAS 索引/特征缓存分库，清空不影响任何照片。设置页两个条目（文字索引 / 场景识别）都进同一页，页名「**本地索引**」。
- **r555 起文字索引范围 = 除视频外全部手机照片**（用户拍板，旧口径「只截图」作废）：`isScreenshot` 已删，候选是 `filter { !isVideo }` + **按 `dateTaken ?: dateModified` 倒序**（最近优先，中断也留下最可能搜的）。护栏：`OcrIndexer` 源码里不许再出现 `isScreenshot`。
- **两种搜索入口语义不同，别混**：图库顶栏放大镜 → `PhotoSearchScreen` 全库搜（按相册分组）；相册内的搜索框仍只过滤当前相册（索引命中 key ∩ 当前条目）。
- **命中＝文件名 contains ∪ OCR key ∪ 场景标签 key**；视频三条都不参与（文件名命中的视频塞进来会误导）。
- **排序三档（用户拍板）**：照片文字(2) > 场景标签(1) > 只有文件名(0)，档内按时间倒序。全库走 `PhotoSearchRanking`、相册内走 `buildAlbumPipeline` 的 `ordered`，**改一处必须同步另一处**。搜索态强制平铺（`groupPeriod = NONE`、Dock 隐藏「分组」），否则同月被文字命中切成两段会冒出重复组头。
- **中文搜场景必须过 `VisionQueryMap`**（模型只产英文，映射表 60+ 词）；映射不到就不命中，不许凑数。召回只到 400 类粗粒度，细粒度（喷泉/我家猫）做不到。
- **r551 病根**：`DEFAULT_BUDGET` 原为 40（每进程）跑不完 ⇒ 提到 **300**；场景索引预算 **200**（推理更耗电），两个 ML Kit **串行跑**（并发会明显发热）。
- **r557 自维护 + 两道防误删**：照片 `size` 变了自动重跑；删照片清索引行（分批 500，SQLite 变量上限 999）。只有拿完整图库的 `MainActivity` 可传 `pruneMissing = true`（相册页传的是子集，护栏断言源码里不许出现该参数）；`PRUNE_MIN_TOTAL = 100` 兜底「列表还没加载完」。
- **NAS 两套识别都没有**：只吃 MediaStore 的 `allImages`，NAS 条目只有 URL；NAS 清单页搜索框文案是「按文件名搜索…」。
- 实测速度：OCR 约 **40 张/秒**、场景标签 **7.5 张/秒**（瓶颈是 ML Kit 推理，不是解码 —— 降采样只快 12%）。

## 文案排版（r308 / r555）
- **`TextAlign.Justify` 对中文无效**，说明段落两端对齐一律用 `JustifiedNoteText`（逐行 measure + 非末行叠加 letterSpacing；末行/单行不拉伸，所以可全量替换）。
- 设置页说明文字只有两档：**0.7（正文说明）/ 0.5（页脚次要）**；0.25/0.3/0.4 仅用于禁用态与图标，别拿来当文案色。
- 卡片内无图标分组的横线用 `GlassCardDivider`（左右各 16dp，与卡片内 16dp 内容对齐）；**52dp 那版只给「图标 + 标题」的设置项**。

## 软删与扫描（r482）- `softDeleteToRecycleBin` 是**纯记账**（文件不动、MediaStore 不改）。任何查 MediaStore 得出「手机侧有什么」的地方必须摘掉 `RecycleBinManager.loadRecycleBin()` 的 URI（`SyncCoordinator.excludedPhoneUris` + `PhoneMediaSource`，按 **URI** 摘副本，不按 Identity）。

## 筛选 / 排序一致性（r361）
- 新增筛选维度必须同时挂两处 `FilterDock`（`CollectionScreen` 与 `AlbumViewScreen`），共享段放 `FilterDockSheet.kt`；选项由**未筛选**条目生成并 `remember`；数据没有该维度就返回 null 不显示该段。
- 时间读不到的条目**不参与任何时间档**（TimeBucket / month / year 同口径），各维度 AND 叠加。

## 视觉口径
- **LqColor token**：新页面一律 `LqColor.xxx(isDarkTheme)`，不再写深浅三元式；新角色先定义并同步 `LqColorTokenTest`。基准：浅背景 `#F2F2F7` / 深背景纯黑 / 卡片白与 `#1C1C1E`。**A9 已 r346 收官**（`onboardingBackground/Sheet` 转发 `background/card`），不再是「遗留待拍板」。⚠️ 批量替换脚本**必须跳过 `LqColor.kt`**（否则自递归）。
- **PageInsets**：顶栏下方 `CONTENT_HORIZONTAL 20dp`；顶栏 `TOP_BAR_HORIZONTAL 8dp`；NAS 四清单 + 隔离区顶栏 `start=8 / end=11.3` + 箭头 `−4dp`（**不对称是光学补偿，别改回 8**）。改 `subtitle` 要同时改 7 处 `notice`。
- **两端对齐**：`TextAlign.Justify` 对中文无效。用 `JustifySpacing` + `JustifiedNoteText`（每行单独 measure + 非末行叠加 letterSpacing；`bodySmall` 自带 0.4sp 要叠加而非覆盖）。末行 / 短文案不拉伸。
- **确认框**：全 App 只用 `LqConfirmDialog`（禁 Material `AlertDialog`、禁复活 `TabulaDialog`），护栏 `LqConfirmDialogOnlyTest`。弹层不接七层玻璃质感。
- **ViewModeToggle** 是唯一共享实现（`MediaBrowser.kt`）；与首页 `ModeToggle` 不同层级，别合并，也别把玻璃加回顶栏次要切换（r451 Q3 已撤销）。
- **牌堆 LIVE 圆点**必须在底部元数据渐变**之后**声明，三处保持 `BottomEnd`。

## 液态玻璃（r483–r487）
- 模糊 **14→18dp 随强度**（26dp 会糊成色块）；白色只在边缘：上缘柔光 ≤0.16、亮边 ≤0.55；选中拇指白 0.62 + 0.6dp 亮边。
- **lensing**：`GlassRefraction.kt` AGSL，外 30% 带 UV 内移 7dp，`return content.eval(uv)` 保 alpha，API33 门禁 + `runCatching`。
- **blur 与 refraction 必须用 `createChainEffect(blur, refraction)` 串成一条，挂在与 `drawLayer` 同一个 graphicsLayer 节点**。旧三层嵌套（外层 blur / 内层 shader / 最内层 drawLayer）在真机上**根本没糊**：子 GraphicsLayer 单独合成，外层 renderEffect 采不到它。语义仍是先折射后模糊。护栏 `GlassRefractionTest` / `GlassDockConsistencyTest` 钉死。
- **两枚底部胶囊共享 `GlassDockTokens`**：`ModeToggle` 与 `FilterDock`（7 页）不许各写一套，一律 `glassDockTokens(intensity, isDarkTheme)`；`legibilityColor` 磨砂可读底（浅 0.52..0.82 / 深 0.44..0.74，默认 0.67/0.59）垫在模糊内容之上、玻璃染色之下，0.48 挡不住背后图标。
- **采样偏移禁止 `positionInRoot()`**（被 `PredictiveBackContainer` 绘制期 `translationX` 污染）：用 `layerCoordinates.localPositionOf(selfCoords, Offset.Zero)`，在**绘制期**求值，`translate(-rel.x,-rel.y){ drawLayer(layer) }`。新接玻璃的页面必须传 `onCoordinates`。护栏 `BackdropSampleOriginTest` 4 条。

## NAS 数据口径
- **四清单计数**：`computeNasBacklogCounts` 不套整理范围/类型筛选，四格取 `currentBacklog` 各列表 size（整理范围只管牌堆）。护栏 `NasBacklogCountsCalcTest`。
- **四瓦片封面** = 清单最新一条（nasOnly `lastModifiedMillis` / phoneOnly `takenAtMillis` 跳视频 / sizeMismatch `timeMillis`），不是 `firstOrNull()`（key 排序头部恒定）。`coverNasPaths` 4 条候选，全失败退图标。
- **图片 URL 一律 `NasEncoding.encode`**（`Uri.encode` 不编码 `( ) ! * '`）；404 别落到 `loadVideoFrame`（会卡 20s+），只视频扩展名抽帧，整条 `withTimeoutOrNull(12s)`。
- **已浏览永久排除**：独立 `tabula_seen_keys.xml`，`RecommendationEngine` 入口 `SeenKeysFilter.withoutSeen`（所有模式）；**绝不与 7/12/24 天冷却池混存**。设置入口在「浏览体验 → 推荐模式」下。
- **幽灵条目（r487 硬性）**：文件已进隔离区 / 在 NAS 上被删，但 `nas_dir_snapshot_file` 旧行没删、mtime 剪枝没重列 ⇒ 清单继续列为 NAS 独有 ⇒ 缩略图 404 灰格 + 隔离 MOVE 404（r486 失败不摘项）⇒「不显示也删不掉」。
  - **隔离成功后必须** `scanSnapshots.invalidatePaths()`（删快照行 + 目录 mtime 置 0）+ `cache.removeNasOnly()`（只删 key 行，别整份重写把 savedAt 刷成新鲜）。
  - 清理判定只在 `NasStaleEntries`：所有副本都确认缺失且所在目录都成功 `listDirectory`；探测失败 / 空目录记 unknown 并保留整条；只删本地，**NAS 文件零改动**。
  - 入口只挂 NAS 独有页（另三类由数据模型决定不会有远端 404）。缓存态 `activeRoot == null` 是常态，核对用 `preferences.configuredPhotosRoot()` 兜底。

## 牌堆（r452/r454）
- 左滑 = 「下一张」（`CardStack.kt`），不是删除；上滑才涉及删除。
- 随机漫步批次**生成时**整批打冷却戳；可用为空 → 清冷却全库重抽；可用不足 → 从冷却补且**补回的也重新打戳**。改这块先看 `RandomWalkPickTest`。
- `DeckScreen` 寄存器 208；**每次动这个文件仍须装机实测**（r449 VerifyError，dexdump<255 不能当判据）。

## 环境与工具
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`（唯一稳定组合）；⚠️ **进程必须由当前会话持有**（后台任务直接跑 emulator，别用 `&` / python Popen 包装）。`python tools/lq_emu.py start/check`。
- 真机无线调试：**两条通道按现场探测择一**——① `adb connect <ip>:<port>` 能连上就用固定 IP 端口（旧口径，mDNS 名易掉线）；② r509 实测无线调试重开后 IP 仍 `192.168.6.189` 但端口变 37129/38369，`adb connect` 被 **10061 积极拒绝**（TLS 需配对），此时只能用 `adb mdns services` 列出的已配对 mDNS 名，每条命令显式 `adb -s adb-e152f205-LjxeRr._adb-tls-connect._tcp ...`。模拟器 `emulator-5554`。
- `MSYS_NO_PATHCONV=1` 不只用于位置参数：任何含 `/sdcard/...` 的 adb 命令（`uiautomator dump` / `exec-out cat`）都要加，否则 Git Bash 转成 Windows 路径直接报「No such file」。`adb push` 落盘用仓库内相对路径（`.shots/`），别写 `/tmp/`。
- 真机截图坐标：r509 实测 `adb exec-out screencap -p` 输出 **1200×2670 与 `wm size` 一致，tap 1:1 无需换算**；旧「900 宽 ×4/3」是另一次会话口径，**用前先读 PNG 头**（`struct.unpack('>II', d[16:24])`）确认，别盲套。
- 改主题：往 `shared_prefs/tabula_prefs.xml` 写 `<string name="theme_mode">DARK</string>`（模拟器没有这个 key 时 sed 无效），验完改回 LIGHT。
- 出货 `python tools/lq_ship.py --name "…apk"`（含 dex 红线）；固定动作走 `lq_probe.py` / `lq_env.py` / `lq_emu.py`；`tools/lq_crop.py --px x0,y0,x1,y1 --scale N` 裁图，`decode()` 可逐像素量测。

## 弹层底色与深色主题（r593）
- **弹层/底部面板底色只走 `lqSheetColor(isDark)`**（纯函数版 `sheetSurfaceColor(isDark, glassEnabled)` 可单测）。深色必须给暗底（`#1C1C1E` 0.90），浅色白 0.84。原实现对深色也返回白 0.72，配 `primaryText(dark)`＝白 + `secondaryText` 浅灰 ⇒ **白底白字**，折叠年份行小字对比度只有 1.09:1。护栏 `SheetSurfaceColorTest` 4 条。
- 深色下判「文字看不清」先量**像素对比度**（`tools/lq_crop.py` + PIL 取暗/亮分位），别凭目视；AA 小字门槛 4.5:1。

## 整理账本口径（r594）
- `CleanupStatsStore` 有两个口径：**总数**（含升级前历史，`cleanup_stats` 两个 long）与**按日档**（`CleanupLedger`，`yyyyMMdd:count:bytes;…`，只留 400 天）。**总数 ≥ 日档合计是正常状态**，禁止拿「总数 − 日档」反推某天。
- 「本周」从**周一**起算；区间比较靠 yyyyMMdd 单调性，跨年那一周也成立。
- 只增不减：回收站还原/彻底删除都不回退累计。
- NAS 隔离也要记账；**字节只在零失败时记**（有失败不知道哪几项搬走，宁少记不虚报）。

## 缓存态隔离（r594 收口 r486）
- 缓存态（`proposed == null`）点隔离：**记意图 + 立即补扫**（一拍到底），扫完用 `AutoIsolateResume.plan(pending, present)` 分「续做/跳过」；跳过的项必须进 Done 回执，不许只写 logcat。
- 顺序：先落 `Failed` 回执再起扫描，反过来会把 `Scanning` 盖掉。

## 改交接文档的硬教训（r594）
- **禁止用跨段正则改文首**（`## …· [^·]*·` 这类会一路吃到后文，实测删掉过整块内容）。改文首一律**按行索引只在前 40 行内替换**，`| 版本 |` 这类前缀在历史轮段里也出现，全文件 `startswith` 会改坏历史数字。改完必须 `git diff --numstat` 看删除行数对不对。

## adb（r594 环境判决）
- 本机 adb server **会在两条工具命令之间被回收**（每条命令都打印 `daemon not running`）⇒ 一条命令内要自带 `adb start-server`，并用**轮询**取串名：
  `for i in $(seq 1 15); do DEV=$(adb devices | grep _adb-tls-connect | head -1 | sed 's/[[:space:]]*device[[:space:]]*$//'); [ -n "$DEV" ] && break; sleep 2; done`
  串名会带 `(2)`/`(3)` 后缀且有空格，**禁止 awk $1 截断**；`adb push` 必须 `MSYS_NO_PATHCONV=1`。

## 设置页信息架构（r595，硬性）
- **分组口径＝「你在改什么」，不按模块切**。现行 6 组：外观与显示 / 整理与手势 / 搜索与索引 / 备份与提醒 / 数据与存储 / 关于与帮助；单组不超过 7 行。
- **「实验室」已解散**（`LabScreen` 与 `AppScreen.LAB` 都删了）：液态玻璃 → 外观与显示（行内 `badge = "实验"`）；标签收纳 → 独立 `TagOrganizeScreen`（路由 `AppScreen.TAG_ORGANIZE`）；模拟流体云 → 备份与提醒（挨着通知权限）；桌面小组件 → 外观与显示。**别再把「实验性功能可能不稳定」这种整页免责话装回去**，实验性只在行内打徽标。
- 快捷操作属于「整理与手势」，**不属于显示设置**（r595 从 DisplaySettingsScreen 搬出，参数一并删）。
- 组件层口径（iOS 26/27）：分区标题 13sp/常规字重/次要色 0.55/左缩 4dp；分组卡圆角统一 **20dp**（r447 的 12dp 是 iOS 17 口径，已作废）；行竖向 padding **11dp**（行高≈54dp）。
- **任何取底色的新组件一律 `lqCardColor(isDarkTheme)`**，别用玻璃态 `GlassSurface`——深色下几乎全透，在纯黑背景上等于不存在（r595 搜索框踩过）。
- 设置搜索第一版是**按分组筛选**（命中即整组显示），逐行命中未做。
