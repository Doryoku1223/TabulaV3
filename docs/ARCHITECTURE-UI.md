# UI 架构：怎么换一套界面而不改页面

> 本文回答一个问题：**「我想换个 UI 风格 / 改个颜色，要动几个文件？」**
> 现状的答案是「一个 spec 文件」，2026-12-10 那次重构之前是「19 个文件」——差别就是这套架构。
> 相关记录：`docs/HANDOFF.md` `## r952`（为什么必须改）、`## r953`（怎么改的）。

---

## 1. 分层

```
┌──────────────────────────────────────────────────────────┐
│  页面 / 构件（62 screens + 83 components）                 │
│  只读语义角色：LqTheme.color.ink2 / shape.panel / type.body │
│  ✗ 不许写 Color(0x…) / RoundedCornerShape(数字)           │
└──────────────────────┬───────────────────────────────────┘
                       │ @Composable @ReadOnlyComposable
┌──────────────────────▼───────────────────────────────────┐
│  LqTheme（唯一取用入口）                                   │
└──────────────────────┬───────────────────────────────────┘
                       │ LocalDesignSpec（CompositionLocal）
┌──────────────────────▼───────────────────────────────────┐
│  LqDesignSpec = palette + shapes + type + material        │
│    ├── ClassicDesign.Light / .Dark   ← 现行视觉（逐值搬入）│
│    └── 未来任意风格                    ← 新增一个 object 即可 │
└──────────────────────────────────────────────────────────┘
```

**关键点**：`TabulaTheme(designVariant = …)` 是唯一开关。换一个枚举值，所有读
`LqTheme.xxx` 的页面与构件整套跟着变，**页面代码一行不改**。

---

## 2. 加一套新风格（三步）

```kotlin
// 1. 写一个 spec（建议同文件或新文件，值可以完全不同）
object PaperDesign {
    val Light = LqDesignSpec(
        name = "纸张 · 浅色",
        palette = LqPalette(
            canvas = Color(0xFFFBF7F0),   // 暖纸
            surface = Color(0xFFFFFDF8),
            … // 20 个角色，全填
        ),
        shapes = LqShapes(chip = 4.dp, tile = 4.dp, pill = 6.dp, sheet = 8.dp),
        type = LqTypeScale(body = 16.sp),
        material = LqMaterial(blurRadius = 0.dp)   // 不要玻璃
    )
    val Dark = … // 深色一套
}

// 2. 加枚举 + 接上 specFor
enum class LqDesignVariant(val label: String) {
    CLASSIC("经典"),
    PAPER("纸张")            // ← 新增
}
fun specFor(variant: LqDesignVariant, dark: Boolean) = when (variant) {
    LqDesignVariant.CLASSIC -> if (dark) ClassicDesign.Dark else ClassicDesign.Light
    LqDesignVariant.PAPER   -> if (dark) PaperDesign.Dark else PaperDesign.Light   // ← 新增
}

// 3. 设置页「外观风格」读枚举全量，自动多一项（无需改页面）
```

**不要为了换风格去改页面。** 如果发现某个页面换不动，说明那里还写着字面量 —— 那是要清理的债，
不是要新增的分支。

---

## 3. 角色表（改颜色只需要认这 20 个词）

| 角色 | 用途 | 浅色 | 深色 |
|---|---|---|---|
| `canvas` | 页面 / 整屏底色 | `#F2F2F7` | 纯黑 |
| `surface` | 卡片 / 列表行 / 面板 | 纯白 | `#1C1C1E` |
| `surfaceRaised` | 抬升一层（弹窗、浮层） | 纯白 | `#2C2C2E` |
| `well` | 卡片内部次级填充 | `#F2F2F7` | `#2C2C2E` |
| `wellStrong` | 再深一档（胶囊轨道、占位） | `#E5E5EA` | `#2C2C2E` |
| `border` | 输入框 / 搜索框描边 | `#D1D1D6` | `#3A3A3C` |
| `hairline` | 分隔线 / 描边 | `#E5E5EA` | `#38383A` |
| `ink` | 主文字 / 图标 | 纯黑 | 纯白 |
| `ink2` | 次要文字 | `#666666` | `#B0B0B0` |
| `track` | 开关 / 滑块未激活轨道 | `#E5E5EA` | `#3A3A3C` |
| `input` | 输入框填充 | `#F2F2F7` | `#3A3A3C` |
| `controlSurface` | 反色按钮底 | 纯白 | `#2D2D2D` |
| `onControl` | 其上文字 | `#1A1A1A` | 纯白 |
| `action` | 主动作面（金黄按钮） | `#1A1A1A` | `#FFD54F` |
| `onAction` | 其上文字 | 纯白 | `#1A1A1A` |
| `accent` | 生效 / 选中态 | `#007AFF` | `#007AFF` |
| `danger` | 危险 / 删除 | `#E53935` | `#E53935` |
| `success` | 成功 | `#4CAF50` | `#4CAF50` |
| `inverse` | 深色 toast / snackbar | `#1C1C1E` | `#2C2C2E` |
| `onInverse` | 其上文字 | 纯白 | 纯白 |

圆角五个档：`chip` 10 / `tile` 12 / `pill` 22 / `sheet` 24 / `field` 12。
字号八档：`micro` 11 / `caption` 13 / `body` 15 / `callout` 17 / `title` 20 / `headline` 24 / `display` 28 / `hero` 40。

**分类色**（图标、强调）不在这张表里 —— 它们是「并列的多种色相」，见 `LqIconTint`。

---

## 4. 什么**不该** token 化（重要，别误清）

`docs/visual-literal-baseline.txt` 记的是 **352 处**（护栏口径 = `Color(0x…)` + `RoundedCornerShape(数字.dp)`，
实测约 178 色 + 149 圆角）。**它们不是都该清**，而且口径之外还有 252 处是另一类。

按性质分四类：

| 类别 | 例子 | 处置 |
|---|---|---|
| **角色色重复** | 某页自建 `pageBg/infoBg/divider` 一整套 | ✅ 必须收口（`DuplicateListScreen` 已示范 16→4） |
| **分类 / 品牌色** | `iconTint = Color(0xFF5E5CE6) // Indigo` | ✅ 收进 `LqIconTint`（零观感） |
| **效果叠加**（**252 处，不在护栏口径内**） | `Color.Black.copy(alpha = 0.25f)` 阴影、照片上压暗、渐变遮罩 | ❌ **不动**，也不必记进基线。它表达「在基色上叠一层」，token 化会把设计细节抹平（`ImageCard` 里 0.72 的渐变盖就是例子） |
| **独特局部设计** | 重复清单的暖灰 `#2C2C2A / #888780`、月历的区间高亮 `#123A5E / #E6F1FB` | ❌ 不动，但要写明「为什么是独特值」 |

**判断口诀**：问「这个值是不是在别处也有同一个角色？」有 → 收口；没有 → 它是这一处的设计决定，留着。

---

## 5. 护栏（防止债务再涨）

`VisualLiteralBaselineTest` 要求**当前 ≤ 基线**：

- 新增一处 `Color(0x…)` 或 `RoundedCornerShape(数字.dp)` 立刻红；
- 报错信息直接给出文件与「基线 N → 当前 M」；
- 清掉存量后跑 `python tools/lq_visual_baseline.py --write` 收紧（**不许手改**）。

负向验证做过：往 `GlassDivider.kt` 加一行 `Color(0xFF123456)`，用例立刻红并指出该文件。

---

## 6. 迁移路径（存量 352 处怎么清）

按**页面族**分批，每批一个主题，改完跑门禁 + 截图比对：

| 批次 | 范围 | 预估值 |
|---|---|---|
| 已做 | `DuplicateListScreen` 配色（16→4）、圆角等值替换 56 处、图标色 42 处 | −109 |
| 待做 1 | 设置族（`SettingsRowEnv` / `SettingsComponents` / `PersonalizationScreen`） | ~40 |
| 待做 2 | 图集族（`CategorizedAlbumsView` / `AlbumViewScreen` / 图库网格） | ~50 |
| 待做 3 | 查看器族（`SwipeableImagePage` / `ViewerViewChrome` / `MediaInfoSheet`） | ~30 |
| 待做 4 | NAS 族（`NasSyncScreen` / `NasHistoryScreen`） | ~35 |
| 保留 | 独特设计值（重复清单暖灰、月历区间高亮等） | ~140 |
| 口径外 | 效果叠加 `White/Black.copy(alpha)`（252 处，不动、不入基线） | — |

**每批的验收**：`compileDebugKotlin` 过 + 全量门禁过 + 该页浅/深各一张截图与改前逐像素一致。

---

## 7. 还没做的两件

1. **`designVariant` 没有持久化**：`TabulaTheme` 已支持参数，但设置页还没有「外观风格」入口
   （现在只有一套风格，放个只有一项的选择器没意义）。加第二套风格时一起做 —— 链路本身已通、可测。
2. **玻璃已收口（r954）**：原来是「1 套渲染核心 + 4 层包装 + 1 条死链」，现在：

   ```
   AdaptiveGlass ──┐
   TopBar ─────────┼──→ PhysicalLiquidGlassBox（唯一渲染核心）
   GlassBottomSheet┘
   FrostedGlass（磨砂，独立材质，QuickActionButton 用）
   ```

   - 删掉死链：`LiquidGlassConfig` / `LiquidGlassBox` / `Card` / `Bar` / `Settings` / `Sheet` /
     `AdaptiveGlassBox` / `LiquidGlassColors`（−248 行）+ 整个 `LiquidGlassV2.kt`（−416 行）
   - 压掉一层：`AdaptiveGlass` 直接调 `PhysicalLiquidGlassBox`，删 `BackdropLiquidGlassBox`
     （`toPhysicalConfig()` 内联；`BackdropLiquidGlassConfig` **保留**，3 个页面还在拿它当参数类型）
   - **像素验证**：顶栏 4 个玻璃按钮、底部 ModeToggle（`AdaptiveGlass`）、计数行 —— 与改动前 **0 像素差异**

   `FrostedGlass` 没合并：它是**磨砂**不是折射，换掉会改观感（`QuickActionButton` 在用）。
