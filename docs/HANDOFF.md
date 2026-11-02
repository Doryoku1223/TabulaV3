# 两清（LiangQing）交接文档

> 最后更新：2026-11-02 · 当前提交 r123 · 最新包 `两清-r123-系统最近删除修复-0.51.2.apk`
> 仓库根目录：`C:\Users\Xingcong\Documents\Qoder\2026-10-29\79e8bb2c`
> 分支：`master` · 版本：`versionCode = 119`，`versionName = "0.51.2-liangqing"`
> 单测基线：**508 tests / 0 failures / 8 skipped** · 规格文档已追加到 **第 121 条**

---

## 0. 一句话说明

**两清**是一个纯个人使用、不商用的 Android 相册整理 App：在本机滑动整理照片/视频，
并把"删除"双向镜像到家里极空间 NAS（WebDAV），另有隔离区可逐项放回。

包名 `com.liangqing.photos`，代码基底来自 TabulaV3（保留 `com.tabula.v3` 包）。
Kotlin + Jetpack Compose + Room + Coil，`minSdk 31` / `targetSdk 36`。

**用户是唯一用户 + 唯一验收人**，不做产品化、不上架。他对视觉一致性要求极高，会逐页挑差异。

---

## 1. 硬约束（不可违反）

1. **纯个人 / 家用，不商用、不发布应用商店。**
2. **NAS 账号密码绝不入仓库、不入日志。** 凭据只存在于设备 SharedPreferences；
   `CrashLog.diagnostics()`（应用内崩溃诊断导出）**任何时候都不能导出密码**（有单测 `CrashLogTest` 守着）。
3. **每一轮改完必须把完整 APK 放到仓库根目录**，命名 `两清-r<轮次>-<主题>-<versionName>.apk`。
   APK 不进 git（.gitignore 已忽略），但**文件必须在根目录**，旧包保留不删。
4. **"已修复"的结论必须有实测证据**：截图 + `uiautomator dump` 的 bounds，不能靠读代码推断。
   没实测就直说没实测。
5. **破坏性行为给可见开关**；批量操作另设闸门；真机上的用户照片**一律不碰**
   （只在模拟器造素材，真机如必须测试只动自建 `lq-e2e-` 前缀文件）。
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
| **真机** | `e152f205`，小米 23127PN0CC（houji），**1200×2670**，已授权；NAS 真连接可用 |
| Gradle | `cmd //c "gradlew.bat <task> --console=plain"`（Git Bash 下直接调 gradlew.bat 不可靠） |
| Node | 可用（解析 XML、跑临时脚本） |
| Python | **不可用**（WindowsApps 假壳），别用 |
| git | 已装 2.56，身份 Xingcong <xingcong@local>；每轮独立 commit |

### Windows / 工具坑（全部踩过）

- **`adb shell` 带 `/data/...` 路径必须 `MSYS_NO_PATHCONV=1`**，否则被改写成 `C:/...`。
  每一条 adb 命令都要带这个前缀。
- `timeout /t N` 报错立即退出（等于没等）→ 延时用 `sleep N`（Git Bash）或 `ping -n N 127.0.0.1 >nul`。
- **多设备必须 `-s emulator-5554` 或 `-s e152f205`**，绝不误操作真机。
- **点击坐标必须来自 `android_ui_describe` / `android_ui_resolve` 的真实 bounds**，
  不能拿截图目测：真机/模拟器截图都是 900 宽缩放（实际 1080/1200 宽），按截图坐标点会点空。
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
cmd //c "gradlew.bat :app:compileDebugKotlin --console=plain"

# 全量单测（基线 508 / 0 failures / 8 skipped）
cmd //c "gradlew.bat :app:testDebugUnitTest --console=plain"
# 统计数字：解析 app/build/test-results/testDebugUnitTest/*.xml 的 tests/failures/skipped 属性

# 单测 + 打 APK（一轮收尾就用这一条）
cmd //c "gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain"
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 装机（模拟器 / 真机）
MSYS_NO_PATHCONV=1 "$ADB" -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
MSYS_NO_PATHCONV=1 "$ADB" -s e152f205     install -r app/build/outputs/apk/debug/app-debug.apk
MSYS_NO_PATHCONV=1 "$ADB" -s <serial> shell "am force-stop com.liangqing.photos; monkey -p com.liangqing.photos -c android.intent.category.LAUNCHER 1"
```

### 每轮收尾六件套（断点，缺一不可）

1. 编译 + 全量单测 `BUILD SUCCESSFUL`
2. `versionCode + 1`、`versionName` 递增（功能变更升小版本，修修补补升补丁位）
3. spec 追加一条（编号顺延，当前到 **100**）
4. 本文件第 4 节、第 8 节同步更新（完成项划删除线）
5. 全量 APK 复制到根目录（旧包不删）
6. `git add -A && git commit`（注意别把临时脚本/测试图提交进去）

---

## 4. 版本与产物

- 当前：`versionCode = 119`，`versionName = "0.51.2-liangqing"`
- 根目录现存 **22 个包**（2026-11-02 实测）：r100 / r101 / r103 / r104 / r106–r123。
  **注意**：本节此前记的"42 个、r68～r99 全在"与磁盘不符 —— r102、r105 以及 r100 以前的包在本轮接手前就已不在根目录，
  具体何时、被谁清理无从考证。**约定不变：从现在起每轮出货后旧包一律保留不删不挪。**
- 最近出货：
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
| `app/NasPreferences.kt` | SharedPreferences 封装：`nasSyncEnabled`、`quarantineCount`(-1=未知)、`autoScanIntervalMinutes`(0=每次/-1=仅手动/正数=分钟)、`lastScanAtMillis` |
| `app/NasSyncViewModel.kt` | NAS 状态机：开关、`scanAndPlan()`（不受限）、`autoScanIfNeeded()`（冷启动走节流）、`shouldAutoScan()` 纯函数、积压恢复、隔离区计数（失败 5s/15s 退避重试） |
| `app/SyncCoordinator.kt` / `SyncPreview.kt` | 扫描编排与计划预览 |
| `app/QuarantineViewModel.kt` | 隔离区浏览 + 放回 |
| `app/CrashLog.kt` | 崩溃记录与诊断导出（**不得含密码**） |
| `nas/` | `WebDavNasClient`、多状态解析、路径编码、`QuarantineRepository`、`NasScanner`（8 路并发 PROPFIND） |
| `sync/` | `SyncPlanner`（rebase / 积压 / 匹配率熔断）、`BacklogPlanner`、`SyncExecutor`、`DeletePipeline` |
| `phone/` | `PhoneMediaSource`（MediaStore 查询、视频净新增）、`PhoneScope` |
| `index/` | Room 特征缓存（实况/屏幕录制判定） |
| `cache/` | 积压结论 discardable 缓存（scope key = endpoint\|shareName\|photosPath，6h 过期） |

### 5.2 NAS 牌堆/清单 UI

| 文件 | 职责 |
|---|---|
| `ui/NasDeckScreen.kt` | NAS 整理页：日期标题、三按钮、三层卡片堆、底部"N 张待整理"（`BOTTOM_TOGGLE_CLEARANCE = 92.dp`） |
| `ui/NasDeckCard.kt` | NAS 卡片：整图解码（`prefixOnly=false`）、来源角标、上滑动作文案 |
| `ui/NasThumbnails.kt` | `THUMB_TARGET_DP = 220`、`RemoteNasThumbnail`、`cachedThumbnail` |
| `ui/QuarantineThumbs.kt` | **远端取图核心**：`loadImageThumbnail`（两级）、`loadVideoFrame`、`loadOriginalBitmap`、`ThumbCache`、并发闸门 `Semaphore(4)`、`isVideoName` |
| `ui/CollectionScreen.kt` | 四清单页统一壳（顶栏 + 筛选 chips + 网格 + 底部 `BatchBar` 渐变底） |
| `ui/CollectionPages.kt` | NAS 独有 / 手机独有 / 大小不同 三页；`RescanNotice`、`folderTail`、`mimeFromName` |
| `ui/MediaBrowser.kt` | 网格/列表组件：**勾选三件套（0.85 缩放 spring + 30% 遮罩 + 左上圆勾）**、`onOpen(id, SourceRect)` 回传卡片坐标、`rectOf()`、`SelectionBadge`、`ViewModeToggle` |
| `ui/QuarantineScreen.kt` | 隔离区页（根 Box 叠查看器） |
| `ui/NasSyncScreen.kt` | 同步设置页：总开关、「同步设置」折叠区（连接/备份范围/同步方向/**自动扫描**）、`CustomBottomSheet` 四档选项 |
| `deck/NasGalleryRows.kt` | 图库"NAS 清单"四格的纯函数构建器（可单测） |

### 5.3 复用的 Tabula 组件（`com.tabula.v3`）

| 文件 | 说明 |
|---|---|
| `ui/theme/FontSizes.kt` | **全 App 唯一字号出处**：`object LqFont` 八档（Micro 11 / Caption 13 / Body 15 / Callout 17 / Title 20 / Headline 24 / Display 28 / Hero 40）。写字面量会被 `FontSizeTokenTest` 判红 |
| `ui/components/SwipeableViewerOverlay.kt` | **全 App 唯一查看器**：本地 `images` 或远端 `remoteItems`（`RemoteViewerEntry` 含 url/authHeader/facts/preview/localUri/aspectRatio）；翻页、页码、Genie 入场、双指缩放/双击 3x、信息胶囊+抽屉、`RemoteViewerPage`（三级加载、比例上报、视频鉴权播放）、`isViewerVideo()` |
| `ui/components/MediaInfoSheet.kt` | 信息胶囊 `MediaInfoPill`、抽屉 `MediaInfoSheet`、**视频播放面 `VideoPlayerSurface`**（自绘控制栏、8 秒看门狗、`onAspectRatio` 回调、`bottomInset`） |
| `ui/components/EmptyStateView.kt` | **全 App 统一空态**（图标圆底 + 标题 + 描述 + 可选动作） |
| `ui/components/BatchActionItem.kt` | **全 App 统一批量动作项**：`BatchActionItem`（28dp 图标 + 12sp 文字纵排）、`BatchActionRow`（SpaceEvenly） |
| `ui/components/CategorizedAlbumsView.kt` | 图库页：`AppAlbumCard`(140dp)、`NasGalleryTile`(一行三个自适应)、`NasRowRemoteThumb`、`SectionHeader`、`OtherAlbumsCard` |
| `ui/components/AlbumCleanupScopePage.kt` | 整理范围页（时间/相册/类型 + NAS 段） |
| `ui/screens/AlbumViewScreen.kt` | 相册详情页：**`ImageGridItem` 是选中三件套的原版基准**（scale 0.85 spring MediumBouncy/StiffnessLow）；`sourceRect` 取 `boundsInRoot()` |
| `ui/screens/DeckScreen.kt` | 牌堆主页（3000+ 行，三套状态机混一起，拆分是建议项）；冷启动调 `autoScanIfNeeded()` |
| `ui/screens/SettingsScreen.kt` | 设置页；`SettingsItem` / `SettingsGroup` / `SettingsSwitchItem` / `Divider` / `CustomBottomSheet` / `OptionItem` 是所有设置页的共用构件 |
| `ui/screens/RecycleBinScreen.kt` | 回收站（空态已切 `EmptyStateView`） |
| `MainActivity.kt` | 全部路由与屏幕装配；`performTrashDelete()` 两层回收站分流 |
| `data/repository/RecycleBinManager.kt` | 回收站持久化，**Mutex 串行化全部写操作**（修过"恢复后又出现"竞态） |

### 5.4 规格文档（改需求的唯一依据）

- `docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`
  —— 按编号逐条追加，**当前到第 100 条**，新条目编号顺延。
- `docs/superpowers/specs/2026-10-30-history-drift-ux.md`

---

## 6. 功能现状（已验收）

- **NAS 总开关**：关掉后设置页只留开关；图库不显示 NAS 清单段；整理范围不显示 NAS 段。
- **四份清单并入图库**：NAS 独有 / 手机独有 / 大小不同 / 隔离区，数量实时
  （隔离区 PROPFIND 计数，失败保留旧值并自动重试）。**瓦片一行三个**（FlowRow，封面 =(屏宽-32-24)/3
  铺满，隔离区换行）。
- **清单页**：`CollectionScreen` 统一顶栏；网格 4/2dp 与相册页一致；
  **勾选态与相册页同款**（0.85 缩放 spring + 30% 遮罩 + 左上 24dp 圆勾）。
- **批量动作栏**：全部页面统一为渐变底 + 28dp 图标 + 12sp 文字纵排
  （NAS 独有=忽略/隔离，手机独有=忽略/移入回收站，大小不同=移入隔离区，隔离区=还原/删除）。
- **查看器（已统一）**：相册页 / 系统相册 / 牌堆（本地 `ImageFile`）、隔离区 / NAS 独有 / 大小不同
  （WebDAV 远端）、手机独有（本地 content URI）**全部走 `SwipeableViewerOverlay`**：
  翻页 + 页码、Genie 入场（从卡片展开）、双指缩放（1–8x）、双击 3x、放大禁翻页、
  信息胶囊 + 抽屉、视频自绘控制栏 + 8 秒看门狗、远端比例三级上报撑开页面、HDR/Live 仅本地页。
- **两层回收站**：删除 → App 回收站 → 「彻底删除」按设置分流（直接删 / 经系统最近删除）。
  系统 trash 链路已实测正常（MediaProvider `Moving → .trashed-*`，external.db `is_trashed=1`）。
- **自动扫描节流**：冷启动默认 15 分钟间隔（可设每次都扫/15/30/仅手动）；
  手动刷新永远立即扫；扫描失败不记时刻故必重试。
- **隔离区**：只放回、可浏览、按类型/大小/时间筛选，计数失败自动退避重试。

---

## 7. 近期重大变更（r93–r123，取代 docs 里的旧 r74 详解）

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
| r123 | **修用户长期报障「清空回收站不进系统最近删除」**，并**推翻 r121 的错误结论**：小米上 `createDeleteRequest` → `/sdcard/DCIM/.globalTrash/.原名`（相册「最近删除」读这里），`createTrashRequest` → 原目录改名 `.trashed-<epoch>-`（相册看不到）。新增 `recycle/SystemTrashStyle.kt`，小米系走 delete 请求；真机端到端证实（探针文件出现在小米相册最近删除）。**教训**：`content query` 默认排除 trashed 行，用它论证"没有 trashed 记录"是无效论据 |

**关键教训（务必读）**：用户说"选中图片后图片会缩小一点"时，我第一轮理解成"打开查看器后的尺寸"，
答非所问被批评。**收到反馈要逐字琢磨、列出候选解读、对照代码找到"原版有而现版无"的确切差异点再动手。**

---

## 8. 待办池与已知限制（每轮结束必须同步本节）

### 待办池

| # | 事项 | 说明 / 前置条件 |
|---|---|---|
| **A2** | 真机端到端验收（剩余部分） | 已验：NAS 瓦片/勾选动画/远端查看器/扫描节流。**剩余：镜像删除完整流程需用户手动走一遍**（图库→相册→长按选→删→隔离区看→放回）。MIUI 上 UI 自动化不可靠，别硬刚 |
| **A3** | 积压清理与熔断恢复验收 | 需一次成功的真实扫描（模拟器 0 字节素材导致 0% 匹配率必然熔断）→ **在真机做** |
| **U5** | ~~字号 Typography token~~ | ✅ r107 已做（LqFont 八档，296 处替换，147 处漂移）。**待用户装机逐页复核**：整理范围页 / 查看器信息抽屉 / 设置页 / 批量动作栏。若某页观感不对，改法是调 `FontSizes.kt` 里那一档或该点换档，不要写回字面量（有 `FontSizeTokenTest` 拦着） |
| ~~B（ETag 增量扫描）~~ | ~~扫描器 ETag/If-Modified-Since~~ | ❌ **r107 实测判死**：极空间 PROPFIND 的 HTTP 响应头**没有 ETag / Last-Modified**，发不了条件请求 → 原方案零收益。详见 spec 102 |
| ~~B′~~ | ~~目录级 lastModified 剪枝~~ | ✅ **r108 已落地**（spec 104）：冷启动 322 次 PROPFIND → **1 次**（模拟器+真 NAS 实测「列 1 个目录，跳过 321 个未变」，四清单数量 30022/0/0/2126 与全量逐项一致）。手动刷新仍永远全量。**真机上待复验**：首轮建快照，第二轮才见效 |
| 建议 3 | 牌堆"跳过"手势 | 左滑轻扫=跳过，给犹豫的卡一个出口。需先定手势语义（左右滑已是处置），未拍板不动 |
| ~~R1~~ | ~~回收站两层语义重做~~ | 🟡 **r114 已实现（spec 112），端到端待真机验**：统一软删 + 所有列表按回收站过滤 + 相册计数扣减 + 去向改到回收站当场选（设置页降级为默认高亮）+ 恢复前查文件是否还在。**顺带修掉此前未记录的缺陷：没有任何地方按回收站过滤列表，所以牌堆滑删的照片重启后会复活。**「NAS 隔离区」去向按用户决定取消 |
| ~~R2~~ | ~~报障 ① 定论~~ | ✅ **已结案（r113 + r123）**：真机自检显示 MediaStore 里确有 10 项已回收 → **App 链路正常**，是小米相册没列全。r123 进一步查清：**小米相册「最近删除」读的是 `/sdcard/DCIM/.globalTrash/`**，而 `createTrashRequest` 只改名 `.trashed-` 不进该目录 —— 这才是"看不到"的根因，已在小米系改走 `createDeleteRequest`，真机证实可见（spec 121）。差 1 项的问题仍存疑（当前自检 21 项 / 相册可见 16 项），**不再追**，除非用户再提 |
| 建议 5 | DeckScreen 拆分 | 3000+ 行，批次/清理/NAS 三套状态机混一文件；CategorizedAlbumsView 同理 |
| ~~P1~~ | ~~「固定相册」是假按钮~~ | ✅ r117 已修：接上既有 `pinAlbum(name)`，并补 `pinnedRefreshKey` 让界面能刷新 | `MainActivity:1646` `onPinAlbum` 只有 `TODO` + 一句 Toast「固定相册: xxx」，点了什么都没发生。要么实现（AppPreferences 已有 `pinnedAlbumNames`，只是没写进去），要么把入口撤掉 |
| ~~P2~~ | ~~「重置排序」是假按钮~~ | ✅ r117 已修：新增 `AlbumManager.resetAlbumOrder()`（按名称升序重排 + 解除手动锁） | `MainActivity:1411` `onResetTagSorting` 只弹「排序已重置」，`albumManager.resetAlbumOrder()` 方法不存在（代码里自己注释了）。同上：实现或撤掉 |
| ~~P3~~ | ~~手机独有清单绕过 App 回收站~~ | ✅ r117 按用户选的 1+3 处理：行为不动，动作名改「移入系统最近删除」+ 副标题说明去向 | `PhoneOnlyCollectionScreen` → `PhoneDeletion` → 系统 trash（`NeedsUserConsent`），**不经 App 回收站**，与 r114「统一软删」不一致。语义上可辩护（"手机上多出来的"直接进系统回收站更省一步），但需要明确成文，否则下次又会当成 bug |
| **P4** | 相册页两个上下文菜单仍是 Material 默认 | `AlbumViewScreen:640`（更多）/`:1580`（设为封面）用的是 `DropdownMenu`，虽已手工深色化，但和 r116 统一的底部面板形态不同。它们是**上下文菜单不是筛选**，性质不同，暂未改 —— 若要彻底统一可一并换 |
| ~~建议 6~~ | ~~回收站按来源相册分组~~ | ✅ r110 已做（spec 106）：纯函数 `RecycleGrouping.cells()` + 顶栏分组开关，模拟器播种 4 条跨 2 相册实测标题横跨整行、组顺序随排序方向 |
| ~~建议 7~~ | ~~系统相册页补筛选栏~~ | ✅ r109 已实现（spec 105）：复用 `FilterChipMenu` + `CollectionFilters/Sorts` + `mediaFeatures`，查看器翻页范围改为筛选结果。**待真机验观感** —— 模拟器该 AVD 无系统相册分区，`onSystemBucketClick` 无入口 |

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

---

## 9. 验收 SOP（避坑）

### 9.1 模拟器

```bash
ADB=C:/Users/Xingcong/AppData/Local/Programs/scrcpy/adb.exe

# 1) 宿主 App 会抢前台，先禁掉；禁掉后偶尔把我们的一起停用，补 enable
MSYS_NO_PATHCONV=1 $ADB -s emulator-5554 shell "pm disable-user --user 0 com.tdashcam.studio; pm enable com.liangqing.photos"
# 2) 启动
MSYS_NO_PATHCONV=1 $ADB -s emulator-5554 shell "am force-stop com.liangqing.photos; monkey -p com.liangqing.photos -c android.intent.category.LAUNCHER 1"
```

UI 操作优先用 MCP 的 `android_ui_describe`（拿 bounds）→ `android_ui_tap`（按 bounds 点）；
截图仅作辅助（900 宽缩放，**别按截图坐标点**）。`uiautomator dump` 偶发 null root，重试即可。

造测试素材（只在模拟器）：
- 竖屏视频：`adb shell screenrecord --time-limit 5 /sdcard/x.mp4` → cp 到目标路径 → 广播
  `MEDIA_SCANNER_SCAN_FILE`。
- 模拟器"图库/相册"只统计图片，视频要从隔离区或牌堆进入查看器。

### 9.2 真机（e152f205）

- 屏幕 1200×2670；截图/describe 的 bounds 是**真实像素**，直接可用（MCP describe 给的就是设备坐标）。
- 真机**有真实 NAS 连**，远端链路、EXIF、信息胶囊都能实测 —— 远端相关改动优先在真机验。
- 真机数据现状（2026-11-02）：照片 2.85 万 / 57 相册，视频 601 / 17 相册；
  NAS 独有 1820、手机独有 410、大小不同 0、隔离区 2126。
- **绝不执行**忽略/隔离/删除等破坏性动作；勾选后记得取消。

### 9.3 验证既有改动的实用命令

```bash
# 查偏好是否写入（如节流设置）
MSYS_NO_PATHCONV=1 $ADB -s e152f205 shell "run-as com.liangqing.photos grep -o 'auto_scan_interval\" value=\"[0-9-]*' shared_prefs/liangqing-nas.xml"
# 查 App 回收站
MSYS_NO_PATHCONV=1 $ADB -s e152f205 shell "run-as com.liangqing.photos cat files/recycle_bin.json"
# 系统最近删除（Android 12+ 默认查询排除 trashed，必须直读库；模拟器可 adb root）
MSYS_NO_PATHCONV=1 $ADB -s emulator-5554 shell "sqlite3 /data/data/com.google.android.providers.media.module/databases/external.db \"select count(*) from files where is_trashed=1;\""
# 文件侧看 .trashed-* 前缀（ls -a）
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
8. 每轮结束：**六件套**（见第 3 节末尾）。

---

## 11. 安全与隐私

- 仓库里**没有任何** NAS 凭据；凭据只在设备 SharedPreferences。
- WebDAV 必须用**未掩码账号名**（SMB 里显示的 `136XXXXXXXXX` 是掩码，填了会 404）；
  中文路径逐段 URL 编码；服务器支持 Range。
- 隔离区根路径可配置，默认 `临时备份/图片暂存/_liangqing_quarantine/<年>/<相册>/`。
- `CrashLog.diagnostics()` 导出诊断**必须**过滤密码字段。

---

## 12. 接手建议顺序

1. 读本文件全文（尤其第 1、8、10 节）。
2. 跑一次基线：`cmd //c "gradlew.bat :app:testDebugUnitTest --console=plain"`，
   确认 **468 / 0 failures / 8 skipped**。
3. 看第 8 节待办池：**A3（真机熔断验收）** 与 **U5（字号 token）** 是当前最值得推进的两项，
   前者需要真机 + 一次成功扫描，后者等用户拍板 —— **先问用户想推哪个**，别自作主张开 U5。
4. 装根目录最新包到真机，按第 9.2 快速过一遍主要页面（图库 NAS 瓦片 / 清单勾选 / 查看器），
   建立"当前长什么样"的基线认知。
5. 动手前先 `git log --oneline -15` 看最近节奏；spec 搜编号确认需求原文。
6. 严格遵守：Edit 改 Kotlin（不用 node replace）、六件套收尾、旧 APK 不删、
   真机不碰用户照片、NAS 密码不入仓库不入日志。

---

## 附：常用检索

```bash
rg -n "fontSize = " app/src/main/java --no-heading | wc -l        # 300 处字号硬编码
rg -rn "SwipeableViewerOverlay\(" app/src/main/java --no-heading   # 查看器全部调用点
rg -rn "MediaViewerOverlay" app/src/main/java --no-heading         # 应为空（已删除）
rg -n "SettingsItem|SettingsGroup|CustomBottomSheet" app/src/main/java/com/liangqing/photos/ui --no-heading
```
