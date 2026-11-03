# 两清（LiangQing）交接文档

> 最后更新：2026-11-03 · 当前提交 r149 · 最新包 `两清-r149-下拉刷新零滞后-0.52.15.apk`
> 仓库根目录：`C:\Users\Xingcong\Documents\Qoder\2026-10-29\79e8bb2c`
> 分支：`master` · 版本：`versionCode = 142`，`versionName = "0.52.15-liangqing"`（**包内实测**，见第 3.1 节）
> 单测基线：**561 tests / 0 failures / 8 skipped** · 规格文档已追加到 **第 149 条**

---

## 0. 一句话说明

**两清**是一个纯个人使用、不商用的 Android 相册整理 App：在本机滑动整理照片/视频，
并把"删除"双向镜像到家里极空间 NAS（WebDAV），另有隔离区可逐项放回。

包名 `com.liangqing.photos`，代码基底来自 TabulaV3（保留 `com.tabula.v3` 包）。
Kotlin + Jetpack Compose + Room + Coil，`minSdk 31` / `targetSdk 36`。

**用户是唯一用户 + 唯一验收人**，不做产品化、不上架。他对视觉一致性要求极高，会逐页挑差异。

### 0.1 换手速览（新 agent 第一个 10 分钟）

**现在在哪**：r149 已出货（`versionCode 142 / 0.52.15-liangqing`），HEAD 干净、工作区干净，
单测 **561 / 0 failures / 8 skipped**，spec 到 **第 149 条**。真机**没连**，当前只有模拟器 `emulator-5554`。

**最该做的三件事（按顺序）**
1. 跑基线：`cmd //c ".\\gradlew.bat :app:testDebugUnitTest --rerun-tasks --console=plain"`，确认 561/0/8。
   ⚠️ 本工程 `--tests` 过滤抠不到类（要用全限定名），且任务 UP-TO-DATE 等于没跑。
2. 手机回来后按第 8 节「已实现但尚未真机验收」逐项过。**没有真机时别硬推**依赖
   `phoneOnly` / `sizeMismatch` 的功能 —— 模拟器是结构性熔断（499 张照片对 3 万 NAS 项，匹配率必然 < 0.8）。
3. 用户报障先取证再下结论：截图 + `uiautomator dump` 的 bounds + `aapt2` / `dexdump` / `sqlite3`，
   **没实测不要说「已修复」**（第 1 节第 4 条是硬约束）。

**三颗雷**
- 版本号可能和文件名不一致 → 只认 `aapt2 dump badging`（第 3.1 节：r131–r145 包内全是 0.51.8）。
- `DeckScreenKt.DeckScreen` 是巨型 Compose 函数，寄存器 **243**（ART 上限 255）：加参数前先读第 7.1 节，
  超了是**装完点图标闪退、logcat 无应用栈**。
- 图库页的下拉刷新指示器本来就看不见（`PullToRefreshBox` 从屏幕顶起算，被标题栏盖住），
  那里的"刷新有反应"靠瓦片位移（r148）；别当成新 bug 再去改。
  **r149 已把瓦片位移改成逐帧 1:1 照抄 M3 进度**（滞后实测 0px）—— 再动这块前先读 spec 149，
  别把第二层弹簧加回去；`holdUntilZero` 那个闩是为了刷新结束时不瞬移，删掉就会复现。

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
| **真机** | 小米 23127PN0CC（houji），**1200×2670**，**无线调试**，serial 形如 `adb-e152f205-LjxeRr (2)._adb-tls-connect._tcp`（会掉线，见下）；NAS 真连接可用 |
| Gradle | `cmd //c "gradlew.bat <task> --console=plain"`（Git Bash 下直接调 gradlew.bat 不可靠） |
| Node | 可用（解析 XML、跑临时脚本） |
| Python | **不可用**（WindowsApps 假壳），别用 |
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

# 全量单测（基线 561 / 0 failures / 8 skipped）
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

- 当前：`versionCode = 142`，`versionName = "0.52.15-liangqing"`（r146 起包内版本与文件名重新对上，见 3.1）
- ⚠️ **r131–r145 的包内部全是 `0.51.8 / versionCode 125`**（文件名与提交信息里的 0.51.9～0.52.11 从未写进构建文件）。
  想知道某个包真实是什么版本，用 `aapt2 dump badging`，别信文件名。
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
  + 版本号漂移纠正。**角标本身今天不会出现**：模拟器 `media_feature` 表 0 行、r30 记录真机同样 0 命中）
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
| `app/NasPreferences.kt` | SharedPreferences 封装：`nasSyncEnabled`、`quarantineCount`(-1=未知)、`autoScanIntervalMinutes`(0=每次/-1=仅手动/正数=分钟)、`lastScanAtMillis` |
| `app/NasSyncViewModel.kt` | NAS 状态机：开关、`scanAndPlan()`（不受限）、`autoScanIfNeeded()`（冷启动走节流）、`shouldAutoScan()` 纯函数、积压恢复、隔离区计数（失败 5s/15s 退避重试） |
| `app/SyncCoordinator.kt` / `SyncPreview.kt` | 扫描编排与计划预览 |
| `app/QuarantineViewModel.kt` | 隔离区浏览 + 放回 |
| `app/CrashLog.kt` | 崩溃记录与诊断导出（**不得含密码**） |
| `nas/` | `WebDavNasClient`、多状态解析、路径编码、`QuarantineRepository`、`NasScanner`（8 路并发 PROPFIND） |
| `sync/` | `SyncPlanner`（rebase / 积压 / 匹配率熔断）、`BacklogPlanner`、`SyncExecutor`、`DeletePipeline` |
| `phone/` | `PhoneMediaSource`（MediaStore 查询、视频净新增）、`PhoneScope` |
| `index/` | Room 特征缓存（实况/屏幕录制判定） |
| `cache/` | 积压结论 discardable 缓存（scope key = endpoint\|shareName\|photosPath，6h 过期）；`NasScanSnapshotCache`（B′ 目录快照，DB v2） |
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
| `ui/components/SwipeableViewerOverlay.kt` | **全 App 唯一查看器**：本地 `images` 或远端 `remoteItems`（`RemoteViewerEntry` 含 url/authHeader/facts/preview/localUri/aspectRatio）；翻页、页码、Genie 入场、双指缩放/双击 3x、信息胶囊+抽屉、`RemoteViewerPage`（三级加载、比例上报、视频鉴权播放）、`isViewerVideo()` |
| `ui/components/MediaInfoSheet.kt` | 信息胶囊 `MediaInfoPill`、抽屉 `MediaInfoSheet`、**视频播放面 `VideoPlayerSurface`**（自绘控制栏、8 秒看门狗、`onAspectRatio` 回调、`bottomInset`） |
| `ui/components/EmptyStateView.kt` | **全 App 统一空态**（图标圆底 + 标题 + 描述 + 可选动作） |
| `ui/components/PullRefreshGrid.kt` | **下拉刷新统一入口**：`PullRefreshGrid(refreshing, onRefresh, modifier, maxPullShift = 72.dp, content)` —— `modifier` 必须**原样透传**给 `PullToRefreshBox`，否则 `Modifier.weight(1f)` 被吃掉、兄弟节点（如底部批量动作栏）被挤出屏幕（r121 踩过）。r149 起内容是**逐帧 `snapTo` 照抄** M3 进度（实测滞后 0.0px），松手借 M3 自己的回落曲线，**不再叠第二层弹簧**；只有"触发刷新"那一下用一次性 spring(0.9) 收，并由 `holdUntilZero` 闩挡住"刷新结束时 fraction 仍被钉在 1"造成的瞬移。位移映射在 `PullShift.offsetPx()`，`PullShiftTest` 守边界。另有 `rememberRefreshAction(minVisibleMillis = 600, action)` 给刷新动画兜最短时长 |
| `ui/components/BatchActionItem.kt` | **全 App 统一批量动作项**：`BatchActionItem`（28dp 图标 + 12sp 文字纵排）、`BatchActionRow`（SpaceEvenly） |
| `ui/components/CategorizedAlbumsView.kt` | 图库页：`AppAlbumCard`(140dp)、`NasGalleryTile`(一行三个自适应)、`NasRowRemoteThumb`、`SectionHeader`、`OtherAlbumsCard` |
| `ui/components/AlbumCleanupScopePage.kt` | 整理范围页（时间/相册/类型 + NAS 段） |
| `ui/screens/AlbumViewScreen.kt` | 相册详情页：**`ImageGridItem` 是选中三件套的原版基准**（scale 0.85 spring MediumBouncy/StiffnessLow）；`sourceRect` 取 `boundsInRoot()` |
| `ui/screens/DeckScreen.kt` | 牌堆主页（3000+ 行，三套状态机混一起，拆分是建议项）；冷启动调 `autoScanIfNeeded()` |
| `ui/screens/SettingsScreen.kt` | 设置页；`SettingsItem` / `SettingsGroup` / `SettingsSwitchItem` / `Divider` / `CustomBottomSheet` / `OptionItem` 是所有设置页的共用构件 |
| `ui/screens/RecycleBinScreen.kt` | 回收站：空态 `EmptyStateView`、右上「清空」、排序/分组开关、自检行（含展开清单） |
| `ui/screens/RecycleGrouping.kt` | 回收站分组的**纯函数**：`cells(images, groupByAlbum, sortDescending): List<RecycleCell>`（`Tile`/`Header`），`UNGROUPED = "未分类"`；有 `RecycleGroupingTest` 守恒断言 |
| `MainActivity.kt` | 全部路由与屏幕装配；`performTrashDelete()` 按厂商分流，`performDeleteBatch(recordToRecycleBin)` 决定是否写 App 回收站，`commitTrashDelete()` 先分流"文件已不在"的旧条目 |
| `data/repository/RecycleBinManager.kt` | 回收站持久化，**Mutex 串行化全部写操作**（修过"恢复后又出现"竞态） |

### 5.4 规格文档（改需求的唯一依据）

- `docs/superpowers/specs/2026-10-29-liangqing-nas-mirror-delete-design.md`
  —— 按编号逐条追加，**当前到第 146 条**，新条目编号顺延。
- `docs/superpowers/specs/2026-10-30-history-drift-ux.md`

---

## 6. 功能现状（含"已实现但待真机验"的项，见第 8 节表格）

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
- **两层回收站（r114 起统一软删，r123 修好去向）**：删除 → App 回收站（文件仍在）→ 清空/单张删除
  统一为「**移入系统最近删除**」，系统再弹一次确认。**小米系走 `createDeleteRequest`**
  （文件进 `/sdcard/DCIM/.globalTrash/`，小米相册「最近删除」可见），其他厂商走 `createTrashRequest`。
  想真正释放空间要在系统相册的「最近删除」里再删一次。
- **下拉刷新（r118–r119，观感 r148）**：图库主页 + 所有相册页 + 四个 NAS 清单页全部可下拉，
  走 `PullRefreshGrid`；刷新会真正重查（相册重载 / NAS 重扫），动画至少 600ms 避免"闪一下"。
  r148 起**瓦片会跟着手指下滑、松手弹簧回弹**（此前 M3 只动指示器，图库页的指示器还被标题栏盖住，
  看起来像没反应）。**真机手感待复核**：弹过头/太黏就调 `dampingRatio` 或 `maxPullShift`。
- **系统相册页（r109）**：补了与相册详情页同一套筛选/排序栏，查看器翻页范围跟筛选结果走。
- **自动扫描节流**：冷启动默认 15 分钟间隔（可设每次都扫/15/30/仅手动）；
  手动刷新永远立即扫；扫描失败不记时刻故必重试。
- **隔离区**：只放回、可浏览、按类型/大小/时间筛选，计数失败自动退避重试。

---

## 7. 近期重大变更（r93–r148，取代 docs 里的旧 r74 详解）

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
| r149 | **下拉刷新去二次弹簧（用户二次反馈"还是不跟手"）**：r148 在 M3 的 `distanceFraction` 上又套了 `animateFloatAsState(spring 0.55)`，实测落后手指 **94.8px / 约 340ms** 才追上、松手来回摆；改成逐帧 `snapTo` 照抄 + 借 M3 自己的回落曲线，实测**滞后 0.0px、无震荡**。新增 `holdUntilZero` 闩防"刷新结束时瞬移到 72dp 再弹回"。**material3 1.3.1 的 `PullToRefreshState` 只有 `distanceFraction/isAnimating/animateTo*/snapTo`，没有原始手指距离** —— 想按真实手指位移做 rubber-band 得换 API 或自绘手势（见第 8 节方向 7） |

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
真机侧佐证：`adb logcat -b crash` 里会有 `VerifyError`，但**往往被系统吞掉**，别指望它。

**关键教训（务必读）**：用户说"选中图片后图片会缩小一点"时，我第一轮理解成"打开查看器后的尺寸"，
答非所问被批评。**收到反馈要逐字琢磨、列出候选解读、对照代码找到"原版有而现版无"的确切差异点再动手。**

---

## 8. 待办池与已知限制（每轮结束必须同步本节）

### 待办池

| # | 事项 | 说明 / 前置条件 |
|---|---|---|
| **A2** | 真机端到端验收（剩余部分） | 已验：NAS 瓦片/勾选动画/远端查看器/扫描节流/清空回收站→系统最近删除（r123）。**剩余：镜像删除完整流程需用户手动走一遍**（图库→相册→长按选→删→隔离区看→放回）。MIUI 上 UI 自动化不可靠，别硬刚 |
| **A3** | 积压清理与熔断恢复验收 | 需一次成功的真实扫描（模拟器 0 字节素材导致 0% 匹配率必然熔断）→ **在真机做** |
| **U5** | ~~字号 Typography token~~ | ✅ r107 已做（LqFont 八档，296 处替换，147 处漂移）。**待用户装机逐页复核**：整理范围页 / 查看器信息抽屉 / 设置页 / 批量动作栏。若某页观感不对，改法是调 `FontSizes.kt` 里那一档或该点换档，不要写回字面量（有 `FontSizeTokenTest` 拦着） |
| ~~B（ETag 增量扫描）~~ | ~~扫描器 ETag/If-Modified-Since~~ | ❌ **r107 实测判死**：极空间 PROPFIND 的 HTTP 响应头**没有 ETag / Last-Modified**，发不了条件请求 → 原方案零收益。详见 spec 102 |
| ~~B′~~ | ~~目录级 lastModified 剪枝~~ | ✅ **r108 已落地**（spec 104）：冷启动 322 次 PROPFIND → **1 次**（模拟器+真 NAS 实测「列 1 个目录，跳过 321 个未变」，四清单数量 30022/0/0/2126 与全量逐项一致）。手动刷新仍永远全量。**真机上待复验**：首轮建快照，第二轮才见效 |
| ~~建议 3~~ | ~~牌堆"跳过"手势~~ | ❌ **用户 2026-11-03 拍板：不搞**（左右滑已是处置，再加跳过会混淆语义）——永久关闭，不再列 |
| ~~N1~~ | ~~Planner 产出的 phoneOnly 项 uris 全空~~ | ✅ **r139 定案关闭**：真机两次采样 items=340/withUri=340，缓存 DB 直读 340 个 URI——数据健康；r136 的 items=0 是旧缓存一次性现象（新缓存自愈），r137 空 uris 防御保留 |
| ~~R1~~ | ~~回收站两层语义重做~~ | ✅ **r114 实现（spec 112），r123 补齐去向**：统一软删 + 所有列表按回收站过滤 + 相册计数扣减 + 去向在回收站当场选 + 恢复前查文件是否还在。**顺带修掉此前未记录的缺陷：没有任何地方按回收站过滤列表，所以牌堆滑删的照片重启后会复活。**「NAS 隔离区」去向按用户决定取消。剩余待真机验的细项见下表 |
| ~~R2~~ | ~~报障 ① 定论~~ | ✅ **已结案（r113 + r123）**：真机自检显示 MediaStore 里确有 10 项已回收 → **App 链路正常**，是小米相册没列全。r123 进一步查清：**小米相册「最近删除」读的是 `/sdcard/DCIM/.globalTrash/`**，而 `createTrashRequest` 只改名 `.trashed-` 不进该目录 —— 这才是"看不到"的根因，已在小米系改走 `createDeleteRequest`，真机证实可见（spec 121）。差 1 项的问题仍存疑（当前自检 21 项 / 相册可见 16 项），**不再追**，除非用户再提 |
| ~~建议 5~~ | ~~DeckScreen 拆分~~ | ✅ **大手术收官（r133-r145，用户拍板）**：DeckContent **253→158**、主函数 **253→243**（五轮：UI 子树 r133 + 四次参数打包 r141/r143/r144/r145）、DeckScreen.kt 3275→2755 行。dexdump 门禁继续。**真机最终回归待手机回来后补装 r148** |
| r127/r130 进展 | 已抽出 consolidateAlbums / orderForCleanupMode → DeckAlbumOrdering.kt（+7 单测）、LoadingState / EmptyState → DeckScreenStates.kt；DeckScreen **3275 → 3066 行**。**下一步**：DeckContent 本体寄存器手术（253→目标 <250），需真机回归，留待用户醒后专项 |
| ~~P1~~ | ~~「固定相册」是假按钮~~ | ✅ r117 已修：接上既有 `pinAlbum(name)`，并补 `pinnedRefreshKey` 让界面能刷新 | `MainActivity:1646` `onPinAlbum` 只有 `TODO` + 一句 Toast「固定相册: xxx」，点了什么都没发生。要么实现（AppPreferences 已有 `pinnedAlbumNames`，只是没写进去），要么把入口撤掉 |
| ~~P2~~ | ~~「重置排序」是假按钮~~ | ✅ r117 已修：新增 `AlbumManager.resetAlbumOrder()`（按名称升序重排 + 解除手动锁） | `MainActivity:1411` `onResetTagSorting` 只弹「排序已重置」，`albumManager.resetAlbumOrder()` 方法不存在（代码里自己注释了）。同上：实现或撤掉 |
| ~~P3~~ | ~~手机独有清单绕过 App 回收站~~ | ✅ **r124 彻底修复（spec 122）**：用户拍板与相册一致——删除改走 `performDeleteBatch` 软删链路（App 回收站 + createDeleteRequest），文案改回「移入回收站」，列表按回收站过滤。端到端待真机复验 | `PhoneOnlyCollectionScreen` → `PhoneDeletion` → 系统 trash（`NeedsUserConsent`），**不经 App 回收站**，与 r114「统一软删」不一致。语义上可辩护（"手机上多出来的"直接进系统回收站更省一步），但需要明确成文，否则下次又会当成 bug |
| **P4** | 相册页两个上下文菜单仍是 Material 默认 | `AlbumViewScreen:640`（更多）/`:1580`（设为封面）用的是 `DropdownMenu`，虽已手工深色化，但和 r116 统一的底部面板形态不同。它们是**上下文菜单不是筛选**，性质不同，暂未改 —— 若要彻底统一可一并换 |
| ~~建议 6~~ | ~~回收站按来源相册分组~~ | ✅ r110 已做（spec 106）：纯函数 `RecycleGrouping.cells()` + 顶栏分组开关，模拟器播种 4 条跨 2 相册实测标题横跨整行、组顺序随排序方向 |
| ~~建议 7~~ | ~~系统相册页补筛选栏~~ | ✅ r109 已实现（spec 105）：复用 `FilterChipMenu` + `CollectionFilters/Sorts` + `mediaFeatures`，查看器翻页范围改为筛选结果。**待真机验观感** —— 模拟器该 AVD 无系统相册分区，`onSystemBucketClick` 无入口 |

### 已实现但**尚未真机验收**的清单（接手后优先让用户过一遍）

| 轮次 | 待验点 | 怎么验 |
|---|---|---|
| r109 | 系统相册页的筛选/排序栏观感（模拟器进不去这一页） | 真机图库 → 系统相册 → 看顶部 chips 与底部面板 |
| r114 | 软删过滤 + 相册计数扣减 + 恢复 | 删一张 → 回相册看数量少 1 → 回收站恢复 → 数量回 1 |
| r118–r119 | 下拉刷新 7 处（图库主页 / 相册页 / 4 个 NAS 清单 / 隔离区） | 每页下拉一次，确认动画顺、内容真的重查 |
| r124 | 四清单选择顶栏（取消/已选 N 项/全选）+ 底栏只留图标动作 | 任一清单页长按勾选，与相册页对比 |
| r118/r124/r128 | 手机独有清单删除 | 选 1 项 → 「移入回收站」→ **无系统框**（纯记账软删）→ 项消失 + App 回收站多 1 条 + 文件仍在原目录；清空回收站后才进系统最近删除（小米相册可见，r123 链路） |
| r117 | P1 固定相册 / P2 重置排序 | 点一次，确认界面立刻变化且重启后保留 |
| r123 | 清空回收站 → 小米相册「最近删除」可见 | 已在真机端到端验过一次；用户再自己删一张复验 |
| r146 | 熔断期「手机独有」「大小不同」的文案 | ✅ **模拟器已目视验收**（MATCH_RATE_TOO_LOW 态）；真机上若也处于熔断，看同一处 |
| r146 | 四清单网格的 Live/录屏 角标 | **本环境无法验**：深扫 0 命中 + 模拟器手机独有被熔断扣住。真机上等手机独有里出现实况/录屏项时复验；用户若判为死代码可撤掉 |
| r147 | 回收站清空弹窗的分相册明细 | ✅ **模拟器已目视验收**（3 项 / 3 相册）。**尚未验的只有折叠分支**：相册数 >3 时最后一行「另有 X 个相册 · Y 项」只有单测覆盖（模拟器素材不够）。真机上回收站项数多，一打开就能看到 |
| r148 | 下拉刷新时瓦片跟手下滑 + 回弹（图库 / 相册 / 系统相册 / 四清单 / 隔离区） | 模拟器已验（拖动中 `新建图集` 799→988、松手回 799）。**手感部分被 r149 取代**，看下一行 |
| r149 | 下拉刷新零滞后（同一批 5 类页面） | 模拟器已量化：全程滞后 0.0px、无震荡、无残留位移。**真机手感待他判断** —— 若还嫌不跟手，下一个原因几乎必然是"上限"（见方向 7），不是弹簧 |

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
| ~~1~~ | ~~图库大网格接 mediaFeatures~~ | ✅ **r146 已做，但描述是错的**（spec 105 早就更正过：`featureLookup` 不用于画角标，图库页也没有照片大网格）。**真实缺口是四个清单页的网格不画角标** —— 已补 `CollectionEntry.badgeLabels()` + `BrowserItem.badges`。⚠️ **今天不会有可见效果**：深扫命中 0 条（模拟器 `media_feature` 表 0 行，r30 记录真机同样 0 命中），且模拟器手机独有被熔断扣住，渲染路径无法在本环境目视验证 | 已做 |
| 2 | **DeckScreen 剩余拆分** | 2786 行还剩 gallery 装配段（`AlbumsGridContent` ~470 行，寄存器 222 无压力）与卡池/推荐逻辑——纯可读性收益，无急迫性 | 中 |
| 3 | **MainActivity 拆分** | 2122 行：全部路由 + 软删/回收站/查看器回调。无寄存器压力 | 中 |
| 4 | ~~回收站清空弹窗分相册明细~~ | ✅ **r147 已做**（spec 147）：纯函数 `RecycleClearSummary.lines()` 最多 3 行（含折叠行「另有 X 个相册 · Y 项」），相册归类复用 `RecycleGrouping.albumOf`；项数守恒由 8 条单测守着。模拟器 3 项/3 相册目视验过 | 已做 |
| 5 | **NAS 备份状态提示** | App 内显示"上次备份/对齐时间"（数据已有：cacheSavedAtMillis）——需用户确认需求 | 小 |
| 6 | **2 万项列表性能** | 图库网格已 remember 缓存 BrowserItem；如用户报卡顿再 profiling，别提前优化 | 视反馈 |
| 7 | **下拉刷新过阈值后的"死区"**（r149 量出来的，未拍板） | 到触发阈值后 `frac` 从 1.0 涨到 1.88 —— **手指再多走约 70dp，内容一动不动钉在 72dp**。三个候选：① 超阈值后带阻力继续走（rubber-band，总位移封顶 ~100dp）；② 直接提高 `maxPullShift`；③ 降低 `positionalThreshold` 让上限早点到。⚠️ material3 1.3.1 拿不到原始手指距离，①③ 要换 API 或自绘手势，②最便宜 | 小～中 |

### 下一步路线（建议顺序）

1. **真机回归 r148**（最优先，且必须等手机在场）：装根目录最新包，按上面待验表逐项过 ——
   尤其手机独有软删全流程与牌堆全套手势（寄存器手术后行为确认）、r148 下拉刷新的手感
   （弹过头/太黏就调 `dampingRatio` 与 `maxPullShift`）、r147 回收站清空弹窗的分相册明细。
   **注意 r131–r145 的包内版本全是 0.51.8**，用户此前无法靠版本号分辨装的是哪个；r146 起恢复递增。
2. **P4 拍板**：相册页两处上下文菜单改不改底部面板（建议不改，见待办池）。
3. **A2/A3**：镜像删除完整流程 + 熔断恢复（用户手动/真机自然可达）。
4. ~~方向 1 / 方向 4 / 下拉刷新观感~~：r146（四清单网格角标，**是否算死代码等用户判断**）、
   r147（回收站清空分相册明细）、r148（下拉刷新跟手回弹）已做。
   剩下的小量级方向：**5 NAS 备份状态提示**（需用户先确认要不要）、**3 MainActivity 拆分**（纯可读性）、
   **2 DeckScreen 剩余拆分**（同上）；**6 性能** 等用户报卡顿再 profiling。
5. 遇"清空回收站/系统最近删除"类问题：**先读 r122/r123 条目**（小米厂商差异已定案），别重走弯路。
6. 遇"版本不对/分不清包"类问题：**先读第 3.1 节**，用 `aapt2 dump badging` 取证，别信文件名或提交信息。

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

### 9.2 真机（无线，serial 见第 2 节）

- 屏幕 1200×2670；截图是 810 宽缩放，**按截图坐标点必须乘 1200/810 ≈ 1.481**；
  能用 `uiautomator dump` 拿真实 bounds 就别目测。
- 真机**有真实 NAS 连**，远端链路、EXIF、信息胶囊都能实测 —— 远端相关改动优先在真机验。
- 真机数据现状（2026-11-02）：照片 2.85 万 / 57 相册，视频 601 / 17 相册；
  NAS 独有 1820、手机独有 410、大小不同 0、隔离区 2126。
- **绝不执行**忽略/隔离/删除等破坏性动作；勾选后记得取消。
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
9. **效率优先**：不为每件小事写交接文档（本次是他明确要求才写）；减少无谓的模型调用与 token。
10. **"刷新"必须是真的重查**，不是重绘；同理"修好了"必须有实测证据。
11. 每轮结束：**七件套**（见第 3 节末尾，含 3.1 的版本核对）。

---

## 11. 安全与隐私

- 仓库里**没有任何** NAS 凭据；凭据只在设备 SharedPreferences。
- WebDAV 必须用**未掩码账号名**（SMB 里显示的 `136XXXXXXXXX` 是掩码，填了会 404）；
  中文路径逐段 URL 编码；服务器支持 Range。
- 隔离区根路径可配置，默认 `临时备份/图片暂存/_liangqing_quarantine/<年>/<相册>/`。
- `CrashLog.diagnostics()` 导出诊断**必须**过滤密码字段。

---

## 12. 接手建议顺序

1. 读本文件全文（尤其第 1、3.1、7.1、8、10 节）。
2. 跑一次基线：`cmd //c ".\\gradlew.bat :app:testDebugUnitTest --rerun-tasks --console=plain"`，
   确认 **561 / 0 failures / 8 skipped**。
3. 看第 8 节：**「已实现但尚未真机验收」那张表**是当前最该推进的 —— 让用户按表逐项过一遍，
   收到问题再修。**A3（真机熔断验收）** 需要一次成功的真实扫描；大手术（DeckScreen 寄存器）已收官，
   主函数 243 / 余量 12，**每轮出货前跑一次 dexdump 体检**即可。
4. 装根目录最新包（r148）到真机，按第 9.2 快速过一遍主要页面，建立"当前长什么样"的基线认知。
   **先 `aapt2 dump badging` 确认包内版本**（r131–r145 的包内全是 0.51.8，见第 3.1 节）。
5. 动手前先 `git log --oneline -15` 看最近节奏；spec 搜编号确认需求原文。
   **交接文档里的"待办方向"要先核代码再动手** —— r146 就遇到一条描述错误、前提不成立的（见 spec 146）。
6. 严格遵守：Edit 改 Kotlin（不用 node replace）、**七件套**收尾、旧 APK 不删、
   真机不碰用户照片、NAS 密码不入仓库不入日志。

---

## 13. 交接时的即时状态（2026-11-03 · r149）

**本轮做了什么（证据级别）**
- ✅ **下拉刷新"还是不跟手"的二次反馈 → 根因是叠了两层动画**（用户报障，逐字拆成两个时刻让他选，他两个都选）：
  r148 在 M3 的 `distanceFraction`（本身已由 `Animatable` 逐帧跟手、松手自带曲线回落）之上，
  又套了一层 `animateFloatAsState(spring 0.55, StiffnessMedium)`。
  现在改成逐帧 `snapTo` 照抄，只有"触发刷新"那一下用一次性短弹簧收（damping 0.9）。
  · **同一段 2.5s 慢速下拉，改前改后各跑一次逐帧日志**（临时日志，验完已撤）：
    改后 `frac=0.010 → 1.882` 全程 `actual == target`，**滞后 0.0px**；
    改前 `frac=0.634` 时内容还在 `0.0`、`frac=1.184`（已到顶）时 `actual=94.2` → **落后 94.8px / 约 340ms**，
    松手后 `1.0 → 0.5 → 2.3 → -0.1 → -0.4 → 200.1` 来回摆 —— 正是他说的"太软/过冲"。
  · 残留位移：`新建图集` 静止 y=799 → 下拉并刷新结束后 y=799。
- ✅ **`holdUntilZero` 闩**：M3 刷新期间把进度钉在 1，刷完才放回落到 0。
  少了这一笔，"刷新结束"那一帧照抄进度会让瓦片**从顶上瞬移到 72dp 再弹回来**（实测日志确认闩生效）。
- ⚠️ **量出来但本轮没改**：过阈值后手指再多走约 70dp，内容一动不动 —— 这是 72dp **上限**造成的另一种"不跟手"，
  与弹簧无关。三个候选写进第 8 节方向 7，**等用户拍板**。本轮刻意不混改，是为了分清哪一下生效。
- ⚠️ **一次未复现的进程死亡**：05:08:44 `Killing …com.liangqing.photos (adj 0): user request after error`，
  但 crash 缓冲区、dropbox、App 内 `last-crash.txt`（仍是 11-02 12:11 的旧文件）**都没有新栈**；
  之后两次重跑同一路径（启动 → 点图库 → 下拉刷新）pid 稳定。**原因未查明，别当成已解决。**

**仓库状态**
- HEAD = r149 提交；工作区干净。单测 **561 / 0 / 8**（`PullShiftTest` 7 条全保留，签名未变）。spec 到 **149**。
- 根目录最新包 `两清-r149-下拉刷新零滞后-0.52.15.apk`（`aapt2` 实测包内 142 / 0.52.15-liangqing）。
- **真机仍未连上**（只有 `emulator-5554`）—— 路线第 1 项「真机回归」继续挂着。
- 模拟器已装 r149。**注意模拟器冷启动很慢**（本次 `Displayed … +10s852ms`），
  脚本化操作前等够时间，否则会点到桌面（本轮踩过：tap 落在 launcher 上）。
- dexdump 体检：`DeckScreen` 243（持平），本轮只动 `PullRefreshGrid.kt`。

**下一手的三个提醒**
1. **手感类反馈先拆"时刻"再动手**：他这次一句话里含两个时刻（拉的过程 / 松手回弹），摊开让他选，
   两个都中 → 一个根因。逐帧日志比截图可靠（screenrecord 静止段只有 5–6fps，量不到滞后）。
2. 模拟器上**凡是依赖 `phoneOnly`/`sizeMismatch` 的功能都无法目视验收**（结构性熔断：499 张照片对 3 万 NAS 项）。
3. 报"已修复"前先跑一次取证命令（`aapt2` / `dexdump` / `sqlite3` / 截图 / 逐帧日志）。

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
