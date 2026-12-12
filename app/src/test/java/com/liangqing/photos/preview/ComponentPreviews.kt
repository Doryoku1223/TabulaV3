package com.liangqing.photos.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.liangqing.photos.deck.DeckListKind
import com.liangqing.photos.deck.NasGalleryRow
import com.tabula.v3.ui.components.ExifSnapshot
import com.tabula.v3.ui.components.FileFacts
import com.tabula.v3.ui.components.GlassCardDivider
import com.tabula.v3.ui.components.GlassDivider
import com.tabula.v3.ui.components.LivePhotoMiniBadge
import com.tabula.v3.ui.components.MediaInfoBuilders
import com.tabula.v3.ui.components.MediaInfoPill
import com.tabula.v3.ui.components.MediaInfoSheet
import com.tabula.v3.ui.components.OcrTextSheet
import com.tabula.v3.ui.components.SwipeHintLayers
import com.tabula.v3.ui.components.ViewerActionPill
import com.tabula.v3.ui.components.ViewerSwipeHints
import com.tabula.v3.ui.components.NasGalleryTile
import com.tabula.v3.ui.screens.SettingsItem
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.LqColor
import com.tabula.v3.ui.theme.LqFont

/**
 * r588：测试源集预览——CPS 扫描这些 @Preview 生成截图回归用例。
 * 只包既有产码构件 + 假数据，产码零改动；深浅色显式传 isDarkTheme，渲染确定。
 * 选件口径：JVM 可渲染（无网络/无 ViewModel/无真实 URI），且是跨页一致性规矩的承载件
 * （NAS 瓦片栅格、设置项、两档分割线、徽标）。
 */
@Composable
private fun PreviewSurface(dark: Boolean, content: @Composable () -> Unit) {
    Box(
        Modifier
            .background(LqColor.background(dark))
            .padding(16.dp)
    ) { content() }
}

@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun NasTileLight() {
    PreviewSurface(dark = false) {
        NasGalleryTile(
            row = NasGalleryRow(kind = DeckListKind.NAS_ONLY, count = 128),
            onClick = {},
            textColor = LqColor.primaryText(false),
            secondaryTextColor = LqColor.secondaryText(false),
            isDarkTheme = false,
            modifier = Modifier.width(120.dp)
        )
    }
}

@Preview(name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun NasTileDark() {
    PreviewSurface(dark = true) {
        NasGalleryTile(
            row = NasGalleryRow(kind = DeckListKind.QUARANTINE, count = 5, fromCache = true),
            onClick = {},
            textColor = LqColor.primaryText(true),
            secondaryTextColor = LqColor.secondaryText(true),
            isDarkTheme = true,
            modifier = Modifier.width(120.dp)
        )
    }
}

/**
 * r970：四清单共用的宫格/列表浏览件（NAS 族 40 处视觉字面量都在它下游）。
 *
 * 三个 NAS 页面都要 ViewModel，JVM 预览渲染不了整屏；这里只搭「无网络、无 ViewModel」的
 * 假数据，把宫格封面圆角、方签、实况徽标、选中圈与列表行一次性钉成基线。
 */
private fun nasBrowserItems() = listOf(
    com.liangqing.photos.ui.BrowserItem("a", "IMG_0001", "2026-12-11 09:12", false, isLive = true),
    com.liangqing.photos.ui.BrowserItem("b", "IMG_0002", "2026-12-11 09:13", false, badges = listOf("录屏")),
    com.liangqing.photos.ui.BrowserItem("c", "VID_0003", "2026-12-11 09:14", true),
    com.liangqing.photos.ui.BrowserItem("d", "IMG_0004", "2026-12-11 09:15", false)
)

@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun NasBrowserGridLight() {
    PreviewSurface(dark = false) {
        com.liangqing.photos.ui.MediaBrowser(
            items = nasBrowserItems(),
            // 非选择模式：右上「录屏」方签（3dp 圆角）与右下实况徽标才会画出来。
            mode = com.liangqing.photos.ui.MediaViewMode.GRID,
            selected = emptySet(),
            onToggle = {},
            selectionMode = false,
            onSelect = {},
            onDeselect = {},
            columns = 2,
            tileColor = LqColor.fillStrong(false),
            textColor = LqColor.primaryText(false),
            secondaryTextColor = LqColor.secondaryText(false),
            modifier = Modifier.width(240.dp).height(240.dp),
            thumbnail = { _, m -> Box(m.fillMaxSize().background(LqColor.AccentBlue.copy(alpha = 0.25f))) }
        )
    }
}

@Preview(name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun NasBrowserListDark() {
    PreviewSurface(dark = true) {
        com.liangqing.photos.ui.MediaBrowser(
            items = nasBrowserItems(),
            // 选择模式：右侧 22dp 选中圈（列表行那一条分支）。
            mode = com.liangqing.photos.ui.MediaViewMode.LIST,
            selected = setOf("b"),
            onToggle = {},
            selectionMode = true,
            onSelect = {},
            onDeselect = {},
            tileColor = LqColor.fillStrong(true),
            textColor = LqColor.primaryText(true),
            secondaryTextColor = LqColor.secondaryText(true),
            modifier = Modifier.width(300.dp).height(240.dp),
            thumbnail = { _, m -> Box(m.fillMaxSize().background(LqColor.AccentBlue.copy(alpha = 0.25f))) }
        )
    }
}

@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun SettingsItemLight() {
    PreviewSurface(dark = false) {
        Column(Modifier.background(LqColor.card(false), RoundedCornerShape(20.dp))) {
            SettingsItem(
                icon = Icons.Rounded.LocationOn,
                iconTint = LqColor.AccentBlue,
                title = "显示地点",
                value = "已开启",
                textColor = LqColor.primaryText(false),
                secondaryTextColor = LqColor.secondaryText(false),
                onClick = {}
            )
        }
    }
}

@Preview(name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun SettingsItemDark() {
    PreviewSurface(dark = true) {
        Column(Modifier.background(LqColor.card(true), RoundedCornerShape(20.dp))) {
            SettingsItem(
                icon = Icons.Rounded.PhotoLibrary,
                iconTint = LqColor.AccentBlue,
                title = "手机图集",
                value = "22 个",
                textColor = LqColor.primaryText(true),
                secondaryTextColor = LqColor.secondaryText(true),
                onClick = {}
            )
        }
    }
}

@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun CardDividerLight() {
    PreviewSurface(dark = false) {
        Column(
            Modifier
                .width(320.dp)
                .background(LqColor.card(false), RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Text("文字索引", fontSize = LqFont.Body, color = LqColor.primaryText(false))
            Spacer(Modifier.height(12.dp))
            GlassCardDivider(isDarkTheme = false)
            Spacer(Modifier.height(12.dp))
            Text("8950 / 27681", fontSize = LqFont.Caption, color = LqColor.secondaryText(false))
        }
    }
}

@Preview(name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun CardDividerDark() {
    PreviewSurface(dark = true) {
        Column(
            Modifier
                .width(320.dp)
                .background(LqColor.card(true), RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Text("场景识别", fontSize = LqFont.Body, color = LqColor.primaryText(true))
            Spacer(Modifier.height(12.dp))
            GlassCardDivider(isDarkTheme = true)
            Spacer(Modifier.height(12.dp))
            Text("2985 / 27681", fontSize = LqFont.Caption, color = LqColor.secondaryText(true))
        }
    }
}

@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun ItemDividerLight() {
    PreviewSurface(dark = false) {
        Column(
            Modifier
                .width(320.dp)
                .background(LqColor.card(false), RoundedCornerShape(20.dp))
        ) {
            SettingsItem(
                icon = Icons.Rounded.LocationOn,
                iconTint = LqColor.AccentBlue,
                title = "显示地点",
                value = "已开启",
                textColor = LqColor.primaryText(false),
                secondaryTextColor = LqColor.secondaryText(false),
                onClick = {}
            )
            GlassDivider(isDarkTheme = false)
            SettingsItem(
                icon = Icons.Rounded.PhotoLibrary,
                iconTint = LqColor.AccentBlue,
                title = "手机图集",
                value = "22 个",
                textColor = LqColor.primaryText(false),
                secondaryTextColor = LqColor.secondaryText(false),
                onClick = {}
            )
        }
    }
}

@Preview(name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun ItemDividerDark() {
    PreviewSurface(dark = true) {
        Column(
            Modifier
                .width(320.dp)
                .background(LqColor.card(true), RoundedCornerShape(20.dp))
        ) {
            SettingsItem(
                icon = Icons.Rounded.LocationOn,
                iconTint = LqColor.AccentBlue,
                title = "显示地点",
                value = "已开启",
                textColor = LqColor.primaryText(true),
                secondaryTextColor = LqColor.secondaryText(true),
                onClick = {}
            )
            GlassDivider(isDarkTheme = true)
            SettingsItem(
                icon = Icons.Rounded.PhotoLibrary,
                iconTint = LqColor.AccentBlue,
                title = "手机图集",
                value = "22 个",
                textColor = LqColor.primaryText(true),
                secondaryTextColor = LqColor.secondaryText(true),
                onClick = {}
            )
        }
    }
}

@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun BadgeRowLight() {
    PreviewSurface(dark = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LivePhotoMiniBadge()
            Spacer(Modifier.width(12.dp))
            Text(
                text = "录屏",
                color = Color.White,
                fontSize = LqFont.Micro,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(24.dp).background(LqColor.fillOnCard(false), RoundedCornerShape(6.dp)))
        }
    }
}

@Preview(name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun BadgeRowDark() {
    PreviewSurface(dark = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LivePhotoMiniBadge()
            Spacer(Modifier.width(12.dp))
            Text(
                text = "实况",
                color = Color.White,
                fontSize = LqFont.Micro,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(24.dp).background(LqColor.fillOnCard(true), RoundedCornerShape(6.dp)))
        }
    }
}

/** r589：EXIF 详情面板（胶囊 + 抽屉）。抽屉固定深色（查看器暗底），与系统深浅无关，只放一条。 */
@Preview(name = "panel")
@Composable
internal fun InfoPanelPreview() {
    val info = MediaInfoBuilders.image(
        exif = ExifSnapshot(
            dateTimeOriginal = 1_790_000_000_000,
            make = "Xiaomi",
            model = "23127PN0CC",
            lensModel = "23mm f/1.6",
            focalLengthMm = 24.0,
            fNumber = 1.6f,
            exposureSeconds = 1.0 / 640,
            iso = 50,
            width = 4032,
            height = 3024,
            latitude = 30.66,
            longitude = 104.06
        ),
        file = FileFacts(
            name = "IMG_20261030_100812.jpg",
            sizeBytes = 3_600_000,
            modifiedMillis = 1_790_000_000_000,
            mime = "image/jpeg",
            folder = "DCIM/Camera"
        ),
        placeName = "成都市 金牛区"
    )
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        MediaInfoPill(
            info = info,
            expanded = false,
            onToggle = {},
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
        )
        MediaInfoSheet(info = info, onDismiss = {}, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * r968：查看器族字面量收口的像素证据（固定深色，不分浅深，所以只有一条）。
 *
 * - OCR 浮层：钉抽屉底 / 「收起」链接蓝 / 小圆角；
 * - 动作胶囊：钉 #141416 62% 胶囊底；
 * - 手势提示条：钉 20dp 胶囊与上滑绿 / NAS 下滑灰（提示条的透明度按 progress 走，一帧只能看一条）。
 */
@Preview(name = "ocr")
@Composable
internal fun ViewerOcrPanelPreview() {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.align(Alignment.BottomCenter)) {
            OcrTextSheet(
                text = "松下问童子，言师采药去。\n只在此山中，云深不知处。\n\n这一行用来验正文的滚动区与字色。",
                onDismiss = {}
            )
        }
    }
}

@Preview(name = "pill")
@Composable
internal fun ViewerActionPillPreview() {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ViewerActionPill(
                icon = Icons.Rounded.LocationOn,
                contentDescription = "隔离",
                onClick = {},
                backdropLayer = null
            )
            Spacer(Modifier.width(8.dp))
            ViewerActionPill(
                icon = Icons.Rounded.PhotoLibrary,
                contentDescription = "归类",
                onClick = {}
            )
        }
    }
}

@Preview(name = "hint-up")
@Composable
internal fun ViewerSwipeHintUpPreview() {
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        SwipeHintLayers(
            progress = { -1f },
            isExiting = false,
            canUp = true,
            canDown = false,
            hints = ViewerSwipeHints.local(context)
        )
    }
}

/**
 * r972：教程 / 引导族字面量收口的像素证据。
 *
 * 整屏可渲染（无网络、无 ViewModel）：教程页首屏就是手势页（220dp 卡片 20dp 圆角、
 * 说明行 16dp 圆角、红/绿/蓝三色指示器、深色档的 #D0D0D0 次要字）。
 * 深色档靠 CompositionLocal 传，不靠系统 night qualifier（与既有预览一致）。
 *
 * 首次引导弹窗（`OnboardingDialog`）**拍不了**：它走 `Dialog` 单开窗口，根节点有两个，
 * `captureRoboImage` 只能抓一个根 —— 那处 28dp 与四个占位渐变只做了值对照。
 */
@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun TutorialScreenLight() {
    androidx.compose.runtime.CompositionLocalProvider(LocalIsDarkTheme provides false) {
        com.tabula.v3.ui.screens.TutorialScreen(onNavigateBack = {})
    }
}

@Preview(name = "dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun TutorialScreenDark() {
    androidx.compose.runtime.CompositionLocalProvider(LocalIsDarkTheme provides true) {
        com.tabula.v3.ui.screens.TutorialScreen(onNavigateBack = {})
    }
}

/** 捐赠页：钉 `LqBrandTint` 两个品牌色（微信绿 / 支付宝蓝）。 */
@Preview(name = "light", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun SupportScreenLight() {
    androidx.compose.runtime.CompositionLocalProvider(LocalIsDarkTheme provides false) {
        com.tabula.v3.ui.screens.SupportScreen(onNavigateBack = {})
    }
}

@Preview(name = "hint-down")
@Composable
internal fun ViewerSwipeHintDownPreview() {
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        SwipeHintLayers(
            progress = { 1f },
            isExiting = false,
            canUp = false,
            canDown = true,
            hints = ViewerSwipeHints.nasQuarantine(context)
        )
    }
}