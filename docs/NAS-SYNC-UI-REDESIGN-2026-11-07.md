# NAS 同步页 · 界面优化设计方案（设计轮，代码零改动）

> 日期：2026-11-07 · 基线：**r265 / versionCode 238 / 0.53.90-liangqing**，GATE 851/0/0/8
> 用户原话：「nas同步设置 这个页面里面的内容太多了，排版设计不美观、不统一，很零散，请出设计方案优化这个界面。」
> 本轮**只出方案与效果图，不改 Kotlin、不抬版本、不打 APK、不动 HANDOFF/spec**，等拍板后再开工。

## ✅ 定稿口径（2026-11-07 用户拍板，三项全选推荐）

| 项 | 定稿 |
|---|---|
| 信息架构 | **A 三区分层**：状态卡 / 本轮结果 / 常用 / 设置；只改 `NasSyncScreen.kt`，不动导航与数据层 |
| 主色 | **金黄升为 token**：`EyeGold` 收进 `LqColor.PrimaryAction`（新增），全页只从 token 取色；`AccentBlue` 仍是链接/生效态唯一蓝，两者按角色分工并存 |
| 减法力度 | **视觉统一 + 文案减法**：8 条视觉清单 + 6 条长说明收「ⓘ 详情」，实测结论原文保留；**功能一个不下线** |

补充默认口径（文档 §7 已声明、用户未另选）：方案 A 下「同步设置」**留在主页内联展开**，但按「连接 / 备份范围 / 同步方向 / 自动扫描 / 后台周期扫描」加分组小标题，不新增页面。

⚠️ **设计轮状态：已定稿、未开工**（本段保留作为当时的决策记录，不改写）。

## 📌 落地回执（2026-11-07 晚，用户回「现在开工」后）

**已按 A + 金黄 token + 视觉统一/文案减法落地，出货 r266 / `239 / 0.53.91-liangqing`**，细节见 spec 266 与 HANDOFF §4/§13。

- 新增 `LqColor.PrimaryAction` / `OnPrimaryAction`（金黄与黑字，值与 `EyeGold`/`CatBlack` 相同）；`goldButtonColors()` 改从 token 取色。
- 新增 `NasActionStyle.kt`（三档按钮规格纯函数）+ `NasActionStyleTest`（TDD 红 2 条 → 绿 6 条）。
- `NasSyncScreen.kt` 重排成 ① 状态卡 / ② 本轮结果 / ③ 常用 / ④ 设置；新增 `NasStatusCard` / `NasResultSection` / `NasCommonCard` / `NasEnableCard` / `StatusBanner` / `InfoDetail` / 三档按钮构件。**21 个功能入口逐个核对，一个没下线**（扫描、预览、执行、重建基线、逐项放行、历史、隔离区、三份只读报告、5 组设置、4 个 BottomSheet）。
- 验收标准中「0 处硬编码 `Color(0xFF…)`」这条**收窄为**：金黄主色 0 处字面量；语义状态色（绿/橙/红）与主题层背景/分隔线色沿用 `SettingsScreen` 的既有配对，属于跨页一致的既有口径，不在本轮改动范围。设计文档当时把理想目标写成了硬指标，这里如实勘误。

---

## 一、先说结论

问题不是「某个控件丑」，是**三类完全不同的任务被塞进同一个平级纵向滚动列表**：

| 类别 | 使用频率 | 现在混在页面里的东西 |
|---|---|---|
| A 配置（一次性） | 几个月一次 | 连接 6 个输入框、备份范围、同步方向 3 开关、自动扫描、后台周期扫描 6 项 |
| B 执行与结果（每次来都做） | 每次 | 扫描并预览、上次扫描/执行时间、错误、预览卡、熔断卡、历史积压、结果卡、3 个报告行 |
| C 导航（去别处） | 偶尔 | 在图库中查看、同步历史报告、清单与隔离区的长说明 |

而现在的「折叠」只有 0/1 两态：**收起时连"连接通不通"都看不到，展开时 6 个输入框 + 6 个设置组一股脑全露** —— 这正是「要么太零散、要么太多」的来源。

---

## 二、现状实测证据（本轮当场抓的，不是引用旧文档）

设备：模拟器 `emulator-5554`，**1080×2400 / density 420**，装的是 **238 / 0.53.90-liangqing**（`dumpsys package` 核对）。
只做导航、截图与 `uiautomator dump`，**没有点任何扫描/执行/删除/清空**。

| 证据 | 文件 |
|---|---|
| 折叠态首屏截图 | `.shots/nas_sync_266_current_collapsed.png` |
| 展开「同步设置」截图 | `.shots/nas_sync_266_current_expanded.png` |
| 对应 UI 层级（含 bounds） | `.shots/nas_sync_266_current_collapsed.xml` / `..._expanded.xml` |

**折叠态首屏就有 10 个平级块**（`nas1.xml` 实测文本节点 + 截图逐块数）：
① 总开关白卡 + 3 行说明 → ② 全宽描边按钮「同步设置（连接 / 备份范围 / 同步方向）」→ ③「NAS 上的备份目录」白卡（4 行文字，其中一大段说明占 4 行）→ ④ 黄色「扫描并预览」→ ⑤ 裸文字「抽样检测实况（200 项）」→ ⑥ 裸文字「NAS 内重复文件（只读报告）」→ ⑦ 红字「失败：NetworkOnMainThreadException」→ ⑧ 描边「重新扫描」→ ⑨ 分组标题「清单与隔离区」→ ⑩「在图库中查看」白卡。

**展开后共约 17 个平级块**，全在 `NasSyncScreen.kt:202` 那一个 `Column + verticalScroll(spacedBy(12.dp))` 里。

### 2.1 「不统一」的出处（逐条对应代码，不是观感形容）

| # | 现象 | 代码位置 |
|---|---|---|
| 1 | **按钮 6 种写法**：`OutlinedButton+neutralButtonColors+RoundedCornerShape(12)`（折叠、保存连接）、`Button+gold+height(50)`（扫描）、裸 `OutlinedButton shape(12)`（重新扫描）、`Button+gold+height(46)`（只重建基线）、`OutlinedButton height(46)`（逐项过目）、`TextButton`（3 个报告行 + 弹窗）；另有裸 `Text+clickable` 的「重新检测」 | `:238` `:465` `:528` `:565` `:573` `:1166` `:1274` `:1361` `:1396` `:1133` |
| 2 | **说明文字 4 套**：`Caption`（13sp + 0.7 透明）、`Detail`（`bodySmall`）、裸 `Text(LqFont.Caption)`、裸 `Text(LqFont.Micro)` | `:1056` `:1078` `:497` `:1321` |
| 3 | **卡片 2 套**：`SettingsGroup`（16dp 圆角）与手搓 `Column(padding 16.dp)`；部分块（错误、报告）**根本没有容器**，直接飘在 F2F2F7 背景上 | `:211` `:441` `:523` `:1271` |
| 4 | **主色两套**：`TabulaColors.EyeGold`（主按钮 + 开关）与 `LqColor.AccentBlue`（链接、图标）。r260 刚把「生效态/链接唯一蓝」定为 `AccentBlue`，NAS 页没跟上 | `CollectionPages.kt:693`、`NasSyncScreen.kt:468` |
| 5 | **图标有无不一**：`SettingsItem` 有 32dp 圆角底图标块，三个报告行只有一行灰字，没有图标、没有右值、没有箭头，看起来像不可点的标签 | `SettingsScreen.kt:2239` vs `NasSyncScreen.kt:1271/1358/1392` |
| 6 | **分组标题不全**：「连接/备份范围/同步方向/自动扫描/后台周期扫描/清单与隔离区」有 `SectionHeader`，但「NAS 上的备份目录」卡、预览卡、结果卡、错误块都没有 | `:246` `:323` `:365` `:679` |
| 7 | **说明过长**：备份目录卡里那段「按月份归档是极空间后来才加的功能…」有 4 行；自动扫描 4 行；清单与隔离区 4 行；后台周期扫描 3 行 | `:455` `:339` `:707` `:431` |
| 8 | **表单无节奏**：6 个 `OutlinedTextField` 一路 10dp 排下来，label 浮在框内与值挤在一起，卡里又套框，两层容器 | `:1152–1164` |

> 注：第 7 条那段「按月份归档」是 2026-10-31 实测结论，**内容不能删**，只能换承载方式（收进「ⓘ 详情」）。

---

## 三、设计原则（对齐项目既有硬规矩）

1. **复用既有构件，不新造轮子**（HANDOFF §10 第 4 条）：`SectionHeader` / `SettingsGroup` / `SettingsItem` / `SettingsSwitchItem` / `CustomBottomSheet` / `OptionItem`。
2. **全部视觉参数走 token**：`LqColor`（AccentBlue / secondaryText）、`LqFont`（Micro/Caption/Body/Callout/Title）、`LqRadius`（Chip/Tile/Pill/Sheet）。页面里不再出现 `Color(0xFF...)` 字面量。
3. **不删功能，只改承载**：r252 的 NAS 内重复报告、抽样检测、历史积压都是已上线能力，一个都不下线，只从"裸文字"收进统一卡片。
4. **不动 ViewModel / 数据层 / 导航**（方案 A）：无数据迁移、无返回栈风险。
5. **深浅主题自动跟随**：不写死背景色，沿用 `LocalIsDarkTheme` + `SettingsGroup`。
6. **可验证**：视觉收敛写成纯函数/常量 + 单测钉住，不靠「看着差不多」。

---

## 四、三套信息架构方案（请拍板）

### 方案 A｜三区分层（推荐，改动最小）
保持单页，把 17 个平级块重排成 **4 个有标题的语义区**：

```
① 状态卡（首屏唯一焦点）
   ● 已连接 · lqshare/Backup/Albums
   上次扫描 今天 11:26 · 列 316 个目录
   [ 扫描并预览 ]                 ← 唯一主按钮

② 本轮结果（有结果才出现）
   StatusBanner：一句结论 + 可选动作（不再有裸红字）

③ 常用（SectionHeader + SettingsGroup，全部 SettingsItem）
   在图库中查看      隔离区 0 项   >
   同步历史报告      34 轮        >
   NAS 内重复文件    12 组 / 可释放 …  >
   抽样检测实况      已测 200 · 命中 63  >

④ 设置（SectionHeader + SettingsGroup）
   启用 NAS 同步                  [开关]   ← 1 行副标题
   同步设置（连接/范围/方向/自动扫描）  >    ← 展开或进二级区
   NAS 上的备份目录   /lqshare/Backup/Albums  ⓘ
```

- **加法为零、减法为主**：长说明收「ⓘ」，三个 `TextButton` 收进同一张卡，错误收进 `StatusBanner`。
- 代价：**只改 `NasSyncScreen.kt` 一个文件，约 250–350 行重排**；不动导航/状态/数据层；深浅各验一遍即可。
- 剩余不足：设置展开后仍是一长屏（但已有 6 个分组标题 + 折叠，比现状清楚）。

### 方案 B｜拆两页（最彻底）
- `NasSyncScreen` 主页 = 状态卡 + 扫描 + 结果 + 常用入口（**约 1 屏，不滚**）。
- 新增 `NasSettingsScreen` = 连接 / 备份范围 / 同步方向 / 自动扫描 / 后台周期扫描，6 组各有标题；顶栏齿轮或一行 `SettingsItem` 进入。
- 代价：**新增 Screen + 导航路由**（`AppScreen.kt`、`MainActivity.kt`），约 400–500 行；要回归返回栈、旋转、状态保存、深浅主题；风险中。
- 优点：心智最干净，以后加设置项不会再挤爆首页。

### 方案 C｜顶部双 Tab（概览 / 设置）
- 代价中等，但要处理 Tab 与滚动状态、切换时的状态保存。
- **不推荐**：Tab 常驻吃掉一行高度；「扫描结果」是动态内容，放 Tab 里不如常驻；且项目历史里用户对分段控件挑剔（§0.2 G2/G6 三轮返工）。

---

## 五、视觉统一清单（三套方案通用，8 条）

| # | 现在 | 改成 |
|---|---|---|
| 1 | 金色 `EyeGold` 主按钮 + 开关，蓝色 `AccentBlue` 链接 | 主色收敛成 1 个 token（**待拍板，见 §7**） |
| 2 | 6 种按钮写法 | **3 档**：`PrimaryAction`（50dp 实心）/ `SecondaryAction`（46dp 描边、neutral）/ `TextAction`（AccentBlue 文字）。写成共享 composable + 单测 |
| 3 | `SettingsGroup` 与手搓 `Column` 混用 | 一律 `SettingsGroup` + 16dp 内边距；**禁止裸 `Column` 直接放页面背景** |
| 4 | 4 套说明文字 | 唯一出口 `Caption`；≤2 行；长文改「ⓘ 详情」或二级页 |
| 5 | 3 个报告 `TextButton` | 统一 `SettingsItem`（图标 + 标题 + 右值 + 箭头），展开内容放同一张卡内 |
| 6 | 红色裸 `Text` + 散落的「重新扫描」 | `StatusBanner`（色点 + 一句主文案 + 一枚 `TextAction`） |
| 7 | 部分卡片没有分组标题 | 每个 `SettingsGroup` 前必有 `SectionHeader`；统一 `SectionTitle` 的上边距（`:1066` 注释已指出这个坑） |
| 8 | 6 个输入框一路平铺 | 按「服务器 / 凭据 / 路径」三小组，组内 8dp、组间 16dp + 小组标签；「重新检测」改 `TextAction` |

---

## 六、内容减法清单（"内容太多"的正解）

| 现在 | 改成 | 信息是否丢失 |
|---|---|---|
| 启用 NAS 同步下 3 行说明 | 1 行副标题 + ⓘ | 否 |
| 备份目录卡 4 行（含 4 行大段） | 2 行路径 + ⓘ 详情 | 否（实测结论原样保留在详情里） |
| 清单与隔离区下 4 行说明 | 删（二级页/目标页自带） | 否 |
| 自动扫描 4 行 / 后台 3 行说明 | 各 1 行 + ⓘ | 否 |
| 3 个报告 `TextButton` | 3 行 `SettingsItem` 收进一张「更多」卡 | 否 |
| 上次扫描 / 上次执行 两行散落小字 | 并入状态卡副行 | 否 |

**量化目标**：折叠态首屏平级块 **10 → 4**；展开态 **17 → 4 + 6 个有标题的组**。

---

## 七、拍板记录（三项已定，见文首「定稿口径」；以下保留原选项与代价备查）

1. **架构选哪套**：A 三区分层（推荐，1 个文件）/ B 拆两页（最干净，动导航）/ C 双 Tab（不推荐）。
2. **主色怎么定**：
   - ① 黄色保留，但升成 `LqColor.PrimaryAction` token（改动最小，跨页仍与 AccentBlue 并存）
   - ② 主按钮与开关全收 `AccentBlue`（与 r260 全 App 口径完全一致，视觉变化最大）
   - ③ 只把开关改蓝、主按钮保留黄（折中，但仍是两套色，不推荐）
3. **减法力度**：只做视觉统一 / 视觉统一 + 文案减法（推荐）/ 连功能入口一起精简 —— ⚠️ 第三项会动到已上线的 r252 报告与抽样检测，**我不会擅自下线，需你逐项点名**。

另有一处需确认：**「同步设置」展开区**是留在主页内联展开（现状），还是像方案 B 那样进独立页 —— 若选 A，我默认**内联展开但按三组加小标题**，不新增页面。

---

## 八、验收标准（可验证，不靠"看着差不多"）

- 折叠态首屏平级块 ≤ 5；页面内 **0 处裸 `Text` 当可点项**、0 处硬编码 `Color(0xFF…)`（token 定义处除外）。
- 按钮收敛到 3 档，新增单测钉住每档的 `height / containerColor / contentColor`。
- 次要文字对比度按项目已有 WCAG 算式测试 ≥ 4.5:1（`LqDesignTokensTest` 同款）。
- **模拟器浅色 + 深色各截一张**，与 `.shots/nas_sync_266_current_*.png` 并排比对；真机浅色补一张（不碰用户照片）。
- 功能零回归：扫描 / 预览 / 逐项放行 / 历史 / 隔离区跳转全在；**GATE 不低于 851/0/0/8**。
- 按项目七件套收尾：单测 → 抬版本 → spec 追加 → HANDOFF §4/§8 同步 → APK 到根目录 → `aapt2` 核对 → 深浅截图 → commit。

---

## 九、本轮实际做了什么

- ✅ 读交接：`docs/HANDOFF.md`（§0.1/§0.2/§10/§12）、`HANDOFF-存档-2026-11-07.md`、`.workbuddy/skills/liangqing-dev/SKILL.md`
- ✅ 安装 `multica-ai/andrej-karpathy-skills`（用户级，见下）
- ✅ 模拟器实测现状并存档 4 份证据
- ✅ 出本文档 + 可交互原型 `docs/nas-sync-redesign-prototype.html`
- ❌ **零 Kotlin 改动**、零版本改动、零 APK、零 HANDOFF/spec 改动

> 附：安装的技能是 **通用编码行为准则（Karpathy 四条：先想再写 / 简单优先 / 外科手术式改动 / 目标驱动可验证）**，不是 Android 专用技能。装在 `~/.workbuddy/skills/karpathy-guidelines/`，`description` 补了中文与 Android/Kotlin/Compose 触发词，原仓库 9 个文件的其余 8 个放在 `references/`。它会在写/改/审查代码时被加载，与项目已有的 `liangqing-dev` 规矩并存、不冲突。
