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

# 对比（差异图落在 build/outputs/roborazzi/；⚠️ 缺 golden 时静默绿，r588 实测）
./gradlew :app:compareRoborazziDebug

# 回归门禁（缺图红 + 像素漂移红，r588 负向探针实测；出货前跑这个）
./gradlew :app:verifyRoborazziDebug

# 只跑某一个：--tests 过滤实测失效（No tests found for given includes，r588），全量跑约 1m40s
./gradlew :app:recordRoborazziDebug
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

## r588：ComposablePreviewScanner 预览回归（测试源集 @Preview 自动进回归）

**链路**：`testImplementation io.github.sergio-sastre.ComposablePreviewScanner:android:0.10.0` →
`AndroidComposablePreviewScanner().scanPackageTrees("com.liangqing.photos.preview").getPreviews()` →
`ParameterizedRobolectricTestRunner` 每个 @Preview 一条用例 → `captureRoboImage`。
不用 Roborazzi 插件的 generateComposePreviewRobolectricTests（对测试源集扫描时机不确定）。

**三个文件**（都在 `app/src/test/java/com/liangqing/photos/preview/`）：
- `ComponentPreviews.kt`：11 个预览（NAS 瓦片/设置项/两档分割线/徽标行 × 浅深 + r589 EXIF 面板单条），只包既有产码构件+假数据。
  **internal 不是 public**（Slack lint ComposePreviewPublic 会拦，lint 查测试源集）；深浅显式传 isDarkTheme。
- `PreviewScreenshotTest.kt`：参数化截图。companion 的参数方法**必须 @JvmStatic**；
  golden 名 `preview_<methodName>_<light|dark>.png`（@Preview 的 name 跨函数重名，只用 name 会互相覆盖）。
- `PreviewScanCoverageTest.kt`：plain 门禁护栏——断言扫描数 ≥11 且含浅+深；CPS 链路或预览失效当场红。

**跑法**：录制 `:app:testDebugUnitTest -Proborazzi.test.record=true`（或 recordRoborazziDebug）；
门禁 `:app:verifyRoborazziDebug`。golden 落 `app/build/outputs/roborazzi/preview_*.png`（build/ 不入库，
新克隆先 record 再 verify）。

**加覆盖面**：在 ComponentPreviews.kt 加一个 internal @Preview 函数即自动多一条回归用例；
record 一次补 golden。设置页/回收站页等「VM 依赖重」的页面也走这条路（包纯展示构件，不拆产码）。

**坑（r588 实测，详见 HANDOFF 第六节 20–23）**：
- compare 缺 golden 静默绿 ⇒ 门禁只认 verify；
- 测试写 `build/intermediates/roborazzi/`，finalize 任务整目录拷到 outputs ⇒ 清 artefact 要两目录都删；
  只删文件还可能被 build cache 快照复活 ⇒ 加 `--rerun-tasks`；
- verify 红时会留 `_actual.png`/`_compare.png` 差异图，也会被 finalize 拷进 outputs，清的时候一起删。

## r589：EXIF 详情面板预览（固定深色构件只放单条）

`InfoPanelPreview`：`MediaInfoPill`（收起胶囊）+ `MediaInfoSheet`（展开抽屉）同框，假 EXIF 全字段
（机型/镜头/焦距/光圈/快门/ISO/坐标/地名），黑底 Box 承载。**只有一条预览、不分浅深**：
抽屉背景固定 `0xFF1C1C1E`、查看器底固定 `Color.Black`（MediaInfoSheet.kt），与系统深浅无关——
放两条只会得到逐像素相同的两张图。golden=`preview_InfoPanelPreview_light.png`（CPS 无 uiMode 时归 light）。

设备侧双主题仍要拍（验「没有浅色泄漏进查看器」）：r589 实测浅/深抽屉逐行一致，
截图 `.shots/r589_light.png` / `r589_dark.png` / `r589_fallback.png`（revoke ACCESS_MEDIA_LOCATION 态，
验拍摄时间兜底过纠偏闸：显示正确年份而非 58847）。**面板区域两主题相同是设计使然，别当回归红**。

## r590：按地点分组（手机图集页，首批④）

**无新增 @Preview**：分组头/网格复用既有构件（GalleryGrouping 组头与 FOLDER 同路径），
护栏走 JVM 断言（PlaceGroupingTest 5 + GalleryGroupingTest PLACE 3 + AlbumPipelineTest 2），
preview golden 维持 11 张不变（verify 绿）。

**设备侧双主题实拍**（模拟器 emulator-5554，434）：
- `.shots/r590_light.png`：Pictures 11 张按地点三组——Chengdu Jinniu District 2 张 / Dongcheng 1 张 / 未知地点 8 张；组头左缘 43px、计数右缘与 FOLDER 组同口径；
- `.shots/r590_dark.png`：纯黑底、组头白字、计数浅灰，逐组与浅色一致；验完还原浅色；
- 隐私链：关「元数据里显示地点」⇒ dock 分组段无「按地点」、网格退平铺、桶缓存 `<map />`；开回 ⇒ 档回归+索引重建（dump 序列 r590_ui37–48 已清，结论入 HANDOFF 1.9）；
- 干净包冷启动快验：PLACE 持久化+三组+卡片地点行「· Dongcheng」。

**模拟器 Geocoder 英文标签是 locale 使然**（Chengdu Jinniu District / Dongcheng），
真机 zh_CN 预期中文；**别当回归红、别为它改 labelOf**（HANDOFF 第六节 29）。

**探针**：`.shots/mk_gps_probe.py`（GPS IFD 度分秒 RATIONAL + DateTimeOriginal）→
/sdcard/Pictures/lq-r590-{cd1,cd2,bj,nogps}.jpg；验完已 rm + content delete（No result found）。
播种后若图集少照片：先查 `is_pending`（MediaProvider 对 App 隐藏 pending 行，HANDOFF 第六节 27）。

## r967：图集族 golden（`AlbumFamilyScreenshotTest`）

7 张：`AppAlbumCard` 浅/暗（选中态，钉 16dp 封面圆角 + 选中蒙层）、`CleanupScopeSection` 浅/暗（钉 9dp 小按钮）、
`AlbumCleanupScopePage` 浅/暗（钉 8dp 缩略图 / 兜底封面色 / 分段控件滑块底 / fillStrong）、`OtherAlbumsScreen` 浅（钉 8dp 缩略图）。

这批的来源是 P1-16 图集族 50 处字面量同值搬移：**改前先 record、改后再 record，PIL `bbox None`** 才算过。
跑法：`:app:testDebugUnitTest --tests com.tabula.v3.ui.components.AlbumFamilyScreenshotTest -Proborazzi.test.record=true --rerun-tasks`。

⚠️ **截不到的部分**：对话框 / 底部抽屉 / 下拉菜单（`AlbumDialogs`、`AlbumPickerDialog`、`AlbumSelectionSheet`、
`AlbumTopBarArea` 的菜单）在 Robolectric 里是独立 window，`onRoot()` 拿不到；`AlbumTagManagementScreen` /
`AlbumViewScreen` 依赖 ViewModel 起不来。这些只能靠「逐位同值」推理或真机截图。

## r968：查看器族预览（`ComponentPreviews` 加 4 张）

`ViewerOcrPanelPreview`（OCR 浮层：抽屉底 / 「收起」链接蓝 / 小圆角）、`ViewerActionPillPreview`（#141416 62% 胶囊底）、
`ViewerSwipeHintUpPreview`（本机档上滑绿）、`ViewerSwipeHintDownPreview`（NAS 档下滑灰）。
都是**固定深色**构件，所以只有一条（`_light` 后缀），不出浅深两张。

手势提示条的透明度按 `progress` 走，一帧只能看一条 —— 上滑用 `progress = { -1f }`，下滑用 `{ 1f }`，另一个自然透明。

**这条路的边界（r968 实测）**：`MediaInfoSheet` 里视频进度条的 3dp 圆角、错误态 `#FF6B6B`、控制栏渐层，
要真视频播放 / 真失败才画得出来，预览里看不到，只能靠「逐位同值」推理。
