---
name: liangqing-dev
description: 两清（LiangQing）Android 相册整理 App 的开发交接与每轮出货门禁。仅当任务涉及「两清 / liangqing / 继续推进这个 app / 修报障 / 打 APK / 交接」时使用。
---

# 两清开发工作流（索引，不复制文档）

> **要开多个 agent / 多会话并行改代码时，先读 `.workbuddy/skills/parallel-dispatch/SKILL.md`**。
> 那份文件里有派活模板、白名单边界、撞车处置和 worktree 用法 —— 不按它做会撞号、会把别人的半成品打进出货包。

**唯一真相源**：`docs/HANDOFF.md`（文首 §0–§4 = 现状 / 队列 / 坑 / 地图）、`docs/TODO.md`（待办记账）、
`docs/superpowers/specs/*.md`（需求原文、按编号的轮次记录）。本文件只做索引；与文档冲突时以文档为准并回头修文档。

## 新 agent 接手 30 秒自检（跨 agent 切换必做）
换 agent 会丢对话上下文，但**不会丢 git 仓库里的文件**。本文件、`gate.sh`、`tools/lq_*.py`、`docs/HANDOFF.md`、`.workbuddy/memory/` 都已入库且 `.gitignore` 明确放行；`.workbuddy-ai/`（本机智能体数据）与 `.shots/`（临时截图）不入库。
1. `git pull`；确认当前任务**打开的是同一个仓库目录**（WorkBuddy 会话按 cwd 登记）。
2. Read 本文件 + `docs/HANDOFF.md` **文首「🚨 换手第一屏」的 §0–§4**（唯一事实源：当场重量的版本 / 出货包 / GATE / 设备
   ＋ **未完成队列（§2）+ 五条坑（§3）+ 文档地图（§4）**）。队列以文首 §2 与 `docs/TODO.md` 为准；
   **§6 之后与 `## r9xx` 之外的历史章节只当背景**（r765 时代快照，绝大多数已销账）。
3. `python tools/lq_env.py check` 验证设备/版本/工具可用（**不传 `--device` 时自动选唯一在线设备**；只有一台就直接跑成功）。
   ⚠️ **别硬编码 `emulator-5554`** —— 那个 AVD 自 2026-12 起归另一个项目；r397 起判据级深浅截图都由真机做，
   模拟器只剩补充用途且 `-no-window -gpu guest` 曾 SIGSEGV exit 139。
4. 自动发现入口 `.codebuddy/skills/liangqing-handoff/SKILL.md`（官方项目级技能目录）只做转发，**不复制规则**；若客户端没自动注入技能，按上面第 2 条手动 Read 即可，这是 100% 生效的兜底路径。
5. 项目专有流程**不要**放 `~/.workbuddy/skills/`（用户级不随 git 走，跨设备要重装）。

## 触发后先做
1. 只读 HANDOFF 文首 **§0–§4**（`offset+limit`，别整份灌进上下文 —— 那个文件 5000+ 行）。
   要复现某次修复的判据，再 `grep -n "^## r9" docs/HANDOFF.md` 定点读对应小节。
2. `git log --oneline -10`、`git status --short`；`aapt2 dump badging` 核对最新包版本。
3. 报障先取证：截图 + `uiautomator dump` 的 bounds + logcat；**没实测不许写「已修复」**。

## 硬规矩（一条都不能省）
- 纯个人/家用，不商用；NAS 账号密码绝不入仓库、不入日志、不进崩溃诊断导出。
- 真机用户照片一律不碰；模拟器连的是**真 NAS**，只允许只读扫描（PROPFIND），禁止执行/隔离/清空/删除。
  ⚠️ `emulator-5554` 的 AVD（`tdashcam_phone`）自 2026-12 起**归另一个项目用**，别抢屏 / 别重开 / 别当成两清的 bug。
- 真机操作前先确认前台是两清：`dumpsys activity activities | grep topResumedActivity`。
- **只有涉及 UI / 界面的改动**才需要浅色 + 深色各测一遍（`cmd uimode night no|yes` + force-stop 重启）；纯逻辑 / 数据 / 提示文案等**非 UI 改动不需要跑双主题**（用户 2026-11-04 23:04 口径）。用户明确说「我手动测试」时，本轮跳过实机 / 模拟器截图与双主题验收，**机器门禁（全量单测 + 打包 + dexdump + aapt2）照跑**，并在交接文档里把「待用户手动验」写清楚。
- 复用既有 UI 构件（`BatchActionBar` / `EmptyStateView` / `SwipeableViewerOverlay` / `SettingsItem`），不新造轮子。
- Kotlin 一律用 Edit 工具改，禁止 node replace 打补丁；改完立刻编译；签名区改动后 Read 回看。
- 全量单测每轮必跑（`--rerun-tasks`）；任务 UP-TO-DATE 等于没跑；XML 聚合数字才算数。
- dex 红线 **255（单方法寄存器数）**；r958 全量实测 **20 个 dex、最高 207（`NasDeckScreenKt`，`tools/lq_ship.py` 输出为准）**。门禁必须在 `assembleDebug --rerun-tasks` 的**全量 dex** 上量，增量会虚报。
- 版本只认 `aapt2 dump badging` 的包内输出，不信文件名或提交信息。
- 用户立的总原则：**准确性绝对优先于 token 消耗**；验证不设上限，宁可慢不可错。但（用户 2026-11-09 21:3x 补充）**不重复验证已确认的事实、不重复造轮子**：固定动作一律走 `tools/lq_*.py`，一次取证多处复用；省 token 靠「判据一次钉死 + 脚本化」，**不靠砍证据**。
- **判据先钉死（用户 2026-11-09 21:3x 立，省 token 最有效的一条）**：接到对齐 / 报障类需求，开工前先用一句话确认「用户看的是哪一层」——可见文字墨迹 / 可见笔画 / 图标盒 / 布局框，并**当场量一次给他看**。r306→r307→r308 连续三轮返工，就是判据逐层下沉（布局框→图标盒→可见笔画→可见文字墨迹）造成的；每省一步确认就多赔一整轮出货。判据与所有取舍（方案 / 范围 / 例外）**合并到一次 `AskUserQuestion` 问完**（最多 4 问），不许分两轮挤牙膏。
- **跨页面一致性硬规矩（用户 2026-11-08 21:25 立）**：App 各处的**浏览页 / 详情页 / 宫格图 / 列表图**必须统一，**特别是回收站、手机图集、NAS 清单**；宫格与列表两种模式也要同能力同观感。新增或改动任一页面的能力（时间轴、顶部信息、回顶、多选/拖选、选中圈、批量条、筛选 Dock、查看器入口、返回键、主题 token 等）时，**必须同步检查其它同类页面并一并对齐**，不许只改一处就出货。**因数据模型 / 业务语义 / 安全红线而做不到统一的地方，必须先询问用户，不许擅自决定或默默跳过**；把「哪些已对齐、哪些做不到、为什么」写进方案与 spec。
- **对齐口径与量法（用户 2026-11-09 r307 拍板，硬性）**：顶栏 / 小字说「对齐」时默认指**可见笔画**，不是图标盒。Material 图标 path 各自带内缩（`ArrowBack` 4dp、`Close` 5dp、"⋯" 约 10dp），自绘 `ModeIcon` 只画 `iconSize × 0.83` 内盒；左右按钮盒尺寸不同时，两端 padding **必须做光学补偿**（数值可以不对称，视觉才对称，别为了「代码对称」改回同值）。要验「严丝合缝」，必须用 `screencap -p` 的真实截图像素量（可自写 `struct`+`zlib` PNG 解码 + 逐行 unfilter，浅色找暗像素 / 深色找亮像素）；**`uiautomator dump` 的 bounds 会被 Compose 最小触控区扩展干扰，量不了笔画**。跨图标没有统一笔画数值的页面属「做不到统一」，按上一条先问用户，不许擅自推广。
- **中文说明文字排版（用户 2026-11-09 r308 拍板，硬性）**：Compose 的 `TextAlign.Justify` **对中文无效**（只按词间空白拉伸，中文没空格），别以为写了 Justify 就两端对齐。要说「右边和图标对齐」，判据是**可见文字墨迹**，不是布局框（`uiautomator` 的 bounds 也量不了，必须 `screencap -p` + PNG 解码数像素）。实现走 `JustifySpacing` + `JustifiedNoteText`：非末行按余量均摊字距，**末行与单行短文案不拉伸**（用户拍板接受）。⚠️ 两个坑：① `TextLayoutResult.getLineRight−getLineLeft` 是行边界不是文字自然宽，必须每行单独 `measure(softWrap=false)`；② `bodySmall` 自带 `letterSpacing≈0.4sp`，拉伸量是**增量必须叠加**（`baseSp + 增量`），`style.copy` 覆盖会让文字更窄。放大字距会把末尾字裁掉，不可行。跨文案的短句页无法贴右边界，属「做不到统一」，先问用户。

- **文案与分割线的两档口径（用户 2026-11-16 r554/r555 拍板，硬性）**：卡片内**无图标**的分组一律用 `GlassCardDivider`（左右各 16dp，与卡片内 16dp 内容对齐）；`Divider(startPadding = 52.dp)` 那版**只给带图标的设置项**，套到纯文字卡片上会左端缺一截、右端贴边（用户报「两条不完整的横杠」）。说明小字透明度只留两档：**0.7 正文说明 / 0.5 页脚次要**，0.25/0.3/0.4 只用于禁用态与图标。**多行说明段落一律 `JustifiedNoteText`**（单行行为等价，可放心全量替换）；居中短句不做两端对齐。

- **索引与搜索口径（用户 2026-11-16 r555/r556/r558 拍板，硬性）**：
  - **两套独立缓存库**：`ocr_index.db`（ML Kit 中文 OCR，索引范围＝**除视频外全部手机照片**，按 `dateTaken ?: dateModified` 倒序，最近优先）与 `vision_index.db`（ML Kit 图像标签 400+ 类）。旧口径「只截图」作废，`OcrIndexer` 里不许再出现 `isScreenshot`（有源码级护栏）。
  - **两个搜索入口语义不同**：图库顶栏放大镜 → `PhotoSearchScreen` 全库搜（结果按相册分组）；相册内搜索框仍只过滤当前相册。
  - **排序三档**：照片文字(2) > 场景标签(1) > 只有文件名(0)，档内按拍摄时间倒序。全库走 `PhotoSearchRanking`，相册内走 `buildAlbumPipeline` 的 `ordered`，**两处必须同步改**。搜索态强制平铺（`groupPeriod = NONE`，Dock 隐藏「分组」），否则同月被切成两段会冒出重复组头。
  - **中文搜场景必须过 `VisionQueryMap`**（模型只产出英文）；映射不到就**不命中**，不许拿不相干标签凑数。召回只到 400 类粗粒度（河流/海/山/猫狗/车/食物/建筑），细粒度做不到。
  - **索引自维护两道防误删**：只有拿完整图库的 `MainActivity` 可传 `pruneMissing = true`（相册页护栏断言源码里不许出现）；`PRUNE_MIN_TOTAL = 100` 兜底；删行分批 500（SQLite 变量上限 999）。照片 `size` 变了会自动重跑。
  - **两个 ML Kit 任务串行跑**（OCR 之后才跑场景），并发会让真机明显发热。NAS 两套都没有识别，只搜文件名。

- **确认框唯一入口（用户 2026-11-11 r400 拍板，硬性）**：全 App 的确认框一律调 `ui/components/LqConfirmDialog.kt`（居中标题/正文 + 两个等宽胶囊按钮，危险动作 `isDestructive=true` 走红）。**不许再 new Material `AlertDialog` 当确认框、也不许复活旧 `TabulaDialog`** —— 这条由 `LqConfirmDialogOnlyTest` 四条静态断言钉死（组件唯一实现 / 回收站 3 处 / 相册 2 处且无 `material3.AlertDialog` / 整理范围页 1 处）。允许的例外只有两个，且已写进测试注释：`MainActivity` 的 NAS 镜像删除警示框（危险图标 + 多段红线说明）、`DuplicateListScreen` 的「已处理记录」（展示型列表）。另外：**弹层不接 `PhysicalLiquidGlass` 七层质感**（拍板理由：背后是 70% 黑遮罩，无内容可采，加高光只会让 320dp 小卡片显脏并吃掉文字对比度），只走 `lqSheetColor` 底色。

- **拍板一律做成选择题（用户 2026-11-10 19:5x 立，硬性）**：任何需要用户决定的事（方案 / 范围 / 取舍 / 例外 / 是否开工 / 是否销账 / 颜色与观感 / 是否授权真机操作），一律用 `AskUserQuestion` 出**选择题**，不许开放式提问、不许代选、不许先斩后奏。每个选项必须带**详细解释**（这条具体做什么、影响面涉及哪些页面、代价与工作量、风险、为什么这样），并明确标注**推荐项**（放第一个、标签带「（推荐）」）。相关取舍**一次问完**（最多 4 问），别分轮挤牙膏。用户答完才动代码；答之前只做只读取证与方案准备。选项里的数字必须当场重量，别抄 HANDOFF 旧值。

## 每轮收尾：轻量五步（用户 2026-11-09 21:3x 拍板取代原「七件套」）
1. **一次全量门禁**：`bash .workbuddy/skills/liangqing-dev/gate.sh`（全量单测 + 打包 + XML 聚合 + 包内版本核对）。
   调试阶段只用 `cmd //c ".\\gradlew.bat :app:assembleDebug --console=plain"` 增量打包（约 40s）；**砍掉单独的 `gate.sh --fast`**，最后只跑一次全量。
2. **产物三件套（一条命令）**：`python tools/lq_ship.py --name "<APK 名>"` ⇒ 复制 APK 到根目录（旧包不删）+ `aapt2` 核对 + 全量 dex `dexdump` 汇总（r958 为 20 个）+ 清理临时大文件。
3. **文档瘦身**：spec 每轮**≤20 行**（只记需求原文 / 判据 / 实测数字 / 踩坑 / 遗留，不复制提交信息）；
   HANDOFF 只改**文首 §0–§2 里过期的数字与会话状态**（**只在前 40 行按行替换、禁跨段正则**，
   改完 `git diff --numstat` 核删除行数）＋**新增 `## r<号>` 小节**（验收数据、被推翻的旧结论、
   下一步复验清单放这里）；`docs/TODO.md` 把做完的条目改 ✅ 并注明轮次（**不许删行**）。
   **换 agent 前必须把未完成队列写进文首 §2**（用户 2026-11-13 22:4x 要求，r488 落地）；出货轮同步订正快照里所有数字。
   MEMORY 日报一条；SKILL 只有新规则才动。
4. **一次 commit**：`git add -A && git commit`。**取消「回填 HEAD 号」的第二次 docs commit** —— 提交号一律 `git log` 动态取，不写死在文档里。commit message **≤10 行**，细节交给 spec。
5. 别带临时脚本 / 截图 / 测试图（`.shots/` 已被 gitignore）。

**不能砍**（安全与准确性底线）：先重量再动手、数字是快照引用前当场重量、UI 改动跑浅+深双主题、像素级证据、
dexdump 255 红线、aapt2 包内版本、旧 APK 不删、NAS 凭据不 cat、真机只装不点 UI（除非用户在场授权）、绝不 `-wipe-data`、
「做不到统一先问用户」。

## 常驻脚本（别再每轮重写 heredoc）
| 脚本 | 作用 |
|---|---|
| `tools/lq_probe.py` | 导航进页 + `screencap` + `uiautomator dump` + PNG 解码逐像素量墨迹。参数 `--device --page --dark --no-nav --shot`。深浅都支持，输出关键 bounds 与左右缘 px/dp |
| `tools/lq_env.py` | 环境与验收辅助：`check`（设备/版本/前台/主题/FATAL/ANR 一次读完）、`theme LIGHT\|DARK`（改 `tabula_prefs.xml` 并重启）、`mdns` |
| `tools/lq_ship.py` | 产物三件套：APK 复制 + `aapt2` + 18 dex `dexdump` 汇总 + 临时大文件清理 |

⚠️ 三个脚本是**常驻工具，入库**；`.shots/` 是一次性截图/中间产物，不入库。

## 按需查（别提前读）
| 要查 | 去哪 |
|---|---|
| 环境路径 / adb serial / Windows 坑 | `.workbuddy/memory/MEMORY.md`「设备与 adb」一节 |
| 构建 / 门禁 / 装机 / 出货命令 | HANDOFF 文首 **§1「常用命令」** |
| 代码分层 / 抽状态持有者 / 新增控件 | `docs/ARCHITECTURE-BLOCKS.md`（**§6.5 一致性台账**） |
| 换界面 / 加新风格 | `docs/ARCHITECTURE-UI.md` |
| 手势 / 弹层 / 死区判据 | HANDOFF §3 + `MEMORY-SUBSYSTEMS.md` |
| 待办 / 未验项 | `docs/TODO.md` + HANDOFF 文首 §2 |
| 某次修复的判据与实测数字 | `grep -n "^## r9" docs/HANDOFF.md` 后的对应小节 |
| 需求原文与每轮细节 | `docs/superpowers/specs/*.md` 按编号 grep（如 `grep -n "^173\."`） |

## 沟通
中文；结论先行 + 证据；不用「应该/大概」；没实测直说没实测；一次报多条先枚举再动手；视觉参数或方案拿不准就摊开选项让用户拍板。
