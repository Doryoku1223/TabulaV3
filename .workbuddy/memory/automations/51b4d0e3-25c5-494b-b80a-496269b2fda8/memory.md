# 两清自动轮 · 执行记录

## r889 · 2026-11-26 22:53–23:22 · 出货 705 / 0.62.17
- 派单来源：`docs/DISPATCH-2026-11-26.md`。三路并行，白名单零重合：A=`CollectionPages.kt`（P1-4 副标题）、
  B=新建 `I18nResourceParityTest`（P1-3a）、C=`StatisticsScreen.kt`+`MainActivity.kt`（P1-1 大文件入口）。
- 三条全部完成并入库（commit e86e00d7）。门禁：1571 / 0 / 8，detekt 0，lint 0 Error，dex 最高 207 PASS。
- **两条文档纠错**（已回写 TODO/HANDOFF）：① P1-1 根因在中间层 `StorageOpportunityCard` 未透传，不是调用点少传；
  ② P1-4 真实症状是"多路径时时间戳被处数顶掉"，旧记的"单路径多空段"是误判。
- **遗留未验**：P1-1 的统计页那一行没目视确认 —— 模拟器 AVD `tdashcam_phone` 被另一项目占用（前台被
  `com.tdashcam.studio` 抢走、adb 反复 offline）。下轮开头先装 705 验这一步。
- 新增「待拍板」小节 3 条（顶栏 40dp、手机页多目录空段、大文件入口是否只留统计页）。

## r890 · 2026-11-26 23:30–23:56 · 出货 706 / 0.62.18
- 两路并行：D=P1-2 snooze 落盘（`SnoozeStore` + `MainActivity` 三处接线 + 6 条纯 JVM 测试）；
  E=P1-3b TopBar 四条 contentDescription 进 `strings_a11y.xml`（中英各一）。
- **连带坑**：迁走中文字面量后 `I18nBaselineTest` 会因基线虚高红 ⇒ 必须跑
  `python tools/lq_i18n_baseline.py --write --file <路径>` 调小该行（本轮 6→2，全仓 1809→1805）。
- 门禁 1578 / 0 / 8，detekt 0，lint 0 Error，dex 最高 208 PASS。
- 备机实机确认（PIN 解锁后可正常操作）：牌堆首页顶栏四图标位置/文案与改前一致，中文环境零变化。
- P1-2 仍未目视（造不出"有待清理原图"状态）；残余风险=媒体索引部分就绪时 alive 判据可能误删记录。
- 调度器限制已入档：最小间隔 1 小时，`nextRunAt ≈ 配置更新时刻 + 1h`，双任务 30 分钟错开不可行。

## r892 · 2026-11-27 00:31–00:58 · 出货 708 / 0.62.20
- 四路并行（白名单零重合）：A=`TutorialScreen` i18n、B=`PersonalizationScreen` i18n、
  C=`DeckGalleryGrid` 回顶、D=`StatisticsScreen` i18n；协调者自己做 P0-2（build.gradle.kts + proguard）。
- **P0-2 首次 release 构建成功**：signingConfig 复用 debug keystore + 删 Compose/Coil 宽 keep。
  137 MB/19 dex → 57.8 MB/单 dex 7.7 MB。**未真机冒烟、出货口径未换**；`splits{abi}` 会给 debug 产物改名，故意没做。
- P1-6 前半（图库回顶）备机 320dp 实测通过，且用同组截图证明 707↔708 顶栏逐像素零差异。
- i18n 1781→1629 处 / 130→129 文件。门禁 1578/0/8，detekt 0，lint 0 Error（warning 77→86，已记 TODO P2）。
- 坑：`lq_i18n_baseline.py --file` 路径要带 `com/` 前缀，写错不报错也不生效。
- 下轮首件事：release APK 装备机跑冒烟 8 条（拍牌/图集/回收站/NAS/搜索/统计/导出/主题），过了才谈换出货口径。

## r893 · 2026-11-27 02:00–02:23 · 出货 709 / 0.62.21
- 三路并行 i18n（白名单零重合，各自新建 strings_xxx.xml 中英成对）：A=`NasSyncScreen` 191→12、
  B=`SettingsRowEnv` 155→117、C=`NasDuplicateGroupsScreen` 75→0。全仓 1629→1337 处 / 129→127 文件。
- 协调者做 P0-2 **release 真机冒烟 8 条全通**（备机 320dp）：拍牌/图集/回收站/NAS 独有/搜索/统计/导出 CSV（真弹 SAF 框）/主题。
  P1-1 大文件行+进页在 release 下也闭环。debug 709 原地覆盖 release 708 ⇒ 签名一致，换口径不丢数据。**口径仍未换，进待拍板 #4**。
- **连锁必做**：迁完文案后 3 个静态护栏会红（`NasDeckAlignmentTest`×3、`BatchProgressReminderTest`×1），
  改法=断言换成资源键或读新建资源文件，语义不动；`i18n-baseline.txt` 逐文件用 `--write --file` 重新落数（0 处会删行）。
- 坑：release 包**不能 `run-as`**（查 prefs 只能看 UI）；设备时钟比宿主快 ~1 分钟，别按截图推算耗时；
  备机连按两次返回会退到三星天气（设置页返回一次即回图库，搜索页要两次）。
- 剩余 i18n 的「迁不动」分三类已记 TODO：搜索别名（产品口径，待拍板 #5）、非 Composable 的 Toast/说明文字、静态护栏字面量断言。

## r894 · 2026-11-27 03:25–03:57 · 出货 710 / 0.62.22
- 两批五路并行，全部 P1-8 i18n（白名单零重合）：第一批 AboutScreen / DuplicateListScreen / OcrIndex+DisplaySettings+ThemeModeSheet；
  第二批 Support+PrivacyPolicy / Disclaimer。七页归零（Dup 剩 2 处 `"本机"` 兼判据，故意不迁）。
- 全仓 1337→1116 处 / 127→120 文件；6 个中英成对资源文件共 202 键，零死键（全仓 `R.string.` 反查）。
- 门禁 1578/0/8、detekt 0、lint 0 Error（155 Warning，`PluralsCandidate` 7→106 记 TODO P2）。dex 最高 207 PASS。
- 备机 S10e/320dp：「关于」「显示设置」两页装包前后逐像素 bbox `None` ⇒ 零视觉变化。未验英文环境与 720dp。
- 门禁首跑红 21 条：`PrivacyPolicyScreen` 漏 `import com.tabula.v3.R`（agent 通病，派活模板应加一条自查）。
- **方法论**：判"是否新增文案"必须先用 python 解码 `\uXXXX` 再比；资源保连续空格的外层引号会被 aapt 剥掉，校验脚本要 `t[1:-1]`。

## r895 · 2026-11-27 04:59–05:31 · 出货 711 / 0.62.23
- 四路并行 i18n（白名单零重合）：`AlbumTagManagementScreen` 29→0 / `DeckGalleryGrid` 21→0 /
  `MonthDrilldownPicker` 17→0 / `CategorizedAlbumsView` 22→0。全仓 1116→1027 处 / 120→116 文件，
  4 个中英成对资源文件 81 键、零死键。commit `2eb80124`（+ 文档 `32cc3fa1` / `241b5bac`）。
- 门禁：1578 / 0 / 8、detekt 0、lint 0 Error（171 Warning，`PluralsCandidate` 106→123）、assembleDebug 成功。
- **本轮唯一真红（首跑 1 条）**：`GalleryGridUnifiedTest` 的 `bounds("NAS 清单")` —— Robolectric `@Config` 无 locale
  ⇒ 默认 en，资源解析成 `NAS Lists`。改法 `ApplicationProvider...getString(R.string.x)` 取当前 locale 值当锚点，
  判据不变。**下一轮凡是"把文案迁进资源"的派活，都要在模板里预告这条**。
- 备机 320dp：图库页与「图集标签管理」页逐条文案与改前一致（含 `7 天` 占位符、`\n` 换行位置）。未做逐像素；
  月份选择器未目视（要绕「整理范围→时间→月份」多步）。
- 派活可迁移性已核：Composable 才能直接派（`TagOrganizeScreen 14`/`OnboardingScreen 14`/`ReminderSettingsScreen 12`/
  `SettingsScreen 12`/`VibrationSoundScreen 11`）；`NasIsolationFeedback`/`SystemTrashCheck`/`DeckMedia`/`GalleryGrouping`/
  `CardPlaceResolver`/`MediaInfo`/`NasScanReport`/`CrashLog` 都是非 Composable，属结构改造。
- 时间实耗 32 分钟；门禁两跑（首红 + 复跑 1m43s）+ assemble 1m22s，比预估快。

## r896 · 2026-11-27 06:32–06:55 · 出货 712 / 0.62.24
- 五路并行 i18n（白名单零重合）：`TagOrganizeScreen` 14→0 / `OnboardingScreen` 14→0 /
  `ReminderSettingsScreen` 12→0 / `VibrationSoundScreen` 11→0 / `SettingsScreen` 12→0。
  全仓 1027→964 处 / 116→111 文件，5 个中英成对资源文件 60 键、零死键。commit `f1159e9a`。
- 门禁：1578 / 0 / 8、detekt 0、lint 0 Error（173 Warning，`PluralsCandidate` 123→124）、assembleDebug 成功。
  编译首跑即绿（无 import 漏写）；本轮**没**出现 r895 那种 Robolectric 默认 en 的红（事先扫过测试里 43 条中文值，只命中路径/注释）。
- 备机 S10e/320dp：设置主页(顶)/标签收纳/振动与声音/提醒设置**四页 `ImageChops` bbox 全 `None`**，对照组非空。
- 顺带把 P2「底部动作栏只有图标可点」**证伪**（只点文字行 y=2148，比 clickable 下缘 2113 低 35px，照样弹「删除图片」）
  ⇒ `uiautomator` 把标签文本裁到容器边界是假象，不是缺陷。判"点没反应"必须先用截图确认无残留弹框。
- **下一轮必须换挡**：能直接派的 Composable 页已清空，剩下的都是非 Composable（67%）/enum 文案 / `MainActivity`，
  属结构改造；另 `SettingsRowEnv 117` 搜索别名等在「待拍板 #5」，别硬派。
