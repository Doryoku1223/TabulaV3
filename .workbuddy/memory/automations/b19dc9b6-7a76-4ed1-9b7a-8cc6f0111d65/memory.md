# 夜间巡检自动任务 · 执行记录

## r795（2026-11-25 01:2x–01:5x）
- 做了什么：备用机在线后一次拍完 720dp 目视（图库宫格/NAS 独有/隔离区/设置页/搜索结果），并修掉宽屏最后三个缺口：重复对比页加 wideSideGutter、回收站与搜索页宫格改 photoGridColumns(3)。
- 结果：出货 622 / 0.61.34，GATE 1455/0/8 + detekt0 + lint 0E/40W，dex 203 PASS；commit 6dbfd2f7（未 push）。真机复核：重复页卡片左缘 90px/右缘 990px 对称、路径折 2 行、三按钮单行；搜索「Screenshot」结果 4 列。
- 判定关闭：回收站已是「0 项」（r791 还原完），用户清单第 3 条关闭；但回收站无素材 ⇒ 4 列只有代码+护栏证据。
- 判定「做不了」：U2（主手机离线）、HDR 方签/B13 实况（无素材）、备用机熔断（NasClient 无 PUT，需用户备份，阈值不上调）。
- 新坑：三星「助手浮动菜单」按钮固定在右侧 y≈1334px，压住「隔离区」瓦片右半，点它弹系统菜单 ⇒ 点瓦片文字标签或左半。
- 下一轮：宽屏队列已清空；若主手机在线优先 U2 gfxinfo 采样（tools/lq_u2.py），否则转纯代码/文档（如 ImmutableList 试点铺开的叶子清单、或 §五 重组计数实测）。

## r793（2026-11-24 23:5x–次日 00:2x）
- 做了什么：把工作区里未提交的 r793（GlassShape 圆角令牌 + 最后一个裸 OutlinedButton 迁 LqButton + r794 ImmutableList 试点）验证出货；另补 4 页宽屏漏页补白（NAS 同步/本地索引/最大20张/其他图集）+ 双主题牌堆顶栏 720dp 目视。
- 结果：出货 620 / 0.61.32，GATE 1454/0/8 + detekt0 + lint 0E，dex 203 PASS；commit d1da4d7e / d20afd6f（未 push）。
- 判定「做不了」：U2 卡顿（主手机不在线，devices 空 + mdns 无）、HDR 方签与 B13 实况（备用机无 HDR/实况素材）、备用机熔断（NasClient 无上传能力，需用户手动备份，阈值不上调）。
- 新技巧：备用机三星「意外触摸保护」遮罩（UnintentionalLcdOn）吃所有点击，swipe/改设置全无效 ⇒ 唯一解 keyevent26 熄屏+亮屏+dismiss-keyguard；先 screen_off_timeout 设最大防反复。判页面用 dump 文本，别信单张 screencap。
- 下一轮：①主手机若在线先补 U2 gfxinfo 采样；②其他图集/最大20张 720dp 目视；③重复对比页宽屏（LazyColumn 行 12dp 无补白）；④回收站 3 列网格在 720dp 是否该按 photoGridColumns 加列。

## r796（2026-11-25 02:4x–03:0x）
- 做了什么：备用机锁屏（有凭据，adb 解不开、screencap 返回 0 字节）⇒ 判设备不可用，改模拟器 720dp 补双主题目视（设置/统计/牌堆顶栏 + 整理范围时间页）；代码侧修两处真漏页（NasHistoryScreen、DuplicateListScreen 已处理记录），并把宽屏护栏从人工白名单升级为「枚举全部 *Screen.kt，未登记即红」。
- 结果：出货 623 / 0.61.35，GATE 1456/0/8 + detekt0 + lint 0E/40W，dex 203 PASS；commit 见 git log（未 push）。实测：设置/统计卡片 98..981px（左 65dp/右 66dp）、牌堆顶栏 178 / 904（差 2px）。
- 判定：U2（主手机离线）、B13 实况 / HDR 方签（备用机无素材）、备用机熔断（NasClient 无 PUT，阈值不动）仍做不了。
- 新坑：备用机 4 小时后真的锁上且要凭据；截图 0 字节 = 先怀疑锁屏；早先误把备用机 density 设成 240，收尾已改回 540。
- 下一轮：模拟器路线可复用（-no-window + 推图 + density 240）；若备用机仍锁着就继续纯代码/文档，或补「模拟器 720dp 四清单宫格」证据。

## r798（2026-11-25 04:0x–04:2x）
- 做了什么：备用机第二次锁屏（判据修正：0 字节截图不是证据，要看 mDreamingLockscreen + deviceLocked=1）⇒ 设备分支；代码侧把 r797 留的「角标第二份实现」收口（AlbumView 改调 rememberImageBadges，删 32 行副本），宽屏复查三条口径全量扫过判「无新漏页」并写下两处「看着像漏页但不改」的理由；给 MotionPhotoPlayer 加 gen/elapsedRealtime 时序日志为 B13 取证。
- 结果：出货 625 / 0.61.37，GATE 1459/0/8 + detekt0 + lint 0E/40W+4I，dex PASS 203；commit 24c5f9bd（未 push）。清理设备 /sdcard 根 25 个历史测试残留。
- 判定「做不了」：宽屏/双主题目视（设备锁着，且前期已拍过）、HDR 方签与 B13 实况复现（无素材+无设备）、备用机熔断（NasClient 无 PUT）、U2（主手机离线）。回收站 2 张已在上轮关闭。
- 下一轮：设备若仍锁着 ⇒ 改 AlbumDialogs `existingAlbumNames` 的 remember+ImmutableList（先只改 AlbumView/DeckGalleryGrid 两处，DeckScreen 那处留到有设备）；设备在线 ⇒ 先 `logcat -s MotionPhotoPlayer` 抓 B13 时序。

## r799（2026-11-25 05:1x–05:5x）
- 做了什么：备用机第三次安全锁屏（deviceLocked=1 / secure=true / screencap 全黑且 0 字节）⇒ 判设备不可用、对设备零修改，转纯代码：①熔断文案改口（原文案让用户「先跑一次备份」，但 NasClient 无 PUT，用户找不到入口）②AlbumEditDialog 名字列表改 ImmutableList + 两处 remember + 修 remember key 漏 existingAlbumNames ③抓到宽屏护栏钉在零引用死件 DraggableAlbumsGrid.kt 上（r784 的「窄屏2/宽屏3列」视觉上从未生效）。
- 结果：出货 626 / 0.61.38，GATE 1461/0/8 + detekt0 + lint 0E/40W，dex PASS 203；commit 6cde313b + 9a9150bb（未 push）。另按要求把 MEMORY.md 去重压缩并拆出 MEMORY-SUBSYSTEMS.md。
- 判定「做不了」：720dp 目视补齐 / 双主题复拍 / 回收站复核（设备锁屏）、手机独有牌堆下滑归类与隔离区回执（要设备）、HDR 方签与 B13（无素材）、U2（主手机离线）、备用机熔断（需用户手动备份，阈值不动）。
- 教训：①lint baseline 压住的问题挪了行号就翻出来报错（本次 ComposableParamOrder），真修不吸收；②护栏要钉真文件，钉死文件=假安全感。
- 下一轮：设备仍锁 ⇒ 把「图集网格列数要不要真响应式（窄屏3→2）」「DraggableAlbumsGrid.kt 死件删不删」写成选择题交付；设备在线 ⇒ 先补 DeckScreen 那处 remember + 抓 B13 时序。

## r800（2026-11-25 06:34–07:4x）
- 做了什么：备用机第 4 次锁屏 ⇒ 转模拟器 720dp，补掉三处弹层宽屏缺口：①AlbumEditDialog 卡片 672dp→360dp（令牌 dialogCardMaxWidth）②FolderPickerDialog 整页式弹窗加 wideSideGutter ③**须知页 720dp 首启死锁**（`maxScroll>0` 判据在一屏装得下时永假 ⇒ 按钮永久灰着）。
- 证据：改前后像素量宽 1008px(672.0dp)/540px(360.0dp)，深色同；须知页改前 7 次上滑 dump bounds 不变、改后按钮立刻可点，411dp 对照仍须滚到底。
- 结果：628 / 0.61.40，GATE 1468/0/8 + detekt0 + lint 0E/40W，dex 203 PASS，md5 46d62c29…；commit 72cf196a + 2c4b44aa（未 push）。
- ⚠️ 本轮最大的坑是**运维**：另一巡检进程把我在途改动当"上轮被打断"接手提交并出货（627/628 共 3 个包、HANDOFF 小节号重复）。已在 HANDOFF §0.62-补 与 MEMORY「协作」里写入判据：先看 `git log -1` 时间是否晚于本轮开始。
- 顺带：MEMORY.md 17.1KB→10.9KB（页面/隔离区/NAS 口径迁入 MEMORY-SUBSYSTEMS.md），解决注入截断。
- 仍做不了：U2（要占主手机屏幕，前台是 WorkBuddy）、牌堆下滑归类与隔离区回执（需设备）、HDR 方签/B13（缺素材）、熔断（需用户手动备份，阈值不动）、备份范围弹窗目视（入口会改同步范围，主动放弃）。
