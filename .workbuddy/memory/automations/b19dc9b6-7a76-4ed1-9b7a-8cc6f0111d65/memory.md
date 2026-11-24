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
