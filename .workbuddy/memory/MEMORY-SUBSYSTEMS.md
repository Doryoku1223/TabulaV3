# 两清 · 子系统细则（从 MEMORY.md 拆出，动对应模块前必读）

## 通知 / 前台服务（r613）
- 前台服务类型决定通知长相：`mediaPlayback` 会渲染成播放器；纯展示一律 `specialUse`（+`FOREGROUND_SERVICE_SPECIAL_USE`+`PROPERTY_SPECIAL_USE_FGS_SUBTYPE`）。
- `MediaSession+MediaStyle` 不是通用胶囊：只 OPPO/一加/realme 渲染流体云（`supportsLiveCapsule()`）；小米焦点通知第三方调不了。
- 对外名**「整理进度提醒」**，不许写「模拟流体云」（`BatchProgressReminderTest`）。改通知必须真机下拉截图，点通知前先截图确认 y。

## 本地索引与搜索（r544–r558）
- 两库独立可重建：`ocr_index.db`（中文 OCR）、`vision_index.db`（400+ 类标签），与 NAS 索引分库。
- 范围=除视频外全部手机照片（`isScreenshot` 已删，护栏禁止再现），按 `dateTaken ?: dateModified` 倒序。
- 命中=文件名∪OCR∪场景标签；排序三档 文字(2)>场景(1)>仅文件名(0)，档内时间倒序；全库走 `PhotoSearchRanking`、相册内走 `buildAlbumPipeline.ordered`，**改一处同步另一处**。搜索态强制平铺。
- 中文场景过 `VisionQueryMap`（模型只产英文），映射不到不命中，召回只到 400 类粗粒度。
- 预算 `DEFAULT_BUDGET=300`/场景 200；两 ML Kit 串行；只在前台跑（`onStop` 挂起防 ANR）。
- 自动重跑：size 变；删照片清索引行（分批 500）；只有 MainActivity 传 `pruneMissing=true`（`PRUNE_MIN_TOTAL=100`）。NAS 两套都没有。
- 速度参考：2.7 万张，文字 ≈2.8 张/秒、场景 ≈7.5 张/秒、同跑 ≈4 张/秒。

## 账本（r594）
- `CleanupStatsStore` 两口径：总数（含历史）与日档（`CleanupLedger`，400 天）。**总数 ≥ 日档合计正常**，禁差值反推某天。本周从周一起算；只增不减；NAS 隔离也记账，字节只在零失败时记。
