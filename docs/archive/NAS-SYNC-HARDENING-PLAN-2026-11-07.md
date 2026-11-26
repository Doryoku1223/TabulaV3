# NAS 同步加固方案（2026-11-07 · 方案轮，未开工）

> **状态**：用户 2026-11-07 拍板「先出详细方案，不动代码」。本文件是**方案**，不是实施回执。
> **改动边界**：Kotlin 源码、`app/build.gradle.kts`、APK、设备状态、`docs/HANDOFF.md` 的版本/GATE 数字 —— **全部零改动**。仅新增本方案文档，并在工作日志追加一条。
> **基线**（引用前按 HANDOFF §10 第 16 条当场重量）：`239 / 0.53.91-liangqing`，GATE `857/0/0/8`，模拟器装 239，真机仍 238（本轮不在线）。
> **取证方式**：HANDOFF §0.2 / §0.3 / §0.4 / §8 / §10 / §11 + 逐文件读码 + 一次全链路只读审计。所有结论带 `文件:行号`；推演项已显式标注，未冒充实测。
>
> **✅ 落地回执（2026-11-07 · r267 / 240 / 0.53.92-liangqing）**：用户回「那就开工干吧」，按 §6 三条推荐默认值开工。P0-1/2/3/4/5、P1-2（**只修吞取消这一半**）、P1-3 已落地并出货；GATE **862/0/0/8**、dex 最高 `DeckScreenKt` **239**、设备 A/B 实证（修后 logcat 异常命中 **0**、界面显示真实 `Failed to connect` + 逐级定位 + 扫描时间）见 spec 267 与 HANDOFF §13。**仍挂账**：P0-6 MOVE 重试幂等、P1-1 超时错配、P1-2 的「终态不 retry」、P1-4 隔离区批删撤销、P2 快照差量 / 快速扫描档、真机 240 补装。落地明细以 spec 267 为准，本方案各条不再逐条回填。
>
> **✅ 追加回执（r268 / 241 / 0.53.93-liangqing）**：用户「请继续」后，第一步真机补验被设备阻塞（`192.168.6.189` ping 通但无线调试端口 `46457` 积极拒绝，需手机端重新开启/授权），故转做 **P1-2 的另一半**：`NasWorkFailurePolicy` 分类 + 终态写 `FAILED` 历史，GATE **866/0/0/8**、dex 239、模拟器 241 启动无崩溃。**P0-6 经复核明确不动**：MOVE 响应丢失后重试时源已不存在，服务端更可能回 404；靠「源不存在+目标存在」反推会把同名冲突误判成成功并提交基线，且当前无设备实测条件（详见 spec 268）。**现仍挂账**：真机补装与浅色目视（B1）、P0-6、P1-1 超时错配、P1-4 隔离区批删撤销、P2 快照差量 / 快速扫描档。
>
> **✅ 追加回执（r274 / 246 / 0.53.98-liangqing）**：**P1-1 已落地并出货**。`WebDavNasClient` 三个请求出口改 `suspendCancellableCoroutine` + `call.enqueue` + `invokeOnCancellation { call.cancel() }`，40s 单目录上限成为真墙钟（红测试 5112ms → 515ms）；配套显式 `Dispatcher(maxRequestsPerHost=32)` 防并发 8 被默认 5 压掉。⚠️ 本方案 P1-1 行「超时后立刻把并发名额给下一个目录」的描述**不成立**（`withPermit` 的 finally 要等协程真的结束），已在 spec 274 更正。GATE **877/0/0/8**（+5）、dex 239、模拟器 246 冒烟 0 崩溃；真机掉线未装。**现仍挂账**：真机补装与目视（B1/B2）、P0-6（等拍板，先读 spec 268 否决理由）、P1-4 隔离区批删撤销（#74）、P2 快照差量 / 快速扫描档。另发现旧行为：扫描成功后连接横幅不刷新（HANDOFF §8 R274-V），与本方案无关。

---

## 0. 先更正上一条回答里的一个错误判断

我在体检回答里写了「截图上的 `失败：NetworkOnMainThreadException` 是历史残留状态文本，不是现存 bug」。**这句是错的**，全链路只读审计把它翻了出来，现更正并留痕。

`SyncCoordinator.scanAndPlan()` 确实已 `withContext(Dispatchers.IO)`（`SyncCoordinator.kt:76`），**主扫描链路安全**。但诊断支路漏了：

```
NasSyncViewModel.scanAndPlan()
  :644  viewModelScope.launch { ... }          默认 Dispatchers.Main.immediate
  :646  coordinator(...).scanAndPlan(...)      内部自带 IO，安全
  :651  if (proposal.scanProblems.isEmpty()) ... else
  :654      NasConnectivityProbe(client).probe(root)      ← 没有任何 IO 切换
              NasConnectivityProbe.kt:35  probe()
              NasConnectivityProbe.kt:46  describe() → client.listDirectory()
              WebDavNasClient.kt:65       OkHttp 同步 execute()
  :1059 withClient 的 catch (e: Exception)
  :1060   state = failedState(e.message)   → 界面「失败：NetworkOnMainThreadException」
```

**决定性对照**：同一个 probe 在「重新检测」路径上是**包了 IO 的** —— `NasSyncViewModel.kt:1030`：

```kotlin
val report = withContext(Dispatchers.IO) { NasConnectivityProbe(client).probe(root) }
```

全项目 `Grep "NasConnectivityProbe("` 只命中这两处（`:654` / `:1030`）。⇒ 不是设计上允许主线程，而是 **`:654` 一个调用点漏包**，且项目里已有现成正确写法可直接照抄（符合 §10 第 4 条「复用既有构件，不新造轮子」）。

**为什么单测没抓到**：`NasConnectivityProbeTest` 跑在 JVM 上，没有 Android 的主线程网络检测；`SyncCoordinator.kt:64-65` 的注释早就写过「单测在 JVM 里跑，永远发现不了」。

**最坏的一点**：这个 probe 的本意是「扫描失败时逐级定位哪一级路径断了」，结果它自己在主线程抛异常，把**真实失败原因覆盖掉**。断连时用户看到的不是「哪一级目录 404」，而是一句毫无信息量的 `NetworkOnMainThreadException`；同时主线程被同步网络阻塞（connect 15s + read 120s × 3 次重试的上限），期间 UI 冻结，有 ANR 风险。异常被 `withClient` 吞掉所以**不会整包崩溃**——这点要说准，不要写成「闪退」。

r266 浅色截图 `.shots/r266_nas_light.png` 里的「失败：NetworkOnMainThreadException」与此完全吻合。

> **证据等级**：代码链确凿 + 与截图现象吻合的推断，**尚未做设备复现**。开工第一步必须先在模拟器构造一次失败扫描，抓 logcat 确认抛出点，再动手。不许跳过这步直接写「已修复」。

---

## 1. 问题清单

### P0 · 正确性与可见故障

| # | 问题 | 证据 | 影响 | 建议修法 | 代价 |
|---|---|---|---|---|---|
| **P0-1** | 连接探针在主线程发网络 | `NasSyncViewModel.kt:644,651-654`；`NasConnectivityProbe.kt:35-46`；`WebDavNasClient.kt:65`；正确范例 `:1030` | 断连时主线程冻结 / ANR 风险，且真实失败原因被覆盖 | 照抄 `:1030`，在 `:654` 包 `withContext(Dispatchers.IO)` | 1 行 |
| **P0-2** | 「去手机端恢复」在 UI 线程全表查 MediaStore | `QuarantineScreen.kt:251` 点击回调 → `QuarantineViewModel.kt:98-115`（**普通函数，非 suspend**）→ `PhoneMediaSource.kt:111-125` `query(IMAGES) + query(VIDEOS)` | 真机 2.8 万项，主线程两次全表查询，点击后明显卡顿 | 改 `suspend` + `withContext(IO)`；调用点改 `rememberCoroutineScope().launch`；`startIntentSenderForResult` 留回主线程执行 | 2 文件 |
| **P0-3** | 「手机独有」手动删除在主线程建系统回收站请求 | `NasSyncViewModel.kt:540-546` `viewModelScope.launch`（Main）→ `MediaStorePhoneDeleter.kt:23-34` 内 `MediaStore.createTrashRequest` 同步调用 | 主线程跨进程阻塞，批量勾选时更明显 | `withContext(Dispatchers.IO) { phoneDeleter.moveToTrash(uris) }` | 1 行 |
| **P0-4** | 换 NAS 配置留下孤儿快照 | `NasBackgroundScanWorker.kt:76-77` `scopeKey=endpoint\|shareName\|photosBackupRelativePath`；`NasScanSnapshotCache.kt:111-112` 只 `DELETE … WHERE scopeKey = 当前`；全项目 grep 无任何清理其它 scope 的调用 | 改一次地址/共享名/备份路径，旧作用域约 3 万行永久留在 `liangqing-nas-cache.db`（该类 :101 自述「约 3 万行」；r259 当时实测库 17.96 MB、快照表 8.7 MB 是大头，**此数字未复测**） | `save()` 成功后清一次非当前 scope 的孤儿行；加 1 条单测钉住 | 1 DAO 方法 + 1 单测 |
| **P0-5** | 写操作把 401 也重试 3 次 | `WebDavNasClient.kt:101` MOVE fatal `{403,404,409,412}`、`:111` DELETE fatal `{403,409}`，401 不在内；`:179,206` backoff 200/800/2000ms。对照 `listDirectory` 的 `:205` `RETRY_CODES={429,500,502,503,504}` 做对了 | 账号密码错白等两轮才报「HTTP 401」，界面不提示「凭据错误」 | 把 401 加入 `simpleRequest` 的 fatal 集合并给可读文案 | 1 处常量 + 文案 |
| **P0-6** | MOVE 重试可能「实际成功却报失败」 | `WebDavNasClient.kt:98` `Overwrite: F` + `:101` 412 是 fatal | 第一次服务端已搬完但响应丢失 → 重试撞 412 → 报失败 → 基线不提交 → 下轮重复报同一批。DELETE 把 404 当成功所以幂等（`:109`），MOVE 没有 | MOVE 失败后先对目标做一次只读确认（PROPFIND/HEAD）再判失败；或加幂等键 | 较大，需单独拍板 |
| | | | **证据等级**：代码推演，**未构造网络实测** | | |

### P1 · 健壮性

| # | 问题 | 证据 | 影响 | 建议修法 |
|---|---|---|---|---|
| **P1-1** | 单目录超时与底层超时错配 | `NasScanner.kt:192` `DEFAULT_DIRECTORY_TIMEOUT_MS=40_000`；同文件 `:50-52` 注释自述「120s readTimeout × 3 次重试，一个卡死的目录最坏要 6 分钟」；`:89` `withTimeout` 包的是 OkHttp 同步 `execute()` | 协程取消不会中断阻塞 IO；`gate.withPermit`（`:87`）超时后立刻把并发名额给下一个目录，旧请求仍占连接 → NAS 卡住时请求堆积。**代码推理，未设备实测** | 给 PROPFIND 单独一套更短 readTimeout，或把取消接到 `Call.cancel()` |
| **P1-2** | 后台扫描对任何异常都退避重试 | `NasBackgroundScanWorker.kt:67-69` `catch (e: Exception) { Result.retry() }` | 401 / 配置没填全也反复唤醒；`notifyEnabled` 时不发失败通知，用户看不见 | 区分可重试（IOException / 5xx / 超时）与终态（401/403/配置缺失），终态 `success` + 写一条失败报告 |
| **P1-3** | 关闭 NAS 总开关不取消进行中的扫描 | `NasSyncViewModel.kt:169-184` `updateNasEnabled(false)` 清了 `proposed`/`state`，但**没有 `scanJob?.cancel()`**（`scanJob` 定义在 `:567`） | 后台扫描仍会跑完并回写状态/缓存/历史，与「已关闭」的界面状态打架 | 关闭分支先 `scanJob?.cancel()` |
| **P1-4** | 隔离区批删没有撤销 | HANDOFF §8 `R232` 余项；不可逆 WebDAV DELETE | 误操作不可回退 | 单独一轮：「确认弹窗 + 延迟提交 + 离开页面必须提交」。**本方案不含此项**，只挂账 |

> 护栏侧补充：`QuarantineRepository.kt:45` 还有一处 `client.listDirectory`，开工前需顺带核对它的调用链是否都落在 IO（本轮未逐层追到，**不武断判它有问题**）。

### P2 · 性能与体验（不急）

- `NasScanSnapshotCache.kt:109-132`：快照有「相同不重写」优化，但只要文件有增删就整表删 3 万行再插 3 万行，单事务。可改按目录差量。
- 手动刷新永远全量（`SyncCoordinator.kt:69-70` 是有意的，用户点刷新就是要确定答案）；想给「快速 / 全量」两档属于**新交互**，按 §10 第 8 条需先出可交互效果图，**不在本方案范围**。
- 凭据明文是**已知欠账非新发现**：`NasPreferences.kt:15-17` 自述「没有用 Keystore 加密…是已知偏离」；`DEFAULT_ENDPOINT="http://192.168.6.110:5005"` + `Credentials.basic()`（`WebDavNasClient.kt:33`）= 局域网明文 Basic，`certificatePins` 默认空。家用可接受；要补用 Android Keystore 直接加密密码字段，不必引第三方库。`CrashLog.kt:153` 已把密码替换成「(已设置，出于安全不导出)」，有单测守着。

---

## 2. 明确不做 / 别再提（避免走弯路）

| 方向 | 结论 |
|---|---|
| ETag / `If-Modified-Since` 增量扫描 | **r107 实测判死**：极空间 PROPFIND 响应头没有 ETag / Last-Modified，条件请求零收益（spec 102） |
| 目录级 mtime 剪枝 | **r108 已落地**：冷启动 322 次 PROPFIND → 1 次 |
| 增量同步 / 选择性双向 / NAS 备份提示 | 用户已拍板不做（NAS 自带 / 误删红线 / 伪需求） |
| 动熔断护栏 | **禁止**。`SyncPolicy.default()`：完整性熔断、规模闸（基线×5%，下限 5 / 上限 300）、匹配率 0.8、300 项以上批量阻断、`allowBulkMirror=false`；`SyncPlanner.kt:7,13-15,43` 与 `SyncCoordinatorTest` 多条用例守着 |
| 改 NAS 执行路径的语义 | 本方案只动**线程、失败分类、本地缓存清理**，不动镜像删除的方向与计划生成 |

---

## 3. 建议拆轮（不要一轮全做）

| 轮次 | 范围 | 为什么单独一轮 |
|---|---|---|
| **r267** | P0-1 / P0-2 / P0-3 | 三处主线程 I/O，直击 r266 截图那个可见故障；改动小、可逐条设备复验 |
| **r268** | P0-4 / P0-5 | 数据正确性与失败分类，各自需要新增单测 |
| **r269** | P1-1 / P1-2 / P1-3 | 网络健壮性与生命周期，需要构造断连/超时场景 |
| 另议 | P0-6 / P1-4 / P2 | 改动面大或属新交互，单独出方案 |

每轮照常走七件套：全量单测 → 抬版本 → spec 追加一条 → HANDOFF §4/§8 同步 → APK 复制到根目录 → `aapt2 dump badging` + dexdump → `git commit`。

---

## 4. 验收口径（每轮）

1. **r267 第一步（不许省）**：模拟器构造一次失败扫描，`adb logcat` 抓 `NetworkOnMainThreadException`，确认抛出点在 `:654`；改完同一路径再跑，应显示真实原因（如「HTTP 404 / 某级路径不存在」），不再是那句异常名。
2. JVM 单测**抓不到主线程网络**，必须靠设备证据；可补一条 Robolectric + StrictMode 的防回归用例（项目已有 `testImplementation("org.robolectric:robolectric")`），但**不能替代设备复验**。
3. P0-2 需真机或大库模拟器：勾多项 →「去手机端恢复」，点击到弹框之间不应有可感知冻结。
4. P0-4 单测：写入 A、B 两个 scope 的快照 → `save(A, …)` → B 的行数应为 0，A 的行数不变。
5. P0-5 单测：fake client 返回 401 → 断言 `maxAttempts` 只走 1 次且错误信息可读。
6. GATE 全量 `857 → 预期 +N`，`aapt2 dump badging` 核对包内版本，dexdump 查 `DeckScreenKt` 寄存器 < 255。
7. 涉及 UI 的改动按 §9 深浅各一遍；纯线程/逻辑改动按用户 2026-11-04 口径**不跑双主题**。
8. 真机仍 238：开工轮若真机在线，补装并做浅色目视；不在线就如实挂 B1，不冒充已验。

---

## 5. 红线（开工时同样适用）

- **`emulator-5554` 连的是用户的真 NAS**（§11 记 30042 项 / 隔离区 2126 项，历史读数）：只允许 PROPFIND 只读，**绝不点执行 / 隔离 / 清空 / 删除**。
- 不 `cat shared_prefs/liangqing-nas.xml`（含密码），查状态只读键名。
- WebDAV 必须用**未掩码账号名**（SMB 显示的 `136XXXXXXXXX` 填了会 404）；中文路径逐段 URL 编码（`NasEncoding.encode`）。
- 隔离区根必须在备份根之外（`NasPreferences.kt:40-45`：放备份目录里会被极空间相册重新索引，隔离形同没做）。
- Kotlin 修改一律用 Edit 工具，禁止 node replace 打补丁（§2 工具坑，已三连踩）。

---

## 6. 待你拍板的三个决策点

1. **线程安全放哪一层？**
   - ① **只补 `:654` 一行**（照抄 `:1030`）：改动最小、与既有写法一致、符合 §10 第 4 条；缺点是将来新调用点仍可能漏。→ **推荐**
   - ② 在 `NasConnectivityProbe.probe()` 内部包 IO：所有调用点都安全，但改的是共享类，`NasConnectivityProbeTest` 需复核 `runBlocking` 行为。
   - ③ 下沉到 `WebDavNasClient` 的每个 `suspend` 方法：根治「任何调用点都不可能主线程发网络」，但要动 6 个方法、引入一层嵌套调度（已在 IO 上的开销可忽略），改动面最大。
   - 折中：① + 在 `NasClient.kt` 接口 KDoc 写明「调用方必须切 IO」+ 一条防回归用例。
2. **P0-6（MOVE 幂等）这轮做不做？** 它改动面最大且只能靠推演，建议**先挂账**，等 r267 设备复验时顺带观察是否真的出现过「执行成功却报失败」。
3. **按三轮拆，还是合并成一轮出货？** 建议拆：r267 的三处主线程 I/O 与 r268 的数据正确性互不依赖，混在一轮会让「截图那个 bug 到底修没修」说不清。

> 本文件不含新页面 / 新交互，按 §10 第 8 条**不需要可交互效果图**；等上面三点定了，再按项目规矩开工。
