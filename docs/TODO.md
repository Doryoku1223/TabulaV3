# 待办总清单（唯一入口）

> 本文件是**所有未完成事项的唯一入口**。别处（`docs/archive/BUG-QUEUE-真机-2026-11-26.md`、`docs/archive/FIX-LIST-一条改动-2026-11-26.md`、
> `docs/archive/AUDIT-2026-11-26-r881.md`、`docs/archive/PLAN-320dp-large-font.md`）是**证据与过程**，已归档到 `docs/archive/`，
> 只用来查"当时怎么验的"。**要开工看这里，要复现看归档。**
>
> 维护规则：做完一条就把状态改成 ✅ 并注明轮次；**不要删行**（删了就没人知道做过）。
> 新增缺陷先判断"是不是已有条目的另一面"，避免同一件事记三处。
>
> **多任务并行时先看 `docs/DISPATCH-2026-11-26.md`**（r888 的旧派单：轮次与行号已过期，只剩「冲突矩阵」可参考）：那里面有每条的「文件白名单 + 冲突矩阵」
> （例：大文件页接线与 snooze 落盘都改 `MainActivity.kt`，必须串行；`TopBar.kt` 归无障碍那条独占）。

**当前基线（r965 复核 · 2026-12-11）**：`git log -1` 为准（**未 push**）；
最近一次出货 **775 / 0.62.87-liangqing**（`两清-r965-设置族31处字面量收口-0.62.87.apk`，134,735,851 B，md5 `29293403385587f388fb6d296fbc76c3`，**已装模拟器、未装真机**）。
i18n **`migratable=0`**，实际余量 **325 处 / 40 文件**（r921 归零；不该迁的锁在 `docs/i18n-locked.txt`；**r958 未重测，仍是旧快照**）；
a11y `contentDescription` 另立一条口径 **2 处**（r929 起，`docs/i18n-baseline-a11y.txt`）；tests **1755 / 0 / 8**；
dex **20** 个最高 **207**（`NasDeckScreenKt`，以 `tools/lq_ship.py` 输出为准）。
release 变体 **已能构建 + 已真机冒烟**（r893 八条 / r922 通知链），**出货口径仍是 debug**，换口径在「待拍板」第 4 条。
设备口径：**主力机小米 14（`23127PN0CC`）**，S10e 自 2026-12 起离线（旧记录里"两台都装着"已不成立）；
r958 已装上但**未目视**（装机时设备锁屏），r959 / r960 **未装机**（无设备），三轮复验清单在 `docs/HANDOFF.md` 的 `## r958` / `## r959` / `## r960` §五。

---

## P0 · 每轮都在付的成本

### ✅ P0-1 完成页「回到图库」是死按钮
`onNavigateToAlbums` 从来没被 `MainActivity` 传过（默认 `{}`）。**r883 已修**，并加了护栏
`DeckCompletionExitWiringTest`（钉"调用点传了 isAlbumMode = true"）。

### ✅ P0-2 release 端到端 —— **r924 全通**（通知 r922 / OCR r924）

> **r924 release 实测（0.62.48 + 索引池修复，S10e / Android 12 / 37.4 MB）—— OCR 通过**：
> - ✅ **推理真的跑了**：前台推一张 `RELEASE PROBE 924`，logcat native 侧出现
>   `Loading mlkit-google-ocr-models/gocr/...model.tflite`（多个模型依次加载），无 `LqOcr` 失败告警
> - ✅ **文字已入库**：索引数 41 → 42 → 43；**重启后**在搜索页搜 `RELEASE` → 「找到 1 张 · 照片文字命中 1 张」，
>   结果缩略图就是那张探针图
> - ✅ **池子会跟着相册变化刷新**（r924 的修复，release 里能看见）：`W LqIndex : media changed, index pool refreshed: 41 photos / 42 photos`
>
> #### ⚠️ 更正 r922 记的判据：`/proc/<pid>/maps | grep -c mlkit` **不可靠**
>
> r922 用这条判「没加载」，实际会得到假阴性：`OcrIndexer` 在 `finally` 里 `recognizer.close()`，
> **一轮跑完 ML Kit 就会卸载**，采样晚几秒永远是 0。可靠的判据是这三条（按易用度排）：
> 1. `adb logcat | grep "Loading mlkit-google-ocr-models"` —— 推理一开始就会打（native，release 也在）
> 2. `adb logcat | grep LqIndex` —— 池子刷新（`Log.w` + ASCII，既不被 R8 剥、也不会撞 i18n 基线）
> 3. 重启 App 后在搜索页搜探针文字 —— 端到端最直观（不重启时搜不到是**下面那条**的锅，不是 OCR）
>
> #### 🔴 顺带暴露一条独立缺陷（不是 OCR，已单列 P1-9）
>
> 推图后**不重启**直接搜，搜不到；重启后立刻能搜到。原因：`allImages` 只在「权限变化 / 显式刷新 /
> resume 时列表为空」三条路上重载，**相册新增照片不会让它重载**。索引池 r924 已能自刷新，
> 但搜索排序用的是 UI 这份 `allImages` ⇒ 新图不在列表里，命中也被丢掉。
> 同一根因也意味着「App 开着时拍的照片，回图库要重启才出现」。见 **P1-9**。

> **r922 release 实测（0.62.48 / 37.4 MB，worktree 干净构建，S10e）**：
> - ✅ **不可调试**：`dumpsys package` 无 `DEBUGGABLE` 标记
> - ✅ **通知**：切后台后 `NotificationRecord id=1001 channel=tabula_fluid_cloud category=progress flags=0x2(ongoing) actions=1 vis=PUBLIC`，
>   通知栏显示「还剩 5 张 / 点击继续整理」，**无播放控件、无进度条**；`icon=Icon(typ=RESOURCE id=0x7f0800c8)` ⇒ **图标没被 R8 咬掉**；回 App 后自动撤销（计数 0）
> - ✅ **R8 无痕迹**：logcat 无 `ClassNotFoundException` / `NoSuchMethodError` / `Resources$NotFoundException`
> - ⬜ **OCR 推理：未验证成功**（见下）

#### OCR 未验成功 —— 如实记录，不算通过

推了一张 `QUARANTINE / TEST 2026` 的测试图进 `/sdcard/DCIM/Camera/`，确认已进 MediaStore（`content query` 能查到 `lq_ocr_probe.png`，相册 Camera 从 10 张变 11 张），
但：
- 搜索页显示「当前已索引 41 张照片」，**搜 `QUARANTINE` 无结果**
- 进程内 `/proc/<pid>/maps` 里 **mlkit 的 `.so` 计数为 0** ⇒ 推理链从未被加载
- release 把 `Log.v/d/i` 剥掉了，**日志侧也看不到**（这就是 P0-2 记的可观测性缺口，本次实测撞上）

**可能原因（未证实）**：索引是启动时对图片池做的快照，`indexPending` 有预算上限（`OcrIndexer.DEFAULT_BUDGET`），
新推的图要等下一轮 `ensureBackgroundLoop` 才进队；也可能 `force-stop` 后后台循环没被重新拉起。

**下次怎么验**（避免重复踩）：
1. 用 **debug 包**先确认「推图 → 搜索能命中」这条链路本身通（debug 有日志）
2. 再用 release 包重做，判据用 `adb logcat | grep "Loading mlkit-google-ocr-models"`（native 侧，release 也会打），
   或重启 App 后在搜索页搜探针文字。⚠️ **`/proc/<pid>/maps | grep -c mlkit` 这条判据已废**（r924 更正：`finally` 里
   `recognizer.close()` 会卸掉 ML Kit，采样晚几秒永远是 0，是假阴性）
3. 或直接走设置页的「OCR 索引」页手动触发 `indexAll`

**原记录（r907）**
> **r907 新增**：包 57.8 → **36 MB**（砍 x86_64，见下）；WebDAV 写链路在 release 下**外部证实可用**。
> 剩余两条都属「没走到」而非「走坏了」：① 通知可用设备上验「强制 run → 弹通知」；② 加新图触发一次 release 下的 OCR 推理。

| 项 | 现状 |
|---|---|
| **r907 端到端（release 实测）** | **WebDAV ✅ 外部证实**：DELETE 204 / MOVE 201×8 / MKCOL 405×20 / Range GET 206×15 / PROPFIND 207×125，真删后 PROPFIND 从 207→404、真移后源 404 目标 207、撤销两条 MOVE 全部核对。**WorkManager ✅ 类未裁**：3 个 Worker + `(Context, WorkerParameters)` 构造器都在 dex 里，周期任务能排/强制跑/重排，无 ClassNotFound/NoSuchMethod。**Room ✅** 数据读取正确。**CSV ✅** 真实落盘。**OCR 部分**：索引读取正常、1424 个 mlkit 类都在，但没触发新推理。 |
| **r907 体积** | 57.8 → **36 MB**（release 砍 x86_64 −21.8 MB）。⚠️ `packaging.useLegacyPackaging` **刻意没开**：它让 .so 在 APK 里被压缩，APK 小了但装完照样解压回 /data、占用一分没少，等于把体积从「下载」挪到「安装后」还多付解压时间。自己装的包净收益为零。 |
| **r907 可观测性缺口** | release 的 `-assumenosideeffects` 剥掉 `Log.v/d/i` ⇒ WorkManager 在 release 里完全静默，真出问题只能靠猜。要补就给 Worker 加一条 `Log.w`（w 没被剥）。 |
| APK | debug 137 MB，`application-debuggable`；**release 实测 57.8 MB、不可调试** |
| dex | debug 19 个 / 80.7 MB；**release 单个 `classes.dex` 7.7 MB** |
| release 变体 | `isMinifyEnabled = true` + `isShrinkResources = true`，r892 **首次构建成功**（6m08s，53 任务） |
| 签名 | ✅ r892 复用 `~/.android/debug.keystore`（`signingConfig = signingConfigs.getByName("debug")`），`signingReport` 确认 release 与 debug 的 SHA1 一致 ⇒ 可原地覆盖安装 |
| 出货脚本 | `tools/lq_ship.py:30-31` **已支持 `--release`**（默认 debug，按参数选产物）；换口径 = 调用时加一个参数，**不用改脚本** |

**r892 做了什么**
1. ✅ `signingConfig` 复用 debug keystore（不新建 keystore，否则装不上、卸载即丢 prefs / Room 索引 / 回收站台账）。
2. ✅ `proguard-rules.pro` 删掉 `-keep class androidx.compose.**`（把整个 Compose 运行时钉死）与 `-keep class coil.**`（2.7.0 自带 consumer rules），
   ML Kit 整包保留（官方无 consumer rules、有 JNI 反射注册），补 `mlkit_vision_text.**` 一条。
   **复核结论：全仓没有 Gson / Moshi / kotlinx.serialization，JSON 全是 org.json 手写解析 ⇒ 不存在 JSON 反射面**，
   所以**没有**按旧计划加 `com.liangqing.photos.**` 宽 keep（那是凭空省不下体积的猜测）。
3. ⬜ **`splits { abi }` 故意没做**：它对**所有变体**生效，debug 产物会从 `app-debug.apk` 改名成
   `app-arm64-v8a-debug.apk` ⇒ `lq_ship.py` 立刻断，等于偷偷换了出货口径。要做先改脚本或只在 release 生效。

**r893 冒烟结果（release APK 装在备机 Galaxy S10e / 320dp 实跑）**：8 条全通 ——
拍牌首页（卡片渲染 + 图片解码）／图集页（手机图集 2 个 + NAS 清单三瓦片）／回收站（1 项待处理 · 清空）／
NAS 独有（28497 项，缩略图正常加载）／搜索（占位符 + 「已索引 12 张照片」，说明 Room/OCR 索引读取正常）／
统计（19.49 MB + 每相册占比 88.4%/11.6%）／导出 CSV（弹出系统保存框 `documentsui PickActivity`）／
主题（深色 ⇄ 跟随系统均正常，测完恢复「跟随系统」）。
**同时闭环了 P1-1 的 release 侧**：「最大 20 张照片」行 + 点「查看」进页（6.27/3.64/2.46 MB 降序）全通。
签名验证：debug 709 能**原地覆盖** release 708 ⇒ `debug.keystore` 复用有效，换口径不会丢 prefs/Room/回收站台账。

**下一步（需用户拍板）**：① 出货时改用 `lq_ship.py --release`（包从 137 MB 降到 57.8 MB，脚本已支持）；
② 或先让用户在自己手机（小米 14）上手动装 release 包再跑一轮真实使用，确认无 R8 咬反射问题后才换。
**风险仍在**：自动化只覆盖了 8 条主链路，WebDAV 写操作（真删/真移）与后台 WorkManager 没在 release 下走过。

---

## P1 · 该修，但要知道代价

### ✅ P1-1 大文件页（最大 20 张照片/视频）真机**完全进不去** —— r889 已修
根因比原判断深一层：r610 认定"传进去也从未渲染"就删了参数，真相是链路**断在中间层 `StorageOpportunityCard`**
（它没再往 `OpportunityRowsContent` 透传）⇒ 那一行在图库之外所有入口永不出现。
现有 `StatisticsScreen` → `StorageOpportunityCard` → `OpportunityRowsContent` **整链显式透传、三层都不给默认值**
（漏传编译不过）；`MainActivity` 实参 `remember(mediaForAlbums) { topLargeFiles(mediaForAlbums).sumOf { it.size } }`
与大文件页同口径，`onOpenTopLargeFiles = { currentScreen = AppScreen.TOP_LARGE_FILES }` 补上了全仓**第一个**导航调用点。
**验到哪步（2026-11-26 23:20 备机 Galaxy S10e 实测，已闭环）**：装 705 → 牌堆页右上「设置」→「数据与存储 › 综合统计」→「立即扫描」（图片 19.49 MB）
→ 下滚，**「最大 20 张照片 / 合计 19.49 MB · 看看最占地方的是哪些 / 查看」这一行正常出现**；
点「查看」**成功进入「最大 20 张照片」页**（照片/视频两个页签，按大小降序：6.27 MB / 3.64 MB / 2.46 MB…）。
⇒ 行渲染与导航两个环节都通了。**未验**：`topLargeFilesBytes == 0`（空图库）时统计页是否真的与改动前逐像素一致。

### ✅ P1-2 「稍后处理」的 snooze 只存内存，重启又弹 —— r890 已修（未目视）
**已修（r890）**：新增 `data/preferences/SnoozeStore.kt`（`SnoozeEntry` + `pruneSnooze` 纯函数 + `encode`/`decode`，
落盘格式 `<uri>\t<millis>` 存 `getStringSet`；以**最后一个 Tab** 为界，坏行跳过不崩启动；同 URI 取较新时间戳）。
`MainActivity` 三处接线：进组合时从 prefs 起手并按 7 天清一次；拿到当批 `cleanableResult` 后再按「源文件仍有效」清一次并回写；
`onDismiss` 合并落盘（不是覆盖，盘上别的批次记录保留）。护栏 `SnoozePruneTest`（6 条，纯 JVM）。
**边界口径**：`elapsed >= 7×24h` 即过期；钟往回拨按未超期保留（宁可多记一天，也不误删让弹窗重弹）。
**验到哪步**：门禁全绿（1578/0/8）。**未目视**：杀进程重进图库需要复现「有待清理原图」的状态，备机上造不出来。
**残余风险**：清理用 `getCleanableUrisForAllAlbums()` 的返回值当 alive 集合；若媒体索引尚未就绪导致返回**部分**结果，
可能把仍有记录的 URI 判死 ⇒ 极端情况下多弹一次（不丢数据）。真机若撞到，改成「只按 7 天清、alive 只用于提示」。

### ✅ P1-3 i18n 资源护栏 + TopBar 无障碍文案 —— 均已完成（r889 / r890）
`app/src/test/java/com/tabula/v3/I18nResourceParityTest.kt`（新建，4 条用例）已守住：
① `values/strings*.xml` × `values-en` **文件成对**；② 同名文件**键集合相等**（失败信息点名具体键）；
③ 每键**`%` 占位符多重集相等**（`%1$s` 写成 `%s`、`%1$d` 丢了、位置调换都会红）；④ plurals / string-array 只比名字集合。
纯 JVM（JDK DOM 直接读 XML，不依赖 Robolectric/Resources），res 目录找不到时 `assumeTrue` 跳过并打印试过的路径。
**r889 当时的基线：绿**（1571 测试 / 0 失败；当前 1656）。
**r890 补齐**：`TopBar.kt` 四条 `contentDescription` 已迁到新建的 `res/values/strings_a11y.xml` + `values-en/strings_a11y.xml`
（`a11y_top_bar_albums` / `_duplicates` / `_recycle_bin` / `_settings`；中文值与原文逐字相同 ⇒ 中文环境零变化）。
同时把 `docs/i18n-baseline.txt` 里 `TopBar.kt` 的基线 **6 → 2**（全仓 1809 → 1805），否则 `I18nBaselineTest` 会因"基线虚高"红。
**✅ r929 已做：contentDescription 纳入独立基线口径**（`docs/i18n-baseline-a11y.txt`）。
原建议：基线只扫字符串字面量，`contentDescription = "GitHub"` 这种纯英文 a11y 文案一处都数不到。
现在 `tools/lq_i18n_baseline.py` 多输出一条 `a11y=` 并做漂移检测，`I18nBaselineTest` 多一条同名闸
（`no file may exceed its a11y contentDescription baseline`），口径=**任何语种**的
`contentDescription = "字面量"`（`null` 与变量不算）。存量只有 2 处，都是品牌名（`GitHub` / `TaTa`），
显式留在基线里。

### ✅ P1-4 NAS 清单副标题：`if` 与 `+` 的优先级把时间吞了 —— r889 已修
`CollectionPages.kt`（清单两处调用点）原来直接拼
`目录 + " · " + 大小 + if (多路径) " · NAS N 处" else "" + " · " + 时间`。
**真根因（与旧描述不同，实测复核）**：`if/else` 被 `+` 更高优先级绑成一整段，
`paths.size > 1` 时 `else "" + " · " + 时间` 整串被跳过 ⇒ **时间戳消失、改由处数顶位**；
`== 1` 时 else 分支生效，暂时看不出问题。所以旧记录里"`== 1` 多一个空段"是**误判**。
现抽出纯函数 `collectionSubtitle(folder, sizeText, pathCountText, stampText)`（`internal`，同文件）：
逐段收集、空白段跳过、`joinToString(" · ")` 连接，运算符优先级不再参与。
护栏 `app/src/test/java/com/liangqing/photos/ui/CollectionSubtitleTest.kt`（8 条用例，含"多路径时时间戳仍在"这条回归钉）。

### ✅ P1-5 顶栏图标按钮触控 40dp —— r906 销项：**前提不成立**
`clickable` 自带 `LocalMinimumInteractiveComponentSize`（48dp）最小触摸扩展：图标视觉 40dp、相邻热区
6–10dp ⇒ **实际 touch region 是 46×48dp**，不是 40dp。§一（320/1.0 等五个组合）实测：中心点中、间隙点不中、
无死区；gap 全为 6dp，小于 8dp 的"中点切分"阈值，所以**点间隙 = 点了旁边那枚**（与 44pt 平台口径一致）。
若真撑到 48dp：图标组 +32dp ⇒ 日期槽 400→292px ⇒ **1.0 字号下 `2026 Nov` 必被截断**（= 拿 23% 可用宽度
换 2dp 不存在的触摸增益）。**结论：③ 不动，视觉尺寸合规性属于设计，不属于缺陷。销项。**
`TopBar.kt:560` 的 `Modifier.size(size)` + `:564` 的 `.clickable(...)`，牌堆窄屏传 40dp。
撑到 48dp 的办法是 `minimumInteractiveComponentSize()`，但 `actionGap` 只有 6–10dp，
**撑开会互相吃邻居的点击区**。⇒ 已随本项销项，**不再需要拍板**。

### ✅ P1-6 跨页一致性 —— r906 结案（回顶 + 空态都已收口）
- ✅ **回顶（r892 已做）**：图库主页原缺「点顶部固定区回到最新」，r294 口径早已在相册内页与清单页生效。
  `DeckGalleryGrid.kt` 的 `GalleryTopBar` 加必填 `onScrollToTop`（漏传编译不过），挂在本页标题那一层 `Box` 上
  （`indication = null`，选择模式不加）。
  **备机实测（320dp）**：滚动态 → 点顶栏空白区 → 与初始顶部态**逐像素一致**（`ImageChops` bbox `None`）；
  对照组「滚动态 vs 顶部态」差异 bbox 非空 ⇒ 比对有效。搜索/设置两个图标仍各自打开对应页（没被新热区吞掉）。
  深色主题顶栏正常。**未验**：宽屏（720dp）与字号 2.0 下的热区边界。
- ✅ **空态两套（r905 收口）**：14 处候选 → **实改 5 处**（`NasDeckScreen:765` / `TopLargeFilesScreen:158` /
  `AlbumTagManagementScreen:869` / `CategorizedAlbumsView:695` 的 `EmptyAlbumHint` / `AlbumCleanupScopePage:414`），
  其余 9 处不改：`AlbumCleanupScopePage:519/584`（单行与内联提示套 100dp 圆底是反向恶化）、
  带特殊插画/按钮组合的（造型差太远）、`LqEmptyState` 特征文案（已贴合）。
  **`EmptyStateView` 零改动**——这是判断"统一方向对不对"的标志：要给共享件加一堆参数才能统一，
  说明那些地方本来就不该统一。

### ✅ P1-7 大文件 —— **牌堆三块全收口（r927 / r935 / r936 / r937 / r938）；「拆不动」三处已定案**

> r938 之后**牌堆这一层不要再拆**：`CardStack.kt` 270（入口/参数）、`SwipeableCardStackContent.kt` 1116（引擎）、
> 三个持有者 `DeckDragState` 89 / `DeckClassifyState` 166 / `DeckGeniePreload` 236、`DrawModeParams.kt` 1570（摸牌引擎）。
> 下一步只剩「两个外壳合并」，已定案**不做**（见本文件 §「判定不做」与 HANDOFF §4）。

**r927 现状**：r926 停在 WIP 分支的侧位卡片那一刀，已在模拟器验过五段锚点后**合并**；
同轮又把 `SwipeableCardStackContent` 整体搬到同名新文件（纯文件移动），
`CardStack.kt` **1713 → 270 行**（`DeckSideLayers.kt` 127 / `SwipeableCardStackContent.kt` 1448）。
门禁 **1652 / 0 / 8** + detekt 0 + lint 0；**S10e 未装 739**，真手指手感仍待真机。

**✅ r935 第一刀（拖拽状态持有者，出货 747）**：新增 `DeckDragState.kt`（89 行），把原先铺在 1405 行里的
5 个 `Animatable` + 12 个 `remember`（方向锁 / 是否拖过 / 三个阈值震动标记 / 起始时刻）收成一个类，
并把这三条固定收尾收成方法（`animateToRest` 弹簧归位 / `snapToRest` 瞬时归位 / `resetAfterAnimation`）。
`SwipeableCardStackContent` **1448 → 1405 行**（diff 170 增 / 184 删）。**刻意没动的**：归类模式那 7 个字段、
预加载 bitmap/Job 那 8 个字段仍留在 composable 里（与 `p.albums`、Coil 缓存、回收时机纠缠，属下一刀）；
`pointerInput` 里三个 `detectDragGestures` 回调一行没改 ⇒「谁在什么时候写状态」与 r927 一致，
弹簧参数（MediumBouncy + StiffnessLow）与复位时机原样搬过去。

**✅ r936 第二刀（归类状态持有者，出货 748）**：新增 `DeckClassifyState.kt`（166 行），把归类模式那 8 个字段
（`isClassifyMode` / `selectedAlbumIndex` / `classifyStartX,Y` / `lastSelectedIndex` / `lastSelectionChangeAt` /
`lastCalculatedIndex` / `lastIndexUpdateTime`）+ `onClassifyModeChange` / `onSelectedIndexChange` 两个回调收进一个类，
入口收成 5 个（`enter` / `exitBelowThreshold` / `resetForNewCard` / `resetAfterAnimation` / `offerSelection`），
**行为零变化**（逐项对照见 HANDOFF `## r936` §二）。`SwipeableCardStackContent` **1405 → 1352 行**。
模拟器实测下滑归类：默认归 Camera（34→35）、斜拖改选 `SummerVacationHawaii2026`（1→2）、计数 `15 → 13`，
mid-drag 截图拍到标签条高亮；出货包复验 `15 → 14`。门禁 1688 / 0 / 8 + detekt 0 + lint 0 Error。

**✅ r937 第三刀（预加载状态持有者，出货 749）**：新增 `DeckGeniePreload.kt`（235 行），把下滑归类 / 上滑删除
两张 Genie 位图的 8 个字段（2×`bitmap` / `isLoading` / `Job` / `图片 id`）+ 两段几乎逐行相同的加载函数 +
两段等 100ms + 三处回收收成一个类；对外 10 个入口（`preloadGenie` / `preloadDelete` / `awaitGenieBitmap` /
`awaitDeleteBitmap` / `clearGenie` / `clearDelete` / `releaseGenieBitmap` / `resetAll` / `dispose` /
`prepareGenieBitmap`，另有 `createFastBitmap`）。`SwipeableCardStackContent` **1352 → 1116 行**。
**行为零变化**：独立复核 10 项逐项等价（字段 / 守卫 / 落地三重校验 / 等待时机 / 回收语义 / `remember` key /
「composable 里没人读这 8 个状态」），两处刻意保留的差异（`resetAll` 的清理顺序、`releaseGenieBitmap` 不动 Job 与 id）
已在 HANDOFF `## r937` §二 记明，**别顺手统一**。**真机 + 模拟器双路验过**（真机只做不落地的拖拽，没碰照片）。

**✅ r938 第四刀（DRAW 摸牌路径收口，出货 750）**：`DrawModeParams.kt` 里那套 170 行等价预加载与 8 个归类字段副本
全部换成共用持有者，`1762 → 1570`。唯一结构改动：`DeckGeniePreload` 改收「方向 lambda」而不是 `DeckDragState`
（摸牌有自己的方向锁）。行为映射逐项记在 HANDOFF `## r938` §二，两处不可观察差异（回调包在 UNDISPATCHED 里、
`selectedIndex` 初值）也已写明。**DRAW 零测试覆盖**，这刀只能靠手测：模拟器右滑发牌 / 左滑收牌 / 下滑归类 /
上滑删除 / mid-drag / 点卡进大图全通，crash 空。

**同轮 B（大字号折行）**：`ModeToggle` 格宽 `80.dp` 死值 → `max(80dp, 实测最宽标签 + 16dp)` + `maxLines=1`；
1.0 档逐像素 0 差异，1.5 档真机 + 模拟器实拍均单行不压字。详见 HANDOFF `## r938` §三。

**⚠️ r938 真机新观察（未定性，别当已修）**：① 回收站**恢复**后同一会话牌堆「N 张待整理」不重算，冷启动才回；
② 截图落 `/sdcard` 根目录会被 App 索引进牌堆（测试截图统一落 `/sdcard/s.png` 并即删）。

**实测行数（r939 复核）**：`MainActivity 2705` / `NasSyncViewModel 1767` / `DeckScreen 2445` /
`AlbumViewScreen 1751` / `CategorizedAlbumsView 1767`（在 `ui/components/`，不在 `ui/screens/`）/
`SwipeableViewerOverlay 908`（r922 拆成 `SwipeableImagePage 572` / `RemoteViewerPage 330` /
`ViewerViewChrome 303` / `ViewerContentLoaders`，见 `## r922`）。
`CardStack.kt` **270（r927）** —— 只剩入口 + `SwipeableParams`；引擎本体在 `SwipeableCardStackContent.kt`
**1116（r937）**（+ 侧位卡 `DeckSideLayers.kt` 127；三个状态持有者 `DeckDragState` 89 / `DeckClassifyState` 166 /
`DeckGeniePreload` 240）。动引擎仍请按 `docs/DECK-GESTURE-ZONES.md` 五段锚点核，
**真机已可用于是首选真机**（S10e 无线 adb，口径见 HANDOFF 文首 §5），没真机时用模拟器 `tdashcam_phone`。

**`NasSyncViewModel` 2588 → 2004（-584）**。注意这不是单调下降：
r912–r914 三轮抽走 **730 行**（-27%），r916 为把「三写」收成唯一写口又**加回 43 行**
（`NasCarrierTriple` 纯函数核 + `pruneNasCarriers`）。
**这个取舍是对的** —— 宁可行数多一点，也不要「两个写点各自手写三份赋值」。已抽出：
`NasDuplicateActions.kt`（466）/ `NasBacklogConvergenceActions.kt`（433）/ `NasQuarantineRecoveryActions.kt`（406）。
~~剩余最大块是 `cleanBacklog` 全家约 221 行，25+ 依赖且被 `NasCleanCancelStateTest` 钉函数体~~
→ **✅ r929 核实：这件事 r922 就已经做完了**（`NasCleanBacklogActions.kt` 398 行，含
`cleanBacklog` / `cancelClean` / `retryClean` / `applyPartialClean`；VM 只剩 5 行同名转调）。
测试同一轮已改成**行为断言**（直接构造 `NasCleanBacklogActions` + `FakeHost`/`FakeBookkeeping`，
不再读源码字符串）。**这段台账停在 r922 之前，是过期记录** —— 又撞了一次「派活前先 `git log` 核一遍」
（见本文件 §「r909 Step 0 的两条」上方那条教训）。

**`NasSyncViewModel` 当前 1767 行**（r933 收口之后；r932 拆扫描历史映射后是 1776，r931 拆尾部探针后是 1798）。
r929 把剩下两个候选逐项核过了（不是估的），r930–r932 三个候选**全部落地**（P1-7 的拆分清单已清）；
r933 又对这三刀做了一轮复查收口（只删重复注释与转发层，行为零变化）：

- **✅ 连接/配置块已拆（r930，出货 742）**：搬出到 `NasConnectionActions.kt`（223 行）——
  `urlFor` / `authHeader` / `isConfigured` / `saveConnection` / `ensureConnectionChecked` /
  `testConnection` / `resetStatus`；宿主侧只剩 `ConnectionConfigHost` 一张窄口（7 读 3 写：
  配置四件套 + 照片根 + 开关 + 当前横幅；落盘六件套 + 回写横幅 + 取文案）。
  **`withClient` 按评估原样留在 VM**（6 处直接调用 + 4 个子模块的 `runWithClient` 注入）。
  **行数几乎没降：1819 → 1812**（搬走约 90 行，窄口与注释又占回去）—— **收益是 11 条行为单测**
  （`NasConnectionActionsTest` 340 行，`testConnection` 以前零单测）：
  一个字段没填 → `Unknown` 且不发请求 / 填了一部分 → `Failed(没填全)` 且 hint 为 null /
  拼不出根 → 同样按配置不全 / 探针通过 → `Ok(根)` 且先过 `Checking`、客户端必须 `close()` /
  探针抛异常 → `Failed(异常消息, 连不上)` 且不清 `state` / 已测过不重复探 / 开关关着不探 /
  保存后立刻用**新**配置自检 / `urlFor` 逐段严格编码（r485 那种括号路径）/ `authHeader` 逐字节。
  两处顺带的改动都记在这里，别当成「顺手重构」：①把写死的 `WebDavNasClient` 换成注入的
  `clientFactory`（**就是为了这三条分支能被测**，没有它就等于把耦合换个文件放）；
  ②`authHeader` 的 `android.util.Base64` 换成 `java.util.Base64`——输出逐字节相同
  （`NO_WRAP` 与基本编码器都不折行），但前者在纯 JVM 单测里是桩实现，这条护栏原本跑不起来；
  minSdk 31 ⇒ 新 API 一直可用。
- **❌ 扫描链不能整条拆**：`scanAndPlanInternal`（`L869–965`）本身才 ~100 行，但连上 `autoScanIfNeeded` /
  `autoScanForBacklogIfNeeded` / `updateAutoScanInterval`（`L785–852`）要读写**约 20 样**宿主状态
  （`nasEnabled` / `scanJob` / `proposed` / `state` / `updateBacklog` / `lastPlanned` / `lastScanDirs` /
  `lastProbe` / `connectionStatus` / `showingCachedBacklog` / `cacheSavedAtMillis` / `lastScanAtMillis` …），
  其中 8 样是**扫描 / 执行 / 清理三条路共用的写回**。按这个口径搬，host 接口就是 VM 的镜像 ——
  只是把耦合换个文件放，行数降了、可测性一点没涨。
- **扫描链里有两小块值得单独摘**（比整条搬便宜得多）：
  ① **✅ `recordScanReport` 已拆（r932，出货 744）** —— `NasScanReportMapping.kt` 66 行的**纯函数**
  （`state` + `proposed` + `quarantineCount` + `scopeKey` + `atMillis` → `NasScanReportRow?`），
  VM 里只剩落库 + 刷新历史 + 「拿不到 proposal 就不记」；**1798 → 1776，换来 6 条
  `NasScanReportMappingTest`**（失败轮数字全 0 / 成功轮逐字段取自本轮 / 定性三态 / 读不出的名单 / 无提案不记 / 失败轮必记）；
  ② **✅ `runTailProbe` 已拆（r931，出货 743）** —— `NasTailProbeActions.kt` 164 行：
  候选筛选（命名杀 + 体积门槛 + 已测过 + 随机抽样）、命中/不是/拉不到三条结论、
  `nasurl|` 落库键、「落库不全只报部分」都在里面；宿主侧只剩 `TailProbeHost`
  （NAS 独有条目 / 当前状态 / `urlFor` / `authHeader` / 取文案 / 回写状态）与
  `TailProbeFeatureStore`（已测结论 / 落库 / 库路径）。`tailProbe` 仍是 VM 的 Compose 状态（界面直读）。
  **行数 1812 → 1798，收益是 7 条 `NasTailProbeActionsTest`** —— 这块以前零单测。
  ③ **✅ r933 复查收口（出货 745）** —— 三刀逐条问过「有没有更简单的写法」，落地四条：
  `NasConnectionActions.saveConnection` 改收 `NasConnectionDraft`，六参数只剩 VM 公共方法这一处（VM 自己组装）；
  `ensureConnectionChecked` 两条 `return null` 合成一个表达式；探针里 `mapLimited` 尾部多余的 `Unit` 删掉；
  同一段「为什么」不再在文件头 / KDoc / VM 转发处各写一遍。`NasSyncViewModel` **1776 → 1767**，
  GATE 仍 **1680 / 0 / 8**（这刀不加测试）。
  刻意**没动**的两处（评估后不划算，记下来免得下轮再想）：① 把 `TailProbeHost` 的 `urlFor` / `authHeader`
  挪成构造参数 —— 6 个 lambda 的构造器并不比 6 成员的接口好读；② 让 UI 直接传 `NasConnectionDraft` 给 VM ——
  该类型是 `internal`（窄口类型一律 internal），公共 VM 方法不能暴露它，为省一层转发改 public 不值得。

（r908 原始拆分方案的三条结论保留如下，供后续步骤参考。）

1. **原来的"五桶"模型少了一整个桶**：**重复文件**（列表 / 组级隔离 / 内容校验 / 对齐抽查 / 尾部探针）
   合计 **505 行 / 20% / 13 个函数 / 32 个 UI 调用点**，是全类第二大独立职责，且**外面已经有专属页面**
   `NasDuplicateGroupsScreen`。这是最该先拆的一块。
2. **18/41 个 bug 修复标记聚在 L1600–L1999**（清单↔隔离区的撤销/还原桥）——
   **这一段是全项目 bug 密度最高的代码**，任何"按职责对半切"的方案都会正好切在这里。
3. **推荐方案 C**：先做"三写收敛"（Step 0），再按 ⑥重复 → ③隔离区 → ①连接 → ⑤批量 下沉逻辑，
   最后只把 ⑥ 和 ④ 拆成独立 VM。**用 16% 的 UI 改动量拿到 69% 的体量削减**。
   直接按职责拆 6 个 VM（方案 A）要改 **216 处调用点**、且必须把三写不变式拆成跨 VM 契约 —— 历史证明那条链极脆。

### ✅ P1-8 i18n —— **真债归零**（r909 盘点 89 → r921 迁到 **0**）

**`python tools/lq_i18n_baseline.py` 现在报 `migratable=0`。**

- **资源侧**：中英 **43/43 文件成对**，占位符不一致 **0**，英文侧仅 1 条 CJK（贡献者名单，应保留），
  9 条中英同形（`A→Z` / `NAS` / `RAW` / `ISO` / `1–10 MB`，本来就该一样）。
- **源码侧**：r913–r921 把可迁的 89 处全部迁完；剩余 325 处全部是 **D 判据耦合 214 / E 开发者消息 94 / F 日期格式串 17**，
  登记在 `docs/i18n-locked.txt`，**不该迁**。

**r921 补锁的 9 处（之前被误算进 migratable，是虚高）：**

| 文件 | 处 | 为什么不能迁 |
|---|---|---|
| `RecycleGrouping.kt` | 1 | `const val UNGROUPED = "未分类"` 是**分组键** |
| `StorageStatsManager.kt` | 1 | `groupBy { … ?: "未知" }` 是**数据 key** |
| `PhotoSearchRanking.kt` | 1 | `groupBy { … ?: "其他" }` 既是键又被当组名显示 |
| `CollectionPages.kt` | 1 | `FOLDER_ROOT_KEY`，`folderTail` 被 6 文件调、含无 Context 的纯函数 |
| `CollectionScreen.kt` | 1 | `NO_PATH_KEY`，`folderGroupLabel()` 是**分组+排序键** |
| `AlbumManager.kt` | 2 | `@Deprecated("不再使用…")` 编译器警告消息 |
| `MainActivity.kt` | 2 | `viaLabel` 只进 `SystemTrashCheck.lastAttempt` 供 CrashLog 诊断导出 |
| `NasSyncViewModel.kt` | 1 | `Log.w("LqLedger","记账失败：…")` 记账告警，用户看不到 |

> ⚠️ **`migratable` 是虚高过一次的教训**：那 9 处里有 4 处是**分组/排序键**，
> 迁进资源不会报错，而是让回收站 / 按文件夹分组在**运行时静默错乱**，且没有任何测试会红。
> **以后看到「还剩 N 处」，先逐条确认它不是键。**
>
> 另有一条横向陷阱（r921 撞到）：`NasReceiptPolicy.fromLegacyText` 靠 `startsWith("已撤销")` /
> `contains("移入隔离区")` **从文案反推回执类型**（决定撤销胶囊 3 秒还是 6 秒、有没有撤销按钮）。
> 迁这些文案必须**先让类型显式化**（`DeckDisposeOutcome.quarantined`），否则英文环境撤销入口静默消失。



**重新盘点的结论（r909）**：392 处按性质分五类，**其中 303 处（77%）根本不该进 resources**。

| 类 | 处数 | 是什么 | 处理 |
|---|---|---|---|
| **D 不该迁** | **198** | `contains`/`startsWith` 匹配的判据、NAS 服务端路径 | **保持原样**，迁了静默出错 |
| **E 开发者消息** | **105** | `error()` / `require()` / `Log.w` | 本就不该进资源 |
| **A/B 可迁** | **89** | 真 UI 文案（Composable 或 Toast） | 才是真正的债 |

**所以**：把「392」当待迁量会让每一轮都在为 303 处不存在的债做计划。**建议在审计脚本里加 `docs/i18n-locked.txt` 白名单**，
输出「可迁余量 = 392 − 303 = **89**」。

**D 类里三个定时炸弹**（迁了必出 bug，别碰）：
- `SystemTrashCheck`：`"照片"/"视频"` 同时是**显示文案和分支判据**
- `NasReceiptPolicy`：`startsWith("已撤销")` 决定**回执类型**
- `NasPreferences`：是 **NAS 服务端路径**，不是文案

**r909 当时的分布**（此后迁的迁、锁的锁，见上）：`SettingsRowEnv 117` / `VisionQueryMap 61` /
`CardPlaceResolver 34` / `SystemTrashCheck 20` / `WidgetGuideBottomSheet 14`

**数字口径**：本节正文里的 1027 / 964 / 392 都是 r896–r909 的当时值（当时确实如此，留档不改）；
r921 起实际是 **325 处 / 40 文件**，r929 复核仍为 325 且全部锁定，`migratable=0`。

---

### 🟡 P1-8 i18n 剩余（历史记录，处数已过时）
**r896 一波五路并行，五页归零**，全仓 **1027 → 964 处 / 116 → 111 文件**：
- `TagOrganizeScreen` **14 → 0**（`strings_tag_organize.xml` 14 键）
- `OnboardingScreen` **14 → 0**（`strings_onboarding.xml` 12 键；两处品牌名复用既有 `app_name`，**英文环境读 `Cull`**，与 P2「英文品牌名口径」同源）
- `ReminderSettingsScreen` **12 → 0**（`strings_reminder_settings.xml` 12 键；把 `ReminderSpec` 的 `String` 字段改成 `@StringRes Int`，属同文件内结构改造）
- `VibrationSoundScreen` **11 → 0**（`strings_vibration_sound.xml` 11 键）
- `SettingsScreen` **12 → 0**（`strings_settings_main.xml` 11 键；「取消」复用公共池既有 `common_cancel`，**未改公共池**）
**r896 的验证口径**：五页均做了「HEAD 字面量 × 资源值」多重集比对（归一化插值/占位符后逐条相等，品牌名与 `common_cancel` 两处为复用既有键，已逐条核对）；备机 320dp 上**四页逐像素零差异**（`ImageChops` bbox `None`，裁掉状态栏与手势条；对照组两页 bbox 非空 ⇒ 比对有效）。`OnboardingScreen` 只在首启出现，**未目视**。
**⚠️ r896 后「能直接派的 Composable 页」已清空**：剩下的大块要么是非 Composable（`SettingsRowEnv 117` 搜索别名待拍板 / `NasSyncViewModel 66` / `VisionQueryMap 61` / `CrashLog 40` / `MediaInfo 38` / `NasScanReport 38` / `CardPlaceResolver 34` / `NasIsolationFeedback 22` / `SystemTrashCheck 20` / `DeckMedia 17`），要么是 enum 构造参数文案（`CollectionScreen 42`）或 `MainActivity 46` —— **下一批必须做结构改造，不能再按「一页一 lane 机械替换」派**。

**r895 一波四路并行，四页归零**，全仓 **1116 → 1027 处 / 120 → 116 文件**：
- `AlbumTagManagementScreen` **29 → 0**（`strings_tag_mgmt.xml` 28 键）
- `DeckGalleryGrid` **21 → 0**（`strings_deck_gallery.xml` 20 键；两处「取消」共键）
- `MonthDrilldownPicker` **17 → 0**（`strings_month_picker.xml` 14 键；星期标签拆 7 个独立键，**不用 string-array** —— 数组在 `I18nResourceParityTest` 里只比名字不比内容，等于放弃护栏）
- `CategorizedAlbumsView` **22 → 0**（`strings_albums_view.xml` 19 键）
**r895 新增一条「迁移必带」的验证口径**：Robolectric 测试的 `@Config` 不带 locale ⇒ 默认 **en**，资源一迁，原来靠中文字面量锚定节点的测试就会「找不到节点」（本轮 `GalleryGridUnifiedTest` 的 `NAS 清单` 就是这样红的）。改法**不是**把断言改回字面量，而是 `ApplicationProvider.getApplicationContext().getString(R.string.x)` 取当前 locale 的值当锚点 —— 判据（几何对齐）不变、与语言解耦。

**r894 一波五路（两批）七页归零**，全仓 **1337 → 1116 处 / 127 → 120 文件**：
- 第一批（三路并行）：`AboutScreen` **45 → 0**（`strings_about.xml` 46 键）、`DuplicateListScreen` **42 → 2**（`strings_dup_list.xml` 37 键）、
  `OcrIndexScreen` **31 → 0** + `DisplaySettingsScreen` **28 → 0** + `ThemeModeSheet` **20 → 0**（`strings_ocr_index.xml` 21 键 / `strings_display_settings.xml` 44 键）
- 第二批（两路并行）：`SupportScreen` **19 → 0** + `PrivacyPolicyScreen` **18 → 0**（`strings_support.xml` 42 键）、`DisclaimerScreen` **19 → 0**（`strings_disclaimer.xml` 12 键）
- `DuplicateListScreen` 剩 2 条是同一行的 `"本机"`（`bucketDisplayName?.ifBlank { "本机" } ?: "本机"`，兼作显示与判据口径），未迁。
- 全仓新增 6 个中英成对资源文件（12 个 XML）、共 202 键；**零死键**（逐个 grep `R.string.` 核对过）。
**r893 一页一轮三页并行**，全仓 **1629 → 1337 处 / 129 → 127 文件**（r892 三大块本轮全开）：
- `NasSyncScreen` 191 → 12（`strings_nas_sync.xml` 156 键，中英成对）
- `SettingsRowEnv` 155 → 117（`strings_settings_env.xml` 34 键）
- `NasDuplicateGroupsScreen` 75 → 0（`strings_nas_dup.xml` 60 键，基线行删除）

**r892 一页一轮三页并行**，全仓 **1781 → 1629 处 / 130 → 129 文件**（三页直接归零，基线行被删）：
- `TutorialScreen` 54 → 0（`strings_tutorial.xml` 54 键，中英成对）
- `PersonalizationScreen` 41 → 0（`strings_personalization.xml` 39 键；有 2 条复用了已有 `settings_row_*` 通用标签）
- `StatisticsScreen` 58 → 1（`strings_statistics.xml` 56 键；剩的 1 条是 `error("openOutputStream 返回 null")` 开发者消息，本就不该进资源；
  **键前缀实际用了 `stats_`，与 `I18N-PLAN.md` §1 的「全称前缀」口径不一致**，是文档与实现的偏差，不改代码只记档）

`AlbumViewScreen`/`PhotoSearchScreen`/`CollectionPages`/`AlbumCleanupScopePage`/`WidgetGuideBottomSheet` 已完成。
剩下 **964 处 / 111 文件**，最大几块是 `SettingsRowEnv 117`（搜索别名，待拍板）/ `NasSyncViewModel 66` / `VisionQueryMap 61` / `MainActivity 46` / `CollectionScreen 42` / `CrashLog 40` / `MediaInfo 38` / `NasScanReport 38` / `CardPlaceResolver 34`。
**r895 摸清了两类「看起来好迁、其实不是机械替换」的**（下轮别直接派）：
- `NasIsolationFeedback`（22）：`object` 里全是 `const val`，没有 `Context`，迁资源要改成函数或 `@StringRes` + 调用点传参 ⇒ **结构改造**。
- `MediaInfo`（38）/ `CardPlaceResolver`（34）：非 Composable 的数据/标签层，同理。
- 能直接派的是 **Composable 页面/组件**（有 `stringResource` 可直接用）：`TagOrganizeScreen 14`、`OnboardingScreen 14`、`ReminderSettingsScreen 12`、`SettingsScreen 12`、`VibrationSoundScreen 11`。
  已核过是**非 Composable** 的：`SystemTrashCheck 20`、`DeckMedia 17`、`GalleryGrouping 14`、`CardPlaceResolver 34`、`MediaInfo 38`、`NasScanReport 38`、`CrashLog 40`。
**r893 暴露的「迁不动」三类**（下轮开工前先认领，别重复踩）：
1. **搜索别名**（`SettingsRowEnv` 剩下的 117 处几乎全是）：`contains` 匹配用户输入的关键词，迁成资源后匹配目标变了 ⇒ 属**产品口径**，已进「待拍板」。
2. **非 Composable 的文案**：`Toast`/`Snackbar`（有 `context` 可用 `context.getString`，可迁）、`suspend` 函数里的说明文字（要往上传 `Context`，属结构改造）—— `NasSyncScreen` 剩的 12 处是这两类。
3. **静态护栏里的字面量断言**：r893 撞了 3 个测试（`NasDeckAlignmentTest` 3 条、`BatchProgressReminderTest` 1 条），改法是把断言从「中文字面量」换成「资源键」或「读新建资源文件」，**不许改断言语义**。

**每开一个新文件前先 `grep -rn 'startsWith("已'` 查判据耦合**（见 `I18N-PLAN.md` §10）。
`CollectionScreen` 那 42 条里有 enum 构造参数里的文案（`label: String` → `@StringRes labelRes`），是结构改造不是机械替换。

---

## ✅ r909 修掉的（留档）

| 项 | 内容 |
|---|---|
| **小组件指引是死路** | 指引文案让用户「搜索或滚动找到『Tabula』」，但小组件在 manifest 里 `android:label="@string/widget_name"` = **「两清 待整理」/「Cull — To Sort」** ⇒ **中英文用户按指引都搜不到**。已把 8 条文案改成 `%1$s` + 调用点传 `R.string.widget_name`，以后改名也不会再漂。 |
| **品牌名混用比想象的严重** | 不只是 `Cull` vs `两清`——实际是**三个名字并存**：`Cull 22 处 / Tabula 16 处 / LiangQing 2 处`，中文侧还有 **13 处 Tabula**。用户搜索、应用商店、桌面图标三个地方读到的可能都不一样。**上架前必须收敛**。 |

---

## ✅ 已修（r909 Step 0 发现的两条三写不同步）

> ⚠️ **这两条在 r910（`c43efbb4`，16:24）就已经修好了，但本节一直挂着「🔴 待修」没销项**，
> 导致 r916 照文档派了一次活、白查一轮。**教训：派活前先 `git log --grep` 核一遍，别只信 TODO。**

| # | 问题 | 修在哪 | 状态 |
|---|---|---|---|
| 1 | `quarantineNasDirect` 三写不同步（不碰 `proposed` ⇒ 隔离完 NAS 独有清单里它还在） | r910 `c43efbb4` | ✅ |
| 2 | `applyPartialClean` 只摘 `proposed`，`stickyBacklog` 没同步（⇒ 四瓦片计数停在实际之前） | r910 `c43efbb4` | ✅ |

**r916 追加（不是修 bug，是把修法收口）**：原来的修法是「两个写点各自手写 3 份赋值」，测试只能做源码字面量断言
（`NasQuarantineCarrierSyncTest` 原来就是纯结构断言，改了实现就红、改错了却不一定红）。

收敛成**唯一写口**：
- `NasCarrierTriple`（`NasSyncViewModel.kt:1743` 起）：纯函数核，`backlog` getter 与 `currentBacklog` **同一读法**，`withoutNasKeys(keys)` 一次摘三份
- `currentBacklog` 改成 `NasCarrierTriple(proposed, state, stickyBacklog).backlog` ⇒ **测试断言的 `.backlog` 就是界面读的那一份**，不再是平行实现
- `pruneNasCarriers(keys)`（1179 起）：三份写回一次落
- 两个写点（`applyPartialClean` / `quarantineNasDirect` 成功分支）各改成一行调用

测试从「源码字面量」升级成「**整份 `BacklogReport` 相等**」：漏摘 proposed ⇒ 断言红；漏 sticky ⇒ 断言红。
**注意**：`cleanBacklog` 成功后只摘 `proposed` 是**有意**的（state 是 `BacklogCleaned` 无 backlog 字段，
sticky 由 `markSynced()` 从 proposed 同步），**不是第三条漏网**。

---

### ✅ P1-9 图库列表不随媒体库变化刷新 —— r925 已修（真机验证）

**r925 修法**：新增 `data/repository/MediaLibraryStamp.kt` ——
`MAX(_id)` 的 `LIMIT 1` 轻查询（走索引、毫秒级）作为「媒体代数」，`MediaLibraryRefresh.shouldReload` 纯函数判断；
`MainActivity` 的 ON_RESUME（非首次）在池子非空时也对比代数，变了才 `resumeReloadTick++`；
加载**开始前**先读代数、**成功后**落账 ⇒ 加载期间又新增的，下次 resume 还会再刷（幂等）。
护栏 `MediaLibraryRefreshTest` 5 条（首次不刷 / 相等不刷 / 变大要刷 / 读失败保持旧值 / 接线锚点）。

**验证（S10e / Android 12，0.62.50）**：App 停在图库 → 推 `P1NINE PROBE 925` → 按 HOME → 回 App（**不重启**）：
Camera 相册首格就是这张、相册页显示「8 张照片 · 3 个视频」；搜索 `P1NINE` 命中 1 张。

**已知边界**：只看新增（`MAX(_id)`）。在系统相册里**删除**照片不会改变最大值，回到 App 可能还留着已删的那几张
（下拉刷新/重启可恢复）。删除要另找信号，不做进这里是为了保住「零成本」。

**✅ 残留观察已在 r934 修掉（模拟器验证）**：图库瓦片「N 张」停在旧值，而相册页是实时数（例：瓦片 10、相册页 8 照片 + 3 视频 = 11）。
**根因不在计数算法**：`CategorizedAlbumsView` 的 `DraggableAlbumsGridInternal` 把入参相册抄进本地 `orderedAlbums`，
同步 key 只取「id 集合」⇒ 增删相册才同步，`imageCount` / 封面 / 名字变化一律不同步（软删、回前台新增照片都命中）。
**修法**：`LaunchedEffect(albums)` 用整份列表做 key，内容一变就把最新 `Album` 覆盖进本地副本（顺序仍以外部为准）。
**验证（模拟器 tdashcam_phone）**：造 `DCIM/lqcount` = 2 照片 + 3 视频，瓦片 5 / 相册页「2 photos · 3 videos」；
会话内软删一个视频 ⇒ 旧包瓦片仍 5、新包立即 4；删到 0 时瓦片当场消失；新增一张照片后两处同为 1。探针已清理。

**r935 复查（这段的收尾）**：`LaunchedEffect(albums)` 那条让计数跟上了，但整份 `Album` 抄进本地副本有两个副作用 ——
① 拖动中一次外部刷新会连顺序一起覆盖；② 松手时按 dragStart 记下的旧下标 `removeAt`，列表在拖动中变短会搬错相册、
甚至越界崩掉。改成**本地只存 id 顺序**（`localOrder: ImmutableList<String>?`，内容永远取外部 `albums`）+ 落点按 id 搬
（`albumOrderAfterDrop`，越界夹紧；`AlbumDropReorderTest` 8 条钉住「往后搬 / 搬回首位 / 落在自己身上 / 相册已被删 /
越界 / 单张相册」）；外部顺序追上本地顺序后自动丢掉覆盖，之后仍以 AlbumManager 为唯一事实来源。

**r935 手势实测（模拟器换四种注入）**：`input draganddrop` / 分次 `input motionevent` / `sendevent` / 直写 `/dev/input/event2`
都合不出「按住 → 拖 → 松」（原因逐条记在 `docs/HANDOFF.md` 的 `## r935` §4.1：要么框架自 cancel，要么撞上 600ms 多选定时器，
要么内核拒收整串事件）。落点行为另用**临时调试入口**（走 `onDragEnd` 同一段代码）验过：顺序当场变 →
`external caught up` 交还外部 → 下拉刷新 / 回前台 / 冷启动均不回弹；探针验完已删，`git diff` 为空。**真手指排序仍待真机。**

**现象**：App 运行中/后台时新增的照片，**回图库看不到**，要杀进程重开（或显式刷新）才出现；
搜索也搜不到（索引有了，但搜索排序用的 `images` 是旧列表）。

**根因（已定位）**：`MainActivity` 的 `allImages` 只在三条路上重载 —— ①权限变化 ②显式刷新（`resumeReloadTick++`）
③**ON_RESUME 且 `allImages.isEmpty()`**。MediaStore 的 `ContentObserver` 全仓只有 `LocalIndexRunner` 注册过一个，
它只负责唤醒索引循环（r924 后还会换索引池），**从不通知 UI 重载**。

**建议修法（未拍板）**：ON_RESUME 时用一条轻查询对比「媒体代数」——
`SELECT MAX(_id) FROM images`（毫秒级），与上次记录不同就 `resumeReloadTick++`。
比注册 ContentObserver 便宜、也不会在用户整理中途因为别处写图而重排牌堆。
若要做前台实时刷新，再叠一个 2s 防抖的 observer。

**不修的代价**：用户拍完照回 App 找不到照片，会以为丢图；搜索新图永远搜不到（直到重开）。

**为什么没顺手改**：它会动 `MainActivity` 的整体加载时机（牌堆/图集刷新都挂在 `resumeReloadTick` 上），
需要单独拍板「回到前台就整表重载」这个代价能不能接受。

### ✅ P1-10 回收站「还原」后牌堆计数不重算 —— r939 已修（**真机未验**）

**现象（r938 真机首次撞到）**：牌堆 5 张 → 上滑删除一张（回收站 8→9）→ 回收站里「还原」→ 回收站回 8 项、
文件也在原路径，但**同一会话里牌堆仍显示 4 张**，杀进程冷启动才回 5。

**根因（两层）**：
1. 「N 张待整理」只读会话批次：`DeckContent.kt:86` `DeckProgress.remaining(images.size, currentIndex)`，`images` = `local.currentBatch`；
   批次只在**初始为空**时生成（`DeckScreen.kt:793`），建好后 `needsInitialBatch=false`，只有换轮次 / 换范围 / 再来一组才重建。
2. 还原路径够不到它：`MainActivity.restoreSoftDeleted`（`:994`）只复原 `deletedImages` / `allImages` / `imagesForSorting`；
   而回收站页打开时牌堆只是 `PredictiveBackContainer` 的**背景层、仍在组合里**（状态不丢）⇒ 回到牌堆仍是旧批次。

**这确实是缺陷，不是设计**：r844 注释写明「还原 = 回到还没整理过的状态，否则用户在牌堆里再也看不到它」，
牌堆自己的会话内「撤销」也会把卡插回批次；缺的只是跨屏这一条。

**r939 修法（3 文件，无新全局事件总线）**：
- `DeckArgs.kt`：新增 `data class DeckRestorePush(seq, images)`，挂到 `DeckFeatureArgs.restorePush`
  （**不新增 `DeckScreen` 形参**，避开 ART 255 寄存器红线）。`seq` 必须有：同一张删了又还时内容相等，
  只按 list 做 key 的 `LaunchedEffect` 不会重跑。
- `MainActivity.kt`：`restoreSoftDeleted` 里 `stillThere` 非空时推一次（`seq+1`，`deletedAt` 清 0）。
- `DeckScreen.kt`：新 `LaunchedEffect(restorePush)` —— 跳过图集专清；批次为空或非 `BROWSING` 时不动
  （「再来一组」会从已更新的池子里取）；只把批次里没有的补到末尾（**幂等**，兼容「还原后立刻撤销」已插过的路径）；
  **不重扫 MediaStore、不重新取批次**。

**没验的**：真机行为（出包后验）、「还原后立刻点撤销」（不应变 6）、批次已走完（完成页）时还原（按设计不动）。

### ✅ P1-14 牌堆「本次整理」小结不随还原/撤销回刷 —— r943 已修

**现象（r939 真机 + r941 模拟器）**：删一张 → 回收站还原 → 回牌堆计数已对（r939），但走到完成页仍显示
「1 张删除 · 已移入回收站 XX」。牌堆内「撤销」也有同族漏记：只减张数、**不减字节数** ⇒ 完成页会
「0 张删除」却仍显示「已移入回收站 X KB」。

**口径依据**：r844「还原 = 回到还没整理过的状态」+ 牌堆撤销本来就 `markedCount - 1` ⇒ 小结只该记「真的在回收站里」的。

**修法**：
- 新增纯函数 `ui/screens/DeckSessionSummary.kt`：`afterRestore(count, bytes, deletedKeys, restored)` 取
  `deletedKeys ∩ restored.keys` 求交集，减 count/bytes（夹 ≥0），并把命中 key 从集合移除 ⇒ 重放幂等；
- `DeckLocalState` 新增 `recycledKeys: Set<String>`（只存 key，O(1) 记账，不重扫/不重算），
  上滑删除时加 key、牌堆撤销时减 key、**12 处开新批/换批的清零点同步清空**；
- `DeckScreen` 的 `LaunchedEffect(restorePush)` 先回写三值再补牌（补牌逻辑与 r939 一致）；
- 撤销分支补上 `markedBytes -= image.size`（原来只有 `markedCount - 1`）。
- 护栏 `DeckSessionSummaryTest` 8 条（正例 / 上一次会话删的不误减 / 重放幂等 / 部分交集 / 夹 0 / 空交集 / 两条接线不变量）。

**不会误减的四种情形**：上一次会话删的（key 不在集合）、同一次 push 重放（交集为空）、跨批（清零）、图集专清模式（仍旧 return）。

### ✅ P1-15 NAS 牌堆卡元数据行大字号被省略 —— r943 已修（与 P1-13 同病）

本地卡 r942 已修，NAS 卡 `NasDeckCard.kt:221` 仍是 `LqFont.Body` 单行。约束链与本机卡完全一致
（容器 24dp×2 → 0.85 宽比 → 认字内 14dp×2），320dp 下可用文本宽 203.2dp，而 `2026-11-25 21:03`
按 15sp×2.0 约需 202dp ⇒ 卡边界被省略成 `2026-11-25 2…`。
修法：与 `ImageCard.kt` **逐字符相同**的 `(Body / fontScale).coerceIn(Micro, Body)`；1.0 档夹回 15sp（逐位不变）。
第二行（`文件名 · 大小`）本来就是 `Micro`（下限），套同一公式输出不变，**不改**。

### ✅ P1-11 在「图里的文字」浮层上滑动会误删照片 —— r940 已修（真机验）

**现象（用户真机报障）**：照片大图里长按弹出「图里的文字」，在文字上滑动/上下拖，手势穿透到底层，
**照片被上滑删掉**。

**根因**：`OcrTextSheet` 只是画在照片上的普通 `Column`（`ViewerViewChrome.kt`），零消费；而查看器的
上滑删除 / 下滑归类注册在根部且走 `PointerEventPass.Initial`（祖先先跑），逐帧累计位移过半阈值就处置。
同病灶 r480 已给「详情抽屉」修过一次，OCR 浮层是 r870 才加的，没接上那条闸门。

**修法**：① 把闸门抽成纯函数 `ViewerSwipePolicy.verticalGestureEnabled(...)`（ready / zoom / 是否飞出 /
是否有浮层 / 有没有处置动作），overlay 传 `overlaySheetOpen = infoExpanded || showOcrSheet`；
② `OcrTextSheet` 根节点自己消费指针（`pointerInput` + `awaitEachGesture`，放在 `padding` 之前让命中区含留白）。
**阈值、位移、飞出语义与手势手感一行未动。**
护栏：`ViewerSwipePolicyTest` 新增 1 条（sheetOpen ⇒ false + 四条前置条件各钉一遍）。

**残余风险**：浮层展开时两指**捏合缩放**仍可能作用到下层照片（`SwipeableImagePage` 的缩放分支
`requireUnconsumed=false`、不查 consumed），不破坏数据，本轮未改。

**r947 补充（触发时机）**：浮层原来是在**按下 80ms** 就弹的（`SwipeableImagePage` 的按压计时器），
导致 ① 轻点也会误弹；② 浮层在**手势进行中**进树 ⇒ 当次手势的 hit path 里没有它，
`OcrTextSheet` 的消费与 `verticalScroll` 都收不到 down ⇒ 「第一次下滑划不动，第二次才行」。
现在长按只武装标志，`onPress` 在 `tryAwaitRelease()` 之后才开浮层（入场动画 180ms tween），
长按优先级仍是 实况 > HDR > 看文字。护栏 `ViewerOcrTriggerTest` 3 条（钉 `LaunchedEffect` 里不许出现
`onRequestOcr`、`onPress` 先抬手后开、`onLongPress` 只武装不 invoke）。

**r948 更正（r947 那条根因只说对了一半）**：用户在 759 上复测仍报「第一次下滑划不动」。
用 Robolectric 把浮层单独渲染后实测：**浮层落位之后第一次上滑就能滚（scroll 0 → 2227）** ——
所以「hit path 缺失」只解释了「刚弹出那一瞬」，不是常态。

真正的常态原因是**手指还在照片上**：浮层只占屏幕下部（正文最高 320dp + 头），长按点在照片中部，
抬手后手指基本停在原处；而浮层打开期间照片区的处置手势是关的（r940 防误删）⇒
那一次滑动**没有任何消费者**，就是"划不动"；等手指挪到卡片上才"第二次才行"。

修法（r948，查看器侧）：浮层打开时在照片区加一层转发层（在顶栏/动作胶囊之下、浮层之上）——
点一下 = 收起浮层；上下拖 = 转发给文字的 `ScrollState`；在顶部继续下拖过 96dp = 收起。
浮层自己再加一条「到顶下拖 96dp 收起」（Initial pass 只观察不消费，正文滚动不受影响）。
代价：浮层打开期间左右翻页暂停（避免阅读中误翻），收起即恢复。

**r950 更正（第三次复发的真因：卡片头部是死区）**：用户澄清 760 是**手动装过**的，所以 r949 的"装的是旧包"判断不成立。
用 Robolectric 做定点实验：在**标题行**（「图里的文字」/「收起」那一行，加上 12dp 上内边距 ≈ 60dp）上滑，
滚动位移 **0**；把修复临时撤掉也还是 0 —— 这一段既不是滚动区、也没有点击/拖动消费者，是纯粹的**死区**。
卡片弹出后手指最自然落点就在卡片上缘附近（标题一带），于是"第一次划不动，滑几次落到正文才行"。

修法两条：① `OcrTextSheet` 根节点把**未被消费**的垂直位移补进 `scrollState`（正文 `verticalScroll` 是更深节点、
同一轮 Main pass 先跑先消费，所以不会翻倍）⇒ 整张卡片任何位置都能拖；② 「到顶再下拖收起」门槛 96dp → **32dp**
（顶部下拖一小段也有反应，不再"什么都没发生"）。护栏 `OcrSheetGestureTest` 4 条（含标题行上滑 / 标题行下拖收起），
并做过负向验证（撤掉兜底后「标题行上滑」实测位移 0、用例转红）。

### ✅ 整理范围-时间：筛选的时间/类型不联动年份条 —— r947 已修

**现象（用户报）**：整理范围 → 时间 → 点「筛选」里的时间预设或类型，下面的**年份条纹丝不动**。

**根因**：年份条的数据源只有「已勾选图集」一维 —— `AlbumCleanupScopePage` 里
`remember(selectedAlbumIds, albums, allImages)`，点筛选 chip 时三个 key 都没变；
`MonthDrilldownPicker` 的签名里也根本没有筛选这一维。

**修法**：新增纯函数 `CleanupScopeFilter.applyForPicker`（类型 + 绝对时间预设生效，
**绝不套已选段 RANGE/periods** —— 已选段是选择结果，参与过滤会让"第二段永远加不上"），
年份池改 `produceState` + `Dispatchers.Default` 重算；年份条本身改成
`MonthDrillYears.of(agg.keys, periods.map { year })`，把已选段所在年份并进来，
避免类型切换后「选中标记凭空消失」。护栏 `CleanupScopeFilterTest` 5 条 + `MonthDrillYearsTest` 4 条。

**已知副作用（可接受）**：选「今天/往年今日/随机一天」后可选月份只剩那一天所在的月；
一旦点选某个月，`time` 变 RANGE、池恢复全量（时间预设与已选段本就是互斥的）。

### ✅ 整理范围-时间：类型选「视频」后月格/日格空白 —— r948 已修

**现象（用户报）**：整理范围 → 时间 → 筛选「视频」→ 展开年份条，有视频的月份**一片空白**、没有缩略图。

**根因**：`MonthDrillAgg` 只把**非视频**的 URI 当封面（r204 的教训：视频 URI 过不了 `BitmapFactory`，
Coil 也解不了视频）。所以「类型=视频」时每个桶的 `cover` 恒为 null，月格/日格只在 `cover != null` 时画图 ⇒ 全空。

**修法**：聚合里额外记一个 `videoCover`（该桶第一条视频），渲染改用 `DrillCover`：
静态图仍走 Coil；没有静态图但有视频时走 `VideoPoster`（MediaMetadataRetriever 首帧 + LRU 缓存，
与牌堆卡/图集卡同一个取帧工具）。混合桶仍优先静态图。护栏 `MonthDrillAggTest` +3 条
（纯视频月给 videoCover / 纯视频日给 videoCover / 混合桶静态封面优先且两样都记）。

### ✅ 搜索查看器顶部「命中片段」白卡 —— r947 移除（用户报「遮挡图片、和长按的图里文字冲突」）

**现象**：图库搜索 → 点开命中照片 → 顶部一张白色卡片常显（`TopCenter` + 56dp），盖上照片上部；
同一份 OCR 文字还能通过长按在底部浮层看 —— 两套入口、互相打架。

**根因**：r690 的「命中片段条」在 `PhotoSearchScreen` 里**无条件渲染**（`if 命中就画`，没有状态、
没有关闭入口），而查看器本身早就有长按 → `OcrTextSheet` 的同一份文字。

**处理**：整块删掉（连同只为它服务的 `ocrTextByKey` 批量查询、`PhotoSearchRanking.highlightFragment`
与 DAO/仓库的 `textsFor`）。要「为什么命中」就走长按浮层。护栏 `SearchViewerOcrCardTest` 2 条
（钉 `PhotoSearchScreen` 不再出现 `highlightFragment` / `ocrTextByKey` / `Alignment.TopCenter`，
且仍复用统一查看器）。
**别再往查看器顶层加常显卡片** —— 那个位置留给照片本身。

### ✅ P1-12 关于页「简介 ↔ 隐私与联网」两张卡片贴在一起 —— r940 已修

`AboutScreen.kt` 两张 `Card` 之间缺 `Spacer`：`LqDocPage` 本身不带 `verticalArrangement`，卡距全靠手写；
r715/r716 把「简介 + 衍生署名」合并成一张卡时把这里原有的 `Spacer(16.dp)` 一并删掉了
（`git show 5126404e` 可见删行）。已按同文件其余卡距统一值补回 16dp。

### ✅ P1-13 牌堆完成页：按钮图标不统一 / 字节文案压标题 / 回到图库后胶囊消失 —— r940 已修

- **图标**：「查看标记」原有 20dp Outlined 图标，「再来一组」「回到图库」没有；现在三枚统一
  「20dp / Outlined 族 / `LqButton` 自带 8dp 间距」（Autorenew / Visibility / PhotoLibrary），
  并给三枚开 `flexibleHeight`（英文 + 1.5 字号在 320dp 不裁字）。
- **字节文案**：原来那行是统计卡 `Box` 的第二个子项，而 `Box` 默认 `TopStart` ⇒ **一直叠在「本次整理」标题上**。
  现在移到卡片正下方、居中一行注释（12dp 贴卡、32dp 离按钮），卡内仍是「标题 + 两列数字」。
- **胶囊消失**：切换器 `visible` 里写了「完成页就收起」（r676），而「回到图库」只把 `isAlbumMode=true`、
  `deckState` 仍是 `COMPLETED` ⇒ 图库页也跟着没了。改成 `p.isAlbumMode || deckState != COMPLETED`：
  收起只在**卡片模式**的完成页成立，图集模式无条件显示。
- **r941 追加（用户拍板「胶囊要一直在」）**：完成页也不再收起 —— 直接删掉 `deckState` 那一条，
  `BatchCompletionScreen` 内容改为「够高居中、不够可滚动」并给胶囊留 `deckToggleClearance()` 的底部空隙。

### ✅ P1-17 输入框审计与收口 —— r958（21 处 → 两种组件 + 三处保留）

**为什么先审计**：台账里原本只写了「`TextField` 12 + `OutlinedTextField` 8，待审计」。一刀切合并的诱惑很大，
但输入框的"语义"全写在边框里 —— 同一个 `OutlinedTextField` 能是表单字段，也能是搜索行。

**审计结论（四种语义，只合两种）**：

| 语义 | 处数 | 结论 |
|---|---|---|
| 清单页搜索行（放大镜 18dp + 8dp + 单行框） | 2（`AlbumTopBarArea.AlbumSearchRow` + `CollectionScreen` 内联） | 字都抄过 ⇒ **合并为 `components/LqSearchRow`** |
| 表单字段（浮动标签 + 单行 + 全宽 + 统一配色） | 6（`NasSyncScreen.ConnectionFields`） | 四件套逐处手写 ⇒ **合并为 `components/LqFormField`** |
| 搜索页顶栏胶囊（38dp + `ImeAction.Search` + 清除键） | 1（`PhotoSearchScreen`） | 独立设计，保留 |
| 设置页灰底搜索框（`fillStrong` + 1dp 描边） | 1（`SettingsScreen`） | r596 为解决「浅色看不见」专门改的，保留 |
| 相册命名弹窗居中输入（垫在玻璃标签预览下） | 1（`AlbumDialogs`） | 那一处的设计决定，保留 |

**验收**：Robolectric 同尺寸并排出图 + `PIL ImageChops.difference` ⇒ 行/字段两组均 `bbox = None`（零像素差异，
r958 当晚设备锁屏拿不到真机同状态截图，用这条替代）；护栏 `InputFieldOnlyTest` 4 条，负向验证过
（故意加一处 `OutlinedTextField` 立刻红）。

### ✅ P1-18 架构搭积木第二块：图集会话态 → `ui/state/AlbumSessionController` —— r959

把 `TabulaApp` 里 5 个裸露的 `var`（`selectedAlbumId` / `isAlbumMode` / `albumCleanupInfos` /
`isAlbumCleanupMode` / `selectedCleanupAlbum`）与局部函数 `refreshAlbumCleanupInfos()` 搬进 `@Stable` holder，
形态照 `FeatureScanController`：状态 `private set`、写入只走具名方法、`remember` 不用 ViewModel。
行为逐字未改（`refreshCleanupInfos(albums)` 仍按列表顺序问引擎，不排序/不去重/不清缓存）。
护栏 `AlbumSessionControllerTest` 4 条。门禁 **1740 / 0 / 8** + detekt 0 + lint 0/225；出货 770。
**未目视**（当时无设备）：复验三条在图库（开图集 / 剩 N 组 / ModeToggle 来回切）写在 `docs/HANDOFF.md` `## r959` §五。

**下一步同族**：媒体池域（`allImages` / `imagesForSorting` / 权限计数 / 重载代数 → `MediaPoolController`），
**开工前先给用户做选择题**；`albums` 刻意不搬（是 `AlbumManager.albums` 的镜像，搬进来首帧会晚一拍）。

### ✅ P1-19 架构搭积木第三块：媒体池态 → `ui/state/MediaPoolController` —— r960

把这一域 **20 多处裸露赋值**收成具名方法：池子 / 待整理池 / 回收站记账 / 系统桶 / 三个标志位
（`isLoading` / `videosLoading` / `albumReloadInFlight`），外加原先 75 行加载 `LaunchedEffect` 整段搬进
`suspend fun load(...)`。形态照 `FeatureScanController`：只持 `applicationContext`、状态 `private set`；
`albumManager` / `recycleBinManager` 由 `load()` 每次传参，不存成字段。
`MainActivity` 2652 → **2584 行**，新增 250 行的 holder。
刻意没搬：**触发键**（权限 / resume / `featurePoolVersion` / `recommendModeRefreshKey`，跨域接线）、
删除动作本身（`deleteImages` / `commitTrashDelete` 仍在外，留给「媒体操作」域）。
护栏 `MediaPoolControllerTest` 8 条；`MediaLibraryRefreshTest` 的源码护栏改成钉行为。
门禁 **1748 / 0 / 8** + detekt 0 + lint 0/227（多出的 2 条不在改动文件上）；出货 771。
**未目视**（无设备）：复验四条（删一张 / 还原 / 拍完照回前台 / 下拉刷新圈）写在 `docs/HANDOFF.md` `## r960` §五。

### ✅ P1-23 P1-16 批次 3：设置族最后 31 处字面量清零 → r965（基线 315→284）

用户拍板两件事：**删死代码** `SettingsSliderItem`（76 行、零调用）、**插画灰用同值常量**。
做法（全部**同值替换**，所以不该有像素变化）：
- `LqShapes` 新增 4 档：`badge`=6dp / `inset`=8dp / `frame`=16dp / `group`=20dp（+ `LqRadius` 四个 getter）；
- 新增 `LqPreviewStack.Back1`=#D0D0D0 / `Back2`=#E0E0E0（示意图形，深浅同值）；
- 新增 `TabulaColors.LiquidGlass.TextSecondaryDark`=#D0D0D0；
- `SettingsComponents` 10→0、`PersonalizationScreen` 20→0、`SettingsScreen` 1→0。
验收：三张既有 golden（设置浅色 / 个性化浅色 / 个性化深色）改前/改后 `PIL bbox None`、`max delta 0`（1233×2673）。
新增 `settingsDarkGolden`（`r965_settings_dark.png`）+ `LqShapeTokenTest` 4 条。
⚠️ 深色 golden 必须同时 `LocalDesignSpec provides ClassicDesign.Dark`，只翻 `LocalIsDarkTheme` 会渲出白卡白字的假深色。
门禁 **1755 / 0 / 8** + detekt 0 + lint 0/225；基线 315 → **284**；出货 775。
已装模拟器（Android 16）浅/暗两档目视 6 屏（设置首屏 / 显示设置 / 个性化 1–3 页），圆角与插画灰没走样；**真机未验**。

### ✅ P1-23 续：`LqShapes` 9 个零调用 `xxxShape()` 收口 + `badge`/`inset` 注释校准 → r966

上一轮复查发现：r965 新加的 4 个 `xxxShape()`（`badgeShape`/`insetShape`/`frameShape`/`groupShape`）与更早的 5 个
（`chipShape`/`tileShape`/`pillShape`/`sheetShape`/`fieldShape`）**全仓 0 调用** —— 页面一律写 `RoundedCornerShape(LqRadius.Xxx)`。
本轮全删（`LqShapes` 由 `) { … }` 退回纯数据类），需要 Shape 时用 `LqRadius.shape(…)` 或直接包一层。
同轮修注释：`badge`(6dp) 实际还用于预览小卡里的小缩略图（个性化页 40×55 堆叠卡、30×55 / 45×35 示意卡），
`inset`(8dp) 还用于预览里的照片卡（50×67 固定比例卡），两处注释原先只写「徽标」「图标底/气泡」。
验收：门禁 **1755 / 0 / 8** + detekt 0 + lint 0/225（与 r965 完全一致，说明没有测试依赖这些方法）；基线仍 **284**；出货 776。
**零像素变化**（删的是零调用代码、改的是注释），所以本轮**没重跑 golden、没装设备目视**。

### ✅ P1-22 个性化页预览小卡暗色白底白字 → r964（用户报障，底色按角色取 `cardElevated`）

现象：个性化首屏（Top Bar Display）两个预览小卡暗色下**白底白字**，字看不见。
根因：`TopBarPreviewBox` 内层小卡写死 `.background(Color.White)`，文字走 `iOS18TextPrimary`（暗色 = 纯白）。
改法：新增 `iOS18PreviewCard` = `LqColor.cardElevated(dark)`（浅色 `#FFFFFF` 逐位相同 / 深色 `#2C2C2E`）。
为什么不用 `card`：外层已经是 `card`（深色 `#1C1C1E`），里面这层要抬升一档才有层次。
验收：浅色 golden 改前/改后 `PIL bbox None`、`max channel delta (0,0)`（1233×2673）；
新增 `personalizationDarkGolden`（`LocalIsDarkTheme provides true`）+ 模拟器暗色档（`cmd uimode night yes`）目视，字清楚。
门禁 **1750 / 0 / 8** + detekt 0 + lint 0/225；基线仍 **315**（`Color.White` 不在口径内）；出货 774。
**没做**：同页第 2/3 页的装饰性白块（无文字、暗色下当「卡片示意」）没动；真机未验。

### ✅ P1-21 P1-16 批次 2：个性化页 11 处描边色令牌化 → r963（浅色像素零变化，暗色有意变暗）

用户拍板「按推荐来」= 只做浅色逐位相同的 11 处：`PersonalizationScreen` 的 `#E5E5EA` ×8 → `LqColor.divider`、
`#D1D1D6` ×3 → `LqColor.fieldBorder`（写成 `iOS18Hairline` / `iOS18Outline` 两个 `@Composable` getter，与文件内既有写法一致）。
本页原先**没有 golden**，先补 `PersonalizationScreenScreenshotTest` 录一张改前基线，改后再录，PIL `bbox None`（1233×2673）。
暗色档**有意变化**（近白描边 → `#38383A` / `#3A3A3C`），模拟器（`emulator-5554`，AVD `tdashcam_phone`）深浅两档目视过，首屏与第 3 页都正常。
门禁 **1749 / 0 / 8** + detekt 0 + lint 0/227；基线 326 → **315**；出货 773。

### ✅ P1-20 P1-16 批次 1 的可做部分：设置族同值字面量 → r961（8 处，像素零变化）

按 P1-16 的「设置族」批次对值，**同角色且同值**的只有 8 处：`SettingsRowEnv` 的 4 处
（靛蓝紫 / 绿 ×2 / 红 → `LqIconTint`）、`SettingsScreen` 的 2 处（→ `LqTheme.color.canvas` / `surface`）、
`DisplaySettingsScreen` 1 处（→ `LqIconTint.Amber`）、`ReminderSettingsScreen` 1 处（→ `LqIconTint.Orange`）。
前三个文件清零，`SettingsScreen` 3 → 1；基线 **334 → 326**（工具收紧，没手改）。
验收：Robolectric 设置页 golden 改动前后各渲一次，`PIL ImageChops.difference(...).getbbox() == None`（1233×2673）。
不在 golden 里的两个屏幕是常量换常量（取值本身相同）；**暗色档没截图对照**。
门禁 **1748 / 0 / 8** + detekt 0 + lint 0/227；出货 772。
**剩下的 42 处需要人拍板**（同角色不同值，换令牌就改暗色观感）—— 清单就在下面 P1-16 里。

### ✅ P1-16 UI 视觉字面量分批清理（r977 结项：461 → 6 处，剩 6 处均为拍板保留）

**现状（r977 结项）**：`LqDesignSpec` 契约层已通（换界面不再改页面），护栏 `VisualLiteralBaselineTest`
锁住增长（只许降不许升，负向验证过）。往下这个护栏的作用只剩「新代码不许新增字面量」。存量 **461 → 6 处 / 5 文件**
（r961 清 8、r963 清 11、r965 清 31、r967 清 50、r968 清 23、r970 清 39、r972 清 30、r974 清 17、r975 清 42、r976 清 40、r977 清 37）。
剩余 **6 处 / 5 文件，全部是用户拍板保留**，不再收：统计 999dp / 3dp、月份下钻 7dp、
`AboutScreen` 18dp、`PhotoSearchScreen` 11dp、`TutorialScreen` 的 `#787880` 演示灰。
**P1-16 到此结项**（往下只剩“新代码不许新增字面量”的护栏意义）。

**r977（用户拍板「全清 39 / 3dp 并新档且 18dp 与 11dp 保留 / 只收 Tutorial 紫一档 / Onboarding 圆点借 fieldBorder」）**：
文档 15、屏幕 15、月份 7、`MainActivity` 3 四组一起清，共 **37 处**。新开 `LqShapes.microTag = 3dp` +
`LqRadius.MicroTag`（`PhotoGridItem` 与 `MediaBrowser` 两个消费者）与 `LqIconTint.PurpleAlt`(#AF52DE，同步 `byHex`）。
保留 6 处：About 18dp、搜索框 11dp、教程 `#787880`、统计 999dp/3dp、下钻 7dp。**全部逐位同值**。
基线 43 → **6 / 5 文件**；`LqSurfaceToneTest` +3 条。
复查后又把 `LqIconTint.LiveYellow` 挪进 `LqViewerTone`（零像素，胶囊底都在那边；`byHex` 同步）。
详见 `docs/HANDOFF.md` `## r977`。

**r976（用户拍板「小构件 26 + 重复清单 14 一起做 / 7 处单消费者色新开 6 个定义 / 重复清单全清 14 / 占位底与手势页渐变一起收」）**：
小构件族 **26 → 0**，重复清单族 **14 → 0**。`LqSurfaceTone` 加 `PlaceholderLight`(#E8E8E8)、`placeholderGradient(dark)`、
`OnBrightFill`(#111111)、`badgeBackdrop(dark)`、`indicatorDotInactive(dark)`、`MutedLabel`(#6C6C70)、
`warmInk(dark)` / `warmInkSecondary(dark)`；`LqIconTint.LiveYellow`(#FFD60A)。**全部逐位同值**；
两条源码钉子改守令牌写法，`LqSurfaceToneTest` +7 条。基线 83 → **43 / 14 文件**。详见 `docs/HANDOFF.md` `## r976`。

**r975（用户拍板「统计全清 23 留两处 / 新建 LqTrendTone + VideoBlue / 物理玻璃 5 色并入 LqGlassBackdrop / 玻璃族全清」）**：
统计族 **25 → 2**（999dp 与 3dp 保留字面量并写现场注释），玻璃族 **19 → 0**。
新建 `ui/theme/LqTrendTone.kt`（涨 `#FF6B6B` / 跌 `#51CF66`，收统计页 12 处）、`LqIconTint.VideoBlue`(#32ADE6)、
`LqSurfaceTone.SwitchTrackOff`(#E9E9EB)、`LqGlassBackdrop` 加 5 个物理玻璃配方色；
`BackdropGlassSurface` 默认圆角 `100dp → CircleShape`（8 个调用点全都显式传 shape，那个默认值不上像素）。
**全部逐位同值，没有有意改像素**；两条源码钉子（`GlassContrastGuardrailTest` / `GlassShapeTokenTest`）改守令牌写法，值与 `LqSurfaceToneTest` 钉住。
基线 125 → **83 / 26 文件**。统计页与玻璃弹层都没有预览/golden，所以本轮**没有 A/B 截图**。详见 `docs/HANDOFF.md` `## r975`。

**r974（用户拍板「7dp 保留 / rangeFill 新增明暗对 / 玻璃 7 色独立对象 / 玻璃开启的 A/B」）**：
月份下钻 10 → 1（`7dp` 日期气泡保留字面量，并 6dp 会改像素），液态玻璃底 8 → 0。
新建 `ui/theme/LqGlassBackdrop.kt`（深/浅各 3 段 + 右下暗部 `Shade`）与 `LqSurfaceTone.rangeFill(dark)`；
`sheetSurfaceColor` 的 `#1C1C1E@0.90` 改用 `LqColor.card(true)`。玻璃开启的临时用例浅/深两档改前改后 PIL `bbox None`
（画面里确实有 `#E6F1FB` / `#123A5E` 两档 rangeFill）。基线 142 → **125 / 34 文件**。详见 `docs/HANDOFF.md` `## r974`。

**r973（用户拍板「并到实色纸面 + 四处一起 + 删三个 GlassSurface 常量」）**：四处
`isLiquidGlass -> GlassSurface` 在玻璃态都不上像素（`SettingsGroup` 换 `GlassGroupCard`、
`GlassBottomSheet` 自铺实底），所以并到 `lqCardColor` 是**零像素**；`GlassSurface/Light/Dark` 零引用已删。
改完的四处：`NasSyncScreen` / `NasHistoryScreen` / `TutorialScreen`（`lqCardColor`）、`SettingsScreen`（`LqTheme.color.surface`）。
详见 `docs/HANDOFF.md` `## r973`。

**r972（用户拍板「先清教程/引导族 + 只加结构档 + 新建 LqBrandTint + 改前 A/B 构件预览」）**：
教程/引导族 5 个文件 **35 处 → 5 处保留字面量**（按拍板保留的 #AF52DE / #787880 / #D1D1D6 圆点 / 四个占位渐变）。
新增 `LqShapes.dialog = 28dp` + `LqRadius.Dialog`（3 个消费者，确认框留待小构件族）
与 `ui/theme/LqBrandTint.kt`（微信绿 / 支付宝蓝）。基线 172 → **142 / 35 文件**。
28 张 golden 改前改后 PIL `bbox None`（含教程页浅/深两张整屏）。详见 `docs/HANDOFF.md` `## r972`。

**r970（用户拍板「29 处已有令牌全清 + 4 个新角色 + 4dp 新档 + 3dp 保留」）**：NAS 族 9 个文件 **40 处 → 3dp 1 处保留**。
新建 `ui/theme/LqSurfaceTone.kt`（`PhotoBackdrop` / `Stroke` / `hairlineStrong()` / `inputBorder()`）+ `LqShapes.thumbnail = 4dp`；
新增 `LqSurfaceToneTest` 5 条断言；`GlassContrastGuardrailTest` 的 `NasActionStyle` 钉子同步改成令牌写法。
21 张 golden 改前改后 PIL `bbox None`（含 2 张新 NAS 浏览预览）。基线 211 → **172**。详见 `docs/HANDOFF.md` `## r970`。
**r971 复查（零像素）**：`NasSyncScreen` / `NasHistoryScreen` 的 `textColor` 三支 `when` 收成 `LqColor.primaryText(isDarkTheme)`；
`LqSurfaceTone` 四个角色**不并回 `LqPalette`**（固定色两条进不了调色板；半明暗两条只是 `hairline` / `border` 的旁支，
**等第二个页面族也要这一对时再并**，判据写进 KDoc）；`LqShapes.thumbnail` = 4dp 这档必要（并 6/8dp 都改像素，
下一个候选是 `StatisticsScreen.kt:1534`）。门禁 1773 / 0 / 8，出货 780。详见 `docs/HANDOFF.md` `## r971`。

**r968（用户拍板「A+B+C 全清 + 固定深色另立一板色」）**：查看器族 4 个文件 **23 处 → 0**
（`MediaInfoSheet` 14、`ViewerViewChrome` 6、`ViewerSwipeHints` 2、`RemoteViewerPage` 1）。
新建 `ui/theme/LqViewerTone.kt`（10 个固定深色值）；
15 张预览 golden 改前改后 PIL `bbox None`。基线 234 → **211**。详见 `docs/HANDOFF.md` `## r968`。
**r969 复查**：撤掉多余的 `LqShapes.dot`（4 处条高都是 4dp，圆角被钳到 2dp = `bar`）、`Sheet`/`Accent` 改取深色档调色板、
`Muted` 改名 `Neutral` —— 都是零像素。
抽屉顶圆角已按推荐档统一：`MediaInfoSheet` 26dp 与 `ViewerViewChrome` 20dp（`Group`）都改走 `LqRadius.Sheet`（24dp）；
这是**有意改像素**，两张 golden 的差异只在两个顶角的弧带（见 `docs/HANDOFF.md` `## r968` 验证段）。

**r967（用户拍板「50 处全清 + 新建图集 golden」）**：图集族 12 个文件 **50 处 → 0**（色 23 + 圆角 27）。
新建 6 个逐位同值令牌：`LqShapes` 的 `card`=16 / `innerBox`=14 / `microChip`=9 / `bar`=2、
`LqPalette` 的 `selectionThumb` / `selectionVeil`、`LqIconTint.AlbumFallback`。
7 张新图集 golden 改前改后 PIL `bbox None`（覆盖 28/50；余 22 在弹层与 VM 重页面，**没截图对照**）。
基线 284 → **234**。详见 `docs/HANDOFF.md` `## r967`。

**r965（用户拍板「删死代码 + 同值常量」）**：设置族 31 处清零 —— `SettingsComponents` 10→0、
`PersonalizationScreen` 20→0、`SettingsScreen` 1→0；新增 `LqShapes` 四档（badge/inset/frame/group）、
`LqPreviewStack` 两色、`LiquidGlass.TextSecondaryDark`，删死代码 `SettingsSliderItem`。详见上面 P1-23。

**r966（复查后收尾）**：`LqShapes` 里 9 个 `xxxShape()` 全仓零调用，已全删；`badge`/`inset` 注释补上预览小卡的真实用途。
基线不变（删的是零调用代码）。详见上面 P1-23 续。

**r961 已做（批次 1 的一半）**：只清「同角色 + **同值**」的 8 处 —— `SettingsRowEnv` 清零
（靛蓝紫/绿/红 → `LqIconTint`）、`DisplaySettingsScreen` / `ReminderSettingsScreen` 清零、
`SettingsScreen` 3 → 1。零像素差异已证（PIL `getbbox() == None`，1233×2673）。

**r964**：`PersonalizationScreen` 预览小卡底 `Color.White` → `cardElevated`（暗色白底白字，用户报障）。
该处本就不是 `Color(0x…)` 字面量，**基线计数不变（315）**；详见上面 P1-22。

**r963 已做（用户拍板「按推荐来」）**：只清能**零像素**清掉的颜色 —— `PersonalizationScreen` 11 处描边
（`#E5E5EA` ×8 → `divider`、`#D1D1D6` ×3 → `fieldBorder`）。浅色逐位相同（新 golden + PIL `bbox None`），
**暗色档有意变暗**（`#38383A` / `#3A3A3C`），已在模拟器深浅两档目视过。基线 326 → **315**。

**设置族 31 处（r963 逐行实数快照）—— r965 已全清**：

| 位置 | 处数 | 构成 | r965 怎么处置 |
|---|---|---|---|
| `PersonalizationScreen` 圆角 | 18 | 16dp ×6 / 8dp ×2 / 6dp ×10 | → `LqRadius.Frame` / `Inset` / `Badge` |
| `SettingsComponents` 圆角 | 8 | 6dp ×1 / 20dp ×1 / 8dp ×6 | → `Badge` / `Group` / `Inset`（其中 2 处随死代码一起删） |
| `PersonalizationScreen` 装饰灰 | 2 | 堆叠卡 `#D0D0D0` / `#E0E0E0` | → `LqPreviewStack.Back1` / `Back2`（同值） |
| `SettingsComponents` 轨道色 | 2 | `if (dark) #2C2C2E else #E0E0E0` | 在死代码 `SettingsSliderItem` 里，**随函数一起删** |
| `SettingsScreen` 玻璃暗字 | 1 | `#D0D0D0` | → `LiquidGlass.TextSecondaryDark`（同值） |

**顺带记下的暗色缺陷（不是本轮引入，已修）**：`PersonalizationScreen` 预览框内小卡 = `Color.White` 底 + `iOS18TextPrimary`（暗色=白）
⇒ 深色下字几乎不可见。 **r964 已改为 `LqColor.cardElevated`**（上面 P1-22）。

**为什么不是"一次清完"**：基线 352 处 = 约 178 处颜色字面量 + 149 处圆角字面量，其中
真正"与别处同角色、该收口"的约 **90 处**；其余是**独特局部设计**（重复清单暖灰 `#2C2C2A/#888780`、
月历区间高亮 `#123A5E/#E6F1FB`、非标圆角 6/8/16/20dp）。
**另有 252 处 `White/Black.copy(alpha)` 是效果叠加，不在基线口径内、也不该 token 化**（会抹平阴影/压暗细节）。

**怎么做**（详见 `docs/ARCHITECTURE-UI.md` §4/§6）：按页面族分批，每批
「编译 + 门禁 + 该页浅/深两档截图逐像素比对」，清完跑 `python tools/lq_visual_baseline.py --write`。

| 批次 | 范围 | 预估 |
|---|---|---|
| 已做 | 圆角等值替换 56 / 图标色 42 / 重复清单 16→4 | −109 |
| 已做（r961） | 设置族同值部分：`SettingsRowEnv` 清零 + `SettingsScreen` 2 + `Display` 1 + `Reminder` 1 | −8 |
| 已做（r963） | 个性化页 11 处描边色：`divider` ×8 + `fieldBorder` ×3（浅色零像素，暗色有意变暗） | −11 |
| 已做（r965） | 设置族其余 31 处：圆角 23 + 插画灰 2 + 玻璃暗字 1 + 死代码 3（含轨道色 2） | −31 |
| 待做 2 | 图集族（CategorizedAlbumsView / AlbumViewScreen / 图库网格） | ~50 |
| 待做 3 | 查看器族（SwipeableImagePage / ViewerViewChrome / MediaInfoSheet） | ~30 |
| 待做 4 | NAS 族（NasSyncScreen / NasHistoryScreen） | ~35 |

**判断口诀**：问「这个值在别处是不是也有同一个角色？」有 → 收口；没有 → 它是这一处的设计决定，留着。

**别做**：为了"清干净"把 258 处效果叠加也 token 化 —— 那是把设计抹平，不是架构优化。

## P2 · 记下来，别现在动

| 项 | 说明 |
|---|---|
| ✅ 320dp + 字号 2.0：完成页折行后三枚按钮不等高 → **r946 已修（Robolectric 几何断言）** | r946 用 `rememberCompletionButtonBand` 取「最长标签宽度 = 共享内容带、带内 2 行实测最大高度 = 三枚共同下限高度」。英文 320dp/2.0 实测（`BatchCompletionActionsGeometryEnglishTest`）：修复前三枚 132 / 132 / 被裁到屏外，修复后**三枚等高 260px**、最长文案确实折两行且文字不被裁；中文 1.0 的 411dp 档仍是 44dp / 内容居中，**逐像素未变**。同档「1 left to sort」距胶囊顶仅 8.6dp 那条是另一件事，仍在下面记着
| 🟡 同类未修的元数据截断（r942/r943 已修本地卡与 NAS 卡首行） | 仍会截断的只剩：`showCardLocation` 打开时该行追加 `· 地名`（默认关；2.0 下只剩约 1.7 个汉字宽度，「日期在最前且完整」优先级正确，**接受省略**）。NAS 卡第二行（文件名·大小）是 `Micro` 下限，2.0 下仍省略 —— 属既定行为 |
| ✅ 字号 2.0 档完成页「必须滚动」→ **r942 已改自适应紧凑版式** | 触发：`fontScale >= 1.75` 或视口 `< 560dp`；压缩 8 项（logo 140→96、标题后 24→12、页面上下 32→20、卡内 24→20 / 16→12、卡后 32→20、按钮间 12→10 ×2、字节行 12→8），合计 ≈112dp，够盖住 320dp/2.0 实测超出的 167px。**1.0 / 1.5 取的全是原值 ⇒ 像素不变**；滚动仍作兜底 |
| ✅ 字号 2.0 档卡片日期被截断 → **r942 已修** | 根因是横向物理宽度不够（320dp 下卡片文本宽 203.2dp，15sp×2.0 的日期串约 202dp，卡在边界）。该行字号改为 `(LqFont.Body / fontScale).coerceIn(Micro, Body)`：2.0 档落到 12sp×2.0≈24dp/em，整行约 148dp，留 25% 余量；1.0 时 `15/1.0=15f` 夹回 15sp，**`TextUnit` 逐位相同 ⇒ 绘制零变化**。⚠️ 同类未修：`showCardLocation` 打开时会接 `· 地名`（默认关）、NAS 卡 `NasDeckCard.kt:213` 同样 `LqFont.Body` 单行 |
| ✅ 完成页现在也常显底部胶囊（r941 用户拍板「一直在」） | 原口径是「卡片模式完成页收起胶囊（r676）」；r941 起**不再按 `deckState` 收起**，完成页内容由 `BatchCompletionScreen` 自己让位（`bottom padding = deckToggleClearance()`，且改成「够高居中、不够可滚动」）。NAS 清理完成页仍是独立版式，继续收起 |
| ✅ 完成页三个按钮的图标「成列」原本依赖标签等长 → **r946 已修（不再是巧合）** | 根因：`LqButton` 是「图标 + 8dp + 文字」整组居中，图标位置由文案宽度决定。r946 给 `LqButton` 加 `contentBandWidth`（固定宽内容带 + 左对齐），完成页三枚共用同一条带（带宽 = 28dp 图标槽 + 最长标签）。英文 411dp/1.0 实测：修复前文字左边缘 505 / 520 / 497px（三条文案不等宽就散），修复后全部 **497px**；中文等长时带宽 == 各自内容宽 ⇒ 仍整组居中，与 r940 观感一致。护栏见 `BatchCompletionActionsGeometryTest`
| ⚠️ **归类后点「撤销」不回滚计数 —— 待复现（疑测量伪影，r944 只读复核）** —— 原 🟡：r939 模拟器两种样式各一次样本。复核结论：计数是派生值 `currentBatch.size - currentIndex`，撤销分支会插回卡片并回退 index（`DeckScreen.kt:1965-1991`），两条路径都必然 +1；r938 真机 1.6s 内点撤销是通的。**下次复现必须 tap 与 `uiautomator dump` 同一条命令、间隔 <1.5s**，别用 `screencap`（陈旧帧会骗人）。 | 点 Undo 后回执消失（说明点中了），但计数不动：摸牌 `12→12`、流转 `14→14`。**现状**：代码里归类撤销会插回卡片并回退 index ⇒ 计数必然 +1（不是产品口径问题）。先按上文方式稳定复现，再决定动不动代码。 |
| 🟡 中途按 HOME 再回 App，牌堆批次被新池子重建（r939 模拟器顺带看到；**r925 只重载 allImages、按设计不动会话批次**，代码上只有进程/Activity 重建才会丢批） | 一次观察：15 张 → 按 HOME → 回 App 后变 16 张且月份换成上个月 ⇒ 会话批次丢失。回归时别中途离开 App；要不要收口（保住会话批次）另议 |
| ✅ **完成页「本次整理」小结已随还原/撤销回刷（r943）** —— 原 🟡：r939 真机顺带看到 | 牌堆计数已经修好（r939 / P1-10），但完成页仍显示「1 张删除 · 已移入回收站 171.35KB」——会话小结是当时记账的快照。属汇总陈旧，**未修、未定性**（要不要跟着还原减掉，是产品口径） |
| 🟡 字号 2.0 档：牌堆切换器与上方文案挤（r939 实测，**可用不算坏**） | `ModeToggle` 现在按实测文字定宽，2.0 档下两段标签仍各自单行、胶囊完整包住、总宽 592px 居中不裁切；**但**「N left to sort ↔ 胶囊」间距从 1.0 的 63px 压到 **22px**，`Albums` 段内留白只剩 21px。可选做法：垂直间距随字号缩放 / 段内水平 padding 改 `max(固定值, 0.4×文字缩放)`。**没拍板，别自己动** |
| 🟡 字号 2.0 档：设置页标题大量单行省略号（r939 顺带看到，与本轮无关） | `The…` / `Liqu…` / `Tag Sel…` / `Quick Action Bu…` / `Album Tag Mana…` / `Lo…` / `Reo…` / `Ab…` 等。是既有行为（标题 `maxLines=1` + 省略），不是 r938 引入；要不要在 2.0 档允许两行是**文案/版式决策** |
| 🟡 2.0 档进 `Albums` 视图后浮动切换器压住底部瓦片（r939 一次观察，**未对照**） | 模拟器 2.0 + Albums 下 `Download / SummerVac…` 被切换器盖住；1.0 未取得有效对照图，且 1.0 下点 Albums 只高亮不切内容。**待复现，别当已确认缺陷** |
| ~~前台服务 5 秒窗口~~ → **✅ r916 已改普通通知** | `FluidCloudService` 从 `Service` 改成 `object`，不再 `startForeground`，崩溃路径消除。**新风险两条**：① ColorOS/realme/一加 的胶囊失去 `mediaPlayback` 前台类型兜底，最坏退化成普通 MediaStyle 通知；② 进程被杀后通知会留在通知栏（旧 FGS 通知随进程消失），点它开 App 即撤。**两条都未真机验证** |
| ~~`pendingBatchRemaining` 只写不读~~ → **✅ r919 已删** | 属性 + `KEY_PENDING_BATCH_REMAINING` + `show`/`hide` 两个写点全删（用户设备上残留的孤儿 int 无害）。测试同步：删掉「show 记录剩余张数，hide 归零」整条（被测对象没了），`开关关闭时不发通知、不写状态` 去掉 pending 断言并改名 `开关关闭时不发通知`，并补一条「关着不该白建渠道」。**顺带销掉一个隐患**：`show(ctx, 0)` 早返不清零与 `hide()` 语义不一致的问题随字段一起消失 |
| 🟡 `FluidCloudService` 的单例锁 | 它是 `object` + 内部状态 ⇒ 多线程同时 `show/hide` 有 gotcha。实测低锁争用，**不引入 `ServiceController` 抽象**（为未复现的问题加抽象不值得） |
| 🟡 底部胶囊压内容（r891 已加余量，**原缺陷未复现**） | r891 把 `CategorizedAlbumsView` 的 `contentPadding.bottom` 从写死 100dp 改成 `100.dp + (fontScale-1)*24dp`（1.0 时逐字仍是 100dp）。**但备机 320dp + 字号 2.0 实测：706 与 707 在“图库滚到底”这个状态下，最后一行都完整可见**（dump 实测最后一行文字底 y=1571px、胶囊顶 y=1961px，空 390px）⇒ **原缺陷没复现出来，这处改动只能算预防性余量，不算“修好”**。当初记的“改前被压”是我把**滚动中**的状态误当证据。**要复现请给出当时的路径**：哪一页（图库/NAS/清单）、什么数据量、是否多选态、字号与密度。**r893 追加证据（防止再误判）**：release 冒烟时图库页「NAS 清单」三瓦片的文字行（dump 实测 y≈2091–2113）确实落在胶囊（y≈2042–2107）范围内，但那是**滚到中段**的常态 —— 胶囊是浮层，任何被它盖住的内容都"看起来被压"，与"滚到底最后一行被压"不是一件事，**不算复现** |
| ✅ 玻璃强度行换行（r906 已修） | 2.0 下值那侧**差 2px 就换行**（值单行需 514px、文字框 512px），
**且第二行是左对齐不是居中**（原记录描述不准）。修法：标题 `weight(1f, fill=false)` + 两处 `maxLines=1`，
只动 `SettingsRowEnv.kt` |
| 顶栏图标玻璃在浅底隐形 | 背后是纯页底灰，采样后≈透明（r766 起浅色是 `1dp 黑 8% hairline + 0.8dp 白亮边`，不再是 0.5dp）。**这不是 bug**（背后无内容可透是物理正确），是「看不出玻璃质感」。要改先定方向：提高 tint（变实）/ 加 legibility（变白卡）/ 换实色材质。**别用 adaptiveTint 治** —— 它只翻色相不动 alpha，0.08 的黑白在视觉上无差 |
| ✅ **cleartext 提示已做（r905 上线，r909 复核确认）** | 设置页已有「仅建议在家庭网络使用」类提示。原记录：NAS 走 `http://`，明文口令 ⇒ 至少在设置页写一句限制 |
| 🔴 **无 CI（r908 复核：确认一条都没有）** | 不只是"没配置"——`git ls-files` 里 **0 个** `.yml/.yaml/.gitlab-ci.yml/Jenkinsfile/azure-pipelines/Codemagic/Bitrise/AppVeyor`，全仓没有任何流水线文件。门禁全靠人手跑、靠人记"必须 `--rerun-tasks`"。<br>**新增一条可测的门槛**：`app/src/androidTest` 已能跑（r908 起，5 条用例绿），建议把「instrument 测试跑绿」写进合并前检查单，至少别让它退化成又一份只能靠人眼的清单。<br>原记录：全部门禁靠人手跑 |
| ⚠️ **adb "掉服务"的真因是 sandbox 回收子进程**（r908 更正） | 之前记的"别的 agent 跑 `adb kill-server` 把我踢掉"**不准确**。实测交替 `adb devices` 会掉服务、一直 `adb devices` 不掉 ⇒ **直接原因是 sandbox 在两条命令之间回收子进程**，把 server 一起杀掉。<br>**解法**：① 所有 adb 命令持续共用一个预先启动的 server，每条都带 `ADB_SERVER_SOCKET=tcp:127.0.0.1:5041`（**读的是 TCP socket，不吃 `-P`**）；② 或每条命令自己 `adb -P 5041 start-server` 当前台。<br>这条解释了为什么之前有几次"设备明明连着却操作没反应" |

| 锁竖屏 | `screenOrientation="portrait"`，折叠屏/平板会难看 |
| 自研桌面在 6/7 页**吃触摸**（r906 实测） | 桌面 52 个图标（5 页），第 3/4/5 页图标点不动：拖拽容器重排逻辑只给第 1/3/5 页绑了 touch，第 2/4 页是"重排网格"但仍吃触摸。**不是两清 App 的 bug**，是自研启动器的问题。记下来别混进本 App 的排查 |
| ✅ **720dp 牌堆底部切换器 a11y 塌陷 —— r909 已修** | 现象：320dp 有 `[~1877-2178]` 的 `卡片/图库` 节点，**720dp 完全没有**，且整个页面无任何 `ModeToggle` 行。<br>**不是 dump 抖动**（连续两次都无）、**不是划走**（冷启固定坐标点击能切换）。<br>**根因指向 `DeckScreen.kt:1772`**：`AnimatedVisibility` 在舞台高度 ≤200dp（720dp 竖屏只剩 1–2dp）时直接 `return@Reaper4` **整条不 compose** —— 底部两枚胶囊的隐藏逻辑因此没有替代路径；与它配套的 `navigationBarsPadding()`（L2155）在底部把宿主高度扩出 0.15–0.4%，正好让空舞台吃到那 1–2dp，`AnimatedVisibility` 判定"有空间"。<br>**r909 修法（真因和最初判断不同）**：根因**不是** `AnimatedVisibility`——是 **a11y 根节点高度取 `appBounds` 高度、但位置从 0 起算，漏掉状态栏偏移**（实测 `mAppBounds [0,116][1080,2229]` vs a11y 根 `[0,0][1080,2113]`，差正好 116px；**系统「设置」也一样** ⇒ 是这台机器 edge-to-edge + 改 density 的 a11y 报数缺陷）。<br>修法：宽屏档把胶囊抬出被裁带（`max(24dp, 状态栏高 + 8dp)`），手机档恒 24dp。实测 720dp `卡片 [462,2081][499,2110]`、320dp 与改前逐字一致。<br>原记录：待验，不是事实 |
 320dp 有 `[60,2186][180,2222]`，720dp 没有。两套 `ModeToggle` 均为 `minimumInteractiveComponentSize + clickable`（≥80×80dp）。可能是 Grid 最后一行被裁、它在滚动区外或 dump 超时。**待验，不是事实**，没跑全量 uiautomator 快照 |
| instrumentation 测试只有一点 | `app/src/androidTest` **存在但很小**：2 个文件 / 5 条用例（r908 起能跑，r927 就是靠它在模拟器上验的牌堆手势）⇒ 删除端到端、NAS 鉴权仍然**只能靠人眼**，这才是"未验清单清不完"的根因。旧记录写「不存在」是 r908 之前的结论 |
| 静态护栏占比 26% | 282 个测试文件里 73 个读源码文本做 `contains`（r939 复核：文件数涨了、73 个没涨）。r799/r857/r858 都栽过 ⇒ 新护栏优先钉"行为契约"（纯函数/状态机），文件级 `contains` 逐步换掉 |
| ✅ 底部动作栏只有图标可点 —— **r896 复验：不成立，文字行可点** | 备机 Galaxy S10e / 320dp / 711，Camera 图集长按进多选（已选 1 项），底栏四动作 `复制到图集 / 移动到图集 / 分享 / 删除`。<br>① `uiautomator dump` 记的是 clickable 容器 `[783,1967][1026,2113]`、标签文本节点 `[870,2103][940,2113]`（**被裁到 2113**，看着像标签在热区外）；<br>② 但实测**先点「取消」确认框回到无框状态**（截图核对），再**只点文字行 (894,2148)** —— 距 clickable 下缘 **35px**、压在「删除」字上 —— **弹出「删除图片」确认框**。<br>⇒ 视觉框与真实热区不一致是 uiautomator 裁剪报告造成的误判，**不是 App 缺陷**。旧记录里"点两次都没反应"当轮 adb 掉线取不到 bounds，属误记。**无需修复** |
| ✅ **不可恢复链路已验（r908）** | 造测试图 → 彻底删除 → `content query` 查 `is_trashed` **确实变 1**（原记录"两次都只关了框"是因为查询条件没对上，不是 App 没删）。<br>⚠️ **但「相册删除」那条路径是纯记账软删，`is_trashed` 仍是 0 —— 那是设计，不是缺陷**：照片留在系统里，回执台账 `photo_deleted` 记一笔。两条路径语义不同，别混。<br>⚠️ **备份时踩的坑**：`content query` 用 `sendOutput` 重定向会被 `content` CLI 覆写成 `java.io.FileNotFoundException`，**要用 `adb exec-out content query …` 直接吃 stdout**。原记录：已验文案、未验 `is_trashed` |
 已验：相册删除的"可还原"确认框、回收站多选 还原/彻底删除、彻底删除的"进系统最近删除 / 30 天 / 还需再删一次"文案。**未验**：点确认后 `is_trashed` 是否真的变 1（两次都只关了框）。补测法：`screencap` 造自己的测试图 → 删除 → 回收站彻底删除 → `content query … is_trashed` 复核，中途别插入别的 adb 会话（并行工具会把 server 拉走） |
| ✅ **lint warning 已回落（r907 修完 PluralsCandidate 后）**。原记录 77 → 86：`strings_statistics.xml` 7 条 `PluralsCandidate`（r907 一并修掉）+ 2 条 `TypographyEllipsis`。**`...` 那两条仍故意不改** —— 原文就是三点，改了等于顺手改文案 | `strings_statistics.xml` 7 条 `PluralsCandidate`（英文 `%d photos` 该用 `<plurals>`）+ 2 条 `TypographyEllipsis`（`"..."` 应写 `…`）。**不是 Error**，门禁照绿。修 `Plurals` 是结构改造（英文单复数 + 调用点换 `pluralStringResource`），值得单独一轮；`...` 那两条**故意没改** —— 原文就是三点，改了等于顺手改文案 |
| 顶栏日期全局固定英文月份（原「个性化页示例日期」已改） | `PersonalizationScreen` r909 起已走 `LqDateFormat.monthYear`；但 `LqDateFormat.kt` 固定 `Locale.ENGLISH` ⇒ 中文环境顶栏仍是「2026 Jan」，属同一文案决策，英文环境没问题、中文环境反而显示英文月份。要在资源里做一套中文示例才知道该写"2026年1月"还是"26-01"，**属文案决策**，没动 |
| ✅ **lint PluralsCandidate（r907 已修）**：7 → 184 → 0。25 键 / 33 调用点 / 44 文件，中英两侧 plurals（中文只写 `other`，中文无单复数形态）。原记录：7 → **106**（r894 新迁资源带出来的） | 新迁的英文串里大量 `%d photos` / `%d groups` 形式触发了它。修法是英文侧改用 `<plurals>` + 调用点换 `pluralStringResource`，属**结构改造**（中文侧"%d 张"其实也受益）。**不是 Error**，门禁照绿，值得单独一轮 |
| 英文品牌名口径（r894 起扩散到更多页） | `values-en/strings.xml` 的 `app_name` = `Cull`，r894 的 `about_brand` / 免责页 logo `contentDescription` 沿用了这个口径（英文环境读到 "Cull"，中文仍是"两清"）。这与 `I18N-PLAN.md` §5.3「品牌名待定」是同一条：**上架前必须拍板**是 Cull / LiangQing / 其它 |
| 判「是否新增文案」要查 `res/values*`，不是 grep 源码中文 | r894 抽查 `AboutScreen.kt` 时用 `grep "发现新版本"` 判「新编文案」，源码里是 `\uXXXX` 转义 ⇒ 误判。**r944 复核**：现在主源码已无 `\uXXXX`，中文基本进了 `res/values*`；直接 grep 源码中文会命中大量注释，属**误报**。正确做法：查 `res/values*/strings*.xml` 的键，再回源码看引用。 |
| ✅ **`MediaInfoSheet` 宽屏抬升（r922）** | 先纠一个常见误判：它**不是"没吃导航栏 inset"** —— 从 r480 起就有，写法是 `windowInsetsPadding` 包 `WindowInsets.navigationBars`（与 `navigationBarsPadding()` 等价，全仓唯一一处另一种拼法）。缺的是 r914 给同一 overlay 的底部动作行 / `OcrTextSheet` 那条**宽屏抬升**。<br>机理与下面「720dp 牌堆切换器 a11y 塌陷」同源：a11y 根节点少算一条状态栏，720dp 档状态栏 77.3dp ≫ 导航栏 ≈24dp，而抽屉底行只离屏底 `nav + 20 ≈ 44dp` ⇒ 整行（含可点的「复制坐标」行）落进被裁的那条带。<br>修法：`navigationBarsPadding()` 之后再 `padding(bottom = 宽屏 ? bottomDockBottomPadding() : 0.dp)`（宽屏约 85.3dp），底色仍画在 padding 之前 ⇒ 抬升只挪内容、不撕纸面；顺手把写法统一成 `navigationBarsPadding()`。护栏 `MediaInfoSheetWideLiftTest`（4 条：两件套共存 / 按 EXPANDED 分档 / 底色在 padding 前 / inset 只补一次）。<br>**手机档判定不改**：432dp/400dpi 下裁带 ≈46.4dp、底行 44dp ⇒ 只有行内 11dp 下内距的约 2dp 落进带，**文字完整可见**；为 2dp 去改已验收视觉，违背「手机档逐像素不变」的契约 —— 以后别把它当新缺陷再"修"一遍 |
| 🟡 `AlbumPickerDialog` 的导航栏高度只取了 bottom | 用 `WindowInsets.navigationBars.getBottom()` 自己算 `navBarHeight` 再 `padding(bottom = …)`，不是 `navigationBarsPadding()`：**只吃底部，横屏侧边导航栏不吃**。实际无风险 —— 它是 `Dialog` 窗口，内容本来就在安全区内（`FolderPicker.kt:149` 有实测注释：弹窗窗口里读不到手势条高度，那边才额外补了一层）。留个记号：哪天把这类弹层改成 edge-to-edge 窗口，这里会漏侧边 |
| 🟡 `ViewerInfoSheetHeight = 380.dp` 仍是估价，但**横屏归零已修（r945）** | 视频页拿它给信息抽屉让位。r945 加了 `ViewerInfoSheetReserve.of(视口)`：取「380」与「视口 45%」的较小值 —— 竖屏 891dp 仍是 380（观感不变），横屏 411dp 降到 185、不再把画面挤成 0（原缺陷：380 让完再扣控制条 52dp ⇒ 可用高度归零）。**仍没做**「随抽屉内容实测高度」那套（要加两处回调 + 动画，属独立一轮）。抽屉真实高度由内容决定、上限 82% 屏高，380 从来没跟实测对齐；r922 宽屏档又抬了约 85dp ⇒ **可能让位不足**（抽屉压住视频控制条），属视频版式，**待拍板**：要么换实测值，要么按宽度档分别算 |

---

## 🤔 待拍板（agent 不许自己定，等用户一句话）

| # | 问题 | 选项 / 代价 | 来源 |
|---|---|---|---|
| ~~1~~ | ~~顶栏图标按钮触控 40dp 低于 48dp 下限~~ → **✅ r906 销项，前提不成立（实际 46×48dp），见 P1-5** | ① `minimumInteractiveComponentSize()` 撑到 48dp，但 `actionGap` 仅 6–10dp ⇒ 邻按钮点击区重叠；② 视觉缩到 44dp 留余量；③ 不动（现状可点，只是不达标准） | P1-5，r889 前已在档 |
| 2 | ✅ **r900 已修**（`CollectionPages.kt:597` 已有 `filter { it.isNotBlank() }`，`collectionSubtitle` 会丢弃空 folder ⇒ 全空不留空段）。原记录：手机独有清单页多目录用 `joinToString(" · ")` 拼目录段，**空 `relativePath` 会拼出 `a ·  · b` 连续分隔符** | ① 拼之前 `filter { it.isNotBlank() }`（推荐，纯改动落点明确）；② 保持现状 | r889 Lane A 报告，仅此一页 |
| 3 | 「最大 20 张照片」入口现在**只在统计页**（图库页那条 r610 说"仍在"，实际全仓无导航调用点） | ① 就统计页一个入口（现状，够用）；② 图库页再多一个；③ 顺便把 `TOP_LARGE_FILES` 纳入返回栈（现在返回直接回图库） | P1-1，r889 |
| 4 | **出货口径是否切到 release**（r893 冒烟 8 条全通；**r897 已在备机装 713 版复验：安装成功、启动无崩溃、首页/查看器渲染正常、`dumpsys package` 无 `debuggable` 标记、58.2 MB**） | ① 出货改用 `lq_ship.py --release`（脚本已支持，省一半体积；r893 冒烟 8 条 + r897 备机复验已过，但 **WebDAV 真删/真移与后台任务** 仍未在 release 下走过）；② 你先在自己手机上装 release 包用两天再换（推荐）；③ 维持 debug | P0-2，r893 |
| 5 | **搜索别名要不要本地化**（`SettingsRowEnv` 剩 117 处里绝大多数是 `SettingsRowSpec` 的别名关键词，`contains(query)` 匹配） | ① 保持中文别名（现状，中文环境搜索正常、英文环境搜不到中文行的英文名）；② 别名也进资源、按当前语言匹配（英文环境可搜英文关键词，代价是中文用户搜"备份"仍要命中 ⇒ 需两套别名并存 + 重写匹配）；③ 只给英文环境补一套英文别名（不动中文匹配，改动中等） | P1-8，r893 lane B |

---

## ✅ 已完成（别重复做）

| 轮次 | 内容 |
|---|---|
| r896 | **P1-8 五路并行、五页 i18n 归零**（`TagOrganizeScreen` 14→0 / `OnboardingScreen` 14→0 / `ReminderSettingsScreen` 12→0 / `VibrationSoundScreen` 11→0 / `SettingsScreen` 12→0；全仓 **1027→964 处 / 116→111 文件**，5 个中英成对资源文件 60 键、零死键）；**备机四页逐像素零差异**（bbox `None`，对照组非空）；**P2「底部动作栏只有图标可点」复验证伪**（只点文字行 35px 在 clickable 边界外仍正常弹「删除图片」）。出货 712 / 0.62.24 |
| r895 | **P1-8 四路并行、四页 i18n 归零**（`AlbumTagManagementScreen` 29→0 / `DeckGalleryGrid` 21→0 / `MonthDrilldownPicker` 17→0 / `CategorizedAlbumsView` 22→0；全仓 **1116→1027 处 / 120→116 文件**，4 个中英成对资源文件 81 键、零死键）；连带修 3 处受影响的静态断言（两处改钉「资源键 + 资源值」，`GalleryGridUnifiedTest` 改用 `getString` 取当前 locale 值，**Robolectric 默认 en 是这轮的红源**）。出货 711 / 0.62.23 |
| r894 | **P1-8 两批五路并行、七页 i18n 归零**（`AboutScreen` 45→0 / `DuplicateListScreen` 42→2 / `OcrIndexScreen` 31→0 / `DisplaySettingsScreen` 28→0 / `ThemeModeSheet` 20→0 / `SupportScreen` 19→0 / `PrivacyPolicyScreen` 18→0 / `DisclaimerScreen` 19→0；全仓 **1337→1116 处 / 127→120 文件**，6 个中英成对资源文件共 202 键、零死键）；**备机逐像素证实「关于」与「显示设置」两页零视觉变化**（`ImageChops` bbox `None`，裁掉状态栏）。出货 710 / 0.62.22 |
| r893 | **P0-2 release 真机冒烟 8 条全通**（拍牌/图集/回收站/NAS/搜索/统计/导出/主题，备机 320dp；含 P1-1 大文件行+进页）；**P1-8 三页并行**（`NasSyncScreen` 191→12 / `SettingsRowEnv` 155→117 / `NasDuplicateGroupsScreen` 75→0，全仓 1629→1337 处 / 129→127 文件）；顺带把 3 个静态护栏的中文字面量断言换成资源键。出货 709 / 0.62.21 |
| r892 | **P0-2 release 构建打通**（signingConfig 复用 debug keystore + 删 Compose/Coil 宽 keep；134 MB → **57.8 MB**、19 dex → **单 dex 7.7 MB**，未冒烟、口径未换）；**P1-6 前半 图库主页回顶**（`GalleryTopBar.onScrollToTop`，备机逐像素证明零视觉变化 + 回顶生效）；**P1-8 三页 i18n**（Tutorial 54→0 / Personalization 41→0 / Statistics 58→1，全仓 1781→1629）。出货 708 / 0.62.20 |
| r891 | **P2 底部胶囊压内容**（`contentPadding.bottom` 随字号增长，1.0 零变化；改前已在 320dp/2.0 复现）；**`WidgetGuideBottomSheet` i18n 迁移 38→14**（剩 14 条全是 `Log` 日志；新建 `strings_widget_guide.xml` 中英一对）。i18n 全仓 1805→1781。出货 707 / 0.62.19 |
| r890 | **P1-2 snooze 落盘**（`SnoozeStore` + 7 天/alive 双规则 + `SnoozePruneTest` 6 条；未目视）；**P1-3b TopBar 四条 contentDescription 进资源**（新建 `strings_a11y.xml` 中英一对，中文值逐字不变；i18n 基线 `TopBar.kt` 6→2、全仓 1809→1805）。出货 706 / 0.62.18 |
| r889 | **P1-1 大文件入口接线**（真根因：`StorageOpportunityCard` 中间层没透传；三层删默认值 + 补全仓第一个导航调用点）；**P1-4 副标题优先级**（抽 `collectionSubtitle` 纯函数 + 8 条护栏）；**P1-3a i18n 资源护栏**（`I18nResourceParityTest` 4 条）。出货 705 / 0.62.17 |
| r883 | 完成页回到图库接线 + 护栏；归档后确认框 snooze（内存版）；NAS 空态页码 `1/0` |
| r888 | 深色 `ModeToggle` 未选中文字 `Gray(#808080)` → 72% 白（压在深灰玻璃上偏暗，与选中项差不够） |
| r883 | 回收站顶栏 320dp 重叠（`LqTopBar` 文字列拿 weight）；设置页 2.0（徽章横排 + 行标题两行）；须知禁用按钮不再被裁；月标题逐档退字号 |
| r884 | 清空按钮改 40dp 图标（**否决了"收进 ⋮"**，守住 r591 清空常驻）；图集网格 fontScale ≥ 1.5 降 2 列 |
| r887 | 范围页 58→0（51 键）；三清单页 70→10（50 键）；导出 CSV 回执带落点 |
| r882 | 隔离区副标题年月重复 |

## ❌ 已否决 / 已证伪（别再提）

- **清空按钮收进 ⋮ 菜单**：r884 否决 —— 危险操作藏进二级菜单方向反了，改缩成 40dp 图标。
- **筛选徽章垫不透明底**：r887 撤回 —— 与 r885 的"降 alpha + 文字阴影"通透决策冲突，会变回白药丸。
- **「去添加」被悬浮钮压**：不是 App 控件，是三星系统助理菜单（两页同坐标、400dp 无）。
- **死 pref `deck_shows_videos`**：全仓零引用，设备上那个键无害，清理收益≈0。
- **牌堆"下拖到底必须落在图集上才提交"**：已否决（老账）。
- **对比度压缩（ColorMatrix）让大字不穿透**：r888 三条路全试过都不通 ——
  ① `RenderEffect.createColorFilterEffect` 串进 `createChainEffect`：**画面零变化**（真机逐像素比对完全相同）；
  ② `Modifier.graphicsLayer { colorFilter = … }`：本 Compose 版本的 `GraphicsLayerScope` **没有**该属性（编译期 Unresolved）；
  ③ `DrawScope.drawLayer(layer, colorFilter = …)`：只有 `alpha` 参数。
  只剩 `nativeCanvas.saveLayer(null, Paint{colorFilter})` 一条，但那会在 renderEffect 节点**内部再开一层**，
  与 r697「多节点嵌套双双失效」同属风险区，判定不做。**磨砂底因此停在 0.46**（0.34..0.58）。
