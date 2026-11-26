# 待办总清单（唯一入口）

> 本文件是**所有未完成事项的唯一入口**。别处（`BUG-QUEUE-真机-2026-11-26.md`、`FIX-LIST-一条改动-2026-11-26.md`、
> `AUDIT-2026-11-26-r881.md`、`PLAN-320dp-large-font.md`）是**证据与过程**，已归档到 `docs/archive/`，
> 只用来查"当时怎么验的"。**要开工看这里，要复现看归档。**
>
> 维护规则：做完一条就把状态改成 ✅ 并注明轮次；**不要删行**（删了就没人知道做过）。
> 新增缺陷先判断"是不是已有条目的另一面"，避免同一件事记三处。
>
> **多任务并行时先看 `docs/DISPATCH-2026-11-26.md`**：那里面有每条的「文件白名单 + 冲突矩阵」
> （例：大文件页接线与 snooze 落盘都改 `MainActivity.kt`，必须串行；`TopBar.kt` 归无障碍那条独占）。

**当前基线**：`git log -1` 为准；最近一次出货 **707 / 0.62.19**（r891）。
i18n 基线 **130 文件 / 1781 处**；tests **1578 / 0 / 8**；dex 19 个最高 207。

---

## P0 · 每轮都在付的成本

### ✅ P0-1 完成页「回到图库」是死按钮
`onNavigateToAlbums` 从来没被 `MainActivity` 传过（默认 `{}`）。**r883 已修**，并加了护栏
`DeckCompletionExitWiringTest`（钉"调用点传了 isAlbumMode = true"）。

### ⬜ P0-2 出货了 90+ 轮，出的全是 **debug 包**
| 项 | 现状 |
|---|---|
| APK | 134 MB，`application-debuggable` |
| dex | 19 个 / 80.7 MB（`classes.dex` 单个 41 MB）—— 未跑 R8 |
| release 变体 | `isMinifyEnabled = true` 写着，但**从来没构建过** |
| 签名 | 无 `signingConfigs`，只能出 debug 签名 |
| 出货脚本 | `tools/lq_ship.py:27` 写死 `apk/debug/app-debug.apk` |

**三步修法**
1. `signingConfig = signingConfigs.getByName("debug")` —— **必须复用 `~/.android/debug.keystore`**，
   签名不变才能原地覆盖安装。另建 keystore 会导致装不上、必须先卸载 ⇒ **prefs / Room 索引 / 回收站台账全丢**。
2. 删 `app/proguard-rules.pro` 里 `-keep class androidx.compose.** { *; }` 与 `-keep class coil.** { *; }`
   （两家都有官方 consumer rules），保留 ML Kit 与实际反射面，并补 `com.liangqing.photos.**` 模型（现在只有旧包路径）。
3. `splits { abi { isEnable = true } }` 出 arm64 单包（x86_64 那 23.8 MB 只给模拟器用）。

**预期 134 MB → 55–65 MB**（估的，未实测）。**风险**：R8 咬反射（Room / Coil / ML Kit / 自制 WebDAV 解析），
必须过冒烟 8 条；**没有真机全流程验证前不许换出货口径**。

---

## P1 · 该修，但要知道代价

### ✅ P1-1 大文件页（最大 20 张照片/视频）真机**完全进不去** —— r889 已修
根因比原判断深一层：r610 认定"传进去也从未渲染"就删了参数，真相是链路**断在中间层 `StorageOpportunityCard`**
（它没再往 `OpportunityRowsContent` 透传）⇒ 那一行在图库之外所有入口永不出现。
现有 `StatisticsScreen` → `StorageOpportunityCard` → `OpportunityRowsContent` **整链显式透传、三层都不给默认值**
（漏传编译不过）；`MainActivity` 实参 `remember(mediaForAlbums) { topLargeFiles(mediaForAlbums).sumOf { it.size } }`
与大文件页同口径，`onOpenTopLargeFiles = { currentScreen = AppScreen.TOP_LARGE_FILES }` 补上了全仓**第一个**导航调用点。
**验到哪步（2026-11-26 23:20 备机 Galaxy S10e 实测，已闭环）**：装 705 → 牌堆页右上「设置」→「数据与存储 › 综合统计」→「立即扫描」（图片 19.49 MB）
→ 下滚，**「最大 20 张照片 / 合计 19.49 MB · 看看最占地方的是哪些 / 查看」这一行正常出现**；
点「查看」**成功进入「最大 20 张照片」页**（照片/视频两个页签，按大小降序：6.27 MB / 3.64 MB / 2.46 MB…）。
⇒ 行渲染与导航两个环节都通了。**未验**：`topLargeFilesBytes == 0`（空图库）时统计页是否真的与改动前逐像素一致。

### ✅ P1-2 「稍后处理」的 snooze 只存内存，重启又弹 —— r890 已修（未目视）
**已修（r890）**：新增 `data/preferences/SnoozeStore.kt`（`SnoozeEntry` + `pruneSnooze` 纯函数 + `encode`/`decode`，
落盘格式 `<uri>\t<millis>` 存 `getStringSet`；以**最后一个 Tab** 为界，坏行跳过不崩启动；同 URI 取较新时间戳）。
`MainActivity` 三处接线：进组合时从 prefs 起手并按 7 天清一次；拿到当批 `cleanableResult` 后再按「源文件仍有效」清一次并回写；
`onDismiss` 合并落盘（不是覆盖，盘上别的批次记录保留）。护栏 `SnoozePruneTest`（6 条，纯 JVM）。
**边界口径**：`elapsed >= 7×24h` 即过期；钟往回拨按未超期保留（宁可多记一天，也不误删让弹窗重弹）。
**验到哪步**：门禁全绿（1578/0/8）。**未目视**：杀进程重进图库需要复现「有待清理原图」的状态，备机上造不出来。
**残余风险**：清理用 `getCleanableUrisForAllAlbums()` 的返回值当 alive 集合；若媒体索引尚未就绪导致返回**部分**结果，
可能把仍有记录的 URI 判死 ⇒ 极端情况下多弹一次（不丢数据）。真机若撞到，改成「只按 7 天清、alive 只用于提示」。

### ✅ P1-3 i18n 资源护栏 + TopBar 无障碍文案 —— 均已完成（r889 / r890）
`app/src/test/java/com/tabula/v3/I18nResourceParityTest.kt`（新建，4 条用例）已守住：
① `values/strings*.xml` × `values-en` **文件成对**；② 同名文件**键集合相等**（失败信息点名具体键）；
③ 每键**`%` 占位符多重集相等**（`%1$s` 写成 `%s`、`%1$d` 丢了、位置调换都会红）；④ plurals / string-array 只比名字集合。
纯 JVM（JDK DOM 直接读 XML，不依赖 Robolectric/Resources），res 目录找不到时 `assumeTrue` 跳过并打印试过的路径。
**当前基线验证：绿**（1571 测试 / 0 失败）。
**r890 补齐**：`TopBar.kt` 四条 `contentDescription` 已迁到新建的 `res/values/strings_a11y.xml` + `values-en/strings_a11y.xml`
（`a11y_top_bar_albums` / `_duplicates` / `_recycle_bin` / `_settings`；中文值与原文逐字相同 ⇒ 中文环境零变化）。
同时把 `docs/i18n-baseline.txt` 里 `TopBar.kt` 的基线 **6 → 2**（全仓 1809 → 1805），否则 `I18nBaselineTest` 会因"基线虚高"红。
**仍建议**：把 contentDescription 也纳入 i18n 基线统计口径（现在基线只扫字符串字面量，看不见 screamer）。

### ✅ P1-4 NAS 清单副标题：`if` 与 `+` 的优先级把时间吞了 —— r889 已修
`CollectionPages.kt`（清单两处调用点）原来直接拼
`目录 + " · " + 大小 + if (多路径) " · NAS N 处" else "" + " · " + 时间`。
**真根因（与旧描述不同，实测复核）**：`if/else` 被 `+` 更高优先级绑成一整段，
`paths.size > 1` 时 `else "" + " · " + 时间` 整串被跳过 ⇒ **时间戳消失、改由处数顶位**；
`== 1` 时 else 分支生效，暂时看不出问题。所以旧记录里"`== 1` 多一个空段"是**误判**。
现抽出纯函数 `collectionSubtitle(folder, sizeText, pathCountText, stampText)`（`internal`，同文件）：
逐段收集、空白段跳过、`joinToString(" · ")` 连接，运算符优先级不再参与。
护栏 `app/src/test/java/com/liangqing/photos/ui/CollectionSubtitleTest.kt`（8 条用例，含"多路径时时间戳仍在"这条回归钉）。

### ⬜ P1-5 顶栏图标按钮触控 40dp，低于 48dp 下限
`TopBar.kt:544` `Modifier.size(size).clickable(...)`，牌堆窄屏传 40dp。
撑到 48dp 的办法是 `minimumInteractiveComponentSize()`，但 `actionGap` 只有 6–10dp，
**撑开会互相吃邻居的点击区**。→ **需拍板**：接受重叠手势风险，还是宁可视觉缩一点留出触控余量。

### ⬜ P1-6 跨页一致性还缺两处（与"浏览/详情/宫格/列表对齐"总规矩对不上）
- **回顶**：`animateScrollToItem(0)` 只有相册内页与清单页有，**图库主页没有**（滚到 200 个图集只能手动甩）。
- **空态两套**：`EmptyStateView` 有 7 个消费方，另有 11 处手写，字体/间距不一致。

### ⬜ P1-7 六个文件仍 ≥2000 行
`AlbumViewScreen 2937` / `DeckScreen 2795` / `NasSyncViewModel 2703` / `MainActivity 2602` /
`CategorizedAlbumsView 2172` / `SwipeableViewerOverlay 2027`。
**`NasSyncViewModel` 是当前最大单点**：NAS 连接 + 清单 + 隔离区 + 历史 + 批量队列五种职责混在一个类里，
网络会话、DB 写入、UI 状态全在一起，改错一处就是"整块功能不响应"。

### ⬜ P1-8 i18n 剩余（B3/B4）
`AlbumViewScreen`/`PhotoSearchScreen`/`CollectionPages`/`AlbumCleanupScopePage` 已完成。剩下约 **1809 处 / 130 文件**，
按页推进；**每开一个新文件前先 `grep -rn 'startsWith("已'` 查判据耦合**（见 `I18N-PLAN.md` §10）。
`CollectionScreen` 那 42 条里有 enum 构造参数里的文案（`label: String` → `@StringRes labelRes`），是结构改造不是机械替换。

---

## P2 · 记下来，别现在动

| 项 | 说明 |
|---|---|
| 前台服务 5 秒窗口 | `FluidCloudService` 只在进程被强杀时撞 `ForegroundServiceDidNotStartInTimeException`，普通退后台 0 次崩溃。推荐改成普通通知（不需要前台服务） |
| 🟡 底部胶囊压内容（r891 已加余量，**原缺陷未复现**） | r891 把 `CategorizedAlbumsView` 的 `contentPadding.bottom` 从写死 100dp 改成 `100.dp + (fontScale-1)*24dp`（1.0 时逐字仍是 100dp）。**但备机 320dp + 字号 2.0 实测：706 与 707 在“图库滚到底”这个状态下，最后一行都完整可见**（dump 实测最后一行文字底 y=1571px、胶囊顶 y=1961px，空 390px）⇒ **原缺陷没复现出来，这处改动只能算预防性余量，不算“修好”**。当初记的“改前被压”是我把**滚动中**的状态误当证据。**要复现请给出当时的路径**：哪一页（图库/NAS/清单）、什么数据量、是否多选态、字号与密度 |
| 玻璃强度行换行 | 2.0 下「完全着色 · 100」跑到下一行居中，看着像半个标题 |
| 顶栏图标玻璃在浅底隐形 | 背后是纯页底灰，采样后≈透明，只剩 0.5dp 边。**这不是 bug**（背后无内容可透是物理正确），是「看不出玻璃质感」。要改先定方向：提高 tint（变实）/ 加 legibility（变白卡）/ 换实色材质。**别用 adaptiveTint 治** —— 它只翻色相不动 alpha，0.08 的黑白在视觉上无差 |
| cleartext + Basic | NAS 走 `http://`，局域网明文口令。家里 Wi-Fi 可接受，公共网络是风险 ⇒ 至少在设置页写一句限制 |
| 无 CI | 全部门禁靠人手跑，靠人记"必须 `--rerun-tasks`" |
| 锁竖屏 | `screenOrientation="portrait"`，折叠屏/平板会难看 |
| 无 instrumentation 测试 | `app/src/androidTest` 不存在 ⇒ 牌堆手势、删除端到端、NAS 鉴权**只能靠人眼**，这是"未验清单清不完"的根因 |
| 静态护栏占比 28% | 264 个测试文件里 73 个读源码文本做 `contains`。r799/r857/r858 都栽过 ⇒ 新护栏优先钉"行为契约"（纯函数/状态机），文件级 `contains` 逐步换掉 |
| 底部动作栏只有图标可点 | 图库多选底栏：「删除」点**图标行**（y≈2490）立即弹框；点**文字行**（y≈2580）**两次都没反应**。疑似标签不是热区 ⇒ 用户点"删除"两个字以为坏了。**待复验**（当轮设备 adb 掉线，取不到 bounds） |
| 不可恢复链路只验到文案 | 已验：相册删除的"可还原"确认框、回收站多选 还原/彻底删除、彻底删除的"进系统最近删除 / 30 天 / 还需再删一次"文案。**未验**：点确认后 `is_trashed` 是否真的变 1（两次都只关了框）。补测法：`screencap` 造自己的测试图 → 删除 → 回收站彻底删除 → `content query … is_trashed` 复核，中途别插入别的 adb 会话（并行工具会把 server 拉走） |

---

## 🤔 待拍板（agent 不许自己定，等用户一句话）

| # | 问题 | 选项 / 代价 | 来源 |
|---|---|---|---|
| 1 | 顶栏图标按钮触控 40dp 低于 48dp 下限 | ① `minimumInteractiveComponentSize()` 撑到 48dp，但 `actionGap` 仅 6–10dp ⇒ 邻按钮点击区重叠；② 视觉缩到 44dp 留余量；③ 不动（现状可点，只是不达标准） | P1-5，r889 前已在档 |
| 2 | 手机独有清单页多目录用 `joinToString(" · ")` 拼目录段，**空 `relativePath` 会拼出 `a ·  · b` 连续分隔符** | ① 拼之前 `filter { it.isNotBlank() }`（推荐，纯改动落点明确）；② 保持现状 | r889 Lane A 报告，仅此一页 |
| 3 | 「最大 20 张照片」入口现在**只在统计页**（图库页那条 r610 说"仍在"，实际全仓无导航调用点） | ① 就统计页一个入口（现状，够用）；② 图库页再多一个；③ 顺便把 `TOP_LARGE_FILES` 纳入返回栈（现在返回直接回图库） | P1-1，r889 |

---

## ✅ 已完成（别重复做）

| 轮次 | 内容 |
|---|---|
| r891 | **P2 底部胶囊压内容**（`contentPadding.bottom` 随字号增长，1.0 零变化；改前已在 320dp/2.0 复现）；**`WidgetGuideBottomSheet` i18n 迁移 38→14**（剩 14 条全是 `Log` 日志；新建 `strings_widget_guide.xml` 中英一对）。i18n 全仓 1805→1781。出货 707 / 0.62.19 |
| r890 | **P1-2 snooze 落盘**（`SnoozeStore` + 7 天/alive 双规则 + `SnoozePruneTest` 6 条；未目视）；**P1-3b TopBar 四条 contentDescription 进资源**（新建 `strings_a11y.xml` 中英一对，中文值逐字不变；i18n 基线 `TopBar.kt` 6→2、全仓 1809→1805）。出货 706 / 0.62.18 |
| r889 | **P1-1 大文件入口接线**（真根因：`StorageOpportunityCard` 中间层没透传；三层删默认值 + 补全仓第一个导航调用点）；**P1-4 副标题优先级**（抽 `collectionSubtitle` 纯函数 + 8 条护栏）；**P1-3a i18n 资源护栏**（`I18nResourceParityTest` 4 条）。出货 705 / 0.62.17 |
| r883 | 完成页回到图库接线 + 护栏；归档后确认框 snooze（内存版）；NAS 空态页码 `1/0` |
| r888 | 深色 `ModeToggle` 未选中文字 `Gray(#808080)` → 72% 白（压在深灰玻璃上偏暗，与选中项差不够） |
| r883 | 回收站顶栏 320dp 重叠（`LqTopBar` 文字列拿 weight）；设置页 2.0（徽章横排 + 行标题两行）；须知禁用按钮不再被裁；月标题逐档退字号 |
| r884 | 清空按钮改 40dp 图标（**否决了"收进 ⋮"**，守住 r591 清空常驻）；图集网格 fontScale ≥ 1.5 降 2 列 |
| r887 | 范围页 58→0（51 键）；三清单页 70→10（50 键）；导出 CSV 回执带落点 |
| r882 | 隔离区副标题年月重复 |

## ❌ 已否决 / 已证伪（别再提）

- **清空按钮收进 ⋮ 菜单**：r884 否决 —— 危险操作藏进二级菜单方向反了，改缩成 40dp 图标。
- **筛选徽章垫不透明底**：r887 撤回 —— 与 r885 的"降 alpha + 文字阴影"通透决策冲突，会变回白药丸。
- **「去添加」被悬浮钮压**：不是 App 控件，是三星系统助理菜单（两页同坐标、400dp 无）。
- **死 pref `deck_shows_videos`**：全仓零引用，设备上那个键无害，清理收益≈0。
- **牌堆"下拖到底必须落在图集上才提交"**：已否决（老账）。
- **对比度压缩（ColorMatrix）让大字不穿透**：r888 三条路全试过都不通 ——
  ① `RenderEffect.createColorFilterEffect` 串进 `createChainEffect`：**画面零变化**（真机逐像素比对完全相同）；
  ② `Modifier.graphicsLayer { colorFilter = … }`：本 Compose 版本的 `GraphicsLayerScope` **没有**该属性（编译期 Unresolved）；
  ③ `DrawScope.drawLayer(layer, colorFilter = …)`：只有 `alpha` 参数。
  只剩 `nativeCanvas.saveLayer(null, Paint{colorFilter})` 一条，但那会在 renderEffect 节点**内部再开一层**，
  与 r697「多节点嵌套双双失效」同属风险区，判定不做。**磨砂底因此停在 0.46**（0.34..0.58）。
