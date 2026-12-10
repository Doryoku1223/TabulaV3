# 两清长期约定（跨模块硬规则）

> 细则（页面几何 / 隔离区 / NAS / 归类 / 通知 / 索引 / 账本）在 `MEMORY-SUBSYSTEMS.md`，**动那几块前必读**。
> 判据在 `.workbuddy/skills/liangqing-dev/SKILL.md`；现状与未完成队列在 `docs/HANDOFF.md` 文首 + `docs/TODO.md`。
> 冲突以文档为准，并回头改文档。

## 分支 / 未验证改动（r926）
- 动 `CardStack` / 牌堆手势：**没真机滑过绝不放 master**。走 `wip/<轮次>-<内容>` 分支，master 留出货版本，HANDOFF 写「怎么接着干 / 怎么丢弃」。
- ⚠️ 动手前看 `git log -1` 时间：晚于本轮开始 ⇒ 有并行会话，转只读 + 写文档，别抢 commit / 出货。

## 协作（硬性）
- 拍板一律**选择题**（做什么 / 影响面 / 代价 / 风险 / 原因 + 标「（推荐）」），一轮 ≤4 问，答完才动代码；不许开放式提问或代选。
- 改代码前需用户确认；UI 改动浅色 + 深色各跑。**没实测不许写「已修复」**；数字是快照，引用前重量。
- 跨页一致性：改一页盘点同类页，做不到先问；牌堆 / 重复清理 / 图库瓦片只统一底层构件。
- HANDOFF 文首是唯一未完成队列；改文首只在前 40 行按行替换，禁跨段正则，改完 `git diff --numstat` 核删除行数。
- 已否决别再提：牌堆「下拖到底必须落在图集上才提交」；Native/iOS 风格重构（r951→r952）。

## 设备与 adb
- 默认验机 **小米 14（`23127PN0CC`/houji）**，Android 17、1200×2670 / density 480（400dp）；无线 `adb-e152f205-LjxeRr`（IP 端口用 `adb mdns services` 现取）。S10e 自 2026-12 离线，旧口径（PIN 1234 / 密度 540）作废。**主力机只读 / 安装，别推测试图**；前台是别的 App 别抢屏。2026-12-10 夜实测**已锁屏且 PIN 未知** ⇒ 夜间别假设能截图。
- adb server 会在两条命令之间被回收 ⇒ 每条命令自包含 `adb start-server; adb connect …; adb -s … …`；带 `/sdcard`、`/data` 的命令加 `MSYS_NO_PATHCONV=1`；串名可带 `(2)` 与空格，禁 `awk $1`。
- **截图**：`adb exec-out screencap -p` 才是真分辨率（`shell screencap` + pull 会缩到 1080×2400）；坐标取 dump 的 `bounds` 中心；dump 常留旧 `ui.xml` ⇒ 先 screencap 判态；screencap 会滞后 ⇒ 判页面用 `topResumedActivity` + 间隔 1s 两次 dump。
- **别连按 `input keyevent 4`**（退出 App）；回上页用 `am start` 或先 dump。
- adb 模拟不了真长按（`input motionevent DOWN/UP` 被拆两次；`input swipe x y x y 900` 退化）⇒ 手势 bug 只能真机或 `sendevent`。
- 改主题：`shared_prefs/tabula_prefs.xml` 的 `theme_mode`（无 key 时 sed 无效）；debug 包用 `run-as … cat > … < 本地文件`（`sed -i` 经 run-as 会被 `<` 打断）。验完改回。
- 模拟器 `-no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`；进程须本会话持有（别 `&`）；起来后三连（`adb devices` + `sys.boot_completed` + `service check package`），冷启动 ≥15s，**绝不 `-wipe-data`**。宽屏目视 `wm density 240`（⇒720dp），测完 `reset`。`emulator-5554` 的 AVD 归另一项目，别碰。
- detekt：无 modifier 的 @Composable 加 `@Suppress("ModifierMissing","ComposeModifierMissing")`；多顶层声明时文件名须与其一同名；`mutableStateOf(0)` 用 `mutableIntStateOf`；文件名两规则：`Filename`=与某个顶层声明同名，`MatchingDeclarationName`=与唯一的类 / 对象同名。

## 交付与工具
- GATE：`cmd //c ".\gradlew.bat :app:testDebugUnitTest :app:detekt :app:lintDebug :app:assembleDebug"`（>5 分钟，后台 + 日志；**必须 `--rerun-tasks`** 才是全量）。
- 出货 `python tools/lq_ship.py --name "…apk"`（dex 红线 + 文件名版本校验）；装机 `python tools/lq_install.py`（**装完回读版本**）。
- 常驻工具：`tools/lq_probe.py` / `lq_env.py` / `lq_u2.py` / `lq_dex_audit.py` / `gate.sh`。回执胶囊 3 秒（撤销窗口 6s），测撤销写同一条命令。
- 模拟器 NAS 真数据：`python tools/lq_mock_align.py prepare` → `node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`（lqtest/lqtest，`http://10.0.2.2:8645`）。

## 代码架构（加功能前必读）
- 唯一入口 `docs/ARCHITECTURE-BLOCKS.md`。瓶颈是 `MainActivity` 的 **65 个 remember + 12 个局部业务函数**（不是 `when`）。
- **一致性台账 §6.5**：空态 / 顶栏 / 确认框 / 尺寸格式化 / 开关 / 加载态 / 输入框已统一（输入框只两级：`LqSearchRow` / `LqFormField`，其余三处是设计决定）。新增控件前先看台账。
- 查重复要**看函数体**（r956 把 5 个转发包装误判成 5 套实现）。
- 控件统一做法：**触摸区固定 48dp + 视觉缩放走 `graphicsLayer` + 差异作参数**，别压 `height`。
- StateHolder 用 `@Stable class` + `remember`，**不是 ViewModel**；只持 applicationContext、状态 `private set` 走方法、并发保护进类。
- 分域按风险从低到高：索引（已做）→ 图集 → 媒体池 → 牌堆会话 → 媒体操作。**搬逻辑必须同时搬状态**。

## UI 架构（改界面必读）
- 唯一入口 `docs/ARCHITECTURE-UI.md`。换界面 = 换 `LqDesignSpec`，`TabulaTheme(designVariant=…)` 是开关，**页面不改**；新代码用 `LqTheme.color/shape/type`。
- 玻璃唯一核心 `PhysicalLiquidGlassBox`，入口 `AdaptiveGlass` / `FrostedGlass` / `GlassBottomSheet`；`BackdropLiquidGlassConfig` 仍被 3 页当参数类型，别删。
- 护栏 `VisualLiteralBaselineTest`（页面新增 `Color(0x…)` / `RoundedCornerShape(数字.dp)` 立刻红）；收紧跑 `lq_visual_baseline.py --write`，**不许手改基线**。
- 不该 token 化：`Black/White.copy(alpha=…)` 这类效果叠加。口诀：「这个值在别处是不是同一个角色」。
- 加新风格三步：写 `XxxDesign` → 加 `LqDesignVariant` 并在 `specFor` 接上 → 设置页自动多一项。

## 视觉与文案
- **Native/iOS 重构已被否（2026-12-10）**，已 revert；现有 #F2F2F7 浅底 / 纯黑深底 / 系统蓝 / 10–24 圆角是基线。**不要再主动提**。
- `LqColor.xxx(isDark)`；新角色同步 `LqColorTokenTest`。⚠️ 批量替换脚本**跳过 `LqColor.kt`**。
- 中文 `TextAlign.Justify` 无效 ⇒ 用 `JustifiedNoteText`；外层不要 `fillMaxWidth`（放进 Row 会压成竖排）。
- 确认框只 `LqConfirmDialog`；弹层底色只走 `lqSheetColor(isDark)`。
- **单行文本必须显式 `overflow`**（`maxLines=1` 默认 `Clip` 硬裁）；最狠组合 320dp + `font_scale 2.0`。
- `ViewModeToggle` 唯一实现在 `MediaBrowser.kt`（不与首页 `ModeToggle` 合并）。无图标分组线 `GlassCardDivider`；带图标设置项 `Divider(startPadding=52.dp)`。透明度只 0.7/0.5 两档。
- 液态玻璃：模糊 18dp；白只在边缘；lensing 外 30% 带内移 7dp + API33 门禁；blur 与 refraction 必须 `createChainEffect` 串一条；采样禁 `positionInRoot()`，用 `layerCoordinates.localPositionOf`。清单 `docs/GLASS-EDGE-CHECKLIST.md`。
- **文案不许承诺 App 没有的能力**（如「先跑一次备份」）；要写「用 NAS 厂商 App 或电脑传（本 App 只整理，不能上传）」。

## Compose / dex
- 叶子/页面级签名吃 `ImmutableList`，调用点 `remember(x) { x.toImmutableList() }`。护栏 `ImmutableCollectionParamsTest`。
- 被 lint baseline 压住的问题**挪行号就翻出来** ⇒ 按规则真修，不重建 baseline。
- @Composable 不许转发 VM（传 `urlFor` / `authHeader`）；回调进 `LaunchedEffect` 前 `rememberUpdatedState`。
- dex 数字是**单方法寄存器数**（`lq_dex_audit.py --min 150`；`lq_ship.py` 报类最高）。降数只有两条：少参数（收进 `@Immutable`）/ 切成**被主函数调用**的子函数。参数含 `MutableMap` 时 lint `ComposeMutableParameters` + detekt `MutableParams` 两个 ID 都写。

## 手势与弹层（r947–r950）
- **弹层不许在「手势进行中」进树**（DOWN 那刻已定 hit path）⇒ 「按一下就弹」一律**抬手后**入场。
- `pointerInput` key 不含某回调 ⇒ 块内捕获拿首帧（常 null），用 `rememberUpdatedState`；长按后不再回调 `onTap` ⇒ 一次性标志**每次按下清零**。
- 「第一次没反应」先分瞬态/稳态：Robolectric 做「落位后第一次手势」实验。r948 真因是**手指位置**（照片区无消费者）⇒ 加只盖照片区的转发层。
- **局部死区**：滚动只挂正文时，标题行 / 内边距不响应（r950 实测 2227 / 0）。修法：根节点把**未被消费**的垂直位移 `dispatchRawDelta` 补进 `scrollState`；收起门槛 32dp（96dp 等于无反应）；判断死区要**分区量**。
- 浮层打开时挡左右翻页是可接受取舍（写清代价）；**别在查看器顶层加常显卡片**。

## 排查方法论
- 「数据不更新」先 logcat 证明数据层；「点了没反应」先查 onClick 第二道判门再查 vm 静默 return。
- 牌堆方向：左滑 = 下一张，右滑 = 上一张（第一张 `hasPrev=false` 静默回弹）。批量验手势前先确认方向。
- 先查系统浮层（MIUI 横幅吃 tap；三星侧边浮动菜单吃瓦片）；`clickable=true` ≠ 结论对。
- **纯搬移验收**：改前改后同状态截图 + `PIL ImageChops.difference(...).getbbox()` 返 `None`。⚠️ Roborazzi 节点截图在 Windows 有数像素抖动，红线以 PIL 复核为准；`captureRoboImage` 需 `-Proborazzi.test.record=true` 才落盘。
- 死符号普查用词边界正则；`AboutScreen` 的 `isNewerVersion` / `fetchLatestRelease` 不许清；删死代码**禁花括号脚本**（会吞活函数），**编译是唯一裁判**；护栏必须**负向验证**。
- 源码锚点别用字面量找位置又在注释里复述它。量像素宽：PIL 扫一行最长连续色段，`px/(density/160)=dp`。
