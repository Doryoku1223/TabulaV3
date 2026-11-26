# P3-06 设计：清理记录导出 CSV（可执行备忘）

> 状态：**设计完成，代码未动**。AUDIT §5 P3-06「整理记录导出（JSON/CSV）」目前零实现
> —— 全仓 `grep -r "CreateDocument\|ACTION_CREATE_DOCUMENT"` = **0 命中**，没有现成 SAF 导出的先例。
>
> 选 CSV 不选 JSON 的理由：这个 App 的账本是「一天一行、给用户看进度」的量级（≤400 行），
> 用户拿到的用途是丢进 Excel 看一眼 / 贴到别处；JSON 对非技术用户没有出口。**导出小、无依赖、可单测。**

## 1. 数据源（已存在，零改动）

`CleanupLedger.parse(prefs.getString(KEY_DAILY))` → `List<Day(dayKey: Int, count: Long, bytes: Long)>`
- `dayKey` 是整数 `yyyyMMdd`（跨月/跨年仍单调）；
- 只留最近 `MAX_DAYS = 400` 天；
- 坏行在 `parse` 里已整行丢弃 ⇒ **导出侧不需要再防御**，但仍是纯函数，不能抛异常。

## 2. 新增纯函数（新文件，零冲突）

`app/src/main/java/com/tabula/v3/data/repository/CleanupLedgerCsv.kt`

```kotlin
object CleanupLedgerCsv {
    const val BOM = "\uFEFF"          // UTF-8 BOM：Excel 否则把中文表头当乱码
    val HEADER = listOf("日期", "张数", "字节", "可读大小")

    /** 按 dayKey 升序；空账本返回「只有表头」的字符串（不返回 null、不抛）。 */
    fun render(days: List<CleanupLedger.Day>): String
}
```

约定：
- 行分隔 `\r\n`（Excel 最稳），末尾是否带换行**固定为不带**（便于测试与 diff）。
- 日期列输出 `2026-11-26`（把整数键拆成 `yyyy-MM-dd`，比 `20261126` 好读，且 Excel 自动识别为日期）。
- 「可读大小」沿用 `LqSizeFormat`（与界面一致），但**必须只在一个地方格式化**，别复制一份除法。
- 字段内不含逗号/引号/换行（全是数字与固定格式日期）⇒ **不做转义**，但写一行注释说明这个前提，
  将来加「备注」列时必须补转义。

## 3. UI 接入点（1 个文件、1 个按钮）

`StatisticsScreen.kt` 的 `CleanupLedgerCard`（781–816）底部加一个 `TrailingLink("导出", accentColor, onClick)`。
- `TrailingLink` 已存在（948 行），签名 `(text: String, color: Color, onClick: () -> Unit)`。
- 外层 `StatisticsScreen` 加 `rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"))`，
  回调里 `context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }`。
- 默认文件名 `两清-清理记录-$yyyyMMdd.csv`。
- **空账本**：按钮 disabled（账本是本版才开始记的，新用户会看到 0 行，导出空文件没有意义）；
  旁边一行小字「按日记录从本版开始」——**文案已有**（JustifiedNoteText 那句），不要重复加。

## 4. 要避开的三个坑

1. **不要在 `apply()` 之后立刻读 prefs**（当前 `addCleaned` 用 `apply`）。导出走
   `statsStore.summary()` 会读到磁盘值，与内存一致；但若某处刚 `add` 完马上导出，`apply` 已在同进程内存生效，
   没问题。**别改成 `commit()`**（主线程同步写盘）。
2. **SAF uri 可能为 null**（用户取消）⇒ `?: return@rememberLauncher...`，不要 `!!`。
3. **写文件必须在 IO 线程**：`contentResolver.openOutputStream` 在主线程写 400 行也很快，
   但为了 lint 与习惯，包一层 `withContext(Dispatchers.IO)`。

## 5. 单测（新文件 `CleanupLedgerCsvTest.kt`）

| 用例 | 断言 |
|---|---|
| 三行乱序输入 | 输出按 dayKey 升序 |
| 表头 | 第一行 = BOM + `日期,张数,字节,可读大小` |
| 日期格式 | `20261126` → `2026-11-26` |
| 空输入 | 只有表头一行、无异常 |
| 字段数 | 每行 `split(',')` 恰好 4 段（钉住「不转义」前提） |
| 未知/畸形 dayKey（如 19000101 边界） | 不抛，原样输出（`parse` 已保证不会出现） |

## 6. 验收

- `:app:testDebugUnitTest --tests "*CleanupLedgerCsvTest*"`
- 模拟器目视：统计页 → 账本卡 → 「导出」→ 系统文件选择器 → 保存 → 用 `adb shell cat` 回读文件核对 BOM 与行数。
  （模拟器可随意造数据，不必碰真机。）
- 门禁全量 + 出货后，`docs/AUDIT` §5 的 P3-06 标「✅ r86x 已做」。

## 7. 风险评估

**低**。新增一个纯函数 + 一个按钮 + SAF，不碰任何既有逻辑；唯一的观感变化是账本卡多一个「导出」文字链接（浅/深各跑一次）。
