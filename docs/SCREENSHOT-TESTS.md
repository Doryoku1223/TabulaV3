# 截图回归测试（Roborazzi）· 怎么用

> r543 落地。目的：把「改完玻璃/标注/间距，到底有没有碰坏别的页面」从**手动 adb 截图 + 肉眼看**
> 变成**一条命令 + 逐像素对比**。

## 为什么是这条路

- 本项目已有 Robolectric 4.12.2，Roborazzi 直接复用，**不需要真机/模拟器**；
- 只进 `testImplementation`，**不进 APK**（对比 LeakCanary/Chucker 那种 `debugImplementation`——
  本项目 ship 的是 debug 包，debug 依赖会真的装到手机上）；
- 项目踩过的坑正好是它擅长的：r437–r443 玻璃调参五轮、r541/r542 标注两次返工，
  每次都是「这一页对了，另一页坏了」。

## 已验证（r543 冒烟）

`app/src/test/java/com/liangqing/photos/ui/ScreenshotSmokeTest.kt` 渲染了一张 411×891dp 的图：

- **中文正常**（不是豆腐块）——这是这条路最大的不确定项，实测通过；
- 自绘 `LivePhotoMiniBadge`（两层 CircleShape）栅格化正常；
- 半透明白 + 圆角卡片正常。

产物：`app/build/outputs/roborazzi/r543_cjk_smoke.png`

## 怎么跑

```bash
# 录制（生成/覆盖基准图）
./gradlew :app:recordRoborazziDebug

# 对比（CI/出货前；差异图落在 build/outputs/roborazzi/compare/）
./gradlew :app:compareRoborazziDebug

# 只跑某一个
./gradlew :app:recordRoborazziDebug --tests "*ScreenshotSmokeTest*"
```

⚠️ **普通 `testDebugUnitTest` 不会录制也不会对比**（Roborazzi 只在上面两个任务里生效），
所以日常门禁不会因为它变慢或变红。

## 新增一个 golden 的写法

```kotlin
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun settingsLight() {
        compose.setContent {
            MaterialTheme { SettingsContentPreview(isDark = false) }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings_light.png")
    }
}
```

三条经验：

1. **别直接渲染整页 Composable**——`SettingsScreen` 依赖 ViewModel/prefs/NAS 状态，JVM 里起不来。
   把「纯展示层」抽成一个无副作用的 `XxxContent(...)`（或直接测组件），再截它。
2. **固定 `qualifiers`**（尺寸 + dpi + 语言），否则换机器尺寸不同、基准图必红。
3. **动态内容要钉死**：时间、随机数、照片数量都要传参，别读系统时钟。

## 边界（别指望它）

- 截的是 **Compose 的栅格化结果**，不是真机 GPU：`RenderEffect`/AGSL 玻璃折射、Genie 动画、
  HDR 显示这些走硬件管线的效果，JVM 里画不出来（会退化成纯色/无效果）。**玻璃的"质感"仍要真机看**。
- 字体度量与真机有细微差异（Robolectric 用宿主字体渲染），所以**别做「文字精确到像素」的断言**，
  只做「整页结构/颜色块/徽标位置」级别的回归。
- 首次跑会下载 Robolectric 原生图形运行时（约 100MB），之后走缓存。
