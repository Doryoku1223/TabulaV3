# Compose Compiler Metrics 启用做法（两清项目）

> r533（审查优化④产出）：评估结论 = 启用需改 app/build.gradle.kts 的编译参数并
> 让全仓重新编译（K2 下参数形态与 K1 不同），且产物是给「排查重组热点」用的
> 一次性诊断——**不适合常驻**。本文档记录按需启用的完整做法，用时照抄即可。

## 背景

- 项目用 Kotlin 2.x + Compose Compiler Gradle Plugin（`org.jetbrains.kotlin.plugin.compose`）。
- K2 时代 metrics 不再走 `freeCompilerArgs` 的 `-P plugin:...` 旧参数，而是
  **compose compiler gradle plugin 的 DSL**。

## 按需启用步骤

1. `app/build.gradle.kts` 的 `composeCompiler { }` 块（plugin 已应用则该块可加）：

```kotlin
composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose_metrics")
    metricsDestination = layout.buildDirectory.dir("compose_metrics")
}
```

2. 跑一次全量编译：`./gradlew.bat assembleDebug`（全仓重编译，约 2-4 分钟）。

3. 产物在 `app/build/compose_metrics/`：
   - `*-composables.txt`：每个 composable 的 skippable/restartable/参数稳定性——
     **排查重组热点看这个**（`skippable=0` 且参数频繁变的函数是嫌疑）。
   - `*-classes.txt` / `*.csv`：类级统计。

4. **用完即撤**：把 `composeCompiler { }` 块注释掉再提交（metrics 开着会拖慢每次
   编译并产生大量产物文件）。U2（图库进浏览页卡顿）若要再查，按本节临时启用。

## 已知结论（勿重查）

- U2 三轮诊断（r347/r349/r357）：仅冷启动后首次进图库页的一次性 draw 尖峰，
  记为已知限制（用户拍板不销账）；业务侧异步链/traversal/降载均已排除。
- 本项目 skippable 率的大头风险在 `List<ImageFile>` 参数（unstable）——若 metrics
  显示大面积不可跳过，优先考虑 `@Immutable` 标注 data class 而非改传参方式。

## r538 实测结论（2026-11-16，全仓一轮）

- 全仓 346 个 composable：**297 skippable（86%）**；49 个非跳过的几乎全是
  `remember*` 状态辅助函数（rememberNasLiveResolver / nasSyncViewModel /
  rememberAppPreferences / rememberGenieAnimationController 等）与颜色计算函数——
  它们本就不是可跳过组件，不可跳过无实际影响。
- **结论：无重组热点需要修复**——U2 已知限制（冷启动首帧 draw 尖峰）与 skippable
  无关，勿再按本报告开专项。
- 本轮 composeCompiler 块已按本文档「用完即撤」原则移除。
