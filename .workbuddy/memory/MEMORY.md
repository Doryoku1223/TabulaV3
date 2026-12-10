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
- **2026-12-10 起验机设备换成小米 14（`23127PN0CC` / houji）**：Android 17、1200×2670 / density 480（400dp）、已解锁；无线调试名 `adb-e152f205-LjxeRr._adb-tls-connect._tcp`（IP 端口会变，`adb mdns services` 现取）。**S10e 自 12 月起一直离线，不要再当默认设备**。主力机只做只读/安装，**别往相册推测试图**。
- **纯重构/换 token 的验收**：同状态截图 + `PIL ImageChops.difference` 裁掉状态栏与导航条后 `getbbox()` 返 `None` ⇒ 逐像素零差异。r953 用它证明架构改造零观感。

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
## 响应式 / 页面几何（r783–r800）
> 细则（三档令牌、宽屏补白、拆 `*Screen.kt` 两条工序、护栏要求）全在 `MEMORY-SUBSYSTEMS.md`「响应式 / 页面几何」节 —— **动宽屏或拆页面文件前必读**。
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
## 代码架构（r955 起，加功能前必读）
- **唯一入口 `docs/ARCHITECTURE-BLOCKS.md`**。真实瓶颈不是 `when`（只 37 行），是 `MainActivity` 里 **65 个 remember + 12 个局部业务函数**。
- **一致性台账在 `docs/ARCHITECTURE-BLOCKS.md` §6.5**：空态/顶栏/确认框/尺寸格式化/开关/加载态已统一（加载态三个入口：`LqLoading`/`LqButtonLoading`/`LqLinearProgress`）；输入框待审计。新增控件前先看它，别再写第五个空态。
- **查重复要看函数体，不能只看函数名**（r956 把 5 个「转发到 EmptyStateView 的包装函数」误判成 5 套实现）。
- 控件统一的正确做法：**触摸区固定（48dp）+ 视觉缩放走 graphicsLayer + 差异（颜色）作参数**，不要为了"看起来小"去压 `height`。
（`VibrationSoundScreen` 是标准形态：收参数/发回调/零状态）。缺的是**状态持有者**层。
- StateHolder 用普通 `@Stable class` + `remember`，**不是 ViewModel**（本仓无 DI）；跨配置变更才升级。
- 三条规矩：只持 applicationContext（活过 Activity）、状态 `private set` 改走方法、并发保护进类。
- 分域顺序按**数据风险从低到高**：索引（已做）→ 图集 → 媒体池 → 牌堆会话 → 媒体操作。**删除与手感最后动**。
- **业务逻辑与 Compose 状态是同一团**：想搬逻辑必须同时搬状态（`restoreSoftDeleted` 直接读写 4 个 state）。

## UI 架构（r953 起，改界面必读）
- **玻璃只有一套渲染核心**：`PhysicalLiquidGlassBox`。入口是 `AdaptiveGlass`（折射）/ `FrostedGlass`（磨砂回退）/ `GlassBottomSheet`。r954 删掉了死链（`LiquidGlass*` 组件、`LiquidGlassV2.kt`）并压掉 `BackdropLiquidGlassBox` 一层；`BackdropLiquidGlassConfig` 仍被 3 个页面当参数类型用，别删。
- **唯一入口**：`docs/ARCHITECTURE-UI.md`。换界面 = 换 `LqDesignSpec`（`ui/theme/LqDesignSpec.kt`），`TabulaTheme(designVariant=…)` 是开关；**页面一行不改**。`LqColor/LqRadius/LqFont` 是转发门面，新代码直接用 `LqTheme.color/shape/type`。
- **护栏**：`VisualLiteralBaselineTest` —— 页面里新增 `Color(0x…)` / `RoundedCornerShape(数字.dp)` 立刻红。清完存量跑 `python tools/lq_visual_baseline.py --write` 收紧，**不许手改基线**。
- **不该 token 化的**：`Color.Black/White.copy(alpha=…)` 这类效果叠加（阴影、照片压暗、渐变遮罩）——它们表达「在基色上叠一层」，token 化会把设计细节抹平。判断口诀：问「这个值在别处是不是同一个角色」。
- 加新风格三步：写 `XxxDesign` object → 加 `LqDesignVariant` 枚举值并在 `specFor` 接上 → 设置页自动多一项。
- 源码护栏别钉视觉字面量（`GalleryGridUnifiedTest` 踩过）：钉「同一档」，否则每次 token 化都误红。
## 视觉与文案
- **Native/iOS 风格重构已被用户否决（2026-12-10）**：暖白画布 / 琥珀强调色 / 玻璃面板 / 大号 figure 数字 / 氛围光的整套重构（r951，`DESIGN.md` + `NativeDesign.kt`）做了之后用户说"不好看，恢复之前"，已 `git revert`（r952）。**不要再主动提这套方向**；现有视觉（#F2F2F7 浅底 / 纯黑深底 / 系统蓝 / 10-24 圆角）就是用户认可的基线。若要重做先问被否的原因，别直接重放 `git show 046a1d81`。
- `LqColor.xxx(isDark)`；新角色先定义并同步 `LqColorTokenTest`。浅底 #F2F2F7/深底纯黑/卡片白与 #1C1C1E。⚠️ 批量替换脚本**跳过 `LqColor.kt`**。
- `TextAlign.Justify` 对中文无效 ⇒ 一律 `JustifiedNoteText`（末行不拉伸；`bodySmall` 自带 0.4sp 要叠加）。**外层不要 `fillMaxWidth`**（放进 Row 会把兄弟压成竖排）。
- 确认框只 `LqConfirmDialog`（`LqConfirmDialogOnlyTest`）；弹层底色只走 `lqSheetColor(isDark)`（`SheetSurfaceColorTest`），判深色先量对比度（AA 4.5:1）。
- **单行文本必须显式 `overflow`**：`maxLines = 1` 不写 overflow 默认是 `Clip`（硬裁、无省略号，用户看不出被截断）。卡片元数据两行（`ImageCard`/`NasDeckCard`）与顶栏标题/计数行都要求 `TextOverflow.Ellipsis`，护栏 `CardMetadataOverflowTest` + `TopBarLargeFontTest.album detail top bar texts stay single line`。判断「是不是硬裁」：320dp + `font_scale 2.0` 是最狠组合，一眼就能逼出来。
- `ViewModeToggle` 唯一实现在 `MediaBrowser.kt`（与首页 `ModeToggle` 不许合并）。无图标分组横线 `GlassCardDivider`；带图标设置项 `Divider(startPadding=52.dp)`。透明度只 0.7/0.5 两档，0.25/0.3/0.4 只用于禁用态与图标。
- 液态玻璃：模糊 14→18dp（26 糊成色块）；白只在边缘（上缘 ≤0.16、亮边 ≤0.55、拇指白 0.62+0.6dp）；lensing AGSL 外 30% 带 UV 内移 7dp+API33 门禁；blur 与 refraction **必须 `createChainEffect` 串一条**挂同一 graphicsLayer；两枚底部胶囊共享 `GlassDockTokens`；采样禁 `positionInRoot()`（被 `PredictiveBackContainer` 污染），用 `layerCoordinates.localPositionOf`；浅色玻璃陷阱：白系半透明会隐形，查「关闭态/未选中态/描边」。清单见 `docs/GLASS-EDGE-CHECKLIST.md`（G-05 已实测判不改）。
- **文案不许承诺 App 没有的能力**：不许写「先跑一次备份」（r799 修的就是它），要写「用 NAS 厂商的 App 或电脑传上去（本 App 只做整理，不能上传）」；`SCAN_INCOMPLETE` 的「重新扫描一次后可用」是对的，别一起改。
## 索引 / 图库刷新 / 死代码 / 完成页几何（r924–r946）
> 细则全在 `MEMORY-SUBSYSTEMS.md`：OCR 判据与索引池、`MAX(_id)` 回前台刷新、删死代码四条铁律、
> `contentBandWidth` 与 Robolectric 量几何的做法 —— **动这四块前必读**。
> 三条最硬的：① `/proc/pid/maps` 里 mlkit 计数不能判 OCR 没跑；② 删死代码禁用花括号脚本（会吞活函数），编译是唯一裁判；③ 护栏必须负向验证（改回旧写法要真红）。
## 弹层「局部死区」（r950）
- **滚动只挂在正文节点上时，卡片其余部分（标题行/内边距）是死区**：手指落在那里，任何方向都不响应。r950 用「按区域分别上滑」的定点实验才量出来（正文 2227 / 标题行 0）。
- 通用修法：根节点把**未被消费**的垂直位移补进 `scrollState`（`dispatchRawDelta`，同步）——更深节点先跑先消费，所以不会翻倍；`SelectionContainer` 的选词拖动会被消费，也不会被误滚。
- 「到顶下拖收起」门槛别设太大（r948 用了 96dp ⇒ 小段下拖等于无反应），32dp 更合适。
- 判断"死区"要先分区量，不要只测组件中心：`performTouchInput` 可以对任意子节点（标题行）发起手势。

## 反馈对不上时，先核「用户跑的是哪一版」（r949）
- **收到「依然存在」先查装机记录**：`docs/HANDOFF.md` 出货包行（写没写「已装」）+ 仓库根目录 APK 的 mtime + 设备 `dumpsys package | grep versionName`。r946–r948 连续三版都因为 S10e 离线没装上，用户两次复测全跑在 757 上，白排查两轮。
- 装机统一走 `python tools/lq_install.py`（装最新包 + **回读版本**）；「装完回读」这一步不能省，否则会出现"以为装上了"。
- adb 模拟不了真长按：`input motionevent DOWN/UP` 会被拆成两次独立事件（判成轻点），`input swipe x y x y 900` 也退化 ⇒ 手势类 bug 的复现要么 `sendevent`，要么真机。

## 手势与「第一次没反应」（r947）
- **弹层不许在「手势进行中」进树**：Compose 在 DOWN 那一刻就定好 hit path，中途挂进来的节点收不到 down ⇒ 它自己的 `pointerInput`/`verticalScroll` 整段失效（r947「长按出文字卡，第一次下滑划不动」就是这个）。凡是「按一下就弹」的 UI，一律改成**抬手后**再入场。
- `pointerInput` 的 key 不含某个回调时，直接在块里捕获它会永远拿到**首帧**的值（常是 null）⇒ 用 `rememberUpdatedState` 读实时值。
- 长按触发后 Compose **不再回调 `onTap`**，`wasLongPressing` 这类「消费一次」的标志要在**每次按下**清零，否则下一次点击被白白吞掉。
- **「第一次没反应」先分清瞬态还是稳态**：把可疑组件单独渲进 Robolectric 做一次「落位后第一次手势」实验（r948 实测浮层落位后上滑能滚 0→2227），能立刻否掉「hit path 缺失」这类只影响一瞬的解释。r948 的真因是**手指位置**：浮层只占屏幕下部，手指停在照片区，而照片区在浮层打开时没有任何消费者 ⇒ 加一层只盖照片区的转发层（点=收起 / 上下拖=转给文字滚动 / 到顶下拖=收起）。
- 浮层打开时**挡住左右翻页是可以接受的取舍**（阅读中误翻更糟），但要在文档里写清代价。
- **别在查看器顶层加常显卡片**（r690 的搜索「命中片段」白卡，r947 已删）：那个位置留给照片，同一份 OCR 文字只保留长按浮层一个入口。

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
