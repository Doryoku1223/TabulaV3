# 液态玻璃 · GitHub 上游调研参考卡（2026-11-12 / r431）

> 用途：本项目手写 Canvas 玻璃（`LiquidGlass.kt` / `PhysicalLiquidGlass.kt` / `BackdropLiquidGlass.kt` / `GlassControls.kt`）已真机验收（r426 八项 PASS）。本文只记**上游库/技能的正确用法与红线**，供以后重启「真背景折射」路线时照做。当前工程**不依赖任何第三方玻璃库**。

## 1. 上游项目（GitHub 核实，2026-11-12）

| 项目 | 现状 | 与本项目关系 |
|---|---|---|
| `Kyant0/AndroidLiquidGlass`（Backdrop） | 4.6k stars / 372 forks，**最新 2.0.1（2026-08-26）**，Compose Multiplatform，MIT 系 | r427 引入的是 **1.0.4**（旧版）。本次闪退根因由它的官方 FAQ 实锤 |
| `MeyouOSS/AndroidLiquidGlass` | 同作者的 alpha 分支，JitPack `com.github.Kyant0:AndroidLiquidGlass:<version>`，README 明写「alpha stage, every API may be changed」 | 提供了 `SDK_INT >= TIRAMISU(33)` 守卫的完整示例，可作为合规模板 |
| `hamen/compose_skill` | MIT，`compose-agent` 4.4.0 / `jetpack-compose-audit` 4.3.2（2026-07-07） | 写 Compose 时防性能/稳定性回归；已装 `compose-agent` |
| `new-silvermoon/awesome-android-agent-skills` | Apache-2.0，17 个技能 | 已装 `android-emulator-skill` + `compose-performance-audit` |

安装产物在 `.workbuddy/skills/`（随 git 走），各目录内附上游 `LICENSE`。安全审查：全量扫描无网络拉取 / 凭据读取 / 破坏性指令，命中的 `Authorization token`、`CACHE_PASS` 等均为文档示例。

## 2. 🔴 崩溃红线：backdrop 自引用循环（本次闪退根因）

上游 FAQ 原文：「**Why did it crash?** If you get crash: `Fatal signal 11 (SIGSEGV), code 2 (SEGV_ACCERR), fault addr 0x__ in tid __ (RenderThread)`」。

官方 `glass-bottom-sheet` 教程给出的 **WRONG** 结构：

```
val bottomSheetBackdrop = rememberLayerBackdrop()
Column(Modifier.layerBackdrop(bottomSheetBackdrop).drawBackdrop()) {
    Box(Modifier.drawBackdrop(backdrop = bottomSheetBackdrop))   // 子节点又采样同一个 backdrop
}
```

原因（官方逐字）：`layerBackdrop` 会把内容画进 backdrop，而内容又会画 backdrop ⇒ **it's a loop**，RenderThread 直接 SIGSEGV。

**CORRECT** 结构：用 `exportedBackdrop`，它会跳过绘制内容本身：

```
Column(Modifier.drawBackdrop(backdrop = backdrop, exportedBackdrop = bottomSheetBackdrop)) {
    Box(Modifier.drawBackdrop(backdrop = bottomSheetBackdrop))
}
```

或者按 `MeyouOSS` 的兄弟节点结构（背景层与玻璃层平级，绝不嵌套）：

```
val backdrop = rememberLayerBackdrop(backgroundColor = Color.White)
Box {
    Box(Modifier.backdrop(backdrop))            // 只画背景内容
    Box(Modifier.drawBackdrop(backdrop) {      // 玻璃是兄弟节点，不在 layerBackdrop 子树里
        shape = CircleShape
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            saturation(); blur(2f.dp); refraction(...)
        }
    })
}
```

r427 的 `GlassLibraryPoc.kt` 把 `.layerBackdrop(backdrop)` 挂在父 Box、又在该 Box 的子节点里 `.drawBackdrop(backdrop = 同一个 backdrop)` —— 与官方 WRONG 示例逐字一致，故首渲染必崩。

⚠️ **这是 native 崩溃，不产生 Java `FATAL EXCEPTION`**：抓栈必须看 `logcat` 里的 `Fatal signal 11` / `DEBUG: tombstone`，只 grep `AndroidRuntime` 会一无所获（r430 就是这样误判「未抓到栈」）。

## 3. 版本与 SDK 红线

- 项目曾用 **1.0.4**，上游已到 **2.0.1**；API 在 1.0.0-alpha09 前后**不兼容**（旧 `liquidGlassProvider` / `GlassStyle` → 新 `Backdrop` / `drawBackdrop`）。升级等于重写，不能只改版本号。
- AGSL `RuntimeShader` 硬要求 **API 33+**；上游示例把 `saturation/blur/refraction` 全部包在 `Build.VERSION.SDK_INT >= TIRAMISU` 里。本项目 `isBackdropLiquidGlassSupported` 也是同一口径。
- ~~项目能力边界：ColorOS/HyperOS 上 AGSL / `RenderEffect` 会出黑块，所以一律走纯 Canvas~~ **⚠️ r448 实测已推翻（对本机）**：小米 14 / HyperOS 3.0 / Android 16 上 `createBlurEffect` + AGSL 色散 **完全可用**，无黑块、无崩溃，浮层 backdrop 采样也跑通。详见 `docs/GLASS-VERIFY-2026-11-12.md`。
  - 准确口径：**ColorOS 的黑块是历史传闻，本项目无设备可验，不再替它下结论**；小米的系统中名是 **HyperOS（澎湃 OS）**，不是 ColorOS——此前文档把两者混写，r448 已订正。
  - 仍然有效的部分：**别用 `Modifier.blur` 去「糊背后」**（它只糊自身）；要真背景必须走 `GraphicsLayer`/`RenderEffect` 且注意自引用红线（§2）。纯 Canvas 版本（`PhysicalLiquidGlass`）仍是兜底与低端机降级路径。

## 4. 重启库路线的强制流程（r430 教训）

1. **先真机最小验证**：单独 Activity 只渲染一张玻璃卡，确认不黑屏/不崩，再谈挂页面；模拟器不算数。
2. 只用官方 CORRECT 结构（`exportedBackdrop` 或兄弟节点），并按 API 33 守卫。
3. 引入依赖后**立刻量 dex 寄存器**（上限 255）：r427 引入时 +15，解法是抽**常驻大块**成私有 Composable，抽低频 `if` 块无效（r428 教训）。
4. 挂进主路径前跑 `gate.sh` 全量 + 真机浅深双主题截图。

## 5. 本项目已装的技能（按需读单份，别整包灌上下文）

| 技能 | 什么时候读 |
|---|---|
| `liangqing-dev` | **每轮必读**，项目硬规矩 / 轻量五步 / 常驻脚本 |
| `compose-agent` | 写或改 Composable 时，实时提示 phase / recomposition / 稳定性错误 |
| `compose-performance-audit` | 卡顿类报障（如 U2 图库进浏览页） |
| `android-emulator-skill` | 模拟器生命周期、语义导航、日志监控脚本；配合 `tools/lq_emu.py` |
