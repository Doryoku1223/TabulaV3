package com.liangqing.photos.ui

import androidx.compose.foundation.background
import com.tabula.v3.ui.components.lqScreenBackground
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModelProvider
import android.app.Application
import android.content.Context
import com.liangqing.photos.cache.NasScanReportRow
import com.liangqing.photos.nas.NasScanReport
import com.liangqing.photos.app.NasSyncViewModel
import com.tabula.v3.R
import com.tabula.v3.ui.components.LocalLiquidGlassEnabled
import com.tabula.v3.ui.screens.SettingsGroup
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.theme.TabulaColors
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.tabula.v3.ui.theme.LqColor

/**
 * 「同步历史报告」（spec 198，方案 A）。
 *
 * 一屏一行，点开看明细：清单缓存只留最新一份，这里补的是"上一轮到底发生了什么"。
 * 配色、卡片、字号全部沿用 NAS 同步页那一套，不新造构件。
 */
@Suppress("ComposeModifierMissing") // r529：页面级根/对称组件，调用方不传 modifier（导航直调），签名不动消报

@Composable
fun NasHistoryScreen(onBack: () -> Unit) {
    val application = LocalContext.current.applicationContext as Application
    val vm: NasSyncViewModel = viewModel(factory = ViewModelProvider.AndroidViewModelFactory(application))

    val isDarkTheme = LocalIsDarkTheme.current
    val backgroundColor = LqColor.background(isDarkTheme)
    val cardColor = when {
        LocalLiquidGlassEnabled.current -> TabulaColors.LiquidGlass.GlassSurface
        isDarkTheme -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val textColor = when {
        // 液态玻璃深色档是深色渐变底，必须白字。
        LocalLiquidGlassEnabled.current -> if (isDarkTheme) Color.White else Color.Black
        isDarkTheme -> Color.White
        else -> Color.Black
    }
    val secondaryTextColor = if (LocalLiquidGlassEnabled.current && isDarkTheme)
        Color(0xFFD0D0D0) else LqColor.secondaryText()

    LaunchedEffect(Unit) { vm.refreshScanHistory() }

    val rows = vm.scanHistory

    Column(
        Modifier
            .fillMaxSize()
            .then(lqScreenBackground(com.tabula.v3.ui.theme.LocalIsDarkTheme.current, backgroundColor))
            .statusBarsPadding()
    ) {
        // r754：观感统一到 LqTopBar（56dp / 12dp / 20sp 居中标题）
        com.tabula.v3.ui.components.LqTopBar(
            // task: i18n-tail-2
            title = stringResource(R.string.nas_sync_history_report),
            textColor = textColor,
            onBack = onBack
        )

        LazyColumn(
            Modifier
                .fillMaxSize()
                // r796：卡片列表页在 720dp 上原来一行横跨 688dp（与设置页 640dp 上限不是一套东西）。
                // 补白加在左右内边距上（天然对称），窄屏 wideSideGutter()=0 视觉零变化。
                .padding(horizontal = 16.dp + com.tabula.v3.ui.components.LqResponsive.wideSideGutter()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (rows.isEmpty()) {
                item {
                    SettingsGroup(cardColor) {
                        Column(Modifier.padding(16.dp), Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = secondaryTextColor)
                            Text(
                                stringResource(R.string.nhist_empty_hint),
                                fontSize = LqFont.Caption,
                                color = secondaryTextColor
                            )
                        }
                    }
                }
            }
            items(rows, key = { it.id }) { row ->
                ReportCard(row, cardColor, textColor, secondaryTextColor)
            }
            item { Spacer(Modifier.height(28.dp).navigationBarsPadding()) }
        }
    }
}

/** 一行历史；点开后是这一轮的明细。展开状态是本地 UI 状态，不进 ViewModel。 */
@Composable
private fun ReportCard(
    row: NasScanReportRow,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color
) {
    var expanded by remember { mutableStateOf(false) }
    // r199 ⑧：目录名单单独一层展开，默认收起 —— 几百条路径不该在明细一打开就糊满屏。
    var dirsExpanded by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val context = LocalContext.current
    SettingsGroup(cardColor) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(interactionSource = interaction, indication = null) { expanded = !expanded }
                .padding(16.dp),
            Arrangement.spacedBy(4.dp)
        ) {
            Text(formatReportTime(row.atMillis), fontSize = LqFont.Caption, color = secondaryTextColor)
            Text(
                NasScanReport.headline(row).resolve(context),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (row.outcome == NasScanReport.OUTCOME_OK) textColor else Color(0xFFFF9500)
            )
            Text(
                NasScanReport.subline(row).joinToString("") { it.resolve(context) },
                fontSize = LqFont.Caption,
                color = secondaryTextColor
            )
        }
        if (expanded) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                Arrangement.spacedBy(3.dp)
            ) {
                NasScanReport.details(row).forEach { (labelRes, value) ->
                    ReportDetailRow(
                        context.getString(labelRes),
                        value.resolve(context),
                        textColor,
                        secondaryTextColor
                    )
                }

                // r199 ⑧ 目录健康检查：点「展开」才逐条列出被跳过的目录与读不出来的项。
                val dirInteraction = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(interactionSource = dirInteraction, indication = null) {
                            dirsExpanded = !dirsExpanded
                        }
                        .padding(vertical = 6.dp)
                ) {
                    ReportDetailRow(
                        stringResource(R.string.nhist_dirs_section),
                        stringResource(
                            if (dirsExpanded) R.string.nhist_collapse else R.string.nhist_expand
                        ),
                        textColor, secondaryTextColor
                    )
                }
                if (dirsExpanded) {
                    NasScanReport.directoryDetails(row).forEach { (titleParts, items) ->
                        Text(
                            titleParts.joinToString("") { it.resolve(context) },
                            fontSize = LqFont.Caption,
                            fontWeight = FontWeight.Medium,
                            color = textColor
                        )
                        if (items.isEmpty()) {
                            Text(stringResource(R.string.nhist_no_dirs), fontSize = LqFont.Caption, color = secondaryTextColor)
                        } else {
                            items.forEach { item ->
                                Text("· $item", fontSize = LqFont.Caption, color = secondaryTextColor)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * task: nas-scan-report-i18n —— 把「资源键 + 参数」落地成字符串；参数里嵌套的子句递归落地。
 *
 * `@Suppress("SpreadOperator")`：`Context.getString(int, vararg Object)` 是 Android 标准 API，
 * 参数个数在运行时才知道（1–3 个不等），spread 是唯一写法 —— detekt 这条规则在此属误报。
 */
@Suppress("SpreadOperator")
private fun NasScanReport.ReportText.resolve(context: Context): String = when (this) {
    is NasScanReport.ReportText.Literal -> this.text
    is NasScanReport.ReportText.Res -> {
        val mapped = this.args.map {
            if (it is NasScanReport.ReportText) it.resolve(context) else it
        }
        context.getString(this.resId, *mapped.toTypedArray())
    }
}

@Composable
private fun ReportDetailRow(label: String, value: String, textColor: Color, secondaryTextColor: Color) {
    Box(Modifier.fillMaxWidth()) {
        Text(label, fontSize = LqFont.Caption, color = secondaryTextColor)
        Text(
            value,
            fontSize = LqFont.Caption,
            color = textColor,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
    }
}

/** 历史要能排"哪天开始变多的"，所以给到分钟；日期-only 的 formatStamp 不够用。 */
private fun formatReportTime(millis: Long): String =
    com.tabula.v3.ui.util.LqDateFormat.dateTime(millis)
