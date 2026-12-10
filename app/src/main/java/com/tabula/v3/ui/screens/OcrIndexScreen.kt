package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.liangqing.photos.index.LocalIndexRunner
import com.liangqing.photos.ocr.OcrIndexer
import com.liangqing.photos.ocr.OcrIndexRepository
import com.tabula.v3.R
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.components.GlassCardDivider
import com.tabula.v3.ui.components.InfoDetail
import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.components.LqButton
import com.tabula.v3.ui.components.LqButtonTone
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import com.tabula.v3.ui.components.LqTopBar
import com.tabula.v3.ui.util.HapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tabula.v3.ui.components.LqLinearProgress

/**
 * r551：文字索引页（设置 → 浏览体验 → 文字索引）。
 *
 * 为什么要有这一页：r544 上线时只做「每进程补 40 张」，一万张照片要开几百次 App 才可能
 * 索引完 —— 实测真机 5961 张只索引到 200 张（3.4%），等于搜索永远只有零头可用。
 * 这里给一个**能看到总量、能一口气跑完、能中途停**的入口。
 *
 * r555：判定范围从「只截图」扩到**全部手机照片**（除视频），并按拍摄时间倒序建 ——
 * 中途停下来留下的是最近的照片，已经能覆盖绝大多数搜索需求。
 */
// r551：detekt 规则名是 ModifierMissing、lint 叫 ComposeModifierMissing —— 两个都要写
// （r549 踩过同样的坑）。本页是导航直调的页面级根组件，不对外暴露 modifier。
@Suppress("ModifierMissing", "ComposeModifierMissing")
@Composable
fun OcrIndexScreen(
    backgroundColor: Color,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    // r807：同上。
    images: ImmutableList<ImageFile>,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { OcrIndexRepository.of(context) }
    val isDarkTheme = LocalIsDarkTheme.current

    // 可索引总数（分母，r555 起是全部照片、不含视频）：只跟 images 有关，别每次重组都重算。
    val indexableTotal = remember(images) { OcrIndexer.indexableCount(images) }

    var indexedCount by remember { mutableIntStateOf(0) }

    // r592（用户报障「离开『本地索引』的设置页面就暂停了」）：任务归属从本页的
    // rememberCoroutineScope 挪到进程级的 LocalIndexRunner —— 那个作用域绑的是
    // **这个 Composable**，一离开页面组合就被销毁、协程被取消，所以「离开就暂停」。
    // 现在本页只是订阅者：离开再回来，进度还在走、进度条还在动。
    val runnerState by LocalIndexRunner.state.collectAsState()
    val running = runnerState.running && runnerState.kind == LocalIndexRunner.Kind.OCR
    val batchDone = if (running) runnerState.done else 0
    val batchTotal = if (running) runnerState.total else 0
    val finishedHint = runnerState.lastResult
        .takeIf { !runnerState.running && runnerState.lastResultKind == LocalIndexRunner.Kind.OCR }

    fun refreshCounts() {
        scope.launch {
            indexedCount = withContext(Dispatchers.IO) {
                // r592：分子只数**当前图库内**的 key，与分母（indexableTotal）同源。
                // 直接读整库行数时，残留的已删照片索引行会让百分比超过 100%
                //（设置页曾显示「场景 109%」）。
                val keys = images.mapTo(HashSet(images.size)) { it.key }
                runCatching { repository.indexedKeys().count { it in keys } }.getOrDefault(0)
            }
        }
    }

    LaunchedEffect(Unit) { refreshCounts() }
    // 任务结束时（无论本页在不在前台）刷新一次真实已索引数。
    LaunchedEffect(runnerState.running) { if (!runnerState.running) refreshCounts() }

    // 跑的时候把「本次已处理」叠进去，进度条与百分比才跟着动 —— 否则顶部数字要等整批跑完
    // 才刷新，用户会以为卡住了（真机实测：跑了两分钟数字还停在 500，同屏却写着「正在识别 354」）。
    val effectiveIndexed = (indexedCount + if (running) batchDone else 0).coerceAtMost(indexableTotal)
    val remaining = (indexableTotal - effectiveIndexed).coerceAtLeast(0)
    val percent = if (indexableTotal <= 0) 0 else (effectiveIndexed * 100 / indexableTotal)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            // 真机实测：漏了这句标题与返回箭头会顶进状态栏（和 7:12 那行电池图标叠在一起）。
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 顶部栏
        // ========== 顶部栏（r601：统一 LqTopBar —— 56dp / 左右 12dp / 标题居中） ==========
        LqTopBar(
            title = stringResource(R.string.ocr_title),
            textColor = textColor,
            onBack = {
                HapticFeedback.lightTap(context)
                onNavigateBack()
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // r793：宽屏补白（720dp 上原来贴边，卡片横跨 680dp）。
                .padding(
                    horizontal = 20.dp + com.tabula.v3.ui.components.LqResponsive.wideSideGutter()
                )
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // r687（用户）：「索引进度」改「文字索引」——这一板块就是文字（OCR）索引的全家桶
            //（进度 / 开始建立 / 清空 / 说明），与下一个「场景识别」板块对称。
            SectionHeader(stringResource(R.string.ocr_text_section), textColor)
            SettingsGroup(cardColor) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.ocr_text_progress, effectiveIndexed, indexableTotal),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    // r957：统一走 LqLinearProgress（高度 6dp 由组件保证）。
                    LqLinearProgress(
                        progress = { if (indexableTotal <= 0) 0f else effectiveIndexed.toFloat() / indexableTotal },
                        modifier = Modifier.fillMaxWidth(),
                        color = accentColor,
                        trackColor = secondaryTextColor.copy(alpha = 0.18f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            indexableTotal <= 0 -> stringResource(R.string.ocr_text_empty)
                            remaining == 0 -> stringResource(R.string.ocr_text_all_done, indexableTotal)
                            else -> stringResource(R.string.ocr_remaining_progress, remaining, percent)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor
                    )

                    if (running && batchTotal > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.ocr_running_progress, batchDone, batchTotal),
                            style = MaterialTheme.typography.bodySmall,
                            color = accentColor
                        )
                    }
                    finishedHint?.let {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = it, style = MaterialTheme.typography.bodySmall, color = accentColor)
                    }
                }

                GlassCardDivider(isDarkTheme)

                Column(modifier = Modifier.padding(16.dp)) {
                    // r650：按钮统一走 LqButton（44dp / 14dp 圆角 / 15sp SemiBold）——
                    // 原来「停止」是 OutlinedButton 默认高度、「开始」是 Button + 自己填色，
                    // 两枚高矮与圆角都不一样。
                    if (running) {
                        LqButton(
                            text = stringResource(R.string.ocr_stop_keep_partial),
                            onClick = { LocalIndexRunner.stopManual() },
                            tone = LqButtonTone.Secondary,
                            fillWidth = true
                        )
                    } else {
                        LqButton(
                            text = when {
                                indexableTotal <= 0 -> stringResource(R.string.ocr_wait_album_load)
                                remaining == 0 -> stringResource(R.string.ocr_status_done)
                                // task: plurals
                                else -> pluralStringResource(R.plurals.ocr_text_start, remaining, remaining)
                            },
                            onClick = {
                                // r592：交给进程级执行器 —— 离开本页也会继续跑完。
                                if (indexableTotal > 0 && remaining > 0) {
                                    LocalIndexRunner.startManual(
                                        context = context,
                                        images = images,
                                        kind = LocalIndexRunner.Kind.OCR
                                    )
                                }
                            },
                            tone = LqButtonTone.Primary,
                            accentColor = accentColor,
                            enabled = remaining > 0 && indexableTotal > 0,
                            fillWidth = true
                        )
                    }
                }

                GlassCardDivider(isDarkTheme)

                Column(modifier = Modifier.padding(16.dp)) {
                    // r679（用户：「清空索引按钮样式颜色没和其他按钮统一」）：原是 Text 档 + 红色
                    // accent——三档语义里 Text 是弹层弱动作，且红字游离在设置家族的蓝/金之外。
                    // 对齐关于页「清除记录」同款：Secondary（浅底描边 + 中性字）。
                    LqButton(
                        text = stringResource(R.string.ocr_text_clear),
                        onClick = {
                            LocalIndexRunner.stopManual()
                            LocalIndexRunner.clearResult()
                            scope.launch {
                                withContext(Dispatchers.IO) { runCatching { repository.clear() } }
                                refreshCounts()
                            }
                        },
                        tone = LqButtonTone.Secondary,
                        enabled = !running,
                        fillWidth = true
                    )
                }

                // r687（用户）：原「说明」板块的两段长文全是文字索引相关，收进本板块的
                // InfoDetail（场景识别板块同款「ⓘ 详情」，点击才展开）——页面从三板块
                // 收敛为「文字索引 / 场景识别」两个对称板块。
                InfoDetail(
                    text = stringResource(R.string.ocr_text_info),
                    horizontalPadding = 16.dp
                )
            }

            Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))

            // r558：场景/物品识别（另一套本地索引：ML Kit 图像标签，400+ 类）。
            VisionSection(
                images = images,
                cardColor = cardColor,
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                accentColor = accentColor
            )

            Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))

            // r687：原「说明」板块（两段文字索引说明 + 清空索引按钮）已并入上方「文字索引」
            // 板块——说明收进 InfoDetail，清空索引按钮与主按钮同区。

            Spacer(modifier = Modifier.height(24.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // r555：原是一句话折成三行，末行只剩「片。」孤字（真机截图实锤）。
                // 拆成两句各自独占一行，观感才稳；居中说明不做两端对齐（会破坏居中）。
                Text(
                    text = stringResource(R.string.ocr_search_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                // r687：「索引库可随时重建」是清空索引相关说明，并入「文字索引」板块的
                // InfoDetail；页底只留搜索入口说明（页级性质）。
            }
            Spacer(modifier = Modifier.height(SettingsSpacing.SectionGap))
        }
    }
}

/**
 * r558：场景/物品识别段（与文字索引同一页，第二节）。
 *
 * 为什么用两个独立库而不是一张表：识别器、耗时、体积、重建周期都不一样，
 * 谁坏了都不该牵连另一个（与 NAS 索引分库同一条思路）。
 *
 * 和文字索引一样的三件维护：最近优先、文件变了重跑、删照片清行 —— 差异只在
 * 「自动补」的预算更小（200 张/进程），因为图像推理比 OCR 更耗电。
 */
@Composable
private fun VisionSection(
    // r819：与 OcrIndexScreen 入口同类型（r807 起就是 ImmutableList），调用点不用改。
    images: ImmutableList<ImageFile>,
    cardColor: Color,
    textColor: Color,
    secondaryTextColor: Color,
    accentColor: Color
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { com.liangqing.photos.vision.VisionIndexRepository.of(context) }
    val isDarkTheme = LocalIsDarkTheme.current

    val total = remember(images) { com.liangqing.photos.vision.VisionIndexer.indexableCount(images) }

    var indexedCount by remember { mutableIntStateOf(0) }

    // r592：与文字索引同一套订阅式接入（任务跑在进程级，离开本页不停）。
    val runnerState by LocalIndexRunner.state.collectAsState()
    val running = runnerState.running && runnerState.kind == LocalIndexRunner.Kind.VISION
    val batchDone = if (running) runnerState.done else 0
    val batchTotal = if (running) runnerState.total else 0
    val finishedHint = runnerState.lastResult
        .takeIf { !runnerState.running && runnerState.lastResultKind == LocalIndexRunner.Kind.VISION }

    fun refreshCounts() {
        scope.launch {
            indexedCount = withContext(Dispatchers.IO) {
                // r592：分子只数**当前图库内**的 key，与分母（indexableTotal）同源。
                // 直接读整库行数时，残留的已删照片索引行会让百分比超过 100%
                //（设置页曾显示「场景 109%」）。
                val keys = images.mapTo(HashSet(images.size)) { it.key }
                runCatching { repository.indexedKeys().count { it in keys } }.getOrDefault(0)
            }
        }
    }

    LaunchedEffect(Unit) { refreshCounts() }
    LaunchedEffect(runnerState.running) { if (!runnerState.running) refreshCounts() }

    val effectiveIndexed = (indexedCount + if (running) batchDone else 0).coerceAtMost(total)
    val remaining = (total - effectiveIndexed).coerceAtLeast(0)
    val percent = if (total <= 0) 0 else (effectiveIndexed * 100 / total)

    // r558：函数体包一层 Column —— 顶层到处发射（Header / 卡片 / 间距 / 说明）会被
    // compose-rules 判 MultipleEmitters（r549 同类：包 Column 后 bounds 不变）。
    Column(modifier = Modifier.fillMaxWidth()) {
    SectionHeader(stringResource(R.string.ocr_vision_section), textColor)
    SettingsGroup(cardColor) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.ocr_vision_progress, effectiveIndexed, total),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = textColor
            )
            Spacer(modifier = Modifier.height(10.dp))
            // r957：统一走 LqLinearProgress。
            LqLinearProgress(
                progress = { if (total <= 0) 0f else effectiveIndexed.toFloat() / total },
                modifier = Modifier.fillMaxWidth(),
                color = accentColor,
                trackColor = secondaryTextColor.copy(alpha = 0.18f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    total <= 0 -> stringResource(R.string.ocr_vision_empty)
                    remaining == 0 -> stringResource(R.string.ocr_vision_all_done)
                    else -> stringResource(R.string.ocr_remaining_progress, remaining, percent)
                },
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
            if (running && batchTotal > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.ocr_running_progress, batchDone, batchTotal),
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor
                )
            }
            finishedHint?.let {
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = accentColor)
            }
        }

        // r585：与页内另外两条统一（GlassCardDivider 16dp 卡内线；此前的
        // Divider=SettingsScreen 52dp 图标款，本页卡片内没有 52dp 图标行，左右留白对不齐）。
        GlassCardDivider(isDarkTheme)

        Column(modifier = Modifier.padding(16.dp)) {
            if (running) {
                LqButton(
                    text = stringResource(R.string.ocr_stop_keep_partial),
                    onClick = { LocalIndexRunner.stopManual() },
                    tone = LqButtonTone.Secondary,
                    fillWidth = true
                )
            } else {
                LqButton(
                    text = when {
                        total <= 0 -> stringResource(R.string.ocr_wait_album_load)
                        remaining == 0 -> stringResource(R.string.ocr_status_done)
                        else -> pluralStringResource(R.plurals.ocr_vision_start, remaining, remaining)
                    },
                    onClick = {
                        // r592：同上，交给进程级执行器。
                        if (total > 0 && remaining > 0) {
                            LocalIndexRunner.startManual(
                                context = context,
                                images = images,
                                kind = LocalIndexRunner.Kind.VISION
                            )
                        }
                    },
                    tone = LqButtonTone.Primary,
                    accentColor = accentColor,
                    enabled = remaining > 0 && total > 0,
                    fillWidth = true
                )
            }
        }

        // r688（用户：场景识别需要清空功能吗——需要）：场景库同样是可重建索引（模型升级/
        // 误识别后可重来），补与文字索引同款的清空按钮。只清 vision 库，不牵连文字索引
        //（两个独立库的设计初衷）；清空后 refreshCounts 归零，后台重扫按预算重建。
        GlassCardDivider(isDarkTheme)

        Column(modifier = Modifier.padding(16.dp)) {
            LqButton(
                text = stringResource(R.string.ocr_vision_clear),
                onClick = {
                    LocalIndexRunner.stopManual()
                    scope.launch {
                        withContext(Dispatchers.IO) { runCatching { repository.clear() } }
                        refreshCounts()
                    }
                },
                tone = LqButtonTone.Secondary,
                enabled = !running,
                fillWidth = true
            )
        }
        // r680（用户）：场景识别长说明收进共享 InfoDetail（NAS 同步页同款「ⓘ 详情」，点击才展开），
        // 按钮下的横线一并取消——板块尾部不再有常驻长文。
        InfoDetail(
            text = stringResource(R.string.ocr_vision_info),
            horizontalPadding = 16.dp
        )
    }
    }
}
