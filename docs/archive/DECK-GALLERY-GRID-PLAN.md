# DeckGalleryGrid.kt 抽取 Runbook（r158(夜间续) 产出，日间专项照此执行）

> 背景：AlbumsGridContent 抽取夜间两败（r146/r161，各 145 编译错回滚）——失败根因是**没画依赖图就动手**。
> 本 runbook 基于 r158(夜间续) 对 DeckScreen.kt 的机器辅助依赖分析（剔除注释/字符串后逐符号溯源），
> r156 的 7 构件 internal 化已扫清最大障碍。

## 抽取对象（DeckScreen.kt，行号以 r158 后为基准，动手前先 rg 重对）

| 函数 | 行范围 | 大小 | 文件内依赖 |
|---|---|---|---|
| `AlbumsGridContent` | 2233–2609 | 377 行 | 只依赖 AlbumBulkActionSheet |
| `CleanupCheckpointEffects` | 2610–2717 | 108 行 | 无（DeckAlbumArgs 等同包可见） |
| `AlbumBulkActionSheet` | 2718–2754 | 37 行 | 无 |

## 已验证的关键事实

1. **三函数间**仅 `AlbumsGridContent → AlbumBulkActionSheet` 一条依赖，一起搬即消。
2. **反向依赖为零**：调用点全部留在 DeckScreen.kt（CleanupCheckpointEffects@453、
   AlbumsGridContent@1268、AlbumBulkActionSheet@2578——最后一个在 AlbumsGridContent 体内，随迁）。
   同包 `internal fun` 直接可见，DeckScreen 侧无需任何改动。
3. `DeckListKind`/`NasGalleryRow`/`NasGalleryRows` 在 DeckScreen 里用的是**全限定名**（无 import），
   代码原样搬过去即可，新文件也不需要 import。
4. `DeckAlbumArgs`/`DeckDisplayArgs`/`DeckFeatureArgs`/`DeckCleanupArgs` 留在 DeckScreen.kt
   （同包免 import）。

## 步骤

1. 新建 `app/src/main/java/com/tabula/v3/ui/screens/DeckGalleryGrid.kt`，
   包名 `com.tabula.v3.ui.screens`，三函数改为 `internal fun` 原样迁入。
2. 新文件 import 按下面清单（42 条，已与 DeckScreen.kt 现有 import 逐一核对存在）。
3. DeckScreen.kt 删除三个函数体；编译后按**告警**清理 DeckScreen 里变成未使用的 import
   （只删告警点名的，别凭感觉）。
4. 门禁（顺序执行，任何一步不过就回滚）：
   - `cmd //c ".\\gradlew.bat :app:assembleDebug --rerun-tasks"`（全量！增量虚报 254）
   - dexdump：新文件三函数各 <250；DeckScreen 主函数/DeckContent 不受影响（这三函数不在主函数体内）
   - `:app:testDebugUnitTest --rerun-tasks`（基线 555/0/8）
   - aapt2 核对包内版本与文件名一致
5. 出货 + spec 顺延 + HANDOFF 第 8 节待办 2 标记完成。

## 新文件 import 清单（42 条）

```kotlin
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.data.preferences.RecommendMode
import com.tabula.v3.data.preferences.SwipeStyle
import com.tabula.v3.data.preferences.TagSelectionMode
import com.tabula.v3.data.repository.AlbumCleanupBatch
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.LocalImageRepository
import com.tabula.v3.ui.components.ActionIconButton
import com.tabula.v3.ui.components.AlbumEditDialog
import com.tabula.v3.ui.components.CategorizedAlbumsView
import com.tabula.v3.ui.components.TAGS_PER_ROW
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.TabulaColors
import com.tabula.v3.ui.util.HapticFeedback
```

> 可能还差零星 material3 通配符号（ModalBottomSheet/ExperimentalMaterial3Api 等，
> 来自 DeckScreen 的通配 import 或同包文件）——编译报什么补什么，每次补完重编译。
> 预期收益：DeckScreen.kt 2834 → ~2310 行。
