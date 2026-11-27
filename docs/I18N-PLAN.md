# I18N 计划（r872 起）

> 目标：先做英文，结构上能直接扩第三种语言，不用返工。

## 0. 现状（务必先看这个数字）

- Kotlin 源码里含中文的**字符串字面量 2697 处，散在 211 个文件**（`tools/lq_i18n_baseline.py` 可复算）。
- 已完成：`app_name` / 桌面小组件 / 快捷方式（历史遗留） + **设置页 36 条**（r872：通用词 6 + 分组标题 6 + 行标题 24）。
- 所以：**现在把系统语言切成英文，只能看到设置页是英文，其余仍是中文**。这是预期行为，不是 bug。

## 1. 目录结构与命名

```
app/src/main/res/
├── values/strings.xml        ← 默认（中文）。所有键必须在这里有值，它是"唯一真源"
└── values-en/strings.xml     ← 英文。缺键逐条回退到中文，不会空白
```

命名规范（**按界面模块分前缀**，不要按类型分）：

| 前缀 | 用途 | 例 |
|---|---|---|
| `common_` | 跨页面复用的短词（返回/取消/确定/关闭/完成/搜索） | `common_cancel` |
| `settings_` | 设置页及其二级页 | `settings_row_theme` |
| `deck_` | 牌堆 | `deck_action_delete` |
| `gallery_` | 图库/相册页 | `gallery_empty_title` |
| `recycle_` | 回收站 | `recycle_bin_title` |
| `nas_` | NAS 同步相关 | `nas_sync_title` |
| `quarantine_` | 隔离区 | `quarantine_commit` |
| `viewer_` | 大图/视频查看器 | `viewer_close` |
| `stats_` | 统计/账本 | `stats_export_csv` |

带参数的用位置占位符，别拼字符串：

```xml
<string name="deck_remaining">还剩 %1$d 张</string>          <!-- 中文 -->
<string name="deck_remaining">%1$d left</string>            <!-- 英文 -->
```

## 2. 迁移一个文件的标准流程（三步，别跳）

1. **加字符串**：中文进 `values/strings.xml`，英文进 `values-en/strings.xml`（同一次改完，别留半拉）。
2. **改代码**：
   - `@Composable` 里用 `stringResource(R.string.xxx)`；
   - **非 composable**（如 `SettingsRowEnv.buildXxxRows(env, query)` 这类构建函数）用 `env.context.getString(R.string.xxx)` ——
     `stringResource` 在非 composable 上下文编译不过，这是 r872 迁移设置页时最常撞的一条。
3. **调小基线**：`python tools/lq_i18n_baseline.py --write --file <相对 app/src/main/java 的路径>`，
   然后跑 `I18nBaselineTest`。**不调基线，测试会红**（它要求"降了就要同步"）。

## 3. 护栏（防止边迁边加回来）

- `app/src/test/.../I18nBaselineTest.kt`：每个文件的中文字面量**不得超过** `docs/i18n-baseline.txt`；
  新增文件一旦含中文直接红。**已实测有效**：临时塞一句中文会立刻报「从 2 涨到 3」。
- `tools/lq_i18n_baseline.py`：不带参数 = 体检（列出新增/超标的文件）；`--write` = 重写基线。
- 口径：只统计字符串字面量里的 CJK；**注释不算**（注释该写中文就写）。

## 4. 分批计划（按"用户一眼看到的量"排序，不按文件大小）

| 批次 | 范围 | 约多少条 | 状态 |
|---|---|---|---|
| B0 | 结构 + 护栏 + 设置页样板 | 36 | ✅ r872 |
| B1 | 牌堆 + 查看器（App 的主界面） | ~250 | 待做 |
| B2 | 图库 / 相册 / 回收站 / 隔离区 | ~400 | 待做 |
| B3 | 设置页二级页（显示/振动/标签/提醒/NAS 同步） | ~500 | 待做 |
| B4 | 统计 / 教程 / 关于 / 更新 | ~300 | 待做 |
| B5 | 错峰长尾（Toast、错误提示、空态、无障碍描述） | ~1200 | 待做 |

每批做完都要：门禁全绿 + 切英文目视那一批的页面 + 基线同步。

## 5. 明确的取舍（别反复讨论）

1. **中文搜索关键词不译**。`SettingsRowSpec(title, keywords)` 的第二个参数是中文搜索词
   （"主题/深色/夜间"），英文用户搜不到它们 —— 这是已知限制。修法是给英文再挂一组英文关键词，
   但那要改 `SettingsRowSpec` 的结构，属 B1 之后的事，不在这轮做。
2. **日志不迁**。`Log.d("两清", ...)` 这类留在代码里（它们不进 strings.xml，只是被基线统计以保守计数）。
3. **品牌名待定**：英文侧 `app_name` 暂用 `Tabula`（代码内部名）。**正式上架前需要用户拍板**：
   是保留"两清"拼音、还是 Tabula、还是别的。
4. **不做 App 内语言切换**。跟随系统语言（Android 标准做法）。真要做"App 内切语言"，
   得引 `AppCompatDelegate.setApplicationLocales` + 一个设置项，属独立需求。

## 6. 第三种语言怎么加

只要照第 1 节建 `values-<locale>/strings.xml`，把 `values/strings.xml` 的键全抄过去翻译即可。
代码一行都不用改 —— 这是本轮把结构立起来的全部意义。

## 7. r876 实测补充（重要，会改变后续排期）

### 7.1 统计口径修过一次：注释污染

初版统计把**注释里的引号中文**也数成了字面量（例：`// 叠一条"每侧至少 16dp"`）。
修法：`tools/lq_i18n_baseline.py` 的 `strip_comments()` 先剥注释再统计，
`I18nBaselineTest.stripComments()` 是同一算法的 Kotlin 版（两边口径必须一致，否则测试误报"某文件已下降"）。

| | 文件数 | 中文字面量 |
|---|---|---|
| 修前（含注释污染） | 211 | 2696 |
| **修后（只数字符串）** | **137** | **2093** |

所以 74 个文件的"中文"其实全在注释里，不需要动。

### 7.2 有一个地方**不能直接翻译**：`NasDeckScreen.receiptKind()`

它靠**文案前缀**判断回执类型：

```kotlin
text.startsWith("已撤销")      -> "undone"
text.startsWith("已添加到")    -> "classified"
text.contains("移入隔离区")    -> "quarantined"
```

一旦文案进资源、英文版变成 `Undone` / `Added to`，这些判定全部失效 —— 撤销窗口时长（6s / 3s / 4s）
会集体退化成默认值，而且**没有任何测试会红**。

**正确顺序**：先把回执类型改成枚举（`ReceiptKind`）随消息一起传，`receiptKind()` 只做兜底；
再把文案迁走。在此之前，`NasDeckScreen` 的行（已撤销 / 已添加到 / 已移入回收站 / 移入隔离区）
**一律不迁**。

### 7.3 已完成与剩余的牌堆量

- 已完成：牌堆 Toast/提示 4 条（r875）、TalkBack 动作 6 条 + 位置播报（r876）、
  空态与提示 13 条（r876）。
- `DeckScreen` / `CardStack` 的**可见文案已基本清零**；`NasDeckScreen` 因 §7.2 暂缓。

## 8. 枚举里的文案怎么迁（r881 遇到的硬约束）

`CollectionScreen.kt` 里有这种写法：

```kotlin
enum class SizeBucket(val label: String) {
    ALL("不限"), SMALL("小于 1 MB"), MEDIUM("1 – 10 MB"), LARGE("大于 10 MB")
}
```

**不能**在枚举构造参数里调 `stringResource`（它要求 `@Composable`，且枚举是编译期常量）。
两条路，按场景选：

**A（推荐，改动小）**：让枚举持有资源 id，UI 处再解析。

```kotlin
enum class SizeBucket(@StringRes val labelRes: Int) {
    ALL(R.string.filter_size_all),
    SMALL(R.string.filter_size_lt1mb),
    MEDIUM(R.string.filter_size_1_10mb),
    LARGE(R.string.filter_size_gt10mb)
}
// 调用点
Text(stringResource(bucket.labelRes))
```

`R.string.xxx` 是 Int 常量，可以放进枚举 ✅。代价是所有调用点要把 `bucket.label` 改成
`stringResource(bucket.labelRes)`（或包一层 `@Composable fun SizeBucket.label()`）。

**B（改动大，收益低）**：把文案外移成 `when (this) { ALL -> R.string... }` 的扩展函数。
只有当一个枚举在十几处被消费时才值得。

**注意**：`badgeLabels(): List<String>` 这类**返回字符串列表**的函数同理 —— 要么返回 `List<Int>`（resId），
要么改成 `@Composable`。后者会牵连所有调用点，通常前者更省。

## 9. 并行迁移的分工纪律（r881 起）

i18n 是最容易撞车的活：所有页面都想往 `values/strings.xml` 里加键。规则：

1. **一个页面 = 一个独立资源文件**：`values/strings_search.xml`、`values/strings_gallery.xml`、
   `values/strings_collection.xml`……Android 允许 `res/values/` 下多个 XML，等价于同一个资源文件。
   这样两个并行任务各自只写自己的两个 XML（中/英各一）+ 自己的 Kotlin 文件，**零冲突**。
2. **`strings.xml` 只放公共键**（`common_*`）和已经迁完的老页面；新页面的键不要往里塞。
3. 并行任务**不许跑 `gradlew`**（同一个 build 目录会互相锁死），只做静态自检；
   统一由主会话编译 + 门禁 + 出货。
4. 并行任务**不许改** `HANDOFF.md` / `build.gradle.kts` / `app/src/test/**` —— 这些是串行资源。
5. 每个任务交付时必须报告：**残留中文字面量清单 + 未迁原因**，尤其是被当作逻辑判据
   （`startsWith` / `contains` / `==`）的字符串（参见 §7.2 的 NAS 回执事故）。

## 10. 已确认的「文案即逻辑」清单（迁移时必须跳过）

| 位置 | 文案 | 谁在用它判类型 | 处理 |
|---|---|---|---|
| `CollectionPages.kt:450`、`:1044` | `"已撤销，文件已放回原位。"` | `NasReceiptPolicy.kt:66` `startsWith("已撤销")` | **不迁** |
| 各处回执 | 以 `已添加到` 开头 | `NasReceiptPolicy.kt:67` | **不迁** |
| 各处回执 | 以 `已移入回收站` 开头 | `NasReceiptPolicy.kt:68` | **不迁** |

**要迁的话必须先改判据**：`NasReceiptPolicy` 现在吃的是 `String`，正确做法是让回执在**产生处**就带上
枚举（`NasReceiptKind`），UI 层只负责显示本地化后的文本 —— 也就是"先分类、再本地化"，而不是"本地化后再靠前缀反推分类"。
这是独立一轮的重构（8 个产生点 + 1 个策略函数），不要在 i18n 批量迁移里顺手做。

**教训**：`lq_i18n_baseline.py` 只能告诉你"哪里有中文"，**不能告诉你这中文是不是被判据用着**。
每次迁新文件前，先 `grep -rn 'startsWith("已\|contains("已\|== "已'` 一遍全仓。

## 11. 剩余段的分级施工图（r904 起，动手前先读这份）

本文的第 4 节排期（B1–B5）是**按页面量**排的，r896 之后这部分已经失效：能整页机械替换的页面清空了，
剩下 403 处里只有 24 处是纯 UI 文案。逐文件的分级、迁法、陷阱与建议顺序见
**`docs/I18N-REMAINDER.md`**（A 不该迁 / B 文字即逻辑 / C 需结构改造 / D 日期格式 / E 可直接迁）。

配套只读体检工具：`python tools/lq_i18n_audit.py`（键集合、占位符、英文残留中文、同值、窄控件长度、
复数候选、死键；`--src` 可指向 `git archive` 出来的 HEAD 快照，避免并行任务在途时数字失真）。
