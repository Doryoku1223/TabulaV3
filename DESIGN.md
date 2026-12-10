# Design System: Native (iOS)

> 来源：<https://stringers.io/styles/cards/native.md>（2026-12-10 拉取）。参考图：<https://stringers.io/styles/refs/native.jpg>
> 本文件是**上游规范原文** + 本项目落地约定的合并版。上游文本逐字保留在 §0 与 §1–§9；
> 本项目怎么落地见文末 **§10 本项目落地**，那是唯一允许偏离原文的地方，且每条都写了理由。

---

## 0. 上游 Front Matter（原文，逐字）

```yaml
---
version: alpha
name: Native
description: "The phone's own design language, current generation: a warm-white canvas with a breath of sky at the top, content grouped on floating frosted-glass panels with large continuous corners, the system font, very large medium-weight figures with small grey units, and exactly one soft amber tint. Navigation floats as glass capsules and circles. Calm, bright, trustworthy."
colors:
  light:
    canvas: "#F6F6F4"
    well: "#ECECE9"
    hairline: "#DCDCD8"
    ink: "#111113"
    ink-2: "#6E6E73"
    ink-3: "#B4B4B9"
    tint: "#B4791F"
    glow: "#F2C97A"
    mist: "#DCE5EB"
    glass: "rgba(255,255,255,0.72)"
    glass-clear: "rgba(255,255,255,0.50)"
    rim: "#FFFFFF"
  dark:
    canvas: "#0B0B0D"
    well: "#2A2A2E"
    hairline: "#303034"
    ink: "#F5F5F7"
    ink-2: "#98989F"
    ink-3: "#4A4A50"
    tint: "#E9B45C"
    glow: "#F3CB84"
    mist: "#141A20"
    glass: "rgba(44,44,48,0.60)"
    glass-clear: "rgba(44,44,48,0.40)"
    rim: "rgba(255,255,255,0.18)"
rounded:
  ribbon: 8px
  tile: 24px
  panel: 26px
  hero-panel: 28px
  full: 9999px
spacing:
  page-hero: 20px
  page-list: 16px
  panel-gap: 14px
  panel-pad: 18px
  row: 54px
  row-two-line: 66px
---
```

---

## 1. Visual Theme & Atmosphere

Native is the look of an app that could have shipped with the phone — the current generation of that look, where chrome is glass and content sits on air. The canvas is a warm white (`#F6F6F4`), never a flat grey sheet: the top third of every screen carries a breath of sky, a cool mist (`#DCE5EB`) that fades into the canvas, plus one soft warm glow (`#F2C97A` at low alpha) near the top-right corner. Everything on top of that is grouped into **floating glass panels**: frosted, almost-white, 24–28pt continuous corners, a half-point white rim lit from above, a very soft wide shadow. There are no outlined cards, no coloured cards, no grey grouped-table sheets.

Type is the system font and nothing else. The loudest thing on any screen is a **figure**: one number set very large in *medium* weight, near-black, with its unit at about 40% size in grey on the same baseline — `6h 37m`, `25 days`. Under it sits one 20pt semibold sentence that says what the number means, then one grey 15pt line of context.

Colour is rationed. One soft amber (`#B4791F`) is the tint: the selected tab, the icon of the one row that is "now / next", the travelled part of a chart line, the current-point dot. Its lighter sibling (`#F2C97A`) is used only as light — glows behind the current point, the fill under a curve, and the fill of the single primary capsule button, which carries *ink* text, not white. Everything else is ink and two greys.

Navigation chrome floats: toolbar actions are 44pt glass circles, a context switcher is a glass capsule, the tab bar is a glass capsule hovering above the bottom edge. Nothing is docked edge to edge with a hard line.

**Key Characteristics:**
- Warm-white canvas `#F6F6F4` with a cool mist + one warm glow fading out over the top of the screen — never flat, never a photo
- Content on frosted glass panels: radius 28 / 26 / 24, 0.5pt white top-lit rim, one soft wide shadow
- One tint, soft amber `#B4791F`, in 2–4 small places per screen; its light sibling `#F2C97A` only as glow, area fill and the one primary button
- Figures 96 / 64 / 36pt in medium weight with a grey unit at ~40% size; system font only (PingFang SC for Chinese)
- Rows inside panels (54 / 66pt, bare 18pt icons, hairlines inset 60pt); at most one "current" row in amber
- Charts: solid amber for what has happened, grey dots for what is to come, a white-ringed amber dot with a glow for *now*
- Floating glass chrome: 44pt circles, capsule pills, a capsule tab bar with a grey selection pill

### Hard rules vs. reference habits

**Hard rules** define the style (canvas, ink, how much amber, the font, the radius family, the glass treatment); break one and the result is a different style. **Reference habits** describe what the reference screens happened to do (a hero screen with no large title, three tabs, one button). Follow those by default, but they are not prohibitions: when the product needs something the reference did not show, build it from the components below.

---

## 2. Color Palette & Roles

### Tint (hard rule: one hue, small doses)
- **Amber** (`#B4791F` light / `#E9B45C` dark): selected tab icon + label, the current row's icon and sub-line, the travelled segment of a chart line, the now marker, a small glyph in a context pill. Never body text, never a figure, never a panel fill.
- **Glow** (`#F2C97A` light / `#F3CB84` dark): the same hue, lighter. Only as light: radial glows (alpha 0.34–0.8 → 0), area fill under a curve (0.42 → 0.04), highlighted band in a ribbon, and the fill of the primary capsule button. Label on glow is ink `#111113` in both appearances.
- Budget per screen: 2–4 amber marks plus at most one glow-filled button.

### Canvas & Surfaces (Light)
- **Canvas** (`#F6F6F4`): the page. Warm white, not `#FFFFFF`, not the cool grey `#F2F2F7`.
- **Glass** (`rgba(255,255,255,0.72)` over a 20–30pt background blur): every panel, tile, toolbar circle, tab bar. Reads as `#FBFBFA` over the canvas.
- **Clear glass** (`rgba(255,255,255,0.50)` + blur): the panel that overlaps scenery on a hero screen.
- **Well** (`#ECECE9`): recessed fills — segmented-control track, the selected-tab pill, progress tracks, resting bars, chips.
- **Hairline** (`#DCDCD8`): 0.5pt row separators, 1pt chart baselines.
- **Rim** (`#FFFFFF`): 0.5pt panel edge, vertical gradient from 95% alpha at the top to 25% at the bottom.

### Canvas & Surfaces (Dark)
- **Canvas** `#0B0B0D` · **Glass** `rgba(44,44,48,0.60)` · **Well** `#2A2A2E` · **Hairline** `#303034` · **Rim** white at 18% → 4%.
- Mist becomes `#141A20`; the glow stays amber at roughly half the alpha.

### Text
- **Ink** (`#111113` / `#F5F5F7`): figures, titles, row titles, the current row's value, toolbar glyphs, unselected tab icons.
- **Ink 2** (`#6E6E73` / `#98989F`): eyebrows, units, sub-lines, trailing values, row icons, captions, axis labels.
- **Ink 3** (`#B4B4B9` / `#4A4A50`): chevrons, icons of past rows, dotted "future" strokes, minor ticks.

### Atmosphere (only behind glass)
- **Mist** (`#DCE5EB`): cool top gradient. **Haze** (`#F7EAD7`) and **Dusk** (`#F4E2C8`): warm variants. Low saturation always; these never fill a component.

### Semantic
- Prefer words and weight. Where colour is unavoidable: error `#C2452D`, success `#3F7D58`, as 15pt text or an 18pt glyph only. Money and deltas stay ink with a `+` / `−` sign, not red/green.

---

## 3. Typography Rules

### Font Family
- **Everything**: the system font — SF Pro (`-apple-system, system-ui`). No rounded, mono, serif or expanded variants.
- **Chinese**: PingFang SC. Stack: `-apple-system, "SF Pro Text", "PingFang SC", system-ui, sans-serif`.
- **Numerals**: tabular for every value in a row, stamp or chart label. Figures at 36pt and up use proportional digits.

### Hierarchy

| Role | Size | Weight | Tracking | Colour |
|------|------|--------|----------|--------|
| Hero figure (one per hero screen) | 96pt | 500 | -2.4pt | Ink |
| Hero unit (same baseline) | 38pt | 500 | 0 | Ink 2 |
| Panel figure (unit 26pt) | 64pt | 500 | -1.6pt | Ink |
| Tile figure (unit 17pt) | 36pt | 500 | -0.9pt | Ink |
| Large title | 34pt | 700 | 0 | Ink |
| Key word (one-word answer in a panel) | 26pt | 600 | -0.4pt | Ink |
| Statement (sentence under a hero figure) | 20pt | 600 | 0 | Ink |
| Row title / Body (600 on the current row) | 17pt | 400 | 0 | Ink |
| Row value, tabular | 17pt | 400 | 0 | Ink 2 |
| Eyebrow above a hero figure | 17pt | 600 | 0 | Ink 2 |
| Label (panel / tile eyebrow, section label) | 15pt | 600 | 0 | Ink 2 |
| Panel title | 15–17pt | 600 | 0 | Ink |
| Sub-line / Note | 15pt | 400 | 0 | Ink 2 |
| Stamp label / value | 13pt / 17pt | 400 / 600 | 0 | Ink 2 / Ink |
| Chart callout / caption | 13pt / 12pt | 600 / 400 | 0 | Ink / Ink 2 |
| Axis (current period 700 Ink) | 12pt | 400 | 0 | Ink 2 |
| Tab label | 10pt | 600 | 0 | Ink / Amber |

### Principles
- **Figures are medium, not bold.** 500 at 96pt. Do not use 700+ for figures and do not use light/thin.
- **Split number and unit.** Digits large in ink; unit at 40–47% size in Ink 2 on the baseline.
- **Grey semibold labels, ink regular content.** Emphasis in a list is weight (400 → 600), never a size change.
- **Sentence case** everywhere; no all-caps or letter-spaced labels.
- Negative tracking applies to digits and Latin only; Chinese stays at 0.

---

## 4. Component Stylings

### Glass Panel
- Fill: `rgba(255,255,255,0.72)` + `backdrop-filter: blur(24px)`; with no blur at all, `rgba(255,255,255,0.78)`.
- Rim: 0.5pt white, 95% alpha at top → 25% at bottom.
- Shadow: `0 10pt 30pt rgba(17,17,19,0.07)` — wide and faint. This is the only shadow in the system.
- Radius: 28 hero/chart panel, 26 list panel, 24 tiles and single-row panels.
- Padding: 18–20pt horizontal, 16–20pt vertical; list panels use 4pt vertical padding.
- Gap between panels: 14pt (12pt between a hero panel and the single-row panel directly under it).
- **Good for**: one idea each. **Not for**: a whole screen in one panel, nesting, or wrapping the hero figure.

### Atmosphere Backdrop
- **Quiet** (list, chart, settings, form — the default): canvas `#F6F6F4`; vertical gradient over the top 330pt, mist `#DCE5EB` at 90% → 0%; radial glow `#F2C97A` 34% → 0%, radius 250pt, centred at 92% across / 85pt down.
- **Scenic** (hero and detail): over the top 580pt a vertical gradient mist `#DCE5EB` (0%) → `#F3EFE8` (56%) → canvas (82%). Then one radial glow centred ~80% across / 175pt down, radius half the screen width: `#F2C97A` 55% → 16% at a third → 0%. In its centre a 30pt disc `#FFFBF0`, slightly blurred.
- **Warm scenic**: top colour dusk `#F4E2C8`, glow larger and lower.

### Figure
- Digits + unit on one baseline; gap between pairs 13% of figure size; 3pt between digits and unit.
- Sizes 96 / 64 / 36. Colour ink; unit Ink 2. Line height 1.05.
- A currency mark is a unit: Ink 2 at 40% size, on the baseline *before* the digits.

### Hero Block
- Directly on the scenic backdrop, 20pt side margins, 28pt below the toolbar: eyebrow 17/600 Ink 2 → hero figure (2pt below) → statement 20/600 → note 15 Ink 2 (3pt below). First panel 46pt below the note and it is the one clear-glass panel.

### List Row
- Height 54pt single-line, 66pt with sub-line. Horizontal padding 18pt.
- Leading icon 18pt glyph in a 30pt column, Ink 2; 12pt gap. No coloured tiles behind icons.
- Title 17/400 ink; sub-line 15 Ink 2 (2pt below); trailing value 17/400 Ink 2 tabular; optional 13/600 chevron Ink 3.
- Separator 0.5pt hairline, inset 60pt from left, flush right; none after the last row.
- **Current row** (at most one): icon amber, title 600, sub-line amber, value 600 ink.
- **Past / inactive rows**: icon Ink 3, title Ink 2, value Ink 2.

### Single-Row Panel
- One row on its own 24pt panel, 72pt tall, 18pt padding: 22pt amber glyph in the 30pt column, 14pt gap, title 17/600, sub 15 Ink 2, trailing chevron.

### Stat Tiles
- Two equal glass tiles side by side, 14pt gap, radius 24, padding 18 × 16: label 15/600 Ink 2 → tile figure 36 (6pt below) → note 15 Ink 2.

### Stamps
- Row of three label/value columns at the bottom of a panel: label 13 Ink 2, value 17/600 ink tabular.

### Charts
- All charts inside a glass panel under a header line. No gridlines, no boxed axes, no legends.
- **Line**: travelled 2.5–3pt amber round caps; future 2pt dotted Ink 3; baseline 1pt hairline; area fill glow 42% → 4%; endpoints 9pt hollow circles.
- **Now marker**: 12–14pt amber dot inside an 18–22pt white disc over a radial glow — the signature of the style, one per chart.
- **Ribbon**: 16pt tall, radius 8, well fill, highlighted span glow; now = 3 × 22pt ink tick.
- **Progress**: track 8pt radius 4 well, fill amber.
- **Bars**: 5–12 bars, well coloured, 6pt top radius, current bar amber with its value above.

### Buttons
- **Primary**: full-width capsule, 50pt tall, fill glow `#F2C97A`, label 17/600 ink, faint glass rim; 20pt from sides, 28pt above bottom edge. One per screen.
- **Secondary**: same capsule in glass with ink label; or a text button 17/400 ink with an Ink 3 chevron. Never an amber outline.
- **Toolbar circle**: 44pt glass circle, 20pt ink glyph, on the page margin.
- **Toolbar pill**: 44pt glass capsule, 13pt amber glyph + 16/600 ink label, 14pt horizontal padding.
- **Quick actions**: 3–4 equal glass tiles, radius 24, ~76pt tall, 22pt Ink 2 glyph over 13/500 ink label; at most one amber glyph.
- Pressed: opacity 0.7, scale 0.97. Disabled: label Ink 3, fill well.

### Segmented Control, Chips, Inputs
- **Segmented control**: full-width capsule track 32pt, well fill; selected segment a white capsule inset 2pt with `0 1 3 rgba(0,0,0,0.08)`; labels 13, 600 selected / 500 others.
- **Chips**: capsule 28pt, 12pt horizontal padding, well fill, 13/500 Ink 2; selected white fill + ink text or amber text on glow 22%.
- **Search field**: glass capsule 44pt, 16pt magnifier Ink 2, placeholder 17 Ink 3.
- **Form fields**: rows in a list panel; value right-aligned Ink 2; active value ink with an amber caret. No boxed inputs.

### Navigation
- **Top bar**: transparent over the atmosphere — no background, no hairline. Hero/detail: only floating circles/pill, no title. List/chart: circles on the first line, then 34pt bold large title, 16pt margin.
- **Tab bar**: floating glass capsule, 62pt tall, 20pt from sides, 20pt above bottom edge; each tab 24pt glyph over 10/600 label; selected tab a well capsule inset 4pt, glyph and label amber.
- With four or five tabs, let the capsule span the full width between margins and divide equally.
- **Floating action**: detached 62pt glass circle, bottom-right, level with the tab bar.
- Content scrolls under the tab bar; leave 100pt bottom padding.
- **Sheets**: glass, top radius 28pt, 36 × 5pt Ink 3 grabber.

---

## 5. Layout Principles

### Spacing
- Page margin 20pt hero/detail, 16pt large-title screens.
- Panel gap 14pt; related pair 12pt; hero block → first panel 46pt (30pt tight).
- Inside panels: 18–20pt sides; header → chart 8–14pt; chart → stamps 10pt.

### Screen Types
- **Hero** (home, detail): scenic backdrop, no title, hero block, 1–3 panels.
- **List / chart**: quiet backdrop, large title, optional segmented control, panels at 16pt margins.
- Settings and forms are list screens; a receipt/order/profile summary is a hero screen.

### Whitespace Philosophy
- **Air above, substance below**: the top is atmosphere + one figure; panels gather in the lower two thirds. One idea per panel. Everything left-aligned on the page margin; only stamps and tab items centre.

### Border Radius Scale
- 4 progress track · 8 ribbon, picture in a row · 24 tiles, single-row panels, quick-action tiles · 26 list panels · 28 hero/chart panels, sheets · capsule buttons/pills/segmented/chips/tab bar · circle toolbar/markers.
- **Nothing between 8 and 24** — no 12 or 16 cards. Big soft corners are a hard rule.

---

## 6. Depth & Elevation

- **Atmosphere**: gradients only — canvas, mist, glow.
- **Glass**: blur + 72% white + 0.5pt rim + `0 10 30 rgba(17,17,19,0.07)`. Clear glass is 50% white.
- **Raised chip**: `0 1 3 rgba(0,0,0,0.08)` — selected segment only.
- Depth comes from translucency and the lit rim, not from dark shadows. In dark appearance the shadow disappears and the rim (white 18%) does the work.

### Motion
- System springs. Panels fade and rise 8pt over 300ms; figures count up over 400ms; now-marker glow breathes (1 → 1.08, 2s); tab pill slides in 250ms. Press: scale 0.97 + opacity 0.7.

---

## 7. Do's and Don'ts

### Do
- Keep the canvas warm white `#F6F6F4` and always paint the mist + glow at the top
- Put content on glass panels with 24 / 26 / 28pt corners, a white rim and the one soft shadow
- Lead with one medium-weight figure and its small grey unit
- Keep amber to 2–4 small marks; fill the single primary capsule with glow `#F2C97A`, label it in ink
- Use tabular numerals for every value in rows, stamps and charts
- Mark *now* with the white-ringed amber dot and glow; draw the future dotted
- Float the chrome: glass circles, pills, a capsule tab bar with a well-coloured selection pill

### Don't
- Don't use a flat grey grouped background with opaque white cells
- Don't introduce a second hue, system blue, or red/green deltas; don't set figures or body text in amber
- Don't put white text on amber, or use bold/black weights or rounded/mono/serif faces for figures
- Don't draw grey or coloured borders around panels, stack heavy shadows, or use 12–16pt card corners
- Don't put icons in coloured tiles or circles; icons are bare glyphs in Ink 2
- Don't dock an opaque tab bar or header with a hard hairline to the screen edge
- Don't use gridlines, legends, multi-colour charts, photographs or illustrations

---

## 8. Responsive Behavior

- 375pt wide: hero figure 80pt, margins 16pt. 390–402pt: reference metrics. 430pt+: panels widen. Tablet: panels cap at 560pt.
- Dynamic Type: titles, rows, statements, notes scale; figures, tab labels, axis labels and stamps stay fixed.
- Touch: rows 54/66 full-width; toolbar circles 44; tabs ≥ 60 × 54; primary button 50.
- Atmosphere runs under the status bar; chrome floats inside safe areas; content scrolls beneath.

### Implementation Without System Materials
- **Glass**: `rgba(255,255,255,0.72)` + blur 24 where supported, else raise alpha to 0.78; border 0.5–1pt `rgba(255,255,255,0.8)`; shadow `#111113` 0.07 / radius 30 / offset y 10.
- **Icons**: line set at 2pt stroke — 18 in rows, 20 in toolbar circles, 24 in tabs.

---

## 9. Agent Prompt Guide

### Quick Color Reference
- Canvas `#F6F6F4` · Well `#ECECE9` · Hairline `#DCDCD8`
- Ink `#111113` · Ink 2 `#6E6E73` · Ink 3 `#B4B4B9`
- Tint amber `#B4791F` · Glow `#F2C97A` · Mist `#DCE5EB`
- Glass `rgba(255,255,255,0.72)` + blur 24 · rim white 0.5pt · shadow `0 10 30 rgba(17,17,19,0.07)`
- Dark: canvas `#0B0B0D`, glass `rgba(44,44,48,0.60)`, ink `#F5F5F7`, Ink 2 `#98989F`, amber `#E9B45C`

### Iteration Guide
1. Canvas is warm white with cool mist and one warm glow — if the background looks flat or all yellow, fix the atmosphere first
2. Every group of content is a glass panel: translucent white, radius 24/26/28, white rim, one faint wide shadow
3. One figure leads: 96/64/36, weight 500, grey unit ~40%, room to breathe
4. Amber appears 2–4 times in small marks; glow is light and the one button fill, labelled in ink
5. Text is ink and two greys in the system font; labels grey semibold, values tabular
6. Chrome floats: 44pt glass circles, capsule pills, a capsule tab bar with a `#ECECE9` selection pill
7. When the product needs something not shown, build it from panel + row + figure + capsule — never a new colour or corner radius
8. If a screen feels empty, add a panel or a row, not decoration

---

## 10. 本项目落地（两清 · Android / Jetpack Compose）

> 这一节是**本项目特有**的映射与偏差记录。上游原文没有这些内容；改代码前先读这一节。

### 10.1 唯一 token 源

`app/src/main/java/com/tabula/v3/ui/theme/NativeDesign.kt` —— 颜色 / 圆角 / 间距 / 字号 / 动效 / 材质
（`NativeGlass`：填充 + 顶部亮边 + 唯一那层软阴影）、`NativeAtmosphere`（Quiet / Scenic 两档背景）
全部只在这里定义一次；页面不得再写死十六进制或圆角数值。

`LqColor` / `LqRadius` / `LqFont` 仍是**对外 API**（全仓上千处引用），但取值改为**转发**到 `NativeDesign`，
所以"改一档 = 全 App 一起改"这条老规矩继续成立。

### 10.2 角色映射

| Native 角色 | 本项目 API | 说明 |
|---|---|---|
| canvas | `LqColor.background(dark)` | 浅 `#F6F6F4` / 深 `#0B0B0D`（替换旧的 `#F2F2F7` / 纯黑） |
| glass 面板 | `LqColor.card(dark)`、`lqCardColor()` | 浅 = 72% 白叠画布（读作 `#FBFBFA`）/ 深 = `#1E1E22` |
| well | `LqColor.fillOnCard` / `fillStrong` / `controlTrack` | `#ECECE9` / `#E4E4E0` / `#ECECE9` |
| hairline | `LqColor.divider` | `#DCDCD8` / `#303034` |
| ink | `LqColor.primaryText` | `#111113` / `#F5F5F7`（不用纯黑纯白） |
| ink-2 | `LqColor.secondaryText` | `#6E6E73` / `#98989F` |
| ink-3 | `NativeDesign.ink3(dark)` | `#B4B4B9` / `#4A4A50` |
| tint 琥珀 | `NativeDesign.tint(dark)`、`LqColor.AccentBlue`（转发到同一值） | 全 App 唯一的强调色；蓝色退场 |
| glow | `LqColor.actionSurface(dark)`、主按钮填充、氛围光 | 只做光、面积填充与主按钮底 |

### 10.3 圆角

`LqRadius.Chip` → 胶囊；`Tile` → **8dp**（图片类）；`Panel` → **26dp**；`Sheet` → **28dp**；`Pill` → 胶囊。
**8 与 24 之间不再出现任何圆角**（上游硬规则）。

### 10.4 背景

`lqScreenBackground()` / `liquidGlassBackdrop()` 改为绘制 `NativeAtmosphere`：
画布底 + 顶部 330pt 冷雾（`#DCE5EB` 90% → 0）+ 右上暖光（`#F2C97A` 34% → 0，半径 250pt，92% 横向 / 85pt 纵向）。

**例外（用户 2026-12-10 拍板）**：**牌堆页不套氛围**。右上那颗暖光圆点压在照片卡旁边像"太阳"，
与照片内容抢视线。照片优先的页面（牌堆、图集宫格）只保留暖白画布这一层；
氛围留给列表 / 设置 / 表单 / 详情这类"文字与面板为主"的页面。

### 10.5 与上游的偏差（每条都有理由）

1. **正文 15sp 而非 17pt**：本项目在 320dp + 系统字号 2.0 的下限机型上有大量实测版式
   （见 `docs/HANDOFF.md` 的 320dp/2.0 记录）。整体上调 2pt 会把那批版式全部推翻。
   ⇒ 保留 15sp 作为 Body，但**层级关系、字重与颜色**按上游执行；新增的 figure/大标题严格按上游尺寸。
2. **卡片列表行高沿用现有 44–54dp**：本项目的行密度是按单手拇指可达性调过的；上游 54/66pt 已作为
   `NativeDesign.RowHeight*` 提供，供新写的面板使用。
3. **不引入第二个色相**：项目原有的蓝（`AccentBlue`）与红（`DangerRed`）只保留在**删除/危险**这一处语义，
   其余选中态全部转琥珀。这是上游「一个色相」规则与本项目危险操作可辨识性之间的最小妥协，
   且危险色不参与装饰。

### 10.7 另一份参考实现（Web，不能直接依赖）

<https://github.com/bilalgursen/liquid-glass>：React 19 + Tailwind v4 + WebGL2 的玻璃控件集（MIT）。
**本项目是 Android Compose，无法直接依赖**（它不是 Android 库，也没有 Compose 版本）。
可借鉴的是它那套**交互语汇**（每个控件一个动词）：press（按下膨胀）/ travel（分段选中镜片位移）/
drag（滑动确认）/ hold（长按浮起）。本项目对应的已有实现：
`ModeToggle` 的选中胶囊位移、`LqButton`/`ActionIconButton` 的 press 反馈、
`GlassDockTokens` 的玻璃参数。要接"滑动确认"这类手势再单独评估，不在本轮。

### 10.6 落地顺序（重构时照这个来）

1. 背景 → 氛围（否则后面全白做）
2. 面板材质：玻璃填充 + 顶部亮边 + 一层软阴影 + 26/28 圆角
3. 字号层级：大标题 / figure / label 三档先对齐
4. 琥珀预算：每屏数一遍，超过 4 处就减
5. 铬件浮动化：顶栏透明、圆形玻璃按钮、胶囊分段、底部胶囊 Tab
6. 版面留白：页边距 20/16、面板间距 14、面板内 18

---

## 11. 本轮（r951–r952）落地到哪一步

已落地：
- **Token 单源** `NativeDesign.kt`：颜色浅/深两套、圆角（8/24/26/28/胶囊）、间距、字号表、动效、玻璃材质、氛围背景。
- `LqColor` / `LqRadius` 全部**转发**到 token（全仓上千处引用自动跟随）。
- 背景：`lqScreenBackground` / `liquidGlassBackdrop` / `settingsScreenBackground` 改画 Native 氛围。
- 牌堆页：按用户拍板**不套氛围**（纯暖白画布），顶栏动作按钮改 44pt 玻璃**圆**，底部计数改为
  **figure（36sp/500 + 17sp 灰单位）**。
- 护栏：`LqColorTokenTest` / `LqDesignTokensTest` / `LqColorOnboardingTest` / `GlassShapeTokenTest` /
  `SheetSurfaceColorTest` 全部按新取值更新（每条都写明了"这是有意的换肤"）。

未做（下一轮，按 §10.6 顺序）：
1. **确认框 `LqConfirmDialog` 仍是白卡 + 红实心按钮** —— 上游要求"错误色只作 15pt 文字/18pt 图标"，
   改成玻璃面板 + `LqButton`（主按钮 glow/ink，危险语义走文案）。
2. 其余页面（设置族、四清单、查看器铬件）目前**只吃到 token**，还没有按 §4 的组件规则重排。
3. 列表行高 54/66、行内图标 18pt/30pt 列、发丝线内缩 60pt —— token 已备好，尚未全面套用。
4. 图表类（`MonthDrilldownPicker` 的月柱/日热力）仍用旧绘制，未按 §4「Charts」重绘。
