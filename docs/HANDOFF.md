# 两清（LiangQing）交接文档

> 最后更新：2026-11-06 · 当前提交 r236（已出货）· 最新包 `两清-r236-查看器底栏分享不再加高-0.53.62.apk`（**r236 是 r231 分享的布局勘误**）
> ⚠️ **换手先读这三行**：
> ① **✅ 拦了七轮的"没有设备证据"已经解除**：模拟器在 r236 会话内恢复（**根因是它根本没在跑，不是 adb 或镜像坏**；
>    恢复命令与已排除项写在 §0.2 G1），已装 **210 / 0.53.62**，测试数据没丢。
>    但**媒体库现在几乎空了**（牌堆只剩 1 张 414 B 探针），宫格/日历/重复清单类验证要先重造素材；**mock NAS 也没在跑**，NAS 类验证要先起 `tools/mock-nas/server.mjs`。
>    r226–r236 欠的目视账全在 G9–G14，一栏一栏写着该看什么；核过之前任何"已修好"都不许写。
> ② **下一件事按顺序是**（前两件本次已做完）：~~修模拟器~~ ✅ → ~~装机 210~~ ✅ → **按 G14 用截图核查看器底栏**（用户报的那条，现在有条件验了）
>    → 需要数据的先播种（§3 的 push + `scan_file` 法）→ G12⑤「核对 MediaStore 时长列有没有值」（这条能一票否决 r234）→ 其余 G9–G13 逐条。
> ③ **本轮（r236）是对 r231 的勘误**：分享当初做成了"多加一行"，压住照片下缘；现在改成与信息胶囊同一行的一枚胶囊。
>    留档的意义在于：**往浮在画面上的底栏加东西，先算这一栏还能长多高**（画面框只有容器高 90%，上下各剩约 23dp）。
> ✅ **r222–r225 月份 Tab 三级下钻（用户 2026-11-06 拍板开工，已全部收官）**：第 1 轮数据层（`TimePeriod` 统一日区间+同月合并+序列化；`CleanupScope.periods` 多段并集；`cleanup_periods` 持久化，+8 单测）→ 第 2 轮三级下钻 UI（`MonthDrilldownPicker`：年横条+12 柱分布 / 月 4×3 沉浸封面网格点选多选 / 日热力日历点日拆段·长按拖选，G1 chips 单删、G3 一次聚合+Coil 降采样、固定区精简、启动恢复实测「两 chips+127 张」重开还在）→ 第 3 轮端到端（进牌堆虚拟图集 / chip 单删 / 清空回归）→ r225 死链拆除（`startMonthCleanup` 整函数 + `selectedCleanupMonth`/`isMonthCleanupMode` 全部响应分支，DeckScreen **2224→2102 行**，退役后端到端复验零回归）。
> ⚠️ **未完成项已集中到 §0.2（换手先读）**：**G 组 = r226/r227/r228 欠的设备证据（模拟器已完全起不来，先修它）**、等拍板 3 项（A1–A3，A4 横屏已定案锁竖屏）、等真机 4 项（B1–B4，含补装 202）、模拟器可验 2 项（C1–C2）、可选死链清理 3 组（D1–D3）、交接自检 5 分钟（F）。
> ✅ **r214–r220**：「NAS·隔离区 2125」现象族终版定案——**非 bug**（回收站 StaggeredGrid 瀑布流竖图设计行为 + 2023 年界面截图素材，2125=截图像素），专项关闭；全面健康巡检通过（crash 0 / mock 活 / 三次冷启动无叠影 / 无结构债）。终态索引见 §8。
> ✅ **r213–r218 叠影现象族定案（docs only）**：「NAS·隔离区 2125」不是幽灵数据——最终定案=**回收站 StaggeredGrid 瀑布流里 w1.png（2023 年真机隔离区界面截图素材，2125=截图像素）的正常竖图瓦片**（aspectRatio 钳 0.5）。r210/r212/r213/r215 的「未定位/三源不一致/查看器打开」结论已逐版勘误，App 隔离数据链全程自洽、零 bug。**教训：界面截图素材与实机 UI 1:1 混淆→先 pull 文件看内容；dump 与截图矛盾时两者都不可单独采信；UI 观感异常先读布局模型代码**。探针图已清（s 系列 10 条 + 根目录 23 条），仅剩回收站引用的 w1.png 不动。
> ✅ **r211 收官（代码结构轮）**：r207 保留警告里唯一真隐患销掉——`AlbumUsageTracker` 的 `optString(name, null)` 类型撒谎（运行时行为其实对）改 `ifEmpty { null }` 严格等价，保留警告清单降为 14 处（余全为有意行为）；挂账考古 r187 死弹窗 r199 已清（现存 showHideConfirm 是活代码）。GATE 736/0/0/8、aapt2 196/0.53.48。
> ✅ **r210 收官（UI 统一轮）**：mock NAS 数据（NAS 独有 228 项）解锁五项历史待验——r196 Live 角标与实况筛选「103/228」✓、r173/r174 多选底栏浮层深色 ✓、r195 NAS 段头 ✓；r190 分组 chip 藏横滑第二屏（发现性问题待拍板）；修正 r195 时代失实文案。GATE 736/0/0/8、aapt2 195/0.53.47。
> ✅ **r201 收官**：开 App 冷启动自动扫本机全库 + NAS 自动扫限 WiFi；「实况」「屏幕录制」不再置灰、可点且扫完自动回填。四项口径由用户拍板，见 §13 顶部与 spec 201。
> ✅ **r202 收官**：查看器上滑删除 / 下滑归类补上跟手 + 飞出淡出过渡，提示条按当前页能力统一（手机独有清单不再没有提示），归类弹窗淡入。四项口径由用户拍板，见 §13 顶部与 spec 202。
> ✅ **真机 21:50 补装 188、22:45 按装机新规主动补装 189 / 0.53.41**（`dumpsys package` 核对）；21:56 用户授权代测 r201 浅色主题（chip 可点、29044 项重扫 590ms）。r202 由 agent 在**模拟器**深浅各验一遍（真机当时前台是小红书，按 §9.2 停手没点）。装前 187 / 0.53.39（旧文档「仍是 186」为漂移）。r175–r200 那批历史待验项仍按 §8 表过。
> 仓库根目录：`C:\Users\Xingcong\Documents\Qoder\2026-10-29\79e8bb2c`
> 分支：`master` · 版本：`versionCode = 210`，`versionName = "0.53.62-liangqing"`（**包内实测**，见第 3.1 节）
> 单测基线：**776 tests / 0 failures / 8 skipped** · 规格文档已追加到 **第 236 条**
> 真机：**已装 189 / 0.53.41-liangqing**（⚠️ 落后 10 个版本：r201–r225 的 190–199 全部待重连后按装机新规补装）。模拟器 `emulator-5554` 装 199、mock NAS 8645 在跑（3 个 node 进程）、主题深色、WiFi 开。

---

## 0. 一句话说明

**两清**是一个纯个人使用、不商用的 Android 相册整理 App：在本机滑动整理照片/视频，
并把"删除"双向镜像到家里极空间 NAS（WebDAV），另有隔离区可逐项放回。

包名 `com.liangqing.photos`，代码基底来自 TabulaV3（保留 `com.tabula.v3` 包）。
Kotlin + Jetpack Compose + Room + Coil，`minSdk 31` / `targetSdk 36`。

**用户是唯一用户 + 唯一验收人**，不做产品化、不上架。他对视觉一致性要求极高，会逐页挑差异。

### 0.1 换手速览（新 agent 第一个 10 分钟）

**现在在哪**：r236 已出货（`versionCode 210 / 0.53.62-liangqing`，HEAD `f707a1e`），工作区干净（仅惯例未入库的 `.workbuddy/memory/*`）。
**用户拍板的五项 ①分享 ②撤销 ④重复清单 ⑥时长筛 ⑪字号自适应 全部落地（r231–r235），r236 修掉 r231 的一处布局回归。**
版本 203→**210**，单测基线 748→**776**（+28），dex 最高 232→**239**（DeckScreen，**距 250 只剩 11**）。
未做且已挂账的三件：**②撤销的隔离区那半**（不可逆 WebDAV DELETE 要改成"确认 + 延迟提交 + 离开页面必须提交"，任务 #74）、
**牌堆大图 `ViewerOverlay` 的分享**（照片/视频两种落位要一起定）、**查看器里视频的分享**（r236 起视频页底栏不给，走多选批量条）。
**r231–r236 六轮摘要（细节在 spec 231–236，别再从这里复述）**：
- **r231 分享**：全仓原本 0 个 `ACTION_SEND`。`ShareIntents` + 四处查看器 + 两处多选批量条；NAS 远端项有意不给（要先落本地缓存）。
- **r232 撤销**：四个软删入口共用一条 `restoreSoftDeleted`（软删是同步纯记账 ⇒ 撤销做**反向操作**，不是牌堆那种延迟提交）。隔离区那半（不可逆）仍未做。
- **r233 重复清单**：复用 `SimilarGroupDetector`；**纠正了两个错前提** —— `media_feature` 表里没有 dHash（在 `ImageHashCache`，懒算、无进度回调）；那引擎是"相似"不是"重复"（汉明 ≤14 含连拍）⇒ **一键清理只切"字节数与分辨率全等"那一刀**。
- **r234 时长筛**：`ImageFile.durationMillis`（**两条视频查询路径都补列**，只补一条会留下静默缺口）+ `DurationBucket` 四档；null 不参与任何档位；四份清单页有意不给这枚 chip。
- **r235 字号档**：只有固定高度容器会被字号撑坏 —— 算下来只有日历日格真的紧，紧凑档就只挂那一处（>1.15× 省掉「张」字），并把它写成不变量测试。
- **r236 勘误 r231**：分享当时"多加了一行"压住照片下缘（底栏层数 2→3，而画面框只有容器高 90%）；改成与信息胶囊**同一行**的一枚胶囊，只加宽不加高。视频页底栏归播放控制栏 ⇒ 不给分享。
**r230（方案 A＋S1）日历格**：格高 56→58、封面 36→30、张数改成格子底部独立一行（原来默认字号下间隙只有 0.1dp、1.3× 压进封面 4.3dp ⇒ 必须改结构）；选中加 2dp 描边 + 实心日期胶囊（浅色下原选中底色比**任何**有照片的未选中格都浅，语义反了）。
**r226 做了用户一次报的六项整理范围打磨**（NAS 说明换行 / 月份 Tab 改名「时间」/ 类型可折叠 / 滑动区页边距对齐 24dp / 选月卡顿三处开销削减 / chips 收成一行横滑 / 日历日期与张数形态区分）。
单测全量基线 **776 / 0 / 8**；规格文档到 **第 236 条**；全 App 无函数寄存器超 250（**DeckScreen 239** / 222 / 215 —— r233 加参数与两处透传把 232 抬到 239，**距 250 只剩 11，再往 DeckScreen 加参数前先看这个数**）。
**r229 把回收站右上角的「关于删除」入口整个下线** —— 那段文案说"不会经过系统相册最近删除"，与**同一个屏**的清空/删除对话框正面相反（真链路是 `pendingTrashChoice` → `commitTrashDelete(..., SYSTEM)`）。
**r228 按用户拍板的方案①锁定竖屏**（Manifest 一行；横屏看视频那条运行时通路刻意保住，`configChanges` 保留）。
**r227 把图集/时间/NAS 三段的筛选统一成一条「筛选 ⚙」折叠条**（以前三种形态：图集与 NAS 两排 chip 全展开、时间是两条折叠条），并给分段控件的图集/时间补上图标。**横屏只做了摸底**：Manifest 无 `screenOrientation`、全仓只有 3 个文件知道横屏，撞车点已定位（§0.2 A4）。**A4 已由 r228 定案落地：锁竖屏。**
✅ **模拟器已恢复**（r236 会话内，根因与恢复命令见 §0.2 G1），已装 210/0.53.62；⚠️ 但媒体库被清空到只剩 1 张探针、mock NAS 未运行 —— 目视前先补这两样。
**真机仍停在 189/0.53.41，落后 21 个版本**（r201–r236 全部没装过）。

⚠️ **换手第一件事**：读 **§0.2 未完成项总表**（G1 修模拟器 → G9–G14 逐条目视 → **G12⑤ 真机核对 MediaStore 时长列**，这条能一票否决 r234）。
**没有半成品、没有进行中的重构**——代码全部落库、门禁全过，剩下的全是「等目视」「等拍板」「等真机」「可选死代码清理」。

### 0.2 未完成项总表（交接重点，2026-11-06 核对）

#### A. 等用户拍板（阻塞项，不要代选）

| # | 事项 | 需要用户定什么 | 现状 |
|---|---|---|---|
| **A1** | **r190 四清单「分组」chip 发现性** | chip 藏在筛选行 `Row+horizontalScroll` 的**第二屏**（第一屏只有 类型/大小/时间/排序）。选项：① 挪到第一屏（挤掉一项）② 换成两行流动布局 FlowRow ③ 收进「更多」菜单 ④ 保持不动 | 功能正常、r210 实测可见可点，只是**发现性弱**。属视觉细节，按项目惯例必须用户拍板（§10 第 8 条） |
| **A2** | **分组 1970 边缘**（历史待拍板） | 坏元数据文件（`dateModified≈0`，真实世界≈无元数据文件）在「按天」分组下显示「1970-01-21」组标题。三选一：显示「未知时间」/ 钳到当前日期 / **照实显示（现行为）** | 概率极低，从 r188 挂到现在没动。改一行 `GalleryGrouping.labelOf` 即可，但要用户选语义 |
| **A3** | **牌堆混排观感 + 卡顺序 A/B/C 归属**（历史待拍板） | r159 时代挂账：混排观感是否要调、卡顺序归属哪套方案 | 一直没回话；不影响功能，可长期搁置 |
| ~~A4~~ | ~~横屏怎么救~~ | ✅ **已定案并落地（r228 方案①锁竖屏）**：`.MainActivity` 加 `android:screenOrientation="portrait"`；查看器的 `LandscapeFullscreenEffect` 靠运行时 `requestedOrientation` 覆盖清单初值，横屏看视频不受影响，`configChanges` 保留。产物级证据：`aapt2 dump xmltree` 读到 `screenOrientation=1`。剩「转手机不跟转」「视频全屏仍能横屏」两条真机目视（G7） |

> 已拍板无需再问的：U6 归类勾标 ✅r160 / 系统相册区 ❌不做 / NAS 备份提示 ❌不做 / 增量同步 ❌不做 / 镜像删除红线不碰 / 手机独有等三清单不做查看器手势（远端管线）。

#### B. 等真机（设备当前不在线；重连后按「装机新规」主动 `install -r`）

| # | 事项 |
|---|---|
| **B1** | **补装 199 / 0.53.51**（真机现停 189/0.53.41，落后 r201–r225 共 10 个版本）。装完 `dumpsys package` 核对，只 install 不点 UI |
| **B2** | **r222 三级下钻真机目视**（最重要的一项）：① 年行 12 根柱分布是否一眼看懂 ② 月沉浸网格封面加载（**模拟器探针素材大量坏图，真机真实照片才能验封面**）③ **长按拖选日段的人手手感**（adb 注入起点恒偏一格，只有真人能验）④ 切年/切月是否跟手不卡 ⑤ 重开 App 是否恢复上次选择 |
| **B3** | 其余历史待验项（§8 表逐条，**按价值排序**）：r202 手机独有清单绿/蓝拖动提示条与查看器飞出动画手感 → r201 真机深色主题 + 关 WiFi 时 NAS 自动扫不发请求的 A/B → r200 后台扫描开关/通知/断点卡片 → r196 NAS 侧实况识别（30k 规模）→ r195 整理范围 NAS 段「扫描 NAS」、牌堆视频「全屏」按钮 → r194 601 视频/17 图集观感与首屏张数跳变、系统相册页 → r173/r174 多选底栏浅色、复制/移动到图集 → r163 拖动排序/标签列表尾行圆角 → r162 夜间冷启动白闪 → r170 逐项放行/412 重试 → r150 下拉刷新观感 → r147 回收站清空弹窗折叠分支 |
| **B4** | r145「整理范围实际入口」需用户演示（长期悬案，spec 107 时代起） |

#### C. 模拟器可验（无需真机，随时可做）

| # | 事项 | 做法 |
|---|---|---|
| **C1** | **r222 浅色主题月 Tab 截图** | r224 切主题时机不对落到了牌堆页。做法：先切浅色 → **冷启动** → 再进整理范围→月份 Tab 截图（组件全主题参数化，预期无问题） |
| **C2** | **r222 长按拖选拆段的模拟器复现** | adb 注入起点偏一格（工具时序），**不算 bug**。若要做，用设备端 `input motionevent DOWN` + 停顿 0.8s + 多次 MOVE 分步注入；验不出就等 B2 真机 |

#### D. 代码遗留（可选清理，不阻塞任何功能）

| # | 死链 | 位置 | 建议 |
|---|---|---|---|
| **D1** | **月份旧 UI 死链一整组**：`MonthInfo` data class + `buildMonthInfos()` + `MonthCleanupItem()` composable + `MonthInfoBuilderTest`（4 条单测）| `AlbumCleanupScopePage.kt:119/150/1416`、`MonthInfoBuilderTest.kt`、`DeckScreen.kt:78`（残留 import） | **只剩定义、零调用点**（r222 换 UI 后整条退役）。删了净减约 200 行 + 4 条单测。风险：极低（纯删除），但**先 `git log -S` 考古确认无用**再删 |
| **D2** | `MonthCalendarCard`（r204 月历卡）| `CalendarRangePicker.kt:64` | 只剩定义、零调用点（r222 用 MonthDrilldownPicker 取代）。连带的私有 `YearMonthPicker`/`CalendarDayCell`/`dayAt` 一并清。同理先考古 |
| **D3** | r207 保留的 14 条编译警告 | 见 spec 207 清单 | 全为**有意保留**的行为风险类（Room 破坏性迁移/EXIF 旧 API/BitmapFactory 字段），**不要当噪音清** |

#### E. 环境/卫生

- 模拟器 `media_features.db` 的 `scan_meta` 缓存可清（`run-as com.liangqing.photos sqlite3 databases/media_features.db`），用于复现冷启动自动扫描。
- MediaStore 根目录仅剩 `w1.png`（**回收站第 4 项引用中，不要删**）；`s/z1/nas1/v1` 等历史探针图已在 r213/r215 清完。
- mock NAS 三个 node 进程常驻（`tools/mock-nas/server.mjs`，端口 8645）；**连真 NAS 一律只读**。

#### G. r226 欠账（**换手先做这一组**：代码已落库，缺的全是设备侧证据）

| # | 事项 | 现状 / 做法 |
|---|---|---|
| ~~**G1**~~ ✅ **r236 会话内已修（2026-11-06 17:39）** | **模拟器不是坏了，是根本没在跑。** 实测：`tasklist` 里 **0 个 qemu / emulator 进程**、`adb devices` 空列表 —— 上一轮把它杀掉后再没起来过，所以"列不到设备"从来不是 adb 的问题（此前所有 reconnect / kill-server / 轮询 boot_completed 都在查错方向）。 **恢复命令（照抄即可，约 60 秒 boot 完成）**：`"C:/Users/Xingcong/AppData/Local/Android/Sdk/emulator/emulator.exe" -avd tdashcam_phone -no-snapshot-load -no-boot-anim -no-audio -no-window -verbose`（后台跑，日志重定向出来看）。起来后 `sys.boot_completed=1`、`emulator-5554 device`。 **已排除**：WHPX 正常（`-accel-check` 报 10.0.26300 installed and usable）、C 盘剩 178G、系统镜像 android-36 google_apis x86_64 在位、启动日志无 error 行且顺利进 "Starting QEMU main loop"。 **残留疑点（下次再遇到"起不来"先查这个）**：AVD 目录里 `hardware-qemu.ini.lock/pid` 与 `multiinstance.lock` 会留下已死进程的 pid（本次是 69720），本次带 `-verbose` 重启没受影响，但它仍是最可疑的秒退原因。 **恢复后的现场**：已装 **210 / 0.53.62**（原 199），`cleanup_periods`、NAS prefs 等测试数据**没丢**（没 wipe）。⚠️ 但**媒体库现在几乎是空的**（牌堆只有 1 张 Pictures · 414 B 探针、"0 张待整理"）—— 要验宫格/日历/重复清单这类需要数据的项目，得先按 §3 的播种法重造素材；另外 **mock NAS（8645）没在跑**（`netstat` 0 命中），NAS 相关验证要先 `node tools/mock-nas/server.mjs`。 | **G2** | **r226 六项目视（深浅各一遍）** | ①NAS 段说明变两行（主句 +「（只读，不动任何文件）」）②分段控件显示「时间」而非「月份」③类型折叠条收起/展开，且收起时条上回写当前类型（如「筛选 ⚙ 类型：实况 ▼」）④时间 Tab 滑动区左右各 24dp，与上方固定区齐平（以前贴屏幕边）⑥chips 收成一行横滑（多选 3 段以上才看得出效果）⑦日历里日期（白字粗体 + 深色胶囊）与张数（accent 胶囊带「张」）不再混淆 |
| **G3** | **选月卡顿的前后对比数字** | 三处开销已削减（spans 提出内层循环 / `daysInMonth` 换 `java.time` / 非图集 Tab 不再派生 album 统计），**但一个数字都没测**。做法：`adb shell dumpsys gfxinfo com.liangqing.photos reset` → 连续点 5 个月 → 再 dump 读 `Janky frames` 与 90/95th percentile；与 199 包同路径对比。没有这组数字，"卡顿修好了"不许写进任何文档 |
| **G4** | `DeckScreen` 两个 pool 仍在主线程全库筛选 | `cleanupPool`（DeckScreen:288）与 `deckPool` 每次 `cleanupScope` 变化各算一次 —— 面板开着时每点一个月就是两次全库筛选。改异步 `produceState` 会引入「面板张数与进牌堆不同源」的中间态风险（这条同源是 r204 定的硬规矩），**留专项**，先拿到 G3 的数字再决定动不动 |
| ~~G5~~ | ~~类型折叠条是否并成一条~~ | ✅ **r227 已并**：三个 Tab 现在都是**同一条**「筛选 ⚙」，展开后内部才是「时间」组 + 「类型」组；顺带把图集/NAS 原来全展开的两排 chip 也收进同一条（用户要求「三段统一」） |
| **G6** | **r227 三项设备目视**（与 G1–G3 一起做） | ①三个 Tab 固定区现在各只有**一条**折叠条，收起时条上回写生效筛选（「筛选 ⚙ 时间：今天 · 类型：实况 ▼」；时间 Tab 多段时「时间：2 段」）②分段控件四段都有图标（Public / Image / DateRange / Cloud）③时间 Tab 里点「今天/往年今日/随机一天」要**清掉已选的段**（`cleanup_periods` 写 null）且 chip 选中态与「开始整理 · N 张」跟着变 |
| **G14** | **r236 查看器底栏目视（用户报的回归）** | ① 相册详情 / 系统相册查看器：底部**只有一行胶囊**（详情 + 分享并排），照片下缘不再被盖住 ② 回收站查看器：还原/彻底删除一行 + 下面一行胶囊，共两层（不是三层） ③ 浅色模式下那枚蓝色图标 + 白字在亮照片上读得清 ④ **视频页没有分享胶囊是有意为之**（底部位置归播放控制栏），视频分享请用多选批量条 —— 别当漏做报上来。⚠️ 本轮是按高度算术修的（画面框只有容器高 90%，多一行必压照片），**如果他说的其实是别的表现**（两枚胶囊挤重叠/偏左/被键盘挡），需要一张截图才能定位 |
| **G13** | **r235 字号自适应的实测** | 系统字号调到最大档，逐页看整理范围·时间（年/月/日三层）+ 宫格角标 + 批量条。重点：**日格在 1.3× 下数字与封面之间是否仍留有间隙**（这是本轮唯一有算术保证、却没被眼睛确认过的点）。另确认月格在放大字号下两行文字没有和「11月」标签相撞（算术说装了得下，需目视背书）。若他觉得"省掉张字"不对，备选方案（保留单位、把行高固定并把数字降一档）在 spec 235 末尾，改一行即可 |
| **G12** | **r234 时长筛的五项目视** | ① 相册详情页筛选行出现「时长」chip，选「5 分钟以上」能筛出长视频且**结果里没有照片** ② 系统相册页同样 ③ 四份清单页**没有**这枚 chip（有意） ④ 只设时长时顶栏「筛选」要回显生效条件 ⑤ **真机核对 MediaStore 那列到底有没有值** —— 若整库都是 null，这功能等于没上；这是本轮唯一能一票否决的检查 |
| **G11** | **r233 重复清单的六项目视** | ① 牌堆顶栏「选择图集」旁边那枚新入口点进去出列表 ② **第一次"正在比对全库…"到底多久** —— 要拿到秒数；引擎懒算 dHash 且没有进度回调，大库上可能明显，文档与界面都不许写"很快" ③ 一键清理确认框里的组数/项数/预计释放与实际删除一致 ④ 删完回收站看得到、撤销条能收回 ⑤ 牌堆「相似推荐」不再端出刚删掉的组（`invalidateSimilarGroupCache` 那条）⑥ 浅/深各一遍。**另：你这库到底有几组重复，至今没测出来**（设备不可用），阈值默认档与"是否值得放首页入口"都要等这个数 |
| **G10** | **r232 撤销的四项目视** | ① 相册页多选删 3 项 → 底栏出现「已移入回收站 3 项 · 撤销」，点撤销后**照片回到相册**且 `recycle_bin.json` 里**不留记录**（这一步只有设备能证明按 key 摘除真的生效了）② 查看器上滑删除同样出现这枚条 ③ 撤销后再删一次不出现双份 ④ 回收站「还原」与改动前行为一致，特别是老遗留「文件已不在手机上」那条只从回收站移除、不放回。另：隔离区批删的撤销**本轮有意没做**（不可逆动作，得做成延迟提交），别当漏做报回来 |
| **G9** | **r231 分享的四项目视** | ① 四处查看器各出现一枚「分享」，点开是系统选择器且**对方能看到画面** ② **多选 2 张以上**分享到微信或系统信息，核对**收到的张数**（ClipData 那条坑只有这一步能证明：少一张就是静默失败）③ NAS 独有 / 大小不同两页**没有**分享按钮 —— 有意为之，别当漏做报上来 ④ 视频页底部这枚与播放控制栏有没有叠住（叠住就挪到控制栏 trailing，牌堆那边正是这么放的）。另：牌堆大图的分享本轮**没做**，不是漏 |
| **G8** | **r230 日历格两项目视（深浅各一遍）** | ① 张数不再压封面：一格里有封面时，封面 30dp、下方留 ≥6dp 空隙、张数在最底部一行 —— **把系统字号调到 1.3× 再看一次**（那才是原来会压图的条件）② 选中一天后该格有 2dp accent 描边 + 日期胶囊变实心 accent，**且明显区别于一个 22 张以上的忙日**（浅色模式是重点，原选中底色比忙日更浅）。另顺手确认格子加高 2dp 后月网格没有溢出/错位。
| **G7** | **r228 锁竖屏的真机目视两条** | ① 手机转到横屏，App **不再跟着转**（仍竖屏）② 查看器里点「全屏」看横屏视频**仍然能横**，退出全屏回到竖屏锁定。第②条是本轮唯一有回归风险的点（`LandscapeFullscreenEffect` 的 `originalOrientation` 现在读到的是 PORTRAIT 而不是 UNSPECIFIED），代码推理没问题，但必须真机看过 ③（r229 新增）回收站顶栏去掉「关于」那枚问号图标后，**分组/清空按钮位置会跟着挪**（顶栏是 `SpaceBetween`）—— 确认没错位、没挤掉「清空」。

#### F. 交接自检（建议动手前先跑一遍，5 分钟）

```bash
cd "C:\Users\Xingcong\Documents\Qoder\2026-10-29\79e8bb2c"
git log --oneline -3                      # 应为 b224368 = r225 在顶
grep -n "versionCode\|versionName" app/build.gradle.kts | head -2   # 199 / 0.53.51
adb devices                                # emulator-5554 在线？（真机可能不在）
bash .workbuddy/skills/liangqing-dev/gate.sh 2>&1 | grep GATE:     # 期望 PASS 744/0/0/8
```
- `gate.sh` 偶发 `build_ok=0` 但 stats 正常 = gradle daemon 瞬断，**重跑一次**；连续两次失败才是真错。
- 若模拟器不在线：`emulator -avd tdashcam_phone -no-snapshot-load`（AVD 名 `tdashcam_phone`），冷启约 40–60s。
- 接管本轮号：**r226 起**（主题按 `轮次 % 4` 轮换：1=bug 排查 / 2=UI 统一 / 3=代码结构 / 0=待验项验证）。

### 0.3 已解决的历史报障（背景知识，别当新 bug 重修）

**✅ r201 已解决（用户 2026-11-05 20:34 报障，按 §10 第 8 条摊开 4 问后一次拍板）**
1. 打开 App 冷启动就在后台扫手机：`FeatureAutoScan: shouldScan=true` → `scan_meta` 0→1 行 / 13342 项；
   缓存够新时 `shouldScan=false`，不重复扫库。
2. 「实况」「屏幕录制」chip `enabled=true clickable=true`，点选当场生效；扫完由 `scanVersion` 自动回填结果。
3. NAS 侧 A/B 实测：关 WiFi → `wifi=false metered=true`、连「首次必扫」也被拦下（报告 7 行不变）；
   恢复 WiFi → 报告 7→8 行、`last_scan_at` 更新。
4. **代价模型更正**：本机深扫**不读文件字节、不联网**，只读 MediaStore 两表列 + 文件名 hints（13,342 项 0.7–2.9s）；
   尾部 64KB 探针是 r196 的 NAS 侧手动抽样 —— §13 旧文「读全库内嵌元数据」按此更正。
   真正要顾虑网络的是 NAS 那半边，所以自动扫限 WiFi。
5. 另一个文档没写的坑已处理：`allImages` 是「照片先到、视频后台补入」两段加载，自动深扫等视频落地才触发，
   否则全是视频的「屏幕录制」会整批漏掉。

**2026-11-05 这一天的产出（r185–r199，节选；全部是用户报障/拍板驱动的）**

| 轮次 | 内容 | 包 |
|---|---|---|
| r185 | 相册删除确认弹窗文案如实化（原来写「永久删除无法恢复」，实际是软删可还原） | 0.53.25 |
| r186 | **分组年份「58814」修复**：部分截图时间戳存微秒，`normalizeMillis` 统一纠偏 | 0.53.26 |
| r187 | **菜单合并（用户拍板）**：「从列表移除」下线，保留「隐藏相册」 | 0.53.27 |
| r188 | 手机独有清单查看器：**上滑=软删**（组件层加 onDeleteEntry/onClassifyEntry 远端通路） | 0.53.28 |
| r189 | 回收站网格规格统一到相册宫格（16dp/12dp → 4dp/2dp）——用户报「选中圆圈位置不统一」 | 0.53.29 |
| r190 | **NAS 四清单按天/月/年分组**（groupByTime 纯函数 + BrowserItem.isHeader + 分组 chip） | 0.53.30 |
| r192 | 手机独有查看器：**下滑=归类到图集**（toRecycleImageFile → AlbumPickerDialog → copyImagesToAlbum） | 0.53.31 |
| r193 | 视频照片混排（**半成品**）：只改了池子/渲染/一条计数查询，取条目的查询没动 | 0.53.32 |
| r194 | **混排真正落地**：`getMediaByBucket`（照片+视频）接进相册页与系统相册页 + 计数规则统一 + 身份键全落 URI + 视频可归类/复制/移动 + `AlbumCountLabel` 文案 | 0.53.33 |
| r195 | **查看器视频页整屏化**（方案 A，与牌堆点开大图同一形态、保留顶部「1 / N」）+ **整理范围 NAS 段改成真扫 NAS**（方案 A）+ 抽屉让位高度收成 `ViewerInfoSheetHeight` + 牌堆大图补「全屏」按钮 | 0.53.34 |
| r196 | **NAS 侧实况/屏幕录制识别（A 全量接线）**：命名规则用到远端条目上（实测立刻认出 10183 张 `MVIMG_*`）+ 尾部 64KB 内容探针 + `nas_content_feature` 表 + 「抽样检测实况（200 项）」自检按钮 | 0.53.35 |
| r197 | 探针结论键对齐 + 落库回执 + 本地 mock WebDAV（232 项合成素材，端到端首测） | 0.53.36 |
| r198 | **③ 同步报告/历史**（方案 A：`nas_scan_report` 每轮一行、点开看明细） | 0.53.37 |
| r199 | **⑧ 目录健康检查**（显式 Migration 3→4 保住历史 + 历史明细逐目录展开）+ 文档漂移修正 + 代码卫生 | 0.53.38 |
| r200 | **NAS 批次收官**：④ WorkManager 真后台周期扫描（只读）+ ⑤ 扫描完成/大批差异通知 + ⑥ 手动「继续上次」断点续传 | 0.53.39 |
| r201 | **开 App 就自动扫**：冷启动本机全库深扫（缓存够新跳过）+ chip 恒可点/扫描进度 + NAS 首次必扫沿用节流 + 自动扫限 WiFi | 0.53.40 |
| r202 | **查看器处置手势**：上滑删/下滑归类补跟手 + 飞出淡出，提示条按当前页能力统一（手机独有清单不再没提示），归类弹窗淡入 | 0.53.41 |
| r222 | **月份 Tab 三级下钻 · 数据层**：`TimePeriod`（日区间统一表示/同月合并/序列化）+ `CleanupScope.periods` 多段并集 + `cleanup_periods` 持久化（+8 单测） | 0.53.49 |
| r222b | **月份 Tab 三级下钻 · UI**：`MonthDrilldownPicker`（年横条+12 柱 / 月 4×3 沉浸封面网格多选 / 日热力日历拆段·拖选）+ G1 chips 单删 + G3 一次聚合降采样 + 固定区精简 + 启动恢复 | 0.53.50 |
| r225 | **月份单选通路退役**：`startMonthCleanup` 死函数 + `selectedCleanupMonth`/`isMonthCleanupMode` 全部响应分支拆除（DeckScreen -122 行，端到端复验零回归） | 0.53.51 |

**年份问题（用户强调「出现过好几次」）的三个变种，现已统一收口在 `GalleryGrouping.normalizeMillis`**
1. r121：EXIF 解析天文数字 → 解析层 1970–2100 守卫（已修）；
2. r188 旧记：epoch 0 显示 1970-01-21（**待拍板**：显示「未知时间」/钳当前日期/照实显示）；
3. r186：MediaStore 原始时间戳存微秒（2026 微秒 ≈1.79e15，当毫秒即 58814 年）→ 本次修复。
**任何时间显示若再报错年份，先查这个函数收口了没有**，别在调用点各自打补丁。

**最该做的三件事（按顺序）**
> ✅ **r201 / r202 已收官**（见 §13 顶部 / spec 201、202）：口径均由用户拍板，代码、单测、门禁、深浅截图、出货包齐备。

1. **跑基线**：`bash .workbuddy/skills/liangqing-dev/gate.sh`，确认 **717/0/0/8**。
   ⚠️ `--tests` 过滤抠不到类（要用全限定名）；任务 UP-TO-DATE 等于没跑；gate.sh 偶发 gradle
   零输出导致 `build_ok=0`（daemon 瞬断），**重跑一次**再排查。
2. **装机**：✅ **真机与模拟器均已装 189 / 0.53.41**（`install -r` 成功、`dumpsys package` 核对），旧包不删。
   真机只 install、未点任何 UI（装机时前台是小红书）；r202 的双主题验收在模拟器完成。
3. **真机验收**：r201 浅色主题已实测（见 §13），r202 手机独有清单提示条待目视，r177–r200 那批仍按第 8 节表过，重点：
   - 分组年份是否正常（Screenshots 相册开「分组·按天」）
   - **视频混排**：模拟器已实测（Camera = 1 照片 + 4 视频，页头「1 张照片 · 4 个视频」、
     查看器 5/5↔4/5 双向翻页都通）。真机要看的两件事：601 视频 / 17 图集的**首屏张数跳变**
     （照片先到先整理，视频后台落地那一刻张数才补齐），以及**系统相册页**（模拟器无入口，本轮没验）
   - 手机独有清单（340 项）查看器上滑删 / 下滑归类
   - 回收站选中圆圈位置与相册页是否终于对齐

**仍是雷的六条**
- 版本以 `aapt2 dump badging` 为准（r131–r145 有 15 轮漂移史）。
- **图集里能看到什么，只由一条查询决定**：`LocalImageRepository.getMediaByBucket`。
  r193 改了池子、改了渲染、改了计数，唯独没改它，用户第二天回来说「依然不能混排」。
  以后动「某类媒体进不进图集/查看器」，先改这条，再谈显示层。
- `DeckScreenKt.DeckScreen` 寄存器 **242**（上限 255）；门禁必须在 `assembleDebug --rerun-tasks`
  的全量 dex 上量，增量会虚报 254。加功能前先读第 7.1 节。
- 下拉刷新固定形态（r150）：页面不动、只有标题栏下方指示器 —— 别再往回改。
- **这台模拟器连的是真 NAS**（30042 项、隔离区 2126 项）：模拟器上做 NAS 实验 = 动真实数据，
  只允许只读扫描（PROPFIND），**不许点执行/隔离/删除**。
- 模拟器结构性熔断：`phoneOnly/sizeMismatch` 强制空（0 字节素材 → 匹配率必然 <0.8），
  这两页的 UI 验证只能靠真机。

**用户 2026-11-04 23:04 口径（仍是现行）**：只有涉及 **UI/界面** 的改动才浅色+深色各测一遍；
纯逻辑/数据/文案不用跑双主题。他说「我手动测试」= 免掉 agent 代跑截图验收，**不免装机**。

## 1. 硬约束（不可违反）

1. **纯个人 / 家用，不商用、不发布应用商店。**
2. **NAS 账号密码绝不入仓库、不入日志。** 凭据只存在于设备 SharedPreferences；
   `CrashLog.diagnostics()`（应用内崩溃诊断导出）**任何时候都不能导出密码**（有单测 `CrashLogTest` 守着）。
3. **每一轮改完必须把完整 APK 放到仓库根目录**，命名 `两清-r<轮次>-<主题>-<versionName>.apk`。
   APK 不进 git（.gitignore 已忽略），但**文件必须在根目录**，旧包保留不删。
4. **"已修复"的结论必须有实测证据**：截图 + `uiautomator dump` 的 bounds，不能靠读代码推断。
   没实测就直说没实测。
5. **破坏性行为给可见开关**；批量操作另设闸门；真机上的用户照片**一律不碰**
   （只在模拟器造素材；真机如必须做删除类实验，只动自建 `lq-*` / `zz-lq-*` 探针文件，
   实验前备份 `recycle_bin.json` 并在结束后还原，探针文件连同 `.globalTrash` 里的残留一并清掉）。
6. **改动必须复用 App 既有 UI 构件与交互形态，不新造轮子**（用户 2026-11-02 明确要求，见第 10 节）。

---

## 2. 环境

| 项 | 值 |
|---|---|
| OS | Windows 10/11，shell 为 **Git Bash**（会话中途可能变 cmd，两套语法都要备） |
| JDK | `C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot` |
| Android SDK | `C:\Users\Xingcong\AppData\Local\Android\Sdk` |
| **adb（推荐）** | `C:\Users\Xingcong\AppData\Local\Programs\scrcpy\adb.exe`（比 SDK 自带的好用） |
| 模拟器 | `emulator-5554`，AVD `tdashcam_phone`，Android 16，1080×2400 |
| **真机** | 小米 23127PN0CC（houji），**1200×2670**，**无线调试**。`adb devices` 会同时列出两条（`adb-e152f205-LjxeRr._adb-tls-connect._tcp` 与带空格 `… (2)._adb-tls-connect._tcp`）—— **用不带空格那条**，带空格的每次都要引号。会掉线，见下；NAS 真连接可用 |
| Gradle | `cmd //c "gradlew.bat <task> --console=plain"`（Git Bash 下直接调 gradlew.bat 不可靠） |
| Node | 可用（解析 XML、跑临时脚本） |
| Python | **stdlib 可用**（`python -c` 跑 re / xml.etree 聚合单测结果、解析 dump 都行），但 **PIL 没装**；像素取样改用 PowerShell `System.Drawing`（`[System.Drawing.Bitmap]::FromFile(...).GetPixel()`） |
| git | 已装 2.56，身份 Xingcong <xingcong@local>；每轮独立 commit |

### Windows / 工具坑（全部踩过）

- **`adb shell` 带 `/data/...` 路径必须 `MSYS_NO_PATHCONV=1`**，否则被改写成 `C:/...`。
  每一条 adb 命令都要带这个前缀。
- `timeout /t N` 报错立即退出（等于没等）→ 延时用 `sleep N`（Git Bash）或 `ping -n N 127.0.0.1 >nul`。
- **多设备必须 `-s emulator-5554` 或 `-s e152f205`**，绝不误操作真机。
- **真机走无线调试，会中途掉线**（报 `device 'adb-e152f205-...' not found`、`adb devices` 为空）。
  恢复：`adb mdns services` 看到 `_adb-tls-connect._tcp` 后
  `adb connect "adb-e152f205-LjxeRr (2)._adb-tls-connect._tcp"`（括号和空格要加引号）。
  掉线时**先确认手机端状态再继续操作**，别以为上一步已经执行完。
- **`ls /sdcard/...` 在 Git Bash 里会被改写成 `C:/Program Files/Git/sdcard/...`**，
  同样要 `MSYS_NO_PATHCONV=1`；用 `adb shell "ls -la /sdcard/DCIM/.globalTrash/"` 这种整条带引号的写法最稳。
- **点击坐标必须来自真实 bounds，不能拿截图目测**：真机截图是 **810 宽**（实际 1200，×1.481），
  模拟器截图是 900 宽（实际 1080，×1.2）。优先 `adb shell uiautomator dump` 取 bounds；
  若手上没有 UI 自动化工具，就按上面的系数换算，且点完**立刻截图复核**。
  踩过两次（设置静默没写入、误按 BACK 退到桌面）。
- **node -e 里嵌多行 Kotlin 字符串极易 SyntaxError**（三引号、中文标点、`` ` `` 都会炸）。
  多行改动用 **Write 写临时 .js 文件 → node 执行 → rm**；中文内容让脚本写 UTF-8 文件再 Read。
- **Kotlin 源码修改一律用 Edit 工具，禁止 node replace 打补丁**：
  replace 锚字符串不完全一致时会**静默跳过且输出"成功"**，本项目已三连踩（r93 FlowRow ×2、r99 字号）。
  若必须 node（多处批量），每次 replace 后立刻 `rg` 验证目标字符串真的变了。
- node 脚本删代码块**不要用 lastIndexOf/indexOf 算字节范围**（会把文件切坏留下语法残片），
  用完整锚字符串 replace，删完必须编译验证。

---

## 3. 构建 / 测试 / 装机

```bash
cd "C:/Users/Xingcong/Documents/Qoder/2026-10-29/79e8bb2c"
ADB="C:/Users/Xingcong/AppData/Local/Programs/scrcpy/adb.exe"

# 只编译（改一行验证语法最快）
# ⚠️ r147 实测：Git Bash 下 `cmd //c "gradlew.bat ..."` 报「不是内部或外部命令」——
#    必须写成 `cmd //c ".\\gradlew.bat ..."`（cmd 没把当前目录当搜索路径）。
cmd //c ".\\gradlew.bat :app:compileDebugKotlin --console=plain"

# 全量单测（当前基线 717 / 0 failures / 8 skipped）
cmd //c ".\\gradlew.bat :app:testDebugUnitTest --console=plain"
# ⚠️ 上一次跑过且源码未变时任务会 UP-TO-DATE（等于没跑），要真跑加 --rerun-tasks；
#    单类调试用 `--tests com.tabula.v3.ui.screens.XxxTest`（通配符 *Xxx* 在 r147 抠不到类）
# 统计数字：解析 app/build/test-results/testDebugUnitTest/*.xml 的 tests/failures/skipped 属性

# 单测 + 打 APK（一轮收尾就用这一条）
cmd //c ".\\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain"
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 装机（模拟器 / 真机；真机 serial 见第 2 节，掉线先 adb connect）
MSYS_NO_PATHCONV=1 "$ADB" -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
MSYS_NO_PATHCONV=1 "$ADB" -s "adb-e152f205-LjxeRr (2)._adb-tls-connect._tcp" install -r app/build/outputs/apk/debug/app-debug.apk
MSYS_NO_PATHCONV=1 "$ADB" -s <serial> shell "am force-stop com.liangqing.photos; monkey -p com.liangqing.photos -c android.intent.category.LAUNCHER 1"
```

### 每轮收尾七件套（断点，缺一不可）

1. 编译 + 全量单测 `BUILD SUCCESSFUL`
2. `versionCode + 1`、`versionName` 递增（功能变更升小版本，修修补补升补丁位）
3. spec 追加一条（编号顺延，当前到 **146**）
4. 本文件第 4 节、第 8 节同步更新（完成项划删除线）
5. 全量 APK 复制到根目录（旧包不删）
6. **`aapt2 dump badging` 核对包内版本与文件名一致**（见第 3.1 节，r146 补的硬闸门）
7. `git add -A && git commit`（注意别把临时脚本/测试图提交进去）

### 3.1 出货后必须核对包内版本号（r146 发现的漂移）

```bash
"C:/Users/Xingcong/AppData/Local/Android/Sdk/build-tools/36.0.0/aapt2.exe" \
  dump badging "两清-rNNN-<主题>-<versionName>.apk" | grep -o "versionCode='[0-9]*' versionName='[^']*'"
```

- **r131–r145 连续 15 轮的版本号只写进了 APK 文件名和提交信息，`app/build.gradle.kts` 一次都没改**
  （`git log -- app/build.gradle.kts` 最后一次改动是 r130）。实测证据：
  `两清-r143-...-0.52.9.apk` 与 `两清-r145-...-0.52.11.apk` 内部都是 `versionCode='125'` / `0.51.8-liangqing`。
- 后果：这 15 个包装到手机上系统显示同一个版本，App 内「关于」页也分不出来 —— 用户没法确认自己装的是哪个。
- r146 把 `versionCode` 直接跳到 **139 / 0.52.12**，让包内版本与文件名重新对上。
  **从现在起：改了 `build.gradle.kts` 不等于改了包 —— 只有 `aapt2` 的输出算数。**

---

## 4. 版本与产物

- 当前：`versionCode = 210`，`versionName = "0.53.62-liangqing"`（r146 起包内版本与文件名重新对上，见 3.1）
- ✅ **r236 已于 2026-11-06 出货**：`两清-r236-查看器底栏分享不再加高-0.53.62.apk`（spec 236）· **本轮 = r231 的布局勘误**。
  · 用户报「增加分享后，查看器选中图片后底部菜单栏排版有问题」。根因是算术没做够：r231 用动作槽那种 28dp 大按钮插在底栏最上方，底栏从两层变三层（≈170dp），而画面框只有容器高的 **90%**（`SwipeableViewerOverlay.kt:373`），上下各剩约 23dp ⇒ 多那一行必压照片下缘。
  · 修：分享改成与信息胶囊**同一行**的一枚胶囊（同尺寸/同圆角/同深色 62% 壳），**只加宽不加高**；删掉现在没人用的 `ViewerActionButton`；视频页不给分享胶囊（那条位置归播放控制栏，与 `showInfoPill` 隐藏视频页胶囊是同一条既有规矩）。
  · ⚠️ 证据等级仍只到"代码 + 门禁 + 算术"：GATE 776/0/0/8、`aapt2` 210/0.53.62，**没有设备目视** → §0.2 **G14** 四条。
- ✅ **r235 已于 2026-11-06 出货**：`两清-r235-字号放大紧凑档-0.53.61.apk`（spec 235）。
  · 拍板时说的是"给网格类组件加一档字号自适应"，动手前按代码常量逐个算了 1.3× 下的高度需求：**只有固定高度的容器会被撑坏**，月格（约 94dp 高，需 ≈75dp）与年条（自适应）都装得下 —— 于是紧凑档只挂日历日格一处，不做全局缩字号（那等于把无障碍设置当没看见）。
  · 日格的行为：`fontScale > 1.15` 时张数「12 张」→「12」，数字与位置不动（刻意不缩数字、也不把文字挪回封面 —— r230 刚治好那个病）。
  · 新增 `FontScalePolicy`（纯函数：阈值 1.15、`textHeightDp` 用 CJK 1.35em 口径统一算）+ 4 单测，其中一条把不变量 `58 − 3 − 11sp@1.3× > 封面 30` 钉死，以后改格高/封面高/字号都会当场红。GATE **776/0/0/8**（+4）、dex 239 未变、`aapt2` **209 / 0.53.61**。⚠️ 目视 → **G13**。
- ✅ **r234 已于 2026-11-06 出货**：`两清-r234-视频按时长筛-0.53.60.apk`（spec 234）。
  · `ImageFile` 原本没有时长字段（实测 grep 0 命中），所以"清长视频"一直只能靠大小档凑；新增 `durationMillis`，**两条**视频查询路径都补列（只补一条会留下"从这个入口进来的视频永远筛不到"的静默缺口）。
  · `DurationBucket` 四档并入既有 `CollectionFilter`/`CollectionFilters`，不另开筛选通路；**时长未知在任何档位都不出现**（沿用大小档那条"不知道 ≠ 不是"）。chip 只给相册详情与系统相册 —— 四份清单条目没有这一列，给了就是"一点就空"的入口。
  · `isActive` 把时长算进去，否则只设时长时顶栏不回显，等于谎称没筛。
  · 没做：瓦片/卡片显示时长（观感改动，无设备可看就不动）、整理范围 `CleanupScopeFilter` 的时长档（要加持久化字段，单独一轮）。GATE **772/0/0/8**（+4）、dex 最高 **239** 未变、`aapt2` **208 / 0.53.60**。⚠️ 目视 → **G12**，其中第⑤条"真机核对那列到底有没有值"能一票否决。
- ✅ **r233 已于 2026-11-06 出货**：`两清-r233-重复照片清单与一键清理-0.53.59.apk`（spec 233）。
  · 用户拍板五项的第④条，形态按效果图点头：版式 A（每组一行横条）、默认保留字节最大那张、视频不入列、删后只进回收站、一键清理带确认并明示数字。
  · **纠正效果图自己两个错前提**（都留档在 spec 233）：`media_feature` 表没有 dHash（在 `ImageHashCache`，懒算、无进度回调）；`SimilarGroupDetector` 不是"重复文件"引擎（汉明 ≤14 也成组、无 MD5/SHA），所以**一键清理只切"字节数与分辨率全等"那一刀**，连拍与角度相近的一律不自动删。
  · 新增：`DuplicateInventory`（纯函数 + 11 单测：保留规则、一键边界、跨组去重、确认文案）、`DuplicateListScreen`（复用 `TabulaDialog` / `ActionIconButton` / "文字即按钮" / r198 那套外壳，零新构件）、`AppScreen.DUPLICATE_LIST`（parent=DECK）、删除复用 `softDeleteToRecycleBin`（天然带撤销）+ `invalidateSimilarGroupCache`。
  · 踩到并记档的坑：`compareBy({size}, {-time}, {key})` 配 `maxWithOrNull` 会稳定选到 **key 大** 的那张，与"并列取小"相反 → 改显式 `Comparator`。字节格式化复用同包 `StorageStatsManager.formatBytesShort`（全仓已有 3 份，不再加第 4 份）。
  · GATE PASS **768/0/0/8**（基线 757→768）、dex 最高 **239**（DeckScreen 232→239，**距 250 剩 11**）、`aapt2` 包内 **207 / 0.53.59-liangqing**。⚠️ 设备目视与"第一次比对耗时"实测都没做到 → §0.2 **G11**。
- ✅ **r232 已于 2026-11-06 出货**：`两清-r232-软删撤销覆盖三入口-0.53.58.apk`（spec 232）。
  · 用户拍板五项的第②条。四个软删入口（相册详情多选 / 相册详情查看器上滑 / 系统相册查看器上滑 / 手机独有批删）本来同走 `softDeleteToRecycleBin`，撤销一处补全即全覆盖。
  · **形态选择有依据**：牌堆的撤销之所以是"延迟提交"，是因为它删除根本没落地；软删是同步纯记账（文件不动、MediaStore 不改、不置 is_trashed），完全可逆，所以正解是执行**反向操作**，不再造第二套延迟队列。
  · 回收站「还原」的内联逻辑抽成 `restoreSoftDeleted(images)`，还原与撤销共用一条 —— 不放两份各自演化的回滚代码。两个坑顺手钉死：摘 `deletedImages` 必须按 key（回收站那份是 `copy(deletedAt=now)` 的副本，按对象相等一条都摘不掉）、放回时 `deletedAt` 清 0。
  · 反馈不降级：原来那句 Toast 的信息仍在条上，多一个反悔入口；老遗留"文件已不在手机上"的条目仍只从回收站移除并明确报数。
  · **有意不给撤销的两处**：隔离区批删（WebDAV 真 DELETE，不可逆；要做只能做延迟提交，下一轮）、回收站「彻底删除」（走系统最近删除或真删，给它撤销等于发假后悔药）。
  · GATE PASS **757/0/0/8**（本轮无新增单测：改动全在 `TabulaApp` 的 composable 状态机里，没有可摘出的纯函数）、dex 最高 **232**（加撤销没把任何函数顶过 250）、`aapt2` 包内 **206 / 0.53.58-liangqing**。⚠️ 设备目视 → §0.2 **G10**。
- ✅ **r231 已于 2026-11-06 出货**：`两清-r231-本地照片视频系统分享-0.53.57.apk`（spec 231）。
  · 对标盘点排第一的空白，证据很硬：全 main 源码 `ACTION_SEND`/`createChooser` **0 命中**、Manifest 无 FileProvider。用户按 ①→②→④→⑥→⑪ 拍板，这是第①条。
  · 做法：`ShareIntents`（类型回退 / 同族与跨族合并 / 本地方案闸门 / SEND 与 SEND_MULTIPLE 形状 / 选择器）＋ `rememberShareLauncher()` ＋ `launchShare()`（没有应用能接收时给 Toast，不留静默失败）。查看器按既有成对约定补 `onShare`/`onShareEntry`，按钮复用动作槽形态（28dp 图标 + 13sp 文字 + 白 15% 底 + 轻震动，抽成 `ViewerActionButton`）。
  · **两个"看起来成功了"的坑钉了测试**：SEND_MULTIPLE 每条 URI 都要进 `ClipData`（只加 flags 时除第一条以外没授权，收方静默少几张）；图与视频混批类型必须放宽（给窄了收方按类型过滤丢掉另一类）。
  · 有意不做的三处都写明原因：NAS 真远端项（要先落本地缓存）；回收站批量条（那批语义是还原/彻底删除）；牌堆大图 `ViewerOverlay`（视频胶囊在播放控制栏 trailing，两种落位要一起定）留下一轮。
  · GATE PASS **757/0/0/8**（基线 748→757）、dex 最高 **232**、`aapt2` 包内 **205 / 0.53.57-liangqing**。⚠️ **设备目视依旧没做到** → §0.2 **G9** 四条。
- ✅ **r230 已于 2026-11-06 出货**：`两清-r230-日历格上下分区与选中描边-0.53.56.apk`（spec 230）。
  · 用户报「日历视图里显示张数的蓝色方框和缩略图有点重合」＋「选中和未选中颜色太相近」。两条都**先量化再动手**（可交互效果图对照现状/候选，深浅主题 + 系统字号 1.0/1.15/1.3× 可切）后拍板 **A＋S1**。
  · 重合是几何问题：格 56dp、封面 36dp、张数浮层贴底 3dp，11sp 的 CJK 行高实测 14.9dp＋上下 1dp ⇒ 浮层顶边 36.1dp，**默认字号间隙只有 0.1dp**，字号 1.15×/1.3× 分别压进封面 2.1/4.3dp。改法＝结构分区（封面 30 ＋ 空隙 ＋ 张数独立行），不是调像素。
  · 颜色是**语义反了**：浅色选中 `rangeFill #E6F1FB`，而未选中 1 张就是 `#E5F2FF`、22 张以上 `#99CCFF`——任何有照片的日子都比选中更蓝。改法＝加与色深无关的形态差异（2dp accent 描边 + 日期胶囊变实心 accent）。
  · GATE PASS **748/0/0/8**（本轮无新增单测：纯 Compose 布局与视觉形态，选择语义 `TimePeriod`/序列化一字未动）、dex 最高 **232**、`aapt2` **204 / 0.53.56-liangqing** 与源码一致。⚠️ **设备目视依旧没做到**（模拟器仍未救活）→ 见 §0.2 **G8**。
- ✅ **r229 已于 2026-11-06 出货**：`两清-r229-回收站关于删除入口下线-0.53.55.apk`（spec 229）。
  · 用户问「回收站右上角有个『关于』的按钮，是不是可以删掉了，里面说法有问题的」—— **他判断对了**。那段帮助文案说「从回收站删除的照片会被直接删除，**不会经过系统相册的「最近删除」**」，而同一个屏的清空确认框写「把这 N 项**移入系统相册的「最近删除」**…30 天内还能恢复」、单张删除框标题就是「移入系统最近删除」，Activity 层真走的也是 `pendingTrashChoice` → 「移入系统最近删除（N 项）」→ `commitTrashDelete(targets, TrashDestination.SYSTEM)`（MainActivity.kt:2043-2066）。**同一种操作在同一屏里有两种说法** —— §10 第 13 条那一类病，只是这次错的是文案不是代码。
  · **为什么删而不是改**：正确去向已经在每个动作弹窗自己里写清了（清空 / 单张删 / 系统确认框三层都有），这条常驻入口不承载独有信息，只承载一段过期且自相矛盾的复述；第二段「OPPO 云同步灰色占位图」是上游 Tabula 的场景建议，本机用户没有云相册。改正文案=保留一个会漂移的第二真源，删掉=少一处。
  · **删干净**：帮助按钮 + `HelpOutline` import + `onHelp` 参数与调用点 + `showHelpDialog` 状态 + 整个对话框，grep 四类关键词 0 命中；另查 `不会经过系统相册|会被直接删除|灰色占位图|OPPO 云服务` 全 main 0 命中（这句假话没有第二个副本）。`RecycleBinScreen.kt` 1081 → **1056 行**。
  · 门禁：GATE PASS **748/0/0/8**（无新增单测：删的是静态文案与入口，去向一致性由既有 `RecycleClearSummaryTest` 与 r185 文案链路守着）、dex 最高 **232**、aapt2 **203/0.53.55**。
  · ⚠️ **唯一需要目视的地方**：顶栏是 `SpaceBetween`，去掉一枚 IconButton 后**分组/清空按钮位置会跟着挪**；模拟器仍起不来 → 没看过，真机补装 203 时顺带确认（并入 G7）。
- ✅ **r228 已于 2026-11-06 出货**：`两清-r228-锁定竖屏-0.53.54.apk`（spec 228）· **本轮**。
  · 用户从上轮摊开的三个横屏方案里点 **① 锁竖屏**（我推荐的就是这条：全 App 的交互词汇——滑动整理、宫格、批量条——本来就是竖屏设计且只有竖屏验收过，横屏重排的收益抵不上风险）。
  · **改动一行**：`.MainActivity` 加 `android:screenOrientation="portrait"`。以前只有 `configChanges`、没有任何方向声明 → Activity 跟传感器转，这就是「横屏基本不可用」的根因。
  · **横屏看视频那条路刻意保住**：`LandscapeFullscreenEffect`（MediaInfoSheet.kt:649-668）在运行时写 `activity.requestedOrientation = SCREEN_ORIENTATION_SENSOR_LANDSCAPE`，**运行时值覆盖清单初值**；退出时按 `originalOrientation` 恢复 —— 锁成 portrait 之后那个原值就是 PORTRAIT，所以「全屏看横屏视频 → 退出回竖屏」不受影响。`configChanges` 保留（那条通路不该让 Activity 重建）。
  · **证据来自打包产物**（不靠读代码）：`aapt2 dump xmltree --file AndroidManifest.xml` 在成品包里读到 `android:screenOrientation(0x0101001e)=1`（1=`SCREEN_ORIENTATION_PORTRAIT`）挂在 `com.tabula.v3.MainActivity` 上，`configChanges=0xda0` 仍在。本轮**零 Kotlin 改动**，寄存器实测仍 232 / 222 / 215。
  · 门禁：GATE PASS **748/0/0/8**（无新增单测：清单属性无法在 JVM 单测断言，改用产物核对）、`aapt2` **202/0.53.54**。
  · ⚠️ **真机两条目视未做**（§0.2 G7）：① 转横屏 App 不再跟转 ② 查看器「全屏」看横屏视频仍能横、退出回竖屏。第②条是本轮唯一有回归风险的点（`originalOrientation` 现在读到 PORTRAIT 而不是 UNSPECIFIED），代码推理没问题但必须真机看过。模拟器仍完全起不来。
- ✅ **r227 已于 2026-11-06 出货**：`两清-r227-筛选统一折叠条与Tab图标-0.53.53.apk`（spec 227）· **本轮**。
  · 用户两点改动 + 一个大方向：①「图集、时间、NAS 这三个页面里面的筛选统一，都弄成一个『折叠条』」②「图集、时间两个按钮前面没有图标，加上」③「APP 在手机横屏下基本不可用，UI 有问题，要优化」。
  · **①三段统一**：改前三种形态（图集与 NAS 是「时间行 + 类型行」两排 chip 全展开；时间是 r222 快筛条 + r226 类型条**两条**折叠条）→ 现在每个 Tab 只有**同一条「筛选 ⚙」**，展开后内部才是「时间」组 + 「类型」组。收起时条上回写生效筛选（「筛选 ⚙ 时间：今天 · 类型：实况 ▼」，时间 Tab 多段时「时间：2 段」）—— 收起来也看得见当前范围。
  · **参数收口**：删掉 r226 的 `skipTimeRow` / `foldTypeRow` 两个开关，换成一个 `monthMode`；时间预设的点选语义改由调用方给（`onPickTimePreset`），因为**只有时间 Tab 需要清掉已选的段**（含 `cleanup_periods` 写 null），否则「段 + 预设」两套并存谁赢说不清（r222 遗留）。预设集合两处本就同一批，抽成文件级 `TIME_PRESETS = TimePreset.entries - RANGE`。
  · **扫描那一行刻意留在折叠条外面**（NAS 两行说明 + 按钮 / 本机深扫 + 进度条）：它不是筛选，收进去会让「扫不扫」变成要点两下才找到的东西。
  · **②图标**：图集=`Icons.Outlined.Image`（全 App 的"照片/图集"词汇：在图库中查看 / 图集标签管理 / NAS 清单都用它）、时间=`Icons.Outlined.DateRange`（`History` 已被 r198「同步历史报告」占了，同一枚图标不该表示两件事）。文件里另一枚 `CalendarMonth` 只活在 `MonthCleanupItem`（§0.2 D1 的零调用点死 UI），不算在用词汇，没跟着用。四段现在都有图标。
  · **③横屏只摸底、代码一行没动**（方向要他拍板 + 新交互要先出效果图）：`AndroidManifest.xml:61` 只有 `configChanges`、**没有任何 `screenOrientation`** → 全 App 跟传感器转；而全仓只有 **3 个文件**知道横屏（MediaInfoSheet / SwipeableViewerOverlay / ViewerOverlay），且 `LandscapeFullscreenEffect` 是给视频全屏主动请求横屏的，不等于"页面适配了横屏"。已定位撞车点：`ViewerInfoSheetHeight = 380.dp` 固定高（横屏可视高只有约 360–420dp，抽屉一开盖住整屏）、`CardStack.kt:285-300` 三个按 `screenHeightPx` 百分比算的滑动阈值（横屏屏短→阈值变小→上滑删除/下滑归类更易误触）。三方案已摊进 §0.2 **A4**（① 锁竖屏 / ② 只修关键页 / ③ 全 App 响应式）。
  · 门禁：GATE PASS **748/0/0/8**（本轮无新增单测，改动全在 Composable 布局层）、全量 dex 最高 **232**（DeckScreen）/ 222 / 215 / 214 无超 250、`aapt2` **201/0.53.53**。
  · ⚠️ **设备目视依旧没做到**：模拟器已**完全起不来**（上轮 qemu 活着但 adb 恒 offline；杀掉重启后 qemu 直接退出、日志无 error 行；本轮 `adb devices` 列不到任何设备）→ ①②一张截图都没有，横屏只能给代码级证据。欠账见 §0.2 **G1 + G6**。
- ✅ **r226 已于 2026-11-06 出货**：`两清-r226-时间Tab五项打磨-0.53.52.apk`（spec 226）· **本轮**。用户一次报的六项整理范围打磨：①NAS 段「（只读，不动任何文件）」拆两行（同字号，不做二级字号装饰）②分段控件「月份」→「时间」（全仓仅此一处用户可见字面量）③类型行收进折叠条（外观与 r222 快筛条一致；chip 本体抽成一份 lambda 两处共用；收起时条上回写当前类型）④时间 Tab 滑动区 `contentPadding=24dp` 与固定区齐平（以前贴屏幕两边；那条自带 24dp 的空态文案同步去掉，否则叠成 48dp）⑤**选月卡顿**三处确定性开销削减：`CleanupScopeFilter` 把段起止毫秒提出内层循环（以前**每条目 × 每段 × 2 个 Calendar**）、`daysInMonth` 换 `java.time.YearMonth`、非图集 Tab 不再派生 `scopedCountByBucket`/`displayAlbums`（全库 groupingBy + 排序）⑥chips 从每段一行改成**一行横滑**⑦日历日期与张数形态区分（日期=白字粗体 Caption+深色胶囊；张数=accent 胶囊+带「张」）。**+4 条多段筛选单测**（这条分支以前零筛选层覆盖）。GATE **748/0/0/8**、dex 最高 232、aapt2 200/0.53.52。
  ⚠️ **本轮设备目视一项都没做到**：`emulator-5554` 全程 `offline`（qemu 进程活着、reconnect/kill-server/轮询 boot_completed 全无效、三份 adb 版本一致）→ ①–⑦ **无截图**、卡顿**无 A/B 数字**。欠账与做法见 **§0.2 G 组**；`DeckScreen` 两个 pool 仍在主线程全库筛（G4，改异步会破坏"面板张数与进牌堆同源"，留专项）；类型折叠条是否并成一条等拍板（G5）。
- ✅ **r225 已于 2026-11-06 出货**：`两清-r225-月份单选通路退役-0.53.51.apk`（spec 225）。拆 `startMonthCleanup` 整函数（95 行零调用）+ `selectedCleanupMonth`/`isMonthCleanupMode` 状态与全部响应分支（grep 零残留），DeckScreen **2224→2102 行**；退役后端到端复验零回归。GATE 744/0/0/8、dex 232。
- 已出货（r222–r225 月份下钻四轮，spec 222–225）：`两清-r222-时间段数据层-0.53.49.apk`（197）· `两清-r222b-三级下钻UI-0.53.50.apk`（198）· `两清-r225-月份单选通路退役-0.53.51.apk`（199）。r223/r224 为 docs-only（spec 223/224）。
- ✅ **r211 已于 2026-11-06 出货**：`两清-r211-类型警告修复-0.53.48.apk`（spec 211）。代码结构轮：AlbumUsageTracker `optString(name,null)` 类型撒谎修复（`ifEmpty{null}` 严格等价，推理留档），r207 保留警告降为 14 处；挂账考古 r187 死弹窗 r199 已清。GATE 736/0/0/8、dex 242、模拟器冒烟正常。
- ✅ **r210 已于 2026-11-06 出货**：`两清-r210-四清单验证与文案如实-0.53.47.apk`（spec 210）· **本轮**。UI 统一轮：mock NAS 数据解锁五项历史待验（r196 Live/实况筛选 ✓、r173/r174 底栏深色 ✓、r195 段头 ✓、r190 分组 chip 发现性问题待拍板）；CollectionScreen:435 失实文案如实化。⚠️ 隔离区牌堆 2125 张来源未定位（各数据源全 0/404），转 r211 深挖。GATE 736/0/0/8、dex 242。
- ✅ **r209 已于 2026-11-06 出货**：`两清-r209-年份下限放宽-0.53.46.apk`（spec 209）· **本轮**。bug 排查轮：年月选择器年份下限 `thisYear-10` 写死 → 真机更早老照片选不到（可用性 bug）——放宽到 -30 年且 viewYear 动态含进列表；模拟器验证 1996 行首/动态包含/回位。顺带排查记录两条非 bug（月历 11/6 角标波动=mock NAS 刷新探针 mtime；牌堆「2026 Oct」=日期模式顶栏+未归档池）。GATE 736/0/0/8、dex 242/160。
- ✅ **r207 已于 2026-11-06 出货**：`两清-r207-编译警告清理-0.53.45.apk`（spec 207）· **本轮**。代码结构轮：主源码编译警告 20→15（恒真判空 3、多余 !!/?. 11、AutoMirrored 图标 7），剩余 15 处为有意保留的行为风险类（见 spec 207 清单，别当噪音清）；考古更正 r161/r187 两条过时挂账（均已在前几轮消化）。GATE 736/0/0/8、dex 242/160/175、模拟器冒烟正常。
- ✅ **r206 已于 2026-11-06 出货**：`两清-r206-月份文案统一-0.53.44.apk`（spec 206）· **本轮**。UI 统一轮：月历头/年月选择器月份文案统一为无空格「2026年11月」（对齐 GalleryGrouping/MonthInfo 全 App 标准；此前同页两种写法）；r204 新代码 UI 走查其余全合规（字号 LqFont/统一蓝/角标 scrim 0.55f 同 NasDeckCard 先例/色板同源）。模拟器根目录 4 条无 bucket 探针视频清干净（库 13343→13339，月历张数自洽）。GATE 736/0/0/8、dex 242/160、纯文案按口径不跑双主题。
- ✅ **r204 已于 2026-11-06 出货**：`两清-r204-月历并入月份Tab-0.53.43.apk`（spec 204）· **本轮**。用户报月历四问题（缩略图/底部留白/文字截断/年月难选）+「选日期与月份重合」，摊 3 方案后拍板 **A 月历并入月份 Tab**：删 r203 全屏 Dialog，`MonthCalendarCard` 内联月份 Tab 顶部；手势三态（点一下单日 / 长按拖框范围 / 普通滑动滚列表——修掉实测踩中的滚列表误写 scope）；框选立即写回、未点整月也能开始整理整个范围（DeckScreen 虚拟图集 imagesOverride）；时间行 RANGE 可清 chip；封面视频两修（视频 URI 过不了 BitmapFactory → 只取图做封面、纯视频天角标独立）；范围筛空月历仍在。GATE **736/0/0/8**、dex 242/157/175、aapt2 191/0.53.43。深浅双主题全链路实测。真机目视拖选手感待做。
- r202 已于 2026-11-05 出货：`两清-r202-查看器处置手势动画-0.53.41.apk`（spec 202）· **本轮**。
  · 用户报障「查看器打开具体图片，上滑删除、下滑归类缺少动画过渡，不自然；手机独有清单上滑删除没有提示，没和手机图集保持一致」。按 §10 第 8 条摊开 4 问，拍板：**补拖动中绿/蓝提示条 / 跟手 + 飞出淡出（复用牌堆同款）/ 统一组件层覆盖所有查看器 / 归类弹窗前后加轻过渡**（删完 Toast 与撤销条、空 URI 静默问题**不在本轮授权范围**）。
  · **根因三条**：① `SwipeableViewerOverlay.kt:614/641` 提示条只判 `onDeleteImage/onClassifyImage`，手机独有清单走 `onDeleteEntry/onClassifyEntry`（`CollectionPages.kt:425/432`）→ 手势触发却无提示；② `swipeHint` 只驱动提示条 alpha，松手先归零再立即 invoke，调用方瞬间改列表（`AlbumViewScreen.kt:371-373` / `CollectionPages.kt:428`）→ 图片啪地跳页；③ `pointerInput` key 漏远端回调。
  · **落地**：新增纯函数 `ViewerSwipePolicy` + 10 单测；`SwipeableViewerOverlay` 用 `canDeleteCurrent/canClassifyCurrent` 按当前页判能力、`hintProgress` 110ms 平滑收尾；拖动 0.35 阻尼跟手 + 最多 8% 缩放，松手过阈值后 220ms 飞出/缩放 + 180ms 淡出**结束才 invoke**，未过阈值 spring 回弹；`isDisposing` 防重入；视频页只走布局层 `offset`、跳过 graphicsLayer（r195 SurfaceView 红线）。`AlbumPickerDialog` 加 160ms 淡入 + 48px 上移。
  · **设备实测**（emulator-5554，深浅各一遍，全程未执行任何删除/归类）：分步 `motionevent` 注入 200px 上滑（手指仍按下）→ 蓝色图片**上移约 60px、缩小约 8%**，与 `dragOffset(200)=70px`/`dragScale(200)=0.92` 吻合；修复前同样操作图片纹丝不动。用「MOVE 回原点再抬手」抵消 totalY，回弹归位、页码仍 5/5。下滑过阈值只弹「归类到图集」窗并按 BACK 关闭。视频页短拖动画面正常、未黑屏。截图 `.shots/r202_*`。
  · 门禁：GATE PASS **717/0/0/8**（+10）、全量 dex `DeckScreen` **242 不变** / `SwipeableViewerOverlay` **112**、`aapt2` **189/0.53.41**。真机按装机新规主动装 189（只 install、未点 UI）。
  · ⚠️ **未目视**：手机独有清单该页（模拟器 `PHONE_ONLY` 0 条结构性熔断、真机前台是小红书按 §9.2 停手）；其修复由代码条件 + 单测远端页用例覆盖。
- r201 已于 2026-11-05 出货：`两清-r201-开App自动扫描-0.53.40.apk`（spec 201）· **上一轮**。
  · 用户报障「开 App 就该自动在后台扫手机和 NAS；实况/屏幕录制灰的选不了」。按 §10 第 8 条摊开 4 问，拍板：**冷启动自动跑 + 缓存够新跳过 / chip 可点且显示进度 / NAS 首次必扫沿用 15 分钟节流 / NAS 自动扫限 WiFi**。
  · **手机侧**：`MediaFeatureScanPolicy`（纯函数：没扫过 / 张数变了 / 超 6h / 时钟倒拨 → 扫，池子空不扫）+ 8 单测；`MainActivity` 用 `featurePoolVersion` 等**照片 + 视频都落地**才触发，`warmUp()/meta()` 读完再决策；手动按钮与自动扫描共用 `scanMediaFeatures(auto)`；`if (pool.isEmpty()) return` 改成写 `note` 说明「媒体库还没就绪」，不再静默。
  · **chip / 回填**：`ScopeChip` 的 `enabled` 灰态整条删掉，两枚 chip 恒可点；没结论时 hint「扫描中 N%」/「待全库扫描」；`FeatureScanUiState.scanVersion` 让 `produceState` 在「张数没变但缓存换了」时也重算，选中态自动回填。进度条复用页内既有 `LinearProgressIndicator`。
  · **NAS 侧**：`NasAutoScanPolicy`（WiFi 且非计费 + 沿用原节流/首次必扫）+ `NasAutoScanNetwork`（`ConnectivityManager` → 两个布尔）+ 8 单测；`autoScanIfNeeded()` 跳过不写 `lastScanAtMillis`，下次冷启动仍重试；Manifest 加 `ACCESS_NETWORK_STATE`；设置页文案补「只在 WiFi 下自动扫，手动刷新不受限」。手动刷新 / 下拉刷新 / r200 Worker 零变化。
  · **设备实测**（emulator-5554 / mock NAS 8645 假数据 / 全程只读）：冷启动 `shouldScan=true` → `scan_meta` 0→1 行（13342 项 / 2905ms），chip `enabled=true clickable=true`、点「实况」即选中；二次冷启动 `shouldScan=false` 不重扫；NAS A/B：关 WiFi `wifi=false metered=true` 报告 **7 行不变**，恢复 WiFi 报告 **7→8 行**、`last_scan_at` 更新。深/浅各截图（`.shots/r201_*_scope.png`）。验后假凭据临时文件删除、主题恢复深色、WiFi 开。
  · **代价模型更正**：本机深扫不读文件字节、不联网（只读 MediaStore 两表列 + 文件名 hints）；§13 旧文「读全库内嵌元数据」按此更正。
  · 门禁：GATE PASS **707/0/0/8**（+16）、全量 dex `DeckScreen` **242 不变**、`aapt2` **188/0.53.40**。
  · **真机实测（21:56）**：冷启动 `shouldScan=false`（缓存 29044 项够新，按设计跳过）、`NasAutoScan wifi=true metered=false throttle=true`；两枚 chip `enabled=true clickable=true`，点「实况」蓝色选中并筛出 9635/30/3/1/1 张；「重新扫描」29044 项 **590ms / 命中 9678**。截图 `.shots/r201_device_*.png`。⚠️ 未目视：「扫描中 N%」瞬时帧（真机重扫仅 590ms 也没抢到）、真机深色主题（未改用户系统主题，模拟器深浅已验）。
- r200 已于 2026-11-05 出货：`两清-r200-NAS批次收官-0.53.39.apk`（spec 200）· **上一轮**。
  · 用户「把Nas批次还没有做完的一起弄了」。按 §10 第 8 条先摊 4 问：范围=**只做 ⑤④⑥**、④ 选 **WorkManager 真后台周期**、⑤ 扫描完成+大批差异且后台才发、⑥ **手动「继续上次」**。①增量同步用户明确不做，⑦选择性双向标了误删红线，②⑨ 未点名。
  · **④**：加 `androidx.work:work-runtime-ktx:2.9.1`（本机 Gradle 缓存已有）；`NasBackgroundScanWorker` 只调 `scanAndPlan`（PROPFIND 只读）+ 写本地缓存/历史 + 发通知，**绝不调 apply/execute/rebase/cleanBacklog**；`NasScheduleManager` 管唯一周期任务（6/12/24 小时、可选充电/非计费网络）；允许时段由 Worker 启动时用 `NasSchedulePolicy.isWithinWindow` 二次判（跨午夜、全天）。设置页「后台周期扫描」组复用既有构件。
  · **⑤**：`liangqing_nas_scan` 渠道；扫完一条带结论与四类差异数，差异 ≥50 再补一条；只由后台 Worker 发；Android 13+ 打开开关时请求 `POST_NOTIFICATIONS`，拒绝不影响扫描；设置里可关。
  · **⑥**：`SyncExecutor` 加 `onActionDone` 只对真动了文件的动作逐身份记键；只存「已完成键+总数+起始时刻」，**不序列化旧 SyncPlan**；续时重新扫描再跳过已完成键；24h TTL；用户不点「继续上次」执行行为零变化。
  · **设备实测**：打开开关后 `JOB #u0a218/0 / SystemJobService / Requires: charging=true` 已排期；`cmd jobscheduler run -f` 强制跑 → logcat `Worker result SUCCESS`、`nas_scan_report` **4→5 行**、通知两条（「NAS 后台扫描完成」+「发现 2791 项差异待核对」）、渠道建成；全程只读。按 §11 注入断点状态显示「上次执行到 3/8，点此继续」卡片，验后还原（checkpoint 键 0、后台开关关、含凭据临时文件已删）。**深/浅各两张截图**。
  · 门禁：GATE PASS **691/0/0/8**（+17 条）、全 dex `DeckScreen` **242 不变**、`aapt2` **187/0.53.39**。
  · ⚠️ **真机掉线未装 187**（仍是 186）；真机后台任务准时性、通知观感、真实中断续传均未验。
- r199 已于 2026-11-05 出货：`两清-r199-目录健康检查-0.53.38.apk`（spec 199）· **上一轮**。
  · **用户拍板**：⑧ 目录健康检查挂进 r198 历史明细逐目录展开；名单用**显式 Room Migration 3→4** 持久化（保住旧历史）；真机出货后装 186；附带修文档漂移、清代码卫生、评估旧设计稿。
  · **落地**：`NasScanReportRow` 加 `prunedDirs`/`problemItems` 两列（换行分隔、上限 500）→ `liangqing-nas-cache.db` 版本 3→4，写 `MIGRATION_3_4` 两条 `ALTER TABLE`（`NOT NULL DEFAULT ''`）并 `.addMigrations()`；`recordScanReport()` 落 `proposal.prunedDirectories` / `scanProblems`；`NasHistoryScreen` 明细加二级展开「目录核对」。纯函数 `encodeList/decodeList/directoryDetails` + 6 条单测。
  · **迁移实测（关键物证）**：装前手工插 1 行旧 v3 报告，装后 `user_version 3→4`、**装前 3 行全部保住**、新列存在且旧行空串、冷启动新增的 id=4 写入 `/lqshare/Backup/Albums/Camera` 与 `/lqshare/Backup/Albums/相机`。探针行验后删除。
  · **三态补正**：第一版把「0 项且名单为空」误标「旧记录没有名单」，改成只有「数量 > 0 却没名单」才标；补反面单测后重跑全量门禁。
  · **代码卫生**：r187 不可达确认弹窗 + `onDeleteEmptyClick/onDeleteEmptyAlbum` 参数链与 MainActivity 回调整条清除；r161 遗留 4 文件 6 个零引用符号 + 连锁 AGSL 常量/imports 删除。全项目复扫另见 3 个历史零引用符号，未动（spec 199 有名单）。
  · **文档漂移**：本轮把 §0.1 / §4 / §8 / §12 / §13 从 r196/657/608 全部对齐到 r199/674/186。
  · **门禁**：GATE PASS **674/0/0/8**（+6）、全 dex `DeckScreen` **242 不变**（`AlbumContentView` 212→214）、`aapt2` **186/0.53.38**；**浅色 + 深色各截图**目录核对展开态；真机已装 186（只 install、未点 UI）。
  · ⚠️ **未实测**：真机上 ⑧ 界面与 r175–r198 大批待验项仍未目视（用户手动），见 §8 表。
- r198 已于 2026-11-05 出货：`两清-r198-同步历史报告-0.53.37.apk`（spec 198）· **上一轮**。
  · **用户拍板方案 A**（我摊开三条：A 纯历史列表 + 明细 / B 报告页加 7·30 天趋势折线 / C 只在同步页内嵌一张「本轮报告」卡）—— 做 ③同步报告/历史，不做图表、不做单卡。
  · 动机：清单缓存是**整表替换**的，`nas_backlog_item` 只留最新一份；「昨天为什么整批熔断」「这周哪天多出 300 项」事后查不到。
  · 落地：`liangqing-nas-cache.db` 新增 `nas_scan_report`（**版本 2→3**），每轮扫完记 scopeKey/时间/结论/两侧总数/对齐/四类差异/隔离区/扫过与跳过的目录数/读不出来的项数/原因；留最近 200 条、界面读 120 条。⚠️ **取舍**：这个库配了 `fallbackToDestructiveMigration`，**以后再改这张表结构会把历史一起清掉**（已写进实体与 DB 注释）；历史是辅助不是基线，接受。
  · 写点在 `scanAndPlan()` 里 `withClient{}` **之后**：`withClient` 把异常吞成 `Failed`，只有回到外层才知道这轮拿没拿到结论；失败那轮 `proposed` 还是上一轮的，一个数字都不能采信，只留原因。
  · **定性只判一次**（`NasScanReport.outcomeOf`：`plan.abort` + `backlog.block` + `scanProblems`）。设备实测抓到一条设计漏洞：mock 这轮 `plan.abort=null`（没有可执行动作，引擎不叫熔断），但 `backlog.block=MATCH_RATE_TOO_LOW`、匹配率 0% —— **只看 abort 会把「两侧从未对齐的一轮」记成「正常」**。第一版确实错了（DB id=1 是 `OK`），加上 block 后同一轮记成 `BREAKER_SCALE`（id=2），反面单测已补。
  · 三态照旧：`quarantineCount` 默认 `-1` = 还没数过 → 界面写「隔离 未知」，不写 0 也不写 -1。
  · UI：`NasHistoryScreen`（新）复用 `SettingsGroup`/`SettingsItem`/`LqFont`/现有配色，不新造构件；入口在 NAS 同步页「清单与隔离区」，右侧显示「N 轮」；路由 `AppScreen.NAS_HISTORY`，parent=NAS_SYNC、背景=nasSyncContent。
  · 设备实测（mock NAS 8645，只读）：DB 冷启动自动扫描落 2 行；id=2 `BREAKER_SCALE` / `nasTotal=228 / phoneTotal=2563 / aligned=0 / nasOnly=228 / phoneOnly=2563 / dirsVisited=1 / dirsPruned=2`；入口显示「2 轮」。**深色 + 浅色各截图**：列表页、展开明细页都正常（熔断那条橙色、明细含「结论 规模熔断 / 隔离区 未知 / 目录 扫 1 个 / 跳过 2 个未变」）。
  · 门禁：GATE PASS **668/0/0/8**（+8 条 `NasScanReportTest`）、`assembleDebug --rerun-tasks` 全量、全 dex 最高 `DeckScreen` 242 不变、aapt2 **185/0.53.37**、模拟器已装。
  · **当时未做**：⑧ 目录健康检查 —— 本轮只把三个目录计数存进历史，还没有逐目录可展开核对（原计划就挂在明细里）；⑤⑥ 仍按批次排。真机未验。**→ ✅ ⑧ 已由 r199 完成（见上，含显式 Migration 3→4 与逐目录展开）**。
- r197 已于 2026-11-05 出货：`两清-r197-探针结论键对齐与落库回执-0.53.36.apk`（spec 197）· **上一轮**。
  · 用户批准「在模拟器上启用 NAS 同步进行测试」。启用后点「扫描并预览」直接报「还没配好 NAS 地址、账号或共享路径」—— 查 prefs，`liangqing-nas.xml` 里**只有 `nas_enabled` 一个键**，这台模拟器根本没有凭据，真 NAS 连不上。
  · 为了把 r196 那条链真跑一遍，补 **本地 mock WebDAV**：`tools/mock-nas/server.mjs`（纯内存虚拟树；Basic 认证 + `Depth:1` PROPFIND + `Range` 206 + MOVE/MKCOL/DELETE，本轮一个写操作都没点）。232 项合成素材含 `MVIMG_*` 40、尾部真有 MP4 的大 jpg 60、尾部干净的大 jpg 80、<1MB 20、png 10、录屏命名 mp4 4、`Camera/` 12、中文子目录 `相机/微信图片_*` 6。**全是假凭据，仓库不落任何真凭据。**
  · 实测（emulator-5554，只读）：扫描 NAS 232 项 / 新索引 228 / 跳过 2 个未变目录 / 中文目录逐级列举通过；探针 **已测 146 / 146 · 命中 63 · 拉不到 0**（Range 206 与尾部判定全通）。**43% 这个命中率是我造数据造出来的，不代表真 NAS** —— 真 NAS 探针池实测 10734 项，命中率仍待真机一次抽样自检，**C1/C4 继续押后**。
  · **定位并修一条 r196 的静默失效**：写侧按**裸 URL** 存 `nas_content_feature`，读侧查 `nasFeatureKey(url)` = `nasurl|<url>` —— 两边各自都"成功"，合起来永远查不到。证据：库里 147 条 key 全是裸 URL；按 `nasurl|...` 手工插一条并重启后，探针仍把这 1 项当"没测过"（回执 `wrote=146` 而非 145）。后果：r196「存'测过但不是'以免重拉」整条设计没生效，每次开机重拉 146 段尾部字节。
  · 改动：① 写侧统一走 `nasFeatureKey`；② `recordNasVerdicts` 写后**读回条数**并返回；③ 自检文案加「已入库 N 条」，N 小于本轮测出数就明说「结论没写进去，重启后要重测」；④ 一行 `NasProbe` 日志（wrote/stored/db 路径，只在手动自检时打）；⑤ 新增 `NasFeatureKeyContractTest` 3 条（含反面用例「裸 URL 存进去等于没存」）。复验：`wrote=146 stored=146`，146 条 key 全部带前缀、命中 63。
  · ⚠️ **未验（诚实）**：「重启进程后不再重复测」这一项目视当时**没做到** —— 收尾时模拟器输入彻底失联（截图 8:08→8:12 画面完全不变，三次点按钮都没触发）。读侧当时只有代码+数据论证（键格式已与库里实际存储对齐；`warmUp()` 在 `MainActivity:499` 启动路径无条件调用）。→ **r198 已补验通过**：全新进程后点抽样自检直接显示「没有需要测的项」，且没有新的 `NasProbe` 写入日志（详见 §8 V1）。
  · ⚠️ **另一条查不实、如实挂着**：r196 两次全新进程跑完探针后 `nas_content_feature` 都是 **0 行**，连 WAL 都没被碰过（主库 06:26、wal 0 字节 06:26），本轮同样数据却写了 146 行。两处差异只有「写后读回那条 COUNT」与「我用外部 sqlite3 手工插过一次（会触发一次 checkpoint）」，都不能排除 → **根因未定位**。真机装 r197 后若自检显示「已入库 0 条」，说明写入侧另有问题，这条回执就是为那种情况准备的。
  · 门禁：GATE PASS **660/0/0/8**（+3 条键契约测试）、`assembleDebug --rerun-tasks` 全量、全 dex 最高 `DeckScreen` 242 不变、aapt2 **184/0.53.36**、模拟器已装。
- r196 已于 2026-11-05 出货：`两清-r196-NAS实况识别-0.53.35.apk`（spec 196）· **上一轮**。
  · 用户问「扫描 NAS 能不能连 NAS 里的实况/录屏一起扫」。查清三点：判定主信号本来就是**命名/目录**（`burst_id`/`photo_burst_ids` 实测在 API 33/36 不是合法列）；但清单页只按**本机 URI** 查结论，「NAS 独有」在手机上没副本 → 整批 null，哪怕文件叫 `MVIMG_20250712_123456.jpg`；远端没有归属应用列，**录屏只能认命名**。
  · 只读查 App 自己的 NAS 快照表量级：30259 项里命名立刻认出 **10183 张 MVIMG_\***；jpg/jpeg 候选 28965、命名判不出 18783、其中 >1MB 10734；`MVIMG_*.mp4` 与同名（图+视频）配对都是 **0** → **方案 B 否决**。
  · 落地（用户拍板 A 全量接线 + C1/C4 + 先探针 + ③ 统一参与筛选）：`NasMediaFeatureRules`（三态纯函数，命名命中优先于探针否定；候选未测=null；png/视频=否）、`NasLiveResolver`+`NasTailProbe`（缓存键=下载 URL；只拉尾部 64KB、**只认 206**，服务器忽略 Range 回 200 就放弃）、`MotionPhotoTail`（`ftyp`+视频 brand 或 XMP `MicroVideo`）、Room 新增 `nas_content_feature`（版本 2→3，这张**要存"测过但不是"**，否则每次浏览重拉同一批尾部）、三处清单 entries 改成本机结论优先再命名/内容、角标与筛选自动跟随、NAS 同步页加「抽样检测实况（200 项）」按钮。
  · ③ 的边界（如实）：NAS 条目进牌堆走 `DeckMediaSource.filterByKinds`，**按清单类筛、不按媒体类型筛**（既有行为），所以 NAS 侧实况筛选落在四清单页那一层，本轮已接。
  · 门禁：GATE PASS **657/0/0/8**（+14 条 `NasMediaFeatureRulesTest`）、全 dex `DeckScreen` 242 不变、aapt2 **183/0.53.35**、模拟器已装。
  · ⚠️ **设备目视没做到**：模拟器上 NAS 同步是**关闭**状态，设置页只渲染「启用 NAS 同步」那一行，探针按钮所在的同步结果区根本不出现；要验得先启用并跑一次 30k 项扫描，而这台模拟器连的是**真 NAS** —— 启用+扫描虽只读，仍等用户点头（或真机装包后他自己看命中率）。C1/C4 按约定**等命中率出来再开**。
- r195 已于 2026-11-05 出货：`两清-r195-查看器视频整屏与NAS段扫描-0.53.34.apk`（spec 195）· **上一轮**。
  · **用户从上一轮摊开的方案里点名**：第 7 条方案 A（查看器视频页整屏、保留「1 / N」）、第 6 条方案 A（NAS 段改真扫 NAS）；NAS 完善做 ③⑧⑤⑥、**不做 ① 增量同步**（NAS 自带 App 已有）。
  · **查看器视频页**：当前页是视频（本地 `isVideo` 或远端 `isViewerVideo()`）时 Pager 走 `fillMaxSize()`，不套 `graphicsLayer/size/clip`；页内视频分支同样跳出「按比例算出的 box + 缩放图层」（`ViewerOverlay.kt:506` 早已定案 SurfaceView 进带变换图层会黑屏，查看器这条路径此前仍在套）。照片页走未改动的 else 分支。实测 bounds：控制栏从 `y=2168..2231`（贴框底）→ 竖屏 `y=2288..2351`（整屏）/ 横屏 `y=1462..1525`（画面+控制栏一块居中）；「关闭」`[953,189][1023,242]`；「1 / 5」保留；翻页 1/5→4/5 每页正常、无黑屏。深浅各截图。
  · **整理范围 NAS 段**：那颗按钮此前调 `scanMediaFeatures()`（本机深扫，链路 `AlbumCleanupScopePage:307 → DeckScreen:1831 → MainActivity:507`，全程不碰 NAS），现 NAS 段换成「扫描 NAS」→ `nasViewModel.scanAndPlan()`（只读 PROPFIND + 对账，不执行）；深扫行只在图集/月份段显示，「实况/屏幕录制」chip 在 NAS 段的置灰提示改成「需先在图集/月份段扫描」。图集/月份段的「扫描全库」bounds `[844,1042][985,1105]` 复验仍在 ✓。
  · **顺带**：抽屉让位高度收成 `ViewerInfoSheetHeight = 380.dp`（此前一边 380 一边 360）；`ViewerOverlay` 补传 `onRequestFullscreen`（fullscreen 状态与 `LandscapeFullscreenEffect` 早有，只是没接回调 → 那枚「全屏」一直不渲染）。
  · **门禁**：GATE PASS 643/0/0/8（本轮无新增单测）、全 dex 最高 `DeckScreen` 242 不变、aapt2 **182/0.53.34**、模拟器已装。
  · ⚠️ **未验三条（诚实记录）**：① NAS 段「扫描 NAS」按钮 —— 模拟器没有可用 NAS 结论时段装控件只出 全局/图集/月份，NAS 段不出现（`showNas = nasBacklogCounts != null`），只做到编译 + 分支核对；② 牌堆大图「全屏」按钮 —— 模拟器牌堆批次里没有视频卡；③ 照片页未重拍截图（else 分支未动）。
- r194 已于 2026-11-05 出货：`两清-r194-查看器图视频混排-0.53.33.apk`（spec 194）· **本轮**。
  · **用户报障**：「目前图库的查看器依然不能图片、视频混在一起查看」——「依然」是准确的：r193 只改了池子/渲染/一条计数查询，**图集取条目那条查询（`getImagesByBucket` 只查 `MediaStore.Images`）一个字没动**，所以相册详情页与系统相册页永远拿不到视频。
  · **改法**：新增 `getMediaByBucket`（照片+视频按同一列归并）接进两页；计数规则收成一条纯函数 `BucketMedia.withVideoCounts`（只给已在列表里的图集补张数、封面仍照片、纯视频文件夹不冒成图集，首屏与操作后刷新两条路径从此同一规则）；身份键全落到 URI（去重/存在性/筛选回表/LazyGrid key/Coil 缓存键/弹窗封面）；`queryImageFromUri` 三处硬伤一起修（视频表没 `ORIENTATION` 列 → 整条被丢掉、不读 MIME 就当照片画、`DATE_MODIFIED` 没乘 1000）；视频归类打通（`mediaCollectionFor` 按类型选表 —— 实测系统直接拒绝把视频 MIME 插进 Images 集合、`getMimeType` 原来把 .mp4 落到 `image/jpeg`、查重查对应表、`getAllMedia()` 让按 key 取条目不再「找不到选中的照片」）；文案收成 `AlbumCountLabel`；视频瓦片抽成共用构件 `VideoTileFrame`。
  · **实测（深/浅各一遍）**：探针图集 `DCIM/lqMix`（2 照 + 2 视）改前瓦片「2 张」/页头「2 张照片」/查看器「1 / 2」→ 改后「4 张」/「2 张照片 · 2 个视频」/「1 / 4」，宫格 4 格里 2 格视频首帧 + 角标，翻页 3/4（照片）↔ 2/4、1/4（视频，控制栏起）双向通。真实图集 `Camera`（1 照 + 4 视）：「1 张照片 · 4 个视频」、5 格 4 视频、5/5↔4/5↔3/5。复制视频 → Videos 表新行 `lqmix-c.mp4 @ DCIM/Camera`；照片+视频一起移动 → 系统弹「Allow 两清 to modify **2 items**?」后两条 `_id` 不变地换目录。探针行/文件已删净、主题还原。
  · **门禁**：GATE 643/0/0/8（+15 条：`BucketMediaTest` 10、`AlbumCountLabelTest` 5）、assembleDebug 全量、全 dex 最高 `DeckScreen` 242 不变 / `AlbumContentView` 214、`aapt2` **181/0.53.33**、模拟器已装。
  · ⚠️ **未验**：系统相册页模拟器无入口（该 AVD 无系统相册分区）；真机 601 视频 / 17 图集观感 + 首屏张数跳变待目视。
- r193 已于 2026-11-05 出货：`两清-r193-视频照片混排-0.53.32.apk`（spec 193）。
  · **用户需求**：查看器里「视频、照片放到一起，可以同时查看」。此前相册宫格刻意排除视频（照片/视频两张表 `_ID` 各自自增、已实测同号）。
  · **改法（三处）**：① `photosForAlbums` 不再滤视频（id 串号已由宫格 key 改 uri 基 `image.key` 化解）；② `PhotoGridItem` 视频分支 = `MediaMetadataRetriever` 首帧 + 居中播放角标（复用回收站视频瓦片方案），视频不给「设为封面」；③ `getAllBucketsWithInfo` **合并视频表计数**（否则「瓦片 5 张点进去 7 个」，提前堵住计数类报障第三形态）。
  · **门禁**：GATE fast 628/0/0/8、assembleDebug 全量、全 dex 无函数超 250、`aapt2` **180/0.53.32**、模拟器已装。
  · ❌ **本轮是半成品**（用户次日回「依然不能混排」）：条目来源仍是 `getImagesByBucket`（只查图片表），
    所以视频根本进不了相册页；而 `getAllBucketsWithInfo` 那条计数合并**首屏根本不经过**
    （首屏用 `loadAllData`），还会把纯视频文件夹建成图集条目 —— 两条路径规则不一致。两处都在 r194 收口。
- r192 已于 2026-11-05 出货：`两清-r192-手机独有下滑归类-0.53.31.apk`（spec 187）。
  · 手机独有查看器补下滑：`onClassifyEntry` → `toRecycleImageFile()`（uri 与 `getAllImages()` 的 key 同源）→ `AlbumPickerDialog` → `copyImagesToAlbum`（与相册页「复制到图集」同链路，Toast 反馈）。新参数 `onClassifyToAlbum`/`albums`。
- r190 已于 2026-11-05 出货：`两清-r190-NAS清单分组-0.53.30.apk`（spec 186）。
  · **NAS 四清单按天/月/年分组**：`GalleryGrouping.groupByTime`（时间戳先经 `normalizeMillis` 纠偏，null 归「未知时间」、不猜日期；按输入顺序切组守恒）+ `BrowserItem.isHeader` + `MediaBrowser` 宫格/列表双模式整行标题 + `CollectionScreen`「分组」chip。**+4 单测**。
- r189 已于 2026-11-05 出货：`两清-r189-回收站网格统一-0.53.29.apk`。
  · 用户报「回收站选中圆圈位置没和其他查看器统一」→ 根因是网格规格不同（回收站 16dp 边距/12dp 缝隙 vs 相册宫格 4dp/2dp），统一到相册规格。**注**：圆勾本身（TopStart + 6dp + 24dp）两处代码本就一致，差异全在网格几何。
- r188 已于 2026-11-05 出货：`两清-r188-手机独有查看器手势-0.53.28.apk`（spec 185）。
  · 组件层加 `onDeleteEntry`/`onClassifyEntry`（RemoteViewerEntry 版，按当前页本地/远端分流）；手机独有上滑 = `onDeleteBatch` 同款软删 + `viewerRemovedKeys` 立即摘除（回收站过滤要下次扫描才反映）。NAS 独有/大小不同不接（NAS 侧删除 = 镜像删除危险区）。
- r187 已于 2026-11-05 出货：`两清-r187-菜单合并-0.53.27.apk`（spec 184）。
  · 用户拍板合并：相册 ⋮ 菜单删「从列表移除」（与「隐藏相册」同一 `hideAlbum` 调用），保留后者（确认弹窗 + 图库「显示隐藏」可恢复）。其确认弹窗成不可达死代码，**留 Edit 手工清**。
- r186 已于 2026-11-05 出货：`两清-r186-分组年份单位纠偏-0.53.26.apk`（spec 183）。
  · **用户真机截图报障**：Screenshots 相册（6313 张）按天分组出现「58814-03-18」「58813-05-10」等一串数字年份。根因 = 部分截图时间戳存**微秒**（2026 微秒 ≈1.79e15，当毫秒解析即 58814 年）。`GalleryGrouping.normalizeMillis` 统一纠偏（<1971 按秒 ×1000 / >2101 按微秒 ÷1000 / 正常不动），**+4 单测**。用户强调「年份问题出现过好几次」——这是第三个变种（r121 EXIF 天文数字 / epoch 0 / 本条的单位错），现统一收口于此函数。
- r185 已于 2026-11-05 出货：`两清-r185-删除弹窗文案如实-0.53.25.apk`（spec 182）。
  · 相册删除确认弹窗写「此操作将永久删除图片，无法恢复」，而 r174 起实际走软删（可还原）→ 文案改为「确定要把选中的 N 张图片移入回收站吗？移入后可在回收站还原」。纯文案，行为零改动。
- r176 已于 2026-11-04 出货：`两清-r176-回收站自检条移除-0.53.19.apk`（spec 176）· **交接轮**。
  · **删掉回收站首屏常驻诊断条**：`RecycleBinScreen` 的「『彻底删除 → 经系统最近删除』到底成没成，点右边查一下 / 自检 / 重新检测 / 展开清单」整块 `Column`，连同 `trashCheck` / `trashCheckRunning` / `trashCheckExpanded` 三个状态、只服务于它的 `rememberCoroutineScope` 和 import 一起清掉。
  · **保留诊断能力**：`SystemTrashCheck` 类、`CrashLog` 的「诊断信息」导出、`MainActivity` 写 `lastAttempt` 的逻辑都在，只是不再占首屏；删除链路一行未改。
  · **新规矩落地**：用户 23:04 收窄验收口径 —— **只有涉及 UI / 界面的改动才浅色 + 深色各测一遍，其他不需要**；已同步到 `.workbuddy/skills/liangqing-dev/SKILL.md`、本文件 §0.1 / §9、新建的 `.workbuddy/memory/MEMORY.md`。
  · **机器门禁**：`gate.sh` PASS（**608/0/0/8**）、全量 dex `DeckScreen` **242 不变**、`aapt2` **167 / 0.53.19** 与源码一致。
  · ⚠️ **本轮按用户明确要求不做实机验证**：「这次删了就不测试了，我手动测试」→ 未装机、未截图、未跑双主题；真机仍是 165，未装 166/167 → 第 8 节表标「用户手动」。
- r175 已于 2026-11-04 出货：`两清-r175-删除成功诊断长条移除-0.53.18.apk`（spec 175）。
  · **用户截图报障**：回收站删照片后屏幕下方一条黄色长条 Toast「刚删 N 项（移入系统最近删除）：系统最近删除 X → Y；★…」，不实用 → 删掉。
  · **根因**：`MainActivity.commitTrashDelete` 成功后把 `SystemTrashCheck.lastAttempt.summary()`（开发自检结论）用 `LENGTH_LONG` Toast 弹给用户。删除去向 / 系统授权框 / 回收站移除逻辑一行未改。
  · **改法**：新增纯函数 `TrashDeleteFeedback.toastMessageOrNull(success, count)`（成功 `null` 静默、失败保留原文案「删除未完成，N 项仍留在回收站」），回调统一走它；`lastAttempt` 与 1.2s 计数保留供 `CrashLog` 诊断信息导出；「旧版本遗留、文件已不在手机上」那条提示保留。
  · **实测**：`gate.sh` PASS（**608/0/0/8**，+5 条 `TrashDeleteFeedbackTest`）、全量 dex `DeckScreen` 242 不变、`aapt2` 166/0.53.18；模拟器播种 2 张 `lq-r175-*` 探针，**深/浅各完整删一张**（含系统 `Allow 两清 to move this photo to trash?`），在 Toast 应出现的 2.5s / 4.5s 各截图：深色 2→1 项、浅色 1→0 项，两主题底部均无长条、`dump` 无「刚删」文本，两张截图字节完全相同。探针与 `recycle_bin.json` 已还原、主题回深色。
  · ⚠️ **未实测**：真机仍是 165，未装 166；MIUI Toast 外观与 AOSP 不同，真机需再目视一次 → 第 8 节表。顶部那条常驻「自检」诊断提示**本轮未动**（用户只指定删底部长条）。
- r174 已于 2026-11-04 出货：`两清-r174-多选底栏浮层与选中角标统一-0.53.17.apk`（spec 174）。
  · **删除相册**：改「从两清列表移除」（隐藏、可恢复、不动照片），不再走 `File.delete()` 删公共目录（Android 11+ 分区存储下必然失败）；菜单/弹窗文案同步说清后果，且不再只限空图集。
  · **NAS 四清单多选底栏**：`CollectionScreen` 根从 `Column` 改成 `Box`，底栏 `align(BottomCenter)` 浮在网格上 —— r173 只改了动画没改占位/浮层，这才是用户说「还是没统一」的根因。
  · **选中角标**：`RecycleBinItem` 从右下角圆点/方框改成与图库 `PhotoGridItem`、NAS 宫格同款的左上角 24dp 圆形勾选；多选时类型角标让位，遮罩统一 0.3。
  · **实测**：`gate.sh` PASS（603/0/0/8）、全量 dex `DeckScreen` 242 不变、`aapt2` 165/0.53.17；模拟器播种探针后**浅/深各一张回收站多选截图**（左上蓝圆勾 + 白空圆 + 浮层底栏），探针与回收站状态已还原。
  · ⚠️ **未实测**：真机当时切到别的 App 按 §9.2 停手，未装 165、未目视 NAS 四清单多选底栏、未执行「从列表移除」；模拟器结构性熔断也进不了 NAS 多选态 → 第 8 节表。
- r173 已于 2026-11-04 出货：`两清-r173-多选底栏统一与复制移动修复-0.53.16.apk`（spec 173）。
  · **多选底栏统一**：`CollectionScreen` 从「常驻渐变条 + 按钮凭空出现」改成与回收站/相册页同款
    `AnimatedVisibility` 滑入滑出；四清单 + 隔离区的 `actions` 去掉多余的 `BatchActionRow` 嵌套，颜色统一 `TabulaColors`。
  · **复制/移动到图集**：新增 `AlbumBatchResult` 计数与结果 Toast；移动先走
    `MediaStore.createWriteRequest` 整批写授权（复用 `onRequestDeletePermission` 的 launcher），授权后再执行，
    不再让 `RecoverableSecurityException` 被静默吞掉；新增 `albumContentRefreshKey` / `contentRefreshKey`
    让当前相册在成功后真的重读。`AlbumBatchResultTest` 7 条。
  · **实测**：单测 **603/0/8**（+7）；`gate.sh` PASS；全量 dex `DeckScreen` **242 不变**、`AlbumContentView` 212；
    `aapt2` 包内 164/0.53.16；模拟器三张 `lq-r173-*` 探针复现 —— 复制 `2/2` 成功（MediaStore 新增
    两份 491924 字节）、移动弹系统写授权框后 `1/1` 成功（`relative_path` 改到 `Pictures/Tabula/zzlqCC/`、
    当前相册 3→2 张、Toast「已移动 1 张到「zzlqCC」」）；浅/深各一张多选底栏截图，bounds 一致。
    探针已清理（0 行 0 文件）。真 NAS 全程只读扫描、未点执行。
  · ⚠️ **未实测**：真机当时在来电界面，未补装 164；NAS 四清单**多选态**在模拟器因结构性熔断进不去，
    双主题底栏观感待真机验 → 已进第 8 节表。
  · 同时落地项目级 skill `.workbuddy/skills/liangqing-dev/`（`SKILL.md` 短索引 + `gate.sh` 一条命令门禁），
    规矩不删、只降读取成本。
- ⚠️ **r131–r145 的包内部全是 `0.51.8 / versionCode 125`**（文件名与提交信息里的 0.51.9～0.52.11 从未写进构建文件）。
  想知道某个包真实是什么版本，用 `aapt2 dump badging`，别信文件名。
- r170–r172 已于 2026-11-04 **合并出货**：`两清-r170-172-NAS三簇收官-0.53.15.apk`（spec 170/171/172；
  用户「弄完了一起测试」，三簇 15 条一起改完才统一装机）。
  · **r170 静默失败与不可自助**：逐项放行（§4.5 承诺的增强：只放行勾中身份、完整性熔断仍优先、
    手机侧读空绝不串成删手机原件，6 条单测）；缓存态点了没反应改成可见 Failed + 重试；
    412 友好文案 +「只重试失败项」；隔离区畸形路径计数上报不再静默消失；`restoreMany` 限流真的 `withPermit`。
  · **r171 性能与流量**：快照表内容没变就不重写 3 万行；隔离区全树三入口共用 30s 缓存（动作后 invalidate）；
    `CarryIndex` 把剪枝回放降成二分且与旧结果逐项一致；单目录 40s 超时记进 problems 触发熔断。
    ⚠️「MediaStore 全量查 3 次」复核为**跨页面独立读取**而非同轮重复，加缓存会读到已删照片的陈旧数据，故未改。
  · **r172 状态与文案**：`lastSyncAtMillis` +「上次执行同步」；剪枝目录可展开名单（与计数同口径，有单测）；
    `SyncPhase` 五阶段不同忙态文案；Failed 保留清单 + 重试按钮；删掉「30 天可还原/手动清空」三处空头承诺
    与零引用的 `quarantineRetentionDays`。
  · 实测：单测 **596/0/8**（+19）；全量门禁 `DeckScreen` **242** / `NasSyncScreen` **153** 未涨；
    包内 163/0.53.15；冷启动 crash 空；**深浅各两张截图**（NAS 同步页 + 隔离区页）都正常；
    手动扫描期间抓到「扫描中…」、扫完「列 315 个目录」、图库段头「同步差异 · 12:07 更新」。
    真 NAS 上**只做只读扫描，没点任何执行**。
  · ⚠️ 只在特定失败态出现的四处 UI 未在设备触发（逐项放行 Dialog / 412 重试 / Failed 重试 / 路径异常提示），
    只有单测 + 编译 + 门禁证据；「上次执行同步」因从没执行过按设计不显示 → 全进第 8 节真机待验表。
- r169 已于 2026-11-04 出货：`两清-r169-拖动排序不再弹回与标签行收边-0.53.14.apk`（spec 169；
  **用户追加三条报障**：图库瓦片拖动自定义排序失效 / 标签管理拖动顺序不起作用 / 标签行首尾四角全圆不协调）。
  前两条**同一个根因**：r163 把"有手动锁"的锁内排序改成按 `usageScores` 排，而
  `getAlbumScores()` 只遍历**有归类记录**的图集 —— 纯拖动的人 `records` 为空、全员 0 分并列，
  稳定排序退化成 bucket 查询顺序；r167 让下拉刷新必过一次 `refreshAlbumsFromSystem`，于是拖完一刷新就弹回。
  **取证**：往模拟器播种 `order 0..4 = [zzlqA,Pictures,Camera,zzlqCC,zzlqBBB]` + 五条锁，
  改前实际显示 `[zzlqBBB,zzlqCC,zzlqA,Pictures,Camera]`（顺序被丢），改后显示播种顺序（A/B 同状态）。
  **修法**：抽纯函数 `albumsForDisplay`，锁内按 `Album.order`（`reorderAlbums` 写进元数据的那份），
  锁集合读 `lockedAlbumIds()`；不再拿使用得分当排序依据。第三条改 `TagOrderDraggableRow`：
  首行只切上两角、尾行只切下两角、中间 0dp、单行才四角，clip 与阴影仍共用 `rowShape`。
  **实测**：标签页 `draganddrop 7000ms` 真拖一次（首项 0→2 位）+ 图库瓦片 `5200ms` 真拖一次（0→1 位），
  两次都有 `Reordered 507 albums and set manual order lock`；**冷启动后顺序不弹回**
  （`Refreshed … locked=507`，5 张的 `zzlqBBB` 稳在第 3 位）；③ 浅/深各一张截图，首行严丝合缝。
  实验文件已备份还原（`locked=0`、顺序回张数倒序）。单测 **577/0/8**（+4），门禁 `DeckScreen` 242 /
  `AlbumTagManagementScreen` 157 均不变。⚠️ **尾行下两角没截到图**（507 行滚不到底）→ 第 8 节真机待验。
- r168 已于 2026-11-04 出货：`两清-r168-NAS安全三件套-0.53.13.apk`（spec 168；
  **用户拍板的 ④NAS 优化第一簇「安全三件套（误删链）」**，三件都先复现/先写红测试再改）：
  ① **手机侧规模熔断**：新增 `AbortReason.PHONE_SCALE_CIRCUIT_BREAKER`。以前只有 NAS 侧会熔断，
  手机侧读空（权限被收回 / `query` 返回 null 游标 / 媒体库重建）**算完整扫描**，于是把每一份 NAS 副本
  当成"手机删了"批量隔离。`SyncPlanner` 把"手机消失且有 NAS 副本"抽成 `goneWithNasCopies`，
  按 `max(scaleFloor, min(基线手机项 × scaleRatio, scaleCap))` 先判闸；出口是"修好手机侧重扫"，
  **故意不给「只重建基线」按钮**。`SyncPlannerPhoneSideFuseTest` 8 条。
  ② **部分失败不再整轮不提交基线**：`SyncExecutor` 原来是 `nasFailures.isEmpty() && commitObserved(...)`，
  而隔离区被扫描器排除 → 搬进隔离区的副本还留在旧基线里 = 下一轮凭空多出"NAS 消失" → 镜像去删手机原件。
  `SyncExecutorHalfStateTest` 先复现（计划里真出现 `MirrorNasDeletionToPhone(content://media/restored/…)`）再改。
  ③ **回收站授权整批**：`MediaStorePhoneDeleter` 只有一个 `pendingIntentSender`，执行器逐身份调用会互相覆盖，
  界面按总数报"待确认 N 项"而确认只处理最后一个身份；同步页还**从来没有消费过它**（`notifyConsentHandled()`
  全 App 零调用）。改成整轮一次 `moveToTrash(全部 URI)` + 结果卡补「去系统确认移入回收站（N 项）」按钮
  （复用「手机独有清单」既有形态，授权走 Activity launcher）。`SyncExecutorConsentBatchTest` 3 条。
  实测：单测 **573/0/8**；全量构建 dexdump 最高仍是 `DeckScreen` **242**；装机 161/0.53.13 冷启动无崩溃；
  图库下拉刷新**深浅各一遍**（深色 +1s 转 / +4s 收，浅色 `lt_2` 转 / `lt_9` 收，页面不下移）；
  NAS 同步页**深浅各一遍**并在真 NAS 上跑了一次**只读**扫描预览（「两端一致，无需操作」，上次扫描 08:36 落地）。
  ⚠️ **两处只有单测证据、没实机触发**：新熔断文案（模拟器那 2561 项与 NAS 匹配率 0%，`goneWithNasCopies`
  恒为空，**在这台机器上走不到那条闸**；拿 3 万张真实照片做删除实验是禁止的）；
  「去系统确认」按钮（本轮没执行任何删除，截不到图）→ 都进第 8 节真机待验。
- r167 已于 2026-11-04 出货：`两清-r167-下拉刷新拆开-0.53.12.apk`（spec 167；
  **用户报障⑤落地（拍板「拆开：圈只等相册，NAS 后台扫」）**：图库主页下拉刷新以前把
  `awaitScanSettled()` 也算进去，而相册那一半**根本没等**（`onReloadAlbums` 只是 `resumeReloadTick++`）。
  现在 `MainActivity` 用独立标志位 `albumReloadInFlight`（**不复用 `isLoading`**，那个会闪整屏加载态）
  + 挂起版 `onReloadAlbums`（`snapshotFlow … first { !it }`，外套 **15 秒保险丝**）；
  `onNasRefreshAwait` 参数**整个删掉**，NAS 改成只发起不等；
  NAS 清单段头在 `SyncUiState.Scanning` 期间显示**「扫描中…」**，四行走粘性结论不闪 0。
  实测（深色）：下拉后 1 秒圈还在、**3 秒已收**（改前这里要转几十秒）；段头「扫描中…」深浅色各 dump 到一次，
  圈收后 NAS 仍在跑（同步页「上次扫描」跟着更新、瓦片回填出真封面）。
  ⚠️ **浅色模式没重新计时圈时长**（模拟器卡在启动加载，两次抢拍都拍在启动态）→ 已进第 8 节真机待验。
  门禁 `DeckScreen` 242 不变、`AlbumsGridContent` 226→222；单测 559/0/8。
  ⚠️ 本轮自己抓到一次**忘抬版本号就装机**（APK 装完才想起还是 159/0.53.11），重抬 160/0.53.12 重新全量构建+重跑单测）
- r166 已于 2026-11-04 出货：`两清-r166-拖动阴影只跟封面与行圆角-0.53.11.apk`（spec 166；
  **用户浅色模式实拍报障**：长按瓦片抬起时罩住「名称 + N 张」的灰色矩形阴影框。根因是 r165 把阴影挂在
  **外层整列 `graphicsLayer`**（边界 = 封面+文字）上、只补了个圆角 shape，等于把矩形罩子改成圆角矩形罩子。
  重做：阴影移到**封面 Box**（本来就 clip 成 12dp），`AppAlbumGridCard` 加 `isDragging` 参数，外层只留位移/缩放；
  标签行那处改成**阴影与 clip 共用同一个 `rowShape`**（中间行实际是直角，r165 硬写了 16dp）。
  **浅色 + 深色各拍了四张截图**（41/42 瓦片、43/44 标签行）都干净。
  ⚠️ 本轮把「**任何视觉改动浅色+深色各测一遍**」立为硬规矩写进第 9 节开头与第 0.1 节。
  另外踩了一次 Edit 事故：插参数时把后面 4 个参数一起删掉了，靠立刻 Read 回看补回。
  单测 559/0/8；dexdump 全量 DeckScreen 242 不变、AppAlbumGridCard 107、TagOrderDraggableRow 74）
- r165 已于 2026-11-04 出货：`两清-r165-全App去水波纹与拖动阴影收形-0.53.10.apk`（spec 165；
  用户一句「一起就弄了」→ **全 App 按下反馈统一去 Material 水波纹 57 处 / 21 文件**逐点补
  `indication = null` + 独立 interactionSource（**先试的 `LocalIndication provides ripple(color = Transparent)`
  全局捷径实测无效**：设置行按下仍压暗 0x1C→0x19，M3 不认传入色，已回退 —— 全局开关也必须实测）；
  顺带 **P6** 给两处拖动抬起的 `graphicsLayer` 补 `shape = RoundedCornerShape(16.dp)`。
  实测：设置页行按下竖切与静置完全一致；点按仍能导航；`DeckScreen` 242 / `AlbumsGridContent` 226 /
  `SettingsScreen` 202 寄存器全不变。单测 559/0/8）
- r164 已于 2026-11-04 出货：`两清-r164-图集瓦片长按去灰块-0.53.9.apk`（spec 164；
  **图库长按瓦片不再出现矩形灰色色块**：根因是瓦片的 `clickable` 用了 Material **默认水波纹**，而它挂在
  未 clip 的整列 Column（封面+名称+张数）上 → 灰块从圆角封面溢到文字。改 `CategorizedAlbumsView.kt` 6 处
  （AppAlbumGridCard 两分支 / NasGalleryTile / CreateAlbumCard / SystemBucketRow / OtherAlbumsCard）
  为 `indication = null` + 独立 interactionSource，按下反馈只留 `lightTap`（与本 App 22 处既有约定一致）。
  **A/B 用"按下后 0.2 秒抢帧"**实拍对照（改前有块 / 改后无块），并复验点按仍能开相册、长按仍能进多选。
  单测 559/0/8；dexdump 全量 DeckScreen 242 不变）
- r163 已于 2026-11-04 出货：`两清-r163-图集默认按张数与长按拖动排序-0.53.8.apk`（spec 163；
  ① **全局默认排序改成按图集张数倒序**（退役"使用频率得分"分支，比较器集中到 `AlbumManager.defaultOrderComparator`），
  模拟器实测图库网格 bounds 行序 64→9→5→3→1→0；② **标签排序上下按钮改成长按行拖动**
  （`TagOrderDragState` + `TagOrderDraggableRow`，边缘自动滚动 + 让位弹簧），实测把 5 张的 zzlqBBB 拖到 1 张的后面，
  `album_usage.json` 的 `manualLocks` 按拖出顺序落盘、重启后仍生效，且图库网格同步跟随（全局）；
  3 「智能排序」整节退役 —— 4 个偏好此前**写了没人读**，只把保持天数改名 `manualOrderLockDays` 并真正接线，
  删 3 个死偏好 + 3 个死 composable + 死参数 `onRefreshAlbums` + 2 个死常量。
  单测 559/0/8（新增 `AlbumDefaultOrderTest` 4 例）；dexdump 全量 DeckScreen 242 不变 /
  AlbumTagManagementScreen 157 / TagOrderDraggableRow 66）
- r162 已于 2026-11-04 出货：`两清-r162-夜间白屏与瓦片字号-0.53.7.apk`（spec 162；
  ① **夜间冷启动不再闪白**：`Theme.TabulaV3` 此前没设 `windowBackground`、`res/values-night/` 整个不存在，
  深色只在 Compose 层决定 → 补 values/values-night 双色 + `Theme.TabulaV3.Light/.Dark`，
  `MainActivity.applyWindowTheme()` 在 super.onCreate 前按偏好定色。A/B 连拍实测：改前 7 帧 `RGB(250,250,250)`，
  改后 7 帧 `RGB(26,26,26)`；② **手机图集瓦片字号抬到 Body/Caption**（与 NAS 四格实测同为 63px），
  并实锤 r107/r111 的对齐基准 `AppAlbumCard` 是 `hideHeaders=false` 死路径。
  单测 555/0/8；dexdump 全量 DeckScreen 242 / DeckContent 159 / TabulaApp 166 不变）
- r154 已于 2026-11-03 出货：`两清-r154-图集批量操作面板-0.52.20.apk`（spec 154；
  **图集多选的「批量操作」从 Material AlertDialog 换成底部面板**（`AlbumBulkActionSheet`），
  保留屏蔽/隐藏两个复选与说明；模拟器已目视验收。⚠️ 附带一条门禁教训：**增量编译的 dex 会把
  `DeckScreen` 报成 254，`--rerun-tasks` 全量重编才是 243** —— 寄存器必须在全量构建上量）
- r153 已于 2026-11-03 出货：`两清-r153-回收站查看器统一-0.52.19.apk`（spec 153；
  **回收站查看器并入全 App 唯一查看器**：`SwipeableViewerOverlay` 新增 `actions` 槽，
  回收站改用统一查看器（Genie 入场 / 翻页 / 缩放 / 信息胶囊 / 视频），删掉自绘的
  `FullScreenViewer` + `RecycleBinImagePage`（约 550 行）。真机与模拟器均已验（含恢复动作）。
  单测 555/0/8；dexdump `RecycleBinScreen` 188 / `SwipeableViewerOverlay` 90）
- r152 已于 2026-11-03 出货：`两清-r152-批量动作栏统一-0.52.18.apk`（spec 152；
  **批量动作栏真正统一**：抽出 `BatchActionBar` 外壳（渐变底 + 导航栏留白 + 16/10 内边距），
  相册页、四清单、隔离区、回收站全部改用同一份；相册页图标由 Rounded 换成 Outlined；
  回收站的多选动作从**顶栏纯图标**移到底部渐变栏（还原 / 彻底删除），顶栏只留取消与居中计数。
  模拟器截图验收：相册页与回收站底栏文字 bounds 完全一致（y=2227..2290）。单测 555/0/8）
- r151 已于 2026-11-03 出货：`两清-r151-重置排序真持久-0.52.17.apk`（spec 151；
  **「重置标签排序」r117 的修复是假修**：只清手动锁、没清使用记录 → 排序按频率得分走，重置当帧生效、
  重启就弹回（模拟器实测 C→B→A → 重置 A→B→C → 重启又回 C→B→A）。新增
  `AlbumUsageTracker.clearAllUsageRecords()`（同步落盘）+ `reorderAlbums(..., lockManualOrder = false)`；
  确认弹窗文案补"和使用记录"。实测重启后保持 A→B→C、`album_usage.json` 记录 0。单测 555/0/8）
- r150 已于 2026-11-03 出货：`两清-r150-下拉刷新只留指示器-0.52.16.apk`（spec 150；
  用户第三次反馈并给了参照物（小红书 / IT之家首页）→ **下拉刷新整条回退成"页面不动、只有指示器"**，
  r148/r149 的内容位移与 `PullShift` 全删；指示器按各页**量到的顶栏高度**下移（图库主页 108dp）；
  **修掉一个真 bug**：`scanAndPlan()` 不是挂起函数，圈只靠 600ms 最短停留就收，而扫描实测要 22 秒 ——
  新增 `awaitScanSettled()` 并让五处刷新都等真结束（实测圈转了 **85 秒** = 那轮扫描的真实耗时）。
  单测 554/0/8（−7 条随 `PullShiftTest` 删除）。**真机手感仍待他判断**）
- r149 已于 2026-11-03 出货：`两清-r149-下拉刷新零滞后-0.52.15.apk`（spec 149；
  **用户对 r148 的二次反馈「还是不跟手」→ 去掉第二层弹簧**。r148 在 M3 的 `distanceFraction` 上又套了一层
  `animateFloatAsState(spring 0.55)`，实测**落后手指 94.8px、约 340ms 才追上，松手来回摆**；
  改成逐帧 `snapTo` 照抄 + 借 M3 自己的回落曲线，实测**全程滞后 0.0px、无震荡**。
  新增 `holdUntilZero` 闩：M3 刷新期间把进度钉在 1，不记这笔会让瓦片在刷新结束时**瞬移到 72dp 再弹回**。
  残留位移实测 799 → 799。单测 561/0/8，dexdump 门禁 DeckScreen 243 未碰。**真机手感待他判断**）
- r148 已于 2026-11-03 出货：`两清-r148-下拉刷新跟手回弹-0.52.14.apk`（spec 148；
  **下拉刷新时瓦片跟着下滑、松手弹簧回弹**，图库页 / 相册页 / 系统相册 / 四清单 / 隔离区共用一处修正；
  M3 原来只动指示器、内容钉死，图库页的指示器还被标题栏压住，等于下拉没有反馈。
  模拟器实测：拖动中 `新建图集` 799→988（+189px = 72dp 上限）、松手精确回到 799；
  回弹过冲约 7dp（临时日志量到 -18.6px 后回正）；单测 561/0/8。真机手感待调/待验）
- r147 已于 2026-11-03 出货：`两清-r147-回收站清空分相册明细-0.52.13.apk`（spec 147；
  **回收站「清空」确认弹窗显示分相册明细** —— 新增纯函数 `ui/screens/RecycleClearSummary.kt`（项数降序、
  同量按名、超 3 行折叠为「另有 X 个相册 · Y 项」）+ `RecycleBinScreen` 清空正文接上；
  模拟器 3 项 / 3 相册实测弹窗逐行正确，目视验收通过；单测 554/0/8。真机仍未连，回归照旧待补）
- r146 已于 2026-11-03 出货：`两清-r146-四清单角标与熔断文案-0.52.12.apk`（spec 146；
  四清单网格补 Live/录屏角标 + **熔断期清单文案不再谎报"没有多余项"**（模拟器目视验收过）
  + 版本号漂移纠正。**角标已在真机验通（r150 补验）**：`media_feature` 共 9696 条命中
  （实况 9695 / 屏幕录制 1），手机独有 342 项里筛出 127 项实况、每格右上角正常显示 "Live"；
  当时"今天不会出现"的判断是拿模拟器空库推断的，**是错的**）
- r145 已于 2026-11-03 出货：`两清-r145-图集操作回调打包-0.52.11.apk`（spec 145；
  大手术第五轮：DeckAlbumOpsArgs 打包 5 散参——主函数 **244→243**（累计 253→243，余量 12）。
  **主函数手术至此收官**（剩余散参收益递减）)
- r144 已于 2026-11-03 出货：`两清-r144-loading与快捷操作打包-0.52.10.apk`（spec 144；
  大手术第四轮：DeckLoadingArgs+DeckQuickActionArgs 打包 8 散参——主函数 **244→241**（累计 253→241，余量 14）。
  **手术收官**；真机最终回归待手机回来补装 r144）
- r143 已于 2026-11-03 出货：`两清-r143-navArgs打包-0.52.9.apk`（spec 143；
  大手术第三轮：DeckGalleryNavArgs 打包 6 散参——主函数 **249→244**（累计 253→244，余量 11））
- r142 已于 2026-11-03 出货：`两清-r142-主函数手术收官-0.52.8.apk`（spec 142；
  ⭐ **大手术收官**：DeckContent 253→158（-95）、主函数 253→249（<250 安全区）、DeckScreen.kt
  3275→2830 行。state holder 大重构不再必要。**真机最终回归待手机回来后补装 r142**）
- r141 已于 2026-11-03 出货：`两清-r141-主函数手术参数打包-0.52.7.apk`（spec 141；
  ⭐ 大手术第一轮：DeckCleanupArgs 打包 9 个清理参数——**主函数 253→249 首次 <250**、
  DeckContent 185→170；下一轮同法打包标签组/显示组）
- r140 已于 2026-11-03 出货：`两清-r140-主函数寄存器实验-0.52.7.apk`（spec 140；
  **主函数寄存器两次实验证伪**：抽纯计算（r135）、合并 remember（r140）均不降（252→253）——
  253 是 40+ 参数与 8 个 content lambda 装配的结构性成本。**真正有效的手术已明确**：content lambda
  装配整体外移到 DeckScreenContents(args)（2~3 轮）——**等用户拍板排期**。dexdump 门禁兜底中。
- r139 已于 2026-11-03 出货：`两清-r139-手机独有数据健康确认-0.52.6.apk`（spec 137；
  **N1 关闭**：真机两次采样 items=340 withUri=340（缓存 DB 直读 340 个 URI 佐证）——数据健康；
  r136 的 items=0 是旧缓存一次性现象（07:03 新缓存自愈），r137 修复保留作防御）
- r138 已于 2026-11-03 出货：`两清-r138-手机独有刷图定案-0.52.5.apk`（spec 136；
  手机独有刷图**根因链定案**：匹配率 0% 熔断期 phoneOnly 空（对齐中瓦片是旧结论）+ 扫描后
  340 项 uris 全空被过滤清空（r137 修复，真机 340 项全渲染实测）。诊断日志已移除，r138 已装真机。
- r137 已于 2026-11-03 出货：`两清-r137-手机独有刷图修复-0.52.4.apk`（spec 135；
  **用户报障定案**：手机独有 340 项 uris 全空 + 过滤 all 恒真 → 整页清空；修复=空 uris 保留显示，
  真机日志 items=340 + 页面渲染实测通过。**新待办**：Planner 产出的 phoneOnly uris 为何全空
  （上游 uri 没接进 PhoneOnlyItem，r114 改造回归）——追到后缩略图从图标变真图、删除功能恢复）
- r136 已于 2026-11-03 出货：`两清-r136-手机独有空态与过滤修复-0.52.3.apk`（spec 134；
  用户报障手机独有刷不出——r124 过滤的空集合陷阱修复（all 恒真）+ 对齐中空态文案；
  **真机复验待用户重开无线调试**——若仍刷不出下一嫌疑是 stickyBacklog 与 state.backlog 不同源）
- r135 已于 2026-11-03 出货：`两清-r135-四格计数纯函数抽出-0.52.2.apk`（spec 133；
  NAS 四格计数抽纯函数（-64 行+6 单测）；**寄存器认知修正**：抽纯计算不降寄存器（252→253），
  只有 state holder 大重构能降（2~3 轮）——主函数维持现状+dexdump 门禁，等真实需求再立项）
- r134 已于 2026-11-03 出货：`两清-r134-NasSyncNote抽出-0.52.1.apk`（spec 132；
  主函数手术评估：nasSyncNote 纯函数抽出（+4 单测），但主函数 252 降幅不可见——大手术需 2~3 轮+真机回归，
  **风险降级为可控**（dexdump 每轮体检门禁可静态拦截超限），维持现状除非要在牌堆加新功能）
- r133 已于 2026-11-03 出货：`两清-r133-DeckContent寄存器手术-0.52.0.apk`（spec 131；
  ⭐ DeckContent 寄存器 **253→185** 手术完成——底部三模式标签 UI 抽到 DeckTagModeArea.kt，
  闪退地雷排除；模拟器行为回归通过。**DeckScreen 主函数仍 252，同法待治**）
- r131 已于 2026-11-03 出货：`两清-r131-边界单测补覆盖-0.51.9.apk`（spec 129；
  夜间主题1：folderTail/mimeFromName 补 11 条边界单测，基线 531/0/8）
- r130 已于 2026-11-03 出货：`两清-r130-代码结构小屏抽出-0.51.8.apk`（spec 128；
  DeckScreen 再减 135 行：LoadingState/EmptyState 抽到 DeckScreenStates.kt；DeckContent=253 寄存器手术待用户醒后专项）
- r128 已于 2026-11-03 出货：`两清-r128-bug排查手机独有纯记账软删-0.51.7.apk`（spec 126；
  手机独有删除从 performDeleteBatch 改为纯记账软删 softDeleteToRecycleBin，与相册页共用同一函数）
- r127 已于 2026-11-03 出货：`两清-r127-代码结构抽取-0.51.6.apk`（spec 125；
  DeckScreen 抽出 consolidateAlbums/orderForCleanupMode 到 DeckAlbumOrdering.kt + 7 条单测）
- r126 已于 2026-11-03 出货：`两清-r126-UI统一审计-0.51.5.apk`（spec 124；
  夜间主题2逐页审计：字号/蓝色/空态/四页形态全过，仅修手机独有 0 项副标题文案）
- r125 已于 2026-11-03 出货：`两清-r125-bug排查手机独有相册名-0.51.4.apk`（spec 123；
  夜间主题1走查：手机独有记账相册名取段修正 + toRecycleImageFile 纯函数 + 6 条单测）
- r124 已于 2026-11-03 出货：`两清-r124-手机独有软删与底栏统一-0.51.3.apk`（spec 122；
  手机独有删除改走相册页软删链路（App 回收站 + createDeleteRequest）+ 四清单底栏统一相册页形态；
  手机独有端到端待真机复验——模拟器被熔断挡住）
- 根目录现存 **11 个包**（2026-11-03 实测）：**r138–r148**。r137 及更早的包已不在根目录
  （本轮接手时就是这样，非本轮删除；历史上已多次发生，见本节末的"旧包一律保留"约定）。
  ⚠️ 本节上一版记的是"22 个（r100–r123）"，而 23:02 时 r100–r111 确实还在；
  23:15 再看已全部消失。**不是我删的**（本轮我只新增 r123，未执行任何删除 APK 的命令），
  推测是用户自己清空间，原因无法证实。**约定不变：从现在起每轮出货后旧包一律保留不删不挪。**
- 更早出货索引（r97–r123，这些包已不在根目录）：
  - **r123** `两清-r123-系统最近删除修复-0.51.2.apk` — spec 121（**推翻 r121 的错误结论**：小米上 delete→`.globalTrash`（相册可见）、trash→`.trashed-`（相册不可见）；真机端到端证实）
  - r122 `两清-r122-清空走系统回收站-0.51.1.apk` — spec 120（清空→系统最近删除，真机探针实验证实；文案纠正）
  - r121 `两清-r121-下拉刷新与操作栏修复-0.51.0.apk` — spec 119（下拉刷新空转/时间解析/动作栏/去向，真机验证）
  - r120 `两清-r120-修复闪退-DeckScreen参数打包-0.50.2.apk` — spec 118（**紧急修闪退**：DeckScreen 寄存器 278→251，真机已验证）
  - r119 `两清-r119-图库主页下拉刷新-0.50.1.apk` — spec 117（图库主页下拉刷新，7 处全覆盖）
  - r118 `两清-r118-下拉刷新与手机独有删除修复-0.50.0.apk` — spec 116（下拉刷新全覆盖 + 手机独有删除回调修复）
  - r117 `两清-r117-假按钮修复与去向文案-0.49.3.apk` — spec 115（P1/P2 假按钮补实、P3 文案、P4 判定不改）
  - r116 `两清-r116-筛选面板统一-0.49.2.apk` — spec 114（筛选下拉改 App 自己的底部选项面板）
  - r115 `两清-r115-去向实验记录与整理范围重载-0.49.1.apk` — spec 113（去向实验记录/整理范围重载相册/删重复设置项）
  - r114 `两清-r114-回收站软删与去向自选-0.49.0.apk` — spec 112（R1：统一软删 + 列表过滤 + 去向当场选；**端到端待真机验**）
  - r113 `两清-r113-自检分列照片与视频-0.48.3.apk` — spec 109（自检分列照片/视频 + 可展开全清单；报障① 定论）
  - r112 `两清-r112-系统最近删除自检-0.48.2.apk` — spec 108（回收站「系统最近删除」自检，结论同时进诊断）
  - r111 `两清-r111-图集栅格统一与NAS段可滚动-0.48.1.apk` — spec 107（NAS 段补滚动容器；图集瓦片与 NAS 四格同栅格）
  - r110 `两清-r110-回收站按相册分组-0.48.0.apk` — spec 106（建议 6：回收站按相册分组，模拟器已验）
  - r109 `两清-r109-系统相册页筛选栏-0.47.0.apk` — spec 105（建议 7；**页面观感待真机验**）
  - r108 `两清-r108-目录级剪枝增量扫描-0.46.0.apk` — spec 104（B′：冷启动 PROPFIND 322→1）
  - r107 `两清-r107-字号八档统一-0.45.0.apk` — spec 101（U5：296 处字号 → LqFont 八档，147 处有漂移）
  - r106 `两清-r106-自动扫描节流-0.44.0.apk` — spec 100（A4 冷启动扫描节流 + 设置项）
  - r104 `两清-r104-选中动画照搬原版-0.43.12.apk` — spec 98（勾选 0.85 缩放+遮罩+圆勾）
  - r103 `两清-r103-NAS瓦片一行三个-0.43.11.apk` — spec 97（瓦片一行三个铺满格子）
  - r101 `两清-r101-查看器动画与动作栏统一-0.43.9.apk` — spec 95（Genie 入场 + 批量动作栏统一）
  - r100 `两清-r100-查看器尺寸对齐-0.43.8.apk` — spec 94（远端条目比例上报）
  - r97 `两清-r97-查看器统一收官-0.43.5.apk` — spec 91（MediaViewerOverlay 删除）
- **完整历史**：每个 APK 的主题与对应 spec 条目可在 spec 文档按编号检索；
  git 提交信息里也写了每轮改动摘要（`git log --oneline` 可查）。
- 用户验收习惯：装根目录最新包 → 逐页看 → 提具体问题（常是"某处 UI 没改到"）。

---

## 5. 代码地图

### 5.1 业务主线（`com.liangqing.photos`）

| 文件 | 职责 |
|---|---|
| `app/NasPreferences.kt` | SharedPreferences 封装：`nasSyncEnabled`、`quarantineCount`(-1=未知)、`autoScanIntervalMinutes`(0=每次/-1=仅手动/正数=分钟)、`lastScanAtMillis`（扫描）、`lastSyncAtMillis`（**执行**，r172）。「隔离区保留天数」已删（从没被读过） |
| `app/NasSyncViewModel.kt` | NAS 状态机：`SyncUiState`（`Scanning(phase)` / `Planned` / `Executed` / `RebaseReported` / `BacklogCleaned` / `Failed(message, previous)`）、`scanAndPlan()`（不受限）、`autoScanIfNeeded()`（冷启动走节流）、`shouldAutoScan()` 纯函数、积压恢复、隔离区计数（5s/15s 退避重试，与牌堆共用 `quarantineListing()` 缓存）、`requireProposal()`（缓存态点执行给可见提示）、`releaseCandidates()/confirmRelease()`（逐项放行）、`lastPrunedDirectories` |
| `app/SyncCoordinator.kt` / `SyncPreview.kt` | 扫描编排与计划预览；出口有 `apply` / `rebase` / `cleanBacklog` / **`releaseSelected`（逐项放行）** |
| `app/QuarantineViewModel.kt` | 隔离区浏览 + 放回（`restoreMany` 用 `mapLimited` 真限流 4，失败项记 `lastFailedItems`，动作后 `QuarantineListCache.invalidate()`） |
| `app/QuarantineListCache.kt` | 隔离区全树扫描结果的进程级 30s 缓存（段头计数 / 牌堆 / 隔离区页共用），写入口统一、动作后作废 |
| `app/RestoreFailureText.kt` | 412/409/403/404 → 可自助中文（412 = 原位置已有同名文件，别覆盖） |
| `app/SyncProgressText.kt` | `SyncUiState.progressText()`：扫描/执行/重建/清理/放行五种忙态文案 |
| `app/CrashLog.kt` | 崩溃记录与诊断导出（**不得含密码**） |
| `nas/` | `WebDavNasClient`、多状态解析、路径编码、`QuarantineRepository`（`list()` 会统计畸形路径）、`NasScanner`（8 路并发 PROPFIND；**单目录 40s 超时**记进 problems；`CarryIndex` 二分回放）、`Concurrency.kt`（`mapLimited`） |
| `sync/` | `SyncPlanner`（rebase / 积压 / 匹配率熔断 / **双向规模熔断** / **逐项放行 `releaseCandidates`+`planCircuitBreakerRelease`**）、`BacklogPlanner`、`SyncExecutor`（整轮一次手机回收站授权）、`DeletePipeline` |
| `phone/` | `PhoneMediaSource`（MediaStore 查询、视频净新增）、`PhoneScope` |
| `index/` | Room 特征缓存（实况/屏幕录制判定） |
| `cache/` | 积压结论 discardable 缓存（scope key = endpoint\|shareName\|photosPath，6h 过期）；`NasScanSnapshotCache`（B′ 目录快照，DB v2；**内容没变就不重写**，r171） |
| `recycle/RecycleVisibility.kt` | 回收站**可见性**：`keysOf`/`hide`/`countByBucket`/`adjustAlbumCounts`/`stillOnPhone`/`aliveSubset`（分批 `_ID IN (...)`，每批 400）。**所有列表都要过它过滤**，否则软删的照片重启后复活 |
| `recycle/SystemTrashStyle.kt` | **厂商差异**：小米/Redmi/POCO 上 `createDeleteRequest` 才进相册可见的 `.globalTrash`，`createTrashRequest` 不进（见第 7 节 r123）。`deleteRequestLandsInGalleryTrash()` |
| `trash/SystemTrashCheck.kt` | 回收站页「自检」：`QUERY_ARG_MATCH_TRASHED = MATCH_ONLY` 数系统最近删除条目，分列照片/视频，`MAX_SAMPLES = 20` 可展开；`TrashAttempt` 记录 before→after 给出四种判定 |

### 5.2 NAS 牌堆/清单 UI

| 文件 | 职责 |
|---|---|
| `ui/NasDeckScreen.kt` | NAS 整理页：日期标题、三按钮、三层卡片堆、底部"N 张待整理"（`BOTTOM_TOGGLE_CLEARANCE = 92.dp`） |
| `ui/NasDeckCard.kt` | NAS 卡片：整图解码（`prefixOnly=false`）、来源角标、上滑动作文案 |
| `ui/NasThumbnails.kt` | `THUMB_TARGET_DP = 220`、`RemoteNasThumbnail`、`cachedThumbnail` |
| `ui/QuarantineThumbs.kt` | **远端取图核心**：`loadImageThumbnail`（两级）、`loadVideoFrame`、`loadOriginalBitmap`、`ThumbCache`、并发闸门 `Semaphore(4)`、`isVideoName` |
| `ui/CollectionScreen.kt` | 四清单页统一壳（顶栏 + 筛选 chips + 网格 + 底部 `BatchBar` 渐变底） |
| `ui/CollectionPages.kt` | NAS 独有 / 手机独有 / 大小不同 三页；`RescanNotice`、`folderTail`、`mimeFromName` |
| `ui/MediaBrowser.kt` | 网格/列表组件：**勾选三件套（0.85 缩放 spring + 30% 遮罩 + 左上圆勾）**、`onOpen(id, SourceRect)` 回传卡片坐标、`rectOf()`、`SelectionBadge`、`ViewModeToggle`；`BrowserItem.badges` → 网格右上角类型角标（与相册页同款，选择模式下不画） |
| `ui/QuarantineScreen.kt` | 隔离区页（根 Box 叠查看器） |
| `ui/NasSyncScreen.kt` | 同步设置页：总开关、「同步设置」折叠区（连接/备份范围/同步方向/**自动扫描**）、`CustomBottomSheet` 四档选项 |
| `deck/NasGalleryRows.kt` | 图库"NAS 清单"四格的纯函数构建器（可单测） |

### 5.3 复用的 Tabula 组件（`com.tabula.v3`）

| 文件 | 说明 |
|---|---|
| `ui/theme/FontSizes.kt` | **全 App 唯一字号出处**：`object LqFont` 八档（Micro 11 / Caption 13 / Body 15 / Callout 17 / Title 20 / Headline 24 / Display 28 / Hero 40）。写字面量会被 `FontSizeTokenTest` 判红 |
| `ui/components/SwipeableViewerOverlay.kt` | **全 App 唯一查看器**（r153 起回收站也用它，自绘 `FullScreenViewer` 已删）：本地 `images` 或远端 `remoteItems`（`RemoteViewerEntry` 含 url/authHeader/facts/preview/localUri/aspectRatio）；翻页、页码、Genie 入场、双指缩放/双击 3x、信息胶囊+抽屉、`RemoteViewerPage`（三级加载、比例上报、视频鉴权播放）、`isViewerVideo()`；可选 `actions: (@Composable (ImageFile) -> Unit)?` 槽（回收站的还原/彻底删除） |
| `ui/components/MediaInfoSheet.kt` | 信息胶囊 `MediaInfoPill`、抽屉 `MediaInfoSheet`、**视频播放面 `VideoPlayerSurface`**（自绘控制栏、8 秒看门狗、`onAspectRatio` 回调、`bottomInset`） |
| `ui/components/EmptyStateView.kt` | **全 App 统一空态**（图标圆底 + 标题 + 描述 + 可选动作） |
| `ui/components/PullRefreshGrid.kt` | **下拉刷新统一入口**：`PullRefreshGrid(refreshing, onRefresh, modifier, indicatorTopInset = 0.dp, content)` —— ① `modifier` 必须**原样透传**给 `PullToRefreshBox`，否则 `Modifier.weight(1f)` 被吃掉、底部批量动作栏被挤出屏幕（r121 踩过）；② **r150 起页面本身不下拉、不回弹**，只有 `PullToRefreshDefaults.Indicator` 挂在 `align(TopCenter).offset(y = indicatorTopInset)` 上，图库主页传量到的 `topPadding`（其余四页的框本来就在顶栏外，传 0）；③ 圈要转到真刷完：调用方 action 必须 await 它**真正该等的那件事** ——
四清单走 `NasSyncViewModel.awaitScanSettled()`、隔离区走 `QuarantineViewModel.awaitSettled()`、
相册页/整理页走 `MainActivity` 的挂起版 `onReloadAlbums`；
**图库主页 r167 起只等相册重读**（NAS 后台扫 + 段头「扫描中…」），别再把整轮扫描等进圈里。
`rememberRefreshAction(minVisibleMillis = 600)` 只是**下限**不是上限。⚠️ material3 1.3.1 的 `indicator` 槽位是 `BoxScope.() -> Unit`，**不带参数** |
| `ui/components/BatchActionItem.kt` | **全 App 统一批量动作栏**：`BatchActionBar`（渐变底 + navigationBarsPadding + 16/10 内边距）、`BatchActionRow`（SpaceEvenly）、`BatchActionItem`（28dp Outlined 图标 + `LqFont.Caption` 13sp 文字纵排）。相册页/四清单/隔离区/回收站共用 |
| `ui/components/CategorizedAlbumsView.kt` | 图库页：`AppAlbumCard`(140dp)、`NasGalleryTile`(一行三个自适应)、`NasRowRemoteThumb`、`SectionHeader`、`OtherAlbumsCard` |
| `ui/components/AlbumCleanupScopePage.kt` | 整理范围页（时间/相册/类型 + NAS 段） |
| `ui/screens/AlbumViewScreen.kt` | 相册详情页：**`ImageGridItem` 是选中三件套的原版基准**（scale 0.85 spring MediumBouncy/StiffnessLow）；`sourceRect` 取 `boundsInRoot()`；条目来自 `getImageMappingsForAlbum`（**照片+视频**），去重/存在性判断一律按 `image.key` |
| `data/repository/LocalImageRepository.kt` | MediaStore 读侧。**图集能看到什么由 `getMediaByBucket` 一条查询决定**（照片表 + 视频表按同一列归并）；`getAllImages()` 只有照片，按 key 找条目的地方要用 `getAllMedia()`；`loadAllData()` 是首屏那条（照片 + 由照片派生的 bucket 计数） |
| `data/repository/BucketMedia.kt` | 混排的两条纯规则：`withVideoCounts`（视频只给已在列表里的图集补张数，纯视频文件夹不冒成图集）、`mergeOrdered`（两表结果按 SortOrder 归并，同值照片在前）。`BucketMediaTest` 10 条钉住 |
| `data/repository/SystemAlbumSyncManager.kt` | 复制/移动到系统相册。`mediaCollectionFor(mime)` 按类型选表（把视频 MIME 插进 Images 集合系统直接抛异常，实测）；查重查同一张表，否则每点一次多复制一份 |
| `ui/util/AlbumCountLabel.kt` | 图集页副标题唯一写法：纯照片「N 张照片」/纯视频「N 个视频」/混排「X 张照片 · Y 个视频」，量词混排时说「项」 |
| `ui/components/VideoTileFrame.kt` | 视频瓦片画面（首帧 + 居中播放角标），相册详情页与系统相册页共用一份 |
| `data/media/NasMediaFeatureRules.kt` | NAS 条目实况/录屏的**三态**纯规则：命名命中→是；有内容结论→按结论；jpg/jpeg 没测过→null（不知道）；png/视频→否。`NasMediaFeatureRulesTest` 14 条钉住 |
| `nas/NasLiveResolver.kt` | 把上面规则 + 内容缓存合成一条结论；缓存键=下载 URL（NAS 条目没有 MediaStore URI）；`NasTailProbe` 只拉尾部 64KB、只认 206 |
| `photos/index/MediaFeatureEntities.kt` | 库里两张缓存表：`media_feature`（本机，只存命中、每轮全量替换）+ `nas_content_feature`（远端，**存"测过但不是"**以免重拉）；库版本 3 |
| `ui/screens/DeckScreen.kt` | 牌堆主页（3000+ 行，三套状态机混一起，拆分是建议项）；冷启动调 `autoScanIfNeeded()` |
| `ui/screens/SettingsScreen.kt` | 设置页；`SettingsItem` / `SettingsGroup` / `SettingsSwitchItem` / `Divider` / `CustomBottomSheet` / `OptionItem` 是所有设置页的共用构件 |
| `ui/screens/RecycleBinScreen.kt` | 回收站：空态 `EmptyStateView`、右上「清空」、排序/分组开关、自检行（含展开清单） |
| `ui/screens/RecycleGrouping.kt` | 回收站分组的**纯函数**：`cells(images, groupByAlbum, sortDescending): List<RecycleCell>`（`Tile`/`Header`），`UNGROUPED = "未分类"`；有 `RecycleGroupingTest` 守恒断言 |
| `MainActivity.kt` | 全部路由与屏幕装配；`performTrashDelete()` 按厂商分流，`performDeleteBatch(recordToRecycleBin)` 决定是否写 App 回收站，`commitTrashDelete()` 先分流"文件已不在"的旧条目 |
| `data/repository/RecycleBinManager.kt` | 回收站持久化，**Mutex 串行化全部写操作**（修过"恢复后又出现"竞态） |

### 5.4 规格文档（改需求的唯一依据）

- `docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`
  —— 按编号逐条追加，**当前到第 194 条**，新条目编号顺延。
- `docs/superpowers/specs/2026-10-30-history-drift-ux.md`

---

## 6. 功能现状（含"已实现但待真机验"的项，见第 8 节表格）

- **NAS 总开关**：关掉后设置页只留开关；图库不显示 NAS 清单段；整理范围不显示 NAS 段。
- **冷启动底色（r162）**：窗口背景走 `@color/lq_window_background`（values 浅 `#FAF9F7` / values-night 深 `#1A1A1A`），
  用户在 App 内手动选深/浅时 `MainActivity.applyWindowTheme()` 在 `super.onCreate` 前 `setTheme` 覆盖系统昼夜 ——
  **别再往主题里塞写死的白色 windowBackground**，夜间会重新闪白。
- **图集排序（r163 定 / r169 修回）**：默认 = **按图集张数倒序**（`AlbumManager.defaultOrderComparator`，并列再按 `order`、名称），
  管住图库网格 + 下滑归档标签两处。用户唯一能改变顺序的入口是 设置→图集标签管理→**长按行拖动**
  （图库瓦片长按拖也一样），拖完写手动锁（保持天数 = 「拖动排序保持」，默认 7 天），到期自动回落成按张数倒序。
  **锁内按 `Album.order` 排**（`albumsForDisplay`，r169 修回：曾误按使用得分排，导致拖完一刷新就弹回）。
  ⚠️ 历史上那条"按使用频率得分自动排序"已退役，**页面上不再有「智能排序」一节**（4 个 `smartSort*` 偏好里 3 个是死的，已删）。
- **按下反馈约定（r164 起，r165 全 App 落地）**：**任何可点元素都不要 Material 水波纹** —— 它按元素的
  **矩形边界**画，瓦片（封面+名称+张数）和列表行上就是一块溢出来的灰色色块。
  写法固定为 `clickable(interactionSource = remember { MutableInteractionSource() }, indication = null)`，
  按下反馈只由 `HapticFeedback.lightTap` 承担；r165 已把 57 处裸调用全部补齐，**新代码别再留默认 indication**。
  ⚠️ 别指望 `LocalIndication provides ripple(color = Color.Transparent)` 这种全局捷径 ——
  r165 实测**无效**（M3 的 ripple 工厂不按传入色画），要清就逐点清。
- **四份清单并入图库**：NAS 独有 / 手机独有 / 大小不同 / 隔离区，数量实时
  （隔离区 PROPFIND 计数，失败保留旧值并自动重试）。**瓦片一行三个**（FlowRow，封面 =(屏宽-32-24)/3
  铺满，隔离区换行）。
- **清单页**：`CollectionScreen` 统一顶栏；网格 4/2dp 与相册页一致；
  **勾选态与相册页同款**（0.85 缩放 spring + 30% 遮罩 + 左上 24dp 圆勾）。
- **批量动作栏**：**r152 起才真正全部统一** —— 相册页 / 四清单 / 隔离区 / 回收站共用
  `BatchActionBar`（渐变底 + `navigationBarsPadding` + 16/10 内边距）与 `BatchActionItem`
  （28dp **Outlined** 图标 + `LqFont.Caption` 13sp 文字纵排）。
  ⚠️ r101 只把四清单/隔离区迁到共享构件，相册页一直是自己手写的一份（Rounded 图标、12dp 内边距），
  文档当时写"全部页面统一"是夸大的；回收站的多选动作此前在**顶栏**（纯图标无文字），r152 才移到底栏。
  动作集：NAS 独有=忽略/隔离，手机独有=忽略/移入回收站，大小不同=移入隔离区，隔离区=还原/删除，
  回收站=还原/彻底删除，相册页=复制到图集/移动到图集/删除。
- **图集批量操作**（r154）：图库长按图集卡片 → 顶栏「操作」→ 底部面板「屏蔽 / 隐藏」两个复选，
  勾完点确定一起执行。它不是照片批量栏（两个属性可同时选、每个都要说明文字）。
- **查看器（已统一，r153 起含回收站）**：相册页 / 系统相册 / 牌堆 / 回收站（本地 `ImageFile`）、隔离区 / NAS 独有 / 大小不同
  （WebDAV 远端）、手机独有（本地 content URI）**全部走 `SwipeableViewerOverlay`**：
  翻页 + 页码、Genie 入场（从卡片展开）、双指缩放（1–8x）、双击 3x、放大禁翻页、
  信息胶囊 + 抽屉、视频自绘控制栏 + 8 秒看门狗、远端比例三级上报撑开页面、HDR/Live 仅本地页。
- **NAS 侧的「实况 / 屏幕录制」（r196 起认得出来了）**：判定主信号是**命名/目录**（`mvimg_`、`motionphoto`、`live_photo`、`screenrecord`、`录屏`…），实测这份 NAS 立刻认出 10183 张 `MVIMG_*`；命名判不出的是三态 `null`（不知道），筛选不当"不是"。内容级探针（尾部 64KB 找内嵌 MP4）只做**抽样自检**（NAS 同步页「抽样检测实况（200 项）」），命中率出来再决定要不要开"浏览到哪测到哪"。远端没有归属应用列 → 录屏只认命名。
- **图库查看器照片/视频混排（r194 起真的生效）**：相册详情页与系统相册页的条目都来自
  `getMediaByBucket`（照片表 + 视频表归并），同一个批次里照片页与视频页交替翻、页码算总数
  （实测 `Camera`：5/5 照片 ↔ 4/5、3/5 视频双向通）。**闸门只有这条查询**——池子、渲染、计数
  改得再全，它不动就还是"看不见视频"（r193 就是这么半成品了一天）。
  ⚠️ 已知观感：在**黑色背景区**横滑会被"点背景退出"接住而关掉查看器（照片页与视频页一致、改前即如此）。
- **查看器视频页形态（r195 起与牌堆点开大图一致）**：视频页**整屏黑底**、画面 + 控制栏作为一块居中、
  不套 `graphicsLayer`/圆角 clip（SurfaceView 进带变换的图层会黑屏，`ViewerOverlay.kt:506` 定案）；
  顶部「1 / N」页码带保留；详情抽屉让位高度两边共用 `ViewerInfoSheetHeight`。
  照片页仍是"按图片比例算出的框 + Genie 入场"，两者形态**刻意不同**。
- **两层回收站（r114 起统一软删，r123 修好去向）**：删除 → App 回收站（文件仍在）→ 清空/单张删除
  统一为「**移入系统最近删除**」，系统再弹一次确认。**小米系走 `createDeleteRequest`**
  （文件进 `/sdcard/DCIM/.globalTrash/`，小米相册「最近删除」可见），其他厂商走 `createTrashRequest`。
  想真正释放空间要在系统相册的「最近删除」里再删一次。
- **同步引擎的四道闸（r168 起）**：`SyncPlanner` 只产出一个 `abort`，优先级从高到低 ——
  ① `INCOMPLETE_SCAN`（任一侧扫描不完整）；② `SCALE_CIRCUIT_BREAKER`（NAS 侧消失量 ≥ 阈值，
  出口是「只重建基线」）；③ `PHONE_SCALE_CIRCUIT_BREAKER`（**r168 新增**：手机侧读空/骤减，
  出口是"修好权限重扫"，**故意不给重建基线按钮**）；④ 大批量闸门 `HoldForBulkGate`（独立于同步方向开关存在）。
  阈值同式：`max(scaleFloor, min(基线该侧项数 × scaleRatio, scaleCap))`，默认 5 / 0.05 / 300。
  ⚠️ 手机侧读空**不算扫描不完整**（`PhoneMediaSource.unreadableRows` 只记"读不到 SIZE 的行"），
  所以 ②③ 之间没有重叠，别指望 ① 能拦住权限被收回。
  **执行侧的提交语义（r168 改）**：NAS 有失败**也照样提交基线**（详见第 0.1 节那颗雷）；
  真正拒写的是 `MediaIndexRepository.commitObserved` 里的"扫描不完整"。
- **下拉刷新（r118–r119 接入；观感 r150 定；等什么 r167 拆开）**：图库主页 + 所有相册页 + 四个 NAS 清单页
  + 隔离区全部可下拉，走 `PullRefreshGrid`；**页面本身不下拉、不回弹**，只有标题栏下方那枚指示器
  （r148/r149 的"瓦片跟手下滑 + 弹簧回弹"已整条回退，下面这句曾经写的是回退前的状态，现已纠正）。
  最短停留 600ms 避免"闪一下"。**r167 起图库主页的圈只等相册重读**，NAS 在后台扫、段头显示「扫描中…」。
- **系统相册页（r109）**：补了与相册详情页同一套筛选/排序栏，查看器翻页范围跟筛选结果走。
- **自动扫描节流**：冷启动默认 15 分钟间隔（可设每次都扫/15/30/仅手动）；
  手动刷新永远立即扫；扫描失败不记时刻故必重试。
- **隔离区**：只放回、可浏览、按类型/大小/时间筛选，计数失败自动退避重试；**下拉刷新圈等 PROPFIND 真结束**（r155 补上第 6 处 await，此前只转 600ms）。

---

## 7. 近期重大变更（r93–r194，取代 docs 里的旧 r74 详解）

> **r149 之后的逐轮记录不在本节**：见第 13 节（倒序，最新在最前）与 spec 149–172。
> r74 及更早的详细修复记录见 git 历史与 spec 对应编号。以下是新 agent 必须知道的大改动：

| 轮次 | 内容 |
|---|---|
| r93 | 系统最近删除排查定论（App 链路正常）；NAS 瓦片缩放；隔离区计数自动重试 |
| r94–r97 | **查看器统一四步**：远端地基 → 隔离区 → NAS独有/大小不同 → 手机独有+`MediaViewerOverlay` 整文件删除 |
| r98 | 远端页双指缩放补齐；**`EmptyStateView` 统一四处空态** |
| r99 | NAS 瓦片改 LazyRow+140dp（后被用户否） |
| r100 | 远端条目**比例三级上报**（位图首帧 / Coil intrinsicSize / 视频 onPrepared）修"竖图小一圈" |
| r101 | 四清单/隔离区补 **Genie 入场动画**（`MediaBrowser.onOpen` 回传 `SourceRect`）；批量动作栏统一 |
| r102–r103 | NAS 瓦片定稿：**一行三个**（FlowRow + 自适应宽度，140dp 横滑被否） |
| r104 | **勾选三件套**照搬相册页（用户原话"选中图片后图片会缩小一点，有个动画"指的是勾选态，不是查看器） |
| r106 | **A4 扫描节流**（方案 A）+ NAS 设置页「自动扫描」四档 |
| r107 | **U5 字号八档**：新增 `ui/theme/FontSizes.kt` 的 `object LqFont`（Micro 11 / Caption 13 / Body 15 / Callout 17 / Title 20 / Headline 24 / Display 28 / Hero 40），296 处字面量全部替换，`Type.kt` 同源；147 处有视觉漂移（12→13 最多 55 处，牌堆计数器 56→40）。**只给字号不打包字重行高**（Material3 role 是四件套，套 style 会连带漂移）。护栏 `FontSizeTokenTest` |
| r108 | **B′ 目录级剪枝增量扫描**：`nas/ScanSnapshots.kt`（纯判定）+ `cache/NasScanSnapshotCache.kt`（复用 `liangqing-nas-cache.db`，DB v2）+ `NasScanner.scan(roots, snapshots)` 跳过 mtime 未变的目录并**回放其整棵子树**的内容。冷启动 PROPFIND **322 → 1**。手动刷新永远全量；同步页显示「列 N 个目录，跳过 M 个未变」 |
| r109 | **建议 7 系统相册页补筛选/排序栏**：`SystemAlbumViewScreen` 接入 `CollectionFilter`/`CollectionSort`/`FilterChipMenu`（与相册详情页、四清单页同一套），并传入 `mediaFeatures`；查看器翻页范围改为筛选结果。**模拟器进不去这一页**（该 AVD 无系统相册分区），观感待真机验 |
| r110 | **建议 6 回收站按相册分组**：排布规则抽成纯函数 `ui/screens/RecycleGrouping.kt`（`cells()` → `Tile \| Header`），组顺序跟组内最近删除走且随排序方向；无相册名归「未分类」不丢；标题用 `StaggeredGridItemSpan.FullLine` 横跨整行；顶栏加一枚分组开关（与排序按钮同位置同形态）。`RecycleGroupingTest` 6 条含守恒断言 |
| r111 | 图集瓦片与 NAS 四格统一栅格（`GalleryTiles`：3 列 / 12dp / 封面 = (行宽-24)/3）；NAS 段补 `verticalScroll`，底部备注不再被截断 |
| r112–r113 | 回收站「系统最近删除」**自检**（`trash/SystemTrashCheck.kt`）：`MATCH_TRASHED=MATCH_ONLY` 计数，分列照片/视频，可展开 20 条清单；结论同时进诊断导出 |
| r114 | **R1 统一软删**（spec 112）：牌堆/相册/清单删除一律进 App 回收站，所有列表按 `RecycleVisibility` 过滤，相册计数扣减，去向改到回收站当场选；恢复前先查文件是否还在。**顺带修掉一个从未记录的缺陷：此前没有任何列表按回收站过滤，软删的照片重启后会复活** |
| r115–r116 | 去向实验记录 + 整理范围重载相册；筛选下拉从 Material `DropdownMenu` 换成 App 自己的 `CustomBottomSheet` + `OptionItem` |
| r117 | **P1/P2 假按钮补实**：`onPinAlbum` 真正写入 `pinnedAlbumNames`（补 `pinnedRefreshKey` 刷新）；新增 `AlbumManager.resetAlbumOrder()`；P3 手机独有清单动作改「移入系统最近删除」+ 副标题 |
| r118 | **下拉刷新全覆盖**（相册页 + 四个 NAS 清单页），抽出 `PullRefreshGrid`；修手机独有清单删除无回调（`startIntentSenderForResult` 没有接收者） |
| r119 | 图库主页补下拉刷新（`onReloadAlbums` / `onNasRefresh` / `onNasRefreshAwait` 三个回调真正接上） |
| r120 | **紧急修装后闪退**：`DeckScreen` 单函数 dex `registers: 278` 超 ART 255 上限 → 整个类 `VerifyError` 拒绝加载、无栈。把 20+ 参数打包成 `DeckAlbumArgs`/`DeckFeatureArgs`/`DeckDisplayArgs` 三个 data class + 函数头局部别名，278→251。**测量方法见第 7.1 节** |
| r121 | 四条报障：① 下拉刷新"空转"（`remember{}` 只读一次 prefs → 加 refreshKey，且刷新要真重查）② EXIF 垃圾日期被 `SimpleDateFormat` lenient 模式解析成天文数字年份（改 `isLenient=false` + 年份 1970–2100 校验）③ NAS 清单选中后底部操作栏消失（`PullRefreshGrid` 吃掉 `weight(1f)`）④ 去向弹窗删掉「直接删除」，只留「移入系统最近删除」 |
| r122 | 清空回收站端到端探针实验（`.trashed-` 路径）+ 旧条目分流：`RecycleVisibility.aliveSubset()` 先查文件是否还在，已不在的只从 App 回收站移除并明说「旧版本遗留」 |
| r123 | **修用户长期报障「清空回收站不进系统最近删除」**，并**推翻 r121 的错误结论**：小米上 `createDeleteRequest` → `/sdcard/DCIM/.globalTrash/.原名`（相册「最近删除」读这里），`createTrashRequest` → 原目录改名 `.trashed-<epoch>-`（相册看不到）。新增 `recycle/SystemTrashStyle.kt`，小米系走 delete 请求；真机端到端证实（探针文件出现在小米相册最近删除）。**教训**：`content query` 默认排除 trashed 行，用它论证"没有 trashed 记录"是无效论据 |
| r124 | **用户报障"手机独有删除与相册不一致"第一轮**：删除动作改 `performDeleteBatch`（弹系统框+真动文件）+ 四清单选择态顶栏/底栏统一相册页形态。**第一轮方向有偏差**（见 r128） |
| r125–r132 | **夜间自动推进八轮**：bug 排查（手机独有记账相册名取段修正 → `toRecycleImageFile` 纯函数）、UI 统一审计三轮（选择态/空态/字号复核，覆盖全部主要页面）、代码结构三轮（`DeckAlbumOrdering`/`DeckScreenStates` 抽出；**dex 体检发现 DeckContent=253 / 主函数=252 贴线**） |
| r133 | **用户拍板寄存器手术**：DeckContent 底部三模式标签 UI 抽到 `DeckTagModeArea.kt`——DeckContent **253→185**，闪退地雷排除 |
| r134 | `nasSyncNote` 纯函数抽出（+4 单测）；主函数 252 评估——小抽取降幅不可见 |
| r135–r136 | **用户报障"手机独有刷不出图片"**：真机复现（瓦片 340/页面空）。r136 修 r124 过滤的空集合陷阱（`all` 恒真）+ 对齐中空态文案 |
| r137–r139 | **刷图三轮定案**：诊断日志实锤（340 项 uris 全空）→ 修复=空 uris 保留显示 → 真机两次采样 items=340 withUri=340 + 缓存 DB 直读 340 个 URI——**数据健康，一次性旧缓存现象已自愈** |
| r140–r145 | **主函数寄存器大手术五轮（用户拍板）**：r140 合并 remember 证伪（不降）；r141 `DeckCleanupArgs` 打包 9 清理参数（**253→249 首次 <250**）；r142 `DeckDisplayArgs` 复用打包 10 参数（DeckContent 170→158）；r143 `DeckGalleryNavArgs` 打包 6 导航参数（249→244）；r144 loading+快捷操作打包（244→241）；r145 `DeckAlbumOpsArgs` 打包 5 图集回调（241→243——部分回调写主函数状态，构造点顺序调整）。**最终：主函数 243、DeckContent 158、DeckScreen.kt 2786 行**。规律：签名参数打包有效（降调用点实参+函数体存活参数双处）；抽纯计算/合并 remember 无效；抽 UI 子树最有效 |
| r146 | **四清单角标 + 熔断文案 + 版本漂移纠正**：① `CollectionEntry.badgeLabels()`/`BrowserItem.badges` → 网格右上角画 "Live"/"录屏"（`null` 一律不画），补齐角标体系最后一处；② **熔断期「手机独有」「大小不同」不再谎报"没有多余项"** —— `Backlog` 熔断时强制给空清单，页面却说"没有"，改为 `blockedListNotice(block)` 分三种原因说明（模拟器目视验收）；③ **发现 r131–r145 共 15 轮的版本号从未写进 `build.gradle.kts`**（包内全是 0.51.8/125），本轮跳到 139/0.52.12 并给六件套补第 7 步 `aapt2` 硬核对。详见 spec 146 与第 3.1 节 |
| r147 | **回收站「清空」确认弹窗显示分相册明细**：纯函数 `RecycleClearSummary.lines()`（项数降序、同量按名、最多 3 行含折叠行「另有 X 个相册 · Y 项」），相册归类复用 `RecycleGrouping.albumOf`；`RecycleBinScreen` 清空正文接上。去向语义未动（仍为移入系统最近删除、30 天可恢复）。`RecycleClearSummaryTest` 8 条含守恒 |
| r148 | **下拉刷新跟手回弹**：`PullRefreshGrid` 里的内容改为随 `state.distanceFraction` × 72dp 下滑，松手用 spring（damping 0.55）回弹；刷新中强制归 0（M3 会把 fraction 钉在 1，不归零就悬着不动）。位移映射抽 `PullShift.offsetPx()` + `PullShiftTest` 7 条。图库 / 相册 / 系统相册 / 四清单 / 隔离区同一处生效。**⚠️ 这层的第二层弹簧已被 r149 移除** |
| r149 | **下拉刷新去二次弹簧（用户二次反馈"还是不跟手"）**：r148 在 M3 的 `distanceFraction` 上又套了 `animateFloatAsState(spring 0.55)`，实测落后手指 **94.8px / 约 340ms** 才追上、松手来回摆；改成逐帧 `snapTo` 照抄 + 借 M3 自己的回落曲线，实测**滞后 0.0px、无震荡**。新增 `holdUntilZero` 闩防"刷新结束时瞬移到 72dp 再弹回"。**material3 1.3.1 的 `PullToRefreshState` 只有 `distanceFraction/isAnimating/animateTo*/snapTo`，没有原始手指距离** —— 想按真实手指位移做 rubber-band 得换 API 或自绘手势。**本轮成果已被 r150 整条回退** |
| r150 | **下拉刷新整条回退成"页面不动、只有指示器"**（用户给参照物：小红书 / IT之家首页）：删掉 r148/r149 的内容位移与 `PullShift`/`PullShiftTest`；`indicatorTopInset` 按各页**量到的顶栏高度**下移指示器（图库主页 108dp，其余四页传 0 —— 它们的框本来就在顶栏外）；**修掉真 bug**：`scanAndPlan()` 不是挂起的，圈只转 600ms 而扫描要 22 秒 → 新增 `NasSyncViewModel.awaitScanSettled()`，五处刷新全部等真结束（实测圈转 85 秒 = 该轮扫描真实耗时）。⚠️ material3 **1.3.1** 的 `indicator` 槽位是 `BoxScope.() -> Unit`，**不带参数**。另查清 r149 记的"神秘进程死亡"其实是模拟器上的 **ANR**（`input swipe` 长滑动 + 扫描拖垮输入派发，主线程其实空闲），非本轮引入 |
| r151 | **「重置标签排序」r117 的修复是假修（模拟器实测复现并修好）**：`resetAlbumOrder()` 只清了手动锁、没清使用记录，而列表排序在"无锁但有记录"时按频率得分走、`order` 只当并列兜底 —— 重置当帧看起来生效（`reorderAlbums` 直接改了内存列表），**重启/刷新后顺序原样弹回**。修法：新增 `AlbumUsageTracker.clearAllUsageRecords()`（同步落盘，防重置后立刻杀进程），`reorderAlbums(albumIds, lockManualOrder = false)` 供重置复用（不再先设锁再清锁），确认弹窗文案补上"和使用记录"。`AlbumUsageTrackerResetTest` 守着"清完换实例重读仍为空"。**同时纠正文档**：r117 当时记的"✅ 已修"只证明写了方法，没证明行为对 |
| r152 | **批量动作栏真正统一（用户指出"相册页选中后的动作栏没统一"）**：r101 只把四清单/隔离区迁到共享构件，相册页一直手写（Rounded 图标、12dp 内边距），回收站则把动作放在顶栏（纯图标无文字）。本轮抽出 `BatchActionBar` 外壳（渐变底 + `navigationBarsPadding` + 16/10），相册页/四清单/隔离区/回收站全部共用；相册页图标换 Outlined；回收站动作移到底栏（还原/彻底删除），顶栏只留取消 + 居中计数。**字号按用户拍板统一 13sp**（`LqFont.Caption`，文档旧文写 12sp 是 r107 前的值）。模拟器截图：相册页与回收站底栏文字 bounds 完全一致（y=2227..2290）；四清单/隔离区在模拟器是 0 项，只能靠同一构件 + 代码同构兜底 |
| r153 | **回收站查看器并入唯一查看器**：`SwipeableViewerOverlay` 加 `actions` 槽（不传时布局不变），回收站改用它（Genie 入场 / 翻页 / 缩放 / 信息胶囊 / 视频），删掉自绘 `FullScreenViewer` + `RecycleBinImagePage`（约 550 行）。真机：`1 / 3` + 信息胶囊 + 恢复/删除动作，背景 95% 黑与相册页一致；模拟器：点恢复 3→2 项、查看器自动 `1 / 2`，点删除弹系统最近删除确认。**同时核对 r152**：真机相册页与手机独有页动作文字 bounds 同为 y=2544..2616 |
| r154 | **图集多选「批量操作」改底部面板**：新增 `AlbumBulkActionSheet`（`ModalBottomSheet`，屏蔽/隐藏两个复选 + 说明 + 取消/确定），删掉 Material `AlertDialog` 块。模拟器验收：图库长按图集 →「操作」→ 底部面板，勾选后 `checked=true`。**门禁教训**：增量编译 dex 报 `DeckScreen` 254，`--rerun-tasks` 全量重编是 243 —— 必须在全量构建上量 |
| r155 | **隔离区刷新圈未等 PROPFIND 结束（第 6 处 await，夜间主题1）**：`QuarantineViewModel` 新增 `awaitSettled()`（snapshotFlow 等离开 Loading，与 `awaitScanSettled()` 同款），`QuarantineScreen` 刷新动作接上。此前圈只转 600ms 最短停留就消失。全 App 刷新入口 6 处 await 至此全覆盖 |
| r156 | **CategorizedAlbumsView 7 网格构件 private→internal**（零逻辑改动）：AlbumsGridContent 跨文件抽取的前置（r146 二试被 145 个编译错挡住的根因）。抽取本体仍留日间专项（依赖网比预估深一层） |
| r157 | **DeckGalleryNavArgs 死字段回归修复（夜间主题0 验 P1 时实锤）**：r143 打包引入的 `pinnedRefreshKey`/`onReloadAlbums` 两字段调用方从不填充（恒默认值），DeckScreen 三处读点误读这份拷贝、真直参被遮蔽 → ①「取出图集」不即时刷新（重启才生效）②图库下拉刷新的相册重读空转 ③进整理范围的重读钩子空转。三处改回直参 + 删死字段留注释。**教训：参数打包后必须逐字段核对调用点填充**。spec 157 |
| r158 | **死链清仓 + 归类预选考古**：8 个 Deck\*Args 构造点↔读取点双向核对无漏网活缺陷；删三处死代码（currentImageAlbumIds 死链 / loadingArgs+DeckLoadingArgs+LoadingState 全链 / lastAlbumActionName）。**考古实锤：下滑归类「该图已属图集」高亮在 V3.2.0 重构丢失**（转 U6）。另修正 r109「模拟器进不去系统相册页」归因：是 `systemBuckets = null` 有意关闭入口，非 AVD 问题。spec 158 |
| r159 | **DeckGalleryGrid.kt 抽取落地**：AlbumsGridContent/CleanupCheckpointEffects/AlbumBulkActionSheet 三函数迁新文件（internal），调用点零改动，**DeckScreen.kt 2834→2224 行**。runbook（docs/DECK-GALLERY-GRID-PLAN.md）一次成型；教训：import 以编译器点名为最终事实。spec 159 |
| r160 | **U6 归类预选恢复（用户拍板）**：三模式归类标签带「已在该图集」勾标（SWIPE_AUTO chip / FIXED_TAP chip / LIST_POPUP 行尾蓝勾），语义 = 当前图 bucket ↔ 图集路径末段，纯视觉。模拟器双模式视觉验证。**教训：compile ≠ APK，装机验证前必须 assembleDebug**。spec 160 |
| r161 | **全 App 死符号清仓**：11 个零引用 private 符号实锤，删 8 个净删 116 行（AlbumManager undo 旧家族整链 + AlbumMapping 连坐 + AlbumDialogs 两构件 + Theme 两色值），dex 复查确认。GenieEffect 等 4 文件 6 个死符号因脚本切割风险留 Edit 手工。**教训：脚本切割只用 KDoc-to-KDoc 锚或单行声明**。spec 161 |
| r162 | **夜间冷启动不再闪白 + 手机图集瓦片字号对齐 NAS 四格**：窗口背景此前无 `windowBackground`、无 `values-night/`，深色只在 Compose 层决定 → values/values-night 双色 + `Theme.TabulaV3.Light/.Dark` + `MainActivity.applyWindowTheme()`（super.onCreate 前按偏好定色）。A/B 设备端连拍实测 250→26。字号：主路径 `AppAlbumGridCard`/`CreateAlbumCard` 抬到 Body/Caption（实测两处标题+副标题同 63px）；**顺带实锤 r107/r111 的基准 `AppAlbumCard` 是 `hideHeaders=false` 死路径**（`CreateAlbumCardHorizontal`、`DraggableAlbumsGrid.kt` 同为零引用死件） |
| r163 | **图集默认排序改按张数倒序 + 标签排序改长按拖动**（用户报障③）：`refreshAlbumsFromSystem` 的"使用频率得分"分支退役（它就是"没默认按张数"的真凶），比较器集中成 `AlbumManager.defaultOrderComparator`（张数↓→order↑→名称↑，新增 4 例单测）；`AlbumTagManagementScreen` 删上下按钮，改 `detectDragGesturesAfterLongPress` 行拖动 + 边缘自动滚动 + 让位弹簧 + 圆角按视觉位次。**「智能排序」整节是装饰品**：4 个 `smartSort*` 偏好写了没人读 → 删 3 个，`smartSortLockDays` 改名 `manualOrderLockDays` 并**首次真正接线**到 `setManualOrderLock`，界面改叫「拖动排序保持」。模拟器实测：网格 64→9→5→3→1→0；拖 5 张的到 1 张后面并落盘 `manualLocks`、重启仍生效 |
| r164 | **图库长按瓦片不再出现矩形灰色色块**：根因是瓦片 `clickable` 用了 Material **默认水波纹**，而波纹画在未 clip 的整列 Column（封面+名称+张数）上，于是从圆角封面溢到下面文字形成直角灰块；全工程没有 `LocalIndication` 覆写、另有 22 处早已 `indication = null`，只有图集这一族漏了。改 `CategorizedAlbumsView.kt` 6 处（AppAlbumGridCard 两分支 / NasGalleryTile / CreateAlbumCard / SystemBucketRow / OtherAlbumsCard）。**取证方法记一笔**：抢在长按前 0.2 秒 `exec-out screencap` 才拍得到波纹，设备端循环截图在按住期间帧帧相同（拍不到） |
| r165 | **全 App 按下反馈统一去水波纹（P5）+ 拖动抬起阴影收形（P6）**（用户「一起就弄了」）：57 处 / 21 文件逐点补 `indication = null` + 独立 interactionSource。**先试的全局捷径 `LocalIndication provides ripple(color = Transparent)` 实测无效**（设置行按下仍 0x1C→0x19 压暗，M3 不按传入色画）→ 回退成逐点清；**教训：全局 provider 也要实测**。脚本第一版把多行写法插成**重复具名参数**，靠编译点名抓到（行尾是 `(` 时要向前看有没有 interactionSource/indication）。P6 给网格拖动与 r163 标签行的 `graphicsLayer` 补 `shape`，深色底上阴影本就不可见、**未单独量化**。实测竖切：改后按下与静置完全一致，点按仍能导航；`DeckScreen` 242 / `AlbumsGridContent` 226 / `SettingsScreen` 202 全不变 |
| r166 | **浅色模式拖动阴影不再罩住文字**（用户浅色实拍报障，r165 那条「未量化」的账）：r165 把 `shape` 补在**外层整列 layer**（封面+名称+张数）上，只是把矩形罩子改成圆角矩形罩子。重做 = 阴影移到**封面 Box**（已 clip 12dp）+ `AppAlbumGridCard` 加 `isDragging`；标签行改成**阴影与 clip 共用同一个 `rowShape`**（中间行实际直角）。**浅色+深色各拍两图实测干净**，并把「任何视觉改动双主题各测一遍」写为第 9 节开头的硬规矩。附带一条 Edit 事故教训：插参数时 old_string 多带 4 行、new_string 没带回 → 静默删参数，**签名区改完立刻 Read 回看** |
| r167 | **图库下拉刷新拆开（用户报障⑤，拍板「圈等相册，NAS 后台扫」）**：此前刷新把 `awaitScanSettled()` 算进去（一轮 PROPFIND 几十秒，文档记过 85 秒），而**相册那一半根本没等**（`onReloadAlbums` 只是 `resumeReloadTick++`）。现在 `MainActivity` 加独立标志 `albumReloadInFlight`（不复用 `isLoading`，那个会闪整屏加载态）+ 挂起版 `onReloadAlbums`（`snapshotFlow … first { !it }` + **15 秒保险丝**）；**删掉 `onNasRefreshAwait` 参数**，NAS 只发起不等；段头在 `SyncUiState.Scanning` 期间显示**「扫描中…」**，四行走粘性结论不闪 0。实测（深色）：1 秒圈还在、**3 秒已收**；段头「扫描中…」深浅色各 dump 到一次，圈收后 NAS 仍在跑（同步页「上次扫描」更新、瓦片回填真封面）。⚠️ 浅色模式**没重新计时圈时长**（模拟器卡在启动加载），已进第 8 节待验。`DeckScreen` 242 不变、`AlbumsGridContent` 226→222。**另抓到一次忘抬版本号就装机**，重抬 160/0.53.12 重新全量构建+重跑单测 |

| r177 | **NAS 备份范围「选 13 显示 14」实锤修复**：`syncFolders` 按 RELATIVE_PATH 前两段存键，文件夹被删/改名/媒体库重建后**旧键残留选择集**——头部「已选 N 个」按选择集计数，弹窗却只列现存文件夹，失效键被数但看不见。模拟器注入「2 真实 + 1 失效」复现（头部 3、列表只亮 2）。修法：`FolderPickerDialog` 末尾加「以下 N 个文件夹当前不在手机上（仍然计入范围，点一下可去掉）」段——**不自动清除**（媒体库重建时文件夹会暂时消失，自动清会让勾选集悄悄缩水，清空 = 「全部」语义反转） |
| r178 | **相册删空后自动从图库消失**：`galleryVisibleAlbums(albums, showHidden)` 纯函数——回收站扣减后计数 0 的系统 bucket 相册不再显示（`albums` 传入前已被 `adjustAlbumCounts` 扣减，恢复照片后自动回来）；**用户自建 Tabula 图集豁免**（`Pictures/Tabula/` 前缀，容器语义，删空也留着继续归类）。+6 单测。模拟器端到端验证（播种 lqb178 → 删除 → recycle_bin 恰 2 项 → 瓦片 508→507） |
| r179/r180/r181 | **查看器进入处置手势（用户澄清：只加在点开照片后的单图查看器，宫格不加）**：r179 组件层加 opt-in `onDeleteImage`/`onClassifyImage`（上滑绿提示「松手移入回收站」/下滑蓝提示「松手选择图集归类」，阈值 180px + 垂直主导防斜滑）+ 手机图集接线；r180 系统相册页同款接线；r181 改 **Initial pass 手写**（视频页 AndroidView 会吞事件，垂直主导过半阈值才消费抢占，播放器交互不受影响）。r183 回归实测：软删 ✓ / 列表摘除 ✓ / 水平翻页不受干扰 ✓ |
| r182 | **全 App 死符号清仓**：11 个零引用 private 符号实锤，删 8 个净删 116 行（AlbumManager undo 旧家族整链 + AlbumMapping 连坐两类型 + AlbumDialogs 两死构件 + Theme 两死色值），dex 复查确认。GenieEffect 等 4 文件 6 个死符号**未删**（脚本切割两次切坏文件已回滚），留 Edit 手工 |
| r184 | **交接文档一致性审计**：核对 5 个出货包 ↔ 5 条 spec ↔ HANDOFF 表三者齐全；补漏 r181 行（视频手势结构性缺口） |
| r185 | **删除弹窗文案如实化**：r174 起相册多选删除已是软删（可还原），弹窗却仍写「永久删除，无法恢复」→ 改为「移入回收站…可在回收站还原」。纯文案 |
| r186 | **分组年份「58814」修复（用户真机截图报障）**：部分截图时间戳存**微秒**（2026 微秒 ≈1.79e15 当毫秒 = 58814 年）。`GalleryGrouping.normalizeMillis` 统一纠偏（<1971 ×1000 按秒 / >2101 ÷1000 按微秒 / 正常不动），+4 单测。**年份问题第三变种**（前两：r121 EXIF 天文数字、epoch 0）——统一收口于此 |
| r187 | **菜单合并（用户拍板）**：「隐藏相册」≡「从列表移除」实为同一 `hideAlbum` 调用（r174 造成）→ 删「从列表移除」菜单项，保留带确认弹窗的「隐藏相册」 |
| r188 | **手机独有清单查看器上滑软删**：组件层加 `onDeleteEntry`/`onClassifyEntry`（RemoteViewerEntry 版，按当前页分流）；手机独有虽内容在本机但走远端管线（`images=emptyList`）故必须用 Entry 通路；软删 + `viewerRemovedKeys` 立即摘除。NAS 独有/大小不同不接（镜像删除危险区） |
| r189 | **回收站网格规格统一**：16dp 边距/12dp 缝隙 → 4dp/2dp（与相册宫格同规格）。用户报「选中圆圈位置不统一」——圆勾代码两处本就一致（TopStart+6dp+24dp），差异全在网格几何 |
| r190 | **NAS 四清单按天/月/年分组**：`groupByTime` 通用纯函数（时间戳纠偏、null→「未知时间」、按序切组守恒，+4 单测）+ `BrowserItem.isHeader` + `MediaBrowser` 双模式整行标题（`GridItemSpan(maxLineSpan)`）+ `CollectionScreen`「分组」chip，四份清单一次全覆盖 |
| r192 | **手机独有查看器下滑归类**：`onClassifyEntry` → `toRecycleImageFile()` → `AlbumPickerDialog` → `copyImagesToAlbum`（与相册页「复制到图集」同链路带 Toast） |
| r193 | **视频照片混排（用户需求，半成品）**：`photosForAlbums` 含视频（id 串号由 uri 基 key 化解）+ `PhotoGridItem` 视频首帧/播放角标/不给设封面 + `getAllBucketsWithInfo` 合并视频表计数。**但图集取条目的查询没改，用户次日回「依然不能混排」→ r194 收口** |
| r194 | **混排真正落地**：新增 `getMediaByBucket`（照片+视频归并）接进相册详情页与系统相册页；计数规则收成 `BucketMedia.withVideoCounts`（首屏与操作后两条路径同一规则，纯视频文件夹不冒成图集）；身份键全落 URI（去重/存在性/筛选回表/LazyGrid key/Coil 缓存键/弹窗封面）；`queryImageFromUri` 修三处硬伤；视频可归类/复制/移动（`mediaCollectionFor` 按类型选表 + `getAllMedia()` 找 key）；文案 `AlbumCountLabel`；瓦片 `VideoTileFrame` 共用。+15 单测 → 643 |
| r196 | **NAS 侧实况/录屏识别**：`NasMediaFeatureRules` 三态纯规则（命名命中=是 / 候选未测=null / png·视频=否）+ `NasTailProbe` 尾部 64KB 探针（只认 206）+ `nas_content_feature` 表（存"测过但不是"）+ 三处清单 entries 改「本机结论优先，查不到按命名/内容判」+ NAS 同步页「抽样检测实况（200 项）」。+14 单测 → 657 |
| r195 | **查看器视频页整屏化（方案 A）**：视频页跳出照片比例框（Pager 与页内 box 都不套 graphicsLayer/clip，SurfaceView 黑屏定案），控制栏与画面成一块居中，「1 / N」保留；`ViewerInfoSheetHeight` 统一 380dp；牌堆大图补 `onRequestFullscreen`。**整理范围 NAS 段（方案 A）**：那颗按钮从本机深扫改成 `scanAndPlan`（真扫 NAS、只读），深扫行退回图集/月份段，chip 置灰提示指对地方 |

### 7.1 如何复查「闪退但没栈」类问题（r120 的方法，务必保留）

ART 对**单个方法的 dex 寄存器数**有 255 硬上限；超了不是编译错误，是运行时把**整个类**判 `VerifyError`
拒绝加载，表现为**装完点图标立刻闪退、logcat 里没有应用栈**。Compose 巨型函数很容易撞线。

```bash
# 1) 从 APK 里解出 dex
unzip -o app/build/outputs/apk/debug/app-debug.apk 'classes*.dex' -d /tmp/dexdump
# 2) 找目标方法，看 registers / ins
"DEXDUMP" /tmp/dexdump/classes.dex | grep -A3 "DeckScreen"
# 3) 超过 250 就要开始打包参数（data class + 函数头局部别名，函数体零改动）
```
`dexdump` 在 `$ANDROID_SDK/build-tools/<ver>/dexdump.exe`。
**⚠️ 必须在全量构建上量**（`assembleDebug --rerun-tasks`）：增量编译产物会把同一个函数报成
254 寄存器（r154 实测），全量重编才是 243 —— 用增量结果会误判成"快撞 255 了"。
真机侧佐证：`adb logcat -b crash` 里会有 `VerifyError`，但**往往被系统吞掉**，别指望它。

**关键教训（务必读）**：用户说"选中图片后图片会缩小一点"时，我第一轮理解成"打开查看器后的尺寸"，
答非所问被批评。**收到反馈要逐字琢磨、列出候选解读、对照代码找到"原版有而现版无"的确切差异点再动手。**

---

## 8. 待办池与已知限制（每轮结束必须同步本节）

### 待办池

| # | 事项 | 说明 / 前置条件 |
|---|---|---|
| **R235 ✅** | ~~系统字号放大时网格被撑坏~~ | ✅ **r235 已出货（spec 235，209/0.53.61）**：先算清"只有固定高度容器会被撑坏"，紧凑档只挂日历日格（>1.15× 省掉「张」单位字），新增 `FontScalePolicy` + 把算术不变量写成单测。⚠️ 余项：§0.2 **G13** 字号实测；月格/年条经算术判定不动，若目视仍难看则说明有"固定高度之外的约束（宽度截断）"，需实测再定 |
| **R234 ✅** | ~~视频不能按时长筛（ImageFile 没有时长字段）~~ | ✅ **r234 已出货（spec 234，208/0.53.60）**：`durationMillis` + `DurationBucket` 四档，两处筛选行有 chip，null 不参与。⚠️ 余项：§0.2 **G12** 五项目视（**含"真机核对 MediaStore 时长列到底有没有值"，这条能一票否决**）；瓦片显示时长与整理范围时长档没做 |
| **R233 ✅** | ~~重复/相似照片没有独立清单，只能靠牌堆一碰碰一组~~ | ✅ **r233 已出货（spec 233，207/0.53.59）**：专项清理页 + 纯函数取舍层（+11 单测）。⚠️ 余项：§0.2 **G11** 六项目视（**含"第一次比对全库要多久"必须拿到秒数**）、"你这库到底有几组重复"仍未知；阈值三档没做（引擎不收外部阈值，硬加就是养第二套判定），质量档"最清晰那张"属清单第⑤项没做 |
| **R232 ✅** | ~~撤销只在牌堆，其余删除入口一次都没有~~ | ✅ **r232 已出货（spec 232，206/0.53.58）**：软删撤销覆盖四个入口，回收站还原与撤销共用 `restoreSoftDeleted`。⚠️ 余项：§0.2 **G10** 四项目视；**隔离区批删的撤销仍未做**（不可逆 WebDAV DELETE，需做成"确认弹窗 + 延迟提交 + 离开页面必须提交"，单独一轮） |
| **R231 ✅** | ~~对标主流相册：分享入口完全不存在~~ | ✅ **r231 已出货（spec 231，205/0.53.57）**：`ShareIntents` + 四处查看器「分享」+ 两处多选批量「分享」；ClipData 逐条授权与跨族合并类型各有回归测试（基线 748→757）。⚠️ 余项：§0.2 **G9** 四项目视（含"分享到微信后核对收到的张数"）；**牌堆大图（ViewerOverlay）的分享本轮有意没做** —— 它的视频胶囊在播放控制栏 trailing 里，照片/视频两种落位要一起定，留下一轮。用户已拍板后续顺序：②撤销全覆盖 → ④重复清单 → ⑥视频时长筛 → ⑪字号自适应 |
| **R230 ✅** | ~~日历视图张数胶囊压封面 + 选中/未选中分不清~~ | ✅ **r230 已出货（spec 230，204/0.53.56）**：效果图量化后拍板 **A＋S1** —— 封面 36→30dp、格高 56→58dp、张数从贴底浮层改为格子底部独立一行（默认字号下浮层顶边 36.1dp vs 封面底边 36dp，间隙只有 0.1dp；1.3× 字号压进封面 4.3dp）；选中格加 2dp accent 描边 + 日期胶囊变实心 accent（浅色下原选中底色 `#E6F1FB` 比**任何**有照片的未选中格都浅，只换底色是反的）。GATE 748/0/0/8、dex 232、无新增单测（`TimePeriod` 语义与序列化未动）。⚠️ **余项 = §0.2 G8**：三条设备目视一条没做（模拟器仍起不来），其中「字号 1.3× 不再压图」和「选中区别于 ≥22 张忙日」必须看得到才算数 |
| **R222 ✅** | 月份 Tab 三级下钻（用户拍板开工，已四轮收官，199/0.53.51） | 五决策点按推荐 + 追加 G3：①`CleanupScope.periods` 多段 ②月份 Tab 隐藏时间 chip 行、快筛折叠 ③月多选+日层单月拖选并集 ④持久化 ⑤年横条。落地 spec 222（数据层 +8 单测）/223（`MonthDrilldownPicker` UI + 固定区精简 + 启动恢复）/224（端到端）/225（死链拆除 -122 行）。⚠️ **余项全在 §0.2**：A1 分组 chip 发现性待拍板、B2 真机目视封面与拖选手感、C1 浅色月 Tab 截图、D1/D2 月份旧 UI 死链可选清理 |
| **R203** | 时间日历页（方案 A 月历网格）✅ **r203 已出货（2026-11-06）** | 拍板 5 点全部落地：A 月历网格 / 拖选连续日期 / 1 张封面 + 张数角标 / 恢复「选日期」chip（不新增独立页）/ 记住上次月份与选择。`CalendarRangePolicy` + 13 单测、`CalendarRangePicker` 全屏 Dialog、`AppPreferences.calendarSelectionRaw`、`AlbumCleanupScopePage` chip 接线、本轮补 `NasBacklogCountsCalc.timeOk` 的 `TimePreset.RANGE` 分支（含 rangeStart/End>0 防御）。GATE 730/0/0/8、aapt2 190/0.53.42、模拟器深色全链路实测（拖选 3→5、过滤、记住上次）。⬜ 余项：浅色主题月历截图、真机 190 补装 + 目视拖选手感。⚠️ 与效果图的差异（已留痕）：底部按钮是「应用范围」而不是「开始整理」（选完只写回整理范围），别当 bug |
| **R202 ✅** | ~~查看器上滑删/下滑归类缺过渡、手机独有清单没提示~~ | ✅ **r202 已做（spec 202，四项口径用户拍板）**：`ViewerSwipePolicy` + 10 单测；提示条按当前页能力统一；跟手 + 飞出淡出后才 invoke；提示条 110ms 淡出、归类弹窗淡入；视频页避让 graphicsLayer。模拟器深浅各验、dex 242/112、门禁 717/0/0/8、真机装 189。⚠️ **手机独有清单该页设备侧未目视**（模拟器 PHONE_ONLY 0 条、真机前台是小红书），需用户切回两清后看一眼 |
| **R202-V** | r202 顺带查到、但本轮未授权修的两项 | ① `PhoneOnlyItem.toRecycleImageFile()`（`CollectionPages.kt:689-690`）在 `uris` 为空时返回 null → `softDeleteToRecycleBin` 空列表静默 return，项却仍从列表摘除（「删完没提示」的第二种解读）；② 查看器没有牌堆那条 `UndoSnackbar`「已移入回收站 + 撤销」。用户本轮只选了「补拖动中绿/蓝提示条」，两项如实留白 |
| **R201 ✅** | ~~开 App 就自动扫手机 + NAS；「实况」「屏幕录制」不要置灰~~ | ✅ **r201 已做（spec 201，四项口径用户拍板）**：冷启动本机深扫（`MediaFeatureScanPolicy` 缓存够新跳过、等视频落地）+ chip 恒可点/扫描进度/`scanVersion` 自动回填 + NAS 首次必扫沿用 15 分钟节流 + NAS 自动扫限 WiFi。设备实测：清 `scan_meta` 后冷启动 0→1 行（13342 项）、chip `enabled=true clickable=true`、二次启动 `shouldScan=false`；NAS A/B 关 WiFi 报告 7 行不变 / 开 WiFi 7→8 行。门禁 707/0/0/8、dex 242、aapt2 188/0.53.40、深浅各截图。**真机已装 188 并于 21:56 代测浅色主题**（chip 可点、筛选生效、29044 项重扫 590ms），见下行 |
| **R201-V** | r201 剩余未目视/未验项 | ① 「扫描中 N%」瞬时 hint 帧：✅ **r208 已目视**（模拟器设备端连拍法命中 331ms 窗口：回执行「正在扫描 2000 / 13339 （14%）」+ 进度条，前后帧 A/B 留证 `.shots/r208_scanning_*`；类型 chip 的「扫描中 N%」小字 hint 仅首次安装首扫出现，如实留白不抢拍）。② 真机**深色主题**未切（未改用户系统主题；模拟器深浅已各截图）。③ 真机关 WiFi/走蜂窝的 A/B 未做（模拟器 mock NAS 已 A/B：7 行不变 → 7→8 行）；真机日志只佐证当前活动网络判为 `wifi=true metered=false`。④ r175–r200 历史待验项仍按本表过。真机 2.8 万项深扫耗时 ✅ 已由 21:56 代测拿到 |
| ~~V1~~ | ~~探针结论「重启后不再重复测」的设备目视~~ | ✅ **r198 顺手补验通过**：全新进程、mock NAS 8645、库里 146 条带 `nasurl\|` 前缀的结论；点「抽样检测实况（200 项）」直接显示「没有需要测的项：命名规则已经认出全部实况，或没有够大的 jpg/jpeg 可测」，且 `adb logcat -s NasProbe` 没有新的 `wrote=` 行 —— 结论确实从磁盘读回来了，没有重拉任何尾部字节。r197 当时没做到只是模拟器输入失联，不是功能问题 |
| **V2** | r196「探针跑完库里 0 行」根因未定位 | 同一台模拟器、同一份 mock 数据：r196 两次全新进程跑完后 `nas_content_feature` 0 行且 WAL 从未被碰，r197 写了 146 行。差异只有「写后读回那条 COUNT」与「我用外部 sqlite3 手工插过一次（触发一次 checkpoint）」，都不能排除。**真机装 r197 后看自检那句「已入库 N 条」**：若 N=0 说明写入侧另有问题，回执就是为这种情况准备的 |
| **V3** | 真 NAS 的探针命中率（决定 C1/C4） | r197 在 mock 上测到 43%，那是**我造的数据**（60 命中/80 不命中），不代表真 NAS。真 NAS 探针池实测 10734 项。需真机跑一次「抽样检测实况（200 项）」：≥1% 才开 C1（浏览即测）+ C4（本页按钮），≈0 就只留 A |
| **③ ✅** | 同步报告/历史 | ✅ **r198 已做**（方案 A）：`nas_scan_report` 每轮一行，NAS 同步页「清单与隔离区」里「同步历史报告」进列表、点开看明细；深浅双主题实测。留最近 200 条。真机未验 |
| **⑧ ✅** | ~~目录健康检查~~ | ✅ **r199 已做（spec 199）**：用户拍板「挂进历史明细展开 + 显式 Migration 3→4」。`nas_scan_report` 加 `prunedDirs/problemItems` 两列、库 3→4 并写 `MIGRATION_3_4`（**设备实测装前 3 行旧报告一行没丢**），`recordScanReport()` 落名单，`NasHistoryScreen` 明细加二级展开「目录核对」；深/浅各截图。**真机界面未目视**（用户手动）。⑤④⑥ 已由 **r200** 一次做完（见下行）。 |
| **⑤④⑥ ✅** | ~~系统通知 / 定时时段 / 断点续传~~ | ✅ **r200 已做（spec 200）**：④ WorkManager 真后台周期（只读扫描 + 充电/WiFi 约束 + 允许时段二次判）、⑤ 后台扫完/大批差异两条通知（可关、需 POST_NOTIFICATIONS）、⑥ 手动「继续上次」（逐身份断点 + 重扫跳过已完成）。设备实测 Worker SUCCESS / 报告 4→5 行 / 两条通知 / 深浅截图；断点卡片按 §11 注入并还原。**真机未验**（收尾时掉线）。**NAS 批次已全部收官**：③✅ ⑧✅ ⑤④⑥✅，①明确不做、⑦建议不做、②⑨未点名 |
| **A2** | 真机端到端验收（剩余部分） | 已验：NAS 瓦片/勾选动画/远端查看器/扫描节流/清空回收站→系统最近删除（r123）。**剩余：镜像删除完整流程需用户手动走一遍**（图库→相册→长按选→删→隔离区看→放回）。MIUI 上 UI 自动化不可靠，别硬刚 |
| **A3** | 积压清理与熔断恢复验收 | 需一次成功的真实扫描（模拟器 0 字节素材导致 0% 匹配率必然熔断）→ **在真机做** |
| **U5** | ~~字号 Typography token~~ | ✅ r107 已做（LqFont 八档，296 处替换，147 处漂移）。**待用户装机逐页复核**：整理范围页 / 查看器信息抽屉 / 设置页（批量动作栏已于 r152 定为 13sp 并经用户拍板）。若某页观感不对，改法是调 `FontSizes.kt` 里那一档或该点换档，不要写回字面量（有 `FontSizeTokenTest` 拦着） |
| ~~B（ETag 增量扫描）~~ | ~~扫描器 ETag/If-Modified-Since~~ | ❌ **r107 实测判死**：极空间 PROPFIND 的 HTTP 响应头**没有 ETag / Last-Modified**，发不了条件请求 → 原方案零收益。详见 spec 102 |
| ~~B′~~ | ~~目录级 lastModified 剪枝~~ | ✅ **r108 已落地**（spec 104）：冷启动 322 次 PROPFIND → **1 次**（模拟器+真 NAS 实测「列 1 个目录，跳过 321 个未变」，四清单数量 30022/0/0/2126 与全量逐项一致）。手动刷新仍永远全量。**真机上待复验**：首轮建快照，第二轮才见效 |
| ~~建议 3~~ | ~~牌堆"跳过"手势~~ | ❌ **用户 2026-11-03 拍板：不搞**（左右滑已是处置，再加跳过会混淆语义）——永久关闭，不再列 |
| ~~N1~~ | ~~Planner 产出的 phoneOnly 项 uris 全空~~ | ✅ **r139 定案关闭**：真机两次采样 items=340/withUri=340，缓存 DB 直读 340 个 URI——数据健康；r136 的 items=0 是旧缓存一次性现象（新缓存自愈），r137 空 uris 防御保留 |
| ~~R1~~ | ~~回收站两层语义重做~~ | ✅ **r114 实现（spec 112），r123 补齐去向**：统一软删 + 所有列表按回收站过滤 + 相册计数扣减 + 去向在回收站当场选 + 恢复前查文件是否还在。**顺带修掉此前未记录的缺陷：没有任何地方按回收站过滤列表，所以牌堆滑删的照片重启后会复活。**「NAS 隔离区」去向按用户决定取消。剩余待真机验的细项见下表 |
| ~~R2~~ | ~~报障 ① 定论~~ | ✅ **已结案（r113 + r123）**：真机自检显示 MediaStore 里确有 10 项已回收 → **App 链路正常**，是小米相册没列全。r123 进一步查清：**小米相册「最近删除」读的是 `/sdcard/DCIM/.globalTrash/`**，而 `createTrashRequest` 只改名 `.trashed-` 不进该目录 —— 这才是"看不到"的根因，已在小米系改走 `createDeleteRequest`，真机证实可见（spec 121）。差 1 项的问题仍存疑（当前自检 21 项 / 相册可见 16 项），**不再追**，除非用户再提 |
| ~~建议 5~~ | ~~DeckScreen 拆分~~ | ✅ **大手术收官（r133-r145，用户拍板）**：DeckContent **253→158**、主函数 **253→243**（五轮：UI 子树 r133 + 四次参数打包 r141/r143/r144/r145）、DeckScreen.kt 3275→2755 行。dexdump 门禁继续。**真机已回归**（r150–r153 装机使用中） |
| r127/r130 进展 | 已抽出 consolidateAlbums / orderForCleanupMode → DeckAlbumOrdering.kt（+7 单测）、LoadingState / EmptyState → DeckScreenStates.kt；DeckScreen **3275 → 3066 行**。**下一步**：DeckContent 本体寄存器手术（253→目标 <250），需真机回归，留待用户醒后专项 |
| ~~P1~~ | ~~「固定相册」是假按钮~~ | ✅ r117 已修：接上既有 `pinAlbum(name)`，并补 `pinnedRefreshKey` 让界面能刷新 | `MainActivity:1646` `onPinAlbum` 只有 `TODO` + 一句 Toast「固定相册: xxx」，点了什么都没发生。要么实现（AppPreferences 已有 `pinnedAlbumNames`，只是没写进去），要么把入口撤掉 |
| ~~P2~~ | ~~「重置排序」是假按钮~~ | ✅ r117 补实、**r151 才真修好**：`resetAlbumOrder()` 先只清了手动锁，而"无锁但有使用记录"时排序按频率得分走 —— 重置当帧生效、重启就弹回（r151 模拟器复现）。现在同时调 `clearAllUsageRecords()`，实测重启后顺序保持 | `MainActivity:1411` `onResetTagSorting` 只弹「排序已重置」，`albumManager.resetAlbumOrder()` 方法不存在（代码里自己注释了）。同上：实现或撤掉 |
| ~~P3~~ | ~~手机独有清单绕过 App 回收站~~ | ✅ **r124 彻底修复（spec 122）**：用户拍板与相册一致——删除改走 `performDeleteBatch` 软删链路（App 回收站 + createDeleteRequest），文案改回「移入回收站」，列表按回收站过滤。端到端待真机复验 | `PhoneOnlyCollectionScreen` → `PhoneDeletion` → 系统 trash（`NeedsUserConsent`），**不经 App 回收站**，与 r114「统一软删」不一致。语义上可辩护（"手机上多出来的"直接进系统回收站更省一步），但需要明确成文，否则下次又会当成 bug |
| **P4** | 相册页两个上下文菜单仍是 Material 默认 | `AlbumViewScreen:640`（更多）/`:1580`（设为封面）用的是 `DropdownMenu`，虽已手工深色化，但和 r116 统一的底部面板形态不同。它们是**上下文菜单不是筛选**，性质不同，暂未改 —— 若要彻底统一可一并换 |
| ~~P5~~ | ~~列表行 / 按钮的 Material 水波纹要不要跟瓦片一起清掉~~ | ✅ **r165 已扫完（用户「一起就弄了」）**：57 处 / 21 文件逐点补 `indication = null` + 独立 interactionSource，全 App 按下只剩触感。⚠️ 想省事用 `LocalIndication provides ripple(color = Transparent)` 的全局捷径**实测无效**（设置行按下仍 0x1C→0x19 压暗，M3 不按传入色画）—— 要清就逐点清。复查漏点：`grep -rn "\.clickable\s*[\{(]" app/src/main/java` 再逐个看有没有 `indication` |
| ~~P6~~ | ~~拖动抬起的阴影是矩形~~ | ⚠️ **r165 那版改错了地方**（只给外层 layer 补圆角 shape，阴影边界仍是整列=封面+文字，浅色模式照样罩住文字），**r166 重做并双主题实测**：阴影移到封面 Box（12dp 圆角）、标签行改成 clip 与阴影共用 `rowShape`。四张截图（浅色/深色 × 瓦片/标签行）都干净。**教训已升格为第 9 节开头的硬规矩：视觉改动浅色+深色各测一遍** |
| ~~U6~~ | ~~牌堆下滑归类：标签条不标"该图已在此图集"~~ | ✅ **r160 已恢复（用户拍板，spec 160）**：三模式标签全部带勾——`AlbumDropTarget`（SWIPE_AUTO）chip 14dp 勾 / `FixedTagBar`（FIXED_TAP）13dp 勾 / `AlbumSelectionSheet`（LIST_POPUP）行尾 16dp 蓝勾。语义 = 当前照片 bucketDisplayName ↔ 图集 systemAlbumPath 末段；纯视觉不改行为。模拟器双模式视觉验证通过（弹层+常驻条截图） | 已做 |
| ~~建议 6~~ | ~~回收站按来源相册分组~~ | ✅ r110 已做（spec 106）：纯函数 `RecycleGrouping.cells()` + 顶栏分组开关，模拟器播种 4 条跨 2 相册实测标题横跨整行、组顺序随排序方向 |
| ~~建议 7~~ | ~~系统相册页补筛选栏~~ | ✅ r109 已实现（spec 105）：复用 `FilterChipMenu` + `CollectionFilters/Sorts` + `mediaFeatures`，查看器翻页范围改为筛选结果。**待真机验观感** —— 模拟器该 AVD 无系统相册分区，`onSystemBucketClick` 无入口 |

### 已实现但**尚未真机验收**的清单（接手后优先让用户过一遍）

| 轮次 | 待验点 | 怎么验 |
|---|---|---|
| r203 | 时间日历页（方案 A） | ✅ r203 的全屏 Dialog 形态已被 **r204 取代**（月历并入月份 Tab），深浅双主题与过滤/记住上次在 r204 重验通过；遗留验证项并入 r204 行 |
| r204 | 月历并入月份 Tab | ✅ **模拟器深浅双主题已验**（2026-11-06）：月份 Tab 直出月历卡、点 3 号→chip「11/3」+「开始整理 · 4 张」（与角标同源）、点开始→牌堆 4 张首张 2026-11-03、普通滑动纯滚动不误框选、年月选择器跨年正确、清除/记住上次正常、封面视频两修后角标齐全。✅ **r205 巡检补齐影响面**：图集 Tab（RANGE=11/4 过滤 9 张同源）/ NAS Tab（chip+四清单过滤）/ 月份 Tab（scope 高亮恢复、空月下月历仍在）全部正常，零新 bug。⬜ 余：真机装 191 后目视**长按拖选**手感（adb 注入起点恒偏一格，人手待验）与真实照片封面加载 |
| r205 | r204 影响面回归巡检 | ✅ **docs only 已完成**（2026-11-06）：崩溃 0 新增；图集/NAS/月份三 Tab 的 RANGE 过滤与 chip 全部正常；11/3 图集空态查实为根目录无 bucket 遗留视频（数据如此非 bug）；spec 197–202 断档说系误判已更正。✅ 遗留视频已由 r206 清干净（MediaStore 0 残留） |
| r206 | 月份文案统一（UI 统一轮） | ✅ **模拟器已验**（2026-11-06）：月历头「2026年11月」/年月选择器「3月」与全 App 标准一致；r204 新代码 UI 走查其余全合规；探针视频清理后月历角标与「本月 128 张」自洽。⬜ 余：真机 192 补装（与 190/191 一并） |
| r207 | 编译警告清仓（代码结构轮） | ✅ **完成**（2026-11-06）：主源码警告 20→15，剩余全为有意保留的行为风险类（spec 207 有清单：Room 迁移/EXIF 旧 API/BitmapFactory/AlbumUsageTracker Nothing? 待专项）；r161 死符号（r199 已清）与 r187 死弹窗（已不存在）两条挂账考古更正。模拟器冒烟正常。⬜ 余：真机 193 补装 |
| r222–r225 | 月份 Tab 三级下钻（四轮） | ✅ **模拟器深色全链路已验**（2026-11-06，spec 222–225）：年行 12 柱分布/月沉浸网格点选 128 张同源/点 5 日拆段 127 张/chips 单删/清空回归/prefs 重启恢复「两 chips+127 张」/开始整理进牌堆首卡 11-04 批次 11 张/r225 退役后复验零回归。⬜ **余见 §0.2**：B2 真机目视（封面加载+长按拖选人手手感）、C1 浅色月 Tab 截图、D1/D2 死链清理 |
| r209 | 年月选择器年份下限（bug 排查轮） | ✅ **模拟器已验**（2026-11-06）：年份行 1996..2027、选 1996-05 后重开选择器当前年高亮在行首（动态包含分支）；真机老照片年份从此可达。⬜ 余：真机 194 补装 + 真机老照片实际跳转目视（如有 2016 前素材） |
| r210 | mock NAS 解锁五项历史待验 + 文案如实（UI 统一轮） | ✅ **模拟器已验**（2026-11-06）：r196 Live 角标（228 项全带）与实况筛选「103/228」、r173/r174 多选底栏浮层（深色；浅色未拍成如实记）、r195 NAS 段头。⚠️ r190 分组 chip 藏横滑第二屏——发现性改进**待拍板**。⚠️ **隔离区牌堆 2125 张来源未定位**（quarantine_count=0/无 QUARANTINE 行/快照表 mock 228 项/PROPFIND QA 404/实时 PROPFIND 无缓存；全程零写操作）→ r213 bug 排查轮深挖 |
| r212 | 「NAS·隔离区 2125」深挖（待验项轮） | ❌ 结论被 r213/r214 两次修正，最终见 r213/r214 行 |
| r213 | 「NAS·隔离区 2125」破案（bug 排查轮） | ⚠️ 方向对（截图素材）但归因不全——s 系列之外回收站里还有同类 |
| r214 | 「隔离区牌堆混叠」最终定案（UI 统一轮） | ⚠️ w1.png 确为界面截图素材，但「查看器解释」未覆盖冷启动叠影——见 r215 勘误 |
| r215 | 探针图清理 + 叠影现象（代码结构轮） | ✅ 清理 23 条（保留回收站引用的 w1）。⚠️ 叠影结论被 r217 勘误（「dump 实锤」系幻影缓存），真现象=回收站竖长瓦片，见 r217 行 |
| r211 | AlbumUsageTracker 类型撒谎修复（代码结构轮） | ✅ **完成**（2026-11-06）：`optString("sessionId", null)` → `optString().ifEmpty{null}`（写侧 null 不写键，严格等价）；r207 保留警告 15→14。挂账考古：r187 死弹窗 r199 已清。⬜ 余：真机 196 补装 |
| r217 | 叠影排查再收敛（bug 排查轮） | ⚠️ r215「dump 实锤」系幻影缓存（老坑三演）；真现象=回收站竖长瓦片——终版见 r218 行 |
| r218 | 「叠影现象族」终版定案（UI 统一轮） | ✅ **非 bug，专项关闭**（2026-11-06，docs only）：回收站是 StaggeredGrid 瀑布流（RecycleBinScreen:304），瓦片 aspectRatio=width/height 钳到 [0.5,2]（:655）——w1.png（1080×2400 竖图）渲染成 1:2 高瓦片是**设计行为**，与 r217 bounds 量测吻合。r210-r217 全部观察=瀑布流里一张 2023 界面截图素材的正常渲染。**五轮误判根因：没第一时间读布局模型代码**（教训终版入库）。⚠️ 真机不在线：190–196 补装仍挂账 |

**📌 叠影现象族终态索引（r210–r218 九轮，读这一段即可，历史行保留作过程留痕）**：
「NAS·隔离区 2125 张牌堆」从未存在过——r210–r217 反复观察到的画面 = **回收站瀑布流（StaggeredGrid）里 w1.png（2023 年真机隔离区界面截图素材，2125=截图像素）的正常 1:2 竖图瓦片**（aspectRatio 钳到 0.5 下限），外加一次 uiautomator dump 幻影缓存误导（r215）与查看器/网格的观感混淆。App 隔离数据链全程自洽（r214 定案），**零 bug 零改动**。素材已清（s 系列 10 条 + 根目录 23 条；w1 在回收站保留）。教训终版：①界面截图素材会与实机 UI 1:1 混淆，先 pull 文件看内容；②dump 与截图矛盾时两者都不可单独采信；③UI 观感异常先读布局模型代码。
| r202 | **手机独有清单查看器的拖动提示条** | ⚠️ 模拟器 `nas_backlog_item` 只有 `NAS_ONLY|228`、PHONE_ONLY 0 条（结构性熔断）进不去；真机 22:45 装机时前台是小红书，按 §9.2 停手。真机切回两清后：图库→手机独有→点开一项→短距离上滑（别过 180px 阈值）应见绿条「松手移入回收站」、下滑应见蓝条「松手选择图集归类」。代码条件 + `ViewerSwipePolicyTest` 远端页用例已覆盖，**没写成目视通过** |
| r202 | 查看器处置动画真机手感 | 模拟器已量化（图片上移 60px / 缩小 8% / 220ms 飞出）；真机照片多、视频页 SurfaceView 是否同样不黑屏需真人手感确认 |
| r109 | 系统相册页的筛选/排序栏观感 | 真机图库 → 系统相册 → 看顶部 chips 与底部面板。**r158(夜间续) 修正归因**：「模拟器进不去」的根因不是 AVD 无系统相册分区——是 `AlbumsGridContent`（DeckScreen.kt ~2358）调 `CategorizedAlbumsView(systemBuckets = null /* 简化：只显示 App 图集 */)` **有意关掉了系统相册区**，SystemBucketRow 入口不渲染（模拟器库里有 500+ bucket 数据，入口一恢复即可验） |
| r114 | 软删过滤 + 相册计数扣减 + 恢复 | 删一张 → 回相册看数量少 1 → 回收站恢复 → 数量回 1 |
| r118–r119 | 下拉刷新 7 处（图库主页 / 相册页 / 4 个 NAS 清单 / 隔离区） | 每页下拉一次，确认动画顺、内容真的重查 |
| r124 | 四清单选择顶栏（取消/已选 N 项/全选）+ 底栏只留图标动作 | 任一清单页长按勾选，与相册页对比 |
| r118/r124/r128 | 手机独有清单删除 | 选 1 项 → 「移入回收站」→ **无系统框**（纯记账软删）→ 项消失 + App 回收站多 1 条 + 文件仍在原目录；清空回收站后才进系统最近删除（小米相册可见，r123 链路） |
| r117 | P1 固定相册 / P2 重置排序 | **P2 ✅ 模拟器已验（r151）**：三个自建图集播种成 C→B→A + 使用记录，点「重置标签排序」→ 立刻 A→B→C，**重启后仍是 A→B→C**，`album_usage.json` 记录清零。**P1 ✅ 模拟器已验（r157，顺带修出一个实锤）**：播种 31 个 lq-pin-* 系统相册触发收纳 → 其他图集取出 → 重启仍在主列表 ✅；但**当场不刷新**（r157 根因：DeckGalleryNavArgs 死字段，spec 157），r157 修复后当场刷新待装机复验 |
| r123 | 清空回收站 → 小米相册「最近删除」可见 | 已在真机端到端验过一次；用户再自己删一张复验 |
| r146 | 熔断期「手机独有」「大小不同」的文案 | ✅ **模拟器已目视验收**（MATCH_RATE_TOO_LOW 态）；真机上若也处于熔断，看同一处 |
| r146 | 四清单网格的 Live/录屏 角标 | ✅ **真机目视验收通过（r150 补验）**：手机独有 342 项 → 类型筛「实况」筛出 **127 项**，每格右上角正常显示 **"Live"**。深扫全库命中 9696（实况 9695 / 屏幕录制 1）。**"录屏"角标仍未验**：全库只有 1 条屏幕录制，不在手机独有里 |
| r152 | 批量动作栏统一后的真机观感（相册页 / 四清单 / 隔离区 / 回收站） | 真机已量：相册页与手机独有页动作文字 bounds 同为 `y=2544..2616`；回收站底栏也已验。**四清单其余页 / 隔离区模拟器 0 项、未目视** —— 真机上任选一页长按勾选复核即可 |
| r153 | 回收站查看器的**动作**在真机上没点过 | 真机只验了打开/观感（`1 / 3` + 信息胶囊 + 恢复/删除按钮）。「恢复 / 彻底删除」只在模拟器上点过（3→2 项、弹系统确认）—— 真机上要动真实数据，需用户自己点或明确授权 |
| r154 | 图集批量面板的真机观感 | 只在模拟器验过。真机：图库长按图集 →「操作」→ 看底部面板（屏蔽/隐藏两个复选 + 说明 + 取消/确定），**别真的点确定**（会改图集的屏蔽/隐藏状态） |
| r155 | 隔离区下拉刷新圈转到 PROPFIND 真结束（第 6 处 await） | 隔离区下拉刷新一次：圈应转到列表真刷新完（2126 项 PROPFIND 有耗时），不再 600ms 就消失 |
| r162 | 夜间冷启动白闪是否真消失（**模拟器已 A/B 量化**：改前 7 帧 250,250,250 / 改后 7 帧 26,26,26） | 真机：系统夜间模式 + App 主题设「跟随系统」→ 从桌面冷开（先上滑杀进程）看第一眼；再把 App 内主题手动设「深色」而系统设浅色，看是否仍闪白（这条组合只有真机能验） |
| r162 | 手机图集瓦片抬到 Body 15 后长图集名的截断 | 真机图库页看 Camera/日期名那一行；若嫌截得早，反向做法是把 NAS 四格降到 Caption/Micro（同一组 LqFont 档位，一行可翻） |
| r163 | **长按拖动的真机手感**（模拟器已验：拖 2 行、落点正确、`manualLocks` 落盘、重启保持） | 真机 设置→图集标签管理→长按一行：应重震起手、行抬起跟手、上下边缘自动滚动、换位轻震、松手落位。⚠️ 拖完**记得拖回原样**，否则会留一个 7 天的手动锁盖住默认张数序 |
| r163 | **行内「可见性」眼睛开关在加了拖动后是否还点得动**（**模拟器没测到**：整行现在挂了 `detectDragGesturesAfterLongPress`，理论上长按未触发时不吞点击，但没实测） | 真机点一下行尾眼睛 → 该行变暗（alpha 0.45）+ 图标换成闭眼；再点回。**模拟器上此项待补**（本轮收尾时 MediaProvider 被 2.7 万行删除卡死，App 反复 ANR，无法操作） |
| r163 | 「重置标签排序」在真机上走一遍（**模拟器没走完**：本机 MediaStore 视频表 2.7 万行陈旧空图集，列表太长，滚到底没成功） | 真机图集数量正常，一屏到底：点「重置标签排序」→ 确认 → 应回到**按张数倒序**，Toast 文案「已恢复按图集张数排序」 |
| r167 | **浅色模式下刷新圈的时长**（深色已实测：1 秒还在、3 秒已收；浅色当时模拟器卡在启动加载，没重新计时） | 真机浅色：图库顶部下拉一次，圈应在 1~3 秒内收（不再转几十秒）；同时 NAS 清单段头应显示「扫描中…」，扫完自己变回「同步差异 · HH:mm 更新」并把四行数字回填 |
| r167 | **相册重读 15 秒保险丝** | 真机照片多（数万项），确认相册重读一般在 15 秒内完成；若经常触顶，把上限调大或改成"进度态"而不是硬超时 |
| r168 | **手机侧规模熔断的文案与"不给重建基线按钮"**（⚠️ 模拟器**结构上走不到**：那 2561 项与 NAS 匹配率 0%，`goneWithNasCopies` 恒为空。只有 8 条单测证据） | 真机上把相册权限临时关掉（设置→应用→两清→权限→照片→拒绝）再进 同步页→扫描并预览：应显示「手机上读到的条目比上次少得太离谱…请确认相册权限仍开着，再重新扫描一次」，确认按钮灰掉，且**不出现**「只重建基线」。验完把权限开回去 |
| r168 | **「去系统确认移入回收站（N 项）」按钮**（本轮没执行任何删除，没截到图；批量授权逻辑有 3 条单测） | 真机同步页执行一轮含"NAS 消失→扔手机原件"的计划 → 结果卡应出现该按钮；点它弹**一个**系统框，确认后列表少掉的项数与按钮上的 N 对得上（改前只会处理最后一个身份） |
| r168 | **部分失败也提交基线**（新语义；单测已钉，真 NAS 上没法人为造出"一半 MOVE 失败"） | 观察口径：若某轮结果卡出现「NAS 失败：…」，下一轮**不应**把同一批文件报成"NAS 消失了"。出现即回滚此改动并复查 `postExecution` |
| r169 | **两处拖动在真机上各走一遍**（模拟器已完整验过写入 + 冷启动，但注入手势与真人手指仍有差别） | 图库长按一个瓦片拖到别处、标签管理长按一行拖两行：松手后顺序应立刻变，**下拉刷新 / 杀进程重启后都不弹回**；「拖动排序保持」到期后才回落到按张数倒序 |
| r169 | **标签列表尾行的下两角**（⚠️ 模拟器 507 行滚不到底，只有首行的上两角拍了深浅两张图） | 真机 设置→图集标签管理，滑到列表最底：最后一行应只切下方两个圆角，与上一行严丝合缝，顶边不再出现内凹 |
| r170 | **逐项放行 Dialog**（模拟器两端一致，走不到熔断态） | 真机上制造一次规模熔断 → 熔断卡片点「逐项过目并放行」→ 应列出消失项、默认全不勾；只勾 1 项确认后结果卡应显示恰好 1 项动作，其余不动 |
| r170 | **412「只重试失败项」**（要在备份根造同名文件才有 412） | 隔离区还原撞 412 后，提示应说明「原位置已有同名文件」，按钮应只重试刚才失败的那几项，不必重新勾选 |
| r170 | **Failed「重新扫描」与清单不清空** | 扫描/执行中途断网 → 四份清单数字不应闪成 0，页面应有「重新扫描」按钮，点它可恢复 |
| r172 | **「上次执行同步」与剪枝名单展开** | 真机执行一次同步后出现「上次执行同步：…」；冷启动剪枝轮点「查看跳过的 N 个目录」，名单条数应与「跳过 N 个未变」一致 |
| r163 | **「拖动排序保持」是否真生效**（r163 首次接线，此前该设置完全无效） | 设成 1 天 → 拖一次顺序 → 次日（或改系统日期）再看：应已回落成按张数倒序。模拟器上也可用改系统日期快验 |
| r160 | U6 归类勾标真机观感（模拟器已目视验证） | 牌堆整理时下滑归类：照片已属的图集 chip/行带勾，且只有命中的带勾。三种标签模式各看一眼 |
| r145 | **整理范围页的入口演示**（长期悬案：spec 107 时代起模拟器考古一直没找到主入口；牌堆浏览态无触发，三处触发都在清理模式内部/空态/回收站 onDismiss） | **请用户演示实际进入路径**（真机上从哪进整理范围），agent 据此补审计或修入口可见性 |
| r147 | 回收站清空弹窗的分相册明细 | ✅ **模拟器已目视验收**（3 项 / 3 相册）。**尚未验的只有折叠分支**：相册数 >3 时最后一行「另有 X 个相册 · Y 项」只有单测覆盖（模拟器素材不够）。真机上回收站项数多，一打开就能看到 |
| r148 | 下拉刷新时瓦片跟手下滑 + 回弹（图库 / 相册 / 系统相册 / 四清单 / 隔离区） | 模拟器已验（拖动中 `新建图集` 799→988、松手回 799）。**手感部分被 r149 取代**，看下一行 |
| ~~r149~~ | ~~下拉刷新零滞后~~ | ❌ 成果被 r150 整条回退（用户改口径），无需再验 |
| r150 | 下拉刷新新形态：页面不动 + 圈在标题栏下方 + 圈转到真刷完 | 模拟器已量化（`新建图集` 799→799；圈转 85 秒 = 扫描真实耗时；`inset=108dp` 截图确认位置）。**真机待他判断**：① 圈的位置够不够低；② 相册详情/系统相册/四清单三页的圈位置我没动（它们的框在顶栏外），要不要也下移 |
| ~~r173~~ | ~~真机补装 164~~ | ✅ 已过期：11-04 22:38 实测真机已是 **165 / 0.53.17**（用户自行安装），补装 164/165 两行都不用做了 |
| r173 | **NAS 四清单多选底栏统一后的浅/深观感** | 模拟器结构性熔断、清单为空进不了多选态，没截图到；代码层已改成与回收站/相册页同款 `AnimatedVisibility` + 单层 `BatchActionBar`。真机任一清单长按勾选，对比相册页底栏：整条滑入、未勾选时不占底部空间、按钮间距一致 |
| r173 | **复制/移动到图集真机走一遍** | 模拟器探针已完整复现（含系统写授权框）；真机装 164 后选 1 张不重要的照片试「复制」应出 Toast「已复制 1 张到「X」」，「移动」应弹系统写授权框、允许后当前相册张数 -1。**别拿重要照片做移动实验** |
| ~~r174~~ | ~~真机补装 165~~ | ✅ 同上，真机已是 165，此项过期 |
| r174 | **NAS 四清单多选底栏浮层观感（浅/深）** | r174 把 `CollectionScreen` 从 Column 占位改成 Box 浮层；模拟器结构性熔断进不了多选态，没截到图。真机任一清单长按勾选：底栏应浮在网格上、不把网格顶短，整条滑入，与相册页/回收站一致 |
| r174 | **回收站选中角标（左上圆勾）真机观感** | 模拟器浅/深截图已验；真机再目视一次，确认不再是右下角圆点变方框 |
| r174 | **「从列表移除」真机走一遍** | 相册详情「更多」→「从列表移除」→ 确认 → 图集列表应少一项、Toast 说明照片未删除；到图库「显示隐藏」应能恢复。别拿重要相册乱试，验完恢复 |
| r181 | 视频手势（组件层 Initial pass） | ✅ 已修（r193 之前）。视频页 AndroidView 吞事件 → 手势改 Initial pass（垂直主导过半阈值才消费，播放器点击/进度条不受影响）。**r181 记的「结构性缺口」到 r194 才真正闭合**（r193 只改了显示层，条目查询没改，视频进不了图集）——现在相册宫格直接含视频，点开即用同一套手势 |
| r185 | 相册删除弹窗文案 | ✅ 已改为「移入回收站…可在回收站还原」（行为未变，原文案失实） |
| r186 | **分组年份 58814** | ✅ 已修（`normalizeMillis` 单位纠偏）。**验法**：Screenshots 相册开「分组·按天」，年份应是 4 位数正常日期 |
| r187 | 菜单合并 | ✅ 「从列表移除」已下线，只剩「隐藏相册」（确认弹窗 + 图库「显示隐藏」可恢复）。其确认弹窗现为不可达死代码，**留 Edit 手工清**（不夜间切大块） |
| r188/r192 | 手机独有清单查看器手势 | ✅ 上滑=软删（onDeleteBatch 同链路，删完自动翻下一张）；下滑=归类到图集（AlbumPickerDialog + copyImagesToAlbum 带 Toast）。**真机 340 项待用户手验**（模拟器熔断进不去） |
| r189 | 回收站选中圆圈位置 | ✅ 网格规格统一（16dp 边距/12dp 缝隙 → 4dp/2dp，与相册宫格同规格）。**验法**：回收站长按选中，圆勾位置应与相册页一致 |
| r190 | NAS 四清单按天/月/年分组 | ✅ 四清单筛选行有「分组」chip；组标题占满整行；时间戳经单位纠偏，读不到时间归「未知时间」组。**真机验**（模拟器熔断） |
| r193 | ~~视频照片混排~~（r193 只做了半成品） | 见下一行 r194 —— 本轮条目查询没改，模拟器/真机都还是"图集里没视频" |
| r194 | **图库查看器图/视频混排** | ✅ 模拟器深/浅各实测：探针图集「2 张照片 · 2 个视频」+ 查看器 1/4 双向翻页、真实 `Camera`「1 张照片 · 4 个视频」+ 5/5↔4/5↔3/5；视频复制/移动都兑现（授权框「modify 2 items」含视频、`_id` 不变地换目录）。**真机要补看两条**：① 601 视频 / 17 图集的观感与**首屏张数跳变**（照片先到先整理，视频后台落地那一刻才补齐）② **系统相册页**（模拟器该 AVD 无系统相册分区、进不去，本轮没验） |
| r196 | **NAS 侧实况/录屏识别** | 模拟器**没验成**（NAS 同步处于关闭，设置页只渲染启用那一行，探针按钮不渲染）。真机装 0.53.35 后看两处：① 图库→NAS 清单→「NAS 独有」→ 类型选「实况」，应能列出 `MVIMG_*` 那批（改前一律列不出）且格角标显示 Live；② NAS 同步页「抽样检测实况（200 项）」的命中率数字（决定要不要开"浏览即测"）。⚠️ 启用 NAS 会触发一次 30k 项扫描，只读，但**别点执行** |。✅ **r216 模拟器补验双销**：①Live 角标/实况筛选「103/228」✓（r210）；②「抽样检测实况（200 项）」回执「没有需要测的项：命名规则已认出全部实况或没有够大 jpg 可测」——稳态闭环（已测结论持久化不重测+命名优先+回执如实）✓。真机侧仍建议按原两条目视（30k 项扫描规模不同）
| r195 | **查看器视频页整屏 + NAS 段真扫 NAS** | ✅ 模拟器深/浅实测视频页（控制栏 bounds 竖屏 `y=2288..2351`、横屏 `y=1462..1525` 成一块居中；「1 / 5」保留；1/5→4/5 翻页无黑屏）。**真机要补三条**：① 整理范围→NAS 段那枚「扫描 NAS」（模拟器没有 NAS 结论时该段不出现，只做到编译+分支核对；点它只会 PROPFIND 只读，**不要点执行**）② 牌堆点开视频的「全屏」按钮（模拟器牌堆批次里没视频卡）③ 照片页观感（走未改动的 else 分支） |
| 旧 | 分组 1970 边缘（**待拍板**） | 坏元数据文件（dateModified≈0，真实世界≈无元数据文件）在「按天」下显示「1970-01-21」组标题。三种处理：显示「未知时间」/钳到当前日期/照实显示（现行为）。概率低，**等用户选** |
| r180 | 宫格按天/月/年分组 + 系统相册页手势接线 | 已做：相册详情筛选行新增「分组」chip（无/按天/按月/按年），组标题占满整行；分组与排序正交、查看器批次不变。**验法**：相册详情点「分组→按天」看组标题。系统相册页查看器手势同款已接；手机独有/NAS 独有/大小不同因远端管线不做（日间拍板是否值得重排） |
| r179 | 图库单图查看器加牌堆手势（上滑删/下滑归类） | 已做（手机图集）：查看器未缩放时上滑软删+自动翻页/关查看器，下滑弹「归类到图集」（复制链路带 Toast）；拖动中有绿/蓝提示条。**验法**：相册点开任意图，上滑/下滑各试一次。NAS 清单与系统相册页同款接线在下一轮 |
| r178 | 相册照片删完，相册不自动从图库消失 | 已修：回收站扣减后 0 张的系统相册不再显示（Tabula 自建图集豁免，删空也保留当容器）。**验法**：把某相册照片全部删掉（软删）回图库看瓦片消失，回收站恢复一张看瓦片回来。**连带已修（r185）**：相册页删除弹窗文案改为「移入回收站…可在回收站还原」（按 r174 实际行为如实化） |
| r177 | NAS 备份范围「选 N 显示 N+1」类报障 | 已修：失效文件夹键（文件夹被删/改名后残留）在弹窗末尾「以下 N 个文件夹当前不在手机上」段可见、可点去掉。用户可核对自己手机上多出的那 1 个是不是这类；在弹窗里点掉即可 |
| ~~r194~~ | ~~真机补装 181（当前最优先）~~ | ✅ **已过期 / 已更正**：21:50 装机前实测真机是 **187 / 0.53.39**（不是旧文档写的 186，说明 187 后来装上过）；无线调试恢复后按装机新规补装 `两清-r201-开App自动扫描-0.53.40.apk` → **188 / 0.53.40**（含 r177–r201 全部）。装机当时前台是系统设置，只 `install -r`、未点任何 UI；旧包不删 |
| r201 | **✅ 真机补装 188 + 21:56 代测 r201 浅色主题** | `install -r` 成功、`dumpsys package` 核对 188 / 0.53.40。**实测**：冷启动 `shouldScan=false`（缓存够新跳过）、`NasAutoScan wifi=true metered=false throttle=true`；chip `enabled=true clickable=true`、点「实况」筛出 9635/30/3/1/1 张；重扫 29044 项 **590ms / 命中 9678**。截图 `.shots/r201_device_*.png`。**剩下的按本表逐项过**：④ 后台开关、⑤ 通知观感、⑥ 断点卡片，以及关 WiFi/走蜂窝时 NAS 自动扫不发请求 |
| r201 | 「扫描中 N%」瞬时帧（模拟器 + 真机均未目视） | 真机 29044 项重扫实测 **590ms**，比模拟器还短；21:56 点击「重新扫描」后立即 dump 也只拿到扫完态（回执仍是「已扫 29044 项」）。逻辑由代码 + 单测覆盖，不写成目视通过 |
| r175 | **底部诊断长条不再出现（用户手动）** | 模拟器深/浅各删一张探针、Toast 窗口内 2.5s / 4.5s 各截图均无长条；MIUI 的 Toast 外观与 AOSP 不同，真机装包后拿一张**不重要**的照片删一次，确认那条黄色长条真的没了 |
| r176 | **回收站顶部自检条已移除（用户手动）** | 装 167 后进回收站：首屏不应再出现「『彻底删除 → 经系统最近删除』到底成没成，点右边查一下 / 自检」那一行；照片网格应直接顶到标题栏下方。**诊断信息导出仍应能读到 lastAttempt**（能力保留、只是不常驻）。本轮按用户要求未装机、未截图 |
| r176 | **两条诊断 UI 一起目视（用户手动）** | 同上一次操作把 r175 底部长条与 r176 顶部自检条一起验；按新规矩，这类 UI 改动若要 agent 复验才需要深浅双主题，本轮用户自己验 |

### UI/交互不统一审计（~~删除线~~ = 已处理）

| # | 问题 | 状态 |
|---|---|---|
| ~~U1~~ | 两种蓝色混用（007AFF / 0A84FF） | ✅ r85 统一 0xFF007AFF |
| ~~U2~~ | 两种查看器 | ✅ r94–r97 统一为 `SwipeableViewerOverlay` |
| ~~U3~~ | 删除确认方式不同 | ⏸ 不统一：系统弹窗是 MediaStore 平台要求，NAS 直删用自定义弹窗，语义本就不同 |
| ~~U4~~ | 空态样式四种 | ✅ r98 `EmptyStateView` |
| ~~U5~~ | 字号无 token | ✅ r107 `LqFont` 八档（见第 7 节） |
| ~~U6~~ | 缩略图管线不同 | ⏸ 维持：本地 content URI vs WebDAV URL，数据源本质不同 |

### 已知限制

- **NAS 远端视频流在模拟器上不稳定**（221 MB / WebDAV Range），真机流畅度未系统验证。
- 牌堆/网格里的 NAS 视频只显示首帧，不在卡片内播放。
- 模拟器素材大量 0 字节（`TeslaCamR168/SentryClips/*`），
  **"视频打不开：文件可能是空的"在这个环境是预期现象**，不代表真机问题。
- 模拟器图库"其他相册"502 项，滚动偶发回弹到旧位置（列表刷新时序），未修。
- **远端查看器的 Genie 入场动画无法用截图证明**（瞬态），只能靠真机手感验收。

### 可完善方向与下一步路线（2026-11-03 全面审视；均未拍板，按性价比排序）

| # | 方向 | 说明 | 量级 |
|---|---|---|---|
| ~~1~~ | ~~图库大网格接 mediaFeatures~~ | ✅ **r146 已做，但描述是错的**（spec 105 早就更正过：`featureLookup` 不用于画角标，图库页也没有照片大网格）。**真实缺口是四个清单页的网格不画角标** —— 已补 `CollectionEntry.badgeLabels()` + `BrowserItem.badges`。✅ **真机已验通（r150 补验）**：手机独有 342 项里筛出 127 项实况，每格右上角正常显示 "Live" | 已做 |
| ~~2~~ | ~~DeckScreen 剩余拆分（gallery 装配段）~~ | ✅ **r159 已做（spec 159）**：AlbumsGridContent/CleanupCheckpointEffects/AlbumBulkActionSheet 三函数迁入 `DeckGalleryGrid.kt`（594 行，internal），DeckScreen.kt **2834→2224 行**，调用点零改动。runbook 一次成型（docs/DECK-GALLERY-GRID-PLAN.md，留档）；教训：符号溯源脚本要收小写标识符，否则漏 compose 运行时助手（remember/dp 等被编译器点名补了 9 条）。剩余可拆：卡池/推荐逻辑（同法可行，无急迫性） | 已做 |
| 3 | **MainActivity 拆分** | 2148 行：全部路由 + 软删/回收站/查看器回调。**r161 定案：不做机械拆分**——TabulaApp 本体无寄存器压力（普查未上榜），20 个 content lambda 捕获集巨大，强拆走参数打包会重演 DeckUndoBar 的 253/254 负收益。若未来某函数真超 250，第一手段是函数签名散参数打包（r141 配方） | 关闭 |
| 4 | ~~回收站清空弹窗分相册明细~~ | ✅ **r147 已做**（spec 147）：纯函数 `RecycleClearSummary.lines()` 最多 3 行（含折叠行「另有 X 个相册 · Y 项」），相册归类复用 `RecycleGrouping.albumOf`；项数守恒由 8 条单测守着。模拟器 3 项/3 相册目视验过 | 已做 |
| ~~5~~ | ~~NAS 备份状态提示~~ | ❌ **用户 2026-11-04 拍板不做**：App 没有备份功能（只有同步差异扫描），"备份提示"是伪需求；扫描更新时间图库页 NAS 段头已有 | 关闭 |
| 6 | **2 万项列表性能** | 图库网格已 remember 缓存 BrowserItem；如用户报卡顿再 profiling，别提前优化 | 视反馈 |
| ~~7~~ | ~~下拉刷新过阈值后的"死区"~~ | ❌ **r150 作废**：用户改口径为"页面整体不下拉、不回弹"，内容位移与 `PullShift` 已整条删除，死区不再存在 | 作废 |

### 下一步路线（建议顺序，**2026-11-06 r225 后更新**）

> **唯一权威的未完成清单在 §0.2**（A 等拍板 / B 等真机 / C 模拟器可验 / D 死链 / E 卫生）。下面只是按代价排的推荐顺序。
> ✅ r222「月份 Tab 三级下钻」四轮全部收官（spec 222–225）；r201/r202/r203/r204 等历史轮均已收官。

1. **真机重连 → 先补装 199**（B1），再按 B2 目视 r222 三级下钻（封面 + 长按拖选手感），其余 B3/B4 按 §8 表逐条过。
2. **模拟器随手可做（C1/C2）**：浅色月 Tab 截图（先切浅色再冷启动）；长按拖选注入复现（可跳过，等真机）。
3. **可选代码清理（D1/D2）**：月份旧 UI 死链（`MonthInfo`/`buildMonthInfos`/`MonthCleanupItem`/`MonthInfoBuilderTest`）与 `MonthCalendarCard` 整组删除，约 -200 行 + -4 单测；**删前先 `git log -S` 考古**。D3 的 14 条警告是有意保留，别动。
4. **等用户拍板（A1–A3）**：r190 分组 chip 发现性 / 分组 1970 边缘 / 牌堆混排与卡顺序。收到答复再动代码。

<details><summary>历史路线（r203 时代，已过期，仅供考古）</summary>

1. ✅ **r203 半成品已收尾出货**（2026-11-06，190 / 0.53.42，见 §13 顶部与 spec 203）：RANGE 分支 / 全量门禁 / 版本 / spec / APK / 深色实测 / commit 全部完成，余浅色截图与真机补装。
2. **真机已装 189 → 按表过历史待验项**：21:56 agent 代测过 r201 浅色主题；r202 在模拟器深浅各验过。真机深色主题仍未切（未改用户系统主题）。
   按第 8 节表过。**最需要真机的几项**：视频混排外观 / 手机独有清单手势与归类 / NAS 四清单分组 /
   ⑧ 目录核对展开 / r175 底部长条与 r176 顶部自检条是否真的消失 / **r200 的后台扫描开关、通知、断点卡片** /
   **r202 手机独有清单的绿/蓝拖动提示条 + 查看器飞出动画真机手感**（模拟器已量化，真机待目视）；**r201 关 WiFi 时 NAS 自动扫确实不发请求**（真机 A/B 未做）。
3. **待拍板（2026-11-05 用户已批一批）**：
   - **D：NAS 优化清单已拍板** —— 做 **③同步报告 / ⑧目录健康检查 / ⑤系统通知 / ④定时时段 / ⑥断点续传**（r196 先插了一条 A 类：NAS 侧实况/录屏识别）；
     **不做 ①增量同步**（用户原话：NAS 的 App 已有这个功能）；**⑦选择性双向** 建议不做（误删红线），未反对。
     下一轮从 ③+⑧ 起（⑧要的目录快照地基与①同源，但只做健康检查、不做增量对账）。
   - **第 6 条（NAS 段扫描按钮）与第 7 条（查看器视频界面）已拍板方案 A 并于 r195 做完。**
   - **仍等用户回话的两条**：第 1 条要他给现场信息（推荐模式是哪个、整理范围类型是不是「全部」，
     否则分不清"被滤掉"还是"601/2.85 万概率太低"）；第 2 条要在 A/B/C 里选出卡顺序的归属。
   - ✅ **第 3 条「时间日历页」2026-11-05 23:05 已拍板**（用户看完 3 张效果图后选的，四项全选推荐）：
     形态 **A 月历网格** / **拖选一段连续日期**（直接接现有 `TimePreset.RANGE` 的 `rangeStartMillis/rangeEndMillis`，数据层零改动）/ **每天 1 张封面 + 张数角标** / **恢复整理范围页被隐藏的「选日期」chip 作为入口**（不新增独立页）/ **记住上次月份与选择**。
     3 张静态效果图 + 1 版可点击交互原型（切月、拖选、张数实时回执、重新进入记住上次）已交给用户；**原型确认后才写代码**，见待办池 R203。
   - **P4**：相册页两处上下文菜单（⋮ 更多 / 设为封面）改不改底部面板（建议不改）。
   - **分组 1970 边缘**：坏元数据显示「1970-01-21」组标题，显示「未知时间」/钳当前日期/照实显示。
3. **A2/A3**：镜像删除完整流程 + 熔断恢复（真机自然可达，用户手动）。
4. ~~小尾巴（纯代码卫生）~~ → ✅ **r199 已清**：r187 不可达确认弹窗 + `onDeleteEmptyClick/onDeleteEmptyAlbum` 参数链与 MainActivity 回调、4 文件 6 个零引用符号、连锁 AGSL 常量/imports 全部用 Edit 逐段删除并编译验证。
   **仍留 3 个历史零引用符号未动**（`GenieEffect.calculateGenieVerticesOptimized`、`AlbumDialogs.EmojiOption`、`AboutScreen.isNewerVersion/fetchLatestRelease`）—— 不在本次授权清单，见 spec 199。
5. 遇「清空回收站/系统最近删除」类问题：**先读 r122/r123 条目**（小米厂商差异已定案），别重走弯路。
6. 遇「时间/年份显示不对」类问题：**先看 `GalleryGrouping.normalizeMillis` 有没有覆盖到那个显示点**
   —— 年份问题已出过三次变种（EXIF 天文数字 / epoch 0 / 微秒单位）。
7. 遇「版本不对/分不清包」类问题：用 `aapt2 dump badging` 取证，别信文件名或提交信息。

</details>

---

## 9. 验收 SOP（避坑）

> **硬规矩（用户 2026-11-04 原话「你测试的时候要考虑到浅色模式和深色模式」；23:04 收窄「涉及到 UI、界面的时候才需要深色、浅色模式都测试，其他不需要」）**：
> **只有涉及 UI / 界面的改动才浅色 + 深色各测一遍**；纯逻辑 / 数据 / 提示文案等非 UI 改动不跑双主题，切换用
> `MSYS_NO_PATHCONV=1 $ADB -s emulator-5554 shell "cmd uimode night no"` / `… night yes`
> （切完要 `am force-stop` 重启 App 才生效）。阴影 / 波纹 / 描边 / 半透明遮罩这类
> **「跟背景同色就隐形」的东西，只测一个主题等于没测** —— r165 只测深色，
> 把「没量化」写进文档当遗留，结果用户浅色模式一眼看见矩形阴影框（r166 报障）。
> 另外：按住类手势要**抢帧**才拍得到瞬时态（`input draganddrop x y x y 6000` 后台跑 + 0.5~1.0 秒后截图）。
> **注入拖动的 duration 窗口很窄，别照抄数字**：图库瓦片长按后面挂了 600ms「进多选」定时器 +
> 40px `hasDragged` 阈值，而长按等待期又不能越过 touchSlop —— r169 实测 200px / **5200ms** 能进拖动，
> 345px / 8.8s 与几版 6000ms 都进不去；标签管理页没有那个定时器，7000ms / 276px 即可。
> 想验「排序能不能持久」这类状态，优先用播种法（直接写本地 json）而不是跟注入器较劲。

### 9.1 模拟器

```bash
ADB=C:/Users/Xingcong/AppData/Local/Programs/scrcpy/adb.exe

# 1) 宿主 App 会抢前台，先禁掉；禁掉后偶尔把我们的一起停用，补 enable
MSYS_NO_PATHCONV=1 $ADB -s emulator-5554 shell "pm disable-user --user 0 com.tdashcam.studio; pm enable com.liangqing.photos"
# 2) 启动
MSYS_NO_PATHCONV=1 $ADB -s emulator-5554 shell "am force-stop com.liangqing.photos; monkey -p com.liangqing.photos -c android.intent.category.LAUNCHER 1"
```

⚠️ **r195 实测的两个装机验证坑**（本轮在这里白烧十几分钟）：
1. 冷启动**首帧要 16 秒**（`logcat | grep Displayed` 给 `+16s303ms`，库大就是这个价）。这期间
   `InputDispatcher: Not sending touch gesture ... NO_INPUT_CHANNEL`，**所有 tap 被丢弃**，
   看起来像"点了没反应"。所以启动后要等 `adb shell dumpsys window | grep mCurrentFocus`
   出现两清的窗口名，再开始点。
2. `monkey -c LAUNCHER 1` 有时把 app 起在后台（前台仍是 launcher，而 `uiautomator dump` 会**静默失败**、
   `cat` 出的是上一轮的旧 xml → 读到过期界面）。稳妥写法：`am start -n com.liangqing.photos/com.tabula.v3.MainActivity`
   + 每次 dump 前删掉旧文件（或换文件名），并核对 dump 真的成功。

UI 操作优先用 MCP 的 `android_ui_describe`（拿 bounds）→ `android_ui_tap`（按 bounds 点）；
截图仅作辅助（900 宽缩放，**别按截图坐标点**）。`uiautomator dump` 偶发 null root，重试即可。

造测试素材（只在模拟器）：
- 竖屏视频：`adb shell screenrecord --time-limit 5 /sdcard/x.mp4` → cp 到目标路径 → 广播
  `MEDIA_SCANNER_SCAN_FILE`。
- ~~模拟器"图库/相册"只统计图片，视频要从隔离区或牌堆进入查看器~~ —— r194 起图集含视频，
  这条作废。造一个"照片+视频同在一个文件夹"的探针图集（r194 实测可用，比翻 500 个瓦片快得多）：
  ```bash
  adb -s emulator-5554 shell "mkdir -p /sdcard/DCIM/lqMix && cp /sdcard/DCIM/Camera/lq-gps-test.jpg /sdcard/DCIM/lqMix/a.jpg && cp /sdcard/DCIM/Camera/lq-video.mp4 /sdcard/DCIM/lqMix/c.mp4"
  for f in a.jpg c.mp4; do adb -s emulator-5554 shell "am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/DCIM/lqMix/$f"; done
  # 用完清干净：先按 _id 删 MediaStore 行（content delete --where "_id=N"），再 rm 文件；
  # 只 rm 不删行，图库张数还会继续算它。带空格的路径要整串放进双引号里给 shell。
  ```

### 9.2 真机（无线，serial 见第 2 节）

- 屏幕 1200×2670；截图是 810 宽缩放，**按截图坐标点必须乘 1200/810 ≈ 1.481**；
  能用 `uiautomator dump` 拿真实 bounds 就别目测。
- 真机**有真实 NAS 连**，远端链路、EXIF、信息胶囊都能实测 —— 远端相关改动优先在真机验。
- 真机数据现状（2026-11-02）：照片 2.85 万 / 57 相册，视频 601 / 17 相册；
  NAS 独有 1820、手机独有 410、大小不同 0、隔离区 2126。
- **绝不执行**忽略/隔离/删除等破坏性动作；勾选后记得取消。
- **操作真机前先确认前台是两清**：`adb -s <serial> shell dumpsys activity activities | grep topResumedActivity`。
  用户常在手机上用别的 App，脚本化的 tap/swipe 会落到那个 App 里（r154 实际发生：长按落进了「路由设置」）。
  发现前台不对立刻停手，改在模拟器验。
- 若必须做删除类实验：**只动自建 `lq-*` / `zz-lq-*` 探针文件**，实验前备份
  `run-as com.liangqing.photos cat files/recycle_bin.json > /data/local/tmp/rb_backup.json`，
  实验后还原并删干净探针（含 `/sdcard/DCIM/.globalTrash/` 里的残留）。

### 9.3 验证既有改动的实用命令

```bash
# 查偏好是否写入（如节流设置）
MSYS_NO_PATHCONV=1 $ADB -s e152f205 shell "run-as com.liangqing.photos grep -o 'auto_scan_interval\" value=\"[0-9-]*' shared_prefs/liangqing-nas.xml"
# 查 App 回收站
MSYS_NO_PATHCONV=1 $ADB -s e152f205 shell "run-as com.liangqing.photos cat files/recycle_bin.json"
# 系统最近删除（Android 12+ 默认查询排除 trashed，必须直读库；模拟器可 adb root）
MSYS_NO_PATHCONV=1 $ADB -s emulator-5554 shell "sqlite3 /data/data/com.google.android.providers.media.module/databases/external.db \"select count(*) from files where is_trashed=1;\""
# 文件侧看 .trashed-* 前缀（ls -a）
# 小米的相册可见回收站是独立目录（r123 实测）：
MSYS_NO_PATHCONV=1 $ADB shell "ls -lat /sdcard/DCIM/.globalTrash/ | head -20"
# ⚠️ adb 的 content query 默认也排除 trashed 行，加 is_trashed=1 也没用；
#    要数系统最近删除只能用 App 内自检（MATCH_TRASHED=MATCH_ONLY）或直读 external.db
```

---

## 10. 与用户协作的约定（很重要）

1. **中文交流**；给结论 + 证据（截图 / 命令输出 / bounds），不长篇解释。
2. **他会审查输出**：不要用"应该/大概"下结论；没实测就直说没实测。
3. **不要为每一步请示**：能按顺序推完就推完；停下时说明是"改完+验完"的边界，不交半改的包。
4. **视觉一致性高于局部美观**，且**改动必须复用既有构件、不新造轮子**（2026-11-02 明确要求）：
   新页面先找同类场景的既有实现当基准 —— 批量动作栏→相册页、空态→回收站/`EmptyStateView`、
   瓦片→`AppAlbumCard`、设置项→`SettingsItem`+`CustomBottomSheet`。
5. **用户反馈要逐字琢磨，严禁按第一理解抢跑**（被批评过"很容易漏掉我说的关键信息"）：
   先列候选解读 → 对照代码找"原版有而现版无"的确切差异 → 再动手。
   他说"直接照搬原版"时，以原版实现为唯一基准逐项对照。
6. **视觉参数拿不准先列方案让他拍板**（他会逐项拍板，如瓦片尺寸/排布方向）；
   拍板结果写进 spec。
7. **跨页面差异先评估语义是否真不同**，真不同就不强统，理由记进本文件（如 U3/U6）。
8. **不清楚就先问，别猜着干**（他原话："免得干无用功"）；但他不接受"二选一"式的请示，
   要**摊开全部选项 + 实测代价 + 否决理由**让他挑（他会加选项）。
   **2026-11-05 他再次点名并要求长期执行**：「不清楚的地方要多征求我意见，多出方案供我选择，免得走弯路。」
   判据：**方向不明 = 出方案 + 提问后停手等他选**（新页面/新交互还要先出可交互效果图再写代码）；
   与第 3 条不冲突 —— 第 3 条说的是"执行顺序不用逐步请示"，这条说的是"语义/方向必须先确认"。
   反面教材：r193 按第一理解把"混排"做成了池子+渲染，用户次日回「依然不能混排」。
9. **效率优先**：不为每件小事写交接文档（本次是他明确要求才写）；减少无谓的模型调用与 token。
10. **"刷新"必须是真的重查**，不是重绘；同理"修好了"必须有实测证据。
11. 每轮结束：**七件套**（见第 3 节末尾，含 3.1 的版本核对）。
12. **准确性绝对优先于 token 消耗**（用户 2026-11-04 拍板"千万不能出错"）：全量单测每轮必跑
   （不只出货时）、影响面查全再动手、证据必须来自工具输出、aapt2/dexdump 门禁不省。
   token 效率手段仍可用，但当与准确性冲突时，永远选准确性。
13. **自检的回执要读回那个副作用本身**，不要只报"我做了什么"（r197 教训）：r196 的探针按钮当场显示
   「已测 146 · 命中 63」，界面完全可信，而 `nas_content_feature` 实际 **0 行** —— 写侧存裸 URL、
   读侧查 `nasurl|<url>`，两边各自都"成功"，合起来永远查不到。凡是"写点什么"的自检，
   写完必须把那个东西读回来（本轮改成写后 `COUNT(*)`，少于测出数就明说「结论没写进去，重启后要重测」）。
   定位这类"两边都对"的缺陷，最省事的一招是**从外部手工造一份正确格式的数据，看 App 认不认**
   （`wrote=146` 而不是 145，一句回执就把键不一致钉死了）。
14. **KDoc 正文里不能出现 MIME 通配的字面量**（r231 一轮内踩两次）：`image/` 后面紧跟星号斜杠那两个字符
   会**提前闭合注释块**，编译器报的是「Missing '}.」这种和真实原因毫无关系的错，两遍才查到。
   要写就写中文（"图片类通配"）或引用常量名（`IMAGE_WILDCARD`）。同理适用于任何注释里的正则与路径通配。

---

## 11. 安全与隐私

- 仓库里**没有任何** NAS 凭据；凭据只在设备 SharedPreferences。
- WebDAV 必须用**未掩码账号名**（SMB 里显示的 `136XXXXXXXXX` 是掩码，填了会 404）；
  中文路径逐段 URL 编码；服务器支持 Range。
- 隔离区根路径可配置，默认 `临时备份/图片暂存/_liangqing_quarantine/<年>/<相册>/`。
- `CrashLog.diagnostics()` 导出诊断**必须**过滤密码字段。
- ⚠️ **模拟器 `emulator-5554` 连的是用户的真 NAS**（30042 项、隔离区 2126 项），那不是沙盒：
  **只允许扫描（PROPFIND 读）**，任何执行 / 隔离 / 清空 / 删除都**不许在模拟器上点**。
  真机上的用户照片同样一律不碰。
- **允许的实验边界**：改设备上 App 自己的本地状态文件（r169 就是直接写
  `files/albums_metadata.json` + `files/album_usage.json` 播种「拖完之后」的状态做 A/B）。
  规矩是**动手前各备份一份、验完 `am force-stop` 后原样写回并核对**（`locked=0`、顺序回张数倒序）；
  只动这一类本地数据，不碰 NAS、不碰相册文件。
- 凭据排查时**不要 cat 整个 `shared_prefs/liangqing-nas.xml`**（里面有密码）：需要判断状态就只读
  键名或走 UI；任何输出都不得包含密码值。

---

## 12. 接手建议顺序

0. **先看 §13 顶部 r201 与待办池 R201 行**：最新一轮已把「开 App 不自动扫 + 实况/屏幕录制置灰」做完，
   四项口径是用户拍板的（冷启动自动跑 / chip 可点带进度 / NAS 首次必扫沿用节流 / NAS 自动扫限 WiFi）。
   ✅ **r203 时间日历页已出货**（2026-11-06，190 / 0.53.42，见 §13 顶部与待办池 R203）：上一任写的四个文件沿用，本轮补 RANGE 分支后走完全部门禁与实测。无半成品在手。
1. 读本文件全文（尤其第 1、3.1、7.1、8、10 节）。
2. 跑一次基线：`bash .workbuddy/skills/liangqing-dev/gate.sh`（或 `cmd //c ".\\gradlew.bat :app:testDebugUnitTest --rerun-tasks --console=plain"`），
   确认 **717 / 0 failures / 8 skipped**。
3. 看第 8 节：**「已实现但尚未真机验收」那张表**是当前最该推进的 —— 让用户按表逐项过一遍，
   收到问题再修。**A3（真机熔断验收）** 需要一次成功的真实扫描；大手术（DeckScreen 寄存器）已收官，
   主函数 242 / 余量 13，**每轮出货前跑一次 dexdump 体检**即可。
4. **装机新规：真机连着就主动装最新包**（用户 2026-11-04 深夜明确「上轮写错了」）。21:56 用户改口「你来测试，我打开 app 了」，本轮真机由 agent 代测浅色主题；深色仍未在真机验（未改用户系统主题）。若要补装，
   最新包是 `两清-r202-查看器处置手势动画-0.53.41.apk`（**真机已装 189 / 0.53.41**），按第 9.2 快速过一遍主要页面，
   建立"当前长什么样"的基线认知。**根目录只放 APK，旧包一律不删。**
   **先 `aapt2 dump badging` 确认包内版本**（r131–r145 的包内全是 0.51.8，见第 3.1 节）。
5. 动手前先 `git log --oneline -15` 看最近节奏；spec 搜编号确认需求原文。
   **交接文档里的"待办方向"要先核代码再动手** —— r146 就遇到一条描述错误、前提不成立的（见 spec 146）。
6. 严格遵守：Edit 改 Kotlin（不用 node replace）、**七件套**收尾、旧 APK 不删、
   真机不碰用户照片、NAS 密码不入仓库不入日志。

---

## 13. 交接时的即时状态（2026-11-06 · r236 已出货 · 修 r231 查看器底栏回归；设备证据仍全欠）

**⚠️ r236（本轮）：用户抓到的是我 r231 的回归，性质是"算术没做够"，不是"代码写错"**
- 报错原话：「增加分享选择后，查看器选中图片后，底部的菜单栏排版有问题。」
- 根因一条算术就够：查看器画面框 = 容器高的 **90%**（`SwipeableViewerOverlay.kt:373`），上下各只留约 23dp；
  而 r231 把分享做成**动作槽那种 28dp 大按钮**插在最上方，底栏从两层变三层（≈170dp）⇒ 必然盖住照片下缘。
  分享只需要多"一个动作"，我却多给了"一行高度"。
- 修法沿 App 自己的规矩：**只加宽、不加高** —— 分享改成与「信息胶囊」同一行的一枚胶囊
  （同 22dp 圆角、同深色 62% 壳、同 15dp 图标 + 13sp 文字），r231 那个大按钮形态（`ViewerActionButton`）删掉不再有人用。
- 顺带按既有条矩处理视频页：底栏位置在视频页属播放控制栏（`showInfoPill` 正是为此在视频页隐藏），
  所以**视频页不给分享胶囊**，视频分享走多选批量条。要在查看器里给视频加分享，得连照片/视频两种落位一起定，单独一轮。
- **教训（与 §10 第 13 条同源）**：往浮在画面上的底栏里加东西，先算这一栏还能长多高，再决定加"一行"还是"一列"。
  设备不可用不是免于算术的理由 —— 这组数字当场就能算出来。
- ⚠️ 本轮证据仍只到"代码 + 门禁 + 算术"，GATE 776/0/0/8、`aapt2` 210/0.53.62；目视 → **G14**。
  如果他要的其实不是层数问题（两枚胶囊重叠/偏位等），需要一张截图才能定位。

---

**⚠️ r235（上一轮）：拍板说的是"给网格加字号档"，算完之后只有一处需要**

**⚠️ r235（本轮）：拍板说的是"给网格加字号档"，算完之后只有一处需要**
- **只有固定高度的容器会被字号放大撑坏**。按代码常量算 1.3× 下的高度：月格约 94dp 高、需要约 75dp（装得下）；
  年条高度自适应（不受约束）；批量条/瓦片角标同理。**只有日历日格紧** —— 固定 58dp，
  1.3× 下张数行顶边 35.7 vs 封面底边 30，余量 5.7dp。
- 所以紧凑档只挂那一处：`fontScale > 1.15` 时「12 张」→「12」（省单位字，数字与位置不动）。
  刻意**不做全局缩字号**（那是把用户的无障碍设置当没看见），也不缩数字、不把文字挪回封面（r230 刚治好）。
- 新增 `FontScalePolicy` 纯函数（阈值 + `textHeightDp` 用 CJK 1.35em 统一口径），
  并把不变量 `58 − 3 − 11sp@1.3× > 30` **写成测试** —— 以后谁改格高、封面高或字号，当场红，不用等眼睛。
- ⚠️ 目视仍没做到 → **G13**。同时提醒：如果目视发现月格/年条在最大字号下仍难看，
  说明问题在"固定高度之外"（宽度截断等），那是本轮算术覆盖不到的维度，要实测后再动。

**五项拍板已全部出货（r231 分享 → r232 撤销 → r233 重复清单 → r234 时长筛 → r235 字号档）**：
基线 748 → **776**（+28），版本 203 → **209**，dex 最高 232 → **239**（距 250 剩 11，已在 §0.1 挂警报）。
**五轮的欠账全部是同一类：设备目视（G9–G13）+ 两个必须由设备才有答案的数字（重复组数、全库比对耗时）
+ 真机核对 MediaStore 时长列有没有值（能一票否决 r234）**。模拟器仍起不来、真机停在 189/0.53.41（落后 20 个版本）。

---

**⚠️ r234（上一轮）：时长筛 —— 以及一句必须先做的核对**

**⚠️ r234（本轮）：时长筛 —— 以及一句必须先做的核对**
- `ImageFile` 此前**没有时长字段**，所以"清长视频"只能靠大小档凑（10 MB 的 4K 半分钟 ≠ 10 MB 的 30 分钟监控）。
- 补列时**两条视频查询路径都改了**（通用查询与 `loadVideos`）：只改一条的症状是"从这个入口进来的视频永远筛不到"，
  而界面完全正常 —— 这正是本项目反复出过的那类静默缺口。
- 硬规矩沿用大小档：**时长未知（null）在任何档位都不出现**，不把"不知道"演成"不是"。
- chip 只给相册详情与系统相册。四份清单页（NAS 独有/手机独有/大小不同/隔离区）**没有这一列**，
  所以有意不给 chip —— 给了就是一个点进去必空的入口（与 r226 下线 NAS 段空入口同一条理由）。
- ⚠️ **下一轮务必先做 G12 第⑤条**：真机核对 `MediaStore.Video.DURATION` 在用户库上到底有没有值。
  如果整库都是 null，这个功能等于没上线，而代码与单测全都会是绿的。
- GATE PASS 772/0/0/8、dex 最高 239 未变、`aapt2` 包内 208/0.53.60。

**连发四轮记要（r231 分享 → r232 撤销 → r233 重复清单 → r234 时长筛）**：用户按 ①②④⑥⑪ 拍板，
①②④⑥ 已出货，**⑪ 字号自适应是下一轮（唯一还没动的）**。②的隔离区那半（不可逆 WebDAV DELETE
要改成延迟提交）也仍挂着，见任务 #74 与 G10。四轮**全部只有"代码 + 门禁 + 产物"证据，没有一项设备目视**
（模拟器起不来，真机停在 189/0.53.41，落后 19 个版本）。

---

**⚠️ r233（上一轮）：效果图里我自己写错的两个前提，动手前查出来了**

**⚠️ r233（本轮）：效果图里我自己写错的两个前提，动手前查出来了**
- **「全库特征已在 media_features.db，读现成表即可」是错的**：`MediaFeatureEntities.kt:25-34` 的 `media_feature`
  只有 `uri / isLive / isScreenRecording / scannedAt` 四列 —— 没有 dHash、没有尺寸、没有字节数。
  指纹在 `ImageHashCache`（SharedPreferences，按 `hash_<uri>` 键，**懒算**），所以第一次打开要现场解码，
  而 `SimilarGroupDetector` **没有进度回调** —— 页面只能显示"正在比对全库…"，显示不出百分比。
  **耗时多久本轮没测**（设备不可用），界面与文档一律不许写"很快/几秒"。
- **「它能把重复照片找全」也不成立**：引擎最松可以到汉明 ≤14（连拍、挪一步重拍的都在组里），全仓没有 MD5/SHA。
  所以「一键清理全部重复」**只切字节数与分辨率都与保留张全等的那一刀**，其余相似组保持逐组确认；
  确认框正文第三行就把这条限制印在按钮旁边，页面文案统一说"相似"不冒充"精确重复"。
- 落地：`DuplicateInventory`（纯函数，11 单测）+ `DuplicateListScreen`（零新构件：`TabulaDialog`、
  `ActionIconButton`、"文字即按钮"、r198 外壳配色全复用）+ `AppScreen.DUPLICATE_LIST`（parent=DECK）
  + 删除只走 `softDeleteToRecycleBin`（天然带 r232 撤销条）并顺手 `invalidateSimilarGroupCache()`。
- 记两个技术坑：`compareBy(...)` 第三列配 `maxWithOrNull` 会选到 key **大** 的那张（与预期相反，已改显式 Comparator）；
  全仓本来就有 3 份字节格式化，本轮复用 `StorageStatsManager.formatBytesShort` 而没有加第 4 份。
- **寄存器警报**：DeckScreen 232 → **239**（加一个参数 + 两处透传所致），距 ART 上限 250 只剩 11。
  下一轮若还要往 DeckScreen 加参数，先跑 dexdump 再看能不能加。
- GATE PASS 768/0/0/8、`aapt2` 包内 207/0.53.59。⚠️ 设备目视仍没做到 → **G11**。

---

**⚠️ r232（上一轮）：撤销不再只是牌堆的专利 —— 但只做"可逆的那类"**

**⚠️ r232（本轮）：撤销不再只是牌堆的专利 —— 但只做"可逆的那类"**
- 四个软删入口本来就同走一条 `softDeleteToRecycleBin`，所以撤销在一处补就全覆盖；
  回收站「还原」的内联回滚逻辑抽成 `restoreSoftDeleted(images)`，还原与撤销**共用同一条**，
  不留两份各自漂移的回滚代码。
- 两个坑值得记：① 摘 `deletedImages` 要按 **key** —— 回收站里存的是 `.copy(deletedAt=now)` 的副本，
  撤销传回的是原始对象，按对象相等会一条都摘不掉（第一次写出来正是这个症状）；
  ② 放回池子时 `deletedAt` 清 0，留着时间戳等于"还在回收站"。
- **为什么不做成牌堆那种延迟提交**：牌堆的删除根本没落地（snackbar 超时才真删），延迟才有意义；
  软删是同步纯记账、文件与 MediaStore 都没动，反向操作既简单又是唯一诚实的形态。
- **两处有意没给撤销**：隔离区批删（WebDAV 真 DELETE，不可逆 → 只能做延迟提交，下一轮，见 G10 与任务 #74）；
  回收站「彻底删除」（去向本来就是系统最近删除或真删，给撤销等于发假后悔药）。
- 无新增单测（改动在 composable 状态机内，摘不出纯函数）；GATE 757/0/0/8、dex 最高 232、
  `aapt2` 包内 206/0.53.58。⚠️ 设备目视仍没做到 → **G10**。

---

**⚠️ r231（上一轮）：分享这条链路原本是不存在的**

**⚠️ r231（本轮）：分享这条链路原本是不存在的**
- 实测：全 main 源码 `ACTION_SEND`/`createChooser` 0 命中，Manifest 里连 FileProvider 都没有。
  它排在用户拍板五项的第一位（①分享 → ②撤销 → ④重复清单 → ⑥时长筛 → ⑪字号自适应）。
- 落地：`ShareIntents.kt`（纯函数 + `ShareTarget` + `rememberShareLauncher` + `launchShare`）、
  查看器 `onShare`/`onShareEntry` 成对参数（沿用 `onDeleteImage`/`onDeleteEntry` 的既有约定）、
  `ViewerActionButton` 复用动作槽形态、图集详情与手机独有各一条多选「分享」。
- **两条容易"看着成功其实丢了文件"的路径进了测试**：SEND_MULTIPLE 每条 URI 都要进 `ClipData`
  （只加 intent flags 时除第一条以外没授权）；图与视频混批时共用类型必须放宽，否则收方过滤掉另一类。
- **三处有意不做**：NAS 真远端项（要先落本地缓存，不糊）；回收站批量条（那批语义是还原/彻底删除，
  发一份没还原的副本会让人以为已还原）；牌堆大图 `ViewerOverlay`（视频胶囊在播放控制栏 trailing，
  照片/视频两种落位要一起定，单独一轮）。这三条别被当成漏做报回来。
- 一条踩了两次的坑已进 §10 第 14 条：**KDoc 正文里不能写 MIME 通配的字面量**，那两个字符会提前闭合注释块，
  而编译器只报一句和真实原因毫无关系的 `Missing '}'`。
- GATE PASS **757/0/0/8**（基线 748→757）、dex 最高 232、`aapt2` 包内 205/0.53.57。⚠️ 设备目视仍没做到 → G9。

---

**⚠️ r230（上一轮）：日层日历格——「重合」是几何问题、「颜色太相近」其实语义反了**
- 用户两句报障都指向同一个 composable（`MonthDrilldownPicker.CalendarDayGrid`），但性质完全不同，
  所以**先量化再动手**：做了一份可交互效果图（左＝现状、右＝候选，浅/深主题 × 系统字号 1.0/1.15/1.3× 可切，
  三档布局 A/B/C × 三种选中态 S1/S2/S3 自由组合），他选了 **A＋S1**。
- **重合的实测账**：格高 56dp、封面 `fillMaxWidth().height(36.dp)` 贴顶、张数浮层 `align(BottomStart).padding(3.dp)`
  ＋胶囊上下各 1dp。11sp 的 CJK 行高 ≈14.9dp ⇒ 浮层顶边 = 56−3−16.9 = **36.1dp，封面底边 36dp，间隙 0.1dp**。
  默认字号就已经完全贴合；字号 1.15× 压进封面 **2.1dp**、1.3× 压进 **4.3dp（封面高度的 12%）**。
  **结论：调 1~2dp 治不住，必须让张数不再是浮层** → 封面 30dp ＋ 空隙 ＋ 张数落进格子底部独立一行（格高 58dp）。
- **选中态的实测账（这才是"太相近"的真原因）**：浅色 `rangeFill #E6F1FB` 比未选中 **1 张**（heat α=0.11 → `#E5F2FF`）
  还浅，22 张以上 α=0.40 → `#99CCFF`。也就是**任何有照片的日子都比"选中"更蓝**，越忙越像被选中——语义反了。
  深色勉强能分（`#123A5E` vs 忙日 `#19508D`）但只差一档。
  → 选中加一层**与色深无关的形态差异**：2dp accent 内描边 + 日期胶囊由半透明黑变实心 accent（底色保留，不动热力语义）。
- **没做的事（诚实）**：没新增单测（纯布局/形态，`TimePeriod` 选择语义与序列化一字未动）、
  **设备目视依旧没做到**（模拟器还没救活）→ §0.2 **G8**：①张数不再压封面（**记得把系统字号调到 1.3× 再看**，
  那才是原来会压图的条件）②选中一格要明显区别于一个 22 张以上的忙日（浅色为重点）③格高 +2dp 后月网格不溢出。
- GATE PASS **748/0/0/8**、dex 最高 **232**（未新增寄存器压力）、`aapt2` 包内 **204 / 0.53.56-liangqing**。

---

**⚠️ r229（上一轮）：回收站「关于删除」入口下线 —— 用户一眼看出的同屏矛盾**
- 他的判断完全正确：帮助文案说「不会经过系统相册的「最近删除」」，而同屏的清空框与单张删除框
  都写「移入系统相册「最近删除」，30 天内还能恢复」，Activity 层走的也是 `commitTrashDelete(..., SYSTEM)`。
  **同一种操作在同一屏里有两种说法** —— 这正是 §10 第 13 条点名的"结论散在多处各自解释"，只不过这次错的是文案。
- **选删不选改的理由要留档**：正确去向已经在每个动作弹窗自己里写清了，这条常驻入口不承载独有信息，
  只承载一段过期复述（第二段还是上游 Tabula 的 OPPO 云场景，本机没有云相册）。
  改正=保留一个会漂移的第二真源；删掉=少一处。
- **删干净了**：按钮 + import + `onHelp` 参数与调用点 + `showHelpDialog` 状态 + 整个对话框，
  grep 四类关键词 0 命中；并确认这句假话在全 main 源码没有第二个副本。1081 → 1056 行。
- ⚠️ 本轮唯一需要目视的地方：顶栏 `SpaceBetween`，去掉一枚 IconButton 后**分组/清空按钮位置会跟着挪**。
  模拟器仍起不来 → 没看过，真机补装 203 时顺带确认（G7）。
- **本轮还踩了一个工具坑，值得记**：用 python 逐行改文档时**在遍历中 insert**，
  条件命中同一行导致无限循环、CPU 烧到 180s+ 才被杀掉（文件没写坏，因为写盘在循环之后）。
  **改文档一律用字符串 replace 或先算好下标再改**，不要在 `for i,L in enumerate(lines)` 里插行。

---

**⚠️ r228（上一轮）：横屏按方案①锁定竖屏 —— 一行 Manifest，但证据等级给到"产物级"**
- 用户一句「那就锁竖屏」，A4 定案销账。改动只有 `.MainActivity` 的 `android:screenOrientation="portrait"`。
- **本轮值得留档的是方法**：清单属性既没法在 JVM 单测里断言、又没有设备可看，
  所以证据走**打包产物** —— `aapt2 dump xmltree --file AndroidManifest.xml` 在成品 APK 里读到
  `android:screenOrientation(0x0101001e)=1`（1 就是 `SCREEN_ORIENTATION_PORTRAIT`）。
  这比"我改了源码"强一档：它证明这个值真的进了用户要装的那个包。
- **唯一有回归风险的地方**（下一任务必真机看过，§0.2 G7）：查看器的 `LandscapeFullscreenEffect`
  在设横屏**之前**读 `activity.requestedOrientation` 当"原值"、退出时写回去。
  清单锁 portrait 之后，这个原值从"未指定"变成 PORTRAIT —— 推理上是我们要的行为（退出全屏就回竖屏锁定），
  但**没在任何设备上看过**。所以"视频全屏仍能横屏"这句现在只能算代码级承诺。
- **环境状态要交接清楚**：模拟器不是"卡 offline"而是**起不来**（qemu 进程在、adb 恒 offline；
  杀掉重启后 qemu 直接退出、日志停在 INFO 无 error）。r226/r227/r228 三轮的目视全欠，
  真机停在 189/0.53.41、落后 13 个版本。**在拿到一台能看的设备之前，UI 轮次只能交"代码 + 门禁 + 产物证据"，
  一律不许写"已验证"。**

---


**⚠️ r227（更早）：三段筛选统一成一条折叠条 + 分段控件补图标 + 横屏摸底**
- 用户两点改动都做了，**第三个（横屏）刻意没抢着做**：它是"所有页重排"级别的开放需求，
  按 §10 第 8 条必须先摊方案让他选、新交互还要先出效果图。本轮交的是**摸底证据 + 三个选项**（§0.2 A4）。
- 统一折叠条这一项顺带修掉一处**他没说但同源的隐患**：时间 Tab 里点「今天/往年今日/随机一天」
  以前**不会清掉已选的段**（只有点「全部」才清），于是「段 + 预设」可能同时生效，谁赢没人说得清。
  现在预设的点选语义由调用方给（`onPickTimePreset`），时间 Tab 一律清段并写 `cleanup_periods=null`。
- **图标选型是查过在用词汇的**，不是随手挑：`Image` 是全 App 的照片/图集词汇；
  `History` 已被「同步历史报告」占用所以时间改用 `DateRange`；
  `CalendarMonth` 虽然就在同一个文件里，但它只活在零调用点的死 UI（D1）里，不构成在用词汇。
- **本轮最该被下一任记住的一件事**：模拟器已经不是"offline"而是**起不来了**
  （重启后 qemu 进程直接退出、日志停在 INFO 行没有 error）。
  在这台机器修好模拟器之前，**任何 UI 轮次都只能交"代码 + 门禁"，不许写"已验证"**。
  如果长时间修不好，考虑把验收挪到真机（真机现在停在 189/0.53.41，落后 12 个版本）。

---


**⚠️ r226（更早）：整理范围六项打磨 —— 唯一一件没做完的是「看」**
- 用户一次报了六项（NAS 说明换行 / 月份改名时间 / 类型可折叠 / 滑动区页边距 / 选月卡顿 / chips 占行 / 日历日期与张数易混）。
  **代码与门禁全部完成**（GATE 748/0/0/8、dex 最高 232、aapt2 200/0.53.52、包已进根目录），
  **但设备目视一项都没做到** —— `emulator-5554` 本轮从头到尾 `offline`：
  `qemu-system-x86_64.exe` 进程活着（341MB），`adb devices` 恒 offline；
  `adb reconnect offline`、`adb kill-server`+`start-server`、15 次轮询 `sys.boot_completed`（约 3 分钟）全部无效；
  三份 adb（scrcpy / SDK / PATH）版本一致 `37.0.1-15733141`，不是版本打架。
  → **所以本轮不许写"已验证"**，欠的清单与具体做法在 **§0.2 G 组**（G1 修模拟器 → G2 逐条目视 → G3 卡顿 A/B）。
- **卡顿这一项要说清证据边界**：三处削减都是**可数的开销**（每条目 × 每段 × 2 个 Calendar；
  非图集 Tab 白算的全库 groupingBy + 排序），删掉它们一定更快，
  但**没有前后帧数据**，所以只能说"消除了三处已知的主线程重复劳动"，不能说"不卡了"。
  还有 `DeckScreen` 的 `cleanupPool` / `deckPool` 两处主线程全库筛选**本轮没动**（G4）：
  改异步会破坏「面板张数与进牌堆同源」这条 r204 定下的硬规矩，需要先有数字再决定。
- **两处刻意没代选**（§10 第 8 条）：① 类型折叠条现在是**独立第二条**（照他字面「类型也可以折叠」），
  没有擅自与快筛并成一条（G5 等拍板）；② NAS 说明两行**同字号 Caption**，
  没把次行降成 Micro —— 一条说明里出现两种字号更像装饰。
- 顺带把 6 项里最容易漏的一条钉了单测：多段筛选这条分支**以前在筛选层零覆盖**，
  而本轮改的恰好是它，补了 4 条（并集 / 段两端含全天而次日零点不含 / 整月不含上月末下月初 / 空 periods 退回单区间）。

**✅ r222–r225「月份 Tab 三级下钻」收官（199/0.53.51，spec 222–225）**
- 用户需求原文：「打开整理范围，上半部分固定内容太多…月份改造：三级下钻（年网格→12月格→该月日历），每格 1 张封面+「N 张照片（含视频）」；横向月份条升级成带缩略图的卡，选中月后展开日。允许多选；选中的范围持久化（重开 App 还在）。先出设计，我来定。」→ 三轮原型迭代后用户拍板「按推荐」+ 追加 G3 封面策略 → 三轮实现 + 一轮死链清理。
- **最终形态**：年＝横条列表 + **12 根月度柱**（张数分布）+「N 张/含视频 n」；月＝**4×3 沉浸封面网格**（封面铺满、月份数字叠加，点选多选，空月沉底，月内有日段显示「•」）；日＝**热力小格日历**（格底蓝色深浅=当天张数，点一天=选/取消并自动拆段，长按拖选=重设该月一段）；G1 每段一枚 chips 可单独 ✕；G3 全库一次聚合（年/月/日各桶第一张非图片）+ Coil `.size()` 降采样；固定区精简（月份 Tab 隐藏时间 chip 行，快筛收进「筛选⚙」折叠条）。
- **持久化**：`cleanup_periods`（`y|m|lo|hi;…`），启动从 prefs 恢复；实测 force-stop 后「两 chips + 127 张」原样回来；点最后一段 ✕ / 时间快筛「全部」→ 清空且 prefs 写 null。
- **端到端**：开始整理 → 牌堆虚拟图集（`range:periods:…`，`imagesOverride=cleanupPool`），首卡 2026-11-04（段内）、批次 11 张；r225 退役死链后复验完全一致。
- 未完成项见 **§0.2**（等拍板 A1–A3 / 等真机 B1–B4 / 模拟器 C1–C2 / 死链 D1–D3 / 环境 E）。

**（历史）r222 第 1 轮记录（197/0.53.49，spec 222）**：`TimePeriod`（统一日区间表示，整月=1..月末；normalize 同月重叠/相邻合并；serialize `y|m|lo|hi;…` 坏段兜底）；`CleanupScope.periods`（非空时 RANGE 按多段并集，空退回单区间兼容）；`AppPreferences.cleanupPeriodsRaw`（持久化，重开恢复）。单测 8 条全绿，GATE 744/0/0/8，dex 242。
- ⬜ **第 2 轮**：三级下钻 UI（年横条+12 柱分布 / 月 4×3 沉浸封面网格 / 日热力日历，按确认原型 .zcode v2 visualizations month-tab-drilldown.html）+ 月层多选→periods + 旧 selectedCleanupMonths/MonthCalendarCard 退役 + G3 封面策略（MediaStore mini thumbnail + 内存缓存）+ 固定区精简（月份 Tab 隐藏时间 chip 行）。
- ⬜ **第 3 轮**：打磨 + 持久化回归 + 深浅双主题 + 真机目视。

**r213（✅ docs only，无出货包）：「NAS·隔离区 2125」破案（bug 排查主题）**
- 三个字符串（剩余 N 张待整理/上滑放回原位/NAS·隔离区）在渲染代码 0 命中 → r210/r212 观察到的「隔离区牌堆」实为**查看器里打开的 2023 年历史截图 PNG**（MediaStore 根目录 s.png 系列探针素材；2125 是截图像素=当年真机隔离区计数）。
- **教训入库**：截图 PNG 当测试素材会与实机 UI 1:1 混淆；**uiautomator dump 与截图不一致（dump 读真实 UI 树）是破案关键**。
- 勘误 r210/r212 的「未定位/三源不一致」结论；s 系列 10 条 MediaStore 行+文件已清；根目录尚有 z1/nas1/v1 等探针 PNG 留待统一清。r196 探针自检按钮验证顺延。

**r208（✅ docs only，无出货包）：r201「扫描中」进度帧目视达成（待验项主题）**
- 定量证明连拍不可达后换**设备端连拍法**命中 331ms 扫描窗口：帧 0「正在扫描 2000 / 13339 （14%）」+ 进度条、帧 1 扫完回执（A/B 留证 `.shots/r208_scanning_*`）——r201 挂账的进度反馈端到端目视闭环，R201-V ① 已销。
- 类型 chip 的「扫描中 N%」小字 hint 仅首次安装首扫出现，如实留白。
- 备忘：模拟器深扫缓存在 `databases/media_features.db` 的 `scan_meta` 表（run-as + 设备 sqlite3 可清）。



**r205（✅ docs only，无出货包）：r204 影响面回归巡检（bug 排查主题）**
- 崩溃 0 新增；r204 影响面三 Tab 全回归通过（图集/NAS 的 RANGE chip 与过滤、月份 Tab 的 scope 高亮恢复与空态月历），零新 bug。
- 11/3 图集空态查实：当天 4 条视频是根目录无 bucket 的历史探针遗留（bounce*.mp4/pull.mp4），数据如此非 bug；月历 11/6 角标 = lqf 探针视频 mtime 被刷新。
- **更正 r203 错误记载**：「spec 断档 r197–r202」是误判（六条全在档）；教训=写「缺档」结论前先 grep 原文。
- 模拟器卫生待办：根目录 4 条无 bucket 遗留视频待清（探针数据，允许清理）。



**r204（✅ 已出货，191 / 0.53.43）：月历并入月份 Tab + 月历体验四修**
- 用户报：「选日期页面，每日显示的缩略图太小，比例怪异，底部空间空了很多，浪费。最底部文字内容显示不全。年、月不方便选择。选日期功能和月份功能有点重合了，看怎么整合一下，给到选项。」摊 3 方案（A 并入月份 Tab / B 加月历按钮 / C 不整合），用户选 **A**。
- **结构与手势**（详见 spec 204）：全屏 Dialog 删除 → `MonthCalendarCard` 内联月份 Tab 列表顶部；**点一下=选单日、长按后拖=框范围、普通滑动=滚列表**（r203 版从月历起手滚列表会误把 11/11–11/18 写进 scope，模拟器实测踩中后重构）；框选立即写回 `CleanupScope(RANGE)`（无「应用范围」按钮）；未点整月时「开始整理」= 整个范围（`DeckScreen.onStartMonthCleanup` 空月份分支按 `cleanupPool` 造虚拟图集走 `imagesOverride`，与多月合批同路）；时间行 RANGE 时显示「11/3 – 11/5 ✕」可清 chip。
- **体验四修**：缩略图撑满格子（`aspectRatio(0.95f)`）；内联后底栏不再被手势条遮挡；点「2026 年 11 月」标题就地选年月（年份横滑 + 12 月格子）；**封面两修**（r194 混排副产物：视频 URI 过不了 BitmapFactory → `TimeItem.isVideo` 只取图做封面；纯视频天角标独立显示）；范围筛空时月历仍在（能直接换日期）。
- **门禁**：GATE PASS **736/0/0/8**（+6）、全量 dex `DeckScreen` 242 不变 / `MonthCalendarCard` 157（拆 `YearMonthPicker`/`CalendarDayCell` 前是 242）/ `AlbumCleanupScopePage` 175、aapt2 **191/0.53.43**。
- **设备实测**（emulator-5554，深浅双主题，未执行删除）：点 3 号→chip「11/3」+「开始整理 · 4 张」同源；点开始→牌堆 4 张、首张 2026-11-03（顶栏「2026 Nov」是用户日期显示模式，非标题 bug）；快速滑动纯滚动；年月跨年跳转正确；清除/记住上次正常；浅色全套正常。
- ⚠️ **真机待验**：长按拖选**人手手感**（adb 注入起点恒偏一格：`input swipe` 从 t=0 线性移动，长按确认时已滑过格边界；tap 与 drag 同一个 `dayAt` 已验证，判定注入问题非代码缺陷）；真实照片封面加载（模拟器播种素材部分是坏图，封面落灰块兜底，真机正常照片不受影响）。



**r203（✅ 已出货，190 / 0.53.42；⚠️ 其全屏 Dialog 形态已被 r204 取代）：时间日历页（方案 A 月历网格）——收上一任半成品**
- 用户回归时说「先把时间日历做了」。拍板 5 点：**A 月历网格 / 拖选一段连续日期 / 每天 1 张封面 + 张数角标 / 恢复「选日期」chip 作为入口（不新增独立页）/ 记住上次月份与选择**。
- **上一任已写（本轮全部沿用，未改设计）**：
  1. `data/model/CalendarRangePolicy.kt`（新）：月历 42 格、当月天数、当天起止毫秒（00:00:00.000 / 23:59:59.999）、`rangeMillis`、按 `dateModified` 聚合每天张数与封面、范围内总张数、`formatRange` / `formatRangeFromMillis`、`moveMonth`、`encode/decode`（记住上次）。单测 `CalendarRangePolicyTest` **13 条**。
  2. `ui/components/CalendarRangePicker.kt`（新）：`CalendarRangePickerDialog`，全屏 `Dialog(usePlatformDefaultWidth=false)`，不新增路由；6×7 月历、每格封面 + 张数、按住拖选（`pointerInput` + `awaitEachGesture`，按 grid 局部坐标换算 row/col，占位格返回 null）、切月、底部「已选 N 天 · M 张」、应用范围。
  3. `AppPreferences` 加 `calendarSelectionRaw`（存 `年|月|起日|止日`）。
  4. `AlbumCleanupScopePage`：`CleanupScopeSection` 新增 `onOpenCalendar` / `rangeLabel`；点「选日期」开面板；chip 文案在已选范围时显示 `11/3 – 11/5`（从 `scope.rangeStartMillis/rangeEndMillis` 反推，不另存状态）；确认后 `onScopeChange(scope.copy(time=RANGE, rangeStartMillis, rangeEndMillis))`。
- **本轮补齐**：① `NasBacklogCountsCalc.timeOk` 补 `TimePreset.RANGE -> rangeStartMillis > 0 && rangeEndMillis > 0 && millis in rangeStart..rangeEnd`（带防御，避免 0..0 全排除）——NAS 四清单与本机整理范围同一口径；② 全量门禁、版本 189→190 / 0.53.41→0.53.42、spec 203、APK/aapt2/dexdump、模拟器深色全链路实测、git commit。
- **门禁**：GATE PASS **730/0/0/8**（717 + 13 日历单测）、全量 dex `DeckScreen` **242 不变** / `CalendarRangePickerDialog` **58**、`aapt2` **190 / 0.53.42-liangqing** 与源码一致。
- **设备实测（emulator-5554，深色，全程只读未执行整理/删除）**：
  - 「选日期」→ 月历面板：42 格、2026年11月、「本月 131 张」、按住拖选提示文案。
  - 按住 3 号拖到 5 号：中途「已选 2 天 · 13 张」、松手「已选 3 天 · 13 张」、3/4/5 蓝色高亮。
  - 「应用范围」→ chip 变「11/3 – 11/5」蓝色激活、图集列表按范围过滤（只剩 zzlqBBB 4张 / zzlqCC 4张 / zzlqA 1张）。
  - **记住上次**：force-stop 重启后时间选回「全部」（scope 本身与今天/随机一天等预设一致不跨进程保留，**非回归**）；再开月历直接回 2026年11月、3/4/5 高亮保持、「已选 3 天 · 13 张」——decode 生效。
- **设计细节（别改错）**：范围毫秒直接写进 `CleanupScope.rangeStartMillis/rangeEndMillis`，`CleanupScopeFilter` 的 RANGE 分支不用动；「记住上次」只在点「应用范围」时写 prefs，取消/切月不写；底部按钮是「应用范围」而不是效果图的「开始整理」（选完只写回范围），已与用户确认语义。
- ⚠️ **未验**：浅色主题月历截图（交接清单⑥只剩这项）；真机仍 189，r203 的 190 待重连后按装机新规补装 + 目视拖选手感与封面加载。

**r202（上一轮，已出货 189 / 0.53.41）：查看器处置手势补动画过渡与提示条一致性**
- 用户原话（22:13）：「查看器打开具体图片，上滑删除、下滑归类缺少动画过渡，不自然。手机独有清单，上滑删除，没有提示，没有和手机图集的保持一致。排查一下」。
- **先排查取证、再摊 4 问**（§10 第 8 条），用户一次拍板：**补拖动中绿/蓝提示条 / 跟手 + 飞出淡出（复用牌堆同款）/ 统一组件层覆盖所有查看器 / 归类弹窗前后加轻过渡**。「删完 Toast / 撤销条」与「空 URI 静默」两条解读用户没选，本轮不修（见待办池 R202-V）。
- **根因（代码 + 设备双重取证）**：① `SwipeableViewerOverlay.kt:614/641` 提示条条件只判 `onDeleteImage/onClassifyImage`，手机独有清单走 `onDeleteEntry/onClassifyEntry`（`CollectionPages.kt:425/432`）→ 手势能触发却一条提示都不画；② `swipeHint` 只驱动提示条 alpha，松手先归零再立刻 invoke（:472/481-486），调用方瞬间改列表（`AlbumViewScreen.kt:371-373`、`CollectionPages.kt:428`）→ 提示条啪地消失、图片啪地跳页；对比牌堆 `CardStack.kt:315-319/843-849` 与 `DeckScreen.kt:924`；③ `pointerInput` key（:438-440）漏远端回调。
- **设备取证（修复前）**：分步 `motionevent` 注入 95px 上滑（不触发删除）→ dump 抓到「松手移入回收站」绿条，截图里蓝色图片**完全停在原位**（`.shots/r202_viewer_swipe_hint.png`）；真机前台是小红书按 §9.2 停手，模拟器 `PHONE_ONLY` 0 条无法复现该页。
- **落地**：`ViewerSwipePolicy`（本机/远端分别认哪组回调、0.35 阻尼跟手、最多 8% 缩放、飞出方向/幅度、过阈值与垂直主导）+ 10 单测；`SwipeableViewerOverlay` 用 `canDeleteCurrent/canClassifyCurrent` 按当前页判能力、`hintProgress` 110ms 平滑收尾、松手过阈值后并行 220ms 飞出/缩放 + 180ms 淡出**结束才 invoke**、未过阈值 spring 回弹、`isDisposing` 防重入、`LaunchedEffect(currentKey)` 换页归位；**视频页只用布局层 `offset`、跳过 graphicsLayer 缩放/淡出**（r195 SurfaceView 红线）；`AlbumPickerDialog` 160ms 淡入 + 48px 上移。
- **设备实测（修复后，模拟器深浅各一遍，全程未执行任何删除/归类）**：注入 200px 上滑（手指仍按下）→ 蓝色图片**上移约 60px、缩小约 8%**，与 `dragOffset(200)=70px`/`dragScale(200)=0.92` 吻合；用「MOVE 回原点再抬手」抵消 totalY → 回弹归位、页码仍 5/5；下滑过阈值只弹「归类到图集」窗并按 BACK 关闭；视频页短拖动画面正常、播放控件可见、绿条出现、**未黑屏**。截图 `.shots/r202_*`。
- **门禁**：GATE PASS **717/0/0/8**（+10）、全量 dex `DeckScreen` **242 不变** / `SwipeableViewerOverlay` **112**、`aapt2` **189 / 0.53.41-liangqing**。
- **真机**：按装机新规主动 `install -r` 到 **189 / 0.53.41**（`dumpsys package` 核对），只 install、未点任何 UI。⚠️ **手机独有清单提示条与真机手感该页未目视**（模拟器 PHONE_ONLY 0 条、真机前台小红书），代码 + 单测覆盖，别写成目视通过。
- **下一轮方向（✅ r203 已完成）**：时间日历页已出货（190 / 0.53.42），见 §13 顶部 r203 段与 spec 203。

**r201（上一轮，已出货 188 / 0.53.40）：开 App 就自动扫、实况/屏幕录制不再置灰**
- 用户原话（20:34）：「打开APP，需要自动就能在后台扫描手机和Nas，而不是我进入到『整理范围』，手动点击才能扫描，目前『实况』『屏幕录制』不扫描，就是灰色的，选不了，体验不好。」
- **先摊 4 问再动手**（§10 第 8 条），用户一次拍板：**冷启动自动跑 + 缓存够新就跳过 / chip 可点且显示扫描进度 / NAS 首次必扫沿用 15 分钟节流 / NAS 自动扫限 WiFi**。另给了「把本机深扫也挂进 r200 的 WorkManager 周期任务」这个可选项，用户**没选**，本轮不做。
- **先更正上一版文档的两处判断**：① 本机深扫不是「读全库内嵌元数据 / 每张图尾部字节」——`MediaStoreDeepProbe` 只读 MediaStore 两表列（`burst_id` / `owner_package_name`）+ 文件名/路径 hints，整轮两次游标，13,342 项 711ms（本轮 0.6–2.9s），**不联网、不耗流量**；尾部 64KB 内容探针是 r196 的 NAS 侧手动抽样。② `allImages` 是「照片先到、视频后台补入」两段加载，自动深扫必须等视频落地，否则全是视频的「屏幕录制」会整批漏掉。
- **落地**：
  1. `MediaFeatureScanPolicy`（纯函数 + 8 单测）：meta 为空 / 张数变了 / 超 6h / 时钟倒拨 → 扫；池子空 → 不扫（免得把旧结论冲成 0 项）。`MainActivity` 加 `featurePoolVersion`（视频落地才 +1）与 `featureMetaReady`（`warmUp()+meta()` 读完）双键触发；手动按钮与自动扫描共用 `scanMediaFeatures(auto)`，`isScanning` 天然排队；`pool.isEmpty()` 静默 return 改成写 `FeatureScanUiState.note`。
  2. `AlbumCleanupScopePage`：删掉 `ScopeChip.enabled` 置灰分支（连带删无用参数与灰字色），两枚 chip 恒可点；没结论时 hint「扫描中 N%」/「待全库扫描」，点击即记下范围、必要时当场补扫；`FeatureScanUiState.scanVersion` 进 `produceState` 的 key3，张数没变的那一轮扫完也重算，选中态自动回填。进度条复用页内既有 `LinearProgressIndicator`，不新造构件。
  3. NAS：`NasAutoScanPolicy`（WiFi 且非计费 + 沿用 `shouldAutoScan` 的节流/首次必扫）+ `NasAutoScanNetwork`（`ConnectivityManager` → 两个布尔）+ 8 单测；`autoScanIfNeeded()` 跳过不写 `lastScanAtMillis`，下次冷启动仍重试；Manifest 加普通权限 `ACCESS_NETWORK_STATE`；同步设置页文案同步。手动刷新 / 下拉刷新 / r200 后台 Worker 走各自入口，零变化。
- **设备实测**（emulator-5554 / mock NAS 8645 假数据 / 全程只读，逐条见 spec 201）：清 `scan_meta` 后冷启动 `FeatureAutoScan: shouldScan=true` → `scan_meta` 0→1 行（13342 项 / 2905ms），同轮 `NasAutoScan: throttle=true` → `nas_scan_report` **6→7 行**；整理范围 dump 两枚 chip `enabled=true clickable=true`、点「实况」当场选中、回执「已扫 13342 项，命中 0 项」；二次冷启动 `shouldScan=false` 不重扫。**WiFi A/B**：注入 App 自己的 `last_scan_at=0` 让首次必扫成立 → 关 WiFi `wifi=false metered=true` 报告 **7 行不变**，恢复 WiFi `wifi=true metered=false` 报告 **7→8 行**、`last_scan_at` 更新。深/浅各截图；验后含假凭据的临时 prefs 文件删除、主题恢复深色、WiFi 恢复开启。
- **真机实测（21:56，用户打开 App 后授权「你来测试」）**：
  - 冷启动 logcat：`NasAutoScan: cold-start wifi=true metered=false interval=15 last=… throttle=true`、`FeatureAutoScan: cold-start pool=29044 meta=29044@… shouldScan=false` —— 真机缓存约 55 分钟前刚扫过、张数一致，按「够新就跳过」策略不重复扫，**不是没触发**；前台确认为两清 `MainActivity`、版本 188，本次打开无新的崩溃栈。
  - 整理范围页 dump：「实况」「屏幕录制」父节点 `enabled=true clickable=true`（不再灰），回执「已扫 29044 项，命中 9678 项」；点「实况」当场蓝色选中，列表由「Camera 18052 张 / WeiXin 2326 张」变成「Camera 9635 张 / MiShare 30 张 / Pictures 3 张 / DCIM 1 张 / 知乎 1 张」，筛选真的按 9678 个命中项生效。
  - 点「重新扫描」：`start auto=false items=29044` → `scan done in 590ms (items=29044 hits=9678)` → `done auto=false`。**真机 2.9 万项深扫 590ms**，只读 MediaStore 列、未碰任何照片；未执行任何删除/隔离/整理动作。浅色截图 `.shots/r201_device_before.png` / `r201_device_live.png` / `r201_device_rescan.png`。
- **门禁**：GATE PASS **707/0/0/8**（+16）、全量 dex `DeckScreen` **242 不变**、`aapt2` **188 / 0.53.40-liangqing** 与源码一致。
- ⚠️ **未目视**：「扫描中 N%」这一瞬时 hint 帧。模拟器 0.6–2.9s、真机重扫仅 **590ms**，两端多次抢帧都只拍到扫完态；文案与进度条复用既有构件、回填逻辑由代码 + 单测覆盖，但**别写成目视通过**。
- ✅ **真机补装（21:50）**：用户打开无线调试后按装机新规主动 `install -r`，`dumpsys package` 核对 **188 / 0.53.40-liangqing**（装前实测 **187 / 0.53.39**，旧文档「仍是 186」为漂移）。装机时前台是系统设置，**只 install、未点任何 UI、未碰照片**。
- ⚠️ **仍待验**：① 真机**深色主题**（未改用户系统主题；模拟器深浅已各截图）；② 关 WiFi/走蜂窝的真机 A/B（模拟器 mock NAS 已 A/B：7 行不变 → 7→8 行；真机日志只佐证当前活动网络判为 `wifi=true metered=false`）；③ r175–r200 那批历史待验项按 §8 表过。真机深扫耗时与 chip 可点/筛选已由 21:56 代测拿到。

**r200（上一轮）：⑤④⑥ 一次做完，NAS 批次收官**
- 用户一句「把Nas批次还没有做完的一起弄了」。先摊 4 问（范围 / ④形态 / ⑤时机 / ⑥恢复），用户拍板只做 ⑤④⑥，且 ④ 选了改动最大的 **WorkManager 真后台周期** —— 没有一处代选。
- ④ 加 `work-runtime-ktx:2.9.1`；`NasBackgroundScanWorker` **只做只读扫描**（§11 红线，绝不调 apply/execute/rebase/cleanBacklog）；`NasScheduleManager` 管唯一周期任务；允许时段由纯函数跨午夜判定。⑤ 通知只由后台 Worker 发、可关、Android 13+ 请求授权。⑥ 只存已完成身份键，续时**重新扫描**再跳过，用户不点「继续上次」零变化。
- **设备实测**：开关打开后 `JOB #u0a218/0 / Requires: charging=true` 排期；`cmd jobscheduler run -f` 强制跑 → `Worker result SUCCESS`、`nas_scan_report` 4→5 行、通知「NAS 后台扫描完成」+「发现 2791 项差异待核对」、渠道建成；断点卡片按 §11 注入显示「上次执行到 3/8」后还原（checkpoint 键 0、后台开关关、含凭据临时文件删除）；深/浅各两张截图。
- 门禁 GATE **691/0/0/8**（+17）、全 dex `DeckScreen` **242 不变**、aapt2 **187/0.53.39**。
- ⚠️ **r200 收尾时无线调试掉线**（当时记录「未装 187、仍是 186」）。**更正**：21:50 装机前实测真机已是 **187 / 0.53.39**，说明 187 后来装上过；同一次操作补装到 **188 / 0.53.40**。真机后台任务准时性、通知观感、真实中断续传仍都未验。
- **NAS 批次状态**：③=r198 ✅、⑧=r199 ✅、⑤④⑥=r200 ✅；①增量同步用户明确不做，⑦选择性双向标了误删红线，②冲突策略可视化 / ⑨格式白名单当时未点名（若用户说「全部」，记得先问这两条）。

**r199（上一轮）：⑧ 目录健康检查 + 换 agent 后的一次「多问」示范**
- 用户回来只说「仔细阅读 docs 里的文档，接着干，不清楚的地方一定要多问我」。读文档发现 HEAD 已是 r198（不是上一位 agent 交接的 r176），中间 22 轮；按 §10 第 8 条**先摊开 5 个方向 + 问 4 个问题再停手**，用户一次拍板主方向 / ⑧ 形态 / 真机安排 / 附带项；第二个问题专门问「名单怎么持久化」（库配了破坏性迁移，改表会清历史），用户选显式 Migration 3→4。**没有一处是我代选的**。
- ⑧ 落地：`nas_scan_report` 加 `prunedDirs/problemItems` 两列 + `MIGRATION_3_4`；`recordScanReport()` 落目录名单；`NasHistoryScreen` 明细加二级展开「目录核对」。**迁移物证**：装前手工插 1 行旧 v3 报告 → 装后 `user_version 3→4`、装前 3 行全保住、新列空串不编造、冷启动 id=4 真的写入两个目录（含中文 `相机`）。探针行验后删除。
- 设备实测抓到一条三态文案缺陷并当场补正：「读不出来的项（0 项）」被误标「旧记录没有名单」。改成只有「数量 > 0 却没名单」才标，补反面单测后**重跑全量门禁**。
- 附带三件：① 文档漂移（§0.1 停在 r196/657/643、§12 写 608、§8 留着「补装 181」）全部对齐 r199；② 代码卫生（r187 死链 + 4 文件 6 死符号 + 连锁 AGSL 常量/imports）；③ 评估 `history-drift-ux.md` —— **设计稿部分前提已过时**（`SizeMismatchItem`、`ignoredIdentities` 早已落地），仍缺的是「一次核对会话」新交互大改，需单独拍板，本轮零代码。
- 门禁：GATE PASS **674/0/0/8**（+6）、全 dex `DeckScreen` **242 不变**、aapt2 **186/0.53.38**；深浅各截图；真机已装 186（前台知乎，只 install、未点 UI）。
- ⚠️ **r199 当时的记录**（后续状态见本轮 §13 顶部）：真机 UI 仍未目视，r175–r199 大批待验项在 §8 表；用户此前说「我手动测试」，**别主动替他跑双主题**，先问验收结果。**21:56 用户已改口「你来测试」**，r201 浅色主题由 agent 代测完成；深色主题与 r175–r200 历史项仍待验。NAS 批次下一项是 ⑤系统通知 / ④定时时段 / ⑥断点续传（顺序未拍板）；三条老问题（牌堆混排观感 / 卡顺序 A/B/C / 时间日历页五点）仍等他回话。

**r198（上一轮）：③ 同步报告/历史，按用户拍板的方案 A**
- 用户一句「那就按照A来，弄完了然后写交接文档」—— 摊开的三条里选了**纯历史列表 + 点开看明细**，
  不做趋势折线（B）、不做只在同步页内嵌一张卡（C）。**本轮做完且交接文档已同步**（§4 / §8 / §13 / spec 198）。
- 为什么值得记历史：清单缓存是整表替换的，最新一份结论会把上一轮的原因覆盖掉。
  每轮扫完在 `withClient{}` 之后落一行 —— 放后面是因为 `withClient` 把异常吞成 `Failed`，
  失败那轮的 `proposed` 还是上一轮的，采数字就是造假，只留原因。
- **本轮最有价值的一条是设备实测抓出来的设计漏洞**：mock 这轮 `plan.abort = null`（没有可执行动作，
  引擎不叫熔断），但 `backlog.block = MATCH_RATE_TOO_LOW`、匹配率 0%。第一版只看 `plan.abort`，
  把「两侧从未对齐的一轮」记成了 `OK`；DB 里 id=1 与修正后的 id=2 并排摆着，就是这条的物证。
  教训与 r197 那条同源：**"结论"散在多处时，界面/记录层各自解释就会出现两种说法**；
  定性收口到纯函数 `NasScanReport.outcomeOf(abort, block, problems)`，单测补了反面用例。
- 另一条照旧守住了三态：`quarantineCount` 的 `-1` 是「还没数过」，界面写「隔离 未知」，
  不写 0（猜）、也不写 -1（漏）。
- 深浅双主题都拍了：列表页 / 明细展开页 / 入口行（右侧「2 轮」）。截图在会话临时目录，
  按惯例不进仓库。
- **当时的下一步（✅ r199 已完成）**：本轮只把 `dirsVisited/dirsPruned/problems` 三个数存进历史，
  原计划挂在明细里的「逐目录可展开核对」还没做；再往后是 ⑤ 系统通知、④ 定时时段、⑥ 断点续传
  （①增量同步用户拍板不做，⑦选择性双向建议不做）。另有第 1/2/3 条老问题仍在等他回答。

---

**r197：用户批准「模拟器启用 NAS 同步测试」，结果测出两件谁都没想到的事**
- 第一件：**这台模拟器根本没有 NAS 凭据**。`shared_prefs/liangqing-nas.xml` 里只有 `nas_enabled` 一个键
  （排查时只读键名，没 cat 文件），点扫描直接报「还没配好 NAS 地址、账号或共享路径」。
  上一轮文档里写的"模拟器连的是真 NAS"只对**数据库快照**成立（`nas_dir_snapshot_file` 30259 项还在），
  连接信息不在 —— 所以 r196 那句"启用+扫描虽只读，仍等用户点头"其实还多了一道：**没有凭据，点也白点**。
- 于是补了 **本地 mock NAS**（`tools/mock-nas/server.mjs`，纯内存虚拟树 + Basic + `Depth:1` PROPFIND +
  `Range` 206 + MOVE/MKCOL/DELETE；232 项合成素材，含中文子目录）。它把 NAS 链路第一次在模拟器上**真跑通**：
  扫描 232 项 / 新索引 228 / 跳过 2 个未变目录；探针 已测 146/146 · 命中 63 · 拉不到 0。
  下一轮 ③同步报告 与 ⑧目录健康检查 的验收可以直接用它，不必再等真 NAS 或真机。
- 第二件：**r196 的探针结论从来没真正落库**。写侧存裸 URL、读侧查 `nasurl|<url>`，两边各自都"成功"，
  合起来永远查不到 —— 于是"存『测过但不是』以免重拉"这条设计整条空转，每次开机重拉 146 段尾部字节。
  这条是**靠"手工插一条带前缀的键，看 App 认不认"逼出来的**：探针回执 `wrote=146`（而不是 145）就是铁证。
- 教训（值得写进第 10 节那种级别）：**"自检显示成功"不等于"副作用发生了"**。r196 的按钮当场报了
  「已测 146 · 命中 63」，界面完全可信，而库里 0 行。凡是"写点什么"的自检，回执要读回那个东西本身
  （本轮就是这么改的：写后 `COUNT(*)` 回来，少于测出数就明说「结论没写进去，重启后要重测」）。
- 还有一条**没查实的**，别当成已解决：r196 那两次跑完后连 WAL 都没被碰过（主库 06:26、wal 0 字节 06:26），
  本轮同样的数据却写了 146 行。两处差异只有"写后读回那条 COUNT"和"我用外部 sqlite3 手工插过一次（触发一次 checkpoint）"，
  两者都不能排除 → **根因未定位**，见 §8 的 V2。
- **下一步就是 NAS 批次本体**：③ 同步报告/历史 → ⑧ 目录健康检查（①增量同步按用户拍板不做，⑦ 建议不做）。
  另有三项等他回答：牌堆混排的实际观感（第 1 条）、牌堆排序放哪（第 2 条 A/B/C）、时间日历页的五个决定（第 3 条，先出效果图）。

---

**r196：NAS 侧的「实况 / 屏幕录制」到底能不能认出来 —— 一个提问引出的整轮**
- 用户问的是「扫描 NAS 可以把 NAS 里的『实况/屏幕录制』一起扫描了吗」。答案分两半：
  **现在不能**（清单页只按本机 URI 查结论，`CollectionPages.kt:274/459`），
  但**其实几乎免费**（判定主信号本来就是命名/目录，而 PROPFIND 早就把文件名给我们了）。
- **先量再答**（只读查 App 自己的 `nas_dir_snapshot_file`，不碰凭据、不下载）：30259 项里
  命名立刻认出 **10183 张 `MVIMG_*`**；jpg/jpeg 候选 28965、命名判不出 18783、>1MB 10734；
  `MVIMG_*.mp4` 与同名（图+视频）配对都是 **0** → 摊给用户的四个方案里 **B 当场否决**，
  C 的量级（1.8 万次 Range）也就有了说"必须抽样、不能全量"的依据。
- **三态是这轮最容易做错的地方**：命名判不出 ≠ 不是实况。所以 `live()` 对没测过的 jpg 回 `null`，
  只有 png/视频/别的扩展名才回 `false`；探针拉不到（超时/不认 Range）也**不写库**，下次还能重测。
  另外定了一条顺序：**命名命中优先于探针的否定结论** —— 同一条文件不该有两个答案。
- **`nas_content_feature` 为什么要单独一张表**：本机那张 `media_feature` 只存命中、每轮全量替换，
  把远端"测过但不是"写进去会被下一轮 `replaceAll` 抹掉 → 每次浏览都重拉同一批尾部字节。
  这张新表**明确存 false**，键是下载 URL（NAS 条目在手机上根本没有 MediaStore URI）。
- **只认 206**：服务器忽略 `Range` 时会回 200 + 整份文件，那时把整份读进内存就是事故
  （极空间实测支持 Range，`bytes=0-1023` 回 206）。
- **③ 的边界查清了**：NAS 条目进牌堆走 `DeckMediaSource.filterByKinds`，**按清单类筛、不按媒体类型筛**，
  所以 NAS 侧的实况筛选本来就该落在四清单页那一层（本轮已接），不是漏做。
- **诚实记录没做到的部分**：设备目视**没做成** —— 模拟器上 NAS 同步是关闭状态，设置页只渲染
  「启用 NAS 同步」那一行，探针按钮所在的同步结果区根本不出现。要验必须启用并跑一次 30k 项扫描，
  而这台模拟器连的是**真 NAS**；启用+扫描虽只读，仍先问用户（§10 第 8 条）。
  C1「浏览即测」+ C4「本页按钮」按约定**等抽样命中率出来再开**。
- 门禁：GATE PASS **657/0/0/8**（+14 条 `NasMediaFeatureRulesTest`）、全 dex `DeckScreen` 242 不变、
  aapt2 **183/0.53.35**、模拟器已装。
- 出货包 `两清-r196-NAS实况识别-0.53.35.apk`。

**r195（上一轮）：用户从摊开的方案里点了三条 —— 查看器视频整屏（A）、NAS 段真扫 NAS（A）、NAS 批次 ③⑧⑤④⑥**
- 这一轮是**上一轮"先出方案再动手"的直接收益**：7 条里 4 条方向由他点名，没有一条是我代选的；
  他还顺手关掉了一个方向 —— **不做 ① 增量同步**，理由是"NAS 的 App 有这个功能"（外部系统已有的能力不必重做）。
- **查看器视频页**：改前 bounds 给得很直白 —— 控制栏 `y=2168..2231` 贴在"按图片比例算出的框"的底边，
  框外还露出相册页；牌堆那边是整屏。修完竖屏视频控制栏 `y=2288..2351`（整屏），横屏视频
  `y=1462..1525`（画面 + 控制栏作为一块、垂直居中），「1 / N」页码带按他的要求保留。
  关键一条：**SurfaceView 不能进带变换的图层**（`ViewerOverlay.kt:506` 早就定案），
  而查看器的 Pager 与页内 box 两层都在套 `graphicsLayer` —— 这次两层一起跳出来。
- **NAS 段那颗按钮**：他的怀疑完全正确，实锤是 `scanMediaFeatures()`（本机深扫）。
  改法按方案 A，但落地时发现一个他不知道、我也不知道的耦合：NAS 段的「实况/屏幕录制」两个 chip
  依赖的正是这台机器的深扫结论（手机独有清单的条目在本机）—— 严格按 A 拿掉深扫行后，
  这两个 chip 在 NAS 段就变成"需先扫描但本页没有扫描按钮"。
  处理：置灰提示改成「需先在图集/月份段扫描」把路指对，**没有偷偷把按钮加回去**；
  如果他更想要"NAS 段并排两颗（扫描 NAS + 重扫本机）"，那是方案 C，说一声就换。
- **顺带补齐两处漂移**：抽屉让位高度 380/360 → 共用 `ViewerInfoSheetHeight`；
  牌堆大图的 `fullscreen` 状态与 `LandscapeFullscreenEffect` 一直在，只是没传 `onRequestFullscreen`
  → 那枚「全屏」按钮从来没渲染过。
- 门禁：GATE PASS 643/0/0/8（本轮纯 UI 容器/接线，无新增单测）、`DeckScreen` 242 不变、
  aapt2 **182/0.53.34**、模拟器已装。
- 出货包 `两清-r195-查看器视频整屏与NAS段扫描-0.53.34.apk`。
- **教训（与 r194 那条并列）**：装机验证前先确认 `mCurrentFocus` 是两清 ——
  这台模拟器冷启动首帧 16 秒，这期间 tap 全部被 `NO_INPUT_CHANNEL` 丢弃，
  而 `uiautomator dump` 失败时 `cat` 会给上一轮的旧 xml，读到的是过期界面（本轮两次误判都源于此）。

**r194（上一轮）：图库查看器图/视频混排 —— 把 r193 的半成品做完**
- 用户回话：「目前图库的查看器**依然**不能图片、视频混在一起查看」。「依然」这个词就是线索：
  不是效果不好，是**根本没生效**。顺着"图集的条目到底从哪来"往下查，只有一条闸门：
  `LocalImageRepository.getImagesByBucket` 只查 `MediaStore.Images` 表 ——
  相册详情页经 `getImageMappingsForAlbum` 用它、系统相册页直接用它。
  r193 改的三处（池子 `photosForAlbums` / 渲染 `PhotoGridItem` / 计数 `getAllBucketsWithInfo`）
  全在这条闸门**上游或旁路**：池子只是查表用的 map，渲染分支永远等不到视频，
  而那条计数合并**首屏根本不经过**（首屏走 `loadAllData`）。
- **取证方式**（比翻 500 个瓦片快）：造探针图集 `DCIM/lqMix` = 2 张照片 + 2 个视频，
  改前瓦片「2 张」/页头「2 张照片」/查看器「1 / 2」；改后「4 张」/「2 张照片 · 2 个视频」/「1 / 4」。
  再用真实图集 `Camera`（1 照 + 4 视）复核一遍，深浅主题各截图。
- **顺带挖出的四个坑**（都在混排路径上，不修就是新报障）：
  ① `getAllBucketsWithInfo`（r193 那条）会把**纯视频的文件夹建成图集条目**，与首屏规则不一致
  → 收成一条纯函数 `BucketMedia.withVideoCounts`，两条路径共用；
  ② 多处仍按裸 `id` 认人：`distinctBy { it.id }`、存在性过滤、系统相册页筛选回表
  `associateBy { it.id }`、两处 LazyGrid `key = it.id`（同号照片+视频撞 key 会在组合阶段崩）、
  Coil 缓存键（视频拿到同号照片的缩略图）、归类弹窗封面 → 全部落到 `image.key`（URI）；
  ③ `queryImageFromUri`（原图被清理后的回查）三处硬伤：视频表没有 `ORIENTATION` 列，
  `getColumnIndexOrThrow` 抛异常 → 整条条目被丢掉；不读 MIME 就把视频当照片画；
  `DATE_MODIFIED` 没乘 1000 → 这一条排到 1970；
  ④ 视频归类是死的：MediaStore 直接拒绝把视频 MIME 插进 Images 集合（实测原文
  `MIME type video/mp4 cannot be inserted into content://media/external/images/media`），
  而 `getMimeType` 原来把 `.mp4` 落到 `else -> "image/jpeg"`；且 `AlbumManager` 按 key 找条目
  用的是 `getAllImages()`（只有照片）→ 整批报「找不到选中的照片，未移动」。
- **实测（不止查看）**：复制 `lqmix-c.mp4` → Videos 表新增 `_id=78456 @ DCIM/Camera/`；
  照片 + 视频各一张一起移动 → 系统弹 `Allow 两清 to modify 2 items?`（授权批次里带上了视频），
  授权后两条 `_id` 不变地换目录（真移动）。探针行与探针文件删净、主题还原。
- 门禁：GATE **643/0/0/8**（+15：`BucketMediaTest` 10、`AlbumCountLabelTest` 5）、
  全 dex 最高 `DeckScreen` 242 不变 / `AlbumContentView` 214、aapt2 **181/0.53.33**、模拟器已装。
- **未验**：系统相册页（模拟器该 AVD 无系统相册分区，进不去）；真机 601 视频 / 17 图集观感与
  首屏张数跳变（视频后台落地那一刻才补齐）。
- **教训（写死）**：改「某类媒体进不进某个列表」，先证明**取条目的那条查询**变了，再谈池子、渲染、计数。
  显示层全绿、数字也补齐，但列表内容没变 —— 用户一句「依然」就会打回来。
- 出货包 `两清-r194-查看器图视频混排-0.53.33.apk`。

**r193（上一轮）：视频照片混排 —— 用户当日需求的最后一项（半成品，r194 收口）**
- 用户原话诉求链：查看器要「视频、照片放到一起，可以同时查看」。此前相册宫格刻意排除视频
  （理由：照片/视频两张表 `_ID` 各自自增、已实测同号，混排会串封面和数量）。
- **三处改动**：① `photosForAlbums` 不再滤视频（ID 同号已由宫格 key 改用 uri 基的 `image.key` 化解）；
  ② `PhotoGridItem` 视频分支 = MediaMetadataRetriever 取首帧 + 居中播放角标（复用回收站视频瓦片的
  成熟方案），视频不给「设为封面」；③ `getAllBucketsWithInfo` **合并视频表计数**——否则会出现
  「瓦片 5 张、点进去 7 个」，属于「计数对不上」类报障的第三种形态，提前堵住。
- 门禁：GATE fast **628/0/0/8**、assembleDebug 全量、全 dex 无函数超 250、aapt2 **180/0.53.32**、
  模拟器已装。**视觉验证受限**：模拟器 506 个瓦片按使用排序、无分组时无法直达含视频的
  DCIM/Camera 瓦片，多轮滚动未定位 → **视频瓦片外观只能真机目视**。
- 出货包 `两清-r193-视频照片混排-0.53.32.apk`。

**r192（上一轮）：手机独有查看器下滑归类**
- `onClassifyEntry` → `toRecycleImageFile()`（uri 与 `getAllImages()` 的 key 同源）→
  `AlbumPickerDialog` 选图集 → `copyImagesToAlbum`（与相册页「复制到图集」同链路，带 Toast）。
  `PhoneOnlyCollectionScreen` 新参数 `onClassifyToAlbum`/`albums`，MainActivity 接 `shownAlbums`。
- 真机 340 项待用户手验（模拟器熔断进不去手机独有页）。出货包 `两清-r192-手机独有下滑归类-0.53.31.apk`。

**r190（同日）：NAS 四清单按天/月/年分组**
- `GalleryGrouping.groupByTime(items, period, millisOf)` 通用分组（时间戳先经 `normalizeMillis`
  单位纠偏，null 归「未知时间」组、不猜日期；按输入顺序切组保证守恒）；`BrowserItem.isHeader`
  + `MediaBrowser` 宫格/列表双模式渲染整行标题（`GridItemSpan(maxLineSpan)`、不可点选）；
  `CollectionScreen` 加「分组」chip —— 四份清单一次全覆盖。**+4 单测**。
- 出货包 `两清-r190-NAS清单分组-0.53.30.apk`。

**r189 / r188 / r187 / r186 / r185（同日，均为一句话需求的快速落地）**
- r189 回收站网格统一到相册宫格规格（用户报「选中圆圈位置没和其他查看器统一」）；
- r188 手机独有清单查看器接上滑软删（组件层新增 `onDeleteEntry`/`onClassifyEntry` 远端通路）；
- r187 菜单合并（用户拍板：「隐藏相册」≡「从列表移除」，删后者）；
- r186 分组年份「58814」修复（时间戳单位纠偏，年份问题第三变种，统一收口）；
- r185 删除弹窗文案如实化（写「永久删除无法恢复」但实际可还原）。

**r176（历史 / 上一任交接轮）：删掉回收站顶部自检条 + 立验收新口径**
- 用户 23:04 一句带了四件事：① 把回收站顶部常驻「『彻底删除 → 经系统最近删除』到底成没成，点右边查一下 / 自检」一起删；② 出交接文档（**要切换 agent**）；③ 立新规矩「涉及到 UI、界面的时候才需要深色、浅色模式都测试，其他不需要」；④ 「这次删了就不测试了，我手动测试」。
- 改动：`RecycleBinScreen` 删掉整块诊断 `Column`（含「自检 / 重新检测 / 展开清单 / summary」）、三个只服务于它的状态和 `rememberCoroutineScope`（含 import）。`SystemTrashCheck` 类、`CrashLog` 诊断信息导出、`MainActivity` 写 `lastAttempt` **全部保留** —— 诊断能力没丢，只是不再占首屏。删除链路一行未改。
- 新规矩已同步四处：`.workbuddy/skills/liangqing-dev/SKILL.md` 硬规矩段、本文件 §0.1 / §9 开头、新建的工作区 `.workbuddy/memory/MEMORY.md`。历史轮次里的「任何视觉改动都双主题」只留痕，不再执行。
- 机器门禁：`gate.sh` **PASS 608/0/0/8**、全量 dex `DeckScreen` **242 不变**、`aapt2` **167 / 0.53.19**、出货包 `两清-r176-回收站自检条移除-0.53.19.apk`、spec 第 176 条。
- ⚠️ **本轮无任何实机验证**（用户主动接管）：未装机、未截图、未跑双主题、真机一次都没连。真机仍是 11-04 22:38 只读实测的 **165 / 0.53.17**，未装 166/167。第 8 节表已把 r175/r176 的待验项标成「用户手动」。
- **下一任 agent 第一件事**：读 §0.1 + §8 + 本段，然后**真机连着就主动装最新编译包**（用户深夜改口径，覆盖本段旧说法）；「我手动测试」只指双主题截图验收由用户自己看。装完可顺带问手动验结果（回收站首屏自检条/底部长条是否消失）。2026-11-04 深夜用户已下达新的七任务队列（NAS计数bug/相册消失/单图查看器手势/分组/三功能梳理/NAS优化清单），见夜间自动化 prompt。

**r175（上一轮）：删掉回收站「彻底删除」成功后的诊断长条 Toast**
- 用户附真机截图报障：回收站删照片、移入系统最近删除后，屏幕下方一条黄色长条「刚刚 2 项（移入系统最近删除）：系统最近删除 86 → 86；★ 没有进系统最近…」，不实用。三处底部 UI 有歧义（App 诊断 Toast / 系统授权框 / 去向确认框），先列可选项让用户选，用户发截图后才动手 —— **没凭猜测改删除语义**。
- 根因：`commitTrashDelete` 把 `lastAttempt.summary()`（开发自检结论）用 `LENGTH_LONG` Toast 弹给用户。新增 `TrashDeleteFeedback` 纯函数把「成功静默 / 失败必说」钉成契约（5 条单测，先红后绿）；成功 Toast 删除，`lastAttempt` 与 1.2s 计数保留供 `CrashLog` 导出；失败提示与遗留项提示保留。
- 实测：`gate.sh` PASS（608/0/0/8）、全量 dex 242 不变、`aapt2` 166/0.53.18；模拟器播种 2 张 `lq-r175-*` 探针，**深/浅各完整删一张**（含系统 `Allow 两清 to move this photo to trash?`），Toast 应出现的 2.5s / 4.5s 各截一张：深色 2→1 项、浅色 1→0 项「回收站空空如也」，两主题底部均无长条，`dump` 无「刚删」文本，同主题两张截图字节完全相同（画面静止）。探针、`recycle_bin.json`、主题均已还原；真机全程只读截图、没碰照片。
- ⚠️ 真机仍是 165，未装 166；MIUI Toast 外观与 AOSP 不同，装包后需再目视一次 → 第 8 节表新增 2 条。截图里回收站**顶部**那条常驻「自检」诊断提示本轮未动（用户只指定删底部长条），要不要一起删待拍板。
- 当时判断「优先真机补装 166」已被 r176 覆盖：现在最新包是 167，且用户改为自己手动验 → 见本段 r176。

**r174（前两轮）：删除相册语义 + 多选底栏浮层 + 选中角标统一**
- 用户三条报障 + 三项拍板：删除 = 从列表移除（隐藏可恢复）、角标统一到图库左上角圆勾、NAS 底栏改浮层。
- 取证先于动手：真机实测用户已自行装到 164（排除旧包因素）；定位到 r173 没改到「Column 占位 vs Box 浮层」这个结构性差异，以及 `RecycleBinItem` 的 `BottomEnd` 圆点/方框、`deleteEmptyAlbum` 的 `File.delete()` 分区存储失败。
- 实测：`gate.sh` PASS（603/0/0/8）、全量 dex 242、`aapt2` 165/0.53.17、模拟器播种探针后浅/深各一张回收站多选截图（左上蓝圆勾 + 白空圆 + 浮层底栏），探针与 `recycle_bin.json` 已还原。
- ⚠️ 真机中途切到别的 App，按 §9.2 立刻停手：未装 165、未目视 NAS 四清单多选底栏、未执行「从列表移除」；模拟器结构性熔断也进不了 NAS 多选态 → 第 8 节表新增 4 条。
- 当时判断「下一轮优先真机补装 165」已过期：真机 11-04 22:38 实测即为 165，现待补装的是 166。

**r173（前三轮）：NAS 四清单多选底栏统一 + 「复制/移动到图集」修复**
- 用户拍板三项：完整修好（写授权）、模拟器探针取证、项目级 skill 现在就做；取证先于动手（真机现场 dump + 弹窗链路）。
- 关键结论：**复制本来就成功**，用户看到的「不起作用」是零反馈；移动是 `RecoverableSecurityException` 被静默吞掉。
  现在两者都返回计数并 Toast，移动先走系统写授权，成功后当前相册真的重读（实测 3 张 → 2 张）。
- 证据：单测 603/0/8、`gate.sh` PASS、全量 dex `DeckScreen` 242、`aapt2` 164/0.53.16、模拟器探针复制 2/2 与移动 1/1、
  系统写授权框截图、Toast 截图、浅/深各一张多选底栏截图（bounds 一致）、探针 0 行 0 文件残留。
- ⚠️ 真机当时前台是来电界面，按 §9.2 未操作：未补装 164、NAS 四清单多选态未在真机目视 → 已进第 8 节表。
- ~~下一轮没有新的已拍板方向：优先真机补装 + 按第 8 节表过（尤其 r173 新增三条）。~~
  （**历史表述，已过期**：当前待办见 §13 顶部 r201 与待办池 R201 行。）

**r170–r172（上一轮，三簇 15 条一次做完）：用户 ④NAS 优化四簇全部收官**
- 用户「请继续吧，弄完了一起测试」→ 三簇一起实现、最后统一装机双主题验收，只出一个包
  `两清-r170-172-NAS三簇收官-0.53.15.apk`（163 / 0.53.15）、只提交一次。
- 需求原文从更早的 transcript 里取回（AskUserQuestion 的四簇选项，编码曾损坏，用
  `s.encode('utf-8').decode('gbk')` 还原），逐条对照代码确认**15 条里 14 条仍是缺口**，
  第 15 条（MediaStore 查 3 次）复核后判定非同轮重复、明确不改并写明理由。
- 改动见 spec 170/171/172；单测 596/0/8（+19），门禁 242 / NasSyncScreen 153 未涨，
  深浅各两张截图，真 NAS 只读扫描、未执行。
- 下一轮没有已拍板的方向了：优先按第 8 节真机待验表过一遍（真机还停在 r139）。

**r169（上一轮）：拖动排序不再弹回 + 标签行首尾只切外沿圆角（用户追加三条报障）**
- **取证先于动手**：两条"拖动失效"其实是同一个读侧缺陷。写入侧完好（`reorderAlbums` 逐位写
  `metadata[name].order` + `setManualOrderLock`），坏的是 `refreshAlbumsFromSystem` 的锁内排序：
  r163 改成了 `sortedByDescending { usageScores[it.id] ?: 0.0 }`，而 `getAlbumScores()` 只遍历
  **有归类记录**的图集 —— 纯拖动的人 `records` 是空的，全员 0 分并列，稳定排序退化成 bucket 查询顺序。
  r167 让下拉刷新必过一次 refresh，所以"拖完一刷新就弹回"变得每次都能撞见。
- **复现手法（可复用）**：不靠手指，直接往模拟器 `run-as` 写
  `albums_metadata.json` 的 `order` + `album_usage.json` 的 `manualLocks`，冷启动读屏幕顺序。
  播种 `[zzlqA,Pictures,Camera,zzlqCC,zzlqBBB]`，**改前**显示 `[zzlqBBB,zzlqCC,zzlqA,Pictures,Camera]`
  （拖出来的顺序被丢），**改后**显示播种顺序 —— A/B 同状态，根因无可辩驳。
- **改法**：`AlbumManager.albumsForDisplay()` 纯函数，锁内按 `Album.order` 升序、
  锁集合读 `lockedAlbumIds()`，其余走 `defaultOrderComparator`；`AlbumDefaultOrderTest` 补 4 条。
  ③ `TagOrderDraggableRow` 首行只切上两角 / 尾行只切下两角 / 中间 0dp / 单行四角，
  clip 与阴影仍共用 `rowShape`（r166 的规矩没破）。
- **实测**：标签页真拖一次（首项 0→2 位）、图库瓦片真拖一次（0→1 位），两次都打出
  `Reordered 507 albums and set manual order lock`；**冷启动后顺序不弹回**；
  ③ 浅色 `tag_light.png` / 深色 `tag_dark.png` 各一张，首行严丝合缝。
  单测 **577/0/8**；全量构建门禁 `DeckScreen` 242 / `AlbumTagManagementScreen` 157 不变；
  包内 162/0.53.14。实验文件已备份还原（`locked=0`、顺序回张数倒序）。
- ⚠️ **尾行的下两角没截到图**（模拟器 507 行滚不到底）→ 已进第 8 节真机待验表。
- **注入手势的坑（别再踩）**：图库瓦片长按后面挂了 600ms 进多选的定时器 + 40px `hasDragged` 阈值，
  而长按等待期又不能越过 touchSlop → `draganddrop` 的 duration 窗口很窄，
  本轮 **200px / 5200ms 成功**，345px / 8.8s 与几版 6000ms 都进不了拖动；
  标签页没这个定时器，7000ms / 276px 即可。

**r168（上一轮）：NAS 安全三件套 —— 手机侧熔断 / 部分失败半状态 / 回收站授权整批**
- 用户拍板 ④NAS 优化先做「安全三件套（误删链）」。三件都是**先写复现测试、看到它红、再改代码**。
- **① 手机侧规模熔断**：引擎以前只防"NAS 侧读空"，不防"手机侧读空"。手机读空（权限被收回、
  `resolver.query` 给 null 游标、媒体库正在重建）时 `PhoneMediaSource` **仍算完整扫描**，
  于是每一份 NAS 副本都被当成"手机删了"→ 一次隔离几千项。
  新增 `AbortReason.PHONE_SCALE_CIRCUIT_BREAKER`（`SyncPlanner` 里 `goneWithNasCopies` 数量
  ≥ `max(scaleFloor, min(基线手机项 × scaleRatio, scaleCap))` 就熔断）。
  **它的出口是"修好手机侧重扫"，不是重建基线**，所以 `SyncPreview.headline` 单独一条文案，
  且「只重建基线」按钮不出现（那个按钮本来就只在 `abort == SCALE_CIRCUIT_BREAKER` 时画）。
- **② 部分失败的半状态（本轮最有价值的一条，因为有复现证据）**：
  `SyncExecutor` 原来 `nasFailures.isEmpty() && commitObserved(...)` —— 一处 MOVE 失败就整轮不提交基线。
  而扫描器**排除了隔离区前缀**（`NasSyncViewModel:749`），于是"已经搬进隔离区的副本"在下一轮读起来
  就是"NAS 上消失了"→ 凭空造出一条 NAS 删除 → 镜像去**删手机原件**。
  `SyncExecutorHalfStateTest` 跑出的复现计划：
  `[MirrorNasDeletionToPhone(identity=IMG_ok.jpg@100, phoneUris=[content://media/restored/IMG_ok.jpg]), …]`。
  **改法**：无条件提交 `postExecution`（它本来就等于磁盘现状：搬走的已去掉、失败的还留在原位），
  把关交给 `MediaIndexRepository.commitObserved`（不完整扫描它自己拒写）。
  账本 `markPendingConfirmed` 仍要求该身份全部副本搬成功 —— 这条没松。
  ⚠️ 连带改掉两条钉住旧语义的测试 + 两处界面文案（「基线未提交（有失败）」→「基线未写入（本轮扫描不完整）」）。
- **③ 回收站授权整批 + 补上入口**：`MediaStorePhoneDeleter` 只有**一个** `pendingIntentSender` 字段，
  执行器逐身份调用 → 后面的覆盖前面的，界面按总数报"待系统确认 N 项"，用户确认只处理**最后一个身份**。
  而且同步页从来没消费过那个 sender（`notifyConsentHandled()` 全 App 零调用）。
  **改法**：整轮 `MirrorNasDeletionToPhone` 的 URI 收成**一批**、只发一次 `moveToTrash`；
  结果卡复用「手机独有清单」的既有按钮形态补上「去系统确认移入回收站（N 项）」，
  授权走 Activity 级 launcher（`MainActivity` 把 `onRequestDeletePermission` 传进 `NasSyncScreen`），
  确认后 `delay(1200)` 再重扫。
- **实测**：单测 **573 / 0 / 8**（559 + 8 + 3 + 3）；`assembleDebug --rerun-tasks` 通过；
  dexdump 全量最高 `DeckScreen` **242**（未涨）；装机 **161 / 0.53.13**（`aapt2` 核过）冷启动无崩溃。
  图库下拉刷新**深浅各一遍**（深色 +1s 转 / +4s 收；浅色 `lt_2` 转 / `lt_9` 收，页面全程不下移）；
  NAS 同步页**深浅各一遍**，并在真 NAS 上跑了一次**只读**「扫描并预览」→「两端一致，无需操作」，
  「上次扫描：今天 08:36（列 322 个目录）」落地。
- ⚠️ **两处只有单测、没实机触发**（已进第 8 节表）：新熔断文案（模拟器与真 NAS 匹配率 0%，
  **结构上走不到那条闸**，而拿 3 万张真实照片做删除实验是禁止的）；「去系统确认」按钮（本轮没执行任何删除）。
- **⚠️ 本轮确认的一件事**：**这台模拟器连的是真 NAS**（`sata11-13689098019`，30042 项、隔离区 2126 项）。
  以前把模拟器当"随便造素材的沙盒"，现在知道它在 NAS 侧是**真实数据** —— 只读扫描可以，
  **任何执行/隔离/清空都不许在模拟器上点**。

**r167（上一轮）：图库下拉刷新拆开 —— 圈只等相册，NAS 改后台扫（用户报障⑤）**
- 用户拍板「拆开：圈等相册，NAS 后台扫」。根因两条叠在一起：
  ①刷新动作把 `awaitScanSettled()` 也算进去（一轮 PROPFIND 几十秒，文档记过 85 秒）；
  ②**相册那一半其实根本没等** —— `onReloadAlbums` 只是 `resumeReloadTick++`，
  真正的重读在另一个 `LaunchedEffect` 里没人等。所以"圈转最久的那件事，并不是它在等的事"。
- **改法**：
  · `MainActivity` 新增独立标志 `albumReloadInFlight`（**不复用 `isLoading`**：那个驱动整屏加载态，
    图库刷新时闪一下加载页更糟），重读 effect 的 `finally` 收位；
  · 传给 DeckScreen 的 `onReloadAlbums` 改成**挂起版**：置位 → 踢 tick →
    `snapshotFlow { albumReloadInFlight }.first { !it }`，外面套 **15 秒保险丝**；
  · **删掉 `onNasRefreshAwait` 参数**（r150 为等扫描加的），NAS 改成只发起不等；
  · NAS 清单段头新增「扫描中…」态（`state is SyncUiState.Scanning`），四行仍走粘性结论不闪 0；
  · r150 的"页面不动、只留指示器"没推翻；四清单/隔离区**仍等真扫完**（整页就是 NAS 数据）。
- **实测**：深色下拉后 1 秒圈还在（`45_dark_t1.png`）、**3 秒已收**（`46_dark_t3.png`）；
  段头「扫描中…」在深色（`ns4.xml`）与浅色（`ns6.xml`）各 dump 到一次；
  圈收后 NAS 确实还在跑 —— 同步页「上次扫描：今天 06:36」跟着更新、NAS 独有瓦片回填出真封面、四行经历「对齐中→已熔断」。
- ⚠️ **没测到的**：浅色模式**重新计时刷新圈时长**没做成（模拟器两次都卡在启动加载态，抢拍拍在启动画面上）。
  时长是状态机、与主题无关，但按 r166 立的规矩这格算没测 → 已写进第 8 节真机待验。
- **本轮自己抓到的一次漏出货**：APK 装到模拟器之后才发现 `versionCode` 忘了抬（还是 r166 的 159/0.53.11）。
  重抬 160/0.53.12 → **重新全量构建 + 重跑全量单测** → 重装 → 才确认包内版本。**规矩：装机前先 `aapt2 dump badging`。**
- 单测 **559 / 0 / 8**；dexdump 全量：`DeckScreen` **242 不变**、`AlbumsGridContent` **226→222**（删参数）、
  `TabulaApp` 166→167、`DeckContent` 159；aapt2 **160 / 0.53.12**。
- **模拟器状态**：系统主题留在**浅色**；NAS 开关为开、`last_scan_at` 被本轮刷新推进过。

---

**r166（日间）：浅色模式拖动阴影罩住文字（用户追加报障 + 立双主题规矩）**
- **用户原话**：「浅色模式，图库长按瓦片，会出现一个矩形阴影框，非常丑。
  你测试的时候要考虑到浅色模式和深色模式，有时候两种模式视觉效果有差异。」
- **这就是 r165 我自己标的那格**：P6 当时写「深色底上看不见，所以没量化」。**没测的那格，用户替我测了。**
- **复现**：浅色（`cmd uimode night no`）+ 按住 0.9 秒抢拍 → `40_light_lift_b.png` 实拍到被拖瓦片下面
  一个灰色矩形把「名称 + N 张」整个盖住。
- **根因（r165 改错了地方）**：阴影挂在**外层 `graphicsLayer`**，而外层边界是整列（封面+名称+张数）；
  r165 只给它补 `shape = RoundedCornerShape(16.dp)` —— **等于把直角罩子改成圆角罩子**，文字照样被盖。
  深色底上阴影和背景同色，所以两轮都没暴露。
- **重做**：
  · 阴影移到**封面 Box**（本来就 `clip(RoundedCornerShape(12.dp))`），`AppAlbumGridCard` 新增
    `isDragging: Boolean = false`，封面 `graphicsLayer { shape = 12dp; shadowElevation = if (isDragging) 16f else 0f }`；
    外层只留 translation / scale / zIndex。
  · 标签行（`TagOrderDraggableRow`）是另一类错：中间行的真实圆角是 **0**，r165 硬写 16dp → 阴影比卡片圆一圈。
    改成把行的 `cornerShape` 组装成 `rowShape`，**clip 与阴影共用同一个形状**。
- **实测（两主题各两张）**：浅色瓦片 `41_light_lift_fixed.png` 阴影只贴封面方块；
  深色瓦片 `42_dark_lift_fixed.png` 无回归；浅色标签行 `43_light_row_drag.png` 抬起一条跟行齐边的软阴影；
  深色标签行 `44_dark_row_drag.png` 正常。
- **⚠️ 立为硬规矩（已写进第 9 节开头 + 第 0.1 节）**：**任何视觉改动，浅色 + 深色各测一遍**；
  阴影/波纹/描边/遮罩这类"跟背景同色就隐形"的东西，单主题测等于没测。
- **本轮踩的 Edit 事故（记一笔）**：给 `AppAlbumGridCard` 插 `isDragging` 时，old_string 多带了后面 4 行、
  new_string 没带回 → **静默删掉 `secondaryTextColor` / `isDarkTheme` / `modifier` / `disableImageLoading` 四个参数**，
  Edit 还报"成功"。靠立刻 Read 回签名才发现。**签名区改动后必须 Read 回看。**
- 单测 **559 / 0 / 8**；dexdump 全量 `DeckScreen` **242 不变**、`AppAlbumGridCard` 107（加参数没涨）、
  `TagOrderDraggableRow` 74、`AlbumsGridContent` 226；aapt2 **159 / 0.53.11**。
- **模拟器状态**：验证完把系统主题留在**深色**（`cmd uimode night yes`）；r163 播的 zzlqA/BBB/CC 探针图集仍在。

---

**r165（日间）：全 App 按下反馈统一去水波纹 + 拖动阴影收形（用户「一起就弄了」）**
- 把 r164 挂出的 P5/P6 两条一次做完。
- **P5 走了一段弯路，值得记**：先试一行全局开关 `LocalIndication provides ripple(color = Color.Transparent)`，
  编译过、装机过、**但实测没用** —— 设置页「图集标签管理」那一行按下仍整条压暗（竖切 y1250–1360 全 `0x19`，静置 `0x1C`）。
  M3 的 ripple 工厂不按传入色画（它按 `LocalRippleConfiguration`/主题现算）。回退成**逐点 `indication = null`**，
  一次扫 **57 处 / 21 文件**。**教训：全局 CompositionLocal 也不是万能开关，一样要像素实测。**
- **脚本坑（编译抓到）**：第一版扫描脚本对
  `.combinedClickable(` 这种**多行调用**的首行重复插了一遍参数 → 重复具名参数。
  修法是行尾为 `(` 时向前看 5 行有没有 `interactionSource`/`indication`。
  这是 HANDOFF「脚本改 Kotlin 必须逐处验证 + 立刻编译」的又一次实证：**这次是编译器兜住的，不是肉眼**。
- **实测**：改后按下与静置像素**完全一致**（波纹没了）；点按仍能导航（按下抬手后 dump 到「图集标签管理」页，
  顺带看到列表 `zzlqBBB 5 张 → zzlqCC 3 张` —— r163 的张数倒序没退化）。
- **P6**：两处拖动抬起的 `graphicsLayer` 补 `shape = RoundedCornerShape(16.dp)`。
  ⚠️ **深色底上这个阴影本来就看不见，所以没单独量化**，只能算"改了但没测"，真机/浅色下请用户顺带看一眼。
- **副作用（要跟用户说清）**：现在**所有**可点元素按下都没有视觉反馈，只剩触感。
  若某处觉得"按下去没反应"，回退就是把那一点的 `indication = null` 去掉（单点回退，不影响全局）。
- 单测 **559 / 0 / 8**；dexdump 全量 `DeckScreen` **242** / `AlbumsGridContent` **226** / `SettingsScreen` **202** 全不变；
  aapt2 **158 / 0.53.10**。一次性脚本 `tools/sweep_indication.py` 用完已删。

---

**r164（日间）：图库长按瓦片的矩形灰色色块**
- **取证方法（值得记）**：水波纹只在**按住的前几百毫秒**最明显，`adb exec-out screencap` 单次要 1–2 秒，
  所以用「后台起 `input draganddrop x y x y 9000` 按住 → 0.2 秒后抢拍一帧」。
  设备端循环截图（r162 那招）在这里反而**帧帧相同**拍不到 —— 因为拖动/选中的中间态是稳定的。
- **根因**：Material 默认 indication 画在**整列 Column**（封面 + 名称 + 张数）的矩形边界上，
  而这一列没有任何 clip → 灰块从圆角封面一路溢到下面的文字。全工程没有 `LocalIndication` 覆写，
  另有 22 处早就 `indication = null`，只有图集这一族漏了。
- **改动**：`CategorizedAlbumsView.kt` 6 处（`AppAlbumGridCard` 两分支 / `NasGalleryTile` /
  `CreateAlbumCard` / `SystemBucketRow` / `OtherAlbumsCard`）→ `indication = null` + 独立 interactionSource，
  按下反馈只留既有的 `lightTap`。死路径 `AppAlbumCard`/`CreateAlbumCardHorizontal` 没动。
- **A/B 实测**：改前帧 `25_press_02.png` 有灰块（波纹溢到「lqf / 9 张」），改后帧 `29_after_press_02.png` 按住期间无块；
  行为没退化 —— 退出多选后点瓦片仍进相册（dump 到「lqg / 10 张照片 / 宫格 列表 / 筛选栏」），长按仍进多选并开「批量操作」面板。
- **踩到的坑（本轮）**：① 模拟器上一轮遗留的 2.7 万行删除把 `system_server` 拖进**崩溃循环**
  （`Can't find service: window/input/activity`、`mCurrentFocus=null`、截图全黑），
  `adb reboot` 也没救回来，最后 `adb emu kill` + 冷启 AVD 才恢复（40 秒起机）。
  ② 为抢帧写的 `/sdcard/lqg/` 截图目录被 MediaStore 扫成一个 10 张的图集「lqg」，验证完已删目录 + 删行。
  ③ 长按 1 秒会**自动进多选**，之后点瓦片是勾选不是打开 —— 验证「点按打开」前必须先点「退出选择」，
  别把这种误判成回归（本轮我先误判过一次）。
- 单测 **559 / 0 / 8**（纯视觉，无新逻辑）；dexdump 全量 `DeckScreen` **242 不变**，
  改到的 `AppAlbumGridCard` 107 / `NasGalleryTile` 92 / `SystemBucketRow` 118 / `OtherAlbumsCard` 96 / `CreateAlbumCard` 91；
  aapt2 **157 / 0.53.9**。
- **挂出待拍板**：P5（其余 ~34 处水波纹要不要一起清）、P6（拖动抬起的矩形阴影，一行 `shape` 的事）。

---

**r163（日间）：图集默认按张数倒序 + 标签排序改长按拖动（用户报障第 3 条）**
- **③默认排序**：真凶是 `refreshAlbumsFromSystem` 的**第二条分支** —— 只要归过类就有使用记录，
  有记录就按**频率得分**排，`order`/张数只当并列兜底，所以"从没默认按张数"。现在只剩两条：
  **手动锁 > `AlbumManager.defaultOrderComparator`（张数↓→order↑→名称↑）**。
  锁分支同时重写：锁定项按锁定时写入的相对顺序排前，**未锁定项按默认排序跟在后面**（旧写法让未锁项按频率插队）。
- **③拖动**：删上下按钮，改长按行拖动（`TagOrderDragState` + `LazyListScope.tagOrderDraggableItems` +
  `TagOrderDraggableRow`）。机制照搬牌堆网格：长按起手重震、`offsetY/行高` 取整定目标位次、被穿过的行整体
  平移一行（spring）、上下 56dp 边缘自动滚动（**`scrollBy` 返回实际滚动量，必须补进 offsetY 才跟得住手指**）、
  落点提交 `onReorderAlbums`。圆角/分隔线按 `effectiveIndexOf`（当前视觉位次）算。
  行左侧两个 IconButton 换成 36dp 槽宽的 `DragHandle` 把手 —— **槽宽不变**，所以行几何与 56dp 缩进都没动。
- **「智能排序」整节是装饰品，已退役**：`smartSortEnabled` / 时间衰减 / 连续抑制 / 保持天数**四个偏好全 App 无人读**
  （r163 前 grep 实锤：只有本页读回显 + 写盘）。本轮删 3 个死偏好 + 3 个死 composable
  （`SmartSortToggleItem`/`SmartSortSliderItem`/`BeautifulRangeSlider`）+ 死参数 `onRefreshAlbums` +
  2 个死常量（`MANUAL_LOCK_DAYS`/`NEW_ALBUM_BASE_SCORE`）；唯一还有意义的保持天数改名
  `manualOrderLockDays`（**沿用旧 key `smart_sort_lock_days`，已装机设置不丢**）并**首次接线**到
  `AlbumUsageTracker.setManualOrderLock` —— 这是本轮把一个原本无效的设置变有效。
- **实测（模拟器，播种 zzlqA=1 / zzlqBBB=5 / zzlqCC=3）**：图库网格 bounds 行序 `64→9→5→3→1→0`（严格张数倒序）；
  `draganddrop` 把 zzlqBBB 下移两行 → `…9→3→1→5`（**5 张排到 1 张后面**，手动顺序压住默认）→ 返回图库网格同步跟随；
  `album_usage.json` 的 `manualLocks` 按拖出顺序写递减截止时间（默认 7 天）→ 重启保持。
- **⚠️ 未完成**：①「重置标签排序」到底部的点击没走查成 —— 本机 MediaStore **视频表有 2.7 万行陈旧空图集**
  （500+ 个空图集）把列表撑得极长，删除陈旧行的 `content delete` 爬得太慢没等到。重置的代码路径本轮没改
  （只改文案与 Toast），清锁+清记录仍由 `AlbumUsageTrackerResetTest` 守着。
  ②**行尾「可见性」眼睛在挂了整行长按拖动后还点不点得动，没实测**（理论上 `detectDragGesturesAfterLongPress`
  长按没触发时不吞点击，牌堆网格同款也正常，但那是推断不是测量）→ 两条都进了第 8 节真机待验表。
- 单测 **559 / 0 / 8**（新增 `AlbumDefaultOrderTest` 4 例）；dexdump 全量 `DeckScreen` **242 不变**、
  `AlbumTagManagementScreen` 157、`TagOrderDraggableRow` 66；aapt2 **156 / 0.53.8**。
- **模拟器状态备注**：本轮往 `/sdcard/Pictures/Tabula/` 播了 3 个探针图集（zzlqA=1 / zzlqBBB=5 / zzlqCC=3，
  共 9 张 414B 图），删掉了 images 表里 563 行 `2026-09-01_*` 陈旧行；验证留下的 7 天手动锁已把
  `files/album_usage.json` 清成 `{"records":[],"manualLocks":{}}`（下次开 App 就是默认张数倒序）。
  ⚠️ **模拟器现在处于不健康状态**：`content delete` 视频表 2.7 万行的事务仍在 MediaProvider 里跑（80% CPU、
  27 分钟 CPU 时间），App 反复**启动期 ANR**（`failed to complete startup`，不是代码问题）。
  下一轮动手前先看 `top`，必要时等它跑完或重启 AVD；**别把这种 ANR 误判成回归**。真机未动。

---

**r162（日间）：夜间冷启动白闪 + 瓦片字号对齐（用户一次报的 1、2 条）**
- 用户同时报了 5 条（见下一条"本轮在办的清单"），本轮先做能直接落地的 1、2 两条。
- **①夜间白闪**：根因是窗口层 —— `Theme.TabulaV3` 父类写死 `Material.Light`、没设 `windowBackground`、
  `res/values-night/` 不存在，而深色只在 Compose 里决定（`MainActivity.kt:202-213`）。
  修法见 spec 162。A/B 实测（模拟器 `cmd uimode night yes`，设备端连拍 8 帧取 (540,200)）：
  改前 f2–f8 `RGB(250,250,250)`，改后 f2–f8 `RGB(26,26,26)`。
  ⚠️ **工具坑**：`adb exec-out screencap` 单次 2–3 秒，抓不到亚秒级闪烁；必须**设备端循环截图**。
- **②瓦片字号**：主路径手机图集是 `AppAlbumGridCard`（Caption/Micro），NAS 四格是 `NasGalleryTile`（Body/Caption）；
  文档里的基准 `AppAlbumCard` 挂在 `hideHeaders=false` 上，而唯一调用方永远传 true —— **死路径**，
  所以 r107/r111 的"已对齐"落在看不见的地方。本轮把主路径抬到 Body/Caption，实测两处标题与副标题同 63px。
  代价：长名省略号提前一位（`2026-09-01_07-…`），按用户"栅格一致性优先于截断"口径接受。
- 单测 555/0/8（全量）；dexdump 全量 `DeckScreen` 242 / `DeckContent` 159 / `TabulaApp` 166。
- **模拟器状态备注**：为验字号往 `files/albums_metadata.json` 写过 2 条测试图集（AlphaAlbum / Camera），
  图库页现有 3 个图集（含早前的 `lqf`）；真机未动。

---

**本轮在办的清单（用户 2026-11-04 一次报的 5 条）**
1. ✅ r162 夜间冷启动白闪
2. ✅ r162 瓦片字号不一致
3. ✅ r163 标签排序：默认按张数倒序 + 长按行拖动（用户拍板「全局默认改成按张数」「长按行拖动」）
4. ✅ 已拍板 → **四簇全要且全部做完**：r168 安全三件套 / r170 静默失败与不可自助 /
   r171 性能与流量 / r172 状态与文案补齐（三簇合并成一个包出货）
   （⚠️ 编号已五次后移：插入 r164 灰块、r165 波纹清扫、r166 阴影修复、r167 刷新拆开、
   **r169 拖动排序失效报障**；以第 0.1 节为准）
5. ✅ 图库首页下拉刷新圈转太久 —— 已拍板「**拆开：圈只等相册，NAS 改后台扫**」→ **r167 已做**
   （`albumReloadInFlight` + 挂起版 `onReloadAlbums` + 15 秒保险丝；删 `onNasRefreshAwait`；
   段头「扫描中…」；r150 的"页面不动只留指示器"未推翻；四清单/隔离区仍等真扫完）
6. ✅ r164 图库长按瓦片的矩形灰色色块（用户追加报障）
7. ✅ r165 全 App 水波纹清扫（P5）+ 拖动阴影收形（P6）—— 用户「一起就弄了」
8. ✅ r166 浅色模式拖动阴影罩住文字（P6 的重做）+ **双主题验收立为硬规矩**
9. ~~⏳ **四簇已全部收官，没有排队的开发轮次了**。下一件事是第 8 节真机待验表：
   **真机还停在 r139**，连上先补装最新包 r170–r172（0.53.15）再逐项过。~~
   （**历史表述，全部过期**：四簇之后又做了 r173–r200；真机已到 186；当前待办见 §13 顶部 r201。）

---

**r161（日间）：全 App 死符号清仓**
- 全 App `private` 符号引用计数普查：11 个零引用实锤，删 8 个（AlbumManager undo 旧家族整链 +
  AlbumMapping 连坐两类型 + AlbumDialogs 两死构件 + Theme 两死色值），净删 116 行，dex 复查死字节码清除。
- GenieEffect/PhysicalLiquidGlass/RealLiquidGlass/SettingsScreen 的 6 个死符号
  （calculateGenieVerticesUpwardOptimized/easeInQuad/calculatePixelAlignedHairline/createLiquidGlassEffect/
  BeautifulSectionCard/newestImage）**未删**——脚本切割两次切坏文件已回滚，留 Edit 手工（纯美观，无行为影响）。
- 单测 555/0/8；aapt2 154/0.53.6。出货包 两清-r161-死符号清仓-0.53.6.apk。

---

**r160（日间）：U6 归类预选恢复（用户拍板）**
- 三模式归类标签全部带「已在该图集」勾标：SWIPE_AUTO chip 14dp / FIXED_TAP 13dp / LIST_POPUP
  行尾 16dp 蓝。语义 = 当前照片 bucketDisplayName ↔ 图集 systemAlbumPath 末段（既有判断），纯视觉。
- 模拟器视觉验证：弹层行勾 + 常驻条 chip 勾（截图+dump 双证）；SWIPE_AUTO 与 FIXED_TAP 共用
  DropTargetChip。验证后用户设置已恢复（SWIPE_AUTO + 随机漫步）。
- 单测 555/0/8；DeckScreen 242 不变；aapt2 153/0.53.5。出货包 两清-r160-u6归类勾标-0.53.5.apk。
- **门禁教训**：U6 改动后只 compileDebugKotlin 就 install 旧 APK，第一次"验证无效"——
  **装机验证前必须 assembleDebug**（compile ≠ APK）。

---

**r159（日间）：DeckGalleryGrid.kt 抽取落地**
- 按夜间产出的 runbook（docs/DECK-GALLERY-GRID-PLAN.md）一次成型：AlbumsGridContent(376 行)/
  CleanupCheckpointEffects(44 行)/AlbumBulkActionSheet(126 行) 迁入新文件（internal），调用点零改动。
  **DeckScreen.kt 2834→2224 行**。切片脚本带边界断言；import 以编译器点名为最终事实（runbook 少 9 条
  小写符号，教训已记 spec 159）。
- 单测 555/0/8；dexdump 全量：新文件 226/27/33，DeckScreen 242/DeckContent 159（不变）；aapt2 152/0.53.4。
- 模拟器冒烟：牌堆/图库正常。出货包 两清-r159-gallery抽取-0.53.4.apk。

---

**r158（夜间主题1）：死链清仓 + 归类预选功能考古**
- r157 后对全部 8 个 Deck*Args 做「构造点填充↔读取点」双向核对：其余类全填全读，r157 类无漏网活缺陷；
  删三处死代码（`DeckAlbumArgs.currentImageAlbumIds` 死链 / `loadingArgs`+`DeckLoadingArgs`+
  `LoadingState` 全链（首屏加载早已改一行轻提示）/ `lastAlbumActionName`），零行为变化。
- **考古发现（待用户拍板，转 8 节 U6）**：`currentImageAlbumIds` 在 V3.1.1 曾在下滑归类标签条上
  高亮"该图已属图集"，V3.2.0 重构丢失，死链掩盖至今；现版归类 UI 无任何已属标记。是否恢复等拍板。
- 单测 555/0/8；dexdump 全量 DeckScreen 242 / DeckContent 159；aapt2 151/0.53.3；冒烟牌堆/图库正常。
- 出货包 两清-r158-死链清仓-0.53.3.apk。

---

**r157（夜间主题0）：DeckGalleryNavArgs 死字段回归修复 + P1 固定相册验通**
- 夜间补验 8.1 表 r117 P1「固定相册」：模拟器播种 31 个 `lq-pin-*` 系统相册（>30 触发收纳）→
  「其他图集 → 取出」持久化正确、重启生效 ✅——但**当场不刷新**，实锤 r143 参数打包回归：
  `DeckGalleryNavArgs` 的 `pinnedRefreshKey`/`onReloadAlbums` 两字段调用方从不填充（恒默认值），
  DeckScreen 三处读点误读 navArgs 拷贝、真直参被遮蔽。三个受害点：①取出不即时刷新 ②图库下拉刷新
  的相册重读空转（NAS 扫描照跑，所以 r150 当时没看出来）③进整理范围的重读钩子空转。
- 修法：三处改回直参 + 删死字段留注释（spec 157）。模拟器复验：取出 lq-pin-03 **当场**出现 +
  其他相册 531→530 即时扣减。
- 单测 555/0/8；dexdump 全量构建 DeckScreen **240** / DeckContent 158；aapt2 150/0.53.2。
- 出货包 两清-r157-navargs死字段回归修复-0.53.2.apk。
- **探针环境备注**：模拟器为验证播种了 31 相册已全部清理（文件+MediaStore 行+pin 记录）；
  清理时 root sed 改 `tabula_prefs.xml` 被进程回写覆盖，UI 偏好（主题/引导标记/快捷按钮位置）重置，
  引导已重走、业务数据（recycle_bin.json/数据库/NAS 配置）完好无损。

---

**r154（2026-11-03）：图集多选「批量操作」改底部面板**
- 用户问「牌堆的批量操作弹窗是什么」——它是**图集级**批量操作（图库长按图集 → 顶栏「操作」→ 勾屏蔽/隐藏），
  不是照片批量栏；全 App 只剩这一处用 Material 弹窗 + 复选框。
- 用户拍板换底部面板：新增 `AlbumBulkActionSheet`（ModalBottomSheet，保留两个复选 + 说明 + 取消/确定）。
- 模拟器验收：长按图集 →「共 1 图集 · 已选 1」→「操作」→ 面板正常，勾选后 CheckBox `checked=true`。
- **门禁教训**：增量编译 dex 报 `DeckScreen` **254**，`--rerun-tasks` 全量重编是 **243**。
  以后寄存器门禁一律在全量构建上量（已写进 7.1）。
- 单测 555/0/8。

---

**r153（上一轮）：回收站查看器并入全 App 唯一查看器**
- 用户要求「UI 还是没有统一……把回收站的查看器也统一了，整个 app 就用一套」。
- 查清：全 App 只剩回收站在用自绘 `FullScreenViewer` + `RecycleBinImagePage`（约 550 行重复逻辑）。
- 修法：`SwipeableViewerOverlay` 新增可选 `actions` 槽（其余页面不传、布局零变化）；
  回收站改用它并传 `SourceRect` 获得 Genie 入场；删掉自绘查看器。
- 真机（r153）：回收站点开 → `1 / 3` + 信息胶囊 + 恢复/删除；背景取样 ≈ RGB(12,12,13)，与相册页一致。
  模拟器：点恢复 3→2 项、查看器自动 `1 / 2`；点删除弹「移入系统最近删除」确认。
- **同时核对 r152 的批量栏**：真机相册页与手机独有页动作文字 bounds 同为 `y=2544..2616`。
  若用户仍觉得某页不统一，需要他指明具体页面（我这边两页量到的是同一套）。
- 单测 555/0/8；dexdump `DeckScreen` 243 / `TabulaApp` 166 / `RecycleBinScreen` 188 / `SwipeableViewerOverlay` 90。

---

**r152（上一轮）：批量动作栏真正统一**
- 用户指出「打开图库 → 选任意相册 → 选中照片，批量动作栏没统一」。查清：r101 只迁了四清单/隔离区，
  相册页一直是手写的一份（Rounded 图标 + 12dp 内边距），回收站把动作放在顶栏（纯图标无文字）。
- 修法：`BatchActionItem.kt` 新增 `BatchActionBar` 外壳（渐变底 + navigationBarsPadding + 16/10），
  相册页/四清单/隔离区/回收站全部共用；相册页图标换 Outlined；回收站动作移到底栏（还原/彻底删除），
  顶栏只留取消 + 居中计数。字号按用户拍板统一 **13sp**（`LqFont.Caption`；文档旧文 12sp 已改）。
- 模拟器实测：相册页与回收站底栏文字 bounds 一致（y=2227..2290）；四清单/隔离区模拟器 0 项，未目视。
- 单测 555/0/8；dexdump `DeckScreen` 243 / `TabulaApp` 167 未动。详见 spec 152。

---

**r151（上一轮）：P2「重置标签排序」的 r117 修复是假修，已修好**
- 复现（模拟器播种）：3 个自建图集元数据 C=0/B=1/A=2 + 三条使用记录（C/B/A 时间递减）→ 图库 **C→B→A**；
  点重置 → 立刻 **A→B→C**；**force-stop 重启 → 又回到 C→B→A**。
- 根因：`resetAlbumOrder()` 只清手动锁、没清使用记录；排序在"无锁但有记录"时按频率得分走，
  `order` 只是并列兜底（`AlbumManager.refreshAlbumsFromSystem` 三分支，见第 0.1 节第四颗雷）。
- 修法：新增 `clearAllUsageRecords()`（记录+锁一起清，**同步落盘**）+ `reorderAlbums(..., lockManualOrder = false)`；
  确认弹窗文案补上"和使用记录"。实测：重置后 `album_usage.json` 记录 **0**、锁 `{}`，重启后仍是 **A→B→C**。
- 单测新增 `AlbumUsageTrackerResetTest` 1 条；详见 spec 151。

---

**上一轮（r150）的真机验收记录**

**真机验收（手机连上后补做，2026-11-03 19:0x，装机版本正是 r150 / 143 / 0.52.16）**
- ✅ **r150 三条全部通过**：`新建图集` 静止 y=**874** → 下拉中与释放后仍是 **874**（页面不动）；
  截图确认刷新圈在**标题栏「图库」下方、图集卡片上方**；本轮扫描 `last_scan_at = 19:04:49` 完成，
  圈在那之后才消失（真机扫描只要 1~2 秒，剪枝生效 —— "转很久"只在模拟器见过 85 秒）。
- ✅ **r146 角标验通，并纠正了 r146 当时的错误结论**：真机 `media_feature` **9696 条命中**
  （实况 9695 / 屏幕录制 1，扫 57744 项）；手机独有 342 项 → 类型筛「实况」**筛出 127 项**，
  每格右上角正常显示 **"Live"**。r146 当时写"今天一个都不会出现"是**拿模拟器空库推断了真机，错了**。
  教训：**模拟器的空库 ≠ 真机**，涉及数据量的结论必须上真机取。
- ⏳ 仍未验：「录屏」角标（全库仅 1 条屏幕录制，不在手机独有里）；手机独有删除全流程（**要动用户数据，等他点头**）。
  P2 重置排序已在**模拟器**验通（r151，见下），真机复验可选。

**这一轮把下拉刷新整个改向**（用户第三次反馈，直接给了参照物：小红书 / IT之家首页）：
「刷新之后图标才消失、刷新的位置要下来点、整体页面就不下拉和回弹了」。

- ❌ **r148 / r149 两轮的成果整条回退**：内容位移、`Animatable`、`holdUntilZero`、`PullShift` 与
  `PullShiftTest` 7 条全删。页面现在钉死不动 —— 实测 `新建图集` 静止 y=799、下拉过程中 y=**799**
  （r148 时代这里会跑到 988）。
- ✅ **指示器下移**：`indicatorTopInset` 用各页**量到的顶栏高度**，图库主页传 `topPadding`（实测 108dp）。
  截图确认圈落在标题栏下方、图集卡片上方那格里。相册详情 / 系统相册 / 四清单的刷新框本来就在顶栏
  **外面**（不是叠层），所以传 0 —— 那几页的圈从来没被挡住，**要不要也下移等他看真机再说**。
- ✅ **修掉一个真 bug**：`scanAndPlan()` 不是挂起函数（内部 `launch`），所以刷新动作立即返回，
  圈只靠 600ms 最短停留撑着，而 NAS 扫描实测 22 秒起 —— "看着刷完了其实还在转"。
  新增 `NasSyncViewModel.awaitScanSettled()`，五处刷新全部等真结束。
  **实测圈转了 85 秒**（`10:44:17.793` true → `10:45:42.835` false），与那轮扫描真实耗时一致。
- 🔎 **r149 那条"未复现的进程死亡"查清了：是 ANR 不是崩溃**。`am_anr: Input dispatching timed out
  … Waited 5012ms for MotionEvent` + `am_kill … user request after error`（我点了系统弹框）。
  dropbox 今天四条 `data_app_anr`（02:24 / 04:59 / 05:08 / 10:32），**前三条早于本轮改动**；
  trace 里主线程停在 Looper 的 `epoll_pwait`（空闲）。结论：模拟器被脚本化长滑动 + 扫描拖垮输入派发，
  **不是应用死循环**。教训：**截图拍在 ANR 冻结窗口上会误判成"UI 没画出来"** —— 我差点据此判定
  指示器没渲染，是逐帧日志（`inset=108.0.dp` 正常输出）把它拉回来的。

**仓库状态**
- HEAD = r154 提交；工作区干净。单测 **555 / 0 / 8**。spec 到 **154**。
- 根目录最新包 `两清-r154-图集批量操作面板-0.52.20.apk`（`aapt2` 实测 147 / 0.52.20-liangqing）。
- dexdump 门禁：`DeckScreen` 243（未触碰），`TabulaApp` 167。
- 真机已连（无线 adb，`adb-e152f205-LjxeRr`，23127PN0CC），装机 r153；模拟器装 r154。**注意：手机当时在别的 App 前台，脚本点击会落到那个 App —— 先确认前台再操作。**

**下一手注意**
1. **别再往下拉刷新里加内容位移** —— 这是用户第三次反馈后的定论，写死在第 0.1 节。
2. material3 **1.3.1** 两个坑：`PullToRefreshState` 没有原始手指距离；`PullToRefreshBox` 的
   `indicator` 槽位是 `BoxScope.() -> Unit`，**不带参数**。
3. 圈现在如实等于扫描时长 —— NAS 卡住会转很久（有 `withClient` 异常兜底，但**没有超时上限**）。
   若他嫌转太久，加的是超时，不是把 600ms 当遮羞布。
4. 模拟器做手势用 **≤1.5 秒**的短滑动，长 `input swipe` 会触发 ANR 把界面冻住。

---

## 附：常用检索

```bash
rg -n "fontSize = " app/src/main/java --no-heading | wc -l        # 应为 0（除 FontSizes.kt），有残留会被 FontSizeTokenTest 判红
rg -rn "SwipeableViewerOverlay\(" app/src/main/java --no-heading   # 查看器全部调用点
rg -rn "MediaViewerOverlay" app/src/main/java --no-heading         # 应为空（已删除）
rg -rn "PullRefreshGrid\(" app/src/main/java --no-heading          # 下拉刷新全部挂载点（应覆盖图库/相册/四清单）
rg -n "RecycleVisibility" app/src/main/java --no-heading           # 回收站过滤全部调用点（列表都要过它）
rg -n "SettingsItem|SettingsGroup|CustomBottomSheet" app/src/main/java/com/liangqing/photos/ui --no-heading
```
