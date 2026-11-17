package com.tabula.v3.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.liangqing.photos.ocr.OcrIndexer
import com.liangqing.photos.ocr.OcrIndexRepository
import com.tabula.v3.data.model.ImageFile
import com.tabula.v3.ui.components.GlassCardDivider
import com.tabula.v3.ui.components.JustifiedNoteText
import com.tabula.v3.ui.theme.LqFont
import com.tabula.v3.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    images: List<ImageFile>,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { OcrIndexRepository.of(context) }
    val isDarkTheme = LocalIsDarkTheme.current

    // 可索引总数（分母，r555 起是全部照片、不含视频）：只跟 images 有关，别每次重组都重算。
    val indexableTotal = remember(images) { OcrIndexer.indexableCount(images) }

    var indexedCount by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var batchDone by remember { mutableIntStateOf(0) }
    var batchTotal by remember { mutableIntStateOf(0) }
    var finishedHint by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun refreshCounts() {
        scope.launch {
            indexedCount = withContext(Dispatchers.IO) {
                runCatching { repository.indexedCount() }.getOrDefault(0)
            }
        }
    }

    LaunchedEffect(Unit) { refreshCounts() }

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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = textColor,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "本地索引",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = LqFont.Title
                ),
                color = textColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            SectionHeader("索引进度", textColor)
            SettingsGroup(cardColor) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "已索引 $effectiveIndexed / $indexableTotal 张照片",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (indexableTotal <= 0) 0f else effectiveIndexed.toFloat() / indexableTotal },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = accentColor,
                        trackColor = secondaryTextColor.copy(alpha = 0.18f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            indexableTotal <= 0 -> "还没读到截图。相册加载完成后会显示总数。"
                            remaining == 0 -> "已全部建立，共 $indexableTotal 张照片可搜。"
                            else -> "还剩 $remaining 张（$percent% 已完成）"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor
                    )

                    if (running && batchTotal > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "正在识别 $batchDone / $batchTotal…",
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
                    if (running) {
                        OutlinedButton(
                            onClick = {
                                job?.cancel()
                                job = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("停止（已完成的会保留）", color = textColor)
                        }
                    } else {
                        Button(
                            onClick = {
                                if (indexableTotal <= 0 || remaining == 0) return@Button
                                running = true
                                finishedHint = null
                                batchDone = 0
                                batchTotal = remaining
                                job = scope.launch {
                                    try {
                                        val n = OcrIndexer.indexAll(
                                            context = context,
                                            images = images,
                                            repository = repository,
                                            onProgress = { d, t ->
                                                batchDone = d
                                                batchTotal = t
                                            }
                                        )
                                        finishedHint = "本次新增 $n 张，已完成。"
                                    } catch (cancelled: CancellationException) {
                                        finishedHint = "已停止，已完成的部分会保留。"
                                        throw cancelled
                                    } catch (e: Exception) {
                                        finishedHint = "中断：${e.message ?: "未知错误"}"
                                    } finally {
                                        running = false
                                        job = null
                                        refreshCounts()
                                    }
                                }
                            },
                            enabled = remaining > 0 && indexableTotal > 0,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = when {
                                    indexableTotal <= 0 -> "等相册加载完成"
                                    remaining == 0 -> "已完成"
                                    else -> "开始建立索引（$remaining 张）"
                                },
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // r558：场景/物品识别（另一套本地索引：ML Kit 图像标签，400+ 类）。
            VisionSection(
                images = images,
                cardColor = cardColor,
                textColor = textColor,
                secondaryTextColor = secondaryTextColor,
                accentColor = accentColor
            )

            Spacer(modifier = Modifier.height(20.dp))

            SectionHeader("说明", textColor)
            SettingsGroup(cardColor) {
                Column(modifier = Modifier.padding(16.dp)) {
                    JustifiedNoteText(
                        text = "识别手机里所有照片上的文字（不含视频），最近拍摄的优先建，" +
                            "中途停下来也已经覆盖了最可能搜的内容。一张约 0.1–0.2 秒，" +
                            "一万张约 15–30 分钟，建议插电时跑。",
                        color = secondaryTextColor,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    JustifiedNoteText(
                        text = "识别在后台线程跑，可以边整理边建；离开本页或点停止都会中断，" +
                            "已完成的部分保留，下次接着跑。",
                        color = secondaryTextColor,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                GlassCardDivider(isDarkTheme)

                Column(modifier = Modifier.padding(16.dp)) {
                    TextButton(
                        onClick = {
                            job?.cancel()
                            job = null
                            scope.launch {
                                withContext(Dispatchers.IO) { runCatching { repository.clear() } }
                                finishedHint = null
                                batchDone = 0
                                batchTotal = 0
                                refreshCounts()
                            }
                        },
                        enabled = !running,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("清空索引（重新建立）", color = Color(0xFFFF453A))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // r555：原是一句话折成三行，末行只剩「片。」孤字（真机截图实锤）。
                // 拆成两句各自独占一行，观感才稳；居中说明不做两端对齐（会破坏居中）。
                Text(
                    text = "顶栏放大镜搜全部照片，相册内只搜当前相册。",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "索引库可随时重建，不影响任何照片。",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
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
    images: List<ImageFile>,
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
    var running by remember { mutableStateOf(false) }
    var batchDone by remember { mutableIntStateOf(0) }
    var batchTotal by remember { mutableIntStateOf(0) }
    var finishedHint by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun refreshCounts() {
        scope.launch {
            indexedCount = withContext(Dispatchers.IO) {
                runCatching { repository.indexedCount() }.getOrDefault(0)
            }
        }
    }

    LaunchedEffect(Unit) { refreshCounts() }

    val effectiveIndexed = (indexedCount + if (running) batchDone else 0).coerceAtMost(total)
    val remaining = (total - effectiveIndexed).coerceAtLeast(0)
    val percent = if (total <= 0) 0 else (effectiveIndexed * 100 / total)

    // r558：函数体包一层 Column —— 顶层到处发射（Header / 卡片 / 间距 / 说明）会被
    // compose-rules 判 MultipleEmitters（r549 同类：包 Column 后 bounds 不变）。
    Column(modifier = Modifier.fillMaxWidth()) {
    SectionHeader("场景识别", textColor)
    SettingsGroup(cardColor) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "已识别 $effectiveIndexed / $total 张照片",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = textColor
            )
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { if (total <= 0) 0f else effectiveIndexed.toFloat() / total },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = accentColor,
                trackColor = secondaryTextColor.copy(alpha = 0.18f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    total <= 0 -> "还没读到照片。相册加载完成后会显示总数。"
                    remaining == 0 -> "已全部识别，可以按场景/物品搜索了。"
                    else -> "还剩 $remaining 张（$percent% 已完成）"
                },
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
            if (running && batchTotal > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "正在识别 $batchDone / $batchTotal…",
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
                OutlinedButton(
                    onClick = {
                        job?.cancel()
                        job = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("停止（已完成的会保留）", color = textColor)
                }
            } else {
                Button(
                    onClick = {
                        if (total <= 0 || remaining == 0) return@Button
                        running = true
                        finishedHint = null
                        batchDone = 0
                        batchTotal = remaining
                        job = scope.launch {
                            try {
                                val n = com.liangqing.photos.vision.VisionIndexer.indexAll(
                                    context = context,
                                    images = images,
                                    repository = repository,
                                    onProgress = { d, t ->
                                        batchDone = d
                                        batchTotal = t
                                    }
                                )
                                finishedHint = "本次新增 $n 张，已完成。"
                            } catch (cancelled: CancellationException) {
                                finishedHint = "已停止，已完成的部分会保留。"
                                throw cancelled
                            } catch (e: Exception) {
                                finishedHint = "中断：${e.message ?: "未知错误"}"
                            } finally {
                                running = false
                                job = null
                                refreshCounts()
                            }
                        }
                    },
                    enabled = remaining > 0 && total > 0,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = when {
                            total <= 0 -> "等相册加载完成"
                            remaining == 0 -> "已完成"
                            else -> "开始识别（$remaining 张）"
                        },
                        color = Color.White
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    JustifiedNoteText(
        text = "认画面里的东西：河流、海、山、天空、猫狗、车、食物、建筑等 400 多类。" +
            "中文搜索会自动对应到英文标签（模型只产出英文）；认不出的照片就是搜不到，不会瞎猜。",
        color = secondaryTextColor,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = 8.dp)
    )
    }
}
