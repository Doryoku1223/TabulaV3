# 两清长期约定（工作区级）

> **r800 重排**：本文只放**跨模块硬规则**。页面几何 / 隔离区 / NAS 口径 / 归类 / 通知 / 索引 / 账本的细节
> 全部在 `MEMORY-SUBSYSTEMS.md`（**动那几块前必读**，否则会踩已知坑）。判据在
> `.workbuddy/skills/liangqing-dev/SKILL.md`，现状与未完成队列在 `docs/HANDOFF.md` 文首。冲突以文档为准并回头改文档。

## 分支与「未验证改动」（r926）
- **动 `CardStack` / 牌堆手势的改动，没真机滑过就绝不放 master**：master 必须与最新出货包一致，否则下一手会把未验的刀当成已完成。做法：`git checkout -b wip/<轮次>-<内容>` 提交，master 留在出货版本；HANDOFF 写清「怎么接着干 + 怎么丢弃」。
- 纯搬移（函数体逐字未改）也可能有风险：`SwipeableCardStackContent` 的侧位卡片搬走后，`detekt` 会拦「一个 Composable 两个顶层发射源」⇒ 拆成两个函数，不要塞进一个 Box（会改布局）。
## 协作（硬性）
- 拍板一律**选择题**（做什么/影响面/代价/风险/原因 + 标「（推荐）」），一轮 ≤4 问，答完才动代码；不许开放式提问或代选。
- 改代码前需用户确认；UI 改动浅色+深色各跑（纯逻辑/数据/文案不跑）。**没实测不许写「已修复」**；数字是快照，引用前重量。
- 跨页一致性：浏览/详情/宫格/列表能力对齐，改一页盘点同类页，做不到先问。牌堆/重复清理/图库瓦片只统一底层构件。
- HANDOFF 文首是唯一未完成队列（§8 是历史）；改文首禁跨段正则，只在前 40 行按行替换，改完 `git diff --numstat` 核删除行数。
- 已否决别再提：牌堆「下拖到底必须落在图集上才提交」。
- ⚠️ **动手前先看 `git log -1` 的时间**：若提交时间晚于本轮开始，说明有**并行会话**在同一棵树里干活
  （r800 撞过：我的在途改动被另一进程当"上轮被打断"接手 → 3 个同版本号包 + 文档小节号重复）。
  撞上就只读+写文档，别抢 commit/出货。

## 环境与工具
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`；进程须当前会话持有（别 `&`/Popen）。起来后三连（`adb devices`+`sys.boot_completed`+`service check package`），冷启动等 ≥15s。**绝不 `-wipe-data`**。
- 宽屏目视的廉价路线：**模拟器** `wm density 240`（1080×2400 ⇒ 720dp）；测完 `wm density reset`。
- adb server 会被回收 ⇒ 一条命令内自带 `adb start-server`；带 `/sdcard` 或 `/data` 的 shell 命令要 `MSYS_NO_PATHCONV=1`；串名带 `(2)`+空格（`adb -s "adb-xxx (2)._adb-tls-connect._tcp"` 可以，禁 `awk $1`）。真机无线 `adb connect ip:port`，10061 拒绝用 `adb mdns services` 现取端口。
- **截图铁律**：`adb exec-out screencap -p` 才是真分辨率；`adb shell screencap -p /sdcard/x.png`+pull 会缩到 1080×2400。点击坐标取 dump 的 `bounds` 中心；`uiautomator dump` 偶发留旧 `ui.xml` ⇒ 先 screencap 判态再信 dump。
- **别连按 `input keyevent 4`**：会退出 App 到系统页/别的应用。回上页用 `am start` 拉回或先 dump 确认。
- 改主题/开关：`shared_prefs/tabula_prefs.xml` 的 `theme_mode`（无 key 时 sed 无效）；debug 包用
  `run-as … cat > shared_prefs/x.xml < 本地改好的文件`（`sed -i` 经 run-as 会被 `<` 打断）。验完改回。
- 出货 `python tools/lq_ship.py --name "…apk"`（dex 红线+文件名版本校验）；GATE 用 `cmd //c ".\gradlew.bat :app:testDebugUnitTest :app:detekt :app:lintDebug :app:assembleDebug"`（>5 分钟，后台+日志）。Gradle 只能 `cmd //c ".\gradlew.bat ..."`。
- 模拟器 NAS 真数据：`python tools/lq_mock_align.py prepare` → `node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`（lqtest/lqtest，`http://10.0.2.2:8645`）。
- detekt：无 modifier 的 @Composable 要 `@Suppress("ModifierMissing","ComposeModifierMissing")`；多顶层声明时文件名须与其中之一同名；`mutableStateOf(0)` 会被 `MutableStateAutoboxing` 拦 ⇒ 用 `mutableIntStateOf`。
- 回执胶囊 3 秒（r781 起撤销窗口 6s），测「点撤销」写同一条命令。常驻工具：`tools/lq_probe.py`/`lq_env.py`/`lq_ship.py`/`lq_u2.py`/`gate.sh`。
- **设备验证默认用备机（Galaxy S10e / `SM_G970U` / `beyond0q`，无线调试），锁屏 PIN `1234`**（用户 2026-11-26 提供）：
  `input keyevent 224` → 上滑 → `input text 1234` → `input keyevent 66`；判据 `dumpsys trust` 的 `deviceLocked=0`。
  ⚠️ **adb server 会在两条命令之间被回收**，无线连接跟着断 ⇒ 每条命令自包含：
  `adb start-server; adb connect <ip:port>; adb -s <ip:port> …`；IP/端口会变，用 `adb mdns services` 现取（认 `R58M21V1JTB`）。
  备机密度覆盖 **540**（物理 480）= 320dp，**测完保持 540，别 `wm density reset`**。
  **`screencap` 0 字节不是证据**（熄屏也是 0；直写常得全黑图）。
- **模拟器 `emulator-5554` 的 AVD 叫 `tdashcam_phone`，归另一个项目用**（前台会被 `com.tdashcam.studio` 抢走、adb 反复 offline）
  ⇒ 不要抢屏、不要重开、更别当成两清 App 的 bug；确认没人用才碰。
- 主手机只做**只读/安装**。在线但前台是别的 App（可能人在用）⇒ 别抢屏；`lq_u2.py peek` 在 App 未运行时无数据，受控采样必须切前台。

## 响应式（r783–r800）
- 唯一来源 `LqResponsive.kt`，三档 COMPACT(<400)/REGULAR(400–599)/EXPANDED(≥600)：contentHorizontal 16/20/24、actionSize 40/44/44、actionGap 6/8/10、topBarSideGutter 40/52/52、rowValueMax 128/200/240、dialogWidth 280/320/360、**dialogCardMaxWidth 宽屏=360 其余 `Dp.Infinity`**；contentMaxWidth 仅 EXPANDED=640。
- 宽屏补白**加在左右 padding 上**（天然对称，别套限宽 Box）：`wideSideGutter()=(屏宽−640)/2` 给文案页/卡片列表页/**整页式弹窗**；`deckSideGutter()=(屏宽−520)/2` 给牌堆顶栏（跟 `deckCardMaxWidth()` 走，**不用 640**）。
- `widthIn(max).fillMaxWidth()` 顺序不能反（反了宽度被父约束钉死）；`Modifier.lqContentWidth()` 必须是**顶层扩展**。
- 网格靠列数令牌铺满不算漏页：`photoGridColumns(user)` 宽屏只 +1 列、上限 8。
- ⚠️ `albumGridColumns()` **没有活的消费方**（唯一调用点在零引用死件 `DraggableAlbumsGrid.kt`）。真渲染图集的是 `CategorizedAlbumsView.kt` 的 `DraggableAlbumsGridInternal`，**固定 3 列**，窄屏宽屏都是 3 —— r784 的「窄屏 2/宽屏 3」视觉上从未生效（720dp 瓦片 226dp 已目视合理）。改列数或删死件**都要拍板**。
- **护栏要钉"容器/函数体"，不是"文件里出现过字符串"**：r796 的文件级 `contains("wideSideGutter")` 让
  `NasSyncScreen.kt` 里的整页式弹窗被顺带算成已覆盖；r799 钉了零引用死件。现在有
  `LqResponsiveTest.every screen file is classified`（枚举 `*Screen.kt`）+ `WideDialogGutterTest`（按函数体切片 +
  要求符号在仓库出现 ≥2 次）。**r852 又暴露一层**：设置页四个二级页挤在同一文件里蹭主页那一处过关，
  720dp 上其实一直只有 20dp 死边距 ⇒ 拆文件时必须为每个新 `*Screen.kt` 重新判分类语义（不是照抄原文件那一类）。
- **拆 `*Screen.kt` 的两条固定工序**（r851/r852 连栽两次）：① 先建「区段内声明 × 区段外调用点」依赖表，
  `private` 是文件级作用域、跨页共用件必须放宽 `internal` 并放进共享件文件；② detekt baseline 按「文件$函数」冻结，
  搬移即失效 ⇒ 就地补 `@Suppress("ModifierMissing","ComposeModifierMissing")`，只删失效条目、不重建 baseline。
- 已完成别重查：网格页 notice 条与铺满宫格同宽（别按 640 收窄）；全源码无 ≥300dp 写死宽度；`MonthDrilldownPicker` 靠 `AlbumCleanupScopePage` 外层 padding 继承补白。
- 备用机 S10e 密度被覆盖成 540（物理 480）⇒ 1080/3.375=**320dp**，`<400` 覆盖 320/360/375/393。测完 `wm density 540`（`reset` 掉 480）。
- 首启「使用前须知」的放行判据不许只看 `scrollState.maxValue > 0`（宽屏一屏装得下时恒 0 ⇒ 按钮永久灰着，
  r800 已修成 `noticeFitsOnOneScreen`，护栏 `DisclaimerFitsOnOneScreenTest`）。

## dex
- 数字是**单方法寄存器数**（`tools/lq_dex_audit.py --min 150`）；`lq_ship.py` 报的是**类**最高。加参数/加分支都抬。
- 降数只有两条有效：少参数（收进 `@Immutable` 状态对象）／把函数体切成**被主函数调用**的子函数。拆不被调用的组件、删死代码都不降数。
- 实测（r777 232→204）：抽只读子树成私有 @Composable，参数全为值+回调、零状态写回；带状态写回先收进 `remember` holder。
- 抽子树参数含 `MutableMap`：lint `ComposeMutableParameters` 与 detekt `MutableParams` **两个 ID 都要写**。

## Compose 稳定性（r794–r800）
- 叶子/页面级签名吃 `ImmutableList`，**调用点 `remember(x) { x.toImmutableList() }` 转换**，别把类型往上传。护栏 `ImmutableCollectionParamsTest`。
- `AlbumEditDialog.existingAlbumNames` 已 ImmutableList；内部 `remember(name, existingAlbumNames)` 两个 key 都不能少。`DeckScreen.kt` 那处只转了类型，`remember` 待有设备补。
- **被 lint baseline 压住的问题不会因代码变好而消失，挪行号就翻出来报错**。撞上按规则真修（如 `ComposableParamOrder` 把无默认值参数排前面），**不重建 baseline 吸收**。
- detekt：@Composable 不许转发 VM（传 `urlFor`/`authHeader`）；回调进 `LaunchedEffect` 前 `rememberUpdatedState`。

## 视觉与文案
- `LqColor.xxx(isDark)`；新角色先定义并同步 `LqColorTokenTest`。浅底 #F2F2F7/深底纯黑/卡片白与 #1C1C1E。⚠️ 批量替换脚本**跳过 `LqColor.kt`**。
- `TextAlign.Justify` 对中文无效 ⇒ 一律 `JustifiedNoteText`（末行不拉伸；`bodySmall` 自带 0.4sp 要叠加）。**外层不要 `fillMaxWidth`**（放进 Row 会把兄弟压成竖排）。
- 确认框只 `LqConfirmDialog`（`LqConfirmDialogOnlyTest`）；弹层底色只走 `lqSheetColor(isDark)`（`SheetSurfaceColorTest`），判深色先量对比度（AA 4.5:1）。
- **单行文本必须显式 `overflow`**：`maxLines = 1` 不写 overflow 默认是 `Clip`（硬裁、无省略号，用户看不出被截断）。卡片元数据两行（`ImageCard`/`NasDeckCard`）与顶栏标题/计数行都要求 `TextOverflow.Ellipsis`，护栏 `CardMetadataOverflowTest` + `TopBarLargeFontTest.album detail top bar texts stay single line`。判断「是不是硬裁」：320dp + `font_scale 2.0` 是最狠组合，一眼就能逼出来。
- `ViewModeToggle` 唯一实现在 `MediaBrowser.kt`（与首页 `ModeToggle` 不许合并）。无图标分组横线 `GlassCardDivider`；带图标设置项 `Divider(startPadding=52.dp)`。透明度只 0.7/0.5 两档，0.25/0.3/0.4 只用于禁用态与图标。
- 液态玻璃：模糊 14→18dp（26 糊成色块）；白只在边缘（上缘 ≤0.16、亮边 ≤0.55、拇指白 0.62+0.6dp）；lensing AGSL 外 30% 带 UV 内移 7dp+API33 门禁；blur 与 refraction **必须 `createChainEffect` 串一条**挂同一 graphicsLayer；两枚底部胶囊共享 `GlassDockTokens`；采样禁 `positionInRoot()`（被 `PredictiveBackContainer` 污染），用 `layerCoordinates.localPositionOf`；浅色玻璃陷阱：白系半透明会隐形，查「关闭态/未选中态/描边」。清单见 `docs/GLASS-EDGE-CHECKLIST.md`（G-05 已实测判不改）。
- **文案不许承诺 App 没有的能力**：不许写「先跑一次备份」（r799 修的就是它），要写「用 NAS 厂商的 App 或电脑传上去（本 App 只做整理，不能上传）」；`SCAN_INCOMPLETE` 的「重新扫描一次后可用」是对的，别一起改。

## 索引与「没生效」类排查（r924）
- **OCR/场景索引的池子不会自动跟着相册变**：`allImages` 只在「权限变化 / 显式刷新 / resume 且为空」重载。`LocalIndexRunner` 现已自带 `refreshPoolIfDirty`（观察者置脏 → 每轮开跑前 `getAllImages()` 换池），**但它不解决图库列表本身**（见 TODO P1-9）。
- **`/proc/<pid>/maps | grep -c mlkit` 不能判「OCR 没跑」**：`OcrIndexer` 在 `finally` 里 `recognizer.close()`，跑完就卸载。可靠判据：native `Loading mlkit-google-ocr-models` 日志 / `LqIndex` 池刷新日志 / 重启后搜索命中。另外 `pending.isEmpty()` 时它在 `getClient(...)` **之前**就 return，所以「maps=0」往往只是没活干。
- **新增中文字面量（连 `Log.w` 也算）会撞 `I18nBaselineTest`**：开发者日志用 ASCII；确需中文就显式写进 `docs/i18n-locked.txt`。日志要用 `Log.w`（release 只剥 v/d/i）。

## 图库刷新时机（r925）
- **`allImages` 不会自己跟着相册变**：只在「权限变化 / 显式刷新 / ON_RESUME 且为空」重载。现在 `MainActivity` 在非首次 ON_RESUME、池子非空时也会用 `MediaLibraryRefresh.read`（`MAX(_id)` LIMIT 1，毫秒级）对比 `lastMediaStamp`，变了才 `resumeReloadTick++`；加载前读代数、成功后落账（幂等）。**只在新增时触发**，系统相册里删除不改变 `MAX(_id)`。
- 刻意**不**注册 ContentObserver 做前台实时刷新：本 App 自己的导入/复制也会触发，会把用户整理到一半的牌堆重排。
- 图库**瓦片计数**（`AlbumManager.imageCount`）与相册页实物数可能不一致（r925 实测 Camera 瓦片 10 vs 相册 8 照片+3 视频=11，下拉刷新仍 10），是另一条计数路径，别误判成列表没刷新。

## 删死代码（r945 补充）
- **二次复核「疑似在用」时，`git log -S` 会漏「删调用 + 加同名注释」的提交**（净计数不变）⇒ 必须看 diff 或直接读注释语义。r945 的 `probeRecentPhotos` 就是这样被误判成「注释声称在用」。
- KDoc 声称「界面在用」不等于在用：`isCacheStale` 的注释从 r70 起就是过期的，真实刷新链是另一条（间隔节流）。
- 删完调用点后若该文件有中文字面量，i18n 基线会变松（`CardPlaceResolver` 34→29），要 `--write --file` 收紧。

## 删死代码（r944）
- **按「符号名 + 花括号配平」写脚本批量删，一定会吞相邻活函数**（r944 在 AlbumCleanupEngine / RoomMediaFeatureStore 各撞一次）。做法：删完立刻 `compileDebugKotlin`，报未解析引用就整文件 `git checkout --` 回滚，别手工补。
- 删完必查副产品：空 `companion object`（detekt `EmptyClassBlock`）、只被删函数调用的私有函数（`UnusedPrivateMember`）、孤儿 data class。
- 删除会让 i18n 基线「变松」（字符数下降），`I18nBaselineTest` 要求精确相等 ⇒ `python tools/lq_i18n_baseline.py --write --file <路径>` 收紧（会重写整份文件，但只有那行变）。
- **Room `@TypeConverter` 是编译期契约，零引用也不能删**（r922 死代码文档在这里误判过两个）。

## 完成页按钮与「几何类」验收（r946）
- **`LqButton` 的 `contentBandWidth`**：传了 = 「图标+8dp+文字」放进固定宽内容带并左对齐（多枚共用同一值 ⇒ 图标与文字起点成列）；不传 = 原「wrap + 居中」，其余调用点像素不变。完成页带宽由 `rememberCompletionButtonBand` 按最长标签算出（28dp 图标槽 + 文字，按页宽−页内边距−构件 40dp 封顶），三枚共同 `heightIn(min = 带内 2 行最大实测高度)`。文字样式唯一来源 `lqButtonTextStyle()`，量宽必须再过 `LocalTextStyle.current.merge(...)`（Text 内部就这么合并）。
- **Robolectric 能量几何**：`createComposeRule` + `@GraphicsMode(NATIVE)` + `Box(Modifier.requiredSize(w.dp,h.dp))`（窗口宽度会被 qualifiers 决定，用 requiredSize 才可控）+ 覆盖 `LocalDensity(Density(density, fontScale))` 模拟字号；`mainClock.autoAdvance=false` 后 `advanceTimeBy` + 若干 `advanceTimeByFrame`。`boundsInRoot` 在合并语义树里给的是**按钮**（MergeDescendants），文字要用 `useUnmergedTree = true`。
- **无限动画会让 `waitForIdle` 与 `captureToImage()` 超时**（呼吸动画/礼花）。要截图就 `createAndroidComposeRule` + `activity.window.decorView.draw(Canvas(bmp))`，绕开 Compose 的 idle 等待。
- **护栏要负向验证**：把修复临时改回旧写法，确认用例真的红（r946 得到 `expected:<505.0> but was:<520.0>`），再改回来 —— 否则不知道测的是不是空转。

## 排查方法论
- 「数据不更新」先 logcat 证明数据层；「点了没反应」先查 onClick 第二道判门再查 vm 静默 return。
- 牌堆**方向语义**：向左滑 = 下一张；向右滑 = 上一张（第一张时 `hasPrev=false` 静默回弹，`dragEnd shuffle` 日志 `locked=HORIZONTAL dx=+N` 而 idx 不变）。用 `input swipe` 批量验手势前先确认方向，否则会把「设计如此」记成「漏飞」。
- 先查系统浮层（MIUI 横幅 y≈150–400 吃 tap；三星「助手浮动菜单」固定右侧 y≈1334px 吃「隔离区」瓦片）：dump 只抓 App 层，`clickable=true` ≠ 结论对。操作前先截图；`heads_up_notifications_enabled 0` 验完还原 1。
- `screencap` 会滞后 ⇒ 判页面用 `topResumedActivity`+间隔 1s 两次 dump；别把 dump+截图塞一条命令；判重叠等 ≥1.2s。
- 判模糊 A/B 关 `liquid_glass_lab_enabled`+同坐标像素梯度，排除前景文字。
- 死符号普查用词边界正则（`smoothstep`/`smoothstepFast` 虚增）；`AboutScreen` 的 `isNewerVersion`/`fetchLatestRelease` 是更新链路，不许清。
- **纯搬移/纯重构的验收**：改前改后各截一张**同状态** `screencap`，`PIL ImageChops.difference(a,b).getbbox()` 返 `None` ⇒ 逐像素零差异（连状态栏时钟一起对上才算同状态）。比目视快且可复现；r857 用它证明抽卡片绘制零观感变化。
- 真机导航先 dump 取实时坐标；搬走的文件 WebDAV MOVE 搬回并核对两处目录；测试加的忽略/回收记录清掉。
- 拆文件时 detekt 有**两条**文件名规则别混：`Filename`=与其中一个顶层声明同名；`MatchingDeclarationName`=与**唯一的类/对象**同名（同名函数不算）。文件里只剩一个类就按类名起。
- 源码锚点若用 `lastIndexOf("weight(1f)")` 这类**字面量找位置**，注释里也别复述该字面量 —— r858 我在新组件文档注释里写了 `weight(1f)`，锚点抓到注释、判定失效、测试红。
- 量像素宽度：PIL 扫一行找最长连续色段，`px / (density/160) = dp`；浅色找 ≥240 亮段，深色找 35–55 灰段（黑底卡片）。
