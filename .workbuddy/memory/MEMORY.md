# 两清项目长期约定（工作区级）

## 跨页面一致性（用户 2026-11-08 21:25 立，硬性）
> 原文：「这个app的各处的浏览页、详情页、宫格图、列表图等各处，一定要统一，特别是回收站、手机图集、NAS清单里面的。如果做不到统一的地方，要询问我。」

- **范围**：所有浏览页 / 详情页 / 宫格图 / 列表图；重点点名 **回收站、手机图集、NAS 清单**。宫格与列表两种视图也要同能力、同观感。
- **动作**：新增或改动任一页面的能力时，必须盘点其它同类页面并一并对齐，不许只改一处就出货。能力维度包括：宫格/列表切换、筛选 Dock、下拉刷新、多选/拖选、选中圈、顶部逐日信息与月度时间轴、点顶部回最新、多选返回键、批量动作条、查看器入口与 opt-in 参数、处置手势、深浅主题 token。
- **例外**：因数据模型（如 NAS 远端条目没有本地拍摄时间 / GPS）、业务语义（如回收站是「还原 / 彻底删除」）、安全红线（如 NAS 侧删除 = 镜像删除危险区）而**做不到统一**时，**先询问用户**，不许擅自决定、不许默默跳过；方案与 spec 里要写清「哪些已对齐 / 哪些做不到 / 为什么」。
- 同步位置：`.workbuddy/skills/liangqing-dev/SKILL.md` 硬规矩、`docs/HANDOFF.md` §10、当轮 spec。

- **r310 跨页一致性补齐（2026-11-09，硬性）**：`CollectionPages.kt` 三页（NAS 独有 / 手机独有 / 大小不同）的 `viewerRemovedKeys` **必须作用在 `items`**（不是只过滤 `viewerItems`），否则宫格 `entries` / `byId` / `subtitle` 计数用的还是旧列表；隔离区 `QuarantineScreen:209` 是正确范式。`NasSyncViewModel.cleanBacklog` 成功后必须回写 `proposed`（`currentBacklog` 首读它，与 r304 `applyIgnored` 同源），用 `BacklogReport.hidingQuarantinedNas`，且**仅当 `nasFailures` 为空**。⚠️ 新发现：`cleanBacklog` 只在 `nasOnly` 校验 `selectedNasIdentities`，大小不同页传 nasKey 可能被直接 return ⇒ 挂 B7 待授权验。
- **交接文档纪律（用户 2026-11-09 换 agent 前确立）**：出货轮必须同时订正文首**所有**过时数字（版本 / GATE / 设备 / 单测 / spec 号 / 队列），补当轮文首动态与「切换 agent 快照」；历史轮次「来路」段里的旧数字属真实历史，**不要改**（文首第 6 条已警告引用前当场重量）。

- **筛选维度跨页一致性（r361 落地，硬性）**：新增任何筛选维度必须同时挂到**两处** `FilterDock` —— `CollectionScreen`（NAS 四清单 + 隔离区）与 `AlbumViewScreen`（手机相册页）；共享段构造放 `FilterDockSheet.kt` 的 `yearFilterSection`，不许各页各写一份。选项必须由**未筛选**条目生成并 `remember` 缓存（大图集组合期不能 O(N)）；数据里没有该维度时返回 null 不显示该段，属「数据决定显隐」而非能力缺失。`CollectionFilters.matches` 里**时间读不到的条目不参与任何时间档**（TimeBucket / month / year 同口径），各维度按 AND 叠加。

- **软删必须进对齐扫描（r482 立，硬性）**：`softDeleteToRecycleBin` 是**纯记账**（文件不动 / MediaStore 不改，MainActivity 注释原文）。任何查 MediaStore 得出「手机侧有什么」的地方，**必须**摘掉 `RecycleBinManager.loadRecycleBin()` 里的 URI，否则软删的照片在扫描眼里「手机上还在」。已落地：`SyncCoordinator.excludedPhoneUris` + `PhoneMediaSource` 快照过滤（按 **URI** 摘副本，不按 Identity——同一身份可有多份副本，只摘被删那条）。新增同类查询点必须同口径。
- **排查「数据不更新」的顺序（r482 教训，硬性）**：**先 logcat 打数据层日志证明数据变没变，再决定修哪一层**。用户说「刷新都不行」= 强信号指向数据层，不是触发层。r481/r481b 两轮正确机制打错靶的教训：加触发点前必须先有「数据确实变了但界面没跟上」的证据。

## 其它已确立的协作口径
- **拍板口径（用户 2026-11-10 19:5x 立，硬性）**：后面所有需要拍板的事项一律做成**选择题**，每个选项要有**详细解释**（具体做什么 / 影响面 / 代价 / 风险 / 为什么），并标注**推荐项**（第一项 + 「（推荐）」）；一次把相关取舍问完、不分轮挤牙膏；不许开放式提问或代选，答完才动代码。同步位置：`.workbuddy/skills/liangqing-dev/SKILL.md` 硬规矩区。
- **精简流程（用户 2026-11-09 21:3x 拍板）**：判据一次钉死（墨迹/笔画/盒/布局框）+ 取舍一次问完；调试只跑增量 assemble、最后只跑一次全量 gate；固定动作走 `tools/lq_probe.py` / `lq_env.py` / `lq_ship.py`；spec ≤20 行、HANDOFF 只改文首/§13/§4/§8、取消第二次 docs commit、commit message ≤10 行。**不砍**：先重量、双主题、像素证据、dex 255、aapt2、真机只装不点、不 wipe-data、做不到统一先问。
- 准确性绝对优先；数字是快照，引用前当场重量（HANDOFF §10 第 16 条）。
- 方向不明先出方案 + 效果图，等用户拍板才动代码；任何修改前需用户明确确认。
- 对话中新提出的工作规则 / 约束，需即时同步到对应 skill 的 `SKILL.md` 与本 `MEMORY.md`。
- 涉及 UI 改动才跑浅色 + 深色各一遍；纯逻辑 / 数据 / 文案改动不跑双主题（用户 2026-11-04 23:04 口径）。

## 21:5x 拍板补充（2026-11-08）
- **结构本质不同页**（牌堆 / 重复照片清理 / 图库主页瓦片）：**只统一底层构件**（共用查看器 / `BatchActionBar` / `LqColor` token / 信息面板），保留各自卡片堆叠、两两对比、瓦片分组形态，不硬套宫格↔列表 + 时间轴 + 拖选照片。

## LqColor 页面级 token（r305 已落地，2026-11-09）
- **已收官**：37 文件 / 170 处 `if (isDarkTheme) X else Y` → **14 个角色 token**，**143 处 / 33 文件**换成调用；`git diff` 34 files、+222/−131。门禁 942、包内 276/0.54.28。
- **14 个 token**：`background`(深纯黑/浅#F2F2F7) `card`(#1C1C1E/白) `cardElevated`(#2C2C2E/白) `fillOnCard`(#2C2C2E/#F2F2F7) `fillStrong`(#2C2C2E/#E5E5EA) `primaryText`(白/纯黑) `divider`(#38383A/#E5E5EA) `controlTrack`(#3A3A3C/#E5E5EA) `inputFill`(#3A3A3C/#F2F2F7) `elevatedControl`(#2D2D2D/白) `onElevatedControl`(白/#1A1A1A) `actionSurface`(金/#1A1A1A) `onActionSurface`(#1A1A1A/白) `inverseSurface`(#2C2C2E/#1C1C1E)。
- **口径（重要，以后改配色照此办）**：新页面一律 `LqColor.xxx(isDarkTheme)`，**不再写深浅三元式**；要加新角色先在 `LqColor` 定义并同时在 `LqColorTokenTest` 加断言。取值被测试钉死，改值必须同步改测试。
- **未 token 化的 24 处**是允许的：半透明变体（`.copy(alpha)`）10、一次性单例色 7、选中态反色胶囊 2（`AlbumChips`/`AlbumDropTarget`）、非颜色分支 5。判据：**同一角色只出现一处**就不算不一致。
- **遗留待拍板 A9**：引导/须知/个性化三页的 `onboardingBackground` 深色仍是 `#1A1A1A`（非纯黑）、`onboardingSheet` `#2D2D2D`，属 r271 有意为之，与「深背景纯黑」相抵 ⇒ 未擅自改。
- ⚠️ **工具踩坑**：批量替换脚本**必须跳过 `LqColor.kt`**，否则 token 函数体会被换成自递归调用（`fun background(dark) = LqColor.background(dark)`，能编译、一跑就栈溢出）。

## 页面横向边距口径（r306 统一 20dp → r307 升级「可见笔画」口径，2026-11-09）
- **新增顶栏下方内容（说明文字 / 提示条 / 操作行）一律用 `PageInsets.CONTENT_HORIZONTAL = 20dp`**，别再写字面量。顶栏自身用 `PageInsets.TOP_BAR_HORIZONTAL = 8dp`。文件：`ui/components/PageInsets.kt`，取值被 `PageInsetsTest` 钉死（含 `20 == 8 + (48-24)/2` 几何自洽断言）。
- **20dp 的来历**：顶栏 8dp + `IconButton(48dp)` 里 24dp 图标居中 ⇒ 图标盒左缘 20dp。回收站原本在返回按钮后多一个 8dp `Spacer`（64dp），r306 已删，三页标题统一到实测 53.5dp。
- **坑**：`CollectionScreen` 的 `notice` 是调用方传的槽位，改 `subtitle` 必须同时改 7 处 `notice`（隔离区 3 + 清单页 3 + RescanNotice 1），否则同页出现 20/16 两条线。
- ⚠️ **下面这条 r306 结论已被 r307 推翻（别再照办）**：用户撤回「左右都 20dp 图省事」，改选「精确贴图标」+ 追加「顶部图标左右一致、小字也一致」，并拍板**连可见笔画也要严丝合缝**。20dp 不再只是「图标盒」线。
- **现行口径（照此办）**：`PageInsets` 共 5 个常量 —— `TOP_BAR_HORIZONTAL 8dp` / `CONTENT_HORIZONTAL 20dp` / `TOP_BAR_END_TOGGLE 11.3dp` / `ARROW_BACK_GLYPH_INSET 4dp` / `ARROW_BACK_OFFSET −4dp`。NAS 四清单 + 隔离区（共用 `CollectionScreen` 顶栏）用 `start=8 / end=11.3` + 返回箭头 `−4dp offset`；**其它页顶栏仍两端 8dp**，箭头形状/大小/48dp 点击区不变。
- **为什么 11.3 / −4**：两端 padding 相同时左右图标盒**恒差 5dp**（`(48−24)/2 − (34−20)/2`，与 padding 无关）；Material `ArrowBack` path 内缩 4dp、`ModeIcon` 画 `20×0.83=16.6dp` 内盒内缩 1.7dp ⇒ 抵消后可见笔画左右都落 20dp。**两端 padding 数值不对称是刻意的光学补偿，别为了「代码对称」把 11.3 改回 8**。
- **实测（278，浅深逐像素一致）**：箭头可见笔画 54px / 小字 55px（差 1px）；右切换图标 1027px / 小字布局框 1027px（完全相等）。回收站标题仍 147px ⇒ 其它页未误改。
- **做不到的地方（已问过用户）**：图集页 / 回收站最右图标（"⋯"、定时器）path 内缩各异，**没有跨图标的统一笔画数值** ⇒ 那两页只在图标盒层面 20/20，维持现状。**B9**：选择模式顶栏 `Close` path 内缩 5dp 未抵消（模拟器 0 项熔断、无法实测），动前先问。

- **r308 追加：小字「右边」也算可见文字，不是布局框**（用户第三次报障后确立）。r307 只把布局框右缘对到图标（同为 1027px），但真正写出来的字只到 995/993/520px。根因：**Compose `TextAlign.Justify` 对中文无效**（只拉伸词间空白，中文没空格），r298 加的「两端对齐」一直没起作用。
- **现行解法**：`JustifySpacing`（纯函数，余量均摊到字距、末行恒 0）+ `JustifiedNoteText`（`TextMeasurer` 自然断行 → 每行单独 `Text` → 非末行叠加 `letterSpacing`）。`CollectionScreen` subtitle 一处换五页生效；7 处 notice 是单行状态提示不换。用户拍板 **末行 / 短文案页接受为标准排版**。
- ⚠️ **两个 Compose 坑**：① `TextLayoutResult.getLineRight−getLineLeft` 是**行边界**（fillMaxWidth 下=容器宽），不是文字自然宽 ⇒ 必须每行单独 `measure(softWrap=false)`；② `Material3 bodySmall` 自带 `letterSpacing≈0.4sp`，计算的拉伸量是**增量必须叠加**（`baseSp + 增量`），用 `style.copy` 覆盖反而让文字变窄。放大字距 10 倍会把末尾字裁掉，不可行。
- **实测**：NAS 独有 995→1023px（图标 1027，差 4px）、隔离区 993→1011px（差 16px）、手机独有短句 520px 不变、末行 379px 不变；浅深逐像素一致。残留 4/16px 字形尾留白无统一补偿量，如实挂账。

## 模拟器启动参数（2026-11-09 实测更新）
- 无头跑 UI 回归：**首选 `-no-window -gpu guest`**。`-no-window -gpu swiftshader_indirect` 会随机 `SIGSEGV / exit 139`（崩在宿主 gfxstream 合成路径，与业务代码无关），r304 与 r305 各崩 2 次；换 `-gpu guest` 后整轮稳定（十余分钟、二十余次 screencap+tap 无事故）。
- 位置参数仍要 `MSYS_NO_PATHCONV=1`，否则 `/sdcard/u.xml` 会被 Git Bash 吃掉；`adb exec-out cat` 落盘用仓库内相对路径（`.shots/`），**别写 `/tmp/`**（Windows 版 python 不认）。
- 改主题不靠系统夜色：`run-as com.liangqing.photos sed -i` 改 `shared_prefs/tabula_prefs.xml` 的 `theme_mode`（先 force-stop），验完改回 `LIGHT`。

- **`LqColor` token 化：做，全页一次替换**。⚠️ 但实测 38 个文件的三元式取值**并不一致**（浅背景多数 `#F2F2F7`、少数 `WarmWhite #FAF9F7`；深背景多数纯黑、少数 `CatBlack #1A1A1A`；卡片多套）⇒ 全页替换必然变色，**基准已于 22:0x 拍板：以多数页为准**（浅背景 `#F2F2F7` / 深背景纯黑 / 主文字纯黑白 / 卡片白与 `#1C1C1E`），少数派页改成多数派，r296 逐页跑深浅回归。详见 `docs/VIEW-CONSISTENCY-PLAN-2026-11-08.md` §9。
- 拆轮：r295 回收站双模式 + 系统相册页多选链；r296 token 化 + 结构不同页底层构件核对。

## 22:1x 宫格/列表切换改图标（全 App 统一）
> 用户原话：「宫格/列表 要改为图标，免得占地方，先把这个效果出了，整个app统一改到。其他请继续」
- 拍板：**B 单图标切换 + 白底黑图标**（108dp → 34dp，省约 68%）。效果图 `docs/view-mode-icon-prototype.html`。
- `ViewModeToggle` 是**唯一共享构件**（`MediaBrowser.kt:563`）：现有 2 处调用覆盖手机图集页 + NAS 四清单/隔离区共 5 页；r295b 新增的系统相册页、回收站必须复用同一枚 ⇒ **全 App 7 页同款**。
- 图标表示当前模式、点一下切换；点击给 Toast「已切到宫格/列表」；`contentDescription` 说明当前与点击结果；自绘 Canvas 图标（项目无 material-icons-extended）。深浅主题都保持白底（用户拍板，深色偏亮的缺点已如实提示）。

## 确认框唯一入口 LqConfirmDialog（r400 落地，硬性）
- 全 App 确认框一律用 `ui/components/LqConfirmDialog.kt`：居中标题/正文 + 两个等宽胶囊按钮，`isDestructive=true` 走红。**禁止再 new Material `AlertDialog` 当确认框，禁止复活旧 `TabulaDialog`**（实现已从 `RecycleBinScreen.kt` 整体搬出）。
- 护栏：`LqConfirmDialogOnlyTest` 四条静态断言（组件唯一实现 / 回收站 3 处 / 相册 2 处且无 `material3.AlertDialog` / 整理范围页 1 处）。改这块先看这条测试，别硬闯。
- 允许例外（已写进测试注释）：`MainActivity` NAS 镜像删除警示框（危险图标 + 多段红线说明）、`DuplicateListScreen`「已处理记录」（展示型）。
- **弹层不接 `PhysicalLiquidGlass` 七层质感**（r400 拍板）：背后 70% 黑遮罩无内容可采，加高光只会让 320dp 小卡片显脏、吃文字对比度；只走 `lqSheetColor`。
- 当前调用点 6 处：回收站 3（清空 / 单张彻底删除 / 批量彻底删除）+ 相册 2（删除图片 / 隐藏相册）+ 整理范围页 1（重新整理）。

## 牌堆 LIVE 圆点必须在渐变之后声明（r398，硬性）
- `ImageCard.kt` 里 `LivePhotoMiniBadge` 必须声明在「底部元数据渐变 Column」**之后**——Compose Box 按声明顺序绘制，先声明会被 `Color.Black 0.72` 渐变盖住（浅色深灰环、深色几乎看不见）。`ImageCardLiveBadgeOrderTest` 两条断言钉死。
- 三处调用点必须保持 `Alignment.BottomEnd`（右上留给选择勾选圈，两者分处对角）。

## iOS 27 玻璃规范与 Q3 撤销（r451，硬性）
- **规范**：iOS 27 改的是**系统渲染实现**，HIG 规则文字未变（Materials change log 最后 2025-09-09）。新增 N3 更强扩散、N4 暗化边缘+更亮高光、N5 透明度滑块（超清↔完全着色，中间默认）、N6 无 opt-out、N7 无障碍、N8 滚动边缘效果。**Apple 不发布玻璃数值**，唯一数字是 clear 亮底 35% 黑暗化层。详 `docs/GLASS-HIG-GAP-2026-11-12.md` §7。
- **Q3 撤销（别再改回去）**：`ViewModeToggle` 全仓仅 3 处调用、共用 `MediaBrowser.kt` 同一实现 ⇒ 各浏览页**本来就一致**；与首页 `ModeToggle`（「卡片/图库」主模式大胶囊）是**不同层级控件**。按 HIG「玻璃克制使用、只给最重要的功能元素」，顶栏次要切换保持 r295/r298 拍板的裸图标。`Ios27GlassMaterialTest` 第 4 条禁止把 backdrop 加回 `MediaBrowser.kt`。
- **玻璃强度**：`AppPreferences.liquidGlassIntensity`(0..100, 默认 50) → `LocalLiquidGlassIntensity` / `LocalGlassIntensityChange` → `ModeToggle` 分段映射（默认档 tint 0.08/0.10 与 r450 观感一致，右端 0.34）。真 backdrop 玻璃**必须**读 `LocalLiquidGlassEnabled` 总闸，否则开关失效（r451 修的 bug）。

## 牌堆批次冷却机制（r452，硬性，别再重查）
- **左滑 = 「下一张」**（`CardStack.kt:1527`），不是删除；上滑才涉及删除。别把「左滑后照片又出现」当成删除失效。
- 随机漫步批次在**生成时**给整批 15 张打冷却戳（7/12/24 天），不是浏览时打 ⇒ 没看过的照片也进冷却，池子会被虚耗。真机曾出现「419 张全在冷却」的死锁。
- **旧 bug（已修）**：可用为空时从冷却池按打戳时间取最旧 15 张且**不重新打戳** ⇒ 每批恒定同一组；`clearAllPickRecords()` 只在总数 ≤15 触发，大池永不自愈。
- **现行策略**在纯函数 `RandomWalkPick.kt`（4 条单测护栏）：可用为空 → 清冷却、全库随机重抽一轮；可用不足 → 从冷却补且**补回的也重新打戳**（轮转）。`getRandomWalkBatch` 只负责翻译成 ImageFile 与写 prefs。⚠️ 改这块先看 `RandomWalkPickTest`，别把「补回不打戳」改回去。
- **r454 已解决「看过的又回来」**：改用独立的 `tabula_seen_keys.xml` 永久排除（见下节），不再依赖「浏览时打戳」这条改法。冷却戳仍在批次生成时打这一事实未变，但已不影响左滑过的照片是否回来。

## NAS 四清单计数口径（r454 定案，⚠️ 已推翻 r453 的「同口径」方案）
- **现行**：`computeNasBacklogCounts` **不套整理范围/类型筛选**，四格直接取 `currentBacklog` 各列表 size；隔离区取 `quarantineItems.size`（未加载回退 `quarantineCount`）。`scope` / `nowMillis` 参数保留只为不动 `DeckScreen` 调用点，函数内不再使用。
- **为什么**：点开清单页顶栏「N 项」与「这 N 项…」都来自 `vm.currentBacklog` **全量 items**；r453 按 `CleanupScope` 筛成 20 后出现「瓦片 20 / 进去 1850」两套数字，用户 2026-11-12 22:1x 拍板**以清单页为准**。**整理范围只管牌堆**，别再把筛选加回四清单。
- 同一份 `NasBacklogCounts` 还喂给「整理范围页」四类列表，改口径时那边自动同源，别再单独筛一遍。
- `NasBacklogCountsCalcTest` 11 条钉死「今天 / 往年今日 / periods 多段 / 旧单区间 / 类型筛选 / 时间读不到」统统不影响四格。
- 真机取证注意：牌堆页 Snackbar「已移入回收站」可能是**用户自己在连续删除**（`files/recycle_bin.json` 按 `deletedAt` 可查），别看到就擅自去回收站还原。

## 已浏览照片永久排除（r454，硬性）
- 左滑 / 下一张 = 翻过去。`DeckScreen.onKeep` 签名改为 `(String) -> Unit`，五处调用传「刚翻过去那张」的 key；⚠️ `:1066` 处因为先 `currentIndex++`，**必须传 lambda 的 `image.key`**，不能用 currentIndex。`MainActivity.onKeep` 里 `preferences.markSeen(key)`。
- 独立持久化 `tabula_seen_keys.xml`（`AppPreferences.getSeenKeys / markSeen / seenCount / clearSeenKeys`），**绝不与 7/12/24 天冷却池混存** —— 否则 r452 的「抽干清冷却重开一轮」会把看过的放回来。
- `RecommendationEngine.getRecommendedBatch` 入口用 `SeenKeysFilter.withoutSeen` 剔除（**所有推荐模式**）；`RandomWalkPick` 的轮转只在未看过照片里发生。
- 设置页「**浏览体验 → 已看过的照片 N 张 · 重置**」（r455 拍板：紧接「推荐模式」之后，**不再单开「整理记录」分组** —— 推荐模式决定怎么抽、它决定抽过的不再抽，是同一件事的两面）→ `LqConfirmDialog` → `clearSeenKeys()` + `recommendModeRefreshKey++` 重抽。重置只清记录，**不删照片**。护栏 `SettingsSeenPhotosPlacementTest` 钉死位置与「不许再加回 `SectionHeader("整理记录")`」。
- `DeckScreen` 寄存器 208 未涨（改签名不增参数），但**每次动这个文件仍须装机实测**（r449 VerifyError，dexdump 不能当判据）。

## 玻璃采样原点（r484，硬性，别再踩）
- **禁止**用 `positionInRoot()` 的绝对差值当采样偏移。前台页入场动画是 `PredictiveBackContainer.kt:236-243` 的 `graphicsLayer { translationX = progress*screenWidthPx }`——**绘制期**变换：`positionInRoot()` 会把滑动算进去（实测 1667，屏宽 1200），动画结束**不触发布局** ⇒ `onGloballyPositioned` 不再回调 ⇒ 原点永久错值 ⇒ 玻璃采到空白，表现是「背后照片原样透出、只剩描边 + 8% 白」。
- **现行口径**：`recordBackdrop(..., onCoordinates = { coords = it })` 把录制节点 `LayoutCoordinates` 交给玻璃；玻璃用 `layerCoordinates.localPositionOf(selfCoords, Offset.Zero)` 求相对偏移（公共祖先平移自动抵消），且**在绘制期** `sampleOffsetPx()` 取值；绘制用 `translate(-rel.x,-rel.y){ drawLayer(layer) }`，**不要**回到 `size(w,h)+offset`（位置变了不重组合就失准）。
- 护栏 `BackdropSampleOriginTest` 4 条（localPositionOf / 绘制期 / 禁 `.offset(x=-dx)` / 三个前台页 + FilterDock 都传 coords）。新增接玻璃的页面必须同时接 `onCoordinates`，否则该页玻璃等于没画。
- 判据：同位置「相邻像素亮度差均值 `|dx|`」胶囊内应明显低于外部（r483 基线 内 2.86 / 外 3.42 = 没模糊）。

## 液态玻璃材质口径（r483 定，硬性）
- **模糊 14dp**（不是 26dp）。26dp 在三倍屏 = 78px ≈ 半个胶囊高，背后内容被拌成均匀色块 ⇒ 读作毛玻璃。护栏 `Ios27GlassMaterialTest` 钉死。
- **白色只能出现在边缘，不能铺满脸**：上缘柔光浅色 ≤0.16（原 0.65 等于刷 65% 白漆）、specular 亮边浅色 ≤0.55（原 0.85）。`GlassIntensityMapping` 里改，护栏 `GlassRefractionTest` 第 3 条防回潮。
- **选中拇指必须半透明**（白 0.62 + 0.6dp 亮边）。`#F2F2F7@0.9` 那种不透明白片会把整条胶囊读成普通分段控件。
- **lensing（边缘折射）是液态玻璃的定义性特征**：`liquidglass/GlassRefraction.kt` 的 AGSL 在靠外 30% 带内做 UV 内移（默认 7dp），`runCatching` + API33 门禁，**必须 `return content.eval(uv)` 保留 alpha**（写死 1.0 会溢出实心方块）。
- **renderEffect 嵌套顺序：内层折射、外层模糊**。反了（shader 在外）时 `createRuntimeShaderEffect` 的 `content` 绑节点原始输入，会**绕过内层模糊** ⇒ 玻璃变成「没糊的透明片」（r483 真机踩到）。护栏断言两层 index 顺序。

## backdrop 采样原点（r483，硬性 + 有个未修完的坑）
- `BackdropGlassSurface` 用「玻璃自身 `positionInRoot` − 录制层 origin」算采样偏移。**录制节点不在 root (0,0) 时必须传 `layerOrigin`**，否则偏移错位、采到空白 ⇒ 玻璃退化成「透明 + 一圈描边」（真机实测 FilterDock 内外锐度 2.86 vs 3.42，几乎没模糊）。
- 已接：`recordBackdrop(layer) { origin -> }` 回调 + `FilterDock(backdropOrigin=…)`；`ModeToggle` 一直传的是对的。
- ⚠️ **仍未修完**：相册页 `deckAlbumBackdrop` 被**两个节点**录制（日志 origin 1200 与 0 交替），玻璃自身 origin 停在 1667 不随页面 settle 更新。下一手正解 = 把「layer + origin」绑成一个对象、一页一实例，或改录**全屏 root 层**（origin 恒 0）；**别再传 offset 补丁**。

## 深色验收坑（r483）
- App 内 `theme_mode` 若是 `LIGHT`，`cmd uimode night yes` **不生效**（App 不跟随系统）。要改偏好：
  `adb shell "run-as com.liangqing.photos sed -i s/LIGHT/DARK/ shared_prefs/tabula_prefs.xml"`
  —— **sed 里不要写 `<`/`>`**，run-as 的 sh 会 `syntax error: unexpected '<'`。验完 sed 回 `LIGHT` 并核对。

## NAS 四瓦片封面口径（r485，硬性）
- 封面 = **清单里最新的一条**（nasOnly `lastModifiedMillis` / phoneOnly `takenAtMillis` 跳过视频 / sizeMismatch `timeMillis` 跳过视频），**不是** `report.nasOnly.firstOrNull()`——报告按 `identity.key` 排序，头部恒定 ⇒ 永远同一张、看着「不刷新」。
- `NasGalleryRow.coverNasPaths` 给 4 条候选，`NasRowRemoteThumb` 逐条试、全失败退**图标**（不许留空白方格）；隔离区封面取「最新搬入」。
- **图片路径不许落到 `loadVideoFrame`**：404 时 MediaMetadataRetriever 会卡 20s+，候选链轮不到下一张。只有视频扩展名才抽帧，整条包 `withTimeoutOrNull(12s)`。
- 缩略图 URL 一律 `NasEncoding.encode`；`Uri.encode` 不编码 `( ) ! * '`，WebDAV raw 实测 400。

## 操作类按钮不许复制 vm 的闸门（r486 立，硬性）
- 界面层 `onClick` 里**禁止**再写 `if (… vm 已会判断的条件 …)`：一旦复制，vm 的拒绝回执永远发不出去，用户只看到「点了没反应」。r486 真机报障「NAS 独有选中/手势都没法操作」的直接原因就是 `if (selected.isNotEmpty() && backlog?.canCleanUp == true)` 与 `onDeleteEntry = if (canIsolateHere) … else null`。
- 现行口径：**闸门只在 ViewModel 里**，`cleanBacklog` 每条分支都必须给 `NasActionOutcome` 回执（`Done`/`Rejected`）；界面只负责 Toast + 按 `Done.keys` 摘项。**失败绝不提前摘项**（以前上滑无条件 `viewerRemovedKeys + key`，MOVE 失败时照片从清单消失、文件还在 NAS）。
- 清单页的查看器必须按 `shown`（筛选+排序后）顺序构造：`CollectionScreen.onOpen` 第三参传显示顺序，四页（NAS 独有/手机独有/大小不同/隔离区）都用 `viewingOrder`。真机实证错位表现：点第一格打开第 1865 张。
- 缓存态（`proposed == null`，冷启动 `restoreCachedBacklog` 后是常态）不可隔离；页面必须用 `CacheOnlyNotice` 写明原因 + 一键重扫，不许静默。
