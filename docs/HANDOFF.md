3**✅ r312（夜间轮 1，2026-11-10）：FilterChipMenu 死代码清理（遗留销账），282 / 0.54.34 未抬版本**
- r278 筛选 Dock 上线后 `FilterChipMenu` 零调用（HANDOFF 一直挂账）。考古：全仓只有定义与注释引用；`optionLabel` 只被它自己用；`OptionItem`/`CustomBottomSheet` 别处仍有用户，保留。
- 删 69 行 + 3 个孤儿 import；`CollectionFiltersTest.durationBucketOptionLabelsAreChinese` 改钉 `DurationBucket.label` 本身（Dock 直接读枚举 label 渲染，分支漏配结构上不可能）。
- GATE PASS **962/0/0/8**、aapt2 **282/0.54.34**（未抬版本：纯删除零行为变化）。

. **现在在哪**：**282 / 0.54.34-liangqing**，GATE **962/0/0/8**，模拟器装 282；**真机装 281，282 未装（无线调试又掉线）**。最新一轮 **r311 修掉用户复测实锤的「相册删除→刷新→复活」**：相册页重建 albumImages 的两条路（DB 映射 + queryImageFromUri 直查 MediaStore）都没过回收站过滤，现加 `recycledKeys` 参数 + 重建后 `RecycleVisibility.hide` + keys 触发重过滤。模拟器端到端实测：删 3 张→刷新→不复活→冷启动仍隐藏→FATAL 0。细节 §0.1 + §13，欠账 §0.2 + §8。**等用户复测**。