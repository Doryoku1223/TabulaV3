# 两清（LiangQing）交接文档

## 🚨 换手第一屏（r977 交接 · 2026-12-13）

> **只读 §0–§4 就能开工**；逐轮明细在 `## r9xx` 小节（`grep -n "^## r9" docs/HANDOFF.md` 定位）。
> ⚠️ `#### 历史：r765 交接清单` 与其后的 **§7–§12** 是 **r765 时代快照**（§9 判定不做、§10 红线仍有效），其余**不要当现状读**。

### 0. 一句话现状

- **基线**：`master` 干净；**r977 的代码提交 = 本轮 commit**，其后只应有文档提交（`git log --oneline | head`）；
  代码 **r977**，版本 **786 / 0.62.98-liangqing**（`app/build.gradle.kts:34`）。
  **远端现状**：原仓 `origin` 只读（403），已 fork 到 `clrs520/TabulaV3` 并把整条线推成分支
  `r977-p1-16-cleanup`（1314 笔，备份已落地），草稿 PR 是 `Doryoku1223/TabulaV3#17`。
  PR 当前 **CONFLICTING**：上游比我们多 5 笔（含 #16 的 110 文件改动），要合并得先解冲突再过一轮真机。
- **出货包**：`两清-r977-文档屏幕月份与MainActivity字面量收口-0.62.98.apk`（debug，134,752,231 B，md5 `2d2782b2bd2b8000beb8d80f01cee595`），
  **未装设备**。旧包全在仓库根目录，**不删**。
- **门禁（r977 全量实跑，2m12s）**：`testDebugUnitTest` **1790 / 0 失败 / 8 skipped**
  + detekt **0** + lint **0 Error / 225 warning**；dex 20 个、最高 **207** `NasDeckScreenKt`（红线 255）。
- **这一轮改了什么**：P1-16 **文档 15、屏幕 15、月份 7、MainActivity 3** 四组一起清，
  基线 **43 → 6 处 / 14 → 5 文件**。新开 `LqShapes.microTag = 3dp` + `LqRadius.MicroTag`（两个消费者）
  与 `LqIconTint.PurpleAlt`(#AF52DE)。**全部逐位同值**，没有有意改像素。见 `## r977`。
- **上一轮（r976）**：小构件 26→0 + 重复清单 14→0，`LqSurfaceTone` 加 8 个定义，基线 83→43，出货 785。见 `## r976`。
- **上上轮（r975）**：统计族 25→2 + 玻璃族 19→0，新建 `LqTrendTone` + `VideoBlue` + `SwitchTrackOff`，基线 125→83，出货 784。见 `## r975`。
- **上一轮（r968 + r969 复查）**：查看器族 23 处全清并新建 `LqViewerTone`，复查撤 `dot`、顶圆角统一 24dp（有意改像素）；基线 234→211。见 `## r968`。
- **唯一没做完的事**：**r958 / r959 / r960 / r965–r977 都没上真机人眼看过**（只有模拟器与 Robolectric golden）。
  r958 装机时设备锁屏（PIN 未知），r959–r961 真机不在网内。解锁并联网后一并补，清单见 `## r958`–`## r960` 各节 §五。
- **一句话判断**：代码侧干净（门禁全绿）；P1-16 **已经清零**：剩下 6 处都是**用户拍板保留**的
  （统计 999dp/3dp、下钻 7dp、About 18dp、搜索框 11dp、教程演示灰 #787880），不打算再收。
  风险仍是「几轮结构改动没上过真机」。

### 1. 接手第一件事（照做，别跳；约 15 分钟）

1. **核基线**：`git log -1` → `git status`（应干净）→ `sed -n '33,36p' app/build.gradle.kts`（应 779 / 0.62.91）。
2. **读三份判据**（只读这三份就够开工）：
   `.workbuddy/skills/liangqing-dev/SKILL.md`（硬规则）、
   `docs/ARCHITECTURE-BLOCKS.md`（代码分层 + **§6.5 一致性台账**）、
   `docs/ARCHITECTURE-UI.md`（换界面机制）。
3. **跑全量门禁**（≈9 分钟，**必须** `--rerun-tasks`；在 Git Bash 里也只能这样写）：
   ```
   cmd //c ".\gradlew.bat :app:testDebugUnitTest :app:detekt :app:lintDebug :app:assembleDebug --console=plain --rerun-tasks" > .shots/gate-rNNN.log 2>&1
   ```
   期望 **1773 / 0 / 8** + detekt 0 + lint 0 Error / 225 warning。
4. **找设备**（设备默认是**小米 14**，不是 S10e）：
   ```
   adb start-server; adb mdns services          # 现取 ip:port，认 adb-e152f205-LjxeRr
   adb connect <ip:port>
   adb -s <ip:port> exec-out screencap -p > .shots/now.png   # 判态先看这张，别信旧 dump
   ```
   主力机**只做只读 / 安装**：别推测试图、别抢前台；前台是别的 App 时先停手问用户。
5. **再开工**：从 §2 队列取第一项；**动代码前先把方案做成"选择题"给用户**（做法 / 影响面 / 代价 / 风险 / 原因 + 标「（推荐）」，一轮 ≤4 问，答完才动手）。

**常用命令**（都在仓库根执行；工具都是入库的）：
- 出货：`python tools/lq_ship.py --name "两清-r<号>-<中文摘要>-<版本>.apk"`（硬校验文件名版本 + dex 红线）
- 装机：`python tools/lq_install.py --serial <ip:port>`（**装完回读版本**，这步不能省）
- 自检 / 面板：`python tools/lq_env.py`、`python tools/lq_probe.py`、`python tools/lq_dex_audit.py --min 150`
- 视觉字面量基线收紧（批次做完才跑）：`python tools/lq_visual_baseline.py --write`（**不许手改基线文件**）

### 2. 唯一未完成队列（与 `docs/TODO.md` 对齐；TODO 是记账处，这里是优先级）

1. 🔴 **r958 + r959 + r960 真机复验（约 10 分钟，先做这个）**：解锁后先按 `## r958` §五 三步走
   （清单页搜索行 / NAS 六字段含口令眼睛键 / 深浅两色各一遍），再按 `## r959` §五 验图集三处
   （切图集 / 图集卡「剩 N 组」 / 整理范围过滤），最后按 `## r960` §五 验媒体池四条
   （删除后列表不复现 / 还原补位 / 拍完照回前台自动刷 / 下拉刷新圈会收），结果补进三节 §五。
2. ✅ **图集域状态持有者 —— r959 已做**（`ui/state/AlbumSessionController`：会话态 5 个字段 + 清理信息刷新）。
   当时没设备，**只过了机器门禁**，所以复验清单留在 `## r959` §五。`albums` 刻意没搬（理由见该节 §三）。
3. ✅ **媒体池域状态持有者 —— r960 已做**（`ui/state/MediaPoolController`：三份列表 + 系统桶 + 三个标志位 + 75 行加载流程）。
   同样**只过了机器门禁**，复验清单在 `## r960` §五。触发键（权限 / resume / 代数通知）刻意留在 `MainActivity`。
4. 🟠 **下一块积木：牌堆会话域**（批次 / index / `lockedDirection` / 归类待提交 → `DeckSessionState`）。
   **高风险（手感）**：没真机滑过绝不放 master；**开工前先把方案做成选择题给用户**。
5. ✅ **P1-16 设置族已结项 —— r965**：31 处清零，基线 **284**（r961 清 8、r963 清 11、r965 清 31；r964 只换角色不改计数）。
   剩下的批次（别的域）在 `docs/TODO.md` P1-16；动新一批前仍要先把方案做成选择题给用户。
6. ⚪ **后续分域（风险递增，别提前动）**：媒体操作（删除，最高风险 —— 现在 `MediaPoolController` 只接管了**记账**，
   真正动文件的 `deleteImages` / `verifyDeletion` / `commitTrashDelete` 还在 `MainActivity`）。
7. ⚪ **仍未验的历史项（沿用，别当成已完成）**：隔离区「提交」永久删除（按约定不做）/ 大小不同页**有数据**的情况 /
   相似照片算法**准确率** / ColorOS·realme·一加 的胶囊（只验过三星）/ DRAW 下视频卡无中心播放按钮（既有设计差异）/
   r946 完成页三枚按钮（Robolectric 几何断言过，**没上真机**）。

### 3. 五条最容易踩的坑（细则在 `MEMORY-SUBSYSTEMS.md`）

1. **别碰已否决的方向**：Native/iOS 风格重构（r951）用户拍板「不好看，恢复之前」已 `git revert`（r952）；
   `DESIGN.md` 与 `ui/theme/NativeDesign.kt` 已删除，旧文档里那套设计**不存在，别照着改**；
   牌堆「下拖到底必须落在图集上才提交」也被否。
2. **手势 / 弹层**：「按一下就弹」必须**抬手后**入场（DOWN 那刻已定 hit path，中途挂进来的节点整段失效）；
   判断"死区"要**分区量**（r950 的 60dp 死区就是在标题行上滑量出 0 位移才找到的）。
3. **纯搬移的验收是逐像素零差异**：同状态截图 + `PIL ImageChops.difference(...).getbbox() == None`，不是"看着一样"。
   ⚠️ Roborazzi 节点截图在 Windows 有数像素采样抖动，**红线以 PIL 复核为准**；`captureRoboImage` 需 `-Proborazzi.test.record=true` 才落盘。
4. **改 UI 走 token**：`LqTheme.color / shape / type`；页面里新增 `Color(0x…)` 或 `RoundedCornerShape(数字.dp)` 会被
   `VisualLiteralBaselineTest` 立刻判红（只许降不许升，收紧走 `tools/lq_visual_baseline.py --write`，**不许手改基线**）。
5. **没实测不许写「已修复」**：只能写「改了什么 / 验到哪一步 / 哪步没验」。数字是快照，引用前重量。

### 4. 文档地图（按需读，别全读）

| 文档 | 什么时候读 |
|---|---|
| `docs/TODO.md` | 找活干 / 记缺陷。**唯一队列**；做完改 ✅ 并注明轮次，**不许删行** |
| `docs/ARCHITECTURE-BLOCKS.md` | 加功能 / 抽状态持有者 / 新增控件前看 **§6.5 台账** |
| `docs/ARCHITECTURE-UI.md` | 改界面 / 加新风格（写 `XxxDesign` → 加枚举 → `specFor` 接上，三步） |
| `docs/GLASS-EDGE-CHECKLIST.md` | 动液态玻璃（模糊/描边/lensing） |
| `.workbuddy/memory/MEMORY.md` + `MEMORY-SUBSYSTEMS.md` | 动页面几何 / 隔离区 / NAS / 索引 / 账本前的细则与已知坑 |
| `## r9xx` 各轮小节 | 复现某次修复的判据、实测数字、被推翻的旧结论 |

### 5. 最近几轮一句话（r947 起；实测数字都点进对应小节）

| 轮次 | 一句话 | 小节 |
|---|---|---|
| **r975** | P1-16 统计族 25→2（999dp / 3dp 保留）+ 玻璃族 19→0；新建 `LqTrendTone` / `LqIconTint.VideoBlue` / `LqSurfaceTone.SwitchTrackOff` / `LqGlassBackdrop` 5 个配方色，基线 125→83；门禁 1781 / 0 | `## r975` |
| **r973** | 四处内容层卡片的死分支 `isLiquidGlass -> GlassSurface` 并到实色纸面（零像素，代码路径证明），删三个零引用常量；门禁 1776 / 0 | `## r973` |
| r974 | P1-16 月份下钻 10→1（7dp 保留）+ 液态玻璃底 8→0；新建 `LqGlassBackdrop` + `LqSurfaceTone.rangeFill`，基线 142→125；玻璃开启 A/B 浅深两档零像素 | `## r974` |
| r973 | 内容层卡片的玻璃态死分支并到实色纸面，删三个 `GlassSurface*` 常量（零像素，代码路径证明） | `## r973` |
| r972 | P1-16 教程 / 引导族 30 处清零（5 文件），新增 `LqShapes.dialog` + `LqBrandTint`，基线 172→142；28 张 golden 零像素 | `## r972` |
| r971 | r970 复查：两个 NAS 屏的 `textColor` 三支 `when` 收成 `LqColor.primaryText(isDarkTheme)`；四个 `LqSurfaceTone` 角色结论不并，`thumbnail` 这档必要；门禁 1773 / 0 | `## r971` |
| r970 | P1-16 NAS 族 40 处全清（9 文件），新建 `LqSurfaceTone` + `LqShapes.thumbnail`，基线 211→172；21 张 golden 零像素 | `## r970` |
| r968 + r969 | P1-16 查看器族 23 处全清（新建 `LqViewerTone`），复查撤 `dot`、抽屉顶圆角统一 24dp；基线 234→211 | `## r968` |
| r967 | P1-16 图集族 50 处字面量全清（12 文件归零，新增 6 个同值令牌），基线 284→234；7 张新图集 golden 改前改后 PIL 零像素 | `## r967` |
| r966 | `LqShapes` 9 个零调用 `xxxShape()` 删除 + 注释校准，基线不变，零像素 | `## r966` |
| r965 | P1-16 设置族 31 处字面量清零（删死代码 + 4 个圆角档 + 7 个常量），基线 315→284；三张 golden 零像素，模拟器浅/暗 6 屏目视过 | `## r965` |
| r964 | 个性化页预览小卡暗色白底白字 → 底色按角色取 `cardElevated`；浅色零像素，暗色 golden + 模拟器确认 | `## r964` |
| r963 | 个性化页 11 处描边色换令牌：浅色 PIL 证零差异，暗色有意变暗，模拟器目视过 | `## r963` |
| r961 | P1-16 设置族 8 处字面量换同值令牌，PIL 证零像素差异；不欠复验 | `## r961` |
| r960 | 媒体池态抽成 `MediaPoolController`（`MainActivity` 2652→2584）；门禁绿，**没设备、未目视** | `## r960` |
| r959 | 图集会话态抽成 `AlbumSessionController`；门禁绿，**没设备、未目视** | `## r959` |
| r958 | 输入框收口（`LqSearchRow` / `LqFormField`）；零像素差异已证，**真机未目视** | `## r958` |
| r957 | 统一加载态三入口（`LqLoading` / `LqButtonLoading` / `LqLinearProgress`），真机验过 | `## r957` |
| r956 | 统一开关 `LqSwitch`，顺带修掉两处触摸区被压成 20/24dp 的**真缺陷** | `## r956` |
| r955 | 第一个状态持有者：索引域 → `ui/state/FeatureScanController.kt` | `## r955` |
| r954 | 玻璃收口「1 核心 + 4 包装」，删死链 −664 行，像素零差异 | `## r954` |
| r953 | UI 契约层 `LqDesignSpec` + 护栏 `VisualLiteralBaselineTest` | `## r953` |
| r951–r952 | Native/iOS 风格做了又回滚（用户「不好看」），**不要再提** | `## r952` |
| r947–r950 | 「点图误弹文字 / 第一次划不动」三连排查，真因是 **60dp 拖动死区** | `## r950` |

**不随轮次变的常备口径**：
- GATE 红绝不出货；**没实测不许写「已修复」**；旧 APK 不删（根目录 `*.apk` 是留档）。
- 测试期注意：截图别落 `/sdcard` 根目录；`screencap` 偶发卡旧帧（必要时 `adb reboot`）；回收站页截图恒白屏 ⇒ 用 `uiautomator dump` 取证。
- 已定案「拆不动」：`NasSyncViewModel` 1767 / `DeckScreen` 2466 / `MainActivity` **2584（r960 后，原 2705）**；牌堆那层不要无脑往下拆。

### 6. 历史接手清单（r943 时代 · 数字已过期 · 仅存档）

> 原来的 ①–⑦ 步骤（基线写 755 / 0.62.67、设备写 S10e、期望 1697 tests、"直接用 `.\gradlew.bat`"）
> **全部过期**，现行步骤见上面 §1。留这一行只为解释旧记录里的口径差异，**别照做**。

#### 历史：r765 交接清单（已销账，仅存档）

> **r776 的复测清单在 §0.46 末尾**（③④⑦ 三条必须在真机上验；本轮全部只过了机器门禁）。

**r767–r772 说明**：这六轮都是**零观感变化**（玻璃画刷收口 / Compose 性能项 / 警告清理 / 护栏），像素与 593 逐字一致。**r773 是真实行为修复**（还原/撤销后刷新不丢，见 §0.43），要真机验。

**r766（玻璃收边，需浅 + 深双主题）**：开液态玻璃，浅色看①首页右上角四个圆图标——亮边已由「黑 6%」改白（外层黑 8% hairline 仍在，图标不该「没框」）；②首页底 `ModeToggle`、任一浏览页底 `FilterDock`、牌堆标签 chip、归类 chip、图库顶栏——暗边宽度应一致（都 1.2dp，并排不再一重一轻）；③深色同样扫一遍这些位置。**机器门禁已绿但无设备连着，双主题观感待用户手动验**。

**r765 遗留 5 点（592 未确认装，594 一并覆盖）**：

| # | 让用户验什么 | 为什么（这轮改了什么） |
|---|---|---|
| 1 | NAS 独有 → 大图上滑隔离 → **点回执上的「撤销」**，看这张是否回到宫格、计数 +1 | ①这轮的核心：以前「撤销」点不动（查看器抢触摸）、清单也不重画 |
| 2 | 隔离区 → 大图**下滑还原**，看 NAS 独有是否多出这张、有没有「手机上也要恢复吗」 | ②还原结果以前会在桥接那一帧被取走空表 |
| 3 | 手机独有牌堆 → **下滑**，看能否弹出图集归类面板并归类成功 | ③这个壳一直写死关闭下滑归类 |
| 4 | 手机独有**宫格**的 HDR 方签（r764 遗留，真机没验过） | r764 只在模拟器 4 张样本上看过 |
| 5 | 顺手验 r763 四条遗留：远端查看器下滑手感、确认框按钮单行、NAS 牌堆横版比例、播放器「关闭」与页码条同排 | 见 §0.33 |

> 用户如果再报「隔离的照片在隔离区找不到」：**必须拿到**（a）隔离区页截图、（b）设置 → NAS 同步里的隔离区路径、（c）当时 `adb logcat -s LqQuarantine`。这轮已经加了日志，没有这三样还是只能猜。

### 7. 历史 · r765 那轮做完的（附验到哪一步）

三条用户报障（原文见 §0.35）：①撤销后清单不回来；②隔离区还原后 NAS 独有找不到 + 弹窗消失；③手机独有牌堆没对齐。

| 病根 | 改法 | 文件 | 验到哪一步 |
|---|---|---|---|
| `currentBacklog` 是**纯 getter**，页面读它不订阅任何状态；`proposed` 是普通 `var`，改了不通知 | 读口改 `derivedStateOf`，`proposed` 改 `mutableStateOf` | `NasSyncViewModel.kt` | 编译 + 6 条源码守卫 |
| 回执胶囊的「撤销」被查看器的点按关闭抢走触摸（点在撤销上 = 关掉大图） | 隔离成功**自动退回宫格**，胶囊成为唯一可点元素 | `CollectionPages.kt` | **模拟器实测**：大图自动退回、计数 30→29、回执带蓝色「撤销」（`.shots/r765_43*.png`） |
| 撤销能不能点只看 `pendingQuarantineKeys`，它可能被其它手势清空 ⇒ 有时回执干脆没有撤销 | 改看 `lastNasQuarantineMoves.isNotEmpty()`，`receiptKeys` 用回执 keys 兜底 | `CollectionPages.kt` | 同上 |
| 撤销路径无任何日志，只能瞎猜 | `LqQuarantine` 打 `undo buffer` / `undo restore` / `quarantine restore`（含 VM 身份哈希） | `NasSyncViewModel.kt` | logcat 已见到 `undo buffer keys=1 nas=1` |
| 隔离区还原的桥接 `LaunchedEffect` 只盯 `lastActionMessage`/`restoredCount`，`restoredForSync` 在 IO 之后才落下 | 把 `restoredForSync`（本身是 state）也当 key | `QuarantineScreen.kt` | 源码守卫，**未设备实测** |
| 隔离区还原靠「文件名@字节数」拼身份键，字节数拿不到就整条丢 | 按**原路径**留底 `removedByOriginPath`（上限 500），还原直接取回原清单项 | `NasSyncViewModel.kt` | 源码守卫，**未设备实测** |
| 「手机上也要恢复吗」只在 `phoneCopyCount>0` 才弹，字节数缺失被当成「手机没有」静默吞掉 | 有一条查不到字节数就照旧问 | `QuarantineViewModel.kt` | 源码守卫，**未设备实测** |
| 手机独有牌堆写死 `enableDownSwipeClassify=false` + `albums=emptyList()` | 按当前卡是否 `DeckItem.Local` 逐张开启，归类走 `albumArgs.onAlbumSelect`（与手机牌堆同链），图集同源并滤隐藏 | `NasDeckScreen.kt` / `DeckScreen.kt` | 编译 + 2 条源码守卫，**未设备实测** |

新增护栏：`app/src/test/.../app/NasUndoAndRestoreListTest.kt`（6 条）、`.../ui/PhoneOnlyDeckDownSwipeClassifyTest.kt`（2 条）。

### 8. 历史 · r765 明确没做完 / 没验（别当成已完成）

1. **r765 ①「点撤销 → 条目回到清单」没在设备上证明**：模拟器上 adb 合成点击总赶不上胶囊 3 秒自动消失（或落在宫格上又打开大图）。其余两步（自动退回宫格、回执带撤销）已拍到。
2. **r765 ②③完全没在设备上跑过**（只有编译 + 源码守卫）。隔离区下滑还原、手机独有牌堆下滑归类都要请用户验。
3. **r764 手机独有宫格 HDR** 仍只在模拟器 4 张样本上看过；没在真机、也没在「关掉 HDR 标注」的开关下确认。
4. **r763 四条遗留**：确认框按钮单行化只做了布局计算；NAS 牌堆横版比例只有纯函数护栏；播放器「关闭」与页码条同排只在截图上看过；「隔离的照片在隔离区找不到」在 mock 上复现不了（缺用户证据，见 §1 末）。
5. **570–585 那批真机也没验过**（用户后来直接装了 591）；现在装 592 就一并覆盖，回归点见 §1。
6. **「隔离区还原只并回 NAS 独有，不并回『大小不同』」**：`restoringQuarantinedNas` 只有 NAS 侧身份，构造不出 `SizeMismatchItem`。撤销路径（`restoringQuarantined`）两清单都回；**只有隔离区还原这条路缺**。这是用户这轮点名要排查的「大小不同等同框架」，**已知未改**，要做需先想清楚用哪一侧的字节数当身份。

### 9. 判定不做（结论仍有效，别当待办动手）

- **两个牌堆外壳合并**（`DeckScreen` 2432 行 vs `NasDeckScreen` 866 行）：手势引擎与卡片壳早就合并（`SwipeableCardStack` + `DeckItem.Local/Nas`），没合的是两套不同状态机（本机批次/图集清理/NAS 清理/分批队列/断点恢复）。合并属重构高风险区。
- **查看器渲染器本体合并**（`SwipeableImagePage` vs `RemoteViewerPage`）：接口层（r745）与缩放策略（r752）已合，剩下约 1000 行差异是本质差异（本地 Coil/HDR/实况 vs 远端 WebDAV 拉图鉴权），继续合收益≈0、风险是手势/缩放回归（r735/r736 炸过两次）。
- **内容型顶栏 2 处**（`AlbumViewScreen` / `PhotoSearchScreen`）：不是重复实现，是功能结构不同（emoji+双行统计、返回键与搜索框同行）。要统一得先设计新组件。
- 详见 `docs/SHARED-COMPONENTS-AUDIT.md` §二 / §五。

### 10. 红线（仍有效）· 历史每轮流程（命令以 §1 为准）

**红线（都踩过）**
1. NAS 凭据不入仓库 / 日志 / 截图；`lqtest:lqtest` 只用于本机 mock。
2. **真机照片不碰**（不删、不改、不批量上滑）；只有模拟器可以随便造。产品语义里「用户自己上滑 + 确认」的隔离/彻底删除不算破例，但自动流程与测试不得代用户删。
3. 模拟器**绝不** `-wipe-data`。
4. **旧 APK 不删**（根目录 `*.apk` 是出货留档，走 `.gitignore`）。
5. **没实测不许写「已修复」**：只能写「改了什么 / 验到哪一步 / 哪步没验」。

**每轮固化流程**
1. `cmd //c ".\gradlew.bat --stop"` → GATE：`cmd //c ".\gradlew.bat :app:testDebugUnitTest :app:detekt :app:lintDebug --console=plain" > .shots/gate<r>.log 2>&1`（全量约 2–7 分钟，**必须 BACKGROUND + 日志**，SYNC 会超时）。
2. 抬版本：`app/build.gradle.kts` 的 `versionCode` / `versionName`。
3. `:app:assembleDebug` → `python tools/lq_ship.py --name 两清-r<号>-<中文摘要>-<版本>.apk`（脚本会硬校验文件名里的版本，并做全量 dexdump，当前 19 个 dex；`PASS (<255)` 是硬红线）。
4. 模拟器实测 → 更新本文档文首快照 + 追加 `### 0.xx r<号>` 段 → commit（**不 push**）。

**环境与命令（本机实测有效）**
- Gradle 只能用 `cmd //c ".\gradlew.bat ..."`（`cmd /c` 后台会变交互 shell 卡死；`gradlew.bat` 不带 `.\` 报错）。
- adb 传路径必须 `MSYS_NO_PATHCONV=1 adb shell ...`，否则 `/sdcard` 被转换成 `C:\`。
- 起模拟器：`"$LOCALAPPDATA/Android/Sdk/emulator/emulator.exe" -avd tdashcam_phone -no-window -no-audio -no-snapshot-load -no-boot-anim -gpu host`（BACKGROUND）；冷启动后**等 ≥15s** 再发输入，否则被判 ANR。
- 装包：`adb install -r app/build/outputs/apk/debug/app-debug.apk`；起 App 用 `adb shell monkey -p com.liangqing.photos -c android.intent.category.LAUNCHER 1`（`am start` 无效，真 Activity 是 `com.tabula.v3.MainActivity`）。
- mock NAS：`node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`（BACKGROUND，探活 401 即正常）；用完 `process_stop`。
- **截图读法**：截图是 1080×2400，缩到 1/3 看；坐标要 ×3 再 `input tap`。
- **r937 起真机可用**：S10e 走无线 adb，序列号整串是 `adb-R58M21V1JTB-Zzsjom._adb-tls-connect._tcp`（1080×2280 / density 540 = 320dp）。
  无线下每条命令有 100–300ms 延迟，`input swipe` 后至少等 1.5s 再截图。
  ⚠️ **`adb exec-out screencap -p > x.png` 在 PowerShell 5 下会把 PNG 写坏**（读图报 unsupported image format），
  改用 `adb shell screencap -p /sdcard/s.png` + `adb pull /sdcard/s.png`。
- **真机红线**：不删 / 不改 / 不归类用户照片。要验「拖过阈值」又不落地，用**单次连续触点**
  `motionevent DOWN → MOVE… → UP@起点`（两次 `input swipe` 会在越阈值点松手）。
- ⚠️ **截图不要落在设备 `/sdcard` 根目录**：App 会把根目录 PNG 当照片索引进牌堆（r938 真机踩到，出现幽灵卡）。
  统一用 `/sdcard/s.png` 中转、`adb pull` 后 `rm`。
- ⚠️ **默认 `screencap` 可能返陈旧帧**（r939 模拟器踩到：拿到几分钟前的画面）；要实时帧用
  `screencap -p --hint-for-seamless`（**仅 API 33+**；S10e 是 Android 12，会报 invalid option，用普通 `-p` 即可）。
  回收站页截图恒白屏 ⇒ 只能靠 `uiautomator dump` 取证。
- **大字号复现**：`adb shell settings put system font_scale 1.5`（改回 1.0 / 或还原机器原值；S10e 原值是 **0.8**）。

**这一轮踩到的新坑（重要）**
- `adb shell uiautomator dump` **偶发失败时会留下上一份 `/sdcard/ui.xml`**，读到的坐标是别的页面的 ⇒ **必须先 `screencap` 判态，再决定信不信 dump**。这轮因此空转了好几轮。
- 回执胶囊只显示 **3 秒**：要测「点撤销」，swipe 与 tap 必须写在**同一条命令**里、间隔 ≤1.5s。
- 模拟器 mock 积压一旦「匹配率过低」触发 block，`BacklogReport.phoneOnly` 直接为**空**（不是 UI 藏起来）——NAS 同步页会写「手机 52 / NAS 60 / 对齐 23 / 手机多 0」。造「手机独有」页面要把探针也放进 mock NAS 的 `Backup/Albums/Camera`（44%→90%），验完删净。
- 进图库偶发弹「删除原位置的照片」（归档提醒），点「稍后处理」即可，**不是 bug**。

### 11. 架构主线（r718–r765，历史背景）

**① 查看器统一（组件层）**
- `ViewerOverlay.kt`（884 行旧组件）已删除（r741）；`ViewerState`/`SourceRect` 抽到 `components/SourceRect.kt`。
- `SwipeableViewerOverlay` 三参：`onPageChange`、`onKeepImage`（下滑保留，**优先于归类**）、`onDeleteImage`（本机页上滑删除）。
- **两套手势管线**：`ViewerSwipePolicy.canDelete(isRemotePage, hasLocalDelete, hasRemoteDelete)` —— 本机页看 `onDeleteImage/onKeepImage`，远端页看 `onDeleteEntry/onClassifyEntry`。⚠️ **换数据源（Nas→Local）两条都要接**（r735 只接渲染路径 ⇒ r736 手势全失效）。

**② NAS 牌堆与四清单对齐（卡片层）**：显示设置三参透传（r718）；`NasDeckCard` 图加载后 `onAspectRatio`（r719，remember key 补 `p.cardAspectRatio` 修「比例滞后一张」r720）；比例分档（r723）；删掉多余的 20dp 内边距（r722）；NAS 缩略图 EXIF 校正（r729）；完成页口径「保留 + 删除 = 组总数」（r721）。

**③ 图库四清单浏览器**：回执全部换 `UndoSnackbar`（纯回执模式 `undoText=""`，`heightIn(min=48dp)`）；`CollectionScreen` 有 `bottomOverlay` 槽；乐观摘除 + 失败回滚（r738/r741）；删除动画去掉 82% 缩小（r732）；查看器 `baseAlpha` 恒 0.95（r730）。

**④ 手机牌堆**：查看器换共用组件（r733）；删除即退出查看器（r734）；页码条随入场进度淡入淡出（r728）；专清第一批按推荐模式分派（r711）。

**⑤ 整理范围页**：时间年月日联动（r708）；年份只出有照片的（r709）、默认不展开（r710）；NAS 与图集/时间**替代式互斥**（r707/r709）；所有整理入口开始前先退 NAS 模式（r703/r712）。

**⑥ 其它**：批次组 `ceil(张数/每组张数)`（r703）；设置三项持久化补链（r706）；关于页精简 + 两端对齐（r713–r716）。

**三条工程铁律**
1. 往多函数文件里插入代码前，先 `grep` 全文件确认锚点唯一（曾两次插进错误函数，编译错误行号会指向错误函数）。
2. 改共享构件前先 `grep app/src/test` 里同族守卫字符串（多份测试钉过源码）。
3. **GATE 红时绝不出货**。

### 12. 文档地图（r765 版，已被 §4 取代）

- **本文档**：文首 = 当前状态；`## r939` … `## r889` 是按轮次明细（r939 是最近一轮）；再往下（`## 🗂 历史与明细` 之后）是更早的 r8xx / r7xx / r5xx / §1.xx 历史，**只当历史读**。
- `docs/archive/COMPOSE-PERF-AUDIT-2026-11-24.md`（r770 新加，已归档）：Compose 性能静态审计。结论：热路径已健康；
  头号可落地项「大清单元素类缺 `@Immutable`」**r771 就已全量落地**（`NasOnlyItem` / `PhoneOnlyItem` /
  `SizeMismatchItem` 三个类都带注解，护栏 `ModelImmutabilityTest` 钉死）。**别再当待办重做一遍**（r939 有 agent 白跑一轮）。
- `docs/SHARED-COMPONENTS-AUDIT.md`：共享组件收口台账（已完成 / 判定不做及理由）。
- `docs/GLASS-EDGE-CHECKLIST.md`（r765 新加）：**液态玻璃「收边」清单** —— 8 个真玻璃调用点的亮边/暗边/描边/圆角/阴影现状表、手写兜底的第二套边、9 条缺口编号 G-01…G-09、待拍板三项、分批建议。**只盘点不改代码**；要动玻璃收边先读它，再动 §5 列的 7 份护栏。
- §0.0「接手须知」：红线与环境的**详版**（版本号那几行已过时，看本文首）。
- 工具：`tools/lq_ship.py`（出货 + dex 校验）、`tools/lq_emu.py`（起模拟器）、`tools/mock-nas/disk_server.mjs`（WebDAV mock）、`tools/lq_mock_align.py`（把模拟器照片按同名同字节灌进 mock）。

> **阅读顺序**：`🚨 换手第一屏`（当前状态 + 未完成队列 + 接手路线）→ `## r943` → `## r942` → `## r941` → 更早的历史账。
> 更早的逐轮明细在文末 `## 🗂 历史与明细` 之后，引用照旧可 `grep`。

## r977（2026-12-13）—— P1-16 文档/屏幕/月份/MainActivity 37→0（基线 43→6；出货 786）

### 一、用户拍板的四条怎么落地

| 拍板 | 落地 |
|---|---|
| **全清 39 处** | 四组一起清；两个新档 + 两处拍板保留的字面量，实际清零 37 处，基线到 **6** |
| **3dp 并新档，18dp 与 11dp 保留** | `LqShapes.microTag = 3dp` + `LqRadius.MicroTag`（`PhotoGridItem` 角标 + `MediaBrowser` 方签两个消费者）；About 18dp、搜索框 11dp 留字面量并写注释 |
| **只收 Tutorial 紫一档** | `#AF52DE` → `LqIconTint.PurpleAlt`（同步 `byHex`）；`#787880@0.3` 留现场 |
| **Onboarding 圆点借 fieldBorder** | `Color(0xFFD1D1D6)` → `LqColor.fieldBorder(dark = false)`，注释写明与 r972 判断相反的原因是用户本轮拍板 |

### 二、改了哪 37 处

| 文件 | 前 → 后 | 明细 |
|---|---|---|
| `AboutScreen.kt` | 8 → 1 | 20dp ×4 → `Group`；`#1C1C1E` ×2 → `LqColor.card(true)`；`#F2F2F7@0.98` → `background(false).copy(alpha = 0.98f)`；18dp 保留 |
| `SupportScreen.kt` | 6 → 0 | 20dp ×4 → `Group`；8dp ×2 → `Inset` |
| `DisclaimerScreen.kt` | 1 → 0 | 8dp → `Inset` |
| `RecycleBinScreen.kt` | 4 → 0 | 16dp → `Card`；8dp → `Inset`；20dp ×2 → `Group`（含 `lqGlassChip`） |
| `PhotoGridItem.kt` | 3 → 0 | 4dp → `Thumbnail`；3dp → `MicroTag`；`#2C2C2E` → `cardElevated(true)` |
| `PhotoSearchScreen.kt` | 3 → 1 | 8dp → `Inset`；4dp → `Thumbnail`；11dp 保留 |
| `TopLargeFilesScreen.kt` | 2 → 0 | 8dp ×2 → `Inset` |
| `TutorialScreen.kt` | 2 → 1 | `#AF52DE` → `PurpleAlt`；`#787880` 保留 |
| `OnboardingScreen.kt` | 1 → 0 | `#D1D1D6` → `fieldBorder(false)` |
| `MonthTimelineRail.kt` | 6 → 0 | 8dp → `Inset`；2dp → `Bar`；14dp → `InnerBox`；`#1C1C1E` ×2 → `card(true)`；`0xFFFFFFFF` → `Color.White` |
| `MainActivity.kt` | 3 → 0 | `#FF9F0A` → `LqIconTint.Orange`；8dp → `Inset`；16dp → `Card` |
| `MediaBrowser.kt` | 1 → 0 | 3dp → `LqRadius.MicroTag` |

删掉 3 个文件的 `RoundedCornerShape` import（`PhotoGridItem` / `MainActivity` 已零使用，`MonthTimelineRail` 整文件改用 `LqRadius.shape`）。

### 三、验证

- **基线**：`python tools/lq_visual_baseline.py --write` → **6 处 / 5 文件**（43 − 37）。
- **门禁**：1790 / 0 失败 / 8 skipped（+2 条 `LqSurfaceToneTest`：3dp 方签、`PurpleAlt`）+ detekt 0 + lint 0 Error / 225 warning（2m12s）；dex 20 个、最高 207。
- **出货**：`两清-r977-文档屏幕月份与MainActivity字面量收口-0.62.98.apk`（786 / 0.62.98，134,752,231 B，md5 `2d2782b2bd2b8000beb8d80f01cee595`，红线 PASS）；**未装设备**。
- **像素证据的边界**：37 处全部逐位同值，没有一处改了取值；但**没有做过任何 A/B 截图**：
  这 12 个文件里只有少量 golden（图库 / 搜索 / 回收站），而改动集中在圆角与固定面，机上差异要真机才看得出。
- **收尾（复查后）**：`LqIconTint.LiveYellow` 挪进 `LqViewerTone.LiveYellow`（零像素）。
  理由：它唯一的落点是查看器「⊙ LIVE」胶囊，而胶囊底 `Sheet` / `Pill` 都在 `LqViewerTone`；
  `LqIconTint` 因此保持「分类图标色」的单一定位，  `byHex` 同步删掉那一项。`LqSurfaceToneTest` 多 1 条断言。
- **收尾（再复查）**：`LqSurfaceTone` 按四组重排并重写过期的头注释（照片面 / 控制件 / 调色板旁支 / 单页专用），
  `Stroke` 从照片面移到控制件组；`badgeBackdrop` 的浅色档改取 `ClassicDesign.Light.palette.surface`
  （与 `hairlineStrong` 同一写法，值不变）。**没有删除或合并任何成员** —— 逐项查过，合并要么改像素、要么跨明暗角色。
- **真机复验（2026-12-13 晚，小米 14 / 23127PN0CC）**：786 就地覆盖旧包 769 成功；
  逐页目视过 **深 / 浅两色**：牌堆首页、图库宫格（含滚到底）、设置（含玻璃开 / 关两态）、综合统计（趋势用红绿 + 7 天日柱 + 相册占比条）、
  重复清单（暖灰信息条）、回收站空态、搜索（列表 / 结果 / 过滤玻璃弹层）、关于、支持（含二维码 8dp）、教程 4 页中的 3 页（含紫块）、
  全屏引导页 2 页（含圆点）、查看器 LIVE 胶囊（待机白 / 播放黄）、最大 20 张照片页、NAS 独有清单（含顶栏搜索行展开）。
  **没有发现视觉回归**。测完已恢复：主题「跟随系统」、液态玻璃开、强度 100。
- **未复验（下一轮接着做）**：`OnboardingDialog`（弹窗版，只在首次启动出现，清数据才能看到）、完成页（要滑完 15 张）、
  撤销条（要真删一张）、清单详情六字段、r959 图集三处、r960 媒体池四条。
  月份下钻不是坏了：牌堆顶栏的日期是一块纯文字（`TopBar` 根本没有日期点击回调），
  真正的入口是 **整理范围 → 时间**（`AlbumCleanupScopePage`）—— 已在那里点开年份行、
  展开 12 个月卡、再收起，交互正常。

## r976（2026-12-13）—— P1-16 小构件 26→0 + 重复清单 14→0（基线 83→43；出货 785）

### 一、用户拍板的四条怎么落地

| 拍板 | 落地 |
|---|---|
| **本批 = 小构件 26 + 重复清单 14（共 40）** | 两族都是同值替换为主，一批做完；基线 83 → 43 |
| **7 处单消费者色新开 6 个定义收干净** | `LqSurfaceTone.PlaceholderLight`(#E8E8E8)、`OnBrightFill`(#111111)、`MutedLabel`(#6C6C70)、`badgeBackdrop(dark)`(#3A3C42/白)、`indicatorDotInactive(dark)`(#666666/#BDBDBD) + `LqIconTint.LiveYellow`(#FFD60A) |
| **重复清单全清 14** | 形状 9 处走现成档；`#D1D1D6` 借 `LqColor.fieldBorder(false)`；暖灰 4 值进 `warmInk` / `warmInkSecondary` 两个函数 |
| **占位底与手势页渐变一起收** | `LqSurfaceTone.placeholderGradient(dark)` 收 4 个渐变值，兑现 r972 注释里留的约定；`ImageCard` 浅色占位块进 `PlaceholderLight` |

### 二、改了哪 40 处

| 文件 | 前 → 后 | 明细 |
|---|---|---|
| `OnboardingDialog.kt` | 4 → 0 | 假照片渐变 4 色 → `LqSurfaceTone.placeholderGradient(isDarkTheme)` |
| `UndoSnackbar.kt` | 4 → 0 | 16dp ×2 → `Card`；8dp → `Inset`；`#64D2FF` → `LqIconTint.Sky` |
| `TopBar.kt` | 3 → 0 | `#3A3C42`/白 → `badgeBackdrop(isDark)`；`#666666`/`#BDBDBD` → `indicatorDotInactive(isDarkTheme)` |
| `LqButton.kt` | 3 → 0 | 14dp → `InnerBox`；`#111111` → `OnBrightFill`；`#7C8698` → `Stroke` |
| `ImageCard.kt` | 2 → 0 | `#1A1A1A` → `PhotoBackdrop`；`#E8E8E8` → `PlaceholderLight` |
| `LivePhotoBadge.kt` | 2 → 0 | `#FFD60A` → `LqIconTint.LiveYellow`（r977 后改为 `LqViewerTone.LiveYellow`）；`#1C1C1E@62%` → `LqViewerTone.Sheet.copy(alpha = 0.62f)` |
| `LqConfirmDialog.kt` | 2 → 0 | 28dp ×2 → `Dialog` |
| `ModeToggle.kt` | 2 → 0 | `0xFFFFFFFF` → `Color.White`；`#6C6C70` → `MutedLabel` |
| `quickaction/QuickActionButton.kt` | 2 → 0 | 20dp ×2 → `Group` |
| `MediaBadges.kt` / `BatchCompletionScreen.kt` | 1 + 1 → 0 | 6dp → `Badge`；20dp → `Group` |
| `DuplicateListScreen.kt` | 14 → 0 | 16dp → `Card`；6dp ×5 → `Badge`；14dp → `InnerBox`；2dp ×2 → `Bar`；`#D1D1D6` → `fieldBorder(false)`；暖灰 4 值 → `warmInk` / `warmInkSecondary` |

删掉 5 个文件的 `RoundedCornerShape` import（改用 `LqRadius.shape(...)` 后整文件不用了）。
两条源码钉子改守令牌写法：`GlassContrastGuardrailTest` 的 ModeToggle 灰与 LqButton 描边；值本身移进 `LqSurfaceToneTest`（+7 条）。

### 三、验证

- **基线**：`python tools/lq_visual_baseline.py --write` → **43 处 / 14 文件**（83 − 40）。
- **门禁**：1788 / 0 失败 / 8 skipped（+7 条 `LqSurfaceToneTest`）+ detekt 0 + lint 0 Error / 225 warning（2m41s）；dex 20 个、最高 207。
- **出货**：`两清-r976-小构件与重复清单字面量收口-0.62.97.apk`（785 / 0.62.97，134,752,231 B，md5 `4e2e52ab32e2c3e32ed1a00749253051`，红线 PASS）；**未装设备**。
- **像素证据的边界**：40 处全部逐位同值，没有一处改了取值；但**没有一个页面做过 A/B 截图**：
  TopBar 徽标、ModeToggle 分段器、ImageCard 占位块、重复清单信息条都没有单独预览，
  且 `OnboardingDialog` 走 `Dialog` 双根，`captureRoboImage` 报「Expected exactly '1' node but found '2'」。
- **没做**：真机目视（`adb devices` 空）；r958–r975 的真机复验仍欠。

## r975（2026-12-13）—— P1-16 统计族 25→2 + 玻璃族 19→0（基线 125→83；出货 784）

### 一、用户拍板的四条怎么落地

| 拍板 | 落地 |
|---|---|
| **统计族全清 23 处，留 999dp 与 3dp** | 两个无档圆角保留字面量并写现场注释：`999dp` 胶囊半径会被钳到半高，为 1 个消费者新开「胶囊档」不划算；`3dp` 日柱不能并 `LqRadius.Bar`(2dp)——柱高 4~36dp，并档会改圆角像素 |
| **新建 `LqTrendTone` + `LqIconTint.VideoBlue`** | `LqTrendTone.Up`(#FF6B6B) / `.Down`(#51CF66) 收统计页反复出现 12 处的涨跌对；`VideoBlue`(#32ADE6) 进图标色板并同步 `byHex`。涨色与 `LqViewerTone.Danger` 同值但**不合并**，理由写进 KDoc |
| **物理玻璃 5 色并入 `LqGlassBackdrop`** | `TintNeutral`(#F0F0F2) / `Separator`(#4D3C3C43) / `HighlightBlue`(#A9DBFF) / `HighlightCyan`(#7FE3FF) / `HighlightPink`(#FF9BD1)——与 r974 的 7 色同属「一整块玻璃的绘制配方」 |
| **玻璃族全清，开关灰轨进 `LqSurfaceTone`** | `SwitchTrackOff`(#E9E9EB) 明暗同值，分离非玻璃分支与玻璃浅色分支两处；`100dp` 默认圆角改 `CircleShape`（绝对半径本来就被钳到短边半高，逐像素相同） |

### 二、改了哪 44 处

| 文件 | 前 → 后 | 明细 |
|---|---|---|
| `StatisticsScreen.kt` | 25 → 2 | `#2C2C2E`/`#E5E5EA` 两对 → `LqColor.fillStrong`；红绿 12 处 → `LqTrendTone`；`#32ADE6` → `LqIconTint.VideoBlue`；`#34C759` → `GreenAlt`；圆角 8/6/4/2×2 → `Inset`/`Badge`/`Thumbnail`/`Bar` |
| `GlassBottomSheet.kt` | 6 → 0 | `#1C1C1E`/`#F2F2F7` → `LqColor.card(true)` / `background(false)`；`#2C2C2E` → `cardElevated(true)`；2dp → `Bar`；16dp → `Card` |
| `PhysicalLiquidGlass.kt` | 5 → 0 | 5 个配方色 → `LqGlassBackdrop` |
| `GlassControls.kt` | 3 → 0 | `#E9E9EB` ×2 → `SwitchTrackOff`；`#7C8698` → `LqSurfaceTone.Stroke` |
| `GlassIntensityMapping.kt` / `Glassmorphism.kt` / `BackdropGlassSurface.kt` / `FilterDockSheet.kt` / `FixedTagBar.kt` | 1 处各 → 0 | `#1C1C1E` → `card(true)`；16dp → `Card`；100dp → `CircleShape`；`0xFFFFFFFF` → `Color.White`；14dp → `InnerBox` |

顺带更新两条源码钉子（与 r970 同款做法）：`GlassContrastGuardrailTest` 的 `GlassControls` 两枚改守令牌写法，
`GlassShapeTokenTest` 的牌堆 chip 改守 `LqRadius.InnerBox`；14dp 的值改由 `LqSurfaceToneTest` 钉住。

### 三、验证

- **基线**：`python tools/lq_visual_baseline.py --write` → **83 处 / 26 文件**（125 − 42；两个「保留」的阶段账也计入）。
- **门禁**：1781 / 0 失败 / 8 skipped（新增 5 条：`LqTrendToneTest` 3 + `LqSurfaceToneTest` 2）+ detekt 0 + lint 0 Error / 225 warning（2m08s）；dex 20 个、最高 207。
- **出货**：`两清-r975-统计与玻璃族字面量收口-0.62.96.apk`（784 / 0.62.96，134,752,231 B，md5 `74da5d115dff00942287987152d75b1d`，红线 PASS）；**未装设备**。
- **像素证据的边界（要看清楚）**：本轮 44 处**取值逐位未变**，唯一的语义改动是 `BackdropGlassSurface` 的默认圆角 `100dp → CircleShape`，
  而 8 个调用点**全部显式传了 `shape`**（`GlassShape.Pill` ×4、`RectangleShape` ×2、`IconButton`、`RoundedCornerShape(cornerRadius)`），
  所以那个默认值在任何页面上都不上像素。**统计页与玻璃弹层都没有预览/golden**，因此这一轮**没有 A/B 截图**，不声称「已肉眼验证」。
- **没做**：真机目视（`adb devices` 空）；r958–r974 的真机复验仍欠。

## r974（2026-12-13）—— P1-16 月份下钻 9 处 + 液态玻璃底 8 处清零（基线 142→125；出货 783）

### 一、用户拍板的四条怎么落地

| 拍板 | 落地 |
|---|---|
| **7dp 保留字面量** | `MonthDrilldownPicker.kt` 日期气泡不动，现场注释写明「并 `LqRadius.Badge`(6dp) 就会改像素」，基线里留这 1 处 |
| **`rangeFill` 新增一对明暗值** | `LqSurfaceTone.rangeFill(dark)`：深 `#123A5E` / 浅 `#E6F1FB`，逐位搬移。为什么不并 `LqPalette.selectionVeil`（那档是半透明强调色，这档必须不透明、压过有照片的格子）写进 KDoc |
| **玻璃 7 色新建独立对象** | 新建 `ui/theme/LqGlassBackdrop.kt`：深 3 段（`#0A0D14`/`#121828`/`#191C2E`）+ 浅 3 段（`#FFFFFF`/`#E9ECF1`/`#DDE1E8`）+ 右下暗部 `Shade`（`#C4C8D0`），`stops(dark)` 返回整组；`sheetSurfaceColor` 的 `#1C1C1E@0.90` 改用 `LqColor.card(true)` |
| **像素证据用开着玻璃开关的 A/B** | 临时用例 `GlassPickerAbCaptureTest`：`liquidGlassBackdrop` 整屏底 + 下钻展开到日层，浅/深各一张，改前/改后 PIL 比对 |

### 二、改了哪 18 处

| 文件 | 前 → 后 | 明细 |
|---|---|---|
| `MonthDrilldownPicker.kt` | 10 → 1 | `rangeFill` 2 色 → 令牌；`14dp` → `LqRadius.InnerBox`；`9dp` ×3 → `MicroChip`；`6dp` ×3 → `Badge`；`7dp` 保留 |
| `LiquidGlass.kt` | 8 → 0 | 渐层 6 色 + 暗部 1 色 → `LqGlassBackdrop`；`#1C1C1E@0.90` → `LqColor.card(true)` |

顺带把 `LqShapes.innerBox` / `microChip` 的 KDoc 补上月份下钻这两个新消费者。

### 三、验证

- **像素**：临时用例跑两遍（`git stash push -- app/src/main/java` 录改前）。浅 1233×2673 / 深 1233×2673，
  两档 `ImageChops.difference(...).getbbox() == None`。画面里确实出现 `#E6F1FB`(230,241,251) 与 `#123A5E`(18,58,94)
  —— 即 `rangeFill` 真的画在格子上，不是「页面上没有这一块所以零差异」。用例与比对脚本跑完已删。
- **基线**：`python tools/lq_visual_baseline.py --write` → **125 处 / 34 文件**（142 − 17）。
- **门禁**：1776 / 0 失败 / 8 skipped + detekt 0 + lint 0 Error / 225 warning（7m17s）；dex 20 个、最高 207。
- **出货**：`两清-r974-月份下钻与玻璃底字面量收口-0.62.95.apk`（783 / 0.62.95，134,735,847 B，md5 `cac4f2f88e2dd73e86a3483d0027f77b`，红线 PASS）；**未装设备**。
- **没做**：真机目视（`adb devices` 空）；r958–r973 的真机复验仍欠。

## r973（2026-12-12）—— 内容层卡片的玻璃态死分支并到实色纸面（零像素；出货 782）

### 一、量出来的事实（和预想的不一样）

`TabulaColors.LiquidGlass.GlassSurface = Color(0x30FFFFFF)`（白 18.8%）。用临时预览在同一条
`liquidGlassBackdrop` 上并排量「玻璃卡 vs 实色卡」：

| 档 | GlassSurface 卡 | 实色卡 `LqColor.card` | 玻璃底 | 差 |
|---|---|---|---|---|
| 浅色 | rgb(252,252,253) | (255,255,255) | (243,245,246) | 3/255 |
| 深色 | rgb(72,74,82) | (28,28,30) | (33,38,51) | 44/255（比底亮一档） |

**但这两个数在 App 里根本不会出现**：四处 `isLiquidGlass -> GlassSurface` 都传给了两类消费方，
它们在玻璃态都不看这个颜色 ——

- `SettingsGroup` 玻璃态换 `GlassGroupCard`（r446/r447 的「内容层近实色」：浅白 0.92、深 #1C1C1E）；
- `CustomBottomSheet` → `GlassBottomSheet` 玻璃态用透明外层 + 内层 `#1C1C1E`/`#F2F2F7` × `glassBackgroundAlpha`。

所以玻璃态观感差 **= 0**，那个分支是**死值**；r495「内容层卡片也用实色纸面」是在 `GlassGroupCard` 里实现的。

### 二、改了什么（用户拍板：并到实色纸面 / 四处一起 / 删常量 / 代码路径证明）

| 文件 | 改为 |
|---|---|
| `NasSyncScreen.kt`、`NasHistoryScreen.kt`、`TutorialScreen.kt` | `val cardColor = lqCardColor(isDarkTheme)`（= `LqColor.card`） |
| `SettingsScreen.kt` | `val cardColor = LqTheme.color.surface`（保留 r961 的 spec 取值路径，同值） |
| `Theme.kt` | 删 `GlassSurface` / `GlassSurfaceLight` / `GlassSurfaceDark`（改完零引用） |

### 三、验证

- **零像素靠代码路径**：两个消费方在玻璃态都不读传入色（上面两条），非玻璃态四条分支本来就都是同一个
  `surface` 值；所以四处改动不可能改变任何像素。本轮**没重跑 golden**，也没上真机。
- **门禁**：1776 / 0 失败 / 8 skipped + detekt 0 + lint 0 Error / 225 warning（9m41s，含一次首轮的
  `lqCardColor` 漏 import 编译失败，补 import 后重跑全绿）。

## r972（2026-12-12）—— P1-16 教程 / 引导族 30 处字面量清零（基线 172→142；出货 781）

### 一、先量的帐（172 处的族分布）

按基线同一套正则重扫，**172 处 / 36 文件**，九族聚拢（带同值令牌的约 111 处、没有的 61 处）：

| 族 | 文件（处） | 合计 | 有同值令牌 | 无令牌 |
|---|---|---|---|---|
| 教程 / 引导 | `TutorialScreen` 23、`OnboardingDialog` 5、`OnboardingScreen` 4、`WidgetGuideBottomSheet` 3 | 35 | ~28 | ~7 |
| 玻璃 | `LiquidGlass` 8、`GlassBottomSheet` 6、`PhysicalLiquidGlass` 5、`GlassControls` 3、`ModeToggle` 2、`BackdropGlassSurface` 1、`Glassmorphism` 1、`GlassIntensityMapping` 1 | 27 | ~6 | ~21 |
| 统计 | `StatisticsScreen` | 25 | ~11 | ~14 |
| 小构件 | `UndoSnackbar` 4、`TopBar` 3、`LqButton` 3、`LivePhotoBadge` 2、`ImageCard` 2、`QuickActionButton` 2、`LqConfirmDialog` 2、`MediaBadges` 1、`FixedTagBar` 1、`FilterDockSheet` 1、`BatchCompletionScreen` 1 | 22 | ~15 | ~7 |
| 文档 | `AboutScreen` 8、`SupportScreen` 8、`DisclaimerScreen` 1 | 17 | ~13 | ~4 |
| 月份 | `MonthDrilldownPicker` 10、`MonthTimelineRail` 6 | 16 | ~13 | ~3 |
| 重复清单 | `DuplicateListScreen` | 14 | ~11 | ~3 |
| 其他屏幕 | `RecycleBinScreen` 4、`PhotoSearchScreen` 3、`PhotoGridItem` 3、`TopLargeFilesScreen` 2、`MediaBrowser` 1 | 13 | ~11 | ~2 |
| 入口 | `MainActivity` | 3 | 3 | 0 |

### 二、用户拍板的四件事

1. 先清 **教程 / 引导族**（35 处）；
2. 没有同值令牌的：**只加结构档**，不自造色板；
3. 品牌色（微信绿 / 支付宝蓝）：**新建 `LqBrandTint`**；
4. 像素证据：**改前 A/B 构件预览 + PIL**。

### 三、改了什么（5 个文件、35 处 → 5 处保留）

| 文件 | 改前 | 改后 | 换成 |
|---|---|---|---|
| `TutorialScreen.kt` | 23 | 2 | 面 / 字三分支 `when` → `LqColor.background` / `card` / `primaryText`、`#D0D0D0` → `LiquidGlass.TextSecondaryDark`、`#FF3B30`×3 → `RedAlt`、`#34C759`×5 → `GreenAlt`、`#FF9F0A`×4 → `Orange`、20dp×4 → `Group`、16dp×2 → `Card`；`#AF52DE`、`#787880` **保留** |
| `OnboardingDialog.kt` | 5 | 4 | 28dp → `LqRadius.Dialog`；四个占位渐变保留 |
| `OnboardingScreen.kt` | 4 | 1 | `#FF3B30` → `RedAlt`、`#34C759` → `GreenAlt`、16dp → `Card`；`#D1D1D6` 圆点保留 |
| `WidgetGuideBottomSheet.kt` | 3 | 0 | `#1C1C1E`/`#F2F2F7` → `card(true)`/`background(false)`、`#FF9F0A` → `Orange` |
| `SupportScreen.kt` | 8 | 6 | `#07C160`/`#1677FF` → `LqBrandTint` |

**新令牌**：`LqShapes.dialog = 28.dp`（+`LqRadius.Dialog`，全仓 3 个消费者：引导弹窗 1、确认框 2 —— 确认框留到小构件族）；
`ui/theme/LqBrandTint.kt`（`WeChatGreen` / `AlipayBlue`）。

**保留的 7 处**（按拍板「不自造色板」）：`#AF52DE`（演示图集色块，`LqIconTint.Purple` 是另一档 #BF5AF2）、
`#787880`（iOS 开关未激活灰）、`#D1D1D6` 圆点（`fieldBorder` 同值但是描边角色）、`OnboardingDialog` 四个占位渐变。
四处都在现场写了「为什么留」。

### 四、验证

- **门禁**（2m22s）：**1776 / 0 失败 / 8 skipped** + detekt **0** + lint **0 Error / 225 warning**。
- **零像素证据**：新增 `preview_TutorialScreenLight_light.png` / `preview_TutorialScreenDark_dark.png`（整屏，
  浅色底 #F2F2F7 / 深色纯黑两档都真渲染）与 `preview_SupportScreenLight_light.png`；
  `git stash` 回改前各录一遍，PIL `bbox None` ⇒ **28/28 零差异**。
- **没覆盖的**：`OnboardingDialog` **拍不了**（`Dialog` 单开窗口，根节点两个，`captureRoboImage` 只认一个根）；
  `OnboardingScreen` 改动在 pager 第 2 页（预览只能拍第 1 页）；`WidgetGuideBottomSheet` 是 `ModalBottomSheet`。
  这三处只做了**值对照**（与令牌取值逐位比对），没有图像证据。捐赠页那张预览只拍到首屏，**品牌色标签在折叠区下方没进画面**。
- 没上真机。

## r971（2026-12-12）—— r970 新眼睛复查：两个 `textColor` 三支 `when` 收成一次取值（出货 780）

### 一、三个复查问题的结论

1. **`LqSurfaceTone` 四个角色该不该并回 `LqPalette`**：不并。两类分别有理由 ——
   `PhotoBackdrop` / `Stroke` 与明暗无关（进调色板就得在浅色实例里写深色值，同 `LqViewerTone` 的理由）；
   `hairlineStrong` / `inputBorder` 形态上是调色板角色，但只是 `hairline` / `border` 的**另一档旁支**、
   目前只有 NAS 设置族一个消费者。并进去等于给以后每套 spec 加两个「同族第二档」要填，换不来页面好处；
   **判据写进了 KDoc：等第二个页面族也要这一对时再并**。四个值之间也没有可互相合并的同值（`hairlineStrong`
   的深色档已直接取 `ClassicDesign.Dark.palette.surfaceRaised`，不另抄十六进制）。
2. **`LqShapes.thumbnail` = 4dp 这档要不要**：必要。6dp（`badge`）/ 8dp（`inset`）并档都会改像素，
   而 4dp 已有 2 个消费者（`MediaBrowser` 宫格封面、`QuarantineScreen`「已暂存」角标），
   下一个正好是 `StatisticsScreen.kt:1534` 那处 4dp 圆角（还没轮到的批次）。
3. **`when` 收 `if` 的写法**：r970 那两处（`cardColor`）已经最简，不再动。
   但同屏的 `textColor` 还留着三支 `when`，其中两支是 `Color.White` / `Color.Black` ——
   正是 `LqColor.primaryText(dark)` 那一对（`LqColorTokenTest` 钉着纯黑 / 纯白），所以三支可收成一次取值。

### 二、改了什么（2 个文件取色 + 1 个文件注释）

- `NasSyncScreen.kt` / `NasHistoryScreen.kt`：`val textColor = when { isLiquidGlass -> primaryText(...); isDarkTheme -> White; else -> Black }`
  → `val textColor = LqColor.primaryText(isDarkTheme)`（5 行 → 1 行，逐位同值；四条分支组合逐一对照过：
  玻璃+深 → 白、玻璃+浅 → 黑、深 → 白、浅 → 黑，与 `primaryText` 完全一致）。
- `LqSurfaceTone.kt`：KDoc 从「这四个都不是调色板角色」改成写清两类 + 合并判据（见上），代码零改动。
- 顺带核对、**没改**：`lqCardColor(isDark)` 只是 `LqColor.card` 的转发（r495 拍板内容层卡片玻璃态也用实色），
  而这两个 NAS 屏在液态玻璃下仍取 `GlassSurface` —— 与 r495 口径不一致，但那是**观感决定**（改了就换像素），
  留待用户在 NAS 族视觉复查时定，不在本轮动。

### 三、验证

- **门禁**（`testDebugUnitTest :app:detekt :app:lintDebug :app:assembleDebug --rerun-tasks`，3m01s）：
  **1773 / 0 失败 / 8 skipped**（与 r970 同数，没加也没减测试）+ detekt **0** + lint **0 Error / 225 warning**。
- **像素**：本轮只换取色写法，取值逐个对照相等，**没有重跑 golden A/B**（`LqColorTokenTest` 已钉死纯黑白）。
- **没验的**：`NasSyncScreen` / `NasHistoryScreen` 仍无整屏 golden（要 ViewModel），也没上真机。

## r970（2026-12-12）—— P1-16 NAS 族 40 处字面量清零（基线 211→172；出货 779）

### 一、用户拍板的四件事（选择题）

1. 已有同值令牌的 **29 处**：9 个文件一次换完；
2. 没有同值令牌的 **10 处**：**新增 4 个角色**一次收干净（逐位同值，不改观感）；
3. 圆角里 4dp 两处：**新增一档**；3dp 一处（宫格「录屏」方签）**保留字面量 + 注释**；
4. 像素证据：**旧 golden A/B + 新增 NAS 构件预览**（三个 NAS 屏都要 ViewModel，整屏 JVM 预览渲染不了）。

### 二、改了什么（9 个文件、40 处 → 1 处有意保留）

| 文件 | 改前 | 改后 | 换成 |
|---|---|---|---|
| `NasSyncScreen.kt` | 13 | 0 | `#1C1C1E`/`#FFFFFF` 三支 `when` → `LqColor.card()`（液态玻璃走 `GlassSurface`）、`#D0D0D0` → `LiquidGlass.TextSecondaryDark`、`#FF9500`×3 → `Amber`、`#FF3B30`×2 → `RedAlt`、`#34C759`×2 → `GreenAlt`、`#2C2C2E`/`#EFEFF1` → `hairlineStrong()`、`#66FFFFFF`/`#C7C7CD` → `inputBorder()`、14dp → `InnerBox` |
| `NasDuplicateGroupsScreen.kt` | 10 | 0 | `#FF9500`×5 → `Amber`、`#FF453A`×2 → `Red`、`#7C8698`@55% → `Stroke`、16dp → `Card`、8dp → `Inset`、6dp → `Badge` |
| `NasDeckCard.kt` | 5 | 0 | `#1A1A1A`×2（含注释里那处） → `PhotoBackdrop`、`#FFD54F`×2 → `TabulaColors.EyeGold`、8dp → `Inset` |
| `NasHistoryScreen.kt` | 4 | 0 | 同上三支 `when` → `LqColor.card()`、`#D0D0D0` → `TextSecondaryDark`、`#FF9500` → `Amber`、8dp → `Inset` |
| `MediaBrowser.kt` | 3 | 1 | 4dp → `LqRadius.Thumbnail`、8dp → `Inset`；**3dp 保留**（见下） |
| `FolderPicker.kt` | 2 | 0 | 16dp → `Card`、8dp → `Inset` |
| `CollectionPages.kt` | 1 | 0 | `#FF9500` → `Amber` |
| `NasActionStyle.kt` | 1 | 0 | `#7C8698`@75% → `LqSurfaceTone.Stroke` |
| `QuarantineScreen.kt` | 1 | 0 | 4dp → `LqRadius.Thumbnail` |

**新令牌**：`ui/theme/LqSurfaceTone.kt` —— `PhotoBackdrop`(#1A1A1A)、`Stroke`(#7C8698)、
`hairlineStrong(dark)`（浅 #EFEFF1 / 深 #2C2C2E）、`inputBorder(dark)`（浅 #C7C7CD / 深 40% 白）；
`LqShapes.thumbnail = 4.dp` + `LqRadius.Thumbnail`。全部逐位同值。

为什么 `inputBorder` 不并进已有的 `LqColor.fieldBorder`：那是**搜索框**那档（#D1D1D6 / #3A3A3C），
这是设置页 `OutlinedTextField` 的描边，两者在真机上对比度各自调过，合并会换观感。`LqSurfaceToneTest` 钉住了「不同档」。

**唯一保留字面量的地方**：`MediaBrowser` 宫格「录屏」方签的 `RoundedCornerShape(3.dp)`。
方签高约 20dp，并到 4dp 会改像素（相邻档只差 1dp，不值这个代价），用户拍板保留并在现场写了注释。

**顺带发现**：`GlassContrastGuardrailTest` 有一条钉子直接钉了 `NasActionStyle` 那行字面量，
令牌化后它红了 —— 钉子改成守「显式 borderColor + `LqSurfaceTone.Stroke`」，具体值由新单测钉住。

### 三、验证

- **门禁**（`testDebugUnitTest :app:detekt :app:lintDebug :app:assembleDebug --rerun-tasks`，2m52s）：
  **1773 / 0 失败 / 8 skipped**（+7：2 张 NAS 浏览预览 + 5 条 `LqSurfaceToneTest` 断言）；detekt **0**；
  lint **0 Error / 225 warning**（与 r968 同数）；dex 20 个、最高 **207** `NasDeckScreenKt`。
- **零像素证据**：`git stash` 回 r969 分别录制，PIL `ImageChops.difference(...).getbbox()` ⇒ **21/21 `None`**，
  其中包含两张新预览 `preview_NasBrowserGridLight_light.png`（非选择模式：3dp 方签 + 实况徽标 + 选中圈缺席）
  与 `preview_NasBrowserListDark_dark.png`（选择模式：22dp 选中圈 + 列表行）。
  golden 不在版本库（`build/outputs/roborazzi`、`build/intermediates/roborazzi`）。
- **没验的**：三个 NAS 屏（`NasSyncScreen` / `NasHistoryScreen` / `NasDuplicateGroupsScreen`）要 ViewModel，
  JVM 预览渲染不了整屏，**没有整屏截图对照**；也没上真机。

## r968（2026-12-12）—— P1-16 查看器族 23 处字面量全清（基线 234→211；出货 778）

### 一、用户拍板的三件事

1. **A + B + C，23 处全清**（含没有同值档的固定深色值）；
2. **固定深色值放进新建的 `ui/theme/LqViewerTone.kt`**（不塞 `LqPalette`）；
3. **像素证据**：复用现有 EXIF golden + 新建 ViewerViewChrome 预览。

### 二、改了什么（4 个文件、 23 处 → 0）

| 文件 | 改前 | 改后 | 换成 |
|---|---|---|---|
| `MediaInfoSheet.kt` | 14 | 0 | `Accent`（本地 `#FFD54F`）→ `LqViewerTone.Accent`、`#141416`@62% → `Pill`、`#1C1C1E` → `Sheet`、`#9FE0B0`/`#F2F2F5` → `ValueAccent`/`Value`、`#FF6B6B` → `Danger`、`#101113`/`#0B0C0E` → `ControlsGradientStart`/`End`、3dp×4 → `LqRadius.Bar`（见下「r969 复查」）、14dp → `InnerBox`、9dp → `MicroChip` |
| `ViewerViewChrome.kt` | 6 | 0 | `#1C1C1E` → `Sheet`、`#0A84FF` → `Link`、8dp → `Inset`、`#141416`@62% → `Pill`、20dp×2 → `Group` |
| `ViewerSwipeHints.kt` | 2 | 0 | `#34C759` → `LqIconTint.GreenAlt`、`#8E8E93` → `LqViewerTone.Neutral`（r969 由 `Muted` 改名） |
| `RemoteViewerPage.kt` | 1 | 0 | `#FF6B6B` → `LqViewerTone.Danger` |

**新令牌**：`LqViewerTone`（10 个值：`Sheet` / `Pill` / `Accent` / `Link` / `Danger` / `ValueAccent` / `Value` / `Neutral` /
控制栏渐层两色）。全部逐位同值。

**r969 复查（用户要求「用新眼睛看一遍」）改了三处，都是零像素**：

1. `LqShapes.dot = 3.dp` + `LqRadius.Dot` **撤掉**。它只用在 4 处、4 处条高都是 4dp，而圆角超过半高会被钳到
   2dp ⇒ 画出来与已有的 `bar`（2dp）逐像素相同。现在 4 处都走 `LqRadius.Bar`，文档里那两句「更细的一档」也删了。
2. `Sheet` / `Accent` 改成 `ClassicDesign.Dark.palette.surface` / `.action`（值仍是 #1C1C1E / #FFD54F）：
   同一个值不再在两个文件里各写一遍，深色卡片换色时抽屉自动跟上。
3. `Muted` → `Neutral`：这个值（#8E8E93）在这里当**胶囊底**用，名字却像文字灰，而全 App 真正的文字次要灰是
   `LqColor.secondaryText`（#666666 / #B0B0B0）。KDoc 写清「别拿它当字色」。顺手删掉 `MediaInfoSheet` 里那行
   悬空的注释（`/** 信息面板的唯一强调色… */` 后面已经没有声明了）。
4. `MediaInfoSheet` 里两处 `RoundedCornerShape(50)`（抽屉右上关闭圆钮 26dp、进度条拖柄 13dp）改走 `GlassShape.Pill`
   （= `CircleShape`）：护栏只统计 `RoundedCornerShape(数字.dp)` 形式，这两处扫不到，但同一层「圆形」不该有两种写法。

5. **顶圆角统一到 `LqRadius.Sheet`（24dp）** —— r968 复查时留的那处真不一致，用户拍板按推荐档统一：
   `MediaInfoSheet` 抽屉顶 26dp、`ViewerViewChrome` OCR 浮层顶 20dp（借的 `Group`，分组卡那一档）。
   24dp 是 `LqShapes.sheet` 的既有值、语义就是「弹层：对话框、底部抽屉」（`LqRadius.Sheet` 早被 `AlbumDialogs` /
   `AboutScreen` / `QuickActionButton` 用着），两边各让 2dp，不新造第三个值。**这一处是有意改像素**，证据见下。

验证：golden 不是版本库文件（在 `build/outputs/roborazzi`），所以做了 A/B —— `git stash` 回 r968 录 15 张，`stash pop`
再录，PIL `ImageChops.difference(...).getbbox()` ⇒ **15/15 完全相同**；`detekt` 0；`PreviewScreenshotTest` 15 / `GlassShapeTokenTest` 4 /
`MediaInfoSheetWideLiftTest` 4 / `VideoControlsPlacementTest` 4 / `VisualLiteralBaselineTest` 2 全绿，基线仍 211 处 / 44 文件（未新增、未删字面量）。

**第 5 条（顶圆角）的 A/B**：同样 23 张里只有 2 张变 —— `preview_InfoPanelPreview_light.png` 与
`preview_ViewerOcrPanelPreview_light.png`，其余 21 张逐像素相同。差异全在两个顶角：中间 0 像素，左右各 317 / 458 像素，
弧带高度 = 较大那一档半径（78px / 72px ＝ 26dp / 24dp × 3），即只有弧度变平一点、底色和内容零位移。

**为什么查看器单独一板色**：它永远是深色（照片是暗底），而 `LqPalette` 按明暗成对取值；
把深色值写进浅色实例是给下一个人埋坑。KDoc 已写清这个理由。

### 三、怎么证的零像素差异

1. 先在 `ComponentPreviews.kt` 加 4 张预览（只动测试源集）：OCR 浮层、动作胶囊、上滑提示条、NAS 下滑提示条；
2. 改代码前 record 一次（含既有 `InfoPanelPreview`），拷出 15 张 `preview_*.png`；改完再 record；
3. PIL `ImageChops.difference(...).getbbox()` ⇒ **15 张全部 None**。

**覆盖面**：`MediaInfoSheet` 的抽屉底 / 胶囊底 / 强调色 / 行文字 / 链接蓝 / 细条圆角都在图里；
`SwipeHintLayers` 的 20dp 胶囊与上滑绿 / NAS 下滑灰各一张。**没进图的**：`VideoProgressBar` 的圆角、
`#FF6B6B` 错误态、`#101113`/`#0B0C0E` 控制栏渐层（要真视频播放 / 真失败才出得来），靠逐位同值推理。

### 四、门禁与出货

- 门禁 **1766 / 0 失败 / 8 skipped** + detekt **0** + lint **0 Error / 225 warning / 2 Information**；
- 基线 **234 处 / 48 文件 → 211 处 / 44 文件**（工具收紧）；
- 出货 `两清-r968-查看器族23处视觉字面量收口-0.62.90.apk`（134,735,847 B，md5 `25b39338445aa120981f9624673636da`，aapt2 778，dex 20 / 最高 207，红线 PASS）。

### 五、过程中的一个真教训

第一次跑门禁红在 `MediaInfoSheetWideLiftTest`：它用源码文本 `.background(Color(0xFF1C1C1E))` 当**锚点**
断言「底色在 padding 之前」。同值换令牌把锚点打断了 — 断言本身没变，改锚点为 `.background(LqViewerTone.Sheet)` 后绿。
以后清字面量前先 grep 测试里的 `Color(0x…)`，别只看基线文件。

### 六、欠的复验

- **没装设备**（模拟器 / 真机都没跑）；golden 只证 Compose 栅格化结果；
- 查看器是触摸密集区（上下滑、侧滑、缩放手势），**真机复验比前两批更要紧**；
- 下一批是 **NAS 族**，动前先出选择题。

## r967（2026-12-12）—— P1-16 图集族 50 处字面量全清（基线 284→234；出货 777）

### 一、用户拍板的两件事

1. **范围**：`① + ② + ③`，图集族 **50 处全清**（不只是同值色，连没有同值档的 14dp / 9dp / 2dp / 0dp /
   渐变对 / 选中蒙层 / 兜底封面色一起收）；
2. **像素证据**：**新建图集 golden**，改前改后跑 PIL `ImageChops.difference(...).getbbox() == None`。

### 二、改了什么（12 个文件、50 处 → 0）

| 文件 | 改前 | 改后 | 换成 |
|---|---|---|---|
| `AlbumCleanupScopePage.kt` | 12 | 0 | `#34C759`×3 → `GreenAlt`、8dp×3 → `Inset`、9dp → `MicroChip`、`#7986CB` → `AlbumFallback`、`#48484A`/白 → `selectionThumb`、`#1C1C1E`/白 → `card`、`#2C2C2E`/`#E5E5EA` → `fillStrong` |
| `AlbumDialogs.kt` | 8 | 0 | `#FF3B30` → `RedAlt`、16dp → `Card`、14dp×2 → `InnerBox`、两对渐层 → `cardElevated`/`card` 与 `fillStrong`/`fillOnCard` |
| `AlbumTagManagementScreen.kt` | 7 | 0 | `#FF9500` → `Amber`、`#FF3B30` → `RedAlt`、16dp×4 → `Card`、`0.dp` → `RectangleShape` |
| `CategorizedAlbumsView.kt` | 6 | 0 | 14dp → `InnerBox`、`#2C2C2E`/`#E5E5EA` → `fillStrong`、8dp×2 → `Inset`、16dp → `Card` |
| `CleanupScopeSection.kt` | 4 | 0 | 9dp×4 → `MicroChip` |
| `AppAlbumCard.kt` | 3 | 0 | 16dp → `Card`、`0x33007AFF`×2 → `SelectionVeil` |
| `AlbumContentLeaves.kt` | 2 | 0 | `#30D158` → `Green`、`#FF3B30` → `RedAlt` |
| `AlbumTopBarArea.kt` | 2 | 0 | `#34C759`×2 → `GreenAlt` |
| `AlbumViewScreen.kt` | 2 | 0 | 8dp → `Inset`、20dp → `Group` |
| `AlbumPickerDialog.kt` | 2 | 0 | 2dp → `Bar`、8dp → `Inset` |
| `AlbumSelectionSheet.kt` | 1 | 0 | 2dp → `Bar`（顺手把抽屉顶角 20dp 也走 `Group`） |
| `OtherAlbumsScreen.kt` | 1 | 0 | 8dp → `Inset` |

**新建的 6 个令牌（全部逐位同值，所以零观感）**：

- `LqShapes` 加 4 档 + `LqRadius` 4 个门面 getter：`card`=16dp（卡片 / 分组行 / 弹窗预览块 / 图集封面）、
  `innerBox`=14dp（弹窗玻璃标签预览、输入框、往年今天横幅）、`microChip`=9dp（整理范围页的「重置」「扫描」小按钮）、
  `bar`=2dp（拖拽手柄 / 进度条轨道）；
- `LqPalette` 加 2 个角色：`selectionThumb`（深 #48484A / 浅纯白，分段控件滑块底）、
  `selectionVeil`（#33007AFF，图集封面选中蒙层）；门面是 `LqColor.selectionThumb(dark)` / `LqColor.SelectionVeil`；
- `LqIconTint.AlbumFallback`（#7986CB，图集没有自定义颜色时的兜底封面色），`byHex` 同步。

### 三、怎么证的零像素差异

1. 新建 `app/src/test/java/com/tabula/v3/ui/components/AlbumFamilyScreenshotTest.kt`，7 张 golden：
   `AppAlbumCard` 浅/暗（选中态）、`CleanupScopeSection` 浅/暗、`AlbumCleanupScopePage` 浅/暗、`OtherAlbumsScreen` 浅；
2. 改代码**前**先 record 一次，把 7 张 PNG 拷到系统临时目录；改完再 record 一次；
3. `PIL ImageChops.difference(before, after).getbbox()` ⇒ **7 张全部 None**。

**覆盖面要说清**：这 7 张覆盖 **28/50** 处。剩下 22 处在**弹层**（`AlbumDialogs` 8、`AlbumPickerDialog` 2、
`AlbumSelectionSheet` 1、`AlbumTopBarArea` 的下拉菜单 2）与 **VM 重的页面**（`AlbumTagManagementScreen` 7、
`AlbumViewScreen` 2）—— 这两类在 Robolectric 里截不到（独立 window / 依赖 ViewModel），只能靠「逐位同值」推理，
**没截图对照**。补验证时按 `## r958` §五 的思路走真机。

### 四、门禁与出货

- 门禁 **1762 / 0 失败 / 8 skipped**（1755 + 7 张新 golden）+ detekt **0** + lint **0 Error / 225 warning / 2 Information**；
- 基线 `docs/visual-literal-baseline.txt` 由工具收紧：**284 处 / 60 文件 → 234 处 / 48 文件**；
- 出货 `两清-r967-图集族50处视觉字面量收口-0.62.89.apk`（134,735,847 B，md5 `3fb019cf042a42d23f46e1e0b41a0864`，aapt2 777，dex 20 / 最高 207，红线 PASS）。

### 五、欠的复验

- **没装设备**：模拟器与真机都没跑。golden 只证「Compose 栅格化结果相同」，玻璃/真机字体差异它不管；
- r958 / r959 / r960 / r965 / r966 / r967 的真机复验全欠着；
- 下一批按用户拍板顺序是**查看器族**，动前仍要先把方案做成选择题。

## r966（2026-12-11）—— `LqShapes` 9 个零调用 `xxxShape()` 收口 + `badge`/`inset` 注释校准（出货 776）

### 一、为什么开这一轮

r965 出货后用户要求「用新眼睛复查」。复查（只读，未改码）结论里只有一条真问题：
`LqShapes` 里 9 个 `xxxShape()` 快捷方法**全仓 0 调用** —— 4 个是本轮新加的（`badgeShape`/`insetShape`/`frameShape`/`groupShape`），
5 个更早就没人用（`chipShape`/`tileShape`/`pillShape`/`sheetShape`/`fieldShape`）。
页面一致写 `RoundedCornerShape(LqRadius.Xxx)`，没人用 `LqTheme.shape.xxxShape()`。
用户拍板：开 r966 单独收这一笔（源码一改就与已出货的 775 不一致，所以要单开一轮并重新出货）。

### 二、改了什么

| 文件 | 改法 |
|---|---|
| `ui/theme/LqDesignSpec.kt` | `LqShapes` 删掉 9 个 `xxxShape()`；类体空了，退回纯数据类（`) { … }` → `)`）。`badge` / `inset` 注释补全真实用途 |
| `ui/theme/LqRadius.kt` | `Badge` / `Inset` 两个 getter 的 KDoc 同步 |

注释现在写的是事实：`badge`(6dp) = 行内徽标 + 预览小卡里的小缩略图（个性化页 40×55 堆叠卡、30×55 / 45×35 示意卡）；
`inset`(8dp) = 32dp 图标底 + 数值气泡 + 预览里的照片卡（50×67 固定比例卡）。
原注释只写「（「实验」）」「图标底/数值气泡」，没覆盖预览小卡，容易下次误把这两档当成单一角色而拆错。

**没动**：4 个圆角档位（值都必要，无重复）；`LqRadius.Pill`（0 调用但属 r260 建的兼容门面，且被 `LqDesignTokensTest` 钉住）。

### 三、验收

- 删的全是**零调用代码**，改的是**注释** ⇒ 界面零变化，本轮**没重跑 golden、没装设备目视**（不要当成漏验）。
- 门禁全量：**1755 / 0 / 8** + detekt **0** + lint **0 Error / 225 Warning / 2 Information**，与 r965 逐项相同
  —— 说明没有任何测试依赖这 9 个方法。
- 基线仍 **284 处 / 60 文件**（这些方法里只有 `Dp` 变量，没有字面量）。
- 出货：`两清-r966-九个零调用圆角helper收口-0.62.88.apk`（debug，134,735,847 B，md5 `d5d0553172ca6a902a44cea72760a6f6`），
  aapt2 **776 / 0.62.88-liangqing**，dex 20 个、最高 **207** `NasDeckScreenKt`，红线 PASS。

### 四、没做的

- 真机仍未验（`adb devices` 只有模拟器，本轮也没起模拟器）。
- P1-16 剩余 **211 处 / 44 文件**未开工（图集族 r967、查看器族 r968 已结项）；下一批按用户拍板顺序：**NAS 族**，动新域前先出选择题。

## r965（2026-12-11）—— P1-16 设置族 31 处字面量清零（基线 315→284；出货 775）

### 一、用户拍板的两件事

1. **删死代码** `SettingsSliderItem`（76 行、全仓零调用，被 `BeautifulSliderItem` 取代）—— 顺带消掉 3 处字面量；
2. **插画灰用同值常量**（`LqPreviewStack`），不留 2 处裸字面量。

### 二、改了什么

| 文件 | 改前 | 改后 | 怎么改 |
|---|---|---|---|
| `ui/theme/LqDesignSpec.kt` | — | — | `LqShapes` 加 4 档：`badge`=6dp / `inset`=8dp / `frame`=16dp / `group`=20dp（+ 4 个 `xxxShape()`） |
| `ui/theme/LqRadius.kt` | — | — | 门面补 `Badge` / `Inset` / `Frame` / `Group` 四个 getter |
| `ui/theme/LqPreviewStack.kt`（新） | — | — | `Back1`=#D0D0D0 / `Back2`=#E0E0E0（示意图形，深浅同值） |
| `ui/theme/Theme.kt` | — | — | `TabulaColors.LiquidGlass.TextSecondaryDark`=#D0D0D0 |
| `ui/screens/SettingsComponents.kt` | 10 | **0** | 徽标 6dp→`Badge`、分组卡 20dp→`Group`、图标底/气泡 8dp→`Inset`；死代码 3 处随之消失 |
| `ui/screens/PersonalizationScreen.kt` | 20 | **0** | 预览卡 16dp→`Frame`、内层 8dp→`Inset`、插画 6dp→`Badge`、两处灰→`LqPreviewStack` |
| `ui/screens/SettingsScreen.kt` | 1 | **0** | 玻璃深色小字→`TextSecondaryDark` |

全部是**同值替换**：令牌取值与原来的字面量逐位相同，所以浅色与暗色的像素都不该动。
`LqPalette` 未动，所以 `LqColorTokenTest` 无需改；新增 `LqShapeTokenTest` 4 条断言钉住四个档位（含 `LqRadius` 转发）。

### 三、零像素差异怎么证的

改前先把三张既有 golden 拷出（`r599_settings_light` / `r963_personalization_light` / `r964_personalization_dark`），
改后重录，`PIL ImageChops.difference(before, after).getbbox()` 三张全是 **None**、`max channel delta = 0`（1233×2673）。

### 四、新加的设置页深色 golden

`SettingsScreenshotTest` 拆出 `render(isDark)`，新增 `settingsDarkGolden`（产物 `r965_settings_dark.png`）。
⚠️ 第一版只翻 `LocalIsDarkTheme` → 渲出「浅色 spec + 深色判据」的**假深色**（白卡白字）；
必须同时 `LocalDesignSpec provides ClassicDesign.Dark`（页面卡片读的是 `LqTheme.color.*`）。
修好后目视：深灰卡、白字、图标底跟随，可读。浅色路径传的就是默认值，重录后仍 PIL 零差异。

### 五、模拟器目视（R965 补做）

装 r965 出货包到 `emulator-5554`（`tdashcam_phone`，Android 16），`cmd uimode night no/yes` 各走一遍：

| 屏 | 浅色 | 暗色 | 看什么 | 结果 |
|---|---|---|---|---|
| 设置首屏 | ✅ | ✅ | 分组卡 20dp、图标底 8dp、「实验」徽标 6dp | 圆角都是圆的、没尖角；暗色下卡片深灰、白字可读 |
| 显示设置 | ✅ | ✅ | 同上（卡片行 / 选择行） | 圆角与分隔线正常 |
| 个性化第 1 页 | ✅ | ✅ | 预览框 16dp + 内层小卡 8dp | 半径正常，暗色下内层比外套浅一档 |
| 个性化第 2 页 | ✅ | ✅ | 预览框 16dp + 小卡 8dp / 6dp | 半径正常 |
| 个性化第 3 页 | ✅ | ✅ | 预览框 16dp + 堆叠卡 6dp，两张插画灰 | 两层灰仍为 #D0D0D0 / #E0E0E0（同值常量），叠在白色卡后的层次清楚；暗色下偏亮但仍是「叠了两张卡」的示意，不是缺陷 |

验完 `adb emu kill`，临时截图已删。

### 六、没做的

- **真机仍未验**（`adb devices` 只有模拟器，已关）。
- 同页第 2/3 页的装饰白块（`CardStylePreviewBox` / `SwipeStylePreviewBox` 里的 `Color.White` 小矩形）仍不在基线口径内，**未动**。
- 设置族之外的批次（其余 30 个文件 284 处）未动，清单在 `docs/TODO.md` P1-16。

## r964（2026-12-11）—— 个性化页预览小卡暗色白底白字（用户报障；出货 774）

### 一、现象与根因

用户报：个性化首屏（Top Bar Display）两个预览小卡在**暗色下白底白字，字基本看不见**。
根因在 `TopBarPreviewBox` 内层小卡：底色写死 `.background(Color.White)`，而文字走 `iOS18TextPrimary`
（`LqColor.primaryText(dark)`，暗色 = 纯白）—— 两层都是白。外层预览框（`iOS18SheetBackground`）本来就随主题，所以只有这一层露出来。

### 二、改法（按角色取底，不是按明暗硬编码）

新增与既有 getter 同写法的 `iOS18PreviewCard`，转发 **`LqColor.cardElevated(dark)`**：

| 场景 | 浅色 | 深色 |
|---|---|---|
| 预览小卡底 | `#FFFFFF`（与 `Color.White` 逐位相同） | `#2C2C2E` |

为什么是 `cardElevated` 而不是 `card`：外层已经是 `card`（深色 `#1C1C1E`），里面这层要「抬升一档」才有层次；
`cardElevated` 的定义正是「贴在页面底色上的小卡 / 浮层」。`card` 在深色会与外套同色，小卡直接消失。
白字对 `#2C2C2E` 约 12:1，过小字 AA。

### 三、浅色零差异怎么证的

改前先 record 一次 `r963_personalization_light.png` 并拷出，改后再 record，
`PIL ImageChops.difference(before, after).getbbox()` ⇒ **None**，`max channel delta = (0,0)`（1233×2673）。
（`Color.White` 本就不在视觉字面量基线口径里，所以 `docs/visual-literal-baseline.txt` 仍是 **315**、本次未动。）

### 四、暗色怎么确认的

1. **新增 `personalizationDarkGolden`**（同一测试类，`CompositionLocalProvider(LocalIsDarkTheme provides true)`，
   产物 `r964_personalization_dark.png`）：两个小卡是深灰底 + 白字，`3/15` / `2026 Jan` 清晰；
2. **模拟器目视**（`emulator-5554`，`cmd uimode night yes`，装 r964 出货包，引导页 →「Personalize」）：
   首屏两个预览框深色底、小卡比外套浅一档、字清楚；「Continue」页点正常。验完 `adb emu kill` 关闭。

### 五、没做的

- 同页第 2/3 页的装饰性白块（`CardStylePreviewBox` / `SwipeStylePreviewBox` 里的 `Color.White` 小矩形）**没动**：
  它们没有文字，暗色下就是「卡片示意」的白块，本轮只修用户报的白底白字。要一起换是另一件事。
- 设置族剩余的 31 处仍等拍板（清单见 `docs/TODO.md` P1-16）。
- 真机未验（`adb devices` 只有模拟器）。

## r963（2026-12-11）—— 个性化页 11 处描边色令牌化（浅色零像素，暗色有意变暗；出货 773）

### 一、用户拍板走哪条路

r962 把设置族剩下的 42 处拆成两条路（改页面 / 改令牌）给用户选。用户选「按推荐来」= **只做能零像素清掉的 11 处颜色**：
浅色档逐位相同（`#E5E5EA` → `hairline`、`#D1D1D6` → `border`），暗色档随之从「白板上的亮线」变成真正的深灰线。
圆角 26 处**本轮没动**（`LqShapes` 无 6/8/16 同值档，要加档位就改变架构账，另议）。

### 二、改了什么（只在一个文件里）

`PersonalizationScreen.kt`：新增两个 `@Composable` getter，与文件里既有的 `iOS18SheetBackground` 等同一写法：

| getter | 转发到 | 浅 / 深 | 替换处数 |
|---|---|---|---|
| `iOS18Hairline` | `LqColor.divider(dark)` | `#E5E5EA` / `#38383A` | 8（预览框描边） |
| `iOS18Outline` | `LqColor.fieldBorder(dark)` | `#D1D1D6` / `#3A3A3C` | 3（页点未选中 / `iOS18Divider` / 未选中单选圆环） |

文件计数 31 → **20**，基线 326 → **315**（`tools/lq_visual_baseline.py --write`，未手改）。
剩下的 20 = 颜色 2（`#D0D0D0` / `#E0E0E0` 堆叠卡装饰）+ 圆角 18。

### 三、浅色零差异怎么证的

本页原先**没有任何 golden**，所以先补一个再改代码：`PersonalizationScreenScreenshotTest`
（`@Config(sdk=[33], qualifiers="w411dp-h891dp-xxhdpi")`，产物 `r963_personalization_light.png`）。

1. 写测试 → record 一次（= 改前基线）→ 拷出 PNG；
2. 改代码 → 同一条命令再 record；
3. `PIL ImageChops.difference(before, after).getbbox()` ⇒ **None**，`max channel delta = (0,0)`（1233×2673）。

### 四、暗色档实测（模拟器，r963 出货包）

`emulator-5554`（AVD `tdashcam_phone`，Android 16）+ `cmd uimode night yes`，从引导页 →「Personalize」进本页：

- 首屏两个预览框：改前是**近白描边**（`#E5E5EA` 在黑底上极显眼），改后是 `#38383A` 深灰细线，框仍能收边；
- 未选中单选圆环 / 未选中页点：`#D1D1D6` → `#3A3A3C`，**能看见但不抢眼**（亮度对比约 1.6:1，iOS 同位置也是 30% 灰）；
- 第 3 页（Swipe Style）同样看过：16dp / 6dp 描边都正常，未选中圆环可辨。

⚠️ 这一页当时**既有**的暗色缺陷（不是 r963 引入）：预览框内小卡是 `Color.White` 底而文字是 `iOS18TextPrimary`（暗色=白）
⇒ 深色下字几乎不可见。**r964 已按角色修掉**（`cardElevated`），见上一节。

### 五、没做的

- 圆角 26 处（分页框 16dp ×9、小卡 8dp ×2、微卡 6dp ×7 等）：要清就得给 `LqShapes` 加 6/8/16 三档。
  这与「按角色命名」相悖（`chip10` / `tile12` / `pill22` / `sheet24` / `field12`），**需要拍板**。
- `SettingsComponents` 10 处（轨道色 2 + 圆角 8）、`SettingsScreen` 玻璃暗字 1 处：同上一批的理由，未动。
- 真机未验（`adb devices` 只有模拟器）。

## r961（2026-12-11）—— P1-16 设置族批次：8 处字面量换成同值令牌（出货 772）

### 一、为什么只换 8 处（而不是预估的 ~40）

批次表把「设置族」估成 ~40 处，是按「同角色就收口」算的。真做时逐个对值，只有两类能**同时满足**
「别处已有同角色」+「取值逐位相同」—— 后者是硬条件，因为本仓红线是**纯搬移逐像素零差异**：

| 文件 | 原值 | 换成 | 为什么同值 |
|---|---|---|---|
| `SettingsRowEnv.kt` | `Color(0xFF667EEA)` | `LqIconTint.IndigoPurple` | 色板注释写明「原值从 SettingsRowEnv 搬来」 |
| `SettingsRowEnv.kt` | `Color(0xFF30D158)` ×2 | `LqIconTint.Green` | 同上 |
| `SettingsRowEnv.kt` | `Color(0xFFFF453A)` | `LqIconTint.Red` | 同上 |
| `SettingsScreen.kt` | `Color(0xFFF2F2F7)` | `LqTheme.color.canvas` | 浅档 `canvas` 就是 #F2F2F7 |
| `SettingsScreen.kt` | `Color(0xFF1C1C1E)` | `LqTheme.color.surface` | 深档 `surface` 就是 #1C1C1E |
| `DisplaySettingsScreen.kt` | `Color(0xFFFF9500)` | `LqIconTint.Amber` | 色板同值 |
| `ReminderSettingsScreen.kt` | `Color(0xFFFF9F0A)` | `LqIconTint.Orange` | 色板同值 |

结果：`SettingsRowEnv` / `DisplaySettingsScreen` / `ReminderSettingsScreen` 三个文件**清零**，
`SettingsScreen` 3 → 1，基线 334 → **326**。

### 二、刻意没做的（需要人拍板）

`PersonalizationScreen`（31 处）与 `SettingsComponents`（10 处）剩下的是**同角色、不同值**：

- `PersonalizationScreen` 的 `Color(0xFFE5E5EA)` / `Color(0xFFD1D1D6)` 用在**不分明暗**的描边上，
  而令牌 `hairline` / `border` 在暗色档是 #38383A / #3A3A3C —— 换过去会**改暗色观感**；
- `SettingsComponents` 的 `inactiveTrackColor = Color(0xFFE0E0E0)`（浅）/ `Color(0xFF2C2C2E)`（深）：
  暗色那支与 `wellStrong` 同值，浅色那支与任何令牌都不同值（`track` 是 #E5E5EA）。
- `PersonalizationScreen` 的圆角 `16 / 8 / 6.dp` 在 `LqShapes` 里没有同值档（10/12/22/24）。

这类要么改设计、要么改令牌，**不是纯搬移**。所以这轮不碰，清单见 `docs/TODO.md` P1-16。

### 三、怎么证的零像素差异

1. 改之前：`cmd //c ".\gradlew.bat :app:testDebugUnitTest --tests com.tabula.v3.ui.screens.SettingsScreenshotTest -Proborazzi.test.record=true"`，
   拷出 `r599_settings_light.png`；
2. 改之后同一条命令再渲一次；
3. `PIL ImageChops.difference(before, after).getbbox()` ⇒ **None**（1233×2673 全图逐像素相同）。

覆盖范围（要说清楚）：这张 golden 是**浅色 + 设置主列表**，它包含了 `SettingsRowEnv` 渲染的行，
也包含 `SettingsScreen` 的页底/卡片色。`DisplaySettingsScreen` / `ReminderSettingsScreen` 没有 golden，
但它们是**常量换常量**（`LqIconTint` 是不可变 `Color`），取值本身相同。
**暗色档没有截图对照** —— 这也是第二节「不做」的理由。

### 四、验收

- **门禁（全量 `--rerun-tasks`，2m31s）**：`testDebugUnitTest` **1748 / 0 失败 / 8 skipped**、detekt **0**、
  lint **0 Error / 227 warning**（与 r960 同数）；日志 `.shots/gate961.log`。
- 基线收紧走工具：`python tools/lq_visual_baseline.py --write`（334 → 326），**没手改基线文件**。
- **出货**：`两清-r961-设置族字面量收口-0.62.84.apk`，134,752,231 B，md5 `1eda97c959f1464aabd95c34e273c4b9`，
  772 / 0.62.84-liangqing，dex 20 / 最高 207 / `PASS (<255)`；日志 `.shots/ship961.log`。

### 五、没验到的

- **真机一律没看过**（`adb devices` 空）：这轮的图像证据是 Robolectric 渲的，不是手机。
- **暗色档零变化是推理，不是实测**：两个令牌在暗色档取值与原字面量不同（这正是第二节没做完的原因），
  但本轮换掉的 8 处**都不在暗色路径上受影响的位置**（常量换常量 / 分支各自解析到原值）。
  要彻底坐实，等设备时看一眼设置页暗色：页底黑、卡片 #1C1C1E、行图标颜色不变即对。

## r960（2026-12-11）—— 架构第三块：媒体池态 → `ui/state/MediaPoolController`（出货 771）

### 一、为什么是这一块

`docs/ARCHITECTURE-BLOCKS.md` §3 的顺序是「索引 → 图集 → 媒体池 → 牌堆会话 → 媒体操作」（从数据风险低的往高的推），
前两块已做完，开机询问「搬多少」时用户选的是**整池搬**（列表状态 + 加载流程，而不是只搬加载态）。
改造前这一域的问题不是「文件长」，而是**同一件事有六七条路径各写一遍**：

| 动作 | 原写入点 |
|---|---|
| 整池重读（首次 / 权限 / resume / 下拉刷新） | 3 处（加载 effect + 图集页下拉 + 图集页「同步」） |
| 视频后台补入 | 1 处（追加两份列表 + 对齐图集张数） |
| 牌堆上滑删除 | 1 处（摘两份列表 + 记回收站） |
| 软删 / 批量删除 / 彻底删除 | 5 处（每处都自己拼 `copy(deletedAt = …)`） |
| 回收站还原 | 1 处（摘记账 + 补缺两份列表） |
| 「删除原图」 | 1 处（两份列表按 uri 摘） |

合计 **20 多处直接赋值**；漏一条就是用户见过的「删了又回来了」/「还原了但没回来」。

### 二、搬了什么（逐字未改）

| 原来（`TabulaApp` 局部） | 现在 |
|---|---|
| `var allImages` / `var imagesForSorting` / `var deletedImages` | 同名只读状态 + 具名方法（下表） |
| `var systemBuckets` | `systemBuckets`（只在加载 / 视频补入 / 同步三处变） |
| `var isLoading` / `var videosLoading` / `var albumReloadInFlight` | 三个状态 + `markLoading()` / `markAlbumReloadStarted()` |
| `var lastMediaStamp` / `var poolLoadedOnce` | 私有字段；外部只能问 `shouldReload(now)` |
| 75 行加载 `LaunchedEffect` 主体 | `suspend fun load(canReadVideos, albumManager, recycleBinManager, onPoolSwapped, onPoolReady)` |

写入入口（全部是这一轮新出现的名字）：

| 方法 | 谁在用 | 干什么 |
|---|---|---|
| `addToRecycleBin(images, now)` | 软删 / 批量删除 | 只记账，带 `deletedAt` |
| `removeFromRecycleBin(keys)` | 还原 | 摘记账 |
| `restoreToPool(image, includeInSorting)` | 还原 | 补缺两份列表（已有的不重复加）、清 `deletedAt` |
| `removeImage(image)` | 牌堆上滑 | 两份列表一起摘 + 进回收站 |
| `dropKeys(keys)` | 彻底删除 / 遗留条目 | 三份列表一起摘 |
| `dropUris(uris)` | 「删除原图」 | 两份列表按 uri 摘 |
| `replacePool(all, sorting, buckets)` | 图集页「同步」 | 整池换掉 |
| `load(...)` | 加载 effect | 照片先到先整理、视频后台补入、`finally` 收标志位 |

- `MainActivity` 2652 → **2584 行**（−68）；新增 `MediaPoolController.kt` 250 行。
- `MainActivity` 里只留：`val mediaPool = remember { MediaPoolController(context.applicationContext) }`
  + 几行只读别名（`val allImages = mediaPool.allImages` …）。
- 加宽了之前没有的两条护栏：`shouldReload` 的「没基准不报 / 变了只报一次」不再只能靠读代码判断；
  `internal fun noteLoadedStamp()` 给测试留一个可注入代数的口子（`load()` 自己也在用）。

### 三、刻意没搬

- **触发键**：`canReadVideos` / `permissionGrantTick` / `resumeReloadTick` / `featurePoolVersion` /
  `recommendModeRefreshKey` 全留在 `MainActivity`。它们是「什么时候该重载」「重载完要通知谁」——
  跨域接线，不是池子自己的状态（与 `FeatureScanController` 把 `featurePoolVersion` 留在外面同理）。
  所以 `load()` 用两个回调（`onPoolSwapped` / `onPoolReady`）把事件报回去。
- **数据层单例**：`albumManager` / `recycleBinManager` 由 `load()` 每次传参，不存成字段 ——
  本类只持 `applicationContext`（活过 Activity 不能拿 Activity 引用，样板的第一条规矩）。
- **删除动作本身**：`deleteImages` / `verifyDeletion` / `performTrashDelete` / `commitTrashDelete`
  仍在 `MainActivity`。这一轮只把它们的**记账**收进 holder；真动文件那段要到「媒体操作」域再做。
- `isLoading` 的「置 true」也留在发起刷新的地方（两个下拉刷新入口自己调 `markLoading()`）：
  写进 `load()` 会让权限变更这条路径也闪一下加载态，那是原代码特意避掉的。

### 四、验收

- **门禁（全量 `--rerun-tasks`，2m23s）**：`testDebugUnitTest` **1748 / 0 失败 / 0 error / 8 skipped**
  （r959 是 1740，+8 条新护栏）、detekt **0**、lint **0 Error / 227 warning**；日志 `.shots/gate960.log`。
  ⚠️ 227 比 r959 的 225 多 2 条，但 lint 报告里**新文件与 `MainActivity` 都没命中**（按路径过滤为 0），
  多出来那两条在未改动文件上，别当成这轮引入的。
- **新护栏** `app/src/test/java/com/tabula/v3/ui/state/MediaPoolControllerTest.kt`（8 条，Robolectric）：
  ① 初始干净；② 软删带时间戳且不动池子、二次是追加；③ 上滑同时摘两份列表并进回收站；
  ④ `dropKeys` 三份一起摘、`dropUris` 只摘两份；⑤ 还原补缺不重复 + `includeInSorting=false` 不进待整理池；
  ⑥ 没基准一律不报；⑦ `shouldReload` 判完即记、只报一次；⑧ `replacePool` 不碰回收站记账。
- **旧护栏同步**：`MediaLibraryRefreshTest` 第 5 条原来钉 `MainActivity` 里那两行字面量（"读源码"式护栏），
  逻辑搬走后改成钉**行为**（`SourceScan.allAppSources()`：全 app 里必须有 `MediaLibraryRefresh.shouldReload(lastMediaStamp`
  + `if (mediaPool.shouldReload(now))` + `noteLoadedStamp(stampBeforeLoad)`），以后再搬家不会误红。
- **出货**：`两清-r960-媒体池持有者-0.62.83.apk`，134,752,231 B，md5 `80f52967b41c0d3177f694417edfd46f`，
  771 / 0.62.83-liangqing，dex 20 / 最高 207 `NasDeckScreenKt` / `PASS (<255)`；日志 `.shots/ship960.log`。
- 编译期真撞到的错：无（这次没出现 r959 那种属性 setter 同名冲突 —— 新方法都不是 set 语义）。
  唯一红过的测试是自己写错：`shouldReload` 首调（上一次为 null）**不会落账**，测试却假设它会。
  这不是代码错：原实现里 `lastMediaStamp` 由加载时播种，observer 只读 —— 行为一致，改测试。

### 五、没验到的（重要）

- **仍然没有设备**：`adb devices` 空（r960 开工与收尾各查一次），这一轮**没装机、没截图、没跑模拟器**，
  验收只有「门禁 + 单测」。
- 拿到设备后请验这四条（真机照片别乱删 —— 用回收站里的图或系统里自己造的测试图）：
  1. 牌堆上滑删一张 → 牌堆不再出现它、回收站里有一张（`removeImage` 链路）；
  2. 回收站「还原」 → 牌堆补回那一张、图库也回来（`restoreToPool` + `deckRestorePush` 链路）；
  3. 拍一张照（或用系统相机存一张）→ 回前台 → 不用杀进程，图库/搜索能看见新图（`shouldReload` 链路）；
  4. 图集页与图库页各下拉刷新一次 → 圈会收（`markLoading` / `markAlbumReloadStarted` + `finally` 链路，15 秒保险丝不算失败）。
- 判据：r960 是纯搬移，**任何观感变化都算失败**；尤其「下拉刷新圈一直转」和「还原了没回来」两条是老 bug 的回潮点。

## r959（2026-12-11）—— 架构第二块：图集会话态 → `ui/state/AlbumSessionController`（出货 770）

### 一、为什么是这一块

`docs/ARCHITECTURE-BLOCKS.md` §3 队列里图集域排第二（风险中，仅次于已完成的索引域）。
改造前 `TabulaApp` 里这组状态全是裸露的 `var`：

| 字段 | 写 / 读 |
|---|---|
| `selectedAlbumId` | 5 写（相册详情 / 收藏 / 往年今天 / 其他图集 / 统计页相册行）· 2 读 |
| `isAlbumMode` | 4 写（ModeToggle / 完成页回图库 / NAS 同步页图库入口 / 设置→照片库）· 2 读 |
| `albumCleanupInfos` + 局部函数 `refreshAlbumCleanupInfos()` | 1 写 · 3 读 |
| `isAlbumCleanupMode` / `selectedCleanupAlbum` | 各 1 写 1 读 |

写法也没约定（`= true` / `= it` / 直接赋值混着用），而 `refreshAlbumCleanupInfos()` 读外层 `albums` ⇒ 无法单测、无法复用。

### 二、搬了什么（逐字未改）

| 原来 | 现在 |
|---|---|
| `var selectedAlbumId` | `currentAlbumId` + `openAlbum(id)` |
| `var isAlbumMode` | `isAlbumMode` + `updateAlbumMode(b)` / `enterAlbumMode()` |
| `var albumCleanupInfos` + `fun refreshAlbumCleanupInfos()` | `cleanupInfos` + `refreshCleanupInfos(albums)` |
| `var isAlbumCleanupMode` / `var selectedCleanupAlbum` | `isCleanupMode` / `cleanupAlbum` + `updateCleanupMode` / `selectCleanupAlbum` |

- `refreshCleanupInfos(albums)` 仍是「按列表顺序逐个问 `AlbumCleanupEngine.getAlbumCleanupInfo`」，不排序、不去重、不清缓存。
- `enterAlbumMode()` 与 `updateAlbumMode(true)` 刻意分开：前者是单向入口（回图库 / 设置 → 照片库），后者是 `ModeToggle` 的双向切换。
- 方法名避开了属性 setter 的 JVM 签名 —— `isAlbumMode` 的 setter 也叫 `setAlbumMode`，第一版叫 `setAlbumMode()` 时直接编译红：
  `Platform declaration clash ... setCleanupMode(Z)V`。三个写方法因此叫 `update*` / `select*`。
- `MainActivity` 只多一行：`val gallery = remember(albumCleanupEngine) { AlbumSessionController(albumCleanupEngine) }`；
  文件 2663 → 2652 行（−11），新增 `AlbumSessionController.kt` 97 行。

### 三、刻意没搬

- **`albums`**：它是 `AlbumManager.albums` 这个 StateFlow 的**镜像**，数据层的家已在 AlbumManager。
  搬进来要多一条 Flow 订阅，而首帧会晚一拍（`collectAsState` 同步拿 `value`，`scope.launch{collect}` 不行）——
  「刚进 App 图库空一拍」是能看见的回归，宁可不搬。`refreshCleanupInfos(albums)` 由调用方传当前列表。
- `showHiddenAlbums`（显示开关，设置性质）与 `otherAlbumsForNavigation`（「其他图集」页的一次性导航载荷）。

### 四、验收

- **门禁（全量 `--rerun-tasks`，11m31s）**：`testDebugUnitTest` **1740 / 0 失败 / 0 error / 8 skipped**（r958 是 1736，+4 条新护栏）、
  detekt **0**、lint **0 Error / 225 warning**（与 r958 同量级，warning 数未增）；日志 `.shots/gate959.log`。
- **新护栏** `app/src/test/java/com/tabula/v3/ui/state/AlbumSessionControllerTest.kt`（4 条，Robolectric）：
  ① 初始干净；② 每个写入入口只改自己那一个字段（含 `enterAlbumMode()` 不改图集 id）；
  ③ 清理信息长度与顺序照传入的 `albums`；④ 空列表要清空。
- **旧护栏同步**：`DeckCompletionExitWiringTest` 原来钉 `onNavigateToAlbums = { isAlbumMode = true }`，
  现在是 `{ gallery.enterAlbumMode() }`，断言一起改了（语义不变：切图库态，不是换 screen）。
- **出货**：`两清-r959-图集会话持有者-0.62.82.apk`，134,752,231 B，md5 `74c76a2deee9827ca32f888d44337bea`，
  770 / 0.62.82-liangqing，dex 20 / 最高 207 `NasDeckScreenKt` / `PASS (<255)`。

### 五、没验到的（重要）

- **没设备，所以一条都没目视**：r959 开工时 `adb devices` 空、`adb mdns services` 无广播（小米 14 不在无线调试网内）。
  这一轮**没装机、没截图、没跑模拟器**，验收只有「门禁 + 单测」。
- 拿到设备后请验这三条（都在图库里，2 分钟）：
  1. 点任一图集卡 → 相册详情页打开的是**这一张**（`openAlbum` 链路，5 个入口：图集卡 / 收藏 / 往年今天 / 其他图集 / 统计页相册行）；
  2. 图集卡上的「剩 N 组」与清理模式里的数字一致（`refreshCleanupInfos` 链路，随归类变化即时重算）；
  3. 底部 `ModeToggle` 在牌堆 / 图库之间来回切两次，再进「整理范围」看图集过滤正常（`isAlbumMode` 链路）。
- 判据：r959 是纯搬移，**任何观感变化都算失败**。

## r958（2026-12-10 22:5x–23:4x）—— 一致性：输入框审计 + 只合该合的两类（出货 769）

### 一、为什么先审计再动手

台账里输入框那行的原话是「`TextField` 12 + `OutlinedTextField` 8，🟡 待审计（是否是同一类语义）」。
诱惑是"一刀切成一个万能输入框"，但输入框的语义全藏在边框与排列里：同一个 `OutlinedTextField`
在 NAS 页是表单字段，在清单页是搜索行；硬合就得给它开一堆"这次不用"的参数（`LqLoading` 那条同理）。

### 二、审计结果：21 处 = 四种语义，只合两种

| 语义 | 处数 | 差别 | 结论 |
|---|---|---|---|
| 清单页搜索行（放大镜 18dp + 8dp + 单行框） | 2 | 只有占位文案资源 id 不同；`AlbumTopBarArea.AlbumSearchRow` 与 `CollectionScreen` 内联两份，字都抄过 | 合 → `components/LqSearchRow` |
| 表单字段（浮动标签 + 单行 + 全宽 + 统一配色） | 6 | 四件套逐处手写，口令那处多 `visualTransformation` + `trailingIcon` | 合 → `components/LqFormField` |
| 搜索页顶栏胶囊 | 1 | 38dp 高 + `ImeAction.Search` + 右侧清除键 | 保留（独立页面的主导航控件） |
| 设置页灰底搜索框 | 1 | `fillStrong` + 1dp 描边，r596 为解决「浅色下搜索框看不见」 | 保留（填充式 ≠ 浮在底上的一条线） |
| 相册命名弹窗居中输入 | 1 | 居中、垫在玻璃标签预览下 | 保留（那一处的设计决定） |

### 三、两个组件

- `LqSearchRow(value, onValueChange, placeholderRes, textColor, secondaryTextColor, modifier, horizontalPadding)`
  —— 左右内边距默认取 `PageInsets.CONTENT_HORIZONTAL`（20dp）：原来一处写 `20.dp`、一处写常量，同值。
- `LqFormField(labelRes, value, onValueChange, modifier, colors = LqFormFieldDefaults.colors(), trailingIcon, visualTransformation, keyboardOptions)`
  —— `LqFormFieldDefaults.colors()` 是**纯 token** 默认色（`primaryText` / `fieldBorder` / `AccentBlue`）；
  NAS 页仍显式传它自己的 `fieldColors`（r614 为浅色玻璃卡片单独定的透明白/实灰），**值一个没改**。
- `AlbumSearchRow` 函数**故意删除、不留空转发** —— 留一层转发会让下一个人以为还有两份实现。

### 四、验收

- **零像素差异（Robolectric 替代真机）**：当晚 23:2x 设备已锁屏、PIN 未知 ⇒ 做不了同状态真机截图。
  改为把 r957 的实现逐字复制进一次性测试、与 r958 组件**同一行并排**（避免竖向堆叠的半像素偏移）
  出图，再用 PIL `ImageChops.difference(...).getbbox()` 复核：搜索行、表单字段两组均 **`None`**。
  测试跑完即删（不留永久重复实现）；跑法见 `.shots` 之外的 commit message 与 `docs/TODO.md` P1-17。
- **护栏** `InputFieldOnlyTest`（`app/src/test/java/com/tabula/v3/ui/components/`）：
  ① 全库扫描 `OutlinedTextField(` 只允许出现在两个组件文件里；② `LqSearchRow` 恰好 2 个调用点、
  `LqFormField` 恰好 6 个；③ 老名字 `AlbumSearchRow` 不许复活；④ 三处"保留"的 `BasicTextField` 各 1 处。
  **负向验证**：临时新建一个用 `OutlinedTextField` 的探针文件 ⇒ 测试立刻红；删掉 ⇒ 绿。
- **启动冒烟**：新包装机后 `monkey` 拉 `MainActivity` 至 `ResumedActivity`，logcat **0 FATAL / 0 ANR**。
- **门禁**：1736 / 0 失败 / 8 skipped（+4 条新护栏）、detekt 0、lint 0 Error / 225 warning；
  dex 20 个、最高 **207**（原 208，`ConnectionFields` 抽组件后寄存器下降）。

### 五、解锁后请补的复验（约 3 分钟，两档主题各一遍）

> **状态：未做。** 12-10 23:2x 装机时设备锁屏（`deviceLocked=1`，PIN 未知）；12-11 09:0x 复查
> `adb mdns services` **无广播**（设备不在无线调试网内），仍无法截图。**补验完请把本行改成结果 + 日期。**

1. 四清单页 / 相册详情页点顶栏放大镜 → 搜索行（放大镜 + 占位文字 + 输入光标）与旧版一致；
2. 设置 → NAS 同步 → 6 个字段（地址 / 用户名 / 口令 / 共享名 / 照片目录 / 隔离区目录）标签与边框正常，
   口令右侧眼睛键能切明文/密文；
3. 两处输入都能正常打字、清空，键盘不遮住当前字段。

> 判据：这三步都只看「有没有变样」，不看新功能 —— r958 是纯合并，**任何观感变化都算失败**。

## r957（2026-12-10 22:3x–22:4x）—— 一致性：统一加载态（出货 768）

### 一、改造前的四档尺寸

| 场景 | 位置 | 尺寸 |
|---|---|---|
| 页内转圈 | `DuplicateListScreen` | **28dp** |
| 页内转圈 | `PhotoSearchScreen` | **22dp** |
| 按钮内转圈 | `LqButton` | 16dp / 2dp 描边 |
| 按钮内转圈 | `AlbumCleanupScopePage` | 20dp / 2dp 描边 |
| 进度条 | `CleanupScopeSection` | Material 默认 **4dp** |
| 进度条 | `OcrIndexScreen` ×2 | **6dp** + 自定义 track |

同一类"正在加载"在四个页面长得不一样。

### 二、`ui/components/LqLoading.kt`（三个入口，不是一个大组件）

分三个函数是刻意的：**「页内居中转圈」「按钮内小转圈」「带进度的横条」是三种语义**，
合成一个会让每个调用点都传一堆"这次不用"的参数。

- `LqLoading(color, size = 24.dp)` —— 页内；调用点自己负责居中容器与说明文字
  （各页文案与间距不同，硬编码进组件反而要开一堆参数）；
- `LqButtonLoading(contentColor, size = 16.dp)` —— 按钮内，**不做默认色**：
  按钮底可能是金黄/纯黑/白，写死任何一个都会在某类按钮上看不清；
- `LqLinearProgress(progress, color, trackColor = null, height = 6.dp)` ——
  `trackColor` 传 null 时走 Material 原值，让原来不传 track 的调用点**观感不变**。

档位选择：页内 22 与 28 → **24**（中间档，两处各让一点）；进度条 4 与 6 → **6**（多数派）。

### 三、验证

- 门禁 **1732 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**；
- 真机（小米 14）：文字索引页两条进度条正常铺满、无裁切、无压扁；0 次 FATAL。

### 四、踩坑记录（省下一手时间）

`uiautomator dump` **留了旧文件**：我以为取到的是"搜索全部照片"的 bounds，实际是上一页的，
于是点进了设置页。这正是 `MEMORY.md` 里写过的坑——**先 `screencap` 判态，再信 dump**。
本次是 `rm -f /sdcard/q.xml` 之后重新 dump 才拿到正确坐标。

### 五、下一手

1. **输入框审计**（`TextField` 12 + `OutlinedTextField` 8）：先判断是否同一类语义
   （搜索框 vs 多行输入 vs 内联编辑），再决定合不合并——**不要一刀切**；
2. **图集域状态持有者**（r955 推荐的下一刀，已顺延两轮）。

## r956（2026-12-10 22:2x–22:3x）—— 一致性：统一开关 + 修掉两处触摸区压缩（出货 767）

### 一、用户的要求

「除了模块化，**能共用、能统一的，还是要做到一致**」。所以这一轮先做了一次**一致性审计**，
而不是直接开图集域 —— 审计结果写进 `docs/ARCHITECTURE-BLOCKS.md` §6.5「一致性台账」。

### 二、审计结论（大部分已经统一，只是没人记下来）

| 类别 | 结论 |
|---|---|
| 空态 `EmptyStateView` | ✅ 已统一（r755；`DeckScreenStates.EmptyState` 等只是转发，**不是各自实现**） |
| 顶栏 `LqTopBar` | ✅ 21 处调用，Material3 `TopAppBar` **0 处** |
| 确认框 `LqConfirmDialog` | ✅ 17 处，`AlertDialog` **0 处** |
| 尺寸格式化 `LqSizeFormat` | ✅ 2 处已转发 |
| **开关** | ❌ **4 处各写参数** ⇒ 本轮统一 |
| 加载态 | 🟡 7 处原始指示器，`size(22.dp)` / `size(28.dp)` 两档不一致，**待统一** |

> 我一开始误判「空态有 5 套实现」，实际是 5 个**包装函数**（内部都调 `EmptyStateView`）。
> 教训：查重复要看函数体，不能只看函数名。

### 三、统一开关（`ui/components/LqSwitch.kt`）

改造前的四份写法：

| 位置 | 缩放 | 高度 | 颜色 |
|---|---|---|---|
| `SettingsComponents`（设置行） | 0.85 | — | 金 |
| `SettingsComponents`（另一处） | 0.9 | **24dp** | 金 |
| `AlbumTagManagementScreen` | 0.85 | **20dp** | 金 |
| `PersonalizationScreen` | 0.9 | — | **蓝（有意）** |

**两处 `height` 是真缺陷**：Material 开关的最小触摸区是 48dp，被压成 24dp / 20dp 后手指点偏就没反应。
`:398` 的注释早就写过「`height(20.dp)` 把 48dp 触摸区顶掉了」，结果另两处又各自踩了一次。

`LqSwitch` 的做法：
- **触摸目标锁死 48dp**（`Box(size(48.dp))`）；视觉大小走 `Modifier.scale(0.9f)`（`graphicsLayer`，**不改布局**）；
- **颜色作参数**（默认金、个性化页传蓝）——统一的是尺寸与触摸区，**不是把有意的设计差异抹平**；
- `hapticOnToggle` 把原来只有一处有的触觉反馈变成可选统一项。

### 四、验证

- 门禁 **1732 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**；
- 真机（小米 14）设置页截图：金色开关显示完整、与文字垂直居中、无裁切；
- **客观量取**：两个开关的语义节点 bounds 均为 **130×130 px**，而改造前被 `height(20/24dp)` 压到 60–72px
  ⇒ 触摸区翻倍恢复（截图看不出这个，只有量 bounds 才能证明）。

### 五、下一手

1. **加载态统一**（§6.5 里唯一明确的 🟡）：7 处指示器至少两档尺寸，可仿 `LqSwitch` 建 `LqLoading`
   （圆形 24dp / 线形高度统一），并把「按钮内 loading」保留为特例；
2. **输入框审计**（`TextField` 12 + `OutlinedTextField` 8）：先判断是不是同一类语义，再决定合不合并；
3. **图集域状态持有者**（r955 文档里的推荐下一刀，本轮因一致性优先而顺延）。

## r955（2026-12-10 22:0x–22:2x）—— 架构「搭积木」第一块：索引域抽成状态持有者（出货 766）

### 一、先说我改了三遍的判断（这段对下一手最有价值）

用户问「代码结构还能怎么优化，让功能/UI/控件都像搭积木」。我先给了三个方案，**都被自己的数据否掉了**：

| 我一开始的判断 | 实测后 |
|---|---|
| 「6 套玻璃并存」→ 已在那轮修正 | 1 核心 + 4 包装 + 1 死链 |
| 「把 37 分支 `when` 搬进注册表，MainActivity 降到 ~1500 行」 | **错**。`when` 只有 37 行；真正的大块是 26 个内联 content lambda（1190 行） |
| 「把 26 个 content 搬出去就能瘦身」 | **错**。其中 21 个只有 4–17 行，只是"传参接线"，搬走收益 < 风险 |
| 「业务逻辑抽出来就行」 | **不完整**。`restoreSoftDeleted` 直接读写 `deletedImages` / `allImages` / `deckRestorePush` —— **逻辑与 Compose 状态是同一团** |

**最终结论（有数据支撑）**：`MainActivity` 2705 行里，真正的病根是
**65 个 `remember` + 12 个局部业务函数（约 500–700 行）**。页面层其实已经达标
——`VibrationSoundScreen` 早就是「收参数、发回调、内部零状态」的标准形态。
**缺的是中间那层：状态 + 业务逻辑的家。**

### 二、这一轮做的（第一个样板）

新增 `app/src/main/java/com/tabula/v3/ui/state/FeatureScanController.kt`：

- 从 `MainActivity` 原样搬入（**逻辑逐字未改**）：`featureScan` / `featureVersion` 两个状态、
  `scanMediaFeatures(auto)` 全过程（进度回调 / 日志 / 空池提示 / 并发保护）、冷启动读缓存 meta；
- `MainActivity` 只留三行接线（`remember` 一次 + 两个只读别名），11 处读取点一行未改；
- 三条规矩写进类注释：**只持 applicationContext**（活过 Activity）、**状态 `private set`**、
  **并发保护进类**（原先是"靠调用点自觉"）。

**留在 MainActivity 的**：`featurePoolVersion` / `featureMetaReady` ——
那是跨域的触发条件（照片+视频两段都落地才扫），不属于索引域。

### 三、验证

- 新 `FeatureScanControllerTest` **3 条**（空池给提示 / 初始状态干净 / 状态只读），全绿；
- 门禁 **1732 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**；
- 真机（小米 14）装 766 后冷启动日志：`FeatureAutoScan: cold-start pool=28008 meta=28008@… shouldScan=false`
  ⇒ 搬走后的 `loadCachedMeta()` 正常工作，读到了 28008 项缓存；0 次 FATAL。

### 四、下一手从哪接

**唯一入口：`docs/ARCHITECTURE-BLOCKS.md`**。里面写了：

1. 诊断数据表（哪个文件多大、哪些是真的病根）；
2. 三层目标形状 + **为什么 StateHolder 用普通 `@Stable` class 而不是 ViewModel**（本仓无 DI，迁移成本）；
3. **分域方案**：索引（已做）→ 图集 → 媒体池 → 牌堆会话 → 媒体操作，**按数据风险从低到高**；
4. 「加一个功能 / 加一个页面 / 换一个控件」各自的实操步骤；
5. **五条反例**（一次性全拆 / 先做多模块 / 引入 Hilt / 逻辑进 VM 但状态留 Compose / 为变短搬接线块）。

**推荐下一刀是「图集域」**（`albums` / `selectedAlbumId` / `isAlbumMode` / `refreshAlbumCleanupInfos()`）：
数据风险中低、无删除路径、且它自动刷新那条逻辑（r925 的媒体代数）已有测试基础。

⚠️ **不要碰「媒体操作域」和「牌堆会话域」直到前三个域都稳** —— 那是删除与手感，一改就是数据安全事件。

## r954（2026-12-10 21:5x–22:0x）—— 玻璃「6 套」收口：去死链 + 压掉一层包装（出货 765）

### 一、先纠正一个说法

上一轮我写「6 套玻璃并存」，**不准确**。查完调用链，真实结构是：

```
页面 5 处 ──→ AdaptiveGlass ──→ BackdropLiquidGlassBox ──→ PhysicalLiquidGlassBox   ← 唯一渲染核心（1455 行）
TopBar ────────────────────────────────────────────────→ PhysicalLiquidGlassBox
GlassBottomSheet（2 处）────────────────────────────────→ PhysicalLiquidGlassBox
QuickActionButton ──→ FrostedGlass（磨砂，材质不同）
死链：LiquidGlassCard / Bar / Settings / Sheet / AdaptiveGlassBox ──→ LiquidGlassBox ──→ LiquidGlassBoxV2
```

**6 个文件是真的，实现只有一套。** 所以合并的收益不是"统一 6 个实现"，而是"删掉死代码 + 少一层转参数的包装"。

### 二、删死链（−664 行）

`LiquidGlass.kt` 416 → **168 行**：删 `LiquidGlassConfig` / `LiquidGlassBox` / `LiquidGlassCard` /
`LiquidGlassBar` / `LiquidGlassSettings` / `LiquidGlassSheet` / `AdaptiveGlassBox` / `LiquidGlassColors`
（全部零调用；`AdaptiveGlassBox` 唯一用处是调已经死掉的 `LiquidGlassBox`）。
`LiquidGlassV2.kt` 整个删除（416 行，`LiquidGlassBoxV2` 只被死掉的 `LiquidGlassBox` 用）。

**保留**：三个 `CompositionLocal`、`lqCardColor` / `lqSheetColor` / `sheetSurfaceColor`、
`lqScreenBackground`（16 处）/ `liquidGlassBackdrop`（5 处）/ `settingsScreenBackground`（5 处）。

### 三、压掉一层包装

`AdaptiveGlass` 原本 `→ BackdropLiquidGlassBox → PhysicalLiquidGlassBox`。
把 `toPhysicalConfig()` 内联、`shape` 直接透传，删掉 `BackdropLiquidGlassBox`。

- **行为逐字等价**：`AdaptiveGlass` 的 `shape` 形参非空（默认 16dp 圆角），旧包装里「空则取 config 圆角」那一半永远走不到；
- **`BackdropLiquidGlassConfig` 保留**：3 个页面（`AlbumDialogs` / `AlbumDropTarget` / `FilterDockSheet`）
  仍拿它当参数类型，`toPhysicalConfig()` 也就留在它身上；
- `isBackdropLiquidGlassSupported()` 保留（`AdaptiveGlass` 用它设 `enabled`）。

### 四、验证：像素级零观感

小米 14 上先截 764、再装 765 截同样页面，`ImageChops.difference`：

| 区域 | 差异 |
|---|---|
| 顶栏 4 个玻璃按钮（`TopBar` → 物理玻璃） | **0 像素** |
| 底部 ModeToggle（`AdaptiveGlass` 的真实消费者） | **0 像素** |
| 计数文字行 | **0 像素** |

（顶栏标题与卡片区有差异，原因是两次截图之间牌堆换了照片：11-05 → 12-06，月份标题从 `2026 Nov` 变 `2026 Dec`；
与玻璃无关，已用上面三个"内容无关区域"排除。）

其它：门禁 **1729 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**；
视觉字面量基线 352 → **334**（删文件 + 收紧）；APK 134,784,940 → **134,735,788 B**（−49 KB）；dex 最高仍 208。

### 五、没合并的：`FrostedGlass`

它是**磨砂**（`renderEffect` 模糊 + 噪点）不是折射，`QuickActionButton` 在用且是 `AdaptiveGlass` 关闭玻璃开关时的回退路径。
合并会改观感，**不属于"去重"范畴**。

### 六、踩到的坑（护栏自己抓出来的）

`VisualLiteralBaselineTest` 因为我**在注释里复述了 `RoundedCornerShape(16.dp)`** 而报红（基线 1 → 当前 2）。
这正是项目记忆里的老坑：「源码锚点/护栏用字面量匹配时，注释里别复述那个字面量」。改成"16dp 圆角"的描述后转绿。

## r953（2026-12-10 21:2x–21:3x）—— UI 架构契约层：换界面不再改页面（出货 764）

### 一、要解决的问题

用户 21:19 提出「把 App 架构优化一下，方便后面能随时切换 UI 或者改 UI」。
上一轮（r951→r952）正好是反面教材：整轮重构铺了 **19 个文件**才被否。根因不是审美，是架构：

| 事实 | 数字 |
|---|---|
| 主题层总代码 | 仅 664 行（`LqColor` 175 / `Theme` 288 / `Type` 104 …） |
| 页面里的 `Color(0x…)` | 238 处 |
| 页面里的 `RoundedCornerShape(数字)` | 215 处 |
| `LqColor.xxx(dark)` 是静态函数 | 想换视觉只能改函数体 |
| 并存的玻璃实现 | **6 套** |

### 二、做了什么

**① 设计契约层（`ui/theme/LqDesignSpec.kt`，新 364→现在约 300 行）**

```
页面/构件 → LqTheme.color / shape / type → LocalDesignSpec → LqDesignSpec
                                                             ├ ClassicDesign.Light / .Dark（现行视觉，逐值搬入）
                                                             └ 未来任意 spec（新增 1 个 object + 1 个枚举值）
```

- 20 个语义角色（canvas / surface / well / ink / ink2 / accent / danger …）、5 个圆角档、8 个字号的**可注入实例**；
- `TabulaTheme(designVariant = …)` 是唯一开关 —— 换一个值，所有读 `LqTheme.xxx` 的页面整套跟着换；
- `LqColor` / `LqRadius` / `LqFont` **降级为转发门面**，签名不变 ⇒ 全仓上千处引用自动跟随；
- detekt `CompositionLocalAllowlist` 与 lint `ComposeCompositionLocalUsage` 各加一条白名单/抑制，
  都写明了「主题层注入点是正当用法」。

**② 护栏：视觉字面量只许降不许升**（`VisualLiteralBaselineTest` + `tools/lq_visual_baseline.py`）

- 基线 `docs/visual-literal-baseline.txt`，当前 **352 处 / 67 文件**；
- 新增一处 `Color(0x…)` / `RoundedCornerShape(数字.dp)` 立刻红，报错给出「基线 N → 当前 M」；
- **负向验证做过**：往 `GlassDivider.kt` 加一行 `Color(0xFF123456)`，用例转红并指出该文件；
- 豁免两类（token 的家）：`ui/theme/`、`components/GlassShape.kt`。

**③ 存量收口 109 处（461 → 352），全部零观感**

| 做法 | 数量 | 为什么零观感 |
|---|---|---|
| 圆角**等值**替换（`RoundedCornerShape(12.dp)` → `LqRadius.Tile`） | 56 处 / 31 文件 | 值完全相同，只换成语义名 |
| 图标色归档到 `LqIconTint`（12 色板） | 42 处 / 7 文件 | 逐值搬入，`iconTint = Color(0xFF5E5CE6) // Indigo` 变成 `LqIconTint.Indigo` |
| `DuplicateListScreen` 自造配色收口 | 16 → 4 | 只换等价角色；两档刻意设计的暖灰（`#2C2C2A`/`#888780`）**保留** |
| `if (isDark) White else Black` → `primaryText` | 4 处 | 语义完全等价 |

基线 352 处（≈178 色 + 149 圆角）里，真正该收口的约 **90 处**，其余是独特设计值（非标圆角、
重复清单暖灰、月历区间高亮）。**另有 252 处 `White/Black.copy(alpha)` 是效果叠加，不在基线口径内、也不该动**——
它们表达「在基色上叠一层」，token 化会把设计细节抹平（`ImageCard` 的 0.72 渐变盖就是例子）。
**这是判断而不是偷懒**，写进了 `docs/ARCHITECTURE-UI.md` §4 的四分类口诀。

### 三、验证

- token 护栏 34 条全绿（`LqColorTokenTest` 13 / `LqDesignTokensTest` 4 / `LqColorOnboardingTest` 4 /
  `FontSizeTokenTest` / `FontScalePolicyTest` / `GlassShapeTokenTest` / `SheetSurfaceColorTest`）
  ⇒ 证明转发后取值**逐位未变**；
- 门禁 **1729 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**；
- **真机像素级证明零观感变化**（小米 14 / Android 17 / 1200×2670）：先装 763 截图，再装 764 截同样页面，
  `PIL ImageChops.difference` 结果 ——
  设置页内容区（`y[140,2610]`）差异 **0 像素 / 0.0000%**、包围盒 `None`；
  牌堆页顶栏+标题区 **0**、底部计数+切换器 **0**；唯一差异在卡片区（呼吸动画的截图相位）与状态栏（时钟）。
  ⇒ 56 处圆角等值替换 + 42 处图标色归档 + 配色收口**确实一个像素都没动**。
- 修测试时踩到一类：源码护栏钉**字面量**（`GalleryGridUnifiedTest` 要求文里出现 `RoundedCornerShape(12.dp)`），
  token 化后误红 ⇒ 改成钉「同一档」（接受 `LqRadius.Tile`），并写进注释「否则每次 token 化都要改测试」。

### 四、没做的两件（都有理由）

1. **`designVariant` 未持久化**：参数已通、可测，但设置页还没「外观风格」入口 ——
   现在只有一套风格，放个只有一项的选择器没意义。**加第二套风格时一起做**。
2. **6 套玻璃没合并**：`LiquidGlass` / `V2` / `Physical` / `Backdrop` / `Glassmorphism` / `GlassBottomSheet` 仍并存。
   合并要逐档**真机**比对，而玻璃是观感核心、2026-12-10 已被否过一次 —— **无设备时不该动**。
   `LqMaterial` 已把参数位备好（blurRadius / refractionCenter / edgePeak / ringWidth / falloff / alpha）。

### 五、给下一手

- **改 UI 只读 `docs/ARCHITECTURE-UI.md`**（角色表、加新风格三步、什么不该 token 化）；
- 清零存按 §6 的页面族分批，每批「编译 + 门禁 + 浅深两档截图逐像素比对」；
- 清完跑 `python tools/lq_visual_baseline.py --write` 收紧 —— **不许手改基线**。

## r952（2026-12-10 21:0x–21:1x）—— 回滚 r951 的 Native 风格重构（出货 763，**无代码新增**）

### 一、为什么回滚

用户在 762 上看过后 21:03 反馈：**「今晚改的UI不好看，还是恢复之前吧」**。
这是最终口径 —— 视觉方向由用户拍板，不接受就是回滚，不辩解、不折中留着。

### 二、怎么回滚的

`git revert --no-edit 046a1d81`（保留历史，不用 `reset --hard`）：

- 19 文件 / **−1046 +200**，与 r951 的改动量正好相反；
- 界面全部回到 r950 实现：冷灰画布 `#F2F2F7`、系统蓝 `#007AFF`、
  10/12/22/24 圆角、12dp 圆角顶栏按钮、13sp/字距2 的计数、无氛围底；
- `DESIGN.md`（406 行）与 `ui/theme/NativeDesign.kt`（364 行）**一并删除**；
- `.workbuddy/memory/2026-12-10.md` 与 MEMORY.md 里那节 Native 规则也一并撤销（否则下一手会照它改）。

### 三、回滚是否干净 —— 用三个独立信号交叉验证

| 信号 | r950 | r952（回滚后） | 判断 |
|---|---|---|---|
| 测试 | 1727 / 0 / 8 | **1727 / 0 / 8** | 逐条相同 |
| lint | 0 Error / 225 warning | **0 Error / 225 warning** | 相同 |
| APK 字节 | 134,752,176 | **134,752,172** | 差 4 字节（版本号字符串+zip 对齐），实质相同 |

版本号**故意跳到 763 / 0.62.75**（不复用 762）：762 已经发出去过，内容却是被否掉的那版，
复用会造成"同号不同内容"，装机排查时必踩。

### 四、留给下一手

- **不要再主动提这套风格**（暖白画布 / 琥珀 / 玻璃面板 / figure 数字 / 氛围光）。
  用户没有说"以后可以再试"，只说"恢复之前"。
- 若将来用户明确要求重做，`git show 046a1d81` 可完整捞回（含 `DESIGN.md` 全文与 token 文件），
  但**那时的第一句话应该是"上次这版被否了，先确认要改哪里"**，而不是直接重放。
- 与风格无关的结论仍然有效：r950 的「卡片头部死区」修复未受影响（它是 r950 的提交，不在回滚范围内）。

## r950（2026-12-02 06:4x–06:5x）—— 「第一次划不动」第三次复发：真因是卡片头部死区（出货 761，真机未验）

### 一、先纠正上一轮的结论

用户明确：**760 是他手动装上去的**，装完仍复现。⇒ r949 的「他测的是旧包 757」判断**作废**，
r947（手势进行中进树）与 r948（手指停在照片区）两次解释都只覆盖部分情形，不是全部。

### 二、定点实验找到死区

把 `OcrTextSheet` 单独渲进 Robolectric，**按不同区域**分别做同一次上滑：

| 拖动位置 | 滚动位移 |
|---|---|
| 正文（文字区） | 正常滚（0 → 2227） |
| **标题行（「图里的文字」+「收起」+ 12dp 上内边距 ≈ 60dp）** | **0** |

原因：那一段既不是 `verticalScroll` 的命中区（滚动只挂在正文 `Text` 上），也没有任何点击/拖动消费者
⇒ 纯**死区**。卡片弹出后手指的自然落点就在卡片上缘附近（标题一带），于是「第一次划不动」；
挪到正文再滑才好 —— 症状与用户三次描述完全一致。

### 三、修法（都在 `OcrTextSheet` / 查看器）

1. **整张卡片可拖**：根节点那个"兜底消费"的 `pointerInput` 里，把**未被消费**的垂直位移补进 `scrollState`
   （`dispatchRawDelta`，同步、不 suspend）。正文滚动是更深节点、同一轮 Main pass 先跑并消费，
   所以只在无人消费时补，**不会翻倍**；选词的拖动会被 `SelectionContainer` 消费，也不会被误滚。
2. **下拖门槛 96dp → 32dp**（卡片与照片区两处）：在顶部往下拖一小段就有反应（收起），
   不再出现"拖了半天什么都不发生"。

### 四、验证

- `OcrSheetGestureTest` 扩到 4 条：正文第一次上滑就滚 / 顶部下拖收起 / **标题行上滑也滚** / **标题行下拖收起**。
- **负向验证做过**：把兜底那段临时撤掉，「标题行上滑」实测位移 **0**、用例转红；加回转绿 ⇒ 钉的是真行为。
- 门禁 **1727 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**；出货 `两清-r950-文字卡整块可拖-0.62.73.apk`
  （134,752,176 B，md5 `7af5a0c4…`）。
- ⚠️ **仍未上真机**（S10e 离线，用户手动装）。装 761 后请按这个顺序试：长按 → 松手 → 卡片出现 →
  手指**停在卡片上缘（标题那一带）**直接上滑 → 应立刻滚；同一位置往下拖 → 应收起。

## r949（2026-12-02 06:1x–06:3x）—— 同一 bug 第三次报：曾判为「包没装上」（**结论已被 r950 推翻**，无代码改动）

### 一、事实链

> ⚠️ **本节结论作废**：用户随后明确「760 是他手动装上去的」，装完仍复现。真正的根因见 `## r950`
> （卡片标题行是拖动死区）。本节保留只为记两条仍然有效的东西：**装机要用脚本并回读版本**、
> **adb 模拟不了真长按**。

用户第三次说「第一次下滑划不动，多滑几次才行」。先不猜代码，核对**他手上是哪一版**：

- `docs/HANDOFF.md` 出货包行 + 仓库根目录 APK 时间戳 ⇒ **上一次成功装机是 r945（757）**；
- r946(758) / r947(759) / r948(760) 三版的记录都是「**未装真机 —— S10e 离线**」；
- 也就是说 r947 把 OCR 改成「长按 + 抬手后才弹」、r948 加照片区转发层，**用户一次都没跑过**。

而 **757 的 OCR 是「按下 80ms 就弹」**：卡片在**同一次手势进行中**出现，而这次手势的 hit path 在 DOWN
那一刻就定死了 ⇒ 新挂进来的浮层收不到 down，第一次拖不动；抬手重来才是新 DOWN，才"第二次才行"。
这正是用户描述的现象（也与 r947 当轮的分析一致）。

### 二、这轮做了什么

1. **新增 `tools/lq_install.py`**：一条命令装「仓库根目录最新的 APK」到当前设备，**装完回读 `versionName`**。
   无设备时打印解锁/无线调试的检查顺序。目的就是堵住"包做好了但没装上、还照旧包复测"这个坑。
2. **模拟器路线试过并放弃**（记录以免下一个人重走）：AVD `tdashcam_phone` 能起、App 能装能跑，
   但 `input motomevent` 的 DOWN/UP 会被系统拆成两次独立事件（被判定成轻点），**无法稳定模拟真长按**；
   `input swipe x y x y 900` 同样退化。要复现真长按得走 `sendevent` 或真机。模拟器已 `emu kill`。
3. 文档：文首加「🔴 装机断档」一条，把「757 之后三版未装」写成硬事实。

### 三、下一步（等设备）

- 装 760：`python tools/lq_install.py`（或 `adb install -r -t 两清-r948-…-0.62.72.apk`）；
- 自检哪一版：**长按卡片是"按着就跳出来"（757）还是"抬手才出来"（760）**；
- 760 上验收：长按→抬手→卡片出现→**手指不动直接上滑**应立刻滚；点照片应"收起卡片"而不是退查看器。

## r948（2026-12-01 22:4x–23:0x）—— 复测遗留两条：浮层手势 / 视频月格（出货 760，**真机未验**）

### 一、① 「第一次下滑划不动」 —— r947 的根因只说对了一半

用户装 759 复测仍复现。先做一个能证伪的实验：把 `OcrTextSheet` 单独渲染进 Robolectric，
**落位之后第一次上滑就能滚**（scroll `0 → 2227`）。⇒「浮层在手势进行中进树、hit path 缺 down」
只能解释「刚弹出那一瞬」，不能解释常态。

**常态原因是手指位置**：浮层只占屏幕下部（正文最高 320dp + 头），长按点在照片中部，抬手后手指基本停在原处；
而浮层打开期间照片区的处置手势是关的（r940 防误删）⇒ **那一次滑动没有任何消费者**，就是"划不动"；
手指挪到卡片上才"第二次才行"。

**修法**（`SwipeableViewerOverlay`）：浮层打开时，在**照片区**加一层转发层（层级：照片之上、顶栏/动作胶囊之下、浮层之下）：

- 点一下 = 收起浮层（不退出查看器，标准 sheet 语义；顺带解决"点图直接退出"）；
- 上下拖 = 转发给文字的 `ScrollState`（照片本身没东西可滚，这是最直觉的响应）；
- 在顶部继续下拖过 **96dp** = 收起。

`OcrTextSheet` 同步两件事：滚动状态由外部持有（`scrollState` 形参），以及自己加一条
「到顶下拖 96dp 收起」的 **Initial pass 只观察不消费**判定（正文滚动走 Main pass，不受影响）。

**代价**：浮层打开期间左右翻页暂停（scrim 在 hit path 上挡掉了 pager）。收起即恢复。
**取舍理由**：阅读文字时误翻页比"不能翻"更糟；真要翻页先收起。

### 二、② 「类型=视频」时月格/日格全空

**根因**：`MonthDrillAgg` 只把**非视频**的 URI 当封面（r204 教训：视频 URI 过不了 `BitmapFactory`）。
「类型=视频」时每个桶的 `cover` 恒为 null，而月格/日格只在 `cover != null` 时画图 ⇒ 整片空白。

**修法**：聚合多记一个 `videoCover`（该桶第一条视频，年/月/日三层都记），渲染改成 `DrillCover`：
静态图仍走 Coil；没有静态图但有视频时走 **`VideoPoster`**（MediaMetadataRetriever 首帧 + LRU 缓存，
与牌堆卡/图集卡同一个取帧工具）。混合桶仍优先静态图（解码便宜）。

### 三、验证与产物

- 新增 **6 条**：`OcrSheetGestureTest` 2（第一次上滑就滚 / 到顶下拖收起）、`MonthDrillAggTest` +3
  （纯视频月给 videoCover / 纯视频日给 videoCover / 混合桶静态优先且两样都记）、`ViewerOcrTriggerTest` +1
  （钉「照片区转发层存在且与浮层共用同一份 ScrollState」）。
- 门禁 **1725 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**（`Uri.parse` 用 `toUri()` 收掉了新增的那条 `UseKtx`）。
- 出货 `两清-r948-文字浮层手势与视频月格-0.62.72.apk`（134,752,172 B，md5 `91949fa1…`）。
- ⚠️ **真机仍离线**，两条都没上机。拿到 S10e 后验：① 长按出卡片 → **手指不动**直接上滑 → 文字应立刻滚；
  手指不动往下拖 → 卡片收起；点照片 → 收起但不退出。② 整理范围-时间 → 类型=视频 → 展开年份 → 月格应有缩略图。

## r947（2026-12-01 20:2x–20:4x）—— 用户报的四个 bug（出货 759，**真机未验**）

四条先并行只读排查（三条在查看器/OCR 链、一条在整理范围），拿到行号级证据再动手。

### 一、① 点图误弹「图里的文字」+ ③ 长按后第一次下滑划不动 —— 同一個根因

**根因**：OCR 浮层是**按下 80ms** 就弹的，不是长按。`SwipeableImagePage` 里
`LaunchedEffect(isPressing, isHdr, motionInfo)` 在 `delay(80)` 后直接 `onRequestOcr.invoke()`；
而系统长按判定约 500ms ⇒ 任何稍慢的**轻点**都会命中（用户报的「有概率」来自三件事竞速：
Room 里 OCR 文本异步回来才有回调、翻页把 `ocrText` 重置为 null、双击超时把 `onTap` 推迟 ~300ms）。

③ 是同一处的副作用：浮层在**手势进行中**进树 ⇒ 这次手势的 hit path 在 DOWN 那一刻就定死了，
新挂进来的 `OcrTextSheet` 根 `pointerInput` 与内容区 `verticalScroll` 都收不到 down，
整段手势作废；外层的处置手势又已因 `showOcrSheet=true` 关掉 ⇒ 什么都不发生，「第一次划不动」。
第二次是全新 DOWN、hit path 完整，所以正常。

**修法**（都在 `SwipeableImagePage`）：
- 长按 `onLongPress` 只**武装**标志（优先级仍是 实况 > HDR > 看文字），不弹层；
- `onPress` 在 `tryAwaitRelease()` 之后才 `invoke()` ⇒ 浮层永远在手指全抬起后进树；
- `onRequestOcr` 走 `rememberUpdatedState`（`pointerInput` 的 key 不含它，直接捕获会永远是首帧的 null）；
- 每次按下先清 `wasLongPressing` —— 长按后 Compose 不再回调 `onTap`，旧写法会把这个标志留到下一次点击，
  表现成「长按看完文字，第一次点图没反应」；
- 浮层入场从默认 spring 改 **180ms tween**（落位由 300–500ms 缩到 180ms，抬手后紧接着下滑不会按空）。
- 顺带 `showOcrSheet` 改成 `remember(currentImage?.key)` —— 原来切到另一张**有文字**的图时，
  上一张打开的浮层会跟着带过去（r870 写的「切页自动收起」其实没做到）。

### 二、② 搜索后点开图片，顶部白色「命中片段」卡遮挡照片

**根因**：`PhotoSearchScreen` 在查看器之上无条件叠了一段 `Row`（r690 的命中片段条，`TopCenter` + 56dp，
写了 `background(白 92%)`），没有展开状态、没有关闭入口；而查看器本身早就有长按 → `OcrTextSheet`
看**同一份**文字。两套入口打架，白卡还盖住照片上部。

**处理**：整块删掉，连同只为它服务的链路 —— `ocrTextByKey`（搜索时批量查全库 OCR 全文）、
`PhotoSearchRanking.highlightFragment`、DAO 与仓库的 `textsFor`。要看「为什么命中」就长按。
护栏 `SearchViewerOcrCardTest`：搜索页不许再出现 `highlightFragment` / `ocrTextByKey` / `Alignment.TopCenter`，
且必须继续复用统一查看器。

### 三、④ 整理范围-时间：筛选的时间/类型不联动年份条

**根因**：年份条的数据源只有「已勾选图集」一维 —— `AlbumCleanupScopePage` 里
`remember(selectedAlbumIds, albums, allImages)`；点筛选 chip 时这三个 key 都没变，
而且 `MonthDrilldownPicker` 的签名里根本没有筛选这一维，结构上不可能响应。

**修法**：
- 新增纯函数 `CleanupScopeFilter.applyForPicker`：套「类型 + 绝对时间预设（今天/往年今日/随机一天）」，
  **绝不套已选段（RANGE/periods）** —— 已选段是这一页的选择结果，参与过滤会让
  「选完一个月，其它年/月整片消失，第二段永远加不上」；
- 年份池改 `produceState` + `Dispatchers.Default`（三万条主线程筛会卡）；`nowMillis` 刻意不进 key
  （它是带默认值的形参，每次重组都会重算，进 key 会无限重启后台筛选）；
- 年份条改成 `MonthDrillYears.of(agg.keys, periods.map { it.year })` —— 类型切换把那一年筛空时，
  已选段的选中标记不能凭空消失（与 `FilterDockSheet`「选中项必须保留」同一条规矩）。

**已知副作用（可接受）**：选「今天/往年今日/随机一天」后，可选月份只剩那一天所在的月；
一旦点选某个月，`time` 变 RANGE、池恢复全量（时间预设与已选段本来就互斥）。

### 四、验证与产物

- 新增 **14 条**测试：`CleanupScopeFilterTest` +5（类型 / 今天 / **RANGE 不套** / 零拷贝 / 实况无特征库为空）、
  `MonthDrillYearsTest` 4、`ViewerOcrTriggerTest` 3（钉「按压计时器里不许出现 onRequestOcr」「onPress 先抬手后开」
  「onLongPress 只武装不 invoke」）、`SearchViewerOcrCardTest` 2。
- 门禁 **1719 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**。
- 出货 `两清-r947-四个报障修复-0.62.71.apk`（134,735,788 B，md5 `ccce0141…`）。
- ⚠️ **真机仍离线**（`adb devices` 空、mDNS 无广播），四条都**没上机**。拿到 S10e 后按这个顺序验：
  ① 牌堆点开大图 → 轻点三下（应只切/退，不弹文字）；② 长按 → 抬手 → 文字浮层出现 → **第一次**下滑就能滚动；
  ③ 搜索 → 点开命中图 → 顶部无白卡；④ 整理范围-时间 → 点「时间=今天」「类型=视频」→ 年份条应跟着变。

## r946（2026-12-01 12:0x–12:5x）—— 完成页三枚按钮：图标成列 + 三枚等高（出货 758，**真机未验**）

### 一、先量后改

两条 P2 都属「视觉差几像素」，靠目视争不出结论，所以先用 Robolectric 把真实 `BatchCompletionScreen`
渲进 JVM（`createComposeRule` + `@GraphicsMode(NATIVE)` + `requiredSize(320/411dp)` + 手推时钟绕开无限呼吸动画），
读 `boundsInRoot` 拿真实 px：

| 场景 | 修复前 | 修复后 |
|---|---|---|
| 英文 411dp / 1.0（三条文案不等宽） | 文字左边缘 **505 / 520 / 497**，图标跟着散 | 全部 **497**（成列），最长那条位置不变 |
| 英文 320dp / 2.0（最长那条折行） | 第三枚被顶出视口，两枚可见的 132px、第三枚 >132px | 三枚 **260px 等高**，折行文字不被裁 |
| 中文 411dp / 1.0（三条等长） | 文字左边缘 565 / 565 / 565，按钮 132px（44dp） | **一模一样**（逐像素未变） |

### 二、改法（两处，都在构件层）

1. **`LqButton` 新增 `contentBandWidth: Dp? = null`**：传了就把「图标 + 8dp + 文字」整组放进一个固定
   宽度的带里并 `Arrangement.Start`；不传保持 `wrap content + Center` —— **其余调用点像素一字不变**。
2. **`BatchCompletionScreen.rememberCompletionButtonBand`**：按最长标签的单行实测宽度算带
   （28dp 图标槽 + 文字，并按「页宽 − 页面内边距 − 构件 40dp」封顶），再把带内文字按 2 行实测的
   最大高度作为三枚共同的 `heightIn(min = …)`。

量的样式必须与画的一致，所以 `LqButton` 里那枚 `Text` 的样式抽成 `lqButtonTextStyle()`，
测量侧再过一层 `LocalTextStyle.current.merge(...)`（`Text` 内部正是这么合并的）。

**loading 文案不参与定带宽**：`正在分析相似照片…` 只是过渡态，放进去会让另两枚在加载时整体推位。

### 三、为什么不用另外三种写法

- 「图标定宽槽 + 文字居中」→ 文字中心仍随长度变，还是不成列；
- 在调用点给每枚按钮加一个伪列 Spacer → 拿不到 `LqButton` 内部的图标位置，只能从「整组多宽」下手；
- `Column` 里用 `IntrinsicSize.Max` 拉齐高度 → Column 不支持跨兄弟取最大高度，只能自己量。

### 四、护栏与负向验证

新增 `BatchCompletionActionsGeometryTest`（中文，1.0 仍整组居中 + 三枚同宽等高）与
`BatchCompletionActionsGeometryEnglishTest`（英文 1.0 成列；320dp/2.0 折行后等高且不裁字），共 4 条。

**负向验证做过**：把 `LqButton` 的 Row 临时改回「整组居中」，英文两条立刻红
（`expected:<505.0> but was:<520.0>` / `expected:<245.0> but was:<270.0>`），改回后转绿 —— 护栏不是空转。

另用 decorView 离屏渲染出 411dp/1.0 与 320dp/2.0 两张图目视确认：文字完整、无重叠、图标成列。

### 五、没做的

- **真机没验**：S10e 本轮全程离线（`adb devices` 空、mDNS 无广播）。完成页要「删/归类照片」才到得了，
  不能拿用户照片去凑，所以这条只能等设备回来再走一遍（装 758 → 牌堆整理完 → 看三枚按钮）。
- 剩余 lint **225** 条未动（169 条是 `PluralsCandidate` 的 i18n 债）。

门禁 **1705 / 0 / 8** + detekt **0** + lint **0 Error / 225 warning**。

## r945（2026-12-01 07:5x–08:1x）—— 死代码二批 + lint 清理 + 详情抽屉横屏归零修复（出货 757）

### 一、并行三路

| 路 | 产出 |
|---|---|
| 只读复核：9 个「疑似在用」的符号 | 全部确认零引用（`isCacheStale` 的 KDoc 是过期注释：真实自动刷新是 `autoScanForBacklogIfNeeded` 的间隔节流，不是看缓存年龄） |
| 只读复核：232 条 lint warning | 挑出 9 条零行为风险的（State 装箱 ×3、KTX 扩展 ×4、`ClickableViewAccessibility` ×1），其余 223 条逐条给了「为什么不动」 |
| 只读复核：两个 P2 布局疑点 | `AlbumPickerDialog` 的 `getBottom()` 在 fit 窗口里恒为 0 ⇒ **不是缺陷**；`ViewerInfoSheetHeight=380dp` 在横屏视频全屏下**会把画面挤成 0** ⇒ 真缺陷 |

### 二、代码改动（15 文件 / +36 −158）

**① 死代码二批（-144 行）**：`AlbumCleanupEngine` 6 个访问器（`getGroupIdForIndex` / `isLastInGroup` / `getState` /
`getCurrentAlbumId` / `getCleanupProgress` / 单数 `markGroupProcessed`）、`NasSyncViewModel.isCacheStale`、
`LocalIndexRunner.poke`、`CardPlaceResolver.probeRecentPhotos` + `recentImageUris`、`RoomMediaFeatureStore.nasVerdictCount`。
**手工逐段删**（上一轮脚本在同类文件上吞过活函数）；`analyzeAlbum` / `markGroupsProcessed` / `lookup` 均完好。

**② lint 清理（232 → 225）**：State 装箱 3 处（`mutableIntStateOf` / `mutableLongStateOf` / `mutableFloatStateOf`）、
`Uri.parse`→`toUri()` 4 处、`prefs.edit {}` 2 处、`Bitmap.scale(filter=false)`（**显式 false**，默认 true 会改画质）、
`VideoRenderSurface.onTouchEvent` 加 `@SuppressLint("ClickableViewAccessibility")`（该类刻意不消费触摸，补 `performClick` 反而会让牌堆滑不动）。

**③ 详情抽屉横屏归零（真缺陷修复）**：新增纯函数 `ViewerInfoSheetReserve.of(viewport)`，
取「`ViewerInfoSheetHeight` 380dp」与「视口 ×45%」的较小值，两处 `sheetHeight` 改用它。
- 竖屏 891dp：`891×0.45≈401 > 380` ⇒ 仍让 380dp，**与修复前逐 dp 相同**；
- 横屏 411dp：降到 185dp，画面还剩 `411−185−52(控制条) = 174dp`（修复前是 0，视频整块消失）。

### 三、验证

- 门禁 **1701 / 0 / 8**（+4 条 `ViewerInfoSheetReserveTest`）+ detekt **0** + lint **0 Error / 225 warning**。
- S10e 装 757：启动正常；打开查看器 →「详情」→ 竖屏抽屉铺满、照片在抽屉上方正常显示（与 698 的行为一致）。
- **横屏画面未实拍**：该路径要「视频全屏 + 旋转 + 点详情」，本轮用纯函数单测覆盖（411dp → 185dp、剩余 > 0），
  真实观感留给下一手验；竖屏档已实拍确认无回归。

### 四、还没做

1. **完成页三按钮**（P2 两条合并）：方案已在 r944 §一 给出（共享内容带 + 20dp 图标槽 + 统一 `heightIn`），
   需要 1.0 与 320dp/2.0 两档实拍；本轮没有可安全到达完成页的设备路径（会动用户照片）。
2. **抽屉随内容实测高度**：要加两处回调 + 动画，属独立一轮；现在只是把「横屏归零」这条硬缺陷堵上。
3. 剩余 223 条 lint warning：`PluralsCandidate` 169 条是 i18n 债（英文单复数选错就是用户可见回归），
   其余是依赖升级 / 签名变更 / 误报，均不适合混进「零行为」批次。

## r944（2026-12-01 07:0x–07:4x）—— 死代码清理 960 行 + TODO 过期条目校正（出货 756）

### 一、四路只读排查（并行，互不抢 Gradle）

| 路 | 结论 |
|---|---|
| 归类后「撤销」不回滚计数（P2） | **不是缺陷，是测量伪影**：计数是派生值 `currentBatch.size - currentIndex`，撤销分支会插回卡片并回退 index（`DeckScreen.kt:1965-1991`），两条路径都必然 +1；r938 真机 1.6s 内点撤销是通的。**下次必须 tap 与 `uiautomator dump` 同一条命令、间隔 <1.5s**，别用 `screencap` |
| 完成页三按钮图标「成列」/ 2.0 高度不齐（P2） | 真因：`LqButton` 里是「图标+文字整组居中」，**根本没有图标列**，对齐只是三枚中文等长的巧合。修法已出（共享内容带 + 20dp 图标槽，1.0 像素零变化），**本轮没做**（要真机看 1.0/2.0 两档） |
| 死代码清单复核 | r922 文档的 54 个符号**全部还在**，实测可删 52 个（两个 Room `@TypeConverter` 不能删），总计 ~1078 行 |
| TODO P2 过期核查 | 1 条已被 r943 修掉、4 条描述过时（详见 `docs/TODO.md` 本轮改动） |

### 二、死代码清理（本轮主体）

按 `docs/DEADCODE-AUDIT-r922.md` A′ 档执行：**删 50 个零引用公共 API + 9 个附随孤儿 = 960 行 / 13 文件**。

- 大头：`LocalImageRepository` 旧查询族 248 行（`getAllImagesExcludingTabulaAlbums` / `queryImagesWithBundle` 等，
  活路径是 `loadAllData`）、`SystemAlbumSyncManager` 旧同步链路 256 行、`AlbumManager` 旧查询 118 行、
  `ImageHashCache` 单条 API 108 行、`AppPreferences` 旧冷却口径 83 行。
- 顺带清掉两个空 `companion object` / `CacheStats` 与一个只被已删函数调用的私有函数（detekt 抓出来的）。
- `docs/i18n-baseline.txt` 的 `FileOperationManager.kt` 从 6 收紧到 4（`I18nBaselineTest` 要求精确相等）。

**两个必须记住的坑（已写进 `DEADCODE-AUDIT-r922.md` 末尾）**：

1. 自动脚本按「符号名 + 花括号配平」删，**会吞掉相邻活函数** —— 本轮在 `AlbumCleanupEngine.kt`（多删 88 行）与
   `RoomMediaFeatureStore.kt`（把 `lookup` 带走）各撞一次，两个文件整块 `git checkout --` 回滚。编译是唯一裁判。
2. 删完要清副产品：空 `companion object`（`EmptyClassBlock`）、只被删函数调用的私有函数（`UnusedPrivateMember`）。

**没删的 12 个（有理由）**：两个 Room `@TypeConverter`（删了 kapt 直接失败）、`AlbumCleanupEngine` 5 个（脚本误删后整文件回滚，
本轮不动）、`probeRecentPhotos` / `poke` / `isCacheStale` / `nasVerdictCount`（调试预留或注释声称在用，需先确认）。

### 三、验证

- 门禁 **1697 / 0 / 8** + detekt **0** + lint **0 Error**（1697 与 r943 同数：没有测试引用被删符号）。
- S10e 装 756：启动正常、牌堆渲染正常、左滑 5→4 张待整理、右滑回 5，logcat 无 `FATAL EXCEPTION`。
- APK 134,752,172 B（-49 KB），dex 最高仍 207 `NasDeckScreenKt`。

### 四、留给下一手的两件事

1. **完成页按钮**（P2 两条合并）：按上文修法做「共享内容带 + 20dp 图标槽 + 统一 `heightIn(min)`」，
   必须真机看 1.0（应逐像素不变）与 320dp/2.0（三枚等高、不折行）两档。
2. `AlbumCleanupEngine` 的 5 个死方法与 `isCacheStale`（KDoc 说 UI 在用、实际零调用，可能是漏接线）——
   确认后一并处理。

## r943（2026-12-01 00:0x）—— NAS 卡元数据同口径 + 完成页会话小结随还原/撤销回刷（出货 755）

用户要求「把 NAS 卡那处同病一起收掉，以及其他 bug 一并处理，然后梳理完善交接文档」。两路并行改，我在等待验证的同时
重写了文首「接手第一件事」（从 r765 的旧清单换成可执行的基线/设备/门禁/出货四步）。

### 一、A：NAS 卡元数据同病（P1-15）

`NasDeckCard.kt:221` 的 `line1` 仍是 `LqFont.Body` 单行；约束链与本机卡完全一致（容器 24dp×2 → 0.85 宽比 →
文字内 14dp×2 ⇒ 320dp 下可用文本宽 203.2dp，而 `2026-11-25 21:03` 按 15sp×2.0 约需 202dp）。
改法与 `ImageCard.kt` **逐字符相同**：`(LqFont.Body.value / fontScale).coerceIn(Micro, Body).sp`；
1.0 档 `15/1.0` 夹回 15sp（逐位不变）；第二行是 `Micro` 下限，套同一公式输出不变 ⇒ **没改**。

### 二、B：完成页「本次整理」小结不随还原/撤销回刷（P1-14）

**语义**：r844 口「还原 = 回到还没整理过的状态」+ 牌堆撤销本来就 `markedCount - 1` ⇒ 小结只该记「真的在回收站里」的。

**改法**：
- 新增纯函数 `ui/screens/DeckSessionSummary.afterRestore(...)`：取「本会话删过的 key」∩「本次还原的」，
  减 `count` / `bytes`（夹 ≥0）并把命中 key 移除 ⇒ 重放幂等；
- `DeckLocalState.recycledKeys: Set<String>`：上滑删除时加 key、牌堆撤销时减 key、**12 处开新批的清零点同步清空**；
- `DeckScreen` 的 `LaunchedEffect(restorePush)` 先回写三值、再走 r939 的补牌；
- **补一个既有漏记**：撤销删除时原来只减 `markedCount`、不减 `markedBytes`（会「0 张删除 + 已移入回收站 X KB」），
  现在两者都减。
- 护栏 `DeckSessionSummaryTest` 8 条（含 2 条接线不变量）。

### 三、验证（模拟器 755 / 411dp，四个用例全 PASS）

| 用例 | 操作 | 结果 |
|---|---|---|
| A1 还原后进完成页 | 删 1 张（63.06 KB）→ 提交 → 回收站 `12→13` → 还原 → 牌堆回 `15 left` → 走完 | 完成页 **`15 photos / 0 deleted`**，**无**「Moved to Recycle Bin」行 |
| B 撤销后进完成页 | 上滑删 1 + 0.8s 内置「撤销」→ 走完 | 完成页 **`15 / 0`**、无字节行（证明 `markedBytes` 也回退了） |
| A2 不误减 | 删 X(90.79KB) → 还原 → 再删 Y(179.08KB) 不撤销 → 走完 | 完成页 **`14 photos / 1 deleted` + `Moved to Recycle Bin 179.08 KB`**（只算 Y） |
| 幂等 | 同一张「删→还原」两轮 | 完成页 **`15 / 0`**、无字节行，不累计 |
| crash | — | 空 |

> 语义提醒：完成页「N 张照片」是**保留数**（`totalReviewed = currentBatch.size`），删除项已从批次移除，
> 所以 A2 显示 14 而组总数仍是 15（保留 + 删除 = 组总数）。判读时别看错。

### 四、门禁与出货

- GATE：**1697 / 0 失败 / 8 skipped** + detekt **0** + lint **0 Error / 233 warning**，7m33s，`.shots/gate943.log`。
- 出货：`两清-r943-NAS元数据与会话小结-0.62.67.apk`，134,801,324 B，
  md5 `a5a70b513d585a6fe8c79d2376c175c3`，`755 / 0.62.67-liangqing`，dex 19 / 最高 207 / `PASS (<255)`。

## r942（2026-11-30 22:5x）—— 大字号两处：完成页紧凑版式 + 卡片元数据不截断（出货 754，模拟器三档验）

用户对 r941 结尾两条待拍板都拍「执行」，本轮各一路并行改，出包后在模拟器上按 411dp/1.0、320dp/1.5、
320dp/2.0 三档逐条核对（320dp 用 `wm density 540` 模拟，避免在只有 5 张照片的真机上走完成页）。

### 一、A：完成页在大字号下切紧凑版式（`BatchCompletionScreen.kt`）

触发：`LocalDensity.fontScale >= 1.75f || maxHeight < 560.dp`（用 `BoxWithConstraints` 的可用高度，不写死机型）。
压缩 8 项、合计 ≈112dp：logo 140→96、标题后 24→12、页面上下 32→20、卡内 24→20 / 16→12、卡后 32→20、
按钮间 12→10 ×2、字节行 12→8。**1.0 / 1.5 取的全是原值 ⇒ 像素不变**；`verticalScroll + heightIn(min=maxHeight)`
+ 底部 `deckToggleClearance()` 的兜底结构保留。

### 二、B：卡片元数据第一行不再截断（`ImageCard.kt`）

根因是**横向物理宽度**不够：320dp 屏 → 卡宽 231.2dp → 文本宽 203.2dp，而 15sp×2.0 的
`2026-11-25 21:03` ≈202dp，正好卡在边界，多几个 dp 就变 `2026-11-25 2…`。
改法：该行字号 = `(LqFont.Body / fontScale).coerceIn(Micro, Body)` —— 2.0 档落到 12sp×2.0≈24dp/em（整行 ≈148dp，
留 25% 余量），仍比 1.0 的 15sp 大 47%；**1.0 时 `15/1.0=15f` 夹回 15sp，`TextUnit` 逐位相同 ⇒ 绘制零变化**。
没改 `rememberItemMetadataLines` 的文案格式。

### 三、验证（模拟器 754）

| 档位 | 结果 |
|---|---|
| 411dp / 1.0 | 元数据行与修复前同框（`[172,1581][493,1628]`）；完成页按钮底 1799 / 胶囊顶 2148 = **133dp**（与 r941 一致） |
| 320dp / 1.5 | 元数据完整；完成页按钮底 2034 / 胶囊顶 2048 = **4.1dp**（与 r941 一致，**未进紧凑**、无跳变） |
| 320dp / 2.0 | **进紧凑**：logo 96dp 档；三枚按钮底依次 1506 / 1689 / **1969** vs 胶囊顶 **2024** ⇒ 余 **16.3dp 不重叠**；内容恰好放进视口（无需滚动）；元数据行宽 183dp、**无 `…`**；行 2 `Camera · 5.57 KB` 正常 |
| crash / 还原 | crash 空；density 回 420、font_scale 回 1.0 |

### 四、门禁与出货

- GATE：**1689 / 0 失败 / 8 skipped** + detekt **0** + lint **0 Error / 233 warning**，6m15s，`.shots/gate942.log`。
- 出货：`两清-r942-大字号完成页与卡片元数据-0.62.66.apk`，134,801,324 B，
  md5 `be52f7e7d8af8dbea954ee1fcfd9d4a0`，`754 / 0.62.66-liangqing`，dex 19 / 最高 207 / `PASS (<255)`。

### 五、新观察（只记录）

- **320dp/2.0 下「回到图库」折成两行**（按钮容器 253px，另两枚 162px）：文字完整但三枚高度不齐。
  要齐得在 2.0 档统一允许多行，属版式取舍。
- 320dp/2.0「1 left to sort」底 1995 距胶囊顶 2024 仅 **8.6dp**（不重叠但偏挤）。
- 同类未修：`showCardLocation` 打开时元数据行会追加 `· 地名`（默认关）、NAS 卡 `NasDeckCard.kt:213` 同样
  `LqFont.Body` 单行 —— 2.0 下仍会省略，需要时按同一手法补。

## r941（2026-11-30 22:1x）—— 完成页也常显底部胶囊（出货 753，模拟器验）

r940 结尾留了个待拍板项：「卡片模式完成页要不要也显示胶囊」。用户拍板**要一直在**，本轮只做这一件事。

### 一、改法

1. `DeckScreen` 的切换器 `visible` 里**删掉 `deckState != COMPLETED` 那一条**（r676 的「完成页收起」作废）；
   NAS 清理完成页（`isNasCleanupMode && nasBatchDone`）仍是独立版式，继续收起。
2. `BatchCompletionScreen` 内容改为「**够高居中、不够可滚动**」：
   - 根 `Box` → `BoxWithConstraints`；
   - 内容 `Column` 用 `verticalScroll(...).heightIn(min = maxHeight)`（不足一屏仍居中、超出可滚）；
   - `padding` 底部加 `LqResponsive.deckToggleClearance()`，给胶囊让位。
   ⚠️ 必须两者都做：只加 padding 会把 320dp + 大字号下的内容顶出屏幕（原来的居中是**不滚动**的）。

### 二、验证（模拟器 753；真机同步装了 753 但没跑完成页，避免把 5 张照片全标记为已看）

| 场景 | 结果 |
|---|---|
| 411dp / 1.0 | 完成页胶囊存在（`Cards [330,2148][540,2274]`）；「Back to Library」底边 1799 vs 胶囊顶 2148，间距 **133dp**；内容一屏放得下、不滚动 |
| **320dp（density 540）/ 1.5** | 三按钮全可见、不裁字；按钮底 2034 vs 胶囊顶 2048，间距 **4dp（很紧但不重叠）**；`scrollable=true`，上滑只动内容、胶囊 Y 恒 2048–2224 |
| **320dp / 2.0** | **可用但必须滚动**：静止态第三个按钮下缘 1938–2191 与胶囊 2024 **相交 167px**（胶囊压住「Library」第二行）；上滑后按钮 1728–1981、间距 43px、完整可读 |
| 图库 ↔ 卡片 | 点「回到图库」胶囊仍在；点「卡片」回完成页胶囊仍在（两轮一致） |
| crash / 还原 | crash 空；`wm density` 回 420、`font_scale` 回 1.0 并冷启确认 |

### 三、门禁与出货

- GATE：**1689 / 0 失败 / 8 skipped** + detekt **0** + lint **0 Error / 233 warning**，8m15s，`.shots/gate941.log`。
- 出货：`两清-r941-完成页常显胶囊-0.62.65.apk`，134,801,324 B，md5 `0b3fb61da75eeddd97ffabedc911b0bb`，
  `753 / 0.62.65-liangqing`，dex 19 / 最高 207 / `PASS (<255)`。

### 四、没验到的 / 新观察

- **真机没跑完成页**：那台只有 5 张用户照片，走到完成页要全部标记「已看」。320dp 场景改用模拟器调 density 验。
- **字号 2.0 是「必须滚动」而不是「不重叠」**：内容高于一屏时，静止态底部按钮会落在胶囊下面。要彻底消除
  只能在 2.0 档压缩纵向间距（另一套版式），**未做、待拍板**。
- 顺带看到：**字号 2.0 档首页卡片日期被截断**（`2026-11-25 2…`），既有行为，已记 TODO P2。

## r940（2026-11-30 21:5x）—— 用户报的四处缺陷（出货 752，真机 + 模拟器验）

用户在主力机（最新版）上一次性报了四处，三件 UI/排版、一件危险手势。三路并行改（不同文件），出包后分两台设备验。

### 一、① 关于页「简介 ↔ 隐私与联网」贴在一起

`LqDocPage` 本身**不带** `verticalArrangement`，卡距全靠内容里手写 `Spacer`；r715/r716 把「简介 + 衍生署名」
合并成一张卡时，把这两张卡之间的 `Spacer(16.dp)` 一并删掉了（`git show 5126404e` 可见删行，注释也退到了行首）。
同文件其余卡距全是 16dp ⇒ 按同一值补回。

**真机实测（S10e，density 540）**：简介↔隐私 **54px = 16.0dp**、隐私↔联系作者 **54px = 16.0dp**，深浅两个主题一致。
（顺带纠正：关于页实际只有 3 张卡，没有「诊断」那张。）

### 二、②「图里的文字」浮层滑动会误删照片（P1-11，危险）

根因：`OcrTextSheet` 只是画在照片上的普通 `Column`（零消费），而查看器的上滑删除 / 下滑归类注册在根部且走
`PointerEventPass.Initial`（祖先先跑）⇒ 在文字上滑动被逐帧累计，过半阈值就处置。r480 给「详情抽屉」修过同款，
OCR 浮层是 r870 才加的，没接上闸门。

修法（两层，阈值/位移/手感一行未动）：
1. 闸门抽成纯函数 `ViewerSwipePolicy.verticalGestureEnabled(ready, zoom, disposing, overlaySheetOpen, hasAction)`，
   overlay 传 `overlaySheetOpen = infoExpanded || showOcrSheet`，循环内也实时判；
2. `OcrTextSheet` 根节点自己消费指针（`awaitEachGesture`，放在 `padding` **之前**让命中区含留白）。

**真机实测**：文字区上滑 260px、下滑 260px ⇒ 照片全部幸存（`1 / 5`、无回执、未退回牌堆）；点空白不退出查看器、
点「收起」正常；关掉浮层后「上滑 360px 再拖回原位松手」卡片回位、无误处置。护栏 `ViewerSwipePolicyTest` +1 条。
**残余风险**：浮层展开时两指捏合仍可能缩放下层照片（不破坏数据，未改）。

### 三、③ 完成页：图标不统一 / 字节文案压标题 / 胶囊消失（P1-13）

- **图标**：原来只有「查看标记」有图标。现在三枚统一「20dp / Outlined 族 / `LqButton` 自带 8dp 间距」
  （Autorenew / Visibility / PhotoLibrary），并给三枚开 `flexibleHeight`（英文 + 1.5 字号在 320dp 不裁字）。
- **字节文案**：那行「已移入回收站 XX MB」原来是统计卡 `Box` 的第二个子项，而 `Box` 默认 `TopStart`
  ⇒ **一直叠在「本次整理」标题上**（这才是「位置不好看」的真相）。现在移到卡片正下方、居中一行注释
  （12dp 贴卡 / 32dp 离按钮），卡内仍是「标题 + 两列数字」。
- **胶囊消失**：切换器 `visible` 里写了「完成页就收起」（r676），而「回到图库」只把 `isAlbumMode=true`、
  `deckState` 仍是 `COMPLETED` ⇒ 图库页跟着没了。改成 `p.isAlbumMode || deckState != COMPLETED`。

**模拟器实测**：三枚按钮图标左边缘同列（文字左边界 x=497，1.5 档 456）；字节行 `[84,1424][996,1487]` 居中、
距卡片 12dp、距按钮 32dp、与「本次整理」不重叠；回到图库后胶囊节点存在（`卡片 [395,2179][476,2242]`），
卡片↔图库来回两轮一致；1.5 字号三按钮单行不裁字；crash 空。

### 四、门禁与出货

- GATE `--rerun-tasks`：`testDebugUnitTest` **1689 / 0 失败 / 0 error / 8 skipped**（+1 条新护栏）+ detekt **0**
  + lint **0 Error / 233 warning**，6m11s，日志 `.shots/gate940.log`。
- 出货：`两清-r940-四处用户报障-0.62.64.apk`，**134,801,324 B**，md5 `16c6786f88ce5526249a0c806bea6d91`，
  `752 / 0.62.64-liangqing`，dex 19 / 最高 207 / `PASS (<255)`。

### 五、没验到的 / 新观察

- **完成页「再来一组」的 loading 态没抓到**：点下去一帧内就切到新批次，4 帧截图全是新牌堆。
- **图标成列依赖标签等长**：现在三枚中文都是 4 字所以完全对齐；换语言或文案变长后图标左边缘会浮动
  （「图标 + 文字整组居中」的必然结果，不算缺陷）。
- **卡片模式的完成页仍整体隐藏胶囊**（r940 只保证图集模式无条件显示）⇒ 从图库点「卡片」回完成页后，
  想再回图库只能点「回到图库」按钮。行为一致但不是视觉一致，属设计取舍，**要改需拍板**。
- **回图库瞬间会弹「删除原位置的照片」对话框**（既有行为），会把胶囊压暗一瞬，非本轮引入。
- **模拟器 `screencap` 卡在旧帧**：`--hint-for-seamless` 也可能返回同几张旧帧、`screenrecord` 全黑，
  `gfxinfo` 50 百分位 550ms；`adb reboot` 后恢复。判态前先确认画面在变，否则会误判「界面没变化」。

## r939（2026-11-30 20:5x）—— 修「回收站还原后牌堆计数不重算」（出货 751，真机 + 模拟器双路验）

### 一、这轮做了什么

**P1-10**（r938 真机首次撞到的缺陷）：牌堆 5 张 → 上滑删除一张（回收站 8→9）→ 回收站「还原」→ 回收站回 8、
文件也在原路径，但**同一会话牌堆仍显示 4**，冷启动才回 5。

根因两层：

1. 「N 张待整理」只读会话批次 —— `DeckContent.kt:86` `DeckProgress.remaining(images.size, currentIndex)`，`images` 就是
   `local.currentBatch`；批次只在**初始为空**时生成（`DeckScreen.kt:793`），建好后 `needsInitialBatch=false`，
   之后只有「换轮次 / 换范围 / 再来一组」才重建。
2. 还原路径够不到它 —— `MainActivity.restoreSoftDeleted`（`:994`）只复原 `deletedImages` / `allImages` / `imagesForSorting`；
   而回收站页打开时牌堆只是 `PredictiveBackContainer` 的**背景层、仍在组合里**（状态不丢）⇒ 回到牌堆还是旧批次。

**这确实是缺陷，不是设计**：r844 注释写明「还原 = 回到还没整理过的状态，否则用户在牌堆里再也看不到它」，
牌堆会话内的「撤销」也会把卡插回批次；缺的只是跨屏这一条。

### 二、修法（3 文件，无新全局事件总线）

- `DeckArgs.kt`：新增 `data class DeckRestorePush(seq, images)`，挂到 `DeckFeatureArgs.restorePush`
  （**不新增 `DeckScreen` 形参**，避开 ART 255 寄存器红线）。`seq` 必须有：同一张删了又还时内容相等，
  只按 list 做 key 的 `LaunchedEffect` 不会重跑。
- `MainActivity.kt`：`restoreSoftDeleted` 里 `stillThere` 非空时推一次（`seq+1`，`deletedAt` 清 0）。
- `DeckScreen.kt`：新 `LaunchedEffect(restorePush)` —— 跳过图集专清；批次为空或非 `BROWSING` 时不动
  （「再来一组」会从已更新的池子里取）；只把批次里没有的补到末尾（**幂等**，兼容「还原后立刻撤销」已插过的路径）；
  **不重扫 MediaStore、不重新取批次**。

### 三、验证（真机 S10e 751 + 模拟器 751；主用例**都不冷启动**）

**真机 S10e（5 张照片，全程不 force-stop）**：

| 步骤 | 结果 |
|---|---|
| 小幅上滑（阈值内） | 回弹、计数 5 不变 |
| 上滑删除 → 等提交 | 4 张待整理；回收站 8 → 9 项（`b2.png`） |
| 回收站还原 → 返回键回牌堆 | **5 张（不是 4）**；被还原那张排在本批**第 5/5**（末尾） |
| 边界 A：再删再还原 | 仍 5，**没有变 6**（幂等）；牌堆 UI 无「撤销上一张」入口，该子项注明跳过 |
| 边界 B：完成页后还原 | **跳过**（需额外删一张才有时可还原项，守 5 张红线）；旁证「再来一组」能正常回 5 张 |
| 收尾 | 牌堆 / 回收站 / Camera / Screenshots 与基线逐项一致；crash 空 |

**模拟器 `tdashcam_phone`**：

| 锚点 | 结果 |
|---|---|
| 主用例（切牌） | 删 → `15→14`、回收站 `10→11`；还原后**不冷启动**回 `16`（该轮基数 16） |
| **连续三次**删→还原 | 三次都当场回 N（`seq` 每次重新触发）；同一张删了又还也能补回 |
| 边界：还原后左滑 15 次 | 走到 `16 of 16`，末位正是最后一次还原的那张；**每张只出现 1 次**，计数 16 不是 17 |
| 摸牌样式 | 发牌 / 收牌 / 归类 + 回执 / 删除 + 回收站还原全通，还原后计数同样当场补回；已切回流转模式 |
| crash | 空 |

### 四、门禁与出货

- GATE `--rerun-tasks`：`testDebugUnitTest` **1688 / 0 失败 / 0 error / 8 skipped** + detekt **0**
  + lint **0 Error / 233 warning**，5m46s，日志 `.shots/gate939.log`。
- 出货：`两清-r939-还原补回牌堆批次-0.62.63.apk`，**134,784,940 B**，md5 `df4dd5db4250a57d775d3788070f6203`，
  `751 / 0.62.63-liangqing`，dex 19 / 最高 207 / `PASS (<255)`。
- 同轮的**只读**工作（不改代码）：① 台账过期指路清理 14 处（`lq_ship.py` 其实早支持 `--release`、mlkit 的
  `maps` 判据已废、多处行数/行号过期、`@Immutable` 那条 r771 就已落地）；② r938 独立复核（等价、0 处修正）。

### 五、没验到的 / 新观察

- **边界 B（完成页后还原）没跑**：完成页没有回收站入口，要验得先多删一张。
- **真机数很少（5 张）**，连续多次删→还原只在模拟器上做过三轮。
- **测试环境坑（重要）**：默认 `screencap` 会返回**陈旧帧**（几分钟前的画面），要实时帧得
  `screencap -p --hint-for-seamless`；回收站页截图始终白屏，只能靠 `uiautomator dump` 取证。
- **新观察 1：归类后的「撤销」不回滚牌堆计数**（模拟器两种样式各一次）：点 Undo 后回执消失，但计数
  （摸牌 12→12 / 流转 14→14）不动。**单次样本、与 r939 同类但不是它引入**，是否算缺陷要先定产品口径
  （撤销归类后这张该不该回到「待整理」）。
- **新观察 2：中途按 HOME 再回 App，牌堆批次会被新池子重建**（15→16 且换到上个月）⇒ 会话批次丢失。
  回归时**别中途离开 App**；这条要不要收口另议。
- **新观察 3：完成页「本次整理」小结算不随中途还原回刷**（真机看到「1 张删除 · 已移入回收站 171.35KB」）。

## r938（2026-11-30 20:3x）—— DRAW 摸牌路径收口 + 大字号折行修复（出货 750，双路验）

用户一次选了四件事（收口 DRAW / 修大字号 / 真机跑完整归类删除 / 出盘点），前两件动代码、后两件只验证。
三件事并行推进：DRAW 收口 + 大字号修复同时改（不同文件），真机验证用已装的 749 先跑，出包后再双路回归。

### 一、A：DRAW（摸牌）路径收口

`DrawModeParams.kt` 里那套「Genie 位图预加载」是 r937 收口的**逐行复制品**（`:278-286` 八字段、
`:667-789` 两段加载、两段等 100ms、三处回收），归类 8 个字段也是 `DeckClassifyState` 的副本。
本轮全部换成两个持有者，**1762 → 1570 行**（diff -328/+75）。

唯一的结构性改动：`DeckGeniePreload` 的构造参数从「收 `DeckDragState`」改成「收方向 lambda」
（`currentDirection: () -> SwipeDirection`）—— 摸牌有自己的 `lockedDirection` 字段，不该为此再造一个持有者。
切牌侧调用点变成 `rememberDeckGeniePreload(context, scope) { drag.lockedDirection }`，语义不变。

### 二、A 的行为零变化依据（逐项映射）

| DRAW 原实现 | 现在 |
|---|---|
| 进入归类：置 `isClassifyMode` / 起点 / 默认索引（按 albums 判 1 或 0）/ `lastSelectionChangeAt` / `lastSelectedIndex` + 回调 `true` | `classify.enter(startX, startY, hasAlbums)`（同一组字段、同一顺序） |
| 退回阈值：置 false / 选中清 0 / `classifyStartY=0` / 时间 / `lastSelectedIndex=-1` + 回调 `false` | `classify.exitBelowThreshold()`（**不动** startX，与原实现一致） |
| `resetDragState` 的归类复位：含清缓存与节流时间 | `classify.resetForNewCard(hasAlbums)` |
| Genie `finally`：置 false / 选中 0 / 时间 / `classifyStartX=0` / `lastSelectedIndex=-1` + 回调 | `classify.resetAfterAnimation()`（**不动** startY，与原实现一致） |
| 2D 选择：外层 `shouldCalculate` 节流 + 候选去重 + 选中比较 + 回调/震动 | 外层节流保留（读 `classify.lastIndexUpdateTime`），内层交给 `classify.offerSelection(...)`，返回值决定震动 |
| 预加载两段函数 / 两段等 100ms / 三处回收 / `DisposableEffect` | `preload` 的 10 个入口（与 r937 切牌侧同一套） |

两处**已知但不可观察**的差异：① 归类回调原来包在 `launch(UNDISPATCHED)` 里（同步执行），现在由持有者同步发、
调用方只把震动包进 UNDISPATCHED，顺序（回调 → 震动）不变；② `selectedAlbumIndex` 初值原为
`if (albums 非空) 1 else 0`，持有者恒为 0 —— 但这个字段只在 `isActive == true`（必然经过 `enter()`）时被读，
所以取不到初值。

**DRAW 零测试覆盖**（`app/src/test` 与 `androidTest` 只有 SHUFFLE）⇒ 这刀只能靠手测，本轮按模拟器全锚点走了一遍。

### 三、B：大字号 1.5 折行 / 压字（`ModeToggle.kt`）

根因（截图 + uiautomator 实测）：每格宽度与选中胶囊**都写死 `80.dp`**，且两枚 `Text` 未限行。
1.5 档 `Albums` 单行实测 ~82dp ⇒ 在 80dp 格里折成「Album / s」，第二行露到胶囊外 ⇒ 读作「胶囊压字」。
**注意：只把格子撑大不够** —— 胶囊用的是同一个固定值，会跟着变宽。

改法：`segmentWidth = max(80.dp, 实测单行最宽标签 + 16.dp)`（`rememberTextMeasurer`，key 含 density 与
`fontScale`，否则字号变了会读到旧宽度）+ 两枚 `Text` 加 `maxLines = 1` 兜底。
**1.0 档像素不变**：实测最宽 ~70dp < 80dp ⇒ 取 80dp，与改前完全一致（模拟器底部区域 `ImageChops` 差异 **0 像素**）。

### 四、验证（真机 + 模拟器双路，都是 750）

**模拟器 `tdashcam_phone`**：

| 锚点 | 结果 |
|---|---|
| 1.0 档切换器 | 底部区域逐像素 **0 差异**（`PIL.ImageChops` bbox=None，对比修复前基线） |
| 1.5 档切换器 | `Cards`/`Albums` 各自单行、胶囊完整包住文字；修复前「Album / s 两行 + 压住 Loading videos…」已消失 |
| 切到 DRAW | `swipe_style=DRAW`，中卡 + 左右侧卡（左卡 −5° 旋转）正常 |
| 右滑发牌 / 左滑收牌 | `15 → 14` / `14 → 15` |
| 下滑归类 | 默认归 `Camera`，`15 → 14` |
| 上滑删除 | `Moved to Recycle Bin`（带回执），`14 → 13` |
| mid-drag | 标签条 `+ New album / Camera(高亮) / Download / SummerVac…` 出现，卡随手下移倾斜 |
| 点卡进大图 | `1 / 12`，返回正常 |
| crash / 切回 SHUFFLE | crash 空；切回后单卡布局与元数据正常 |

**真机 S10e**：

| 锚点 | 结果 |
|---|---|
| 大字号 1.5 | 底部切换器「卡片 / 图库」各自单行、胶囊对称包住文字、与上下元素无重叠（`.shots/dev938_font15_crop.png`） |
| 1.0 回退 | 字号已改回（**注意这台机器原本是 0.8，验完已还原成 0.8**） |
| 非破坏手势 | 点卡进大图 `1 / 5`、BACK 返回、阈值内小幅上滑回弹、计数 5 不变 |
| crash | 空 |

**真机完整归类 / 删除（这轮补的，跑在 749 上，代码路径与 750 相同）**：

| 步骤 | 结果 |
|---|---|
| 下滑归类 → 回执「已添加到 Camera」→ 1.6s 内点「撤销」 | 计数回 5、Camera 仍 10 张 ✅ |
| 上滑删除 → 回执「已移入回收站」→ 计数 5→4 | 回收站 8 → 9 项 ✅ |
| 回收站里恢复那张 | 9 → 8 项，文件仍在原路径（187161 B） ✅ |
| 收尾 | 牌堆 5 张、Camera 10、Screenshots 4、收藏 0、回收站 8 项·13MB，与基线一致 |

> 实测细节：回执胶囊在松手后约 1.3s 才可点（0.4s 时还在 genie 动画中段）；「撤销」命中区约
> `[679..841] × [1771..1933]`（1080×2280 / density 540）。要测「点撤销」就把 swipe 与 tap 写在同一条命令里。

### 五、门禁与出货

- GATE `--rerun-tasks`：`testDebugUnitTest` **1688 / 0 失败 / 0 error / 8 skipped** + detekt **0**
  + lint **0 Error / 233 warning**，6m31s，日志 `.shots/gate938.log`。（两件都是重构/布局，没加测试。）
- 出货：`两清-r938-摸牌路径收口与大字号线控-0.62.62.apk`，**134,784,940 B**，md5 `337532e69e05ef38cd400d8bbf4e9ec7`，
  `750 / 0.62.62-liangqing`，dex 19 / 最高 207 / `PASS (<255)`。模拟器与 S10e 均 `install -r` 原地覆盖。

### 六、没验到的 / 新观察

- **DRAW 的「收牌」边界与动画中段**只走了常规一次（发/收各一次），快速连滑、收到底、视频卡发牌未逐项走。
- **DRAW 下视频卡没有中心播放按钮**：`ImageCard` 只在 `onTogglePlay != null` 时画按钮，而 `DrawModeCardStack`
  从不传该参数 ⇒ 既有设计差异，**不是本轮回归**（切到 SHUFFLE 才有按钮）。
- 模拟器牌堆里那些**纯黑卡**是 0 B / 容器损坏的测试 mp4（`ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED`），
  换成真实照片后 DRAW 渲染正常。
- **真机新观察（未定性）**：① 回收站恢复后**同一会话**里牌堆「N 张待整理」不重算（数据层已复原），冷启动才回 5；
  ② 截图落到 `/sdcard` 根目录会被 App 当照片索引进牌堆 —— 测试截图一律落 `/sdcard/s.png` 且用完即删。

## r937（2026-11-30 19:5x）—— P1-7 第三刀：预加载状态收成 `DeckGeniePreload`（出货 749，**真机 + 模拟器双路验**）

### 一、这轮做了什么

用户点名「接着做 P1-7 最后一块」。r936 末尾记的那块 = 两张 Genie 位图（下滑归类 / 上滑删除）的
8 个字段 + 两段几乎逐行重复的加载函数 + 两段等 100ms 的循环 + 三处回收。

新增 `app/src/main/java/com/tabula/v3/ui/components/DeckGeniePreload.kt`（**235 行**）：

- 私有 `Slot` 把「位图本体 / 是否在加载 / Job / 发起时的图片 id」四件套收成一份，`genie` 与 `delete` 各一个；
- `start(slot, image, requiredDirection)` 合并原来两段加载函数（唯一差别就是落地校验比 `DOWN` 还是 `UP`）；
- 对外 10 个入口：`preloadGenie` / `preloadDelete`（原来在调用点手写的那两条「已在加载 / 已有位图」判据移进来）、
  `awaitGenieBitmap` / `awaitDeleteBitmap`（等 100ms）、`clearGenie` / `clearDelete`、
  `releaseGenieBitmap`（退出归类阈值）、`resetAll`（`resetDragState`）、`dispose`（`DisposableEffect`）、
  `prepareGenieBitmap`（固定标签那条路径的「先加载再等 100ms」）、`createFastBitmap`（超时后的现场加载）。

`SwipeableCardStackContent.kt` **1352 → 1116 行**（-236）；`CardStack.kt` 未动。
三个持有者现在合计 495 行（`DeckDragState` 89 / `DeckClassifyState` 166 / `DeckGeniePreload` 240），
**牌堆状态机这一层到此收口**。

### 二、行为零变化的依据（独立复核 10 项，0 处需修正）

1. 字段一一对应、默认值一致（`null` / `false` / `null` / `null`）。
2. 守卫顺序、记 id、取消旧 Job、`Dispatchers.IO` + `CoroutineStart.DEFAULT`（delete 旧版没显式写 start，默认就是 DEFAULT）。
3. 缓存命中缩放（≤250、`coerceAtLeast(50)`、`filter=false`）、未命中 `createGenieBitmapFast(…, 250, 250)`
   逐字一致；旧 `var bitmap = null` 的两段式赋值与新 `return 缩放副本 ?: 快速解码` 语义相同（缩放抛异常两条路都冒到同一个 catch）。
4. 落地仍是三重校验（方向 / 图片 id / `coroutineContext.isActive`），不满足当场 `recycle()`。
5. 松手等待（≤100ms、`delay(10)`）与「清状态」的时机（仍在 fallback 加载**之后**）。
6. 退出归类阈值只回收 bitmap + `isLoading=false`，**不动 Job 与 id**（原代码就没动）。
7. `resetAll` 里 genie 整段 → delete 整段的顺序变化**不可观察**（旧版只是「两个 Job 先全 cancel 再回收」，全程 main 同步）。
8. 现场 fallback 的尺寸仍由调用方按 `topCardBounds` 现算（300 / `coerceAtLeast(50)`），**没搬进持有者**。
9. `remember(context, scope, drag)` 的三个 key 在重组间恒定 ⇒ 不会「拖动中重建」，与 `DisposableEffect(Unit)` 等价。
10. 8 个状态在 composable 体里**没有任何读点**（旧版同样只在 `LaunchedEffect` 与 `onDispose` 里读）⇒ 不存在「读了没订阅」。

**刻意没搬的**：`createGenieBitmapFast` 本体（无状态工具函数，在 `GenieEffect.kt`）、
目标坐标计算与 `genieController.startAnimation`（要读 `topCardBounds`、容器坐标与三个回调，搬了只是换个地方传参）。

### 三、验证（真机 + 模拟器两路并行）

**真机 S10e（SM-G970U / Android 12 / 320dp，749）—— 全程没碰照片**：

| 步骤 | 结果 |
|---|---|
| 点卡进大图 / BACK | `1 / 5`，返回后计数仍 5 |
| 小幅上滑（阈值内） | 回弹，截图与操作前逐字节一致 |
| 下滑过阈值 → 拖回 → 松手 | 归类条出现（`新建图集 / Camera / Screenshots`），拖回后**无归属回执**、计数不变 |
| 左滑换卡 | 5 → 4（写「已看过」，允许） |
| `logcat -b crash` / FATAL | 全空，无 ANR |

> 这一步原派单写的是「两次 `input swipe` 过阈值再拖回」——那会在越阈值点松手等于直接归类。
> 实际改用**单次连续触点拖回原位才抬手**（`motionevent DOWN→MOVE…→UP@起点`），语义不变且零副作用。
> 证据 `.shots/dev_0*.png`。

**模拟器 `tdashcam_phone`（API 36，749）—— 完整落地**：

| 锚点 | 结果 |
|---|---|
| 下滑归类（默认选中） | `Added to Camera`，`15 → 14`（该图本属 Camera，故相册不加 1） |
| 斜拖改选 | `Added to SummerVacationHawaii2026`，该相册 `2 → 3`，Camera / Download 不变 |
| mid-drag 归类态 | 底部标签条 `+ New album / Camera / Download / SummerVac…`，Camera 高亮 |
| 上滑删除 | `Moved to Recycle Bin`，`12 → 11`，无二次确认 |
| 上滑未过阈值 | 回弹、计数不变、无回执 |
| 点卡进大图 | `1 / 10`，边界不翻页、左滑到 `2 / 10` |
| `logcat -b crash` | 空 |

> 模拟器两处「疑似注入伪影」，真机未复现，**不记成缺陷**：① 8 段 `motionevent` 的粗糙轨迹在「末端已拖回起点」
> 时仍提交了归类（带停顿 + 精确回起点的轨迹即正确取消）；② 一次「重入大图 + 同时水平滑」伴随一次移入回收站
> （只开/关大图两次，计数稳定）。都属于「阈值判定在松手瞬间、对注入采样时序敏感」。
> 证据 `.shots/*_stack_initial.png` 等（本轮新增 20 余张）。

### 四、门禁与出货

- GATE `--rerun-tasks`：`testDebugUnitTest` **1688 / 0 失败 / 0 error / 8 skipped** + detekt **0**
  + lint **0 Error / 235 warning**，7m13s，日志 `.shots/gate937.log`。（纯重构，没加测试。）
- 出货：`两清-r937-预加载状态持有者-0.62.61.apk`，**134,834,092 B**，md5 `fc6fa02ed75c046bcb4ea715776dcf37`，
  `749 / 0.62.61-liangqing`，dex 19 / 最高 207 `NasDeckScreenKt` / `PASS (<255)`。
- 安装：模拟器与 S10e 都是 `install -r` 原地覆盖（S10e 从 738 / 0.62.50 直接上到 749，prefs / Room / 回收站台账未丢）。

### 五、没验到的 / 下一刀

- 真机上**没做**「完整上滑删除」与「完整下滑归类」—— 红线不碰用户照片，这两条只有模拟器落地口径。
  真机只证明了「不落地的拖拽 + 清理路径（`releaseGenieBitmap` / `resetAll`）」不崩、不留残影。
- 预加载的**竞态分支**（方向在 100ms 内反转、Job 被取消后落地）没有专门的注入手段，仍靠代码同构 + 复核保证。
- **下一刀候选 = DRAW（摸牌）路径**，勘察结论：`DrawModeParams.kt` 里躺着**同一套预加载约 170 行**（`:278-286`
  八个字段、`:667-724` / `:732-789` 两段加载、`:979-985` 等待、`:289-306` / `:409-431` / `:1548-1556` 三处回收）
  与**归类 8 个字段副本**（`:262-273`），语义与持有者一一对应、回调签名一致。DRAW 是**活路径**
  （`DisplaySettingsScreen.kt:220` 可切换，默认 SHUFFLE；NAS 侧写死 SHUFFLE），但**零测试覆盖**
  （`app/src/test` 与 `androidTest` 只测 SHUFFLE）。要不要动，先拍板「摸牌样式还保不保」。

## r936（2026-11-30 12:4x）—— P1-7 第二刀：归类状态收成 `DeckClassifyState`（出货 748）

### 一、这轮做了什么

用户点名「接着做 P1-7 剩下那两块里更划算的」—— 选归类模式那组（另一块预加载要连 `createGenieBitmapFast`
与 `p.genieController.startAnimation` 一起搬才划算，留作下一刀）。

新增 `app/src/main/java/com/tabula/v3/ui/components/DeckClassifyState.kt`（166 行），把原先铺在
`SwipeableCardStackContent` 里的 8 个 `remember` 收成一个类：

| 原字段 | 现在 |
|---|---|
| `isClassifyMode` | `isActive`（`private set`） |
| `selectedAlbumIndex` | `selectedIndex`（`private set`） |
| `classifyStartX` / `classifyStartY` | `startX` / `startY`（`private set`，只读给 2D 选择算相对位移） |
| `lastSelectedIndex` | 同名（`private set`，「同一格只震一次」用） |
| `lastSelectionChangeAt` | 同名（`private set`，位置新鲜度 + Genie 等待时长） |
| `lastCalculatedIndex` / `lastIndexUpdateTime` | 同名（`private set`，候选缓存与 16ms 节流） |

**两个回调带进去了**：`onModeChange`、`onIndexChange` 现在是构造函数参数，由持有者自己发 ——
原来四个地方各发一次（进入 / 退回 / `resetDragState` / Genie `finally`），2D 选择那段再发一次索引，
现在只剩「入口方法负责通知，调用方管震动」。

五个入口（每个都是原来的一段代码原样搬进来）：

- `enter(startX, startY, hasAlbums)` —— 记起点、默认选索引 1（0 是新建按钮）、发 `true`；
- `exitBelowThreshold()` —— 手指退回阈值内，选中清 0、发 `false`（**不清**缓存与节流时间，原代码就这样）；
- `resetForNewCard(hasAlbums)` —— `resetDragState()` 用，比上面多清缓存与节流；
- `resetAfterAnimation()` —— Genie 的 `finally` 用，只清那几个；
- `offerSelection(candidate, now, justEntered, allowVibrate): Boolean` —— 节流 + 候选去重 + 索引比较都在里面，
  真的换了才写 `lastSelectionChangeAt` 并回调，返回值 = 要不要震。

`SwipeableCardStackContent` **1405 → 1352 行**（-53），`CardStack.kt` 未动。

### 二、行为零变化的依据

1. **字段语义一一对应**：默认值（`false` / `0` / `0f` / `-1` / `0L`）与原 `remember { … }` 相同；
   节流常量 `indexUpdateThrottleMs = 16L` 原样。
2. **写入时机没挪**：仍在 `detectDragGesturesAfterLongPress` 的 `onDrag` 里、由同一串判定
   （`newY > classifyThresholdPx` 进 / `newY < classifyExitThresholdPx` 退）；`pointerInput` 的三个回调一行没改。
3. **回调仍是同步触发**：原代码是 `launch(start = CoroutineStart.UNDISPATCHED) { callback(); haptic }`，
   `UNDISPATCHED` 下整块同步执行 —— 现在是持有者同步发回调、调用方再 `launch(UNDISPATCHED)` 只做震动，
   顺序（回调 → 震动）与原来一致。
4. **两处复位没被顺手统一**：`exitBelowThreshold` 不清缓存、`resetForNewCard` 清 —— 照搬原代码的差异。
5. **刻意没动的**：`DrawModeParams.kt` 里还有一份同名字段的副本（另一条渲染路径），本轮不碰；
   预加载那 8 个字段也仍留在 composable 里。

### 三、模拟器验证（`tdashcam_phone`，API 36）

| 锚点 | 结果 |
|---|---|
| 下滑进归类 + 默认选中 | `input swipe 540 900 540 1750 500` ⇒ logcat `dragEnd … locked=DOWN dy=470 classify=true`，计数 `15 → 14 left to sort`，`Camera` 相册 34 → 35（默认索引 1 生效） |
| mid-drag 看得到归类态 | 用 6s 慢 swipe 并在中途截屏：底部出现标签条 `…w album / Camera / Download / SummerVacationHaw…`，卡片被拖到下方，**说明 `isActive` 与选中高亮都在拖动中同步到页面**（页面那份靠 `onSelectedIndexChange` 回写） |
| 2D 选择真的改选中 | 斜着拖 `460,780 → 830,1850` 后松手 ⇒ 归类进 `SummerVacationHawaii2026`（1 → 2 photos），`Camera` 不再增加；计数 `14 → 13` |
| 出货包（748）复验 | 装 `两清-r936-归类状态持有者-0.62.60.apk`，下滑一次：`dragEnd … classify=true`，`15 → 14 left to sort`，截图 `.shots/r936_01.png` |
| crash | `logcat -b crash` 空 |

证据：`.shots/c0.png`（牌堆原始）、`.shots/c2_mid.png`（mid-drag 标签条 + 高亮）、`.shots/c4_after.png`、
`.shots/c6.xml`（相册计数 35 / 15 / 2）、`.shots/r936_01.png` + `.shots/r936_01.xml`。

### 四、门禁与出货

- GATE `--rerun-tasks`：`testDebugUnitTest` **1688 / 0 失败 / 0 error / 8 skipped** + detekt **0**
  + lint **0 Error / 241 warning**，15m33s，日志 `.shots/gate936.log`。（测试数没变：这轮是纯重构，没加测试。）
- 出货：`两清-r936-归类状态持有者-0.62.60.apk`，**134,850,476 B**，md5 `0c5103703271a433d9cb813e81c63e70`，
  `748 / 0.62.60-liangqing`，dex 19 / 最高 207 `NasDeckScreenKt` / `PASS (<255)`，日志 `.shots/ship936.log`。

### 五、没验到的 / 留给下一刀

- **「拖下去又拖回来」那条中途退出分类**：`input swipe` 只能单向，这一条没在模拟器上走到（代码与原实现同构，
  但**没有实测**）。真机手感更没验（S10e 仍不可用）。
- **预加载状态那块**（2 个 bitmap + 2 个 Job + `preloadingImageId`）仍在 composable 里 —— P1-7 剩下的最后一块。
- 顺带看到的旧账：模拟器上那 4 张「已拷到相册、可删原图」的提示弹窗是既有行为（点 `Later` 关掉，没删任何文件）。


## r935（2026-11-30 10:0x）—— r934 复查 + P1-7 拖拽状态持有者第一刀（出货 747）

### 一、这轮两件事

1. **复查 r934 那个同步 key**（用户点名：「拖拽过程中外部刷新会不会覆盖本地顺序」）；
2. **P1-7 剩下的拖拽状态持有者重构**：把 `SwipeableCardStackContent` 里铺了 1448 行的拖拽字段收成一个类。

### 二、r934 复查：结论与改写

r934 的 `LaunchedEffect(albums) { orderedAlbums = albums }` 让**计数**跟上了，但它是把**整份 `Album`**抄进本地副本，
所以有两处副作用（都在这轮修掉）：

| 场景 | 旧行为 | 现在 |
|---|---|---|
| 手指按住某一格时外部列表刷新（NAS 同步 / 重读 MediaStore） | 网格当场换列表，且 `draggingStartIndex` 还是旧下标 ⇒ 松手 `removeAt(旧下标)` 搬错相册；列表变短时 `IndexOutOfBounds` 直接崩 | 内容立刻跟新（计数/封面），**顺序只在松手那一刻由本地先画**；落点改**按 id 找当前位置**（`albumOrderAfterDrop`），越界按两端夹紧 |
| 松手后、AlbumManager 还没重发列表（`reorderAlbums` 要先写盘再改 `_albums`） | 中间任何一次外部列表刷新都会把刚拖好的顺序覆盖回旧序 | 本地 `localOrder` 只在「外部顺序追上它」之前存在，追上即丢弃；外部始终是唯一事实来源 |

实现（`CategorizedAlbumsView.kt`）：`localOrder: ImmutableList<String>?` 只存 id 顺序，`orderedAlbums` 由
`albums` + `localOrder` 派生（外部新冒出来的相册按外部顺序落到末尾，不抢已有位次）；`ImmutableCollectionParamsTest`
里那条「本地顺序状态赋值处要转 Immutable」仍在，落点改成 `ids.toImmutableList()`。

### 三、P1-7 第一刀：`DeckDragState.kt`

- 收走的：5 个 `Animatable`（位移 X/Y、旋转、alpha、scale）+ 方向锁 + `isDragging` / `hasDragged` + 累计距离 +
  起始时刻 + 三个阈值震动标记；三条固定收尾收成 `animateToRest()` / `snapToRest()` / `resetAfterAnimation()`。
- 顺带去掉两个**只写不读**的字段（原 `dragStartOffsetX/Y`），行为零变化。
- `SwipeableCardStackContent` **1448 → 1405 行**；`pointerInput` 里三个 `detectDragGestures` 回调与所有写入时机一行没动。
- 顺手修掉一个日志模板 bug：`"locked=$drag.lockedDirection"` 会把 `.lockedDirection` 当字面量打印
  （logcat 里出现 `...DeckDragState@7038a40.lockedDirection`），改成 `${drag.lockedDirection}`。
- **刻意没搬**：归类模式 7 个字段、预加载 2 bitmap + 2 Job + 2 id（见 `docs/TODO.md` P1-7「下一刀剩下的两块」）。

### 四、验证

**模拟器 `tdashcam_phone`（API 36）· r935 包（0.62.59）**：

| 锚点 | 结果 |
|---|---|
| 左滑换卡 | `15 → 14 → 13 → 12 → 11 left to sort`，logcat `dragEnd shuffle ... vX=-1347`，无异常 |
| 点卡进大图 | `1 / 15`；大图内右滑 `2 / 15` |
| 大图上滑删除 | 删除后回到底层，计数递减 |
| `Cards ↔ Albums` | 来回切换正常；图集页 `3 albums` / `Camera 34 photos` / `Download 15 photos` / `SummerVacationHawaii2026 1 photos`（瓦片与相册页一致） |
| 图集瓦片**长按拖拽排序** | ⚠️ 见下节：手势本身在这台模拟器上合成不出来（原因已查清），**落点行为另用临时调试入口验过**；真手指仍待真机 |

#### 4.1 手势为什么合成不出来（换过四种注入，逐条记录）

| 注入方式 | 结果 |
|---|---|
| `input draganddrop x1 y1 x2 y2 ms` | 能进 `onDragStart`，50ms 后就是 `onDragCancel`（框架自己发 cancel，收不到任何 move） |
| `input motionevent DOWN/MOVE/UP` 分次调用 | 每次调用都是新的一次手势（downTime 不同）⇒ 第一次 MOVE 就被判成新手势，`onDragCancel` |
| 一条命令里连发 `sendevent` | **能用**：长按确实触发（`onDragStart`）、点按与牌堆左滑都能走通；但每个 `sendevent` 是一次进程启动（~0.1s），等第一个 MOVE 落地时已经过了 `onDragStart + 600ms` ⇒ 触发「长按 1 秒进多选」那条定时器，`isSelectionMode` 一变 `pointerInput` 重启 → `onDragCancel` |
| 直接把 `struct input_event` 写 `/dev/input/event2`（一次 `cat` 一串） | 写入被拒（`cat: xwrite: Invalid argument`，只能一次一个事件），拿不到更快的时序 |

`PointerEventPass.Initial` 探针还看到另一种情况：快速跳变的 MOVE 在到达格子之前就被祖先消费（`isConsumed=true`），格子里的 `detectDragGesturesAfterLongPress` 于是直接走 cancel 分支。
结论：**这台模拟器上「按住 → 拖 → 松」合成不出来**（真手指不会有 0.1s/事件的粒度，所以这不是应用缺陷）。

#### 4.2 落点行为：用临时调试入口真跑了一遍（验完已删）

在格子里临时挂了一个「读外部文件 `dbg_drop`（`id:target`）→ 走 `onDragEnd` 同一段
`albumOrderAfterDrop` + `localOrder` + `onReorder`」的探针，用 `adb shell echo` 触发：

1. 起始顺序 `Camera / Download / SummerVacationHawaii2026`；
2. 触发 `Camera:1`（等价于把 Camera 拖到第 2 格松手）⇒ UI 当场变 `Download / Camera / SummerVacationHawaii2026`，
   日志 `DEBUG applied=[Download, Camera, SummerVacationHawaii2026]`；
3. 约 3s 后日志出现 `external caught up -> drop localOrder`（`AlbumManager.reorderAlbums` 写完盘重发列表，顺序一致 ⇒ 丢掉本地覆盖）；
4. **外部刷新不覆盖**：下拉刷新一次、`Home → 回前台`（会走 resume 重载）各一次，顺序都还是 `Download / Camera / …`；
5. **冷启动**：`am force-stop` 后重开，顺序仍是 `Download / Camera / …`（说明 `order` 真的落盘了）；
6. 再用 `Download:1` 把顺序改回 `Camera / Download / SummerVacationHawaii2026`，确认已复原。

探针删除后 `git diff` 为空（树与出货提交 `75ed0110` 逐字节一致）⇒ 出货包就是验过的这一份代码。
证据：`.shots/k4..k9.png`、`.shots/m1..m3.xml`、`.shots/restore.xml`；注入脚本在 `.shots/ev/`（gitignore）。

**仍然没验的**：真手指从长按到松手的整条 `onDragEnd` 路径与手感 —— 上面第 2 步验的是同一条落点逻辑，不是手势本身。

### 五、门禁与出货

GATE **1688 / 0 / 8** + detekt **0** + lint **0 Error**（236 warning，`--rerun-tasks` 6m37s）。
出货 `两清-r935-牌堆拖拽状态持有者-0.62.59.apk`（747，134,866,860 B，md5 `7138949e1c358ca5d1c2f0e1bbc38bcf`，
dex 19 / 最高 207 `NasDeckScreenKt` / `PASS (<255)`）。**全部是模拟器口径**（S10e 仍不可用）。

## r934（2026-11-29 09:3x）—— P1-9 残留：图库瓦片「N 张」不跟随（出货 746）

### 一、现象与定位

r925 记的残留（瓦片「Camera 10 张」，相册页 8 照片 + 3 视频 = 11，下拉刷新也不变）本轮在模拟器上重放：

- 造 `DCIM/lqcount` = 2 照片 + 3 视频：**初装 / 重启后**瓦片 5、相册页「2 photos · 3 videos」——计数算法本身是对的。
- **会话内**从相册页软删一个视频 → 相册页变「2 photos · 2 videos」，**瓦片纹丝不动**；重启后才变 4。
- 临时日志确认 `deletedImages` 与 `shownAlbums` 都算对了（`recycled={lqcount=4}`），网格显示的仍是旧值。

根因在 `CategorizedAlbumsView` 的 `DraggableAlbumsGridInternal`：

```kotlin
var orderedAlbums by remember { mutableStateOf(albums) }
val albumIds = remember(albums) { albums.map { it.id }.toSet() }
LaunchedEffect(albumIds) { orderedAlbums = albums }
```

同步 key 只取**相册 id 集合** ⇒ 只有增删相册才把入参抄进本地副本；`imageCount`、封面、名字变化一律不同步。
软删、回前台新增照片都只改计数不改 id，于是瓦片停在旧值，而相册页每次都直查 MediaStore ⇒ 两处数字对不上。
这也解释了 r925「下拉刷新也不变」：刷新同样不改 id 集合。

### 二、修法

`LaunchedEffect(albums)` 用整份列表做 key（`ImmutableList` 结构相等，内容不变不会重跑）：一变就用最新
`Album` 对象覆盖本地副本。拖拽排序仍在本地改 `orderedAlbums`、落手后 `onReorder` 写回 AlbumManager，
外部顺序仍是唯一事实来源。

→ **r935 复查后这段已改写**：本地不再存整份 `Album`（拖拽中一次外部刷新会连顺序一起覆盖，落点还会用过期下标），
改成只存 id 顺序、内容永远取外部列表；见 `## r935` §二。

### 三、模拟器验证（tdashcam_phone / API 36）

| 步骤 | 旧包 | 新包 |
|---|---|---|
| 初始（2 照片 + 3 视频） | 瓦片 5 / 相册页 5 | 同左 |
| 会话内软删 1 个视频 | 瓦片仍 5 | 瓦片 4 / 相册页 4 |
| 再删到 0 | 瓦片仍 2 | 瓦片当场消失（3 albums） |
| 新增 1 张照片 + 下拉刷新 | — | 瓦片 1 / 相册页「1 photo」 |

探针已清理（`DCIM/lqcount` 文件与 MediaStore 行 0 残留、App 回收站里 5 条 `lqcount` 记账已还原）。

### 四、门禁与出货

GATE **1680 / 0 / 8** + detekt **0** + lint **0 Error**（236 warning，`--rerun-tasks` 6m09s，`.shots/gate934.log`）。
出货 `两清-r934-图库瓦片计数跟随-0.62.58.apk`（746，134,916,012 B，md5 `af1193de7afb296d1185056f84fe0c61`，
dex 19 / 最高 207 `NasDeckScreenKt` / `PASS (<255)`）。
真机仍不可用 ⇒ 本轮全部是模拟器口径；「连续软删 / 新增后瓦片跟手」这条真机手感仍值得再看一眼。

## r933（2026-11-28 18:0x）—— 三刀复查收口：去重复注释 + 收转发层（出货 745）

### 一、复查的是哪三刀

r930 连接块 / r931 尾部探针 / r932 扫描历史映射，逐条问「有没有更简单的写法、窄口与转发层能不能再收、
有没有多余的注释或分支」。**没有改任何行为**，也没有新增测试。

| 收掉的 | 落在哪 | 为什么 |
|---|---|---|
| 六参数签名写两遍 | `NasConnectionActions.saveConnection` 改收 `NasConnectionDraft`；六参数只剩 VM 公共方法一处，VM 自己组装 | 同一个签名在 VM / 类里各写一遍，改名要改两处 |
| 两条 `return null` 分支 | `ensureConnectionChecked()` 改成一个 `if` 表达式 | 同一条判断被拆成三段 return |
| `mapLimited` 尾部的 `Unit` | 删掉 | 块的最后一句 `setState(...)` 本来就返回 Unit，编译器不需要它 |
| 「为什么」写三遍 | 文件头留结论、KDoc 留契约、VM 转发处只留一行指针 | r930–r932 同一段理由在文件头 / KDoc / VM 各一次 |

行数：`NasConnectionActions` 223 → 196，`NasTailProbeActions` 164 → 134，`NasScanReportMapping` 66 → 60，
`NasSyncViewModel` 1776 → 1767（7 文件 +90 / −164）。**净减的都是注释与重复签名，没有删任何一条护栏。**

### 二、刻意没做的两处

1. **`TailProbeHost` 的 `urlFor` / `authHeader` 挪成构造参数** —— 会把 6 个 lambda 塞进构造器，
   换来的「窄口成员少两个」在调用点反而更难读；接口对成员的注释（谁是配置下游产物）也一起没了。
2. **UI 直接传 `NasConnectionDraft` 给 VM** —— 试过，编译报
   `'public' function exposes its 'internal' parameter type`：这个类型是 `internal`（窄口类型一律 internal），
   为省一层转发把它改 public 不划算，于是回退成 UI/VM 保持六参数、VM 组装 draft。

### 三、门禁、出货、验到哪一步

- GATE（`--rerun-tasks`，5m04s，`.shots/r933-gate.log`）：**1680 / 0 失败 / 8 skipped** + detekt **0** +
  lint **0 Error**（236 warning）。测试数不变是因为这刀**不新增测试**，只把既有护栏旁边的噪音删掉。
- 出货：`两清-r933-三处收口-0.62.57.apk`（134,916,012 B，md5 `e000e34b01c8168a4633f60ea785e4f3`），
  dex 19、最高 207 `NasDeckScreenKt`、`PASS (<255)`。
- **真机仍未验**（S10e 不可用）：本轮是纯注释/转发层收口，行为零变化，所以只到单测 + 编译；
  装 745 时顺手走一遍「NAS 同步 → 保存连接 → 重新检测」即可覆盖被改动的两个入口。

## r932（2026-11-28 17:5x）—— P1-7 第五刀：扫描历史行摘成纯映射 + 6 条行为单测（出货 744）

### 一、拆的是哪一块

`recordScanReport()` 里「摊成一行 `NasScanReportRow`」的那半边。它本来就没有 IO，只是把
`state` + `proposed` + `quarantineCount` 映射成历史行 —— 所以这刀**不引入任何窄口**，
直接是一个纯对象：`NasScanReportMapping.row(state, proposed, quarantineCount, scopeKey, atMillis)`。

| 搬走的 | 落在哪 |
|---|---|
| 失败轮 → 只留原因 + 隔离区计数（数字全 0） | `NasScanReportMapping.row` 第一分支 |
| 成功轮 → backlog 六个计数 + 目录/问题元数据 + 两列名单 | `NasScanReportMapping.row` 第三分支 |
| `proposed == null` 且非失败 ⇒ 不记 | 返回 `null`，VM 侧 `?: return` |

**刻意留在 VM 的**：`cache.recordReport(row)`（挂起 Room 写）、`scanHistory` 刷新、
以及「先 `autoPruneAfterScan()` 再 `recordScanReport()`」那个调用顺序 —— `NasAutoPruneAfterScanTest`
读源码文本钉的就是这段顺序，没动。

### 二、6 条单测钉的是什么

以前这段只有「读源码字符串」的护栏，最容易错的两处恰好是用户能感知的：

1. 失败轮**一个数字都不采信**（`proposed` 还是上一轮的，照抄就把旧清单记成这一轮结论），隔离区计数照实带上（它与扫描无关）；
2. 成功轮**逐字段取自本轮 proposal**（`nasTotal` / `phoneTotal` / `aligned` / `nasOnly` / `phoneOnly` / `sizeMismatch` /
   `dirsVisited` / `dirsPruned` / `quarantined` / `scopeKey` / `atMillis`）+ 名单按换行编码、空白项丢掉；
3. 读不出来的条目 ⇒ 定性降级成 `SCAN_INCOMPLETE`、`note` 留第一条、`problemItems` 存**完整名单**（`problems` 只存条数）；
4. 熔断按方向定性（手机侧空 → `BREAKER_PHONE`，匹配率 → `BREAKER_SCALE`），不被「扫描不完整」盖掉；
5. 非失败轮且没有 proposal ⇒ `null`（不落库也不刷历史，别造出一行「NAS 0 项」的假扫描）；
6. 失败轮**即使**没有 proposal 也要留一行（熔断/断连原因必须事后能查）。

### 三、门禁、出货、验到哪一步

- GATE（`--rerun-tasks`，4m48s，`.shots/r932-gate.log`）：**1680 / 0 失败 / 8 skipped**（1674 → 1680）
  + detekt **0** + lint **0 Error**（236 warning，与基线同）。
- **`NasSyncViewModel` 1798 → 1776**（`NasScanReportMapping.kt` 66 行、测试 242 行）。
- 出货：`两清-r932-扫描历史纯映射-0.62.56.apk`，134,916,012 B，md5 `0370858dc0bd7799186a7a3635dc25ac`，
  版本 **744 / 0.62.56-liangqing**，dex 19、最高 207（`NasDeckScreenKt`），`PASS (<255)`。
- **行为零变化**；真机仍不可用 ⇒「NAS 同步页历史明细」只到单测 + 编译，模拟器与真机都没点过。
- **P1-7 拆分到此告一段落**：r929 核过的三个候选（连接块 / 尾部探针 / 扫描历史映射）全部落地；
  剩下的只有「扫描链不整条拆」这条结论与 2588 → 1776 的现状。

## r931（2026-11-28 17:0x）—— P1-7 第四刀：NAS 尾部内容探针下沉 + 7 条行为单测（出货 743）

### 一、拆的是哪一块

`runTailProbe`（r196 的「抽样检测实况（200 项）」）。r930 拆完连接块后，它的依赖正好全部就位：
`viewModelScope` / `urlFor` / `authHeader`（后两样转给 `NasConnectionActions`）/ `currentBacklog` /
`tailProbe` 状态 / `ui()`。

| 搬走的 | 落在哪 |
|---|---|
| 候选筛选（命名杀 + 体积门槛 + 已测过 + 随机抽样） | `NasTailProbeActions.run` 前半段（同步完成） |
| 尾部探针循环 + 计数 + 落库 + 回执 | `NasTailProbeActions.run` 起的 Job |
| `MediaFeatureRepository.get(...)` / `recordNasVerdicts` | `TailProbeFeatureStore` 窄口 |
| `NasTailProbe.verdict` / `android.util.Log.i("NasProbe", …)` | 构造参数 `probe` / `log`（生产走默认值） |

**宿主侧两张窄口**：`TailProbeHost`（NAS 独有条目 / 当前状态 / `urlFor` / `authHeader` / 取文案 / 回写状态）
与 `TailProbeFeatureStore`（已测结论 / 落库 / 库路径 —— 第三样只给诊断日志用）。
`tailProbe` 本身仍是 VM 的 Compose 状态（界面直读 `vm.tailProbe`），VM 只剩一个 `tailProbeActions.run(...)` 转调。

### 二、7 条单测钉的是什么

以前这块**零单测**：`MediaFeatureRepository` 要 Room + Context，`NasTailProbe` 要真网络，纯 JVM 里一个都跑不到。

1. 清单为空 → 只给「没有要测的」提示，不发请求、不落库（不静默什么都不做）；
2. 命名已认出实况（`MVIMG_*`）与根本不可能内嵌视频的（`.png`）不占名额；
3. 已测过（结论表里有 `nasurl|<url>`）的不重复下载 —— 否则每开一次 App 就把同一批重拉一遍；
4. 已经在跑时再点一次不起第二个 Job（两个循环会各写一遍结论与进度）；
5. 命中 / 不是 / 拉不到分别进 hits / 结论表 / failed，**拉不到不写「不是」**（不知道 ≠ 不是），收尾必须放下 running；
6. 落库键必须带 `nasurl|` 前缀（裸 URL 读侧永远查不到，r196 实测 147 条全对不上）；库里少写了要如实报「部分」；
7. 探针拿到的必须是 `urlFor` 的输出 + 认证头 + 条目大小（少传一个就会算错尾部窗口或 401）。

> 单测里用 `Dispatchers.Default.limitedParallelism(1)`：`mapLimited` 的 async 跑在调用方上下文、
> 计数是普通 Int 累加，多线程调度器会偶发丢更新（生产跑在 `viewModelScope` = Main.immediate，天然串行）。

### 三、门禁、出货、验到哪一步

- GATE（`--rerun-tasks`，4m37s，`.shots/r931-gate.log`）：**1674 / 0 失败 / 8 skipped**（1667 → 1674）
  + detekt **0** + lint **0 Error**（236 warning，与基线同）。
- **`NasSyncViewModel` 1812 → 1798**（`NasTailProbeActions.kt` 164 行、测试 7 条）。
- 出货：`两清-r931-尾部探针下沉-0.62.55.apk`，134,916,012 B，md5 `9aaf4f4b3d854e94266da1ac5cd04553`，
  版本 **743 / 0.62.55-liangqing**，dex 19、最高 207（`NasDeckScreenKt`），`PASS (<255)`。
- **行为零变化**（纯搬移 + 注入）⇒ 没有需要设备验的观感/手势项；真机仍不可用（S10e `adb devices` 空），
  所以「NAS 同步 → 抽样检测实况」这条只到**单测 + 编译**，模拟器与真机都没点过 —— 装 743 时顺手点一次即可覆盖。
- **P1-7 剩下的候选**：扫描链仍不整条拆（理由见 `docs/TODO.md`）；`recordScanReport`（~46 行纯映射）是下一个最便宜的。

## r930（2026-11-28 16:1x）—— P1-7 第三刀：NAS 连接/配置块下沉 + 11 条行为单测（出货 742）

### 一、拆的是哪一块，为什么是它

r929 在 `docs/TODO.md` P1-7 里把 `NasSyncViewModel` 剩下的两个候选逐项核过：
**扫描链不能整条拆**（约 20 样宿主状态，其中 8 样是扫描/执行/清理三条路共用写回），
**连接/配置块能拆**（约 90 行、7 样宿主状态）⇒ 本轮就做后者。

| 搬走的 | 落在哪 |
|---|---|
| `urlFor` / `authHeader`（配置的下游产物） | `NasConnectionActions.urlFor` / `.authHeader` |
| `isConnectionConfigured` | `NasConnectionActions.isConfigured` |
| `saveConnection` / `ensureConnectionChecked` / `testConnection` | 同名方法；`connectionJob` 也搬进去 |
| 关开关时的横幅复位 | 新增 `resetStatus()`（VM 的 `updateNasEnabled(false)` 调它） |

**宿主侧只剩 `ConnectionConfigHost` 一张窄口**（与 `CleanBacklogHost` 同一套写法）：
7 个读（配置四件套 / 照片根 / `nasEnabled` / 当前横幅）+ 3 个写（落盘六件套 + 连锁后果、
回写 `connectionStatus`、取文案）。`preferences` 一个都没递出去。

**刻意留在 VM 的**：`connectionStatus` 本身（界面直接读的 Compose 状态，`scanAndPlan` 收尾也要写它，
搬走只会多一层转发）、`policy` / `proposed` / `activeRoot`（换配置后的连锁后果，收在
`applyConnection` 一个调用里，顺序与搬出前逐字一致）、以及 `withClient`（全 VM 6 处直接调用 +
4 个子模块的 `runWithClient` 注入，是整条网络链的异常转 `Failed` 口）。

### 二、这批单测以前写不出来，卡在哪

`testConnection` 里 `WebDavNasClient(...)` 是**直接 new** 的，探针要发真实 PROPFIND ——
纯 JVM 单测里根本跑不到，所以三条分支一直是零覆盖（`NasConnectionBannerPolicyTest` 只钉「探针报告 → 横幅」
那一半映射）。搬出时把建客户端换成注入的 `clientFactory`，同样是**为了可测**，不是顺手重构。

`NasConnectionActionsTest`（**11 条**）钉的是用户能感知的东西：

1. 一个字段都没填 → `Unknown` 且**不发任何请求**（全新安装不该红着脸报「连接失败」）；
2. 填了一部分 → `Failed(没填全)`，hint 必须是 `null`（这不是网络问题）；
3. 拼不出照片根（共享名/路径空）→ 同样按配置不全（`root == null || !isConfigured` 的短路，搬移时最容易漏）；
4. 探针通过 → `Ok(照片根)`，且状态序列必须是 `[Checking, Ok]`（先闪「检测中」再落结论）；
5. 探针抛异常 → `Failed(异常消息, 连不上的提示)`，**不碰**宿主的 `state`（这就是不复用 `withClient` 的理由）；
6/7. 客户端在成功与失败两条路上都必须 `close()`（不关就是连接泄漏）；
8. 已经测过 → 进页面不再白探一轮；开关关着 → 一次都不探；
9. 保存后**立刻用新配置**自检（先落盘后自检，顺序反了探的就是旧配置）；
10. `urlFor` 逐段严格编码（r485 那个括号路径真机取不到图的坑）+ 前缀只去尾部 `/`；
11. `authHeader` 逐字节 = `Basic ` + base64(`用户名:密码`)。

**顺带一处等价替换**：`authHeader` 的 `android.util.Base64` → `java.util.Base64`。
输出逐字节相同（`NO_WRAP` 与基本编码器都不折行），但前者在纯 JVM 里是桩实现 ——
不换这句，第 11 条护栏根本跑不起来。minSdk 31 ⇒ 新 API 一直可用。

### 三、门禁、出货、验到哪一步

- GATE（`--rerun-tasks`，3m29s，`.shots/r930-gate.log`）：
  **1667 / 0 失败 / 8 skipped**（1656 → 1667，新增 11）+ detekt **0** + lint **0 Error**。
- **行数几乎没降：`NasSyncViewModel` 1819 → 1812**（搬走约 90 行，窄口 + 注释又占回去）。
  这是本轮唯一需要说清的事：**这刀的价值不在行数，在「连接三条分支终于有行为护栏」**。
  `NasConnectionActions.kt` 223 行（含长注释）、测试 340 行。
- 出货：`两清-r930-连接配置下沉-0.62.54.apk`，134,916,012 B，md5 `90ed4c1a55b4773acf073cf78120eeb3`，
  版本 **742 / 0.62.54-liangqing**，dex 19、最高 207（`NasDeckScreenKt`），`PASS (<255)`。
- **行为零变化**（纯搬移），所以本轮**没有需要设备验的观感/手势项**；但按红线**也没装真机**
  （S10e 仍不可用）⇒ 「连接页仍能保存/自检/显示横幅」这一条只到**单测 + 编译**，
  真机上没点过 —— 用户装 742 时顺手点一下「NAS 同步 → 重新检测」即可覆盖。

## r929（2026-11-28 15:1x）—— a11y contentDescription 进基线口径（出货 741）

### 一、先核后动：`cleanBacklog` 那半边不用做

用户这轮点名「把 `cleanBacklog` 全家下沉成独立类、先解 `NasCleanCancelStateTest` 对函数体的耦合」。
`git log -- NasCleanBacklogActions.kt` 一查：**r922（`32f7a392`）就做完了**。

- `NasCleanBacklogActions.kt` 398 行，含 `cleanBacklog` / `cancelClean` / `retryClean` / `applyPartialClean`；
- `NasSyncViewModel` 1819 行，那一段只剩 5 个同名转调（`fun cleanBacklog() = cleanActions.cleanBacklog(...)`）；
- `NasCleanCancelStateTest` 同一轮已改成**行为断言**：直接构造 `NasCleanBacklogActions` + `FakeHost` / `FakeBookkeeping`，
  走真实取消分支（`NonCancellable` + `applyPartialClean` + 终态落点），**不再有 `funBodyOf` 那种读源码的护栏**。

⇒ **没重复搬一遍**（搬了就是把 398 行再挪个位置，零收益）。只把 `docs/TODO.md` P1-7 里那段过期记录划掉并写明现状。
这是本仓第二次撞「TODO 过期」：上次是 r910 已修的三写，r916 照文档白查一轮 —— **派活前先 `git log` 核。**

### 二、`contentDescription` 纳入 i18n 基线（本轮唯一代码/工具改动）

**洞在哪**：`literals` 口径只认 CJK，于是
`contentDescription = "GitHub"` 这种**纯英文 a11y 文案一处都数不到** —— 而它正是「读屏没得读」的那一类。

改法（三处，口径必须逐字同源）：

| 文件 | 改了什么 |
|---|---|
| `tools/lq_i18n_baseline.py` | 新增 `A11Y_LITERAL` 扫描（`contentDescription\s*=\s*"字面量"`，空串不算）+ `a11y=` 输出 + 漂移检测 + `--write` 同时写两份基线 |
| `app/src/test/java/com/tabula/v3/ui/components/I18nBaselineTest.kt` | 新增闸 `no file may exceed its a11y contentDescription baseline`；`loadBaseline(fileName)` 参数化 |
| `docs/i18n-baseline-a11y.txt` | 新基线文件，存量 **2 处**：`AboutScreen.kt` 的 `"GitHub"`、`AlbumViewScreen.kt` 的 `"TaTa"`，都是两语同形的品牌名 |

- 统计口径：**任何语种**的字面量；`contentDescription = null`（装饰图）与 `contentDescription = variable`
  （值来自资源/状态，源头另有基线）都不算。
- 闸是「只减不增」：新增文件只要写一句硬编码 contentDescription 就红；基线里登记了但实际归零也会红（逼着删行保持精确）。
- `migratable` 不变（仍 **0**）、`literals=325 / locked=325` 不变 —— 新口径是**另一条独立计数**，没有把中文重复算进旧数字。

### 三、门禁与出货

- GATE：**1656 / 0 / 8** + detekt **0** + lint **0 Error / 236 warning**（`--rerun-tasks`，5m21s，`.shots/gate929.log`）。
  新增的那 1 条就是 a11y 闸（1655 → 1656）。
- `python tools/lq_i18n_baseline.py` 自检：`a11y=2`、漂移 0、`EXIT=0`。
- 出货：`两清-r929-a11y基线口径-0.62.53.apk`，134,899,628 B，md5 `6dd0132453f3ba32abcfaa4a6e9b1b0e`，
  版本 **741 / 0.62.53-liangqing**，dex 19、最高 207（`NasDeckScreenKt`），`PASS (<255)`。
- 本轮**没有主源码改动**（只测试/工具/文档 + 版本号）⇒ 包体积与 r928 逐字节相同，`assembleDebug` 20s。
- 真机仍不可用 ⇒ 与 r928 一样是**模拟器/静态口径**；本轮没有需要设备验的行为。

## r928（2026-11-28 06:2x）—— 720dp/大字号牌堆回归 + 手机独有下滑归类 + 视频图集名统一（出货 740）

### 一、720dp 档牌堆（`wm density 240` ⇒ 720dp 宽）

- 左滑换卡：卡片元数据 60.15 KB → 63.06 KB，侧位卡（r926 `DeckSideLayers`）跟着换色。
- 点卡进大图：页码 `2 / 15`；顶栏、页码条与状态栏不重叠；底部信息条 `63.06 KB · JPEG` 完整。
- 证据：`.shots/r928_01_720dp_home.png` … `r928_04_720dp_viewer.png`。

### 二、大字号档（`settings put system font_scale 1.5`）

- 左滑换卡正常（63.13 KB、`14 left to sort`）；上滑删除 + 回执`Moved to Recycle Bin / Undo` 显示完整
  （回执盖住底部切换器 3 秒，属覆盖层）。
- ⚠️ **缺陷（未修）**：牌堆底部 `Cards / Albums` 切换器在大字号下 `Albums` 折成两行，指示胶囊压字。
  不是本轮引入，但属共享组件的观感改动 ⇒ 按「先列清单、不擅自改」挂起。证据 `.shots/r928_05..07_font150_*.png`。

### 三、手机独有牌堆下滑归类（第一次真的在设备上跑通）

r765 之后一直没验，是因为它要 NAS 侧有**对齐数据**：匹配率闸门不过就直接 circuit-break（`Phone only 0 items`）。做法：

1. `node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645` —— **root 要给 `.lq-mock-nas`，不是 `.../lqshare`**：
   App 的 share name 会拼进请求路径，root 给错就是 `404 /lqshare`（`Check again` 直接报 404）。
2. App 内：设置 → NAS Sync → 开 → Connection：`http://10.0.2.2:8645` / `lqtest` / `lqtest` / share name `lqshare`，
   Photo backup relative path `Backup/Albums`。**share name 必填**（空着报 “Address, account, password and share name are not all filled in”）。
3. **收窄同步范围到 `DCIM/Camera`**：默认「全部 20 个文件夹」里有 TeslaCam 的一万多张，匹配率算出来 0%。
4. 把模拟器 Camera 的照片按**同名同字节**灌进 mock（`adb pull`），再故意删几张造出「手机独有」。

结果：`Phone 34 / NAS 79 / aligned 32`、`Match rate 94%` ⇒ 闸门放开，`Phone only 2 items`。下滑（**mid-drag 截图是关键**）：
图集条 `+ New album｜Camera ✓｜Download｜SummerV…` 真的画出来了；松手落在 Camera 上 → 回执「Added to Camera ＋ Undo」；
随后系统弹「Detected 2 photos already copied to an album」⇒ **文件真的复制进了图集**，不只是回执。

- ⚠️ **没验到**：下滑落到**非同名**图集（如 Camera 的图落到 Download）后，目标相册里是否真多出这一张 ——
  这次落点就是它原本所在的 Camera，位移不可观测。下次要验请挑一张往 Download 上滑。
- ⚠️ 指尖直接拉到屏幕下方（越过图集条）松手时，卡片是被**「保留」跳过**的（2→1、无回执），不回弹也不归类 ——
  「落到目标外」的既有语义，记一笔免得下次误判。证据 `.shots/r928_41..44`。
- 手势方法：`adb shell input swipe` 打不开「按住不放」的中间态，要看图集条得用
  `(adb shell input swipe ... 4000 &)` 后台跑一条 4s 的慢滑，再 `screencap` 抓中途帧。

### 四、视频 bucket 为 NULL 时瓦片计数丢数 —— 收成一条规则

- 病根：`withVideoCounts` 的两个调用点各写一遍「取名字 + `filterNotNull()`」，`BUCKET_DISPLAY_NAME` 为 NULL 的行
  在瓦片计数里被丢掉；相册页 `getMediaByBucket` 走 SQL 等值也匹配不到 ⇒ 这个视频两边都看不见。
- 改法：`BucketMedia.bucketNameOf(displayName, relativePath)` 一条纯函数 —— 名字优先，NULL/空白时退回
  `RELATIVE_PATH` 末段，根目录（`/`）仍给 null（「纯视频文件夹不冒成图集」不变）；`bucketNamesOf(items)` 给条目用。
  - `getAllBucketsWithInfo` 不再手写游标循环 ⇒ `bucketNamesOf(queryVideos())`；`MainActivity` 首屏 ⇒ `bucketNamesOf(videos)`。
  - `loadAllData` 的图集分组走同一函数（照片 NULL bucket 同样退回路径）。
  - `getMediaByBucket` 补一次 `BUCKET_DISPLAY_NAME IS NULL` 的小查询，按同一函数过滤后并进来 ——
    否则瓦片数对了、点进去还是少一张（r193 那个病的同一形状）。
  - `queryImages` / `queryImagesWithBundle` 的投影补上 `RELATIVE_PATH`（缺这列，规则在那些条目上就失效）。
- **验证边界（如实）**：API 36 的 MediaStore 会重算 `BUCKET_DISPLAY_NAME`，`content update` 改不成 NULL，
  所以「NULL + 非根路径」这条分支在模拟器上造不出来，只由 3 条新单测覆盖；真机自然出现的 NULL 行都是根目录探针
  （模拟器现存 3 条 `rec180.mp4` 这类），它们的表现**必须**是「不计数、不冒相册」，设备上确认无变化。
- 模拟器侧影响：`Camera 34 / Download 15` 与改前逐字一致（视频都在纯视频的 TeslaCam 文件夹里，本来就不计数）。

### 五、门禁与出货

- GATE：**1655 / 0 / 8** + detekt **0** + lint **0 Error**（`--rerun-tasks`，7m02s，`.shots/gate928.log`）
- 出货：`两清-r928-视频NULL图集名统一-0.62.52.apk`，134,899,628 B，md5 `190fd81fc73f4a88b48bec83c49ea6db`，
  版本 740 / 0.62.52-liangqing，dex 19 个、最高 207（`NasDeckScreenKt`），`PASS (<255)`
- 真机仍不可用 ⇒ 本轮全部是**模拟器 `tdashcam_phone` 口径**。
- 模拟器现状：NAS 已配置成指向本机 mock（`10.0.2.2:8645`，mock 已停 ⇒ 会报连接失败，属预期）；
  `wm density` / `font_scale` 已复原；`.lq-mock-nas` 里多了一批从模拟器拉过去的同图（该目录 gitignore，不影响仓库）。

## r912（2026-11-27 18:1x）—— Step 1 抽类 + i18n 第二批 + 并发补丁（出货 728）

### 一、Step 1：NasSyncViewModel 第一次真正减重

**2691 → 2405 行（-286）**，新文件 `NasDuplicateActions.kt` 444 行。

#### 边界比原计划小得多

方案里估的是「550 行」，实际**只有 363 行**连续属于「重复组处置」。

差的 187 行在哪：那 550 行是按"从 A 函数到 B 函数"算的，中间夹着 **r647 的对齐抽查（96 行）**——
那东西和重复组毫无关系。**硬塞进去就是造上帝对象。**

这条要记：**按行号区间估算文件拆分规模，误差可能到 30%**，因为区间里总夹着无关函数。

#### 怎么做到"不传 this"

- 状态收进 `@Immutable` 的 `DupState`，VM 侧留 10 个 getter **转调**（调用点不用改）
- 需要读 VM 的几件事用**函数参数**传：`loadSnapshotDirs` / `isEnabled` / `isConfigured` / `photosRoot`
- `DupVerdicts` 做了一层**适配器**，这样不用动 `DupVerdictStore.kt` 的入口

**收益**：14 条新测试可以直接构造这个类，**不用真 VM、不用真 NAS**。

#### 唯一的理论行为差异

11 个字段合成 1 个 `@Immutable` state ⇒ 任一字段变化会让"读过任一字段"的组合项失效
⇒ `DeckScreen` 的 `remember(key = nasDuplicateGroups)` 会多一次很轻的重组。

**这是 @Immutable 换 snapshot 细粒度的代价**，不是 bug。

### 二、两个并发 bug：补丁来自"残留审计"，不是我发现的

上一轮修 `state` 卡 `Scanning` 时顺带发现三处残留，这轮落下两处：

| 优先级 | 问题 | 后果 |
|---|---|---|
| **P0** | `quarantineNasDirect` 没有"批量正在跑"的闸门 | 批量隔离中滑到「大小不同组」的卡片 ⇒ **并发发第二个 MOVE** ⇒ 覆盖 `lastNasQuarantineMoves` ⇒ **批量那批的撤销永久丢失**（MOVE 不可逆） |
| **P1** | `cleanBacklog` 入口不清 `lastCleanFailures` | 用户按「重试」重跑的是**上一轮**的勾选，还会以为这次取消造成了 N 项失败 |

#### P0 的谓词：**不是** `state is Scanning`

`cleanBacklog` 自己的闸门是 `state is Scanning`，但**不能照抄**——那会把「扫描期间在牌堆上滑」
也一并禁掉，而用户从没报过扫描时不能滑。**那是行为变更，不是本 bug 的范围。**

用 `phase == CLEANUP`，精确等于"批量隔离正在跑"。

**这类"照抄隔壁的判据"是最容易引入行为回归的做法**——同一个状态类型，不同 phase 的语义完全不同。

### 三、i18n 第二批：90 → 76

迁了 8 个文件 49 处，+41 条新资源（中英成对）。

**顺带查出两处死代码**（只报告，没删）：
- `DuplicateInventory.summaryLines()` —— 全仓零生产调用方
- `DeckBulkGate.evaluate()` —— 只有单测在调

**死代码该删，不该迁。** 迁它等于给死代码续命。

### 四、设备实测（720dp）

| 验的 | 结果 |
|---|---|
| 2 处 FilterDock | **确认抬升生效**（bottom=2135，不是塌陷）✅ |
| TutorialScreen 两个浮标 | **确认是误报**（都在 160/220dp 演示卡内，不是屏幕底缘）✅ |
| 320dp 回归 | 牌堆切换器 / dock / Tutorial **三组数字与改前逐字一致** ✅ |

**新发现**：教程页的「下一步」按钮也是 `[0,0][0,0]` —— 同样的 a11y 缺陷，**待拍板**
（教程是一次性的，但用户按 bounds 点不到"下一步"是阻断性的）。

**门禁**：tests **1613** / 0 / 8 + detekt 0 + lint 0 Error。出货 **728 / 0.62.40**。

## r913（2026-11-27 19:3x）—— Step 2 + 首启 a11y + 删死代码（出货 729）

### 一、首启 3 处 a11y：新手从安装到主界面，每步都有一道拦路

| 页面 | CTA 底边 | 720dp 后果 |
|---|---|---|
| `OnboardingScreen` | `bottom 16dp` | 塌 |
| `DisclaimerScreen` | `bottom 16dp` | 塌 |
| `PersonalizationScreen` | `bottom 16dp` | 塌 |
| `TutorialScreen`「下一步」 | 实测 `[0,0][0,0]` | 塌 |

状态栏是 77dp，**16dp 全在带内**。读屏用户和按 bounds 点的自动化都点不到。

**这是整条 a11y 排查里最要紧的一批**——前面修的 FilterDock、牌堆切换器都是"用了一阵才遇到"，
这四处是**第一次打开 App 就遇到**，而且是**必经**。

### 二、纠正了两个我之前说错的判断

#### 1. `BatchActionBar` 加 padding **不会**露出实心带

我说过「它是全宽渐变遮罩，抬 61dp = 底下露一条 61dp 实心带，视觉伤害大」。

**错在哪**：它的 `background` 画在 `padding` **之前** ⇒ 加底部内边距，渐变会跟着变高、一直铺到屏底。
**我那句是把 padding 加在 Box 外面的效果。**

⇒ 所以它是可以修的，只是要顺带看「白字压在亮照片上对比度掉多少」。

#### 2. `UndoSnackbar` 的 74dp 不是"差 3dp"

我以为是「74 < 77，差 3dp 刚好在带缘」。

**实际是两把尺子**：
- `BottomInset = 74.dp` 是「离屏幕**物理底**」
- 被裁带高 = **状态栏 + 导航栏**

⇒ **三键导航手机（42+48=90dp）上，74dp 也在带内 ⇒ 手机档同样塌**，不是宽屏才有。

**这是本轮发现里最危险的一条**：撤销是删错的唯一回退口，而它在三键导航手机上点不到。

⚠️ **约束**：改它（方案 U2）必须和 `BatchActionBar` **同一次真机验证**——两者在同一块区域，单独抬一个会撞车。

### 三、Step 2：NasSyncViewModel 再减 204 行

| 轮次 | 行数 |
|---|---|
| 起点 | 2691 |
| r912（Step 1） | 2405 |
| r913（Step 2） | **2221** |

新类 `NasBacklogConvergenceActions.kt`（428 行，积压收敛那一块）。

**两轮共 -470 行（-17%）**，9 + 14 条新测试。

### 四、删死代码

- `DeckBulkGate.kt` **整个文件删除**（全仓零生产调用方，只有单测在调）
- `DuplicateInventory.summaryLines()` 删除（同上）

**i18n** 76 → 50。

**门禁**：tests **1619** / 0 / 8 + detekt 0 + lint 0 Error。出货 **729 / 0.62.41**。

### 五、待拍板的（按危险度）

| 优先 | 项 | 为什么 |
|---|---|---|
| **1** | `UndoSnackbar` U2 | 三键导航手机上撤销点不到；须与 BatchActionBar 同轮验证 |
| **2** | `BatchActionBar` A1 | 4 个页面的批量操作条，720dp 整块塌 |
| **3** | `SwipeableViewer` + `OcrTextSheet` | 同一 overlay，建议一起改 |
| **4** | `DuplicateListScreen` | 纯页面骨架，视觉改动最大，最后 |

## r914（2026-11-27 20:5x）—— 撤销条重算 + 三轮减重收口（出货 730）

### 一、撤销条：74dp 这个数从来就不是"离安全区 74dp"

**它量的是「离屏幕物理底 74dp」，而会被裁掉的高度是「状态栏 + 导航栏」。**

| 档位 | 被裁带 | 旧可见底 = nav+90 | 结果 |
|---|---|---|---|
| 320dp / 手势 | 49.5dp | 高出 40dp | 富余 |
| 320dp / 三键 | 82.4dp | 高出 7.6dp | **压线** |
| 720dp / 手势 | 92.7dp | 低 2.7dp | **整条落进带里** |
| 720dp / 三键 | 125dp | 低 35dp | **塌得最狠** |

真机证据：a11y 根 `[0,0][1080,2092]`，撤销胶囊 `[420,2074][564,2092]` —— **下沿正好被 2092 切平**。

**修法里的坑**：`UndoSnackbar` 内部有 `padding(vertical = 16.dp)`，所以**不能写 74**
（可见底会变成 `nav+90`，比历史高 16dp，肉眼能看出"飘起来"）。要写 **58**。

### 二、"照抄隔壁的判据"这次又栽了一次

`cleanBacklog` 的闸门是 `state is Scanning`，`quarantineNasDirect` 抄了变体 `phase == CLEANUP`。

**但两条路的并发风险不在同一层**：`quarantineDuplicateWholeGroup` 走 `withClient` 直连，
**从来不过 Scan 闸门** —— 所以那个谓词只挡住了一半。

⇒ **同一个 state 类型，不同入口的语义不同，不能看到一处闸门就以为全挡住了。**

### 三、`quarantineDuplicateWholeGroup` 的 state 卡死

它在 try 里 `state = Scanning(EXECUTE)`，**没有任何回退**。

一旦失败/取消就永久停在 EXECUTE ⇒ `cleanBacklog` 闸门、同步、单张隔离**全部封死**，用户只能杀进程。

修法：`stateBefore` 留底 + finally 复位 + catch 不进 REBASE。

### 四、三轮减重合计

| 轮次 | 抽出 | 行数 |
|---|---|---|
| 起点 | — | 2691 |
| r912 | NasDuplicateActions | 2405 |
| r913 | NasBacklogConvergenceActions | 2221 |
| r914 | NasQuarantineRecoveryActions | **1961** |

**-730 行（-27%）**。

### 五、护栏三次连红，同一个病

`NasRestoreInvalidationTest` / `QuarantineSyncRootCauseTest` 钉「某文件含某字符串」，
而这个仓库**每轮重构都在搬家** ⇒ 搬一次红一次（Step1/2/3 各红一次）。

**改成钉「全 app 源码里存在」**：保留反回归能力（删了那行就红），但不再随搬家误报。

**另一条**：新文件的 KDoc 里复述了 `scanSnapshots.invalidatePaths(` 这个字面量，
被计数正则抓成第 2 处 ⇒ 测试红。**注释里不许复述锚点字面量**（r858 就栽过这条）。

### 六、i18n 收口

`migratable` **50 → 29**。加锁 14 条 E 类诊断串（只进 Log，用户看不到），迁 `AlbumManager` 7 条。

**门禁**：tests **1625** / 0 / 8 + detekt 0 + lint 0 Error。出货 **730 / 0.62.42**。

## r915（2026-11-27 21:15）—— 视频控制条跟着动作区让位（出货 731）

**只有 3 行，改在量测点本身。**

r914 把查看器底部动作区从 `nav+16` 抬到 `nav+token`，但视频页控制条是按 `bottomActionsHeight` 让位的，
而那个值量在 `.padding(...)` **内侧**（只含内容高）⇒ 栏底抬了、控制条没抬 ⇒ 宽屏上会压进动作行。

```kotlin
bottomActionsHeight = 内容高 + (bottomActionsPad - 16.dp)
```

**为什么是「补增量」而不是「把量测点挪到 padding 外」**：挪出去会把 `top=16` 也算进高度，
手机档 inset 平白多 16dp，违反「手机档不动」。补增量时增量和 padding 用**同一个 `bottomActionsPad`**（同作用域往上 3 行），
将来再改抬升量只有这一个来源。

**顺带定案一个悬了两轮的疑点**：之前报的「720dp 只抬 56px（应为 104px）」是**量错**，不是 `LqResponsive` 有 bug——
两次截图跨了导航模式（三键 root=2092 / 手势 root=2141），基准不同。同配置重测：**105px vs 预期 104px**，对上。

> ⚠️ **这条改动没上真机看过**（只有「宽屏 + 视频页 + `actions != null`」这个窄组合才生效，当时设备有人在用）。
> 手机档 delta 恒 0 是算出来的，宽屏视频页那条是推理。

## r916（2026-11-27 21:5x）—— 通知去前台 + 三写收口 + 护栏抗重构（出货 732）

### 一、`FluidCloudService`：`Service` → `object`（普通通知）

**查证结果比预期干净**：这个 Service 除发通知外**没有任何实际工作**（无线程/协程/同步/`bindService`/`START_STICKY`）
⇒ Service 外壳可以整块去掉，不只是去掉 `startForeground`。

- 顺带挖出两段**从未被发送**的 Intent 动作（`ACTION_OPEN` / `ACTION_DISMISS`）：`onStartCommand` 能处理它们，
  但全仓没有发送方 ⇒ **整个 `onStartCommand` 都是死分支**
- Manifest 删 `<service>` + 三条 `FOREGROUND_SERVICE*` 权限，留 `POST_NOTIFICATIONS`
- `ensureChannel()` 改成幂等（旧实现每次 `startService` 都 `createNotificationChannel` 一次）
- 渠道 id / 通知 id / `MediaStyle` / `MediaSession` 全不变 ⇒ 用户的通知设置不丢
- **修掉崩溃路径**：`ForegroundServiceDidNotStartInTimeException`（进程被强杀时撞，5 秒窗口）

**两条新风险（未验）**：
1. ColorOS/realme/一加 的胶囊失去 `mediaPlayback` 前台类型兜底，最坏退化成普通 MediaStyle 通知
2. 进程被杀后普通通知**会留在通知栏**（旧 FGS 通知随进程消失）。点它开 App → `onResume` → `hide()` 撤掉

### 二、三写收口 —— 但**不是修 bug**

**教训先行**：`docs/TODO.md` 的「🔴 待修」两条**在 r910（`c43efbb4`）就已经修好了**，只是没销项。
r916 照过期文档派了一轮活 ⇒ **以后派活前先 `git log --grep` 核一遍，别只信 TODO。**

既然查清了，就把修法收口（原来两个写点各自手写 3 份赋值，测试只能做源码字面量断言）：

- `NasCarrierTriple`（`NasSyncViewModel.kt:1978` 起）：纯函数核，`backlog` getter 与 `currentBacklog` **同一读法**
- `currentBacklog` 改成走它 ⇒ **测试断言的 `.backlog` 就是界面读的那一份**，不再是平行实现
- `pruneNasCarriers(keys)`（1319 起）：三份写回一次落
- 测试从「源码字面量」升级成「**整份 `BacklogReport` 相等**」：漏摘 `proposed` 或 `sticky` 都会红

**别误判**：`cleanBacklog` 成功后只摘 `proposed` 是**有意**的（state 是 `BacklogCleaned` 无 backlog 字段，
sticky 由 `markSynced()` 从 proposed 同步），**不是第三条漏网**。

### 三、护栏抗重构普查

新建 `testutil/SourceScan.kt`（`allAppSources` / `sourceOf` / `funBodyOf`），一批「钉单文件 + `contains`」
改成钉函数体或全 app 扫描。

**并修正 r914 我自己写松的一条**：`QuarantineSyncRootCauseTest` 原来用 `allApp.contains("quarantineRoot()?.value")`
搜边界根 —— 太松（实现体丢了符号、别的文件里恰好还有，断言照样绿）。改成 `funBodyOf` 切片钉函数体，
并补一条「备份根 `photosRoot()` 也必须在」。

> 结论：**「改成全 app 扫描」不是万能解**。钉单文件会随搬家误报，但改成全 app 搜索又会变松。
> 正确的粒度是**函数体**（`funBodyOf`），前提是签名稳定。

## r927（2026-11-28 13:0x）—— P1-7 收口：侧位卡片合入 + 引擎拆文件（出货 739，**模拟器**验证）

### 一、这轮干了两件事，都是纯搬移

| # | 改了什么 | 行数 | 验到哪一步 |
|---|---|---|---|
| 1 | **合并 r926 的 WIP 分支**：`DeckPrevSideCard` / `DeckNextSideCard` 搬到 `DeckSideLayers.kt` | `CardStack.kt` 1713 → 1652 | 模拟器五段锚点 ✅ |
| 2 | **引擎本体整体换文件**：`SwipeableCardStackContent` 逐字搬到 `SwipeableCardStackContent.kt` | `CardStack.kt` 1652 → **270**（新文件 1448） | 同上，重装出货包后再走一遍 ✅ |

搬移时的两处**唯一改动**（其余逐字未动）：
- `private fun SwipeableCardStackContent` → `internal`（跨文件可见，仍在同包内，不对外暴露）。
- 新文件沿用同一份 import 块（未做手工裁剪 —— merges 时宁可有几条未用 import，也不要漏一条看起来没用的）。

**为什么 `SwipeableParams` 没跟着搬**：第一版把它一起搬到 `SwipeableCardStackContent.kt`，detekt 直接红 ——
`MatchingDeclarationName`：文件里有两个顶层声明时不报，但**报的是「文件名与唯一声明不匹配」**
（它把带 `@Composable` 的那个不算「命名声明」）。把它留在 `CardStack.kt` 后 detekt 绿，
`CardStack.kt` 270 行也照样够小。

### 二、验证：没有真机，改用模拟器（口径写清楚别混）

`tdashcam_phone` 冷启 → 装包 → `adb shell input swipe/tap` 按 `docs/DECK-GESTURE-ZONES.md` 五段锚点走：

| 锚点 | 动作 | 结果 | 证据 |
|---|---|---|---|
| #1 洗牌索引 | 左滑 / 右滑 | 左滑 15→14 卡面换人；**右滑在首张（hasPrev=false）不动** —— 与 master 基线逐字一致 | `r927_02/03` |
| #2 卡片↔图集 | 点底部 `Albums` / `Cards` | 正常切页、图库瓦片正常（Camera 35 / Download 15） | `r927_16` |
| #3 上滑删除+撤销 | 上滑 → 1.4s 后点回执 `Undo`（坐标 `(761,2043)`，3 秒内） | 删完下一张顶上，撤销后同一张回来、计数回原位 | `r927_06/07/08`、`r927_13` |
| #4 查看器 | 点卡进大图 → 大图左滑 | `2 / 15` → `3 / 15`，翻页同步 | `r927_04/05` |
| #5 回执 | 同 #3 | 回执文案/撤销按钮都在 | 同上 |

**A/B 对照**：同一台模拟器先后装 master（738）与 WIP 包，跑**同一条命令序列**（冷启 → 上滑 → 1.4s → 点 Undo）：
两边结果一致（当前卡不变、计数回 15）、侧位卡堆叠几何一致（左浅右深、各偏 8°、0.90/0.95 缩放）。
**结论：侧位卡片这一刀无观感差异。**

⚠️ **没验到的**：真手指跟手度/回弹（合成手势测不出）、下滑归类（模拟器图集数据不全，未造）、
720dp/大字号下的牌堆（本轮只跑默认 1080×2400）。

### 三、护栏跟着搬了点文件（**语义没变**）

两条静态护栏按文件读源码，搬家后必然红，**改的是「读哪个文件」不是断言**：
- `DeckAccessibilityTest.top card exposes position and custom actions`：新增 `cardSource()`，把
  `CardStack.kt` + `SwipeableCardStackContent.kt` 拼成一个「牌堆引擎」再 `contains`。
- `VideoPlaybackMigrationTest.opening the viewer stops the card player`：同样把两块拼起来读。

⇒ 探针写在哪个文件都算数，**删了/漏写依旧会红**（不是把断言放宽成 `true`）。

### 四、顺带查了一条旧账（未修，但结论明确了）

r925 记的「图库瓦片写 10 张，点进去 8 照片 + 3 视频 = 11」——**模拟器上复现不出来**：
Camera 瓦片 `35 photos`，相册页 `29 photos · 6 videos`，**总数相等**。
代码侧两条路径都按 `BUCKET_DISPLAY_NAME` 计：瓦片走 `BucketMedia.withVideoCounts`，相册页走
`getMediaByBucket`，差别只可能在「某个视频的 `bucket_display_name` 为 NULL 时两边各自怎么算」
（模拟器上确实存在 3 个 NULL bucket 视频，但都不在 Camera，故不触发）。
**要定案得再拿一次用户设备上的证据**（那个相册页截图 + `content query` 两个表的 bucket 名），代码不动。

### 五、出货与门禁

- 版本 **739 / 0.62.51-liangqing**，包 `两清-r927-CardStack拆文件-0.62.51.apk`，134,899,628 B，
  md5 `5c7fa4b9161693c8fa1ee16afb3b932a`；dex 19 个、最高 **207**（`NasDeckScreenKt`），`PASS (<255)`。
- GATE（`--rerun-tasks` 全量）：**1652 / 0 失败 / 8 skipped** + detekt 0 + lint 0 Error。
- 出货包已在本机模拟器装过并跑完上面的五段锚点（`.shots/r927_18..20`）。**S10e 未装 739**。

## r926（2026-11-28 10:3x–10:5x）—— 交接整理：真机不可用，CardStack 那刀停在 WIP 分支

### 一、这一轮为什么没代码进 master

S10e 的无线调试本轮连续掉线三次（`adb devices` 空、`mDNS` 无广播、`reconnect offline` 拉不回来），
按仓库规矩「**动 `CardStack` 必须真机滑一轮**」，那把已经改完的刀**不能留在 master 上冒充完成**。
所以：**master 保持与出货包 738 一致，未验证的改动单独放分支**。

### 二、WIP 分支：`wip/r926-cardstack-sidecards`

- 内容：把 `SwipeableCardStackContent` 里「底层卡片(Prev) / 中层卡片(Next)」两个静态块**纯搬移**到
  新文件 `DeckSideLayers.kt`（`DeckPrevSideCard` / `DeckNextSideCard`）。
  内容逐字未改，只把外层捕获的 7 个值改成参数；拆成两个函数是因为 detekt 不允许一个 Composable
  并排两个顶层发射源。
- 效果：`SwipeableCardStackContent` **1441 → 1379 行**；`CardStack.kt` **1713 → 1652 行**。
- 机器门禁：**1652 / 0 / 8** + detekt **0** + lint **0 Error**（已在分支上跑过）。
- **没做的**：真机手势回归（左滑/右滑/点卡进查看器/下滑归类/上滑删除+撤销）。

**怎么接着干（三步）**：

```bash
git checkout wip/r926-cardstack-sidecards
cmd //c ".\gradlew.bat :app:assembleDebug"
# 装机后按 docs/DECK-GESTURE-ZONES.md 五段锚点逐条滑
```

- 全通过 ⇒ `git checkout master && git merge wip/r926-cardstack-sidecards`，
  升 `versionCode 739 / versionName 0.62.51`，`python tools/lq_ship.py --name "…-0.62.51.apk"`，
  再把本节与 TODO P1-7 改成「已验证」。
- 有任何一条手感不对 ⇒ **直接丢弃分支**（`git branch -D wip/r926-cardstack-sidecards`），
  不要带着问题改。

### 三、下一刀为什么不能继续"纯搬移"了

`SwipeableCardStackContent` 剩下的 1379 行是**拖拽状态机本体**：
约 50 个 `remember` 状态（`dragOffsetX/Y`、`dragRotation`、`dragAlpha/Scale`、`lockedDirection`、
`isDragging/hasDragged`、三个阈值振动标志、`dragStartTime`、归类模式的一整套 selectedIndex…）
同时被「3 个 `detectDragGestures` 回调」和「顶层卡片渲染 + Genie 覆盖层」读写。

再往下拆必须做**状态持有者重构**：把这些状态收进 `rememberDeckDragState()` 一个类，
再把手势回调与渲染各自下沉。这一步改的是**行为边界**（状态读写时机、重组范围），
风险比纯搬移高一个量级 —— 按仓库口径属「必须真机逐条验」的活，不要在没设备的时候开。

**另一个更保守的选项（零行为风险）**：把 `SwipeableCardStackContent` + `SwipeableParams`
整体搬到 `SwipeableCardStackContent.kt`（纯文件移动，函数体一行不改），`CardStack.kt` 降到 ~290 行。
它的收益只是「文件不再 1700 行」，函数仍是 1379 —— 如果只是嫌文件大，这条路随时可做且不需要设备。

### 四、给下一手的现状盘（别重复查）

| 项 | 状态 |
|---|---|
| 出货基线 | **738 / 0.62.50**（`两清-r925-图库回前台自刷新-0.62.50.apk`，S10e 已装过） |
| P0-2 release 端到端 | ✅ 全通（通知 r922 / OCR r924） |
| P1-9 图库回前台刷新 | ✅ r925 已修并真机验过（边界：只覆盖新增，删除不触发） |
| P1-7 大文件 | 剩 `SwipeableCardStackContent`（状态机）与 `MainActivity`（已定案拆不动） |
| 待拍板 | 4 条，见 `docs/TODO.md`（release 出货口径 / 搜索别名本地化 / 最大 20 张入口 / …） |
| 已知未验 | 隔离区永久删除（不做）、大小不同页有数据、相似算法准确率、ColorOS 胶囊 |

### 五、真机连接的实测经验（省下一手的时间）

- S10e 熄屏后无线调试**经常直接断**，`adb devices` 会从 `offline` 变成消失；`adb reconnect offline` 有时要连试 3 次。
- 稳妥写法：**一条命令内自包含** `adb start-server; adb -s "$S" wait-for-device; …`，串名用
  `adb-R58M21V1JTB-Zzsjom._adb-tls-connect._tcp`（`adb devices` 现取）。
- `adb mdns services` 在设备断连时会返回空列表 —— **空列表不等于没设备**，要结合 `adb devices` 看。
- S10e 锁屏 PIN **1234**；判据 `dumpsys trust | grep deviceLocked`（0 = 已解锁）。

## r925（2026-11-28 07:2x–07:4x）—— P1-9：图库回前台按「媒体代数」自刷新（出货 738）

### 一、改法

新增 `data/repository/MediaLibraryStamp.kt`：

- `MediaLibraryStamp(maxImageId)` —— 只取 `MAX(_id)`：`LIMIT 1 + ORDER BY _id DESC` 走索引，毫秒级；
  全表 COUNT 在 2.7 万张上要百余毫秒，不值得。
- `MediaLibraryRefresh.shouldReload(prev, now)` —— 首次（prev 为 null）不刷、读取失败（now 为 null）不刷，
  只有代数真的变了才刷。
- `MainActivity`：ON_RESUME（非首次）在池子**非空**时也对比代数，变了才 `resumeReloadTick++`；
  加载**开始前**先读代数、**成功后**落账 —— 加载期间又新增的，下次 resume 还会再刷（幂等）。

为什么不用 ContentObserver：那会监听所有媒体写入（含本 App 自己的导入/复制），
用户整理到一半可能被重排牌堆。回前台对比一次既便宜又不会打断操作。

### 二、真机验证（Galaxy S10e / Android 12 / 0.62.50）

1. App 停在图库 → 推 `P1NINE PROBE 925` 并触发媒体扫描；
2. 按 HOME → 重新打开 App（**不杀进程**）；
3. Camera 相册首格就是这张探针图，相册页显示「8 张照片 · 3 个视频」；
4. 搜索 `P1NINE` → 「找到 1 张 · 照片文字命中 1 张」（搜索排序用的就是 `allImages`，命中即证明列表已换）。

### 三、边界与残留

- **只覆盖新增**：`MAX(_id)` 在系统相册里**删除**照片时不变，回 App 可能还留着已删那几张
  （下拉刷新/重启可恢复）。删除要另找信号，不做进这里是为了保住这条检查的零成本。
- **残留观察（疑似老问题，已记 TODO P1-9 末尾）**：图库**瓦片**仍写「Camera 10 张」，
  而相册页是 8 张照片 + 3 个视频 = **11**；**下拉刷新后瓦片仍是 10** ⇒ 与本次改动无关，
  是 `AlbumManager.imageCount` 那条计数路径的问题，需要单独排。
  → **r934 已定位并修掉**：不是计数算法，而是图库网格把入参相册抄进本地副本、同步 key 只取 id 集合，见 `## r934`。

门禁 **1652 / 0 / 8** + detekt 0 + lint 0E；护栏 `MediaLibraryRefreshTest` 5 条；
出货 `两清-r925-图库回前台自刷新-0.62.50.apk`（738，S10e 已装并启动自检）。

## r924（2026-11-28 06:4x–07:2x）—— P0-2 收口：OCR 在 release 下验通 + 索引池自刷新（出货 737）

### 一、r922 的「OCR 未验成功」是误判，根因在索引池

证据链（静态可复现）：
1. `MainActivity.allImages` 只在「权限变化 / 显式刷新 / ON_RESUME 且列表为空」三条路上重载
   ⇒ **运行中新增的照片不会进池**；
2. `LocalIndexRunner` 里那个 MediaStore `ContentObserver` 只负责 `wake.tryEmit`，**不换池子**；
3. `OcrIndexer.run` 在 `pending.isEmpty()` 时**在 `TextRecognition.getClient(...)` 之前**就 return
   ⇒ 没有待索引项时推理链压根不加载。

所以 r922 release 实测里的「`/proc/<pid>/maps` 里 mlkit 计数 0」是**没有待索引项的正常表现**，不是 R8 咬掉了。

### 二、修复（`LocalIndexRunner`，唯一改动文件）

- 观察者 `onChange` 置 `mediaDirty = true` 再 `wake`；
- 循环**首帧等待**与**每轮开跑前**都调 `refreshPoolIfDirty(app)`：用 `getAllImages()`（只查图片表，毫秒~0.7s）
  换一份新池子，不再依赖 Activity 推；
- 取数失败不清脏（下次再试）；日志用 `Log.w` + **ASCII**
  （release 的 `-assumenosideeffects` 会剥 v/d/i；新增中文字面量还会撞 `I18nBaselineTest`）。

### 三、真机验证（Galaxy S10e / Android 12）

| 场景 | 结果 |
|---|---|
| **debug / App 前台推图、不重启** | `W LqIndex : media changed, index pool refreshed: 41 photos`；OCR 入库（DB 42 行，文本 `SECOND PROBE 924`） |
| **release / 前台推 `RELEASE PROBE 924`** | 池 41→42；native 侧 `Loading mlkit-google-ocr-models/gocr/...model.tflite`（多个模型） |
| **release / 重启后搜索** | 搜 `RELEASE` → 「找到 1 张 · 照片文字命中 1 张」，缩略图就是探针图 |

结论：**release 的 OCR 推理与索引都正常**；r922 的失败是池子问题，不是 R8。

### 四、顺带暴露 P1-9（未修，已单列）

「不重启直接搜新图」仍然搜不到 —— 索引有了，但搜索排序用的 `allImages` 还是旧列表。
同一根因 ⇒「App 开着时拍的照片，回图库要重启才出现」。修法建议见 `docs/TODO.md` P1-9
（ON_RESUME 用 `MAX(_id)` 轻查询对比后重载），本轮**没有**动 `MainActivity` 的加载时机。

### 五、判据更正（写进 TODO P0-2）

`/proc/<pid>/maps | grep -c mlkit` **不可靠**：`recognizer.close()` 在 `finally`，一轮跑完 ML Kit 就卸载。
可靠判据：① native 的 `Loading mlkit-google-ocr-models` 日志 ② `LqIndex` 池刷新日志 ③ 重启后搜索命中。

门禁 **1647 / 0 / 8** + detekt 0 + lint 0E；出货 `两清-r924-索引池自刷新-P0全通-0.62.49.apk`（737，S10e 已装）。

## r923（2026-11-28 06:3x）—— 会话断档后接手复核：文档对齐 + 全量门禁重跑（无代码改动）

**背景**：上一手在「文档写完、还没开下一轮」处断线（HEAD `6b03ed90` 是纯文档提交）。
工作区没有半成品（无 stash、无未提交 kt）。本轮只做两件事：**把文档拉回真实状态**、**重新证明工作区可构建**。

### 一、对齐的两处漂移（会直接误导下一手）

| 位置 | 漂移前的值 | 实际（已改） |
|---|---|---|
| `TODO.md` 顶部「当前基线」 | 712 / 0.62.24（r896）；i18n 964 处；tests 1578 | **736 / 0.62.48**（r922）；i18n **`migratable=0`**；tests **1644** |
| `HANDOFF.md` 文首 | r919 快照（22:4x），没有 r922 | **r922 快照**，补 `## r922` 段（拆分四刀 / 手势测绘 / 死代码 / MediaInfoSheet） |
| `TODO.md` P1-7 行数 | `NasSyncViewModel 2004`、`SwipeableViewerOverlay 2073` | **1819**、**908**（另注 `SwipeableCardStackContent ≈1441` 是下一刀） |

> 这正是 r916 记过的教训：**照过期 TODO 派活会派到已经修好的东西上**。以后接手先核这三处。

### 二、全量门禁复核（`--rerun-tasks`，41 个任务全部执行）

`testDebugUnitTest` **1644 通过 / 0 失败 / 8 skipped**（273 个结果文件）+ `:app:detekt` **0**
+ `lintDebug` **0 Error**。与 r922 记录一致 ⇒ 断线没有留下未收尾的编译/测试状态。
（编译期仍有 4 条 warning：`NasCleanCancelStateTest` 两处多余 `!!`、两处 `ExifInterface.getLatLong` 过时 API，均为测试代码，不影响门禁。）

### 三、下一步（队列不变，见 `docs/TODO.md`）

1. **P0-2 只剩 release 下的 OCR 推理**未验（通知链已验通）；三步验法写在 TODO 里。
2. **P1-7 下一刀是 `CardStack.kt` 的 `SwipeableCardStackContent`（≈1441 行）** —— 动它必须真机滑一轮，
   按 `docs/DECK-GESTURE-ZONES.md` 五段锚点核；机器门禁测不出手感。
3. 待拍板 4 条（release 出货口径 / 搜索别名本地化 / 最大 20 张入口 / 其它两条已销项）等用户一句话。

## r922（2026-11-28 00:1x）—— 查看器拆分 + 牌堆手势测绘 + 死代码普查（出货 736）

**一、`SwipeableViewerOverlay` 四刀（纯搬移，函数体逐字未改）**：2073 → **908**（-56%）。
拆出 `ViewerContentLoaders.kt`（两个 `LaunchedEffect` 里的 MediaStore / 远端文件头解析 + OCR 读取）、
`SwipeableImagePage.kt`（572）、`RemoteViewerPage.kt`（330）、`ViewerViewChrome.kt`（303，
`OcrTextSheet` / `ViewerActionPill` / `SwipeHintLayers` / `VideoViewerTopBar`）。
清 45 条失效 import；detekt baseline 只删 4 条失效项。盯住的一条：`SwipeHintLayers` 的 `progress`
仍是 `() -> Float` 且仍在 `graphicsLayer` 里相位读（r763 防重组，别改成 state）。
8 条源码护栏改成**跨文件求和** —— 只改「扫哪个文件」，不改「断言什么」。

**二、`DeckScreen` 2463 → 2432 + 手势区测绘**：抽 3 个纯函数到 `DeckScreenCalc.kt`
（`nasBacklogToDeckItems` / `restoreCleanupScope` / `albumsContainingBucket`）。
关键发现写进 `docs/DECK-GESTURE-ZONES.md`：**`DeckScreen.kt` 里 `pointerInput`/`detectDragGestures` 出现次数为 0**，
拖拽本体在 `CardStack.kt` 的 `SwipeableCardStackContent`（≈1441 行）。改 CardStack ⇒ 验手感；
改 DeckScreen ⇒ 验结果（index 动没动、撤销回不回得来），两者坏掉的表现完全不同。

**三、`NasSyncViewModel` 2004 → 1819**：`cleanBacklog` 全家下沉到 `NasCleanBacklogActions.kt`（398 行，
两个窄口接口 `CleanBacklogHost` / `Bookkeeping`）；原「按函数体切片」的源码护栏改成行为测试（搬移即失效的坑）。

**四、`MediaInfoSheet` 宽屏抬升**：不是「没吃导航栏 inset」（r480 起就有），真病根是 720dp 上底行距屏底
`nav+20 ≈ 44dp` < a11y 裁带 77.3dp（与 r914 同一机理）。照抄 OcrTextSheet 的写法
（`background` → `navigationBarsPadding` → `padding(bottom = 宽屏 token)`），补 `MediaInfoSheetWideLiftTest` 4 条。

**五、死代码普查（`docs/DEADCODE-AUDIT-r922.md`）**：private/internal 层基本干净（A 档仅 1 行，决定不删：
那行 KDoc 是 7dp 的唯一解释）；大头在 public 层 —— **54 个零引用公共 API / 575 行**
（`SystemAlbumSyncManager` 9 / `ImageHashCache` 5 / `AlbumManager` 8）。B 档 37 个设计令牌判定不动。

门禁 **1644 / 0 / 8** + detekt **0** + lint **0 Error**。

## r921（2026-11-27 23:0x–00:1x）—— **i18n 真债归零**（89 → 0）

`python tools/lq_i18n_baseline.py` 报 **`migratable=0`**。这是 P1-8 的结案。

### 迁掉的 18 处

| 文件 | 处 | 做法 |
|---|---|---|
| `CollectionPages` | 7 | 回执/按钮文案走 `stringResource`；`folderTail` 的兜底键**不迁**（见下） |
| `CleanupLedgerCsv` | 4 | 加 `resources: Resources` 参数，`HEADER` → `HEADER_RES: IntArray`（列顺序仍钉在数据层） |
| `NasSyncViewModel` | 3 | 复用既有的 `ui(@StringRes)` helper（**它是 `AndroidViewModel`，本来就自己解析资源**） |
| `CollectionScreen` | 1 | `badgeLabels` / `entryBadges` 收 `recordingLabel`，由 `CollectionDerived.build(resources)` 传入 |
| `LqDateFormat` | 1 | 加 `unknownText` 参数，5 个调用点各自传 |

### 锁掉的 9 处（之前被误算成 migratable，是**虚高**）

`RecycleGrouping`(1) / `StorageStatsManager`(1) / `PhotoSearchRanking`(1) / `CollectionPages`(1) /
`CollectionScreen`(1) / `AlbumManager`(2) / `MainActivity`(2) / `NasSyncViewModel`(1)

**其中 4 处是分组键或排序键**：`UNGROUPED = "未分类"`、`groupBy { … ?: "未知" }`、
`groupBy { … ?: "其他" }`、`folderGroupLabel()` 的返回值。
迁进资源**不会报错**，而是让回收站/按文件夹分组在运行时**静默错乱**，且没有任何测试会红。

### 三条这轮撞出来的经验

1. **`migratable` 会虚高**：锁定清单原本的规则是「文件里有该锁的+该迁的 ⇒ 一律不锁，宁可高估」。
   但那些文件早年的用户文案已经迁走、只剩判据/开发者消息时，整文件锁**不违反**该规则。
   `docs/i18n-locked.txt` 里已补了这条判据（r919 段）。
2. **回执判型靠文案反推是个横向陷阱**：`NasReceiptPolicy.fromLegacyText` 用
   `startsWith("已撤销")` / `contains("移入隔离区")` 推类型，决定撤销胶囊 3 秒还是 6 秒、有没有撤销按钮。
   迁这类文案**必须先把类型显式化**（`DeckDisposeOutcome.quarantined`），否则英文环境撤销入口静默消失。
3. **参数化"键"是错的方向**：我试过给 `folderTail` 加 `rootLabel` 参数，编译直接炸出 **5 个文件 7 处调用点**，
   而且多数在拿不到 Context 的纯函数里（`GalleryGrouping` 等）。**函数被多处调用 + 返回值当键 ⇒ 判定为键，不迁。**

### 收尾
门禁 **1639 / 0 / 8** + detekt 0 + lint 0 Error；出货 `两清-r921-i18n归零-中英对齐-0.62.47.apk`；
备机 S10e 装 735 启动正常（牌堆渲染、5 张待整理）。**中文逐字未变**，故未做逐像素比对。

## r918（2026-11-27 22:4x）—— 真机复验：r915/r916 三处「改完没看过」全部通过

设备 S10e（`SM_G970U`，**Android 12 / API 31**，density 540 = 320dp，手势导航），装 732 实测。

| 项 | 结论 | 证据 |
|---|---|---|
| **A 通知（r916 去前台服务）** | ✅ 通过 | `NotificationRecord id=1001 channel=tabula_fluid_cloud category=progress flags=ongoing(0x2) actions=1 vis=PUBLIC`；通知栏显示「还剩 5 张 / 点击继续整理」；**无播放控件、无进度条**（三星走通用分支）；点击热态 0.8s、冷态均可回 App；回 App 后立即 cancel，`pending` 5→0 |
| **B 宽屏视频页控制条（r915）** | ✅ 不重叠 | 720dp、回收站的 `test_white_portrait.mp4`（该页有「恢复/彻底删除」动作行）：控制条底 **1888** vs 动作行顶 **2021** ⇒ 相距 **133px ≈ 89dp** |
| **C 撤销胶囊 + 批量条同屏（r914）** | ✅ 不重叠 | 720dp：胶囊 `[390,1903][689,2016]` vs 批量条容器 `[24,2027][1056,2128]` ⇒ 相距 **11px ≈ 7dp**；vs 图标行顶 2039 ⇒ 15dp |

**A 这条的价值**：设备是 Android 12（无 `POST_NOTIFICATIONS` 运行时权限），而 r916 把前台服务整块拆成了普通通知。
**证实它真的还能弹、点得回、回来自动撤** —— 这条坏了用户就完全收不到「还剩 N 张」，且没有任何测试能覆盖。

### 三条必须记住的实验事实

1. **「同一次批量动作同时产生撤销胶囊和批量条」做不到** —— 回收站点「还原」、隔离区点「恢复/删除」，
   一提交多选立刻退出、批量条同时消失。要拿到同屏必须：**先普通删一张产生胶囊（6 秒窗口内）再长按另一张进多选**。
2. **视频页 `actions == null` 时 r915 那段不生效** —— 图库直开的视频查看器既没有动作行、也没有信息胶囊/收藏/分享，
   所以测不了。**只有回收站/隔离区那种带「恢复/彻底删除」动作行的视频页才成立。**
3. **视频控制条约 3 秒自动隐藏**，隐藏后 `uiautomator` 里完全没有控制条节点 ⇒
   控制条 bounds 只能靠截图像素量。**以后自动化验证视频页会踩这个坑。**

### 一条误报（记下来防止未来重蹈）

设备 lane 报「720dp 回收站宫格排版错乱、相邻 tile bounds 互相压」。**逐条核对后证伪**：

- `[274,207][539,406]` 与 `[542,207][807,737]`：x 区间 274–539 / 542–807，**横向不重叠**
- `[6,207][271,356]` 与 `[6,359][271,889]`：y 区间 207–356 / 359–889，**纵向不重叠**（隔 3px）

裁图目视确认：四个瓦片里是**完整的手机截图**（状态栏、底部导航栏都在），高度差异来自截图本身宽高比不同
（`aspectRatio` 被 `coerceIn(0.5f, 2f)` 限幅，同一行高度可差 4 倍）。

⇒ **瀑布流里「同 y 起、不同高」是正常形态，不是重叠。** 判重叠必须比同一列（同 x）的 y 区间。

### 副作用（真机测试的代价，下次要防）

- **隔离区 42 项 → 40 项**：一次「批量删除 + 点撤销」后仍是 41（疑似提交还是生效了），另 1 项被「恢复」测试移出。
  ⚠️ **以后真机测试要避开隔离区的真实条目**，或者先记一份清单，否则每轮都在消耗真实数据。
- App 内「整理进度提醒」开关 false → true（未还原）

### 一个偶发（只 1 次，未复现，不当 bug）

通知栏刚展开时点通知：通知被清、`pending` 仍 5、App 未拉起。随后同样操作复测 3 次全正常。
倾向是展开动画期间的误触，无代码证据。

## r917（2026-11-27 22:1x）—— 通知补单测 + 删死代码 + i18n 降到 25（出货 733）

### 一、`MainActivity` 的「拆不动」有了数据

结构地图：**只有 5 个顶层声明**，其中 `TabulaApp` 一个 `@Composable` 占 **2134 行（79%）**。

按「外层状态耦合数」统计 26 个 content lambda：

| content | 行数 | 耦合 |
|---|---|---|
| `deckContent` | 332 | **58** |
| `albumViewContent` | 124 | 19 |
| `settingsContent` | 119 | 28 |
| `statisticsContent` | 84 | 8 |
| `quarantineContent` | 6 | 2 |

**低耦合的全是 3–7 行的纯导航行，高行数的耦合 19–58 ⇒ 不存在「中等大小 + 低耦合」的块。**
这才是这个文件拆不动的真原因（不是没时间），以后别再无脑派「按行数对半切」。

### 二、真减行的一块是死代码

`performDelete`（43 行）**从初始提交起就零引用**：无调用点、无 `::` 引用、文档未提。

删除前核过它用到的每个符号：`recordCullIntent` 另有 6 处、`verifyDeletion` 2 处、
`deletedImages` 8 处、`deleteImage` 在 `FileOperationManager:156` 内部仍被调 ⇒ **无孤儿**。

`MainActivity` 2715 → **2661**。

> ⚠️ 这轮唯一的「真减行」是删死代码。**别再靠删注释压行数** —— 行数不是目标，
> `TabulaApp` 难拆是因为 60+ 个 `remember` 状态交叉引用。

### 三、`FluidCloudService` 补了 10 条行为测试

r916 之前它是全仓唯一「行为级重写且零测试」的模块（只有源码字符串护栏）。
现覆盖：渠道幂等 / `notify(1001)` / `cancel` / pending 写入与归零 / `remaining=0` 不发 /
开关关着不发 / 无权限不发 / 重复 `show` 只刷新不叠加 / 通用通道形态 / 零死锁扫描。

### 四、一条「永远红」的断言（写测试的典型坑）

初版写 `assertFalse(extras.containsKey(Notification.EXTRA_PROGRESS))` —— **恒失败**。

**平台 `Builder` 默认就往 extras 写 `EXTRA_PROGRESS=0` 和 `EXTRA_PROGRESS_MAX=0`**，
而 `NotificationManager` 只在 **`progressMax > 0`** 时才画进度条。

⇒ **测「没有某个 UI 元素」，要看决定渲染的那个字段，不是 extras 里有没有这个 key。**
正确写法：`assertTrue(extras.getInt(EXTRA_PROGRESS_MAX, 0) <= 0)`。

### 五、i18n 29 → 25

| 文件 | 做法 | 关键点 |
|---|---|---|
| `CollectionDerived` | 只给 `build()` 加 `resources` 形参 | **9 个字段仍是 String** ⇒ `@Immutable` 契约与 `remember` 键不变；复用既有 `cs_item_count` plurals，零新增 key |
| `NasConnectionBannerPolicy` | 改 `@StringRes` + 带默认值的形参 | ViewModel 调用点一处不用改 |
| `TrashDeleteFeedback` | `context.getString(...)` | **不只是 i18n**：原来英文环境下这条「删除失败」提示也是中文，而它是失败的唯一反馈 |

### 六、两条待拍板（没修）

1. **`pendingBatchRemaining` 是只写不读的死状态** —— r916 去掉 Service 之后彻底没有读者，
   只剩 `show`/`hide` 两个写点。建议删（连同 pref key），但要连刚加的 3 条断言一起调整。
2. **`show(ctx, 0)` 早返时不清零 `pending`**，与 `hide()` 的语义不一致。因该字段无读者，暂无可见影响。

## r896（2026-11-27 06:32–06:55）· 五路并行 i18n：五页归零（1027 → 964），P2 底栏热区复验证伪

> 版本 **712 / 0.62.24-liangqing**，出货包 `两清-r896-五页i18n-0.62.24.apk`
> （134,457,216 B / md5 `5b257cb929d5e336e3be3efc3d2fc360`，dex 19 个最高 `NasDeckScreenKt=208`，红线 PASS）。
> **出货口径仍是 debug**（`lq_ship.py` 一个字没动；release 换口径仍在「待拍板」第 4 条）。

**改了什么（5 个源文件 + 10 个新资源文件）**

| 页 | 迁移前 → 后 | 新资源文件（中英成对，键数） | 备注 |
|---|---|---|---|
| `TagOrganizeScreen` | 14 → 0 | `strings_tag_organize.xml` 14 | 纯替换 |
| `OnboardingScreen` | 14 → 0 | `strings_onboarding.xml` 12 | 两处品牌名复用既有 `app_name`（**英文环境读 `Cull`**） |
| `ReminderSettingsScreen` | 12 → 0 | `strings_reminder_settings.xml` 12 | `ReminderSpec` 字段 `String` → `@StringRes Int`，同文件内结构改造 |
| `VibrationSoundScreen` | 11 → 0 | `strings_vibration_sound.xml` 11 | 纯替换 |
| `SettingsScreen` | 12 → 0 | `strings_settings_main.xml` 11 | 「取消」复用公共池既有 `common_cancel`，**公共池未改** |

全仓 **1027 → 964 处 / 116 → 111 文件**（`python tools/lq_i18n_baseline.py` 实测）。5 个新文件共 60 键，**零死键**（每键源码都有 `R.string.` 引用），中英键集合逐文件相等。

**怎么验的**
1. 编译：`compileDebugKotlin` 首跑即绿（1m12s），无返工。
2. 门禁：`testDebugUnitTest` **1578 / 0 / 8**、`detekt` 0、`lintDebug` **0 Error / 173 Warning**、`assembleDebug` 成功（3m13s）。
   本轮**没有**出现 r895 那种 Robolectric 默认 en 的红 —— 事先扫过 `app/src/test` 里这 43 条中文值，只命中文件路径字符串与注释，无字面量锚点。
3. **中文逐字保真（脚本级）**：从 `git show HEAD:<file>` 抽字面量、归一化 `${x}` / `%1$d`，与资源值做多重集比对 —— 除「两处品牌名」「一处 `取消`」为**复用既有键**外，其余逐条相等。
4. **备机实跑 + 逐像素（Galaxy S10e / 320dp / 浅色，装 712 确认 `versionName=0.62.24-liangqing`）**：
   设置主页（滚到顶）、标签收纳、振动与声音、提醒设置 —— **四页 `ImageChops` bbox 全 `None`**（裁掉状态栏 y<120 与底部手势条 y>2235）；
   **对照组**（振动与声音 vs 提醒设置）bbox 非空 ⇒ 比对灵敏度有效。
5. **未验**：`OnboardingScreen`（首启才出现，备机上已过首启，没造首启态）、英文环境、字号 2.0、宽屏 720dp。

**账要记的**
- lint Warning **171 → 173**、`PluralsCandidate` **123 → 124**（新迁的英文 `%d ...`）。不是 Error，门禁照绿；修 `<plurals>` 仍是待单独一轮的结构改造。
- **「能直接派的 Composable 页」到此清空**。下一批 i18n 必须做结构改造：非 Composable 的（`SettingsRowEnv 117` 搜索别名待拍板 / `NasSyncViewModel 66` / `VisionQueryMap 61` / `CrashLog 40` / `MediaInfo 38` / `NasScanReport 38` / `CardPlaceResolver 34` / `NasIsolationFeedback 22` / `SystemTrashCheck 20` / `DeckMedia 17`）、enum 构造参数文案（`CollectionScreen 42`）、`MainActivity 46`。**别再按「一页一 lane 机械替换」派。**

**顺带闭环一条 P2（不是改代码，是纠错）**：`底部动作栏只有图标可点` —— 备机多选态实测，**先点「取消」回到无框状态**（截图核对），再**只点「删除」文字行**（y=2148，比 `uiautomator` 报的 clickable 下缘 2113 还低 35px）**正常弹出「删除图片」确认框**。
`uiautomator` 把标签文本节点裁到容器边界（`[870,2103][940,2113]`）造成"标签在热区外"的假象 ⇒ **不是 App 缺陷，无需修复**，旧记录当轮 adb 掉线取不到 bounds，属误记。

## r895（2026-11-27 04:59–05:4x）· 四路并行 i18n：四页归零，全仓 1116 → 1027

> 版本 **711 / 0.62.23-liangqing**，出货包 `两清-r895-四页i18n-0.62.23.apk`
> **出货口径仍是 debug**（`lq_ship.py` 一个字没动；release 换口径仍在「待拍板」第 4 条）。

**改了什么（4 个源文件 + 8 个新资源文件）**

| 页 | 迁移前 → 后 | 新资源文件（中英成对，键数） |
|---|---|---|
| `AlbumTagManagementScreen` | 29 → 0 | `strings_tag_mgmt.xml` 28 |
| `DeckGalleryGrid` | 21 → 0 | `strings_deck_gallery.xml` 20 |
| `MonthDrilldownPicker` | 17 → 0 | `strings_month_picker.xml` 14 |
| `CategorizedAlbumsView` | 22 → 0 | `strings_albums_view.xml` 19 |

全仓 **1116 → 1027 处 / 120 → 116 文件**；4 个新文件共 81 键，**零死键**（每键在源码里都有 `R.string.` 引用）。

**三条判断（都不是机械替换，已记进 TODO P1-8）**
1. **星期标签拆 7 个独立键**，没用 `string-array`：`I18nResourceParityTest` 对数组只比名字不比内容，用数组等于放弃逐条护栏；英文 `S M T W T F S` 与中文同为单字符 ⇒ 7 列等宽行宽度不变。
2. **「取消」两个出处共用一个键**（`deck_gallery_common_cancel`）：值相同，不硬造两个键。将来若"面板取消/取消全选"要分英文措辞，拆键即可。
3. **没迁的只有非中文符号**（`✕ ✓ • — 📅 › 🖼️`、单空格占位符）与 `Log.d` 日志 —— 本批四个文件里**没有**被判据耦合的中文串。

**这轮唯一真红点（Robolectric 默认 locale 是 en）**
`GalleryGridUnifiedTest` 用 `bounds("NAS 清单")` 锚定 NAS 段头；文案一进资源，Robolectric（`@Config` 不带 locale ⇒ en）解析成 `NAS Lists`，节点找不到。
**改法不是把断言改回字面量**，而是 `ApplicationProvider.getApplicationContext().getString(R.string.albums_view_nas_section_title)` 取当前 locale 的值当锚点 —— 判据（段头左缘对齐瓦片左缘）不变、与语言解耦。
另两处静态断言按 r893/r894 的既有口径改钉「资源键 + 资源值」：
`DeckRestartAndQuarantineRepairTest`（清理原图的 `contentDescription`）、`BrowseStateMemoryTest`（勾选图标的「已选中」）。

**怎么验的**
1. 门禁：`testDebugUnitTest` **1578 / 0 / 8**、`detekt` 0、`lintDebug` **0 Error / 171 Warning**、`assembleDebug` 成功。
   （首跑红 1 条 —— 就是上面的 locale 问题；这是**真红**，不是假红，所以改的是断言写法而不是重跑。）
2. 中文逐字保真：四条 lane 各自用「HEAD 原文抽字面量 → 归一化插值 → 与资源值做多重集比对」，81 键全部命中，无一处标点/空格变化。
3. **备机实跑（Galaxy S10e / 320dp / 浅色，装 711 确认 `versionName=0.62.23-liangqing`）**：图库页目视逐条核对 ——
   标题「图库」、分组「手机图集 · 2 个图集」、瓦片「11 张 / 4 张」、NAS 段「NAS 清单 · 上次扫描 05:27」、
   NAS 行「NAS 独有 · 28497 项 · 已扫…」「NAS 重复 · 199 项」「隔离区 · 42 项」**全部与改前一致**（这是 `CategorizedAlbumsView` + `DeckGalleryGrid` 顶栏的实测）。
   牌堆首页与「整理范围」页也正常。
   **「图集标签管理」页也逐条核对通过**：标题、两段分组说明（含 `\n` 换行位置）、`11 张 / 4 张`、`7 天`（占位符 `%1$d 天`）全部与改前一致。
4. **未验**：装包前后**逐像素比对**（本轮没留 710 的同状态截图，只做了目视）、`MonthDrilldownPicker`（月份层/日层/年层三处数字模板，只做了脚本级渲染比对 —— 走到它要绕「整理范围 → 时间 → 月份」多步，时间不够）、英文环境、字号 2.0。

**账要记的**
- lint Warning **155 → 171**，其中 `PluralsCandidate` **106 → 123**（新迁的英文 `%d photos` / `%d albums`）。不是 Error，门禁照绿；修法是英文侧改 `<plurals>` + 调用点换 `pluralStringResource`，属**结构改造**，待单独一轮。
- 下一批能直接派的（已核过是 Composable）：`TagOrganizeScreen 14` / `OnboardingScreen 14` / `ReminderSettingsScreen 12` / `SettingsScreen 12` / `VibrationSoundScreen 11`。
  已核过**不是** Composable、要结构改造的：`NasIsolationFeedback 22`（`const val` 无 Context）、`SystemTrashCheck 20`、`DeckMedia 17`、`GalleryGrouping 14`、`CardPlaceResolver 34`、`MediaInfo 38`、`NasScanReport 38`、`CrashLog 40`。

## r894（2026-11-27 03:25–04:1x）· 两批五路并行 i18n：七页归零，全仓 1337 → 1116

> 版本 **710 / 0.62.22-liangqing**，出货包 `两清-r894-七页i18n-0.62.22.apk`
> （134,372,768 B / md5 `e8ef6e1d2a2cd882151447cf4862088a`，dex 19 个最高 `NasDeckScreenKt=207` 红线 PASS）。
> **出货口径仍是 debug**（`lq_ship.py` 一个字没动；release 换口径仍在「待拍板」第 4 条）。

**改了什么（8 个文件，7 个归零）**

| 页 | 迁移前 → 后 | 新资源文件（中英成对，键数） |
|---|---|---|
| `AboutScreen` | 45 → 0 | `strings_about.xml` 46 |
| `DuplicateListScreen` | 42 → 2 | `strings_dup_list.xml` 37 |
| `OcrIndexScreen` | 31 → 0 | `strings_ocr_index.xml` 21 |
| `DisplaySettingsScreen` | 28 → 0 | `strings_display_settings.xml` 44（含 ThemeModeSheet 的 20 条） |
| `ThemeModeSheet` | 20 → 0 | 同上 |
| `SupportScreen` | 19 → 0 | `strings_support.xml` 42（与隐私页共用） |
| `PrivacyPolicyScreen` | 18 → 0 | 同上 |
| `DisclaimerScreen` | 19 → 0 | `strings_disclaimer.xml` 12 |

全仓 **1337 → 1116 处 / 127 → 120 文件**；`docs/i18n-baseline.txt` 已逐文件同步（7 行删除 + 1 行改值）。
`DuplicateListScreen` 剩的 2 处是同一行的 `"本机"`（`bucketDisplayName?.ifBlank { "本机" } ?: "本机"`，既当显示又当判据），故意没迁。

**怎么验的**
1. **文案逐字保真（脚本核，不靠眼）**：把 HEAD 源码里所有字面量按出现顺序拼接（先解码 `\uXXXX`），再断言每个中文资源值都是该拼接串的子串 ⇒ 202 键里 181 条无占位符值 + 21 条带占位符值**全部逐字命中**（含 7 段拼接长文与 8 段三引号原文）；占位符多重集中英逐键相等、键集相等。
2. **零死键**：全仓 `R.string.<key>` 建集合，与 4+2 个新资源文件的声明集求差 ⇒ 空。
3. **零视觉变化（备机 Galaxy S10e / 320dp / 浅色）**：「关于」与「显示设置」两页装包前后各截一张同状态 `screencap`，
   `ImageChops.difference` 裁掉状态栏（0,90,1080,2280）后 **bbox `None`** ⇒ 逐像素一致。
4. 门禁：`testDebugUnitTest` **1578 / 0 / 8**、`detekt` 0、`lintDebug` **0 Error**（155 Warning + 4 Information）、`assembleDebug` 成功。
   出货包已装到备机，`versionName=0.62.22-liangqing` 确认。

**坑（记下来，下轮别再踩）**
- **`PrivacyPolicyScreen` 漏了 `import com.tabula.v3.R`**，门禁第一次红在 `Unresolved reference 'R'`（21 条）。
  agent 写了 `R.string.*` 却没加 import —— 派活模板里应当明确要求"改完自己 grep import"。
- **判"是否新增文案"不能直接 `grep 中文`**：源码里大量字符串是 `\uXXXX` 转义，grep 中文必然搜不到。
  我因此误判 lane A 自造文案并发了纠正指令（它当场用 python 解码反驳，是对的）。正确姿势见 TODO 的 P2 行。
- **静态护栏要顺手改锚点**：`EmptyStateUnificationTest` 原本断言 `DuplicateListScreen.kt` 源码含「累计清理」「待释放」，
  迁走后必红 ⇒ 改成断言 `values/strings_dup_list.xml` 的**值**仍含这两串，语义不变（"这两行文案没丢"）。
- lint `PluralsCandidate` 从 7 涨到 **106**（新迁英文串大量 `%d photos`），不是 Error，但要有人单独一轮改 `<plurals>`。
- **校验脚本本身有两个坎**：① 源码里长段落用 `"""…"""` 三引号原串，只按单引号正则抓会漏 ⇒ 我一度误判 3 段隐私文案不一致，
  补一条三引号分支后 8 段全 `OK`；② 资源里要保连续两个空格（致谢名单）必须给整串加外层引号，**aapt 会把外层引号剥掉**，
  所以校验脚本要先 `t[1:-1]` 再比，否则会以为界面上多了一对引号。

**没验**：英文环境实际观感（只做了中文环境逐像素比对）、宽屏 720dp 与字号 2.0 下这 8 个页面。
**留给下一轮**：`SettingsRowEnv 117`（搜索别名，需拍板）/ `NasSyncViewModel 66` / `VisionQueryMap 61` / `MainActivity 46` / `CollectionScreen 42`（enum 构造参数，结构改造）。

---

## r893（2026-11-27 02:0x–02:2x）· 三路并行 i18n + release 真机冒烟 8 条

> 版本 **709 / 0.62.21-liangqing**，出货包 `两清-r893-三页i18n与release冒烟-0.62.21.apk`
> （134,262,676 B / md5 `c0a3ab931adf656820070bc1b02986e6`，dex 最高 `NasDeckScreenKt=208` 红线 PASS）。
> **出货口径仍是 debug**；release 只做到"构建 + 冒烟"，换口径进「待拍板」第 4 条。

**改了什么**
1. **P0-2 release 包首次真机冒烟（备机 Galaxy S10e / 320dp / 浅色）8 条全通**：
   拍牌首页（卡片 + 图片解码正常）→ 图集（手机图集 2 个 + NAS 清单三瓦片）→ 回收站（1 项待处理）→
   NAS 独有（28497 项、缩略图加载正常）→ 搜索（「已索引 12 张照片」⇒ Room/OCR 读得出来）→
   综合统计（19.49 MB + 每相册 88.4%/11.6%）→ 导出 CSV（真的弹出 `documentsui PickActivity`）→
   主题（深色 ⇄ 跟随系统，测完恢复「跟随系统」）。**顺带闭环 P1-1 的 release 侧**：
   「最大 20 张照片」行 + 点「查看」进页（6.27/3.64/2.46 MB 降序）。
   **签名验证**：debug 709 能**原地覆盖** release 708 ⇒ `debug.keystore` 复用有效，未来换口径不丢 prefs/Room/台账。
   ⚠️ **没验**：WebDAV 真删/真移、WorkManager 后台任务在 release 下的行为（自动化只覆盖 8 条主链路）。
2. **P1-8 三页并行 i18n**（每页一个新资源文件、中英成对、中文值逐字不变）：
   `NasSyncScreen` **191 → 12**（`strings_nas_sync.xml` 156 键）、`SettingsRowEnv` **155 → 117**（`strings_settings_env.xml` 34 键）、
   `NasDuplicateGroupsScreen` **75 → 0**（`strings_nas_dup.xml` 60 键，基线行删除）。
   **全仓 1629 → 1337 处 / 129 → 127 文件**，`docs/i18n-baseline.txt` 已逐文件同步。
3. **三处静态护栏改锚点**（`NasDeckAlignmentTest` ×3、`BatchProgressReminderTest` ×1）：断言从"中文字面量"换成
   "资源键 / 读新建资源文件"，**语义一条没改**（例：统计行仍要求"一次 `stringResource` 吃下组数/副本/可释放三段"）。

**门禁**：`testDebugUnitTest` **1578 / 0 / 8**；`detekt` 0；`lintDebug` **0 Error**（147 issue 全是 Warning/Information）；`assembleDebug` 成功。

**坑（记下来）**
- **release 包不能 `run-as`**（不可调试）：想读 `shared_prefs` 复核状态一律行不通 ⇒ 改看 UI 文案（这轮就是靠设置页那行
  「跟随系统」确认主题已恢复）。
- 设备时钟比宿主快约 1 分钟，**别拿截图时间戳推算"本轮用了多久"**（我按截图误判成 30 分钟，实际才 13 分钟）。
- 备机上 **连按两次返回会退出 App 到三星天气**（这轮犯了两次）：设置页 → 返回一次就回图库；搜索页要按**两次**
  （第一次只收键盘）。判当前页永远先 `dumpsys window | grep mCurrentFocus`。
- `uiautomator dump /sdcard/x.xml` 与 `cat /sdcard/x.xml` **两条都要 `MSYS_NO_PATHCONV=1`**，漏一条路径就被 MSYS 改写。

**验证到什么程度**：编译绿、门禁全绿、release 8 条链路真机走通、debug 709 覆盖安装成功、主题已还原。
**没验**：release 下 WebDAV 破坏性操作与后台任务；宽屏 720dp 与字号 2.0 下本轮的 i18n 页面（改的是文案来源，不动布局）。

---

## r892（2026-11-27 01:0x）· 四路并行：release 构建打通 / 图库回顶 / 三页 i18n

> 版本 **708 / 0.62.20-liangqing**，出货包 `两清-r892-三页i18n与图库回顶及release构建-0.62.20.apk`
> （134,119,008 B / md5 `e0a949c94856eb310f0a78aad4161f28`，dex 最高 `NasDeckScreenKt=207` 红线 PASS）。
> **出货口径仍是 debug**（`lq_ship.py` 一个字没动）。

**改了什么**
1. **P0-2 release 变体第一次真的构建成功**。① `signingConfig = signingConfigs.getByName("debug")`
   —— 复用 `~/.android/debug.keystore`，`signingReport` 确认 release/debug 的 SHA1 完全一致（能原地覆盖安装）；
   ② `proguard-rules.pro` 删掉 `-keep class androidx.compose.**` 与 `-keep class coil.**`（两家都自带 consumer rules），
   ML Kit 整包保留、补 `mlkit_vision_text.**`。
   **实测：137 MB / 19 dex / 80.7 MB → 57.8 MB / 单 dex 7.7 MB，`application-debuggable` 消失。**
   ⚠️ **`splits { abi }` 故意没做**：它对所有变体生效，debug 产物会改名成 `app-arm64-v8a-debug.apk`，
   `lq_ship.py` 会立刻断 ⇒ 等于偷偷换了出货口径。要做先改脚本。
   ⚠️ **release 包没在真机跑过一条流程**，R8 咬反射只能靠冒烟证伪 —— 下轮第一件事。
2. **P1-6 前半：图库主页「点顶部固定区回到最新」**（r294 口径，相册内页/清单页早就有）。
   `DeckGalleryGrid.kt` 的 `GalleryTopBar` 加**必填** `onScrollToTop`（漏传编译不过），
   挂在标题那一层 `Box` 上、`indication = null`，选择模式不加。
   **备机实测（Galaxy S10e / 320dp）**：滚动态 → 点顶栏空白区 → 与初始顶部态 **`ImageChops` bbox `None`**（逐像素一致）；
   对照组「滚动态 vs 顶部态」bbox 非空 ⇒ 比对本身有效。搜索/设置图标各自仍能打开对应页，深色主题顶栏正常。
   **同一组截图还证明了另一件事**：707 与 708 的顶栏区域逐像素零差异 ⇒ 加 `Box` 这层重构没有动观感。
3. **P1-8 三页 i18n 并行**（每页一个新文件、中英成对、中文值逐字不变）：
   `TutorialScreen` 54→0（`strings_tutorial.xml`）、`PersonalizationScreen` 41→0（`strings_personalization.xml`，
   2 条复用已有 `settings_row_*`）、`StatisticsScreen` 58→1（`strings_statistics.xml`，剩的是 `error(...)` 开发者消息）。
   **全仓 1781 → 1629 处 / 130 → 129 文件**，`docs/i18n-baseline.txt` 已同步（三行归零、两行删除）。

**门禁**：`testDebugUnitTest` **1578 / 0 / 8**；`detekt` 0；`lintDebug` **0 Error / 86 Warning**（r891 是 77，
多出的 9 条全是新资源带出来的：`strings_statistics.xml` 7×`PluralsCandidate` + 2×`TypographyEllipsis`，已记 TODO P2）；
`assembleDebug` 成功。

**坑（记下来）**
- `tools/lq_i18n_baseline.py --file` 的路径是**相对 `app/src/main/java` 且带 `com/` 前缀**（`com/tabula/v3/...`）。
  写成 `tabula/v3/...` 不会报错、只会**什么都不改**（还打印 `baseline written`），很容易误判成"已更新"。
- 计数归零的文件会**整行从基线里消失**，不是写成 0 —— `git diff` 里看到 `-` 行才是对的。
- 备机 adb 端口每轮都变，`adb devices` 里已有的那条就是它（这轮 `192.168.6.73:36079`）；
  熄屏时 `exec-out screencap` 只得到一张全黑 14 KB 图 —— 先 `input keyevent 224` 唤醒。
- 顶栏热区实测要点：点搜索图标后**键盘会挡住整屏**，此时按一次返回只收键盘；连按两次返回才回图库页。
  别把「同尺寸的两张截图」当成点击失败（这次就差点误判）。

**验证到什么程度**：编译绿、门禁全绿、备机 320dp 实测（浅色 + 深色 + 主题恢复 `theme_mode=SYSTEM`）、
退货前逐像素 A/B。**没验**：宽屏 720dp 与字号 2.0 下的顶栏热区；release APK 的任何一条真机流程。

---

## r891（2026-11-27 00:1x）· 图库底部胶囊留白 + 组件指南页 i18n

> 版本 **707 / 0.62.19-liangqing**，出货包 `两清-r891-图库底部胶囊留白与组件指南页i18n-0.62.19.apk`
> （137,022,078 B / md5 `ed29fc91d17a431922d60a1c0ff13f0c`，dex 最高 `NasDeckScreenKt=207` 红线 PASS。
> ⚠️ 体积比 r890 记的 134.0 MB 大了 3 MB，但**解压后总量完全一致（129.3 MB）**，差在压缩率/对齐，不是内容变多。）

**改了什么**
1. **P2「底部胶囊压内容」（加了余量，但原缺陷没复现出来）**：`CategorizedAlbumsView` 的
   `contentPadding.bottom` 由写死 `100.dp` 改成 `100.dp + ((fontScale - 1f).coerceAtLeast(0f) * 24).dp`
   （假定胶囊高度里有一行文字随字号缩放：`4+8+行高24+8+4 = 48dp @1.0`，每 +1 倍字号长高 24dp；
   **这个假定没被证实** —— 实测 dump 里胶囊段高只有 146px≈43dp，并没有随 2.0 长到 72dp）。
   **fontScale = 1.0 时增量恒为 0，逐字仍是 100.dp**（正常字号零变化）。
   ⚠️ **诚实结论**：备机 320dp + 字号 2.0 下，**706（改前）与 707（改后）在同一状态都看不见“压住”**
   —— 图库滚到底时最后一行完整可见，最后一行文字底 y=1571px、胶囊顶 y=1961px，空 390px。
   所以这处改动是**预防性留量，不能记作“已修复”**；原报障的复现路径待用户补（哪一页/数据量/是否多选态）。
2. **`WidgetGuideBottomSheet` i18n**：38 处中文字面量 → 24 处迁进新建的 `strings_widget_guide.xml`（中英一对），
   剩 **14 处全是 `Log` 日志**（工具口径把日志也计数，属预期）。全仓 i18n 基线 **1805 → 1781**，
   `docs/i18n-baseline.txt` 里该文件已调到 14。

**门禁**：`testDebugUnitTest` **1578 / 0 / 8**；`detekt` 0；`lintDebug` **0 Error**（77 warning）；`assembleDebug` 成功。

**两个坑（都值得记住）**
- **注释里别写 `15.sp` 这类字面量**：`FontSizeTokenTest` 扫的是源码文本，注释里的 `fontSize = 15.sp` 会被当成硬编码字号而红。
  改成「只覆盖了字号（未改行高）」这种描述性写法即可。
- **迁完 i18n 必须同步调小 `docs/i18n-baseline.txt`**（`tools/lq_i18n_baseline.py --write --file <路径>`），
  否则 `I18nBaselineTest` 会因"基线虚高"红。本轮两页（TopBar 6→2、WidgetGuide 38→14）都做了。

**验证到什么程度**：备机（Galaxy S10e，320dp，字号 2.0）已对 **706 与 707 各拍一遍并 dump 坐标**，结论见上：
两个版本都看不到遮挡 ⇒ 原缺陷**未复现**。下一轮不要在这条上继续加余量，先等用户给复现路径。

---

## r890（2026-11-26 23:5x）· 两路并行：snooze 落盘 / 顶栏无障碍文案

> 版本 **706 / 0.62.18-liangqing**，出货包 `两清-r890-snooze落盘与顶栏无障碍文案-0.62.18.apk`
> （134,001,716 B / md5 `41490ed7081dd736323c259739c4d1cf`，dex 最高 `NasDeckScreenKt=208`，红线 PASS）。

**改了什么**
1. **P1-2「稍后处理」终于活得比进程长**。原来 `MainActivity` 里是 `remember { mutableStateOf(emptySet<Uri>()) }`，
   杀进程重进图库又弹，旁边就是不可回头的「删除原图」。现在新增 `data/preferences/SnoozeStore.kt`
   （`SnoozeEntry` + 纯函数 `pruneSnooze` + `encode`/`decode`，落盘 `<uri>\t<millis>` 存 `getStringSet`），
   三处接线：进组合时读盘并按 7 天清、拿到当批 `cleanableResult` 后再按"源文件仍有效"清并回写、
   `onDismiss` **合并**落盘（不覆盖别的批次）。护栏 `SnoozePruneTest`（6 条，纯 JVM）。
   **边界口径**：`elapsed >= 7×24h` 即过期；钟往回拨按未超期保留（宁多记一天也不误删）。
2. **P1-3b 顶栏四条 `contentDescription` 进资源**：新建 `res/values/strings_a11y.xml` + `values-en/strings_a11y.xml`
   （4 个键，两文件键集合逐字相同）。**中文值与原文逐字一致 ⇒ 中文环境零变化**；英文环境 TalkBack 不再念中文。
   随之把 `docs/i18n-baseline.txt` 的 `TopBar.kt` **6 → 2**（全仓 1809 → 1805）——
   **注意**：`I18nBaselineTest` 是"只减不增"的闸，**迁完一个文件必须同步调小基线**，否则它会红。

**门禁**：`compileDebugKotlin` 绿；`testDebugUnitTest` **1578 / 0 / 8**；`detekt` 0；`lintDebug` **0 Error**（77 warning）；`assembleDebug` 成功。

**没验到哪一步**：P1-2 **只到门禁绿**。目视需要"有待清理原图"的状态（备机上造不出来），
所以"杀进程重进图库不再弹"仍是**推理结论**。已知残余风险：清理用 `getCleanableUrisForAllAlbums()` 的返回值当 alive 集合，
若媒体索引尚未就绪只返回部分结果，可能把仍有记录的 URI 判死 ⇒ 极端情况下多弹一次（不丢数据）。

**顺带记一笔**：本轮把原子任务从"每小时 + 单轮 25 分钟"改成"**每小时 :30 + 单轮 35–45 分钟**"，
因为平台**最小间隔就是 1 小时**（分钟级 RRULE 被明确拒绝；双任务错开 30 分钟的尝试实测会落在同一分钟附近，已放弃）。

---

## r889（2026-11-26 23:1x）· 三路并行：大文件入口 / 副标题 / i18n 护栏

> 三路 agent 并行（白名单不重合），协调者统一编译 + 门禁 + 出货。**这是 r888 之后的第一轮**，
> 版本 **705 / 0.62.17-liangqing**，出货包 `两清-r889-大文件入口接线与副标题修复与i18n护栏-0.62.17.apk`
> （133,999,956 B / md5 `823e0271a33c5aecb22c9c005fd478bf`，dex 最高 `NasDeckScreenKt=207` 红线 PASS）。

**改了什么**
1. **P1-1 大文件页从"死入口"接通**。旧记录把根因记成"`StatisticsScreen` 调用点少传两个实参"，实际还深一层：
   链路断在**中间层 `StorageOpportunityCard`**（它从未把这两个参数继续传给 `OpportunityRowsContent`），
   所以 r610 判断"传进去也从未渲染"是有依据的，但删参数的动作把唯一入口也一起删了。
   现在 `StatisticsScreen` → `StorageOpportunityCard` → `OpportunityRowsContent` **三层显式透传，且都不给默认值**（漏传编译不过）；
   `MainActivity.statisticsContent` 用 `remember(mediaForAlbums) { topLargeFiles(mediaForAlbums).sumOf { it.size } }`
   与大文件页同一口径（`TopLargeFilesScreen.kt:57` 同一个函数），并补上全仓**第一个** `currentScreen = AppScreen.TOP_LARGE_FILES`。
2. **P1-4 副标题优先级**：`CollectionPages.kt` 两处 `subtitle =` 改调新纯函数 `collectionSubtitle(...)`（同文件 `internal`）。
   **旧描述里"`== 1` 时多一个空段"是误判** —— 真正症状是 `paths.size > 1` 时 `else` 分支把 `" · " + 时间` 整串卷进去 ⇒ **时间戳消失、处数顶位**。
   护栏 `CollectionSubtitleTest`（8 条），其中"多路径时时间戳仍在"是回归钉。
3. **P1-3a i18n 资源护栏**：新建 `I18nResourceParityTest`（4 条：文件成对 / 键集合相等 / 占位符多重集相等 / plurals 与 array 名字集合），
   纯 JVM 读 XML，不依赖 Robolectric。**当前基线是绿的**，所以它是"以后防止退回去"的闸门。

**门禁**：`compileDebugKotlin` 绿；`testDebugUnitTest` **1571 / 0 / 8**（比 r888 的 1559 多 12 条，全是本轮新护栏）；
`detekt` 0；`lintDebug` **0 Error**（75 warning，20 error 被 baseline 压住，无新增）；`assembleDebug` 成功。

**P1-1 已闭环（2026-11-26 23:20，备机 Galaxy S10e 实测）**：装 705 → 牌堆右上「设置」→「数据与存储 › 综合统计」→「立即扫描」
→ 下滚，**「最大 20 张照片 / 合计 19.49 MB / 查看」出现**，点「查看」**进入大文件页**（照片/视频页签，6.27 / 3.64 / 2.46 MB 降序）。
环境上踩到的坑记一笔：**模拟器 AVD 名为 `tdashcam_phone`，归另一个项目用**（前台被 `com.tdashcam.studio` 抢走、adb 反复 offline），
所以从本轮起设备验证改用**备机无线调试**（PIN 见 `MEMORY.md`）。**仍未验**：`topLargeFilesBytes == 0`（空图库）时统计页是否与改动前逐像素一致。
- 本轮**没有**碰 P0-2 release 管道（口径不变，仍是 debug 包 + `lq_ship.py` 写死 `apk/debug/`）。

**⚠️ 以上 r889–r896 段落均为历史记账，不要当现状读；当前状态看**文首「🚨 换手第一屏」**+ `docs/TODO.md`。**

---



## 📌 共享组件收口：已完成 / 未完成一览（r742–r758）

> 详细病根、证据、护栏见 `docs/SHARED-COMPONENTS-AUDIT.md`。这里只给「接手要立刻知道的事」。

### ✅ 已完成（可放心，有护栏）

| 轮次 | 内容 | 共享件 | 护栏 |
|---|---|---|---|
| r742 | 撤销/回执胶囊六处一个锚点 | `UndoSnackbarAnchor` | `UndoSnackbarFeedbackTest` |
| r743 | 尺寸格式化五份→一份 | `LqSizeFormat` | `LqSizeFormatTest` |
| r743 | 手机独有归类弹层封面同源 | `albumCoverPool` | `PhoneOnlyClassifyPickerTest` |
| r745 | 查看器**接口层**合并（一条 items + 一套回调） | `ViewerItem` | `ViewerPipelineUnificationTest` |
| r749 | 日期展示格式 12 处收口 | `LqDateFormat` | `LqDateFormatTest` + `DateFormatUnificationTest` |
| r750 | 选择态顶栏四处 | `LqSelectionTopBar` | `SelectionTopBarUnificationTest` |
| r751 | 卡片角标计算两份 | `rememberImageBadges` | `MediaBadgeUnificationTest` |
| r752 | 查看器缩放钳制/归位 | `ViewerZoomPolicy` | `ViewerZoomPolicyTest` |
| r753 | 视频首帧两处 | `VideoPoster` | `VideoPosterAdoptionTest` |
| r755 | NAS 三页顶栏 + 三处空态 | `LqTopBar` / `EmptyStateView` | `EmptyStateUnificationTest` + `LqTopBarConsistencyTest` |
| r756 | 双击「放大 ↔ 缩回」倍率两页一个口径 | `ViewerZoomPolicy.nextDoubleTapScale` | `ViewerZoomPolicyTest`（含源码守卫） |
| r757 | 上滑提示胶囊让开页码条 / NAS 维护卡文字色 | `ViewerSwipePolicy.HINT_TOP_PADDING_DP` / `LqColor.primaryText` | `ViewerSwipePolicyTest` + `GlassContrastGuardrailTest` |
| r758 | 最后 3 处自建确认框收口（全库零 `AlertDialog`） | `LqConfirmDialog`（+icon/content/confirmEnabled 槽） | `LqConfirmDialogOnlyTest`（全库扫描） |

### ✅ r764 补掉的第三条：手机独有宫格 HDR（详见 0.34 与审计 §一之三）

`hdrProbe`（基础类型探针）→ `BrowserItem` → `MediaBrowser` 宫格调 `rememberHdrBadge`，
与手机图集同一缓存/同一检测；并发上限 3、只问 HDR。护栏 `PhoneOnlyGridHdrTest`。

### ⏸ 未完成（剩 2 项，均判定「不该硬合」，**不要直接动手**）

**① ~~确认对话框 3 处~~ ✅ r758 已全部收口**（用户本轮明确授权：「重点处理审计里提到的问题」）
- `LqConfirmDialog` 扩三个槽：`icon`（标题图标）/ `content`（警示块、勾选列表）/ `confirmEnabled`。
- `MainActivity`「删除原位置的照片」→ icon + content 槽；`NasSyncScreen`「逐项过目并放行」→
  content 槽（滚动勾选列表）+ confirmEnabled；`DuplicateListScreen`「全部重置」→ 直接换（**接受**
  从页面私有 `infoBg/infoText` 向全局弹窗观感看齐）。
- `LqConfirmDialogOnlyTest` 的**例外名单已清空**，并新增全库扫描：任何 `AlertDialog(` 出现即红。

**② 内容型顶栏 2 处（`AlbumViewScreen` / `PhotoSearchScreen`）**
- 相册页：emoji + 双行统计（时间·地点）+ 点击标题回顶。
- 搜索页：返回键与搜索输入框同一行。
- **这不是「重复实现」，是功能结构不同**。要统一必须先设计「带副标题/自定义内容槽的顶栏」，
  属新组件设计，不是收口。**建议不做**。

**③ 查看器渲染器本体合并（`SwipeableImagePage` vs `RemoteViewerPage`）**
- 已完成**接口层**（r745）与**缩放策略**（r752）；对两页逐块扫描后，**只剩 1 处 5 行
  `graphicsLayer` 属性块重复**，无进一步去重收益。
- 剩下的 ~1000 行差异是**本质的**：本地页走 Coil + EXIF/HDR 对比/实况播放/MediaStore 视频；
  远端页走 WebDAV 拉图/鉴权播放/头范围读 EXIF。
- **结论：继续合并属「架构简化」而非「消除重复」，收益接近零、风险是手势/缩放回归
  （r735/r736 已炸过两次）。建议不做，除非用户明确要求。**

### ⚠️ 牌堆能不能合并？（用户问过，已有结论）

**手势引擎与卡片壳早就合并了**：手机牌堆与 NAS 牌堆都用同一个 `SwipeableCardStack`
+ 统一模型 `DeckItem.Local/Nas`（r657）。**不需要再合**。

没合的是两个**页面级外壳**：`DeckScreen`(2610 行) 与 `NasDeckScreen`(632 行)。
它们各自持有不同状态机（本机批次/图集清理/NAS 清理/分批队列/断点恢复），
不是「同一实现抄两遍」。合并属重构高风险区，**建议不做**。

---

---

## ✅ 两条主线的结案（r795–r824，共 30 轮）

### ① 液态玻璃「收边」清单（`docs/GLASS-EDGE-CHECKLIST.md`）—— **全部结案**

| 项 | 结论 |
|---|---|
| G-01 两枚底部胶囊共用 `GlassDockTokens` | 已落地 |
| G-02/03 模糊 14→18dp、白只在边缘 | 已落地 |
| G-04 采样禁 `positionInRoot()` | 已改 `layerCoordinates.localPositionOf` |
| G-05 ModeToggle 亮边 | **实测判定不改**（与手写真玻璃同一套边语言） |
| G-06 圆角令牌 | 已落地（`GlassShape`） |
| G-07 滚动边缘渐隐 | **用户拍板不做**（廉价近似实测看不出效果；真做要 mask，成本高收益不确定） |
| G-08 手写兜底 vs 真玻璃 | **全部实测判定不改**（ModeToggle r802 + chip r816，两态同位置都有暗边下陷） |
| G-09 顶栏下阴影 | 不做 |

### ② Compose 集合不可变（性能审计 §五）—— **92 条 → 剩 17，且全是"决定不做"**

累计修 **75 条**。做法与判据（后续维护沿用）：

- **凡进入 `@Composable` 参数的 `List/Set/Map`，一律 `ImmutableList/Set/Map`**；调用点转换。
- **整库级（上千条）必须 `remember` 住**再转；**图集级/几十条以下**直接 `.toImmutableList()`。
- **优先在"源头"转**（如 `imageMap`、`mediaForAlbums`），下游组件跟着改签名即可，调用点零改。
- **参数壳子类（每次重组新建的 `<X>Params`）不转**：无跳过收益，加 `@Immutable` 反而有"误跳过导致不更新"的风险。
- 剩余 17 条 = 14 条参数壳子字段（判定不做）+ 1 条 `FolderPickerDialog.selected`（改一次崩 4 处状态逻辑，已撤回）+ 2 条随 `AlbumChips` 一起删掉。

**这轮新增的三条硬规矩（都踩过，别再踩）**
1. **lint 的「filtered by baseline」数字必须 `--rerun-tasks` 才可信** —— 增量构建会吃缓存，我因此差点把 408→404 写成"没掉"。
2. **改函数签名前先切出该函数的签名区间再改** —— 整文件 `replace` 会撞上同名参数（`onNavigateBack` 在一个文件里出现过 3 次）。
3. **参数改成 `Immutable*` 会传染由它初始化的本地状态**（`var x by remember { mutableStateOf(参数) }`），赋值处要同步 `.toImmutable*()`；踩过两次（标签管理页、图库宫格）。

## 🐞 近期回归修复

### r825（2026-11-25 14:1x）—— 浅色 + **关玻璃**时，整理范围页顶部四段与「筛选」条**框全隐形**（出货 648）

- **根因**：`CleanupModeToggle` 容器与「筛选」折叠条直接用 `LqColor.fillOnCard(浅)` = **#F2F2F7**，
  而它们铺在**页面底**上，`LqColor.background(浅)` 也是 **#F2F2F7** ⇒ 同色隐形。
  玻璃**开**时页面底是渐变（`lqScreenBackground` → `liquidGlassBackdrop`），所以只有关玻璃才暴露。
- **修法**：这三处内嵌面改 `LqColor.fillStrong`（浅 #E5E5EA / 深 #2C2C2E）。
  **深色零变化**（`fillOnCard(深)` 与 `fillStrong(深)` 同为 #2C2C2E），只修浅色。
- **实测**（备用机 648）：浅色+关 / 浅色+开 / 深色+关 三态各一帧，四段框、筛选条、面板内 chip 全部可见；
  深色观感与修改前一致。
- **排查其余 10 处 `fillOnCard`**：`LqButton` / `NasActionStyle` / `AlbumSelectionSheet` / `StatisticsScreen`
  / `TutorialScreen` 的用法都在**白卡或白色弹层**上（`#F2F2F7` 与白有对比）⇒ 无同类问题；只有本页铺在页面底。
- **护栏**：`GlassContrastGuardrailTest` 新增 2 条 Pin（容器 / chipBackground 必须 `fillStrong`）。

### r826（2026-11-25 14:3x）—— 「已扫/命中」文案说清 + 两行等高（出货 649）

**用户问**：整理范围顶部「已扫两万多，命中九千多」的「命中」是什么意思？
**代码口径**：「已扫」= 整库媒体数（`allItems`，与整理范围无关）；「命中」= 其中判定为
**实况照片**或**屏幕录制**的条数（`MediaFeatureScanner` 的 `hits`，两类取并集；认不出的返回 null 不算命中）。
所以「两万多 / 九千多」= 全库约四成是实况或录屏，**属正常**，不是扫描失败。

**改法（用户选 A）**：
1. 文案直译：`已扫 21,351 项` / `其中实况 / 录屏 9,142 项`，**两行写死**（`\n`，不靠自动换行）。
2. 计数带千分位（文件内 `Int.grouped()`）。
3. **两行整体高度 = 右侧「重新扫描」按钮高度**：`Row.height(IntrinsicSize.Min)` + 按钮 `.fillMaxHeight()`
   —— 结构保证，不写死 dp；文案变长短时自动跟随。

**实测**：设备上两行文案块 `98px`，按钮内文字与文案块中心对齐（1473.5 vs 1473）⇒ 高度一致。
⚠️ **按钮方框的像素级截图拿不到**：备用机（三星）的系统「助手浮动菜单」正好悬在该按钮上方挡住它 ——
这是已知系统浮层陷阱，改用结构证明（IntrinsicSize + fillMaxHeight 必然等高）代替像素比对。

**护栏**：新增 `ScopeScanCopyTest`（4 条：禁「命中」直显 / 必须写明实况·录屏 / 必须 `\n` 两行 / 必须千分位）。

### r827（2026-11-25 14:5x）—— 「重新扫描」按钮被撑高（我上一轮引入的）+ 顶栏 dex 抽取（出货 650）

**报障**：整理范围页「重新扫描」按钮变得非常高，始于 r826 改左侧文案。
**根因（我的锅）**：r826 用 `Row.height(IntrinsicSize.Min)` + 按钮 `.fillMaxHeight()` 想「两行文案多高、按钮多高」。
陷阱在 `IntrinsicSize.Min` 与 **`weight(1f)` 同时用**：测量固有高时宽度不可知，`Text` 的最小固有高按
**「每行一个字」**估算（两行文案 ⇒ 十几行的高度），按钮 fillMaxHeight 就被撑爆。
**修法**：改用**固定行高** `SCAN_ROW_HEIGHT = 34.dp`（两行 16sp + 上下 1dp），按钮 fillMaxHeight 正好 34dp。
实测：文案块 96px（≈34dp）、按钮文字中心与文案块中心同为 1473 ⇒ 等高；按钮不可能超过 34dp（行高是常量）。

⚠️ **教训写进记忆**：`IntrinsicSize.Min` + `weight` + 长文本 = 高度爆炸，别用这招做「等高」。

**顺手压 dex**：`TopBarContent` **179 → 榜外（<150）** —— 把右侧 4 枚图标组抽成 `TopBarActionGroup`
（只读子树，值 + 回调，零状态写回）。审计确认它已从 ≥150 名单消失。
仍高：`NasDeckScreen` 204 / `CollectionScreen` 188 / `TabulaApp` 183 —— 这三个都是 600–1200 行的协调层，
文件里 r506b/r573c/r610 已经抽过一轮，再降需要「一个屏一轮 + 真机复验」，不做批量硬改。

### r828（2026-11-25 15:1x）—— 「重新扫描」按钮**第二次**报障：上一轮补丁打错了行（出货 651）

**用户复测**：650 装上后按钮仍然非常高。
**真相**：这个页面有**两处一模一样的 Row**（「扫描 NAS」行 与 「扫描概况」行），r827 的替换命中了**第一个**，
`height(SCAN_ROW_HEIGHT)` 加到了 NAS 行；真正出问题的概况行**没加**，而它的按钮带着 `fillMaxHeight()`
⇒ 在 `Column` 里吃满剩余高度 = 非常高。
**修法**：两行都写死 `SCAN_ROW_HEIGHT`（34dp）。实测 651：文案块 96px、按钮文字中心与文案块中心同为 778，
截图确认按钮已是正常胶囊高度。
**护栏**：`ScopeScanCopyTest` 增加「`height(SCAN_ROW_HEIGHT)` 恰好出现 2 次」——同形 Row 只改一处必红。

⚠️ **教训（比代码本身值钱）**：这个文件里同形 Row/Composable 成对出现，**改之前先用唯一锚点（如文案字符串）
定位再向上找最近的 `Row(`**，不要用「形如…的片段」直接 replace —— r827 就是这么错的，而且编译与测试全绿，
只有用户肉眼能发现。

### r829 / r830（2026-11-25 15:5x）—— 扫描行：行距放宽 + NAS 行不再裁字（出货 653，**r829 的中间态有实物缺陷，已由 r830 修正**）

**用户报障**：整理范围 → NAS tab，「扫描 NAS」按钮样式/高度与图集·时间不一致，左边两行文字**显示不全**；
另外两行文字行距太挤，希望放宽并把按钮高度同步。

**根因（我 r827 埋的）**：为了让按钮和两行文字等高，我给两处 Row 都加了**死高度** `height(34.dp)`。
NAS 那行的说明更长，被 34dp 硬裁掉一行。

**两次修正的教训链（都出了实物问题，值得记）**：
| 版本 | 做法 | 结果 |
|---|---|---|
| r826 | `height(IntrinsicSize.Min)` + 按钮 `fillMaxHeight()`（行内 `weight(1f)`） | 固有高按「每行一个字」估算 ⇒ 按钮被撑爆 |
| r827/r828 | 行上 `height(34.dp)` | NAS 行文字被裁 |
| r829 | 行上 `heightIn(min = 40.dp)` | 没有上限 ⇒ `fillMaxHeight` 吃到**整页高度**，按钮竖贯全屏 |
| **r830（现行）** | **行不限制高度**（交给内容），**按钮各自 `height(40.dp)`** | 两行完整显示、按钮与文字视觉等高 |

**最终参数**：`SCAN_LINE_HEIGHT = 18.sp`（原 16sp，用户要放宽）、`SCAN_ROW_HEIGHT = 40.dp`（按钮固定高）。

**实测（备用机 653）**：
- 图集 tab：`已扫 11 项` / `其中实况 / 录屏 0 项` 两行完整，按钮为正常胶囊、与两行齐平；
- NAS tab：`扫描 NAS 与手机的对账差异` + `（只读，不动任何文件）` **两行都完整出现**（此前第二行被裁），按钮同款。

**护栏**：`ScopeScanCopyTest` 改为钉「两颗按钮各有 `height(SCAN_ROW_HEIGHT)`」「页面内**不许出现** `fillMaxHeight()`」。

### r831（2026-11-25 16:2x）—— 牌堆无障碍（TalkBack）五动作（出货 654）

按 `docs/AUDIT-2026-11-25.md` 的 **A（P2-01）** 落地，用户拍板的四点全部照做：
1. 动作集合：**保留 / 隔离 / 打开大图 / 归类到图集 / 撤销上一张**；
2. 朗读只报位置：`第 N 张，共 M 张`（不报文件名 —— 原相机命名会泄露拍摄场景）；
3. 「保留」与手指翻页**同一条路径**（同样写「已看过」）；
4. **撤销上一张** = 回退索引 **+** 撤掉那张的「已看过」。

**实现要点**
- 顶卡挂 `semantics(mergeDescendants = true)`，`customActions` 按回调是否接通动态生成
  （`onCardClick` 为空不给「打开大图」；`onDownSwipeTrigger` 为空不给「归类」——SWIPE_AUTO 模式底部有可点的标签 chip，不需要这条）。
- 新增 `AppPreferences.unmarkSeen(key)`：**必须真删** —— 只回退索引不撤标记，那张照片会被永久排除在整理池外，
  用户以为撤销成功却再也见不到它。
- 「撤销」链路：`CardStack.onUndoPrevious` → `DeckScreen`（算 prevIndex、调 `onUndoKeep`）→ `MainActivity`（`unmarkSeen` + 计数回落）。

**验证到哪一步**
- ✅ 设备实测：牌堆卡片节点 `content-desc="第 1 张，共 11 张"`（`uiautomator dump`）。
- ⚠️ **自定义动作没有端到端跑过**：备用机有 Samsung TalkBack，我把它临时启用后截了图，但 adb 没法驱动
  TalkBack 的「本地上下文菜单」手势（需双指折线滑动），所以五个动作目前只有**源码护栏**保证存在。
  下次请真人开 TalkBack 读一遍：聚焦顶卡 → 菜单里应看到五项。
- ⚠️ **dex**：`NasDeckScreenKt` 204 → **206**（语义 lambda 被内联；红线 255 仍 PASS）。继续往上要留意。

**护栏**：新增 `DeckAccessibilityTest`（4 条：位置文案 / 五个动作标签 / `customActions` 挂载 / 撤销必须真的 unmarkSeen）。

**下一步**：宫格的无障碍（用户要求「牌堆 + 宫格一起」）—— 每格补内容描述与「打开/选择」语义，注意朗读冗长。

### r832（2026-11-25 16:3x）—— r831 的 lint 真修 + 重新出货 655

r831 出货后跑全量门禁，`DeckContent` 报 `ComposeParameterOrder`：`videosLoading`（老债）与
我新加的 `onUndoKeep` 都带默认值却夹在无默认值参数之间。按规矩**真修**（两项挪到默认值区末尾，调用点全命名参数），
lint 回到 **0 Error**，重新出货 **655**（654 作废，功能相同但门禁未绿）。

**证据**：lint 0 Error（26W，filtered 360）+ tests 1487/0/8 + detekt 0 + dex PASS(**206**)。

### r833（2026-11-25 17:0x）—— 宫格无障碍朗读（出货 656，第一阶段收尾）

用户选的是「牌堆 + 宫格一起」，这轮补宫格：`PhotoGridItem` 以前只有图片、**没有可读文案**，
TalkBack 只能念「按钮」；现在朗读 `第 N 张，共 M 张`（与牌堆同口径：**只报位置，不报文件名**）。

- 序号**只数瓦片**（组头 `GalleryCell.Header` 不算）—— 在页面里 `remember(gridCells)` 建一次
  `key → 序号` 映射 + 总数，避免每个瓦片各自 count（会退化成 O(n²)）。
- 语义挂在根 `Box` 的 **`combinedClickable` 之前**：点击/长按（含「长按进多选」）语义仍由 `combinedClickable` 提供，
  两者共存 —— 所以「打开」与「选择」不需要另造自定义动作。
- 实测（656，备用机 Camera 图集）：`content-desc` 依次为 `第 1 张，共 7 张` / `第 2 张，共 7 张` …

**踩坑**：护栏测试里用含 `\n` 的多行串去 `contains` 源码 —— 源码是 **CRLF**，断言直接红。已改成两段单行断言，
并在测试里写了注释。这是「源码字符串断言」的通用坑，之前 r831 也差点中。

**证据**：tests 1487/0/8 + detekt 0 + lint 0 Error（26W，filtered 360）+ dex PASS(206)。

**第一阶段（A：无障碍）到此完成**：牌堆五动作 + 宫格位置朗读。下一步按清单是 **B（P0-02 隔离区还原不并回「大小不同」）**。

### r834 / r835（2026-11-25 18:0x–18:3x）—— NAS 密码加密落盘（出货 657）

按 `AUDIT` 的 **P0-05** 结论、用户拍板 **A（Keystore 自加密）**：密码不再明文存在 `liangqing-nas.xml`。

**实现**
- 新增 `SecretBox.kt`：Android Keystore 里生成 **AES-256-GCM**（不可导出密钥，`setUserAuthenticationRequired(false)` ——
  后台 Worker 也要用），密文格式 `enc:v1:base64(iv||ciphertext)`；不引 `security-crypto`（该库已进入维护模式）。
- 加解密核心拆成纯 Kotlin 的 `SecretToken`（不依赖 Android）⇒ 可以在 JVM 单测里验证。
- `NasPreferences.password`：写入走加密；读取识别前缀，**旧明文首次读到就地加密回写**（同键覆盖，用户无感知）。
- 三级保底：Keystore 不可用 → 退回明文（宁可少一层保护也不能连不上）；解密失败（换机/备份恢复丢密钥）→
  清掉该键并按"没配过"处理，避免拿乱码去连 NAS；`iv` 长度异常也走失败分支。

**实测（657，备用机）**
1. 升级前：`shared_prefs/liangqing-nas.xml` 里是**明文**密码；
2. 安装 657 启动后：同一处变成 `enc:v1:…`（自动迁移成功）；
3. 进「设置 → NAS 同步」：页面显示 **「已连接」** ⇒ 密文能解开、且能真实认证。
   （若解密失败，代码会删掉该键 —— 键还在，反证解密成功。）

**单测**：新增 `SecretTokenTest`（5 条：往返 / 密文不含明文 / 每次 iv 不同 / 换密钥解不开 / 前缀判定）；
全量 tests **1495 / 0 / 8**、detekt 0、lint **0 Error**（28W，filtered 360，`--rerun-tasks` 真跑）、dex PASS(206)。

**顺带真修**：`PhotoGridItem` 的 `ComposeParameterOrder` 老债（两个带默认值的开关排在无默认值的 `onClick` 之前），
r833 改这个函数时行号失位暴露。调用点全命名参数，挪位置零影响。
⚠️ 另记：`lintDebug` 增量跑只花 8 秒时**报告是缓存的**（还以为改完仍红）—— 必须 `--rerun-tasks` 才是真结果。

**审计同步纠正**：`P0-02`（隔离区还原不并回「大小不同」）**r787 已修复**并有回归测试
`RestoreMismatchMergeTest`，是审计引用了 HANDOFF 的过时条目；已在 `AUDIT-2026-11-25.md` 更正。

### r836（2026-11-25 19:0x）—— 大字号验收（font_scale 1.3 / 2.0）+ 修「扫描概况被裁字」（出货 658）

按 `AUDIT` 的 **P2-05** 做了一次真实的大字号验收（备用机 S10e，`settings put system font_scale`）。

**1.3 倍（常见无障碍档）**：牌堆、整理范围、设置三页**全部正常** —— 无截断、无重叠、无挤压。
（期间我看牌堆底部「分享/评论/收藏」被压住像是 bug，放大后发现那是**卡片图片自带的内容**，不是我们的 UI。）

**2.0 倍（极端档）发现两处**：
| 问题 | 结论 |
|---|---|
| 「其中实况 / 录屏 9,142 项」第二行被**裁掉后半截** | 🔴 真 bug，已修：文案里已有硬换行，2.0 时每行再折一次 ⇒ `maxLines = 2` 直接截断。**去掉 maxLines**，行不限高自然长高（实测变成 3 行、完整显示）。 |
| 四段选项（全局/图集/时间/NAS）标签换行挤压（「NAS」→ NA/S） | ⚠️ 可读但难看，**待拍板**：A 保持现状（2 字换两行）/ B 字大时切纯图标 / C 该控件横向可滚动 |

**护栏**：`ScopeScanCopyTest` 增加「不许给扫描概况设 maxLines（会裁字）」。

**证据**：tests 1495/0/8 + detekt 0 + lint 0 Error（28W，filtered 360）+ dex PASS(206)。
实测：1.3 三页正常；2.0 修复后 `已扫 11 项 / 其中实况 / 录屏 0 项` 三行完整、按钮不裁。验完 `font_scale` 已还原 **0.8**（备用机原值）。

### r837（2026-11-25 19:3x）—— 大字号下四段控件降级为纯图标（出货 659）

`fontScale > 1.5` 时 `CleanupModeToggle` 只显示图标、不画标签 —— 2.0 倍下「NAS」会被折成 NA/S、「全局」折成全/局，
挤成一团。四个图标本就存在（地球/图片/日历/云），字小（≤1.5）时行为与以前**完全一致**。

**无障碍同步**：只显示图标时，每段补 `semantics { contentDescription = item.label; selected = showAsSelected }`
—— 否则读屏只会念「按钮」，也听不出当前选中哪一段。

**实测（659，备用机）**
- `font_scale 2.0`：四段变四个图标、选中段白底清晰；**点第三段（时间）白底确实移过去** ⇒ 点击未被破坏。
- 恢复 `0.8`：`全局/图集/时间/NAS` 文字与图标全部回来，排列正常。

⚠️ **过程记录（值得警惕）**：我这次做「插语义」的替换**把 `clickable(...)` 的尾随 lambda 吃掉了** ——
编译报 `No value passed for parameter 'onClick'` 才拦住。如果这个 lambda 有默认值，就会静默变成「点了没反应」。
所以新护栏 `ScopeModeToggleLargeFontTest` 除了字号降级，还**钉死 `onModeChange(item.mode)` 必须存在**。

**证据**：tests 1497/0/8 + detekt 0 + lint 0 Error（28W，filtered 360）+ dex PASS(206)。

### r838（2026-11-25 19:5x）—— P0-03 销账第 1 条：确认框按钮单行 **通过**（无新包）

在备用机 659 上实测：图库 → Camera 图集 → 长按进多选 → 全选 7 张 → 删除 ⇒ 弹出「删除图片」确认框，
**「取消」「删除」并排同一行**、正文两行不挤压 ⇒ r763 那条「确认框按钮单行化」**销账**（截图 `.shots/dlg_s.png`）。
验完点「取消」，未真删。

**另外两条没法验，原因写明**（不是"没做"）：
- 播放器「关闭」与页码条同排：备用机 `content query --uri content://media/external/video/media` **无任何视频**。
  要验需要先往备用机放一个视频样本（或用户自己在主力机上开一个视频看）。
- NAS 牌堆横版比例：需要进 NAS 整理会话（读真实 NAS），**要用户在场同意**才做。

「隔离的照片在隔离区找不到」仍缺用户证据三件套，保持挂起。

### r839（2026-11-25 20:0x）—— 完成页显示「已移入回收站 XX MB」（出货 660，P2-04）

整理完成页原来只报张数（`10 张照片 / 3 张删除`），用户看不出「这一轮到底腾出了多少空间」。

- `DeckLocalState` 新增 `markedBytes`（`mutableLongStateOf`），移出内容时 `+= image.size`，开新批与 `markedCount` **一起清零**（12 处）。
- 完成页新增 `markedBytes: Long = 0L`，`> 0` 才显示一行：`已移入回收站 358.0 MB`。
- **文案口径**：只说「已移入回收站」，**不写「已释放」** —— 真正释放要等用户清空回收站。
  （项目老规矩：文案不许替用户宣告 App 没做/做不到的事，r799 踩过一次。）

**验证到哪一步（如实）**
- ✅ 编译 + 全量门禁绿；新增 `CompletionFreedBytesTest`（3 条：完成页显示条件与文案 / 状态累加与清零 / 尺寸格式化）。
- ⚠️ **设备未目视**：要看到这一行必须走完整批（10 张全部移出），而备用机那 10 张是唯一测试集。
  我这轮只试了一次上滑，**屏幕超时没生效、数据未动**（仍是 10 张待整理）。下一轮若你同意，
  可走完整批 → 截图 → 从回收站全选还原（可逆）。

**证据**：tests 1500/0/8 + detekt 0 + lint 0 Error（28W，filtered 360）+ dex PASS(206)。

### r840（2026-11-25 20:1x）—— 补 660 的设备目视，**没成功，但抓到一个新问题**（无新包）

为了看 `已移入回收站 XX MB` 那一行，我在备用机上把 10 张测试图逐张上滑删除（`svc power stayon true` 防超时）。

结果：删到剩 1 张时 `1 张待整理` 正常；**滑掉最后一张后停在「0 张待整理 + 一张旧卡」，完成页没出现**
⇒ 那一行自然也没看到。

代码上这本不该发生：`DeckScreen.kt:1257` 在 `newBatch.isEmpty()` 时会 `deckState = COMPLETED`。
两种可能：① 最后一张走了别的分支（手势收尾与索引回调竞争），`deckState` 没置位；
② 我的连滑（每张 3.5s、纯 `input swipe`）把"完成"帧刷过去或在完成页上又多滑了一次。

已记入 `AUDIT` 的 **P0-06**，附下一轮的复现要求（**手动一张一张**、每张截图）。**这是下一轮的首要项** ——
如果坐实，用户会遇到"整理完最后一张但界面没反应"。

**数据安全**：两次删完都从回收站**逐项还原**（回收站多选没有「全选」，只能一条条来），
设备现在 `10 张待整理`、回收站空；`svc power stayon` 与 `screen_off_timeout` 已还原。

### r841（2026-11-25 20:2x）—— P0-06 销案：**是自动化连滑的假象，用户实测有完成页**（无新包）

用户手动一张张滑，最后**有完成页** ⇒ r840 里「0 张待整理 + 旧卡」不是产品 bug，
是我用 `adb input swipe` 连发抢了动画的节奏（合成手势没有"人手收尾"的间隔，会和 `AnimatedContent` 换场、
索引回弹竞争，把完成那一帧刷掉或留下残帧）。`DeckScreen.kt:1257` 的置位逻辑本身正确。

**方法论补充（已写进 AUDIT）**：验证"流程终态"不能用连发注入手势 ——
要么一张一张等动画并截图，要么请真人点。合成手势只适合验"点得动/点得准"。

**仍未目视**：`P2-04` 的「已移入回收站 XX MB」那一行，需要等用户手机装上 660 后整理完一批看一眼。

### r842（2026-11-25 20:4x）—— 回收站加「全选」（出货 661）

**由来**：为了验 P2-04，我把 10 张测试图删进回收站，**还原时只能一条条长按+点还原** —— 回收站没有全选。
共享顶栏 `LqSelectionTopBar` 本来就支持 `selectAllLabel` / `onToggleSelectAll`，是 r750 当时定的「本页无全选」。

- 接线即可，**不新造控件**；全选用 `it.key`，与手动点选（`StringDragSelectState.itemKey`）**同口径**。
- 选中数 == 总数时文案自动变「取消全选」；空列表不进全选分支。

**设备实测（661，备用机）**
1. 回收站 8 项 → 长按进多选 → 顶栏出现 **「全选」**；
2. 点它 → **`已选 8 项`**，文案变 **「取消全选」**；
3. 点「还原」→ 回收站空、**图库 11 张（Camera 7 + Screenshots 4）全部回来** ⇒ 数据无损。

**顺手真修（第三次同类）**：`BatchCompletionScreen` 的 `ComposeParameterOrder` ——
我上一轮把 `markedBytes` 插在无默认值回调之前、`modifier` 留在最后，**lint 连拦两次**才排成
「无默认值 → modifier → 有默认值」。

**观察（未改，属设计口径）**：从回收站还原的照片**不会**回到「待整理」——它们仍带「已看过」标记
（还原后设备显示 `2 张待整理`，而图库 11 张齐全）。用户可能期待"还原=重新可整理"，
要不要在还原时顺手 `unmarkSeen` 属于产品口径，**待拍板**。

**证据**：tests 1502/0/8 + detekt 0 + lint 0 Error（28W）+ dex PASS(206)。

### r844（2026-11-25 20:5x）—— 回收站还原同时清掉「已看过」标记（出货 662，用户拍板 A）

**问题**（r842 实测撞到）：还原回来的照片仍带 `markSeen`，被 r454 的"永久排除"挡住 ——
图库 11 张齐全、牌堆只有 2 张待整理，用户会以为"还原没生效"。

**改法**：`restoreSoftDeleted` 里对**真正放回的那批**（`stillThere`）调 `preferences.unmarkSeen(image.key)`。
只清这批、不动其它；`markSeen`（翻过去不再出现）的核心行为保留（护栏里有反向断言）。

**设备 A/B 实测（662，备用机）**
- 基线：`4 张待整理`（11 张图，其余已看过）
- 牌堆上滑删 2 张 → `2 张待整理`
- 回收站全选 4 项（含之前从图库删的 2 张）→ 还原 → **`4 张待整理`** ✅
  （不清标记的话只会剩 2 —— 说明修的是真行为）

**证据**：tests 1504/0/8 + detekt 0 + lint 0 Error（28W）+ dex PASS(206)。

### r845（2026-11-25 21:0x）—— P1-03 前置：给测试机补视频样本（无新包）

`P1-03`（VideoView → Media3）此前卡在"备用机没有任何视频"，无法验收。本轮用本机 ffmpeg 生成两个 6 秒小样并推进去：

- `test_landscape.mp4` 1280×720、`test_portrait.mp4` 720×1280（各约 115 KB，`crf 32` 体积极小）
- 用 `am broadcast … MEDIA_SCANNER_SCAN_FILE` 触发入库，`content query` 已能查到三条视频
- ⚠️ `adb push` 到 `/sdcard/...` 必须加 `MSYS_NO_PATHCONV=1`，否则被 Git Bash 转成 `C:/Program Files/...`（本轮踩了一次）

**下一步（可开工）**：加 `androidx.media3:media3-exoplayer` + `media3-ui`，把 `ImageCard.kt` 的 `VideoView`
换成 `PlayerView(useController=false)`，保留现有"离屏 stopPlayback"；顺带验 r763 的「播放器关闭与页码条同排」。

### r846（2026-11-25 21:3x）—— P1-03：播放器 VideoView → Media3 ExoPlayer（**未出货，设备未验**）

**用户一次四问拍板**：① 两处都换（卡片 + 查看器）；② 渲染面用 `PlayerView(useController=false)`；
③ 顺带加倍速 0.5 / 1 / 1.5 / 2；④ 先落代码 + 全量门禁，设备实测另起一轮。

**改了什么**
- `app/build.gradle.kts`：接上 `media3-exoplayer` + `media3-ui`（版本目录 1.5.1 早有定义，此前从未引用）。
- 新增 `ui/components/VideoPlaybackState.kt`：`VideoPlaybackState`（播放态/进度/倍速）、`buildVideoPlayer`、
  `rememberVideoPlayback`（建实例 + 监听 + 离开组合 `release()` + 250ms 进度轮询）。
- 新增 `ui/components/VideoRenderSurface.kt`：`PlayerView(useController=false)` 渲染面 + 共用的
  `PassthroughFrame`（两处此前各写了一个同名类）。
- `ImageCard.kt`：卡片解码面换共享引擎（`loop = true`），删手写 `fitCover()`（改 `RESIZE_MODE_ZOOM`），
  删本地 `PassthroughFrame` 与 4 个无用 import。
- `MediaInfoSheet.kt`：`VideoPlayerSurface` 的 `videoView` 全部换 `playback.*`；渲染面 `RESIZE_MODE_FIT`
  （查看器不裁画面）；控制栏加倍速按钮（单按钮循环，不弹菜单）；看门狗保留 8 秒；`STATE_ENDED` 时
  进度钉在末尾并让控制栏回来；远端鉴权改 `DefaultHttpDataSource` 默认请求头。
- `@androidx.annotation.OptIn(UnstableApi::class)` 三处：`RESIZE_MODE_*` / `DefaultHttpDataSource` /
  `ProgressiveMediaSource` 在 media3 1.x 仍标 `@UnstableApi`。⚠️ Kotlin 的 `@OptIn` 不被 lint 认，
  必须用 **androidx 的那个**（`UnsafeOptInUsageError` 只认 `androidx.annotation.RequiresOptIn`）。

**护栏**：`app/src/test/.../ui/components/VideoPlaybackMigrationTest.kt`（6 条）——无
`import android.widget.VideoView`、两处共用引擎、`useController=false`、`PassthroughFrame` 只有一份、
`Authorization` 头、`release()` 在 `onDispose`、四档倍速 + `setPlaybackSpeed`。

**机器门禁（662，未改版本号）**：tests **1510 / 0 / 8**（+6 条即本轮护栏）+ detekt 0 +
lint **0 Error（30W，baseline 360）** + dex **19 个 / 自研方法 24154 / 最高 206（NasDeckScreen）PASS**；
APK 168,147,622 B。**没出货**（无实测不出包）。

**设备实测：没做** —— `adb devices` 空、`adb mdns services` 无服务。r845 已备好两个样本。
下一轮清单：① 牌堆点播放铺满卡片；② 播放中左右滑能划走且声音停；③ 查看器横/竖版播放与进度条落点
（含 r763「关闭与页码条同排」）；④ 拖动进度、播完控制栏回来；⑤ 倍速四档循环与 2.0× 听感；
⑥ 远端 NAS 视频能播（Authorization）。

### r847（2026-11-25 22:3x）—— P1-03 设备实测：修「播完点播放没反应」（出货 663）

**设备**：0.00 时 `adb devices` 为空、mDNS 无广播，用户重开无线调试后连上备用机 **SM‑G970U**
（`192.168.6.73:33247`）。⚠️ 本环境 adb server 每条命令都会被回收，命令要自带 `adb start-server` + `adb connect`。
牌堆卡片链路在模拟器（tdashcam_phone）补测 —— 真机牌堆顶是用户照片，滑走会写「已看过」，不碰。

**真机实测（r846 包，662）**

| 项 | 结果 |
|---|---|
| 竖版 720×1280（查看器） | ✅ 完整显示、控制栏浮在画面底部、倍速默认 1.0× |
| 横版 1280×720（查看器） | ✅ 完整显示、控制栏落在画面下方留白；页码与「关闭」同一行（r763 一并验到） |
| 倍速四档 | ✅ 1.0 → 1.5 → 2.0 → 0.5 → 1.0（逐档读 `contentDescription` 确认） |
| 播完再点播放 | ❌ **毫无反应**（进度钉在末尾、图标停在播放） |
| 查看器滑到下一张 | ✅ logcat `ExoPlayerImpl: Release 90bafac` + 3 次 `Codec shutdown complete` |
| 返回宫格 | ✅ `Release` + `Codec shutdown complete`（离屏停声的机制证据） |

**模拟器补的卡片链路（清空 MediaStore images 表让牌堆只剩视频）**
- 点卡片播放键：✅ 图标变暂停、视频在卡内播放、`RESIZE_MODE_ZOOM` 左右铺满无黑边；再点变播放（暂停生效）。
- 卡片播中打开查看器：⚠️ 卡片实例**没释放**（logcat 只有新 `Init`、没有旧 `Release`），两实例共存。
  查旧代码：`VideoView` 同样只在组合销毁时 `stopPlayback` ⇒ **与旧版行为一致，不是本次回归**。
  记为观察项（见下「待拍板」）。

**修的真 bug**：`togglePlay()` 在 `STATE_ENDED` 下只 `play()`，ExoPlayer 不会自己回开头 ⇒ 一播就又结束。
改成先 `seekTo(0)` 再 `play()`。复测：播完点播放 → **00:01 正在走、图标变暂停** ✅。
护栏 `VideoPlaybackMigrationTest` 第 7 条钉住这一行。

**门禁（663）**：tests **1511 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 206 PASS**。
**出货** = `两清-r847-播放器迁Media3修重播-0.61.75.apk`（133,662,924 B / md5 `111c6ea1ad7cbc68a468bac2bdb668ce`）。

**待拍板（未改）**：卡片播放中点开大图时，卡片播放器不暂停/不释放（与旧版一致）。
可选：打开查看器时把 `videoPlaying` 置 false（一行），或维持现状。

### r848（2026-11-25 22:5x）—— 打开大图即停卡片播放（出货 664，**663 作废**）

**由来**：r847 实测发现「卡片播中点开大图，卡片实例不释放」（logcat 只有新 `Init`），两个 `ExoPlayer`
同时解码同一段视频。查旧代码 `VideoView` 同款 ⇒ 属既存行为、不是 r846 回归。用户拍板 **A：打开就停**。

**改法（比预估的一行多一步透传）**
- `SwipeableCardStack` 公开签名 + `SwipeableParams` 新增 `viewerOpen: Boolean = false`；
  `SwipeableCardStackContent` 里 `LaunchedEffect(p.viewerOpen) { if (p.viewerOpen) videoPlaying = false }`。
- `DeckContent` 加同名参数透传；`DeckScreen` 调用点传 `viewerOpen = local.viewerState != null`。
- **只做「停」，不做「返回后自动续播」** —— 后者要和用户手动暂停区分（两个暂停原因），未拍板。
- NAS 牌堆（`NasDeckScreen`）不传，默认 false：它的卡不播视频（只有缩略图/角标）。

**模拟器实测（664）**
- 卡片点播放 → `Init 58b9b98`；点卡片空白打开大图 → `Init 372071c` + **`Release 58b9b98`** ✅
- 同一路径在 663 上只有 `Init`、没有 `Release`（r847 记录）。

**门禁**：tests **1512 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 207**（`NasDeckScreen` 206→207，
`SwipeableParams` 多一个构造参数）。**出货** = `两清-r848-开大图停卡片播放-0.61.76.apk`
（133,679,304 B / md5 `32d5f052d0e210f2d5ffec00d7963a20`）。**只发 664，663 作废。**

### r849（2026-11-25 23:0x）—— 视频查看器页码与「关闭」合并成同一条顶栏（出货 666）

**用户报障（第二次）**：「视频播放器里页码与『关闭』没有同一行，又变回之前的错位；白底竖版视频时
页码条和关闭按钮看不清。」

**根因（不是数值没调对，是结构错）**：页码条与关闭按钮是**两处独立布局** ——
页码在查看器顶层（`statusBarsPadding + 12dp + bodyMedium 20dp`，中心 = 状态栏下 22dp），
关闭在页面内（`TopEnd + statusBarsPadding + height(44dp)` 槽位）。r763 只是把两者差值调成 0，
之后任何一边改字号/内距就重新错开，所以「又变回」。

**改法**：新建 `VideoViewerTopBar`（`SwipeableViewerOverlay.kt`）作为**唯一实现** ——
页码与「关闭」进同一个 44dp 高的 Box（页码 `Center`、关闭 `CenterEnd`），垂直中心都等于 22dp，
结构上不可能错行。同时：
- 顶部渐变从黑 40% 加深到 **55%**（白底视频要压得住白字）；
- 页码与「关闭」各加一层 **`Color.Black 35%` 半透明胶囊底**（白底上单靠渐变仍会糊）；
- 顶栏改为按 `pagerOnVideo` 渲染（不再要求 `totalCount > 1`）⇒ 单张视频也有「关闭」
  （原来单张靠页面内的按钮关闭，删掉后必须由顶栏兜住）；
- 删除本地页与远端页各自的关闭按钮（两处 → 0），`ButtonUnificationTest` 允许表 3 → 2。

**真机实测（SM‑G970U，白底竖版 720×1280 样本 test_white_portrait.mp4）**
- `uiautomator dump`：页码 `1 / 5` 的 bounds y=[168,216]（中心 **192**），
  「关闭」y=[166,220]（中心 **193**）⇒ **同一行**（1px 是字体基线差）。
- 截图目视：两者都有深灰胶囊底，白底上清晰可读；顶部渐变覆盖到状态栏。
- 白底样本是现场用 ffmpeg 生成的纯白 6s 竖版（9.4 KB），已推入 `/sdcard/DCIM/Camera/`。

**没验**：横版/远端页（同一组件，几何由结构保证，未再逐页截图）；浅色主题下同一顶栏（视频页恒黑底）。

**门禁（665）**：tests **1513 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 207 PASS**。
**出货** = `两清-r849-视频顶栏页码与关闭同行-0.61.77.apk`
（133,662,924 B / md5 `98ba503dec0b21319e181b95f18b925a`）。**只发 665，664 及更早作废。**

### r850（2026-11-25 23:4x）—— P1-05：两套索引的「要不要重算」收口（出货 666）

**改动**
- 新增 `index/IndexFreshness.kt`：`needsIndex(cachedSize, currentSize)`。
- **三处**重复判定收成一个：`OcrIndexer.pendingCount`、`VisionIndexer.pendingCount`、以及两边
  `indexPending` 的候选筛选（`indexedSizes[it.key] != it.size || it.key in stale`）。
  ⚠️ 第一版只改了 pendingCount，**本轮新加的护栏把漏掉的两处抓了出来**（`IndexFreshnessTest` 红了一次）。
- **没上 `uri + mtime + size` 三元组**（审计原建议）：两张表（`ocr_index.db` / `vision_index.db`）
  只存了大小，加 mtime 要改表 + 迁移；收益只覆盖「同一路径被等大小内容覆盖」这种窄情况
  （编辑/替换照片几乎必然改 size）。这一步的真实收益是收掉重复、把规则留在一处可改。
- 护栏 `IndexFreshnessTest`（4 条）：真值表（null / 相等 / 变大 / 变小）+「两个索引器都必须走
  `IndexFreshness`，不许再自己写 size 比较」。

**没验**：App 内的索引进度数字（需要真实图库跑一轮 OCR/场景索引）—— 行为与改前逐字等价
（`null != size` ≡ `needsIndex(null, size)`），只做了单测与源码级护栏。

**门禁（666）**：tests **1517 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 207 PASS**。
**出货** = `两清-r850-索引重算判定收口-0.61.78.apk`
（133,662,924 B / md5 `935b5b275e5a6f290622d935c640d207`）。**只发 666。**

### r851（2026-11-26 00:1x）—— P1-02 第一块：设置页共享构件拆到 `SettingsComponents.kt`（出货 667）

**改动**
- **测试先解耦**：6 个按文件路径断言的测试（AUDIT 记的 5 个 ＋ 漏记的 `Ios27GlassMaterialTest:65`）
  改成 `mergedSource` / `mergedRead`——同目录多文件拼接后再断言；组件文件还不存在时跳过，不算失败。
- `SettingsScreen.kt` 3427 → **2376** 行；新增同包 `SettingsComponents.kt`（1077 行）：
  `SettingsGroup` / `SettingsItem` / `SettingsSwitchItem` / `SettingsSliderItem` / `Divider` /
  `CustomBottomSheet` / `OptionItem`×2 ＋ `SettingsBadge` ＋ 6 个私有样式件。同包 ⇒ 外部调用方**零 import 改动**。
- ⚠️ **私有作用域是第一步的坑**：`TagSettingSliderItem`(1720/1734)、`StyledSlider`(429)、
  `BeautifulSwitchItem` / `BeautifulSliderItem`(1170–1245) 的调用点留在原文件 ⇒ 这 4 个放宽成 `internal fun`；
  `SettingsBadge` 被 `SettingsSwitchItem` 调用 ⇒ 一起搬（仍 private）。**按行号直接切文件会断编译**，先建依赖表。
- ⚠️ **detekt baseline 是按「文件$函数」冻结的**，搬文件后路径失效 ⇒ 9 条存量翻出来：6 条 `ModifierMissing`
  按项目约定补 `@Suppress("ModifierMissing","ComposeModifierMissing")`；3 条 `ComposableParamOrder` **真修**
  （无默认值的 `onValueChange` 挪到带默认值的 `thumbColor` 前；调用点全命名参数，语义不变）。
  **没有重建 baseline 吸收**，只删掉这 8 条已修条目。

**验到**：编译 / 全量单测 / detekt / lint / dex 全绿；顶层声明 29 → 29 逐个比对无丢失。
**没验**：没上设备——纯搬移，观感应逐像素不变；参数重排只改声明顺序（调用点命名参数）。下一块搬
`VibrationSoundScreen` 时再补一次真机目视更稳。

**门禁（667）**：tests **1517 / 0 / 8** + detekt 0 + lint **0 Error（30W ＋ 4 Info）** + dex **19 个 / 最高 207 PASS**。
**出货** = `两清-r851-设置页共享构件拆分-0.61.79.apk`（133,679,308 B / md5 `46a0326542478a2ab096915c3c792ec4`）。**只发 667。**

### r852（2026-11-26 00:5x）—— P1-02 第二、三块：振动与声音 / 显示设置各自独立成文件（出货 668）

**改动**
- `SettingsScreen.kt` 2376 → **1862** 行；新增同包 `VibrationSoundScreen.kt`（189 行）与 `DisplaySettingsScreen.kt`（357 行）。
  纯搬移，逻辑一行没动（唯一的语义改动见下条「护栏洞」）。
- ⚠️ **r851 那条坑又踩了一次**：`CardStyleOptionItem` 的调用点不止显示设置页（4 处），`TagOrganizeScreen` 还调 3 处；
  `private` 是文件级 ⇒ 放宽 `internal` 并搬进 `SettingsComponents.kt`，避免「A 页面引 B 页面的私有件」这种反依赖。
  **结论：搬任何 `*Screen.kt` 前先建「区段内声明 × 区段外调用点」依赖表，这条已经是两轮同一坑。**
- ⚠️ **护栏洞（与 r800 同款）**：`LqResponsiveTest` 的补白类是**按文件**断言 `wideSideGutter()` 的，
  这四个设置二级页原本都躺在 `SettingsScreen.kt` 里，主页那一处就让整文件过关 —— 720dp 上它们实际一直只有 20dp 死边距。
  这次各自成文件后，`every screen file is classified` 逼着归类 ⇒ 两个页面内容列改成
  `20.dp + wideSideGutter()`（≤640dp 时等于 0dp，只有宽屏才变），并登记进补白类。
  **没登记的 `*Screen.kt` 会直接红，这是唯一能防「又悄悄漏一个 720dp 贴边页」的机制，别绕过。**
- detekt baseline 里 `ModifierMissing:SettingsScreen.kt$VibrationSoundScreen` / `$DisplaySettingsScreen` 随搬移失效：
  按 r851 口径在两个新文件**就地补 `@Suppress("ModifierMissing","ComposeModifierMissing")`**，只删这两条 baseline，**不重建**。
- 测试锚点：5 个 `mergedSource` / `mergedRead` 调用点补上两个新文件路径。最容易红的是
  `LqTopBarConsistencyTest`「主页 + 4 个二级页 = 5 处 LqTopBar」——它数的是拼接后的出现次数。

**验到**（模拟器 tdashcam_phone，`wm density 240` ⇒ 1080×2400 = **720dp**，浅/深各一遍）
- 振动与声音：`声音` 小标题 x=**96px**（60dp 边距 + 4dp）= 与设置主页同口径（改前只有 20dp ⇒ 应是 36px）；
  浅色/深色卡片左右对称、无裁切、滑块与百分比徽标正常。截图 `.shots/r852_vib_light.png` / `r852_vib_dark.png`。
- 显示设置：`每组数量` 同样 x=**96px**，单选项右侧勾（`Icons.Outlined.Check`，搬进共享构件后仍渲染）可见；
  深色下卡片 #1C1C1E、正文可读、4 段说明小字没有被裁。截图 `.shots/r852_display_light.png` / `r852_display_dark2.png`。
- 门禁 **1517 / 0 / 8** + detekt 0 + lint **0 Error（30W）** + dex **19 个 / 最高 207 PASS**。
**没验**：真机（`deviceLocked=1` + `secure=true`，第四台次撞锁屏，判据见 §0.62）；没做逐像素 A/B（上一版包不在机器上）。

**出货** = `两清-r852-设置页两块拆成独立文件-0.61.80.apk`
（133,679,308 B / md5 `40092f7c5cff061a9d3a806268635860`）。**只发 668。**

### r854（2026-11-26 02:0x）—— P1-02 第四、五块：标签收纳 / 提醒设置各自独立成文件（出货 669）

**改动**
- `SettingsScreen.kt` 1862 → **1514** 行；新增同包 `TagOrganizeScreen.kt`（166 行）与 `ReminderSettingsScreen.kt`（258 行）。
  纯搬移，逻辑一行没动（唯一语义改动见下条）。提醒页把它的三个私有辅助件
  （`ReminderSectionSpec` / `ReminderToggleSection` / `ReminderSafetyNote` + 3 条 spec 常量）一起带走。
- 「区段内声明 × 区段外调用点」依赖表这次**没踩坑**：两个页面只依赖同包构件
  （`SectionHeader` / `SettingsGroup` / `CardStyleOptionItem`(已 internal) / `TagSettingSliderItem` / `Divider` /
  `SettingsSpacing` / `SettingsColors` 等），**零 import 新增**；只在搬完后删掉 `SettingsScreen.kt` 里
  真变成零引用的两条 import（`outlined.Collections` / `kotlin.math.roundToInt`）。
- 护栏洞同一处理：两个新页面登记进 `LqResponsiveTest` 补白类，内容列 `20.dp → 20.dp + wideSideGutter()`。
- detekt baseline `ModifierMissing:SettingsScreen.kt$ReminderSettingsScreen` 随搬移失效 ⇒ 新文件就地
  `@Suppress("ModifierMissing","ComposeModifierMissing")`，**只删这一条、不重建 baseline**。
  `TagOrganizeScreen` 那条 r529 的 `@Suppress` 保留原注释，补上 `ModifierMissing`。
- 测试锚点：6 个 `mergedSource` / `mergedRead` 调用点补两个新文件路径（`LqTopBar` 计数仍是 5，
  「主页 + 4 个二级页」不变）。
- ⚠️ **已知 4dp 差（本轮不修，留待拍板）**：设置主页内容列走 `contentHorizontal()`（宽屏 24dp），
  四个二级页走 `20.dp`。720dp 实测 SectionHeader 左缘：主页 **103px**、二级页 **97px**（差 4dp）。
  r852 文档里「与设置主页一致」这句话不准确（当时没量主页）。统一到 `contentHorizontal()` 会让**窄屏也从 20dp 变 16dp**，
  属用户可见变更且要拍板 ⇒ 本轮按最小风险保持 20dp，只把差异记在此处。

**验到**（模拟器 tdashcam_phone，`wm density 240` ⇒ 1080×2400 = **720dp**，浅/深各一遍）
- 标签收纳：SectionHeader `收纳方式` 左缘 **97px**（layout bounds 96px = 60dp + 4dp）；三种收纳方式单选
  （蓝勾）、切换速度 1.0x / 每行标签数 7个 两个滑块正常，浅/深都无裁切、左右对称。
  截图 `.shots/r854_tag_light.png` / `r854_tag_dark.png`。
- 提醒设置：SectionHeader `删除确认` 同样 **97px**；三段开关卡 + 橙色安全提示块完整，说明小字两行没有被裁
  （最长一段延伸到 x=966 仍在卡内），深色卡片 #1C1C1E。截图 `.shots/r854_rem_light.png` / `r854_rem_dark.png`。
- 门禁 **1517 / 0 / 8** + detekt 0 + lint **0 Error（30W）** + dex **19 个 / 最高 207 PASS**（自研方法 24164 个，
  与 r852 同数 —— 纯搬移不改方法总数）。
**没验**：真机（本轮未连，机器仍是锁屏状态）；没做逐像素 A/B（上一版 APK 不在设备上）；
`SettingsSearchField` 仍是 `SettingsScreen.kt` 内的私有件（未搬，属下一步）。

**出货** = `两清-r854-设置页标签收纳与提醒设置拆成独立文件-0.61.81.apk`
（133,679,308 B / md5 `05d203b20c3a1354332838dcf72f75d9`）。**只发 669。**

### r855（2026-11-26 04:1x）—— P0-01 设备验销账 + P2-05 大字体适配（出货 670）

**这轮两件**

**① P0-01「撤销后清单刷新」端到端验完（模拟器 + mock NAS，不是真 NAS）**

- 环境：`node tools/mock-nas/disk_server.mjs .lq-mock-nas 8645`（lqtest/lqtest，`http://10.0.2.2:8645`）。目录按 App
  默认口径重组：`lqshare/网盘备份/手机/diting/diting相册备份/{Camera,WeChat}` + `lqshare/临时备份/图片暂存/_liangqing_quarantine`。
  12 个夹具推进 `/sdcard/DCIM/Camera`，NAS 侧补齐成**同名同字节** ⇒ 12/12 对齐。
- **先踩到的坎（以前没人记过）**：手机侧有 13306 个 dashcam 视频 ⇒ 匹配率 0% ⇒ `MATCH_RATE_TOO_LOW` 熔断，
  `NAS 独有 43 项 · 已熔断`，隔离被 `canCleanUp` 整段拦下。**解法**：设置 → NAS → 备份范围 → 同步的手机文件夹
  **只勾 Camera**（12 项）→ 重新扫描 ⇒ 熔断解除。做 P0-01 这类验证必须先过这一步，否则点什么都"没反应"。
- 验收三段：①大图上滑隔离 → 回执「已把 1 项移入隔离区（共 1 个文件）…」+ 蓝「撤销」，宫格 43→42；
  ②第二张同样上滑 → 42→41；③**6 秒内点撤销** ⇒ logcat `LqQuarantine: undo start moves=1` →
  `stat ok path=…/lq242_pc_small.png` → `merge by path: found=1 nasOnly 41->42` → `undo restore add nas=1 … -> nas=42`
  → `ui undo result ok=true`，清单回到 **42 项**，磁盘上文件回到原目录（Camera 54 个；隔离区只剩第一次没撤销的那张
  `31_app_launch.png`）。**r765 起一直没验成的第三步，这轮拿到了。**
- ⚠️ **点撤销必须一条设备端 shell 连环**：
  `adb shell 'input tap 183 305; sleep 4; input swipe 540 1600 540 500 250; sleep 1; input tap 884 2077'`。
  分多条 `adb` 命令调用（每条 1s 左右开销）+ 来回 `screencap`，一定赶不上 6 秒窗口 —— 这就是 r765 反复验不成的原因。
- 另外三个环境坑：`uiautomator dump /sdcard/x.xml` 的路径会被 MSYS 改写成 `/Files/...` ⇒ 整条命令要 `MSYS_NO_PATHCONV=1`；
  `input keyevent 4` 在设置二级页会直接退出 App 到桌面（用页内返回箭头）；模拟器在大量 dashcam 视频下会弹
  「System UI isn't responding」，选 **Wait** 可继续。

**② P2-05 大字体：三页 × 两宽度实测，只发现一处"余量为零"**

- 实测矩阵：411dp（默认 420dpi）与 320dp（`wm density 540`）各一遍，`font_scale` = 1.3 与 2.0；
  牌堆首页 / 设置主页 / 整理范围（含时间页筛选展开）。**零截断、零重叠**：牌堆标题 2.0 自动省略成 `2026…`；
  四段控件 2.0 走 r837 的「只留图标」降级；设置行 320dp+1.3 时标签与取值仍看得见间隙（dump 里恰好相接 626/626）。
- 唯一改动：`AlbumCleanupScopePage.ScopeChip` 死高 `.height(34.dp)` → **`.heightIn(min = 34.dp)`**。
  依据：字体 2.0 时 12sp 正文在 34dp 里已贴满上下边缘（320dp 实测字形未裁，但零余量），再大一号或换宽字形就切字；
  常规字号下高度与旧版一致（内容 <34dp 时 `min` 生效）。护栏：`ScopeModeToggleLargeFontTest` 新增
  `filter chip grows instead of clipping at large font`（钉 `heightIn(min = 34.dp)`，且钉不得再出现 `.height(34.dp)`）。
- 记一条余量（**本轮不修**）：牌堆顶栏标题右缘与第一个图标左缘在 320dp+1.3 只剩约 **15dp**。当前靠标题单行省略兜住，
  2.0 实测已省略，故不动。
- 双主题：浅色（字体 1.0 / 1.3 / 2.0）与深色（`cmd uimode night yes`，字体 1.0）都拍了筛选胶囊，底色与文字可辨、
  选中蓝框正常；**深色只在字体 1.0 下看过**。

**验到**：以上两件都在模拟器 tdashcam_phone 上实拍 + logcat 取证；截图 `.shots/r855_receipt1.png`（隔离回执带撤销）、
`r855_after_undo.png`（撤销后回到 42 项）、`r855_font13_*` / `r855_320_*` / `r855_font20_*` / `r855_dark_chips.png`。
**门禁**：`testDebugUnitTest` **1518 / 0 / 8**（+1 条新护栏）+ detekt **0** + lint **0 Error（30W，filtered 356）**；
dex 19 个 / 最高 **207** `NasDeckScreenKt` PASS（与 r854 同数）。
**没验**：真 NAS（全程 mock，真机的 MOVE 权限/耗时没复测）；备用机未连（仍锁屏，没再试）；`font_scale` 2.0 下
相册详情 / 回收站 / NAS 牌堆没扫；深色只在 1.0 下看。
**出货** = `两清-r855-字体放大可读性胶囊高度下限-0.61.82.apk`（133,679,308 B / md5 `130cbbd13f970887f9d523426d0de16b`）。**只发 670。**

### r856（2026-11-26 05:0x）—— P2-05 收尾：双行顶栏改高度下限 + 深色 2.0 覆盖面（出货 671）

**这轮两件**

**① P2-05 余量：双行顶栏（标题 + 副标题）被死高裁掉 —— 已修并实测**

- 复测（模拟器 411dp / `font_scale 2.0`）：**回收站**副标题「1 项待处理 · 约 0 MB」dump 出来的 bounds 只剩
  **17px ≈ 6.5dp**（截图里就是一条灰缝）；**相册详情**「Camera / 6 张照片 · 5 个视频」副标题只剩 **39px ≈ 15dp**，
  与宫格贴死，标题本身也被压到 41dp。
- 根因：`LqTopBar` 与相册详情自写的顶栏都是 `.height(56.dp)` **死高**，字号 2.0 时两行文字要 ~82dp。
- 改法（最小风险）：两处 `.height(56.dp)` → **`.heightIn(min = 56.dp)`**。常规字号内容 < 56dp，高度与旧版逐像素相同
  （字体 1.0 实拍：title 63px + subtitle 63px = 48dp < 56dp，顶栏仍是 56dp = 147px，宫格起于 299px 未动）。
- 修后实测：回收站副标题 **122px**（完整一行）、相册详情副标题完整、宫格下移不再压字。`LqTopBar` 一处即覆盖
  其他图集 / NAS 同步 / NAS 历史 / 重复清单 / OCR 索引 / 关于 / 隐私政策等全部二级页。
- 护栏：新增 `TopBarLargeFontTest`（钉两个文件的 `heightIn(min = 56.dp)`，并钉不许再出现 `.height(56.dp)`）；
  同步改 `LqTopBarConsistencyTest`（r601 那条原本钉死 `.height(56.dp)`，按提示改成钉下限，文件头注释补了 r856 口径）。
  `SelectionTopBarUnificationTest` 仍钉 `LqSelectionTopBar` 的 `.height(56.dp)` —— **单行**「已选 N 项」2.0 实测 130px
  仍在 56dp 内，不动。

**② P2-05 未覆盖面：深色 + 2.0 扫了四页**

- `cmd uimode night yes` + `font_scale 2.0`：牌堆首页 / 相册详情 / 回收站 / 设置主页。**零截断、零重叠、对比度正常**。
- 顺带看到、**本轮不改**：相册详情副标题 2.0 下折成两行、中文按字断行（「6 张照片 · 5 个视」/「频」）。
  彻底解决要把副标题移出「标题 + 右侧图标」那一行、让它整行独占 —— 属布局重构，留后续（待拍板）。
- 深色 2.0 的筛选弹层（整理范围）也拍了一张：类型/大小/时长/时间胶囊横向溢到屏外，但那是横向滚动条，可滑。

**没验**：真机（备用机仍锁屏，未连）；NAS 牌堆 2.0（要 mock NAS，本轮没起）；320dp + 2.0 组合（r855 只在 1.3 下扫过 320dp）。

**门禁**：`testDebugUnitTest` **1520 / 0 / 8**（+2 条新护栏）+ detekt **0** + lint **0 Error（30W，filtered 356）**；
dex 19 个 / 最高 **207** `NasDeckScreenKt` PASS（与 r855 同数）。
**出货** = `两清-r856-大字体下双行顶栏不再被裁-0.61.83.apk`（133,679,308 B / md5 `6b835545372dae8d5a987c08014e1733`）。**只发 671。**

**下一轮起点**：AUDIT §3.5 只剩 **P0-03**（NAS 牌堆横版比例，要真实 NAS + 用户在场）与 **P1-04**（相似算法，高风险，
先要样本集）。可开工的新项：**P2-06 横屏**（⚠️ 清单里 `screenOrientation="portrait"` 是**故意的**，横屏只在折叠屏/平板/
多窗口出现 ⇒ 要不要解除锁是产品决定，**先拍板**）、P1-01 `NasDeckScreen` 压数（207，余量 48，不急）。

### r857（2026-11-26 06:2x）—— P1-02 第六块：牌堆卡片绘制抽成 `DeckCardView.kt` + P2-04 完成页销账（出货 672）

**这轮两件**

**① P1-02 第六块：`CardStack.kt` 的「卡片绘制层」独立成文件**

- 搬出（纯搬移、零逻辑改动）：`rememberCardMetadataLines` / `rememberItemMetadataLines` / `DeckCardView` /
  `aspectRatioAppliesToCurrentCard` / `calculateCardAspectRatio` / `rememberVideoDisplayAspectRatio`
  → 新文件 `ui/components/DeckCardView.kt`（文件名按 detekt `Filename` 规则取其中一个顶层声明名）。
- `private class SwipeableParams` → **`internal`**（新文件要读它的字段），两个元数据函数与 `DeckCardView` 随之 `internal`；
  两个比例函数原本就是 internal（`NasDeckScreen` 与测试在调），可见性未动。
- `CardStack.kt` **3632 → 3454 行**，只剩**手势引擎**（`SwipeableCardStackContent`）与**抽屉动画**（`DrawModeCardStack`）。
- 护栏同步：`MediaBadgeUnificationTest` 里「牌堆卡片必须调 `rememberImageBadges`」的锚点从 `CardStack.kt`
  改到 `DeckCardView.kt`（判据「谁在画卡谁调共享件」不变，只跟着实现搬）。顺手删掉搬移后失效的两个 import。

**② P2-04 销账：完成页「已移入回收站 XX MB」首次整批目视**

- 模拟器（411dp / 浅色）：牌堆 6 张逐个上滑 → 第 6 张滑完进完成页：
  「干得漂亮! / 本次整理 / **0** 张照片 / **6** 张删除 / 已移入回收站 **133.32 KB** / 再来一组 / 查看标记」。
- 数字核对：6 个测试文件 160+160+5572+4481+20148+102797 = **133,318 B = 133.32 KB**，与文案逐字节相符。
- 语义符合 r721 口径：全删 ⇒ 保留 0 →「0 张照片 + 6 张删除」。
- ⚠️ **这是模拟器批次**（测试 PNG + 我合成的测试图），**不是真机**；真机仍待用户跑一批，别写成真机已验。

**验到哪一步 / 没验什么**

- 牌堆页改前改后**逐像素一致**：r856(671) 与 r857(672) 同状态各截一张 `screencap`，
  `ImageChops.difference` 的 bbox = `None`（连状态栏都一致，时钟同分钟）。
- 同屏确认卡片图像、两行元数据（`2026-11-23 10:45` / `Camera · 20.15 KB`）、TalkBack 描述
  `第 1 张，共 6 张`、`5 张待整理` 计数都正常 ⇒ `DeckCardView` 与两行元数据两条路都跑到了。
- **没验**：真机（备用机锁屏未连）；NAS 牌堆的 `DeckCardView` NAS 分支（未起 mock NAS，只过编译 + 单测）；
  抽屉样式 `DrawModeCardStack`（代码未动，只编译覆盖）。

**dex**：19 个 / ≥150 的 35 个 / 最高 **207** `NasDeckScreenKt` —— 与 r856 完全一致（抽「卡片绘制」不动寄存器，
收益落在可读性上，别指望它压数）。

**门禁**：`testDebugUnitTest` **1520 / 0 / 8** + detekt **0** + lint **0 Error**。
**出货** = `两清-r857-牌堆卡片绘制抽成独立文件-0.61.84.apk`（133,679,308 B / md5 `16bbbde959b0c5152df9875395b45597`）。**只发 672。**

**下一轮起点**：AUDIT §3.5 仍只剩 **P0-03**（NAS 牌堆横版比例，要真实 NAS + 用户在场）与 **P1-04**（相似算法，高风险）。
可开工：`NasDeckScreen` 压数（207，余量 48，**同文件私有子树**才能不碰 `NasDeckViewerHostingTest` 的锚点）、
`CollectionScreen` 压数（188）、`CardStack.kt` 继续拆（下一个自然边界是抽屉动画 `DrawModeCardStack`，170）。

### r858（2026-11-26 06:5x）—— P1-02 第七块：抽屉动画独立成 `DrawModeParams.kt` + P1-01 `NasDeckScreen` 207→204（出货 673）

**这轮两件**

**① P1-02 第七块：`CardStack.kt` 的抽屉（摸牌）动画独立成文件**

- 搬出（纯搬移、零逻辑改动）：`DrawModeParams`（28 个参数的收容器，r608 引入）+ `DrawModeCardStack`
  （发牌/收牌/上滑删除/下滑归类的全部动画与手势）→ 新文件 `ui/components/DrawModeParams.kt`（1821 行）。
- `CardStack.kt` **3454 → 1710 行**，只剩**洗牌手势引擎**（`SwipeableCardStack` / `SwipeableCardStackContent`）。
- 可见性：`DrawModeParams` / `DrawModeCardStack` private → **internal**（分派处在 `CardStack.kt`）；
  两个跨文件共用的小件也放宽 internal：`debugCardStackLog`（两边都打日志）、`SwipeDirection`（两边都判方向）。
- 新文件补 `@Suppress("ModifierMissing","ComposeModifierMissing")`（组件本来没有 modifier 形参，项目既有约定）。
- 删掉搬移后失效的 7 个 import；`getValue`/`setValue` 必须留（`by remember` 委托，静态扫描会误报它们没用）。
- ⚠️ **文件名踩点（本轮门禁第一红）**：detekt `MatchingDeclarationName` 只数**类/对象**级顶层声明 ——
  文件里唯一那个类叫 `DrawModeParams`，所以文件**不能**叫 `DrawModeCardStack.kt`（同名函数不被计入）。
  这与 r857 的 `Filename` 规则是两条不同的规则：那条要求"与其中一个顶层声明同名"，这条要求"与唯一的类同名"。
- detekt baseline 里 `ComposableParamOrder:CardStack.kt$DrawModeCardStack` 随搬移自然失效；新文件**没有翻出同类报错**
  （`DrawModeCardStack(p)` 只有一个必填参数，本来就合规）。baseline 未动、未重建。

**② P1-01：`NasDeckScreen` 压数（207 → 204）**

- 抽同文件私有 `NasDeckEmptyOrCompleteArea`（空态 + 完成页，36 行）：11 个只读参数 + 回调，
  列权重由调用方作 `modifier` 传入（函数本身不是 `ColumnScope` 扩展）。
- 只降 3 ⇒ 结论已写进 AUDIT P1-01：寄存器大头是**顶部 20 多个状态**与**查看器 overlay 的构造**，不是空态那 40 行。
  再要明显下降只能动 overlay，而它写 6 个状态，包回调后参数比省下的寄存器还多 ⇒ **别再重复抽空态这段**。
- `NasDeckViewerHostingTest` 锚点：本轮第二红是**我自己写的注释**里出现了 `weight(1f)` 字样
  （`lastIndexOf("weight(1f)")` 抓到注释、落在 overlay 之后）。注释改成"列权重"后恢复。
  **教训：这类"按字符串找位置"的锚点，注释里也不要复述被锚定的字面量。**

**验到哪一步 / 没验什么**

- 抽屉样式（本轮真正搬的东西）在模拟器 411dp / 浅色实测：三张错开卡正常；**右滑发牌 6→5**、**左滑收牌 5→6**；
  logcat 无 FATAL。
- 逐像素：r857 与 r858 的摸牌页**中心卡与左侧卡完全一致**；右侧第三张预览卡（94px 窄条）两次安装不同 ——
  **把 r857 回装一次也复现同样的差异**，证明是数据/会话态（推荐序）差异，不是本轮代码引起。
- **没验**：真机（备用机锁屏）；NAS 牌堆的空态/完成页（`NasDeckEmptyOrCompleteArea` 只在 NAS 会话里出现，
  本轮只过编译 + 单测，未起 mock NAS）；抽屉的边界手势（已是最后一张时右滑、双击/长按旁支）。

**dex**：19 个 / ≥150 的 35 个 / 最高 **204** `NasDeckScreenKt`（r857 是 207）。

**门禁**：`testDebugUnitTest` **1520 / 0 / 8** + detekt **0** + lint **0 Error（32W）**。
**出货** = `两清-r858-抽屉动画独立成文件-0.61.85.apk`（133,679,308 B / md5 `4c2c71da096b30707a1b20ed6fb706db`）。**只发 673。**

**下一轮起点**：AUDIT §3.5 仍只剩 **P0-03**（NAS 牌堆横版比例，要真实 NAS + 用户在场）与 **P1-04**（相似算法，高风险）。
可开工：`SwipeableCardStackContent`（1430 行，CardStack.kt 现在唯一的巨块）按"手柄/几何/动画"再分；
或 `CollectionScreen` 压数（188，同 r858 手法但预期同样只降个位数）。

### r859（2026-11-26 07:0x）—— P2 最后一条验证销账（flick 统计）+ 320dp×2.0 扫描翻出两个真截断（出货 674）

**① P2-02「fling 速度阈值」设备统计（销账，不改代码）**

- 模拟器 411dp，`batch_size=30`，20 次快速 flick（`input swipe 700 1300 300 1300 60`，dx≈400px / v≈6600px/s）：
  **每次恰好推进一张，0 次漏飞**（计数 27→8 逐次递减，逐次 dump 核对）。
- 慢拖 200px@800ms（18.5% < 25% 距离阈值、250px/s < 800 速度阈值）：**5/5 全部回弹**、计数不变。
- 慢速长拖 400px@1200ms（37% > 距离阈值）：**按距离判定换卡**（8→7）—— 距离与速度两条判据都有效。
- ⚠️ **方向语义（别再当 bug 查）**：向右滑 = **上一张**，第一张时 `hasPrev=false` 会静默回弹
  （`dragEnd shuffle` 日志 `locked=HORIZONTAL dx=+390` 而 idx 不变）。我第一轮 20 次全向右，计数一动不动，
  差点记成「漏飞」；改向左后 20/20 命中。

**② P2-05 补 320dp + 2.0（最狠组合）→ 两个真 bug，已修**

- **bug ①：牌堆卡片元数据硬裁**（`ImageCard`）。两行都写 `maxLines = 1` 但没写 `overflow`，默认 `Clip`：
  320dp+2.0 实测第二行「2026-09-01_13-31-00 · 0 B」被裁成「2026-09-01_13-31」，尾部整段消失、
  连省略号都没有，看着像文件名本来就这么长。**NAS 牌堆同一行早就有 `Ellipsis`（`NasDeckCard`），两边本来不一致。**
  修：两行都补 `overflow = TextOverflow.Ellipsis`。修后「2026-09-01_03-4…」/「2026-10-30 0…」两行都带省略号；
  411dp + 1.0 仍完整显示「2026-09-01_09-40-00 · 0 B」（零观感变化，已目视）。
- **bug ②：相册详情顶栏折出孤字**（`AlbumViewScreen` 自写顶栏，不走 `LqTopBar`）。320dp+2.0 标题折成
  「Camer / a」、计数行折成「11 张照片 / · 6 个视频」并把宫格顶下去；411dp+2.0 把「频」挤成孤字一行。
  修：标题 + 计数行改**单行 + 省略号**，与 `LqTopBar.TitleText/SubtitleText` 同口径（这两处是全 App 仅剩的换行点）。
  修后 320dp+2.0 =「Came…」+「11 张照…」，两行收住；411dp+1.0 =「Camera」+「11 张照片 · 6 个视频」完整无省略号。

**护栏（两条新）**

- `CardMetadataOverflowTest`：`ImageCard.kt` / `NasDeckCard.kt` 里**每个** `maxLines = 1` 都必须在同一行或下一行
  给出 `overflow = TextOverflow.Ellipsis`。防「只改一边」与「以后又漏」。
- `TopBarLargeFontTest.album detail top bar texts stay single line`：相册详情标题与计数行必须单行 + 省略号
  （按 `lastIndexOf("text = album.name,")` 定位顶栏那处，前面还有一处同名列表行）。
- ⚠️ **又栽了一次「锚点撞注释」**：新护栏扫 `maxLines = 1` 字面量，而我在 `ImageCard` 的说明注释里复述了它 ⇒
  测试红、报的行号是注释行。**写护栏时，注释里不要出现被锚定的字面量**（r858 同款，已入 MEMORY，这次是复述）。

**验到哪一步 / 没验什么**

- 已验：模拟器 411dp / 320dp × `font_scale` 1.0 / 2.0 的牌堆首页、相册详情；回收站 411dp×2.0 空态；
  flick 统计 20 次 + 慢拖 5 次 + 慢速长拖 1 次；修前修后各一张同位置裁剪图对照（`.shots/r859_*`）。
- **没验**：真机（备用机锁屏，本轮 `adb devices` 只有模拟器 + 一台前台可能在用的机器，按红线没抢屏）；
  深色主题下这两处（卡片元数据压在黑色渐变上，与主题无关；相册顶栏配色走 `LqColor`，未单独扫）；
  NAS 牌堆 2.0 / 320dp+2.0（要 mock NAS 会话）；flick 的**人手**手感（合成手势只证明阈值逻辑）。

**dex**：19 个 / ≥150 的 35 个 / 最高 **204** `NasDeckScreenKt`（未变，本轮不碰协调层）。

**门禁**：`testDebugUnitTest` **1523 / 0 / 8**（+3 条新护栏）+ detekt **0** + lint **0 Error（32W）**。
**出货** = `两清-r859-卡片元数据与相册顶栏不再硬裁-0.61.86.apk`（133,679,308 B / md5 `dddfdc4e8d4d11f4cd5365391ca983c9`）。**只发 674。**

> ⚠️ **本轮撞上并行会话（第一次）**：07:34 / 07:36 出现两份**未经我创建**的 `docs/SURVEY-CardStack-再分勘察.md`、
> `docs/SURVEY-单行文本省略号普查.md`，来自另一个会话的「r860 只读轮」（它自己记录：发现 r859 在改 `ImageCard.kt` ⇒
> 主动只读、不 commit、不出货）。本轮提交**只含我自己的文件**，那两个未跟踪文件原样留给 r860 接手；
> 两份勘察的结论（`CardStack` 不能按手势/几何/动画切；全仓 70 处单行文本里 19 处缺 overflow、6 处是真问题）
> 与 r859 同族，下一轮可直接接着做。

**下一轮起点**：P2 已无开发项；§3.5 仍只剩 **P0-03**（NAS 牌堆横版比例，要真实 NAS + 用户在场）与
**P1-04**（相似算法，高风险）。可开工：`CollectionScreen` 188 压数（P1-01 顺序里的第二屏，预期同样个位数收益）、
`SwipeableCardStackContent`（`CardStack.kt` 现在唯一的巨块）再分；`P2-06` 横屏要先拍板（manifest 竖屏锁是故意的）。

### r860（2026-11-26 08:3x）—— 列表与提示条单行文本补省略号（出货 675）

**来源**：夜间并行会话留下的 `docs/SURVEY-单行文本省略号普查.md`（r859 之后的全仓普查：`maxLines = 1`
共 70 处 → 脚本筛出「8 行内没有 overflow」19 处 → 逐处判上下文，认定 6 处真问题 + 2 处边缘）。
本轮做掉 A 部分，并补上普查漏掉的回收站**副行**（同族）。

**改了什么（7 处 / 4 个文件，每处只加 `overflow = TextOverflow.Ellipsis` + import）**
- `RecycleBinScreen.kt`：主行**文件名**、副行「大小 · 删除时间」。
- `AlbumDropTarget.kt`：归类面板图集 chip 的**未选中 / 选中两态**（只改一支会让"选中前后"省略行为不一致）。
- `CollectionPages.kt`：「上次隔离有 N 项失败（多为 NAS 上已被移走/改名）」「隔离中 N / M 项…」两条提示条。
- `QuarantineScreen.kt`：「N 项待删除 · 提交后无法恢复」——「无法恢复」是最关键的警告词。

零逻辑改动、零观感变化：不到截断点时渲染与改前完全一致。

**护栏**：`SingleLineOverflowTest`（3 条）—— 这四个文件「每个 `maxLines = 1` 都必须显式给 overflow」，
并钉 import 与「chip 两态都要有」。
⚠️ 第一版护栏只认「同一行或**下一行**」，而本轮改法在两者之间写了「为什么加」的注释 ⇒ **自己的护栏把自己判红**
（4 个文件同时红）。已改成「跳过注释/空行后，遇第一条实代码行才下结论」——既容忍注释，又不会误吞后面无关 Text 的 overflow。

**设备实测（模拟器，`wm density 540` = 320dp + `font_scale 2.0`）**
- ✅ 目视到省略号生效：图库顶栏「Came…」、相册计数「33 张照…」、图集名「新建…/Came…/Sum…」、
  卡片元数据「2026-11-25 2…」、牌堆顶栏「2026…」（最后两条是 r859 的回归验证）。
- ⚠️ **没目视到**：回收站是**宫格模式且不显示文件名**（320dp 下列表行被隐藏）⇒ 本轮改的
  「回收站主/副行省略号」在 320dp 宫格里看不到；隔离两条提示条要触发一次隔离操作才能出现，本轮未做。
  **这三处只有源码护栏，没有像素证据**，别当成已目视。

**门禁（675）**：tests **1526 / 0 / 8**（全量 `--rerun-tasks`）+ detekt 0 + lint 0 Error +
dex **19 个 / 最高 202 PASS**（夜间重构后 dex 从 204 再降到 202）。
**出货** = `两清-r860-列表与提示条省略号补齐-0.61.87.apk`（133,679,308 B / md5 `9294ec746c0e102499bf1d6991631b2e`）。
**只发 675，674 及更早作废。**

### r861（2026-11-26 09:1x）—— P1-02 第八块（设置页小组件）+ P1-01 CollectionScreen 压数（出货 676）

**P1-02 第八块**：`SettingsScreen.kt` 里最后一组自洽代码 —— 小组件引导（`WidgetGuideBottomSheet` 弹窗 +
`WidgetGuideButton` + `isColorOS` / `tryRequestPinWidget` / `tryOpenWidgetPicker` 三个平台分支）整组搬到
**`WidgetGuideBottomSheet.kt`**。`SettingsScreen.kt` **1514 → 1118 行**（夜间已拆到 1514，本轮再 -396）。
只有入口 `WidgetGuideBottomSheet` 从 `private` 放宽到 `internal`（其余仍 private，只在组内互调）。

**P1-01**：`CollectionScreen` **188 → 179**（dex 方法寄存器）。做法是把 9 个裸派生 `val`
（`shown` / `byId` / `browserItems` / `browserItemsById` / `shownOrdered` / `displayItems` / `displayTimes` /
`monthKeys` / `monthCounts`）收进新的 `@Immutable CollectionDerived`，计算整体挪进 `build()`
⇒ 主函数只留 1 个引用。缓存键变粗（任一筛选/分组/搜索变化整段重算，毫秒级），这是**有意取舍**：
键分太细、漏一个键就会"筛选变了列表不刷新"，那是最难查的 bug。类注释里逐条写了原键的口径。

**两个坑（都写进代码注释了）**
1. 拆文件后清理 unused import，脚本把 `getValue` / `setValue` 删了 —— `by` 委托靠它们，编译才报错。
   **文本里搜不到 `getValue` 字样 ≠ 没用到**，凡有 `var x by` 就必须留这两个 import。
2. `PhoneOnlyGridHdrTest` 用 `substringAfter("val browserItems = remember(shown, showMotionBadges)")`
   定位代码段；那段搬走后锚点消失，`substringAfter` **静默返回原字符串**（r867 更正：不是空串）
   ⇒ 断言退化成「整份文件比对」，该红的时候可能反而不红、不该红的时候变红。
   已改为读 `CollectionDerived.kt` 并断言「平铺与分组共用同一个 `toBrowserItem`」。
   同族还有 `NasIsolationFeedbackTest` 钉了 `onOpen(id, rect, shown.map { it.id })` 字面量，
   已改成接受 `derived.shown` 的正则。**教训：源码锚点式护栏在搬移类改动后必红，改前先 grep 测试。**

**门禁（676）**：tests **1526 / 0 / 8**（全量 `--rerun-tasks`）+ detekt 0 + lint 0 Error +
dex **19 个 / 最高 202 PASS**（`CollectionScreen` 179、`DeckScreen` 164）。
**出货** = `两清-r861-设置页小组件拆分与清单派生收口-0.61.88.apk`
（133,679,308 B / md5 `2444e90a6c427a132f663a8f4d20e63c`）。**只发 676。**

**P1-02 还剩**：`SettingsScreen.kt` 主体（1118 行里的 `SettingsScreen` 本体约 938 行）与
`CardStack.kt` 的 `SwipeableCardStackContent`（约 1430 行）。后者按「手势/几何/动画」抽只读子树，
不能按行号切（切完编译能过但手感变，没有测试抓得住）。

### r862（2026-11-26 09:5x）—— P1-02 第九块：设置页「外观」「手势」两组拆出（出货 677）

**改动**：`SettingsScreen.kt` 里「1 外观与显示」「2 整理与手势」两组的**行构造**（`buildList { add(SettingsRowSpec…) }`）
搬到新文件 **`SettingsRowEnv.kt`**（349 行）。`SettingsScreen.kt` **1118 → 876 行**（本轮再 -242）。
渲染块（`SectionHeader` / `SettingsGroup` / `SettingsRows`）留在主函数 —— 它要 `cardColor` / `isDarkTheme`。

**关键设计（避免"搬 270 行 UI 却改出差异"）**：
- 共同输入打成一个 `@Immutable SettingsRowEnv`（context / 两档文字色 / display / actions / 当前主题与顶栏模式 /
  三个弹层开关）。平铺成十几个参数会同时踩 detekt 的 LongParameterList。
- 函数体里先把 env 的字段绑回**同名局部量**（`val textColor = env.textColor` …）⇒ 搬出来的几百行 UI **一行都不用改**，
  只把三处 `showXxxSheet = true`（写主函数 state）换成 env 回调。

**三个坑**
1. **detekt `MatchingDeclarationName`**：文件里只有一个类时必须与文件同名 ⇒ 原打算叫 `SettingsRowBuilders.kt`，
   报错后改成 `SettingsRowEnv.kt`（类名即文件名）。
2. **`Ios27GlassMaterialTest` 的 `mergedSource(...)` 列表要补新文件** —— 它把"设置族"六个文件拼起来断言强度滑块，
   搬走后必须把 `SettingsRowEnv.kt` 加进拼接列表。
3. ⚠️ **但 `LqResponsiveTest` 的「宽屏分类清单」不能加**：那个列表的语义是"属于补白类的页面文件，必须含
   `wideSideGutter`"。`SettingsRowEnv.kt` 不是页面（文件名也不匹配 `*Screen.kt` 的枚举），加进去反而让
   `every screen file is classified for wide screens` 红。**两个列表长得一样、语义完全不同** —— 一个是
   "内容拼接"，一个是"分类归属"，搬移时容易一起补，补错就得再跑一轮 10 分钟门禁。

**门禁（677）**：tests **1526 / 0 / 8**（`--rerun-tasks`）+ detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r862-设置页外观手势两组拆出-0.61.89.apk`（133,679,308 B / md5 `57c018b3ed3bb0263132c32b14222e61`）。
**只发 677。**

**P1-02 还剩**：`SettingsScreen.kt` 876 行（`SettingsScreen` 本体约 700 行 + 「搜索与索引」「备份与提醒」
「数据与存储」「关于与帮助」四组行构造仍在里面，照 r862 的 `SettingsRowEnv` 模式可继续搬）；
`CardStack.kt` 的 `SwipeableCardStackContent`（约 1430 行，需按「手势/几何/动画」抽只读子树，不能按行号切）。

### r863（2026-11-26 10:1x）—— P1-02 第十块：设置页「数据与存储」「关于与帮助」两组拆出（出货 678）

**改动**：这两组的行构造搬到 `SettingsRowEnv.kt`（与 r862 同一模式，env 增加 `accentColor` 一个字段）。
`SettingsScreen.kt` **876 → 771 行**（夜间至今：3427 → 771，累计 **-77%**）。

**⚠️ 关键：另外两组（「搜索与索引」「备份与提醒」）**不能**用这个模式搬，别重试。**
本轮先按四组一起搬，编译直接报 20+ 处未解析，逐个看下去是这些依赖：

| 依赖 | 性质 | 为什么不能放进 `SettingsRowEnv` |
|---|---|---|
| `fluidCloudPermission` | `rememberLauncherForActivityResult` 的返回值 | 只能在 `@Composable` 里创建，类型是 `ManagedActivityResultLauncher`；塞进 `@Immutable` 数据类会让它变成不稳定引用 |
| `openNotificationPermission()` | 主函数里的**局部 fun** | 局部函数不能跨文件；要传就得先提升为 lambda 参数 |
| `showResetSeenDialog` / `notifyGranted` | 主函数 state（读 + 写） | 读写都得走 env 回调，而「重置已看照片」对话框本身还在主函数里 |
| `NotificationPermissionPolicy` / `NasNotifier` | 静态工具 | 只是 import 问题，好办 |

结论：这两组正确的搬法是**先把权限相关的那几行拆成独立的 `@Composable` 子件**（如 `NotificationPermissionRow`、
`ResetSeenPhotosRow`），让它们自己 `rememberLauncherForActivityResult` / 自己读写 state，再按普通行构造搬。
那是**行为改造**不是纯搬移，要单独一轮、要真机验权限流程（Android 13 通知权限弹窗）。

**门禁（678）**：tests **1526 / 0 / 8**（`--rerun-tasks`）+ detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r863-设置页数据与关于两组拆出-0.61.90.apk`（133,679,304 B / md5 `1512825093911f2b52e7dd1fda5f0330`）。
**只发 678。**

**P1-02 还剩**：`SettingsScreen.kt` 771 行（含「搜索与索引」「备份与提醒」两组 —— 见上表，需先做子件化 +
主函数本体约 500 行）；`CardStack.kt` 的 `SwipeableCardStackContent`（约 1430 行，需真机手感对比）。

### r864（2026-11-26 11:0x）—— P1-02 第十一块：「搜索与索引」「备份与提醒」两组拆出（出货 679）

**结论：r863 里"这两组必须先子件化"的判断偏保守，实际可以直接搬。** 本轮把两组搬进 `SettingsRowEnv.kt`，
`SettingsScreen.kt` **876 → 644 行**（夜间至今：3427 → 644，累计 **-81%**）。

**怎么解决的（r863 说挡住的四类依赖）**

| 依赖 | 实际处理 |
|---|---|
| `fluidCloudPermission`（activity-result launcher） | **直接作为 env 字段**（`ManagedActivityResultLauncher<String, Boolean>`），由主函数传入 |
| `openNotificationPermission()`（局部 fun） | 包成 lambda `onOpenNotificationPermission = { openNotificationPermission() }` 传进去 |
| `notificationEntryVisible` / `notifyGranted` / `index` / `currentRecommendMode` / `seenCountShown` | env 加值字段 |
| `showResetSeenDialog` / `showRecommendModeSheet`（写回） | env 加回调 |

**代价（必须记住）**：env 里有 launcher 这种可变引用 ⇒ **不能再标 `@Immutable`**（那是撒谎）。
已改成普通 class 并写明理由：rowEnv 只在主函数里构造、立即用于 build，不作为 composable 参数跨组合传递，
没有跳过语义可依赖，去掉标注比留假承诺安全。

**另外 rowEnv 的定义位置也要挪**：它现在捕获 `notificationEntryVisible` / `notifyGranted` /
`openNotificationPermission()`，必须放在这些声明**之后**（本轮从 178 行挪到 `Column(` 之前）。

**两个源码锚点测试要同步**
- `BatchProgressReminderTest` 的 `mergedSource(...)` 加 `ui/screens/SettingsRowEnv.kt`（「整理进度提醒」在那）。
- `SettingsSeenPhotosPlacementTest` 的分组边界锚点从 `val indexRows = buildList {` 改成**两种写法都接受**
  （`buildIndexRows(` / `buildList {`），否则报"找不到分组声明块"。

**门禁（679）**：tests **1526 / 0 / 8**（`--rerun-tasks`）+ detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r864-设置页索引与备份两组拆出-0.61.91.apk`（133,695,692 B / md5 `820e4e76c468acc68cfcc5b32b506b9f`）。
**只发 679。**

**P1-02 还剩**：`SettingsScreen.kt` 644 行（六组行构造已全部搬出，剩下的是主体布局 + 各种 sheet/dialog）；
`CardStack.kt` 的 `SwipeableCardStackContent`（约 1430 行，需真机手感对比，风险最高）。

### r865（2026-11-26 11:2x）—— P1-02 第十二块：设置页三个选项型底栏拆出（出货 680）

**改动**：主题 / 顶部显示模式 / 推荐模式三个 `CustomBottomSheet` 搬到新文件 **`ThemeModeSheet.kt`**。
`SettingsScreen.kt` **644 → 554 行**（夜间至今：3427 → 554，累计 **-84%**）。

**抽法**：三者形状完全一样（标题 + 若干 `OptionItem` + 选中态 + 点选即关），差别只在**选项清单**和
"当前选中哪个"。所以它们只收 `current*` + `onSelect(mode)` + `onDismiss`，「写 DataStore + 更新本地 state +
通知主页刷新」那一串留在调用方 —— **弹层不该知道存储**。

**文件命名**：detekt `Filename` 要求与其中一个顶层声明同名，故叫 `ThemeModeSheet.kt`（内含
`ThemeModeSheet` / `TopBarModeSheet` / `RecommendModeSheet`）。r862 栽过 `MatchingDeclarationName`，这次一次到位。

**门禁（680）**：tests **1526 / 0 / 8**（`--rerun-tasks`）+ detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r865-设置页三个底栏拆出-0.61.92.apk`
（133,695,692 B / md5 `eb110e98f5a889dced52d3d1a9ad73d9`）。**只发 680。**

**P1-02 状态**：设置页 3427 → 554（仅剩主体布局 + 两个确认/引导弹层 + 搜索框），六组行构造与三个选项底栏
全部独立成文件。**可视为本页拆分完成**。剩 `CardStack.kt` 的 `SwipeableCardStackContent`（约 1430 行）
与 P1-04（相似算法）两块大件。

### r867（2026-11-26 12:0x）—— 元护栏：源码锚点不得失效 + 零引用符号普查（出货 681）

**背景**：今天连着 4 次栽在「源码锚点式护栏」上（r861 `PhoneOnlyGridHdrTest`、r862 `Ios27GlassMaterialTest`、
r864 `BatchProgressReminderTest` / `SettingsSeenPhotosPlacementTest`）。根因不是某条护栏写错，而是这类护栏**没有自检**。

**认知更正（重要）**：`String.substringAfter(delimiter)` 找不到分隔符时返回的是**原字符串本身**（不是空串）。
所以锚点消失后的失败模式是「断言退化成整份文件比对」—— **该红的可能反而不红（假绿）**。
之前 HANDOFF r861 段写成"静默返回空串"，已一并订正。

**新增 `SourceAnchorSanityTest`**（元护栏）：
- 扫描 `app/src/test` 里所有 `substringAfter("<字面量>")`，要求该字面量仍存在于 `app/src/main/java`；
  少了就红，逼着改代码的人同步护栏。
- **带反空转断言**：扫到的锚点数必须 ≥ 8（当前 15 处里长约 10 处通过过滤）。否则说明正则/扫描失效，
  元护栏自己先红 —— "永远绿的护栏"比没有护栏更危险。
- 首次运行即绿 ⇒ 当前 15 处锚点都还在，暂无实际假绿。

**零引用符号普查（只报告、未删）**：全仓「声明 1 次且全文只出现 1 次」的顶层函数共 13 个，已写进
`docs/AUDIT-2026-11-25.md` §3.4。**结论是不要顺手删**：`AboutScreen.isNewerVersion` / `fetchLatestRelease`
是更新链路（只是当前分支未拼接，删了版本检查会静默失效），其余是玻璃族公开构件与备用入口，属"预留 API"，
要清理得整族一次拍板。

**门禁（681）**：tests **1527 / 0 / 8**（`--rerun-tasks`，+1 条元护栏）+ detekt 0 + lint 0 Error +
dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r867-源码锚点元护栏-0.61.93.apk`（133,695,692 B / md5 `c378387c9b1860cadee89b69acd40a60`）。**只发 681。**

### r868（2026-11-26 12:4x）—— P3-06：整理记录导出 CSV（出货 682）

**按夜间留下的 `docs/DESIGN-P3-06-清理记录导出.md` 实现**（设计已写好，代码零实现）。这是今晚唯一
不需要真机配合的实质功能开发。

**改了三个文件**
1. **新增 `data/repository/CleanupLedgerCsv.kt`**（纯函数）：`render(days) -> String`。
   - 带 UTF-8 **BOM**（没有它 Excel 会把中文表头读成乱码，这是导出功能最常见的投诉）；
   - 行分隔 `\r\n`、末尾不带换行；
   - 日期 `20261126` → `2026-11-26`（Excel 能直接识别为日期）；
   - **不做字段转义**，并在注释里写明前提：当前四列全是数字与固定格式日期；将来加「备注」类自由文本
     **必须**先补 RFC 4180 转义。
2. `CleanupStatsStore.days()`：新增只读口，把账本格式（`yyyyMMdd:count:bytes;…`）留在数据层 —— 界面不该知道分隔符。
3. `StatisticsScreen.kt`：账本卡底部加「导出 CSV」链接 + `ActivityResultContracts.CreateDocument("text/csv")`。
   - 空账本时**置灰**（导出只有表头的文件没有意义）；
   - uri 为 null（用户取消）直接忽略，**不 `!!`**；
   - 写文件包 `Dispatchers.IO`。

**单测 `CleanupLedgerCsvTest`（6 条）**：乱序输入按 dayKey 升序 / 表头含 BOM / 日期格式 / 空账本只有表头 /
每行恰好 4 段（钉住"不转义"前提）/ 畸形键（`20261399`）原样输出且不抛。

**模拟器实测（SM 未动，纯本地功能）**：统计页 → 账本卡「导出 CSV」→ 系统文件选择器（默认名
`两清-清理记录-20261126.csv`）→ SAVE → `adb shell cat` 回读，内容逐字为：

```
<BOM>日期,张数,字节,可读大小
2026-11-26,2,18584,18.58 KB
```

`xxd` 确认开头是 `efbb bf`（UTF-8 BOM）；`wc -l` = 1，符合「末尾不带换行」的设计。

**门禁（682）**：tests **1533 / 0 / 8**（+6 条导出单测）+ detekt 0 + lint 0 Error +
dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r868-整理记录导出CSV-0.61.94.apk`（133,712,076 B / md5 `34977c9e39270035e9d88e729778e251`）。**只发 682。**

### r869（2026-11-26 13:1x）—— P3-03 第一刀：账本「近 7 天」趋势条（出货 683）

**背景**：用户指出 AUDIT §5 的 P3 还有整节没动。盘点后不需要真机的只剩三项：
**P3-03 统计看板 / P3-05 大文件 TopN 专项 / P3-07 OCR 文字接进查看器**（P3-01 删除队列、P3-02 滚动即删
都改手势，必须真机验；P3-04 抽 strings.xml 工程量远大于一轮）。本轮先做 P3-03 的第一刀。

**新增 `data/repository/CleanupLedgerTrend.kt`（纯函数）**：
`lastDays(days, nowMillis, span, zone) -> List<Point>`，生成**连续**的最近 N 天序列（缺记录的日子补 0）。
为什么必须补 0：账本里没有记录的日子是整天缺失，界面若只是 `filter` 就会"跳日"——
柱子少一根读者却以为那天不存在。跨月/跨年靠 `yyyyMMdd` 的单调性 + `LocalDate.minusDays` 推进。

**统计页账本卡**：三格（今天/本周/本月）下面加一条迷你柱状图。
- 高度按**当期最大张数**归一化（不是固定基数：账本量级从个位数到几百张都有，固定基数会让新用户看到一排贴地的线）；
- 0 张的日子画 4dp 浅色底柱 —— 「那天查过、确实是 0」与「那天不存在」在视觉上要区分开；
- 底部只标日号（`26/25/…`）：7 列挤在 320dp 上，写 `11-26` 会互相压；大字体下用 `Clip` 保底不换行。

**单测 `CleanupLedgerTrendTest`（6 条）**：空账本仍是连续 0 序列 / 升序且今天在最后 / 窗口外记录不挤进来 /
跨月 / 跨年 / span ≤ 0 返回空而不抛。

**设备实测（模拟器）**：统计页账本卡显示「近 7 天 · 共 2 张」，7 根柱子里 20–25 号是浅灰底线柱（0 张）、
26 号一根实柱（2 张），底部日号 20…26 全部对齐。0 张 vs 没有记录在视觉上区分开了（这是这刀的主要目的）。

**门禁（683）**：tests **1539 / 0 / 8**（+6）+ detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r869-账本近七日趋势-0.61.95.apk`（133,728,460 B / md5 `23c53a65d72fe896f045223b61aaa70e`）。**只发 683。**

### r870（2026-11-26 14:0x）—— P3-07：查看器里看「图里的文字」（出货 684）

**改动**（一处入口 + 一个浮层，全部在 `SwipeableViewerOverlay.kt` 内，零新参数）：
- 查看器读取当前页的 OCR 文字（`OcrIndexRepository.textOf(image.key)`，IO 线程，按 key 变化重查）；
- `VideoViewerTopBar` 左侧出现「文字」胶囊按钮 —— **只有这张图真有 OCR 结果时才出现**，点了不会空响；
- 点开是底部浮层「图里的文字」，正文用 `SelectionContainer` 包住（最常见的用途是复制地址/号码/菜名），
  高度封顶 320dp 自己滚动，不把照片挤没。

**三个设计决定**
1. **只对本机图生效**：远端 NAS 条目没有本地 OCR 索引，不查也不显示按钮（不猜、不空响）。
2. **切页自动收起**：换到没有文字的那张时浮层关掉，避免残留上一张的内容。
3. **不新增组件参数**：`SwipeableViewerOverlay` 已经有 15+ 参数，改成内部自查 state，
   免得再动那串已经踩过 lint baseline 的签名。

**踩坑**：detekt `ComposableParamOrder` —— 给 `VideoViewerTopBar` 加可选参数时放在 `modifier` 之前会红，
必须 `无默认值参数 → modifier → 有默认值参数`。调用点用命名参数，所以调序零影响。

**修了两条被顶栏改动触发的护栏**
- `ButtonUnificationTest`：裸 `TextButton` 从 2 增到 3 ⇒ 在 ALLOWLIST 里补书面理由（三个都是 44dp 顶栏胶囊，
  LqButton 的尺寸为页面级操作设计，套进顶栏会撑破 44dp）。
- `VideoControlsPlacementTest`：它钉「整个文件只有一处『关闭』」⇒ 浮层那颗改成「收起」
  （语义也更准：顶栏那颗才关查看器）。

**⚠️ 未设备目视**：模拟器起进程后 `adb` 报 `device offline`（今天第三次），本轮**没有**在设备上看到
「文字」按钮与浮层的样子。已验的只有：编译 + detekt + 全量单测 + lint。**按钮是否只在有 OCR 文字时出现、
浮层在浅/深色下的观感，都还没有像素证据。** 下次有设备时第一件事验这条。

**门禁（684）**：tests **1539 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r870-查看器看图里文字-0.61.96.apk`（133,744,844 B / md5 `6ca04ea96fb82452662ebabffa231fbf`）。**只发 684。**

### r871（2026-11-26 14:4x）—— P3-05：大文件页新增「视频」一档（出货 685）

**背景**：`TopLargeFilesScreen` 原来只列照片（注释写"视频不是照片清理的对象"）。但用户的实际痛点是
**手机被视频吃满**，而视频恰恰是单文件最贵的 —— 排除它等于把这个页面最有价值的一档关掉了。

**改动**
- 新增纯函数 `topLargeVideos(images, count = 20)`：与 `topLargeFiles` 同口径（排除 0 字节、按大小降序、取前 N），
  只把 `isVideo` 的筛选反过来。**两个函数不合并成带参数的一个**：合并后参数传错就会无声串档，
  分开写才能让各自的护栏独立钉住"视频不混进照片档"。
- 页面加「照片 / 视频」两枚文字胶囊切换（默认照片 = 旧行为），标题与副标题随档变化。
- 视频项**不加载首帧**：Coil 的视频解码在部分机型要额外解码器，失败会留灰块、看起来像坏数据；
  改用「胶片格 + 播放箭头」，读者一眼知道是视频。

**单测（+2 条，共 5 条）**：视频档只收视频且降序有上限（混一张巨大照片不进去）/ 两档互补不重叠。

**门禁（685）**：tests **1541 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r871-大文件页加视频档-0.61.97.apk`（133,761,228 B / md5 `c9cae815d06b96ae1fdf755875a7f8b3`）。**只发 685。**

**⚠️ 未设备目视**：与 r870 同因（模拟器 adb 掉线），「照片 / 视频」胶囊切换与视频项的观感没有像素证据。

### r872（2026-11-26 15:0x）—— P3-04 多语言：结构起步 + 英文首批（出货 686）

**先量后做**：全仓含中文的字符串字面量 **2697 处 / 211 个文件**（`tools/lq_i18n_baseline.py` 可复算）。
不可能一轮迁完，所以本轮只做**结构**，并把设置页整片迁成样板。

**立起来的东西**
1. `res/values/strings.xml`（中文默认，唯一真源）+ **新建 `res/values-en/strings.xml`**，两文件**键完全对齐（43/43）**。
2. 命名规范：按界面模块分前缀（`common_` / `settings_` / `deck_` / `gallery_` / `nas_` / `viewer_` / `stats_`…），
   写进 **`docs/I18N-PLAN.md`**（含迁移三步法、分批 B1–B5、三条明确取舍）。
3. **防回退护栏 `I18nBaselineTest` + `tools/lq_i18n_baseline.py`**：基线 `docs/i18n-baseline.txt` 记录每个文件的
   中文字面量数量，**只减不增**；新增文件含中文直接红。**已实测有效**（临时塞一句中文立刻报「从 2 涨到 3」）。
4. 设置页整片迁移：36 条（通用词 6 + 分组标题 6 + 行标题 24）。

**迁移时踩到的两条（都写进 I18N-PLAN 了）**
- `stringResource` 只能用于 `@Composable`；`SettingsRowEnv.buildXxxRows()` 这类**构建函数不是 composable**，
  必须 `env.context.getString(...)`。
- 文案进资源后，**两条源码锚点护栏必红**（`BatchProgressReminderTest` 钉 `title = "整理进度提醒"`、
  `SettingsSeenPhotosPlacementTest` 钉 `SectionHeader("搜索与索引"`）⇒ 改成钉**资源键**。

**设备实测（模拟器 + per-app locale）**：`cmd locale set-app-locales … --locales en-US` 后重进设置页，
dump 到 `Appearance / Theme / Top Bar / Display / Liquid Glass / Home Widget / Tag Selection / Quick Action Buttons`
—— **英文真实生效**（截存档 `.shots/r872-en-settings.png`）。`aapt2 dump resources` 同时确认 APK 里
`string/settings_row_theme` 有 `()` 中文与 `(en) Theme` 两套配置。
⚠️ 其余页面仍是中文（未迁移），这是预期，不是 bug。

**门禁（686）**：tests **1542 / 0 / 8**（+1 条 i18n 基线）+ detekt 0 + lint 0 Error（补齐 6 条历史键的英文才过
`MissingTranslation`）+ dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r872-多语言结构起步-0.61.98.apk`（133,778,524 B / md5 `5924cd8fb031375ea556a70072126783`）。**只发 686。**

### r873（2026-11-26 15:3x）—— 英文名 Cull + OCR 改长按（出货 687）

**用户拍板两件事**
1. **英文名定为 Cull**（不用 Tabula）。`values-en` 的 `app_name` / `widget_name` / `settings_row_about`
   全改；中文侧 `settings_row_about` 从「关于 Tabula」改成「关于两清」（中文品牌不译）。
2. **删掉顶栏「文字」胶囊，改长按图片弹浮层**——理由（用户原话）：常驻胶囊遮挡画面、用处不大。
   零常驻元素，需要时才出现。

**长按是真的有占用（用户提前问到了）**
查看器的 `onLongPress` 早已被两件事占用：**动态照片播放**（`isLivePressed`）与 **HDR 对比**
（`isHdrComparePressed`），优先级 Live > HDR。所以不能直接挂 OCR，否则等于把动态照片的长按弄坏。

分流按能力走（`SwipeableImagePage` 新增 `onRequestOcr`）：**有动态照片 → 播；纯 HDR → 对比；
两者都没有且有 OCR 结果 → 弹「图里的文字」**。代价说清楚：**动态照片和 HDR 图的长按看不到文字**，
这是刻意取舍 —— 那两件事是图片自身的呈现能力，OCR 只是附加信息。

顺带把 `ButtonUnificationTest` 的 ALLOWLIST 从 3 改回 2（顶栏胶囊删了）。

**门禁（687）**：tests **1542 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r873-英文名Cull与OCR改长按-0.61.99.apk`（133,778,512 B / md5 `0a320181f08ff431a2d5c9d1fd111172`）。**只发 687。**

**⚠️ 未设备目视**：长按分流（尤其"动态照片优先"）必须在真机上验 —— 长按一张普通截图应弹浮层、
长按一张 Live Photo 应播放，两者都不能出错。

### r874（2026-11-26 16:0x）—— 查看器补分享/收藏（出货 688）

**用户澄清（更正 r873 里的理解）**：底部缺的是「**分享和收藏**」，不是搜索；
并且**回收站、隔离区不用**这两个动作。

**改动**
- **补** `DuplicateListScreen`（重复清单的大图）、`PhotoSearchScreen`（搜索结果的大图）：
  `onShare` + `isFavorite` + `onToggleFavorite`（写 `favPrefs.favoriteImageIds`）。
- **移除** `RecycleBinScreen` 的 `onShare` 及其 `rememberShareLauncher`（回收站按用户要求不做分享）。
- 隔离区本来就没有，未动。

**未做（下一轮）**：`NasOnlyCollectionScreen` / `SizeMismatchCollectionScreen` 的**收藏**（它们已有分享）、
`NasDuplicateGroupsScreen` 的分享+收藏。这三处不是遗漏，是本轮时间用尽，按同一模板补即可。

**门禁（688）**：tests **1542 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**
（`RecycleBinScreenKt` 因移除分享降到 150）。
**出货** = `两清-r874-查看器补分享与收藏-0.62.0.apk`（133,794,900 B / md5 `0091c70208492362f16cbd7f4ac3adc4`）。**只发 688。**

**⚠️ 未设备目视**：分享胶囊与心形只在传了回调的页面出现，需要在真机上逐个页面确认（尤其重复清单两页对比的布局）。

### r875（2026-11-26 16:3x）—— NAS 三处的结论 + i18n B1 开头（出货 689）

**NAS 三处：结论是「都不加」，不是漏做。** 查了代码，加也无效：
- **收藏**：收藏键是 MediaStore `_ID`，`RemoteViewerEntry` 没有；`favTarget` 的判定要求 `imageOrNull != null`
  ⇒ 对远端项恒为 null，心形不会出现。
- **分享**：`canShare` 要求 `item.imageOrNull != null || item.entryOrNull?.localUri != null`，而
  `NasDuplicateGroupsScreen` 全文 **0 处 `localUri`**（NAS 重复组只持有远端路径）⇒ 分享胶囊不会出现。
- 真要做，得先在数据层回答「这个 NAS 文件在手机上有没有副本」——那是另一件事，不是 UI 能补的。

**i18n B1 开头（牌堆可见文案）**：新增 4 个键、替换 7 处
- `deck_scope_done_switch_all_nas`（范围整理完的 Toast）
- `deck_nas_unsupported_filter`（NAS 不支持实况/截图/录屏/全景的提示）
- `deck_added_to_album`（`已添加到「%1$s」`，覆盖 3 处 + 1 处 `$name` 变体）
- `deck_multi_albums_selected`（`已选 %1$d 个图集`）

`values` 与 `values-en` 键数 **47 / 47，完全对齐**。

**顺带修正一个判断**：一度以为"2696 处里大量是日志"，实测 `Log/println` 只占 34 处 —— 那些中文绝大多数
真的是面向用户的（Toast / contentDescription / 提示）。B1–B5 的估量按原样算。

**门禁（689）**：tests **1542 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r875-牌堆文案进资源-0.62.1.apk`（133,797,104 B / md5 `d7391657c2c5774a3b45268a311410ab`）。**只发 689。**

### r876（2026-11-26 17:0x）—— i18n B1 主体：修统计口径 + 牌堆文案（出货 690）

**先修工具**：基线统计把**注释里的引号中文**也数成了字面量（如 `// 叠一条"每侧至少 16dp"`）。
`strip_comments()` 先进两边（python 脚本 + Kotlin 测试，算法必须一致）：

| | 文件数 | 中文字面量 |
|---|---|---|
| 修前 | 211 | 2696 |
| 修后 | **137** | **2093** |
| 本轮后再降 | **135** | **2074** |

⇒ 74 个文件的"中文"全在注释里，本来不用动。

**迁移了 19 条（牌堆）**
- `CardStack`：顶卡位置播报（`第 %1$d 张，共 %2$d 张`）+ 5 个 TalkBack 自定义动作
  （保留/隔离/打开大图/归类/撤销）——6 条。
- `DeckScreen`：范围整理完的 2 条 Toast、`已移入回收站`、`正在准备…`、空态 3 条
  （无媒体/换范围提示/调整范围按钮）、`手机图集`、图集空态 2 条、`范围 %1$s`、`范围 %1$s 等 %2$d 段`
  ——13 条。

**⚠️ `NasDeckScreen` 的回执文案一律不迁（技术判断，不是偷懒）**
`receiptKind()` 靠**文案前缀**判定回执类型：`startsWith("已撤销")` / `startsWith("已添加到")` /
`contains("移入隔离区")`。文案一进资源、英文变成 `Undone`，判定全失效 —— 撤销窗口时长（6s/3s/4s）
会集体退化成默认值，**而且没有任何测试会红**。正确顺序是先把回执类型改成枚举随消息传递，
再迁文案。已写进 `docs/I18N-PLAN.md` §7.2。

**测试同步**：`DeckAccessibilityTest` 原钉中文文案与 `CustomAccessibilityAction("保留这一张")`，
改为钉资源键（`R.string.deck_action_keep` 等）。

**门禁（690）**：tests **1542 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 202 PASS**。
**出货** = `两清-r876-牌堆文案与无障碍进资源-0.62.2.apk`（133,806,144 B / md5 `6ccd2ffa8cfa988602f0ba19449ea66e`）。**只发 690。**

### r877（2026-11-26 18:0x）—— 拆掉「靠文案判逻辑」的定时炸弹（出货 691）

**问题**：`NasDeckScreen.receiptKind()` 用 `text.startsWith("已撤销")` 之类推回执类型，再据此决定
撤销窗口时长（6s / 4s / 3s）。文案一改（多语言或单纯改措辞），判定全落空、时长集体退化成 2.5s，
**没有任何测试会红**。

**改法（两步，先立测试再改代码）**
1. **新增 `NasReceiptPolicy.kt`**：`NasReceiptKind` 枚举（NONE/UNDONE/CLASSIFIED/RECYCLED/QUARANTINED/OTHER）
   + `dwellMs(kind)` + `undoable(kind)` + `fromLegacyText()` 兜底（只给文本时用）。
2. **`NasReceiptPolicyTest`（5 条）** 先钉住三个历史数字：隔离 6s、归类 **4s（必须 > UndoSnackbar 的 3s，
   否则超时提交归档那步被吞）**、撤销 3s；以及"英文文案走兜底只退化成 OTHER、不崩也不把时长算错"。
3. `NasDeckScreen` 改成显式 `var receiptKind: NasReceiptKind` 状态，所有判定读枚举，文案只用于显示。

**之后才迁文案**（这一步以前是不敢做的）：NAS 牌堆 13 条 —— 回执 3 条、`撤销`/`取消`、彻底删除对话框 3 条、
`%1$d 张待整理`、`正在处理…`、空态提示。中英键对齐。

**遗留（已记进代码注释）**：`DeckDisposeOutcome` 仍只带 `message: String`，所以那一处走 `fromLegacyText`
兜底 —— 英文环境下会退化成 OTHER（丢撤销按钮，但不崩）。彻底解法是让 VM 直接返回 `NasReceiptKind`，
属数据层改动，留到下次动 `NasSyncViewModel` 时一起做。

**顺带**：`NasDeckScreen` 原来完全没有 `context`（文案都是字面量）；迁资源后主函数与两个子组件各补了一个
`LocalContext.current`。

**门禁（691）**：tests **1547 / 0 / 8**（+5 条回执策略）+ detekt 0 + lint 0 Error。
i18n 基线降到 **135 文件 / 2060 处**（本轮 −14）。

**⚠️ dex 从 202 涨到 207**（`NasDeckScreenKt`，仍是全仓最高，余量 48）。涨的原因是新增了
`LocalContext` 引用、`receiptKind` 状态与十余处 `getString` 调用 —— 换取"逻辑不再靠文案"。
仍 PASS，但要记着：这一屏是唯一在涨的，下次动它时先看这条。

**出货** = `两清-r877-回执判据改枚举-0.62.3.apk`（133,811,060 B / md5 `e7641a89ae699ff5f90b8bd94b686e72`）。**只发 691。**

### r878（2026-11-26 18:2x）—— i18n B2 第一页：隔离区（出货 692）

**B2 盘点**（按文件）：`CollectionPages` 70 / `AlbumCleanupScopePage` 58 / `AlbumViewScreen` 53 /
`CollectionScreen` 42 / `RecycleBinScreen` 34 / `QuarantineScreen` 27 / `PhotoSearchScreen` 25，合计 **311**。
一轮做不完，按页推进；本轮取最独立的**隔离区**。

**改动**：`QuarantineScreen.kt` 的 27 条全部进资源（标题/说明/空态/待删计数/提交确认/手机端恢复提示/
缩略图无障碍名），新增 `quarantine_*` 24 个键 + 复用 `common_delete` / `common_restore` / `common_undo` /
`common_video` / `common_photo`。

**踩坑**：给 `QuarantineThumbnail` 补 `context` 时插错了位置 —— 落进了 `onLoaded: (Bitmap) -> Unit = {`
的默认 lambda 里，报「@Composable invocations can only happen from the context of a @Composable function」。
教训：**往函数里插 `val` 前先确认插的是函数体，不是参数默认值**（`= {` 与 `) {` 长得很像）。

**门禁（692）**：tests **1547 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 207 PASS**（余量 48）。
i18n 基线 **134 文件 / 2033 处**（本轮 −27）。
**出货** = `两清-r878-隔离区文案进资源-0.62.4.apk`（133,823,152 B / md5 `325bc3a2e6566cca34772879cb50d9bd`）。**只发 692。**

### r879（2026-11-26 18:3x）—— i18n B2 第二页：回收站（出货 693）

**改动**：`RecycleBinScreen.kt` 的 34 条进资源。新增 `recycle_*` 20 个键 + 复用
`common_cancel` / `common_delete` / `common_restore` / `common_video` / `common_undo`，
另新增 `common_select_all` / `common_deselect_all`。

覆盖：顶栏（清空/更多/自动清理开关两档文案）、多选（全选/取消全选/已选中）、行内动作
（还原/彻底删除/恢复/删除）、两个确认框、`%1$d 项待处理 · 约 %2$s`、排序两项、分组两项、空态两句。

**这页的坑**：`context` 分散在三个 composable 里（主屏、`RecycleBinTopBar`、`EmptyRecycleBin`），
每个都要单独补 —— 前两个报错时容易漏第三个。补的时候注意别插进参数默认 lambda（r878 刚踩过）。

**门禁（693）**：tests **1547 / 0 / 8** + detekt 0 + lint 0 Error + dex **19 个 / 最高 207 PASS**。
i18n 基线 **133 文件 / 1999 处**（本轮 −34）—— **首次跌破 2000**。
测试同步：`RecycleBinSelectAllTest` 原钉 `"取消全选"` 字面量，改为钉 `R.string.common_deselect_all` / `common_select_all`。
**出货** = `两清-r879-回收站文案进资源-0.62.5.apk`（133,832,752 B / md5 `03112c3effecdc8fc5b4e7fe98cb1454`）。**只发 693。**

### r880（2026-11-26 20:3x）—— 真机三缺陷：A / D / E（出货 694）

真机报告（`docs/TEST-真机-2026-11-26-r877.md`）列了 5 条问题。本轮修 A / D / E，B 查出是口径问题。

**A（320dp 列表文件名被压）—— 根因和直觉完全不同**
那个"尾部图标"**不是图标**，是 `MonthTimelineRail` 的滑轨拇指（三条灰线）。`railAvailable` 只读
`gridState.layoutInfo`，从宫格切到列表后 gridState 保留旧测量 ⇒ 滑轨继续画在列表右侧、正好压住文件名末尾。
修法 1 行：`railAvailable` 里 `if (local.mode != MediaViewMode.GRID) return@derivedStateOf false`。

**D（撤销不回滚计数）—— 真机现象成立，但根因不是"漏调回调"**
我先按直觉加了 `p.onUndoKeep(image.key)`，**被调查推翻并已回退**：
- 屏幕上的「N 张待整理」来自 `currentBatch`，不是 seen 账本，补它不影响显示；
- SWIPE_AUTO 归类路径本来就没调过 `onKeep`，无条件 `unmarkSeen` 会**多减**账本。

**B / D 其实是同一个口径 bug**：同屏两处算法不同 —— 卡片角标用 `items.size`，底部计数用
`items.size - currentIndex - 1`（不含手里这张）⇒ 首张恒差 1（15 vs 14）。
修法：新建 `deck/DeckProgress.kt`（`remaining(total,index)` = **包含当前张** + `position()`），
四处调用点（手机牌堆可见/通知、NAS 牌堆可见/通知）统一过去，并加 `DeckProgressTest`（4 条，
其中一条逐索引验证"序号+剩余=总数"）。副作用：进度通知里的数字从 14 变 15（更准）。

**E（完成页无出口）**：`BatchCompletionScreen` 加可选 `onOpenLibrary`，完成页多一枚「回到图库」
（接 `p.onNavigateToAlbums`）。按返回仍会退 App —— 那是系统行为，本轮不拦。

**未改**：C（副标题年月重复，需拍板文案）、F（信息行截断，仅记录）。

**门禁（694）**：tests **1551 / 0 / 8**（+4 条 DeckProgress）+ detekt 0 + lint 0 Error +
dex **19 个 / 最高 207 PASS**（余量 48）。
**出货** = `两清-r880-真机三缺陷修复-0.62.6.apk`（133,833,200 B / md5 `c507ecaebb158bf993d198ba67adf747`）。**只发 694。**

**晚上真机请重点复验**：① 首页「N 张待整理」与牌堆「共 M 张」是否一致（应完全相等）；
② 320dp 隔离区列表文件名右侧是否还有灰线；③ 完成页是否多出「回到图库」。

### r882（2026-11-26 20:1x）—— 三路并行：C + 搜索页 + 相册页（出货 696）

**并行分工（首次按"一页一资源文件"拆，零冲突）**
| 路由 | 范围 | 产出 |
|---|---|---|
| 主会话 | C：隔离区副标题年月重复 | `QuarantineScreen.kt` 1 处 |
| 并行 A | `PhotoSearchScreen.kt` | 25 → 0，`strings_search.xml` 24 键 |
| 并行 B | `AlbumViewScreen.kt` | 53 → 0，`strings_gallery.xml` 46 键 |

**C（真机实测）**：`folderOf()` 取的目录末两段已含年月（`Camera/2026-11`），后面又拼 `item.month`
⇒「Camera/2026-11 · 2026-11 · 10.05 MB」，320dp 截断后正好只剩重复那段。改成
`listOfNotNull(folder, month.takeIf { !folder.contains(it) }, size, stamp).joinToString(" · ")`。

**顺手修掉一个线上文案 bug**（并行 B 报告时挖出来的，不是本轮引入的）：
隐藏相册确认框原模板是 `"隐藏「${p.album}.name}」？"` —— 插的是 **Album 对象**、`.name}` 是字面量，
线上一直显示「隐藏「com.tabula.v3.data.model.Album@1a2b.name}」？」。改为传 `p.album.name`。

**两路的结构改动（要知道）**
- `PhotoSearchScreen`：`SearchSource` 枚举从 `label: String` 改成 `@StringRes val labelRes: Int`（计划 §8 的方案 A）。
- `AlbumViewScreen`：`AlbumPickerDialog` 的 `title` 改成 `String? = null`（`stringResource` 不能做默认参数），
  进函数后用 `title ?: stringResource(...)` 解析 —— **跨文件 API 变化**，调用点已确认全绿。

**门禁（696）**：本会话相关包（screens / liangqing.photos.ui / deck）全绿 + detekt 0 + lint 0 Error +
dex **19 个 / 最高 207 PASS**（`AlbumViewScreenKt` 168→170，i18n 改动带了一点）。
**⚠️ 并行避让**：本轮撞上另一个会话在做「玻璃降通透」（`GlassIntensityMapping` / `GlassDockConsistencyTest` 等
6 个文件已改、代码未改完），它的中间态会让 `GlassDockConsistencyTest` 红。故本节改号 **r881 → r882**、
版本 695 → **696**，且**只提交本会话的文件**，不碰玻璃那批。全量单测在它收工前不可信，本轮改为
跑本会话相关包（screens / liangqing.photos.ui / deck）+ detekt + lint + assemble。
i18n 基线 **131 文件 / 1921 处**（本轮 −78）。
**出货** = `两清-r882-搜索与相册页进资源-0.62.8.apk`（133,883,172 B / md5 `885aff3e0d56b03a86a13cc50db5026c`）。**只发 696。**

### r883（2026-11-26 20:3x）—— 真机缺陷队列 P0/P1 一批（⚠️ 未出包，见文末）

来源：并行会话的 `docs/BUG-QUEUE-真机-2026-11-26.md`（五轮真机实测，基线 r880/694）。
**一条 P0 + 五条 P1 已修，三条待拍板，一条被证伪。**

**P0「完成页『回到图库』点了没反应」—— 我 r880 埋的**
根因：`DeckScreen.onNavigateToAlbums` 从来没被 MainActivity 传过（默认 `{}`）。按钮可点、回调是空的。
修：`MainActivity` 补 `onNavigateToAlbums = { isAlbumMode = true }`（语义与 NAS 同步页 `onOpenGallery` 一致）。
**加了护栏 `DeckCompletionExitWiringTest`**（钉"调用点传了"+"传的是 isAlbumMode"，不是换 screen）——
这类"参数有默认空 lambda + 调用点漏传"的坑 r778 踩过一次，这次一次性钉住。

**P1-1b「删除原位置照片确认框每次进图库都弹」**
根因：`onDismiss` 只关窗、不记事 ⇒ 每次 `isAlbumMode` 变 true 又弹（实测 2/2）。
修：`snoozedSourceUris` 记住"已推迟过的那批"，同一批不再自动弹；主动入口 `onCleanupSourceImages` 不受影响。
**更彻底的重设计（按批合并 + 缩略图 + 账本入口）待拍板**，见队列原文三条建议。

**P1-6「NAS 空态页码 1/0」**：`TopBar` 的 DATE 分支 fallback 没有空批保护（INDEX 分支 r728 已加过）⇒ 补 `"--"`。

**P1-2「回收站顶栏 320dp×2.0 重叠」**（并行 A）
**纠正了一个前提**：回收站早就不手写顶栏了（走共享 `LqTopBar`，且有护栏禁止手写返回键）。
真因是 `LqTopBar` 的 START 分支文本列**没有 weight**。修法：Row + 两枚 weight Box 包住文本/按钮，文字区固定
`width - 170dp - 44dp - 24dp`；并在 `fontScale ≥ 1.6 且 < 400dp` 时把「清空」收进 ⋮ 菜单。
**待拍板**：① 推翻 r591（清空从顶栏移入 ⋮）② 副标题仍 1 行（"约 3 MB"会丢）③ 是否改 `LqTopBar.kt` 加 weight（根治，7 页受益）

**P1-3「设置页」**（并行 B）**纠正了一个误判**：「去添加」被压的悬浮钮**不是 App 控件**（三星系统助理菜单，
两页同坐标、400dp 无）⇒ 这属于 P2-12 同一原因，App 侧不用改。
已修：徽章 `maxLines=1 + softWrap=false`；行标题在 `fontScale ≥ 1.6 且 < 400dp` 时允许两行（否则 280dp 放不进 240dp）。
**待拍板**：两行 vs "只保证文件名单行 + 图集名两行"。

**P1-4 + P1-5B1**（并行 C）
- 须知页按钮文字被硬裁：`LqButton` 加 `flexibleHeight`（默认 false，其余调用点零影响），须知的取消/确认两枚启用。
- 首页「2023 Feb」被截成「2023…」：`FitSingleLineText` 按可用宽度**逐档退字号**（12→11→10→9sp），
  320dp×2.0 下显示完整；所有日期头共用一处，只有真放不下才退档。
- **未改**：图集名「新建…」—— 需要"大字号时 3 列降 2 列"，属列数决策，**待拍板**。

**P2-7（隔离区副标题年月重复）**已在 r882 修掉。**P2-9（死 pref `deck_shows_videos`）**：全仓零引用，
设备上那个键无害，不处理（要清也是数据迁移，收益≈0）。

**⚠️ 未出包的原因**：并行会话正在做「玻璃降通透」，`BackdropGlassSurface.kt` 每分钟还在写，
它的半成品让 `:app:compileDebugKotlin` 红（`actual type is 'Unit', but 'RoundRect' was expected`）。
本轮改动本身没有编译错误（错误列表里只有玻璃那一个文件）。**等它停笔后由主会话统一编译 + 门禁 + 出包。**

### r884（2026-11-26 21:4x）—— 拍板三条落地（出货 699）

r883 留了三条要拍板，用户当场定了，本轮落地。

**① 清空按钮：不藏进 ⋮，改缩成图标（否决了并行 A 的方案）**
r591 定过「清空必须常驻」—— 危险操作藏进二级菜单等于逼用户去翻，方向反了。
腾空间的正确做法是**同一位置、更小形态**：带字按钮 88dp → `DeleteForever` 图标 40dp
（红色仍承载危险语义，`contentDescription` 给无障碍）。
文字区从 70dp 回到 118dp，标题 3 字放得下。菜单里那项已删除。

**② 设置页行标题：保持两行**（并行 B 在 r883 已实现，无需改动）

**③ 图集网格：320dp + 大字号（fontScale ≥ 1.5）降 2 列**
3 列在 320dp 下每格 93dp，30sp 只放得下 4 个字形 ⇒ `Cam…`/`Scre…` 不可辨；
2 列每格 144dp，`Camera` 完整。**两处栅格必须同改**（`DraggableAlbumsGridInternal` 与 Simple 分支），
否则前 500ms 走 Simple 会闪一下 3 列。`LqResponsiveTest` 的「固定 3 列」断言改成
「规则出现两次」+ 默认仍 3 列。

**门禁（699）**：tests **1558 / 0 / 8**（+7）+ detekt 0 + lint 0 Error + dex **19 个 / 最高 207 PASS**。
**出货** = `两清-r884-清空改图标与图集降列-0.62.11.apk`（133,932,324 B / md5 `2bb7554903b92d5229f11e02cde021d3`）。**只发 699。**

**⚠️ 版本号被并行会话占用**：我原本排 698 / 0.63.0，但那一刻 `build.gradle.kts` 里已经是
698 / 0.62.10（另一个会话改的），出货脚本按「文件名版本 ≠ 包内版本」直接拒了。退到 **699 / 0.62.11**。
**并行撞号已经是本轮第三次**（r881→r882、695→696、698→699），凡是共享 `build.gradle.kts` 的并行都建议先查一次当前值再排号。

### r885–r886（2026-11-26 21:4x–22:2x）—— 液态玻璃：通透 / 按压 / 折射（出货 700 → 702）

**起点**：用户要「类似 iOS 27 的液态玻璃」。诊断出的三个**机制性**原因（不是参数没调好）：
① 浅色磨砂底 0.67 ⇒ 只透出三成背景，读作不透明白药丸；② lensing 在 r697 被证明与 blur 不可共存而放弃；
③ 高光是编译期常量（全仓无传感器/滚动驱动）。iOS 的「液态」只在运动中出现，纯静态调参永远不像。

**第一批 · 通透度（真机 A/B 已验）**
`glassLegibilityAlpha` 浅色 `0.52..0.82 → 0.28..0.52`（默认 0.67→0.40）。**深色不动**——r515 真机实拍过，
深底降磨砂只会把「背后白字与控件文字叠读」放回来。可读性改由新令牌 `rememberGlassTextShadow`
（极性阴影：深字配白晕、白字配黑晕，iOS vibrancy 的思路）承担，已接 ModeToggle / FilterDock /
FixedTagBar / AlbumDropTarget 四处真玻璃文字。
**验**：同机型同页截图，改前胶囊内一片均匀白雾，改后能读出背后 doc 的表格线、蓝色高亮与彩字（`.shots/r881_ab.png`）。

**第二批 · 输入响应**
- 按压聚光做进 `BackdropGlassSurface` 底层：`PointerEventPass.Initial` **只观察不消费** ⇒ clickable/滚动/手势
  全不受影响，5 处玻璃零改动自动获得。`pressGlowAlpha=0.14`、`pressTintBoost=0.30`，按下 90ms 进、松开 260ms 散。
  松手判定用「changes 里还有没有按下的指头」，**不要等 Release**——手势被上层抢走时收不到它，高光会永久卡亮。
- 查看器两处（页码条 / 提示胶囊）显式 `pressGlowAlpha = 0f`：那里触摸语义是切图/关闭。
- ModeToggle 拇指液滴：切换时沿运动方向 1.045 拉伸 + 低阻尼回弹。**独立 Animatable**，
  不许改写 offsetX 主动画（那条带着 reduceMotion 的 snap 分支）。
- 真机实测：按压生效但弱（像素最大差 16/255）——白色玻璃压白文档时「白上加白」是天生物理限制，
  iOS 靠缩放+触觉补。要更强就加按压缩放（未做）。

**第三批 · 几何环带折射（绕开 r697 的第二条路）**
`refractionBand=8dp / refractionInset=2.5dp`。在**已有的那个**模糊节点里把录制层再画一遍
（`clipPath(环形) { scale(分轴) }`），环带内看到「靠内 2.5dp」的内容 ⇒ 边缘错开、读作折弯。
**零新增离屏层**——这是与 r697「两节点嵌套双双失效」的关键区别；护栏 `GlassRefractionTest` 钉死
「整份文件只能有 1 个挂 composeEffect 的 graphicsLayer」。
**参数定稿史**：初版 6/4（位移:带宽 ≈ 0.67）在深色 + 高对比文字背景上重影明显（标题被读出两层），
改 8/2.5（≈ 0.31）后消失。**比值不许回到 0.5 以上**；查看器两处传 `refractionBand = 0.dp`。
环形路径只支持 Rounded/Rectangle 两类 Outline（覆盖 Pill），Generic 返回 null 自动跳过折射。

**r886 · 按压缩放 + 磨砂底定稿（702）**
- `pressScale = 0.03f`：按下缩到 97%，走绘制期 `graphicsLayer` 变换 —— **不改布局**，热区与
  `sampleOffsetPx` 都不受影响（改 size 会让 44dp 图标掉出触控标准，且打断采样偏移）。查看器两处 `pressScale = 0f`。
- 真机实测（按住截图逐像素比 + 量边缘）：胶囊四周内收约 10px，是最清晰的按压反馈。
  **为什么必须加**：白玻璃压浅色内容时，提亮+聚光的像素最大差只有 16/255（白上加白），视觉上几乎为零。
- **磨砂底 0.40 → 0.46**：真机在**大字号文件名列表**（`mmexport…` 60px 正文级）上发现 0.40 挡不住 ——
  糊完仍可辨字形，与胶囊内文字打架。0.46 让文字从近黑变灰，但仍留形：
  **42px 模糊对 60px 字号有物理上限，不是数值能解决的**。
- **下一步可选（未做）**：用 `RenderEffect.createColorFilterEffect(ColorMatrix)` 对采样内容做对比度压缩。
  这**不违反 r697 结论**——颜色映射是逐像素线性变换，与高斯卷积**可交换**，不会被 blur 抹平；
  与 shader 那个「content 恒绑原始输入」的问题不是同一回事。这才是 iOS regular 变体「blur + 调亮度对比度」的真身。
- **更正一条**：`adaptiveTint` 只翻色相、不动 alpha，0.08 的黑与白几乎无差 ⇒
  **它治不了「顶栏图标玻璃在浅色近白底上隐形」**。那条要单独设计（提高 tint / 加 legibility / 换材质）。

**门禁（702）**：tests **1558 / 0 / 8** + detekt 0 + lint 0 Error。`lint-results-debug.html` 因被并行进程占用
写不进去导致任务红，但 XML 里 Error/Fatal = **0**，且改动 4 个文件零条目（无行号漂移翻旧账）。

**仍然没做（下一手的起点）**
- **动态高光**（滚动/触摸驱动）—— 「液态感」的最后一层，成本最低收益最高。
- **自适应明暗只 1/5 处**（仅 ModeToggle 开 adaptiveTint）—— 铺开可顺带治「顶栏图标玻璃在浅色近白底上隐形」。
- **按压缩放**（0.97）—— 白底上唯一能看见的按压反馈。
- 色散：几何法能勉强给一点，但会加重重影，判定不做。
- N7 无障碍只能部分移植：Android 没有「降低透明度」系统开关，「减弱动态」已有。

**撞号**：本轮排号被并行会话连续占用（698→699→700），三次改号。**排号前必须 `grep versionCode` 现查。**


### r887（2026-11-26 22:0x）—— 两页 i18n + 一条 P2（出货 703）

**i18n 三路并行（一页一资源文件，零冲突）**
| 文件 | 迁移 | 资源 |
|---|---|---|
| `AlbumCleanupScopePage.kt`（实际在 `ui/components/`） | 58 → 0 | `strings_scope.xml` 51 键 |
| `CollectionPages.kt`（NAS 三清单） | 70 → 10 | `strings_collection_pages.xml` 50 键 |

基线 **130 文件 / 1809 处**（r882 是 1921，本轮 −112）。

**`CollectionPages` 那 10 处残留不是漏做，是判据**：
`NasReceiptPolicy.kt:66-68` 靠 `startsWith("已撤销"/"已添加到"/"已移入回收站")` 判回执类型，
所以 `CollectionPages.kt:450`、`:1044` 的回执文案**必须留在代码里**。要迁得先改判据
（让回执在产生处带 `NasReceiptKind`，UI 只显示本地化文本）。清单已写进 `docs/I18N-PLAN.md` §10。

**P2-11（筛选徽章透字）：撤回了自己的修法，改为先复验 r885**
并行 A 在 `CollectionScreen.kt` 加了不透明纸面层 —— 但同一时刻并行会话的 **r885 已经出货**
（"液态玻璃三批——通透度/按压聚光/几何折射"，700），它的方向正好相反：**降 alpha + 中文写 "offset" 阴影**。
纸面层会把 r885 的通透决策白吃掉（浅色下变回白药丸）。**已 `git checkout` 撤回**，改为：
① 真机先看 r885 的阴影是否已解决透字；② 若仍透，零残留方案是改 `FilterDockSheet` 那层
`legibilityColor` 的深色档，而不是给胶囊垫实底。

**P2-13（导出 CSV 不说落点）**：`StatRow.kt` 的导出回执带上实际文件名/目录。

**⚠️ 本轮又是"等别人"（第 4、5、6 次）**：编译红过三回 —— `SwipeableViewerOverlay.kt:841` 的
`pressScale` 传了两次、`kotlin-classes/debug` 删不掉（别的 gradle 在用）、`GlassDockConsistencyTest` 假红
（门禁跑的时候玻璃文件正在被改，重跑就绿）。**号也撞了三回**：698→699、701→703、r886→r887。
结论不变：共享 `build.gradle.kts` 与 `HANDOFF.md` 的并行，动手前先看 `git log -1` 和当前版本值。

### r897（2026-11-27 08:0x）—— 三页 i18n + release 备机复验（出货 713）

**并行三路（文件零重叠）**，i18n 全仓 **964 → 859 处 / 111 → 110 文件**：

| 文件 | 迁移 | 资源 |
|---|---|---|
| `MainActivity.kt` | 46 → 2 | `strings_shell.xml` 39 键 |
| `CollectionScreen.kt`（四清单外壳） | 42 → 19 | `strings_collection_shell.xml` 40 键 |
| `MediaInfo.kt` | **38 → 0** | `strings_mediainfo.xml` 65 键 |

**做法上的两个关键决定**
1. **`CollectionScreen` 用「旁挂 labelRes」而非改 enum 签名**：4 个 enum 的 `label` 仍保留字面量，
   另加 `labelRes` 供本页用 ⇒ **零外部文件改动**（`AlbumViewScreen` 与 `CollectionFiltersTest` 不受影响）。
   代价是 17 条中文留在 enum 里，收口要等下一轮连 `AlbumViewScreen` 一起改。
2. **两个纯 JVM 测试改成断言资源键**：`assertEquals(R.string.mi_file, row.labelRes)`，
   而不是引 Robolectric 去 `getString`。保住"算对了"这条真契约，又不依赖中文。

**release 包在备机复验通过**（这是 P0-2 拍板的关键证据）
装 713 版到 Galaxy S10e（320dp）：安装成功（复用 debug keystore ⇒ 原地覆盖、数据未丢）→ 启动无崩溃 →
首页渲染正常（标题 / 卡片 / 「5 张待整理」/ 底部胶囊）→ 查看器正常（黑底 + 页码 + 详情胶囊）。
`dumpsys package` 确认**无 `debuggable` 标记**，包 **58.2 MB**（debug 是 134.5 MB）。
⚠️ 卡片是黑的**不是 Coil 问题** —— 那 5 张是 0 B 测试文件，查看器里黄色感叹号就是"文件损坏"提示。

**未完成的**：`NasScanReport.kt`（38 处）那路在等"要不要顺带改 `NasBackgroundScanWorker.kt` 3 行"的授权时结束了，
**本轮没做**。下一轮连 `NasScanReportTest` / `NasScanReportDirectoryTest` 一起做（两个测试要把
"整句精确相等"改成"资源键 + 参数元组"）。

### r898（2026-11-27 09:1x）—— 四类文件 i18n + 测试断言去中文化（出货 714）

**又是三路并行，零文件冲突**。i18n 全仓 **859 → 751 处 / 110 → 104 文件**：

| 文件 | 迁移 | 资源 |
|---|---|---|
| `NasScanReport.kt` | **38 → 0** | 复用上轮预留的 `nsr_` 31 键 |
| `MediaInfoSheet.kt` | 10 → 0 | `mis_` 10 键 |
| `CrashLog.kt` | **42 → 0** | `crash_` 40 键 |
| `DeckMedia.kt`（`DeckListKind`） | 加法式 | `strings_deck.xml` 5 键 |

**三个值得记的决定**
1. **`SystemTrashCheck.kt` 20 处一处没迁** —— 它的文案只进 `CrashLog` 诊断导出，且会和 `MainActivity.kt:1197`
   那条**故意保留中文**的 `viaLabel` 诊断字段拼出中英混排。迁了比中文更难看。这是"能迁但不该迁"的典型。
2. **`CrashLog` 里 `TAG_ALREADY_HANDLED` 等"写入-读回"标记原样保留** —— 迁了下次启动就认不出来，会无限循环弹看门狗提示。
3. **`DeckListKind` 走加法式**（保留 `label` + 新增 `labelRes`）：`.label` 的两个消费点
   （`AlbumCleanupScopePage` / `CategorizedAlbumsView`）我直接接线了，所以 `labelRes` 不是死键；
   `label` 字面量要等下一轮把这两处彻底切过去才能删。

**这一轮最大的时间黑洞是测试，不是迁移**（约 40 分钟全花在这上面）：
- `CrashLogTest` 4 条断言钉死中文，且 Robolectric 的 `deny/grantPermissions` 对 `ACCESS_MEDIA_LOCATION` 行为不稳
  ⇒ 最终改成"断这一行存在 + 断授权前后输出不同"，**不再断措辞**；
- 中途还漏了一条 `denied.contains("未授予")` 没替换，让"修好了"这个判断假了两轮；
- `GalleryGridUnifiedTest` 的 `bounds("收藏")` 一行**不能**改成资源键 —— 那个收藏册是**测试自己构造的**
  `Album(name = "收藏")`，不走资源。改错了反而红。
- lint 抓出一个真类型错：`crash_diag_policy` 的 `%3$s` 收到 `Boolean`（原字符串模板内插会自动 toString）。

**门禁**：tests **1579 / 0 / 8**（+20）+ detekt 0 + lint 0 Error + dex **208**。出货 **714 / 0.62.26**。

### r899（2026-11-27 08:2x）—— NAS 同步链路 + 枚举收口（出货 715）

**单轮 i18n 降幅最大的一次：775 → 661 处 / 108 → 106 文件（−114）**。三路并行，文件零重叠。

| 文件 | 迁移 | 资源 |
|---|---|---|
| `NasSyncViewModel.kt` + `NasIsolationFeedback.kt` | 66→4 / 22→15 | `strings_nas_sync.xml` 153 键 |
| `CollectionScreen.kt`（4 个 enum） | 19 → **2** | 删掉 `label` 字面量 |
| `GalleryGrouping` / `OnboardingDialog` / `TabulaWidgetProvider` | 14→6 / 13→0 / 15→0 | `strings_misc.xml` |

**「已撤销」那条查证结果（重要）**：`"已撤销全部保留。"` **可以迁** —— 它只进 `Text(message)`，
不走 `NasReceiptPolicy.fromLegacyText`。真正的雷是 `"已把 NAS 那份移入隔离区，可在列表里撤销。"`（3 处），
它以 `已把` 开头、**不匹配**现有三条判据，但属于同一族回执 ⇒ 保留中文、等判据统一时一起处理。

**`NasSyncViewModel` 怎么拿到资源的**：它是 `AndroidViewModel(application)`，直接用 `application.getString(...)`，
**没有新增构造参数** —— 所以创建点一处没改。这是选它的前提：如果是普通 `ViewModel`，这活就得改 MainActivity。

**两个工程教训**
1. **`strings_nas_sync.xml` 242 行的注释用 `*/` 收尾**（Kotlin 写法），XML 里必须是 `-->`。
   后果是整段被吞进未闭合注释，`aapt` 报的是 **250 行**（`<!-- 嵌套注释`）而**不是** 242 行 ⇒ 报错行号和真凶差 8 行。
   以后 XML 报 "invalid token"，先用 `python -c "ET.parse(...)"` 找**第一个**失败点，别信 aapt 的行号。
2. **`Period.label` 又是加法式留了死键**，我接线了 4 处消费点（`AlbumViewScreen` 2 + `CollectionScreen` 2）。
   这已经是**第三次**（`DeckListKind`、`DeckMedia`、`Period`）—— 凡是 enum 的消费点散落在白名单外，
   agent 一律走加法式。**下次派活直接把消费点文件放进白名单**，省一轮返工。

**门禁**：tests 1579 / 0 / 8 + detekt 0 + lint 0 Error + dex **207**。出货 **715 / 0.62.27**。

### r900（2026-11-27 09:0x）—— 四路 i18n + 空路径修复（出货 716）

**661 → 599 处 / 106 → 101 文件（−62）**。

| 文件 | 迁移 | 资源 |
|---|---|---|
| `FilterDockSheet` / `AlbumDialogs` / `TopLargeFilesScreen` | 12+10+9 → 0 | `strings_ui_misc` 28 键 |
| `MediaClassification`（`labelOf`→`labelResOf`） | 11 → 0 | `mc_` 9 键 |
| `NasSyncScreen` / `FluidCloudService` | 12+11 → 0 | `nss_` 11 + `fcs_` 7 |
| `WidgetGuideBottomSheet` | 14 → **0 迁** | 全部是 `Log.*`，不迁 |

**用户拍板的三条 + 落实**
1. **出货维持 debug**（不切 release）—— 理由：R8 最可能造成"静默失败"（WebDAV 移动返回成功但没动），只有真实使用能暴露。
2. **顶栏触控 40dp 不动** —— `actionGap` 只有 6–10dp，撑 48dp 会让邻按钮点击区重叠。
3. **空 relativePath 修了** —— `CollectionPages.kt:584` 加 `filter { it.isNotBlank() }`，修掉 `a · · b` 连续分隔符。

**用户待定的第四条（搜索别名 117 处）** —— 查证后的结论（值得记住）：
`SettingsRowSpec.title` 是 `context.getString(R.string.settings_row_theme)`，**界面早已 i18n**；
117 条全在 `keys: List<String>`（同义词表）。搜索是 `title.contains(q) || keys.any { it.contains(q) }`。
⇒ 英文环境下**不是界面看不懂，而是同义词搜不到**（搜 "Appearance" 能命中，搜 "Dark" 不行）。
真要补，正解是给英文环境补 20–30 个高频同义词，**不需全迁**。

**`strings_ui_misc.xml` 被三路并发写**：三路都用「读 → 在 `</resources>` 前追加」，合并后复核
`fd_ 8 / ad_ 11 / tlf_ 9 / nss_ 11 / fcs_ 7 / wg_ 0` 全部在位，无覆盖。**并发写同一 XML 只允许追加，禁止整文件重写。**

**两个编译坑**
1. `@StringRes` 写在**返回类型**上非法（`): @StringRes Int?`），必须移到函数声明前。
2. `SettingsRowValueLayoutTest` 用源码锚点 `s.contains("title = \"对齐抽查\"")` 钉死中文，迁移后必红 ⇒
   改成钉资源键 `title = stringResource(R.string.nss_audit_title)`。

**门禁**：tests 1579 / 0 / 8 + detekt 0 + lint 0 Error + dex **207**。出货 **716 / 0.62.28**。

### r901（2026-11-27 09:5x）—— i18n 收尾四路（出货 717）

**599 → 526 处 / 101 → 84 文件（−73，掉了 17 个文件）**。四路并行，零重叠。

| 路线 | 交付 |
|---|---|
| 图集/牌堆 | `Period.label` 删除（6 条归零）+ `NasDeckCard`/`DeckTagModeArea`/`AlbumSelectionSheet`，`strings_grouping` 19 键 |
| 数据层 | `BatchCompletionScreen`/`QuarantineViewModel`/`AlbumManager`，`strings_data_misc` 18 键 |
| 长尾 UI | 14 个 1–2 条文件，`strings_ui_tail` 21 键（`SwipeableViewerOverlay` 只改 23 行文案，玻璃逻辑零改动） |
| 诊断 | `CardPlaceResolver` **34 处一条没迁** |

## 三条比代码更值钱的结论（这轮最重要的产出）

**① 回执文案能不能迁，看调用点，不看文案本身**
`NasReceipt(kind = RECYCLED, ...)` —— **显式传 kind** ⇒ 文案随便迁，判型不依赖文字。
`NasReceiptPolicy.fromLegacyText(text)` —— **前缀兜底** ⇒ 一个字都别迁：一旦迁了，英文环境下
`startsWith("已撤销")` 永远不匹配 ⇒ 静默退化成 `OTHER` ⇒ 4s/6s 撤销窗口掉到 2.5s，**且没有任何测试会报红**。
这比"看文案是否以「已」开头"精确得多。`CollectionPages` 那 10 条之所以全不迁，就是它们最终喂给 `fromLegacyText`。

**② `CardPlaceResolver` 34 条全不迁的理由**
`lastOutcome` 早就**不上屏**了（r614 删掉整块），剩下 24 条全部经 `CrashLog` 的诊断导出给用户看。
迁了就是中英混排（诊断段落里一半英文一半中文），比全中文更难看。

**③ `VisionQueryMap` 61 条**：是「中文词 → 英文 AI 标签」映射（`"河" to listOf("river","stream")`），
中文用户搜「河」、英文用户搜「river」都能命中，**两端都已工作**。迁进 `strings.xml` 反而会让它变成运行时读不到的数据。**明确不迁。**

## 两个工具/规范教训
1. **`lq_i18n_baseline.py` 的多行注释状态机有 bug**：遇到 `"""` 开头的 KDoc 又在里面用 `#` 补注释时状态会失步，
   把后面的普通注释当成字符串内容（`CardPlaceResolver` 被多算了 5 条）。基线数字偏低时先怀疑这个，别急着改代码。
2. **`ComposableParamOrder` 的 `modifier` 位置**：要求在**无默认值参数之后、有默认值参数之前**，不是"最后一个"。
   `UndoSnackbar` 把 `undoText = stringResource(...)` 放在 `onUndo` 前面就直接被 lint 拦了。

**门禁**：tests 1579 / 0 / 8 + detekt 0 + lint 0 Error。出货 **717 / 0.62.29**。

### r902（2026-11-27 10:0x）—— 大文件拆分首刀 + i18n 收尾（出货 718）

**i18n 526 → 494 处 / 84 → 82 文件**；**P1-7 两个大文件各挨了一刀**：

| 文件 | 行数变化 | 搬出到 |
|---|---|---|
| `NasSyncViewModel.kt` | 2723 → **2661**（−62） | `NasSyncModels.kt`（72 行：4 个 sealed/enum 数据模型） |
| `AlbumViewScreen.kt` | 2937 → **2809**（−128） | `AlbumPipelineCache.kt`（137 行：`AlbumPipelineCache` + `buildAlbumPipeline`） |

**dex 也跟着降了**：`AlbumViewScreenKt` 170 → 168。这说明拆分不只是"文件好看"，真的减少了一个方法的寄存器压力。

**i18n 收尾**
- `DeckDisposal` 的 12 条（`labelFor`/`keepLabelFor`/`shortLabelFor`）全部改成 `*ResFor` 返回 `@StringRes Int`，
  `DeckListKind.label` 顺势删掉（r898 接的线，这轮才敢删）。
- `NasIsolationFeedback` 的 15 条：`blockedByScan` 11 段 → 4 键、`result` 3 段 → 3 键，
  用 `FeedbackText(@StringRes resId, args)` 范式（同 `NasScanReport.ReportText`），由调用点传 `Resources` 落地。

**判据链核实（值得记）**：`NasIsolationFeedback.result()` 的产物流向 `lastActionOutcome` → 只进 `UndoSnackbar` 的 `message`
渲染，**不进** `DeckDisposeOutcome.message` 那条 `fromLegacyText` 链路 ⇒ 可以迁。
如果当初它进了 `fromLegacyText`，迁了就是"4s/6s 撤销窗口静默掉到 2.5s 且无测试报红"。

**detekt 文件名规则又踩一次（第三次）**：`AlbumPipeline.kt` 里只有一个类 `AlbumPipelineCache` ⇒
`MatchingDeclarationName` 要求文件名等于类名，必须叫 `AlbumPipelineCache.kt`。
判据：**文件里只剩一个类/对象时，文件名跟类名走，不是跟"最显眼的那个函数"走。**

**门禁**：tests 1579 / 0 / 8 + detekt 0 + lint 0 Error。出货 **718 / 0.62.30**。

### r903（2026-11-27 12:3x）—— 五路并行：4 个文件拆分 + i18n 长尾（出货 719）

**i18n 494 → 457 处**；**四个大文件共外迁约 1875 行**到 8 个新文件。

| 文件 | 行数 | 外迁到 |
|---|---|---|
| `AlbumViewScreen.kt` | 2809 → **1802**（−1007） | `AlbumTopBarArea.kt` / `AlbumPickerDialog.kt` / `PhotoGridItem.kt` |
| `DeckScreen.kt` | 2795 → **2460**（−335） | `DeckContent.kt` / `DeckArgs.kt`（dex `DeckScreenKt` 164 → **137**） |
| `CategorizedAlbumsView.kt` | 2197 → **1737**（−460） | `AppAlbumCard.kt`（图块一族 509 行） |
| `NasSyncViewModel.kt` | 2661 → **2588**（−73） | `NasSyncHelpers.kt` + 5 个嵌套 data class 进 `NasSyncModels.kt` |

## 这轮最重要的一课：拆大文件的真实成本在测试

拆分本身 5 个 agent 十几分钟就做完了（纯搬移 + 字节级 diff 校验）。**但收尾花了近两小时**，
因为 **13 个源码锚点测试挂在原文件上**：`s.contains("text = \"关闭\"")`、`source("AlbumViewScreen.kt")` 这类。

类型和踩坑：
1. **数组展开型**：`listOf("AlbumViewScreen.kt", ...)` 原本是"这些文件里必须有 X 调用"，
   我把 `AlbumViewScreen` 展开成 4 个文件后，条件变成"4 个全都要有" ⇒ 必红。
   **正解是替换成代码实际搬去的那个文件（1 个），不是把 4 个都放进去。**
2. **`lastIndexOf` 顺序敏感**：`TopBarLargeFontTest` 用 `s.lastIndexOf("text = album.name,")` 定位顶栏标题，
   我把 `AlbumTopBarArea` 排在拼接串中间 ⇒ 命中了别的文件里的同名 text。
   **正解：把目标文件放在拼接串的末尾。**
3. **锚点已迁但测试没跟**：`SwipeableViewerOverlay` 的「关闭」早已改成 `stringResource(R.string.common_close)`，
   测试还在 `countOf(s, "text = \"关闭\"")` ⇒ 0。
4. **`@Suppress` 对 lint 无效**：`@Suppress("ComposableParamOrder")` 只对 detekt 生效，Android Lint 不认。
   `AppAlbumGridCard` 必须真调参数顺序（调用点全是命名参数，所以安全）。

**结论**：以后拆 `*Screen.kt` 之前，先 `grep -rn "source(\"<该文件>" app/src/test` 数一下有几个测试挂着它。
挂 5 个以上就先做"测试解耦"再拆，别边拆边修。

## 三条判据的补充
- **`NasSyncViewModel` 的拆分到头了**：84 个函数里严格纯函数只有 **1 个**（`actionIdentityKey`，9 行）。
  其余 78 个都依赖 `preferences`/`cache`/`viewModelState` 成员 —— **搬移救不了它，只能靠依赖注入式重构**。
  剩下 2588 行别再派人去搬，会白跑一趟。
- **`GalleryTiles` object 不能搬**：`LqResponsiveTest:105` 按路径钉死它在 `CategorizedAlbumsView.kt`。
- **`CollectionScreen` 只有 1217 行**（不是之前以为的 2135），不属于大文件范畴。

**门禁**：tests 1579 / 0 / 8 + detekt 0 + lint 0 Error。出货 **719 / 0.62.31**。

### r904（2026-11-27 12:4x）—— 四路并行：3 处拆分 + i18n 第三批（出货 720）

**i18n 457 → 403 处 / 72 → 58 文件**；三个文件继续瘦身：

| 文件 | 行数 | 外迁到 |
|---|---|---|
| `AlbumViewScreen.kt` | 1802 → **1730** | `AlbumContentLeaves.kt`（158 行，三块纯叶子）|
| `NasSyncScreen.kt` | 1810 → **1566** | `FolderPicker.kt`（289 行）|
| `AlbumCleanupScopePage.kt` | 1810 → **1410** | `CleanupScopeSection.kt`（431 行）|

dex `AlbumViewScreenKt` 168 → **161**。

## `AlbumContentViewBody` 的结构地图（本轮最值钱的产出，999 行）

**物理不可拆的 119 行**（这是拆分的硬边界，别再试）：
- **832–950 滚动脊柱**：`LaunchedEffect(visibleMonthIndex)` 与 `snapshotFlow(gridState.layoutInfo)` **分居两端**，
  拆开等于把一个状态机劈成两个 —— 月份滚动与网格位置就永远对不上。这是整块的核心，必须留在函数里。
- **grid 与 list 两个 branch**：`gridCells`/`listCells` 两套渲染分居，拆走一个另一个立刻变死代码。
- 全文件只有**一个 `by` 委托网格**，拆成两份就不再共享同一条滚动链。

**可拆的 10 个候选**（已按风险排序，本轮先做前 3 个共 94 行）：
| 优先级 | 块 | 行数 | 风险 |
|---|---|---|---|
| 1 | `AlbumPlaceIndexNote` | 24 | 低（纯叶子）|
| 2 | `AlbumFilteredEmptyState` | 13 | 低 |
| 3 | `AlbumBatchActionBar` | 57 | 低 |
| 4–6 | 搜索行 / 分组芯片行 / 顶部时间轴 | 各 30–60 | 中（读 local 多个字段）|
| 7–10 | 侧栏 / 选择模式工具条 / 下拉菜单 / 加载态 | 各 40–90 | 中高（含状态写回）|

**如果要继续拆**：从第 4 个开始必须**先做像素比对**（同状态截图 + `ImageChops.difference` 返 `None`），
因为第 4 个之后都碰到 `local` 的读写，纯编译通过不能证明行为没变。

## 两条新踩的坑

**① Robolectric 默认 en-US** —— i18n 迁移后，凡是"返回 String 且依赖 Context"的函数，
测试里的中文断言全部会红（`expected:<414 B · 照片>` vs `was:<414 B · Photo>`）。三种修法：
- 期望值从**同一资源**构造：`context.getString(R.string.rrl_photo)`（推荐，`RecycleRowLabelTest` 用这个）
- 测中文措辞的测试加 `@Config(qualifiers = "zh-rCN")`（`TrashConfirmCopyTest` 用这个）
- 措辞类护栏改读 XML 原文（`ScopeScanCopyTest` 先例）

**② `@Suppress` 的生效范围比想象中窄**
- 函数级 `@Suppress("SpreadOperator")` **管不到 lambda 内的表达式**（`DuplicateListScreen` 的 `text = ...let { }` 就踩了）
  ⇒ 要么加在**表达式**上（`@Suppress(...)
val gapText = ...`），要么整个函数重写
- 多个分开的 `@Suppress` 会报 "This annotation is not repeatable" ⇒ 必须合成一个 `@Suppress("A", "B")`
- **`@Suppress` 对 Android Lint 无效**（只对 detekt 有效）⇒ `ComposableParamOrder` 这类 lint 规则必须真修

## 拆分方法论（这轮验证）
- **纯叶子优先级最高**：零锚点改动、零状态写回、`align` 交给调用点传 modifier
- **`internal` 不触发 `ModifierMissing`**：反编译确认 `checkModifiersForVisibility` 默认 `only_public`，
  所以 `private → internal` 不用补 Suppress（这个证据比"照着加"可靠）
- **护栏跟着代码走**：`source("老文件")` 改成读**新文件**，不是把 N 个文件都塞进去
  （塞进去会从"必须有"变成"全都必须有"，必红）

**门禁**：tests 1581 / 0 / 8 + detekt 0 + lint 0 Error。出货 **720 / 0.62.32**。

### r905（2026-11-27 12:4x）—— 空态统一 + 英文单复数 + NAS 明文提示（出货 721）

这轮换性质：**不拆文件，做用户能感知的东西**。

## P1-6 空态统一：14 处候选 → 实改 5 处

| 改的 | 位置 | 说明 |
|---|---|---|
| 大空态 | `NasDeckScreen.kt:765` | 组件级空态，与 EmptyStateView 视觉一致 |
| 子视图空态 | `TopLargeFilesScreen.kt:158` | |
| 标签空态 | `AlbumTagManagementScreen.kt:869` | |
| `EmptyAlbumHint` | `CategorizedAlbumsView.kt:695` | 两个调用点（374/621），布局搬出后该文件约 −80 行 |
| 图集空 | `AlbumCleanupScopePage.kt:414` | 与 `LqEmptyState` 同款 |

**没改的 9 处，各有理由**（别再回头改）：
- `AlbumCleanupScopePage:519`（月份空单行）/ `:584`（区间空内联提示）—— 单行和内联提示套 100dp 圆底是**反向恶化**
- `LqEmptyState` 特征文案（已经贴合）
- 其余带特殊插画/按钮组合的，造型与 EmptyStateView 差太远

**`EmptyStateView` 全程零改动** —— 5 处全部套现有参数就够。**这是判断"统一方向对不对"的标志**：如果需要给共享件加一堆可选参数才能统一，说明那些地方本来就不该统一。

## 英文单复数（P2 `PluralsCandidate` 184 → 0）

25 键 / 33 调用点 / 44 文件。中英两侧都建 plurals：
- 英文：`one` / `other` 两条（`1 photo` / `2 photos`）
- **中文只有 `other` 一条** —— 中文没有单复数形态，加 `one` 是错的

顺手修 `StatisticsScreen:1024`：`pluralStringResource(id, quantity, ...)` 的 quantity 要 `Int`，传了 `Long` 编译不过 ⇒ `count.toInt()`。

## NAS 明文提示（P2 `cleartext + Basic`）

`NasSyncScreen` 的 `ConnectionFields()` 地址框之后加一行：
> 账号与口令在局域网内以明文传输；公用 Wi-Fi 下建议改用 VPN，或只在自建网络中使用。

**为什么不写"请使用 HTTPS"**：App 可能不支持，写了就是承诺不存在的能力（r799 踩过同一个坑）。

## 一条过期记录的教训

`docs/TODO.md` 待拍板 #2「`joinToString(" · ")` 空路径拼出 `a ·  · b`」——**r900 就修好了，但没标掉**。
这轮有人按图索骥去查，白跑一趟。

**规矩**：修完的东西必须立刻从"待办/待拍板"里划掉或标 ✅。**过期的待办比没有待办更害人**，
下一个人会照着它把已经不存在的问题再排查一遍。

**门禁**：tests 1581 / 0 / 8 + detekt 0 + lint 0 Error。出货 **721 / 0.62.33**。

### r906（2026-11-27 13:0x）—— 设备实测三项，两个"待修问题"被证明不存在（出货 722）

**这轮最重要的结论：两个挂了很多轮的"缺陷"，实测后证明前提是错的。**

## P1-5 顶栏触控 40dp —— **销项，前提不成立**

`clickable` 自带 `LocalMinimumInteractiveComponentSize`（48dp）最小触摸扩展：
- 图标**视觉** 40dp，但**实际 touch region 是 46×48dp**
- 五个组合实测（320/720 × 1.0/2.0）：中心点中、间隙点不中、**无死区**
- 相邻 gap 全是 6dp < 8dp 的"中点切分"阈值 ⇒ **点间隙 = 点了旁边那枚**（与 44pt 平台口径一致）

**若真撑到 48dp**：图标组 +32dp ⇒ 日期槽 400→292px ⇒ **1.0 字号下 `2026 Nov` 必被截断**。
拿 23% 可用宽度换 2dp 不存在的触摸增益 —— **净负收益**。

**教训**：`TODO` 里"40dp 低于 48dp 下限"这句话，把**视觉尺寸**当成了**触摸尺寸**。
`Modifier.size(40.dp)` 只约束视觉，触摸由 `clickable` 的最小交互尺寸兜底。以后写这类问题，
必须先 `uiautomator dump` 看 bounds，不能只看 `size(x.dp)`。

## P1-6 回顶热区 —— 四个组合全过

320/1.0 ✅、320/2.0 ✅、720/2.0 ✅；**720/1.0 内容一屏装下、滚不动 = N/A**（不是缺陷）。

## P2 玻璃强度行换行 —— 已修（`SettingsRowEnv.kt`）

实测数字比记录精确得多：
- 值单行需 **514px**，文字框 **512px** ⇒ **差 2px 就换行**
- 第二行是**左对齐不是居中**（原记录"居中"描述不准）
- 修法：标题 `weight(1f, fill=false)` + 两处 `maxLines = 1`

## 三条方法论

1. **实测推翻前提，比修 bug 更有价值**。P1-5 如果照着 TODO 去"修"，会得到一个更差的版本
   （日期被截断）。**任何"低于标准 X"的问题，先测实际值再动手。**
2. **`Modifier.size()` ≠ 触摸区域**。视觉尺寸与可交互尺寸是两回事，Compose 的
   `minimumInteractiveComponentSize` 会兜底。判"触控不达标"必须看 bounds。
3. **差 2px 这种数字只有实测能拿到**。"看起来换行了"和"差 2px 换行"的修法完全不同：
   前者可能要大改布局，后者只要让邻居让出 2px。

**门禁**：tests 1581 / 0 / 8 + detekt 0 + lint 0 Error。出货 **722 / 0.62.34**。

### r907（2026-11-27 13:5x）—— release 包瘦身到 36 MB + 出货脚本双轨（出货 723）

## 体积：57.8 → **36 MB**（−21.8）

**大头根本不在 R8，在 native lib —— 占 APK 的 73%。**拆开看：

| 组成 | 大小 | 说明 |
|---|---|---|
| `lib/x86_64/*` | 23.77 MB | **对真机完全无用**，纯粹是给模拟器留的 |
| `lib/arm64-v8a/*` | 20 MB | 真正会被加载的 |
| 其余（dex/res/assets） | ~14 MB | R8 已经压过 |

**改动**：ABI 拆分到 `buildType` —— `release` 只要 `arm64-v8a`，`debug` 留双 ABI（模拟器要用）。
已核实**没有 `reflect()` / JNI 按 ABI 选分支的代码**，两套 `.so` 字节相同。

## 一个坑：`packaging.useLegacyPackaging` 是伪优化

我一开始按"省 17 MB"打开了它，`assembleDebug` 从 137 → 52 MB，看着很香。
**但它是把体积从"下载时"挪到"安装后"**：
- `false`（默认）：`.so` 在 APK 里**存储不压缩**，装完直接 `mmap`，不占额外空间
- `true`：`.so` 被压缩，APK 小了，**装完照样解压到 `/data`，占用的存储一分没少**，还多付一次解压时间

**本项目的包只有自己装（不是分发）**，所以这笔账净收益为零甚至为负。**已撤销**，
只保留 ABI 拆分（那 21.8 MB 是真省出来的）。

**判据**：看到"APK 变小"先问一句——**它是真少了，还是挪到别处去了？**

## R8 反射面：全绿，不需要补 keep

复核了四类最常被咬的：
| 类型 | 实例 | 结果 |
|---|---|---|
| `Worker` 子类 | JobScheduler / NAS 同步 / OCR 索引（3 个） | ✅ Manifest 里 `bare 类名`直接引着，不会删 |
| Room `_Impl` | `DeckDao_Impl` / `NfcDao_Impl` / `OcrDao_Impl`（5 个） | ✅ 类名被直接引用保留，内部方法/RoomDatabase_Impl 在 GLOBAL 逃逸分析集 |
| ML Kit `Registrar` | `ComponentRegistrar`（5 个） | ✅ 各种 `new-instance` 直接引用 |
| startup `Initializer` | 4 个（含 `androidx.startup`） | ✅ `new-instance` 直接引用 |

**全仓无 Gson / Moshi / kotlinx.serialization / TypeReference** ⇒ JSON 侧不存在反射面。

**方法论**：判断"某类会不会被 R8 删"不能只看 `proguard-rules.pro` 里有没有 keep，
要看它在 **dex 里被谁引用**——`dexdump` 搜 `Class descriptor` + `extends X` / `implements X`，
有直接引用就活。Manifest 里写 bare 类名的（如 `com.tabula.v3.AppInitProvider`）会被 R8 当根，
但**它不是通过字符串反射实例化的**，所以安全。

## 出货脚本：`--release` 双轨

`lq_ship.py` 加 `--release`（默认仍 debug，**不偷偷换口径**）。

⚠️ **release 下要跳过"关注类 registers"审计**：R8 会把类名改成短名，`dexdump` 查不到原名，
返回一串 `-` —— 看起来像"这些类都没了"，**静默失效比崩更危险**。已显式跳过并打印说明。

**门禁**：tests 1581 / 0 / 8 + detekt 0 + lint 0 Error。出货 **723 / 0.62.35**（仍是 debug，口径未切）。

### r908（2026-11-27 15:0x）—— 护栏换血 + 测试基建从 0 到 1（出货 724）

四路并行。这轮做的不是功能，是**把欠账还掉**。

## 静态护栏：22 处从「字符串出现过」换成「结构/不变量」

最典型的一处：`CompletionFreedBytesTest` 那行清零代码在 **12 个分支里逐字重复**，
原断言只要文件里出现过一次就绿 —— **11 个分支没人保护**。
改成不变量：**所有含 `markedCount` 的行必须同时含 `markedBytes`**。

同类还有 `GlassContrastGuardrailTest`（`E9E9EB` 出现 2 次却只判 `contains` ⇒ 改 `expectedCount=2`）、
`CardMetadataOverflowTest`（从「变量名出现过」改成「窗口内同时有 `maxLines` + `Ellipsis`」）。

**22 处全是换更强写法，0 条删除。** 目标是"换成更好的"，不是"变少"。

## instrumentation：从 0 到 1，5 条用例绿

之前 `app/src/androidTest` **根本不存在** ⇒ 牌堆手势、删除端到端只能靠人眼。

现在有了，测的都是**手滑会出事**的行为：
- 左滑下一张 / 右滑上一张 / 首张右滑静默回弹
- 下滑归类 vs 上滑删除**方向互斥**
- 斜滑（dx=200, dy=200）只一个方向胜出
- 短滑（dx=30）不触发任何动作

**5 条全绿，未发现真 bug。**

## 🔴 一条真缺陷：720dp 底部切换器 a11y 塌陷

之前记的是"待验，不是事实"，**现在是事实**：

- 320dp 有 `[~1877-2178]` 的 `卡片/图库` 节点，**720dp 完全没有**
- 不是 dump 抖动（连续两次都无）、不是划走（冷启固定坐标点击能切换）

**根因指向 `DeckScreen.kt:1772`**：`AnimatedVisibility` 在舞台高度 ≤200dp（720dp 竖屏只剩 1–2dp）时
直接 `return@Reaper4` **整条不 compose** —— 底部两枚胶囊的隐藏逻辑因此没有替代路径。

**用户可见影响**：TalkBack 用户在该分辨率下点不到这两个按钮。

## 两条过期记录校正

1. **`is_trashed` 已验**：彻底删除后**确实变 1**。原记录"两次都只关了框"是**查询条件没对上**，不是 App 没删。
   ⚠️ 但「相册删除」是**纯记账软删**，`is_trashed` 仍是 0 —— **那是设计不是缺陷**，两条路径语义不同，别混。
2. **`NasSyncViewModel` 的行数和结构都过时**：实际 **2588** 行（记的 2703），
   而且**原来的"五桶"模型少了一整个桶**——**重复文件 505 行 / 20%**，是全类第二大职责，
   外面还已经有专属页面。**最该先拆的一块一直是漏掉的。**

## 三条方法论

1. **`contains` 型断言的价值 = 它拦住的 bug 数**。一行代码在 12 个分支重复，`contains` 只能证明
   "至少有一处写了"，**证明不了 12 处都写了**。看到重复结构就该换不变量。
2. **"待验"和"已验不存在"要分开记**。`720dp a11y` 挂了两轮"待验"，一验就是真缺陷；
   `is_trashed` 挂了两轮"未验"，一验发现原记录本身就是误判。**挂着不验，两种都会烂。**
3. **adb "掉服务"的真因不是别的 agent 杀进程**，是 **sandbox 在两条命令之间回收子进程**。
   解法：共用预启动的 server（`ADB_SERVER_SOCKET=tcp:127.0.0.1:5041`），别指望 `-P`。

**门禁**：tests 1581 / 0 / 8 + detekt 0 + lint 0 Error。出货 **724 / 0.62.36**。

### r909（2026-11-27 15:4x）—— a11y 真缺陷闭环 + 三写收敛（出货 725）

## 一、720dp a11y：我判断错了，实测把它推翻了

现象：720dp 下牌堆底部「卡片/图库」的 a11y bounds 全塌成 `[0,0][0,0]`。

**我最初的判断**是 `AnimatedVisibility` 在舞台高度 ≤200dp 时整条不 compose。**错了。**

真因：**a11y 根节点的高度取的是 `appBounds` 高度，但位置从 0 起算，漏掉了状态栏那 116px**。
证据是两条对齐的：

| 来源 | 值 |
|---|---|
| `dumpsys window` 的 `mAppBounds` | `[0,116][1080,2229]` |
| `uiautomator dump` 的根节点 | `[0,0][1080,2113]` |

2229 − 116 = 2113，**差值正好是状态栏高度**。而且**系统「设置」也是如此** ⇒
这是这台机器 edge-to-edge + 改 density 时的 a11y 报数缺陷，不是本 App 的布局 bug。

修法是"绕"而不是"治"：宽屏档把胶囊抬出被裁带（`max(24dp, 状态栏高 + 8dp)`），手机档恒 24dp。
实测 720dp `卡片 [462,2081][499,2110]`、320dp 与改前**逐字一致**。

**方法论**：`uiautomator dump` 的 bounds 要拿 `dumpsys window` 的 `mAppBounds` 对一遍。
两者不等，说明是**坐标系/裁剪**问题，不是布局问题——查布局永远查不出来。

## 二、Step 0 三写收敛：从 66 个写点收到 3 个函数

上轮估的是 31 个写点，**实际 66 个**。分四类：

| 类 | 数量 | 处理 |
|---|---|---|
| A 只改 `state`（状态机流转） | 24 处 | 走 `updateState` |
| B 三写同变（新清单落地） | 10 组 | 走 `updateBacklog` |
| C 只改中间态 | 10 处 | **保留原样**（硬塞进 `updateBacklog` 会逼着写多余的值） |
| D 四写 | 6 组 | 走 `updateBacklog` + count |

**C 类是陷阱**：收敛不是"把所有赋值塞进一个函数"，是"把**语义相同**的赋值塞进同一个函数"。

## 三、顺手查出两处真 bug（未修）

| 位置 | 问题 |
|---|---|
| `quarantineNasDirect` | 改 `state`/`stickyBacklog` 并 `cache.removeNasOnly`，**但不碰 `proposed`** ⇒ 隔离完后 NAS 独有清单里那一项还在 |
| `applyPartialClean` | 只摘 `proposed`，**`stickyBacklog` 没同步** ⇒ 图库四瓦片计数与实际不符 |

共同点：**只写了三件套里的一两件**。Step 0 只标出来没修（纯重构不混行为改动），已进 TODO 待修清单。

## 四、示例日期：预览不是 WYSIWYG

个性化页示例写的是 `Jan 2026`（月在前），真实顶栏是 `2026 Nov`（年在前后）——**词序相反**。
改成调 `LqDateFormat.monthYear(PREVIEW_MILLIS)`，固定时间戳取 **2026-01-15 12:00 UTC**
（跨 UTC-12 到 UTC+14 全域都还在 1 月，示例不能今天 `Nov` 明天 `Dec`）。
设置页 `日期 (Jan 2026)` 同款，一并改成 `%1$s` 参数。

## 五、detekt baseline 的又一次印证

`NasDeckScreen.kt` 里唯一的类是 `NasDeckClassifyArgs` 而文件名是 `NasDeckScreen`，
`MatchingDeclarationName` 一直被 baseline 压着。本轮改行号 → 翻出来报错。
按规则**真修**（把 data class 挪成独立文件，全限定名同包不变），**不重建 baseline**。

**门禁**：tests 1581 / 0 / 8 + detekt 0 + lint 0 Error + **0 warning**。出货 **725 / 0.62.37**。

### r910（2026-11-27 16:2x）—— 两处真 bug + 一条死路 + 三条口径纠正（出货 726）

## 一、修的两处三写不同步

| 位置 | 病因 | 后果 |
|---|---|---|
| `quarantineNasDirect` | 收尾时没从 `proposed` 摘 | `currentBacklog` 第一优先级读 `proposed` ⇒ **NAS 独有清单里那一项还在**，点进去必然报"找不到"。重启后缓存已删又消失 ⇒ 表现为"时好时坏" |
| `applyPartialClean` | 只摘 `proposed` | **`stickyBacklog` 没同步** ⇒ 图库四瓦片计数停在取消前 |

**共同点**：都是"只写了三件套里的一两件"。**Step 0 的价值就在这**——它没修 bug，但它把"该同步哪些载体"变成了一条可检查的规则，于是这两个漏写才浮出来。

## 二、小组件指引是条死路（用户走不通）

指引文案让用户「搜索或滚动找到 **Tabula**」，但 `AndroidManifest.xml:89` 是
`android:label="@string/widget_name"` = **「两清 待整理」/「Cull — To Sort」**。

⇒ **中英文用户按指引都搜不到自己的小组件。**

改法：8 条文案改 `%1$s` + 调用点传 `R.string.widget_name`。**以后改名也不会再漂**——
这类"文案里写死另一个资源的值"的写法本身就是隐患。

## 三、三条口径纠正（这轮挖到的信息比改动值钱）

### 1. 「i18n 剩 392 处」是错的口径 —— 真债只有 89 处

按性质分五类：

| 类 | 处数 | 是什么 |
|---|---|---|
| **D 不该迁** | **198** | `contains`/`startsWith` 判据、NAS 服务端路径 |
| **E 开发者消息** | **105** | `error()` / `require()` / `Log.w` |
| A/B 可迁 | **89** | 真 UI 文案 |

**把 392 当待迁量，会让每一轮都为 303 处不存在的债做计划。**
建议审计脚本加 `docs/i18n-locked.txt` 白名单，输出「可迁余量 = 89」。

**D 类三个定时炸弹**（迁了必静默出错）：`SystemTrashCheck` 的 `"照片"/"视频"` 兼作分支判据、
`NasReceiptPolicy` 的 `startsWith("已撤销")`、`NasPreferences` 的 NAS 服务端路径。

### 2. 品牌名是**三个**并存，不是两个

`Cull` 22 处 / `Tabula` 16 处 / `LiangQing` 2 处，中文侧还有 **13 处 Tabula**。
搜索、应用商店、桌面图标三个地方读到的可能都不一样。

### 3. cleartext 提示 r905 已经做了（复核确认，销项）

## 四、720dp a11y 同类模式普查（只出方案，未实施）

5 处 `FilterDock` 确实是同一模式，720dp 会整块塌（离屏底 64dp < 状态栏 77dp）。

**但有个更麻烦的发现**：4/5 的浮层处在**已经 `statusBarsPadding()` 的子树里** ⇒
`WindowInsets.statusBars` 已被 consume 成 0 ⇒ **现有那个 API 在这些页面上会静默失效**。
方案得换成 CompositionLocal 一次性注入。**更危险的还有 3 类**（`BatchActionBar` /
`SwipeableViewerOverlay` / `DuplicateListScreen`），比已知的 5 处更贴屏底。

已写 `tools/lq_a11y_dock_audit.py` 供下次普查。

**门禁**：tests **1591** / 0 / 8 + detekt 0 + lint 0 Error。出货 **726 / 0.62.38**。

### r911（2026-11-27 17:0x）—— state 残留 + 品牌收敛 + 底部 dock 推广（出货 727）

## 一、修的真 bug：批量取消后状态卡死

用户取消批量隔离后，`state` 停在 `Scanning(CLEANUP)`，而 `cleanBacklog` 入口有这个闸：

```kotlin
if (state is SyncUiState.Scanning) { reject(SCANNING); return }
```

⇒ **用户取消之后，再点「批量隔离」会被当成「正在扫描」拒掉**，要等下一轮扫描或重启才恢复。
`awaitScanSettled()` 也会一直挂着等。

修法是取消路径也落到一个明确的终态，不是简单设 `Idle`（那会丢掉"之前是 Planned 还是 Executed"）。

## 二、**我上一轮报错了一个 bug**

上一轮我说「`quarantineNasDirect` 不重置 `bodyPhase`，导致批量进度写进单份搬家进度条」。

**`bodyPhase` 这个标识符在全仓 0 命中** —— 是我凭印象写的，根本没这个字段。

实际观察到的是：`disposeFromDeck` 对单份搬家会调 `cleanBacklog(setOf(item.key))`，
**于是走了批量的进度条**。那是**有意复用**（同一套进度-取消-部分摘除骨架），不是 bug。

**教训**：报"某字段没重置"之前先 `grep` 那个字段名。凭记忆写标识符，等于让下游去追一个不存在的东西。

## 三、品牌名：三个并存 → 两个

| 名字 | 原处数 | 处理 |
|---|---|---|
| `Cull`（英文） | 22 | 保留（r873 已拍板） |
| `Tabula`（英文） | 16 | → `Cull` |
| `Tabula`（中文侧） | 13 | → `两清` |
| `LiangQing` | 2 | → `Cull` / `%1$s` |

**最硬的一条**：小组件 layout 里 `android:text="Tabula"` —— 那是**用户直接看得见的文字**，
改成 `@string/app_name`。

**保留不动的**：`"基于开源项目 Tabula V3 衍生"` 这类上游归属（改成品牌名反而是错的）。

## 四、底部 dock 推广到 5 处 —— 踩到一个真坑

5 处 `FilterDock` 和牌堆切换器同构，720dp 会整块塌。但——

**4/5 的浮层处在已经 `statusBarsPadding()` 的子树里**。Compose 的 inset 会被 consume，
子树里读 `WindowInsets.statusBars` **恒为 0** ⇒ 宽屏抬升公式退化成 `max(24, 0+8) = 24`，
**一行不动、编译也不报错**。

试过两条路：
1. **CompositionLocal 从根注入** → detekt 的 `CompositionLocalCreation` 拦，且**成员级/文件级 `@Suppress` 都不认**
2. **`ViewCompat.getRootWindowInsets(view)`** → 读的是**窗口**的 insets，**不经过 Compose 的消费链**，任何子树深度都拿到真值 ✅

选了 2。**不需要新建 CompositionLocal，也不需要 `MainActivity` 注入，5 个调用点零胶水。**

**每处还必须同步改配套 `contentPadding`**，否则胶囊抬上去会压住最后一行——不做就是新 bug。

## 五、顺带修了一个"半个修复"

`NasDeckScreen` 的 `deckToggleClearance()` 原来也在消费子树里读到 0 ⇒ 宽屏让位恒 92dp，
而胶囊已经抬到 85.3dp ⇒ **胶囊会压住「N 张待整理」**。

这说明**上一轮那个 a11y 修复只修了牌堆、没修配套的让位** —— 是半个修复。

## 六、i18n 口径工具

新增 `docs/i18n-locked.txt`（27 文件 / 301 处锁定白名单）+ `lq_i18n_baseline.py` 输出 `migratable`，
带**双向漂移检测**（白名单写多了或代码真变了都 exit 1）。

**门禁**：tests **1599** / 0 / 8 + detekt 0 + lint 0 Error。出货 **727 / 0.62.39**。
**设备实测**：720dp 牌堆 `卡片 [462,2081][499,2110]` / `图库 [582,2081][619,2110]` 正常。

## 🗂 历史与明细

- **`docs/AUDIT-2026-11-25.md`**：**全面审查 + 接手清单**（P0 未验 bug / P1 结构性能 / P2 交互无障碍 / P3 功能增强 / 外部开源借鉴表 / 已拍板不做）。**要开新活先看它。**
- **`docs/HANDOFF-存档-2026-11-25-r824.md`**：本次整理前的**完整原文**（7556 行，含 r759–r824 每轮明细、更早的 r5xx–r7xx 历史、旧快照）。**查"某轮为什么这么改"去这里 `grep`。**
- `docs/GLASS-EDGE-CHECKLIST.md`：玻璃收边清单（含每项的实测数据与判定）。
- `docs/archive/COMPOSE-PERF-AUDIT-2026-11-24.md`：Compose 性能静态审计（§五 = 集合不可变清单的来源；**r771 已全部落地**，已归档）。
- `docs/COMPOSE-METRICS-HOWTO.md`：怎么量重组/跳过。
- `docs/SHARED-COMPONENTS-AUDIT.md`：共享组件收口台账（含"判定不做"的理由）。
- 更早的存档：`docs/HANDOFF-存档-2026-11-07/09/11/15.md`。
