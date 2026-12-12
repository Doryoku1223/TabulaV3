package com.tabula.v3.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.tabula.v3.data.model.Album
import com.tabula.v3.data.model.CleanupScope
import com.tabula.v3.data.repository.AlbumCleanupEngine
import com.tabula.v3.data.repository.AlbumCleanupInfo
import com.tabula.v3.ui.screens.OtherAlbumsScreen
import com.tabula.v3.ui.theme.ClassicDesign
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LocalDesignSpec
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * r967（P1-16 图集族字面量收口）：**图集族 golden**。
 *
 * 本轮把图集族的 `Color(0x…)` / `RoundedCornerShape(数字.dp)` 逐个换成 token（同值搬移）。
 * 验收方式是**改前改后逐像素零差异**（PIL `ImageChops.difference(...).getbbox() == None`），
 * 不是肉眼看 —— 这张文件就是那批截图。
 *
 * 覆盖面：`AppAlbumCard`（封面 16dp + 选中蒙层）、`CleanupScopeSection`（9dp 胶囊 + 绿/红/橙的
 * 调用方）、`AlbumCleanupScopePage`（8dp 缩略图 + 兜底封面色 + 模式切换选中底 + fillStrong）、
 * `OtherAlbumsScreen`（8dp 缩略图）。弹层类（对话框 / 底部抽屉 / 下拉菜单）与 VM 重的
 * 页面（标签管理 / 查看器）**不在**这里，见 docs/HANDOFF.md `## r967` §五。
 *
 * 跑法见 docs/SCREENSHOT-TESTS.md。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class AlbumFamilyScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    /** 固定时间，避免「创建时间」参与布局后每跑一次都不同。 */
    private val fixedNow = 1_700_000_000_000L

    private val albums: List<Album> = listOf(
        // coverImageId / color 都为 null ⇒ 走 `#7986CB` 兜底封面色那条分支
        Album(id = "a1", name = "旅行", coverImageId = null, color = null, imageCount = 12),
        Album(id = "a2", name = "家人", coverImageId = 42L, color = 0xFF5E5CE6, imageCount = 340),
        Album(id = "a3", name = "截图", coverImageId = 43L, color = 0xFFFF9F0A, imageCount = 8)
    )

    @Test
    fun albumCardLightGolden() {
        val isDark = false
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalIsDarkTheme provides isDark, LocalDesignSpec provides ClassicDesign.Light) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(LqColor.background(isDark))
                            .padding(24.dp)
                    ) {
                        AppAlbumCard(
                            album = albums[0],
                            coverImage = null,
                            onClick = {},
                            onLongClick = {},
                            isSelectionMode = true,
                            isSelected = true,
                            textColor = LqColor.primaryText(isDark),
                            secondaryTextColor = LqColor.secondaryText(),
                            isDarkTheme = isDark,
                            disableImageLoading = true
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r967_album_card_light.png")
    }

    @Test
    fun albumCardDarkGolden() {
        val isDark = true
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalIsDarkTheme provides isDark, LocalDesignSpec provides ClassicDesign.Dark) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(LqColor.background(isDark))
                            .padding(24.dp)
                    ) {
                        AppAlbumCard(
                            album = albums[0],
                            coverImage = null,
                            onClick = {},
                            onLongClick = {},
                            isSelectionMode = true,
                            isSelected = true,
                            textColor = LqColor.primaryText(isDark),
                            secondaryTextColor = LqColor.secondaryText(),
                            isDarkTheme = isDark,
                            disableImageLoading = true
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r967_album_card_dark.png")
    }

    @Test
    fun cleanupScopeSectionLightGolden() {
        val isDark = false
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalIsDarkTheme provides isDark, LocalDesignSpec provides ClassicDesign.Light) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(LqColor.background(isDark))
                            .padding(24.dp)
                    ) {
                        CleanupScopeSection(
                            scope = CleanupScope(),
                            onScopeChange = {},
                            accentColor = LqColor.AccentBlue,
                            textColor = LqColor.primaryText(isDark),
                            secondaryTextColor = LqColor.secondaryText(),
                            isDarkTheme = isDark,
                            context = context,
                            onScan = {},
                            onScanNas = {}
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r967_cleanup_scope_section_light.png")
    }

    @Test
    fun cleanupScopeSectionDarkGolden() {
        val isDark = true
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalIsDarkTheme provides isDark, LocalDesignSpec provides ClassicDesign.Dark) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(LqColor.background(isDark))
                            .padding(24.dp)
                    ) {
                        CleanupScopeSection(
                            scope = CleanupScope(),
                            onScopeChange = {},
                            accentColor = LqColor.AccentBlue,
                            textColor = LqColor.primaryText(isDark),
                            secondaryTextColor = LqColor.secondaryText(),
                            isDarkTheme = isDark,
                            context = context,
                            onScan = {},
                            onScanNas = {}
                        )
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r967_cleanup_scope_section_dark.png")
    }

    @Test
    fun albumCleanupScopePageLightGolden() {
        captureScopePage(isDark = false, "build/outputs/roborazzi/r967_album_cleanup_scope_light.png")
    }

    @Test
    fun albumCleanupScopePageDarkGolden() {
        captureScopePage(isDark = true, "build/outputs/roborazzi/r967_album_cleanup_scope_dark.png")
    }

    private fun captureScopePage(isDark: Boolean, path: String) {
        val spec = if (isDark) ClassicDesign.Dark else ClassicDesign.Light
        val infos = listOf(
            AlbumCleanupInfo(
                album = albums[0],
                state = AlbumCleanupEngine.State.IDLE,
                analysisProgress = 0f,
                totalGroups = 0,
                processedGroups = 0,
                isCompleted = false
            ),
            AlbumCleanupInfo(
                album = albums[1],
                state = AlbumCleanupEngine.State.COMPLETED,
                analysisProgress = 1f,
                totalGroups = 10,
                processedGroups = 10,
                isCompleted = true
            )
        )
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalIsDarkTheme provides isDark, LocalDesignSpec provides spec) {
                    AlbumCleanupScopePage(
                        albums = albums.toImmutableList(),
                        albumCleanupInfos = infos.toImmutableList(),
                        selectedAlbumIds = persistentSetOf("a1"),
                        analyzingAlbumId = null,
                        analysisProgress = 0f,
                        onToggleAlbum = {},
                        onSwitchToGlobal = {},
                        onDismiss = {},
                        onStartCleanup = {},
                        nowMillis = fixedNow,
                        onStartPeriodsCleanup = {}
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage(path)
    }

    @Test
    fun otherAlbumsScreenLightGolden() {
        val isDark = false
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalIsDarkTheme provides isDark, LocalDesignSpec provides ClassicDesign.Light) {
                    OtherAlbumsScreen(
                        albums = albums.toImmutableList(),
                        allImages = persistentListOf(),
                        onAlbumClick = {},
                        onPinAlbum = {},
                        onNavigateBack = {}
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/r967_other_albums_light.png")
    }
}
