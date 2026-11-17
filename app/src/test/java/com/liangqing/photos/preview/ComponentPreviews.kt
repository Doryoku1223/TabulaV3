package com.liangqing.photos.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.tabula.v3.ui.components.GlassCardDivider
import com.tabula.v3.ui.components.GlassDivider
import com.tabula.v3.ui.components.LivePhotoMiniBadge
import com.tabula.v3.ui.components.NasGalleryTile
import com.tabula.v3.ui.screens.SettingsItem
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