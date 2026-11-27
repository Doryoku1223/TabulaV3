# i18n 剩余段分级清单（r904 出货态快照）

> 用途：i18n 从「一页一 lane 机械替换」进入**结构改造段**之后的施工图。
> 谁接手剩余 403 处，按这张表派活即可，不用再重新盘一遍。
>
> 快照：`HEAD = 91198ad3`（r904 / 720 / 0.62.32-liangqing），`python tools/lq_i18n_baseline.py` = **403 处 / 58 文件**。
> 数字是快照，动手前重量一次。**本文件写于并行任务改代码期间**，因此不含任何在途改动；
> 在途的 `strings_plurals.xml`（25 组）、`strings_nas_security.xml` 落地后需要重量。

## 0. 一句话结论

403 处里**只有约 24 处是「纯 UI 文案、直接换资源就行」**。其余 379 处是：
不该迁的字典/日志/开发者断言（225）、要动结构的（129）、文字即逻辑的（6）、该用 locale 格式器的日期数字（19）。
**继续按文件派 lane 会翻车**：剩下的活一半是产品决定，一半是重构。

| 分级 | 含义 | 处数 | 文件数 |
|---|---|---|---|
| A | 非界面文案，**不该迁** | 225 | 17 |
| B | 文字即逻辑，**必须先重构判据** | 6 | 2 |
| C | 想迁**必须先改结构**（无 Context / 非 Composable / 返回 `List<String>` / 复数） | 129 | 25 |
| D | 日期/数字格式，**不该进资源**，要用 locale 格式器 | 19 | 7 |
| E | 纯 UI 文案，**可直接迁** | 24 | 9 |
| | **合计** | **403** | **58** |

> 文件数按 17+2+25+7+9=60 计、去重后 58：`CollectionPages.kt` 按处数拆进三个桶（B 2 / C 3 / E 5），
> 它是唯一一个「同一文件里三类性质并存」的，派活时别整文件派给一个人。

## 1. A 类：不该迁（225 处 / 17 文件）

| 文件 | 处 | 为什么不迁 |
|---|---|---|
| `SettingsRowEnv.kt` | 117 | **全部是搜索别名**：`SettingsRowSpec(title, listOf("深色","浅色",…))` 的第二个参数 + `matching(query, "外观与显示")` 的分组别名。**不是界面文案**，界面上一个中文字都没有（`title` 早已是 `getString`）。要改的不是翻译，是「英文环境补不补英文别名」这个产品决定 |
| `VisionQueryMap.kt` | 61 | 中文搜索词 → ML Kit **英文标签**的展开表（`"海" to listOf("sea","ocean")`）。这是查询**输入侧**的词典，翻了就废；英文用户输入英文本来就直查 |
| `WidgetGuideBottomSheet.kt` | 14 | 14 条全是 `Log.d` |
| `AppPreferences.kt` | 5 | 5 条 `Log`（读取失败回默认） |
| `CrashLog.kt` | 4 | 诊断信息（随崩溃日志导出给开发者看） |
| `MediaClassification.kt` | 3 | 路径提示词（`screenshot/`、`截屏`、`全景`），判据 |
| `MediaFeatureScanner.kt` | 2 | 同上（`屏幕录制`、`录屏`） |
| `NasPreferences.kt` | 2 | **NAS 默认目录名**（`网盘备份/手机/…`）。这是要真去 NAS 上找的路径，翻译 = 换一个不存在的目录 |
| `NasScanner.kt` | 2 | 单目录超时 / 缺 `getcontentlength` 的诊断串 |
| `VisionIndexer.kt` / `OcrIndexer.kt` | 3+3 | `Log` |
| `RecycleBinManager.kt` / `PreloadingManager.kt` / `PlaceIndexBuilder.kt` | 2+2+2 | `Log` |
| `MotionPhotoPlayer.kt` / `RecycleClearSummary.kt` / `StatisticsScreen.kt` | 1+1+1 | 开发者断言（`require`/`check` 的 impossible state），用户看不到 |

> 口径提醒：A 类**计入基线但永远不会清零**。终态是「基线不归零、文档写明原因」，不要为了把数字做漂亮去迁它们。

## 2. B 类：文字即逻辑（6 处 / 2 文件）——唯一有「静默错」风险的一类

| 文件 | 处 | 判据 |
|---|---|---|
| `NasReceiptPolicy.kt` | 4 | `startsWith("已撤销")` / `startsWith("已添加到")` / `contains("已移入回收站")` / `contains("移入隔离区")`，决定回执胶囊停留 6s / 3s / 4s |
| `CollectionPages.kt` | 2 | 产生 `"已撤销，文件已放回原位。"` 的那两处 |

**做法（别在批量迁移里顺手做）**：回执在**产生处**就带上 `NasReceiptKind` 枚举（8 个产生点），`NasReceiptPolicy` 改成吃枚举、只留 `fromLegacyText` 兜底；
然后文案才允许进资源。先迁移文案 = 英文环境撤销窗口集体退化成默认值，**且没有任何测试会红**。

## 3. C 类：得先改结构（129 处 / 22 文件）

分三种病因，迁法不同：

### C-1 非 Composable、手上没有 Context（占比最大）
`SystemTrashCheck 20`、`CleanupScope 5`、`SyncPreview 7`、`AlbumManager 9`、`FileOperationManager 6`、
`NasStaleEntries 5`、`NasSyncViewModel 4`、`LocalIndexRunner 3`、`NasConnectionBannerPolicy 2`、
`NasConnectivityProbe 2`、`QuarantineRepository 2`、`WebDavNasClient 2`、`SyncExecutor 2`、`SyncPlan 2`、
`MultiStatusParser 1`、`ExecutionCheckpoint 1`、`TrashDeleteFeedback 1`、`QuarantineViewModel 1`、`CardPlaceResolver 34`

**迁法**：返回 `@StringRes Int` + 参数，由 UI 层 `stringResource` / `getString` 解析。
`CardPlaceResolver` 的 34 条是「为什么没有地点」的整段解释（含 `$lastFailure`、`${candidates.size}` 插值），
它同时是**诊断面板正文**，不是 Toast —— 建议连同文案结构一起设计，别逐条硬换。

⚠️ 两个特例别漏：
- `MainActivity.kt` 2 处 `viaLabel`（`移入系统最近删除` / `直接删除`）会拼进 `SystemTrashCheck` 的那段文本，
  **必须和它同批迁**，否则会得到中英混排的一句话。
- `NasSyncViewModel` 的 `已把 NAS 那份移入隔离区，可在隔离区里还原。` 有 3 个产生点，同一个键复用。

### C-2 枚举 / 返回字符串列表
`CleanupScope.labelOf(preset): String`（5）、`AlbumCountLabel`（6，返回 `"$photos 张照片"` 这种拼接）、
`CollectionScreen` 的 `badgeLabels(): List<String>`（`录屏`）、`DuplicateInventory`（3，摘要句）

**迁法**：枚举持 `@StringRes Int`（`I18N-PLAN.md` §8 方案 A）；返回列表的改成返回 `List<Int>`。
`AlbumCountLabel` 别只换资源：中文「3 张照片」和英文「3 photos」不是同一个拼接结构，**要顺带吃 `<plurals>`**（见 §5.1）。

### C-3 导出物 / 有测试钉死
`CleanupLedgerCsv.HEADER`（4：日期/张数/字节/可读大小）—— 账本 CSV 的表头，旁边还有 UTF-8 BOM 与
「行分隔固定 `\r\n`」的约定，`app/src/test` 里有断言钉着表头字面量。
**迁表头 = 同时改测试**（`app/src/test` 是串行资源，不能在并行 lane 里动），且要决定「导出文件跟语言走还是固定中文」。

## 4. D 类：日期/数字格式（19 处 / 7 文件）——别翻译，换格式器

| 文件 | 处 | 现状 |
|---|---|---|
| `GalleryGrouping.kt` | 8 | `%d年%d月`、`%d年`、`未知时间`、`未知地点`、`（无路径）` |
| `MonthTimelinePolicy.kt` / `TimePeriod.kt` / `CollectionViewInfo.kt` | 2+1+2 | `${year}年${month}月` 拼接 |
| `LqDateFormat.kt` | 2 | `yyyy年M月d日` 模式串 |
| `NasSyncNote.kt` | 2 | `上次扫描 $hm` |
| `NasSchedulePolicy.kt` | 2 | `全天`、`每 $hours 小时` |

**迁法**：`android.text.format.DateFormat.getBestDateTimePattern(locale, "yM")` / `NumberFormat`，
而不是把 `%d年%d月` 翻成 `%d year %d month`（日文/英文语序都不同，第三种语言会立刻崩）。
「未知时间 / 未知地点 / 全天 / 每 N 小时」这 4 条是真文案，进资源。

## 5. E 类：可直接迁（24 处 / 9 文件）

`ViewerSwipeHints 6`（松手移入回收站/归类/隔离区/忽略/待删/下滑还原）、`SyncProgressText 5`、
`NotificationPermissionPolicy 2`（已开启/未开启）、`DeckBulkGate 2`、`CollectionPages 5`
（撤销×2、扫描与预览、失效条目核对、根目录）、`CollectionDerived 1`、`StorageStatsManager 1`（未知）、
`PhotoSearchRanking 1`（其他）、`RecycleGrouping 1`（未分类）。

这批是本段唯一「派 lane 就能出活」的部分，但只剩 24 处，**收益远低于一次门禁的成本**，建议并到相邻批次里顺手做。

## 6. 出货态资源体检（`tools/lq_i18n_audit.py`，新增）

```bash
python tools/lq_i18n_audit.py                 # 扫工作区（并行任务改到一半时数字不可信）
git archive HEAD app/src/main | tar -x -C /tmp/head   # 需要看出货态时先导快照
python tools/lq_i18n_audit.py --src /tmp/head/app/src/main
```

HEAD 实测（39 对资源、1574 键）：

| 项 | 结果 | 结论 |
|---|---|---|
| 键集合成对 | 39/39，差集 0 | 健康 |
| 占位符一致 | 0 条不一致 | 健康 |
| 英文侧残留中文 | 1 条（`support_credits_names` 里的人名 `@柴郡`） | 正常，不改 |
| 中英完全同值 | 9 条（`1 – 10 MB`、`A→Z`、`ISO`、`NAS`、`RAW`、两条 `%1$s · %2$s`、人名） | 正常，不改 |
| 死键 | **5 条**：`shortcut_widget_short`、`shortcut_widget_long`、`common_confirm`、`common_done`、`common_search`（`widget_name` / `widget_description` 由 `res/xml` 引用，不算死） | 可清，但要同步 `values-en` |
| 窄控件溢出风险 | 仅 3 条（`settings_row_reset_button`、`settings_row_quick_action`、`tag_mgmt_reset_action`，都是设置行标题，非 `maxLines=1`） | 顶栏/标签/胶囊**没有**溢出风险 |
| 复数候选 | 167 条（英文 `%d` + 复数名词） | lint `PluralsCandidate` 同源，在途 `strings_plurals.xml` 正在收 |

**新发现的两条口径问题（写进判据，别重复误判）**：
1. 死键普查**必须用词边界**：`common_confirm` 会被 `deck_gallery_common_confirm` 这个**同值键**的子串骗过
   （手工 `grep common_confirm` 就漏了）。工具已改成 `R\.string\.<key>(?![\w])`。
   顺带记一笔：公共池的 `common_confirm`(确定) 与 `deck_gallery_common_confirm`(确定) 同值并存，
   是迁移期留下的重复，合并要单独一轮（清死键时别顺手把 `deck_gallery_` 那条删了，它才是活的）。
2. `matching(query, "外观与显示")` 的分组别名是**中文写死**，而分组标题已经本地化 ⇒
   英文环境**按分组名搜索整组**必然失效（比 `I18N-PLAN.md` §5.1 记的「同义词搜不到」更硬）。
   修法与行别名同批：`SettingsRowSpec` 之外再挂一份 `sectionKeys` 的英文别名。

## 7. 并行协作边界（本轮实测）

- 本轮并行任务在动：`NasDeckScreen`、`NasSyncScreen`、`AlbumTagManagementScreen`、`TopLargeFilesScreen`、
  `res/values{,-en}/strings_{collection_shell,display_settings,dup_list,gallery,grouping,i18n_tail,month_picker,nas_dup,ocr_index,search,settings_env,statistics,tag_mgmt,ui_tail}.xml`、
  新增 `strings_plurals.xml` / `strings_nas_security.xml`、`colors.xml`、`themes.xml`。
- 结论：**E 类和 D 类的源文件本轮都是空闲的**（`ViewerSwipeHints` / `GalleryGrouping` / `LqDateFormat` 没人动），
  适合排下一批；**不要碰上面那些 strings_*.xml**，也别在 `values/strings.xml` 里加键。
- 本文件与 `tools/lq_i18n_audit.py` 是本轮唯一新增物，未提交（并行任务在写代码，按约定不抢 commit）。

## 8. 建议顺序

1. **D 类（19 处）**：纯格式、文件全空闲、零产品决定，做完 `GalleryGrouping` 的中英日期都正确。风险低、收益明确。
2. **E 类（24 处）**：顺手，和 D 类一批。
3. **C-2 复数那一小块**：等 `strings_plurals.xml` 落地后接手 `AlbumCountLabel`，避免和调用点撞车。
4. **B 类单独一轮**：`NasReceiptKind` 重构，8 个产生点 + 策略函数，别混在文案批里。
5. **A 类只等拍板**：英文品牌名、英文搜索别名要不要补 —— 这两条不定，A 类的 225 处就一直留着。
