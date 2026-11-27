# 死代码普查（r922，快照 HEAD=034931bb）

> 起因：r917 删掉 `MainActivity.performDelete`（43 行）—— 它**从初始提交起零引用**，一直没人发现。
> 本轮做了一次系统普查。**结论：private/internal 层已经基本干净，残留大头在 public API 层。**

## 0. 方法与可复现性

- 范围：`app/src/main/java` + `app/src/test/java` + `app/src/androidTest/java`，625 个 `.kt`（主源 349 个 / 92,895 行），
  扫到 **1352 个 private/internal 声明**。
- 方法：自写 Kotlin 词法器（处理注释、普通/raw 字符串、`$模板`、`"""` 四引号边界）→ **词边界**计数 →
  按作用域判定（顶层 private=本文件、类成员 private=所属类体、internal=全模块）→ 剔
  `@Composable` / `@Preview` / `@Suppress` / `override` / data class 属性 / Room `@Dao`/`@Query` /
  Manifest 入口类 / docs 记录保留 / 测试字符串钉住。
- **召回验证**：把扫描器回放到 `900d709c^`（r917 之前），**能准确抓出 `performDelete`**。
- ⚠️ 已知盲区：① 调用链死代码（只在死代码内部被调）只对主候选做了检查；② 极短标识符
  （`it`/`scope`/`lock`）在同名局部变量多的文件里可能被掩盖；③ 未扫 `app/src/debug`（仅 1 个 .kt），无 Java 源码。

## 1. private / internal 层：**基本干净**

| 符号 | 位置 | 行数 | 判定 |
|---|---|---|---|
| `REFRACTION_STRENGTH_DP` | `liquidglass/GlassRefraction.kt:72` | 1 | **唯一 A 档**，但 **r922 决定不删**：它是死常量，可那一行 KDoc 是 7dp 这个数值的唯一解释，删了说明就没了 |
| `CacheOnlyNotice` | `liangqing/ui/CollectionPages.kt:1195-1225` | 31 | `@Composable`；全仓唯一提及是测试里的 **assertFalse**（"不再使用缓存态手动重扫入口"）⇒ 事实上已弃用。**若哪天允许动 Composable，这是最值得删的一条** |
| `calculateGenieVertices` | `components/GenieEffect.kt:382-483` | 102 | r161 决策「保留作为参考」+ r532 落 `@Suppress` + HANDOFF 存档明文记录 |
| `calculateGenieVerticesUpward` | 同上 `:491-590` | 100 | 同上 |
| `drawPhysicalGlassEffect` | `components/PhysicalLiquidGlass.kt:1347-1451` | 105 | r384 死分支「与 Impl 成对保留」+ HANDOFF 记录 |
| `isNewerVersion` / `fetchLatestRelease` | `ui/screens/AboutScreen.kt:900-967` | 66 | r508 挂账的更新检查链路，**明示不许清** |

**A 档 1 行 / B 档 0 个 / C 档 6 个 404 行。**

> 也就是说：这一层已经被 r520 / r532 / r913 / r917 清得差不多，剩下 6 条**全是 `@Suppress` + 文档双重留证的显式保留项**。

## 2. public 层：真正的大头 —— 54 个零引用公共 API / 575 行

r917 那个 `performDelete` 本来就是 public。所以「写完没接上」的残留主要堆在这一层。

判定比 private 层更保守（public 可能是有意预留），故单列 A′ / B′ / C′。

### 2.1 A′：零引用且无保留证据（54 个 / 575 行）

| 文件 | 个数 | 行数 | 符号 |
|---|---|---|---|
| `data/repository/SystemAlbumSyncManager.kt` | 9 | 116 | `deleteSystemAlbum` `renameSystemAlbum` `findNewUriInSystemAlbum` `findNewUrisInSystemAlbum` `isAlbumSynced` `getSystemAlbumImageCount` `syncAlbumToSystem` `syncImage` `getImageBucketName` |
| `data/cache/ImageHashCache.kt` | 5 | 85 | `getHash` `saveHash` `cleanupStaleHashes` `getStats` `clearAll` |
| `data/repository/AlbumManager.kt` | 8 | 78 | `getHiddenAlbums` `getExcludedAlbums` `getAllAlbums` `addImageToAlbum` `getAlbumsForImage` `getAlbumIdsForImage` `getImageUrisForKeys` `getCleanableUrisForAlbum` |
| `data/repository/LocalImageRepository.kt` | 5 | 60 | `getAllImagesExcludingTabulaAlbums` `getImagesByRelativePath` `filterImagesByAlbumPath` `getImagesPaged` `getAllBuckets` |
| `data/repository/AlbumCleanupEngine.kt` | 5 | 50 | `getGroupIdForIndex` `isLastInGroup` `getCurrentAlbumId` `getCleanupProgress` `markGroupProcessed` |
| `data/preferences/AppPreferences.kt` | 7 | 47 | `recordImagePicked` `isImageInCooldown` `recordImagesPicked` `isSimilarGroupInCooldown` `saveGroupImageCount` `clearAllAlbumCleanupState` `saveGroupImageKeys` |
| `data/repository/CardPlaceResolver.kt` | 1 | 30 | `probeRecentPhotos` |
| `data/model/ImageFile.kt` | 1 | 22 | `fromCursor` |
| `data/repository/FileOperationManager.kt` | 1 | 19 | `restoreFromTrash` |
| `data/repository/AlbumUsageTracker.kt` | 2 | 18 | `getAlbumStats` `clearAlbumRecords` |
| `di/PreloadingManager.kt` | 1 | 15 | `preloadImmediate` |
| `data/repository/StorageStatsManager.kt` | 1 | 9 | `clearScanResult` |
| `di/CoilSetup.kt` | 1 | 9 | `getCacheStats` |
| `data/repository/RecycleBinManager.kt` | 1 | 4 | `getRecycleBinCount` |
| `index/IndexEntities.kt` | 2 | 4 | `mediaTypeToString` `stringToMediaType` |
| `index/LocalIndexRunner.kt` | 1 | 3 | `poke` |
| `index/RoomMediaFeatureStore.kt` | 1 | 2 | `nasVerdictCount` |
| `app/NasSyncViewModel.kt` | 1 | 2 | `isCacheStale` |
| `data/repository/NasDuplicatePolicy.kt` | 1 | 2 | `totalWasted` |

**关键判断：这批不是「链路没接上」，而是「旧 API 被新 API 取代后没删」。**
- `ImageHashCache` 实际走 `getHashesBatch` / `saveHashesBatch`，单条版是旧接口
- `SystemAlbumSyncManager` 实际用 `createBucket` / `addImageToSystemAlbum` / `moveImageToBucket`，
  那 9 个属于**旧的系统相册同步链路**

**另有 4 个私有辅助函数只被这些死 API 调用**（附随死码，删主 API 时要一起删）：
`queryImagesExcludingTabulaAlbums`、`queryImagesWithBundle`、`recentImageUris`、`scanMediaFolder`。

### 2.2 B′：37 个 / 279 行（零引用但不敢直接删）

- 设计令牌 / 公共常量：`ui/theme/Theme.kt` 10 个（`CardGradientStart/End`、`BackgroundStart/Middle/End`、
  `GlassSurfaceLight/Dark`、`CardBackground`、`CardBorder`、`TextOnGlass`）、`LiquidGlass.kt` 8 个（`LiquidGlassColors` + 7 色）、
  `GlassDivider.kt` 3 个、`SettingsSpacing.PageTop`、`PhysicalLiquidGlass.isPhysicalLiquidGlassSupported`、
  `GlassShape.concentric`（docs 提及 7 处）、`LqDocTokens.ParagraphGap`
- 其它：`NasSyncViewModel` 3 个（`nasDupExpanded` / `AUTO_SCAN_EVERY_TIME` / `runTailProbe`，docs 有提及）、
  `AlPreferences` 3 个、`AlbumManager.hiddenAndExcludedCount`、`GenieEffect.createGenieBitmap`（41 行）、
  `DragSelectState.itemDragReceiver`（23 行）、`TabulaWidgetProvider.updateAllWidgets`、`NasReceiptPolicy.NasReceipt`（33 行）

**设计令牌零引用是「设计系统先行定义、界面还没用上」，属正常，不建议删。**

### 2.3 C′：16 个 / 72 行（不能删）

data class 属性、`@Suppress` 的 `MainActivity.albumMappings`（注释写明保守保留）、
测试字符串钉住的 `GlassShape.FullBleed` / `ParagraphGap`。

另有 **16 个零引用 `@Composable`**（`LiquidGlassCard/Bar/Settings/Sheet`、`AdaptiveGlassBox`、`GlassOptionItem`、
`GlassDialogContainer`、`InfoDetailTrigger`、`OnboardingDialog`、`IosLiquidGlass`、`SettingsSliderItem`、
`BottomIndicator`、`albumGridColumns`、`rememberSnackbarState`、`rememberDragSelectState`、`gridDragHandler`）
—— 按规则归 C，但**大概率是真死的 UI 变体**。

## 3. 处置建议（未执行，待拍板）

| 批 | 规模 | 建议 |
|---|---|---|
| **批一**：`SystemAlbumSyncManager` 那 9 个 + 4 个附随私有函数 | ~150 行 | **优先做**。旧同步链路已被新链路取代，语义清楚、不涉及 UI |
| **批二**：`ImageHashCache` 5 个单条 API | 85 行 | 同理，batch 版已取代 |
| **批三**：其余 A′ 零散项（约 30 个） | ~200 行 | 按文件分批，每批一次门禁 |
| **批四**：16 个零引用 `@Composable` | 未计 | **需单独评估**：Compose 编译器会生成代码，且可能有 preview/调试用途 |
| B′ 设计令牌 | 279 行 | **不动**，这是设计系统的正常前置定义 |

⚠️ **每批删完必须跑门禁**：这些符号零引用是静态结论，但本仓库有 `SourceScan` 这类读源码的护栏，
删掉后可能让某条护栏的 `contains` 变假绿（而不是变红）—— 那种情况门禁看不出来，只能人工核对。
