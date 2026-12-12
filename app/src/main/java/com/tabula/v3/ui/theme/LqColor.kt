package com.tabula.v3.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * r260：视觉 token。放这里是为了让"改一档 = 全 App 一起改"，而不是 76 处各改各的。
 *
 * r953（设计契约层）：本对象降级为**兼容门面** —— 所有取值转发 [ClassicDesign] 的 spec
 * （当前生效变体由 `TabulaTheme` 通过 [LocalDesignSpec] 注入）。
 * 保留它是因为全仓上千处引用；**新代码请直接用 `LqTheme.color.xxx`**。
 *
 * 为什么不是简单地"读 LocalDesignSpec"：本对象不是 `@Composable`，读不到 CompositionLocal；
 * 在它里面读会丢失换肤能力（永远停在 Classic）。所以这里的转发是"按明暗取 Classic 实例"，
 * 真正随变体切换的是 [LqTheme] 那条路 —— 页面逐步迁过去，能力才完整。
 */
object LqColor {

    /** 按明暗取当前**经典** spec（本对象只能到这一步；换肤要走 `LqTheme`）。 */
    private fun spec(dark: Boolean): LqDesignSpec =
        if (dark) ClassicDesign.Dark else ClassicDesign.Light

    /**
     * 生效 / 选中态的蓝。真机浅色实测 rgb(0,122,255)。
     *
     * 不要改用 `MaterialTheme.colorScheme.primary` 代替它：那条路在 r255 上翻过一次车，
     * 真机浅色实测 primary 是近黑 rgb(55,55,56)，而未激活态灰是 rgb(102,102,102) ——
     * 只差一档灰度，等于没有状态（回收站顶栏那枚开关就是当时的现场）。
     */
    val AccentBlue: Color get() = ClassicDesign.Light.palette.accent

    /**
     * r266：金黄底上的文字色（黑）。与 `TabulaColors.CatBlack` 同值（#1A1A1A）。
     * r681（用户拍板：设置家族主按钮统一蓝）：搭档 token [PrimaryAction] 已退役，
     * 本色保留——浅色档描边按钮（NasActionStyle.SECONDARY）的字仍用它（黑字白底描边）。
     */
    val OnPrimaryAction: Color get() = ClassicDesign.Light.palette.onControl

    /**
     * 次要文字的浅色档。与 `LightColorScheme.onSurfaceVariant` 同值（666666），
     * 对页面背景 F2F2F7 的对比度 5.15:1，过小字 AA（4.5:1）。
     */
    val SecondaryTextLight: Color get() = ClassicDesign.Light.palette.ink2

    /**
     * 次要文字的深色档。与 `DarkColorScheme.onSurfaceVariant` 同值（B0B0B0），
     * 对背景 1C1C1E 的对比度 7.85:1。
     */
    val SecondaryTextDark: Color get() = ClassicDesign.Dark.palette.ink2

    /**
     * 次要文字按主题取值。
     *
     * 为什么不直接用 `MaterialTheme.colorScheme.onSurfaceVariant`：液态玻璃主题一旦启用
     * （`liquidGlassEnabled -> LiquidGlassColorScheme`）会把这一位换成 4A4A4A ——
     * 深色下对黑背景只有 1.92:1。目前实验室开关被强制 false，但这里不赌它一直是 false。
     */
    fun secondaryText(dark: Boolean): Color = if (dark) SecondaryTextDark else SecondaryTextLight

    /**
     * 组合作用域里的便捷取法：自己读当前主题，调用点不需要先拿 `isDarkTheme`。
     *
     * r262 用它把散落的 `LqColor.secondaryText()` 收成同一档 —— 那个值在浅色背景上只有 2.92:1，
     * 低于小字 AA 门槛；这里换成 666666（浅色 5.15:1）/ B0B0B0（深色 7.85:1）。
     */
    @androidx.compose.runtime.Composable
    fun secondaryText(): Color = secondaryText(LocalIsDarkTheme.current)

    // ===== r271 / #81：引导 / 须知 / 个性化三页的整屏配色 =====
    //
    // 这三页从 iOS18 样稿搬来时把「背景纯白 + 主文字纯黑 + 次要文字 8E8E93 + 卡片 F2F2F7」
    // 写成文件级常量，深色系统主题下整页仍是白板；只改文字不改背景更糟（白底白字）。
    // 这里四个角色按同一份 dark 一起取。
    // 次要文字不再自己留一档 8E8E93（浅色背景上 2.92:1，不达小字 AA），统一走 [secondaryText]。
    //
    // r346 / A9 q2：底色与卡片**并入全 App 口径**（用户 2026-11-10 拍板「按推荐继续做」）。
    // 原先是自成一套的 1A1A1A / 2D2D2D（深）与 FFFFFF / F2F2F7（浅），与 2026-11-08 22:0x
    // 拍板的「深背景纯黑、卡片 1C1C1E；浅背景 F2F2F7、卡片纯白」相抵。现在直接转发
    // [background] / [card]，三页不再有自己的底色，也不再随主题层实验开关抖动。

    /** 三页整屏底色：并入全 App [background]（深色纯黑、浅色 #F2F2F7）。 */
    fun onboardingBackground(dark: Boolean): Color = background(dark)

    /** 三页里的卡片 / 浮层底色：并入全 App [card]（深色 #1C1C1E、浅色纯白）。 */
    fun onboardingSheet(dark: Boolean): Color = card(dark)

    /** 三页主文字（标题、正文）。 */
    fun onboardingTextPrimary(dark: Boolean): Color = primaryText(dark)

    /** 三页次要文字：直接复用全 App 唯一一档，避免再养一套灰。 */
    fun onboardingTextSecondary(dark: Boolean): Color = secondaryText(dark)

    // ===== r305：页面级配色 token（浅/深成对取值）=====
    //
    // 来路：2026-11-08 审计量出「37 个文件、150 处 `if (isDarkTheme) X else Y`」，
    // 同一角色在各页写法不一致（主文字有纯黑 / CatBlack #1A1A1A / #1C1C1E 三档；
    // 页面底色有 #F2F2F7 / WarmWhite #FAF9F7 两档）。用户 2026-11-08 22:0x 拍板
    // **「以多数页为准」**：浅背景 #F2F2F7 / 深背景纯黑 / 主文字纯黑白 / 卡片白与 #1C1C1E。
    //
    // 口径：**一个角色只在这里定义一次**，页面里不再出现深浅三元式。
    // 除上面拍板归一的 [background] 与 [primaryText]，其余角色一律**逐位沿用**替换前的取值，
    // 所以这轮不产生计划外的观感变化（spec 305 有逐角色取值对照表）。
    //
    // 为什么不直接用 `MaterialTheme.colorScheme`：液态玻璃主题会把 background / surface
    // 换成另一套值（`Theme.kt` 的 LiquidGlassColorScheme），而当前实验开关强制 false；
    // token 要的是「此刻真相 + 改一档全 App 一起改」，不跟着实验开关抖动。

    /** 页面 / 整屏底色。拍板归一：深色纯黑、浅色 #F2F2F7（`WarmWhite` #FAF9F7 已并入此档）。 */
    fun background(dark: Boolean): Color = spec(dark).palette.canvas

    /** 卡片 / 列表行 / 面板底色：深色 #1C1C1E、浅色纯白。 */
    fun card(dark: Boolean): Color = spec(dark).palette.surface

    /** 抬升一层的卡片（弹窗、浮层、贴在页面底色上的小卡）：深色 #2C2C2E、浅色纯白。 */
    fun cardElevated(dark: Boolean): Color = spec(dark).palette.surfaceRaised

    /** 卡片**内部**的次级填充块（输入框底、小图标底、chip 底）：深色 #2C2C2E、浅色 #F2F2F7。 */
    fun fillOnCard(dark: Boolean): Color = spec(dark).palette.well

    /** 胶囊轨道 / 占位块这类「比 fillOnCard 再深一档的浅色」：深色 #2C2C2E、浅色 #E5E5EA。 */
    fun fillStrong(dark: Boolean): Color = spec(dark).palette.wellStrong

    /**
     * 输入框 / 搜索框的**描边**（r596）：深色 #3A3A3C、浅色 #D1D1D6。
     *
     * 为什么需要它：搜索框原本只有一层填充（浅色取 card＝纯白），垫在 #F2F2F7 的页面底上
     * 只差 1.07:1，用户报「浅色模式下搜索框看不清楚」。填充换成 [fillStrong]（#E5E5EA）后
     * 与页面底仍只差 1.11:1 —— iOS 靠系统阴影补足，我们没有，所以补一条真正可分界的描边：
     * #D1D1D6 对页面底 1.29:1，肉眼一眼能看出「这里有个框」。深色取 #3A3A3C，
     * 与 [fillStrong] 的 #2C2C2E 差一档，同样能收边。
     */
    fun fieldBorder(dark: Boolean): Color = spec(dark).palette.border

    /**
     * 主文字（标题、正文、图标）。
     *
     * 拍板归一：深色纯白、浅色纯黑。替换前有 `TabulaColors.CatBlack`(#1A1A1A)、
     * `0xFF1C1C1E` 两档少数派，对浅背景 #F2F2F7 的对比度分别是 17.4:1 / 15.9:1，
     * 归一成纯黑 19.6:1 —— 观感几乎不变，但从此只有一档。
     */
    fun primaryText(dark: Boolean): Color = spec(dark).palette.ink

    /** 分隔线 / 描边：深色 #38383A、浅色 #E5E5EA。 */
    fun divider(dark: Boolean): Color = spec(dark).palette.hairline

    /** 开关 / 滑块的未激活轨道：深色 #3A3A3C、浅色 #E5E5EA。 */
    fun controlTrack(dark: Boolean): Color = spec(dark).palette.track

    /** 输入框填充（位于卡片或页面之上）：深色 #3A3A3C、浅色 #F2F2F7。 */
    fun inputFill(dark: Boolean): Color = spec(dark).palette.input

    /**
     * 反色按钮底（深色下浅、浅色下白——即「在浅色页上看起来像白按钮」那一类）：
     * 深色 `CatBlackLight` #2D2D2D、浅色纯白。文字走 [onElevatedControl]。
     */
    fun elevatedControl(dark: Boolean): Color = spec(dark).palette.controlSurface

    /** [elevatedControl] 上的文字 / 图标：深色纯白、浅色 `CatBlack` #1A1A1A。 */
    fun onElevatedControl(dark: Boolean): Color = spec(dark).palette.onControl

    /**
     * 主动作面（金黄按钮 / 金黄开关）：深色 `EyeGold` #FFD54F、浅色 `CatBlack` #1A1A1A。
     * 文字走 [onActionSurface]。
     */
    fun actionSurface(dark: Boolean): Color = spec(dark).palette.action

    /** [actionSurface] 上的文字：深色 `CatBlack` #1A1A1A（金底黑字）、浅色纯白。 */
    fun onActionSurface(dark: Boolean): Color = spec(dark).palette.onAction

    /** 反色浮层（深色 toast / snackbar：浅色主题下是深底）：深色 #2C2C2E、浅色 #1C1C1E。 */
    fun inverseSurface(dark: Boolean): Color = spec(dark).palette.inverse

    /**
     * 分段控件选中滑块的底（r967）：深色 #48484A、浅色纯白。
     *
     * 为什么不用 [cardElevated]：深色下它（#2C2C2E）与轨道 [fillStrong] 同色，滑块整块消失。
     */
    fun selectionThumb(dark: Boolean): Color = spec(dark).palette.selectionThumb

    /** 选中蒙层（图集封面那层 20% 蓝）：明暗同值 #33007AFF，所以与 [AccentBlue] 一样是常量。 */
    val SelectionVeil: Color get() = ClassicDesign.Light.palette.selectionVeil
}
