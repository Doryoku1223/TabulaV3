---
name: liangqing-dev
description: 两清（LiangQing）Android 相册整理 App 的开发交接与每轮出货门禁。仅当任务涉及「两清 / liangqing / 继续推进这个 app / 修报障 / 打 APK / 交接」时使用。
---

# 两清开发工作流（索引，不复制文档）

**唯一真相源**：`docs/HANDOFF.md`（现状、雷区、待办）与 `docs/superpowers/specs/*.md`（需求原文、按编号的轮次记录）。本文件只做索引；与文档冲突时以文档为准并回头修文档。

## 触发后先做
1. 分段读 HANDOFF 的 0.1 / 1 / 3.1 / 7.1 / 8 / 10 / 11 节（用 offset+limit，别整份灌进上下文）。
2. `git log --oneline -10`、`git status --short`；`aapt2 dump badging` 核对最新包版本。
3. 报障先取证：截图 + `uiautomator dump` 的 bounds + logcat；**没实测不许写「已修复」**。

## 硬规矩（一条都不能省）
- 纯个人/家用，不商用；NAS 账号密码绝不入仓库、不入日志、不进崩溃诊断导出。
- 真机用户照片一律不碰；模拟器 `emulator-5554` 连的是**真 NAS**，只允许只读扫描（PROPFIND），禁止执行/隔离/清空/删除。
- 真机操作前先确认前台是两清：`dumpsys activity activities | grep topResumedActivity`。
- **只有涉及 UI / 界面的改动**才需要浅色 + 深色各测一遍（`cmd uimode night no|yes` + force-stop 重启）；纯逻辑 / 数据 / 提示文案等**非 UI 改动不需要跑双主题**（用户 2026-11-04 23:04 口径）。用户明确说「我手动测试」时，本轮跳过实机 / 模拟器截图与双主题验收，**机器门禁（全量单测 + 打包 + dexdump + aapt2）照跑**，并在交接文档里把「待用户手动验」写清楚。
- 复用既有 UI 构件（`BatchActionBar` / `EmptyStateView` / `SwipeableViewerOverlay` / `SettingsItem`），不新造轮子。
- Kotlin 一律用 Edit 工具改，禁止 node replace 打补丁；改完立刻编译；签名区改动后 Read 回看。
- 全量单测每轮必跑（`--rerun-tasks`）；任务 UP-TO-DATE 等于没跑；XML 聚合数字才算数。
- `DeckScreen` 寄存器上限 255（当前基线 242）；门禁必须在 `assembleDebug --rerun-tasks` 的**全量 dex** 上量，增量会虚报 254。
- 版本只认 `aapt2 dump badging` 的包内输出，不信文件名或提交信息。
- 用户立的总原则：**准确性绝对优先于 token 消耗**；验证不设上限，宁可慢不可错。
- **跨页面一致性硬规矩（用户 2026-11-08 21:25 立）**：App 各处的**浏览页 / 详情页 / 宫格图 / 列表图**必须统一，**特别是回收站、手机图集、NAS 清单**；宫格与列表两种模式也要同能力同观感。新增或改动任一页面的能力（时间轴、顶部信息、回顶、多选/拖选、选中圈、批量条、筛选 Dock、查看器入口、返回键、主题 token 等）时，**必须同步检查其它同类页面并一并对齐**，不许只改一处就出货。**因数据模型 / 业务语义 / 安全红线而做不到统一的地方，必须先询问用户，不许擅自决定或默默跳过**；把「哪些已对齐、哪些做不到、为什么」写进方案与 spec。
- **对齐口径与量法（用户 2026-11-09 r307 拍板，硬性）**：顶栏 / 小字说「对齐」时默认指**可见笔画**，不是图标盒。Material 图标 path 各自带内缩（`ArrowBack` 4dp、`Close` 5dp、"⋯" 约 10dp），自绘 `ModeIcon` 只画 `iconSize × 0.83` 内盒；左右按钮盒尺寸不同时，两端 padding **必须做光学补偿**（数值可以不对称，视觉才对称，别为了「代码对称」改回同值）。要验「严丝合缝」，必须用 `screencap -p` 的真实截图像素量（可自写 `struct`+`zlib` PNG 解码 + 逐行 unfilter，浅色找暗像素 / 深色找亮像素）；**`uiautomator dump` 的 bounds 会被 Compose 最小触控区扩展干扰，量不了笔画**。跨图标没有统一笔画数值的页面属「做不到统一」，按上一条先问用户，不许擅自推广。
- **中文说明文字排版（用户 2026-11-09 r308 拍板，硬性）**：Compose 的 `TextAlign.Justify` **对中文无效**（只按词间空白拉伸，中文没空格），别以为写了 Justify 就两端对齐。要说「右边和图标对齐」，判据是**可见文字墨迹**，不是布局框（`uiautomator` 的 bounds 也量不了，必须 `screencap -p` + PNG 解码数像素）。实现走 `JustifySpacing` + `JustifiedNoteText`：非末行按余量均摊字距，**末行与单行短文案不拉伸**（用户拍板接受）。⚠️ 两个坑：① `TextLayoutResult.getLineRight−getLineLeft` 是行边界不是文字自然宽，必须每行单独 `measure(softWrap=false)`；② `bodySmall` 自带 `letterSpacing≈0.4sp`，拉伸量是**增量必须叠加**（`baseSp + 增量`），`style.copy` 覆盖会让文字更窄。放大字距会把末尾字裁掉，不可行。跨文案的短句页无法贴右边界，属「做不到统一」，先问用户。

## 每轮收尾七件套
1. 编译 + 全量单测 `BUILD SUCCESSFUL`
2. `app/build.gradle.kts` 的 `versionCode + 1` / `versionName` 递增
3. spec 追加一条（编号顺延）
4. HANDOFF 第 4 / 8 节同步
5. 全量 APK 复制到项目根目录：`两清-r<轮次>-<主题>-<versionName>.apk`，**旧包不删**
6. `aapt2 dump badging` 核对
7. `git add -A && git commit`（别带临时脚本 / 截图 / 测试图）

**一条命令跑机器门禁**：`bash .workbuddy/skills/liangqing-dev/gate.sh`（全量单测 + 打包 + XML 聚合 + 包内版本核对，输出一行 PASS/FAIL；`--fast` 只跑单测）。脚本不做的事按上面清单人工核对。

## 按需查（别提前读）
| 要查 | 去哪 |
|---|---|
| 环境路径 / adb serial / Windows 坑 | HANDOFF §2 |
| 构建命令 / 装机 / 七件套 | §3、§3.1 |
| 雷区（排序、下拉刷新形态、熔断、缓存、手势注入） | §0.1、§4 |
| 真机待验表 / 待办池 / 已知限制 | §8 |
| 验收 SOP / 双主题 / 模拟器与真机 | §9 |
| 与用户协作约定（反馈逐字琢磨、摊开选项） | §10 |
| 安全边界 / 允许的实验边界 | §11 |
| 需求原文与每轮细节 | spec 文件按编号 grep（如 `grep -n "^173\."`） |

## 沟通
中文；结论先行 + 证据；不用「应该/大概」；没实测直说没实测；一次报多条先枚举再动手；视觉参数或方案拿不准就摊开选项让用户拍板。
