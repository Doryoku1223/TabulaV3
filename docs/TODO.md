# 待办总清单（唯一入口）

> 本文件是**所有未完成事项的唯一入口**。别处（`BUG-QUEUE-真机-2026-11-26.md`、`FIX-LIST-一条改动-2026-11-26.md`、
> `AUDIT-2026-11-26-r881.md`、`PLAN-320dp-large-font.md`）是**证据与过程**，已归档到 `docs/archive/`，
> 只用来查"当时怎么验的"。**要开工看这里，要复现看归档。**
>
> 维护规则：做完一条就把状态改成 ✅ 并注明轮次；**不要删行**（删了就没人知道做过）。
> 新增缺陷先判断"是不是已有条目的另一面"，避免同一件事记三处。

**当前基线**：`git log -1` 为准；最近一次出货 **704 / 0.62.16**（r888）。
i18n 基线 **130 文件 / 1809 处**；tests 1559 / 0 / 8；dex 19 个最高 207。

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

### ⬜ P1-1 大文件页（最大 20 张照片/视频）真机**完全进不去**
`StatisticsScreen.kt:716` 调 `OpportunityRowsContent(...)` 时**既没传 `topLargeFilesBytes` 也没传 `onOpenTopLargeFiles`**，
两个参数吃默认值 `0L` / `{}` ⇒ 行永不渲染；就算渲染了，"查看"也是空 lambda。
`AppScreen.TOP_LARGE_FILES` 全仓只有路由、**没有导航调用点**。

修法：调用点补两个实参（`topLargeFiles(images).sumOf { it.size }` 与 `onOpenTopLargeFiles`），
**并把这两个参数删掉默认值** —— 漏传就编译不过，比加单测更快拦住下一次。

### ⬜ P1-2 「稍后处理」的 snooze 只存内存，重启又弹
r883 修的是"同一次进程内不再弹"，`MainActivity.kt:769` 用的是 `remember { mutableStateOf(emptySet<Uri>()) }`
⇒ **杀进程/重启就清空**，明天进图库照弹，旁边就是不可回头的「删除原图」。

修法：落 prefs（`Set<String>`，存 `uri.toString()`），加两条清理规则（源文件已不存在 / 超 7 天自动过期）。

### ⬜ P1-3 i18n 资源本身没护栏
193+ 条中英一一对应是**人工保证**的，没有任何测试守着。下一批 1800 条迁进来时，
"少一条 / `%1$s` 写成 `%s`"只会在英文环境崩或显示 `%1$s` 字面量。
**修法**：约 40 行单测，遍历 `res/values/strings*.xml` × `values-en`，断言键集合相等 + `%` 占位符多重集相等。
顺带：`TopBar.kt:357/375/391/414` 四条 `contentDescription` 还是硬编码中文（英文环境 TalkBack 念中文），
**建议把 contentDescription 也纳入 i18n 基线统计**（现在基线只扫 `Text("…")` 这类，看不见 screamer）。

### ⬜ P1-4 NAS 清单副标题：`if` 与 `+` 的优先级把时间吞了
`CollectionPages.kt:278`（及 `:573` 同类）：

```kotlin
subtitle = folderTail(...) + " · " + LqSizeFormat.of(...) +
    if (item.paths.size > 1) " · NAS N 处" else "" + " · " + formatStamp(...)
```

Kotlin 的 `else` 分支会**吃掉后面整串** ⇒ `paths.size > 1` 时时间戳丢失，`== 1` 时多一个空段。
真机证据里同一屏 3 段/4 段混杂。改成 `buildString { … }` 逐段 append。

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
| 底部胶囊压内容 | 320dp×2.0 图库页最后一行瓦片被「卡片/图库」胶囊盖住 ⇒ 可滚动列表加 `contentPadding.bottom` |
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

## ✅ 已完成（别重复做）

| 轮次 | 内容 |
|---|---|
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
