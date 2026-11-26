# 自动化执行记录（两清推进 · 每小时一轮）

## 2026-11-26 00:26 → r852
- **并行会话判定**：树干净、`git log -1` 是 00:14 的 r851 台账提交（12 分钟前，落在 30 分钟红线内）。
  上一轮自动化记录里写明「下一轮（00:26）起点 = 搬 VibrationSoundScreen」⇒ 判为本任务串行链，继续。
  （沿用上轮结论：时间戳近不等于撞车，仍要看「上一轮是否点名了本轮起点」。）
- 任务来源：AUDIT §3.5 第 2 项 P1-02。**做了两块**（= 两件事）：
  `VibrationSoundScreen` → `VibrationSoundScreen.kt`、`DisplaySettingsScreen`(+`CardStyleOptionItem`) →
  `DisplaySettingsScreen.kt`；`SettingsScreen.kt` 2376→1862。
- 两个新坑（都写进 MEMORY.md 固定工序）：
  ① `CardStyleOptionItem` 被 `TagOrganizeScreen` 也调用 3 处 ⇒ 放宽 `internal` 并放进 `SettingsComponents.kt`。
  ② **护栏洞**：`LqResponsiveTest` 补白类按文件断言，二级页蹭主页过关 ⇒ 720dp 上一直只有 20dp 死边距；
     分开后被 `every screen file is classified` 逼着归类，两页改 `20.dp + wideSideGutter()` 并登记。
- 验证：模拟器 tdashcam_phone `wm density 240`（720dp），浅/深各一遍，`SectionHeader` 左缘 x=96px 与主页一致；
  真机第四次撞锁屏（deviceLocked=1 + secure=true），未用。
- 门禁 1517/0/8 + detekt 0 + lint 0E(30W) + dex 19/最高 207 PASS；出货 **668 / 0.61.80**，
  `两清-r852-设置页两块拆成独立文件-0.61.80.apk`（md5 `40092f7c5cff061a9d3a806268635860`）；commit `82cf3759`。
- 下一轮起点：可继续 P1-02 搬 `TagOrganizeScreen`（依赖已 internal），之后 §3.5 只剩
  P0-01 撤销刷新设备验证（需 mock NAS）/ P0-03 横版比例（需真实 NAS）/ P1-04 相似算法（高风险，先要样本集）。

## 2026-11-26 01:46 → r854
- **并行会话判定**：树干净、`git status` 空、`git diff --stat` 空；`git log -1` 是 00:45 的「补自动化执行记录」提交。
  上轮记录点名「下一轮起点 = 搬 TagOrganizeScreen」⇒ 判为本任务串行链，继续。（时间近 ≠ 撞车，看上一轮是否点名起点。）
- 任务来源：AUDIT §3.5 第 2 项 P1-02。**做了两块**：`TagOrganizeScreen` → `TagOrganizeScreen.kt`、
  `ReminderSettingsScreen`(+3 私有辅助件) → `ReminderSettingsScreen.kt`。`SettingsScreen.kt` 1862→1514。
- 本轮无新坑（依赖表这次干净，零新增 import）；两页按同一工序登记 `LqResponsiveTest` 补白类。
- **纠错一条**：r852 写的「二级页 SectionHeader 与设置主页一致」不准（主页走 contentHorizontal 24dp，
  720dp 实测 103px vs 二级页 97px，差 4dp）。保持 20dp 为最小风险取舍，差异已写进 HANDOFF/AUDIT。
- 验证：模拟器 tdashcam_phone `wm density 240`（720dp），浅/深各一遍，两页 SectionHeader 左缘 97px、无裁切；
  深色靠 `cmd uimode night yes`（App 主题是「跟随系统」，`lq_env.py theme DARK` 对模拟器没生效）。
- 门禁 1517/0/8 + detekt 0 + lint 0E(30W) + dex 19/最高 207 PASS；出货 **669 / 0.61.81**，
  `两清-r854-设置页标签收纳与提醒设置拆成独立文件-0.61.81.apk`（md5 `05d203b20c3a1354332838dcf72f75d9`）；commit `3f410912`。
- 下一轮起点：P1-02 设置页已拆完（只剩主页本体 + 私有 SettingsSearchField，不必再拆）。
  剩 P0-01 撤销刷新设备验证（需 mock NAS，**模拟器可做**，比真机锁屏更可行）→ P0-03 横版比例（真实 NAS）→
  P1-04 相似算法（高风险）。`CardStack.kt` 要走 P1-01 抽只读子树，不要按行号切。

## 2026-11-26 03:08 → r855
- **并行会话判定**：`git status` 空、`git diff --stat` 空；`git log -1` 是 02:08 的「补 r854 台账」提交（≈1 小时前，
  超出 30 分钟红线），上轮记录点名下一轮起点为 P0-01 ⇒ 判为本任务串行链，正常开工。
- 任务来源：AUDIT §3.5 第 3 项 **P0-01**（验证）+ **P2-05**（大字体）。两项都落在**验证/硬化**，不是新功能。
- P0-01：模拟器 + mock NAS 走完三段，拿到了 6 秒内「点撤销 → 条目回清单 + 磁盘文件回原目录」的 logcat 证据
  （r765 起一直没验成的就是这一步）。**关键方法学**：点撤销要一条设备端 shell 连环，多条 adb 调用必超窗口。
  另记：验证前必须先解熔断（备份范围只勾 Camera）。
- P2-05：411/320dp × font 1.3/2.0 × 三页全绿；唯一改动 `ScopeChip` 34dp 死高 → `heightIn(min)`，配一条新护栏。
- 门禁 1518/0/8 + detekt 0 + lint 0E(30W, filtered 356) + dex 19/最高 207 PASS；出货 **670 / 0.61.82**，
  `两清-r855-字体放大可读性胶囊高度下限-0.61.82.apk`（md5 `130cbbd13f970887f9d523426d0de16b`）；commit `1fa90f99`。
- 下一轮起点：§3.5 只剩 **P0-03**（NAS 牌堆横版比例，要真实 NAS + 用户在场）与 **P1-04**（相似算法，高风险）。
  可开工的新项：**P2-06 横屏/折叠屏**（开发项，AUDIT 已给方案：按 `BoxWithConstraints` 高度再设一档卡片最大宽度）、
  P1-01 dex 压数（不急，余量 48）。P2-05 未覆盖面：2.0 下相册详情/回收站/NAS 牌堆、深色仅 1.0。

## 2026-11-26 04:44 → r856
- **并行会话判定**：`git status` / `git diff --stat` 空；`git log -1` 是 03:42 的「补 r855 台账」（≈1 小时前，超 30 分钟红线），
  上轮记录点名下一轮起点为 P0-03/P2-06 ⇒ 判为本任务串行链，正常开工。
- 任务来源：P2-05 的「未覆盖面」+ 余量硬化（P0-03 要真实 NAS、P1-04 高风险、P2-06 属产品决定，均跳过）。
- 发现真 bug：`LqTopBar` 与相册详情顶栏死高 56dp，字体 2.0 下双行被裁（回收站副标题只剩 17px、相册详情 39px）。
  改 `.heightIn(min = 56.dp)`；新增 `TopBarLargeFontTest`，同步把钉死高的 `LqTopBarConsistencyTest` 改成钉下限。
- 深色 + 2.0 扫四页（牌堆/相册详情/回收站/设置主页）零截断；残留：相册详情副标题折两行。
- 门禁 1520/0/8 + detekt 0 + lint 0E(30W, filtered 356) + dex 19/最高 207 PASS；出货 **671 / 0.61.83**，
  `两清-r856-大字体下双行顶栏不再被裁-0.61.83.apk`（md5 `6b835545372dae8d5a987c08014e1733`）；commit `c9b1c13b`。
- 下一轮起点：§3.5 只剩 P0-03（真实 NAS + 用户在场）与 P1-04（高风险，需样本集）。**P2-06 横屏先问用户**
  （manifest 的 portrait 锁是故意的，解锁=产品决定）；P1-01 `NasDeckScreen` 207 压数（不急，余量 48）。

## 2026-11-26 06:10 → r857
- **并行会话判定**：`git status` / `git diff --stat` 空；`git log -1` 是 05:10 的「补 r856 台账」（≈1 小时前，超 30 分钟红线），
  上轮记录点名下一轮起点为 P0-03/P1-01 ⇒ 判为本任务串行链，正常开工。
- 任务来源：§3.5 只剩 P0-03（真实 NAS + 用户在场）与 P1-04（高风险）⇒ 改取 P1-02 剩余块 + 一条积压验证。
  **① P1-02 第六块**：`CardStack.kt` 3632→3454，卡片绘制层搬到 `components/DeckCardView.kt`
  （文件名必须与顶层声明同名，detekt Filename）；`SwipeableParams` private→internal。**dex 207 未变**（抽绘制不动寄存器）。
  **② P2-04 销账（模拟器）**：6 张全删 → 完成页「0 张照片 / 6 张删除 / 已移入回收站 133.32 KB」，与文件字节和逐字节相符。
- 方法学（已入 MEMORY.md）：纯搬移用「同状态两张 `screencap` + `ImageChops.difference(...).getbbox() is None`」证明逐像素零差异。
- 模拟器操作：截图是 1080×2400，**预览图看着只有一半大** ⇒ 点按坐标必须取 `uiautomator dump` 的 bounds（我按目视点歪三次）。
- 门禁 1520/0/8 + detekt 0 + lint 0E + dex 19/最高 207 PASS；出货 **672 / 0.61.84**，
  `两清-r857-牌堆卡片绘制抽成独立文件-0.61.84.apk`（md5 `16bbbde959b0c5152df9875395b45597`）；commit `5fb1845e`。
- 下一轮起点：仍只剩 P0-03（真实 NAS + 用户在场）/ P1-04（高风险，需样本集）。可开工：`NasDeckScreen` 207 压数
  （**必须同文件私有子树**，跨文件会打断 `NasDeckViewerHostingTest` 的「overlay 在卡片区之后」锚点）、
  `CollectionScreen` 188、`CardStack.kt` 下一个边界 = 抽屉动画 `DrawModeCardStack`（170）。

## 2026-11-26 06:33 → r858
- **并行会话判定**：`git status` / `git diff --stat` 空；`git log -1` = 我上一轮 06:31 的 r857 台账 ⇒ 串行链，正常开工。
- 任务来源：§3.5 只剩 P0-03（真实 NAS + 用户）/ P1-04（高风险）⇒ 取 P1-02 剩余块 + P1-01。
  **① P1-02 第七块**：`CardStack.kt` 3454→1710；`DrawModeParams`+`DrawModeCardStack` → `components/DrawModeParams.kt`。
  **② P1-01**：`NasDeckScreen` 抽空态/完成页 → 207→**204（只降 3）**，说明寄存器大头在状态与 viewer overlay。
- **两条门禁红（都已入 MEMORY.md）**：① detekt `MatchingDeclarationName` = 文件名须与**唯一的类**同名
  （`Filename` 是"与其中一个顶层声明同名"，两条规则不同）；② `NasDeckViewerHostingTest` 用
  `lastIndexOf("weight(1f)")` 定位，我在新组件注释里复述了该字面量 ⇒ 锚点被注释抢走。
- 设备：模拟器 411dp，`swipe_style` 走 `run-as dd` 写 prefs（`pm clear` 后该键不存在，要整条插入；
  `run-as sh -c 'cat >…'` 会 Permission denied，`dd` 可以）。
- 验证：摸牌三卡正常、发牌 6→5、收牌 5→6；逐像素前两卡一致、第三张预览卡差异经回装 r857 证明是数据态。
- 门禁 1520/0/8 + detekt 0 + lint 0E(32W)；dex 19/最高 204。
- 出货 **673 / 0.61.85** `两清-r858-抽屉动画独立成文件-0.61.85.apk`（md5 `4c2c71da096b30707a1b20ed6fb706db`），commit `fa7f9b59`。
- 下一轮起点：`SwipeableCardStackContent`（1430 行）再分 / `CollectionScreen` 188 压数（预期同样个位数）；P0-03、P1-04 仍缺条件。

## 2026-11-26 07:32 → r860（**只读轮，未出货**）
- **并行会话判定（触发红线）**：`git status` 非空 —— `ImageCard.kt` 在改（注释写「r859」）+ 新增 `CardMetadataOverflowTest.kt`，
  文件时间 07:24–07:26、`.shots/r859_*.png` 到 07:32 仍在生成、07:35 出现 `gate859.log` ⇒ 另一会话在做 r859 并占着模拟器与真机。
  按硬规则本轮**只读 + 补文档**：不改代码、不 commit、不出货、不碰设备。
- 产出两份勘察（新文件、零冲突）：`docs/SURVEY-CardStack-再分勘察.md`（结论：`SwipeableCardStackContent` 不能按手势/几何/动画切，
  43 个状态横跨两端，唯一真只读层只值 0–3 dex；并核实 `*Screen.kt` 分类护栏不覆盖它）、
  `docs/SURVEY-单行文本省略号普查.md`（70 处 `maxLines = 1` → 19 处缺 overflow → 6 处真问题，与 r859 同族可合并做）。
- 未验/未跑：门禁、dex、出货全部未跑（无代码改动）。下一轮若工作区干净，直接按第二份文档 A 组 6 处开活。

## 2026-11-26 07:04 → r859（**与 r860 只读轮并行**）
- **开工判定**：`git status` / `git diff --stat` 空，`git log -1` = 我上一轮 07:00 的 r858 ⇒ 判串行链开工。
  但 **07:34 起冒出具不是我创建的两份 `docs/SURVEY-*.md`** ⇒ 另一会话在 07:32 起做了「r860 只读轮」
  （它发现我在改 `ImageCard.kt`，主动只读、未 commit、未出货，只写勘察）。**本轮提交只含我自己的文件**，那两个未跟踪文件原样留给 r860。
- **① P2-02 flick 阈值统计（销账，无代码改动）**：20 次快速 flick（dx≈400px / v≈6600px/s）0 次漏飞；
  慢拖 200px@800ms（18.5% / 250px/s）5/5 回弹；慢速长拖 400px@1200ms 按距离换卡。
  ⚠️ 第一次 20 次全**向右**滑没反应 —— 牌堆向右 = 上一张、第一张静默回弹（不是漏飞）。已入 MEMORY。
- **② P2-05 320dp + 2.0 扫描 → 两个真 bug**：
  `ImageCard` 元数据两行 `maxLines = 1` 缺 `overflow`（默认 Clip）⇒ 硬裁「2026-09-01_13-31」；
  相册详情自写顶栏标题/计数行会换行 ⇒ 320dp+2.0 折成「Camer / a」。都改成单行 + Ellipsis（与 `LqTopBar`/`NasDeckCard` 同口径）。
  修后 320dp+2.0「Came…」+「11 张照…」、卡片「2026-09-01_03-4…」；411dp+1.0 完整无省略号（目视）。
- 新护栏 2 条：`CardMetadataOverflowTest`、`TopBarLargeFontTest.album detail top bar texts stay single line`。
  **又踩「锚点撞注释」**（护栏扫 `maxLines = 1`，我在注释里复述了它）⇒ 已按 MEMORY 的教训改注释措辞。
- 门禁 **1523/0/8** + detekt 0 + lint 0E(32W)；dex 19/最高 204；出货 **674 / 0.61.86**
  `两清-r859-卡片元数据与相册顶栏不再硬裁-0.61.86.apk`（md5 `dddfdc4e8d4d11f4cd5365391ca983c9`），commit `58c51ef7`。
- 下一轮起点：r860 的两份勘察可直接接手 —— 单行文本普查说全仓 70 处 `maxLines = 1` 里 19 处缺 overflow、
  **6 处是真问题**（与 r859 同族，纯加法可合并做）；`CardStack` 再分已判定「不能按手势/几何/动画切」。
  P0-03（真实 NAS + 用户在场）、P1-04（相似算法）仍缺条件。

## 2026-11-26 12:05 → r866（**第二轮只读，未出货**）
- **并行会话第三次撞车**：`git status` 脏（`build.gradle.kts` 升到 681/0.61.93、AUDIT 加「3.4 零引用清单」、HANDOFF 文首校准、
  新 `SourceAnchorSanityTest.kt`）；`git log -1` = 11:43 的 r865（23 分钟）；`gate867.log` 12:05 在跑 ⇒ 它在做 r867。
- **关键情况**：该会话已消费我 07:3x 的两份 SURVEY —— r860 把我的 A 组 6 处全做了（还补了回收站副行），r861 做了 CollectionScreen 179；
  但 r861 结尾仍说「SwipeableCardStackContent 按手势/几何/动画抽子树」，说明**没读**第一份勘察（结论是这条路不成立）。
  ⇒ 后续若再交接，应在 AUDIT §3.5 第 2 行直接写明「不可按手势/几何/动画切」，否则会被反复当下一刀。
- 本轮产出：`docs/DESIGN-P3-06-清理记录导出.md`（CSV 导出完整设计，含 6 条单测与三个坑）；
  核查结论：设置页 12 块拆分**未漏登记**宽屏分类护栏（30/30）。
- 未跑：门禁、dex、出货、设备（不争 Gradle 锁、不抢模拟器）。
- 下一轮建议：先查 `git status`；干净则按 DESIGN-P3-06 落地（新增纯函数+单测 → 接 UI → 门禁 → 出货）。
