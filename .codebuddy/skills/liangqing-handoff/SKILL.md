---
name: liangqing-handoff
description: 两清（LiangQing）Android 相册整理项目的接手入口。当任务涉及「两清 / liangqing / 继续推进这个 app / 修报障 / 打 APK / 交接 / 多 agent 切换」时先加载本技能，它会指向项目真正的规则与常驻工具。
---

# 两清项目 · 接手入口（转发，不复制规则）

本文件只负责让 WorkBuddy / CodeBuddy 的**项目级技能扫描**能发现两清项目
（官方项目级技能目录为 `.codebuddy/skills/<name>/SKILL.md`，可随 git 共享）。
**唯一真相源不在这里，别在此维护第二份规则**，避免两份漂移。

1. 必读 `.workbuddy/skills/liangqing-dev/SKILL.md`：硬规矩、判据先钉死、轻量五步、常驻工具清单、按需查表。
2. 必读 `docs/HANDOFF.md` **文首「🚨 换手第一屏」§0–§4**（现状 / 唯一队列 / 五条坑 / 文档地图）；
   要复现某次修复再用 `grep -n "^## r9" docs/HANDOFF.md` 定点读。**§6 之后的历史章节不要当现状读。**
3. 先跑一次 `python tools/lq_env.py check`（**不传 `--device`：会自动选唯一在线设备**，当前就是小米 14；
   设备不在线时它会直接报错让你 `python tools/lq_env.py mdns` 现取端口。**别指向 `emulator-5554`** ——
   那个 AVD 自 2026-12 起归另一个项目），再动手。
4. 常驻工具（都在仓库里、随 git 走）：
   - `tools/lq_probe.py` 导航 + 截图 + dump + 逐像素量墨迹
   - `tools/lq_env.py` `mdns` / `check` / `theme` / `ui`
   - `tools/lq_ship.py` APK 复制 + aapt2 + 全量 dex dexdump（当前 20 个）+ 清理
   - `tools/lq_u2.py` U2 进图库页卡顿专项（`start` / `stop` / `peek`）
   - `.workbuddy/skills/liangqing-dev/gate.sh` 机器门禁
5. **换设备 / 换 agent 的前提**：先 `git pull`，并用**同一个仓库目录**打开任务
   （WorkBuddy 会话按 cwd 登记上下文），否则读不到本项目的 skill、记忆与脚本。
6. 不依赖自动加载：即使本技能没被注入，任何接手 agent 都应主动 Read 上面第 1、2 条，
   这是 100% 生效的兜底路径。
