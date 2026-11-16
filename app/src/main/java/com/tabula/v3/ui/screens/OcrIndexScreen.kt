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
 * 为什么要有这一页：r544 上线时只做「每进程补 40 张」，一万张截图要开几百次 App 才可能
 * 索引完 —— 实测真机 5961 张截图只索引到 200 张（3.4%），等于搜索永远只有零头可用。
 * 这里给一个**能看到总量、能一口气跑完、能中途停**的入口，判定范围没变（仍然只截图）。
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

    // 截图总数（分母）：只跟 images 有关，别每次重组都重算。
    val screenshotTotal = remember(images) { OcrIndexer.screenshotCount(images) }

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
    val effectiveIndexed = (indexedCount + if (running) batchDone else 0).coerceAtMost(screenshotTotal)
    val remaining = (screenshotTotal - effectiveIndexed).coerceAtLeast(0)
    val percent = if (screenshotTotal <= 0) 0 else (effectiveIndexed * 100 / screenshotTotal)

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
                text = "文字索引",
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
                        text = "已索引 $effectiveIndexed / $screenshotTotal 张截图",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (screenshotTotal <= 0) 0f else effectiveIndexed.toFloat() / screenshotTotal },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = accentColor,
                        trackColor = secondaryTextColor.copy(alpha = 0.18f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            screenshotTotal <= 0 -> "还没读到截图。相册加载完成后会显示总数。"
                            remaining == 0 -> "已全部建立，共 $screenshotTotal 张截图可搜。"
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
                                if (screenshotTotal <= 0 || remaining == 0) return@Button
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
                            enabled = remaining > 0 && screenshotTotal > 0,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = when {
                                    screenshotTotal <= 0 -> "等相册加载完成"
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

            SectionHeader("说明", textColor)
            SettingsGroup(cardColor) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "只识别截图里的文字（系统截图目录，或文件名以 Screenshot 开头），" +
                            "不会扫描普通照片。一张约 0.1–0.2 秒，5961 张约需 10–20 分钟。",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "识别在后台线程跑，可以边整理边建；离开本页或点停止都会中断，" +
                            "已完成的部分保留，下次接着跑。",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor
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
                Text(
                    text = "搜索范围仍是当前相册内；索引库可随时重建，不影响任何照片。",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
