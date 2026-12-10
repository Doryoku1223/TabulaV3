# 架构：让功能、UI、控件都能像积木一样换

> 本文回答三个问题：**加一个功能 / 加一个页面 / 换一个控件，各自要改几处？**
> 相关：`docs/ARCHITECTURE-UI.md`（视觉层）、`docs/HANDOFF.md` `## r955`（本轮改造记录）。

---

## 1. 诊断：真实的瓶颈在哪（2026-12-10 实测）

| 指标 | 数值 | 意味着什么 |
|---|---|---|
| `MainActivity` | **2705 行** | 中心文件 |
| 其中 `remember` 状态 | **65 个** | 所有页面的共享状态堆在 Activity 里 |
| 其中局部业务函数 | **12 个**（`softDeleteToRecycleBin` / `restoreSoftDeleted` / `performDeleteBatch` / `commitTrashDelete` / `scanMediaFeatures` …） | 业务逻辑没有家 |
| 其中页面 content lambda | **26 个 / 1190 行** | 但其中 21 个只有 4–17 行（纯接线），真逻辑只有 5 个（`deckContent` 334 行最大） |
| `when (currentScreen)` | **37 分支 / 37 行** | 本身不是问题 |
| ViewModel | **全 App 2 个** | 62 个 screens 基本没有状态层 |
| DI | **无** | 31 处直接 `Repository(context)` |

**结论（和前几轮的猜法不同，这是实测）**：

1. **页面层其实已经达标**。`VibrationSoundScreen` 是标准形态：收参数、发回调、内部零状态。它不需要改。
2. **真正的缺口是中间那层：状态 + 业务逻辑没有家**。所以「加一个功能」必然往 MainActivity 的某个局部函数后面追加。
3. **`when` 与接线块不是问题**。把 37 行 `when` 搬走只能省 37 行，不值得单开一轮。
4. **业务逻辑与 Compose 状态是同一团**。`restoreSoftDeleted` 直接读写 `deletedImages` / `allImages` / `imagesForSorting` / `deckRestorePush`——想搬逻辑，必须同时搬状态。

---

## 2. 目标形状：三层积木

```
┌─────────────────────────────────────────────────┐
│ 页面 / Screen（纯 UI）                            │
│   收 state 参数、发 action 回调、内部零状态        │  ← 大部分页面已达标
└──────────────────┬──────────────────────────────┘
                   │
┌──────────────────▼──────────────────────────────┐
│ 状态持有者（按功能域切分）                         │
│   FeatureScanController / MediaOps / DeckState … │  ← 缺这一层，r955 开始补
│   持有 @Stable 状态 + 业务方法 + 并发保护          │
└──────────────────┬──────────────────────────────┘
                   │
┌──────────────────▼──────────────────────────────┐
│ 数据层（Repository / 系统服务）                    │
└─────────────────────────────────────────────────┘
```

**为什么 StateHolder 不是 ViewModel**：本仓没有 DI，也没有 Lifecycle 依赖；
`NasSyncViewModel` / `QuarantineViewModel` 是仅有的两个真实 ViewModel。
普通 `@Stable class` + `remember` 已足够（状态在 Composition 内、随 Activity 销毁），
迁移成本远低于引入 ViewModel 全家桶。**需要跨配置变更存活时才升级为 ViewModel。**

---

## 3. 分域方案（65 个状态怎么切）

| 域 | 建议类名 | 大致包含 | 风险 |
|---|---|---|---|
| 索引 / 深扫 | `FeatureScanController` ✅ **已做（r955）** | `featureScan` / `featureVersion` / `scan()` / 冷启动读 meta | 低 |
| 媒体操作 | `MediaOpsController` | `softDeleteToRecycleBin` / `restoreSoftDeleted` / `performDeleteBatch` / `performTrashDelete` / `commitTrashDelete` / `performDeleteUris` + `deletedImages` / `undoableSoftDelete` / `deckRestorePush` | **高**（删除链路 = 数据安全） |
| 牌堆会话 | `DeckSessionState` | 批次、index、`lockedDirection`、归类待提交 | **高**（手感） |
| 图集 | `AlbumStateController` | `albums` / `selectedAlbumId` / `isAlbumMode` / `refreshAlbumCleanupInfos()` | 中 |
| 媒体池 | `MediaPoolController` | `allImages` / `imagesForSorting` / 权限 / 重载代数 | 中 |

**顺序建议**：索引（已完成）→ 图集 → 媒体池 → 牌堆会话 → 媒体操作。
理由：**从"数据风险最低"往"最高"推进**，每步都能独立回滚。

---

## 4. 已做的样板：`FeatureScanController`（r955）

搬移内容（**逻辑逐字未改**）：

- 状态：`featureScan`、`featureVersion`
- 逻辑：`scanMediaFeatures(auto)` 全过程（进度回调、日志、空池提示、并发保护）
- 冷启动读缓存 meta

留在 `MainActivity` 的：`featurePoolVersion` / `featureMetaReady` ——
那是**跨域的触发条件**（照片与视频两段都落地才扫描），不属于索引域。

`MainActivity` 里只留：

```kotlin
val featureScanController = remember { FeatureScanController(context.applicationContext, mediaFeatures, scope) }
val featureScan = featureScanController.ui        // 只读别名，11 处读取点不用改
val featureVersion = featureScanController.version
```

**这个样板的三条规矩**（后续每个 Controller 照抄）：

1. **只持有 applicationContext**——Controller 活过 Activity，传 Activity 会泄漏；
2. **状态用 `mutableStateOf` + `private set`**——外部只能读，改必须走方法；
3. **并发保护进类**——`if (ui.isScanning) return` 原本靠调用点自觉，现在由类保证。

---

## 5. 三个"加东西"的实操步骤

### 加一个功能（例如"批量收藏"）

1. 判断它属于哪个域 → 加到对应 Controller 的方法（不要新建局部函数）；
2. Controller 暴露 `fun 动作(...)` + `@Stable` 状态字段；
3. 页面通过参数拿到状态、通过回调发动作；
4. 若属于**新域** → 新建 `XxxController` + 在 MainActivity `remember` 一处。

### 加一个页面

1. `AppScreen` 加枚举值 + `parent`（决定返回与左滑入场）；
2. `MainActivity` 加一行 `val xxxContent: @Composable () -> Unit = { XxxScreen(...) }`（接线，4–10 行）；
3. `when` 加一个分支（`背景 to 前景`）；
4. 页面本体写成纯 UI（收参数、发回调）。

**目前仍需改 MainActivity 的 3 处**，这是本仓现状；若将来接线块超过 40 个，
再考虑把 content 注册表化（届时有收益）。

### 换一个控件

1. 视觉参数走 `LqTheme`（`docs/ARCHITECTURE-UI.md`）；
2. 控件本体只在一处实现，别复制第二份（历史上"同一套视觉"曾出现 20dp / 10dp 两个值）；
3. 换完跑 `VisualLiteralBaselineTest`，它会拦住新增字面量。

---

## 6. 不要做的事（都踩过）

| 反例 | 为什么 |
|---|---|
| 一次性把 65 个状态全拆 | 删除 / 恢复 / 回收站 / 牌堆手感全是高风险路径，一次改完无法定位回归 |
| 先做 Gradle 多模块 | 模块边界要以"状态已分域"为前提，否则只是把耦合切成几个文件夹 |
| 引入 Hilt 全家桶 | 当前 0 依赖注入代码，引入框架的迁移成本远大于手写 `AppContainer` |
| 把业务逻辑搬进 ViewModel 就算完 | 如果状态还留在 Compose 里，逻辑照样读不到、测不了 |
| 为了让 MainActivity 变短而搬接线块 | 21 个接线块合计约 100 行，搬完收益 < 风险（它们本来就没逻辑） |

---

## 7. 每步的验收标准（统一口径）

1. **编译**：`compileDebugKotlin` 过（编译器是搬移的唯一裁判）；
2. **门禁**：`testDebugUnitTest` + `detekt` + `lintDebug` 全过；
3. **行为**：搬移类改动要求**同状态截图逐像素零差异**（`ImageChops.difference` 返 `None`）；
4. **新 Controller**：至少一条单测覆盖它的并发保护或空输入分支；
5. **回滚**：一步一个提交，`git revert` 单条即可回退，不跨文件纠缠。
