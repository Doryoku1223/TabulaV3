# 两清（LiangQing）交接文档

**换手第一屏（新 agent 先读这 6 行，再按 §12 走）**

1. **这是什么**：个人用 Android 相册整理 App（`com.liangqing.photos`，代码基底 `com.tabula.v3`），手机滑动整理 + 删除双向镜像到家里极空间 NAS（WebDAV）+ 隔离区可放回。
2. **他是谁**：唯一用户 + 唯一验收人。中文交流；会逐页挑视觉不一致；会审查你的输出——**没实测就直说没实测，"已修复"必须带截图 / bounds / 像素**。
3. **现在在哪**：**276 / 0.54.28-liangqing**，GATE **942/0/0/8**，模拟器装 276、浅色，**真机仍 262（263–276 未装，无线调试不在线）**。最近两轮：**r304 远端查看器手势 + 回收站列表补删除时间**（NAS 独有/大小不同/隔离区三页接上滑下滑，提示条文案参数化；顺带修掉「忽略后清单不刷新」的长期真 bug）；**r305 `LqColor` 页面级 token 化**（170 处深浅三元式聚成 14 个角色 token、143 处替换；除两个已拍板归一的角色外**逐位等价**，无计划外观感变化）。**U4 与 token 化均已销账**；仍是欠账的是 U2 图库卡顿（需真机 gfxinfo 基线）、B1 真机补装、B7 两处远端手势补验、A9 三页深色底待拍板。细节 §0.1 + §13，欠账 §0.2 + §8。
4. **每轮的固定动作**：改 → 七件套收尾（§3 末尾：单测 / 抬版本 / spec / HANDOFF / APK 到根目录 / aapt2 核对 / dexdump / 深浅截图 / commit）。**旧 APK 一律不删。**
5. **三条红线**：NAS 凭据不入仓库不入日志（**别 cat `shared_prefs/liangqing-nas.xml`**）；真机照片一律不碰、删除类实验只动自建 `lq-*` / `zz-lq-*` 探针；**模拟器绝不 `-wipe-data`**。
6. **最容易翻车的一条**：引用本文档里任何"某处仍是坏的 / 某个数字是 X"之前，**当场重新量一次**（r265 就吃过这个亏，见 §10 第 16 条）。

> **📄 换手速览（历史，只当索引）**：`docs/handoff-20261108-0631.md`（r271–r273）、`docs/handoff-20261108-0744.md`（r275）—— 两份的「当前事实」都已过时，别从那里取数字。**`docs/HANDOFF.md` 是唯一真相源。**
> **最新动态（r305 · 已出货 276 / 0.54.28-liangqing）**：**`LqColor` 页面级 token 化收官** —— 全 App 散着的 **170 处** `if (isDarkTheme) X else Y` 聚成 **14 个角色 token**（`background`/`card`/`cardElevated`/`fillOnCard`/`fillStrong`/`primaryText`/`divider`/`controlTrack`/`inputFill`/`elevatedControl`/`onElevatedControl`/`actionSurface`/`onActionSurface`/`inverseSurface`），**143 处 / 33 文件**换成调用（`git diff` 34 files、+222/−131）。口径是「**除两个拍板归一的角色，其余逐位沿用旧值**」⇒ 只有 `primaryText`（19 处 `CatBlack #1A1A1A`、`1C1C1E` → 纯黑）与 `background`（1 处 `WarmWhite #FAF9F7` → `#F2F2F7`）会变色，其余 12 个 token 与旧字面量**逐位相等**，所以没有计划外观感变化。新增 `LqColorTokenTest` **12 条**把拍板钉死（含「不得等于 WarmWhite/CatBlack」的反向断言）。⚠️ 中途踩坑：替换脚本把 `LqColor.kt` 自己的函数体也换了 ⇒ 14 个 token 变自递归，已回填 + 加「跳过定义文件」护栏 + 自检断言。余 **24 处**未 token 化（半透明 10 / 一次性单例色 7 / 选中反色胶囊 2 / 非颜色分支 5），逐条写明理由。GATE **942/0/0/8**、包内 **276/0.54.28**、dex 最高 `AlbumViewScreenKt` **238**；模拟器深浅双主题共 10 张截图全过（含相册列表模式、弹窗、整理范围），FATAL/ANR **0**。⚠️ **留一处待拍板**：引导/须知/个性化三页的 `onboardingBackground` 深色仍是 `#1A1A1A`（非纯黑），与「深背景纯黑」相抵，属 r271 有意为之 ⇒ 见 §0.2-A9。详 spec 305。
> **上一轮动态（r304 · 已出货 275 / 0.54.27-liangqing）**：**U4 远端查看器手势落地 + 回收站列表补删除时间**（用户回归「请继续」；真机离线挡住 B1、U2 要真机 gfxinfo ⇒ 取唯一可落地项）。开工前按硬规矩三问并拿到拍板：**远端下滑 = 忽略/放行**（不是恢复）、**隔离区上滑 = 松手即删**（不加二次确认）、**回收站列表副标题 = 补删除时间**。① 提示条文案/配色/图标此前**写死**在 `SwipeableViewerOverlay`（`:742/:769`）⇒ 新文件 `ViewerSwipeHints`（68 行）三套语义 `Local` / `NasQuarantine`（金黄「松手移入隔离区」+ 灰「松手忽略这一项」）/ `Quarantine`（红「松手彻底删除」+ 蓝「松手下滑还原」），组件增 `swipeHints` 默认 `Local` ⇒ **既有 7 个调用点零改动、观感逐像素不变**。② 三页接线：NAS 独有 / 大小不同（**复合键 `nasKey|phoneKey`**，回调 `substringBefore('|')`）/ 隔离区；`onDeleteEntry` 仍接 `canCleanUp` 熔断闸（熔断时按设计不出提示条）。③ **顺手修掉空区间崩溃隐患**：`coerceIn(0, total-1)` 在列表被处置空时抛 `IllegalArgumentException` ⇒ 抽 `ViewerSwipePolicy.initialPage` + 零条目守卫（删空自动收起，不留黑壳），+2 单测。④ **揪出并修掉一个长期真 bug**：`ignoreIdentities` 只改 `state` 不改 `proposed`，而 `currentBacklog` 首读 `proposed?.backlog` ⇒ 忽略后清单纹丝不动（设备实测 228 项不变）；新增 `BacklogReport.hidingIgnored` 覆盖缓存态 + `applyIgnored` 双路，修后 **227→226**、查看器页码同步 `26/226`，+2 单测。⑤ 新增纯函数 `RecycleRowLabel`（46 行）给回收站列表行补 `MM-dd HH:mm`，**2000 年门槛**挡住迁移时补的假时间戳（`index+1`），+5 单测。GATE **930/0/0/8**（921+9）、包内 **275/0.54.27**、根目录 `两清-r304-远端查看器手势与回收站时间-0.54.27.apk`（69,356,957 B）、18 dex 最高 **239 不变**。设备（模拟器 275 + mock NAS）：三页四条提示条全部目视通过；隔离区上滑真删（PROPFIND 2→1）、下滑还原（MOVE 回原路径 + 查看器自动收起）、回收站深浅双主题带时间；FATAL/ANR **0**。⚠️ **未验**：大小不同页（模拟器 0 项已熔断）、NAS 独有上滑隔离的实际执行（`matchRate 0 < 0.8` 被 `canCleanUp=false` 设计性挡住）。环境插曲：模拟器三次 SIGSEGV（`opengl32sw` 加载失败，崩在宿主窗口合成路径），`-no-window` 后自愈、未 wipe-data。详 spec 304。
> **上一轮动态（r303 · 已出货 274 / 0.54.26-liangqing）**：**用户四项 UI 报障一轮销完**。① 宫格/列表切换图标太大 ⇒ `ViewModeToggle` 增 `iconSize: Dp = 20.dp`，`ModeIcon` 在 `iconSize × 0.83` 内盒绘制（Material 字形自带光学留白），点击区仍 34dp，**7 页一处改零调用点改动**；相册页先试 24dp（52px）仍偏大 ⇒ 回落 20dp，设备实测字形 52×52 → **44×44 px**，与同行「⋯」11×41 px 齐平，回收站同为 44×44（排序 29×39 / 分组 43×35）。②③④ 滚动条随页同步 + 端点收进半行 + 行程太矮：新增纯函数 `ScrollbarProgress.fraction`（分母 `total - visible`，`itemHeight<=0`/`total<=visible` 归零防除零，7 条单测）；`MonthTimelineRail` 增 `progress`，拇指位移走 `Modifier.offset { IntOffset(...) }` **layout 阶段**读取（逐帧跟手，不靠重组）+ `rememberUpdatedState`；`AlbumViewScreen` 用 `railItemHeightPx`（取 `t-*` 图片行，绕开矮的 `h-*` 分组标题）/`railProgress`/`railHalfRow`，rail 的 `padding` 从写死 `60/240dp` 改成**内容 padding + 半行高**；`CollectionScreen` 同样接 `progress`（那里 rail 两模式都显示，保留模式判断）。**中途发现**：`AlbumViewScreen` 的 rail 只在宫格分支渲染（r278 起），我加的「列表模式也同步」分支不可达 ⇒ 已收掉。GATE **921/0/0/8**（914+7）、包内 **274/0.54.26**、根目录 `两清-r303-滚动条同步与图标收敛-0.54.26.apk`（69,340,573 B）、18 dex 最高 **239 不变**。设备（模拟器 274，浅+深）：拇指浅色顶部 **473..608**（首行中线 ≈470）↔ 滚到底 **1855..1986**（末行中线 ≈1989），深色 rail 灰白胶囊清晰可见；探针相册 `zzr303` 已删净（含媒体索引）。⚠️ `CollectionScreen` 的 rail progress **无设备目视**（模拟器 NAS 清单 0 项）。详 spec 303。
> **上一轮动态（r302 · 已出货 273 / 0.54.25-liangqing）**：**D 组 dormant 清理**（真机仍离线、U2 要真机基线、U4 涉 NAS 删除红线 ⇒ 选本轮唯一可安全落地的事项）。删 **`ui/screens/SystemAlbumViewScreen.kt`（1047 行）** + **`com/liangqing/photos/ui/SystemAlbumSelectionPolicy.kt`（45 行）及其 7 条单测** + `AlbumDialogs.kt` 文末 **`AlbumDeleteConfirmDialog`（109 行，r298 换新流程后无调用）** + **`AppScreen.SYSTEM_ALBUM_VIEW` 枚举值/`parent` 映射**；`MainActivity` 删 import、`selectedBucketName` 状态、`systemAlbumViewContent` 整块（60 行）与 `when` 映射分支，`onSystemBucketClick = { }`（形参链保留，注释指 r302）。**刻意没动**：`CategorizedAlbumsView` 的 `systemBuckets`/`onSystemBucketClick` 形参与 `if (systemBuckets != null)` 段、`DeckGalleryGrid` 的 `systemBuckets = null`（r299 拍板不渲染）、`AlbumManager` 的手机图集构建（**数据源仍在用**，不能一并删）。GATE **914/0/0/8**（921 − 被删策略 7 条，无新增 skip）、包内 **273/0.54.25**、根目录 `两清-r302-D组dormant清理-0.54.25.apk`（69,324,185 B）；APK 内 `SystemAlbumViewScreenKt` **0 命中**，18 dex 最高仍 **`DeckScreenKt` 239**。设备（模拟器 273）：图库 7 个图集（无系统相册段）→ Camera 相册页「1 张照片 · 4 个视频」→ 返回回图库 → 回收站「6 项待处理」，FATAL/ANR **0**。非 UI 改动，未做双主题截图。详 spec 302。
> **上一轮动态（r301 · 已出货 272 / 0.54.24-liangqing）**：**回收站删除弹窗三层→两层（r298 第 2 项，用户「就按照推荐的来」拍板方案 A）**。删掉 `MainActivity` 里重复的全局去向 `AlertDialog`（`pendingTrashChoice` 状态一并删除），三个入口统一在**页面层**确认一次后直接进系统框：单张 3→**2**、批量 2→**2**（本轮补齐页面层，此前它没有）、清空 3→**2**；文案收进纯函数 `TrashConfirmCopy`（`DESTINATION` / `FREE_SPACE` / `singleBody` / `batchTitle` / `batchBody` / `clearBody`），清空仍保留 r147 分相册明细，「要真正释放空间还得去系统里再删一次」这句并入页面层。TDD 6 条先红后绿（915→**921/0/0/8**）、包内 **272/0.54.24**、dex 18 文件最高 **239 不变**（`RecycleBinScreenKt` 0x149 / 新文件 `TrashConfirmCopy` 0x19）。设备（模拟器 272）：清空 7 项→页面弹窗明细 2+2+3 守恒→确认后**直接**系统框（无中间层）→ Deny→7 项原样；批量长按 1 项→页面弹窗「（1 项）」→系统框→Deny；单张查看器 3/7→页面弹窗新文案→系统框→**Allow 真删探针 `zz-b1.jpg`**→账本 7→6、查看器 3/6、FATAL 0；深色清空弹窗截图齐备。详 spec 301。

> **文首只保留最近五轮动态（r301–r305）**；更早的文首动态在 `docs/HANDOFF-存档-2026-11-07.md`「文首旧动态（r271–r292）」与 `docs/HANDOFF-存档-2026-11-09.md`「D. 文首旧动态（r300→r293）」；逐轮细节看 §13 与 spec。
> **最后更新：2026-11-09 18:45 · r305 已出货（276 / 0.54.28-liangqing）** · 最新包 `两清-r305-LqColor全页token化-0.54.28.apk` · GATE **PASS 942/0/0/8** · spec **第 305 条** · 模拟器装 276、浅色；**真机仍 262，263–276 未装**。本轮 **`LqColor` 页面级 token 化**：170 处深浅三元式聚成 14 个角色 token、**143 处 / 33 文件**换成调用；口径「除 `primaryText` 与 `background` 两个拍板归一的角色，其余逐位沿用旧值」⇒ 无计划外观感变化。新增 12 条 `LqColorTokenTest` 钉死取值。深浅双主题 **12 张**截图全过、FATAL/ANR 0。⚠️ **留一处待拍板**：引导三页深色底仍是 `#1A1A1A`（§0.2-A9）；B1/B7/U2 仍卡真机。详 §4 / §8 / §13。
> **r262 及更早的逐轮速记已整段搬到 `docs/HANDOFF-存档-2026-11-07.md`**（原样保留，内含若干已被推翻的旧结论，**别从那里取事实**）。当前事实只看：§0.1 速览 → §0.2 未完成项总表 → §8 待办池 → §13 本轮细节。
> 仓库根目录：`C:\Users\Xingcong\Documents\Qoder\2026-10-29\79e8bb2c` · 分支 `master`
> 版本：**`versionCode = 276`，`versionName = "0.54.28-liangqing"`**（`aapt2 dump badging` 包内实测，见 3.1）· 最新包 `两清-r305-LqColor全页token化-0.54.28.apk`（69,356,957 B，md5 `61a631c5bc427f4eaf00c5cf12c2fa41`）
> 单测基线：**942 tests / 0 failures / 0 errors / 8 skipped**（r305 新增 12 条 `LqColorTokenTest`：把 22:0x 拍板的取值钉成断言，含「不得等于 `WarmWhite`/`CatBlack`/`1C1C1E`」的反向检查；930 + 12 = 942）· spec 已追加到 **第 305 条**（`docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`）
> dex 寄存器（每轮出货前重跑 dexdump，别引用旧值；**口径是 dexdump 打印的 4 位十六进制原值**，别转成十进制）：**最高 `AlbumViewScreenKt` 238**（距离 255 余 17，r305 全量重跑；本轮改过该文件，三元式换静态调用后寄存器分配变了）、`DeckScreenKt` **234**（r304 曾 239）、`DeckGalleryGridKt` 221、`MonthDrilldownPickerKt` 214、`CollectionScreenKt` 208、`CardStackKt` 204、`CategorizedAlbumsViewKt` 163、`NasDeckScreenKt` 163、`RecycleBinScreenKt` 149、`CollectionPagesKt` 83、`QuarantineScreenKt` 86、`SwipeableViewerOverlayKt` 121、`LqColor` 9
> dex 体量口径（**r296 起统一**）：`classes*.dex` 里 `Class descriptor` 行计数 + 各 dex 字节合计 ⇒ r298 = **30,049 类 / 67,217,836 字节**（18 dex；r297 为 30,049 / 67,217,108）。⚠️ 历史条目写的「28,7xx 类 / 233,69x,xxx 字节」是另一套口径，**别再混用**
> 设备：**真机 Xiaomi 14（23127PN0CC / Android 16）= 262**（263–276 全未装；无线调试掉线）、**模拟器 `tdashcam_phone` = 276**，浅色。⚠️ mDNS 只剩陈旧记录 ⇒ 手机端重开无线调试；端口每次重连都变：先 `adb mdns services` 取当前 `_adb-tls-connect._tcp` 的 `IP:端口` 再 `adb connect`；`192.168.6.232:5555`（X4-50）是外部设备，**按规矩不装两清**。⚠️ **模拟器 GPU 坑（r299 自愈）**：AVD `hw.gpu.enabled=no`+`mode=auto` 会触发 SurfaceFlinger `RenderEngine` SIGABRT 启动循环（花屏+ANR）；恢复用 `adb emu kill` 后以 `-gpu swiftshader_indirect` 重启（**绝不 `-wipe-data`**），详 spec 299。
> mock NAS：`node tools/mock-nas/server.mjs 8645`（判死活必须 `curl --noproxy '*'`，本机有 `HTTP_PROXY`）；宿主 `com.tdashcam.studio` 按 §9.1 禁用。

---

## 0. 一句话说明

**两清**是一个纯个人使用、不商用的 Android 相册整理 App：在本机滑动整理照片/视频，
并把"删除"双向镜像到家里极空间 NAS（WebDAV），另有隔离区可逐项放回。

包名 `com.liangqing.photos`，代码基底来自 TabulaV3（保留 `com.tabula.v3` 包）。
Kotlin + Jetpack Compose + Room + Coil，`minSdk 31` / `targetSdk 36`。

**用户是唯一用户 + 唯一验收人**，不做产品化、不上架。他对视觉一致性要求极高，会逐页挑差异。

### 0.1 换手速览（新 agent 第一个 10 分钟）

> ⚠️ 本段 **2026-11-09 r304 出货后重写**；任何数字在引用前按 §10 第 16 条当场重量。

**现在在哪**：**`versionCode 276` / `0.54.28-liangqing`**、GATE **942/0/0/8**、spec 到 **第 305 条**、工作区干净（HEAD `4697aca` = r305 出货提交）。**模拟器 `tdashcam_phone` 装 276（浅色）；真机 Xiaomi 14 仍是 262**（263–276 全没上车，无线调试掉线，`adb devices` 只剩 emulator-5554）。**没有半成品、没有改到一半的重构**。

**最近三轮（细节见 spec 与 §13 顶部三条）**：
- **r305 `LqColor` 页面级 token 化**（一致性收尾）：37 个文件里 **170 处** `if (isDarkTheme) X else Y` 聚成 **14 个角色 token**，其中 **143 处 / 33 文件**换成 `LqColor.background(dark)` 这类调用（`git diff` 34 files、+222/−131）。口径是「两个拍板归一的角色（`primaryText` 纯黑白、`background` 深纯黑/浅 `#F2F2F7`）会变色，其余 12 个 token **与旧字面量逐位相等**」⇒ 没有计划外的观感变化。余 24 处未 token（半透明 / 一次性单例色 / 选中反色胶囊 / 非颜色分支），逐条写进 spec 305。新增 12 条 `LqColorTokenTest` 把取值钉死。
- **r304 远端查看器手势 + 回收站删除时间**（U4 销账）：提示条文案/配色/图标从写死改成 `ViewerSwipeHints` 三套语义（`Local` / `NasQuarantine` / `Quarantine`），默认值保既有 7 个调用点零改动；NAS 独有 / 大小不同 / 隔离区三页接上滑下滑；顺带修 `coerceIn(0,-1)` 空区间崩溃隐患（+零条目自动收起）与「忽略后清单不刷新」的长期真 bug（`ignoreIdentities` 不改 `proposed`）。
- **r303 浏览页滚动条 + 切换图标**（用户四项 UI 报障）：`ViewModeToggle` 图标按 20dp 绘制、字形 52→44px 与「⋯」41px 齐平（7 页共用）；`MonthTimelineRail` 增 `progress`，拇指在 layout 阶段 `offset{IntOffset}` 逐帧跟手；rail 行程由写死 60/240dp 改「内容 padding + 半行高」，实测顶部 473px ↔ 底部 1855px，端点落在首/末行中线。

**真正的欠账（按优先级）**：
1. **真机补装 276 + 目视**：真机停 262，B1 清单在 §0.2-B（含 r294 的「文件日期」/ 时间轴、r279–r305 全部界面改动）。
2. **U2 图库进浏览页卡顿**：需真机 `dumpsys gfxinfo` 基线，模拟器复现不了。
3. **B7 两处远端手势补验**：大小不同页（模拟器熔断 0 项）、NAS 独有上滑隔离执行（mock `matchRate` 不够）。
4. **r304 的两处真机补验**：大小不同页的远端手势（模拟器熔断 0 项）、NAS 独有上滑隔离的实际执行（mock 素材 `matchRate` 不够）。
5. 等用户拍板的 A3 / §0.4 的 #3/#6/#7/#9/#10 —— **不要代选**。（**A5 / A6 已于 r304 销账**：A5 补删除时间已落地；A6 白底在 r298 就去掉了，§0.2 里那条是漏改的过时条目。）

**文档地图（哪份可信）**：

| 文件 | 角色 | 可信度 |
|---|---|---|
| `docs/HANDOFF.md`（本文） | 唯一事实源：现状 / 欠账 / 约定 / 环境坑 | ✅ 只信这里与 §13 |
| `docs/superpowers/specs/2026-10-29-…-design.md` | 需求原文 + 逐轮实现记录（第 1–303 条） | ✅ 改需求前必读；数字可能过时 |
| `docs/HANDOFF-存档-2026-11-07.md` / `-2026-11-09.md` | 历史轮次、旧动态、旧出货条目 | ❌ 只当考古，**部分结论已被推翻** |
| `docs/*PLAN*.md` / `*-prototype.html` / `DRAG-SELECT-…` | 提案与可点原型（r301 等） | ⚠️ 提案，不是规范；落地结果以 spec 为准 |
| `.workbuddy/skills/liangqing-dev/gate.sh` | 编译 + 全量单测 + 版本核对门禁 | ✅ 每轮必跑 |

**高频教训（全文在 spec 与 §0.3）**：月历手势三态与视频封面 `BitmapFactory` 坑（spec 223）；「界面截图」PNG 会与实机 UI 1:1 混淆——唯 pull 文件看内容定案；uiautomator dump 幻影缓存三演——先核对进程时间戳；注入坐标 ×1.187；**所有列表必须过滤回收站，否则软删项复活（r247 实证）**；参数打包死字段回归——调用方不填/读取点不用＝编译器不报错，删代码先 `git log -S` 考古；**Compose 局部 `remember` 在「点击→异步加载→重组」里会丢状态，要保留的展开态提到 ViewModel（r272 实证）**；**删顶层声明别用大括号计数，Compose 字符串模板 `${...}` 会把计数算歪（r273 实证）**；**接取消用 `suspendCancellableCoroutine.invokeOnCancellation`，`Job.invokeOnCompletion` 等的是「完成」（r274 实证）**；**`onSizeChanged` 驱动的尺寸状态首组合必为 0，依赖它的 `coerceIn`/除法必须先判零（r286/r289 两次 P0 实证）**。

**环境两个高频坑**：模拟器 GPU（`hw.gpu.enabled=no`+`mode=auto` 触发 SurfaceFlinger `RenderEngine` SIGABRT 启动循环）用 `adb emu kill` 后以 `-gpu swiftshader_indirect` 重启，**绝不 `-wipe-data`**；模拟器会自己安静退出（graceful shutdown + saving snapshot），同法重启，数据不丢。

### 0.2 未完成项总表（交接重点，2026-11-09 **r305** 核对；A/B/C/D/E/G/F 七组，逐条带"该看什么"；**版本 / 单测 / 设备数字一律以文首与 §13 为准，本表内旧轮次的数字只作历史**）

#### A. 等用户拍板 → **A1/A2（r253）、A5/A6（r304 销账）、A7（r299 删）、A8（r301 方案 A）已收官；只剩 A3 与 r305 新提的 A9 等回话**

| # | 事项 | 需要用户定什么 | 现状 |
|---|---|---|---|
| **A1** | ~~r190 分组 chip 发现性~~ | ✅ **r253 已落地**（用户拍板①）：FilterChipMenu 未激活只显示维度名（类型/大小/时间/排序/分组五 chip 平铺第一屏），分组不再藏横滑第二屏 | 已完成 |
| **A2** | ~~分组 1970 边缘~~ | ✅ **r253 已落地**（用户拍板①）：归一后年份<1971 → 「未知时间」组（与四清单同语义），+3 单测 | 已完成 |
| **A3** | 牌堆混排观感 + 卡顺序 A/B/C 归属 | 仍等用户回话；不影响功能，可长期搁置 |
| **A9** | **引导 / 须知 / 个性化三页的深色底要不要并进全 App 口径** | r305 把 143 处配色归到 14 个 token 后，只剩这三页还自带一套：`onboardingBackground` 深色 `#1A1A1A`（全 App 页面底是**纯黑**）、`onboardingSheet` 深色 `#2D2D2D`（卡片是 `#1C1C1E`）。r271 的注释写明「深色对齐 `DarkColorScheme.background(CatBlack)`」，属**有意为之**，但与 2026-11-08 22:0x 拍的「深背景纯黑」相抵。**q1** 保持现状（三页继续自成一套）／ **q2** 并进 `background`/`card`（深色下整页变纯黑、卡片变 `#1C1C1E`，有可见观感变化）。⚠️ 按规矩没有擅自改 |
| ~~A5~~ | ~~回收站列表行副标题要不要补「删除时间」~~ | ✅ **r304 已收官（用户拍板 q2「补删除时间」）**：新增纯函数 `RecycleRowLabel.subtitle(sizeText, isVideo, deletedAtMillis, zone)` ⇒ 「`58.55 kB · 视频 · 11-08 07:02`」。**2000 年门槛**（`TRUSTED_AFTER_MILLIS = 946_656_000_000L`）挡住 `RecycleBinManager` 迁移旧账本时补的假时间戳（`index + 1` → 1970 年附近），低于门槛只显示尺寸与类型。+5 单测；深浅双主题设备实测无截断。宫格瓦片仍无文字（有意，宫格形态如此）。详 spec 304 |
| ~~A6~~ | ~~深色下宫格/列表切换图标要不要改深色底~~ | ✅ **r298 已销账（r304 补记勘误：本节此前一直没改，属漏改的过时条目）**：`ViewModeToggle` 在 r298 **已去掉白底**、图标改跟随 `textColor`，尺寸由 r303 收敛到 20dp（字形 44px）。深色主题下不再有偏亮的白方块。当前形态见 spec 298 / 303 |
| ~~A8~~ | ~~回收站「彻底删除 / 清空」弹窗简化选哪个方案~~ | ✅ **r301 已收官**（用户「就按照推荐的来」）：方案 A 落地——删掉 `MainActivity` 重复的全局去向 `AlertDialog`，三入口统一「页面确认 → 系统框」2/2/2，文案收进 `TrashConfirmCopy`；批量补上页面确认。设备三入口各验一遍、系统框 Deny 两次 + Allow 真删 1 个探针。方案归档：`docs/RECYCLE-DIALOG-SIMPLIFY-PLAN-2026-11-09.md` + 原型 `docs/recycle-dialog-prototype.html`（保留作历史，别按它再改代码）。详 spec 301 | 已完成 |
| ~~A7~~ | ~~系统相册区入口要不要恢复~~ | ✅ **最终态 r299：用户拍板「删除」**（推翻 r298 的恢复）：`DeckGalleryGrid.kt:204` 传 `null` ⇒ 系统相册段整段不渲染，内容并入手机图集（数据源不动）。深浅双主题实测图库 `系统相册` 文本计数 0、FATAL/ANR 0（`.shots/r299_*_gallery.png`）。`SystemAlbumViewScreen` 变 dormant 死代码（D 组待清理）。历史：r297 硬编码 null 隐藏 → r298 曾恢复（含补段头）→ r299 再删。详 spec 299 |
| ~~A4~~ | ~~横屏怎么救~~ | ✅ **已定案并落地（r228 方案①锁竖屏）**：`.MainActivity` 加 `android:screenOrientation="portrait"`；查看器的 `LandscapeFullscreenEffect` 靠运行时 `requestedOrientation` 覆盖清单初值，横屏看视频不受影响，`configChanges` 保留。产物级证据：`aapt2 dump xmltree` 读到 `screenOrientation=1`。剩「转手机不跟转」「视频全屏仍能横屏」两条真机目视（G7） |

> 已拍板无需再问的：U6 归类勾标 ✅r160 / 系统相册区 ❌不做 / NAS 备份提示 ❌不做 / 增量同步 ❌不做 / 镜像删除红线不碰 / ~~手机独有等三清单不做查看器手势（远端管线）~~ ⇒ **r304 已推翻并落地**（用户拍板：远端下滑=忽略、隔离区上滑=松手即删），见 spec 304 / **`LqColor` token 化基准「以多数页为准」** 已拍板

#### B. 等真机（**r305 核对：真机装 262，263–276 全未装；无线调试掉线**；手机回来后直接补装 276，重连方法见本节末「无线调试重连」与 §9）

| # | 事项 |
|---|---|
| **B1** | **补装 276**：真机当前 262 / 0.54.14，276 一次吃下 r293–r305 全部改动（拖选回退即取消 / 浏览页一致性 / 单图标切换 / 回收站双模式 / 系统相册页多选链 / 恢复再删除系统相册入口 / 导航滚动条同步与图标收敛 / **远端查看器手势 + 回收站列表删除时间**）。流程：`adb mdns services` 现取端口 → `adb connect` → `install -r 两清-r304-远端查看器手势与回收站时间-0.54.27.apk` → `dumpsys package` 核对 **275 / 0.54.27-liangqing**。⚠️ 本会话真机是**用户手里在用的主力机**（17756 张照片 · 270 视频），adb 注入时曾与用户本人触摸混淆——注入前先确认人机分离，或只用 UI dump/截图取证，别用长按拖拽这类易混手势 |
| **B2** | **r222 三级下钻真机目视**（最重要的一项）：① 年行 12 根柱分布是否一眼看懂 ② 月沉浸网格封面加载（**模拟器探针素材大量坏图，真机真实照片才能验封面**）③ **长按拖选日段的人手手感**（adb 注入起点恒偏一格，只有真人能验）④ 切年/切月是否跟手不卡 ⑤ 重开 App 是否恢复上次选择 |
| **B3** | **r279–r296 界面改动真机目视清单**（装完 267 按轮过）：**时间轴/滚动条**（常驻透明白胶囊停靠右上、按住可拖、拖动时 thumb 旁两行「时间/地点」药丸、地点为空只有时间）→ **顶部信息**（滚动时统计行原位变蓝字、精确到日、停止 1s 淡回；宫格与列表**都要**验）→ **点顶部回最新**（宫格 + 列表两模式）→ **拖选**（宫格 + 列表两模式：长按进多选后手指滑动批量选中，**前进加选 / 原路回退撤销 / 点选单独加取消**，重点验人手手感）→ **宫格·列表切换图标**（34dp 白底单图标，点一下就切、Toast 提示；**深色下白底偏亮**观感请用户拍板是否改深色底）→ **回收站双模式**（宫格 ↔ 列表切换、列表行「大小 · 类型」副标题是否够用、还原/彻底删除动作条、确认框观感）→ **多选底栏**四钮等宽单行（原「删除」被顶出右缘竖排）→ **选中圈**只在多选模式出现 → **筛选 Dock/面板**（玻璃壳、24dp 边距、点选即时生效）→ 再把 r246–r253 的历史项过一遍（r246 手势条观感、r249 空态两行、r250 回收站 30 天实删链路、r252 NAS 报告只读、r253 未知时间组） → **r303 两项**：相册页右缘时间轴**按住拖动是否逐帧跟手**（拇指顶部贴在首行中线、拖到底贴末行中线）、顶栏切换图标与「⋯」是否视觉等大（模拟器量到 44px vs 41px）|
| **B6** | **r294 的「文件日期」与时间轴仍无目视证据**：模拟器四清单全 0 项（前三个标「已熔断」）⇒ 入口点不进去，只有纯函数单测 + 构件复用证据。真机（r269 实测有 1927 项）回来后**必须补**：滚起来看顶部统计行是否原位变蓝字显示「文件日期 YYYY年M月D日」、右缘时间轴是否出现且比例拖动跟手 |
| **B7** | **r304 远端查看器手势的两处真机补验**（模拟器验不到）：① **大小不同页**（模拟器该清单 `0 项 · 已熔断`）——下滑出灰「松手忽略这一项」、上滑出金黄「松手移入隔离区」，且复合键 `nasKey\|phoneKey` 能被正确拆开（忽略后清单真的少一项，不是纹丝不动）；② **NAS 独有上滑隔离的实际执行** —— 需 `matchRate ≥ 0.8` 的真实素材才能解锁 `canCleanUp=true`，验完确认 NAS 侧文件真进了隔离区、页面回到 N−1 项。⚠️ 真机连真 NAS 时**只点这一项、不点批量清空**，且先确认这是自己愿意隔离的重复项 |
| **B4** | 其余历史待验项（§8 表逐条，**按价值排序**）：r202 手机独有清单绿/蓝拖动提示条与查看器飞出动画手感 → r201 真机深色主题 + 关 WiFi 时 NAS 自动扫不发请求的 A/B → r200 后台扫描开关/通知/断点卡片 → r196 NAS 侧实况识别（30k 规模）→ r195 整理范围 NAS 段「扫描 NAS」、牌堆视频「全屏」按钮 → r194 601 视频/17 图集观感与首屏张数跳变、系统相册页 → r173/r174 多选底栏浅色、复制/移动到图集 → r163 拖动排序/标签列表尾行圆角 → r162 夜间冷启动白闪 → r170 逐项放行/412 重试 → r150 下拉刷新观感 → r147 回收站清空弹窗折叠分支 |
| **B5** | r145「整理范围实际入口」需用户演示（长期悬案，spec 107 时代起） |

#### C. 模拟器可验（无需真机，随时可做）

| # | 事项 | 做法 |
|---|---|---|
| ~~**C1**~~ | ✅ **r222 浅色主题月 Tab 截图已销账** | r272：浅色 → 冷启动 → 整理范围 → 时间 Tab；`.shots/r271_C1_light_month_tab.png` 顶栏/分段/年横条/月网格/日格全清晰，无深色残留、无错位 |
| **C2** | **r222 长按拖选拆段的模拟器复现** | adb 注入起点偏一格（工具时序），**不算 bug**。若要做，用设备端 `input motionevent DOWN` + 停顿 0.8s + 多次 MOVE 分步注入；验不出就等 B2 真机 |
| ~~**C3**~~ | ✅ **r252 NAS 报告 UI 目视已销账，并修掉一个真 bug** | ⚠️ **入口更正**：报告在「设置 → NAS 同步 → 常用」第 3 行（`NasSyncScreen.kt:1047`），**不在整理范围页 NAS 段**；数据源是目录快照、零额外请求，不必先扫描。修前 243 首次点击只把右值变「6 组」、要点两次才展开；r272 修后 244 全新进程**首次点击即展开**（`6 组 · 可释放 584.2 MB` + 组列表路径）、二次点击收起。证据 `.shots/r272_C3_first_tap_open.png`；详 spec 272 |

#### D. 代码遗留（可选清理，不阻塞任何功能）

| # | 死链 | 位置 | 建议 |
|---|---|---|---|
| ~~**D1**~~ | ✅ **r273 已删**（spec 273，约 211 行 + 残留 import） | `AlbumCleanupScopePage.kt` / `DeckScreen.kt` | `git log -S` 考古确认最后一次引用在 r222；⚠️ 勘误：原写「4 条单测」实测 **2 条**，基线 −2 |
| ~~**D2**~~ | ✅ **r273 整文件已删**（`CalendarRangePicker.kt` 476 行 + `MonthInfoBuilderTest.kt` 58 行） | `app/src/main/java/com/tabula/v3/ui/components/` | 只一个 public `MonthCalendarCard` 且零调用点，连带私有 `YearMonthPicker`/`CalendarDayCell`/`dayAt` 一起清；dex 中已确认消失 |
| **D3** | r207 保留的 14 条编译警告 | 见 spec 207 清单 | 全为**有意保留**的行为风险类（Room 破坏性迁移/EXIF 旧 API/BitmapFactory 字段），**不要当噪音清** |
| ~~**D4**~~ | ✅ **r302 整批已删**（spec 302，净 −1151 行）：`SystemAlbumViewScreen.kt` 1047 行 + `SystemAlbumSelectionPolicy.kt` 45 行 + 其 7 条单测 + `SYSTEM_ALBUM_VIEW` 路由 + `AlbumDeleteConfirmDialog` 109 行 | `app/src/main/java/com/tabula/v3/ui/screens/` / `com/liangqing/photos/ui/` / `AppScreen.kt` / `AlbumDialogs.kt` | 已清；要恢复入口请 `git revert` r302，**别只把 `DeckGalleryGrid` 的 `systemBuckets` 改非 null**（形参还在，页面已删） |

#### E. 环境/卫生

- 模拟器 `media_features.db` 的 `scan_meta` 缓存可清（`run-as com.liangqing.photos sqlite3 databases/media_features.db`），用于复现冷启动自动扫描。
- **r237 重新盘点**：`content query` 得 **15 张图片**（`w1.png` / `lq-gps-test.jpg` / `lq_test_1.jpg` / `zz-a1,b1,c1,b2,b3` 等探针，多在 `Pictures/Tabula/zzlq*` 子目录）+ **13303 条视频**（`2026-10-08_*` 行车记录仪素材，`duration` 95% 为 NULL）。`w1.png` **回收站第 4 项引用中，不要删**；`s/z1/nas1/v1` 等历史探针图已在 r213/r215 清完。旧记「媒体库几乎空了/只剩 1 张」已不成立。
- **mock NAS 8645 当前没在跑**（r237：`curl --noproxy '*'` = 000；普通 curl 的 502 是系统代理假象，见 §9.1 第 4 条）。启动：`node tools/mock-nas/server.mjs 8645`。**连真 NAS 一律只读**。

#### G. r226 欠账（**换手先做这一组**：代码已落库，缺的全是设备侧证据）

| # | 事项 | 现状 / 做法 |
|---|---|---|
| ~~**G21**~~ ✅ **r256 全部销账** | ① **浅色 = 真机、深色 = 模拟器，两边都抠了像素**：Timer「已开启」真机浅 rgb(29,136,254)、模拟器深 rgb(0,112,234)，灰色参照 113 / 154 ⇒ 状态一眼分得开（**顺带抓到 r255 用 primary 在浅色下是近黑 rgb(55,55,56)、等于没状态，已改 accent 蓝**）② 真机浅色顶栏实测：Timer [598,188][658,248] + 排序 + 分组 + **「清空」[1036,188][1128,248] 完整在位**（屏宽 1200）⇒ 没挤掉 ③ 真机重复清单页 `照片重复/视频重复` 0 命中、显示「**745 对**」，照片比对正常。**仍未做的**：这枚图标的真人误触率（需要他自己用几天反馈） |
| ~~**G20**~~ ✅ **r256 真机销账** | 真机（1200×2670 / density 480）Camera 相册打开一张竖版照片，**像素扫描画面框 = x 48…1151（宽 1104，左右各 48px）**，与 `ViewerFrame` 算术值 `1200 − 2×16dp×3.0 = 1104` **完全吻合**；改前这条是 0.95×1200 = 1140 ⇒ 每侧只有 30px。⇒ r254 那句"每侧 16dp"从算术级升到设备实测级。（顺带：这页也肉眼确认了视频查重的两个 chip 已消失、双窗与三个动作正常。） |
| ~~**G20-b**~~ ✅ **r256 会话内销账** | r254 边距规则的**两条不回归** | ① **视频页仍整屏 = 真机实测通过**：Camera 相册「时长 · 1 分钟以上」筛出 16 项 → 点开第一条视频，逐行像素扫描 y=600/1000/1400/1800 **非黑区全部 x=0…1198（满幅，左右 0 边距）**，代码侧对应 `SwipeableViewerOverlay.kt:1147` 视频分支 `fillMaxSize()`。② **双指放大仍全幅 = 代码级确认**（adb 注不进双指，没做像素实测）：放大是 `graphicsLayer { scaleX/scaleY }`（:1151-1157），全文件 **0 处 `clipToBounds`**，`ViewerFrame.maxWidthPx` 只约束未放大时的适配框、不参与图层缩放。**顺带真机浅色验掉**：G12 ①④（时长筛只出视频 + chip 回显「时长 · 1 分钟以上」+「筛选中：显示 16 / 18026 项」）、G16（弹窗四行是中文「不限 / 30 秒以上 / 1 分钟以上 / 5 分钟以上」，非枚举名）。退出时 Camera 相册筛选**已自动回到不限**（重进核对 17756 张、无「筛选中」行），现场干净。 |
| ~~**G1**~~ ✅ **r236 会话内已修（2026-11-06 17:39）** | **模拟器不是坏了，是根本没在跑。** 实测：`tasklist` 里 **0 个 qemu / emulator 进程**、`adb devices` 空列表 —— 上一轮把它杀掉后再没起来过，所以"列不到设备"从来不是 adb 的问题（此前所有 reconnect / kill-server / 轮询 boot_completed 都在查错方向）。 **恢复命令（照抄即可，约 60 秒 boot 完成）**：`"C:/Users/Xingcong/AppData/Local/Android/Sdk/emulator/emulator.exe" -avd tdashcam_phone -no-snapshot-load -no-boot-anim -no-audio -no-window -verbose`（后台跑，日志重定向出来看）。起来后 `sys.boot_completed=1`、`emulator-5554 device`。 **已排除**：WHPX 正常（`-accel-check` 报 10.0.26300 installed and usable）、C 盘剩 178G、系统镜像 android-36 google_apis x86_64 在位、启动日志无 error 行且顺利进 "Starting QEMU main loop"。 **残留疑点（下次再遇到"起不来"先查这个）**：AVD 目录里 `hardware-qemu.ini.lock/pid` 与 `multiinstance.lock` 会留下已死进程的 pid（本次是 69720），本次带 `-verbose` 重启没受影响，但它仍是最可疑的秒退原因。 **恢复后的现场**：已装 **210 / 0.53.62**（原 199），`cleanup_periods`、NAS prefs 等测试数据**没丢**（没 wipe）。⚠️ 但**媒体库现在几乎是空的**（牌堆只有 1 张 Pictures · 414 B 探针、"0 张待整理"）—— 要验宫格/日历/重复清单这类需要数据的项目，得先按 §3 的播种法重造素材；另外 **mock NAS（8645）没在跑**（`netstat` 0 命中），NAS 相关验证要先 `node tools/mock-nas/server.mjs`。 |
| **G2** | **r226 六项目视（深浅各一遍）** | ①NAS 段说明变两行（主句 +「（只读，不动任何文件）」）②分段控件显示「时间」而非「月份」③类型折叠条收起/展开，且收起时条上回写当前类型（如「筛选 ⚙ 类型：实况 ▼」）④时间 Tab 滑动区左右各 24dp，与上方固定区齐平（以前贴屏幕边）⑥chips 收成一行横滑（多选 3 段以上才看得出效果）⑦日历里日期（白字粗体 + 深色胶囊）与张数（accent 胶囊带「张」）不再混淆 |
| **G3** | **选月卡顿数字（已量基线，仍不构成结论）** | r272 在 244 包浅色下 `dumpsys gfxinfo reset` → 连点 10月/11月/1月/2月/3月 → `Total frames 8`、`Janky 8 (100%)`、`50th 101ms` / `90th 500ms` / `95th 500ms`。⚠️ **样本只有 8 帧，根目录没有 199 包做同路径对比** ⇒ 只能当 244 包基线，**不许写「卡顿修好了」**；验完已点 ✕ 清掉选中段。要下结论需真机或补足同路径对照 |
| **G4** | `DeckScreen` 两个 pool 仍在主线程全库筛选 | `cleanupPool`（DeckScreen:288）与 `deckPool` 每次 `cleanupScope` 变化各算一次 —— 面板开着时每点一个月就是两次全库筛选。改异步 `produceState` 会引入「面板张数与进牌堆不同源」的中间态风险（这条同源是 r204 定的硬规矩），**留专项**，先拿到 G3 的数字再决定动不动 |
| ~~G5~~ | ~~类型折叠条是否并成一条~~ | ✅ **r227 已并**：三个 Tab 现在都是**同一条**「筛选 ⚙」，展开后内部才是「时间」组 + 「类型」组；顺带把图集/NAS 原来全展开的两排 chip 也收进同一条（用户要求「三段统一」） |
| **G6** | **r227 三项设备目视**（与 G1–G3 一起做） | ①三个 Tab 固定区现在各只有**一条**折叠条，收起时条上回写生效筛选（「筛选 ⚙ 时间：今天 · 类型：实况 ▼」；时间 Tab 多段时「时间：2 段」）②分段控件四段都有图标（Public / Image / DateRange / Cloud）③时间 Tab 里点「今天/往年今日/随机一天」要**清掉已选的段**（`cleanup_periods` 写 null）且 chip 选中态与「开始整理 · N 张」跟着变 |
| **G14** | **r236 查看器底栏目视（用户报的回归）** | **r237 已验 ②③（深/浅各一遍）**：回收站查看器 `uiautomator dump` 拿到动作行「恢复 [304,1983][378,2057] / 彻底删除 [702,1983][776,2057]」+ 胶囊行「1080×2400…详情 [163,2208][659,2271] / 分享 [846,2220][885,2259]」，**两枚胶囊同一行、y 完全对齐、不重叠，底栏共两层**；深色 `.shots/g14_trash_viewer_dark.png` / `.shots/g14_i.xml`、浅色 `.shots/g14_trash_viewer_light.png` / `.shots/g14_k.xml`。浅色系统主题下查看器浮层仍是深色壳，蓝图标 + 白字清晰。牌堆大图查看器 `.shots/g14_viewer_dark.png` 只有一行信息胶囊（该页有意不给分享）。**r236「只加宽不加高」的修法到此有设备证据**。⬜ **①④ 未验**：相册详情/系统相册查看器、视频页无分享 —— 入口都要先点底部分段「图库」，被 **G15** 阻断。**r238 真机 ① 也通过**：相册详情「知乎」89 张点开查看器，底栏只有一行「1216 × 11262 · 1.09 MB · JPEG 详情」+「分享」两枚胶囊并排不重叠（`.shots/r238_phone_viewer_t1.png`）。**坑**：查看器是浮层，`uiautomator dump` 抓回的是底下 Activity 的宫格，**必须靠截图判定**，别误判成「点了没反应」。⬜ ④ 视频页无分享仍未验（要找一个含视频的相册翻到视频页）。⚠️ 若用户说的其实是别的表现（两枚胶囊挤重叠/偏左/被键盘挡），仍需他一张真机截图定位 |
| **G15** | **✅ 已定位 · 点「图库」必 ANR（r237 A/B/A 对照；仍阻断 G14 ①④ 与 G9–G13）** | 现象：点 (645,2211)「图库」→ 主线程 CPU 100% 超 8s → `FocusEvent 5004ms` ANR → 系统 Force finishing → 桌面；今日 **10:01 / 10:09 / 10:11 / 10:13 / 10:37 五次复现**，ANR 栈 203 帧全是 Compose `dispatchDraw → measureAndLayout → LazyListMeasure → item 内 Column/Row/Box`，零业务/I/O 帧（`.shots/anr_*.txt`）。**A/B/A 对照（用户 18:29 批准「空库对照」）**：先撤两张媒体权限 → App 走「无权限空态」、分段控件消失 ⇒ **该对照不成立，如实作废**；改用「**只撤 `READ_MEDIA_VIDEO`、保留 `READ_MEDIA_IMAGES`**」⇒ 不弹权限框、仍走正常牌堆页、媒体只剩 15 张图（`.shots/g15_v.xml`）。A 全量（13318 项）= ANR 被杀 → B 无视频 = 同样忙 10s 但 **CPU 12s 归零、无 ANR、成功切到图库页**（`.shots/g15_v_final.xml` 读到「手机图集 / 506 个图集」及 zzlqBBB 等瓦片）→ A′ 恢复全量 = ANR 立刻回来（10:37:23 `am_anr`）。**结论：不是逻辑死循环（B 能算完），是「数据量 × 没有懒加载」** —— `CategorizedAlbumsView.kt:1573 / :1845` 用 `item { Column { for(row) Row { for(col) } } }` 把 **506 个相册瓦片一次性组合进一个 LazyColumn item**，每个封面又由全库 `allImages`（:145 `associateBy`、:291 透传）派生；全库 15 → 13318 时计算量冲过 5s 阈值。`run-as` 只读实测 `albums_metadata.json` 有 **507 条 `"name"`**（与页面 506 吻合，**不随媒体权限变化**，所以撤视频后仍要 10s）。**权限已逐项还原到基线**（IMAGES granted=true / VIDEO granted=true 带 `USER_SET` / VISUAL_USER_SELECTED=false），照片视频一个没动、代码零改动。**✅ 18:52 真机只读体检（r238）**：`albums_metadata.json` 只有 **46 条**，全是真实相册名（Camera / Screenshots / WeiXin / 医院宣传照 …），**0 条时间戳测试图集**、hidden/excluded 全 0、order 0..45；`logcat -b events` 近 3000 条里**没有任何两清 `am_anr`**（唯一一条 `am_kill` 是装包导致的正常停进程）。⇒ **506 个格子是模拟器专有脏数据，真机只有 46 个，G15 的放大因素在真机上不存在**；真机是否点图库会卡仍需前台目视，但风险大幅降低。⚠️ **下一步是修法拍板，不是方向拍板**；四选项：① 506 瓦片改正统懒加载（约 450 行、需拖拽回归，代价见 §13 18:42 更正）② 只把封面派生挪后台/缓存 ③ 折叠分页「默认显示前 N 个」（改变交互形态，需先出效果图）④ **先备份清掉模拟器 500 条测试图集、代码不动**（真机 46 个的现状下，推荐这条）。**✅ 18:55 真机决定性证据**：点「图库」→ **顺利进图库页，段头「手机图集 / 26 个图集」**，16 秒无 ANR、App 存活、零 `am_anr`（`.shots/r238_b.xml`）。⇒ 真机确实不受影响，**为它重写拖拽网格（甲）性价比很低，建议按 ④ 收尾**。✅ **r239 已按 ④ 收官**：备份 `.shots/albums_meta_backup_20261106_1908.json` 后，把 500 条 `2026-09-01_*` 测试图集从模拟器 `albums_metadata.json` 删掉（507 → 7，写回读回核对），**代码零改动**；重启后点「图库」**秒进、CPU 峰值 3.3%、12 秒零 ANR**，页面「手机图集 / 7 个图集」（`.shots/r239_emu_gallery_clean.png`）。备份可随时还原 |
| **G18** | **✅ 已解决（r265 真机读数销账）· 曾经：真机 dHash 全部计算失败** | **r265 真机实测（238/0.53.90，只读导出后本地副本已删）**：`tabula_image_hash_cache.xml` 共 **28,454 条 `status_`，28,451 成功、只有 3 条失败**；`__cache_version__=2`（r242 迁移确实跑过）、**27,884 个不同哈希**、非零哈希置位数均值 **28.8**、`hash==0` 仅 5 条、无一条是 `Long.MIN_VALUE` ⇒ 指纹在真机上早就算出来了。功能旁证：重复照片清理 **745 对**，第一对两张 `1080×2400` 微信截图**字节数不同（496/492 KB）** ⇒ `SimilarPairPolicy.contentMatches` 的元数据兜底（字节+分辨率全等）走不通，只能由 dHash ≤6 连接。⚠️ **尾巴（0.01%）**：那 3 条点「重新补算」后仍失败，原因 `Cannot open input stream`；三张文件**确实在盘上**（`Pictures/WeiXin/mmexport1764132175839/…900/…1764477331988.jpg`，5.6/5.0/6.2 MB，`is_pending=0`、`is_trashed=0`）⇒ 是这三条 URI 的特例（HyperOS 对微信目录的保护一类），不是整片权限失效；同目录 2,327 文件 / 2,298 行登记，其余都算得出。**历史（保留，别再重查）**：r240 曾实测 51307 条全 FAILED + `Long.MIN_VALUE`、`ensureHashesComputed`「失败不重试」⇒ 当时 2999 组全靠元数据硬连；r242 缓存版本化清掉旧失败、r243 改后台 Worker 分批补算（真机聚类 25.5s→0.4s、组数稳定 718 组/786 对）；r264 又修掉「同版本内失败永久不再排队」的复发面（`ImageHashCache.clearFailures()` + 「重新补算」）并把成功/失败/原因写进进度存储、状态行与诊断文本；r265 把口径从"上一轮"改成**全库**（否则已算完的设备永远不触发状态行）。**不许再写成**：「指纹从未参与」「压缩/转存过的副本找不到」——这两句现在只对那 3 条成立。 |
| **G19** | **✅ 已收官（r240–r247，见 §8 的 R240/R242/R243 三行）· 重复清单改两两对比 + 上下双窗 + 跨分辨率识别** | 原话：「界面还是太简陋了，浪费很多空间。需要直接点击就能放大照片，照片底部会显示照片的需要信息，比如位置、文件名、大小、分辨率。左右能切换照片对比。手势往上就能删除。目前找重复照片的功能太弱了，还有内容一样，分辨率不一样的照片，也要考虑到。你先设计，我来选择。」⚠️ **设计轮代码/版本/设备零改动**（提交 `cefda4f`）；按 §10 第 8 条先出可交互效果图（方案 A 全屏单张 / 方案 B 上下双图）。用户看完后**四项自定义拍板**，按其形态重画了定稿原型（横图上下 / 竖图左右），**仍等一句「开工」才动代码**。**关键结论（读代码得来，别重查）**：① **dHash 不需要新算法就能跨分辨率** —— `PerceptualHash.computeDHash` 本来就把任意尺寸图缩到固定 9×8 再算差分哈希；是 r240 的 `SimilarPairPolicy.contentMatches()` 硬加了 `sameResolution` + 兜底要求「字节数 + 分辨率全等」，才把这类副本挡在外面 ⇒ 要做的是**去掉同分辨率硬门槛**，但必须先修 **G18**（真机 51307 条 dHash 全 FAILED 且「失败不重试」，指纹从未参与过判定），否则去掉门槛会退回「元数据硬连」、连拍又滚成几千组。② **四项信息全拿得到**：`ImageFile` 有 `displayName / size / width / height / relativePath / bucketDisplayName`；「位置」有两层含义 —— 文件路径/相册（现成、无需权限）与 GPS 拍摄地名（仓库已有 `CardPlaceResolver.resolve(context, uri)` + `AndroidManifest` 已声明 `ACCESS_MEDIA_LOCATION`，但截图/下载图多数没有 GPS，需定「无 GPS 时显示什么」）。③ **可复用现成组件，不是从零写**：`SwipeableViewerOverlay.kt`（上下滑手势，手写 Initial pass 避免与 Main pass 冲突）/ `ViewerOverlay.kt` / `MediaInfoSheet.kt`（详情面板，含坐标复制）/ `UndoSnackbar.kt`（撤销条）。⚠️ 上滑删除是**不可逆动作的高风险手势**，必须定护栏（撤销条时长 / 阈值 / 二次确认），不许裸删。**✅ 用户四项拍板**：① **界面形态 = 按方向自适应**（原话「横版照片，上下并排放。竖版照片，左右并排放。手势信息不用显示，只是上滑删除的时候提示一下，参考图库的查看器」）—— 既不是 A 也不是 B；⚠️ 判方向必须用 **EXIF orientation 修正后的显示宽高**，只比 `ImageFile.width/height` 会把旋转 90° 的照片排反 ② **位置 = 只显示所在文件夹**（`relativePath` / `bucketDisplayName`），**不要 GPS 地名** ③ **上滑即删 + 撤销条**，不复加二次确认 ④ **修好指纹 + 去掉同分辨率门槛**（连带修 G18）。**图库查看器实样**（`.shots/r202_viewer_swipe_hint.png` / `.shots/g14_viewer_dark.png`）：纯黑底、照片 Fit 居中、常态零手势说明、底部一枚「ⓘ 640 × 480 · 5.44 KB · JPEG　详情」胶囊；上滑过程中顶部浮绿色「松手移入回收站」+ 照片跟手淡出（`SwipeableViewerOverlay.kt:740`），正好对上用户「只在上滑时提示一下」。**G18 硬机制（本轮新查）**：`ImageHashCache.getHashesBatch()` 把 `status=FAILED` 的记录也照样返回成非 null（`hash=null, status=1`）⇒ `ensureHashesComputed` 的「未缓存才计算」永远跳过 ⇒ 51307 条失败结果被永久钉死；修法是**给缓存加版本号让旧失败整体失效重算**，不是简单「允许重试」。**下一轮实现清单**：① 页面重写为自适应双图 + 每张底部两行信息（文件名 / 大小·分辨率·文件夹）② 点按全屏（复用 `ViewerOverlay` / `MediaInfoSheet` 胶囊样式）③ 上滑复用 `ViewerSwipePolicy` 阈值 + 撤销条，每次仅软删 1 张 ④ 左右滑换对 ⑤ `SimilarPairPolicy` 去 `sameResolution` + `ImageHashCache` 版本化重算 ⑥ TDD 红测试先行、深浅双主题 + 真机目视、GATE 后出货 **213 / 0.53.65**。⚠️ **顺序铁律：先修 G18 再去掉同分辨率门槛**，否则会退回元数据硬连、连拍又滚成几千组；修完必须真机核组数，不许凭空写「识别更准」。 **🔁 r241 二次反馈（20:33，用户看过定稿原型后：排版未过，仍未开工）** 原话：「排版不美观，特别是竖版照片比对的时候，空间浪费，还需要优化。点开大图了，也可以左右滑动，上滑删除。」 ① **这条覆盖 20:18 那句「竖版左右并排」** —— 用户当时的设想在实机上不成立，别再按字面实现。**量化依据**（可用区按 1080×2280 算，Fit 不裁切）：竖版 3:4 上下并排 **79.2%** / 左右并排 **31.6%**（差 **+47.6**）；横版 4:3 **71.1% vs 17.8%**（+53.3）；横版 3:2 **63.2% vs 15.8%**（+47.4）；方形 1:1 **94.7% vs 23.7%**（+71.1）。**唯一例外**是 9:16 手机长截图（47.5% vs 52.6%，左右仅高 5.1 个百分点，可特判也可忽略）。⇒ **竖屏手机一律上下并排**。 ② **固定 50/50 也不是最优，必须改成「按比例动态分配高度」**：先扣掉两条信息条的高度，再对每张算「满宽高度」`hFull = W / (w/h)`；若 `hFull1 + hFull2 ≤ 可用高`，两张都满宽、余量均分做上下留边；否则按 `hFull` 比例缩放使两张总高刚好填满。同一对「4:3 + 3:4」实测固定 50/50 只有 **75.1%**，动态分配可到 **98.7%**。这是纯几何、**天然适合写成纯函数 + 红测试**（输入两张的宽高比与可用区，输出两个矩形），别写成不可测的 Composable 内部算术。 ③ **全屏态也要手势**：点开大图后 **左右滑动切换照片、上滑删除**，不要再回到底部找按钮。直接复用 `ViewerOverlay`（内置 pager 左右翻页 + `ViewerSwipePolicy` 上滑阈值 + 跟随淡出），数据源建议用**当前组内的照片**（与并排视图的左右滑语义保持一致），上滑仍只软删 1 张 + 撤销条。 ④ **待定细节（开工前一次性定，别边写边改）**：并排时信息条是「叠加在图上」还是「独立占高」（叠加更省空间但会挡照片底部内容）；动态分配下两张的图片高度不同，信息条是否强行底部对齐；两张图之间留 1px 分隔还是 8dp 间隙。⚠️ **本轮仍零代码改动**：`versionCode 212 / 0.53.64`、工作区干净（仅 `.workbuddy/memory/` 未入库）。**下一步 = 按 ①②③ 重画一版原型让用户确认，再开工**，不要直接跳到写代码 |
| ~~**G17**~~ | ✅ **已收官（r240 / 212）· 重复照片清理改两两对比 + 收紧判定** | 原话：「目前『重复照片清理』的功能太粗暴了，很容易误删照片。一般是两张照片对比选择删除才行。目前一行挤了很多张照片在一起，无法点开查看大图，也无法选中。请优化界面化和功能。」**真机现状（211，用户自己开着的页面）**：「**2999 组 · 共 9975 张相似照片**」、其中 39 项字节与分辨率全等（98.7 MB）；每组 **30 张**，`GroupCard` 用一行 `Row` 铺 58dp 缩略图 ⇒ **一行只显示 6 张、剩余 24 张被裁掉**，按钮却写「保留绿勾这张 · 其余 29 张进回收站」，`DuplicateInventory.deletePlanFor` 一次删 29 张；缩略图无 `clickable`、无选中态、无大图入口。证据 `.shots/r240_phone_dup_current.png` / `.shots/r240_b.xml`。**已按 §10 第 8 条先出可交互效果图再写代码**；用户三项拍板：① **两两对比**（点选要删的 → 确认只删 1 张 → 可放大看大图）② **「一键清掉这些」整个下线** ③ **收紧图像指纹并重新识别**（用户自加口径）。✅ **r240 已落地**：新增纯函数层 `SimilarPairPolicy`（指纹 ≤6 + 同分辨率 + `MAX_GROUP_SIZE=8` + `pairKeys` 把 N 张拆 N-1 对），红测试 `SimilarPairPolicyTest` 先红 6 条再绿 8/0/0；`SimilarGroupDetector` 常量/连边/代表图校验全部委托同一份（代表图从 `any ≤8` 改 `all contentMatches`，禁传递闭包）；`DuplicateListScreen` 整页重写为两张大图对比，删 1 张只本地摘除、不重算全库。删除仍走软删 + 回收站 + 撤销。详见 spec 240 与 §13 r240 |
| ~~**G16**~~ | ✅ **已收官（r239 / 211）· 时长筛弹窗显示英文枚举名** | 18:55 真机浅色目视：相册详情点「时长 · 不限」→ BottomSheet 四行是 **`ALL / OVER_30S / OVER_1MIN / OVER_5MIN`**，应为「不限 / 30 秒以上 / 1 分钟以上 / 5 分钟以上」。根因 `CollectionScreen.kt:597 optionLabel()` 的 `when` 漏了 `is DurationBucket -> option.label`，落到 `else -> option.toString()`；枚举 :124 本身有中文 `label`，chip 上「时长 · 不限」也走 label，**只有弹窗露馅**，所以单测全绿没挡住。**修法**：先写红测试 `optionLabel(DurationBucket.OVER_5MIN) == "5 分钟以上"` 再加一行分支；按用户口径「文案改动不跑双主题」，门禁 + 出货 211 照走。证据 `.shots/r238_phone_duration_menu.png`。✅ **r239 已按 TDD 修好**：红测试 `durationBucketOptionLabelsAreChinese()` 先红（`expected:<[不限]> but was:<[ALL]>`）→ `optionLabel()` 补 `is DurationBucket -> option.label` → GATE PASS **777/0/0/8** → 出货 **211 / 0.53.63** → **真机浅色目视弹窗四档全中文**（`.shots/r239_phone_duration_fixed.png`，dump 读到「时长 / 不限 / 30 秒以上 / 1 分钟以上 / 5 分钟以上」）。影响面查全：`DurationBucket.entries` 仅相册详情 / 系统相册两处、共用 `FilterChipMenu`，一行全覆盖；系统相册页按同函数推理修好，**未单独目视**。文案改动按口径未跑双主题 |
| **G13** | **r235 字号自适应的实测** | 系统字号调到最大档，逐页看整理范围·时间（年/月/日三层）+ 宫格角标 + 批量条。重点：**日格在 1.3× 下数字与封面之间是否仍留有间隙**（这是本轮唯一有算术保证、却没被眼睛确认过的点）。另确认月格在放大字号下两行文字没有和「11月」标签相撞（算术说装了得下，需目视背书）。若他觉得"省掉张字"不对，备选方案（保留单位、把行高固定并把数字降一档）在 spec 235 末尾，改一行即可 |
| **G12** | **r234 时长筛的五项目视** | ① 相册详情页筛选行出现「时长」chip，选「5 分钟以上」能筛出长视频且**结果里没有照片** ② 系统相册页同样 ③ 四份清单页**没有**这枚 chip（有意） ④ 只设时长时顶栏「筛选」要回显生效条件 ⑤ **真机核对 MediaStore 那列到底有没有值** —— 若整库都是 null，这功能等于没上；这是本轮唯一能一票否决的检查。**✅ ⑤ 一票否决项 2026-11-06 18:52 真机解除**：`content query` 读真机 600 条视频 → `NONZERO 600 / NULL 0 / ZERO 0`，样例 360935 / 28194 / 67029ms，最大 529239ms（≈8.8 分钟）⇒ **r234 时长筛在真机上真能用，不是空功能**（`.shots/phone_dur.txt`）。模拟器侧 r237 已测 13303 行 → `NULL 12636 / 0 值 15 / 非零 652`（`.shots/dur.txt`）。**r238 真机 ① 已验**：相册详情「知乎」筛选行确有「时长 · 不限」chip（`.shots/r238_c.xml` [692,335][900,407]）；但点开后**选项显示英文枚举名 → 新挂账 G16**。⬜ 余 ②③④ 与「5 分钟以上实测筛出长视频且无照片」仍欠 |
| **G11** | **r233 重复清单的六项目视** | ① 牌堆顶栏「选择图集」旁边那枚新入口点进去出列表 ② **第一次"正在比对全库…"到底多久** —— 要拿到秒数；引擎懒算 dHash 且没有进度回调，大库上可能明显，文档与界面都不许写"很快" ③ 一键清理确认框里的组数/项数/预计释放与实际删除一致 ④ 删完回收站看得到、撤销条能收回 ⑤ 牌堆「相似推荐」不再端出刚删掉的组（`invalidateSimilarGroupCache` 那条）⑥ 浅/深各一遍。**另：你这库到底有几组重复，至今没测出来**（设备不可用），阈值默认档与"是否值得放首页入口"都要等这个数 |
| **G10** | **r232 撤销的四项目视** | ① 相册页多选删 3 项 → 底栏出现「已移入回收站 3 项 · 撤销」，点撤销后**照片回到相册**且 `recycle_bin.json` 里**不留记录**（这一步只有设备能证明按 key 摘除真的生效了）② 查看器上滑删除同样出现这枚条 ③ 撤销后再删一次不出现双份 ④ 回收站「还原」与改动前行为一致，特别是老遗留「文件已不在手机上」那条只从回收站移除、不放回。另：隔离区批删的撤销**本轮有意没做**（不可逆动作，得做成延迟提交），别当漏做报回来 |
| **G9** | **r231 分享的四项目视** | ① 四处查看器各出现一枚「分享」，点开是系统选择器且**对方能看到画面** ② **多选 2 张以上**分享到微信或系统信息，核对**收到的张数**（ClipData 那条坑只有这一步能证明：少一张就是静默失败）③ NAS 独有 / 大小不同两页**没有**分享按钮 —— 有意为之，别当漏做报上来 ④ 视频页底部这枚与播放控制栏有没有叠住（叠住就挪到控制栏 trailing，牌堆那边正是这么放的）。另：牌堆大图的分享本轮**没做**，不是漏 |
| **G8** | **r230 日历格两项目视（深浅各一遍）** | ① 张数不再压封面：一格里有封面时，封面 30dp、下方留 ≥6dp 空隙、张数在最底部一行 —— **把系统字号调到 1.3× 再看一次**（那才是原来会压图的条件）② 选中一天后该格有 2dp accent 描边 + 日期胶囊变实心 accent，**且明显区别于一个 22 张以上的忙日**（浅色模式是重点，原选中底色比忙日更浅）。另顺手确认格子加高 2dp 后月网格没有溢出/错位。 |
| **G7** | **r228 锁竖屏的真机目视两条** | ① 手机转到横屏，App **不再跟着转**（仍竖屏）② 查看器里点「全屏」看横屏视频**仍然能横**，退出全屏回到竖屏锁定。第②条是本轮唯一有回归风险的点（`LandscapeFullscreenEffect` 的 `originalOrientation` 现在读到的是 PORTRAIT 而不是 UNSPECIFIED），代码推理没问题，但必须真机看过 ③（r229 新增）回收站顶栏去掉「关于」那枚问号图标后，**分组/清空按钮位置会跟着挪**（顶栏是 `SpaceBetween`）—— 确认没错位、没挤掉「清空」。 |

#### F. 交接自检（建议动手前先跑一遍，5 分钟）

```bash
cd "C:\Users\Xingcong\Documents\Qoder\2026-10-29\79e8bb2c"
git log --oneline -3                      # 顶部应是 r305 出货提交；看得到 spec 305 / 276 版本号
grep -n "versionCode\|versionName" app/build.gradle.kts | head -2   # 276 / 0.54.28-liangqing
adb devices                                # 只有 emulator-5554 正常；真机无线调试掉线是常态
bash .workbuddy/skills/liangqing-dev/gate.sh 2>&1 | grep GATE:     # 期望 PASS 942/0/0/8
```
- 以上数字是 **2026-11-09 18:4x 出货时实测**；过了一轮就会变，引用前按 §10 第 16 条当场重量。
- `gate.sh` 偶发 `build_ok=0` 但 stats 正常 = gradle daemon 瞬断，**重跑一次**；连续两次失败才是真错。
- 若模拟器不在线：`emulator -avd tdashcam_phone -no-snapshot-load`（AVD 名 `tdashcam_phone`），冷启约 40–60s；
  **绝不 `-wipe-data`**。先 `tasklist` 查 qemu/emulator 进程，它会自己退出，不是 adb 坏了。
  ⚠️ 若出现「一进设置页/图库就 SIGSEGV（exit 139）」+ `Failed to load opengl32sw` ⇒ 先加 **`-no-window`**；
  **仍崩就换 `-gpu guest`**（r305 实测：`-no-window -gpu swiftshader_indirect` 连崩两次，换 `-gpu guest` 后整轮稳定）。崩的是宿主侧合成器，不是业务代码。
- 接管本轮号：**r306 起**（队列：B1 真机补装 276 与目视、B7 两处远端手势补验、U2 图库卡顿（先真机 `dumpsys gfxinfo`）、A9 三页深色底待拍板）。`LqColor` token 化已于 r305 收官。

### 0.3 已解决的历史报障（背景知识，别当新 bug 重修）

**⭐ r279–r292 十四轮踩出来的四条，改这块代码前先读（血泪，全都会再犯）**
1. **`onSizeChanged` 驱动的尺寸状态，首组合必然是初值 0** —— 任何依赖它的 `coerceIn` / 除法 / 比例运算都必须先判零。**同一条坑踩了三次**：r283 修 frac 除法、r286 修 `pillTop`（`railHeight-60dp` = −60dp → `coerceIn` 空区间 → 真机进相册必崩）、r289 又因 r288 重写重新引入（`railHeight-130dp`）。**正解：在状态声明处收敛成一个 `measured: Boolean` 守卫，别在使用点逐行打补丁。**
2. **`pointerInput` 的 key 不能放 lambda，也不能放每次重组重建的 List** —— r281 放了 `enabledFor` lambda、r282 放了未 `remember` 的 `timelineMonths`，表现都是「拖到一半手势突然断/拖动完全无效」。**回调一律 `rememberUpdatedState`，key 只放稳定实例。**
3. **子节点 `combinedClickable` 会吃掉 down 事件，父级 `detectDragGestures` 默认看不到** —— 拖选死在列表模式的根因。要 `awaitEachGesture + awaitFirstDown(requireUnconsumed = false)` 并主动 `consume()`，同时在拖动期间阻断列表滚动。
4. **拖选语义要「只加选」** —— 旧实现「起点项已选中就取消它」，而多选模式下选区清空会自动退出多选 ⇒ 从已选中的那张起手拖＝当场清空退出，用户看到的就是「拖选没反应」。单项取消走点击 toggle 就够。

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

### 0.4 优化提案（r247 后全面审计；#1/#2/#4/#5/#8 已落地 r248–r252；**余 #3/#6/#7/#9/#10 等用户拍板——agent 不要代选**）

> 用户 2026-11-07 原话：「作为一个相册+照片视频清理功能的 APP，还能在哪些地方优化、完善的，明早我来确认。」
> 以下按「清理价值」排序，✅=建议做、❓=需要用户表态、量级=预估轮数。

**重复/相似清理方向**

| # | 提案 | 价值 | 量级 |
|---|---|---|---|
| 1 | ✅ **已处理组持久化**（✅ **r248 已出货**，spec 248，219/0.53.71）：`DuplicateHandledStore` + 已处理记录页（单个「重新处理」+「全部重置」带确认）+ 反馈区/空态入口；端到端实测跳过→重启隐藏→恢复回队列 | 清理队列真的越用越短；**恢复通道已含**（用户追问后拍板方案 A） | 已完成 |
| 2 | ✅ **清理战果统计**（✅ r249 已出货，220/0.53.72）：CleanupStatsStore 全 App 软删链尾端累加 + 重复清单空态「累计清理/待释放」两行 | 已完成 |
| 3 | ✅ **组内 >2 张的整组交互**：现在 3 张以上的组拆成两两配对逐对看；可改「一组 N 张、勾选保留哪 1 张、其余全删」的整组批次交互 | 大组（连拍/截图连发）不用一轮轮配对 | 1–2 轮 |
| 4 | ✅ **视频重复查重 v1**（✅ r251 已出货，223/0.53.75）：三要素保守口径（时长秒+分辨率+大小±2%）+ 视频模式报告列表逐个删除；转码副本故意不抓 | 已完成，命中率待真机 |
| 5 | ✅ **NAS 内重复文件报告 v1**（✅ r252 已出货，224/0.53.76）：同字节 ≥1MB 成组、快照零请求数据源、只读红线文案 | 已完成，UI 目视挂账 |

**相册/清理全局方向**

| # | 提案 | 价值 | 量级 |
|---|---|---|---|
| 6 | ✅ **「清理中心」聚合页**：重复照片/相似/屏幕录制/大视频等专项入口现在散在牌堆顶栏与整理范围页；收拢成一页，每项带「待清理 N 张」角标 | 入口可发现性（同 r190 分组 chip 的问题模式），清理动作一站式 | 1 轮 |
| 7 | ✅ **存储占用总览**：设置或图库页加「本机照片占 X GB · 视频 Y GB · 可释放约 Z GB（重复+回收站）」总览条，点各段直达对应清理 | 用户决策依据（先清哪类） | 1 轮 |
| 8 | ✅ **回收站 30 天自动过期**（✅ r250 已出货，221/0.53.73）：RecycleExpirePolicy + 打开回收站页触发 commitTrashDelete（去向随既定模式）+ 页内开关默认开 | 已完成，真机实删全链路待目视 |
| 9 | ❓ **大文件/旧照片筛选维度**：时长筛已有（r239）；再加「大小 ≥ X MB」「拍摄年份」筛选，直接列最占空间的 | 清理效率；与月份三级下钻的时间筛选并存不冲突 | 1 轮 |
| 10 | ❓ **每周清理提醒通知**：r243 已有通知渠道，可加「本周新增 N 张照片，含 M 张疑似重复」的周提醒（可关） | 拉回访；通知要克制（用户对打扰敏感，r200 通知可关的先例） | 1 轮 |

**顺手小项（不单独成轮，跟着相关改动捎带）**
- 重复清单空态文案补「已省 X MB」（跟 #2 一起）。
- 重复清单顶部「N 对」旁加当前进度「第 k / n 组」（跟 #1 一起，有游标后顺手）。
- `192.168.6.232:5555`（X4-50）是外部设备，adb 列表里常驻但不装两清。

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
| **真机** | 小米 14，型号 **23127PN0CC**（`product:houji`），**1200×2670 / density 480**，Android 16，**无线调试**。`adb devices -l` 可能同时列出服务名形式（`adb-e152f205-LjxeRr._adb-tls-connect._tcp` 与带空格的 `… (2)._…`，**用不带空格那条**）与 `IP:端口` 形式（r265 实测是 `192.168.6.189:39757`）—— **端口每次重连都变**，先 `adb mdns services` 现取。⚠️ `192.168.6.232:5555`（X4-50）是外部设备，**按规矩不装两清** |
| Gradle | `cmd //c "gradlew.bat <task> --console=plain"`（Git Bash 下直接调 gradlew.bat 不可靠） |
| Node | 可用（解析 XML、跑临时脚本） |
| Python | **stdlib 可用**（`python -c` 跑 re / xml.etree 聚合单测结果、解析 dump 都行），但 **PIL 没装**；像素取样改用 PowerShell `System.Drawing`（`[System.Drawing.Bitmap]::FromFile(...).GetPixel()`） |
| git | 已装 2.56，身份 Xingcong <xingcong@local>；每轮独立 commit |

### Windows / 工具坑（全部踩过）

- **`adb shell` 带 `/data/...` 路径必须 `MSYS_NO_PATHCONV=1`**，否则被改写成 `C:/...`。
  每一条 adb 命令都要带这个前缀。
- `timeout /t N` 报错立即退出（等于没等）→ 延时用 `sleep N`（Git Bash）或 `ping -n N 127.0.0.1 >nul`。
- **多设备必须显式 `-s emulator-5554` 或 `-s <IP:端口>`**（r265 实测 `e152f205` 这种短名已不可用），绝不误操作真机或 X4-50。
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

# 全量单测（r297 出货时实测基线 912 / 0 failures / 0 errors / 8 skipped —— 这个数字每轮会变，用前先看 §0.1 或当场跑一次）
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

- 当前：`versionCode = 276`，`versionName = "0.54.28-liangqing"`（r146 起包内版本与文件名重新对上，见 3.1）
- ✅ **r305 已于 2026-11-09 出货**：`两清-r305-LqColor全页token化-0.54.28.apk`（69,356,957 B，md5 `61a631c5bc427f4eaf00c5cf12c2fa41`，spec 305）· **本轮**。
  · 需求来源：用户「请继续吧」。真机侧 B1/B7/U2 全卡在设备离线，只剩代码侧这件 2026-11-08 22:0x 已拍板的事（「以多数页为准」），方案 §9.3 原本排在 r296，被压了九轮。
  · 开工先重量：37 个文件 / **170 处** `if (isDarkTheme) X else Y`（比方案文档记的「38 文件 / 150 处」多，r294–r304 又添了几处），按角色聚成 32 种形态。
  · 实现：`LqColor` 新增 **14 个页面级 token**（`background`/`card`/`cardElevated`/`fillOnCard`/`fillStrong`/`primaryText`/`divider`/`controlTrack`/`inputFill`/`elevatedControl`/`onElevatedControl`/`actionSurface`/`onActionSurface`/`inverseSurface`），**143 处 / 33 文件**换成调用。口径「只有 `primaryText`（19 处 `CatBlack`/`1C1C1E` → 纯黑）与 `background`（1 处 `WarmWhite` → `#F2F2F7`、`CatBlack` → 纯黑）会变色，其余 12 个 token 与旧字面量逐位相等」⇒ 无计划外观感变化。
  · **中途踩坑**：替换脚本把 `LqColor.kt` 自己的 14 个函数体也换了 ⇒ 变自递归（能编译、一跑就栈溢出）。当场回填 + 加「跳过 token 定义文件」护栏 + 「定义体内不得再出现 `LqColor.xxx(dark)`」自检。教训：**token 定义与调用点替换必须隔离**。
  · 两道脚本自检：① 按参数名判角色，查错配 ⇒ **0 处**（唯二命中经人工核对是 `Modifier.background(color = ...)`）；② 残余盘点 ⇒ **24 处**未 token（半透明 10 / 一次性单例 7 / 选中反色胶囊 2 / 非颜色分支 5），逐条给理由。
  · TDD +12 条 `LqColorTokenTest`（把拍板取值钉成断言，含「不得等于 `WarmWhite`/`CatBlack`/`1C1C1E`」的反向检查）⇒ `gate.sh` **PASS 942/0/0/8**、`aapt2` **276/0.54.28**、18 dex 最高 **`AlbumViewScreenKt` 238**（`DeckScreenKt` 239→234，本轮改过，属预期）。
  · 设备（模拟器 276）：浅色 5 张 + 深色 7 张共 **12 张截图**（首页/回收站/设置/图库/相册宫格+列表/整理范围/确认弹窗）逐张目视，无白底白字、无黑底黑字；FATAL/ANR **0**；主题还原 `LIGHT`。
  · ⚠️ **留一处待拍板**：引导/须知/个性化三页仍自带一套深色底（`#1A1A1A`，非纯黑）⇒ **A9**，按规矩没擅自改。
- ✅ **r304 已于 2026-11-09 出货**：`两清-r304-远端查看器手势与回收站时间-0.54.27.apk`（69,356,957 B，md5 `d1d5e5dee88c5480b2abb75a81ceed09`，spec 304）· **本轮**。
  · 需求来源：用户回归「这个项目回来了，请仔细阅读相关文档，然后继续。」⇒ 按 §0.1 欠账优先级取 **U4 远端查看器手势**（真机离线挡 B1、U2 要真机 gfxinfo、`LqColor` 需逐页回归）。开工前三问按硬规矩拿到拍板：**远端下滑 = 忽略/放行**、**隔离区上滑 = 松手即删**、**回收站列表副标题 = 补删除时间**。
  · 实现：① 新文件 `ViewerSwipeHints`（68 行）把提示条文案/配色/图标参数化，三套语义 `Local` / `NasQuarantine`（金黄「松手移入隔离区」+ 灰「松手忽略这一项」）/ `Quarantine`（红「松手彻底删除」+ 蓝「松手下滑还原」）；`SwipeableViewerOverlay` 增 `swipeHints` 默认 `Local` ⇒ 既有 7 个调用点零改动。② NAS 独有 / 大小不同（复合键 `nasKey|phoneKey`，回调 `substringBefore('|')`）/ 隔离区三页接线，`onDeleteEntry` 仍接 `canCleanUp` 熔断闸。③ 修 `coerceIn(0, total-1)` 空区间崩溃隐患（`ViewerSwipePolicy.initialPage` + 零条目自动收起）。④ **修长期真 bug**：`ignoreIdentities` 只改 `state` 不改 `proposed`，而 `currentBacklog` 首读 `proposed?.backlog` ⇒ 忽略后清单不刷新；新增 `BacklogReport.hidingIgnored` + `applyIgnored` 双路。⑤ 新文件 `RecycleRowLabel`（46 行）给回收站列表行补 `MM-dd HH:mm`，2000 年门槛挡旧账本迁移补的假时间戳。
  · TDD +9 条（`ViewerSwipePolicyTest` +2 / `RecycleRowLabelTest` 新 5 / `BacklogIgnoreTest` +2）⇒ 完整 `gate.sh` **PASS 930/0/0/8**、`aapt2` **275/0.54.27**、18 dex `dexdump` 最高 **239 不变**（`SwipeableViewerOverlayKt` 121 / `ViewerSwipeHints` 20 / `RecycleRowLabel` 15 / `BacklogKt` 16）。
  · 设备（模拟器 275 + mock NAS）：NAS 独有上滑/下滑两条提示条、隔离区上滑/下滑两条提示条**全部目视**；忽略后 **228→227→226**（修 bug 后）、查看器页码 `26/226`；隔离区上滑真删（PROPFIND **2→1**）、下滑还原（MOVE 回原路径 + **查看器自动收起**）；回收站列表深浅双主题带时间；FATAL/ANR **0**。
  · ⚠️ **未验**：大小不同页（模拟器 `0 项 · 已熔断`，代码与 NAS 独有同款）、NAS 独有上滑隔离的实际执行（`matchRate 0 < 0.8` ⇒ `canCleanUp=false` 被既有安全设计挡住，非 bug）⇒ 挂 **B7**。
  · 环境插曲：模拟器三次 SIGSEGV（`Failed to load opengl32sw`，崩在宿主窗口合成路径），`-no-window` 启动后自愈，未 wipe-data。
- ✅ **r303 已于 2026-11-09 出货**：`两清-r303-滚动条同步与图标收敛-0.54.26.apk`（69,340,573 B，spec 303）。
  · 需求来源：用户一条消息里的四项 UI 报障（切换图标太大 / scrollbar 要跟手 / 行程端点到首末行中线 / 现在滚动高度太矮）。
  · 实现：`ViewModeToggle` 增 `iconSize: Dp = 20.dp`，`ModeIcon` 在 83% 内盒绘制（点击区仍 34dp，7 页零调用点改动）；新增纯函数 `ScrollbarProgress.fraction`（分母 `total - visible`，防除零）+ 7 单测；`MonthTimelineRail` 增 `progress`，拇指走 layout 阶段 `Modifier.offset { IntOffset(...) }` 逐帧跟手；`AlbumViewScreen` 用 `railItemHeightPx` / `railProgress` / `railHalfRow` 把 rail 行程从写死 `60/240dp` 改成「内容 padding + 半行高」；`CollectionScreen` 接 `progress`。中途发现相册页 rail 只由宫格分支渲染（r278）⇒ 我为列表加的同步分支不可达，已收掉。
  · 门禁：完整 `gate.sh` **PASS 921/0/0/8**（914 + 7 新测试，无新增 skip）、`aapt2` **274/0.54.26**、18 dex `dexdump` 最高 **239 不变**。
  · 设备（模拟器 274，浅+深）：切换字形 **52×52 → 44×44 px**，与同行「⋯」11×41 px 齐平；rail 拇指顶部 **473..608**（首行中线 ≈470）↔ 滚到底 **1855..1986**（末行中线 ≈1989）；深色 rail 灰白胶囊清晰；FATAL 0；探针相册 `zzr303` 已删净（含媒体索引）。
- ✅ **r302 已于 2026-11-09 出货**：`两清-r302-D组dormant清理-0.54.25.apk`（69,324,185 B，spec 302）· **本轮**。
  · 需求来源：§0.2-D 长期挂着的 dormant 死代码（r299 删图库系统相册入口后遗留）；真机仍离线、U2 要真机基线、U4 涉 NAS 删除红线 ⇒ 选本轮唯一可安全落地项。
  · 实现：删 `SystemAlbumViewScreen.kt`（1047 行）、`SystemAlbumSelectionPolicy.kt`（45 行）与其 7 单测、`AppScreen.SYSTEM_ALBUM_VIEW`（+`parent` 映射）、`AlbumDialogs.kt` 文末 `AlbumDeleteConfirmDialog`（109 行）；`MainActivity` 删 import / `selectedBucketName` / `systemAlbumViewContent` 整块（60 行）/ `when` 分支，`onSystemBucketClick = { }`（形参链保留）。**保留**：`CategorizedAlbumsView` 的 `systemBuckets`/`onSystemBucketClick` 形参与不渲染段、`DeckGalleryGrid` 的 `systemBuckets = null`、`AlbumManager` 的系统桶数据源（手机图集仍在用）。
  · 门禁：完整 `gate.sh` **PASS 914/0/0/8**（921 − 7 条 dormant 测试，无新增 skip；`--rerun-tasks` 全量）、`aapt2` **273/0.54.25**、根目录 `两清-r302-D组dormant清理-0.54.25.apk`、18 dex `dexdump` 最高 **239 不变**（`AlbumViewScreenKt` 234、`AlbumDialogsKt` 178、`RecycleBinScreenKt` 149、`TrashConfirmCopy` 19），APK 内 `SystemAlbumViewScreenKt` **0 命中**。
  · 设备（模拟器 273）：图库「手机图集 · 7 个图集」照常（无系统相册段，与 r299 一致）→ 点 Camera 瓦片进相册页「Camera / 1 张照片 · 4 个视频」→ 返回回图库（`parent` 删值后仍正确）→ 回收站「6 项待处理」正常，`FATAL EXCEPTION` / `ANR in com.liangqing` **0**。非 UI 改动，未做双主题截图（界面应与 272 逐像素相同）。
- ✅ **r301 已于 2026-11-09 出货**：`两清-r301-回收站弹窗两层-0.54.24.apk`（67MB，spec 301）。
  · 需求：r298 第 2 项「回收站删除/清空弹窗太多」→ 用户看过方案与可点原型（`docs/RECYCLE-DIALOG-SIMPLIFY-PLAN-2026-11-09.md`、`docs/recycle-dialog-prototype.html`，提案提交 `17c750a`）后回「就按照推荐的来」⇒ 落地**方案 A**。
  · 实现：新增纯函数 `TrashConfirmCopy`（`DESTINATION` / `FREE_SPACE` / `singleBody` / `batchTitle` / `batchBody` / `clearBody`）；`RecycleBinScreen` 增 `pendingBatchDelete` + 第三个 `TabulaDialog`（批量补上页面确认），单张/清空文案改用统一函数；`MainActivity` **删** `pendingTrashChoice` 状态与全局去向 `AlertDialog`，三回调直连 `commitTrashDelete(..., TrashDestination.SYSTEM)`。结果：单张 3→**2**、批量 2→**2**、清空 3→**2**，三入口一致，去向与「要真正释放空间」提示一条不丢，清空仍保留 r147 分相册明细。
  · TDD：`TrashConfirmCopyTest` 6 条先红（`Unresolved reference`）→ 绿；完整 `gate.sh` **PASS 921/0/0/8**（915+6）、`aapt2` **272/0.54.24**、18 dex dexdump 最高 **239 不变**（`RecycleBinScreenKt` 149 / `TrashConfirmCopy` 25）。
  · 设备（模拟器 272，浅色 + 深色）：清空 7 项 → 页面弹窗明细 `2+2+3=7` 守恒 + 两句新提示 → 确认后**直接**系统框（MediaProvider「Allow 两清 to move 7 items to trash?」）→ Deny → 7 项原样；批量（长按 1 项 → 彻底删除）→ 页面弹窗「移入系统最近删除（1 项）」→ 系统框 → Deny；单张（查看器 3/7 → 彻底删除）→ 页面弹窗新文案 → 系统框 `zz-b1.jpg` → **Allow** → 账本 7→6、查看器 3/6、FATAL 0；深色清空弹窗 `.shots/r301_dark_clear_dialog.png`。
- ✅ **r298 已于 2026-11-09 出货**：`两清-r298-恢复系统相册入口与图标统一-0.54.21.apk`（67MB，spec 298）· **本轮**。
  · 用户一次给 8 项报障，本轮销 4.5 项：**A7 恢复系统相册区入口**（`DeckGalleryGrid.kt:202` 透传实参，并把被 `hideHeaders` 藏掉的「系统相册」段头改无条件渲染）、**切换图标去白框**（`ViewModeToggle` 去白底、18→24dp、跟随 `textColor`，4 调用点覆盖 7 页，**A6 销账**）、**四清单多选态隐藏筛选 Dock**、**顶部说明两端对齐**（`fillMaxWidth + TextAlign.Justify`，5 页一处改）、**手机独有视频缩略图**（`VideoTileFrame`）。
  · 门禁：完整 `gate.sh` **PASS 912/0/0/8**（纯 UI，无新增单测，如实记录）、`aapt2` **269/0.54.21**、18 dex **30,049 类 / 67,217,836 字节**、最高 `DeckScreenKt` **239 不变**、`CollectionScreenKt` 210 / `CategorizedAlbumsViewKt` 163。
  · 设备（模拟器 269）：图库页出现 **「系统相册 7 个」段头 + 行式列表**（A7 生效，`.shots/r298_gallery_system_album.png`）；顶栏切换图标**无白框、与右侧「⋮」同尺寸同色**（在 `zz-r258-empty` 相册页实拍）。⚠️ 四清单模拟器全 0 项 ⇒ 多选隐藏筛选 / 说明对齐 / 视频缩略图**无设备目视**，只有代码对照（与已验过的页面同款），真机必须补。
  · **剩余 3.5 项**（回收站弹窗简化 / 图库进浏览页卡顿 / NAS 大图清晰度 / 远端查看器手势）已只读调研完毕，**行号与结论写在 spec 298 文末**，下一轮直接照做、别重查。
- ✅ **r297 已于 2026-11-09 出货**：`两清-r297-系统相册页多选链与列表切换-0.54.20.apk`（67MB，spec 297）· **本轮**。
  · 需求：§0.2 R297 / 方案 `docs/VIEW-CONSISTENCY-PLAN-2026-11-08.md` §7 审计结论「系统相册页整条多选链缺失」。用户「项目回来了，继续完成未完成的任务」。
  · 实现（`SystemAlbumViewScreen.kt` 单文件 + 新纯函数 + 单测）：复用 r293 `StringDragSelectState`、r295a `ViewModeToggle`、`SelectionBadge`、`BatchActionBar`、`AlbumPickerDialog`；补齐双态顶栏（取消/已选 N 项/全选）、多选态 `BackHandler`、筛选裁选区、宫格与列表两套拖选、长按进多选、点选 toggle、选中圈门控、批量条（复制到图集/分享/删除）、删除确认框、`viewMode` + `listState` 列表分支；点标题回顶与时间轴比例拖动改成 **mode-aware**。
  · TDD：`SystemAlbumSelectionPolicyTest` 7 条先红 8 处 `Unresolved reference` → `SystemAlbumSelectionPolicy` 落地转绿（905→**912/0/0/8**）。列表行几何 12/8/8 + 56dp + 8dp/12dp 圆角与手机图集页、回收站逐项一致；设备实测行左缘 53px、步长 210px。
  · 门禁：完整 `gate.sh` **PASS 912/0/0/8**、`aapt2` **268 / 0.54.20**、全量 18 dex **30,049 类 / 67,217,108 字节**、`DeckScreenKt` **239 不变**、`SystemAlbumViewScreenKt` **169**。模拟器装 268、深浅双主题各一遍、`FATAL EXCEPTION`/`VerifyError` **0**。
  · ⚠️ **取证口径**：考古发现 `DeckGalleryGrid.kt:202` 把 `systemBuckets` 硬编码成 `null`，**正式包里该页 UI 不可达**；设备证据来自**验机包**（只临时把那一行改成实参打开入口，验完立刻还原 + 重装正式包 + 切回浅色，`git status` 复核只剩本轮 4 个文件）。**出货包不含该改动**。
  · 设备实测（验机包）：顶栏 `content-desc`「当前宫格，点按切换到列表」→ 点一下变「当前列表…」且 4 行列表出现；长按→「已选 1 项」+ 选中圈 + 三钮批量条；点选 1→2→1→4→0（0 项仍留在多选）；拖选 1→3（前进）→2（回退）→1（回起点）；删除确认框只点「取消」未执行。截图 `.shots/r297_*`。
  · **⚠️ 新挂账 A7（待用户拍板，不擅自改）**：系统相册区入口要不要恢复；不恢复则本轮补齐的能力看不到，恢复则图库页多出一段系统相册列表（改变既有简化形态）。另：该页顶部信息仍只有「月度 + 地点」、无时间分组与双指变列数 ⇒ 建议排 **r299**。
- ✅ **r296 已于 2026-11-08 出货**：`两清-r296-回收站双模式-0.54.19.apk`（spec 296）· **本轮**。
  · 需求：承接 r295a 挂账的 r295b（用户「请继续」）；同轮用户追加「梳理完善交接文档」。
  · 实现：`RecycleBinScreen` 加 `viewMode` + `listState`，顶栏右侧首部插 `ViewModeToggle`（复用 r295a 那枚 34dp 白底单图标构件 ⇒ 全 App 第 **6** 页）；内容区按模式二选一，**列表分支复用同一份 `gridCells`**（含分组标题）与同一套拖选/选中/查看器/长按进多选链路；新增 `RecycleListRow`（56dp 缩略图 + 文件名 + 「大小 · 类型」+ 多选态选中圈）。
  · **几何逐项对齐另两页列表**：56dp / 8dp 圆角 / 12dp 卡片 / 8dp 内边距 / 12dp 图文间距 / 卡片色 `White`·`#1C1C1E` / 选中圈仅多选态（对照 `MediaBrowser.kt 列表分支的 Row`、`AlbumViewScreen 列表分支的 Row`）。唯一不一致是列表容器间距最初写 4dp/4dp，按「以多数页为准」改成 **12/8/8**。
  · 门禁：GATE **905/0/0/8**、`aapt2` **267 / 0.54.19**、dex 新口径 **29,999 类 / 67,134,700 字节**、`RecycleBinScreenKt` **148** 寄存器（`DeckScreenKt` 仍 239）。⚠️ 本轮纯 UI 复用、**未新增单测**（如实记录）。
  · 设备实测（模拟器 267）：宫格↔列表来回可逆、点选加 1→3 / 取消 3→2 / 重新加选 2→3、拖选前进 1→3、回退 3→2→1（起点保留）、`还原` 真生效 8→7 项且**保持列表视图**、`彻底删除` 走全局统一确认框（点取消未执行）、深浅双主题各一遍、FATAL **0**；截图 `.shots/r296_*.png` 5 张（`.shots/` 已 gitignore）。
  · **按规矩报用户待拍板**：回收站列表副标题要不要补删除时间（A5）；深色下白底图标要不要改深色底（A6）。
  · **剩余挂账**：r297 系统相册页整条多选链 + 列表切换；r298 `LqColor` 全页 token 化；真机 263–267 补装挂 B1。
> **r295a 及更早的逐轮出货条目（含根目录旧包索引、r97–r123 已不在根目录的包清单）已整段搬到 `docs/HANDOFF-存档-2026-11-09.md`「A. §4 旧出货条目」**，参考时注意其中的「根目录现存 N 个包」是当时快照。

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
| `ui/theme/LqColor.kt` | **颜色 token（r260 起）**：`AccentBlue = 0xFF007AFF`（生效态/链接唯一蓝）、`SecondaryTextLight/Dark = 0xFF666666 / 0xFFB0B0B0` + `secondaryText(dark)` + `@Composable secondaryText()`。**浅色侧的次要文字灰全 App 只有这一个出处**；⚠️ 深色侧还剩 **2 处**字面 `8E8E93`（`SettingsScreen:203` / `TutorialScreen:107` 的 `isDarkTheme` 分支，5.22:1 过 AA、只是没并到 token 的 7.85），另有 3 处 `iOS18TextSecondary`（#81，整页写死白）—— r265 实测，别再写"已收完"；不直接用 `colorScheme.onSurfaceVariant`，因为 `liquidGlassEnabled` 那套优先级最高、把这一位定成 4A4A4A（深色 1.92:1 不达 AA）。两条 WCAG 算式测试钉在 `LqDesignTokensTest`（浅 5.15 / 深 7.85 ≥ 4.5）。|
| `ui/theme/LqRadius.kt` | **圆角 token（r260 起）**：`Chip 10 / Tile 12 / Pill 22 / Sheet 24` + `shape(radius)`。新界面的胶囊/瓦片先从这里取，别再写裸 `RoundedCornerShape(20.dp)`。|
| `ui/components/SwipeableViewerOverlay.kt` | **全 App 唯一查看器**（r153 起回收站也用它，自绘 `FullScreenViewer` 已删）：本地 `images` 或远端 `remoteItems`（`RemoteViewerEntry` 含 url/authHeader/facts/preview/localUri/aspectRatio）；翻页、页码、Genie 入场、双指缩放/双击 3x、信息胶囊+抽屉、`RemoteViewerPage`（三级加载、比例上报、视频鉴权播放）、`isViewerVideo()`；可选 `actions: (@Composable (ImageFile) -> Unit)?` 槽（回收站的还原/彻底删除） |
| `ui/components/MediaInfoSheet.kt` | 信息胶囊 `MediaInfoPill`、抽屉 `MediaInfoSheet`、**视频播放面 `VideoPlayerSurface`**（自绘控制栏、8 秒看门狗、`onAspectRatio` 回调、`bottomInset`） |
| `ui/components/EmptyStateView.kt` | **全 App 统一空态**（图标圆底 + 标题 + 描述 + 可选动作） |
| `ui/components/PullRefreshGrid.kt` | **下拉刷新统一入口**：`PullRefreshGrid(refreshing, onRefresh, modifier, indicatorTopInset = 0.dp, content)` —— ① `modifier` 必须**原样透传**给 `PullToRefreshBox`，否则 `Modifier.weight(1f)` 被吃掉、底部批量动作栏被挤出屏幕（r121 踩过）；② **r150 起页面本身不下拉、不回弹**，只有 `PullToRefreshDefaults.Indicator` 挂在 `align(TopCenter).offset(y = indicatorTopInset)` 上，图库主页传量到的 `topPadding`（其余四页的框本来就在顶栏外，传 0）；③ 圈要转到真刷完：调用方 action 必须 await 它**真正该等的那件事** —— |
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
| `ui/screens/RecycleBinScreen.kt` | 回收站：空态 `EmptyStateView`、右上「清空」、排序/分组开关、自检行（含展开清单）、**r296 起宫格/列表双模式**（`viewMode` + `listState`；列表行 `RecycleListRow` 复用同一份 `gridCells` 与同一套拖选/选中/查看器链路；顶栏 `ViewModeToggle` 与另两页同款） |
| `ui/screens/RecycleGrouping.kt` | 回收站分组的**纯函数**：`cells(images, groupByAlbum, sortDescending): List<RecycleCell>`（`Tile`/`Header`），`UNGROUPED = "未分类"`；有 `RecycleGroupingTest` 守恒断言 |
| `MainActivity.kt` | 全部路由与屏幕装配；`performTrashDelete()` 按厂商分流，`performDeleteBatch(recordToRecycleBin)` 决定是否写 App 回收站，`commitTrashDelete()` 先分流"文件已不在"的旧条目 |
| `data/repository/RecycleBinManager.kt` | 回收站持久化，**Mutex 串行化全部写操作**（修过"恢复后又出现"竞态） |
| `data/repository/PerceptualHash.kt` | **dHash 全链路**：9×8 差分哈希（两条解码路径 `BitmapFactory` + `ImageDecoder` 兜底，**语义必须一致**）+ `hammingDistance`。阈值口径：≤6 高度相似、>14 大概率不相似。|
| `data/cache/ImageHashCache.kt` | 指纹缓存（SharedPreferences `tabula_image_hash_cache`）：键 = **content URI 字符串**，`hash_*`/`status_*` 成对，`Long.MIN_VALUE` = 失败标记；`__cache_version__` 见 `HashCachePolicy`。**`clearFailures()` 是同版本失败的唯一排队出口**（r264），别在批量替换时把它自己的定义改掉（见 §10 编译器那条）。|
| `data/cache/HashCachePolicy.kt` + `HashBackfillPolicy.kt` | 两个纯函数集中地：`needsRecompute`（**当前版本的 FAILED 不再自动重算**）与补算编排（`pendingKeys` / `progressText` / `outcomeText` / `diagnosticsLine`）。文案判定都在这里，**界面只做显示**，所以宽度类结论要按 §10 第 15 条在第二台设备重验。|
| `data/cache/HashBackfillProgress.kt` | Worker 写、页面每秒读的那份 prefs（`liangqing_hash_backfill`）：`running/done/total` + **全库口径 `computed/failed/reason`**（r265；r264 的 `last_*` 已弃用）。`idle()` 只解除 running、**不清空失败面**。|
| `photos/hash/HashBackfillWorker.kt` + `HashBackfillScheduler.kt` | 后台分批补算（`BATCH_SIZE=1500`，**故意不设充电/空闲/网络约束** = 用户 2026-11-06 拍板）与排队入口 `enqueueIfNeeded`（MainActivity 启动 + 进重复清单页各一次）。全程只读 MediaStore 与图片字节。|
| `data/repository/SimilarGroupDetector.kt` + `SimilarPairPolicy.kt` | 相似分组与成对判定。**`contentMatches` 只有两条路**：有指纹要 `≤6`；无指纹要"字节数 + 分辨率全等"兜底 ⇒ 看到"字节数不同的两张被配成一对"就是指纹真的在参与（r265 真机 745 对的第一对即此）。|

### 5.4 规格文档（改需求的唯一依据）

- `docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`
  —— 按编号逐条追加，**当前到第 194 条**，新条目编号顺延。
- `docs/superpowers/specs/2026-10-30-history-drift-ux.md`

---

## 6. 功能现状（含"已实现但待真机验"的项，见第 8 节表格）

> ⚠️ **读本节先看这条时间线**：图库「系统相册」入口 **r299 起不再渲染**（`DeckGalleryGrid` 传 `null`，用户拍板删除），`SystemAlbumViewScreen` **r302 已整页删除**。所以本节、§7、§8 里凡是提到「系统相册页 / 系统相册段」的句子，**一律是历史描述**（当时的实现与验收），不代表现存代码；要看现状只读 r299/r302 之后的条目。`AlbumManager` 的系统桶数据源**仍在用**（手机图集靠它构建），别顺手删。

- **NAS 总开关**：关掉后设置页只留开关；图库不显示 NAS 清单段；整理范围不显示 NAS 段。
- **冷启动底色（r162）**：窗口背景走 `@color/lq_window_background`（values 浅 `#FAF9F7` / values-night 深 `#1A1A1A`），
  用户在 App 内手动选深/浅时 `MainActivity.applyWindowTheme()` 在 `super.onCreate` 前 `setTheme` 覆盖系统昼夜 ——
  **别再往主题里塞写死的白色 windowBackground**，夜间会重新闪白。
- **图集排序（r163 定 / r169 修回）**：默认 = **按图集张数倒序**（`AlbumManager.defaultOrderComparator`，并列再按 `order`、名称），
  管住图库网格 + 下滑归档标签两处。用户唯一能改变顺序的入口是 设置→图集标签管理→**长按行拖动**
  （图库瓦片长按拖也一样），拖完写手动锁（保持天数 = 「拖动排序保持」，默认 7 天），到期自动回落成按张数倒序。
  **锁内按 `Album.order` 排**（`albumsForDisplay`，r169 修回：曾误按使用得分排，导致拖完一刷新就弹回）。
  ⚠️ 历史上那条"按使用频率得分自动排序"已退役，**页面上不再有「智能排序」一节**（4 个 `smartSort*` 偏好里 3 个是死的，已删）。
- **页头三族规则（r260 定，别再"顺手统一"）**：① **独立页页头 = `LqFont.Title`(20)** —— 回收站 / 设置 / 重复照片清理 / 相册详情 / 系统相册；② **牌堆头部槽位 = `LqFont.Display`(28)** —— 日期与「图库」两个 tab 共用同一档，所以切 tab 不跳号；③ **全屏 hero 大字 = `LqFont.Display`(28)** —— 引导 / 须知 / 干得漂亮 / 关于页 logo 下的应用名。r260 之前我曾把"图库 28 vs 回收站 20"当成不统一报上来，按角色查完是**三族各自一致**，那条不成立。真机 bounds 佐证：独立页标题 80px、牌堆头 112px（比值 20/28）。
- **删/改一个顶层符号，靠编译器不靠 grep（r263 血的教训）**：r263 想删 `TutorialScreen` 的文件级 `private val secondaryTextColor`，按文本批量替换 `secondaryTextColor = secondaryTextColor` 命中 23 处 —— 其中 **22 处传的是同名局部变量或参数**（同文件有主题感知的局部 `val secondaryTextColor = when {…}`，三个子组件又各有同名参数），真正指向文件级常量的只有 1 处，是编译报 `Unresolved reference` 才暴露的。正确做法：**`git checkout` 回退 → 只删定义、不动任何引用 → 让编译器逐处指出真正的消费者 → 只改那几处**。同名遮蔽会让任何文本匹配失真，这条对 Kotlin 尤其致命。
- **生效态颜色一律走 `LqColor.AccentBlue`（r260 起）**：不要退回 `MaterialTheme.colorScheme.primary` —— 真机浅色实测 primary 是近黑 rgb(55,55,56)/26,26,26，与未激活灰只差一档灰度，靠颜色表达状态就等于没状态（r255→r256→r260 三次踩在同一条上）。圆角同理按角色取 `LqRadius.Chip/Tile/Pill/Sheet`，不要新写数字。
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
- **宫格/列表能力矩阵（r296 当场核过，用户 21:25 硬规矩要求各页对齐；改动前先照此表逐页对照）**：

  | 页面 | 宫格↔列表切换 | 列表行内容 | 列表容器几何 | 多选链（长按/拖选/选中圈/全选/BackHandler/动作栏） |
  |---|---|---|---|---|
  | 图库主页（牌堆/瓦片） | ❌ 不适用（结构本质不同） | — | — | 牌堆有长按拖选日段；瓦片页无 |
  | 手机图集页 `AlbumViewScreen` | ✅ 共用一个 `ViewModeToggle` | 56dp 缩略图 + 文件名 + 副标题 | 12/8/8 | ✅ 完整 |
  | NAS 四清单 + 隔离区 `MediaBrowser` | ✅ 同一构件（一处覆盖 4 页） | 同上（副标题 = 路径尾 · 大小 · 时间） | 12/8/8 | ✅ 完整（`detectSelectionDrag`） |
  | 回收站 `RecycleBinScreen` | ✅ **r296 新增** | 同上（副标题 = 大小 · 类型） | **12/8/8**（r296 对齐） | ✅ 完整（`gridDragHandlerString`） |
  | 系统相册页 | ❌ **整条缺**（无切换、无多选链） | — | — | ❌ 待 r297 |
  | 重复照片清理 | ❌ 不适用（专用两两对比页） | — | — | 有自己的批量语义 |

  ⚠️ 列表视图几何 = 横 12dp / 纵 8dp / 行距 8dp（`MediaBrowser.kt:404`、`AlbumViewScreen.kt:1085`、`RecycleBinScreen.kt` r296）；宫格视图是 4dp/2dp 密排，**两者不可互相套用**。⚠️ 拖选手势在**非多选态是刻意的 no-op**，全 App 统一「长按进多选后才能拖」。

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
| r109 | **建议 7 系统相册页补筛选/排序栏**（⚠️ 该页 r302 已删，本条仅历史）：`SystemAlbumViewScreen` 接入 `CollectionFilter`/`CollectionSort`/`FilterChipMenu`（与相册详情页、四清单页同一套），并传入 `mediaFeatures`；查看器翻页范围改为筛选结果。**模拟器进不去这一页**（该 AVD 无系统相册分区），观感待真机验 |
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
| **R305 ✅** | ~~`LqColor` 全页 token 化~~ | ✅ **r305 已出货（spec 305，276/0.54.28）**：37 文件 / **170 处**深浅三元式按角色聚成 **14 个 token**，**143 处 / 33 文件**换成调用（`background` 21 / `card` 23 / `primaryText` 43 / `fillStrong` 12 / `fillOnCard` 10 / `elevatedControl` 7 / `cardElevated` 6 / `divider` 4 / `onElevatedControl` 4 / `controlTrack` 3 / `actionSurface` 3 / `onActionSurface` 3 / `inputFill` 2 / `inverseSurface` 2）。口径「**除 `primaryText` 与 `background` 两个拍板归一的角色，其余逐位沿用旧值**」⇒ 无计划外观感变化；齐次自检 ① 角色错配 **0 处** ② 残余 24 处逐个定性（半透明 10 / 单例色 7 / 反色胶囊 2 / 非颜色分支 5）。TDD +12 ⇒ GATE **942/0/0/8**、dex 最高 `AlbumViewScreenKt` 238；设备深浅 12 张截图全过、FATAL/ANR 0。⚠️ 遗留 **A9**（引导三页深色底 `#1A1A1A` 未并入「深背景纯黑」，等拍板）。⚠️ **踩坑记录**：替换脚本把 `LqColor.kt` 自身函数体也换了 ⇒ 14 个 token 变自递归；已加「跳过定义文件」护栏 |
| **R304 ✅** | ~~U4 远端查看器手势 + 回收站列表补删除时间~~ | ✅ **r304 已出货（spec 304，275/0.54.27）**：`ViewerSwipeHints` 参数化提示条（`Local` / `NasQuarantine` / `Quarantine` 三套语义，默认值保既有 7 调用点零改动）；NAS 独有 / 大小不同（复合键）/ 隔离区三页接上滑下滑，`onDeleteEntry` 仍接 `canCleanUp` 熔断闸；顺带修 `coerceIn(0,total-1)` 空区间崩溃隐患（+零条目自动收起）与 **`ignoreIdentities` 不改 `proposed` 导致「忽略后清单不刷新」的长期真 bug**（新增 `BacklogReport.hidingIgnored` + `applyIgnored` 双路）；新纯函数 `RecycleRowLabel` 给回收站列表补 `MM-dd HH:mm`（2000 年门槛挡假时间戳）。TDD +9 ⇒ GATE **930/0/0/8**、dex 239 不变；设备（模拟器 275 + mock NAS）四条提示条全目视、忽略 228→226、隔离区真删 + 还原闭环 + 查看器自动收起、深浅双主题回收站带时间、FATAL/ANR 0。⚠️ **未验**：大小不同页（0 项熔断）、NAS 独有上滑隔离的实际执行（`matchRate` 不够被设计性挡住）⇒ **B7** |
| **R303 ✅** | ~~浏览页滚动条不跟手 / 行程太矮 / 切换图标过大~~ | ✅ **r303 已出货（spec 303，274/0.54.26）**：`ViewModeToggle` 增 `iconSize=20.dp` + `ModeIcon` 83% 内盒（字形 52→44px，与「⋯」41px 齐平，7 页零调用点改动）；新增 `ScrollbarProgress.fraction`（分母 `total-visible`、防除零）+ 7 单测；`MonthTimelineRail` 增 `progress`（layout 阶段 `IntOffset` 逐帧跟手）；`AlbumViewScreen` rail 行程由写死 60/240dp 改「内容 padding + 半行高」（拇指 473..608 ↔ 1855..1986，端点=首/末行中线），`CollectionScreen` 同步接 `progress`。GATE **921/0/0/8**、dex 239 不变；浅+深实测；⚠️ `CollectionScreen` 的该改动无设备目视（模拟器 0 项） |
| **R302 ✅** | ~~D 组 dormant 清理~~ | ✅ **r302 已出货（spec 302，273/0.54.25）**：`SystemAlbumViewScreen`（1047 行）+ `SystemAlbumSelectionPolicy`（45 行 + 7 单测）+ `SYSTEM_ALBUM_VIEW` 路由 + `AlbumDeleteConfirmDialog`（109 行）一并删除；`MainActivity` 去 import / `selectedBucketName` / `systemAlbumViewContent` / `when` 分支。**行为零变化**（r299 起该页 UI 不可达）。保留 `CategorizedAlbumsView` 的 `systemBuckets`/`onSystemBucketClick` 形参与 `DeckGalleryGrid` 的 `null`，`AlbumManager` 手机图集数据源未动。GATE **914/0/0/8**（921−7 dormant 测试）、APK 内 `SystemAlbumViewScreenKt` 0 命中、dex 239 不变；模拟器 273 回归图库/相机相册页/返回/回收站、FATAL/ANR 0 |
| **R300 ✅** | ~~NAS 大图清晰度（r298 第 5 项后半）~~ | ✅ **r300 已出货（spec 300，271/0.54.23）**：查看器中间帧 1024→1600 + ARGB_8888、原图 2048→3072，新增**硬封顶** `sampleSizeForCap`（最长边 ≤ maxPx，原图 3072 ARGB ≈ 28MB 封顶，防 5000px+ 原图近全尺寸 OOM）；`loadImageThumbnail` 加 `config` 参数默认 RGB_565（网格六处零改动）。TDD +3 单测（3→6）→ GATE 915/0/0/8、dex 239 不变。⚠️ **清晰度未目视**（远端解码路径，模拟器无 NAS 素材、真机离线），需真机 + NAS 大图复验 |
| **R299 ✅** | ~~删掉图库「系统相册」入口（与手机图集重复）~~ | ✅ **r299 已出货（spec 299，270/0.54.22）**：用户回归指令推翻 r298 恢复决定。`DeckGalleryGrid.kt:204` 传 `null` ⇒ 系统相册段整段不渲染、内容并入手机图集（数据源不动）；`SystemAlbumViewScreen` 变 dormant（D 组待清理）。GATE 912/0/0/8、dex 239 不变（`DeckGalleryGridKt` 223）、深浅双主题实测 `系统相册` 计数 0、FATAL/ANR 0。⚠️ 模拟器 GPU 启动循环用 `-gpu swiftshader_indirect` 自愈（未 wipe-data） |
| **R298 ✅** | ~~恢复系统相册入口 + 图标去白框 + 四清单一致性~~ | ✅ **r298 已出货（spec 298，269/0.54.21）**：A7 入口恢复（+补回「系统相册」段头，**已被 r299 推翻**）、`ViewModeToggle` 去白底 24dp 跟随主题色（7 页）、四清单多选态隐藏 `FilterDock`、顶部说明两端对齐（5 页）、手机独有视频缩略图接 `VideoTileFrame`。GATE 912/0/0/8、dex 239 不变。⚠️ 四清单模拟器 0 项 ⇒ 后三项无设备目视 |
| **U2 ⏭** | **用户 8 项报障只剩 1 项**（U1/U3/U4 已 r300/r301/r304 出货） | ~~**U1** 回收站弹窗三层~~ ⇒ ✅ r301 方案 A（2/2/2 + `TrashConfirmCopy`）；~~**U4** 远端查看器手势~~ ⇒ ✅ **r304 已落地**（见上，未验项挂 B7）；**U2 图库进浏览页卡顿**（瓦片走 `hideHeaders` 单 item 全量组合 + 进页全库派生在主线程）⇒ **必须先量真机 `dumpsys gfxinfo` 基线**，模拟器 15 张图复现不了。2026-11-09 核账时 G15 旧记录显示真机只有 46 个图集、点图库 16 秒无 ANR ⇒ 风险可能被高估，**先量再动**。根因与三层方向见 spec 298 文末「第 4 项」，别重查 |
| **R297 ✅** | ~~系统相册页补整条多选链 + 宫格/列表切换~~ | ✅ **r297 已出货（spec 297，268/0.54.20）**：复用 r293 拖选栈 / r295a 切换图标 / `SelectionBadge` / `BatchActionBar`，补齐双态顶栏、全选、拖选、选中圈、批量条、删除确认框、`BackHandler`、列表分支（几何 12/8/8 对齐）；TDD +7 单测 → GATE **912/0/0/8**、dex 239 不变、本页 169；验机包深浅双主题实测 1→3→2→1 回退即取消、FATAL 0。⚠️ **正式包里该页 UI 不可达**（`DeckGalleryGrid.kt:202` 硬编码 `null`），设备证据来自临时验机包、验完已还原 ⇒ **A7 入口是否恢复待拍板**；该页顶部逐日信息/时间分组/双指变列数仍未对齐 ⇒ **R299** |
| **R298 ⏭** | **`LqColor` 全页 token 化 + 结构不同页只核对底层构件** | 基准已拍板「以多数页为准」：浅 `#F2F2F7`、深纯黑、主文字纯黑白、卡片 `White` / `#1C1C1E`。38 个文件逐处 Edit 替换、**逐页深浅回归**；牌堆 / 重复照片清理 / 图库主页瓦片这三类结构本质不同的页面只统一「共用查看器 / `BatchActionBar` / token / 信息面板」。已知例外：`MainActivity.kt:2306` 用 `WarmWhite #FAF9F7`、深色有 `CatBlack #1A1A1A`，改前先问是否保留 |
| ~~A5/A6~~ ✅ | ~~r296 新提的两个待拍板~~ | ✅ **两个都已收官**：A5 回收站列表补删除时间 ⇒ **r304 落地**（`RecycleRowLabel`，2000 年门槛挡假时间戳，+5 单测）；A6 深色下切换图标改深色底 ⇒ **r298 就已销账**（白底已去掉、图标跟随 `textColor`，r303 再收敛到 20dp）；§0.2 里那条「白底待拍板」是**漏改的过时条目**，r304 已勘误 |
| ~~A7~~ ✅ | ~~系统相册区入口要不要恢复~~ | ✅ **最终态 r299：用户拍板「删除」**（推翻 r298 恢复）：`DeckGalleryGrid.kt:204` 传 `null` ⇒ 系统相册段整段不渲染、内容并入手机图集（数据源不动）。深浅双主题实测 `系统相册` 计数 0、FATAL/ANR 0。`SystemAlbumViewScreen` 变 dormant 死代码（D 组待清理）。历史：r297 硬编码 null 隐藏 → r298 曾恢复（含补段头）→ r299 再删。详 spec 299 |
| **R306+ ⏭** | 下一轮队列 | **优先真机侧**：B1 补装 276 + 目视 r293–r305、B7 两处远端手势补验（大小不同页 / NAS 独有上滑隔离）、B6 r294「文件日期」与时间轴。**代码侧**：U2 图库卡顿（先 `dumpsys gfxinfo` 基线）、r300 大图清晰度仍需真机 + NAS 大图复验；A9 三页深色底等拍板。~~LqColor token 化~~ ✅ **r305 收官**、~~U4~~ ✅ r304、~~U1~~ ✅ r301、~~D 组 dormant~~ ✅ r302、~~r299 UI 报障批次~~ ✅ r300–r305 全清。**别塞进一轮** |
| **R296 ✅** | ~~回收站只有宫格，没有列表模式~~ | ✅ **r296 已出货（spec 296，267/0.54.19）**：宫格/列表双模式，复用同一枚图标构件与同一份 `gridCells`、同一套拖选链路；列表行几何对齐另两页、容器间距按「以多数页为准」统一 12/8/8。GATE 905/0/0/8、dex 新口径 29,999 类 / `RecycleBinScreenKt` 148、设备实测点选/拖选/回退/还原/确认框/深浅全过、FATAL 0。⚠️ 纯 UI 复用**未新增单测**（如实记录）；真机 263–267 未装 |
| **R295a ✅** | ~~宫格/列表文字 chip 占地方~~ | ✅ **r295a 已出货（spec 295，266/0.54.18）**：共享构件 `ViewModeToggle` 改单图标（108dp→34dp），白底黑图标、Canvas 自绘、Toast 提示、无障碍描述；现有 5 页自动统一，回收站 + 待补的系统相册页复用 ⇒ 7 页同款。GATE 905/0/0/8、dex 239、深浅截图、设备实测来回切换可逆、FATAL 0。⚠️ 深色白底偏亮按用户拍板保留（A6 重提）；Toast 文本未被 dump 捕获 |
| **R294 ✅** | ~~NAS 四清单缺多选返回键 / 点顶部回顶 / 顶部逐日信息 / 月度时间轴~~ | ✅ **r294 已出货（spec 294，265/0.54.17）**：`CollectionViewInfo` 纯函数 + `MediaBrowser` 注入滚动 state + `CollectionScreen` 四项能力；远端无 GPS / 时间语义不同 ⇒ 统一标「文件日期」、不显示地点（按新规矩问过用户）。GATE 902/0/0/8、dex 239、深浅截图、FATAL 0。⚠️ 模拟器四清单 0 项/熔断 ⇒ **新增 UI 未目视，真机补验（B6）**；回收站双模式已由 r296 销账 |
| **R293 ✅** | ~~宫格/列表只能拖选选中、不能取消；点选增加失效；两边点空行为不一致~~ | ✅ **r293 已出货（spec 293，264/0.54.16）**：共享 `DragSelectPathState` 路径栈（回退只撤销本轮新增）+ 两套体系接入 + 6 处自动退出多选移除（统一不退出）+ 延迟激活拖选修好点选增加。GATE **897/0/0/8**、dex 239、模拟器深浅双主题 A/B 全过；**真机不在线、264 未装**。方案与效果图见 `docs/DRAG-SELECT-AND-VIEWER-ALIGN-PLAN-2026-11-08.md`；**浏览页对齐（§6.2 五项）按拍板另开一轮，未做** |
| **R292 ✅** | ~~列表拖选无效 / 顶部日期地点不实时变化~~ | ✅ **r292 已出货（spec 292，263/0.54.15）**：① 拖选两处根因一起修（子节点 `combinedClickable` 吃 down → `requireUnconsumed=false`；`onDragStart` 改**只加选**，否则「起点已选中→取消→选区空→退出多选」看起来就是没反应），改写了 1 条既有单测；② 顶部信息从「年月」改**精确到日**（`firstVisibleMillis`，同月滚几十屏也会变化）。验证：列表 1→3 项 / 宫格 1→2 项 / 顶部「2026年10月31日」✓。⚠️ 真机未装 263（掉线） |
| **R291 ✅** | ~~列表模式要能拖选~~ | ✅ **r291 已出货（spec 291，262/0.54.14）**：列表 LazyColumn 挂 `gridDragHandlerString` + 每项注册 `ItemBounds`。⚠️ 只接线、真机仍无效 → r292 才真修好（留档：**别以为接上 modifier 就完事**） |
| **R290 ✅** | ~~列表模式刚进相册就有选中圈~~ | ✅ **r290 已出货（spec 290，262/0.54.14）**：`SelectionBadge` 两处调用（相册列表 + MediaBrowser）加 `isSelectionMode` 守卫 |
| **R289 ✅** | ~~真机进相册又闪退（P0）~~ | ✅ **r289 已出货（spec 289，261/0.54.13）**：r288 重写后 `pillTop` 的 `coerceIn` 在 `railHeightPx=0` 时用 −130dp 当上界 → 空区间崩溃（r286 同类漏网）。全文件 coerceIn 逐条核对无第四处。**教训见 §0.3-1** |
| **R288 ✅** | ~~滚动条没阻尼一下子拉到底 / 列表回顶无效~~ | ✅ **r288 已出货（spec 288，260/0.54.12）**：① `MonthTimelineRail` 改**比例拖动**（`onScrub(frac)`→`scrollToItem(frac*(total-1))`）② 轨道 bottom 240dp ③ 列表 `LazyColumn` 挂 `listState`，`currentMonthIndex`/`isScrolling`/回顶三处 mode-aware |
| **R287 ✅** | ~~滚动条太浅 / 位置居中不对 / 点顶部回最新没生效~~ | ✅ **r287 已出货（spec 287，259/0.54.11）**：透明白胶囊（White 78%/拖 92% + 阴影 + 深握点）、end 12dp、54dp；标题/统计列也挂回顶 clickable（原只挂了切换行） |
| **R286 ✅** | ~~真机进相册闪退（P0）~~ | ✅ **r286 已出货（spec 286，258/0.54.10）**：`pillTop` 的 `railHeight-60dp` 在首组合（`railHeightPx=0`）为负 → `coerceIn` 空区间崩溃；真机 logcat 实锤 at `MonthTimelineRail.kt:97`。**教训见 §0.3-1** |
| **R285 ✅** | ~~滚动条不可用（拖了没反应）~~ | ✅ **r285 已出货（spec 285，257/0.54.09）**：手势挂错在胶囊本体上、局部坐标却除全轨高 → 永远命中第一个月；移回全高轨道根 Box。顶部信息改 `isScrollInProgress` 驱动（滚动中持续显示） |
| **R284 ✅** | ~~滚几页滚动条就不见了~~ | ✅ **r284 已出货（spec 284，256/0.54.08）**：改成**常驻**滚动条（不随滚动移动、不淡出）；根因是「滚动显影 1s 淡出」在同月滚几十页时永不触发 |
| **R283 ✅** | ~~顶部信息/图标时显时不显~~ | ✅ **r283 已出货（spec 283，255/0.54.07）**：奇偶 tick 显隐在快速滚动时落点随机 → 改显式布尔 + 可取消 hideJob；`railHeight` px 当 dp 用（密度 2.625 → 位移放大 2.6 倍）；`timelineMonths`/`gridCells` 未 remember |
| **R282 ✅** | ~~时间轴 V4c + 多选底栏排版~~ | ✅ **r282 已出货（spec 282，254/0.54.06）**：顶部统计行原位显示时间/地点、两行药丸、点顶部回最新；`BatchActionItem` 改 RowScope + `weight(1f)` 等宽（修「删除被顶出右缘竖排」）。⚠️ 拖动显影当时未抓到帧 |
| **R279–R281 ✅** | ~~时间轴三代返工（Dock 玻璃壳 / 放置对齐 / 触摸显影素轴）~~ | ✅ 已出货（spec 279/280/281，251–253）：Dock 换 `AdaptiveGlass`、`navigationBarsPadding+24dp`、T2 触摸显影+T1 素轴。**这三版都被 r282 之后的用户口径推翻了**——时间轴最终形态见 R284–R292 |
| **R274 ✅** | ~~P1-1 单目录 40s 超时是摆设（取消不中断阻塞 IO）~~ | ✅ **r274 已出货（spec 274，246/0.53.98）**：`WebDavNasClient` 三出口改 `suspendCancellableCoroutine` + `enqueue` + `invokeOnCancellation { call.cancel() }`，红测试 5112ms → 515ms；配套 Dispatcher 上限防并发被压；207/404/MOVE/401 语义零变化、+5 单测、GATE 877/0/0/8、dex 239 不变、模拟器冒烟 0 崩溃。⚠️ 真机掉线未装 246。教训：`invokeOnCompletion` 救不了阻塞 IO，接取消要用 `invokeOnCancellation` |
| **R274-V ✅** | ~~r274 冒烟顺带发现的旧行为：扫描成功后连接横幅不刷新~~ | ✅ **r275 已出货（spec 275，247/0.53.99）**：`NasConnectionBannerPolicy.fromProbe/afterScan`（`testConnection()` 映射逐字提取，两个写点共用一份）+ `scanAndPlan()` 收尾写横幅（**零额外请求**：probe==null ⇔ 扫描无问题 ⇒ Ok）+ `cacheScopeKey()` 换配置竞态守卫。+5 单测（882/0/0/8）；mock 全链路 Ok→Failed→Ok 自动刷新闭环（全程没点「重新检测」，`.shots/r275_banner_failed.png` / `r275_banner_ok.png`）、双主题各验、`FATAL EXCEPTION` 0 |
| **R273 ✅** | ~~D1/D2 月份旧 UI 死链~~ | ✅ **r273 已出货（spec 273，245/0.53.97）**：整文件删 `CalendarRangePicker.kt` + `MonthInfoBuilderTest.kt`，删 `MonthInfo`/`buildMonthInfos`/`MonthCleanupItem` 与残留 import，约 745 行；考古确认零调用、dex 确认消失、GATE 872/0/0/8、冒烟 0 崩溃。⚠️ 真机掉线未装 245 |
| **R272 ✅** | ~~C3 NAS 报告 UI 目视 / 首次点击要点两次才展开~~ | ✅ **r272 已出货（spec 272，244/0.53.96）**：报告入口在「设置 → NAS 同步 → 常用」（更正旧文档），修掉局部 remember 丢状态 + loading 整块隐藏；纯函数策略层 + 4 单测，修后首次点击即展开、二次收起。GATE 874/0/0/8、dex 239 不变、模拟器 A/B 实证。顺带 C1 浅色月 Tab 销账、G3 量到基线（样本小、无对比，不下结论）。⚠️ 真机掉线未装 244，明早补装 |
| **R271 ✅** | ~~#81 引导/须知/个性化三页深色系统下仍是白板~~ | ✅ **r271 已出货（spec 271，243/0.53.95）**：`LqColor` 4 纯函数 + 三页 `@Composable get()`，四角色整页一起换；次要文字 8E8E93 → 全 App token；TDD 红 4 → 绿 4、GATE 870/0/0/8、dex 239 不变、深浅像素实测、两端装 243。⚠️ 余项：① 真机早已过引导，明早需可还原注入才能目视（或另加「重新看引导」入口，待拍板）② 须知页第二卡片末行被底部按钮浮层轻微压住，属既有可滚动 sheet 布局，未动 |
| **R270 ✅** | ~~真机上「去图库整理这些清单」标题折 3 行、卡片局促~~ | ✅ **r270 已出货（spec 270，242/0.53.94）**：按用户拍板做标题文案减法，第一版 5 字仍 2 行 ⇒ 迭代到「整理清单」4 字 **1 行达标**（211px→139px→67px）。只改 `NasSyncScreen.kt:1715` 一处字符串，没动通用构件 / value / 同步逻辑。真机浅色复验证据 `.shots/r270_phone_nas_final.png`；GATE 866/0/0/8、dex 239 |
| **R269 ✅** | ~~真机一直没回来 / B1 浅色目视欠着~~ | ✅ **真机已连上并补装 241**（mDNS 新端口 `192.168.6.189:32889`；**勘误：装前是 239 不是 238**）。浅色目视取证：四区分层首屏 / 下半屏常用与设置区 / **ⓘ 详情展开态** / **后台周期扫描区**（r200 项真机首次目视）。证据 `.shots/r269_phone_*.png`（6 张）+ 同名 `.xml`。**仍未验**：B1 ③ 两处确认框正文观感（不主动触发破坏性弹窗）、r267 失败提示（真机当前已连接，不造故障）、关 WiFi A/B（无线调试下关 WiFi = 断 adb，做不了）、C3 NAS 重复报告 UI（需 mock 8645）、执行断点卡片。🐛 **新发现待拍板**：「去图库整理这些清单」标题折 3 行（`NasSyncScreen.kt:1712`），未改代码 |
| **R268 ✅** | ~~后台周期扫描异常一律静默 retry，终态错误永远不出现在历史里~~ | ✅ **r268 已出货（spec 268，241/0.53.93）**：`NasWorkFailurePolicy` 分类 + 终态写 `FAILED` 历史；GATE **866/0/0/8**、dex 239、模拟器 241 启动无崩溃。**本轮真机无线调试端口拒连（IP 通、端口积极拒绝），B1 仍未验**；MOVE 幂等因反推「已达成」有误判风险继续挂账，否决理由见 spec 268 |
| **R267 ✅** | ~~NAS 同步扫描失败时显示 `NetworkOnMainThreadException`，真实原因被吞~~ | ✅ **r267 已出货（spec 267，240/0.53.92）**：根因是 `NasSyncViewModel.kt:654` 的连接探针漏包 IO，**不是历史残留**（我上一条判断错了，已在 spec 267 留痕）。7 处加固 + 5 条单测；设备 A/B：修前失败文案 + 「还没扫描过」，修后显示真实 `Failed to connect` + 逐级定位 + 扫描时间，logcat 异常命中 0。GATE **862/0/0/8**、dex 239。**余项**：真机本轮不在线仍 238（B1）；MOVE 重试幂等 / 超时错配 / Worker 终态 retry / 隔离区批删撤销 / 快照差量均按方案挂账，见 `docs/NAS-SYNC-HARDENING-PLAN-2026-11-07.md` §1、§3 |
| **R266 ✅** | ~~NAS 同步页内容太多 / 排版不统一、零散~~ | ✅ **r266 已出货（spec 266，239/0.53.91）**：方案 A 四区分层、金黄升 `LqColor.PrimaryAction` token、三档按钮纯函数 + TDD 红 2→绿 6、6 条长说明收「ⓘ 详情」；21 个功能入口逐个核对零下线；GATE **857/0/0/8**；模拟器浅/深各一张。**余项（挂 B1）**：真机本轮不在线 ⇒ 239 的真机浅色目视、以及「ⓘ 详情」展开态的真人观感仍待补 |
| **R264 ⏳** | 次要灰收尾后剩下的两件事 | ① 给 r263 补一次干净的**设备 A/B**（先处理掉模拟器那张触发「删除原位置的照片」的探针素材）；② ~~任务 **#81** 三页 `iOS18*` 调色板整页主题化~~ ✅ **r271 已出货（spec 271，243/0.53.95）**：深色三页像素实测 `(26,26,26)`、浅色保持白底、次要文字收进 token，明早真机需可还原注入才能看到这三页 |
| **R262 ✅** | ~~次要灰第一组（不达 AA 那批）~~ | ✅ **r262 已出货（spec 262，234/0.53.86）**：`LqColor` 加 `@Composable secondaryText()` 入口，58 处 / 25 文件 `Color(0xFF8E8E93)` → token。设备实测（模拟器浅色 · 图库「4 张」计数）：改前 rgb(142,142,147)=2.92:1 ✗ → 改后 rgb(102,102,102)=5.15:1 ✓，与理论表对上；并排图看过"更实但不突兀"。编译只报 2 处非组合上下文（`remember(dark){}` 内），改用带参重载。9 处本轮不动并写明理由（详见 spec 262 表格）。GATE 844/0/0/8 无新增用例、dexdump 最高 239（`DeckGalleryGrid` 222→223）。真机仍未回来，232/233/234 都没上手机 |
| **R261 ✅** | ~~次要文字灰收进 token~~ | ✅ **r261 已出货（spec 261，233/0.53.85）**：新增 `LqColor.SecondaryTextLight/Dark + secondaryText(dark)`；5 处 `if(isDark) B0B0B0 else 666666` 换成 token（同值）、10 处 `if(isDark) 8E8E93 else 8E8E93` 假分支折成单值。**零视觉变化用像素证明**：回收站副标题在 232/233 上 bounds、墨色像素数、主色三项全等。顺带纠正上一条的两处描述错误（成对分支被说成写死单值；`8E8E93` 被说成基准，实际它才是唯一不达 AA 的一档）。+2 条测试，其中一条按 WCAG 公式重算对比度 ⇒ token 被改回 8E8E93 会直接红。真机整轮没回来，232/233 均未上手机 |
| **R260 ✅** | ~~UI 不统一审计里的 ①②③~~ | ✅ **r260 已出货（spec 260，232/0.53.84）**：①分组图标生效态 `primary`→`LqColor.AccentBlue`（实测 26,26,26→0,122,255）+ 6 处界面文案 `...`→`…`；②重复清单胶囊 20dp→`LqRadius.Chip` 10dp（实测 22px≈8.4dp），ScopeChip 两处换同一 token；③页头那条**是我报错了**，三族各自一致 ⇒ 零改动，规则写进 §10；④新建 LqColor/LqRadius + 77 处 accent 同值迁移 + 2 条 token 测试。⚠️ 真机停在 231 未装 232；改前/改后分别来自真机浅色与模拟器深色，浅色 A/B 待补 |
| **R263 ✅** | ~~次要灰第二、三组（纯统一）~~ | ✅ **r263 已出货（spec 263，235/0.53.87）**：8 处成对写法 + `TutorialScreen:533` 全部收进 `LqColor.secondaryText`。本轮唯一"变浅"动作是 4 处对话框正文（9.80→5.15，仍过 AA）。**没有设备 A/B**（模拟器被「删除原图」弹窗反复打断，盲点坐标把画面点漂），依据是代码同档替换 + 算术表。教训：按文本批量替换 `secondaryTextColor = secondaryTextColor` 命中 23 处，其中 22 处其实是同名局部变量/参数 —— 删顶层符号要靠编译器指认，不能靠 grep |
| **R259 ✅** | ~~同步历史会不会无限增长爆存储~~ | ✅ **r259 已出货（spec 259，231/0.53.83）**：实测答"不会"（`trimReports(200)` 同事务闸门，现状 34 条/443 KB，库 17.96 MB 的大头是快照表 8.7 MB）。顺带纠正我上一条的错误断言（`encodeList` 其实早有 `MAX_LIST_ITEMS=500`），并补上真正缺的一环：**截断在明细标题上可见**（「 · 只列出前 N 项」），+2 单测。未目视（构造不出 >500 项名单），依据=单测 + 与旧「旧记录没有名单」同一条渲染路径 |
| **R258 ✅** | ~~图库里 `camera · 0 张` 僵尸瓦片：消失的系统文件夹被伪造成自建空图集~~ | ✅ **r258 已出货（spec 258，230/0.53.82）**：`AlbumMetadata.isUserCreated` 记来源 + 纯函数 `AlbumEmptyRecoveryPolicy`；老元数据没这键→按系统 bucket 处理，零迁移。真机实测 26→25、`camera` 消失；模拟器新建空图集冷重启后仍在。TDD 两轮红（含 `expected:<[]> but was:<[camera]>`）。遗留：r258 前的老自建图集若被删空且 bucket 消失，容器会隐藏（照片不受影响）——真机当前不成立，暂不写迁移 |
| **R257 ✅** | ~~查看器分享胶囊的文字在底部变长时折成两行、压住照片下缘~~ | ✅ **r257 已出货（spec 257，229/0.53.81）**：`ViewerActionPill` 去掉 `Text`、`label`→`contentDescription`，胶囊只剩 15dp 图标（43×33dp，与信息胶囊同高）。深浅各一遍实测：「分享」不再是 text 节点、只剩 Icon [802,2220][841,2259]；点它 logcat 抓到 ACTION_SEND + ClipData。⚠️ 真机掉线未装 229（见 B1） |
| **R256 ✅** | ~~r255 顶栏开关的状态色（浅色下等于没状态）~~ | ✅ **r256 已出货（spec 256，228/0.53.80）**：真机像素实测抓到 primary 在浅色下是近黑 rgb(55,55,56)，改 accent 蓝并双主题复测（29,136,254 / 0,112,234）；G21 三项一并销账（真机浅色顶栏不挤「清空」、内容区省一行、真机无视频入口且 745 对正常）。真机已补装 228。⚠️ 唯一没验：这枚图标的真人误触率，需他自用反馈 |
| **R255 ✅** | ~~视频查重（不实用）+ 回收站开关常驻一行~~ | ✅ **r255 已出货（spec 255，227/0.53.79）**：视频查重整条下线（含两个模式按钮，−169 行、基线 840→834），自动清理开关挪进顶栏图标（bounds + Toast 均有设备实测证据，NAS 报告未动）。⚠️ 余项：**G21** 浅色主题目视 + 真机确认图标不挤掉「清空」 |
| **R254 ✅** | ~~回收站查看器"贴屏幕两边、和别处不统一"~~ | ✅ **r254 已出货（spec 254，226/0.53.78）**：实测证明**不是不统一**（同一套 95% 规则，bounds 右缘 1026），真问题是上限本身贴边 ⇒ 边距规则收成共享 `ViewerFrame` 并叠"每侧 ≥16dp"，两个查看器同改，手机每侧 27→42px。⚠️ 余项：**G20 改后 bounds 目视**（应读到 [42,…][1038,…]）+ 确认视频页仍整屏、放大态仍全幅 |
| **R253 ✅** | ~~§0.2-A 拍板双项：A1 分组 chip 发现性 / A2 分组 1970 边缘~~ | ✅ **r253 已出货（spec 253，225/0.53.77）**：A1 FilterChipMenu 未激活只显维度名（五 chip 平铺第一屏）；A2 labelOf 年份<1971 → 「未知时间」（+3 单测）。模拟器目视 A1 闭环；A2 需 1970 探针才可见（单测背书）。真机未装（掉线） |
| **R252 ✅** | ~~§0.4 #5 NAS 内重复文件报告~~ | ✅ **r252 已出货（spec 252，224/0.53.76）**：NasDuplicatePolicy 同字节 ≥1MB ≥2 份成组 + 快照零请求数据源 + 只读红线文案。⚠️ 余：UI 目视挂账（恢复态叠影）→ §0.2-C3；真 NAS 真实数据命中率 |
| **R251 ✅** | ~~§0.4 #4 视频重复查重~~ | ✅ **r251 已出货（spec 251，223/0.53.75）**：三要素保守口径（时长秒+分辨率+大小±2%、≥1MB）+ 模式切换 + 报告式组列表逐个删除。⚠️ 余：命中率待真机（合成探针同规格组偏大是素材所致）；行内删除未逐个点验（软删链路与照片同一条） |
| **R250 ✅** | ~~§0.4 #8 回收站自动过期~~ | ✅ **r250 已出货（spec 250，221/0.53.73）**：30 天左闭右开（30 整不算、deletedAt=0 不判）+ 打开回收站页触发 commitTrashDelete + 页内开关默认开。⚠️ 余：真机过期实删全链路（需构造 30 天前 deletedAt 探针）+ 系统批量删除确认框 ROM 表现 |
| **R249 ✅** | ~~§0.4 #2 清理战果统计~~ | ✅ **r249 已出货（spec 249，220/0.53.72）**：CleanupStatsStore 软删链尾端累加（只增不减）+ 空态「累计清理/待释放」两行。⚠️ 余：模拟器空态截图待目视（探针队列清空后才可见） |
| **R248 ✅** | ~~§0.4 #1 已处理组持久化（方案 A）~~ | ✅ **r248 已出货（spec 248，219/0.53.71）**：DuplicateHandledStore（skip/keep 双键）+ 已处理列表单个恢复/全部重置；模拟器端到端闭环（跳过→重启隐藏→恢复回队列）。⚠️ 余：真机未装（218/219 均未装上）；keep 类型恢复页实测（单测+同代码路径背书） |
| **R247 ✅** | ~~重复清单组复活 / 切组 / 全屏自绘~~ | ✅ **r247 已出货（spec 247，218/0.53.70）**：查重池改 `visibleImages.filterNot { isVideo }`（组复活根因，实测 12→10 对）+ 1× 水平滑切组 + 全屏换 SwipeableViewerOverlay（-165 行）。⚠️ 余：真机目视手感 |
| **R246 ✅** | ~~信息条文件名两行占高 / 渐变底偏高 / 底部按钮贴屏底且排列不均偏小~~ | ✅ **r246 已出货（spec 246，217/0.53.69）**：文件名 maxLines 2→1（叠底条+全屏同步）、渐变内边距 20/8→10/6、底部 Row 加 navigationBarsPadding + SpaceEvenly 均匀居中 + CapsuleAction 加大（Body/16×12/圆角 20）。模拟器深浅各验；真机已补装 217。⚠️ 余：真机手势条观感、超长文件名一行截断观感未验 |
| **R245 ✅** | ~~信息条显示不全 / 底部不统一 / 绿字顶动页面 / 删多张都是 1~~ | ✅ **r245 已出货（spec 245，216/0.53.68）**：信息条叠在照片底部 + 渐变阴影、文件名两行完整、四项信息齐全；反馈区固定 30dp 预留（实测窗口 bounds 不变）；底部改文字胶囊；删除反馈本轮累计；全屏入口挪右上角。门禁 810/0/0/8、dex 239/183/105、真机浅色 + 模拟器深浅截图。⚠️ 余项：① 双指 pinch 真机手感待用户捏合 ② 真机深色主题未切 ③ 通知权限未授权、常驻入口待拍板 ④ 「都是 1」按「本轮累计」修正，若用户本意是别的（如顶部加已删计数）需再确认 |
| **R244 ✅** | ~~重复清单界面太丑、顶部都是黑的~~ | ✅ **r244 已出货（spec 244，215/0.53.67）**：上下双窗、配色跟随系统主题、两窗共享 scale/pan/中心（双指缩放/单指平移/点击定位/双击复位）、1× 上滑删放大后只平移、移除同步卷动；+8−12 单测、门禁 810/0/0/8、dex 239/192/92、真机浅色 + 模拟器深浅截图。⚠️ 余项：① 双指 pinch 真机手感待用户捏合确认（adb 不便注入多指）② 真机深色主题未切 ③ r243 通知权限仍未授权、常驻授权入口待拍板 |
| **R265 ✅** | ~~G18 真机 dHash 是否真的算出来了~~ | ✅ **r265 已出货（spec 265，238/0.53.90）+ 真机实测销账**：只读导出真机指纹缓存 **28,454 条 = 28,451 成功 / 3 失败**、`__cache_version__=2`、27,884 个不同哈希、非零哈希置位数均值 28.8 ⇒ 指纹早已参与判定；功能旁证是真机 **745 对** 里第一对两张 `1080×2400` **字节数不同**（496/492 KB），元数据兜底走不通。⚠️ 尾巴：那 3 条重算仍 `Cannot open input stream`，文件确实在盘上（`Pictures/WeiXin/mmexport*.jpg`，非 pending/trashed）⇒ 三条 URI 的特例，0.01%，界面已不再对它安静。⚠️ **本轮同时纠正我 r264 的陈旧断言**（沿用 r240 的 51307 全失败没重量），规矩写进 §10 第 16 条。 |
| **R264 ✅** | ~~指纹补算的结果只有 adb 能看见~~ | ✅ **r264 已出货（spec 264，236/0.53.88）**：进度存储记成功/失败/原因、重复清单页加常驻状态行 + 「重新补算」、诊断文本加一行（读三个数，不做 51307 条全表扫描）；**修掉「同版本内失败永久不再排队」的复发面** = `ImageHashCache.clearFailures()`。⚠️ 两处由 r265 纠正：① 口径"上一轮"在已算完的设备上永不触发 → 改全库；② 那行带原因在真机被截断 → 原因只进诊断文本。 |
| **R243 ✅** | ~~G18 渐进重算太慢、组数每轮都变~~ | ✅ **r243 已出货（spec 243，214/0.53.66）**：页面只读缓存 0.4s 出结果，后台 Worker 一次算完 22448 张（约 5 分钟），顶部细条真实进度、算完自动消失；真机两次冷启动组数稳定在 **718 组 / 786 对**。+8−1 单测、门禁 814/0/0/8、dex 239/160、深浅截图。⚠️ 余项：① **真机通知权限未授权，算完通知静默跳过**，细条上的「开启通知」随算完消失，需补常驻入口（待拍板）② 真机深色主题未切 ③ 「不加约束」的代价是约 5 分钟连续 CPU、耗电发热（用户明确接受） |
| **R242 ✅** | ~~G19 重复清单沉浸式 + G18 dHash 缓存钉死~~ | ✅ **r242 已出货（spec 242，213/0.53.65）+ 真机已补装 213 并只读目视**：固定框同步卷动 / 满宽双图各自信息条 / 上滑删 1 张 + 全屏左右滑 / 跨分辨率识别；+19 单测、门禁 807/0/0/8、dex 239/137/92、深浅截图。真机证实 `cleared 51307 stale failures`、缓存 `status_` 51307→3000、渐进重算真实推进。⚠️ 余项：① **G18 渐进重算节奏待拍板**（每轮 1500 张 / ~25s，20592 张要约 14 轮，组数 75→119 每轮都变，不许写「已准确识别所有重复」）② 模拟器没构造出「两张横图」的一对，横图不卷动由纯函数单测钉死 ③ 全局撤销条 3s 自动消失没抓到帧 ④ 真机深色主题未切（未改用户系统主题）、adb 注入手势误触过一次软删已还原（见 §13 补记） |
| **R240 ✅** | ~~重复照片清理太粗暴、看不清也选不了~~ | ✅ **r240 已出货（spec 240，212/0.53.64）**：两两对比（点选 → 确认只删 1 张 → 可放大看大图）+「一键清掉这些」下线 + 收紧图像指纹；真机 2999 组 → **46 组 / 48 对**，浅色/深色各验，删除 1 次只少 1 对。⚠️ 余项：**G18** 真机 dHash 缓存 51307 条全失败，压缩/转存副本暂找不到；G11②「首次全库冷算耗时」**仍未测**（本次日志 `Need to compute hash for 0 images` 是缓存命中，聚类 <1s 不能当冷算） |
| **R235 ✅** | ~~系统字号放大时网格被撑坏~~ | ✅ **r235 已出货（spec 235，209/0.53.61）**：先算清"只有固定高度容器会被撑坏"，紧凑档只挂日历日格（>1.15× 省掉「张」单位字），新增 `FontScalePolicy` + 把算术不变量写成单测。⚠️ 余项：§0.2 **G13** 字号实测；月格/年条经算术判定不动，若目视仍难看则说明有"固定高度之外的约束（宽度截断）"，需实测再定 |
| **R234 ✅** | ~~视频不能按时长筛（ImageFile 没有时长字段）~~ | ✅ **r234 已出货（spec 234，208/0.53.60）**：`durationMillis` + `DurationBucket` 四档，两处筛选行有 chip，null 不参与。✅ **G12⑤ 一票否决已由 r238 真机 600/600 duration 非零解除**；① 真机已验；**G16 弹窗英文枚举名已由 r239 修好（211/0.53.63）**。⬜ 余项：G12 ②③④；瓦片显示时长与整理范围时长档没做 |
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
| **A2** | ~~分组 1970 边缘~~ | ✅ **r253 已落地**（用户拍板①）：归一后年份<1971 → 「未知时间」组，+3 单测 |
| **A3** | 牌堆混排观感 + 卡顺序 A/B/C 归属 | 仍等用户回话；不影响功能，可长期搁置 |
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
| r203–r218 | 月历 / 影响面巡检 / 叠影现象族等 16 行 +「叠影索引」段（**均已通过或专项关闭，不是未完成项**） | 细节已搬到 `docs/HANDOFF-存档-2026-11-09.md`「E. §8 旧验收行」；结论只有一句：`NAS·隔离区 2125` 从未存在，是回收站瀑布流里一张 2023 界面截图的正常渲染 |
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
| r196 | **NAS 侧实况/录屏识别** | 模拟器**没验成**（NAS 同步处于关闭，设置页只渲染启用那一行，探针按钮不渲染）。真机装 0.53.35 后看两处：① 图库→NAS 清单→「NAS 独有」→ 类型选「实况」，应能列出 `MVIMG_*` 那批（改前一律列不出）且格角标显示 Live；② NAS 同步页「抽样检测实况（200 项）」的命中率数字（决定要不要开"浏览即测"）。⚠️ 启用 NAS 会触发一次 30k 项扫描，只读，但**别点执行** |。✅ **r216 模拟器补验双销**：①Live 角标/实况筛选「103/228」✓（r210）；②「抽样检测实况（200 项）」回执「没有需要测的项：命名规则已认出全部实况或没有够大 jpg 可测」——稳态闭环（已测结论持久化不重测+命名优先+回执如实）✓。真机侧仍建议按原两条目视（30k 项扫描规模不同） |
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

### 下一步路线（建议顺序，**2026-11-09 r303 后更新**）

> **唯一权威的未完成清单在 §0.2**（A 等拍板 / B 等真机 / C 模拟器可验 / D 死链 / E 卫生）。下面只是按代价排的推荐顺序。
> ✅ 已收官：r222 三级下钻（spec 222–225）、r253 A1/A2、r271 #81 三页主题化、r272 C3+G3 基线、r273 D1/D2 死链清理、r274 P1-1 超时错配、r294 浏览页一致性第一轮、r295a 单图标切换、r296 回收站双模式、**r297 系统相册页多选链与双模式**。

1. **r298 八项报障只剩 2 项**：NAS 清晰度已做（r300，**未目视**）、回收站弹窗简化已做（**r301 方案 A**，三层→两层）。**剩 U2 图库进浏览页卡顿**（需先 `dumpsys gfxinfo` 基线；模拟器只有 15 张图，结构性复现不了，等真机）与 **U4 远端查看器手势**（NAS 删除红线，单独一轮带护栏；提示条文案需参数化、业务函数现成，接线点见 spec 298 文末）。
2. **真机回来 → 补装 276**（含 r271–r305），然后按 §0.2-B 过：B1 目视清单 → B2 r222 三级下钻（封面 + 长按拖选手感，只有真人能验）→ B3/B4 历史清单 → B6 NAS「文件日期」与时间轴（模拟器四清单全 0 项，只有真机能验）。
3. **`LqColor` 全页 token 化**（基准已拍板「以多数页为准」）+ 结构本质不同页只核对底层构件；~~**D 组 dormant 清理**~~ ✅ **r302 已清**（`SystemAlbumViewScreen` 1047 行 + `SystemAlbumSelectionPolicy` + nav route + `AlbumDeleteConfirmDialog`）——别把大改塞进一轮。
4. **等用户拍板（别代选）**：§0.4 `#3/#6/#7/#9/#10`、A3 牌堆混排与卡顺序（~~A5/A6~~ ✅ r304 销账）、G15 图库 ANR 修法四选一、P0-6 MOVE 重试幂等（⚠️ **先读 spec 268 的否决理由**）、P1-4 隔离区批删撤销（#74，不可逆动作需单独一轮）、P2 快照差量 / 快速扫描档、r243 `POST_NOTIFICATIONS` 常驻授权入口。
5. **模拟器随手可做**：C2 长按拖选分步注入（验不出就等真机）；G4 两个 pool 主线程全库筛选要等 G3 有可比数字才决定动不动。
6. **D 组只剩 D3**：r207 保留的 14 条编译警告是**有意保留**的行为风险类，别当噪音清。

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

3. **r237 补充：冷启动「忙期」比首帧时间更要命，而且会真 ANR**。`top -b -n 1 -p $(pidof com.liangqing.photos)` 实测：
   冷启后 2–6s CPU 165–350%，之后归零；`dumpsys gfxinfo` 9 帧里 8 janky、90th 2150ms。
   **忙期注入 tap 不是被丢弃，而是排队到 FocusEvent/MotionEvent 5 秒超时 → 系统判 ANR → Force finishing → 回桌面**
   （r237 连吃 4 次，一度误判成「模拟器坏了 / App 崩了 / 系统弹窗抢前台」）。
   正确做法：启动后循环采样 CPU，`i>=3 && cpu<5%` 才动手；`am start` 之后别夹插耗时命令再 tap。
   **另外：跑 `gate.sh`（全量 `--rerun-tasks`）时不要并行做 UI 目视** —— 宿主 gradle 会把模拟器 CPU 抢光，
   同样诱发这类 ANR（10:01 / 10:02 两次即属此类）。
4. **判 mock NAS 死活不能用普通 curl**：本机 `HTTP_PROXY=http://127.0.0.1:10868`，
   `curl http://127.0.0.1:8645/` 拿到的是**代理返回的 502 Bad Gateway**（看着像服务在但坏了），
   必须 `curl -s --noproxy '*' -o /dev/null -w "%{http_code}" http://127.0.0.1:8645/`：
   `000` = 没在跑、`401` = 服务正常（需鉴权）。r237 实测 **000**；启动用 `node tools/mock-nas/server.mjs 8645`，
   若报 `EADDRINUSE` 说明已有实例在跑，别再起一个。
5. **r237 权限对照的两个坑**：① **别把 `READ_MEDIA_IMAGES` + `READ_MEDIA_VIDEO` 一起撤** —— App 会弹系统「Allow limited access / Don't select more」对话框，选完走「没有找到可整理的媒体」空态，**分段控件都不存在**，对照直接作废；只撤 `READ_MEDIA_VIDEO`、保留图片权限，才能走正常牌堆页做干净 A/B。② `pm revoke/grant` 会给权限打上 `USER_SET|USER_FIXED` flag，还原时要用
   `pm clear-permission-flags <pkg> <perm> user-set user-fixed`（**小写连字符**，写 `USER_SET` 会报 `not one of [...]`），
   再按基线补 `pm set-permission-flags <pkg> <perm> user-set`；验完用 `dumpsys package | grep READ_MEDIA` 逐项核对。

6. **r264 补充：模拟器会在会话内自己退出**（`adb devices` 突然全空、`tasklist` 查不到 qemu/emulator 进程）。
   **这不是 adb 也不是镜像坏**，AVD 名是 **`tdashcam_phone`**（`emulator -list-avds` 只有这一个）。
   重启：`"C:/Users/Xingcong/AppData/Local/Android/Sdk/emulator/emulator.exe" -avd tdashcam_phone -no-snapshot-save -no-audio -no-boot-anim`，
   **绝不 `-wipe-data`**（会连测试素材和 App 数据一起丢）。起来后 `getprop sys.boot_completed` = 1 再用。
7. **r263/r264 补充：模拟器进「图库」会反复弹「删除原位置的照片」**（图库里那张 0 字节/已消失的探针触发）。
   一律点 **稍后处理**，**永远不要点「删除原图」**；按固定坐标盲点"稍后"会把画面点漂（r263 就是这样把对照实验做废的），
   每次点之前重新 dump 拿 bounds。模拟器另留了一个受保护的空图集 **`zz-r258-empty`** 当活样本，**别删**（r258 的回归靠它）。
UI 操作优先用 MCP 的 `android_ui_describe`（拿 bounds）→ `android_ui_tap`（按 bounds 点）；
截图仅作辅助（900 宽缩放，**别按截图坐标点**）。`uiautomator dump` 偶发 null root，重试即可；
**r237 实测：换一个唯一文件名（如 `/sdcard/g14_k.xml`）比反复 `rm -f window_dump.xml && uiautomator dump window_dump.xml` 稳得多**，后者连吃三次 null root。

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
- **无线调试重连配方（r265，端口每次变）**：
  ```bash
  adb mdns services                      # 取 _adb-tls-connect._tcp 那行的 IP:端口
  timeout 15 adb connect 192.168.6.189:<当前端口>
  adb devices -l                         # 出现 model:23127PN0CC 才算连上
  ```
  报「积极拒绝 (10061)」= 那条 mdns 记录陈旧，换另一条端口或让用户重新打开无线调试。
  **`192.168.6.232:5555`（X4-50）是外部设备，按规矩不装两清。**
- **只读体检的真机数据现状（2026-11-07 r265 实测）**：MediaStore 图片 **28,355 行**、图库页 **25 个图集**（r258 清掉僵尸 `camera` 后从 26 → 25）、
  重复照片清理 **745 对**、回收站 **33 项待处理**、牌堆 **14 张待整理**；
  指纹缓存 `tabula_image_hash_cache.xml` **28,454 条 = 28,451 成功 / 3 失败**（`__cache_version__=2`）。
  看这些数用 `adb exec-out "run-as com.liangqing.photos cat shared_prefs/<file>.xml"`（**二进制/长文件必须 `exec-out`，`shell cat` 会被 CRLF 弄坏**）。
  ⚠️ **`shared_prefs/liangqing-nas.xml` 里有密码，永远别 cat**；要判断 NAS 状态只看键名或走 UI。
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
7. **跨页面差异先评估语义是否真不同**，理由记进本文件（如 U3/U6）。
   ⚠️ **2026-11-08 21:25 用户升级为硬规矩，覆盖本条原来的「真不同就不强统」**（原话）：
   「这个app的各处的浏览页、详情页、宫格图、列表图等各处，一定要统一，特别是回收站、手机图集、NAS清单里面的。如果做不到统一的地方，要询问我。」
   ⇒ 各**浏览页 / 详情页 / 宫格图 / 列表图**（点名 **回收站、手机图集、NAS 清单**）必须同能力同观感，宫格与列表两种模式也要一致；
   改动任一页面的能力（时间轴 / 顶部逐日信息 / 回顶 / 多选与拖选 / 选中圈 / 批量条 / 筛选 Dock / 查看器入口与 opt-in 参数 / 处置手势 / 返回键 / 主题 token）时，**必须盘点其它同类页面并一并对齐**，不许只改一处就出货。
   **因数据模型 / 业务语义 / 安全红线做不到统一的，必须先询问用户**，不许自行判定「不强统」、不许默默跳过；方案与 spec 里写清「哪些已对齐 / 哪些做不到 / 为什么」。
   已同步到 `.workbuddy/skills/liangqing-dev/SKILL.md` 硬规矩与 `.workbuddy/memory/MEMORY.md`。
   **22:1x 追加（图标口径）**：用户「宫格/列表 要改为图标，免得占地方，先把这个效果出了，整个app统一改到」⇒ 拍板 **B 单图标切换 + 白底黑图标**（108dp→34dp）。`ViewModeToggle` 是唯一共享构件（`MediaBrowser.kt:579`），现有 2 处调用覆盖手机图集页 + NAS 四清单/隔离区 5 页；r295b 新增的系统相册页、回收站必须复用 ⇒ **全 App 7 页同款**。效果图 `docs/view-mode-icon-prototype.html`；详见 `docs/VIEW-CONSISTENCY-PLAN-2026-11-08.md` §10。
   **21:5x 拍板补充**：① 结构本质不同页（牌堆 / 重复清理 / 图库主页瓦片）**只统一底层构件**（共用查看器 / `BatchActionBar` / `LqColor` token / 信息面板），保留各自形态；② **`LqColor` 全页一次 token 化**。⚠️ 但实测 38 个文件三元式取值**不一致**（浅背景 `#F2F2F7` vs `WarmWhite #FAF9F7`；深背景纯黑 vs `CatBlack #1A1A1A`）⇒ 全页替换必然变色，**基准 22:0x 已拍板：以多数页为准**（浅 `#F2F2F7` / 深纯黑 / 主文字纯黑白 / 卡片白与 `#1C1C1E`），少数派页改成多数派，r296 逐页深浅回归。拆轮：r295 回收站双模式 + 系统相册页多选链，r296 token 化 + 结构不同页核对。详见 `docs/VIEW-CONSISTENCY-PLAN-2026-11-08.md` §9。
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
15. **凡"用像素宽度反推字符数"的取舍，必须在第二台设备上重验**（r265 教训）：重复清单那行状态条我按模拟器浅色列宽 854px 给失败原因设了 24 字符上限，
    真机同一格是 **942px（更宽）**，却仍把 `Cannot open input stream` 截成 `…input strea` —— 不同 ROM 默认字体不同，**px↔字符的换算本身不成立**。
    ⇒ 界面文案要么短到不需要算宽度，要么把长内容挪进不限长度的通道（诊断文本）。同类：r263「页头字号三族各自一致」也是靠一台设备的观察推的全局结论。
16. **文档里的数字是"写下那一刻"的快照，引用前必须重新量**（r265 又踩，且是写下这条规矩的第二天踩的）：我在 r264 沿用 r240 的「真机 51307 条全 FAILED」
    断言 G18 仍挂着，而 r242 的销账日志（`cleared 51307 stale failures`、`status_` 51307→3000）就写在同一份 HANDOFF 的 §13 里；真机重测实际是 **28,451 成功 / 3 失败**。
    ⇒ 凡是"某处仍是坏的"这类结论，要么当场重量，要么显式标"这个数字来自 rNNN，未复测"。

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

0. **先读这四段，够你开口说话**：§0.1 换手速览（现在在哪）→ §0.2 未完成项总表（谁欠什么）→
   §10 协作约定（**这个用户怎么验、什么算证据**）→ §13 最近两三段（本轮改了什么、证据是什么）。
   **历史都在存档里**：`docs/HANDOFF-存档-2026-11-07.md`（r262 及更早 + r271–r292 文首动态）与
   `docs/HANDOFF-存档-2026-11-09.md`（r303 交接整理时搬出的 §4 旧出货条目 / §13 旧轮次细节 / 旧 §0.1 / 旧文首动态 / 旧验收行）。
   **两份存档里的结论有相当一部分已被后来推翻，只当历史，别当事实源。**
1. **跑基线，确认你接手的是同一个世界**：`bash .workbuddy/skills/liangqing-dev/gate.sh`
⇒ 期望 **GATE PASS 942/0/0/8**、`aapt2` 包内 **276 / 0.54.28-liangqing**（**数字每轮会变，引用前按 §10 第 16 条当场重量**；文首与 §13 是最新快照）。对不上就先查 `git log`，别急着改代码。
2. **看设备在不在**：`adb devices -l` + `adb mdns services`。
   真机走无线调试，**端口每次重连都变** ⇒ 取 `_adb-tls-connect._tcp` 那行的 `IP:端口` 再 `adb connect`；
   连不上且报「积极拒绝」多半是 mdns 记录陈旧。模拟器 AVD 名 **`tdashcam_phone`**，
   起不来先 `tasklist` 查 qemu/emulator 进程（**它会在会话内自己退出，这不是 adb 或镜像坏**），
   重启用 `emulator -avd tdashcam_phone -no-snapshot-save`，**绝不 `-wipe-data`**。
   `192.168.6.232:5555`（X4-50）是外部设备，**不装两清**。
3. **装机新规**：真机连着就主动 `install -r` 最新包并 `dumpsys package` 核对；
   **§9.2 只装不点 UI**，除非用户在场授权。根目录只放 APK，**旧包一律不删不挪**。
4. **当前真正欠着的几件事**（细节都在 §0.2 / §8，这里只给排序）：
   ⓪ ~~A7 入口恢复~~ ✅ **最终态 r299：用户拍板「删除」**（r298 曾恢复，r299 推翻）：图库系统相册段与手机图集重复，整段不渲染、内容并入手机图集；
   ① **真机补装 276**：真机停 262，r263–r305 全没上手机；开机后先 `adb connect`（端口现取）再 `install -r 两清-r304-远端查看器手势与回收站时间-0.54.27.apk` + `dumpsys package` 核对 **275 / 0.54.27**；
   ①-b **r304 两处真机补验**（B7）：大小不同页的远端手势（模拟器熔断 0 项）、NAS 独有上滑隔离的实际执行（mock `matchRate` 不够被设计性挡住）。
   ② **B1 只剩一条主观判断**：相册详情两处确认框正文"变浅一档"的观感，只有他能判；
   ③ ~~**#81** 引导/须知/个性化三页的 `iOS18*` 调色板**整页**主题化~~ ✅ **r271 已落地（243/0.53.95，spec 271）**；余项：真机早已过引导，要看这三页得做可还原注入或加「重新看引导」入口（待拍板）；
   ④ ~~**P1-1 超时错配**~~ ✅ **r274 已落地（246/0.53.98，spec 274）**；~~R274-V~~ ✅ r275（spec 275）；~~#85 深色次要灰并 token~~ ✅ r276（spec 276）——小项队列清空；
   ⑤ **#74** 隔离区批删仍是即时提交、**没有撤销**（`QuarantineViewModel.deleteMany` 注释自陈）；
   ⑥ **G15** 图库 ANR 根因已定位（506 瓦片一次性组合），**修法四选一仍等拍板**（真机 46 图集不受影响，建议按 ④ 收尾）；
   ⑦ **#79** 老自建图集的 `isUserCreated` 回填、**#84** G18 的 3 条 URI 尾巴（0.01%，等报障再动）；
   ⑧ 审计遗留的死代码：~~D1/D2 月份旧 UI 死链~~ ✅ **r273 已清（约 745 行）**；还剩 `DeckBulkGate` 定义了没接线、`ViewerOverlay` 缺分享、几处玻璃构件没接线。
5. **动手前**：`git log --oneline -15` 看节奏；到 spec 里搜编号确认需求原文；
   **文档里任何"某处仍是坏的/某个数字是 X"，都要当场重新量一次再引用**
   （r265 的教训：我沿用 r240 的「51307 条全 FAILED」写了一整轮，真机实测其实是 28,451 成功 / 3 失败，见 §10 第 16 条）。
6. **每轮收尾七件套**（§3 末尾）：编译+全量单测 → 抬版本 → spec 追加 → HANDOFF §4/§8/§13 同步 →
   APK 到根目录 → `aapt2` 包内版本核对 + dexdump 寄存器（**最高 `DeckScreenKt` 239，余 16**）→
   视觉改动深浅各截图 → `git commit`（**不带临时脚本与截图**）。
7. **红线，违反一次就要返工**：NAS 凭据不入仓库不入日志（**别 cat `shared_prefs/liangqing-nas.xml`，里面有密码**）；
   真机上的用户照片一律不碰，删除类实验只动自建 `lq-*` / `zz-lq-*` 探针；连真 NAS 只允许扫描（PROPFIND 读），
   **不许点任何执行/隔离/清空/删除**；"已修复"必须有截图 + `uiautomator dump` bounds / 像素证据，没实测就直说没实测。
8. **环境坑清单**在 §9.1（冷启动忙 4–20s 期间别注入 tap、`MSYS_NO_PATHCONV=1` 给 adb 路径、
   二进制用 `exec-out` 不用 `shell`、`cmd //c ".\gradlew.bat …"`、python heredoc 控制台是 GBK 但写文件是 UTF-8、
   uiautomator 偶尔吐 0 个节点要以截图为准、模拟器图库那张探针会反复弹「删除原位置的照片」⇒ 一律点**稍后处理**）。
---

## 13. 交接时的即时状态（2026-11-09 18:45 · **r305 已出货 · 276/0.54.28**）

**✅ r305（本轮）：`LqColor` 页面级 token 化，出货 276 / 0.54.28-liangqing**
- 来路：用户「请继续吧」。真机侧三项（B1 补装 / B7 补验 / U2 gfxinfo）全卡设备离线 ⇒ 做代码侧唯一已拍板项，方案 `docs/VIEW-CONSISTENCY-PLAN-2026-11-08.md` §9.3 原排 r296，被压九轮。基线 HEAD `b8a2dd4`、275/0.54.27、GATE 930/0/0/8。
- 开工先重量（§10 第 16 条）：**37 文件 / 170 处** `if (isDarkTheme) X else Y`，按「角色 + 取值」聚成 **32 种形态**；量出的真分歧只有三处 —— 浅底 `#F2F2F7` vs `WarmWhite #FAF9F7`（1 处）、深底纯黑 vs `CatBlack #1A1A1A`（1 处）、浅主文字纯黑 vs `#1A1A1A`/`#1C1C1E`（19 处）。
- **14 个 token** 全在 `ui/theme/LqColor.kt`：`background`（深纯黑 / 浅 `#F2F2F7`）、`card`（`#1C1C1E` / 白）、`cardElevated`（`#2C2C2E` / 白）、`fillOnCard`（`#2C2C2E` / `#F2F2F7`）、`fillStrong`（`#2C2C2E` / `#E5E5EA`）、`primaryText`（白 / 纯黑）、`divider`（`#38383A` / `#E5E5EA`）、`controlTrack`（`#3A3A3C` / `#E5E5EA`）、`inputFill`（`#3A3A3C` / `#F2F2F7`）、`elevatedControl`（`#2D2D2D` / 白）、`onElevatedControl`（白 / `#1A1A1A`）、`actionSurface`（金 / `#1A1A1A`）、`onActionSurface`（`#1A1A1A` / 白）、`inverseSurface`（`#2C2C2E` / `#1C1C1E`）。
- 替换 **143 处 / 33 文件**（`git diff` 34 files、+222 / −131）。**只有 `primaryText` 与 `background` 会改变颜色**（19 + 1 处，即拍板的「少数派改多数派」），其余 12 个 token 与被替换字面量**逐位相等** ⇒ 不产生计划外观感变化。这是敢一次动 34 个文件的依据：值相等，不是「看着差不多」。
- **中途踩坑（务必记住）**：首版脚本按「任意 `dark` 条件 + 深浅颜色对」匹配，把 **`LqColor.kt` 自己的 14 个 token 函数体也换了** ⇒ `fun background(dark) = LqColor.background(dark)` 自递归，能编译、一跑必栈溢出。当场修：逐函数回填正确体 + 脚本加「跳过 `LqColor.kt`」护栏 + 加自检「定义体内不得再出现 `LqColor.xxx(dark)`」。**教训：token 定义文件必须与调用点替换隔离。**
- 两道脚本自检（不是肉眼）：① 按调用点参数名判角色（`textColor`/`contentColor`/`iconColor` = 前景，`background`/`container`/`fill`/`track`/`divider` = 容器），查「文字 token 用在容器」「容器 token 用在文字」⇒ **真错配 0 处**（唯二命中是 `Modifier.background(color = ...)`，人工核对无误）；② 残余盘点 ⇒ **24 处**深浅三元式留下，四类理由逐条写进 spec 305。
- TDD +**12** 条 `LqColorTokenTest`：把 22:0x 拍板的取值钉成断言（含「`background` 不得等于 `WarmWhite`」「`primaryText` 不得等于 `CatBlack`/`1C1C1E`」的反向检查），另查成对前景/背景的对比色，防白底白字。GATE **930 → 942**。
- 门禁/产物：`gate.sh` **PASS 942/0/0/8**、`aapt2` **276/0.54.28**、`两清-r305-LqColor全页token化-0.54.28.apk`（69,356,957 B，md5 `61a631c5bc427f4eaf00c5cf12c2fa41`）。
- dexdump（18 dex 全量，口径 = 打印的十六进制原值）：最高 **`AlbumViewScreenKt` 238**（余 17）、`DeckScreenKt` **234**（r304 曾 239）、`DeckGalleryGridKt` 221、`MonthDrilldownPickerKt` 214、`CollectionScreenKt` 208、`CardStackKt` 204、`LqColor` 9。`DeckScreenKt` 239→234、`AlbumViewScreenKt` 237→238 都因为本轮改过这两个文件（三元式→静态调用），属预期。
- 设备（模拟器 276）：浅色——首页（`#F2F2F7` + 白纸卡）、回收站、设置、图库、图库确认弹窗；深色——首页（纯黑底）、回收站、设置、整理范围、图库、相册宫格、相册**列表模式**、确认弹窗。共 **10 张**逐张目视，**无白底白字 / 黑底黑字**，分割线、选中态、金色图集卡均正常；FATAL/ANR **0**；主题还原 `LIGHT`。
- **环境插曲（重要更新）**：`-no-window -gpu swiftshader_indirect` 本轮**连崩两次**（5m30s 一次、启动后数分钟一次，都是宿主侧 gfxstream 合成 SIGSEGV）。换 **`-gpu guest`** 后整轮稳定（十余分钟、二十余次 screencap+tap 无事故）⇒ **以后首选 `-no-window -gpu guest`**。全程未 `-wipe-data`，数据与偏好都在。
- 红线：本轮纯颜色取值与结构重排，**没碰文件系统 / NAS / 删除逻辑**。临时替换脚本用完即删，不入库。
- 剩余挂账：**B1** 真机补装 276、**B7** 两处远端手势补验、**U2** 图库卡顿（真机 gfxinfo）、**A9** 引导三页深色底待拍板、r300 大图清晰度仍未目视、A3 与 §0.4 #3#6#7#9#10 等拍板。

**✅ r304：U4 远端查看器手势接线 + 回收站列表补删除时间，出货 275 / 0.54.27-liangqing**
- 来路：用户回归「这个项目回来了，请仔细阅读相关文档，然后继续。」⇒ 取 §0.1 欠账里**唯一可落地**的一项（真机离线挡 B1、U2 要真机 `dumpsys gfxinfo`、`LqColor` 需逐页回归）。开工基线 HEAD `b61aa41`、274/0.54.26、GATE 921/0/0/8。r298 文末第 8 项已把接线点查清（提示条文案写死 `:742/:769`、四页里只有手机独有传回调）。
- **开工前三问（按硬规矩：跨页一致性做不到要问、不可逆动作不许裸做）**：① 远端下滑 = **忽略/放行**（不是"恢复"，远端条目没有本地副本）② 隔离区上滑 = **松手即删**（不加二次确认，注释里写明别按批量删除的直觉加回确认框）③ 回收站列表副标题 = **补删除时间**。
- 提示条参数化：新文件 `ui/components/ViewerSwipeHints.kt`（68 行）三套语义 `Local`（绿「松手移入回收站」/ 蓝「松手选择图集归类」）、`NasQuarantine`（金黄「松手移入隔离区」+ `Inventory2` / 灰「松手忽略这一项」+ `Block`）、`Quarantine`（红「松手彻底删除」+ `Delete` / 蓝「松手下滑还原」+ `Restore`）；`SwipeableViewerOverlay` 增 `swipeHints: ViewerSwipeHints = ViewerSwipeHints.Local`（`:199`），两处提示条改读参数（`:743/:749/:755`、`:770/:776/:782`）⇒ **既有 7 个调用点零改动、观感逐像素不变**。图标只用 `material3` 核心集（项目无 `material-icons-extended`）。
- 三页接线：NAS 独有（`CollectionPages.kt:225-234`，键 `identity.key`）、大小不同（`:630-639`，**复合键 `nasKey|phoneKey`** ⇒ 回调 `substringBefore('|')`）、隔离区（`QuarantineScreen.kt:237-250`）。`onDeleteEntry` 一律 `if (canIsolateHere)` 门控（`canCleanUp == true`），熔断时**按设计不出提示条**；`viewerRemovedKeys` 做乐观剔除，与手机独有页 r264 起同款。
- **顺手修掉崩溃隐患（自己读代码发现，非用户报）**：`rememberPagerState(initialPage = index.coerceIn(0, total - 1))` 在远端列表被处置空时 `coerceIn(0, -1)` 是空区间 ⇒ `IllegalArgumentException`。抽 `ViewerSwipePolicy.initialPage(index, total)`（`total <= 0` 回 0），组件再加零条目守卫（`totalCount == 0` ⇒ `onDismiss()` 后 return）⇒ 删空是「自动收起」，不是留黑壳。设备实证：隔离区删完最后一项后查看器自动收起、页面变「隔离区是空的」、无崩溃。
- **揪出并修掉一个长期真 bug（与手势无关）**：首版接线后实测「忽略」时 Toast 说成功、**清单 228 项纹丝不动**。根因 `currentBacklog` 首读 `proposed?.backlog`，而 `ignoreIdentities` / `clearIgnoredIdentities` 只改 `state` 不改 `proposed` ⇒ 读回旧清单。修法：新增 `BacklogReport.hidingIgnored(ignored)`（`sync/Backlog.kt`，就地过滤 `nasOnly`/`phoneOnly`/`sizeMismatch` 并下调 `phoneOnlyCount`，无变化原样返回）+ `NasSyncViewModel.applyIgnored` 双路（有 `proposal` 就 `BacklogPlanner.analyze` 重算并回写 `proposed`，只有缓存态则就地过滤）。修后实测 **227 → 226**、查看器 `26/226`。
- 回收站删除时间：新文件 `ui/screens/RecycleRowLabel.kt`（46 行）`subtitle(sizeText, isVideo, deletedAtMillis, zone)` ⇒ 「`58.55 kB · 视频 · 11-08 07:02`」。**2000 年门槛** `TRUSTED_AFTER_MILLIS = 946_656_000_000L` 挡住 `RecycleBinManager` 迁移旧账本时补的假时间戳（`index + 1` → 1970 年附近），低于门槛只显示尺寸与类型。
- TDD +9（`ViewerSwipePolicyTest` +2 先红 `Unresolved reference 'initialPage'` / `RecycleRowLabelTest` 新 5 / `BacklogIgnoreTest` +2）：完整 `gate.sh` **PASS 930/0/0/8**、`aapt2` **275/0.54.27**、`两清-r304-远端查看器手势与回收站时间-0.54.27.apk`（69,356,957 B，md5 `d1d5e5dee88c5480b2abb75a81ceed09`）。
- dexdump（18 dex 全量，口径 = 打印的十六进制原值）：最高 **`DeckScreenKt` 239 不变**（余 16）、`AlbumViewScreenKt` 237、`SwipeableViewerOverlayKt` 121、`RecycleBinScreenKt` 149、`CollectionPagesKt` 83、`QuarantineScreenKt` 86、`ViewerSwipeHints` 20、`RecycleRowLabel` 15、`BacklogKt` 16、`NasSyncViewModel` 40。新符号进包已核（`hidingIgnored` 在 classes5、`RecycleRowLabel` 在 classes8）。⚠️ `AlbumViewScreenKt` 234→237、`CollectionScreenKt` 210→209 两处差异是本轮**未改**的两个文件，来自旧测量偏差，以本轮实测为准。
- 设备实测（模拟器 275 + **mock NAS**）：NAS 独有上滑金黄「松手移入隔离区」✓ / 下滑灰「松手忽略这一项」→ 出「已忽略 1 项（不再列出）· 恢复」，228→227（修 bug 后 227→226）✓；隔离区上滑红「松手彻底删除」→ mock 上文件真删（PROPFIND **2→1**）✓、下滑蓝「松手下滑还原」→「已还原 1 项」+ MOVE 回原路径 + **查看器自动收起** ✓；回收站列表浅/深双主题读到「`58.55 kB · 视频 · 11-08 07:02`」，无截断 ✓；FATAL/ANR **0**；验完主题还原 `LIGHT`。
- **未验（如实标注）**：① **大小不同页**（模拟器 `0 项 · 已熔断`，只有同款代码对照）② **NAS 独有上滑隔离的实际执行**（mock 名字与手机侧零匹配 ⇒ `matchRate 0 < 0.8` ⇒ `canCleanUp=false` ⇒ 按既有安全设计不出提示条，非 bug）③ 真机侧全部未验（仍 262 离线）⇒ ①② 挂 **B7**。
- 环境插曲：模拟器三次 **SIGSEGV（exit 139）**，统一模式「一进设置页/图库就崩」，日志 `Failed to load opengl32sw` + `UpdateLayeredWindowIndirect failed` ⇒ 崩在宿主窗口合成路径，与业务代码无关；改 **`-no-window`** 启动后整轮无崩溃，**未 wipe-data**。
- 红线：NAS 侧写操作**全部打在 mock NAS**（`tools/mock-nas`），没连真 NAS、没碰真机照片；`shared_prefs/liangqing-nas.xml` 未 cat。
- 剩余挂账：U2（真机 gfxinfo 基线）、`LqColor` token 化、r300 大图清晰度仍未目视、A3 / §0.4 #3#6#7#9#10 等拍板、**B1 真机补装 275**（263–275 全未装）。

**✅ r303：浏览页滚动条随页同步 + 行程端点落首/末行中线 + 切换图标收敛，出货 274 / 0.54.26-liangqing**
- 来路：用户一条消息四项 UI 报障。开工基线 HEAD `8d65ecb`、273/0.54.25、GATE 914/0/0/8。
- 图标：`ViewModeToggle(iconSize: Dp = 20.dp)`，`ModeIcon` 在 `iconSize × 0.83` 内盒绘制（Material 字形自带光学留白）；点击区仍 34dp；**7 页共用一处改，无调用点传参**。相册页先试 24dp（实测 52px）仍大于「⋯」41px ⇒ 回落 20dp。
- 滚动条：新增 `ScrollbarProgress.fraction(firstIndex, firstOffsetPx, itemHeightPx, total, visible)`，分母 `total - visible`（滚到底时 `firstVisible == total - visible`，拇指末端才对齐末行），`itemHeight<=0`/`total<=visible` 归零；`MonthTimelineRail` 增 `progress`，拇指位移走 `Modifier.offset { IntOffset(0, (track*frac).roundToInt()) }` —— **layout 阶段**读状态，逐帧跟手（拖动时 `dragFrac` 仍抢占）；`AlbumViewScreen` 的 `railItemHeightPx` 取 key 以 `t-` 开头的项（绕开矮的分组标题 `h-*`），rail padding 改「内容 padding + 半行高」。
- 收掉的死代码：`AlbumViewScreen` 的 rail 只由宫格分支渲染（r278 起）⇒ 我给列表模式加的 `LazyListItemInfo.size` / 列表 `scrollToItem` 分支不可达，已删除；`CollectionScreen` 保留模式判断（该页 rail 两模式都显示）。
- 门禁 / 产物：`gate.sh` **PASS 921/0/0/8**（914+7）、`aapt2` **274/0.54.26**、`两清-r303-滚动条同步与图标收敛-0.54.26.apk`（69,340,573 B）、18 dex 最高 **`DeckScreenKt` 239 不变**。
- 设备（模拟器 274）：探针相册 `zzr303`（30 张，跨 6/7/8 月）⇒ 切换字形 **44×44 px**（「⋯」11×41）、rail 拇指顶部 **473..608**（首行中线 ≈470）↔ 滚到底 **1855..1986**（末行中线 ≈1989）、深色 rail 灰白胶囊可见；验完删探针（文件 + 媒体索引，`content query` 回 `No result found`）并切回浅色。
- 红线：未连 NAS、未碰真机照片、未改账本/偏好、模拟器未 `-wipe-data`。
- 剩余挂账：`CollectionScreen` 的 rail progress **无设备目视**（模拟器 NAS 清单 0 项）、U2/U4/`LqColor`、r300 大图清晰度仍未目视、**B1 真机补装 274**（263–274 全未装）。

**✅ r302：D 组 dormant 清理，出货 273 / 0.54.25-liangqing**
- 来路：r299 用户拍板删掉图库「系统相册」入口后，`SystemAlbumViewScreen`（1047 行）+ `SystemAlbumSelectionPolicy`（45 行 + 7 单测）+ `SYSTEM_ALBUM_VIEW` 路由 + `AlbumDeleteConfirmDialog` 一直挂着「D 组待清理」。真机仍 262 离线、U2 要真机 gfxinfo 基线、U4 是 NAS 删除红线 ⇒ 本轮做这件唯一可安全落地的事。开工基线 HEAD `927c0c3`、272/0.54.24、GATE 921/0/0/8。
- 引用面先量后删：`SystemAlbumViewScreen()` 全仓库只有 `MainActivity` 一处调用；`SystemAlbumSelectionPolicy` 只被该页用；`AlbumDeleteConfirmDialog` 只有一条 `AlbumViewScreen` 的无用 import；路由三处（枚举/parent/`when` 映射）。
- 改动：四个文件删除（页面、策略、策略测试、确认框 109 行）+ `AppScreen` 去枚举与 parent 映射 + `MainActivity` 去 import / `selectedBucketName` / `systemAlbumViewContent`（60 行）/ 映射分支，`onSystemBucketClick = { }`；`DeckGalleryGrid` 注释改为「要恢复入口请 git revert r302」。
- 刻意保留：`CategorizedAlbumsView` 的 `systemBuckets`/`onSystemBucketClick` 形参与 `if (systemBuckets != null)` 段、`DeckGalleryGrid` 的 `systemBuckets = null`（r299 拍板）、`AlbumManager.refreshAlbumsFromSystem` 数据源（**不能删**，手机图集靠它构建）。
- 门禁 / 产物：`gate.sh` **PASS 914/0/0/8**（921 − 7，无新增 skip）、`aapt2` **273/0.54.25**、`两清-r302-D组dormant清理-0.54.25.apk`（69,324,185 B）；18 dex dexdump 最高 **`DeckScreenKt` 239 不变**（`AlbumViewScreenKt` 234、`AlbumDialogsKt` 178、`RecycleBinScreenKt` 149、`TrashConfirmCopy` 19）；APK 内 `SystemAlbumViewScreenKt` **0 命中**。
- 设备实测（模拟器 273）：图库 7 个图集照常 → Camera 相册页「1 张照片 · 4 个视频」→ 返回回图库 → 回收站「6 项待处理」，FATAL/ANR **0**。**非 UI 改动**，未做深浅截图（应与 272 逐像素相同）。
- 红线：未连 NAS、未碰真机照片、未改账本/偏好。
- 剩余挂账：U2（真机 gfxinfo 基线）、U4（NAS 删除护栏）、r300 大图清晰度**仍未目视**、A5/A6 拍板、**B1 真机补装 273**（263–273 全未装）。

**✅ r301（本轮）：回收站删除弹窗三层压到两层（方案 A），出货 272 / 0.54.24-liangqing**
- 来路：r298 第 2 项报障——用户看 r301 提案（方案文档 + 可点原型，提交 `17c750a`，代码零改动）后回「**就按照推荐的来**」⇒ 方案 A。开工基线 HEAD `17c750a`、271/0.54.23、GATE 915/0/0/8。
- 现状实测（改造前）：三层串联——页面 `TabulaDialog`（单张 `RecycleBinScreen.kt:610` / 清空 `:581`；**批量 `:276` 没有**）→ 全局 `pendingTrashChoice` AlertDialog（`MainActivity.kt:465/1401-1405/2112`，全仓库只回收站用）→ 系统框；单张 3 / 批量 2 / 清空 3。
- 改动：① 新增 `TrashConfirmCopy`（`DESTINATION` / `FREE_SPACE` / `singleBody` / `batchTitle` / `batchBody` / `clearBody`，清空明细仍走 `RecycleClearSummary`）；② `RecycleBinScreen` 增 `pendingBatchDelete`，`deleteSelected()` 先写状态，新增第三个 `TabulaDialog`（批量标题带项数）；单张/清空文案改用统一函数；③ `MainActivity` 删 `pendingTrashChoice` 与全局 `AlertDialog`，三回调直连 `commitTrashDelete(..., SYSTEM)`。
- 结果：单张 3→**2**、批量 2→**2**、清空 3→**2**；去向 + 30 天提示 + 「要真正释放空间」一句三入口同源；清空仍保留分相册明细（r147）。未动 `commitTrashDelete` 与系统链路、未动其它页面。
- TDD：6 条先红（`Unresolved reference 'TrashConfirmCopy'`）→ 绿；完整 `gate.sh` **PASS 921/0/0/8**、`aapt2` **272/0.54.24**、根目录 `两清-r301-回收站弹窗两层-0.54.24.apk`（67MB，旧包不删）、18 dex dexdump 最高 **239 不变**（`RecycleBinScreenKt` 0x149=149、`TrashConfirmCopy` 0x19=25）。
- 设备实测（模拟器 272，浅色为主 + 深色一遍）：清空 7 项 → 弹窗明细「Camera·2 / lqb178·2 / 另有 3 个相册·3」合计 7，加两句新提示 → 确认后**直接**弹系统框（无中间层）→ Deny → 7 项原样；批量长按 1 项 → 页面弹窗「移入系统最近删除（1 项）」→ 确认 → 系统框 → Deny；单张查看器「3 / 7」→ 彻底删除 → 页面弹窗新文案 → 确认 → 系统框 `zz-b1.jpg` → **Allow** → 账本 7→6、查看器变「3 / 6」、FATAL 0。截图：`.shots/r301_clear_dialog.png`、`r301_batch_dialog.png`、`r301_single_dialog.png`、`r301_dark_clear_dialog.png`。
- 环境插曲：模拟器本轮**两次自行退出**（`tasklist` 零 qemu 进程、emu 日志是「graceful shutdown」而非 SIGABRT），重启用 `-gpu swiftshader_indirect`、**未 wipe-data**，数据核对无丢失（账本 6 项）；主题验完深色后通过 `run-as ... sed` 改 `shared_prefs/tabula_prefs.xml` 的 `theme_mode` 回 LIGHT（改前已 force-stop），重启复验浅色。
- 红线：只真删了模拟器探针 `zz-b1.jpg`（事前后均核对账本）；未碰真机照片；未连 NAS；系统框其余两次都只点 Deny；账本从备份还原（剔除已删的 zz-b1）。
- **剩余挂账**：**U2** 图库卡顿（需真机 gfxinfo 基线）、**U4** 远端查看器手势（单独一轮 + NAS 删除护栏）；r300 大图清晰度**仍未目视**；A5/A6 等用户拍板；D 组 dormant 清理；**B1** 真机补装 272（263–272 全未装）。

**✅ r300（本轮）：NAS 大图清晰度——查看器中间帧与原图升分辨率 + ARGB_8888 硬封顶，出货 271 / 0.54.23-liangqing**
- 来路：r298 用户 8 项报障第 5 项「NAS 清单打开图片清晰度不够」的后半，用户拍板方案「硬封顶 3072」（否决软封顶近全尺寸 OOM、否决只升中间帧）。开工基线 HEAD `59f571e`、270/0.54.22、GATE 912/0/0/8。
- 根因：远端查看器三级 `SwipeableViewerOverlay.kt:1412-1438` 中间帧 1024 RGB_565、原图 2048；且 `sampleSizeFor` 是**软封顶** `[target, 2target)` ⇒ 5000px 原图按 3072 会近全尺寸解码 ≈75MB（6000px ≈113MB）OOM。
- 改动：① 新增 `sampleSizeForCap`（最小 2 的幂使最长边 ≤ maxPx，落 `(maxPx/2, maxPx]`），`loadOriginalBitmap` 改用它（3072 ARGB ≈ 28MB 封顶）；② `loadImageThumbnail` 加 `config` 参数默认 RGB_565（网格六处零改动），查看器传 ARGB_8888；③ 查看器中间帧 1024→1600 ARGB、原图 2048→3072。缓存键不变（1600 与网格 targetPx 不撞）。
- TDD：3 组失败用例（`sampleSizeForCap` 未定义 ⇒ `Unresolved reference` 红）→ 实现 → 绿；`QuarantineThumbsTest` 3→6（硬封顶值 / 跨尺寸最长边≤maxPx 性质 / 零维守卫）。
- 门禁 / 产物：GATE **915/0/0/8**、aapt2 包内 **271/0.54.23**、根目录 `两清-r300-NAS大图清晰度-0.54.23.apk`（69.5MB，旧包不删）；全量 15 project dex `dexdump -d` 最高 **239 不变**（<250，余 11）。
- ⚠️ **设备验证缺口**：改的是远端解码路径（`entry.localUri==null`），模拟器四清单 0 项 + 本地图走 Coil 分支不进此管线、真机离线 ⇒ **清晰度未目视**，只有单测 + 代码核对。需真机 + NAS 大图复验（重点看 5000px+ 原图不 OOM）。连 NAS 全程只读，不点隔离/删除/清空。
- 红线：没 cat 凭据；没碰真机照片；没执行任何删除/隔离/清空；模拟器未 `-wipe-data`；纯解码管线改动 ⇒ 不跑深浅双主题（非主题/布局）。

**✅ r299（上一轮）：删掉图库「系统相册」入口（与手机图集重复），出货 270 / 0.54.22-liangqing**
- 来路：用户回归原话「这个项目回来了，请仔细阅读交接文档，然后推进未完成任务，同时删掉图库里面的系统相册入口，内容和手机图集的重复了。」⇒ 推翻 r298 第 1 项「恢复入口」（用户看过恢复效果仍要删）。开工基线 HEAD `379abc2`、269/0.54.21、GATE 912/0/0/8。
- **单行 choke point**：`DeckGalleryGrid.kt:204` 把传给 `CategorizedAlbumsView` 的 `systemBuckets` 由 r298 透传实参改回 **`null`**（`CategorizedAlbumsView.kt:479` 只有非 null 才渲染系统相册段头 + `SystemBucketRow`）⇒ 整段不渲染，精确回到 r158–r297 隐藏态。**数据源不动**：`AlbumManager` 仍用 `systemBuckets` 构建手机图集（系统相册内容并入手机图集显示），只删重复入口。形参 `systemBuckets`(`:82`)/`onSystemBucketClick`(`:86`) 保留作可逆 dormant；调用方 `DeckScreen.kt:1201` 零改动。
- **dormant 死代码（D 组待清理，本轮不删）**：`SystemAlbumViewScreen.kt`（1047 行）+ `SystemAlbumSelectionPolicy`（7 单测仍跑 ⇒ 测试数不变）+ `SYSTEM_ALBUM_VIEW` 路由 + `AlbumDeleteConfirmDialog`（`AlbumDialogs.kt:413`）。该入口「删→r298 恢复→r299 再删」反复，保留代码保可逆，**别擅自再加回来**。
- 门禁：完整 `gate.sh` **PASS 912/0/0/8**（纯 UI、无新增单测）、`aapt2` **270/0.54.22**、根目录 `两清-r299-删除图库系统相册入口-0.54.22.apk`（67MB，旧包不删）。dexdump 重跑（project dex 15 文件）：最高 **`DeckScreenKt` 239 不变**（<250 余 16）、本轮动的 `DeckGalleryGridKt` **223**、`AlbumViewScreenKt` 234、`CollectionScreenKt` 210。
- 设备（模拟器 `tdashcam_phone` · 270）：浅色 + 深色各一遍。图库页只剩「**手机图集 · 7 个图集**」（新建图集 / Camera 3 / zzlqBBB 4 / lq242 5 / zzlqCC 3 / Pictures 1 / zzlqA 1 / zz-r258-empty 0）+「NAS 清单」；**`系统相册` 文本计数 = 0**（`uiautomator dump` 全量 text 核对），深色纯黑底 + `#1C1C1E` 卡片。`FATAL EXCEPTION` / `ANR in com.liangqing` 全程 **0**。截图 `.shots/r299_light_gallery.png` / `r299_dark_gallery.png`。
- 红线：图库「删除原位置的照片」弹窗两次都只点「**稍后处理**」，没点「删除原图」；没 cat 凭据；没碰真机照片；没执行任何删除/隔离/清空；连真 NAS 全程只读；模拟器**未 `-wipe-data`**；验完主题切回浅色。
- ⚠️ **重大环境插曲（已自愈，下一手必读）**：出货前模拟器陷入 **SurfaceFlinger `RenderEngine` SIGABRT 启动循环**（`Fatal signal 6 … (RenderEngine), pid surfaceflinger`，约每 20s 一次、累计 28 次）⇒ 花屏（粉色竖条纹）+ App 首扫 `No response to onStopJob` ANR 被杀 + `sys.boot_completed` 永远空。根因 = AVD `config.ini` 的 `hw.gpu.enabled=no`+`hw.gpu.mode=auto` 软件 RenderEngine 崩溃，**与 r299 代码无关**。恢复：`adb emu kill` 干净关机 → 原启动命令加 **`-gpu swiftshader_indirect`** 重启（`emulator.exe -avd tdashcam_phone -no-snapshot-save -no-audio -no-boot-anim -gpu swiftshader_indirect`，数据全保留）⇒ 32s 干净启动、RenderEngine 崩溃 0、App 稳定渲染。**再遇花屏/启动循环直接用这个 GPU flag，别怀疑业务代码。**
- **剩余挂账**：r298 文末 3.5 项调研结论仍有效（第 2 回收站弹窗简化需先出方案给用户选 / 第 4 图库卡顿先量 `dumpsys gfxinfo` 基线 / 第 5 NAS 大图清晰度方向明确 / 第 8 远端手势 NAS 删除红线单独一轮）；**B1** 真机补装 270（263–270 全未装）；D 组 dormant 清理候选见上。（**#85 早已在 r276 落地**——`SettingsScreen`/`TutorialScreen` 深色分支已并 `LqColor.secondaryText()`，commit `49dae16`；旧任务表与个别挂账行误标 pending，已勘误。）

**✅ r298（上一轮）：用户 8 项报障第一轮，销 4.5 项，出货 269 / 0.54.21-liangqing**
- 用户一次给 8 项（原文见 spec 298 开头，后续轮次按此逐条销账）。本轮做掉方向明确、低风险的 4.5 项，其余 3.5 项先做完只读调研。
- **A7 恢复系统相册区入口**：`DeckGalleryGrid.kt:202` 的 `systemBuckets = null` → 透传实参（用户拍板）。⚠️ 恢复后立刻暴露第二问题：图库页传 `hideHeaders = true`，`CategorizedAlbumsView` 的「系统相册」段头被 `if (!hideHeaders)` 门控 ⇒ 段头一起被藏，只剩一堆无名列表行。改为**无条件渲染段头**（该构件唯一调用点就是图库页，门控本无意义；`nasHeaderIndex` 不受影响，因为系统相册段在 NAS 段之后）。
- **切换图标（第 3 项）**：`ViewModeToggle` 去 `.clip` + `.background(Color.White)` 白底方框；`ModeIcon` 18→**24dp**（与同行 Material Icon 一致）；着色由写死 `#1C1C1E` 改 `textColor`。4 调用点零改动 ⇒ 7 页全覆盖；**A6「深色白底偏亮」销账**。
- **四清单多选隐藏筛选 Dock（第 7 项）**：`CollectionScreen` 的 `FilterDock` 此前无条件渲染（时间轴有 `!selectionMode`、它没有），与 `BatchActionBar` 同贴底互压 ⇒ 包 `if (!selectionMode)`，与另三页同口径。
- **顶部说明两端对齐（第 6 项）**：`CollectionScreen:500` 的 `Text` 补 `fillMaxWidth()` + `TextAlign.Justify`；四清单 + 隔离区共用此外壳，一处改 5 页。其余页面无此文案，不需要改。
- **手机独有视频缩略图（第 5 项一半）**：`CollectionPages` 的 `thumbnail` 对视频也走 `AsyncImage`，而 Coil 不解码视频 URI ⇒ 只剩占位图标。改为 `entry.isVideo` 走 `VideoTileFrame`（与回收站/相册详情同款首帧构件，自带播放角标）。
- 门禁：完整 `gate.sh` **PASS 912/0/0/8**（纯 UI，无新增单测）、`aapt2` **269/0.54.21**、18 dex **30,049 类 / 67,217,836 字节**、最高 `DeckScreenKt` **239 不变**、`CollectionScreenKt` 210、`CategorizedAlbumsViewKt` 163、`SystemAlbumViewScreenKt` 169。
- 设备（模拟器 269）：图库页滚到底出现 **「系统相册 7 个」段头 + 行式列表**（`lq242 / zzlqBBB / zzlqCC`，带右箭头，与「手机图集」「NAS 清单」同风格，`.shots/r298_gallery_system_album.png`）；顶栏切换图标**无白底方框、与「⋮」同尺寸同色**（`zz-r258-empty` 相册页实拍，`.shots/r298_*`）；`FATAL EXCEPTION` / `VerifyError` **0**。
- ⚠️ **四清单在模拟器全 0 项**（前三个「已熔断」）⇒ 第 6/7 项与视频缩略图**无设备目视证据**，只有代码对照；真机（r269 实测有 1927 项）回来后必须补。
- 红线：图库「删除原位置的照片」弹窗只点「稍后处理」；没 `cat` 凭据；没碰真机照片；没执行任何删除/隔离/清空；连真 NAS 全程只读。
- **剩余 3.5 项（下一轮 r299）**：U1 回收站弹窗简化（三层链路 + 撤销条替代方案）、U2 图库卡顿（两层根因 + 三个低风险方向）、U3 NAS 大图清晰度（三级加载参数）、U4 远端查看器手势（提示条需参数化 + 业务函数现成 + NAS 红线）。**结论与行号在 spec 298 文末**。

**✅ r297（上一轮）：系统相册页补整条多选链 + 宫格/列表双模式，出货 268 / 0.54.20-liangqing**
- 来路：§0.2 R297 / §8 待办池 / `docs/VIEW-CONSISTENCY-PLAN-2026-11-08.md` §7 独立审计结论「系统相册页整条多选链缺失」。用户「这个项目回来了，让仔细阅读交接文档，继续完成未完成的任务」。开工基线：HEAD `3c4e9dd`、267/0.54.19、GATE 905/0/0/8、仅 emulator-5554 在线、真机仍 262。
- **按 21:25 硬规矩先做逐项对照**：该页与手机图集页属同类结构（本地 `ImageFile` 列表 + 宫格/列表 + 筛选 Dock + 时间轴 + 查看器），**没有「做不到统一」的项** ⇒ 本轮无需替用户拍板；「能统一但本轮没做」的三项已列 R299。回收站 / NAS 四清单属另两类，历史已分别拍板，不硬套。
- TDD：`SystemAlbumSelectionPolicyTest` 7 条 → 红 **8 处 `Unresolved reference`** → 新建纯函数 `SystemAlbumSelectionPolicy`（toggle / toggleAll / pruneToVisible / orderedKeys / subtitle / showBulkBar）→ 绿 **912/0/0/8**。`subtitle` 复用 `formatBytes`/`formatStamp`，与手机图集页同为「大小 · 日期」。
- 代码（`SystemAlbumViewScreen.kt` 单文件）：复用 **r293 `StringDragSelectState`**（内含 `DragSelectPathState`）、**r295a `ViewModeToggle`**、`SelectionBadge`、`BatchActionBar`/`BatchActionItem`、`AlbumPickerDialog`，**没有另起一套**。补齐双态顶栏（取消 / 已选 N 项 / 全选）、多选态 `BackHandler`、筛选裁选区、宫格与列表两套 `gridDragHandlerString` + `ItemBounds`、长按进多选、点选 toggle、选中圈仅多选态、批量条（复制到图集 / 分享 / 删除）、删除确认框、`viewMode` + `listState` 列表分支；点标题回顶、时间轴比例拖动与当前月改成 **mode-aware**，多选态筛选 Dock / 时间轴让位。列表行几何 12/8/8 + 56dp + 8dp/12dp 圆角与另两页逐项一致；宫格选中态用基准页 24dp 遮罩圈、列表用 22dp `SelectionBadge`，不混用。
- 编译两坑：① `lazy.items` 与 `lazy.grid.items` 同名 ⇒ 列表分支用 `items as lazyItems`（r296 同款）；② 顶栏改 `height(56.dp)` 与基准页一致，避免 `AnimatedContent` 双态切换跳高。
- 门禁 / 产物：完整 `gate.sh` **PASS 912/0/0/8**、`aapt2` **268/0.54.20**、根目录 `两清-r297-系统相册页多选链与列表切换-0.54.20.apk`（67MB，旧包不删）。全量 18 dex **30,049 类 / 67,217,108 字节**、最高 `DeckScreenKt` **239 不变**、`SystemAlbumViewScreenKt` **169**。
- ⚠️ **考古发现 + 取证口径（必须交代）**：`DeckGalleryGrid.kt:202` 把 `AlbumsGridContent` 收到的 `systemBuckets` **硬编码成 `null`** 再传给 `CategorizedAlbumsView`，后者只有 `!= null` 才渲染系统相册段 ⇒ **正式出货包里 `SystemAlbumViewScreen` UI 完全不可达**（`onSystemBucketClick → SYSTEM_ALBUM_VIEW` 是死链，与 §8 r158 的修正归因一致）。为拿设备证据，临时编译**验机包**：只把这一行改成实参打开入口，验完**立刻还原**（`git status` 复核只剩本轮 4 个预期文件）、重装根目录正式 268 包、主题切回浅色。**出货包不含该改动**。
- **设备实测（模拟器 · 验机包 · `uiautomator dump` + `input motionevent` 分步注入）**：顶栏「`zzlqBBB` / 4 张照片」+ `content-desc="当前宫格，点按切换到列表"` [952,147][1078,273] ⇒ r295a 构件接入（全 App 第 7 页）；点一下 → `当前列表…` + 4 行「`zz-b2.jpg` / `414 B · 2026-11-04`」，行左缘 **53px**、步长 **210px**，来回可逆；长按 → 「取消 / 已选 1 项 / 全选」+ 蓝选中圈 + 三钮等宽批量条 + 筛选 Dock/时间轴隐藏；点选 **1→2→1→4→0**（0 项仍留在多选态）；拖选重置后 **1→3→2→1**（回退即取消、起点保留）；删除确认框「确定要把选中的 1 张图片移入回收站吗？移入后可在回收站还原」**只点取消**未执行；浅色 + 深色各一遍（深色纯黑底 + `#1C1C1E` 卡片，文字与三色批量条清晰）；`FATAL EXCEPTION` / `VerifyError` **0**。截图 `.shots/r297_*`。
- ⚠️ **第一次拖选「回退无效」是测试前提错**：拖前 3 项已全选中，按 r293 规则「拖动前已选中的项不属于本轮新增，回退不会动它」⇒ 结果 3 是**正确**的；重置到 1 项后复测 1→3→2→1 通过，不是 bug。
- 红线：图库「删除原位置的照片」弹窗只点「稍后处理」；没 `cat` 凭据文件；没碰真机照片；删除/隔离/清空一个都没执行；连真 NAS 全程只读；没 `-wipe-data`；验机包改动已还原。
- **按规矩报用户待拍板**：**A7 系统相册区入口是否恢复**（不恢复 ⇒ 本轮能力看不到；恢复 ⇒ 图库页多出一段，改变既有简化形态，推荐恢复但不代选）。
- **剩余挂账**：**r298** `LqColor` 全页 token 化（基准已拍板）+ 结构本质不同页只核对底层构件；**r299** 该页顶部逐日信息 / 时间分组 / 双指变列数；**B1** 真机补装 268；**A5/A6**、**G4**、**P0-6/P1-4/P2**、**§0.4 #3/#6/#7/#9/#10** 按原样挂着。

**✅ r296（上一轮）：回收站改宫格/列表双模式，出货 267 / 0.54.19-liangqing**
- 来路：r295a 挂账的 r295b（用户「请继续」），同轮用户追加「梳理完善交接文档」。开工前基线核对：HEAD `1a38c26`、`266 / 0.54.18`、仅 `emulator-5554` 在线。
- 代码：`RecycleBinScreen.kt` 加 `viewMode: MediaViewMode` + `listState: LazyListState`；`RecycleBinTopBar` 增 `viewMode` / `onViewModeChange` 两参，右侧 Row **首部**插 `ViewModeToggle`（复用 r295a 那枚构件，全 App 第 **6** 页）；内容区 `if (viewMode == GRID) LazyVerticalStaggeredGrid else LazyColumn`，**列表分支复用同一份 `gridCells`**（含 `RecycleCell.Header` 分组标题）、同一个 `dragSelectState`、同一套 `selectedImages` / 查看器 / 长按进多选；新增 `RecycleListRow`（56dp 缩略图 + 视频首帧链路 + 播放角标 / 文件名 / 「大小 · 类型」/ 多选态 `SelectionBadge`），注册 `itemDragReceiverString`，`combinedClickable` 复用 onClick / onLongClick。**没动** `AlbumViewScreen` / `MediaBrowser` / 共用查看器 / 任何 NAS 写操作。
- **几何现场核对（不是照抄）**：行内部与 `MediaBrowser.kt 列表分支的 Row`、`AlbumViewScreen 列表分支的 Row` 逐项一致（56dp / 8dp 圆角 / 12dp 卡片 / 8dp 内边距 / 12dp 图文间距 / 卡片 `White`·`#1C1C1E` / 选中圈仅多选态）。**唯一不一致**：列表容器间距我最初写 4dp/4dp，而 `MediaBrowser.kt:404`、`AlbumViewScreen.kt:1085` 都是「横 12 / 纵 8 / 行距 8」⇒ 按用户「以多数页为准」的拍板改成 **12/8/8**。宫格分支仍 4dp/2dp（宫格密排与列表卡片本就是两套几何）。
- **编译期三坑**：① 重复 `import StringDragSelectState` → `Conflicting import`，删新加的；② `androidx.compose.foundation.lazy.items(...)` 全限定调用 `Unresolved reference 'items'` + 类型推断失败 → `import androidx.compose.foundation.lazy.items as lazyItems`；③ `return@items` 随之改 `return@lazyItems`。
- 门禁：`gate.sh --fast` 与完整 `gate.sh` 各 **PASS 905/0/0/8**（本轮纯 UI 复用，**未新增单测**，如实记录）；包内 **267 / 0.54.19**；dex **新口径** 29,999 类 / 67,134,700 字节（r295 同法回测 29,988 / 67,108,544）；`RecycleBinScreenKt` **148**、`DeckScreenKt` 仍 **239**、`AlbumViewScreenKt` 234。出货包 `两清-r296-回收站双模式-0.54.19.apk`（67MB，同名覆盖为最终版）。
- **设备实测（模拟器 267，全程 `input motionevent` 分步注入 + `uiautomator dump` 取证）**：
  · 切列表 → `content-desc` 由「当前宫格，点按切换到列表」变「当前列表，点按切换到宫格」，出现 56dp 缩略图 + 「`58.55 kB · 视频`」「`414 B · 照片`」两行 ✓
  · 容器几何改动生效实证：行左缘 x 由 32px → **53px**（密度 2.625 ⇒ +8dp），行步长 200px → **210px**（+4dp 行距）✓
  · 长按 → 「已选 1 项」+ 该行右侧选中圈 ✓；点选增加两项 → **3 项** ✓；点已选项 → **2 项**（取消）✓；再点同一项 → **3 项**（重新加选）✓
  · 拖选：行 2 → 行 4 ⇒ **3 项**；原路退回行 3 ⇒ **2 项**；退回起点行 2 ⇒ **1 项**（起点保留、本轮新增撤销）✓
  · 动作条「还原 / 彻底删除」左右对称；`还原` 真生效 **8 项 → 7 项**、自动退出多选、**保持列表视图**（viewMode 未被重置）✓
  · `彻底删除` 走**全局统一确认框**「移入系统最近删除（1 项）」+ 说明文案，**点「取消」未执行** ✓
  · 深浅双主题各走一遍宫格↔列表：深色卡片 `#1C1C1E` / 纯黑背景层次正常、文字可读；白底图标偏亮属 r295a 既定取舍（A6 重提）✓
  · `FATAL EXCEPTION` / `VerifyError` **0**，验完切回浅色。截图（`.shots/` 已被 gitignore，与本项目历史一致）：`.shots/r296_grid_dark.png`、`r296_list_light.png`、`r296_list_selection_light.png`、`r296_list_dark.png`、`r296_delete_confirm_light.png`。
- **口径订正（给下一个 agent 省时间）**：`Modifier.gridDragHandlerString` 在**非多选态是刻意的 no-op**（`isSelectionMode` 门控）⇒ 全 App 统一「长按进多选后才能拖」。我第一轮在浏览态直接拖，误判「列表拖选坏了」，复核代码才确认是设计。
- 红线：图库「删除原位置的照片」弹窗只点「稍后处理」；只点了 `还原` 1 项（模拟器测试文件 `zz-a1.jpg`）；`彻底删除` / `清空` 均未执行；没 `cat` 凭据文件；真机照片没碰。
- **按规矩报用户待拍板**：A5 回收站列表副标题（现状「大小 · 类型」vs 清单页「路径尾 · 大小 · 时间」，可补 `deletedAt`）；A6 深色下白底切换图标是否改深色底。
- **剩余挂账**：r297 系统相册页整条多选链 + 列表切换；r298 `LqColor` 全页 token 化；真机 263–267 补装 + 目视（B1/B3/B6）。

> **更早的逐轮细节（r295a → r222 及更早，69 个轮次块）已整段搬到 `docs/HANDOFF-存档-2026-11-09.md`「B. §13 旧轮次细节」**。本节只留最近 8 轮（r296–r303）；引用旧轮次的具体数字前先按 §10 第 16 条重量。

## 附：常用检索

```bash
rg -n "fontSize = " app/src/main/java --no-heading | wc -l        # 应为 0（除 FontSizes.kt），有残留会被 FontSizeTokenTest 判红
rg -rn "SwipeableViewerOverlay\(" app/src/main/java --no-heading   # 查看器全部调用点
rg -rn "MediaViewerOverlay" app/src/main/java --no-heading         # 应为空（已删除）
rg -rn "PullRefreshGrid\(" app/src/main/java --no-heading          # 下拉刷新全部挂载点（应覆盖图库/相册/四清单）
rg -n "RecycleVisibility" app/src/main/java --no-heading           # 回收站过滤全部调用点（列表都要过它）
rg -n "SettingsItem|SettingsGroup|CustomBottomSheet" app/src/main/java/com/liangqing/photos/ui --no-heading
```

**几条现在就能跑的不变量探针**（r265 口径）：
```bash
rg -n "Color\(0xFF8E8E93\)" app/src/main/java   # 现测 5 处 = 3 处 iOS18TextSecondary（#81，背景也写死白）+ 2 处 isDarkTheme 分支（SettingsScreen:203 / TutorialScreen:107，深色 5.22:1 过 AA 但不是 token 的 7.85）
rg -n "LqColor.secondaryText\(\)" app/src/main/java --no-heading | wc -l   # 浅色侧次要文字的单一出处；改动前先读 §10 第 13 条（同名局部变量会让批量替换改错 22 处）
rg -n "RoundedCornerShape\(2[0-9]\.dp\)" app/src/main/java            # 圆角应走 LqRadius；命中就核对是不是该收进 token
rg -n "colorScheme\.primary" app/src/main/java/com/tabula/v3/ui/screens/RecycleBinScreen.kt   # 生效态图标应走 LqColor.AccentBlue（r260）
rg -n "last_success|last_failed|last_reason" app/src/main              # 应为空：r265 已改成 computed/failed/reason
```

**历史与逐轮记录在哪**：本轮细节 §13；每轮完整记录 `docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`（spec 1–303）；
逐笔改动 `git log`；**历史已搬出本文**：`docs/HANDOFF-存档-2026-11-07.md`（r262 及更早 + r271–r292 文首动态）、`docs/HANDOFF-存档-2026-11-09.md`（r303 交接整理搬出的 §4 旧出货条目 / §13 旧轮次细节 / 旧 §0.1 / 旧文首动态 / 旧验收行）—— 两份都**只当历史，别当事实源**。
