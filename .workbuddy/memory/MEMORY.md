# 两清长期约定（工作区级）

> 本文只放跨模块硬规则。页面几何 / 隔离区 / NAS / 归类 / 通知 / 索引 / 账本的细则在 `MEMORY-SUBSYSTEMS.md`
> （**动那几块前必读**，否则会踩已知坑）。判据在 `.workbuddy/skills/liangqing-dev/SKILL.md`，
> 现状与未完成队列在 `docs/HANDOFF.md` 文首。冲突以文档为准并回头改文档。

## 分支 / 未验证改动（r926）
- 动 `CardStack` / 牌堆手势：**没真机滑过绝不放 master**。走 `git checkout -b wip/<轮次>-<内容>` 提交，
  master 留在出货版本，HANDOFF 写清「怎么接着干 + 怎么丢弃」。
- 纯搬移也可能翻车：`SwipeableCardStackContent` 侧位卡片搬走后 detekt 拦「一个 Composable 两个顶层发射源」
  ⇒ 拆成两个函数，别塞进一个 Box（会改布局）。
- ⚠️ 动手前看 `git log -1` 时间；晚于本轮开始 ⇒ 有并行会话在改同一棵树，转只读 + 写文档，别抢 commit/出货
  （r800 撞过：同版本号 3 个包 + 文档小节号重复）。

## 协作（硬性）
- 拍板一律**选择题**（做什么 / 影响面 / 代价 / 风险 / 原因 + 标「（推荐）」），一轮 ≤4 问，答完才动代码；不许开放式提问或代选。
- 改代码前需用户确认；UI 改动浅色 + 深色各跑（纯逻辑 / 数据 / 文案不跑）。**没实测不许写「已修复」**；数字是快照，引用前重量。
- 跨页一致性：浏览 / 详情 / 宫格 / 列表能力对齐，改一页盘点同类页，做不到先问；牌堆 / 重复清理 / 图库瓦片只统一底层构件。
- HANDOFF 文首是唯一未完成队列（§8 是历史）；改文首禁跨段正则，只在前 40 行按行替换，改完 `git diff --numstat` 核删除行数。
- 已否决别再提：牌堆「下拖到底必须落在图集上才提交」；Native/iOS 风格重构（见「视觉与文案」首条）。

## 设备与 adb
- 默认验机 **小米 14（`23127PN0CC` / houji）**：Android 17、1200×2670 / density 480（400dp）、已解锁；无线调试名
  `adb-e152f205-LjxeRr._adb-tls-connect._tcp`（IP 端口会变，`adb mdns services` 现取）。
  **S10e 自 2026-12 起一直离线，不再当默认设备**（其 PIN 1234 / 密度 540 等旧口径作废）。
  主力机只做只读 / 安装，**别往相册推测试图**；前台是别的 App（可能人在用）⇒ 别抢屏。
- adb server 会在两条命令之间被回收 ⇒ 每条命令自包含 `adb start-server; adb connect …; adb -s … …`。
  带 `/sdcard`、`/data` 的 shell 命令加 `MSYS_NO_PATHCONV=1`；串名可带 `(2)` 与空格，禁 `awk $1`。
- **截图铁律**：`adb exec-out screencap -p` 才是真分辨率（`shell screencap /sdcard` + pull 会缩到 1080×2400）。
  点击坐标取 dump 的 `bounds` 中心；dump 偶发留旧 `ui.xml` ⇒ 先 screencap 判态。screencap 会滞后 ⇒ 判页面用
  `topResumedActivity` + 间隔 1s 两次 dump，别把 dump 与截图塞一条命令，判重叠等 ≥1.2s。
- **别连按 `input keyevent 4`**（会退出 App 到系统页 / 别的应用）；回上页用 `am start` 拉回或先 dump 确认。
- adb 模拟不了真长按（`input motionevent DOWN/UP` 被拆成两次事件；`input swipe x y x y 900` 也退化）
  ⇒ 手势类 bug 只能真机或 `sendevent`。
- 改主题 / 开关：`shared_prefs/tabula_prefs.xml` 的 `theme_mode`（无 key 时 sed 无效）；debug 包用
  `run-as … cat > shared_prefs/x.xml < 本地改好的文件`（`sed -i` 经 run-as 会被 `<` 打断）。验完改回。
- 模拟器：`-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`；进程须当前会话持有（别 `&`/Popen）；
  起来后三连（`adb devices` + `sys.boot_completed` + `service check package`），冷启动等 ≥15s，**绝不 `-wipe-data`**。
  宽屏目视用 `wm density 240`（1080×2400 ⇒ 720dp），测完 `wm density reset`。
  `emulator-5554` 的 AVD `tdashcam_phone` 归另一项目，别抢屏 / 重开 / 当成本 App 的 bug。
- detekt：无 modifier 的 @Composable 要 `@Suppress("ModifierMissing","ComposeModifierMissing")`；多顶层声明时
  文件名须与其中之一同名；`mutableStateOf(0)` 被 `MutableStateAutoboxing` 拦 ⇒ `mutableIntStateOf`。
  拆文件两条文件名规则别混：`Filename` = 与其中一个顶层声明同名，`MatchingDeclarationName` = 与**唯一的类 / 对象**同名。

## 交付与工具
- GATE：`cmd //c ".\gradlew.bat :app:testDebugUnitTest :app:detekt :app:lintDebug :app:assembleDebug"`
  （>5 分钟，后台 + 日志）。Gradle 只能 `cmd //c ".\gradlew.bat ..."`。
- 出货 `python tools/lq_ship.py --name "…apk"`（dex 红线 + 文件名版本校验）；装机走 `python tools/lq_install.py`
  （**装完回读版本**，这步不能省，否则「以为装上了」）。
- 常驻工具：`tools/lq_probe.py` / `lq_env.py` / `lq_u2.py` / `lq_dex_audit.py` / `gate.sh`。
- 回执胶囊 3 秒（r781 起撤销窗口 6s），测「点撤销」写同一条命令。
- 模拟器 NAS 真数据：`python tools/lq_mock_align.py prepare` → `node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`
  （lqtest/lqtest，`http://10.0.2.2:8645`）。

## 代码架构（r955 起，加功能前必读）
- 唯一入口 `docs/ARCHITECTURE-BLOCKS.md`。真实瓶颈不是 `when`（37 行），是 `MainActivity` 里 **65 个 remember + 12 个局部业务函数**。
- **一致性台账在 §6.5**：空态 / 顶栏 / 确认框 / 尺寸格式化 / 开关 / 加载态已统一
  （加载态三入口 `LqLoading` / `LqButtonLoading` / `LqLinearProgress`）；输入框待审计。新增控件前先看台账，别再写第五个空态。
- 查重复要**看函数体**，不能只看函数名（r956 把 5 个转发到 `EmptyStateView` 的包装函数误判成 5 套实现）。
- 控件统一正确做法：**触摸区固定 48dp + 视觉缩放走 `graphicsLayer` + 差异（颜色）作参数**，别为「看起来小」去压 `height`。
- StateHolder 用 `@Stable class` + `remember`，**不是 ViewModel**（本仓无 DI，跨配置变更才升级）。
  三条：只持 applicationContext（活过 Activity）、状态 `private set` 改走方法、并发保护进类。标准形态看 `VibrationSoundScreen`。
- 分域按数据风险从低到高：索引（已做）→ 图集 → 媒体池 → 牌堆会话（手感）→ 媒体操作（删数据，最后）。
  **业务逻辑与 Compose 状态是同一团**：搬逻辑必须同时搬状态（`restoreSoftDeleted` 直接读写 4 个 state）。

## UI 架构（r953 起，改界面必读）
- 唯一入口 `docs/ARCHITECTURE-UI.md`。换界面 = 换 `LqDesignSpec`（`ui/theme/LqDesignSpec.kt`），
  `TabulaTheme(designVariant=…)` 是开关，**页面一行不改**。`LqColor/LqRadius/LqFont` 是转发门面，
  新代码直接用 `LqTheme.color/shape/type`。
- 玻璃只有一套核心 `PhysicalLiquidGlassBox`，入口 `AdaptiveGlass`（折射）/ `FrostedGlass`（磨砂回退）/ `GlassBottomSheet`。
  `BackdropLiquidGlassConfig` 仍被 3 个页面当参数类型用，别删。
- 护栏 `VisualLiteralBaselineTest`：页面新增 `Color(0x…)` / `RoundedCornerShape(数字.dp)` 立刻红；
  收紧跑 `python tools/lq_visual_baseline.py --write`，**不许手改基线**。
- 不该 token 化：`Color.Black/White.copy(alpha=…)` 这类效果叠加（阴影、照片压暗、渐变遮罩）——
  问「这个值在别处是不是同一个角色」。
- 加新风格三步：写 `XxxDesign` object → 加 `LqDesignVariant` 枚举并在 `specFor` 接上 → 设置页自动多一项。
- 源码护栏别钉视觉字面量（`GalleryGridUnifiedTest` 踩过），钉「同一档」，否则每次 token 化都误红。

## 视觉与文案
- **Native/iOS 风格重构已被用户否决（2026-12-10）**：暖白画布 / 琥珀强调 / 玻璃面板 / 大 figure 数字 / 氛围光
  （r951，`DESIGN.md` + `NativeDesign.kt`）用户说「不好看，恢复之前」，已 revert（r952）。**不要再主动提这套方向**；
  现有视觉（#F2F2F7 浅底 / 纯黑深底 / 系统蓝 / 10–24 圆角）就是用户认可的基线。要重做先问被否的原因，别重放 `git show 046a1d81`。
- `LqColor.xxx(isDark)`；新角色先定义并同步 `LqColorTokenTest`（浅 #F2F2F7 / 深纯黑 / 卡片白与 #1C1C1E）。
  ⚠️ 批量替换脚本**跳过 `LqColor.kt`**。
- 中文不许用 `TextAlign.Justify`（无效）⇒ 一律 `JustifiedNoteText`（末行不拉伸；`bodySmall` 自带 0.4sp 要叠加）。
  外层不要 `fillMaxWidth`（放进 Row 会把兄弟压成竖排）。
- 确认框只 `LqConfirmDialog`（`LqConfirmDialogOnlyTest`）；弹层底色只走 `lqSheetColor(isDark)`，判深色先量对比度（AA 4.5:1）。
- **单行文本必须显式 `overflow`**：`maxLines = 1` 不写 overflow 默认 `Clip`（硬裁无省略号，用户看不出被截断）。
  卡片元数据两行与顶栏标题 / 计数行要求 `TextOverflow.Ellipsis`；最狠组合 320dp + `font_scale 2.0`，一眼逼出来。
- `ViewModeToggle` 唯一实现在 `MediaBrowser.kt`（不许与首页 `ModeToggle` 合并）。无图标分组横线 `GlassCardDivider`；
  带图标设置项 `Divider(startPadding=52.dp)`。透明度只 0.7/0.5 两档，0.25/0.3/0.4 只用于禁用态与图标。
- 液态玻璃：模糊 18dp（26 糊成色块）；白只在边缘（上缘 ≤0.16、亮边 ≤0.55、拇指白 0.62+0.6dp）；lensing AGSL
  外 30% 带 UV 内移 7dp + API33 门禁；blur 与 refraction 必须 `createChainEffect` 串一条挂同一 graphicsLayer；
  底部双胶囊共享 `GlassDockTokens`；采样禁 `positionInRoot()`（被 `PredictiveBackContainer` 污染），用
  `layerCoordinates.localPositionOf`。浅色玻璃陷阱：白系半透明会隐形，查「关闭态 / 未选中态 / 描边」。
  清单 `docs/GLASS-EDGE-CHECKLIST.md`（G-05 已实测判不改）。
- **文案不许承诺 App 没有的能力**：「先跑一次备份」这类禁止（r799 修的就是它），要写「用 NAS 厂商的 App 或电脑传
  （本 App 只做整理，不能上传）」；`SCAN_INCOMPLETE` 的「重新扫描一次后可用」是对的，别一起改。

## Compose 稳定性 / dex
- 叶子 / 页面级签名吃 `ImmutableList`，调用点 `remember(x) { x.toImmutableList() }` 转换。护栏 `ImmutableCollectionParamsTest`。
  `AlbumEditDialog.existingAlbumNames` 已转，内部 `remember(name, existingAlbumNames)` 两 key 都不能少；
  `DeckScreen.kt` 那处只转了类型，`remember` 待有设备补。
- 被 lint baseline 压住的问题不会因代码变好而消失，**挪行号就翻出来报错** ⇒ 按规则真修（如 `ComposableParamOrder`），
  不重建 baseline 吸收。
- @Composable 不许转发 VM（传 `urlFor` / `authHeader`）；回调进 `LaunchedEffect` 前 `rememberUpdatedState`。
- dex 数字是**单方法寄存器数**（`tools/lq_dex_audit.py --min 150`；`lq_ship.py` 报的是**类**最高）。
  降数只有两条有效：少参数（收进 `@Immutable` 状态对象）/ 把函数体切成**被主函数调用**的子函数；
  删死代码、拆不被调用的组件都不降数。抽子树参数含 `MutableMap` 时 lint `ComposeMutableParameters` 与
  detekt `MutableParams` **两个 ID 都要写**。

## 手势与弹层（r947–r950）
- **弹层不许在「手势进行中」进树**：Compose 在 DOWN 那刻定好 hit path，中途挂进来的节点收不到 down
  ⇒ 其 `pointerInput` / `verticalScroll` 整段失效。凡「按一下就弹」一律**抬手后**入场。
- `pointerInput` 的 key 不含某回调时，块内捕获会永远拿首帧（常 null）⇒ `rememberUpdatedState`。
  长按触发后不再回调 `onTap` ⇒ `wasLongPressing` 要**每次按下清零**。
- **「第一次没反应」先分瞬态 / 稳态**：把可疑组件单独渲进 Robolectric 做「落位后第一次手势」实验。
  r948 真因是**手指位置**：浮层只占屏幕下部，手指停在照片区，而照片区没有消费者 ⇒ 加只盖照片区的转发层
  （点 = 收起 / 上下拖 = 转文字滚动 / 到顶下拖 = 收起）。
- **局部死区**：滚动只挂在正文节点时，卡片其余部分（标题行 / 内边距）任何方向都不响应（r950 实测正文 2227 / 标题行 0）。
  通用修法：根节点把**未被消费**的垂直位移 `dispatchRawDelta` 补进 `scrollState`（同步；更深节点先消费所以不翻倍）。
  「到顶下拖收起」门槛 32dp（96dp 等于无反应）。判断死区要**分区量**，`performTouchInput` 可对任意子节点发手势。
- 浮层打开时挡住左右翻页是可接受取舍（文档写清代价）；**别在查看器顶层加常显卡片**，同一份 OCR 文字只留长按浮层一个入口。

## 排查方法论
- 「数据不更新」先 logcat 证明数据层；「点了没反应」先查 onClick 第二道判门，再查 vm 静默 return。
- 牌堆方向语义：向左滑 = 下一张，向右滑 = 上一张（第一张 `hasPrev=false` 静默回弹，日志 `locked=HORIZONTAL dx=+N` 而 idx 不变）。
  批量验手势前先确认方向，否则会把「设计如此」记成「漏飞」。
- 先查系统浮层（MIUI 横幅 y≈150–400 吃 tap；三星助手浮动菜单右侧 y≈1334px 吃隔离区瓦片）：dump 只抓 App 层，
  `clickable=true` ≠ 结论对。操作前截图；`heads_up_notifications_enabled 0` 验完还原 1。
- **纯搬移 / 纯重构验收**：改前改后各截**同状态** `screencap`，`PIL ImageChops.difference(a,b)` 裁掉状态栏与导航条后
  `getbbox()` 返 `None` ⇒ 逐像素零差异（r953 / r957 靠它证明零观感变化）。
- 死符号普查用词边界正则（`smoothstep` / `smoothstepFast` 虚增）；`AboutScreen` 的 `isNewerVersion` / `fetchLatestRelease`
  是更新链路，不许清。删死代码**禁花括号脚本**（会吞活函数），**编译是唯一裁判**；护栏必须负向验证（改回旧写法要真红）。
- 源码锚点别用字面量找位置又在注释里复述该字面量（r858 抓到注释）。量像素宽度：PIL 扫一行找最长连续色段，
  `px / (density/160) = dp`（浅色找 ≥240 亮段，深色找 35–55 灰段）。
