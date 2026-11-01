# 两清（LiangQing）交接文档

> 交接时间：2026-11-01 · 交接原因：从 Qoder 切换到 zcode
> 仓库根目录：`C:\Users\Xingcong\Documents\Qoder\2026-10-29\79e8bb2c`
> 当前分支：`master`，最新提交 `f5e31d0`（r74 视频布局修复）

---

## 0. 一句话说明

**两清**是一个纯个人使用、不商用的 Android 相册整理 App：在本机滑动整理照片/视频，
并把"删除"双向镜像到家里极空间 NAS（WebDAV），另有隔离区可逐项放回。

包名 `com.liangqing.photos`，代码基底来自 TabulaV3（保留 `com.tabula.v3` 包）。
Kotlin + Jetpack Compose + Room + Coil，`minSdk`/`target` 见 `app/build.gradle.kts`。

---

## 1. 硬约束（不可违反）

1. **纯个人 / 家用，不商用、不发布应用商店。**
2. **NAS 账号密码绝不入仓库。** 测试时只写进模拟器的 SharedPreferences 或 `/tmp` 脚本，
   用完即弃；`CrashLog.diagnostics()`（应用内崩溃诊断导出）**任何时候都不能导出密码**。
3. **每一轮改完必须把完整 APK 放到仓库根目录交付**，文件名带轮次与版本，
   **旧 APK 一律保留，不删不挪**（这是用户明确要求的可回溯约定）。
4. **所有"已修复"的结论必须有实测证据**：模拟器截图 + `uiautomator dump` 的 bounds，
   不能靠读代码推断。用户会逐页挑视觉不一致，也会审查 AI 的说法。
5. 破坏性行为（真删 NAS 文件、推送、改动共享状态）先确认；批量操作要有独立闸门，
   不能只靠一个"用户已同意"的推断开关。

---

## 2. 环境

| 项 | 值 |
|---|---|
| OS | Windows 10/11（构建在 Git Bash 里跑） |
| JDK | `C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot` |
| Android SDK | `C:\Users\Xingcong\AppData\Local\Android\Sdk`（`local.properties` 用正斜杠） |
| adb | `C:/Users/Xingcong/AppData/Local/Android/Sdk/platform-tools/adb.exe`（不在 PATH 上） |
| 模拟器 AVD | `tdashcam_phone`（1080×2400） |
| Gradle | `./gradlew`（wrapper 已在仓库里） |
| Node | 可用，用于解析 uiautomator XML、打补丁 |
| Python | **不可用**（WindowsApps 假壳，exit 49），别用 |

**Windows 坑（都踩过）：**

- 调 adb shell 带 `/data/...` 路径时必须 `MSYS_NO_PATHCONV=1`，否则被改写成 `C:/...`。
- `adb exec-out cat /data/local/tmp/x.xml > file` 同样会被改写，**每一条 adb 命令都要带前缀**。
- `adb shell uiautomator dump` 和 `exec-out screencap` 要**成对**：screencap 偶发返回上一帧，
  以 dump 的 bounds 为权威。
- `ffmpeg` 不存在。要竖屏测试视频就用 `adb shell screenrecord --time-limit 5 /sdcard/x.mp4`
  录音屏（竖屏设备录出来就是竖屏）。

---

## 3. 构建 / 测试 / 装机

```bash
cd "C:/Users/Xingcong/Documents/Qoder/2026-10-29/79e8bb2c"

# 只编译（改一行验证语法最快）
./gradlew :app:compileDebugKotlin

# 全量 JVM 单测（当前基线：448 tests / 0 failures / 8 skipped）
./gradlew :app:testDebugUnitTest
# 统计：解析 app/build/test-results/testDebugUnitTest/*.xml

# 打 APK
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 装机
ADB=C:/Users/Xingcong/AppData/Local/Android/Sdk/platform-tools/adb.exe
$ADB install -r app/build/outputs/apk/debug/app-debug.apk
$ADB shell monkey -p com.liangqing.photos -c android.intent.category.LAUNCHER 1
```

**出货流程**：把 `app-debug.apk` 复制到仓库根目录，命名
`两清-r<轮次>-<主题>-<versionName>.apk`，**不提交进 git**（.gitignore 已忽略 APK），
只保证文件在根目录。

---

## 4. 版本与产物

- `versionCode = 102`，`versionName = "0.44.0-liangqing"`（`app/build.gradle.kts`）
- 根目录已有：r68 ×3、r69～r106 共 42 个 APK（0.43.6/0.43.10 包被取代删除）
- r106 已于 2026-11-02 出货：`两清-r106-自动扫描节流-0.44.0.apk`（spec 第 100 条；
  A4 方案 A 冷启动扫描节流 + NAS 设置页「自动扫描」四档选项，真机实测节流生效）
- r104 已于 2026-11-02 出货：`两清-r104-选中动画照搬原版-0.43.12.apk`（spec 第 98 条；
  NAS 清单宫格勾选补 0.85 缩放动画+遮罩+左上圆勾，照搬相册页选中态）
- r103 已于 2026-11-02 出货：`两清-r103-NAS瓦片一行三个-0.43.11.apk`（spec 第 97 条；
  NAS 瓦片一行三个铺满格子（随屏宽自适应）+ 查看器比例跳变平滑；展示区实测已与本地一致——
  用户真机请确认已装 0.43.11）
- r102 已于 2026-11-02 出货：`两清-r102-NAS瓦片140dp换行-0.43.10.apk`（spec 第 96 条；
  用户拍板 NAS 瓦片 140dp + FlowRow 换行，废弃 r99 的 LazyRow 横滑）
- r101 已于 2026-11-02 出货：`两清-r101-查看器动画与动作栏统一-0.43.9.apk`（spec 第 95 条；
  四清单/隔离区查看器补 Genie 入场动画（MediaBrowser 回传卡片坐标）+ 批量动作栏统一到相册页形态）
- r100 已于 2026-11-02 出货：`两清-r100-查看器尺寸对齐-0.43.8.apk`（spec 第 94 条；
  用户反馈 NAS 竖图查看小一圈——远端条目尺寸三级上报撑开页面 + 本地视频页补全屏按钮）
- r99 已于 2026-11-02 出货：`两清-r99-NAS清单瓦片同构图集-0.43.7.apk`（spec 第 93 条；
  用户反馈 NAS 清单 UI 没改到——r93 FlowRow 补丁静默失败，改 LazyRow+140dp 与图集瓦片同构，截图实测）
- r98 已于 2026-11-02 出货（spec 第 92 条；远端页缩放 + U4 空态统一；U3/U5/U6 评估记录）
- 自动化定时任务已按用户指令关闭（2026-11-02）
- r98 已于 2026-11-02 出货：`两清-r98-远端缩放与空态统一-0.43.6.apk`（spec 第 92 条；
  B1 遗留的远端页双指缩放补齐 + U4 空态统一；U3/U5/U6 评估后记录不动理由）
- r97 已于 2026-11-02 出货：`两清-r97-查看器统一收官-0.43.5.apk`（spec 第 91 条；
  B1-4 手机独有页迁移 + MediaViewerOverlay 删除，查看器统一收官）
- r96 已于 2026-11-02 出货：`两清-r96-NAS独有与大小不同切统一查看器-0.43.4.apk`（spec 第 90 条；
  B1-3a 两远端清单页切统一查看器；手机独有页留待 B1-4）
- r95 已于 2026-11-02 出货：`两清-r95-隔离区切换统一查看器-0.43.3.apk`（spec 第 89 条；
  B1-2 隔离区切到统一查看器获得翻页；翻页交互需 NAS 连接未实测，待真机验收）。
- r94 已于 2026-11-01 出货：`两清-r94-查看器远端地基-0.43.2.apk`（spec 第 88 条；
  B1-1 查看器统一第一步：SwipeableViewerOverlay 支持 NAS 远端条目，调用点未切换、无行为变化）。
- r93 已于 2026-11-01 出货：`两清-r93-系统最近删除排查与隔离区重试-0.43.1.apk`（spec 第 87 条；
  系统最近删除排查定论 App 链路正常 + NAS 瓦片 100dp 对齐图集 + 说明文字边距 + 隔离区失败自动重试）。
- r92c 已于 2026-11-01 出货：`两清-r92c-图库三列与边距-0.43.0.apk`（spec 第 86 条已补；
  图库边距统一 16dp + NAS 清单一行三个 + 整理范围说明文字边距 + 隔离区计数回归修复）。
- r91 同日出货：`两清-r91-回收站竞态修复-0.42.7.apk`（spec 第 85 条；回收站「恢复后又出现」竞态修复：Mutex 串行化）。
- r90 同日出货：`两清-r90-删除方式迁移与文案-0.42.6.apk`（spec 第 84 条；彻底删除方式迁「浏览体验」组 + BottomSheet 对齐 + 两层流程文案）。
- r89 同日出货：`两清-r89-回收站删除方式设置-0.42.5.apk`（spec 第 83 条；回收站「彻底删除方式」设置，真机验证通过）。
- r88 同日出货：`两清-r88-回收站视频首帧-0.42.4.apk`（spec 第 82 条已补；
  回收站视频项用 MediaMetadataRetriever 取首帧+播放角标+占位底色，修「显示不全」）。
  单测基线 463 / 0 / 8。
- git 已可用（winget 装 2.56，全局身份 Xingcong <xingcong@local>）；每轮独立 commit。

---

## 5. 代码地图

### 5.1 业务主线（`com.liangqing.photos`）

| 文件 | 职责 |
|---|---|
| `app/NasPreferences.kt` | SharedPreferences 封装：`nasSyncEnabled`（未写过该键时回落到"已有凭据"）、`hasStoredCredentials`、`quarantineCount`(-1=未知) 等 |
| `app/NasSyncViewModel.kt` | NAS 同步页的状态机：开关、扫描、计划、积压恢复、隔离区计数、牌堆数据源 |
| `app/SyncCoordinator.kt` / `SyncPreview.kt` | 扫描编排与计划预览 |
| `app/QuarantineViewModel.kt` | 隔离区浏览 + 放回 |
| `app/CrashLog.kt` | 应用内崩溃记录与诊断导出（**不得含密码**） |
| `nas/` | `WebDavNasClient`、多状态解析、路径编码、`QuarantineRepository`、`NasScanner` |
| `sync/` | `SyncPlanner`（含 rebase / 积压 / 匹配率熔断）、`BacklogPlanner`、`SyncExecutor`、`DeletePipeline` |
| `phone/` | `PhoneMediaSource`（MediaStore 查询、视频净新增）、`PhoneScope` |
| `index/` | Room 特征缓存（实况/屏幕录制判定） |
| `cache/` | 积压结论的 discardable 缓存（scope key = endpoint\|shareName\|photosPath，6h 过期） |

### 5.2 新增的 NAS 牌堆/清单 UI

| 文件 | 职责 |
|---|---|
| `ui/NasDeckScreen.kt` | NAS 整理页：日期标题、三按钮（隔离区/设置/退出）、三层卡片堆、底部"N 张待整理"、`BOTTOM_TOGGLE_CLEARANCE = 92.dp` |
| `ui/NasDeckCard.kt` | NAS 卡片：**整图解码**（`prefixOnly = false`，曾因截断解码出现半张黑）、来源角标 + 上滑动作文案、两行元数据 |
| `deck/DeckMedia.kt` | `DeckDisposal.shortLabelFor()`、`DeckMetaText.linesFor()`（第一行日期，第二行"文件名·大小"） |
| `deck/NasGalleryRows.kt` | 图库"NAS 清单"四行的纯函数构建器（可单测） |
| `deck/DeckBulkGate.kt` | 批量处置闸门（熔断状态下只读） |
| `ui/NasSyncScreen.kt` | 同步设置页：顶部总开关，关掉后整页只剩开关；`onOpenGallery` 直接跳图库 |
| `ui/CollectionScreen.kt` | 四个清单页统一壳（返回箭头 + 左对齐标题 + 计数 + 视图切换） |
| `ui/MediaBrowser.kt` | 网格：`contentPadding 4dp` / 间距 2dp / 圆角 4dp（与相册页一致） |
| `ui/QuarantineScreen.kt`、`ui/QuarantineThumbs.kt` | 隔离区列表与缩略图 |
| `ui/MediaViewer.kt` | 清单/隔离区共用的全屏查看器（`MediaViewerOverlay`），带信息抽屉与视频控制栏 |

### 5.3 复用的 Tabula 组件（`com.tabula.v3`）

| 文件 | 说明 |
|---|---|
| `ui/components/MediaInfoSheet.kt` | **核心之一**：信息胶囊 `MediaInfoPill`、详情抽屉 `MediaInfoSheet`、**视频播放面 `VideoPlayerSurface`**（画面 + 自绘控制栏，不用系统 MediaController） |
| `ui/components/ViewerOverlay.kt` | 牌堆全屏查看器（图片缩放、翻页、入场动画、`readyForDismiss`） |
| `ui/components/SwipeableViewerOverlay.kt` | 另一种滑动查看器（同样接 `VideoPlayerSurface`） |
| `ui/components/CategorizedAlbumsView.kt` | 图集页：图集网格 + "NAS 清单"四行 + `NasGalleryRowItem` |
| `ui/components/AlbumCleanupScopePage.kt` | 整理范围页：时间/相册/类型三段筛选 + 模式切换（含 NAS 段） |
| `MainActivity.kt` | 全部路由与屏幕内容装配 |

### 5.4 规格文档（改需求的唯一依据）

- `docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`
  （约 1050 行，按编号逐条追加：60 = r73，61 = r73 对齐补充，62 = r73b；**r74 待补 63**）
- `docs/superpowers/specs/2026-10-30-history-drift-ux.md`

---

## 6. 功能现状（已验收的部分）

- **NAS 总开关**：关掉后同步设置页只留开关；图库不显示"NAS 清单"段；整理范围页不显示 NAS 段；
  重新打开时恢复缓存积压、自动探测连接。
- **四份清单并入图库**：NAS 独有 / 手机独有 / 大小不同 / 隔离区，数量实时（隔离区 PROPFIND 计数，
  失败保留旧值）。点任意一行进入对应清单页，视觉与相册页一致。
- **清单页**：`CollectionScreen` 统一顶栏，网格 4/2dp 与相册页像素级一致。
- **NAS 整理页**：`2023 Oct` 形式的月份标题 + `N/M` 计数；三按钮 隔离区/设置/退出；
  三层卡片堆（左右占位卡 `scale 0.90/0.95`、`translationX ±24dp`、`rotationZ ∓8f`）；
  底部只保留"N 张待整理"，与悬浮切换条不重叠（92dp 底部让位）。
- **隔离区**：只放回、可浏览缩略图、按类型/大小/时间筛选。
- **查看器**：图片缩放、长按 HDR/Live、视频自绘控制栏、详情抽屉（点开时整块上移不遮挡）、
  **视频看门狗**：8 秒无 `onPrepared` 且无 `onError` 时显示"视频打不开：文件可能是空的，或编码不受支持"。
- **地点**：已申请 `ACCESS_MEDIA_LOCATION` + `setRequireOriginal`（r67/r69），模拟器端到端已通。

---

## 7. r74（提交 `f5e31d0`，✅ 已出货 2026-11-01）

### 7.1 用户报障原文

> 竖屏视屏，查看具体信息，播放画面就会变小跑到左上角

含意：竖屏视频在查看器里点"详情"后，播放画面缩小并跑到左上角。

### 7.2 复现路径（已复现，模拟器）

1. 图库模式 → NAS 清单 → **隔离区**（2126 项）→ 点带 ▶ 的视频（`VID_20240713_195301.mp4`，竖屏 221 MB，NAS 远端流）
2. 视频播放后，点控制栏右侧"详情"
3. 旧版表现：画面缩成约半屏宽、贴左上角，右侧/下方大片黑（截图 `after.png`）

### 7.3 根因

`VideoPlayerSurface`（`MediaInfoSheet.kt`）里画面 Box 原本是 `fillMaxWidth() + height(videoHeight)`：

- 详情抽屉把可用高度压小（`bottomInset = 380.dp`）后，Box 变成"宽大于视频比例所需"，
- `VideoView` 在自己按比例重算尺寸时，内部 surface 默认锚定 **左上角**，
- 于是观感就是"画面变小 + 跑左上"。

### 7.4 改法（已提交）

`app/src/main/java/com/tabula/v3/ui/components/MediaInfoSheet.kt`

- 宽高都按视频比例精确算出：先按宽度算高，超出可用高度再按高度反算宽；
- 画面 Box 用 `width(videoWidth).height(videoHeight)`，View 比例与视频完全一致；
- Column 宽度 = `videoWidth`，**控制栏与画面同宽**，整块在剩余区域里居中。

```kotlin
var videoWidth = maxWidth
var videoHeight = maxWidth / videoAspect
if (videoHeight > availableHeight) {
    videoHeight = availableHeight
    videoWidth = availableHeight * videoAspect
}
```

这段是**所有查看器共用**的，改一处即覆盖 `ViewerOverlay` / `SwipeableViewerOverlay` / `MediaViewer`。

### 7.5 验证到什么程度

| 项 | 状态 |
|---|---|
| 编译 | ✅ 通过 |
| 单测 | ✅ 448 / 0 failures / 8 skipped |
| 布局块（控制栏与画面同宽居中、抽屉不遮） | ✅ 模拟器截图确认（`fix_after*.png`） |
| **画面正在播放 + 抽屉打开**的定格 | ✅ 2026-11-01 补拍通过：进度 00:05→00:11（抽屉打开期间仍在播），画面居中、比例 ≈9:16 正确、控制栏与画面同宽贴下方、抽屉自画面块下方展开不遮挡。注意远端流约 3 次里 2 次打不开（watchdog 文案），需重试到真正起播 |

### 7.6 接手后第一件事（✅ 已于 2026-11-01 全部完成）

1. 装 `app/build/outputs/apk/debug/app-debug.apk`（已在本地构建好）；
2. 按 7.2 的路径打开视频，**等画面真的在动**（进度条时间 > 00:00）再点"详情"；
3. 截图确认：画面仍居中、宽高比正确、控制栏贴着画面下方、抽屉在下方不遮画面；
4. 若通过 → 6 号逻辑不变，补 spec 第 63 条，出货
   `两清-r74-竖屏视频详情布局-0.38.2.apk`（**记得升 versionCode 68 / 0.38.2**），旧 APK 保留；
5. 若仍异常 → 下一步排查方向：`bottomInset` 变化时 `AndroidView` 内的 VideoView 是否
   需要强制重新 measure（可试 `key(bottomInset > 0.dp)` 包裹 AndroidView，但会重建播放器，
   代价是进度清零，慎用）；或给画面加一层 `SurfaceView` 的 `setZOrderMediaOverlay`。

---

## 8. 待办池与已知限制（2026-11-01 用户八点反馈后更新；每轮结束必须同步本节）

### 待办池（按优先级）

| # | 事项 | 说明 / 前置条件 |
|---|---|---|
| ~~A1~~ | ~~「经系统最近删除」清空后系统相册找不到~~ | ✅ r93（spec 87）模拟器 Android 16 实测定论：**App 链路正常**——系统确认弹窗出现、MediaProvider 36 条全部 Moving → `.trashed-*`、external.db 直读 is_trashed=1 共 38 条。默认 content query 排除 trashed 行属系统行为非 bug。真机没看到是小米相册「最近删除」展示入口差异（相册→最近删除），非 App 可控 |
| ~~A6~~ | ~~隔离区经常刷不出图片/数量~~ | ✅ r93（spec 87）refreshQuarantineCount 失败后 5s/15s 两次退避自动重试，网络抖动/NAS 未就绪可自愈 |
| **B1** | **U2 查看器统一（进行中，子步推进）** | **B1-1 ✅ r94（spec 88）**：SwipeableViewerOverlay 打通 NAS 远端条目地基（remoteItems/RemoteViewerPage，图片两级加载+视频鉴权播放面+远端信息面板），调用点未切换。**B1-2 ✅ r95（spec 89）**：隔离区入口已切统一查看器（整列表 remoteItems 传入获得翻页；RemoteViewerPage 升三级加载到 2048 原图级；翻页需 NAS 连接未实测，待真机验收）。**B1-3a ✅ r96（spec 90）**：NAS 独有、大小不同两页已切统一查看器。**B1-4 下一步**：手机独有页（本地 content URI）迁移——RemoteViewerEntry 需补本地 URI 分支——之后删除 MediaViewerOverlay。远端页暂无双指缩放（手势移植是后续子步） |
| A2 | 真机端到端验收（原 #12） | **大部分完成** 2026-11-02（spec 99/100）：0.43.12 实测 NAS 瓦片/勾选动画/远端查看器全通过；0.44.0 实测扫描节流生效。剩余：镜像删除完整流程需用户手动走一遍 |
| A3 | 积压清理与熔断恢复验收（原 #17） | 需一次成功的真实扫描（模拟器 0 字节素材导致 0% 匹配率，必然熔断） |
| ~~A4~~ | ~~自动扫描的节流~~ | ✅ r106（spec 100）用户拍板方案 A：默认间隔 15 分钟（可设 每次都扫/15/30/仅手动），手动刷新永远立即扫；真机实测节流生效。B（ETag 增量）待评估极空间支持后再说 |
| ~~A5~~ | ~~系统相册行并入手机图集段~~ | ✅ 2026-11-01 真机实查（23127PN0CC：照片 2.85 万/57 相册、视频 601/17 相册）：图库现状即"大相册铺行 + 小相册收进其他相册卡"，无需改码。501 是模拟器历轮测试残留 |

### UI/交互不统一审计（2026-11-01 代码审；~~删除线~~ = 已修）

| # | 问题 | 状态 |
|---|---|---|
| ~~U1~~ | ~~两种蓝色混用（0xFF007AFF / 0xFF0A84FF）~~ | ✅ r85 统一为 0xFF007AFF（23 处） |
| ~~U2~~ | ~~两种查看器~~ | 🔜 B1 下一轮主项 |
| ~~U3~~ | ~~删除确认方式不同~~ | ⏸ 不统一：系统弹窗是 MediaStore 删除的平台要求，NAS 直删用自定义弹窗，语义本就不同（r98 评估） |
| ~~U4~~ | ~~空态样式四种~~ | ✅ r98（spec 92）EmptyStateView 统一四处 |
| U5 | 字号硬编码无 Typography token（AlbumViewScreen 21 处、DeckScreen 14 处） | 暂缓：零视觉收益的机械替换，回归风险大于收益（r98 评估），留给专门一轮 |
| ~~U6~~ | ~~缩略图管线不同~~ | ⏸ 维持：数据源本质不同（本地 content URI vs WebDAV URL），统一无收益（r98 评估） |

### 建议清单（用户⑥⑦的答复，按性价比排序；~~删除线~~ = 已做，见对应 spec 条目）

1. **NAS 扫描节流与增量**：全库递归 PROPFIND 每次都打全量；极空间支持 If-Modified-Since / ETag 的话可做增量对比，扫描时间能降一个量级。
2. ~~**隔离区批量放回**：并行 + 失败汇总~~ ✅ r79（spec 68）。
3. **牌堆支持"跳过"手势**：犹豫的卡没有"先放着"的出口，只能删或归；加个左滑轻扫=跳过。
4. ~~**NAS 清单空态引导**：空态带"重新扫描"直达按钮~~ ✅ r79（spec 68）。
5. **代码层**：DeckScreen.kt 已 3000+ 行，批次/清理/NAS 三套状态机混一个文件，建议拆分；CategorizedAlbumsView 同理。
6. **回收站恢复流**：回收站已有排序，可补"按来源相册分组"。
7. **实况/屏幕录制深扫**：整理范围、四清单页、相册详情页都已接入 mediaFeatures；图库大网格尚未接。

### UI/交互不统一审计（2026-11-01 代码审）

| # | 问题 | 影响 | 修复难度 |
|---|---|---|---|
| U1 | **两种蓝色混用**：0xFF007AFF（iOS 浅色蓝，TabulaV3 全套用）vs 0xFF0A84FF（iOS 深色蓝，两清新增代码用）。同一 App 里按钮、链接、选中态的蓝微微不同 | 全局观感 | 低：统一成一个常量 |
| U2 | **相册详情页查看器与 NAS 清单查看器不同**：相册用 SwipeableViewerOverlay（翻页/缩放/Genie 入场/视频播放），NAS 四页用 MediaViewerOverlay（单项查看/信息抽屉/视频控制栏）。同一 App 两种查看体验 | 中 | 高：两套架构不同 |
| U3 | **删除确认方式不同**：相册页删走系统权限弹窗（NeedsPermission），隔离区删走自定义确认弹窗 | 低 | 中 |
| U4 | **空态样式不统一**：四清单页空态有"清除筛选"链接，相册详情页有"这个筛选下没有内容"，回收站是"空空如也"图标+文字，整理范围是文字说明。四种风格 | 低 | 低 |
| U5 | **字号无设计令牌**：字号硬编码散布各文件（AlbumViewScreen 21 处、DeckScreen 14 处、CollectionScreen 6 处），无统一定义 | 维护成本 | 中：建 Typography token |
| U6 | **回收集与隔离区缩略图管线不同**：回收站用本地 content:// URI 走 Coil，隔离区用 WebDAV 走手写管线。同一 App 两套加载逻辑 | 维护成本 | 中 |

### 已知限制

- **NAS 远端视频流在模拟器上不稳定**（221 MB / WebDAV Range），真机没验证过流畅度。
- 牌堆/网格里的 NAS 视频只显示首帧，不在卡片内播放。
- 模拟器素材大量是 0 字节（`TeslaCamR168/SentryClips/*` 与我人为替换的文件），
  **"视频打不开：文件可能是空的"在这个环境里是预期现象**，不代表真机问题。
- 图库"其他相册"列表（501 项）在模拟器上滚动偶发回弹到旧位置，属于列表刷新时序，未修。

---

## 9. 模拟器验收 SOP（避坑，按顺序做）

```bash
ADB=C:/Users/Xingcong/AppData/Local/Android/Sdk/platform-tools/adb.exe

# 1) 这个 AVD 的宿主 App 会不停抢前台，必须先禁掉
MSYS_NO_PATHCONV=1 $ADB shell "pm disable-user --user 0 com.tdashcam.studio"
#   注意：它被禁后有时会把我们的 App 一起"停用"，出现
#   "Activity class ... does not exist" → 补一条：
MSYS_NO_PATHCONV=1 $ADB shell "pm enable com.liangqing.photos"

# 2) 启动
MSYS_NO_PATHCONV=1 $ADB shell monkey -p com.liangqing.photos -c android.intent.category.LAUNCHER 1

# 3) 每次验证都成对取证据（dump 是权威，截图是辅助）
MSYS_NO_PATHCONV=1 $ADB shell uiautomator dump /data/local/tmp/d.xml
MSYS_NO_PATHCONV=1 $ADB exec-out cat /data/local/tmp/d.xml > d.xml
$ADB exec-out screencap -p > shot.png
#   d.xml / shot.png 用完及时删除，不要留在仓库里

# 4) 解析节点（python 不可用，用 node）
node -e "
const d=require('fs').readFileSync('d.xml','utf8');
const re=/<node[^>]*?>/g;let m;
while(m=re.exec(d)){const s=m[0];const t=(s.match(/text=\"([^\"]*)\"/)||[])[1];
const b=(s.match(/bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"/)||[]);
if(t)console.log(t,b[1]+','+b[2]+','+b[3]+','+b[4])}"
```

**造测试素材的常用手法**（都只在模拟器上做，别碰真机）：

- 竖屏视频：`adb shell screenrecord --time-limit 5 /sdcard/x.mp4`，再 `cp` 到目标路径并广播
  `MEDIA_SCANNER_SCAN_FILE`。
- 把 0 字节的占位视频替换成能播的：`cp` 覆盖后广播扫描，App 杀掉重启。
- 模拟器上"图库/相册"只统计图片，视频要从 **隔离区列表** 或牌堆进入查看器。

---

## 10. 与用户协作的约定（很重要）

1. **中文交流**；实现类需求给结论 + 证据（截图/命令输出），不要长篇解释。
2. **他会审查输出**：不要用"应该/大概"下结论；没实测就直说没实测。
3. **不要为每一步请示**：能按顺序自己推完就推完；停下来时要说明这是"改完+验完"的预算边界，
   而不是等他确认；**不交半改的包**。
4. **视觉一致性高于局部美观**：新页面复用既有构件（`SettingsItem`、`SystemBucketRow` 等），
   内边距只给一次；单个页面的需求常被他升级成"全局一致"。
5. **改样式的验收要 computed/tested 证据**：截图 + bounds，不能只看状态变量。
6. **破坏性行为给可见开关**，别替他推断；批量操作另设闸门。
7. 每轮结束：**全量 APK 放根目录（旧的不删）+ spec 追加条目 + 一句话总结 + 更新本交接清单（第 4/8 节，用户 2026-11-01 追加约定）**。

历史偏好记忆（Qoder 的 auto-memory，切到 zcode 后可以手工带走）：
- `C:\Users\Xingcong\.qoder-cn\memory\MEMORY.md`（用户级）
- `C:\Users\Xingcong\.qoder-cn\projects\C--Users-Xingcong-Documents-Qoder-2026-10-29-79e8bb2c\memory\MEMORY.md`（项目级）

---

## 11. 安全与隐私

- 仓库里**没有任何** NAS 凭据；凭据只存在于模拟器 `SharedPreferences` 里。
- WebDAV 必须用**未掩码账号名**（SMB 里显示的 `136XXXXXXXXX` 是掩码，填了会 404）；
  中文路径逐段 URL 编码；服务器支持 Range。
- 隔离区根路径可配置，当前默认 `临时备份/图片暂存/_liangqing_quarantine/<年>/<相册>/`。
- `CrashLog.diagnostics()` 导出诊断时**必须**过滤密码字段（已有单测 `CrashLogTest` 守着，别破坏）。

---

## 12. 接手建议顺序

1. 跑 `./gradlew :app:testDebugUnitTest`，确认 459 绿（0 失败 / 8 跳过）；
2. 看第 8 节待办池：下一轮首选 **A1 手机图集详情页对齐**（用户 2026-11-01 反馈的③后半）；
3. spec 逐条追加到 `docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`（最新条目 66）；
4. 注意第 9 节 SOP 的 Windows 坑：本机默认 shell 是 cmd（非 Git Bash），`tail`/`sleep`/`timeout` 不可用，
   延时用 `ping -n N 127.0.0.1 >nul`，中文输出让 node 写 UTF-8 文件再读；adb 需 `-s emulator-5554`
   （真机 e152f205 可能同时在线，绝不碰它）。
