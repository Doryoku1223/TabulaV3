# 液态玻璃调参速查表（r419 整理，随调随更新）

> 用户反馈循环专用：所有玻璃观感参数的位置、现值、作用。改前先读 `docs/HANDOFF.md` 文首速记。
> 红线：只动这里列的参数 = 观感微调；结构性改动（加层/减层）必须先看 PhysicalLiquidGlass 的内容层索引（现 5）。

## 1. 整页底色（`LiquidGlass.kt` → `liquidGlassBackdrop`）
| 参数 | 现值（r413/r419） | 作用 |
|---|---|---|
| 浅色 base 渐变 | `FFFFFF → E7E9EE → D6D9E0` | 无彩明度流动（用户拍板「底色不要有色」）——**调「底白/底灰差」在这里** |
| 左上白光斑 | alpha 0.9（深色 0.08） | 主光源强度 |
| 右下灰暗部 | `9FA3AD` alpha 0.35（深色 0.10） | 与白光斑形成明暗对流 |

## 2. 玻璃面板（`PhysicalLiquidGlass.kt` → `FallbackGlassBox`）
| 参数 | 现值 | 作用 |
|---|---|---|
| **浅色填充** | **固定 0.06**（r416 去白化；深色 0.85×surfaceAlpha） | 面板本体白度——**调「白板感」在这里**；透太多→0.10–0.12 折中 |
| 大面板阈值 | `min(size) ≥ 240dp` | 大面板自适应的开关线 |
| 大面板填白系数 | ×0.7（r411，现叠加在 0.06 上≈0.04） | 大面板更透 |
| **大面板高光** | **×0.12**（r418 微光级；小卡片 ×1） | bloom/band/coolGlow 全体强度——**调「面板中央白雾」在这里** |
| bloom 主光斑 | 0.52（×hlScale） | 左上主光 |
| band 反光带 | 0.46（×hlScale） | 对角反光 |
| 内壁折射环/色散边 | rim 白 0.5/0.2/0.08/0.24；色散 7%/6% | 面板边缘的「厚度感」 |

## 3. 行内控件（`GlassControls.kt`）
| 参数 | 现值 | 作用 |
|---|---|---|
| `lqGlassChipColor` 浅色 | 白 0.55（深 0.10） | 图标块/胶囊的白玻璃底 |
| `lqGlassChip` 细边 | 白 0.75（深 0.18），1dp | chip 轮廓 |
| `lqGlassSwitchColors` 开 | accent 55% + 白滑块 + 白边 | 开关（**实验室「黄开关」=EyeGold 55%，是设计不是 bug**，r409 勘误） |

## 4. 底部胶囊（深色对比，r417 修）
| 组件 | 深色现值 | 位置 |
|---|---|---|
| FilterDock（筛选） | tint 28% / 白边 0.38→0.16 / 高光 0.10→0.02 / 阴影 0.30/6dp | `FilterDockSheet.kt` |
| ModeToggle（卡片/图库） | 同套 | `ModeToggle.kt` |

## 5. 已排除/已定案（别再试）
- 模拟器崩溃（**r431 修正 r415 旧结论**）：host `libGLESv2.dll` 堆上执行确实存在，但**显式 `-gpu` 才 4–6 分钟崩，不传 `-gpu` 撑到 30m22s**；窗口波动 1–30 分钟、host bug 未根治，够跑完一轮取证但不是长稳设备 ⇒ 一律 `python tools/lq_emu.py start`（`-gpu` 防呆）。玻璃验收仍优先真机。
- 整屏渐变/Modifier.blur/offscreen 合成：与崩溃无关（r403 排除）。
- `Glassmorphism.kt`/`LiquidGlassV2.kt`：**活代码不许删**（FixedTagBar 用 AdaptiveGlass，r406 勘误）。
- 弹层不接七层玻璃（r400 拍板）；BatchActionBar 刻意实底；须知页受 A9 保护。
- 实验室黄开关 = EyeGold 55% 设计（r409 勘误）；「重新扫描」黄按钮维持品牌色（用户授权执行）。
